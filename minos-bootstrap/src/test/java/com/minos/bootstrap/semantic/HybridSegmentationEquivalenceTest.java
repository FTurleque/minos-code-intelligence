package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.SemanticDocumentFactory;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.registry.RegisteredProject;
import com.minos.semantic.SemanticDocument;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The lexical ranking of the hybrid search against {@link UnsegmentedLexicalScore}, on the ranking corpus: every
 * document with a positive score, in the order returned, with the exact bits of its score.
 */
class HybridSegmentationEquivalenceTest {

    /** What makes an identifier compound, written here apart from the production code. */
    private static final Pattern COMPOUND =
            Pattern.compile("_|[\\p{Ll}\\p{N}][\\p{Lu}\\p{Lt}]|[\\p{Lu}\\p{Lt}]{2}\\p{Ll}");

    private static MinosApplication application;
    private static List<SemanticDocument> documents;

    @BeforeAll
    static void install(@TempDir Path temp) throws IOException {
        application = MinosApplication.builder(temp.resolve("home")).build();
        RegisteredProject project = HybridRankingCorpus.install(application, Files.createDirectories(temp.resolve("project")));
        CodeKnowledgeSnapshot snapshot = MinosApplicationTestAccess.snapshotStore(application)
                .loadActiveKnowledge(project.id()).orElseThrow();
        documents = new SemanticDocumentFactory().build(project, snapshot);
    }

    /** The words of compound identifiers only add matches: whatever the document, a plain query loses none. */
    @Test
    void aQueryWithoutCompoundIdentifierNeverScoresLessThanWithoutSegmentation() throws IOException {
        int higher = 0;
        for (String query : HybridRankingCorpus.QUERIES.stream().filter(query -> !isCompound(query)).toList()) {
            Map<String, Double> delivered = application.hybridSearchService()
                    .lexicalBaseline(HybridRankingCorpus.PROJECT, query, Integer.MAX_VALUE).stream()
                    .collect(Collectors.toMap(hit -> hit.document().stableKey(), HybridSearchService.HybridHit::lexicalScore));
            for (SemanticDocument document : documents) {
                double reference = UnsegmentedLexicalScore.score(query, document.content());
                double score = delivered.getOrDefault(document.stableKey(), 0.0);
                assertTrue(score >= reference, query + " on " + document.stableKey());
                if (score > reference) higher++;
            }
        }
        assertTrue(higher > 500, "documents that gained from the segmentation: " + higher);
    }

    /** A fragment is no term: it keeps the signal of the reference, and the words around it earn strictly more. */
    @Test
    void aFragmentOfAWordKeepsItsSignalAndAWordEarnsMore(@TempDir Path root) throws IOException {
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application)
                .registerProject(root, "hybrid-fragments");
        MinosApplicationTestAccess.snapshotStore(application).publish(project.id(), "hybrid-fragments-snapshot",
                List.of(symbol(project, "GreetingService"), symbol(project, "sha256Hex")), List.of(), List.of());

        assertFragment(project, "GreetingService", "greet", "greeting");
        assertFragment(project, "sha256Hex", "256", "sha256", "hex");
    }

    private static void assertFragment(RegisteredProject project, String name, String fragment, String... words)
            throws IOException {
        HybridSearchService.HybridHit hit = onlyHit(project, fragment);
        assertTrue(hit.document().content().contains(name), fragment);
        double reference = UnsegmentedLexicalScore.score(fragment, hit.document().content());
        assertEquals(Double.doubleToRawLongBits(reference), Double.doubleToRawLongBits(hit.lexicalScore()), fragment);
        for (String word : words) {
            HybridSearchService.HybridHit found = onlyHit(project, word);
            assertEquals(hit.document().stableKey(), found.document().stableKey(), word);
            assertTrue(found.lexicalScore() > reference, word + " scores " + found.lexicalScore());
        }
    }

    private static HybridSearchService.HybridHit onlyHit(RegisteredProject project, String query) throws IOException {
        List<HybridSearchService.HybridHit> hits = application.hybridSearchService()
                .lexicalBaseline(project.displayName(), query, 10);
        assertEquals(1, hits.size(), query);
        return hits.getFirst();
    }

    private static Symbol symbol(RegisteredProject project, String name) {
        return new Symbol("sym-" + name, "key-" + name, SymbolIdentityQuality.CANONICAL, project.id().toString(), null,
                null, null, SymbolKind.CLASS, name, name, null, "java", null, ResolutionStatus.RESOLVED,
                new Origin("fixture", "TEST", "1", "run-fragments", OriginType.OTHER), false, false, Set.of());
    }

    /** The service keeps only the best documents while it reads the corpus: a limit cuts the ranking, nothing else. */
    @Test
    void aLimitedSearchIsTheHeadOfALongerOne() throws IOException {
        for (String query : List.of("store", "Snapshot_Store", "napsho", "user query method")) {
            List<HybridSearchService.HybridHit> longer = search(query, HybridSearchService.MAX_RESULTS);
            assertEquals(HybridSearchService.MAX_RESULTS, longer.size(), query);
            for (int limit : List.of(1, 7, 60)) assertEquals(longer.subList(0, limit), search(query, limit), query);
        }
    }

    private static List<HybridSearchService.HybridHit> search(String query, int limit) throws IOException {
        return application.hybridSearchService().search(HybridRankingCorpus.PROJECT,
                new HybridSearchService.HybridRequest(query, limit, 0.0)).hits();
    }

    @Test
    void aTextWithoutCompoundIdentifierKeepsItsRankingBitForBit() throws IOException {
        List<String> queries = HybridRankingCorpus.QUERIES.stream().filter(query -> !isCompound(query)).toList();
        Predicate<SemanticDocument> plain = document -> !isCompound(document.content());
        long plainDocuments = documents.stream().filter(plain).count();
        assertTrue(queries.size() > 20, "queries without compound identifier: " + queries.size());
        assertTrue(plainDocuments > 500, "documents without compound identifier: " + plainDocuments);

        int ranked = 0;
        for (String query : queries) {
            List<String> expected = reference(query, plain);
            assertEquals(expected, delivered(query, plain), query);
            ranked += expected.size();
        }
        assertTrue(ranked > 500, "ranked documents compared: " + ranked);
    }

    private static boolean isCompound(String text) {
        return COMPOUND.matcher(text).find();
    }

    private static List<String> reference(String query, Predicate<SemanticDocument> kept) {
        record Scored(String stableKey, double score) { }
        List<Scored> scored = new ArrayList<>();
        for (SemanticDocument document : documents) {
            if (!kept.test(document)) continue;
            double score = UnsegmentedLexicalScore.score(query, document.content());
            if (score > 0.0) scored.add(new Scored(document.stableKey(), score));
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparing(Scored::stableKey));
        return scored.stream().map(value -> line(value.stableKey(), value.score())).toList();
    }

    private static List<String> delivered(String query, Predicate<SemanticDocument> kept) throws IOException {
        List<HybridSearchService.HybridHit> hits = application.hybridSearchService()
                .lexicalBaseline(HybridRankingCorpus.PROJECT, query, Integer.MAX_VALUE);
        return hits.stream().filter(hit -> kept.test(hit.document()))
                .map(hit -> line(hit.document().stableKey(), hit.lexicalScore())).toList();
    }

    private static String line(String stableKey, double score) {
        return stableKey + '\t' + Long.toHexString(Double.doubleToRawLongBits(score));
    }
}
