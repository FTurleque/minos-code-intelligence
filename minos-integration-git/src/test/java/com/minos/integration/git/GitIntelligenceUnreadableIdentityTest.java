package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A commit whose author or committer cannot be read, or the lack of any commit, does not fail the analysis. */
class GitIntelligenceUnreadableIdentityTest {

    private static final String UNREADABLE = "COMMIT_IDENTITY_UNREADABLE";
    private static final String DATE_BEYOND_A_CALENDAR = "Bob <bob@example.invalid> 999999999999999999 +0000";

    @TempDir
    Path root;

    @ParameterizedTest
    @ValueSource(strings = {"", "Bob <", "<>", DATE_BEYOND_A_CALENDAR})
    void aCommitWithoutAReadableAuthorIsRenderedWithoutAName(String author) throws Exception {
        ActivityReport report = analyze(author, ObjectHistory.IDENTITY, Instant.EPOCH);

        assertEquals(List.of("last", "odd", "first"),
                report.recentCommits().stream().map(CommitActivity::message).toList());
        CommitActivity odd = commit(report, "odd");
        assertEquals("", odd.authorName());
        assertEquals("[masked]", odd.authorEmail());
        assertEquals(ObjectHistory.FIRST_COMMIT, odd.committedAt());
        assertEquals(List.of("a.txt"), odd.changedPaths());
        assertEquals(3, report.files().getFirst().commitCount());
        assertEquals(1, report.files().getFirst().uniqueAuthorCount());
        assertTrue(report.limitations().contains(UNREADABLE), report.limitations().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Bob <", "<>", "Bob <bob@example.invalid>", "Bob <bob@example.invalid> soon +0000"})
    void aCommitWithoutAReadableDateIsRenderedAtTheOriginOfTime(String committer) throws Exception {
        ActivityReport report = analyze(ObjectHistory.IDENTITY, committer, Instant.EPOCH);

        assertEquals(3, report.recentCommits().size());
        assertEquals(Instant.EPOCH, commit(report, "odd").committedAt());
        assertEquals("Ada", commit(report, "odd").authorName());
        assertTrue(report.limitations().contains(UNREADABLE), report.limitations().toString());
    }

    @Test
    void aCommitLeftOutForItsUnreadableDateIsDeclared() throws Exception {
        ActivityReport report = analyze(ObjectHistory.IDENTITY, "", ObjectHistory.FIRST_COMMIT);

        assertEquals(List.of("last", "first"),
                report.recentCommits().stream().map(CommitActivity::message).toList());
        assertTrue(report.limitations().contains(UNREADABLE), report.limitations().toString());
    }

    /** A name without an address is an author, and the origin of time is a date when the commit writes it. */
    @Test
    void anAuthorWithoutAnAddressAndADateAtTheOriginOfTimeAreReadable() throws Exception {
        ActivityReport report = analyze("Bob <> 0 +0000", "Bob <bob@example.invalid> 0 +0000", Instant.EPOCH);

        assertEquals("Bob", commit(report, "odd").authorName());
        assertEquals(Instant.EPOCH, commit(report, "odd").committedAt());
        assertEquals(2, report.files().getFirst().uniqueAuthorCount());
        assertFalse(report.limitations().contains(UNREADABLE), report.limitations().toString());
    }

    @Test
    void aReadableHistoryDeclaresNothing() throws Exception {
        ActivityReport report = analyze(ObjectHistory.IDENTITY, ObjectHistory.IDENTITY, Instant.EPOCH);

        assertFalse(report.limitations().contains(UNREADABLE), report.limitations().toString());
    }

    @Test
    void aRepositoryWithoutACommitHasNoActivity() throws Exception {
        new ObjectHistory(root).close();

        ActivityReport report = new GitIntelligenceService().analyze(root, new ActivityQuery(Instant.EPOCH, 10, 10, 1));

        assertEquals(List.of(), report.recentCommits());
        assertEquals(List.of("NO_ORIGIN_REMOTE", "UNBORN_HEAD"), report.limitations());
    }

    private static CommitActivity commit(ActivityReport report, String message) {
        return report.recentCommits().stream().filter(commit -> commit.message().equals(message))
                .findFirst().orElseThrow();
    }

    private ActivityReport analyze(String author, String committer, Instant since) throws Exception {
        try (ObjectHistory history = new ObjectHistory(root)) {
            history.commitWithHeaders(ObjectHistory.IDENTITY, ObjectHistory.IDENTITY, "first", "a.txt")
                    .commitWithHeaders(author, committer, "odd", "a.txt")
                    .commitWithHeaders(ObjectHistory.IDENTITY, ObjectHistory.IDENTITY, "last", "a.txt");
        }
        return new GitIntelligenceService().analyze(root, new ActivityQuery(since, 10, 10, 1));
    }
}
