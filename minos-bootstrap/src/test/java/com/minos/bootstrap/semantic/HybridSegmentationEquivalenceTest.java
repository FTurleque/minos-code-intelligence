package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.SemanticDocumentFactory;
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
import java.util.function.Predicate;
import java.util.regex.Pattern;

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

    @Test
    void theReferenceIsTheScoreOfTheServiceOnTheWholeCorpus() throws IOException {
        for (String query : HybridRankingCorpus.QUERIES) {
            assertEquals(reference(query, document -> true), delivered(query, document -> true), query);
        }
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
