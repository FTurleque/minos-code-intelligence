package com.minos.bootstrap;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationComposer;
import com.minos.application.MinosApplicationComposers;
import com.minos.application.MinosApplicationTestAccess;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** ADR 0042: minos-bootstrap registers exactly one composition root, the one open() uses. */
class DefaultMinosApplicationComposerTest {

    @Test
    void theModuleRegistersExactlyOneCompositionRoot() {
        assertEquals(1, ServiceLoader.load(MinosApplicationComposer.class).stream().count());
        assertInstanceOf(DefaultMinosApplicationComposer.class, MinosApplicationComposers.resolve());
    }

    /**
     * An embedding host may run MINOS with a context class loader that does not see minos-bootstrap: the local
     * opening must not depend on that loader.
     */
    @Test
    void openDoesNotDependOnTheThreadContextClassLoader(@TempDir Path temp) throws Exception {
        ClassLoader previous = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader foreign = new URLClassLoader(new URL[0], ClassLoader.getPlatformClassLoader())) {
            Thread.currentThread().setContextClassLoader(foreign);
            try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
                assertEquals("local", application.storageBackendId());
            }
            assertInstanceOf(DefaultMinosApplicationComposer.class, MinosApplicationComposers.resolve());
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
        }
    }

    @Test
    void openComposesTheLocalApplicationThroughTheDiscoveredRoot(@TempDir Path temp) throws Exception {
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            assertEquals("local", application.storageBackendId());
        }
    }

    /** The resumable run markers the composition provides are those of the run directory. */
    @Test
    void resumableRunMarkersAreTheRunDirectoryMarkersOfTheHome(@TempDir Path temp) throws Exception {
        Path home = temp.resolve("home");
        java.util.UUID runId = java.util.UUID.fromString("0f0f0f0f-0000-4000-8000-000000000001");
        com.minos.orchestration.ResumableRunMarkers markers =
                new DefaultMinosApplicationComposer().resumableRunMarkers(home);
        com.minos.runtime.local.workspace.FileResumableRunMarkers files = new com.minos.runtime.local.workspace.FileResumableRunMarkers(home);

        assertEquals(java.util.Optional.of(files.runDirectory(runId)), markers.runDirectory(runId));
        try (MinosApplication application = MinosApplication.open(home)) {
            assertInstanceOf(RunDirectoryResumableRunMarkers.class,
                    MinosApplicationTestAccess.compositionRoot(application).resumableRunMarkers(application.home()));
        }
    }

    /** The projection cache is the file store of the home, created by no reading. */
    @Test
    void theProjectionStoreIsTheFileStoreOfTheHomeAndAReadingCreatesNothing(@TempDir Path temp) throws Exception {
        Path home = temp.resolve("home");
        com.minos.semantic.SemanticProjectionStore store =
                new DefaultMinosApplicationComposer().semanticProjectionStore(home);

        assertInstanceOf(com.minos.storage.local.store.FileSemanticProjectionStore.class, store);
        assertEquals(java.util.Optional.empty(), store.read("0f0f0f0f-0000-4000-8000-000000000001"));
        assertEquals(false, java.nio.file.Files.exists(home.resolve("semantic-projections")));
        try (MinosApplication application = MinosApplication.open(home)) {
            assertEquals(application.semanticProjectionService(), application.semanticProjectionService());
        }
    }

    /** The import history is the file store of the home, whatever the backend, and a reading creates nothing. */
    @Test
    void theImportHistoryStoreIsTheFileStoreOfTheHomeAndAReadingCreatesNothing(@TempDir Path temp) throws Exception {
        Path home = temp.resolve("home");
        com.minos.orchestration.IndexImportHistoryStore store =
                new DefaultMinosApplicationComposer().indexImportHistoryStore(home);

        assertInstanceOf(com.minos.storage.home.FileIndexImportHistoryStore.class, store);
        assertEquals(java.util.Optional.empty(), store.read(java.util.UUID.randomUUID()));
        assertEquals(false, java.nio.file.Files.exists(home.resolve("cli-index-history")));
    }

    /** The learned provider is the local Ollama client, with the defaults of the adapter when nothing is set. */
    @Test
    void theLearnedProviderIsOllamaWithItsDefaultsAndAnotherIdentifierIsNotSupplied() {
        DefaultMinosApplicationComposer composer = new DefaultMinosApplicationComposer();
        com.minos.application.semantic.EmbeddingProvider provider = composer.embeddingProvider(
                new MinosApplicationComposer.EmbeddingProviderSettings("ollama", "code-embed", 384,
                        java.util.Optional.empty(), java.util.Optional.empty(),
                        com.minos.domain.registry.ProjectPathMapping.RuntimeLocation.NATIVE)).orElseThrow();

        com.minos.application.semantic.OllamaEmbeddingProvider ollama =
                assertInstanceOf(com.minos.application.semantic.OllamaEmbeddingProvider.class, provider);
        assertEquals(com.minos.application.semantic.OllamaEmbeddingProvider.DEFAULT_ENDPOINT, ollama.endpoint());
        assertEquals("code-embed", ollama.modelId());
        assertEquals(384, ollama.dimensions());
        assertEquals(java.util.Optional.empty(), composer.embeddingProvider(
                new MinosApplicationComposer.EmbeddingProviderSettings("remote", "code-embed", 384,
                        java.util.Optional.empty(), java.util.Optional.empty(),
                        com.minos.domain.registry.ProjectPathMapping.RuntimeLocation.NATIVE)));
    }

    /** The completion keeps the given providers first and adds the Java analyser only beside the relationships. */
    @Test
    void theCompletionAddsTheJavaAnalyserBesideTheRelationshipsAndTheSidecarAlways(@TempDir Path temp)
            throws Exception {
        DefaultMinosApplicationComposer composer = new DefaultMinosApplicationComposer();
        com.minos.program.analysis.ProgramGraphProvider sidecar =
                new com.minos.program.analysis.FileProgramGraphProvider();

        assertEquals(java.util.List.of("minos-relationships", "minos-java-source-v1", "minos-program-sidecar-v1"),
                ids(composer.completeProgramGraphProviders(java.util.List.of(
                        new com.minos.program.analysis.RelationshipProgramGraphProvider()))));
        assertEquals(java.util.List.of("minos-program-sidecar-v1"),
                ids(composer.completeProgramGraphProviders(java.util.List.of(sidecar))));
        assertEquals(java.util.List.of("minos-relationships", "minos-java-source-v1"), ids(
                composer.programGraphProviders(
                        new com.minos.storage.local.incremental.FileProjectFingerprintSnapshotStore(temp))));
    }

    private static java.util.List<String> ids(java.util.List<com.minos.program.analysis.ProgramGraphProvider> list) {
        return list.stream().map(com.minos.program.analysis.ProgramGraphProvider::id).toList();
    }

    /** The production probe queries the real host; the "decision" cause follows the enumeration. */
    @Test
    void productionWorkerSandboxProbeAndCommandLocatorAreTheRealHostOnes(@TempDir Path temp) {
        Path home = temp.resolve("home");
        DefaultMinosApplicationComposer composer = new DefaultMinosApplicationComposer();
        com.minos.runtime.WorkerSandboxProbe probe = composer.workerSandboxProbe();
        com.minos.runtime.local.sandbox.WorkerSandboxBackend managedLocal =
                com.minos.runtime.local.sandbox.WorkerSandboxBackends.strongestAvailableForManagedLocalProvider(home);
        com.minos.runtime.local.sandbox.WorkerSandboxSelection untrusted =
                com.minos.runtime.local.sandbox.WorkerSandboxBackends.selectForUntrustedCode(home);

        assertEquals(new com.minos.runtime.WorkerSandboxProbe.ManagedLocalSandbox(
                managedLocal.id(), managedLocal.supportsManagedLocalProvider()), probe.managedLocalProvider(home));
        com.minos.runtime.WorkerSandboxProbe.UntrustedCodeSandbox assessed = probe.untrustedCode(home);
        assertEquals(untrusted.backend().id(), assessed.backendId());
        assertEquals(untrusted.supportsUntrustedCode(), assessed.supportsUntrustedCode());
        assertEquals(untrusted.cause().name(), assessed.cause());
        assertEquals(untrusted.rejectedBackendId(), assessed.rejectedBackendId());
        assertEquals(untrusted.rejectionReasons(), assessed.rejectionReasons());
        assertEquals(untrusted.supportsUntrustedCode() ? "" : untrusted.refusalReport(), assessed.refusalReport());
        assertEquals(com.minos.runtime.local.sandbox.WorkerSandboxSelection.Cause.REJECTED_BY_DECISION.name(),
                com.minos.runtime.WorkerSandboxProbe.CAUSE_REJECTED_BY_DECISION);
        assertEquals(com.minos.runtime.local.process.CommandLocator.find("java"), composer.hostCommandLocator().find("java"));
        assertEquals(com.minos.runtime.local.process.CommandLocator.invocation(Path.of("docker"), "version"),
                composer.hostCommandLocator().invocation(Path.of("docker"), "version"));
        assertEquals(java.util.Map.of("DOCKER_CONTEXT", "remote"), composer.hostCommandLocator().dockerClientEnvironment(
                java.util.Map.of("DOCKER_CONTEXT", "remote", "MINOS_HOME", "home", "UNRELATED", "value")));
    }

    @Test
    void hostedControlPlaneFactoriesAreTheFileStoreAndTheEnvironmentKeys(@TempDir Path temp) throws Exception {
        DefaultMinosApplicationComposer composer = new DefaultMinosApplicationComposer();
        com.minos.hosted.HostedTenantKeyProvider keys = composer.environmentHostedTenantKeyProvider();

        assertInstanceOf(com.minos.storage.local.store.EnvironmentHostedTenantKeyProvider.class, keys);
        assertInstanceOf(com.minos.storage.local.store.FileHostedControlPlaneStore.class,
                composer.hostedControlPlaneStore(temp.resolve("hosted"), keys));
    }

    /** The production path mapping is the file store of the home. */
    @Test
    void projectPathMappingsAreTheFileStoreOfTheHome(@TempDir Path temp) throws Exception {
        Path home = java.nio.file.Files.createDirectories(temp.resolve("home"));
        com.minos.domain.registry.ProjectPathMapping mapping = com.minos.domain.registry.ProjectPathMapping.singleRoot("N:/workspace-dev", "/workspace/projects");

        new DefaultMinosApplicationComposer().projectPathMappings(home).save(mapping);

        assertEquals(java.util.Optional.of(mapping), new com.minos.storage.home.ProjectPathMappingStore(home).loadOptional());
        assertInstanceOf(com.minos.storage.local.registry.LocalProjectPathMappings.class,
                new DefaultMinosApplicationComposer().projectPathMappings(home));
    }

    /** ADR SEC-0076: the Maven repository designated in minos.properties reaches the scip-java runtime manager. */
    @Test
    @org.junit.jupiter.api.condition.EnabledOnOs(org.junit.jupiter.api.condition.OS.LINUX)
    void theMavenRepositoryDesignatedInTheConfigurationReachesScipJava(@TempDir Path temp) throws Exception {
        Path home = temp.resolve("home");
        Path absent = temp.resolve("absent-repository");
        java.nio.file.Files.createDirectories(home.resolve("config"));
        java.nio.file.Files.writeString(home.resolve("config").resolve("minos.properties"),
                "minos.scip.java.maven-repository=" + absent + System.lineSeparator());

        java.util.List<String> diagnostics = new DefaultMinosApplicationComposer().providerRuntimeManager(home)
                .inspect("scip-java").diagnostics();

        org.junit.jupiter.api.Assertions.assertTrue(diagnostics.stream().anyMatch(diagnostic ->
                diagnostic.contains("minos.scip.java.maven-repository is refused")), diagnostics::toString);
        org.junit.jupiter.api.Assertions.assertTrue(diagnostics.stream().noneMatch(diagnostic ->
                diagnostic.contains(absent.toString())), diagnostics::toString);
    }

    /** An unreadable configuration is refused, never read as an absent designation. */
    @Test
    void anUnreadableConfigurationIsRefusedWhenTheRuntimeManagerIsComposed(@TempDir Path temp) throws Exception {
        Path home = temp.resolve("home");
        java.nio.file.Files.createDirectories(home.resolve("config").resolve("minos.properties"));

        DefaultMinosApplicationComposer composer = new DefaultMinosApplicationComposer();
        IllegalStateException refused = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> composer.providerRuntimeManager(home));

        assertEquals("MINOS runtime configuration cannot be read", refused.getMessage());
    }
}
