package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.HybridContextBuilder;
import com.minos.application.semantic.HybridContextBuilder.ContextItem;
import com.minos.application.semantic.HybridContextBuilder.ContextRequest;
import com.minos.application.semantic.HybridContextBuilder.ContextResponse;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.HybridSearchService.HybridHit;
import com.minos.context.TokenEstimator;
import com.minos.registry.RegisteredProject;
import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What the hybrid context returns for its default budgets under three selection rules applied to the same ranking.
 * The delivered context is compared with one of them; the two others are only computed here, as points of comparison.
 *
 * <p>Each measure reads {@code items/declarations/chunks/tokens/withoutSource}: elements returned, distinct
 * declarations among them, {@code CHUNK} elements, tokens used, and declarations returned as a {@code SYMBOL}
 * alone although their {@code CHUNK} is ranked too.</p>
 */
class HybridContextSelectionTest {

    private static final Rule DELIVERED = Rule.SOURCE_AT_BEST_RANK;

    /** Tokens the context reserves for its envelope. */
    private static final int OVERHEAD = 32;

    private enum Rule {
        /** Every ranked document. */
        EVERY_DOCUMENT,
        /** One document per symbol: the best ranked. */
        BEST_RANKED,
        /** One document per symbol, at the rank of the best ranked, holding the source lines when they are ranked. */
        SOURCE_AT_BEST_RANK
    }

    @Test
    void intentsWithoutRelation(@TempDir Path temp) throws Exception {
        MinosApplication application = MinosApplication.builder(temp.resolve("home")).build();
        HybridIntentCorpus.install(application, Files.createDirectories(temp.resolve("project")));

        assertEquals("""
                authentication policy | 10/6/6/296/0 | 8/6/6/238/0 | 8/6/6/238/0
                where is the authentication policy enforced | 10/6/6/296/0 | 8/6/6/238/0 | 8/6/6/238/0
                token expiry | 9/4/4/265/0 | 6/4/4/188/0 | 6/4/4/188/0
                snapshot repository | 7/4/4/227/0 | 5/4/4/173/0 | 5/4/4/173/0
                http server config | 10/6/6/260/0 | 8/6/6/205/0 | 8/6/6/205/0
                retry backoff | 5/2/2/158/0 | 3/2/2/105/0 | 3/2/2/105/0
                impact analysis | 10/4/4/266/0 | 6/4/4/162/0 | 6/4/4/162/0
                HTTPServerConfig | 10/6/6/260/0 | 8/6/6/205/0 | 8/6/6/205/0
                retry_with_backoff | 5/2/2/158/0 | 3/2/2/105/0 | 3/2/2/105/0
                SnapshotRepository persistActive | 7/4/4/227/0 | 5/4/4/173/0 | 5/4/4/173/0
                nightly archive | 2/2/2/98/0 | 2/2/2/98/0 | 2/2/2/98/0
                the server policy | 10/7/7/277/0 | 10/8/8/279/0 | 10/8/8/279/0
                snapshot report | 10/6/6/274/0 | 8/6/6/226/0 | 8/6/6/226/0
                total | 105/59/59/3062/0 | 80/60/60/2395/0 | 80/60/60/2395/0
                """, report(application, HybridIntentCorpus.PROJECT, HybridIntentCorpus.RELEVANT_FILES.keySet(), true));
    }

    /** Every symbol has the same degree: each {@code SYMBOL} document earns the whole graph signal. */
    @Test
    void intentsWithOneRelationPerFile(@TempDir Path temp) throws Exception {
        MinosApplication application = MinosApplication.builder(temp.resolve("home")).build();
        HybridIntentCorpus.installWithContainment(application, Files.createDirectories(temp.resolve("project")));

        assertEquals("""
                authentication policy | 10/5/5/290/0 | 8/6/2/249/4 | 8/6/6/238/0
                where is the authentication policy enforced | 10/6/5/312/1 | 8/6/2/249/4 | 8/6/6/238/0
                token expiry | 9/4/4/265/0 | 6/4/1/191/3 | 6/4/4/188/0
                snapshot repository | 7/4/4/227/0 | 5/4/2/177/2 | 5/4/4/173/0
                http server config | 10/5/5/254/0 | 8/6/2/243/4 | 8/6/6/205/0
                retry backoff | 5/2/2/158/0 | 3/2/0/109/2 | 3/2/2/105/0
                impact analysis | 10/4/4/266/0 | 6/4/0/184/4 | 6/4/4/162/0
                HTTPServerConfig | 10/5/5/254/0 | 8/6/2/243/4 | 8/6/6/205/0
                retry_with_backoff | 5/2/2/158/0 | 3/2/0/109/2 | 3/2/2/105/0
                SnapshotRepository persistActive | 7/4/4/227/0 | 5/4/3/175/1 | 5/4/4/173/0
                nightly archive | 2/2/2/98/0 | 2/2/2/98/0 | 2/2/2/98/0
                the server policy | 10/8/4/279/4 | 10/8/2/304/6 | 10/8/8/279/0
                snapshot report | 10/6/6/282/0 | 8/6/2/246/4 | 8/6/6/226/0
                total | 105/57/52/3070/5 | 80/60/20/2577/40 | 80/60/60/2395/0
                """, report(application, HybridIntentCorpus.PROJECT, HybridIntentCorpus.RELEVANT_FILES.keySet(), true));
    }

    @Test
    void semanticFixture(@TempDir Path temp) throws Exception {
        SemanticHybridIntelligenceTest.Fixture fixture = SemanticHybridIntelligenceTest.fixture(temp);
        MinosApplication structured = MinosApplication.builder(fixture.home()).build();
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(structured)
                .registerProject(fixture.projectRoot(), "semantic-fixture");
        MinosApplicationTestAccess.snapshotStore(structured).publish(project.id(), "snapshot-1",
                SemanticHybridIntelligenceTest.symbols(project.id(), "()"), List.of(), List.of());
        List<String> queries = List.of("where is access enforced", "JwtGuard");

        assertEquals("""
                where is access enforced | 1/1/1/64/0 | 1/1/1/64/0 | 1/1/1/64/0
                JwtGuard | 3/1/1/103/0 | 2/1/1/78/0 | 2/1/1/78/0
                total | 4/2/2/167/0 | 3/2/2/142/0 | 3/2/2/142/0
                """, report(structured, "semantic-fixture", queries, true));

        MinosApplication semantic = MinosApplication.builder(fixture.home())
                .embeddingProvider(new SemanticHybridIntelligenceTest.ConceptEmbeddingProvider()).build();
        semantic.semanticIndexService().synchronize("semantic-fixture");
        assertEquals("""
                where is access enforced | 3/1/1/103/0 | 2/1/1/78/0 | 2/1/1/78/0
                JwtGuard | 3/1/1/103/0 | 2/1/1/78/0 | 2/1/1/78/0
                total | 6/2/2/206/0 | 4/2/2/156/0 | 4/2/2/156/0
                """, report(semantic, "semantic-fixture", queries, true));
    }

    /** 1,500 symbols with uneven degrees: here the budgets cut the ranking. */
    @Test
    void rankingCorpus(@TempDir Path temp) throws Exception {
        MinosApplication application = MinosApplication.builder(temp.resolve("home")).build();
        HybridRankingCorpus.install(application, Files.createDirectories(temp.resolve("project")));

        assertEquals("""
                total | 310/310/60/13132/2 | 310/310/60/13132/2 | 310/310/62/13283/0
                """, report(application, HybridRankingCorpus.PROJECT, HybridRankingCorpus.QUERIES, false));
    }

    private static String report(MinosApplication application, String project, Collection<String> queries,
                                 boolean everyQuery) throws IOException {
        StringBuilder report = new StringBuilder();
        Map<Rule, Measure> totals = new EnumMap<>(Rule.class);
        for (String query : queries) {
            ContextRequest request = ContextRequest.defaults(query);
            List<HybridHit> ranked = application.hybridSearchService().search(project,
                    new HybridSearchService.HybridRequest(query, request.maxDocuments() * 3, 0.0)).hits();
            Map<Rule, Measure> measures = new EnumMap<>(Rule.class);
            for (Rule rule : Rule.values()) {
                List<SemanticDocument> selected = select(ranked, request, rule);
                Measure measure = Measure.of(selected, ranked, request);
                measures.put(rule, measure);
                totals.merge(rule, measure, Measure::plus);
                if (rule == DELIVERED) assertDelivered(application, project, request, selected, measure);
            }
            if (everyQuery) report.append(line(query, measures));
        }
        return report.append(line("total", totals)).toString();
    }

    private static void assertDelivered(MinosApplication application, String project, ContextRequest request,
                                        List<SemanticDocument> expected, Measure measure) throws IOException {
        HybridContextBuilder builder = application.hybridContextBuilder();
        ContextResponse response = builder.build(project, request);
        assertEquals(expected.stream().map(SemanticDocument::stableKey).toList(),
                response.items().stream().map(ContextItem::stableKey).toList(), request.query());
        assertEquals(measure.tokens(), response.usedTokens(), request.query());
    }

    private static List<SemanticDocument> select(List<HybridHit> ranked, ContextRequest request, Rule rule) {
        Map<String, SemanticDocument> rankedSources = new HashMap<>();
        for (HybridHit hit : ranked) {
            if (hit.document().kind() == SemanticDocumentKind.CHUNK) {
                rankedSources.put(hit.document().sourceId(), hit.document());
            }
        }
        List<SemanticDocument> selected = new ArrayList<>();
        Set<String> symbols = new HashSet<>();
        int used = OVERHEAD;
        for (HybridHit hit : ranked) {
            SemanticDocument document = hit.document();
            if (selected.size() == request.maxDocuments() || used >= request.maxTokens()) break;
            if (rule != Rule.EVERY_DOCUMENT && document.kind() != SemanticDocumentKind.FILE
                    && !symbols.add(document.sourceId())) continue;
            if (rule == Rule.SOURCE_AT_BEST_RANK) document = rankedSources.getOrDefault(document.sourceId(), document);
            selected.add(document);
            used += tokens(document, request, used);
        }
        return selected;
    }

    private static int tokens(SemanticDocument document, ContextRequest request, int used) {
        int budget = Math.min(request.maxTokensPerDocument(), request.maxTokens() - used);
        return TokenEstimator.estimate(TokenEstimator.truncate(document.content(), budget));
    }

    private static String line(String label, Map<Rule, Measure> measures) {
        return label + " | " + measures.get(Rule.EVERY_DOCUMENT) + " | " + measures.get(Rule.BEST_RANKED) + " | "
                + measures.get(Rule.SOURCE_AT_BEST_RANK) + "\n";
    }

    private record Measure(int items, int declarations, int chunks, int tokens, int withoutSource) {

        static Measure of(List<SemanticDocument> selected, List<HybridHit> ranked, ContextRequest request) {
            Set<String> declarations = new HashSet<>();
            Set<String> withSource = new HashSet<>();
            int used = OVERHEAD;
            for (SemanticDocument document : selected) {
                used += HybridContextSelectionTest.tokens(document, request, used);
                if (document.kind() == SemanticDocumentKind.FILE) continue;
                declarations.add(document.sourceId());
                if (document.kind() == SemanticDocumentKind.CHUNK) withSource.add(document.sourceId());
            }
            Set<String> withoutSource = new HashSet<>();
            for (HybridHit hit : ranked) {
                String sourceId = hit.document().sourceId();
                if (hit.document().kind() == SemanticDocumentKind.CHUNK && declarations.contains(sourceId)
                        && !withSource.contains(sourceId)) withoutSource.add(sourceId);
            }
            return new Measure(selected.size(), declarations.size(), withSource.size(), used, withoutSource.size());
        }

        Measure plus(Measure other) {
            return new Measure(items + other.items, declarations + other.declarations, chunks + other.chunks,
                    tokens + other.tokens, withoutSource + other.withoutSource);
        }

        @Override
        public String toString() {
            return items + "/" + declarations + "/" + chunks + "/" + tokens + "/" + withoutSource;
        }
    }
}
