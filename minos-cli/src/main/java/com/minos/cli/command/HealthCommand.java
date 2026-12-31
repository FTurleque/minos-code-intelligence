package com.minos.cli.command;

import com.minos.application.GitActivityLimits;
import com.minos.application.ProjectHealthQuery;
import com.minos.application.ProjectHealthQuery.HealthRequest;
import com.minos.architecture.ArchitectureRules;
import com.minos.architecture.ArchitectureRulesReader;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.output.ProjectHealthRenderer;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** CLI adapter for the facts of a project on one page: cycles, broken rules, changed modules and freshness. */
public final class HealthCommand {

    public static final String NAME = "health";
    private static final String USAGE = """
            Usage: minos health <project> [options]

            Shows on one page the cycles between modules, the forbidden dependencies observed, the modules that
            changed the most and, on demand, whether the index is up to date. These are facts side by side: there is
            no score and no verdict, and the exit code is 0 even with a cycle or a broken rule. To fail a build, use
            `minos architecture-check`. A section that cannot be computed says why; the others are still shown.

            Options:
              --rules <file>            Rules file, in the format of `minos architecture-check` (default: none)
              --freshness               Also compare the files with the index; it reads every file of the project
              --days <1..3650>          Git history window in days (default: 30)
              --format <text|json>      Output format (default: text)
              -h, --help                Show this help
            """.stripTrailing();

    private static final ArchitectureRules NO_RULES = new ArchitectureRules(List.of(), false);
    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text(RulesOption.NAME, "--format")
            .flag("--freshness")
            .integer("--days", 1, GitActivityLimits.MAX_DAYS);

    private final ProjectHealthQuery query;

    public HealthCommand(ProjectHealthQuery query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                (options, failure) -> NAME + " failed: " + RulesOption.failureMessage(failure),
                options -> {
                    // The rules are read first: a malformed file never opens the storage.
                    ArchitectureRules rules = options.rules().map(ArchitectureRulesReader::read).orElse(NO_RULES);
                    output.append(ProjectHealthRenderer.render(query.health(options.project(),
                            new HealthRequest(rules, options.days(), options.freshness())),
                            options.format())).append('\n');
                    return CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    private record Options(String project, Optional<Path> rules, int days, boolean freshness,
                           SymbolOutputFormat format) {

        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            return new Options(project, Optional.ofNullable(options.text(RulesOption.NAME)).map(RulesOption::path),
                    options.integer("--days", GitActivityLimits.DEFAULT_DAYS), options.has("--freshness"),
                    options.format());
        }
    }
}
