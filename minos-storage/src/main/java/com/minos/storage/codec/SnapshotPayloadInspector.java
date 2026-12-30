package com.minos.storage.codec;

import com.minos.io.ConfinedFileOpener;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.UUID;

/**
 * What a stored snapshot file says about itself before a snapshot is built from it. A snapshot file has no counts in
 * its header, each one precedes its list, and no pointer describes a historical file: its counts, which its estimated
 * weight needs, are read by a pass that builds no entity.
 */
public final class SnapshotPayloadInspector {

    private static final String RETAINED_SNAPSHOT_LABEL = "retained snapshot";

    private SnapshotPayloadInspector() {
    }

    /** The fields that precede the symbols. They are not authenticated: only a verified read proves them. */
    public record Header(int formatVersion, UUID projectId, String snapshotId) { }

    /** How many entities of each kind a payload holds. */
    public record EntityCounts(int symbols, int occurrences, int relationships) { }

    /** Reads the header alone, whatever the format; no symbol is decoded. */
    public static Header header(Path file, SnapshotLimits limits) throws IOException {
        int version = KnowledgeSnapshotCodecs.formatVersionOf(file, limits);
        SnapshotStringEncoding encoding = SnapshotBinaryCodecSupport.stringEncoding(version);
        try (DataInputStream stream = new DataInputStream(
                new BufferedInputStream(ConfinedFileOpener.openRegularFileNoFollow(file)))) {
            SnapshotInput input = new SnapshotInput(stream, encoding);
            SnapshotBinaryCodecSupport.requireHeader(input, version, RETAINED_SNAPSHOT_LABEL);
            return new Header(version, new UUID(input.readLong(), input.readLong()),
                    input.readRequiredString("snapshotId"));
        } catch (EOFException exception) {
            throw new IOException("truncated snapshot header", exception);
        }
    }

    /**
     * Counts the entities of {@code file} and refuses it unless its SHA-256 is {@code expectedSha256}. The fields are
     * skipped, not decoded: whatever the entities hold, this pass only needs a buffer, so it takes no reservation on
     * the view budget. It validates nothing but the layout; the decoding that follows does.
     */
    public static EntityCounts countVerified(Path file, int formatVersion, String expectedSha256, SnapshotLimits limits)
            throws IOException {
        SnapshotBinaryCodecSupport.requireSnapshotFileSize(file, limits.maxPersistedBytes());
        SnapshotStringEncoding encoding = SnapshotBinaryCodecSupport.stringEncoding(formatVersion);
        try (InputStream source = ConfinedFileOpener.openRegularFileNoFollow(file)) {
            return SnapshotBinaryCodecSupport.readVerified(source, expectedSha256, RETAINED_SNAPSHOT_LABEL,
                    limits.maxPersistedBytes(), stream -> new SnapshotEntityCounter(stream, encoding)
                            .count(formatVersion));
        }
    }
}
