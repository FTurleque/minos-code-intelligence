package com.minos.app;

import com.minos.cli.McpLaunchRoute;
import com.minos.cli.McpToolSelection;

import java.nio.file.Path;

/**
 * Gives {@code com.minos.cli.MinosLauncher} the {@code minos mcp} route of the final assembly: the
 * {@link McpBackendRouter} (native MCP server or Docker transport), registered in
 * {@code META-INF/services/com.minos.cli.McpLaunchRoute} (ARCH-0068).
 */
public final class McpLaunchRouteProvider implements McpLaunchRoute {

    @Override
    public int run(Path home, McpToolSelection tools) throws Exception {
        return new McpBackendRouter().run(home, tools);
    }
}
