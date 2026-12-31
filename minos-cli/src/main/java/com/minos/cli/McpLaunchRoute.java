package com.minos.cli;

import java.nio.file.Path;

/**
 * The entry point of {@code minos mcp}, provided by the final assembly ({@code minos-app}) and found by
 * {@code ServiceLoader} (ARCH-0068).
 *
 * <p>{@link MinosLauncher} lives in {@code minos-cli}, which cannot depend on {@code minos-mcp}: the MCP route (native
 * server or Docker transport) is registered by {@code minos-app} in
 * {@code META-INF/services/com.minos.cli.McpLaunchRoute}. The launcher calls it before any {@code MinosApplication} is
 * opened, with the resolved MINOS home, not opened either.</p>
 */
public interface McpLaunchRoute {

    /**
     * Runs {@code minos mcp} for this home and returns the exit code of the process.
     *
     * @param home  resolved MINOS home, not opened yet
     * @param tools tools that the session exposes; a route that cannot honour this choice fails
     * @return exit code
     * @throws Exception any failure, reported by the launcher without a path
     */
    int run(Path home, McpToolSelection tools) throws Exception;
}
