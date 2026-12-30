package com.minos.app;

import com.minos.cli.McpToolSelection;
import com.minos.io.PrivateLocalStorage;
import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpBackendRouterTest {

    private static final String CONTAINER_ID = "0123456789abcdef".repeat(4);

    @Test
    void preM29HomeMigratesOnceToExplicitNativeConfiguration(@TempDir Path home) throws Exception {
        McpBackendConfigurationStore store = new McpBackendConfigurationStore(home);

        McpBackendConfiguration first = store.loadOrMigrate();
        McpBackendConfiguration second = store.loadOrMigrate();

        assertEquals(McpBackend.NATIVE, first.backend());
        assertEquals(first, second);
        assertTrue(Files.isRegularFile(store.file()));
        assertEquals(PrivateLocalStorage.Privacy.ENFORCED, PrivateLocalStorage.privacyOf(home));
        assertEquals(PrivateLocalStorage.Privacy.ENFORCED, PrivateLocalStorage.privacyOf(store.file().getParent()));
        assertEquals(PrivateLocalStorage.Privacy.ENFORCED, PrivateLocalStorage.privacyOf(store.file()));
        String persisted = Files.readString(store.file());
        assertTrue(persisted.contains("backend=native"));
        assertTrue(persisted.contains("formatVersion=1"));
    }

    @Test
    void invalidOrUnknownConfigurationFailsClosed(@TempDir Path home) throws Exception {
        McpBackendConfigurationStore store = new McpBackendConfigurationStore(home);
        store.save(McpBackendConfiguration.nativeDefault());
        Files.writeString(store.file(), String.join("\n",
                "formatVersion=1",
                "backend=cloud",
                "docker.containerName=minos-mcp-prod",
                "docker.probeTimeoutMillis=10000"));

        IOException failure = assertThrows(IOException.class, store::loadOrMigrate);
        assertTrue(failure.getMessage().contains("unsupported MCP backend"));

        Files.writeString(store.file(), String.join("\n",
                "formatVersion=1",
                "backend=native",
                "docker.containerName=minos-mcp-prod",
                "docker.probeTimeoutMillis=10000",
                "unexpected=true"));
        IOException unknownKey = assertThrows(IOException.class, store::loadOrMigrate);
        assertTrue(unknownKey.getMessage().contains("unknown MCP backend configuration property"));
    }

    @Test
    void homeValidationHappensBeforeConfigurationOrDockerSideEffects(@TempDir Path home) {
        AtomicBoolean nativeCalled = new AtomicBoolean(false);
        FakeProcessExecutor processes = new FakeProcessExecutor();
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> nativeCalled.set(true),
                new DockerMcpTransport(processes),
                ignored -> { throw new IOException("MINOS home rejected"); });

        IOException failure = assertThrows(IOException.class, () -> router.run(home, McpToolSelection.ALL));

        assertEquals("MINOS home rejected", failure.getMessage());
        assertFalse(nativeCalled.get());
        assertTrue(processes.probeCommands.isEmpty());
        assertTrue(processes.attachCommands.isEmpty());
        assertFalse(Files.exists(home.resolve(McpBackendConfigurationStore.RUNTIME_DIRECTORY)),
                "configuration migration must not run before home validation");
    }

    @Test
    void symlinkedHomeIsRejectedBeforeNativeOrDockerExecution(@TempDir Path root) throws Exception {
        Path realHome = root.resolve("real-home");
        new McpBackendConfigurationStore(realHome).save(dockerConfiguration());
        Path linkedHome = root.resolve("linked-home");
        TestSymbolicLinks.createOrSkip(linkedHome, realHome.toAbsolutePath());

        AtomicBoolean nativeCalled = new AtomicBoolean(false);
        FakeProcessExecutor processes = new FakeProcessExecutor();
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> nativeCalled.set(true), new DockerMcpTransport(processes));

        assertThrows(IOException.class, () -> router.run(linkedHome, McpToolSelection.ALL));
        assertFalse(nativeCalled.get());
        assertTrue(processes.probeCommands.isEmpty());
        assertTrue(processes.attachCommands.isEmpty());
    }

    @Test
    void symlinkedBackendConfigurationIsRejectedBeforeDockerExecution(@TempDir Path root) throws Exception {
        Path home = root.resolve("home");
        McpBackendConfigurationStore store = new McpBackendConfigurationStore(home);
        store.save(McpBackendConfiguration.nativeDefault());
        Path outside = root.resolve("outside-backend.properties");
        Files.writeString(outside, String.join("\n",
                "formatVersion=1",
                "backend=docker",
                "docker.containerName=minos-mcp-prod",
                "docker.probeTimeoutMillis=10000"));
        Files.delete(store.file());
        TestSymbolicLinks.createOrSkip(store.file(), outside.toAbsolutePath());

        FakeProcessExecutor processes = new FakeProcessExecutor();
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> { throw new AssertionError("native must not run"); },
                new DockerMcpTransport(processes));

        assertThrows(IOException.class, () -> router.run(home, McpToolSelection.ALL));
        assertTrue(processes.probeCommands.isEmpty());
        assertTrue(processes.attachCommands.isEmpty());
    }

    @Test
    void dockerUnavailableNeverFallsBackToNative(@TempDir Path home) throws Exception {
        new McpBackendConfigurationStore(home).save(dockerConfiguration());
        AtomicBoolean nativeCalled = new AtomicBoolean(false);
        FakeProcessExecutor processes = new FakeProcessExecutor();
        processes.probes.add(new DockerMcpTransport.ProcessResult(1, "daemon unavailable"));
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> nativeCalled.set(true), new DockerMcpTransport(processes));

        IOException failure = assertThrows(IOException.class, () -> router.run(home, McpToolSelection.ALL));

        assertTrue(failure.getMessage().contains("Docker daemon is unavailable"));
        assertFalse(nativeCalled.get(), "Docker failure must never execute native MCP");
        assertEquals(0, processes.attachCommands.size());
    }

    @Test
    void dockerBackendProbesDaemonAndContainerThenAttachesStdio(@TempDir Path home) throws Exception {
        new McpBackendConfigurationStore(home).save(dockerConfiguration());
        FakeProcessExecutor processes = new FakeProcessExecutor();
        processes.probes.add(new DockerMcpTransport.ProcessResult(0, "28.0.1"));
        processes.probes.add(new DockerMcpTransport.ProcessResult(0, "true"));
        processes.attachExitCode = 0;
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> { throw new AssertionError("native must not run"); }, new DockerMcpTransport(processes));

        assertEquals(0, router.run(home, McpToolSelection.ALL));
        assertEquals(List.of("docker", "version", "--format", "{{.Server.Version}}"),
                processes.probeCommands.get(0));
        assertEquals(List.of("docker", "inspect", "--format", "{{.State.Running}}", "minos-mcp-prod"),
                processes.probeCommands.get(1));
        assertEquals(List.of("docker", "exec", "-i", "minos-mcp-prod",
                "java", "-cp", "/opt/minos/minos.jar", "com.minos.mcp.MinosMcpServer"),
                processes.attachCommands.get(0));
    }

    @Test
    void theReducedCatalogueIsHandedToAContainerThatDeclaresIt(@TempDir Path home) throws Exception {
        for (String declared : List.of("all,core", "core", " all , core ")) {
            FakeProcessExecutor processes = runningContainer(CONTAINER_ID + " " + declared);

            assertEquals(0, dockerRouter(home, processes).run(home, McpToolSelection.CORE));

            assertEquals(3, processes.probeCommands.size());
            assertEquals(List.of("docker", "inspect", "--format",
                    "{{.Id}} {{index .Config.Labels `io.minos.mcp.tools`}}", "minos-mcp-prod"),
                    processes.probeCommands.get(2));
            assertEquals(List.of(List.of("docker", "exec", "-i", CONTAINER_ID, "java", "-cp",
                    "/opt/minos/minos.jar", "com.minos.mcp.MinosMcpServer", "--tools", "core")), processes.attachCommands);
        }
    }

    @Test
    void aContainerThatDoesNotDeclareTheReducedCatalogueIsRefusedAndNoSessionOpens(@TempDir Path home) throws Exception {
        for (String declared : List.of("", " ", " all", " <no value>", " score", " all,core-extended")) {
            FakeProcessExecutor processes = runningContainer(CONTAINER_ID + declared);

            IOException refused = assertThrows(IOException.class,
                    () -> dockerRouter(home, processes).run(home, McpToolSelection.CORE), declared);

            assertEquals("container minos-mcp-prod cannot expose the reduced tool list of --tools core:"
                    + " recreate the container from a current MINOS image", refused.getMessage());
            assertEquals(List.of(), processes.attachCommands, "no session after a refusal");
        }
        FakeProcessExecutor unreadable = runningContainer("");
        unreadable.probes.removeLast();
        unreadable.probes.add(new DockerMcpTransport.ProcessResult(1, CONTAINER_ID + " all,core"));
        assertThrows(IOException.class, () -> dockerRouter(home, unreadable).run(home, McpToolSelection.CORE));
        assertEquals(List.of(), unreadable.attachCommands);
    }

    /** The probe also carries what docker writes on its error stream: only one line of the expected form is read. */
    @Test
    void anAnswerThatIsNotOneIdentifierAndItsLabelIsRefused(@TempDir Path home) throws Exception {
        for (String answer : List.of("all,core", " all,core", "minos-mcp-prod all,core",
                CONTAINER_ID.substring(1) + " all,core", CONTAINER_ID + "0 all,core",
                "g" + CONTAINER_ID.substring(1) + " all,core", CONTAINER_ID + "\tall,core",
                "WARNING: all,core,\n" + CONTAINER_ID + " all", CONTAINER_ID + " all\nWARNING: x,core",
                "WARNING: x\n" + CONTAINER_ID + " all,core", CONTAINER_ID + " all,core\r\nWARNING: x",
                CONTAINER_ID + " all,core\n" + CONTAINER_ID + " all,core")) {
            FakeProcessExecutor processes = runningContainer(answer);

            assertThrows(IOException.class, () -> dockerRouter(home, processes).run(home, McpToolSelection.CORE), answer);

            assertEquals(List.of(), processes.attachCommands, answer);
        }
    }

    /** The label is not even read: a container without it answers as before. */
    @Test
    void theCompleteCatalogueAsksNothingMoreOfAContainer(@TempDir Path home) throws Exception {
        FakeProcessExecutor processes = runningContainer("");
        processes.probes.removeLast();

        assertEquals(0, dockerRouter(home, processes).run(home, McpToolSelection.ALL));

        assertEquals(2, processes.probeCommands.size());
        assertEquals(List.of(List.of("docker", "exec", "-i", "minos-mcp-prod", "java", "-cp",
                "/opt/minos/minos.jar", "com.minos.mcp.MinosMcpServer")), processes.attachCommands);
    }

    private static FakeProcessExecutor runningContainer(String identifierAndLabel) {
        FakeProcessExecutor processes = new FakeProcessExecutor();
        processes.probes.add(new DockerMcpTransport.ProcessResult(0, "28.0.1"));
        processes.probes.add(new DockerMcpTransport.ProcessResult(0, "true"));
        processes.probes.add(new DockerMcpTransport.ProcessResult(0, identifierAndLabel));
        return processes;
    }

    private static McpBackendRouter dockerRouter(Path home, FakeProcessExecutor processes) throws IOException {
        new McpBackendConfigurationStore(home).save(dockerConfiguration());
        return new McpBackendRouter(
                (ignored, tools) -> { throw new AssertionError("native must not run"); }, new DockerMcpTransport(processes));
    }

    @Test
    void nativeBackendRunsOnlyNativeMcp(@TempDir Path home) throws Exception {
        new McpBackendConfigurationStore(home).save(McpBackendConfiguration.nativeDefault());
        AtomicBoolean nativeCalled = new AtomicBoolean(false);
        FakeProcessExecutor processes = new FakeProcessExecutor();
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> nativeCalled.set(true), new DockerMcpTransport(processes));

        assertEquals(0, router.run(home, McpToolSelection.ALL));
        assertTrue(nativeCalled.get());
        assertTrue(processes.probeCommands.isEmpty());
        assertTrue(processes.attachCommands.isEmpty());
    }

    @Test
    void nativeBackendPropagatesCheckedMcpFailure(@TempDir Path home) throws Exception {
        new McpBackendConfigurationStore(home).save(McpBackendConfiguration.nativeDefault());
        FakeProcessExecutor processes = new FakeProcessExecutor();
        McpBackendRouter router = new McpBackendRouter(
                (ignored, tools) -> { throw new Exception("native MCP failed"); }, new DockerMcpTransport(processes));

        Exception failure = assertThrows(Exception.class, () -> router.run(home, McpToolSelection.ALL));

        assertEquals("native MCP failed", failure.getMessage());
        assertTrue(processes.probeCommands.isEmpty());
        assertTrue(processes.attachCommands.isEmpty());
    }

    private static McpBackendConfiguration dockerConfiguration() {
        return new McpBackendConfiguration(
                McpBackendConfiguration.CURRENT_FORMAT_VERSION,
                McpBackend.DOCKER,
                "minos-mcp-prod",
                Duration.ofSeconds(10));
    }

    private static final class FakeProcessExecutor implements DockerMcpTransport.ProcessExecutor {
        private final Deque<DockerMcpTransport.ProcessResult> probes = new ArrayDeque<>();
        private final List<List<String>> probeCommands = new ArrayList<>();
        private final List<List<String>> attachCommands = new ArrayList<>();
        private int attachExitCode;

        @Override
        public DockerMcpTransport.ProcessResult probe(List<String> command, Duration timeout) {
            probeCommands.add(List.copyOf(command));
            if (probes.isEmpty()) throw new AssertionError("unexpected Docker probe: " + command);
            return probes.removeFirst();
        }

        @Override
        public int attach(List<String> command) {
            attachCommands.add(List.copyOf(command));
            return attachExitCode;
        }
    }
}
