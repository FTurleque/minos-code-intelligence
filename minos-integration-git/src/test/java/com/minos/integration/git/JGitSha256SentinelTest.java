package com.minos.integration.git;

import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Watches the one thing MINOS waits for before it can read SHA-256 repositories: a JGit that reads them. This test is
 * meant to fail the day JGit does, and its message says what to do then. It does not go through MINOS, which refuses.
 */
class JGitSha256SentinelTest {

    private static final String WHAT_TO_DO = """
            JGit now reads the HEAD of a SHA-256 repository: MINOS is not broken, and this JGit upgrade is safe, since \
            MINOS still refuses these repositories. What to do: \
            (1) reopen step 10 of docs/project/governance/ROADMAP.md (GIT-OID-01), reading SHA-256 repositories; \
            (2) the change that adds this reading removes the refusal of TrustedRepositoryOpening and this test; \
            (3) to merge the upgrade before that change, the owner of the project decides to retire this test and \
            records it in the roadmap. Do not disable it silently.""";

    @TempDir
    Path temp;

    private GitExecutable git;

    @BeforeEach
    void findGit() throws Exception {
        git = GitExecutable.of(temp.resolve("home"));
    }

    @Test
    void jgitDoesNotReadASha256RepositoryYet() throws Exception {
        Path root = repository("sha256");
        assertEquals(64, git.head(root).length());

        assertNotReadByJGit(root);
    }

    /** The sentinel can go red: on a repository that JGit reads, it fails with the instructions. */
    @Test
    void theSentinelFailsWithItsInstructionsOnARepositoryThatJGitReads() throws Exception {
        Path root = repository("sha1");

        AssertionError failure = assertThrows(AssertionError.class, () -> assertNotReadByJGit(root));

        assertTrue(failure.getMessage().startsWith(WHAT_TO_DO), failure.getMessage());
    }

    private void assertNotReadByJGit(Path root) throws Exception {
        assertNotEquals(git.head(root), headReadByJGit(root), WHAT_TO_DO);
    }

    /** The full identifier as JGit reads it, or {@code null}: a JGit that refuses the format does not read it either. */
    private static String headReadByJGit(Path root) {
        try (Repository repository = new FileRepositoryBuilder().setGitDir(root.resolve(".git").toFile()).build()) {
            ObjectId head = repository.resolve(Constants.HEAD);
            return head == null ? null : head.name();
        } catch (IOException | RuntimeException refused) {
            return null;
        }
    }

    private Path repository(String format) throws Exception {
        Path root = git.init(temp.resolve(format), format);
        git.commit(root, "a.txt");
        return root;
    }
}
