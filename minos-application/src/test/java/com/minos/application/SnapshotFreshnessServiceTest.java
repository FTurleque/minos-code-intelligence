package com.minos.application;

import com.minos.application.SnapshotFreshness.Compared;
import com.minos.application.SnapshotFreshness.Unknown;
import com.minos.application.SnapshotFreshness.UnknownReason;
import com.minos.impact.ChangedFilesSource.ChangedFiles;
import com.minos.impact.ChangedFilesUnavailableException;
import com.minos.incremental.FileFingerprint;
import com.minos.incremental.ProjectFingerprint;
import com.minos.incremental.ProjectFingerprintService;
import com.minos.incremental.ProjectFingerprintSnapshot;
import com.minos.incremental.ProjectFingerprintSnapshotStore;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshotStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The comparison of the disk with the fingerprint of the active snapshot, through read ports only. */
class SnapshotFreshnessServiceTest {

    private static final int LIMIT = 100;
    private static final int REMEMBERED_PROJECTS = 64;
    private static final Duration DELAY = Duration.ofSeconds(5);
    private static final Instant NOW = Instant.parse("2026-12-26T08:00:00Z");

    @TempDir
    Path temp;

    private final ProjectFingerprintService fingerprints = new ProjectFingerprintService();
    private final AtomicInteger baselineReads = new AtomicInteger();
    private final AtomicInteger treeReads = new AtomicInteger();
    private final AtomicLong nanos = new AtomicLong();

    private Path root;
    private RegisteredProject project;
    private String activeSnapshot;
    private Optional<ProjectFingerprintSnapshot> baseline = Optional.empty();
    private IOException baselineFailure;
    /** What the read of the tree returns instead of the files of the project, when set. */
    private ProjectFingerprint syntheticTree;
    private IOException treeFailure;

    @BeforeEach
    void indexAProject() throws IOException {
        root = Files.createDirectories(temp.resolve("project"));
        write("pom.xml", "<project/>");
        write("src/App.java", "class App {}");
        write("src/Other.java", "class Other {}");
        project = new RegisteredProject(UUID.randomUUID(), root, "demo", Optional.empty(), NOW, NOW);
        index("snapshot-1");
    }

    @Test
    void anUnchangedTreeIsFresh() throws IOException {
        assertEquals(new Compared("snapshot-1", 0, 0, 0, false, List.of(), false), compared(LIMIT));
        assertFalse(compared(LIMIT).stale());
        assertTrue(baselineReads.get() > 0, "the reference fingerprint was read");
        assertTrue(treeReads.get() > 0, "the tree was read");
    }

    @Test
    void aModifiedFileIsNamedByItsRelativePath() throws IOException {
        write("src/App.java", "class App { int added; }");

        Compared freshness = compared(LIMIT);

        assertEquals(new Compared("snapshot-1", 0, 1, 0, false, List.of("src/App.java"), false), freshness);
        assertTrue(freshness.stale());
    }

    @Test
    void anAddedAndARemovedFileAreCountedApart() throws IOException {
        write("src/New.java", "class New {}");
        Files.delete(root.resolve("src/App.java"));

        assertEquals(new Compared("snapshot-1", 1, 0, 1, false, List.of("src/App.java", "src/New.java"), false),
                compared(LIMIT));
    }

    @Test
    void aChangedBuildDescriptorIsDeclared() throws IOException {
        write("pom.xml", "<project><version>2</version></project>");

        assertEquals(new Compared("snapshot-1", 0, 1, 0, true, List.of("pom.xml"), false), compared(LIMIT));
    }

    /** The changes of the three kinds form one list, in path order, cut at the limit; the counts are never cut. */
    @Test
    void theSampleIsBoundedAndTheCountsAreNot() throws IOException {
        for (int index = 0; index < 150; index++) write(numbered(index), "before");
        index("snapshot-2");
        for (int index = 0; index < 150; index++) write(numbered(index), "after!");
        List<String> all = IntStream.range(0, 150).mapToObj(SnapshotFreshnessServiceTest::numbered).toList();

        assertEquals(new Compared("snapshot-2", 0, 150, 0, false, all.subList(0, 100), true), compared(100));
        assertEquals(new Compared("snapshot-2", 0, 150, 0, false, all, false), compared(1_000));
        assertEquals(new Compared("snapshot-2", 0, 150, 0, false, all, false), compared(150));
        assertEquals(all.subList(0, 1), compared(1).changedFiles());
    }

    /** At the largest limit an answer accepts, only the count of the changes tells that paths are missing. */
    @Test
    void aListCutAtTheLargestLimitIsDeclared() throws IOException {
        syntheticTree = indexedFilesAnd(1_000, 20);
        Compared atTheBound = compared(1_000);
        assertEquals(1_000, atTheBound.addedCount());
        assertEquals(1_000, atTheBound.changedFiles().size());
        assertFalse(atTheBound.truncated());

        syntheticTree = indexedFilesAnd(1_001, 20);
        Compared beyond = compared(1_000);
        assertEquals(1_001, beyond.addedCount());
        assertEquals(1_000, beyond.changedFiles().size());
        assertTrue(beyond.truncated());
    }

    /** A reference kept by a version that reads other build descriptors has another build hash for the same files. */
    @Test
    void anotherBuildHashWithoutAChangedFileIsFresh() throws IOException {
        ProjectFingerprint indexed = baseline.orElseThrow().fingerprint();
        String otherBuild = "b".repeat(64);
        assertNotEquals(otherBuild, indexed.buildSha256());
        baseline = Optional.of(new ProjectFingerprintSnapshot(project.id(), "snapshot-1",
                new ProjectFingerprint(indexed.projectSha256(), otherBuild, indexed.files())));

        Compared freshness = compared(LIMIT);

        assertEquals(new Compared("snapshot-1", 0, 0, 0, false, List.of(), false), freshness);
        assertFalse(freshness.stale());
    }

    @Test
    void theLimitIsBounded() {
        SnapshotFreshnessService service = service();

        assertThrows(IllegalArgumentException.class, () -> service.freshness("demo", 0));
        assertThrows(IllegalArgumentException.class, () -> service.freshness("demo", 1_001));
    }

    @Test
    void aProjectWithoutAnActiveSnapshotIsUnknown() throws IOException {
        activeSnapshot = null;

        assertUnknown(UnknownReason.NO_ACTIVE_SNAPSHOT);
    }

    @Test
    void aSnapshotWithoutAReferenceIsUnknown() throws IOException {
        baseline = Optional.empty();

        assertUnknown(UnknownReason.NO_FINGERPRINT_BASELINE);
    }

    /** An imported artifact, or an index run over a changing tree, activates a snapshot and keeps the older reference. */
    @Test
    void theReferenceOfAnotherSnapshotIsNeverCompared() throws IOException {
        activeSnapshot = "snapshot-2";

        assertUnknown(UnknownReason.NO_FINGERPRINT_BASELINE);
    }

    @Test
    void anUnreadableReferenceIsUnknown() throws IOException {
        baselineFailure = new IOException("damaged " + root);

        assertUnknown(UnknownReason.FINGERPRINT_BASELINE_UNREADABLE);
    }

    /** An interrupted read says nothing about the reference. */
    @Test
    void anInterruptedReadOfTheReferenceIsNotReportedAsADamagedReference() {
        baselineFailure = new IOException("interrupted");
        Thread.currentThread().interrupt();
        try {
            assertThrows(IOException.class, () -> service().freshness("demo", LIMIT));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void anAbsentRootIsUnknown() throws IOException {
        root = temp.resolve("moved");
        project = new RegisteredProject(project.id(), root, "demo", Optional.empty(), NOW, NOW);

        assertUnknown(UnknownReason.PROJECT_ROOT_UNAVAILABLE);
    }

    @Test
    void everyAnswerDeclaresTheReuseDelay() throws IOException {
        List<String> declared = List.of("FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO");

        assertEquals(declared, compared(LIMIT).limitations());
        baseline = Optional.empty();
        assertEquals(declared, service().freshness("demo", LIMIT).limitations());
    }

    @Test
    void twoCallsWithinTheDelayReadTheTreeOnce() throws IOException {
        SnapshotFreshnessService service = service();
        SnapshotFreshness first = service.freshness("demo", LIMIT);
        write("src/App.java", "class App { int added; }");
        nanos.addAndGet(DELAY.toNanos() - 1);

        assertEquals(first, service.freshness("demo", LIMIT), "one nanosecond before the delay the answer is reused");
        assertEquals(1, treeReads.get());
        assertEquals(1, baselineReads.get());
    }

    @Test
    void aCallAfterTheDelayReadsTheTreeAgain() throws IOException {
        SnapshotFreshnessService service = service();
        assertFalse(assertInstanceOf(Compared.class, service.freshness("demo", LIMIT)).stale());
        write("src/App.java", "class App { int added; }");
        nanos.addAndGet(DELAY.toNanos());

        assertTrue(assertInstanceOf(Compared.class, service.freshness("demo", LIMIT)).stale());
        assertEquals(2, treeReads.get());
    }

    @Test
    void theAnswerOfAnotherSnapshotIsNeverReused() throws IOException {
        SnapshotFreshnessService service = service();
        write("src/App.java", "class App { int added; }");
        assertTrue(assertInstanceOf(Compared.class, service.freshness("demo", LIMIT)).stale());
        index("snapshot-2");

        assertEquals(new Compared("snapshot-2", 0, 0, 0, false, List.of(), false), service.freshness("demo", LIMIT));
        assertEquals(2, treeReads.get());
    }

    /** The limit cuts the answer of one call, never what the next call is served. */
    @Test
    void theReusedAnswerIsNotCutByTheLimitOfAnEarlierCall() throws IOException {
        SnapshotFreshnessService service = service();
        write("src/App.java", "class App { int added; }");
        write("src/Other.java", "class Other { int added; }");

        assertEquals(new Compared("snapshot-1", 0, 2, 0, false, List.of("src/App.java"), true),
                service.freshness("demo", 1));
        assertEquals(new Compared("snapshot-1", 0, 2, 0, false, List.of("src/App.java", "src/Other.java"), false),
                service.freshness("demo", 2));
        assertEquals(1, treeReads.get());
    }

    /** What is missing can come back at any time, and nothing was read that would be worth sparing. */
    @Test
    void anUnknownStateIsNotReused() throws IOException {
        SnapshotFreshnessService service = service();
        Optional<ProjectFingerprintSnapshot> kept = baseline;
        baseline = Optional.empty();
        assertEquals(new Unknown(UnknownReason.NO_FINGERPRINT_BASELINE), service.freshness("demo", LIMIT));
        baseline = kept;

        assertInstanceOf(Compared.class, service.freshness("demo", LIMIT));
    }

    @Test
    void aClockThatWentBackwardsIsNotTrusted() throws IOException {
        SnapshotFreshnessService service = service();
        service.freshness("demo", LIMIT);
        nanos.addAndGet(-1);
        service.freshness("demo", LIMIT);

        assertEquals(2, treeReads.get());
    }

    @Test
    void theNumberOfRememberedProjectsIsBounded() throws IOException {
        SnapshotFreshnessService service = service();
        RegisteredProject first = project;
        for (int index = 0; index <= REMEMBERED_PROJECTS; index++) {
            if (index > 0) project = new RegisteredProject(new UUID(1L, index), root, "demo", Optional.empty(), NOW, NOW);
            service.freshness("demo", LIMIT);
        }
        assertEquals(REMEMBERED_PROJECTS + 1, treeReads.get());

        service.freshness("demo", LIMIT);
        assertEquals(REMEMBERED_PROJECTS + 1, treeReads.get(), "the last project is still remembered");
        project = first;
        service.freshness("demo", LIMIT);
        assertEquals(REMEMBERED_PROJECTS + 2, treeReads.get(), "the least recently used project was evicted");
    }

    /** The paths of a sample are what an answer weighs: long ones leave room for fewer projects. */
    @Test
    void theRememberedPathsAreBoundedByTheirLength() throws IOException {
        SnapshotFreshnessService service = service();
        RegisteredProject first = project;
        syntheticTree = treeOfLongPaths(300);
        for (int index = 0; index < 4; index++) {
            if (index > 0) project = new RegisteredProject(new UUID(1L, index), root, "demo", Optional.empty(), NOW, NOW);
            service.freshness("demo", LIMIT);
        }
        service.freshness("demo", LIMIT);
        assertEquals(4, treeReads.get(), "the last project is still remembered");
        project = first;
        service.freshness("demo", LIMIT);
        assertEquals(5, treeReads.get(), "the least recently used project left room for the others");
    }

    @Test
    void anAnswerTooLongToBeRememberedIsStillReturned() throws IOException {
        SnapshotFreshnessService service = service();
        syntheticTree = treeOfLongPaths(1_100);

        assertEquals(1_000, assertInstanceOf(Compared.class, service.freshness("demo", 1_000)).addedCount());
        assertEquals(1_000, assertInstanceOf(Compared.class, service.freshness("demo", 1_000)).addedCount());
        assertEquals(2, treeReads.get(), "nothing was remembered: the tree is read again");
    }

    /** The impact of the changes starts from what the index knows: an added file is told apart. */
    @Test
    void theChangedFilesTellTheIndexedOnesFromTheAddedOnes() throws IOException {
        write("src/New.java", "class New {}");
        write("src/Other.java", "class Other { int added; }");
        Files.delete(root.resolve("src/App.java"));

        assertEquals(new ChangedFiles(List.of("src/App.java", "src/Other.java"), List.of("src/New.java"), true,
                        List.of(SnapshotFreshness.REUSE_LIMITATION)),
                service().changedSince(project, "snapshot-1"));
    }

    @Test
    void anUnchangedTreeHasNoChangedFile() throws IOException {
        ChangedFiles changes = service().changedSince(project, "snapshot-1");

        assertEquals(List.of(), changes.indexed());
        assertEquals(List.of(), changes.added());
        assertTrue(changes.complete());
    }

    /** The two reads of one tree fail apart from the storage: the health page only does without its freshness. */
    @Test
    void anUnreadableTreeIsToldFromAFailureOfTheStorage() {
        treeFailure = new AccessDeniedException("src/App.java", null, "cannot be read");

        ProjectTreeUnreadableException unreadable = assertThrows(
                ProjectTreeUnreadableException.class, () -> service().freshness("demo", LIMIT));

        assertEquals(treeFailure.getMessage(), unreadable.getMessage());
        assertSame(treeFailure, unreadable.getCause());

        IOException storage = new IOException("storage unreadable");
        SnapshotFreshnessService broken = service(() -> {
            throw storage;
        });
        assertSame(storage, assertThrows(IOException.class, () -> broken.freshness("demo", LIMIT)));
    }

    /** The impact of the changes reports the type of a failure whose message is withheld: it must stay the same. */
    @Test
    void theChangedFilesFailWithTheFailureOfTheTreeItself() {
        treeFailure = new AccessDeniedException("src/App.java", null, "cannot be read");

        assertSame(treeFailure, assertThrows(IOException.class, () -> service().changedSince(project, "snapshot-1")));
    }

    /** An interrupted read says nothing about the files. */
    @Test
    void anInterruptedReadOfTheTreeIsNotReportedAsAnUnreadableTree() {
        treeFailure = new IOException("interrupted");
        Thread.currentThread().interrupt();
        try {
            assertSame(treeFailure, assertThrows(IOException.class, () -> service().freshness("demo", LIMIT)));
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    /** The added files of a large change never hide the indexed ones, and the cut is declared. */
    @Test
    void theChangedFilesAreBoundedApart() throws IOException {
        syntheticTree = treeOfLongPaths(20);
        SnapshotFreshnessService service = service();
        ChangedFiles atTheBound = service.changedSince(project, "snapshot-1");
        assertEquals(1_000, atTheBound.added().size());
        assertTrue(atTheBound.complete());

        List<FileFingerprint> files = new ArrayList<>(syntheticTree.files());
        files.removeIf(file -> file.relativePath().equals("src/App.java"));
        files.add(new FileFingerprint("zz-one-more", 1L, "a".repeat(64)));
        syntheticTree = new ProjectFingerprint(syntheticTree.projectSha256(), syntheticTree.buildSha256(), files);
        ChangedFiles beyond = service().changedSince(project, "snapshot-1");

        assertEquals(List.of("src/App.java"), beyond.indexed());
        assertEquals(1_000, beyond.added().size());
        assertFalse(beyond.complete());
    }

    /** The removed files count as much as the modified ones: beyond the bound, the list says that it is cut. */
    @Test
    void theRemovedFilesBeyondTheBoundAreDeclared() throws IOException {
        syntheticTree = baseline.orElseThrow().fingerprint();
        ProjectFingerprint atTheBound = indexedFilesAnd(1_000, 20);
        ProjectFingerprint beyond = indexedFilesAnd(1_001, 20);

        baseline = Optional.of(new ProjectFingerprintSnapshot(project.id(), "snapshot-1", atTheBound));
        ChangedFiles complete = service().changedSince(project, "snapshot-1");
        assertEquals(1_000, complete.indexed().size());
        assertTrue(complete.complete());

        baseline = Optional.of(new ProjectFingerprintSnapshot(project.id(), "snapshot-1", beyond));
        ChangedFiles cut = service().changedSince(project, "snapshot-1");
        assertEquals(1_000, cut.indexed().size());
        assertEquals(List.of(), cut.added());
        assertFalse(cut.complete());
    }

    @Test
    void theFreshnessAndTheChangedFilesShareOneReadOfTheTree() throws IOException {
        SnapshotFreshnessService service = service();
        service.changedSince(project, "snapshot-1");
        service.freshness("demo", LIMIT);
        service.changedSince(project, "snapshot-1");

        assertEquals(1, treeReads.get());
    }

    /** Nothing to compare with is a failure, never an empty list of changes; it says neither a path nor a cause. */
    @Test
    void theChangesOfASnapshotWithoutAReadableReferenceAreUnavailable() {
        assertUnavailable("snapshot-2", "NO_FINGERPRINT_BASELINE");
        baselineFailure = new IOException("damaged " + root);
        assertUnavailable("snapshot-1", "FINGERPRINT_BASELINE_UNREADABLE");
    }

    @RepeatedTest(50)
    void concurrentCallersShareOneReadOfTheTree() throws Exception {
        int callers = 8;
        SnapshotFreshnessService service = service();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(callers);
        try {
            List<Future<SnapshotFreshness>> answers = new ArrayList<>();
            for (int index = 0; index < callers; index++) {
                answers.add(executor.submit(() -> {
                    start.await();
                    return service.freshness("demo", LIMIT);
                }));
            }
            start.countDown();
            for (Future<SnapshotFreshness> answer : answers) {
                assertEquals(new Compared("snapshot-1", 0, 0, 0, false, List.of(), false),
                        answer.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
        }
        assertEquals(1, treeReads.get(), "the tree is read once, not once per concurrent caller");
    }

    private void assertUnavailable(String snapshotId, String reason) {
        ChangedFilesUnavailableException failure = assertThrows(ChangedFilesUnavailableException.class,
                () -> service().changedSince(project, snapshotId));
        assertEquals(reason, failure.reason());
        assertEquals("the files changed since the index cannot be determined: " + reason, failure.getMessage());
        assertNull(failure.getCause());
    }

    private void assertUnknown(UnknownReason reason) throws IOException {
        assertEquals(new Unknown(reason), service().freshness("demo", LIMIT));
        assertEquals(0, treeReads.get(), "nothing to compare with: the tree is not read");
    }

    /** The answer of a new service: nothing is remembered from an earlier call. */
    private Compared compared(int limit) throws IOException {
        return assertInstanceOf(Compared.class, service().freshness("demo", limit));
    }

    private SnapshotFreshnessService service() {
        return service(() -> Optional.ofNullable(activeSnapshot));
    }

    private SnapshotFreshnessService service(Answer snapshotId) {
        return new SnapshotFreshnessService(
                port(ProjectRegistry.class, "listProjects", () -> List.of(project)),
                port(CodeKnowledgeSnapshotStore.class, "activeSnapshotId", snapshotId),
                port(ProjectFingerprintSnapshotStore.class, "loadActive", () -> {
                    baselineReads.incrementAndGet();
                    if (baselineFailure != null) throw baselineFailure;
                    return baseline;
                }),
                fingerprints,
                projectRoot -> {
                    treeReads.incrementAndGet();
                    if (treeFailure != null) throw treeFailure;
                    return syntheticTree == null ? fingerprints.capture(projectRoot) : syntheticTree;
                },
                nanos::get);
    }

    private void index(String snapshotId) throws IOException {
        ProjectFingerprint fingerprint = fingerprints.capture(root);
        baseline = Optional.of(new ProjectFingerprintSnapshot(project.id(), snapshotId, fingerprint));
        activeSnapshot = snapshotId;
    }

    private void write(String relativePath, String content) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    /** The indexed files and 1000 more, whose paths no file system of the host has to accept. */
    private ProjectFingerprint treeOfLongPaths(int length) {
        return indexedFilesAnd(1_000, length);
    }

    /** The indexed files and {@code more} synthetic ones, each path {@code length} characters long. */
    private ProjectFingerprint indexedFilesAnd(int more, int length) {
        ProjectFingerprint indexed = baseline.orElseThrow().fingerprint();
        String digest = "a".repeat(64);
        List<FileFingerprint> files = new ArrayList<>(indexed.files());
        IntStream.range(0, more).forEach(index -> files.add(new FileFingerprint(
                "z" + "x".repeat(length - 5) + "%04d".formatted(index), 1L, digest)));
        return new ProjectFingerprint(digest, indexed.buildSha256(), files);
    }

    private static String numbered(int index) {
        return "src/many/F%03d.java".formatted(index);
    }

    @FunctionalInterface
    private interface Answer {
        Object get() throws IOException;
    }

    /** A port that answers one method: any other call, a write or a lease for instance, fails the test. */
    private static <T> T port(Class<T> type, String method, Answer answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, called, arguments) -> {
            if (called.getName().equals(method)) return answer.get();
            throw new AssertionError("unexpected call: " + type.getSimpleName() + "." + called.getName());
        }));
    }
}
