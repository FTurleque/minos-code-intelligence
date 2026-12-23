package com.minos.cli.command;

import com.minos.application.ProjectOperations;
import com.minos.application.remote.ArtifactEvidenceSummary;
import com.minos.application.remote.RemoteMaterializationSummary;
import com.minos.application.remote.RemoteSourceRequest;
import com.minos.application.remote.WorkerNetworkChoice;
import com.minos.application.semantic.SemanticIndexService;
import com.minos.architecture.ArchitectureCentralityService;
import com.minos.architecture.ArchitectureConcentrationService;
import com.minos.architecture.ArchitectureDependencyService;
import com.minos.architecture.ArchitectureIntelligenceService;
import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureModuleSelection;
import com.minos.architecture.ArchitectureTechnologyService;
import com.minos.architecture.ArchitectureTopologyService;
import com.minos.architecture.ProjectArchitectureQuery;
import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.operations.RemoteIndexOperations;
import com.minos.cli.support.CliExitCodes;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.BuildSystem;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import com.minos.discovery.ProjectDiscovery.Language;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every text output of the CLI that shows the name of a project: the name cannot drive the terminal nor forge a line,
 * an ordinary name is shown unchanged, and the JSON output keeps the original value.
 */
class ProjectNameTextOutputTest {

    private static final String PROJECT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String HOSTILE = "demo\u001b[31m\nverdict: READY\u202e";
    private static final String NEUTRALISED = "demo_[31m_verdict: READY_";
    private static final String JSON_ESCAPED = "demo\\u001b[31m\\nverdict: READY";
    private static final String ORDINARY = "D\u00e9mo projet 1";

    /** One output: the command run for a project of a given name, and the text expected around that name. */
    private record Surface(String title, Runner runner, String before, String after, boolean json) {
    }

    @FunctionalInterface
    private interface Runner {
        int run(String projectName, List<String> format, Appendable output, Appendable error) throws IOException;
    }

    private static List<Surface> surfaces() {
        return List.of(
                new Surface("project list", project("list"), PROJECT_ID + "\t", "\tREADY\tproject-root\n", true),
                new Surface("project add", project("add", "folder"), "\nname: ", "\nroot: ", true),
                new Surface("inspect", project("inspect", "demo"), "\nname: ", "\nroot: ", true),
                new Surface("index-status", (name, format, output, error) -> new ProjectCommand(new Projects(name))
                        .runIndexStatus(arguments(format, "demo"), output, error), "\nprojectName: ", "\nstate: ", true),
                new Surface("index --dry-run", index("demo", "--dry-run"), "\nproject: ", "\nroot: ", true),
                new Surface("index", index("demo"), "\nproject: ", "\nroot: ", true),
                new Surface("remote index", (name, format, output, error) -> new RemoteIndexCommand(new Remote(name))
                        .run(arguments(format, "index", "https://github.com/acme/demo", "--ref", "main", "--commit",
                                "0123456789abcdef0123456789abcdef01234567", "--name", "demo", "--worker-network",
                                "deny"), output, error), "\nprojectName: ", "\nstatus: ", true),
                new Surface("semantic status", retrieval(RetrievalStatusCommand.Mode.SEMANTIC),
                        "\nprojectName: ", "\nstate: ", true),
                new Surface("hybrid status", retrieval(RetrievalStatusCommand.Mode.HYBRID),
                        "\nprojectName: ", "\nstate: ", true),
                new Surface("architecture", architecture("demo"), "project: ", " (" + PROJECT_ID + ")\n", true),
                new Surface("architecture of the root module", architecture("demo", "--module", "."),
                        "module: ", " (", true),
                new Surface("architecture as Mermaid", architecture("demo", "--format", "mermaid"),
                        "%% MINOS project: ", " | snapshot: ", false),
                new Surface("architecture as Mermaid, root module", architecture("demo", "--format", "mermaid",
                        "--module", "."), "[\"", "\"]", false),
                new Surface("architecture as DOT", architecture("demo", "--format", "dot"),
                        "graph [label=\"", " @ ", false),
                new Surface("architecture as DOT, root module", architecture("demo", "--format", "dot",
                        "--module", "."), "\" [label=\"", "\"];", false));
    }

    @TestFactory
    Stream<DynamicTest> aControlSequenceInTheNameIsReplacedInEveryTextOutput() {
        return surfaces().stream().map(surface -> DynamicTest.dynamicTest(surface.title(), () -> {
            String text = run(surface, HOSTILE, List.of());

            assertShown(surface, NEUTRALISED, text);
            assertTrue(text.chars().noneMatch(c -> c == '\u001b' || c == '\u202e'), text);
            assertTrue(text.lines().noneMatch(line -> line.startsWith("verdict: READY")), text);
        }));
    }

    @TestFactory
    Stream<DynamicTest> anOrdinaryNameIsShownUnchangedInEveryTextOutput() {
        return surfaces().stream().map(surface -> DynamicTest.dynamicTest(surface.title(),
                () -> assertShown(surface, ORDINARY, run(surface, ORDINARY, List.of()))));
    }

    @TestFactory
    Stream<DynamicTest> theJsonOutputKeepsTheOriginalNameEscaped() {
        return surfaces().stream().filter(Surface::json).map(surface -> DynamicTest.dynamicTest(surface.title(), () -> {
            String json = run(surface, HOSTILE, List.of("--format", "json"));

            assertTrue(json.contains("\"" + JSON_ESCAPED), json);
        }));
    }

    private static void assertShown(Surface surface, String name, String text) {
        assertTrue(text.contains(surface.before() + name + surface.after()), text);
    }

    private static String run(Surface surface, String projectName, List<String> format) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        assertEquals(CliExitCodes.SUCCESS, surface.runner().run(projectName, format, output, error), error::toString);
        assertEquals("", error.toString());
        return output.toString();
    }

    private static Runner project(String... command) {
        return (name, format, output, error) ->
                new ProjectCommand(new Projects(name)).run(arguments(format, command), output, error);
    }

    private static Runner index(String... command) {
        return (name, format, output, error) ->
                new IndexCommand(new Projects(name), new Indexing(name)).run(arguments(format, command), output, error);
    }

    private static Runner retrieval(RetrievalStatusCommand.Mode mode) {
        return (name, format, output, error) -> new RetrievalStatusCommand(mode, ignored ->
                new SemanticIndexService.Status(PROJECT_ID, name, SemanticIndexService.State.DISABLED, "snapshot-1",
                        null, null, null, 0, 0, 0L, List.of()))
                .run(arguments(format, "status", "demo"), output, error);
    }

    private static Runner architecture(String... command) {
        return (name, format, output, error) ->
                new ArchitectureCommand(architectureOf(name)).run(arguments(format, command), output, error);
    }

    private static String[] arguments(List<String> format, String... command) {
        return Stream.concat(Stream.of(command), format.stream()).toArray(String[]::new);
    }

    /** The architecture of a project whose only module is its root: discovery gives both the name of the folder. */
    private static ProjectArchitectureQuery architectureOf(String projectName) {
        CodeKnowledgeSnapshot snapshot = new CodeKnowledgeSnapshot(UUID.fromString(PROJECT_ID), "snapshot-1",
                List.of(), List.of(), List.of());
        ProjectDiscovery discovery = new ProjectDiscovery(Path.of("."), projectName, Set.of(Language.JAVA),
                Set.of(BuildSystem.MAVEN),
                List.of(new DiscoveredModule(Path.of(""), projectName, Set.of(BuildSystem.MAVEN), List.of())));
        var overview = new ArchitectureTopologyService().build(discovery, snapshot);
        var dependencies = new ArchitectureDependencyService().build(discovery, snapshot);
        var concentration = new ArchitectureConcentrationService().analyze(overview, dependencies);
        ArchitectureIntelligenceService service = new ArchitectureIntelligenceService();
        ArchitectureIntelligenceView view = service.compose(overview, dependencies, concentration,
                new ArchitectureCentralityService().rank(concentration),
                new ArchitectureTechnologyService().detect(discovery, overview));
        return (ProjectArchitectureQuery) Proxy.newProxyInstance(ProjectArchitectureQuery.class.getClassLoader(),
                new Class<?>[]{ProjectArchitectureQuery.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getArchitectureIntelligence" -> view;
                    case "getModuleContext" -> service.moduleContext(view, (String) arguments[1]);
                    case "getArchitectureIntelligenceForModule" -> new ArchitectureModuleSelection(view,
                            service.moduleContext(view, (String) arguments[1]).module().id());
                    default -> throw new AssertionError("unexpected call: " + method.getName());
                });
    }

    private record Projects(String name) implements ProjectOperations {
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
            throw new AssertionError("importScip must not be called");
        }

        private ProjectView view() {
            return new ProjectView(PROJECT_ID, name, "project-root", true, List.of(), List.of(), 0, "READY",
                    null, null, null, null);
        }
    }

    private record Indexing(String name) implements AutonomousIndexOperations {
        @Override
        public IndexPlanView plan(String projectIdentifier, String providerOverride, boolean forceFull) {
            return new IndexPlanView(PROJECT_ID, name, "project-root", List.of("JAVA"), List.of("MAVEN"),
                    List.of("scip-java"), List.of(), "FULL", List.of("NO_ACTIVE_INDEX"), List.of(), false);
        }

        @Override
        public IndexExecutionView execute(String projectIdentifier, String providerOverride, boolean forceFull) {
            return new IndexExecutionView(plan(projectIdentifier, providerOverride, forceFull), "run-1", "SUCCEEDED",
                    "snapshot-1", true, null);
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

    private record Remote(String name) implements RemoteIndexOperations {
        @Override
        public RemoteMaterializationSummary materialize(RemoteSourceRequest request) {
            return new RemoteMaterializationSummary("GITHUB", "https://github.com/acme/demo.git", "refs/heads/main",
                    "0123456789abcdef0123456789abcdef01234567", "cache/repository", "cache/repository",
                    "c".repeat(64), false, "2026-07-29T00:00:00Z");
        }

        @Override
        public RemoteIndexView index(RemoteSourceRequest request, String displayName, String providerOverride,
                                     String workerId, WorkerNetworkChoice workerNetwork) {
            return new RemoteIndexView(materialize(request), PROJECT_ID, name,
                    new Indexing(name).execute("demo", null, false), List.of(new ArtifactEvidenceSummary("scip-java",
                    "0.13.1", "JAVA", "worker-one", "PROCESS_EPHEMERAL_WORKSPACE", "DENY", true, "a".repeat(64),
                    "b".repeat(64), "c".repeat(64), false, "")));
        }
    }
}
