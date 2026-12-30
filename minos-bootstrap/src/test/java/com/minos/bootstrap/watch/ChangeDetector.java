package com.minos.bootstrap.watch;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** One of the two detection mechanisms the bench compares. It reports what it saw; it never indexes. */
interface ChangeDetector extends AutoCloseable {

    /** Returns once every directory is covered: a write made after this call must be reported. */
    void open() throws IOException;

    /** System subscriptions held now; zero for a mechanism that holds none. */
    int subscriptions();

    @Override
    void close();

    /**
     * What a detector reports: visible files that changed (portable paths relative to the project), or that events
     * may have been lost, or that the tree is no longer covered (a reason without any path).
     */
    record Signal(long atNanos, Set<String> paths, boolean eventsLost, Optional<String> coverageLost) {
        public Signal {
            paths = Set.copyOf(paths);
        }

        static Signal changed(Set<String> paths) {
            return new Signal(System.nanoTime(), paths, false, Optional.empty());
        }

        static Signal lostEvents() {
            return new Signal(System.nanoTime(), Set.of(), true, Optional.empty());
        }

        static Signal lostCoverage(Exception failure) {
            return new Signal(System.nanoTime(), Set.of(), false, Optional.of(failure.getClass().getSimpleName()));
        }
    }

    /** The two candidates of the design, both without a new dependency. */
    enum Mechanism {
        WATCH_SERVICE("watch-service") {
            @Override
            ChangeDetector detector(Path root, Duration pollInterval, Consumer<Signal> sink) {
                return new WatchServiceDetector(root, sink);
            }
        },
        POLLING("polling") {
            @Override
            ChangeDetector detector(Path root, Duration pollInterval, Consumer<Signal> sink) {
                return new MetadataPollingDetector(root, pollInterval, sink);
            }
        };

        private final String label;

        Mechanism(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        abstract ChangeDetector detector(Path root, Duration pollInterval, Consumer<Signal> sink);

        static Mechanism of(String label) {
            for (Mechanism mechanism : values()) {
                if (mechanism.label.equals(label)) return mechanism;
            }
            throw new IllegalArgumentException("unknown mechanism: " + label);
        }
    }
}
