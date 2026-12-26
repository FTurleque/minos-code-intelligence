package com.minos.application;

import com.minos.domain.git.ActivityQuery;

import java.util.List;
import java.util.Objects;

/**
 * The activity and the centrality of the modules of a project. The {@code commitTouches} of the modules and of
 * {@code unassigned} add up to those of the activity report: when that report is truncated, every count is a lower bound.
 *
 * @param modules most changed first, then by path; this order is not a ranking of importance
 */
public record ProjectHotspotReport(
        String projectId,
        String snapshotId,
        ActivityQuery query,
        boolean historyTruncated,
        boolean filesTruncated,
        List<ModuleHotspot> modules,
        UnassignedActivity unassigned,
        List<String> limitations
) {
    public ProjectHotspotReport {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(snapshotId, "snapshotId");
        Objects.requireNonNull(query, "query");
        modules = List.copyOf(modules);
        Objects.requireNonNull(unassigned, "unassigned");
        limitations = List.copyOf(limitations);
    }
}
