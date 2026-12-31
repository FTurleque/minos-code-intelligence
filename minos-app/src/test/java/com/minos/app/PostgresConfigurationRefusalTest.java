package com.minos.app;

import com.minos.cli.MinosCliRunner;
import com.minos.cli.support.CliExitCodes;
import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The assembled product on a {@code MINOS_HOME} whose PostgreSQL settings are refused before any connection: every
 * refusal says what to correct, and none is reduced to the class of its exception by the public message policy.
 */
class PostgresConfigurationRefusalTest {

    private static final String LOOPBACK_URL = "jdbc:postgresql://127.0.0.1:1/minos";
    private static final String EXTERNAL_HOST = "db.internal.example";
    private static final String PASSWORD = "fixture-value";
    private static final String PASSWORD_LINE = "minos.postgres.password=" + PASSWORD;
    private static final String ABSENT_FILE = "absent-fixture";
    private static final String ABSENT_FILE_LINE = "minos.postgres.passwordFile=mounted/" + ABSENT_FILE;

    @TempDir Path home;

    @Test
    void doctorNamesAnAbsentPasswordFileInBothFormatsWithoutItsPath() throws Exception {
        configure(LOOPBACK_URL, ABSENT_FILE_LINE);

        for (String format : List.of("text", "json")) {
            Run run = doctor(format);

            assertEquals(CliExitCodes.EXECUTION_ERROR, run.exit());
            assertTrue(run.output().contains("json".equals(format)
                    ? "\"storage\":{\"state\":\"UNAVAILABLE\",\"cause\":\"POSTGRES_CREDENTIAL_FILE_UNAVAILABLE\"}"
                    : "\nstorage: UNAVAILABLE (POSTGRES_CREDENTIAL_FILE_UNAVAILABLE)\n"), run.output() + run.error());
            assertTrue(run.output().contains("json".equals(format)
                    ? "\"ready\":false" : "\nverdict: ACTION_REQUIRED\n"), run.output());
            assertEquals("", run.error());
            assertPublishesNone(run, "IOException", ABSENT_FILE, "mounted", LOOPBACK_URL);
        }
    }

    @Test
    void anotherCommandFailsWithTheCodeOfTheUnavailablePassword() throws Exception {
        configure(LOOPBACK_URL, ABSENT_FILE_LINE);
        assertEquals(StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE, projectListFailure().openCause());

        configure(LOOPBACK_URL, "");
        assertEquals(StorageOpenCause.POSTGRES_CREDENTIAL_MISSING, projectListFailure().openCause());
    }

    @Test
    void doctorNamesTheSettingWhoseUrlLacksTheExpectedPrefix() throws Exception {
        configure("postgresql://" + EXTERNAL_HOST + "/minos", PASSWORD_LINE);

        Run run = doctor("text");

        assertRefusal("MINOS_POSTGRES_URL must start with the JDBC prefix of PostgreSQL", run);
        assertPublishesNone(run, EXTERNAL_HOST, "postgresql://", PASSWORD);
    }

    @Test
    void doctorNamesTheTlsRuleAnExternalServerBreaks() throws Exception {
        configure("jdbc:postgresql://" + EXTERNAL_HOST + "/minos", PASSWORD_LINE);

        Run run = doctor("text");

        assertRefusal("external PostgreSQL requires sslmode=verify-full", run);
        assertPublishesNone(run, EXTERNAL_HOST, "jdbc:", PASSWORD);
    }

    @Test
    void doctorWithholdsOnlyTheNameOfAParameterThatLooksLikeASecret() throws Exception {
        configure(LOOPBACK_URL + "?password=" + PASSWORD, PASSWORD_LINE);
        Run sensitive = doctor("text");
        configure(LOOPBACK_URL + "?inconnu=" + PASSWORD, PASSWORD_LINE);
        Run ordinary = doctor("text");

        assertRefusal("MINOS_POSTGRES_URL contains unsupported parameter: (name withheld)", sensitive);
        assertPublishesNone(sensitive, "password", PASSWORD, "jdbc:");
        assertRefusal("MINOS_POSTGRES_URL contains unsupported parameter: inconnu", ordinary);
        assertPublishesNone(ordinary, PASSWORD, "jdbc:");
    }

    private void configure(String url, String passwordLine) throws Exception {
        Files.createDirectories(home.resolve("config"));
        Files.writeString(home.resolve("config/minos.properties"), """
                minos.storage.backend=postgresql
                minos.postgres.url=%s
                minos.postgres.user=alice_operator
                %s
                """.formatted(url, passwordLine));
    }

    private Run doctor(String format) throws Exception {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = MinosCliRunner.run(home, new String[]{"doctor", "--format", format}, output, error);
        return new Run(exit, output.toString(), error.toString());
    }

    private StorageOpenFailure projectListFailure() {
        StringBuilder output = new StringBuilder();
        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> MinosCliRunner.run(
                home, new String[]{"project", "list"}, output, new StringBuilder()));
        assertEquals("", output.toString());
        return failure;
    }

    private static void assertRefusal(String message, Run run) {
        assertEquals(CliExitCodes.EXECUTION_ERROR, run.exit());
        assertEquals("warning: storage could not be opened: " + message + "\n", run.error());
        assertTrue(run.output().contains("\nstorage: UNAVAILABLE (STORAGE_OPEN_FAILED)\n"), run.output());
    }

    private static void assertPublishesNone(Run run, String... values) {
        for (String value : values) {
            assertFalse((run.output() + run.error()).contains(value), value + " leaked into " + run);
        }
    }

    private record Run(int exit, String output, String error) { }
}
