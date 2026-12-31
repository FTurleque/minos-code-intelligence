package com.minos.storage.postgresql;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.storage.StorageBackend;
import com.minos.storage.StorageBackendConfiguration;
import com.minos.storage.postgresql.support.PostgresConnectionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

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

    /** The extension is there, so that the only right asked of the user is the one to create the schema. */
    @Test
    void aMissingSchemaAsksForTheRightToCreateItWhenTheExtensionExists() throws Exception {
        String database = newDatabaseName();
        String role = newDatabaseName();
        String rolePassword = newDatabaseName();
        createFreshDatabase(database);
        execute("CREATE ROLE " + role + " LOGIN PASSWORD '" + rolePassword + "'");
        try (PostgresConnectionFactory administrator = createFactoryForDatabase(database, "public")) {
            execute(administrator, "CREATE EXTENSION vector");

            openingFailure(configuration(home, database, role, rolePassword),
                    StorageOpenCause.POSTGRES_PRIVILEGE_REFUSED);
        } finally {
            execute("DROP ROLE " + role);
        }
    }

    /** The user may create tables in {@code public}, and yet MINOS works in the configured schema or nowhere. */
    @Test
    void aSchemaTheUserMayNotUseIsAPrivilegeRefusalAndNothingIsCreatedElsewhere() throws Exception {
        String database = newDatabaseName();
        String role = newDatabaseName();
        String rolePassword = newDatabaseName();
        createFreshDatabase(database);
        execute("CREATE ROLE " + role + " LOGIN PASSWORD '" + rolePassword + "'");
        try {
            StorageBackendConfiguration configuration = configuration(home, database, role, rolePassword);
            try (PostgresConnectionFactory administrator = createFactoryForDatabase(database, "public")) {
                execute(administrator, "CREATE EXTENSION vector");
                execute(administrator, "CREATE SCHEMA " + configuration.postgresSchema());
                execute(administrator, "GRANT CREATE ON SCHEMA public TO " + role);
                try {
                    openingFailure(configuration, StorageOpenCause.POSTGRES_PRIVILEGE_REFUSED);

                    assertEquals(List.of(), tablesOf(administrator, "public"));
                } finally {
                    execute(administrator, "DROP OWNED BY " + role + " CASCADE");
                }
            }
        } finally {
            execute("DROP ROLE " + role);
        }
    }

    /** PostgreSQL reads an unquoted name in lower case: such a configuration keeps opening as it always did. */
    @Test
    void aSchemaNameWithCapitalsStillOpens() throws Exception {
        String database = newDatabaseName();
        createFreshDatabase(database);
        StorageBackendConfiguration base = configuration(home, database, null, null);
        StorageBackendConfiguration capitals = new StorageBackendConfiguration(base.backend(), base.home(),
                base.postgresUrl(), base.postgresUser(), base.postgresPassword(), "MinosCapitals");
        for (int opening = 1; opening <= 2; opening++) {
            try (StorageBackend backend = new PostgresStorageBackendProvider().open(capitals)) {
                assertTrue(backend.projectRegistry().listProjects().isEmpty(), "opening " + opening);
            }
        }
    }

    /** An administrator prepares the schema and the extension: the user then needs no right on the database. */
    @Test
    void aUserWhoOwnsAnExistingSchemaNeedsNoRightOnTheDatabase() throws Exception {
        String database = newDatabaseName();
        String role = newDatabaseName();
        String rolePassword = newDatabaseName();
        createFreshDatabase(database);
        execute("CREATE ROLE " + role + " LOGIN PASSWORD '" + rolePassword + "'");
        try {
            StorageBackendConfiguration configuration = configuration(home, database, role, rolePassword);
            try (PostgresConnectionFactory administrator = createFactoryForDatabase(database, "public")) {
                execute(administrator, "CREATE EXTENSION vector");
                execute(administrator, "CREATE SCHEMA " + configuration.postgresSchema() + " AUTHORIZATION " + role);
                try {
                    for (int opening = 1; opening <= 2; opening++) {
                        try (StorageBackend backend = new PostgresStorageBackendProvider().open(configuration)) {
                            assertTrue(backend.projectRegistry().listProjects().isEmpty(), "opening " + opening);
                        }
                    }
                } finally {
                    // A role that still owns objects cannot be dropped, and that refusal would hide the failure above.
                    execute(administrator, "DROP OWNED BY " + role + " CASCADE");
                }
            }
        } finally {
            execute("DROP ROLE " + role);
        }
    }

    private static StorageOpenFailure openingFailure(StorageBackendConfiguration configuration, StorageOpenCause cause) {
        PostgresStorageBackendProvider provider = new PostgresStorageBackendProvider();
        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> provider.open(configuration));
        assertEquals(cause, failure.openCause(), String.valueOf(failure.getCause()));
        return failure;
    }

    private static List<String> tablesOf(PostgresConnectionFactory target, String schema) throws Exception {
        return target.withConnection((Connection connection) -> {
            try (Statement statement = connection.createStatement(); ResultSet tables = statement.executeQuery(
                    "SELECT tablename FROM pg_tables WHERE schemaname = '" + schema + "' ORDER BY tablename")) {
                List<String> names = new ArrayList<>();
                while (tables.next()) names.add(tables.getString(1));
                return names;
            }
        });
    }

    private void execute(String sql) throws Exception {
        execute(connections, sql);
    }

    private static void execute(PostgresConnectionFactory target, String sql) throws Exception {
        target.withConnection((Connection connection) -> {
            try (Statement statement = connection.createStatement()) {
                return statement.execute(sql);
            }
        });
    }
}
