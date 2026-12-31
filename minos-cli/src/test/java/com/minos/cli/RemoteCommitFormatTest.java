package com.minos.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A SHA-256 commit is refused by the real command line before the remote cache of MINOS_HOME exists. */
class RemoteCommitFormatTest {

    private static final String COMMIT = "a".repeat(64);
    private static final String REFUSAL =
            "expectedCommit is a SHA-256 object identifier; only SHA-1 repositories are supported";

    @TempDir
    Path home;

    @Test
    void materializeRefusesASha256CommitWithoutACacheEntry() throws Exception {
        assertRefused("materialize", List.of());
    }

    @Test
    void indexRefusesASha256CommitWithoutACacheEntry() throws Exception {
        assertRefused("index", List.of("--name", "demo", "--worker-network", "deny"));
    }

    private void assertRefused(String action, List<String> options) throws Exception {
        List<String> arguments = new ArrayList<>(List.of(
                "remote", action, "https://github.com/acme/demo", "--ref", "main", "--commit", COMMIT));
        arguments.addAll(options);
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();

        int exit = MinosLauncher.run(home, arguments.toArray(String[]::new), output, error);

        assertEquals("error: remote " + action + " failed: " + REFUSAL, error.toString().strip());
        assertEquals(1, exit);
        assertEquals("", output.toString());
        assertFalse(Files.exists(home.resolve("remote-cache")), "no remote cache may be created");
    }
}
