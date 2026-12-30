package com.minos.bootstrap.watch;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.indexing.ProjectIndexingUseCase;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.orchestration.IncrementalIndexingPlanner;
import com.minos.orchestration.IndexerRegistry;
import com.minos.orchestration.IndexingResumePolicy;
import com.minos.orchestration.IndexingRuntimePorts.ActiveSnapshotObservation;
import com.minos.orchestration.IndexingRuntimePorts.IndexerExecutor;
import com.minos.orchestration.IndexingRuntimePorts.IndexingArtifact;
import com.minos.orchestration.IndexingRuntimePorts.IndexingExecutionRequest;
import com.minos.orchestration.IndexingRuntimePorts.SnapshotPromoter;
import com.minos.orchestration.ProjectInvalidationService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Updates of one registered project by the indexing orchestration of the product, with a clock around its ports. The
 * collaborators are those of the open application; only the ports that delimit a phase are wrapped.
 */
final class ProjectUpdates {

    private final ProjectIndexingUseCase useCase;
    private final String projectId;
    private final Clock clock = new Clock();

    /** Marks taken by the wrapped ports during one update; zero when the phase did not happen. */
    private static final class Clock {
        private long firstExecution;
        private long lastExecution;
        private long promoted;
        private long semanticStart;
        private long semanticEnd;
    }

    /**
     * Phases of an update, in nanoseconds and in order: {@code preparation} (first fingerprint, discovery, plan),
     * {@code indexers}, {@code publication} (snapshot built, staged and promoted), {@code verification} (second
     * fingerprint and its baseline), {@code semantic}, {@code retention}. They add up to {@code total}.
     */
    record Phases(long preparation, long indexers, long publication, long verification, long semantic,
                  long retention, long total) {
    }

    /** {@code phases} is null for an update that ran no indexer. */
    record Result(EditSession.Update update, String status, Phases phases) {
    }

    ProjectUpdates(MinosApplication application, Path root, String name) throws IOException {
        this.projectId = MinosApplicationTestAccess.projectRegistry(application).registerProject(root, name)
                .id().toString();
        var refresh = ProjectIndexingUseCase.semanticRefresh(application.semanticIndexService());
        this.useCase = new ProjectIndexingUseCase(new ProjectIndexingUseCase.Dependencies(
                MinosApplicationTestAccess.projectRegistry(application),
                MinosApplicationTestAccess.snapshotStore(application),
                MinosApplicationTestAccess.indexStateStore(application),
                MinosApplicationTestAccess.fingerprintStore(application),
                MinosApplicationTestAccess.providerRuntimeManager(application),
                MinosApplicationTestAccess.snapshotStager(application),
                timed(MinosApplicationTestAccess.snapshotPromoter(application)),
                MinosApplicationTestAccess.compositionRoot(application).resumableRunMarkers(application.home()),
                MinosApplicationTestAccess.discoveryService(application),
                MinosApplicationTestAccess.fingerprintService(application),
                new ProjectInvalidationService(),
                new IncrementalIndexingPlanner(),
                ignored -> {
                    IndexerRegistry registry = new IndexerRegistry();
                    registry.registerAll(MinosApplicationTestAccess.indexerDescriptors(application));
                    return registry;
                },
                MinosApplicationTestAccess.retentionService(application),
                project -> {
                    clock.semanticStart = System.nanoTime();
                    String diagnostic = refresh.refresh(project);
                    clock.semanticEnd = System.nanoTime();
                    return diagnostic;
                }), this::timed);
    }

    Result update() {
        clock.firstExecution = 0L;
        long started = System.nanoTime();
        try {
            ProjectIndexingUseCase.Outcome outcome =
                    useCase.execute(projectId, null, false, IndexingResumePolicy.RESUME);
            long ended = System.nanoTime();
            return new Result(new EditSession.Update(started, ended, outcome.fingerprintPromoted()), outcome.status(),
                    clock.firstExecution == 0L ? null : phases(started, ended));
        } catch (IOException | RuntimeException failure) {
            return new Result(new EditSession.Update(started, System.nanoTime(), false),
                    "FAILED " + describe(failure), null);
        }
    }

    private Phases phases(long started, long ended) {
        return new Phases(clock.firstExecution - started, clock.lastExecution - clock.firstExecution,
                clock.promoted - clock.lastExecution, clock.semanticStart - clock.promoted,
                clock.semanticEnd - clock.semanticStart, ended - clock.semanticEnd, ended - started);
    }

    /** The class of a failure and the public part of its message. */
    static String describe(Exception failure) {
        String message = failure.getMessage();
        return failure.getClass().getSimpleName()
                + (message == null ? "" : ": " + PublicErrorMessages.joinedPublicDetails(List.of(message)));
    }

    private IndexerExecutor timed(IndexerExecutor delegate) {
        return new IndexerExecutor() {
            @Override
            public String indexerId() {
                return delegate.indexerId();
            }

            @Override
            public IndexingArtifact execute(IndexingExecutionRequest request) throws Exception {
                if (clock.firstExecution == 0L) clock.firstExecution = System.nanoTime();
                IndexingArtifact artifact = delegate.execute(request);
                clock.lastExecution = System.nanoTime();
                return artifact;
            }

            @Override
            public boolean artifactsLiveInRunDirectory() {
                return delegate.artifactsLiveInRunDirectory();
            }
        };
    }

    private SnapshotPromoter timed(SnapshotPromoter delegate) {
        return new SnapshotPromoter() {
            @Override
            public void promote(UUID project, UUID run, String stagedSnapshotId) throws Exception {
                delegate.promote(project, run, stagedSnapshotId);
                clock.promoted = System.nanoTime();
            }

            @Override
            public ActiveSnapshotObservation observeActiveSnapshot(UUID project) throws IOException {
                return delegate.observeActiveSnapshot(project);
            }
        };
    }
}
