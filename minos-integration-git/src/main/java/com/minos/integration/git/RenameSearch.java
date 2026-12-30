package com.minos.integration.git;

import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.EmptyProgressMonitor;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.treewalk.filter.TreeFilter;
import org.eclipse.jgit.util.io.DisabledOutputStream;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * The changes of the commits of one analysis, a renamed file being one change. What finding the renames may cost is
 * fixed here, and never by the {@code diff.renameLimit} setting: how many files are compared by content, and the bytes
 * read for one commit and for the whole analysis.
 *
 * <p>JGit answers an interrupted search with an empty list, as if the commit changed nothing: here it has no
 * answer.</p>
 */
final class RenameSearch implements AutoCloseable {

    /** The added or the removed files above which only the files with the same content are paired; the JGit default. */
    static final int MAX_COMPARED_FILES = 400;
    static final long MAX_COMMIT_COST = 2L * 1024 * 1024 * 1024;
    static final long MAX_TOTAL_COST = 4 * MAX_COMMIT_COST;
    /** What one comparison of two files costs, and what opening an object costs, in bytes read. */
    static final int PAIR_COST = 512;
    static final int OBJECT_COST = 2 * 1024;

    private final ObjectReader reader;
    private final DiffFormatter formatter;
    private final long maxCommitCost;
    private final long maxTotalCost;
    private long commitCost;
    private long totalCost;
    private boolean interrupted;

    RenameSearch(Repository repository) {
        this(repository, MAX_COMMIT_COST, MAX_TOTAL_COST);
    }

    /** Test seam: what one commit and the whole analysis may cost. */
    RenameSearch(Repository repository, long maxCommitCost, long maxTotalCost) {
        this.maxCommitCost = maxCommitCost;
        this.maxTotalCost = maxTotalCost;
        this.reader = new CountingReader(repository.newObjectReader());
        this.formatter = new DiffFormatter(DisabledOutputStream.INSTANCE);
        formatter.setReader(reader, repository.getConfig());
        formatter.setDetectRenames(true);
        formatter.getRenameDetector().setRenameLimit(MAX_COMPARED_FILES);
        formatter.setProgressMonitor(new Interruption());
    }

    /** The changes between two trees within {@code bounds}, or empty when finding the renames costs too much. */
    Optional<List<DiffEntry>> changes(RevTree before, RevTree after, TreeFilter bounds) throws IOException {
        commitCost = 0;
        interrupted = false;
        formatter.setPathFilter(bounds);
        List<DiffEntry> changes = formatter.scan(before, after);
        totalCost += commitCost;
        return interrupted ? Optional.empty() : Optional.of(changes);
    }

    private void spend(long cost) {
        commitCost = OpenTrees.add(commitCost, cost, maxCommitCost);
    }

    /** Test seam: what the last commit cost. */
    long lastCost() {
        return commitCost;
    }

    @Override
    public void close() {
        formatter.close();
        reader.close();
    }

    /** JGit asks before each comparison whether it must go on. */
    private final class Interruption extends EmptyProgressMonitor {
        @Override
        public boolean isCancelled() {
            spend(PAIR_COST);
            interrupted |= commitCost > maxCommitCost || totalCost + commitCost > maxTotalCost;
            return interrupted;
        }
    }

    private final class CountingReader extends ObjectReader.Filter {
        private final ObjectReader delegate;

        private CountingReader(ObjectReader delegate) {
            this.delegate = delegate;
        }

        @Override
        protected ObjectReader delegate() {
            return delegate;
        }

        @Override
        public ObjectReader newReader() {
            return new CountingReader(delegate.newReader());
        }

        @Override
        public ObjectLoader open(AnyObjectId id, int type) throws IOException {
            ObjectLoader loader = super.open(id, type);
            if (type != Constants.OBJ_TREE) {
                spend(OBJECT_COST);
                spend(loader.getSize());
            }
            return loader;
        }
    }
}
