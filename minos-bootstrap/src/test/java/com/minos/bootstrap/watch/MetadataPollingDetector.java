package com.minos.bootstrap.watch;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Periodic comparison of size and modification time. The pause runs between two passes, not between two starts. */
final class MetadataPollingDetector implements ChangeDetector {

    /** A pass can meet a transient refusal (a file being deleted on Windows); a lasting one loses the coverage. */
    private static final int MAX_CONSECUTIVE_FAILURES = 3;

    private final Path root;
    private final Duration interval;
    private final Consumer<Signal> sink;
    private final CountDownLatch stopped = new CountDownLatch(1);
    private final List<Long> passNanos = new ArrayList<>();
    private Map<String, VisibleTree.Metadata> known;
    private Thread thread;

    MetadataPollingDetector(Path root, Duration interval, Consumer<Signal> sink) {
        this.root = root;
        this.interval = interval;
        this.sink = sink;
    }

    @Override
    public void open() throws IOException {
        known = VisibleTree.scan(root);
        thread = Thread.ofPlatform().daemon().name("bench-polling").start(this::run);
    }

    @Override
    public int subscriptions() {
        return 0;
    }

    /** Durations of the completed passes; read once the detector is closed. */
    List<Long> passNanos() {
        return List.copyOf(passNanos);
    }

    private void run() {
        int failures = 0;
        try {
            while (!stopped.await(interval.toNanos(), TimeUnit.NANOSECONDS)) {
                try {
                    pass();
                    failures = 0;
                } catch (IOException | RuntimeException failure) {
                    if (++failures == MAX_CONSECUTIVE_FAILURES) {
                        sink.accept(Signal.lostCoverage(failure));
                        return;
                    }
                }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void pass() throws IOException {
        long started = System.nanoTime();
        Map<String, VisibleTree.Metadata> current = VisibleTree.scan(root);
        passNanos.add(System.nanoTime() - started);
        Set<String> changed = new TreeSet<>();
        for (Map.Entry<String, VisibleTree.Metadata> file : current.entrySet()) {
            if (!file.getValue().equals(known.get(file.getKey()))) changed.add(file.getKey());
        }
        for (String path : known.keySet()) {
            if (!current.containsKey(path)) changed.add(path);
        }
        known = current;
        if (!changed.isEmpty()) sink.accept(Signal.changed(changed));
    }

    @Override
    public void close() {
        stopped.countDown();
        WatchServiceDetector.join(thread);
    }
}
