package com.minos.cli;

import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Supplier;

/**
 * The command line of {@code minos mcp}: its usage, its option and its refusals. The server itself is not in this
 * module: a valid command is handed to the registered {@link McpLaunchRoute}.
 */
final class McpCommandLine {

    static final String NAME = "mcp";

    static final String USAGE = """
            Usage: minos mcp [--tools <all|core>]

            Starts the MINOS MCP server on standard input/output.

            Options:
              --tools <all|core>   Tools that the session exposes. Default: all, the complete catalogue.
                                   core exposes a shorter list; it protects nothing.

            Exit codes:
              0  the session ended
              1  execution error, or a container too old to choose its tools
              2  usage error
            """.stripTrailing();

    private static final String TOOLS = "--tools";

    private McpCommandLine() {
    }

    static boolean matches(String[] arguments) {
        return arguments.length >= 1 && NAME.equals(arguments[0]);
    }

    /** Runs {@code minos mcp ...} through the route registered by the assembly. */
    static int run(String[] arguments, Path home, Appendable error) throws Exception {
        return run(arguments, home, error, McpLaunchRoutes::resolve);
    }

    /**
     * Parses the command, then hands it to the route. A usage error never resolves the route: {@code MINOS_HOME} is
     * not opened, Docker is not started and nothing is written on the standard output, reserved to the protocol.
     */
    static int run(String[] arguments, Path home, Appendable error, Supplier<McpLaunchRoute> route) throws Exception {
        McpToolSelection tools;
        try {
            String value = CliOptions.spec().text(TOOLS).scope("mcp ").parse(arguments, 1).text(TOOLS);
            tools = value == null ? McpToolSelection.ALL : McpToolSelection.of(value).orElseThrow(() ->
                    new IllegalArgumentException("unsupported value for " + TOOLS));
        } catch (IllegalArgumentException usage) {
            return usageError(error, usage.getMessage() + " (accepted values of " + TOOLS + ": "
                    + McpToolSelection.accepted() + ")");
        }
        return route.get().run(home, tools);
    }

    private static int usageError(Appendable error, String message) throws IOException {
        error.append("error: ").append(message).append(System.lineSeparator())
                .append(USAGE).append(System.lineSeparator());
        return CliExitCodes.USAGE_ERROR;
    }
}
