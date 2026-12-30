package com.minos.application;

import java.util.List;
import java.util.Objects;

/**
 * One section of the health report: its facts with their limitations, or the reason why there are none. Never both, and
 * never an empty section by omission.
 *
 * @param <T> the facts of the section
 */
public sealed interface HealthSection<T> {

    /** Why a section has no facts. The names are part of the public output. */
    enum UnavailableReason {
        /** No symbol of the snapshot records a module: there is no module graph to judge. */
        NO_MODULE_IN_SNAPSHOT,
        NOT_A_GIT_REPOSITORY,
        /** The repository was found, and its history could not or must not be read. */
        GIT_ACTIVITY_REFUSED,
        NOT_REQUESTED,
        /** The active snapshot is no longer that of the report. */
        SNAPSHOT_CHANGED,
        /** The four reasons of {@link SnapshotFreshness.UnknownReason}. */
        NO_ACTIVE_SNAPSHOT,
        NO_FINGERPRINT_BASELINE,
        FINGERPRINT_BASELINE_UNREADABLE,
        PROJECT_ROOT_UNAVAILABLE,
        /** A file of the project could not be read, so the comparison would not be complete. */
        PROJECT_TREE_UNREADABLE
    }

    /** The facts, and what they do not see. */
    record Available<T>(T value, List<String> limitations) implements HealthSection<T> {
        public Available {
            Objects.requireNonNull(value, "value");
            limitations = List.copyOf(limitations);
        }
    }

    /** No fact: only the reason. */
    record Unavailable<T>(UnavailableReason reason) implements HealthSection<T> {
        public Unavailable {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
