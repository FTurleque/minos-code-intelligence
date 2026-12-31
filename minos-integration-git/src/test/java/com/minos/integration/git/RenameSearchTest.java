package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What finding the renames of a commit costs is fixed by MINOS; beyond it, the commit is declared truncated. */
@Timeout(300)
class RenameSearchTest {

    private static final long UNLIMITED = Long.MAX_VALUE / 4;

    @TempDir
    Path root;

    private Git git;

    @BeforeEach
    void createRepository() throws Exception {
        git = Git.init().setBare(true).setDirectory(root.toFile()).setInitialBranch("main").call();
    }

    @AfterEach
    void close() {
        git.close();
    }

    @Test
    void theLimitOfTheRepositoryConfigurationIsNotUsed() throws Exception {
        commitMove(3, 200, true);
        for (String limit : new String[] {"1", "0", "100000"}) {
            StoredConfig config = git.getRepository().getConfig();
            config.setString("diff", null, "renameLimit", limit);
            config.setString("diff", null, "renames", "false");
            config.save();

            ActivityReport report = analyze();

            assertEquals(List.of("new000", "new001", "new002"), report.recentCommits().getFirst().changedPaths(), limit);
            assertFalse(report.limitations().contains("DIFF_SCAN_TRUNCATED"));
        }
    }

    @Test
    void theNumberOfFilesComparedByContentIsFixed() throws Exception {
        commitMove(RenameSearch.MAX_COMPARED_FILES, 400, true);
        assertEquals(RenameSearch.MAX_COMPARED_FILES, analyze().recentCommits().getFirst().changedPaths().size());

        commitMove(RenameSearch.MAX_COMPARED_FILES + 1, 400, true);
        assertEquals(2 * (RenameSearch.MAX_COMPARED_FILES + 1),
                analyze().recentCommits().getFirst().changedPaths().size());
    }

    @Test
    void aCommitWhoseRenamesCostTooMuchKeepsItsFirstPathsAndIsDeclared() throws Exception {
        commitMove(100, 1024 * 1024, false);

        ActivityReport report = assertTimeoutPreemptively(Duration.ofMinutes(2), this::analyze);

        List<String> expected = new ArrayList<>();
        for (int file = 0; file < 100; file++) expected.add(name("new", file));
        for (int file = 0; file < 100; file++) expected.add(name("old", file));
        assertEquals(expected, report.recentCommits().getFirst().changedPaths());
        assertTrue(report.limitations().contains("DIFF_SCAN_TRUNCATED"), report.limitations().toString());
    }

    @Test
    void theCostOfOneCommitIsExact() throws Exception {
        commitMove(4, 400, true);
        long cost;
        try (RenameSearch search = new RenameSearch(git.getRepository(), UNLIMITED, UNLIMITED)) {
            assertEquals(4, changes(search).size());
            cost = search.lastCost();
        }
        assertTrue(cost > 8L * RenameSearch.OBJECT_COST + 8 * 400, "files read: " + cost);

        try (RenameSearch enough = new RenameSearch(git.getRepository(), cost, UNLIMITED)) {
            assertEquals(4, changes(enough).size());
            assertEquals(4, changes(enough).size(), "each commit starts anew");
        }
        try (RenameSearch tooLittle = new RenameSearch(git.getRepository(), cost - 1, UNLIMITED)) {
            assertEquals(null, changes(tooLittle));
        }
    }

    /** Whatever the size a file declares, one that is too large to be compared is not opened. */
    @Test
    void aFileTooLargeToBeComparedIsNotOpened() throws Exception {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId declared = ObjectHistory.declaring(git.getRepository(), "blob", Long.MAX_VALUE - 10);
            TreeFormatter before = new TreeFormatter();
            before.append("old", FileMode.REGULAR_FILE, declared);
            TreeFormatter after = new TreeFormatter();
            after.append("new", FileMode.REGULAR_FILE,
                    ObjectHistory.declaring(git.getRepository(), "blob", Long.MAX_VALUE - 20));
            ObjectId[] trees = {inserter.insert(before), inserter.insert(after)};
            inserter.flush();
            try (RenameSearch search = new RenameSearch(git.getRepository()); RevWalk walk = new RevWalk(git.getRepository())) {
                search.changes(walk.parseTree(trees[0]), walk.parseTree(trees[1]), TreeFilter.ANY_DIFF);
                assertTrue(search.lastCost() > 0, "the two files were looked at");
                assertTrue(search.lastCost() < 2L * RenameSearch.OBJECT_COST, "bytes: " + search.lastCost());
            }
        }
    }

    @Test
    void theCostOfTheWholeAnalysisIsCountedOverItsCommits() throws Exception {
        commitMove(4, 400, true);
        long cost;
        try (RenameSearch search = new RenameSearch(git.getRepository(), UNLIMITED, UNLIMITED)) {
            changes(search);
            cost = search.lastCost();
        }

        try (RenameSearch search = new RenameSearch(git.getRepository(), UNLIMITED, 2 * cost)) {
            assertEquals(4, changes(search).size());
            assertEquals(4, changes(search).size());
            assertEquals(null, changes(search));
        }
    }

    /** The changes of the last commit, or {@code null} when the search was interrupted. */
    private List<DiffEntry> changes(RenameSearch search) throws IOException {
        try (RevWalk walk = new RevWalk(git.getRepository())) {
            var head = walk.parseCommit(git.getRepository().resolve(Constants.HEAD));
            RevTree before = walk.parseCommit(head.getParent(0)).getTree();
            return search.changes(before, head.getTree(), TreeFilter.ANY_DIFF).orElse(null);
        }
    }

    private ActivityReport analyze() throws Exception {
        return new GitIntelligenceService().analyze(root, new ActivityQuery(Instant.EPOCH, 10, 10, 1));
    }

    /** Two commits: {@code count} files, then as many of another name and of a close or of a different content. */
    private void commitMove(int count, int bytes, boolean close) throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId before = tree(inserter, "old", count, file -> content(file, bytes, 'a'));
            ObjectId after = tree(inserter, "new", count, file -> content(file, bytes, close ? 'b' : 'c'));
            ObjectId first = commit(inserter, before, null);
            ObjectId second = commit(inserter, after, first);
            inserter.flush();
            var update = git.getRepository().updateRef(Constants.HEAD);
            update.setNewObjectId(second);
            update.setForceUpdate(true);
            update.disableRefLog();
            update.update();
        }
    }

    private static ObjectId commit(ObjectInserter inserter, ObjectId tree, ObjectId parent) throws IOException {
        return inserter.insert(Constants.OBJ_COMMIT, ("tree " + tree.name() + "\n"
                + (parent == null ? "" : "parent " + parent.name() + "\n") + "author " + ObjectHistory.IDENTITY
                + "\ncommitter " + ObjectHistory.IDENTITY + "\n\nmove\n").getBytes(StandardCharsets.UTF_8));
    }

    private interface Content {
        byte[] of(int file);
    }

    private static ObjectId tree(ObjectInserter inserter, String prefix, int count, Content content)
            throws IOException {
        TreeFormatter tree = new TreeFormatter();
        for (int file = 0; file < count; file++) {
            tree.append(name(prefix, file), FileMode.REGULAR_FILE,
                    inserter.insert(Constants.OBJ_BLOB, content.of(file)));
        }
        return inserter.insert(tree);
    }

    /** Lines that belong to {@code file}, or to it and {@code kind} when it is {@code 'c'}; the last one tells the kind. */
    private static byte[] content(int file, int bytes, char kind) {
        byte[] line = String.format(Locale.ROOT, "%c%06d %07d%n", kind == 'c' ? 'c' : 'a', file, file)
                .replace("\r", "").getBytes(StandardCharsets.UTF_8);
        byte[] content = new byte[bytes];
        for (int index = 0; index < bytes; index++) content[index] = line[index % line.length];
        content[bytes - 1] = (byte) kind;
        return content;
    }

    private static String name(String prefix, int file) {
        return String.format(Locale.ROOT, "%s%03d", prefix, file);
    }
}
