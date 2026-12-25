package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.discovery.DefaultDiscoveryPlugins;
import com.minos.discovery.ProjectDetector;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.testsupport.LogCapture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code minos_projects} lists the registered projects for a client that knows none: no absolute path, no walk of a
 * repository, a damaged entry isolated in its row, and a fixed bound.
 */
class MinosMcpProjectsTest {

    private static final String TOOL = "minos_projects";
    private static final Instant AT = Instant.parse("2026-12-25T08:00:00Z");

    @TempDir
    Path temp;

    @Test
    void twoRegisteredProjectsAreListedInIdentifierOrderWithTheNameOfTheirRootOnly() throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            RegisteredProject demo = register(application, "demo");
            RegisteredProject empty = register(application, "vide");
            MinosApplicationTestAccess.snapshotStore(application)
                    .publish(demo.id(), "snapshot-demo", List.of(), List.of(), List.of());

            String text = list(application);

            String demoRow = "{\"id\":\"" + demo.id() + "\",\"name\":\"demo\",\"rootPath\":\"demo\","
                    + "\"rootAvailable\":true,\"indexState\":\"READY\",\"activeSnapshotId\":\"snapshot-demo\"}";
            String emptyRow = "{\"id\":\"" + empty.id() + "\",\"name\":\"vide\",\"rootPath\":\"vide\","
                    + "\"rootAvailable\":true,\"indexState\":\"NEVER_INDEXED\",\"activeSnapshotId\":null}";
            boolean demoFirst = demo.id().toString().compareTo(empty.id().toString()) < 0;
            // The whole answer: a healthy registry has neither "degradedCount" nor "degraded", nor "total".
            assertEquals("{\"count\":2,\"projects\":[" + (demoFirst ? demoRow + "," + emptyRow : emptyRow + "," + demoRow)
                    + "],\"truncated\":false}", text);
            assertNoPath(text);
        }
    }

    @Test
    void anEmptyRegistryIsAnEmptyListNotAnError() throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            assertEquals("{\"count\":0,\"projects\":[],\"truncated\":false}", list(application));
        }
    }

    @Test
    void aProjectWhoseRootIsGoneIsListedAsUnavailable() throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            RegisteredProject gone = register(application, "gone");
            Files.delete(temp.resolve("gone"));

            String text = list(application);

            assertTrue(text.contains("\"id\":\"" + gone.id() + "\""), text);
            assertTrue(text.contains("\"rootPath\":\"gone\",\"rootAvailable\":false"), text);
            assertNoPath(text);
        }
    }

    @Test
    void aProjectWhoseDiscoveryWouldFailIsListedWithItsIndexStateAndNoStructure() throws Exception {
        AtomicInteger discoveries = new AtomicInteger();
        try (MinosApplication application = MinosApplication.builder(temp.resolve("home"))
                .discoveryService(failingDiscovery(discoveries)).build()) {
            register(application, "locked");
            MinosMcpTools tools = tools(application);

            String text = list(application);

            assertTrue(text.contains("\"name\":\"locked\""), text);
            assertTrue(text.contains("\"indexState\":\"NEVER_INDEXED\""), text);
            assertFalse(text.contains("languages") || text.contains("buildSystems") || text.contains("moduleCount"), text);
            assertEquals(0, discoveries.get(), "the list must not walk a repository");
            // The counter is live: the tool that does discover the repository reaches it.
            McpToolCalls.call(tools, "minos_project_structure", Map.of("project", "locked"));
            assertTrue(discoveries.get() > 0);
        }
    }

    @Test
    void aTruncatedEntryIsAnUnreadableRowBesideTheHealthyProject() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home)) {
            RegisteredProject healthy = register(application, "healthy");
            RegisteredProject damaged = register(application, "damaged");
            Path entry = home.resolve("registry").resolve("projects").resolve(damaged.id() + ".properties");
            Files.writeString(entry, "", StandardCharsets.UTF_8);

            String text = list(application);

            assertTrue(text.startsWith("{\"count\":2,"), text);
            assertTrue(text.contains("{\"id\":\"" + healthy.id() + "\",\"name\":\"healthy\",\"rootPath\":\"healthy\","
                    + "\"rootAvailable\":true,\"indexState\":\"NEVER_INDEXED\",\"activeSnapshotId\":null}"), text);
            assertEquals(1, occurrences(text, "\"indexState\":\"UNREADABLE\""), text);
            assertTrue(text.contains("\"degradedCount\":1,\"degraded\":[{\"entry\":\"" + damaged.id()), text);
            assertNoPath(text);
        }
    }

    @Test
    void aRegistryThatCannotBeListedIsAnErrorThatNamesItWithoutAPath() throws Exception {
        Path home = temp.resolve("home");
        try (MinosApplication application = MinosApplication.open(home);
             LogCapture log = new LogCapture(MinosMcpTools.class)) {
            Path projects = Files.createDirectories(home.resolve("registry").resolve("projects"));
            Files.delete(projects);
            Files.writeString(projects, "not a directory", StandardCharsets.UTF_8);

            var result = McpToolCalls.call(tools(application), TOOL, Map.of());

            String text = McpToolCalls.text(result);
            assertTrue(McpToolCalls.isError(result), text);
            assertTrue(text.matches("error: the MINOS project registry is unreadable \\(ref [0-9a-f]{8}\\)"), text);
            assertNoPath(text);
            // The operator finds the same reference in the log.
            String reference = text.substring(text.indexOf("(ref ") + 5, text.length() - 1);
            assertTrue(log.warnings().toString().contains(reference), log.warnings().toString());
        }
    }

    @Test
    void aThousandProjectsAreAllListed() throws Exception {
        String text = listOf(1000);

        assertTrue(text.startsWith("{\"count\":1000,"), text.substring(0, 40));
        assertEquals(1000, occurrences(text, "\"id\":"));
        assertTrue(text.endsWith("],\"truncated\":false}"), text.substring(text.length() - 60));
    }

    @Test
    void theProjectBeyondAThousandIsCountedAndTheFirstIdentifiersAreKept() throws Exception {
        String text = listOf(1001);

        assertTrue(text.startsWith("{\"count\":1000,"), text.substring(0, 40));
        assertEquals(1000, occurrences(text, "\"id\":"));
        assertTrue(text.contains("\"id\":\"" + new UUID(0, 1) + "\""));
        assertFalse(text.contains("\"id\":\"" + new UUID(0, 1001) + "\""), "the last identifier is the one left out");
        assertTrue(text.endsWith("],\"truncated\":true,\"total\":1001}"), text.substring(text.length() - 60));
    }

    @Test
    void anArgumentIsRefused() throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            register(application, "demo");

            var result = McpToolCalls.call(tools(application), TOOL, Map.of("limit", 5));

            assertTrue(McpToolCalls.isError(result));
            assertEquals("error: unknown MCP argument: limit", McpToolCalls.text(result));
        }
    }

    private String listOf(int count) throws Exception {
        Path root = Files.createDirectories(temp.resolve("shared"));
        List<RegisteredProject> projects = new ArrayList<>();
        // Highest identifier first: the order of the answer is the tool's, not the registry's.
        for (int index = count; index >= 1; index--) {
            projects.add(new RegisteredProject(new UUID(0, index), root, "p" + index, Optional.empty(), AT, AT));
        }
        ProjectRegistry registry = (ProjectRegistry) Proxy.newProxyInstance(ProjectRegistry.class.getClassLoader(),
                new Class<?>[]{ProjectRegistry.class}, (proxy, method, arguments) -> {
                    if ("inventory".equals(method.getName())) return new ProjectRegistry.Inventory(projects, List.of());
                    throw new UnsupportedOperationException(method.getName());
                });
        try (MinosApplication application = MinosApplication.builder(temp.resolve("home"))
                .projectRegistry(registry).build()) {
            return list(application);
        }
    }

    private RegisteredProject register(MinosApplication application, String name) throws IOException {
        return MinosApplicationTestAccess.projectRegistry(application)
                .registerProject(Files.createDirectories(temp.resolve(name)), name);
    }

    private static MinosMcpTools tools(MinosApplication application) {
        return new MinosMcpTools(new MinosApplicationMcpBackend(application));
    }

    private static String list(MinosApplication application) {
        var result = McpToolCalls.call(tools(application), TOOL, Map.of());
        String text = McpToolCalls.text(result);
        assertFalse(McpToolCalls.isError(result), text);
        return text;
    }

    private void assertNoPath(String text) {
        assertFalse(text.contains(temp.getFileName().toString()), text);
        assertFalse(text.contains(".properties\\") || text.contains("registry/projects"), text);
    }

    private static int occurrences(String text, String literal) {
        return (int) Pattern.compile(literal, Pattern.LITERAL).matcher(text).results().count();
    }

    /** A discovery that fails like a file walk over an unreadable directory, counting its calls. */
    private static ProjectDiscoveryService failingDiscovery(AtomicInteger calls) {
        List<ProjectDetector> detectors = new ArrayList<>(DefaultDiscoveryPlugins.projectDetectors());
        detectors.addFirst((projectRoot, directory, ignorePolicy) -> {
            calls.incrementAndGet();
            throw new UncheckedIOException(new AccessDeniedException("locked"));
        });
        return new ProjectDiscoveryService(detectors, DefaultDiscoveryPlugins.buildSystemDetectors(),
                DefaultDiscoveryPlugins.sourceRootDetectors(), DefaultDiscoveryPlugins.languageDetectors());
    }
}
