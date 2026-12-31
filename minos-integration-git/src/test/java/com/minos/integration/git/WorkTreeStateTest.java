package com.minos.integration.git;

import com.minos.domain.git.RepositoryView;
import com.minos.testsupport.TestSymbolicLinks;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEditor;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.submodule.SubmoduleWalk.IgnoreSubmoduleMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Timeout.ThreadMode;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The state of a work tree is the one the status of JGit gives, for every kind of difference, and is not established
 * beyond the limits.
 */
@Timeout(120)
class WorkTreeStateTest {

    @TempDir
    Path temp;

    private Path root;
    private Git git;

    @BeforeEach
    void createRepository() throws Exception {
        root = temp.resolve("repository");
        git = Git.init().setDirectory(root.toFile()).setInitialBranch("main").call();
        StoredConfig config = git.getRepository().getConfig();
        config.setString("core", null, "autocrlf", "false");
        config.save();
        write("a.txt", "a\n");
        write("folder/b.txt", "b\n");
        write("folder/deep/c.txt", "c\n");
        write(".gitignore", "*.log\nout/\n!kept.log\n");
        commitAll();
    }

    @AfterEach
    void close() {
        git.close();
    }

    @Test
    void anUnchangedWorkTreeIsClean() throws Exception {
        assertState(WorkTreeState.CLEAN);
    }

    @Test
    void aRepositoryWithoutACommitIsCleanWhenItIsEmpty() throws Exception {
        try (Git empty = Git.init().setDirectory(temp.resolve("empty").toFile()).call()) {
            assertEquals(WorkTreeState.CLEAN, WorkTreeState.of(empty.getRepository()));
            Files.writeString(temp.resolve("empty/file"), "x");
            assertEquals(WorkTreeState.DIFFERENT, WorkTreeState.of(empty.getRepository()));
        }
    }

    @Test
    void everyKindOfDifferenceIsSeen() throws Exception {
        write("a.txt", "longer than before\n");
        assertState(WorkTreeState.DIFFERENT);
        git.add().addFilepattern("a.txt").call();
        assertState(WorkTreeState.DIFFERENT);
        commitAll();
        assertState(WorkTreeState.CLEAN);

        write("new.txt", "n\n");
        assertState(WorkTreeState.DIFFERENT);
        git.add().addFilepattern("new.txt").call();
        assertState(WorkTreeState.DIFFERENT);
        commitAll();

        Files.delete(root.resolve("new.txt"));
        assertState(WorkTreeState.DIFFERENT);
        git.rm().addFilepattern("new.txt").call();
        assertState(WorkTreeState.DIFFERENT);
        commitAll();

        git.rm().setCached(true).addFilepattern("folder/b.txt").call();
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void aChangeOfTheSameLengthIsSeenAndAMereDateIsNot() throws Exception {
        write("folder/deep/c.txt", "d\n");
        touch("folder/deep/c.txt");
        assertState(WorkTreeState.DIFFERENT);

        write("folder/deep/c.txt", "c\n");
        touch("folder/deep/c.txt");
        assertState(WorkTreeState.CLEAN);
    }

    @Test
    void anIgnoredFileMakesNoDifferenceUnlessItIsKnown() throws Exception {
        write("trace.log", "x");
        write("folder/trace.log", "x");
        write("out/anything", "x");
        write("folder/out/deep/anything", "x");
        assertState(WorkTreeState.CLEAN);

        write("folder/kept.log", "x");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void nothingIsBroughtBackFromAnIgnoredDirectoryThatHoldsAKnownFile() throws Exception {
        write("out/known", "k\n");
        GitExecutable executable = GitExecutable.of(temp.resolve("home"));
        executable.run(root, "add", "--force", "out/known");
        executable.run(root, "commit", "--quiet", "--message", "known");
        write("out/.gitignore", "!*\n");
        write("out/other", "x");
        write("z/after.log", "x");
        assertState(WorkTreeState.CLEAN);

        write("z/after.txt", "x");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void theRulesOfADirectoryEndWithIt() throws Exception {
        write("folder/.gitignore", "*.tmp\n");
        write("folder/deep/.gitignore", "local\n");
        commitAll();
        write("folder/deep/x.tmp", "x");
        write("folder/deep/local", "x");
        assertState(WorkTreeState.CLEAN);

        write("other/local", "x");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void theRulesOfTheRepositoryAndOfTheUserHold() throws Exception {
        write(".git/info/exclude", "private\n");
        write("private", "x");
        assertState(WorkTreeState.CLEAN);

        write("rules", "*.gen\n");
        configure("excludesFile", "rules");
        write("folder/file.gen", "x");
        git.add().addFilepattern("rules").call();
        commitAll();
        assertState(WorkTreeState.CLEAN);
    }

    @Test
    void anEmptyDirectoryMakesNoDifferenceAndARepositoryInsideDoes() throws Exception {
        Files.createDirectories(root.resolve("empty/below"));
        assertState(WorkTreeState.CLEAN);

        Git.init().setDirectory(root.resolve("inside").toFile()).call().close();
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void lineEndingsAreComparedAsTheAttributesSay() throws Exception {
        write(".gitattributes", "[attr]lines text eol=crlf\n*.txt lines\n*.bin -text\n");
        write("folder/.gitattributes", "*.txt -text\n");
        write("converted.txt", "one\ntwo\n");
        write("folder/raw.txt", "one\ntwo\n");
        write("data.bin", "one\ntwo\n");
        commitAll();
        write("converted.txt", "one\r\ntwo\r\n");
        touch("converted.txt");
        assertSameAsJGit("converted");

        write("folder/raw.txt", "one\r\ntwo\n");
        touch("folder/raw.txt");
        assertSameAsJGit("raw");
    }

    @Test
    void aFileOfTheSameLengthIsReadThroughItsAttributes() throws Exception {
        write(".gitattributes", "*.txt text\n");
        commitAll();
        write("a.txt", "a\n");
        touch("a.txt");
        assertState(WorkTreeState.CLEAN);
        write(".git/info/attributes", "a.txt -text\n");
        assertState(WorkTreeState.CLEAN);
        write("a.txt", "\r\n");
        touch("a.txt");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void anEntrySetAsideInTheIndexIsNotCompared() throws Exception {
        indexFlag("--skip-worktree", "a.txt");
        Files.delete(root.resolve("a.txt"));
        assertState(WorkTreeState.CLEAN);

        indexFlag("--assume-unchanged", "folder/b.txt");
        write("folder/b.txt", "changed entirely\n");
        assertState(WorkTreeState.CLEAN);
    }

    /** The attributes a sparse work tree leaves out are those of the index, for the files that are there. */
    @Test
    void theAttributesLeftOutOfTheWorkTreeStillHold() throws Exception {
        write("folder/.gitattributes", "*.txt text\n");
        write("folder/lines.txt", "one\ntwo\n");
        commitAll();
        indexFlag("--skip-worktree", "folder/.gitattributes");
        Files.delete(root.resolve("folder/.gitattributes"));
        write("folder/lines.txt", "one\r\ntwo\r\n");
        GitExecutable.of(temp.resolve("home")).run(root, "add", "folder/lines.txt");
        touch("folder/lines.txt");
        assertState(WorkTreeState.CLEAN);
    }

    @Test
    void aConflictIsADifference() throws Exception {
        git.checkout().setCreateBranch(true).setName("other").call();
        write("a.txt", "other\n");
        commitAll();
        git.checkout().setName("main").call();
        write("a.txt", "main\n");
        commitAll();
        git.merge().include(git.getRepository().resolve("other")).call();
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void aFileThatBecomesADirectoryIsADifference() throws Exception {
        Files.delete(root.resolve("a.txt"));
        write("a.txt/inside", "x");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void theIndexOfEachVersionIsRead() throws Exception {
        for (int version = 2; version <= 4; version++) {
            configure("index", "version", String.valueOf(version));
            for (int file = 0; file < 40; file++) {
                write("folder/" + "n".repeat(file * 5) + version + ".txt", "x");
            }
            commitAll();
            assertState(WorkTreeState.CLEAN);
        }
    }

    @Test
    void aLinkIsComparedByItsTarget() throws Exception {
        TestSymbolicLinks.createOrSkip(root.resolve("link"), Path.of("a.txt"));
        configure("symlinks", "true");
        commitAll();
        assertState(WorkTreeState.CLEAN);
        Files.delete(root.resolve("link"));
        Files.createSymbolicLink(root.resolve("link"), Path.of("b.txt"));
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    @Timeout(value = 60, threadMode = ThreadMode.SEPARATE_THREAD)
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aSpecialFileInThePlaceOfAKnownOneIsNotOpened() throws Exception {
        write("empty", "");
        commitAll();
        Files.delete(root.resolve("empty"));
        assertEquals(0, new ProcessBuilder("mkfifo", root.resolve("empty").toString()).start().waitFor());
        index("empty", FileMode.REGULAR_FILE, stored(new byte[0]), 0);

        assertEquals(WorkTreeState.DIFFERENT, WorkTreeState.of(git.getRepository()));
    }

    /** On Windows, such a file is not told from one the system stores apart. */
    @Test
    void aFileThatIsNotStoredAsAnOrdinaryOneIsNotOpened() throws Exception {
        write("s", "stored\n");
        commitAll();
        age("a.txt", "folder/b.txt", "folder/deep/c.txt", ".gitignore");
        Files.delete(root.resolve("s"));
        StoredApart.create(root.resolve("s"));
        index("s", FileMode.REGULAR_FILE, git.getRepository().resolve("HEAD:s"), 0);
        // Its permissions say nothing here: only what it is makes it different.
        configure("filemode", "false");

        if (OS.WINDOWS.isCurrentOs()) {
            assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT));
        } else {
            assertEquals(WorkTreeState.DIFFERENT, state(content(0)), "nothing is read");
        }
    }

    @Test
    void lineEndingsAreComparedAsTheConfigurationSays() throws Exception {
        for (String conversion : new String[] {"true", "input"}) {
            configure("autocrlf", conversion);
            write("a.txt", "one\r\ntwo\r\n");
            touch("a.txt");
            commitAll();
            assertState(WorkTreeState.CLEAN);
            write("a.txt", "one\ntwo\n");
            touch("a.txt");
            assertState(WorkTreeState.CLEAN);
            write("a.txt", "one\ntwo!");
            touch("a.txt");
            assertState(WorkTreeState.DIFFERENT);
            write("a.txt", "a\n");
            commitAll();
        }
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void theExecutableBitIsComparedWhenTheConfigurationSaysSo() throws Exception {
        configure("filemode", "true");
        assertState(WorkTreeState.CLEAN);
        assertTrue(root.resolve("a.txt").toFile().setExecutable(true));
        assertState(WorkTreeState.DIFFERENT);
        configure("filemode", "false");
        assertState(WorkTreeState.CLEAN);
    }

    /** Git knows the bit from the index, on a system that has none too. */
    @Test
    void theExecutableBitOfTheIndexIsCompared() throws Exception {
        indexFlag("--chmod=+x", "a.txt");
        assertState(WorkTreeState.DIFFERENT);
    }

    @Test
    void aSubmoduleMakesNoDifferenceWhateverItsState() throws Exception {
        Path module = temp.resolve("module");
        GitExecutable executable = GitExecutable.of(temp.resolve("home"));
        executable.commit(executable.init(module, "sha1"), "inside.txt");
        executable.run(root, "-c", "protocol.file.allow=always", "submodule", "--quiet", "add",
                module.toString().replace('\\', '/'), "sub");
        executable.run(root, "commit", "--quiet", "--message", "module");
        assertState(WorkTreeState.CLEAN);

        write("sub/inside.txt", "changed\n");
        write("sub/other.txt", "new\n");
        assertState(WorkTreeState.CLEAN);
        executable.commit(root.resolve("sub"), "more.txt");
        assertState(WorkTreeState.CLEAN);

        executable.run(root, "submodule", "--quiet", "deinit", "--force", "sub");
        assertState(WorkTreeState.CLEAN);
        write("sub/left.txt", "a directory that is not empty\n");
        assertSameAsJGit("not empty");
    }

    // Limits.

    @Test
    void eachLimitIsExact() throws Exception {
        age("a.txt", "folder/b.txt", "folder/deep/c.txt", ".gitignore");
        touch("a.txt");
        write(".git/info/attributes", "*a*b* text\n");
        WorkTreeLimits.Values enough = new WorkTreeLimits.Values(6, 7, 4, 15);
        assertEquals(WorkTreeState.CLEAN, state(enough));

        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(new WorkTreeLimits.Values(5, 7, 4, 15)));
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(new WorkTreeLimits.Values(6, 6, 4, 15)));
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(new WorkTreeLimits.Values(6, 7, 3, 15)));
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(new WorkTreeLimits.Values(6, 7, 4, 14)));
    }

    @Test
    void aDifferenceSeenBeforeTheLimitIsStillADifference() throws Exception {
        write("a.txt", "longer than before\n");

        assertEquals(WorkTreeState.DIFFERENT, state(new WorkTreeLimits.Values(4, 100, 100, 100)));
    }

    @Test
    void aConfiguredFileOutsideTheWorkTreeIsNotRead() throws Exception {
        for (String setting : new String[] {"excludesFile", "attributesFile"}) {
            Path outside = Files.writeString(temp.resolve("outside"), "* text\n");
            configure(setting, outside.toString().replace('\\', '/'));
            assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT), setting);
            for (String relative : new String[] {"../outside", "../absent", "~/rules", "~other/rules", "%(prefix)/rules"}) {
                configure(setting, relative);
                assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT), setting + relative);
            }
            StoredConfig config = git.getRepository().getConfig();
            config.unset("core", null, setting);
            config.save();
        }
        assertState(WorkTreeState.CLEAN);
    }

    @Test
    void theContentOfALinkIsCounted() throws Exception {
        TestSymbolicLinks.createOrSkip(root.resolve("link"), Path.of("a.txt"));
        configure("symlinks", "true");
        age("a.txt", "folder/b.txt", "folder/deep/c.txt", ".gitignore");
        Files.delete(root.resolve("link"));
        Files.createSymbolicLink(root.resolve("link"), Path.of("a.txt"));
        long length = Files.readAttributes(root.resolve("link"), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).size();
        assertState(WorkTreeState.CLEAN);
        assertEquals(WorkTreeState.CLEAN, state(content(5 + length)));
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(content(4 + length)));
    }

    /** On Windows a link has no length, and JGit always compares it. */
    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    void aLinkThatTheDateTellsUnchangedIsNotCounted() throws Exception {
        TestSymbolicLinks.createOrSkip(root.resolve("link"), Path.of("a.txt"));
        Files.getFileAttributeView(root.resolve("link"), BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS)
                .setTimes(FileTime.from(Instant.parse("2020-01-01T00:00:00Z")), null, null);
        age("a.txt", "folder/b.txt", "folder/deep/c.txt", ".gitignore");

        assertEquals(WorkTreeState.CLEAN, state(content(0)));

        String id = git.getRepository().resolve("HEAD:link").name();
        Files.delete(root.resolve(".git/objects").resolve(id.substring(0, 2)).resolve(id.substring(2)));
        assertEquals(WorkTreeState.CLEAN, state(content(0)), "the object is not read");
    }

    /** No target is that long, and the object is not read to know it. */
    @Test
    void aLinkDiffersFromAnObjectNoTargetCanBe() throws Exception {
        configure("symlinks", "true");
        TestSymbolicLinks.createOrSkip(root.resolve("link"), Path.of("a.txt"));
        for (int length : new int[] {BoundedWorkTreeIterator.MAX_LINK_BYTES, BoundedWorkTreeIterator.MAX_LINK_BYTES + 1}) {
            index("link", FileMode.SYMLINK, stored(new byte[length]), 0);
            git.commit().setMessage("link").setSign(false).call();
            assertEquals(length > BoundedWorkTreeIterator.MAX_LINK_BYTES ? WorkTreeState.DIFFERENT
                    : WorkTreeState.NOT_ESTABLISHED, state(content(1000)));
        }
    }

    /** The size an object declares is any number; whatever it is, what was counted before still counts. */
    @Test
    void aSizeThatCannotBeCountedIsBeyondTheLimit() throws Exception {
        age("a.txt", "folder/b.txt", "folder/deep/c.txt", ".gitignore");
        touch("a.txt");
        for (long size : new long[] {Long.MAX_VALUE, Long.MAX_VALUE - 1}) {
            index("a.txt", FileMode.REGULAR_FILE, ObjectHistory.declaring(git.getRepository(), "blob", size), 2);
            assertEquals(WorkTreeState.NOT_ESTABLISHED, state(new WorkTreeLimits.Values(100, 100, 1000, 1000)));
        }
        for (long size : new long[] {-1, Long.MIN_VALUE, Long.MAX_VALUE, 1001}) {
            index("a.txt", FileMode.REGULAR_FILE, ObjectHistory.packedDeclaring(git.getRepository(), size), 2);
            assertEquals(WorkTreeState.NOT_ESTABLISHED, state(content(1000)), "size " + size);
        }
        WorkTreeLimits limits = new WorkTreeLimits(new WorkTreeLimits.Values(1, 1, 10, 10));
        limits.countContent(10);
        for (long size : new long[] {1, -1, Long.MIN_VALUE, Long.MAX_VALUE}) {
            assertThrows(WorkTreeState.LimitExceededException.class, () -> limits.countContent(size));
            assertThrows(WorkTreeState.LimitExceededException.class, () -> limits.countContent(0));
        }
    }

    @Test
    void aFileOfAttributesBeyondItsLimitIsNotRead() throws Exception {
        touch("a.txt");
        write(".git/info/attributes", "# " + "c".repeat(WorkTreeAttributes.MAX_FILE_BYTES - 2));
        assertEquals(WorkTreeState.CLEAN, state(WorkTreeLimits.DEFAULT));
        write(".git/info/attributes", "# " + "c".repeat(WorkTreeAttributes.MAX_FILE_BYTES - 1));
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT));
    }

    @Test
    void theMacrosOfAFileOfAttributesAreCounted() throws Exception {
        touch("a.txt");
        StringBuilder macros = new StringBuilder();
        for (int macro = 0; macro < WorkTreeAttributes.MAX_MACROS; macro++) {
            macros.append("[attr]m").append(macro).append(" m").append(macro + 1).append('\n');
        }
        write(".git/info/attributes", macros + "* m0\n");
        assertEquals(WorkTreeState.CLEAN, state(WorkTreeLimits.DEFAULT));
        write(".git/info/attributes", macros + "[attr]last text\n* m0\n");
        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT));
    }

    @Test
    void theCostOfThePatternsHasALimit() throws Exception {
        write("a".repeat(120) + ".txt", "x");
        commitAll();
        write(".git/info/attributes", "*a*a*a*a*a*a*a*a*b text\n");
        touch("a".repeat(120) + ".txt");

        assertEquals(WorkTreeState.NOT_ESTABLISHED, state(WorkTreeLimits.DEFAULT));
    }

    @Test
    void aStateThatIsNotEstablishedIsDeclared() throws Exception {
        assertFalse(new GitIntelligenceService().inspect(root).limitations().contains(WorkTreeState.LIMITATION));
        configure("excludesFile", "../outside");

        RepositoryView view = new GitIntelligenceService().inspect(root);

        assertFalse(view.clean());
        assertTrue(view.limitations().contains("WORK_TREE_STATUS_NOT_ESTABLISHED"), view.limitations().toString());
    }

    private WorkTreeState state(WorkTreeLimits.Values limits) throws IOException {
        try (Repository repository = reopened()) {
            return WorkTreeState.of(repository, limits);
        }
    }

    private void assertState(WorkTreeState expected) throws Exception {
        assertEquals(expected == WorkTreeState.CLEAN, cleanForJGit(), "status of JGit");
        assertEquals(expected, state(WorkTreeLimits.DEFAULT));
    }

    private void assertSameAsJGit(String step) throws Exception {
        assertEquals(cleanForJGit(), state(WorkTreeLimits.DEFAULT) == WorkTreeState.CLEAN, step);
    }

    private boolean cleanForJGit() throws Exception {
        try (Repository repository = reopened(); Git other = new Git(repository)) {
            return other.status().setIgnoreSubmodules(IgnoreSubmoduleMode.ALL).call().isClean();
        }
    }

    private Repository reopened() throws IOException {
        return new TrustedRepositoryOpening(null).openContaining(root).repository();
    }

    private static WorkTreeLimits.Values content(long bytes) {
        return new WorkTreeLimits.Values(100, 100, bytes, 1000);
    }

    /** Makes the files older than the index, which then tells they are the same without reading them. */
    private void age(String... files) throws Exception {
        for (String file : files) {
            Files.setLastModifiedTime(root.resolve(file), FileTime.from(Instant.parse("2020-01-01T00:00:00Z")));
        }
        commitAll();
    }

    private ObjectId stored(byte[] content) throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId id = inserter.insert(Constants.OBJ_BLOB, content);
            inserter.flush();
            return id;
        }
    }

    private void index(String path, FileMode mode, ObjectId id, int length) throws IOException {
        DirCache index = git.getRepository().lockDirCache();
        DirCacheEditor editor = index.editor();
        editor.add(new DirCacheEditor.PathEdit(path) {
            @Override
            public void apply(DirCacheEntry entry) {
                entry.setFileMode(mode);
                entry.setObjectId(id);
                entry.setLength(length);
                entry.setLastModified(Instant.parse("2020-01-01T00:00:00Z"));
            }
        });
        assertTrue(editor.commit());
    }

    private void indexFlag(String flag, String path) throws Exception {
        GitExecutable.of(temp.resolve("home")).run(root, "update-index", flag, path);
    }

    private void configure(String name, String value) throws IOException {
        configure("core", name, value);
    }

    private void configure(String section, String name, String value) throws IOException {
        StoredConfig config = git.getRepository().getConfig();
        config.setString(section, null, name, value);
        config.save();
    }

    private void commitAll() throws Exception {
        git.add().addFilepattern(".").call();
        git.add().setUpdate(true).addFilepattern(".").call();
        git.commit().setMessage("commit").setAuthor("Ada", "ada@example.invalid")
                .setCommitter("Ada", "ada@example.invalid").setSign(false).setAllowEmpty(true).call();
    }

    private void touch(String path) throws IOException {
        Files.setLastModifiedTime(root.resolve(path), FileTime.fromMillis(System.currentTimeMillis() + 120_000));
    }

    private void write(String path, String content) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
