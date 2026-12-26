package com.minos.application;

import com.minos.domain.InformationNature;

import java.time.Instant;
import java.util.Objects;

/**
 * One module with two signals side by side: how often its files changed, a Git fact, and how much the other modules
 * depend on it, a derivation. Nothing here combines them.
 *
 * @param commitTouches number of pairs of a commit of the window and a file of the module that it changed
 * @param lastChangedAt {@code null} when no file of the module changed in the window
 */
public record ModuleHotspot(
        String module,
        String relativePath,
        int commitTouches,
        int changedFileCount,
        Instant lastChangedAt,
        int incomingModuleCount,
        int outgoingModuleCount,
        int incomingDependencyCount,
        InformationNature activityNature,
        InformationNature centralityNature
) {
    public ModuleHotspot {
        Objects.requireNonNull(module, "module");
        Objects.requireNonNull(relativePath, "relativePath");
        Objects.requireNonNull(activityNature, "activityNature");
        Objects.requireNonNull(centralityNature, "centralityNature");
    }
}
