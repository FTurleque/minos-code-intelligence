package com.minos.bootstrap.application;

import com.minos.application.LocalProjectOperations;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.ProjectOperations.IndexImportCommitStatus;
import com.minos.application.ProjectOperations.IndexImportResult;
import com.minos.discovery.ModuleAssignmentRule;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.Language;
import com.minos.orchestration.IndexingRuntimePorts.IndexSnapshotStageRequest;
import com.minos.orchestration.IndexingRuntimePorts.IndexingArtifact;
import com.minos.testsupport.LogCapture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An explicit SCIP import gives each local symbol the module that the autonomous indexing gives it. */
class ImportedModuleAttributionTest {

    @TempDir
    Path temp;

    private TwoModuleImport project;

    @BeforeEach
    void createTheProject() throws Exception {
        project = new TwoModuleImport(temp);
    }

    /** The file of tools is in no module and the library is external: both stay without a module. */
    @Test
    void theExplicitImportAttributesTheModulesOfTheAutonomousPath() throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            UUID projectId = project.register(application);

            IndexImportResult imported = project.importInto(application, null, null);

            assertNull(imported.diagnostic());
            assertEquals(TwoModuleImport.attributed(projectId), TwoModuleImport.modules(application, projectId));

            publishAutonomously(application, projectId);
            assertEquals(TwoModuleImport.attributed(projectId), TwoModuleImport.modules(application, projectId));
        }
    }

    /** The discovery fails here, and the import says nothing of it: a module that is imposed needs none. */
    @Test
    void anImposedModuleIsThatOfEverySymbolWithoutDiscovery() throws Exception {
        try (MinosApplication application = withoutDiscovery()) {
            UUID projectId = project.register(application);

            IndexImportResult imported = project.importInto(application, "equipe-a", null);

            assertNull(imported.diagnostic());
            assertEquals(TwoModuleImport.imposed("equipe-a"), TwoModuleImport.modules(application, projectId));
        }
    }

    @Test
    void aFailedDiscoveryPublishesWithoutModulesAndSaysSoWithoutItsCause() throws Exception {
        try (MinosApplication application = withoutDiscovery();
             LogCapture log = new LogCapture(LocalProjectOperations.class)) {
            UUID projectId = project.register(application);

            IndexImportResult imported = project.importInto(application, null, null);

            assertEquals(IndexImportCommitStatus.COMMITTED, imported.commitStatus());
            assertEquals(imported.snapshotId(), MinosApplicationTestAccess.snapshotStore(application)
                    .loadActiveKnowledge(projectId).orElseThrow().snapshotId());
            assertEquals(TwoModuleImport.withoutModule(), TwoModuleImport.modules(application, projectId));
            assertNotNull(imported.diagnostic());
            assertTrue(imported.diagnostic().contains("modules were not assigned"), imported.diagnostic());
            assertEquals(1, log.warnings().size(), log.warnings().toString());
            assertTrue(log.warnings().getFirst().endsWith("IllegalStateException"), log.warnings().getFirst());
            for (String text : List.of(imported.diagnostic(), log.warnings().getFirst())) {
                assertFalse(text.contains("unreadable"), text);
                assertFalse(text.contains(temp.getFileName().toString()), text);
            }
        }
    }

    private MinosApplication withoutDiscovery() throws Exception {
        return MinosApplication.builder(temp.resolve("home"))
                .discoveryService(TwoModuleImport.failingDiscovery()).build();
    }

    private void publishAutonomously(MinosApplication application, UUID projectId) throws Exception {
        UUID runId = UUID.randomUUID();
        ProjectDiscovery discovery = MinosApplicationTestAccess.discoveryService(application).discover(project.root);
        String staged = MinosApplicationTestAccess.snapshotStager(application).stage(new IndexSnapshotStageRequest(
                runId, projectId,
                List.of(new IndexingArtifact(Language.TYPESCRIPT, TwoModuleImport.PROVIDER, project.artifact)),
                ModuleAssignmentRule.of(projectId.toString(), discovery)));
        MinosApplicationTestAccess.snapshotPromoter(application).promote(projectId, runId, staged);
    }
}
