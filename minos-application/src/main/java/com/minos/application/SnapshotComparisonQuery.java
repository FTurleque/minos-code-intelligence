package com.minos.application;

import java.io.IOException;
import java.util.Optional;

/** Transport-neutral use case: what differs between a retained snapshot of a project and its active one. */
@FunctionalInterface
public interface SnapshotComparisonQuery {

    int DEFAULT_LIMIT = 100;
    /** Most entries one list of the report holds. */
    int MAX_LIMIT = 1_000;

    /**
     * @param from  identifier of a retained snapshot other than the active one, or empty for the most recent of them
     * @param limit most entries of each list, from 1 to {@link #MAX_LIMIT}; the counts are never cut
     * @throws com.minos.diagnostics.UsageException when that snapshot cannot be compared; the message names the
     *                                              retained ones
     * @throws IOException                          when the registry or one of the two snapshots cannot be read
     */
    SnapshotComparison compare(String project, Optional<String> from, int limit) throws IOException;
}
