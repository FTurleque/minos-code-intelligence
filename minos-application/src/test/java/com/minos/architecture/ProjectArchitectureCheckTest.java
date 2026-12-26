package com.minos.architecture;

import com.minos.application.resolution.ProjectResolver;
import com.minos.architecture.ArchitectureCheckReport.Verdict;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.diagnostics.UsageException;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The check of a registered project: its modules on the disk, and the dependencies of its active snapshot. */
class ProjectArchitectureCheckTest {

    private static final Instant NOW = Instant.parse("2026-12-26T08:00:00Z");
    private static final ArchitectureRules RULES =
            new ArchitectureRules(List.of(new ForbiddenDependency("api", "db")), true);

    @TempDir
    Path root;

    private int snapshotLoads;

    @BeforeEach
    void createTheModules() throws IOException {
        for (String module : List.of("", "api", "db")) {
            Path sources = Files.createDirectories(root.resolve(module).resolve("src"));
            Files.writeString(root.resolve(module).resolve("package.json"), "{}");
            Files.writeString(sources.resolve("index.ts"), "export {};");
        }
    }

    @Test
    void theGraphOfTheActiveSnapshotIsChecked() throws IOException {
        ArchitectureCheckReport report = query(ModuleGraphFixture.of("", "api", "db").dependency("api", "db"))
                .checkArchitecture("demo", RULES);

        assertEquals(List.of(List.of("api", "db")),
                report.violations().stream().map(ArchitectureViolation::modules).toList());
        assertEquals(ModuleGraphFixture.SNAPSHOT_ID, report.snapshotId());
        assertEquals(1, snapshotLoads);
    }

    @Test
    void aFileOfTheRepositoryNamedLikeRulesChangesNothing() throws IOException {
        Files.writeString(root.resolve("architecture-rules.json"), "{\"version\":1,\"acyclic\":true}");

        ArchitectureCheckReport report = query(ModuleGraphFixture.of("", "api", "db")
                .dependency("api", "db").dependency("db", "api"))
                .checkArchitecture("demo", new ArchitectureRules(List.of(), false));

        assertEquals(0, report.rulesChecked());
        assertEquals(Verdict.NO_VIOLATION_OBSERVED, report.verdict());
    }

    /** The refusal of the module filter, word for word: a snapshot whose symbols record no module is not judged. */
    @Test
    void aSnapshotWithoutModulesIsRefusedBeforeTheRules() {
        ArchitectureRules unknown = new ArchitectureRules(List.of(new ForbiddenDependency("absent", "db")), false);
        for (ArchitectureRules rules : List.of(RULES, unknown, new ArchitectureRules(List.of(), false))) {
            UsageException refused = assertThrows(UsageException.class, () -> query(ModuleGraphFixture
                    .withoutModuleAttribution("", "api", "db").dependency("api", "db")).checkArchitecture("demo", rules));

            assertEquals("module filter is unavailable on this snapshot: none of its symbols records a module; "
                    + "reindex the project or search without a module", refused.getMessage());
        }
    }

    @Test
    void anEmptySnapshotIsRefusedToo() {
        ProjectArchitectureCheckQuery query = query(ModuleGraphFixture.of());

        assertThrows(UsageException.class, () -> query.checkArchitecture("demo", RULES));
    }

    /** The same load also answers with the root of the project, and whether its symbols record a module. */
    @Test
    void theProjectViewIsReadInOneLoad() throws IOException {
        ArchitectureProjectView view = query(ModuleGraphFixture.of("", "api", "db").dependency("api", "db"))
                .getArchitectureProjectView("demo");

        assertEquals(root.toAbsolutePath().normalize(), view.projectRoot());
        assertTrue(view.recordsModules());
        assertEquals(1, view.architecture().dependencies().dependencies().size());
        assertEquals(1, snapshotLoads);
        assertFalse(query(ModuleGraphFixture.withoutModuleAttribution("", "api")).getArchitectureProjectView("demo")
                .recordsModules());
    }

    @Test
    void anUnknownProjectAndAProjectWithoutASnapshotKeepTheirErrors() {
        ProjectArchitectureCheckQuery query = query(null);

        assertThrows(ProjectResolver.ResolutionException.class, () -> query.checkArchitecture("absent", RULES));
        assertEquals("project has no active code knowledge snapshot: " + ModuleGraphFixture.PROJECT_ID,
                assertThrows(IllegalStateException.class, () -> query.checkArchitecture("demo", RULES)).getMessage());
    }

    private LocalProjectArchitectureQuery query(ModuleGraphFixture project) {
        Optional<CodeKnowledgeSnapshot> snapshot = Optional.ofNullable(project).map(ModuleGraphFixture::snapshot);
        ProjectRegistry registry = port(ProjectRegistry.class, "listProjects", List.of(new RegisteredProject(
                ModuleGraphFixture.PROJECT_ID, root, "demo", Optional.empty(), NOW, NOW)));
        CodeKnowledgeSnapshotStore snapshots = port(CodeKnowledgeSnapshotStore.class, "loadActiveKnowledge", snapshot);
        return LocalProjectArchitectureQuery.defaults(registry, snapshots, new ProjectDiscoveryService());
    }

    /** A port that answers one read, and fails on any other call. */
    private <T> T port(Class<T> contract, String read, Object answer) {
        return contract.cast(Proxy.newProxyInstance(contract.getClassLoader(), new Class<?>[]{contract},
                (proxy, method, arguments) -> {
                    if (!read.equals(method.getName())) {
                        throw new AssertionError("unexpected call: " + contract.getSimpleName() + "." + method.getName());
                    }
                    if (contract == CodeKnowledgeSnapshotStore.class) {
                        snapshotLoads++;
                    }
                    return answer;
                }));
    }
}
