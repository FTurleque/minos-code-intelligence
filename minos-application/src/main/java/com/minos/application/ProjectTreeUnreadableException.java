package com.minos.application;

import java.io.IOException;

/**
 * The files of a project could not all be read. It tells a failure of the tree from one of the storage, which is
 * MINOS's own.
 */
final class ProjectTreeUnreadableException extends IOException {

    private static final long serialVersionUID = 1L;

    private final IOException failure;

    /** Keeps the message of {@code failure}. */
    ProjectTreeUnreadableException(IOException failure) {
        super(failure.getMessage(), failure);
        this.failure = failure;
    }

    /** What the read of the tree threw. */
    IOException failure() {
        return failure;
    }
}
