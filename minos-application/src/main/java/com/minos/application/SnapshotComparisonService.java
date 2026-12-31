package com.minos.application;

import com.minos.application.FileDifferences.Compared;
import com.minos.application.FileDifferences.Paths;
import com.minos.application.FileDifferences.Reason;
import com.minos.application.FileDifferences.Unavailable;
import com.minos.application.resolution.ProjectResolver;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.UsageException;
import com.minos.incremental.ProjectChangeSet;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.incremental.ProjectFingerprintSnapshot;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.registry.ProjectRegistry;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.RetainedSnapshot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Compares a retained snapshot of a project with its active one, through read ports only.
 *
 * <p>The historical snapshot is read first and reduced to its keys, then released; the active view is read next. Two
 * decoded snapshots are never held together. No lease is taken: a snapshot deleted meanwhile is refused, the retention
 * of an indexing never waits for a comparison.</p>
 */
final class SnapshotComparisonService implements SnapshotComparisonQuery {

    private final ProjectResolver resolver;
    private final CodeKnowledgeSnapshotStore snapshotStore;
    private final ProjectFingerprintSnapshotStore fingerprintStore;
    private final ProjectFingerprintService fingerprintService;

    SnapshotComparisonService(
            ProjectRegistry projectRegistry,
            CodeKnowledgeSnapshotStore snapshotStore,
            ProjectFingerprintSnapshotStore fingerprintStore,
            ProjectFingerprintService fingerprintService
    ) {
        this.resolver = new ProjectResolver(projectRegistry);
        this.snapshotStore = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.fingerprintStore = Objects.requireNonNull(fingerprintStore, "fingerprintStore");
        this.fingerprintService = Objects.requireNonNull(fingerprintService, "fingerprintService");
    }

    @Override
    public SnapshotComparison compare(String project, Optional<String> from, int limit) throws IOException {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        }
        UUID projectId = resolver.resolve(project).id();
        List<RetainedSnapshot> retained = snapshotStore.retainedSnapshots(projectId);
        RetainedSnapshot former = former(retained, from);

        Optional<SymbolInventory> before = snapshotStore.readRetained(
                projectId, former.snapshotId(), snapshot -> SymbolInventory.of(snapshot.symbols()));
        if (before.isEmpty()) {
            throw refused(named(former.snapshotId()) + " is no longer retained", snapshotStore.retainedSnapshots(projectId));
        }
        CodeKnowledgeSnapshot active = snapshotStore.loadActiveKnowledge(projectId)
                .orElseThrow(() -> refused("the project has no active snapshot", retained));
        if (active.snapshotId().equals(former.snapshotId())) {
            // It was published again since the list was read.
            throw refused(named(former.snapshotId()) + " is the active one", snapshotStore.retainedSnapshots(projectId));
        }
        return comparison(projectId, former, described(active.snapshotId(), retained), before.orElseThrow(),
                SymbolInventory.of(active.symbols()), limit);
    }

    /** The snapshot to compare with the active one: the requested one, or else the most recent historical one. */
    private static RetainedSnapshot former(List<RetainedSnapshot> retained, Optional<String> from) {
        if (retained.stream().noneMatch(RetainedSnapshot::active)) {
            throw refused("the project has no active snapshot", retained);
        }
        if (from.isEmpty()) {
            return retained.stream().filter(snapshot -> !snapshot.active()).findFirst()
                    .orElseThrow(() -> refused("no earlier snapshot is retained", retained));
        }
        String snapshotId = from.orElseThrow();
        RetainedSnapshot requested = retained.stream().filter(snapshot -> snapshot.snapshotId().equals(snapshotId))
                .findFirst().orElseThrow(() -> refused(named(snapshotId) + " is not retained", retained));
        if (requested.active()) throw refused(named(snapshotId) + " is the active one", retained);
        return requested;
    }

    /** The active snapshot is the one whose view was obtained: it may have been published after the list was read. */
    private static RetainedSnapshot described(String activeId, List<RetainedSnapshot> retained) {
        return new RetainedSnapshot(activeId, retained.stream()
                .filter(snapshot -> snapshot.snapshotId().equals(activeId)).findFirst()
                .flatMap(RetainedSnapshot::publishedAt), true);
    }

    private SnapshotComparison comparison(UUID projectId, RetainedSnapshot from, RetainedSnapshot to,
                                          SymbolInventory before, SymbolInventory after, int limit) throws IOException {
        SymbolPairing pairing = new SymbolPairing(before, after);
        SymbolDifferences added = pairing.added(limit);
        SymbolDifferences removed = pairing.removed(limit);
        SymbolDifferences moved = pairing.moved(limit);
        SymbolDifferences signatureChanged = pairing.signatureChanged(limit);
        FileDifferences files = files(projectId, from.snapshotId(), to.snapshotId(), limit);
        int uncomparable = before.uncomparableCount() + after.uncomparableCount();
        boolean truncated = added.truncated() || removed.truncated() || moved.truncated()
                || signatureChanged.truncated() || files instanceof Compared compared && compared.truncated();

        List<String> limitations = new ArrayList<>(List.of(
                SnapshotComparison.SYMBOL_BODIES_NOT_COMPARED, SnapshotComparison.RELATIONSHIPS_NOT_COMPARED));
        if (uncomparable > 0) limitations.add(SnapshotComparison.SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED);
        if (pairing.ambiguousKeyCount() > 0) limitations.add(SnapshotComparison.AMBIGUOUS_KEYS_NOT_PAIRED);
        if (indexerDiffers(before, after)) limitations.add(SnapshotComparison.INDEXER_DIFFERS);
        if (files instanceof Unavailable) limitations.add(SnapshotComparison.FILE_FINGERPRINT_UNAVAILABLE);

        return new SnapshotComparison(projectId.toString(), from, to,
                before.comparableCount() + after.comparableCount(), added, removed, moved, signatureChanged,
                pairing.ambiguousKeyCount(), uncomparable, files, truncated, limitations);
    }

    /** A snapshot without a symbol of the project names no indexer: nothing says that it differs. */
    private static boolean indexerDiffers(SymbolInventory before, SymbolInventory after) {
        return !before.indexers().isEmpty() && !after.indexers().isEmpty()
                && !before.indexers().equals(after.indexers());
    }

    private FileDifferences files(UUID projectId, String from, String to, int limit) throws IOException {
        Optional<ProjectFingerprintSnapshot> before;
        Optional<ProjectFingerprintSnapshot> after;
        try {
            before = fingerprintStore.load(projectId, from);
            after = fingerprintStore.load(projectId, to);
        } catch (IOException failure) {
            // An interrupted read says nothing about the fingerprints.
            if (Thread.currentThread().isInterrupted()) throw failure;
            return new Unavailable(Reason.FINGERPRINT_UNREADABLE);
        }
        if (before.isEmpty() && after.isEmpty()) return new Unavailable(Reason.BOTH_FINGERPRINTS_MISSING);
        if (before.isEmpty()) return new Unavailable(Reason.FROM_FINGERPRINT_MISSING);
        if (after.isEmpty()) return new Unavailable(Reason.TO_FINGERPRINT_MISSING);
        ProjectChangeSet changes =
                fingerprintService.compare(before.orElseThrow().fingerprint(), after.orElseThrow().fingerprint());
        return new Compared(Paths.of(changes.addedFiles(), limit), Paths.of(changes.modifiedFiles(), limit),
                Paths.of(changes.deletedFiles(), limit));
    }

    private static String named(String snapshotId) {
        return "snapshot \"" + PublicErrorMessages.joinedPublicDetails(List.of(snapshotId)) + "\"";
    }

    /** Each identifier is checked on its own: one that looks like a path hides itself, not the whole refusal. */
    private static UsageException refused(String reason, List<RetainedSnapshot> retained) {
        if (retained.isEmpty()) return new UsageException(reason + "; no snapshot is retained");
        return new UsageException(reason + "; retained snapshots: " + PublicErrorMessages.joinedPublicDetails(
                retained.stream().map(snapshot -> snapshot.snapshotId() + (snapshot.active() ? " (active)" : "")).toList()));
    }
}
