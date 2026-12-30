package com.minos.app.mcp;

import com.minos.api.LocalMinosMultiRepositoryApi;
import com.minos.api.MinosApi.ErrorCode;
import com.minos.api.MinosApi.MinosApiException;
import com.minos.api.MinosMultiRepositoryApi.GitActivityQuery;
import com.minos.application.MinosApplication;
import com.minos.cli.MinosLauncher;
import com.minos.mcp.MinosMcpApplicationTools;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The command line, the Java API and the MCP tool refuse a repository in the SHA-256 object format by its cause. */
class GitObjectFormatSurfacesTest {

    private static final String PROJECT = "sha256-project";
    private static final String REFUSAL =
            "The Git repository uses the SHA-256 object format; only SHA-1 repositories are read";

    @TempDir
    Path temp;

    private Path home;

    @BeforeEach
    void registerASha256Repository() throws Exception {
        Path root = Files.createDirectories(temp.resolve("repository"));
        home = temp.resolve("home");
        try (Git git = Git.init().setDirectory(root.toFile()).setInitialBranch("main").call()) {
            Files.writeString(root.resolve("README.md"), "x\n");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("initial").setAuthor("A", "a@example.invalid")
                    .setCommitter("A", "a@example.invalid").setSign(false).call();
        }
        Files.writeString(root.resolve(".git/config"),
                "[core]\n\trepositoryformatversion = 1\n[extensions]\n\tobjectformat = sha256\n",
                StandardOpenOption.APPEND);
        new LocalMinosMultiRepositoryApi(home).addProject(root, PROJECT);
    }

    @Test
    void theCommandFailsWithTheCauseAndPrintsNoResult() throws Exception {
        for (String format : List.of("text", "json")) {
            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();

            int exit = MinosLauncher.run(home, new String[]{"git-activity", PROJECT, "--format", format}, output, error);

            assertEquals("error: git-activity failed: " + REFUSAL, error.toString().strip());
            assertEquals(1, exit);
            assertEquals("", output.toString());
        }
    }

    @Test
    void theJavaApiReportsAnInputFailureWithTheCause() throws Exception {
        LocalMinosMultiRepositoryApi api = new LocalMinosMultiRepositoryApi(home);

        for (MinosApiException failure : List.of(
                assertThrows(MinosApiException.class, () -> api.inspectGit(PROJECT)),
                assertThrows(MinosApiException.class,
                        () -> api.analyzeGitActivity(PROJECT, new GitActivityQuery(Instant.EPOCH, 10, 10, 2))))) {
            assertEquals(REFUSAL, failure.getMessage());
            assertEquals(ErrorCode.IO_FAILURE, failure.code());
        }
    }

    @Test
    void theMcpToolSaysThatTheFormatIsNotSupported() throws Exception {
        try (MinosApplication application = MinosApplication.open(home)) {
            CallToolResult result = MinosMcpApplicationTools.specifications(application).stream()
                    .filter(specification -> "minos_git_activity".equals(specification.tool().name())).findFirst()
                    .orElseThrow().callHandler().apply(null, CallToolRequest.builder("minos_git_activity")
                            .arguments(Map.of("project", PROJECT)).build());

            assertEquals("error: the Git activity of this project cannot be read: the object format of its repository "
                            + "is not supported; only SHA-1 repositories are read, not SHA-256 ones",
                    ((TextContent) result.content().getFirst()).text());
            assertEquals(Boolean.TRUE, result.isError());
        }
    }
}
