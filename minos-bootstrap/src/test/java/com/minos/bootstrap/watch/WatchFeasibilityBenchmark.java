package com.minos.bootstrap.watch;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.bootstrap.watch.ChangeDetector.Mechanism;
import com.minos.bootstrap.watch.DetectionMeasures.Delays;
import com.minos.bootstrap.watch.DetectionMeasures.Modifications;
import com.minos.bootstrap.watch.DetectionMeasures.Operations;
import com.minos.bootstrap.watch.GeneratedProject.Language;
import com.minos.bootstrap.watch.ProjectUpdates.Phases;
import com.minos.bootstrap.watch.WatchVerdict.Criterion;
import com.minos.bootstrap.watch.WatchVerdict.Repetitions;
import com.minos.bootstrap.watch.WatchVerdict.Subject;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.runtime.ProviderRuntimeStatus;
import com.minos.runtime.local.process.CommandLocator;
import com.sun.management.OperatingSystemMXBean;

import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Measures whether an automatic update of the index is viable: cost of an update, delay and reliability of two
 * detection mechanisms, effect on the user's own operations, and a replayed editing session.
 *
 * <p>A {@code main} of the test sources: its name matches no Surefire pattern, so it never runs in
 * {@code mvn verify}; {@code WatchFeasibilityTest} runs its self-check there. Usage, rule and reading of the results:
 * {@code benchmarks/watch/README.md}. Each line is {@code METRIC}, {@code SAMPLE}, {@code NOT_RUN},
 * {@code WARNING} or {@code VERDICT}, tab-separated, and names no path.</p>
 */
public final class WatchFeasibilityBenchmark {

    private static final int IGNORED_WRITES = 10;
    private static final int OPERATION_PAUSE_MILLIS = 400;
    private static final Duration SELF_CHECK_TIMEOUT = Duration.ofSeconds(30);
    private static final double MAX_IDLE_LOAD = 0.10;
    private static final Counts WARM_UP = new Counts(8, 2, 2);
    /** The only settings taken from an existing installation: they locate the Java toolchain of the machine. */
    private static final List<String> COPIED_SETTINGS =
            List.of("minos.scip.java.project-jdk", "minos.scip.java.maven-repository");

    private static final Set<String> SHARED_TOOLCHAINS = Set.of(
            "JAVA_HOME", "JDK_HOME", "DOTNET_ROOT", "CARGO_HOME", "RUSTUP_HOME", "COURSIER_CACHE");

    private final Options options;
    private final PrintStream out;

    private WatchFeasibilityBenchmark(Options options, PrintStream out) {
        this.options = options;
        this.out = out;
    }

    public static void main(String[] arguments) throws Exception {
        Options options;
        try {
            options = Options.parse(arguments);
            requireNoSharedToolchain(options, System.getenv().keySet(), CommandLocator.isWindows());
        } catch (IllegalArgumentException usage) {
            System.err.println(usage.getMessage());
            System.exit(2);
            return;
        }
        Files.createDirectories(options.out());
        int code;
        try (PrintStream file = new PrintStream(Files.newOutputStream(options.out().resolve("result.tsv")), true,
                StandardCharsets.UTF_8)) {
            code = new WatchFeasibilityBenchmark(options, file).run();
        }
        System.exit(code);
    }

    /**
     * The Windows sandbox grants a temporary access right on the directory each of these variables names. That
     * directory is shared with the other builds of the machine: the bench only runs with its own copies of the tools.
     */
    static void requireNoSharedToolchain(Options options, Set<String> environment, boolean windows) {
        boolean sandboxed = options.enabled("updates") || options.enabled("session");
        List<String> present = environment.stream().map(name -> name.toUpperCase(Locale.ROOT))
                .filter(SHARED_TOOLCHAINS::contains).sorted().toList();
        if (windows && sandboxed && !present.isEmpty()) {
            throw new IllegalArgumentException("start the bench without the variables " + present
                    + ": the sandbox would change the access rights of the directories they name");
        }
    }

    private int run() throws Exception {
        environment();
        List<String> failures = WatchBenchmarkSelfCheck.run(options.out().resolve("self-check"), SELF_CHECK_TIMEOUT,
                (index, pause) -> { });
        failures.forEach(failure -> emit("METRIC", "selfcheck", "fixture", "failure", failure));
        metric("selfcheck", "fixture", "passed", failures.isEmpty());
        if (!failures.isEmpty()) {
            System.err.println("the self-check failed: nothing was measured");
            return 1;
        }
        Counts asked = new Counts(options.modifications(), options.operations(), options.writes());
        Path medium = GeneratedProject.create(options.out().resolve("model-medium"), options.language(),
                options.files(), options.smallSource());
        Path small = GeneratedProject.copy(options.smallSource(), options.out().resolve("model-small"));
        GeneratedProject.ignoreBuildOutput(small);
        Map<Mechanism, Measures> measured = new HashMap<>();
        for (Mechanism mechanism : options.mechanisms()) measured.put(mechanism, new Measures());
        if (options.enabled("detection")) {
            detection(small, "warm-up", options.mechanisms(), WARM_UP, new HashMap<>());
            // Only the medium project feeds the verdict; the small one shows what the size changes.
            detection(small, label("small"), options.mechanisms(), asked, new HashMap<>());
            // Each mechanism runs once first and once last: neither gets the machine always in the same state.
            detection(medium, label("medium") + "-round1", options.mechanisms(), asked, measured);
            detection(medium, label("medium") + "-round2", options.mechanisms().reversed(), asked, measured);
        }
        if (options.enabled("updates") || options.enabled("session")) indexing(small, medium, measured);
        Subject subject = new Subject(options.language(), GeneratedProject.sources(medium, options.language()).size());
        for (Mechanism mechanism : options.mechanisms()) verdict(mechanism, subject, measured.get(mechanism));
        cpuLoad("cpuLoadAtEnd");
        return 0;
    }

    /** Repetitions of one round of detection. */
    private record Counts(int modifications, int operations, int writes) {
    }

    /** What the verdict of one mechanism rests on: both rounds of detection together, and one session. */
    private static final class Measures {
        private Optional<Modifications> modifications = Optional.empty();
        private Optional<Operations> operations = Optional.empty();
        private Optional<Delays> delays = Optional.empty();
        private Optional<EditSession.Report> session = Optional.empty();

        private void add(Modifications taken) {
            modifications = Optional.of(modifications.map(before -> before.plus(taken)).orElse(taken));
        }

        private void add(Delays taken) {
            delays = Optional.of(delays.map(before -> before.plus(taken)).orElse(taken));
        }

        private void add(Operations taken) {
            operations = Optional.of(operations.map(before -> before.plus(taken)).orElse(taken));
        }
    }

    private void environment() throws InterruptedException {
        OperatingSystemMXBean system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        metric("env", "machine", "os", System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch"));
        metric("env", "machine", "java", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version"));
        metric("env", "machine", "availableProcessors", system.getAvailableProcessors());
        metric("env", "machine", "totalMemoryBytes", system.getTotalMemorySize());
        metric("env", "machine", "maxHeapBytes", Runtime.getRuntime().maxMemory());
        cpuLoad("cpuLoadAtStart");
        settings(options).forEach((name, value) -> metric("env", "option", name, value));
    }

    /** Every option of the run but the paths, which would reveal the machine. */
    static Map<String, String> settings(Options options) {
        Map<String, String> settings = new TreeMap<>();
        settings.put("out", stated(options.out()));
        settings.put("small-source", stated(options.smallSource()));
        settings.put("tools-from", stated(options.toolsFrom()));
        settings.put("label", options.label());
        settings.put("language", options.language().name().toLowerCase(Locale.ROOT));
        settings.put("files", Integer.toString(options.files()));
        settings.put("sections", String.join(",", new TreeSet<>(options.sections())));
        settings.put("mechanisms", String.join(",", options.mechanisms().stream().map(Mechanism::label).toList()));
        settings.put("modifications", Integer.toString(options.modifications()));
        settings.put("operations", Integer.toString(options.operations()));
        settings.put("writes", Integer.toString(options.writes()));
        settings.put("updates", Integer.toString(options.updates()));
        settings.put("poll-interval-ms", Long.toString(options.pollInterval().toMillis()));
        settings.put("quiet-ms", Long.toString(options.quiet().toMillis()));
        settings.put("timeout-ms", Long.toString(options.timeout().toMillis()));
        settings.put("seed", Long.toString(options.seed()));
        settings.put("short-session", Boolean.toString(options.shortSession()));
        return settings;
    }

    private static String stated(Path path) {
        return path == null ? "(absent)" : "(path)";
    }

    /** A machine that was not idle, or whose load is unknown, makes the run void. */
    static Optional<String> busyWarning(double load) {
        return load >= 0 && load <= MAX_IDLE_LOAD ? Optional.empty()
                : Optional.of("the machine is not known to be idle: do not publish this run");
    }

    /** Load of the machine over five seconds, bench idle. */
    private void cpuLoad(String name) throws InterruptedException {
        OperatingSystemMXBean system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        system.getCpuLoad();
        TimeUnit.SECONDS.sleep(5);
        double load = system.getCpuLoad();
        metric("env", "machine", name, String.format(Locale.ROOT, "%.2f", load));
        busyWarning(load).ifPresent(warning -> {
            emit("WARNING", "env", "machine", name, warning);
            System.err.println(warning);
        });
    }

    // ---------------------------------------------------------------- detection and effect on the user

    private void detection(Path model, String dataset, List<Mechanism> order, Counts counts,
                           Map<Mechanism, Measures> measured)
            throws IOException, InterruptedException {
        Random random = new Random(options.seed());
        Path control = workingCopy(model, dataset + "-control");
        Operations unwatched = DetectionMeasures.operations(DetectionMeasures.prepareDirectories(
                control.resolve("src"), counts.operations()), OPERATION_PAUSE_MILLIS, random, new SignalLog(), Duration.ZERO);
        operations("no-detector", dataset, unwatched);
        for (Mechanism mechanism : order) {
            Measures measures = measured.getOrDefault(mechanism, new Measures());
            detection(mechanism, workingCopy(model, dataset + "-" + mechanism.label()), dataset, counts, measures);
        }
    }

    private void detection(Mechanism mechanism, Path root, String dataset, Counts counts, Measures measures)
            throws IOException, InterruptedException {
        Random random = new Random(options.seed());
        int forModifications = Modification.existingFilesFor(counts.modifications());
        List<Path> files = targets(root, forModifications + counts.writes(), random);
        List<Modification> plan = Modification.plan(root, files.subList(0, forModifications), counts.modifications());
        List<Modification> writes = files.subList(forModifications, forModifications + counts.writes()).stream()
                .map(file -> Modification.append(root, file)).toList();
        List<Path> directories = DetectionMeasures.prepareDirectories(root.resolve("src"), counts.operations());
        Files.createDirectories(root.resolve(GeneratedProject.IGNORED_DIRECTORY));
        metric(mechanism.label(), dataset, "visibleFiles", VisibleTree.scan(root).size());

        SignalLog log = new SignalLog();
        ChangeDetector detector = mechanism.detector(root, options.pollInterval(), log);
        try (detector) {
            long started = System.nanoTime();
            detector.open();
            metric(mechanism.label(), dataset, "openMillis", millis(System.nanoTime() - started));
            metric(mechanism.label(), dataset, "subscriptions", detector.subscriptions());

            Modifications modifications = DetectionMeasures.modifications(plan,
                    DetectionMeasures.groupSizes(plan.size()), log, options.timeout());
            measures.add(modifications);
            metric(mechanism.label(), dataset, "modifications", modifications.applied());
            metric(mechanism.label(), dataset, "modificationsDetected", modifications.detected());
            metric(mechanism.label(), dataset, "modificationsLossSignalled", modifications.lossSignalled());
            metric(mechanism.label(), dataset, "modificationsMissed", modifications.missed().size());
            for (int rank : modifications.missed()) {
                emit("SAMPLE", mechanism.label(), dataset, "missedKind", rank + ":" + plan.get(rank).kind());
            }

            Delays delays = DetectionMeasures.delays(writes, log, options.timeout(),
                    DetectionMeasures.maxJitterMillis(), random);
            measures.add(delays);
            metric(mechanism.label(), dataset, "writesUndetected", delays.undetected());
            samples(mechanism.label(), dataset, "detectionDelay", delays.nanos());

            metric(mechanism.label(), dataset, "ignoredWritesSignals", ignoredWrites(root, log));

            Operations operations = DetectionMeasures.operations(directories, OPERATION_PAUSE_MILLIS, random, log,
                    options.pollInterval().multipliedBy(4).plusSeconds(1));
            measures.add(operations);
            operations(mechanism.label(), dataset, operations);
            metric(mechanism.label(), dataset, "coverageLost", log.coverageLost());
        }
        if (detector instanceof MetadataPollingDetector polling) {
            samples(mechanism.label(), dataset, "pass", polling.passNanos());
        }
    }

    /** Signals raised by files MINOS does not index; anything but zero would start useless updates. */
    private int ignoredWrites(Path root, SignalLog log) throws IOException, InterruptedException {
        long settle = options.pollInterval().multipliedBy(2).plusSeconds(1).toMillis();
        TimeUnit.MILLISECONDS.sleep(settle);
        int before = log.count();
        for (int index = 0; index < IGNORED_WRITES; index++) {
            Files.writeString(root.resolve(GeneratedProject.IGNORED_DIRECTORY).resolve("output-" + index + ".ts"), "x\n");
        }
        TimeUnit.MILLISECONDS.sleep(settle);
        return log.count() - before;
    }

    private void operations(String mechanism, String dataset, Operations operations) {
        metric(mechanism, dataset, "operations", operations.attempted());
        metric(mechanism, dataset, "operationsBlocked", operations.blocked().size());
        for (int rank : operations.blocked()) {
            emit("SAMPLE", mechanism, dataset, "blockedKind", rank + ":" + (rank % 2 == 0 ? "RENAME" : "DELETE"));
        }
        samples(mechanism, dataset, "operation", operations.nanos());
    }

    /** {@code count} existing files in a random order; a project that has too few receives some first. */
    private static List<Path> targets(Path root, int count, Random random) throws IOException {
        List<Path> files = new ArrayList<>(GeneratedProject.sources(root, Language.TYPESCRIPT));
        Path added = Files.createDirectories(root.resolve("src").resolve("bench-targets"));
        for (int index = files.size(); index < count; index++) {
            files.add(Files.writeString(added.resolve("target-" + index + ".ts"), "export const value = " + index + ";\n"));
        }
        Collections.shuffle(files, random);
        return files.subList(0, count);
    }

    // ---------------------------------------------------------------- updates and session

    private void indexing(Path small, Path medium, Map<Mechanism, Measures> measured) throws Exception {
        Path home = options.out().resolve("home");
        prepareHome(home);
        String provider = options.language() == Language.JAVA ? "scip-java" : "scip-typescript";
        try (MinosApplication application = MinosApplication.open(home)) {
            ProviderRuntimeStatus runtime =
                    MinosApplicationTestAccess.providerRuntimeManager(application).inspect(provider);
            metric("updates", provider, "version", runtime.version());
            if (runtime.state() != ProviderRuntimeStatus.State.READY) {
                String reason = PublicErrorMessages.joinedPublicDetails(runtime.diagnostics());
                for (String section : List.of("updates", "session")) {
                    if (options.enabled(section)) emit("NOT_RUN", section, provider, runtime.state().name(), reason);
                }
                return;
            }
            metric("updates", provider, "embeddings", application.semanticIndexService().embeddingProvider().isPresent());
            if (options.enabled("updates")) {
                updates(application, workingCopy(small, label("small") + "-updates"), label("small"));
                updates(application, workingCopy(medium, label("medium") + "-updates"), label("medium"));
            }
            if (options.enabled("session")) {
                for (Mechanism mechanism : options.mechanisms()) {
                    session(application, mechanism, workingCopy(medium, label("medium") + "-session-" + mechanism.label()),
                            measured.get(mechanism));
                }
            }
        }
    }

    private void updates(MinosApplication application, Path root, String dataset) throws IOException {
        List<Path> files = GeneratedProject.sources(root, options.language());
        metric("updates", dataset, "visibleFiles", VisibleTree.scan(root).size());
        ProjectUpdates updates = new ProjectUpdates(application, root, "updates-" + dataset);
        result(dataset, "first", updates.update());
        Map<String, List<Long>> phases = new HashMap<>();
        for (int index = 0; index < options.updates(); index++) {
            Modification.append(root, files.get(index * 7 % files.size())).apply();
            Map<String, VisibleTree.Metadata> before = VisibleTree.scan(root);
            ProjectUpdates.Result result = updates.update();
            result(dataset, "update-" + index, result);
            // A provider that wrote into the visible tree would make a watcher start itself again.
            metric("updates", dataset, "update-" + index + ".treeUntouched", before.equals(VisibleTree.scan(root)));
            if (result.phases() != null) add(phases, result.phases());
        }
        phases.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(phase -> samples("updates", dataset, phase.getKey(), phase.getValue()));
        List<Long> unchanged = new ArrayList<>();
        List<Long> fingerprints = new ArrayList<>();
        for (int index = 0; index < options.updates(); index++) {
            EditSession.Update update = updates.update().update();
            unchanged.add(update.endNanos() - update.startNanos());
            long started = System.nanoTime();
            MinosApplicationTestAccess.fingerprintService(application).capture(root);
            fingerprints.add(System.nanoTime() - started);
        }
        samples("updates", dataset, "unchangedProject", unchanged);
        samples("updates", dataset, "fingerprintAlone", fingerprints);
    }

    private static void add(Map<String, List<Long>> phases, Phases taken) {
        Map.of("preparation", taken.preparation(), "indexers", taken.indexers(), "publication", taken.publication(),
                        "verification", taken.verification(), "semantic", taken.semantic(),
                        "retention", taken.retention(), "total", taken.total())
                .forEach((name, nanos) -> phases.computeIfAbsent(name, ignored -> new ArrayList<>()).add(nanos));
    }

    private void result(String dataset, String name, ProjectUpdates.Result result) {
        metric("updates", dataset, name + ".status", result.status());
        metric("updates", dataset, name + ".fingerprintPromoted", result.update().current());
        metric("updates", dataset, name + ".millis",
                millis(result.update().endNanos() - result.update().startNanos()));
    }

    private void session(MinosApplication application, Mechanism mechanism, Path root, Measures measures)
            throws IOException, InterruptedException {
        List<EditSession.Burst> bursts = options.shortSession()
                ? EditSession.bundled().stream().map(burst -> new EditSession.Burst(1, burst.gap(), Duration.ofSeconds(15)))
                        .limit(3).toList()
                : EditSession.bundled();
        List<Path> files = new ArrayList<>(GeneratedProject.sources(root, options.language()));
        Collections.shuffle(files, new Random(options.seed()));
        String dataset = label("medium");
        ProjectUpdates updates = new ProjectUpdates(application, root, "session-" + mechanism.label());
        ProjectUpdates.Result first = updates.update();
        metric("session." + mechanism.label(), dataset, "first.status", first.status());
        if (!first.update().current()) return;
        SignalLog log = new SignalLog();
        try (ChangeDetector detector = mechanism.detector(root, options.pollInterval(), log)) {
            detector.open();
            EditSession.Report report = EditSession.replay(bursts, root, files, log, options.quiet(), () -> {
                ProjectUpdates.Result result = updates.update();
                emit("SAMPLE", "session." + mechanism.label(), dataset, result.status(),
                        millis(result.update().endNanos() - result.update().startNanos()));
                return result.update();
            }, (index, pause) -> TimeUnit.NANOSECONDS.sleep(pause.toNanos()));
            measures.session = Optional.of(report);
            String section = "session." + mechanism.label();
            metric(section, dataset, "bursts", report.bursts());
            metric(section, dataset, "updates", report.updates());
            metric(section, dataset, "burstsFinishedBeforeNext", report.finishedBeforeNext());
            metric(section, dataset, "updatesFinishedBeforeNext", report.finishedUpdates());
            metric(section, dataset, "sessionMillis", millis(report.sessionNanos()));
            metric(section, dataset, "indexingShare", share(report.indexingNanos(), report.sessionNanos()));
            metric(section, dataset, "upToDateShare", share(report.currentNanos(), report.sessionNanos()));
            metric(section, dataset, "coverageLost", report.interrupted());
        }
    }

    // ---------------------------------------------------------------- MINOS_HOME of the bench

    /** A home of its own, with the tools and the Java settings of an existing one: nothing is downloaded. */
    private void prepareHome(Path home) throws IOException {
        try (MinosApplication created = MinosApplication.open(home)) {
            metric("env", "run", "storage", created.storageBackendId());
        }
        if (options.toolsFrom() == null) return;
        Path tools = options.toolsFrom().resolve("tools");
        Set<String> wanted = options.language() == Language.JAVA
                ? Set.of("scip-java", "coursier") : Set.of("scip-typescript", "nodejs");
        for (String tool : wanted) {
            if (Files.isDirectory(tools.resolve(tool))) copyTree(tools.resolve(tool), home.resolve("tools").resolve(tool));
        }
        Path settings = options.toolsFrom().resolve("config").resolve("minos.properties");
        if (options.language() == Language.JAVA && Files.isRegularFile(settings)) {
            Properties source = new Properties();
            source.load(new StringReader(Files.readString(settings)));
            Properties kept = new Properties();
            COPIED_SETTINGS.stream().filter(source::containsKey)
                    .forEach(name -> kept.setProperty(name, source.getProperty(name)));
            StringWriter text = new StringWriter();
            kept.store(text, null);
            Files.createDirectories(home.resolve("config"));
            Files.writeString(home.resolve("config").resolve("minos.properties"), text.toString());
        }
    }

    private static void copyTree(Path source, Path destination) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
                Files.createDirectories(destination.resolve(source.relativize(directory).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.copy(file, destination.resolve(source.relativize(file).toString()),
                        LinkOption.NOFOLLOW_LINKS, StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private Path workingCopy(Path model, String name) throws IOException {
        return GeneratedProject.copy(model, options.out().resolve("projects").resolve(name));
    }

    // ---------------------------------------------------------------- output

    private void verdict(Mechanism mechanism, Subject subject, Measures measures) {
        List<Criterion> criteria = WatchVerdict.judge(Repetitions.RULE, subject, measures.modifications, measures.operations,
                measures.delays, measures.session);
        String section = options.label() + "." + mechanism.label() + "."
                + subject.language().name().toLowerCase(Locale.ROOT) + "-" + subject.files();
        for (Criterion criterion : criteria) {
            emit("VERDICT", section, criterion.name(),
                    criterion.value() + " (" + criterion.threshold() + ")", criterion.status().name());
        }
        emit("VERDICT", section, "allCriteria", "-",
                WatchVerdict.overall(criteria).name());
    }

    private String label(String size) {
        return options.language().name().toLowerCase(Locale.ROOT) + "-" + size;
    }

    private void samples(String section, String dataset, String name, List<Long> nanos) {
        for (long value : nanos) {
            emit("SAMPLE", section, dataset, name + "Millis", value == Long.MAX_VALUE ? "undetected" : millis(value));
        }
        metric(section, dataset, name + ".n", nanos.size());
        if (nanos.isEmpty()) return;
        statistic(section, dataset, name + ".min", WatchVerdict.percentile(nanos, 0.0));
        statistic(section, dataset, name + ".median", WatchVerdict.median(nanos));
        statistic(section, dataset, name + ".p95", WatchVerdict.percentile(nanos, 0.95));
        statistic(section, dataset, name + ".max", WatchVerdict.percentile(nanos, 1.0));
    }

    private void statistic(String section, String dataset, String name, long nanos) {
        metric(section, dataset, name + "Millis", nanos == Long.MAX_VALUE ? "undetected" : millis(nanos));
    }

    private void metric(String section, String dataset, String name, Object value) {
        emit("METRIC", section, dataset, name, String.valueOf(value));
    }

    private void emit(String kind, String section, String dataset, String name, String value) {
        String line = String.join("\t", kind, section, dataset, name, value);
        out.println(line);
        System.out.println(line);
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1_000_000.0);
    }

    private static String share(long part, long whole) {
        return whole == 0L ? "0.000" : String.format(Locale.ROOT, "%.3f", (double) part / whole);
    }

    // ---------------------------------------------------------------- options

    /**
     * The defaults are those of the rule. With fewer repetitions in all, a short session, another language or a project of
     * another size, {@link WatchVerdict} never holds every criterion. The other options do not enter the verdict: the
     * output states them all, and a run that changes one is not the measure the rule asks for.
     */
    record Options(Path out, Path smallSource, Path toolsFrom, String label, Language language, int files,
                   Set<String> sections, List<Mechanism> mechanisms, int modifications, int operations, int writes,
                   int updates, Duration pollInterval, Duration quiet, Duration timeout, long seed,
                   boolean shortSession) {

        static final Set<String> NAMES = Set.of("out", "small-source", "tools-from", "label", "language",
                "files", "sections", "mechanisms", "modifications", "operations", "writes", "updates",
                "poll-interval-ms", "quiet-ms", "timeout-ms", "seed", "short-session");

        static Options parse(String[] arguments) {
            Map<String, String> values = new HashMap<>();
            for (String argument : arguments) {
                int separator = argument.indexOf('=');
                if (!argument.startsWith("--") || separator < 0 || !NAMES.contains(argument.substring(2, separator))) {
                    throw new IllegalArgumentException("expected --name=value with a name among "
                            + NAMES.stream().sorted().toList());
                }
                values.put(argument.substring(2, separator), argument.substring(separator + 1));
            }
            Path out = path(values, "out");
            if (out == null || path(values, "small-source") == null || !values.containsKey("label")) {
                throw new IllegalArgumentException("--out, --small-source and --label are required");
            }
            for (Path parent = out; parent != null; parent = parent.getParent()) {
                if (Files.exists(parent.resolve(".git"))) {
                    throw new IllegalArgumentException("--out must stay outside a Git repository");
                }
            }
            if (Files.exists(out) && !isEmptyDirectory(out)) {
                throw new IllegalArgumentException("--out must be a new or an empty directory");
            }
            return new Options(out, path(values, "small-source"), path(values, "tools-from"), values.get("label"),
                    Language.of(values.getOrDefault("language", "typescript")), integer(values, "files", 1_500),
                    Set.of(values.getOrDefault("sections", "detection,updates,session").split(",")),
                    List.of(values.getOrDefault("mechanisms", "watch-service,polling").split(",")).stream()
                            .map(Mechanism::of).toList(),
                    integer(values, "modifications", Repetitions.RULE.modifications()),
                    integer(values, "operations", Repetitions.RULE.operations()),
                    integer(values, "writes", Repetitions.RULE.writes()), integer(values, "updates", 5),
                    Duration.ofMillis(integer(values, "poll-interval-ms", 2_000)),
                    Duration.ofMillis(integer(values, "quiet-ms", 2_000)),
                    Duration.ofMillis(integer(values, "timeout-ms", 30_000)), integer(values, "seed", 33),
                    Boolean.parseBoolean(values.getOrDefault("short-session", "false")));
        }

        private static boolean isEmptyDirectory(Path path) {
            if (!Files.isDirectory(path)) return false;
            try (Stream<Path> children = Files.list(path)) {
                return children.findAny().isEmpty();
            } catch (IOException unreadable) {
                return false;
            }
        }

        private static Path path(Map<String, String> values, String name) {
            return values.containsKey(name) ? Path.of(values.get(name)).toAbsolutePath().normalize() : null;
        }

        private static int integer(Map<String, String> values, String name, int fallback) {
            return Integer.parseInt(values.getOrDefault(name, Integer.toString(fallback)));
        }

        boolean enabled(String section) {
            return sections.contains(section);
        }
    }
}
