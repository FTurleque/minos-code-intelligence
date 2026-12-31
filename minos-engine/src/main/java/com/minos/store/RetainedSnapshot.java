package com.minos.store;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import static com.minos.domain.Preconditions.requireText;

/**
 * A snapshot of a project that a store still keeps: the active one, or a historical one that retention has not
 * deleted yet.
 *
 * @param publishedAt when the store dates its publication, empty when the store does not know it
 */
public record RetainedSnapshot(String snapshotId, Optional<Instant> publishedAt, boolean active) {
    public RetainedSnapshot {
        requireText(snapshotId, "snapshotId");
        Objects.requireNonNull(publishedAt, "publishedAt");
    }
}
