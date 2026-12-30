package com.minos.application;

import com.minos.store.RetainedSnapshot;

import java.util.List;
import java.util.Objects;

/**
 * What differs between two snapshots of a project, and what this comparison cannot tell.
 *
 * @param comparedSymbolCount     symbols of the project compared, both snapshots together; zero means that nothing was
 *                                compared, never that nothing changed
 * @param ambiguousKeyCount       keys carried by a different number of symbols in the two snapshots: they are in no list
 * @param uncomparableSymbolCount symbols without a qualified name, both snapshots together
 * @param truncated               whether a list was cut; a count never is
 */
public record SnapshotComparison(
        String projectId,
        RetainedSnapshot from,
        RetainedSnapshot to,
        int comparedSymbolCount,
        SymbolDifferences added,
        SymbolDifferences removed,
        SymbolDifferences moved,
        SymbolDifferences signatureChanged,
        int ambiguousKeyCount,
        int uncomparableSymbolCount,
        FileDifferences files,
        boolean truncated,
        List<String> limitations
) {
    /** A changed body, or a changed line, leaves the keys of the symbols as they were. */
    static final String SYMBOL_BODIES_NOT_COMPARED = "SYMBOL_BODIES_NOT_COMPARED";
    static final String RELATIONSHIPS_NOT_COMPARED = "RELATIONSHIPS_NOT_COMPARED";
    static final String SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED = "SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED";
    static final String AMBIGUOUS_KEYS_NOT_PAIRED = "AMBIGUOUS_KEYS_NOT_PAIRED";
    /** Another indexer, or another version of it, may name the same code differently. */
    static final String INDEXER_DIFFERS = "INDEXER_DIFFERS";
    static final String FILE_FINGERPRINT_UNAVAILABLE = "FILE_FINGERPRINT_UNAVAILABLE";

    public SnapshotComparison {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(added, "added");
        Objects.requireNonNull(removed, "removed");
        Objects.requireNonNull(moved, "moved");
        Objects.requireNonNull(signatureChanged, "signatureChanged");
        Objects.requireNonNull(files, "files");
        limitations = List.copyOf(limitations);
    }
}
