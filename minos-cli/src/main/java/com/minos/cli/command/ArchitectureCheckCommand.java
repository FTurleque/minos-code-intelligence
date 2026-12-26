package com.minos.cli.command;

import com.minos.architecture.ArchitectureCheckReport;
import com.minos.architecture.ArchitectureCheckReport.Verdict;
import com.minos.architecture.ArchitectureRulesException;
import com.minos.architecture.ArchitectureRulesReader;
import com.minos.architecture.ProjectArchitectureCheckQuery;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.output.ArchitectureCheckResultRenderer;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Objects;

/** CLI adapter for the check of a module graph against the rules file of the operator. */
public final class ArchitectureCheckCommand {

    public static final String NAME = "architecture-check";
    private static final String USAGE = """
            Usage: minos architecture-check <project> --rules <file> [options]

            Checks the module graph of the active index against the rules that you give. MINOS looks for no rules
            file by itself. Exits with 1 when a rule is broken: the report is then on the standard output.
            No violation observed is not a proof: the report repeats the limitations of the graph.

            Rules file (JSON, version 1; any other key is refused):
              {"version": 1, "forbidden": [{"from": "<module path>", "to": "<module path>"}], "acyclic": true}
              A module path is the relativePath of `minos architecture <project> --format json`.

            Options:
              --rules <file>            Rules file (required)
              --format <text|json>      Output format (default: text)
              -h, --help                Show this help
            """.stripTrailing();

    private static final CliOptions.Spec OPTIONS = CliOptions.spec().text("--rules", "--format");

    private final ProjectArchitectureCheckQuery query;

    public ArchitectureCheckCommand(ProjectArchitectureCheckQuery query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                (options, failure) -> NAME + " failed: " + message(failure),
                options -> {
                    // The rules are read first: a malformed file never opens the storage.
                    ArchitectureCheckReport report =
                            query.checkArchitecture(options.project(), ArchitectureRulesReader.read(options.rules()));
                    output.append(ArchitectureCheckResultRenderer.render(report, options.format())).append('\n');
                    return report.verdict() == Verdict.VIOLATIONS ? CliExitCodes.EXECUTION_ERROR : CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    private static String message(Exception failure) {
        return failure instanceof ArchitectureRulesException refused
                ? CliCommandSupport.publicDiagnostic(refused.publicMessage())
                : CliCommandSupport.failureMessage(failure);
    }

    private record Options(String project, Path rules, SymbolOutputFormat format) {

        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            String rules = options.text("--rules");
            if (rules == null) {
                throw new IllegalArgumentException("missing required option --rules");
            }
            return new Options(project, path(rules), options.format());
        }

        /** The message of {@link InvalidPathException} repeats the value: a path never reaches an error line. */
        private static Path path(String value) {
            try {
                if (!value.isBlank()) {
                    return Path.of(value);
                }
            } catch (InvalidPathException invalid) {
                // Refused below, without the value.
            }
            throw new IllegalArgumentException("--rules is not a file path");
        }
    }
}
