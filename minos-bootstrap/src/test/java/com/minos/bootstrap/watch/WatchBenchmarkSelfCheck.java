package com.minos.bootstrap.watch;

import com.minos.bootstrap.watch.ChangeDetector.Mechanism;
import com.minos.bootstrap.watch.ChangeDetector.Signal;
import com.minos.bootstrap.watch.DetectionMeasures.Delays;
import com.minos.bootstrap.watch.DetectionMeasures.Modifications;
import com.minos.bootstrap.watch.DetectionMeasures.Operations;
import com.minos.bootstrap.watch.EditSession.Burst;
import com.minos.bootstrap.watch.EditSession.Update;
import com.minos.bootstrap.watch.WatchVerdict.Criterion;
import com.minos.bootstrap.watch.WatchVerdict.Repetitions;
import com.minos.bootstrap.watch.WatchVerdict.Status;
import com.minos.bootstrap.watch.WatchVerdict.Subject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Proves the bench on a small fixture before any measure: a write hidden on purpose must count as missed, an
 * obstructed operation as blocked, a late signal as slow, an update that runs on as unfinished, and the same
 * measures without the fault must find nothing. The faults enter where a real one would: between the detector and the
 * log, on the disk, or in the update.
 */
final class WatchBenchmarkSelfCheck {

    private static final Duration POLL = Duration.ofMillis(100);
    private static final Duration QUIET = Duration.ofMillis(100);
    private static final Duration LATE = Duration.ofSeconds(11);
    private static final int BURSTS = 3;
    private static final Repetitions REPETITIONS = new Repetitions(6, 6, 4, BURSTS, 8);
    private static final Subject SUBJECT = new Subject(GeneratedProject.Language.TYPESCRIPT, 8);
    private static final int HIDDEN = 2;
    private static final int LOST = 4;
    private static final int OBSTRUCTED = 2;

    private final Path workspace;
    private final Duration timeout;
    private final EditSession.Pacer hesitation;
    private final List<String> failures = new ArrayList<>();

    private WatchBenchmarkSelfCheck(Path workspace, Duration timeout, EditSession.Pacer hesitation) {
        this.workspace = workspace;
        this.hesitation = hesitation;
        this.timeout = timeout;
    }

    /**
     * What the bench got wrong; empty when it can be trusted.
     *
     * @param timeout    longest wait for any event of the check; beyond it, the check fails and says what it awaited
     * @param hesitation runs in the writing thread between a burst and its pause; the tests hold the writer up there
     */
    static List<String> run(Path workspace, Duration timeout, EditSession.Pacer hesitation)
            throws IOException, InterruptedException {
        WatchBenchmarkSelfCheck check = new WatchBenchmarkSelfCheck(workspace, timeout, hesitation);
        for (Mechanism mechanism : Mechanism.values()) {
            check.modifications(mechanism);
            check.delays(mechanism);
            check.session(mechanism, true);
            check.session(mechanism, false);
        }
        check.operations();
        return List.copyOf(check.failures);
    }

    /** Rank 2 is hidden without a word; rank 4 is hidden too, but the loss is declared; the others go through. */
    private void modifications(Mechanism mechanism) throws IOException, InterruptedException {
        Path root = project("modifications-" + mechanism.label());
        List<Modification> plan = appends(root, REPETITIONS.modifications());
        SignalLog log = new SignalLog();
        Consumer<Signal> faulty = signal -> {
            Set<String> paths = new TreeSet<>(signal.paths());
            if (paths.removeAll(plan.get(HIDDEN).expected())) log.expire(plan.get(HIDDEN).expected());
            if (paths.removeAll(plan.get(LOST).expected())) log.accept(Signal.lostEvents());
            if (!paths.isEmpty()) log.accept(new Signal(signal.atNanos(), paths, false, Optional.empty()));
        };
        Modifications measured;
        try (ChangeDetector detector = mechanism.detector(root, POLL, faulty)) {
            detector.open();
            measured = DetectionMeasures.modifications(plan, List.of(1, 1, 1, 1, 1, 1), log, timeout);
        }
        String name = mechanism.label() + " hidden write";
        expect(name, new Modifications(6, 4, 1, List.of(HIDDEN), false), measured);
        expect(name + " verdict", Status.NOT_HELD, status("missedModifications",
                Optional.of(measured), Optional.empty(), Optional.empty(), Optional.empty()));
        Modifications sound = new Modifications(6, 6, 0, List.of(), false);
        expect(mechanism.label() + " nothing hidden verdict", Status.HELD, status("missedModifications",
                Optional.of(sound), Optional.empty(), Optional.empty(), Optional.empty()));
    }

    /** The last write is announced eleven seconds late, the third is never announced: the other two are prompt. */
    private void delays(Mechanism mechanism) throws IOException, InterruptedException {
        Path root = project("delays-" + mechanism.label());
        List<Modification> writes = appends(root, REPETITIONS.writes());
        SignalLog log = new SignalLog();
        Consumer<Signal> faulty = signal -> {
            if (signal.paths().equals(writes.get(2).expected())) {
                log.expire(signal.paths());
                return;
            }
            boolean late = signal.paths().equals(writes.get(3).expected());
            log.accept(new Signal(signal.atNanos() + (late ? LATE.toNanos() : 0L), signal.paths(),
                    signal.eventsLost(), signal.coverageLost()));
        };
        Delays measured;
        try (ChangeDetector detector = mechanism.detector(root, POLL, faulty)) {
            detector.open();
            measured = DetectionMeasures.delays(writes, log, timeout, 0, new Random(1));
        }
        String name = mechanism.label() + " late signal";
        List<Long> nanos = measured.nanos();
        expect(name + " count", REPETITIONS.writes(), nanos.size());
        expect(name + " undetected", 1, measured.undetected());
        expect(name + " hidden", Long.MAX_VALUE, nanos.get(2));
        expect(name + " measured late", true, nanos.get(3) >= LATE.toNanos() && nanos.get(3) != Long.MAX_VALUE);
        expect(name + " prompt", true, nanos.get(0) > 0 && nanos.get(0) < LATE.toNanos()
                && nanos.get(1) > 0 && nanos.get(1) < LATE.toNanos());
        expect(name + " verdict", Status.NOT_HELD, status("detectionP95Millis",
                Optional.empty(), Optional.empty(), Optional.of(measured), Optional.empty()));
    }

    /**
     * Three bursts, paced by events and never by comparing the clocks of two threads. With {@code fault}, the update
     * of the first burst ends only once the third is written: the first burst is overtaken and the second shares the
     * update of the third, so one burst in three is finished. Without it, no pause ends before an update that started
     * in it has ended, so the three are finished.
     */
    private void session(Mechanism mechanism, boolean fault) throws IOException, InterruptedException {
        String name = mechanism.label() + (fault ? " unfinished update" : " finished updates");
        Path root = project("session-" + mechanism.label() + (fault ? "-fault" : ""));
        List<Path> files = GeneratedProject.sources(root, GeneratedProject.Language.TYPESCRIPT);
        Rendezvous rendezvous = new Rendezvous(fault, timeout);
        SignalLog log = new SignalLog();
        EditSession.Report report;
        try (ChangeDetector detector = mechanism.detector(root, POLL, log)) {
            detector.open();
            report = EditSession.replay(List.of(burst(), burst(), burst()), root, files, log, QUIET, rendezvous::update,
                    (index, pause) -> {
                        hesitation.pause(index, pause);
                        rendezvous.pause(index);
                    });
        }
        rendezvous.expired().ifPresent(awaited ->
                failures.add(name + ": waited more than " + timeout.toMillis() + " ms for " + awaited));
        expect(name + " bursts", BURSTS, report.bursts());
        expect(name + " count", fault ? 1 : BURSTS, report.finishedBeforeNext());
        expect(name + " verdict", fault ? Status.NOT_HELD : Status.HELD, status("updatesFinishedBeforeNextBurst",
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(report)));
    }

    /**
     * Where the writer and the updates meet. Every wait is bounded: the first one that lasts too long is kept as the
     * cause, and releases all the others so that the session ends.
     */
    private static final class Rendezvous {
        private final boolean fault;
        private final Duration timeout;
        private int written;
        private int startedIn;
        private int endedIn;
        private boolean paused;
        private boolean over;
        private String expired;

        private Rendezvous(boolean fault, Duration timeout) {
            this.fault = fault;
            this.timeout = timeout;
        }

        /** Called by the writer once burst {@code index} is written. */
        private synchronized void pause(int index) throws InterruptedException {
            written = index + 1;
            paused = true;
            notifyAll();
            if (fault && index == 0) {
                await("the start of the first update", () -> startedIn > 0);
            } else if (!fault || index == BURSTS - 1) {
                await("the end of an update started after burst " + index, () -> endedIn >= written);
            }
            paused = false;
            over = index == BURSTS - 1;
            notifyAll();
        }

        /** An update starts only in a pause: before, its burst would not be entirely written. */
        private synchronized Update update() {
            long started = System.nanoTime();
            try {
                await("a pause of the writer", () -> paused || over);
                started = System.nanoTime();
                int burst = written;
                boolean first = startedIn == 0;
                startedIn = burst;
                notifyAll();
                if (fault && first) await("the third burst", () -> written == BURSTS);
                long ended = System.nanoTime();
                endedIn = burst;
                notifyAll();
                return new Update(started, ended, true);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return new Update(started, System.nanoTime(), false);
            }
        }

        private synchronized Optional<String> expired() {
            return Optional.ofNullable(expired);
        }

        private void await(String awaited, BooleanSupplier reached) throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (expired == null && !reached.getAsBoolean()) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    expired = awaited;
                    notifyAll();
                } else {
                    wait(Math.max(1L, TimeUnit.NANOSECONDS.toMillis(remaining)));
                }
            }
        }
    }

    /** No detector: a rename whose destination is taken fails on every system, the five others go through. */
    private void operations() throws IOException, InterruptedException {
        Path root = project("operations");
        List<Path> directories = DetectionMeasures.prepareDirectories(root.resolve("src"), REPETITIONS.operations());
        Path occupied = Files.createDirectory(DetectionMeasures.renamed(directories.get(OBSTRUCTED)));
        Files.writeString(occupied.resolve("occupied.ts"), "export {};\n");
        Operations measured = DetectionMeasures.operations(directories, 0, new Random(1), new SignalLog(),
                Duration.ZERO);
        expect("obstructed operation", List.of(OBSTRUCTED), measured.blocked());
        expect("obstructed operation count", REPETITIONS.operations(), measured.attempted());
        expect("obstructed operation verdict", Status.NOT_HELD, status("blockedOperations",
                Optional.empty(), Optional.of(measured), Optional.empty(), Optional.empty()));
    }

    private static Status status(String criterion, Optional<Modifications> modifications,
                                 Optional<Operations> operations, Optional<Delays> delays,
                                 Optional<EditSession.Report> session) {
        return WatchVerdict.judge(REPETITIONS, SUBJECT, modifications, operations, delays, session).stream()
                .filter(candidate -> candidate.name().equals(criterion))
                .map(Criterion::status).findFirst().orElseThrow();
    }

    private Path project(String name) throws IOException {
        return GeneratedProject.create(workspace.resolve(name), GeneratedProject.Language.TYPESCRIPT, 8, null);
    }

    private static List<Modification> appends(Path root, int count) throws IOException {
        return GeneratedProject.sources(root, GeneratedProject.Language.TYPESCRIPT).stream().limit(count)
                .map(file -> Modification.append(root, file)).toList();
    }

    private static Burst burst() {
        return new Burst(1, Duration.ZERO, Duration.ZERO);
    }

    private void expect(String name, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            failures.add(name + ": expected " + expected + " but the bench found " + actual);
        }
    }
}
