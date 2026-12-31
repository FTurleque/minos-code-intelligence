package com.minos.application;

import com.minos.application.dynamic.RuntimeIntelligenceService;
import com.minos.application.export.KnowledgeExportUseCase;
import com.minos.application.indexing.IndexingResumeChoice;
import com.minos.application.indexing.ProjectIndexingUseCase;
import com.minos.application.remote.RemoteIndexingUseCase;
import com.minos.application.resolution.ProjectResolver;
import com.minos.application.semantic.CorpusCache;
import com.minos.application.semantic.DocumentSearchService;
import com.minos.application.semantic.EmbeddingProvider;
import com.minos.application.semantic.HybridContextBuilder;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.SemanticCorpusQueryService;
import com.minos.application.semantic.SemanticIndexService;
import com.minos.application.semantic.SemanticProjectionService;
import com.minos.application.semantic.SemanticSearchService;
import com.minos.application.team.TeamControlPlane;
import com.minos.architecture.LocalProjectArchitectureQuery;
import com.minos.architecture.ProjectArchitectureCheckQuery;
import com.minos.architecture.ProjectArchitectureQuery;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.dynamic.RuntimeObservationStore;
import com.minos.git.GitIntelligence;
import com.minos.hosted.HostedControlPlaneService;
import com.minos.hosted.HostedTenantKeyProvider;
import com.minos.impact.ChangeImpactService;
import com.minos.impact.LocalProjectImpactQuery;
import com.minos.impact.ProjectChangeImpactQuery;
import com.minos.impact.ProjectImpactQuery;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.io.PrivateLocalStorage;
import com.minos.orchestration.IncrementalIndexingPlanner;
import com.minos.orchestration.IndexImportHistoryStore;
import com.minos.orchestration.IndexStateStore;
import com.minos.orchestration.IndexerDescriptor;
import com.minos.orchestration.IndexerProviderCatalog;
import com.minos.orchestration.IndexerRegistry;
import com.minos.orchestration.IndexingRuntimePorts.IndexerExecutor;
import com.minos.orchestration.IndexingRuntimePorts.SnapshotPromoter;
import com.minos.orchestration.IndexingRuntimePorts.SnapshotStager;
import com.minos.orchestration.ProjectInvalidationService;
import com.minos.orchestration.ScipArtifactImporter;
import com.minos.program.analysis.AdvancedImpactService;
import com.minos.program.analysis.ProgramGraphProvider;
import com.minos.program.analysis.ProgramGraphService;
import com.minos.program.analysis.SecurityAnalysisService;
import com.minos.registry.ProjectRegistry;
import com.minos.remote.RemoteRepositoryMaterializer;
import com.minos.runtime.ProviderRuntimeManager;
import com.minos.semantic.SemanticVectorStore;
import com.minos.storage.MinosRuntimeSettings;
import com.minos.storage.StorageBackend;
import com.minos.storage.StorageBackendConfiguration;
import com.minos.storage.StorageRetentionService;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.workspace.WorkspaceIntelligenceService;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

import static com.minos.domain.Preconditions.requireText;

/**
 * Facade of one MINOS home and one selected storage backend: it hands out the application services and use
 * cases, and keeps its ports and composition root package-private (ADR 0042).
 */
public final class MinosApplication implements AutoCloseable {

    public static final String SEMANTIC_PROVIDER_ENV = "MINOS_SEMANTIC_PROVIDER";
    public static final String SEMANTIC_PROVIDER_PROPERTY = "minos.semantic.provider";
    public static final String SEMANTIC_MODEL_ENV = "MINOS_SEMANTIC_MODEL";
    public static final String SEMANTIC_MODEL_PROPERTY = "minos.semantic.model";
    public static final String SEMANTIC_DIMENSIONS_ENV = "MINOS_SEMANTIC_DIMENSIONS";
    public static final String SEMANTIC_DIMENSIONS_PROPERTY = "minos.semantic.dimensions";
    public static final String SEMANTIC_ENDPOINT_ENV = "MINOS_SEMANTIC_ENDPOINT";
    public static final String SEMANTIC_ENDPOINT_PROPERTY = "minos.semantic.endpoint";
    public static final String SEMANTIC_TIMEOUT_SECONDS_ENV = "MINOS_SEMANTIC_TIMEOUT_SECONDS";
    public static final String SEMANTIC_TIMEOUT_SECONDS_PROPERTY = "minos.semantic.timeoutSeconds";
    public static final String HOSTED_MODE_ENV = "MINOS_HOSTED_MODE";
    public static final String HOSTED_MODE_PROPERTY = "minos.hosted.mode";

    private final Path home;
    private final StorageBackend storageBackend;
    private final String storageBackendId;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final Stores stores;
    private final Indexing indexing;
    /** Defensive copy of {@code indexing.indexerDescriptors()}, taken by the constructor as before. */
    private final List<IndexerDescriptor> indexerDescriptors;
    private final GitIntelligence gitIntelligence;
    private final Queries queries;
    private final Semantic semantic;
    private final Optional<TeamControlPlane> teamControlPlane;
    private final MinosApplicationComposer compositionRoot;
    private final IndexImportHistoryStore indexImportHistoryStore;
    private SemanticProjectionService semanticProjectionService;
    private DocumentSearchService documentSearchService;
    private ProjectIndexingUseCase projectIndexing;
    private RemoteIndexingUseCase remoteIndexing;
    private KnowledgeExportUseCase knowledgeExport;

    /**
     * Stores resolved by the assembler (builder override or selected backend), grouped by domain (ADR 0045).
     * A plain carrier: no validation, no instance creation; the constructor validates in the historical order.
     */
    record Stores(
            ProjectRegistry projectRegistry,
            CodeKnowledgeSnapshotStore snapshotStore,
            IndexStateStore indexStateStore,
            ProjectFingerprintSnapshotStore fingerprintStore,
            SemanticVectorStore semanticVectorStore,
            RuntimeObservationStore runtimeObservationStore,
            StorageRetentionService retentionService
    ) {
    }

    /** Indexing collaborators resolved by the assembler, grouped by domain (ADR 0045); plain carrier like {@link Stores}. */
    record Indexing(
            ProjectDiscoveryService discoveryService,
            ProjectFingerprintService fingerprintService,
            ProjectInvalidationService invalidationService,
            IncrementalIndexingPlanner incrementalIndexingPlanner,
            ProviderRuntimeManager providerRuntimeManager,
            List<IndexerDescriptor> indexerDescriptors,
            IndexerProviderCatalog providerCatalog,
            ScipArtifactImporter scipArtifactImporter,
            SnapshotStager snapshotStager,
            SnapshotPromoter snapshotPromoter
    ) {
    }

    /** Query services derived by the constructor, in construction order. */
    private record Queries(
            ProjectInspectionService projectInspectionService,
            ProjectQueryService projectQueryService,
            ProjectArchitectureQuery architectureQuery,
            ProjectImpactQuery impactQuery,
            ProgramGraphService programGraphService,
            AdvancedImpactService advancedImpactService,
            SecurityAnalysisService securityAnalysisService,
            WorkspaceIntelligenceService workspaceIntelligence,
            RuntimeIntelligenceService runtimeIntelligenceService,
            SnapshotFreshnessService snapshotFreshnessService,
            ProjectChangeImpactQuery changeImpactQuery,
            ProjectArchitectureCheckQuery architectureCheckQuery,
            ProjectHotspotQuery hotspotQuery,
            SnapshotComparisonQuery snapshotComparisonQuery,
            ProjectHealthQuery healthQuery
    ) {
    }

    /** Semantic and hybrid services derived by the constructor; index and hybrid search share one resolver. */
    private record Semantic(
            SemanticIndexService semanticIndexService,
            SemanticSearchService semanticSearchService,
            HybridSearchService hybridSearchService,
            HybridContextBuilder hybridContextBuilder,
            SemanticCorpusQueryService semanticCorpusQueryService,
            CorpusCache corpusCache
    ) {
    }

    MinosApplication(
            Path home,
            StorageBackend storageBackend,
            Stores stores,
            Indexing indexing,
            GitIntelligence gitIntelligence,
            List<ProgramGraphProvider> programGraphProviders,
            Optional<EmbeddingProvider> embeddingProvider,
            Optional<HostedControlPlaneService> hostedControlPlaneService,
            MinosApplicationComposer compositionRoot
    ) {
        this.home = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
        this.storageBackend = Objects.requireNonNull(storageBackend, "storageBackend");
        this.storageBackendId = requireText(storageBackend.id(), "storageBackendId");
        this.stores = Objects.requireNonNull(stores, "stores");
        ProjectRegistry projectRegistry = Objects.requireNonNull(stores.projectRegistry(), "projectRegistry");
        CodeKnowledgeSnapshotStore snapshotStore = Objects.requireNonNull(stores.snapshotStore(), "snapshotStore");
        IndexStateStore indexStateStore = Objects.requireNonNull(stores.indexStateStore(), "indexStateStore");
        ProjectFingerprintSnapshotStore fingerprintStore =
                Objects.requireNonNull(stores.fingerprintStore(), "fingerprintStore");
        SemanticVectorStore semanticVectorStore =
                Objects.requireNonNull(stores.semanticVectorStore(), "semanticVectorStore");
        RuntimeObservationStore runtimeObservationStore =
                Objects.requireNonNull(stores.runtimeObservationStore(), "runtimeObservationStore");
        Objects.requireNonNull(stores.retentionService(), "retentionService");
        this.indexing = Objects.requireNonNull(indexing, "indexing");
        ProjectDiscoveryService discoveryService =
                Objects.requireNonNull(indexing.discoveryService(), "discoveryService");
        ProjectFingerprintService fingerprintService =
                Objects.requireNonNull(indexing.fingerprintService(), "fingerprintService");
        Objects.requireNonNull(indexing.invalidationService(), "invalidationService");
        Objects.requireNonNull(indexing.incrementalIndexingPlanner(), "incrementalIndexingPlanner");
        Objects.requireNonNull(indexing.providerRuntimeManager(), "providerRuntimeManager");
        this.indexerDescriptors = List.copyOf(Objects.requireNonNull(indexing.indexerDescriptors(), "indexerDescriptors"));
        Objects.requireNonNull(indexing.providerCatalog(), "providerCatalog");
        Objects.requireNonNull(indexing.scipArtifactImporter(), "scipArtifactImporter");
        Objects.requireNonNull(indexing.snapshotStager(), "snapshotStager");
        Objects.requireNonNull(indexing.snapshotPromoter(), "snapshotPromoter");
        this.gitIntelligence = Objects.requireNonNull(gitIntelligence, "gitIntelligence");
        List<ProgramGraphProvider> graphProviders = List.copyOf(
                Objects.requireNonNull(programGraphProviders, "programGraphProviders"));
        if (graphProviders.isEmpty()) throw new IllegalArgumentException("programGraphProviders must not be empty");
        Optional<EmbeddingProvider> semanticProvider = Objects.requireNonNull(embeddingProvider, "embeddingProvider");

        this.indexImportHistoryStore = Objects.requireNonNull(
                Objects.requireNonNull(compositionRoot, "compositionRoot").indexImportHistoryStore(this.home),
                "indexImportHistoryStore");
        ProjectInspectionService projectInspectionService = new ProjectInspectionService(
                indexImportHistoryStore, projectRegistry, snapshotStore, indexStateStore, discoveryService, this.indexerDescriptors);
        ProjectQueryService projectQueryService = new ProjectQueryService(projectRegistry, snapshotStore);
        LocalProjectArchitectureQuery architectureQuery =
                LocalProjectArchitectureQuery.defaults(projectRegistry, snapshotStore, discoveryService);
        ProjectImpactQuery impactQuery = new LocalProjectImpactQuery(projectRegistry, snapshotStore);
        ProgramGraphService programGraphService = new ProgramGraphService(projectRegistry, snapshotStore, graphProviders);
        AdvancedImpactService advancedImpactService = new AdvancedImpactService(impactQuery, programGraphService);
        SecurityAnalysisService securityAnalysisService = new SecurityAnalysisService(programGraphService);
        ProjectResolver resolver = new ProjectResolver(projectRegistry);
        SemanticIndexService semanticIndexService = new SemanticIndexService(
                resolver, snapshotStore, semanticVectorStore, semanticProvider);
        SemanticSearchService semanticSearchService = new SemanticSearchService(semanticIndexService);
        CorpusCache corpusCache = new CorpusCache();
        HybridSearchService hybridSearchService = new HybridSearchService(
                resolver, snapshotStore, semanticIndexService, semanticSearchService, corpusCache);
        HybridContextBuilder hybridContextBuilder = new HybridContextBuilder(hybridSearchService);
        WorkspaceIntelligenceService workspaceIntelligence = new WorkspaceIntelligenceService(projectRegistry, snapshotStore);
        RuntimeIntelligenceService runtimeIntelligenceService = new RuntimeIntelligenceService(
                projectRegistry, snapshotStore, runtimeObservationStore);
        SnapshotFreshnessService snapshotFreshnessService =
                new SnapshotFreshnessService(projectRegistry, snapshotStore, fingerprintStore, fingerprintService);
        ProjectChangeImpactQuery changeImpactQuery =
                new ChangeImpactService(projectRegistry, snapshotStore, snapshotFreshnessService::changedSince);
        this.queries = new Queries(projectInspectionService, projectQueryService, architectureQuery, impactQuery,
                programGraphService, advancedImpactService, securityAnalysisService, workspaceIntelligence,
                runtimeIntelligenceService, snapshotFreshnessService, changeImpactQuery, architectureQuery,
                new ProjectHotspotService(architectureQuery, gitQuery()),
                new SnapshotComparisonService(projectRegistry, snapshotStore, fingerprintStore, fingerprintService),
                new ProjectHealthService(architectureQuery, gitQuery(),
                        project -> snapshotFreshnessService.freshness(project, 1), snapshotStore::activeSnapshotId,
                        Clock.systemUTC()));
        this.semantic = new Semantic(
                semanticIndexService, semanticSearchService, hybridSearchService, hybridContextBuilder,
                new SemanticCorpusQueryService(projectRegistry, resolver, snapshotStore, semanticIndexService,
                        semanticSearchService, hybridSearchService), corpusCache);
        this.teamControlPlane = Objects.requireNonNull(hostedControlPlaneService, "hostedControlPlaneService")
                .map(TeamControlPlane::new);
        this.compositionRoot = Objects.requireNonNull(compositionRoot, "compositionRoot");
    }

    /**
     * Opens MINOS using one immutable settings snapshot for this home.
     *
     * <p>{@code home} is validated private -- rejecting a symlink, and failing closed if ownership
     * cannot be enforced or verified -- before anything reads {@code config/minos.properties}, a
     * configured secret file, or opens a storage backend. None of that may happen against a home
     * MINOS has not yet confirmed it can protect.</p>
     */
    public static MinosApplication open(Path home) throws IOException {
        // ADR 0042: the composition root is resolved first, without side effects; when it is missing or
        // ambiguous, opening fails before touching MINOS_HOME.
        MinosApplicationComposer composer = MinosApplicationComposers.resolve();
        Path validatedHome = PrivateLocalStorage.ensurePrivateDirectory(home);
        MinosRuntimeSettings settings = MinosRuntimeSettings.load(validatedHome);
        StorageBackend backend = composer.openStorageBackend(StorageBackendConfiguration.resolve(settings));
        boolean buildInvoked = false;
        try {
            Builder builder = builder(validatedHome).storageBackend(backend);
            builder.composer = composer;
            MinosApplicationRuntimeConfiguration.apply(settings, builder);
            buildInvoked = true;
            return builder.build();
        } catch (IOException | RuntimeException exception) {
            if (!buildInvoked) closeBackendOnFailure(backend, exception);
            throw exception;
        }
    }

    public static Builder builder(Path home) { return new Builder(home); }

    // Identity and composition.
    public Path home() { return home; }
    public String storageBackendId() { return storageBackendId; }

    /**
     * Composition root that built this application (ADR 0042). Package-private, like the ports below: the classes of
     * this package read them, the surfaces go through the services and use cases of this facade (ADR 0042), and the
     * tests of the other modules through MinosApplicationTestAccess, published by the test-jar of this module.
     */
    MinosApplicationComposer compositionRoot() { return compositionRoot; }

    // Storage (ADR 0045: grouped in Stores).
    ProjectRegistry projectRegistry() { return stores.projectRegistry(); }
    CodeKnowledgeSnapshotStore snapshotStore() { return stores.snapshotStore(); }
    IndexStateStore indexStateStore() { return stores.indexStateStore(); }
    ProjectFingerprintSnapshotStore fingerprintStore() { return stores.fingerprintStore(); }
    public SemanticVectorStore semanticVectorStore() { return stores.semanticVectorStore(); }
    RuntimeObservationStore runtimeObservationStore() { return stores.runtimeObservationStore(); }
    StorageRetentionService retentionService() { return stores.retentionService(); }

    // Indexing (ADR 0045: grouped in Indexing).
    ProjectDiscoveryService discoveryService() { return indexing.discoveryService(); }
    ProjectFingerprintService fingerprintService() { return indexing.fingerprintService(); }
    ProviderRuntimeManager providerRuntimeManager() { return indexing.providerRuntimeManager(); }
    List<IndexerDescriptor> indexerDescriptors() { return indexerDescriptors; }
    SnapshotStager snapshotStager() { return indexing.snapshotStager(); }
    SnapshotPromoter snapshotPromoter() { return indexing.snapshotPromoter(); }

    private IndexerRegistry indexerRegistry(String providerOverride) {
        IndexerRegistry registry = new IndexerRegistry();
        if (providerOverride == null || providerOverride.isBlank()) {
            registry.registerAll(indexerDescriptors);
            return registry;
        }
        IndexerDescriptor descriptor = indexerDescriptors.stream()
                .filter(candidate -> providerOverride.equals(candidate.id()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "unknown provider override: " + providerOverride));
        registry.register(descriptor);
        return registry;
    }

    // Operations of this package, assembled here from the ports of this application: no other class reads them.
    /** The collaborators of LocalProjectOperations; the SCIP import port instantiates its adapter for each import. */
    LocalProjectOperations.Dependencies localProjectOperationsDependencies() {
        return new LocalProjectOperations.Dependencies(stores.projectRegistry(), stores.snapshotStore(),
                stores.indexStateStore(), queries.projectInspectionService(), indexing.scipArtifactImporter(),
                stores.retentionService(), indexImportHistoryStore, indexing.discoveryService());
    }

    /** The provider platform over the catalog as it is now: the catalog is read at each call, never frozen. */
    ProviderPlatformService providerPlatformService() {
        return new ProviderPlatformService(indexing.providerCatalog().providers(), indexing.providerRuntimeManager());
    }

    /** The query over the Git facts port; the surfaces use ProjectGitQuery. */
    LocalProjectGitQuery gitQuery() { return new LocalProjectGitQuery(gitIntelligence); }

    // Queries (ADR 0045: derived services grouped in Queries).

    public ProjectInspectionService projectInspectionService() { return queries.projectInspectionService(); }
    public ProjectQueryService projectQueryService() { return queries.projectQueryService(); }
    public ProjectArchitectureQuery architectureQuery() { return queries.architectureQuery(); }
    public ProjectArchitectureCheckQuery architectureCheckQuery() { return queries.architectureCheckQuery(); }
    public ProjectHotspotQuery hotspotQuery() { return queries.hotspotQuery(); }
    public ProjectHealthQuery healthQuery() { return queries.healthQuery(); }
    public ProjectImpactQuery impactQuery() { return queries.impactQuery(); }
    public ProjectChangeImpactQuery changeImpactQuery() { return queries.changeImpactQuery(); }
    public SnapshotComparisonQuery snapshotComparisonQuery() { return queries.snapshotComparisonQuery(); }
    public ProgramGraphService programGraphService() { return queries.programGraphService(); }
    public AdvancedImpactService advancedImpactService() { return queries.advancedImpactService(); }
    public SecurityAnalysisService securityAnalysisService() { return queries.securityAnalysisService(); }
    public WorkspaceIntelligenceService workspaceIntelligence() { return queries.workspaceIntelligence(); }
    public RuntimeIntelligenceService runtimeIntelligenceService() { return queries.runtimeIntelligenceService(); }
    public SnapshotFreshnessService snapshotFreshnessService() { return queries.snapshotFreshnessService(); }

    // Semantic and hybrid retrieval (ADR 0045: derived services grouped in Semantic).
    public SemanticIndexService semanticIndexService() { return semantic.semanticIndexService(); }
    public SemanticSearchService semanticSearchService() { return semantic.semanticSearchService(); }
    public HybridSearchService hybridSearchService() { return semantic.hybridSearchService(); }
    public HybridContextBuilder hybridContextBuilder() { return semantic.hybridContextBuilder(); }
    public SemanticCorpusQueryService semanticCorpusQueryService() { return semantic.semanticCorpusQueryService(); }

    /**
     * Projection of the semantic indexes. Built on first use: its cache is an adapter the composition root
     * provides for this home, and an application that never projects never asks for it.
     */
    public synchronized SemanticProjectionService semanticProjectionService() {
        if (semanticProjectionService == null) {
            semanticProjectionService = new SemanticProjectionService(new ProjectResolver(stores.projectRegistry()),
                    semantic.semanticIndexService(), semantic.semanticCorpusQueryService(),
                    compositionRoot.semanticProjectionStore(home));
        }
        return semanticProjectionService;
    }

    /**
     * Search in the documentation or the configuration files of a project, apart from every code search. Built on first
     * use, from the file listing the composition root provides; it shares the corpus cache of the hybrid search.
     */
    public synchronized DocumentSearchService documentSearchService() {
        if (documentSearchService == null) {
            documentSearchService = new DocumentSearchService(new ProjectResolver(stores.projectRegistry()),
                    compositionRoot.projectFileListing(), semantic.corpusCache());
        }
        return documentSearchService;
    }

    // Use cases, built on first request from the collaborators of this application (ADR 0042): nothing is created
    // on disk when the application opens.

    /** The local indexing of every surface: the native provider runtimes, no executor decoration. */
    public synchronized ProjectIndexingUseCase projectIndexing() {
        if (projectIndexing == null) {
            projectIndexing = new ProjectIndexingUseCase(indexingDependencies(providerRuntimeManager()),
                    UnaryOperator.identity());
        }
        return projectIndexing;
    }

    /**
     * The local indexing with every provider executor wrapped by {@code executorDecorator}; built for each call.
     * Package-private: its parameter names an engine type; the remote indexing of this class reads it.
     */
    ProjectIndexingUseCase projectIndexing(UnaryOperator<IndexerExecutor> executorDecorator) {
        return new ProjectIndexingUseCase(indexingDependencies(providerRuntimeManager()), executorDecorator);
    }

    /** {@link #projectIndexing(UnaryOperator)} under the name tests read it by, through the test access. */
    ProjectIndexingUseCase decoratedProjectIndexing(UnaryOperator<IndexerExecutor> executorDecorator) {
        return projectIndexing(executorDecorator);
    }

    /**
     * The indexing through the WSL2 route the composition root offers (scip-java routed to the distribution, every
     * other provider native); empty when this installation does not offer the route, and nothing is resolved then.
     *
     * @param distribution the WSL distribution name, or empty for the default distribution of WSL
     */
    public Optional<ProjectIndexingUseCase> projectIndexingViaWsl(Optional<String> distribution) {
        Objects.requireNonNull(distribution, "distribution");
        return compositionRoot.wslIndexingRoute(home).map(route -> new ProjectIndexingUseCase(
                indexingDependencies(route.runtimes(providerRuntimeManager(), distribution)),
                UnaryOperator.identity()));
    }

    /**
     * The remote indexing: the materializer then the runtime of this home, created in this order by the composition
     * root on the first request; a failure is propagated and the next request tries again.
     */
    public synchronized RemoteIndexingUseCase remoteIndexing() throws IOException {
        if (remoteIndexing == null) {
            RemoteRepositoryMaterializer materializer = compositionRoot.remoteRepositoryMaterializer(home);
            remoteIndexing = new RemoteIndexingUseCase(new RemoteIndexingUseCase.Dependencies(home,
                    stores.projectRegistry(), materializer, compositionRoot.remoteIndexingRuntime(home),
                    indexerDescriptors, (projectId, providerOverride, decorator) -> projectIndexing(decorator)
                            .executeSummary(projectId, providerOverride, true, IndexingResumeChoice.RESUME)));
        }
        return remoteIndexing;
    }

    /** The knowledge export over the registry and the snapshots of this application. */
    public synchronized KnowledgeExportUseCase knowledgeExport() {
        if (knowledgeExport == null) {
            knowledgeExport = new KnowledgeExportUseCase(stores.projectRegistry(), stores.snapshotStore());
        }
        return knowledgeExport;
    }

    /** The ports of the indexing orchestration, with the provider runtimes of the chosen route. */
    private ProjectIndexingUseCase.Dependencies indexingDependencies(ProviderRuntimeManager runtimes) {
        return new ProjectIndexingUseCase.Dependencies(
                stores.projectRegistry(),
                stores.snapshotStore(),
                stores.indexStateStore(),
                stores.fingerprintStore(),
                runtimes,
                indexing.snapshotStager(),
                indexing.snapshotPromoter(),
                compositionRoot.resumableRunMarkers(home),
                indexing.discoveryService(),
                indexing.fingerprintService(),
                indexing.invalidationService(),
                indexing.incrementalIndexingPlanner(),
                this::indexerRegistry,
                stores.retentionService(),
                ProjectIndexingUseCase.semanticRefresh(semantic.semanticIndexService()));
    }

    // Hosted team control plane (opt-in).
    /** The team control plane the surfaces consume, over the hosted service; empty when the hosted mode is disabled. */
    public Optional<TeamControlPlane> teamControlPlane() { return teamControlPlane; }

    @Override
    public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        try {
            storageBackend.close();
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("unable to close MINOS storage backend", exception);
        }
    }

    private static void closeBackendOnFailure(StorageBackend backend, Exception original) {
        try {
            backend.close();
        } catch (Exception closeFailure) {
            original.addSuppressed(closeFailure);
        }
    }

    /** Public customization surface; dependency resolution is delegated to MinosApplicationAssembler. */
    public static final class Builder {
        final Path home;
        StorageBackend storageBackend;
        ProjectRegistry projectRegistry;
        CodeKnowledgeSnapshotStore snapshotStore;
        IndexStateStore indexStateStore;
        ProjectFingerprintSnapshotStore fingerprintStore;
        SemanticVectorStore semanticVectorStore;
        RuntimeObservationStore runtimeObservationStore;
        StorageRetentionService retentionService;
        ProjectDiscoveryService discoveryService;
        ProjectFingerprintService fingerprintService;
        ProjectInvalidationService invalidationService;
        IncrementalIndexingPlanner incrementalIndexingPlanner;
        ProviderRuntimeManager providerRuntimeManager;
        List<IndexerDescriptor> indexerDescriptors;
        IndexerProviderCatalog providerCatalog;
        ScipArtifactImporter scipArtifactImporter;
        SnapshotStager snapshotStager;
        SnapshotPromoter snapshotPromoter;
        GitIntelligence gitIntelligence;
        List<ProgramGraphProvider> programGraphProviders;
        EmbeddingProvider embeddingProvider;
        HostedTenantKeyProvider hostedTenantKeyProvider;
        Clock hostedClock = Clock.systemUTC();
        /** Composition root resolved once per build (ADR 0042). */
        MinosApplicationComposer composer;

        private Builder(Path home) {
            this.home = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
        }

        public Builder storageBackend(StorageBackend value) {
            this.storageBackend = Objects.requireNonNull(value);
            return this;
        }

        public Builder projectRegistry(ProjectRegistry value) {
            this.projectRegistry = Objects.requireNonNull(value);
            return this;
        }

        public Builder snapshotStore(CodeKnowledgeSnapshotStore value) {
            this.snapshotStore = Objects.requireNonNull(value);
            return this;
        }

        public Builder indexStateStore(IndexStateStore value) {
            this.indexStateStore = Objects.requireNonNull(value);
            return this;
        }

        public Builder fingerprintStore(ProjectFingerprintSnapshotStore value) {
            this.fingerprintStore = Objects.requireNonNull(value);
            return this;
        }

        public Builder semanticVectorStore(SemanticVectorStore value) {
            this.semanticVectorStore = Objects.requireNonNull(value);
            return this;
        }

        public Builder runtimeObservationStore(RuntimeObservationStore value) {
            this.runtimeObservationStore = Objects.requireNonNull(value);
            return this;
        }

        public Builder retentionService(StorageRetentionService value) {
            this.retentionService = Objects.requireNonNull(value);
            return this;
        }

        public Builder embeddingProvider(EmbeddingProvider value) {
            this.embeddingProvider = Objects.requireNonNull(value);
            return this;
        }

        public Builder hostedTenantKeyProvider(HostedTenantKeyProvider value) {
            this.hostedTenantKeyProvider = Objects.requireNonNull(value);
            return this;
        }

        public Builder hostedClock(Clock value) {
            this.hostedClock = Objects.requireNonNull(value);
            return this;
        }

        public Builder discoveryService(ProjectDiscoveryService value) {
            this.discoveryService = Objects.requireNonNull(value);
            return this;
        }

        public Builder fingerprintService(ProjectFingerprintService value) {
            this.fingerprintService = Objects.requireNonNull(value);
            return this;
        }

        public Builder invalidationService(ProjectInvalidationService value) {
            this.invalidationService = Objects.requireNonNull(value);
            return this;
        }

        public Builder incrementalIndexingPlanner(IncrementalIndexingPlanner value) {
            this.incrementalIndexingPlanner = Objects.requireNonNull(value);
            return this;
        }

        public Builder providerRuntimeManager(ProviderRuntimeManager value) {
            this.providerRuntimeManager = Objects.requireNonNull(value);
            return this;
        }

        public Builder indexerDescriptors(List<IndexerDescriptor> value) {
            this.indexerDescriptors = List.copyOf(Objects.requireNonNull(value));
            return this;
        }

        public Builder providerCatalog(IndexerProviderCatalog value) {
            this.providerCatalog = Objects.requireNonNull(value);
            return this;
        }

        public Builder scipArtifactImporter(ScipArtifactImporter value) {
            this.scipArtifactImporter = Objects.requireNonNull(value);
            return this;
        }

        public Builder snapshotLifecycle(SnapshotStager stager, SnapshotPromoter promoter) {
            this.snapshotStager = Objects.requireNonNull(stager);
            this.snapshotPromoter = Objects.requireNonNull(promoter);
            return this;
        }

        public Builder gitIntelligence(GitIntelligence value) {
            this.gitIntelligence = Objects.requireNonNull(value);
            return this;
        }

        public Builder programGraphProviders(List<ProgramGraphProvider> value) {
            this.programGraphProviders = List.copyOf(Objects.requireNonNull(value));
            if (this.programGraphProviders.isEmpty()) {
                throw new IllegalArgumentException("programGraphProviders must not be empty");
            }
            return this;
        }

        public MinosApplication build() throws IOException {
            return MinosApplicationAssembler.build(this);
        }

        MinosApplicationComposer resolvedComposer() {
            if (composer == null) composer = MinosApplicationComposers.resolve();
            return composer;
        }
    }
}
