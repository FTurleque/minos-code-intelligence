package com.minos.integration.git;

import com.minos.integration.git.GitIgnorePattern.RefusedRulesException;
import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The exclusion rules of a Git work tree, for one walk that goes down from its root. {@link GitIgnorePattern} reads and
 * matches each rule; this class decides which files they come from, their precedence, and what they may cost.
 *
 * <p>The analysed repository writes these rules. A file that cannot be read or is too large, a rule nobody can apply
 * and a cost beyond the budget each refuse the walk: a rule is never lost in silence.</p>
 *
 * <p>The cost is counted, not timed: the same tree always gives the same answer.</p>
 *
 * <p>One instance serves one walk.</p>
 */
final class GitIgnoreRules {

    /** The steps one walk may spend: a few seconds. 200 000 files under 300 usual rules stay below. */
    static final long MAX_COST = 500_000_000L;
    /** The bytes the rules in force at one directory may hold, those of its parents included. */
    static final long MAX_ACTIVE_WEIGHT = 2L * 1024L * 1024L;
    private static final long MAX_FILE_BYTES = 1024L * 1024L;
    private static final int MAX_LINE_BYTES = 8_192;
    private static final String RULES_FILE = ".gitignore";
    private static final byte[] BYTE_ORDER_MARK = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /**
     * The rules of one file, never empty; they match paths relative to the directory entered at {@code depth}, whose
     * own path takes {@code prefixLength} bytes.
     */
    private record Level(int depth, int prefixLength, List<GitIgnorePattern> rules, long weight) {
    }

    private final boolean ignoreCase;
    private final GitIgnorePattern.Budget budget;
    /** The deepest directory first: the first level that knows a path decides. */
    private final Deque<Level> levels = new ArrayDeque<>();
    private int depth;
    private long activeWeight;

    GitIgnoreRules(boolean ignoreCase, long maxCost) {
        this.ignoreCase = ignoreCase;
        this.budget = new GitIgnorePattern.Budget(maxCost);
    }

    /** Adds the rules of {@code root/relative}, for the whole work tree; an absent file has none. */
    void addConfinedFile(Path root, Path relative) throws IOException {
        push(0, readConfined(root, relative));
    }

    /** Adds the rules of a file the user configured, links included; an absent file has none. */
    void addUserFile(Path file) throws IOException {
        Path target;
        try {
            target = file.toRealPath();
        } catch (NoSuchFileException absent) {
            return;
        } catch (IOException ignored) {
            throw unreadable();
        }
        try (InputStream input = ConfinedFileOpener.openRegularFileNoFollow(target)) {
            push(0, parse(input));
        } catch (RefusedRulesException refused) {
            throw refused;
        } catch (IOException ignored) {
            throw unreadable();
        }
    }

    /**
     * Enters a directory and adds the rules of its {@code .gitignore}.
     *
     * @param path the path of the directory from the root of the work tree, empty or ending with {@code /}
     */
    void enter(Path directory, String path) throws IOException {
        depth++;
        push(bytes(path).length, readConfined(directory, Path.of(RULES_FILE)));
    }

    /** Leaves the directory entered last. */
    void leave() {
        Level deepest = levels.peek();
        if (deepest != null && deepest.depth() == depth) activeWeight -= levels.pop().weight();
        depth--;
    }

    /**
     * Whether the rules set aside the entry {@code path}, relative to the root of the work tree. Its directories must
     * have been entered: Git never looks inside a directory it ignores, and no rule brings back a file of it.
     */
    boolean ignored(String path, boolean directory) throws IOException {
        if (levels.isEmpty()) return false;
        byte[] compared = bytes(path);
        if (ignoreCase) GitIgnorePattern.lowerCase(compared);
        int name = compared.length;
        while (name > 0 && compared[name - 1] != '/') name--;
        for (Level level : levels) {
            budget.spend(1L);
            List<GitIgnorePattern> rules = level.rules();
            for (int index = rules.size() - 1; index >= 0; index--) {
                GitIgnorePattern rule = rules.get(index);
                if (rule.matches(compared, level.prefixLength(), name, directory, budget)) return !rule.negated();
            }
        }
        return false;
    }

    /** The steps spent so far. */
    long cost() {
        return budget.spent();
    }

    private void push(int prefixLength, List<GitIgnorePattern> rules) {
        if (rules.isEmpty()) return;
        long weight = 0L;
        for (GitIgnorePattern rule : rules) weight += rule.weight();
        activeWeight += weight;
        levels.push(new Level(depth, prefixLength, rules, weight));
    }

    private List<GitIgnorePattern> readConfined(Path root, Path relative) throws IOException {
        try {
            BasicFileAttributes attributes = Files.readAttributes(
                    root.resolve(relative), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            // As for Git, a directory of this name holds no rule. A link is refused instead of being skipped: its
            // author wanted rules.
            if (attributes.isDirectory() && !attributes.isOther()) return List.of();
            try (InputStream input = Channels.newInputStream(
                    ConfinedFileOpener.openConfinedRegularFile(root, relative))) {
                return parse(input);
            }
        } catch (NoSuchFileException absent) {
            return List.of();
        } catch (RefusedRulesException refused) {
            throw refused;
        } catch (IOException ignored) {
            throw unreadable();
        }
    }

    private List<GitIgnorePattern> parse(InputStream source) throws IOException {
        byte[] content;
        try (BoundedInputStream input = new BoundedInputStream(source, MAX_FILE_BYTES, "Git ignore file")) {
            content = input.readAllBytes();
        }
        // Names are compared by their UTF-8 bytes: in another encoding, a rule would match nothing.
        StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content));
        budget.spend(content.length);
        List<GitIgnorePattern> rules = new ArrayList<>();
        long weight = activeWeight;
        int start = startsWithByteOrderMark(content) ? BYTE_ORDER_MARK.length : 0;
        while (start < content.length) {
            int end = start;
            while (end < content.length && content[end] != '\n') end++;
            if (end - start > MAX_LINE_BYTES) throw unreadable();
            // As for Git, one carriage return belongs to the end of the line, on every system.
            boolean carriageReturn = end > start && content[end - 1] == '\r';
            byte[] line = Arrays.copyOfRange(content, start, carriageReturn ? end - 1 : end);
            if (GitIgnorePattern.holdsRule(line)) {
                GitIgnorePattern rule = GitIgnorePattern.parse(line, ignoreCase);
                rules.add(rule);
                weight += rule.weight();
                if (weight > MAX_ACTIVE_WEIGHT) {
                    throw new RefusedRulesException(
                            "The Git ignore rules in force at one directory exceed their size limit");
                }
            }
            start = end + 1;
        }
        return rules;
    }

    private static boolean startsWithByteOrderMark(byte[] content) {
        return content.length >= BYTE_ORDER_MARK.length
                && Arrays.equals(content, 0, BYTE_ORDER_MARK.length, BYTE_ORDER_MARK, 0, BYTE_ORDER_MARK.length);
    }

    private static byte[] bytes(String path) {
        return path.getBytes(StandardCharsets.UTF_8);
    }

    /** Neither the path nor the cause: a rule file is content of the repository, or of the account of the user. */
    private static RefusedRulesException unreadable() {
        return new RefusedRulesException("A Git ignore file of the project cannot be read");
    }
}
