package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.discovery.DefaultDiscoveryPlugins;
import com.minos.discovery.ProjectDetector;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.orchestration.IndexStateStore;
import com.minos.registry.RegisteredProject;
import com.minos.testsupport.WriteProtectedTree;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_snapshot_freshness} over the real backend and stores: its answers, and what it never touches. */
class MinosMcpSnapshotFreshnessTest {

    private static final String TOOL = "minos_snapshot_freshness";
    private static final String LIMITATIONS =
            "\"limitations\":[\"FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO\"]}";

    @TempDir
    Path temp;

    private final MinosMcpReadOnlyHomeTest.CountingRuntimes runtimes = new MinosMcpReadOnlyHomeTest.CountingRuntimes();
    private final AtomicInteger discoveries = new AtomicInteger();
    private Path home;
    private Path root;
    private MinosApplication application;
    private RegisteredProject project;
    private MinosMcpTools tools;

    @BeforeEach
    void openAnIndexedProject() throws Exception {
        home = temp.resolve("home");
        root = Files.createDirectories(temp.resolve("project"));
        Files.writeString(root.resolve("App.java"), "class App {}");
        Files.writeString(root.resolve("Old.java"), "class Old {}");
        application = MinosApplication.builder(home).providerRuntimeManager(runtimes)
                .discoveryService(countingDiscovery()).build();
        project = MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "demo");
        publishSnapshot("snapshot-1");
        MinosApplicationTestAccess.fingerprintStore(application).publish(
                project.id(), "snapshot-1", new ProjectFingerprintService().capture(root));
        MinosApplicationTestAccess.fingerprintStore(application).promote(project.id(), "snapshot-1");
        tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));
    }

    @AfterEach
    void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void anUnchangedTreeIsFresh() {
        assertEquals("{\"state\":\"FRESH\",\"snapshotId\":\"snapshot-1\",\"addedCount\":0,\"modifiedCount\":0,"
                + "\"removedCount\":0,\"buildDefinitionChanged\":false,\"changedFiles\":[],\"truncated\":false,"
                + LIMITATIONS, served(Map.of()));
    }

    @Test
    void changedFilesAreCountedAndNamedWithoutTheRoot() throws Exception {
        changeThreeFiles();

        String text = served(Map.of());

        assertEquals("{\"state\":\"STALE\",\"snapshotId\":\"snapshot-1\",\"addedCount\":1,\"modifiedCount\":1,"
                + "\"removedCount\":1,\"buildDefinitionChanged\":false,"
                + "\"changedFiles\":[\"App.java\",\"Old.java\",\"src/New.java\"],\"truncated\":false,"
                + LIMITATIONS, text);
        assertFalse(text.contains(temp.getFileName().toString()), text);
    }

    @Test
    void theLimitCutsTheSampleOnly() throws Exception {
        changeThreeFiles();

        String text = served(Map.of("limit", 1));

        assertTrue(text.contains("\"modifiedCount\":1,\"removedCount\":1"), text);
        assertTrue(text.contains("\"changedFiles\":[\"App.java\"],\"truncated\":true,"), text);
        assertTrue(served(Map.of("limit", 1_000)).contains("\"truncated\":false,"));
    }

    @Test
    void aLimitOutsideItsBoundsIsAnArgumentError() {
        for (int limit : List.of(0, 1_001)) {
            CallToolResult result = call(Map.of("limit", limit));
            assertTrue(McpToolCalls.isError(result), McpToolCalls.text(result));
            assertEquals("error: MCP argument limit must be between 1 and 1000", McpToolCalls.text(result));
        }
    }

    @Test
    void theSchemaPublishesTheProjectAndTheBoundsOfTheLimit() {
        Map<String, Object> schema = tools.specifications().stream()
                .filter(specification -> TOOL.equals(specification.tool().name())).findFirst().orElseThrow()
                .tool().inputSchema();

        assertEquals(List.of("project"), schema.get("required"));
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        assertEquals(java.util.Set.of("project", "limit"), properties.keySet());
        Map<?, ?> limit = (Map<?, ?>) properties.get("limit");
        assertEquals(1, limit.get("minimum"));
        assertEquals(1000, limit.get("maximum"));
    }

    @Test
    void anUnknownStateCarriesAReasonAndNoCount() throws Exception {
        MinosApplicationTestAccess.projectRegistry(application).registerProject(
                Files.createDirectories(temp.resolve("empty")), "never-indexed");
        assertEquals(unknown("NO_ACTIVE_SNAPSHOT"),
                McpToolCalls.text(McpToolCalls.call(tools, TOOL, Map.of("project", "never-indexed"))));

        publishSnapshot("snapshot-2");
        assertEquals(unknown("NO_FINGERPRINT_BASELINE"), served(Map.of()), "the reference is the one of snapshot-1");
    }

    @Test
    void aDamagedReferenceIsDeclaredWithoutItsCause() throws Exception {
        try (var pointers = Files.walk(home)) {
            for (Path pointer : pointers.filter(path -> path.toString().contains("fingerprint")
                    && "active.pointer".equals(path.getFileName().toString())).toList()) {
                Files.writeString(pointer, "damaged");
            }
        }

        assertEquals(unknown("FINGERPRINT_BASELINE_UNREADABLE"), served(Map.of()));
    }

    /** A provider is negotiated over a discovery and then inspected: neither happens, and the comparison was done. */
    @Test
    void noProviderIsSolicitedAndTheHomeIsLeftUntouched() throws Exception {
        Files.writeString(root.resolve("App.java"), "class App { }");
        discoveries.set(0);
        runtimes.calls.set(0);
        try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
            Map<String, String> before = protectedHome.state();

            String text = served(Map.of());

            assertTrue(text.contains("\"state\":\"STALE\""), text);
            assertTrue(text.contains("\"modifiedCount\":1"), text);
            assertEquals(0, discoveries.get(), "no discovery, hence no negotiation");
            assertEquals(0, runtimes.calls.get(), "no runtime inspection");
            assertEquals(before, protectedHome.state(), "MINOS_HOME must be identical before and after");
        }
    }

    @Test
    @Timeout(60)
    void anIndexingInProgressDoesNotDelayTheAnswer() {
        try (IndexStateStore.ProjectLease ignored =
                     MinosApplicationTestAccess.indexStateStore(application).acquireProjectLease(project.id())) {
            assertTrue(served(Map.of()).startsWith("{\"state\":\"FRESH\",\"snapshotId\":\"snapshot-1\""));
        }
    }

    private void changeThreeFiles() throws IOException {
        Files.writeString(root.resolve("App.java"), "class App { }");
        Files.delete(root.resolve("Old.java"));
        Files.writeString(Files.createDirectories(root.resolve("src")).resolve("New.java"), "class New {}");
    }

    private void publishSnapshot(String snapshotId) throws IOException {
        MinosApplicationTestAccess.snapshotStore(application).publish(
                project.id(), snapshotId, List.of(), List.of(), List.of());
    }

    private String served(Map<String, Object> arguments) {
        CallToolResult result = call(arguments);
        assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private CallToolResult call(Map<String, Object> arguments) {
        Map<String, Object> all = new HashMap<>(arguments);
        all.put("project", "demo");
        return McpToolCalls.call(tools, TOOL, all);
    }

    private static String unknown(String reason) {
        return "{\"state\":\"UNKNOWN\",\"reason\":\"" + reason + "\"," + LIMITATIONS;
    }

    private ProjectDiscoveryService countingDiscovery() {
        List<ProjectDetector> detectors = new ArrayList<>(DefaultDiscoveryPlugins.projectDetectors());
        // First, so that it is reached even for a project whose root is claimed by a default detector.
        detectors.add(0, (projectRoot, directory, ignorePolicy) -> {
            discoveries.incrementAndGet();
            return false;
        });
        return new ProjectDiscoveryService(detectors, DefaultDiscoveryPlugins.buildSystemDetectors(),
                DefaultDiscoveryPlugins.sourceRootDetectors(), DefaultDiscoveryPlugins.languageDetectors());
    }
}
