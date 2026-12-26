package com.minos.application.semantic;

import com.minos.application.resolution.ProjectResolver;
import com.minos.application.semantic.HybridContextBuilder.ContextItem;
import com.minos.application.semantic.HybridContextBuilder.ContextRequest;
import com.minos.application.semantic.HybridContextBuilder.ContextResponse;
import com.minos.application.semantic.HybridSearchService.HybridHit;
import com.minos.application.semantic.HybridSearchService.HybridRequest;
import com.minos.application.semantic.HybridSearchService.HybridResponse;
import com.minos.context.TokenEstimator;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The hybrid context returns one document per symbol, at the rank of the best ranked and holding the source lines when
 * they are ranked, and declares the ones it leaves out.
 */
class HybridContextDeduplicationTest {

    private static final String OMITTED = "HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED";
    private static final String QUERY = "alpha beta gamma";
    /** Tokens the context reserves for its envelope. */
    private static final int OVERHEAD = 32;

    /** Its source matches the three words of the query, its metadata two of them. */
    private static final Declaration S = new Declaration("S", "alphaBeta", "holder", "alpha beta gamma");
    /** Only its source matches, by one word. */
    private static final Declaration T = new Declaration("T", "other", "holder", "alpha");
    /** Its metadata and its source match the three words: with a relation, the graph ranks its metadata first. */
    private static final Declaration RELATED = new Declaration("S", "alphaBetaGamma", "holder", "alpha beta gamma");

    @TempDir
    private Path root;

    @Test
    void aDeclarationIsReturnedOnceByItsSourceLines() throws Exception {
        Services services = services(List.of(S, T), false);
        assertEquals(List.of("CHUNK S", "SYMBOL S", "CHUNK T"), ranking(services));

        ContextResponse context = context(services, 10);

        assertEquals(List.of("CHUNK S", "CHUNK T"), items(context));
        assertTrue(context.limitations().contains(OMITTED));
    }

    @Test
    void theSourceLinesTakeTheRankOfTheSymbolDocument() throws Exception {
        Services services = services(List.of(RELATED, T), true);
        assertEquals(List.of("SYMBOL S", "CHUNK S", "CHUNK T"), ranking(services));
        List<HybridHit> hits = search(services, 30).hits();

        ContextResponse context = context(services, 10);

        assertEquals(List.of("CHUNK S", "CHUNK T"), items(context));
        assertTrue(context.limitations().contains(OMITTED));
        ContextItem item = context.items().getFirst();
        assertEquals(hits.get(1).document().stableKey(), item.stableKey());
        assertEquals(hits.get(1).document().content(), item.content());
        assertEquals(hits.get(0).score(), item.rankingScore());
        assertEquals(hits.get(0).rankingMode(), item.rankingMode());
        assertEquals(hits.get(0).signals(), item.signals());
        assertTrue(item.rankingScore() > hits.get(1).score(), "the rank is not the one of the source lines alone");
    }

    @Test
    void theSourceLinesRankedBeyondTheBudgetAreStillReturned() throws Exception {
        ContextResponse context = context(services(List.of(RELATED, T), true), 1);

        assertEquals(List.of("CHUNK S"), items(context));
        assertTrue(context.truncated());
        assertTrue(context.limitations().contains(OMITTED), "the document of the symbol was left out");
    }

    @Test
    void theSymbolDocumentIsReturnedWhenItsSourceLinesAreNotRanked() throws Exception {
        Services services = services(List.of(new Declaration("S", "alphaBetaGamma", "holder", "unrelated"), T), true);
        assertEquals(List.of("SYMBOL S", "CHUNK T"), ranking(services));

        ContextResponse context = context(services, 10);

        assertEquals(List.of("SYMBOL S", "CHUNK T"), items(context));
        assertFalse(context.limitations().contains(OMITTED));
    }

    @Test
    void theBudgetOfTheDocumentLeftOutGoesToTheNextOne() throws Exception {
        Services services = services(List.of(S, T), false);

        ContextResponse context = context(services, 2);

        assertEquals(List.of("CHUNK S", "CHUNK T"), items(context));
        assertEquals(OVERHEAD + context.items().stream().mapToInt(ContextItem::estimatedTokens).sum(),
                context.usedTokens());
        assertFalse(context.truncated(), "only a duplicate was left out, no budget was reached");
    }

    @Test
    void theDocumentOfAFileIsKeptNextToTheChunkOfItsSymbol() throws Exception {
        Services services = services(List.of(new Declaration("S", "other", "alpha", "alpha beta gamma")), false);
        assertEquals(List.of("CHUNK S", "FILE src/S.java", "SYMBOL S"), ranking(services));

        assertEquals(List.of("CHUNK S", "FILE src/S.java"), items(context(services, 10)));
    }

    @Test
    void theHybridSearchStillReturnsBothDocuments() throws Exception {
        assertEquals(List.of("CHUNK S", "SYMBOL S", "CHUNK T"), ranking(services(List.of(S, T), false)));
    }

    @Test
    void theSameRequestGivesTheSameContext() throws Exception {
        Services services = services(List.of(S, T), false);

        ContextResponse first = context(services, 10);

        assertEquals(first, context(services, 10));
        assertEquals(first.items(), context(services(List.of(S, T), false), 10).items());
    }

    @Test
    void theOmissionFollowsTheLimitationsOfTheRanking() throws Exception {
        Services services = services(List.of(S, T), false);
        List<String> expected = new ArrayList<>(search(services, 30).limitations());
        expected.add(OMITTED);

        assertEquals(expected, context(services, 10).limitations());
    }

    @Test
    void withoutDuplicateTheContextIsTheOneOfTheRanking() throws Exception {
        List<Declaration> declarations = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            declarations.add(new Declaration("S" + index, "other", "holder", "alpha beta " + "filler ".repeat(index * 10)));
        }
        Services services = services(declarations, false);
        for (ContextRequest request : List.of(ContextRequest.defaults(QUERY), new ContextRequest(QUERY, 20, 4_000, 32),
                new ContextRequest(QUERY, 3, 4_000, 800), new ContextRequest(QUERY, 20, 160, 40))) {
            HybridResponse ranked = search(services, request.maxDocuments() * 3);
            assertEquals(Math.min(12, request.maxDocuments() * 3), ranked.hits().size());

            ContextResponse context = services.context().build(services.project(), request);

            assertEquals(everyDocument(ranked, request), context);
            assertFalse(context.items().isEmpty());
            assertFalse(context.limitations().contains(OMITTED));
        }
    }

    @Test
    void aDuplicateBeyondTheBudgetIsNotDeclared() throws Exception {
        Services services = services(List.of(new Declaration("S", "alpha", "holder", "alpha beta gamma"),
                new Declaration("T", "other", "holder", "alpha beta")), false);
        assertEquals(List.of("CHUNK S", "CHUNK T", "SYMBOL S"), ranking(services));

        ContextResponse context = context(services, 2);

        assertEquals(List.of("CHUNK S", "CHUNK T"), items(context));
        assertTrue(context.truncated());
        assertFalse(context.limitations().contains(OMITTED));
    }

    /** The reference: the ranked documents in their order, cut by the budgets alone. */
    private static ContextResponse everyDocument(HybridResponse ranked, ContextRequest request) {
        List<ContextItem> items = new ArrayList<>();
        int used = OVERHEAD;
        boolean truncated = ranked.hits().size() > request.maxDocuments();
        for (HybridHit hit : ranked.hits()) {
            int remaining = request.maxTokens() - used;
            if (items.size() == request.maxDocuments() || remaining <= 0) {
                truncated = true;
                break;
            }
            int budget = Math.min(request.maxTokensPerDocument(), remaining);
            String content = TokenEstimator.truncate(hit.document().content(), budget);
            boolean cut = !content.equals(hit.document().content());
            int tokens = TokenEstimator.estimate(content);
            items.add(new ContextItem(hit.document().stableKey(), hit.document().kind().name(), hit.document().sourceId(),
                    hit.document().fileId(), hit.document().startLine(), hit.document().endLine(), content, hit.score(),
                    hit.rankingMode(), hit.signals(), tokens, cut));
            used += tokens;
            truncated |= cut;
        }
        return new ContextResponse(ranked.projectId(), ranked.snapshotId(), request.query(), request.maxTokens(), used,
                truncated, items, ranked.limitations());
    }

    private static List<String> ranking(Services services) throws Exception {
        return search(services, 30).hits().stream()
                .map(hit -> hit.document().kind() + " " + hit.document().sourceId()).toList();
    }

    private static HybridResponse search(Services services, int limit) throws Exception {
        return services.search().search(services.project(), new HybridRequest(QUERY, limit, 0.0));
    }

    private static ContextResponse context(Services services, int maxDocuments) throws Exception {
        return services.context().build(services.project(), new ContextRequest(QUERY, maxDocuments, 4_000, 800));
    }

    private static List<String> items(ContextResponse context) {
        return context.items().stream().map(item -> item.kind() + " " + item.sourceId()).toList();
    }

    /** One file per declaration; with {@code related}, a relation from the first declaration to itself. */
    private Services services(List<Declaration> declarations, boolean related) throws Exception {
        SemanticCorpusTestDoubles.InMemoryProjectRegistry registry = new SemanticCorpusTestDoubles.InMemoryProjectRegistry();
        RegisteredProject project = registry.registerProject(root, "deduplication");
        Origin origin = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);
        Files.createDirectories(root.resolve("src"));
        List<Symbol> symbols = new ArrayList<>();
        for (Declaration declaration : declarations) {
            String fileId = "src/" + declaration.id() + ".java";
            Files.writeString(root.resolve(fileId), declaration.source() + "\n");
            symbols.add(new Symbol(declaration.id(), "key-" + declaration.id(), SymbolIdentityQuality.CANONICAL,
                    project.id().toString(), null, fileId, null, SymbolKind.METHOD, declaration.name(),
                    declaration.qualifiedName(), null, "java",
                    new SymbolLocation(fileId, 1, 0, 1, 1, PositionEncoding.UTF16_CODE_UNITS),
                    ResolutionStatus.RESOLVED, origin, false, false, Set.of()));
        }
        CodeEntityRef first = new CodeEntityRef(CodeEntityType.SYMBOL, declarations.getFirst().id());
        List<Relationship> relationships = related
                ? List.of(new Relationship("rel-1", project.id().toString(), first, first, null, RelationshipKind.CALLS,
                        null, ResolutionStatus.RESOLVED, InformationNature.FACTUAL, null, origin, List.of()))
                : List.of();
        SemanticCorpusTestDoubles.FixedSnapshotStore snapshots = new SemanticCorpusTestDoubles.FixedSnapshotStore(
                new CodeKnowledgeSnapshot(project.id(), "snapshot-1", symbols, List.of(), relationships));
        ProjectResolver resolver = new ProjectResolver(registry);
        SemanticIndexService index = new SemanticIndexService(resolver, snapshots,
                new SemanticCorpusTestDoubles.InMemoryVectorStore(), Optional.empty());
        HybridSearchService search = new HybridSearchService(resolver, snapshots, index, new SemanticSearchService(index));
        return new Services(project.id().toString(), search, new HybridContextBuilder(search));
    }

    /** {@code name} is only in the {@code SYMBOL} document, {@code qualifiedName} in the {@code FILE} document too. */
    private record Declaration(String id, String name, String qualifiedName, String source) {
    }

    private record Services(String project, HybridSearchService search, HybridContextBuilder context) {
    }
}
