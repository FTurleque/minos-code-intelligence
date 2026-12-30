package com.minos.storage.postgresql.snapshot;

import com.minos.storage.postgresql.support.PostgresConnectionFactory;
import com.minos.storage.postgresql.support.PostgresProjectMutationLock;
import com.minos.storage.postgresql.support.PostgresSnapshotPayloadCodec;
import com.minos.io.ConfinedFileOpener;
import com.minos.diagnostics.SnapshotScratchSpaceExhaustedException;
import com.minos.domain.Relationship;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolOccurrence;
import com.minos.io.PrivateLocalStorage;
import com.minos.io.Sha256;
import com.minos.storage.codec.KnowledgeSnapshotCodecs;
import com.minos.storage.codec.BudgetedViewCache;
import com.minos.storage.codec.QueryViewMemoryBudget;
import com.minos.storage.codec.SnapshotLimits;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.RetainedSnapshot;
import com.minos.store.SnapshotDescriptor;
import com.minos.store.SnapshotQueryView;
import com.minos.store.SnapshotReadView;
import com.minos.store.SymbolSnapshot;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.minos.domain.Preconditions.requireText;

/**
 * Knowledge snapshots stored in PostgreSQL, with the same read views, cache and ceilings as the file store.
 *
 * <p>The size and the format header of the active payload are read with its metadata, before the payload is
 * fetched: a payload above the persisted ceiling is refused without being asked for, and a view that is not cached
 * reserves, on the process-wide {@link QueryViewMemoryBudget}, the larger of its estimated weight and the transient
 * heap of the driver while it fetches the row (AUD-PERF-15).</p>
 */
public final class PostgresCodeKnowledgeSnapshotStore implements CodeKnowledgeSnapshotStore {
    private static final int MAX_ACTIVE_QUERY_RETRIES = 4;
    private static final int MAX_QUERY_CACHE_ENTRIES = 32;
    private static final int BUILD_LOCK_STRIPES = 64;
    private static final int MAX_SCRATCH_NAME_ATTEMPTS = 8;
    private static final String SCRATCH_DIRECTORY = "postgresql-snapshot-scratch";

    private final PostgresConnectionFactory connections;
    private final Path scratchRoot;
    private final Consumer<Path> afterScratchFileCreated;
    private final SnapshotLimits limits;
    private final PostgresSnapshotPayloadCodec codec;
    private final QueryViewMemoryBudget memoryBudget;
    private final long maxQueryCacheWeightBytes;
    private final Consumer<UUID> beforePayloadFetch;
    private final ScratchSpace scratchSpace;
    private final QueryViewMemoryBudget.Tenant budgetTenant = new CacheTenant();
    private final Object cacheLock = new Object();
    private final BudgetedViewCache<CacheKey, SnapshotReadView> queryCache;
    private final ReentrantLock[] buildLocks = buildLocks();
    private long cacheHits;
    private long cacheMisses;

    public PostgresCodeKnowledgeSnapshotStore(PostgresConnectionFactory connections, Path minosHome) throws IOException {
        this(connections, minosHome, created -> { });
    }

    /** A store bound to {@code limits}; tests lower the ceilings to exercise them without a snapshot of that size. */
    PostgresCodeKnowledgeSnapshotStore(PostgresConnectionFactory connections, Path minosHome, SnapshotLimits limits)
            throws IOException {
        this(connections, minosHome, created -> { }, limits);
    }

    /**
     * Test seam: {@code afterScratchFileCreated} runs on each scratch file the instant after it was created and before
     * anything is written to it, which is when a hostile process would put a link in its place. Instance state, so
     * one test cannot leak its step into another.
     */
    PostgresCodeKnowledgeSnapshotStore(
            PostgresConnectionFactory connections, Path minosHome, Consumer<Path> afterScratchFileCreated)
            throws IOException {
        this(connections, minosHome, afterScratchFileCreated, SnapshotLimits.production());
    }

    private PostgresCodeKnowledgeSnapshotStore(
            PostgresConnectionFactory connections, Path minosHome, Consumer<Path> afterScratchFileCreated,
            SnapshotLimits limits) throws IOException {
        this(connections, minosHome, afterScratchFileCreated, limits, QueryViewMemoryBudget.shared(), projectId -> { });
    }

    /**
     * Test seam: {@code memoryBudget} replaces the process budget, and {@code beforePayloadFetch} runs inside the
     * reservation, just before the payload query, so that a test can count payload fetches or hold one.
     */
    PostgresCodeKnowledgeSnapshotStore(
            PostgresConnectionFactory connections, Path minosHome, Consumer<Path> afterScratchFileCreated,
            SnapshotLimits limits, QueryViewMemoryBudget memoryBudget, Consumer<UUID> beforePayloadFetch)
            throws IOException {
        this(connections, minosHome, afterScratchFileCreated, limits, memoryBudget, beforePayloadFetch,
                ScratchSpace.FILE_STORE);
    }

    /** Test seam: {@code scratchSpace} replaces the usable space of the file store that holds the scratch area. */
    PostgresCodeKnowledgeSnapshotStore(
            PostgresConnectionFactory connections, Path minosHome, Consumer<Path> afterScratchFileCreated,
            SnapshotLimits limits, QueryViewMemoryBudget memoryBudget, Consumer<UUID> beforePayloadFetch,
            ScratchSpace scratchSpace) throws IOException {
        this.scratchSpace = Objects.requireNonNull(scratchSpace, "scratchSpace");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.memoryBudget = Objects.requireNonNull(memoryBudget, "memoryBudget");
        this.beforePayloadFetch = Objects.requireNonNull(beforePayloadFetch, "beforePayloadFetch");
        this.codec = new PostgresSnapshotPayloadCodec(limits);
        this.maxQueryCacheWeightBytes = memoryBudget.effectiveCacheCeiling(limits.maxQueryCacheWeightBytes());
        this.queryCache = new BudgetedViewCache<>(MAX_QUERY_CACHE_ENTRIES, maxQueryCacheWeightBytes);
        this.afterScratchFileCreated = Objects.requireNonNull(afterScratchFileCreated, "afterScratchFileCreated");
        this.connections = Objects.requireNonNull(connections, "connections");
        Path home = Objects.requireNonNull(minosHome, "minosHome").toAbsolutePath().normalize();
        this.scratchRoot = home.resolve(SCRATCH_DIRECTORY).toAbsolutePath().normalize();
        if (!scratchRoot.startsWith(home)) {
            throw new IOException("PostgreSQL snapshot scratch directory escapes MINOS home");
        }
        PrivateLocalStorage.ensurePrivateDirectory(scratchRoot);
        requireSafeScratchRoot();
        memoryBudget.register(budgetTenant);
    }

    @Override
    public SymbolSnapshot publish(UUID projectId, String snapshotId, Collection<Symbol> symbols) throws IOException {
        List<Symbol> ordered = symbols.stream().sorted(Comparator.comparing(Symbol::id)).toList();
        CodeKnowledgeSnapshot snapshot = new CodeKnowledgeSnapshot(
                projectId, requireText(snapshotId, "snapshotId"), ordered, List.of(), List.of());
        publishSnapshot(snapshot);
        return new SymbolSnapshot(projectId, snapshotId, ordered);
    }

    @Override
    public CodeKnowledgeSnapshot publish(
            UUID projectId,
            String snapshotId,
            Collection<Symbol> symbols,
            Collection<SymbolOccurrence> occurrences,
            Collection<Relationship> relationships
    ) throws IOException {
        CodeKnowledgeSnapshot snapshot = new CodeKnowledgeSnapshot(
                projectId,
                requireText(snapshotId, "snapshotId"),
                symbols.stream().sorted(Comparator.comparing(Symbol::id)).toList(),
                occurrences.stream().sorted(Comparator.comparing(SymbolOccurrence::id)).toList(),
                relationships.stream().sorted(Comparator.comparing(Relationship::id)).toList());
        publishSnapshot(snapshot);
        return snapshot;
    }

    @Override
    public Optional<SymbolSnapshot> loadActive(UUID projectId) throws IOException {
        return loadActiveReadView(projectId).map(value ->
                new SymbolSnapshot(value.snapshot().projectId(), value.snapshot().snapshotId(), value.snapshot().symbols()));
    }

    @Override
    public Optional<CodeKnowledgeSnapshot> loadActiveKnowledge(UUID projectId) throws IOException {
        return loadActiveReadView(projectId).map(SnapshotReadView::snapshot);
    }

    /** The legacy view shares the cached read view and its in-memory index: nothing is built twice. */
    @Deprecated(since = "1.3.0")
    @Override
    public Optional<SnapshotQueryView> loadActiveQueryView(UUID projectId) throws IOException {
        return loadActiveReadView(projectId).map(SnapshotQueryView::of);
    }

    @Override
    public Optional<SnapshotReadView> loadActiveReadView(UUID projectId) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        for (int attempt = 1; attempt <= MAX_ACTIVE_QUERY_RETRIES; attempt++) {
            Optional<SnapshotMetadata> metadataOptional = activeMetadata(projectId);
            if (metadataOptional.isEmpty()) return Optional.empty();
            SnapshotMetadata metadata = metadataOptional.orElseThrow();
            CacheKey key = new CacheKey(projectId, metadata.snapshotId(), metadata.sha256());
            Optional<SnapshotReadView> cached = cached(key);
            if (cached.isPresent()) return cached;

            ReentrantLock buildLock = buildLocks[Math.floorMod(projectId.hashCode(), buildLocks.length)];
            buildLock.lock();
            try {
                cached = cached(key);
                if (cached.isPresent()) return cached;
                synchronized (cacheLock) { cacheMisses++; }

                // AUD-PERF-15: size refused and weight reserved before the payload is asked for.
                try (QueryViewMemoryBudget.Reservation reservation =
                             memoryBudget.reserve(requiredReservation(metadata))) {
                    // AUD-PERF-09: a scratch area that cannot hold the payload refuses it before it is asked for.
                    requireScratchSpace(metadata.payloadBytes());
                    beforePayloadFetch.accept(projectId);
                    // AUD-PERF-05: the payload asked for is the version whose size was reserved; when it is no longer
                    // active, no row comes back and the resolution starts again from the metadata.
                    Optional<Row> row = activeRow(projectId, metadata);
                    if (row.isPresent()) {
                        Row value = row.orElseThrow();
                        long payloadBytes = Files.size(value.payload());
                        DecodedPayload decoded = decodeVerified(projectId, value);
                        CodeKnowledgeSnapshot snapshot = decoded.snapshot();
                        SnapshotDescriptor descriptor = new SnapshotDescriptor(
                                decoded.formatVersion(),
                                snapshot.snapshotId(),
                                "postgresql:" + snapshot.snapshotId(),
                                metadata.sha256(),
                                metadata.symbolCount(),
                                metadata.occurrenceCount(),
                                metadata.relationshipCount());
                        SnapshotReadView view = SnapshotReadView.indexed(descriptor, snapshot);
                        cache(projectId, key, view, estimateWeight(metadata, payloadBytes, decoded.formatVersion()),
                                reservation);
                        return Optional.of(view);
                    }
                }
            } finally {
                buildLock.unlock();
            }
        }
        throw new IOException("PostgreSQL active snapshot changed repeatedly; retry limit exceeded for project "
                + projectId + " after " + MAX_ACTIVE_QUERY_RETRIES + " attempts");
    }

    /** Ceilings and weight factor this store applies. */
    SnapshotLimits limits() {
        return limits;
    }

    QueryCacheStats queryCacheStats() {
        synchronized (cacheLock) {
            return new QueryCacheStats(cacheHits, cacheMisses, queryCache.evictions(), queryCache.size(),
                    queryCache.cachedWeight(), maxQueryCacheWeightBytes, queryCache.heldWeight());
        }
    }

    private Optional<SnapshotReadView> cached(CacheKey key) {
        synchronized (cacheLock) {
            SnapshotReadView value = queryCache.get(key);
            if (value == null) return Optional.empty();
            cacheHits++;
            return Optional.of(value);
        }
    }

    /**
     * The reservation becomes resident weight under the budget lock, then the cache lock (lock order): a view above
     * the cache ceiling is held alone and stays counted (AUD-PERF-06).
     */
    private void cache(UUID projectId, CacheKey key, SnapshotReadView view, long weight,
                       QueryViewMemoryBudget.Reservation reservation) {
        memoryBudget.convert(reservation, () -> {
            synchronized (cacheLock) {
                removeProjectEntries(projectId, key);
                queryCache.put(key, view, weight);
                return null;
            }
        });
    }

    private void invalidateProjectCache(UUID projectId) {
        synchronized (cacheLock) { removeProjectEntries(projectId, null); }
        memoryBudget.signalReleased();
    }

    private void removeProjectEntries(UUID projectId, CacheKey except) {
        queryCache.removeIf(key -> key.projectId().equals(projectId) && !key.equals(except));
    }

    private void publishSnapshot(CodeKnowledgeSnapshot snapshot) throws IOException {
        // Codec and exact size are chosen, and an oversized snapshot refused, before any I/O: no scratch
        // file, no row, no activation change (A6).
        KnowledgeSnapshotCodecs.Selection selection = codec.select(snapshot);
        long encodedBytes = selection.encodedBytes();
        Path payload = createScratchFile("snapshot-write-");
        try {
            String sha = codec.encode(selection, payload, snapshot).sha256();
            long payloadBytes = Files.size(payload);
            if (payloadBytes != encodedBytes) {
                throw new IOException("PostgreSQL knowledge snapshot encoding length differs from its computed size");
            }
            if (payloadBytes < 1L || payloadBytes > limits.maxPersistedBytes()) {
                throw new IOException("PostgreSQL knowledge snapshot payload exceeds streaming limit");
            }
            try {
                connections.inTransaction(connection -> {
                    PostgresProjectMutationLock.acquire(connection, snapshot.projectId());
                    String existingSha = existingSnapshotSha(connection, snapshot);
                    if (existingSha != null && !existingSha.equals(sha)) {
                        requireSameContent(connection, snapshot, payload);
                    }
                    if (existingSha == null) insertSnapshot(connection, snapshot, payload, payloadBytes, sha);
                    activateSnapshot(connection, snapshot);
                    return null;
                });
                invalidateProjectCache(snapshot.projectId());
            } catch (SQLException exception) {
                throw new IOException("unable to publish PostgreSQL knowledge snapshot", exception);
            }
        } finally {
            Files.deleteIfExists(payload);
        }
    }

    private static String existingSnapshotSha(Connection connection, CodeKnowledgeSnapshot snapshot)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT sha256 FROM knowledge_snapshots WHERE project_id=? AND snapshot_id=?")) {
            statement.setObject(1, snapshot.projectId());
            statement.setString(2, snapshot.snapshotId());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }

    /**
     * The same snapshot identity is already stored with other bytes. That is legitimate when only the format
     * changed (a V2 payload re-imported after V3, ADR 0046): both payloads are decoded in their own format and
     * compared as content. Any other difference is still an identity conflict.
     */
    private void requireSameContent(Connection connection, CodeKnowledgeSnapshot snapshot, Path encodedPayload)
            throws SQLException, IOException {
        Path existing = createScratchFile("snapshot-existing-");
        try {
            String existingSha = copyExistingPayload(connection, snapshot, existing);
            if (!existingSha.equals(new com.minos.storage.codec.SnapshotIntegrityService().checksum(existing))) {
                throw new IOException("PostgreSQL knowledge snapshot checksum mismatch");
            }
            if (!codec.decode(existing).equals(codec.decode(encodedPayload))) {
                throw new IOException(
                        "PostgreSQL snapshot identity already exists with different content: "
                                + snapshot.snapshotId());
            }
        } finally {
            Files.deleteIfExists(existing);
        }
    }

    /** Copies the stored payload of the snapshot identity into {@code target} and returns its recorded SHA-256. */
    private String copyExistingPayload(Connection connection, CodeKnowledgeSnapshot snapshot, Path target)
            throws SQLException, IOException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT payload, sha256 FROM knowledge_snapshots WHERE project_id=? AND snapshot_id=?")) {
            statement.setObject(1, snapshot.projectId());
            statement.setString(2, snapshot.snapshotId());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IOException("PostgreSQL snapshot identity vanished during publication");
                try (InputStream input = result.getBinaryStream(1);
                     OutputStream output = PrivateLocalStorage.openPrivateOutputStream(target)) {
                    copyBounded(input, output, limits.maxPersistedBytes());
                }
                return result.getString(2);
            }
        }
    }

    private static void insertSnapshot(
            Connection connection,
            CodeKnowledgeSnapshot snapshot,
            Path payload,
            long payloadBytes,
            String sha
    ) throws SQLException, IOException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO knowledge_snapshots(project_id,snapshot_id,payload,sha256,symbol_count,"
                        + "occurrence_count,relationship_count) VALUES (?,?,?,?,?,?,?)");
             InputStream input = ConfinedFileOpener.openRegularFileNoFollow(payload)) {
            statement.setObject(1, snapshot.projectId());
            statement.setString(2, snapshot.snapshotId());
            statement.setBinaryStream(3, input, payloadBytes);
            statement.setString(4, sha);
            statement.setInt(5, snapshot.symbols().size());
            statement.setInt(6, snapshot.occurrences().size());
            statement.setInt(7, snapshot.relationships().size());
            statement.executeUpdate();
        }
    }

    private static void activateSnapshot(Connection connection, CodeKnowledgeSnapshot snapshot) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO knowledge_active(project_id,snapshot_id) VALUES (?,?) "
                        + "ON CONFLICT(project_id) DO UPDATE SET snapshot_id=EXCLUDED.snapshot_id")) {
            statement.setObject(1, snapshot.projectId());
            statement.setString(2, snapshot.snapshotId());
            statement.executeUpdate();
        }
    }

    /** Read from the active pointer row alone: no payload is fetched or decoded. */
    @Override
    public Optional<String> activeSnapshotId(UUID projectId) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        return activeMetadata(projectId).map(SnapshotMetadata::snapshotId);
    }

    /** The rows of the active snapshot of one project: {@code knowledge_active} joined to its snapshot. */
    private static final String ACTIVE_SNAPSHOT_FROM = "FROM knowledge_active a JOIN knowledge_snapshots s "
            + "ON s.project_id=a.project_id AND s.snapshot_id=a.snapshot_id WHERE a.project_id=?";

    private Optional<SnapshotMetadata> activeMetadata(UUID projectId) throws IOException {
        try {
            return connections.withConnection(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT s.snapshot_id,s.sha256,s.symbol_count,s.occurrence_count,s.relationship_count,"
                                + "octet_length(s.payload),substring(s.payload from 1 for 8) "
                                + ACTIVE_SNAPSHOT_FROM)) {
                    statement.setObject(1, projectId);
                    try (ResultSet result = statement.executeQuery()) {
                        return readMetadata(result);
                    }
                }
            });
        } catch (SQLException exception) {
            throw new IOException("unable to read PostgreSQL active snapshot metadata", exception);
        }
    }

    private Optional<SnapshotMetadata> readMetadata(ResultSet result) throws SQLException {
        if (!result.next()) return Optional.empty();
        return Optional.of(new SnapshotMetadata(
                result.getString(1), result.getString(2),
                result.getInt(3), result.getInt(4), result.getInt(5),
                result.getLong(6), codec.formatVersionOfHeader(result.getBytes(7))));
    }

    /** The order of {@code PostgresStorageRetentionService}, the active snapshot first; no payload is read. */
    @Override
    public List<RetainedSnapshot> retainedSnapshots(UUID projectId) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        try {
            return connections.withConnection(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("""
                        SELECT s.snapshot_id, s.created_at, a.snapshot_id IS NOT NULL AS active
                        FROM knowledge_snapshots s
                        LEFT JOIN knowledge_active a ON a.project_id=s.project_id AND a.snapshot_id=s.snapshot_id
                        WHERE s.project_id=?
                        ORDER BY active DESC, s.created_at DESC, s.snapshot_id DESC
                        """)) {
                    statement.setObject(1, projectId);
                    try (ResultSet result = statement.executeQuery()) {
                        List<RetainedSnapshot> retained = new ArrayList<>();
                        while (result.next()) {
                            retained.add(new RetainedSnapshot(result.getString(1),
                                    Optional.of(result.getObject(2, OffsetDateTime.class).toInstant()),
                                    result.getBoolean(3)));
                        }
                        return List.copyOf(retained);
                    }
                }
            });
        } catch (SQLException exception) {
            throw new IOException("unable to list PostgreSQL retained snapshots", exception);
        }
    }

    /** The active snapshot is served by the cached view; a historical one never enters the cache. */
    @Override
    public <T> Optional<T> readRetained(UUID projectId, String snapshotId, Function<CodeKnowledgeSnapshot, T> reader)
            throws IOException {
        requireText(snapshotId, "snapshotId");
        Objects.requireNonNull(reader, "reader");
        if (activeSnapshotId(projectId).filter(snapshotId::equals).isPresent()) {
            Optional<T> active = CodeKnowledgeSnapshotStore.super.readRetained(projectId, snapshotId, reader);
            if (active.isPresent()) return active;
        }
        Optional<SnapshotMetadata> metadata = retainedMetadata(projectId, snapshotId);
        return metadata.isEmpty() ? Optional.empty() : readHistorical(projectId, metadata.orElseThrow(), reader);
    }

    private <T> Optional<T> readHistorical(UUID projectId, SnapshotMetadata metadata,
                                           Function<CodeKnowledgeSnapshot, T> reader) throws IOException {
        try (QueryViewMemoryBudget.Reservation ignored = memoryBudget.reserve(requiredReservation(metadata))) {
            requireScratchSpace(metadata.payloadBytes());
            beforePayloadFetch.accept(projectId);
            Optional<Row> row = retainedRow(projectId, metadata);
            return row.isEmpty() ? Optional.empty()
                    : Optional.of(reader.apply(decodeVerified(projectId, row.orElseThrow()).snapshot()));
        }
    }

    private Optional<SnapshotMetadata> retainedMetadata(UUID projectId, String snapshotId) throws IOException {
        try {
            return connections.withConnection(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT snapshot_id,sha256,symbol_count,occurrence_count,relationship_count,"
                                + "octet_length(payload),substring(payload from 1 for 8) "
                                + "FROM knowledge_snapshots WHERE project_id=? AND snapshot_id=?")) {
                    statement.setObject(1, projectId);
                    statement.setString(2, snapshotId);
                    try (ResultSet result = statement.executeQuery()) {
                        return readMetadata(result);
                    }
                }
            });
        } catch (SQLException exception) {
            throw new IOException("unable to read PostgreSQL retained snapshot metadata", exception);
        }
    }

    /** The payload row of the version {@code metadata} describes, unless retention deleted it. */
    private Optional<Row> retainedRow(UUID projectId, SnapshotMetadata metadata) throws IOException {
        try {
            return connections.withConnection(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT snapshot_id,payload,sha256 FROM knowledge_snapshots "
                                + "WHERE project_id=? AND snapshot_id=? AND sha256=?")) {
                    return payloadRow(statement, projectId, metadata);
                }
            });
        } catch (SQLException exception) {
            throw new IOException("unable to load PostgreSQL retained snapshot", exception);
        }
    }

    /** Runs a query of a payload by project, snapshot identifier and SHA-256. */
    private Optional<Row> payloadRow(PreparedStatement statement, UUID projectId, SnapshotMetadata metadata)
            throws SQLException, IOException {
        statement.setObject(1, projectId);
        statement.setString(2, metadata.snapshotId());
        statement.setString(3, metadata.sha256());
        try (ResultSet result = statement.executeQuery()) {
            return result.next() ? Optional.of(readRow(result, metadata.payloadBytes())) : Optional.empty();
        }
    }

    /** The payload row of the version {@code metadata} describes, if that version is still the active one. */
    private Optional<Row> activeRow(UUID projectId, SnapshotMetadata metadata) throws IOException {
        Objects.requireNonNull(projectId, "projectId");
        try {
            return connections.withConnection(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT s.snapshot_id,s.payload,s.sha256 " + ACTIVE_SNAPSHOT_FROM
                                + " AND s.snapshot_id=? AND s.sha256=?")) {
                    return payloadRow(statement, projectId, metadata);
                }
            });
        } catch (SQLException exception) {
            throw new IOException("unable to load PostgreSQL knowledge snapshot", exception);
        }
    }

    private void requireScratchSpace(long payloadBytes) throws IOException {
        long available = scratchSpace.usableBytes(scratchRoot);
        if (available < payloadBytes) throw new SnapshotScratchSpaceExhaustedException(payloadBytes, available);
    }

    /**
     * Copies the payload of the current row to a private scratch file, hashing it while it is copied. A write that
     * fails while the scratch area no longer holds what remains to copy is a scratch-space refusal; any other failure
     * keeps its own error.
     */
    private Row readRow(ResultSet result, long payloadBytes) throws SQLException, IOException {
        Path payload = createScratchFile("snapshot-read-");
        // Hashed while it is copied: the payload is not read a second time to check it.
        MessageDigest digest = Sha256.newDigest();
        try (InputStream input = new DigestInputStream(result.getBinaryStream(2), digest);
             OutputStream output = PrivateLocalStorage.openPrivateOutputStream(payload)) {
            copyBounded(input, output, limits.maxPersistedBytes());
        } catch (IOException exception) {
            long copied = copiedBytes(payload);
            Files.deleteIfExists(payload);
            throw scratchRefusalOr(exception, payloadBytes, copied);
        } catch (Exception exception) {
            Files.deleteIfExists(payload);
            throw exception;
        }
        return new Row(result.getString(1), payload, result.getString(3), HexFormat.of().formatHex(digest.digest()));
    }

    /**
     * Bytes already written to a partial scratch file; 0 when its size cannot be read, which counts the whole payload
     * as still to copy and so leans towards the scratch-space refusal, never towards hiding one.
     */
    private static long copiedBytes(Path payload) {
        try {
            return Files.isRegularFile(payload, LinkOption.NOFOLLOW_LINKS) ? Files.size(payload) : 0L;
        } catch (IOException unreadable) {
            return 0L;
        }
    }

    /** {@code failure} as a scratch-space refusal when the scratch area no longer holds the rest of the payload. */
    private IOException scratchRefusalOr(IOException failure, long payloadBytes, long copiedBytes) {
        long available;
        try {
            available = scratchSpace.usableBytes(scratchRoot);
        } catch (IOException unreadable) {
            failure.addSuppressed(unreadable);
            return failure;
        }
        if (available >= payloadBytes - copiedBytes) return failure;
        SnapshotScratchSpaceExhaustedException refusal = new SnapshotScratchSpaceExhaustedException(payloadBytes, available);
        refusal.initCause(failure);
        return refusal;
    }

    private Path createScratchFile(String prefix) throws IOException {
        requireSafeScratchRoot();
        for (int attempt = 0; attempt < MAX_SCRATCH_NAME_ATTEMPTS; attempt++) {
            Path candidate = scratchRoot.resolve(prefix + UUID.randomUUID() + ".knowledge").normalize();
            if (!scratchRoot.equals(candidate.getParent())) {
                throw new IOException("PostgreSQL snapshot scratch file escapes its private directory");
            }
            try {
                Path created = PrivateLocalStorage.createPrivateFile(candidate);
                afterScratchFileCreated.accept(created);
                return created;
            } catch (FileAlreadyExistsException collision) {
                // UUID collisions are not expected, but CREATE_NEW semantics remain fail-closed.
            }
        }
        throw new IOException("unable to allocate a unique PostgreSQL snapshot scratch file");
    }

    /**
     * A decoded snapshot is as confidential as the code it describes, so the scratch root is
     * re-validated on every allocation: it must still be a real owner-only directory, never a
     * symlink swapped in after construction.
     */
    private void requireSafeScratchRoot() throws IOException {
        if (Files.isSymbolicLink(scratchRoot)
                || !Files.isDirectory(scratchRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("PostgreSQL snapshot scratch path must be a real directory under MINOS home");
        }
        PrivateLocalStorage.verifyPrivateDirectory(scratchRoot);
    }

    private DecodedPayload decodeVerified(UUID projectId, Row row) throws IOException {
        try {
            if (!row.sha256().equals(row.copiedSha256())) {
                throw new IOException("PostgreSQL knowledge snapshot checksum mismatch");
            }
            int formatVersion = codec.formatVersion(row.payload());
            CodeKnowledgeSnapshot snapshot = codec.decode(row.payload());
            if (!projectId.equals(snapshot.projectId()) || !row.snapshotId().equals(snapshot.snapshotId())) {
                throw new IOException("PostgreSQL knowledge snapshot identity mismatch");
            }
            return new DecodedPayload(snapshot, formatVersion);
        } finally {
            Files.deleteIfExists(row.payload());
        }
    }

    private record DecodedPayload(CodeKnowledgeSnapshot snapshot, int formatVersion) { }

    private static void copyBounded(InputStream input, OutputStream output, long maximum) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0L;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            if (read == 0) continue;
            try {
                total = Math.addExact(total, read);
            } catch (ArithmeticException exception) {
                throw new IOException("PostgreSQL knowledge snapshot payload size overflow", exception);
            }
            if (total > maximum) throw new IOException("PostgreSQL knowledge snapshot payload exceeds streaming limit");
            output.write(buffer, 0, read);
        }
    }

    /**
     * What a read of the payload reserves: the larger of the weight of its view and of the transient of the driver
     * while it fetches the row. A payload above the persisted ceiling is refused.
     */
    private long requiredReservation(SnapshotMetadata metadata) throws IOException {
        limits.requirePersistedSize(metadata.payloadBytes());
        return Math.max(estimateWeight(metadata, metadata.payloadBytes(), metadata.headerFormatVersion()),
                limits.fetchTransientBytes(metadata.payloadBytes()));
    }

    private long estimateWeight(SnapshotMetadata metadata, long persistedBytes, int formatVersion) {
        return limits.viewWeightBytes(formatVersion, persistedBytes,
                metadata.symbolCount(), metadata.occurrenceCount(), metadata.relationshipCount());
    }

    private static ReentrantLock[] buildLocks() {
        ReentrantLock[] locks = new ReentrantLock[BUILD_LOCK_STRIPES];
        for (int index = 0; index < locks.length; index++) locks[index] = new ReentrantLock();
        return locks;
    }

    /** {@code copiedSha256} is the SHA-256 of the bytes written to {@code payload}, {@code sha256} the stored one. */
    private record Row(String snapshotId, Path payload, String sha256, String copiedSha256) {
        private Row {
            Objects.requireNonNull(snapshotId, "snapshotId");
            Objects.requireNonNull(payload, "payload");
            Objects.requireNonNull(sha256, "sha256");
        }
    }

    /**
     * Metadata of a stored snapshot, read without its payload: {@code payloadBytes} is the stored size and
     * {@code headerFormatVersion} the version its first eight bytes declare, {@code -1} when they are no header.
     */
    private record SnapshotMetadata(String snapshotId, String sha256, int symbolCount,
                                  int occurrenceCount, int relationshipCount,
                                  long payloadBytes, int headerFormatVersion) { }

    /** The cached and held views of this store, as the memory budget counts and evicts them. */
    private final class CacheTenant implements QueryViewMemoryBudget.Tenant {
        @Override
        public long residentWeightBytes() {
            return queryCache.weight();
        }

        @Override
        public void evictAll() {
            synchronized (cacheLock) { queryCache.clear(); }
        }
    }
    private record CacheKey(UUID projectId, String snapshotId, String sha256) { }

    /** Usable bytes of the file store that holds a directory. */
    @FunctionalInterface
    interface ScratchSpace {
        ScratchSpace FILE_STORE = directory -> Files.getFileStore(directory).getUsableSpace();

        long usableBytes(Path directory) throws IOException;
    }
    /** {@code weightBytes} is the weight of the cached views, {@code heldWeightBytes} that of the view held alone. */
    record QueryCacheStats(long hits, long misses, long evictions, int entries,
                           long weightBytes, long maximumWeightBytes, long heldWeightBytes) { }
}
