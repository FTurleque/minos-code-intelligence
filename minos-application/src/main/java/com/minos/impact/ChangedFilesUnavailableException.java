package com.minos.impact;

import java.util.Objects;

/** The files changed since the index cannot be determined: the caller has to name them. */
public final class ChangedFilesUnavailableException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    private final String reason;

    /** @param reason constant that names what is missing, without a path nor a cause */
    public ChangedFilesUnavailableException(String reason) {
        super("the files changed since the index cannot be determined: " + Objects.requireNonNull(reason, "reason"));
        this.reason = reason;
    }

    public String reason() {
        return reason;
    }
}
