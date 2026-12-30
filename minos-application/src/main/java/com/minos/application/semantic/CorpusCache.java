package com.minos.application.semantic;

import com.minos.store.cache.HeapShare;
import com.minos.store.cache.WeightedLruCache;

import java.util.Objects;
import java.util.UUID;

/**
 * The search corpora kept in memory by one application: that of the hybrid search and those of the search in the
 * documents, per project. They share one instance, hence one ceiling, the {@link HeapShare#HYBRID_CORPUS} share of the
 * heap: two caches of the same share would keep twice as much.
 */
public final class CorpusCache {

    /** What a corpus was built from; a project has at most one corpus of each kind here. */
    enum Kind { HYBRID, DOCUMENTATION, CONFIGURATION }

    record Key(UUID projectId, Kind kind) {
        Key {
            Objects.requireNonNull(projectId, "projectId");
            Objects.requireNonNull(kind, "kind");
        }
    }

    /** A corpus names what it was built from: it only answers a request for the same identity. */
    interface Corpus {
        String identity();
    }

    private final WeightedLruCache<Key, Corpus> corpora;

    public CorpusCache() {
        this(Runtime.getRuntime().maxMemory());
    }

    /** Test seam: this cache keeps the smaller of its ceiling and its share of {@code maximumHeapBytes}. */
    CorpusCache(long maximumHeapBytes) {
        this.corpora = new WeightedLruCache<>(HybridSearchService.DEFAULT_MAX_CORPUS_CACHE_ENTRIES,
                HeapShare.HYBRID_CORPUS.ceiling(
                        HybridSearchService.DEFAULT_MAX_CORPUS_CACHE_WEIGHT_BYTES, maximumHeapBytes));
    }

    /** The corpus of {@code key} if it has this {@code identity}, or {@code null}. */
    synchronized <C extends Corpus> C find(Key key, String identity, Class<C> type) {
        Corpus kept = corpora.get(key);
        return kept != null && kept.identity().equals(identity) ? type.cast(kept) : null;
    }

    /** Keeps {@code built}, unless a concurrent request kept one of the same identity: the answer is the one to use. */
    synchronized <C extends Corpus> C keep(Key key, C built, long weight, Class<C> type) {
        C raced = find(key, built.identity(), type);
        if (raced != null) return raced;
        corpora.put(key, built, weight);
        return built;
    }

    synchronized HybridSearchService.CorpusCacheStats stats() {
        return new HybridSearchService.CorpusCacheStats(corpora.size(), corpora.weight(), corpora.maximumEntries(),
                corpora.maximumWeight(), corpora.evictions());
    }

    /**
     * Upper bound of the heap a string retains: object and array headers (40 bytes) plus the characters at the width
     * the JVM stores, one byte when the string is Latin-1 (compact strings), two otherwise. The 40 bytes assume
     * compressed oops; on a heap of 32 GiB or more they grow by about 8 bytes per string, under 2 % of a long
     * chunk, which the per-document margin measured by {@code HybridCorpusWeightTest} still absorbs.
     */
    static long stringWeight(String value) {
        if (value == null) return 0L;
        return saturatingAdd(40L, (long) value.length() * (isLatin1(value) ? Byte.BYTES : Character.BYTES));
    }

    private static boolean isLatin1(String value) {
        // No early exit: the JIT reads several characters at once, and nearly every source is read to its end anyway.
        int union = 0;
        for (int index = 0; index < value.length(); index++) union |= value.charAt(index);
        return union <= 0xFF;
    }

    static long saturatingAdd(long left, long right) {
        return right > Long.MAX_VALUE - left ? Long.MAX_VALUE : left + right;
    }
}
