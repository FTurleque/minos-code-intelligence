package com.minos.mcp;

import com.minos.diagnostics.UsageException;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The reduced catalogue: its exact list, and the rule that none of its texts names a tool it leaves out. */
class McpToolProfileTest {

    /** The public contract, written a second time on purpose: a change of the list must be a decision. */
    private static final List<String> CORE = List.of(
            "minos_projects", "minos_find_symbols", "minos_snapshot_freshness", "minos_find_usages",
            "minos_find_implementations", "minos_find_callers", "minos_find_callees", "minos_symbol_context",
            "minos_source", "minos_architecture", "minos_related_tests", "minos_impact", "minos_change_impact",
            "minos_hybrid_search", "minos_hybrid_context");
    private static final Pattern TOOL_NAME = Pattern.compile("\\bminos_[a-z0-9_]+");
    /** The name of a declared tool and the literal of its description. */
    private static final Pattern DECLARATION = Pattern.compile(
            "\\btool\\(\\s*\"minos_[a-z0-9_]+\",\\s*\"(?:[^\"\\\\]++|\\\\.)*+\"");

    private final List<SyncToolSpecification> catalogue = new MinosMcpTools(unusedBackend()).specifications();

    @Test
    void coreIsExactlyTheDocumentedListAndAllLeavesTheCatalogueUnchanged() {
        assertEquals(15, CORE.size());
        assertEquals(new TreeSet<>(CORE), new TreeSet<>(names(McpToolProfile.CORE.select(catalogue))));
        assertEquals(CORE.size(), McpToolProfile.CORE.select(catalogue).size());
        assertEquals(catalogue, McpToolProfile.ALL.select(catalogue));
        assertEquals(MinosMcpTools.TOOL_COUNT, catalogue.size());
    }

    @Test
    void anExposedToolIsTheVeryEntryOfTheCompleteCatalogue() {
        List<SyncToolSpecification> expected = catalogue.stream()
                .filter(specification -> CORE.contains(specification.tool().name())).toList();

        assertEquals(expected, McpToolProfile.CORE.select(catalogue));
    }

    @Test
    void theDescriptionsTheSchemasAndTheInstructionsOnlyNameExposedTools() throws Exception {
        Set<String> cited = new TreeSet<>(toolNames(MinosMcpServer.INSTRUCTIONS));
        assertEquals(Set.of("minos_projects"), cited);
        for (SyncToolSpecification specification : McpToolProfile.CORE.select(catalogue)) {
            Set<String> names = toolNames(McpJsonDefaults.getMapper().writeValueAsString(specification.tool()));
            assertTrue(names.remove(specification.tool().name()), "the tool itself is read: " + names);
            cited.addAll(names);
        }

        assertEquals(Set.of("minos_find_symbols", "minos_projects"), cited);
        assertTrue(cited.stream().allMatch(McpToolProfile.CORE::exposes), cited.toString());
    }

    /**
     * A message of a tool is written outside the name and the description of a declaration, which the published
     * catalogue proves above: every other tool name in the sources of the package is part of a text that a client can
     * read, except in the profile itself and in the probe of the installation.
     */
    @Test
    void theMessagesOnlyNameExposedTools() throws Exception {
        Set<String> cited = new TreeSet<>();
        int declared = 0;
        for (Path source : sources()) {
            String text = Files.readString(source);
            String file = source.getFileName().toString();
            if (Set.of("McpToolProfile.java", "MinosMcpHandshakeProbe.java").contains(file)) {
                continue;
            }
            Matcher declarations = DECLARATION.matcher(text);
            declared += (int) declarations.results().count();
            cited.addAll(toolNames(declarations.replaceAll("tool(")));
        }

        assertEquals(MinosMcpTools.TOOL_COUNT, declared, "each declaration is recognized");
        assertEquals(Set.of("minos_find_symbols", "minos_projects"), cited);
        assertTrue(cited.stream().allMatch(McpToolProfile.CORE::exposes), cited.toString());
    }

    @Test
    void theArgumentsOfTheServerAreNoneOrOneAcceptedValue() {
        assertEquals(McpToolProfile.ALL, McpToolProfile.fromArguments());
        assertEquals(McpToolProfile.ALL, McpToolProfile.fromArguments("--tools", "all"));
        assertEquals(McpToolProfile.CORE, McpToolProfile.fromArguments("--tools", "core"));
        assertEquals(McpToolProfile.CORE, McpToolProfile.fromArguments("--tools", "CORE"), "the case does not matter");
        for (String[] invalid : new String[][] {{"--tools"}, {"core"}, {"--tools", "minimal"}, {"--tools", ""},
                {"--profile", "core"}, {"--tools", "core", "--tools", "core"}, {"--tools", "core", "extra"}}) {
            UsageException refused = assertThrows(UsageException.class, () -> McpToolProfile.fromArguments(invalid),
                    String.join(" ", invalid));

            assertEquals("the MCP server accepts no argument, or --tools with one of: all, core", refused.getMessage());
        }
    }

    @Test
    void aToolOutsideTheListIsNotExposed() {
        assertFalse(McpToolProfile.CORE.exposes("minos_team_audit"));
        assertFalse(McpToolProfile.CORE.exposes("minos_search_documents"));
        assertTrue(McpToolProfile.CORE.exposes("minos_projects"));
        assertTrue(McpToolProfile.ALL.exposes("minos_team_audit"));
    }

    private static List<String> names(List<SyncToolSpecification> specifications) {
        return specifications.stream().map(specification -> specification.tool().name()).toList();
    }

    private static Set<String> toolNames(String text) {
        Set<String> names = new TreeSet<>();
        Matcher matcher = TOOL_NAME.matcher(text);
        while (matcher.find()) names.add(matcher.group());
        return names;
    }

    /** The sources of the package, whether the tests run from the module or from the root of the reactor. */
    private static List<Path> sources() throws IOException {
        for (String base : List.of("src/main/java/com/minos/mcp", "minos-mcp/src/main/java/com/minos/mcp")) {
            if (Files.isDirectory(Path.of(base))) {
                try (Stream<Path> files = Files.list(Path.of(base))) {
                    return files.filter(path -> path.toString().endsWith(".java")).sorted().toList();
                }
            }
        }
        throw new IllegalStateException("the sources of com.minos.mcp are not found");
    }

    private static MinosMcpBackend unusedBackend() {
        return (MinosMcpBackend) Proxy.newProxyInstance(MinosMcpBackend.class.getClassLoader(),
                new Class<?>[]{MinosMcpBackend.class}, (proxy, method, arguments) -> {
                    throw new AssertionError("the catalogue called " + method.getName());
                });
    }
}
