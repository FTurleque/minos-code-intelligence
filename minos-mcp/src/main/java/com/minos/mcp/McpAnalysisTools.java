package com.minos.mcp;

import com.minos.diagnostics.UsageException;
import com.minos.impact.ChangeImpactRequest;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static com.minos.mcp.McpToolArguments.ARG_LIMIT;
import static com.minos.mcp.McpToolArguments.ARG_MODULE;
import static com.minos.mcp.McpToolArguments.SYMBOL_ID_SOURCE;
import static com.minos.mcp.McpToolArguments.optionalInteger;
import static com.minos.mcp.McpToolArguments.optionalModule;
import static com.minos.mcp.McpToolArguments.optionalString;
import static com.minos.mcp.McpToolArguments.optionalStrings;
import static com.minos.mcp.McpToolArguments.required;
import static com.minos.mcp.McpToolArguments.requiredProject;
import static com.minos.mcp.McpToolArguments.stringValue;
import static com.minos.mcp.McpToolArguments.symbolDesignation;
import static com.minos.mcp.McpToolArguments.symbolId;
import static com.minos.mcp.McpToolDefinition.tool;
import static com.minos.mcp.McpToolSchemas.architectureGraphSchema;
import static com.minos.mcp.McpToolSchemas.changeImpactSchema;
import static com.minos.mcp.McpToolSchemas.impactSchema;
import static com.minos.mcp.McpToolSchemas.moduleSchema;
import static com.minos.mcp.McpToolSchemas.programGraphSchema;
import static com.minos.mcp.McpToolSchemas.projectSchema;
import static com.minos.mcp.McpToolSchemas.securitySchema;

/** The tools that analyse the structure: architecture, impact, program graph and security paths. */
final class McpAnalysisTools {

    private static final Set<String> ARCHITECTURE_GRAPH_FORMATS = Set.of("json", "mermaid", "dot");

    private final MinosMcpBackend backend;

    McpAnalysisTools(MinosMcpBackend backend) {
        this.backend = Objects.requireNonNull(backend, "backend");
    }

    List<McpToolDefinition> definitions() {
        return List.of(
                tool("minos_module_context", "Read the compact architecture context of one module: its identity, languages, build systems and technologies, with counts and ranks of its incoming and outgoing dependencies. The dependency edges are in minos_architecture.", moduleSchema(), args ->
                        backend.moduleContext(requiredProject(args),
                                required(args, ARG_MODULE, McpArgumentBounds.MODULE_NAME_MAX_UTF8_BYTES))),
                tool("minos_architecture", "Read the composed architecture view of a project: modules, technologies, dependency counts, explicit module dependency edges and limitations.", projectSchema(), args ->
                        backend.architecture(requiredProject(args))),
                tool("minos_architecture_graph", "Render the observed inter-module dependency graph as JSON, Mermaid or Graphviz DOT. With a module, Mermaid and DOT keep that module and its direct neighbours, while JSON is the minos_module_context answer, without edges or limitations.", architectureGraphSchema(), args ->
                        backend.architectureGraph(architectureGraphRequest(args))),
                tool("minos_impact", "Estimate direct and indirect potential impact with deterministic explanatory paths and explicit limitations." + SYMBOL_ID_SOURCE, impactSchema(), args ->
                        backend.impact(impactRequest(args))),
                tool("minos_change_impact", "Estimate the potential impact of changed files, and name the tests related to them. Every symbol of a file is a starting point: the changed lines are not mapped to declarations. Without files, it analyzes the files changed since the active snapshot was indexed, for which it reads and hashes the whole project tree; that can take tens of seconds on a large project.", changeImpactSchema(), args ->
                        backend.changeImpact(changeImpactRequest(args))),
                tool("minos_program_graph", "Read the bounded program graph (call, control-flow and data-flow edges, where a provider supplies them) with explicit capabilities, nature, provenance and limitations.", programGraphSchema(), args ->
                        backend.programGraph(programGraphRequest(args))),
                tool("minos_impact_v2", "Enrich minos_impact with bounded call/data-flow paths while reporting baseline and advanced additions separately: the baseline as counts, the additions as a list. The baseline items and their limitations are in minos_impact." + SYMBOL_ID_SOURCE, impactSchema(), args ->
                        backend.impactV2(impactRequest(args))),
                tool("minos_security_paths", "Find bounded observed source-to-sink paths and sanitizers; never claims exhaustive vulnerability presence or absence.", securitySchema(), args ->
                        backend.securityPaths(securityRequest(args)))
        );
    }

    private static MinosMcpBackend.ArchitectureGraphRequest architectureGraphRequest(Map<String, Object> args) {
        String format = stringValue(args.get("format"), "json", "format", McpArgumentBounds.SMALL_TOKEN_MAX_UTF8_BYTES)
                .toLowerCase(Locale.ROOT);
        if (!ARCHITECTURE_GRAPH_FORMATS.contains(format)) {
            throw new UsageException("unsupported architecture graph format: " + format);
        }
        return new MinosMcpBackend.ArchitectureGraphRequest(requiredProject(args), optionalModule(args), format);
    }

    private MinosMcpBackend.ImpactRequest impactRequest(Map<String, Object> args) throws Exception {
        String project = requiredProject(args);
        McpToolArguments.SymbolDesignation symbol = symbolDesignation(args);
        Integer depth = optionalInteger(args, "depth", 1, 32);
        Integer limit = optionalInteger(args, ARG_LIMIT, 1, 10000);
        return MinosApplicationMcpBackend.impactDefaults(project, symbolId(backend, project, symbol), depth, limit);
    }

    private static MinosMcpBackend.ChangeImpactToolRequest changeImpactRequest(Map<String, Object> args) {
        Integer depth = optionalInteger(args, "depth", 1, 32);
        Integer limit = optionalInteger(args, ARG_LIMIT, 1, 10_000);
        return new MinosMcpBackend.ChangeImpactToolRequest(requiredProject(args), new ChangeImpactRequest(
                Optional.ofNullable(optionalStrings(args, "files", ChangeImpactRequest.MAX_FILES,
                        McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES)),
                depth == null ? ChangeImpactRequest.DEFAULT_MAX_DEPTH : depth,
                limit == null ? ChangeImpactRequest.DEFAULT_MAX_RESULTS : limit));
    }

    private static MinosMcpBackend.ProgramGraphRequest programGraphRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.programGraphDefaults(
                requiredProject(args), optionalInteger(args, "maxNodes", 1, 10000),
                optionalInteger(args, "maxEdges", 1, 50000));
    }

    private static MinosMcpBackend.SecurityRequest securityRequest(Map<String, Object> args) {
        return MinosApplicationMcpBackend.securityDefaults(
                requiredProject(args), optionalString(args, "sourceNodeId", McpArgumentBounds.SCIP_SYMBOL_ID_MAX_UTF8_BYTES),
                optionalInteger(args, "depth", 1, 32), optionalInteger(args, ARG_LIMIT, 1, 1000));
    }
}
