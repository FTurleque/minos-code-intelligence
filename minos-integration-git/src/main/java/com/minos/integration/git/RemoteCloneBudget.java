package com.minos.integration.git;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Enforces the absolute time and filesystem cardinality budgets of one remote clone. */
class RemoteCloneBudget {
    private static final String TRAVERSAL_ENTRY = "traversal entry";
    private static final String TIMEOUT_MESSAGE = "remote repository clone exceeds the configured time limit";
    private static final String VANISHED_ROOT_MESSAGE = "remote repository clone root disappeared while it was measured";
    private static final String UNREADABLE_ROOT_MESSAGE = "remote repository clone root cannot be read";

    private final Path destination;
    private final long maxBytes;
    private final long maxFiles;
    private final long maxDirectories;
    private final long maxTraversalEntries;
    private final long timeoutNanos;
    private final long startedNanos = System.nanoTime();

    RemoteCloneBudget(Path destination, RemoteRepositoryCachePolicy policy) {
        this.destination = Objects.requireNonNull(destination, "destination");
        RemoteRepositoryCachePolicy limits = Objects.requireNonNull(policy, "policy");
        this.maxBytes = limits.maxBytes();
        this.maxFiles = limits.maxFiles();
        this.maxDirectories = limits.maxDirectories();
        this.maxTraversalEntries = limits.maxTraversalEntries();
        this.timeoutNanos = limits.cloneTimeout().toNanos();
    }

    /** Measures the tree; a root that does not exist yet is empty, a root whose existence is undecidable is refused. */
    TreeMetrics checkpoint() throws IOException {
        enforceTimeout();
        if (!measuredRootExists()) return new TreeMetrics(0L, 0L, 0L, 0L);
        TreeMeter meter = new TreeMeter();
        Files.walkFileTree(destination, meter);
        enforceTimeout();
        return meter.metrics();
    }

    /** Only the reported absence of the root is an absence: any other failure fails without naming a path. */
    private boolean measuredRootExists() throws IOException {
        try {
            Files.readAttributes(destination, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return true;
        } catch (NoSuchFileException absent) {
            return false;
        } catch (IOException unreadable) {
            throw new IOException(UNREADABLE_ROOT_MESSAGE, unreadable);
        }
    }

    /** Counts the entries of one walk against the cardinality, byte and time budgets. */
    final class TreeMeter extends SimpleFileVisitor<Path> {
        private long bytes;
        private long files;
        private long directories;
        private long entries;

        @Override
        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
            enforceTimeout();
            entries = increment(entries, TRAVERSAL_ENTRY);
            directories = increment(directories, "directory");
            enforceCardinality(files, directories, entries);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
            enforceTimeout();
            entries = increment(entries, TRAVERSAL_ENTRY);
            files = increment(files, "file");
            enforceCardinality(files, directories, entries);
            if (attributes.isRegularFile()) {
                bytes = checkedAdd(bytes, attributes.size());
                if (bytes > maxBytes) {
                    throw new IOException("remote repository exceeds the configured clone byte limit");
                }
            }
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException failure) throws IOException {
            enforceTimeout();
            entries = increment(entries, TRAVERSAL_ENTRY);
            enforceCardinality(files, directories, entries);
            tolerateVanishedEntry(file, failure);
            return FileVisitResult.CONTINUE;
        }

        /** The listing of a removed directory can end without any failure: the root is checked again once listed. */
        @Override
        public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
            if (failure != null) tolerateVanishedEntry(directory, failure);
            if (destination.equals(directory) && !measuredRootExists()) throw new IOException(VANISHED_ROOT_MESSAGE);
            return FileVisitResult.CONTINUE;
        }

        TreeMetrics metrics() {
            return new TreeMetrics(bytes, files, directories, entries);
        }

        private long increment(long value, String counter) throws IOException {
            try {
                return Math.addExact(value, 1L);
            } catch (ArithmeticException exception) {
                throw new IOException("remote repository " + counter + " counter overflow", exception);
            }
        }

        private void enforceCardinality(long files, long directories, long traversalEntries) throws IOException {
            if (files > maxFiles) {
                throw new IOException("remote repository exceeds the configured clone file limit");
            }
            if (directories > maxDirectories) {
                throw new IOException("remote repository exceeds the configured clone directory limit");
            }
            if (traversalEntries > maxTraversalEntries) {
                throw new IOException("remote repository exceeds the configured clone traversal entry limit");
            }
        }
    }

    /**
     * An entry under the measured root removed while the tree is walked (a lock file of a background JGit maintenance,
     * for instance) holds neither bytes nor a file any more: it is skipped. The measured root itself vanishing fails
     * the budget with a stable message that names no path. Any other failure fails the budget.
     */
    void tolerateVanishedEntry(Path entry, IOException failure) throws IOException {
        if (!(failure instanceof NoSuchFileException)) throw failure;
        if (destination.equals(entry)) throw new IOException(VANISHED_ROOT_MESSAGE, failure);
    }

    int transportTimeoutSeconds() {
        long seconds = TimeUnit.NANOSECONDS.toSeconds(timeoutNanos);
        if (TimeUnit.SECONDS.toNanos(seconds) < timeoutNanos) seconds++;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, seconds));
    }

    int remainingTimeoutMillis() throws IOException {
        long remainingNanos = remainingNanos();
        if (remainingNanos <= 0L) throw timeoutFailure();
        long millis = TimeUnit.NANOSECONDS.toMillis(remainingNanos);
        if (TimeUnit.MILLISECONDS.toNanos(millis) < remainingNanos) millis++;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, millis));
    }

    int clampTimeoutMillis(int configuredMillis) {
        int remaining;
        try {
            remaining = remainingTimeoutMillis();
        } catch (IOException timeout) {
            throw new CloneDeadlineExceededException(timeout);
        }
        return configuredMillis <= 0 ? remaining : Math.min(configuredMillis, remaining);
    }

    void enforceTimeoutUnchecked() {
        try {
            enforceTimeout();
        } catch (IOException timeout) {
            throw new CloneDeadlineExceededException(timeout);
        }
    }

    void enforceTimeout() throws IOException {
        if (remainingNanos() <= 0L) throw timeoutFailure();
    }

    private long remainingNanos() {
        return timeoutNanos - (System.nanoTime() - startedNanos);
    }

    private IOException timeoutFailure() {
        return new IOException(TIMEOUT_MESSAGE);
    }

    private static long checkedAdd(long left, long right) throws IOException {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            throw new IOException("remote cache byte counter overflow", exception);
        }
    }

    record TreeMetrics(long bytes, long files, long directories, long traversalEntries) {
    }

    private static final class CloneDeadlineExceededException extends RuntimeException {
        private CloneDeadlineExceededException(IOException cause) {
            super(cause.getMessage(), cause);
        }
    }
}
