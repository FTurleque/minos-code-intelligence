package com.minos.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One MCP session with the reduced catalogue, and the refusals of the server started on its own. */
class MinosMcpServerToolChoiceTest {

    @Test
    void aToolThatIsNotExposedIsRefusedWithoutCallingTheBackend() throws Exception {
        List<String> operations = new CopyOnWriteArrayList<>();
        MinosMcpBackend backend = recordingBackend(operations);

        try (Session session = new Session(backend, McpToolProfile.CORE)) {
            String refused = session.call(2, "minos_team_audit");
            assertTrue(refused.contains("\"error\":{"), refused);
            assertTrue(refused.contains("minos_team_audit"), refused);
            assertFalse(refused.contains("\"result\""), refused);
            assertEquals(List.of(), operations, "a tool that is not exposed must not reach the backend");

            String served = session.call(3, "minos_projects");
            assertTrue(served.contains("\"result\"") && served.contains("recorded"), served);
            assertEquals(List.of("projects"), operations);
        }
    }

    @Test
    void theSameToolIsServedByTheCompleteCatalogue() throws Exception {
        List<String> operations = new CopyOnWriteArrayList<>();

        try (Session session = new Session(recordingBackend(operations), McpToolProfile.ALL)) {
            String served = session.call(2, "minos_team_audit");

            assertTrue(served.contains("\"result\"") && served.contains("recorded"), served);
            assertEquals(List.of("teamAudit"), operations);
        }
    }

    @Test
    void theServerStartedWithAnInvalidChoiceExitsWithTheUsageCodeAndAnEmptyOutput(@TempDir Path root) throws Exception {
        for (List<String> arguments : List.of(List.of("--tools", "minimal"), List.of("--tools"), List.of("extra"))) {
            Path absentHome = root.resolve("absent").resolve("home");
            List<String> command = new java.util.ArrayList<>(List.of(javaExecutable(), "-cp",
                    System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                    MinosMcpServer.class.getName()));
            command.addAll(arguments);
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.environment().put("MINOS_HOME", absentHome.toString());
            Process process = builder.start();
            process.getOutputStream().close();
            assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the refused server did not end");
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);

            assertEquals(2, process.exitValue(), error);
            assertEquals("", output);
            assertTrue(error.contains("--tools with one of: all, core"), error);
            assertFalse(error.contains(root.toString()), error);
            assertFalse(Files.exists(absentHome.getParent()), "a usage error must not create MINOS_HOME");
        }
    }

    private static String javaExecutable() {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
    }

    /** Records the operation of each call; every operation answers the same JSON. */
    private static MinosMcpBackend recordingBackend(List<String> operations) {
        return (MinosMcpBackend) Proxy.newProxyInstance(MinosMcpBackend.class.getClassLoader(),
                new Class<?>[]{MinosMcpBackend.class}, (proxy, method, arguments) -> {
                    operations.add(method.getName());
                    return "{\"answer\":\"recorded\"}";
                });
    }

    /** A session over pipes: the real server and transport, without a process nor a MINOS home. */
    private static final class Session implements AutoCloseable {
        private final PipedOutputStream input = new PipedOutputStream();
        private final BufferedReader output;
        private final CompletableFuture<Void> server;

        Session(MinosMcpBackend backend, McpToolProfile profile) throws Exception {
            MinosMcpServer.EofAwareInputStream serverInput =
                    new MinosMcpServer.EofAwareInputStream(new PipedInputStream(input, 1 << 16));
            PipedInputStream clientInput = new PipedInputStream(1 << 20);
            OutputStream serverOutput = new PipedOutputStream(clientInput);
            output = new BufferedReader(new InputStreamReader(clientInput, StandardCharsets.UTF_8));
            server = CompletableFuture.runAsync(() -> {
                try {
                    MinosMcpServer.serve(serverInput,
                            new StdioServerTransportProvider(McpJsonDefaults.getMapper(), serverInput, serverOutput),
                            new MinosMcpTools(backend).specifications(), profile);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            send("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":"
                    + "\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"test\",\"version\":\"1\"}}}");
            receive();
            send("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
        }

        String call(int id, String tool) throws Exception {
            send("{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool
                    + "\",\"arguments\":{}}}");
            return receive();
        }

        private void send(String message) throws Exception {
            input.write((message + "\n").getBytes(StandardCharsets.UTF_8));
            input.flush();
        }

        private String receive() throws Exception {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return output.readLine();
                } catch (java.io.IOException exception) {
                    throw new java.io.UncheckedIOException(exception);
                }
            }).get(30, TimeUnit.SECONDS);
        }

        @Override
        public void close() throws Exception {
            input.close();
            server.get(30, TimeUnit.SECONDS);
        }
    }
}
