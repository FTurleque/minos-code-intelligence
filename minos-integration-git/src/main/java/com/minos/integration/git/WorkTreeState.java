package com.minos.integration.git;

import com.minos.integration.git.GitIgnorePattern.RefusedRulesException;
import org.eclipse.jgit.api.errors.JGitInternalException;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.dircache.DirCacheIterator;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.TreeWalk.OperationType;
import org.eclipse.jgit.treewalk.WorkingTreeIterator;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;

/**
 * Whether the work tree of an analysed repository is that of its {@code HEAD} commit: the answer of the status of JGit
 * when it ignores the submodules, for the same differences. Nothing is kept but the answer, and what is read has limits:
 * the index, the trees, the listing, the rules, the attributes and the content of the files. A submodule is never
 * entered nor opened.
 */
enum WorkTreeState {

    CLEAN,
    DIFFERENT,
    /** The answer would cost more than what one repository may, or needs a file that is not read. */
    NOT_ESTABLISHED;

    /** The limitation that goes with {@link #NOT_ESTABLISHED}. */
    static final String LIMITATION = "WORK_TREE_STATUS_NOT_ESTABLISHED";

    private static final int HEAD = 0;
    private static final int INDEX = 1;
    private static final int WORK_TREE = 2;

    /** Tells that a limit is reached. JGit may wrap it, so it is looked for among the causes. */
    static final class LimitExceededException extends IOException {
        private static final long serialVersionUID = 1L;

        LimitExceededException() {
            super("The state of the Git work tree cannot be established within the limits of MINOS");
        }
    }

    /** The state of the work tree of {@code repository}, which is not bare and was opened by the trusted opening. */
    static WorkTreeState of(Repository repository) {
        return of(repository, WorkTreeLimits.DEFAULT);
    }

    /** Test seam: the limits of the comparison. */
    static WorkTreeState of(Repository repository, WorkTreeLimits.Values limits) {
        Comparison comparison = new Comparison(repository, new WorkTreeLimits(limits));
        try {
            comparison.run();
        } catch (IOException | RuntimeException failure) {
            if (!isLimit(failure)) {
                // As the status of JGit does.
                throw failure instanceof RuntimeException unexpected
                        ? unexpected : new JGitInternalException(failure.getMessage(), failure);
            }
            // One difference is enough, whatever was left to read.
            return comparison.different ? DIFFERENT : NOT_ESTABLISHED;
        }
        return comparison.different ? DIFFERENT : CLEAN;
    }

    private static boolean isLimit(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof LimitExceededException || cause instanceof RefusedRulesException) return true;
        }
        return false;
    }

    /** One walk over {@code HEAD}, the index and the work tree. */
    private static final class Comparison extends TreeFilter {
        private final Repository repository;
        private final WorkTreeLimits limits;
        private final OpenTrees openTrees = new OpenTrees();
        private boolean different;

        private Comparison(Repository repository, WorkTreeLimits limits) {
            this.repository = repository;
            this.limits = limits;
        }

        private void run() throws IOException {
            IndexFileLimits.check(repository.getIndexFile().toPath());
            DirCache index = repository.readDirCache();
            WorkTreeAttributes attributes = new WorkTreeAttributes(repository, limits, index);
            BoundedWorkTreeIterator workTree = BoundedWorkTreeIterator.of(repository, limits, attributes);
            ObjectId head = repository.resolve(Constants.HEAD + "^{tree}");
            try (TreeWalk walk = new TreeWalk(repository)) {
                walk.setOperationType(OperationType.CHECKIN_OP);
                walk.setAttributesNodeProvider(attributes);
                walk.setRecursive(true);
                if (!openTrees.openRoots(walk.getObjectReader(), head)) throw new LimitExceededException();
                if (head == null) walk.addTree(new EmptyTreeIterator());
                else walk.addTree(head);
                walk.addTree(new DirCacheIterator(index));
                walk.addTree(workTree);
                workTree.setDirCacheIterator(walk, INDEX);
                walk.setFilter(this);
                while (walk.next()) different |= differs(walk);
            }
        }

        /** Leaves out what cannot make a difference: a sparse or assumed entry, and an ignored one Git does not know. */
        @Override
        public boolean include(TreeWalk walk) throws IOException {
            limits.countEntry(walk.getPathLength());
            DirCacheEntry entry = entryOf(walk);
            if (entry != null && (entry.isSkipWorkTree() || entry.isAssumeValid())) return false;
            WorkingTreeIterator workTree = walk.getTree(WORK_TREE, WorkingTreeIterator.class);
            if (workTree != null && walk.getRawMode(HEAD) == 0 && walk.getRawMode(INDEX) == 0
                    && workTree.isEntryIgnored()) {
                return false;
            }
            if (walk.isSubtree() && !openTrees.open(walk)) throw new LimitExceededException();
            return true;
        }

        private boolean differs(TreeWalk walk) throws IOException {
            DirCacheEntry entry = entryOf(walk);
            if (entry != null && entry.getStage() != DirCacheEntry.STAGE_0) return true;
            int head = walk.getRawMode(HEAD);
            int index = walk.getRawMode(INDEX);
            BoundedWorkTreeIterator workTree = walk.getTree(WORK_TREE, BoundedWorkTreeIterator.class);
            boolean staged = head == 0 || index == 0
                    ? isFile(head) || isFile(index)
                    : (head != index || !walk.idEqual(HEAD, INDEX)) && (isFile(head) || isFile(index));
            if (index == 0) return staged || workTree != null;
            if (workTree == null) return staged || isFile(index);
            boolean modified = workTree.isModifiedFrom(entry, walk.getObjectReader())
                    && (isFile(index) || isFile(walk.getRawMode(WORK_TREE)));
            return staged || modified;
        }

        /** Whether a mode is that of an entry other than a submodule, whose changes are not looked at. */
        private static boolean isFile(int mode) {
            return mode != 0 && !FileMode.GITLINK.equals(mode);
        }

        private static DirCacheEntry entryOf(TreeWalk walk) {
            DirCacheIterator index = walk.getTree(INDEX, DirCacheIterator.class);
            return index == null ? null : index.getDirCacheEntry();
        }

        @Override
        public boolean shouldBeRecursive() {
            return true;
        }

        /** The same filter: the limits are those of the walk. */
        @Override
        public TreeFilter clone() {
            return this;
        }
    }
}
