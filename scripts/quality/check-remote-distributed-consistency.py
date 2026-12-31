#!/usr/bin/env python3
"""Fail-closed structural gate for M25 remote and distributed indexing."""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import literal_gate  # noqa: E402 - after the script directory is added to the path

ROOT = Path(__file__).resolve().parents[2]
BASE = "b17631de59871848351a4139b12be6e0354989bc"


def read(relative: str) -> str:
    return literal_gate.read(relative)


def normalized(value: str) -> str:
    return re.sub(r"\s+", " ", value.replace("`", "").replace("*", "")).strip().casefold()


def require_facts(relative: str, text: str, *facts: str) -> None:
    missing = [fact for fact in facts if not literal_gate.contains(relative, text, fact, normalized)]
    if missing:
        raise literal_gate.GateFailure(f"{relative}: missing semantic facts: {', '.join(missing)}")


def require_pattern(relative: str, text: str, pattern: str, label: str) -> None:
    literal_gate.require_pattern(relative, text, pattern, f"{relative}: missing {label}", re.MULTILINE | re.DOTALL)


def forbid(relative: str, text: str, *values: str) -> None:
    present = [value for value in values if not literal_gate.lacks(relative, text, value, normalized)]
    if present:
        raise literal_gate.GateFailure(f"{relative}: forbidden facts present: {', '.join(present)}")


def check_remote_repository_sources() -> None:
    """Pinned remote revisions: request validation, bounded cache, clone without credentials leaking."""
    request = read("minos-engine/src/main/java/com/minos/remote/RemoteRepositoryRequest.java")
    cache_policy = read("minos-integration-git/src/main/java/com/minos/integration/git/RemoteRepositoryCachePolicy.java")
    materializer = read("minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteRepositoryMaterializer.java")
    clone_budget = read("minos-integration-git/src/main/java/com/minos/integration/git/RemoteCloneBudget.java")
    git_client = read("minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteGitClient.java")

    require_facts("RemoteRepositoryRequest.java", request,
                  'GITHUB("github.com")', 'GITLAB("gitlab.com")', '"https"',
                  "40-character Git SHA-1", "getRawUserInfo", "getRawQuery", "getRawFragment",
                  "refs/heads/", "refs/tags/", "FETCH_ONLY", "projectSubdirectory must stay inside")
    require_pattern("RemoteRepositoryRequest.java", request, r"\[0-9a-fA-F\]\{40\}", "full SHA-1 validation")
    forbid("RemoteRepositoryRequest.java", request, "http://", "ssh://", "git@")

    require_facts("RemoteRepositoryCachePolicy.java", cache_policy, "8", "10L * 1024L * 1024L * 1024L")
    require_facts("JGitRemoteRepositoryMaterializer.java", materializer,
                  "remote-cache", "BoundedFileLease", "expectedCommit", "WorkTreeState.CLEAN", "DurableAtomicFile.moveDirectory", "deleteCacheTree",
                  "new JGitRemoteGitClient", "new CloneBudget")
    require_facts("JGitRemoteGitClient.java", git_client,
                  "setCloneSubmodules(false)", "setDepth(1)", "credentials.clear",
                  "JGitCloneDeadline.configure", "CloneProgressMonitor")
    require_facts("RemoteCloneBudget.java", clone_budget,
                  "maxBytes", "maxFiles", "maxDirectories", "maxTraversalEntries", "cloneTimeout",
                  "Files.walkFileTree", "enforceTimeout")
    forbid("JGitRemoteRepositoryMaterializer.java", materializer,
           'setProperty("credential', "System.out", "System.err", "LOGGER", "logger")
    forbid("JGitRemoteGitClient.java", git_client,
           'setProperty("credential', "System.out", "System.err", "LOGGER", "logger")


OPENING_FILE = "minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java"
GIT_MAIN_SOURCES = "minos-integration-git/src/main/java"


# Other ways to open or create a JGit repository, matched across whitespace and line breaks.
OPENING_PATTERNS = (
    (r"\bGit\s*\.\s*(?:open|init|wrap)\s*\(", "Git.init("),
    (r"\bnew\s+(?:FileRepository|RepositoryBuilder)\b", "new FileRepository("),
    (r"(?<![A-Za-z])RepositoryCache(?![A-Za-z])", "RepositoryCache"),
)


def check_single_repository_opening() -> None:
    """A repository analysed or materialized by the Git adapter is opened by the trusted opening and nowhere else.

    The trusted opening checks the owner and sets every filter driver aside (SEC-0083). Every other main source of
    the module is read, so a file added later is covered; the opening itself is the one exemption, and it must
    still build the repository and expose both policies. The state of a work tree comes from WorkTreeState, which
    has limits, and never from the status of JGit.
    """
    require_facts("TrustedRepositoryOpening.java", read(OPENING_FILE),
                  "new FileRepositoryBuilder", "openContaining", "openExact", "FilterPolicy.EVERY_DRIVER",
                  "useJGitBuiltin")
    base = "minos-integration-git/src/main/java/com/minos/integration/git/"
    require_facts("GitIntelligenceService.java", read(base + "GitIntelligenceService.java"), "opening.openContaining",
                  "WorkTreeState.of(repository)", "SUBMODULES_NOT_ANALYSED")
    require_facts("JGitRemoteRepositoryMaterializer.java", read(base + "JGitRemoteRepositoryMaterializer.java"),
                  "opening.openExact", "WorkTreeState.of(repository)")
    require_facts("WorkTreeState.java", read(base + "WorkTreeState.java"), "IndexFileLimits.check(",
                  "BoundedWorkTreeIterator.of(", "FileMode.GITLINK")
    require_facts("JGitRemoteGitClient.java", read(base + "JGitRemoteGitClient.java"),
                  "setNoCheckout(true)", "opening.openExact")
    for path in sorted((ROOT / GIT_MAIN_SOURCES).rglob("*.java")):
        relative = path.relative_to(ROOT).as_posix()
        if relative != OPENING_FILE:
            text = read(relative)
            forbid(relative, text, "Git.open(", "new FileRepositoryBuilder")
            for pattern, witness in OPENING_PATTERNS:
                literal_gate.forbid_pattern(
                    relative, text, pattern,
                    f"{relative}: a repository is opened outside the trusted opening: {witness}", witness)
            literal_gate.forbid_pattern(
                relative, text, r"\.\s*status\s*\(\s*\)|\bIndexDiff\b",
                f"{relative}: the state of a work tree is read outside WorkTreeState and its limits", ".status()")


def check_distributed_worker_sources() -> None:
    """Verified worker artifacts: manifest, bundle store, isolated worker and the coordinator that checks both."""
    manifest = read("minos-engine/src/main/java/com/minos/remote/DistributedArtifactManifest.java")
    worker_contract = read("minos-engine/src/main/java/com/minos/remote/DistributedIndexing.java")
    artifact_policy = read("minos-runtime-local/src/main/java/com/minos/runtime/local/distributed/DistributedArtifactCachePolicy.java")
    artifact_limits = read("minos-engine/src/main/java/com/minos/orchestration/IndexArtifactLimits.java")
    artifact_store = read("minos-runtime-local/src/main/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStore.java")
    local_worker = read("minos-runtime-local/src/main/java/com/minos/runtime/local/LocalIsolatedIndexWorker.java")
    workspace_files = read("minos-runtime-local/src/main/java/com/minos/runtime/local/workspace/ProviderWorkspaceFiles.java")
    sandbox_backend = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WorkerSandboxBackend.java")
    ignore_rules = read("minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java")
    coordinator = read("minos-runtime-local/src/main/java/com/minos/runtime/local/distributed/DistributedIndexerExecutor.java")

    require_facts("DistributedIndexing.java", worker_contract,
                  "interface Worker", "WorkerRequest", "WorkerResponse", "DENY", "ALLOW",
                  "PROCESS_EPHEMERAL_WORKSPACE", "Ownership")
    require_facts("DistributedArtifactManifest.java", manifest,
                  "minos-distributed-artifact-v1", "minos-distributed-artifact-v2",
                  "projectRelativeRoot", "index.scip", "artifactSha256",
                  "networkDenyEnforced", "DENY network policy requires an enforced worker boundary",
                  "format v1 cannot carry a non-root projectRelativeRoot",
                  "NUL bytes", "must use '/' as the path separator")
    require_pattern("DistributedArtifactManifest.java", manifest, r"\[0-9a-f\]\{64\}", "lowercase SHA-256 validation")

    require_facts("DistributedArtifactCachePolicy.java", artifact_policy,
                  "32", "5L * 1024L * 1024L * 1024L", "IndexArtifactLimits.MAX_SCIP_ARTIFACT_BYTES")
    require_facts("IndexArtifactLimits.java", artifact_limits,
                  "MAX_SCIP_ARTIFACT_BYTES = 512L * 1024L * 1024L")
    require_facts("DistributedArtifactBundleStore.java", artifact_store,
                  "manifest.properties", "exactly manifest.properties and index.scip", "MAX_MANIFEST_BYTES",
                  "unsafe or duplicate entry", "artifact checksum", "maxArtifactBytes", "evict",
                  "decodeV1", "decodeV2", "projectRelativeRoot", "FORMAT_V2")
    require_facts("LocalIsolatedIndexWorker.java", local_worker,
                  "ProviderWorkspaceFiles.copyWorkspace", "ProviderWorkspaceFiles.deleteTree",
                  "supportsUntrustedCode", ".bundle-",
                  "FORMAT_V2", "portableScope", "projectRelativeRoot")
    require_facts("ProviderWorkspaceFiles.java", workspace_files,
                  "ProjectIgnoreRules.load", "isSymbolicLink", "deleteTree",
                  "ignoreRules.isHardIgnored", "ignoreRules.isIgnored",
                  "budget.accountTraversalEntry", "budget.accountBytes")
    require_facts("WorkerSandboxBackend.java", sandbox_backend,
                  "native worker cannot prove OS-level network denial", "supportsUntrustedCode")
    require_facts("ProjectIgnoreRules.java", ignore_rules,
                  '".git"', '".minos"', 'root.resolve(".minosignore")')
    require_facts("DistributedIndexerExecutor.java", coordinator,
                  "sourceRepository", "sourceCommit", "providerVersion", "workerId",
                  "networkDenyEnforced", "provenance does not match", "deleteIfExists(response.bundle())",
                  "projectRelativeRoot", "manifestScope", "portableScope")


def check_remote_indexing_wiring() -> None:
    """The application use case, the composition root, the CLI and the final-validation runners of remote indexing."""
    # AUD-ARC-02: the executor decorator is a parameter of the application indexing use case.
    autonomous = read("minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java")
    # AUD-ARC-01: the remote indexing is an application use case; the CLI converts and projects.
    remote_use_case = read("minos-application/src/main/java/com/minos/application/remote/RemoteIndexingUseCase.java")
    # A2 / ADR 0042: the concrete M25 wiring moved verbatim to the composition root (minos-bootstrap).
    remote_runtime = read("minos-bootstrap/src/main/java/com/minos/bootstrap/LocalRemoteIndexingRuntime.java")
    composition_root = read("minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java")
    remote_command = read("minos-cli/src/main/java/com/minos/cli/command/RemoteIndexCommand.java")
    cli = read("minos-cli/src/main/java/com/minos/cli/MinosCli.java")
    e2e = read("scripts/m25/run-remote-e2e.py")
    windows_runner = read("scripts/m25/run-final.ps1")
    linux_runner = read("scripts/m25/run-final.sh")

    require_facts("ProjectIndexingUseCase.java", autonomous, "executorDecorator", "UnaryOperator<IndexerExecutor>")
    require_facts("RemoteIndexingUseCase.java", remote_use_case,
                  "RemoteIndexingRuntime", "force", "verified artifact evidence")
    # ADR 0042: the facade builds the remote use case, the materializer then the runtime of the composition root.
    facade = read("minos-application/src/main/java/com/minos/application/MinosApplication.java")
    require_facts("MinosApplication.java", facade,
                  "compositionRoot.remoteRepositoryMaterializer(", "compositionRoot.remoteIndexingRuntime(")
    forbid("RemoteIndexingUseCase.java", remote_use_case, "import com.minos.application.MinosApplication")
    forbid("RemoteIndexingUseCase.java", remote_use_case,
           "import com.minos.runtime.local.distributed.DistributedArtifactBundleStore",
           "import com.minos.runtime.local.distributed.DistributedIndexerExecutor",
           "import com.minos.integration.git.JGitRemoteRepositoryMaterializer")
    require_facts("LocalRemoteIndexingRuntime.java", remote_runtime,
                  "new DistributedArtifactBundleStore(home)", "new DistributedIndexerExecutor(",
                  "new LocalIsolatedIndexWorker(", "WorkerSandboxBackends.selectForUntrustedCode(home)",
                  "\"untrustedCodeSandbox\"")
    require_facts("DefaultMinosApplicationComposer.java", composition_root,
                  "new JGitRemoteRepositoryMaterializer(home)", "LocalRemoteIndexingRuntime.production(home)")
    require_facts("RemoteIndexCommand.java", remote_command,
                  "remote materialize", "remote index", "--ref", "--commit", "--subdir",
                  "--credential-env", "--worker-network", "--provider", "--format")
    require_facts("MinosCli.java", cli, "RemoteIndexCommand.NAME", "remoteIndexCommand.run")
    require_facts("scripts/m25/run-remote-e2e.py", e2e,
                  "scip-go", "0.2.7", "cacheHit", "activeSnapshotId",
                  "artifactSha256", "bundleSha256", "M25 REMOTE INDEXING END-TO-END SUCCESS")
    require_facts("scripts/m25/run-final.ps1", windows_runner,
                  "ExpectedHead", "check-remote-distributed-consistency.py", "run-remote-e2e.py",
                  "M25 FINAL REMOTE DISTRIBUTED INDEXING VALIDATION SUCCESS")
    require_facts("scripts/m25/run-final.sh", linux_runner,
                  "EXPECTED_HEAD", "check-remote-distributed-consistency.py", "run-remote-e2e.py",
                  "M25 LINUX REMOTE DISTRIBUTED INDEXING VALIDATION SUCCESS")
    forbid("scripts/m25/run-final.ps1", windows_runner, "gh workflow", "gh run", "workflow_dispatch")
    forbid("scripts/m25/run-final.sh", linux_runner, "gh workflow", "gh run", "workflow_dispatch")


def check_tests() -> None:
    """The tests that carry each contract: their names and the cases they must hold."""
    tests = {
        "RemoteRepositoryRequestTest.java": read("minos-engine/src/test/java/com/minos/remote/RemoteRepositoryRequestTest.java"),
        "JGitRemoteRepositoryMaterializerTest.java": read("minos-integration-git/src/test/java/com/minos/integration/git/JGitRemoteRepositoryMaterializerTest.java"),
        "DistributedArtifactManifestTest.java": read("minos-engine/src/test/java/com/minos/remote/DistributedArtifactManifestTest.java"),
        "DistributedArtifactBundleStoreTest.java": read("minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java"),
        "LocalIsolatedIndexWorkerTest.java": read("minos-runtime-local/src/test/java/com/minos/runtime/local/LocalIsolatedIndexWorkerTest.java"),
        "ScopeSwapRejectionTest.java": read("minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/ScopeSwapRejectionTest.java"),
        "RemoteIndexCommandTest.java": read("minos-cli/src/test/java/com/minos/cli/command/RemoteIndexCommandTest.java"),
        "LocalRemoteIndexOperationsIntegrationTest.java": read("minos-cli/src/test/java/com/minos/cli/operations/LocalRemoteIndexOperationsIntegrationTest.java"),
    }
    require_facts("RemoteRepositoryRequestTest.java", tests["RemoteRepositoryRequestTest.java"],
                  "rejectsUnsafeHostsUrlsRefsPinsSubdirectoriesAndCredentialNames",
                  "token@github.com", "abc123", "../escape")
    require_facts("JGitRemoteRepositoryMaterializerTest.java", tests["JGitRemoteRepositoryMaterializerTest.java"],
                  "cache", "dirty", "evictsLeastRecentEntryAndRejectsUnexpectedCommitOrMissingSecret",
                  "super-secret-token", "MINOS_REMOTE_TOKEN_MISSING")
    require_facts("DistributedArtifactManifestTest.java", tests["DistributedArtifactManifestTest.java"],
                  "v1ManifestRejectsNonRootScope", "v2AcceptsNonRootScopeAndNormalizesDot",
                  "rejectsAbsoluteBackslashNulAndOverscopedPaths")
    require_facts("DistributedArtifactBundleStoreTest.java", tests["DistributedArtifactBundleStoreTest.java"],
                  "rejectsTamperingUnknownEntriesAndOversize", "../escape", "evictsOldestArtifact",
                  "differentScopesProduceDifferentCacheKeys", "rejectsTamperedScopeFieldInManifest",
                  "v1ManifestAlwaysDecodesAsRootScope")
    require_facts("LocalIsolatedIndexWorkerTest.java", tests["LocalIsolatedIndexWorkerTest.java"],
                  "FailsClosed", "WrongProvenance", "transport envelopes",
                  "workerPreservesProjectRelativeRootFromRequestInManifest")
    require_facts("ScopeSwapRejectionTest.java", tests["ScopeSwapRejectionTest.java"],
                  "bundleForModuleBIsRejectedWhenModuleARequested",
                  "bundleForModuleAIsRejectedWhenModuleBRequested",
                  "rootBundleIsRejectedWhenModuleRequested",
                  "moduleBundleIsRejectedWhenRootRequested",
                  "v1BundleIsRejectedForNonRootRequest",
                  "differentScopeRequestsNeverShareCacheKey",
                  "provenance")
    require_facts("RemoteIndexCommandTest.java", tests["RemoteIndexCommandTest.java"],
                  "SecretFree", "RequiresExplicitWorkerNetworkPolicy", "token@",
                  "rendersProjectRelativeRootInJsonAndTextOutput")
    require_facts("LocalRemoteIndexOperationsIntegrationTest.java", tests["LocalRemoteIndexOperationsIntegrationTest.java"],
                  "WorkerTransportStagingAndAtomicLocalSnapshot", "loadActiveKnowledge",
                  "projectRelativeRoot")


def check_documents() -> None:
    """The roadmap, the ADR and the user and developer guides state the same facts."""
    execution = read("docs/project/roadmap/M25_EXECUTION.md")
    adr = read("docs/project/history/adr/0033-immutable-remote-revisions-and-verified-worker-artifacts.md")
    user = read("docs/user/remote-indexing.md")
    developer = read("docs/developer/remote-distributed-indexing.md")
    for relative, document in (
        ("docs/project/roadmap/M25_EXECUTION.md", execution),
        ("docs/project/history/adr/0033-immutable-remote-revisions-and-verified-worker-artifacts.md", adr),
        ("docs/user/remote-indexing.md", user),
        ("docs/developer/remote-distributed-indexing.md", developer),
    ):
        require_facts(relative, document, "github.com", "gitlab.com", "SHA", "DENY", "fail-closed",
                      "minos-distributed-artifact-v1", "minos-distributed-artifact-v2",
                      "projectRelativeRoot", "provenance", "borné")
    require_facts("docs/project/roadmap/M25_EXECUTION.md", execution,
                  "#84", "CLOSED", "completed", "#85", "MERGED",
                  "b17631de59871848351a4139b12be6e0354989bc",
                  "fc395d189cf7fc5a0e06130210a3dc763fc48637",
                  "1a82f18115184606cbc13a9070b7cc78643ebb35", "M25-S9",
                  "M25 FINAL REMOTE DISTRIBUTED INDEXING VALIDATION SUCCESS",
                  "M25 LINUX REMOTE DISTRIBUTED INDEXING VALIDATION SUCCESS",
                  "M21-S2 / GitHub Actions reste strictement en pause jusqu’en août 2026")
    require_facts("docs/project/history/adr/0033-immutable-remote-revisions-and-verified-worker-artifacts.md", adr,
                  "Status: Accepted — final M25 dispositions recorded from exact-head Windows + Linux evidence.",
                  "PROCESS_EPHEMERAL_WORKSPACE", "ScipSymbolSnapshotImporter",
                  "QUALIFIED_WITH_CONSTRAINTS", "BLOCKED/NOT_RUN")


def evaluate() -> str:
    """Assert the facts of the gate; return its success message."""
    check_remote_repository_sources()
    check_single_repository_opening()
    check_distributed_worker_sources()
    check_remote_indexing_wiring()
    check_tests()
    check_documents()

    return "M25 REMOTE DISTRIBUTED CONSISTENCY SUCCESS"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=(__doc__ or "").splitlines()[0])
    parser.add_argument("--self-test", action="store_true",
                        help="refuse one in-memory mutation per asserted fact, then exit")
    if parser.parse_args(argv).self_test:
        return literal_gate.self_test(ROOT, evaluate, {})
    return literal_gate.run(ROOT, evaluate, "M25 REMOTE DISTRIBUTED CONSISTENCY FAILED")


if __name__ == "__main__":
    raise SystemExit(main())
