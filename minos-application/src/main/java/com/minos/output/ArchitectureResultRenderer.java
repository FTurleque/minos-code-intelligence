package com.minos.output;

import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureModule;
import com.minos.architecture.ArchitectureModuleContext;
import com.minos.architecture.ArchitectureModuleDependency;
import com.minos.domain.Evidence;
import com.minos.domain.registry.DegradedEntry;
import com.minos.output.json.DeterministicJson;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

/** Deterministic transport-neutral rendering of M6 architecture intelligence. */
public final class ArchitectureResultRenderer {

    public enum GraphFormat {
        MERMAID,
        DOT
    }

    private ArchitectureResultRenderer() {
    }

    public static String render(ArchitectureIntelligenceView view, SymbolOutputFormat format) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(format, "format");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("projectId", view.projectId());
        map.put("projectName", view.projectName());
        map.put("snapshotId", view.snapshotId());
        map.put("nature", view.nature().name());
        map.put("languages", view.overview().languages());
        map.put("buildSystems", view.overview().buildSystems());
        map.put("moduleCount", view.overview().moduleCount());
        map.put("localSymbolCount", view.overview().localSymbolCount());
        map.put("externalSymbolCount", view.overview().externalSymbolCount());
        map.put("relationshipCount", view.overview().relationshipCount());
        Map<String, Object> dependencies = new LinkedHashMap<>();
        dependencies.put("total", view.dependencies().totalDependencyCount());
        dependencies.put("interModule", view.dependencies().interModuleDependencyCount());
        dependencies.put("intraModule", view.dependencies().intraModuleDependencyCount());
        dependencies.put("unassigned", view.dependencies().unassignedDependencyCount());
        dependencies.put("moduleEdges", view.dependencies().moduleEdgeCount());
        map.put("dependencies", dependencies);
        map.put("topIncomingModuleIds", view.centrality().topIncomingModuleIds());
        map.put("topOutgoingModuleIds", view.centrality().topOutgoingModuleIds());
        map.put("technologies", view.technologies().technologies().stream().map(value -> value.name()).toList());
        map.put("modules", view.overview().modules().stream().map(ArchitectureResultRenderer::moduleMap).toList());
        map.put("moduleDependencies", dependencyMaps(view));
        map.put("limitations", view.dependencies().limitations());
        if (format == SymbolOutputFormat.JSON) {
            return DeterministicJson.render(map);
        }
        return String.join("\n",
                "project: " + DegradedEntry.printable(view.projectName()) + " (" + view.projectId() + ")",
                "snapshot: " + view.snapshotId(),
                "modules: " + view.overview().moduleCount(),
                "languages: " + view.overview().languages(),
                "buildSystems: " + view.overview().buildSystems(),
                "symbols: local=" + view.overview().localSymbolCount() + ", external=" + view.overview().externalSymbolCount(),
                "relationships: " + view.overview().relationshipCount(),
                "dependencies: total=" + view.dependencies().totalDependencyCount()
                        + ", inter=" + view.dependencies().interModuleDependencyCount()
                        + ", intra=" + view.dependencies().intraModuleDependencyCount()
                        + ", unassigned=" + view.dependencies().unassignedDependencyCount(),
                "moduleEdges: " + view.dependencies().moduleEdgeCount(),
                "topIncomingModules: " + view.centrality().topIncomingModuleIds(),
                "topOutgoingModules: " + view.centrality().topOutgoingModuleIds(),
                "technologies: " + view.technologies().technologies().stream().map(value -> value.name()).toList(),
                "limitations: " + view.dependencies().limitations()
        );
    }

    public static String renderModule(ArchitectureModuleContext context, SymbolOutputFormat format) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(format, "format");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("projectId", context.projectId());
        map.put("snapshotId", context.snapshotId());
        map.put("nature", context.nature().name());
        map.put("module", moduleMap(context.module()));
        map.put("incomingModuleEdgeCount", context.incomingModuleEdgeCount());
        map.put("outgoingModuleEdgeCount", context.outgoingModuleEdgeCount());
        map.put("incomingDependencyCount", context.concentration().incomingDependencyCount());
        map.put("outgoingDependencyCount", context.concentration().outgoingDependencyCount());
        map.put("incomingRank", context.centrality().incomingRank());
        map.put("outgoingRank", context.centrality().outgoingRank());
        map.put("technologies", context.technologies().stream().map(value -> value.name()).toList());
        if (format == SymbolOutputFormat.JSON) {
            return DeterministicJson.render(map);
        }
        return String.join("\n",
                "module: " + shownName(context.module(), DegradedEntry::printable) + " (" + context.module().id() + ")",
                "path: " + context.module().relativePath(),
                "snapshot: " + context.snapshotId(),
                "symbols: " + context.module().symbolCount(),
                "incomingModuleEdges: " + context.incomingModuleEdgeCount(),
                "outgoingModuleEdges: " + context.outgoingModuleEdgeCount(),
                "incomingDependencies: " + context.concentration().incomingDependencyCount(),
                "outgoingDependencies: " + context.concentration().outgoingDependencyCount(),
                "incomingRank: " + context.centrality().incomingRank(),
                "outgoingRank: " + context.centrality().outgoingRank(),
                "technologies: " + context.technologies().stream().map(value -> value.name()).toList()
        );
    }

    public static String renderGraph(
            ArchitectureIntelligenceView view,
            String moduleId,
            GraphFormat format
    ) {
        return renderGraph(view, moduleId, format, UnaryOperator.identity());
    }

    /**
     * The graph of {@link #renderGraph} for an output written on a terminal: the name of the project, which its root
     * module also bears, carries no control sequence. The graph of {@link #renderGraph} keeps the original name.
     */
    public static String renderTerminalGraph(
            ArchitectureIntelligenceView view,
            String moduleId,
            GraphFormat format
    ) {
        return renderGraph(view, moduleId, format, DegradedEntry::printable);
    }

    private static String renderGraph(
            ArchitectureIntelligenceView view,
            String moduleId,
            GraphFormat format,
            UnaryOperator<String> projectName
    ) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(format, "format");
        GraphSelection selection = selectGraph(view, moduleId);
        return switch (format) {
            case MERMAID -> renderMermaid(view, selection, projectName);
            case DOT -> renderDot(view, selection, projectName);
        };
    }

    /** The name of a module as shown: the root module bears the name of the project, so it follows the same rule. */
    private static String shownName(ArchitectureModule module, UnaryOperator<String> projectName) {
        return module.relativePath().isBlank() ? projectName.apply(module.name()) : module.name();
    }

    private static GraphSelection selectGraph(ArchitectureIntelligenceView view, String moduleId) {
        List<ArchitectureModuleDependency> orderedEdges = view.dependencies().dependencies().stream()
                .sorted(Comparator.comparing(ArchitectureModuleDependency::sourceModuleId)
                        .thenComparing(ArchitectureModuleDependency::targetModuleId)
                        .thenComparing(ArchitectureModuleDependency::id))
                .toList();

        Set<String> includedIds = new LinkedHashSet<>();
        List<ArchitectureModuleDependency> edges = new ArrayList<>();
        if (moduleId == null) {
            view.overview().modules().forEach(module -> includedIds.add(module.id()));
            edges.addAll(orderedEdges);
        } else {
            includedIds.add(moduleId);
            for (ArchitectureModuleDependency edge : orderedEdges) {
                if (moduleId.equals(edge.sourceModuleId()) || moduleId.equals(edge.targetModuleId())) {
                    edges.add(edge);
                    includedIds.add(edge.sourceModuleId());
                    includedIds.add(edge.targetModuleId());
                }
            }
        }

        List<ArchitectureModule> modules = view.overview().modules().stream()
                .filter(module -> includedIds.contains(module.id()))
                .sorted(Comparator.comparing(ArchitectureModule::relativePath)
                        .thenComparing(ArchitectureModule::name)
                        .thenComparing(ArchitectureModule::id))
                .toList();
        return new GraphSelection(modules, List.copyOf(edges));
    }

    private static String renderMermaid(ArchitectureIntelligenceView view, GraphSelection selection,
                                        UnaryOperator<String> projectName) {
        Map<String, String> aliases = aliases(selection.modules());
        StringBuilder result = new StringBuilder();
        result.append("flowchart LR\n");
        result.append("  %% MINOS project: ").append(mermaidComment(projectName.apply(view.projectName())))
                .append(" | snapshot: ").append(mermaidComment(view.snapshotId())).append('\n');
        for (String limitation : view.dependencies().limitations()) {
            result.append("  %% limitation: ").append(mermaidComment(limitation)).append('\n');
        }
        for (ArchitectureModule module : selection.modules()) {
            // The line break is markup of MINOS: it is inserted after the texts of the repository are escaped.
            String label = module.relativePath().isBlank()
                    ? mermaidText(shownName(module, projectName))
                    : mermaidText(module.name()) + "<br/>" + mermaidText(module.relativePath());
            result.append("  ").append(aliases.get(module.id()))
                    .append("[\"").append(label).append("\"]\n");
        }
        for (ArchitectureModuleDependency edge : selection.edges()) {
            result.append("  ").append(aliases.get(edge.sourceModuleId()))
                    .append(" -->|\"").append(edge.dependencyCount()).append(" deps\"| ")
                    .append(aliases.get(edge.targetModuleId())).append('\n');
        }
        return result.toString().stripTrailing();
    }

    private static String renderDot(ArchitectureIntelligenceView view, GraphSelection selection,
                                    UnaryOperator<String> projectName) {
        StringBuilder result = new StringBuilder();
        result.append("digraph minos_architecture {\n");
        for (String limitation : view.dependencies().limitations()) {
            result.append("  // limitation: ").append(dotText(limitation)).append('\n');
        }
        result.append("  graph [label=\"").append(dotText(projectName.apply(view.projectName())))
                .append(" @ ").append(dotText(view.snapshotId()))
                .append("\", labelloc=\"t\", rankdir=\"LR\"];\n");
        result.append("  node [shape=box];\n");
        for (ArchitectureModule module : selection.modules()) {
            String label = module.relativePath().isBlank()
                    ? shownName(module, projectName)
                    : module.name() + "\n" + module.relativePath();
            result.append("  \"").append(dotText(module.id())).append("\" [label=\"")
                    .append(dotText(label)).append("\"];\n");
        }
        for (ArchitectureModuleDependency edge : selection.edges()) {
            result.append("  \"").append(dotText(edge.sourceModuleId())).append("\" -> \"")
                    .append(dotText(edge.targetModuleId())).append("\" [label=\"")
                    .append(edge.dependencyCount()).append(" deps\"];\n");
        }
        result.append('}');
        return result.toString();
    }

    private static Map<String, String> aliases(List<ArchitectureModule> modules) {
        Map<String, String> aliases = new LinkedHashMap<>();
        for (int index = 0; index < modules.size(); index++) {
            aliases.put(modules.get(index).id(), "m" + index);
        }
        return aliases;
    }

    private static List<Map<String, Object>> dependencyMaps(ArchitectureIntelligenceView view) {
        Map<String, ArchitectureModule> modulesById = new LinkedHashMap<>();
        view.overview().modules().forEach(module -> modulesById.put(module.id(), module));
        return view.dependencies().dependencies().stream()
                .sorted(Comparator.comparing(ArchitectureModuleDependency::sourceModuleId)
                        .thenComparing(ArchitectureModuleDependency::targetModuleId)
                        .thenComparing(ArchitectureModuleDependency::id))
                .map(edge -> dependencyMap(edge, modulesById))
                .toList();
    }

    private static Map<String, Object> dependencyMap(
            ArchitectureModuleDependency edge,
            Map<String, ArchitectureModule> modulesById
    ) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", edge.id());
        map.put("sourceModuleId", edge.sourceModuleId());
        map.put("sourceModuleName", moduleName(modulesById, edge.sourceModuleId()));
        map.put("targetModuleId", edge.targetModuleId());
        map.put("targetModuleName", moduleName(modulesById, edge.targetModuleId()));
        map.put("dependencyCount", edge.dependencyCount());
        map.put("sourceSymbolCount", edge.sourceSymbolCount());
        map.put("targetSymbolCount", edge.targetSymbolCount());
        map.put("sampleDependencyIds", edge.sampleDependencyIds());
        map.put("nature", edge.nature().name());
        map.put("confidence", edge.confidence());
        map.put("evidence", edge.evidence().stream().map(ArchitectureResultRenderer::evidenceMap).toList());
        return map;
    }

    private static String moduleName(Map<String, ArchitectureModule> modulesById, String moduleId) {
        ArchitectureModule module = modulesById.get(moduleId);
        return module == null ? null : module.name();
    }

    private static Map<String, Object> evidenceMap(Evidence evidence) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", evidence.type().name());
        map.put("description", evidence.description());
        map.put("weight", evidence.weight());
        return map;
    }

    private static Map<String, Object> moduleMap(ArchitectureModule module) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", module.id());
        map.put("name", module.name());
        map.put("relativePath", module.relativePath());
        map.put("buildSystems", module.buildSystems());
        map.put("languages", module.languages());
        map.put("sourceRootCount", module.sourceRootCount());
        map.put("symbolCount", module.symbolCount());
        map.put("namespaceCount", module.namespaceCount());
        return map;
    }

    /** The text of a label: {@code &} first, otherwise the entities produced next would be escaped again. */
    private static String mermaidText(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("|", "&#124;")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    /** The text of a comment line: never the sequence {@code %%{}, which opens a Mermaid directive. */
    private static String mermaidComment(String value) {
        return mermaidText(value).replace("%{", "% {");
    }

    private static String dotText(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", " ")
                .replace("\n", "\\n");
    }

    private record GraphSelection(
            List<ArchitectureModule> modules,
            List<ArchitectureModuleDependency> edges
    ) {
        private GraphSelection {
            modules = List.copyOf(modules);
            edges = List.copyOf(edges);
        }
    }
}
