package com.minos.storage.postgresql;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.storage.StorageBackendConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Provider refusals that need no PostgreSQL server: the configuration is refused before any connection. */
class PostgresStorageBackendProviderTest {
    private static final String PASSWORD = "fixture-value";

    @Test
    void identifiesThePostgresqlBackend() {
        assertEquals("postgresql", new PostgresStorageBackendProvider().id());
    }

    @Test
    void refusesALocalConfiguration(@TempDir Path home) {
        StorageBackendConfiguration local = new StorageBackendConfiguration("local", home, null, null, null, null);
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();

        IOException failure = assertThrows(IOException.class, () -> provider.open(local));

        assertEquals("PostgreSQL configuration required", failure.getMessage());
    }

    @Test
    void refusesAMissingPasswordByItsCodeWithoutTryingAConnection(@TempDir Path home) {
        StorageBackendConfiguration noPassword = new StorageBackendConfiguration("postgresql", home,
                "jdbc:postgresql://127.0.0.1:1/minos", "minos", null, null);
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();

        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> provider.open(noPassword));

        // A connection to this port, where nothing listens, would give POSTGRES_UNREACHABLE.
        assertEquals(StorageOpenCause.POSTGRES_CREDENTIAL_MISSING, failure.openCause());
        assertEquals("missing required PostgreSQL setting: MINOS_POSTGRES_PASSWORD", failure.getCause().getMessage());
    }

    @Test
    void refusesAnExternalHostWithoutVerifiedTlsBeforeSendingCredentials(@TempDir Path home) {
        StorageBackendConfiguration external = new StorageBackendConfiguration("postgresql", home,
                "jdbc:postgresql://db.example.invalid:5432/minos", "minos", PASSWORD, null);
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();

        IOException failure = assertThrows(IOException.class, () -> provider.open(external));

        assertEquals("external PostgreSQL requires sslmode=verify-full", failure.getMessage());
        assertFalse(failure.getMessage().contains(PASSWORD));
    }

    @Test
    void anUnreachableServerFailsOpeningWithoutLeakingTheSecret(@TempDir Path home) {
        // Port 1 of the loopback interface accepts no connection: the schema migration fails, and the provider
        // closes the pool it opened before rethrowing.
        StorageBackendConfiguration unreachable = new StorageBackendConfiguration("postgresql", home,
                "jdbc:postgresql://127.0.0.1:1/minos", "minos", PASSWORD, null);
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();

        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> provider.open(unreachable));

        assertEquals(StorageOpenCause.POSTGRES_UNREACHABLE, failure.openCause());
        assertEquals("unable to initialize MINOS PostgreSQL backend (POSTGRES_UNREACHABLE)", failure.getMessage());
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            String message = String.valueOf(cause.getMessage());
            assertFalse(message.contains(PASSWORD), "the password leaked into " + cause);
        }
    }
}
