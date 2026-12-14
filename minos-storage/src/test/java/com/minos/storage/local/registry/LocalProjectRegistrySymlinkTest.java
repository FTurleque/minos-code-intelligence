package com.minos.storage.local.registry;

import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalProjectRegistrySymlinkTest {

    @Test
    void directRegistryConstructionRejectsSymlinkedStorageRoot(@TempDir Path temp) throws Exception {
        Path outside = Files.createDirectories(temp.resolve("outside"));
        Path root = temp.resolve("registry");
        TestSymbolicLinks.createOrSkip(root, outside);

        assertThrows(IOException.class, () -> new LocalProjectRegistry(root));
    }
}
