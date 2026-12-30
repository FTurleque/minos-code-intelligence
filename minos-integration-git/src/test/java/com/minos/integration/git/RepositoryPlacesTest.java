package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.RepositoryView;
import com.minos.testsupport.TestSymbolicLinks;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.util.FS;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The places an analysed repository names are local, and named within a limit; the ordinary ones are followed. */
@Timeout(120)
class RepositoryPlacesTest {

    static final String OUTSIDE =
            OS.WINDOWS.isCurrentOs() ? "//share.invalid/share/place" : "/proc/self/place";

    @TempDir
    Path temp;

    private Path root;
    private Path gitDirectory;
    private GitExecutable git;

    @BeforeEach
    void createRepository() throws Exception {
        git = GitExecutable.of(temp.resolve("home"));
        root = repository("repository");
        gitDirectory = root.resolve(".git");
    }

    // Ordinary uses.

    @Test
    void aLinkedWorktreeIsRead() throws Exception {
        git.run(root, "worktree", "add", "--quiet", "../linked", "-b", "other");

        RepositoryView view = inspect(temp.resolve("linked"));

        assertEquals("other", view.branch());
        assertEquals(temp.resolve("linked").toRealPath().toString(), view.workTree());
        assertTrue(view.clean());
    }

    @Test
    void aSubmoduleIsRead() throws Exception {
        Path module = repository("module");
        git.run(root, "-c", "protocol.file.allow=always", "submodule", "--quiet", "add", slashed(module), "inside");
        git.run(root, "commit", "--quiet", "--message", "module");
        // Under an elevated Windows account, Git creates this directory for the user while the files of this
        // process belong to the administrators: MINOS would refuse it for its owner, which is not tested here.
        ownedAsNewFiles(gitDirectory.resolve("modules/inside"));

        RepositoryView view = inspect(root.resolve("inside"));

        assertEquals(root.resolve("inside").toRealPath().toString(), view.workTree());
        assertTrue(view.clean());
        assertTrue(inspect(root).limitations().contains("SUBMODULES_NOT_ANALYSED"));
    }

    @Test
    void aRepositoryThatBorrowsItsObjectsIsRead() throws Exception {
        git.run(temp, "clone", "--quiet", "--shared", slashed(root), "shared");
        git.run(temp, "clone", "--quiet", "--shared", slashed(temp.resolve("shared")), "again");

        assertEquals(1, commits(temp.resolve("shared")));
        assertEquals(1, commits(temp.resolve("again")));
    }

    @Test
    void aBareRepositoryIsRead() throws Exception {
        git.run(temp, "clone", "--quiet", "--bare", slashed(root), "bare");

        assertEquals(1, commits(temp.resolve("bare")));
    }

    @Test
    void aWorkTreeTheConfigurationNamesIsRead() throws Exception {
        Files.createDirectories(root.resolve("below"));
        append(gitDirectory.resolve("config"), "[core]\n\tworktree = ../../repository\n");

        assertEquals(root.toRealPath().toString(), inspect(root.resolve("below")).workTree());
    }

    @Test
    void aRepositoryThatBorrowsFromItselfIsRead() throws Exception {
        write(gitDirectory.resolve("objects/info/alternates"), "\n../objects\n# comment\nabsent\n");

        assertEquals(1, commits(root));
    }

    @Test
    void anOrdinaryDirectoryWithFilesOfTheseNamesIsNoRepository() throws Exception {
        Path project = Files.createDirectories(root.resolve("project"));
        write(project.resolve("commondir"), OUTSIDE);
        write(project.resolve("HEAD"), "ref: refs/heads/main\n");

        assertEquals(root.toRealPath().toString(), inspect(project).workTree());
    }

    // Places that are not local.

    @Test
    void theGitDirectoryIsLocal() throws Exception {
        Path project = Files.createDirectories(root.resolve("project"));
        write(project.resolve(".git"), "gitdir: " + OUTSIDE + "\n");

        assertRefused(project, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    void theSharedDirectoryIsLocal() throws Exception {
        write(gitDirectory.resolve("commondir"), OUTSIDE + "\n");

        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
        assertEquals(RepositoryPlaces.NOT_LOCAL, assertThrows(IOException.class,
                () -> new TrustedRepositoryOpening(null).openExact(root)).getMessage());
    }

    @Test
    void theWorkTreeIsLocal() throws Exception {
        String configuration = Files.readString(gitDirectory.resolve("config"));
        append(gitDirectory.resolve("config"), "[core]\n\tworktree = " + OUTSIDE + "\n");
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);

        write(gitDirectory.resolve("config"), configuration);
        write(gitDirectory.resolve("gitdir"), OUTSIDE + "/.git\n");
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    void theObjectDirectoriesAreLocalAtEveryLevel() throws Exception {
        write(gitDirectory.resolve("objects/info/alternates"), OUTSIDE + "\n");
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);

        Path second = Files.createDirectories(temp.resolve("second/info")).getParent();
        write(second.resolve("info/alternates"), OUTSIDE + "\n");
        write(gitDirectory.resolve("objects/info/alternates"), slashed(second) + "\n");
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    void theRepositoryObjectsAreBorrowedFromFollowsTheSameRules() throws Exception {
        git.run(temp, "clone", "--quiet", "--shared", slashed(root), "shared");
        String configuration = Files.readString(gitDirectory.resolve("config"));
        append(gitDirectory.resolve("config"), "[include]\n\tpath = " + OUTSIDE + "\n");
        assertThrows(IOException.class, () -> inspect(temp.resolve("shared")));

        write(gitDirectory.resolve("config"), configuration);
        assertEquals(1, commits(temp.resolve("shared")));
        write(gitDirectory.resolve("commondir"), OUTSIDE);
        assertRefused(temp.resolve("shared"), RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    void aLinkIsJudgedByWhereItLeads() throws Exception {
        for (String entry : new String[] {".git/objects/info/alternates", ".git/commondir", ".git/packed-refs"}) {
            TestSymbolicLinks.createOrSkip(root.resolve(entry), Path.of(OUTSIDE));
            assertRefused(root, RepositoryPlaces.NOT_LOCAL);
            Files.delete(root.resolve(entry));
        }
        Path aside = temp.resolve("aside");
        for (String entry : new String[] {"HEAD", "refs", "refs/heads", "reftable", "info", "objects", "objects/pack"}) {
            Path place = gitDirectory.resolve(entry);
            boolean present = Files.exists(place);
            if (present) Files.move(place, aside);
            TestSymbolicLinks.createOrSkip(place, Path.of(OUTSIDE));
            assertRefused(root, RepositoryPlaces.NOT_LOCAL);
            Files.delete(place);
            if (present) Files.move(aside, place);
        }
        assertEquals(1, commits(root));
        Path project = Files.createDirectories(root.resolve("project"));
        TestSymbolicLinks.createOrSkip(project.resolve(".git"), Path.of(OUTSIDE));
        assertRefused(project, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aPlaceOnTheShareOfTheProjectIsAccepted() {
        LocalFileLookup lookup = new LocalFileLookup(Path.of("\\\\server\\projects\\minos"));

        assertTrue(lookup.isLocal(Path.of("//SERVER/Projects/other").getRoot()));
        assertTrue(lookup.isLocal(Path.of("D:\\")));
        assertFalse(lookup.isLocal(Path.of("//server/private/other").getRoot()));
        assertFalse(lookup.isLocal(Path.of("//server.invalid/projects/other").getRoot()));
    }

    @Test
    void theReferenceHeadNamesIsAnOrdinaryFile() throws Exception {
        Path head = gitDirectory.resolve("HEAD");
        write(head, "ref: refs/heads/../heads/main\n");
        assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());
        write(head, "ref: refs/heads/next\n");
        write(gitDirectory.resolve("refs/heads/next"), "ref: refs/heads/main\n");
        assertEquals(1, commits(root));
        write(gitDirectory.resolve("refs/heads/next"), "ref: hooks/main\n");
        assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());

        Files.delete(gitDirectory.resolve("refs/heads/next"));
        assertEquals(0, commits(root));
        TestSymbolicLinks.createOrSkip(gitDirectory.resolve("refs/heads/next"), Path.of(OUTSIDE));
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    void theNumberOfReferencesHeadGoesThroughIsExact() throws Exception {
        for (int name = 1; name < 5; name++) {
            write(gitDirectory.resolve("refs/heads/r" + name), "ref: refs/heads/r" + (name + 1) + "\n");
        }
        Files.copy(gitDirectory.resolve("refs/heads/main"), gitDirectory.resolve("refs/heads/r5"));
        write(gitDirectory.resolve("HEAD"), "ref: refs/heads/r1\n");
        assertEquals(1, commits(root));

        write(gitDirectory.resolve("refs/heads/r0"), "ref: refs/heads/r1\n");
        write(gitDirectory.resolve("HEAD"), "ref: refs/heads/r0\n");
        assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());
    }

    @Test
    void headIsAnIdentifierOrAReference() throws Exception {
        git.run(root, "worktree", "add", "--quiet", "../linked", "-b", "other");
        Path elsewhere = Files.copy(gitDirectory.resolve("refs/heads/main"), temp.resolve("elsewhere"));
        TestSymbolicLinks.createOrSkip(gitDirectory.resolve("refs/HEAD"), elsewhere);
        assertHeadIsRequired();
    }

    @Test
    @Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void headIsRequiredBeforeAnyOtherFile() throws Exception {
        git.run(root, "worktree", "add", "--quiet", "../linked", "-b", "other");
        assertEquals(0, new ProcessBuilder("mkfifo", gitDirectory.resolve("refs/HEAD").toString()).start().waitFor());
        assertHeadIsRequired();
    }

    private void assertHeadIsRequired() throws Exception {
        String id = Files.readString(gitDirectory.resolve("refs/heads/main")).trim();
        Path linked = temp.resolve("linked");
        Path head = gitDirectory.resolve("worktrees/linked/HEAD");
        for (String content : new String[] {"", "other\n", "ref: ", "ref:refs/heads/main", id.substring(1),
                "g" + id.substring(1), padded(4096)}) {
            write(head, content);
            assertRefused(linked, TrustedRepositoryOpening.unusable().getMessage());
        }
        Files.delete(head);
        assertRefused(linked, TrustedRepositoryOpening.unusable().getMessage());
        Files.createDirectory(head);
        assertRefused(linked, TrustedRepositoryOpening.unusable().getMessage());
        Files.delete(head);
        write(gitDirectory.resolve("HEAD"), padded(4096));
        assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());

        for (String content : new String[] {padded(4095), id, id + "\n", id.toUpperCase(Locale.ROOT)}) {
            write(gitDirectory.resolve("HEAD"), content);
            assertEquals(1, commits(root), content.trim());
        }
        write(gitDirectory.resolve("HEAD"), "ref: refs/heads/unborn\n");
        assertEquals(0, commits(root));

        write(head, "ref: refs/heads/main\n");
        for (Path place : List.of(gitDirectory.resolve("HEAD"), gitDirectory.resolve("refs/heads/next"))) {
            write(gitDirectory.resolve("HEAD"), "ref: refs/heads/next\n");
            write(gitDirectory.resolve("refs/heads/next"), "ref: refs/heads/main\n");
            write(place, "ref: refs/heads/main\n");
            for (String content : new String[] {"g" + id.substring(1), id.substring(1) + "\n", "x".repeat(5000)}) {
                write(gitDirectory.resolve("refs/heads/main"), content);
                assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());
                assertRefused(linked, TrustedRepositoryOpening.unusable().getMessage());
            }
            for (String content : new String[] {"", id.substring(1)}) {
                write(gitDirectory.resolve("refs/heads/main"), content);
                assertEquals(0, commits(root));
                assertEquals(0, commits(linked));
            }
            write(gitDirectory.resolve("refs/heads/main"), id);
            assertEquals(1, commits(root));
        }
    }

    private static String padded(int length) {
        String reference = "ref: refs/heads/main";
        return reference + " ".repeat(length - reference.length());
    }

    /** The name is the one JGit reads, which ends at the last byte that is not an ASCII space. */
    @Test
    void theNameOfAReferenceIsTheOneThatIsRead() throws Exception {
        write(gitDirectory.resolve("HEAD"), "ref: refs/heads/a\u2003\n");
        write(gitDirectory.resolve("refs/heads/a\u2003"), "ref: hooks/main\n");

        assertRefused(root, TrustedRepositoryOpening.unusable().getMessage());
    }

    @Test
    void aRepositoryInTheReftableFormatIsRefused() throws Exception {
        append(gitDirectory.resolve("config"), "[extensions]\n\trefStorage = reftable\n");
        assertRefused(root, RepositoryPlaces.REFTABLE_NOT_READ);
        assertEquals("The Git repository stores its references in the reftable format, which MINOS does not read",
                RepositoryPlaces.REFTABLE_NOT_READ);
    }

    @Test
    void aPathThatGoesBackUpFromNothingIsRefused() throws Exception {
        LocalFileLookup lookup = new LocalFileLookup(root);
        TestSymbolicLinks.createOrSkip(root.resolve("back"), Path.of("absent/../file.txt"));
        assertThrows(IOException.class, () -> lookup.find(root.resolve("back")));
        Files.delete(root.resolve("back"));
        TestSymbolicLinks.createOrSkip(root.resolve("back"), Path.of("file.txt/../file.txt"));
        assertThrows(IOException.class, () -> lookup.find(root.resolve("back")));
        Files.delete(root.resolve("back"));
        TestSymbolicLinks.createOrSkip(root.resolve("back"), Path.of(".git/../file.txt"));
        assertEquals(root.resolve("file.txt").toRealPath(), lookup.find(root.resolve("back")).path().toRealPath());
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void theSharedDirectoryDoesNotGoBackUpFromNothing() throws Exception {
        write(gitDirectory.resolve("commondir"), "absent/../../.git\n");

        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    /** The user chose the place of the project; the repository did not choose more than what is next to it. */
    @Test
    @EnabledOnOs(OS.LINUX)
    void aProjectInTheSharedMemoryIsRead() throws Exception {
        Path memory = Files.createTempDirectory(Path.of("/dev/shm"), "c39");
        try {
            git.run(temp, "clone", "--quiet", slashed(root), memory.resolve("project").toString());
            Path project = memory.resolve("project");
            append(project.resolve(".git/config"), "[include]\n\tpath = more\n");
            write(project.resolve(".git/more"), "[core]\n\tabbrev = 8\n");
            Path below = Files.createDirectories(project.resolve("below"));
            assertEquals(1, commits(project));
            assertEquals(1, commits(below));

            for (String place : new String[] {"/dev/zero", "/proc/self/environ", "/dev/fd/0", "/sys/kernel"}) {
                write(project.resolve(".git/objects/info/alternates"), place + "\n");
                assertRefused(project, RepositoryPlaces.NOT_LOCAL);
            }
        } finally {
            try (var files = Files.walk(memory)) {
                files.sorted(java.util.Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
            }
        }
        write(gitDirectory.resolve("objects/info/alternates"), "/dev/shm\n");
        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    @Test
    @Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aSpecialFileInThePlaceOfAReferenceIsRefused() throws Exception {
        Files.delete(gitDirectory.resolve("refs/heads/main"));
        assertEquals(0, new ProcessBuilder("mkfifo", gitDirectory.resolve("refs/heads/main").toString()).start().waitFor());

        assertRefused(root, RepositoryPlaces.NOT_LOCAL);
    }

    // Limits.

    @Test
    void aFileThatNamesAPlaceHasALimit() throws Exception {
        Path entry = gitDirectory.resolve("commondir");
        write(entry, "." + " ".repeat(RepositoryPlaces.MAX_POINTER_BYTES - 1));
        assertEquals(1, commits(root));
        write(entry, "." + " ".repeat(RepositoryPlaces.MAX_POINTER_BYTES));
        assertRefused(root, RepositoryPlaces.BEYOND_LIMITS);
        Files.delete(entry);

        Path project = Files.createDirectories(root.resolve("project"));
        write(project.resolve(".git"), "gitdir: ../.git\n" + " ".repeat(RepositoryPlaces.MAX_POINTER_BYTES));
        assertRefused(project, RepositoryPlaces.BEYOND_LIMITS);
    }

    @Test
    void theNumberOfObjectDirectoriesIsExact() throws Exception {
        Path alternates = gitDirectory.resolve("objects/info/alternates");
        write(alternates, "absent\n".repeat(RepositoryPlaces.MAX_ALTERNATES));
        assertEquals(1, commits(root));
        write(alternates, "absent\n".repeat(RepositoryPlaces.MAX_ALTERNATES + 1));
        assertRefused(root, RepositoryPlaces.BEYOND_LIMITS);
    }

    @Test
    void theListsKeptWholeHaveALimit() throws Exception {
        for (String list : new String[] {"packed-refs", "shallow"}) {
            long maximum = list.equals("shallow")
                    ? RepositoryPlaces.MAX_SHALLOW_BYTES : RepositoryPlaces.MAX_PACKED_REFS_BYTES;
            RepositoryPlaces places = new RepositoryPlaces(root, FS.DETECTED);
            try (RandomAccessFile file = new RandomAccessFile(gitDirectory.resolve(list).toFile(), "rw")) {
                file.setLength(maximum);
                places.requireBeforeReading(gitDirectory.toFile(), gitDirectory.toFile());
                file.setLength(maximum + 1);
            }
            assertRefused(root, RepositoryPlaces.BEYOND_LIMITS);
            Files.delete(gitDirectory.resolve(list));
        }
    }

    private Path repository(String name) throws Exception {
        Path directory = temp.resolve(name);
        try (Git created = Git.init().setDirectory(directory.toFile()).setInitialBranch("main").call()) {
            write(directory.resolve("file.txt"), "content\n");
            created.add().addFilepattern(".").call();
            created.commit().setMessage("first").setAuthor("Ada", "ada@example.invalid")
                    .setCommitter("Ada", "ada@example.invalid").setSign(false).call();
        }
        return directory;
    }

    private void ownedAsNewFiles(Path directory) throws IOException {
        UserPrincipal owner = Files.getOwner(Files.createTempFile(temp, "owner", ".probe"));
        if (!Files.getOwner(directory).equals(owner)) Files.setOwner(directory, owner);
    }

    private static RepositoryView inspect(Path project) throws IOException {
        return new GitIntelligenceService().inspect(project);
    }

    private static int commits(Path project) throws IOException {
        return new GitIntelligenceService()
                .analyze(project, new ActivityQuery(Instant.EPOCH, 10, 10, 1)).recentCommits().size();
    }

    private void assertRefused(Path project, String message) {
        IOException refused = assertThrows(IOException.class, () -> inspect(project));
        assertEquals(message, refused.getMessage());
        for (String place : List.of(OUTSIDE, temp.toString())) assertFalse(refused.getMessage().contains(place));
    }

    private static void append(Path file, String text) throws IOException {
        Files.writeString(file, Files.readString(file) + text);
    }

    private static void write(Path file, String text) throws IOException {
        Files.writeString(file, text);
    }

    private static String slashed(Path path) {
        return path.toString().replace('\\', '/');
    }
}
