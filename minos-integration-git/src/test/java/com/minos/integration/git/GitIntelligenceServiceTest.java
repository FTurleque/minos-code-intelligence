package com.minos.integration.git;

import com.minos.diagnostics.PublicErrorMessages;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.NotAGitRepositoryException;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.UnsupportedObjectFormatException;
import com.minos.domain.git.ZoneActivity;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class GitIntelligenceServiceTest {

    @Test
    void reportsBoundedRepositoryFileAndZoneActivity(@TempDir Path temp) throws Exception {
        Path repositoryRoot = temp.resolve("repo");
        Files.createDirectories(repositoryRoot.resolve("src"));

        try (Git git = Git.init().setDirectory(repositoryRoot.toFile()).call()) {
            Files.writeString(repositoryRoot.resolve("src/App.java"), "class App {}\n");
            Files.writeString(repositoryRoot.resolve("README.md"), "initial\n");
            git.add().addFilepattern(".").call();
            git.commit()
                    .setMessage("initial")
                    .setAuthor("Alice", "alice@example.com")
                    .setCommitter("Alice", "alice@example.com")
                    .call();

            Files.writeString(repositoryRoot.resolve("src/App.java"), "class App { int version = 2; }\n");
            git.add().addFilepattern("src/App.java").call();
            git.commit()
                    .setMessage("update app")
                    .setAuthor("Bob", "bob@example.com")
                    .setCommitter("Bob", "bob@example.com")
                    .call();
        }

        GitIntelligenceService service = new GitIntelligenceService();
        RepositoryView repository = service.inspect(repositoryRoot);
        assertNotNull(repository.repositoryId());
        assertNotNull(repository.headCommit());
        assertTrue(repository.clean());
        assertFalse(repository.shallow());
        assertTrue(repository.limitations().contains("NO_ORIGIN_REMOTE"));

        ActivityReport report = service.analyze(
                repositoryRoot,
                new ActivityQuery(Instant.EPOCH, 100, 100, 1)
        );

        assertEquals(2, report.scannedCommitCount());
        assertFalse(report.historyTruncated());
        assertFalse(report.filesTruncated());
        assertEquals(2, report.recentCommits().size());

        FileActivity app = report.files().stream()
                .filter(file -> file.path().equals("src/App.java"))
                .findFirst()
                .orElseThrow();
        assertEquals(2, app.commitCount());
        assertEquals(2, app.uniqueAuthorCount());

        FileActivity readme = report.files().stream()
                .filter(file -> file.path().equals("README.md"))
                .findFirst()
                .orElseThrow();
        assertEquals(1, readme.commitCount());

        ZoneActivity src = report.zones().stream()
                .filter(zone -> zone.zone().equals("src"))
                .findFirst()
                .orElseThrow();
        assertEquals(2, src.commitTouches());
        assertEquals(1, src.distinctFileCount());

        try (Git git = Git.open(repositoryRoot.toFile())) {
            var config = git.getRepository().getConfig();
            config.setString(
                    "remote",
                    "origin",
                    "url",
                    "https://user:secret@example.com/org/repo.git?token=should-not-leak"
            );
            config.save();
        }
        RepositoryView sanitized = service.inspect(repositoryRoot);
        assertEquals("https://example.com/org/repo", sanitized.originRemote());
        assertFalse(sanitized.originRemote().contains("secret"));
        assertFalse(sanitized.originRemote().contains("token"));
    }

    @Test
    void authorEmailsAreMaskedUnlessRequestedAndStillCountDistinctAuthors(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("repo");
        Files.createDirectories(root);
        try (Git git = Git.init().setDirectory(root.toFile()).call()) {
            commitAs(git, root, "shared.txt", "first", "Sam", "sam@first.example");
            commitAs(git, root, "shared.txt", "second", "Sam", "sam@second.example");
        }
        GitIntelligenceService service = new GitIntelligenceService();
        Instant since = Instant.EPOCH;

        ActivityReport masked = service.analyze(
                root, new ActivityQuery(since, 100, 100, 1));
        ActivityReport requested = service.analyze(
                root, new ActivityQuery(since, 100, 100, 1, true));

        assertEquals(2, masked.recentCommits().size());
        masked.recentCommits().forEach(commit -> {
            assertEquals(GitIntelligenceService.MASKED_AUTHOR_EMAIL, commit.authorEmail());
            assertEquals("Sam", commit.authorName());
        });
        assertEquals(2, masked.files().getFirst().uniqueAuthorCount(), "two addresses are still two authors");
        assertEquals(java.util.List.of("sam@first.example", "sam@second.example"),
                requested.recentCommits().stream().map(CommitActivity::authorEmail)
                        .sorted().toList());
        assertEquals(2, requested.files().getFirst().uniqueAuthorCount());
    }

    private static void commitAs(Git git, Path root, String file, String message, String name, String email)
            throws Exception {
        Files.writeString(root.resolve(file), message + "\n");
        git.add().addFilepattern(file).call();
        org.eclipse.jgit.lib.PersonIdent ident = new org.eclipse.jgit.lib.PersonIdent(name, email);
        git.commit().setMessage(message).setAuthor(ident).setCommitter(ident).call();
    }

    @Test
    void rejectsNonGitDirectories(@TempDir Path temp) {
        GitIntelligenceService service = new GitIntelligenceService();
        var exception = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> service.inspect(temp)
        );
        assertTrue(exception.getMessage().contains("not inside a Git repository"));
    }

    /** The type tells a directory outside any repository apart from every other argument error; the text is unchanged. */
    @Test
    void aDirectoryOutsideAnyRepositoryHasItsOwnType(@TempDir Path temp) throws Exception {
        Path plain = Files.createDirectories(temp.resolve("plain"));
        GitIntelligenceService service = new GitIntelligenceService();
        ActivityQuery query = new ActivityQuery(Instant.parse("2026-01-01T00:00:00Z"), 100, 100, 1);

        assertEquals("projectRoot is not inside a Git repository: plain", org.junit.jupiter.api.Assertions.assertThrows(
                NotAGitRepositoryException.class, () -> service.analyze(plain, query)).getMessage());

        Path file = Files.writeString(plain.resolve("file.txt"), "x");
        assertEquals(IllegalArgumentException.class, org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.analyze(file, query)).getClass());
    }

    /** A repository that is there and cannot be used is refused: "outside Git" would be false. */
    @Test
    void aGitEntryThatCannotBeUsedIsRefusedAndNeverReadAsTheAbsenceOfARepository(@TempDir Path temp) throws Exception {
        for (String defect : List.of("empty-head", "missing-head", "altered-head", "long-head", "empty-directory",
                "empty-file", "dangling-file", "malformed-file")) {
            Path root = Files.createDirectories(temp.resolve(defect));
            Path entry = root.resolve(".git");
            switch (defect) {
                case "empty-directory" -> Files.createDirectory(entry);
                case "empty-file" -> Files.createFile(entry);
                case "dangling-file" -> Files.writeString(entry, "gitdir: ../nowhere\n");
                case "malformed-file" -> Files.writeString(entry, "nothing Git writes\n");
                default -> {
                    Git.init().setDirectory(root.toFile()).call().close();
                    Files.delete(entry.resolve("HEAD"));
                    if (!defect.equals("missing-head")) Files.writeString(entry.resolve("HEAD"), switch (defect) {
                        case "empty-head" -> "";
                        case "altered-head" -> "reference: main\n";
                        default -> "a".repeat(64) + "\n";
                    });
                }
            }
            assertRefusedWithoutAPath(root, temp);
            assertRefusedWithoutAPath(Files.createDirectories(root.resolve("module")), temp);
        }
    }

    /** JGit does not recognise the detached HEAD of such a repository: its configuration still names the format. */
    @Test
    void aSha256RepositoryWithADetachedHeadIsRefusedByTheNameOfItsFormat(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("sha256"));
        Git.init().setDirectory(root.toFile()).call().close();
        Files.writeString(root.resolve(".git/HEAD"), "a".repeat(64) + "\n");
        Files.writeString(root.resolve(".git/config"),
                "[core]\n\trepositoryformatversion = 1\n[extensions]\n\tobjectformat = sha256\n");

        IOException refused = assertRefusedWithoutAPath(root, temp);

        assertEquals(UnsupportedObjectFormatException.sha256().getMessage(), refused.getMessage());
        assertEquals(UnsupportedObjectFormatException.class, refused.getClass());
    }

    /** The one above, which is valid, is not read in its place. */
    @Test
    @EnabledOnOs(OS.LINUX)
    void aGitDirectoryWithoutReadPermissionIsRefused(@TempDir Path temp) throws Exception {
        assumeFalse("root".equals(System.getProperty("user.name")), "root reads every directory");
        Git.init().setDirectory(temp.toFile()).call().close();
        Path root = Files.createDirectories(temp.resolve("locked"));
        Git.init().setDirectory(root.toFile()).call().close();
        Path entry = root.resolve(".git");
        Files.setPosixFilePermissions(entry, PosixFilePermissions.fromString("---------"));
        try {
            assertRefusedWithoutAPath(root, temp);
        } finally {
            Files.setPosixFilePermissions(entry, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static IOException assertRefusedWithoutAPath(Path root, Path temp) {
        ActivityQuery query = new ActivityQuery(Instant.parse("2026-01-01T00:00:00Z"), 100, 100, 1);
        IOException refused = org.junit.jupiter.api.Assertions.assertThrows(
                IOException.class, () -> new GitIntelligenceService().analyze(root, query), root.toString());
        assertFalse(PublicErrorMessages.looksSensitive(refused.getMessage()), refused.getMessage());
        assertFalse(refused.getMessage().contains(temp.getFileName().toString()), refused.getMessage());
        return refused;
    }

    @Test
    void anOldCommitterDateDoesNotHideMoreRecentAncestors(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("repo");
        Files.createDirectories(root);
        Instant recent = Instant.parse("2026-06-01T00:00:00Z");
        try (Git git = Git.init().setDirectory(root.toFile()).call()) {
            commit(git, root, "first.txt", "recent-oldest", recent);
            commit(git, root, "second.txt", "skewed-clock", Instant.parse("2001-01-01T00:00:00Z"));
            commit(git, root, "third.txt", "recent-newest", recent.plusSeconds(60));
        }

        ActivityReport report = new GitIntelligenceService().analyze(
                root, new ActivityQuery(Instant.parse("2026-01-01T00:00:00Z"), 100, 100, 1));

        // Git lists newest-first: third, second (dated 2001), first. Stopping at the old date lost "first".
        assertEquals(2, report.scannedCommitCount());
        assertTrue(report.files().stream().anyMatch(file -> file.path().equals("first.txt")));
        assertTrue(report.files().stream().noneMatch(file -> file.path().equals("second.txt")));
    }

    @Test
    void theGitEnvironmentCannotRedirectTheAnalysedRepository(@TempDir Path temp) throws Exception {
        Path requested = temp.resolve("requested");
        Path other = temp.resolve("other");
        Files.createDirectories(requested);
        Files.createDirectories(other);
        try (Git git = Git.init().setDirectory(requested.toFile()).call()) {
            commit(git, requested, "requested.txt", "requested", Instant.parse("2026-06-01T00:00:00Z"));
        }
        try (Git git = Git.init().setDirectory(other.toFile()).call()) {
            commit(git, other, "other.txt", "other", Instant.parse("2026-06-02T00:00:00Z"));
        }

        ProcessBuilder builder = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                GitEnvironmentProbe.class.getName(), requested.toString());
        builder.environment().put("GIT_DIR", other.resolve(".git").toString());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), output);
        assertTrue(output.contains("requested.txt") && !output.contains("other.txt"), output);
    }

    /** Runs in a child JVM so that GIT_DIR is really present in the process environment. */
    public static final class GitEnvironmentProbe {
        public static void main(String[] arguments) throws Exception {
            var report = new GitIntelligenceService().analyze(
                    Path.of(arguments[0]),
                    new ActivityQuery(Instant.EPOCH, 100, 100, 1));
            report.files().forEach(file -> System.out.println(file.path()));
        }
    }

    private static void commit(Git git, Path root, String file, String message, Instant when) throws Exception {
        Files.writeString(root.resolve(file), message + "\n");
        git.add().addFilepattern(file).call();
        var ident = new org.eclipse.jgit.lib.PersonIdent("Dev", "dev@example.com", when, java.time.ZoneOffset.UTC);
        git.commit().setMessage(message).setAuthor(ident).setCommitter(ident).call();
    }
}
