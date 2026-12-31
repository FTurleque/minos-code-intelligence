package com.minos.application;

import com.minos.application.semantic.EmbeddingProvider;
import com.minos.domain.registry.ProjectPathMapping;
import com.minos.git.GitIntelligence;
import com.minos.git.ProjectFileListing;
import com.minos.hosted.HostedControlPlaneStore;
import com.minos.hosted.HostedTenantKeyProvider;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.orchestration.IndexImportHistoryStore;
import com.minos.orchestration.IndexerDescriptor;
import com.minos.orchestration.IndexerProviderCatalog;
import com.minos.orchestration.IndexingRuntimePorts.SnapshotPromoter;
import com.minos.orchestration.IndexingRuntimePorts.SnapshotStager;
import com.minos.orchestration.ResumableRunMarkers;
import com.minos.orchestration.ScipArtifactImporter;
import com.minos.program.analysis.ProgramGraphProvider;
import com.minos.registry.ProjectPathMappings;
import com.minos.remote.RemoteIndexingRuntime;
import com.minos.remote.RemoteRepositoryMaterializer;
import com.minos.runtime.HostCommandLocator;
import com.minos.runtime.ProviderRuntimeManager;
import com.minos.runtime.WorkerSandboxProbe;
import com.minos.storage.StorageBackend;
import com.minos.storage.StorageBackendConfiguration;
import com.minos.store.CodeKnowledgeSnapshotStore;

import com.minos.semantic.SemanticProjectionStore;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Port of the composition root (ADR 0042): supplies the default concrete adapters that
 * {@link MinosApplication#open(Path)} and {@link MinosApplication.Builder#build()} do not receive
 * explicitly. {@code minos-application} only knows this contract; its single implementation lives
 * in the {@code minos-bootstrap} module and is discovered by {@link java.util.ServiceLoader}
 * ({@link MinosApplicationComposers}).
 *
 * <p>Each method is called exactly where the assembler instantiated the concrete adapter, with the
 * same arguments: the initialization order does not depend on this port.</p>
 */
public interface MinosApplicationComposer {

    /** Configured backend: {@code local} built in, the others discovered by {@code ServiceLoader}. */
    StorageBackend openStorageBackend(StorageBackendConfiguration configuration) throws IOException;

    /** Fallback local backend, when only some stores are overridden. */
    StorageBackend openLocalStorageBackend(Path home) throws IOException;

    /** Descriptors of the default qualified indexers. */
    List<IndexerDescriptor> qualifiedIndexerDescriptors();

    /** Catalog of the qualified providers, read on demand. */
    IndexerProviderCatalog providerCatalog();

    /** Composite manager of the managed provider runtimes, for this MINOS_HOME. */
    ProviderRuntimeManager providerRuntimeManager(Path home);

    /** Default snapshot lifecycle (staging and promotion). */
    SnapshotLifecycle snapshotLifecycle(
            Path home,
            CodeKnowledgeSnapshotStore snapshots,
            List<IndexerDescriptor> descriptors
    ) throws IOException;

    /** Factual Git intelligence. */
    GitIntelligence gitIntelligence();

    /** Files of a project that neither the rules of Git nor those of MINOS set aside. */
    ProjectFileListing projectFileListing();

    /** Explicit SCIP import ({@code import-scip}). */
    ScipArtifactImporter scipArtifactImporter();

    /** Hosted control plane store, under the given directory. */
    HostedControlPlaneStore hostedControlPlaneStore(Path directory, HostedTenantKeyProvider keys) throws IOException;

    /** Hosted keys read from the operator environment (hosted mode enabled). */
    HostedTenantKeyProvider environmentHostedTenantKeyProvider();

    /** Resumable run markers (ADR 0039 section 5), kept in the run directory of this MINOS_HOME. */
    ResumableRunMarkers resumableRunMarkers(Path home);

    /** Projection cache of the semantic indexes of this MINOS_HOME, the same for every storage backend. */
    SemanticProjectionStore semanticProjectionStore(Path home);

    /** Import history of the projects of this MINOS_HOME, the same for every storage backend. */
    IndexImportHistoryStore indexImportHistoryStore(Path home);

    /**
     * Learned embedding provider for already validated semantic settings (ADR 0042), empty when this composition root
     * does not supply the requested provider; the application then refuses the setting, without any fallback.
     */
    Optional<EmbeddingProvider> embeddingProvider(EmbeddingProviderSettings settings);

    /** Production program graph providers, the relationship provider included; never empty. */
    List<ProgramGraphProvider> programGraphProviders(ProjectFingerprintSnapshotStore fingerprints);

    /**
     * The given program graph providers completed with the analysers every application carries: the Java source
     * analyser beside the relationship provider when no Java analyser is given, and the sidecar reader when absent.
     * The given providers keep their order and come first.
     */
    List<ProgramGraphProvider> completeProgramGraphProviders(List<ProgramGraphProvider> requested);

    /** Worker sandbox probe of the real host (doctor, remote index). */
    WorkerSandboxProbe workerSandboxProbe();

    /** Lookup and invocation of the executables of the real host. */
    HostCommandLocator hostCommandLocator();

    /** Materialization of remote revisions, for this MINOS_HOME. */
    RemoteRepositoryMaterializer remoteRepositoryMaterializer(Path home) throws IOException;

    /**
     * Remote indexing engine for this MINOS_HOME: sandbox selection of the real host, isolated worker
     * and verified artifact transport.
     */
    RemoteIndexingRuntime remoteIndexingRuntime(Path home) throws IOException;

    /** WSL2 indexing route, empty when the host does not offer it (outside Windows, or route not shipped). */
    default Optional<WslIndexingRoute> wslIndexingRoute(Path home) {
        Objects.requireNonNull(home, "home");
        return Optional.empty();
    }

    /**
     * WSL2 route worker run inside the distribution, empty when the host does not offer it (outside Linux). It does
     * not open the application: only the provider runtimes of this MINOS_HOME are used.
     */
    default Optional<WslIndexingWorker> wslIndexingWorker(Path home) {
        Objects.requireNonNull(home, "home");
        return Optional.empty();
    }

    /** Probe of the WSL2 route prerequisites (doctor), empty when the host does not offer the route. */
    default Optional<WslPrerequisiteDiagnostics> wslPrerequisiteDiagnostics() {
        return Optional.empty();
    }

    /** Persisted host/container root mapping of this MINOS_HOME (Docker plan). */
    ProjectPathMappings projectPathMappings(Path home);

    /**
     * Validated settings of a learned embedding provider: the identifier, model and dimensions are required, the
     * endpoint and timeout are optional (the composition root applies its defaults).
     */
    record EmbeddingProviderSettings(
            String providerId,
            String model,
            int dimensions,
            Optional<URI> endpoint,
            Optional<Duration> timeout,
            ProjectPathMapping.RuntimeLocation runtimeLocation
    ) {
        public EmbeddingProviderSettings {
            Objects.requireNonNull(providerId, "providerId");
            Objects.requireNonNull(model, "model");
            if (dimensions < 1) throw new IllegalArgumentException("dimensions must be positive");
            Objects.requireNonNull(endpoint, "endpoint");
            Objects.requireNonNull(timeout, "timeout");
            Objects.requireNonNull(runtimeLocation, "runtimeLocation");
        }
    }

    /** Snapshot staging and promotion, supplied together. */
    record SnapshotLifecycle(SnapshotStager stager, SnapshotPromoter promoter) {
        public SnapshotLifecycle {
            Objects.requireNonNull(stager, "stager");
            Objects.requireNonNull(promoter, "promoter");
        }
    }
}
