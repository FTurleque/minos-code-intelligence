package com.minos.cli.command;

import com.minos.application.FileDifferences;
import com.minos.application.SnapshotComparison;
import com.minos.application.SnapshotComparisonQuery;
import com.minos.application.SymbolDifference;
import com.minos.application.SymbolDifferences;
import com.minos.cli.support.CliExitCodes;
import com.minos.diagnostics.SnapshotMemoryExhaustedException;
import com.minos.diagnostics.UsageException;
import com.minos.domain.SymbolKind;
import com.minos.output.SnapshotComparisonRenderer;
import com.minos.output.SymbolOutputFormat;
import com.minos.store.RetainedSnapshot;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompareCommandTest {

    private static final SnapshotComparison REPORT = report("Service");

    private final List<String> requests = new ArrayList<>();
    private SnapshotComparisonQuery query = (project, from, limit) -> {
        requests.add(project + " " + from + " " + limit);
        return REPORT;
    };

    /** Differences are a result, not a failure. */
    @Test
    void aReportWithDifferencesSucceedsInBothFormats() throws IOException {
        assertEquals(new Result(CliExitCodes.SUCCESS,
                SnapshotComparisonRenderer.render(REPORT, SymbolOutputFormat.JSON) + "\n", ""),
                run("p", "--from", "s1", "--format", "json"));
        assertEquals(new Result(CliExitCodes.SUCCESS,
                SnapshotComparisonRenderer.render(REPORT, SymbolOutputFormat.TEXT) + "\n", ""), run("p"));
        assertEquals(List.of("p Optional[s1] 100", "p Optional.empty 100"), requests);
    }

    @Test
    void theLimitIsBoundedBeforeTheServiceIsCalled() throws IOException {
        assertEquals(CliExitCodes.SUCCESS, run("p", "--limit", "1").exit());
        assertEquals(CliExitCodes.SUCCESS, run("p", "--limit", "1000").exit());
        assertEquals(List.of("p Optional.empty 1", "p Optional.empty 1000"), requests);
        requests.clear();

        for (String limit : List.of("0", "1001", "-1", "many")) {
            Result refused = run("p", "--limit", limit);

            assertEquals(CliExitCodes.USAGE_ERROR, refused.exit(), limit);
            assertEquals("", refused.output(), limit);
            assertTrue(refused.error().contains("\nUsage: minos compare <project>"), refused.error());
        }
        assertEquals(List.of(), requests);
    }

    @Test
    void aProjectIsExpectedAndNothingElse() throws IOException {
        for (String[] arguments : new String[][]{{}, {"--from", "s1"}, {"p", "s1"}, {"p", "--to", "s2"}, {"p", "--from"}}) {
            assertEquals(CliExitCodes.USAGE_ERROR, run(arguments).exit(), String.join(" ", arguments));
        }
        assertEquals(List.of(), requests);
        assertEquals(new Result(CliExitCodes.SUCCESS, CompareCommand.usage() + "\n", ""), run("--help"));
    }

    @Test
    void everyRefusalExitsWithOneAndPrintsNoReport() throws IOException {
        for (String refusal : List.of(
                "snapshot \"s1\" is not retained; retained snapshots: s3 (active); s2",
                "snapshot \"s3\" is the active one; retained snapshots: s3 (active); s2",
                "snapshot \"s1\" is no longer retained; retained snapshots: s3 (active); s2",
                "no earlier snapshot is retained; retained snapshots: s1 (active)",
                "the project has no active snapshot; no snapshot is retained")) {
            query = (project, from, limit) -> {
                throw new UsageException(refusal);
            };

            assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "", "error: compare failed: " + refusal + "\n"),
                    run("p"));
        }
    }

    @Test
    void aFailedReadShowsNoPath() throws IOException {
        query = (project, from, limit) -> {
            throw new IOException("unable to read C:\\Users\\someone\\snapshot-1.knowledge");
        };
        Result failed = run("p");
        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "", "error: compare failed: IOException\n"), failed);

        query = (project, from, limit) -> {
            throw new SnapshotMemoryExhaustedException("insufficient memory to load this snapshot: 2 bytes");
        };
        assertEquals("error: compare failed: insufficient memory to load this snapshot: 2 bytes\n", run("p").error());
    }

    @Test
    void aHostileNameDoesNotDriveTheTerminal() throws IOException {
        query = (project, from, limit) -> report("Service\u001b[2J\nremoved: 0");

        String text = run("p").output();

        assertFalse(text.contains("\u001b"), text);
        assertEquals(1, text.lines().filter(line -> line.startsWith("removed: ")).count(), text);
    }

    private static SnapshotComparison report(String name) {
        SymbolDifferences none = new SymbolDifferences(0, List.of());
        return new SnapshotComparison("p", new RetainedSnapshot("s1", Optional.empty(), false),
                new RetainedSnapshot("s2", Optional.empty(), true), 1,
                new SymbolDifferences(1, List.of(new SymbolDifference(SymbolKind.CLASS, name, null, "src/a.ts", null))),
                none, none, none, 0, 0,
                new FileDifferences.Unavailable(FileDifferences.Reason.BOTH_FINGERPRINTS_MISSING), false,
                List.of("SYMBOL_BODIES_NOT_COMPARED"));
    }

    private Result run(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new CompareCommand(query).run(arguments, output, error);
        return new Result(exit, output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
