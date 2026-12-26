package com.minos.impact;

import com.minos.registry.RegisteredProject;

import java.io.IOException;
import java.util.List;

/** Finds the files that changed since a snapshot was indexed. */
@FunctionalInterface
public interface ChangedFilesSource {

    /**
     * Compares the tree of {@code project} with the reference kept for {@code snapshotId}, and for no other snapshot.
     *
     * @throws ChangedFilesUnavailableException when there is nothing to compare: not an empty list of changes
     */
    ChangedFiles changedSince(RegisteredProject project, String snapshotId) throws IOException;

    /**
     * Project-relative paths, each list in path order.
     *
     * @param indexed     indexed files that were modified or removed
     * @param added       files the index has never seen
     * @param complete    whether the lists name every change
     * @param limitations what bounds the comparison
     */
    record ChangedFiles(List<String> indexed, List<String> added, boolean complete, List<String> limitations) {
        public ChangedFiles {
            indexed = List.copyOf(indexed);
            added = List.copyOf(added);
            limitations = List.copyOf(limitations);
        }
    }
}
