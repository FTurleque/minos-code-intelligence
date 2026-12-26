package com.minos.architecture;

import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.architecture.ArchitectureViolation.Type;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Checks the module graph that the architecture view already computes: it derives no dependency of its own. */
public final class ArchitectureRuleChecker {

    private static final int CYCLE_SAMPLE_LIMIT = 5;

    /**
     * @throws ArchitectureRulesException when a rule names a module that the project does not have: a rule that can
     *                                    never apply is a mistake, not a rule that holds
     */
    public ArchitectureCheckReport check(ArchitectureOverview overview, ArchitectureDependencyGraph graph,
                                         ArchitectureRules rules) {
        Map<String, String> pathById = overview.modules().stream()
                .collect(Collectors.toMap(ArchitectureModule::id, ArchitectureModule::relativePath));
        requireKnownModules(rules, new HashSet<>(pathById.values()));

        Map<ModulePair, ArchitectureModuleDependency> edges = new LinkedHashMap<>();
        graph.dependencies().stream()
                .map(edge -> Map.entry(new ModulePair(
                        pathById.get(edge.sourceModuleId()), pathById.get(edge.targetModuleId())), edge))
                .sorted(Map.Entry.comparingByKey())
                .forEach(edge -> edges.put(edge.getKey(), edge.getValue()));

        List<ArchitectureViolation> violations = new ArrayList<>(forbiddenDependencies(rules, edges));
        if (rules.acyclic()) {
            violations.addAll(cycles(edges));
        }
        return new ArchitectureCheckReport(graph.projectId(), graph.snapshotId(), rules.count(), violations,
                graph.unassignedDependencyCount(), graph.limitations());
    }

    private static void requireKnownModules(ArchitectureRules rules, Set<String> paths) {
        for (ForbiddenDependency rule : rules.forbidden()) {
            for (String module : List.of(rule.from(), rule.to())) {
                if (!paths.contains(module)) {
                    throw new ArchitectureRulesException("no module of the project has this relative path", module);
                }
            }
        }
    }

    private static List<ArchitectureViolation> forbiddenDependencies(
            ArchitectureRules rules, Map<ModulePair, ArchitectureModuleDependency> edges) {
        List<ArchitectureViolation> violations = new ArrayList<>();
        for (ForbiddenDependency rule : rules.forbidden()) {
            ArchitectureModuleDependency edge = edges.get(new ModulePair(rule.from(), rule.to()));
            if (edge != null) {
                violations.add(new ArchitectureViolation(Type.FORBIDDEN_DEPENDENCY, List.of(rule.from(), rule.to()),
                        edge.dependencyCount(), edge.sampleDependencyIds()));
            }
        }
        return violations;
    }

    private static List<ArchitectureViolation> cycles(Map<ModulePair, ArchitectureModuleDependency> edges) {
        Map<String, List<String>> successors = edges.keySet().stream().collect(Collectors.groupingBy(
                ModulePair::source, LinkedHashMap::new, Collectors.mapping(ModulePair::target, Collectors.toList())));
        List<List<String>> cycles = ModuleCycles.find(successors);
        Map<String, List<ArchitectureModuleDependency>> insideByModule = new HashMap<>();
        List<ArchitectureViolation> violations = new ArrayList<>();
        cycles.forEach(modules -> {
            List<ArchitectureModuleDependency> inside = new ArrayList<>();
            modules.forEach(module -> insideByModule.put(module, inside));
        });
        edges.forEach((pair, edge) -> {
            List<ArchitectureModuleDependency> inside = insideByModule.get(pair.source());
            // Only the edges between two modules of the same cycle belong to it: one list for each cycle.
            if (inside != null && inside == insideByModule.get(pair.target())) {
                inside.add(edge);
            }
        });
        cycles.forEach(modules -> violations.add(cycle(modules, insideByModule.get(modules.getFirst()))));
        return violations;
    }

    /** Each edge gives one proof, up to the limit. */
    private static ArchitectureViolation cycle(List<String> modules, List<ArchitectureModuleDependency> inside) {
        return new ArchitectureViolation(Type.MODULE_CYCLE, modules,
                inside.stream().mapToInt(ArchitectureModuleDependency::dependencyCount).sum(),
                inside.stream().limit(CYCLE_SAMPLE_LIMIT).map(edge -> edge.sampleDependencyIds().getFirst()).toList());
    }

    /** Relative paths, not identifiers: the order of the report is the one of the names that it shows. */
    private record ModulePair(String source, String target) implements Comparable<ModulePair> {
        private static final Comparator<ModulePair> ORDER =
                Comparator.comparing(ModulePair::source).thenComparing(ModulePair::target);

        @Override
        public int compareTo(ModulePair other) {
            return ORDER.compare(this, other);
        }
    }
}
