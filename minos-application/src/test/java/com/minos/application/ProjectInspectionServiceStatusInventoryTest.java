package com.minos.application;

import com.minos.discovery.DefaultDiscoveryPlugins;
import com.minos.discovery.ProjectDetector;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.domain.registry.DegradedEntry;
import com.minos.orchestration.IndexStateStore;
import com.minos.orchestration.ProjectIndexState;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.AccessDeniedException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The status inventory of the registry: the index state of every project, without walking a single repository. */
class ProjectInspectionServiceStatusInventoryTest {

    private static final Instant AT = Instant.parse("2026-12-25T08:00:00Z");
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);

    @TempDir
    Path root;

    @Test
    void theStatusInventoryListsTheProjectWithoutTheDiscoveryThatTheInventoryRuns() throws Exception {
        AtomicInteger discoveries = new AtomicInteger();
        ProjectInspectionService service = service(registry(List.of(project(FIRST)), List.of()), null, discoveries);

        ProjectInspectionService.Inventory statuses = service.statusInventory();

        ProjectInspectionService.ProjectView view = statuses.projects().getFirst();
        assertEquals(1, statuses.projects().size());
        assertEquals(FIRST.toString(), view.id());
        assertEquals("READY", view.indexState());
        assertEquals("snapshot", view.activeSnapshotId());
        assertTrue(view.rootAvailable());
        assertEquals(List.of(), view.languages());
        assertEquals(List.of(), statuses.degraded());
        assertEquals(0, discoveries.get(), "a status inventory must not walk a repository");

        // The same project degrades the inventory that does discover it: the counter and the failure are live.
        assertEquals("UNREADABLE", service.inventory().projects().getFirst().indexState());
        assertTrue(discoveries.get() > 0);
    }

    @Test
    void anUnreadableEntryAndAnUnreadableStateAreRowsInIdentifierOrder() throws Exception {
        DegradedEntry entry = DegradedEntry.of("0-damaged", "unreadable registry entry");
        ProjectInspectionService service = service(
                registry(List.of(project(SECOND), project(FIRST)), List.of(entry)), SECOND, new AtomicInteger());

        ProjectInspectionService.Inventory statuses = service.statusInventory();

        assertEquals(List.of("0-damaged", FIRST.toString(), SECOND.toString()).stream().sorted().toList(),
                statuses.projects().stream().map(ProjectInspectionService.ProjectView::id).toList());
        assertEquals(2, statuses.projects().stream().filter(view -> "UNREADABLE".equals(view.indexState())).count());
        assertEquals(2, statuses.degraded().size());
        assertTrue(statuses.degraded().contains(entry));
    }

    @Test
    void aRegistryThatCannotBeListedFailsTheStatusInventory() {
        IOException failure = new IOException("registry cannot be listed");
        ProjectInspectionService service = service(registry((proxy, method, arguments) -> {
            throw failure;
        }), null, new AtomicInteger());

        assertSame(failure, assertThrows(IOException.class, service::statusInventory));
    }

    private RegisteredProject project(UUID id) {
        return new RegisteredProject(id, root, "project-" + id.getLeastSignificantBits(), Optional.empty(), AT, AT);
    }

    private static ProjectInspectionService service(ProjectRegistry registry, UUID unreadable, AtomicInteger discoveries) {
        IndexStateStore states = (IndexStateStore) Proxy.newProxyInstance(IndexStateStore.class.getClassLoader(),
                new Class<?>[]{IndexStateStore.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "findProjectState" -> {
                        if (arguments[0].equals(unreadable)) throw new IllegalStateException("unreadable state");
                        yield Optional.<ProjectIndexState>empty();
                    }
                    case "listRuns" -> List.of();
                    default -> throw new AssertionError("a status inventory only reads: " + method.getName());
                });
        return new ProjectInspectionService(ImportHistoryStores.none(), registry,
                new ActiveSnapshotReadCostTest.CountingSnapshotStore(
                        new CodeKnowledgeSnapshot(FIRST, "snapshot", List.of(), List.of(), List.of())),
                states, failingDiscovery(discoveries), List.of());
    }

    private static ProjectRegistry registry(List<RegisteredProject> projects, List<DegradedEntry> unreadable) {
        return registry((proxy, method, arguments) -> {
            if ("inventory".equals(method.getName())) return new ProjectRegistry.Inventory(projects, unreadable);
            throw new UnsupportedOperationException(method.getName());
        });
    }

    private static ProjectRegistry registry(InvocationHandler handler) {
        return (ProjectRegistry) Proxy.newProxyInstance(ProjectRegistry.class.getClassLoader(),
                new Class<?>[]{ProjectRegistry.class}, handler);
    }

    /** A discovery that fails like a file walk over an unreadable directory, counting its calls. */
    private static ProjectDiscoveryService failingDiscovery(AtomicInteger calls) {
        List<ProjectDetector> detectors = new ArrayList<>(DefaultDiscoveryPlugins.projectDetectors());
        detectors.addFirst((projectRoot, directory, ignorePolicy) -> {
            calls.incrementAndGet();
            throw new UncheckedIOException(new AccessDeniedException("locked"));
        });
        return new ProjectDiscoveryService(detectors, DefaultDiscoveryPlugins.buildSystemDetectors(),
                DefaultDiscoveryPlugins.sourceRootDetectors(), DefaultDiscoveryPlugins.languageDetectors());
    }
}
