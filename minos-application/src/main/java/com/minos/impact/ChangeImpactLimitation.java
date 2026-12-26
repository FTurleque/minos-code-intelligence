package com.minos.impact;

/** Limits of the impact of changed files, on top of those of the impact of a symbol. */
public enum ChangeImpactLimitation {
    /** The snapshot does not tell which declarations the changed lines belong to: the whole file is the change. */
    ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED,
    /** More files changed since the index than one analysis takes. */
    MAX_CHANGED_FILES_REACHED,
    MAX_ROOT_SYMBOLS_REACHED,
    MAX_RELATED_TESTS_REACHED
}
