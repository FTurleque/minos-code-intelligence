package com.minos.cli.support;

import com.minos.application.ProjectOperations;
import com.minos.application.diagnostics.InternalFailureReporter;
import com.minos.application.resolution.ProjectResolver;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.SnapshotMemoryExhaustedException;
import com.minos.diagnostics.SnapshotScratchSpaceExhaustedException;
import com.minos.domain.SymbolKind;
import com.minos.domain.registry.DegradedEntry;
import com.minos.domain.registry.UnreadableRegistryException;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared fail-closed skeleton for the option-parsing MINOS commands.
 *
 * <p>Every such command honours the same contract:</p>
 * <ul>
 *   <li>a lone {@code --help}/{@code -h} prints the usage and returns
 *       {@link CliExitCodes#SUCCESS};</li>
 *   <li>an argument list the command cannot parse prints {@code error: <message>} followed by the
 *       usage and returns {@link CliExitCodes#USAGE_ERROR};</li>
 *   <li>any failure raised while executing the parsed options prints {@code error: <report>} and
 *       returns {@link CliExitCodes#EXECUTION_ERROR}.</li>
 * </ul>
 *
 * <p>Only the parse step is allowed to answer {@code USAGE_ERROR}: a failure surfacing after the
 * options are accepted is an execution failure even when it is an {@link IllegalArgumentException},
 * which is why the two phases are caught separately.</p>
 */
public final class CliCommandSupport {

    private static final String REDACTED_DIAGNOSTIC = "internal diagnostic redacted";
    private static final String REFERENCE_LINE_PREFIX = "diagnostic reference: ";
    private static final String UNKNOWN_COMMAND = "command";
    private static final Pattern USAGE_COMMAND = Pattern.compile("^Usage: minos ([a-z][a-z0-9-]*)");
    private static final int MAX_CAUSE_DEPTH = 16;

    /** The reporter of the running process; the launcher binds one per run, a bare call has no journal. */
    private static final AtomicReference<InternalFailureReporter> INTERNAL_FAILURE_REPORTER =
            new AtomicReference<>(InternalFailureReporter.withoutJournal("cli"));

    private CliCommandSupport() {
    }

    /** Binds the reporter that traces the execution failures of the commands run next (the launcher's, per run). */
    public static void useInternalFailureReporter(InternalFailureReporter reporter) {
        INTERNAL_FAILURE_REPORTER.set(Objects.requireNonNull(reporter, "reporter"));
    }

    /** Drops the bound reporter: execution failures are no longer traced. */
    public static void clearInternalFailureReporter() {
        INTERNAL_FAILURE_REPORTER.set(InternalFailureReporter.withoutJournal("cli"));
    }

    /**
     * Traces an execution failure when the private diagnostic journal is on and returns the line that gives the
     * reference of its entry, or {@code null}: with the journal off, or for an error that is public and expected (an
     * unknown project, an unreadable registry, a memory refusal), nothing is traced and the output is unchanged.
     */
    public static String traceExecutionFailure(String operation, Throwable failure) {
        InternalFailureReporter reporter = INTERNAL_FAILURE_REPORTER.get();
        if (!reporter.journalEnabled() || isKnownPublicError(failure)) return null;
        return REFERENCE_LINE_PREFIX + reporter.report(operation, failure).reference();
    }

    private static boolean isKnownPublicError(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; depth <= MAX_CAUSE_DEPTH && current != null; depth++) {
            if (current instanceof ProjectResolver.ResolutionException
                    || current instanceof UnreadableRegistryException
                    || current instanceof SnapshotMemoryExhaustedException
                    || current instanceof SnapshotScratchSpaceExhaustedException) {
                return true;
            }
            if (current.getCause() == current) return false;
            current = current.getCause();
        }
        return false;
    }

    private static String operationOf(String usage) {
        Matcher matcher = USAGE_COMMAND.matcher(usage);
        return matcher.find() ? matcher.group(1) : UNKNOWN_COMMAND;
    }

    /**
     * The JSON object of an import outcome, shared by {@code import-scip} and {@code index}: the keys and their
     * order are decided here once. {@code diagnostic} is the already redacted diagnostic.
     */
    public static Map<String, Object> importResultMap(ProjectOperations.IndexImportResult result, String diagnostic) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("projectId", result.projectId());
        map.put("snapshotId", result.snapshotId());
        map.put("providerId", result.providerId());
        map.put("providerVersion", result.providerVersion());
        map.put("normalizedSymbolCount", result.normalizedSymbolCount());
        map.put("occurrenceCount", result.occurrenceCount());
        map.put("relationshipCount", result.relationshipCount());
        map.put("relatedTestRelationshipCount", result.relatedTestRelationshipCount());
        map.put("unresolvedOccurrenceCount", result.unresolvedOccurrenceCount());
        map.put("unresolvedRelationshipCount", result.unresolvedRelationshipCount());
        map.put("completedAt", result.completedAt());
        map.put("commitStatus", result.commitStatus().name());
        map.put("diagnostic", diagnostic);
        return map;
    }

    @FunctionalInterface
    public interface OptionsParser<O> {
        O parse(String[] arguments);
    }

    @FunctionalInterface
    public interface CommandBody<O> {
        int execute(O options) throws Exception;
    }

    /** Renders the text placed after {@code "error: "} when the command body fails. */
    @FunctionalInterface
    public interface FailureReporter<O> {
        String describe(O options, Exception failure);
    }

    public static <O> int run(
            String[] arguments,
            Appendable output,
            Appendable error,
            String usage,
            OptionsParser<O> parser,
            FailureReporter<O> failureReporter,
            CommandBody<O> body
    ) throws IOException {
        if (arguments.length == 1 && isHelp(arguments[0])) {
            output.append(usage).append('\n');
            return CliExitCodes.SUCCESS;
        }
        O options;
        try {
            options = parser.parse(arguments);
        } catch (IllegalArgumentException exception) {
            error.append("error: ").append(exception.getMessage()).append('\n').append(usage).append('\n');
            return CliExitCodes.USAGE_ERROR;
        }
        try {
            return body.execute(options);
        } catch (LazyApplication.OpenFailure openFailure) {
            // MINOS_HOME could not be opened: not a failure of this command, the launcher reports it as before.
            throw openFailure;
        } catch (Exception exception) {
            error.append("error: ").append(failureReporter.describe(options, exception)).append('\n');
            String reference = traceExecutionFailure(operationOf(usage), exception);
            if (reference != null) error.append(reference).append('\n');
            return CliExitCodes.EXECUTION_ERROR;
        }
    }

    /** Variant for commands whose failure line is a fixed {@code <label> failed: <message>}. */
    public static <O> int run(
            String[] arguments,
            Appendable output,
            Appendable error,
            String usage,
            OptionsParser<O> parser,
            String label,
            CommandBody<O> body
    ) throws IOException {
        return run(arguments, output, error, usage, parser,
                (options, exception) -> label + " failed: " + failureMessage(exception), body);
    }

    /** Failure line {@code <label> failed: <message>} reporting the originating cause of nested runtime wrappers. */
    public static <O> FailureReporter<O> reportingCause(String label) {
        return (options, exception) -> label + " failed: " + failureMessage(unwrapRuntime(exception));
    }

    /** An already available collaborator as a supplier, for the commands that also accept a deferred one. */
    public static <T> Supplier<T> constant(T value, String name) {
        Objects.requireNonNull(value, name);
        return () -> value;
    }

    public static boolean isHelp(String value) {
        return "--help".equals(value) || "-h".equals(value);
    }

    /** Whether {@code value} can be an operand: not blank and not starting with a dash (it would be an option). */
    public static boolean isOperand(String value) {
        return value != null && !value.isBlank() && !value.startsWith("-");
    }

    public static String operand(String value, String name) {
        if (!isOperand(value)) {
            throw new IllegalArgumentException("invalid <" + name + "> operand");
        }
        return value;
    }

    /** The symbol kind named by a {@code --kind} value (case-insensitive, {@code -} for {@code _}); {@code null} when absent. */
    public static SymbolKind symbolKind(String value) {
        if (value == null) {
            return null;
        }
        try {
            return SymbolKind.valueOf(value.toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("unsupported symbol kind: " + value, exception);
        }
    }

    /**
     * The one failure line of the CLI. A message may copy a value read from a damaged file, so the control
     * sequences that a terminal would execute are replaced by the same rule as a degraded entry ({@link DegradedEntry#printable}).
     */
    public static String failureMessage(Throwable failure) {
        if (failure instanceof ProjectResolver.ResolutionException resolution) {
            // One public message for a project reference, shared with the Java API and the MCP server.
            return DegradedEntry.printable(resolution.publicMessage());
        }
        return DegradedEntry.printable(
                PublicErrorMessages.sanitize(failure.getMessage(), failure.getClass().getSimpleName()));
    }

    /**
     * The one rule for a diagnostic written on a public output: no path or secret ({@link PublicErrorMessages}) and
     * no control sequence that a terminal would execute ({@link DegradedEntry#printable}, as {@link #failureMessage}).
     */
    public static String publicDiagnostic(String diagnostic) {
        return diagnostic == null
                ? null
                : DegradedEntry.printable(PublicErrorMessages.sanitize(diagnostic, REDACTED_DIAGNOSTIC));
    }

    /**
     * The name of a project as a text output shows it: a name is free text, so it is written with no control sequence
     * nor line break ({@link DegradedEntry#printable}, as {@link #failureMessage}). JSON keeps the original value.
     */
    public static String printableProjectName(String projectName) {
        return DegradedEntry.printable(projectName);
    }

    public static List<String> publicDiagnostics(List<String> diagnostics) {
        return List.copyOf(diagnostics).stream().map(CliCommandSupport::publicDiagnostic).toList();
    }

    public static Throwable unwrapRuntime(Throwable failure) {
        Throwable effective = failure;
        while (effective instanceof RuntimeException && effective.getCause() != null) {
            effective = effective.getCause();
        }
        return effective;
    }
}
