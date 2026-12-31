package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.diagnostics.InternalFailureReporter;
import com.minos.application.resolution.ProjectResolver;
import com.minos.diagnostics.InternalFailureTrace;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.SnapshotMemoryExhaustedException;
import com.minos.diagnostics.SnapshotScratchSpaceExhaustedException;
import com.minos.output.json.DeterministicJson;
import com.minos.domain.registry.UnreadableRegistryException;
import com.minos.diagnostics.UsageException;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.minos.mcp.McpToolArguments.exceedsUtf8Budget;

/** MCP catalogue mapping protocol arguments directly to shared application services. */
public final class MinosMcpTools implements AutoCloseable {

    public static final int TOOL_COUNT = 37;
    public static final int MAX_RESULT_BYTES = 8 * 1024 * 1024;
    private static final String GENERIC_TOOL_ERROR = "error: MINOS tool execution failed";
    private static final String FAILURE_LOG_SUBJECT = "MCP tool execution failed";
    private static final String RESULT_BUDGET_ERROR =
            "error: MCP_RESULT_BUDGET_EXCEEDED; reduce limits or paginate the request";
    private static final String PROJECT_LISTING_HINT =
            "; call the minos_projects tool to list the registered projects";
    private static final int MAX_CLIENT_ERROR_CHARS = 240;
    private static final int MAX_ARGUMENT_NAME_CHARS = 64;
    private static final int MAX_CAUSE_DEPTH = 16;
    private static final System.Logger LOGGER = System.getLogger(MinosMcpTools.class.getName());

    private final MinosMcpBackend backend;
    private final MinosApplication ownedApplication;
    private final int maxResultBytes;
    private final InternalFailureReporter failureReporter;

    public MinosMcpTools(Path home) {
        Path normalizedHome = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
        try {
            this.ownedApplication = MinosApplication.open(normalizedHome);
            this.backend = new MinosApplicationMcpBackend(this.ownedApplication);
            this.maxResultBytes = MAX_RESULT_BYTES;
            this.failureReporter = new InternalFailureReporter(
                    "mcp", normalizedHome, System.getenv(), System.getProperties());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    MinosMcpTools(MinosMcpBackend backend) {
        this(backend, MAX_RESULT_BYTES);
    }

    MinosMcpTools(MinosMcpBackend backend, int maxResultBytes) {
        this(backend, maxResultBytes, InternalFailureReporter.withoutJournal("mcp"));
    }

    MinosMcpTools(MinosMcpBackend backend, InternalFailureReporter failureReporter) {
        this(backend, MAX_RESULT_BYTES, failureReporter);
    }

    MinosMcpTools(MinosMcpBackend backend, int maxResultBytes, InternalFailureReporter failureReporter) {
        this.backend = Objects.requireNonNull(backend, "backend");
        this.ownedApplication = null;
        if (maxResultBytes < 1) throw new IllegalArgumentException("maxResultBytes must be positive");
        this.maxResultBytes = maxResultBytes;
        this.failureReporter = Objects.requireNonNull(failureReporter, "failureReporter");
    }

    /** The catalogue: the families in the published order, each in its own order. */
    public List<SyncToolSpecification> specifications() {
        return Stream.of(
                        new McpProjectTools(backend).definitions(),
                        new McpSymbolTools(backend).definitions(),
                        new McpGitTools(backend).definitions(),
                        new McpAnalysisTools(backend).definitions(),
                        new McpRetrievalTools(backend).definitions(),
                        new McpTeamAndRuntimeTools(backend).definitions())
                .flatMap(List::stream)
                .map(this::specification)
                .toList();
    }

    private SyncToolSpecification specification(McpToolDefinition definition) {
        Tool tool = Tool.builder(definition.name(), McpJsonDefaults.getMapper(), definition.schema())
                .description(definition.description()).build();
        // The accepted keys are the published schema's own properties: no second list to keep in step.
        Set<String> schemaProperties = schemaProperties(tool);
        return SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> execute(
                        definition.name(), definition.invocation(), schemaProperties, arguments(request.arguments())))
                .build();
    }

    private static Set<String> schemaProperties(Tool tool) {
        return tool.inputSchema().get("properties") instanceof Map<?, ?> properties
                ? properties.keySet().stream().map(String::valueOf).collect(Collectors.toUnmodifiableSet())
                : Set.of();
    }

    private CallToolResult execute(
            String toolName, McpToolDefinition.Invocation invocation, Set<String> schemaProperties, Map<String, Object> arguments
    ) {
        try {
            rejectUnknownArguments(schemaProperties, arguments);
            String text = invocation.execute(arguments);
            String result = text == null ? "" : text.stripTrailing();
            if (exceedsUtf8Budget(result.isEmpty() ? "{}" : result, maxResultBytes)) {
                return toolError(RESULT_BUDGET_ERROR);
            }
            return CallToolResult.builder()
                    .content(List.of(TextContent.builder(result.isEmpty() ? "{}" : result).build()))
                    .build();
        } catch (DeterministicJson.OutputBudgetExceededException exception) {
            return toolError(RESULT_BUDGET_ERROR);
        } catch (ProjectResolver.ResolutionException exception) {
            return toolError("error: " + projectReferenceError(exception));
        } catch (UnreadableRegistryException exception) {
            // Its message only counts the unreadable entries and names the consequence: no path, no file content.
            return toolError("error: " + PublicErrorMessages.sanitize(exception.getMessage(), "registry entries are unreadable"));
        } catch (UsageException exception) {
            // Only an error that the caller can correct, raised on purpose, is reported as an argument error: any
            // other IllegalArgumentException is a defect inside a service and takes the internal route below.
            return toolError(clientError(toolName, exception));
        } catch (McpClientFailure.RegistryUnreadable | McpClientFailure.GitActivityUnreadable
                 | McpClientFailure.DocumentsUnsearchable exception) {
            // The client learns what could not be read, the operator finds the cause under the same reference.
            return toolError("error: " + exception.clientMessage()
                    + traceReference(toolName, exception.failure()));
        } catch (Exception exception) {
            if (exception instanceof McpClientFailure failure) {
                return toolError("error: " + failure.clientMessage());
            }
            String snapshotRefusal = snapshotLoadRefusal(exception);
            if (snapshotRefusal != null) {
                return toolError("error: " + snapshotRefusal);
            }
            return toolError(internalFailure(toolName, exception));
        }
    }

    /**
     * The public message shared with the CLI and the Java API (it does not echo a path or a secret), completed for a
     * reference that resolves to no single project by the tool that lists them: an MCP client cannot run the CLI.
     */
    private static String projectReferenceError(ProjectResolver.ResolutionException exception) {
        String message = exception.publicMessage();
        if (exception.code() == ProjectResolver.ErrorCode.INVALID_PROJECT_REFERENCE) return message;
        String withoutCommand = message.endsWith(ProjectResolver.LISTING_COMMAND_MENTION)
                ? message.substring(0, message.length() - ProjectResolver.LISTING_COMMAND_MENTION.length()) : message;
        return withoutCommand + PROJECT_LISTING_HINT;
    }

    private static CallToolResult toolError(String message) {
        return CallToolResult.builder()
                .content(List.of(TextContent.builder(message).build()))
                .isError(true)
                .build();
    }

    private String clientError(String toolName, UsageException exception) {
        if (exception.getCause() != null) return internalFailure(toolName, exception);
        String message = exception.getMessage();
        if (message == null || message.isBlank()) return "error: invalid MCP argument";
        String detail = message.replace('\r', ' ').replace('\n', ' ').trim();
        if (detail.length() > MAX_CLIENT_ERROR_CHARS) {
            detail = detail.substring(0, MAX_CLIENT_ERROR_CHARS);
        }
        if (PublicErrorMessages.looksSensitive(detail)) return internalFailure(toolName, exception);
        return detail.startsWith("error:") ? detail : "error: " + detail;
    }

    /**
     * Traces an opaque failure and returns the error the client receives: the generic text and the reference that ties
     * it to the stderr line and, when the private journal is on, to its entry. Never the message nor an argument.
     */
    private String internalFailure(String toolName, Exception exception) {
        return GENERIC_TOOL_ERROR + traceReference(toolName, exception);
    }

    private String traceReference(String toolName, Exception exception) {
        InternalFailureTrace trace = failureReporter.report(toolName, exception);
        LOGGER.log(System.Logger.Level.WARNING, trace.line(FAILURE_LOG_SUBJECT, "tool", toolName));
        return " (ref " + trace.reference() + ")";
    }

    /**
     * The public message of a snapshot view refused for lack of memory (AUD-PERF-15) or of scratch space
     * (AUD-PERF-09), carried by {@code failure} or one of its causes, or {@code null}: byte counts and the setting to
     * raise, no path, as the CLI renders it.
     */
    private static String snapshotLoadRefusal(Throwable failure) {
        SnapshotMemoryExhaustedException memory = causeOfType(failure, SnapshotMemoryExhaustedException.class);
        if (memory != null) {
            return PublicErrorMessages.sanitize(memory.getMessage(), SnapshotMemoryExhaustedException.MESSAGE_PREFIX);
        }
        SnapshotScratchSpaceExhaustedException scratch =
                causeOfType(failure, SnapshotScratchSpaceExhaustedException.class);
        return scratch == null ? null : PublicErrorMessages.sanitize(
                scratch.getMessage(), SnapshotScratchSpaceExhaustedException.MESSAGE_PREFIX);
    }

    private static <T extends Throwable> T causeOfType(Throwable failure, Class<T> type) {
        Throwable current = failure;
        for (int depth = 0; depth <= MAX_CAUSE_DEPTH && current != null; depth++) {
            if (type.isInstance(current)) return type.cast(current);
            if (current.getCause() == current) return null;
            current = current.getCause();
        }
        return null;
    }

    /**
     * Enforces the published {@code additionalProperties:false}: an argument that is not a schema property is refused
     * before the operation runs, so a misspelled option can never be served with its default. Only the first unknown
     * name (in natural order) is reported, bounded; a value is never read, rendered or logged.
     */
    private static void rejectUnknownArguments(Set<String> schemaProperties, Map<String, Object> arguments) {
        arguments.keySet().stream()
                .filter(key -> !schemaProperties.contains(key))
                .min(Comparator.naturalOrder())
                .ifPresent(key -> {
                    String shown = key.length() > MAX_ARGUMENT_NAME_CHARS
                            ? key.substring(0, MAX_ARGUMENT_NAME_CHARS) + "..." : key;
                    throw new UsageException("unknown MCP argument: " + shown);
                });
    }

    private static Map<String, Object> arguments(Map<String, Object> arguments) {
        return arguments == null ? Map.of() : arguments;
    }

    @Override
    public void close() throws IOException {
        if (ownedApplication != null) ownedApplication.close();
    }
}
