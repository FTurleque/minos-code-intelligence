package com.minos.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static com.minos.cli.CliArgumentRules.command;

/** Q11 : architecture, impact et git-activity obéissent aux règles uniformes de {@link CliOptions}. */
class AnalysisCommandsArgumentRulesTest {

    @TempDir Path home;

    @Test
    void architecture() throws Exception {
        new CliArgumentRules(home).check(command("architecture", "architecture p")
                .text("--module", "core").choice("--format", "json"));
    }

    @Test
    void impact() throws Exception {
        new CliArgumentRules(home).check(command("impact", "impact p S")
                .integer("--depth", 1, 32, 2).integer("--limit", 1, 10_000, 5).choice("--format", "json"));
    }

    @Test
    void architectureCheck() throws Exception {
        new CliArgumentRules(home).check(command("architecture-check",
                "architecture-check p --rules minos-cli/src/test/resources/architecture-rules/acyclic.json")
                .choice("--format", "json"));
    }

    @Test
    void changeImpact() throws Exception {
        new CliArgumentRules(home).check(command("change-impact", "change-impact p")
                .text("--files", "src/a.ts").integer("--depth", 1, 32, 2).integer("--limit", 1, 10_000, 5)
                .choice("--format", "json"));
    }

    @Test
    void hotspots() throws Exception {
        new CliArgumentRules(home).check(command("hotspots", "hotspots p")
                .integer("--days", 1, 3650, 5).integer("--max-commits", 1, 10_000, 5)
                .integer("--max-files", 1, 10_000, 5).choice("--format", "json"));
    }

    @Test
    void health() throws Exception {
        new CliArgumentRules(home).check(command("health", "health p")
                .text("--rules", "rules.json").flag("--freshness").integer("--days", 1, 3_650, 5)
                .choice("--format", "json"));
    }

    @Test
    void compare() throws Exception {
        new CliArgumentRules(home).check(command("compare", "compare p")
                .text("--from", "s1").integer("--limit", 1, 1_000, 5).choice("--format", "json"));
    }

    @Test
    void gitActivity() throws Exception {
        new CliArgumentRules(home).check(command("git-activity", "git-activity p")
                .integer("--days", 1, 3650, 5).integer("--max-commits", 1, 10_000, 5)
                .integer("--max-files", 1, 10_000, 5).integer("--zone-depth", 1, 8, 2)
                .choice("--format", "json"));
    }
}
