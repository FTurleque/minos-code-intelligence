package com.minos.bootstrap.watch;

import com.minos.discovery.ProjectIgnorePolicy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * {@code java.nio.file.WatchService} of the JDK, one subscription per covered directory. A new directory is subscribed
 * first and listed next, so a file written between the two is reported by one or the other.
 */
final class WatchServiceDetector implements ChangeDetector {

    private final Path root;
    private final Consumer<Signal> sink;
    private final Map<WatchKey, Path> directories = new ConcurrentHashMap<>();
    private WatchService service;
    private Thread thread;

    WatchServiceDetector(Path root, Consumer<Signal> sink) {
        this.root = root;
        this.sink = sink;
    }

    @Override
    public void open() throws IOException {
        service = root.getFileSystem().newWatchService();
        try {
            cover(ProjectIgnorePolicy.load(root), root, new TreeSet<>());
        } catch (IOException | RuntimeException failure) {
            service.close();
            throw failure;
        }
        thread = Thread.ofPlatform().daemon().name("bench-watch-service").start(this::run);
    }

    @Override
    public int subscriptions() {
        return directories.size();
    }

    private void run() {
        try {
            while (true) {
                WatchKey key = service.take();
                // A new policy for each burst of events: a kept one would apply the rules of the past.
                ProjectIgnorePolicy policy = ProjectIgnorePolicy.load(root);
                Set<String> changed = new TreeSet<>();
                boolean lost = false;
                while (key != null) {
                    lost |= drain(policy, key, changed);
                    key = service.poll();
                }
                if (lost) {
                    // The creation of a directory may be among the lost events: the whole tree is read and subscribed
                    // again before the loss is declared, so that nothing written after the declaration goes unseen.
                    cover(ProjectIgnorePolicy.load(root), root, new TreeSet<>());
                    sink.accept(Signal.lostEvents());
                }
                if (!changed.isEmpty()) sink.accept(Signal.changed(changed));
            }
        } catch (ClosedWatchServiceException closed) {
            // Expected end: close() was called.
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException failure) {
            sink.accept(Signal.lostCoverage(failure));
        }
    }

    /** Returns whether the system declared lost events. */
    private boolean drain(ProjectIgnorePolicy policy, WatchKey key, Set<String> changed) throws IOException {
        boolean lost = false;
        Path directory = directories.get(key);
        for (WatchEvent<?> event : key.pollEvents()) {
            if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                lost = true;
            } else if (directory != null) {
                handle(policy, event.kind(), directory.resolve((Path) event.context()), changed);
            }
        }
        if (!key.reset()) {
            directories.remove(key);
            if (root.equals(directory)) throw new NoSuchFileException("project root");
        }
        return lost;
    }

    private void handle(ProjectIgnorePolicy policy, WatchEvent.Kind<?> kind, Path path, Set<String> changed)
            throws IOException {
        if (kind == StandardWatchEventKinds.ENTRY_DELETE) forget(path);
        BasicFileAttributes attributes = attributes(path);
        if (attributes != null && attributes.isDirectory()) {
            // Windows also reports the parent directory of a changed file as modified: it says nothing by itself.
            if (kind == StandardWatchEventKinds.ENTRY_CREATE
                    && VisibleTree.isCovered(policy, root.relativize(path), attributes)) {
                cover(policy, path, changed);
            }
            return;
        }
        report(policy, path, changed);
    }

    private void cover(ProjectIgnorePolicy policy, Path directory, Set<String> found) throws IOException {
        try {
            directories.put(directory.register(service, StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE), directory);
            try (DirectoryStream<Path> children = Files.newDirectoryStream(directory)) {
                for (Path child : children) {
                    BasicFileAttributes attributes = attributes(child);
                    if (attributes == null) continue;
                    if (!attributes.isDirectory()) {
                        report(policy, child, found);
                    } else if (VisibleTree.isCovered(policy, root.relativize(child), attributes)) {
                        cover(policy, child, found);
                    }
                }
            }
        } catch (IOException | DirectoryIteratorException failure) {
            // A directory that went away meanwhile needs no subscription; any other failure leaves a hole.
            if (directory.equals(root) || Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) throw failure;
        }
    }

    /** Releases the subscriptions below a deleted or renamed directory. */
    private void forget(Path path) {
        directories.entrySet().removeIf(entry -> {
            if (!entry.getValue().startsWith(path)) return false;
            entry.getKey().cancel();
            return true;
        });
    }

    private void report(ProjectIgnorePolicy policy, Path file, Set<String> changed) {
        Path relative = root.relativize(file);
        if (VisibleTree.isVisible(policy, relative)) changed.add(VisibleTree.portable(relative));
    }

    private static BasicFileAttributes attributes(Path path) {
        try {
            return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException gone) {
            return null;
        }
    }

    @Override
    public void close() {
        try {
            service.close();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        join(thread);
    }

    static void join(Thread thread) {
        try {
            if (!thread.join(Duration.ofSeconds(30))) throw new IllegalStateException("the detector does not stop");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
