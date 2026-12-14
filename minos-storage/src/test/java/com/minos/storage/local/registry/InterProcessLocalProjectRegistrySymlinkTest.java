package com.minos.storage.local.registry;

import com.minos.testsupport.TestSymbolicLinks;
import com.minos.registry.RegisteredProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import static org.junit.jupiter.api.Assertions.assertThrows;

class InterProcessLocalProjectRegistrySymlinkTest {

    @Test
    void rejectsSymlinkedRegistryRoot(@TempDir Path temp) throws Exception {
        Path outside = Files.createDirectories(temp.resolve("outside"));
        Path root = temp.resolve("registry");
        TestSymbolicLinks.createOrSkip(root, outside);

        assertThrows(IOException.class, () -> new InterProcessLocalProjectRegistry(root));
    }

    @Test
    void rejectsSymlinkedRegistryLock(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("registry");
        InterProcessLocalProjectRegistry registry = new InterProcessLocalProjectRegistry(root);
        Path outside = Files.writeString(temp.resolve("outside.lock"), "outside");
        TestSymbolicLinks.createOrSkip(root.resolve(".registry.lock"), outside);
        Path project = Files.createDirectories(temp.resolve("project"));

        assertThrows(IOException.class, () -> registry.registerProject(project, "fixture"));
    }

    @Test
    void rejectsSymlinkedProjectMetadataBeforeDelegateCanReadIt(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("registry");
        InterProcessLocalProjectRegistry registry = new InterProcessLocalProjectRegistry(root);
        Path project = Files.createDirectories(temp.resolve("project"));
        RegisteredProject registered = registry.registerProject(project, "fixture");
        Path metadata = root.resolve("projects").resolve(registered.id() + ".properties");
        Path outside = temp.resolve("outside.properties");
        Files.move(metadata, outside, StandardCopyOption.REPLACE_EXISTING);
        TestSymbolicLinks.createOrSkip(metadata, outside);

        assertThrows(IOException.class, () -> registry.findProject(registered.id()));
    }
}
