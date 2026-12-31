package com.minos.integration.git;

import com.minos.integration.git.WorkTreeState.LimitExceededException;
import com.minos.testsupport.BoundedChildJvm;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The limits of the index of an analysed repository are checked before JGit reads it. */
@Timeout(300)
class IndexFileLimitsTest {

    private static final int VERSION_2 = 2;
    private static final int VERSION_4 = 4;
    private static final int ENTRY_FIXED_BYTES = 60;

    @TempDir
    Path temp;

    private Path index;
    private ByteArrayOutputStream content;
    private DataOutputStream output;

    @BeforeEach
    void startIndex() {
        index = temp.resolve("index");
        content = new ByteArrayOutputStream();
        output = new DataOutputStream(content);
    }

    @Test
    void theNumberOfEntriesHasALimit() throws Exception {
        header(VERSION_2, IndexFileLimits.MAX_ENTRIES + 1);

        assertBeyondLimits();
    }

    @Test
    void aNegativeNumberOfEntriesIsRefused() throws Exception {
        header(VERSION_2, -1);

        assertBeyondLimits();
    }

    @Test
    void theExpandedPathsAreMeasured() throws Exception {
        int length = 16 * 1024;
        int fitting = (int) (IndexFileLimits.MAX_PATH_BYTES / length);
        header(VERSION_4, fitting);
        compressedEntry(length, 0, "p".repeat(length));
        for (int entry = 1; entry < fitting; entry++) compressedEntry(length, 1, "q");
        output.write(new byte[20]);
        assertAccepted();

        startIndex();
        header(VERSION_4, fitting + 1);
        compressedEntry(length, 0, "p".repeat(length));
        for (int entry = 0; entry < fitting; entry++) compressedEntry(length, 1, "q");
        output.write(new byte[20]);
        assertBeyondLimits();
    }

    @Test
    void anEntryThatRemovesMoreThanThePreviousPathIsRefused() throws Exception {
        header(VERSION_4, 2);
        compressedEntry(4, 0, "path");
        compressedEntry(1, 5, "x");

        assertBeyondLimits();
    }

    @Test
    void aPathWhoseLengthIsNotTheAnnouncedOneIsRefused() throws Exception {
        header(VERSION_2, 1);
        output.write(new byte[ENTRY_FIXED_BYTES]);
        output.writeShort(3);
        output.write("longer\0\0\0\0".getBytes(StandardCharsets.UTF_8));

        assertBeyondLimits();
    }

    @Test
    void theCachedTreesAreMeasured() throws Exception {
        trees("\0" + "-1 1000000\n");
        assertBeyondLimits();

        trees("\0" + "-1 0\n");
        assertAccepted();

        trees("\0" + "-1 1\n" + "a\0-1 1\n".repeat(IndexFileLimits.MAX_CACHED_TREE_DEPTH - 2) + "a\0-1 0\n");
        assertAccepted();

        trees("\0" + "-1 1\n" + "a\0-1 1\n".repeat(IndexFileLimits.MAX_CACHED_TREE_DEPTH - 1) + "a\0-1 0\n");
        assertBeyondLimits();

        trees("\0" + "-1 2\n" + "a\0-1 0\n" + "b\0-1 0\n");
        assertAccepted();

        for (String unusual : new String[] {"", "\0", "\0-1", "\0" + "x 0\n", "\0" + "1 0\n", "\0" + "-1 -1\n"}) {
            trees(unusual);
            assertBeyondLimits();
        }
    }

    @Test
    void theSizeOfTheCachedTreesHasALimit() throws Exception {
        header(VERSION_2, 0);
        output.writeBytes("TREE");
        output.writeInt(IndexFileLimits.MAX_CACHED_TREE_BYTES + 1);
        output.write(new byte[40]);

        assertBeyondLimits();
    }

    @Test
    void anotherExtensionIsPassedOver() throws Exception {
        header(VERSION_2, 0);
        output.writeBytes("REUC");
        output.writeInt(100);
        output.write(new byte[100]);
        output.write(new byte[20]);

        assertAccepted();
    }

    @Test
    void whatJGitRefusesByItselfIsLeftToIt() throws Exception {
        Files.write(index, new byte[0]);
        assertDoesNotThrow(() -> IndexFileLimits.check(index));
        assertDoesNotThrow(() -> IndexFileLimits.check(temp.resolve("absent")));
        output.writeInt(1);
        output.writeInt(VERSION_2);
        assertAccepted();
        startIndex();
        header(7, 1);
        assertAccepted();
    }

    @Test
    void anIndexThatIsNotAFileIsRefused() throws Exception {
        Files.createDirectory(index);

        assertThrows(LimitExceededException.class, () -> IndexFileLimits.check(index));
    }

    @Test
    void theAnalysisDeclaresAnIndexBeyondTheLimits() throws Exception {
        Path root = temp.resolve("repository");
        Git.init().setDirectory(root.toFile()).call().close();
        index = root.resolve(".git/index");
        header(VERSION_2, 20_000_000);
        output.write(new byte[200]);
        Files.write(index, content.toByteArray());

        String output = BoundedChildJvm.run(temp, "64m", Duration.ofMinutes(2), Probe.class, root.toString());

        assertTrue(output.contains("WORK_TREE_STATUS_NOT_ESTABLISHED"), output);
    }

    /** Runs in the child JVM. */
    public static final class Probe {
        public static void main(String[] arguments) throws Exception {
            System.out.println(new GitIntelligenceService().inspect(Path.of(arguments[0])).limitations());
        }
    }

    private void header(int version, int entries) throws IOException {
        output.writeBytes("DIRC");
        output.writeInt(version);
        output.writeInt(entries);
    }

    private void compressedEntry(int length, int removed, String added) throws IOException {
        output.write(new byte[ENTRY_FIXED_BYTES]);
        output.writeShort(Math.min(length, 0xFFF));
        output.writeByte(removed);
        output.writeBytes(added);
        output.writeByte(0);
    }

    private void trees(String trees) throws IOException {
        startIndex();
        header(VERSION_2, 0);
        output.writeBytes("TREE");
        output.writeInt(trees.length());
        output.writeBytes(trees);
        output.write(new byte[20]);
    }

    private void assertAccepted() throws IOException {
        Files.write(index, content.toByteArray());
        assertDoesNotThrow(() -> IndexFileLimits.check(index));
    }

    private void assertBeyondLimits() throws IOException {
        Files.write(index, content.toByteArray());
        assertThrows(LimitExceededException.class, () -> IndexFileLimits.check(index));
    }
}
