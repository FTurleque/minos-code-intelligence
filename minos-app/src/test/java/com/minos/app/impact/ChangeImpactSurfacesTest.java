package com.minos.app.impact;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.cli.MinosLauncher;
import com.minos.mcp.MinosMcpTools;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The impact of changed files on a real SCIP index, through the command line and the MCP tool. */
class ChangeImpactSurfacesTest {

    private static final Path FIXTURE = Path.of("fixtures", "typescript", "typescript-modules");
    private static final String CONTRACT = "packages/api/src/greeting-contract.ts";
    private static final String SERVICE = "packages/app/src/greeting-service.ts";

    @TempDir
    Path home;

    @BeforeEach
    void importTheIndexOfTheFixture() throws Exception {
        assertEquals(0, cli("project", "add", FIXTURE.toString(), "--name", "demo").exit());
        assertEquals(0, cli("index", "demo", "--scip",
                FIXTURE.resolve(Path.of(".minos-m0", "scip-typescript", "index.scip")).toString(),
                "--provider", "scip-typescript", "--provider-version", "0.4.0").exit());
    }

    @Test
    void aChangedFileReachesItsDependentsAndItsTestsButNeverItself() throws Exception {
        JsonNode answer = new ObjectMapper().readTree(
                served("change-impact", "demo", "--files", SERVICE + ",src/created-later.ts", "--format", "json"));

        assertTrue(answer.get("rootSymbolCount").asInt() > 1, answer.toString());
        assertEquals("[\"src/created-later.ts\"]", answer.get("filesWithoutSymbols").toString());
        List<String> impactedFiles = new ArrayList<>();
        answer.get("impacted").forEach(impact -> impactedFiles.add(impact.at("/symbol/fileId").asText()));
        assertFalse(impactedFiles.contains(SERVICE), impactedFiles.toString());
        List<String> testFiles = new ArrayList<>();
        answer.get("relatedTests").forEach(test -> testFiles.add(test.at("/symbol/fileId").asText()));
        assertFalse(testFiles.isEmpty(), answer.toString());
        assertTrue(testFiles.stream().allMatch(file -> file.endsWith("greeting-service.spec.ts")), testFiles.toString());
        assertTrue(answer.get("limitations").toString().contains("OCCURRENCE_REFERENCES_NOT_PROJECTED"));
        assertTrue(answer.get("limitations").toString().contains("DYNAMIC_DISPATCH_NOT_PROVEN"));
    }

    @Test
    void bothSurfacesGiveTheSameAnswer() throws Exception {
        String byCommand = served("change-impact", "demo", "--files", CONTRACT + "," + SERVICE,
                "--depth", "3", "--limit", "50", "--format", "json");

        CallToolResult byTool = tool(Map.of(
                "project", "demo", "files", List.of(CONTRACT, SERVICE), "depth", 3, "limit", 50));

        assertFalse(Boolean.TRUE.equals(byTool.isError()));
        assertEquals(byCommand.stripTrailing(), text(byTool));
        assertFalse(new ObjectMapper().readTree(byCommand).get("impacted").isEmpty(), byCommand);
        assertFalse(byCommand.contains(FIXTURE.toAbsolutePath().toString()), byCommand);
    }

    /** An imported index has no reference to compare the tree with: both surfaces ask for the files, each in its words. */
    @Test
    void withoutAReferenceBothSurfacesAskForTheFiles() throws Exception {
        Result refused = cli("change-impact", "demo");

        assertEquals(1, refused.exit());
        assertEquals("", refused.output());
        assertTrue(refused.error().contains("NO_FINGERPRINT_BASELINE; name the changed files with --files"), refused.error());
        CallToolResult byTool = tool(Map.of("project", "demo"));
        assertTrue(Boolean.TRUE.equals(byTool.isError()));
        assertTrue(text(byTool).contains("NO_FINGERPRINT_BASELINE"), text(byTool));
        assertEquals(0, cli("change-impact", "demo", "--files", SERVICE).exit());
    }

    /** Without a list, the command analyzes what changed on the disk since the active snapshot was indexed. */
    @Test
    void withoutAListTheCommandAnalyzesTheFilesChangedOnTheDisk(@TempDir Path root) throws Exception {
        write(root, SERVICE, "export class GreetingService {}");
        write(root, CONTRACT, "export interface GreetingPort {}");
        assertEquals(0, cli("project", "add", root.toString(), "--name", "copy").exit());
        assertEquals(0, cli("index", "copy", "--scip",
                FIXTURE.resolve(Path.of(".minos-m0", "scip-typescript", "index.scip")).toString(),
                "--provider", "scip-typescript", "--provider-version", "0.4.0").exit());
        keepTheFingerprintOfTheIndexedTree();

        JsonNode unchanged = new ObjectMapper().readTree(served("change-impact", "copy", "--format", "json"));
        write(root, SERVICE, "export class GreetingService { changed = true }");
        JsonNode changed = new ObjectMapper().readTree(served("change-impact", "copy", "--format", "json"));

        assertEquals("CHANGED_SINCE_INDEX", unchanged.get("source").asText());
        assertEquals("[]", unchanged.get("changedFiles").toString());
        assertEquals(0, unchanged.get("rootSymbolCount").asInt());
        assertEquals("CHANGED_SINCE_INDEX", changed.get("source").asText());
        assertEquals("[\"" + SERVICE + "\"]", changed.get("changedFiles").toString());
        assertTrue(changed.get("rootSymbolCount").asInt() > 0, changed.toString());
    }

    /** What an indexing run keeps beside its snapshot, and an imported artifact does not. */
    private void keepTheFingerprintOfTheIndexedTree() throws Exception {
        try (MinosApplication application = MinosApplication.open(home)) {
            var project = MinosApplicationTestAccess.projectRegistry(application).listProjects().stream()
                    .filter(candidate -> "copy".equals(candidate.displayName())).findFirst().orElseThrow();
            String snapshotId = MinosApplicationTestAccess.snapshotStore(application)
                    .activeSnapshotId(project.id()).orElseThrow();
            var fingerprints = MinosApplicationTestAccess.fingerprintStore(application);
            fingerprints.publish(project.id(), snapshotId, MinosApplicationTestAccess.fingerprintService(application)
                    .capture(project.rootPath()));
            fingerprints.promote(project.id(), snapshotId);
        }
    }

    private static void write(Path root, String relativePath, String content) throws Exception {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private CallToolResult tool(Map<String, Object> arguments) throws Exception {
        try (MinosMcpTools tools = new MinosMcpTools(home)) {
            return tools.specifications().stream()
                    .filter(specification -> "minos_change_impact".equals(specification.tool().name()))
                    .findFirst().orElseThrow().callHandler()
                    .apply(null, CallToolRequest.builder("minos_change_impact").arguments(arguments).build());
        }
    }

    private static String text(CallToolResult result) {
        return ((TextContent) result.content().getFirst()).text();
    }

    private String served(String... arguments) throws Exception {
        Result result = cli(arguments);
        assertEquals(0, result.exit(), result.error());
        return result.output();
    }

    private Result cli(String... arguments) throws Exception {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        return new Result(MinosLauncher.run(home, arguments, output, error), output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
