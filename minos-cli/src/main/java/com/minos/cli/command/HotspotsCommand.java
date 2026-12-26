package com.minos.cli.command;

import com.minos.application.GitActivityLimits;
import com.minos.application.ProjectHotspotQuery;
import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.domain.git.ActivityQuery;
import com.minos.output.HotspotResultRenderer;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** CLI adapter for the Git activity of each module of a project, next to its centrality. */
public final class HotspotsCommand {

    public static final String NAME = "hotspots";
    private static final String USAGE = """
            Usage: minos hotspots <project> [options]

            Shows, for each module, how often its files changed (a Git fact) next to how much the other modules
            depend on it (a derivation). Activity is not importance: the two are never combined into a score.
            The files that no module contains are counted apart, and no author is named.

            Options:
              --days <1..3650>          History window in days (default: 30)
              --max-commits <1..10000>  Maximum commits scanned (default: 500)
              --max-files <1..10000>    Maximum changed files counted, the most changed first (default: 500)
              --format <text|json>      Output format (default: text)
              -h, --help                Show this help
            """.stripTrailing();

    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text("--format")
            .integer("--days", 1, GitActivityLimits.MAX_DAYS)
            .integer("--max-commits", 1, GitActivityLimits.MAX_COMMITS)
            .integer("--max-files", 1, GitActivityLimits.MAX_FILES);

    private final ProjectHotspotQuery query;

    public HotspotsCommand(ProjectHotspotQuery query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                CliCommandSupport.reportingCause(NAME),
                options -> {
                    ActivityQuery activity = new ActivityQuery(Instant.now().minus(Duration.ofDays(options.days())),
                            options.maxCommits(), options.maxFiles(), GitActivityLimits.DEFAULT_ZONE_DEPTH);
                    output.append(HotspotResultRenderer.render(
                            query.analyzeHotspots(options.project(), activity), options.format())).append('\n');
                    return CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    private record Options(String project, int days, int maxCommits, int maxFiles, SymbolOutputFormat format) {

        private static Options parse(String[] arguments) {
            if (arguments.length < 1) {
                throw new IllegalArgumentException("expected <project>");
            }
            String project = CliCommandSupport.operand(arguments[0], "project");
            CliOptions options = OPTIONS.parse(arguments, 1);
            return new Options(project,
                    options.integer("--days", GitActivityLimits.DEFAULT_DAYS),
                    options.integer("--max-commits", GitActivityLimits.DEFAULT_COMMITS),
                    options.integer("--max-files", GitActivityLimits.DEFAULT_FILES),
                    options.format());
        }
    }
}
