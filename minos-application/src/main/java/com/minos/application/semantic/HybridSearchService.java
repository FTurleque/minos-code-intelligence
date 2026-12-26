package com.minos.application.semantic;

import com.minos.application.resolution.ProjectResolver;
import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.Relationship;
import com.minos.registry.RegisteredProject;
import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;
import com.minos.semantic.SemanticVectorStore;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.cache.HeapShare;
import com.minos.store.cache.WeightedLruCache;
import com.minos.diagnostics.UsageException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.UUID;

/** Hybrid lexical + graph + optional semantic ranking. Structural facts remain authoritative. */
public final class HybridSearchService {
    public static final int MAX_RESULTS = 500;
    public static final int MAX_QUERY_UTF8_BYTES = 64 * 1024;
    public static final int DEFAULT_MAX_CORPUS_CACHE_ENTRIES = 64;
    public static final long DEFAULT_MAX_CORPUS_CACHE_WEIGHT_BYTES = 256L * 1024L * 1024L;
    private static final String LEXICAL_SIGNAL = "LEXICAL";

    private final ProjectResolver projects;
    private final CodeKnowledgeSnapshotStore snapshots;
    private final SemanticDocumentFactory documentFactory;
    private final SemanticIndexService semanticIndex;
    private final SemanticSearchService semanticSearch;
    private final WeightedLruCache<UUID, CachedCorpus> corpusCache;

    public HybridSearchService(ProjectResolver projects, CodeKnowledgeSnapshotStore snapshots,
                               SemanticIndexService semanticIndex, SemanticSearchService semanticSearch) {
        this(projects, snapshots, semanticIndex, semanticSearch, Runtime.getRuntime().maxMemory());
    }

    /** Test seam: the corpus cache keeps the smaller of its ceiling and its share of {@code maximumHeapBytes}. */
    HybridSearchService(ProjectResolver projects, CodeKnowledgeSnapshotStore snapshots,
                        SemanticIndexService semanticIndex, SemanticSearchService semanticSearch, long maximumHeapBytes) {
        this.corpusCache = new WeightedLruCache<>(DEFAULT_MAX_CORPUS_CACHE_ENTRIES,
                HeapShare.HYBRID_CORPUS.ceiling(DEFAULT_MAX_CORPUS_CACHE_WEIGHT_BYTES, maximumHeapBytes));
        this.projects = Objects.requireNonNull(projects, "projects");
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.semanticIndex = Objects.requireNonNull(semanticIndex, "semanticIndex");
        this.semanticSearch = Objects.requireNonNull(semanticSearch, "semanticSearch");
        this.documentFactory = new SemanticDocumentFactory();
    }

    public HybridResponse search(String projectReference, HybridRequest request) throws IOException {
        Objects.requireNonNull(request, "request");
        long started = System.nanoTime();
        RegisteredProject project = projects.resolve(projectReference);
        CodeKnowledgeSnapshot snapshot = snapshots.loadActiveKnowledge(project.id())
                .orElseThrow(() -> new IllegalStateException("project has no active knowledge snapshot: " + project.displayName()));
        SemanticIndexService.Status semanticStatus = semanticIndex.statusWithoutSize(projectReference);
        boolean semanticAvailable = semanticStatus.state() == SemanticIndexService.State.READY;
        // The corpus is identified by the index metadata alone: no vector is loaded on the query path, and
        // the documents are read (without their vectors) only when no corpus of that identity is cached.
        SemanticVectorStore.IndexMetadata activeSemanticIndex = semanticAvailable
                ? semanticIndex.vectorStore().metadata(project.id().toString()).orElseThrow() : null;
        String corpusIdentity = activeSemanticIndex == null
                ? snapshot.snapshotId() + ":structured"
                : semanticCorpusIdentity(snapshot, activeSemanticIndex);
        CachedCorpus corpus = corpus(project, snapshot, semanticAvailable, corpusIdentity);
        Map<String, Double> semanticScores = semanticScores(projectReference, request, corpus.documents().size(), semanticAvailable);
        LexicalCorpus.Query lexicalQuery = corpus.lexical().query(request.query());

        // Only the best documents are kept while the corpus is read: a common word matches a large part of it.
        PriorityQueue<ScoredDocument> best = new PriorityQueue<>(ScoredDocument.BEST_FIRST.reversed());
        for (int index = 0; index < corpus.documents().size(); index++) {
            double lexical = lexicalQuery.score(index);
            if (lexical <= 0.0 && !semanticAvailable) continue;
            SemanticDocument document = corpus.documents().get(index);
            double semantic = semanticAvailable ? semanticScores.getOrDefault(document.stableKey(), 0.0) : 0.0;
            if (lexical <= 0.0 && semantic <= 0.0) continue;
            double graph = document.kind() == SemanticDocumentKind.SYMBOL && corpus.maxDegree() > 0
                    ? corpus.graphDegree().getOrDefault(document.sourceId(), 0) / (double) corpus.maxDegree() : 0.0;
            double score = semanticAvailable
                    ? clamp01(0.50 * normalizedSemantic(semantic) + 0.35 * lexical + 0.15 * graph)
                    : clamp01(0.70 * lexical + 0.30 * graph);
            if (score < request.minimumScore()) continue;
            ScoredDocument scored = new ScoredDocument(document, score, lexical, graph, semantic);
            if (best.size() == request.limit()) {
                if (ScoredDocument.BEST_FIRST.compare(scored, best.element()) > 0) continue;
                best.remove();
            }
            best.add(scored);
        }
        List<HybridHit> hits = best.stream().sorted(ScoredDocument.BEST_FIRST)
                .map(scored -> hit(scored, semanticAvailable)).toList();
        List<String> limitations = new ArrayList<>();
        limitations.add("HYBRID_RANKING_IS_DERIVED_SELECTION_NOT_CODE_FACT");
        limitations.add(semanticAvailable ? "SEMANTIC_SIGNAL_IS_HEURISTIC_NOT_STRUCTURAL_FACT"
                : "SEMANTIC_SIGNAL_UNAVAILABLE_STRUCTURED_FALLBACK_USED");
        return new HybridResponse(project.id().toString(), snapshot.snapshotId(), request.query(), semanticAvailable,
                hits, List.copyOf(limitations), elapsedMillis(started));
    }

    private static HybridHit hit(ScoredDocument scored, boolean semanticAvailable) {
        List<RankingSignal> signals = new ArrayList<>();
        if (scored.lexical() > 0.0) signals.add(new RankingSignal(LEXICAL_SIGNAL, scored.lexical(), InformationNature.DERIVED));
        if (scored.graph() > 0.0) signals.add(new RankingSignal("GRAPH", scored.graph(), InformationNature.DERIVED));
        if (semanticAvailable) signals.add(new RankingSignal("SEMANTIC", scored.semantic(), InformationNature.HEURISTIC));
        return new HybridHit(scored.document(), scored.score(), scored.lexical(), scored.graph(), scored.semantic(),
                semanticAvailable ? "LEXICAL_GRAPH_SEMANTIC" : "LEXICAL_GRAPH", signals);
    }

    public List<HybridHit> lexicalBaseline(String projectReference, String query, int limit) throws IOException {
        requireQuery(query);
        RegisteredProject project = projects.resolve(projectReference);
        CodeKnowledgeSnapshot snapshot = snapshots.loadActiveKnowledge(project.id())
                .orElseThrow(() -> new IllegalStateException("project has no active knowledge snapshot: " + project.displayName()));
        CachedCorpus corpus = corpus(project, snapshot, false, snapshot.snapshotId() + ":structured");
        LexicalCorpus.Query lexicalQuery = corpus.lexical().query(query);
        List<HybridHit> hits = new ArrayList<>();
        for (int index = 0; index < corpus.documents().size(); index++) {
            SemanticDocument document = corpus.documents().get(index);
            double lexical = lexicalQuery.score(index);
            if (lexical > 0.0) hits.add(new HybridHit(document, lexical, lexical, 0.0, 0.0, LEXICAL_SIGNAL,
                    List.of(new RankingSignal(LEXICAL_SIGNAL, lexical, InformationNature.DERIVED))));
        }
        return hits.stream().sorted(Comparator.comparingDouble(HybridHit::score).reversed()
                .thenComparing(hit -> hit.document().stableKey())).limit(limit).toList();
    }

    public CorpusCacheStats corpusCacheStats() {
        synchronized (corpusCache) {
            return new CorpusCacheStats(corpusCache.size(), corpusCache.weight(),
                    DEFAULT_MAX_CORPUS_CACHE_ENTRIES, corpusCache.maximumWeight(),
                    corpusCache.evictions());
        }
    }

    private static String semanticCorpusIdentity(CodeKnowledgeSnapshot snapshot,
                                                 SemanticVectorStore.IndexMetadata activeSemanticIndex) {
        return snapshot.snapshotId() + ":semantic:" + activeSemanticIndex.providerId() + ":"
                + activeSemanticIndex.modelId() + ":" + activeSemanticIndex.dimensions() + ":"
                + activeSemanticIndex.builtAtEpochMilli();
    }

    private CachedCorpus corpus(RegisteredProject project, CodeKnowledgeSnapshot snapshot,
                                boolean semantic, String requestedIdentity) throws IOException {
        synchronized (corpusCache) {
            CachedCorpus cached = corpusCache.get(project.id());
            if (cached != null && cached.identity().equals(requestedIdentity)) return cached;
        }
        List<SemanticDocument> documents;
        String corpusIdentity = requestedIdentity;
        if (semantic) {
            // Documents and metadata come from one read: the corpus carries the identity of the index its
            // documents belong to, even if the index was replaced since the metadata was read.
            SemanticVectorStore.IndexDocuments indexed =
                    semanticIndex.vectorStore().documents(project.id().toString()).orElseThrow();
            documents = indexed.documents();
            corpusIdentity = semanticCorpusIdentity(snapshot, indexed.metadata());
        } else {
            documents = documentFactory.build(project, snapshot);
        }
        Map<String, Integer> graphDegree = Map.copyOf(symbolGraphDegree(snapshot.relationships()));
        int maxDegree = graphDegree.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        // The documents are normalized and segmented once, when their corpus is built: what the queries are matched
        // against lives and dies with the corpus (same identity, same eviction).
        LexicalCorpus lexical = LexicalCorpus.of(documents.stream().map(SemanticDocument::content).toList());
        CachedCorpus next = new CachedCorpus(corpusIdentity, documents, lexical, graphDegree, maxDegree);
        long weight = estimateCorpusWeight(next);
        synchronized (corpusCache) {
            CachedCorpus raced = corpusCache.get(project.id());
            if (raced != null && raced.identity().equals(corpusIdentity)) return raced;
            corpusCache.put(project.id(), next, weight);
        }
        return next;
    }

    private Map<String, Double> semanticScores(String projectReference, HybridRequest request, int documentCount,
                                               boolean semanticAvailable) throws IOException {
        if (!semanticAvailable) return Map.of();
        int probe = Math.min(SemanticSearchService.MAX_RESULTS, Math.max(request.limit() * 10, Math.min(documentCount, 200)));
        SemanticSearchService.SearchResponse semantic = semanticSearch.search(projectReference,
                new SemanticSearchService.SearchRequest(request.query(), Math.max(1, probe), -1.0));
        Map<String, Double> scores = new HashMap<>();
        for (SemanticSearchService.SearchHit hit : semantic.hits()) scores.put(hit.document().stableKey(), hit.score());
        return Map.copyOf(scores);
    }

    private static Map<String, Integer> symbolGraphDegree(List<Relationship> relationships) {
        Map<String, Integer> degree = new HashMap<>();
        for (Relationship relationship : relationships) {
            if (relationship.source().type() == CodeEntityType.SYMBOL) degree.merge(relationship.source().id(), 1, Integer::sum);
            if (relationship.target() != null && relationship.target().type() == CodeEntityType.SYMBOL) degree.merge(relationship.target().id(), 1, Integer::sum);
        }
        return degree;
    }

    /**
     * Upper bound of the heap a cached corpus retains; it decides cache admission. Every string counts, those
     * of the lexical corpus included, at the width the JVM actually stores: one byte per character when the
     * string is Latin-1 (compact strings), two otherwise. An ASCII corpus therefore never weighs more than it
     * did when every character counted two bytes, and a CJK or accented one is no longer under-estimated (A6).
     */
    private static long estimateCorpusWeight(CachedCorpus corpus) {
        long weight = saturatingAdd(4_096L, corpus.lexical().weight(HybridSearchService::stringWeight));
        for (SemanticDocument document : corpus.documents()) {
            weight = saturatingAdd(weight, 256L);
            weight = saturatingAdd(weight, stringWeight(document.id()));
            weight = saturatingAdd(weight, stringWeight(document.stableKey()));
            weight = saturatingAdd(weight, stringWeight(document.sourceId()));
            weight = saturatingAdd(weight, stringWeight(document.fileId()));
            weight = saturatingAdd(weight, stringWeight(document.content()));
            weight = saturatingAdd(weight, stringWeight(document.checksum()));
        }
        for (String key : corpus.graphDegree().keySet()) {
            weight = saturatingAdd(weight, 64L);
            weight = saturatingAdd(weight, stringWeight(key));
        }
        return weight;
    }

    /**
     * Object and array headers (40 bytes) plus the characters at their stored width. The 40 bytes assume
     * compressed oops; on a heap of 32 GiB or more they grow by about 8 bytes per string, under 2 % of a long
     * chunk, which the per-document margin measured by {@code HybridCorpusWeightTest} still absorbs.
     */
    private static long stringWeight(String value) {
        if (value == null) return 0L;
        return saturatingAdd(40L, (long) value.length() * (isLatin1(value) ? Byte.BYTES : Character.BYTES));
    }

    private static boolean isLatin1(String value) {
        // No early exit: the JIT reads several characters at once, and nearly every source is read to its end anyway.
        int union = 0;
        for (int index = 0; index < value.length(); index++) union |= value.charAt(index);
        return union <= 0xFF;
    }

    private static long saturatingAdd(long left, long right) {
        return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
    }

    private static double normalizedSemantic(double score) { return clamp01(score); }
    private static double clamp01(double value) { return Math.clamp(value, 0.0, 1.0); }
    private static long elapsedMillis(long started) { return (System.nanoTime() - started) / 1_000_000L; }

    private static String requireQuery(String query) {
        if (query == null || query.isBlank()) throw new UsageException("query must not be blank");
        if (query.getBytes(StandardCharsets.UTF_8).length > MAX_QUERY_UTF8_BYTES) {
            throw new UsageException("query exceeds UTF-8 byte limit: " + MAX_QUERY_UTF8_BYTES);
        }
        return query;
    }

    /** A document that matches a query; the order is total, since a corpus never holds two equal stable keys. */
    private record ScoredDocument(SemanticDocument document, double score, double lexical, double graph, double semantic) {
        private static final Comparator<ScoredDocument> BEST_FIRST = Comparator.comparingDouble(ScoredDocument::score)
                .reversed().thenComparing(scored -> scored.document().stableKey());
    }
    private record CachedCorpus(String identity, List<SemanticDocument> documents, LexicalCorpus lexical,
                                Map<String, Integer> graphDegree, int maxDegree) {
        CachedCorpus {
            documents = List.copyOf(documents);
            graphDegree = Map.copyOf(graphDegree);
        }
    }

    public record HybridRequest(String query, int limit, double minimumScore) {
        public HybridRequest {
            query = requireQuery(query);
            if (limit < 1 || limit > MAX_RESULTS) throw new UsageException("limit must be between 1 and " + MAX_RESULTS);
            if (!Double.isFinite(minimumScore) || minimumScore < 0.0 || minimumScore > 1.0) throw new UsageException("minimumScore must be between 0 and 1");
        }
        public static HybridRequest defaults(String query) { return new HybridRequest(query, 20, 0.0); }
    }
    public record RankingSignal(String type, double score, InformationNature nature) {
        public RankingSignal {
            if (type == null || type.isBlank()) throw new IllegalArgumentException("type must not be blank");
            if (!Double.isFinite(score)) throw new IllegalArgumentException("score must be finite");
            Objects.requireNonNull(nature, "nature");
        }
    }
    public record HybridHit(SemanticDocument document, double score, double lexicalScore, double graphScore,
                            double semanticScore, String rankingMode, List<RankingSignal> signals) {
        public HybridHit {
            Objects.requireNonNull(document, "document");
            if (rankingMode == null || rankingMode.isBlank()) throw new IllegalArgumentException("rankingMode must not be blank");
            signals = List.copyOf(Objects.requireNonNull(signals, "signals"));
        }
    }
    public record HybridResponse(String projectId, String snapshotId, String query, boolean semanticAvailable,
                                 List<HybridHit> hits, List<String> limitations, long latencyMillis) {
        public HybridResponse { hits = List.copyOf(Objects.requireNonNull(hits, "hits")); limitations = List.copyOf(Objects.requireNonNull(limitations, "limitations")); }
    }
    public record CorpusCacheStats(int entries, long weightBytes, int maximumEntries,
                                   long maximumWeightBytes, long evictions) { }
}
