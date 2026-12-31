package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.UnsupportedObjectFormatException;
import com.minos.git.GitIntelligence;
import com.minos.testsupport.LogCapture;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_git_activity} over the real backend and a Git port of the test: its request, bounds and refusals. */
class MinosMcpGitActivityTest {

    private static final String TOOL = "minos_git_activity";
    static final String REFUSAL = "error: the Git activity of this project cannot be read: its root is absent or "
            + "unreadable, it is in no Git repository, or MINOS cannot confirm that the repository belongs to the "
            + "account it runs as (ref ";

    @TempDir
    Path temp;

    private final RecordingGit git = new RecordingGit();
    private Path root;
    private MinosApplication application;
    private MinosMcpTools tools;

    @BeforeEach
    void openAProject() throws Exception {
        root = Files.createDirectories(temp.resolve("project"));
        application = MinosApplication.builder(temp.resolve("home")).gitIntelligence(git).build();
        MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "demo");
        tools = new MinosMcpTools(new MinosApplicationMcpBackend(application));
    }

    @AfterEach
    void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void theRepositoryIsReadFromTheRootOfTheProjectWithoutAskingForAddresses() throws Exception {
        Instant before = Instant.now();

        CallToolResult result = call(Map.of("days", 7, "maxCommits", 20, "maxFiles", 30, "zoneDepth", 4));

        assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
        assertEquals(root.toRealPath(), git.root.toRealPath());
        assertFalse(git.query.includeAuthorEmails());
        assertEquals(List.of(20, 30, 4), List.of(git.query.maxCommits(), git.query.maxFiles(), git.query.zoneDepth()));
        assertFalse(git.query.since().isBefore(before.minus(Duration.ofDays(7))));
        assertFalse(git.query.since().isAfter(Instant.now().minus(Duration.ofDays(7))));
    }

    @Test
    void theAnswerHasNoAuthorAndNoPathOfTheMachine() {
        String text = McpToolCalls.text(call(Map.of()));

        assertTrue(text.contains("\"message\":\"change the greeting\",\"changedPaths\":[\"src/A.java\"]"), text);
        for (String forbidden : List.of("Ada Test", "[masked]", "authorName", "authorEmail", "workTree", "/srv/work")) {
            assertFalse(text.contains(forbidden), forbidden + " in " + text);
        }
    }

    @Test
    void eachBoundIsInclusiveAndTheNextValueIsAnArgumentError() {
        Map<String, Integer> maximums = Map.of("days", 3_650, "maxCommits", 10_000, "maxFiles", 10_000, "zoneDepth", 8);
        maximums.forEach((name, maximum) -> {
            for (int accepted : List.of(1, maximum)) {
                CallToolResult result = call(Map.of(name, accepted));
                assertFalse(McpToolCalls.isError(result), name + "=" + accepted + " " + McpToolCalls.text(result));
            }
            git.query = null;
            for (int refused : List.of(0, maximum + 1)) {
                CallToolResult result = call(Map.of(name, refused));
                assertTrue(McpToolCalls.isError(result), name + "=" + refused);
                assertEquals("error: MCP argument " + name + " must be between 1 and " + maximum,
                        McpToolCalls.text(result));
            }
            assertNull(git.query, name);
        });
    }

    @Test
    void theSchemaPublishesTheBoundsAndNoArgumentAboutAuthors() {
        Map<String, Object> schema = tools.specifications().stream()
                .filter(specification -> TOOL.equals(specification.tool().name())).findFirst().orElseThrow()
                .tool().inputSchema();

        assertEquals(List.of("project"), schema.get("required"));
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        assertEquals(Set.of("project", "days", "maxCommits", "maxFiles", "zoneDepth"), properties.keySet());
        assertEquals(Map.of("type", "integer", "minimum", 1, "maximum", 3_650), properties.get("days"));
        assertEquals(Map.of("type", "integer", "minimum", 1, "maximum", 10_000), properties.get("maxCommits"));
        assertEquals(Map.of("type", "integer", "minimum", 1, "maximum", 10_000), properties.get("maxFiles"));
        assertEquals(Map.of("type", "integer", "minimum", 1, "maximum", 8), properties.get("zoneDepth"));
    }

    @Test
    void askingForTheAddressesIsRefused() {
        CallToolResult result = call(Map.of("includeAuthorEmails", true));

        assertTrue(McpToolCalls.isError(result));
        assertEquals("error: unknown MCP argument: includeAuthorEmails", McpToolCalls.text(result));
        assertNull(git.query);
    }

    /** The refusals of the Git adapter name accounts of the machine or a directory: only the log can be traced to them. */
    @Test
    void aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason() {
        for (Exception failure : List.of(
                new IllegalArgumentException("projectRoot is not inside a Git repository: project"),
                new IOException("The Git repository is owned by 'HOST\\ada', not by the account running this process"),
                new IOException("/srv/work/.git/config"))) {
            git.failure = failure;
            try (LogCapture log = new LogCapture(MinosMcpTools.class)) {
                CallToolResult result = call(Map.of());

                String text = McpToolCalls.text(result);
                assertTrue(McpToolCalls.isError(result), text);
                assertTrue(text.startsWith(REFUSAL), text);
                String reference = text.substring(REFUSAL.length(), text.length() - 1);
                assertEquals(1, log.warnings().size());
                assertTrue(log.warnings().getFirst().contains(reference), log.warnings().toString());
                assertFalse(log.warnings().getFirst().contains(failure.getMessage()), log.warnings().toString());
            }
        }
    }

    /** The client gets the whole cause: there is nothing left to trace in the log. */
    @Test
    void anUnsupportedObjectFormatIsSaidWithoutAReference() {
        for (Exception failure : List.of(
                UnsupportedObjectFormatException.sha256(), UnsupportedObjectFormatException.unknown())) {
            git.failure = failure;
            try (LogCapture log = new LogCapture(MinosMcpTools.class)) {
                CallToolResult result = call(Map.of());

                assertTrue(McpToolCalls.isError(result));
                assertEquals("error: the Git activity of this project cannot be read: the object format of its "
                                + "repository is not supported; only SHA-1 repositories are read, not SHA-256 ones",
                        McpToolCalls.text(result));
                assertEquals(List.of(), log.warnings());
            }
        }
    }

    @Test
    void anUnexpectedFailureStaysOpaque() {
        git.failure = new IllegalStateException("boom");

        McpToolCalls.assertGenericToolError(McpToolCalls.text(call(Map.of())));
    }

    private CallToolResult call(Map<String, Object> options) {
        Map<String, Object> arguments = new HashMap<>(options);
        arguments.put("project", "demo");
        return McpToolCalls.call(tools, TOOL, arguments);
    }

    /** Answers one commit, or the failure set by the test, and keeps what it was asked. */
    private static final class RecordingGit implements GitIntelligence {
        private Path root;
        private ActivityQuery query;
        private Exception failure;

        @Override
        public RepositoryView inspect(Path projectRoot) {
            throw new AssertionError("the activity already holds the repository");
        }

        @Override
        public ActivityReport analyze(Path projectRoot, ActivityQuery asked) throws Exception {
            root = projectRoot;
            query = asked;
            if (failure != null) throw failure;
            return new ActivityReport(
                    new RepositoryView("repo-1", "/srv/work", null, "main", "abc123", false, false, true, List.of()),
                    asked, 1, false, false,
                    List.of(new CommitActivity("abc123", Instant.parse("2026-07-27T08:00:00Z"), "Ada Test",
                            MASKED_AUTHOR_EMAIL, "change the greeting", List.of("src/A.java"))),
                    List.of(), List.of(), List.of());
        }
    }
}
