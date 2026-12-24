package com.minos.storage.local.store;

import com.minos.io.PrivateLocalStorage;
import com.minos.io.ConfinedFileOpener;
import com.minos.io.BoundedFileLease;
import com.minos.io.DurableAtomicFile;
import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;
import com.minos.semantic.SemanticVector;
import com.minos.semantic.SemanticVectorStore;
import com.minos.semantic.StaleSemanticSyncException;
import com.minos.store.cache.HeapShare;
import com.minos.store.cache.WeightedLruCache;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import static com.minos.domain.Preconditions.requireText;
import static com.minos.diagnostics.PublicErrorMessages.leafName;

/** Local versioned vector store. Rebuild from active snapshots is always authoritative. */
public final class FileSemanticVectorStore implements SemanticVectorStore {

    private static final Object JVM_SYNC_LOCK_MONITOR = new Object();
    private static final Map<Path, SyncLockState> JVM_SYNC_LOCKS = new HashMap<>();
    private static final Duration SYNC_LOCK_TIMEOUT = Duration.ofSeconds(10);

    private static final int MAGIC = 0x4D53454D; // MSEM
    private static final int LEGACY_FORMAT_VERSION = 1;
    /** The first format that records the document version of the index. */
    private static final int FORMAT_VERSION = 3;
    private static final String LEGACY_FILE = "index-v1.bin";
    private static final String PREVIOUS_FILE = "index-v2.bin";
    private static final String CURRENT_FILE = "index-v3.bin";
    private static final int MAX_DOCUMENTS = 2_000_000;
    private static final int MAX_DIMENSIONS = 16_384;
    private static final int MAX_STRING_BYTES = 16 * 1024 * 1024;
    private static final long MAX_INDEX_FILE_BYTES = 384L * 1024L * 1024L;
    private static final long MAX_DECODED_STRING_BYTES = 192L * 1024L * 1024L;
    private static final long MAX_DECODED_VECTOR_BYTES = 192L * 1024L * 1024L;
    public static final long DEFAULT_MAX_CACHE_WEIGHT_BYTES = 256L * 1024L * 1024L;
    /** Fixed weight the cache counts for a document, before its vector and its strings. */
    private static final long MINIMUM_DOCUMENT_WEIGHT_BYTES = 256L;

    private final Path root;
    private final long maxCacheWeightBytes;
    private final Object cacheLock = new Object();
    private final WeightedLruCache<String, CacheEntry> cache;
    private long cacheHits;
    private long cacheMisses;
    private long invalidationEvictions;
    private final ResumePoints resumePoints = new ResumePoints();
    private final ResumePoints documentResumePoints = new ResumePoints();
    /** One lock per project around a full decode: a reader that waits finds the index in the cache. */
    private final Map<String, Object> decodeLocks = new ConcurrentHashMap<>();
    /** The file, by project, that a full decode produced an index the cache refused to keep. */
    private final Map<String, FileStamp> cacheRefusals = new HashMap<>();

    public FileSemanticVectorStore(Path root) throws IOException {
        this(root, DEFAULT_MAX_CACHE_WEIGHT_BYTES);
    }

    FileSemanticVectorStore(Path root, long maxCacheWeightBytes) throws IOException {
        this(root, maxCacheWeightBytes, Runtime.getRuntime().maxMemory());
    }

    /**
     * Test seam: the index cache keeps the smaller of {@code maxCacheWeightBytes} and its share of
     * {@code maximumHeapBytes} (AUD-PERF-04).
     */
    FileSemanticVectorStore(Path root, long maxCacheWeightBytes, long maximumHeapBytes) throws IOException {
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        if (maxCacheWeightBytes < 1L) throw new IllegalArgumentException("maxCacheWeightBytes must be positive");
        this.maxCacheWeightBytes = HeapShare.LOCAL_VECTOR_INDEX.ceiling(maxCacheWeightBytes, maximumHeapBytes);
        this.cache = new WeightedLruCache<>(Integer.MAX_VALUE, this.maxCacheWeightBytes);
        DurableAtomicFile.ensureDirectory(this.root, "semantic index root");
    }

    @Override
    public Optional<IndexSnapshot> load(String projectId) throws IOException {
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) {
            removeCached(projectId, false);
            return Optional.empty();
        }
        requireIndexFileSize(file);
        Optional<IndexSnapshot> cached = cachedSnapshot(projectId, file);
        if (cached.isPresent()) return cached;
        synchronized (decodeLocks.computeIfAbsent(projectId, ignored -> new Object())) {
            // Another reader may have decoded the index while this one waited for the lock.
            cached = cachedSnapshot(projectId, file);
            if (cached.isPresent()) return cached;
            return Optional.of(decode(projectId, file));
        }
    }

    private Optional<IndexSnapshot> cachedSnapshot(String projectId, Path file) throws IOException {
        CacheEntry cached;
        synchronized (cacheLock) { cached = cache.get(projectId); }
        if (cached == null) return Optional.empty();
        if (!cached.matches(file)) {
            removeCached(projectId, false);
            return Optional.empty();
        }
        synchronized (cacheLock) {
            CacheEntry current = cache.get(projectId);
            if (current != cached) return Optional.empty();
            cacheHits++;
            return Optional.of(cached.snapshot());
        }
    }

    private IndexSnapshot decode(String projectId, Path file) throws IOException {
        synchronized (cacheLock) { cacheMisses++; }
        DecodeBudget budget = new DecodeBudget();
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(file)))) {
            if (input.readInt() != MAGIC) throw new IOException("invalid semantic index magic: " + leafName(file));
            int version = supported(input.readInt());
            String storedProject = readString(input, budget);
            String snapshotId = readString(input, budget);
            String providerId = readString(input, budget);
            String modelId = readString(input, budget);
            int dimensions = input.readInt();
            int documentVersion = readDocumentVersion(input, version);
            long builtAt = input.readLong();
            int count = input.readInt();
            if (!projectId.equals(storedProject)) throw new IOException("semantic index project mismatch");
            if (dimensions < 1 || dimensions > MAX_DIMENSIONS) throw new IOException("invalid semantic dimensions");
            if (count < 0 || count > MAX_DOCUMENTS) throw new IOException("invalid semantic document count");
            List<IndexedDocument> documents = new ArrayList<>(Math.min(count, 16_384));
            for (int i = 0; i < count; i++) {
                documents.add(readIndexedDocument(input, budget, version, dimensions, storedProject, snapshotId));
            }
            if (input.read() != -1) throw new IOException("unexpected trailing semantic index data");
            IndexSnapshot snapshot = new IndexSnapshot(storedProject, snapshotId, providerId, modelId,
                    dimensions, documentVersion, builtAt, documents);
            CacheEntry entry = CacheEntry.capture(file, snapshot);
            boolean held = putCached(projectId, entry);
            rememberCacheRefusal(projectId,
                    held ? null : new FileStamp(file, entry.sizeBytes(), entry.lastModifiedMillis()));
            return snapshot;
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        }
    }

    private static int supported(int version) throws IOException {
        if (version < LEGACY_FORMAT_VERSION || version > FORMAT_VERSION) {
            throw new IOException("unsupported semantic index version: " + version);
        }
        return version;
    }

    private static int readDocumentVersion(DataInputStream input, int version) throws IOException {
        if (version < FORMAT_VERSION) return UNRECORDED_DOCUMENT_VERSION;
        int documentVersion = input.readInt();
        if (documentVersion < 1) throw new IOException("invalid semantic document version");
        return documentVersion;
    }

    private static IndexedDocument readIndexedDocument(DataInputStream input, DecodeBudget budget, int version,
                                                       int dimensions, String projectId, String snapshotId)
            throws IOException {
        SemanticDocument document = new SemanticDocument(
                readString(input, budget), readString(input, budget), projectId, snapshotId,
                SemanticDocumentKind.valueOf(readString(input, budget)),
                readString(input, budget), nullable(readString(input, budget)), input.readInt(), input.readInt(),
                readString(input, budget), readString(input, budget));
        int vectorSize = input.readInt();
        if (vectorSize != dimensions) throw new IOException("semantic vector dimensions mismatch");
        budget.accountVector(vectorSize);
        double[] vector = new double[dimensions];
        for (int d = 0; d < dimensions; d++) {
            vector[d] = version == LEGACY_FORMAT_VERSION ? input.readDouble() : input.readFloat();
        }
        return new IndexedDocument(document, SemanticVector.fromArray(document.stableKey(), vector));
    }

    @Override
    public Optional<IndexMetadata> metadata(String projectId) throws IOException {
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return Optional.empty();
        requireIndexFileSize(file);
        DecodeBudget budget = new DecodeBudget();
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(file)))) {
            if (input.readInt() != MAGIC) throw new IOException("invalid semantic index magic: " + leafName(file));
            int version = supported(input.readInt());
            String storedProject = readString(input, budget);
            String snapshotId = readString(input, budget);
            String providerId = readString(input, budget);
            String modelId = readString(input, budget);
            int dimensions = input.readInt();
            int documentVersion = readDocumentVersion(input, version);
            long builtAt = input.readLong();
            int count = input.readInt();
            if (!projectId.equals(storedProject)) throw new IOException("semantic index project mismatch");
            if (dimensions < 1 || dimensions > MAX_DIMENSIONS || count < 0 || count > MAX_DOCUMENTS) {
                throw new IOException("invalid semantic index metadata");
            }
            return Optional.of(new IndexMetadata(storedProject, snapshotId, providerId, modelId, dimensions,
                    documentVersion, builtAt, count));
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index metadata: " + leafName(file), exception);
        }
    }

    /**
     * Stable key and checksum of every document, read by walking the file: contents and vectors are skipped,
     * neither decoded nor kept, and the index cache is not used.
     */
    @Override
    public Optional<IndexChecksums> checksums(String projectId) throws IOException {
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return Optional.empty();
        requireIndexFileSize(file);
        try (IndexReader reader = IndexReader.open(file, 0L)) {
            IndexHeader header = reader.header(projectId);
            Map<String, String> checksums = new HashMap<>();
            for (int index = 0; index < header.count(); index++) {
                reader.skipString();
                String stableKey = reader.string();
                reader.skipString();
                reader.skipDocumentTail();
                String checksum = reader.string();
                reader.skipVector(header);
                if (checksums.put(stableKey, checksum) != null) {
                    throw new IOException("semantic index holds a stable key twice: " + leafName(file));
                }
            }
            reader.requireEnd();
            return Optional.of(new IndexChecksums(header.metadata(), checksums));
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        }
    }

    /**
     * One page of the stored vectors, read by walking the file from the place the previous page stopped at:
     * only the vectors of the page are decoded, no content is, and the index cache is not used. The file
     * holds its documents in stable-key order; a file that does not is refused. An index in the legacy
     * format, whose order is not guaranteed, is read through the full load.
     */
    @Override
    public Optional<VectorPage> vectorPage(String projectId, String afterStableKey, int limit) throws IOException {
        SemanticVectorStore.requireVectorPageBounds(afterStableKey, limit);
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return Optional.empty();
        requireIndexFileSize(file);
        if (formatVersion(projectId) == LEGACY_FORMAT_VERSION) {
            return SemanticVectorStore.super.vectorPage(projectId, afterStableKey, limit);
        }
        FileStamp stamp = FileStamp.of(file);
        Optional<ResumePoint> resume = resumePoints.following(projectId, stamp, afterStableKey);
        try (IndexReader reader = IndexReader.open(file, resume.map(ResumePoint::offset).orElse(0L))) {
            requireUnchanged(stamp, file);
            EntryWalk walk = EntryWalk.resumedOrStarted(reader, resume, projectId);
            List<StoredVector> vectors = walk.readVectors(afterStableKey, limit);
            resumePoints.remember(projectId, walk.hasMore() && !vectors.isEmpty()
                    ? Optional.of(walk.resumePoint(stamp, vectors.getLast().stableKey()))
                    : Optional.empty());
            return Optional.of(new VectorPage(walk.header.metadata(), vectors, walk.hasMore()));
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        } catch (IllegalArgumentException exception) {
            throw new IOException("invalid semantic index entry: " + leafName(file), exception);
        }
    }

    /**
     * One page of the documents, read by walking the file from the place the previous page of documents
     * stopped at: only the documents of the page are decoded, no vector is, and the index cache is not used.
     * Order, replacement and legacy format are handled as for {@link #vectorPage}.
     */
    @Override
    public Optional<DocumentPage> documentPage(String projectId, String afterStableKey, int limit)
            throws IOException {
        SemanticVectorStore.requireDocumentPageBounds(afterStableKey, limit);
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return Optional.empty();
        requireIndexFileSize(file);
        if (formatVersion(projectId) == LEGACY_FORMAT_VERSION) {
            return SemanticVectorStore.super.documentPage(projectId, afterStableKey, limit);
        }
        FileStamp stamp = FileStamp.of(file);
        Optional<ResumePoint> resume = documentResumePoints.following(projectId, stamp, afterStableKey);
        try (IndexReader reader = IndexReader.open(file, resume.map(ResumePoint::offset).orElse(0L))) {
            requireUnchanged(stamp, file);
            EntryWalk walk = EntryWalk.resumedOrStarted(reader, resume, projectId);
            List<SemanticDocument> documents = walk.readDocuments(afterStableKey, limit);
            if (!walk.hasMore()) reader.requireEnd();
            documentResumePoints.remember(projectId, walk.hasMore() && !documents.isEmpty()
                    ? Optional.of(walk.resumePoint(stamp, documents.getLast().stableKey()))
                    : Optional.empty());
            return Optional.of(new DocumentPage(walk.header.metadata(), documents, walk.hasMore()));
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        } catch (IllegalArgumentException exception) {
            throw new IOException("invalid semantic index entry: " + leafName(file), exception);
        }
    }

    /**
     * One document and its vector. An index the cache already holds answers from the cache; otherwise the file is
     * walked up to the stable key: the entries before it are skipped, neither decoded nor kept, and the walk
     * stops at the first key that follows it.
     */
    @Override
    public Optional<StoredDocument> storedDocument(String projectId, String stableKey) throws IOException {
        requireText(stableKey, "stableKey");
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return Optional.empty();
        requireIndexFileSize(file);
        if (formatVersion(projectId) == LEGACY_FORMAT_VERSION) {
            return SemanticVectorStore.super.storedDocument(projectId, stableKey);
        }
        Optional<IndexSnapshot> cached = cachedSnapshot(projectId, file);
        if (cached.isPresent()) return Optional.of(storedIn(cached.orElseThrow(), stableKey));
        FileStamp stamp = FileStamp.of(file);
        try (IndexReader reader = IndexReader.open(file, 0L)) {
            requireUnchanged(stamp, file);
            EntryWalk walk = new EntryWalk(reader, reader.header(projectId), 0, null);
            return Optional.of(new StoredDocument(walk.header.metadata(), walk.find(stableKey)));
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        } catch (IllegalArgumentException exception) {
            throw new IOException("invalid semantic index entry: " + leafName(file), exception);
        }
    }

    private static StoredDocument storedIn(IndexSnapshot index, String stableKey) {
        Optional<IndexedDocument> found = Optional.empty();
        for (IndexedDocument value : index.documents()) {
            if (stableKey.equals(value.document().stableKey())) {
                found = Optional.of(value);
                break;
            }
        }
        return new StoredDocument(new IndexMetadata(index.projectId(), index.snapshotId(), index.providerId(),
                index.modelId(), index.dimensions(), index.documentVersion(), index.builtAtEpochMilli(),
                index.documents().size()), found);
    }

    /**
     * Ranks {@code query} against the stored vectors. An index the cache can keep is ranked on the loaded index,
     * so that a process that searches repeatedly keeps it warm. An index the cache cannot keep is ranked by two
     * walks of the file, one that keeps the best stable keys and their scores and one that decodes the documents
     * of the result: neither the index nor any other content is retained. Both give the same documents, order
     * and scores.
     */
    @Override
    public List<VectorHit> search(String projectId, SemanticVector query, int limit, double minimumScore)
            throws IOException {
        SemanticVectorStore.requireSearchBounds(query, limit, minimumScore);
        requireText(projectId, "projectId");
        Path file = readableIndexFile(projectId);
        if (file == null) return List.of();
        requireIndexFileSize(file);
        if (formatVersion(projectId) == LEGACY_FORMAT_VERSION || cacheMayHold(projectId, file)) {
            return SemanticVectorStore.super.search(projectId, query, limit, minimumScore);
        }
        return rankByWalking(projectId, file, query, limit, minimumScore);
    }

    /**
     * Whether the cache can keep the index of {@code file}: unless a full decode of this very file was refused
     * by the cache, or the lightest possible index of its header (vectors and per-document overhead alone)
     * already weighs more than the ceiling.
     */
    private boolean cacheMayHold(String projectId, Path file) throws IOException {
        FileStamp refused;
        synchronized (cacheRefusals) {
            refused = cacheRefusals.get(projectId);
        }
        if (refused != null && refused.equals(FileStamp.of(file))) return false;
        IndexMetadata metadata = metadata(projectId).orElseThrow(() -> new IOException("semantic index vanished"));
        long perDocument = (long) metadata.dimensions() * Double.BYTES + MINIMUM_DOCUMENT_WEIGHT_BYTES;
        return metadata.documentCount() * perDocument <= maxCacheWeightBytes;
    }

    private List<VectorHit> rankByWalking(String projectId, Path file, SemanticVector query, int limit,
                                          double minimumScore) throws IOException {
        FileStamp stamp = FileStamp.of(file);
        Ranking ranking = rankKeys(projectId, file, stamp, query, limit, minimumScore);
        if (ranking.keys().isEmpty()) return List.of();
        Map<String, SemanticDocument> documents = documentsOf(projectId, file, stamp, ranking);
        requireUnchanged(stamp, file);
        List<VectorHit> hits = new ArrayList<>(ranking.keys().size());
        for (ScoredKey key : ranking.keys()) hits.add(new VectorHit(documents.get(key.stableKey()), key.score()));
        return List.copyOf(hits);
    }

    /** First walk: the {@code limit} best stable keys with their scores, best first, and the index they come from. */
    private Ranking rankKeys(String projectId, Path file, FileStamp stamp, SemanticVector query, int limit,
                             double minimumScore) throws IOException {
        Comparator<ScoredKey> bestFirst = Comparator.comparingDouble(ScoredKey::score).reversed()
                .thenComparing(ScoredKey::stableKey);
        PriorityQueue<ScoredKey> top = new PriorityQueue<>(limit, bestFirst.reversed());
        try (IndexReader reader = IndexReader.open(file, 0L)) {
            requireUnchanged(stamp, file);
            IndexHeader header = reader.header(projectId);
            if (query.dimensions() != header.metadata().dimensions()) {
                throw new IllegalArgumentException("vector dimensions mismatch");
            }
            EntryWalk walk = new EntryWalk(reader, header, 0, null);
            while (walk.hasMore()) {
                ScoredKey candidate = walk.score(query);
                if (candidate.score() < minimumScore) continue;
                if (top.size() < limit) {
                    top.add(candidate);
                } else if (bestFirst.compare(candidate, top.peek()) < 0) {
                    top.poll();
                    top.add(candidate);
                }
            }
            reader.requireEnd();
            List<ScoredKey> ranked = new ArrayList<>(top);
            ranked.sort(bestFirst);
            return new Ranking(header.metadata(), ranked);
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        }
    }

    /** Second walk: the documents of the ranked keys, from the very index and file the first walk read. */
    private Map<String, SemanticDocument> documentsOf(String projectId, Path file, FileStamp stamp,
                                                      Ranking ranking) throws IOException {
        Set<String> wanted = new HashSet<>();
        for (ScoredKey key : ranking.keys()) wanted.add(key.stableKey());
        Map<String, SemanticDocument> documents = new HashMap<>();
        try (IndexReader reader = IndexReader.open(file, 0L)) {
            requireUnchanged(stamp, file);
            IndexHeader header = reader.header(projectId);
            if (!ranking.metadata().equals(header.metadata())) throw replaced();
            EntryWalk walk = new EntryWalk(reader, header, 0, null);
            while (walk.hasMore() && documents.size() < wanted.size()) walk.collect(wanted, documents);
        } catch (EOFException exception) {
            throw new IOException("truncated semantic index: " + leafName(file), exception);
        } catch (IllegalArgumentException exception) {
            throw new IOException("invalid semantic index entry: " + leafName(file), exception);
        }
        if (documents.size() != wanted.size()) throw replaced();
        return documents;
    }

    /** The best stable keys of a ranking walk, best first, and the metadata of the index it walked. */
    private record Ranking(IndexMetadata metadata, List<ScoredKey> keys) {
    }

    private static IOException replaced() {
        return new IOException("semantic index was replaced while it was read; read it again");
    }

    private static void requireUnchanged(FileStamp stamp, Path file) throws IOException {
        if (!stamp.equals(FileStamp.of(file))) throw replaced();
    }

    /** The place the last page of each project stopped at, for one kind of paged read; its own lock guards it. */
    private static final class ResumePoints {
        private final Map<String, ResumePoint> byProject = new HashMap<>();

        /** The place the previous page of this very file stopped at, when the page asked for follows it. */
        synchronized Optional<ResumePoint> following(String projectId, FileStamp stamp, String afterStableKey) {
            ResumePoint known = byProject.get(projectId);
            boolean follows = known != null && known.stamp().equals(stamp)
                    && known.afterStableKey().equals(afterStableKey);
            return follows ? Optional.of(known) : Optional.empty();
        }

        synchronized void remember(String projectId, Optional<ResumePoint> point) {
            if (point.isEmpty()) byProject.remove(projectId);
            else byProject.put(projectId, point.orElseThrow());
        }

        synchronized void forget(String projectId) {
            byProject.remove(projectId);
        }
    }

    /** The stable key of a document and its score against a query. */
    private record ScoredKey(String stableKey, double score) {
    }

    /** The reading of the entries of an index file from one position, in stable-key order. */
    private static final class EntryWalk {
        private final IndexReader reader;
        private final IndexHeader header;
        private int consumed;
        private String previous;
        private String currentId;

        EntryWalk(IndexReader reader, IndexHeader header, int consumed, String previous) {
            this.reader = reader;
            this.header = header;
            this.consumed = consumed;
            this.previous = previous;
        }

        /** The walk the reader is positioned for: after the resume point when there is one, else at the start. */
        static EntryWalk resumedOrStarted(IndexReader reader, Optional<ResumePoint> resume, String projectId)
                throws IOException {
            return resume.isPresent()
                    ? new EntryWalk(reader, resume.orElseThrow().header(), resume.orElseThrow().consumed(),
                            resume.orElseThrow().afterStableKey())
                    : new EntryWalk(reader, reader.header(projectId), 0, null);
        }

        ResumePoint resumePoint(FileStamp stamp, String lastStableKey) {
            return new ResumePoint(stamp, lastStableKey, reader.position(), consumed, header);
        }

        boolean hasMore() {
            return consumed < header.count();
        }

        /** The stable key of the next entry, once its identifier is read; refuses a key out of order. */
        private String nextKey() throws IOException {
            currentId = reader.string();
            String stableKey = reader.string();
            if (previous != null && previous.compareTo(stableKey) >= 0) {
                throw new IOException("semantic index is not in stable-key order");
            }
            previous = stableKey;
            consumed++;
            return stableKey;
        }

        /** Up to {@code limit} vectors whose stable key follows {@code afterStableKey}; the others are skipped. */
        List<StoredVector> readVectors(String afterStableKey, int limit) throws IOException {
            List<StoredVector> vectors = new ArrayList<>(Math.min(limit, 1_024));
            while (hasMore() && vectors.size() < limit) {
                String stableKey = nextKey();
                SemanticDocumentKind kind = SemanticDocumentKind.valueOf(reader.string());
                reader.skipDocumentTail();
                reader.skipString();
                if (afterStableKey != null && stableKey.compareTo(afterStableKey) <= 0) {
                    reader.skipVector(header);
                } else {
                    vectors.add(new StoredVector(kind, SemanticVector.fromArray(stableKey, reader.vector(header))));
                }
            }
            return vectors;
        }

        /** Up to {@code limit} documents whose stable key follows {@code afterStableKey}; no vector is decoded. */
        List<SemanticDocument> readDocuments(String afterStableKey, int limit) throws IOException {
            List<SemanticDocument> documents = new ArrayList<>(Math.min(limit, 1_024));
            while (hasMore() && documents.size() < limit) {
                String stableKey = nextKey();
                if (afterStableKey != null && stableKey.compareTo(afterStableKey) <= 0) {
                    skipDocument();
                } else {
                    documents.add(document(stableKey));
                }
                reader.skipVector(header);
            }
            return documents;
        }

        /** The document under {@code stableKey} and its vector, or empty; stops at the first greater key. */
        Optional<IndexedDocument> find(String stableKey) throws IOException {
            while (hasMore()) {
                String key = nextKey();
                int order = key.compareTo(stableKey);
                if (order > 0) return Optional.empty();
                if (order < 0) {
                    skipDocument();
                    reader.skipVector(header);
                    continue;
                }
                SemanticDocument document = document(key);
                return Optional.of(new IndexedDocument(document,
                        SemanticVector.fromArray(key, reader.vector(header))));
            }
            return Optional.empty();
        }

        /** The next entry's stable key and its cosine score with {@code query}; contents are skipped. */
        ScoredKey score(SemanticVector query) throws IOException {
            String stableKey = nextKey();
            skipDocument();
            SemanticVector stored = SemanticVector.fromArray(stableKey, reader.vector(header));
            double denominator = query.norm() * stored.norm();
            double score = 0.0;
            if (denominator != 0.0) {
                double dot = 0.0;
                for (int i = 0; i < query.dimensions(); i++) dot += query.valueAt(i) * stored.valueAt(i);
                score = Math.clamp(dot / denominator, -1.0, 1.0);
            }
            return new ScoredKey(stableKey, score);
        }

        /** Reads the next entry; keeps its document when its stable key is wanted, skips it otherwise. */
        void collect(Set<String> wanted, Map<String, SemanticDocument> documents) throws IOException {
            String stableKey = nextKey();
            if (wanted.contains(stableKey)) documents.put(stableKey, document(stableKey));
            else skipDocument();
            reader.skipVector(header);
        }

        /** Kind, source, file, lines, content and checksum of the entry whose identifier and key were read. */
        private SemanticDocument document(String stableKey) throws IOException {
            SemanticDocumentKind kind = SemanticDocumentKind.valueOf(reader.string());
            String sourceId = reader.string();
            String fileId = reader.string();
            int startLine = reader.integer();
            int endLine = reader.integer();
            String content = reader.string();
            String checksum = reader.string();
            IndexMetadata metadata = header.metadata();
            return new SemanticDocument(currentId, stableKey, metadata.projectId(), metadata.snapshotId(), kind,
                    sourceId, nullable(fileId), startLine, endLine, content, checksum);
        }

        private void skipDocument() throws IOException {
            reader.skipString();
            reader.skipDocumentTail();
            reader.skipString();
        }
    }

    @Override
    public void replace(IndexSnapshot requested) throws IOException {
        Objects.requireNonNull(requested, "snapshot");
        // A document marked as reused keeps the vector this store holds for it; the file is rewritten whole.
        IndexSnapshot snapshot = requested.withStoredVectors(
                requested.reusesStoredVectors() ? load(requested.projectId()) : Optional.empty());
        if (snapshot.documents().size() > MAX_DOCUMENTS) throw new IOException("semantic index exceeds document limit");
        if (snapshot.dimensions() > MAX_DIMENSIONS) throw new IOException("semantic index exceeds dimension limit");
        Path directory = ensureProjectDirectory(snapshot.projectId());
        Path target = directory.resolve(CURRENT_FILE);
        Path temporary = PrivateLocalStorage.createPrivateTempFile(directory, "index-v3-", ".tmp");
        List<IndexedDocument> ordered = snapshot.documents().stream()
                .sorted(Comparator.comparing(value -> value.document().stableKey()))
                .toList();
        try {
            try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(PrivateLocalStorage.openPrivateOutputStream(temporary)))) {
                output.writeInt(MAGIC);
                output.writeInt(FORMAT_VERSION);
                writeString(output, snapshot.projectId());
                writeString(output, snapshot.snapshotId());
                writeString(output, snapshot.providerId());
                writeString(output, snapshot.modelId());
                output.writeInt(snapshot.dimensions());
                output.writeInt(snapshot.documentVersion());
                output.writeLong(snapshot.builtAtEpochMilli());
                output.writeInt(ordered.size());
                for (IndexedDocument indexed : ordered) {
                    SemanticDocument document = indexed.document();
                    writeString(output, document.id());
                    writeString(output, document.stableKey());
                    writeString(output, document.kind().name());
                    writeString(output, document.sourceId());
                    writeString(output, document.fileId() == null ? "" : document.fileId());
                    output.writeInt(document.startLine());
                    output.writeInt(document.endLine());
                    writeString(output, document.content());
                    writeString(output, document.checksum());
                    output.writeInt(indexed.vector().dimensions());
                    for (int d = 0; d < indexed.vector().dimensions(); d++) {
                        float compact = (float) indexed.vector().valueAt(d);
                        if (!Float.isFinite(compact)) throw new IOException("semantic vector cannot be represented as float32");
                        output.writeFloat(compact);
                    }
                }
            }
            requireIndexFileSize(temporary);
            DurableAtomicFile.replace(temporary, target, "semantic index replacement");
            Files.deleteIfExists(directory.resolve(LEGACY_FILE));
            Files.deleteIfExists(directory.resolve(PREVIOUS_FILE));
            // Do not construct a second normalized vector graph while the caller still owns `snapshot`.
            // The next load reconstructs the canonical float32 representation from disk under decode budgets.
            removeCached(snapshot.projectId(), false);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public void replaceConditionally(IndexSnapshot next,
                                      String expectedActiveSnapshotId,
                                      ActiveSnapshotIdReader activeSnapshotReader) throws IOException {
        Objects.requireNonNull(next, "next");
        requireText(expectedActiveSnapshotId, "expectedActiveSnapshotId");
        Objects.requireNonNull(activeSnapshotReader, "activeSnapshotReader");
        Path lockDirectory = root.resolve(".sync-locks").toAbsolutePath().normalize();
        DurableAtomicFile.ensureDirectory(lockDirectory, "semantic sync lock directory");
        Path lockFile = lockDirectory.resolve(safeProjectDirectory(next.projectId()) + ".lock")
                .toAbsolutePath().normalize();
        if (!lockFile.startsWith(lockDirectory)) {
            throw new IOException("semantic sync lock file escapes store directory");
        }
        SyncLockState state = retainJvmSyncLock(lockFile);
        try (BoundedFileLease ignored = BoundedFileLease.acquire(
                lockFile, state.lock, SYNC_LOCK_TIMEOUT, "semantic sync lease: " + next.projectId())) {
            Optional<String> currentActive = activeSnapshotReader.read();
            String currentId = currentActive.orElse(null);
            if (!expectedActiveSnapshotId.equals(currentId)) {
                throw new StaleSemanticSyncException(
                        next.projectId(), expectedActiveSnapshotId,
                        currentId != null ? currentId : "absent");
            }
            replace(next);
        } finally {
            releaseJvmSyncLock(lockFile, state);
        }
    }

    @Override
    public void delete(String projectId) throws IOException {
        requireText(projectId, "projectId");
        removeCached(projectId, false);
        Path directory = existingProjectDirectory(projectId);
        if (directory == null) return;
        // Oldest first: an interrupted deletion never makes an index of a former format the one that is read.
        Files.deleteIfExists(directory.resolve(LEGACY_FILE));
        Files.deleteIfExists(directory.resolve(PREVIOUS_FILE));
        Files.deleteIfExists(directory.resolve(CURRENT_FILE));
    }

    public long sizeBytes(String projectId) throws IOException {
        Path file = readableIndexFile(projectId);
        if (file == null) return 0L;
        return requireIndexFileAttributes(file).size();
    }

    /** Returns 0 when absent, otherwise the on-disk semantic index format version. */
    public int formatVersion(String projectId) throws IOException {
        Path file = readableIndexFile(projectId);
        if (file == null) return 0;
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(
                ConfinedFileOpener.openRegularFileNoFollow(file)))) {
            if (input.readInt() != MAGIC) throw new IOException("invalid semantic index magic: " + leafName(file));
            return input.readInt();
        }
    }

    public CacheStats cacheStats() {
        synchronized (cacheLock) {
            return new CacheStats(cacheHits, cacheMisses, cache.evictions() + invalidationEvictions, cache.size(),
                    cache.weight(), maxCacheWeightBytes);
        }
    }

    public Path root() {
        return root;
    }

    private boolean putCached(String projectId, CacheEntry entry) {
        synchronized (cacheLock) {
            return cache.put(projectId, entry, entry.weightBytes());
        }
    }

    private void rememberCacheRefusal(String projectId, FileStamp refused) {
        synchronized (cacheRefusals) {
            if (refused == null) cacheRefusals.remove(projectId);
            else cacheRefusals.put(projectId, refused);
        }
    }

    private void removeCached(String projectId, boolean eviction) {
        synchronized (cacheLock) {
            if (cache.remove(projectId) != null && eviction) invalidationEvictions++;
        }
        resumePoints.forget(projectId);
        documentResumePoints.forget(projectId);
        synchronized (cacheRefusals) {
            cacheRefusals.remove(projectId);
        }
    }

    private Path readableIndexFile(String projectId) throws IOException {
        Path directory = existingProjectDirectory(projectId);
        if (directory == null) return null;
        for (String name : List.of(CURRENT_FILE, PREVIOUS_FILE, LEGACY_FILE)) {
            Path file = directory.resolve(name);
            if (regularIndexFileExists(file)) return file;
        }
        return null;
    }

    private Path ensureProjectDirectory(String projectId) throws IOException {
        Path directory = projectDirectory(projectId);
        DurableAtomicFile.ensureDirectory(directory, "semantic project directory");
        return directory;
    }

    private Path existingProjectDirectory(String projectId) throws IOException {
        Path directory = projectDirectory(projectId);
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) return null;
        if (Files.isSymbolicLink(directory) || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("semantic project entry must be a non-symlink directory: " + leafName(directory));
        }
        return directory;
    }

    private Path projectDirectory(String projectId) {
        return root.resolve(safeProjectDirectory(projectId));
    }

    private static boolean regularIndexFileExists(Path file) throws IOException {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) return false;
        requireIndexFileAttributes(file);
        return true;
    }

    private static BasicFileAttributes requireIndexFileAttributes(Path file) throws IOException {
        if (Files.isSymbolicLink(file)) {
            throw new IOException("semantic index entry must not be a symbolic link: " + leafName(file));
        }
        BasicFileAttributes attributes = Files.readAttributes(
                file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) {
            throw new IOException("semantic index entry must be a regular file: " + leafName(file));
        }
        return attributes;
    }

    private static String safeProjectDirectory(String projectId) {
        requireText(projectId, "projectId");
        if (!projectId.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("projectId contains unsupported path characters");
        }
        return projectId;
    }

    private static SyncLockState retainJvmSyncLock(Path lockFile) {
        synchronized (JVM_SYNC_LOCK_MONITOR) {
            SyncLockState state = JVM_SYNC_LOCKS.computeIfAbsent(lockFile, ignored -> new SyncLockState());
            state.references++;
            return state;
        }
    }

    private static void releaseJvmSyncLock(Path lockFile, SyncLockState state) {
        synchronized (JVM_SYNC_LOCK_MONITOR) {
            state.references--;
            if (state.references < 0) throw new IllegalStateException("semantic JVM sync lock underflow");
            if (state.references == 0) JVM_SYNC_LOCKS.remove(lockFile, state);
        }
    }

    private static final class SyncLockState {
        private final ReentrantLock lock = new ReentrantLock();
        private int references;
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] bytes = Objects.requireNonNull(value, "value").getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_STRING_BYTES) throw new IOException("semantic index string exceeds safety limit");
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static String readString(DataInputStream input, DecodeBudget budget) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("invalid semantic index string length");
        budget.accountString(length);
        byte[] bytes = input.readNBytes(length);
        if (bytes.length != length) throw new EOFException("truncated semantic index string");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void requireIndexFileSize(Path file) throws IOException {
        long size = requireIndexFileAttributes(file).size();
        if (size < 1L || size > MAX_INDEX_FILE_BYTES) {
            throw new IOException("semantic index exceeds persisted byte limit: " + size + "/" + MAX_INDEX_FILE_BYTES);
        }
    }

    /** The file a read was made on, told apart from its replacement by its size and its modification time. */
    private record FileStamp(Path file, long sizeBytes, long lastModifiedMillis) {
        static FileStamp of(Path file) throws IOException {
            BasicFileAttributes attributes = requireIndexFileAttributes(file);
            return new FileStamp(file, attributes.size(), attributes.lastModifiedTime().toMillis());
        }
    }

    /** Where the walk of a file stopped: the next page of the same file starts there without reading again. */
    private record ResumePoint(FileStamp stamp, String afterStableKey, long offset, int consumed, IndexHeader header) {
    }

    private record IndexHeader(int version, IndexMetadata metadata) {
        int count() {
            return metadata.documentCount();
        }

        long vectorBytes() {
            return (long) metadata.dimensions() * (version == LEGACY_FORMAT_VERSION ? Double.BYTES : Float.BYTES);
        }
    }

    /** Sequential reader of an index file that knows its position and skips what it is not asked for. */
    private static final class IndexReader implements Closeable {
        private final DataInputStream input;
        private final DecodeBudget budget = new DecodeBudget();
        private long position;

        private IndexReader(DataInputStream input, long position) {
            this.input = input;
            this.position = position;
        }

        static IndexReader open(Path file, long offset) throws IOException {
            SeekableByteChannel channel = ConfinedFileOpener.openRegularFileNoFollowChannel(file);
            try {
                channel.position(offset);
            } catch (IOException | RuntimeException failure) {
                channel.close();
                throw failure;
            }
            return new IndexReader(new DataInputStream(new BufferedInputStream(Channels.newInputStream(channel))),
                    offset);
        }

        long position() {
            return position;
        }

        IndexHeader header(String projectId) throws IOException {
            if (integer() != MAGIC) throw new IOException("invalid semantic index magic");
            int version = supported(integer());
            String storedProject = string();
            String snapshotId = string();
            String providerId = string();
            String modelId = string();
            int dimensions = integer();
            int documentVersion = readDocumentVersion(input, version);
            if (version >= FORMAT_VERSION) position += Integer.BYTES;
            long builtAt = input.readLong();
            position += Long.BYTES;
            int count = integer();
            if (!projectId.equals(storedProject)) throw new IOException("semantic index project mismatch");
            if (dimensions < 1 || dimensions > MAX_DIMENSIONS || count < 0 || count > MAX_DOCUMENTS) {
                throw new IOException("invalid semantic index metadata");
            }
            return new IndexHeader(version,
                    new IndexMetadata(storedProject, snapshotId, providerId, modelId, dimensions,
                            documentVersion, builtAt, count));
        }

        int integer() throws IOException {
            int value = input.readInt();
            position += Integer.BYTES;
            return value;
        }

        /** A string and its exact length in the file: the position never depends on how the bytes decode. */
        String string() throws IOException {
            int length = integer();
            if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("invalid semantic index string length");
            budget.accountString(length);
            byte[] bytes = input.readNBytes(length);
            if (bytes.length != length) throw new EOFException("truncated semantic index string");
            position += length;
            return new String(bytes, StandardCharsets.UTF_8);
        }

        void skipString() throws IOException {
            int length = integer();
            if (length < 0 || length > MAX_STRING_BYTES) throw new IOException("invalid semantic index string length");
            skip(length);
        }

        /** Source, file, lines and content of a document: what lies between its kind and its checksum. */
        void skipDocumentTail() throws IOException {
            skipString();
            skipString();
            skip(2L * Integer.BYTES);
            skipString();
        }

        double[] vector(IndexHeader header) throws IOException {
            requireVectorSize(header);
            double[] values = new double[header.metadata().dimensions()];
            for (int index = 0; index < values.length; index++) {
                values[index] = header.version() == LEGACY_FORMAT_VERSION ? input.readDouble() : input.readFloat();
            }
            position += header.vectorBytes();
            return values;
        }

        void skipVector(IndexHeader header) throws IOException {
            requireVectorSize(header);
            skip(header.vectorBytes());
        }

        private void requireVectorSize(IndexHeader header) throws IOException {
            if (integer() != header.metadata().dimensions()) throw new IOException("semantic vector dimensions mismatch");
        }

        void requireEnd() throws IOException {
            if (input.read() != -1) throw new IOException("unexpected trailing semantic index data");
        }

        private void skip(long bytes) throws IOException {
            input.skipNBytes(bytes);
            position += bytes;
        }

        @Override
        public void close() throws IOException {
            input.close();
        }
    }

    private static final class DecodeBudget {
        private long stringBytes;
        private long vectorBytes;

        void accountString(long bytes) throws IOException {
            stringBytes = checkedAdd(stringBytes, bytes, "string");
            if (stringBytes > MAX_DECODED_STRING_BYTES) {
                throw new IOException("semantic index decoded strings exceed heap budget");
            }
        }

        void accountVector(int dimensions) throws IOException {
            long bytes;
            try { bytes = Math.multiplyExact((long) dimensions, Double.BYTES); }
            catch (ArithmeticException exception) { throw new IOException("semantic vector byte counter overflow", exception); }
            vectorBytes = checkedAdd(vectorBytes, bytes, "vector");
            if (vectorBytes > MAX_DECODED_VECTOR_BYTES) {
                throw new IOException("semantic index decoded vectors exceed heap budget");
            }
        }

        private static long checkedAdd(long left, long right, String label) throws IOException {
            try { return Math.addExact(left, right); }
            catch (ArithmeticException exception) { throw new IOException("semantic " + label + " byte counter overflow", exception); }
        }
    }

    private static String nullable(String value) {
        return value.isEmpty() ? null : value;
    }

    private static long estimateWeight(IndexSnapshot snapshot) {
        long weight = 1024L;
        for (IndexedDocument indexed : snapshot.documents()) {
            SemanticDocument document = indexed.document();
            weight = saturatingAdd(weight, MINIMUM_DOCUMENT_WEIGHT_BYTES);
            weight = saturatingAdd(weight, (long) indexed.vector().dimensions() * Double.BYTES);
            weight = saturatingAdd(weight, stringWeight(document.id()));
            weight = saturatingAdd(weight, stringWeight(document.stableKey()));
            weight = saturatingAdd(weight, stringWeight(document.sourceId()));
            weight = saturatingAdd(weight, stringWeight(document.fileId()));
            weight = saturatingAdd(weight, stringWeight(document.content()));
            weight = saturatingAdd(weight, stringWeight(document.checksum()));
        }
        return weight;
    }

    private static long stringWeight(String value) {
        return value == null ? 0L : saturatingAdd(40L, (long) value.length() * Character.BYTES);
    }

    private static long saturatingAdd(long left, long right) {
        if (right > Long.MAX_VALUE - left) return Long.MAX_VALUE;
        return left + right;
    }

    private record CacheEntry(IndexSnapshot snapshot, Path file, long sizeBytes, long lastModifiedMillis, long weightBytes) {
        static CacheEntry capture(Path file, IndexSnapshot snapshot) throws IOException {
            BasicFileAttributes attributes = requireIndexFileAttributes(file);
            return new CacheEntry(snapshot, file, attributes.size(), attributes.lastModifiedTime().toMillis(),
                    estimateWeight(snapshot));
        }

        boolean matches(Path candidate) throws IOException {
            if (!file.equals(candidate)) return false;
            BasicFileAttributes attributes = requireIndexFileAttributes(candidate);
            return sizeBytes == attributes.size()
                    && lastModifiedMillis == attributes.lastModifiedTime().toMillis();
        }
    }

    public record CacheStats(
            long hits,
            long misses,
            long evictions,
            int entries,
            long weightBytes,
            long maximumWeightBytes
    ) {
    }
}
