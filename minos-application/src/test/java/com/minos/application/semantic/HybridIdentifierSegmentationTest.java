package com.minos.application.semantic;

import com.minos.application.resolution.ProjectResolver;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lexical signal of the hybrid search reads the words of a compound identifier, in the documents and in the query. */
class HybridIdentifierSegmentationTest {

    /** What a text found inside a longer word earns, through the phrase bonus alone: no term matches. */
    private static final double PHRASE_BONUS_ONLY = 0.25;

    @TempDir
    private Path root;
    private SemanticCorpusTestDoubles.InMemoryProjectRegistry registry;

    @BeforeEach
    void wire() {
        registry = new SemanticCorpusTestDoubles.InMemoryProjectRegistry();
    }

    @Test
    void theWordsOfAMixedCaseIdentifierAreFound() throws Exception {
        Map<String, Double> scores = lexical("greeting service", "GreetingService", "unrelated");

        assertEquals(Map.of("GreetingService", 1.0), scores);
    }

    @Test
    void theWordsOfAnIdentifierWithUnderscoresAreFoundByWordsAndByAnotherSpelling() throws Exception {
        assertEquals(Map.of("greeting_service", 1.0), lexical("greeting service", "greeting_service", "unrelated"));

        Map<String, Double> otherSpelling = lexical("GreetingService", "greeting_service", "unrelated");
        assertEquals(Set.of("greeting_service"), otherSpelling.keySet());
        assertEquals(2.0 / 3.0, otherSpelling.get("greeting_service"), "two words out of three terms");
    }

    @Test
    void theEndOfARunOfCapitalsIsABoundary() throws Exception {
        for (String query : List.of("http", "server", "config")) {
            assertEquals(Map.of("HTTPServerConfig", 1.0), lexical(query, "HTTPServerConfig", "unrelated"), query);
        }
    }

    @Test
    void theWholeIdentifierStaysATermAndRanksFirst() throws Exception {
        Map<String, Double> scores = lexical("GreetingService", "greeting", "GreetingService");

        assertEquals(List.of("GreetingService", "greeting"), List.copyOf(scores.keySet()));
        assertEquals(1.0, scores.get("GreetingService"));
        assertEquals(1.0 / 3.0, scores.get("greeting"));
    }

    @Test
    void aFragmentOfAWordIsNoTermAndEarnsNothingMoreThanThePhraseBonus() throws Exception {
        assertEquals(Map.of("GreetingService", PHRASE_BONUS_ONLY), lexical("greet", "GreetingService"));
        assertEquals(Map.of("GreetingService", 1.0), lexical("greeting", "GreetingService"));
        // Fragments of two neighbour words: the words of an identifier are no phrase.
        assertEquals(Map.of(), lexical("vice conf", "ServiceConfig"));
    }

    @Test
    void aLetterFollowedByADigitIsNoBoundary() throws Exception {
        assertEquals(Map.of("sha256Hex", PHRASE_BONUS_ONLY), lexical("256", "sha256Hex"));
        assertEquals(Map.of("sha256Hex", 1.0), lexical("sha256", "sha256Hex"));
        assertEquals(Map.of("sha256Hex", 1.0), lexical("hex", "sha256Hex"));
    }

    @Test
    void aWordOfOneCharacterIsNoTerm() throws Exception {
        assertEquals(Map.of(), lexical("x", "xValue"));
        assertEquals(Map.of("xValue", 1.0), lexical("value", "xValue"));
    }

    @Test
    void accentedWordsAndScriptsWithoutCaseKeepTheirSignal() throws Exception {
        String accented = "politique d'authentification appliquée 検索索引";

        assertEquals(Map.of(accented, 1.0), lexical("authentification", accented));
        assertEquals(Map.of(accented, 1.0), lexical("appliquée", accented));
        assertEquals(Map.of(accented, 1.0), lexical("検索索引", accented));
        assertEquals(Map.of(accented, PHRASE_BONUS_ONLY), lexical("索引", accented));
    }

    @Test
    void aWordWhoseLowerCaseHoldsASeparatorIsNormalizedLikeTheQuery() throws Exception {
        assertEquals(Map.of("İstanbulStore", 1.0), lexical("İstanbul", "İstanbulStore"));
    }

    @Test
    void anUnderscoreAloneOrAtTheEdgesGivesNoEmptyWord() throws Exception {
        assertEquals(Map.of("__init__", 1.0), lexical("init", "__init__"));
        assertEquals(Map.of(), lexical("init", "_ __"));
    }

    @Test
    void aVeryLongIdentifierIsSegmentedInLinearTime() {
        StringBuilder identifier = new StringBuilder();
        for (int number = 0; identifier.length() < 2_000_000; number++) {
            identifier.append("Word").append(Integer.toString(number, 26).replaceAll("[0-9]", "z"));
        }
        double score = assertTimeoutPreemptively(Duration.ofSeconds(20),
                () -> LexicalCorpus.of(List.of(identifier.toString())).query("wordzz").score(0));

        assertEquals(1.0, score);
    }

    /** The text of each document returned for {@code query}, in rank order, with its lexical signal. */
    private Map<String, Double> lexical(String query, String... texts) throws Exception {
        RegisteredProject project = registry.registerProject(root, "segmentation");
        List<Symbol> symbols = new ArrayList<>();
        for (int index = 0; index < texts.length; index++) {
            symbols.add(new Symbol("sym-" + index, "key-" + index, SymbolIdentityQuality.CANONICAL,
                    project.id().toString(), null, null, null, SymbolKind.METHOD, "n0", "n0", texts[index], "java", null,
                    ResolutionStatus.RESOLVED, new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER),
                    false, false, Set.of()));
        }
        SemanticCorpusTestDoubles.FixedSnapshotStore snapshots = new SemanticCorpusTestDoubles.FixedSnapshotStore(
                new CodeKnowledgeSnapshot(project.id(), "snapshot-1", symbols, List.of(), List.of()));
        ProjectResolver resolver = new ProjectResolver(registry);
        SemanticIndexService index = new SemanticIndexService(resolver, snapshots,
                new SemanticCorpusTestDoubles.InMemoryVectorStore(), Optional.empty());
        HybridSearchService service = new HybridSearchService(resolver, snapshots, index, new SemanticSearchService(index));

        Map<String, Double> scores = new LinkedHashMap<>();
        for (HybridSearchService.HybridHit hit : service.lexicalBaseline(project.id().toString(), query, 100)) {
            assertTrue(hit.signals().stream().allMatch(signal -> "LEXICAL".equals(signal.type()) && signal.score() > 0.0));
            scores.put(texts[Integer.parseInt(hit.document().sourceId().substring(4))], hit.lexicalScore());
        }
        return scores;
    }
}
