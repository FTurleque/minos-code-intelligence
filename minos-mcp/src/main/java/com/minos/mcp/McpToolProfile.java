package com.minos.mcp;

import com.minos.diagnostics.UsageException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;

/**
 * The tools that a session exposes, chosen once when the server starts. It shortens the catalogue; it is not an access
 * control: every tool is read-only, and the client chooses its own profile.
 */
public enum McpToolProfile {

    /** The complete catalogue. */
    ALL(Set.of()),
    /**
     * Find, understand and read the code, then measure an impact. Closed over the names its texts cite: a description,
     * a schema, a message or the server instructions never send a client to a tool that is not exposed.
     */
    CORE(Set.of(
            "minos_projects", "minos_snapshot_freshness", "minos_find_symbols", "minos_find_usages",
            "minos_find_callers", "minos_find_callees", "minos_find_implementations", "minos_symbol_context",
            "minos_source", "minos_hybrid_search", "minos_hybrid_context", "minos_related_tests",
            "minos_change_impact", "minos_impact", "minos_architecture"));

    private static final String OPTION = "--tools";
    /** The refusal of the server process; it never repeats what was received. */
    static final String USAGE = "the MCP server accepts no argument, or " + OPTION + " with one of: "
            + Arrays.stream(values()).map(McpToolProfile::value).collect(Collectors.joining(", "));

    private final Set<String> names;

    McpToolProfile(Set<String> names) {
        this.names = names;
    }

    /** Whether a tool of the catalogue belongs to this profile. */
    public boolean exposes(String toolName) {
        return this == ALL || names.contains(toolName);
    }

    /** The canonical text of this profile on a command line. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The exposed part of {@code catalogue}, in its order. */
    List<SyncToolSpecification> select(List<SyncToolSpecification> catalogue) {
        return catalogue.stream().filter(specification -> exposes(specification.tool().name())).toList();
    }

    /** Reads the arguments of the server process: none, or {@code --tools} and one accepted value. */
    static McpToolProfile fromArguments(String... arguments) {
        if (arguments.length == 0) return ALL;
        if (arguments.length == 2 && OPTION.equals(arguments[0])) {
            String value = arguments[1].toLowerCase(Locale.ROOT);
            for (McpToolProfile profile : values()) {
                if (profile.value().equals(value)) return profile;
            }
        }
        throw new UsageException(USAGE);
    }
}
