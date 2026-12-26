package com.minos.application.semantic;

import java.util.Arrays;
import java.util.Locale;

/**
 * Reads a text for the lexical signal of the hybrid search: its normalized form, in lower case with one space between
 * two identifiers, and its terms. A term is an identifier, that is a run of letters, digits and underscores, or a word
 * of a compound identifier. Three boundaries are read inside an identifier: an underscore, a lower case letter or a
 * digit followed by a capital, and the end of a run of capitals followed by a lower case letter ({@code HTTPServer}
 * holds {@code http} and {@code server}). A letter followed by a digit is no boundary, nor is anything in a script
 * without case.
 *
 * <p>One pass over the text, whatever it holds: it comes from an analyzed repository.</p>
 */
final class LexicalTextReader {

    /** Receives each occurrence of a term, as a range of characters that is only valid during the call. */
    @FunctionalInterface
    interface TermConsumer {
        void accept(char[] characters, int start, int end);
    }

    private enum Kind { SEPARATOR, UNDERSCORE, LOWER, UPPER, DIGIT, OTHER }

    private static final int MINIMUM_TERM_LENGTH = 2;
    /** Kinds of the ASCII characters, nearly all those of a source. */
    private static final Kind[] ASCII_KINDS = new Kind[128];

    static {
        Arrays.setAll(ASCII_KINDS, LexicalTextReader::unicodeKind);
    }

    /** The only letter whose lower case is longer: {@code i} and a combining mark, which separates identifiers. */
    private static final int CAPITAL_I_WITH_DOT = 0x130;

    private final TermConsumer terms;
    private char[] normalized;
    private int length;
    private int identifierStart;
    private int wordStart;
    private boolean compound;
    private Kind previous;
    private Kind beforePrevious;
    private int previousStart;

    /** A reader for any number of texts, whose terms all go to {@code terms}. */
    LexicalTextReader(TermConsumer terms) {
        this.normalized = new char[1_024];
        this.terms = terms;
    }

    /** The normalized form of {@code text}, whose terms are given to the consumer, repetitions included. */
    String read(String text) {
        if (text == null) return "";
        start(text.length());
        String lower = null;
        int lowerOffset = 0;
        int offset = 0;
        while (offset < text.length()) {
            int original = text.codePointAt(offset);
            offset += Character.charCount(original);
            if (original < ASCII_KINDS.length) {
                Kind kind = ASCII_KINDS[original];
                append(kind == Kind.UPPER ? original + ('a' - 'A') : original, kind);
                lowerOffset++;
                continue;
            }
            if (lower == null) {
                // The case of the whole text, not letter by letter: the final sigma depends on its neighbours.
                lower = text.toLowerCase(Locale.ROOT);
                if (normalized.length < lower.length()) normalized = Arrays.copyOf(normalized, lower.length());
            }
            int codePoint = lower.codePointAt(lowerOffset);
            lowerOffset += Character.charCount(codePoint);
            append(codePoint, unicodeKind(original));
            if (original == CAPITAL_I_WITH_DOT) {
                lowerOffset++;
                append(' ', Kind.SEPARATOR);
            }
        }
        return end();
    }

    private void start(int maximumLength) {
        if (normalized.length < maximumLength) normalized = new char[maximumLength];
        length = 0;
        identifierStart = 0;
        wordStart = 0;
        compound = false;
        previous = Kind.SEPARATOR;
        beforePrevious = Kind.SEPARATOR;
    }

    private void append(int codePoint, Kind kind) {
        int start = length;
        if (kind == Kind.SEPARATOR) {
            if (previous != Kind.SEPARATOR) {
                endIdentifier();
                normalized[length++] = ' ';
            }
            identifierStart = length;
            wordStart = length;
        } else {
            if (kind == Kind.UNDERSCORE || kind == Kind.UPPER && (previous == Kind.LOWER || previous == Kind.DIGIT)) {
                endWord(start);
            } else if (kind == Kind.LOWER && previous == Kind.UPPER && beforePrevious == Kind.UPPER) {
                endWord(previousStart);
            }
            put(codePoint);
            if (kind == Kind.UNDERSCORE) wordStart = length;
        }
        beforePrevious = previous;
        previous = kind;
        previousStart = start;
    }

    private void put(int codePoint) {
        if (Character.isBmpCodePoint(codePoint)) normalized[length++] = (char) codePoint;
        else length += Character.toChars(codePoint, normalized, length);
    }

    private void endWord(int end) {
        compound = true;
        term(wordStart, end);
        wordStart = end;
    }

    private void endIdentifier() {
        term(identifierStart, length);
        if (compound) term(wordStart, length);
        compound = false;
    }

    private void term(int start, int end) {
        if (end - start >= MINIMUM_TERM_LENGTH) terms.accept(normalized, start, end);
    }

    private String end() {
        if (previous != Kind.SEPARATOR) endIdentifier();
        else if (length > 0) length--;
        return new String(normalized, 0, length);
    }

    private static Kind unicodeKind(int codePoint) {
        if (codePoint == '_') return Kind.UNDERSCORE;
        return switch (Character.getType(codePoint)) {
            case Character.LOWERCASE_LETTER -> Kind.LOWER;
            case Character.UPPERCASE_LETTER, Character.TITLECASE_LETTER -> Kind.UPPER;
            case Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> Kind.DIGIT;
            case Character.MODIFIER_LETTER, Character.OTHER_LETTER -> Kind.OTHER;
            default -> Kind.SEPARATOR;
        };
    }
}
