package com.minos.application;

import com.minos.domain.registry.DegradedEntry;

import java.util.List;
import java.util.Objects;

import static com.minos.domain.Preconditions.requireText;

/**
 * Every run offered for resume (ADR 0039 sec. 6), one per project at most, with the projects whose answer is unknown
 * because their registry entry or run state could not be read. No path is exposed. Returned by
 * {@link ProjectInspectionService#resumableRuns()}.
 */
public record ResumableRunInventory(List<ProjectRun> runs, List<DegradedEntry> unreadable) {

    private static final ResumableRunInventory NONE = new ResumableRunInventory(List.of(), List.of());

    public ResumableRunInventory {
        runs = List.copyOf(Objects.requireNonNull(runs, "runs"));
        unreadable = List.copyOf(Objects.requireNonNull(unreadable, "unreadable"));
    }

    /** Nothing offered and nothing unreadable. */
    public static ResumableRunInventory none() {
        return NONE;
    }

    /** The run one project offers for resume. */
    public record ProjectRun(String projectId, String projectName, ResumableRunStatus run) {
        public ProjectRun {
            requireText(projectId, "projectId");
            requireText(projectName, "projectName");
            Objects.requireNonNull(run, "run");
        }
    }
}
