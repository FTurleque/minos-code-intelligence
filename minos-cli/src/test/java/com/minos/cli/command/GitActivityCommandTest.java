package com.minos.cli.command;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import com.minos.output.SymbolOutputFormat;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitActivityCommandTest {

    @Test
    void jsonKeepsActivityFactualAndDoesNotInferImportance() {
        Instant now = Instant.parse("2026-07-27T08:00:00Z");
        RepositoryView repository = new RepositoryView(
                "repo-1", "C:/work/project", "https://github.com/example/project", "main", "abc123",
                false, false, true, List.of());
        ActivityReport report = new ActivityReport(
                repository,
                new ActivityQuery(now.minusSeconds(86400), 100, 100, 2, false),
                1,
                false,
                false,
                List.of(new CommitActivity(
                        "abc123", now, "Ada", "ada@example.test", "change", List.of("src/A.java"))),
                List.of(new FileActivity("src/A.java", 1, 1, now, "abc123")),
                List.of(new ZoneActivity("src", 1, 1, now)),
                List.of()
        );

        String json = GitActivityCommand.render(report, SymbolOutputFormat.JSON);

        assertTrue(json.contains("\"nature\":\"FACTUAL_ACTIVITY\""));
        assertTrue(json.contains("\"importanceInference\":false"));
        assertTrue(json.contains("\"zone\":\"src\""));
        assertTrue(json.contains("\"commitCount\":1"));
    }

    /**
     * Q6: the query, file and zone objects were built with {@code Map.of}, whose iteration order is
     * drawn at random when the JVM starts; their keys must come out in the order written by the command.
     */
    @Test
    void jsonKeysComeOutInTheirDeclaredOrderOnEveryLaunch() throws Exception {
        Instant now = Instant.parse("2026-07-27T08:00:00Z");
        ActivityReport report = new ActivityReport(
                new RepositoryView(
                        "repo-1", "C:/work/project", "https://github.com/example/project", "main", "abc123",
                        false, false, true, List.of()),
                new ActivityQuery(now.minusSeconds(86400), 100, 100, 2, false),
                1, false, false,
                List.of(new CommitActivity(
                        "abc123", now, "Ada", "ada@example.test", "change", List.of("src/A.java"))),
                List.of(new FileActivity("src/A.java", 1, 1, now, "abc123")),
                List.of(new ZoneActivity("src", 1, 1, now)),
                List.of());

        JsonNode json = new ObjectMapper().readTree(GitActivityCommand.render(report, SymbolOutputFormat.JSON));

        assertEquals(List.of("since", "maxCommits", "maxFiles", "zoneDepth"), keys(json.get("query")));
        assertEquals(List.of("path", "commitCount", "uniqueAuthorCount", "lastChangedAt", "lastCommitId"),
                keys(json.get("files").get(0)));
        assertEquals(List.of("zone", "commitTouches", "distinctFileCount", "lastChangedAt"),
                keys(json.get("zones").get(0)));
        assertEquals(List.of("nature", "importanceInference", "repository", "query", "scannedCommitCount",
                "historyTruncated", "filesTruncated", "recentCommits", "files", "zones", "limitations"), keys(json));
        assertEquals("src/A.java", json.get("files").get(0).get("path").textValue());
        assertEquals(2, json.get("query").get("zoneDepth").intValue());
    }

    /** The whole output of the command, byte for byte: neither the identity nor the path of the work tree is removed. */
    @Test
    void theCompleteOutputIsRenderedAsItAlwaysWas() {
        String expected = "{\"nature\":\"FACTUAL_ACTIVITY\",\"importanceInference\":false,\"repository\":{"
                + "\"repositoryId\":\"repo-1\",\"workTree\":\"C:/work/project\",\"originRemote\":null,"
                + "\"branch\":\"ada@example.test/fix\",\"headCommit\":\"abc123\",\"detachedHead\":false,\"shallow\":true,"
                + "\"clean\":false,\"limitations\":[\"SHALLOW_HISTORY\"]},"
                + "\"query\":{\"since\":\"2026-07-26T08:00:00Z\",\"maxCommits\":100,\"maxFiles\":50,\"zoneDepth\":2},"
                + "\"scannedCommitCount\":1,\"historyTruncated\":true,\"filesTruncated\":false,"
                + "\"recentCommits\":[{\"commitId\":\"abc123\",\"committedAt\":\"2026-07-27T08:00:00Z\","
                + "\"authorName\":\"Ada\",\"authorEmail\":\"EMAIL\","
                + "\"message\":\"say \\\"hi\\\" Signed-off-by: Ada <ada@example.test>\","
                + "\"changedPaths\":[\"src/A.java\"]}],"
                + "\"files\":[{\"path\":\"src/A.java\",\"commitCount\":1,\"uniqueAuthorCount\":2,"
                + "\"lastChangedAt\":\"2026-07-27T08:00:00Z\",\"lastCommitId\":\"abc123\"}],"
                + "\"zones\":[{\"zone\":\"src\",\"commitTouches\":1,\"distinctFileCount\":1,"
                + "\"lastChangedAt\":\"2026-07-27T08:00:00Z\"}],\"limitations\":[\"HISTORY_TRUNCATED\"]}";

        for (String email : List.of("[masked]", "ada@example.test")) {
            assertEquals(expected.replace("EMAIL", email),
                    GitActivityCommand.render(completeReport(email), SymbolOutputFormat.JSON));
            assertEquals("""
                    branch: ada@example.test/fix
                    head: abc123
                    clean: false
                    scannedCommits: 1
                    files: 1
                    zones: 1
                    limitations: HISTORY_TRUNCATED
                    note: activity is factual and is not architectural or business importance
                    zone\tsrc\t1\t1\t2026-07-27T08:00:00Z""",
                    GitActivityCommand.render(completeReport(email), SymbolOutputFormat.TEXT));
        }
    }

    private static ActivityReport completeReport(String email) {
        Instant now = Instant.parse("2026-07-27T08:00:00Z");
        return new ActivityReport(
                new RepositoryView("repo-1", "C:/work/project", null, "ada@example.test/fix", "abc123",
                        false, true, false, List.of("SHALLOW_HISTORY")),
                new ActivityQuery(now.minusSeconds(86400), 100, 50, 2, false),
                1, true, false,
                List.of(new CommitActivity("abc123", now, "Ada", email,
                        "say \"hi\" Signed-off-by: Ada <ada@example.test>", List.of("src/A.java"))),
                List.of(new FileActivity("src/A.java", 1, 2, now, "abc123")),
                List.of(new ZoneActivity("src", 1, 1, now)),
                List.of("HISTORY_TRUNCATED"));
    }

    private static List<String> keys(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
