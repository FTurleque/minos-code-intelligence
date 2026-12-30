#!/usr/bin/env python3
"""Fail-closed static regression gate for the MND-01..MND-17 remediation campaign."""

from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from windows_launcher import assemble, is_assembled_launcher  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]


def read(relative: str) -> str:
    path = ROOT / relative
    if is_assembled_launcher(ROOT, relative):
        # Assert against the launcher the runtime actually writes, not a template.
        return assemble(ROOT, relative)
    if not path.is_file():
        raise RuntimeError(f"missing MND evidence file: {relative}")
    return path.read_text(encoding="utf-8")


def require(relative: str, text: str, *needles: str) -> None:
    for needle in needles:
        if needle not in text:
            raise RuntimeError(f"{relative}: missing MND invariant: {needle}")


def forbid(relative: str, text: str, *needles: str) -> None:
    for needle in needles:
        if needle in text:
            raise RuntimeError(f"{relative}: forbidden MND regression: {needle}")


def main() -> int:
    try:
        remote = read("minos-application/src/main/java/com/minos/application/remote/RemoteIndexingUseCase.java")
        remote_lease = read("minos-application/src/main/java/com/minos/application/remote/RemoteIndexLease.java")
        bounded_file_lease = read("minos-engine/src/main/java/com/minos/io/BoundedFileLease.java")
        linux = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxBubblewrapWorkerSandboxBackend.java")
        windows = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WindowsAppContainerWorkerSandboxBackend.java")
        windows_script = read("minos-runtime-local/src/main/resources/com/minos/runtime/local/windows-appcontainer-sandbox-v4.ps1")
        snapshots = read("minos-storage/src/main/java/com/minos/storage/local/store/FileSymbolSnapshotStore.java")
        retention = read("minos-storage/src/main/java/com/minos/storage/local/store/SnapshotRetentionService.java")
        runtime_codec = read("minos-application/src/main/java/com/minos/application/dynamic/RuntimeObservationEnvelopeCodec.java")
        graph_sidecar = read("minos-application/src/main/java/com/minos/program/analysis/FileProgramGraphProvider.java")
        hosted = read("minos-storage/src/main/java/com/minos/storage/local/store/FileHostedControlPlaneStore.java")
        local_storage = read("minos-storage/src/main/java/com/minos/storage/local/LocalStorageBackend.java")
        semantic_budget = read("minos-application/src/main/java/com/minos/application/semantic/SemanticIndexBudget.java")
        postgres = read("minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java")
        graph_service = read("minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java")
        fingerprints = read("minos-application/src/main/java/com/minos/program/analysis/FingerprintConstrainedJavaProgramGraphProvider.java")
        hybrid = read("minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java")
        corpus_cache = read("minos-application/src/main/java/com/minos/application/semantic/CorpusCache.java")
        polyglot = read("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager.java")
        discovery = read("minos-engine/src/main/java/com/minos/discovery/ProjectIgnorePolicy.java")
        plugins = read("minos-engine/src/main/java/com/minos/discovery/DefaultDiscoveryPlugins.java")
        registry = read("minos-storage/src/main/java/com/minos/storage/local/registry/InterProcessLocalProjectRegistry.java")
        managed = read("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java")
        coursier = read("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/CoursierLauncherInstallation.java")
        pinned = read("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/PinnedArtifactSource.java")
        mcp_server = read("minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java")

        require("RemoteIndexingUseCase.java", remote,
                "RemoteIndexLease.acquire(home, source.cacheKey())",
                "indexUnderSourceLease")
        require("RemoteIndexLease.java", remote_lease,
                "BoundedFileLease", "LOCK_STRIPES", "ACQUIRE_TIMEOUT", "BoundedFileLease.acquire")
        require("BoundedFileLease.java", bounded_file_lease,
                "FileLock", "tryLock()", "OverlappingFileLockException", "deadline")
        forbid("RemoteIndexLease.java", remote_lease, "channel.lock()")

        require("LinuxBubblewrapWorkerSandboxBackend.java", linux,
                "addReadOnlyFile", "managedRuntimeRoot", "LINUX_EXACT_FILE_BIND_FOR_EXTERNAL_PROVIDER_ARGUMENTS")
        forbid("LinuxBubblewrapWorkerSandboxBackend.java", linux,
               "Files.isDirectory(real) ? real : real.getParent()")
        require("WindowsAppContainerWorkerSandboxBackend.java", windows,
                "windows-appcontainer-sandbox-v4.ps1", 'appendList(lines, "readFile"', 'lines.add("recovery="')
        require("windows-appcontainer-sandbox-v4.ps1", windows_script,
                "Grant-AppContainerFile", "Recover-Stale", "Write-Recovery", "readFile")

        require("FileSymbolSnapshotStore.java", snapshots,
                "SnapshotProjectLease.acquire(storageRoot, snapshot.projectId())")
        require("SnapshotRetentionService.java", retention,
                "SnapshotProjectLease.acquire(repository.storageRoot(), projectId)")

        require("RuntimeObservationEnvelopeCodec.java", runtime_codec, "BoundedLineReader", "FixedTsv.splitExact")
        forbid("RuntimeObservationEnvelopeCodec.java", runtime_codec, 'split("\\t", -1)')
        require("FileProgramGraphProvider.java", graph_sidecar,
                "BoundedInputStream", "BoundedLineReader", "FixedTsv.splitExact")
        forbid("FileProgramGraphProvider.java", graph_sidecar, 'split("\\t", -1)')

        require("FileHostedControlPlaneStore.java", hosted, "ReentrantLock[] JVM_LOCKS", "BoundedFileLease.acquire")
        require("LocalStorageBackend.java", local_storage, "SerializedRuntimeObservationStore")

        require("SemanticIndexBudget.java", semantic_budget, "Double.BYTES")
        forbid("SemanticIndexBudget.java", semantic_budget, "Float.BYTES")

        require("PostgresCodeKnowledgeSnapshotStore.java", postgres,
                "activeMetadata(projectId)", "queryCache", "limits.maxQueryCacheWeightBytes()", "buildLocks")
        require("ProgramGraphService.java", graph_service,
                "WeightedLruCache<CacheKey, GraphEntry> cache", "evidenceWeight", "stringWeight", "maximumWeight")
        require("FingerprintConstrainedJavaProgramGraphProvider.java", fingerprints,
                "DEFAULT_MAX_FINGERPRINT_CACHE_WEIGHT_BYTES", "WeightedLruCache<UUID, CachedFingerprint> immutableFingerprintCache",
                "fingerprintCacheStats")
        require("HybridSearchService.java", hybrid,
                "DEFAULT_MAX_CORPUS_CACHE_WEIGHT_BYTES", "CorpusCache corpusCache", "MAX_QUERY_UTF8_BYTES")
        # The hybrid corpus and those of the search in the documents live in one weighted cache, under one ceiling.
        forbid("HybridSearchService.java", hybrid, "new WeightedLruCache")
        require("CorpusCache.java", corpus_cache,
                "WeightedLruCache<Key, Corpus> corpora", "DEFAULT_MAX_CORPUS_CACHE_WEIGHT_BYTES")

        require("ManagedPolyglotScipRuntimeManager.java", polyglot,
                "GOSUMDB", "sum.golang.org", "<clear/>", "INTEGRITY_MARKER", "directoryDigest")
        require("ProjectIgnorePolicy.java", discovery,
                "visibleFileNamesByRoot", "containsVisibleExtension", "scanVisibleFileNames")
        require("DefaultDiscoveryPlugins.java", plugins, "ignorePolicy.containsVisibleExtension")
        require("InterProcessLocalProjectRegistry.java", registry, "ReentrantLock[] JVM_LOCKS", "JVM_LOCK_STRIPES")
        forbid("InterProcessLocalProjectRegistry.java", registry, "ConcurrentMap<Path, ReentrantLock>")

        # D1: the pinned downloads (Coursier, Maven, Node, nupkg) go through PinnedArtifactSource, which streams the body
        # through a BoundedInputStream; each installer keeps the per-artifact byte ceiling it passes to it.
        require("ManagedScipProviderRuntimeManager.java", managed, "source().acquire(", "MAX_MAVEN_ARCHIVE_BYTES")
        require("CoursierLauncherInstallation.java", coursier,
                "MAX_COURSIER_ARCHIVE_BYTES", "artifactSource.acquire(",
                "artifact, archivePartial, MAX_COURSIER_ARCHIVE_BYTES")
        require("PinnedArtifactSource.java", pinned,
                "BodyHandlers.ofInputStream()", "BoundedInputStream", "maxBytes")
        forbid("ManagedScipProviderRuntimeManager.java", managed, "BodyHandlers.ofFile(archivePartial)")
        forbid("CoursierLauncherInstallation.java", coursier, "BodyHandlers.ofFile(archivePartial)")
        forbid("PinnedArtifactSource.java", pinned, "BodyHandlers.ofFile(", "BodyHandlers.ofByteArray(")

        require("MinosMcpServer.java", mcp_server,
                "MAX_INBOUND_MESSAGE_BYTES", "currentMessageBytes",
                "MCP inbound message exceeds byte limit")

        print("MND REMEDIATION INVARIANTS SUCCESS")
        return 0
    except Exception as exception:
        print(f"MND REMEDIATION INVARIANTS FAILED: {exception}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
