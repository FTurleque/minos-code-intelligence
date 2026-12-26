package com.minos.application;

import com.minos.application.resolution.ProjectResolver;
import com.minos.context.CodeSearchCriteria;
import com.minos.context.CodeSearchResponse;
import com.minos.context.CodeSearchService;
import com.minos.context.IndexedSource;
import com.minos.context.LocalSourceReader;
import com.minos.context.SourceExcerpt;
import com.minos.diagnostics.UsageException;
import com.minos.domain.RelationshipKind;
import com.minos.domain.RelationshipSearchCriteria;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolSearchCriteria;
import com.minos.query.RelationshipQueryService;
import com.minos.query.RelationshipResult;
import com.minos.query.SnapshotCoverageLimitations;
import com.minos.query.SymbolQueryService;
import com.minos.query.SymbolResult;
import com.minos.query.UsageResult;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeReader;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.SnapshotReadView;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Application-level read service over the active Code Intelligence snapshot of a project. */
public final class ProjectQueryService {

    /** One text for every file that is not served: the answer never tells whether an unindexed file exists. */
    private static final String NO_READABLE_SOURCE = "no readable source of the active snapshot has this fileId";

    /** Reads one source under a project root; empty when the identifier names no readable file. */
    @FunctionalInterface
    interface SourceFiles {
        Optional<LocalSourceReader.SourceFile> read(Path projectRoot, String fileId) throws IOException;
    }

    private final ProjectResolver projectResolver;
    private final CodeKnowledgeSnapshotStore snapshotStore;
    private final SourceFiles sourceFiles;

    public ProjectQueryService(ProjectRegistry projectRegistry, CodeKnowledgeSnapshotStore snapshotStore) {
        this(new ProjectResolver(projectRegistry), snapshotStore);
    }

    public ProjectQueryService(ProjectResolver projectResolver, CodeKnowledgeSnapshotStore snapshotStore) {
        this(projectResolver, snapshotStore, (root, fileId) -> new LocalSourceReader(root).read(fileId));
    }

    /** Reads the indexed sources through {@code sourceFiles}; for a test that observes the reads. */
    ProjectQueryService(
            ProjectResolver projectResolver, CodeKnowledgeSnapshotStore snapshotStore, SourceFiles sourceFiles
    ) {
        this.projectResolver = Objects.requireNonNull(projectResolver, "projectResolver");
        this.snapshotStore = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.sourceFiles = Objects.requireNonNull(sourceFiles, "sourceFiles");
    }

    public List<SymbolResult> findSymbols(String projectIdentifier, SymbolSearchCriteria criteria) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return loadQueryService(project).findSymbolResults(project.id().toString(), Objects.requireNonNull(criteria, "criteria"));
    }

    /**
     * The ids of the project's own symbols that carry exactly this qualified name: none when it is unknown or belongs
     * to a dependency only, several when it is ambiguous (overloads). All of them are returned, so the caller can count
     * them and never has to choose one.
     */
    public List<String> localSymbolIds(String projectIdentifier, String qualifiedName) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return loadReader(project)
                .findSymbols(project.id().toString(), SymbolSearchCriteria.qualifiedName(qualifiedName, Integer.MAX_VALUE))
                .stream().filter(symbol -> !symbol.external()).map(Symbol::id).toList();
    }

    public List<SymbolResult> getFileSymbols(String projectIdentifier, String fileId, int limit) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return loadQueryService(project).getFileSymbolResults(project.id().toString(), fileId, limit);
    }

    public List<UsageResult> findUsages(String projectIdentifier, String symbolId, int limit) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return new SymbolQueryService(loadReader(project)).findUsageResults(project.id().toString(), symbolId, limit);
    }

    public List<RelationshipResult> findRelationships(String projectIdentifier, RelationshipSearchCriteria criteria) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return new RelationshipQueryService(loadReader(project)).findRelationshipResults(project.id().toString(), Objects.requireNonNull(criteria, "criteria"));
    }

    /** The limitations of relationship answers of the given kinds, computed on the active snapshot's content. */
    public List<String> relationshipLimitations(String projectIdentifier, Set<RelationshipKind> kinds) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        CodeKnowledgeSnapshot snapshot = snapshotStore.loadActiveReadView(project.id())
                .orElseThrow(() -> new IllegalStateException("project has no active symbol snapshot: " + project.id()))
                .snapshot();
        return SnapshotCoverageLimitations.relationshipLimitations(snapshot, Objects.requireNonNull(kinds, "kinds"));
    }

    public CodeSearchResponse searchCode(String projectIdentifier, CodeSearchCriteria criteria) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return new CodeSearchService(loadReader(project), new LocalSourceReader(project.rootPath()))
                .search(project.id().toString(), Objects.requireNonNull(criteria, "criteria"));
    }

    public SourceExcerpt getSource(String projectIdentifier, String fileId) throws IOException {
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        return new LocalSourceReader(project.rootPath()).readFull(fileId);
    }

    /**
     * The lines {@code startLine} to {@code endLine} of a file that carries at least one symbol in the active snapshot,
     * as they are on the disk now. The identifier is compared as is with those of the snapshot, before anything is
     * opened: another spelling of an indexed path is another file.
     *
     * @throws UsageException with one fixed text when the file is not indexed, absent, outside the root, a link or
     *                        unreadable, or when the project has no active snapshot; with its own text for the range
     */
    public IndexedSource readIndexedSource(
            String projectIdentifier, String fileId, int startLine, int endLine, int maxTokens
    ) throws IOException {
        LocalSourceReader.requireOrderedRange(startLine, endLine);
        RegisteredProject project = projectResolver.resolve(projectIdentifier);
        SnapshotReadView view = snapshotStore.loadActiveReadView(project.id())
                .orElseThrow(() -> new UsageException(NO_READABLE_SOURCE));
        if (view.reader().findFileSymbols(project.id().toString(), fileId, 1).isEmpty()) {
            throw new UsageException(NO_READABLE_SOURCE);
        }
        return new IndexedSource(
                readableSource(project.rootPath(), fileId).range(startLine, endLine, maxTokens),
                view.snapshot().snapshotId());
    }

    private LocalSourceReader.SourceFile readableSource(Path projectRoot, String fileId) {
        Optional<LocalSourceReader.SourceFile> source;
        try {
            source = sourceFiles.read(projectRoot, fileId);
        } catch (IOException | IllegalArgumentException refused) {
            // Absent, denied, too large, escaping or not a physical file: the caller learns none of it.
            throw new UsageException(NO_READABLE_SOURCE);
        }
        return source.orElseThrow(() -> new UsageException(NO_READABLE_SOURCE));
    }

    private SymbolQueryService loadQueryService(RegisteredProject project) throws IOException {
        return new SymbolQueryService(loadReader(project));
    }

    /** The reads of the active snapshot's view: the use case reaches no write (ADR 0056). */
    private CodeKnowledgeReader loadReader(RegisteredProject project) throws IOException {
        return snapshotStore.loadActiveReadView(project.id())
                .orElseThrow(() -> new IllegalStateException("project has no active symbol snapshot: " + project.id()))
                .reader();
    }
}
