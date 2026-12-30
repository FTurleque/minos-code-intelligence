package com.minos.integration.git;

import org.eclipse.jgit.errors.StopWalkException;
import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;

/**
 * Keeps the changed entries of one walk over the trees of a commit, and bounds what this walk costs. A walk only hands
 * over the files it accepts, so counting those says nothing of the entries it passes over: every entry seen here takes
 * its part of the budget, with the length of its path, whether it is kept or not, and the walk ends once the budget is
 * spent. It also ends once more changes were left out than one commit may have: the diff is then too large, whatever
 * remains. The trees are weighed too, before they are read: together while they are open, by {@link OpenTrees}, and over
 * the whole walk.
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
    /** The bytes of the trees one walk may read. */
    static final long MAX_TREE_BYTES = 256L * 1024 * 1024;
    private static final long MAX_BYTES_PER_CHAR = 3;

    private final long maxPathBytes;
    private final int maxChanges;
    private final long maxCost;
    /** {@code null} for a second walk over trees that were already weighed. */
    private final OpenTrees openTrees;
    private long cost;
    private int changesLeftOut;
    private boolean exhausted;

    DiffWalkBounds(int maxPathChars, int maxChanges, long maxCost) {
        this.maxPathBytes = maxPathChars * MAX_BYTES_PER_CHAR;
        this.maxChanges = maxChanges;
        this.maxCost = maxCost;
        this.openTrees = new OpenTrees();
    }

    private DiffWalkBounds(DiffWalkBounds first) {
        this.maxPathBytes = first.maxPathBytes;
        this.maxChanges = first.maxChanges;
        this.maxCost = first.maxCost;
        this.openTrees = null;
        // A second walk spends its own budget from the start.
        this.cost = 0;
        this.changesLeftOut = 0;
        this.exhausted = false;
    }

    /** The bounds of a second walk over the trees this one walked to the end: their weight is known to fit. */
    DiffWalkBounds forTheSameTrees() {
        return new DiffWalkBounds(this);
    }

    /** Counts the trees the walk starts from, before they are read; answers {@code false} when they are too large. */
    boolean openRoots(ObjectReader reader, AnyObjectId... trees) throws IOException {
        exhausted = !openTrees.openRoots(reader, trees);
        return !exhausted;
    }

    /** What the walk cost so far, the entry that ended it included. */
    long cost() {
        return cost;
    }

    /** The bytes of the trees the walk read. */
    long treeBytes() {
        return openTrees.readBytes();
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
        boolean entered = changed && readable && walker.isSubtree();
        cost += (entered ? DIRECTORY_COST : 1) + walker.getPathLength() / BYTES_PER_COST;
        if (changed && !readable) changesLeftOut++;
        boolean fits = !entered || openTrees == null
                || openTrees.open(walker) && openTrees.readBytes() <= MAX_TREE_BYTES;
        if (!fits || cost > maxCost || changesLeftOut > maxChanges) {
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
