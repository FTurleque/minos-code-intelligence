package com.minos.storage.postgresql.snapshot;

import com.minos.diagnostics.SnapshotMemoryExhaustedException;
import com.minos.storage.codec.QueryViewMemoryBudget;
import com.minos.storage.codec.QueryViewWeightFixtures;
import com.minos.storage.codec.SnapshotLimits;
import com.minos.storage.postgresql.PostgresTestSupport;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.RetainedSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The PostgreSQL store lists and reads the retained snapshots as the file store does. */
class PostgresCodeKnowledgeSnapshotStoreRetainedTest extends PostgresTestSupport {

    private static final Instant BASE = Instant.parse("2026-12-28T10:00:00Z");

    @TempDir
    Path tempDir;

    private final UUID project = UUID.randomUUID();
    private final AtomicInteger payloadFetches = new AtomicInteger();
    private final QueryViewMemoryBudget unbounded = QueryViewMemoryBudget.of(1L << 40, 50, Duration.ofSeconds(30));

    @Test
    void theActiveSnapshotComesFirstThenTheHistoricalOnesFromTheMostRecent() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        CodeKnowledgeSnapshot first = publish(store, "s1", 1);
        publish(store, "s2", 2);
        publish(store, "s3", 3);

        assertEquals(List.of(retained("s3", 3, true), retained("s2", 2, false), retained("s1", 1, false)),
                store.retainedSnapshots(project));
        assertEquals(0, payloadFetches.get(), "listing reads no payload");
        assertEquals(Optional.of(first), store.readRetained(project, "s1", snapshot -> snapshot));
        assertEquals(Optional.empty(), store.readRetained(project, "s0", snapshot -> snapshot));
        assertScratchDirectoryEmpty();
    }

    @Test
    void anActiveSnapshotOlderThanTheOthersStillComesFirst() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        publish(store, "s1", 1);
        publish(store, "s2", 2);
        publish(store, "s1", 1);

        assertEquals(List.of(retained("s1", 1, true), retained("s2", 2, false)), store.retainedSnapshots(project));
    }

    /** The row of a content published again keeps its date, the one that retention sorts by. */
    @Test
    void aContentPublishedAgainKeepsTheDateOfItsFirstPublication() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        CodeKnowledgeSnapshot first = publish(store, "s1", 1);
        publish(store, "s2", 2);
        store.publish(project, "s1", first.symbols(), first.occurrences(), first.relationships());
        publish(store, "s3", 4);

        assertEquals(List.of(retained("s3", 4, true), retained("s2", 2, false), retained("s1", 1, false)),
                store.retainedSnapshots(project));
    }

    @Test
    void anotherProjectRetainsNothing() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        publish(store, "s1", 1);

        assertEquals(List.of(), store.retainedSnapshots(UUID.randomUUID()));
        assertEquals(Optional.empty(), store.readRetained(UUID.randomUUID(), "s1", snapshot -> snapshot));
    }

    @Test
    void anAlteredHistoricalSnapshotIsRefusedAndTheActiveOneStaysReadable() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        publish(store, "s1", 1);
        CodeKnowledgeSnapshot active = publish(store, "s2", 2);
        update("UPDATE knowledge_snapshots SET payload=set_byte(payload, 40, get_byte(payload, 40) # 1) "
                + "WHERE project_id=? AND snapshot_id=?", "s1");

        IOException refused =
                assertThrows(IOException.class, () -> store.readRetained(project, "s1", snapshot -> snapshot));

        assertEquals("PostgreSQL knowledge snapshot checksum mismatch", refused.getMessage());
        assertEquals(0L, unbounded.stats().reservedBytes(), "the reservation is released");
        assertScratchDirectoryEmpty();
        assertEquals(active, store.loadActiveKnowledge(project).orElseThrow());
    }

    @Test
    void theActiveViewIsStillServedByTheCacheAfterAHistoricalRead() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        publish(store, "s1", 1);
        publish(store, "s2", 2);
        Object view = store.loadActiveReadView(project).orElseThrow();
        PostgresCodeKnowledgeSnapshotStore.QueryCacheStats before = store.queryCacheStats();

        store.readRetained(project, "s1", CodeKnowledgeSnapshot::snapshotId).orElseThrow();

        assertSame(view, store.loadActiveReadView(project).orElseThrow());
        assertEquals(before.hits() + 1L, store.queryCacheStats().hits());
        assertEquals(before.misses(), store.queryCacheStats().misses(), "no view was built");
        assertEquals(before.entries(), store.queryCacheStats().entries());
        assertSame(store.loadActiveKnowledge(project).orElseThrow(),
                store.readRetained(project, "s2", snapshot -> snapshot).orElseThrow(), "the active one comes from its view");
    }

    @Test
    void aFailedReadReleasesItsReservation() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), unbounded);
        publish(store, "s1", 1);
        publish(store, "s2", 2);

        assertThrows(IllegalStateException.class, () -> store.readRetained(project, "s1", snapshot -> {
            assertTrue(unbounded.stats().reservedBytes() > 0L);
            throw new IllegalStateException("the reader failed");
        }));

        assertEquals(0L, unbounded.stats().reservedBytes());
    }

    @Test
    void aSnapshotHeavierThanTheBudgetIsRefusedBeforeItsPayloadIsAsked() throws Exception {
        QueryViewMemoryBudget small = QueryViewMemoryBudget.of(1_024L, 50, Duration.ofSeconds(30));
        PostgresCodeKnowledgeSnapshotStore store = store(SnapshotLimits.production(), small);
        publish(store, "s1", 1);
        publish(store, "s2", 2);

        SnapshotMemoryExhaustedException refused = assertThrows(SnapshotMemoryExhaustedException.class,
                () -> store.readRetained(project, "s1", snapshot -> snapshot));

        assertTrue(refused.getMessage().startsWith("insufficient memory to load this snapshot"), refused.getMessage());
        assertEquals(0, payloadFetches.get());
        assertEquals(0L, small.stats().reservedBytes());
    }

    @Test
    void aPayloadAboveThePersistedCeilingIsRefusedBeforeItIsAsked() throws Exception {
        PostgresCodeKnowledgeSnapshotStore publisher = store(SnapshotLimits.production(), unbounded);
        publish(publisher, "s1", 1);
        publish(publisher, "s2", 2);
        PostgresCodeKnowledgeSnapshotStore store =
                store(SnapshotLimits.production().withMaxPersistedBytes(100L), unbounded);

        IOException refused =
                assertThrows(IOException.class, () -> store.readRetained(project, "s1", snapshot -> snapshot));

        assertTrue(refused.getMessage().startsWith("snapshot payload exceeds persisted byte limit: "),
                refused.getMessage());
        assertEquals(0, payloadFetches.get());
    }

    /** The row disappears after its metadata were read: the snapshot is absent, and nothing stays reserved. */
    @Test
    void aSnapshotDeletedDuringItsReadIsAbsent() throws Exception {
        PostgresCodeKnowledgeSnapshotStore store = new PostgresCodeKnowledgeSnapshotStore(connections, tempDir,
                created -> { }, SnapshotLimits.production(), unbounded, reading -> delete("s1"));
        publish(store, "s1", 1);
        publish(store, "s2", 2);

        assertEquals(Optional.empty(), store.readRetained(project, "s1", snapshot -> snapshot));
        assertEquals(0L, unbounded.stats().reservedBytes());
        assertEquals(List.of(retained("s2", 2, true)), store.retainedSnapshots(project));
    }

    private void delete(String snapshotId) {
        try {
            update("DELETE FROM knowledge_snapshots WHERE project_id=? AND snapshot_id=?", snapshotId);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private PostgresCodeKnowledgeSnapshotStore store(SnapshotLimits limits, QueryViewMemoryBudget budget)
            throws IOException {
        return new PostgresCodeKnowledgeSnapshotStore(connections, tempDir, created -> { }, limits, budget,
                reading -> payloadFetches.incrementAndGet());
    }

    private CodeKnowledgeSnapshot publish(PostgresCodeKnowledgeSnapshotStore store, String snapshotId, int minute)
            throws Exception {
        CodeKnowledgeSnapshot content = QueryViewWeightFixtures.repository(project, snapshotId, 2,
                List.<String[]>of(QueryViewWeightFixtures.ASCII));
        CodeKnowledgeSnapshot published = store.publish(project, snapshotId, content.symbols(), content.occurrences(),
                content.relationships());
        connections.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE knowledge_snapshots SET created_at=? WHERE project_id=? AND snapshot_id=?")) {
                statement.setObject(1, OffsetDateTime.ofInstant(at(minute), ZoneOffset.UTC));
                statement.setObject(2, project);
                statement.setString(3, snapshotId);
                return statement.executeUpdate();
            }
        });
        return published;
    }

    private void update(String sql, String snapshotId) throws Exception {
        connections.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, project);
                statement.setString(2, snapshotId);
                assertEquals(1, statement.executeUpdate());
                return null;
            }
        });
    }

    private void assertScratchDirectoryEmpty() throws IOException {
        try (Stream<Path> files = Files.list(tempDir.resolve("postgresql-snapshot-scratch"))) {
            assertEquals(List.of(), files.toList());
        }
    }

    private static RetainedSnapshot retained(String snapshotId, int minute, boolean active) {
        return new RetainedSnapshot(snapshotId, Optional.of(at(minute)), active);
    }

    private static Instant at(int minute) {
        return BASE.plus(Duration.ofMinutes(minute));
    }
}
