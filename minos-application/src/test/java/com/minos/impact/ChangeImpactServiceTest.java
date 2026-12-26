package com.minos.impact;

import com.minos.diagnostics.UsageException;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Evidence;
import com.minos.domain.EvidenceType;
import com.minos.domain.InformationNature;
import com.minos.domain.OccurrenceRole;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.ResolvedSymbolReference;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.domain.SymbolOccurrence;
import com.minos.impact.ChangeImpactReport.RelatedTest;
import com.minos.impact.ChangeImpactReport.Source;
import com.minos.impact.ChangedFilesSource.ChangedFiles;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.SnapshotDescriptor;
import com.minos.store.SnapshotReadView;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The impact of a set of files, over read ports only: what its roots are, what it reports and what cuts it. */
class ChangeImpactServiceTest {

    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000909");
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);
    private static final String GRANULARITY = "ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED";
    private static final Instant NOW = Instant.parse("2026-12-26T08:00:00Z");

    private final List<Symbol> symbols = new ArrayList<>();
    private final List<SymbolOccurrence> occurrences = new ArrayList<>();
    private final List<Relationship> relationships = new ArrayList<>();
    /** The comparison with the index must not run when the files are given. */
    private ChangedFilesSource changedFiles = (project, snapshotId) -> {
        throw new AssertionError("the tree must not be compared");
    };

    @Test
    void theSymbolsOfAChangedFileAreTheRootsAndNeverImpacted() throws IOException {
        Symbol service = symbol("GreetingService", "src/greeting.ts");
        Symbol greet = symbol("greet", "src/greeting.ts");
        Symbol app = symbol("App", "src/app.ts");
        Symbol main = symbol("Main", "src/main.ts");
        Symbol test = symbol("GreetingTest", "src/greeting.test.ts");
        calls(greet, service);
        calls(service, greet);
        calls(app, service);
        calls(main, app);
        relatedTest(test, service, 0.8);

        ChangeImpactReport report = analyze("src/greeting.ts");

        assertEquals(Source.FILES_GIVEN, report.source());
        assertEquals(PROJECT_ID, report.projectId());
        assertEquals("snapshot-1", report.snapshotId());
        assertEquals(List.of("src/greeting.ts"), report.changedFiles());
        assertEquals(List.of(), report.filesWithoutSymbols());
        assertEquals(2, report.rootSymbolCount());
        assertEquals(List.of("App", "GreetingTest", "Main"), sortedIds(report));
        assertEquals(List.of("GreetingTest"), testIds(report));
        assertEquals(RelationshipKind.RELATED_TEST, report.relatedTests().getFirst().relationship().kind());
        assertFalse(report.relatedTests().getFirst().relationship().evidence().isEmpty(), "a related test keeps its proof");
        assertFalse(report.truncated());
        assertEquals(ImpactLevel.DIRECT, impacted(report, "App").level());
        assertEquals(2, impacted(report, "Main").depth());
    }

    /** A test of an impacted symbol only is not a test of the changed code: it is impacted, not related. */
    @Test
    void theTestsOfTheImpactedSymbolsAreNotRelatedTests() throws IOException {
        Symbol changed = symbol("Changed", "src/changed.ts");
        Symbol app = symbol("App", "src/app.ts");
        Symbol appTest = symbol("AppTest", "src/app.test.ts");
        calls(app, changed);
        relatedTest(appTest, app, 0.9);

        ChangeImpactReport report = analyze("src/changed.ts");

        assertEquals(List.of("App", "AppTest"), sortedIds(report));
        assertEquals(List.of(), report.relatedTests());
    }

    @Test
    void aTestOfTwoChangedFilesIsNamedOnceWithItsStrongestProof() throws IOException {
        Symbol first = symbol("First", "src/first.ts");
        Symbol second = symbol("Second", "src/second.ts");
        Symbol shared = symbol("SharedTest", "src/shared.test.ts");
        Symbol weak = symbol("AWeakTest", "src/weak.test.ts");
        relatedTest(shared, first, 0.6);
        relatedTest(shared, second, 0.9);
        relatedTest(weak, first, 0.5);

        ChangeImpactReport report = analyze("src/second.ts", "src/first.ts", "src/first.ts");

        assertEquals(List.of("src/first.ts", "src/second.ts"), report.changedFiles(), "in path order, without duplicate");
        assertEquals(List.of("SharedTest", "AWeakTest"), testIds(report), "the best proven test first");
        assertEquals(0.9, report.relatedTests().getFirst().relationship().confidence());
    }

    /** A changed test is a root, hence not impacted, but it still is a test to run. */
    @Test
    void aChangedTestStaysARelatedTest() throws IOException {
        Symbol production = symbol("Production", "src/production.ts");
        Symbol test = symbol("ProductionTest", "src/production.test.ts");
        relatedTest(test, production, 0.9);

        ChangeImpactReport report = analyze("src/production.ts", "src/production.test.ts");

        assertEquals(List.of(), report.impacted());
        assertEquals(List.of("ProductionTest"), testIds(report));
    }

    @Test
    void aFileUnknownToTheSnapshotIsListedAndTheOthersAreAnalyzed() throws IOException {
        Symbol service = symbol("Service", "src/service.ts");
        calls(symbol("App", "src/app.ts"), service);

        ChangeImpactReport report = analyze("src/new.ts", "src/service.ts");

        assertEquals(List.of("src/new.ts", "src/service.ts"), report.changedFiles());
        assertEquals(List.of("src/new.ts"), report.filesWithoutSymbols());
        assertEquals(1, report.rootSymbolCount());
        assertEquals(List.of("App"), sortedIds(report));
    }

    /** The identifiers are keys of the snapshot: another spelling, an escaping or an absolute path matches nothing. */
    @Test
    void anIdentifierOutsideTheRootMatchesNothing() throws IOException {
        symbol("Service", "src/service.ts");
        List<String> outside = List.of("../ailleurs/x.ts", "./src/service.ts", "/etc/passwd", "C:\\Users\\x.ts",
                "src\\service.ts");

        ChangeImpactReport report = analyze(outside.toArray(String[]::new));

        assertEquals(outside.stream().sorted().toList(), report.filesWithoutSymbols());
        assertEquals(0, report.rootSymbolCount());
        assertEquals(List.of(), report.impacted());
    }

    @Test
    void anExternalSymbolIsNoRootAndAGeneratedOneIs() throws IOException {
        symbols.add(symbolOf("External", "src/external.ts", true, false));
        symbols.add(symbolOf("Generated", "src/mixed.ts", false, true));
        symbols.add(symbolOf("Library", "src/mixed.ts", true, false));

        ChangeImpactReport report = analyze("src/external.ts", "src/mixed.ts");

        assertEquals(1, report.rootSymbolCount());
        assertEquals(List.of("src/external.ts"), report.filesWithoutSymbols());
    }

    @Test
    void everyAnswerKeepsTheLimitationsOfTheImpactAndDeclaresItsGranularity() throws IOException {
        Symbol changed = symbol("Changed", "src/changed.ts");
        symbol("Untouched", "src/changed.ts");
        symbol("AlsoUntouched", "src/changed.ts");
        reference(changed);

        ChangeImpactReport report = analyze("src/changed.ts");

        assertEquals(3, report.rootSymbolCount());
        assertTrue(report.limitations().containsAll(
                List.of("DYNAMIC_DISPATCH_NOT_PROVEN", "OCCURRENCE_REFERENCES_NOT_PROJECTED", GRANULARITY)),
                report.limitations().toString());
        assertTrue(analyze("src/unknown.ts").limitations().contains(GRANULARITY));
        assertFalse(report.truncated(), "a limitation is not a cut");
    }

    @Test
    void fiveHundredFilesAreAcceptedAndOneMoreIsAUsageError() throws IOException {
        List<String> files = IntStream.range(0, 501).mapToObj("src/f%03d.ts"::formatted).toList();

        assertEquals(500, analyze(files.subList(0, 500).toArray(String[]::new)).changedFiles().size());
        UsageException refused = assertThrows(UsageException.class, () -> ChangeImpactRequest.ofFiles(files, 4, 200));
        assertEquals("at most 500 files can be analyzed at once", refused.getMessage());
    }

    @Test
    void anUnusableListOrBoundIsAUsageError() {
        for (List<String> files : List.of(List.<String>of(), List.of(" "), Collections.<String>singletonList(null))) {
            assertThrows(UsageException.class, () -> ChangeImpactRequest.ofFiles(files, 4, 200), files.toString());
        }
        List<String> files = List.of("src/a.ts");
        assertThrows(UsageException.class, () -> ChangeImpactRequest.ofFiles(files, 0, 200));
        assertThrows(UsageException.class, () -> ChangeImpactRequest.ofFiles(files, 33, 200));
        assertThrows(UsageException.class, () -> ChangeImpactRequest.changedSinceIndex(4, 0));
        assertThrows(UsageException.class, () -> ChangeImpactRequest.changedSinceIndex(4, 10_001));
    }

    @Test
    void oneThousandRootsAreNotACut() throws IOException {
        addSymbols(600, "src/a.ts");
        addSymbols(400, "src/b.ts");

        ChangeImpactReport report = analyze("src/a.ts", "src/b.ts");

        assertEquals(1_000, report.rootSymbolCount());
        assertFalse(report.truncated());
        assertFalse(report.limitations().contains("MAX_ROOT_SYMBOLS_REACHED"));
    }

    @Test
    void theRootsBeyondTheBoundAreCutAndDeclared() throws IOException {
        addSymbols(600, "src/a.ts");
        addSymbols(401, "src/b.ts");
        addSymbols(1, "src/c.ts");

        ChangeImpactReport report = analyze("src/a.ts", "src/b.ts", "src/c.ts", "src/unknown.ts");

        assertEquals(1_000, report.rootSymbolCount());
        assertTrue(report.truncated());
        assertTrue(report.limitations().contains("MAX_ROOT_SYMBOLS_REACHED"));
        assertEquals(List.of("src/unknown.ts"), report.filesWithoutSymbols(),
                "a file reached after the bound still has symbols");
    }

    @Test
    void theImpactedSymbolsAndTheRelatedTestsAreCutAtTheLimit() throws IOException {
        Symbol changed = symbol("Changed", "src/changed.ts");
        for (int index = 0; index < 3; index++) {
            relatedTest(symbol("Test" + index, "src/test" + index + ".ts"), changed, 0.9);
        }

        ChangeImpactReport cut = service().analyzeChangeImpact("demo",
                ChangeImpactRequest.ofFiles(List.of("src/changed.ts"), 4, 2));
        ChangeImpactReport whole = service().analyzeChangeImpact("demo",
                ChangeImpactRequest.ofFiles(List.of("src/changed.ts"), 4, 3));

        assertEquals(2, cut.impacted().size());
        assertEquals(List.of("Test0", "Test1"), testIds(cut));
        assertTrue(cut.truncated());
        assertTrue(cut.limitations().containsAll(List.of("MAX_RESULTS_REACHED", "MAX_RELATED_TESTS_REACHED")));
        assertEquals(3, whole.impacted().size());
        assertEquals(3, whole.relatedTests().size());
        assertFalse(whole.truncated());
    }

    @Test
    void anImpactBeyondTheDepthIsDeclaredAsACut() throws IOException {
        Symbol changed = symbol("Changed", "src/changed.ts");
        Symbol direct = symbol("Direct", "src/direct.ts");
        calls(direct, changed);
        calls(symbol("Indirect", "src/indirect.ts"), direct);

        ChangeImpactReport report = service().analyzeChangeImpact("demo",
                ChangeImpactRequest.ofFiles(List.of("src/changed.ts"), 1, 200));

        assertEquals(List.of("Direct"), sortedIds(report));
        assertTrue(report.truncated());
        assertTrue(report.limitations().contains("MAX_DEPTH_REACHED"));
    }

    @Test
    void withoutAListTheFilesChangedSinceTheIndexAreAnalyzed() throws IOException {
        calls(symbol("App", "src/app.ts"), symbol("Changed", "src/changed.ts"));
        changedFiles = (project, snapshotId) -> {
            assertEquals(PROJECT_ID, project.id());
            assertEquals("snapshot-1", snapshotId, "the changes are those of the snapshot that is read");
            return new ChangedFiles(List.of("src/changed.ts", "src/removed.ts"), List.of("src/added.ts"), true,
                    List.of("READ_A_MOMENT_AGO"));
        };

        ChangeImpactReport report = sinceIndex();

        assertEquals(Source.CHANGED_SINCE_INDEX, report.source());
        assertEquals(List.of("src/added.ts", "src/changed.ts", "src/removed.ts"), report.changedFiles());
        assertEquals(List.of("src/added.ts", "src/removed.ts"), report.filesWithoutSymbols());
        assertEquals(1, report.rootSymbolCount());
        assertEquals(List.of("App"), sortedIds(report));
        assertTrue(report.limitations().containsAll(List.of(GRANULARITY, "READ_A_MOMENT_AGO")));
        assertFalse(report.truncated());
    }

    @Test
    void anUnchangedTreeHasNoRoot() throws IOException {
        symbol("Service", "src/service.ts");
        changedFiles = (project, snapshotId) -> new ChangedFiles(List.of(), List.of(), true, List.of());

        ChangeImpactReport report = sinceIndex();

        assertEquals(List.of(), report.changedFiles());
        assertEquals(0, report.rootSymbolCount());
        assertEquals(List.of(), report.impacted());
        assertFalse(report.truncated());
    }

    /** Beyond the bound the added files go first: they have no symbol to analyze. */
    @Test
    void theChangesBeyondTheBoundAreCutAndDeclared() throws IOException {
        List<String> indexed = IntStream.range(0, 300).mapToObj("src/z%03d.ts"::formatted).toList();
        List<String> added = IntStream.range(0, 201).mapToObj("src/a%03d.ts"::formatted).toList();
        changedFiles = (project, snapshotId) -> new ChangedFiles(indexed, added, true, List.of());
        ChangeImpactReport cut = sinceIndex();
        changedFiles = (project, snapshotId) -> new ChangedFiles(indexed, added.subList(0, 200), true, List.of());
        ChangeImpactReport whole = sinceIndex();
        changedFiles = (project, snapshotId) -> new ChangedFiles(indexed, List.of(), false, List.of());
        ChangeImpactReport incomplete = sinceIndex();

        assertEquals(500, cut.changedFiles().size());
        assertTrue(cut.changedFiles().containsAll(indexed));
        assertTrue(cut.truncated());
        assertTrue(cut.limitations().contains("MAX_CHANGED_FILES_REACHED"));
        assertEquals(cut.changedFiles(), whole.changedFiles());
        assertFalse(whole.truncated());
        assertTrue(incomplete.truncated());
    }

    /** One root: the traversal over a set of roots gives what the analysis of a symbol gives. */
    @Test
    void oneRootGivesTheImpactOfThatSymbol() throws IOException {
        Symbol changed = symbol("Changed", "src/changed.ts");
        Symbol direct = symbol("Direct", "src/direct.ts");
        calls(direct, changed);
        calls(symbol("Indirect", "src/indirect.ts"), direct);
        relatedTest(symbol("ChangedTest", "src/changed.test.ts"), changed, 0.7);

        ImpactAnalysisReport expected = new ImpactAnalysisService().analyze(view(), ImpactAnalysisRequest.defaults("Changed"));

        assertEquals(expected.impacts(), analyze("src/changed.ts").impacted());
    }

    @Test
    void aProjectWithoutAnActiveSnapshotFailsAsTheImpactOfASymbolDoes() {
        ChangeImpactService service = new ChangeImpactService(
                port(ProjectRegistry.class, "listProjects", List.of(project())),
                port(CodeKnowledgeSnapshotStore.class, "loadActiveReadView", Optional.empty()), changedFiles);

        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> service.analyzeChangeImpact(
                "demo", ChangeImpactRequest.ofFiles(List.of("src/a.ts"), 4, 200)));
        assertEquals("project has no active code knowledge snapshot: " + PROJECT_ID, failure.getMessage());
    }

    private ChangeImpactReport sinceIndex() throws IOException {
        return service().analyzeChangeImpact("demo", ChangeImpactRequest.changedSinceIndex(4, 200));
    }

    private ChangeImpactReport analyze(String... files) throws IOException {
        return service().analyzeChangeImpact("demo", ChangeImpactRequest.ofFiles(List.of(files), 4, 200));
    }

    private ChangeImpactService service() {
        return new ChangeImpactService(
                port(ProjectRegistry.class, "listProjects", List.of(project())),
                port(CodeKnowledgeSnapshotStore.class, "loadActiveReadView", Optional.of(view())), changedFiles);
    }

    private SnapshotReadView view() {
        return SnapshotReadView.indexed(
                new SnapshotDescriptor(3, "snapshot-1", "snapshot-1.bin", "0".repeat(64),
                        symbols.size(), occurrences.size(), relationships.size()),
                new CodeKnowledgeSnapshot(PROJECT_ID, "snapshot-1", symbols, occurrences, relationships));
    }

    private static RegisteredProject project() {
        return new RegisteredProject(PROJECT_ID, Path.of("demo").toAbsolutePath(), "demo", Optional.empty(), NOW, NOW);
    }

    private static List<String> sortedIds(ChangeImpactReport report) {
        return report.impacted().stream().map(impact -> impact.symbol().id()).sorted().toList();
    }

    private static List<String> testIds(ChangeImpactReport report) {
        return report.relatedTests().stream().map(RelatedTest::symbol).map(Symbol::id).toList();
    }

    private static ImpactedSymbol impacted(ChangeImpactReport report, String symbolId) {
        return report.impacted().stream().filter(impact -> impact.symbol().id().equals(symbolId)).findFirst().orElseThrow();
    }

    private void addSymbols(int count, String fileId) {
        for (int index = 0; index < count; index++) symbol(fileId + "#%04d".formatted(index), fileId);
    }

    private Symbol symbol(String id, String fileId) {
        Symbol symbol = symbolOf(id, fileId, false, false);
        symbols.add(symbol);
        return symbol;
    }

    private static Symbol symbolOf(String id, String fileId, boolean external, boolean generated) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(), null, fileId,
                null, SymbolKind.CLASS, id, "demo." + id, null, "typescript", null, ResolutionStatus.RESOLVED, ORIGIN,
                external, generated, Set.of());
    }

    private void calls(Symbol source, Symbol target) {
        relationships.add(new Relationship(source.id() + "-calls-" + target.id(), PROJECT_ID.toString(), ref(source),
                ref(target), null, RelationshipKind.CALLS, null, ResolutionStatus.RESOLVED, InformationNature.FACTUAL,
                null, ORIGIN, List.of()));
    }

    private void relatedTest(Symbol test, Symbol production, double confidence) {
        relationships.add(new Relationship(test.id() + "-tests-" + production.id(), PROJECT_ID.toString(), ref(test),
                ref(production), null, RelationshipKind.RELATED_TEST, null, ResolutionStatus.HEURISTIC,
                InformationNature.HEURISTIC, confidence, ORIGIN, List.of(new Evidence(EvidenceType.NAMING_CONVENTION,
                        "same name", ref(test), ref(production), null, confidence))));
    }

    private void reference(Symbol target) {
        occurrences.add(new SymbolOccurrence("occurrence-" + target.id(), PROJECT_ID.toString(),
                new ResolvedSymbolReference(target.id()),
                new SymbolLocation("src/app.ts", 1, 0, 1, 5, PositionEncoding.UTF16_CODE_UNITS),
                Set.of(OccurrenceRole.REFERENCE), ResolutionStatus.RESOLVED, ORIGIN, Set.of()));
    }

    private static CodeEntityRef ref(Symbol symbol) {
        return new CodeEntityRef(CodeEntityType.SYMBOL, symbol.id());
    }

    /** A port that answers one method: any other call, a write for instance, fails the test. */
    private static <T> T port(Class<T> type, String method, Object answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, called, arguments) -> {
            if (called.getName().equals(method)) return answer;
            throw new AssertionError("unexpected call: " + type.getSimpleName() + "." + called.getName());
        }));
    }
}
