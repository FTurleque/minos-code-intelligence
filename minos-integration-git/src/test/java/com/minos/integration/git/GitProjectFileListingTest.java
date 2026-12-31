package com.minos.integration.git;

import com.minos.git.ProjectFileListing.FileListing;
import com.minos.git.ProjectFileListing.ListedFile;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.storage.file.FileBasedConfig;
import org.eclipse.jgit.util.FS;
import org.eclipse.jgit.util.SystemReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.UserPrincipal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The files of a project under the complete exclusion rules of Git. A rule that cannot be read or applied refuses the
 * listing: it never gives a wider one.
 */
class GitProjectFileListingTest {

    @TempDir
    Path temp;
    /** The configuration directory of the user, away from the one of this machine. */
    private Path userConfiguration;

    @BeforeEach
    void isolateTheUserConfiguration() throws Exception {
        userConfiguration = Files.createDirectories(temp.resolve("user-configuration"));
        SystemReader host = SystemReader.getInstance();
        SystemReader.setInstance(new SystemReader.Delegate(host) {
            @Override
            public FileBasedConfig openUserConfig(Config parent, FS fs) {
                return new FileBasedConfig(parent, userConfiguration.resolve("gitconfig").toFile(), fs);
            }

            @Override
            public FileBasedConfig openSystemConfig(Config parent, FS fs) {
                return new FileBasedConfig(parent, userConfiguration.resolve("system-gitconfig").toFile(), fs);
            }

            @Override
            public FileBasedConfig openJGitConfig(Config parent, FS fs) {
                return new FileBasedConfig(parent, userConfiguration.resolve("jgitconfig").toFile(), fs);
            }

            @Override
            public Path getXdgConfigDirectory(FS fs) {
                return userConfiguration;
            }
        });
    }

    @AfterEach
    void restoreTheUserConfiguration() {
        SystemReader.setInstance(null);
    }

    // -- the rules --------------------------------------------------------------------------

    @Test
    void aNestedRuleSetsAsideAFileOfItsDirectoryOnly() throws Exception {
        Path root = repository("repo");
        write(root, "docs/.gitignore", "brouillon.md\n");
        write(root, "docs/brouillon.md", "x");
        write(root, "docs/guide.md", "x");
        write(root, "brouillon.md", "x");

        FileListing listing = list(root);

        assertTrue(listing.gitRulesApplied());
        assertEquals(List.of("brouillon.md", "docs/.gitignore", "docs/guide.md"), paths(listing));
    }

    @Test
    void aNegationBringsBackAFileButNeverOneOfAnIgnoredDirectory() throws Exception {
        Path root = repository("repo");
        write(root, ".git/info/exclude", "*.md\n");
        write(root, ".gitignore", "!garde.md\nprive/\n!prive/garde.md\n");
        write(root, "garde.md", "x");
        write(root, "autre.md", "x");
        write(root, "docs/.gitignore", "!page.md\n");
        write(root, "docs/page.md", "x");
        write(root, "prive/garde.md", "x");

        assertEquals(List.of(".gitignore", "docs/.gitignore", "docs/page.md", "garde.md"), paths(list(root)));
    }

    @Test
    void theLocalExclusionFileOfTheRepositoryApplies() throws Exception {
        Path root = repository("repo");
        write(root, ".git/info/exclude", "prive.md\n");
        write(root, "prive.md", "x");
        write(root, "docs/prive.md", "x");
        write(root, "guide.md", "x");

        assertEquals(List.of("guide.md"), paths(list(root)));
    }

    @Test
    void aRuleWinsOverTheFactThatGitTracksTheFile() throws Exception {
        Path root = repository("repo");
        write(root, "suivi.md", "x");
        write(root, "guide.md", "x");
        commitAll(root);
        write(root, ".gitignore", "suivi.md\n");

        assertEquals(List.of(".gitignore", "guide.md"), paths(list(root)));
    }

    @Test
    void theRulesAboveAProjectThatIsASubdirectoryApply() throws Exception {
        Path root = repository("mono");
        write(root, ".gitignore", "*.local.md\n/service/anchored.md\n");
        write(root, "equipe/.gitignore", "service/interne.md\n");
        write(root, "equipe/service/interne.md", "x");
        write(root, "equipe/service/a.local.md", "x");
        write(root, "equipe/service/anchored.md", "x");
        write(root, "equipe/service/guide.md", "x");
        write(root, "equipe/voisin.md", "x");

        FileListing listing = list(root.resolve("equipe/service"));

        assertTrue(listing.gitRulesApplied());
        assertEquals(List.of("anchored.md", "guide.md"), paths(listing));
    }

    @Test
    void aProjectInADirectoryGitIgnoresHasNoFile() throws Exception {
        Path root = repository("mono");
        write(root, ".gitignore", "atelier/\n");
        write(root, "atelier/projet/guide.md", "x");

        FileListing listing = list(root.resolve("atelier/projet"));

        assertTrue(listing.gitRulesApplied());
        assertEquals(List.of(), paths(listing));
    }

    @Test
    void theExclusionFileOfTheUserApplies() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        write(root, "guide.md", "x");
        write(userConfiguration, "git/ignore", "note.md\n");
        assertEquals(List.of("guide.md"), paths(list(root)), "default place");

        Path chosen = write(userConfiguration, "excludes", "guide.md\n");
        write(userConfiguration, "gitconfig", "[core]\n\texcludesFile = " + portable(chosen) + "\n");
        assertEquals(List.of("note.md"), paths(list(root)), "core.excludesFile");

        Files.delete(chosen);
        assertEquals(List.of("guide.md", "note.md"), paths(list(root)), "a missing file holds no rule");
    }

    @Test
    void theExclusionFileARepositoryNamesMustLieInItsWorkTree() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        write(root, "guide.md", "x");
        write(root, "outils/exclus", "note.md\n");
        configure(root, "excludesFile", "outils/exclus");
        assertEquals(List.of("guide.md", "outils/exclus"), paths(list(root)));

        Path outside = write(temp, "outside", "note.md\n");
        for (String elsewhere : List.of(portable(outside), "../outside", ".", "//host.invalid/share/rules",
                "~/outside", "~autre/outside", "%(prefix)/outside", ":(optional)outside")) {
            configure(root, "excludesFile", elsewhere);
            String message = refusal(root).getMessage();
            assertTrue(message.contains("core.excludesFile"), message);
            assertFalse(message.contains("outside:") || message.contains("host.invalid"), message);
        }
    }

    @Test
    void theCaseIsIgnoredWhenTheRepositorySaysSo() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", "Prive.md\nDOCS/Interne/\n[[:upper:]]zero.md\n");
        write(root, "PRIVE.md", "x");
        write(root, "docs/interne/a.md", "x");
        write(root, "azero.md", "x");
        write(root, "guide.md", "x");

        configure(root, "ignoreCase", "true");
        assertEquals(List.of(".gitignore", "guide.md"), paths(list(root)));

        configure(root, "ignoreCase", "false");
        assertEquals(List.of(".gitignore", "PRIVE.md", "azero.md", "docs/interne/a.md", "guide.md"), paths(list(root)));
    }

    @Test
    void aByteOrderMarkAndWindowsLineEndsDoNotHideARule() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", "\uFEFFprive.md\r\n\r\n# note\r\nautre.md\r\n");
        write(root, "prive.md", "x");
        write(root, "autre.md", "x");
        write(root, "guide.md", "x");

        assertEquals(List.of(".gitignore", "guide.md"), paths(list(root)));
    }

    @Test
    void theRulesOfMinosApplyToo() throws Exception {
        Path root = repository("repo");
        write(root, ".minosignore", "prive/\n");
        write(root, "prive/a.md", "x");
        write(root, "node_modules/lib/b.md", "x");
        write(root, "guide.md", "x");

        assertEquals(List.of(".minosignore", "guide.md"), paths(list(root)));
    }

    @Test
    void anIgnoredDirectoryIsNotWalked() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", "volumineux/\n");
        for (int index = 0; index < 40; index++) write(root, "volumineux/d" + index + "/f.md", "x");
        write(root, "guide.md", "x");

        // Two files allowed: sixteen entries walked at most, fewer than the ignored directory holds.
        assertEquals(List.of(".gitignore", "guide.md"),
                paths(listing().list(root, ProjectIgnoreRules.load(root), new SourceBudgetPolicy(2, 1_000))));
    }

    /** The reference is Git itself, on the forms a rule may take, with and without the case. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theListedFilesAreThoseGitDoesNotIgnore(boolean ignoreCase) throws Exception {
        GitExecutable git = GitExecutable.of(temp.resolve("home"));
        Path root = git.init(temp.resolve("reference"), "sha1");
        configure(root, "ignoreCase", String.valueOf(ignoreCase));
        write(root, ".gitignore", String.join("\n", "# rules", "*.log", "/anchored.md", "a/**/b", "**/deep/x.md",
                "only-directory/", "part/*", "!part/keep.md", "te?t.md", "[ab]c.md", "[!a]z.md", "\\#hash.md",
                "\\!bang.md", "docs/*.md", "under/**", "Mixed/Case.md", "[A-C]range.md", "st*r-*.md", "end/", "/"));
        write(root, "docs/.gitignore", "!keep.md\ninner/*.md\n!/inner/b.md\n");
        write(root, ".git/info/exclude", "local*.md\nkept.log\n");
        for (String path : List.of("x.log", "kept.log", "docs/x.log", "anchored.md", "sub/anchored.md", "a/b/f.md",
                "a/1/2/b/f.md", "a/c/f.md", "deep/x.md", "q/deep/x.md", "q/deep/y.md", "only-directory/f.md",
                "sub/only-directory", "part/f.md", "part/keep.md", "part/sub/keep.md", "test.md", "teest.md", "ac.md",
                "bc.md", "cc.md", "az.md", "bz.md", "#hash.md", "!bang.md", "docs/f.md", "docs/keep.md",
                "docs/inner/a.md", "docs/inner/b.md", "under/f.md", "under/u/f.md", "mixed/case.md", "brange.md",
                "drange.md", "star-1.md", "st-r.md", "local-1.md", "sub/local-2.md", "sub/end/f.md", "été.md")) {
            write(root, path, "x");
        }

        List<String> expected = git.run(root, "-c", "core.quotePath=false", "ls-files", "--others",
                "--exclude-standard").lines().sorted().toList();

        assertEquals(expected, paths(listing().list(root, ProjectIgnoreRules.load(
                Files.createDirectories(temp.resolve("no-rule"))), SourceBudgetPolicy.DEFAULT)));
        assertTrue(expected.contains("teest.md") && !expected.contains("test.md"), expected.toString());
    }

    /** Each rule alone, in its own directory: names outside ASCII, unusual wildcards, spaces and classes. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anUnusualRuleSetsAsideWhatGitSetsAside(boolean ignoreCase) throws Exception {
        List<String> rules = List.of("?.md", "??.md", "[é].md", "[!a].md", "[^a].md", "é*.md", "É.md",
                "**a/x.md", "a/**b/x.md", "a/**", "a/**/", "/**/x.md", "**/x.md", "***/x.md", "a/**/**/x.md",
                "a/*/x.md", "*/x.md", "a//x.md", "//", "**", "*", "*\n!x.md", "*.md\n! x.md", "a/\n!a /", "a/\n! /",
                "*.md\n!x.md ", "x.md  ", "x.md\\ ", " x.md", "\tx.md", "x.md\r\r", "\\x.md", "\\X.md", "a\\*", "a\\/x.md",
                "[[:alpha:]].md", "[[:alpha:][:digit:]].md", "[[:upper:]].md", "[[:lower:]].md", "[[:punct:]]x.md",
                "[A-C].md", "[a-].md", "[-a].md", "[]a].md", "[]-b].md", "[\\]a].md", "[a-\\c].md", "[A].md", "[[a].md",
                "a[/]x.md", "*a*b*.md", "*?.md", "?*x.md", "A/X.md", "*.MD", "!", "/", "\\!x.md", "#x.md", "\uFEFFx.md",
                "**/a/**/x.md", "a/**/x*", "a*/x.md", "/x.md", "/*.md", "x.md/", "a/*", "**/", "a**", "*/*/x.md");
        GitExecutable git = GitExecutable.of(temp.resolve("home"));
        Path root = git.init(temp.resolve("unusual"), "sha1");
        configure(root, "ignoreCase", String.valueOf(ignoreCase));
        for (int index = 0; index < rules.size(); index++) {
            write(root, "r" + index + "/.gitignore", rules.get(index) + "\n");
            for (String file : List.of("a.md", "b.md", "x.md", "é.md", "1.md", "-.md", "].md", "[.md", "!x.md", "#x.md",
                    " x.md", "aab.md", "a/x.md", "a/b/x.md", "a/bb/x.md", "ba/x.md", "ab/x.md", "ab/c/x.md", "B/x.md",
                    "a/b/a/x.md", "è/x.md")) {
                write(root, "r" + index + "/" + file, "x");
            }
        }

        List<String> expected = git.run(root, "-c", "core.quotePath=false", "ls-files", "--others",
                "--exclude-standard").lines().sorted().toList();

        assertEquals(expected, paths(list(root)));
    }

    /**
     * Not compared with the Git of the host: its answer for this form depends on its version. Git 2.51 sets the
     * files aside at any depth, Git 2.56 keeps the nested ones; MINOS sets them aside.
     */
    @Test
    void aDoubleStarAfterALiteralStartCrossesDirectories() throws Exception {
        Path root = repository("double-star");
        write(root, ".gitignore", "a**/x.md\n");
        for (String path : List.of("a/x.md", "a/b/x.md", "ab/c/x.md", "ba/x.md", "a/b.md")) write(root, path, "x");

        assertEquals(List.of(".gitignore", "a/b.md", "ba/x.md"), paths(list(root)));
    }

    // -- the repository -----------------------------------------------------------------------

    @Test
    void aLinkedWorktreeFollowsItsOwnRulesAndTheSharedLocalExclusions() throws Exception {
        Path main = repository("main");
        write(main, "tracked.txt", "x");
        commitAll(main);
        write(main, ".git/info/exclude", "prive.md\n");
        Path linkedGitDir = Files.createDirectories(main.resolve(".git/worktrees/wt"));
        Files.writeString(linkedGitDir.resolve("commondir"), "../..\n");
        Files.writeString(linkedGitDir.resolve("HEAD"), Files.readString(main.resolve(".git/HEAD")));
        Path linked = Files.createDirectories(temp.resolve("linked"));
        Files.writeString(linkedGitDir.resolve("gitdir"), linked.resolve(".git") + "\n");
        Files.writeString(linked.resolve(".git"), "gitdir: " + portable(linkedGitDir) + "\n");
        write(linked, ".gitignore", "local.md\n");
        write(linked, "local.md", "x");
        write(linked, "prive.md", "x");
        write(linked, "guide.md", "x");

        FileListing listing = list(linked);

        assertTrue(listing.gitRulesApplied());
        assertEquals(List.of(".gitignore", "guide.md"), paths(listing));
    }

    @Test
    void aRepositoryInsideTheProjectIsNotWalkedAndTheListingSaysSo() throws Exception {
        Path root = repository("parent");
        write(root, "guide.md", "x");
        assertFalse(list(root).nestedRepositoriesLeftOut());

        write(repository("parent/lib"), "module.md", "x");
        write(root, "lien/.git", "gitdir: ../nulle-part\n");
        write(root, "lien/autre.md", "x");

        FileListing listing = list(root);

        assertTrue(listing.nestedRepositoriesLeftOut());
        assertEquals(List.of("guide.md"), paths(listing));
    }

    @Test
    void aRepositoryOfAnotherOwnerIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        GitProjectFileListing strict = new GitProjectFileListing(
                () -> principal("autre-compte"), GitIgnoreRules.MAX_COST);

        IOException refused = assertThrows(IOException.class,
                () -> strict.list(root, ProjectIgnoreRules.load(root), SourceBudgetPolicy.DEFAULT));

        assertTrue(refused.getMessage().contains("not owned by the account running this process"), refused.getMessage());
        assertPathFree(refused);
    }

    @Test
    void anUnreadableConfigurationIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        write(root, ".git/config", "[core\n\tbare = false\n");

        assertPathFree(refusal(root));
    }

    @Test
    void aRepositoryThatNamesAnotherWorkTreeOrNoneIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        configure(root, "worktree", portable(Files.createDirectories(temp.resolve("elsewhere"))));
        assertPathFree(refusal(root));

        Path bare = repository("bare");
        configure(bare, "bare", "true");
        assertPathFree(refusal(bare));
    }

    @Test
    void anUnusableGitEntryRefusesAtTheRootAndInAParent() throws Exception {
        // A sound repository above does not replace the entry that cannot be used.
        Path parent = repository("parent");
        for (String kind : List.of("empty-file", "empty-directory", "dangling")) {
            Path project = Files.createDirectories(parent.resolve(kind));
            write(project, "sub/guide.md", "x");
            switch (kind) {
                case "empty-file" -> write(project, ".git", "");
                case "empty-directory" -> Files.createDirectories(project.resolve(".git"));
                default -> write(project, ".git", "gitdir: ../nulle-part\n");
            }
            assertPathFree(refusal(project));
            assertPathFree(refusal(project.resolve("sub")));
        }
    }

    @Test
    void aProjectInNoRepositoryIsListedAndSaidToBeOutsideGit() throws Exception {
        Path root = Files.createDirectories(temp.resolve("libre"));
        write(root, "guide.md", "contenu");
        write(root, "docs/.gitignore", "page.md\n");
        write(root, "docs/page.md", "x");
        write(root, ".minosignore", "prive.md\n");
        write(root, "prive.md", "x");
        FileTime modified = FileTime.from(1_700_000_000L, TimeUnit.SECONDS);
        Files.setLastModifiedTime(root.resolve("guide.md"), modified);

        FileListing listing = list(root);

        assertFalse(listing.gitRulesApplied());
        assertEquals(List.of(".minosignore", "docs/.gitignore", "docs/page.md", "guide.md"), paths(listing));
        assertTrue(listing.files().contains(new ListedFile("guide.md", 7L, modified)), listing.toString());
    }

    @Test
    void aMissingRootIsRefusedWithoutItsPath() {
        IOException refused = assertThrows(IOException.class, () -> listing().list(
                temp.resolve("absent"), ProjectIgnoreRules.load(temp), SourceBudgetPolicy.DEFAULT));

        assertPathFree(refused);
    }

    @Test
    void theExclusionFileOfTheUserIsNeverLostSilently() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        for (String configured : List.of("%(prefix)/excludes", "~autre/excludes", ":(optional)excludes")) {
            write(userConfiguration, "gitconfig", "[core]\n\texcludesFile = " + configured + "\n");
            assertPathFree(refusal(root));
        }
    }

    /** JGit leaves out what Git reads on the line of a header. */
    @Test
    void aSettingOnTheLineOfItsHeaderIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        write(userConfiguration, "gitconfig", "[core] excludesFile = excludes\n");
        assertPathFree(refusal(root));
        write(userConfiguration, "gitconfig", "[include] path = other\n");
        assertPathFree(refusal(root));

        Files.delete(userConfiguration.resolve("gitconfig"));
        assertEquals(List.of("note.md"), paths(list(root)));
        String configuration = Files.readString(root.resolve(".git/config"));
        write(root, ".git/config", configuration + "[user] [core] ignoreCase = true\n");
        assertPathFree(refusal(root));
    }

    @Test
    void anExclusionSettingOfTheWorktreeConfigurationIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        write(root, ".git/config.worktree", "[core]\n\tsparseCheckout = true\n");
        assertEquals(List.of("note.md"), paths(list(root)));

        for (String setting : List.of("[core]\n\texcludesFile = rules\n", "[core] excludesFile = rules\n",
                "[core]\n\tignoreCase = true\n", "[core\n")) {
            write(root, ".git/config.worktree", setting);
            assertPathFree(refusal(root));
        }
    }

    @Test
    void aConditionalConfigurationIsDeclared() throws Exception {
        Path root = repository("repo");
        write(root, "note.md", "x");
        assertFalse(list(root).conditionalConfigurationLeftOut());

        write(userConfiguration, "gitconfig", "[includeIf \"gitdir:/work/\"]\n\tpath = other\n");
        assertTrue(list(root).conditionalConfigurationLeftOut());

        // Git reads a second header on the line of another one.
        write(userConfiguration, "gitconfig", "[user] [IncludeIf \"gitdir:/work/\"]\n\tpath = other\n");
        assertTrue(list(root).conditionalConfigurationLeftOut());

        Files.delete(userConfiguration.resolve("gitconfig"));
        write(root, ".git/config.worktree", "[includeIf \"onbranch:main\"]\n\tpath = other\n");
        assertTrue(list(root).conditionalConfigurationLeftOut());
    }

    // -- hostile rules --------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"[ouvert", "prive[z-a].md", "a/[ouvert/b", "[[.a.]]", "[[:mot:]].md", "dossier\\"})
    void aRuleNobodyCanApplyRefusesAndItsTextReachesNoLog(String rule) throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        write(root, ".gitignore", "*.log\n" + rule + "\n");
        List<String> journal = new CopyOnWriteArrayList<>();
        Handler capture = capture(journal);
        Logger jgit = Logger.getLogger("org.eclipse.jgit");
        jgit.addHandler(capture);
        try {
            IOException refused = refusal(root);
            assertPathFree(refused);
            assertFalse(refused.getMessage().contains(rule), refused.getMessage());
        } finally {
            jgit.removeHandler(capture);
        }
        assertEquals(List.of(), journal);
    }

    @Test
    void aRuleFileThatIsNotUtf8OrTooLargeRefuses() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        Files.write(root.resolve(".gitignore"), "privé.md\n".getBytes(StandardCharsets.ISO_8859_1));
        assertPathFree(refusal(root));

        Files.writeString(root.resolve(".gitignore"), "guide.md\n", StandardCharsets.UTF_16LE);
        assertPathFree(refusal(root));

        Files.writeString(root.resolve(".gitignore"), "#".repeat(9_000) + "\n");
        assertPathFree(refusal(root));

        Files.writeString(root.resolve(".gitignore"), "# note\n".repeat(200_000));
        assertPathFree(refusal(root));
    }

    @Test
    void aDirectoryNamedLikeARuleFileHoldsNoRule() throws Exception {
        Path root = repository("repo");
        write(root, "docs/.gitignore/page.md", "x");

        assertEquals(List.of("docs/.gitignore/page.md"), paths(list(root)));
    }

    @Test
    void aRuleWithManyWildcardsIsMatchedInABoundedTime() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", "*a".repeat(30) + "b\n" + "*a".repeat(30) + "?md\n");
        write(root, "a".repeat(120) + ".md", "x");

        assertEquals(List.of(".gitignore"),
                assertTimeoutPreemptively(Duration.ofSeconds(20), () -> paths(list(root))));
    }

    /** Classes and wildcards that all stay possible: their cost is refused, never cut short. */
    @Test
    void aCostlySetOfRulesIsRefused() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", ("*[ab]*a".repeat(200) + "b\n").repeat(40));
        for (int index = 0; index < 400; index++) write(root, "a".repeat(200) + index + ".md", "x");

        IOException refused = assertTimeoutPreemptively(Duration.ofSeconds(60), () -> refusal(root));

        assertTrue(refused.getMessage().contains("cost"), refused.getMessage());
    }

    /** As for Git, with or without a slash at the end, and whatever another rule says of a file inside. */
    @ParameterizedTest
    @ValueSource(strings = {"prive", "prive/", "/prive", "**/prive", "docs/prive", "pri*", "prive\n!prive/a.md"})
    void aRuleOfMinosThatNamesADirectorySetsItsContentAside(String rule) throws Exception {
        for (boolean git : new boolean[]{true, false}) {
            Path root = git ? repository("repo") : Files.createDirectories(temp.resolve("outside"));
            String directory = rule.startsWith("docs/") ? "docs/prive" : "prive";
            write(root, "guide.md", "x");
            write(root, directory + "/a.md", "x");
            write(root, directory + "/b/c.md", "x");
            for (String name : git ? List.of(".minosignore") : List.of(".minosignore", ".gitignore")) {
                write(root, name, rule + "\n");
                assertEquals(List.of("guide.md"), paths(list(root)).stream().filter(path -> path.endsWith(".md")).toList(),
                        name);
                Files.delete(root.resolve(name));
            }
        }
    }

    /** The rules of MINOS have one budget for the whole walk, as those of Git. */
    @Test
    void aCostlySetOfRulesOfMinosIsRefused() throws Exception {
        String rules = "*a*a*[b]\n".repeat(2_000);
        for (boolean git : new boolean[]{true, false}) {
            Path root = git ? repository("repo") : Files.createDirectories(temp.resolve("outside"));
            for (int file = 0; file < 200; file++) write(root, "a".repeat(40) + file + ".md", "x");
            write(root, git ? ".minosignore" : ".gitignore", rules);
            ProjectIgnoreRules strict = ProjectIgnoreRules.loadStrictly(root);

            IOException refused = assertThrows(IOException.class,
                    () -> listing().list(root, strict, SourceBudgetPolicy.DEFAULT));

            assertTrue(refused.getMessage().contains("cost too much"), refused.getMessage());
            assertPathFree(refused);
        }
    }

    @Test
    void anInterruptionEndsTheMatching() {
        GitIgnorePattern.Budget budget = new GitIgnorePattern.Budget(GitIgnoreRules.MAX_COST);
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedIOException.class, () -> budget.spend(GitIgnoreRules.MAX_COST / 2));
        } finally {
            assertTrue(Thread.interrupted(), "the interruption is kept for the caller");
        }
    }

    /** A directory without rules costs nothing to those below it, but a step for each level that holds some. */
    @Test
    void theDepthOfTheTreeCountsOnlyWhereThereAreRules() throws Exception {
        Path root = repository("repo");
        write(root, "a/b/c/d/e/f/g/h/x.md", "x");
        GitProjectFileListing poor = new GitProjectFileListing(null, 20L);
        assertEquals(1, poor.list(root, ProjectIgnoreRules.load(root), SourceBudgetPolicy.DEFAULT).files().size());

        for (String directory : List.of("a", "a/b", "a/b/c", "a/b/c/d")) write(root, directory + "/.gitignore", "z\n");
        assertThrows(IOException.class,
                () -> poor.list(root, ProjectIgnoreRules.load(root), SourceBudgetPolicy.DEFAULT));
    }

    @Test
    void theCostOfAllTheRulesIsBounded() throws Exception {
        Path root = repository("repo");
        write(root, ".gitignore", "jamais.md\n".repeat(50));
        for (int index = 0; index < 20; index++) write(root, "f" + index + ".md", "x");

        assertEquals(21, list(root).files().size());
        GitProjectFileListing poor = new GitProjectFileListing(null, 500L);
        assertThrows(IOException.class,
                () -> poor.list(root, ProjectIgnoreRules.load(root), SourceBudgetPolicy.DEFAULT));
    }

    @Test
    void theRulesInForceAreBoundedAndThoseOfALeftDirectoryNoLongerCount() throws Exception {
        String large = ("x".repeat(1_000) + "\n").repeat(900);
        Path wide = repository("wide");
        for (String directory : List.of("a", "b", "c")) write(wide, directory + "/.gitignore", large);
        assertEquals(3, list(wide).files().size());

        Path deep = repository("deep");
        for (String directory : List.of("a", "a/b", "a/b/c")) write(deep, directory + "/.gitignore", large);
        assertPathFree(refusal(deep));
    }

    @Test
    void theBudgetsOfTheWalkRefuseInsteadOfGivingAPartialList() throws Exception {
        Path root = repository("repo");
        for (int index = 0; index < 3; index++) write(root, "f" + index + ".md", "0123456789");
        ProjectIgnoreRules rules = ProjectIgnoreRules.load(root);

        assertThrows(IOException.class, () -> listing().list(root, rules, new SourceBudgetPolicy(2, 1_000)));
        assertThrows(IOException.class, () -> listing().list(root, rules, new SourceBudgetPolicy(10, 29)));
        assertEquals(3, listing().list(root, rules, new SourceBudgetPolicy(3, 30)).files().size());
    }

    // -- links ----------------------------------------------------------------------------------

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aJunctionIsNotFollowed() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        Path outside = Files.createDirectories(temp.resolve("outside"));
        write(outside, "dehors.md", "x");
        junction(root.resolve("docs"), outside);

        assertEquals(List.of("guide.md"), paths(list(root)));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aRuleFileBehindAJunctionRefuses() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        Path outside = Files.createDirectories(temp.resolve("outside"));
        write(outside, "exclude", "guide.md\n");
        Path info = root.resolve(".git/info");
        try (var entries = Files.list(info)) {
            for (Path entry : entries.toList()) Files.delete(entry);
        } catch (NoSuchFileException absent) {
            // JGit creates no info directory in some versions.
        }
        Files.deleteIfExists(info);
        junction(info, outside);

        assertPathFree(refusal(root));
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aSymbolicLinkIsNotFollowedAndALinkedRuleFileRefuses() throws Exception {
        Path root = repository("repo");
        write(root, "guide.md", "x");
        Path outside = Files.createDirectories(temp.resolve("outside"));
        Path target = write(outside, "dehors.md", "x");
        Files.createSymbolicLink(root.resolve("lien.md"), target);
        Files.createSymbolicLink(root.resolve("dossier"), outside);
        assertEquals(List.of("guide.md"), paths(list(root)));

        Files.createSymbolicLink(root.resolve(".gitignore"), write(outside, "rules", "guide.md\n"));
        assertPathFree(refusal(root));
    }

    // -- helpers --------------------------------------------------------------------------------

    private static GitProjectFileListing listing() {
        return new GitProjectFileListing();
    }

    private static FileListing list(Path root) throws IOException {
        return listing().list(root, ProjectIgnoreRules.load(root), SourceBudgetPolicy.DEFAULT);
    }

    private static IOException refusal(Path root) {
        return assertThrows(IOException.class, () -> list(root));
    }

    private void assertPathFree(IOException refused) {
        String message = refused.getMessage();
        assertFalse(message.contains(temp.toString()) || message.contains(temp.getFileName().toString()), message);
        assertNull(refused.getCause(), "the cause may name an absolute path");
    }

    private static List<String> paths(FileListing listing) {
        return listing.files().stream().map(ListedFile::path).sorted().toList();
    }

    private Path repository(String name) throws Exception {
        Path root = Files.createDirectories(temp.resolve(name));
        Git.init().setDirectory(root.toFile()).call().close();
        return root;
    }

    private static void commitAll(Path root) throws Exception {
        try (Git git = Git.open(root.toFile())) {
            git.add().addFilepattern(".").call();
            git.commit().setMessage("initial").setAuthor("Dev", "dev@example.com")
                    .setCommitter("Dev", "dev@example.com").setSign(false).call();
        }
    }

    private static void configure(Path root, String key, String value) throws Exception {
        FileBasedConfig config = new FileBasedConfig(root.resolve(".git/config").toFile(), FS.DETECTED);
        config.load();
        config.setString("core", null, key, value);
        ((StoredConfig) config).save();
    }

    private static Path write(Path root, String path, String content) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private static void junction(Path link, Path target) throws Exception {
        Process process = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                .redirectErrorStream(true).start();
        process.getInputStream().readAllBytes();
        assertEquals(0, process.waitFor(), "mklink /J");
    }

    private static String portable(Path path) {
        return path.toString().replace('\\', '/');
    }

    private static UserPrincipal principal(String name) {
        return () -> name;
    }

    private static Handler capture(List<String> journal) {
        return new Handler() {
            @Override
            public void publish(LogRecord record) {
                journal.add(String.valueOf(record.getMessage()));
            }

            @Override
            public void flush() {
                // Nothing is buffered.
            }

            @Override
            public void close() {
                // Nothing is held.
            }
        };
    }
}
