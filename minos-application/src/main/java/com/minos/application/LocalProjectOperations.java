package com.minos.application;

import com.minos.application.indexing.PublishedSnapshotRetention;
import com.minos.orchestration.IndexImportHistory;
import com.minos.orchestration.IndexImportHistoryStore;
import com.minos.orchestration.IndexStateStoreException;
import com.minos.application.resolution.ProjectResolver;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.discovery.ModuleAssignmentRule;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.io.BoundedFileDigest;
import com.minos.orchestration.ImportedSnapshotId;
import com.minos.orchestration.IndexArtifactLimits;
import com.minos.orchestration.IndexStateStore;
import com.minos.orchestration.ProjectIndexState;
import com.minos.orchestration.ProviderId;
import com.minos.orchestration.ScipArtifactImporter;
import com.minos.orchestration.ScipSymbolSnapshotReport;
import com.minos.orchestration.ScipSymbolSnapshotRequest;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.domain.registry.UnreadableRegistryException;
import com.minos.storage.StorageRetentionService;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.diagnostics.UsageException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import static com.minos.diagnostics.PublicErrorMessages.leafName;

/** Local application adapter over the selected MINOS storage backend. */
public final class LocalProjectOperations implements ProjectOperations, AutoCloseable {
    private static final System.Logger LOGGER = System.getLogger(LocalProjectOperations.class.getName());
    private static final String MODULES_NOT_ASSIGNED =
            "modules were not assigned to the imported symbols: the project discovery failed or found no module";

    private final MinosApplication ownedApplication;
    private final ProjectRegistry registry;
    private final ProjectResolver projectResolver;
    private final CodeKnowledgeSnapshotStore snapshotStore;
    private final IndexStateStore stateStore;
    private final ProjectInspectionService inspectionService;
    private final ScipArtifactImporter scipArtifactImporter;
    private final PublishedSnapshotRetention retention;
    private final IndexImportHistoryStore historyStore;
    private final ProjectDiscoveryService discoveryService;

    /**
     * The collaborators of the local operations. MinosApplication assembles them from its ports
     * (localProjectOperationsDependencies): no other class reads those ports (ADR 0042).
     */
    record Dependencies(
            ProjectRegistry registry,
            CodeKnowledgeSnapshotStore snapshotStore,
            IndexStateStore stateStore,
            ProjectInspectionService inspectionService,
            ScipArtifactImporter scipArtifactImporter,
            StorageRetentionService retentionService,
            IndexImportHistoryStore historyStore,
            ProjectDiscoveryService discoveryService
    ) {
        Dependencies {
            Objects.requireNonNull(registry, "registry");
            Objects.requireNonNull(snapshotStore, "snapshotStore");
            Objects.requireNonNull(stateStore, "stateStore");
            Objects.requireNonNull(inspectionService, "inspectionService");
            Objects.requireNonNull(scipArtifactImporter, "scipArtifactImporter");
            Objects.requireNonNull(retentionService, "retentionService");
            Objects.requireNonNull(historyStore, "historyStore");
            Objects.requireNonNull(discoveryService, "discoveryService");
        }
    }

    /** Opens the application of {@code home} and owns it: {@link #close()} closes it. */
    public LocalProjectOperations(Path home) throws IOException { this(MinosApplication.open(home), true); }

    /** Operations over an application the caller keeps open and closes. */
    public LocalProjectOperations(MinosApplication application) { this(application, false); }

    LocalProjectOperations(Dependencies dependencies) { this(dependencies, null); }

    private LocalProjectOperations(MinosApplication application, boolean ownsApplication) {
        this(Objects.requireNonNull(application, "application").localProjectOperationsDependencies(),
                ownsApplication ? application : null);
    }

    private LocalProjectOperations(Dependencies dependencies, MinosApplication ownedApplication) {
        Dependencies value = Objects.requireNonNull(dependencies, "dependencies");
        this.ownedApplication = ownedApplication;
        this.registry = value.registry();
        this.projectResolver = new ProjectResolver(registry);
        this.snapshotStore = value.snapshotStore();
        this.stateStore = value.stateStore();
        this.inspectionService = value.inspectionService();
        this.scipArtifactImporter = value.scipArtifactImporter();
        this.retention = new PublishedSnapshotRetention(value.retentionService());
        this.historyStore = value.historyStore();
        this.discoveryService = value.discoveryService();
    }

    @Override public ProjectView addProject(Path rootPath, String displayName) throws IOException {
        RegisteredProject registered;
        try {
            registered = registry.registerProject(rootPath, displayName);
        } catch (IOException | RuntimeException failure) {
            // A mutation stays strict: it cannot know whether the unreadable entry is the one it was about to
            // overwrite. It refuses, and says why instead of surfacing a raw read failure (Q24).
            if (Thread.currentThread().isInterrupted()) throw failure;
            // A path that is not a directory is its own failure, whatever the state of the registry.
            if (!Files.isDirectory(rootPath)) throw failure;
            Optional<UnreadableRegistryException> explained = registry.explainUnreadable(
                    "the uniqueness of the registration cannot be guaranteed");
            if (explained.isEmpty()) throw failure;
            explained.get().addSuppressed(failure);
            throw explained.get();
        }
        return projectView(inspectionService.view(registered));
    }
    @Override public List<ProjectView> listProjects() throws IOException { return inventory().projects(); }
    @Override public ProjectInventory inventory() throws IOException {
        ProjectInspectionService.Inventory inventory = inspectionService.inventory();
        return new ProjectInventory(
                inventory.projects().stream().map(LocalProjectOperations::projectView).toList(), inventory.degraded());
    }
    @Override public ProjectView inspectProject(String projectIdentifier) throws IOException {
        return projectView(inspectionService.inspectProject(projectIdentifier));
    }
    @Override public ProjectInspection inspection(String projectIdentifier) throws IOException {
        ProjectInspectionService.Inspection inspection = inspectionService.inspection(projectIdentifier);
        return new ProjectInspection(projectView(inspection.project()), inspection.unreadable());
    }
    @Override public ProjectInspection statusInspection(String projectIdentifier) throws IOException {
        ProjectInspectionService.Inspection inspection = inspectionService.statusInspection(projectIdentifier);
        return new ProjectInspection(projectView(inspection.project()), inspection.unreadable());
    }

    @Override
    public IndexImportResult importScip(String projectIdentifier, Path indexFile, String providerId,
                                        String providerVersion, String moduleId, String snapshotId) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        try (IndexStateStore.ProjectLease ignored = stateStore.acquireProjectLease(project.id())) {
            return importScipLocked(project, indexFile, providerId, providerVersion, moduleId, snapshotId);
        }
    }

    /** The SCIP artifact to import, absolute and normalized; a link or anything but a regular file is refused by name. */
    static Path requireRegularArtifact(Path indexFile) {
        Path artifact = Objects.requireNonNull(indexFile, "indexFile").toAbsolutePath().normalize();
        if (Files.isSymbolicLink(artifact) || !Files.isRegularFile(artifact, LinkOption.NOFOLLOW_LINKS)) {
            throw new UsageException("SCIP artifact must be an existing regular file: " + leafName(artifact));
        }
        return artifact;
    }

    private IndexImportResult importScipLocked(RegisteredProject project, Path indexFile, String providerId,
                                                String providerVersion, String moduleId, String snapshotId)
            throws IOException {
        Path artifact = requireRegularArtifact(indexFile);
        String safeProviderId = ProviderId.require(providerId);
        String imposedModuleId = blankToNull(moduleId);
        ModuleAssignmentRule moduleAssignment =
                imposedModuleId == null ? discoveredModules(project) : ModuleAssignmentRule.none();
        String effectiveSnapshotId = snapshotId == null || snapshotId.isBlank()
                ? ImportedSnapshotId.of(BoundedFileDigest.sha256Exact(
                        artifact, IndexArtifactLimits.MAX_SCIP_ARTIFACT_BYTES, "SCIP artifact"),
                        imposedModuleId, safeProviderId, blankToNull(providerVersion), moduleAssignment)
                : snapshotId;
        ScipSymbolSnapshotReport report = scipArtifactImporter.importSnapshot(
                artifact,
                new ScipSymbolSnapshotRequest(project.id(), effectiveSnapshotId, imposedModuleId, safeProviderId,
                        blankToNull(providerVersion), "application-" + effectiveSnapshotId, java.util.Map.of(), "",
                        moduleAssignment),
                snapshotStore);

        Instant completedAt = Instant.now();
        ProjectIndexState committedState = new ProjectIndexState(project.id(), ProjectIndexState.Availability.READY,
                Optional.of(effectiveSnapshotId), Optional.empty(), completedAt,
                Optional.of("active snapshot imported explicitly through import-scip"));
        boolean snapshotDurabilityPending = report.commitStatus()
                == ScipSymbolSnapshotReport.CommitStatus.COMMITTED_DURABILITY_PENDING;
        CommitOutcome commitOutcome = saveCommittedState(
                committedState, snapshotDurabilityPending, report.commitDiagnostic());
        // The same retention as an indexing, once the state names the published snapshot: the file store then
        // protects it twice, and a state left pending still protects the snapshot it names.
        String importDiagnostic = diagnostic(commitOutcome.diagnostic(), retention.compact(project.id()).orElse(null));
        if (imposedModuleId == null && moduleAssignment.isEmpty()) {
            importDiagnostic = diagnostic(importDiagnostic, MODULES_NOT_ASSIGNED);
        }
        try {
            historyStore.write(project.id(), new IndexImportHistory(
                    effectiveSnapshotId, safeProviderId, blankToNull(providerVersion), completedAt));
        } catch (IOException failure) {
            // CLI history is secondary evidence. The active snapshot remains authoritative, so the import
            // still succeeds; the failure is journaled (class only: no path, no exception message).
            LOGGER.log(System.Logger.Level.WARNING,
                    "MINOS could not write the CLI import history of project " + project.id()
                            + "; the active snapshot stays authoritative: " + failure.getClass().getSimpleName());
        }

        return new IndexImportResult(project.id().toString(), report.snapshotId(), safeProviderId,
                blankToNull(providerVersion), report.normalizedSymbolCount(), report.occurrenceCount(),
                report.relationshipCount(), report.relatedTestRelationshipCount(), report.unresolvedOccurrenceCount(),
                report.unresolvedRelationshipCount(), completedAt.toString(), commitOutcome.status(),
                importDiagnostic);
    }

    /**
     * The rule of the autonomous indexing over the modules of the project. An import also serves as a fallback: when
     * the discovery fails, the rule is empty, the snapshot is published without modules and its diagnostic says so.
     */
    private ModuleAssignmentRule discoveredModules(RegisteredProject project) throws IOException {
        try {
            return ModuleAssignmentRule.of(project.id().toString(), discoveryService.discover(project.rootPath()));
        } catch (IOException | RuntimeException failure) {
            if (Thread.currentThread().isInterrupted()) throw failure;
            // Class only: the message of a discovery failure may name a path.
            LOGGER.log(System.Logger.Level.WARNING,
                    "MINOS could not discover the modules of project " + project.id()
                            + "; its import is published without them: " + failure.getClass().getSimpleName());
            return ModuleAssignmentRule.none();
        }
    }

    private CommitOutcome saveCommittedState(
            ProjectIndexState state,
            boolean snapshotDurabilityPending,
            String snapshotDiagnostic
    ) {
        IndexStateStoreException firstFailure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                stateStore.saveProjectState(state);
                if (snapshotDurabilityPending) {
                    return new CommitOutcome(
                            IndexImportCommitStatus.COMMITTED_DURABILITY_PENDING,
                            diagnostic(snapshotDiagnostic,
                                    "active snapshot is authoritative; durable commit acknowledgement remains pending"));
                }
                return new CommitOutcome(IndexImportCommitStatus.COMMITTED, null);
            } catch (IndexStateStoreException failure) {
                if (firstFailure == null) firstFailure = failure;
                else firstFailure.addSuppressed(failure);
            }
        }
        String metadataDiagnostic = "project index metadata persistence failed after 2 attempts: "
                + safeMessage(firstFailure);
        return snapshotDurabilityPending
                ? new CommitOutcome(
                        IndexImportCommitStatus.COMMITTED_DURABILITY_AND_METADATA_PENDING,
                        diagnostic(snapshotDiagnostic, metadataDiagnostic))
                : new CommitOutcome(
                        IndexImportCommitStatus.COMMITTED_METADATA_PENDING,
                        "active snapshot committed; " + metadataDiagnostic);
    }

    private static String diagnostic(String first, String second) {
        if (first == null || first.isBlank()) return second;
        if (second == null || second.isBlank()) return first;
        return first + "; " + second;
    }

    private static String safeMessage(RuntimeException failure) {
        if (failure == null) return "unknown state persistence failure";
        return PublicErrorMessages.sanitize(failure.getMessage(), failure.getClass().getSimpleName());
    }

    private static ProjectView projectView(ProjectInspectionService.ProjectView view) {
        return new ProjectView(view.id(), view.name(), view.rootPath(), view.rootAvailable(), view.languages(),
                view.buildSystems(), view.moduleCount(), view.indexState(), view.activeSnapshotId(),
                view.lastSuccessfulIndexAt(), view.providerId(), view.providerVersion());
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }

    private record CommitOutcome(IndexImportCommitStatus status, String diagnostic) {
        private CommitOutcome {
            Objects.requireNonNull(status, "status");
        }
    }

    @Override public void close() throws IOException { if (ownedApplication != null) ownedApplication.close(); }
}
