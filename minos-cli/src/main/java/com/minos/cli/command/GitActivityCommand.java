package com.minos.cli.command;

import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliOptions;
import com.minos.application.GitActivityLimits;
import com.minos.application.ProjectGitQuery;
import com.minos.application.ProjectOperations;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.ZoneActivity;
import com.minos.output.GitActivityRenderer;
import com.minos.output.SymbolOutputFormat;
import com.minos.output.TerminalText;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** CLI adapter exposing the existing factual Git intelligence to external IDE clients. */
public final class GitActivityCommand {

    public static final String NAME = "git-activity";
    private static final String USAGE = """
            Usage: minos git-activity <project> [options]

            Options:
              --days <1..3650>          History window in days (default: 30)
              --max-commits <1..10000>  Maximum commits scanned (default: 500)
              --max-files <1..10000>    Maximum files/zones returned (default: 500)
              --zone-depth <1..8>       Directory depth used for zones (default: 2)
              --include-author-emails   Render the real author e-mail addresses (default: masked)
              --format <text|json>      Output format (default: text)
            """.stripTrailing();

    private static final CliOptions.Spec OPTIONS = CliOptions.spec()
            .text("--format")
            .flag("--include-author-emails")
            .integer("--days", 1, GitActivityLimits.MAX_DAYS)
            .integer("--max-commits", 1, GitActivityLimits.MAX_COMMITS)
            .integer("--max-files", 1, GitActivityLimits.MAX_FILES)
            .integer("--zone-depth", 1, GitActivityLimits.MAX_ZONE_DEPTH);

    private final ProjectOperations projects;
    private final ProjectGitQuery git;

    public GitActivityCommand(ProjectOperations projects, ProjectGitQuery git) {
        this.projects = Objects.requireNonNull(projects, "projects");
        this.git = Objects.requireNonNull(git, "git");
    }

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        return CliCommandSupport.run(arguments, output, error, USAGE, Options::parse,
                (options, exception) -> NAME + " failed: " + failureMessage(exception),
                options -> {
                    ProjectOperations.ProjectView project = projects.inspectProject(options.project());
                    ActivityReport report = git.analyze(
                            Path.of(project.rootPath()),
                            new ActivityQuery(
                                    Instant.now().minus(Duration.ofDays(options.days())),
                                    options.maxCommits(),
                                    options.maxFiles(),
                                    options.zoneDepth(),
                                    options.includeAuthorEmails()
                            )
                    );
                    output.append(render(report, options.format())).append('\n');
                    return CliExitCodes.SUCCESS;
                });
    }

    public static String usage() {
        return USAGE;
    }

    static String render(ActivityReport report, SymbolOutputFormat format) {
        if (format == SymbolOutputFormat.JSON) {
            return GitActivityRenderer.render(report);
        }
        List<String> lines = new ArrayList<>();
        lines.add(TerminalText.value("branch: " + nullable(report.repository().branch())));
        lines.add(TerminalText.value("head: " + nullable(report.repository().headCommit())));
        lines.add("clean: " + report.repository().clean());
        lines.add("scannedCommits: " + report.scannedCommitCount());
        lines.add("files: " + report.files().size());
        lines.add("zones: " + report.zones().size());
        lines.add("limitations: " + String.join(",", report.limitations()));
        lines.add("note: activity is factual and is not architectural or business importance");
        for (ZoneActivity zone : report.zones()) {
            lines.add(TerminalText.row("zone", zone.zone(), zone.commitTouches(), zone.distinctFileCount(),
                    zone.lastChangedAt()));
        }
        return String.join("\n", lines);
    }

    /** Reports the immediate cause of a runtime wrapper: git plumbing rethrows once, never deeper. */
    private static String failureMessage(Exception exception) {
        return CliCommandSupport.failureMessage(
                exception instanceof RuntimeException && exception.getCause() != null
                        ? exception.getCause()
                        : exception);
    }

    private static String nullable(String value) {
        return value == null ? "-" : value;
    }

    private record Options(
            String project,
            int days,
            int maxCommits,
            int maxFiles,
            int zoneDepth,
            boolean includeAuthorEmails,
            SymbolOutputFormat format
    ) {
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
                    options.integer("--zone-depth", GitActivityLimits.DEFAULT_ZONE_DEPTH),
                    options.has("--include-author-emails"), options.format());
        }
    }
}
