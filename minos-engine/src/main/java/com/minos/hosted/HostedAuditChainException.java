package com.minos.hosted;

/**
 * The structure of an audit chain is not the one its writer left: an event is missing, moved, foreign or unlinked, or
 * the sequence anchor does not match. It tells an altered chain apart from any other invalid field of a tenant state.
 */
public final class HostedAuditChainException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    HostedAuditChainException(String message) {
        super(message);
    }
}
