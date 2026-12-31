package com.minos.mcp;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.mcp.McpToolArguments.ARG_LIMIT;
import static com.minos.mcp.McpToolArguments.SYMBOL_ID_SOURCE;
import static com.minos.mcp.McpToolArguments.optionalBoolean;
import static com.minos.mcp.McpToolArguments.optionalInteger;
import static com.minos.mcp.McpToolArguments.optionalKind;
import static com.minos.mcp.McpToolArguments.optionalModule;
import static com.minos.mcp.McpToolArguments.optionalQualifiedName;
import static com.minos.mcp.McpToolArguments.required;
import static com.minos.mcp.McpToolArguments.requiredProject;
import static com.minos.mcp.McpToolArguments.requiredQuery;
import static com.minos.mcp.McpToolArguments.symbolDesignation;
import static com.minos.mcp.McpToolArguments.symbolId;
import static com.minos.mcp.McpToolDefinition.tool;
import static com.minos.mcp.McpToolSchemas.relationSchema;
import static com.minos.mcp.McpToolSchemas.sourceSchema;
import static com.minos.mcp.McpToolSchemas.symbolContextSchema;

/** The tools that start from one symbol: its relations, its context and its source. */
final class McpSymbolTools {

    private final MinosMcpBackend backend;

    McpSymbolTools(MinosMcpBackend backend) {
        this.backend = Objects.requireNonNull(backend, "backend");
    }

    List<McpToolDefinition> definitions() {
        return List.of(
                tool("minos_find_usages", "Find resolved usages of a normalized symbol." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findUsages(relationRequest(args))),
                tool("minos_find_implementations", "Find implementations of a normalized symbol." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.IMPLEMENTATIONS, relationRequest(args))),
                tool("minos_find_callers", "Find incoming CALLS relations when the provider exposes them." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.CALLERS, relationRequest(args))),
                tool("minos_find_callees", "Find outgoing CALLS relations when the provider exposes them." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.CALLEES, relationRequest(args))),
                tool("minos_dependencies", "Find outgoing derived DEPENDS_ON relations." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.DEPENDENCIES, relationRequest(args))),
                tool("minos_dependents", "Find incoming derived DEPENDS_ON relations." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.DEPENDENTS, relationRequest(args))),
                tool("minos_related_tests", "Find tests related to a production symbol with MINOS evidence and confidence." + SYMBOL_ID_SOURCE, relationSchema(), args ->
                        backend.findRelationships(MinosMcpBackend.RelationshipOperation.RELATED_TESTS, relationRequest(args))),
                tool("minos_symbol_context", "Build one-root compact context for a symbol query, including bounded usages, relationships and relevant source.", symbolContextSchema(), args ->
                        backend.symbolContext(symbolContextRequest(args))),
                tool("minos_source", "Read lines of one source file that has at least one symbol in the active snapshot, by the fileId another tool returned. The content is the file on the disk now, cut at a token budget: truncated and endLine tell where it stops. Any other file is refused, whether it exists or not.", sourceSchema(), args ->
                        backend.source(sourceRequest(args)))
        );
    }

    private MinosMcpBackend.RelationRequest relationRequest(Map<String, Object> args) throws Exception {
        String project = requiredProject(args);
        McpToolArguments.SymbolDesignation symbol = symbolDesignation(args);
        Integer limit = optionalInteger(args, ARG_LIMIT, 1, 1000);
        return MinosApplicationMcpBackend.relationDefaults(project, symbolId(backend, project, symbol), limit);
    }

    private static MinosMcpBackend.SymbolContextRequest symbolContextRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.symbolContextDefaults(
                requiredProject(args), requiredQuery(args), optionalQualifiedName(args),
                optionalKind(args), optionalModule(args), optionalInteger(args, "depth", 0, 3),
                optionalInteger(args, "contextLines", 0, 50), optionalInteger(args, "maxTokens", 256, 32768),
                optionalBoolean(args, "includeSource", true));
    }

    private static MinosMcpBackend.SourceRequest sourceRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.sourceDefaults(
                requiredProject(args), required(args, "fileId", McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES),
                optionalInteger(args, "startLine", 1, Integer.MAX_VALUE),
                optionalInteger(args, "endLine", 1, Integer.MAX_VALUE),
                optionalInteger(args, "maxTokens", 256, 32768));
    }
}
