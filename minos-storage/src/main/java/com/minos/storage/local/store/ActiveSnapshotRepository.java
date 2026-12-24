package com.minos.storage.local.store;

import com.minos.storage.codec.SnapshotBinaryPrimitives;
import com.minos.io.PrivateLocalStorage;
import com.minos.io.ConfinedFileOpener;
import com.minos.store.SnapshotDescriptor;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Owns the historical active.pointer binary format and its atomic promotion. */
public final class ActiveSnapshotRepository {

    public static final int FORMAT_VERSION_V1 = 1;
    public static final int FORMAT_VERSION_V2 = 2;
    /**
     * A pointer to a V3 snapshot (ADR 0046). The pointer field names the snapshot format; from V2 on, the
     * pointer layout is the same, so V1 and V2 pointers keep their exact bytes and stay readable.
     */
    public static final int FORMAT_VERSION_V3 = 3;

    private static final int POINTER_MAGIC = 0x4D4E4150;
    private static final int MAX_SYMBOLS = 10_000_000;
    private static final int MAX_OCCURRENCES = 100_000_000;
    private static final int MAX_RELATIONSHIPS = 100_000_000;
    private static final String ACTIVE_FILE = "active.pointer";

    private final SnapshotRepository repository;

    public ActiveSnapshotRepository(SnapshotRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Optional<SnapshotDescriptor> read(UUID projectId) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        Path pointerFile = repository.projectDirectory(projectId).resolve(ACTIVE_FILE);
        if (!Files.exists(pointerFile, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        if (Files.isSymbolicLink(pointerFile)
                || !Files.isRegularFile(pointerFile, LinkOption.NOFOLLOW_LINKS)) {
            throw refusal("active snapshot pointer must be a regular file", null);
        }
        return Optional.of(readPointer(pointerFile));
    }

    public void promote(UUID projectId, SnapshotDescriptor descriptor) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(descriptor, "descriptor");
        Path temporary = repository.createTemporaryPointer(projectId);
        try {
            writePointer(temporary, descriptor);
            repository.replaceActivePointer(projectId, temporary, ACTIVE_FILE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public String activeFileName() {
        return ACTIVE_FILE;
    }

    private static void writePointer(Path file, SnapshotDescriptor pointer) throws IOException {
        try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(
                PrivateLocalStorage.openPrivateOutputStream(file)
        ))) {
            output.writeInt(POINTER_MAGIC);
            output.writeInt(pointer.formatVersion());
            SnapshotBinaryPrimitives.writeString(output, pointer.snapshotId());
            SnapshotBinaryPrimitives.writeString(output, pointer.fileName());
            SnapshotBinaryPrimitives.writeString(output, pointer.sha256());
            output.writeInt(pointer.symbolCount());
            if (pointer.formatVersion() >= FORMAT_VERSION_V2) {
                output.writeInt(pointer.occurrenceCount());
                output.writeInt(pointer.relationshipCount());
            }
        }
    }

    /** Every refusal of the content of the pointer, whatever primitive raises it, names the pointer file. */
    private static SnapshotDescriptor readPointer(Path file) throws IOException {
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(file)
        ))) {
            try {
                return decode(input);
            } catch (EOFException exception) {
                throw refusal("truncated active snapshot pointer", exception);
            } catch (IOException exception) {
                throw refusal(exception.getMessage(), exception);
            }
        }
    }

    private static SnapshotDescriptor decode(DataInputStream input) throws IOException {
        int version = SnapshotBinaryPrimitives.readHeaderVersion(input, POINTER_MAGIC, "active snapshot pointer");
        if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION_V2 && version != FORMAT_VERSION_V3) {
            throw new IOException("unsupported active snapshot pointer version: " + version);
        }
        SnapshotDescriptor pointer = new SnapshotDescriptor(
                version,
                SnapshotBinaryPrimitives.readRequiredString(input, "snapshotId"),
                SnapshotBinaryPrimitives.readRequiredString(input, "fileName"),
                SnapshotBinaryPrimitives.readRequiredString(input, "sha256"),
                SnapshotBinaryPrimitives.readCount(input, MAX_SYMBOLS, "symbol count"),
                version >= FORMAT_VERSION_V2
                        ? SnapshotBinaryPrimitives.readCount(input, MAX_OCCURRENCES, "occurrence count")
                        : 0,
                version >= FORMAT_VERSION_V2
                        ? SnapshotBinaryPrimitives.readCount(input, MAX_RELATIONSHIPS, "relationship count")
                        : 0
        );
        if (input.read() != -1) {
            throw new IOException("unexpected trailing data in active snapshot pointer");
        }
        return pointer;
    }

    /** A refusal that tells the operator which file is at fault: its name alone, never its path. */
    private static IOException refusal(String reason, IOException cause) {
        return new IOException(reason + " (" + ACTIVE_FILE + ")", cause);
    }
}
