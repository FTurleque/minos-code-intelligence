package com.minos.storage.local.store;

import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;
import com.minos.semantic.SemanticVector;
import com.minos.semantic.SemanticVectorStore;
import com.minos.store.cache.HeapShare;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileSemanticVectorStoreTest {

    private static final int MAGIC = 0x4D53454D;

    @Test
    void roundTripsTheCompactFormatCachesAndAtomicallyReplacesReconstructibleIndex(@TempDir Path temp) throws Exception {
        FileSemanticVectorStore store = new FileSemanticVectorStore(temp.resolve("semantic"));
        SemanticVectorStore.IndexSnapshot first = index("project-1", "snapshot-1", "model-v1", "alpha", List.of(1.0, 0.0));

        store.replace(first);
        assertEquals(3, store.formatVersion("project-1"));
        SemanticVectorStore.IndexSnapshot loaded = store.load("project-1").orElseThrow();
        assertEquals("snapshot-1", loaded.snapshotId());
        assertEquals("provider", loaded.providerId());
        assertEquals("model-v1", loaded.modelId());
        assertEquals(2, loaded.dimensions());
        assertEquals("symbol:alpha", loaded.documents().getFirst().document().stableKey());
        assertEquals(List.of(1.0, 0.0), loaded.documents().getFirst().vector().values());
        assertEquals(1.0, loaded.documents().getFirst().vector().valueAt(0));
        assertEquals(1.0, loaded.documents().getFirst().vector().norm());
        assertSame(loaded, store.load("project-1").orElseThrow());
        assertTrue(store.sizeBytes("project-1") > 0);

        FileSemanticVectorStore reopened = new FileSemanticVectorStore(store.root());
        SemanticVectorStore.IndexSnapshot reconstructed = reopened.load("project-1").orElseThrow();
        assertEquals(loaded.snapshotId(), reconstructed.snapshotId());
        assertEquals(loaded.documents(), reconstructed.documents());

        SemanticVectorStore.IndexSnapshot second = index("project-1", "snapshot-2", "model-v1", "beta", List.of(0.0, 1.0));
        store.replace(second);
        SemanticVectorStore.IndexSnapshot replaced = store.load("project-1").orElseThrow();
        assertEquals("snapshot-2", replaced.snapshotId());
        assertEquals("symbol:beta", replaced.documents().getFirst().document().stableKey());

        store.delete("project-1");
        assertEquals(0, store.formatVersion("project-1"));
        assertFalse(store.load("project-1").isPresent());
    }

    @Test
    void cachedV2SnapshotUsesExactlyThePersistedFloat32Values(@TempDir Path temp) throws Exception {
        FileSemanticVectorStore store = new FileSemanticVectorStore(temp.resolve("semantic"));
        double sourceValue = 1.0 / 3.0;
        store.replace(index("project-1", "snapshot-1", "model-v1", "quantized", List.of(sourceValue, 0.2)));

        SemanticVectorStore.IndexSnapshot cached = store.load("project-1").orElseThrow();
        double persistedValue = (double) (float) sourceValue;
        assertEquals(persistedValue, cached.documents().getFirst().vector().valueAt(0));

        SemanticVectorStore.IndexSnapshot reopened = new FileSemanticVectorStore(store.root())
                .load("project-1").orElseThrow();
        assertEquals(cached.documents(), reopened.documents());
        assertEquals(cached.documents().getFirst().vector().norm(), reopened.documents().getFirst().vector().norm());
    }

    @Test
    void readsLegacyV1AndMigratesOnNextReplace(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("semantic");
        Files.createDirectories(root.resolve("project-1"));
        SemanticVectorStore.IndexSnapshot legacy = index(
                "project-1", "snapshot-legacy", "model-v1", "legacy", List.of(0.125, -0.5));
        writeLegacyV1(root.resolve("project-1/index-v1.bin"), legacy);

        FileSemanticVectorStore store = new FileSemanticVectorStore(root);
        assertEquals(1, store.formatVersion("project-1"));
        SemanticVectorStore.IndexSnapshot loaded = store.load("project-1").orElseThrow();
        assertEquals("snapshot-legacy", loaded.snapshotId());
        assertEquals(0.125, loaded.documents().getFirst().vector().valueAt(0));
        assertReadAsVersionOne(store, loaded);

        store.replace(loaded);
        assertEquals(3, store.formatVersion("project-1"));
        assertFalse(Files.exists(root.resolve("project-1/index-v1.bin")));
        assertTrue(Files.isRegularFile(root.resolve("project-1/index-v3.bin")));
    }

    @Test
    void readsFormatV2AsVersionOneAndMigratesOnNextReplace(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("semantic");
        Path project = Files.createDirectories(root.resolve("project-1"));
        SemanticVectorStore.IndexSnapshot former = index(
                "project-1", "snapshot-former", "model-v1", "former", List.of(0.125, -0.5));
        writeFormer(project.resolve("index-v2.bin"), former, 2);
        FileSemanticVectorStore store = new FileSemanticVectorStore(root);

        assertEquals(2, store.formatVersion("project-1"));
        SemanticVectorStore.IndexSnapshot loaded = store.load("project-1").orElseThrow();
        assertEquals(former, loaded);
        assertReadAsVersionOne(store, loaded);
        assertEquals(1, new FileSemanticVectorStore(root).vectorPage("project-1", null, 10).orElseThrow()
                .metadata().documentVersion());
        assertEquals(List.of("index-v2.bin"), names(project), "a reading rewrites nothing");

        writeFormer(project.resolve("index-v1.bin"), former, 1);
        store.replace(loaded);

        assertEquals(List.of("index-v3.bin"), names(project), "no former index stays on the disk");
        assertEquals(former.documents(), store.load("project-1").orElseThrow().documents());
    }

    @Test
    void deletingAnIndexLeavesNoFormerIndexToReadAgain(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("semantic");
        FileSemanticVectorStore store = new FileSemanticVectorStore(root);
        SemanticVectorStore.IndexSnapshot current = index(
                "project-1", "snapshot-1", "model-v1", "alpha", List.of(1.0, 0.0));
        store.replace(current);
        Path project = root.resolve("project-1");
        writeFormer(project.resolve("index-v1.bin"), current, 1);
        writeFormer(project.resolve("index-v2.bin"), current, 2);

        store.delete("project-1");

        assertEquals(List.of(), names(project));
        assertEquals(Optional.empty(), store.load("project-1"));
    }

    @Test
    void anIndexWhoseDocumentVersionOrFormatIsUnknownIsRefused(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("semantic");
        FileSemanticVectorStore store = new FileSemanticVectorStore(root);
        SemanticVectorStore.IndexSnapshot current = index(
                "project-1", "snapshot-1", "model-v1", "alpha", List.of(1.0, 0.0));
        store.replace(current);
        Path file = root.resolve("project-1/index-v3.bin");
        byte[] bytes = Files.readAllBytes(file);
        // Magic, format, then the four strings of the header and the dimensions.
        int at = 2 * Integer.BYTES + 5 * Integer.BYTES + "project-1snapshot-1providermodel-v1".length();
        assertEquals(1, ByteBuffer.wrap(bytes).getInt(at));

        Files.write(file, ByteBuffer.wrap(bytes.clone()).putInt(at, 0).array());
        assertRefused(store, "invalid semantic document version");
        Files.write(file, ByteBuffer.wrap(bytes.clone()).putInt(at, -1).array());
        assertRefused(store, "invalid semantic document version");
        Files.write(file, ByteBuffer.wrap(bytes.clone()).putInt(Integer.BYTES, 4).array());
        assertRefused(store, "unsupported semantic index version: 4");
        // Cut in the middle of the document version.
        Files.write(file, Arrays.copyOf(bytes, at + 2));
        assertRefused(store, "truncated semantic index: index-v3.bin",
                "truncated semantic index metadata: index-v3.bin");
    }

    private static void assertRefused(FileSemanticVectorStore store, String message) {
        assertRefused(store, message, message);
    }

    /** Every reading refuses the index with {@code message}, the reading of the header alone with {@code header}. */
    private static void assertRefused(FileSemanticVectorStore store, String message, String header) {
        assertEquals(header, assertThrows(IOException.class, () -> store.metadata("project-1")).getMessage());
        List<Executable> readings = List.of(
                () -> store.load("project-1"),
                () -> store.checksums("project-1"),
                () -> store.vectorPage("project-1", null, 10),
                () -> store.documentPage("project-1", null, 10),
                () -> store.storedDocument("project-1", "symbol:alpha"));
        for (Executable reading : readings) {
            assertEquals(message, assertThrows(IOException.class, reading).getMessage());
        }
    }

    private static void assertReadAsVersionOne(FileSemanticVectorStore store, SemanticVectorStore.IndexSnapshot loaded)
            throws Exception {
        assertEquals(1, loaded.documentVersion());
        assertEquals(1, store.metadata("project-1").orElseThrow().documentVersion());
        assertEquals(1, store.checksums("project-1").orElseThrow().metadata().documentVersion());
    }

    private static List<String> names(Path directory) throws Exception {
        try (Stream<Path> files = Files.list(directory)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    static void writeLegacyV1(Path file, SemanticVectorStore.IndexSnapshot snapshot) throws Exception {
        writeFormer(file, snapshot, 1);
    }

    /** An index of one document in format 1 (float64) or 2 (float32), neither of which records a document version. */
    private static void writeFormer(Path file, SemanticVectorStore.IndexSnapshot snapshot, int format) throws Exception {
        SemanticVectorStore.IndexedDocument indexed = snapshot.documents().getFirst();
        SemanticDocument document = indexed.document();
        try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            output.writeInt(MAGIC);
            output.writeInt(format);
            writeString(output, snapshot.projectId());
            writeString(output, snapshot.snapshotId());
            writeString(output, snapshot.providerId());
            writeString(output, snapshot.modelId());
            output.writeInt(snapshot.dimensions());
            output.writeLong(snapshot.builtAtEpochMilli());
            output.writeInt(1);
            writeString(output, document.id());
            writeString(output, document.stableKey());
            writeString(output, document.kind().name());
            writeString(output, document.sourceId());
            writeString(output, document.fileId() == null ? "" : document.fileId());
            output.writeInt(document.startLine());
            output.writeInt(document.endLine());
            writeString(output, document.content());
            writeString(output, document.checksum());
            output.writeInt(indexed.vector().dimensions());
            for (double value : indexed.vector().values()) {
                if (format == 1) output.writeDouble(value);
                else output.writeFloat((float) value);
            }
        }
    }

    @Test
    void underASmallHeapTheIndexCacheCeilingIsItsShare(@TempDir Path temp) throws Exception {
        long heap = 1_128_267_776L;

        FileSemanticVectorStore store = new FileSemanticVectorStore(temp.resolve("semantic"),
                FileSemanticVectorStore.DEFAULT_MAX_CACHE_WEIGHT_BYTES, heap);

        assertEquals(HeapShare.LOCAL_VECTOR_INDEX.ceiling(FileSemanticVectorStore.DEFAULT_MAX_CACHE_WEIGHT_BYTES, heap),
                store.cacheStats().maximumWeightBytes());
    }

    @Test
    void underALargeHeapTheIndexCacheCeilingIsTheConfiguredOne(@TempDir Path temp) throws Exception {
        FileSemanticVectorStore store = new FileSemanticVectorStore(temp.resolve("semantic"),
                FileSemanticVectorStore.DEFAULT_MAX_CACHE_WEIGHT_BYTES, 64L * 1024L * 1024L * 1024L);

        assertEquals(FileSemanticVectorStore.DEFAULT_MAX_CACHE_WEIGHT_BYTES, store.cacheStats().maximumWeightBytes());
    }

    @Test
    void anIndexHeavierThanTheCeilingIsNotKeptAndTheAnswerIsTheSame(@TempDir Path temp) throws Exception {
        Path root = temp.resolve("semantic");
        new FileSemanticVectorStore(root).replace(index("project-1", "snapshot-1", "model-v1", "alpha", List.of(1.0, 0.0)));
        // A heap of 100 bytes: a share of 2 bytes holds no index.
        FileSemanticVectorStore tiny = new FileSemanticVectorStore(root, FileSemanticVectorStore.DEFAULT_MAX_CACHE_WEIGHT_BYTES, 100L);
        FileSemanticVectorStore kept = new FileSemanticVectorStore(root);
        SemanticVector query = new SemanticVector("query", List.of(1.0, 0.0));

        var first = tiny.search("project-1", query, 5, 0.0);
        var second = tiny.search("project-1", query, 5, 0.0);

        assertEquals(kept.search("project-1", query, 5, 0.0), first);
        assertEquals(first, second);
        assertEquals(0L, tiny.cacheStats().weightBytes());
        assertEquals(0, tiny.cacheStats().entries());
    }

    private static void writeString(DataOutputStream output, String value) throws Exception {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        output.writeInt(bytes.length);
        output.write(bytes);
    }

    private static SemanticVectorStore.IndexSnapshot index(
            String projectId,
            String snapshotId,
            String modelId,
            String suffix,
            List<Double> vector
    ) {
        String stableKey = "symbol:" + suffix;
        SemanticDocument document = new SemanticDocument(
                "semantic:" + snapshotId + ":" + suffix,
                stableKey,
                projectId,
                snapshotId,
                SemanticDocumentKind.SYMBOL,
                suffix,
                "src/Fixture.java",
                1,
                2,
                "content " + suffix,
                "checksum-" + suffix);
        return new SemanticVectorStore.IndexSnapshot(
                projectId,
                snapshotId,
                "provider",
                modelId,
                vector.size(),
                1234L,
                List.of(new SemanticVectorStore.IndexedDocument(document, new SemanticVector(stableKey, vector))));
    }
}
