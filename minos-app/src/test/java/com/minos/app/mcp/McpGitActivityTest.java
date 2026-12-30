package com.minos.app.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.mcp.MinosMcpApplicationTools;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.StoredConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code minos_git_activity} on real repositories: the facts it returns, and the people and paths it does not. */
class McpGitActivityTest {

    private static final PersonIdent ADA = new PersonIdent("Ada Test", "ada@example.invalid");
    private static final PersonIdent GRACE = new PersonIdent("Grace Test", "grace@example.invalid");

    @TempDir
    Path temp;

    private Path root;
    private Git git;
    private MinosApplication application;

    @BeforeEach
    void openARepositoryAndItsProject() throws Exception {
        root = Files.createDirectories(temp.resolve("activity-project"));
        git = Git.init().setDirectory(root.toFile()).setInitialBranch("main").call();
        application = MinosApplication.open(temp.resolve("home"));
        MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "activity");
    }

    @AfterEach
    void close() throws Exception {
        application.close();
        git.close();
    }

    @Test
    void aCommitIsRenderedWithoutItsAuthorNorThePathOfTheWorkTree() throws Exception {
        String commit = commit("src/App.java", "add the application", ADA);

        String text = served(Map.of());
        JsonNode json = new ObjectMapper().readTree(text);

        assertEquals(List.of("nature", "importanceInference", "repository", "query", "scannedCommitCount",
                "historyTruncated", "filesTruncated", "recentCommits", "files", "zones", "limitations"), keys(json));
        assertEquals(List.of("repositoryId", "originRemote", "branch", "headCommit", "detachedHead", "shallow",
                "clean", "limitations"), keys(json.get("repository")));
        JsonNode rendered = json.get("recentCommits").get(0);
        assertEquals(List.of("commitId", "committedAt", "message", "changedPaths"), keys(rendered));
        assertEquals(commit, rendered.get("commitId").textValue());
        assertEquals("add the application", rendered.get("message").textValue());
        assertEquals("src/App.java", rendered.get("changedPaths").get(0).textValue());
        assertNobodyIsNamed(text);
        assertFalse(text.contains(temp.getFileName().toString()), text);
        assertFalse(text.contains(root.getFileName().toString()), text);
    }

    @Test
    void theDefaultsAreThoseOfTheCommand() throws Exception {
        commit("a.txt", "initial", ADA);

        JsonNode query = new ObjectMapper().readTree(served(Map.of())).get("query");

        assertEquals(500, query.get("maxCommits").intValue());
        assertEquals(500, query.get("maxFiles").intValue());
        assertEquals(2, query.get("zoneDepth").intValue());
    }

    @Test
    void theNumberOfDistinctAuthorsIsKept() throws Exception {
        commit("shared.txt", "first", ADA);
        commit("shared.txt", "second", GRACE);

        JsonNode file = new ObjectMapper().readTree(served(Map.of())).get("files").get(0);

        assertEquals("shared.txt", file.get("path").textValue());
        assertEquals(2, file.get("uniqueAuthorCount").intValue());
    }

    @Test
    void theCredentialsOfARemoteAndALocalRemoteAreNotDisclosed() throws Exception {
        commit("a.txt", "initial", ADA);

        origin("https://ada%40example.invalid:s3cret@git.example.org/team/project.git?token=s3cret");
        String network = served(Map.of());
        origin("ada:s3cret@git.example.org/team/project");
        String withoutScheme = served(Map.of());
        origin(temp.resolve("elsewhere").toString());
        String local = served(Map.of());

        assertTrue(network.contains("\"originRemote\":\"https://git.example.org/team/project\""), network);
        assertFalse(network.contains("s3cret"), network);
        assertNobodyIsNamed(network);
        assertFalse(withoutScheme.contains("s3cret"), withoutScheme);
        assertTrue(local.contains("\"originRemote\":null"), local);
        assertTrue(local.contains("ORIGIN_REMOTE_NOT_DISCLOSED"), local);
        assertFalse(local.contains("elsewhere"), local);
    }

    /** Git joins the first paragraph of a message into the subject: a trailer without a blank line before it is in. */
    @Test
    void anIdentityLineOrAnAddressOfAMessageIsNotRendered() throws Exception {
        commit("a.txt", "fix the parser\n\nDetails.\n\nCo-authored-by: Grace Test <grace@example.invalid>", ADA);
        commit("a.txt", "fix the lexer\nSigned-off-by: Grace Test <grace@example.invalid>", ADA);
        commit("a.txt", "Co-authored-by: Grace Test <grace@example.invalid>", ADA);
        commit("a.txt", "merge the work of ada@example.invalid into the trunk", ADA);

        String text = served(Map.of());

        assertNobodyIsNamed(text);
        List<String> messages = new ArrayList<>();
        new ObjectMapper().readTree(text).get("recentCommits")
                .forEach(commit -> messages.add(commit.get("message").textValue()));
        messages.sort(null);
        assertEquals(List.of("[masked]", "fix the lexer [masked]", "fix the parser",
                "merge the work of [masked] into the trunk"), messages);
    }

    /** The subject is cut before the mask reads it: half an address would no longer look like one. */
    @Test
    void anAddressAcrossTheLimitOfASubjectIsNotRenderedEvenInPart() throws Exception {
        String kept = "abc ".repeat(253) + "end";
        String address = "grace.of.the.long.name@example.invalid";
        String subject = kept + " " + address + " and the rest of the subject";
        assertTrue(kept.length() < 1_024 && kept.length() + 1 + address.length() > 1_024);
        commit("a.txt", subject, ADA);

        String text = served(Map.of());

        JsonNode json = new ObjectMapper().readTree(text);
        assertEquals(kept, json.get("recentCommits").get(0).get("message").textValue());
        assertTrue(json.get("limitations").toString().contains("COMMIT_TEXT_TRUNCATED"), text);
        assertFalse(text.contains("grace"), text);
        assertNobodyIsNamed(text);
    }

    @Test
    void anAddressInTheBranchNameIsNotRendered() throws Exception {
        commit("a.txt", "initial", ADA);
        git.checkout().setCreateBranch(true).setName("ada@example.invalid/fix").call();

        String text = served(Map.of());

        assertTrue(text.contains("\"branch\":\"[masked]\""), text);
        assertNobodyIsNamed(text);
    }

    @Test
    void aProjectOutsideAnyRepositoryIsRefusedWithoutItsPath() throws Exception {
        Path plain = Files.createDirectories(temp.resolve("plain-project"));
        MinosApplicationTestAccess.projectRegistry(application).registerProject(plain, "plain");

        CallToolResult result = call(Map.of("project", "plain"));

        assertTrue(Boolean.TRUE.equals(result.isError()), text(result));
        assertTrue(text(result).startsWith("error: the Git activity of this project cannot be read: "), text(result));
        assertFalse(text(result).contains("plain-project"), text(result));
    }

    private static void assertNobodyIsNamed(String text) {
        for (String forbidden : List.of("Ada Test", "Grace Test", "example.invalid", "authorName", "authorEmail",
                "workTree")) {
            assertFalse(text.contains(forbidden), forbidden + " in " + text);
        }
    }

    private String commit(String path, String message, PersonIdent author) throws Exception {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, (Files.exists(file) ? Files.readString(file) : "") + "line\n");
        git.add().addFilepattern(".").call();
        return git.commit().setMessage(message).setAuthor(author).setCommitter(author).setSign(false).call().getName();
    }

    private void origin(String url) throws Exception {
        StoredConfig config = git.getRepository().getConfig();
        config.setString("remote", "origin", "url", url);
        config.save();
    }

    private String served(Map<String, Object> options) {
        Map<String, Object> arguments = new HashMap<>(options);
        arguments.put("project", "activity");
        CallToolResult result = call(arguments);
        assertNotEquals(Boolean.TRUE, result.isError(), text(result));
        return text(result);
    }

    private CallToolResult call(Map<String, Object> arguments) {
        return MinosMcpApplicationTools.specifications(application).stream()
                .filter(specification -> "minos_git_activity".equals(specification.tool().name())).findFirst()
                .orElseThrow(() -> new AssertionError("minos_git_activity is not in the catalogue"))
                .callHandler().apply(null, CallToolRequest.builder("minos_git_activity").arguments(arguments).build());
    }

    private static String text(CallToolResult result) {
        return ((TextContent) result.content().getFirst()).text();
    }

    private static List<String> keys(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
