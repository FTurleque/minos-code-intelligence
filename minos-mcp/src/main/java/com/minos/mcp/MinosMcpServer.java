package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosHome;
import com.minos.diagnostics.UsageException;
import com.minos.runtime.MinosVersion;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;

/** The local MINOS MCP server on the STDIO transport. */
public final class MinosMcpServer {

    public static final String SERVER_NAME = "minos-code-intelligence";
    public static final String SERVER_VERSION = MinosVersion.current();
    public static final int MAX_INBOUND_MESSAGE_BYTES = 1024 * 1024;
    static final String INSTRUCTIONS =
            "MINOS answers questions about locally registered code projects. Start with minos_projects: it lists the "
                    + "identifiers and names that a project argument accepts. Every tool is read-only and every "
                    + "result is bounded. An empty list returned with limitations is not proof of absence.";
    private static final System.Logger LOGGER = System.getLogger(MinosMcpServer.class.getName());

    /** Same value as the usage error of the CLI, which this module cannot name. */
    private static final int USAGE_ERROR = 2;

    private MinosMcpServer() { }

    /** The entry point of the container: {@code --tools <all|core>}, or no argument for the complete catalogue. */
    public static void main(String[] arguments) {
        McpToolProfile profile;
        try {
            profile = McpToolProfile.fromArguments(arguments);
        } catch (UsageException refused) {
            LOGGER.log(System.Logger.Level.ERROR, McpToolProfile.USAGE);
            System.exit(USAGE_ERROR);
            return;
        }
        try {
            run(resolveHome(System.getenv(), System.getProperties()), profile);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            LOGGER.log(System.Logger.Level.ERROR,
                    "MINOS MCP bootstrap failed (type=" + exception.getClass().getName() + ")");
            System.exit(1);
        }
    }

    /** Compatibility entry point for a resolved MINOS home; this method owns the opened application. */
    public static void run(Path home) throws Exception {
        run(home, McpToolProfile.ALL);
    }

    private static void run(Path home, McpToolProfile profile) throws Exception {
        try (MinosApplication application = MinosApplication.open(Objects.requireNonNull(home, "home"))) {
            run(application, profile);
        }
    }

    /** Launches one MCP STDIO session on an already-composed application without taking its ownership. */
    public static void run(MinosApplication application) throws Exception {
        run(application, McpToolProfile.ALL);
    }

    /** Same session, limited to the tools that {@code profile} exposes. */
    public static void run(MinosApplication application, McpToolProfile profile) throws Exception {
        MinosApplication app = Objects.requireNonNull(application, "application");
        EofAwareInputStream stdin = new EofAwareInputStream(System.in);
        serve(stdin, new StdioServerTransportProvider(McpJsonDefaults.getMapper(), stdin, System.out),
                MinosMcpApplicationTools.specifications(app), profile);
    }

    /** Serves the exposed part of {@code catalogue} until {@code stdin} ends; the SDK refuses any other tool. */
    static void serve(EofAwareInputStream stdin, StdioServerTransportProvider transport,
                      List<SyncToolSpecification> catalogue, McpToolProfile profile) throws InterruptedException {
        McpSyncServer server = McpServer.sync(transport)
                .serverInfo(SERVER_NAME, SERVER_VERSION)
                .instructions(INSTRUCTIONS)
                .capabilities(ServerCapabilities.builder().tools(false).build())
                // The SDK's own input validator echoes every unknown property name unbounded, in the client response
                // and in its WARN log; MinosMcpTools enforces the published schema itself and bounds that name.
                .validateToolInputs(false)
                .tools(profile.select(catalogue))
                .build();
        try {
            stdin.awaitEnd();
        } finally {
            server.close();
        }
    }

    static Path resolveHome(Map<String, String> environment, Properties properties) {
        return MinosHome.resolve(environment, properties);
    }

    /**
     * Exposes the real STDIO end-of-input signal and rejects a newline-delimited MCP JSON-RPC
     * message before it can grow beyond the server-wide byte cap. Per-tool DTOs retain tighter
     * semantic bounds where appropriate.
     */
    static final class EofAwareInputStream extends FilterInputStream {
        private final CountDownLatch ended = new CountDownLatch(1);
        private int currentMessageBytes;

        EofAwareInputStream(InputStream input) {
            super(Objects.requireNonNull(input, "input"));
        }

        @Override
        public int read() throws IOException {
            try {
                int value = super.read();
                if (value < 0) {
                    ended.countDown();
                    return value;
                }
                account(value);
                return value;
            } catch (IOException exception) {
                ended.countDown();
                throw exception;
            }
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            try {
                int read = super.read(buffer, offset, length);
                if (read < 0) {
                    ended.countDown();
                    return read;
                }
                for (int index = offset; index < offset + read; index++) account(buffer[index] & 0xff);
                return read;
            } catch (IOException exception) {
                ended.countDown();
                throw exception;
            }
        }

        private void account(int value) throws IOException {
            if (value == '\n') {
                currentMessageBytes = 0;
                return;
            }
            if (currentMessageBytes >= MAX_INBOUND_MESSAGE_BYTES) {
                throw new IOException("MCP inbound message exceeds byte limit: " + MAX_INBOUND_MESSAGE_BYTES);
            }
            currentMessageBytes++;
        }

        @Override
        public void close() throws IOException {
            ended.countDown();
            super.close();
        }

        void awaitEnd() throws InterruptedException { ended.await(); }
    }
}
