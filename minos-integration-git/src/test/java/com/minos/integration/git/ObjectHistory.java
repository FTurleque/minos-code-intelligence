package com.minos.integration.git;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A history written as Git objects only, in a bare repository: a path longer than a file system accepts, or an
 * author no command line would take, can be committed on every platform.
 */
final class ObjectHistory implements AutoCloseable {

    static final Instant FIRST_COMMIT = Instant.parse("2026-01-01T00:00:00Z");

    /** An author or a committer as Git writes it, at the time of {@link #FIRST_COMMIT}. */
    static final String IDENTITY = "Ada <ada@example.invalid> " + FIRST_COMMIT.getEpochSecond() + " +0000";

    private final Git git;
    private final Map<String, ObjectId> files = new TreeMap<>();
    private ObjectId head;
    private int commits;

    ObjectHistory(Path root) throws Exception {
        git = Git.init().setBare(true).setDirectory(root.toFile()).setInitialBranch("main").call();
    }

    ObjectHistory commit(String name, String email, String message, String... changedPaths) throws IOException {
        return commit(name, email, FIRST_COMMIT.plusSeconds(commits), message, changedPaths);
    }

    /** One commit on top of the previous one that gives each of {@code changedPaths} a content of its own. */
    ObjectHistory commit(String name, String email, Instant when, String message, String... changedPaths)
            throws IOException {
        Repository repository = git.getRepository();
        try (ObjectInserter inserter = repository.newObjectInserter()) {
            for (String path : changedPaths) {
                byte[] content = ("commit " + commits + " of " + path).getBytes(StandardCharsets.UTF_8);
                files.put(path, inserter.insert(Constants.OBJ_BLOB, content));
            }
            CommitBuilder commit = new CommitBuilder();
            commit.setTreeId(tree(inserter));
            if (head != null) commit.setParentId(head);
            PersonIdent author = new PersonIdent(name, email, when, ZoneOffset.UTC);
            commit.setAuthor(author);
            commit.setCommitter(author);
            commit.setMessage(message);
            head = inserter.insert(commit);
            inserter.flush();
        }
        commits++;
        publishHead();
        return this;
    }

    /** One commit whose tree is {@code levels} levels of directories, each the same ten times, down to {@code leaves}. */
    ObjectHistory commitOfSharedDirectories(int levels, String... leaves) throws IOException {
        return commitOfSharedDirectoriesUnder("", levels, leaves);
    }

    /** As {@link #commitOfSharedDirectories}, all of them in the directory {@code top}, unless it is empty. */
    ObjectHistory commitOfSharedDirectoriesUnder(String top, int levels, String... leaves) throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId content = inserter.insert(Constants.OBJ_BLOB, new byte[]{'x'});
            TreeFormatter deepest = new TreeFormatter();
            for (String leaf : leaves) deepest.append(leaf, FileMode.REGULAR_FILE, content);
            ObjectId tree = inserter.insert(deepest);
            for (int level = 0; level < levels; level++) {
                TreeFormatter directory = new TreeFormatter();
                for (int index = 0; index < 10; index++) directory.append("d" + index, FileMode.TREE, tree);
                tree = inserter.insert(directory);
            }
            if (!top.isEmpty()) {
                TreeFormatter root = new TreeFormatter();
                root.append(top, FileMode.TREE, tree);
                tree = inserter.insert(root);
            }
            head = insertRaw(inserter, tree, List.of(), IDENTITY, IDENTITY, "shared directories");
            inserter.flush();
        }
        publishHead();
        return this;
    }

    /**
     * One commit on top of the previous one, of {@code directories} directories of {@code filesPerDirectory} files. The
     * first {@code changedPerDirectory} files of each have the content of this commit, the others always the same.
     */
    ObjectHistory commitOfWideDirectories(int directories, int filesPerDirectory, int changedPerDirectory)
            throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId kept = inserter.insert(Constants.OBJ_BLOB, new byte[]{'x'});
            ObjectId changed = inserter.insert(Constants.OBJ_BLOB, new byte[]{'y', (byte) commits});
            TreeFormatter directory = new TreeFormatter();
            for (int file = 0; file < filesPerDirectory; file++) {
                directory.append(String.format(Locale.ROOT, "f%06d", file), FileMode.REGULAR_FILE,
                        file < changedPerDirectory ? changed : kept);
            }
            ObjectId files = inserter.insert(directory);
            TreeFormatter root = new TreeFormatter();
            for (int index = 0; index < directories; index++) {
                root.append(String.format(Locale.ROOT, "d%06d", index), FileMode.TREE, files);
            }
            head = insertRaw(inserter, inserter.insert(root), head == null ? List.of() : List.of(head),
                    IDENTITY, IDENTITY, "wide directories");
            inserter.flush();
        }
        commits++;
        publishHead();
        return this;
    }

    /** A commit that merges {@code parents} root commits, each with a message of its own that ends with {@code body}. */
    ObjectHistory mergeOfRoots(int parents, String body) throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            ObjectId tree = inserter.insert(new TreeFormatter());
            List<ObjectId> roots = new ArrayList<>();
            for (int index = 0; index < parents; index++) {
                roots.add(insertRaw(inserter, tree, List.of(), IDENTITY, IDENTITY, "root " + index + "\n\n" + body));
            }
            head = insertRaw(inserter, tree, roots, IDENTITY, IDENTITY, "merge");
            inserter.flush();
        }
        publishHead();
        return this;
    }

    /** One commit on top of the previous one, its header lines written as given: empty ones are left out. */
    ObjectHistory commitWithHeaders(String author, String committer, String message, String changedPath)
            throws IOException {
        try (ObjectInserter inserter = git.getRepository().newObjectInserter()) {
            files.put(changedPath, inserter.insert(Constants.OBJ_BLOB, message.getBytes(StandardCharsets.UTF_8)));
            head = insertRaw(inserter, tree(inserter), head == null ? List.of() : List.of(head),
                    author, committer, message);
            inserter.flush();
        }
        commits++;
        publishHead();
        return this;
    }

    private static ObjectId insertRaw(ObjectInserter inserter, ObjectId tree, List<ObjectId> parents,
                                      String author, String committer, String message) throws IOException {
        StringBuilder commit = new StringBuilder("tree " + tree.name() + "\n");
        for (ObjectId parent : parents) commit.append("parent ").append(parent.name()).append('\n');
        if (!author.isEmpty()) commit.append("author ").append(author).append('\n');
        if (!committer.isEmpty()) commit.append("committer ").append(committer).append('\n');
        commit.append('\n').append(message);
        return inserter.insert(Constants.OBJ_COMMIT, commit.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void publishHead() throws IOException {
        RefUpdate update = git.getRepository().updateRef(Constants.HEAD);
        update.setNewObjectId(head);
        update.disableRefLog();
        RefUpdate.Result result = update.update();
        assertTrue(result == RefUpdate.Result.NEW || result == RefUpdate.Result.FAST_FORWARD, result.toString());
    }

    private ObjectId tree(ObjectInserter inserter) throws IOException {
        DirCache index = DirCache.newInCore();
        DirCacheBuilder builder = index.builder();
        files.forEach((path, content) -> {
            DirCacheEntry entry = new DirCacheEntry(path);
            entry.setFileMode(FileMode.REGULAR_FILE);
            entry.setObjectId(content);
            builder.add(entry);
        });
        builder.finish();
        return index.writeTree(inserter);
    }

    @Override
    public void close() {
        git.close();
    }
}
