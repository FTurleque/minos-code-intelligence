package com.minos.bootstrap.watch;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The replayed editing session: bursts of writes separated by pauses, whatever the index does meanwhile. The loop
 * that answers them is the one the design describes: wait for a signal, let a quiet period pass, index once, catch up.
 */
final class EditSession {

    static final String RESOURCE = "/watch/edit-session.tsv";

    private EditSession() {
    }

    /** {@code pauseAfter} separates the last write of this burst from the first write of the next one. */
    record Burst(int files, Duration gap, Duration pauseAfter) {
    }

    /** First and last write of a burst. */
    record Window(long firstWriteNanos, long lastWriteNanos) {
    }

    /** {@code current}: the update succeeded and nothing visible changed while it ran. */
    record Update(long startNanos, long endNanos, boolean current) {
    }

    /** Runs one update and times it. A failed update is one that is not {@code current}, never an exception. */
    @FunctionalInterface
    interface Updater {
        Update update();
    }

    /** Lets the pause after burst {@code index} pass; the self-check replaces the clock by events. */
    @FunctionalInterface
    interface Pacer {
        void pause(int index, Duration pause) throws InterruptedException;
    }

    /**
     * {@code finishedBeforeNext} counts the bursts whose update started after their last write and ended before the
     * first write of the next one; a burst that shares its update with the next one is not finished.
     * {@code finishedUpdates} counts the launched updates that finished a burst.
     */
    record Report(int bursts, int updates, int finishedBeforeNext, int finishedUpdates, long sessionNanos, long indexingNanos,
                  long currentNanos, boolean interrupted) {

        static Report of(List<Window> windows, long sessionEndNanos, List<Update> updates, boolean interrupted) {
            int finished = 0;
            long current = 0L;
            for (int index = 0; index < windows.size(); index++) {
                long next = index + 1 < windows.size() ? windows.get(index + 1).firstWriteNanos() : sessionEndNanos;
                long lastWrite = windows.get(index).lastWriteNanos();
                // Time left before the next burst; negative when even the first update to end came too late.
                long upToDate = updates.stream()
                        .filter(update -> covers(update, lastWrite))
                        .mapToLong(update -> next - update.endNanos()).max().orElse(-1L);
                if (upToDate >= 0) {
                    finished++;
                    current += upToDate;
                }
            }
            int finishedUpdates = (int) updates.stream().filter(update -> finishes(update, windows, sessionEndNanos))
                    .count();
            long indexing = updates.stream()
                    .mapToLong(update -> Math.max(0L, earlier(update.endNanos(), sessionEndNanos) - update.startNanos()))
                    .sum();
            long session = windows.isEmpty() ? 0L : sessionEndNanos - windows.getFirst().firstWriteNanos();
            return new Report(windows.size(), updates.size(), finished, finishedUpdates, session, indexing, current, interrupted);
        }

        private static boolean covers(Update update, long lastWrite) {
            return update.current() && update.startNanos() - lastWrite >= 0;
        }

        private static boolean finishes(Update update, List<Window> windows, long sessionEndNanos) {
            for (int index = 0; index < windows.size(); index++) {
                long next = index + 1 < windows.size() ? windows.get(index + 1).firstWriteNanos() : sessionEndNanos;
                if (covers(update, windows.get(index).lastWriteNanos()) && next - update.endNanos() >= 0) return true;
            }
            return false;
        }

        private static long earlier(long first, long second) {
            return first - second < 0 ? first : second;
        }
    }

    static List<Burst> bundled() throws IOException {
        try (InputStream input = EditSession.class.getResourceAsStream(RESOURCE)) {
            if (input == null) throw new IOException("missing resource " + RESOURCE);
            return parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** One burst per line: files, gap between two writes in milliseconds, pause after the burst in seconds. */
    static List<Burst> parse(String text) {
        return text.lines().filter(line -> !line.isBlank() && !line.startsWith("#")).map(line -> {
            String[] fields = line.split("\t", -1);
            if (fields.length != 3) throw new IllegalArgumentException("expected three fields: " + line);
            return new Burst(Integer.parseInt(fields[0]), Duration.ofMillis(Long.parseLong(fields[1])),
                    Duration.ofSeconds(Long.parseLong(fields[2])));
        }).toList();
    }

    /** {@code files} are existing sources, taken in turn; a file can be edited by several bursts. */
    static Report replay(List<Burst> bursts, Path root, List<Path> files, SignalLog log, Duration quiet,
                         Updater updater, Pacer pacer) throws IOException, InterruptedException {
        List<Window> windows = new ArrayList<>();
        AtomicLong sessionEnd = new AtomicLong();
        CountDownLatch ended = new CountDownLatch(1);
        AtomicReference<Exception> writerFailure = new AtomicReference<>();
        int before = log.count();
        Thread writer = Thread.ofPlatform().daemon().name("bench-session").start(() -> {
            try {
                write(bursts, root, files, windows, pacer);
            } catch (IOException | InterruptedException | RuntimeException failure) {
                writerFailure.set(failure);
            } finally {
                sessionEnd.set(System.nanoTime());
                ended.countDown();
            }
        });
        List<Update> updates = follow(log, before, quiet, updater, ended);
        boolean interrupted = log.coverageLost();
        if (interrupted) writer.interrupt();
        writer.join();
        if (writerFailure.get() != null && !interrupted) {
            throw new IOException("the session could not be replayed", writerFailure.get());
        }
        return Report.of(windows, sessionEnd.get(), updates, interrupted);
    }

    private static void write(List<Burst> bursts, Path root, List<Path> files, List<Window> windows, Pacer pacer)
            throws IOException, InterruptedException {
        Iterator<Path> next = files.iterator();
        for (int index = 0; index < bursts.size(); index++) {
            Burst burst = bursts.get(index);
            long first = System.nanoTime();
            for (int file = 0; file < burst.files(); file++) {
                if (file > 0) TimeUnit.NANOSECONDS.sleep(burst.gap().toNanos());
                if (!next.hasNext()) next = files.iterator();
                Modification.append(root, next.next()).apply();
            }
            windows.add(new Window(first, System.nanoTime()));
            pacer.pause(index, burst.pauseAfter());
        }
    }

    private static List<Update> follow(SignalLog log, int alreadySeen, Duration quiet, Updater updater,
                                       CountDownLatch ended) throws InterruptedException {
        List<Update> updates = new ArrayList<>();
        int consumed = alreadySeen;
        long step = TimeUnit.MILLISECONDS.toNanos(20);
        while (ended.getCount() > 0 && !log.coverageLost()) {
            if (!log.awaitMoreThan(consumed, step)) continue;
            do {
                consumed = log.count();
            } while (log.awaitMoreThan(consumed, quiet.toNanos()));
            if (ended.getCount() == 0) break;
            updates.add(updater.update());
        }
        return updates;
    }
}
