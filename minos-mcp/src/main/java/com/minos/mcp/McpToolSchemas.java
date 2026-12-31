package com.minos.mcp;

import com.minos.application.GitActivityLimits;
import com.minos.application.semantic.DocumentSearchService;
import com.minos.impact.ChangeImpactRequest;

/** JSON Schema catalogue for the public MINOS MCP tools. */
final class McpToolSchemas {
    private static final String EXACTLY_ONE_SYMBOL_ARGUMENT = "Pass exactly one of symbolId and qualifiedName. ";

    private McpToolSchemas() {
    }

    static String projectSchema() {
        return objectSchema(projectProperty(), "\"project\"");
    }

    static String snapshotFreshnessSchema() {
        return objectSchema(
                projectProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\"");
    }

    static String moduleSchema() {
        return objectSchema(projectProperty() + "," + moduleProperty(), "\"project\",\"module\"");
    }

    static String architectureGraphSchema() {
        return objectSchema(
                projectProperty() + "," + moduleProperty() + "," +
                        "\"format\":{\"type\":\"string\",\"enum\":[\"json\",\"mermaid\",\"dot\"]}",
                "\"project\"");
    }

    static String relationSchema() {
        return objectSchema(
                projectProperty() + "," + symbolProperties() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\"");
    }

    static String symbolSearchSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," + commonSymbolProperties() +
                        ",\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\",\"query\"");
    }

    static String searchSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," + commonSymbolProperties() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":20}," +
                        "\"depth\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":3}," +
                        "\"usages\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":50}," +
                        "\"relationships\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":50}," +
                        "\"contextLines\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":50}," +
                        "\"maxTokens\":{\"type\":\"integer\",\"minimum\":256,\"maximum\":32768}," +
                        "\"includeSource\":{\"type\":\"boolean\"}",
                "\"project\",\"query\"");
    }

    static String symbolContextSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," + commonSymbolProperties() + "," +
                        "\"depth\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":3}," +
                        "\"contextLines\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":50}," +
                        "\"maxTokens\":{\"type\":\"integer\",\"minimum\":256,\"maximum\":32768}," +
                        "\"includeSource\":{\"type\":\"boolean\"}",
                "\"project\",\"query\"");
    }

    static String sourceSchema() {
        return objectSchema(
                projectProperty() + "," +
                        describedProperty("fileId", McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES,
                                "The fileId of a location returned by another tool, unchanged. ") + "," +
                        "\"startLine\":{\"type\":\"integer\",\"minimum\":1}," +
                        "\"endLine\":{\"type\":\"integer\",\"minimum\":1}," +
                        "\"maxTokens\":{\"type\":\"integer\",\"minimum\":256,\"maximum\":32768}",
                "\"project\",\"fileId\"");
    }

    static String gitActivitySchema() {
        return objectSchema(
                projectProperty() + "," +
                        integerProperty("days", GitActivityLimits.MAX_DAYS) + "," +
                        integerProperty("maxCommits", GitActivityLimits.MAX_COMMITS) + "," +
                        integerProperty("maxFiles", GitActivityLimits.MAX_FILES) + "," +
                        integerProperty("zoneDepth", GitActivityLimits.MAX_ZONE_DEPTH),
                "\"project\"");
    }

    static String impactSchema() {
        return objectSchema(
                projectProperty() + "," + symbolProperties() + "," +
                        "\"depth\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":32}," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10000}",
                "\"project\"");
    }

    static String changeImpactSchema() {
        return objectSchema(
                projectProperty() + "," +
                        "\"files\":{\"type\":\"array\",\"minItems\":1,\"maxItems\":" + ChangeImpactRequest.MAX_FILES + "," +
                        "\"description\":\"Changed files, relative to the project root with forward slashes, as a fileId "
                        + "returned by another tool. Omit it to analyze the files changed since the active snapshot was "
                        + "indexed.\"," +
                        "\"items\":" + stringType(McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES, null, "") + "}," +
                        integerProperty("depth", 32) + "," +
                        integerProperty("limit", 10_000),
                "\"project\"");
    }

    static String programGraphSchema() {
        return objectSchema(
                projectProperty() + "," +
                        "\"maxNodes\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10000}," +
                        "\"maxEdges\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":50000}",
                "\"project\"");
    }

    static String securitySchema() {
        return objectSchema(
                projectProperty() + "," + sourceNodeIdProperty() + "," +
                        "\"depth\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":32}," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\"");
    }

    static String semanticSearchSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}," +
                        "\"minimumScore\":{\"type\":\"number\",\"minimum\":-1,\"maximum\":1}",
                "\"project\",\"query\"");
    }

    static String hybridSearchSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":500}," +
                        "\"minimumScore\":{\"type\":\"number\",\"minimum\":0,\"maximum\":1}",
                "\"project\",\"query\"");
    }

    static String hybridContextSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," +
                        "\"maxDocuments\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":100}," +
                        "\"maxTokens\":{\"type\":\"integer\",\"minimum\":128,\"maximum\":65536}," +
                        "\"maxTokensPerDocument\":{\"type\":\"integer\",\"minimum\":32,\"maximum\":65536}",
                "\"project\",\"query\"");
    }

    static String documentSearchSchema() {
        return objectSchema(
                projectProperty() + "," + queryProperty() + "," +
                        "\"scope\":{\"type\":\"string\",\"enum\":[\"documentation\",\"configuration\"]}," +
                        integerProperty("limit", DocumentSearchService.MAX_RESULTS),
                "\"project\",\"query\",\"scope\"");
    }

    static String runtimeSessionsSchema() {
        return objectSchema(
                projectProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":128}",
                "\"project\"");
    }

    static String runtimeReportSchema() {
        return objectSchema(
                projectProperty() + "," + sessionIdProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\"");
    }

    static String runtimeSymbolSchema() {
        return objectSchema(
                projectProperty() + "," + symbolProperties() + "," + sessionIdProperty() + "," +
                        "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000}",
                "\"project\"");
    }

    static String emptySchema() {
        return objectSchema("", "");
    }

    static String teamWorkspaceSchema() {
        return objectSchema(
                stringProperty("workspaceId", McpArgumentBounds.HANDLE_MAX_UTF8_BYTES, "\"format\":\"uuid\"", ""),
                "\"workspaceId\"");
    }

    static String teamAuditSchema() {
        return objectSchema("\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":10000}", "");
    }

    private static String commonSymbolProperties() {
        return stringProperty("qualifiedName", McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES) + "," +
                stringProperty("kind", McpArgumentBounds.KIND_MAX_UTF8_BYTES) + "," +
                moduleProperty();
    }

    private static String projectProperty() {
        return stringProperty("project", McpArgumentBounds.PROJECT_REFERENCE_MAX_UTF8_BYTES);
    }

    private static String queryProperty() {
        return stringProperty("query", McpArgumentBounds.QUERY_MAX_UTF8_BYTES);
    }

    /**
     * The two ways to designate a symbol. Neither is listed in {@code required}: the server checks that exactly one is
     * present, and the descriptions say so, because clients render a {@code oneOf} poorly.
     */
    private static String symbolProperties() {
        return describedProperty("symbolId", McpArgumentBounds.SCIP_SYMBOL_ID_MAX_UTF8_BYTES,
                "Id of a symbol returned by minos_find_symbols. " + EXACTLY_ONE_SYMBOL_ARGUMENT) + "," +
                describedProperty("qualifiedName", McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES,
                        "Exact qualified name of one symbol of the project, not of a dependency. "
                                + EXACTLY_ONE_SYMBOL_ARGUMENT);
    }

    private static String sourceNodeIdProperty() {
        return stringProperty("sourceNodeId", McpArgumentBounds.SCIP_SYMBOL_ID_MAX_UTF8_BYTES);
    }

    private static String sessionIdProperty() {
        return stringProperty("sessionId", McpArgumentBounds.HANDLE_MAX_UTF8_BYTES);
    }

    private static String moduleProperty() {
        return stringProperty("module", McpArgumentBounds.MODULE_NAME_MAX_UTF8_BYTES);
    }

    private static String integerProperty(String name, int maximum) {
        return "\"" + name + "\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":" + maximum + "}";
    }

    private static String stringProperty(String name, int maxUtf8Bytes) {
        return stringProperty(name, maxUtf8Bytes, null, "");
    }

    /** A bounded string property whose description starts with {@code usage}, which needs no JSON escaping. */
    private static String describedProperty(String name, int maxUtf8Bytes, String usage) {
        return stringProperty(name, maxUtf8Bytes, null, usage);
    }

    private static String stringProperty(String name, int maxUtf8Bytes, String extraKeywords, String usage) {
        return "\"" + name + "\":" + stringType(maxUtf8Bytes, extraKeywords, usage);
    }

    /** The schema of one bounded string, as a property or as an element of an array. */
    private static String stringType(int maxUtf8Bytes, String extraKeywords, String usage) {
        return "{\"type\":\"string\","
                + (extraKeywords == null || extraKeywords.isBlank() ? "" : extraKeywords + ",")
                + "\"minLength\":1,"
                + "\"maxLength\":" + McpArgumentBounds.schemaMaxCharacters(maxUtf8Bytes) + ","
                + "\"description\":\"" + usage + "UTF-8 text; the server accepts at most " + maxUtf8Bytes
                + " UTF-8 bytes, which is fewer characters than maxLength when the value is not ASCII.\"}";
    }

    private static String objectSchema(String properties, String required) {
        return "{\"$schema\":\"https://json-schema.org/draft/2020-12/schema\"," +
                "\"type\":\"object\",\"properties\":{" + properties + "}," +
                (required.isEmpty() ? "" : "\"required\":[" + required + "],") +
                "\"additionalProperties\":false}";
    }
}
