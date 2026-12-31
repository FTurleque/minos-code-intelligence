package com.minos.runtime.local.workspace;

import com.minos.domain.registry.DegradedEntry;
import com.minos.io.ConfinedFileOpener;
import com.minos.io.FileTreeOperations;
import com.minos.io.PrivateLocalStorage;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;

import static com.minos.domain.Preconditions.requireText;

/** Shared bounded filesystem primitives for ephemeral provider workspaces. */
public final class ProviderWorkspaceFiles {

    private static final System.Logger LOGGER = System.getLogger(ProviderWorkspaceFiles.class.getName());
    /** Unreadable ignored directories reported by one copy; the rest is summarized by one trace. */
    private static final int MAX_REPORTED_UNREADABLE = 10;

    private ProviderWorkspaceFiles() {
    }

    public static void copyWorkspace(
            Path sourceRoot,
            Path targetRoot,
            SourceBudgetPolicy budgetPolicy,
            String boundary
    ) throws IOException {
        Path source = Objects.requireNonNull(sourceRoot, "sourceRoot").toRealPath();
        Path target = Objects.requireNonNull(targetRoot, "targetRoot").toAbsolutePath().normalize();
        SourceBudgetPolicy policy = Objects.requireNonNull(budgetPolicy, "budgetPolicy");
        String label = requireText(boundary, "workspace boundary");
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException(label + " source workspace is not a directory");
        }

        ProjectIgnoreRules ignoreRules = ProjectIgnoreRules.load(source);
        SourceBudgetPolicy.Tracker budget = policy.tracker(label);
        int[] reportedUnreadable = new int[1];
        ProjectIgnoreRules.reportingRefusal(() -> Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes)
                    throws IOException {
                budget.accountTraversalEntry();
                Path relative = source.relativize(directory);
                if (!relative.toString().isEmpty() && ignoreRules.isHardIgnored(relative)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (!FileTreeOperations.isRecursableDirectory(attributes)) {
                    throw new IOException(label + " rejects non-recursable directory: " + portable(relative));
                }
                Files.createDirectories(checkedTarget(target, relative, label));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                budget.accountTraversalEntry();
                Path relative = source.relativize(file);
                if (ignoreRules.isIgnored(relative, false)) {
                    return FileVisitResult.CONTINUE;
                }
                if (Files.isSymbolicLink(file) || attributes.isSymbolicLink()) {
                    throw new IOException(label + " rejects symbolic links: " + portable(relative));
                }
                if (!attributes.isRegularFile()) {
                    throw new IOException(label + " rejects non-regular entry: " + portable(relative));
                }
                budget.accountFile();
                Path destination = checkedTarget(target, relative, label);
                Files.createDirectories(destination.getParent());
                copyBounded(source, relative, destination, budget);
                Files.setLastModifiedTime(destination, attributes.lastModifiedTime());
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
                budget.accountTraversalEntry();
                return skipUnreadable(source, file, failure, ignoreRules, reportedUnreadable);
            }
        }));
    }

    /**
     * MINOS-AUD-D01: the same decision as discovery and the fingerprint (the shared {@link ProjectIgnoreRules}): the
     * JDK opens a directory before {@code preVisitDirectory}, so a directory the account cannot read arrives here even
     * when it is hardened or ignored. Such a directory has no place in the provider copy and is skipped, with a bounded
     * trace that carries the relative name and the exception class only; the root of the copy always fails; anything
     * else fails with the same exception type, the relative path and the way out ({@code .minosignore}).
     */
    private static FileVisitResult skipUnreadable(
            Path source,
            Path file,
            IOException failure,
            ProjectIgnoreRules ignoreRules,
            int[] reportedUnreadable
    ) throws IOException {
        Path unreadable = file.toAbsolutePath().normalize();
        if (unreadable.equals(source) || !unreadable.startsWith(source)) throw failure;
        Path relative = source.relativize(unreadable);
        if (!ignoreRules.isSkippableWhenUnreadable(relative)) {
            throw ProjectIgnoreRules.unreadableFailure(relative, failure);
        }
        int reported = ++reportedUnreadable[0];
        if (reported <= MAX_REPORTED_UNREADABLE) {
            LOGGER.log(System.Logger.Level.WARNING, "MINOS skipped the unreadable ignored directory '"
                    + DegradedEntry.printable(portable(relative)) + "' while copying the provider workspace: "
                    + failure.getClass().getSimpleName());
        } else if (reported == MAX_REPORTED_UNREADABLE + 1) {
            LOGGER.log(System.Logger.Level.WARNING, "MINOS skipped more than " + MAX_REPORTED_UNREADABLE
                    + " unreadable ignored directories while copying the provider workspace; the others are not reported");
        }
        return FileVisitResult.CONTINUE;
    }

    /**
     * Deletes {@code target} when it lies under {@code allowedRoot}. Precondition: {@code allowedRoot} is a
     * root owned by MINOS (derived from the MINOS home); the containment check is lexical and does not
     * establish that ownership.
     */
    public static void deleteTree(Path allowedRoot, Path target, String boundary) throws IOException {
        Path root = Objects.requireNonNull(allowedRoot, "allowedRoot").toAbsolutePath().normalize();
        Path normalized = Objects.requireNonNull(target, "target").toAbsolutePath().normalize();
        String label = requireText(boundary, "workspace boundary");
        if (normalized.equals(root) || !normalized.startsWith(root)) {
            throw new IOException(label + " refuses to delete outside its workspace root");
        }
        FileTreeOperations.deleteRecursively(normalized);
    }

    private static void copyBounded(
            Path sourceRoot,
            Path relative,
            Path target,
            SourceBudgetPolicy.Tracker budget
    ) throws IOException {
        byte[] buffer = new byte[8192];
        try (InputStream input = Channels.newInputStream(
                    ConfinedFileOpener.openConfinedRegularFile(sourceRoot, relative));
             OutputStream output = PrivateLocalStorage.openNewTreeFile(target)) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read == 0) continue;
                budget.accountBytes(read);
                output.write(buffer, 0, read);
            }
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(target);
            throw failure;
        }
    }

    private static Path checkedTarget(Path targetRoot, Path relative, String boundary) throws IOException {
        Path target = targetRoot.resolve(relative).normalize();
        if (!target.startsWith(targetRoot)) {
            throw new IOException(boundary + " path escapes its target root");
        }
        return target;
    }

    private static String portable(Path path) {
        return path.toString().replace('\\', '/');
    }
}
