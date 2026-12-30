package com.minos.mcp;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.mcp.McpToolArguments.ARG_LIMIT;
import static com.minos.mcp.McpToolArguments.optionalBoolean;
import static com.minos.mcp.McpToolArguments.optionalInteger;
import static com.minos.mcp.McpToolArguments.optionalKind;
import static com.minos.mcp.McpToolArguments.optionalModule;
import static com.minos.mcp.McpToolArguments.optionalQualifiedName;
import static com.minos.mcp.McpToolArguments.requiredProject;
import static com.minos.mcp.McpToolArguments.requiredQuery;
import static com.minos.mcp.McpToolDefinition.tool;
import static com.minos.mcp.McpToolSchemas.emptySchema;
import static com.minos.mcp.McpToolSchemas.projectSchema;
import static com.minos.mcp.McpToolSchemas.searchSchema;
import static com.minos.mcp.McpToolSchemas.snapshotFreshnessSchema;
import static com.minos.mcp.McpToolSchemas.symbolSearchSchema;

/** The tools that list the projects, describe the state of their index and search their code by name. */
final class McpProjectTools {

    private final MinosMcpBackend backend;

    McpProjectTools(MinosMcpBackend backend) {
        this.backend = Objects.requireNonNull(backend, "backend");
    }

    List<McpToolDefinition> definitions() {
        return List.of(
                tool("minos_projects", "List the registered MINOS projects, at most 1000, with their identifier, name, root directory name and index state. Every tool with a project argument takes a listed identifier, or a listed name when it is unique.", emptySchema(), args ->
                        backend.projects()),
                tool("minos_project_structure", "Inspect a registered MINOS project, its detected languages/builds and current index snapshot.", projectSchema(), args ->
                        backend.projectStructure(requiredProject(args))),
                tool("minos_index_status", "Read the active index status and factual last-success metadata known by MINOS.", projectSchema(), args ->
                        backend.indexStatus(requiredProject(args))),
                tool("minos_snapshot_freshness", "Tell whether the files of a project changed on the disk since its active snapshot was indexed: FRESH, STALE with the counts and a sample of the changed files, or UNKNOWN with a reason when they cannot be compared. It reads and hashes the whole project tree, which can take tens of seconds on a large project.", snapshotFreshnessSchema(), args ->
                        backend.snapshotFreshness(snapshotFreshnessRequest(args))),
                tool("minos_search_code", "Build bounded compact code context from normalized MINOS knowledge.", searchSchema(), args ->
                        backend.searchCode(searchRequest(args))),
                tool("minos_find_symbols", "Find normalized symbols in the active project snapshot.", symbolSearchSchema(), args ->
                        backend.findSymbols(symbolSearchRequest(args)))
        );
    }

    private static MinosMcpBackend.SearchRequest searchRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.searchDefaults(
                requiredProject(args), requiredQuery(args), optionalQualifiedName(args),
                optionalKind(args), optionalModule(args), optionalInteger(args, ARG_LIMIT, 1, 20),
                optionalInteger(args, "depth", 0, 3), optionalInteger(args, "usages", 0, 50),
                optionalInteger(args, "relationships", 0, 50), optionalInteger(args, "contextLines", 0, 50),
                optionalInteger(args, "maxTokens", 256, 32768), optionalBoolean(args, "includeSource", true));
    }

    private static MinosMcpBackend.SymbolSearchRequest symbolSearchRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.symbolDefaults(
                requiredProject(args), requiredQuery(args), optionalQualifiedName(args),
                optionalKind(args), optionalModule(args), optionalInteger(args, ARG_LIMIT, 1, 1000));
    }

    private static MinosMcpBackend.SnapshotFreshnessRequest snapshotFreshnessRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.snapshotFreshnessDefaults(
                requiredProject(args), optionalInteger(args, ARG_LIMIT, 1, 1000));
    }
}
