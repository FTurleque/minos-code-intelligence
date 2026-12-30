package com.minos.integration.git;

import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.util.FS;
import org.eclipse.jgit.util.RawParseUtils;
import org.eclipse.jgit.util.SystemReader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The places an analysed repository is made of: its Git directory, the one it shares, its work tree and the object
 * directories it borrows from. The repository names them in small files of its own; each is read within a limit, and the
 * place must be a local file or directory, judged by {@link LocalFileLookup} before JGit is let near it. The root of the
 * project is the choice of the user: a place under the same root, such as the same network share, is accepted too.
 */
final class RepositoryPlaces {

    /** The bytes of a file that names a place. */
    static final int MAX_POINTER_BYTES = 64 * 1024;
    /** The object directories a repository borrows from, directly or not, each time one is named. */
    static final int MAX_ALTERNATES = 64;
    /** The bytes of the file of the packed references: about 400 000 of them. */
    static final long MAX_PACKED_REFS_BYTES = 32L * 1024 * 1024;
    /** The bytes of the list where a shallow history stops: about 200 000 commits. */
    static final long MAX_SHALLOW_BYTES = 8L * 1024 * 1024;

    static final String NOT_LOCAL =
            "The Git repository of the project refers to a place that is not a local file or directory";
    static final String BEYOND_LIMITS = "The Git repository exceeds the limits within which MINOS reads it";

    static final String REFTABLE_NOT_READ =
            "The Git repository stores its references in the reftable format, which MINOS does not read";

    private static final byte[] REFERENCE_PREFIX = "ref: ".getBytes(StandardCharsets.US_ASCII);
    /** A file that holds one reference is shorter. */
    private static final int REFERENCE_BYTES = 4096;
    /** The names JGit follows from one to the next. */
    private static final int MAX_REFERENCE_DEPTH = 5;
    private static final String GITDIR_PREFIX = "gitdir: ";
    private static final String INFO = "info";
    /** What JGit opens at once in a Git directory, or in the one it shares. */
    private static final List<Path> ENTRIES = List.of(
            Path.of(Constants.HEAD), Path.of("refs"), Path.of("refs", "heads"), Path.of(Constants.REFTABLE),
            Path.of(Constants.PACKED_REFS), Path.of(Constants.SHALLOW), Path.of(INFO));

    private final FS fs;
    private final LocalFileLookup lookup;
    private final ObjectFiles objectFiles;

    /** {@code root}: the root of the project, whose own path the repository did not choose. */
    RepositoryPlaces(Path root, FS fs) {
        this.fs = fs;
        this.lookup = new LocalFileLookup(root);
        this.objectFiles = new ObjectFiles(lookup, ObjectFiles.DEFAULT);
    }

    /**
     * The Git directory of the repository that contains {@code root}, found by walking up from it, or {@code null}: the
     * first {@code .git} entry, when JGit recognises it, or a directory that is a repository itself. The walk ends at
     * the first {@code .git} entry: one that is not recognised never stands for a repository above it.
     */
    File gitDirectoryFrom(Path root) throws IOException {
        for (Path directory = root; directory != null; directory = directory.getParent()) {
            File entry = directory.resolve(Constants.DOT_GIT).toFile();
            LocalFileLookup.Found found = find(entry);
            if (found != null && !found.isDirectory()) {
                File named = namedByGitFile(directory, entry);
                if (named != null) return named;
            } else if (found != null && isRepository(entry)) {
                return entry;
            }
            if (TrustedRepositoryOpening.holdsGitEntry(directory)) return null;
            if (isBareRepository(directory.toFile())) return directory.toFile();
        }
        return null;
    }

    /** An ordinary directory may hold files of these names: one that cannot be judged is not a repository. */
    private boolean isBareRepository(File directory) {
        try {
            return isRepository(directory);
        } catch (IOException ignored) {
            return false;
        }
    }

    /** Whether JGit recognises {@code gitDirectory}, once what it opens to answer is known to be local. */
    private boolean isRepository(File gitDirectory) throws IOException {
        requireEntries(gitDirectory);
        requireEntries(commonDirectory(gitDirectory));
        return TrustedRepositoryOpening.isRecognised(gitDirectory, fs);
    }

    private void requireEntries(File directory) throws IOException {
        requireObjects(new File(directory, Constants.OBJECTS));
        for (Path entry : ENTRIES) find(directory.toPath().resolve(entry).toFile());
    }

    private void requireObjects(File objects) throws IOException {
        find(objects);
        find(new File(objects, INFO));
        find(new File(objects, "pack"));
    }

    /** The place a {@code .git} file names, read as JGit reads it; {@code null} when it names none. */
    private File namedByGitFile(Path workTree, File entry) throws IOException {
        byte[] content = pointer(entry);
        if (content == null || RawParseUtils.match(content, 0, GITDIR_PREFIX.getBytes(StandardCharsets.US_ASCII)) < 0) {
            return null;
        }
        int start = GITDIR_PREFIX.length();
        int end = RawParseUtils.nextLF(content, start);
        while (end > start && (content[end - 1] == '\n'
                || content[end - 1] == '\r' && SystemReader.getInstance().isWindows())) {
            end--;
        }
        if (end == start) return null;
        return local(fs.resolve(workTree.toFile(), RawParseUtils.decode(content, start, end)));
    }

    /** The directory {@code gitDirectory} shares its configuration, references and objects with, or itself. */
    File commonDirectory(File gitDirectory) throws IOException {
        String named = path(new File(gitDirectory, Constants.COMMONDIR_FILE));
        if (named == null) return local(gitDirectory);
        File place = new File(named);
        return place.isAbsolute() ? local(place) : local(new File(gitDirectory, named)).getCanonicalFile();
    }

    /**
     * Judges what JGit opens as it builds the repository: its first entries and the work tree it names. The reftable
     * format is refused: JGit gives a linked worktree the {@code HEAD} of the main one.
     */
    void requireBeforeBuilding(File gitDirectory, File commonDirectory, Config declared) throws IOException {
        if (Constants.REFTABLE.equalsIgnoreCase(declared.getString("extensions", null, "refstorage"))) {
            throw new IOException(REFTABLE_NOT_READ);
        }
        requireEntries(gitDirectory);
        requireEntries(commonDirectory);
        String workTree = declared.getString("core", null, "worktree");
        if (workTree != null) local(fs.resolve(gitDirectory, workTree));
        String named = path(new File(gitDirectory, Constants.GITDIR_FILE));
        if (named == null) return;
        File place = new File(named);
        local(place.isAbsolute() ? place : new File(gitDirectory, named));
    }

    /**
     * Judges what JGit reads later, with the first reference or the first object: the size of the lists it keeps whole,
     * the files {@code HEAD} leads to, and the files of every object directory, those the repository borrows from
     * included.
     */
    void requireBeforeReading(File gitDirectory, File commonDirectory) throws IOException {
        requireHead(gitDirectory, commonDirectory);
        requireSize(new File(commonDirectory, Constants.PACKED_REFS), MAX_PACKED_REFS_BYTES);
        requireSize(new File(commonDirectory, Constants.SHALLOW), MAX_SHALLOW_BYTES);
        Deque<File> pending = new ArrayDeque<>(List.of(new File(commonDirectory, Constants.OBJECTS)));
        Set<Path> visited = new HashSet<>();
        int named = 0;
        while (!pending.isEmpty()) {
            File objects = pending.pop();
            LocalFileLookup.Found found = find(objects);
            if (found == null || !visited.add(found.path())) continue;
            objectFiles.require(found.path());
            byte[] alternates = pointer(new File(objects, Constants.INFO_ALTERNATES));
            if (alternates == null) continue;
            for (String line : new String(alternates, StandardCharsets.UTF_8).lines().toList()) {
                if (++named > MAX_ALTERNATES) throw new IOException(BEYOND_LIMITS);
                File borrowed = local(fs.resolve(objects, line));
                pending.push(borrowed);
                File owner = borrowed.getParentFile();
                if (owner != null && isBorrowedRepository(owner)) {
                    pending.push(new File(commonDirectory(owner), Constants.OBJECTS));
                }
            }
        }
    }

    /** Whether JGit opens {@code directory} as a repository to borrow its objects; its configuration is judged then. */
    private boolean isBorrowedRepository(File directory) throws IOException {
        if (!isRepository(directory)) return false;
        File common = commonDirectory(directory);
        requireBeforeBuilding(directory, common, DeclaredConfiguration.read(new File(common, Constants.CONFIG), fs));
        return true;
    }

    /**
     * Follows {@code HEAD} as JGit does: each name is that of a reference, and each file an ordinary one. {@code HEAD}
     * itself is an identifier or a whole reference; the branch it names may not be born yet.
     */
    private void requireHead(File gitDirectory, File commonDirectory) throws IOException {
        File file = new File(gitDirectory, Constants.HEAD);
        for (int depth = 0; depth <= MAX_REFERENCE_DEPTH; depth++) {
            LocalFileLookup.Found found = find(file);
            if (found == null || found.isDirectory()) {
                if (depth == 0) throw TrustedRepositoryOpening.unusable();
                return;
            }
            byte[] content;
            try (InputStream input = ConfinedFileOpener.openRegularFileNoFollow(found.path())) {
                content = input.readNBytes(REFERENCE_BYTES);
            } catch (IOException ignored) {
                throw TrustedRepositoryOpening.unusable();
            }
            boolean reference = RawParseUtils.match(content, 0, REFERENCE_PREFIX) >= 0;
            if (reference) {
                if (depth == 0 && content.length >= REFERENCE_BYTES) throw TrustedRepositoryOpening.unusable();
            } else if (startsWithIdentifier(content)
                    || depth > 0 && content.length < Constants.OBJECT_ID_STRING_LENGTH) {
                return;
            } else {
                throw TrustedRepositoryOpening.unusable();
            }
            int end = content.length;
            while (end > REFERENCE_PREFIX.length && Character.isWhitespace(content[end - 1])) end--;
            String name = RawParseUtils.decode(content, REFERENCE_PREFIX.length, end);
            if (!name.startsWith(Constants.R_REFS) || !Repository.isValidRefName(name)) {
                throw TrustedRepositoryOpening.unusable();
            }
            file = new File(commonDirectory, name);
        }
        throw TrustedRepositoryOpening.unusable();
    }

    private static boolean startsWithIdentifier(byte[] content) {
        return content.length >= Constants.OBJECT_ID_STRING_LENGTH && ObjectId.isId(
                new String(content, 0, Constants.OBJECT_ID_STRING_LENGTH, StandardCharsets.ISO_8859_1));
    }

    /** Counts the bytes that are read, whatever size the system announces. */
    private void requireSize(File file, long maximum) throws IOException {
        LocalFileLookup.Found found = find(file);
        if (found == null || found.isDirectory()) return;
        long read = 0;
        try (InputStream input = ConfinedFileOpener.openRegularFileNoFollow(found.path())) {
            byte[] buffer = new byte[MAX_POINTER_BYTES];
            for (int count = 0; count >= 0 && read <= maximum; count = input.read(buffer)) read += count;
        } catch (IOException ignored) {
            throw TrustedRepositoryOpening.unusable();
        }
        if (read > maximum) throw new IOException(BEYOND_LIMITS);
    }

    /** {@code place} itself, once it is known to be local or absent. */
    private File local(File place) throws IOException {
        find(place);
        return place;
    }

    private LocalFileLookup.Found find(File place) throws IOException {
        return find(lookup, place);
    }

    /** What {@code lookup} finds at {@code place}, its refusals being one of two fixed texts. */
    static LocalFileLookup.Found find(LocalFileLookup lookup, File place) throws IOException {
        try {
            return lookup.find(place.toPath());
        } catch (AccessDeniedException ignored) {
            throw TrustedRepositoryOpening.unusable();
        } catch (IOException | InvalidPathException ignored) {
            throw new IOException(NOT_LOCAL);
        }
    }

    /** The path a file of one line holds; {@code null} when there is no such file. */
    private String path(File file) throws IOException {
        byte[] content = pointer(file);
        return content == null ? null : new String(content, StandardCharsets.UTF_8).trim();
    }

    private byte[] pointer(File file) throws IOException {
        LocalFileLookup.Found found = find(file);
        if (found == null || found.isDirectory()) return null;
        byte[] content;
        try (InputStream input = new BoundedInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(found.path()), MAX_POINTER_BYTES + 1L, "Git pointer")) {
            content = input.readNBytes(MAX_POINTER_BYTES + 1);
        } catch (IOException ignored) {
            throw TrustedRepositoryOpening.unusable();
        }
        if (content.length > MAX_POINTER_BYTES) throw new IOException(BEYOND_LIMITS);
        return content;
    }
}
