package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.diagnostics.InternalFailureReporter;
import com.minos.io.InternalFailureJournal;
import com.minos.testsupport.LogCapture;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.dynamic.CorrelatedRuntimeObservation;
import com.minos.dynamic.CorrelatedRuntimeSession;
import com.minos.dynamic.RuntimeObservation;
import com.minos.dynamic.RuntimeObservationCompleteness;
import com.minos.dynamic.RuntimeObservationSession;
import com.minos.dynamic.RuntimeObservationType;
import com.minos.dynamic.RuntimeResolutionStatus;
import com.minos.dynamic.RuntimeSymbolReference;
import com.minos.dynamic.RuntimeSymbolResolution;
import com.minos.registry.RegisteredProject;
import com.minos.testsupport.WriteProtectedTree;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.GroupPrincipal;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * ARCH-0017: the MCP query plane is read-only. The Compose files therefore mount the data directory read-only for the
 * {@code minos-mcp} service: no tool may need to write there to answer.
 */
class MinosMcpWriteProtectedHomeTest {
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);
    private static final String INTERNAL_FAILURE = "MINOS tool execution failed";

    @TempDir
    Path temp;

    @Test
    void aSymbolQueryAnswersOnAWriteProtectedHomeAndLeavesItUntouched() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
                Map<String, String> before = protectedHome.state();

                var result = McpToolCalls.call(tools, "minos_find_symbols",
                        Map.of("project", "fixture", "query", "Greeting"));

                assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
                assertTrue(McpToolCalls.text(result).contains("com.acme.GreetingService"), McpToolCalls.text(result));
                assertEquals(before, protectedHome.state(), "a query must not open, harden or create anything");
            }
        }
    }

    /** A functional refusal (unknown symbol, team mode off) is an answer; the opaque internal failure is not. */
    @Test
    void noToolFailsInternallyOnAWriteProtectedHome() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
                Map<String, String> before = protectedHome.state();
                List<String> failed = new ArrayList<>();

                for (SyncToolSpecification specification : tools.specifications()) {
                    Map<String, Object> arguments = new HashMap<>();
                    Map<String, Object> schema = specification.tool().inputSchema();
                    if (schema.get("required") instanceof List<?> required) {
                        required.forEach(name -> arguments.put(name.toString(), "GreetingService"));
                    }
                    if (schema.get("properties") instanceof Map<?, ?> properties && properties.containsKey("project")) {
                        arguments.put("project", "fixture");
                    }
                    var result = McpToolCalls.call(tools, specification.tool().name(), arguments);
                    if (McpToolCalls.text(result).contains(INTERNAL_FAILURE)) failed.add(specification.tool().name());
                }

                assertEquals(List.of(), failed, "tools that fail internally when MINOS_HOME cannot be written");
                assertEquals(before, protectedHome.state(), "no tool may open, harden or create anything");
            }
        }
    }

    private void seed(MinosApplication application) throws Exception {
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application).registerProject(
                Files.createDirectories(temp.resolve("project")), "fixture");
        MinosApplicationTestAccess.snapshotStore(application).publish(project.id(), "snapshot-read-only",
                List.of(new Symbol("GreetingService", "key:GreetingService", SymbolIdentityQuality.STRUCTURAL_FALLBACK,
                        project.id().toString(), null, "src/GreetingService.java", null, SymbolKind.CLASS,
                        "GreetingService", "com.acme.GreetingService", null, "java", null,
                        ResolutionStatus.RESOLVED, ORIGIN, false, false, Set.of())),
                List.of(), List.of());
        // A project that has a runtime session reads it under its own lease: without one, the runtime tools
        // return before taking any lock and would prove nothing.
        RuntimeSymbolReference reference = new RuntimeSymbolReference("key:GreetingService", null, null, null);
        RuntimeObservation observation = new RuntimeObservation(
                RuntimeObservationType.SYMBOL_EXECUTION, reference, null, 3, 100);
        MinosApplicationTestAccess.runtimeObservationStore(application).save(new CorrelatedRuntimeSession(
                new RuntimeObservationSession(RuntimeObservationSession.FORMAT, "run-1", project.id(),
                        "snapshot-read-only", Instant.parse("2026-07-29T06:00:00Z"),
                        Instant.parse("2026-07-29T06:01:00Z"), "fixture", "1", "test",
                        RuntimeObservationCompleteness.PARTIAL, List.of(observation)),
                Instant.parse("2026-07-29T07:00:00Z"), "a".repeat(64),
                List.of(new CorrelatedRuntimeObservation(observation,
                        new RuntimeSymbolResolution(RuntimeResolutionStatus.RESOLVED, reference, "GreetingService",
                                "key:GreetingService", "com.acme.GreetingService", List.of(), false), null))));
    }

    @Test
    void theRuntimeSessionsAreListedOnAWriteProtectedHome() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
                Map<String, String> before = protectedHome.state();

                var result = McpToolCalls.call(tools, "minos_runtime_sessions", Map.of("project", "fixture"));

                assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
                assertTrue(McpToolCalls.text(result).contains("run-1"), McpToolCalls.text(result));
                assertEquals(before, protectedHome.state(), "listing the sessions must not write anything");
            }
        }
    }

    @Test
    void theProjectsAreListedOnAWriteProtectedHome() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
                Map<String, String> before = protectedHome.state();

                var result = McpToolCalls.call(tools, "minos_projects", Map.of());

                assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
                assertTrue(McpToolCalls.text(result).contains("\"activeSnapshotId\":\"snapshot-read-only\""),
                        McpToolCalls.text(result));
                assertEquals(before, protectedHome.state(), "listing the projects must not write anything");
            }
        }
    }

    @Test
    void theFreshnessIsReadOnAWriteProtectedHome() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            var project = MinosApplicationTestAccess.projectRegistry(application).listProjects().getFirst();
            var fingerprints = MinosApplicationTestAccess.fingerprintStore(application);
            fingerprints.publish(project.id(), "snapshot-read-only",
                    MinosApplicationTestAccess.fingerprintService(application).capture(project.rootPath()));
            fingerprints.promote(project.id(), "snapshot-read-only");
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
                Map<String, String> before = protectedHome.state();

                var result = McpToolCalls.call(tools, "minos_snapshot_freshness", Map.of("project", "fixture"));

                assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
                assertTrue(McpToolCalls.text(result).startsWith(
                        "{\"state\":\"FRESH\",\"snapshotId\":\"snapshot-read-only\""), McpToolCalls.text(result));
                assertEquals(before, protectedHome.state(), "comparing the tree must not write anything");
            }
        }
    }

    @Test
    void theGitActivityIsReadOnAWriteProtectedHome() throws Exception {
        assumeFalse(newFilesBelongToAGroup(),
                "the process is elevated: its new files belong to a group, and the Git activity is refused");

        CallToolResult result = gitActivityOnAWriteProtectedHome();

        assertFalse(McpToolCalls.isError(result), "the Git activity is refused");
        assertTrue(McpToolCalls.text(result).contains("add the greeting"), "the commit is not in the answer");
    }

    /** An elevated Windows account gives its files to a group, which the system does not tell without a write. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void theGitActivityOfAnElevatedProcessIsRefusedOnAWriteProtectedHomeWithoutTheReason() throws Exception {
        assumeTrue(newFilesBelongToAGroup(), "the process is not elevated: its new files belong to its user");

        CallToolResult result = gitActivityOnAWriteProtectedHome();

        assertTrue(McpToolCalls.isError(result), "the Git activity is answered");
        assertTrue(McpToolCalls.text(result).matches(
                Pattern.quote(MinosMcpGitActivityTest.REFUSAL) + "[0-9a-f]{8}\\)"), "the refusal is not the fixed text");
    }

    private boolean newFilesBelongToAGroup() throws IOException {
        return Files.getOwner(Files.createFile(temp.resolve("own"))) instanceof GroupPrincipal;
    }

    /**
     * The Git repository of the project is read only if its owner is the account of the process. {@code minos.home}
     * names here the protected directory, where the witness file of that check would be created: the answer has to
     * come without it.
     */
    private CallToolResult gitActivityOnAWriteProtectedHome() throws Exception {
        Path home = temp.resolve("home");
        Path project = Files.createDirectories(temp.resolve("project"));
        try (Git git = Git.init().setDirectory(project.toFile()).call()) {
            Files.writeString(project.resolve("Greeting.java"), "class Greeting {}\n");
            git.add().addFilepattern("Greeting.java").call();
            git.commit().setMessage("add the greeting").setAuthor("Dev", "dev@example.invalid")
                    .setCommitter("Dev", "dev@example.invalid").call();
        }
        String declaredHome = System.getProperty("minos.home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            MinosMcpTools tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));
            System.setProperty("minos.home", home.toString());

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home);
                 ClosedDirectory closed = ClosedDirectory.close(home)) {
                assertThrows(IOException.class, () -> Files.createFile(home.resolve("written")),
                        "the home of this test must refuse a new file");
                Map<String, String> before = protectedHome.state();

                var result = McpToolCalls.call(tools, "minos_git_activity", Map.of("project", "fixture"));

                assertEquals(before, protectedHome.state(), "reading the Git activity must not write anything");
                return result;
            }
        } finally {
            if (declaredHome == null) System.clearProperty("minos.home");
            else System.setProperty("minos.home", declaredHome);
        }
    }

    /** On POSIX, {@link WriteProtectedTree} only closes the files: this also closes the directory to writes. */
    private record ClosedDirectory(Path directory, Set<PosixFilePermission> before) implements AutoCloseable {
        static ClosedDirectory close(Path directory) throws IOException {
            PosixFileAttributeView posix = Files.getFileAttributeView(directory, PosixFileAttributeView.class);
            if (posix == null) return new ClosedDirectory(directory, null);
            Set<PosixFilePermission> before = posix.readAttributes().permissions();
            posix.setPermissions(PosixFilePermissions.fromString("r-x------"));
            return new ClosedDirectory(directory, before);
        }

        @Override
        public void close() throws IOException {
            if (before != null) Files.setPosixFilePermissions(directory, before);
        }
    }

    /**
     * With the private diagnostic journal switched on, a failing tool still answers the opaque error, the directory
     * is left as found and the unavailability is said once: the journal is never a state of a read-only home.
     */
    @Test
    void anEnabledJournalOnAWriteProtectedHomeLeavesTheAnswersAndTheDirectoryUnchanged() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            seed(application);
            // A file where the journal directory would be: refused on every platform, as a read-only mount refuses it.
            Files.writeString(home.resolve("logs"), "not a directory");
            MinosMcpTools tools = new MinosMcpTools(
                    failingBackend(new IllegalStateException("boom")),
                    new InternalFailureReporter("mcp", home,
                            Map.of(InternalFailureJournal.ENVIRONMENT_VARIABLE, "enabled"), new Properties()));

            try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home);
                 LogCapture journal = new LogCapture(InternalFailureJournal.class)) {
                Map<String, String> before = protectedHome.state();

                for (int call = 0; call < 2; call++) {
                    var result = McpToolCalls.call(tools, "minos_index_status", Map.of("project", "fixture"));
                    McpToolCalls.assertGenericToolError(McpToolCalls.text(result));
                }

                assertEquals(1, journal.warnings().size(), journal.warnings().toString());
                assertEquals(before, protectedHome.state(), "the journal must not open, harden or create anything");
            }
        }
    }

    private static MinosMcpBackend failingBackend(Throwable failure) {
        return (MinosMcpBackend) java.lang.reflect.Proxy.newProxyInstance(
                MinosMcpBackend.class.getClassLoader(),
                new Class<?>[]{MinosMcpBackend.class},
                (proxy, method, arguments) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "toString" -> "failing-mcp-backend";
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == arguments[0];
                            default -> null;
                        };
                    }
                    throw failure;
                });
    }
}
