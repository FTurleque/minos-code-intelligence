package com.minos.architecture;

import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The rules file is a public format, version 1: what is read, and that everything else is refused by its name. */
class ArchitectureRulesReaderTest {

    @TempDir
    Path directory;

    @Test
    void theVersionOneFormatIsRead() throws IOException {
        assertEquals(new ArchitectureRules(List.of(new ForbiddenDependency("packages/api", "packages/db"),
                new ForbiddenDependency("packages/api", "")), true), read("""
                {"version": 1,
                 "forbidden": [{"from": "packages/api", "to": "packages/db"}, {"to": "", "from": "packages/api"}],
                 "acyclic": true}
                """));
    }

    @Test
    void theRulesAreOptionalAndTheOrderOfTheKeysIsFree() throws IOException {
        assertEquals(new ArchitectureRules(List.of(), false), read("{\"version\":1}"));
        assertEquals(new ArchitectureRules(List.of(), false), read("{\"acyclic\":false,\"version\":1}"));
    }

    /** One line for each defect of the form: the message names it, with the key or the module at its origin. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            {"version":1,"forbiden":[]}                                  | unknown key: "forbiden"
            {"version":1,"Acyclic":true}                                 | unknown key: "Acyclic"
            {"version":1,"forbidden":[{"from":"a","to":"b","why":"x"}]}  | unknown key in forbidden[0]: "why"
            {"version":1,"version":1}                                    | repeated key: "version"
            {"version":1,"acyclic":true,"acyclic":false}                 | repeated key: "acyclic"
            {"version":1,"forbidden":[{"from":"a","from":"c","to":"b"}]} | repeated key in forbidden[0]: "from"
            {"acyclic":true}                                             | version is missing: only version 1 is read
            {}                                                           | version is missing: only version 1 is read
            {"version":2}                                                | only version 1 is read
            {"version":0,"acyclic":true}                                 | only version 1 is read
            {"version":2,"layers":[]}                                    | only version 1 is read
            {"version":"1"}                                              | version must be an integer: only version 1 is read
            {"version":1.0}                                              | version must be an integer: only version 1 is read
            {"version":null}                                             | version must be an integer: only version 1 is read
            {"version":1,"acyclic":"true"}                               | acyclic must be true or false
            {"version":1,"acyclic":null}                                 | acyclic must be true or false
            {"version":1,"acyclic":1}                                    | acyclic must be true or false
            {"version":1,"forbidden":{"from":"a","to":"b"}}              | forbidden must be a list
            {"version":1,"forbidden":null}                               | forbidden must be a list
            {"version":1,"forbidden":[]}                                 | forbidden must not be empty: leave the key out to forbid nothing
            {"version":1,"forbidden":["a"]}                              | forbidden[0] must be an object with the keys from and to
            {"version":1,"forbidden":[{"from":"a","to":"b"},null]}       | forbidden[1] must be an object with the keys from and to
            {"version":1,"forbidden":[{"to":"b"}]}                       | forbidden[0].from is missing
            {"version":1,"forbidden":[{"from":"a","to":"b"},{"from":"c"}]} | forbidden[1].to is missing
            {"version":1,"forbidden":[{"from":1,"to":"b"}]}              | forbidden[0].from must be a string
            {"version":1,"forbidden":[{"from":"a","to":["b"]}]}          | forbidden[0].to must be a string
            {"version":1,"forbidden":[{"from":"a","to":"a"}]}            | a forbidden dependency must name two different modules: "a"
            {"version":1,"forbidden":[{"from":"a","to":"b"},{"from":"a","to":"b"}]} | a forbidden dependency is repeated: "a", "b"
            []                                                           | the rules must be one JSON object
            1                                                            | the rules must be one JSON object
            {"version":1} {"version":1}                                  | the rules must be one JSON object, with nothing after it
            {"version":1}]                                               | the rules are not valid JSON (line 1, column 14)
            {"version":1,}                                               | the rules are not valid JSON (line 1, column 14)
            {"version":1,"forbidden":[                                   | the rules are not valid JSON (line 1, column 27)
            {'version':1}                                                | the rules are not valid JSON (line 1, column 2)
            """)
    void everythingElseIsRefusedByItsName(String content, String message) {
        assertEquals(message, refusal(content).getMessage());
    }

    @Test
    void anEmptyFileIsRefused() {
        assertEquals("the rules must be one JSON object", refusal("").getMessage());
        assertEquals("the rules must be one JSON object", refusal(" \n").getMessage());
    }

    @Test
    void onlyUtf8WithoutAByteOrderMarkIsRead() throws IOException {
        assertEquals("the rules must be written in UTF-8, without a byte order mark",
                refusal("\ufeff{\"version\":1}").getMessage());
        for (byte[] content : List.of(new byte[]{'{', (byte) 0xff, '}'},
                "{\"version\":1}".getBytes(StandardCharsets.UTF_16))) {
            Path file = Files.write(directory.resolve("rules.json"), content);
            assertEquals("the rules must be written in UTF-8, without a byte order mark", refusal(file).getMessage());
        }
    }

    @Test
    void aFileAtTheLimitIsReadAndOneMoreByteIsRefused() throws IOException {
        String rules = "{\"version\":1}";
        String atTheLimit = rules + " ".repeat(ArchitectureRulesReader.MAX_BYTES - rules.length());

        assertEquals(new ArchitectureRules(List.of(), false), read(atTheLimit));
        assertEquals("the rules file is larger than 1048576 bytes", refusal(atTheLimit + " ").getMessage());
    }

    @Test
    void aThousandForbiddenDependenciesAreReadAndOneMoreIsRefused() throws IOException {
        assertEquals(1_000, read(forbidden(1_000)).forbidden().size());
        assertEquals("at most 1000 forbidden dependencies can be checked at once", refusal(forbidden(1_001)).getMessage());
    }

    /** A limit of the JSON library is a refusal like another one, not an internal failure. */
    @Test
    void aNumberLongerThanTheParserAcceptsIsRefused() {
        assertEquals(ArchitectureRulesException.class, refusal("{\"version\":" + "1".repeat(5_000) + "}").getClass());
    }

    @Test
    void aFileThatCannotBeReadIsRefusedWithoutItsPath() {
        assertEquals("the rules file does not exist", refusal(directory.resolve("absent.json")).getMessage());
        assertEquals("the rules file must be a regular file, not a link nor a directory", refusal(directory).getMessage());
    }

    @Test
    void aLinkIsNotFollowed() throws IOException {
        Path target = Files.writeString(directory.resolve("target.json"), "{\"version\":1}");
        Path link = directory.resolve("link.json");
        TestSymbolicLinks.createOrSkip(link, target);

        assertEquals("the rules file must be a regular file, not a link nor a directory", refusal(link).getMessage());
    }

    /** A value that looks like a path or a secret does not reach a public output; the defect is still named. */
    @Test
    void thePublicMessageKeepsTheDefectWhenTheValueIsSensitive() {
        assertEquals("unknown key: \"forbiden\"", refusal("{\"version\":1,\"forbiden\":[]}").publicMessage());
        assertEquals("unknown key", refusal("{\"version\":1,\"C:/Users/someone\":[]}").publicMessage());
        assertEquals("a forbidden dependency must name two different modules",
                refusal("{\"version\":1,\"forbidden\":[{\"from\":\"/home/me\",\"to\":\"/home/me\"}]}").publicMessage());
    }

    private static String forbidden(int count) {
        return IntStream.range(0, count).mapToObj(index -> "{\"from\":\"m" + index + "\",\"to\":\"x\"}")
                .collect(Collectors.joining(",", "{\"version\":1,\"forbidden\":[", "]}"));
    }

    private ArchitectureRules read(String content) throws IOException {
        return ArchitectureRulesReader.read(Files.writeString(directory.resolve("rules.json"), content));
    }

    private ArchitectureRulesException refusal(String content) {
        try {
            return refusal(Files.writeString(directory.resolve("rules.json"), content));
        } catch (IOException fixtureError) {
            throw new AssertionError(fixtureError);
        }
    }

    /** No refusal shows the path of the file, nor keeps the failure that would show it. */
    private ArchitectureRulesException refusal(Path file) {
        ArchitectureRulesException refused =
                assertThrows(ArchitectureRulesException.class, () -> ArchitectureRulesReader.read(file));
        assertNull(refused.getCause());
        assertFalse(refused.getMessage().contains(directory.getFileName().toString()), refused.getMessage());
        return refused;
    }
}
