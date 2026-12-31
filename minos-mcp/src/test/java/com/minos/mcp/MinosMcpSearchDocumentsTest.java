package com.minos.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_search_documents} over the real backend: what it returns, what it refuses, and what stays apart. */
class MinosMcpSearchDocumentsTest {

    private static final String TOOL = "minos_search_documents";
    private static final String REFUSED_SCOPE = "error: scope must be documentation or configuration";

    @TempDir
    Path temp;

    private Path root;
    private MinosApplication application;
    private RegisteredProject project;
    private MinosMcpTools tools;

    @BeforeEach
    void openAnIndexedProject() throws Exception {
        root = Files.createDirectories(temp.resolve("project"));
        write("src/greeting.ts", "export const greeting = 1;\n");
        write("docs/guide.md", "# Installation\nposer le marteau\n");
        write("config/app.yaml", "outil: marteau\n");
        application = MinosApplication.open(temp.resolve("home"));
        project = MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "demo");
        MinosApplicationTestAccess.snapshotStore(application).publish(
                project.id(), "snapshot-1", List.of(symbol()), List.of(), List.of());
        tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));
    }

    @AfterEach
    void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void aPageIsReturnedWithItsLinesItsHeadingAndTheLimitations() {
        assertEquals("{\"contractVersion\":\"1\",\"mode\":\"DOCUMENT_SEARCH\",\"projectId\":\"" + project.id()
                        + "\",\"scope\":\"documentation\",\"filesSearched\":1,\"secretNamedFilesSkipped\":0,"
                        + "\"unreadableFilesSkipped\":0,\"hits\":[{\"fileId\":\"docs/guide.md\",\"startLine\":1,"
                        + "\"endLine\":2,\"heading\":\"Installation\",\"content\":\"# Installation\\nposer le marteau\","
                        + "\"score\":1.0,\"truncated\":false}],"
                        + "\"limitations\":[\"SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE\","
                        + "\"DOCUMENT_SEARCH_IS_LEXICAL_ONLY\",\"SENSITIVE_VALUES_IN_ORDINARY_FILES_NOT_DETECTED\","
                        + "\"GIT_IGNORE_RULES_NOT_APPLICABLE\"]}",
                served(TOOL, Map.of("query", "marteau", "scope", "documentation")));
        String configuration = served(TOOL, Map.of("query", "marteau", "scope", "configuration", "limit", 1));
        assertTrue(configuration.contains("\"fileId\":\"config/app.yaml\""), configuration);
        assertFalse(configuration.contains("guide.md"), configuration);
    }

    @Test
    void aMissingOrUnknownScopeIsAnArgumentErrorThatNamesBoth() {
        assertEquals(REFUSED_SCOPE, refused(Map.of("query", "marteau")));
        assertEquals(REFUSED_SCOPE, refused(Map.of("query", "marteau", "scope", "all")));
        assertEquals("error: MCP argument limit must be between 1 and 100",
                refused(Map.of("query", "marteau", "scope", "documentation", "limit", 101)));
        assertEquals("error: missing required MCP argument: query", refused(Map.of("scope", "documentation")));
    }

    /** This project refuses any search that looks at its files: the scope is judged before them. */
    @Test
    void aWrongScopeIsRefusedBeforeAnyFileIsLookedAt() throws Exception {
        write(".git", "");

        assertEquals(REFUSED_SCOPE, refused(Map.of("query", "marteau")));
        assertEquals(REFUSED_SCOPE, refused(Map.of("query", "marteau", "scope", "all")));
    }

    @Test
    void theSchemaRequiresAScopeAndBoundsTheResults() throws Exception {
        JsonNode schema = new ObjectMapper().readTree(McpToolSchemas.documentSearchSchema());

        assertEquals("[\"project\",\"query\",\"scope\"]", schema.get("required").toString());
        assertEquals("[\"documentation\",\"configuration\"]", schema.at("/properties/scope/enum").toString());
        assertEquals(1, schema.at("/properties/limit/minimum").asInt());
        assertEquals(100, schema.at("/properties/limit/maximum").asInt());
        assertFalse(schema.get("additionalProperties").asBoolean());
    }

    @Test
    void noOtherSearchReturnsAPage() {
        for (String tool : List.of("minos_search_code", "minos_hybrid_search", "minos_hybrid_context")) {
            String text = served(tool, Map.of("query", "marteau"));
            assertFalse(text.contains("guide.md") || text.contains("app.yaml"), tool + " -> " + text);
        }
    }

    @Test
    void aPageFoundHereIsStillRefusedByTheSourceTool() {
        assertTrue(served(TOOL, Map.of("query", "marteau", "scope", "documentation")).contains("docs/guide.md"));

        CallToolResult result = McpToolCalls.call(tools, "minos_source",
                Map.of("project", "demo", "fileId", "docs/guide.md"));

        assertTrue(McpToolCalls.isError(result));
        assertEquals("error: no readable source of the active snapshot has this fileId", McpToolCalls.text(result));
    }

    @Test
    void nothingIsWrittenInTheHomeNorInTheProject() throws Exception {
        try (WriteProtectedTree home = WriteProtectedTree.protect(temp.resolve("home"));
             WriteProtectedTree files = WriteProtectedTree.protect(root)) {
            Map<String, String> homeBefore = home.state();
            Map<String, String> filesBefore = files.state();

            served(TOOL, Map.of("query", "marteau", "scope", "documentation"));

            assertEquals(homeBefore, home.state());
            assertEquals(filesBefore, files.state());
        }
    }

    @Test
    void aRefusedProjectGetsAFixedTextWithoutAPath() throws Exception {
        write(".git", "");

        String text = refused(Map.of("query", "marteau", "scope", "documentation"));

        assertTrue(text.matches("error: the documents of this project cannot be searched: [^(]*\\(ref [0-9a-f]{8}\\)"), text);
        assertFalse(text.contains(temp.getFileName().toString()), text);
    }

    @Test
    void anUnknownProjectIsReportedAsByTheOtherTools() {
        CallToolResult result = McpToolCalls.call(tools, TOOL,
                Map.of("project", "absent", "query", "marteau", "scope", "documentation"));

        assertTrue(McpToolCalls.text(result).contains("minos_projects"), McpToolCalls.text(result));
    }

    private String served(String tool, Map<String, Object> arguments) {
        CallToolResult result = call(tool, arguments);
        assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private String refused(Map<String, Object> arguments) {
        CallToolResult result = call(TOOL, arguments);
        assertTrue(McpToolCalls.isError(result), McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private CallToolResult call(String tool, Map<String, Object> arguments) {
        Map<String, Object> all = new HashMap<>(arguments);
        all.put("project", "demo");
        return McpToolCalls.call(tools, tool, all);
    }

    private void write(String path, String content) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private Symbol symbol() {
        return new Symbol("greeting", "key:greeting", SymbolIdentityQuality.STRUCTURAL_FALLBACK,
                project.id().toString(), null, "src/greeting.ts", null, SymbolKind.CLASS, "Greeting",
                "example.Greeting", null, "typescript", null, ResolutionStatus.RESOLVED,
                new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER), false, false, Set.of());
    }
}
