package com.minos.mcp;

import java.util.Map;
import java.util.Objects;

/** One tool of the catalogue, as its family declares it: what {@code tools/list} publishes and what a call runs. */
record McpToolDefinition(String name, String description, String schema, Invocation invocation) {

    McpToolDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(schema, "schema");
        Objects.requireNonNull(invocation, "invocation");
    }

    static McpToolDefinition tool(String name, String description, String schema, Invocation invocation) {
        return new McpToolDefinition(name, description, schema, invocation);
    }

    /** Runs the tool on arguments whose names the published schema accepts. */
    @FunctionalInterface
    interface Invocation {
        String execute(Map<String, Object> arguments) throws Exception;
    }
}
