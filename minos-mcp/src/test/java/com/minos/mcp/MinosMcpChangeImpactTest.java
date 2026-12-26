package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.registry.RegisteredProject;
import com.minos.testsupport.WriteProtectedTree;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_change_impact} over the real backend and stores: its answers, its refusals and what it never touches. */
class MinosMcpChangeImpactTest {

    private static final String TOOL = "minos_change_impact";
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);

    @TempDir
    Path temp;

    private Path home;
    private Path root;
    private MinosApplication application;
    private RegisteredProject project;
    private MinosMcpTools tools;

    @BeforeEach
    void openAnIndexedProject() throws Exception {
        home = temp.resolve("home");
        root = Files.createDirectories(temp.resolve("project"));
        Files.writeString(root.resolve("greeting.ts"), "class GreetingService {}");
        Files.writeString(root.resolve("app.ts"), "class App {}");
        application = MinosApplication.open(home);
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
    void theGivenFilesAreAnalyzed() {
        String text = served(Map.of("files", List.of("greeting.ts", "../ailleurs/x.ts")));

        assertTrue(text.startsWith("{\"projectId\":\"" + project.id() + "\",\"snapshotId\":\"snapshot-1\","
                + "\"nature\":\"DERIVED\",\"source\":\"FILES_GIVEN\","
                + "\"changedFiles\":[\"../ailleurs/x.ts\",\"greeting.ts\"],"
                + "\"filesWithoutSymbols\":[\"../ailleurs/x.ts\"],\"rootSymbolCount\":1,"
                + "\"impacted\":[{\"symbol\":{\"id\":\"App\","), text);
        assertTrue(text.contains("ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED"), text);
        assertFalse(text.contains(temp.getFileName().toString()), text);
    }

    @Test
    void withoutFilesTheChangesSinceTheIndexAreAnalyzed() throws Exception {
        assertTrue(served(Map.of()).contains("\"source\":\"CHANGED_SINCE_INDEX\",\"changedFiles\":[],"
                + "\"filesWithoutSymbols\":[],\"rootSymbolCount\":0,\"impacted\":[],"));
        Files.writeString(root.resolve("greeting.ts"), "class GreetingService { }");

        // Another server: the first one reuses its read of the tree for a few seconds.
        try (MinosApplication other = MinosApplication.open(home)) {
            tools = new MinosMcpTools(new MinosApplicationMcpBackend(other));
            String text = served(Map.of());
            assertTrue(text.contains("\"source\":\"CHANGED_SINCE_INDEX\",\"changedFiles\":[\"greeting.ts\"],"
                    + "\"filesWithoutSymbols\":[],\"rootSymbolCount\":1,"), text);
            assertTrue(text.contains("FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO"), text);
        }
    }

    @Test
    void withoutAReferenceTheClientIsAskedForTheFiles() throws Exception {
        publishSnapshot("snapshot-2");

        CallToolResult result = call(Map.of());

        assertTrue(McpToolCalls.isError(result));
        assertEquals("error: the files changed since the index cannot be determined: NO_FINGERPRINT_BASELINE; "
                + "name the changed files in the files argument", McpToolCalls.text(result));
        assertTrue(served(Map.of("files", List.of("greeting.ts"))).contains("\"rootSymbolCount\":1"));
    }

    @Test
    void aListOutsideItsBoundsIsAnArgumentError() {
        List<String> tooMany = Collections.nCopies(501, "a.ts");
        assertFalse(McpToolCalls.isError(call(Map.of("files", tooMany.subList(0, 500)))));
        assertRefused("MCP argument files must hold between 1 and 500 elements", tooMany);
        assertRefused("MCP argument files must hold between 1 and 500 elements", List.of());
        assertRefused("MCP argument files must be an array of non-blank strings", "greeting.ts");
        assertRefused("MCP argument files must be an array of non-blank strings", List.of(" "));
        assertRefused("MCP argument files must be an array of non-blank strings", List.of(3));
        assertRefused("MCP argument files exceeds UTF-8 byte limit: 2048", List.of("é".repeat(1_025)));
        assertFalse(McpToolCalls.isError(call(Map.of("files", List.of("é".repeat(1_024))))));
    }

    @Test
    void theOtherBoundsAreThoseOfTheImpactOfASymbol() {
        for (Map<String, Object> outside : List.<Map<String, Object>>of(
                Map.of("depth", 0), Map.of("depth", 33), Map.of("limit", 0), Map.of("limit", 10_001))) {
            assertTrue(McpToolCalls.isError(call(outside)), outside.toString());
        }
    }

    @Test
    void theSchemaPublishesTheBounds() {
        Map<String, Object> schema = tools.specifications().stream()
                .filter(specification -> TOOL.equals(specification.tool().name())).findFirst().orElseThrow()
                .tool().inputSchema();

        assertEquals(List.of("project"), schema.get("required"));
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        assertEquals(Set.of("project", "files", "depth", "limit"), properties.keySet());
        Map<?, ?> files = (Map<?, ?>) properties.get("files");
        assertEquals("array", files.get("type"));
        assertEquals(1, files.get("minItems"));
        assertEquals(500, files.get("maxItems"));
        Map<?, ?> item = (Map<?, ?>) files.get("items");
        assertEquals("string", item.get("type"));
        assertEquals(2048, item.get("maxLength"));
    }

    @Test
    void theHomeIsLeftUntouched() throws Exception {
        try (WriteProtectedTree protectedHome = WriteProtectedTree.protect(home)) {
            Map<String, String> before = protectedHome.state();

            served(Map.of("files", List.of("greeting.ts")));
            served(Map.of());

            assertEquals(before, protectedHome.state(), "MINOS_HOME must be identical before and after");
        }
    }

    private void assertRefused(String message, Object files) {
        CallToolResult result = call(Map.of("files", files));
        assertTrue(McpToolCalls.isError(result), McpToolCalls.text(result));
        assertEquals("error: " + message, McpToolCalls.text(result));
    }

    private void publishSnapshot(String snapshotId) throws IOException {
        List<Symbol> symbols = new ArrayList<>(List.of(symbol("GreetingService", "greeting.ts"), symbol("App", "app.ts")));
        MinosApplicationTestAccess.snapshotStore(application).publish(project.id(), snapshotId, symbols, List.of(),
                List.of(new Relationship("app-calls-greeting", project.id().toString(), ref("App"),
                        ref("GreetingService"), null, RelationshipKind.CALLS, null, ResolutionStatus.RESOLVED,
                        InformationNature.FACTUAL, null, ORIGIN, List.of())));
    }

    private Symbol symbol(String id, String fileId) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, project.id().toString(), null,
                fileId, null, SymbolKind.CLASS, id, id, null, "typescript", null, ResolutionStatus.RESOLVED, ORIGIN,
                false, false, Set.of());
    }

    private static CodeEntityRef ref(String symbolId) {
        return new CodeEntityRef(CodeEntityType.SYMBOL, symbolId);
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
}
