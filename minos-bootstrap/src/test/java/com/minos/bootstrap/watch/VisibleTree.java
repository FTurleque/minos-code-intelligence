package com.minos.bootstrap.watch;

import com.minos.discovery.ProjectIgnorePolicy;
import com.minos.io.FileTreeOperations;
import com.minos.source.SourceBudgetPolicy;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The files MINOS indexes, read as the project fingerprint walks them (same exclusions, links never followed), by
 * their metadata only. The ignore policy and the traversal budget are new at each pass.
 */
final class VisibleTree {

    private static final Set<String> ROOT_CONTROL_FILES = Set.of(".gitignore", ".minosignore");

    private VisibleTree() {
    }

    record Metadata(long size, FileTime modified) {
    }

    static Map<String, Metadata> scan(Path root) throws IOException {
        ProjectIgnorePolicy policy = ProjectIgnorePolicy.load(root);
        SourceBudgetPolicy.Tracker budget = SourceBudgetPolicy.DEFAULT.tracker("watch pass");
        Map<String, Metadata> files = new TreeMap<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
                budget.accountTraversalEntry();
                return directory.equals(root) || isCovered(policy, root.relativize(directory), attributes)
                        ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                budget.accountTraversalEntry();
                Path relative = root.relativize(file);
                if (attributes.isRegularFile() && isVisible(policy, relative)) {
                    budget.accountRegularFile(attributes.size());
                    files.put(portable(relative), new Metadata(attributes.size(), attributes.lastModifiedTime()));
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
                // An entry deleted during the pass is a change the next pass reports, not an unreadable project.
                if (failure instanceof NoSuchFileException && !file.equals(root)) return FileVisitResult.CONTINUE;
                return policy.onUnreadable(root, file, failure);
            }
        });
        return files;
    }

    /** A directory the walk enters: everything but the hardened names, as an ignore rule can be negated below it. */
    static boolean isCovered(ProjectIgnorePolicy policy, Path relative, BasicFileAttributes attributes) {
        return FileTreeOperations.isRecursableDirectory(attributes) && !policy.isHardIgnored(relative);
    }

    static boolean isVisible(ProjectIgnorePolicy policy, Path relative) {
        return relative.getNameCount() == 1 && ROOT_CONTROL_FILES.contains(relative.toString())
                || !policy.isIgnored(relative, false);
    }

    static String portable(Path relative) {
        return relative.toString().replace('\\', '/');
    }
}
