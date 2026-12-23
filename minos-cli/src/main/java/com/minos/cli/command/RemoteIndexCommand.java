package com.minos.cli.command;

import com.minos.application.remote.ArtifactEvidenceSummary;
import com.minos.application.remote.RemoteMaterializationSummary;
import com.minos.application.remote.RemoteSourceRequest;
import com.minos.application.remote.WorkerNetworkChoice;
import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.operations.RemoteIndexOperations;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliJson;
import com.minos.cli.support.CliOptions;
import com.minos.output.SymbolOutputFormat;
import com.minos.output.TerminalText;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Opt-in CLI surface for immutable remote materialization and worker-backed indexing.
 *
 * <p>{@code remote materialize} is fully available. {@code remote index} is <strong>closed by
 * decision (ADR 0041)</strong>: it refuses before any side effect, with the rejected sandbox
 * backend and its unmet dimension codes in the {@code remote index failed: …} line, and
 * {@code minos doctor} reports the same cause. The command stays in place as the contract a future
 * qualified backend must honour.</p>
 */
public final class RemoteIndexCommand {

    public static final String NAME = "remote";
    private static final CliOptions.Spec MATERIALIZE_OPTIONS = CliOptions.spec()
            .text("--ref", "--commit", "--subdir", "--credential-env", "--format");
    private static final CliOptions.Spec INDEX_OPTIONS = CliOptions.spec()
            .text("--ref", "--commit", "--subdir", "--credential-env", "--format")
            .text("--name", "--provider", "--worker", "--worker-network");
    private static final String USAGE = """
            Usage:
              minos remote materialize <https-url> --ref <branch|tag> --commit <sha> [options]
              minos remote index <https-url> --ref <branch|tag> --commit <sha> --name <name>
                    --worker-network <allow|deny> [options]

            Common options:
              --subdir <relative-path>       Project root inside the repository
              --credential-env <NAME>        MINOS_REMOTE_TOKEN[_SUFFIX] or the host's token variable
              --format <text|json>           Output format (default: text)

            Index options:
              --provider <id>                Override provider negotiation
              --worker <id>                  Worker identity (default: local-qualified)
              --worker-network <allow|deny>  Required explicit provider network policy

            Security contract:
              github.com/gitlab.com HTTPS only; full commit pin required; no URL credentials.
              Remote providers run only inside a qualified OS sandbox; native fallback is rejected.
              allow/deny controls network inside that qualified sandbox and never weakens host isolation.
            """.stripTrailing();

    private final RemoteIndexOperations operations;

    public RemoteIndexCommand(RemoteIndexOperations operations) {
        this.operations = Objects.requireNonNull(operations, "operations");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                (options, exception) -> "remote " + options.action().command() + " failed: "
                        + CliCommandSupport.failureMessage(CliCommandSupport.unwrapRuntime(exception)),
                options -> {
                    // D9: the source is validated here, before the lazy operations open the application.
                    RemoteSourceRequest request = RemoteSourceRequest.of(
                            options.repository(), options.reference(), options.commit(), options.subdirectory(),
                            options.credentialEnvironmentVariable());
                    if (options.action() == Action.MATERIALIZE) {
                        output.append(renderMaterialization(operations.materialize(request), options.format()))
                                .append('\n');
                    } else {
                        output.append(renderIndex(operations.index(
                                request, options.displayName(), options.provider(), options.workerId(),
                                options.workerNetwork()), options.format())).append('\n');
                    }
                    return CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    private static String renderMaterialization(
            RemoteMaterializationSummary value,
            SymbolOutputFormat format
    ) {
        Map<String, Object> map = materializationMap(value);
        if (format == SymbolOutputFormat.JSON) {
            return CliJson.render(map);
        }
        return TerminalText.lines(
                "host: " + value.host(),
                "repository: " + value.repository(),
                "reference: " + value.reference(),
                "commit: " + value.commit(),
                "repositoryRoot: " + value.repositoryRoot(),
                "projectRoot: " + value.projectRoot(),
                "cacheKey: " + value.cacheKey(),
                "cacheHit: " + value.cacheHit(),
                "materializedAt: " + value.materializedAt());
    }

    private static String renderIndex(RemoteIndexOperations.RemoteIndexView value, SymbolOutputFormat format) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("materialization", materializationMap(value.materialization()));
        map.put("projectId", value.projectId());
        map.put("projectName", value.projectName());
        map.put("execution", executionMap(value.execution()));
        map.put("artifacts", value.artifacts().stream().map(RemoteIndexCommand::artifactMap).toList());
        if (format == SymbolOutputFormat.JSON) {
            return CliJson.render(map);
        }
        List<String> lines = new ArrayList<>();
        lines.add("projectId: " + value.projectId());
        lines.add("projectName: " + value.projectName());
        lines.add("status: " + value.execution().status());
        lines.add("activeSnapshotId: " + nullable(value.execution().activeSnapshotId()));
        for (ArtifactEvidenceSummary artifact : value.artifacts()) {
            lines.add("artifact[" + artifact.providerId() + "]: PASS sha256=" + artifact.artifactSha256()
                    + " worker=" + artifact.workerId()
                    + " isolation=" + artifact.isolation()
                    + " network=" + artifact.networkPolicy()
                    + " scope=" + (artifact.projectRelativeRoot().isEmpty() ? "." : artifact.projectRelativeRoot())
                    + " cacheHit=" + artifact.cacheHit());
        }
        return renderMaterialization(value.materialization(), SymbolOutputFormat.TEXT) + "\n"
                + TerminalText.lines(lines);
    }

    private static Map<String, Object> materializationMap(RemoteMaterializationSummary value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("host", value.host());
        map.put("repository", value.repository());
        map.put("reference", value.reference());
        map.put("commit", value.commit());
        map.put("repositoryRoot", value.repositoryRoot());
        map.put("projectRoot", value.projectRoot());
        map.put("cacheKey", value.cacheKey());
        map.put("cacheHit", value.cacheHit());
        map.put("materializedAt", value.materializedAt());
        return map;
    }

    private static Map<String, Object> executionMap(AutonomousIndexOperations.IndexExecutionView value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("runId", value.runId());
        map.put("status", value.status());
        map.put("activeSnapshotId", value.activeSnapshotId());
        map.put("fingerprintPromoted", value.fingerprintPromoted());
        map.put("diagnostic", CliCommandSupport.publicDiagnostic(value.diagnostic()));
        map.put("providers", value.plan().providerIds());
        map.put("languages", value.plan().languages());
        map.put("buildSystems", value.plan().buildSystems());
        map.put("mode", value.plan().mode());
        return map;
    }

    private static Map<String, Object> artifactMap(ArtifactEvidenceSummary value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("providerId", value.providerId());
        map.put("providerVersion", value.providerVersion());
        map.put("language", value.language());
        map.put("workerId", value.workerId());
        map.put("isolation", value.isolation());
        map.put("networkPolicy", value.networkPolicy());
        map.put("networkDenyEnforced", value.networkDenyEnforced());
        map.put("artifactSha256", value.artifactSha256());
        map.put("bundleSha256", value.bundleSha256());
        map.put("cacheKey", value.cacheKey());
        map.put("cacheHit", value.cacheHit());
        map.put("projectRelativeRoot", value.projectRelativeRoot());
        return map;
    }

    private static String nullable(String value) {
        return value == null ? "-" : value;
    }

    private enum Action {
        MATERIALIZE("materialize"), INDEX("index");
        private final String command;
        Action(String command) { this.command = command; }
        String command() { return command; }
    }

    private record Options(
            Action action,
            String repository,
            String reference,
            String commit,
            String subdirectory,
            String credentialEnvironmentVariable,
            SymbolOutputFormat format,
            String displayName,
            String provider,
            String workerId,
            WorkerNetworkChoice workerNetwork
    ) {
        private static Options parse(String[] arguments) {
            if (arguments.length < 2) {
                throw new IllegalArgumentException("expected <materialize|index> <https-url>");
            }
            Action action = switch (arguments[0]) {
                case "materialize" -> Action.MATERIALIZE;
                case "index" -> Action.INDEX;
                default -> throw new IllegalArgumentException("unknown remote action: " + arguments[0]);
            };
            String repository = CliCommandSupport.operand(arguments[1], "https-url");
            CliOptions options = (action == Action.INDEX ? INDEX_OPTIONS : MATERIALIZE_OPTIONS).parse(arguments, 2);
            String reference = options.text("--ref");
            String commit = options.text("--commit");
            if (reference == null) throw new IllegalArgumentException("--ref is required");
            if (commit == null) throw new IllegalArgumentException("--commit is required");
            String displayName = action == Action.INDEX ? options.text("--name") : null;
            if (action == Action.INDEX && (displayName == null || displayName.isBlank())) {
                throw new IllegalArgumentException("--name is required for remote index");
            }
            String network = action == Action.INDEX ? options.text("--worker-network") : null;
            if (action == Action.INDEX && network == null) {
                throw new IllegalArgumentException("--worker-network is required for remote index");
            }
            return new Options(action, repository, reference, commit, options.text("--subdir"),
                    options.text("--credential-env"), options.format(), displayName,
                    action == Action.INDEX ? options.text("--provider") : null,
                    action == Action.INDEX ? options.text("--worker", "local-qualified") : "local-qualified",
                    network == null ? null : parseNetwork(network));
        }

        private static WorkerNetworkChoice parseNetwork(String value) {
            return switch (value.toLowerCase(java.util.Locale.ROOT)) {
                case "allow" -> WorkerNetworkChoice.ALLOW;
                case "deny" -> WorkerNetworkChoice.DENY;
                default -> throw new IllegalArgumentException("worker network policy must be allow or deny");
            };
        }
    }
}
