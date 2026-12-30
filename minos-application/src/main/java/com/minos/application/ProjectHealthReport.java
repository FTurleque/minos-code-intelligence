package com.minos.application;

import com.minos.architecture.ArchitectureViolation;

import java.util.List;
import java.util.Objects;

/**
 * Facts about a project side by side: what its module graph breaks, where its files change, and whether its index is
 * up to date. Nothing here combines them, grades them or concludes.
 *
 * @param snapshotId the snapshot that the three sections are about
 */
public record ProjectHealthReport(
        String projectId,
        String snapshotId,
        HealthSection<ArchitectureHealth> architecture,
        HealthSection<ActivityHealth> activity,
        HealthSection<FreshnessHealth> freshness
) {
    public ProjectHealthReport {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(snapshotId, "snapshotId");
        Objects.requireNonNull(architecture, "architecture");
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(freshness, "freshness");
    }

    /**
     * What was observed on the module graph. An empty list is an observation, never a proof of conformity.
     *
     * @param forbiddenRulesChecked how many forbidden dependencies the operator gave; 0 when none was checked
     */
    public record ArchitectureHealth(
            List<ArchitectureViolation> cycles,
            int forbiddenRulesChecked,
            List<ArchitectureViolation> forbiddenDependencies,
            int unassignedDependencyCount
    ) {
        public ArchitectureHealth {
            cycles = List.copyOf(cycles);
            forbiddenDependencies = List.copyOf(forbiddenDependencies);
        }
    }

    /**
     * The modules whose files changed the most often in the window, as far as the activity was read.
     *
     * @param moduleCount        all the modules of the project
     * @param changedModuleCount those with a commit in the window among the activity that was read; the list is cut when
     *                           it holds fewer
     * @param changedModuleCountIsLowerBound whether some activity was left out: other modules may have changed, which are
     *                           neither counted nor listed, and the order of those listed is not certain
     * @param modules            most changed first, then by path, {@link ProjectHealthService#MAX_MODULES} at most
     */
    public record ActivityHealth(
            int days,
            boolean historyTruncated,
            boolean filesTruncated,
            int moduleCount,
            int changedModuleCount,
            boolean changedModuleCountIsLowerBound,
            List<ModuleHotspot> modules,
            UnassignedActivity unassigned
    ) {
        public ActivityHealth {
            modules = List.copyOf(modules);
            Objects.requireNonNull(unassigned, "unassigned");
        }
    }

    /** The files that differ from the snapshot of the report, which {@code snapshotId} repeats. */
    public record FreshnessHealth(
            String snapshotId, boolean stale, int addedCount, int modifiedCount, int removedCount) {
        public FreshnessHealth {
            Objects.requireNonNull(snapshotId, "snapshotId");
        }
    }
}
