package com.minos.architecture;

import java.nio.file.Path;
import java.util.Objects;

/**
 * The architecture view of a registered project, with what a caller needs to relate files to its modules.
 *
 * @param projectRoot    root that the relative paths of the modules start from; never rendered
 * @param recordsModules false when no symbol of the active snapshot records a module, as the module filter reads it: the
 *                       modules of {@code architecture} then come from the disk alone
 */
public record ArchitectureProjectView(
        Path projectRoot, boolean recordsModules, ArchitectureIntelligenceView architecture) {

    public ArchitectureProjectView {
        Objects.requireNonNull(projectRoot, "projectRoot");
        Objects.requireNonNull(architecture, "architecture");
    }
}
