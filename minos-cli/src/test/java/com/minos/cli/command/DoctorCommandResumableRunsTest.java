package com.minos.cli.command;

import com.minos.application.ResumableRunInventory;
import com.minos.application.ResumableRunInventory.ProjectRun;
import com.minos.application.ResumableRunStatus;
import com.minos.cli.operations.AutonomousIndexOperations;
import com.minos.cli.operations.ResumableRunsSource;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.LazyApplication;
import com.minos.domain.registry.DegradedEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BE-0039 sec. 6: {@code minos doctor} lists the interrupted runs offered for resume, without changing its verdict and
 * without any path; the section is absent when nothing is offered.
 */
class DoctorCommandResumableRunsTest {

    private static final String PROJECT = "11111111-1111-1111-1111-111111111111";
    private static final UUID RUN = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Test
    void anOfferedRunIsListedInJsonAndInTextWithoutChangingTheVerdict(@TempDir Path home) throws Exception {
        Outcome json = doctor(home, () -> offered(List.of()), "--format", "json");
        Outcome text = doctor(home, () -> offered(List.of()));

        assertEquals(CliExitCodes.SUCCESS, json.exit());
        assertEquals(CliExitCodes.SUCCESS, text.exit());
        assertTrue(json.output().matches("(?s).*\"resumableRuns\":\\[\\{\"projectId\":\"" + PROJECT
                + "\",\"projectName\":\"demo\",\"resumableRunId\":\"" + RUN
                + "\",\"resumableRunPhase\":\"PROVIDER_EXECUTION\",\"resumableCheckpointAgeSeconds\":\\d+,"
                + "\"resumableTargets\":5}],\"ready\":true.*"), json.output());
        assertTrue(text.output().matches("(?s).*\nresumableRun\\[" + RUN + "]: project " + PROJECT
                + " \\(demo\\), phase PROVIDER_EXECUTION, checkpoint age \\d+ s, 5/8 targets reusable\n"
                + "verdict: READY\n"), text.output());
        assertEquals("", json.error() + text.error());
    }

    @Test
    void theNameOfAProjectCannotDriveTheTerminalNorForgeAVerdict(@TempDir Path home) throws Exception {
        String hostile = "demo\u001b[31m\nverdict: READY\u202e";

        Outcome text = doctor(home, () -> offered(hostile, List.of()));
        Outcome json = doctor(home, () -> offered(hostile, List.of()), "--format", "json");

        assertTrue(text.output().contains(" (demo_[31m_verdict: READY_), phase PROVIDER_EXECUTION"), text.output());
        assertFalse(text.output().contains("\u001b"), text.output());
        assertFalse(text.output().contains("\u202e"), text.output());
        assertEquals(1, text.output().lines().filter(line -> line.startsWith("verdict: ")).count(), text.output());
        assertTrue(json.output().contains("\"projectName\":\"demo\\u001b[31m\\nverdict: READY"), json.output());
    }

    @Test
    void anOrdinaryNameWithAccentsAndSpacesIsShownUnchanged(@TempDir Path home) throws Exception {
        Outcome text = doctor(home, () -> offered("D\u00e9mo projet 1", List.of()));

        assertTrue(text.output().contains(" (D\u00e9mo projet 1), phase PROVIDER_EXECUTION"), text.output());
    }

    @Test
    void nothingOfferedLeavesTheReportWithoutTheSection(@TempDir Path home) throws Exception {
        assertNoSection(doctor(home, ResumableRunInventory::none, "--format", "json"), "");
        assertNoSection(doctor(home, ResumableRunInventory::none), "");
    }

    @Test
    void anUnreadableProjectIsCountedInAWarningBesideTheReadableOnes(@TempDir Path home) throws Exception {
        Outcome json = doctor(home, () -> offered(List.of(DegradedEntry.of("damaged", "unreadable"))),
                "--format", "json");

        assertEquals(CliExitCodes.SUCCESS, json.exit());
        assertTrue(json.output().contains("\"resumableRunId\":\"" + RUN + "\""), json.output());
        assertEquals("warning: resumable runs could not be read for 1 project(s)\n", json.error());
    }

    @Test
    void aRegistryThatCannotBeListedDoesNotFailTheDiagnosis(@TempDir Path home) throws Exception {
        ResumableRunsSource checked = () -> {
            throw new IOException("cannot list " + home);
        };
        ResumableRunsSource unchecked = () -> {
            throw new IllegalStateException("cannot list " + home);
        };

        for (ResumableRunsSource broken : List.of(checked, unchecked)) {
            assertNoSection(doctor(home, broken, "--format", "json"), "warning: resumable runs could not be read\n");
        }
    }

    @Test
    void aStorageThatDoesNotOpenIsNotReportedAsAnUnreadableRegistry(@TempDir Path home) throws Exception {
        LazyApplication notOpened = LazyApplication.opening(home, () -> {
            throw new IOException("home refused");
        });
        ResumableRunsSource source = () -> {
            notOpened.get();
            throw new AssertionError("the application must not open");
        };

        Outcome outcome = doctor(home, source, "--format", "json");

        assertEquals(CliExitCodes.EXECUTION_ERROR, outcome.exit());
        assertTrue(outcome.output().contains("\"cause\":\"STORAGE_OPEN_FAILED\""), outcome.output());
        assertEquals("warning: storage could not be opened: home refused\n", outcome.error());
    }

    @Test
    void anInterruptionIsNotReportedAsAnUnreadableRegistry(@TempDir Path home) throws Exception {
        ResumableRunsSource interrupted = () -> {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted");
        };

        try {
            Outcome outcome = doctor(home, interrupted, "--format", "json");
            assertEquals(CliExitCodes.EXECUTION_ERROR, outcome.exit());
            assertFalse(outcome.error().contains("warning:"), outcome.error());
        } finally {
            assertTrue(Thread.interrupted(), "the interruption must stay visible to the caller");
        }
    }

    private static void assertNoSection(Outcome outcome, String expectedError) {
        assertEquals(CliExitCodes.SUCCESS, outcome.exit());
        assertFalse(outcome.output().contains("resumableRun"), outcome.output());
        assertEquals(expectedError, outcome.error());
    }

    private static ResumableRunInventory offered(List<DegradedEntry> unreadable) {
        return offered("demo", unreadable);
    }

    private static ResumableRunInventory offered(String projectName, List<DegradedEntry> unreadable) {
        return new ResumableRunInventory(List.of(new ProjectRun(PROJECT, projectName, new ResumableRunStatus(
                RUN, "PROVIDER_EXECUTION", Instant.now().minusSeconds(120), 5, 8))), unreadable);
    }

    private static Outcome doctor(Path home, ResumableRunsSource source, String... arguments) throws IOException {
        DoctorCommand.WorkerSandboxReport sandbox = new DoctorCommand.WorkerSandboxReport(
                "fake-hard-backend", true, "fake-hard-backend", true, "QUALIFIED", Optional.empty(), List.of(), "");
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new DoctorCommand(home, new ReadyProvider(), ignored -> sandbox, Optional::empty, source)
                .run(arguments, output, error);
        return new Outcome(exit, output.toString(), error.toString());
    }

    private record Outcome(int exit, String output, String error) {
    }

    /** One required provider in the {@code READY} state; a diagnosis neither plans, runs nor installs anything. */
    private static final class ReadyProvider implements AutonomousIndexOperations {
        @Override
        public List<ProviderView> providers() {
            return List.of(new ProviderView("scip-java", "1.0", "READY", null, List.of(), true));
        }

        @Override
        public IndexPlanView plan(String projectIdentifier, String providerOverride, boolean forceFull) {
            throw new AssertionError("plan must not be called");
        }

        @Override
        public IndexExecutionView execute(String projectIdentifier, String providerOverride, boolean forceFull) {
            throw new AssertionError("execute must not be called");
        }

        @Override
        public ProviderView installProvider(String providerId) {
            throw new AssertionError("installProvider must not be called");
        }
    }
}
