package com.minos.cli.command;

import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.impact.ChangeImpactReport;
import com.minos.impact.ChangeImpactRequest;
import com.minos.impact.ChangedFilesUnavailableException;
import com.minos.impact.ProjectChangeImpactQuery;
import com.minos.output.ChangeImpactResultRenderer;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** CLI adapter for the impact of a set of changed files. */
public final class ChangeImpactCommand {

    public static final String NAME = "change-impact";
    private static final String USAGE = """
            Usage: minos change-impact <project> [options]

            Estimates the potential impact of changed files: every symbol of a file is a starting point.
            Without --files, compares the whole project tree with the index: this can take tens of seconds.

            Options:
              --files <id[,id...]>      Changed files, relative to the project root (1..500)
              --depth <1..32>           Maximum propagation depth (default: 4)
              --limit <1..10000>        Maximum impacted symbols, and maximum related tests (default: 200)
              --format <text|json>      Output format (default: text)
              -h, --help                Show this help
            """.stripTrailing();

    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text("--format", "--files")
            .integer("--depth", 1, 32)
            .integer("--limit", 1, 10_000);

    private final ProjectChangeImpactQuery query;

    public ChangeImpactCommand(ProjectChangeImpactQuery query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                (options, failure) -> NAME + " failed: " + CliCommandSupport.failureMessage(failure)
                        + (failure instanceof ChangedFilesUnavailableException
                                ? "; name the changed files with --files" : ""),
                options -> {
                    ChangeImpactReport report = query.analyzeChangeImpact(options.project(), options.request());
                    output.append(ChangeImpactResultRenderer.render(report, options.format())).append('\n');
                    return CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    private record Options(String project, ChangeImpactRequest request, SymbolOutputFormat format) {

        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            // The limit keeps the empty elements of the list, so that the request refuses them.
            Optional<List<String>> files =
                    Optional.ofNullable(options.text("--files")).map(value -> List.of(value.split(",", -1)));
            return new Options(project, new ChangeImpactRequest(files,
                    options.integer("--depth", ChangeImpactRequest.DEFAULT_MAX_DEPTH),
                    options.integer("--limit", ChangeImpactRequest.DEFAULT_MAX_RESULTS)), options.format());
        }
    }
}
