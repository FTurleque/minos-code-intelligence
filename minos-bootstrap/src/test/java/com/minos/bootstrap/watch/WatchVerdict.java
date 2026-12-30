package com.minos.bootstrap.watch;

import com.minos.bootstrap.watch.DetectionMeasures.Delays;
import com.minos.bootstrap.watch.DetectionMeasures.Modifications;
import com.minos.bootstrap.watch.DetectionMeasures.Operations;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.ToLongFunction;

/**
 * The decision rule of the design (D6), written before any measure. One mechanism on one system; the rule is met
 * when the same mechanism holds the five criteria on Windows and on WSL2, which the reader checks.
 */
final class WatchVerdict {

    static final long MAX_MEDIAN_NANOS = Duration.ofSeconds(5).toNanos();
    static final long MAX_P95_NANOS = Duration.ofSeconds(10).toNanos();

    private WatchVerdict() {
    }

    enum Status {
        HELD,
        NOT_HELD,
        /** Fewer repetitions than the rule asks for, or a measure cut short: never a criterion that is held. */
        NOT_MEASURED
    }

    record Criterion(String name, String value, String threshold, Status status) {
    }

    /** How many times each measure is repeated; the rule speaks only with {@link #RULE}. */
    record Repetitions(int modifications, int operations, int writes, int bursts, int files) {
        static final Repetitions RULE = new Repetitions(200, 50, 30, 20, 1_500);
    }

    /** The project the measures ran on. */
    record Subject(GeneratedProject.Language language, int files) {

        /** The rule names TypeScript and "about" so many files: a tenth more or less is accepted. */
        private boolean answers(Repetitions required) {
            return language == GeneratedProject.Language.TYPESCRIPT
                    && Math.abs(files - required.files()) * 10L <= required.files();
        }
    }

    static List<Criterion> judge(Repetitions required, Subject subject, Optional<Modifications> modifications,
                                 Optional<Operations> operations, Optional<Delays> delays,
                                 Optional<EditSession.Report> session) {
        return List.of(
                missed(required, modifications),
                blocked(required, operations),
                delay("detectionMedianMillis", WatchVerdict::median, MAX_MEDIAN_NANOS, required, delays),
                delay("detectionP95Millis", values -> percentile(values, 0.95), MAX_P95_NANOS, required, delays),
                finished(required, subject, session));
    }

    /** A broken criterion is enough to refuse; without one, a missing criterion forbids to conclude. */
    static Status overall(List<Criterion> criteria) {
        List<Status> statuses = criteria.stream().map(Criterion::status).toList();
        if (statuses.contains(Status.NOT_HELD)) return Status.NOT_HELD;
        return statuses.contains(Status.NOT_MEASURED) ? Status.NOT_MEASURED : Status.HELD;
    }

    /** The mean of the two middle values for an even count; undetected as soon as one of them is. */
    static long median(List<Long> values) {
        List<Long> sorted = values.stream().sorted().toList();
        long upper = sorted.get(sorted.size() / 2);
        if (sorted.size() % 2 == 1 || upper == Long.MAX_VALUE) return upper;
        long lower = sorted.get(sorted.size() / 2 - 1);
        return lower + (upper - lower) / 2;
    }

    private static Criterion missed(Repetitions required, Optional<Modifications> measure) {
        int count = measure.map(value -> value.missed().size()).orElse(0);
        boolean complete = measure.isPresent() && !measure.get().coverageLost()
                && measure.get().applied() >= required.modifications();
        String value = measure.map(taken -> count + "/" + taken.applied()).orElse("-");
        return new Criterion("missedModifications", value, "0", status(count == 0, complete));
    }

    private static Criterion blocked(Repetitions required, Optional<Operations> measure) {
        int count = measure.map(value -> value.blocked().size()).orElse(0);
        boolean complete = measure.isPresent() && !measure.get().coverageLost()
                && measure.get().attempted() >= required.operations();
        String value = measure.map(taken -> count + "/" + taken.attempted()).orElse("-");
        return new Criterion("blockedOperations", value, "0", status(count == 0, complete));
    }

    private static Criterion delay(String name, ToLongFunction<List<Long>> summary, long maximum, Repetitions required,
                                   Optional<Delays> measure) {
        String threshold = "<=" + maximum / 1_000_000L;
        if (measure.isEmpty() || measure.get().nanos().isEmpty()) {
            return new Criterion(name, "-", threshold, Status.NOT_MEASURED);
        }
        long value = summary.applyAsLong(measure.get().nanos());
        int undetected = measure.get().undetected();
        boolean complete = !measure.get().coverageLost() && measure.get().nanos().size() >= required.writes();
        return new Criterion(name, (value == Long.MAX_VALUE ? "infinite" : Long.toString(value / 1_000_000L))
                + (undetected == 0 ? "" : ", " + undetected + " undetected"),
                threshold, status(value <= maximum, complete));
    }

    private static Criterion finished(Repetitions required, Subject subject, Optional<EditSession.Report> measure) {
        if (measure.isEmpty()) {
            return new Criterion("updatesFinishedBeforeNextBurst", "-", ">=1/2", Status.NOT_MEASURED);
        }
        EditSession.Report report = measure.get();
        boolean complete = !report.interrupted() && report.bursts() >= required.bursts();
        return new Criterion("updatesFinishedBeforeNextBurst", report.finishedBeforeNext() + "/"
                + report.bursts() + " bursts, " + report.finishedUpdates() + "/" + report.updates() + " updates", ">=1/2",
                subject.answers(required) ? status(2 * report.finishedBeforeNext() >= report.bursts(), complete)
                        : Status.NOT_MEASURED);
    }

    /** A threshold already broken stays broken, whatever remained to be measured. */
    private static Status status(boolean within, boolean complete) {
        if (!within) return Status.NOT_HELD;
        return complete ? Status.HELD : Status.NOT_MEASURED;
    }

    /** Nearest rank, as in the other benches; an undetected write sorts last. */
    static long percentile(List<Long> values, double rank) {
        List<Long> sorted = values.stream().sorted().toList();
        return sorted.get(Math.max(0, (int) Math.ceil(sorted.size() * rank) - 1));
    }
}
