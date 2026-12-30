package com.minos.impact;

import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.query.SnapshotCoverageLimitations;
import com.minos.store.CodeKnowledgeReader;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.IncomingRelationships;
import com.minos.store.SnapshotQueryView;
import com.minos.store.SnapshotReadView;
import com.minos.diagnostics.UsageException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;

/**
 * Potential impact, by a bounded and explainable reverse traversal of the MINOS graph.
 *
 * <p>On a read view, the symbol table and the index of the incoming edges are those of the view, built once for it
 * and shared by every analysis; on a snapshot alone, they are built for the call. Both ways give the same report,
 * order included.</p>
 *
 * <p>The traversal links each candidate to the one it comes from; the detailed path is built for a rendered symbol
 * only.</p>
 */
public final class ImpactAnalysisService {

    private static final Set<RelationshipKind> PROPAGATING_KINDS = EnumSet.of(
            RelationshipKind.TYPE_DEFINITION,
            RelationshipKind.IMPORTS,
            RelationshipKind.REFERENCES,
            RelationshipKind.EXTENDS,
            RelationshipKind.IMPLEMENTS,
            RelationshipKind.CALLS,
            RelationshipKind.RETURNS,
            RelationshipKind.ACCEPTS,
            RelationshipKind.READS,
            RelationshipKind.WRITES,
            RelationshipKind.INSTANTIATES,
            RelationshipKind.DEPENDS_ON,
            RelationshipKind.INJECTS,
            RelationshipKind.RELATED_TEST
    );

    private static final Comparator<Candidate> CANDIDATE_ORDER = Comparator
            .comparingInt(Candidate::depth)
            .thenComparing(Comparator.comparingDouble(Candidate::confidence).reversed())
            .thenComparing(ImpactAnalysisService::comparePaths)
            .thenComparing(Candidate::symbolId);

    private final Runnable pathBuilt;

    public ImpactAnalysisService() {
        this(() -> {
        });
    }

    /** @param pathBuilt called each time a detailed path is built */
    ImpactAnalysisService(Runnable pathBuilt) {
        this.pathBuilt = Objects.requireNonNull(pathBuilt, "pathBuilt");
    }

    /** Analysis on a read view: its index and its symbol lookup, without a scan of the snapshot. */
    public ImpactAnalysisReport analyze(SnapshotReadView view, ImpactAnalysisRequest request) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(request, "request");
        return analyze(view.snapshot(), view.incomingRelationships(), symbolsOf(view), request);
    }

    /** The impact of several roots: what one traversal reaches from any of them, and what bounds it. */
    record ImpactOfRoots(List<ImpactedSymbol> impacts, Set<ImpactLimitation> limitations) {
    }

    /**
     * Analysis from several known roots, whatever their nature: a root is part of the change, so it is never reported
     * as impacted. One traversal serves them all: a symbol reached from several roots keeps its best path only.
     */
    ImpactOfRoots analyzeRoots(SnapshotReadView view, Set<String> rootIds, int maxDepth, int maxResults) {
        IncomingRelationships edges = view.incomingRelationships();
        Function<String, Symbol> symbolsById = symbolsOf(view);
        EnumSet<ImpactLimitation> limitations = baselineLimitations(view.snapshot(), edges);
        Traversal traversal = traverse(rootIds, edges, symbolsById, maxDepth, limitations);
        List<Candidate> ordered = rankWithinLimit(traversal.selected, rootIds, maxResults, limitations);
        return new ImpactOfRoots(impactedSymbols(ordered, traversal.testCandidates, symbolsById), limitations);
    }

    private static Function<String, Symbol> symbolsOf(SnapshotReadView view) {
        String projectId = view.snapshot().projectId().toString();
        CodeKnowledgeReader reader = view.reader();
        return symbolId -> reader.findSymbolById(projectId, symbolId).orElse(null);
    }

    /**
     * Analysis on the former query view: the same report, through its read view (same index, nothing is rebuilt).
     *
     * @deprecated since 1.3.0: call {@link #analyze(SnapshotReadView, ImpactAnalysisRequest)}.
     */
    @Deprecated(since = "1.3.0")
    public ImpactAnalysisReport analyze(SnapshotQueryView view, ImpactAnalysisRequest request) {
        return analyze(Objects.requireNonNull(view, "view").readView(), request);
    }

    /** Analysis on a snapshot alone: the symbol table and the index are built for this call. */
    public ImpactAnalysisReport analyze(CodeKnowledgeSnapshot snapshot, ImpactAnalysisRequest request) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(request, "request");

        Map<String, Symbol> symbolsById = new HashMap<>();
        for (Symbol symbol : snapshot.symbols()) {
            if (symbolsById.put(symbol.id(), symbol) != null) {
                throw new IllegalArgumentException("duplicate symbol id in snapshot: " + symbol.id());
            }
        }
        return analyze(snapshot, IncomingRelationships.of(snapshot), symbolsById::get, request);
    }

    /**
     * Analysis shared by the public overloads: refusal of the root, bounded reverse traversal, selection within the
     * limit of results, then the report. The limitations accumulate in this order.
     */
    private ImpactAnalysisReport analyze(
            CodeKnowledgeSnapshot snapshot,
            IncomingRelationships edges,
            Function<String, Symbol> symbolsById,
            ImpactAnalysisRequest request
    ) {
        Symbol root = requireLocalRoot(symbolsById, request.symbolId());
        Set<String> rootIds = Set.of(root.id());
        EnumSet<ImpactLimitation> limitations = baselineLimitations(snapshot, edges);
        Traversal traversal = traverse(rootIds, edges, symbolsById, request.maxDepth(), limitations);
        List<Candidate> ordered = rankWithinLimit(traversal.selected, rootIds, request.maxResults(), limitations);
        return new ImpactAnalysisReport(
                snapshot.projectId(),
                snapshot.snapshotId(),
                root,
                request,
                impactedSymbols(ordered, traversal.testCandidates, symbolsById),
                impactedTests(ordered, traversal.testCandidates, symbolsById),
                List.copyOf(limitations)
        );
    }

    /** A root known to the snapshot, local and not generated; refused otherwise. */
    private static Symbol requireLocalRoot(Function<String, Symbol> symbolsById, String symbolId) {
        Symbol root = symbolsById.apply(symbolId);
        if (root == null) {
            throw new UsageException("unknown symbol in snapshot: " + symbolId);
        }
        if (root.external() || root.generated()) {
            throw new UsageException(
                    "impact root must be a local non-generated symbol: " + symbolId);
        }
        return root;
    }

    /**
     * Reverse traversal by a priority queue ({@link #CANDIDATE_ORDER}): a candidate overtaken by a better path already
     * retained is ignored; at the maximum depth, an impact that is still possible is declared, not followed.
     */
    private static Traversal traverse(
            Set<String> rootIds,
            IncomingRelationships edges,
            Function<String, Symbol> symbolsById,
            int maxDepth,
            EnumSet<ImpactLimitation> limitations
    ) {
        PriorityQueue<Candidate> queue = new PriorityQueue<>(CANDIDATE_ORDER);
        Traversal traversal = new Traversal();
        for (String rootId : rootIds) {
            Candidate rootCandidate = Candidate.root(rootId);
            queue.add(rootCandidate);
            traversal.selected.put(rootId, rootCandidate);
        }

        while (!queue.isEmpty()) {
            Candidate current = queue.poll();
            Candidate bestKnown = traversal.selected.get(current.symbolId());
            if (bestKnown != current && compareCandidate(current, bestKnown) > 0) {
                continue;
            }

            List<Relationship> incoming = incomingRelationships(edges, current.symbolId(), symbolsById);
            if (current.depth() >= maxDepth) {
                if (hasFurtherImpact(incoming, traversal.selected)) {
                    limitations.add(ImpactLimitation.MAX_DEPTH_REACHED);
                }
                continue;
            }

            for (Relationship relationship : incoming) {
                follow(current, relationship, rootIds, symbolsById, limitations)
                        .ifPresent(candidate -> traversal.retain(candidate, relationship.kind(), queue));
            }
        }
        return traversal;
    }

    /**
     * The candidate reached from {@code current} by {@code relationship}; none for a root, nor for an external or
     * generated symbol, which is not traversed and declares it.
     */
    private static Optional<Candidate> follow(
            Candidate current,
            Relationship relationship,
            Set<String> rootIds,
            Function<String, Symbol> symbolsById,
            EnumSet<ImpactLimitation> limitations
    ) {
        String impactedId = relationship.source().id();
        if (rootIds.contains(impactedId)) {
            return Optional.empty();
        }
        Symbol impacted = symbolsById.apply(impactedId);
        if (impacted == null || impacted.external()) {
            limitations.add(ImpactLimitation.EXTERNAL_TARGETS_NOT_TRAVERSED);
            return Optional.empty();
        }
        if (impacted.generated()) {
            limitations.add(ImpactLimitation.GENERATED_SYMBOLS_NOT_TRAVERSED);
            return Optional.empty();
        }

        return Optional.of(new Candidate(
                impactedId,
                current.depth() + 1,
                Math.min(current.confidence(), relationshipConfidence(relationship)),
                current,
                relationship
        ));
    }

    /** The retained candidates but the roots, sorted, cut at {@code maxResults} (a declared cut). */
    private static List<Candidate> rankWithinLimit(
            Map<String, Candidate> selected,
            Set<String> rootIds,
            int maxResults,
            EnumSet<ImpactLimitation> limitations
    ) {
        rootIds.forEach(selected::remove);
        List<Candidate> ordered = selected.values().stream()
                .sorted(CANDIDATE_ORDER)
                .toList();
        if (ordered.size() > maxResults) {
            limitations.add(ImpactLimitation.MAX_RESULTS_REACHED);
            ordered = ordered.subList(0, maxResults);
        }
        return ordered;
    }

    private List<ImpactedSymbol> impactedSymbols(
            List<Candidate> ordered,
            Map<String, Candidate> testCandidates,
            Function<String, Symbol> symbolsById
    ) {
        List<ImpactedSymbol> impacts = new ArrayList<>();
        for (Candidate candidate : ordered) {
            impacts.add(toImpactedSymbol(
                    symbolsById.apply(candidate.symbolId()),
                    candidate,
                    testCandidates.containsKey(candidate.symbolId())
            ));
        }
        return impacts;
    }

    /** The best test path of each symbol retained within the limit of results. */
    private List<ImpactedSymbol> impactedTests(
            List<Candidate> ordered,
            Map<String, Candidate> testCandidates,
            Function<String, Symbol> symbolsById
    ) {
        Set<String> includedIds = new HashSet<>();
        for (Candidate candidate : ordered) {
            includedIds.add(candidate.symbolId());
        }
        return testCandidates.values().stream()
                .filter(candidate -> includedIds.contains(candidate.symbolId()))
                .sorted(CANDIDATE_ORDER)
                .map(candidate -> toImpactedSymbol(symbolsById.apply(candidate.symbolId()), candidate, true))
                .toList();
    }

    private ImpactedSymbol toImpactedSymbol(Symbol symbol, Candidate candidate, boolean testImpact) {
        return new ImpactedSymbol(
                symbol,
                candidate.depth() == 1 ? ImpactLevel.DIRECT : ImpactLevel.INDIRECT,
                candidate.depth(),
                candidate.confidence(),
                pathOf(candidate),
                testImpact
        );
    }

    /** The detailed path of {@code candidate}, from the root, read back through the candidates it comes from. */
    private List<ImpactPathStep> pathOf(Candidate candidate) {
        pathBuilt.run();
        ImpactPathStep[] path = new ImpactPathStep[candidate.depth()];
        for (Candidate step = candidate; step.parent() != null; step = step.parent()) {
            Relationship relationship = step.relationship();
            path[step.depth() - 1] = new ImpactPathStep(
                    step.parent().symbolId(),
                    step.symbolId(),
                    relationship.id(),
                    relationship.kind(),
                    relationship.nature(),
                    relationshipConfidence(relationship)
            );
        }
        return List.of(path);
    }

    /**
     * The relationships the traversal follows to {@code symbolId}, in the order of the index (source, kind,
     * identifier): a filtered sorted list stays sorted. The target is {@code symbolId}, a symbol of the snapshot.
     */
    private static List<Relationship> incomingRelationships(
            IncomingRelationships edges,
            String symbolId,
            Function<String, Symbol> symbolsById
    ) {
        List<Relationship> traversable = new ArrayList<>();
        for (Relationship relationship : edges.incoming(symbolId)) {
            if (PROPAGATING_KINDS.contains(relationship.kind())
                    && isTraversableResolution(relationship)
                    && relationship.source().type() == CodeEntityType.SYMBOL
                    && symbolsById.apply(relationship.source().id()) != null) {
                traversable.add(relationship);
            }
        }
        return traversable;
    }

    private static boolean isTraversableResolution(Relationship relationship) {
        return relationship.resolutionStatus() == ResolutionStatus.RESOLVED
                || (relationship.kind() == RelationshipKind.RELATED_TEST
                && relationship.resolutionStatus() == ResolutionStatus.HEURISTIC);
    }

    private static EnumSet<ImpactLimitation> baselineLimitations(
            CodeKnowledgeSnapshot snapshot,
            IncomingRelationships edges
    ) {
        EnumSet<ImpactLimitation> limitations = EnumSet.of(
                ImpactLimitation.DYNAMIC_DISPATCH_NOT_PROVEN,
                ImpactLimitation.REFLECTION_NOT_PROVEN,
                ImpactLimitation.RUNTIME_CONFIGURATION_NOT_PROVEN
        );
        if (SnapshotCoverageLimitations.hasResolvedReferenceOccurrences(snapshot)) {
            limitations.add(ImpactLimitation.OCCURRENCE_REFERENCES_NOT_PROJECTED);
        }
        if (edges.hasUnresolved(PROPAGATING_KINDS)) {
            limitations.add(ImpactLimitation.UNRESOLVED_RELATIONSHIPS_IGNORED);
        }
        if (edges.leavesProjectSymbols(PROPAGATING_KINDS)) {
            limitations.add(ImpactLimitation.EXTERNAL_TARGETS_NOT_TRAVERSED);
        }
        return limitations;
    }

    private static boolean hasFurtherImpact(List<Relationship> incoming, Map<String, Candidate> selected) {
        return incoming.stream().map(relationship -> relationship.source().id()).anyMatch(id -> !selected.containsKey(id));
    }

    static double relationshipConfidence(Relationship relationship) {
        if (relationship.confidence() != null) {
            return relationship.confidence();
        }
        if (relationship.nature() == InformationNature.FACTUAL) {
            return 1.0;
        }
        throw new IllegalStateException("non-factual relationship without confidence: " + relationship.id());
    }

    private static int compareCandidate(Candidate left, Candidate right) {
        return CANDIDATE_ORDER.compare(left, right);
    }

    /**
     * The order of two paths of the same depth: their relationship identifiers one by one, from the root to the leaf.
     * Candidates of the same origin share the start of their path, which is not read again.
     */
    private static int comparePaths(Candidate left, Candidate right) {
        if (left == right || left.parent() == null || right.parent() == null) {
            return 0;
        }
        int origins = comparePaths(left.parent(), right.parent());
        return origins != 0 ? origins : left.relationship().id().compareTo(right.relationship().id());
    }

    /** State of the traversal: the best candidate of each reached symbol, and the best test path of each test symbol. */
    private static final class Traversal {

        private final Map<String, Candidate> selected = new HashMap<>();
        private final Map<String, Candidate> testCandidates = new HashMap<>();

        /** Retains {@code candidate} when it improves the best known one, and then queues it. */
        private void retain(Candidate candidate, RelationshipKind kind, PriorityQueue<Candidate> queue) {
            String impactedId = candidate.symbolId();
            if (kind == RelationshipKind.RELATED_TEST) {
                Candidate previousTest = testCandidates.get(impactedId);
                if (previousTest == null || compareCandidate(candidate, previousTest) < 0) {
                    testCandidates.put(impactedId, candidate);
                }
            }

            Candidate previous = selected.get(impactedId);
            if (previous == null || compareCandidate(candidate, previous) < 0) {
                selected.put(impactedId, candidate);
                queue.add(candidate);
            }
        }
    }

    /**
     * A symbol reached by the traversal. A root has neither parent nor relationship; any other candidate comes from
     * {@code parent}, one step closer to the root, by {@code relationship}.
     */
    private record Candidate(
            String symbolId,
            int depth,
            double confidence,
            Candidate parent,
            Relationship relationship
    ) {
        private static Candidate root(String symbolId) {
            return new Candidate(symbolId, 0, 1.0, null, null);
        }
    }
}
