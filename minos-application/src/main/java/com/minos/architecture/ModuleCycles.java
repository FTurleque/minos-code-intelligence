package com.minos.architecture;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The cycles of a module graph, one for each strongly connected component of more than one module: every module of a
 * component reaches all the others. Linear in the size of the graph, and without recursion, so that a long chain of
 * modules cannot exhaust the stack.
 */
final class ModuleCycles {

    private ModuleCycles() {
    }

    /** @return the components, each one sorted, ordered by their first module */
    static List<List<String>> find(Map<String, List<String>> successors) {
        Map<String, List<String>> predecessors = new LinkedHashMap<>();
        successors.forEach((source, targets) -> targets.forEach(
                target -> predecessors.computeIfAbsent(target, ignored -> new ArrayList<>()).add(source)));

        Set<String> visited = new HashSet<>();
        Deque<String> lastFinishedFirst = new ArrayDeque<>();
        for (String module : successors.keySet()) {
            visit(module, successors, visited).forEach(lastFinishedFirst::push);
        }

        // On the reversed edges, a visit in this order cannot leave the component it starts from.
        Set<String> assigned = new HashSet<>();
        List<List<String>> cycles = new ArrayList<>();
        for (String module : lastFinishedFirst) {
            List<String> component = visit(module, predecessors, assigned);
            if (component.size() > 1) {
                cycles.add(component.stream().sorted().toList());
            }
        }
        cycles.sort(Comparator.comparing(List::getFirst));
        return cycles;
    }

    /** The modules reached from {@code start} and not visited yet, in the order in which their visit ends. */
    private static List<String> visit(String start, Map<String, List<String>> edges, Set<String> visited) {
        List<String> finished = new ArrayList<>();
        if (!visited.add(start)) {
            return finished;
        }
        Deque<Visit> path = new ArrayDeque<>();
        path.push(Visit.of(start, edges));
        while (!path.isEmpty()) {
            Visit current = path.peek();
            if (!current.next().hasNext()) {
                finished.add(path.pop().module());
                continue;
            }
            String next = current.next().next();
            if (visited.add(next)) {
                path.push(Visit.of(next, edges));
            }
        }
        return finished;
    }

    private record Visit(String module, Iterator<String> next) {
        private static Visit of(String module, Map<String, List<String>> edges) {
            return new Visit(module, edges.getOrDefault(module, List.of()).iterator());
        }
    }
}
