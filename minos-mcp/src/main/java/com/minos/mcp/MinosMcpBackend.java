package com.minos.mcp;

import com.minos.impact.ChangeImpactRequest;

/** Typed read-only backend consumed by MCP request mappings. */
interface MinosMcpBackend {

    String projects() throws Exception;
    String projectStructure(String project) throws Exception;
    String indexStatus(String project) throws Exception;
    String snapshotFreshness(SnapshotFreshnessRequest request) throws Exception;
    String searchCode(SearchRequest request) throws Exception;
    String findSymbols(SymbolSearchRequest request) throws Exception;
    /**
     * The id of the project's only own symbol that carries exactly this qualified name.
     *
     * @throws com.minos.diagnostics.UsageException when no symbol or several symbols carry it
     */
    String symbolIdOf(String project, String qualifiedName) throws Exception;
    String findUsages(RelationRequest request) throws Exception;
    String findRelationships(RelationshipOperation operation, RelationRequest request) throws Exception;
    String symbolContext(SymbolContextRequest request) throws Exception;
    String source(SourceRequest request) throws Exception;
    String gitActivity(GitActivityRequest request) throws Exception;
    String moduleContext(String project, String module) throws Exception;
    String architecture(String project) throws Exception;
    String architectureGraph(ArchitectureGraphRequest request) throws Exception;
    String impact(ImpactRequest request) throws Exception;
    String changeImpact(ChangeImpactToolRequest request) throws Exception;
    String programGraph(ProgramGraphRequest request) throws Exception;
    String impactV2(ImpactRequest request) throws Exception;
    String securityPaths(SecurityRequest request) throws Exception;
    String semanticIndexStatus(String project) throws Exception;
    String semanticSearch(SemanticSearchRequest request) throws Exception;
    String hybridSearch(HybridSearchRequest request) throws Exception;
    String hybridContext(HybridContextRequest request) throws Exception;
    String searchDocuments(DocumentSearchRequest request) throws Exception;
    String runtimeSessions(RuntimeSessionsRequest request) throws Exception;
    String runtimeReport(RuntimeReportRequest request) throws Exception;
    String runtimeSymbol(RuntimeSymbolRequest request) throws Exception;

    default String teamTenant() throws Exception { throw new UnsupportedOperationException("team mode is unavailable"); }
    default String teamWorkspaces() throws Exception { throw new UnsupportedOperationException("team mode is unavailable"); }
    default String teamWorkspace(String workspaceId) throws Exception { throw new UnsupportedOperationException("team mode is unavailable"); }
    default String teamMembers() throws Exception { throw new UnsupportedOperationException("team mode is unavailable"); }
    default String teamAudit(int limit) throws Exception { throw new UnsupportedOperationException("team mode is unavailable"); }

    record SnapshotFreshnessRequest(String project, int limit) {
    }

    record SearchRequest(
            String project, String query, String qualifiedName, String kind, String module,
            int limit, int depth, int usages, int relationships, int contextLines,
            int maxTokens, boolean includeSource) {
    }

    record SymbolSearchRequest(String project, String query, String qualifiedName, String kind, String module, int limit) {
    }

    record RelationRequest(String project, String symbolId, int limit) {
    }

    enum RelationshipOperation {
        IMPLEMENTATIONS,
        CALLERS,
        CALLEES,
        DEPENDENCIES,
        DEPENDENTS,
        RELATED_TESTS
    }

    record SymbolContextRequest(
            String project, String query, String qualifiedName, String kind, String module,
            int depth, int contextLines, int maxTokens, boolean includeSource) {
    }

    record SourceRequest(String project, String fileId, int startLine, int endLine, int maxTokens) {
    }

    record GitActivityRequest(String project, int days, int maxCommits, int maxFiles, int zoneDepth) {
    }

    record ArchitectureGraphRequest(String project, String module, String format) {
    }

    record ChangeImpactToolRequest(String project, ChangeImpactRequest bounds) {
    }

    record ImpactRequest(String project, String symbolId, int depth, int limit) {
    }

    record ProgramGraphRequest(String project, int maxNodes, int maxEdges) {
    }

    record SecurityRequest(String project, String sourceNodeId, int depth, int limit) {
    }

    record SemanticSearchRequest(String project, String query, int limit, double minimumScore) {
    }

    record HybridSearchRequest(String project, String query, int limit, double minimumScore) {
    }

    /** {@code scope} is what the client sent, {@code null} when absent: the application names the accepted ones. */
    record DocumentSearchRequest(String project, String query, String scope, int limit) {
    }

    record HybridContextRequest(
            String project,
            String query,
            int maxDocuments,
            int maxTokens,
            int maxTokensPerDocument
    ) {
    }

    record RuntimeSessionsRequest(String project, int limit) {
    }

    record RuntimeReportRequest(String project, String sessionId, int limit) {
    }

    record RuntimeSymbolRequest(String project, String symbolId, String sessionId, int limit) {
    }
}
