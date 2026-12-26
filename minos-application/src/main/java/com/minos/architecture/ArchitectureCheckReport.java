package com.minos.architecture;

import java.util.List;
import java.util.Objects;

import static com.minos.domain.Preconditions.requireText;

/**
 * What a module graph breaks among the rules it was checked against. The graph does not see every reference:
 * {@code limitations} and {@code unassignedDependencyCount} are those of the graph, and the absence of a violation is an
 * observation, never a proof of conformity.
 */
public record ArchitectureCheckReport(
        String projectId,
        String snapshotId,
        int rulesChecked,
        List<ArchitectureViolation> violations,
        int unassignedDependencyCount,
        List<String> limitations
) {

    public enum Verdict {
        VIOLATIONS,
        NO_VIOLATION_OBSERVED
    }

    public ArchitectureCheckReport {
        requireText(projectId, "projectId");
        requireText(snapshotId, "snapshotId");
        violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
        limitations = List.copyOf(Objects.requireNonNull(limitations, "limitations"));
    }

    public Verdict verdict() {
        return violations.isEmpty() ? Verdict.NO_VIOLATION_OBSERVED : Verdict.VIOLATIONS;
    }
}
