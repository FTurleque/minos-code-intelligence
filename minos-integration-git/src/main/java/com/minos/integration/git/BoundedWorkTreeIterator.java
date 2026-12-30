package com.minos.integration.git;

import com.minos.integration.git.WorkTreeState.LimitExceededException;
import org.eclipse.jgit.attributes.AttributesNode;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.FileTreeIterator;
import org.eclipse.jgit.util.SystemReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * The files of the work tree of an analysed repository, for {@link WorkTreeState}: the listing and the comparison of
 * JGit, with the ignore rules of {@link GitIgnoreRules}, the attributes of {@link WorkTreeAttributes}, and the limits
 * of {@link WorkTreeLimits} on what is listed and read.
 */
final class BoundedWorkTreeIterator extends FileTreeIterator {

    /** More than the target of a link holds on any system: 32 767 characters on Windows, 4 096 bytes on Linux. */
    static final int MAX_LINK_BYTES = 128 * 1024;

    /** The rules in force where the walk is. The walk leaves a directory without a word: the next one entered tells. */
    private static final class Rules {
        private final GitIgnoreRules rules;
        private int entered;

        private Rules(GitIgnoreRules rules) {
            this.rules = rules;
        }

        private void leaveBelow(int level) {
            for (; entered > level; entered--) rules.leave();
        }

        private void enter(Path directory, String path) throws IOException {
            rules.enter(directory, path);
            entered++;
        }
    }

    private final WorkTreeLimits limits;
    private final WorkTreeAttributes attributes;
    private final Rules rules;
    /** Whether a directory above is ignored: so is everything in this one, whatever its rules say. */
    private final boolean inIgnoredDirectory;
    /** The number of directories whose rules hold here, this one included. */
    private final int level;
    /** The entries of this directory and of those above, which the walk holds. */
    private final int heldEntries;
    private AttributesNode node;

    static BoundedWorkTreeIterator of(Repository repository, WorkTreeLimits limits, WorkTreeAttributes attributes)
            throws IOException {
        Path root = repository.getWorkTree().toPath();
        // As the status of JGit, which compares names with their case whatever core.ignoreCase says.
        GitIgnoreRules rules = new GitIgnoreRules(false, GitIgnoreRules.MAX_COST);
        try {
            GitProjectFileListing.addConfiguredExcludes(rules, repository, root);
            rules.addConfinedFile(repository.getCommonDirectory().toPath(), Path.of("info", "exclude"));
        } catch (IOException | InvalidPathException refused) {
            throw new LimitExceededException();
        }
        Rules inForce = new Rules(rules);
        inForce.enter(root, "");
        return new BoundedWorkTreeIterator(repository, limits, attributes, inForce, limits.countDirectory(root, 0));
    }

    private BoundedWorkTreeIterator(Repository repository, WorkTreeLimits limits, WorkTreeAttributes attributes,
                                    Rules rules, int heldEntries) {
        super(repository);
        this.limits = limits;
        this.attributes = attributes;
        this.rules = rules;
        this.inIgnoredDirectory = false;
        this.level = 1;
        this.heldEntries = heldEntries;
    }

    private BoundedWorkTreeIterator(BoundedWorkTreeIterator parent, boolean ignored, int heldEntries) {
        super(parent, parent.getEntryFile(), parent.fs);
        this.limits = parent.limits;
        this.attributes = parent.attributes;
        this.rules = parent.rules;
        this.inIgnoredDirectory = ignored;
        this.level = ignored ? parent.level : parent.level + 1;
        this.heldEntries = heldEntries;
    }

    @Override
    public AbstractTreeIterator createSubtreeIterator(ObjectReader reader) throws IOException {
        boolean ignored = isEntryIgnored();
        Path entered = getEntryFile().toPath();
        if (!ignored) {
            rules.leaveBelow(level);
            rules.enter(entered, getEntryPathString() + "/");
        }
        return new BoundedWorkTreeIterator(this, ignored, limits.countDirectory(entered, heldEntries));
    }

    @Override
    public boolean isEntryIgnored() throws IOException {
        if (inIgnoredDirectory) return true;
        rules.leaveBelow(level);
        return rules.rules.ignored(getEntryPathString(), FileMode.TREE.equals(getEntryRawMode()));
    }

    /** The attributes of this directory; never {@code null}, on which JGit would look for them elsewhere. */
    @Override
    public AttributesNode getEntryAttributesNode() throws IOException {
        if (node == null) node = attributes.ofDirectory(directory.toPath(), directoryPath());
        attributes.countUse(node);
        return node;
    }

    private String directoryPath() {
        String path = getEntryPathString();
        return path.substring(0, path.lastIndexOf('/') + 1);
    }

    /** Whether the current file differs from {@code entry}, a file that must be read being counted first. */
    boolean isModifiedFrom(DirCacheEntry entry, ObjectReader reader) throws IOException {
        if (entry == null) return isModified(null, true, reader);
        if (FileMode.SYMLINK.equals(getEntryRawMode()) && compareMetadata(entry) != MetadataDiff.EQUAL) {
            // The object is compared with the target, unless the metadata tells they are the same.
            long stored = storedLength(entry, reader);
            if (stored < 0 || stored > MAX_LINK_BYTES) return true;
            limits.countContent(getEntryLength());
            limits.countContent(stored);
        } else if (readsContent(entry)) {
            if (!Files.isRegularFile(getEntryFile().toPath(), LinkOption.NOFOLLOW_LINKS)) return isSpecial();
            limits.countContent(getEntryLength());
            limits.countContent(storedLength(entry, reader));
            attributes.startEntry(getEntryPathLength());
        }
        return isModified(entry, true, reader);
    }

    /**
     * A special file is never opened, and differs from any content. On Windows, a file the system stores apart, such as a
     * deduplicated one, cannot be told from it: nothing is established.
     */
    private static boolean isSpecial() throws LimitExceededException {
        if (SystemReader.getInstance().isWindows()) throw new LimitExceededException();
        return true;
    }

    /** JGit also reads the content of the index, to know its line endings; negative when its size cannot be told. */
    private static long storedLength(DirCacheEntry entry, ObjectReader reader) throws IOException {
        try {
            return reader.getObjectSize(entry.getObjectId(), Constants.OBJ_BLOB);
        } catch (MissingObjectException absent) {
            return reader.has(entry.getObjectId()) ? -1 : 0;
        }
    }

    private boolean readsContent(DirCacheEntry entry) {
        MetadataDiff metadata = compareMetadata(entry);
        return FileMode.TYPE_FILE == (getEntryRawMode() & FileMode.TYPE_MASK)
                && (metadata == MetadataDiff.DIFFER_BY_TIMESTAMP || metadata == MetadataDiff.SMUDGED);
    }
}
