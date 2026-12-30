package com.minos.storage.codec;

import com.minos.domain.ProviderReference;
import com.minos.domain.Symbol;
import com.minos.storage.codec.SnapshotPayloadInspector.EntityCounts;
import com.minos.store.CodeKnowledgeSnapshot;
import com.sun.management.ThreadMXBean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The entities of a snapshot file are counted without being built. */
class SnapshotPayloadInspectorTest {

    private static final SnapshotLimits LIMITS = SnapshotLimits.production();

    @TempDir
    Path temporary;

    private final UUID project = UUID.randomUUID();

    @Test
    void everyFieldOfEveryEntityIsSkippedInBothEncodings() throws IOException {
        CodeKnowledgeSnapshot everyBranch = CodecFixtures.everyBranch(project, "s1");
        CodeKnowledgeSnapshot repository = QueryViewWeightFixtures.repository(project, "s2", 2,
                List.<String[]>of(QueryViewWeightFixtures.ASCII));

        assertCounted(new SnapshotCodecV2(), 2, everyBranch);
        assertCounted(new SnapshotCodecV2(), 2, repository);
        assertCounted(new SnapshotCodecV3(), 3, repository);
    }

    /** The references of one symbol have no weight of their own, so this pass must not hold them. */
    @Test
    void theReferencesOfOneSymbolAreNotHeld() throws IOException {
        Symbol plain = CodecFixtures.symbols(project).getFirst();
        Set<ProviderReference> references = IntStream.range(0, 100_000)
                .mapToObj(index -> new ProviderReference("provider", "reference-" + index)).collect(Collectors.toSet());
        Symbol heavy = new Symbol(plain.id(), plain.symbolKey(), plain.identityQuality(), plain.projectId(),
                plain.moduleId(), plain.fileId(), plain.parentSymbolId(), plain.kind(), plain.name(),
                plain.qualifiedName(), plain.signature(), plain.language(), plain.location(), plain.resolutionStatus(),
                plain.origin(), plain.external(), plain.generated(), references);
        CodeKnowledgeSnapshot snapshot =
                new CodeKnowledgeSnapshot(project, "s1", List.of(heavy), List.of(), List.of());
        Path file = temporary.resolve("heavy.knowledge");
        String sha256 = new SnapshotCodecV3().write(file, snapshot).sha256();
        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        SnapshotPayloadInspector.countVerified(file, 3, sha256, LIMITS);

        long before = threads.getCurrentThreadAllocatedBytes();
        EntityCounts counts = SnapshotPayloadInspector.countVerified(file, 3, sha256, LIMITS);
        long allocated = threads.getCurrentThreadAllocatedBytes() - before;

        assertEquals(new EntityCounts(1, 0, 0), counts);
        assertTrue(allocated < 1_000_000L, () -> allocated + " bytes for a file of " + file.toFile().length());
    }

    @Test
    void anAlteredOrTruncatedFileIsRefused() throws IOException {
        Path file = temporary.resolve("altered.knowledge");
        String sha256 = new SnapshotCodecV2().write(file, CodecFixtures.everyBranch(project, "s1")).sha256();
        byte[] content = Files.readAllBytes(file);
        for (int length : new int[]{content.length / 2, content.length - 1}) {
            Files.write(file, java.util.Arrays.copyOf(content, length));
            assertEquals("retained snapshot checksum mismatch", assertThrows(IOException.class,
                    () -> SnapshotPayloadInspector.countVerified(file, 2, sha256, LIMITS)).getMessage());
        }
    }

    private void assertCounted(SnapshotCodec codec, int version, CodeKnowledgeSnapshot snapshot) throws IOException {
        Path file = temporary.resolve(version + snapshot.snapshotId() + ".knowledge");
        String sha256 = codec.write(file, snapshot).sha256();

        assertEquals(new EntityCounts(snapshot.symbols().size(), snapshot.occurrences().size(),
                        snapshot.relationships().size()),
                SnapshotPayloadInspector.countVerified(file, version, sha256, LIMITS));
    }
}
