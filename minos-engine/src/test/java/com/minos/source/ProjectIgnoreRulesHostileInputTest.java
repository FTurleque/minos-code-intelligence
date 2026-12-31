package com.minos.source;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A hostile ignore file must never break loading nor make evaluation cost unbounded. */
class ProjectIgnoreRulesHostileInputTest {

    @Test
    void aReversedRangeDoesNotFailTheWholeLoadAndIsCounted(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "*.class\n[z-a]x\n*.log\n");

        assertTrue(rules.isIgnored(Path.of("Main.class"), false), "rules before the bad one still apply");
        assertTrue(rules.isIgnored(Path.of("debug.log"), false), "rules after the bad one still apply");
        assertFalse(rules.isIgnored(Path.of("zx"), false), "the unusable rule matches nothing");
        assertEquals(1, rules.discardedRuleCount());
    }

    @Test
    void theRulesDiscardedFromTheMinosFileAreCountedApart(@TempDir Path home) throws Exception {
        Files.writeString(home.resolve(".gitignore"), "[z-a]x\n");
        Files.writeString(home.resolve(".minosignore"), "[z-a]x\n[z-a]y\n*.log\n");

        ProjectIgnoreRules rules = ProjectIgnoreRules.load(home);

        assertEquals(3, rules.discardedRuleCount());
        assertEquals(2, rules.discardedMinosRuleCount());
    }

    @Test
    void characterClassesAreLiteralInputNotRegexSyntax(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "[[]open\n[a&&b]x\n[!]\n");

        assertTrue(rules.isIgnored(Path.of("[open"), false), "'[' inside a class is a literal");
        assertTrue(rules.isIgnored(Path.of("&x"), false), "'&&' is not a regex intersection");
        assertTrue(rules.isIgnored(Path.of("ax"), false));
        assertFalse(rules.isIgnored(Path.of("cx"), false));
        assertEquals(1, rules.discardedRuleCount(), "only the empty negated class is unusable");
    }

    @Test
    void theStrictFormGivesTheVerdictsOfTheOther(@TempDir Path home) throws Exception {
        String[] pieces = {"a", "b", "ab", "x.md", "docs", "*", "**", "**/", "***/", "/", "?", "[ab]", "[!a]", "[",
                "\\*", "\\a", "*.md", "é"};
        String[] names = {"a", "b", "ab", "x.md", "docs", "*", "é", "[", "ba.md"};
        Random random = new Random(33L);
        int ignored = 0;
        for (int round = 0; round < 400; round++) {
            StringBuilder text = new StringBuilder();
            for (int rule = 0; rule < 4; rule++) {
                if (random.nextInt(4) == 0) text.append('!');
                for (int piece = 1 + random.nextInt(4); piece > 0; piece--) {
                    text.append(pieces[random.nextInt(pieces.length)]);
                }
                text.append(random.nextInt(4) == 0 ? "/\n" : "\n");
            }
            ProjectIgnoreRules rules = load(home, text.toString());
            ProjectIgnoreRules strict = ProjectIgnoreRules.loadStrictly(home.resolve("project"));
            for (int path = 0; path < 60; path++) {
                List<String> components = new ArrayList<>();
                for (int depth = 1 + random.nextInt(4); depth > 0; depth--) {
                    components.add(names[random.nextInt(names.length)]);
                }
                // A star names no file on Windows: the evaluation is judged on the text alone.
                Path relative = Path.of(String.join("/", components).replace("*", "+"));
                boolean directory = random.nextBoolean();
                boolean expected = rules.isIgnored(relative, directory);
                if (expected) ignored++;
                assertEquals(expected, strict.isIgnored(relative, directory), relative + " under " + text);
            }
        }
        assertTrue(ignored > 2_000, "the rules match: " + ignored);
    }

    @Test
    void theStrictFormRefusesBeyondABudgetSharedByAllThePaths(@TempDir Path home) throws Exception {
        load(home, "*a*a*a*b\n".repeat(50));
        Path path = Path.of("ab" + "a".repeat(20));
        ProjectIgnoreRules probe = ProjectIgnoreRules.loadStrictly(home.resolve("project"));
        assertFalse(probe.isIgnored(path, false));
        long steps = probe.walkSteps();
        assertTrue(steps > 50 * 32, "steps " + steps);

        assertRefusedOnTheThirdEvaluation(ProjectIgnoreRules.loadStrictly(home.resolve("project"), 2 * steps), path);
    }

    @Test
    void theIndexRefusesBeyondABudgetSharedByAllThePaths(@TempDir Path home) throws Exception {
        load(home, "*a*a*a*b\n".repeat(50));
        Path path = Path.of("ab" + "a".repeat(20));
        ProjectIgnoreRules probe = ProjectIgnoreRules.load(home.resolve("project"));
        assertFalse(probe.isIgnored(path, false));
        long steps = probe.walkSteps();

        assertRefusedOnTheThirdEvaluation(ProjectIgnoreRules.load(home.resolve("project"), 2 * steps), path);
    }

    @Test
    void theRefusalOfAWalkIsHandedOverAsTheFailureItIs(@TempDir Path home) throws Exception {
        load(home, "*.log\n");
        ProjectIgnoreRules rules = ProjectIgnoreRules.load(home.resolve("project"), 1L);

        IOException refused = assertThrows(IOException.class, () -> ProjectIgnoreRules.reportingRefusal(
                () -> rules.isIgnored(Path.of("a.log"), false)));

        assertEquals("The ignore rules of the project cost too much to evaluate; simplify them", refused.getMessage());
        assertEquals(Boolean.TRUE, ProjectIgnoreRules.reportingRefusal(() -> true));
    }

    @Test
    void anInterruptionDoesNotEndAnIndexEvaluation(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "*.log\n");
        Thread.currentThread().interrupt();
        try {
            assertTrue(rules.isIgnored(Path.of("a.log"), false));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    private static void assertRefusedOnTheThirdEvaluation(ProjectIgnoreRules rules, Path path) {
        assertFalse(rules.isIgnored(path, false));
        assertFalse(rules.isIgnored(path, false));
        UncheckedIOException refused = assertThrows(UncheckedIOException.class, () -> rules.isIgnored(path, false));
        assertEquals("The ignore rules of the project cost too much to evaluate; simplify them",
                refused.getCause().getMessage());
    }

    @Test
    void anOrdinaryLargeProjectStaysFarBelowTheBudget(@TempDir Path home) throws Exception {
        StringBuilder text = new StringBuilder();
        for (int rule = 0; rule < 50; rule++) {
            text.append("*.e").append(rule).append("\nbuild").append(rule).append("/\n/out").append(rule)
                    .append("\n**/gen").append(rule).append("/*.tmp\n[Bb]in").append(rule).append("/\n!keep")
                    .append(rule).append(".md\n");
        }
        load(home, text.toString());
        ProjectIgnoreRules strict = ProjectIgnoreRules.loadStrictly(home.resolve("project"));

        for (int file = 0; file < 1_000; file++) {
            assertFalse(strict.isIgnored(Path.of("part" + file % 20 + "/src/main/java/Name" + file + ".java"), false));
        }

        // 200 000 files, in the same proportion, use half of the budget at most.
        assertTrue(strict.walkSteps() * 200L < ProjectIgnoreRules.WALK_STEP_BUDGET / 2, "steps " + strict.walkSteps());
    }

    @Test
    void anInterruptionEndsAStrictEvaluation(@TempDir Path home) throws Exception {
        load(home, "*.log\n");
        ProjectIgnoreRules strict = ProjectIgnoreRules.loadStrictly(home.resolve("project"));
        Thread.currentThread().interrupt();
        try {
            UncheckedIOException ended = assertThrows(UncheckedIOException.class,
                    () -> strict.isIgnored(Path.of("a.log"), false));
            assertInstanceOf(InterruptedIOException.class, ended.getCause());
        } finally {
            assertTrue(Thread.interrupted(), "the interruption is kept for the caller");
        }
    }

    @Test
    void repeatedDoubleStarSegmentsCollapseToOne(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "**/**/**/**/**/**/**/**/**/**/**/**/secret.txt\n");
        String deep = "a/".repeat(500) + "secret.txt";

        assertTrue(rules.isIgnored(Path.of(deep), false));
        assertFalse(rules.isIgnored(Path.of("a/".repeat(500) + "public.txt"), false));
        assertEquals(0, rules.discardedRuleCount());
        assertEquals(0, rules.exhaustedEvaluationCount());
    }

    @Test
    void aPathThatExceedsTheBudgetIsIgnoredAloneAndNeverPoisonsOtherPaths(@TempDir Path home) throws Exception {
        // Eight (the maximum allowed) unanchored star groups against a string of 'a' with no terminating 'b':
        // exponential backtracking in a plain regex. The bound is a step budget (deterministic), not a stopwatch.
        ProjectIgnoreRules rules = load(home, "*a*a*a*a*a*a*a*b\n*.class\n");
        Path hostile = Path.of("a".repeat(200));

        assertTrue(rules.isIgnored(hostile, false), "a path that cannot be classified is not indexed");
        assertEquals(1, rules.exhaustedEvaluationCount());
        assertTrue(rules.isIgnored(Path.of("Main.class"), false), "other rules are unaffected");
        assertFalse(rules.isIgnored(Path.of("src/Main.java"), false), "a normal path is not ignored by the same rule");
        assertEquals(1, rules.exhaustedEvaluationCount(), "the verdict of one path leaves no state behind");
        assertTrue(rules.isIgnored(hostile, false));
        assertEquals(2, rules.exhaustedEvaluationCount(), "the same path is decided the same way each time");
    }

    @Test
    void anExclusionRuleIsNotSwitchedOffForEveryoneByOneHostileFileName(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "*secret*key*pem\n");
        assertTrue(rules.isIgnored(Path.of("secret.key.pem"), false), "the sensitive file is excluded");
        assertTrue(rules.isIgnored(Path.of("secretkey".repeat(30)), false), "the hostile name exhausts the budget");
        assertTrue(rules.isIgnored(Path.of("secret.key.pem"), false),
                "and the sensitive file is still excluded afterwards");
    }

    @Test
    void rangesOutsideTheBasicMultilingualPlaneAndPosixClasses(@TempDir Path home) throws Exception {
        ProjectIgnoreRules rules = load(home, "[" + new String(Character.toChars(0x1F600)) + "-"
                + new String(Character.toChars(0x1F60E)) + "]x\n[[:alpha:]]x\n");

        assertTrue(rules.isIgnored(Path.of(new String(Character.toChars(0x1F602)) + "x"), false));
        assertEquals(1, rules.discardedRuleCount(), "the POSIX class rule is refused, not compiled wrongly");
    }

    @Test
    void anOversizedOrOverComplexRuleIsRefusedAtCompilation(@TempDir Path home) throws Exception {
        String tooLong = "a".repeat(ProjectIgnoreRules.MAX_RULE_CHARS + 1);
        String tooManyStars = "*a".repeat(ProjectIgnoreRules.MAX_WILDCARDS_PER_RULE + 1);
        ProjectIgnoreRules rules = load(home, tooLong + "\n" + tooManyStars + "\n*.class\n");

        assertEquals(2, rules.discardedRuleCount());
        assertTrue(rules.isIgnored(Path.of("Main.class"), false));
    }

    private static ProjectIgnoreRules load(Path home, String gitignore) throws Exception {
        Path project = Files.createDirectories(home.resolve("project"));
        Files.writeString(project.resolve(".gitignore"), gitignore);
        return ProjectIgnoreRules.load(project);
    }
}
