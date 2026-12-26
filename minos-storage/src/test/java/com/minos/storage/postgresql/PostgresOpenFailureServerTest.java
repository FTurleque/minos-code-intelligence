package com.minos.storage.postgresql;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.storage.StorageBackendConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The cause codes for the refusals of a real server; skipped, and counted as such, where none is provided. */
class PostgresOpenFailureServerTest extends PostgresTestSupport {

    @TempDir Path home;

    @Test
    void aRefusedPasswordIsAnAuthenticationRefusal() {
        String wrongPassword = "wrong-" + newDatabaseName();
        StorageBackendConfiguration configuration = configuration(home, null, null, wrongPassword);

        StorageOpenFailure failure = openingFailure(configuration, StorageOpenCause.POSTGRES_AUTHENTICATION_REFUSED);

        assertTrue(failure.getCause().getMessage().contains(configuration.postgresUser()),
                "the server names the user in its own message, so its absence below is meaningful");
        assertFalse(failure.getMessage().contains("\"" + configuration.postgresUser() + "\""), failure.getMessage());
        assertFalse(failure.getMessage().contains(wrongPassword), failure.getMessage());
    }

    @Test
    void anAbsentDatabaseIsNamedByItsCode() {
        String absent = newDatabaseName();

        StorageOpenFailure failure = openingFailure(
                configuration(home, absent, null, null), StorageOpenCause.POSTGRES_DATABASE_NOT_FOUND);

        assertTrue(failure.getCause().getMessage().contains(absent), "the server names the database");
        assertFalse(failure.getMessage().contains(absent), failure.getMessage());
    }

    @Test
    void aUserWithoutTheRightToCreateTheSchemaIsAPrivilegeRefusal() throws Exception {
        String database = newDatabaseName();
        String role = newDatabaseName();
        String rolePassword = newDatabaseName();
        createFreshDatabase(database);
        execute("CREATE ROLE " + role + " LOGIN PASSWORD '" + rolePassword + "'");
        try {
            openingFailure(configuration(home, database, role, rolePassword),
                    StorageOpenCause.POSTGRES_PRIVILEGE_REFUSED);
        } finally {
            // The role is global to the server: it must not outlive this test.
            execute("DROP ROLE " + role);
        }
    }

    private static StorageOpenFailure openingFailure(StorageBackendConfiguration configuration, StorageOpenCause cause) {
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();
        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> provider.open(configuration));
        assertEquals(cause, failure.openCause(), String.valueOf(failure.getCause()));
        return failure;
    }

    private void execute(String sql) throws Exception {
        connections.withConnection((Connection connection) -> {
            try (Statement statement = connection.createStatement()) {
                return statement.execute(sql);
            }
        });
    }
}
