package com.minos.adapter.scip.ingestion;

import com.minos.orchestration.ScipSymbolSnapshotRequest;
import com.minos.storage.local.store.FileSymbolSnapshotStore;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScipSymbolSnapshotImporterIntegrityTest {

    @ParameterizedTest
    @ValueSource(strings = {"scip-000000000000000000000000", "scip-000000000000000000000000-0123456789ab"})
    void hashDerivedSnapshotIdMustMatchTheFrozenArtifact(String snapshotId, @TempDir Path temp) throws Exception {
        Path artifact = temp.resolve("index.scip");
        Files.write(artifact, new byte[]{8, 1});
        UUID projectId = UUID.randomUUID();
        FileSymbolSnapshotStore store = new FileSymbolSnapshotStore(temp.resolve("snapshots"));
        ScipSymbolSnapshotRequest request = new ScipSymbolSnapshotRequest(
                projectId,
                snapshotId,
                null,
                "fixture-provider",
                "1",
                "fixture-run",
                Map.of());

        IOException refused = assertThrows(IOException.class,
                () -> new ScipSymbolSnapshotImporter().importSnapshot(artifact, request, store));
        assertEquals("SCIP artifact changed after its hash-derived snapshot id was computed", refused.getMessage());
        assertTrue(store.loadActiveKnowledge(projectId).isEmpty());
    }
}
