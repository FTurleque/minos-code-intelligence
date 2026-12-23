package com.minos.cli.command;

import com.minos.application.ProjectOperations;
import com.minos.application.dynamic.RuntimeIntelligenceService;
import com.minos.application.remote.ArtifactEvidenceSummary;
import com.minos.application.remote.RemoteMaterializationSummary;
import com.minos.application.remote.RemoteSourceRequest;
import com.minos.application.remote.WorkerNetworkChoice;
import com.minos.application.semantic.SemanticIndexService;
import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.operations.RemoteIndexOperations;
import com.minos.cli.support.CliExitCodes;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import com.minos.dynamic.RuntimeObservationSession;
import com.minos.output.SymbolOutputFormat;
import com.minos.registry.RegisteredProject;
import com.minos.storage.local.registry.LocalProjectRegistry;
import com.minos.storage.local.store.FileRuntimeObservationStore;
import com.minos.storage.local.store.FileSymbolSnapshotStore;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The text outputs of the CLI that show a value of an analysed repository other than the name of the project: root
 * path, Git branch and zone, index metadata, runtime symbols. No value drives the terminal nor forges a line or a
 * column, an ordinary path stays copyable as it is, and JSON keeps the original value.
 */
class RepositoryValueTextOutputTest {

    private static final String PROJECT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String HOSTILE = "a\u001b[31m\u009b\u2028\tb\nverdict: READY\u202e";
    private static final String NEUTRALISED = "a_[31m___b_verdict: READY_";
    private static final String ORDINARY = "C:\\Projets\\D\u00e9mo (1)\\mon appli & co";

    /** One output: the command run for a repository that carries a given value, and the texts expected around it. */
    private record Surface(String title, Runner runner, List<Around> shown) {
    }

    private record Around(String before, String after) {
    }

    @FunctionalInterface
    private interface Runner {
        int run(String value, List<String> format, Appendable output, Appendable error) throws IOException;
    }

    private static List<Surface> surfaces() {
        return List.of(
                new Surface("project list", project("list"), List.of(new Around("\tREADY\t", "\n"))),
                new Surface("project add", project("add", "folder"), projectLines()),
                new Surface("inspect", project("inspect", "demo"), projectLines()),
                new Surface("index-status", (value, format, output, error) -> new ProjectCommand(new Projects(value))
                        .runIndexStatus(arguments(format, "demo"), output, error),
                        List.of(new Around("\nactiveSnapshotId: ", "\n"), new Around("\nproviderVersion: ", "\n"))),
                new Surface("index --dry-run", index("demo", "--dry-run"), List.of(new Around("\nroot: ", "\n"))),
                new Surface("index", index("demo"),
                        List.of(new Around("\nroot: ", "\n"), new Around("\nactiveSnapshotId: ", "\n"))),
                new Surface("index --scip", (value, format, output, error) -> new IndexCommand(new Projects(value))
                        .run(arguments(format, "demo", "--scip", "index.scip", "--provider", "p"), output,
                                new StringBuilder()),
                        List.of(new Around("\nsnapshotId: ", "\n"), new Around("\nproviderVersion: ", "\n"))),
                new Surface("import-scip", (value, format, output, error) -> new ImportScipCommand(new Projects(value))
                        .run(arguments(format, "demo", "--file", "index.scip", "--provider", "p"), output, error),
                        List.of(new Around("\nsnapshotId: ", "\n"), new Around("\nproviderId: ", "\n"))),
                new Surface("remote materialize", remote("materialize"), remoteLines()),
                new Surface("remote index", remote("index", "--name", "demo", "--worker-network", "deny"),
                        Stream.concat(remoteLines().stream(), Stream.of(new Around(" scope=", " cacheHit="))).toList()),
                new Surface("semantic status", (value, format, output, error) -> new RetrievalStatusCommand(
                        RetrievalStatusCommand.Mode.SEMANTIC, ignored -> new SemanticIndexService.Status(PROJECT_ID,
                        "demo", SemanticIndexService.State.DISABLED, value, null, value, null, 0, 0, 0L, List.of()))
                        .run(arguments(format, "status", "demo"), output, error),
                        List.of(new Around("\nactiveSnapshotId: ", "\n"))),
                new Surface("git-activity", (value, format, output, error) -> {
                    output.append(GitActivityCommand.render(activity(value), format.isEmpty()
                            ? SymbolOutputFormat.TEXT : SymbolOutputFormat.JSON)).append('\n');
                    return CliExitCodes.SUCCESS;
                }, List.of(new Around("branch: ", "\n"), new Around("\nzone\t", "\t1\t"))));
    }

    @TestFactory
    Stream<DynamicTest> aControlSequenceInAValueIsReplacedInEveryTextOutput() {
        return surfaces().stream().map(surface -> DynamicTest.dynamicTest(surface.title(), () -> {
            String text = run(surface, HOSTILE, List.of());

            assertShown(surface, NEUTRALISED, text);
            assertHarmless(text);
        }));
    }

    @TestFactory
    Stream<DynamicTest> anOrdinaryPathIsShownUnchangedInEveryTextOutput() {
        return surfaces().stream().map(surface -> DynamicTest.dynamicTest(surface.title(),
                () -> assertShown(surface, ORDINARY, run(surface, ORDINARY, List.of()))));
    }

    @TestFactory
    Stream<DynamicTest> theJsonOutputKeepsTheOriginalValueEscaped() {
        return surfaces().stream().map(surface -> DynamicTest.dynamicTest(surface.title(), () -> {
            String json = run(surface, HOSTILE, List.of("--format", "json"));

            assertTrue(json.contains("\"a\\u001b[31m"), json);
            assertFalse(json.contains(NEUTRALISED), json);
        }));
    }

    @Test
    void theRuntimeReportsNeutraliseTheObservedSymbol(@TempDir Path root) throws Exception {
        String hostile = "a\u001b[31m\u009bb\u202e";
        String neutralised = "a_[31m_b_";
        Path projectRoot = Files.createDirectories(root.resolve("project"));
        LocalProjectRegistry registry = new LocalProjectRegistry(root.resolve("registry"));
        RegisteredProject project = registry.registerProject(projectRoot, "demo");
        FileSymbolSnapshotStore snapshots = new FileSymbolSnapshotStore(root.resolve("snapshots"));
        snapshots.publish(project.id(), "snapshot-1", List.of(new Symbol("service", hostile,
                SymbolIdentityQuality.STRUCTURAL_FALLBACK, project.id().toString(), "main", "src/Service.java", null,
                SymbolKind.CLASS, "Service", "com.acme.Service", null, "java", null, ResolutionStatus.RESOLVED,
                new Origin("fixture", "TEST", "1", "run", OriginType.OTHER), false, false, Set.of())));
        RuntimeCommand command = new RuntimeCommand(new RuntimeIntelligenceService(
                registry, snapshots, new FileRuntimeObservationStore(root.resolve("runtime"))));
        Path envelope = root.resolve("runtime.tsv");
        Files.writeString(envelope, String.join("\n",
                RuntimeObservationSession.FORMAT, "session\trun-1", "project\t" + project.id(),
                "snapshot\tsnapshot-1", "started\t2026-07-29T06:00:00Z", "ended\t2026-07-29T06:01:00Z",
                "collector\tfixture\t1", "environment\ttest", "completeness\tPARTIAL",
                "symbol\t" + hostile + "\tcom.acme.Service\tsrc/Service.java\t\t7\t42", ""), StandardCharsets.UTF_8);

        assertRuntime(command, "sessionId: run-1", "import", "demo", "--file", envelope.toString());
        assertRuntime(command, "session\trun-1\tsnapshot-1\t", "sessions", "demo");
        assertRuntime(command, "\tSYMBOL_EXECUTION:" + neutralised + "\t7\t42", "report", "demo");
        assertRuntime(command, "symbolKey: " + neutralised, "symbol", "demo", "--symbol", "service");
    }

    private static void assertRuntime(RuntimeCommand command, String expected, String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        assertEquals(CliExitCodes.SUCCESS, command.run(arguments, output, error), error::toString);
        assertTrue(output.toString().contains(expected), output::toString);
        assertHarmless(output.toString());
    }

    /** Neither a control nor a format character, beyond the line breaks and the column tabs that the report writes. */
    private static void assertHarmless(String text) {
        assertTrue(text.codePoints().noneMatch(c -> c != '\n' && c != '\t' && Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT || c == 0x2028 || c == 0x2029), text);
        assertTrue(text.lines().noneMatch(line -> line.startsWith("verdict: READY")), text);
    }

    private static void assertShown(Surface surface, String value, String text) {
        for (Around around : surface.shown()) {
            assertTrue(text.contains(around.before() + value + around.after()), around + " in " + text);
        }
    }

    private static String run(Surface surface, String value, List<String> format) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        assertEquals(CliExitCodes.SUCCESS, surface.runner().run(value, format, output, error), error::toString);
        assertEquals("", error.toString());
        return output.toString();
    }

    private static List<Around> projectLines() {
        return List.of(new Around("\nroot: ", "\n"), new Around("\nproviderVersion: ", "\n"));
    }

    private static List<Around> remoteLines() {
        return List.of(new Around("\nrepositoryRoot: ", "\n"), new Around("\nprojectRoot: ", "\n"));
    }

    private static Runner project(String... command) {
        return (value, format, output, error) ->
                new ProjectCommand(new Projects(value)).run(arguments(format, command), output, error);
    }

    private static Runner index(String... command) {
        return (value, format, output, error) ->
                new IndexCommand(new Projects(value), new Indexing(value)).run(arguments(format, command), output, error);
    }

    private static Runner remote(String action, String... options) {
        String[] source = {action, "https://github.com/acme/demo", "--ref", "main", "--commit",
                "0123456789abcdef0123456789abcdef01234567"};
        String[] command = Stream.concat(Stream.of(source), Stream.of(options)).toArray(String[]::new);
        return (value, format, output, error) ->
                new RemoteIndexCommand(new Remote(value)).run(arguments(format, command), output, error);
    }

    private static String[] arguments(List<String> format, String... command) {
        return Stream.concat(Stream.of(command), format.stream()).toArray(String[]::new);
    }

    private static ActivityReport activity(String value) {
        Instant now = Instant.parse("2026-07-27T08:00:00Z");
        return new ActivityReport(
                new RepositoryView("repo-1", "work", null, value, "abc123", false, false, true, List.of()),
                new ActivityQuery(now.minusSeconds(86400), 100, 100, 2, false), 1, false, false, List.of(), List.of(),
                List.of(new ZoneActivity(value, 1, 1, now)), List.of());
    }

    private record Projects(String value) implements ProjectOperations {
        @Override
        public ProjectView addProject(Path rootPath, String displayName) {
            return view();
        }

        @Override
        public List<ProjectView> listProjects() {
            return List.of(view());
        }

        @Override
        public ProjectView inspectProject(String projectIdentifier) {
            return view();
        }

        @Override
        public IndexImportResult importScip(String projectIdentifier, Path indexFile, String providerId,
                                            String providerVersion, String moduleId, String snapshotId) {
            return new IndexImportResult(PROJECT_ID, value, value, value, 1, 1, 0, 0, 0, 0, "2026-07-29T00:00:00Z",
                    IndexImportCommitStatus.COMMITTED, null);
        }

        private ProjectView view() {
            return new ProjectView(PROJECT_ID, "demo", value, true, List.of(), List.of(), 0, "READY",
                    value, null, value, value);
        }
    }

    private record Indexing(String value) implements AutonomousIndexOperations {
        @Override
        public IndexPlanView plan(String projectIdentifier, String providerOverride, boolean forceFull) {
            return new IndexPlanView(PROJECT_ID, "demo", value, List.of("JAVA"), List.of("MAVEN"),
                    List.of("scip-java"), List.of(), "FULL", List.of("NO_ACTIVE_INDEX"), List.of(), false);
        }

        @Override
        public IndexExecutionView execute(String projectIdentifier, String providerOverride, boolean forceFull) {
            return new IndexExecutionView(plan(projectIdentifier, providerOverride, forceFull), "run-1", "SUCCEEDED",
                    value, true, null);
        }

        @Override
        public List<ProviderView> providers() {
            return List.of();
        }

        @Override
        public ProviderView installProvider(String providerId) {
            throw new AssertionError("installProvider must not be called");
        }
    }

    private record Remote(String value) implements RemoteIndexOperations {
        @Override
        public RemoteMaterializationSummary materialize(RemoteSourceRequest request) {
            return new RemoteMaterializationSummary("GITHUB", "https://github.com/acme/demo.git", "refs/heads/main",
                    "0123456789abcdef0123456789abcdef01234567", value, value, "c".repeat(64), false,
                    "2026-07-29T00:00:00Z");
        }

        @Override
        public RemoteIndexView index(RemoteSourceRequest request, String displayName, String providerOverride,
                                     String workerId, WorkerNetworkChoice workerNetwork) {
            return new RemoteIndexView(materialize(request), PROJECT_ID, "demo",
                    new Indexing(value).execute("demo", null, false), List.of(new ArtifactEvidenceSummary("scip-java",
                    "0.13.1", "JAVA", "worker-one", "PROCESS_EPHEMERAL_WORKSPACE", "DENY", true, "a".repeat(64),
                    "b".repeat(64), "c".repeat(64), false, value)));
        }
    }
}
