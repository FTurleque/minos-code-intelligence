package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.UnsupportedObjectFormatException;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.UserPrincipal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JGit opens a SHA-256 repository and returns truncated identifiers without an error: the object format that the
 * repository declares is judged before any Git object is read. The declaration is written by the test, so these
 * tests need no {@code git} executable.
 */
class GitObjectFormatTest {

    private static final String SHA256_REFUSAL =
            "The Git repository uses the SHA-256 object format; only SHA-1 repositories are read";
    private static final String UNKNOWN_REFUSAL =
            "The Git repository declares an unknown object format; only SHA-1 repositories are read";
    private static final String SHA256 = "\tobjectformat = sha256\n";

    @TempDir
    Path temp;

    @Test
    void aRepositoryThatDeclaresNoFormatIsRead() throws Exception {
        Path root = repositoryWithACommit("repository");
        assertFalse(Files.readString(root.resolve(".git/config")).contains("objectformat"));

        assertEquals(1, analyze(root).scannedCommitCount());
    }

    @Test
    void aRepositoryThatDeclaresSha1IsRead() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, "\tobjectformat = sha1\n");

        assertEquals(1, analyze(root).scannedCommitCount());
    }

    @Test
    void theOwnerIsRefusedBeforeTheFormat() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, SHA256);
        GitIntelligenceService service = new GitIntelligenceService(
                GitIntelligenceService.ActivityBudget.DEFAULT, () -> principal("another-account"));

        IOException refusal = assertThrows(IOException.class, () -> service.inspect(root));

        assertFalse(refusal instanceof UnsupportedObjectFormatException, refusal.getMessage());
        assertTrue(refusal.getMessage().contains("not owned by the account running this process"), refusal.getMessage());
        assertFalse(refusal.getMessage().contains("SHA"), refusal.getMessage());
        assertFalse(refusal.getMessage().contains("format"), refusal.getMessage());
    }

    @Test
    void aLinkedWorkTreeIsJudgedOnTheCommonConfiguration() throws Exception {
        Path main = repositoryWithACommit("main");
        declare(main, 1, SHA256);
        Path linkedGitDirectory = Files.createDirectories(main.resolve(".git/worktrees/linked"));
        Path linked = Files.createDirectories(temp.resolve("linked"));
        Files.writeString(linkedGitDirectory.resolve("commondir"), "../..\n");
        Files.writeString(linkedGitDirectory.resolve("HEAD"), Files.readString(main.resolve(".git/HEAD")));
        Files.writeString(linkedGitDirectory.resolve("gitdir"), linked.resolve(".git") + "\n");
        Files.writeString(linked.resolve(".git"), "gitdir: " + linkedGitDirectory.toString().replace('\\', '/') + "\n");

        assertRefused(linked, SHA256_REFUSAL);
    }

    @Test
    void aSha256RepositoryIsRefusedByTheNameOfItsFormat() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, SHA256);

        assertRefused(root, SHA256_REFUSAL);
    }

    @Test
    void aSha256RepositoryWithoutACommitIsNotAnEmptyHistory() throws Exception {
        Path root = emptyRepository("repository");
        declare(root, 1, SHA256);

        assertRefused(root, SHA256_REFUSAL);
    }

    /** Git takes the value literally: another case, no value and an empty value are not SHA-1 either. */
    @ParameterizedTest
    @ValueSource(strings = {"\tobjectformat = zq7marker\n", "\tobjectformat = SHA1\n", "\tobjectformat =\n", "\tobjectformat\n"})
    void anyOtherValueIsRefusedWithoutBeingRepeated(String declaration) throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, declaration);

        assertRefused(root, UNKNOWN_REFUSAL);
    }

    @Test
    void theDeclarationCountsEvenWhenTheVersionOfTheRepositoryIsZero() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 0, SHA256);

        assertRefused(root, SHA256_REFUSAL);
    }

    /** A repository is untrusted: a later line does not hide the declaration that Git may follow. */
    @Test
    void aSecondDeclarationDoesNotHideTheFirst() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, SHA256 + "\tobjectformat = sha1\n");

        assertRefused(root, SHA256_REFUSAL);
    }

    /**
     * Git also reads a key written on the line of its section header, and several headers on one line. JGit keeps the rest
     * of that line aside, so an {@code [extensions]} header followed by anything is refused, {@code sha1} included.
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "[extensions] objectformat = sha256\n",
            "[extensions]objectformat = sha256\n",
            "[extensions]\tobjectformat = sha256\n",
            " \t[Extensions]  objectFormat=sha256\r\n",
            "[extensions] objectformat = zq7marker\n",
            "[extensions] objectformat = sha1\n",
            "[core] [extensions] objectformat = sha256\n",
            "[core][EXTENSIONS]\n\tobjectformat = sha256\n",
            "[zq7 \"a]\\\"b\"] [extensions] objectformat = sha256\n",
            "[extensions] objectformat = sha256"})
    void aDeclarationOnTheLineOfAHeaderIsRefused(String lines) throws Exception {
        Path empty = emptyRepository("empty");
        append(empty, lines);
        Path withACommit = repositoryWithACommit("repository");
        append(withACommit, lines);

        assertRefused(empty, UNKNOWN_REFUSAL);
        assertRefused(withACommit, UNKNOWN_REFUSAL);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[extensions]\n",
            "[extensions] \t\r\n",
            "[extensions]\r\n\tobjectformat = sha1\r\n",
            "[extensions] # objectformat = sha256\n",
            "[extensions];objectformat = sha256\n",
            "[extensions \"zq7\"] objectformat = sha256\n",
            "[zq7] # [extensions] objectformat = sha256\n",
            "[zq7] note = [extensions] objectformat = sha256\n",
            "[zq7]\n\tnote = \"\\n[extensions] objectformat = sha256\"\n"})
    void aHeaderFollowedByNoDeclarationIsRead(String lines) throws Exception {
        Path root = repositoryWithACommit("repository");
        append(root, lines);

        assertEquals(1, analyze(root).scannedCommitCount());
    }

    /** Git follows no inclusion to find the format; MINOS cannot tell the two apart and refuses on a doubt. */
    @Test
    void aDeclarationInAnIncludedFileIsRefused() throws Exception {
        Path root = repositoryWithACommit("repository");
        Files.writeString(root.resolve(".git/included"), "[extensions]\n" + SHA256);
        append(root, "[include]\n\tpath = included\n");

        assertRefused(root, SHA256_REFUSAL);
    }

    /** JGit loads a NUL byte in a value, then fails to write it back with a message of its own. */
    @Test
    void aConfigurationThatCannotBeReadBackIsRefusedAsInvalid() throws Exception {
        Path root = repositoryWithACommit("repository");
        append(root, "[note]\n\tvalue = a\0b\n");

        IOException refusal = assertThrows(IOException.class, () -> new GitIntelligenceService().inspect(root));

        assertEquals("The Git repository configuration is invalid", refusal.getMessage());
        assertNull(refusal.getCause());
    }

    /** Runs in a child JVM so that the user configuration really is the redirected one. */
    @Test
    void theConfigurationOfTheUserDoesNotDecideTheFormat() throws Exception {
        Path root = repositoryWithACommit("repository");
        Path home = Files.createDirectories(temp.resolve("home"));
        Files.writeString(home.resolve(".gitconfig"), "[extensions]\n" + SHA256);
        ProcessBuilder builder = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Duser.home=" + home, "-cp", System.getProperty("java.class.path"),
                GitIntelligenceTrustTest.UserConfigurationProbe.class.getName(), root.toString());
        builder.environment().put("HOME", home.toString());
        builder.environment().put("USERPROFILE", home.toString());
        builder.environment().put("XDG_CONFIG_HOME", home.resolve("xdg").toString());
        Process process = builder.redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertEquals(0, process.waitFor(), output);
    }

    /** The remote path refuses a 64-character commit first; the opening stays a second barrier. */
    @Test
    void theOpeningOfAMaterializedRepositoryAppliesTheSameRefusal() throws Exception {
        Path root = repositoryWithACommit("repository");
        declare(root, 1, SHA256);

        UnsupportedObjectFormatException refusal = assertThrows(UnsupportedObjectFormatException.class,
                () -> new TrustedRepositoryOpening(null).openExact(root));

        assertEquals(SHA256_REFUSAL, refusal.getMessage());
    }

    private void assertRefused(Path root, String expected) {
        for (IOException refusal : new IOException[]{
                assertThrows(UnsupportedObjectFormatException.class, () -> new GitIntelligenceService().inspect(root)),
                assertThrows(UnsupportedObjectFormatException.class, () -> analyze(root))}) {
            assertEquals(expected, refusal.getMessage());
            assertNull(refusal.getCause());
            assertFalse(refusal.getMessage().contains(temp.getFileName().toString()), refusal.getMessage());
            assertFalse(refusal.getMessage().contains("zq7marker"), refusal.getMessage());
        }
    }

    private static ActivityReport analyze(Path root) throws Exception {
        return new GitIntelligenceService().analyze(root, new ActivityQuery(Instant.EPOCH, 100, 100, 1));
    }

    private Path emptyRepository(String name) throws Exception {
        Path root = Files.createDirectories(temp.resolve(name));
        Git.init().setDirectory(root.toFile()).setInitialBranch("main").call().close();
        return root;
    }

    private Path repositoryWithACommit(String name) throws Exception {
        Path root = emptyRepository(name);
        try (Git git = Git.open(root.toFile())) {
            Files.writeString(root.resolve("tracked.txt"), "content\n");
            git.add().addFilepattern("tracked.txt").call();
            git.commit().setMessage("initial").setAuthor("Dev", "dev@example.invalid")
                    .setCommitter("Dev", "dev@example.invalid").setSign(false).call();
        }
        return root;
    }

    /** The last value of the version is the one that counts, and the format is read whatever the version is. */
    private static void declare(Path root, int version, String declaration) throws IOException {
        append(root, "[core]\n\trepositoryformatversion = " + version + "\n[extensions]\n" + declaration);
    }

    private static void append(Path root, String lines) throws IOException {
        Files.writeString(root.resolve(".git/config"), lines, StandardOpenOption.APPEND);
    }

    private static UserPrincipal principal(String name) {
        return new UserPrincipal() {
            @Override
            public String getName() {
                return name;
            }

            @Override
            public String toString() {
                return name;
            }
        };
    }
}
