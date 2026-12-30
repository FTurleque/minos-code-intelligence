package com.minos.app;

import com.minos.cli.McpToolSelection;
import com.minos.mcp.McpToolProfile;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The CLI cannot depend on the MCP module: the assembly, which sees both, proves that each choice of the command line
 * has its list, under the same name and the same text.
 */
class McpToolSelectionParityTest {

    @Test
    void theChoicesOfTheCommandLineAreTheProfilesOfTheServer() {
        List<String> selections = Arrays.stream(McpToolSelection.values()).map(it -> it.name() + "=" + it.value()).toList();
        List<String> profiles = Arrays.stream(McpToolProfile.values()).map(it -> it.name() + "=" + it.value()).toList();

        assertEquals(List.of("ALL=all", "CORE=core"), selections);
        assertEquals(selections, profiles);
    }

    @Test
    void eachChoiceIsServedWithTheProfileOfTheSameName() {
        for (McpToolSelection selection : McpToolSelection.values()) {
            assertEquals(selection.name(), McpBackendRouter.profile(selection).name());
        }
    }
}
