package com.minos.application;

import com.minos.application.indexing.ProjectIndexStateReconciler;
import com.minos.application.resolution.ProjectResolver;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.orchestration.IndexImportHistory;
import com.minos.orchestration.IndexImportHistoryStore;
import com.minos.orchestration.IndexStateStore;
import com.minos.orchestration.IndexerDescriptor;
import com.minos.orchestration.IndexingRun;
import com.minos.orchestration.ProjectIndexState;
import com.minos.orchestration.ResumableRunSummary;
import com.minos.domain.registry.DegradedEntry;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshotStore;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.minos.domain.Preconditions.requireText;

/** Shared read-only project/index view used by transport adapters. */
public final class ProjectInspectionService {

    private static final String PLACEHOLDER = "-";

    private final ProjectRegistry registry;
    private final ProjectResolver projectResolver;
    private final IndexStateStore stateStore;
    private final ProjectDiscoveryService discoveryService;
    private final IndexImportHistoryStore historyStore;
    private final Map<String, IndexerDescriptor> knownProviders;
    private final ProjectIndexStateReconciler reconciler;

    public ProjectInspectionService(
            IndexImportHistoryStore historyStore,
            ProjectRegistry registry,
            CodeKnowledgeSnapshotStore snapshotStore,
            IndexStateStore stateStore,
            ProjectDiscoveryService discoveryService,
            List<IndexerDescriptor> indexerDescriptors
    ) {
        this(historyStore, registry, new ProjectResolver(registry), snapshotStore, stateStore, discoveryService, indexerDescriptors);
    }

    public ProjectInspectionService(
            IndexImportHistoryStore historyStore,
            ProjectRegistry registry,
            ProjectResolver projectResolver,
            CodeKnowledgeSnapshotStore snapshotStore,
            IndexStateStore stateStore,
            ProjectDiscoveryService discoveryService,
            List<IndexerDescriptor> indexerDescriptors
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.projectResolver = Objects.requireNonNull(projectResolver, "projectResolver");
        CodeKnowledgeSnapshotStore snapshots = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore");
        this.reconciler = new ProjectIndexStateReconciler(snapshots, this.stateStore);
        this.discoveryService = Objects.requireNonNull(discoveryService, "discoveryService");
        this.historyStore = Objects.requireNonNull(historyStore, "historyStore");
        this.knownProviders = List.copyOf(Objects.requireNonNull(indexerDescriptors, "indexerDescriptors")).stream()
                .collect(Collectors.toUnmodifiableMap(IndexerDescriptor::id, Function.identity()));
    }

    public List<ProjectView> listProjects() throws IOException {
        return inventory().projects();
    }

    /**
     * Every project of the registry, each in its own failure domain (Q8): an entry the registry cannot read, or a
     * project whose view cannot be assembled (unreadable history or state, unreadable directory under its root),
     * is a row in the state {@value ProjectSummary#UNREADABLE_STATE} and one {@link DegradedEntry}, never a failure of the whole
     * inventory and never a row that vanishes. A registry that cannot be listed at all still fails. An
     * interruption is not a damaged entry: it is rethrown.
     */
    public Inventory inventory() throws IOException {
        return inventory(this::view);
    }

    /**
     * {@link #inventory()} without the structure of the repositories: each row is a {@link #statusView}, so no tree
     * is walked and a discovery that would fail cannot degrade a project.
     */
    public Inventory statusInventory() throws IOException {
        return inventory(this::statusView);
    }

    private Inventory inventory(ViewReader reader) throws IOException {
        ProjectRegistry.Inventory registered = registry.inventory();
        List<ProjectView> views = new ArrayList<>();
        List<DegradedEntry> degraded = new ArrayList<>(registered.unreadable());
        registered.unreadable().forEach(entry -> views.add(unreadableView(entry.entry(), PLACEHOLDER, PLACEHOLDER)));
        for (RegisteredProject project : registered.projects()) {
            try {
                views.add(reader.read(project));
            } catch (IOException | RuntimeException failure) {
                if (Thread.currentThread().isInterrupted()) throw failure;
                String id = project.id().toString();
                views.add(unreadableView(id, project.displayName(), project.rootPath().toString()));
                degraded.add(DegradedEntry.of(id, "project view could not be assembled", failure));
            }
        }
        views.sort(Comparator.comparing(ProjectView::id));
        degraded.sort(Comparator.comparing(DegradedEntry::entry));
        return new Inventory(views, degraded);
    }

    @FunctionalInterface
    private interface ViewReader {
        ProjectView read(RegisteredProject project) throws IOException;
    }

    private static ProjectView unreadableView(String id, String name, String rootPath) {
        return new ProjectView(id, name, rootPath, false, List.of(), List.of(), 0, ProjectSummary.UNREADABLE_STATE,
                null, null, null, null);
    }

    public ProjectView inspectProject(String projectIdentifier) throws IOException {
        return view(projectResolver.resolve(projectIdentifier));
    }

    /** {@link #inspectProject} that reports the unreadable registry entries it ignored instead of failing on them (Q24). */
    public Inspection inspection(String projectIdentifier) throws IOException {
        ProjectResolver.Resolution resolution = projectResolver.resolveTolerantly(projectIdentifier);
        return new Inspection(view(resolution.project()), resolution.unreadable());
    }

    /**
     * {@link #inspectProject} for a status answer: the index state without the repository's structure. The
     * languages, build systems and module count are not read by a status, so the tree is not walked and a discovery
     * that would fail (unreadable directory, traversal budget) cannot fail the status.
     */
    public ProjectView inspectStatus(String projectIdentifier) throws IOException {
        return statusView(projectResolver.resolve(projectIdentifier));
    }

    /** {@link #inspectStatus} that reports the unreadable registry entries it ignored instead of failing on them (Q24). */
    public Inspection statusInspection(String projectIdentifier) throws IOException {
        ProjectResolver.Resolution resolution = projectResolver.resolveTolerantly(projectIdentifier);
        return new Inspection(statusView(resolution.project()), resolution.unreadable());
    }

    /** The project with its index state and no discovery: languages and build systems empty, no module counted. */
    public ProjectView statusView(RegisteredProject project) throws IOException {
        Objects.requireNonNull(project, "project");
        return withIndexState(project, Files.isDirectory(project.rootPath()), List.of(), List.of(), 0);
    }

    /**
     * The run {@code projectId} offers for resume (ADR 0039 sec. 6), or empty. It reads the project state and the run
     * it references, nothing else: no write, no lease, no repair, so it leaves {@code MINOS_HOME} untouched once the
     * application is open. An identifier that is not a project UUID offers nothing.
     */
    public Optional<ResumableRunStatus> resumableRun(String projectId) {
        UUID id;
        try {
            id = UUID.fromString(Objects.requireNonNull(projectId, "projectId"));
        } catch (IllegalArgumentException notAProjectId) {
            return Optional.empty();
        }
        return ResumableRunSummary.of(stateStore, id).map(summary -> new ResumableRunStatus(summary.runId(),
                summary.phase().name(), summary.checkpointAt(), summary.resumableTargets(),
                summary.completedExecutions()));
    }

    /**
     * The runs offered for resume across the registry, ordered by project identifier. Same reading as
     * {@link #resumableRun(String)}: no write, no lease, no discovery. A project that cannot be read is one
     * {@link DegradedEntry}, never a failure of the whole answer; a registry that cannot be listed at all still
     * fails, and an interruption is rethrown.
     */
    public ResumableRunInventory resumableRuns() throws IOException {
        ProjectRegistry.Inventory registered = registry.inventory();
        List<ResumableRunInventory.ProjectRun> runs = new ArrayList<>();
        List<DegradedEntry> unreadable = new ArrayList<>(registered.unreadable());
        for (RegisteredProject project : registered.projects()) {
            String id = project.id().toString();
            try {
                resumableRun(id).ifPresent(run ->
                        runs.add(new ResumableRunInventory.ProjectRun(id, project.displayName(), run)));
            } catch (RuntimeException failure) {
                if (Thread.currentThread().isInterrupted()) throw failure;
                unreadable.add(DegradedEntry.of(id, "resumable run could not be read", failure));
            }
        }
        runs.sort(Comparator.comparing(ResumableRunInventory.ProjectRun::projectId));
        unreadable.sort(Comparator.comparing(DegradedEntry::entry));
        return new ResumableRunInventory(runs, unreadable);
    }

    public record Inspection(ProjectView project, List<DegradedEntry> unreadable) {
        public Inspection {
            Objects.requireNonNull(project, "project");
            unreadable = List.copyOf(Objects.requireNonNull(unreadable, "unreadable"));
        }
    }

    public ProjectView view(RegisteredProject project) throws IOException {
        Objects.requireNonNull(project, "project");
        boolean rootAvailable = Files.isDirectory(project.rootPath());
        List<String> languages = List.of();
        List<String> buildSystems = List.of();
        int moduleCount = 0;
        if (rootAvailable) {
            ProjectDiscovery discovery = discoveryService.discover(project.rootPath());
            languages = discovery.languages().stream().map(Enum::name).sorted().toList();
            buildSystems = discovery.buildSystems().stream().map(Enum::name).sorted().toList();
            moduleCount = discovery.modules().size();
        }

        return withIndexState(project, rootAvailable, languages, buildSystems, moduleCount);
    }

    /** The one reading of the index state, shared by the views that discover the repository and by the status. */
    private ProjectView withIndexState(
            RegisteredProject project,
            boolean rootAvailable,
            List<String> languages,
            List<String> buildSystems,
            int moduleCount
    ) throws IOException {
        // A status read takes no lifecycle lease and writes nothing: it reports the last state published
        // by the indexing run, brought in line with the authoritative snapshot in memory only (lot 2, P1).
        // Only the identity of the active snapshot is read: the snapshot itself is never loaded.
        ProjectIndexStateReconciler.ReconciledState consistency = reconciler.observeStatusState(project.id());
        Optional<String> active = consistency.activeSnapshotId();
        String activeSnapshotId = active.orElse(null);
        Optional<ProjectIndexState> persistedState = consistency.projectState();
        String indexState = persistedState
                .map(state -> state.availability().name())
                .orElse(active.isPresent() ? ProjectIndexState.Availability.READY.name()
                        : ProjectIndexState.Availability.NEVER_INDEXED.name());

        Optional<IndexingRun> activeRun = activeSnapshotId == null
                ? Optional.empty()
                : stateStore.listRuns(project.id()).stream()
                    .filter(run -> run.status() == IndexingRun.Status.SUCCEEDED)
                    .filter(run -> run.activeSnapshotAfter().filter(activeSnapshotId::equals).isPresent())
                    .max(Comparator.comparing(run -> run.completedAt().orElse(run.createdAt())));

        Optional<IndexImportHistory> manualHistory = historyStore.read(project.id()).filter(candidate ->
                activeSnapshotId != null && activeSnapshotId.equals(candidate.snapshotId()));
        String lastSuccessfulIndexAt = activeRun.flatMap(IndexingRun::completedAt).map(Instant::toString)
                .orElseGet(() -> manualHistory.map(value -> value.completedAt().toString()).orElse(null));
        String providerId = activeRun.map(ProjectInspectionService::providerIds).filter(value -> !value.isBlank())
                .orElseGet(() -> manualHistory.map(IndexImportHistory::providerId).orElse(null));
        String providerVersion = activeRun.map(this::providerVersions).filter(value -> !value.isBlank())
                .orElseGet(() -> manualHistory.map(IndexImportHistory::providerVersion).orElse(null));

        return new ProjectView(project.id().toString(), project.displayName(), project.rootPath().toString(), rootAvailable,
                languages, buildSystems, moduleCount, indexState, activeSnapshotId, lastSuccessfulIndexAt,
                providerId, providerVersion);
    }

    private static String providerIds(IndexingRun run) {
        return run.executions().stream().map(IndexingRun.IndexerExecution::indexerId).distinct().sorted()
                .collect(Collectors.joining(","));
    }

    private String providerVersions(IndexingRun run) {
        return run.executions().stream().map(IndexingRun.IndexerExecution::indexerId).distinct().sorted()
                .map(id -> Optional.ofNullable(knownProviders.get(id)).map(IndexerDescriptor::version)
                        .map(version -> id + "@" + version).orElse(id + "@unknown"))
                .collect(Collectors.joining(","));
    }

    public record Inventory(List<ProjectView> projects, List<DegradedEntry> degraded) {
        public Inventory {
            projects = List.copyOf(Objects.requireNonNull(projects, "projects"));
            degraded = List.copyOf(Objects.requireNonNull(degraded, "degraded"));
        }
    }

    public record ProjectView(String id, String name, String rootPath, boolean rootAvailable, List<String> languages,
                              List<String> buildSystems, int moduleCount, String indexState, String activeSnapshotId,
                              String lastSuccessfulIndexAt, String providerId, String providerVersion)
            implements ProjectSummary {
        public ProjectView {
            requireText(id, "id"); requireText(name, "name"); requireText(rootPath, "rootPath");
            languages = List.copyOf(Objects.requireNonNull(languages, "languages"));
            buildSystems = List.copyOf(Objects.requireNonNull(buildSystems, "buildSystems"));
            if (moduleCount < 0) throw new IllegalArgumentException("moduleCount must not be negative");
            requireText(indexState, "indexState");
        }
    }
}
