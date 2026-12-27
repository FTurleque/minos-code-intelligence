package com.minos.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * On Windows, a path segment that the system rewrites (it ends with a dot or a space) is refused before any disk
 * access under the root. Every other name stays readable, and so do these names on a system that keeps them.
 */
class ConfinedFileOpenerRewrittenNameTest {

    private static final List<Path> ENDING_WITH_A_DOT = List.of(
            Path.of("notes."),
            Path.of("..."),
            Path.of("pkg.", "Main.java"),
            Path.of("...", "Main.java"),
            Path.of("src", "...", "Main.java"),
            Path.of("src", "pkg.", "sub", "Main.java"),
            Path.of("src", "pkg", "notes."));

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aSegmentEndingWithADotIsRefusedBeforeAnyRead(@TempDir Path root) throws Exception {
        for (Path relative : ENDING_WITH_A_DOT) {
            CountingPathReads reads = new CountingPathReads();

            assertThrows(ConfinedFileOpener.ConfinementException.class,
                    () -> ConfinedFileOpener.openConfinedRegularFile(root, relative, () -> { }, reads).close(),
                    relative::toString);

            assertEquals(List.of(), reads.attributes(), "no attribute is read");
            assertEquals(List.of(root), reads.realPaths(), "only the root is resolved");
        }
    }

    @Test
    void theRuleCoversEverySegmentTheFileIncluded() {
        for (Path relative : ENDING_WITH_A_DOT) {
            assertThrows(ConfinedFileOpener.ConfinementException.class,
                    () -> ConfinedFileOpener.requireNoRewrittenSegment(relative), relative::toString);
        }
    }

    /** Windows itself refuses to build such a path from a text, so the rule is given one where that is possible. */
    @Test
    @EnabledOnOs(OS.LINUX)
    void theRuleCoversATrailingSpace() {
        for (Path relative : List.of(Path.of("notes "), Path.of("pkg ", "Main.java"), Path.of("src", "pkg. ", "a"))) {
            assertThrows(ConfinedFileOpener.ConfinementException.class,
                    () -> ConfinedFileOpener.requireNoRewrittenSegment(relative), relative::toString);
        }
    }

    @Test
    void aDotOrASpaceElsewhereInANameIsStillRead(@TempDir Path root) throws Exception {
        for (Path relative : List.of(
                Path.of(".env.example"),
                Path.of("..hidden"),
                Path.of("a.b.c"),
                Path.of("with space.txt"),
                Path.of(".config.d", "my dir", "a .b"))) {
            write(root, relative);

            assertDoesNotThrow(() -> ConfinedFileOpener.requireNoRewrittenSegment(relative), relative::toString);
            assertEquals("content", read(root, relative));
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aNameEndingWithADotOrASpaceIsReadWhereTheSystemKeepsIt(@TempDir Path root) throws Exception {
        for (Path relative : List.of(Path.of("notes."), Path.of("notes "), Path.of("pkg.", "...", "Main.java"))) {
            write(root, relative);

            assertEquals("content", read(root, relative));
            assertDoesNotThrow(() -> ConfinedFileOpener.openAndVerifyWhileHeld(
                    root.toRealPath(), relative, () -> { }, ConfinedFileOpener.PLATFORM_READS).close());
        }
    }

    private static void write(Path root, Path relative) throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "content", StandardCharsets.UTF_8);
    }

    private static String read(Path root, Path relative) throws IOException {
        try (SeekableByteChannel channel = ConfinedFileOpener.openConfinedRegularFile(root, relative)) {
            return new String(Channels.newInputStream(channel).readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
