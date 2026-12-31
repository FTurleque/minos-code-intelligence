package com.minos.integration.git;

import org.eclipse.jgit.util.SystemReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Finds the file or the directory a path leads to when an analysed repository chose the path, its links included. Each
 * link is read and judged before it is followed, so the system is never asked for a file outside the local tree: on
 * Windows another root than a drive or that of a chosen place, and a name that stands for a device; elsewhere the
 * directories of the devices and of the processes, unless a chosen place lies in the same part of them, as in
 * {@code /dev/shm}.
 */
final class LocalFileLookup {

    private static final int MAX_LINKS = 40;
    private static final Path PARENT = Path.of("..");
    private static final Pattern DEVICE_NAME = Pattern.compile(
            "(?:con|prn|aux|nul|conin\\$|conout\\$|(?:com|lpt)[0-9\u00b9\u00b2\u00b3])\\s*(?:[.:].*)?",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern DRIVE_ROOT = Pattern.compile("[A-Za-z]:\\\\");
    private static final Set<Path> SYSTEM_DIRECTORIES = Set.of(Path.of("/dev"), Path.of("/proc"), Path.of("/sys"));

    private final boolean windows;
    private final Set<Path> trustedPlaces = new HashSet<>();

    /** {@code chosen}: places the repository did not choose, or that were judged, such as the one it is opened from. */
    LocalFileLookup(Path... chosen) {
        this.windows = SystemReader.getInstance().isWindows();
        for (Path place : chosen) {
            if (windows) trustedPlaces.add(place.toAbsolutePath().getRoot());
            else trustSystemPart(place);
        }
    }

    private void trustSystemPart(Path place) {
        try {
            Path real = place.toRealPath();
            if (inSystemDirectory(real)) trustedPlaces.add(systemPart(real));
        } catch (IOException unknown) {
            // Nothing more is trusted than for any other place.
        }
    }

    private static boolean inSystemDirectory(Path path) {
        return SYSTEM_DIRECTORIES.stream().anyMatch(path::startsWith);
    }

    /** {@code /dev/shm} for {@code /dev/shm/project}. */
    private static Path systemPart(Path path) {
        return path.getRoot().resolve(path.subpath(0, Math.min(2, path.getNameCount())));
    }

    /** What a path leads to: its physical path, and whether it is a directory or a regular file. */
    record Found(Path path, boolean isDirectory) {
    }

    /**
     * The physical path of the regular file {@code path} leads to, or {@code null} when there is nothing to read: no
     * file, or a directory. A path that goes back up from an absent directory leads to nothing. Fails as {@link #find}
     * does for the rest.
     */
    Path regularFile(Path path) throws IOException {
        Found found = follow(path, false);
        return found == null || found.isDirectory() ? null : found.path();
    }

    /**
     * The file or the directory {@code path} leads to, or {@code null} when there is none. A path that goes back up from
     * an absent directory is refused.
     *
     * @throws IOException when the path leaves the local tree, leads to a special file or cannot be followed; the
     *                     message is never public
     */
    Found find(Path path) throws IOException {
        return follow(path, true);
    }

    private Found follow(Path path, boolean refuseWayBack) throws IOException {
        Path whole = windows ? path.toAbsolutePath().normalize() : path.toAbsolutePath();
        Path current = localRoot(whole);
        Deque<Path> pending = new ArrayDeque<>();
        whole.forEach(pending::add);
        int links = 0;
        BasicFileAttributes attributes = null;
        while (!pending.isEmpty()) {
            Path next = step(current, pending.pop());
            try {
                attributes = Files.readAttributes(next, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            } catch (NoSuchFileException absent) {
                attributes = null;
            }
            if (attributes == null || attributes.isRegularFile() && !pending.isEmpty()) {
                if (refuseWayBack && pending.contains(PARENT)) throw new IOException("goes back up from nothing");
                return null;
            }
            if (attributes.isSymbolicLink()) {
                if (++links > MAX_LINKS) throw new IOException("too many links");
                Path target = current.resolve(Files.readSymbolicLink(next));
                current = localRoot(target);
                pushFirst(pending, target);
            } else {
                current = next;
            }
        }
        boolean directory = attributes == null || attributes.isDirectory();
        if (!directory && !attributes.isRegularFile()) throw new IOException("special file");
        return new Found(current, directory);
    }

    private static void pushFirst(Deque<Path> pending, Path target) {
        for (int index = target.getNameCount() - 1; index >= 0; index--) pending.push(target.getName(index));
    }

    private Path localRoot(Path path) throws IOException {
        Path root = path.getRoot();
        if (root == null || !isLocal(root)) throw new IOException("not a local path");
        return root;
    }

    /** Whether {@code root} is a drive, or the root of a chosen place: two shares are the same when their names are. */
    boolean isLocal(Path root) {
        return !windows || trustedPlaces.contains(root) || DRIVE_ROOT.matcher(root.toString()).matches();
    }

    /** The way to a chosen place is open, and what is below its part of the system directory. */
    private boolean isRefusedSystemPlace(Path place) {
        return inSystemDirectory(place)
                && trustedPlaces.stream().noneMatch(trusted -> trusted.startsWith(place) || place.startsWith(trusted));
    }

    private Path step(Path directory, Path name) throws IOException {
        String text = name.toString();
        if (text.isEmpty() || ".".equals(text)) return directory;
        if ("..".equals(text)) return directory.getParent() == null ? directory : directory.getParent();
        Path next = directory.resolve(name);
        if (windows ? DEVICE_NAME.matcher(text).matches() : isRefusedSystemPlace(next)) {
            throw new IOException("special file");
        }
        return next;
    }
}
