package com.minos.integration.git;

import com.minos.domain.git.RepositoryView;
import com.minos.io.Sha256;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rendered origin remote carries neither credentials nor a local path (AUD-SEC-10-suite): only a recognised
 * network form is disclosed, anything else is withheld and declared, and the repository identity does not change.
 */
class GitRemoteDisclosureTest {

    private static final String MARKER = "zq7marker";

    @TempDir
    Path temp;

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            https://user:secret@example.com/org/repo.git?token=x#frag | https://example.com/org/repo
            ssh://git@example.com:2222/org/repo.git                   | ssh://example.com:2222/org/repo
            git@github.com:org/repo.git                               | github.com:org/repo
            example.com:org/repo                                      | example.com:org/repo
            https://example.com/groupe/sous-groupe/mon.projet_x.git   | https://example.com/groupe/sous-groupe/mon.projet_x
            https://example.com/org/my%20project                      | https://example.com/org/my%20project
            example.com:~equipe/repo.git                              | example.com:~equipe/repo
            example.com:/srv/git/repo.git                             | example.com:/srv/git/repo
            https://example.com/org/repo.git/                         | https://example.com/org/repo
            http://localhost:3000/org/repo.git                        | http://localhost:3000/org/repo
            """)
    void aNetworkRemoteIsDisclosedWithoutCredentials(String remote, String disclosed) throws Exception {
        RepositoryView view = inspectWithRemote(remote);

        assertEquals(disclosed, view.originRemote());
        assertFalse(view.limitations().contains("ORIGIN_REMOTE_NOT_DISCLOSED"), view.limitations().toString());
        assertFalse(view.limitations().contains("NO_ORIGIN_REMOTE"), view.limitations().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://user:p ss@example.com/org/repo.git",
            "/srv/depots/repo.git",
            "C:\\depots\\repo",
            "C:/depots/repo",
            "file:///srv/depots/repo.git",
            "\\\\server\\share\\repo",
            "../relative/repo"})
    void aLocalOrUnparsableRemoteIsWithheldAndDeclared(String remote) throws Exception {
        RepositoryView view = inspectWithRemote(remote);

        assertNull(view.originRemote(), remote);
        assertTrue(view.limitations().contains("ORIGIN_REMOTE_NOT_DISCLOSED"), view.limitations().toString());
        assertFalse(view.limitations().contains("NO_ORIGIN_REMOTE"), view.limitations().toString());
        assertFalse(view.toString().contains("p ss"), view.toString());
        assertFalse(view.toString().contains("depots"), view.toString());
    }

    /** One value or more per family that the grammar leaves out; the marker stands for any part of the value. */
    @ParameterizedTest
    @ValueSource(strings = {
            "https:example.com/" + MARKER + "/repo.git",
            "ssh:" + MARKER + "/repo.git",
            "file:/srv/" + MARKER,
            "ftp://example.com/" + MARKER,
            "helper+https://example.com/" + MARKER,
            "https:///" + MARKER,
            "example.com:org/repo.git?ref=" + MARKER,
            "example.com:org/repo.git#" + MARKER,
            "helper::" + MARKER,
            "helper::https://example.com/" + MARKER,
            "example.com:org/" + MARKER + "@repo.git",
            "example.com:org:" + MARKER,
            "https://example.com/org/" + MARKER + "@repo.git",
            "https://example.com/org/" + MARKER + "%40repo.git",
            "https://example.com/org/" + MARKER + "%0Arepo.git",
            "example.com:org/\t" + MARKER,
            "example.com:org/\u0007" + MARKER,
            "example.com:org/" + MARKER + "=1",
            "example.com:org/\u00e9" + MARKER,
            "ssh://git@localhost/srv/" + MARKER,
            "127.0.0.1:/srv/" + MARKER,
            "127.1:/srv/" + MARKER,
            "smb:srv/" + MARKER})
    void aValueOutsideTheGrammarIsWithheldAndDeclared(String remote) throws Exception {
        assertWithheld(remote, inspectWithRemote(remote));
    }

    @Test
    void aValueLongerThanTheLimitIsWithheldAndDeclared() throws Exception {
        String remote = "https://example.com/" + MARKER + "a".repeat(2_048);

        assertWithheld("longer than the limit", inspectWithRemote(remote));
    }

    /** Random addresses, each put outside the grammar by one character or one form; the seed is fixed. */
    @Test
    void aRandomValueOutsideTheGrammarIsWithheld() throws Exception {
        Random random = new Random(20261227L);
        for (int round = 0; round < 200; round++) {
            String remote = outsideTheGrammar(random);
            assertWithheld("round " + round + ": " + remote, inspectWithRemote(remote));
        }
    }

    /** The identity is computed apart from the rendered address, for a rendered value and for a withheld one. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            https://user:secret@example.com/org/repo.git?token=x | https://example.com/org/repo
            ssh://git@example.com:2222/org/repo.git              | ssh://example.com:2222/org/repo
            https://example.com/org/my%20project.git             | https://example.com/org/my%20project
            git@github.com:org/repo.git                          | github.com:org/repo
            https:example.com/org/repo.git                       | https:example.com/org/repo
            ftp://example.com/org/repo.git                       | ftp://example.com/org/repo
            example.com:org/repo.git?ref=main                    | example.com:org/repo.git?ref=main
            helper::example                                      | helper::example
            https://example.com/org/repo.git/                    | https://example.com/org/repo.git/
            ssh://git@localhost/srv/repo.git                     | ssh://localhost/srv/repo
            127.0.0.1:/srv/repo.git                              | 127.0.0.1:/srv/repo
            smb:org/repo.git                                     | smb:org/repo
            C:/depots/repo.git                                   | C:/depots/repo
            """)
    void theIdentityDoesNotDependOnTheRenderedAddress(String remote, String basis) throws Exception {
        assertEquals(Sha256.hex("remote:" + basis), inspectWithRemote(remote).repositoryId());
    }

    @Test
    void theIdentityOfARepositoryWithALocalRemoteDoesNotChange() throws Exception {
        RepositoryView view = inspectWithRemote("/srv/depots/repo.git");

        // Identity basis computed before the rendered form was restricted: the remote without its .git suffix.
        assertEquals(Sha256.hex("remote:/srv/depots/repo"), view.repositoryId());
    }

    @Test
    void aRepositoryWithoutRemoteKeepsItsLimitation() throws Exception {
        RepositoryView view = new GitIntelligenceService().inspect(repository());

        assertNull(view.originRemote());
        assertTrue(view.limitations().contains("NO_ORIGIN_REMOTE"));
        assertFalse(view.limitations().contains("ORIGIN_REMOTE_NOT_DISCLOSED"));
    }

    private static void assertWithheld(String description, RepositoryView view) {
        assertNull(view.originRemote(), description);
        assertTrue(view.limitations().contains("ORIGIN_REMOTE_NOT_DISCLOSED"), description);
        assertFalse(view.toString().contains(MARKER), description);
    }

    private static String outsideTheGrammar(Random random) {
        String host = pick(random, "example.com", "git.example.org", "depot-1.example.net");
        String path = pick(random, "org/", "groupe/sous-groupe/", "~equipe/") + MARKER;
        String forbidden = pick(random, "@", ":", "\\", "\t", "\u0001", "\u007f", "=", "&", ";", "<", "\u00e9", "%zz");
        String broken = random.nextBoolean() ? path + forbidden + "x" : forbidden + "x/" + path;
        return switch (random.nextInt(6)) {
            case 0 -> pick(random, "https", "http", "ssh", "git", "file", "ftp") + ":" + host + "/" + path;
            case 1 -> host + ":" + path + pick(random, "?", "#") + "x";
            case 2 -> pick(random, "ext", "helper", "fd") + "::" + path;
            case 3 -> host + ":" + broken;
            case 4 -> pick(random, "https", "http", "ssh", "git") + "://" + host + "/" + broken;
            default -> pick(random, "file", "ftp", "helper", "svn+ssh") + "://" + host + "/" + path;
        };
    }

    private static String pick(Random random, String... values) {
        return values[random.nextInt(values.length)];
    }

    private RepositoryView inspectWithRemote(String remote) throws Exception {
        Path root = repository();
        try (Git git = Git.open(root.toFile())) {
            var config = git.getRepository().getConfig();
            config.setString("remote", "origin", "url", remote);
            config.save();
        }
        return new GitIntelligenceService().inspect(root);
    }

    private Path repository() throws Exception {
        Path root = Files.createDirectories(temp.resolve("repo"));
        if (!Files.exists(root.resolve(".git"))) {
            try (Git git = Git.init().setDirectory(root.toFile()).call()) {
                Files.writeString(root.resolve("README.md"), "x\n");
                git.add().addFilepattern(".").call();
                git.commit().setMessage("initial").setAuthor("A", "a@example.invalid")
                        .setCommitter("A", "a@example.invalid").call();
            }
        }
        return root;
    }
}
