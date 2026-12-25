package com.minos.application;

import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.SnapshotDescriptor;
import com.minos.store.SnapshotReadView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Which symbols of the active snapshot an exact qualified name designates. */
class ProjectQueryServiceQualifiedNameTest {

    private static final Instant AT = Instant.parse("2026-12-25T08:00:00Z");
    private static final UUID PROJECT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");

    @TempDir
    Path root;

    @Test
    void onlyTheSymbolsOfTheProjectThatCarryTheExactNameAreReturned() throws Exception {
        ProjectQueryService service = service(Optional.of(new CodeKnowledgeSnapshot(PROJECT_ID, "snapshot-1", List.of(
                symbol("service", "com.example.Service", false),
                symbol("greet-1", "com.example.Service.greet", false),
                symbol("greet-2", "com.example.Service.greet", false),
                symbol("logger", "org.library.Logger", true),
                symbol("shared", "com.example.Shared", false),
                symbol("shared-external", "com.example.Shared", true)), List.of(), List.of())));

        assertEquals(List.of("service"), service.localSymbolIds("demo", "com.example.Service"));
        assertEquals(List.of("greet-1", "greet-2"), service.localSymbolIds("demo", "com.example.Service.greet"));
        assertEquals(List.of(), service.localSymbolIds("demo", "org.library.Logger"));
        assertEquals(List.of("shared"), service.localSymbolIds("demo", "com.example.Shared"));
        assertEquals(List.of(), service.localSymbolIds("demo", "com.example.service"));
        assertEquals(List.of(), service.localSymbolIds("demo", "Service"));
    }

    @Test
    void aProjectWithoutAnActiveSnapshotIsAnErrorNotAnUnknownName() {
        ProjectQueryService service = service(Optional.empty());

        assertThrows(IllegalStateException.class, () -> service.localSymbolIds("demo", "com.example.Service"));
    }

    private ProjectQueryService service(Optional<CodeKnowledgeSnapshot> active) {
        Optional<SnapshotReadView> view = active.map(snapshot -> SnapshotReadView.indexed(
                new SnapshotDescriptor(3, snapshot.snapshotId(), "fixture", "0".repeat(64),
                        snapshot.symbols().size(), 0, 0), snapshot));
        CodeKnowledgeSnapshotStore snapshots = (CodeKnowledgeSnapshotStore) Proxy.newProxyInstance(
                CodeKnowledgeSnapshotStore.class.getClassLoader(), new Class<?>[]{CodeKnowledgeSnapshotStore.class},
                (proxy, method, arguments) -> {
                    if ("loadActiveReadView".equals(method.getName())) return view;
                    throw new UnsupportedOperationException(method.getName());
                });
        return new ProjectQueryService(registry(), snapshots);
    }

    /** A registry of one project, answering only the reads that resolve a reference. */
    private ProjectRegistry registry() {
        RegisteredProject project = new RegisteredProject(PROJECT_ID, root, "demo", Optional.empty(), AT, AT);
        return (ProjectRegistry) Proxy.newProxyInstance(ProjectRegistry.class.getClassLoader(),
                new Class<?>[]{ProjectRegistry.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "listProjects" -> List.of(project);
                    case "findProject" -> Optional.of(project);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static Symbol symbol(String id, String qualifiedName, boolean external) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(), null,
                null, null, SymbolKind.METHOD, qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1),
                qualifiedName, null, "java", null, ResolutionStatus.RESOLVED,
                new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER), external, false, Set.of());
    }
}
