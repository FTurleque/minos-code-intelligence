package com.minos.orchestration;

import com.minos.discovery.ModuleAssignmentRule;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.minos.domain.Preconditions.requireText;

/**
 * What a SCIP index needs to be published as a persistent MINOS snapshot.
 *
 * @param moduleId         module imposed on every symbol, or null
 * @param moduleAssignment rule that gives each local symbol the module of its file; empty when a module is imposed
 */
public record ScipSymbolSnapshotRequest(
        UUID projectId,
        String snapshotId,
        String moduleId,
        String providerId,
        String providerVersion,
        String indexRunId,
        Map<String, String> fileIdsByRelativePath,
        String projectRelativeRoot,
        ModuleAssignmentRule moduleAssignment
) {
    public ScipSymbolSnapshotRequest {
        Objects.requireNonNull(projectId, "projectId");
        requireText(snapshotId, "snapshotId");
        requireText(providerId, "providerId");
        moduleId = blankToNull(moduleId);
        providerVersion = blankToNull(providerVersion);
        indexRunId = blankToNull(indexRunId);
        fileIdsByRelativePath = fileIdsByRelativePath == null
                ? Map.of()
                : Map.copyOf(fileIdsByRelativePath);
        projectRelativeRoot = normalizeRelativeRoot(projectRelativeRoot);
        moduleAssignment = moduleAssignment == null ? ModuleAssignmentRule.none() : moduleAssignment;
        if (moduleId != null && !moduleAssignment.isEmpty()) {
            throw new IllegalArgumentException("an imposed module and a module assignment rule are exclusive");
        }
    }

    /** Compatibility constructor: no module attribution. */
    public ScipSymbolSnapshotRequest(
            UUID projectId,
            String snapshotId,
            String moduleId,
            String providerId,
            String providerVersion,
            String indexRunId,
            Map<String, String> fileIdsByRelativePath,
            String projectRelativeRoot
    ) {
        this(projectId, snapshotId, moduleId, providerId, providerVersion, indexRunId,
                fileIdsByRelativePath, projectRelativeRoot, ModuleAssignmentRule.none());
    }

    /** Compatibility constructor for historical project-root SCIP imports. */
    public ScipSymbolSnapshotRequest(
            UUID projectId,
            String snapshotId,
            String moduleId,
            String providerId,
            String providerVersion,
            String indexRunId,
            Map<String, String> fileIdsByRelativePath
    ) {
        this(projectId, snapshotId, moduleId, providerId, providerVersion, indexRunId,
                fileIdsByRelativePath, "");
    }

    private static String normalizeRelativeRoot(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        Path path = Path.of(value.replace('\\', '/')).normalize();
        if (path.isAbsolute() || path.startsWith("..")) {
            throw new IllegalArgumentException("projectRelativeRoot must stay inside the registered project");
        }
        String portable = path.toString().replace('\\', '/');
        return ".".equals(portable) ? "" : portable;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
