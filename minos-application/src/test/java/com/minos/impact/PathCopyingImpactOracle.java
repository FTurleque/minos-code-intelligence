package com.minos.impact;

import com.minos.domain.CodeEntityType;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.IncomingRelationships;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The impact traversal that builds every path: each candidate copies the path of the one it comes from, and equal
 * candidates are ordered by their relationship identifiers joined by U+0000. It is the reference the production
 * traversal, which builds a path only when it is rendered, must answer like.
 */
final class PathCopyingImpactOracle {

    private static final Set<RelationshipKind> NOT_PROPAGATING = EnumSet.complementOf(EnumSet.of(
            RelationshipKind.TYPE_DEFINITION, RelationshipKind.IMPORTS, RelationshipKind.REFERENCES,
            RelationshipKind.EXTENDS, RelationshipKind.IMPLEMENTS, RelationshipKind.CALLS, RelationshipKind.RETURNS,
            RelationshipKind.ACCEPTS, RelationshipKind.READS, RelationshipKind.WRITES, RelationshipKind.INSTANTIATES,
            RelationshipKind.DEPENDS_ON, RelationshipKind.INJECTS, RelationshipKind.RELATED_TEST));

    private static final Comparator<Candidate> ORDER = Comparator
            .comparingInt(Candidate::depth)
            .thenComparing(Comparator.comparingDouble(Candidate::confidence).reversed())
            .thenComparing(Candidate::signature)
            .thenComparing(Candidate::symbolId);

    private final IncomingRelationships edges;
    private final Map<String, Symbol> symbols;
    private final Map<String, Candidate> selected = new HashMap<>();
    private final Map<String, Candidate> tests = new HashMap<>();
    private final PriorityQueue<Candidate> queue = new PriorityQueue<>(ORDER);
    /** The limitations the traversal itself declares; the baseline ones do not depend on the paths. */
    private final Set<ImpactLimitation> limitations = EnumSet.noneOf(ImpactLimitation.class);
    private int ordersDecidedByPath;

    private PathCopyingImpactOracle(CodeKnowledgeSnapshot snapshot) {
        edges = IncomingRelationships.of(snapshot);
        symbols = snapshot.symbols().stream().collect(Collectors.toMap(Symbol::id, Function.identity()));
    }

    /**
     * What the traversal must render.
     *
     * @param ordersDecidedByPath the choices between two paths of equal depth and confidence to the same symbol
     */
    record Answer(List<ImpactedSymbol> impacts, List<ImpactedSymbol> tests, Set<ImpactLimitation> limitations,
                  int ordersDecidedByPath) {
    }

    static Answer analyze(CodeKnowledgeSnapshot snapshot, Set<String> roots, int maxDepth, int maxResults) {
        return new PathCopyingImpactOracle(snapshot).answer(roots, maxDepth, maxResults);
    }

    private Answer answer(Set<String> roots, int maxDepth, int maxResults) {
        for (String root : roots) {
            Candidate candidate = new Candidate(root, 0, 1.0, List.of(), "");
            selected.put(root, candidate);
            queue.add(candidate);
        }
        while (!queue.isEmpty()) {
            Candidate current = queue.poll();
            if (ORDER.compare(current, selected.get(current.symbolId())) <= 0) {
                expand(current, roots, maxDepth);
            }
        }
        roots.forEach(selected::remove);
        List<Candidate> ordered = selected.values().stream().sorted(ORDER).toList();
        if (ordered.size() > maxResults) {
            limitations.add(ImpactLimitation.MAX_RESULTS_REACHED);
            ordered = ordered.subList(0, maxResults);
        }
        Set<String> included = ordered.stream().map(Candidate::symbolId).collect(Collectors.toCollection(TreeSet::new));
        return new Answer(
                ordered.stream().map(candidate -> render(candidate, tests.containsKey(candidate.symbolId()))).toList(),
                tests.values().stream().filter(candidate -> included.contains(candidate.symbolId())).sorted(ORDER)
                        .map(candidate -> render(candidate, true)).toList(),
                limitations, ordersDecidedByPath);
    }

    private void expand(Candidate current, Set<String> roots, int maxDepth) {
        for (Relationship relationship : edges.incoming(current.symbolId())) {
            if (!isFollowed(relationship)) {
                continue;
            }
            String impactedId = relationship.source().id();
            Symbol impacted = symbols.get(impactedId);
            if (current.depth() >= maxDepth) {
                if (!selected.containsKey(impactedId)) {
                    limitations.add(ImpactLimitation.MAX_DEPTH_REACHED);
                }
            } else if (!roots.contains(impactedId)) {
                if (impacted.external()) {
                    limitations.add(ImpactLimitation.EXTERNAL_TARGETS_NOT_TRAVERSED);
                } else if (impacted.generated()) {
                    limitations.add(ImpactLimitation.GENERATED_SYMBOLS_NOT_TRAVERSED);
                } else {
                    retain(next(current, relationship), relationship.kind());
                }
            }
        }
    }

    private boolean isFollowed(Relationship relationship) {
        boolean resolved = relationship.resolutionStatus() == ResolutionStatus.RESOLVED
                || (relationship.resolutionStatus() == ResolutionStatus.HEURISTIC
                && relationship.kind() == RelationshipKind.RELATED_TEST);
        return resolved && !NOT_PROPAGATING.contains(relationship.kind())
                && relationship.source().type() == CodeEntityType.SYMBOL
                && symbols.containsKey(relationship.source().id());
    }

    private static Candidate next(Candidate current, Relationship relationship) {
        double confidence = relationship.confidence() == null ? 1.0 : relationship.confidence();
        List<ImpactPathStep> path = new ArrayList<>(current.path());
        path.add(new ImpactPathStep(current.symbolId(), relationship.source().id(), relationship.id(),
                relationship.kind(), relationship.nature(), confidence));
        return new Candidate(relationship.source().id(), current.depth() + 1,
                Math.min(current.confidence(), confidence), List.copyOf(path),
                path.stream().map(ImpactPathStep::relationshipId).collect(Collectors.joining("\u0000")));
    }

    private void retain(Candidate candidate, RelationshipKind kind) {
        if (kind == RelationshipKind.RELATED_TEST) {
            tests.merge(candidate.symbolId(), candidate, PathCopyingImpactOracle::best);
        }
        Candidate previous = selected.get(candidate.symbolId());
        if (previous != null && previous.depth() == candidate.depth()
                && previous.confidence() == candidate.confidence()) {
            ordersDecidedByPath++;
        }
        if (previous == null || ORDER.compare(candidate, previous) < 0) {
            selected.put(candidate.symbolId(), candidate);
            queue.add(candidate);
        }
    }

    private static Candidate best(Candidate known, Candidate candidate) {
        return ORDER.compare(candidate, known) < 0 ? candidate : known;
    }

    private ImpactedSymbol render(Candidate candidate, boolean test) {
        return new ImpactedSymbol(symbols.get(candidate.symbolId()),
                candidate.depth() == 1 ? ImpactLevel.DIRECT : ImpactLevel.INDIRECT, candidate.depth(),
                candidate.confidence(), candidate.path(), test);
    }

    private record Candidate(String symbolId, int depth, double confidence, List<ImpactPathStep> path,
                             String signature) {
    }
}
