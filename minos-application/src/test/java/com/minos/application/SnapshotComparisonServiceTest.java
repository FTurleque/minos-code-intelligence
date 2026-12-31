package com.minos.application;

import com.minos.application.FileDifferences.Compared;
import com.minos.application.FileDifferences.Paths;
import com.minos.application.FileDifferences.Reason;
import com.minos.application.FileDifferences.Unavailable;
import com.minos.application.SymbolDifference.Previous;
import com.minos.diagnostics.UsageException;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.incremental.FileFingerprint;
import com.minos.incremental.ProjectFingerprint;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.incremental.ProjectFingerprintSnapshot;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.RetainedSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The symbols of two snapshots are paired by what names them, and what cannot be compared is said. */
class SnapshotComparisonServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Origin INDEXER = new Origin("scip-typescript", "SCIP", "0.4.0", "run-1", OriginType.OTHER);
    private static final SymbolDifferences NONE = new SymbolDifferences(0, List.of());

    @TempDir
    Path root;

    private final RegisteredProject project = projectAt(Path.of("demo").toAbsolutePath());
    /** The retained snapshots, the active one first. */
    private final Map<String, CodeKnowledgeSnapshot> snapshots = new LinkedHashMap<>();
    private final Map<String, ProjectFingerprint> fingerprints = new HashMap<>();
    private final List<String> reads = new ArrayList<>();
    private IOException fingerprintFailure;
    /** Runs between the list of the retained snapshots and the read of one of them. */
    private Runnable beforeRead = () -> { };
    private int nextId;

    @BeforeEach
    void emptyTree() throws IOException {
        Files.createDirectories(root.resolve("src"));
    }

    @Test
    void anAddedARemovedAndAChangedSymbolAreEachInTheirList() throws IOException {
        retain("s2", method("A.keep", "(): void", "src/a.ts"), method("A.added", "(): void", "src/a.ts"),
                method("A.update", "(id: string): void", "src/a.ts"));
        retain("s1", method("A.keep", "(): void", "src/a.ts"), type("Gone", "src/gone.ts"),
                method("A.update", "(): void", "src/a.ts"));

        SnapshotComparison comparison = compare();

        assertEquals("s1", comparison.from().snapshotId());
        assertEquals(new RetainedSnapshot("s2", Optional.of(NOW), true), comparison.to());
        assertEquals(one(SymbolKind.METHOD, "A.added", "(): void", "src/a.ts", null), comparison.added());
        assertEquals(one(SymbolKind.CLASS, "Gone", null, "src/gone.ts", null), comparison.removed());
        assertEquals(one(SymbolKind.METHOD, "A.update", "(id: string): void", "src/a.ts",
                new Previous.Signature("(): void")), comparison.signatureChanged());
        assertEquals(NONE, comparison.moved());
        assertEquals(6, comparison.comparedSymbolCount());
        assertFalse(comparison.truncated());
    }

    @Test
    void aSymbolInAnotherFileIsMovedNeitherAddedNorRemoved() throws IOException {
        retain("s2", type("Service", "src/new/service.ts"));
        retain("s1", type("Service", "src/service.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(one(SymbolKind.CLASS, "Service", null, "src/new/service.ts",
                new Previous.File("src/service.ts")), comparison.moved());
        assertEquals(List.of(NONE, NONE, NONE),
                List.of(comparison.added(), comparison.removed(), comparison.signatureChanged()));
    }

    /** The identifier of a TypeScript symbol without a signature holds its position: every one of them differs here. */
    @Test
    void shiftedLinesWithOtherIdentifiersAreNoDifference() throws IOException {
        retain("s2", atLine(11, "Service", null), atLine(12, "Service.run", null), atLine(13, "Service.stop", "(): void"));
        retain("s1", atLine(10, "Service", null), atLine(11, "Service.run", null), atLine(12, "Service.stop", "(): void"));

        assertNoDifference(compare(), 6);
    }

    @Test
    void asManySymbolsUnderOneKeyAreUnchanged() throws IOException {
        retain("s2", atLine(5, "overload", null), atLine(6, "overload", null));
        retain("s1", atLine(1, "overload", null), atLine(2, "overload", null));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 4);
        assertEquals(0, comparison.ambiguousKeyCount());
        assertFalse(comparison.limitations().contains("AMBIGUOUS_KEYS_NOT_PAIRED"));
    }

    @Test
    void anotherNumberOfSymbolsUnderOneKeyIsAmbiguousAndInNoList() throws IOException {
        retain("s2", atLine(5, "overload", null), atLine(6, "overload", null), atLine(7, "overload", null));
        retain("s1", atLine(1, "overload", null), atLine(2, "overload", null));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 5);
        assertEquals(1, comparison.ambiguousKeyCount());
        assertTrue(comparison.limitations().contains("AMBIGUOUS_KEYS_NOT_PAIRED"));
    }

    @Test
    void fewerSymbolsUnderOneKeyIsAmbiguousToo() throws IOException {
        retain("s2", atLine(5, "overload", null), atLine(6, "overload", null));
        retain("s1", atLine(1, "overload", null), atLine(2, "overload", null), atLine(3, "overload", null));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 5);
        assertEquals(1, comparison.ambiguousKeyCount());
    }

    @Test
    void symbolsUnderOneNewOrOneGoneKeyAreAllCounted() throws IOException {
        retain("s2", atLine(1, "added", null), atLine(2, "added", null));
        retain("s1", atLine(1, "gone", null), atLine(2, "gone", null), atLine(3, "gone", null));

        SnapshotComparison comparison = compare();

        assertEquals(List.of("added", "added"), names(comparison.added()));
        assertEquals(List.of("gone", "gone", "gone"), names(comparison.removed()));
        assertEquals(List.of(2, 3), List.of(comparison.added().count(), comparison.removed().count()));
        assertEquals(0, comparison.ambiguousKeyCount());
    }

    /** An indexer can give one qualified name to symbols whose names differ. */
    @Test
    void theNameIsPartOfTheKey() throws IOException {
        retain("s2", named("Service.<member>", "stop"));
        retain("s1", named("Service.<member>", "run"));

        SnapshotComparison comparison = compare();

        assertEquals(List.of(1, 1), List.of(comparison.added().count(), comparison.removed().count()));
        assertEquals(List.of(NONE, NONE), List.of(comparison.moved(), comparison.signatureChanged()));
    }

    /**
     * The cost of a comparison does not depend on the hash codes of the names: whole keys and reduced ones have an
     * order. The delay is far above the time this takes, on any host.
     */
    @Test
    void symbolsWhoseKeysCollideAreComparedInReasonableTime() throws IOException {
        List<String> names = collidingNames(14);
        assertEquals(1, names.stream().map(String::hashCode).distinct().count());
        List<Symbol> former = new ArrayList<>();
        List<Symbol> current = new ArrayList<>();
        for (int index = 0; index < names.size(); index++) {
            String name = names.get(index);
            former.add(method(name, "()", "src/a.ts"));
            current.add(switch (index % 3) {
                case 0 -> method(name, "()", "src/a.ts");
                case 1 -> method(name, "()", "src/b.ts");
                default -> method(name, "(int)", "src/a.ts");
            });
        }
        retain("s2", current.toArray(Symbol[]::new));
        retain("s1", former.toArray(Symbol[]::new));

        SnapshotComparison comparison = assertTimeoutPreemptively(Duration.ofSeconds(20), () -> compare());

        assertEquals(List.of(0, 0, 5_461, 5_461), List.of(comparison.added().count(), comparison.removed().count(),
                comparison.moved().count(), comparison.signatureChanged().count()));
    }

    /** Two candidates for one former symbol: choosing one would be a guess. */
    @Test
    void aSymbolWithTwoCandidatesIsRemovedAndBothAreAdded() throws IOException {
        retain("s2", type("Service", "src/a.ts"), type("Service", "src/b.ts"),
                method("run", "(a: A): void", "src/c.ts"), method("run", "(b: B): void", "src/c.ts"));
        retain("s1", type("Service", "src/service.ts"), method("run", "(): void", "src/c.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(4, comparison.added().count());
        assertEquals(2, comparison.removed().count());
        assertEquals(List.of(NONE, NONE), List.of(comparison.moved(), comparison.signatureChanged()));
    }

    @Test
    void twoFormerSymbolsForOneCurrentAreRemovedAndNotMoved() throws IOException {
        retain("s2", type("Service", "src/c.ts"));
        retain("s1", type("Service", "src/a.ts"), type("Service", "src/b.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(List.of(1, 2), List.of(comparison.added().count(), comparison.removed().count()));
        assertEquals(NONE, comparison.moved());
    }

    /** An unchanged symbol of the same name also counts: the new file is a second declaration, not a move. */
    @Test
    void aSecondDeclarationNextToAnUnchangedOneIsAdded() throws IOException {
        retain("s2", type("Service", "src/a.ts"), type("Service", "src/b.ts"));
        retain("s1", type("Service", "src/a.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(one(SymbolKind.CLASS, "Service", null, "src/b.ts", null), comparison.added());
        assertEquals(NONE, comparison.moved());
    }

    @Test
    void aSymbolThatChangedItsFileAndItsSignatureIsRemovedThenAdded() throws IOException {
        retain("s2", method("run", "(a: A): void", "src/b.ts"));
        retain("s1", method("run", "(): void", "src/a.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(one(SymbolKind.METHOD, "run", "(a: A): void", "src/b.ts", null), comparison.added());
        assertEquals(one(SymbolKind.METHOD, "run", "(): void", "src/a.ts", null), comparison.removed());
    }

    /** The move wins, as it is tried first; the other former symbol cannot use the same current one. */
    @Test
    void aCurrentSymbolIsPairedOnce() throws IOException {
        retain("s2", method("run", "(a: A): void", "src/b.ts"));
        retain("s1", method("run", "(a: A): void", "src/a.ts"), method("run", "(): void", "src/b.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(one(SymbolKind.METHOD, "run", "(a: A): void", "src/b.ts", new Previous.File("src/a.ts")),
                comparison.moved());
        assertEquals(one(SymbolKind.METHOD, "run", "(): void", "src/b.ts", null), comparison.removed());
        assertEquals(List.of(NONE, NONE), List.of(comparison.added(), comparison.signatureChanged()));
    }

    @Test
    void aFileThatWasUnknownIsNotAMove() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1", type("Service", null));

        SnapshotComparison comparison = compare();

        assertEquals(NONE, comparison.moved());
        assertEquals(1, comparison.added().count());
        assertEquals(1, comparison.removed().count());
    }

    @Test
    void aFileThatBecomesUnknownIsNotAMove() throws IOException {
        retain("s2", type("Service", null));
        retain("s1", type("Service", "src/a.ts"));

        SnapshotComparison comparison = compare();

        assertEquals(NONE, comparison.moved());
        assertEquals(List.of(1, 1), List.of(comparison.added().count(), comparison.removed().count()));
    }

    /** The file still ties the two symbols together, and the report shows that the former signature is unknown. */
    @Test
    void aSignatureThatWasUnknownIsAChangeFromAnUnknownOne() throws IOException {
        retain("s2", method("run", "(): void", "src/a.ts"));
        retain("s1", method("run", null, "src/a.ts"));

        assertEquals(one(SymbolKind.METHOD, "run", "(): void", "src/a.ts", new Previous.Signature(null)),
                compare().signatureChanged());
    }

    @Test
    void pairedSymbolsAreInTheOrderOfTheirNames() throws IOException {
        List<String> names = List.of("a", "b", "c", "d", "e", "f", "g", "h");
        retain("s2", names.reversed().stream().flatMap(name -> List.of(type("moved." + name, "src/b.ts"),
                method("signed." + name, "(int)", "src/a.ts")).stream()).toArray(Symbol[]::new));
        retain("s1", names.stream().flatMap(name -> List.of(type("moved." + name, "src/a.ts"),
                method("signed." + name, "()", "src/a.ts")).stream()).toArray(Symbol[]::new));

        SnapshotComparison comparison = compare();

        assertEquals(names.stream().map(name -> "moved." + name).toList(), names(comparison.moved()));
        assertEquals(names.stream().map(name -> "signed." + name).toList(), names(comparison.signatureChanged()));
    }

    @Test
    void symbolsWithoutAQualifiedNameAreCountedAndInNoList() throws IOException {
        retain("s2", type("Service", "src/a.ts"), local("i", null), local("j", " "));
        retain("s1", type("Service", "src/a.ts"), local("k", null));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 2);
        assertEquals(3, comparison.uncomparableSymbolCount());
        assertTrue(comparison.limitations().contains("SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED"));
    }

    /** A dependency is described by its use, so a new call would look like a new symbol of the project. */
    @Test
    void externalSymbolsAreNeitherComparedNorCounted() throws IOException {
        retain("s2", type("Service", "src/a.ts"), external("java.time.Clock"), external(null));
        retain("s1", type("Service", "src/a.ts"));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 2);
        assertEquals(0, comparison.uncomparableSymbolCount());
        assertFalse(comparison.limitations().contains("INDEXER_DIFFERS"));
    }

    @Test
    void anotherIndexerOrAnotherVersionOfItIsDeclared() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1", symbol(SymbolKind.CLASS, "Service", null, "src/a.ts", 1,
                new Origin("scip-typescript", "SCIP", "0.3.0", "run-0", OriginType.OTHER), false));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 2);
        assertTrue(comparison.limitations().contains("INDEXER_DIFFERS"));
    }

    @Test
    void anotherIndexerOfTheSameVersionIsDeclared() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1", symbol(SymbolKind.CLASS, "Service", null, "src/a.ts", 1,
                new Origin("another-indexer", "SCIP", INDEXER.providerVersion(), "run-0", OriginType.OTHER), false));

        assertTrue(compare().limitations().contains("INDEXER_DIFFERS"));
    }

    @Test
    void anEmptySnapshotSaysNothingOfItsIndexer() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1");

        SnapshotComparison comparison = compare();

        assertEquals(1, comparison.added().count());
        assertFalse(comparison.limitations().contains("INDEXER_DIFFERS"));
    }

    @Test
    void theListsAreCutAndTheCountsAreNot() throws IOException {
        retain("s2", type("C", "src/a.ts"), type("A", "src/a.ts"), type("B", "src/a.ts"));
        retain("s1");

        SnapshotComparison cut = compare(Optional.empty(), 2);

        assertEquals(3, cut.added().count());
        assertEquals(List.of("A", "B"), cut.added().items().stream().map(SymbolDifference::qualifiedName).toList());
        assertTrue(cut.truncated());
        assertFalse(compare(Optional.empty(), 3).truncated());
    }

    /** Each list alone is cut, so that none of them can be forgotten. */
    @Test
    void anyCutListIsDeclared() throws IOException {
        Symbol[] two = {method("a", "()", "src/a.ts"), method("b", "()", "src/a.ts")};
        assertCut(two, new Symbol[0], SnapshotComparison::added);
        assertCut(new Symbol[0], two, SnapshotComparison::removed);
        assertCut(two, new Symbol[]{method("a", "()", "src/b.ts"), method("b", "()", "src/b.ts")},
                SnapshotComparison::moved);
        assertCut(two, new Symbol[]{method("a", "(int)", "src/a.ts"), method("b", "(int)", "src/a.ts")},
                SnapshotComparison::signatureChanged);
    }

    private void assertCut(Symbol[] current, Symbol[] former, Function<SnapshotComparison, SymbolDifferences> list)
            throws IOException {
        snapshots.clear();
        retain("s2", current);
        retain("s1", former);

        SnapshotComparison cut = compare(Optional.empty(), 1);

        assertEquals(List.of(2, 1), List.of(list.apply(cut).count(), list.apply(cut).items().size()));
        assertTrue(cut.truncated());
        assertFalse(compare(Optional.empty(), 2).truncated());
    }

    @Test
    void theLimitIsBounded() throws IOException {
        retain("s2");
        retain("s1");
        for (int limit : new int[]{0, 1_001}) {
            assertEquals("limit must be between 1 and 1000", assertThrows(IllegalArgumentException.class,
                    () -> compare(Optional.empty(), limit)).getMessage());
        }
        assertEquals("s1", compare(Optional.empty(), 1_000).from().snapshotId());
        reads.clear();
        assertThrows(IllegalArgumentException.class, () -> compare(Optional.empty(), 0));
        assertEquals(List.of(), reads);
    }

    @Test
    void theChangedFilesComeFromTheTwoFingerprints() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1", type("Service", "src/a.ts"));
        fingerprints.put("s1", tree("src/a.ts", "class Service { run() { return 1; } }", "src/old.ts", ""));
        fingerprints.put("s2", tree("src/a.ts", "class Service { run() { return 2; } }", "src/new.ts", ""));

        SnapshotComparison comparison = compare();

        assertNoDifference(comparison, 2);
        assertEquals(new Compared(new Paths(1, List.of("src/new.ts")), new Paths(1, List.of("src/a.ts")),
                new Paths(1, List.of("src/old.ts"))), comparison.files());
        assertEquals(List.of("SYMBOL_BODIES_NOT_COMPARED", "RELATIONSHIPS_NOT_COMPARED"), comparison.limitations());
    }

    @Test
    void theFilesAreCutLikeTheSymbols() throws IOException {
        retain("s2");
        retain("s1");
        fingerprints.put("s1", tree());
        fingerprints.put("s2", tree("src/a.ts", "a", "src/b.ts", "b"));

        SnapshotComparison comparison = compare(Optional.empty(), 1);

        assertEquals(new Compared(new Paths(2, List.of("src/a.ts")), new Paths(0, List.of()),
                new Paths(0, List.of())), comparison.files());
        assertTrue(comparison.truncated());
    }

    @Test
    void theModifiedAndTheRemovedFilesAreCutToo() throws IOException {
        retain("s2");
        retain("s1");
        fingerprints.put("s1", tree("src/a.ts", "a", "src/b.ts", "b"));
        fingerprints.put("s2", tree("src/a.ts", "changed", "src/b.ts", "changed"));
        Paths none = new Paths(0, List.of());

        SnapshotComparison modified = compare(Optional.empty(), 1);
        fingerprints.put("s2", tree());
        SnapshotComparison removed = compare(Optional.empty(), 1);

        assertEquals(new Compared(none, new Paths(2, List.of("src/a.ts")), none), modified.files());
        assertEquals(new Compared(none, none, new Paths(2, List.of("src/a.ts"))), removed.files());
        assertTrue(modified.truncated());
        assertTrue(removed.truncated());
        assertFalse(compare(Optional.empty(), 2).truncated());
    }

    @Test
    void aMissingFingerprintMakesTheFilesUnavailableNotEmpty() throws IOException {
        retain("s2", type("Service", "src/a.ts"));
        retain("s1", type("Service", "src/a.ts"));

        assertUnavailable(Reason.BOTH_FINGERPRINTS_MISSING);
        fingerprints.put("s2", tree());
        assertUnavailable(Reason.FROM_FINGERPRINT_MISSING);
        fingerprints.clear();
        fingerprints.put("s1", tree());
        assertUnavailable(Reason.TO_FINGERPRINT_MISSING);
        fingerprintFailure = new IOException("damaged fingerprint");
        assertUnavailable(Reason.FINGERPRINT_UNREADABLE);
    }

    @Test
    void anInterruptedReadOfTheFingerprintsIsAFailure() {
        retain("s2");
        retain("s1");
        fingerprintFailure = new IOException("interrupted");
        Thread.currentThread().interrupt();
        try {
            assertEquals("interrupted", assertThrows(IOException.class, this::compare).getMessage());
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void theRequestedSnapshotIsComparedAndTheHistoricalOneIsReadFirst() throws IOException {
        retain("s3", type("C", "src/a.ts"));
        retain("s2", type("B", "src/a.ts"));
        retain("s1", type("A", "src/a.ts"));

        assertEquals("s2", compare().from().snapshotId(), "the most recent historical one by default");
        reads.clear();
        SnapshotComparison comparison = compare(Optional.of("s1"), 100);

        assertEquals("s1", comparison.from().snapshotId());
        assertEquals("A", comparison.removed().items().getFirst().qualifiedName());
        assertEquals(List.of("retained s1", "active"), reads);
    }

    @Test
    void anUnknownSnapshotIsRefusedWithTheRetainedOnes() {
        retain("s3");
        retain("s2");

        assertRefused(Optional.of("s1"), "snapshot \"s1\" is not retained; retained snapshots: s3 (active); s2");
        assertRefused(Optional.of("s3"), "snapshot \"s3\" is the active one; retained snapshots: s3 (active); s2");
        assertEquals(List.of(), reads);
    }

    @Test
    void aProjectIndexedOnceHasNothingToCompare() {
        retain("s1");

        assertRefused(Optional.empty(), "no earlier snapshot is retained; retained snapshots: s1 (active)");
    }

    @Test
    void aProjectNeverIndexedIsRefused() {
        assertRefused(Optional.empty(), "the project has no active snapshot; no snapshot is retained");
    }

    @Test
    void aSnapshotDeletedSinceItWasListedIsRefusedWithWhatIsLeft() {
        retain("s3");
        retain("s2");
        retain("s1");
        beforeRead = () -> snapshots.remove("s1");

        assertRefused(Optional.of("s1"), "snapshot \"s1\" is no longer retained; retained snapshots: s3 (active); s2");
    }

    @Test
    void aSnapshotActivatedSinceItWasListedIsRefused() {
        retain("s2");
        retain("s1");
        beforeRead = () -> {
            CodeKnowledgeSnapshot former = snapshots.remove("s2");
            snapshots.put("s2", former);
        };

        assertRefused(Optional.of("s1"), "snapshot \"s1\" is the active one; retained snapshots: s1 (active); s2");
    }

    /** The report names the snapshot that was really compared; its date was not listed. */
    @Test
    void aSnapshotPublishedSinceTheListIsTheOneCompared() throws IOException {
        retain("s2", type("B", "src/a.ts"));
        retain("s1", type("A", "src/a.ts"));
        beforeRead = () -> {
            Map<String, CodeKnowledgeSnapshot> listed = new LinkedHashMap<>(snapshots);
            snapshots.clear();
            retain("s3", type("C", "src/a.ts"));
            snapshots.putAll(listed);
        };

        SnapshotComparison comparison = compare();

        assertEquals("s1", comparison.from().snapshotId());
        assertEquals(new RetainedSnapshot("s3", Optional.empty(), true), comparison.to());
        assertEquals(List.of("C"), names(comparison.added()));
    }

    /** One identifier that looks like a path is masked; the reason and the others stay readable. */
    @Test
    void anIdentifierThatLooksLikeAPathIsMasked() {
        retain("s3");
        retain("/home/someone/index.scip");

        assertRefused(Optional.of("s1"), "snapshot \"s1\" is not retained; retained snapshots: s3 (active); "
                + "internal diagnostic redacted");
    }

    private void assertRefused(Optional<String> from, String message) {
        assertEquals(message, assertThrows(UsageException.class, () -> compare(from, 100)).getMessage());
    }

    private void assertUnavailable(Reason reason) throws IOException {
        SnapshotComparison comparison = compare();
        assertEquals(new Unavailable(reason), comparison.files());
        assertTrue(comparison.limitations().contains("FILE_FINGERPRINT_UNAVAILABLE"));
        assertNoDifference(comparison, 2);
    }

    /** No difference among symbols that were compared: a comparison of nothing would show none either. */
    private static void assertNoDifference(SnapshotComparison comparison, int comparedSymbols) {
        assertEquals(List.of(NONE, NONE, NONE, NONE), List.of(comparison.added(), comparison.removed(),
                comparison.moved(), comparison.signatureChanged()));
        assertEquals(comparedSymbols, comparison.comparedSymbolCount());
        assertTrue(comparison.limitations().containsAll(
                List.of("SYMBOL_BODIES_NOT_COMPARED", "RELATIONSHIPS_NOT_COMPARED")));
    }

    private SnapshotComparison compare() throws IOException {
        return compare(Optional.empty(), 100);
    }

    private SnapshotComparison compare(Optional<String> from, int limit) throws IOException {
        return new SnapshotComparisonService(registry(), store(), fingerprintStore(), new ProjectFingerprintService())
                .compare("demo", from, limit);
    }

    /** The first call retains the active snapshot, the next ones the historical ones. */
    private void retain(String snapshotId, Symbol... symbols) {
        snapshots.put(snapshotId,
                new CodeKnowledgeSnapshot(project.id(), snapshotId, List.of(symbols), List.of(), List.of()));
    }

    private Symbol method(String qualifiedName, String signature, String file) {
        return symbol(SymbolKind.METHOD, qualifiedName, signature, file, 1, INDEXER, false);
    }

    private Symbol type(String qualifiedName, String file) {
        return symbol(SymbolKind.CLASS, qualifiedName, null, file, 1, INDEXER, false);
    }

    private Symbol atLine(int line, String qualifiedName, String signature) {
        return symbol(SymbolKind.METHOD, qualifiedName, signature, "src/a.ts", line, INDEXER, false);
    }

    private Symbol named(String qualifiedName, String name) {
        Symbol symbol = method(qualifiedName, "(): void", "src/a.ts");
        return new Symbol(symbol.id(), symbol.symbolKey(), symbol.identityQuality(), symbol.projectId(), null,
                symbol.fileId(), null, symbol.kind(), name, qualifiedName, symbol.signature(), symbol.language(),
                symbol.location(), symbol.resolutionStatus(), symbol.origin(), false, false, Set.of());
    }

    /** 2^{@code pairs} distinct names of one hash code. */
    private static List<String> collidingNames(int pairs) {
        List<String> names = List.of("");
        for (int pair = 0; pair < pairs; pair++) {
            names = names.stream().flatMap(name -> Stream.of(name + "Aa", name + "BB")).toList();
        }
        return names;
    }

    private static List<String> names(SymbolDifferences differences) {
        return differences.items().stream().map(SymbolDifference::qualifiedName).toList();
    }

    private Symbol external(String qualifiedName) {
        return symbol(SymbolKind.CLASS, qualifiedName, null, null, 0,
                new Origin("other-indexer", null, null, null, OriginType.OTHER), true);
    }

    private Symbol local(String name, String qualifiedName) {
        Symbol named = symbol(SymbolKind.VARIABLE, name, null, "src/a.ts", 3, INDEXER, false);
        return new Symbol(named.id(), named.symbolKey(), named.identityQuality(), named.projectId(), null,
                named.fileId(), null, named.kind(), name, qualifiedName, null, named.language(), named.location(),
                named.resolutionStatus(), named.origin(), false, false, Set.of());
    }

    /** Every symbol has its own identifier, so nothing here can pass by comparing identifiers. */
    private Symbol symbol(SymbolKind kind, String qualifiedName, String signature, String file, int line,
                          Origin origin, boolean external) {
        String id = "symbol-" + nextId++;
        SymbolLocation location = line == 0 || file == null ? null
                : new SymbolLocation(file, line, 1, line, 10, PositionEncoding.UTF16_CODE_UNITS);
        String name = qualifiedName == null ? "unnamed" : qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
        return new Symbol(id, id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, project.id().toString(), null, file, null,
                kind, name, qualifiedName, signature, "typescript", location, ResolutionStatus.RESOLVED, origin,
                external, false, Set.of());
    }

    private static SymbolDifferences one(SymbolKind kind, String qualifiedName, String signature, String file,
                                         Previous previous) {
        return new SymbolDifferences(1,
                List.of(new SymbolDifference(kind, qualifiedName, signature, file, previous)));
    }

    /** The fingerprint of a tree of files, given as path then content. */
    private ProjectFingerprint tree(String... pathsAndContents) throws IOException {
        Path tree = Files.createTempDirectory(root, "tree");
        Files.createDirectories(tree.resolve("src"));
        for (int index = 0; index < pathsAndContents.length; index += 2) {
            Files.writeString(tree.resolve(pathsAndContents[index]), pathsAndContents[index + 1]);
        }
        ProjectFingerprint fingerprint = new ProjectFingerprintService().capture(tree);
        List<String> expected = IntStream.range(0, pathsAndContents.length / 2)
                .mapToObj(index -> pathsAndContents[2 * index]).toList();
        assertEquals(expected, fingerprint.files().stream().map(FileFingerprint::relativePath).toList());
        return fingerprint;
    }

    private static RegisteredProject projectAt(Path path) {
        return new RegisteredProject(UUID.randomUUID(), path, "demo", Optional.empty(), NOW, NOW);
    }

    private ProjectRegistry registry() {
        return port(ProjectRegistry.class, Map.of("listProjects", arguments -> List.of(project)));
    }

    private CodeKnowledgeSnapshotStore store() {
        return port(CodeKnowledgeSnapshotStore.class, Map.of(
                "retainedSnapshots", arguments -> snapshots.keySet().stream()
                        .map(id -> new RetainedSnapshot(id, Optional.of(NOW), id.equals(activeId()))).toList(),
                "readRetained", arguments -> {
                    beforeRead.run();
                    reads.add("retained " + arguments[1]);
                    @SuppressWarnings("unchecked")
                    Function<CodeKnowledgeSnapshot, Object> reader = (Function<CodeKnowledgeSnapshot, Object>) arguments[2];
                    return Optional.ofNullable(snapshots.get(arguments[1])).map(reader);
                },
                "loadActiveKnowledge", arguments -> {
                    reads.add("active");
                    return snapshots.values().stream().findFirst();
                }));
    }

    private String activeId() {
        return snapshots.keySet().iterator().next();
    }

    private ProjectFingerprintSnapshotStore fingerprintStore() {
        return port(ProjectFingerprintSnapshotStore.class, Map.of("load", arguments -> {
            if (fingerprintFailure != null) throw fingerprintFailure;
            return Optional.ofNullable(fingerprints.get(arguments[1]))
                    .map(fingerprint -> new ProjectFingerprintSnapshot(project.id(), (String) arguments[1], fingerprint));
        }));
    }

    @FunctionalInterface
    private interface Answer {
        Object to(Object[] arguments) throws IOException;
    }

    /** A port that answers the named methods; any other call, a write above all, fails the test. */
    private static <T> T port(Class<T> type, Map<String, Answer> answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, arguments) -> {
                    Answer answer = answers.get(method.getName());
                    if (answer == null) {
                        throw new AssertionError("unexpected call: " + method.getName() + Arrays.toString(arguments));
                    }
                    return answer.to(arguments);
                }));
    }
}
