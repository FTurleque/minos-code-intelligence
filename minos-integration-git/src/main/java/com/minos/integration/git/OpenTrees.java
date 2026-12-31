package com.minos.integration.git;

import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.TreeWalk;

import java.io.IOException;
import java.util.Arrays;

/**
 * What the trees one walk holds open weigh together: that of the directory it is in and of every directory above, on
 * each side it compares. The sum is known, and bounded, before a tree is read. One instance serves one walk.
 */
final class OpenTrees {

    /** The bytes of every tree open at once: about 400 000 entries. */
    static final long MAX_BYTES = 16L * 1024 * 1024;

    private long[] heldAtDepth = new long[16];
    private long readBytes;

    /** Opens the trees the walk starts from; a {@code null} one is absent. Answers whether they fit. */
    boolean openRoots(ObjectReader reader, AnyObjectId... trees) throws IOException {
        long bytes = 0;
        for (AnyObjectId tree : trees) {
            if (tree != null) bytes = add(bytes, reader.getObjectSize(tree, Constants.OBJ_TREE), MAX_BYTES);
        }
        return hold(0, bytes);
    }

    /** Counts the trees of the directory {@code walk} is at, which it is about to enter. Answers whether they fit. */
    boolean open(TreeWalk walk) throws IOException {
        long bytes = 0;
        for (int tree = 0; tree < walk.getTreeCount(); tree++) {
            if (walk.getRawMode(tree) == FileMode.TYPE_TREE
                    && walk.getTree(tree, AbstractTreeIterator.class) instanceof CanonicalTreeParser) {
                bytes = add(bytes,
                        walk.getObjectReader().getObjectSize(walk.getObjectId(tree), Constants.OBJ_TREE), MAX_BYTES);
            }
        }
        return hold(walk.getDepth() + 1, bytes);
    }

    /**
     * {@code total + size}, or {@code maximum + 1} beyond {@code maximum}. A size a repository declares may be any number:
     * a negative one is beyond the maximum too.
     */
    static long add(long total, long size, long maximum) {
        return size < 0 || size > maximum - total ? maximum + 1 : total + size;
    }

    /** The bytes of every tree opened so far, still open or not. */
    long readBytes() {
        return readBytes;
    }

    private boolean hold(int depth, long bytes) {
        if (depth == heldAtDepth.length) heldAtDepth = Arrays.copyOf(heldAtDepth, depth * 2);
        heldAtDepth[depth] = add(bytes, depth == 0 ? 0 : heldAtDepth[depth - 1], MAX_BYTES);
        readBytes += bytes;
        return heldAtDepth[depth] <= MAX_BYTES;
    }
}
