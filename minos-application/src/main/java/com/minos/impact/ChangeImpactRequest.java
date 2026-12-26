package com.minos.impact;

import com.minos.diagnostics.UsageException;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Bounded parameters of the impact of a set of changed files.
 *
 * @param files      project-relative paths as the snapshot spells them, or empty for the files changed since the index
 * @param maxDepth   deepest path followed, from 1 to 32
 * @param maxResults most impacted symbols, and most related tests, from 1 to 10000
 */
public record ChangeImpactRequest(Optional<List<String>> files, int maxDepth, int maxResults) {

    /** Most files one request names. */
    public static final int MAX_FILES = 500;
    public static final int DEFAULT_MAX_DEPTH = 4;
    public static final int DEFAULT_MAX_RESULTS = 200;

    public ChangeImpactRequest {
        Objects.requireNonNull(files, "files");
        if (files.isPresent()) {
            List<String> given = files.get();
            if (given.isEmpty()) throw new UsageException("at least one file is required");
            if (given.size() > MAX_FILES) {
                throw new UsageException("at most " + MAX_FILES + " files can be analyzed at once");
            }
            if (given.stream().anyMatch(file -> file == null || file.isBlank())) {
                throw new UsageException("a file must not be blank");
            }
            files = Optional.of(List.copyOf(given));
        }
        if (maxDepth < 1 || maxDepth > 32) throw new UsageException("maxDepth must be between 1 and 32");
        if (maxResults < 1 || maxResults > 10_000) {
            throw new UsageException("maxResults must be between 1 and 10000");
        }
    }

    public static ChangeImpactRequest ofFiles(List<String> files, int maxDepth, int maxResults) {
        return new ChangeImpactRequest(Optional.of(files), maxDepth, maxResults);
    }

    public static ChangeImpactRequest changedSinceIndex(int maxDepth, int maxResults) {
        return new ChangeImpactRequest(Optional.empty(), maxDepth, maxResults);
    }
}
