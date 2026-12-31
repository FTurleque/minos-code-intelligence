package com.minos.mcp;

import com.minos.diagnostics.UsageException;

import java.util.List;
import java.util.Map;

/** Reads and bounds the arguments that several tools share; every refusal is a {@link UsageException}. */
final class McpToolArguments {

    /** Ends the description of every tool whose schema publishes {@code symbolId}. */
    static final String SYMBOL_ID_SOURCE =
            " Designate the symbol by symbolId, the id returned by minos_find_symbols, or by qualifiedName.";
    static final String ARG_SYMBOL_ID = "symbolId";
    static final String ARG_QUALIFIED_NAME = "qualifiedName";
    static final String ARG_LIMIT = "limit";
    static final String ARG_MODULE = "module";

    private McpToolArguments() {
    }

    static String requiredProject(Map<String, Object> args) {
        return required(args, "project", McpArgumentBounds.PROJECT_REFERENCE_MAX_UTF8_BYTES);
    }

    static String requiredQuery(Map<String, Object> args) {
        return required(args, "query", McpArgumentBounds.QUERY_MAX_UTF8_BYTES);
    }

    /** How a call designates its symbol: exactly one component is present. */
    record SymbolDesignation(String id, String qualifiedName) {
    }

    /** Reads exactly one of the two symbol arguments; a JSON {@code null} is an absent argument. */
    static SymbolDesignation symbolDesignation(Map<String, Object> args) {
        boolean byId = args.get(ARG_SYMBOL_ID) != null;
        if (byId == (args.get(ARG_QUALIFIED_NAME) != null)) {
            throw new UsageException("pass exactly one of symbolId and qualifiedName");
        }
        return byId
                ? new SymbolDesignation(
                        required(args, ARG_SYMBOL_ID, McpArgumentBounds.SCIP_SYMBOL_ID_MAX_UTF8_BYTES), null)
                : new SymbolDesignation(null, optionalQualifiedName(args));
    }

    /** The id to run the operation with; a name is looked up last, once every argument is known to be valid. */
    static String symbolId(MinosMcpBackend backend, String project, SymbolDesignation symbol) throws Exception {
        return symbol.id() != null ? symbol.id() : backend.symbolIdOf(project, symbol.qualifiedName());
    }

    static String optionalQualifiedName(Map<String, Object> args) {
        return optionalString(args, ARG_QUALIFIED_NAME, McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES);
    }

    static String optionalKind(Map<String, Object> args) {
        return optionalString(args, "kind", McpArgumentBounds.KIND_MAX_UTF8_BYTES);
    }

    static String optionalModule(Map<String, Object> args) {
        return optionalString(args, ARG_MODULE, McpArgumentBounds.MODULE_NAME_MAX_UTF8_BYTES);
    }

    static String required(Map<String, Object> args, String key, int maxUtf8Bytes) {
        Object value = args.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new UsageException("missing required MCP argument: " + key);
        }
        return bounded(key, text, maxUtf8Bytes);
    }

    static String optionalString(Map<String, Object> args, String key, int maxUtf8Bytes) {
        Object value = args.get(key);
        if (value == null) return null;
        if (!(value instanceof String text) || text.isBlank()) {
            throw new UsageException("MCP argument " + key + " must be a non-blank string");
        }
        return bounded(key, text, maxUtf8Bytes);
    }

    /** A list bounded in number and in length of each element; the number is checked first, before any element is read. */
    static List<String> optionalStrings(
            Map<String, Object> args, String key, int maxElements, int maxUtf8Bytes) {
        Object value = args.get(key);
        if (value == null) return null;
        String shape = "MCP argument " + key + " must be an array of non-blank strings";
        if (!(value instanceof List<?> elements)) throw new UsageException(shape);
        if (elements.isEmpty() || elements.size() > maxElements) {
            throw new UsageException("MCP argument " + key + " must hold between 1 and " + maxElements + " elements");
        }
        return elements.stream().map(element -> {
            if (!(element instanceof String text) || text.isBlank()) throw new UsageException(shape);
            return bounded(key, text, maxUtf8Bytes);
        }).toList();
    }

    /**
     * Never trusts the JSON Schema {@code maxLength} advertised to clients: a non-compliant or
     * hostile client can send a payload that ignores it entirely, so every semantically bounded
     * string argument is re-checked here in actual UTF-8 bytes before it reaches application code.
     */
    static String bounded(String key, String text, int maxUtf8Bytes) {
        if (exceedsUtf8Budget(text, maxUtf8Bytes)) {
            throw new UsageException(
                    "MCP argument " + key + " exceeds UTF-8 byte limit: " + maxUtf8Bytes);
        }
        return text;
    }

    static Integer optionalInteger(Map<String, Object> args, String key, int minimum, int maximum) {
        Object value = args.get(key);
        if (value == null) return null;
        if (!(value instanceof Number number)) throw new UsageException("MCP argument " + key + " must be an integer");
        double raw = number.doubleValue();
        int parsed = number.intValue();
        if (!Double.isFinite(raw) || raw != parsed) throw new UsageException("MCP argument " + key + " must be an integer");
        if (parsed < minimum || parsed > maximum) {
            throw new UsageException("MCP argument " + key + " must be between " + minimum + " and " + maximum);
        }
        return parsed;
    }

    static Double optionalDouble(Map<String, Object> args, String key, double minimum, double maximum) {
        Object value = args.get(key);
        if (value == null) return null;
        if (!(value instanceof Number number)) throw new UsageException("MCP argument " + key + " must be numeric");
        double parsed = number.doubleValue();
        if (!Double.isFinite(parsed) || parsed < minimum || parsed > maximum) {
            throw new UsageException("MCP argument " + key + " must be between " + minimum + " and " + maximum);
        }
        return parsed;
    }

    static boolean optionalBoolean(Map<String, Object> args, String key, boolean defaultValue) {
        Object value = args.get(key);
        if (value == null) return defaultValue;
        if (!(value instanceof Boolean flag)) throw new UsageException("MCP argument " + key + " must be a boolean");
        return flag;
    }

    static String stringValue(Object value, String defaultValue, String key, int maxUtf8Bytes) {
        if (value == null) return defaultValue;
        if (!(value instanceof String text) || text.isBlank()) {
            throw new UsageException("MCP argument " + key + " must be a non-blank string");
        }
        return bounded(key, text, maxUtf8Bytes);
    }

    /** Whether {@code value} takes more UTF-8 bytes than allowed, counted without encoding it. */
    static boolean exceedsUtf8Budget(String value, long maximumBytes) {
        long bytes = 0L;
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            int encoded;
            if (Character.isHighSurrogate(current)
                    && index + 1 < value.length()
                    && Character.isLowSurrogate(value.charAt(index + 1))) {
                encoded = 4;
                index++;
            } else if (Character.isSurrogate(current)) {
                encoded = 1;
            } else {
                encoded = current <= 0x7f ? 1 : current <= 0x7ff ? 2 : 3;
            }
            bytes += encoded;
            if (bytes > maximumBytes) return true;
        }
        return false;
    }
}
