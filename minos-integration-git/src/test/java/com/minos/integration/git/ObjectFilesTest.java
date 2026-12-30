package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.testsupport.TestSymbolicLinks;
import org.eclipse.jgit.lib.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The files of the object directories are ordinary, within a number and a volume, and hold what they announce. */
@Timeout(120)
class ObjectFilesTest {

    private static final int FANOUT = 256 * Integer.BYTES;
    private static final int CHECKSUMS = 2 * Constants.OBJECT_ID_LENGTH;
    private static final String DAMAGED = TrustedRepositoryOpening.unusable().getMessage();

    @TempDir
    Path temp;

    private Path root;
    private Path objects;
    private GitExecutable git;

    @BeforeEach
    void createRepository() throws Exception {
        git = GitExecutable.of(temp.resolve("home"));
        root = git.init(temp.resolve("repository"), "sha1");
        git.commit(root, "one.txt");
        git.commit(root, "two.txt");
        objects = root.resolve(".git/objects");
    }

    @Test
    void aPackedRepositoryWithEveryIndexIsRead() throws Exception {
        git.run(root, "repack", "-a", "-d", "--quiet");
        git.commit(root, "three.txt");
        git.run(root, "repack", "-d", "--quiet");
        git.run(root, "commit-graph", "write", "--reachable");
        git.run(root, "config", "core.commitGraph", "true");
        assertTrue(Files.exists(objects.resolve("info/commit-graph")));
        assertEquals(3, commits());

        git.run(root, "multi-pack-index", "write");
        assertTrue(Files.exists(objects.resolve("pack/multi-pack-index")));
        judge(objects, ObjectFiles.DEFAULT);
    }

    /** JGit keeps a pack open after it read this index, and Windows would not delete the repository of the test. */
    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aRepositoryWithAnIndexOfItsPacksIsAnalysed() throws Exception {
        git.run(root, "repack", "-a", "-d", "--quiet");
        git.commit(root, "three.txt");
        git.run(root, "repack", "-d", "--quiet");
        git.run(root, "multi-pack-index", "write");
        assertTrue(Files.exists(objects.resolve("pack/multi-pack-index")));

        assertEquals(3, commits());
    }

    /** Git may remove a file between the list and the reading. */
    @Test
    void anIndexThatIsGoneIsPassedOver() throws Exception {
        ObjectFiles files = new ObjectFiles(new LocalFileLookup(), new ObjectFiles.Limits(3, 3, 0));

        files.count("pack", "pack-a.idx", objects.resolve("pack/pack-a.idx"));
        files.count("pack", "multi-pack-index", objects.resolve("pack/multi-pack-index"));
        files.count("info", "commit-graph", objects.resolve("info/commit-graph"));
    }

    @Test
    void anIndexOfTheFirstVersionIsRead() throws Exception {
        git.run(root, "-c", "pack.indexVersion=1", "repack", "-a", "-d", "--quiet");

        assertEquals(0, ByteBuffer.wrap(Files.readAllBytes(only("*.idx"))).getInt() >>> 24);
        assertEquals(2, commits());
    }

    @Test
    void anIndexHoldsTheObjectsItAnnounces() throws Exception {
        for (int version = 1; version <= 2; version++) {
            int header = version == 1 ? 0 : 8;
            int record = version == 1 ? 24 : 28;
            Path index = Files.createDirectories(temp.resolve("exact" + version + "/pack")).resolve("pack-a.idx");
            for (int bucket : new int[] {0, 255}) {
                Files.write(index, index(version, bucket, 10, header + FANOUT + CHECKSUMS + 10 * record));
                judge(index.getParent().getParent(), ObjectFiles.DEFAULT);
                Files.write(index, index(version, bucket, 10, header + FANOUT + CHECKSUMS + 10 * record - 1));
                assertRefused(DAMAGED, index.getParent().getParent(), ObjectFiles.DEFAULT);
            }
            // A count above the next one: the total alone would seem to fit.
            byte[] decreasing = index(version, 0, 10, header + FANOUT + CHECKSUMS + 1000);
            ByteBuffer.wrap(decreasing).putInt(header + 255 * Integer.BYTES, 1);
            Files.write(index, decreasing);
            assertRefused(DAMAGED, index.getParent().getParent(), ObjectFiles.DEFAULT);
            Files.write(index, new byte[header + FANOUT - 1]);
            assertRefused(DAMAGED, index.getParent().getParent(), ObjectFiles.DEFAULT);
        }
    }

    @Test
    void theAnalysisRefusesAnIndexThatAnnouncesMoreThanItHolds() throws Exception {
        git.run(root, "repack", "-a", "-d", "--quiet");
        Path index = only("*.idx");
        byte[] content = Files.readAllBytes(index);
        ByteBuffer.wrap(content).putInt(8 + 255 * Integer.BYTES, 1 << 20);
        assertTrue(index.toFile().setWritable(true));
        Files.write(index, content);

        assertEquals(DAMAGED, assertThrows(IOException.class, this::commits).getMessage());
    }

    @Test
    void thePartsOfAnIndexLieInItsFile() throws Exception {
        for (String name : new String[] {"pack/multi-pack-index", "info/commit-graph"}) {
            int header = name.startsWith("pack") ? 12 : 8;
            Path directory = temp.resolve("parts-" + header);
            Path file = directory.resolve(name);
            Files.createDirectories(file.getParent());
            int size = header + 3 * 12 + 100;
            Files.write(file, parts(header, size, 60, 100, size));
            judge(directory, ObjectFiles.DEFAULT);
            for (long[] positions : List.of(new long[] {60, 100, size + 1}, new long[] {60, 50, size},
                    new long[] {-1, 100, size}, new long[] {60, Long.MAX_VALUE, size})) {
                Files.write(file, parts(header, size, positions));
                assertRefused(DAMAGED, directory, ObjectFiles.DEFAULT);
            }
            byte[] negative = parts(header, size, 60, 100, size);
            negative[6] = (byte) 0x80;
            Files.write(file, negative);
            assertRefused(DAMAGED, directory, ObjectFiles.DEFAULT);
            for (int length : new int[] {header - 1, header + 3 * 12 - 1}) {
                Files.write(file, Arrays.copyOf(parts(header, size, 0, 0, 0), length));
                assertRefused(DAMAGED, directory, ObjectFiles.DEFAULT);
            }
        }
    }

    @Test
    void theNamesOfThePacksHaveALimit() throws Exception {
        Path directory = temp.resolve("names");
        Path file = Files.createDirectories(directory.resolve("pack")).resolve("multi-pack-index");
        ObjectFiles.Limits onePack = new ObjectFiles.Limits(1, 1, 1000);
        Files.write(file, parts(12, 500, 100, 100 + ObjectFiles.MAX_NAME_BYTES, 500));
        judge(directory, onePack);
        Files.write(file, parts(12, 500, 100, 101 + ObjectFiles.MAX_NAME_BYTES, 500));
        assertRefused(RepositoryPlaces.BEYOND_LIMITS, directory, onePack);

        byte[] without = parts(12, 500, 100, 200, 500);
        ByteBuffer.wrap(without).putInt(12, 1);
        Files.write(file, without);
        assertRefused(DAMAGED, directory, onePack);

        byte[] twice = parts(12, 500, 100, 200, 500);
        ByteBuffer.wrap(twice).putInt(24, ByteBuffer.wrap(twice).getInt(12));
        Files.write(file, twice);
        assertRefused(DAMAGED, directory, onePack);
    }

    @Test
    void eachLimitIsExact() throws Exception {
        git.run(root, "repack", "-a", "-d", "--quiet");
        git.commit(root, "three.txt");
        Files.createDirectories(objects.resolve("pack/preserved"));
        Files.write(objects.resolve("pack/preserved/pack-b.old-idx"), index(2, 0, 0, 8 + FANOUT + CHECKSUMS));
        int files;
        int packFiles;
        try (Stream<Path> all = Files.walk(objects).filter(Files::isRegularFile);
             Stream<Path> packed = Files.walk(objects.resolve("pack")).filter(Files::isRegularFile)) {
            files = (int) all.count();
            packFiles = (int) packed.count();
        }
        long indexes = Files.size(only("*.idx")) + 8 + FANOUT + CHECKSUMS;
        assertTrue(files > packFiles && packFiles > 2);

        judge(objects, new ObjectFiles.Limits(files, packFiles, indexes));
        assertRefused(RepositoryPlaces.BEYOND_LIMITS, objects, new ObjectFiles.Limits(files - 1, packFiles, indexes));
        assertRefused(RepositoryPlaces.BEYOND_LIMITS, objects, new ObjectFiles.Limits(files, packFiles - 1, indexes));
        assertRefused(RepositoryPlaces.BEYOND_LIMITS, objects, new ObjectFiles.Limits(files, packFiles, indexes - 1));
    }

    @Test
    void aDirectoryIsKnownInAnyCase() throws Exception {
        Path directory = temp.resolve("case");
        Files.write(Files.createDirectories(directory.resolve("PACK")).resolve("PACK-A.IDX"), new byte[1]);

        assertRefused(DAMAGED, directory, ObjectFiles.DEFAULT);
    }

    @Test
    void theLimitsHoldForTheBorrowedObjectsToo() throws Exception {
        Path borrowed = Files.createDirectories(temp.resolve("borrowed/ab"));
        for (int file = 0; file < 3; file++) Files.createFile(borrowed.resolve("f" + file));
        ObjectFiles files = new ObjectFiles(new LocalFileLookup(), new ObjectFiles.Limits(5, 5, 5));
        files.require(borrowed.getParent().toRealPath());
        files.require(borrowed.getParent().toRealPath());
        Path other = Files.createDirectories(temp.resolve("other/cd"));
        for (int file = 0; file < 3; file++) Files.createFile(other.resolve("f" + file));

        assertThrows(IOException.class, () -> files.require(other.getParent().toRealPath()));
    }

    @Test
    void aLinkedObjectFileIsJudgedByWhereItLeads() throws Exception {
        git.run(root, "repack", "-a", "-d", "--quiet");
        Path moved = temp.resolve("moved");
        Files.move(objects.resolve("pack"), moved);
        TestSymbolicLinks.createOrSkip(objects.resolve("pack"), moved);
        assertEquals(2, commits());

        for (Path place : List.of(moved.resolve("pack-c.pack"), Files.createDirectories(objects.resolve("ab")).resolve("c"))) {
            TestSymbolicLinks.createOrSkip(place, Path.of(RepositoryPlacesTest.OUTSIDE));
            assertEquals(RepositoryPlaces.NOT_LOCAL, assertThrows(IOException.class, this::commits).getMessage());
            Files.delete(place);
        }
        assertEquals(2, commits());
    }

    @Test
    @Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aSpecialFileAmongTheObjectsIsRefused() throws Exception {
        Files.createDirectories(objects.resolve("pack"));
        for (String place : new String[] {"pack/pack-a.idx", "pack/pack-a.pack", "ab/" + "c".repeat(38), "info/commit-graph"}) {
            Path pipe = objects.resolve(place);
            Files.createDirectories(pipe.getParent());
            assertEquals(0, new ProcessBuilder("mkfifo", pipe.toString()).start().waitFor());
            assertEquals(RepositoryPlaces.NOT_LOCAL, assertThrows(IOException.class, this::commits).getMessage(), place);
            Files.delete(pipe);
        }
    }

    /** A socket is a special file on Linux, and on Windows a file the system does not store as an ordinary one. */
    @Test
    void aFileThatIsNotStoredAsAnOrdinaryOneIsRefused() throws Exception {
        StoredApart.create(Files.createDirectories(objects.resolve("ab")).resolve("s"));

        assertEquals(RepositoryPlaces.NOT_LOCAL, assertThrows(IOException.class, this::commits).getMessage());
    }

    private int commits() throws IOException {
        return new GitIntelligenceService()
                .analyze(root, new ActivityQuery(Instant.EPOCH, 10, 10, 1)).recentCommits().size();
    }

    private Path only(String names) throws IOException {
        try (var files = Files.newDirectoryStream(objects.resolve("pack"), names)) {
            return files.iterator().next();
        }
    }

    private static void judge(Path objects, ObjectFiles.Limits limits) throws IOException {
        new ObjectFiles(new LocalFileLookup(), limits).require(objects.toRealPath());
    }

    private static void assertRefused(String message, Path objects, ObjectFiles.Limits limits) {
        assertEquals(message, assertThrows(IOException.class, () -> judge(objects, limits)).getMessage());
    }

    /** An index of {@code size} bytes whose lists say that {@code objects} objects begin at {@code bucket}. */
    private static byte[] index(int version, int bucket, int objects, int size) {
        ByteBuffer index = ByteBuffer.allocate(size);
        if (version == 2) index.putInt(0xFF744F63).putInt(2);
        for (int current = 0; current < 256; current++) index.putInt(current >= bucket ? objects : 0);
        return index.array();
    }

    /**
     * A file of {@code size} bytes whose header gives the positions of its parts, the first one being the
     * names of the packs, and the last one its end.
     */
    private static byte[] parts(int header, int size, long... positions) {
        ByteBuffer file = ByteBuffer.allocate(size);
        file.put(6, (byte) (positions.length - 1));
        file.position(header);
        for (long position : positions) file.putInt(1).putLong(position);
        file.putInt(header, ObjectFiles.PACK_NAMES);
        return file.array();
    }
}
