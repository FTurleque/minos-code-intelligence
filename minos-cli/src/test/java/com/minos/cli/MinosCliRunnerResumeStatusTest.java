package com.minos.cli;

import com.minos.application.MinosApplication;
import com.minos.bootstrap.ResumableRunFixtures;
import com.minos.cli.support.CliExitCodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A4 (V-A4-04) : câblage complet de {@code MinosCliRunner}. La source de reprise d'`index-status` est
 * {@code ProjectInspectionService#resumableRun} (ADR 0039 §6, AUD-ARC-01) ; sans elle, un run interrompu
 * reprenable disparaîtrait de la sortie. La fixture est partagée avec la vue MCP ({@link ResumableRunFixtures},
 * test-jar de minos-bootstrap).
 */
class MinosCliRunnerResumeStatusTest {

    @Test
    void indexStatusThroughTheRunnerShowsTheInterruptedResumableRun(@TempDir Path temp) throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            UUID runId = ResumableRunFixtures.seedInterruptedResumableRun(application, temp);

            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();
            int exitCode = MinosCliRunner.run(application,
                    new String[]{"index-status", ResumableRunFixtures.PROJECT_NAME, "--format", "json"}, output, error);

            assertEquals(CliExitCodes.SUCCESS, exitCode, error.toString());
            assertTrue(output.toString().contains("\"resumableRunId\":\"" + runId + "\""), output.toString());
            assertTrue(output.toString().contains("\"resumableRunPhase\":\"PROVIDER_EXECUTION\""), output.toString());
            assertTrue(output.toString().contains("\"resumableTargets\":1"), output.toString());
        }
    }

    @Test
    void doctorThroughTheRunnerListsTheInterruptedResumableRun(@TempDir Path temp) throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            StringBuilder before = new StringBuilder();
            int exitBefore = MinosCliRunner.run(application, new String[]{"doctor", "--format", "json"}, before,
                    new StringBuilder());
            assertFalse(before.toString().contains("resumableRuns"), before.toString());

            UUID runId = ResumableRunFixtures.seedInterruptedResumableRun(application, temp);

            StringBuilder json = new StringBuilder();
            StringBuilder error = new StringBuilder();
            int exitJson = MinosCliRunner.run(application, new String[]{"doctor", "--format", "json"}, json, error);

            assertEquals(exitBefore, exitJson, "a run offered for resume never changes the verdict");
            assertTrue(json.toString().contains("\"projectName\":\"" + ResumableRunFixtures.PROJECT_NAME
                    + "\",\"resumableRunId\":\"" + runId + "\",\"resumableRunPhase\":\"PROVIDER_EXECUTION\""),
                    json.toString());
            assertEquals("", error.toString());
        }
    }
}
