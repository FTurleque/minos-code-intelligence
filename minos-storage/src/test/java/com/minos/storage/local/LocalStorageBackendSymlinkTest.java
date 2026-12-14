package com.minos.storage.local;

import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalStorageBackendSymlinkTest {

    @Test
    void rejectsEverySymlinkedImmediateStorageNamespace(@TempDir Path temp) throws Exception {
        for (String namespace : List.of(
                "registry",
                "symbol-snapshots",
                "index-state",
                "fingerprint-snapshots",
                "semantic-index",
                "runtime-observations")) {
            Path fixture = temp.resolve(namespace);
            Path home = Files.createDirectories(fixture.resolve("home"));
            Path outside = Files.createDirectories(fixture.resolve("outside"));
            TestSymbolicLinks.createOrSkip(home.resolve(namespace), outside);

            IOException rejected = assertThrows(IOException.class, () -> new LocalStorageBackend(home));
            assertTrue(rejected.getMessage().contains("symbolic link"),
                    () -> namespace + " was rejected for the wrong reason: " + rejected.getMessage());
        }
    }
}
