package com.minos.storage.codec;

import com.minos.io.ConfinedFileOpener;
import com.minos.io.Sha256;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.SnapshotDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/** Checksum and metadata verification kept separate from snapshot encoding and file publication. */
public final class SnapshotIntegrityService {

    static final String ACTIVE_SNAPSHOT_LABEL = "active symbol snapshot";
    private static final HexFormat HEX = HexFormat.of();

    public String checksum(Path file) throws IOException {
        Objects.requireNonNull(file, "file");
        if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("snapshot checksum source must be a regular file");
        }
        MessageDigest digest = Sha256.newDigest();
        try (InputStream input = new DigestInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(file), digest)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        return HEX.formatHex(digest.digest());
    }

    /** Preserves the historical snapshot-id hashing used in published file names. */
    public String logicalIdHash(String value) {
        Objects.requireNonNull(value, "value");
        MessageDigest digest = Sha256.newDigest();
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            digest.update((byte) (current >>> 8));
            digest.update((byte) current);
        }
        return HEX.formatHex(digest.digest());
    }

    public void verifyChecksum(Path file, String expectedChecksum) throws IOException {
        requireChecksum(checksum(file), expectedChecksum);
    }

    /** The one refusal of content whose SHA-256 is not the expected one, however the hash was computed. */
    static void requireChecksum(String actualChecksum, String expectedChecksum) throws IOException {
        requireChecksum(actualChecksum, expectedChecksum, ACTIVE_SNAPSHOT_LABEL);
    }

    /** As {@link #requireChecksum(String, String)}, naming in the refusal the snapshot that was read. */
    static void requireChecksum(String actualChecksum, String expectedChecksum, String label) throws IOException {
        Objects.requireNonNull(expectedChecksum, "expectedChecksum");
        if (!expectedChecksum.equals(actualChecksum)) {
            throw new IOException(label + " checksum mismatch");
        }
    }

    public void verifyMetadata(
            CodeKnowledgeSnapshot snapshot,
            UUID projectId,
            SnapshotDescriptor descriptor
    ) throws IOException {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(descriptor, "descriptor");
        if (!snapshot.projectId().equals(projectId)) {
            throw new IOException("active snapshot belongs to another project");
        }
        if (!snapshot.snapshotId().equals(descriptor.snapshotId())) {
            throw new IOException("active snapshot id does not match its pointer");
        }
        if (snapshot.symbols().size() != descriptor.symbolCount()) {
            throw new IOException("active snapshot symbol count does not match its pointer");
        }
        if (snapshot.occurrences().size() != descriptor.occurrenceCount()) {
            throw new IOException("active snapshot occurrence count does not match its pointer");
        }
        if (snapshot.relationships().size() != descriptor.relationshipCount()) {
            throw new IOException("active snapshot relationship count does not match its pointer");
        }
    }

}
