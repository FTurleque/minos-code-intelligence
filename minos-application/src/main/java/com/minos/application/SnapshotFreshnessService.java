package com.minos.application;

import com.minos.application.SnapshotFreshness.Compared;
import com.minos.application.SnapshotFreshness.Unknown;
import com.minos.application.SnapshotFreshness.UnknownReason;
import com.minos.application.resolution.ProjectResolver;
import com.minos.incremental.ProjectChangeSet;
import com.minos.incremental.ProjectFingerprint;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.incremental.ProjectFingerprintSnapshot;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.cache.HeapShare;
import com.minos.store.cache.WeightedLruCache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

/**
 * Tells whether the files of a project changed since its active snapshot was indexed, by comparing the tree with the
 * fingerprint kept for that snapshot.
 *
 * <p>It only reads: it takes no indexing lease, and it holds neither the indexer registry nor the provider runtimes,
 * so it cannot negotiate a provider or inspect a runtime.</p>
 *
 * <p>A comparison reads every file, so it is reused for the same project and snapshot during {@link #REUSE_DELAY},
 * counted on a monotonic clock from the end of the read: the first call after it reads the tree again. An unknown
 * state is never reused, nor is a comparison whose paths are too long to be remembered.</p>
 */
public final class SnapshotFreshnessService {

    /** Most changed paths one answer names. */
    public static final int MAX_CHANGED_FILES = 1_000;

    /** How long a comparison is reused; {@link SnapshotFreshness#REUSE_LIMITATION} states it. */
    static final Duration REUSE_DELAY = Duration.ofSeconds(5);
    private static final int REMEMBERED_PROJECTS = 64;
    /** Heap of the remembered paths, all projects together; a small heap lowers it to the share left to requests. */
    private static final long REMEMBERED_WEIGHT_BYTES = 2L << 20;
    /** Object headers, length and reference of one path, above what a string of any encoding uses. */
    private static final long PATH_OVERHEAD_BYTES = 64L;
    private static final int LOCK_STRIPES = 16;

    /** Reads the whole tree of a project. */
    @FunctionalInterface
    interface TreeCapture {
        ProjectFingerprint capture(Path projectRoot) throws IOException;
    }

    private final ProjectResolver resolver;
    private final CodeKnowledgeSnapshotStore snapshotStore;
    private final ProjectFingerprintSnapshotStore fingerprintStore;
    private final ProjectFingerprintService fingerprintService;
    private final TreeCapture treeCapture;
    private final LongSupplier monotonicNanoClock;
    private final WeightedLruCache<UUID, Remembered> remembered =
            new WeightedLruCache<>(REMEMBERED_PROJECTS, HeapShare.ceiling(
                    REMEMBERED_WEIGHT_BYTES, HeapShare.REQUEST_WORK_PERCENT, Runtime.getRuntime().maxMemory()));
    private final ReentrantLock[] compareLocks = new ReentrantLock[LOCK_STRIPES];

    SnapshotFreshnessService(
            ProjectRegistry projectRegistry,
            CodeKnowledgeSnapshotStore snapshotStore,
            ProjectFingerprintSnapshotStore fingerprintStore,
            ProjectFingerprintService fingerprintService
    ) {
        this(projectRegistry, snapshotStore, fingerprintStore, fingerprintService, fingerprintService::capture,
                System::nanoTime);
    }

    SnapshotFreshnessService(
            ProjectRegistry projectRegistry,
            CodeKnowledgeSnapshotStore snapshotStore,
            ProjectFingerprintSnapshotStore fingerprintStore,
            ProjectFingerprintService fingerprintService,
            TreeCapture treeCapture,
            LongSupplier monotonicNanoClock
    ) {
        this.resolver = new ProjectResolver(projectRegistry);
        this.snapshotStore = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.fingerprintStore = Objects.requireNonNull(fingerprintStore, "fingerprintStore");
        this.fingerprintService = Objects.requireNonNull(fingerprintService, "fingerprintService");
        this.treeCapture = Objects.requireNonNull(treeCapture, "treeCapture");
        this.monotonicNanoClock = Objects.requireNonNull(monotonicNanoClock, "monotonicNanoClock");
        for (int index = 0; index < compareLocks.length; index++) compareLocks[index] = new ReentrantLock();
    }

    /**
     * Compares the tree of {@code project} with its active snapshot.
     *
     * @param limit most changed paths to name, from 1 to {@link #MAX_CHANGED_FILES}
     * @throws IOException when the registry, the active snapshot identifier or the tree cannot be read
     */
    public SnapshotFreshness freshness(String project, int limit) throws IOException {
        if (limit < 1 || limit > MAX_CHANGED_FILES) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_CHANGED_FILES);
        }
        RegisteredProject registered = resolver.resolve(project);
        Optional<String> snapshotId = snapshotStore.activeSnapshotId(registered.id());
        if (snapshotId.isEmpty()) return new Unknown(UnknownReason.NO_ACTIVE_SNAPSHOT);
        SnapshotFreshness freshness = rememberedOrCompared(registered, snapshotId.get());
        return freshness instanceof Compared compared ? compared.limitedTo(limit) : freshness;
    }

    /** Concurrent callers of one project share a single read of its tree instead of reading it once each. */
    private SnapshotFreshness rememberedOrCompared(RegisteredProject project, String snapshotId) throws IOException {
        Optional<Compared> reusable = reusable(project.id(), snapshotId);
        if (reusable.isPresent()) return reusable.get();

        ReentrantLock lock = compareLocks[Math.floorMod(project.id().hashCode(), compareLocks.length)];
        lock.lock();
        try {
            reusable = reusable(project.id(), snapshotId);
            if (reusable.isPresent()) return reusable.get();
            SnapshotFreshness freshness = compare(project, snapshotId);
            if (freshness instanceof Compared compared) {
                remembered.put(project.id(), new Remembered(compared, monotonicNanoClock.getAsLong()),
                        weightOf(compared.changedFiles()));
            }
            return freshness;
        } finally {
            lock.unlock();
        }
    }

    private Optional<Compared> reusable(UUID projectId, String snapshotId) {
        Remembered entry = remembered.get(projectId);
        if (entry == null || !entry.compared().snapshotId().equals(snapshotId)) return Optional.empty();
        long age = monotonicNanoClock.getAsLong() - entry.comparedAtNanos();
        return age >= 0L && age < REUSE_DELAY.toNanos() ? Optional.of(entry.compared()) : Optional.empty();
    }

    private SnapshotFreshness compare(RegisteredProject project, String snapshotId) throws IOException {
        Optional<ProjectFingerprintSnapshot> baseline;
        try {
            baseline = activeBaseline(project.id(), snapshotId);
        } catch (IOException failure) {
            // An interrupted read says nothing about the reference.
            if (Thread.currentThread().isInterrupted()) throw failure;
            return new Unknown(UnknownReason.FINGERPRINT_BASELINE_UNREADABLE);
        }
        if (baseline.isEmpty()) return new Unknown(UnknownReason.NO_FINGERPRINT_BASELINE);
        if (!Files.isDirectory(project.rootPath())) return new Unknown(UnknownReason.PROJECT_ROOT_UNAVAILABLE);
        return compared(snapshotId, fingerprintService.compare(
                baseline.get().fingerprint(), treeCapture.capture(project.rootPath())));
    }

    /** The active reference can be the one of an older snapshot: only the reference of {@code snapshotId} counts. */
    private Optional<ProjectFingerprintSnapshot> activeBaseline(UUID projectId, String snapshotId) throws IOException {
        return fingerprintStore.loadActive(projectId)
                .filter(baseline -> baseline.indexSnapshotId().equals(snapshotId));
    }

    private static Compared compared(String snapshotId, ProjectChangeSet changes) {
        List<String> changedFiles = Stream.of(changes.addedFiles(), changes.modifiedFiles(), changes.deletedFiles())
                .flatMap(List::stream).sorted().limit(MAX_CHANGED_FILES).toList();
        // A reference kept under another build descriptor policy has another build hash for the very same files.
        boolean buildDefinitionChanged = changes.projectChanged() && changes.buildDefinitionChanged();
        return new Compared(snapshotId, changes.addedFiles().size(), changes.modifiedFiles().size(),
                changes.deletedFiles().size(), buildDefinitionChanged, changedFiles,
                changes.changedFileCount() > MAX_CHANGED_FILES);
    }

    /** An upper bound of the heap the paths retain: two bytes for each character, and their overhead. */
    private static long weightOf(List<String> paths) {
        return paths.stream().mapToLong(path -> PATH_OVERHEAD_BYTES + 2L * path.length()).sum();
    }

    private record Remembered(Compared compared, long comparedAtNanos) {
    }
}
