package com.minos.integration.git;

import com.minos.io.ConfinedFileOpener;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.util.NB;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The files of the object directories one repository reads, its own and those it borrows from. Each is an ordinary local
 * file, their number and the volume of the indexes JGit keeps whole have a limit, and an index announces no more than
 * its file holds. One instance serves one opening.
 */
final class ObjectFiles {

    /** What the object directories of one repository may hold; the ones besides {@link #DEFAULT} are those of a test. */
    record Limits(int maxFiles, int maxPackFiles, long maxIndexBytes) {
    }

    /**
     * An object takes 28 bytes in the index of its pack, and as many in the index of all packs: the volume is that of
     * 19 million objects listed in both.
     */
    static final Limits DEFAULT = new Limits(1_000_000, 10_000, 1024L * 1024 * 1024);

    private static final String PACK = "pack";
    private static final String INFO = "info";
    private static final Pattern LOOSE = Pattern.compile("[0-9a-f]{2}");

    /** The two versions of a pack index: 256 cumulated counts, then what is kept for each object, then two checksums. */
    private static final int INDEX_SIGNATURE = 0xFF744F63;
    private static final int FANOUT = 256;
    private static final int INDEX_V2_HEADER = 8;
    private static final int INDEX_V1_RECORD = 4 + Constants.OBJECT_ID_LENGTH;
    private static final int INDEX_V2_RECORD = 4 + 4 + Constants.OBJECT_ID_LENGTH;
    private static final int CHECKSUMS = 2 * Constants.OBJECT_ID_LENGTH;

    /** An index made of parts: a header that counts them, then the name and the position of each, and the end. */
    private static final int MULTI_PACK_HEADER = 12;
    private static final int COMMIT_GRAPH_HEADER = 8;
    private static final int CHUNK_COUNT = 6;
    private static final int CHUNK_ENTRY = 12;
    /** The part of the index of all packs that names them. */
    static final int PACK_NAMES = 0x504E414D;
    /** The bytes of the longest name of a file, and the one that ends it. */
    static final int MAX_NAME_BYTES = 256;

    private final LocalFileLookup lookup;
    private final Limits limits;
    private final Set<Path> visited = new HashSet<>();
    private int files;
    private int packFiles;
    private long indexBytes;

    ObjectFiles(LocalFileLookup lookup, Limits limits) {
        this.lookup = lookup;
        this.limits = limits;
    }

    /** A directory to walk, and what it is: {@code objects} itself when {@code name} is empty. */
    private record Directory(Path path, String name) {
    }

    /** Judges {@code objects}, the physical path of an object directory. A place already judged is passed over. */
    void require(Path objects) throws IOException {
        Deque<Directory> pending = new ArrayDeque<>();
        pending.push(new Directory(objects, ""));
        while (!pending.isEmpty()) {
            Directory directory = pending.pop();
            if (visited.add(directory.path())) walk(directory, pending);
        }
    }

    /** Whether JGit looks for objects in the directory {@code entry} of {@code parent}, which Windows finds in any case. */
    private static boolean holdsObjects(String parent, String entry) {
        String name = entry.toLowerCase(Locale.ROOT);
        return switch (parent) {
            case "" -> name.equals(PACK) || name.equals(INFO) || LOOSE.matcher(name).matches();
            case PACK -> name.equals("preserved");
            default -> false;
        };
    }

    private void walk(Directory directory, Deque<Directory> pending) throws IOException {
        Files.walkFileTree(directory.path(), Set.of(), 1, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                String name = file.getFileName().toString();
                LocalFileLookup.Found found = attributes.isDirectory() || attributes.isRegularFile()
                        ? new LocalFileLookup.Found(file, attributes.isDirectory()) : RepositoryPlaces.find(lookup, file.toFile());
                if (found == null) return FileVisitResult.CONTINUE;
                if (!found.isDirectory()) {
                    count(directory.name(), name, found.path());
                } else if (holdsObjects(directory.name(), name)) {
                    pending.push(new Directory(found.path(), name.toLowerCase(Locale.ROOT)));
                }
                return FileVisitResult.CONTINUE;
            }

            /** What cannot be read here is not read by JGit either, which then lacks the object. */
            @Override
            public FileVisitResult visitFileFailed(Path file, IOException unreadable) {
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Test seam: {@code file} was listed as {@code name}, in {@code directory}. */
    void count(String directory, String name, Path file) throws IOException {
        boolean packed = directory.equals(PACK) || directory.equals("preserved");
        if (++files > limits.maxFiles() || packed && ++packFiles > limits.maxPackFiles()) throw beyondLimits();
        String known = name.toLowerCase(Locale.ROOT);
        if (packed && known.endsWith("idx")) {
            requireIndex(file);
        } else if (packed && known.equals("multi-pack-index")) {
            requireChunks(file, MULTI_PACK_HEADER);
        } else if (directory.equals(INFO) && known.equals("commit-graph")) {
            requireChunks(file, COMMIT_GRAPH_HEADER);
        }
    }

    /** {@code null} when the file is gone since it was listed, as when Git tidies the repository. */
    private static SeekableByteChannel open(Path file) throws IOException {
        try {
            return ConfinedFileOpener.openRegularFileNoFollowChannel(file);
        } catch (NoSuchFileException gone) {
            return null;
        } catch (IOException ignored) {
            throw TrustedRepositoryOpening.unusable();
        }
    }

    /** An index announces no more objects than its file holds, and its counts never decrease. */
    private void requireIndex(Path file) throws IOException {
        try (SeekableByteChannel index = open(file)) {
            if (index == null) return;
            countIndex(index);
            byte[] start = read(index, INDEX_V2_HEADER + FANOUT * Integer.BYTES);
            boolean second = start.length >= INDEX_V2_HEADER && NB.decodeInt32(start, 0) == INDEX_SIGNATURE;
            int header = second ? INDEX_V2_HEADER : 0;
            if (start.length < header + FANOUT * Integer.BYTES) throw TrustedRepositoryOpening.unusable();
            long objects = 0;
            for (int bucket = 0; bucket < FANOUT; bucket++) {
                long cumulated = NB.decodeUInt32(start, header + bucket * Integer.BYTES);
                if (cumulated < objects) throw TrustedRepositoryOpening.unusable();
                objects = cumulated;
            }
            long announced = header + FANOUT * (long) Integer.BYTES + CHECKSUMS
                    + objects * (second ? INDEX_V2_RECORD : INDEX_V1_RECORD);
            if (announced > index.size()) throw TrustedRepositoryOpening.unusable();
        }
    }

    /** The parts of an index follow one another in its file. */
    private void requireChunks(Path file, int header) throws IOException {
        try (SeekableByteChannel index = open(file)) {
            if (index == null) return;
            countIndex(index);
            byte[] start = read(index, header);
            if (start.length < header || start[CHUNK_COUNT] < 0) throw TrustedRepositoryOpening.unusable();
            byte[] chunks = read(index, (start[CHUNK_COUNT] + 1) * CHUNK_ENTRY);
            if (chunks.length < (start[CHUNK_COUNT] + 1) * CHUNK_ENTRY) throw TrustedRepositoryOpening.unusable();
            long previous = 0;
            long names = -1;
            for (int chunk = 0; chunk < chunks.length; chunk += CHUNK_ENTRY) {
                long position = NB.decodeInt64(chunks, chunk + Integer.BYTES);
                if (position < previous || position > index.size()) throw TrustedRepositoryOpening.unusable();
                if (chunk > 0 && NB.decodeInt32(chunks, chunk - CHUNK_ENTRY) == PACK_NAMES) {
                    if (names >= 0) throw TrustedRepositoryOpening.unusable();
                    names = position - previous;
                }
                previous = position;
            }
            if (header != MULTI_PACK_HEADER) return;
            if (names < 0) throw TrustedRepositoryOpening.unusable();
            if (names > (long) MAX_NAME_BYTES * limits.maxPackFiles()) throw beyondLimits();
        }
    }

    private void countIndex(SeekableByteChannel index) throws IOException {
        indexBytes = OpenTrees.add(indexBytes, index.size(), limits.maxIndexBytes());
        if (indexBytes > limits.maxIndexBytes()) throw beyondLimits();
    }

    /** The next {@code length} bytes, or fewer at the end of the file. */
    private static byte[] read(SeekableByteChannel channel, int length) throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(length);
        while (buffer.hasRemaining() && channel.read(buffer) >= 0) {
            // The buffer keeps the count.
        }
        return Arrays.copyOf(buffer.array(), buffer.position());
    }

    private static IOException beyondLimits() {
        return new IOException(RepositoryPlaces.BEYOND_LIMITS);
    }
}
