package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.registry.RegisteredProject;
import com.minos.testsupport.LogCapture;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_source} over the real backend and a real snapshot: what it returns, and that a refusal says nothing. */
class MinosMcpSourceTest {

    private static final String TOOL = "minos_source";
    private static final String INDEXED = "src/greeting.ts";
    private static final String REFUSAL = "error: no readable source of the active snapshot has this fileId";
    private static final String UNINDEXED_CONTENT = "DB_LOGIN=sentinel-not-indexed";

    @TempDir
    static Path temp;

    private static Path root;
    private static MinosApplication application;
    private static MinosMcpTools tools;

    @BeforeAll
    static void openAnIndexedProject() throws Exception {
        root = Files.createDirectories(temp.resolve("project"));
        Files.createDirectories(root.resolve("src"));
        Files.writeString(root.resolve(".env"), UNINDEXED_CONTENT);
        application = MinosApplication.open(temp.resolve("home"));
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "demo");
        MinosApplicationTestAccess.projectRegistry(application).registerProject(
                Files.createDirectories(temp.resolve("empty")), "never-indexed");
        MinosApplicationTestAccess.snapshotStore(application).publish(
                project.id(), "snapshot-1", List.of(symbol(project)), List.of(), List.of());
        tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));
    }

    @BeforeEach
    void restoreTheIndexedFile() throws Exception {
        Files.writeString(root.resolve(INDEXED), lines(1, 14) + "\n");
    }

    @AfterAll
    static void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void aRequestedRangeIsRenderedWithItsSnapshotAndItsProvenance() {
        assertEquals("{\"source\":{\"fileId\":\"src/greeting.ts\",\"startLine\":3,\"endLine\":4,\"fullFile\":false,"
                        + "\"truncated\":false,\"estimatedTokens\":4,\"totalFileLines\":14,\"totalFileTokens\":26,"
                        + "\"content\":\"line 3\\nline 4\"},\"snapshotId\":\"snapshot-1\","
                        + "\"limitations\":[\"SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE\"]}",
                served(Map.of("fileId", INDEXED, "startLine", 3, "endLine", 4)));
    }

    @Test
    void withoutARangeTheWholeFileIsReturned() {
        String text = served(Map.of("fileId", INDEXED));

        assertTrue(text.contains("\"startLine\":1,\"endLine\":14,\"fullFile\":true,\"truncated\":false"), text);
        assertTrue(text.contains("line 14\"}"), text);
    }

    @Test
    void theDefaultBudgetAndTheAcceptedBoundsApply() throws Exception {
        Files.writeString(root.resolve(INDEXED), "x".repeat(200_000));

        String cut = "\"startLine\":1,\"endLine\":1,\"fullFile\":false,\"truncated\":true,\"estimatedTokens\":";
        assertTrue(served(Map.of("fileId", INDEXED)).contains(cut + "4000,"));
        for (int budget : List.of(256, 32_768)) {
            assertTrue(served(Map.of("fileId", INDEXED, "maxTokens", budget))
                    .contains(cut + budget + ","), "budget " + budget);
        }
    }

    @Test
    void aBudgetOutsideItsBoundsIsAnArgumentError() {
        for (int budget : List.of(255, 32_769)) {
            assertEquals("error: MCP argument maxTokens must be between 256 and 32768",
                    refused("demo", Map.of("fileId", INDEXED, "maxTokens", budget)));
        }
    }

    @Test
    void anInvalidRangeIsAnArgumentErrorThatNamesTheBound() {
        assertEquals("error: endLine must not be before startLine",
                refused("demo", Map.of("fileId", INDEXED, "startLine", 9, "endLine", 3)));
        assertEquals("error: startLine is after the last line of the file: 14",
                refused("demo", Map.of("fileId", INDEXED, "startLine", 15)));
        assertEquals("error: MCP argument startLine must be between 1 and 2147483647",
                refused("demo", Map.of("fileId", INDEXED, "startLine", 0)));
        assertEquals("error: MCP argument endLine must be between 1 and 2147483647",
                refused("demo", Map.of("fileId", INDEXED, "endLine", 0)));
    }

    /** Present, absent, escaping, absolute, or without a snapshot: one text, and no trace that would tell them apart. */
    @Test
    void everyFileThatIsNotServedGetsTheSameAnswer() {
        try (LogCapture log = new LogCapture(MinosMcpTools.class)) {
            for (String fileId : List.of(".env", "src/absent.ts", "../outside/secret.txt",
                    root.resolve(".env").toString(), "C:\\Users\\operator\\secret.txt", "/home/operator/.env",
                    "./" + INDEXED, "SRC/GREETING.TS", INDEXED + "::$DATA")) {
                assertEquals(REFUSAL, refused("demo", Map.of("fileId", fileId)), fileId);
            }
            assertEquals(REFUSAL, refused("never-indexed", Map.of("fileId", INDEXED)));
            assertEquals(List.of(), log.warnings());
        }
    }

    @Test
    void aFileIdBeyondItsByteBoundIsRefusedWithoutItsValue() {
        assertEquals("error: MCP argument fileId exceeds UTF-8 byte limit: 2048",
                refused("demo", Map.of("fileId", "f".repeat(2049))));
        assertEquals("error: missing required MCP argument: fileId", refused("demo", Map.of()));
    }

    @Test
    void theContentOfAFileIsEscapedAsAJsonString() throws Exception {
        Files.writeString(root.resolve(INDEXED), "\"},\"snapshotId\":\"forged\u001b[2J");

        assertTrue(served(Map.of("fileId", INDEXED))
                .contains("\"content\":\"\\\"},\\\"snapshotId\\\":\\\"forged\\u001b[2J\"}"));
    }

    private String served(Map<String, Object> arguments) {
        CallToolResult result = call("demo", arguments);
        assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private String refused(String project, Map<String, Object> arguments) {
        CallToolResult result = call(project, arguments);
        assertTrue(McpToolCalls.isError(result), McpToolCalls.text(result));
        assertFalse(McpToolCalls.text(result).contains("sentinel"), McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private CallToolResult call(String project, Map<String, Object> arguments) {
        Map<String, Object> all = new HashMap<>(arguments);
        all.put("project", project);
        return McpToolCalls.call(tools, TOOL, all);
    }

    private static String lines(int first, int last) {
        return IntStream.rangeClosed(first, last).mapToObj(line -> "line " + line).collect(Collectors.joining("\n"));
    }

    private static Symbol symbol(RegisteredProject project) {
        return new Symbol("greeting", "key:greeting", SymbolIdentityQuality.STRUCTURAL_FALLBACK,
                project.id().toString(), null, INDEXED, null, SymbolKind.CLASS, "Greeting", "example.Greeting", null,
                "typescript", null, ResolutionStatus.RESOLVED,
                new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER), false, false, Set.of());
    }
}
