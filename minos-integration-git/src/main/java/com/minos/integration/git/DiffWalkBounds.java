package com.minos.integration.git;

import org.eclipse.jgit.errors.StopWalkException;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;

/**
 * Keeps the changed entries of one walk over the trees of a commit, and bounds what this walk costs. A walk only hands
 * over the files it accepts, so counting those says nothing of the entries it passes over: every entry seen here takes
 * its part of the budget, with the length of its path, whether it is kept or not, and the walk ends once the budget is
 * spent. It also ends once more changes were left out than one commit may have: the diff is then too large, whatever
 * remains.
 *
 * <p>A changed entry whose path is certainly beyond the limit is left out before a string is made of it. Git stores
 * bytes, and no character takes more than three bytes of UTF-8 per UTF-16 unit: a path within three bytes per allowed
 * character may still be too long, which {@link RetainedActivity} decides on its characters.</p>
 *
 * <p>One instance serves one walk.</p>
 */
final class DiffWalkBounds extends TreeFilter {

    /** A changed directory is read from the object store, where another entry is only stepped over. */
    static final int DIRECTORY_COST = 50;
    /** The bytes read, of a path or of a message, that cost as much as one entry. */
    static final int BYTES_PER_COST = 32;
    private static final long MAX_BYTES_PER_CHAR = 3;

    private final long maxPathBytes;
    private final int maxChanges;
    private final long maxCost;
    private long cost;
    private int changesLeftOut;
    private boolean exhausted;

    DiffWalkBounds(int maxPathChars, int maxChanges, long maxCost) {
        this.maxPathBytes = maxPathChars * MAX_BYTES_PER_CHAR;
        this.maxChanges = maxChanges;
        this.maxCost = maxCost;
    }

    /** What the walk cost so far, the entry that ended it included. */
    long cost() {
        return cost;
    }

    /** The changed entries whose path is too long to be read, a directory counting for one. */
    int changesLeftOut() {
        return changesLeftOut;
    }

    /** Whether the walk ended before the trees did. */
    boolean exhausted() {
        return exhausted;
    }

    @Override
    public boolean include(TreeWalk walker) throws IOException {
        boolean changed = ANY_DIFF.include(walker);
        boolean readable = walker.getPathLength() <= maxPathBytes;
        cost += (changed && readable && walker.isSubtree() ? DIRECTORY_COST : 1)
                + walker.getPathLength() / BYTES_PER_COST;
        if (changed && !readable) changesLeftOut++;
        if (cost > maxCost || changesLeftOut > maxChanges) {
            exhausted = true;
            throw StopWalkException.INSTANCE;
        }
        return changed && readable;
    }

    @Override
    public boolean shouldBeRecursive() {
        return false;
    }

    /** The same filter: the budget is that of the walk, whichever copy of the filter serves it. */
    @Override
    public TreeFilter clone() {
        return this;
    }
}
