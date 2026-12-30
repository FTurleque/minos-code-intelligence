package com.minos.domain.git;

import java.io.IOException;

/**
 * A Git repository whose object format is not SHA-1: nothing of it is read. The Git library opens such a repository and
 * returns truncated identifiers without an error, so no partial result can be trusted.
 *
 * <p>The message is one of two fixed texts. It never repeats the value the repository declares, which is untrusted, and
 * it names no path, account or object: every surface may show it as it is.</p>
 */
public final class UnsupportedObjectFormatException extends IOException {

    private static final long serialVersionUID = 1L;

    private UnsupportedObjectFormatException(String fixedMessage) {
        super(fixedMessage);
    }

    /** The repository declares the SHA-256 object format. */
    public static UnsupportedObjectFormatException sha256() {
        return new UnsupportedObjectFormatException(
                "The Git repository uses the SHA-256 object format; only SHA-1 repositories are read");
    }

    /** The repository declares a format that is neither SHA-1 nor SHA-256, or a declaration without a value. */
    public static UnsupportedObjectFormatException unknown() {
        return new UnsupportedObjectFormatException(
                "The Git repository declares an unknown object format; only SHA-1 repositories are read");
    }
}
