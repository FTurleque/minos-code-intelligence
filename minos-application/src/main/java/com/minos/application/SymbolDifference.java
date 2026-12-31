package com.minos.application;

import com.minos.domain.SymbolKind;

import java.util.Objects;

/**
 * One symbol that differs, as the active snapshot describes it, or as the former one does when it was removed.
 *
 * @param signature null when the indexer gives none
 * @param file      relative to the root of the project; null when the indexer gives none
 * @param previous  what the symbol was before, null when it was added or removed
 */
public record SymbolDifference(
        SymbolKind kind,
        String qualifiedName,
        String signature,
        String file,
        Previous previous
) {
    public SymbolDifference {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(qualifiedName, "qualifiedName");
    }

    /** The one thing that changed; each value is null when the former snapshot gives none. */
    public sealed interface Previous {
        record File(String path) implements Previous { }

        record Signature(String value) implements Previous { }
    }
}
