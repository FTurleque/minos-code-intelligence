package com.minos.application;

import java.util.List;
import java.util.Objects;

/**
 * Whether the files of a project still are those of its active snapshot. Not knowing is an answer of its own: it has
 * no count, so a reader can never take it for an unchanged tree.
 */
public sealed interface SnapshotFreshness {

    /**
     * The answer may be reused for a few seconds, counted from the end of the read. A file read at the start of a long
     * read is older than that: the text dates the end of the read, never the state of every file.
     */
    String REUSE_LIMITATION = "FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO";

    /** What bounds the answer; the same on every answer. */
    default List<String> limitations() {
        return List.of(REUSE_LIMITATION);
    }

    /** Why the comparison cannot be made. */
    enum UnknownReason {
        NO_ACTIVE_SNAPSHOT,
        /** No fingerprint was kept for the active snapshot: imported, or indexed while a file was changing. */
        NO_FINGERPRINT_BASELINE,
        FINGERPRINT_BASELINE_UNREADABLE,
        PROJECT_ROOT_UNAVAILABLE
    }

    /**
     * The tree was compared with the fingerprint of the active snapshot.
     *
     * @param buildDefinitionChanged whether a build descriptor is among the changes
     * @param changedFiles           added, modified and removed paths, relative to the root, in path order and cut at
     *                               the requested limit; the counts are never cut
     */
    record Compared(
            String snapshotId,
            int addedCount,
            int modifiedCount,
            int removedCount,
            boolean buildDefinitionChanged,
            List<String> changedFiles,
            boolean truncated
    ) implements SnapshotFreshness {
        public Compared {
            Objects.requireNonNull(snapshotId, "snapshotId");
            changedFiles = List.copyOf(changedFiles);
        }

        public boolean stale() {
            return addedCount + modifiedCount + removedCount > 0;
        }

        /** The same comparison with at most {@code limit} paths. */
        Compared limitedTo(int limit) {
            return changedFiles.size() <= limit ? this : new Compared(snapshotId, addedCount, modifiedCount,
                    removedCount, buildDefinitionChanged, changedFiles.subList(0, limit), true);
        }
    }

    /** Nothing was compared. */
    record Unknown(UnknownReason reason) implements SnapshotFreshness {
        public Unknown {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
