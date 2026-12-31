package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.integration.git.GitIntelligenceService.ActivityBudget;
import com.minos.testsupport.BoundedChildJvm;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.revwalk.RevCommit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reading the tree of a commit costs a bounded work, whatever the tree holds, and an ordinary commit fits in it. */
class GitIntelligenceDiffWalkTest {

    private static final Duration DEADLINE = Duration.ofMinutes(5);

    private static final ActivityQuery EVERYTHING = new ActivityQuery(Instant.EPOCH, 10, 10, 2);
    private static final String MAIL = "ada@example.invalid";
    private static final long LARGE = 1_000_000;

    @TempDir
    Path temp;

    @Test
    void aTreeOfPathsThatAreAllLeftOutIsReadInABoundedTime() throws Exception {
        String output = analyzeInAChildJvm(history -> history.commitOfSharedDirectories(6, "p".repeat(13_000)));

        assertTrue(output.contains("DIFF_SCAN_TRUNCATED"), output);
        assertTrue(output.contains("commits=1 paths=0"), output);
    }

    @Test
    void aTreeOfDirectoriesWithoutFilesIsReadInABoundedTime() throws Exception {
        String output = analyzeInAChildJvm(history -> history.commitOfSharedDirectories(7));

        assertTrue(output.contains("DIFF_SCAN_TRUNCATED"), output);
        assertTrue(output.contains("commits=1 paths=0"), output);
    }

    /** As many changes as one commit may have, in two hundred directories of a thousand files. */
    @Test
    void aLargeOrdinaryCommitIsReadWhole() throws Exception {
        try (ObjectHistory history = new ObjectHistory(temp)) {
            history.commitOfWideDirectories(200, 1_000, 10).commitOfWideDirectories(200, 1_000, 10);
        }

        ActivityReport report = new GitIntelligenceService().analyze(
                temp, new ActivityQuery(Instant.EPOCH, 1, 10, 2));

        assertEquals(2_000, report.recentCommits().getFirst().changedPaths().size());
        assertFalse(report.limitations().contains("DIFF_SCAN_TRUNCATED"), report.limitations().toString());
    }

    /** The root holds two directories and two files; each directory holds a file. */
    @Test
    void aCommitIsReadWholeUpToTheExactCostOfItsWalk() throws Exception {
        int cost = 4 + 2 * DiffWalkBounds.DIRECTORY_COST;
        try (ObjectHistory history = new ObjectHistory(temp)) {
            history.commit("Ada", "ada@example.invalid", "import", "a.txt", "b/b.txt", "c/c.txt", "d.txt");
        }

        ActivityReport whole = analyzeWithin(cost);
        ActivityReport cut = analyzeWithin(cost - 1);

        assertEquals(List.of("a.txt", "b/b.txt", "c/c.txt", "d.txt"), whole.recentCommits().getFirst().changedPaths());
        assertFalse(whole.limitations().contains("DIFF_SCAN_TRUNCATED"), whole.limitations().toString());
        assertEquals(List.of("a.txt", "b/b.txt", "c/c.txt"), cut.recentCommits().getFirst().changedPaths());
        assertTrue(cut.limitations().contains("DIFF_SCAN_TRUNCATED"), cut.limitations().toString());
    }

    /** The budget is that of one commit: many small ones do not wear it out. */
    @Test
    void eachCommitHasItsOwnBudget() throws Exception {
        try (ObjectHistory history = new ObjectHistory(temp)) {
            for (int index = 0; index < 5; index++) {
                history.commit("Ada", "ada@example.invalid", "change", "a.txt", "b.txt");
            }
        }

        ActivityReport report = analyzeWithin(2);

        assertEquals(5, report.files().getFirst().commitCount());
        assertFalse(report.limitations().contains("DIFF_SCAN_TRUNCATED"), report.limitations().toString());
    }

    /** Entries that did not change, a directory among them, and one left out for its path take their part. */
    @Test
    void anEntryCostsTheSameWhetherItIsHandedOverOrNot() throws Exception {
        String leftOut = "p".repeat(13_000);
        try (ObjectHistory history = new ObjectHistory(temp)) {
            history.commit("Ada", MAIL, "import", "a.txt", "k/k.txt", leftOut, "u.txt", "z.txt")
                    .commit("Ada", MAIL, "change", "a.txt", leftOut, "z.txt");
        }
        ActivityQuery lastCommit = new ActivityQuery(ObjectHistory.FIRST_COMMIT.plusSeconds(1), 1, 10, 2);
        int cost = 5 + 13_000 / 32;

        ActivityReport whole = analyze(budget(2_000, cost, LARGE), lastCommit);
        ActivityReport cut = analyze(budget(2_000, cost - 1, LARGE), lastCommit);

        assertEquals(List.of("a.txt", "z.txt"), whole.recentCommits().getFirst().changedPaths());
        assertFalse(whole.limitations().contains("DIFF_SCAN_TRUNCATED"), whole.limitations().toString());
        assertEquals(List.of("a.txt"), cut.recentCommits().getFirst().changedPaths());
        assertTrue(cut.limitations().contains("DIFF_SCAN_TRUNCATED"), cut.limitations().toString());
    }

    @Test
    void aChangeLeftOutForItsPathCountsAmongTheChangesOfTheCommit() throws Exception {
        try (ObjectHistory history = new ObjectHistory(temp)) {
            history.commit("Ada", MAIL, "import", "a.txt", "b.txt", "p".repeat(13_000));
        }

        ActivityReport three = analyze(budget(3, 1_000_000, LARGE), EVERYTHING);
        ActivityReport two = analyze(budget(2, 1_000_000, LARGE), EVERYTHING);

        assertFalse(three.limitations().contains("DIFF_SCAN_TRUNCATED"), three.limitations().toString());
        assertTrue(two.limitations().contains("DIFF_SCAN_TRUNCATED"), two.limitations().toString());
        assertEquals(List.of("a.txt", "b.txt"), two.recentCommits().getFirst().changedPaths());
    }

    /** What the first reading left out, the reading that finds the renames leaves out too. */
    @Test
    void aDirectoryLeftOutForItsNameIsNotReadToFindRenames() throws Exception {
        String output = analyzeInAChildJvm(
                history -> history.commitOfSharedDirectoriesUnder("p".repeat(13_000), 6, "leaf"));

        assertTrue(output.contains("commits=1 paths=0"), output);
        assertTrue(output.contains("PATHS_TRUNCATED"), output);
        assertFalse(output.contains("DIFF_SCAN_TRUNCATED"), output);
    }

    /** At its total cost, the analysis ends: no commit is reported without the paths it changes. */
    @Test
    void theHistoryIsReadUpToTheExactTotalCostOfTheAnalysis() throws Exception {
        writeThreeCommits("change");
        long cost = 3 + messagesCost();

        ActivityReport whole = analyze(budget(2_000, 1_000, cost), EVERYTHING);
        ActivityReport cut = analyze(budget(2_000, 1_000, cost - 1), EVERYTHING);

        assertEquals(3, whole.recentCommits().size());
        assertFalse(whole.historyTruncated());
        assertFalse(whole.limitations().contains("HISTORY_SCAN_LIMIT"), whole.limitations().toString());
        assertEquals(2, cut.recentCommits().size());
        assertTrue(cut.historyTruncated());
        assertTrue(cut.limitations().containsAll(List.of("HISTORY_TRUNCATED", "HISTORY_SCAN_LIMIT")),
                cut.limitations().toString());
        assertFalse(cut.limitations().contains("DIFF_SCAN_TRUNCATED"), cut.limitations().toString());
        cut.recentCommits().forEach(commit -> assertEquals(List.of("a.txt"), commit.changedPaths()));
    }

    @Test
    void theMessageOfACommitOlderThanTheRequestedDateIsPartOfTheTotalCost() throws Exception {
        writeThreeCommits("change " + "m".repeat(10_000));
        ActivityQuery lastCommit = new ActivityQuery(ObjectHistory.FIRST_COMMIT.plusSeconds(2), 10, 10, 2);
        long cost = 1 + messagesCost();

        ActivityReport whole = analyze(budget(2_000, 1_000, cost), lastCommit);
        ActivityReport cut = analyze(budget(2_000, 1_000, cost - 1), lastCommit);

        assertEquals(1, whole.recentCommits().size());
        assertFalse(whole.historyTruncated());
        assertEquals(1, cut.recentCommits().size());
        assertTrue(cut.limitations().contains("HISTORY_SCAN_LIMIT"), cut.limitations().toString());
    }

    private void writeThreeCommits(String message) throws Exception {
        try (ObjectHistory history = new ObjectHistory(temp)) {
            for (int index = 0; index < 3; index++) history.commit("Ada", MAIL, message, "a.txt");
        }
    }

    private long messagesCost() throws Exception {
        long cost = 0;
        try (Git git = Git.open(temp.toFile())) {
            for (RevCommit commit : git.log().call()) cost += commit.getRawBuffer().length / 32;
        }
        return cost;
    }

    private ActivityReport analyzeWithin(int maxDiffWalkCost) throws Exception {
        return analyze(budget(2_000, maxDiffWalkCost, LARGE), EVERYTHING);
    }

    private ActivityReport analyze(ActivityBudget budget, ActivityQuery query) throws Exception {
        return new GitIntelligenceService(budget).analyze(temp, query);
    }

    private static ActivityBudget budget(int maxDiffEntries, int maxDiffWalkCost, long maxTotalDiffWalkCost) {
        return new ActivityBudget(maxDiffEntries, 20_000, 5_000, 50_000, 1_024, 256, 256, 4_096, 4_096,
                LARGE, LARGE, maxDiffWalkCost, maxTotalDiffWalkCost);
    }

    private interface Commits {
        void writeTo(ObjectHistory history) throws Exception;
    }

    private String analyzeInAChildJvm(Commits commits) throws Exception {
        Path repository = temp.resolve("repository");
        try (ObjectHistory history = new ObjectHistory(repository)) {
            commits.writeTo(history);
        }
        return BoundedChildJvm.run(temp, "256m", DEADLINE, AnalysisProbe.class, repository.toString());
    }

    /** Runs in the child JVM. */
    public static final class AnalysisProbe {
        public static void main(String[] arguments) throws Exception {
            ActivityReport report = new GitIntelligenceService()
                    .analyze(Path.of(arguments[0]), new ActivityQuery(Instant.EPOCH, 10, 10, 1));
            System.out.println("commits=" + report.recentCommits().size()
                    + " paths=" + report.recentCommits().getFirst().changedPaths().size()
                    + " " + report.limitations());
        }
    }
}
