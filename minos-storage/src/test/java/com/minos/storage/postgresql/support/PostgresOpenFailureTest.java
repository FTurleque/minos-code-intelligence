package com.minos.storage.postgresql.support;

import com.minos.storage.StorageBackendConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The cause code of an opening failure, for SQL states a connection attempt reports; no server is needed. */
class PostgresOpenFailureTest {

    private static final String USER = "alice_operator";
    private static final String HOST = "db.internal.example";

    @TempDir Path home;

    @Test
    void everyListedStateHasItsOwnCode() throws Exception {
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("08001", "POSTGRES_UNREACHABLE");
        expected.put("08006", "POSTGRES_UNREACHABLE");
        expected.put("28000", "POSTGRES_AUTHENTICATION_REFUSED");
        expected.put("28P01", "POSTGRES_AUTHENTICATION_REFUSED");
        expected.put("3D000", "POSTGRES_DATABASE_NOT_FOUND");
        expected.put("42501", "POSTGRES_PRIVILEGE_REFUSED");

        for (Map.Entry<String, String> entry : expected.entrySet()) {
            assertCode(entry.getValue(), new SQLException("refused", entry.getKey()));
        }
    }

    @Test
    void anyOtherStateHasTheGeneralCode() throws Exception {
        for (String state : List.of("0A000", "42P01")) {
            assertCode("POSTGRES_OPEN_FAILED", new SQLException("refused", state));
        }
        assertCode("POSTGRES_OPEN_FAILED", new SQLException("refused"));
    }

    @Test
    void theStateOfAFollowingExceptionIsRead() throws Exception {
        SQLException failure = new SQLException("batch failed");
        failure.setNextException(new SQLException("refused", "28P01"));

        assertCode("POSTGRES_AUTHENTICATION_REFUSED", failure);
    }

    @Test
    void anUnreachableServerPrevailsOverTheOtherStatesOfTheChain() throws Exception {
        SQLException failure = new SQLException("refused", "42501");
        failure.setNextException(new SQLException("connection lost", "08006"));

        assertCode("POSTGRES_UNREACHABLE", failure);
    }

    @Test
    void theMessageOfTheServerStaysInTheCause() throws Exception {
        SQLException server = new SQLException(
                "password authentication failed for user \"" + USER + "\" at " + HOST + ":5432", "28P01");

        IOException failure = openingFailure(server);

        assertEquals("unable to initialize MINOS PostgreSQL backend (POSTGRES_AUTHENTICATION_REFUSED)",
                failure.getMessage());
        assertFalse(failure.getMessage().contains(USER) || failure.getMessage().contains(HOST), failure.getMessage());
        assertSame(server, failure.getCause(), "the private journal still receives the original failure");
        assertTrue(failure.getCause().getMessage().contains(USER) && failure.getCause().getMessage().contains(HOST));
    }

    private void assertCode(String code, SQLException failure) throws IOException {
        assertEquals("unable to initialize MINOS PostgreSQL backend (" + code + ")",
                openingFailure(failure).getMessage(), "state " + failure.getSQLState());
    }

    /** What opening the storage reports when the connection attempt fails with {@code failure}. */
    private IOException openingFailure(SQLException failure) throws IOException {
        StorageBackendConfiguration configuration = new StorageBackendConfiguration("postgresql", home,
                "jdbc:postgresql://127.0.0.1:5432/minos", USER, "fixture-value", null);
        try (PostgresConnectionFactory connections = new PostgresConnectionFactory(configuration, 1,
                Duration.ofSeconds(1), 1, 1, (url, properties) -> {
                    throw failure;
                }, System::nanoTime)) {
            return assertThrows(IOException.class, () -> new PostgresSchemaMigrator(connections).migrate());
        }
    }
}
