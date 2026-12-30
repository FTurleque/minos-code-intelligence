package com.minos.cli.command;

import com.minos.application.HealthSection.Available;
import com.minos.application.HealthSection.Unavailable;
import com.minos.application.HealthSection.UnavailableReason;
import com.minos.application.ProjectHealthQuery;
import com.minos.application.ProjectHealthQuery.HealthRequest;
import com.minos.application.ProjectHealthReport;
import com.minos.application.ProjectHealthReport.ArchitectureHealth;
import com.minos.architecture.ArchitectureRules;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import com.minos.cli.support.CliExitCodes;
import com.minos.output.ProjectHealthRenderer;
import com.minos.output.SymbolOutputFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HealthCommandTest {

    private static final ArchitectureRules NO_RULES = new ArchitectureRules(List.of(), false);
    /** A cycle and a broken rule: facts to read, not a failure of the command. */
    private static final ProjectHealthReport REPORT = new ProjectHealthReport("p-1", "s-1",
            new Available<>(new ArchitectureHealth(
                    List.of(new ArchitectureViolation(Type.MODULE_CYCLE, List.of("a", "b"), 2, List.of("r1"))), 1,
                    List.of(new ArchitectureViolation(Type.FORBIDDEN_DEPENDENCY, List.of("a", "b"), 1, List.of("r1"))),
                    0), List.of()),
            new Unavailable<>(UnavailableReason.GIT_ACTIVITY_REFUSED),
            new Unavailable<>(UnavailableReason.NOT_REQUESTED));

    @TempDir
    Path directory;

    private final List<HealthRequest> requests = new ArrayList<>();
    private ProjectHealthQuery query = (project, request) -> {
        assertEquals("p", project);
        requests.add(request);
        return REPORT;
    };

    @Test
    void aCycleAndABrokenRuleAreRenderedAndSucceed() throws IOException {
        assertEquals(new Result(CliExitCodes.SUCCESS,
                ProjectHealthRenderer.render(REPORT, SymbolOutputFormat.TEXT) + "\n", ""), run("p"));
        assertEquals(new Result(CliExitCodes.SUCCESS,
                ProjectHealthRenderer.render(REPORT, SymbolOutputFormat.JSON) + "\n", ""), run("p", "--format", "json"));
    }

    @Test
    void byDefaultNoRuleIsGivenAndTheTreeIsNotRead() throws IOException {
        run("p");
        run("p", "--freshness", "--days", "7");

        assertEquals(List.of(new HealthRequest(NO_RULES, 30, false), new HealthRequest(NO_RULES, 7, true)), requests);
    }

    @Test
    void theRulesOfTheFileReachTheQuery() throws IOException {
        run("p", "--rules", rules("{\"version\":1,\"forbidden\":[{\"from\":\"a\",\"to\":\"b\"}]}"));

        assertEquals(new ArchitectureRules(List.of(new ForbiddenDependency("a", "b")), false),
                requests.getFirst().rules());
    }

    @Test
    void theWindowGoesFromOneDayToTenYears() throws IOException {
        for (String refused : List.of("0", "3651")) {
            Result result = run("p", "--days", refused);
            assertEquals(CliExitCodes.USAGE_ERROR, result.exit(), refused);
            assertEquals("", result.output());
            assertTrue(result.error().contains("\nUsage: minos health <project>"), result.error());
        }
        assertEquals(List.of(), requests);

        assertEquals(CliExitCodes.SUCCESS, run("p", "--days", "1").exit());
        assertEquals(CliExitCodes.SUCCESS, run("p", "--days", "3650").exit());
        assertEquals(List.of(1, 3650), requests.stream().map(HealthRequest::days).toList());
    }

    @Test
    void whatTheCommandDoesNotTakeIsAUsageError() throws IOException {
        for (String[] arguments : List.of(new String[]{}, new String[]{"--freshness"}, new String[]{"p", "extra"},
                new String[]{"p", "--freshness", "--freshness"}, new String[]{"p", "--rules"},
                new String[]{"p", "--rules", " "}, new String[]{"p", "--include-author-emails"},
                new String[]{"p", "--max-commits", "10"}, new String[]{"p", "--format", "html"})) {
            Result refused = run(arguments);
            assertEquals(CliExitCodes.USAGE_ERROR, refused.exit(), String.join(" ", arguments));
            assertEquals("", refused.output());
        }
        assertEquals(List.of(), requests);
    }

    @Test
    void aValueThatIsNotAPathIsAUsageErrorThatDoesNotRepeatIt() throws IOException {
        Result refused = run("p", "--rules", "C:/Users/someone/\0");

        assertEquals(CliExitCodes.USAGE_ERROR, refused.exit());
        assertTrue(refused.error().startsWith("error: --rules is not a file path\n"), refused.error());
        assertFalse(refused.error().contains("someone"), refused.error());
    }

    @Test
    void invalidRulesNameTheirDefectAndNeverReachTheProject() throws IOException {
        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "", "error: health failed: unknown key: \"forbiden\"\n"),
                run("p", "--rules", rules("{\"version\":1,\"forbiden\":[]}")));
        assertEquals("error: health failed: unknown key\n",
                run("p", "--rules", rules("{\"version\":1,\"/home/someone/x\":1}")).error());
        assertEquals(List.of(), requests);
    }

    @Test
    void aFailureOfTheProjectIsAnExecutionErrorWithoutAnyOutput() throws IOException {
        query = (project, request) -> {
            throw new IllegalStateException("project has no active code knowledge snapshot: p-1");
        };

        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "",
                "error: health failed: project has no active code knowledge snapshot: p-1\n"), run("p", "--format", "json"));
    }

    @Test
    void theHelpSaysWhatTheReportIsNot() throws IOException {
        Result help = run("--help");

        assertEquals(CliExitCodes.SUCCESS, help.exit());
        assertTrue(help.output().contains("no score and no verdict"), help.output());
        assertTrue(help.output().contains("architecture-check"), help.output());
    }

    private String rules(String content) throws IOException {
        return Files.writeString(directory.resolve("rules.json"), content).toString();
    }

    private Result run(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new HealthCommand(query).run(arguments, output, error);
        return new Result(exit, output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
