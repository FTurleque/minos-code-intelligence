package com.minos.context;

import java.util.List;
import java.util.Objects;

/**
 * Lines of a file that carries symbols in the active snapshot, with the snapshot that proved it. The snapshot says that
 * the file is indexed, never what it contained: the content is the one of the disk, which {@link #limitations()} states.
 */
public record IndexedSource(SourceExcerpt source, String snapshotId) {

    /** The file may have changed since it was indexed, and nothing here compares the two. */
    public static final String READ_FROM_DISK_LIMITATION = "SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE";

    public IndexedSource {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(snapshotId, "snapshotId");
    }

    public List<String> limitations() {
        return List.of(READ_FROM_DISK_LIMITATION);
    }
}
