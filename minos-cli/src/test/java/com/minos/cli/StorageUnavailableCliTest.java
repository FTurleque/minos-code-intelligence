package com.minos.cli;

import com.minos.application.MinosApplication;
import com.minos.cli.support.CliExitCodes;
import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the command line says when the storage does not open: {@code doctor} renders its report with the code of the
 * cause, every other command keeps the bootstrap failure line and refers to {@code doctor}.
 */
class StorageUnavailableCliTest {

    private static final String HOST = "db.internal.example";
    private static final String USER = "alice_operator";
    private static final String PASSWORD = "fixture-value";
    private static final String UNCODED_MESSAGE = "PostgreSQL schema is newer than this MINOS runtime: 999";

    @TempDir Path home;

    @Test
    void doctorRendersItsTextReportWithTheCodeOfTheCause() {
        Launch launch = launch(unreachable(), "doctor");

        assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit(), launch.error());
        assertTrue(launch.output().endsWith("""
                storage: UNAVAILABLE (POSTGRES_UNREACHABLE)
                providers: NOT_INSPECTED (storage unavailable)
                resumableRuns: NOT_INSPECTED (storage unavailable)
                verdict: ACTION_REQUIRED
                """), launch.output());
        assertEquals("", launch.error());
        assertEquals(1, launch.openings().size(), "a storage that does not open is asked for once");
    }

    @Test
    void doctorRendersItsJsonReportWithTheCodeOfTheCause() {
        Launch launch = launch(unreachable(), "doctor", "--format", "json");

        assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit(), launch.error());
        assertTrue(launch.output().startsWith("{\"minosHome\":"), launch.output());
        assertTrue(launch.output().contains("\"providers\":[],"), launch.output());
        assertTrue(launch.output().endsWith("\"storage\":{\"state\":\"UNAVAILABLE\",\"cause\":\"POSTGRES_UNREACHABLE\"},"
                + "\"notInspected\":[\"providers\",\"resumableRuns\"],\"ready\":false}\n"), launch.output());
        assertEquals("", launch.error());
    }

    @Test
    void doctorRendersTheSectionsOfTheHostAsWithAnOpenStorage() {
        List<String> open = hostLines(launch(MinosApplication::open, "doctor").output());
        List<String> unavailable = hostLines(launch(unreachable(), "doctor").output());

        assertTrue(open.stream().anyMatch(line -> line.startsWith("command[java]: ")), open.toString());
        assertTrue(open.stream().anyMatch(line -> line.startsWith("workerSandbox[remoteIndexing]: ")), open.toString());
        assertEquals(open, unavailable);
    }

    @Test
    void doctorSaysThatAnOpenStorageIsAvailable() {
        Launch json = launch(MinosApplication::open, "doctor", "--format", "json");
        Launch text = launch(MinosApplication::open, "doctor");

        assertTrue(json.output().contains("\"storage\":{\"state\":\"AVAILABLE\"}"), json.output() + json.error());
        assertFalse(json.output().contains("notInspected"), json.output());
        assertFalse(json.output().contains("\"providers\":[]"), json.output());
        assertTrue(text.output().contains("\nstorage: AVAILABLE\nverdict: "), text.output() + text.error());
        assertFalse(text.output().contains("NOT_INSPECTED"), text.output());
    }

    @Test
    void doctorPublishesNothingOfTheCause() {
        StorageOpenFailure failure = failure(StorageOpenCause.POSTGRES_AUTHENTICATION_REFUSED);
        assertTrue(failure.getCause().getMessage().contains(HOST) && failure.getCause().getMessage().contains(USER)
                && failure.getCause().getMessage().contains(PASSWORD), "the cause carries what must not be published");

        for (String format : List.of("text", "json")) {
            Launch launch = launch(refusing(failure), "doctor", "--format", format);
            String published = launch.output() + launch.error();

            assertTrue(published.contains("POSTGRES_AUTHENTICATION_REFUSED"), published);
            for (String secret : List.of(HOST, USER, PASSWORD, "jdbc:")) {
                assertFalse(published.contains(secret), secret + " leaked into " + published);
            }
        }
        String added = launch(refusing(failure), "doctor").output().lines()
                .filter(line -> line.startsWith("storage: ") || line.contains("NOT_INSPECTED"))
                .reduce("", (left, right) -> left + right + "\n");
        assertEquals(3, added.lines().count(), added);
        assertFalse(added.contains("/") || added.contains("\\"), "no path in the storage lines: " + added);
    }

    @Test
    void doctorKeepsThePublicMessageOfAFailureWithoutACode() {
        Launch text = launch(refusing(new IOException(UNCODED_MESSAGE)), "doctor");
        Launch json = launch(refusing(new IOException(UNCODED_MESSAGE)), "doctor", "--format", "json");

        assertEquals(CliExitCodes.EXECUTION_ERROR, text.exit());
        assertTrue(text.output().contains("\nstorage: UNAVAILABLE (STORAGE_OPEN_FAILED)\n"), text.output());
        assertTrue(json.output().contains("\"storage\":{\"state\":\"UNAVAILABLE\",\"cause\":\"STORAGE_OPEN_FAILED\"}"),
                json.output());
        assertEquals("warning: storage could not be opened: " + UNCODED_MESSAGE + "\n", text.error());
        assertEquals(text.error(), json.error());
    }

    @Test
    void doctorRedactsASensitiveMessageOfAFailureWithoutACode() {
        Launch launch = launch(refusing(new IOException("cannot open " + home.resolve("config"))), "doctor");

        assertEquals("warning: storage could not be opened: IOException\n", launch.error());
    }

    @Test
    void anotherCommandNamesTheCauseAndRefersToDoctor() {
        Launch launch = launch(unreachable(), "project", "list");

        assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit());
        assertEquals("error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend "
                + "(POSTGRES_UNREACHABLE); run `minos doctor`", launch.error().strip());
        assertEquals("", launch.output());
    }

    @Test
    void anotherCommandNamesAnUnavailablePassword() {
        for (StorageOpenCause cause : List.of(
                StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE, StorageOpenCause.POSTGRES_CREDENTIAL_MISSING)) {
            Launch launch = launch(refusing(failure(cause)), "project", "list");

            assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit());
            assertEquals("error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend "
                    + "(" + cause + "); run `minos doctor`", launch.error().strip());
            assertEquals("", launch.output());
        }
    }

    @Test
    void anotherCommandKeepsThePublicMessageOfAFailureWithoutACode() {
        for (Exception failure : List.of(new IOException(UNCODED_MESSAGE), new IllegalArgumentException(UNCODED_MESSAGE))) {
            Launch launch = launch(refusing(failure), "project", "list");

            assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit());
            assertEquals("error: MINOS bootstrap failed: " + UNCODED_MESSAGE + "; run `minos doctor`",
                    launch.error().strip());
            assertEquals("", launch.output());
        }
    }

    @Test
    void aRouteThatOpensTheStorageItselfRefersToDoctorToo() {
        // The explorer and the MCP server open the storage behind their own route, not through LazyApplication.
        Launch launch = launch(MinosApplication::open, (application, arguments, output, error) -> {
            throw failure(StorageOpenCause.POSTGRES_DATABASE_NOT_FOUND);
        }, "project", "list");

        assertEquals("error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend "
                + "(POSTGRES_DATABASE_NOT_FOUND); run `minos doctor`", launch.error().strip());
    }

    @Test
    void helpAndAUsageErrorDoNotOpenTheStorage() {
        Launch help = launch(unreachable(), "project", "list", "--help");
        Launch usage = launch(unreachable(), "project", "list", "--inconnu");

        assertEquals(CliExitCodes.SUCCESS, help.exit(), help.error());
        assertTrue(help.output().contains("Usage: minos project list"), help.output());
        assertEquals(CliExitCodes.USAGE_ERROR, usage.exit(), usage.error());
        assertFalse(usage.error().contains("MINOS bootstrap failed"), usage.error());
        assertEquals(List.of(), help.openings());
        assertEquals(List.of(), usage.openings());
    }

    private static List<String> hostLines(String report) {
        return report.lines().filter(line -> line.startsWith("command[") || line.startsWith("workerSandbox[")).toList();
    }

    private static MinosLauncher.ApplicationOpener unreachable() {
        return refusing(failure(StorageOpenCause.POSTGRES_UNREACHABLE));
    }

    private static StorageOpenFailure failure(StorageOpenCause cause) {
        return new StorageOpenFailure(cause, new IOException(
                "jdbc:postgresql://" + HOST + ":5432/minos refused " + USER + " with " + PASSWORD));
    }

    private static MinosLauncher.ApplicationOpener refusing(Exception failure) {
        return resolved -> {
            if (failure instanceof IOException io) throw io;
            throw (RuntimeException) failure;
        };
    }

    private Launch launch(MinosLauncher.ApplicationOpener opener, String... arguments) {
        return launch(opener, MinosLauncher::run, arguments);
    }

    private Launch launch(MinosLauncher.ApplicationOpener opener, MinosLauncher.CommandRunner runner,
                          String... arguments) {
        List<Path> openings = new ArrayList<>();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        int exit;
        try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
             PrintStream err = new PrintStream(error, true, StandardCharsets.UTF_8)) {
            exit = MinosLauncher.launch(arguments,
                    Map.of(MinosLauncher.HOME_ENVIRONMENT_VARIABLE, home.toString()), new Properties(), out, err,
                    resolved -> {
                        openings.add(resolved);
                        return opener.open(resolved);
                    }, runner);
        }
        return new Launch(exit, output.toString(StandardCharsets.UTF_8), error.toString(StandardCharsets.UTF_8), openings);
    }

    private record Launch(int exit, String output, String error, List<Path> openings) { }
}
