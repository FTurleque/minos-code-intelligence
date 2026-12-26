package com.minos.cli.command;

import com.minos.cli.support.CliExitCodes;
import com.minos.impact.ChangeImpactReport;
import com.minos.impact.ChangeImpactReport.Source;
import com.minos.impact.ChangeImpactRequest;
import com.minos.impact.ChangedFilesUnavailableException;
import com.minos.impact.ProjectChangeImpactQuery;
import com.minos.output.ChangeImpactResultRenderer;
import com.minos.output.SymbolOutputFormat;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChangeImpactCommandTest {

    private static final ChangeImpactReport REPORT = new ChangeImpactReport(
            UUID.fromString("00000000-0000-0000-0000-000000000909"), "s-1", Source.FILES_GIVEN, List.of("src/a.ts"),
            List.of(), 1, List.of(), List.of(), false, List.of("L1"));

    private final List<ChangeImpactRequest> requests = new ArrayList<>();
    private ProjectChangeImpactQuery query = (project, request) -> {
        requests.add(request);
        return REPORT;
    };

    @Test
    void theReportIsRenderedInTheRequestedFormat() throws IOException {
        assertEquals(new Result(CliExitCodes.SUCCESS,
                ChangeImpactResultRenderer.render(REPORT, SymbolOutputFormat.JSON) + "\n", ""),
                run("p", "--files", "src/a.ts", "--format", "json"));
        assertEquals(new Result(CliExitCodes.SUCCESS,
                ChangeImpactResultRenderer.render(REPORT, SymbolOutputFormat.TEXT) + "\n", ""),
                run("p", "--files", "src/a.ts"));
    }

    @Test
    void fiveHundredFilesAreAcceptedAndOneMoreIsAUsageError() throws IOException {
        assertEquals(CliExitCodes.SUCCESS, run("p", "--files", files(500)).exit());
        assertEquals(500, requests.getFirst().files().orElseThrow().size());

        Result refused = run("p", "--files", files(501));

        assertEquals(CliExitCodes.USAGE_ERROR, refused.exit());
        assertTrue(refused.error().startsWith("error: at most 500 files can be analyzed at once\nUsage: "), refused.error());
        assertEquals(1, requests.size(), "the refused list never reaches the service");
    }

    @Test
    void anEmptyElementIsAUsageError() throws IOException {
        for (String files : List.of("src/a.ts,", ",src/a.ts", "src/a.ts,,src/b.ts", ",")) {
            assertEquals(CliExitCodes.USAGE_ERROR, run("p", "--files", files).exit(), files);
        }
        assertEquals(List.of(), requests);
    }

    @Test
    void theUnavailableChangesAskForTheFiles() throws IOException {
        query = (project, request) -> {
            throw new ChangedFilesUnavailableException("NO_FINGERPRINT_BASELINE");
        };

        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "",
                "error: change-impact failed: the files changed since the index cannot be determined: "
                        + "NO_FINGERPRINT_BASELINE; name the changed files with --files\n"), run("p"));
    }

    @Test
    void anotherFailureKeepsItsOwnMessageWithoutAPath() throws IOException {
        query = (project, request) -> {
            throw new IOException("unable to read C:\\Users\\someone\\project\\a.ts");
        };

        Result failed = run("p");

        assertEquals(CliExitCodes.EXECUTION_ERROR, failed.exit());
        assertFalse(failed.error().contains("someone"), failed.error());
        assertFalse(failed.error().contains("--files"), failed.error());
    }

    private static String files(int count) {
        return IntStream.range(0, count).mapToObj(index -> "f" + index).collect(Collectors.joining(","));
    }

    private Result run(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new ChangeImpactCommand(query).run(arguments, output, error);
        return new Result(exit, output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
