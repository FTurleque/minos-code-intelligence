package com.minos.bootstrap.watch;

import com.minos.bootstrap.watch.ChangeDetector.Mechanism;
import com.minos.bootstrap.watch.ChangeDetector.Signal;
import com.minos.bootstrap.watch.DetectionMeasures.Delays;
import com.minos.bootstrap.watch.DetectionMeasures.Modifications;
import com.minos.bootstrap.watch.DetectionMeasures.Operations;
import com.minos.bootstrap.watch.EditSession.Burst;
import com.minos.bootstrap.watch.EditSession.Report;
import com.minos.bootstrap.watch.EditSession.Update;
import com.minos.bootstrap.watch.EditSession.Window;
import com.minos.bootstrap.watch.GeneratedProject.Language;
import com.minos.bootstrap.watch.SignalLog.Observation;
import com.minos.bootstrap.watch.SignalLog.Outcome;
import com.minos.bootstrap.watch.WatchVerdict.Criterion;
import com.minos.bootstrap.watch.WatchVerdict.Repetitions;
import com.minos.bootstrap.watch.WatchVerdict.Status;
import com.minos.bootstrap.watch.WatchVerdict.Subject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the watch bench ({@link WatchFeasibilityBenchmark}) able to give a true verdict: its self-check, the decision
 * rule at its bounds, the attribution of signals and the session it replays. It asserts no duration.
 */
@Timeout(value = 3, unit = TimeUnit.MINUTES)
class WatchFeasibilityTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final Subject MEDIUM = new Subject(Language.TYPESCRIPT, 1_500);
    private static final long SECOND = Duration.ofSeconds(1).toNanos();

    @Test
    void theBenchCountsEveryFaultIntroducedOnPurpose(@TempDir Path temp) throws Exception {
        assertEquals(List.of(), WatchBenchmarkSelfCheck.run(temp, TIMEOUT, (index, pause) -> { }));
    }

    @Test
    void theSelfCheckEndsWhenTheWriterIsHeldUpBetweenItsWriteAndItsPause(@TempDir Path temp) throws Exception {
        assertEquals(List.of(), WatchBenchmarkSelfCheck.run(temp, TIMEOUT,
                (index, pause) -> TimeUnit.MILLISECONDS.sleep(index == 0 ? 600 : 0)));
    }

    @Test
    void aWaitOfTheSelfCheckThatLastsTooLongIsANamedFailureAndNotAHang(@TempDir Path temp) throws Exception {
        List<String> failures = WatchBenchmarkSelfCheck.run(temp, Duration.ofMillis(100),
                (index, pause) -> TimeUnit.MILLISECONDS.sleep(index == 0 ? 500 : 0));

        assertTrue(failures.stream().anyMatch(failure -> failure.contains("waited more than 100 ms for")),
                failures.toString());
    }

    @Test
    void theWatchServiceCoversTheTreeAgainAfterEventsWereLost(@TempDir Path temp) throws Exception {
        Path root = GeneratedProject.create(temp.resolve("project"), Language.TYPESCRIPT, 8, null);
        Path sources = root.resolve("src").resolve("module0");
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch released = new CountDownLatch(1);
        SignalLog log = new SignalLog();
        try (ChangeDetector detector = Mechanism.WATCH_SERVICE.detector(root, Duration.ZERO, signal -> {
            log.accept(signal);
            entered.countDown();
            awaitQuietly(released);
        })) {
            detector.open();
            long started = System.nanoTime();
            Modification.append(root, sources.resolve("Component0.ts")).apply();
            assertTrue(entered.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS));
            // The JDK keeps at most 512 pending events per directory: the creation of the directory is lost.
            for (int index = 0; index < 700; index++) Files.writeString(sources.resolve("many-" + index + ".ts"), "x\n");
            Path late = Files.createDirectory(sources.resolve("late"));
            released.countDown();
            assertEquals(Outcome.LOSS_SIGNALLED, log.await(Set.of("none"), started,
                    System.nanoTime() + TIMEOUT.toNanos()).outcome());

            long written = System.nanoTime();
            Files.writeString(late.resolve("after.ts"), "x\n");
            assertEquals(Outcome.DETECTED, log.await(Set.of("src/module0/late/after.ts"), written,
                    System.nanoTime() + Duration.ofSeconds(5).toNanos()).outcome());
        } finally {
            released.countDown();
        }
    }

    @Test
    void aCoverageLostDuringTheOperationsLeavesThemUnmeasured(@TempDir Path temp) throws Exception {
        SignalLog log = new SignalLog();
        List<Path> directories = DetectionMeasures.prepareDirectories(temp, 2);
        // The loss is declared well after the last operation, as a detector that fails several passes would do.
        Thread loss = Thread.ofPlatform().daemon().start(() -> {
            while (Files.exists(directories.getLast())) Thread.onSpinWait();
            LockSupport.parkNanos(Duration.ofMillis(300).toNanos());
            log.accept(new Signal(1, Set.of(), false, Optional.of("IOException")));
        });
        Operations measured = DetectionMeasures.operations(directories, 0, new Random(1), log, TIMEOUT);
        loss.join();

        assertTrue(measured.coverageLost());
        List<Criterion> criteria = WatchVerdict.judge(Repetitions.RULE, MEDIUM, Optional.empty(),
                Optional.of(new Operations(50, List.of(), List.of(), true)), Optional.empty(), Optional.empty());
        assertEquals(Status.NOT_MEASURED, criteria.get(1).status());
    }

    @ParameterizedTest
    @EnumSource(Mechanism.class)
    void everyKindOfModificationIsDetectedAndIgnoredFilesAreNot(Mechanism mechanism, @TempDir Path temp) throws Exception {
        Path root = GeneratedProject.create(temp.resolve("project"), Language.TYPESCRIPT, 40, null);
        Path ignored = Files.createDirectories(root.resolve(GeneratedProject.IGNORED_DIRECTORY));
        int count = 4 * Modification.Kind.values().length;
        List<Modification> plan = Modification.plan(root,
                GeneratedProject.sources(root, Language.TYPESCRIPT), count);
        List<Signal> signals = Collections.synchronizedList(new ArrayList<>());
        SignalLog log = new SignalLog();
        try (ChangeDetector detector = mechanism.detector(root, Duration.ofMillis(50), signal -> {
            signals.add(signal);
            log.accept(signal);
        })) {
            detector.open();
            Files.writeString(ignored.resolve("output.ts"), "x\n");
            Modifications measured = DetectionMeasures.modifications(plan, List.of(1, 1, 1, 1, 1, 1, 1, 1, 24), log, TIMEOUT);

            assertEquals(new Modifications(count, count, 0, List.of(), false), measured);
            assertTrue(signals.stream().flatMap(signal -> signal.paths().stream())
                    .noneMatch(path -> path.startsWith(GeneratedProject.IGNORED_DIRECTORY)), signals.toString());
            assertEquals(mechanism == Mechanism.POLLING, detector.subscriptions() == 0);
        }
    }

    @Test
    void theRuleIsTheOneOfTheDesignAndHoldsAtItsBounds() {
        assertEquals(new Repetitions(200, 50, 30, 20, 1_500), Repetitions.RULE);
        List<Criterion> criteria = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.of(new Modifications(200, 190, 10, List.of(), false)),
                Optional.of(new Operations(50, List.of(), List.of(), false)),
                Optional.of(delays(16, 5 * SECOND, 13, 10 * SECOND, 1, Long.MAX_VALUE)),
                Optional.of(report(20, 10, false)));

        assertEquals(List.of(Status.HELD, Status.HELD, Status.HELD, Status.HELD, Status.HELD), statuses(criteria));
        assertEquals(Status.HELD, WatchVerdict.overall(criteria));
        assertEquals("5000, 1 undetected", criteria.get(2).value());
        assertEquals("10000, 1 undetected", criteria.get(3).value());
    }

    @Test
    void oneStepBeyondEachBoundBreaksItsCriterionOnly() {
        List<Criterion> criteria = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.of(new Modifications(200, 199, 0, List.of(7), false)),
                Optional.of(new Operations(50, List.of(3), List.of(), false)),
                Optional.of(delays(14, SECOND, 14, 5 * SECOND + 1_000_000, 2, 10 * SECOND + 1_000_000)),
                Optional.of(report(20, 9, false)));

        assertEquals(List.of(Status.NOT_HELD, Status.NOT_HELD, Status.NOT_HELD, Status.NOT_HELD, Status.NOT_HELD),
                statuses(criteria));
        assertEquals(Status.NOT_HELD, WatchVerdict.overall(criteria));
        assertEquals(List.of("1/200", "1/50", "5001", "10001", "9/20 bursts, 9/11 updates"), criteria.stream().map(Criterion::value).toList());
    }

    @Test
    void aMeasureThatIsAbsentShortOrCutNeverHolds() {
        List<Criterion> absent = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        List<Criterion> tooFew = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.of(new Modifications(199, 199, 0, List.of(), false)),
                Optional.of(new Operations(49, List.of(), List.of(), false)),
                Optional.of(delays(29, SECOND)), Optional.of(report(19, 19, false)));
        List<Criterion> cut = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.of(new Modifications(200, 200, 0, List.of(), true)),
                Optional.empty(),
                Optional.of(new Delays(delays(30, SECOND).nanos(), true)), Optional.of(report(20, 20, true)));

        for (List<Criterion> criteria : List.of(absent, tooFew, cut)) {
            assertEquals(Set.of(Status.NOT_MEASURED), Set.copyOf(statuses(criteria)), criteria.toString());
            assertEquals(Status.NOT_MEASURED, WatchVerdict.overall(criteria));
        }
    }

    @Test
    void aBurstIsFinishedOnlyByACurrentUpdateThatFitsBetweenItsLastWriteAndTheNextBurst() {
        List<Window> windows = List.of(new Window(0, 10), new Window(100, 110), new Window(200, 210));

        assertEquals(3, finished(windows, new Update(10, 100, true), new Update(110, 200, true), new Update(210, 300, true)));
        assertEquals(0, finished(windows, new Update(9, 90, true)), "started before the last write");
        assertEquals(0, finished(windows, new Update(20, 101, true)), "ended after the next burst began");
        assertEquals(0, finished(windows, new Update(20, 90, false)), "failed, or overtaken by a change");
        assertEquals(1, finished(windows, new Update(20, 201, true), new Update(215, 300, true)), "one update for two bursts");
        assertEquals(0, finished(windows, new Update(220, 301, true)), "ended after the session");

        Report report = Report.of(windows, 300, List.of(new Update(20, 60, true), new Update(230, 340, true)), false);
        assertEquals(new Report(3, 2, 1, 1, 300, 110, 40, false), report);
        assertEquals(new Report(3, 3, 1, 1, 300, 60, 30, false), Report.of(windows, 300, List.of(
                new Update(10, 30, false), new Update(30, 70, true), new Update(110, 110, false)), false),
                "a launched update that did not end up to date is not a finished one");
    }

    @Test
    void aSignalCountsOnlyForAFileItNamesAndNotBeforeTheWrite() throws Exception {
        SignalLog log = new SignalLog();
        log.accept(new Signal(100, Set.of("a.ts"), false, Optional.empty()));

        assertEquals(new Observation(Outcome.DETECTED, 100), log.await(Set.of("a.ts", "b.ts"), 100, 0));
        assertEquals(Outcome.MISSED, log.await(Set.of("a.ts"), 101, 0).outcome(), "a signal older than the write");
        assertEquals(Outcome.MISSED, log.await(Set.of("b.ts"), 100, 0).outcome(), "a signal for another file");

        log.accept(new Signal(200, Set.of(), true, Optional.empty()));
        assertEquals(new Observation(Outcome.LOSS_SIGNALLED, 200), log.await(Set.of("b.ts"), 150, 0));
        assertEquals(Outcome.DETECTED, log.await(Set.of("a.ts"), 50, 0).outcome(), "a named file wins over a loss");
        assertEquals(Outcome.MISSED, log.await(Set.of("b.ts"), 201, 0).outcome(), "a loss declared before the write");

        log.accept(new Signal(300, Set.of(), false, Optional.of("IOException")));
        assertEquals(Outcome.COVERAGE_LOST, log.await(Set.of("b.ts"), 400, 0).outcome());
    }

    @Test
    void theModificationsGoRoundEveryKindAndNeverShareAFile(@TempDir Path temp) throws Exception {
        assertEquals(200, DetectionMeasures.groupSizes(200).stream().mapToInt(Integer::intValue).sum());
        assertEquals(50, Collections.frequency(DetectionMeasures.groupSizes(200), 1));
        assertEquals(5, Collections.frequency(DetectionMeasures.groupSizes(200), 10));
        assertEquals(100, DetectionMeasures.groupSizes(200).getLast());

        Path root = GeneratedProject.create(temp.resolve("project"), Language.TYPESCRIPT, 130, null);
        List<Path> files = GeneratedProject.sources(root, Language.TYPESCRIPT);
        assertEquals(125, Modification.existingFilesFor(200));
        List<Modification> plan = Modification.plan(root, files.subList(0, 125), 200);
        Set<String> named = new HashSet<>();
        for (Modification modification : plan) {
            for (String path : modification.expected()) assertTrue(named.add(path), path);
        }
        assertEquals(200, plan.size());
        assertEquals(Modification.Kind.values().length, plan.stream().map(Modification::kind).distinct().count());
    }

    @Test
    void operationsRenameAndDeleteEveryDirectoryWhenNothingObstructsThem(@TempDir Path temp) throws Exception {
        List<Path> directories = DetectionMeasures.prepareDirectories(temp, 4);
        Operations measured = DetectionMeasures.operations(directories, 0, new Random(1), new SignalLog(),
                Duration.ZERO);

        assertEquals(List.of(), measured.blocked());
        assertEquals(4, measured.nanos().size());
        try (var left = Files.list(temp)) {
            assertEquals(Set.of("bench-operation-0-renamed", "bench-operation-2-renamed"),
                    Set.copyOf(left.map(path -> path.getFileName().toString()).toList()));
        }
    }

    @Test
    void theReplayedSessionIsTheOneFixedBeforeTheMeasure() throws IOException {
        List<Burst> bursts = EditSession.bundled();

        assertEquals(Repetitions.RULE.bursts(), bursts.size());
        assertEquals(142, bursts.stream().mapToInt(Burst::files).sum());
        assertEquals(List.of(5L, 8L, 10L, 12L, 15L, 18L, 20L, 22L, 25L, 28L, 32L, 35L, 40L, 45L, 60L, 75L, 90L, 120L, 150L, 180L),
                bursts.stream().map(burst -> burst.pauseAfter().toSeconds()).sorted().toList());
        assertThrows(IllegalArgumentException.class, () -> EditSession.parse("1\t300\n"));
    }

    @Test
    void theDefaultsAreThoseOfTheRuleAndTheOutputStaysOutsideARepository(@TempDir Path temp) throws IOException {
        String source = "--small-source=" + temp;
        WatchFeasibilityBenchmark.Options options = WatchFeasibilityBenchmark.Options.parse(
                new String[]{"--out=" + temp.resolve("run"), source, "--label=windows"});
        assertEquals(Repetitions.RULE, new Repetitions(options.modifications(), options.operations(), options.writes(),
                EditSession.bundled().size(), options.files()));
        assertFalse(options.shortSession());

        Path repository = Files.createDirectories(temp.resolve("repository"));
        Files.createDirectory(repository.resolve(".git"));
        for (String[] refused : List.of(new String[]{"--out=" + repository.resolve("run"), source, "--label=windows"},
                new String[]{source, "--label=windows"}, new String[]{"--unknown=1"})) {
            assertThrows(IllegalArgumentException.class, () -> WatchFeasibilityBenchmark.Options.parse(refused));
        }
    }

    @Test
    void theBenchRefusesToLetTheWindowsSandboxTouchASharedToolchain(@TempDir Path temp) {
        String[] common = {"--out=" + temp.resolve("run"), "--small-source=" + temp, "--label=windows", ""};
        common[3] = "--sections=session";
        WatchFeasibilityBenchmark.Options indexing = WatchFeasibilityBenchmark.Options.parse(common);
        common[3] = "--sections=detection";
        WatchFeasibilityBenchmark.Options detection = WatchFeasibilityBenchmark.Options.parse(common);

        assertThrows(IllegalArgumentException.class, () -> WatchFeasibilityBenchmark
                .requireNoSharedToolchain(indexing, Set.of("Path", "Java_Home"), true));
        WatchFeasibilityBenchmark.requireNoSharedToolchain(indexing, Set.of("Path"), true);
        WatchFeasibilityBenchmark.requireNoSharedToolchain(indexing, Set.of("JAVA_HOME"), false);
        WatchFeasibilityBenchmark.requireNoSharedToolchain(detection, Set.of("JAVA_HOME"), true);
    }

    @Test
    void theTwoRoundsAreJudgedTogether() {
        Modifications changes = new Modifications(8, 6, 1, List.of(2), false);
        assertEquals(new Modifications(16, 12, 2, List.of(2, 10), true),
                changes.plus(new Modifications(8, 6, 1, List.of(2), true)));
        Operations operations = new Operations(4, List.of(1), List.of(5L), true);
        assertEquals(new Operations(8, List.of(1, 5), List.of(5L, 6L), true),
                operations.plus(new Operations(4, List.of(1), List.of(6L), false)));
        assertEquals(new Delays(List.of(1L, 2L), true), new Delays(List.of(1L), true).plus(new Delays(List.of(2L), false)));
    }

    @Test
    void aMissingCriterionDoesNotHideABrokenOne() {
        List<Criterion> criteria = WatchVerdict.judge(Repetitions.RULE, MEDIUM,
                Optional.of(new Modifications(10, 9, 0, List.of(3), false)), Optional.empty(), Optional.empty(),
                Optional.empty());

        assertEquals(Status.NOT_HELD, WatchVerdict.overall(criteria));
    }

    @Test
    void theSessionCriterionSpeaksOnlyForATypeScriptProjectOfAboutFifteenHundredFiles() {
        assertEquals(Status.HELD, session(new Subject(Language.TYPESCRIPT, 1_350)));
        assertEquals(Status.HELD, session(new Subject(Language.TYPESCRIPT, 1_650)));
        assertEquals(Status.NOT_MEASURED, session(new Subject(Language.TYPESCRIPT, 1_349)));
        assertEquals(Status.NOT_MEASURED, session(new Subject(Language.TYPESCRIPT, 1_651)));
        assertEquals(Status.NOT_MEASURED, session(new Subject(Language.JAVA, 1_500)));
    }

    private static Status session(Subject subject) {
        return WatchVerdict.judge(Repetitions.RULE, subject, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(report(20, 20, false))).getLast().status();
    }

    @Test
    void theMedianOfAnEvenCountIsTheMeanOfTheTwoMiddleValues() {
        assertEquals(15, WatchVerdict.median(List.of(30L, 10L, 20L, 1L)));
        assertEquals(20, WatchVerdict.median(List.of(30L, 10L, 20L)));
        assertEquals(Long.MAX_VALUE, WatchVerdict.median(List.of(10L, Long.MAX_VALUE)), "an undetected write");
    }

    @Test
    void theRunStatesItsOptionsAndWarnsAboutABusyMachine(@TempDir Path temp) {
        Map<String, String> settings = WatchFeasibilityBenchmark.settings(WatchFeasibilityBenchmark.Options.parse(
                new String[]{"--out=" + temp.resolve("run"), "--small-source=" + temp, "--label=windows", "--files=40"}));

        assertEquals(WatchFeasibilityBenchmark.Options.NAMES, settings.keySet());
        assertEquals("40", settings.get("files"));
        assertEquals("(path)", settings.get("out"));
        assertEquals("(absent)", settings.get("tools-from"));
        assertTrue(settings.values().stream().noneMatch(value -> value.contains(temp.toString())), settings.toString());

        assertEquals(Optional.empty(), WatchFeasibilityBenchmark.busyWarning(0.10));
        assertTrue(WatchFeasibilityBenchmark.busyWarning(0.11).isPresent());
        assertTrue(WatchFeasibilityBenchmark.busyWarning(-1).isPresent(), "a load the system does not give");
    }

    @Test
    void anOutputDirectoryThatHoldsAnythingIsRefused(@TempDir Path temp) throws IOException {
        Path out = Files.createDirectories(temp.resolve("run"));
        String[] arguments = {"--out=" + out, "--small-source=" + temp, "--label=windows"};
        WatchFeasibilityBenchmark.Options.parse(arguments);
        Files.writeString(out.resolve("anything"), "x");

        assertThrows(IllegalArgumentException.class, () -> WatchFeasibilityBenchmark.Options.parse(arguments));
    }

    private static int finished(List<Window> windows, Update... updates) {
        return Report.of(windows, 300, List.of(updates), false).finishedBeforeNext();
    }

    private static Report report(int bursts, int finished, boolean interrupted) {
        return new Report(bursts, finished + 2, finished, finished, 0, 0, 0, interrupted);
    }

    private static List<Status> statuses(List<Criterion> criteria) {
        return criteria.stream().map(Criterion::status).toList();
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /** Pairs of a count and a delay. */
    private static Delays delays(long... countsAndNanos) {
        List<Long> nanos = new ArrayList<>();
        for (int index = 0; index < countsAndNanos.length; index += 2) {
            nanos.addAll(Collections.nCopies((int) countsAndNanos[index], countsAndNanos[index + 1]));
        }
        return new Delays(List.copyOf(nanos), false);
    }
}
