package com.minos.storage.local.store;

import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

class FileRuntimeObservationStoreSymlinkTest {

    @Test
    void rejectsSymlinkedStoreRoot(@TempDir Path temp) throws Exception {
        Path outside = Files.createDirectories(temp.resolve("outside"));
        Path root = temp.resolve("runtime-observations");
        TestSymbolicLinks.createOrSkip(root, outside);

        assertThrows(IOException.class, () -> new FileRuntimeObservationStore(root));
    }

    @Test
    void rejectsSymlinkedProjectLockLeaf(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("runtime-observations");
        FileRuntimeObservationStore store = new FileRuntimeObservationStore(root);
        UUID projectId = UUID.randomUUID();
        Path project = Files.createDirectories(root.resolve(projectId.toString()));
        Path outside = Files.writeString(temp.resolve("outside.lock"), "outside");
        TestSymbolicLinks.createOrSkip(project.resolve(".lock"), outside);

        assertThrows(IOException.class, () -> store.list(projectId));
    }

    @Test
    void rejectsSymlinkedSessionLeaf(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("runtime-observations");
        FileRuntimeObservationStore store = new FileRuntimeObservationStore(root);
        UUID projectId = UUID.randomUUID();
        Path project = Files.createDirectories(root.resolve(projectId.toString()));
        Path outside = Files.writeString(temp.resolve("outside.mrt"), "outside");
        TestSymbolicLinks.createOrSkip(project.resolve("session-fixture.mrt"), outside);

        assertThrows(IOException.class, () -> store.list(projectId));
    }
}
