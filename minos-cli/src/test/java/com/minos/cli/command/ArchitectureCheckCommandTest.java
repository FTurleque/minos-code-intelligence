package com.minos.cli.command;

import com.minos.architecture.ArchitectureCheckReport;
import com.minos.architecture.ArchitectureRules;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import com.minos.architecture.ProjectArchitectureCheckQuery;
import com.minos.cli.support.CliExitCodes;
import com.minos.diagnostics.UsageException;
import com.minos.output.ArchitectureCheckResultRenderer;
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

class ArchitectureCheckCommandTest {

    private static final ArchitectureCheckReport CLEAN =
            new ArchitectureCheckReport("p-1", "s-1", 1, List.of(), 0, List.of("L1"));
    private static final ArchitectureCheckReport BROKEN = new ArchitectureCheckReport("p-1", "s-1", 1,
            List.of(new ArchitectureViolation(Type.MODULE_CYCLE, List.of("a", "b"), 2, List.of("r1"))), 0, List.of());

    @TempDir
    Path directory;

    private final List<ArchitectureRules> checked = new ArrayList<>();
    private ProjectArchitectureCheckQuery query = (project, rules) -> {
        checked.add(rules);
        return CLEAN;
    };

    @Test
    void aGraphThatKeepsTheRulesSucceedsWithItsReport() throws IOException {
        String rules = rules("{\"version\":1,\"forbidden\":[{\"from\":\"a\",\"to\":\"b\"}]}");

        assertEquals(new Result(CliExitCodes.SUCCESS, rendered(CLEAN, SymbolOutputFormat.TEXT), ""),
                run("p", "--rules", rules));
        assertEquals(new Result(CliExitCodes.SUCCESS, rendered(CLEAN, SymbolOutputFormat.JSON), ""),
                run("p", "--format", "json", "--rules", rules));
        assertEquals(new ArchitectureRules(List.of(new ForbiddenDependency("a", "b")), false), checked.getFirst());
    }

    /** The code tells a script that the rules are broken; the report stays on the standard output. */
    @Test
    void aViolationIsTheExecutionCodeWithTheReportAndNoError() throws IOException {
        query = (project, rules) -> BROKEN;
        String rules = rules("{\"version\":1,\"acyclic\":true}");

        assertEquals(new Result(1, rendered(BROKEN, SymbolOutputFormat.TEXT), ""), run("p", "--rules", rules));
        assertEquals(new Result(1, rendered(BROKEN, SymbolOutputFormat.JSON), ""),
                run("p", "--rules", rules, "--format", "json"));
    }

    @Test
    void theRulesAreRequired() throws IOException {
        Result refused = run("p");

        assertEquals(CliExitCodes.USAGE_ERROR, refused.exit());
        assertTrue(refused.error().startsWith("error: missing required option --rules\nUsage: "), refused.error());
        assertEquals(List.of(), checked);
    }

    @Test
    void theOptionTakesOneValueOnce() throws IOException {
        for (String[] arguments : List.of(new String[]{"p", "--rules"}, new String[]{"p", "--rules", "--format"},
                new String[]{"p", "--rules", "a", "--rules", "b"}, new String[]{"p", "--rules", " "},
                new String[]{"--rules", "a"}, new String[]{})) {
            Result refused = run(arguments);
            assertEquals(CliExitCodes.USAGE_ERROR, refused.exit(), String.join(" ", arguments));
            assertEquals("", refused.output());
        }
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
        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "",
                        "error: architecture-check failed: unknown key: \"forbiden\"\n"),
                run("p", "--rules", rules("{\"version\":1,\"forbiden\":[]}")));
        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "",
                        "error: architecture-check failed: the rules file does not exist\n"),
                run("p", "--rules", directory.resolve("absent.json").toString()));
        assertEquals(List.of(), checked);
    }

    /** A value of the rules is data: neither a path nor a terminal command goes through the error line. */
    @Test
    void aHostileValueOfTheRulesKeepsTheDefectOnly() throws IOException {
        assertEquals("error: architecture-check failed: unknown key\n",
                run("p", "--rules", rules("{\"version\":1,\"/home/someone/x\":1}")).error());
        String error = run("p", "--rules", rules("{\"version\":1,\"a\\u001b[2J\\nb\":1}")).error();
        assertFalse(error.contains("\u001b"), error);
        assertEquals(1, error.lines().count(), error);
    }

    @Test
    void aRefusalOfTheProjectKeepsItsMessage() throws IOException {
        query = (project, rules) -> {
            throw new UsageException("module filter is unavailable on this snapshot");
        };

        assertEquals(new Result(CliExitCodes.EXECUTION_ERROR, "",
                        "error: architecture-check failed: module filter is unavailable on this snapshot\n"),
                run("p", "--rules", rules("{\"version\":1}")));
    }

    private static String rendered(ArchitectureCheckReport report, SymbolOutputFormat format) {
        return ArchitectureCheckResultRenderer.render(report, format) + "\n";
    }

    private String rules(String content) throws IOException {
        return Files.writeString(directory.resolve("rules.json"), content).toString();
    }

    private Result run(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = new ArchitectureCheckCommand(query).run(arguments, output, error);
        return new Result(exit, output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
