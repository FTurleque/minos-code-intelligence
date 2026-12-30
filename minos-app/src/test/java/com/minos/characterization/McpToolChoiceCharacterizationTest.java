package com.minos.characterization;

import com.minos.cli.MinosLauncher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bytes that {@code tools/list} publishes, read on the standard output of a real {@code minos mcp} process. The
 * golden holds the response line, with a line break added before each tool to keep a difference readable.
 */
class McpToolChoiceCharacterizationTest {

    private static final String LIST = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}";
    private static final String TOOL_START = "{\"name\":\"minos_";

    @Test
    void withoutTheOptionTheCompleteCatalogueIsUnchanged(@TempDir Path home) throws Exception {
        assertPublishes("mcp-tools-list.golden", home, "mcp");
        assertPublishes("mcp-tools-list.golden", home, "mcp", "--tools", "all");
    }

    @Test
    void theReducedCatalogueIsUnchangedAndKeepsTheEntriesOfTheCompleteOne(@TempDir Path home) throws Exception {
        assertPublishes("mcp-core-tools.golden", home, "mcp", "--tools", "core");

        List<String> complete = tools(exchange(home, LIST, "mcp"));
        List<String> reduced = tools(exchange(home, LIST, "mcp", "--tools", "core"));
        assertEquals(15, reduced.size());
        assertTrue(complete.containsAll(reduced), "an exposed tool has the same entry in both catalogues");
    }

    @Test
    void aToolOutsideTheReducedCatalogueIsUnknownToTheSession(@TempDir Path home) throws Exception {
        String refused = exchange(home, call("minos_team_audit"), "mcp", "--tools", "core");
        assertTrue(refused.contains("\"error\":{") && refused.contains("minos_team_audit"), refused);

        String served = exchange(home, call("minos_projects"), "mcp", "--tools", "core");
        assertTrue(served.contains("\"result\"") && !served.contains("\"isError\":true"), served);
    }

    private static String call(String tool) {
        return "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool
                + "\",\"arguments\":{}}}";
    }

    /** The text of each published tool, without the separator or the end of the response that follows it. */
    private static List<String> tools(String response) {
        return Arrays.stream(response.split(Pattern.quote(TOOL_START))).skip(1)
                .map(tool -> tool.replaceFirst("(,|]}})$", "")).toList();
    }

    private static void assertPublishes(String golden, Path home, String... arguments) throws Exception {
        String response = exchange(home, LIST, arguments);
        Golden.assertMatches(golden, response.replace(TOOL_START, "\n" + TOOL_START) + "\n");
    }

    /** Runs one session: the handshake, then {@code request}; returns the response line and checks a clean end. */
    private static String exchange(Path home, String request, String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of(javaExecutable(), "-cp",
                System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                MinosLauncher.class.getName()));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().put(MinosLauncher.HOME_ENVIRONMENT_VARIABLE, home.toString());
        Process process = builder.start();
        try (BufferedReader output = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            OutputStream input = process.getOutputStream();
            send(input, "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":"
                    + "\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"characterization\",\"version\":\"1\"}}}");
            receive(output);
            send(input, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
            send(input, request);
            String response = receive(output);
            input.close();
            assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the MCP session did not end with its input");
            assertEquals(0, process.exitValue());
            return response;
        } finally {
            process.destroyForcibly();
        }
    }

    private static void send(OutputStream input, String message) throws IOException {
        input.write((message + "\n").getBytes(StandardCharsets.UTF_8));
        input.flush();
    }

    private static String receive(BufferedReader output) throws Exception {
        String line = CompletableFuture.supplyAsync(() -> {
            try {
                return output.readLine();
            } catch (IOException exception) {
                throw new java.io.UncheckedIOException(exception);
            }
        }).get(60, TimeUnit.SECONDS);
        assertTrue(line != null, "the MCP session closed its output");
        return line;
    }

    private static String javaExecutable() {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
    }
}
