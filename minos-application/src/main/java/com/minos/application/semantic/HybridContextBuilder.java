package com.minos.application.semantic;

import com.minos.context.TokenEstimator;
import com.minos.diagnostics.UsageException;
import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Builds bounded context from hybrid-ranked semantic documents without changing ranking authority. A symbol takes one
 * document of the budget, at the rank, score and signals of the best ranked of its {@code SYMBOL} and {@code CHUNK}
 * documents. Its content is the {@code CHUNK}, the source lines, whenever that document is ranked too.
 */
public final class HybridContextBuilder {

    public static final int MAX_TOKENS = 65_536;
    public static final int MAX_DOCUMENTS = 100;
    private static final int RESPONSE_OVERHEAD_TOKENS = 32;
    private static final String DUPLICATES_OMITTED = "HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED";

    private final HybridSearchService hybridSearch;

    public HybridContextBuilder(HybridSearchService hybridSearch) {
        this.hybridSearch = Objects.requireNonNull(hybridSearch, "hybridSearch");
    }

    public ContextResponse build(String projectReference, ContextRequest request) throws IOException {
        Objects.requireNonNull(request, "request");
        int probe = Math.min(HybridSearchService.MAX_RESULTS, Math.max(request.maxDocuments(), request.maxDocuments() * 3));
        HybridSearchService.HybridResponse ranked = hybridSearch.search(projectReference,
                new HybridSearchService.HybridRequest(request.query(), probe, 0.0));
        Selection selection = new Selection(request, ranked.hits());
        for (HybridSearchService.HybridHit hit : ranked.hits()) {
            if (!selection.accept(hit)) break;
        }
        List<String> limitations = new ArrayList<>(ranked.limitations());
        if (selection.duplicatesOmitted) limitations.add(DUPLICATES_OMITTED);
        return new ContextResponse(ranked.projectId(), ranked.snapshotId(), request.query(),
                request.maxTokens(), Math.min(selection.usedTokens, request.maxTokens()), selection.truncated,
                selection.items, limitations);
    }

    /** The items selected so far, within the budgets of one request. */
    private static final class Selection {

        private final ContextRequest request;
        private final Map<String, SemanticDocument> rankedSources = new HashMap<>();
        private final Set<String> symbols = new HashSet<>();
        private final List<ContextItem> items = new ArrayList<>();
        private int usedTokens = RESPONSE_OVERHEAD_TOKENS;
        private boolean truncated;
        private boolean duplicatesOmitted;

        Selection(ContextRequest request, List<HybridSearchService.HybridHit> hits) {
            this.request = request;
            for (HybridSearchService.HybridHit hit : hits) {
                if (hit.document().kind() == SemanticDocumentKind.CHUNK) {
                    rankedSources.putIfAbsent(hit.document().sourceId(), hit.document());
                }
            }
        }

        /** Reads the next ranked document; false when a budget leaves no room for it. */
        boolean accept(HybridSearchService.HybridHit hit) {
            if (items.size() >= request.maxDocuments() || usedTokens >= request.maxTokens()) {
                truncated = true;
                return false;
            }
            SemanticDocument document = hit.document();
            if (document.kind() != SemanticDocumentKind.FILE) {
                if (!symbols.add(document.sourceId())) {
                    duplicatesOmitted = true;
                    return true;
                }
                document = rankedSources.getOrDefault(document.sourceId(), document);
                duplicatesOmitted |= document != hit.document();
            }
            add(hit, document);
            return true;
        }

        private void add(HybridSearchService.HybridHit hit, SemanticDocument document) {
            int itemBudget = Math.min(request.maxTokensPerDocument(), request.maxTokens() - usedTokens);
            String content = document.content();
            boolean itemTruncated = TokenEstimator.estimate(content) > itemBudget;
            if (itemTruncated) content = TokenEstimator.truncate(content, itemBudget);
            int tokens = TokenEstimator.estimate(content);
            items.add(new ContextItem(
                    document.stableKey(), document.kind().name(), document.sourceId(),
                    document.fileId(), document.startLine(), document.endLine(), content,
                    hit.score(), hit.rankingMode(), hit.signals(), tokens, itemTruncated));
            usedTokens += tokens;
            truncated |= itemTruncated;
        }
    }

    public record ContextRequest(String query, int maxDocuments, int maxTokens, int maxTokensPerDocument) {
        public ContextRequest {
            if (query == null || query.isBlank()) throw new UsageException("query must not be blank");
            if (query.getBytes(StandardCharsets.UTF_8).length > HybridSearchService.MAX_QUERY_UTF8_BYTES) {
                throw new UsageException("query exceeds UTF-8 byte limit: " + HybridSearchService.MAX_QUERY_UTF8_BYTES);
            }
            if (maxDocuments < 1 || maxDocuments > MAX_DOCUMENTS) {
                throw new UsageException("maxDocuments must be between 1 and " + MAX_DOCUMENTS);
            }
            if (maxTokens < 128 || maxTokens > MAX_TOKENS) {
                throw new UsageException("maxTokens must be between 128 and " + MAX_TOKENS);
            }
            if (maxTokensPerDocument < 32 || maxTokensPerDocument > maxTokens) {
                throw new UsageException("maxTokensPerDocument must be between 32 and maxTokens");
            }
        }
        public static ContextRequest defaults(String query) { return new ContextRequest(query, 10, 4_000, 800); }
    }

    public record ContextItem(
            String stableKey, String kind, String sourceId, String fileId,
            int startLine, int endLine, String content, double rankingScore,
            String rankingMode, List<HybridSearchService.RankingSignal> signals,
            int estimatedTokens, boolean truncated) {
        public ContextItem { signals = List.copyOf(Objects.requireNonNull(signals, "signals")); }
    }

    public record ContextResponse(
            String projectId, String snapshotId, String query, int maxTokens, int usedTokens,
            boolean truncated, List<ContextItem> items, List<String> limitations) {
        public ContextResponse {
            items = List.copyOf(Objects.requireNonNull(items, "items"));
            limitations = List.copyOf(Objects.requireNonNull(limitations, "limitations"));
            if (usedTokens > maxTokens) throw new IllegalArgumentException("usedTokens exceeds maxTokens");
        }
    }
}
