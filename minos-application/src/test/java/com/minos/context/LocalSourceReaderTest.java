package com.minos.context;

import com.minos.diagnostics.UsageException;
import com.minos.domain.PositionEncoding;
import com.minos.domain.SymbolLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalSourceReaderTest {

    private static final String SOURCE = "Source.java";

    @Test
    void readsRelevantRangeAndCompleteFileExplicitly(@TempDir Path root) throws IOException {
        Path source = root.resolve("src/main/java/com/minos/Greeting.java");
        Files.createDirectories(source.getParent());
        String content = String.join("\n",
                "package com.minos;",
                "",
                "public class Greeting {",
                "    String hello() { return \"hello\"; }",
                "}"
        );
        Files.writeString(source, content, StandardCharsets.UTF_8);
        LocalSourceReader reader = new LocalSourceReader(root);
        SymbolLocation location = new SymbolLocation(
                "src/main/java/com/minos/Greeting.java",
                3, 13, 3, 21, PositionEncoding.UTF16_CODE_UNITS);

        SourceExcerpt excerpt = reader.readExcerpt(location, 1, 100).orElseThrow();
        SourceExcerpt full = reader.readFull("src/main/java/com/minos/Greeting.java");

        assertEquals(2, excerpt.startLine());
        assertEquals(4, excerpt.endLine());
        assertTrue(excerpt.content().contains("public class Greeting"));
        assertFalse(excerpt.fullFile());
        assertEquals(content, full.content());
        assertTrue(full.fullFile());
        assertFalse(full.truncated());
        assertEquals(5, full.totalFileLines());
    }

    @Test
    void rereadsCurrentContentsWhenTheSameSourcePathChanges(@TempDir Path root) throws IOException {
        Path source = root.resolve("src/Mutable.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "class VersionOne {}", StandardCharsets.UTF_8);
        LocalSourceReader reader = new LocalSourceReader(root);
        SymbolLocation location = new SymbolLocation(
                "src/Mutable.java", 1, 0, 1, 10, PositionEncoding.UTF16_CODE_UNITS);

        SourceExcerpt first = reader.readExcerpt(location, 0, 100).orElseThrow();
        Files.writeString(source, "class VersionTwoChanged {}", StandardCharsets.UTF_8);
        SourceExcerpt second = reader.readExcerpt(location, 0, 100).orElseThrow();

        assertTrue(first.content().contains("VersionOne"));
        assertTrue(second.content().contains("VersionTwoChanged"));
        assertFalse(second.content().contains("VersionOne"),
                "a long-lived source reader must never return stale cached source");
    }

    @Test
    void shrinksContextToBudgetAndTreatsOpaqueIdsAsUnavailable(@TempDir Path root)
            throws IOException {
        Path source = root.resolve("src/Long.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, String.join("\n",
                "before-before-before-before",
                "class LongDeclarationWithManyCharacters {}",
                "after-after-after-after"
        ), StandardCharsets.UTF_8);
        LocalSourceReader reader = new LocalSourceReader(root);

        SourceExcerpt excerpt = reader.readExcerpt(new SymbolLocation(
                "src/Long.java", 2, 0, 2, 10, PositionEncoding.UTF16_CODE_UNITS),
                1,
                2
        ).orElseThrow();

        assertTrue(excerpt.truncated());
        assertTrue(excerpt.estimatedTokens() <= 2);
        assertTrue(reader.readExcerpt(new SymbolLocation(
                "file:opaque", 1, 0, 1, 1, PositionEncoding.UNKNOWN),
                0,
                10
        ).isEmpty());
    }

    @Test
    void rejectsTraversalAndAbsolutePaths(@TempDir Path root) throws IOException {
        LocalSourceReader reader = new LocalSourceReader(root);

        assertThrows(IllegalArgumentException.class, () -> reader.readFull("../outside.java"));
        assertThrows(IllegalArgumentException.class, () ->
                reader.readFull(root.resolve("absolute.java").toString()));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void rejectsAPathThatHasARootWithoutBeingAbsolute(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve(".env"), "SECRET", StandardCharsets.UTF_8);
        LocalSourceReader reader = new LocalSourceReader(root);
        String drive = root.toRealPath().getRoot().toString().substring(0, 2);

        for (String fileId : List.of(drive + ".env", "/.env", "\\.env")) {
            IllegalArgumentException refusal = assertThrows(
                    IllegalArgumentException.class, () -> reader.readFull(fileId), fileId);
            assertEquals("fileId must be a project-relative path", refusal.getMessage());
            assertThrows(IllegalArgumentException.class, () -> reader.read(fileId), fileId);
        }
        assertEquals("SECRET", reader.readFull(".env").content());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void readsAFileWhoseLegalNameLooksLikeADrivePrefix(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("C:.env"), "content", StandardCharsets.UTF_8);

        assertEquals("content", new LocalSourceReader(root).readFull("C:.env").content());
    }

    @Test
    void aFileReadOnceGivesTheExcerptsOfTheReadingPerRequest(@TempDir Path root) throws IOException {
        Path source = root.resolve("src/Twice.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "class Twice {\r\n  void a() {}\r\n  void b() {}\r\n}\r\n", StandardCharsets.UTF_8);
        LocalSourceReader reader = new LocalSourceReader(root);
        SymbolLocation first = new SymbolLocation("src/Twice.java", 2, 0, 2, 1, PositionEncoding.UTF16_CODE_UNITS);
        SymbolLocation second = new SymbolLocation("src/Twice.java", 3, 0, 3, 1, PositionEncoding.UTF16_CODE_UNITS);
        SymbolLocation pastEnd = new SymbolLocation("src/Twice.java", 9, 0, 9, 1, PositionEncoding.UTF16_CODE_UNITS);

        LocalSourceReader.SourceFile file = reader.read("src/Twice.java").orElseThrow();

        assertEquals("src/Twice.java", file.fileId());
        assertEquals(reader.readExcerpt(first, 1, 100), file.excerpt(first, 1, 100));
        assertEquals(reader.readExcerpt(second, 0, 100), file.excerpt(second, 0, 100));
        assertTrue(file.excerpt(pastEnd, 0, 100).isEmpty());
        assertTrue(reader.read("src/Missing.java").isEmpty());
        assertTrue(reader.read("file:opaque").isEmpty());
    }

    @Test
    void aFileReadOnceRefusesTheLocationOfAnotherFileAndInvalidBounds(@TempDir Path root) throws IOException {
        Path source = root.resolve("src/One.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, "class One {}\n", StandardCharsets.UTF_8);
        LocalSourceReader.SourceFile file = new LocalSourceReader(root).read("src/One.java").orElseThrow();
        SymbolLocation other = new SymbolLocation("src/Other.java", 1, 0, 1, 1, PositionEncoding.UTF16_CODE_UNITS);
        SymbolLocation own = new SymbolLocation("src/One.java", 1, 0, 1, 1, PositionEncoding.UTF16_CODE_UNITS);

        assertThrows(IllegalArgumentException.class, () -> file.excerpt(other, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> file.excerpt(own, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> file.excerpt(own, 0, 0));
        assertThrows(NullPointerException.class, () -> file.excerpt(null, 0, 10));
    }

    /** Every line end, at the end of the file or not, against a reading line by line by the JDK. */
    @Test
    void everyRangeAndExcerptIsThatOfAReadingLineByLine(@TempDir Path root) throws IOException {
        List<String> contents = new ArrayList<>(List.of("", "\n", "\r", "\r\n", "\n\n", "\r\r", "\n\r", "a", " ",
                "a\nb\rc\r\nd\n\re\r\r\nf", "a\nb\rc\r\nd\n\re\r\r\nf\r"));
        for (String end : List.of("\n", "\r\n", "\r")) {
            String text = String.join(end, "first", "", "  third line", "d", "");
            contents.add(text);
            contents.add(text + "last");
        }

        for (String content : contents) {
            assertReadLikeTheReference(root, content.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void charactersBeyondAsciiAndInvalidSequencesAreThoseOfAReadingLineByLine(@TempDir Path root) throws IOException {
        byte[] valid = "\uFEFFd\u00E9j\u00E0\r\n\u20AC \u2028 \u0085\n\uD83D\uDE00 smile".getBytes(StandardCharsets.UTF_8);
        assertReadLikeTheReference(root, valid);
        for (String invalid : List.of("80", "c3", "e282", "f09f98", "c0af", "eda080", "f8888080", "ff")) {
            byte[] sequence = HexFormat.of().parseHex(invalid);
            assertReadLikeTheReference(root, joined(valid, sequence));
            assertReadLikeTheReference(root, joined(valid, sequence, "\r\nafter".getBytes(StandardCharsets.UTF_8)));
        }
    }

    /** The reader works by blocks: a line end or a character across two of them is still one. */
    @Test
    void aLineEndOrACharacterAcrossTwoReadsIsReadOnce(@TempDir Path root) throws IOException {
        for (int length = 8_189; length <= 8_194; length++) {
            String start = "x".repeat(length);
            for (String across : List.of("\r\n", "\r", "\uD83D\uDE00")) {
                byte[] content = (start + across + "after\n").getBytes(StandardCharsets.UTF_8);
                Files.write(root.resolve(SOURCE), content);
                LocalSourceReader.SourceFile file = new LocalSourceReader(root).read(SOURCE).orElseThrow();
                List<String> lines = referenceLines(content);
                assertEquals(referenceExcerpt(lines, 1, lines.size(), 0, 100_000),
                        file.excerpt(at(1, lines.size()), 0, 100_000));
            }
        }
    }

    @Test
    void aSourceIsReadUpToTheLimitOfSizeAndRefusedBeyond(@TempDir Path root) throws IOException {
        byte[] content = new byte[16 * 1_024 * 1_024 + 1];
        Arrays.fill(content, (byte) 'a');
        content[content.length - 3] = '\n';
        Files.write(root.resolve(SOURCE), Arrays.copyOf(content, content.length - 1));
        LocalSourceReader reader = new LocalSourceReader(root);

        assertEquals("a", reader.read(SOURCE).orElseThrow().range(2, 2, 10).content());
        Files.write(root.resolve(SOURCE), content);
        assertThrows(IOException.class, () -> reader.read(SOURCE));
        assertThrows(IOException.class, () -> reader.readExcerpt(at(1, 1), 0, 10));
    }

    private static SymbolLocation at(int startLine, int endLine) {
        return new SymbolLocation(SOURCE, startLine, 0, endLine, 0, PositionEncoding.UTF16_CODE_UNITS);
    }

    private static byte[] joined(byte[]... parts) {
        ByteArrayOutputStream whole = new ByteArrayOutputStream();
        for (byte[] part : parts) whole.writeBytes(part);
        return whole.toByteArray();
    }

    private static void assertReadLikeTheReference(Path root, byte[] content) throws IOException {
        Files.write(root.resolve(SOURCE), content);
        LocalSourceReader.SourceFile file = new LocalSourceReader(root).read(SOURCE).orElseThrow();
        List<String> lines = referenceLines(content);
        String label = HexFormat.of().formatHex(content);
        for (int start = 1; start <= lines.size() + 2; start++) {
            for (int end = start; end <= lines.size() + 2; end++) {
                for (int maxTokens : new int[]{1, 2, 3, 1_000}) {
                    for (int context = 0; context <= lines.size(); context++) {
                        assertEquals(referenceExcerpt(lines, start, end, context, maxTokens),
                                file.excerpt(at(start, end), context, maxTokens), label);
                    }
                    assertRangeLikeTheReference(file, lines, start, end, maxTokens, label);
                }
            }
        }
    }

    private static void assertRangeLikeTheReference(
            LocalSourceReader.SourceFile file, List<String> lines, int start, int end, int maxTokens, String label) {
        if (lines.isEmpty() && start == 1) {
            assertEquals(new SourceExcerpt(SOURCE, 1, 1, "", true, false, 0, 0, 0),
                    file.range(start, end, maxTokens), label);
            return;
        }
        Optional<SourceExcerpt> expected = referenceExcerpt(lines, start, end, 0, maxTokens);
        if (expected.isEmpty()) {
            assertEquals("startLine is after the last line of the file: " + lines.size(),
                    assertThrows(UsageException.class, () -> file.range(start, end, maxTokens), label).getMessage());
            return;
        }
        SourceExcerpt cut = expected.orElseThrow();
        boolean everyLine = cut.startLine() == 1 && cut.endLine() == lines.size() && !cut.truncated();
        assertEquals(new SourceExcerpt(SOURCE, cut.startLine(), cut.endLine(), cut.content(), everyLine,
                cut.truncated(), cut.estimatedTokens(), cut.totalFileLines(), cut.totalFileTokens()),
                file.range(start, end, maxTokens), label);
    }

    private static List<String> referenceLines(byte[] content) throws IOException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) lines.add(line);
        }
        return lines;
    }

    /** The excerpt of {@code lines}: the context is taken away line by line, the longest side first, to fit. */
    private static Optional<SourceExcerpt> referenceExcerpt(
            List<String> lines, int startLine, int endLine, int context, int maxTokens) {
        if (startLine > lines.size()) return Optional.empty();
        int lastLine = Math.min(endLine, lines.size());
        int from = Math.max(1, startLine - context);
        int to = Math.min(lines.size(), lastLine + context);
        boolean truncated = false;
        while (tokens(text(lines, from, to)) > maxTokens && (from < startLine || to > lastLine)) {
            if (to - lastLine >= startLine - from) to--;
            else from++;
            truncated = true;
        }
        String content = text(lines, from, to);
        if (tokens(content) > maxTokens) {
            content = TokenEstimator.truncate(content, maxTokens);
            truncated = true;
        }
        int lineCount = content.split("\n", -1).length;
        return Optional.of(new SourceExcerpt(SOURCE, from, from + lineCount - 1, content, false, truncated,
                tokens(content), lines.size(), tokens(text(lines, 1, lines.size()))));
    }

    private static String text(List<String> lines, int from, int to) {
        return String.join("\n", lines.subList(from - 1, to));
    }

    private static int tokens(String text) {
        return (text.getBytes(StandardCharsets.UTF_8).length + 3) / 4;
    }
}
