package com.minos.application.semantic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The normalized text and the terms that {@link LexicalTextReader} reads, repetitions included. */
class LexicalTextReaderTest {

    @Test
    void anIdentifierWithoutBoundaryIsOneTerm() {
        assertRead("greeting http2 v1 sha256", "Greeting, HTTP2: v1; sha256!", "greeting", "http2", "v1", "sha256");
    }

    @Test
    void eachBoundaryGivesAWordBesidesTheWholeIdentifier() {
        assertRead("greetingservice", "GreetingService", "greeting", "greetingservice", "service");
        assertRead("greeting_service", "greeting_service", "greeting", "greeting_service", "service");
        assertRead("httpserverconfig", "HTTPServerConfig", "http", "server", "httpserverconfig", "config");
        assertRead("sha256hex", "sha256Hex", "sha256", "sha256hex", "hex");
        assertRead("xvalue", "xValue", "xvalue", "value");
        assertRead("ab", "aB", "ab");
        assertRead("max_utf8_bytes", "MAX_UTF8_BYTES", "max", "utf8", "max_utf8_bytes", "bytes");
    }

    @Test
    void underscoresAloneOrAtTheEdgesGiveNoEmptyWord() {
        assertRead("__init__ _ __", "__init__ _ __", "init", "__init__", "__");
    }

    @Test
    void separatorsAtTheEdgesOrRepeatedLeaveOneSpaceBetweenTerms() {
        assertRead("one two", "  -- one ::\n two .", "one", "two");
        assertRead("", " .. ");
        assertRead("", "");
        assertRead("", null);
    }

    @Test
    void theCaseOfOtherAlphabetsIsReadAndScriptsWithoutCaseHaveNoBoundary() {
        assertRead("étatcivil", "ÉtatCivil", "état", "étatcivil", "civil");
        assertRead("ǆemoǆemo", "ǅemoǅemo", "ǆemo", "ǆemoǆemo", "ǆemo");
        assertRead("漢字store", "漢字Store", "漢字store");
        assertRead("𐐨𐐩𐐨𐐩", "𐐀𐐩𐐀𐐩", "𐐨𐐩", "𐐨𐐩𐐨𐐩", "𐐨𐐩");
    }

    @Test
    void aLowerCaseThatBringsAMarkSeparatesTerms() {
        assertRead("i stanbulstore", "İstanbulStore", "stanbul", "stanbulstore", "store");
    }

    /** One reader serves a whole corpus: neither a longer text nor an unfinished identifier leaks into the next one. */
    @Test
    void aReaderKeepsNothingOfThePreviousText() {
        List<String> read = new ArrayList<>();
        LexicalTextReader reader = new LexicalTextReader(
                (characters, start, end) -> read.add(new String(characters, start, end - start)));
        assertEquals("x".repeat(5_000) + " httpserver", reader.read("x".repeat(5_000) + " HTTPServer"));
        read.clear();
        assertEquals("erver a", reader.read("erver a"));
        assertEquals(List.of("erver"), read);
        assertEquals("i ".repeat(3_000).strip(), reader.read("İ".repeat(3_000)));
    }

    /** Every code point between two letters, against the normalization written the plain way. */
    @Test
    void theNormalizedTextIsTheLowerCaseWithoutItsSeparators() {
        LexicalTextReader reader = new LexicalTextReader((characters, start, end) -> { });
        for (int codePoint = 0; codePoint <= Character.MAX_CODE_POINT; codePoint++) {
            if (Character.getType(codePoint) == Character.SURROGATE) continue;
            String text = "Σ" + Character.toString(codePoint) + "Σ " + Character.toString(codePoint);
            assertEquals(plainlyNormalized(text), reader.read(text), Integer.toHexString(codePoint));
        }
    }

    private static String plainlyNormalized(String text) {
        StringBuilder normalized = new StringBuilder();
        text.toLowerCase(Locale.ROOT).codePoints().forEach(codePoint -> {
            int type = Character.getType(codePoint);
            boolean kept = codePoint == '_' || Character.isLetter(codePoint) || type == Character.DECIMAL_DIGIT_NUMBER
                    || type == Character.LETTER_NUMBER || type == Character.OTHER_NUMBER;
            if (kept) normalized.appendCodePoint(codePoint);
            else normalized.append(' ');
        });
        return normalized.toString().replaceAll(" +", " ").strip();
    }

    private static void assertRead(String normalized, String text, String... terms) {
        List<String> read = new ArrayList<>();
        assertEquals(normalized, new LexicalTextReader(
                (characters, start, end) -> read.add(new String(characters, start, end - start))).read(text));
        assertEquals(List.of(terms), read);
    }
}
