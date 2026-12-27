package com.minos.orchestration;

import com.minos.discovery.ModuleAssignmentRule;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The default identifier of an import follows the artifact and what MINOS publishes of it. */
class ImportedSnapshotIdTest {

    private static final String ARTIFACT = "0123456789abcdef".repeat(4);
    private static final String OTHER_ARTIFACT = "f".repeat(64);

    @Test
    void theIdentifierIsThatOfTheArtifactFollowedByThatOfThePublication() {
        String id = ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", rule("api"));

        assertTrue(id.matches("scip-0123456789abcdef01234567-[0-9a-f]{12}"), id);
        assertEquals(id, ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", rule("api")));
    }

    @Test
    void eachPartOfThePublicationChangesTheIdentifier() {
        List<String> ids = List.of(
                ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", rule("api")),
                ImportedSnapshotId.of(OTHER_ARTIFACT, null, "scip-java", "1", rule("api")),
                ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", rule("web")),
                ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", ModuleAssignmentRule.none()),
                ImportedSnapshotId.of(ARTIFACT, "team-a", "scip-java", "1", ModuleAssignmentRule.none()),
                ImportedSnapshotId.of(ARTIFACT, "team-b", "scip-java", "1", ModuleAssignmentRule.none()),
                ImportedSnapshotId.of(ARTIFACT, null, "scip-go", "1", rule("api")),
                ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "2", rule("api")),
                ImportedSnapshotId.of(ARTIFACT, null, "scip-java", null, rule("api")));

        assertEquals(ids.size(), ids.stream().distinct().count(), ids.toString());
    }

    @Test
    void anIdentifierDerivedFromAnotherArtifactIsRefusedInBothForms() {
        String current = ImportedSnapshotId.of(ARTIFACT, null, "scip-java", "1", rule("api"));
        String former = current.substring(0, current.lastIndexOf('-'));

        for (String derived : List.of(current, former)) {
            assertTrue(ImportedSnapshotId.accepts(derived, ARTIFACT), derived);
            assertFalse(ImportedSnapshotId.accepts(derived, OTHER_ARTIFACT), derived);
        }
        for (String chosen : List.of("release-1", "scip-0123", current + "0", former + "-release")) {
            assertTrue(ImportedSnapshotId.accepts(chosen, OTHER_ARTIFACT), chosen);
        }
    }

    private static ModuleAssignmentRule rule(String module) {
        return ModuleAssignmentRule.of("project", new ProjectDiscovery(Path.of("project"), "project", Set.of(),
                Set.of(), List.of(new DiscoveredModule(Path.of(module), module, Set.of(), List.of()))));
    }
}
