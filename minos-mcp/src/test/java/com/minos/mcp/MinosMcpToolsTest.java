package com.minos.mcp;

import com.minos.impact.ChangeImpactRequest;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinosMcpToolsTest {

    /** An internal milestone number: a capital M or S followed by digits, delimited like a word. */
    private static final Pattern MILESTONE = Pattern.compile("\\b[MS][0-9]+\\b");

    @Test
    void exposesStableUniqueToolCatalogAndMapsAllToolsToTypedRequests() {
        RecordingBackend backend = new RecordingBackend();
        MinosMcpTools tools = new MinosMcpTools(backend);

        List<SyncToolSpecification> specs = tools.specifications();
        assertEquals(37, MinosMcpTools.TOOL_COUNT);
        assertEquals(MinosMcpTools.TOOL_COUNT, specs.size());
        assertEquals(MinosMcpTools.TOOL_COUNT,
                specs.stream().map(spec -> spec.tool().name()).distinct().count());
        assertTrue(specs.stream().allMatch(spec -> spec.tool().name().startsWith("minos_")));
        Set<String> names = specs.stream().map(spec -> spec.tool().name()).collect(Collectors.toSet());
        assertTrue(names.containsAll(Set.of(
                "minos_projects",
                "minos_architecture_graph",
                "minos_program_graph",
                "minos_impact_v2",
                "minos_security_paths",
                "minos_semantic_index_status",
                "minos_semantic_search",
                "minos_hybrid_search",
                "minos_hybrid_context",
                "minos_search_documents",
                "minos_runtime_sessions",
                "minos_runtime_report",
                "minos_runtime_symbol",
                "minos_team_tenant",
                "minos_team_workspaces",
                "minos_team_workspace",
                "minos_team_members",
                "minos_team_audit")));

        assertSuccess(call(specs, "minos_projects", Map.of()));
        assertSuccess(call(specs, "minos_project_structure", Map.of("project", "demo")));
        assertSuccess(call(specs, "minos_index_status", Map.of("project", "demo")));

        assertSuccess(call(specs, "minos_search_code", Map.ofEntries(
                Map.entry("project", "demo"), Map.entry("query", "Greeting"),
                Map.entry("qualifiedName", "demo.Greeting"), Map.entry("kind", "CLASS"),
                Map.entry("module", "api"), Map.entry("limit", 5), Map.entry("depth", 2),
                Map.entry("usages", 4), Map.entry("relationships", 6), Map.entry("contextLines", 3),
                Map.entry("maxTokens", 4096), Map.entry("includeSource", false))));
        assertEquals(new MinosMcpBackend.SearchRequest(
                "demo", "Greeting", "demo.Greeting", "CLASS", "api", 5, 2, 4, 6, 3, 4096, false),
                backend.searchRequest);

        var symbolsResult = call(specs, "minos_find_symbols",
                Map.of("project", "demo", "query", "Greeting", "limit", 7));
        assertSuccess(symbolsResult);
        assertEquals("{\"count\":0,\"symbols\":[]}", ((TextContent) symbolsResult.content().getFirst()).text());
        assertEquals(new MinosMcpBackend.SymbolSearchRequest(
                "demo", "Greeting", null, null, null, 7), backend.symbolSearchRequest);

        Map<String, Object> relationArguments = Map.of("project", "demo", "symbolId", "sym-1", "limit", 8);
        assertSuccess(call(specs, "minos_find_usages", relationArguments));
        assertEquals(new MinosMcpBackend.RelationRequest("demo", "sym-1", 8), backend.usageRequest);
        assertSuccess(call(specs, "minos_find_implementations", relationArguments));
        assertSuccess(call(specs, "minos_find_callers", relationArguments));
        assertSuccess(call(specs, "minos_find_callees", relationArguments));
        assertSuccess(call(specs, "minos_dependencies", relationArguments));
        assertSuccess(call(specs, "minos_dependents", relationArguments));
        assertSuccess(call(specs, "minos_related_tests", relationArguments));
        assertEquals(List.of(
                MinosMcpBackend.RelationshipOperation.IMPLEMENTATIONS,
                MinosMcpBackend.RelationshipOperation.CALLERS,
                MinosMcpBackend.RelationshipOperation.CALLEES,
                MinosMcpBackend.RelationshipOperation.DEPENDENCIES,
                MinosMcpBackend.RelationshipOperation.DEPENDENTS,
                MinosMcpBackend.RelationshipOperation.RELATED_TESTS), backend.relationshipOperations);

        assertSuccess(call(specs, "minos_symbol_context", Map.ofEntries(
                Map.entry("project", "demo"), Map.entry("query", "Greeting"),
                Map.entry("qualifiedName", "demo.Greeting"), Map.entry("kind", "CLASS"),
                Map.entry("module", "api"), Map.entry("depth", 2), Map.entry("contextLines", 4),
                Map.entry("maxTokens", 2048), Map.entry("includeSource", false))));
        assertEquals(new MinosMcpBackend.SymbolContextRequest(
                "demo", "Greeting", "demo.Greeting", "CLASS", "api", 2, 4, 2048, false),
                backend.symbolContextRequest);

        assertSuccess(call(specs, "minos_snapshot_freshness", Map.of("project", "demo", "limit", 7)));
        assertEquals(new MinosMcpBackend.SnapshotFreshnessRequest("demo", 7), backend.snapshotFreshnessRequest);
        assertSuccess(call(specs, "minos_snapshot_freshness", Map.of("project", "demo")));
        assertEquals(new MinosMcpBackend.SnapshotFreshnessRequest("demo", 100), backend.snapshotFreshnessRequest);

        assertSuccess(call(specs, "minos_source", Map.of(
                "project", "demo", "fileId", "src/a.ts", "startLine", 3, "endLine", 9, "maxTokens", 512)));
        assertEquals(new MinosMcpBackend.SourceRequest("demo", "src/a.ts", 3, 9, 512), backend.sourceRequest);
        assertSuccess(call(specs, "minos_source", Map.of("project", "demo", "fileId", "src/a.ts")));
        assertEquals(new MinosMcpBackend.SourceRequest("demo", "src/a.ts", 1, Integer.MAX_VALUE, 4000),
                backend.sourceRequest);

        assertSuccess(call(specs, "minos_git_activity", Map.of(
                "project", "demo", "days", 7, "maxCommits", 20, "maxFiles", 30, "zoneDepth", 4)));
        assertEquals(new MinosMcpBackend.GitActivityRequest("demo", 7, 20, 30, 4), backend.gitActivityRequest);
        assertSuccess(call(specs, "minos_git_activity", Map.of("project", "demo")));
        assertEquals(new MinosMcpBackend.GitActivityRequest("demo", 30, 500, 500, 2), backend.gitActivityRequest);

        assertSuccess(call(specs, "minos_change_impact", Map.of(
                "project", "demo", "files", List.of("src/a.ts", "src/b.ts"), "depth", 2, "limit", 5)));
        assertEquals(new MinosMcpBackend.ChangeImpactToolRequest("demo",
                ChangeImpactRequest.ofFiles(List.of("src/a.ts", "src/b.ts"), 2, 5)), backend.changeImpactRequest);
        assertSuccess(call(specs, "minos_change_impact", Map.of("project", "demo")));
        assertEquals(new MinosMcpBackend.ChangeImpactToolRequest("demo",
                ChangeImpactRequest.changedSinceIndex(4, 200)), backend.changeImpactRequest);

        assertSuccess(call(specs, "minos_module_context", Map.of("project", "demo", "module", "api")));
        assertEquals("demo", backend.moduleProject);
        assertEquals("api", backend.moduleIdentifier);
        assertSuccess(call(specs, "minos_architecture", Map.of("project", "demo")));
        assertEquals("demo", backend.architectureProject);

        var graphResult = call(specs, "minos_architecture_graph", Map.of(
                "project", "demo", "module", "api", "format", "mermaid"));
        assertSuccess(graphResult);
        assertTrue(((TextContent) graphResult.content().getFirst()).text().startsWith("flowchart LR"));
        assertEquals(new MinosMcpBackend.ArchitectureGraphRequest("demo", "api", "mermaid"),
                backend.architectureGraphRequest);

        assertSuccess(call(specs, "minos_impact", Map.of(
                "project", "demo", "symbolId", "sym-1", "depth", 5, "limit", 250)));
        assertEquals(new MinosMcpBackend.ImpactRequest("demo", "sym-1", 5, 250), backend.impactRequest);
        assertSuccess(call(specs, "minos_program_graph", Map.of(
                "project", "demo", "maxNodes", 123, "maxEdges", 456)));
        assertEquals(new MinosMcpBackend.ProgramGraphRequest("demo", 123, 456), backend.programGraphRequest);
        assertSuccess(call(specs, "minos_impact_v2", Map.of(
                "project", "demo", "symbolId", "sym-2", "depth", 6, "limit", 300)));
        assertEquals(new MinosMcpBackend.ImpactRequest("demo", "sym-2", 6, 300), backend.impactV2Request);
        assertSuccess(call(specs, "minos_security_paths", Map.of(
                "project", "demo", "sourceNodeId", "source:1", "depth", 7, "limit", 50)));
        assertEquals(new MinosMcpBackend.SecurityRequest("demo", "source:1", 7, 50), backend.securityRequest);

        assertSuccess(call(specs, "minos_semantic_index_status", Map.of("project", "demo")));
        assertEquals("demo", backend.semanticStatusProject);
        assertSuccess(call(specs, "minos_semantic_search", Map.of(
                "project", "demo", "query", "authentication", "limit", 12, "minimumScore", -0.25)));
        assertEquals(new MinosMcpBackend.SemanticSearchRequest("demo", "authentication", 12, -0.25),
                backend.semanticSearchRequest);
        assertSuccess(call(specs, "minos_hybrid_search", Map.of(
                "project", "demo", "query", "authentication", "limit", 13, "minimumScore", 0.2)));
        assertEquals(new MinosMcpBackend.HybridSearchRequest("demo", "authentication", 13, 0.2),
                backend.hybridSearchRequest);
        assertSuccess(call(specs, "minos_hybrid_context", Map.of(
                "project", "demo", "query", "authentication", "maxDocuments", 4,
                "maxTokens", 2048, "maxTokensPerDocument", 256)));
        assertEquals(new MinosMcpBackend.HybridContextRequest(
                "demo", "authentication", 4, 2048, 256), backend.hybridContextRequest);
        assertSuccess(call(specs, "minos_search_documents", Map.of(
                "project", "demo", "query", "installation", "scope", "documentation", "limit", 14)));
        assertEquals(new MinosMcpBackend.DocumentSearchRequest("demo", "installation", "documentation", 14),
                backend.documentSearchRequest);
        assertSuccess(call(specs, "minos_runtime_sessions", Map.of("project", "demo", "limit", 12)));
        assertEquals(new MinosMcpBackend.RuntimeSessionsRequest("demo", 12), backend.runtimeSessionsRequest);
        assertSuccess(call(specs, "minos_runtime_report", Map.of(
                "project", "demo", "sessionId", "run-1", "limit", 13)));
        assertEquals(new MinosMcpBackend.RuntimeReportRequest("demo", "run-1", 13), backend.runtimeReportRequest);
        assertSuccess(call(specs, "minos_runtime_symbol", Map.of(
                "project", "demo", "symbolId", "sym-1", "sessionId", "run-1", "limit", 14)));
        assertEquals(new MinosMcpBackend.RuntimeSymbolRequest("demo", "sym-1", "run-1", 14),
                backend.runtimeSymbolRequest);
        assertSuccess(call(specs, "minos_team_tenant", Map.of()));
        assertSuccess(call(specs, "minos_team_workspaces", Map.of()));
        assertSuccess(call(specs, "minos_team_workspace", Map.of(
                "workspaceId", "10000000-0000-0000-0000-000000000001")));
        assertEquals("10000000-0000-0000-0000-000000000001", backend.teamWorkspaceId);
        assertSuccess(call(specs, "minos_team_members", Map.of()));
        assertSuccess(call(specs, "minos_team_audit", Map.of("limit", 17)));
        assertEquals(17, backend.teamAuditLimit);
        assertTrue(spec(specs, "minos_team_tenant").tool().inputSchema().toString().contains("additionalProperties=false")
                || !spec(specs, "minos_team_tenant").tool().inputSchema().toString().toLowerCase().contains("token"));
    }

    @Test
    void semanticToolsApplyDefaultsAndSafetyBoundsBeforeBackendInvocation() {
        RecordingBackend backend = new RecordingBackend();
        MinosMcpTools tools = new MinosMcpTools(backend);
        List<SyncToolSpecification> specs = tools.specifications();

        assertSuccess(call(specs, "minos_semantic_search", Map.of("project", "demo", "query", "auth")));
        assertEquals(new MinosMcpBackend.SemanticSearchRequest("demo", "auth", 20, 0.0), backend.semanticSearchRequest);
        assertSuccess(call(specs, "minos_hybrid_search", Map.of("project", "demo", "query", "auth")));
        assertEquals(new MinosMcpBackend.HybridSearchRequest("demo", "auth", 20, 0.0), backend.hybridSearchRequest);
        assertSuccess(call(specs, "minos_hybrid_context", Map.of("project", "demo", "query", "auth")));
        assertEquals(new MinosMcpBackend.HybridContextRequest("demo", "auth", 10, 4000, 800), backend.hybridContextRequest);
        assertSuccess(call(specs, "minos_search_documents",
                Map.of("project", "demo", "query", "auth", "scope", "configuration")));
        assertEquals(new MinosMcpBackend.DocumentSearchRequest("demo", "auth", "configuration", 10),
                backend.documentSearchRequest);
        assertSuccess(call(specs, "minos_runtime_sessions", Map.of("project", "demo")));
        assertEquals(new MinosMcpBackend.RuntimeSessionsRequest("demo", 20), backend.runtimeSessionsRequest);
        assertSuccess(call(specs, "minos_runtime_report", Map.of("project", "demo")));
        assertEquals(new MinosMcpBackend.RuntimeReportRequest("demo", null, 20), backend.runtimeReportRequest);
        assertSuccess(call(specs, "minos_runtime_symbol", Map.of("project", "demo", "symbolId", "sym-1")));
        assertEquals(new MinosMcpBackend.RuntimeSymbolRequest("demo", "sym-1", null, 20), backend.runtimeSymbolRequest);

        backend.semanticSearchRequest = null;
        var semanticTooLarge = call(specs, "minos_semantic_search",
                Map.of("project", "demo", "query", "auth", "limit", 1001));
        assertTrue(Boolean.TRUE.equals(semanticTooLarge.isError()));
        assertEquals(null, backend.semanticSearchRequest);

        backend.hybridSearchRequest = null;
        var hybridScore = call(specs, "minos_hybrid_search",
                Map.of("project", "demo", "query", "auth", "minimumScore", 1.1));
        assertTrue(Boolean.TRUE.equals(hybridScore.isError()));
        assertEquals(null, backend.hybridSearchRequest);

        backend.hybridContextRequest = null;
        var contextTokens = call(specs, "minos_hybrid_context",
                Map.of("project", "demo", "query", "auth", "maxTokens", 127));
        assertTrue(Boolean.TRUE.equals(contextTokens.isError()));
        assertEquals(null, backend.hybridContextRequest);

        backend.runtimeSessionsRequest = null;
        var runtimeSessions = call(specs, "minos_runtime_sessions", Map.of("project", "demo", "limit", 129));
        assertTrue(Boolean.TRUE.equals(runtimeSessions.isError()));
        assertEquals(null, backend.runtimeSessionsRequest);

        backend.runtimeSymbolRequest = null;
        var runtimeSymbol = call(specs, "minos_runtime_symbol",
                Map.of("project", "demo", "symbolId", "sym-1", "limit", 1001));
        assertTrue(Boolean.TRUE.equals(runtimeSymbol.isError()));
        assertEquals(null, backend.runtimeSymbolRequest);
    }

    @Test
    void architectureGraphMapsExplicitFormatWithoutCliTranslation() {
        RecordingBackend backend = new RecordingBackend();
        MinosMcpTools tools = new MinosMcpTools(backend);
        SyncToolSpecification graph = spec(tools.specifications(), "minos_architecture_graph");
        var result = graph.callHandler().apply(null, CallToolRequest.builder("minos_architecture_graph")
                .arguments(Map.of("project", "demo", "module", "api", "format", "mermaid"))
                .build());
        assertFalse(Boolean.TRUE.equals(result.isError()));
        assertTrue(((TextContent) result.content().getFirst()).text().startsWith("flowchart LR"));
        assertEquals(new MinosMcpBackend.ArchitectureGraphRequest("demo", "api", "mermaid"),
                backend.architectureGraphRequest);
    }

    @Test
    void enforcesHistoricalSafetyBoundsBeforeBackendInvocation() {
        RecordingBackend backend = new RecordingBackend();
        MinosMcpTools tools = new MinosMcpTools(backend);
        var symbolsResult = call(tools.specifications(), "minos_find_symbols",
                Map.of("project", "demo", "query", "Greeting", "limit", 1001));
        assertTrue(Boolean.TRUE.equals(symbolsResult.isError()));
        assertEquals(null, backend.symbolSearchRequest);
        var graphResult = call(tools.specifications(), "minos_program_graph",
                Map.of("project", "demo", "maxNodes", 100001));
        assertTrue(Boolean.TRUE.equals(graphResult.isError()));
        assertEquals(null, backend.programGraphRequest);
    }

    @Test
    void returnsApplicationFailuresAsRecoverableToolErrors() {
        RecordingBackend backend = new RecordingBackend();
        backend.statusFailure = new com.minos.diagnostics.UsageException("invalid input");
        MinosMcpTools tools = new MinosMcpTools(backend);
        var result = spec(tools.specifications(), "minos_index_status").callHandler().apply(null,
                CallToolRequest.builder("minos_index_status").arguments(Map.of("project", "missing")).build());
        assertTrue(Boolean.TRUE.equals(result.isError()));
        assertEquals("error: invalid input", ((TextContent) result.content().getFirst()).text());
    }

    @Test
    void enforcesGlobalResultBudgetInUtf8BytesWithoutReturningPartialJson() {
        RecordingBackend backend = new RecordingBackend();
        MinosMcpTools tools = new MinosMcpTools(backend, 8);

        backend.statusResult = "12345678";
        var justUnder = call(tools.specifications(), "minos_index_status", Map.of("project", "demo"));
        assertSuccess(justUnder);
        assertEquals("12345678", ((TextContent) justUnder.content().getFirst()).text());

        backend.statusResult = "ééééé"; // five characters, ten UTF-8 bytes
        var exceeded = call(tools.specifications(), "minos_index_status", Map.of("project", "demo"));

        assertTrue(Boolean.TRUE.equals(exceeded.isError()));
        assertEquals(
                "error: MCP_RESULT_BUDGET_EXCEEDED; reduce limits or paginate the request",
                ((TextContent) exceeded.content().getFirst()).text());
        assertFalse(((TextContent) exceeded.content().getFirst()).text().contains("é"));
    }

    @Test
    void noToolDescriptionIsBlankOrCitesAnInternalMilestone() {
        Map<String, String> descriptions = descriptions(new MinosMcpTools(new RecordingBackend()).specifications());

        assertEquals(MinosMcpTools.TOOL_COUNT, descriptions.size());
        assertEquals(List.of(), descriptions.entrySet().stream()
                .filter(entry -> entry.getValue() == null || entry.getValue().isBlank()).map(Map.Entry::getKey).toList());
        assertEquals(List.of(), toolsCitingAMilestone(descriptions));
    }

    @Test
    void theMilestoneCheckNamesTheToolThatCitesOne() {
        assertEquals(List.of("minos_program_graph"), toolsCitingAMilestone(Map.of(
                "minos_program_graph", "Read the bounded M19 program graph.",
                "minos_impact", "Estimate the potential impact of a symbol.")));
    }

    @Test
    void theMilestoneCheckAcceptsWordsThatAreNotMilestones() {
        assertEquals(List.of(), toolsCitingAMilestone(Map.of(
                "minos_architecture_graph", "Render Mermaid over MCP, checked by SHA-256.")));
    }

    @Test
    void everyToolThatPublishesASymbolIdNamesTheToolThatProvidesIt() {
        List<SyncToolSpecification> specs = new MinosMcpTools(new RecordingBackend()).specifications();
        Map<String, String> descriptions = descriptions(specs);
        List<String> symbolTools = specs.stream()
                .filter(spec -> ((Map<?, ?>) spec.tool().inputSchema().get("properties")).containsKey("symbolId"))
                .map(spec -> spec.tool().name()).sorted().toList();

        assertFalse(symbolTools.isEmpty());
        assertFalse(symbolTools.contains("minos_hybrid_search"));
        assertEquals(List.of(), symbolTools.stream()
                .filter(name -> !descriptions.get(name).contains("minos_find_symbols")).toList());
    }

    private static Map<String, String> descriptions(List<SyncToolSpecification> specs) {
        Map<String, String> descriptions = new TreeMap<>();
        specs.forEach(spec -> descriptions.put(spec.tool().name(), spec.tool().description()));
        return descriptions;
    }

    private static List<String> toolsCitingAMilestone(Map<String, String> descriptions) {
        return descriptions.entrySet().stream()
                .filter(entry -> MILESTONE.matcher(entry.getValue()).find())
                .map(Map.Entry::getKey).sorted().toList();
    }

    private static io.modelcontextprotocol.spec.McpSchema.CallToolResult call(
            List<SyncToolSpecification> specs, String name, Map<String, Object> arguments) {
        return spec(specs, name).callHandler().apply(null,
                CallToolRequest.builder(name).arguments(arguments).build());
    }

    private static void assertSuccess(io.modelcontextprotocol.spec.McpSchema.CallToolResult result) {
        assertFalse(Boolean.TRUE.equals(result.isError()));
    }

    private static SyncToolSpecification spec(List<SyncToolSpecification> specs, String name) {
        SyncToolSpecification result = specs.stream().filter(spec -> name.equals(spec.tool().name()))
                .findFirst().orElseThrow();
        assertNotNull(result.callHandler());
        return result;
    }

    private static final class RecordingBackend implements MinosMcpBackend {
        private SearchRequest searchRequest;
        private SymbolSearchRequest symbolSearchRequest;
        private RelationRequest usageRequest;
        private final List<RelationshipOperation> relationshipOperations = new ArrayList<>();
        private SymbolContextRequest symbolContextRequest;
        private SnapshotFreshnessRequest snapshotFreshnessRequest;
        private ChangeImpactToolRequest changeImpactRequest;
        private SourceRequest sourceRequest;
        private GitActivityRequest gitActivityRequest;
        private String moduleProject;
        private String moduleIdentifier;
        private String architectureProject;
        private ArchitectureGraphRequest architectureGraphRequest;
        private ImpactRequest impactRequest;
        private ProgramGraphRequest programGraphRequest;
        private ImpactRequest impactV2Request;
        private SecurityRequest securityRequest;
        private String semanticStatusProject;
        private SemanticSearchRequest semanticSearchRequest;
        private HybridSearchRequest hybridSearchRequest;
        private DocumentSearchRequest documentSearchRequest;
        private HybridContextRequest hybridContextRequest;
        private RuntimeSessionsRequest runtimeSessionsRequest;
        private RuntimeReportRequest runtimeReportRequest;
        private RuntimeSymbolRequest runtimeSymbolRequest;
        private String teamWorkspaceId;
        private int teamAuditLimit;
        private RuntimeException statusFailure;
        private String statusResult = "{}";

        @Override public String projects() { return "{}"; }
        @Override public String projectStructure(String project) { return "{}"; }
        @Override public String indexStatus(String project) { if (statusFailure != null) throw statusFailure; return statusResult; }
        @Override public String searchCode(SearchRequest request) { searchRequest = request; return "{}"; }
        @Override public String findSymbols(SymbolSearchRequest request) { symbolSearchRequest = request; return "{\"count\":0,\"symbols\":[]}"; }
        @Override public String symbolIdOf(String project, String qualifiedName) { return "symbol"; }
        @Override public String findUsages(RelationRequest request) { usageRequest = request; return "{}"; }
        @Override public String findRelationships(RelationshipOperation operation, RelationRequest request) { relationshipOperations.add(operation); return "{}"; }
        @Override public String symbolContext(SymbolContextRequest request) { symbolContextRequest = request; return "{}"; }
        @Override public String snapshotFreshness(SnapshotFreshnessRequest request) { snapshotFreshnessRequest = request; return "{}"; }
        @Override public String source(SourceRequest request) { sourceRequest = request; return "{}"; }
        @Override public String gitActivity(GitActivityRequest request) { gitActivityRequest = request; return "{}"; }
        @Override public String moduleContext(String project, String module) { moduleProject = project; moduleIdentifier = module; return "{}"; }
        @Override public String architecture(String project) { architectureProject = project; return "{}"; }
        @Override public String architectureGraph(ArchitectureGraphRequest request) { architectureGraphRequest = request; return "flowchart LR\n  m0 --> m1\n"; }
        @Override public String impact(ImpactRequest request) { impactRequest = request; return "{}"; }
        @Override public String changeImpact(ChangeImpactToolRequest request) { changeImpactRequest = request; return "{}"; }
        @Override public String programGraph(ProgramGraphRequest request) { programGraphRequest = request; return "{}"; }
        @Override public String impactV2(ImpactRequest request) { impactV2Request = request; return "{}"; }
        @Override public String securityPaths(SecurityRequest request) { securityRequest = request; return "{}"; }
        @Override public String semanticIndexStatus(String project) { semanticStatusProject = project; return "{}"; }
        @Override public String semanticSearch(SemanticSearchRequest request) { semanticSearchRequest = request; return "{}"; }
        @Override public String hybridSearch(HybridSearchRequest request) { hybridSearchRequest = request; return "{}"; }
        @Override public String searchDocuments(DocumentSearchRequest request) { documentSearchRequest = request; return "{}"; }
        @Override public String hybridContext(HybridContextRequest request) { hybridContextRequest = request; return "{}"; }
        @Override public String runtimeSessions(RuntimeSessionsRequest request) { runtimeSessionsRequest = request; return "{}"; }
        @Override public String runtimeReport(RuntimeReportRequest request) { runtimeReportRequest = request; return "{}"; }
        @Override public String runtimeSymbol(RuntimeSymbolRequest request) { runtimeSymbolRequest = request; return "{}"; }
        @Override public String teamTenant() { return "{}"; }
        @Override public String teamWorkspaces() { return "{}"; }
        @Override public String teamWorkspace(String workspaceId) { teamWorkspaceId = workspaceId; return "{}"; }
        @Override public String teamMembers() { return "{}"; }
        @Override public String teamAudit(int limit) { teamAuditLimit = limit; return "{}"; }
    }
}
