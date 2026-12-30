package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import com.minos.git.GitIntelligence;
import com.minos.io.Sha256;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * M12 factual Git intelligence over a local repository.
 *
 * <p>The service reads Git data with JGit and deliberately reports activity facts only.
 * Commit frequency is never promoted to architectural or business importance.</p>
 */
public final class GitIntelligenceService implements GitIntelligence {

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
    public RepositoryView inspect(Path projectRoot) throws IOException {
        TrustedRepositoryOpening.Opened opened = opening.openContaining(projectRoot);
        try (Repository repository = opened.repository()) {
            return repositoryView(repository, opened);
        }
    }

    @Override
    public ActivityReport analyze(Path projectRoot, ActivityQuery query) throws IOException {
        Objects.requireNonNull(query, "query");
        TrustedRepositoryOpening.Opened opened = opening.openContaining(projectRoot);
        try (Repository repository = opened.repository()) {
            RepositoryView repositoryView = repositoryView(repository, opened);
            Set<String> limitations = new LinkedHashSet<>(repositoryView.limitations());
            RetainedActivity activity = new RetainedActivity(query, budget, limitations);
            boolean historyTruncated;
            try (HistoryWalk walk = new HistoryWalk(repository, query, budget, activity, limitations)) {
                historyTruncated = walk.truncates();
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

    private static RepositoryView repositoryView(Repository repository, TrustedRepositoryOpening.Opened opened)
            throws IOException {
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
        WorkTreeState state = repository.isBare() ? WorkTreeState.CLEAN : WorkTreeState.of(repository);

        List<String> limitations = new ArrayList<>(
                historyLimitations(remote, disclosed, head == null, detached, shallow));
        limitations.addAll(scopeLimitations(repository, opened, workTree));
        if (state == WorkTreeState.NOT_ESTABLISHED) limitations.add(WorkTreeState.LIMITATION);

        String identityBasis = remote == null ? "path:" + workTree : "remote:" + remote;
        return new RepositoryView(
                Sha256.hex(identityBasis),
                workTree.toString(),
                disclosed,
                branch,
                head,
                detached,
                shallow,
                state == WorkTreeState.CLEAN,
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
        if (!repository.isBare() && Files.exists(
                repository.getWorkTree().toPath().resolve(Constants.DOT_GIT_MODULES), LinkOption.NOFOLLOW_LINKS)) {
            limitations.add("SUBMODULES_NOT_ANALYSED");
        }
        return limitations;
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
