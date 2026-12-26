package com.minos.architecture;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.io.ConfinedFileOpener;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads the architecture rules file, a public JSON format of version 1 whose keys are closed. A key that is unknown,
 * repeated or of another type is refused: a typing mistake must not switch a rule off in silence.
 *
 * <p>The operator names the file. MINOS looks for no rules file by itself, and in particular none in the analysed
 * repository. The file is opened once, without following a link, and read up to {@link #MAX_BYTES}.</p>
 */
public final class ArchitectureRulesReader {

    public static final int MAX_BYTES = 1024 * 1024;

    private static final JsonFactory JSON = new JsonFactory();
    private static final String ONLY_VERSION_1 = "only version 1 is read";
    private static final String ONE_OBJECT = "the rules must be one JSON object";
    private static final String NOT_UTF_8 = "the rules must be written in UTF-8, without a byte order mark";

    private ArchitectureRulesReader() {
    }

    /** @throws ArchitectureRulesException when the file cannot be read or its form is not the one of version 1 */
    public static ArchitectureRules read(Path file) {
        String content = decode(bytes(file));
        try (JsonParser parser = JSON.createParser(content)) {
            return rules(parser);
        } catch (JsonProcessingException malformed) {
            throw new ArchitectureRulesException("the rules are not valid JSON" + position(malformed.getLocation()));
        } catch (IOException unreadable) {
            throw new ArchitectureRulesException("the rules cannot be read");
        }
    }

    private static byte[] bytes(Path file) {
        byte[] content;
        try (InputStream input = ConfinedFileOpener.openRegularFileNoFollow(file)) {
            content = input.readNBytes(MAX_BYTES + 1);
        } catch (ConfinedFileOpener.ConfinementException refused) {
            throw new ArchitectureRulesException("the rules file must be a regular file, not a link nor a directory");
        } catch (NoSuchFileException absent) {
            throw new ArchitectureRulesException("the rules file does not exist");
        } catch (IOException unreadable) {
            throw new ArchitectureRulesException("the rules file cannot be read");
        }
        if (content.length > MAX_BYTES) {
            throw new ArchitectureRulesException("the rules file is larger than " + MAX_BYTES + " bytes");
        }
        return content;
    }

    private static String decode(byte[] content) {
        String text;
        try {
            // A new decoder reports malformed input instead of replacing it.
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
        } catch (CharacterCodingException notUtf8) {
            throw new ArchitectureRulesException(NOT_UTF_8);
        }
        if (text.startsWith("\ufeff")) {
            throw new ArchitectureRulesException(NOT_UTF_8);
        }
        return text;
    }

    private static ArchitectureRules rules(JsonParser parser) throws IOException {
        if (parser.nextToken() != JsonToken.START_OBJECT) {
            throw new ArchitectureRulesException(ONE_OBJECT);
        }
        Set<String> keys = new HashSet<>();
        List<ForbiddenDependency> forbidden = List.of();
        boolean acyclic = false;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String key = newKey(parser, keys, "");
            parser.nextToken();
            switch (key) {
                case "version" -> requireVersion1(parser);
                case "forbidden" -> forbidden = forbidden(parser);
                case "acyclic" -> acyclic = bool(parser);
                default -> throw new ArchitectureRulesException("unknown key", key);
            }
        }
        if (parser.nextToken() != null) {
            throw new ArchitectureRulesException(ONE_OBJECT + ", with nothing after it");
        }
        if (!keys.contains("version")) {
            throw new ArchitectureRulesException("version is missing: " + ONLY_VERSION_1);
        }
        return new ArchitectureRules(forbidden, acyclic);
    }

    private static void requireVersion1(JsonParser parser) throws IOException {
        if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
            throw new ArchitectureRulesException("version must be an integer: " + ONLY_VERSION_1);
        }
        if (!"1".equals(parser.getText())) {
            throw new ArchitectureRulesException(ONLY_VERSION_1);
        }
    }

    private static boolean bool(JsonParser parser) {
        return switch (parser.currentToken()) {
            case VALUE_TRUE -> true;
            case VALUE_FALSE -> false;
            default -> throw new ArchitectureRulesException("acyclic must be true or false");
        };
    }

    private static List<ForbiddenDependency> forbidden(JsonParser parser) throws IOException {
        if (parser.currentToken() != JsonToken.START_ARRAY) {
            throw new ArchitectureRulesException("forbidden must be a list");
        }
        List<ForbiddenDependency> rules = new ArrayList<>();
        while (parser.nextToken() != JsonToken.END_ARRAY) {
            rules.add(rule(parser, "forbidden[" + rules.size() + "]"));
        }
        if (rules.isEmpty()) {
            throw new ArchitectureRulesException("forbidden must not be empty: leave the key out to forbid nothing");
        }
        return rules;
    }

    private static ForbiddenDependency rule(JsonParser parser, String place) throws IOException {
        if (parser.currentToken() != JsonToken.START_OBJECT) {
            throw new ArchitectureRulesException(place + " must be an object with the keys from and to");
        }
        Set<String> keys = new HashSet<>();
        String from = null;
        String to = null;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String key = newKey(parser, keys, " in " + place);
            parser.nextToken();
            switch (key) {
                case "from" -> from = module(parser, place + ".from");
                case "to" -> to = module(parser, place + ".to");
                default -> throw new ArchitectureRulesException("unknown key in " + place, key);
            }
        }
        if (from == null || to == null) {
            throw new ArchitectureRulesException(place + (from == null ? ".from" : ".to") + " is missing");
        }
        return new ForbiddenDependency(from, to);
    }

    private static String module(JsonParser parser, String place) throws IOException {
        if (parser.currentToken() != JsonToken.VALUE_STRING) {
            throw new ArchitectureRulesException(place + " must be a string");
        }
        return parser.getText();
    }

    private static String newKey(JsonParser parser, Set<String> keys, String place) throws IOException {
        String key = parser.currentName();
        if (!keys.add(key)) {
            throw new ArchitectureRulesException("repeated key" + place, key);
        }
        return key;
    }

    private static String position(JsonLocation location) {
        return location == null ? "" : " (line " + location.getLineNr() + ", column " + location.getColumnNr() + ")";
    }
}
