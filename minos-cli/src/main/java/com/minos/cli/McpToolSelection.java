package com.minos.cli;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The tools that one MCP session exposes, as {@code minos mcp --tools} names them. This module cannot depend on
 * {@code minos-mcp}, whose {@code McpToolProfile} holds the list behind each name: the assembly tests that both
 * enumerations agree.
 */
public enum McpToolSelection {

    /** The complete catalogue; what {@code minos mcp} exposes without the option. */
    ALL,
    /** The reduced catalogue. */
    CORE;

    /** The canonical text of this choice, the only form handed to another process. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The choice that {@code text} names, whatever its case, or nothing. */
    static Optional<McpToolSelection> of(String text) {
        String expected = text.toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(selection -> selection.value().equals(expected)).findFirst();
    }

    /** The accepted values, for a usage message. */
    static String accepted() {
        return Arrays.stream(values()).map(McpToolSelection::value).collect(Collectors.joining(", "));
    }
}
