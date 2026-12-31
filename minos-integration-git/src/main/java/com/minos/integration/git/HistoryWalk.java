package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.integration.git.GitIntelligenceService.ActivityBudget;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The walk of one analysis over the history of a repository, in the order of {@code git log}: it hands the commits the
 * query asks for to {@link RetainedActivity}, and stops where the query or {@link ActivityBudget} says. What is not
 * read is told in the limitations. One instance serves one analysis.
 */
final class HistoryWalk implements AutoCloseable {

    /** Commits visited, kept or skipped, before the walk gives up; a visit without a diff is cheap. */
    static final int MAX_SCANNED_COMMITS = 200_000;
    /** Consecutive commits older than {@code since} after which the rest of the history is taken as older too. */
    static final int OLDER_COMMIT_RUN_LIMIT = 1_000;
    /** The bytes of the trees one analysis may read. */
    static final long MAX_TREE_BYTES = 16L * 1024 * 1024 * 1024;

    /** What becomes of the walk after one commit. */
    private enum Step { CONTINUE, END_OF_PERIOD, TRUNCATED }

    private final Repository repository;
    private final ActivityQuery query;
    private final ActivityBudget budget;
    private final RetainedActivity activity;
    private final Set<String> limitations;
    private final RevWalk revWalk;
    private final RenameSearch renames;
    /** What the analysis may still spend on reading commits, in the unit of {@link DiffWalkBounds}. */
    private long remainingCost;
    private long remainingTreeBytes;
    private int processed;
    private int scanned;
    private int consecutiveOlder;

    HistoryWalk(Repository repository, ActivityQuery query, ActivityBudget budget, RetainedActivity activity,
                Set<String> limitations) {
        this(repository, query, budget, activity, limitations, MAX_TREE_BYTES);
    }

    /** Test seam: the bytes of the trees the whole analysis may read. */
    HistoryWalk(Repository repository, ActivityQuery query, ActivityBudget budget, RetainedActivity activity,
                Set<String> limitations, long maxTreeBytes) {
        this.remainingTreeBytes = maxTreeBytes;
        this.repository = repository;
        this.query = query;
        this.budget = budget;
        this.activity = activity;
        this.limitations = limitations;
        this.remainingCost = budget.maxTotalDiffWalkCost();
        this.revWalk = new RevWalk(repository);
        this.renames = new RenameSearch(repository);
    }

    /** Walks from {@code HEAD}, and answers whether a part of the requested history was not read. */
    boolean truncates() throws IOException {
        // The walk reads ahead the parents of the commits it hands over, as many as the history is wide: no message
        // is kept until the turn of its commit.
        revWalk.setRetainBody(false);
        ObjectId head = repository.resolve(Constants.HEAD);
        if (head != null) revWalk.markStart(revWalk.lookupCommit(head));
        for (RevCommit commit : revWalk) {
            try {
                Step step = read(commit);
                if (step != Step.CONTINUE) return step == Step.TRUNCATED;
            } finally {
                commit.disposeBody();
            }
        }
        return false;
    }

    /**
     * Reads one commit. Committer dates are not monotone along parent links (clock skew, rebases, imported history):
     * one old commit does not prove everything after it is old. Old commits are skipped, and the walk only stops on a
     * long run of them, or at a hard scan cap, so a hostile history stays bounded without hiding recent commits. What
     * reading its commits costs is bounded too, those skipped included.
     */
    private Step read(RevCommit commit) throws IOException {
        if (++scanned > MAX_SCANNED_COMMITS || !readBody(commit)) return stoppedByTheScanLimit();
        Instant committedAt = activity.committedAt(commit);
        if (committedAt.isBefore(query.since())) {
            return ++consecutiveOlder >= OLDER_COMMIT_RUN_LIMIT ? Step.END_OF_PERIOD : Step.CONTINUE;
        }
        consecutiveOlder = 0;
        if (processed >= query.maxCommits()) {
            limitations.add("HISTORY_TRUNCATED");
            return Step.TRUNCATED;
        }
        Optional<List<String>> changedPaths = changedPaths(commit);
        if (changedPaths.isEmpty()) return stoppedByTheScanLimit();
        activity.record(commit, committedAt, changedPaths.orElseThrow());
        processed++;
        return Step.CONTINUE;
    }

    /** Reads the message of the commit whose turn has come, and answers whether the analysis could afford it. */
    private boolean readBody(RevCommit commit) throws IOException {
        revWalk.parseBody(commit);
        return spend(commit.getRawBuffer().length / DiffWalkBounds.BYTES_PER_COST);
    }

    private boolean spend(long cost) {
        remainingCost -= cost;
        return remainingCost >= 0;
    }

    private Step stoppedByTheScanLimit() {
        limitations.add("HISTORY_TRUNCATED");
        limitations.add("HISTORY_SCAN_LIMIT");
        return Step.TRUNCATED;
    }

    /**
     * Returns the changed paths of one commit without ever materializing an unbounded diff.
     *
     * <p>{@code DiffFormatter.scan} answers a fully materialized {@code List<DiffEntry>}: for a
     * commit that touches a million paths it allocates a million entries before any MINOS budget
     * could look at the result. The diff is therefore measured first, with a plain {@link TreeWalk}
     * that keeps the paths of the diff budget at most and stops one entry past it. What this walk
     * costs is bounded apart, by {@link DiffWalkBounds}: the paths it hands over do not tell it.
     * Only a commit that fits inside both budgets goes through {@link RenameSearch}, which keeps rename
     * detection, and therefore the reported paths, exactly as they were for every normal commit. A commit
     * over one of them, or whose renames cost too much to find, is answered with the paths of the bounded
     * walk and is reported as {@code DIFF_SCAN_TRUNCATED}.</p>
     *
     * <p>Empty when the walk spends what the whole analysis may still cost: the commit is then not
     * reported, since it would seem to change less than it does.</p>
     */
    private Optional<List<String>> changedPaths(RevCommit commit) throws IOException {
        RevTree parentTree = commit.getParentCount() == 0
                ? null
                : revWalk.parseCommit(commit.getParent(0).getId()).getTree();
        DiffWalkBounds bounds = new DiffWalkBounds(budget.maxPathChars(), budget.maxDiffEntriesPerCommit(),
                Math.min(budget.maxDiffWalkCost(), remainingCost));
        List<String> firstPaths = new ArrayList<>();
        boolean truncated = readFirstPaths(parentTree, commit.getTree(), bounds, firstPaths);
        remainingTreeBytes -= bounds.treeBytes();
        if (!spend(bounds.cost()) || remainingTreeBytes < 0) return Optional.empty();
        if (bounds.changesLeftOut() > 0) limitations.add(RetainedActivity.PATHS_TRUNCATED);
        // The scan walks the same trees for the same cost, which the walk above proved to fit.
        Optional<List<DiffEntry>> changes = truncated
                ? Optional.empty()
                : renames.changes(parentTree, commit.getTree(), bounds.forTheSameTrees());
        if (changes.isEmpty()) {
            limitations.add("DIFF_SCAN_TRUNCATED");
            return Optional.of(firstPaths.stream().sorted().toList());
        }
        return Optional.of(changes.orElseThrow().stream()
                .map(HistoryWalk::path)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList());
    }

    /**
     * Adds to {@code paths} the first changed paths in tree order, {@code maxDiffEntriesPerCommit} at most, and answers
     * whether the commit changes more than one commit may cost. A change left out for its path is a change too.
     */
    private boolean readFirstPaths(RevTree parentTree, RevTree tree, DiffWalkBounds bounds, List<String> paths)
            throws IOException {
        int limit = budget.maxDiffEntriesPerCommit();
        try (TreeWalk walk = new TreeWalk(repository)) {
            if (!bounds.openRoots(walk.getObjectReader(), parentTree, tree)) return true;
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

    @Override
    public void close() {
        renames.close();
        revWalk.close();
    }
}
