package com.minos.bootstrap.watch;

import com.minos.bootstrap.watch.SignalLog.Observation;
import com.minos.bootstrap.watch.SignalLog.Outcome;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * The first four criteria, measured on real files against an open detector. Nothing here knows which detector it
 * faces, nor whether the self-check altered its signals.
 */
final class DetectionMeasures {

    /** Longest random pause before an isolated write, so that writes fall anywhere in a polling period. */
    private static final int MAX_JITTER_MILLIS = 3_000;

    private DetectionMeasures() {
    }

    /** {@code missed} are the ranks of the modifications nothing was said about. */
    record Modifications(int applied, int detected, int lossSignalled, List<Integer> missed, boolean coverageLost) {

        /** Both rounds together; the ranks of the second follow those of the first. */
        Modifications plus(Modifications next) {
            List<Integer> all = new ArrayList<>(missed);
            next.missed.forEach(rank -> all.add(applied + rank));
            return new Modifications(applied + next.applied, detected + next.detected,
                    lossSignalled + next.lossSignalled, List.copyOf(all), coverageLost || next.coverageLost);
        }
    }

    /** Delay of each isolated write; {@link Long#MAX_VALUE} for a write no signal named. */
    record Delays(List<Long> nanos, boolean coverageLost) {
        Delays plus(Delays next) {
            return new Delays(joined(nanos, next.nanos), coverageLost || next.coverageLost);
        }

        int undetected() {
            return (int) nanos.stream().filter(value -> value == Long.MAX_VALUE).count();
        }
    }

    /**
     * {@code blocked} are the ranks of the operations the user could not complete. A detector that lost its coverage
     * meanwhile no longer held anything: its operations prove nothing.
     */
    record Operations(int attempted, List<Integer> blocked, List<Long> nanos, boolean coverageLost) {

        /** Both rounds together; the ranks of the second follow those of the first. */
        Operations plus(Operations next) {
            List<Integer> all = new ArrayList<>(blocked);
            next.blocked.forEach(rank -> all.add(attempted + rank));
            return new Operations(attempted + next.attempted, List.copyOf(all), joined(nanos, next.nanos),
                    coverageLost || next.coverageLost);
        }
    }

    private static List<Long> joined(List<Long> first, List<Long> second) {
        List<Long> all = new ArrayList<>(first);
        all.addAll(second);
        return List.copyOf(all);
    }

    /** A quarter of the modifications one by one, a quarter in bursts of ten, the rest in a single burst. */
    static List<Integer> groupSizes(int count) {
        List<Integer> sizes = new ArrayList<>();
        int quarter = count / 4;
        for (int index = 0; index < quarter; index++) sizes.add(1);
        for (int index = 0; index < quarter / 10; index++) sizes.add(10);
        int rest = count - sizes.stream().mapToInt(Integer::intValue).sum();
        if (rest > 0) sizes.add(rest);
        return List.copyOf(sizes);
    }

    static Modifications modifications(List<Modification> plan, List<Integer> groupSizes, SignalLog log,
                                       Duration timeout) throws IOException, InterruptedException {
        int detected = 0;
        int lossSignalled = 0;
        int applied = 0;
        List<Integer> missed = new ArrayList<>();
        for (int size : groupSizes) {
            long[] started = new long[size];
            for (int index = 0; index < size; index++) {
                started[index] = System.nanoTime();
                plan.get(applied + index).apply();
            }
            long deadline = System.nanoTime() + timeout.toNanos();
            for (int index = 0; index < size; index++) {
                Observation observed = log.await(plan.get(applied + index).expected(), started[index], deadline);
                switch (observed.outcome()) {
                    case DETECTED -> detected++;
                    case LOSS_SIGNALLED -> lossSignalled++;
                    case MISSED -> missed.add(applied + index);
                    case COVERAGE_LOST -> {
                        return new Modifications(applied + index, detected, lossSignalled, List.copyOf(missed), true);
                    }
                }
            }
            applied += size;
        }
        return new Modifications(applied, detected, lossSignalled, List.copyOf(missed), false);
    }

    /** The delay runs from just before the write to the signal that names the file. */
    static Delays delays(List<Modification> writes, SignalLog log, Duration timeout, int jitterMillis, Random random)
            throws IOException, InterruptedException {
        List<Long> delays = new ArrayList<>();
        for (Modification write : writes) {
            if (jitterMillis > 0) TimeUnit.MILLISECONDS.sleep(random.nextInt(jitterMillis));
            long started = System.nanoTime();
            write.apply();
            Observation observed = log.await(write.expected(), started, System.nanoTime() + timeout.toNanos());
            if (observed.outcome() == Outcome.COVERAGE_LOST) return new Delays(List.copyOf(delays), true);
            delays.add(observed.outcome() == Outcome.DETECTED ? observed.atNanos() - started : Long.MAX_VALUE);
        }
        return new Delays(List.copyOf(delays), false);
    }

    static int maxJitterMillis() {
        return MAX_JITTER_MILLIS;
    }

    /** Creates the directories the operations use, before the detector opens: each one holds two nested levels. */
    static List<Path> prepareDirectories(Path sources, int count) throws IOException {
        List<Path> directories = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            Path directory = sources.resolve("bench-operation-" + index);
            Path nested = Files.createDirectories(directory.resolve("nested").resolve("deep"));
            for (Path parent : List.of(directory, nested.getParent(), nested)) {
                Files.writeString(parent.resolve("file.ts"), "export const benchValue = 1;\n",
                        StandardOpenOption.CREATE_NEW);
            }
            directories.add(directory);
        }
        return List.copyOf(directories);
    }

    static Path renamed(Path directory) {
        return directory.resolveSibling(directory.getFileName() + "-renamed");
    }

    /**
     * Renames the even directories and deletes the odd ones, once each: a tool that retries is not simulated.
     * {@code settle} is the time the detector has, after the last operation, to declare that it lost its coverage.
     */
    static Operations operations(List<Path> directories, int pauseMillis, Random random, SignalLog log,
                                 Duration settle) throws InterruptedException {
        List<Integer> blocked = new ArrayList<>();
        List<Long> nanos = new ArrayList<>();
        for (int index = 0; index < directories.size(); index++) {
            if (pauseMillis > 0) TimeUnit.MILLISECONDS.sleep(random.nextInt(pauseMillis));
            Path directory = directories.get(index);
            long started = System.nanoTime();
            if (!(index % 2 == 0 ? rename(directory) : delete(directory))) blocked.add(index);
            nanos.add(System.nanoTime() - started);
        }
        return new Operations(directories.size(), List.copyOf(blocked), List.copyOf(nanos),
                log.awaitCoverageLost(settle.toNanos()));
    }

    private static boolean rename(Path directory) {
        Path destination = renamed(directory);
        try {
            Files.move(directory, destination);
            return isAbsent(directory) && Files.isRegularFile(destination.resolve("nested/deep/file.ts"));
        } catch (IOException refused) {
            return false;
        }
    }

    private static boolean delete(Path directory) {
        try {
            Files.walkFileTree(directory, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                    Files.delete(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path visited, IOException failure) throws IOException {
                    if (failure != null) throw failure;
                    Files.delete(visited);
                    return FileVisitResult.CONTINUE;
                }
            });
            return isAbsent(directory);
        } catch (IOException refused) {
            return false;
        }
    }

    private static boolean isAbsent(Path path) {
        return !Files.exists(path, LinkOption.NOFOLLOW_LINKS);
    }
}
