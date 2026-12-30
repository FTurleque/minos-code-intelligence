package com.minos.storage.local.store;

import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.SnapshotMemoryExhaustedException;
import com.minos.domain.Symbol;
import com.minos.storage.codec.CodecFixtures;
import com.minos.storage.codec.QueryViewMemoryBudget;
import com.minos.storage.codec.QueryViewWeightFixtures;
import com.minos.storage.codec.SnapshotCodecV2;
import com.minos.storage.codec.SnapshotIntegrityService;
import com.minos.storage.codec.SnapshotLimits;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.RetainedSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The historical snapshot files that retention keeps are listed and read by identifier, outside the view cache. */
class FileSymbolSnapshotStoreRetainedTest {

    private static final Instant BASE = Instant.parse("2026-12-28T10:00:00Z");
    private static final long UNBOUNDED_HEAP = 1L << 40;

    @TempDir
    Path root;

    private final UUID project = UUID.randomUUID();
    private QueryViewMemoryBudget budget;
    private FileSymbolSnapshotStore store;

    @BeforeEach
    void openStore() throws IOException {
        useBudget(QueryViewMemoryBudget.of(UNBOUNDED_HEAP, 50, Duration.ofSeconds(30)));
    }

    @Test
    void theActiveSnapshotComesFirstThenTheHistoricalOnesFromTheMostRecent() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        publish("s3", 3);

        assertEquals(List.of(retained("s3", 3, true), retained("s2", 2, false), retained("s1", 1, false)),
                store.retainedSnapshots(project));
    }

    /** The active snapshot is not always the most recent file: an identical content can be published again. */
    @Test
    void anActiveSnapshotOlderThanTheOthersStillComesFirst() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        publish("s1", 1);

        assertEquals(List.of(retained("s1", 1, true), retained("s2", 2, false)), store.retainedSnapshots(project));
    }

    /** Publishing a content again dates its file again, and retention keeps it longer. */
    @Test
    void aContentPublishedAgainIsAsRecentAsItsLastPublication() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        publish("s1", 3);
        publish("s3", 4);

        assertEquals(List.of(retained("s3", 4, true), retained("s1", 3, false), retained("s2", 2, false)),
                store.retainedSnapshots(project));
    }

    @Test
    void aProjectNeverIndexedRetainsNothing() throws IOException {
        assertEquals(List.of(), store.retainedSnapshots(project));
        assertEquals(Optional.empty(), store.readRetained(project, "s1", CodeKnowledgeSnapshot::symbols));
    }

    @Test
    void aHistoricalSnapshotIsReadByItsIdentifier() throws IOException {
        CodeKnowledgeSnapshot first = publish("s1", 1);
        publish("s2", 2);

        assertEquals(Optional.of(first), store.readRetained(project, "s1", snapshot -> snapshot));
        assertEquals(Optional.empty(), store.readRetained(project, "s0", snapshot -> snapshot));
    }

    /** The oldest format holds symbols only; no pointer tells the format of a historical file. */
    @Test
    void aSymbolOnlySnapshotIsListedAndRead() throws IOException {
        List<Symbol> symbols = CodecFixtures.symbols(project);
        store.publish(project, "s1", symbols);
        dateFilesOf("s1", 1);
        publish("s2", 2);

        assertEquals(List.of("s2", "s1"), identifiers());
        assertEquals(4, store.readRetained(project, "s1", snapshot -> snapshot.symbols().size()).orElseThrow());
    }

    @Test
    void theSameContentInTwoFormatsIsOneSnapshot() throws IOException {
        CodeKnowledgeSnapshot first = publish("s1", 2);
        writeInTheFormerFormat(first, 1);
        assertEquals(2, filesOf("s1").size(), "both formats are on disk");
        assertEquals(List.of(retained("s1", 2, true)), store.retainedSnapshots(project), "the active one is listed once");
        publish("s2", 3);

        assertEquals(List.of(retained("s2", 3, true), retained("s1", 2, false)), store.retainedSnapshots(project));
        assertEquals(Optional.of(first), store.readRetained(project, "s1", snapshot -> snapshot));
    }

    @Test
    void anAlteredHistoricalSnapshotIsRefusedAndTheActiveOneStaysReadable() throws IOException {
        publish("s1", 1);
        CodeKnowledgeSnapshot active = publish("s2", 2);
        Path file = filesOf("s1").getFirst();
        byte[] altered = Files.readAllBytes(file);
        altered[altered.length / 2] ^= 0x01;
        Files.write(file, altered);
        AtomicBoolean read = new AtomicBoolean();

        IOException refused = assertThrows(IOException.class, () -> store.readRetained(project, "s1", snapshot -> {
            read.set(true);
            return snapshot;
        }));

        assertEquals("retained snapshot checksum mismatch", refused.getMessage());
        assertFalse(read.get(), "nothing decoded from an altered file is handed out");
        assertEquals(0L, budget.stats().reservedBytes());
        assertEquals(active, store.loadActiveKnowledge(project).orElseThrow());
    }

    @Test
    void aHeaderThatNamesAnotherSnapshotIsRefusedByTheNameOfTheFile() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        Path file = filesOf("s1").getFirst();
        Path renamed = file.resolveSibling(file.getFileName().toString()
                .replace(new SnapshotIntegrityService().logicalIdHash("s1"),
                        new SnapshotIntegrityService().logicalIdHash("s0")));
        Files.move(file, renamed);

        for (IOException refused : List.of(
                assertThrows(IOException.class, () -> store.retainedSnapshots(project)),
                assertThrows(IOException.class, () -> store.readRetained(project, "s0", snapshot -> snapshot)))) {
            assertEquals("retained snapshot identity does not match its file: " + renamed.getFileName(),
                    refused.getMessage());
            assertFalse(PublicErrorMessages.looksSensitive(refused.getMessage()), refused.getMessage());
        }
    }

    /** A valid snapshot of another project, copied under the directory of this one. */
    @Test
    void aSnapshotOfAnotherProjectIsRefused() throws IOException {
        publish("s2", 2);
        UUID other = UUID.randomUUID();
        store.publish(other, "s1", CodecFixtures.symbols(other));
        SnapshotRepository repository = new SnapshotRepository(root);
        Path foreign = repository.listSnapshotFiles(other).getFirst();
        Path copy = repository.resolveSnapshotFile(project, foreign.getFileName().toString());
        Files.copy(foreign, copy);

        for (IOException refused : List.of(
                assertThrows(IOException.class, () -> store.retainedSnapshots(project)),
                assertThrows(IOException.class, () -> store.readRetained(project, "s1", snapshot -> snapshot)))) {
            assertEquals("retained snapshot identity does not match its file: " + copy.getFileName(),
                    refused.getMessage());
        }
        assertEquals(0L, budget.stats().reservedBytes());
    }

    @Test
    void anUnreadableHeaderIsRefusedByTheNameOfItsFile() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        Path file = filesOf("s1").getFirst();
        Files.write(file, java.util.Arrays.copyOf(Files.readAllBytes(file), 20));

        IOException refused = assertThrows(IOException.class, () -> store.retainedSnapshots(project));

        assertEquals("unreadable retained snapshot " + file.getFileName() + ": truncated snapshot header",
                refused.getMessage());
        assertFalse(PublicErrorMessages.looksSensitive(refused.getMessage()), refused.getMessage());
    }

    @Test
    void theActiveViewIsStillServedByTheCacheAfterAHistoricalRead() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        Object view = store.loadActiveReadView(project).orElseThrow();
        FileSymbolSnapshotStore.CacheStats before = store.cacheStats();

        store.readRetained(project, "s1", CodeKnowledgeSnapshot::snapshotId).orElseThrow();

        assertSame(view, store.loadActiveReadView(project).orElseThrow());
        FileSymbolSnapshotStore.CacheStats after = store.cacheStats();
        assertEquals(before.hits() + 1L, after.hits());
        assertEquals(before.queryViewBuilds(), after.queryViewBuilds());
        assertEquals(before.entries(), after.entries());
    }

    /** The active snapshot asked by its identifier goes through its cached view, not through a second decoding. */
    @Test
    void theActiveSnapshotIsReadFromItsView() throws IOException {
        publish("s1", 1);
        CodeKnowledgeSnapshot view = store.loadActiveKnowledge(project).orElseThrow();

        assertSame(view, store.readRetained(project, "s1", snapshot -> snapshot).orElseThrow());
        assertEquals(1L, store.cacheStats().fullSnapshotLoads());
    }

    /** The counts of the entities are part of the weight: without them a snapshot rich in relations is underestimated. */
    @Test
    void theReservedWeightIsTheOneOfTheActiveViewOfTheSameContent() throws IOException {
        publish("s1", 1);
        store.loadActiveReadView(project).orElseThrow();
        long activeWeight = store.cacheStats().weightBytes();
        publish("s2", 2);

        long reserved = store.readRetained(project, "s1", snapshot -> budget.stats().reservedBytes()).orElseThrow();

        assertTrue(activeWeight > 0L);
        assertEquals(activeWeight, reserved);
        assertEquals(0L, budget.stats().reservedBytes());
    }

    @Test
    void aFailedReadReleasesItsReservation() throws IOException {
        publish("s1", 1);
        publish("s2", 2);

        assertThrows(IllegalStateException.class, () -> store.readRetained(project, "s1", snapshot -> {
            assertTrue(budget.stats().reservedBytes() > 0L);
            throw new IllegalStateException("the reader failed");
        }));

        assertEquals(0L, budget.stats().reservedBytes());
    }

    @Test
    void aSnapshotHeavierThanTheBudgetIsRefusedBeforeItIsBuilt() throws IOException {
        publish("s1", 1);
        store.loadActiveReadView(project).orElseThrow();
        long weight = store.cacheStats().weightBytes();
        publish("s2", 2);
        useBudget(QueryViewMemoryBudget.of(weight, 50, Duration.ofSeconds(30)));
        AtomicBoolean read = new AtomicBoolean();

        SnapshotMemoryExhaustedException refused = assertThrows(SnapshotMemoryExhaustedException.class,
                () -> store.readRetained(project, "s1", snapshot -> read.getAndSet(true)));

        assertTrue(refused.getMessage().startsWith("insufficient memory to load this snapshot"), refused.getMessage());
        assertFalse(read.get());
        assertEquals(0L, budget.stats().reservedBytes());
    }

    @Test
    void aFileAboveThePersistedCeilingIsRefusedBeforeItIsDecoded() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        Path file = filesOf("s1").getFirst();
        long size = Files.size(file);
        store = new FileSymbolSnapshotStore(root, SnapshotLimits.production().withMaxPersistedBytes(size - 1L));

        assertEquals("unreadable retained snapshot " + file.getFileName()
                        + ": snapshot payload exceeds persisted byte limit: " + size + "/" + (size - 1L),
                assertThrows(IOException.class, () -> store.readRetained(project, "s1", snapshot -> snapshot))
                        .getMessage());
    }

    @Test
    void aSnapshotDeletedByRetentionIsNoLongerRead() throws IOException {
        publish("s1", 1);
        publish("s2", 2);
        store.retentionService().deleteHistoricalSnapshots(project,
                filesOf("s1").stream().map(file -> file.getFileName().toString()).toList(), null);

        assertEquals(List.of("s2"), identifiers());
        assertEquals(Optional.empty(), store.readRetained(project, "s1", snapshot -> snapshot));
    }

    private void useBudget(QueryViewMemoryBudget value) throws IOException {
        budget = value;
        store = new FileSymbolSnapshotStore(root, FileSymbolSnapshotStore.DEFAULT_MAX_QUERY_CACHE_ENTRIES,
                SnapshotLimits.production(), FileSymbolSnapshotStore.DEFAULT_MAX_ACTIVE_QUERY_RETRIES,
                ActiveQueryBuildHook.NOOP, budget);
    }

    private CodeKnowledgeSnapshot content(String snapshotId) {
        return QueryViewWeightFixtures.repository(project, snapshotId, 2,
                List.<String[]>of(QueryViewWeightFixtures.ASCII));
    }

    private CodeKnowledgeSnapshot publish(String snapshotId, int minute) throws IOException {
        CodeKnowledgeSnapshot content = content(snapshotId);
        CodeKnowledgeSnapshot published = store.publish(project, snapshotId, content.symbols(), content.occurrences(),
                content.relationships());
        dateFilesOf(snapshotId, minute);
        return published;
    }

    /** The file that a version of MINOS writing V2 left for the same content. */
    private void writeInTheFormerFormat(CodeKnowledgeSnapshot snapshot, int minute) throws IOException {
        SnapshotRepository repository = new SnapshotRepository(root);
        Path temporary = repository.createTemporarySnapshot(project);
        String sha256 = new SnapshotCodecV2().write(temporary, snapshot).sha256();
        repository.publishSnapshot(project, "snapshot-" + new SnapshotIntegrityService()
                .logicalIdHash(snapshot.snapshotId()) + "-" + sha256 + ".knowledge", temporary);
        dateFilesOf(snapshot.snapshotId(), minute);
    }

    /** Dates the files of a snapshot that no test dated yet; the dates never depend on the speed of the host. */
    private void dateFilesOf(String snapshotId, int minute) throws IOException {
        for (Path file : filesOf(snapshotId)) {
            if (Files.getLastModifiedTime(file).toInstant().isAfter(BASE.plus(Duration.ofHours(1)))) {
                Files.setLastModifiedTime(file, FileTime.from(at(minute)));
            }
        }
    }

    private List<Path> filesOf(String snapshotId) throws IOException {
        String prefix = "snapshot-" + new SnapshotIntegrityService().logicalIdHash(snapshotId);
        return new SnapshotRepository(root).listSnapshotFiles(project).stream()
                .filter(file -> file.getFileName().toString().startsWith(prefix)).toList();
    }

    private List<String> identifiers() throws IOException {
        return store.retainedSnapshots(project).stream().map(RetainedSnapshot::snapshotId).toList();
    }

    private static RetainedSnapshot retained(String snapshotId, int minute, boolean active) {
        return new RetainedSnapshot(snapshotId, Optional.of(at(minute)), active);
    }

    private static Instant at(int minute) {
        return BASE.plus(Duration.ofMinutes(minute));
    }
}
