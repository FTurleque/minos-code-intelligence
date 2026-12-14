package com.minos.storage.local.orchestration;

import com.minos.testsupport.TestSymbolicLinks;
import com.minos.orchestration.IndexStateStoreException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

class FileIndexStateStorePartitionSymlinkTest {

    @Test
    void listRunsRejectsSymlinkedProjectPartition(@TempDir Path temp) throws Exception {
        Path stateRoot = temp.resolve("index-state");
        FileIndexStateStore store = new FileIndexStateStore(stateRoot);
        UUID projectId = UUID.randomUUID();
        Path outside = Files.createDirectories(temp.resolve("outside"));
        TestSymbolicLinks.createOrSkip(stateRoot.resolve("runs").resolve(projectId.toString()), outside);

        assertThrows(IndexStateStoreException.class, () -> store.listRuns(projectId));
    }

    @Test
    void locatorMigrationRejectsSymlinkedProjectPartition(@TempDir Path temp) throws Exception {
        Path stateRoot = temp.resolve("index-state");
        new FileIndexStateStore(stateRoot);
        Files.deleteIfExists(stateRoot.resolve("runs/.by-id/v1.ready"));
        UUID projectId = UUID.randomUUID();
        Path outside = Files.createDirectories(temp.resolve("outside-migration"));
        TestSymbolicLinks.createOrSkip(stateRoot.resolve("runs").resolve(projectId.toString()), outside);

        assertThrows(IOException.class, () -> new FileIndexStateStore(stateRoot));
    }
}
