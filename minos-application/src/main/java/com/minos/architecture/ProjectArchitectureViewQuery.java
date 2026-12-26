package com.minos.architecture;

import java.io.IOException;

/** Reads the architecture view of a registered project together with its root, in one load of its active snapshot. */
@FunctionalInterface
public interface ProjectArchitectureViewQuery {

    ArchitectureProjectView getArchitectureProjectView(String projectIdentifier) throws IOException;
}
