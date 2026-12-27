package com.minos.io;

import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Refusals owed to the parent directories of a confined file, at any depth.
 *
 * <p>Every hostile parent is tried with a target outside the root and with a target inside it. The second case matters
 * as much as the first one: the real path of the file then stays inside the root, so only the look at each parent
 * can refuse it.</p>
 */
class ConfinedFileOpenerAncestorTest {

    private static final Path PARENTS = Path.of("one", "two", "three", "four", "five");
    private static final Path FILE = PARENTS.resolve("Main.java");
    /** What lies under the third parent, hence what a hostile target must also contain. */
    private static final Path BELOW_THIRD_PARENT = Path.of("four", "five", "Main.java");

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void refusesAJunctionInTheMiddleOfThePathThatLeavesTheRoot(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        Path target = hostileTarget(temp.resolve("outside"));

        createJunction(thirdParent(root), target);

        assertConfinementRefusal(root, () -> { });
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void refusesAJunctionInTheMiddleOfThePathThatStaysInTheRoot(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        Path target = hostileTarget(root.resolve("elsewhere"));

        createJunction(thirdParent(root), target);

        assertConfinementRefusal(root, () -> { });
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void refusesAParentReplacedByAJunctionThatLeavesTheRootJustBeforeTheOpen(@TempDir Path temp) throws Exception {
        Path root = projectWithRegularFile(temp);
        Path target = hostileTarget(temp.resolve("outside"));

        assertConfinementRefusal(root, () -> replaceThirdParent(root, link -> createJunction(link, target)));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void refusesAParentReplacedByAJunctionThatStaysInTheRootJustBeforeTheOpen(@TempDir Path temp) throws Exception {
        Path root = projectWithRegularFile(temp);
        Path target = hostileTarget(root.resolve("elsewhere"));

        assertConfinementRefusal(root, () -> replaceThirdParent(root, link -> createJunction(link, target)));
    }

    @Test
    void refusesASymbolicLinkInTheMiddleOfThePathWhereverItLeads(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        Path link = thirdParent(root);

        TestSymbolicLinks.createOrSkip(link, hostileTarget(temp.resolve("outside")));
        assertConfinementRefusal(root, () -> { });

        Files.delete(link);
        TestSymbolicLinks.createOrSkip(link, hostileTarget(root.resolve("elsewhere")));
        assertConfinementRefusal(root, () -> { });
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aParentReplacedByALinkJustBeforeTheOpenNeverYieldsTheTarget(@TempDir Path temp) throws Exception {
        Path root = projectWithRegularFile(temp);
        Path target = hostileTarget(temp.resolve("outside"));

        // The descent holds the original directory open, so the file read is the one that was reached before the
        // replacement.
        assertEquals("ORIGINAL", read(root, FILE,
                () -> replaceThirdParent(root, link -> Files.createSymbolicLink(link, target))));
    }

    /** The fallback is what Windows runs; its refusals hold on any platform able to create a link. */
    @Test
    void theFallbackRefusesALinkedParentWhereverItLeads(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("project")).toRealPath();
        Path link = thirdParent(root);

        TestSymbolicLinks.createOrSkip(link, hostileTarget(temp.resolve("outside")));
        assertFallbackRefusal(root, () -> { });

        Files.delete(link);
        TestSymbolicLinks.createOrSkip(link, hostileTarget(root.resolve("elsewhere")));
        assertFallbackRefusal(root, () -> { });
    }

    @Test
    void theFallbackRefusesAParentReplacedByALinkJustBeforeTheOpen(@TempDir Path temp) throws Exception {
        Path root = projectWithRegularFile(temp).toRealPath();
        Path target = hostileTarget(root.resolve("elsewhere"));
        TestSymbolicLinks.requireSupport(temp);

        assertFallbackRefusal(root, () -> replaceThirdParent(root, link -> Files.createSymbolicLink(link, target)));
    }

    @Test
    void refusesAParentThatIsARegularFile(@TempDir Path root) throws Exception {
        Files.writeString(thirdParent(root), "not a directory", StandardCharsets.UTF_8);

        assertConfinementRefusal(root, () -> { });
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void readsAFileOfARootNamedByItsShortName(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("a project with a long name")).toRealPath();
        writeFile(root, "ORIGINAL");
        Path shortRoot = shortName(root);
        Assumptions.assumeFalse(shortRoot.getFileName().toString().equalsIgnoreCase(root.getFileName().toString()),
                "this volume creates no 8.3 short name");

        assertEquals("ORIGINAL", read(shortRoot, FILE, () -> { }));
    }

    private static void assertConfinementRefusal(Path root, Runnable beforeOpen) {
        assertThrows(ConfinedFileOpener.ConfinementException.class, () -> read(root, FILE, beforeOpen));
    }

    private static void assertFallbackRefusal(Path root, Runnable beforeOpen) {
        assertThrows(ConfinedFileOpener.ConfinementException.class, () -> ConfinedFileOpener.openAndVerifyWhileHeld(
                root, FILE, beforeOpen, ConfinedFileOpener.PLATFORM_READS).close());
    }

    private static Path projectWithRegularFile(Path temp) throws IOException {
        Path root = Files.createDirectories(temp.resolve("project"));
        writeFile(root, "ORIGINAL");
        return root;
    }

    private static void writeFile(Path root, String content) throws IOException {
        Files.createDirectories(root.resolve(PARENTS));
        Files.writeString(root.resolve(FILE), content, StandardCharsets.UTF_8);
    }

    /** The place of the third parent, whose own parents exist. */
    private static Path thirdParent(Path root) throws IOException {
        return Files.createDirectories(root.resolve(PARENTS.subpath(0, 2))).resolve(PARENTS.getName(2));
    }

    /** A directory that can stand for the third parent: the file asked for exists below it. */
    private static Path hostileTarget(Path directory) throws IOException {
        Path file = directory.resolve(BELOW_THIRD_PARENT);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "TARGET", StandardCharsets.UTF_8);
        return directory;
    }

    @FunctionalInterface
    private interface LinkStep {
        void create(Path link) throws IOException;
    }

    private static void replaceThirdParent(Path root, LinkStep step) {
        try {
            Path parent = thirdParent(root);
            Files.move(parent, root.resolve("moved-away"));
            step.create(parent);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** A junction needs no privilege: a failure to create one is a failure of the test, never a skip. */
    private static void createJunction(Path link, Path target) throws IOException {
        runCommand("mklink /J \"" + link + "\" \"" + target + "\"");
    }

    private static Path shortName(Path directory) throws IOException {
        return Path.of(runCommand("for %I in (\"" + directory + "\") do @echo %~sI"));
    }

    private static String runCommand(String command) throws IOException {
        Process process = new ProcessBuilder("cmd.exe", "/d", "/s", "/c", command)
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        try {
            assertEquals(0, process.waitFor(), output);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while preparing the fixture", interrupted);
        }
        return output;
    }

    private static String read(Path root, Path relative, Runnable beforeOpen) throws IOException {
        try (SeekableByteChannel channel = ConfinedFileOpener.openConfinedRegularFile(root, relative, beforeOpen)) {
            ByteBuffer buffer = ByteBuffer.allocate(64);
            int read = channel.read(buffer);
            return read <= 0 ? "" : new String(buffer.array(), 0, read, StandardCharsets.UTF_8);
        }
    }
}
