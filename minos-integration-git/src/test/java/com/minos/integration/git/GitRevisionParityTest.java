package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.UnsupportedObjectFormatException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The revisions that MINOS returns are those of the {@code git} executable, on repositories that Git created. */
class GitRevisionParityTest {

    @TempDir
    Path temp;

    private GitExecutable git;

    @BeforeEach
    void findGit() throws Exception {
        git = GitExecutable.of(temp.resolve("home"));
    }

    @Test
    void theRevisionsOfASha1RepositoryAreThoseOfGit() throws Exception {
        assertSameRevisions(repositoryWithAMerge());
    }

    @Test
    void theRevisionsAreTheSameOnceReferencesAndObjectsArePacked() throws Exception {
        Path root = repositoryWithAMerge();
        List<String> before = revisions(analyze(root));

        git.run(root, "pack-refs", "--all");
        git.run(root, "gc", "--quiet");

        assertTrue(Files.readString(root.resolve(".git/packed-refs")).contains("refs/heads/main"));
        assertFalse(Files.exists(root.resolve(".git/refs/heads/main")), "the reference is still loose");
        assertSameRevisions(root);
        assertEquals(before, revisions(analyze(root)));
    }

    /** The key that MINOS reads is the one that Git writes. */
    @Test
    void aRepositoryThatGitCreatedInSha256IsRefused() throws Exception {
        Path root = git.init(temp.resolve("sha256"), "sha256");
        assertThrows(UnsupportedObjectFormatException.class, () -> analyze(root), "without a commit");

        git.commit(root, "a.txt");

        assertThrows(UnsupportedObjectFormatException.class, () -> analyze(root), "with a commit");
    }

    @Test
    void anAbsentGitIsAFailureAndNotASkippedTest() {
        AssertionError failure = assertThrows(AssertionError.class,
                () -> GitExecutable.locate(temp.resolve("home").toString()));

        assertTrue(failure.getMessage().startsWith("no git executable on the PATH"), failure.getMessage());
    }

    @Test
    void aGitThatDoesNotEndIsStoppedAndNamed() throws Exception {
        GitExecutable impatient = GitExecutable.of(temp.resolve("home"), Duration.ofSeconds(2));

        // It reads its standard input, which nobody closes.
        AssertionError failure = assertThrows(AssertionError.class,
                () -> impatient.run(temp, "hash-object", "--stdin"));

        assertTrue(failure.getMessage().startsWith("git hash-object --stdin did not end within PT2S"), failure.getMessage());
    }

    private void assertSameRevisions(Path root) throws Exception {
        List<String> expected = git.run(root, "rev-list", "HEAD").lines().toList();
        assertEquals(5, expected.size());
        expected.forEach(revision -> assertEquals(40, revision.length(), revision));

        ActivityReport report = analyze(root);

        assertEquals(git.head(root), report.repository().headCommit());
        assertEquals(expected, revisions(report));
    }

    private Path repositoryWithAMerge() throws Exception {
        Path root = git.init(temp.resolve("sha1"), "sha1");
        git.commit(root, "a.txt");
        git.run(root, "checkout", "--quiet", "-b", "side");
        git.commit(root, "b.txt");
        git.run(root, "checkout", "--quiet", "main");
        git.commit(root, "c.txt");
        git.run(root, "merge", "--quiet", "--no-ff", "--message", "merge side", "side");
        git.commit(root, "d.txt");
        return root;
    }

    private static ActivityReport analyze(Path root) throws Exception {
        return new GitIntelligenceService().analyze(root, new ActivityQuery(Instant.EPOCH, 100, 100, 1));
    }

    private static List<String> revisions(ActivityReport report) {
        return report.recentCommits().stream().map(CommitActivity::commitId).toList();
    }
}
