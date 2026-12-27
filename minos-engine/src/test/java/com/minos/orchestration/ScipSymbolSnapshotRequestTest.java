package com.minos.orchestration;

import com.minos.discovery.ModuleAssignmentRule;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A request imposes one module or carries a rule, never both. */
class ScipSymbolSnapshotRequestTest {

    private static final UUID PROJECT = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void withoutARuleARequestAssignsNoModule() {
        assertSame(ModuleAssignmentRule.none(), request(null, null).moduleAssignment());
        assertSame(ModuleAssignmentRule.none(), new ScipSymbolSnapshotRequest(
                PROJECT, "snapshot-1", "team-a", "scip-java", "1", "run", Map.of()).moduleAssignment());
        assertSame(ModuleAssignmentRule.none(), new ScipSymbolSnapshotRequest(
                PROJECT, "snapshot-1", null, "scip-java", "1", "run", Map.of(), "services/api").moduleAssignment());
    }

    @Test
    void anImposedModuleAndARuleAreExclusive() {
        ModuleAssignmentRule rule = ModuleAssignmentRule.of(PROJECT.toString(), new ProjectDiscovery(
                Path.of("project"), "project", Set.of(), Set.of(),
                List.of(new DiscoveredModule(Path.of("api"), "api", Set.of(), List.of()))));

        assertSame(rule, request(" ", rule).moduleAssignment());
        assertEquals("team-a", request("team-a", ModuleAssignmentRule.none()).moduleId());
        assertThrows(IllegalArgumentException.class, () -> request("team-a", rule));
    }

    private static ScipSymbolSnapshotRequest request(String moduleId, ModuleAssignmentRule rule) {
        return new ScipSymbolSnapshotRequest(
                PROJECT, "snapshot-1", moduleId, "scip-java", "1", "run", Map.of(), "", rule);
    }
}
