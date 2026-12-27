package com.minos.bootstrap.application;

import com.minos.adapter.scip.ingestion.ScipSymbolSnapshotImporter;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.ProjectOperations.IndexImportResult;
import com.minos.io.Sha256;
import com.minos.orchestration.ScipSymbolSnapshotRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the default identity of an import owes to any storage; the test classes give the storage. */
final class ImportedSnapshotIdentity {

    /** Builds the application under test over the storage of the class. */
    @FunctionalInterface
    interface Applications {
        MinosApplication open(Customization customization) throws Exception;
    }

    @FunctionalInterface
    interface Customization {
        MinosApplication.Builder apply(MinosApplication.Builder builder);
    }

    private ImportedSnapshotIdentity() {
    }

    /** The artifact was imported under the identifier derived from its content alone, without modules. */
    static void anArtifactImportedWithoutModulesIsImportedAgain(Path temp, Applications applications) throws Exception {
        TwoModuleImport project = new TwoModuleImport(temp);
        try (MinosApplication application = applications.open(builder -> builder)) {
            UUID projectId = project.register(application);
            String former = "scip-" + Sha256.hex(Files.readAllBytes(project.artifact)).substring(0, 24);
            new ScipSymbolSnapshotImporter().importSnapshot(project.artifact, new ScipSymbolSnapshotRequest(
                            projectId, former, null, TwoModuleImport.PROVIDER, TwoModuleImport.VERSION,
                            "application-" + former, Map.of()),
                    MinosApplicationTestAccess.snapshotStore(application));
            assertEquals(TwoModuleImport.withoutModule(), TwoModuleImport.modules(application, projectId));

            IndexImportResult imported = project.importInto(application, null, null);

            assertNotEquals(former, imported.snapshotId());
            assertTrue(imported.snapshotId().startsWith(former + "-"), imported.snapshotId());
            assertEquals(imported.snapshotId(), activeSnapshotId(application, projectId));
            assertEquals(TwoModuleImport.attributed(projectId), TwoModuleImport.modules(application, projectId));
        }
    }

    static void aModuleIsImposedAfterAnImportWithoutDiscovery(Path temp, Applications applications) throws Exception {
        TwoModuleImport project = new TwoModuleImport(temp);
        try (MinosApplication application = applications.open(
                builder -> builder.discoveryService(TwoModuleImport.failingDiscovery()))) {
            UUID projectId = project.register(application);
            IndexImportResult first = project.importInto(application, null, null);
            assertEquals(TwoModuleImport.withoutModule(), TwoModuleImport.modules(application, projectId));

            IndexImportResult second = project.importInto(application, "equipe-a", null);

            assertNotEquals(first.snapshotId(), second.snapshotId());
            assertEquals(second.snapshotId(), activeSnapshotId(application, projectId));
            assertEquals(TwoModuleImport.imposed("equipe-a"), TwoModuleImport.modules(application, projectId));
        }
    }

    static void aRepeatedImportKeepsItsIdentifier(Path temp, Applications applications) throws Exception {
        TwoModuleImport project = new TwoModuleImport(temp);
        try (MinosApplication application = applications.open(builder -> builder)) {
            UUID projectId = project.register(application);
            IndexImportResult first = project.importInto(application, null, null);

            IndexImportResult second = project.importInto(application, null, null);

            assertEquals(first.snapshotId(), second.snapshotId());
            assertEquals(second.snapshotId(), activeSnapshotId(application, projectId));
            assertEquals(TwoModuleImport.attributed(projectId), TwoModuleImport.modules(application, projectId));
        }
    }

    /** The artifact is replaced once its identifier is computed, right before the importer reads it. */
    static void anArtifactReplacedDuringItsImportIsRefused(Path temp, Applications applications) throws Exception {
        TwoModuleImport project = new TwoModuleImport(temp);
        boolean[] replace = {false};
        try (MinosApplication application = applications.open(
                builder -> builder.scipArtifactImporter((indexFile, request, store) -> {
                    if (replace[0]) project.writeArtifact("Replaced");
                    return new ScipSymbolSnapshotImporter().importSnapshot(indexFile, request, store);
                }))) {
            UUID projectId = project.register(application);
            IndexImportResult first = project.importInto(application, null, null);
            replace[0] = true;

            IOException refused = assertThrows(IOException.class, () -> project.importInto(application, null, null));

            assertEquals("SCIP artifact changed after its hash-derived snapshot id was computed", refused.getMessage());
            assertEquals(first.snapshotId(), activeSnapshotId(application, projectId));
            assertEquals(TwoModuleImport.attributed(projectId), TwoModuleImport.modules(application, projectId));
        }
    }

    private static String activeSnapshotId(MinosApplication application, UUID projectId) throws IOException {
        return MinosApplicationTestAccess.snapshotStore(application)
                .loadActiveKnowledge(projectId).orElseThrow().snapshotId();
    }
}
