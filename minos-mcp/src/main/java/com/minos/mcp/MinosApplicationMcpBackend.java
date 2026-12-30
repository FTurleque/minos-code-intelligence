package com.minos.mcp;

import com.minos.application.GitActivityLimits;
import com.minos.application.LocalProjectGitQuery;
import com.minos.application.MinosApplication;
import com.minos.application.ProjectInspectionService;
import com.minos.application.ProjectQueryService;
import com.minos.application.ProviderPlatformService;
import com.minos.application.semantic.DocumentSearchService;
import com.minos.application.semantic.HybridContextBuilder;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.SemanticSearchService;
import com.minos.application.team.TeamControlPlane;
import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureModuleSelection;
import com.minos.context.CodeSearchCriteria;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.RelationshipKind;
import com.minos.domain.RelationshipSearchCriteria;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolSearchCriteria;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.UnsupportedObjectFormatException;
import com.minos.domain.registry.UnreadableRegistryException;
import com.minos.impact.ChangedFilesUnavailableException;
import com.minos.impact.ImpactAnalysisRequest;
import com.minos.output.AdvancedAnalysisResultRenderer;
import com.minos.output.ArchitectureResultRenderer;
import com.minos.output.CodeIntelligenceResultRenderer;
import com.minos.output.CodeSearchRenderer;
import com.minos.output.ChangeImpactResultRenderer;
import com.minos.output.GitActivityRenderer;
import com.minos.output.HostedControlPlaneRenderer;
import com.minos.output.ImpactResultRenderer;
import com.minos.output.ProjectJson;
import com.minos.output.RuntimeIntelligenceRenderer;
import com.minos.output.SemanticAnalysisResultRenderer;
import com.minos.output.SnapshotFreshnessRenderer;
import com.minos.output.SymbolOutputFormat;
import com.minos.output.SymbolResultRenderer;
import com.minos.output.json.DeterministicJson;
import com.minos.program.analysis.SecurityAnalysisService;
import com.minos.diagnostics.UsageException;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Production MCP backend that calls shared application services directly. */
final class MinosApplicationMcpBackend implements MinosMcpBackend {

    private static final int DEFAULT_CHANGED_FILES = 100;
    private static final int DEFAULT_SYMBOL_LIMIT = 20;
    private static final int DEFAULT_SEARCH_LIMIT = 5;
    private static final int DEFAULT_SEARCH_DEPTH = 1;
    private static final int DEFAULT_SEARCH_USAGES = 3;
    private static final int DEFAULT_SEARCH_RELATIONSHIPS = 10;
    private static final int DEFAULT_CONTEXT_LINES = 2;
    private static final int DEFAULT_MAX_TOKENS = 4_000;
    private static final int DEFAULT_IMPACT_DEPTH = 4;
    private static final int DEFAULT_IMPACT_LIMIT = 200;
    private static final int DEFAULT_PROGRAM_GRAPH_NODES = 10_000;
    private static final int DEFAULT_PROGRAM_GRAPH_EDGES = 50_000;
    private static final int DEFAULT_SECURITY_DEPTH = 8;
    private static final int DEFAULT_SECURITY_LIMIT = 100;
    private static final int DEFAULT_SEMANTIC_LIMIT = 20;
    private static final int DEFAULT_HYBRID_LIMIT = 20;
    private static final int DEFAULT_HYBRID_CONTEXT_DOCUMENTS = 10;
    private static final int DEFAULT_HYBRID_CONTEXT_TOKENS = 4_000;
    private static final int DEFAULT_HYBRID_CONTEXT_DOCUMENT_TOKENS = 800;
    private static final int DEFAULT_RUNTIME_LIMIT = 20;

    /** Most projects one answer lists: the bound is fixed, the tool takes no argument. */
    static final int MAX_LISTED_PROJECTS = 1_000;
    static final String FILESYSTEM_ROOT_NAME = "(filesystem root)";

    private final MinosApplication application;
    private final ProjectInspectionService projects;
    private final ProjectQueryService queries;
    private final ProviderPlatformService providerPlatform;
    private final Supplier<String> hostedBearerToken;

    MinosApplicationMcpBackend(MinosApplication application) {
        this(application, () -> System.getenv("MINOS_TEAM_TOKEN"));
    }

    MinosApplicationMcpBackend(MinosApplication application, Supplier<String> hostedBearerToken) {
        this.application = Objects.requireNonNull(application, "application");
        this.projects = application.projectInspectionService();
        this.queries = application.projectQueryService();
        this.providerPlatform = ProviderPlatformService.defaults(application);
        this.hostedBearerToken = Objects.requireNonNull(hostedBearerToken, "hostedBearerToken");
    }

    /**
     * The registered projects in identifier order, at most {@link #MAX_LISTED_PROJECTS}, from their index state only:
     * no repository is walked. Unreadable entries are rows and are described in {@code degraded}, under the same bound;
     * {@code degradedCount} and {@code total} count the whole registry.
     */
    @Override
    public String projects() throws Exception {
        ProjectInspectionService.Inventory inventory = statusInventory();
        int total = inventory.projects().size();
        List<Map<String, Object>> rows = inventory.projects().stream().limit(MAX_LISTED_PROJECTS)
                .map(project -> ProjectJson.listed(project, rootDirectoryName(project.rootPath()))).toList();
        Map<String, Object> root = DeterministicJson.object(
                "count", rows.size(),
                "projects", rows,
                "truncated", total > rows.size());
        if (total > rows.size()) root.put("total", total);
        if (!inventory.degraded().isEmpty()) {
            root.put("degradedCount", inventory.degraded().size());
            root.put("degraded", ProjectJson.degraded(
                    inventory.degraded().stream().limit(MAX_LISTED_PROJECTS).toList()));
        }
        return DeterministicJson.render(root);
    }

    private ProjectInspectionService.Inventory statusInventory() throws IOException {
        try {
            return projects.statusInventory();
        } catch (IOException failure) {
            // A damaged entry is a row of the inventory: what fails here is the listing of the registry itself.
            if (Thread.currentThread().isInterrupted()) throw failure;
            throw new McpClientFailure.RegistryUnreadable(failure);
        }
    }

    @Override
    public String projectStructure(String project) throws Exception {
        ProjectInspectionService.ProjectView view = projects.inspectProject(project);
        Map<String, Object> map = ProjectJson.project(view);
        // AUD-SEC-10: the key stays (additive surface); only the root directory name leaves, never the absolute path.
        map.put("rootPath", rootDirectoryName(view.rootPath()));
        map.put("providerProfiles", providerProfiles());
        return DeterministicJson.render(map);
    }

    /**
     * The last segment of a project root, whatever separator style it uses (a Windows or UNC path may be registered
     * from a Linux container): the one form of the root that leaves the machine through MCP (AUD-SEC-10). A
     * filesystem root has no segment and renders {@link #FILESYSTEM_ROOT_NAME}.
     */
    static String rootDirectoryName(String rootPath) {
        int end = rootPath.length();
        while (end > 0 && isSeparator(rootPath.charAt(end - 1))) end--;
        String trimmed = rootPath.substring(0, end);
        int cut = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
        String name = trimmed.substring(cut + 1);
        return name.isEmpty() || name.endsWith(":") ? FILESYSTEM_ROOT_NAME : name;
    }

    private static boolean isSeparator(char character) {
        return character == '/' || character == '\\';
    }

    @Override
    public String indexStatus(String project) throws Exception {
        // The status reads the index state only: the repository is not walked, so a discovery that fails cannot fail it.
        ProjectInspectionService.ProjectView view = projects.inspectStatus(project);
        // ADR 0039 §6: the run offered for resume, without any artifact location.
        Map<String, Object> map = ProjectJson.indexStatus(
                view, projects.resumableRun(view.id()), Instant.now());
        map.put("providerProfiles", providerProfiles());
        return DeterministicJson.render(map);
    }

    @Override
    public String searchCode(SearchRequest request) throws Exception {
        CodeSearchCriteria criteria = new CodeSearchCriteria(
                symbolCriteria(request.query(), request.qualifiedName(), request.kind(), request.module(), request.limit()),
                request.depth(), request.usages(), request.relationships(), request.contextLines(),
                request.maxTokens(), request.includeSource());
        return CodeSearchRenderer.render(queries.searchCode(request.project(), criteria), SymbolOutputFormat.JSON);
    }

    @Override
    public String findSymbols(SymbolSearchRequest request) throws Exception {
        return SymbolResultRenderer.render(
                queries.findSymbols(request.project(), symbolCriteria(
                        request.query(), request.qualifiedName(), request.kind(), request.module(), request.limit())),
                SymbolOutputFormat.JSON);
    }

    @Override
    public String symbolIdOf(String project, String qualifiedName) throws Exception {
        List<String> candidates = queries.localSymbolIds(project, qualifiedName);
        // Fixed messages: they count the candidates and never echo the name the client sent.
        if (candidates.isEmpty()) {
            throw new UsageException("no symbol has this qualified name; use minos_find_symbols");
        }
        if (candidates.size() > 1) {
            throw new UsageException(candidates.size()
                    + " symbols have this qualified name; use minos_find_symbols and pass a symbolId");
        }
        return candidates.getFirst();
    }

    @Override
    public String findUsages(RelationRequest request) throws Exception {
        return CodeIntelligenceResultRenderer.renderUsages(
                queries.findUsages(request.project(), request.symbolId(), request.limit()), SymbolOutputFormat.JSON);
    }

    @Override
    public String findRelationships(RelationshipOperation operation, RelationRequest request) throws Exception {
        RelationshipKind kind;
        boolean incoming;
        switch (operation) {
            case IMPLEMENTATIONS -> { kind = RelationshipKind.IMPLEMENTS; incoming = true; }
            case CALLERS -> { kind = RelationshipKind.CALLS; incoming = true; }
            case CALLEES -> { kind = RelationshipKind.CALLS; incoming = false; }
            case DEPENDENCIES -> { kind = RelationshipKind.DEPENDS_ON; incoming = false; }
            case DEPENDENTS -> { kind = RelationshipKind.DEPENDS_ON; incoming = true; }
            case RELATED_TESTS -> { kind = RelationshipKind.RELATED_TEST; incoming = true; }
            default -> throw new IllegalStateException("unsupported relationship operation: " + operation);
        }
        CodeEntityRef anchor = new CodeEntityRef(CodeEntityType.SYMBOL, request.symbolId());
        RelationshipSearchCriteria criteria = incoming
                ? RelationshipSearchCriteria.incoming(anchor, Set.of(kind), request.limit())
                : RelationshipSearchCriteria.outgoing(anchor, Set.of(kind), request.limit());
        return CodeIntelligenceResultRenderer.renderRelationships(
                queries.findRelationships(request.project(), criteria),
                queries.relationshipLimitations(request.project(), Set.of(kind)),
                SymbolOutputFormat.JSON);
    }

    @Override
    public String symbolContext(SymbolContextRequest request) throws Exception {
        return searchCode(new SearchRequest(
                request.project(), request.query(), request.qualifiedName(), request.kind(), request.module(), 1,
                request.depth(), DEFAULT_SEARCH_USAGES, DEFAULT_SEARCH_RELATIONSHIPS,
                request.contextLines(), request.maxTokens(), request.includeSource()));
    }

    @Override
    public String snapshotFreshness(SnapshotFreshnessRequest request) throws Exception {
        return SnapshotFreshnessRenderer.render(
                application.snapshotFreshnessService().freshness(request.project(), request.limit()));
    }

    @Override
    public String source(SourceRequest request) throws Exception {
        return CodeSearchRenderer.renderIndexedSource(queries.readIndexedSource(
                request.project(), request.fileId(), request.startLine(), request.endLine(), request.maxTokens()));
    }

    /** The root comes from the registry: the project is not walked, only its Git repository is opened. */
    @Override
    public String gitActivity(GitActivityRequest request) throws Exception {
        Path root = Path.of(projects.inspectStatus(request.project()).rootPath());
        ActivityQuery query = new ActivityQuery(Instant.now().minus(Duration.ofDays(request.days())),
                request.maxCommits(), request.maxFiles(), request.zoneDepth());
        return GitActivityRenderer.renderWithoutIdentity(analyzed(root, query));
    }

    private ActivityReport analyzed(Path root, ActivityQuery query) throws Exception {
        try {
            return new LocalProjectGitQuery(application).analyze(root, query);
        } catch (UnsupportedObjectFormatException refusal) {
            throw new McpClientFailure.GitObjectFormatUnsupported(refusal);
        } catch (IOException | IllegalArgumentException failure) {
            // The two types the Git adapter refuses a repository with; any other failure stays an internal one.
            if (Thread.currentThread().isInterrupted()) throw failure;
            throw new McpClientFailure.GitActivityUnreadable(failure);
        }
    }

    @Override
    public String moduleContext(String project, String module) throws Exception {
        return ArchitectureResultRenderer.renderModule(
                application.architectureQuery().getModuleContext(project, module), SymbolOutputFormat.JSON);
    }

    @Override
    public String architecture(String project) throws Exception {
        return ArchitectureResultRenderer.render(
                application.architectureQuery().getArchitectureIntelligence(project), SymbolOutputFormat.JSON);
    }

    @Override
    public String architectureGraph(ArchitectureGraphRequest request) throws Exception {
        String format = request.format();
        if ("json".equals(format)) {
            return request.module() == null ? architecture(request.project()) : moduleContext(request.project(), request.module());
        }
        // One project context load per graph, with or without a module (AUD-PERF-05).
        ArchitectureModuleSelection selection = request.module() == null ? null : application.architectureQuery()
                .getArchitectureIntelligenceForModule(request.project(), request.module());
        ArchitectureIntelligenceView view = selection == null
                ? application.architectureQuery().getArchitectureIntelligence(request.project())
                : selection.view();
        String moduleId = selection == null ? null : selection.moduleId();
        ArchitectureResultRenderer.GraphFormat graphFormat = switch (format) {
            case "mermaid" -> ArchitectureResultRenderer.GraphFormat.MERMAID;
            case "dot" -> ArchitectureResultRenderer.GraphFormat.DOT;
            default -> throw new UsageException("unsupported architecture graph format: " + format);
        };
        return ArchitectureResultRenderer.renderGraph(view, moduleId, graphFormat);
    }

    @Override
    public String impact(ImpactRequest request) throws Exception {
        return ImpactResultRenderer.render(
                application.impactQuery().analyzeImpact(
                        request.project(), new ImpactAnalysisRequest(request.symbolId(), request.depth(), request.limit())),
                SymbolOutputFormat.JSON);
    }

    @Override
    public String programGraph(ProgramGraphRequest request) throws Exception {
        return AdvancedAnalysisResultRenderer.renderProgramGraph(
                application.programGraphService().getGraph(request.project(), request.maxNodes(), request.maxEdges()),
                MinosMcpTools.MAX_RESULT_BYTES);
    }

    @Override
    public String changeImpact(ChangeImpactToolRequest request) throws Exception {
        try {
            return ChangeImpactResultRenderer.render(
                    application.changeImpactQuery().analyzeChangeImpact(request.project(), request.bounds()),
                    SymbolOutputFormat.JSON);
        } catch (ChangedFilesUnavailableException unavailable) {
            throw new McpClientFailure.ChangedFilesRequired(unavailable);
        }
    }

    @Override
    public String impactV2(ImpactRequest request) throws Exception {
        return AdvancedAnalysisResultRenderer.renderAdvancedImpact(
                application.advancedImpactService().analyze(
                        request.project(), new ImpactAnalysisRequest(request.symbolId(), request.depth(), request.limit())));
    }

    @Override
    public String securityPaths(SecurityRequest request) throws Exception {
        return AdvancedAnalysisResultRenderer.renderSecurity(
                application.securityAnalysisService().analyze(
                        request.project(),
                        new SecurityAnalysisService.SecurityRequest(request.sourceNodeId(), request.depth(), request.limit())));
    }

    @Override
    public String semanticIndexStatus(String project) throws Exception {
        return SemanticAnalysisResultRenderer.renderIndexStatus(application.semanticIndexService().status(project));
    }

    @Override
    public String semanticSearch(SemanticSearchRequest request) throws Exception {
        return SemanticAnalysisResultRenderer.renderSemantic(application.semanticSearchService().search(
                request.project(), new SemanticSearchService.SearchRequest(
                        request.query(), request.limit(), request.minimumScore())));
    }

    @Override
    public String hybridSearch(HybridSearchRequest request) throws Exception {
        return SemanticAnalysisResultRenderer.renderHybrid(application.hybridSearchService().search(
                request.project(), new HybridSearchService.HybridRequest(
                        request.query(), request.limit(), request.minimumScore())));
    }

    @Override
    public String hybridContext(HybridContextRequest request) throws Exception {
        return SemanticAnalysisResultRenderer.renderContext(application.hybridContextBuilder().build(
                request.project(), new HybridContextBuilder.ContextRequest(
                        request.query(), request.maxDocuments(), request.maxTokens(), request.maxTokensPerDocument())));
    }

    @Override
    public String searchDocuments(DocumentSearchRequest request) throws Exception {
        DocumentSearchService.DocumentRequest documents = DocumentSearchService.DocumentRequest.of(
                request.query(), request.scope(), request.limit());
        try {
            return SemanticAnalysisResultRenderer.renderDocumentSearch(
                    application.documentSearchService().search(request.project(), documents));
        } catch (UnreadableRegistryException registry) {
            throw registry;
        } catch (IOException refusal) {
            throw new McpClientFailure.DocumentsUnsearchable(refusal);
        }
    }

    @Override
    public String runtimeSessions(RuntimeSessionsRequest request) throws Exception {
        return RuntimeIntelligenceRenderer.renderSessions(
                application.runtimeIntelligenceService().listSessions(request.project(), request.limit()));
    }

    @Override
    public String runtimeReport(RuntimeReportRequest request) throws Exception {
        return RuntimeIntelligenceRenderer.renderReport(
                application.runtimeIntelligenceService().report(
                        request.project(), request.sessionId(), request.limit()));
    }

    @Override
    public String runtimeSymbol(RuntimeSymbolRequest request) throws Exception {
        return RuntimeIntelligenceRenderer.renderSymbol(
                application.runtimeIntelligenceService().symbolReport(
                        request.project(), request.symbolId(), request.sessionId(), request.limit()));
    }

    @Override
    public String teamTenant() throws Exception {
        return HostedControlPlaneRenderer.renderTenant(hosted().tenant(hostedToken()));
    }

    @Override
    public String teamWorkspaces() throws Exception {
        return HostedControlPlaneRenderer.renderWorkspaces(hosted().listWorkspaces(hostedToken()));
    }

    @Override
    public String teamWorkspace(String workspaceId) throws Exception {
        return HostedControlPlaneRenderer.renderWorkspace(hosted().workspace(hostedToken(), parseUuid(workspaceId)));
    }

    @Override
    public String teamMembers() throws Exception {
        return HostedControlPlaneRenderer.renderMembers(hosted().listMembers(hostedToken()));
    }

    @Override
    public String teamAudit(int limit) throws Exception {
        return HostedControlPlaneRenderer.renderAudit(hosted().audit(hostedToken(), limit));
    }

    private TeamControlPlane hosted() {
        return application.teamControlPlane()
                .orElseThrow(() -> new McpClientFailure.TeamModeDisabled("MINOS team mode is disabled"));
    }

    private String hostedToken() {
        String token = hostedBearerToken.get();
        if (token == null || token.isBlank()) {
            throw new McpClientFailure.TeamTokenRequired("MINOS_TEAM_TOKEN is required for hosted MCP tools");
        }
        return token.trim();
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new UsageException("workspaceId must be a UUID");
        }
    }

    /**
     * The provider profiles of a status answer: static profiles whose runtime state is not inspected. The MCP is
     * read-only (ADR 0017): asking a runtime may extract, hash, write or start a process, so it is left to
     * {@code minos providers} and {@code minos doctor}.
     */
    private List<Map<String, Object>> providerProfiles() {
        return providerPlatform.listStaticProfiles().stream().map(value -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", value.id());
            map.put("version", value.version());
            map.put("languages", value.languages());
            map.put("buildSystems", value.buildSystems());
            map.put("capabilities", value.capabilities());
            map.put("conformanceScorePercent", value.conformanceScorePercent());
            map.put("limitations", value.limitations());
            map.put("runtimeState", value.runtimeState());
            map.put("runtimeDiagnostics", value.runtimeDiagnostics());
            return Collections.unmodifiableMap(map);
        }).toList();
    }

    private static SymbolSearchCriteria symbolCriteria(String query, String qualifiedName, String kind, String module, int limit) {
        return new SymbolSearchCriteria(query, qualifiedName, parseKind(kind), module, limit);
    }

    private static SymbolKind parseKind(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return SymbolKind.valueOf(value.toUpperCase(java.util.Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            // Fixed message: it names the argument and never echoes the value the client sent.
            throw new UsageException("unsupported value for MCP argument kind");
        }
    }

    static SearchRequest searchDefaults(
            String project, String query, String qualifiedName, String kind, String module,
            Integer limit, Integer depth, Integer usages, Integer relationships,
            Integer contextLines, Integer maxTokens, boolean includeSource
    ) {
        return new SearchRequest(
                project, query, qualifiedName, kind, module,
                limit == null ? DEFAULT_SEARCH_LIMIT : limit,
                depth == null ? DEFAULT_SEARCH_DEPTH : depth,
                usages == null ? DEFAULT_SEARCH_USAGES : usages,
                relationships == null ? DEFAULT_SEARCH_RELATIONSHIPS : relationships,
                contextLines == null ? DEFAULT_CONTEXT_LINES : contextLines,
                maxTokens == null ? DEFAULT_MAX_TOKENS : maxTokens,
                includeSource);
    }

    static SymbolSearchRequest symbolDefaults(
            String project, String query, String qualifiedName, String kind, String module, Integer limit
    ) {
        return new SymbolSearchRequest(project, query, qualifiedName, kind, module,
                limit == null ? DEFAULT_SYMBOL_LIMIT : limit);
    }

    static RelationRequest relationDefaults(String project, String symbolId, Integer limit) {
        return new RelationRequest(project, symbolId, limit == null ? DEFAULT_SYMBOL_LIMIT : limit);
    }

    static SymbolContextRequest symbolContextDefaults(
            String project, String query, String qualifiedName, String kind, String module,
            Integer depth, Integer contextLines, Integer maxTokens, boolean includeSource
    ) {
        return new SymbolContextRequest(
                project, query, qualifiedName, kind, module,
                depth == null ? DEFAULT_SEARCH_DEPTH : depth,
                contextLines == null ? DEFAULT_CONTEXT_LINES : contextLines,
                maxTokens == null ? DEFAULT_MAX_TOKENS : maxTokens,
                includeSource);
    }

    static SnapshotFreshnessRequest snapshotFreshnessDefaults(String project, Integer limit) {
        return new SnapshotFreshnessRequest(project, limit == null ? DEFAULT_CHANGED_FILES : limit);
    }

    static SourceRequest sourceDefaults(
            String project, String fileId, Integer startLine, Integer endLine, Integer maxTokens
    ) {
        return new SourceRequest(
                project, fileId,
                startLine == null ? 1 : startLine,
                endLine == null ? Integer.MAX_VALUE : endLine,
                maxTokens == null ? DEFAULT_MAX_TOKENS : maxTokens);
    }

    static GitActivityRequest gitActivityDefaults(
            String project, Integer days, Integer maxCommits, Integer maxFiles, Integer zoneDepth
    ) {
        return new GitActivityRequest(
                project,
                days == null ? GitActivityLimits.DEFAULT_DAYS : days,
                maxCommits == null ? GitActivityLimits.DEFAULT_COMMITS : maxCommits,
                maxFiles == null ? GitActivityLimits.DEFAULT_FILES : maxFiles,
                zoneDepth == null ? GitActivityLimits.DEFAULT_ZONE_DEPTH : zoneDepth);
    }

    static ImpactRequest impactDefaults(String project, String symbolId, Integer depth, Integer limit) {
        return new ImpactRequest(project, symbolId,
                depth == null ? DEFAULT_IMPACT_DEPTH : depth,
                limit == null ? DEFAULT_IMPACT_LIMIT : limit);
    }

    static ProgramGraphRequest programGraphDefaults(String project, Integer maxNodes, Integer maxEdges) {
        return new ProgramGraphRequest(
                project,
                maxNodes == null ? DEFAULT_PROGRAM_GRAPH_NODES : maxNodes,
                maxEdges == null ? DEFAULT_PROGRAM_GRAPH_EDGES : maxEdges);
    }

    static SecurityRequest securityDefaults(String project, String sourceNodeId, Integer depth, Integer limit) {
        return new SecurityRequest(
                project, sourceNodeId,
                depth == null ? DEFAULT_SECURITY_DEPTH : depth,
                limit == null ? DEFAULT_SECURITY_LIMIT : limit);
    }

    static SemanticSearchRequest semanticDefaults(String project, String query, Integer limit, Double minimumScore) {
        return new SemanticSearchRequest(
                project, query,
                limit == null ? DEFAULT_SEMANTIC_LIMIT : limit,
                minimumScore == null ? 0.0 : minimumScore);
    }

    static HybridSearchRequest hybridDefaults(String project, String query, Integer limit, Double minimumScore) {
        return new HybridSearchRequest(
                project, query,
                limit == null ? DEFAULT_HYBRID_LIMIT : limit,
                minimumScore == null ? 0.0 : minimumScore);
    }

    static DocumentSearchRequest documentSearchDefaults(String project, String query, String scope, Integer limit) {
        return new DocumentSearchRequest(
                project, query, scope, limit == null ? DocumentSearchService.DEFAULT_RESULTS : limit);
    }

    static HybridContextRequest hybridContextDefaults(
            String project, String query, Integer maxDocuments, Integer maxTokens, Integer maxTokensPerDocument
    ) {
        int totalTokens = maxTokens == null ? DEFAULT_HYBRID_CONTEXT_TOKENS : maxTokens;
        return new HybridContextRequest(
                project, query,
                maxDocuments == null ? DEFAULT_HYBRID_CONTEXT_DOCUMENTS : maxDocuments,
                totalTokens,
                // The default per-document cap never exceeds the total budget: a client that only lowers
                // maxTokens (the schema allows 128 and up) must not be refused by a default it did not choose.
                maxTokensPerDocument == null
                        ? Math.min(DEFAULT_HYBRID_CONTEXT_DOCUMENT_TOKENS, totalTokens)
                        : maxTokensPerDocument);
    }

    static RuntimeSessionsRequest runtimeSessionsDefaults(String project, Integer limit) {
        return new RuntimeSessionsRequest(project, limit == null ? DEFAULT_RUNTIME_LIMIT : limit);
    }

    static RuntimeReportRequest runtimeReportDefaults(String project, String sessionId, Integer limit) {
        return new RuntimeReportRequest(project, sessionId, limit == null ? DEFAULT_RUNTIME_LIMIT : limit);
    }

    static RuntimeSymbolRequest runtimeSymbolDefaults(
            String project, String symbolId, String sessionId, Integer limit
    ) {
        return new RuntimeSymbolRequest(
                project, symbolId, sessionId, limit == null ? DEFAULT_RUNTIME_LIMIT : limit);
    }
}
