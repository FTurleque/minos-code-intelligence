package com.minos.integration.git;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * One line of a Git ignore file, read and matched as Git does ({@code dir.c} and {@code wildmatch.c}): byte by byte, on
 * the UTF-8 form of the names.
 *
 * <p>JGit matches characters, through regular expressions: its results differ from those of Git outside ASCII and on
 * unusual wildcards, and its time is not bounded. Here every way to match is followed at once, so the time is at most
 * the length of the rule times that of the name.</p>
 *
 * <p>A rule Git accepts but never matches, such as one with an unclosed class, is refused: its author wanted something
 * set aside.</p>
 */
final class GitIgnorePattern {

    /** What one walk may spend on its rules, counted in steps so that the same tree always gives the same answer. */
    static final class Budget {
        private static final long STEPS_BETWEEN_INTERRUPTION_CHECKS = 1L << 20;

        private final long limit;
        private long spent;
        private long nextCheck = STEPS_BETWEEN_INTERRUPTION_CHECKS;
        /** The states of the pattern being matched; {@code entered} holds the round at which each one was added. */
        private int[] current = new int[0];
        private int[] next = new int[0];
        private int[] entered = new int[0];
        private int round;

        Budget(long limit) {
            this.limit = limit;
        }

        void spend(long steps) throws IOException {
            spent += steps;
            if (spent > limit) {
                throw new RefusedRulesException("The Git ignore rules of the project cost too much to evaluate");
            }
            if (spent >= nextCheck) {
                nextCheck = spent + STEPS_BETWEEN_INTERRUPTION_CHECKS;
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedIOException("The listing of the project files was interrupted");
                }
            }
        }

        long spent() {
            return spent;
        }

        private void prepare(int states) {
            if (current.length < states) {
                current = new int[states];
                next = new int[states];
                entered = new int[states];
                round = 0;
            }
        }
    }

    private static final byte LITERAL = 0;
    /** Any byte but a separator. */
    private static final byte ANY = 1;
    private static final byte CLASS = 2;
    /** Any number of bytes without a separator. */
    private static final byte STAR = 3;
    /** Any number of bytes, separators included. */
    private static final byte EVERYTHING = 4;
    /** Nothing, or any bytes up to a separator included. */
    private static final byte DIRECTORIES = 5;
    private static final int SKIPPED_BYTES_PER_STEP = 16;
    /** What an object and its arrays weigh, and what one class weighs. */
    private static final int BASE_WEIGHT = 96;
    private static final int CLASS_WEIGHT = 64;

    private final boolean negated;
    private final boolean directoryOnly;
    /** Whether the rule holds for a name at any depth; otherwise it is matched from the directory of its file. */
    private final boolean nameOnly;
    /** What the text starts with, compared as it is. */
    private final byte[] prefix;
    /** What the name ends with, for the usual {@code *.extension}; {@code null} for another rule. */
    private final byte[] suffix;
    private final byte[] kinds;
    private final byte[] literals;
    private final long[][] classes;
    private final long weight;

    private GitIgnorePattern(boolean negated, boolean directoryOnly, boolean nameOnly, byte[] prefix, byte[] suffix,
                             Compiler wildcards) {
        this.negated = negated;
        this.directoryOnly = directoryOnly;
        this.nameOnly = nameOnly;
        this.prefix = prefix;
        this.suffix = suffix;
        this.kinds = Arrays.copyOf(wildcards.kinds, wildcards.size);
        this.literals = Arrays.copyOf(wildcards.literals, wildcards.size);
        this.classes = wildcards.classes;
        this.weight = BASE_WEIGHT + prefix.length + (suffix == null ? 0 : suffix.length)
                + (classes == null ? 2L : 10L) * kinds.length + (long) CLASS_WEIGHT * wildcards.classCount;
    }

    /** Whether a line holds a rule: neither empty nor a comment. */
    static boolean holdsRule(byte[] line) {
        return line.length > 0 && line[0] != '#';
    }

    /** Reads one line, without its end. */
    static GitIgnorePattern parse(byte[] line, boolean ignoreCase) throws IOException {
        int start = 0;
        int end = withoutTrailingSpaces(line);
        for (int index = 0; index < line.length; index++) {
            // Git reads the line up to there: a file in another encoding would lose its rules.
            if (line[index] == 0) throw unusable();
        }
        boolean negated = start < end && line[start] == '!';
        if (negated) start++;
        boolean directoryOnly = start < end && line[end - 1] == '/';
        if (directoryOnly) end--;
        boolean nameOnly = true;
        for (int index = start; index < end; index++) nameOnly &= line[index] != '/';
        if (nameOnly && start < end && line[start] == '*' && literalEnd(line, start + 1, end) == end) {
            byte[] suffix = literal(line, start + 1, end, ignoreCase);
            return new GitIgnorePattern(negated, directoryOnly, true, new byte[0], suffix, new Compiler(0));
        }
        if (start < end && line[start] == '/') start++;
        int literalEnd = literalEnd(line, start, end);
        // Git compares the text before the first wildcard apart, then reads the rest as a pattern of its own.
        // So a**/x.md crosses directories, as with Git 2.51; Git 2.56 does not, and more is set aside here.
        if (nameOnly && literalEnd < end) literalEnd = start;
        Compiler compiler = new Compiler(end - literalEnd);
        compiler.compile(line, literalEnd, end, ignoreCase);
        return new GitIgnorePattern(negated, directoryOnly, nameOnly, literal(line, start, literalEnd, ignoreCase),
                null, compiler);
    }

    boolean negated() {
        return negated;
    }

    /** What the rule holds in memory, in bytes. */
    long weight() {
        return weight;
    }

    /**
     * Whether the rule holds for an entry.
     *
     * @param path      the bytes of its path, in lower case when the case is ignored
     * @param base      where the path relative to the directory of the rule file starts
     * @param name      where its last component starts
     */
    boolean matches(byte[] path, int base, int name, boolean directory, Budget budget) throws IOException {
        budget.spend(1L);
        if (directoryOnly && !directory) return false;
        int start = nameOnly ? name : base;
        if (suffix != null) return endsWith(path, start, budget);
        if (path.length - start < prefix.length) return false;
        int common = 0;
        while (common < prefix.length && path[start + common] == prefix[common]) common++;
        budget.spend(common);
        if (common < prefix.length) return false;
        start += common;
        if (kinds.length == 0) return start == path.length;
        return matchesWildcards(path, start, budget);
    }

    private boolean endsWith(byte[] path, int start, Budget budget) throws IOException {
        int from = path.length - suffix.length;
        if (from < start) return false;
        int common = 0;
        while (common < suffix.length && path[path.length - 1 - common] == suffix[suffix.length - 1 - common]) common++;
        budget.spend(common);
        return common == suffix.length;
    }

    private boolean matchesWildcards(byte[] path, int start, Budget budget) throws IOException {
        budget.prepare(kinds.length + 1);
        nextRound(budget);
        int count = enter(0, budget.current, 0, budget);
        for (int index = start; index < path.length && count > 0; index++) {
            if (count == 1 && budget.current[0] < kinds.length && kinds[budget.current[0]] == DIRECTORIES) {
                // Only the next separator can change anything: a rule for any depth is cheap on an ordinary path.
                int separator = index;
                while (separator < path.length && path[separator] != '/') separator++;
                budget.spend((separator - index) / SKIPPED_BYTES_PER_STEP);
                if (separator == path.length) return false;
                index = separator;
            }
            budget.spend(count);
            byte value = path[index];
            nextRound(budget);
            int following = 0;
            for (int position = 0; position < count; position++) {
                following = advance(budget.current[position], value, following, budget);
            }
            int[] reached = budget.next;
            budget.next = budget.current;
            budget.current = reached;
            count = following;
        }
        for (int position = 0; position < count; position++) {
            if (budget.current[position] == kinds.length) return true;
        }
        return false;
    }

    private static void nextRound(Budget budget) {
        if (budget.round == Integer.MAX_VALUE) {
            Arrays.fill(budget.entered, 0);
            budget.round = 0;
        }
        budget.round++;
    }

    /** Adds what {@code state} becomes after one byte. */
    private int advance(int state, byte value, int count, Budget budget) {
        if (state == kinds.length) return count;
        return switch (kinds[state]) {
            case LITERAL -> value == literals[state] ? enter(state + 1, budget.next, count, budget) : count;
            case ANY -> value == '/' ? count : enter(state + 1, budget.next, count, budget);
            case CLASS -> value != '/' && holds(classes[state], value)
                    ? enter(state + 1, budget.next, count, budget) : count;
            case STAR -> value == '/' ? count : enter(state, budget.next, count, budget);
            case EVERYTHING -> enter(state, budget.next, count, budget);
            default -> {
                // Still inside the directories: only a separator ends them.
                int added = add(state, budget.next, count, budget);
                yield value == '/' ? enter(state + 1, budget.next, added, budget) : added;
            }
        };
    }

    /** Adds a state, and those it reaches without reading anything. */
    private int enter(int state, int[] states, int count, Budget budget) {
        int added = add(state, states, count, budget);
        int reached = state;
        while (reached < kinds.length && kinds[reached] >= STAR) added = add(++reached, states, added, budget);
        return added;
    }

    private static int add(int state, int[] states, int count, Budget budget) {
        if (budget.entered[state] == budget.round) return count;
        budget.entered[state] = budget.round;
        states[count] = state;
        return count + 1;
    }

    private static boolean holds(long[] members, byte value) {
        int index = value & 0xFF;
        return (members[index >> 6] & 1L << index) != 0;
    }

    /** Trailing spaces do not count, unless a backslash precedes them. */
    private static int withoutTrailingSpaces(byte[] line) {
        int spaces = -1;
        for (int index = 0; index < line.length; index++) {
            if (line[index] == ' ') {
                if (spaces < 0) spaces = index;
            } else {
                if (line[index] == '\\') index++;
                spaces = -1;
            }
        }
        return spaces < 0 ? line.length : spaces;
    }

    private static int literalEnd(byte[] line, int start, int end) {
        int index = start;
        while (index < end && "*?[\\".indexOf(line[index]) < 0) index++;
        return index;
    }

    private static byte[] literal(byte[] line, int start, int end, boolean ignoreCase) {
        byte[] text = Arrays.copyOfRange(line, start, end);
        if (ignoreCase) lowerCase(text);
        return text;
    }

    /** ASCII letters only, as Git does. */
    static void lowerCase(byte[] text) {
        for (int index = 0; index < text.length; index++) text[index] = lowerCase(text[index]);
    }

    private static byte lowerCase(byte value) {
        return value >= 'A' && value <= 'Z' ? (byte) (value + ('a' - 'A')) : value;
    }

    static RefusedRulesException unusable() {
        return new RefusedRulesException("A Git ignore rule of the project cannot be applied; correct or remove it");
    }

    /** A refusal whose message is a fixed text of these classes. */
    static final class RefusedRulesException extends IOException {
        private static final long serialVersionUID = 1L;

        RefusedRulesException(String fixedMessage) {
            super(fixedMessage);
        }
    }

    /** Turns the wildcards of a rule into the states of {@link #matchesWildcards}. */
    private static final class Compiler {
        private final byte[] kinds;
        private final byte[] literals;
        private long[][] classes;
        private int size;
        private int classCount;

        private Compiler(int length) {
            kinds = new byte[length];
            literals = new byte[length];
        }

        private void compile(byte[] text, int from, int end, boolean ignoreCase) throws IOException {
            int index = from;
            while (index < end) {
                switch (text[index]) {
                    case '\\' -> {
                        if (index + 1 >= end) throw unusable();
                        // Git compares an escaped capital as it is, even when it ignores the case of the names.
                        literal(text[index + 1]);
                        index += 2;
                    }
                    case '*' -> index = stars(text, from, index, end);
                    case '?' -> {
                        kinds[size++] = ANY;
                        index++;
                    }
                    case '[' -> index = characterClass(text, index + 1, end, ignoreCase);
                    default -> {
                        literal(ignoreCase ? lowerCase(text[index]) : text[index]);
                        index++;
                    }
                }
            }
        }

        private void literal(byte value) {
            kinds[size] = LITERAL;
            literals[size++] = value;
        }

        private int stars(byte[] text, int from, int start, int end) {
            int index = start;
            while (index < end && text[index] == '*') index++;
            boolean separatorBefore = start == from || text[start - 1] == '/';
            boolean separatorNext = index < end && text[index] == '/';
            boolean escapedSeparatorNext = index + 1 < end && text[index] == '\\' && text[index + 1] == '/';
            if (index - start < 2 || !separatorBefore
                    || index < end && !separatorNext && !escapedSeparatorNext) {
                kinds[size++] = STAR;
                return index;
            }
            kinds[size++] = separatorNext ? DIRECTORIES : EVERYTHING;
            return separatorNext ? index + 1 : index;
        }

        /** Reads a class from the byte after its opening bracket and returns the index after the closing one. */
        private int characterClass(byte[] text, int start, int end, boolean ignoreCase) throws IOException {
            long[] members = new long[4];
            int index = start;
            boolean excluded = index < end && (text[index] == '!' || text[index] == '^');
            if (excluded) index++;
            int previous = 0;
            boolean first = true;
            while (first || at(text, index, end) != ']') {
                first = false;
                int value = at(text, index, end);
                if (value == '-' && previous != 0 && at(text, index + 1, end) != ']') {
                    index++;
                    if (at(text, index, end) == '\\') index++;
                    range(members, previous, at(text, index, end), ignoreCase);
                    previous = 0;
                } else if (value == '[' && index + 1 < end && ".=".indexOf(text[index + 1]) >= 0) {
                    // Git reads these forms as ordinary characters, which nobody who writes them wants.
                    throw unusable();
                } else if (value == '[' && index + 1 < end && text[index + 1] == ':') {
                    int close = index + 2;
                    while (at(text, close, end) != ']') close++;
                    if (close - 1 > index + 1 && text[close - 1] == ':') {
                        named(members, new String(text, index + 2, close - index - 3,
                                StandardCharsets.ISO_8859_1), ignoreCase);
                        index = close;
                        previous = 0;
                    } else {
                        add(members, value);
                        previous = value;
                    }
                } else {
                    if (value == '\\') value = at(text, ++index, end);
                    add(members, value);
                    previous = value;
                }
                index++;
            }
            if (excluded) for (int word = 0; word < members.length; word++) members[word] = ~members[word];
            if (classes == null) classes = new long[kinds.length][];
            classes[size] = members;
            kinds[size++] = CLASS;
            classCount++;
            return index + 1;
        }

        private static int at(byte[] text, int index, int end) throws IOException {
            if (index >= end) throw unusable();
            return text[index] & 0xFF;
        }

        private static void range(long[] members, int first, int last, boolean ignoreCase) throws IOException {
            if (first > last) throw unusable();
            for (int value = first; value <= last; value++) {
                add(members, value);
                if (ignoreCase && value >= 'A' && value <= 'Z') add(members, value + ('a' - 'A'));
            }
        }

        private static void add(long[] members, int value) {
            members[value >> 6] |= 1L << value;
        }

        private static void named(long[] members, String name, boolean ignoreCase) throws IOException {
            for (int value = 0; value < 0x80; value++) {
                boolean lower = value >= 'a' && value <= 'z';
                boolean upper = value >= 'A' && value <= 'Z';
                boolean digit = value >= '0' && value <= '9';
                boolean graph = value > ' ' && value < 0x7F;
                boolean member = switch (name) {
                    case "alnum" -> lower || upper || digit;
                    case "alpha" -> lower || upper;
                    case "blank" -> value == ' ' || value == '\t';
                    case "cntrl" -> value < ' ' || value == 0x7F;
                    case "digit" -> digit;
                    case "graph" -> graph;
                    case "lower" -> lower;
                    case "print" -> graph || value == ' ';
                    case "punct" -> graph && !lower && !upper && !digit;
                    case "space" -> value == ' ' || value >= '\t' && value <= '\r';
                    case "upper" -> upper || ignoreCase && lower;
                    case "xdigit" -> digit || value >= 'a' && value <= 'f' || value >= 'A' && value <= 'F';
                    default -> throw unusable();
                };
                if (member) add(members, value);
            }
        }
    }
}
