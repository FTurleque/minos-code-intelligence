package com.minos.storage.postgresql.support;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;

import java.sql.SQLException;

/** Classifies a failed opening of the PostgreSQL storage by the SQL states of its exception chain. */
final class PostgresOpenFailures {

    private static final String AUTHORIZATION_CLASS = "28";
    private static final String UNKNOWN_DATABASE = "3D000";
    private static final String INSUFFICIENT_PRIVILEGE = "42501";

    private PostgresOpenFailures() {
    }

    static StorageOpenFailure of(SQLException failure) {
        return new StorageOpenFailure(causeOf(failure), failure);
    }

    /** The order decides when a chain carries several states: a lost connection explains the other ones. */
    private static StorageOpenCause causeOf(SQLException failure) {
        if (PostgresConnectionFactory.isConnectionFailure(failure)) return StorageOpenCause.POSTGRES_UNREACHABLE;
        if (PostgresConnectionFactory.anySqlState(failure, state -> state.startsWith(AUTHORIZATION_CLASS))) {
            return StorageOpenCause.POSTGRES_AUTHENTICATION_REFUSED;
        }
        if (PostgresConnectionFactory.anySqlState(failure, UNKNOWN_DATABASE::equals)) {
            return StorageOpenCause.POSTGRES_DATABASE_NOT_FOUND;
        }
        if (PostgresConnectionFactory.anySqlState(failure, INSUFFICIENT_PRIVILEGE::equals)) {
            return StorageOpenCause.POSTGRES_PRIVILEGE_REFUSED;
        }
        return StorageOpenCause.POSTGRES_OPEN_FAILED;
    }
}
