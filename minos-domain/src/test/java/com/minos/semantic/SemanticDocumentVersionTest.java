package com.minos.semantic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** An index carries the version of its documents, never below one, and keeps it when it is derived or completed. */
class SemanticDocumentVersionTest {

    @Test
    void anIndexThatRecordedNoVersionIsOfVersionOne() {
        SemanticVectorStore.IndexSnapshot snapshot = new SemanticVectorStore.IndexSnapshot(
                "project-1", "snapshot-1", "provider", "model", 2, 5L, List.of());

        assertEquals(1, snapshot.documentVersion());
        assertEquals(5L, snapshot.builtAtEpochMilli());
        assertEquals(new SemanticVectorStore.IndexMetadata("project-1", "snapshot-1", "provider", "model", 2, 5L, 0),
                SemanticVectorStore.IndexMetadata.from(snapshot));
        assertEquals(1, SemanticVectorStore.IndexMetadata.from(snapshot).documentVersion());
    }

    @Test
    void aVersionBelowOneIsRefused() {
        assertEquals("documentVersion must be greater than zero", assertThrows(IllegalArgumentException.class,
                () -> snapshot(0, List.of())).getMessage());
        assertEquals("documentVersion must be greater than zero", assertThrows(IllegalArgumentException.class,
                () -> new SemanticVectorStore.IndexMetadata("project-1", "snapshot-1", "provider", "model", 2, 0, 5L, 0))
                .getMessage());
    }

    @Test
    void theVersionOfAnIndexCompletedWithStoredVectorsIsItsOwn() throws IOException {
        SemanticDocument document = new SemanticDocument("id-a", "doc-a", "project-1", "snapshot-1",
                SemanticDocumentKind.CHUNK, "symbol-a", "src/A.java", 1, 2, "content", "checksum");
        SemanticVectorStore.IndexSnapshot stored = snapshot(3, List.of(new SemanticVectorStore.IndexedDocument(
                document, SemanticVector.fromArray("doc-a", new double[] {1.0, 0.0}))));

        SemanticVectorStore.IndexSnapshot completed = snapshot(4,
                List.of(SemanticVectorStore.IndexedDocument.reusingStoredVector(document)))
                .withStoredVectors(Optional.of(stored));

        assertEquals(4, completed.documentVersion());
        assertEquals(4, SemanticVectorStore.IndexMetadata.from(completed).documentVersion());
        assertEquals(stored.documents(), completed.documents());
    }

    private static SemanticVectorStore.IndexSnapshot snapshot(
            int documentVersion, List<SemanticVectorStore.IndexedDocument> documents) {
        return new SemanticVectorStore.IndexSnapshot(
                "project-1", "snapshot-1", "provider", "model", 2, documentVersion, 5L, documents);
    }
}
