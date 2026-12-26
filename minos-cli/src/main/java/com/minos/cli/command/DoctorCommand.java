package com.minos.cli.command;

import com.minos.application.HostDiagnosticsService;
import com.minos.application.ResumableRunInventory;
import com.minos.application.ResumableRunStatus;
import com.minos.application.WorkerSandboxDiagnosis;
import com.minos.application.WslJavaDiagnosis;
import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.operations.ResumableRunsSource;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliJson;
import com.minos.cli.support.CliOptions;
import com.minos.cli.support.LazyApplication;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.output.SymbolOutputFormat;
import com.minos.output.TerminalText;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Installation and provider-runtime diagnostics.
 *
 * <p>The {@code workerSandbox} section says which sandbox backend managed local providers run
 * under, whether remote indexing of untrusted code is available on this host and, when it is not,
 * exactly why — distinguishing a <em>missing operator prerequisite</em> (no OS backend could be
 * discovered: which one) from the <em>ADR 0041 decision</em> (an OS backend exists but its write
 * quota is supervised, not OS-enforced: which dimensions). Only the latter carries the
 * {@code decision} marker. Neither turns the verdict into {@code ACTION_REQUIRED}: the decision is
 * final, and a missing sandbox prerequisite does not block local indexing of managed providers.
 * The executor-capability cause is per provider and belongs to the worker's own refusal, not to
 * this host-level report. The section carries identifiers and codes only, never a path.</p>
 *
 * <p>The {@code wslJava} section, present only where the host offers the WSL2 route (Windows), gives the state and
 * expected action of each prerequisite of that route. The route is optional: the section never changes the
 * verdict, and it carries identifiers and actions only, never a path.</p>
 *
 * <p>The {@code resumableRuns} section, present only when a project offers an interrupted run for resume (ADR 0039
 * sec. 6), gives the run, its phase, the age of its last checkpoint and its reusable targets. It never changes the
 * verdict: {@code minos index} resumes the run by default. Projects that could not be read are counted in a warning
 * on the error stream.</p>
 *
 * <p>The {@code storage} section says whether the storage opens and, when it does not, the code of the cause. The
 * sections that read the storage are then left empty and named as not inspected, the sections of the host are rendered
 * as usual and the verdict is {@code ACTION_REQUIRED}: no other storage is tried. Only the code is published; the
 * public message of a failure that carries no code goes to the error stream as a warning.</p>
 */
public final class DoctorCommand {
    public static final String NAME = "doctor";
    private static final String DECISION = "ADR 0041";
    private static final String STORAGE_OPEN_FAILED = "STORAGE_OPEN_FAILED";
    private static final String PROVIDERS = "providers";
    private static final String RESUMABLE_RUNS = "resumableRuns";
    private static final List<String> STORAGE_SECTIONS = List.of(PROVIDERS, RESUMABLE_RUNS);
    private static final String USAGE = "Usage: minos doctor [--format <text|json>]";
    private static final CliOptions.Spec OPTIONS = CliOptions.spec().text("--format");

    private final Path home;
    private final AutonomousIndexOperations operations;
    private final Function<Path, WorkerSandboxReport> sandboxProbe;
    private final Function<String, Optional<Path>> commandLocator;
    private final Supplier<Optional<WslJavaDiagnosis>> wslJavaProbe;
    private final ResumableRunsSource resumableRuns;

    /**
     * Production wiring: the sandbox probe and the command lookup are the real host ones, through the host
     * diagnostics service of the application (ADR 0042, ADR 0068) — there is no production path that injects
     * another probe.
     */
    public DoctorCommand(Path home, AutonomousIndexOperations operations, ResumableRunsSource resumableRuns) {
        this(home, operations, DoctorCommand::probeWorkerSandbox, DoctorCommand::probeWslJava, resumableRuns);
    }

    /**
     * Package-private seam: the sandbox probe is injectable so the report can be tested without an OS probe; no
     * WSL route is probed and no run is offered for resume then.
     */
    DoctorCommand(Path home, AutonomousIndexOperations operations, Function<Path, WorkerSandboxReport> sandboxProbe) {
        this(home, operations, sandboxProbe, Optional::empty, ResumableRunInventory::none);
    }

    /** Package-private seam: every host probe is injectable so each section can be tested on any host. */
    DoctorCommand(Path home, AutonomousIndexOperations operations, Function<Path, WorkerSandboxReport> sandboxProbe,
                  Supplier<Optional<WslJavaDiagnosis>> wslJavaProbe, ResumableRunsSource resumableRuns) {
        this.home = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
        this.operations = Objects.requireNonNull(operations, "operations");
        this.sandboxProbe = Objects.requireNonNull(sandboxProbe, "sandboxProbe");
        this.commandLocator = DoctorCommand::locateCommand;
        this.wslJavaProbe = Objects.requireNonNull(wslJavaProbe, "wslJavaProbe");
        this.resumableRuns = Objects.requireNonNull(resumableRuns, "resumableRuns");
    }

    /**
     * What {@code doctor} reports about worker sandboxes. Backend identifiers and machine-readable
     * reason codes only: no filesystem path, user name or cgroup name ever enters this record.
     *
     * @param managedLocalBackend   backend selected for managed local providers
     * @param managedLocalAvailable whether that backend honours the managed-local contract here
     * @param untrustedCodeBackend  backend the strict (remote) selector ends on
     * @param remoteIndexingAvailable whether untrusted remote execution is qualified here
     * @param cause                 selection cause name ({@link WorkerSandboxDiagnosis#cause()}): why it is (un)available
     * @param rejectedBackend       OS backend discovered but rejected for untrusted code, if any
     * @param reasons               exact unmet dimension codes (decision) or missing prerequisite codes
     * @param reason                single-line, path-free explanation of the refusal ("" when available)
     */
    record WorkerSandboxReport(
            String managedLocalBackend,
            boolean managedLocalAvailable,
            String untrustedCodeBackend,
            boolean remoteIndexingAvailable,
            String cause,
            Optional<String> rejectedBackend,
            List<String> reasons,
            String reason
    ) {
        WorkerSandboxReport {
            Objects.requireNonNull(managedLocalBackend, "managedLocalBackend");
            Objects.requireNonNull(untrustedCodeBackend, "untrustedCodeBackend");
            Objects.requireNonNull(cause, "cause");
            Objects.requireNonNull(rejectedBackend, "rejectedBackend");
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
            reason = reason == null ? "" : reason;
        }

        boolean closedByDecision() {
            return WorkerSandboxDiagnosis.CAUSE_REJECTED_BY_DECISION.equals(cause);
        }
    }

    /** Everything one run of {@code doctor} observed, rendered as text or as JSON. */
    private record Report(
            StorageReading storage,
            Map<String, String> commands,
            Map<String, String> privateStorage,
            WorkerSandboxReport sandbox,
            Optional<WslJavaDiagnosis> wslJava,
            Instant observedAt,
            boolean ready
    ) {
    }

    /** The sections read from the storage; both are empty, and say nothing, when {@code unavailableCause} is present. */
    private record StorageReading(
            List<AutonomousIndexOperations.ProviderView> providers,
            List<ResumableRunInventory.ProjectRun> resumableRuns,
            Optional<String> unavailableCause
    ) {
        boolean available() {
            return unavailableCause.isEmpty();
        }
    }

    /** Real host probe (managed-local first, then untrusted code), through the host diagnostics service. */
    static WorkerSandboxReport probeWorkerSandbox(Path home) {
        WorkerSandboxDiagnosis diagnosis = HostDiagnosticsService.defaults().workerSandbox(home);
        return new WorkerSandboxReport(
                diagnosis.managedLocalBackend(),
                diagnosis.managedLocalAvailable(),
                diagnosis.untrustedCodeBackend(),
                diagnosis.remoteIndexingAvailable(),
                diagnosis.cause(),
                diagnosis.rejectedBackend(),
                diagnosis.reasons(),
                diagnosis.reason());
    }

    private static Optional<WslJavaDiagnosis> probeWslJava() {
        return HostDiagnosticsService.defaults().wslJava();
    }

    private static Optional<Path> locateCommand(String command) {
        return HostDiagnosticsService.defaults().locateCommand(command);
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, DoctorCommand::parse, NAME, format -> {
            StorageReading storage = readStorage(error);
            Map<String, String> commands = new LinkedHashMap<>();
            for (String command : List.of("java", "javac", "mvn", "node", "npm", "python", "docker")) {
                commands.put(command, commandLocator.apply(command).map(Path::toString).orElse(null));
            }
            Map<String, String> privateStorage = privateStorageDiagnostics();
            WorkerSandboxReport sandbox = Objects.requireNonNull(sandboxProbe.apply(home), "worker sandbox report");
            Optional<WslJavaDiagnosis> wslJava = Objects.requireNonNull(wslJavaProbe.get(), "wslJava report");
            // Remote indexing being closed by decision (ADR 0041) is a fact to expose, not an action to require.
            boolean ready = storage.available() && storage.providers().stream()
                    .filter(AutonomousIndexOperations.ProviderView::requiredByDefault)
                    .noneMatch(ToolsCommand::blocksReadiness);
            Report report = new Report(storage, commands, privateStorage, sandbox, wslJava, Instant.now(), ready);
            if (format == SymbolOutputFormat.JSON) {
                renderJson(output, report);
            } else {
                renderText(output, report);
            }
            return ready ? CliExitCodes.SUCCESS : CliExitCodes.EXECUTION_ERROR;
        });
    }

    public static String usage() {
        return USAGE;
    }

    /** The sections that need the application; a storage that does not open is a finding of the diagnosis. */
    private StorageReading readStorage(Appendable error) throws IOException {
        try {
            return new StorageReading(operations.providers(), readResumableRuns(error), Optional.empty());
        } catch (LazyApplication.OpenFailure notOpened) {
            return new StorageReading(List.of(), List.of(),
                    Optional.of(unavailableCause(notOpened.failure(), error)));
        }
    }

    private static String unavailableCause(Exception failure, Appendable error) throws IOException {
        if (failure instanceof StorageOpenFailure classified) return classified.openCause().name();
        error.append("warning: storage could not be opened: ")
                .append(CliCommandSupport.failureMessage(failure)).append('\n');
        return STORAGE_OPEN_FAILED;
    }

    /** The offered runs; what could not be read is a warning, since a diagnosis reports damage instead of failing on it. */
    private List<ResumableRunInventory.ProjectRun> readResumableRuns(Appendable error) throws IOException {
        ResumableRunInventory inventory;
        try {
            inventory = resumableRuns.resumableRuns();
        } catch (LazyApplication.OpenFailure notOpened) {
            throw notOpened;
        } catch (IOException | RuntimeException unreadableRegistry) {
            if (Thread.currentThread().isInterrupted()) throw unreadableRegistry;
            error.append("warning: resumable runs could not be read\n");
            return List.of();
        }
        if (!inventory.unreadable().isEmpty()) {
            error.append("warning: resumable runs could not be read for ")
                    .append(Integer.toString(inventory.unreadable().size())).append(" project(s)\n");
        }
        return inventory.runs();
    }

    private void renderJson(Appendable output, Report report) throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("minosHome", home.toString());
        map.put("javaRuntime", System.getProperty("java.runtime.version"));
        map.put("javaHome", System.getProperty("java.home"));
        map.put("commands", report.commands());
        List<Map<String, Object>> values = new ArrayList<>();
        for (var provider : report.storage().providers()) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", provider.id());
            value.put("version", provider.version());
            value.put("state", provider.state());
            value.put("requiredByDefault", provider.requiredByDefault());
            value.put("executable", provider.executable());
            value.put("diagnostics", CliCommandSupport.publicDiagnostics(provider.diagnostics()));
            values.add(value);
        }
        map.put(PROVIDERS, values);
        map.put("privateStoragePermissions", report.privateStorage());
        map.put("workerSandbox", sandboxJson(report.sandbox()));
        report.wslJava().ifPresent(diagnosis -> map.put("wslJava", wslJavaJson(diagnosis)));
        map.put("storage", storageJson(report.storage()));
        if (!report.storage().available()) {
            map.put("notInspected", STORAGE_SECTIONS);
        }
        if (!report.storage().resumableRuns().isEmpty()) {
            map.put(RESUMABLE_RUNS, resumableRunsJson(report));
        }
        map.put("ready", report.ready());
        output.append(CliJson.render(map)).append('\n');
    }

    private static Map<String, Object> storageJson(StorageReading storage) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("state", availability(storage.available()));
        storage.unavailableCause().ifPresent(cause -> map.put("cause", cause));
        return map;
    }

    private static void renderStorageText(Appendable output, StorageReading storage) throws IOException {
        output.append("storage: ").append(availability(storage.available()));
        if (storage.available()) {
            output.append('\n');
            return;
        }
        output.append(" (").append(storage.unavailableCause().orElseThrow()).append(")\n");
        for (String section : STORAGE_SECTIONS) {
            output.append(section).append(": NOT_INSPECTED (storage unavailable)\n");
        }
    }

    private static Map<String, Object> sandboxJson(WorkerSandboxReport sandbox) {
        Map<String, Object> managedLocal = new LinkedHashMap<>();
        managedLocal.put("backend", sandbox.managedLocalBackend());
        managedLocal.put("available", sandbox.managedLocalAvailable());
        Map<String, Object> untrusted = new LinkedHashMap<>();
        untrusted.put("backend", sandbox.untrustedCodeBackend());
        untrusted.put("available", sandbox.remoteIndexingAvailable());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("managedLocalProvider", managedLocal);
        map.put("untrustedCode", untrusted);
        map.put("remoteIndexing", availability(sandbox.remoteIndexingAvailable()));
        map.put("cause", sandbox.cause());
        map.put("rejectedBackend", sandbox.rejectedBackend().orElse(null));
        map.put("reasons", sandbox.reasons());
        map.put("reason", sandbox.reason());
        // Only a rejection by decision is governed by the ADR; a missing prerequisite is an operator action.
        map.put("decision", sandbox.closedByDecision() ? DECISION : null);
        return map;
    }

    private static Map<String, Object> wslJavaJson(WslJavaDiagnosis diagnosis) {
        List<Map<String, Object>> checks = new ArrayList<>();
        for (WslJavaDiagnosis.Check check : diagnosis.checks()) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", check.id());
            value.put("state", check.state().name());
            if (check.state() != WslJavaDiagnosis.State.OK) {
                value.put("action", check.action());
            }
            checks.add(value);
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("distribution", diagnosis.distribution().orElse(null));
        map.put("checks", checks);
        return map;
    }

    private static void renderWslJavaText(Appendable output, WslJavaDiagnosis diagnosis) throws IOException {
        output.append("wslJava[distribution]: ").append(diagnosis.distribution().orElse("NONE")).append('\n');
        for (WslJavaDiagnosis.Check check : diagnosis.checks()) {
            output.append("wslJava[").append(check.id()).append("]: ").append(check.state().name());
            if (check.state() != WslJavaDiagnosis.State.OK) {
                output.append(" (").append(check.action()).append(')');
            }
            output.append('\n');
        }
    }

    /** Same keys and same meaning as {@code minos index-status --format json}. */
    private static List<Map<String, Object>> resumableRunsJson(Report report) {
        List<Map<String, Object>> values = new ArrayList<>();
        for (ResumableRunInventory.ProjectRun offered : report.storage().resumableRuns()) {
            ResumableRunStatus run = offered.run();
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("projectId", offered.projectId());
            value.put("projectName", offered.projectName());
            value.put("resumableRunId", run.runId().toString());
            value.put("resumableRunPhase", run.phase());
            value.put("resumableCheckpointAgeSeconds", run.checkpointAgeSeconds(report.observedAt()));
            value.put("resumableTargets", run.resumableTargets());
            values.add(value);
        }
        return values;
    }

    private static void renderResumableRunsText(Appendable output, Report report) throws IOException {
        for (ResumableRunInventory.ProjectRun offered : report.storage().resumableRuns()) {
            ResumableRunStatus run = offered.run();
            output.append("resumableRun[").append(run.runId().toString()).append("]: project ")
                    .append(offered.projectId()).append(" (")
                    .append(TerminalText.value(offered.projectName())).append("), phase ")
                    .append(run.phase()).append(", checkpoint age ")
                    .append(Long.toString(run.checkpointAgeSeconds(report.observedAt()))).append(" s, ")
                    .append(Integer.toString(run.resumableTargets())).append('/')
                    .append(Integer.toString(run.completedExecutions())).append(" targets reusable\n");
        }
    }

    private static String availability(boolean available) {
        return available ? "AVAILABLE" : "UNAVAILABLE";
    }

    private void renderText(Appendable output, Report report) throws IOException {
        WorkerSandboxReport sandbox = report.sandbox();
        output.append("MINOS_HOME: ").append(home.toString()).append('\n');
        output.append("Java runtime: ").append(System.getProperty("java.runtime.version", "unknown")).append('\n');
        output.append("Java home: ").append(System.getProperty("java.home", "unknown")).append('\n');
        for (Map.Entry<String, String> entry : report.commands().entrySet()) {
            output.append("command[").append(entry.getKey()).append("]: ")
                    .append(entry.getValue() == null ? "NOT_FOUND" : entry.getValue()).append('\n');
        }
        if (report.storage().available()) {
            output.append(ToolsCommand.render(report.storage().providers(), SymbolOutputFormat.TEXT)).append('\n');
        }
        for (Map.Entry<String, String> entry : report.privateStorage().entrySet()) {
            output.append("privateStorage[").append(entry.getKey()).append("]: ")
                    .append(entry.getValue()).append('\n');
        }
        output.append("workerSandbox[managedLocalProvider]: ").append(sandbox.managedLocalBackend())
                .append(' ').append(availability(sandbox.managedLocalAvailable())).append('\n');
        output.append("workerSandbox[untrustedCode]: ").append(sandbox.untrustedCodeBackend())
                .append(' ').append(availability(sandbox.remoteIndexingAvailable())).append('\n');
        output.append("workerSandbox[remoteIndexing]: ").append(availability(sandbox.remoteIndexingAvailable()))
                .append(sandbox.closedByDecision() ? " (decision: " + DECISION + ")" : "").append('\n');
        if (!sandbox.remoteIndexingAvailable()) {
            output.append("workerSandbox[cause]: ").append(sandbox.cause()).append('\n');
            output.append("workerSandbox[reason]: ").append(sandbox.reason()).append('\n');
        }
        if (report.wslJava().isPresent()) {
            renderWslJavaText(output, report.wslJava().get());
        }
        renderStorageText(output, report.storage());
        renderResumableRunsText(output, report);
        output.append("verdict: ").append(report.ready() ? "READY" : "ACTION_REQUIRED").append('\n');
    }

    /**
     * Reports the confidentiality actually enforced on the locations that hold user code and its
     * derivatives. Only the location and its enforcement level are reported -- never any content.
     *
     * <p>{@code EXPOSED} means the directory grants access beyond its owner, which MINOS repairs the
     * next time it opens that store; {@code UNSUPPORTED} means the filesystem has no permission
     * model to enforce, which is surfaced rather than silently treated as private.</p>
     */
    private Map<String, String> privateStorageDiagnostics() {
        return HostDiagnosticsService.defaults().privateStorage(home);
    }

    private static SymbolOutputFormat parse(String[] arguments) {
        return OPTIONS.parse(arguments, 0).format();
    }
}
