package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import com.minos.git.GitIntelligence;
import com.minos.io.Sha256;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.submodule.SubmoduleWalk;
import org.eclipse.jgit.submodule.SubmoduleWalk.IgnoreSubmoduleMode;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.util.io.DisabledOutputStream;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * M12 factual Git intelligence over a local repository.
 *
 * <p>The service reads Git data with JGit and deliberately reports activity facts only.
 * Commit frequency is never promoted to architectural or business importance.</p>
 */
public final class GitIntelligenceService implements GitIntelligence {

    /** Commits visited, kept or skipped, before the walk gives up; a visit without a diff is cheap. */
    static final int MAX_SCANNED_COMMITS = 200_000;
    /** Consecutive commits older than {@code since} after which the rest of the history is taken as older too. */
    static final int OLDER_COMMIT_RUN_LIMIT = 1_000;

    private final ActivityBudget budget;
    private final TrustedRepositoryOpening opening;

    public GitIntelligenceService() {
        this(ActivityBudget.DEFAULT);
    }

    /** Explicit budget, so a caller (and an adversarial test) can bound the analysis frontier itself. */
    public GitIntelligenceService(ActivityBudget budget) {
        this(budget, null);
    }

    /**
     * Test seam: the owner a repository must have. {@code null} means the owner the system gives a file
     * this process creates.
     */
    GitIntelligenceService(ActivityBudget budget, Supplier<UserPrincipal> expectedOwner) {
        this.budget = Objects.requireNonNull(budget, "budget");
        this.opening = new TrustedRepositoryOpening(expectedOwner);
    }

    /** The resource frontier this service enforces while it walks history. */
    public ActivityBudget budget() {
        return budget;
    }

    @Override
    public RepositoryView inspect(Path projectRoot) throws IOException, GitAPIException {
        TrustedRepositoryOpening.Opened opened = opening.openContaining(projectRoot);
        try (Repository repository = opened.repository(); Git git = new Git(repository)) {
            return repositoryView(repository, git, opened);
        }
    }

    @Override
    public ActivityReport analyze(Path projectRoot, ActivityQuery query) throws IOException, GitAPIException {
        Objects.requireNonNull(query, "query");
        TrustedRepositoryOpening.Opened opened = opening.openContaining(projectRoot);
        try (Repository repository = opened.repository(); Git git = new Git(repository)) {
            RepositoryView repositoryView = repositoryView(repository, git, opened);
            Set<String> limitations = new LinkedHashSet<>(repositoryView.limitations());
            RetainedActivity activity = new RetainedActivity(query, budget, limitations);
            boolean historyTruncated = false;

            try (DiffFormatter formatter = new DiffFormatter(DisabledOutputStream.INSTANCE);
                 RevWalk revWalk = new RevWalk(repository)) {
                // Same order as "git log". The walk reads ahead the parents of the commits it hands over, as many
                // as the history is wide: no message is kept until the turn of its commit.
                revWalk.setRetainBody(false);
                ObjectId head = repository.resolve(Constants.HEAD);
                if (head != null) revWalk.markStart(revWalk.lookupCommit(head));
                formatter.setRepository(repository);
                formatter.setDetectRenames(true);

                int processed = 0;
                int scanned = 0;
                int consecutiveOlder = 0;
                RemainingCost remaining = new RemainingCost(budget.maxTotalDiffWalkCost());
                for (RevCommit commit : revWalk) {
                    try {
                        // Committer dates are not monotone along parent links (clock skew, rebases,
                        // imported history): one old commit does not prove everything after it is old.
                        // Old commits are skipped, and the walk only stops on a long run of them, or at a
                        // hard scan cap, so a hostile history stays bounded without hiding recent commits.
                        // What reading its commits costs is bounded too, those skipped included.
                        if (++scanned > MAX_SCANNED_COMMITS || !readBody(revWalk, commit, remaining)) {
                            historyTruncated = declareScanLimit(limitations);
                            break;
                        }
                        Instant committedAt = activity.committedAt(commit);
                        if (committedAt.isBefore(query.since())) {
                            if (++consecutiveOlder >= OLDER_COMMIT_RUN_LIMIT) break;
                            continue;
                        }
                        consecutiveOlder = 0;
                        if (processed >= query.maxCommits()) {
                            historyTruncated = true;
                            limitations.add("HISTORY_TRUNCATED");
                            break;
                        }

                        Optional<List<String>> changedPaths =
                                changedPaths(commit, formatter, revWalk, repository, limitations, remaining);
                        if (changedPaths.isEmpty()) {
                            historyTruncated = declareScanLimit(limitations);
                            break;
                        }
                        activity.record(commit, committedAt, changedPaths.orElseThrow());
                        processed++;
                    } finally {
                        commit.disposeBody();
                    }
                }
            }

            List<FileActivity> fileActivity = activity.files()
                    .sorted(Comparator.comparingInt(FileActivity::commitCount).reversed()
                            .thenComparing(FileActivity::lastChangedAt, Comparator.reverseOrder())
                            .thenComparing(FileActivity::path))
                    .toList();
            boolean filesTruncated = fileActivity.size() > query.maxFiles();
            if (filesTruncated) {
                limitations.add("FILES_TRUNCATED");
                fileActivity = fileActivity.subList(0, query.maxFiles());
            }

            List<ZoneActivity> zoneActivity = activity.zones()
                    .sorted(Comparator.comparingInt(ZoneActivity::commitTouches).reversed()
                            .thenComparing(ZoneActivity::lastChangedAt, Comparator.reverseOrder())
                            .thenComparing(ZoneActivity::zone))
                    .limit(query.maxFiles())
                    .toList();

            return new ActivityReport(
                    repositoryView,
                    query,
                    activity.commits().size(),
                    historyTruncated,
                    filesTruncated,
                    activity.commits(),
                    fileActivity,
                    zoneActivity,
                    List.copyOf(limitations)
            );
        }
    }

    /** Reads the message of the commit whose turn has come, and answers whether the analysis could afford it. */
    private static boolean readBody(RevWalk revWalk, RevCommit commit, RemainingCost remaining) throws IOException {
        revWalk.parseBody(commit);
        return remaining.spend(commit.getRawBuffer().length / DiffWalkBounds.BYTES_PER_COST);
    }

    /** Declares that the rest of the history was not read, and answers {@code true}: the history is truncated. */
    private static boolean declareScanLimit(Set<String> limitations) {
        limitations.add("HISTORY_TRUNCATED");
        limitations.add("HISTORY_SCAN_LIMIT");
        return true;
    }

    private static RepositoryView repositoryView(Repository repository, Git git, TrustedRepositoryOpening.Opened opened)
            throws IOException, GitAPIException {
        Path workTree = repository.isBare()
                ? repository.getDirectory().toPath().toAbsolutePath().normalize()
                : repository.getWorkTree().toPath().toRealPath();
        String rawRemote = repository.getConfig().getString("remote", "origin", "url");
        String remote = sanitizeRemote(rawRemote);
        String disclosed = NetworkRemote.rendered(rawRemote);
        String head = objectId(repository.resolve(Constants.HEAD));
        String fullBranch = repository.getFullBranch();
        boolean detached = fullBranch != null && !fullBranch.startsWith(Constants.R_HEADS);
        String branch = detached || fullBranch == null ? null : Repository.shortenRefName(fullBranch);
        boolean shallow = repository.getDirectory() != null
                && Files.isRegularFile(repository.getDirectory().toPath().resolve("shallow"));
        // The status never descends into a submodule: JGit would open it itself, outside the trusted opening.
        Status status = repository.isBare()
                ? null
                : git.status().setIgnoreSubmodules(IgnoreSubmoduleMode.ALL).call();
        boolean clean = status == null || status.isClean();

        List<String> limitations = new ArrayList<>(
                historyLimitations(remote, disclosed, head == null, detached, shallow));
        limitations.addAll(scopeLimitations(repository, opened, workTree));

        String identityBasis = remote == null ? "path:" + workTree : "remote:" + remote;
        return new RepositoryView(
                Sha256.hex(identityBasis),
                workTree.toString(),
                disclosed,
                branch,
                head,
                detached,
                shallow,
                clean,
                limitations
        );
    }

    private static List<String> historyLimitations(
            String remote,
            String disclosedRemote,
            boolean unbornHead,
            boolean detached,
            boolean shallow
    ) {
        List<String> limitations = new ArrayList<>();
        if (remote == null) {
            limitations.add("NO_ORIGIN_REMOTE");
        } else if (disclosedRemote == null) {
            limitations.add("ORIGIN_REMOTE_NOT_DISCLOSED");
        }
        if (detached) {
            limitations.add("DETACHED_HEAD");
        }
        if (shallow) {
            limitations.add("SHALLOW_HISTORY");
        }
        if (unbornHead) {
            limitations.add("UNBORN_HEAD");
        }
        return limitations;
    }

    private static List<String> scopeLimitations(
            Repository repository,
            TrustedRepositoryOpening.Opened opened,
            Path workTree
    ) throws IOException {
        List<String> limitations = new ArrayList<>();
        if (!workTree.equals(opened.root())) {
            limitations.add("REPOSITORY_ABOVE_PROJECT_ROOT");
        }
        if (opened.filtersNotApplied()) {
            limitations.add("REPOSITORY_FILTERS_NOT_APPLIED");
        }
        if (!repository.isBare() && SubmoduleWalk.containsGitModulesFile(repository)) {
            limitations.add("SUBMODULES_NOT_ANALYSED");
        }
        return limitations;
    }

    /**
     * Returns the changed paths of one commit without ever materializing an unbounded diff.
     *
     * <p>{@code DiffFormatter.scan} answers a fully materialized {@code List<DiffEntry>}: for a
     * commit that touches a million paths it allocates a million entries before any MINOS budget
     * could look at the result. The diff is therefore measured first, with a plain {@link TreeWalk}
     * that keeps the paths of the diff budget at most and stops one entry past it. What this walk
     * costs is bounded apart, by {@link DiffWalkBounds}: the paths it hands over do not tell it.
     * Only a commit that fits inside both budgets goes through
     * {@code scan}, which keeps rename detection, and therefore the reported paths, exactly as they were
     * for every normal commit. A commit over one of them is answered with the paths of the bounded
     * walk and is reported as {@code DIFF_SCAN_TRUNCATED}.</p>
     *
     * <p>Empty when the walk spends what the whole analysis may still cost: the commit is then not
     * reported, since it would seem to change less than it does.</p>
     */
    private Optional<List<String>> changedPaths(
            RevCommit commit,
            DiffFormatter formatter,
            RevWalk revWalk,
            Repository repository,
            Set<String> limitations,
            RemainingCost remaining
    ) throws IOException {
        RevTree parentTree = commit.getParentCount() == 0
                ? null
                : revWalk.parseCommit(commit.getParent(0).getId()).getTree();
        DiffWalkBounds bounds = newBounds(Math.min(budget.maxDiffWalkCost(), remaining.cost));
        List<String> firstPaths = new ArrayList<>();
        boolean truncated = readFirstPaths(repository, parentTree, commit.getTree(), bounds, firstPaths);
        if (!remaining.spend(bounds.cost())) {
            return Optional.empty();
        }
        if (bounds.changesLeftOut() > 0) {
            limitations.add(RetainedActivity.PATHS_TRUNCATED);
        }
        if (truncated) {
            limitations.add("DIFF_SCAN_TRUNCATED");
            return Optional.of(firstPaths.stream().sorted().toList());
        }
        // The scan walks the same trees for the same cost, which the walk above proved to fit.
        formatter.setPathFilter(newBounds(budget.maxDiffWalkCost()));
        List<DiffEntry> entries = formatter.scan(parentTree, commit.getTree());
        return Optional.of(entries.stream()
                .map(GitIntelligenceService::path)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList());
    }

    private DiffWalkBounds newBounds(long maxCost) {
        return new DiffWalkBounds(budget.maxPathChars(), budget.maxDiffEntriesPerCommit(), maxCost);
    }

    /** What the analysis may still spend on reading commits, in the unit of {@link DiffWalkBounds}. */
    private static final class RemainingCost {
        private long cost;

        private RemainingCost(long total) {
            this.cost = total;
        }

        private boolean spend(long spent) {
            cost -= spent;
            return cost >= 0;
        }
    }

    /**
     * Adds to {@code paths} the first changed paths in tree order, {@code maxDiffEntriesPerCommit} at most, and answers
     * whether the commit changes more than one commit may cost. A change left out for its path is a change too.
     */
    private boolean readFirstPaths(
            Repository repository, RevTree parentTree, RevTree tree, DiffWalkBounds bounds, List<String> paths)
            throws IOException {
        int limit = budget.maxDiffEntriesPerCommit();
        try (TreeWalk walk = new TreeWalk(repository)) {
            walk.setRecursive(true);
            if (parentTree == null) {
                walk.addTree(new EmptyTreeIterator());
            } else {
                walk.addTree(parentTree);
            }
            walk.addTree(tree);
            walk.setFilter(bounds);
            while (walk.next()) {
                if (paths.size() == limit) {
                    return true;
                }
                paths.add(walk.getPathString());
            }
        }
        return bounds.exhausted() || paths.size() + bounds.changesLeftOut() > limit;
    }

    private static String path(DiffEntry entry) {
        String candidate = entry.getChangeType() == DiffEntry.ChangeType.DELETE
                ? entry.getOldPath()
                : entry.getNewPath();
        return DiffEntry.DEV_NULL.equals(candidate) ? null : candidate;
    }

    /** The basis of the repository identity, never rendered: {@link NetworkRemote} decides what the surfaces show. */
    private static String sanitizeRemote(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        try {
            URI uri = new URI(value);
            if (uri.getScheme() != null && uri.getHost() != null) {
                URI sanitized = new URI(
                        uri.getScheme(),
                        null,
                        uri.getHost(),
                        uri.getPort(),
                        NetworkRemote.trimGitSuffix(uri.getPath()),
                        null,
                        null
                );
                return sanitized.toString();
            }
        } catch (URISyntaxException ignored) {
            // Fall through to SCP-style normalization.
        }
        int at = value.indexOf('@');
        int colon = value.indexOf(':', at + 1);
        if (at >= 0 && colon > at) {
            value = value.substring(at + 1);
        }
        return NetworkRemote.trimGitSuffix(value);
    }

    private static String objectId(ObjectId id) {
        return id == null ? null : id.getName();
    }

    /**
     * Resource frontier applied <em>while</em> history is analysed, as opposed to {@code
     * ActivityQuery.maxFiles}, which shapes the answer once the work is already done.
     *
     * <p>These two limits answer different questions and must stay separate. {@code maxFiles} is
     * part of the published query contract ("return at most N files/zones"); silently reusing it as
     * a work budget would change what a caller asked for. The budget below is what stops one
     * pathological commit -- an import of a vendored tree, a repository-wide reformat -- from
     * costing memory and CPU proportional to the repository rather than to the request. Reaching
     * any of these limits is reported through the report's {@code limitations}, never hidden.</p>
     *
     * <p>Numbers alone do not bound memory, because the author of a repository chooses the length of its
     * texts: each text has its own limit, and two separate totals bound what is kept, one for the commit
     * texts and one for the tracked paths and authors. {@link RetainedActivity} applies them.</p>
     *
     * <p>{@code maxDiffWalkCost} bounds the entries that reading the trees of one commit passes over, a
     * changed directory counting for {@value DiffWalkBounds#DIRECTORY_COST}: its default leaves room for
     * hundreds of unchanged neighbours around each entry of the largest diff. {@code maxTotalDiffWalkCost}
     * bounds the sum of these walks and of the messages read over the whole analysis, which ends there.</p>
     *
     * <p>The defaults are deliberately far above any realistic engineering commit, so a normal
     * repository is analysed exactly as before and only a genuinely adversarial history is
     * bounded.</p>
     */
    public record ActivityBudget(
            int maxDiffEntriesPerCommit,
            int maxTrackedFiles,
            int maxTrackedZones,
            int maxRetainedChangedPaths,
            int maxSubjectChars,
            int maxAuthorNameChars,
            int maxAuthorEmailChars,
            int maxAuthorIdentityChars,
            int maxPathChars,
            long maxRetainedCommitTextChars,
            long maxRetainedTrackingChars,
            int maxDiffWalkCost,
            long maxTotalDiffWalkCost
    ) {
        /** Bounds one commit's diff, the tracked file/zone maps, the retained per-commit paths, and every text. */
        public static final ActivityBudget DEFAULT = new ActivityBudget(2_000, 20_000, 5_000, 50_000);

        public ActivityBudget {
            requirePositive(maxDiffEntriesPerCommit, "maxDiffEntriesPerCommit");
            requirePositive(maxTrackedFiles, "maxTrackedFiles");
            requirePositive(maxTrackedZones, "maxTrackedZones");
            requirePositive(maxRetainedChangedPaths, "maxRetainedChangedPaths");
            requirePositive(maxSubjectChars, "maxSubjectChars");
            requirePositive(maxAuthorNameChars, "maxAuthorNameChars");
            requirePositive(maxAuthorEmailChars, "maxAuthorEmailChars");
            requirePositive(maxAuthorIdentityChars, "maxAuthorIdentityChars");
            requirePositive(maxPathChars, "maxPathChars");
            requirePositive(maxRetainedCommitTextChars, "maxRetainedCommitTextChars");
            requirePositive(maxRetainedTrackingChars, "maxRetainedTrackingChars");
            requirePositive(maxDiffWalkCost, "maxDiffWalkCost");
            requirePositive(maxTotalDiffWalkCost, "maxTotalDiffWalkCost");
        }

        /** The four limits on numbers, with the default value of every other limit. */
        public ActivityBudget(
                int maxDiffEntriesPerCommit,
                int maxTrackedFiles,
                int maxTrackedZones,
                int maxRetainedChangedPaths
        ) {
            this(maxDiffEntriesPerCommit, maxTrackedFiles, maxTrackedZones, maxRetainedChangedPaths,
                    1_024, 256, 256, 4_096, 4_096, 16L * 1_024 * 1_024, 32L * 1_024 * 1_024,
                    1_000_000, 50_000_000);
        }

        private static void requirePositive(long value, String field) {
            if (value < 1) {
                throw new IllegalArgumentException(field + " must be greater than zero");
            }
        }
    }
}
