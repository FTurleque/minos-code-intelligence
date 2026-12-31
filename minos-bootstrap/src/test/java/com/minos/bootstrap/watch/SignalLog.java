package com.minos.bootstrap.watch;

import com.minos.bootstrap.watch.ChangeDetector.Signal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Every signal of a detector, in order; the bench decides on it and never on what it knows it wrote. */
final class SignalLog implements Consumer<Signal> {

    enum Outcome {
        /** A signal later than the write names the file. */
        DETECTED,
        /** No signal names the file, but the detector declared that events may have been lost. */
        LOSS_SIGNALLED,
        /** The detector declared that it no longer covers the tree. */
        COVERAGE_LOST,
        /** Nothing was said before the deadline. */
        MISSED
    }

    /** {@code atNanos} is the time of the signal that decided, or the deadline of a missed write. */
    record Observation(Outcome outcome, long atNanos) {
    }

    private final List<Signal> signals = new ArrayList<>();
    private final Set<String> expired = new HashSet<>();

    @Override
    public synchronized void accept(Signal signal) {
        signals.add(signal);
        notifyAll();
    }

    /** Waits until a signal at or after {@code sinceNanos} decides for a write of one of {@code paths}. */
    synchronized Observation await(Set<String> paths, long sinceNanos, long deadlineNanos) throws InterruptedException {
        while (true) {
            Observation decided = decide(paths, sinceNanos);
            if (decided != null) return decided;
            if (expired.containsAll(paths) || !waitUntil(deadlineNanos)) return new Observation(Outcome.MISSED, deadlineNanos);
        }
    }

    /**
     * Ends at once the waits for {@code paths}, as if their deadline had passed. For the self-check, which knows that
     * the signal it hides will never come; a signal already in the log still decides.
     */
    synchronized void expire(Set<String> paths) {
        expired.addAll(paths);
        notifyAll();
    }

    private Observation decide(Set<String> paths, long sinceNanos) {
        Observation declared = null;
        for (Signal signal : signals) {
            if (signal.coverageLost().isPresent()) {
                if (declared == null) declared = new Observation(Outcome.COVERAGE_LOST, signal.atNanos());
            } else if (signal.atNanos() - sinceNanos >= 0) {
                if (signal.paths().stream().anyMatch(paths::contains)) {
                    return new Observation(Outcome.DETECTED, signal.atNanos());
                }
                if (signal.eventsLost() && declared == null) {
                    declared = new Observation(Outcome.LOSS_SIGNALLED, signal.atNanos());
                }
            }
        }
        return declared;
    }

    synchronized int count() {
        return signals.size();
    }

    synchronized boolean coverageLost() {
        return signals.stream().anyMatch(signal -> signal.coverageLost().isPresent());
    }

    /** Waits for a declared loss of coverage; false when the detector still covers the tree after the timeout. */
    synchronized boolean awaitCoverageLost(long timeoutNanos) throws InterruptedException {
        long deadline = System.nanoTime() + timeoutNanos;
        while (!coverageLost()) {
            if (!waitUntil(deadline)) return false;
        }
        return true;
    }

    /** Waits for a signal beyond the first {@code known}; false when none came in time. */
    synchronized boolean awaitMoreThan(int known, long timeoutNanos) throws InterruptedException {
        long deadline = System.nanoTime() + timeoutNanos;
        while (signals.size() <= known) {
            if (!waitUntil(deadline)) return false;
        }
        return true;
    }

    private boolean waitUntil(long deadlineNanos) throws InterruptedException {
        long remaining = deadlineNanos - System.nanoTime();
        if (remaining <= 0) return false;
        wait(Math.max(1L, TimeUnit.NANOSECONDS.toMillis(remaining)));
        return true;
    }
}
