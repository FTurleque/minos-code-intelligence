package com.minos.application;

import com.minos.application.resolution.ProjectResolver;
import com.minos.context.IndexedSource;
import com.minos.context.LocalSourceReader;
import com.minos.context.SourceExcerpt;
import com.minos.diagnostics.UsageException;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.SnapshotDescriptor;
import com.minos.store.SnapshotReadView;
import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The range read of a file that the active snapshot knows. Every refusal of a file is the same text, and a file without
 * an indexed symbol is refused before anything is opened: the recorded reads prove it.
 */
class ProjectQueryServiceIndexedSourceTest {

    private static final Instant AT = Instant.parse("2026-12-26T08:00:00Z");
    private static final UUID PROJECT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final String REFUSAL = "no readable source of the active snapshot has this fileId";
    private static final String INDEXED = "src/greeting.ts";
    private static final String UNINDEXED_CONTENT = "DB_LOGIN=sentinel-not-indexed";
    private static final int ALL = Integer.MAX_VALUE;
    private static final int TOKENS = 4_000;

    @TempDir
    Path temp;

    private Path root;
    private final List<String> reads = new ArrayList<>();

    @BeforeEach
    void anIndexedProjectWithAFileThatIsNotIndexed() throws IOException {
        root = Files.createDirectories(temp.resolve("project"));
        Files.createDirectories(root.resolve("src"));
        Files.writeString(root.resolve(INDEXED), lines(1, 14) + "\n");
        Files.writeString(root.resolve(".env"), UNINDEXED_CONTENT);
        Files.writeString(temp.resolve("outside.txt"), UNINDEXED_CONTENT);
    }

    @Test
    void theRequestedLinesAreReturnedExactly() throws IOException {
        IndexedSource answer = service(INDEXED).readIndexedSource("demo", INDEXED, 3, 9, TOKENS);

        SourceExcerpt source = answer.source();
        assertEquals(lines(3, 9), source.content());
        assertEquals(INDEXED, source.fileId());
        assertEquals(3, source.startLine());
        assertEquals(9, source.endLine());
        assertEquals(14, source.totalFileLines());
        assertFalse(source.truncated());
        assertFalse(source.fullFile());
    }

    @Test
    void aRangeThatCoversTheFileReturnsEveryLine() throws IOException {
        SourceExcerpt source = service(INDEXED).readIndexedSource("demo", INDEXED, 1, ALL, TOKENS).source();

        assertEquals(lines(1, 14), source.content());
        assertEquals(1, source.startLine());
        assertEquals(14, source.endLine());
        assertTrue(source.fullFile());
        assertFalse(source.truncated());
    }

    @Test
    void contentBeyondTheBudgetIsCutAndTheLastReturnedLineIsStated() throws IOException {
        Files.writeString(root.resolve(INDEXED), lines(1, 500));

        SourceExcerpt source = service(INDEXED).readIndexedSource("demo", INDEXED, 1, ALL, 256).source();

        assertTrue(source.truncated());
        assertFalse(source.fullFile());
        assertTrue(source.estimatedTokens() <= 256, "tokens: " + source.estimatedTokens());
        assertTrue(lines(1, 500).startsWith(source.content()));
        assertEquals(source.content().split("\n", -1).length, source.endLine());
        assertEquals(500, source.totalFileLines());
    }

    /** The only line is the first and the last one: the lines alone do not tell that its end is missing. */
    @Test
    void aSingleLineIsTheFullFileOnlyWhenItIsNotCut() throws IOException {
        ProjectQueryService service = service(INDEXED);
        Files.writeString(root.resolve(INDEXED), "x".repeat(256 * 4 + 1));
        SourceExcerpt cut = service.readIndexedSource("demo", INDEXED, 1, ALL, 256).source();
        assertEquals(1, cut.startLine());
        assertEquals(1, cut.endLine());
        assertTrue(cut.truncated());
        assertFalse(cut.fullFile());

        Files.writeString(root.resolve(INDEXED), "x".repeat(256 * 4));
        SourceExcerpt whole = service.readIndexedSource("demo", INDEXED, 1, ALL, 256).source();
        assertEquals("x".repeat(256 * 4), whole.content());
        assertFalse(whole.truncated());
        assertTrue(whole.fullFile());
    }

    @Test
    void aRangeThatEndsBeforeItStartsIsRefusedWithoutReading() {
        UsageException refusal = assertThrows(UsageException.class,
                () -> service(INDEXED).readIndexedSource("demo", INDEXED, 9, 3, TOKENS));

        assertEquals("endLine must not be before startLine", refusal.getMessage());
        assertEquals(List.of(), reads);
    }

    @Test
    void aRangeThatStartsAfterTheLastLineIsRefused() throws IOException {
        ProjectQueryService service = service(INDEXED);

        assertEquals("line 14", service.readIndexedSource("demo", INDEXED, 14, ALL, TOKENS).source().content());
        assertEquals("startLine is after the last line of the file: 14", assertThrows(UsageException.class,
                () -> service.readIndexedSource("demo", INDEXED, 15, ALL, TOKENS)).getMessage());
    }

    @Test
    void anIndexedFileThatBecameEmptyIsAnEmptyContent() throws IOException {
        Files.writeString(root.resolve(INDEXED), "");
        ProjectQueryService service = service(INDEXED);

        SourceExcerpt source = service.readIndexedSource("demo", INDEXED, 1, ALL, TOKENS).source();

        assertEquals("", source.content());
        assertEquals(0, source.totalFileLines());
        assertTrue(source.fullFile());
        assertThrows(UsageException.class, () -> service.readIndexedSource("demo", INDEXED, 2, ALL, TOKENS));
    }

    @Test
    void theAnswerDeclaresTheDiskAndTheSnapshotEvenWhenTheFileChanged() throws IOException {
        ProjectQueryService service = service(INDEXED);
        IndexedSource unchanged = service.readIndexedSource("demo", INDEXED, 1, ALL, TOKENS);
        Files.writeString(root.resolve(INDEXED), "changed on the disk");
        IndexedSource changed = service.readIndexedSource("demo", INDEXED, 1, ALL, TOKENS);

        assertEquals("changed on the disk", changed.source().content());
        for (IndexedSource answer : List.of(unchanged, changed)) {
            assertEquals("snapshot-1", answer.snapshotId());
            assertEquals(List.of("SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE"), answer.limitations());
        }
    }

    @Test
    void aFileWithoutAnIndexedSymbolIsRefusedLikeAnAbsentOneAndNeverOpened() {
        ProjectQueryService service = service(INDEXED);

        assertRefused(service, ".env");
        assertRefused(service, "src/absent.ts");
        assertEquals(List.of(), reads);
    }

    @Test
    void anotherSpellingOfAFileIsRefusedAndNeverOpened() {
        ProjectQueryService service = service(INDEXED);

        for (String fileId : List.of("../outside.txt", temp.resolve("outside.txt").toString(),
                root.resolve(INDEXED).toString(), "/etc/hostname", "C:/Windows/win.ini", "C:.env",
                "./" + INDEXED, "src/../.env", "src/../" + INDEXED, "src//greeting.ts", "src\\greeting.ts",
                "SRC/greeting.ts", "src/GREETING.ts", INDEXED + "::$DATA", ".env::$DATA", INDEXED + ".",
                INDEXED + " ", INDEXED + "/", INDEXED + "\0", "file:" + INDEXED, "file:///etc/hostname")) {
            assertRefused(service, fileId);
        }
        assertEquals(List.of(), reads);
    }

    @Test
    void anIndexedFileIsReadOnce() throws IOException {
        service(INDEXED).readIndexedSource("demo", INDEXED, 1, ALL, TOKENS);

        assertEquals(List.of(INDEXED), reads);
    }

    @Test
    void anIndexedFileThatCannotBeReadGetsTheSameRefusal() throws IOException {
        ProjectQueryService service = service(INDEXED, "../outside.txt", "src");
        assertRefused(service, "../outside.txt");
        assertRefused(service, "src");
        Files.delete(root.resolve(INDEXED));
        assertRefused(service, INDEXED);

        ProjectQueryService denied = new ProjectQueryService(new ProjectResolver(registry()), store(INDEXED),
                (projectRoot, fileId) -> {
                    throw new AccessDeniedException(projectRoot.resolve(fileId).toString());
                });
        assertRefused(denied, INDEXED);
    }

    @Test
    void aProjectWithoutAnActiveSnapshotGetsTheSameRefusal() {
        ProjectQueryService service = new ProjectQueryService(
                new ProjectResolver(registry()), store(Optional.empty()), this::recordedRead);

        assertRefused(service, INDEXED);
        assertEquals(List.of(), reads);
    }

    @Test
    void anIndexedFileReplacedByALinkToAnOutsideFileIsRefused() throws IOException {
        Files.delete(root.resolve(INDEXED));
        TestSymbolicLinks.createOrSkip(root.resolve(INDEXED), temp.resolve("outside.txt"));

        assertRefused(service(INDEXED), INDEXED);
    }

    @Test
    void anIndexedFileReplacedByALinkToAnUnindexedFileOfTheProjectIsRefused() throws IOException {
        Files.delete(root.resolve(INDEXED));
        TestSymbolicLinks.createOrSkip(root.resolve(INDEXED), Path.of("..", ".env"));

        assertRefused(service(INDEXED), INDEXED);
    }

    @Test
    void anIndexedFileReachedThroughALinkedDirectoryOfTheProjectIsRefused() throws IOException {
        Path other = Files.createDirectories(root.resolve("private"));
        Files.writeString(other.resolve("greeting.ts"), UNINDEXED_CONTENT);
        Files.delete(root.resolve(INDEXED));
        Files.delete(root.resolve("src"));
        TestSymbolicLinks.createOrSkip(root.resolve("src"), other);

        assertRefused(service(INDEXED), INDEXED);
    }

    private static void assertRefused(ProjectQueryService service, String fileId) {
        UsageException refusal = assertThrows(UsageException.class,
                () -> service.readIndexedSource("demo", fileId, 1, ALL, TOKENS), fileId);
        assertEquals(REFUSAL, refusal.getMessage(), fileId);
    }

    private static String lines(int first, int last) {
        return IntStream.rangeClosed(first, last).mapToObj(line -> "line " + line).collect(Collectors.joining("\n"));
    }

    private Optional<LocalSourceReader.SourceFile> recordedRead(Path projectRoot, String fileId) throws IOException {
        reads.add(fileId);
        return new LocalSourceReader(projectRoot).read(fileId);
    }

    private ProjectQueryService service(String... indexedFiles) {
        return new ProjectQueryService(new ProjectResolver(registry()), store(indexedFiles), this::recordedRead);
    }

    private static CodeKnowledgeSnapshotStore store(String... indexedFiles) {
        List<Symbol> symbols = IntStream.range(0, indexedFiles.length)
                .mapToObj(index -> symbol("symbol-" + index, indexedFiles[index])).toList();
        CodeKnowledgeSnapshot snapshot =
                new CodeKnowledgeSnapshot(PROJECT_ID, "snapshot-1", symbols, List.of(), List.of());
        return store(Optional.of(SnapshotReadView.indexed(new SnapshotDescriptor(
                3, "snapshot-1", "fixture", "0".repeat(64), symbols.size(), 0, 0), snapshot)));
    }

    private static CodeKnowledgeSnapshotStore store(Optional<SnapshotReadView> view) {
        return (CodeKnowledgeSnapshotStore) Proxy.newProxyInstance(
                CodeKnowledgeSnapshotStore.class.getClassLoader(), new Class<?>[]{CodeKnowledgeSnapshotStore.class},
                (proxy, method, arguments) -> {
                    if ("loadActiveReadView".equals(method.getName())) return view;
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    /** A registry of one project, answering only the reads that resolve a reference. */
    private ProjectRegistry registry() {
        RegisteredProject project = new RegisteredProject(PROJECT_ID, root, "demo", Optional.empty(), AT, AT);
        return (ProjectRegistry) Proxy.newProxyInstance(ProjectRegistry.class.getClassLoader(),
                new Class<?>[]{ProjectRegistry.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "listProjects" -> List.of(project);
                    case "findProject" -> Optional.of(project);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static Symbol symbol(String id, String fileId) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(), null,
                fileId, null, SymbolKind.CLASS, id, "example." + id, null, "typescript", null,
                ResolutionStatus.RESOLVED, new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER),
                false, false, Set.of());
    }
}
