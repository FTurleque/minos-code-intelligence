package com.minos.cli.command;

import com.minos.application.GitActivityLimits;
import com.minos.application.ModuleHotspot;
import com.minos.application.ProjectHotspotQuery;
import com.minos.application.ProjectHotspotReport;
import com.minos.application.UnassignedActivity;
import com.minos.cli.support.CliExitCodes;
import com.minos.domain.InformationNature;
import com.minos.domain.git.ActivityQuery;
import com.minos.output.HotspotResultRenderer;
import com.minos.output.SymbolOutputFormat;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HotspotsCommandTest {

    private static final ProjectHotspotReport REPORT = new ProjectHotspotReport("p-1", "s-1",
            new ActivityQuery(Instant.parse("2026-12-01T00:00:00Z"), 10, 20, 2), false, false,
            List.of(new ModuleHotspot("api", "packages/api", 3, 1, Instant.parse("2026-12-02T00:00:00Z"), 1, 0, 4,
                    InformationNature.FACTUAL, InformationNature.DERIVED)),
            new UnassignedActivity(1, 1), List.of("ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE"));

    private final List<ActivityQuery> queries = new ArrayList<>();
    private ProjectHotspotQuery query = (project, activity) -> {
        assertEquals("p", project);
        queries.add(activity);
        return REPORT;
    };

    @Test
    void theReportIsRenderedInBothFormats() throws IOException {
        assertEquals(new Result(CliExitCodes.SUCCESS,
                HotspotResultRenderer.render(REPORT, SymbolOutputFormat.TEXT) + "\n", ""), run("p"));
        assertEquals(new Result(CliExitCodes.SUCCESS,
                HotspotResultRenderer.render(REPORT, SymbolOutputFormat.JSON) + "\n", ""), run("p", "--format", "json"));
    }

    @Test
    void theDefaultsAreThoseOfTheGitActivity() throws IOException {
        Instant before = Instant.now();
        run("p");

        ActivityQuery asked = queries.getFirst();
        assertEquals(GitActivityLimits.DEFAULT_COMMITS, asked.maxCommits());
        assertEquals(GitActivityLimits.DEFAULT_FILES, asked.maxFiles());
        assertFalse(asked.includeAuthorEmails());
        assertWindow(before, GitActivityLimits.DEFAULT_DAYS, asked);
    }

    @Test
    void theWindowGoesFromOneDayToTenYears() throws IOException {
        for (String refused : List.of("0", "3651")) {
            Result result = run("p", "--days", refused);
            assertEquals(CliExitCodes.USAGE_ERROR, result.exit(), refused);
            assertEquals("", result.output());
            assertTrue(result.error().contains("\nUsage: minos hotspots <project>"), result.error());
        }
        assertEquals(List.of(), queries);

        Instant before = Instant.now();
        assertEquals(CliExitCodes.SUCCESS, run("p", "--days", "1").exit());
        assertEquals(CliExitCodes.SUCCESS, run("p", "--days", "3650").exit());
        assertWindow(before, 1, queries.get(0));
        assertWindow(before, 3650, queries.get(1));
    }

    @Test
    void theOtherBoundsReachTheQuery() throws IOException {
        assertEquals(CliExitCodes.SUCCESS, run("p", "--max-commits", "1", "--max-files", "10000").exit());
        assertEquals(CliExitCodes.SUCCESS, run("p", "--max-commits", "10000", "--max-files", "1").exit());
        for (String option : List.of("--max-commits", "--max-files")) {
            assertEquals(CliExitCodes.USAGE_ERROR, run("p", option, "0").exit(), option);
            assertEquals(CliExitCodes.USAGE_ERROR, run("p", option, "10001").exit(), option);
        }

        assertEquals(List.of(1, 10_000), queries.stream().map(ActivityQuery::maxCommits).toList());
        assertEquals(List.of(10_000, 1), queries.stream().map(ActivityQuery::maxFiles).toList());
    }

    /** The command reads no identity, so it offers no option to ask for one. */
    @Test
    void theAddressesOfTheAuthorsCannotBeAskedFor() throws IOException {
        assertEquals(CliExitCodes.USAGE_ERROR, run("p", "--include-author-emails").exit());
        assertEquals(CliExitCodes.USAGE_ERROR, run().exit());
        assertEquals(List.of(), queries);
    }

    @Test
    void aFailureIsAnExecutionErrorWithItsOriginatingCause() throws IOException {
        query = (project, activity) -> {
            throw new IllegalStateException(new IOException("repository unreadable"));
        };

        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "", "error: hotspots failed: repository unreadable\n"),
                run("p"));
    }

    @Test
    void theHelpSaysWhatTheActivityIsNot() throws IOException {
        Result help = run("--help");

        assertEquals(CliExitCodes.SUCCESS, help.exit());
        assertTrue(help.output().contains("Activity is not importance"), help.output());
    }

    private static void assertWindow(Instant before, int days, ActivityQuery asked) {
        Instant earliest = before.minus(Duration.ofDays(days));
        assertFalse(asked.since().isBefore(earliest) || asked.since().isAfter(Instant.now().minus(Duration.ofDays(days))),
                asked.since().toString());
    }

    private Result run(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new HotspotsCommand(query).run(arguments, output, error);
        return new Result(exit, output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
