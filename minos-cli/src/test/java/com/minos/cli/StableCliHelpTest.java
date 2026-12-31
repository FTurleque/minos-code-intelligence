package com.minos.cli;

import com.minos.cli.command.DoctorCommand;
import com.minos.cli.command.TeamCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Q11 : {@code --help} est traité avant toute ouverture de {@code MINOS_HOME}, pour TOUTES les
 * commandes. La liste des commandes n'est pas recopiée ici : elle vient de la table de routes de
 * {@link MinosCli} (plus {@code semantic} et {@code hybrid}, traitées par le lanceur), de sorte
 * qu'une commande ajoutée sans aide sans état fait échouer ce test.
 */
class StableCliHelpTest {

    private static final Pattern COMMAND_LINE =
            Pattern.compile("(?m)^ {2}([a-z][a-z0-9-]*(?: [a-z][a-z0-9-]*)?) {2,}\\S");
    private static final String SEMANTIC_PROJECTION = "semantic projection";

    @TempDir Path root;

    private void assertStatelessHelp(String... arguments) throws Exception {
        Path home = root.resolve("absent-home-" + String.join("-", arguments).replaceAll("[^a-z-]", "_"));
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        String context = String.join(" ", arguments);
        assertEquals(0, MinosLauncher.run(home, arguments, output, error), context + " -> " + error);
        assertTrue(output.toString().startsWith("Usage:"), context + " -> " + output);
        assertEquals("", error.toString(), context);
        assertFalse(Files.exists(home), context + " opened MINOS_HOME");
        assertTrue(MinosCliRunner.isStatelessHelpRequest(arguments), context);
    }

    @Test
    void everyCommandAnswersHelpWithoutOpeningMinosHome() throws Exception {
        Set<String> commands = MinosCliRunner.statelessHelpCommands();
        assertTrue(commands.contains("doctor"), "doctor must answer --help without opening MINOS_HOME");
        for (String command : commands) {
            assertStatelessHelp(command, "--help");
            assertStatelessHelp(command, "-h");
        }
    }

    @Test
    void theTopLevelHelpAndTheSubCommandHelpsAreStatelessToo() throws Exception {
        List<String[]> invocations = List.of(
                new String[]{"--help"},
                new String[]{"project", "add", "--help"},
                new String[]{"project", "list", "--help"},
                new String[]{"project", "inspect", "--help"},
                new String[]{"semantic", "status", "--help"},
                new String[]{"hybrid", "status", "--help"});
        for (String[] invocation : invocations) {
            assertStatelessHelp(invocation);
        }
    }

    /** {@code <commande> <sous-opération> --help} : l'aide de la commande, sans ouvrir MINOS_HOME (V-L2-06). */
    @Test
    void everySubOperationAnswersHelpWithoutOpeningMinosHome() throws Exception {
        List<String[]> invocations = new ArrayList<>(List.of(
                new String[]{"tools", "list", "--help"},
                new String[]{"tools", "install", "--help"},
                new String[]{"tools", "verify", "-h"},
                new String[]{"remote", "materialize", "--help"},
                new String[]{"remote", "index", "-h"},
                new String[]{"runtime", "import", "--help"},
                new String[]{"runtime", "sessions", "--help"},
                new String[]{"runtime", "report", "-h"},
                new String[]{"runtime", "symbol", "--help"},
                new String[]{"ide", "handshake", "--help"},
                new String[]{"ide", "program-graph", "--help"},
                new String[]{"ide", "hybrid-context", "-h"}));
        // The 17 team operations come from the table of TeamCommand, not from a copied list.
        for (String operation : TeamCommand.operations()) {
            invocations.add(new String[]{"team", operation, "--help"});
        }
        // Any command taking a positional argument answers before looking at it.
        for (String command : MinosCliRunner.statelessHelpCommands()) {
            invocations.add(new String[]{command, "operand", "--help"});
        }
        for (String[] invocation : invocations) {
            assertStatelessHelp(invocation);
        }
    }

    @Test
    void mcpAnswersHelpWithoutOpeningMinosHomeToo() throws Exception {
        assertStatelessHelp("mcp", "--help");
        assertStatelessHelp("mcp", "-h");
    }

    @Test
    void doctorHelpShowsTheUsageInsteadOfRunningTheDiagnostic() throws Exception {
        StringBuilder output = new StringBuilder();
        assertEquals(0, MinosLauncher.run(root.resolve("home"), new String[]{"doctor", "--help"}, output,
                new StringBuilder()));
        assertEquals(DoctorCommand.usage() + "\n", output.toString());
    }

    @Test
    void theCommandTableMatchesTheTopLevelUsage() {
        assertEquals(List.of(), helpDifferences(MinosCli.usage()), "add or remove these lines in MinosCli.USAGE");
    }

    /** {@code index-status} stays in the help: a longer name is not the line of {@code index}. */
    @Test
    void aCommandWithoutItsOwnLineIsNamed() {
        for (String line : List.of("index", "mcp", "explorer serve", "semantic projection")) {
            String usage = MinosCli.usage().replaceFirst("(?m)^  " + line + " {2,}.*\\R", "");
            assertNotEquals(MinosCli.usage(), usage, line + " has a line to remove");
            String missing = line.equals("explorer serve") ? "explorer" : line;
            assertEquals(List.of("accepted but without a line in the help: " + missing), helpDifferences(usage));
        }
    }

    @Test
    void aLineWithoutAnAcceptedCommandIsNamed() {
        String usage = MinosCli.usage().replaceFirst("(?m)^(  index) ( +)", "  no-such-command  Do nothing\n$1 $2");
        assertEquals(List.of("in the help but not accepted: no-such-command"), helpDifferences(usage));
    }

    @Test
    void theTopLevelHelpHasTheLinesOfTheLauncherCommandsWithoutOpeningMinosHome() {
        Path home = root.resolve("absent-home");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int exit = MinosLauncher.launch(new String[]{"--help"},
                Map.of(MinosLauncher.HOME_ENVIRONMENT_VARIABLE, home.toString()), new Properties(),
                new PrintStream(output, true, StandardCharsets.UTF_8),
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8),
                resolved -> {
                    throw new AssertionError("--help opened the application");
                }, MinosLauncher::run);
        assertEquals(0, exit);
        List<String> lines = commandLines(output.toString(StandardCharsets.UTF_8));
        assertTrue(lines.containsAll(List.of("mcp", "explorer serve", "semantic projection")), lines.toString());
        assertFalse(Files.exists(home), "--help opened MINOS_HOME");
    }

    /** The names of the command lines of a help: one or two words, then two spaces or more and a description. */
    private static List<String> commandLines(String usage) {
        return COMMAND_LINE.matcher(usage).results().map(line -> line.group(1)).toList();
    }

    /**
     * What separates the lines of a help from the public commands the CLI accepts, by first word;
     * {@code semantic projection}, an operation with its own command, needs its own line too.
     */
    private static List<String> helpDifferences(String usage) {
        List<String> lines = commandLines(usage);
        Set<String> accepted = new TreeSet<>(MinosCliRunner.statelessHelpCommands());
        accepted.addAll(MinosCliRunner.LAUNCHER_COMMANDS);
        Set<String> announced = new TreeSet<>();
        lines.forEach(line -> announced.add(line.split(" ")[0]));
        List<String> differences = new ArrayList<>();
        accepted.stream().filter(command -> !announced.contains(command))
                .forEach(command -> differences.add("accepted but without a line in the help: " + command));
        if (!lines.contains(SEMANTIC_PROJECTION)) {
            differences.add("accepted but without a line in the help: " + SEMANTIC_PROJECTION);
        }
        lines.stream().filter(line -> !accepted.contains(line.split(" ")[0]))
                .forEach(line -> differences.add("in the help but not accepted: " + line));
        return differences;
    }

    @Test
    void aLongHelpTokenAfterAKnownCommandIsAHelpRequestAtAnyPosition() {
        // Q22: --help beyond the third argument used to be an unknown option, after MINOS_HOME had been opened.
        assertTrue(MinosCliRunner.isStatelessHelpRequest(new String[]{"find-symbol", "p", "s", "--help"}));
        assertTrue(MinosCliRunner.isStatelessHelpRequest(new String[]{"team", "audit", "--limit", "5", "--help"}));
        assertTrue(MinosCliRunner.isStatelessHelpRequest(new String[]{"doctor", "--format", "--help"}));
        assertTrue(MinosCliRunner.isStatelessHelpRequest(new String[]{"find-symbol", "--help", "p", "s", "--limit", "5"}));
    }

    @Test
    void aHelpTokenOfAnUnknownCommandOrAShortHelpTokenAmongOtherArgumentsIsNotAHelpRequest() {
        // An unknown command is an ordinary (refused) invocation; -h keeps its positions because it can be a value.
        assertFalse(MinosCliRunner.isStatelessHelpRequest(new String[]{"unknown-command", "--help"}));
        assertFalse(MinosCliRunner.isStatelessHelpRequest(new String[]{"unknown-command", "x", "--help"}));
        assertFalse(MinosCliRunner.isStatelessHelpRequest(new String[]{"find-symbol", "p", "s", "-h"}));
        assertFalse(MinosCliRunner.isStatelessHelpRequest(new String[]{"project", "add", "work", "--name", "-h"}));
    }
}
