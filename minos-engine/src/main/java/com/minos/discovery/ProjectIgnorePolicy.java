package com.minos.discovery;

import com.minos.domain.registry.DegradedEntry;
import com.minos.io.FileTreeOperations;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Operation-scoped ignore policy and visible-file inventory for project discovery. */
public final class ProjectIgnorePolicy {

    private static final System.Logger LOGGER = System.getLogger(ProjectIgnorePolicy.class.getName());
    /** Unreadable files reported by one discovery operation; the rest is summarized by one trace. */
    private static final int MAX_REPORTED_UNREADABLE = 10;

    private final Path root;
    private final SourceBudgetPolicy.Tracker budget;
    private final ProjectIgnoreRules rules;
    private final Set<Path> accountedRegularFiles = new HashSet<>();
    private final Map<Path, Set<String>> visibleFileNamesByRoot = new HashMap<>();
    private final Set<Path> reportedUnreadable = ConcurrentHashMap.newKeySet();

    private ProjectIgnorePolicy(
            Path root,
            SourceBudgetPolicy.Tracker budget,
            ProjectIgnoreRules rules
    ) {
        this.root = root;
        this.budget = budget;
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    public static ProjectIgnorePolicy load(Path projectRoot) throws IOException {
        return load(projectRoot, null);
    }

    static ProjectIgnorePolicy load(Path projectRoot, SourceBudgetPolicy.Tracker budget) throws IOException {
        Objects.requireNonNull(projectRoot, "projectRoot");
        Path root = projectRoot.toAbsolutePath().normalize();
        return new ProjectIgnorePolicy(root, budget, ProjectIgnoreRules.load(root));
    }

    public boolean isIgnored(Path relativePath, boolean directory) {
        Path normalized = normalizeRelative(relativePath);
        accountTraversal();
        boolean ignored = rules.isIgnored(normalized, directory);
        if (!directory && !ignored) accountRegularFile(normalized);
        return ignored;
    }

    /**
     * Journals a project file discovery could not read and treats as absent. Discovery goes on unchanged (an
     * unreadable marker must never fail it); the trace only makes the omission observable. The message carries the
     * project-relative name and the exception class, never an absolute path nor the exception message. One trace
     * per file, at most {@value #MAX_REPORTED_UNREADABLE} per discovery operation, then a single summary: the
     * probe runs for every marker of every directory, so a broken tree must not flood the journal.
     */
    void reportUnreadable(Path relativePath, Exception failure) {
        Path relative = normalizeRelative(relativePath);
        if (reportedUnreadable.size() > MAX_REPORTED_UNREADABLE || !reportedUnreadable.add(relative)) return;
        int reported = reportedUnreadable.size();
        if (reported <= MAX_REPORTED_UNREADABLE) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "MINOS discovery could not read the project file '" + DegradedEntry.printable(relative.toString())
                            + "' and treats it as absent: " + failure.getClass().getSimpleName());
        } else if (reported == MAX_REPORTED_UNREADABLE + 1) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "MINOS discovery met more than " + MAX_REPORTED_UNREADABLE
                            + " unreadable project files; the others are not reported");
        }
    }

    public boolean isHardIgnored(Path relativePath) {
        Path normalized = normalizeRelative(relativePath);
        accountTraversal();
        return rules.isHardIgnored(normalized);
    }

    /**
     * MINOS-AUD-D01: what a tree walk does with a path it could not open ({@code visitFileFailed}). The JDK opens a
     * directory before {@code preVisitDirectory}, so a directory MINOS cannot read arrives here even when it is
     * hardened or ignored, and one such directory used to make the whole project unusable.
     *
     * <ul>
     *   <li>the root of the walk: rethrown, a scope MINOS cannot read at all has nothing to index;</li>
     *   <li>hardened or ignored (under either interpretation of its type): skipped, with the bounded trace of
     *       {@link #reportUnreadable}, and it contributes nothing;</li>
     *   <li>anything else: the failure is thrown with the same exception type, the path relative to the project and
     *       the way out ({@code .minosignore}), never the absolute path.</li>
     * </ul>
     */
    public FileVisitResult onUnreadable(Path walkRoot, Path path, IOException failure) throws IOException {
        Path walk = Objects.requireNonNull(walkRoot, "walkRoot").toAbsolutePath().normalize();
        Path unreadable = Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
        Objects.requireNonNull(failure, "failure");
        if (unreadable.equals(walk) || unreadable.equals(root) || !unreadable.startsWith(root)) {
            throw failure;
        }
        Path relative = root.relativize(unreadable);
        if (rules.isSkippableWhenUnreadable(relative)) {
            reportUnreadable(relative, failure);
            return FileVisitResult.CONTINUE;
        }
        throw ProjectIgnoreRules.unreadableFailure(relative, failure);
    }

    /**
     * Returns whether a source root contains a visible matching file. The complete visible-name
     * inventory of a root is built once per discovery operation and reused by every language detector.
     */
    boolean containsVisibleExtension(Path sourceRoot, Set<String> extensions) throws IOException {
        Objects.requireNonNull(sourceRoot, "sourceRoot");
        Objects.requireNonNull(extensions, "extensions");
        Path normalized = sourceRoot.toAbsolutePath().normalize();
        Set<String> names;
        synchronized (visibleFileNamesByRoot) {
            names = visibleFileNamesByRoot.get(normalized);
        }
        if (names == null) {
            Set<String> scanned = scanVisibleFileNames(normalized);
            synchronized (visibleFileNamesByRoot) {
                names = visibleFileNamesByRoot.computeIfAbsent(normalized, ignored -> scanned);
            }
        }
        for (String name : names) {
            for (String extension : extensions) {
                if (name.endsWith(extension)) return true;
            }
        }
        return false;
    }

    private Set<String> scanVisibleFileNames(Path sourceRoot) throws IOException {
        if (!Files.isDirectory(sourceRoot)) return Set.of();
        Set<String> names = new HashSet<>();
        Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attrs) {
                if (!directory.equals(root) && !FileTreeOperations.isRecursableDirectory(attrs)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (!directory.equals(sourceRoot) && isHardIgnored(root.relativize(directory))) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (!attrs.isRegularFile()) {
                    return FileVisitResult.CONTINUE;
                }
                Path relative = root.relativize(file);
                if (!isIgnored(relative, false)) {
                    names.add(file.getFileName().toString().toLowerCase(java.util.Locale.ROOT));
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
                return onUnreadable(sourceRoot, file, failure);
            }
        });
        return Set.copyOf(names);
    }

    private void accountTraversal() {
        if (budget == null) return;
        try {
            budget.accountTraversalEntry();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private void accountRegularFile(Path relative) {
        if (budget == null || !accountedRegularFiles.add(relative)) return;
        try {
            Path file = root.resolve(relative).normalize();
            if (!file.startsWith(root)) return;
            BasicFileAttributes attributes =
                    Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (attributes.isRegularFile()) {
                budget.accountRegularFile(attributes.size());
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Path normalizeRelative(Path path) {
        Objects.requireNonNull(path, "relativePath");
        if (path.isAbsolute()) throw new IllegalArgumentException("relativePath must be relative");
        Path normalized = path.normalize();
        if (normalized.startsWith("..")) {
            throw new IllegalArgumentException("relativePath must stay inside the project root");
        }
        return normalized;
    }
}
