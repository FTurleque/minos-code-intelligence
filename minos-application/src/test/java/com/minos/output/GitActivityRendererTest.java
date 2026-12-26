package com.minos.output;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GitActivityRendererTest {

    private static final Instant NOW = Instant.parse("2026-07-27T08:00:00Z");
    private static final String AFTER_COMMITS = "\"files\":[{\"path\":\"src/A.java\",\"commitCount\":1,"
            + "\"uniqueAuthorCount\":2,\"lastChangedAt\":\"2026-07-27T08:00:00Z\",\"lastCommitId\":\"abc123\"}],"
            + "\"zones\":[{\"zone\":\"src\",\"commitTouches\":1,\"distinctFileCount\":1,"
            + "\"lastChangedAt\":\"2026-07-27T08:00:00Z\"}],\"limitations\":[\"HISTORY_TRUNCATED\"]}";
    private static final String BETWEEN = "\"headCommit\":\"abc123\",\"detachedHead\":false,\"shallow\":true,"
            + "\"clean\":false,\"limitations\":[\"SHALLOW_HISTORY\"]},"
            + "\"query\":{\"since\":\"2026-07-26T08:00:00Z\",\"maxCommits\":100,\"maxFiles\":50,\"zoneDepth\":2},"
            + "\"scannedCommitCount\":1,\"historyTruncated\":true,\"filesTruncated\":false,"
            + "\"recentCommits\":[{\"commitId\":\"abc123\",\"committedAt\":\"2026-07-27T08:00:00Z\",";

    @Test
    void theCompleteFormKeepsEveryValueOfTheReport() {
        assertEquals("{\"nature\":\"FACTUAL_ACTIVITY\",\"importanceInference\":false,\"repository\":{"
                + "\"repositoryId\":\"repo-1\",\"workTree\":\"/srv/work\","
                + "\"originRemote\":\"https://example.invalid/ada@example.invalid/app\","
                + "\"branch\":\"ada@example.invalid/fix\"," + BETWEEN
                + "\"authorName\":\"Ada Test\",\"authorEmail\":\"ada@example.invalid\","
                + "\"message\":\"fix Signed-off-by: Ada Test\",\"changedPaths\":[\"people/ada@example.invalid\"]}],"
                + AFTER_COMMITS, GitActivityRenderer.render(report()));
    }

    @Test
    void theOtherFormHasNoIdentityKeyAndMasksTheFreeTexts() {
        assertEquals("{\"nature\":\"FACTUAL_ACTIVITY\",\"importanceInference\":false,\"repository\":{"
                + "\"repositoryId\":\"repo-1\",\"originRemote\":\"https:[masked]\",\"branch\":\"[masked]\"," + BETWEEN
                + "\"message\":\"fix [masked]\",\"changedPaths\":[\"people/ada@example.invalid\"]}],"
                + AFTER_COMMITS, GitActivityRenderer.renderWithoutIdentity(report()));
    }

    private static ActivityReport report() {
        return new ActivityReport(
                new RepositoryView("repo-1", "/srv/work", "https://example.invalid/ada@example.invalid/app",
                        "ada@example.invalid/fix", "abc123", false, true, false, List.of("SHALLOW_HISTORY")),
                new ActivityQuery(NOW.minusSeconds(86400), 100, 50, 2, true),
                1, true, false,
                List.of(new CommitActivity("abc123", NOW, "Ada Test", "ada@example.invalid",
                        "fix Signed-off-by: Ada Test", List.of("people/ada@example.invalid"))),
                List.of(new FileActivity("src/A.java", 1, 2, NOW, "abc123")),
                List.of(new ZoneActivity("src", 1, 1, NOW)),
                List.of("HISTORY_TRUNCATED"));
    }
}
