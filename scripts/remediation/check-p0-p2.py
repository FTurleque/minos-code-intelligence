#!/usr/bin/env python3
"""Static consistency gate for P0-P2 audit remediation."""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "quality"))
import mcp_catalogue  # noqa: E402 - after its directory is added to the path


def read(relative: str) -> str:
    path = ROOT / relative
    if not path.is_file():
        raise RuntimeError(f"missing required file: {relative}")
    return path.read_text(encoding="utf-8")


def require(relative: str, text: str, value: str) -> None:
    if value not in text:
        raise RuntimeError(f"{relative}: missing required evidence: {value}")


def forbid(relative: str, text: str, value: str) -> None:
    if value in text:
        raise RuntimeError(f"{relative}: forbidden stale construction: {value}")


def section(text: str, heading: str, next_heading: str | None = None) -> str:
    pattern = rf"(?ms)^### {re.escape(heading)}\s*$\n(.*?)"
    if next_heading is not None:
        pattern += rf"(?=^### {re.escape(next_heading)}\s*$)"
    else:
        pattern += r"(?=^## |\Z)"
    match = re.search(pattern, text)
    if not match:
        raise RuntimeError(f"cannot locate documentation section: {heading}")
    return match.group(1)


def forbid_production_sonar_suppressions() -> None:
    suppression = re.compile(r'@SuppressWarnings\(\s*(?:"java:S|\{[^}]*"java:S)', re.DOTALL)
    for module in ROOT.iterdir():
        source_root = module / "src" / "main" / "java"
        if not source_root.is_dir():
            continue
        for source in source_root.rglob("*.java"):
            text = source.read_text(encoding="utf-8")
            if suppression.search(text):
                raise RuntimeError(f"{source.relative_to(ROOT)}: production Sonar suppression is forbidden")
            if "breaks static taint-analysis tracking" in text or "break static taint-analysis tracking" in text:
                raise RuntimeError(f"{source.relative_to(ROOT)}: taint-analysis disruption is forbidden")


def forbid_postgres_connection_escape() -> None:
    source_root = ROOT / "minos-storage" / "src" / "main" / "java" / "com" / "minos" / "storage" / "postgresql"
    for source in source_root.rglob("*.java"):
        text = source.read_text(encoding="utf-8")
        if "connections.open()" in text:
            raise RuntimeError(f"{source.relative_to(ROOT)}: raw PostgreSQL connection ownership is forbidden")
    factory = read(
        "minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java"
    )
    if re.search(r"\bConnection\s+open\s*\(", factory):
        raise RuntimeError("PostgresConnectionFactory.java: Connection must not escape the factory lifecycle")


def forbid_root_cgroup_procs_delegation() -> None:
    """A MINOS delegatee must never durably own the ROOT cgroup.procs.

    cgroup v2 lets an unprivileged delegatee migrate a process only when it can write both the
    destination ``cgroup.procs`` and the ``cgroup.procs`` of the common ancestor of the source and
    destination cgroups. Granting the MINOS account write access to /sys/fs/cgroup/cgroup.procs
    therefore lets it migrate processes anywhere in the hierarchy -- including *out* of its own
    delegated subtree, defeating delegation containment. The one migration MINOS needs is performed
    while the provisioning helper is still privileged (``--attach-pid``), so no such grant is ever
    required.
    """
    ownership = re.compile(
        r"\b(chown|chgrp|chmod|setfacl)\b[^\n]*?/sys/fs/cgroup/cgroup\.procs"
    )
    scanned = 0
    for relative_root in ("scripts", ".github/workflows"):
        base = ROOT / relative_root
        if not base.is_dir():
            continue
        for candidate in base.rglob("*"):
            if not candidate.is_file() or candidate.suffix not in {".sh", ".yml", ".yaml", ".ps1", ".py"}:
                continue
            if candidate.name == "check-p0-p2.py":
                continue
            scanned += 1
            text = candidate.read_text(encoding="utf-8", errors="replace")
            match = ownership.search(text)
            if match:
                raise RuntimeError(
                    f"{candidate.relative_to(ROOT)}: granting the MINOS delegatee permissions on the "
                    f"root cgroup.procs is forbidden (delegation escape): {match.group(0).strip()}"
                )
    if scanned == 0:
        raise RuntimeError("root cgroup.procs delegation barrier scanned no provisioning files")


def require_contained_cgroup_delegation() -> None:
    """The provisioning helper must implement the contained delegation model."""
    provision = "scripts/deploy/provision-linux-sandbox-cgroup.sh"
    text = read(provision)
    require(provision, text, "--attach-pid")
    require(provision, text, "minos-controller")
    require(provision, text, "DELEGATION CONTAINMENT")
    # The CI helper only wraps it, so CI qualifies the very delegation operators run.
    ci_helper = "scripts/ci/delegate-linux-cgroup.sh"
    require(ci_helper, read(ci_helper), provision)
    # The workloads that actually exercise the qualified Linux sandbox must place their own shell
    # inside the delegated subtree, otherwise the cgroup path silently degrades to SKIPPED tests.
    for relative in (
        ".github/workflows/pr-ci.yml",
        ".github/workflows/historical-qualification.yml",
    ):
        require(relative, read(relative), "delegate-linux-cgroup.sh --attach-pid $$")


def require_post226_trust_boundaries() -> None:
    """Regression barriers for the complete audit performed after PR #226."""
    strong_owned = read(
        "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/StrongOwnedProcessExecutors.java"
    )
    command_locator = read("minos-runtime-local/src/main/java/com/minos/runtime/local/process/CommandLocator.java")
    private_storage = read("minos-engine/src/main/java/com/minos/io/PrivateLocalStorage.java")
    confined_opener = read("minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java")

    require("StrongOwnedProcessExecutors.java", strong_owned, "return planFactory.networkPolicy()")
    forbid("StrongOwnedProcessExecutors.java", strong_owned, "WorkerNetworkPolicy.ALLOW")
    require("CommandLocator.java", command_locator, "if (!directory.isAbsolute())")
    require("CommandLocator.java", command_locator, "directory = directory.toRealPath()")
    require("CommandLocator.java", command_locator,
            "Windows command processor must resolve to an existing absolute cmd.exe")
    require("PrivateLocalStorage.java", private_storage, "attributes.isOther()")
    require("ConfinedFileOpener.java", confined_opener, "attributes.isOther()")
    require("ConfinedFileOpener.java", confined_opener, "does <em>not</em> claim the same ancestor-identity proof")


def main() -> int:
    try:
        forbid_root_cgroup_procs_delegation()
        require_contained_cgroup_delegation()
        require_post226_trust_boundaries()
        application = read("minos-application/src/main/java/com/minos/application/MinosApplication.java")
        graph_service = read("minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java")
        fingerprint_provider = read(
            "minos-application/src/main/java/com/minos/program/analysis/"
            "FingerprintConstrainedJavaProgramGraphProvider.java"
        )
        application_test = read(
            "minos-bootstrap/src/test/java/com/minos/bootstrap/application/MinosApplicationTest.java"
        )
        api_test = read(
            "minos-api/src/test/java/com/minos/api/AdvancedCodeIntelligenceApiContractTest.java"
        )
        product_facts = read("scripts/docs/product-facts.py")
        generated_facts = read("docs/developer/generated/product-facts.md")
        architecture = read("scripts/architecture/check-module-boundaries.py")
        public_surfaces = read("docs/developer/public-surfaces.md")
        worker = read("minos-runtime-local/src/main/java/com/minos/runtime/local/LocalIsolatedIndexWorker.java")
        sandbox = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WorkerSandboxBackend.java")
        worker_test = read(
            "minos-runtime-local/src/test/java/com/minos/runtime/local/LocalIsolatedIndexWorkerTest.java"
        )
        hosted = read("minos-engine/src/main/java/com/minos/hosted/HostedControlPlaneService.java")
        hosted_auth = read("minos-engine/src/main/java/com/minos/hosted/HostedAuthorizationService.java")
        hosted_audit = read("minos-engine/src/main/java/com/minos/hosted/HostedAuditChain.java")
        hosted_test = read(
            "minos-engine/src/test/java/com/minos/hosted/HostedControlPlaneServiceTest.java"
        )
        c0_research = read("docs/project/research/code-intelligence-architecture-analysis.md")

        docker_transport = read("minos-app/src/main/java/com/minos/app/DockerMcpTransport.java")
        pg_connections = read(
            "minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java"
        )
        pg_migrator = read(
            "minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java"
        )
        pg_registry = read(
            "minos-storage/src/main/java/com/minos/storage/postgresql/project/PostgresProjectRegistry.java"
        )
        location = read("minos-domain/src/main/java/com/minos/domain/SymbolLocation.java")
        intellij_location = read(
            "minos-intellij/src/main/java/com/minos/intellij/navigation/MinosLocation.java"
        )
        file_snapshots = read(
            "minos-storage/src/main/java/com/minos/storage/local/store/FileSymbolSnapshotStore.java"
        )
        mcp_sources = mcp_catalogue.sources(read, ROOT)
        mcp_tools = mcp_sources[mcp_catalogue.TOOLS]
        mcp_server = read("minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java")
        intellij_settings = read(
            "minos-intellij/src/main/java/com/minos/intellij/settings/MinosSettingsState.java"
        )
        intellij_client = read(
            "minos-intellij/src/main/java/com/minos/intellij/protocol/MinosCliClient.java"
        )
        intellij_resolver = read(
            "minos-intellij/src/main/java/com/minos/intellij/protocol/MinosExecutableResolver.java"
        )
        intellij_launcher = read(
            "minos-intellij/src/main/java/com/minos/intellij/protocol/MinosStrongProcessLauncher.java"
        )
        provider_probe = read(
            "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/BoundedProviderSourceProbe.java"
        )
        scip_java = read(
            "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory.java"
        )
        jacoco_gate = read("scripts/quality/check-jacoco.py")

        composer = read("minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java")
        assembler = read("minos-application/src/main/java/com/minos/application/MinosApplicationAssembler.java")
        require("MinosApplicationAssembler.java", assembler,
                "composer.programGraphProviders(effectiveFingerprints)")
        require("DefaultMinosApplicationComposer.java", composer,
                "new FingerprintConstrainedJavaProgramGraphProvider(Objects.requireNonNull(fingerprints")
        require("ProgramGraphService.java", graph_service, "public CacheStats cacheStats()")
        require("FingerprintConstrainedJavaProgramGraphProvider.java", fingerprint_provider,
                "SOURCE_DIFFERS_FROM_SNAPSHOT_FINGERPRINT")
        require("MinosApplicationTest.java", application_test,
                "productionCompositionExposesM22CapabilitiesFromOpen")
        require("MinosApplicationTest.java", application_test, "MinosApplication.open")
        require("MinosApplicationTest.java", application_test,
                "ProgramGraphCapability.CONTROL_FLOW")
        require("AdvancedCodeIntelligenceApiContractTest.java", api_test,
                "new LocalAdvancedCodeIntelligenceApi(application)")
        require("AdvancedCodeIntelligenceApiContractTest.java", api_test,
                'graph.capabilities().contains("CONTROL_FLOW")')
        require("AdvancedCodeIntelligenceApiContractTest.java", api_test,
                'graph.capabilities().contains("LOCAL_DATA_FLOW")')
        require("AdvancedCodeIntelligenceApiContractTest.java", api_test,
                '"minos-java-source-v1".equals(edge.providerId())')
        forbid("AdvancedCodeIntelligenceApiContractTest.java", api_test,
               "edge.origin().providerId()")

        require("product-facts.py", product_facts, "qualified_descriptor_methods")
        require("product-facts.py", product_facts,
                'qualified provider catalog must expose 7 providers')
        forbid("product-facts.py", product_facts,
               '("scipJava", "scipTypeScript", "scipPython")')
        provider_headings = re.findall(r"^### `([^`]+)`", generated_facts, re.MULTILINE)
        if provider_headings != [
            "scip-java", "scip-typescript", "scip-python", "scip-clang",
            "scip-dotnet", "scip-go", "rust-analyzer-scip"
        ]:
            raise RuntimeError(f"generated facts expose unexpected provider catalog: {provider_headings}")

        require("check-module-boundaries.py", architecture, "ALLOWED_DEPENDENCIES")
        require("check-module-boundaries.py", architecture, "internal Maven dependency cycle")
        require("check-module-boundaries.py", architecture, "dependencyPolicy=explicit-v1")

        m26 = section(public_surfaces, "M26 — runtime et dynamique",
                      "M27 — team / hosted control plane")
        m27 = section(public_surfaces, "M27 — team / hosted control plane")
        require("public-surfaces.md M26", m26, "minos_runtime_sessions")
        forbid("public-surfaces.md M26", m26, "minos_team_")
        require("public-surfaces.md M27", m27, "minos_team_tenant")
        require("public-surfaces.md M27", m27, "MINOS_TEAM_TOKEN")

        require("WorkerSandboxBackend.java", sandbox, "NetworkGuarantee.OS_ENFORCED")
        require("WorkerSandboxBackend.java", sandbox,
                "native worker cannot prove OS-level network denial")
        require("LocalIsolatedIndexWorker.java", worker, "WorkerSandboxBackend sandboxBackend")
        forbid("LocalIsolatedIndexWorker.java", worker, "boolean networkDenyEnforced")
        require("LocalIsolatedIndexWorkerTest.java", worker_test,
                "denyIsAcceptedOnlyThroughAnOsEnforcedBackend")

        if len(hosted.splitlines()) >= 500:
            raise RuntimeError("HostedControlPlaneService remains an oversized >=500-line hotspot")
        require("HostedAuthorizationService.java", hosted_auth, "authorizeMutation")
        require("HostedAuditChain.java", hosted_audit, "hosted audit event authentication failed")
        require("HostedControlPlaneServiceTest.java", hosted_test,
                "rejectsPersistedAuditEventWithInvalidHmac")

        for disposition in ("ADOPTER", "ADAPTER", "REJETER", "DIFFÉRER"):
            require("code-intelligence-architecture-analysis.md", c0_research, disposition)
        require("code-intelligence-architecture-analysis.md", c0_research, "issue #2")

        # Current complete-audit P2 regression barriers.
        forbid_production_sonar_suppressions()
        forbid_postgres_connection_escape()
        # A2 / ADR 0042: the Docker transport reaches the host command locator through its port; the
        # production implementation, wired by minos-bootstrap, is still CommandLocator itself.
        require("DockerMcpTransport.java", docker_transport, "hostCommandLocator().find(\"docker\")")
        require("DockerMcpTransport.java", docker_transport, "hostCommandLocator().invocation(")
        forbid("DockerMcpTransport.java", docker_transport, "import com.minos.runtime.local.process.CommandLocator;")
        host_commands = read("minos-bootstrap/src/main/java/com/minos/bootstrap/LocalHostCommandLocator.java")
        require("LocalHostCommandLocator.java", host_commands, "CommandLocator.find(command)")
        require("LocalHostCommandLocator.java", host_commands, "CommandLocator.invocation(executable, arguments)")
        require("DockerMcpTransport.java", docker_transport, "MAX_PROBE_OUTPUT_BYTES")
        require("PostgresConnectionFactory.java", pg_connections,
                'properties.setProperty("currentSchema", schema + ",public")')
        require("PostgresConnectionFactory.java", pg_connections, "withConnection(ConnectionWork<T> work)")
        forbid("PostgresConnectionFactory.java", pg_connections, "set_config('search_path'")
        require("PostgresSchemaMigrator.java", pg_migrator, "enquoteIdentifier")
        require("PostgresProjectRegistry.java", pg_registry,
                "LEFT JOIN projects p ON p.workspace_id=w.id")
        forbid("PostgresProjectRegistry.java", pg_registry, "projectIds(UUID workspaceId)")
        require("SymbolLocation.java", location, "startLine == endLine && endColumn < startColumn")
        require("MinosLocation.java", intellij_location, "startColumn must not be negative")
        require("ProgramGraphService.java", graph_service, "ReentrantLock[] buildLocks")
        require("ProgramGraphService.java", graph_service, "buildLock.lock()")
        require("ProgramGraphService.java", graph_service, "buildLock.unlock()")
        forbid("ProgramGraphService.java", graph_service, "synchronized (buildLock(")
        require("FileSymbolSnapshotStore.java", file_snapshots, "ReentrantLock[] buildLocks")
        require("FileSymbolSnapshotStore.java", file_snapshots, "buildLock.lock()")
        require("FileSymbolSnapshotStore.java", file_snapshots, "buildLock.unlock()")
        forbid("FileSymbolSnapshotStore.java", file_snapshots, "synchronized (buildLock(")
        require("MinosMcpTools.java", mcp_tools, "error: MINOS tool execution failed")
        for relative, source in mcp_sources.items():
            forbid(relative, source, "effective.getMessage()")
        forbid("MinosMcpServer.java", mcp_server,
               '"error: MINOS MCP bootstrap failed: "')

        # Post-#225 IntelliJ launcher and provider traversal trust-boundary barriers.
        require("MinosSettingsState.java", intellij_settings, "@Service(Service.Level.APP)")
        forbid("MinosSettingsState.java", intellij_settings, "@Service(Service.Level.PROJECT)")
        require("MinosCliClient.java", intellij_client,
                "MinosExecutableResolver.resolve(settings.executable, osName)")
        forbid("MinosCliClient.java", intellij_client,
               "MinosCommandLine.build(settings.executable")
        require("MinosExecutableResolver.java", intellij_resolver,
                "relative MINOS executable paths are forbidden")
        require("MinosExecutableResolver.java", intellij_resolver,
                "if (!directory.isAbsolute())")
        require("MinosExecutableResolver.java", intellij_resolver,
                "Empty PATH elements mean the current working directory")
        require("MinosStrongProcessLauncher.java", intellij_launcher, "attributes.isOther()")
        require("BoundedProviderSourceProbe.java", provider_probe,
                "FileTreeOperations.isRecursableDirectory(attributes)")
        require("ScipJavaProcessPlanFactory.java", scip_java,
                "ConfinedFileOpener.openConfinedRegularFile(sourceRoot, relative)")
        require("ScipJavaProcessPlanFactory.java", scip_java,
                "FileTreeOperations.deleteRecursively(workspace)")
        require("check-jacoco.py", jacoco_gate,
                '"com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory": {"line": 0.72, "branch": 0.62}')
        require("check-jacoco.py", jacoco_gate,
                '"com/minos/adapter/scip/runtime/plan/BoundedProviderSourceProbe": {"line": 0.55, "branch": 0.35}')

        print("P0-P2 AUDIT REMEDIATION CONSISTENCY SUCCESS")
        return 0
    except Exception as exception:
        print(f"P0-P2 AUDIT REMEDIATION CONSISTENCY FAILED: {exception}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
