package com.minos.application;

import com.minos.domain.git.ActivityQuery;

/** Transport-neutral use case: the Git activity of each module of a project, next to its centrality. */
@FunctionalInterface
public interface ProjectHotspotQuery {

    /**
     * The addresses of the authors are never read, whatever the query asks for. The failures of the two reads are
     * propagated unchanged, for the reason given by {@link ProjectGitQuery}.
     */
    ProjectHotspotReport analyzeHotspots(String projectIdentifier, ActivityQuery query) throws Exception; // NOSONAR java:S112, as ProjectGitQuery
}
