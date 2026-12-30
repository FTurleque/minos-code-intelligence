package com.minos.cli;

import com.minos.cli.support.CliExitCodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos mcp}: the choice handed to the route, and the refusals that open nothing. */
class McpCommandLineTest {

    private static final String[][] INVALID = {
            {"mcp", "--tools"}, {"mcp", "--tools", ""}, {"mcp", "--tools", " "}, {"mcp", "--tools", "minimal"},
            {"mcp", "--tools", "core,all"}, {"mcp", "--tools", "core "}, {"mcp", "--tools=core"},
            {"mcp", "--tools", "core", "--tools", "core"}, {"mcp", "--tools", "all", "--tools", "core"},
            {"mcp", "--tools", "core", "extra"}, {"mcp", "core"}, {"mcp", "extra"}, {"mcp", "--profile", "core"},
            {"mcp", "--tools", "--tools"}, {"mcp", "-t", "core"}};

    @Test
    void theChoiceIsHandedToTheRouteAndTheDefaultIsTheCompleteCatalogue(@TempDir Path home) throws Exception {
        List<String> calls = new ArrayList<>();
        McpLaunchRoute route = (routedHome, tools) -> {
            calls.add(routedHome.getFileName() + ":" + tools);
            return 7;
        };
        StringBuilder error = new StringBuilder();

        for (String[] arguments : new String[][] {{"mcp"}, {"mcp", "--tools", "all"}, {"mcp", "--tools", "core"},
                {"mcp", "--tools", "CORE"}}) {
            assertEquals(7, McpCommandLine.run(arguments, home, error, () -> route));
        }

        String name = home.getFileName().toString();
        assertEquals(List.of(name + ":ALL", name + ":ALL", name + ":CORE", name + ":CORE"), calls);
        assertEquals("", error.toString());
    }

    @Test
    void aUsageErrorNamesTheAcceptedValuesAndNeverResolvesTheRoute(@TempDir Path home) throws Exception {
        for (String[] arguments : INVALID) {
            StringBuilder error = new StringBuilder();

            int exit = McpCommandLine.run(arguments, home, error, () -> {
                throw new AssertionError("the route is resolved on a usage error: " + String.join(" ", arguments));
            });

            String firstLine = error.toString().lines().findFirst().orElseThrow();
            assertEquals(CliExitCodes.USAGE_ERROR, exit, String.join(" ", arguments));
            assertTrue(firstLine.startsWith("error: "), firstLine);
            assertTrue(firstLine.endsWith(" (accepted values of --tools: all, core)"), firstLine);
            assertTrue(error.toString().contains("Usage: minos mcp [--tools <all|core>]"), error.toString());
        }
    }

    @Test
    void aRefusedCommandLeavesTheStandardOutputEmptyAndCreatesNoHome(@TempDir Path root) {
        Path absentHome = root.resolve("absent").resolve("home");
        for (String[] arguments : INVALID) {
            Launch launch = launch(absentHome, arguments);

            assertEquals(CliExitCodes.USAGE_ERROR, launch.exit(), launch.error());
            assertEquals("", launch.output());
            assertTrue(launch.error().contains("all, core"), launch.error());
            assertFalse(Files.exists(absentHome.getParent()), "a usage error must not create MINOS_HOME");
        }
    }

    /** This module registers no route: a valid choice reaches the resolution, and fails there. */
    @Test
    void anAcceptedChoiceReachesTheRegisteredEntryPoint(@TempDir Path root) {
        Path absentHome = root.resolve("absent").resolve("home");
        for (String[] arguments : new String[][] {{"mcp"}, {"mcp", "--tools", "core"}}) {
            Launch launch = launch(absentHome, arguments);

            assertEquals(CliExitCodes.EXECUTION_ERROR, launch.exit());
            assertTrue(launch.error().startsWith("error: MINOS bootstrap failed: " + McpLaunchRoutes.MISSING), launch.error());
        }
    }

    @Test
    void theHelpOfTheCommandIsItsUsageAndOpensNothing(@TempDir Path root) {
        Path absentHome = root.resolve("absent").resolve("home");

        Launch launch = launch(absentHome, "mcp", "--help");

        assertEquals(CliExitCodes.SUCCESS, launch.exit(), launch.error());
        assertEquals(McpCommandLine.USAGE, launch.output().strip().replace("\r\n", "\n"));
        assertEquals("", launch.error());
        assertFalse(Files.exists(absentHome.getParent()), "the help must not create MINOS_HOME");
    }

    @Test
    void theUsageSaysThatTheReducedCatalogueProtectsNothing() {
        assertTrue(McpCommandLine.USAGE.contains("Default: all, the complete catalogue"));
        assertTrue(McpCommandLine.USAGE.contains("it protects nothing"));
        assertFalse(McpCommandLine.USAGE.contains("recommended"));
    }

    private record Launch(int exit, String output, String error) {
    }

    private static Launch launch(Path home, String... arguments) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        int exit = MinosLauncher.launch(arguments,
                Map.of(MinosLauncher.HOME_ENVIRONMENT_VARIABLE, home.toString()), new Properties(),
                new PrintStream(output, true, StandardCharsets.UTF_8), new PrintStream(error, true, StandardCharsets.UTF_8),
                opened -> {
                    throw new IOException("the launcher opened an application for the mcp command");
                },
                (application, routed, out, err) -> {
                    throw new AssertionError("the mcp command reached the CLI runner");
                });
        return new Launch(exit, output.toString(StandardCharsets.UTF_8), error.toString(StandardCharsets.UTF_8));
    }
}
