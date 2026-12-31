package com.minos.integration.git;

import com.minos.domain.git.RepositoryView;
import com.minos.git.ProjectFileListing;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;
import com.minos.testsupport.TestSymbolicLinks;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.storage.file.FileBasedConfig;
import org.eclipse.jgit.util.FS;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The configuration of an analysed repository is read within fixed limits, whoever asks for it; within them, it gives
 * the values JGit gives.
 */
@Timeout(120)
class DeclaredConfigurationTest {

    private static final Duration PROMPT = Duration.ofSeconds(20);
    private static final String BEYOND_LIMITS =
            "The Git repository configuration exceeds the limits within which MINOS reads it";
    private static final String NOT_LOCAL =
            "The Git repository configuration includes a file that is not a local regular file";

    @TempDir
    Path temp;

    private Path root;
    private Path configuration;

    @BeforeEach
    void createRepository() throws Exception {
        root = temp.resolve("repository");
        Git.init().setDirectory(root.toFile()).setInitialBranch("main").call().close();
        configuration = root.resolve(".git/config");
    }

    @Test
    void inclusionsWithinInclusionsAreCounted() throws Exception {
        int perFile = 4;
        for (int level = 0; level < 8; level++) {
            Files.writeString(root.resolve(".git/level" + level), include("level" + (level + 1)).repeat(perFile));
        }
        Files.writeString(root.resolve(".git/level8"), "[user]\n\tname = Ada\n");
        append(include("level0"));

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theNumberOfInclusionsIsExact() throws Exception {
        Files.writeString(root.resolve(".git/shared"), "[user]\n\tname = Ada\n");
        append(include("shared").repeat(DeclaredConfiguration.MAX_INCLUSIONS));
        assertNotNull(inspect());

        append(include("shared"));

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theVolumeOfTheInclusionsIsCountedEachTimeOneIsRead() throws Exception {
        String comments = ("# " + "c".repeat(97) + "\n").repeat(DeclaredConfiguration.MAX_BYTES / 300);
        Files.writeString(root.resolve(".git/shared"), comments);
        append(include("shared").repeat(2));
        assertNotNull(inspect());

        append(include("shared"));

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theVolumeOfTheFileIsExact() throws Exception {
        String line = "# " + "c".repeat(97) + "\n";
        int missing = DeclaredConfiguration.MAX_BYTES - (int) Files.size(configuration);
        append(line.repeat(missing / line.length()) + "\n".repeat(missing % line.length()));
        assertNotNull(inspect());

        append("\n");

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theLengthOfALineIsExact() throws Exception {
        append("[user]" + "#".repeat(DeclaredConfiguration.MAX_LINE_BYTES - 6) + "\n");
        assertNotNull(inspect());

        append("[user]" + "#".repeat(DeclaredConfiguration.MAX_LINE_BYTES - 5) + "\n");

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void aLineBeyondTheLengthIsRefusedInTheLastLineToo() throws Exception {
        append("[user]" + "#".repeat(DeclaredConfiguration.MAX_BYTES / 2));

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theNumberOfFilterDriversIsExact() throws Exception {
        for (int driver = 0; driver < DeclaredConfiguration.MAX_FILTER_DRIVERS; driver++) append(filter(driver));
        assertTrue(inspect().limitations().contains("REPOSITORY_FILTERS_NOT_APPLIED"));

        append(filter(DeclaredConfiguration.MAX_FILTER_DRIVERS));

        assertRefused(BEYOND_LIMITS);
    }

    @Test
    void theConfigurationOfAWorktreeHasTheSameLimits() throws Exception {
        Files.writeString(root.resolve(".git/config.worktree"),
                "[user]" + "#".repeat(DeclaredConfiguration.MAX_LINE_BYTES) + "\n");

        IOException refused = assertThrows(IOException.class, () -> assertTimeoutPreemptively(PROMPT, () -> list(root)));

        assertEquals(BEYOND_LIMITS, refused.getMessage());
    }

    @Test
    void theConfigurationSharedByALinkedWorktreeHasTheSameLimits() throws Exception {
        Path linkedGitDirectory = Files.createDirectories(root.resolve(".git/worktrees/linked"));
        Path linked = Files.createDirectories(temp.resolve("linked"));
        Files.writeString(linkedGitDirectory.resolve("commondir"), "../..\n");
        Files.writeString(linkedGitDirectory.resolve("HEAD"), "ref: refs/heads/main\n");
        Files.writeString(linkedGitDirectory.resolve("gitdir"), linked.resolve(".git") + "\n");
        Files.writeString(linked.resolve(".git"), "gitdir: " + slashed(linkedGitDirectory) + "\n");
        assertEquals(linked.toRealPath().toString(), new GitIntelligenceService().inspect(linked).workTree());

        append("[user]" + "#".repeat(DeclaredConfiguration.MAX_LINE_BYTES) + "\n");

        assertEquals(BEYOND_LIMITS,
                assertThrows(IOException.class, () -> new GitIntelligenceService().inspect(linked)).getMessage());
    }

    @Test
    void theLimitsHoldForAMaterializedRepositoryToo() throws Exception {
        append("[user]" + "#".repeat(DeclaredConfiguration.MAX_LINE_BYTES) + "\n");

        IOException refused = assertThrows(IOException.class,
                () -> new TrustedRepositoryOpening(null).openExact(root).repository().close());

        assertEquals(BEYOND_LIMITS, refused.getMessage());
    }

    @Test
    void theValuesAreThoseJGitReads() throws Exception {
        Path outside = Files.writeString(temp.resolve("outside"), "[user]\n\temail = ada@example.invalid\n");
        Files.write(root.resolve(".git/marked"), "\ufeff[user]\n\tname = \u00c9va\n".getBytes(StandardCharsets.UTF_8));
        Files.createDirectory(root.resolve(".git/folder"));
        append(include("marked") + include(slashed(outside)) + include("absent") + include("folder")
                + include("marked/below-a-file") + "[include \"named\"]\n\tpath = ../nested/../.git/marked\n"
                + "[includeIf \"gitdir:/\"]\n\tpath = " + slashed(outside) + "\n[core]\n\tautocrlf = input ; kept\n");
        FileBasedConfig expected = new FileBasedConfig(configuration.toFile(), FS.DETECTED);
        expected.load();

        Config declared = DeclaredConfiguration.read(configuration.toFile(), FS.DETECTED);

        assertEquals("\u00c9va", declared.getString("user", null, "name"));
        assertEquals(expected.toText(), declared.toText());
        for (String section : expected.getSections()) {
            for (String name : expected.getNames(section)) {
                assertEquals(List.of(expected.getStringList(section, null, name)),
                        List.of(declared.getStringList(section, null, name)), section + "." + name);
            }
        }
        assertNotNull(inspect());
    }

    @Test
    void aMissingConfigurationIsEmpty() throws Exception {
        assertTrue(DeclaredConfiguration.read(temp.resolve("absent").toFile(), FS.DETECTED).getSections().isEmpty());
    }

    @Test
    void anInclusionInACircleIsInvalid() throws Exception {
        append(include("config"));

        assertRefused("The Git repository configuration is invalid");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void anInclusionOutsideTheLocalDrivesIsRefused() throws Exception {
        String before = Files.readString(configuration);
        for (String path : new String[] {"//share.invalid/share/file", "\\\\\\\\share.invalid\\\\share\\\\file",
                "//./pipe/other", "//?/UNC/share.invalid/share/file", "NUL", "nul.txt", "COM1", "C:other"}) {
            Files.writeString(configuration, before + include(path));

            assertRefused(NOT_LOCAL);
        }
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void anInclusionInASystemDirectoryIsRefused() throws Exception {
        String before = Files.readString(configuration);
        for (String path : new String[] {"/dev/null", "/dev/zero", "//dev/zero", "/tmp/../dev/zero", "/proc/self/environ"}) {
            Files.writeString(configuration, before + include(path));

            assertRefused(NOT_LOCAL);
        }
    }

    @Test
    void anInclusionReachedThroughLinksIsReadWhenItIsLocal() throws Exception {
        Files.writeString(temp.resolve("target"), "[user]\n\tname = Linked\n");
        link(root.resolve(".git/second"), Path.of("..", "..", "target"));
        link(root.resolve(".git/first"), root.resolve(".git/second"));
        append(include("first"));

        assertEquals("Linked", DeclaredConfiguration.read(configuration.toFile(), FS.DETECTED)
                .getString("user", null, "name"));
        assertNotNull(inspect());
    }

    @Test
    void aConfigurationThatIsALocalLinkIsRead() throws Exception {
        Path moved = Files.move(configuration, temp.resolve("moved"));
        link(configuration, moved);

        assertNotNull(inspect());
    }

    @Test
    void aLinkThatLeadsToItselfIsRefused() throws Exception {
        link(root.resolve(".git/loop"), Path.of("loop"));
        append(include("loop"));

        assertRefused(NOT_LOCAL);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aLinkThatLeavesTheLocalDrivesIsRefused() throws Exception {
        link(root.resolve(".git/remote"), Path.of("\\\\share.invalid\\share\\file"));
        append(include("remote"));

        assertRefused(NOT_LOCAL);
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aLinkToASystemDirectoryIsRefused() throws Exception {
        link(root.resolve(".git/system"), Path.of("/dev"));
        append(include("system/zero"));

        assertRefused(NOT_LOCAL);
    }

    @Test
    @Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aSpecialFileIsNotLookedUp() throws Exception {
        Path pipe = temp.resolve("pipe");
        assertEquals(0, new ProcessBuilder("mkfifo", pipe.toString()).start().waitFor());
        LocalFileLookup lookup = new LocalFileLookup();

        assertThrows(IOException.class, () -> lookup.regularFile(pipe));
    }

    @Test
    void theLookupFindsNoFileWhereThereIsNone() throws Exception {
        LocalFileLookup lookup = new LocalFileLookup();

        assertNull(lookup.regularFile(temp.resolve("absent/file")));
        assertNull(lookup.regularFile(temp));
        assertEquals(configuration.toRealPath(), lookup.regularFile(root.toRealPath().resolve("../repository/.git/config")));
    }

    private static void link(Path link, Path target) throws IOException {
        TestSymbolicLinks.createOrSkip(link, target);
    }

    private RepositoryView inspect() {
        return assertTimeoutPreemptively(PROMPT, () -> new GitIntelligenceService().inspect(root));
    }

    private void assertRefused(String message) {
        IOException refused = assertThrows(IOException.class,
                () -> assertTimeoutPreemptively(PROMPT, () -> new GitIntelligenceService().inspect(root)));
        assertEquals(message, refused.getMessage());
        assertFalse(refused.getMessage().contains(temp.toString()));
    }

    private static ProjectFileListing.FileListing list(Path project) throws IOException {
        return new GitProjectFileListing().list(project, ProjectIgnoreRules.load(project), SourceBudgetPolicy.DEFAULT);
    }

    private void append(String text) throws IOException {
        Files.writeString(configuration, Files.readString(configuration) + text);
    }

    private static String include(String path) {
        return "[include]\n\tpath = " + path + "\n";
    }

    private static String filter(int driver) {
        return "[filter \"d" + driver + "\"]\n\tclean = none\n";
    }

    private static String slashed(Path path) {
        return path.toString().replace('\\', '/');
    }
}
