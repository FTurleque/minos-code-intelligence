package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.integration.git.GitIntelligenceService.ActivityBudget;
import com.minos.testsupport.BoundedChildJvm;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The trees a walk holds open are weighed together. */
@Timeout(300)
class OpenTreesTest {

    private static final int MIB = 1024 * 1024;

    @TempDir
    Path temp;

    @Test
    void theAnalysisDeclaresTheTreesBeyondTheLimit() throws Exception {
        Path root = temp.resolve("nested");
        try (ObjectHistory history = new ObjectHistory(root)) {
            history.commitOfNestedDirectories(24, 6 * MIB);
        }

        String output = BoundedChildJvm.run(
                temp, "96m", Duration.ofMinutes(4), GitIntelligenceDiffWalkTest.AnalysisProbe.class, root.toString());

        assertTrue(output.contains("DIFF_SCAN_TRUNCATED"), output);
    }

    @Test
    void theSumIsThatOfTheDirectoriesAboveAndNotOfThoseLeft() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("sum").toFile()).call();
             ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId sixth = padded(inserter, (int) (OpenTrees.MAX_BYTES / 6), null);
            TreeFormatter sides = new TreeFormatter();
            for (int index = 0; index < 10; index++) sides.append("d" + index, FileMode.TREE, sixth);
            ObjectId half = padded(inserter, (int) (OpenTrees.MAX_BYTES / 2), null);
            ObjectId nested = padded(inserter, (int) (OpenTrees.MAX_BYTES / 2), half);
            ObjectId root = inserter.insert(sides);
            inserter.flush();

            assertTrue(fits(git, root), "directories side by side");
            assertTrue(fits(git, half), "one directory");
            assertFalse(fits(git, nested), "a directory in another one");
        }
    }

    @Test
    void theRootsAreWeighedTogether() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("roots").toFile()).call();
             ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId half = padded(inserter, (int) (OpenTrees.MAX_BYTES / 2) + MIB, null);
            inserter.flush();
            try (var reader = git.getRepository().newObjectReader()) {
                assertTrue(new OpenTrees().openRoots(reader, null, half));
                assertFalse(new OpenTrees().openRoots(reader, half, half));
                assertFalse(new DiffWalkBounds(100, 100, 100).openRoots(reader, half, half));
            }
        }
    }

    /** The size a repository declares is any number, and the sum never comes back under the limit. */
    @Test
    void aSumBeyondTheMaximumStaysBeyondIt() {
        assertEquals(10, OpenTrees.add(4, 6, 10));
        for (long size : new long[] {7, Long.MAX_VALUE, -1, Long.MIN_VALUE}) assertEquals(11, OpenTrees.add(4, size, 10));
        assertEquals(11, OpenTrees.add(11, 0, 10));
        assertEquals(0, OpenTrees.add(0, 0, 0));
    }

    @Test
    void treesThatDeclareAnySizeAreNotOpened() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("declared").toFile()).call()) {
            ObjectId first = ObjectHistory.declaring(git.getRepository(), "tree", Long.MAX_VALUE);
            ObjectId second = ObjectHistory.declaring(git.getRepository(), "tree", Long.MAX_VALUE - 1);
            try (var reader = git.getRepository().newObjectReader()) {
                OpenTrees trees = new OpenTrees();
                assertFalse(trees.openRoots(reader, first, second));
                assertTrue(trees.readBytes() > 0);
            }
        }
    }

    @Test
    void everyTreeReadIsCountedOnce() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("count").toFile()).call();
             ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId leaf = padded(inserter, 10_000, null);
            TreeFormatter sides = new TreeFormatter();
            sides.append("a", FileMode.TREE, leaf);
            sides.append("b", FileMode.TREE, leaf);
            ObjectId root = inserter.insert(sides);
            inserter.flush();
            OpenTrees trees = new OpenTrees();
            long expected;
            try (var reader = git.getRepository().newObjectReader()) {
                expected = reader.getObjectSize(root, Constants.OBJ_TREE) + 2 * reader.getObjectSize(leaf, Constants.OBJ_TREE);
            }

            assertTrue(walk(git, root, trees));

            assertEquals(expected, trees.readBytes());
        }
    }

    @Test
    void theTreesOfOneCommitAreWeighedOverTheWholeWalk() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("walk").toFile()).call()) {
            int bytes = 8 * MIB;
            int fitting = (int) (DiffWalkBounds.MAX_TREE_BYTES / bytes) - 1;

            assertFalse(analyze(git, HistoryWalk.MAX_TREE_BYTES, commit(git, fitting, bytes))
                    .contains("DIFF_SCAN_TRUNCATED"));
            assertTrue(analyze(git, HistoryWalk.MAX_TREE_BYTES, commit(git, fitting + 2, bytes))
                    .contains("DIFF_SCAN_TRUNCATED"));
        }
    }

    @Test
    void theTreeOfTheCommitItselfIsWeighed() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("top").toFile()).call();
             ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            int limit = (int) OpenTrees.MAX_BYTES;

            assertEquals(Set.of(), analyze(git, HistoryWalk.MAX_TREE_BYTES, commit(inserter, tree(inserter, limit))));
            assertEquals(Set.of("DIFF_SCAN_TRUNCATED"),
                    analyze(git, HistoryWalk.MAX_TREE_BYTES, commit(inserter, tree(inserter, limit + 1))));
        }
    }

    @Test
    void theTreesOfTheWholeAnalysisAreWeighed() throws Exception {
        try (Git git = Git.init().setBare(true).setDirectory(temp.resolve("analysis").toFile()).call()) {
            ObjectId commit = commit(git, 1, 10_000);
            long bytes;
            try (var reader = git.getRepository().newObjectReader(); RevWalk walk = new RevWalk(reader)) {
                bytes = 10_000 + reader.getObjectSize(walk.parseCommit(commit).getTree(), Constants.OBJ_TREE);
            }

            assertEquals(Set.of(), analyze(git, bytes, commit));
            assertEquals(Set.of("HISTORY_TRUNCATED", "HISTORY_SCAN_LIMIT"), analyze(git, bytes - 1, commit));
        }
    }

    /** The limitations of the analysis of {@code head}. */
    private static Set<String> analyze(Git git, long maxTreeBytes, ObjectId head) throws Exception {
        var update = git.getRepository().updateRef(Constants.HEAD);
        update.setNewObjectId(head);
        update.setForceUpdate(true);
        update.disableRefLog();
        update.update();
        ActivityQuery query = new ActivityQuery(Instant.EPOCH, 10, 10, 1);
        Set<String> limitations = new TreeSet<>();
        ActivityBudget budget = ActivityBudget.DEFAULT;
        RetainedActivity activity = new RetainedActivity(query, budget, limitations);
        try (HistoryWalk walk = new HistoryWalk(
                git.getRepository(), query, budget, activity, limitations, maxTreeBytes)) {
            walk.truncates();
        }
        return limitations;
    }

    /** A commit of {@code directories} directories, whose trees have {@code bytes} bytes and one file. */
    private static ObjectId commit(Git git, int directories, int bytes) throws Exception {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId directory = tree(inserter, bytes);
            TreeFormatter root = new TreeFormatter();
            for (int index = 0; index < directories; index++) {
                root.append(String.format(Locale.ROOT, "d%03d", index), FileMode.TREE, directory);
            }
            return commit(inserter, inserter.insert(root));
        }
    }

    private static ObjectId commit(ObjectInserter inserter, ObjectId tree) throws Exception {
        ObjectId commit = inserter.insert(Constants.OBJ_COMMIT, ("tree " + tree.name()
                + "\nauthor " + ObjectHistory.IDENTITY + "\ncommitter " + ObjectHistory.IDENTITY
                + "\n\ntrees\n").getBytes(StandardCharsets.UTF_8));
        inserter.flush();
        return commit;
    }

    /** A tree of exactly {@code bytes} bytes and one file. */
    private static ObjectId tree(ObjectInserter inserter, int bytes) throws Exception {
        byte[] tree = new byte[bytes];
        Arrays.fill(tree, (byte) '0');
        byte[] entry = "100644 f\0".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(entry, 0, tree, bytes - entry.length - Constants.OBJECT_ID_LENGTH, entry.length);
        inserter.insert(Constants.OBJ_BLOB, new byte[0]).copyRawTo(tree, bytes - Constants.OBJECT_ID_LENGTH);
        return inserter.insert(Constants.OBJ_TREE, tree);
    }

    private static boolean fits(Git git, ObjectId root) throws Exception {
        return walk(git, root, new OpenTrees());
    }

    private static boolean walk(Git git, ObjectId root, OpenTrees trees) throws Exception {
        try (TreeWalk walk = new TreeWalk(git.getRepository())) {
            if (!trees.openRoots(walk.getObjectReader(), root)) return false;
            walk.addTree(root);
            while (walk.next()) {
                if (!walk.isSubtree()) continue;
                if (!trees.open(walk)) return false;
                walk.enterSubtree();
            }
            return true;
        }
    }

    /** A tree of about {@code bytes} bytes, {@code first} being its first directory. */
    private static ObjectId padded(ObjectInserter inserter, int bytes, ObjectId first) throws Exception {
        return inserter.insert(ObjectHistory.paddedTree(
                inserter.insert(Constants.OBJ_BLOB, new byte[0]), bytes, first));
    }
}
