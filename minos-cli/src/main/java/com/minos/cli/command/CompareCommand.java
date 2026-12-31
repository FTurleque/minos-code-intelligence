package com.minos.cli.command;

import com.minos.application.SnapshotComparisonQuery;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.output.SnapshotComparisonRenderer;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

/** CLI adapter for the comparison of a retained snapshot with the active one. */
public final class CompareCommand {

    public static final String NAME = "compare";
    private static final String USAGE = """
            Usage: minos compare <project> [options]

            Shows the symbols added, removed, moved to another file or given another signature between an earlier
            index and the active one, and the files that changed. MINOS keeps the active index and the two before it.
            Finding differences is not a failure: the exit code is 0. The body of a method is not compared.

            Options:
              --from <snapshot>         Earlier snapshot to compare (default: the most recent one retained)
              --limit <1..1000>         Maximum entries of each list; the counts are never cut (default: 100)
              --format <text|json>      Output format (default: text)
              -h, --help                Show this help
            """.stripTrailing();

    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text("--format", "--from")
            .integer("--limit", 1, SnapshotComparisonQuery.MAX_LIMIT);

    private final SnapshotComparisonQuery query;

    public CompareCommand(SnapshotComparisonQuery query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse, NAME, options -> {
            output.append(SnapshotComparisonRenderer.render(
                    query.compare(options.project(), options.from(), options.limit()), options.format())).append('\n');
            return CliExitCodes.SUCCESS;
        });
    }

    public static String usage() {
        return USAGE;
    }

    private record Options(String project, Optional<String> from, int limit, SymbolOutputFormat format) {

        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            return new Options(project, Optional.ofNullable(options.text("--from")),
                    options.integer("--limit", SnapshotComparisonQuery.DEFAULT_LIMIT), options.format());
        }
    }
}
