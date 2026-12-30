package com.minos.integration.git;

import com.minos.integration.git.WorkTreeState.LimitExceededException;
import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Checks the limits of the index of an analysed repository before JGit reads it: the size of the file, the number of its
 * entries, the length of their paths and the cached trees. A file JGit refuses by itself is left to it.
 */
final class IndexFileLimits {

    static final long MAX_BYTES = 128L * 1024 * 1024;
    static final int MAX_ENTRIES = 500_000;
    /** The bytes of all the paths, once expanded. */
    static final long MAX_PATH_BYTES = 64L * 1024 * 1024;
    static final int MAX_CACHED_TREE_BYTES = 16 * 1024 * 1024;
    static final int MAX_CACHED_TREE_DEPTH = 512;

    private static final int SIGNATURE = 0x44495243;
    private static final int TREE_EXTENSION = 0x54524545;
    /** The dates, the numbers and the identifier that open an entry, before its flags. */
    private static final int FIXED_ENTRY_BYTES = 60;
    private static final int MIN_ENTRY_BYTES = 62;
    private static final int EXTENDED = 0x4000;
    private static final int PATH_LENGTH = 0xFFF;
    private static final int COMPRESSED_PATHS = 4;
    private static final int ALIGNMENT = 8;
    private static final int CHECKSUM_BYTES = 20;

    private final DataInputStream input;
    private long pathBytes;

    private IndexFileLimits(DataInputStream input) {
        this.input = input;
    }

    /** @throws LimitExceededException when {@code index} is beyond the limits or is not a regular file */
    static void check(Path index) throws IOException {
        try (InputStream file = ConfinedFileOpener.openRegularFileNoFollow(index);
             DataInputStream input = new DataInputStream(new BufferedInputStream(
                     new BoundedInputStream(file, MAX_BYTES, "Git index")))) {
            new IndexFileLimits(input).check();
        } catch (NoSuchFileException | EOFException leftToJGit) {
            // An absent index is empty, and JGit refuses a truncated one.
        } catch (IOException refused) {
            throw refused instanceof LimitExceededException ? refused : new LimitExceededException();
        }
    }

    private void check() throws IOException {
        if (input.readInt() != SIGNATURE) return;
        int version = input.readInt();
        if (version < 2 || version > COMPRESSED_PATHS) return;
        int entries = input.readInt();
        if (entries < 0 || entries > MAX_ENTRIES) throw new LimitExceededException();
        long previousPath = 0;
        for (int entry = 0; entry < entries; entry++) previousPath = skipEntry(version, previousPath);
        checkExtensions();
    }

    /** Skips one entry, and answers the length of its path. */
    private long skipEntry(int version, long previousPath) throws IOException {
        input.skipNBytes(FIXED_ENTRY_BYTES);
        int flags = input.readUnsignedShort();
        int header = MIN_ENTRY_BYTES;
        if ((flags & EXTENDED) != 0) {
            input.skipNBytes(2);
            header += 2;
        }
        int announced = flags & PATH_LENGTH;
        long path;
        if (version == COMPRESSED_PATHS) {
            long kept = previousPath - removedLength();
            if (kept < 0) throw new LimitExceededException();
            path = kept + lengthUpToNul(0);
        } else {
            path = lengthUpToNul(announced);
            // One NUL was read; an entry is padded with one to eight of them.
            input.skipNBytes(ALIGNMENT - 1 - (header + path) % ALIGNMENT);
        }
        // Otherwise JGit would not see the next entry at the same place.
        if (announced < PATH_LENGTH ? path != announced : path < announced) throw new LimitExceededException();
        pathBytes += path;
        if (pathBytes > MAX_PATH_BYTES) throw new LimitExceededException();
        return path;
    }

    /** The length of a path that ends with a NUL, {@code known} bytes of it being certain. */
    private long lengthUpToNul(int known) throws IOException {
        input.skipNBytes(known);
        long length = known;
        while (input.readByte() != 0) length++;
        return length;
    }

    /** The variable-length number of bytes a compressed path takes off the previous one. */
    private long removedLength() throws IOException {
        int next = input.readUnsignedByte();
        long value = next & 0x7F;
        while ((next & 0x80) != 0) {
            next = input.readUnsignedByte();
            value = (value + 1 << 7) | (next & 0x7F);
            if (value > MAX_PATH_BYTES) throw new LimitExceededException();
        }
        return value;
    }

    private void checkExtensions() throws IOException {
        while (true) {
            byte[] header = input.readNBytes(ALIGNMENT);
            if (header.length < ALIGNMENT) return;
            input.mark(CHECKSUM_BYTES);
            boolean checksum = input.readNBytes(CHECKSUM_BYTES - ALIGNMENT + 1).length <= CHECKSUM_BYTES - ALIGNMENT;
            if (checksum) return;
            input.reset();
            int name = ByteBuffer.wrap(header).getInt();
            long size = Integer.toUnsignedLong(ByteBuffer.wrap(header).getInt(4));
            if (name != TREE_EXTENSION) {
                input.skipNBytes(size);
            } else if (size > MAX_CACHED_TREE_BYTES) {
                throw new LimitExceededException();
            } else {
                checkCachedTrees(input.readNBytes((int) size));
            }
        }
    }

    /**
     * Each cached tree is a name, a NUL, the number of its entries, a space, the number of its subtrees, a line feed,
     * the identifier unless the number of entries is negative, then its subtrees.
     */
    private static void checkCachedTrees(byte[] trees) throws LimitExceededException {
        int[] expected = new int[MAX_CACHED_TREE_DEPTH];
        int depth = 0;
        int position = 0;
        expected[0] = 1;
        while (depth >= 0) {
            if (expected[depth] == 0) {
                depth--;
                continue;
            }
            expected[depth]--;
            int name = indexOf(trees, (byte) 0, position);
            int space = indexOf(trees, (byte) ' ', name + 1);
            int end = indexOf(trees, (byte) '\n', space + 1);
            int entries = number(trees, name + 1, space);
            int subtrees = number(trees, space + 1, end);
            position = end + 1 + (entries < 0 ? 0 : CHECKSUM_BYTES);
            if (subtrees < 0 || position > trees.length) throw new LimitExceededException();
            if (subtrees > 0) {
                if (++depth == MAX_CACHED_TREE_DEPTH) throw new LimitExceededException();
                expected[depth] = subtrees;
            }
        }
    }

    private static int indexOf(byte[] content, byte wanted, int from) throws LimitExceededException {
        for (int index = from; index < content.length; index++) if (content[index] == wanted) return index;
        throw new LimitExceededException();
    }

    private static int number(byte[] content, int from, int to) throws LimitExceededException {
        try {
            return Integer.parseInt(new String(Arrays.copyOfRange(content, from, to), StandardCharsets.US_ASCII));
        } catch (NumberFormatException ignored) {
            throw new LimitExceededException();
        }
    }
}
