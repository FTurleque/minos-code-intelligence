package com.minos.app.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.api.LocalMinosMultiRepositoryApi;
import com.minos.api.MinosMultiRepositoryApi.GitActivityQuery;
import com.minos.api.MinosMultiRepositoryApi.GitRepositoryDto;
import com.minos.application.MinosApplication;
import com.minos.cli.MinosLauncher;
import com.minos.mcp.MinosMcpApplicationTools;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.StoredConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The command line, the Java API and the MCP tool give the same answer about the address of the origin remote. */
class GitRemoteSurfacesTest {

    private static final String PROJECT = "remote-project";
    private static final String MARKER = "zq7marker";
    private static final String NOT_DISCLOSED = "ORIGIN_REMOTE_NOT_DISCLOSED";

    @TempDir
    Path temp;

    private Path root;
    private Path home;

    @BeforeEach
    void registerARepository() throws Exception {
        root = Files.createDirectories(temp.resolve("repository"));
        home = temp.resolve("home");
        try (Git git = Git.init().setDirectory(root.toFile()).setInitialBranch("main").call()) {
            Files.writeString(root.resolve("README.md"), "x\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("initial").setAuthor("A", "a@example.invalid")
                    .setCommitter("A", "a@example.invalid").setSign(false).call();
        }
        new LocalMinosMultiRepositoryApi(home).addProject(root, PROJECT);
    }

    /** One value per family that the grammar leaves out; the marker stands for any part of the value. */
    @ParameterizedTest
    @ValueSource(strings = {
            "https:example.com/" + MARKER + "/repo.git",
            "example.com:org/repo.git?ref=" + MARKER,
            "example.com:org/repo.git#" + MARKER,
            "helper::" + MARKER,
            "example.com:org/" + MARKER + "@repo.git",
            "example.com:org/\t" + MARKER,
            "ssh://git@localhost/srv/" + MARKER + ".git",
            "127.0.0.1:/srv/" + MARKER + ".git"})
    void aValueOutsideTheGrammarIsWithheldEverywhere(String remote) throws Exception {
        assertWithheldEverywhere(remote);
    }

    @Test
    void aValueLongerThanTheLimitIsWithheldEverywhere() throws Exception {
        assertWithheldEverywhere("https://example.com/org/" + MARKER + "a".repeat(2_048));
    }

    private void assertWithheldEverywhere(String remote) throws Exception {
        origin(remote);

        for (String output : List.of(commandLine(), mcp())) {
            JsonNode repository = new ObjectMapper().readTree(output).get("repository");
            assertTrue(repository.get("originRemote").isNull(), output);
            assertTrue(repository.get("limitations").toString().contains(NOT_DISCLOSED), output);
            assertFalse(output.contains(MARKER), output);
        }
        for (GitRepositoryDto repository : api()) {
            assertNull(repository.originRemote());
            assertTrue(repository.limitations().contains(NOT_DISCLOSED), repository.toString());
            assertFalse(repository.toString().contains(MARKER), repository.toString());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ssh://git@example.com:2222/org/repo.git                    | ssh://example.com:2222/org/repo
            https://example.com/groupe/sous-groupe/mon.projet_x.git    | https://example.com/groupe/sous-groupe/mon.projet_x
            example.com:~equipe/repo.git                               | example.com:~equipe/repo
            http://localhost:3000/org/repo.git/                        | http://localhost:3000/org/repo
            """)
    void aCommonFormIsRenderedEverywhere(String remote, String rendered) throws Exception {
        origin(remote);

        for (String output : List.of(commandLine(), mcp())) {
            JsonNode repository = new ObjectMapper().readTree(output).get("repository");
            assertEquals(rendered, repository.get("originRemote").textValue());
            assertFalse(repository.get("limitations").toString().contains(NOT_DISCLOSED), output);
        }
        for (GitRepositoryDto repository : api()) {
            assertEquals(rendered, repository.originRemote());
        }
    }

    private String commandLine() throws Exception {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exit = MinosLauncher.run(home, new String[]{"git-activity", PROJECT, "--format", "json"}, output, error);
        assertEquals(0, exit, error.toString());
        assertFalse(error.toString().contains(MARKER), error.toString());
        return output.toString();
    }

    private List<GitRepositoryDto> api() throws Exception {
        LocalMinosMultiRepositoryApi api = new LocalMinosMultiRepositoryApi(home);
        return List.of(api.inspectGit(PROJECT),
                api.analyzeGitActivity(PROJECT, new GitActivityQuery(Instant.EPOCH, 10, 10, 2)).repository());
    }

    private String mcp() throws Exception {
        try (MinosApplication application = MinosApplication.open(home)) {
            CallToolResult result = MinosMcpApplicationTools.specifications(application).stream()
                    .filter(specification -> "minos_git_activity".equals(specification.tool().name())).findFirst()
                    .orElseThrow().callHandler().apply(null, CallToolRequest.builder("minos_git_activity")
                            .arguments(Map.of("project", PROJECT)).build());
            String text = ((TextContent) result.content().getFirst()).text();
            assertNotEquals(Boolean.TRUE, result.isError(), text);
            return text;
        }
    }

    private void origin(String url) throws Exception {
        try (Git git = Git.open(root.toFile())) {
            StoredConfig config = git.getRepository().getConfig();
            config.setString("remote", "origin", "url", url);
            config.save();
        }
    }
}
