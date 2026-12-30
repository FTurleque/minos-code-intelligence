package com.minos.app.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.api.DocumentSearchApi;
import com.minos.api.LocalDocumentSearchApi;
import com.minos.api.LocalMinosApi;
import com.minos.api.MinosApi;
import com.minos.application.MinosApplication;
import com.minos.cli.MinosCliRunner;
import com.minos.mcp.MinosMcpApplicationTools;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The search in the documents gives the same answer through the MCP, the CLI and the Java API. */
class DocumentSearchSurfacesTest {

    @TempDir
    Path temp;

    @Test
    void theThreeSurfacesReturnTheSameSections() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        Files.createDirectories(root.resolve("docs"));
        Files.writeString(root.resolve("docs/guide.md"), "avant marteau\n# Installation\nposer le marteau et le clou\n");
        Files.writeString(root.resolve("docs/token.md"), "marteau\n");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            new LocalMinosApi(application).addProject(root, "demo");

            String mcp = mcp(application, Map.of());
            DocumentSearchApi.DocumentSearchDto api = new LocalDocumentSearchApi(application).searchDocuments(
                    "demo", DocumentSearchApi.DocumentQuery.of("marteau clou", "documentation"));

            assertEquals(mcp, cli(application));
            JsonNode json = new ObjectMapper().readTree(mcp);
            assertEquals(2, json.get("hits").size());
            assertEquals(json.get("projectId").asText(), api.projectId());
            assertEquals(json.get("scope").asText(), api.scope());
            assertEquals(json.get("filesSearched").asInt(), api.filesSearched());
            assertEquals(1, api.secretNamedFilesSkipped());
            assertEquals(json.get("secretNamedFilesSkipped").asInt(), api.secretNamedFilesSkipped());
            assertEquals(json.get("unreadableFilesSkipped").asInt(), api.unreadableFilesSkipped());
            assertEquals(texts(json.get("limitations")), api.limitations());
            List<DocumentSearchApi.DocumentHitDto> hits = new ArrayList<>();
            json.get("hits").forEach(hit -> hits.add(new DocumentSearchApi.DocumentHitDto(
                    hit.get("fileId").asText(), hit.get("startLine").asInt(), hit.get("endLine").asInt(),
                    hit.get("heading").isNull() ? null : hit.get("heading").asText(), hit.get("content").asText(),
                    hit.get("score").asDouble(), hit.get("truncated").asBoolean())));
            assertEquals(hits, api.hits());
        }
    }

    @Test
    void theThreeSurfacesReturnAsManyResults() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        for (int page = 10; page < 22; page++) Files.writeString(root.resolve("page" + page + ".md"), "marteau clou\n");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            new LocalMinosApi(application).addProject(root, "demo");
            DocumentSearchApi api = new LocalDocumentSearchApi(application);
            ObjectMapper json = new ObjectMapper();

            String byDefault = mcp(application, Map.of());
            assertEquals(10, json.readTree(byDefault).get("hits").size());
            assertEquals(byDefault, cli(application));
            assertEquals(10, api.searchDocuments("demo",
                    DocumentSearchApi.DocumentQuery.of("marteau clou", "documentation")).hits().size());

            String one = mcp(application, Map.of("limit", 1));
            assertEquals(1, json.readTree(one).get("hits").size());
            assertEquals(one, cli(application, "--limit", "1"));
            assertEquals(1, api.searchDocuments("demo",
                    new DocumentSearchApi.DocumentQuery("marteau clou", "documentation", 1)).hits().size());
        }
    }

    @Test
    void theApiClassifiesItsRefusalsWithoutACauseNorAPath() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        Files.writeString(root.resolve("guide.md"), "marteau\n");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            new LocalMinosApi(application).addProject(root, "demo");
            DocumentSearchApi api = new LocalDocumentSearchApi(application);
            assertEquals("1", api.contractVersion());

            assertEquals(MinosApi.ErrorCode.INVALID_REQUEST, refusal(api, "all").code());
            Files.writeString(root.resolve(".git"), "");
            MinosApi.MinosApiException refused = refusal(api, "documentation");

            assertEquals(MinosApi.ErrorCode.IO_FAILURE, refused.code());
            assertFalse(refused.getMessage().contains(temp.getFileName().toString()), refused.getMessage());
            assertNull(refused.getCause());
        }
    }

    private static MinosApi.MinosApiException refusal(DocumentSearchApi api, String scope) {
        return assertThrows(MinosApi.MinosApiException.class,
                () -> api.searchDocuments("demo", DocumentSearchApi.DocumentQuery.of("marteau", scope)));
    }

    private static String cli(MinosApplication application, String... more) throws Exception {
        List<String> arguments = new ArrayList<>(List.of(
                "ide", "document-search", "demo", "marteau clou", "--scope", "documentation"));
        arguments.addAll(List.of(more));
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        assertEquals(0, MinosCliRunner.run(application, arguments.toArray(String[]::new), output, error), error::toString);
        return output.toString().stripTrailing();
    }

    private static String mcp(MinosApplication application, Map<String, Object> more) {
        Map<String, Object> arguments = new HashMap<>(more);
        arguments.putAll(Map.of("project", "demo", "query", "marteau clou", "scope", "documentation"));
        var tool = MinosMcpApplicationTools.specifications(application).stream()
                .filter(candidate -> "minos_search_documents".equals(candidate.tool().name())).findFirst().orElseThrow();
        var result = tool.callHandler().apply(null, CallToolRequest.builder("minos_search_documents")
                .arguments(arguments).build());
        String text = ((TextContent) result.content().getFirst()).text();
        assertFalse(Boolean.TRUE.equals(result.isError()), text);
        return text;
    }

    private static List<String> texts(JsonNode array) {
        List<String> texts = new ArrayList<>();
        array.forEach(value -> texts.add(value.asText()));
        return texts;
    }
}
