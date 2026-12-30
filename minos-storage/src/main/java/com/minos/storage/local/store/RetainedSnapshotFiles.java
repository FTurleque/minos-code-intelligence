package com.minos.storage.local.store;

import com.minos.storage.codec.KnowledgeSnapshotCodecs;
import com.minos.storage.codec.QueryViewMemoryBudget;
import com.minos.storage.codec.SnapshotIntegrityService;
import com.minos.storage.codec.SnapshotLimits;
import com.minos.storage.codec.SnapshotPayloadInspector;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.RetainedSnapshot;
import com.minos.store.SnapshotDescriptor;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static com.minos.diagnostics.PublicErrorMessages.leafName;

/**
 * The snapshot files that retention still keeps for a project, listed and read by the identifier written in their
 * header. No lease is taken: a file deleted meanwhile is an absent snapshot, never a blocked retention.
 */
final class RetainedSnapshotFiles {

    private static final String FILE_PREFIX = "snapshot-";
    /** The order of retention: the most recent file first, then the name. */
    private static final Comparator<DatedFile> MOST_RECENT_FIRST = Comparator.comparing(DatedFile::modifiedAt).reversed()
            .thenComparing(file -> file.path().getFileName().toString());

    private final SnapshotRepository snapshotRepository;
    private final ActiveSnapshotRepository activeSnapshotRepository;
    private final SnapshotIntegrityService integrityService;
    private final SnapshotLimits limits;
    private final QueryViewMemoryBudget memoryBudget;

    RetainedSnapshotFiles(
            SnapshotRepository snapshotRepository,
            ActiveSnapshotRepository activeSnapshotRepository,
            SnapshotIntegrityService integrityService,
            SnapshotLimits limits,
            QueryViewMemoryBudget memoryBudget
    ) {
        this.snapshotRepository = snapshotRepository;
        this.activeSnapshotRepository = activeSnapshotRepository;
        this.integrityService = integrityService;
        this.limits = limits;
        this.memoryBudget = memoryBudget;
    }

    /** The active snapshot, then the others from the most recent to the oldest, each identifier once. */
    List<RetainedSnapshot> list(UUID projectId) throws IOException {
        // The files before the pointer: a snapshot published in between is then listed as the active one, never as a
        // historical one.
        List<DatedFile> files = filesOf(projectId);
        Optional<SnapshotDescriptor> active = activeSnapshotRepository.read(projectId);
        Map<String, RetainedSnapshot> retained = new LinkedHashMap<>();
        if (active.isPresent()) {
            String activeId = active.orElseThrow().snapshotId();
            Path file = snapshotRepository.resolveSnapshotFile(projectId, active.orElseThrow().fileName());
            retained.put(activeId, new RetainedSnapshot(activeId, modifiedAt(file), true));
        }
        for (DatedFile file : files) {
            Optional<String> snapshotId = snapshotIdOf(projectId, file.path());
            snapshotId.ifPresent(id ->
                    retained.putIfAbsent(id, new RetainedSnapshot(id, Optional.of(file.modifiedAt()), false)));
        }
        return List.copyOf(retained.values());
    }

    /**
     * Applies {@code reader} to a historical snapshot, inside the reservation of its weight; empty when no file holds
     * it any more. The snapshot enters no cache.
     */
    <T> Optional<T> read(UUID projectId, String snapshotId, Function<CodeKnowledgeSnapshot, T> reader)
            throws IOException {
        String prefix = filePrefix(snapshotId);
        for (DatedFile file : filesOf(projectId)) {
            if (!file.path().getFileName().toString().startsWith(prefix)) continue;
            try {
                return Optional.of(readFile(projectId, snapshotId, file.path(), reader));
            } catch (NoSuchFileException deleted) {
                // Deleted by retention since it was listed: the same identifier may still have an older file.
            }
        }
        return Optional.empty();
    }

    private <T> T readFile(UUID projectId, String snapshotId, Path file, Function<CodeKnowledgeSnapshot, T> reader)
            throws IOException {
        SnapshotPayloadInspector.Header header = headerOf(file);
        String sha256 = sha256Of(file);
        SnapshotPayloadInspector.EntityCounts counts =
                SnapshotPayloadInspector.countVerified(file, header.formatVersion(), sha256, limits);
        long weight = limits.viewWeightBytes(header.formatVersion(), Files.size(file),
                counts.symbols(), counts.occurrences(), counts.relationships());
        try (QueryViewMemoryBudget.Reservation ignored = memoryBudget.reserve(weight)) {
            CodeKnowledgeSnapshot snapshot = KnowledgeSnapshotCodecs.forVersion(header.formatVersion(), limits)
                    .readVerified(file, sha256);
            // The decoded values, which the checksum covers, and not those of the header read before.
            requireIdentity(snapshot.projectId(), snapshot.snapshotId(), projectId, snapshotId, file);
            return reader.apply(snapshot);
        }
    }

    private List<DatedFile> filesOf(UUID projectId) throws IOException {
        List<DatedFile> files = new ArrayList<>();
        for (Path path : snapshotRepository.listSnapshotFiles(projectId)) {
            modifiedAt(path).ifPresent(instant -> files.add(new DatedFile(path, instant)));
        }
        files.sort(MOST_RECENT_FIRST);
        return files;
    }

    /** Empty when the file no longer exists. */
    private static Optional<Instant> modifiedAt(Path file) throws IOException {
        try {
            return Optional.of(Files.getLastModifiedTime(file).toInstant());
        } catch (NoSuchFileException deleted) {
            return Optional.empty();
        }
    }

    /** The identifier the header of {@code file} declares; empty when the file no longer exists. */
    private Optional<String> snapshotIdOf(UUID projectId, Path file) throws IOException {
        try {
            SnapshotPayloadInspector.Header header = headerOf(file);
            requireIdentity(header.projectId(), header.snapshotId(), projectId, header.snapshotId(), file);
            return Optional.of(header.snapshotId());
        } catch (NoSuchFileException deleted) {
            return Optional.empty();
        }
    }

    /** An unreadable file fails the read, or the whole list, by its name: it is never left out in silence. */
    private SnapshotPayloadInspector.Header headerOf(Path file) throws IOException {
        try {
            return SnapshotPayloadInspector.header(file, limits);
        } catch (NoSuchFileException deleted) {
            throw deleted;
        } catch (IOException unreadable) {
            // The message of a file system failure holds the whole path.
            String reason = unreadable instanceof FileSystemException ? "" : ": " + unreadable.getMessage();
            throw new IOException("unreadable retained snapshot " + leafName(file) + reason, unreadable);
        }
    }

    /** The name of a file is made of the hash of its identifier: a content that says another one was altered. */
    private void requireIdentity(UUID actualProjectId, String actualSnapshotId, UUID projectId, String snapshotId,
                                 Path file) throws IOException {
        if (!actualProjectId.equals(projectId) || !actualSnapshotId.equals(snapshotId)
                || !file.getFileName().toString().startsWith(filePrefix(snapshotId))) {
            throw new IOException("retained snapshot identity does not match its file: " + leafName(file));
        }
    }

    private String filePrefix(String snapshotId) {
        return FILE_PREFIX + integrityService.logicalIdHash(snapshotId) + "-";
    }

    /** The SHA-256 of the content, which publication wrote in the file name after the hash of the identifier. */
    private static String sha256Of(Path file) {
        String name = file.getFileName().toString();
        return name.substring(name.lastIndexOf('-') + 1, name.lastIndexOf('.'));
    }

    private record DatedFile(Path path, Instant modifiedAt) { }
}
