package com.minos.output;

import com.minos.domain.registry.DegradedEntry;
import com.minos.output.json.DeterministicJson;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Text written on a terminal from values that MINOS does not control (paths, branches, module and symbol names of an
 * analysed repository). The characters that a terminal would execute, or that would forge a line, are the ones of
 * {@link DegradedEntry#printable}; every other character is written as it is, so an ordinary path stays copyable.
 * A legitimate format character, such as the zero-width joiner of a composed emoji, is replaced too.
 * JSON outputs do not go through here: they keep the original value.
 */
public final class TerminalText {

    private TerminalText() {
    }

    /** One value, or one whole line: each unsafe character becomes {@code _}. */
    public static String value(Object value) {
        return DegradedEntry.printable(String.valueOf(value));
    }

    /** A report of one line per element: no element can add a line. */
    public static String lines(String... lines) {
        return lines(Arrays.asList(lines));
    }

    /** A report of one line per element: no element can add a line. */
    public static String lines(List<String> lines) {
        return lines.stream().map(TerminalText::value).collect(Collectors.joining("\n"));
    }

    /** One line of tab-separated cells: no cell can add a column nor a line. The result is final: {@link #value} would drop its tabs. */
    public static String row(Object... cells) {
        return Arrays.stream(cells).map(TerminalText::value).collect(Collectors.joining("\t"));
    }

    /**
     * A value between quotes, escaped as in JSON. An unsafe character is escaped instead of replaced: the original
     * value, for example the content of a source file, can still be read back.
     */
    public static String quote(String value) {
        String quoted = DeterministicJson.quote(value);
        if (value(quoted).equals(quoted)) return quoted;
        StringBuilder escaped = new StringBuilder(quoted.length() + 16);
        quoted.codePoints().mapToObj(Character::toString).forEach(character -> {
            if (value(character).equals(character)) {
                escaped.append(character);
            } else {
                character.chars().forEach(unit -> escaped.append("\\u%04x".formatted(unit)));
            }
        });
        return escaped.toString();
    }
}
