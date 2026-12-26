package com.minos.app;

import com.minos.cli.MinosCliRunner;
import com.minos.cli.support.CliExitCodes;
import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The assembled product on a {@code MINOS_HOME} whose PostgreSQL is on a loopback port where nothing listens. */
class PostgresUnavailableDoctorTest {

    private static final String PASSWORD = "fixture-value";
    private static final String USER = "alice_operator";

    @TempDir Path home;

    @BeforeEach
    void configureAnUnreachableServer() throws Exception {
        Files.createDirectories(home.resolve("config"));
        Files.writeString(home.resolve("config/minos.properties"), """
                minos.storage.backend=postgresql
                minos.postgres.url=jdbc:postgresql://127.0.0.1:1/minos
                minos.postgres.user=%s
                minos.postgres.password=%s
                """.formatted(USER, PASSWORD));
    }

    @Test
    void doctorNamesTheCauseInBothFormatsAndPublishesNoConnectionSetting() throws Exception {
        for (String format : List.of("text", "json")) {
            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();

            int exit = MinosCliRunner.run(home, new String[]{"doctor", "--format", format}, output, error);

            assertEquals(CliExitCodes.EXECUTION_ERROR, exit, error.toString());
            assertTrue(output.toString().contains("json".equals(format)
                    ? "\"storage\":{\"state\":\"UNAVAILABLE\",\"cause\":\"POSTGRES_UNREACHABLE\"}"
                    : "\nstorage: UNAVAILABLE (POSTGRES_UNREACHABLE)\n"), output.toString());
            assertEquals("", error.toString());
            for (String setting : List.of("127.0.0.1", USER, PASSWORD, "jdbc:")) {
                assertFalse(output.toString().contains(setting), setting + " leaked into " + output);
            }
        }
    }

    @Test
    void anotherCommandFailsWithTheClassifiedCause() {
        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> MinosCliRunner.run(
                home, new String[]{"project", "list"}, new StringBuilder(), new StringBuilder()));

        assertEquals(StorageOpenCause.POSTGRES_UNREACHABLE, failure.openCause());
        assertTrue(failure.getCause().getMessage().contains("127.0.0.1"), "the driver names the server in the cause only");
    }
}
