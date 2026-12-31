package com.minos.diagnostics;

import java.io.IOException;
import java.util.Objects;

/**
 * The PostgreSQL storage could not be opened, for a classified {@link StorageOpenCause}.
 *
 * <p>Its message is public and built from the code alone: the message of the server, which may name the user, the
 * database or the host, stays in the chained cause. It is an {@link IOException}: the signature of the storage
 * opening does not change.</p>
 */
public final class StorageOpenFailure extends IOException {

    /** First words of every message of this failure; the code follows between parentheses. */
    public static final String MESSAGE_PREFIX = "unable to initialize MINOS PostgreSQL backend";

    private static final long serialVersionUID = 1L;

    private final StorageOpenCause openCause;

    /** {@code failure} is kept for the private journal only; nothing of it enters the message. */
    public StorageOpenFailure(StorageOpenCause openCause, Throwable failure) {
        super(MESSAGE_PREFIX + " (" + Objects.requireNonNull(openCause, "openCause") + ")", failure);
        this.openCause = openCause;
    }

    /** The class of the cause, safe to publish. */
    public StorageOpenCause openCause() {
        return openCause;
    }

    /**
     * Whether a configured value is wrong in itself, whatever the state of the host: the failure was built on an
     * {@link IllegalArgumentException}. A caller that tells invalid requests from I/O failures reads it.
     */
    public boolean isInvalidSetting() {
        return getCause() instanceof IllegalArgumentException;
    }
}
