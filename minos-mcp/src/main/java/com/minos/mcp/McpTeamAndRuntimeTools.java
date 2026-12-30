package com.minos.mcp;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.mcp.McpToolArguments.ARG_LIMIT;
import static com.minos.mcp.McpToolArguments.SYMBOL_ID_SOURCE;
import static com.minos.mcp.McpToolArguments.optionalInteger;
import static com.minos.mcp.McpToolArguments.optionalString;
import static com.minos.mcp.McpToolArguments.required;
import static com.minos.mcp.McpToolArguments.requiredProject;
import static com.minos.mcp.McpToolArguments.symbolDesignation;
import static com.minos.mcp.McpToolArguments.symbolId;
import static com.minos.mcp.McpToolDefinition.tool;
import static com.minos.mcp.McpToolSchemas.emptySchema;
import static com.minos.mcp.McpToolSchemas.runtimeReportSchema;
import static com.minos.mcp.McpToolSchemas.runtimeSessionsSchema;
import static com.minos.mcp.McpToolSchemas.runtimeSymbolSchema;
import static com.minos.mcp.McpToolSchemas.teamAuditSchema;
import static com.minos.mcp.McpToolSchemas.teamWorkspaceSchema;

/** The read-only tools of the team mode and of the imported runtime observations. */
final class McpTeamAndRuntimeTools {

    private final MinosMcpBackend backend;

    McpTeamAndRuntimeTools(MinosMcpBackend backend) {
        this.backend = Objects.requireNonNull(backend, "backend");
    }

    List<McpToolDefinition> definitions() {
        return List.of(
                tool("minos_runtime_sessions", "List immutable partial runtime observation sessions and their active-snapshot alignment.", runtimeSessionsSchema(), args ->
                        backend.runtimeSessions(runtimeSessionsRequest(args))),
                tool("minos_runtime_report", "Read the observed symbol ratio, covered line count, hot paths and calls of the imported runtime sessions; absence never proves non-execution.", runtimeReportSchema(), args ->
                        backend.runtimeReport(runtimeReportRequest(args))),
                tool("minos_runtime_symbol", "Read partial runtime observations for one static symbol without claiming exhaustive execution." + SYMBOL_ID_SOURCE, runtimeSymbolSchema(), args ->
                        backend.runtimeSymbol(runtimeSymbolRequest(args))),
                tool("minos_team_tenant", "Read the authenticated tenant summary. Authentication comes only from MINOS_TEAM_TOKEN.", emptySchema(), args ->
                        backend.teamTenant()),
                tool("minos_team_workspaces", "List tenant-isolated shared workspaces without exposing credentials.", emptySchema(), args ->
                        backend.teamWorkspaces()),
                tool("minos_team_workspace", "Read one workspace and its exact project/snapshot bindings in the authenticated tenant.", teamWorkspaceSchema(), args ->
                        backend.teamWorkspace(required(args, "workspaceId", McpArgumentBounds.HANDLE_MAX_UTF8_BYTES))),
                tool("minos_team_members", "List tenant members, roles and permissions for the authenticated tenant.", emptySchema(), args ->
                        backend.teamMembers()),
                tool("minos_team_audit", "Read a bounded newest-first view of the authenticated tenant audit chain.", teamAuditSchema(), args ->
                        backend.teamAudit(teamAuditLimit(args)))
        );
    }

    private static MinosMcpBackend.RuntimeSessionsRequest runtimeSessionsRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.runtimeSessionsDefaults(
                requiredProject(args), optionalInteger(args, ARG_LIMIT, 1, 128));
    }

    private static MinosMcpBackend.RuntimeReportRequest runtimeReportRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.runtimeReportDefaults(
                requiredProject(args), optionalString(args, "sessionId", McpArgumentBounds.HANDLE_MAX_UTF8_BYTES),
                optionalInteger(args, ARG_LIMIT, 1, 1000));
    }

    private MinosMcpBackend.RuntimeSymbolRequest runtimeSymbolRequest(Map<String, Object> args) throws Exception {
        String project = requiredProject(args);
        McpToolArguments.SymbolDesignation symbol = symbolDesignation(args);
        String sessionId = optionalString(args, "sessionId", McpArgumentBounds.HANDLE_MAX_UTF8_BYTES);
        Integer limit = optionalInteger(args, ARG_LIMIT, 1, 1000);
        return MinosApplicationMcpBackend.runtimeSymbolDefaults(project, symbolId(backend, project, symbol), sessionId, limit);
    }

    private static int teamAuditLimit(Map<String, Object> args) {
        Integer value = optionalInteger(args, ARG_LIMIT, 1, 10_000);
        return value == null ? 200 : value;
    }
}
