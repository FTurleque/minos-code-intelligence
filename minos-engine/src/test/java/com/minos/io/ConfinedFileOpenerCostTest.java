package com.minos.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cost of a confined open where the platform has no directory handles, counted in file system reads rather than in time.
 *
 * <p>Resolving a real path is by far the most expensive of these reads on Windows, so its count must not grow with
 * the depth of the file. The look at each parent, which carries the refusals, must stay.</p>
 */
class ConfinedFileOpenerCostTest {

    private static final int DEEP = 12;

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aDeepFileCostsAsManyRealPathsAsAShallowOne(@TempDir Path root) throws Exception {
        assertSameRealPathCount(root, ConfinedFileOpener::openConfinedRegularFile);
    }

    @Test
    void theFallbackResolvesAsManyRealPathsWhateverTheDepth(@TempDir Path root) throws Exception {
        assertSameRealPathCount(root.toRealPath(), ConfinedFileOpener::openAndVerifyWhileHeld);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void eachParentIsLookedAtOnceBeforeTheOpenAndOnceAfter(@TempDir Path root) throws Exception {
        assertParentsReadBeforeAndAfter(root.toRealPath(), ConfinedFileOpener::openConfinedRegularFile);
    }

    @Test
    void theFallbackLooksAtEachParentOnceBeforeTheOpenAndOnceAfter(@TempDir Path root) throws Exception {
        assertParentsReadBeforeAndAfter(root.toRealPath(), ConfinedFileOpener::openAndVerifyWhileHeld);
    }

    private static void assertSameRealPathCount(Path root, Opening opening) throws IOException {
        CountingPathReads shallow = new CountingPathReads();
        opening.open(root, fileAtDepth(root, 1), () -> { }, shallow).close();
        CountingPathReads deep = new CountingPathReads();
        opening.open(root, fileAtDepth(root, DEEP), () -> { }, deep).close();

        assertTrue(!shallow.realPaths().isEmpty(), "the real path of the file must still be compared with the root");
        assertEquals(shallow.realPaths().size(), deep.realPaths().size(),
                "the number of resolved real paths must not depend on the depth of the file");
    }

    private static void assertParentsReadBeforeAndAfter(Path root, Opening opening) throws IOException {
        Path relative = fileAtDepth(root, DEEP);
        List<Path> parents = parentsOf(root, relative);
        CountingPathReads reads = new CountingPathReads();
        List<Path> beforeOpen = new ArrayList<>();

        opening.open(root, relative, () -> {
            beforeOpen.addAll(reads.attributes());
            reads.forgetAttributes();
        }, reads).close();

        assertEquals(parents, beforeOpen, "each parent, once, before the open");
        assertEquals(parents, reads.attributes().stream().filter(parents::contains).toList(),
                "each parent, once, while the channel is open");
    }

    /** Creates a file with {@code depth} parent directories below the root. */
    private static Path fileAtDepth(Path root, int depth) throws IOException {
        Path parent = Path.of("d1");
        for (int level = 2; level <= depth; level++) {
            parent = parent.resolve("d" + level);
        }
        Files.createDirectories(root.resolve(parent));
        Path relative = parent.resolve("Main.java");
        Files.writeString(root.resolve(relative), "class Main {}", StandardCharsets.UTF_8);
        return relative;
    }

    private static List<Path> parentsOf(Path root, Path relative) {
        List<Path> parents = new ArrayList<>();
        for (int length = 1; length < relative.getNameCount(); length++) {
            parents.add(root.resolve(relative.subpath(0, length)));
        }
        return parents;
    }

    @FunctionalInterface
    private interface Opening {
        SeekableByteChannel open(Path root, Path relative, Runnable beforeOpen, ConfinedFileOpener.PathReads reads)
                throws IOException;
    }
}
