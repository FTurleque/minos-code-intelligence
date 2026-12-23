package com.minos.cli.command;

import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliJson;
import com.minos.cli.support.CliOptions;
import com.minos.application.ProjectOperations;
import com.minos.application.indexing.IndexingResumeChoice;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** Autonomous indexing command, with the deprecated SCIP import kept for compatibility. */
public final class IndexCommand {

    public static final String NAME = "index";
    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text("--provider", "--format", "--scip", "--provider-version", "--module", "--snapshot", "--wsl-distro")
            .flag("--force-full", "--dry-run", "--no-resume", "--resume-only", "--via-wsl");
    private static final Pattern WSL_DISTRIBUTION = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");
    private static final String USAGE = """
            Usage: minos index <project> [options]

            Autonomous indexing:
              --provider <id>               Override provider negotiation
              --force-full                  Force a complete provider execution
              --dry-run                     Show discovery/runtime/plan without executing (writes nothing;
                                            not combinable with --no-resume/--resume-only, see `minos index-status`)
              --no-resume                   Never reopen an interrupted run: supersede it and run a complete index
                                            (implies --force-full)
              --resume-only                 Fail without creating a run unless an interrupted run can be resumed
              --format <text|json>          Output format (default: text)
              --via-wsl                     Windows only: run the providers in a WSL2 distribution under the
                                            Linux sandbox, then import the verified artifact
                                            (not combinable with --scip or --dry-run)
              --wsl-distro <name>           WSL distribution for --via-wsl (default: the default distribution)

            An interrupted run (crash, kill, reboot) is reopened by default and only the providers
            without a valid checkpoint are re-executed. A provider that fails explicitly during the
            reopened attempt consumes the run's checkpoints: the next `minos index` starts from scratch.

            Deprecated compatibility import:
              --scip <index.scip>           Import an already generated SCIP artifact
              --provider <id>               Required with --scip
              --provider-version <version>  Provider version when known
              --module <module>             Module identifier associated with the import
              --snapshot <id>               Explicit snapshot id

            Prefer `minos import-scip` for manual artifacts.
            """.stripTrailing();

    private final ProjectOperations projectOperations;
    private final AutonomousIndexOperations autonomousOperations;

    public IndexCommand(ProjectOperations projectOperations) {
        this(projectOperations, null);
    }

    public IndexCommand(ProjectOperations projectOperations, AutonomousIndexOperations autonomousOperations) {
        this.projectOperations = Objects.requireNonNull(projectOperations, "projectOperations");
        this.autonomousOperations = autonomousOperations;
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse, NAME, options -> {
            if (options.scipFile() != null) {
                error.append("warning: `minos index --scip` is deprecated; use `minos import-scip`\n");
                ProjectOperations.IndexImportResult imported = projectOperations.importScip(
                        options.project(), options.scipFile(), options.providerId(),
                        options.providerVersion(), options.moduleId(), options.snapshotId());
                String diagnostic = CliCommandSupport.publicDiagnostic(imported.diagnostic());
                output.append(renderImport(imported, options.format(), diagnostic)).append('\n');
                if (imported.commitStatus() == ProjectOperations.IndexImportCommitStatus.COMMITTED_METADATA_PENDING) {
                    error.append("warning: snapshot committed but project metadata recovery is pending")
                            .append(diagnostic == null ? "" : ": " + diagnostic)
                            .append('\n');
                }
                return CliExitCodes.SUCCESS;
            }
            if (autonomousOperations == null) {
                throw new IllegalStateException("autonomous indexing is not configured in this CLI bootstrap");
            }
            if (options.viaWsl()) {
                output.append(renderExecution(autonomousOperations.executeViaWsl(
                        options.project(), options.providerId(), options.forceFull(), options.resumeChoice(),
                        options.wslDistribution()), options.format())).append('\n');
            } else if (options.dryRun()) {
                output.append(renderPlan(autonomousOperations.plan(
                        options.project(), options.providerId(), options.forceFull()), options.format())).append('\n');
            } else {
                output.append(renderExecution(autonomousOperations.execute(
                        options.project(), options.providerId(), options.forceFull(), options.resumeChoice()),
                        options.format())).append('\n');
            }
            return CliExitCodes.SUCCESS;
        });
    }

    public static String usage() {
        return USAGE;
    }

    static String renderPlan(AutonomousIndexOperations.IndexPlanView plan, SymbolOutputFormat format) {
        Map<String, Object> map = planMap(plan);
        if (format == SymbolOutputFormat.JSON) {
            return CliJson.render(map);
        }
        List<String> lines = new ArrayList<>();
        lines.add("projectId: " + plan.projectId());
        lines.add("project: " + CliCommandSupport.printableProjectName(plan.projectName()));
        lines.add("root: " + plan.rootPath());
        lines.add("languages: " + String.join(",", plan.languages()));
        lines.add("buildSystems: " + String.join(",", plan.buildSystems()));
        lines.add("providers: " + String.join(",", plan.providerIds()));
        lines.add("mode: " + plan.mode());
        lines.add("reasons: " + String.join(",", plan.reasons()));
        lines.add("changedFiles: " + plan.changedFiles().size());
        for (AutonomousIndexOperations.ProviderView runtime : plan.providerRuntimes()) {
            List<String> diagnostics = CliCommandSupport.publicDiagnostics(runtime.diagnostics());
            lines.add("runtime[" + runtime.id() + "]: " + runtime.state()
                    + (diagnostics.isEmpty() ? "" : " — " + String.join("; ", diagnostics)));
        }
        return String.join("\n", lines);
    }

    private static String renderExecution(
            AutonomousIndexOperations.IndexExecutionView execution,
            SymbolOutputFormat format
    ) {
        String diagnostic = CliCommandSupport.publicDiagnostic(execution.diagnostic());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("plan", planMap(execution.plan()));
        map.put("runId", execution.runId());
        map.put("status", execution.status());
        map.put("activeSnapshotId", execution.activeSnapshotId());
        map.put("fingerprintPromoted", execution.fingerprintPromoted());
        map.put("diagnostic", diagnostic);
        map.put("resumed", resumedMap(execution.resumed()));
        if (format == SymbolOutputFormat.JSON) {
            return CliJson.render(map);
        }
        return renderPlan(execution.plan(), SymbolOutputFormat.TEXT) + "\n"
                + "runId: " + nullable(execution.runId()) + "\n"
                + "status: " + execution.status() + "\n"
                + "activeSnapshotId: " + nullable(execution.activeSnapshotId()) + "\n"
                + "fingerprintPromoted: " + execution.fingerprintPromoted() + "\n"
                + "diagnostic: " + nullable(diagnostic) + "\n"
                + "resumed: " + resumedText(execution.resumed());
    }

    private static Map<String, Object> resumedMap(AutonomousIndexOperations.ResumeView resumed) {
        if (resumed == null) return null;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("attempt", resumed.attempt());
        map.put("reusedTargets", resumed.reusedTargets());
        map.put("reexecutedTargets", resumed.reexecutedTargets());
        map.put("refusalReason", resumed.refusalReason());
        return map;
    }

    private static String resumedText(AutonomousIndexOperations.ResumeView resumed) {
        if (resumed == null) return "none";
        if (resumed.refusalReason() != null) {
            return "refused (" + resumed.refusalReason() + "), " + resumed.reexecutedTargets() + " re-executed";
        }
        int total = resumed.reusedTargets() + resumed.reexecutedTargets();
        return "attempt " + resumed.attempt() + ", " + resumed.reusedTargets() + "/" + total + " targets reused, "
                + resumed.reexecutedTargets() + " re-executed";
    }

    private static Map<String, Object> planMap(AutonomousIndexOperations.IndexPlanView plan) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("projectId", plan.projectId());
        map.put("project", plan.projectName());
        map.put("root", plan.rootPath());
        map.put("languages", plan.languages());
        map.put("buildSystems", plan.buildSystems());
        map.put("providers", plan.providerIds());
        map.put("mode", plan.mode());
        map.put("reasons", plan.reasons());
        map.put("changedFiles", plan.changedFiles());
        map.put("forcedFull", plan.forcedFull());
        List<Map<String, Object>> runtimes = new ArrayList<>();
        for (AutonomousIndexOperations.ProviderView runtime : plan.providerRuntimes()) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", runtime.id());
            value.put("version", runtime.version());
            value.put("state", runtime.state());
            value.put("executable", runtime.executable());
            value.put("diagnostics", CliCommandSupport.publicDiagnostics(runtime.diagnostics()));
            runtimes.add(value);
        }
        map.put("providerRuntimes", runtimes);
        return map;
    }

    private static String renderImport(
            ProjectOperations.IndexImportResult result,
            SymbolOutputFormat format,
            String diagnostic
    ) {
        Map<String, Object> map = CliCommandSupport.importResultMap(result, diagnostic);
        if (format == SymbolOutputFormat.JSON) {
            return CliJson.render(map);
        }
        return String.join("\n",
                "projectId: " + result.projectId(),
                "snapshotId: " + result.snapshotId(),
                "providerId: " + result.providerId(),
                "providerVersion: " + nullable(result.providerVersion()),
                "normalizedSymbols: " + result.normalizedSymbolCount(),
                "occurrences: " + result.occurrenceCount(),
                "relationships: " + result.relationshipCount(),
                "relatedTests: " + result.relatedTestRelationshipCount(),
                "unresolvedOccurrences: " + result.unresolvedOccurrenceCount(),
                "unresolvedRelationships: " + result.unresolvedRelationshipCount(),
                "completedAt: " + result.completedAt(),
                "commitStatus: " + result.commitStatus().name(),
                "diagnostic: " + nullable(diagnostic));
    }

    private static String nullable(String value) {
        return value == null ? "-" : value;
    }

    private record Options(
            String project,
            String providerId,
            boolean forceFull,
            boolean dryRun,
            SymbolOutputFormat format,
            Path scipFile,
            String providerVersion,
            String moduleId,
            String snapshotId,
            IndexingResumeChoice resumeChoice,
            boolean viaWsl,
            String wslDistribution
    ) {
        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            String provider = options.text("--provider");
            boolean forceFull = options.has("--force-full");
            boolean dryRun = options.has("--dry-run");
            boolean noResume = options.has("--no-resume");
            boolean resumeOnly = options.has("--resume-only");
            String scipValue = options.text("--scip");
            Path scip = scipValue == null ? null : Path.of(scipValue);
            String providerVersion = options.text("--provider-version");
            String module = options.text("--module");
            String snapshot = options.text("--snapshot");
            boolean viaWsl = options.has("--via-wsl");
            String wslDistribution = options.text("--wsl-distro");
            validateWslRoute(viaWsl, wslDistribution, scip != null, dryRun);
            validateResumeFlags(dryRun, noResume, resumeOnly);
            if (scip != null) {
                validateScipImport(provider, forceFull || dryRun || noResume || resumeOnly);
            } else if (providerVersion != null || module != null || snapshot != null) {
                throw new IllegalArgumentException("--provider-version/--module/--snapshot require --scip");
            }
            IndexingResumeChoice resumeChoice = noResume ? IndexingResumeChoice.NO_RESUME
                    : resumeOnly ? IndexingResumeChoice.RESUME_ONLY : IndexingResumeChoice.RESUME;
            return new Options(project, provider, forceFull, dryRun, options.format(), scip, providerVersion, module,
                    snapshot, resumeChoice, viaWsl, wslDistribution);
        }

        private static void validateResumeFlags(boolean dryRun, boolean noResume, boolean resumeOnly) {
            if (noResume && resumeOnly) {
                throw new IllegalArgumentException("--no-resume and --resume-only are mutually exclusive");
            }
            if (dryRun && (noResume || resumeOnly)) {
                throw new IllegalArgumentException("--dry-run executes nothing, so it cannot be combined with "
                        + "--no-resume/--resume-only (`minos index-status <project>` shows the run that could be resumed)");
            }
        }

        private static void validateScipImport(String provider, boolean executionFlags) {
            if (provider == null || provider.isBlank()) {
                throw new IllegalArgumentException("--provider is required with --scip");
            }
            if (executionFlags) {
                throw new IllegalArgumentException(
                        "--force-full/--dry-run/--no-resume/--resume-only cannot be combined with --scip");
            }
        }

        /** Usage checks of the WSL2 route, run before anything else so a refusal never resolves the project. */
        private static void validateWslRoute(boolean viaWsl, String distribution, boolean scip, boolean dryRun) {
            if (!viaWsl) {
                if (distribution != null) {
                    throw new IllegalArgumentException("--wsl-distro requires --via-wsl");
                }
                return;
            }
            if (scip) {
                throw new IllegalArgumentException("--via-wsl cannot be combined with --scip");
            }
            if (dryRun) {
                throw new IllegalArgumentException("--via-wsl cannot be combined with --dry-run");
            }
            if (distribution != null && !WSL_DISTRIBUTION.matcher(distribution).matches()) {
                throw new IllegalArgumentException(
                        "--wsl-distro must be a WSL distribution name (letters, digits, '.', '_' or '-')");
            }
            if (!hostIsWindows()) {
                throw new IllegalArgumentException("--via-wsl is only available on a Windows installation");
            }
        }

        /** The route exists only for a Windows host, so this usage check needs no application. */
        static boolean hostIsWindows() {
            return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        }
    }
}
