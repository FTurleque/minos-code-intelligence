package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.FileActivity;
import com.minos.git.GitIntelligence;
import com.minos.integration.git.GitIntelligenceService.ActivityBudget;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The author of a repository chooses its texts: what the analysis keeps of them is bounded, and each cut is told. */
class GitIntelligenceRetainedTextTest {

    private static final String TEXT_TRUNCATED = "COMMIT_TEXT_TRUNCATED";
    private static final String PATHS_TRUNCATED = "PATHS_TRUNCATED";
    private static final String FILES_CUT = "FILE_TRACKING_TRUNCATED";
    private static final String ZONES_CUT = "ZONE_TRACKING_TRUNCATED";
    private static final String MAIL = "ada@example.invalid";
    /** Two characters of UTF-16 that make one code point. */
    private static final String PAIR = "\uD83D\uDE00";
    private static final long LARGE = 1_000_000;

    @TempDir
    Path root;

    @Test
    void aSubjectAndANameAtTheirLimitAreKeptWhole() throws Exception {
        String subject = words(1_024);
        String name = "n".repeat(256);

        ActivityReport report = analyze(history -> history.commit(name, MAIL, subject, "a.txt"));

        CommitActivity commit = report.recentCommits().getFirst();
        assertEquals(subject, commit.message());
        assertEquals(name, commit.authorName());
        assertEquals(List.of("a.txt"), commit.changedPaths());
        assertNoTextLimitation(report);
    }

    @Test
    void aSubjectAndANameBeyondTheirLimitAreCutWithoutHalfACharacter() throws Exception {
        String subject = words(1_020) + " " + PAIR + PAIR;
        String name = "n".repeat(255) + PAIR;
        assertEquals(1_025, subject.length());
        assertEquals(257, name.length());

        ActivityReport report = analyze(history -> history.commit(name, MAIL, subject, "a.txt"));

        CommitActivity commit = report.recentCommits().getFirst();
        assertEquals(words(1_020), commit.message());
        assertEquals("n".repeat(255), commit.authorName());
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(report));
    }

    @Test
    void aNameBeyondItsLimitKeepsAsMuchAsTheLimitAllows() throws Exception {
        ActivityReport report = analyze(history -> history.commit("n".repeat(257), MAIL, "short", "a.txt"));

        assertEquals("n".repeat(256), report.recentCommits().getFirst().authorName());
        assertEquals("short", report.recentCommits().getFirst().message());
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(report));
    }

    @Test
    void aCutSubjectKeepsTheWordThatEndsAtTheLimit() throws Exception {
        String kept = words(1_024);

        ActivityReport report = analyze(history -> history.commit("Ada", MAIL, kept + " and more", "a.txt"));

        assertEquals(kept, report.recentCommits().getFirst().message());
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(report));
    }

    @Test
    void aCutSubjectDoesNotEndWithTheSpacesThatPrecedeTheCutWord() throws Exception {
        String subject = "word" + " ".repeat(6) + "x".repeat(1_100);

        ActivityReport report = analyze(history -> history.commit("Ada", MAIL, subject, "a.txt"));

        assertEquals("word", report.recentCommits().getFirst().message());
    }

    @Test
    void aLongSubjectOfOneWordIsEmptyRatherThanCutInsideIt() throws Exception {
        ActivityReport report = analyze(history -> history.commit("Ada", MAIL, "x".repeat(1_025), "a.txt"));

        assertEquals("", report.recentCommits().getFirst().message());
        assertEquals("Ada", report.recentCommits().getFirst().authorName());
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(report));
    }

    @Test
    void anAddressBeyondItsLimitIsMaskedRatherThanCut() throws Exception {
        String atTheLimit = address(256, "a");
        String beyond = address(257, "a");
        try (ObjectHistory history = new ObjectHistory(root)) {
            history.commit("Ada", atTheLimit, "first", "a.txt").commit("Ada", beyond, "second", "a.txt");
        }

        ActivityReport asked = new GitIntelligenceService().analyze(root, query(true));
        ActivityReport notAsked = new GitIntelligenceService().analyze(root, query(false));

        assertEquals(List.of(GitIntelligence.MASKED_AUTHOR_EMAIL, atTheLimit),
                asked.recentCommits().stream().map(CommitActivity::authorEmail).toList());
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(asked));
        assertNoTextLimitation(notAsked);
    }

    @Test
    void longIdentitiesThatDifferByTheirEndAreTwoAuthors() throws Exception {
        ActivityReport report = analyze(history -> history
                .commit("Ada", address(4_096, "a"), "first", "a.txt")
                .commit("Ada", address(4_096, "b"), "second", "a.txt")
                .commit("Ada", address(4_096, "b"), "third", "a.txt"));

        assertEquals(2, report.files().getFirst().uniqueAuthorCount());
        assertNoTextLimitation(report);
    }

    @Test
    void anIdentityBeyondItsLimitIsNotCountedAndTheReportSaysSo() throws Exception {
        ActivityReport report = analyze(history -> history
                .commit("Ada", MAIL, "first", "a.txt")
                .commit("Ada", address(4_097, "a"), "second", "a.txt"));

        FileActivity file = report.files().getFirst();
        assertEquals(1, file.uniqueAuthorCount());
        assertEquals(2, file.commitCount());
        assertEquals(List.of(FILES_CUT), textLimitations(report));
    }

    @Test
    void aPathBeyondItsLimitIsNeitherRenderedNorTracked() throws Exception {
        String atTheLimit = "a/" + "p".repeat(4_094);
        String beyond = "b/" + "p".repeat(4_095);

        ActivityReport report = analyze(history -> history.commit("Ada", MAIL, "import", atTheLimit, beyond));

        assertOnlyPath(report, atTheLimit);
        assertEquals(List.of(PATHS_TRUNCATED), textLimitations(report));
    }

    /** The limit counts characters: three bytes each, as many of them are still a path to render. */
    @Test
    void aPathAtItsLimitIsKeptWhateverTheBytesOfItsCharacters() throws Exception {
        String path = "a/" + "\u20AC".repeat(4_094);

        ActivityReport report = analyze(history -> history.commit("Ada", MAIL, "import", path));

        assertOnlyPath(report, path);
        assertNoTextLimitation(report);
    }

    /** Far beyond the limit, a path is left out while the tree is read, whatever part of it is too long. */
    @Test
    void aPathOrADirectoryFarBeyondTheLimitIsNotEvenRead() throws Exception {
        String file = "b/" + "p".repeat(20_000);
        String directory = "c".repeat(20_000) + "/file.txt";

        ActivityReport report = analyze(history -> history
                .commit("Ada", MAIL, "import", "a.txt", file, directory));
        ActivityReport oversized = new GitIntelligenceService(new ActivityBudget(1, 100, 100, 100))
                .analyze(root, query(false));

        assertOnlyPath(report, "a.txt");
        assertEquals(List.of(PATHS_TRUNCATED), textLimitations(report));
        assertOnlyPath(oversized, "a.txt");
        assertTrue(oversized.limitations().contains("DIFF_SCAN_TRUNCATED"),
                "a change left out is still one change of the commit: " + oversized.limitations());
        assertFalse(report.limitations().contains("DIFF_SCAN_TRUNCATED"), report.limitations().toString());
    }

    @Test
    void aLongPathThatACommitDoesNotChangeIsNotDeclared() throws Exception {
        ActivityReport report = analyze(history -> history
                .commit("Ada", MAIL, "import", "b/" + "p".repeat(20_000), "b/x.txt")
                .commit("Ada", MAIL, "change", "b/x.txt"), new ActivityQuery(
                ObjectHistory.FIRST_COMMIT.plusSeconds(1), 1, 100, 2));

        assertOnlyPath(report, "b/x.txt");
        assertNoTextLimitation(report);
    }

    @Test
    void onceTheTotalOfTheCommitTextsIsReachedTheFactsAreKeptWithoutTexts() throws Exception {
        ActivityReport report = analyzeTenCommits(budget(400, LARGE));

        List<CommitActivity> commits = report.recentCommits();
        int kept = (int) commits.stream().filter(commit -> !commit.message().isEmpty()).count();
        // Each commit counts for its subject, its name, the masked address and the fixed cost of an entry.
        assertEquals(400 / ("subject 0".length() + "Ada 0".length() + "[masked]".length() + 64), kept);
        for (int index = 0; index < commits.size(); index++) {
            int number = 9 - index;
            CommitActivity commit = commits.get(index);
            assertEquals(index < kept ? "subject " + number : "", commit.message());
            assertEquals(index < kept ? "Ada " + number : "", commit.authorName());
            assertEquals(40, commit.commitId().length());
            assertEquals(ObjectHistory.FIRST_COMMIT.plusSeconds(number), commit.committedAt());
            assertEquals(List.of("zone" + number + "/file.txt"), commit.changedPaths());
        }
        assertEquals(List.of(TEXT_TRUNCATED), textLimitations(report));
    }

    /** A text refused by the total closes it: a shorter one that would still fit is not kept after it. */
    @Test
    void noShorterTextIsKeptAfterTheFirstOneRefusedByTheTotal() throws Exception {
        ActivityReport report = analyze(history -> history
                .commit("Ada", MAIL, "s", "a.txt")
                .commit("Ada", MAIL, words(500), "a.txt"), query(true), budget(300, LARGE));

        assertEquals(List.of("", ""), report.recentCommits().stream().map(CommitActivity::message).toList());
        assertEquals(List.of("[masked]", "[masked]"),
                report.recentCommits().stream().map(CommitActivity::authorEmail).toList());
    }

    @Test
    void onceTheTotalOfTheTrackingIsReachedTheTextsAreKeptWithoutPaths() throws Exception {
        ActivityReport report = analyzeTenCommits(budget(LARGE, 1_500));

        List<CommitActivity> commits = report.recentCommits();
        int kept = (int) commits.stream().filter(commit -> !commit.changedPaths().isEmpty()).count();
        assertTrue(kept > 0 && kept < 10, "kept " + kept);
        for (int index = 0; index < commits.size(); index++) {
            CommitActivity commit = commits.get(index);
            assertEquals(index >= kept, commit.changedPaths().isEmpty());
            assertEquals("subject " + (9 - index), commit.message());
            assertEquals("Ada " + (9 - index), commit.authorName());
        }
        assertTrue(report.files().size() < 10, report.files().toString());
        assertTrue(report.zones().size() < 10, report.zones().toString());
        assertEquals(List.of(FILES_CUT, PATHS_TRUNCATED, ZONES_CUT), textLimitations(report));
    }

    @Test
    void aFileAlreadyTrackedIsStillCountedOnceTheTotalIsReached() throws Exception {
        ActivityReport report = analyze(history -> {
            for (int index = 0; index < 10; index++) history.commit("Ada", MAIL, "change", "a.txt");
        }, query(false), budget(LARGE, 500));

        assertEquals(10, report.files().getFirst().commitCount());
        assertEquals(1, report.files().getFirst().uniqueAuthorCount());
        assertEquals(10, report.zones().getFirst().commitTouches());
        assertEquals(List.of(PATHS_TRUNCATED), textLimitations(report));
    }

    @Test
    void manyShortPathsReachTheTotalThroughTheFixedCostOfEachEntry() throws Exception {
        long total = 6_000;
        String[] paths = shortPaths(100);
        long lengthsOfEveryEntry = 3L * List.of(paths).stream().mapToInt(String::length).sum() + MAIL.length() + 1;
        assertTrue(lengthsOfEveryEntry < total, "the lengths alone must fit: " + lengthsOfEveryEntry);

        ActivityReport hundred = analyze(history -> history.commit("Ada", MAIL, "import", paths),
                query(false), budget(LARGE, total));
        ActivityReport twoHundred;
        Path other = root.resolve("other");
        try (ObjectHistory history = new ObjectHistory(other)) {
            history.commit("Ada", MAIL, "import", shortPaths(200));
            twoHundred = new GitIntelligenceService(budget(LARGE, total)).analyze(other, query(false));
        }

        int tracked = hundred.zones().getFirst().distinctFileCount();
        assertTrue(tracked > 0 && tracked < 100, "tracked " + tracked);
        assertEquals(tracked, twoHundred.zones().getFirst().distinctFileCount(), "more paths must not track more");
        assertTrue(hundred.limitations().contains(ZONES_CUT), hundred.limitations().toString());
    }

    @Test
    void theDefaultTotalHoldsTheLargestAnswerWithEveryTextAtItsLimit() {
        ActivityBudget budget = ActivityBudget.DEFAULT;

        assertEquals(new ActivityBudget(2_000, 20_000, 5_000, 50_000, 1_024, 256, 256, 4_096, 4_096,
                16_777_216L, 33_554_432L, 1_000_000, 50_000_000L), budget);
        long largestAnswer = 10_000L * (budget.maxSubjectChars() + budget.maxAuthorNameChars()
                + budget.maxAuthorEmailChars() + 64);
        assertTrue(largestAnswer <= budget.maxRetainedCommitTextChars(), "largest answer " + largestAnswer);
    }

    @Test
    void everyBoundIsGreaterThanZero() {
        for (int zero = 0; zero < 9; zero++) {
            int[] bound = new int[9];
            java.util.Arrays.fill(bound, 1);
            bound[zero] = 0;
            assertThrows(IllegalArgumentException.class, () -> new ActivityBudget(
                    1, 1, 1, 1, bound[0], bound[1], bound[2], bound[3], bound[4], bound[5], bound[6], bound[7], bound[8]));
        }
    }

    private interface Commits {
        void writeTo(ObjectHistory history) throws Exception;
    }

    private ActivityReport analyze(Commits commits) throws Exception {
        return analyze(commits, query(false));
    }

    private ActivityReport analyze(Commits commits, ActivityQuery query) throws Exception {
        return analyze(commits, query, ActivityBudget.DEFAULT);
    }

    private ActivityReport analyze(Commits commits, ActivityQuery query, ActivityBudget budget) throws Exception {
        try (ObjectHistory history = new ObjectHistory(root)) {
            commits.writeTo(history);
        }
        return new GitIntelligenceService(budget).analyze(root, query);
    }

    /** Ten commits, the newest first in the report, each by its own author on a file of its own zone. */
    private ActivityReport analyzeTenCommits(ActivityBudget budget) throws Exception {
        return analyze(history -> {
            for (int index = 0; index < 10; index++) {
                history.commit("Ada " + index, "ada" + index + "@example.invalid", "subject " + index,
                        "zone" + index + "/file.txt");
            }
        }, query(false), budget);
    }

    private static ActivityQuery query(boolean includeAuthorEmails) {
        return new ActivityQuery(Instant.EPOCH, 1_000, 1_000, 2, includeAuthorEmails);
    }

    private static ActivityBudget budget(long commitTextChars, long trackingChars) {
        return new ActivityBudget(2_000, 20_000, 5_000, 50_000, 1_024, 256, 256, 4_096, 4_096,
                commitTextChars, trackingChars, 1_000_000, 50_000_000);
    }

    private static String[] shortPaths(int count) {
        return IntStream.range(0, count).mapToObj(index -> String.format(Locale.ROOT, "z/%03d", index))
                .toArray(String[]::new);
    }

    /** Words of three letters, {@code length} characters in all, the last one being a letter. */
    private static String words(int length) {
        String text = "abc ".repeat(length / 4 + 1).substring(0, length);
        return text.endsWith(" ") ? text.substring(0, length - 1) + "z" : text;
    }

    private static String address(int length, String end) {
        return "a".repeat(length - end.length() - 1) + "@" + end;
    }

    private static void assertOnlyPath(ActivityReport report, String path) {
        assertEquals(List.of(path), report.recentCommits().getFirst().changedPaths());
        assertEquals(List.of(path), report.files().stream().map(FileActivity::path).toList());
        assertEquals(1, report.zones().size());
        assertEquals(1, report.zones().getFirst().distinctFileCount());
    }

    private static void assertNoTextLimitation(ActivityReport report) {
        assertEquals(List.of(), textLimitations(report));
    }

    private static List<String> textLimitations(ActivityReport report) {
        return report.limitations().stream()
                .filter(List.of(TEXT_TRUNCATED, PATHS_TRUNCATED, FILES_CUT, ZONES_CUT)::contains).sorted().toList();
    }
}
