package com.minos.storage.local.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * An active pointer that cannot be read fails the opening of the active snapshot with a message that names the
 * {@code active.pointer} file, never its path, and never falls back to another snapshot.
 */
class ActivePointerCorruptionTest {
    private static final UUID PROJECT = UUID.fromString("11111111-2222-3333-4444-555555555555");
    /** Offset of the length of the first string of the pointer, after its magic and its version. */
    private static final int SNAPSHOT_ID_LENGTH_OFFSET = 8;

    @Test
    void anEmptyPointerIsRefused(@TempDir Path root) throws Exception {
        Files.write(publishedPointer(root), new byte[0]);

        assertRefusal("truncated active snapshot pointer (active.pointer)", root);
    }

    @Test
    void aPointerCutInTheMiddleIsRefused(@TempDir Path root) throws Exception {
        Path pointer = publishedPointer(root);
        byte[] bytes = Files.readAllBytes(pointer);
        Files.write(pointer, Arrays.copyOf(bytes, bytes.length / 2));

        assertRefusal("truncated active snapshot pointer (active.pointer)", root);
    }

    @Test
    void aPointerOfAnUnknownVersionIsRefused(@TempDir Path root) throws Exception {
        overwriteInt(publishedPointer(root), 4, 99);

        assertRefusal("unsupported active snapshot pointer version: 99 (active.pointer)", root);
    }

    @Test
    void aPointerWithTrailingBytesIsRefused(@TempDir Path root) throws Exception {
        Path pointer = publishedPointer(root);
        byte[] bytes = Files.readAllBytes(pointer);
        Files.write(pointer, Arrays.copyOf(bytes, bytes.length + 1));

        assertRefusal("unexpected trailing data in active snapshot pointer (active.pointer)", root);
    }

    @Test
    void aPointerWithAnotherMagicOrAnInvalidFieldIsRefused(@TempDir Path root) throws Exception {
        Path pointer = publishedPointer(root);
        byte[] bytes = Files.readAllBytes(pointer);

        overwriteInt(pointer, 0, 0);
        assertRefusal("invalid active snapshot pointer magic (active.pointer)", root);

        Files.write(pointer, bytes);
        overwriteInt(pointer, SNAPSHOT_ID_LENGTH_OFFSET, -1);
        assertRefusal("snapshotId must not be blank (active.pointer)", root);
    }

    @Test
    void aPointerThatIsNotARegularFileIsRefused(@TempDir Path root) throws Exception {
        Path pointer = publishedPointer(root);
        Files.delete(pointer);
        Files.createDirectory(pointer);

        assertRefusal("active snapshot pointer must be a regular file (active.pointer)", root);
    }

    private static Path publishedPointer(Path root) throws IOException {
        FileSymbolSnapshotStore store = new FileSymbolSnapshotStore(root);
        store.publish(PROJECT, "first", SnapshotPublishChild.symbols(PROJECT, "first", 3));
        store.publish(PROJECT, "second", SnapshotPublishChild.symbols(PROJECT, "second", 3));
        return root.resolve(PROJECT.toString()).resolve("active.pointer");
    }

    private static void overwriteInt(Path pointer, int offset, int value) throws IOException {
        byte[] bytes = Files.readAllBytes(pointer);
        ByteBuffer.wrap(bytes).putInt(offset, value);
        Files.write(pointer, bytes);
    }

    private static void assertRefusal(String message, Path root) throws IOException {
        FileSymbolSnapshotStore store = new FileSymbolSnapshotStore(root);
        IOException failure = assertThrows(IOException.class, () -> store.loadActiveKnowledge(PROJECT));
        assertEquals(message, failure.getMessage());
        assertFalse(failure.getMessage().contains(root.toString()), "no path in the refusal");
    }
}
