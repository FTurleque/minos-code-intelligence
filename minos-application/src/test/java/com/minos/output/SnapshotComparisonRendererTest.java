package com.minos.output;

import com.minos.application.FileDifferences;
import com.minos.application.FileDifferences.Paths;
import com.minos.application.SnapshotComparison;
import com.minos.application.SymbolDifference;
import com.minos.application.SymbolDifference.Previous;
import com.minos.application.SymbolDifferences;
import com.minos.domain.SymbolKind;
import com.minos.store.RetainedSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SnapshotComparisonRendererTest {

    private static final SymbolDifferences NONE = new SymbolDifferences(0, List.of());
    private static final RetainedSnapshot FROM =
            new RetainedSnapshot("s1", Optional.of(Instant.parse("2026-12-28T10:00:00Z")), false);
    private static final RetainedSnapshot TO = new RetainedSnapshot("s2", Optional.empty(), true);

    private static final SnapshotComparison CHANGED = new SnapshotComparison("p", FROM, TO, 12,
            new SymbolDifferences(3, List.of(difference("A.added", "(): void", "src/a.ts", null))),
            new SymbolDifferences(1, List.of(difference("A.removed", null, null, null))),
            new SymbolDifferences(1, List.of(difference("A.moved", null, "src/b.ts", new Previous.File("src/a.ts")))),
            new SymbolDifferences(1, List.of(
                    difference("A.changed", "(id: string)", "src/a.ts", new Previous.Signature("()")))),
            2, 4, new FileDifferences.Compared(new Paths(0, List.of()), new Paths(2, List.of("src/a.ts")),
            new Paths(0, List.of())), true, List.of("SYMBOL_BODIES_NOT_COMPARED"));
    private static final SnapshotComparison WITHOUT_FILES = new SnapshotComparison("p", FROM, TO, 0, NONE, NONE, NONE,
            NONE, 0, 0, new FileDifferences.Unavailable(FileDifferences.Reason.FROM_FINGERPRINT_MISSING), false,
            List.of("FILE_FINGERPRINT_UNAVAILABLE"));

    @Test
    void theJsonHoldsWhatASymbolWasOnlyWhenItChanged() {
        assertEquals("""
                {"projectId":"p",\
                "from":{"snapshotId":"s1","publishedAt":"2026-12-28T10:00:00Z"},\
                "to":{"snapshotId":"s2","publishedAt":null},\
                "comparedSymbolCount":12,\
                "added":{"count":3,"items":[{"kind":"METHOD","qualifiedName":"A.added","signature":"(): void",\
                "file":"src/a.ts"}]},\
                "removed":{"count":1,"items":[{"kind":"METHOD","qualifiedName":"A.removed","signature":null,\
                "file":null}]},\
                "moved":{"count":1,"items":[{"kind":"METHOD","qualifiedName":"A.moved","signature":null,\
                "file":"src/b.ts","previousFile":"src/a.ts"}]},\
                "signatureChanged":{"count":1,"items":[{"kind":"METHOD","qualifiedName":"A.changed",\
                "signature":"(id: string)","file":"src/a.ts","previousSignature":"()"}]},\
                "ambiguousKeyCount":2,"uncomparableSymbolCount":4,\
                "files":{"available":true,"added":{"count":0,"items":[]},"modified":{"count":2,"items":["src/a.ts"]},\
                "removed":{"count":0,"items":[]}},\
                "truncated":true,"limitations":["SYMBOL_BODIES_NOT_COMPARED"]}""",
                SnapshotComparisonRenderer.render(CHANGED, SymbolOutputFormat.JSON));
    }

    @Test
    void unavailableFilesHaveAReasonAndNoCount() {
        String json = SnapshotComparisonRenderer.render(WITHOUT_FILES, SymbolOutputFormat.JSON);

        assertEquals("{\"available\":false,\"reason\":\"FROM_FINGERPRINT_MISSING\"}",
                json.substring(json.indexOf("\"files\":") + 8, json.indexOf(",\"truncated\"")));
        assertEquals("""
                project: p
                from: "s1" publishedAt=2026-12-28T10:00:00Z
                to: "s2" publishedAt=- (active)
                comparedSymbols: 0 (both snapshots together)
                added: 0
                removed: 0
                moved: 0
                signatureChanged: 0
                ambiguousKeys: 0
                uncomparableSymbols: 0 (both snapshots together)
                files: unavailable (FROM_FINGERPRINT_MISSING)
                truncated: false
                limitations: [FILE_FINGERPRINT_UNAVAILABLE]""",
                SnapshotComparisonRenderer.render(WITHOUT_FILES, SymbolOutputFormat.TEXT));
    }

    @Test
    void theTextHoldsOneLinePerDifference() {
        assertEquals("""
                project: p
                from: "s1" publishedAt=2026-12-28T10:00:00Z
                to: "s2" publishedAt=- (active)
                comparedSymbols: 12 (both snapshots together)
                added: 3
                - METHOD "A.added" signature="(): void" file="src/a.ts"
                removed: 1
                - METHOD "A.removed" signature=- file=-
                moved: 1
                - METHOD "A.moved" signature=- file="src/b.ts" previousFile="src/a.ts"
                signatureChanged: 1
                - METHOD "A.changed" signature="(id: string)" file="src/a.ts" previousSignature="()"
                ambiguousKeys: 2
                uncomparableSymbols: 4 (both snapshots together)
                filesAdded: 0
                filesModified: 2
                - "src/a.ts"
                filesRemoved: 0
                truncated: true (the counts are complete)
                limitations: [SYMBOL_BODIES_NOT_COMPARED]""",
                SnapshotComparisonRenderer.render(CHANGED, SymbolOutputFormat.TEXT));
    }

    /** Printable characters are enough to imitate a field: every value of the repository is between quotes. */
    @Test
    void aValueCannotPassForAnotherField() {
        String forged = "x signature=\"()\" file=\"y\"";
        SnapshotComparison hostile = new SnapshotComparison("p",
                new RetainedSnapshot("s1 publishedAt=now", Optional.empty(), false), TO, 1,
                new SymbolDifferences(1, List.of(difference(forged, null, null, null))),
                NONE, NONE, NONE, 0, 0, new FileDifferences.Compared(new Paths(1, List.of("a, b: 0")),
                new Paths(0, List.of()), new Paths(0, List.of())), false, List.of());

        List<String> lines = SnapshotComparisonRenderer.render(hostile, SymbolOutputFormat.TEXT).lines().toList();

        assertEquals("from: \"s1 publishedAt=now\" publishedAt=-", lines.get(1));
        assertEquals("- METHOD \"x signature=\\\"()\\\" file=\\\"y\\\"\" signature=- file=-", lines.get(5));
        assertEquals("- \"a, b: 0\"", lines.get(12));
    }

    /** The names, the signatures and the paths come from the analysed repository. */
    @Test
    void aHostileValueCannotForgeALineNorDriveTheTerminal() {
        SnapshotComparison hostile = new SnapshotComparison("p", FROM, TO, 1,
                new SymbolDifferences(1, List.of(difference("A\u001b[31m\nremoved: 9", "\u001b]0;t\u0007", "a\nb", null))),
                NONE, NONE, NONE, 0, 0, new FileDifferences.Compared(new Paths(1, List.of("x\u001b[2J\ny")),
                new Paths(0, List.of()), new Paths(0, List.of())), false, List.of());

        String text = SnapshotComparisonRenderer.render(hostile, SymbolOutputFormat.TEXT);

        assertFalse(text.chars().anyMatch(value -> value == 0x1b || value == 0x07), text);
        assertEquals(17, text.lines().count(), text);
    }

    private static SymbolDifference difference(String name, String signature, String file, Previous previous) {
        return new SymbolDifference(SymbolKind.METHOD, name, signature, file, previous);
    }
}
