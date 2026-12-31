package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.testsupport.BoundedChildJvm;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An analysis in a child JVM whose heap holds many messages of the history, but not all of them: it only succeeds if
 * the content of a commit is released once the commit is handled. {@value #COMMITS} messages of 1 MiB make twice the
 * heap of the child, which holds dozens of them.
 */
class GitIntelligenceHeapTest {

    private static final int COMMITS = 128;
    private static final int MESSAGE_CHARS = 1_024 * 1_024;

    @TempDir
    static Path root;

    @TempDir
    Path scratch;

    @BeforeAll
    static void writeLongMessagesUnderARecentCommit() throws Exception {
        String message = "subject\n\n" + "m".repeat(MESSAGE_CHARS);
        try (ObjectHistory history = new ObjectHistory(root)) {
            for (int index = 0; index < COMMITS; index++) {
                history.commit("Ada", "ada@example.invalid", message, "a.txt");
            }
            history.commit("Ada", "ada@example.invalid", recent(), message, "a.txt");
        }
    }

    @Test
    void theMessagesOfTheReportedCommitsAreNotKept() throws Exception {
        assertEquals("commits=" + (COMMITS + 1), analyzeInAChildJvm(Instant.EPOCH));
    }

    @Test
    void theMessagesOfTheCommitsOlderThanTheRequestedDateAreNotKept() throws Exception {
        assertEquals("commits=1", analyzeInAChildJvm(recent()));
    }

    private static Instant recent() {
        return ObjectHistory.FIRST_COMMIT.plusSeconds(1_000_000);
    }

    /** The walk reads the parents of a merge ahead of their turn: their messages are not kept while they wait. */
    @Test
    void theMessagesOfTheCommitsReadAheadAreNotKept(@TempDir Path wide) throws Exception {
        try (ObjectHistory history = new ObjectHistory(wide.resolve("repository"))) {
            history.mergeOfRoots(COMMITS, "m".repeat(MESSAGE_CHARS));
        }

        assertEquals("commits=" + (COMMITS + 1), analyzeInAChildJvm(wide.resolve("repository"), Instant.EPOCH, wide));
    }

    private String analyzeInAChildJvm(Instant since) throws Exception {
        return analyzeInAChildJvm(root, since, scratch);
    }

    private static String analyzeInAChildJvm(Path repository, Instant since, Path scratch) throws Exception {
        String output = BoundedChildJvm.run(scratch, "64m", Duration.ofMinutes(5), AnalysisProbe.class,
                repository.toString(), since.toString());
        List<String> answers = output.lines().filter(line -> line.startsWith("commits=")).toList();
        assertEquals(1, answers.size(), output);
        return answers.getFirst();
    }

    /** Runs in the child JVM. */
    public static final class AnalysisProbe {
        public static void main(String[] arguments) throws Exception {
            ActivityQuery query = new ActivityQuery(Instant.parse(arguments[1]), 10_000, 10, 1);
            System.out.println("commits=" + new GitIntelligenceService()
                    .analyze(Path.of(arguments[0]), query).recentCommits().size());
        }
    }
}
