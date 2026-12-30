package com.minos.impact;

import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Evidence;
import com.minos.domain.EvidenceType;
import com.minos.domain.InformationNature;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.SnapshotDescriptor;
import com.minos.store.SnapshotReadView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The impact traversal builds the detailed path of a rendered symbol only, and still answers like the traversal that
 * builds them all ({@link PathCopyingImpactOracle}).
 */
class ImpactPathConstructionTest {

    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000818");
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);

    private static final int LAYERS = 32;
    private static final int WIDTH = 4;
    /** Every symbol of a layer depends on every symbol of the one before, and one test covers the first layer. */
    private static final int LAYERED_RELATIONSHIPS = LAYERS * WIDTH * WIDTH + 1;

    private static final Set<ImpactLimitation> TRAVERSAL_LIMITATIONS = EnumSet.of(
            ImpactLimitation.MAX_DEPTH_REACHED, ImpactLimitation.MAX_RESULTS_REACHED,
            ImpactLimitation.GENERATED_SYMBOLS_NOT_TRAVERSED, ImpactLimitation.EXTERNAL_TARGETS_NOT_TRAVERSED);

    private final AtomicInteger builtPaths = new AtomicInteger();
    private final ImpactAnalysisService service = new ImpactAnalysisService(builtPaths::incrementAndGet);

    @Test
    void aLowResultLimitBuildsOnlyTheRenderedPaths() {
        ImpactAnalysisReport report = service.analyze(layered(),
                new ImpactAnalysisRequest(layerSymbol(0, 0), LAYERS, 1));

        assertEquals(1, report.impacts().size());
        assertTrue(report.limitations().contains(ImpactLimitation.MAX_RESULTS_REACHED), report.limitations().toString());
        assertOnlyRenderedPathsAreBuilt(report.impacts().size() + report.potentiallyImpactedTests().size());
    }

    @Test
    void renderingEveryResultBuildsFewerPathsThanRelationshipsFollowed() {
        ImpactAnalysisReport report = service.analyze(layered(),
                new ImpactAnalysisRequest(layerSymbol(0, 0), LAYERS, 10_000));

        assertEquals(LAYERS * WIDTH + 1, report.impacts().size());
        assertEquals(1, report.potentiallyImpactedTests().size());
        assertOnlyRenderedPathsAreBuilt(report.impacts().size() + report.potentiallyImpactedTests().size());
        // From a single root, the first layer is entered once per symbol instead of once per pair.
        int followed = LAYERED_RELATIONSHIPS - WIDTH * (WIDTH - 1);
        assertTrue(builtPaths.get() < followed, builtPaths + " paths for " + followed + " relationships");
    }

    @Test
    void severalRootsBuildOnlyTheRenderedPaths() {
        Set<String> roots = Set.of(layerSymbol(0, 0), layerSymbol(0, 1), layerSymbol(0, 2));

        ImpactAnalysisService.ImpactOfRoots impact = service.analyzeRoots(readView(layered()), roots, LAYERS, 1);

        assertEquals(1, impact.impacts().size());
        assertOnlyRenderedPathsAreBuilt(impact.impacts().size());
    }

    /**
     * Two paths of equal depth and confidence, {@code a, z} and {@code ab, b}: the first identifier decides, and a
     * prefix comes first. Comparing from the leaf, or identifiers joined without a separator, gives the other path.
     */
    @Test
    void equalPathsAreOrderedByTheirRelationshipIdentifiersFromTheRoot() {
        CodeKnowledgeSnapshot snapshot = snapshot(
                List.of(symbol("root"), symbol("left"), symbol("right"), symbol("reached")),
                List.of(calls("a", "left", "root"), calls("ab", "right", "root"),
                        calls("z", "reached", "left"), calls("b", "reached", "right")));

        ImpactAnalysisReport report = service.analyze(snapshot, new ImpactAnalysisRequest("root", 4, 20));

        ImpactedSymbol reached = report.impacts().getLast();
        assertEquals("reached", reached.symbol().id());
        assertEquals(List.of("a", "z"), reached.path().stream().map(ImpactPathStep::relationshipId).toList());
    }

    /**
     * Same symbols, order, paths, confidences, tests and limitations as the traversal that builds every path, on
     * generated graphs with cycles, equal confidences, one or several roots and identifiers prefix of one another.
     */
    @Test
    void generatedGraphsAnswerLikeTheTraversalThatBuildsEveryPath() {
        Random random = new Random(20_261_230L);
        int ordersDecidedByPath = 0;
        for (int graph = 0; graph < 1_000; graph++) {
            int size = 5 + random.nextInt(16);
            CodeKnowledgeSnapshot snapshot = generated(random, size);
            SnapshotReadView view = readView(snapshot);
            int maxDepth = random.nextInt(4) == 0 ? 32 : 1 + random.nextInt(8);
            int maxResults = random.nextBoolean() ? 200 : 1 + random.nextInt(size);
            String context = "graph " + graph + ", depth " + maxDepth + ", limit " + maxResults;

            PathCopyingImpactOracle.Answer expected =
                    PathCopyingImpactOracle.analyze(snapshot, Set.of("s0"), maxDepth, maxResults);
            ImpactAnalysisReport report =
                    service.analyze(snapshot, new ImpactAnalysisRequest("s0", maxDepth, maxResults));
            assertEquals(expected.impacts(), report.impacts(), context);
            assertEquals(expected.tests(), report.potentiallyImpactedTests(), context);
            assertEquals(expected.limitations(), traversalLimitations(report.limitations()), context);
            ordersDecidedByPath += expected.ordersDecidedByPath();

            Set<String> roots = Set.of("s0", "s1", "s2");
            PathCopyingImpactOracle.Answer expectedOfRoots =
                    PathCopyingImpactOracle.analyze(snapshot, roots, maxDepth, maxResults);
            ImpactAnalysisService.ImpactOfRoots ofRoots = service.analyzeRoots(view, roots, maxDepth, maxResults);
            assertEquals(expectedOfRoots.impacts(), ofRoots.impacts(), context);
            assertEquals(expectedOfRoots.limitations(), traversalLimitations(ofRoots.limitations()), context);
        }
        assertTrue(ordersDecidedByPath > 1_000, "too few equal paths to prove their order: " + ordersDecidedByPath);
    }

    private void assertOnlyRenderedPathsAreBuilt(int rendered) {
        assertTrue(builtPaths.get() > 0, "the observer saw no path");
        assertTrue(builtPaths.get() <= rendered, builtPaths + " paths built for " + rendered + " rendered");
    }

    /** No relationship of these graphs leaves the project, so the traversal alone declares the external targets. */
    private static Set<ImpactLimitation> traversalLimitations(Iterable<ImpactLimitation> limitations) {
        Set<ImpactLimitation> declared = EnumSet.noneOf(ImpactLimitation.class);
        limitations.forEach(declared::add);
        declared.retainAll(TRAVERSAL_LIMITATIONS);
        return declared;
    }

    private static CodeKnowledgeSnapshot layered() {
        List<Symbol> symbols = new ArrayList<>();
        List<Relationship> relationships = new ArrayList<>();
        for (int layer = 0; layer <= LAYERS; layer++) {
            for (int column = 0; column < WIDTH; column++) {
                symbols.add(symbol(layerSymbol(layer, column)));
                for (int target = 0; layer > 0 && target < WIDTH; target++) {
                    relationships.add(calls("r-" + layer + "-" + column + "-" + target,
                            layerSymbol(layer, column), layerSymbol(layer - 1, target)));
                }
            }
        }
        symbols.add(symbol("test"));
        relationships.add(relationship("t", "test", layerSymbol(1, 0), RelationshipKind.RELATED_TEST, 0.5));
        assertEquals(LAYERED_RELATIONSHIPS, relationships.size());
        return snapshot(symbols, relationships);
    }

    private static String layerSymbol(int layer, int column) {
        return "l" + layer + "-" + column;
    }

    /** A ring, hence a cycle, and random relationships; {@code s0} to {@code s2} are local, some others are not. */
    private static CodeKnowledgeSnapshot generated(Random random, int size) {
        List<Symbol> symbols = new ArrayList<>();
        for (int index = 0; index < size; index++) {
            int nature = index < 3 ? 2 : random.nextInt(12);
            symbols.add(symbol("s" + index, nature == 0, nature == 1));
        }
        Set<String> identifiers = new HashSet<>();
        List<Relationship> relationships = new ArrayList<>();
        for (int index = 0; index < size * 4; index++) {
            int source = index < size ? index : random.nextInt(size);
            int target = index < size ? (index + 1) % size : random.nextInt(size);
            RelationshipKind kind = random.nextInt(4) == 0 ? RelationshipKind.RELATED_TEST : RelationshipKind.CALLS;
            double confidence = random.nextInt(4) == 0 ? 0.5 : 1.0;
            relationships.add(relationship(identifier(random, identifiers), "s" + source, "s" + target, kind,
                    confidence));
        }
        return snapshot(symbols, relationships);
    }

    /** A new identifier over a small alphabet, so that many are prefix of another; U+0001 is the lowest character. */
    private static String identifier(Random random, Set<String> known) {
        String alphabet = "ab\u0001\u00e9";
        StringBuilder identifier = new StringBuilder("r");
        do {
            identifier.append(alphabet.charAt(random.nextInt(alphabet.length())));
        } while (random.nextInt(3) == 0 || known.contains(identifier.toString()));
        known.add(identifier.toString());
        return identifier.toString();
    }

    private static CodeKnowledgeSnapshot snapshot(List<Symbol> symbols, List<Relationship> relationships) {
        return new CodeKnowledgeSnapshot(PROJECT_ID, "snapshot-paths", symbols, List.of(), relationships);
    }

    private static SnapshotReadView readView(CodeKnowledgeSnapshot snapshot) {
        return SnapshotReadView.indexed(new SnapshotDescriptor(3, snapshot.snapshotId(), snapshot.snapshotId() + ".bin",
                "0".repeat(64), snapshot.symbols().size(), 0, snapshot.relationships().size()), snapshot);
    }

    private static Relationship calls(String id, String source, String target) {
        return relationship(id, source, target, RelationshipKind.CALLS, 1.0);
    }

    private static Relationship relationship(
            String id, String source, String target, RelationshipKind kind, double confidence) {
        CodeEntityRef from = new CodeEntityRef(CodeEntityType.SYMBOL, source);
        CodeEntityRef to = new CodeEntityRef(CodeEntityType.SYMBOL, target);
        return new Relationship(id, PROJECT_ID.toString(), from, to, null, kind, null, ResolutionStatus.RESOLVED,
                InformationNature.DERIVED, confidence, ORIGIN,
                List.of(new Evidence(EvidenceType.DERIVATION_PATH, "path", from, to, null, confidence)));
    }

    private static Symbol symbol(String id) {
        return symbol(id, false, false);
    }

    private static Symbol symbol(String id, boolean external, boolean generated) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(), null,
                "src/main/java/" + id + ".java", null, SymbolKind.CLASS, id, "com.acme." + id, null, "java", null,
                ResolutionStatus.RESOLVED, ORIGIN, external, generated, Set.of());
    }
}
