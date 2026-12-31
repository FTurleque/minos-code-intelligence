package com.minos.integration.git;

import com.minos.integration.git.WorkTreeState.LimitExceededException;
import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;
import org.eclipse.jgit.attributes.AttributesNode;
import org.eclipse.jgit.attributes.AttributesNodeProvider;
import org.eclipse.jgit.attributes.AttributesRule;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Git attributes that hold in the work tree of an analysed repository. JGit parses their rules and applies them;
 * this class bounds what a file of rules weighs, and counts what each use of it may cost before JGit does it.
 */
final class WorkTreeAttributes implements AttributesNodeProvider {

    static final int MAX_FILE_BYTES = 1024 * 1024;
    static final int MAX_MACROS = 256;
    private static final String CORE = "core";
    private static final String ATTRIBUTES_FILE = "attributesFile";
    private static final String MACRO = "[attr]";
    private static final AttributesNode NONE = new AttributesNode(List.of());
    /** A pattern with more wildcards is counted as if it had this number of them. */
    private static final int MAX_COUNTED_WILDCARDS = 16;
    private static final int CHARACTERS_PER_STEP = 8;

    /** How many patterns of a file have a given number of costly wildcards, and what applying every rule adds. */
    private static final class Weight {
        private final int[] patternsByWildcards;
        private final long attributes;

        private Weight(int[] patternsByWildcards, long attributes) {
            this.patternsByWildcards = patternsByWildcards;
            this.attributes = attributes;
        }
    }

    private final Repository repository;
    private final WorkTreeLimits limits;
    private final DirCache index;
    private final AttributesNode userNode;
    private final AttributesNode infoNode;
    private final Map<AttributesNode, Weight> weights = new IdentityHashMap<>();
    private int pathLength;

    WorkTreeAttributes(Repository repository, WorkTreeLimits limits, DirCache index) throws IOException {
        this.repository = repository;
        this.limits = limits;
        this.index = index;
        this.userNode = configured();
        this.infoNode = ofFile(repository.getCommonDirectory().toPath(), Path.of("info", "attributes"));
    }

    /** Tells the length of the path whose attributes are asked next, and counts the rules that hold everywhere. */
    void startEntry(int length) throws IOException {
        pathLength = length;
        countUse(userNode);
        countUse(infoNode);
    }

    /** Counts one use of the rules of {@code node}. */
    void countUse(AttributesNode node) throws IOException {
        Weight weight = weights.get(node);
        if (weight == null) return;
        long cost = weight.attributes;
        int[] patterns = weight.patternsByWildcards;
        for (int wildcards = 0; wildcards < patterns.length; wildcards++) {
            if (patterns[wildcards] > 0) limits.countAttributes(patterns[wildcards] * matchingCost(wildcards));
        }
        limits.countAttributes(cost);
    }

    /** At most the ways to share out a path between the wildcards of a pattern. */
    private long matchingCost(int wildcards) {
        double ways = 1;
        for (int wildcard = 1; wildcard <= wildcards; wildcard++) ways *= (double) (pathLength + wildcard) / wildcard;
        return 1 + (long) Math.min(ways / CHARACTERS_PER_STEP, Integer.MAX_VALUE);
    }

    /** The rules of one directory of the work tree, those of the index for a file a sparse work tree leaves out. */
    AttributesNode ofDirectory(Path directory, String path) throws IOException {
        AttributesNode node = ofFile(directory, Path.of(Constants.DOT_GIT_ATTRIBUTES));
        if (node != null) return node;
        DirCacheEntry entry = index.getEntry(path + Constants.DOT_GIT_ATTRIBUTES);
        if (entry == null || !entry.isSkipWorkTree()) return NONE;
        try (ObjectReader reader = repository.newObjectReader();
             InputStream content = reader.open(entry.getObjectId(), Constants.OBJ_BLOB).openStream()) {
            return parse(content);
        }
    }

    @Override
    public AttributesNode getInfoAttributesNode() {
        return infoNode;
    }

    @Override
    public AttributesNode getGlobalAttributesNode() {
        return userNode;
    }

    /**
     * The file {@code core.attributesFile} names. As for {@code core.excludesFile}, the one the repository itself names
     * must lie in its work tree, and is not looked for elsewhere.
     */
    private AttributesNode configured() throws IOException {
        String declared = TrustedRepositoryOpening.declaredByTheRepository(repository)
                .getString(CORE, null, ATTRIBUTES_FILE);
        String configured = repository.getConfig().getString(CORE, null, ATTRIBUTES_FILE);
        if (configured == null || configured.isEmpty()) return null;
        try {
            if (declared != null) {
                if (GitProjectFileListing.interpolated(declared)) throw new LimitExceededException();
                Path root = repository.getWorkTree().toPath();
                Path file = root.resolve(declared).normalize();
                if (file.equals(root) || !file.startsWith(root)) throw new LimitExceededException();
                return ofFile(root, root.relativize(file));
            }
            File file = configured.startsWith("~/")
                    ? repository.getFS().resolve(repository.getFS().userHome(), configured.substring(2))
                    : repository.getFS().resolve(null, configured);
            if (!file.isFile()) return null;
            try (InputStream content = ConfinedFileOpener.openRegularFileNoFollow(file.toPath().toRealPath())) {
                return parse(content);
            }
        } catch (InvalidPathException unusable) {
            throw new LimitExceededException();
        }
    }

    /**
     * The rules of {@code root/relative}: {@code null} only when there is nothing at that place, {@link #NONE} for a
     * link or a directory, which Git ignores.
     */
    private AttributesNode ofFile(Path root, Path relative) throws IOException {
        try {
            BasicFileAttributes file = Files.readAttributes(
                    root.resolve(relative), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (file.isSymbolicLink() || file.isDirectory()) return NONE;
            try (InputStream content = Channels.newInputStream(
                    ConfinedFileOpener.openConfinedRegularFile(root, relative))) {
                return parse(content);
            }
        } catch (NoSuchFileException absent) {
            return null;
        } catch (LimitExceededException limit) {
            throw limit;
        } catch (IOException unreadable) {
            throw new LimitExceededException();
        }
    }

    private AttributesNode parse(InputStream source) throws IOException {
        byte[] content;
        try (InputStream bounded = new BoundedInputStream(source, MAX_FILE_BYTES + 1L, "Git attributes")) {
            content = bounded.readNBytes(MAX_FILE_BYTES + 1);
        }
        if (content.length > MAX_FILE_BYTES) throw new LimitExceededException();
        limits.countAttributes(content.length);
        AttributesNode node = new AttributesNode();
        node.parse(new ByteArrayInputStream(content));
        int[] patterns = new int[MAX_COUNTED_WILDCARDS + 1];
        long attributes = 0;
        int macros = 0;
        for (AttributesRule rule : node.getRules()) {
            if (rule.getPattern().startsWith(MACRO)) macros++;
            else patterns[costlyWildcards(rule.getPattern())]++;
            attributes += rule.getAttributes().size();
        }
        if (macros > MAX_MACROS) throw new LimitExceededException();
        weights.put(node, new Weight(patterns, attributes));
        return node;
    }

    /**
     * The runs of stars a match may have to share a path between. A star that ends a pattern takes what is left, and a
     * pattern such as {@code *.java} is compared from its end.
     */
    private static int costlyWildcards(String pattern) {
        int runs = 0;
        for (int index = 0; index < pattern.length() - 1; index++) {
            if (pattern.charAt(index) == '*' && pattern.charAt(index + 1) != '*') runs++;
        }
        boolean suffix = runs == 1 && pattern.startsWith("*") && pattern.indexOf('/') < 0;
        return suffix ? 0 : Math.min(runs, MAX_COUNTED_WILDCARDS);
    }
}
