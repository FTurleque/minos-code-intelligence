package com.minos.store;

import com.minos.domain.Relationship;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolOccurrence;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Persistence-neutral code-knowledge snapshot contract: the active snapshot, and the ones retention still keeps. */
public interface CodeKnowledgeSnapshotStore {

    SymbolSnapshot publish(UUID projectId, String snapshotId, Collection<Symbol> symbols) throws IOException;

    CodeKnowledgeSnapshot publish(
            UUID projectId,
            String snapshotId,
            Collection<Symbol> symbols,
            Collection<SymbolOccurrence> occurrences,
            Collection<Relationship> relationships
    ) throws IOException;

    Optional<SymbolSnapshot> loadActive(UUID projectId) throws IOException;

    Optional<CodeKnowledgeSnapshot> loadActiveKnowledge(UUID projectId) throws IOException;

    /**
     * Legacy view of the active snapshot, which hands out the in-memory index.
     *
     * @deprecated since 1.3.0: use {@link #loadActiveReadView(UUID)}. Still abstract, so that a store which
     * implements neither read cannot loop; a store that serves the read view implements it with
     * {@code loadActiveReadView(projectId).map(SnapshotQueryView::of)}.
     */
    @Deprecated(since = "1.3.0")
    Optional<SnapshotQueryView> loadActiveQueryView(UUID projectId) throws IOException;

    /**
     * Neutral read view of the active snapshot (ADR 0056). The default derives it from
     * {@link #loadActiveQueryView(UUID)}, sharing its index; a store of the repository redefines it and caches the
     * read view itself.
     */
    @SuppressWarnings("deprecation")
    default Optional<SnapshotReadView> loadActiveReadView(UUID projectId) throws IOException {
        return loadActiveQueryView(projectId).map(SnapshotQueryView::readView);
    }

    /**
     * Identifier of the active snapshot, for callers that need nothing else. The default loads the
     * snapshot; a store that keeps an active pointer answers from it without reading or decoding the
     * snapshot.
     */
    default Optional<String> activeSnapshotId(UUID projectId) throws IOException {
        return loadActiveKnowledge(projectId).map(CodeKnowledgeSnapshot::snapshotId);
    }

    /**
     * The snapshots of the project that can still be read: the active one first, then the historical ones from the
     * most recent to the oldest, each identifier once. The default knows the active one only.
     *
     * <p>No lease is taken, so a listed snapshot can be deleted by retention before it is read.</p>
     */
    default List<RetainedSnapshot> retainedSnapshots(UUID projectId) throws IOException {
        return activeSnapshotId(projectId)
                .map(snapshotId -> List.of(new RetainedSnapshot(snapshotId, Optional.empty(), true)))
                .orElseGet(List::of);
    }

    /**
     * Applies {@code reader} to a retained snapshot, checked as the active one is, and returns what it returns, which
     * must not be null; empty when the snapshot is not retained, or no longer. A store that bounds the memory of its
     * views holds the weight of a historical snapshot only while {@code reader} runs, and never caches it: the reader
     * must not keep the snapshot. The default reads the active snapshot only.
     */
    default <T> Optional<T> readRetained(UUID projectId, String snapshotId, Function<CodeKnowledgeSnapshot, T> reader)
            throws IOException {
        Optional<CodeKnowledgeSnapshot> active =
                loadActiveKnowledge(projectId).filter(snapshot -> snapshot.snapshotId().equals(snapshotId));
        return active.isEmpty() ? Optional.empty() : Optional.of(reader.apply(active.orElseThrow()));
    }
}
