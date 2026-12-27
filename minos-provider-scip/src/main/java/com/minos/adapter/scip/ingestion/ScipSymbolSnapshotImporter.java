package com.minos.adapter.scip.ingestion;

import com.minos.diagnostics.PublicErrorMessages;
import com.minos.discovery.ModuleAssignmentRule;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipSearchCriteria;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolOccurrence;
import com.minos.domain.SymbolSearchCriteria;
import com.minos.io.BoundedInputStream;
import com.minos.io.CommitUncertainException;
import com.minos.io.ConfinedFileOpener;
import com.minos.io.PrivateLocalStorage;
import com.minos.io.Sha256;
import com.minos.orchestration.ImportedSnapshotId;
import com.minos.orchestration.ScipSymbolSnapshotReport;
import com.minos.orchestration.ScipSymbolSnapshotRequest;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.CodeKnowledgeStore;
import org.scip_code.scip.Index;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import static com.minos.diagnostics.PublicErrorMessages.leafName;

/** Explicit bridge between a SCIP artifact and the persistent MINOS snapshot. */
public final class ScipSymbolSnapshotImporter {

    private static final String DEFAULT_SCRATCH_DIRECTORY = ".minos-scip-import-scratch";
    private static final int MAX_SCRATCH_NAME_ATTEMPTS = 8;

    private final ScipIngestionLimits limits;
    private final Path scratchRoot;
    private final Runnable beforeSourceOpen;
    private final Consumer<Path> afterFrozenCreated;

    public ScipSymbolSnapshotImporter() {
        this(ScipIngestionLimits.DEFAULT, defaultScratchRoot());
    }

    ScipSymbolSnapshotImporter(ScipIngestionLimits limits) {
        this(limits, defaultScratchRoot());
    }

    ScipSymbolSnapshotImporter(ScipIngestionLimits limits, Path scratchRoot) {
        this(limits, scratchRoot, () -> { }, created -> { });
    }

    /**
     * Test seam, instance state: {@code beforeSourceOpen} runs after the path checks and right before the artifact is
     * opened; {@code afterFrozenCreated} runs on the frozen file the instant after it was created and before it is
     * written. Those are the instants a hostile process would put a link in place.
     */
    ScipSymbolSnapshotImporter(
            ScipIngestionLimits limits,
            Path scratchRoot,
            Runnable beforeSourceOpen,
            Consumer<Path> afterFrozenCreated
    ) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.scratchRoot = Objects.requireNonNull(scratchRoot, "scratchRoot").toAbsolutePath().normalize();
        this.beforeSourceOpen = Objects.requireNonNull(beforeSourceOpen, "beforeSourceOpen");
        this.afterFrozenCreated = Objects.requireNonNull(afterFrozenCreated, "afterFrozenCreated");
    }

    public ScipSymbolSnapshotReport importSnapshot(
            Path indexFile,
            ScipSymbolSnapshotRequest request,
            CodeKnowledgeSnapshotStore snapshotStore
    ) throws IOException {
        Objects.requireNonNull(indexFile, "indexFile");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(snapshotStore, "snapshotStore");

        try (FrozenArtifact frozen = freeze(indexFile)) {
            verifyHashDerivedSnapshotId(request.snapshotId(), frozen.sha256());
            Index index = new ScipIndexReader(limits).read(frozen.path());
            limits.validate(index);
            Map<String, String> fileIds = defaultFileIds(
                    index, request.fileIdsByRelativePath(), request.projectRelativeRoot());
            CapturingStore capture = new CapturingStore();
            ScipIngestionReport ingestion = new ScipIngestionAdapter().ingest(
                    index,
                    new ScipIngestionRequest(request.projectId().toString(), request.moduleId(), request.providerId(),
                            request.providerVersion(), request.indexRunId(), fileIds, request.projectRelativeRoot()),
                    capture);
            List<Symbol> symbols = capture.symbols().stream()
                    .map(symbol -> withModule(symbol, request.moduleAssignment())).toList();
            ScipSymbolSnapshotReport.CommitStatus commitStatus = ScipSymbolSnapshotReport.CommitStatus.COMMITTED;
            String commitDiagnostic = null;
            try {
                snapshotStore.publish(request.projectId(), request.snapshotId(),
                        symbols, capture.occurrences(), capture.relationships());
            } catch (CommitUncertainException uncertain) {
                try {
                    boolean targetIsActive = snapshotStore.loadActiveKnowledge(request.projectId())
                            .map(snapshot -> request.snapshotId().equals(snapshot.snapshotId()))
                            .orElse(false);
                    if (!targetIsActive) throw uncertain;
                } catch (IOException observationFailure) {
                    if (observationFailure != uncertain) uncertain.addSuppressed(observationFailure);
                    throw uncertain;
                }
                commitStatus = ScipSymbolSnapshotReport.CommitStatus.COMMITTED_DURABILITY_PENDING;
                commitDiagnostic = "authoritative snapshot is active but durable commit acknowledgement was lost: "
                        + safeMessage(uncertain);
            }

            return report(request.snapshotId(), ingestion, commitStatus, commitDiagnostic);
        }
    }

    /**
     * MINOS-AUD-F04: assigns a local symbol to the module of its file, with the architecture rule, for an explicit
     * import as for the autonomous indexing. An artifact can cover several modules (reactor): the assignment is
     * therefore made per symbol. External symbols and those outside any module stay without a module.
     */
    private static Symbol withModule(Symbol symbol, ModuleAssignmentRule rule) {
        if (rule.isEmpty() || symbol.external() || symbol.moduleId() != null) {
            return symbol;
        }
        return rule.moduleIdOf(symbol.fileId())
                .map(moduleId -> new Symbol(symbol.id(), symbol.symbolKey(), symbol.identityQuality(),
                        symbol.projectId(), moduleId, symbol.fileId(), symbol.parentSymbolId(), symbol.kind(),
                        symbol.name(), symbol.qualifiedName(), symbol.signature(), symbol.language(),
                        symbol.location(), symbol.resolutionStatus(), symbol.origin(), symbol.external(),
                        symbol.generated(), symbol.providerReferences()))
                .orElse(symbol);
    }

    private static ScipSymbolSnapshotReport report(
            String snapshotId,
            ScipIngestionReport ingestion,
            ScipSymbolSnapshotReport.CommitStatus commitStatus,
            String commitDiagnostic
    ) {
        return new ScipSymbolSnapshotReport(snapshotId, ingestion.catalogSymbolCount(),
                ingestion.normalizedSymbolCount(), ingestion.skippedSymbolCount(), ingestion.occurrenceCount(),
                ingestion.resolvedOccurrenceCount(), ingestion.unresolvedOccurrenceCount(),
                ingestion.skippedOccurrenceCount(), ingestion.providerRelationshipCount(),
                ingestion.providerRelationshipFactCount(), ingestion.relationshipCount(),
                ingestion.derivedRelationshipCount(), ingestion.relatedTestRelationshipCount(),
                ingestion.resolvedRelationshipCount(), ingestion.unresolvedRelationshipCount(),
                ingestion.skippedRelationshipFactCount(), ingestion.duplicateRelationshipCount(),
                commitStatus, commitDiagnostic);
    }

    private FrozenArtifact freeze(Path indexFile) throws IOException {
        Path source = indexFile.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(source) || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("SCIP index does not exist or is not a regular file: " + leafName(source));
        }
        Path frozen = createScratchFile();
        boolean success = false;
        try {
            long expectedBytes;
            String sha256;
            afterFrozenCreated.accept(frozen);
            beforeSourceOpen.run();
            try (SeekableByteChannel sourceChannel = ConfinedFileOpener.openRegularFileNoFollowChannel(source);
                 OutputStream output = PrivateLocalStorage.openPrivateOutputStream(frozen)) {
                expectedBytes = sourceChannel.size();
                if (expectedBytes < 1L || expectedBytes > limits.maxArtifactBytes()) {
                    throw new IOException("SCIP artifact size is outside configured byte limit: "
                            + expectedBytes + "/" + limits.maxArtifactBytes());
                }
                MessageDigest digest = Sha256.newDigest();
                BoundedInputStream bounded = new BoundedInputStream(
                        Channels.newInputStream(sourceChannel), expectedBytes, "SCIP artifact snapshot");
                // Wraps sourceChannel, closed by the enclosing try; closing this stream earlier would close the
                // channel before the size re-check below.
                DigestInputStream input = new DigestInputStream(bounded, digest); // NOSONAR java:S2095, closed with its channel
                input.transferTo(output);
                if (bounded.consumedBytes() != expectedBytes || sourceChannel.size() != expectedBytes) {
                    throw new IOException("SCIP artifact changed while being captured");
                }
                sha256 = Sha256.hex(digest);
            }
            if (Files.isSymbolicLink(frozen)
                    || !Files.isRegularFile(frozen, LinkOption.NOFOLLOW_LINKS)
                    || Files.size(frozen) != expectedBytes) {
                throw new IOException("frozen SCIP artifact length mismatch");
            }
            success = true;
            return new FrozenArtifact(frozen, sha256);
        } finally {
            if (!success) Files.deleteIfExists(frozen);
        }
    }

    private Path createScratchFile() throws IOException {
        prepareScratchRoot();
        for (int attempt = 0; attempt < MAX_SCRATCH_NAME_ATTEMPTS; attempt++) {
            Path candidate = scratchRoot.resolve("artifact-" + UUID.randomUUID() + ".scip").normalize();
            if (!scratchRoot.equals(candidate.getParent())) {
                throw new IOException("SCIP import scratch file escapes its private directory");
            }
            try {
                return PrivateLocalStorage.createPrivateFile(candidate);
            } catch (FileAlreadyExistsException collision) {
                // UUID collisions are not expected; CREATE_NEW semantics remain fail-closed.
            }
        }
        throw new IOException("unable to allocate a unique SCIP import scratch file");
    }

    private void prepareScratchRoot() throws IOException {
        PrivateLocalStorage.ensurePrivateDirectory(scratchRoot);
        if (Files.isSymbolicLink(scratchRoot)
                || !Files.isDirectory(scratchRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("SCIP import scratch path must be a real directory");
        }
    }

    private static Path defaultScratchRoot() {
        String home = System.getProperty("user.home", "").trim();
        if (home.isEmpty()) {
            throw new IllegalStateException("user.home is required for private SCIP import scratch storage");
        }
        return Path.of(home).toAbsolutePath().normalize().resolve(DEFAULT_SCRATCH_DIRECTORY);
    }

    private static void verifyHashDerivedSnapshotId(String snapshotId, String sha256) throws IOException {
        if (!ImportedSnapshotId.accepts(snapshotId, sha256)) {
            throw new IOException("SCIP artifact changed after its hash-derived snapshot id was computed");
        }
    }

    private static Map<String, String> defaultFileIds(
            Index index, Map<String, String> explicitFileIds, String projectRelativeRoot) {
        Map<String, String> fileIds = new LinkedHashMap<>(explicitFileIds);
        index.getDocumentsList().forEach(document -> {
            String relativePath = document.getRelativePath();
            String normalized = ScipIngestionRequest.normalizeProviderRelativePath(relativePath);
            if (normalized != null) {
                String projectRelative = projectRelativeRoot == null || projectRelativeRoot.isBlank()
                        ? normalized : projectRelativeRoot + "/" + normalized;
                fileIds.putIfAbsent(relativePath, projectRelative);
            }
        });
        return Map.copyOf(fileIds);
    }

    private static String safeMessage(Throwable failure) {
        return PublicErrorMessages.sanitize(failure.getMessage(), failure.getClass().getSimpleName());
    }

    private record FrozenArtifact(Path path, String sha256) implements AutoCloseable {
        private FrozenArtifact {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(sha256, "sha256");
        }

        @Override
        public void close() throws IOException {
            Files.deleteIfExists(path);
        }
    }

    private static final class CapturingStore implements CodeKnowledgeStore {
        private final Map<String, Symbol> symbolsById = new LinkedHashMap<>();
        private final Map<String, SymbolOccurrence> occurrencesById = new LinkedHashMap<>();
        private final Map<String, Relationship> relationshipsById = new LinkedHashMap<>();

        @Override public void putSymbols(Collection<Symbol> symbols) {
            if (symbols != null) symbols.forEach(symbol -> symbolsById.put(symbol.id(), symbol));
        }
        @Override public void putOccurrences(Collection<SymbolOccurrence> occurrences) {
            if (occurrences != null) occurrences.forEach(occurrence -> occurrencesById.put(occurrence.id(), occurrence));
        }
        @Override public void putRelationships(Collection<Relationship> relationships) {
            if (relationships != null) relationships.forEach(relationship -> relationshipsById.put(relationship.id(), relationship));
        }
        @Override public Optional<Symbol> findSymbolById(String projectId, String symbolId) {
            return Optional.ofNullable(symbolsById.get(symbolId));
        }
        @Override public List<Symbol> findSymbols(String projectId, SymbolSearchCriteria criteria) { throw unsupported(); }
        @Override public List<Symbol> findFileSymbols(String projectId, String fileId, int limit) { throw unsupported(); }
        @Override public List<SymbolOccurrence> findUsages(String projectId, String symbolId, int limit) { throw unsupported(); }
        @Override public List<Relationship> findRelationships(String projectId, RelationshipSearchCriteria criteria) { throw unsupported(); }
        private static UnsupportedOperationException unsupported() {
            return new UnsupportedOperationException("SCIP snapshot capture store is write-only");
        }
        private List<Symbol> symbols() { return List.copyOf(symbolsById.values()); }
        private List<SymbolOccurrence> occurrences() { return List.copyOf(occurrencesById.values()); }
        private List<Relationship> relationships() { return List.copyOf(relationshipsById.values()); }
    }
}
