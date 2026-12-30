package com.minos.mcp;

import com.minos.application.GitActivityLimits;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.mcp.McpToolArguments.optionalInteger;
import static com.minos.mcp.McpToolArguments.requiredProject;
import static com.minos.mcp.McpToolDefinition.tool;
import static com.minos.mcp.McpToolSchemas.gitActivitySchema;

/** The tool that reads the Git history of a project. */
final class McpGitTools {

    private final MinosMcpBackend backend;

    McpGitTools(MinosMcpBackend backend) {
        this.backend = Objects.requireNonNull(backend, "backend");
    }

    List<McpToolDefinition> definitions() {
        return List.of(
                tool("minos_git_activity", "Read the recent Git history of a project: its repository, its commits with their subject line and changed paths, and its most changed files and directory zones. These are counts of changes, never an importance. No author name or address is returned, only the number of distinct authors of a file; a subject line is free text written by a contributor.", gitActivitySchema(), args ->
                        backend.gitActivity(gitActivityRequest(args)))
        );
    }

    private static MinosMcpBackend.GitActivityRequest gitActivityRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.gitActivityDefaults(
                requiredProject(args), optionalInteger(args, "days", 1, GitActivityLimits.MAX_DAYS),
                optionalInteger(args, "maxCommits", 1, GitActivityLimits.MAX_COMMITS),
                optionalInteger(args, "maxFiles", 1, GitActivityLimits.MAX_FILES),
                optionalInteger(args, "zoneDepth", 1, GitActivityLimits.MAX_ZONE_DEPTH));
    }
}
