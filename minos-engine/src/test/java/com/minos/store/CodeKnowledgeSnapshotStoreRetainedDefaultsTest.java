package com.minos.store;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A store written before the retained snapshots could be read still answers for its active snapshot. */
class CodeKnowledgeSnapshotStoreRetainedDefaultsTest {

    private static final UUID PROJECT = UUID.randomUUID();
    private static final CodeKnowledgeSnapshot ACTIVE =
            new CodeKnowledgeSnapshot(PROJECT, "s3", List.of(), List.of(), List.of());

    @Test
    void theListHoldsTheActiveSnapshotOnly() throws IOException {
        assertEquals(List.of(new RetainedSnapshot("s3", Optional.empty(), true)),
                storeOf(Optional.of(ACTIVE)).retainedSnapshots(PROJECT));
    }

    @Test
    void aProjectWithoutAnActiveSnapshotRetainsNothing() throws IOException {
        CodeKnowledgeSnapshotStore store = storeOf(Optional.empty());

        assertEquals(List.of(), store.retainedSnapshots(PROJECT));
        assertEquals(Optional.empty(), store.readRetained(PROJECT, "s3", CodeKnowledgeSnapshot::snapshotId));
    }

    @Test
    void onlyTheActiveSnapshotIsRead() throws IOException {
        CodeKnowledgeSnapshotStore store = storeOf(Optional.of(ACTIVE));

        assertEquals(Optional.of(ACTIVE), store.readRetained(PROJECT, "s3", snapshot -> snapshot));
        assertEquals(Optional.empty(), store.readRetained(PROJECT, "s2", snapshot -> snapshot));
    }

    @Test
    void aRetainedSnapshotHasAnIdentifierAndADateOrNone() {
        assertThrows(IllegalArgumentException.class, () -> new RetainedSnapshot(" ", Optional.of(Instant.EPOCH), false));
        assertThrows(NullPointerException.class, () -> new RetainedSnapshot("s1", null, false));
    }

    /** Implements the load of the active snapshot and leaves every default of the port as it is. */
    private static CodeKnowledgeSnapshotStore storeOf(Optional<CodeKnowledgeSnapshot> active) {
        return (CodeKnowledgeSnapshotStore) Proxy.newProxyInstance(
                CodeKnowledgeSnapshotStoreRetainedDefaultsTest.class.getClassLoader(),
                new Class<?>[]{CodeKnowledgeSnapshotStore.class}, (proxy, method, arguments) -> {
                    if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, arguments);
                    if (method.getName().equals("loadActiveKnowledge")) return active;
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
