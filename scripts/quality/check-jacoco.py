#!/usr/bin/env python3
"""Targeted JaCoCo gates for critical MINOS responsibilities through M30."""
from __future__ import annotations

import argparse
import importlib
import json
import sys
from pathlib import Path
import xml.etree.ElementTree as ET
sys.path.insert(0, str(Path(__file__).resolve().parent))
gate_cli = importlib.import_module("gate_cli")
mcp_catalogue = importlib.import_module("mcp_catalogue")
SCOPES = {
    # AUD-TST-01: the whole product, floored per system. com/minos/app/ is left out by name: the aggregate report does
    # not carry minos-app's own tests (m29-backend-routing reads minos-app's report instead). Measured on the
    # pr-ci.yml runs 38719668720 (develop 83dd1fbb) and 38697957273 (develop ae7b02b0), 2026-10-15, aggregate report of each system: Linux line 0.865 / branch 0.716, Windows line 0.834 / branch 0.698 (classes of the other system at 0,
    # PostgreSQL skipped on Windows). Floor = measure minus 2 points, raised at each sprint closure, never lowered
    # without a reason written in the SUIVI.md of the audit in progress (docs/project/audits/).
    "global": {
        "prefixes": ("com/minos/",),
        "exclusions": ("com/minos/app/",),
        "line": {"linux": 0.84, "windows": 0.81},
        "branch": {"linux": 0.69, "windows": 0.67},
    },
    # AUD-TST-02: the binary codec and the persisted state of the local store, measured identically on both systems
    # (pr-ci.yml runs 38719668720 (develop 83dd1fbb) and 38697957273 (develop ae7b02b0), 2026-10-15, aggregate report of each system): line 0.912, branch 0.758. Floor = measure minus 2 points.
    # AUD-TST-01 (audit of 2026-11-15): QueryViewMemoryBudget joins the scope with a class floor. Scope measured with it
    # on pr-ci.yml run 43650742311 (main 89be3fb4, 2026-11-14), aggregate report of each system: Linux line 0.924 /
    # branch 0.797, Windows 0.924 / 0.798; the floor of the scope is kept. QueryViewMemoryBudget: 115/122 lines
    # (0.943), 59/68 branches (0.868) on both systems; class floor = measure minus about 5 points.
    # AUD-ARC-09 (audit of 2026-11-15): the snapshot codec is split by responsibility; each class has a class floor
    # (measure minus about 5 points), measured on Windows, JDK 21, minos-storage module report of 2026-11-18:
    # SnapshotEntityCodec 231/243 lines (0.951), 45/53 branches (0.849); SnapshotInput 44/47 (0.936), 22/26 (0.846);
    # SnapshotEncodingSink 31/31, 8/8; SnapshotStringEncoding 22/23 (0.957), 13/14 (0.929). The five classes of the
    # codec cover 497/532 lines and 123/143 branches.
    "storage-codec-and-state": {
        "prefixes": (
            "com/minos/storage/codec/SnapshotBinaryCodecSupport", "com/minos/storage/codec/SnapshotBinaryPrimitives",
            "com/minos/storage/codec/SnapshotEntityCodec", "com/minos/storage/codec/SnapshotInput",
            "com/minos/storage/codec/SnapshotEncodingSink", "com/minos/storage/codec/SnapshotStringEncoding",
            "com/minos/storage/local/orchestration/FileIndexStateStore",
            "com/minos/storage/local/incremental/FileProjectFingerprintSnapshotStore",
            "com/minos/storage/local/registry/LocalProjectRegistry",
            "com/minos/storage/codec/QueryViewMemoryBudget",
        ),
        "line": 0.89, "branch": 0.73,
        "prefixMinimums": {
            "com/minos/storage/codec/QueryViewMemoryBudget": {"line": 0.89, "branch": 0.81},
            "com/minos/storage/codec/SnapshotEntityCodec": {"line": 0.90, "branch": 0.80},
            "com/minos/storage/codec/SnapshotInput": {"line": 0.88, "branch": 0.80},
            "com/minos/storage/codec/SnapshotEncodingSink": {"line": 0.95, "branch": 0.95},
            "com/minos/storage/codec/SnapshotStringEncoding": {"line": 0.90, "branch": 0.88},
        },
    },
    # AUD-TST-01 (audit of 2026-11-15): the semantic explorer module and the corpus service behind its routes. Measured
    # on pr-ci.yml run 43650742311 (main 89be3fb4, 2026-11-14), aggregate report of each system, identical on both:
    # line 0.950 (958/1008), branch 0.882 (456/517). Floor = measure minus 2 points. The three classes that decide to
    # serve a request are floored by class (measure minus about 5 points): RequestGuard 26/26 lines, 18/18 branches;
    # SessionToken 13/13, 4/4; ListeningPolicy 23/28 (0.821), 24/24.
    "explorer-surface": {
        "prefixes": (
            "com/minos/explorer/", "com/minos/explorer/RequestGuard", "com/minos/explorer/SessionToken",
            "com/minos/explorer/ListeningPolicy", "com/minos/application/semantic/SemanticCorpusQueryService",
            "com/minos/application/semantic/SemanticIndexBudget",
        ),
        "line": 0.93, "branch": 0.86,
        "prefixMinimums": {
            "com/minos/explorer/RequestGuard": {"line": 0.95, "branch": 0.95},
            "com/minos/explorer/SessionToken": {"line": 0.95, "branch": 0.95},
            "com/minos/explorer/ListeningPolicy": {"line": 0.77, "branch": 0.95},
        },
    },
    # AUD-TST-01 (audit of 2026-11-15): the WSL2 indexing lane, whose tests are partly restricted to one system. Measured
    # on pr-ci.yml run 43650742311 (main 89be3fb4, 2026-11-14), aggregate report of each system: Linux line 0.941
    # (822/874) / branch 0.847 (365/431), Windows 0.922 (806/874) / 0.833 (359/431). Floor = measure minus 2 points,
    # per system.
    "wsl-lane": {
        "prefixes": (
            "com/minos/runtime/local/wsl/", "com/minos/bootstrap/LocalWsl", "com/minos/application/Wsl",
            "com/minos/cli/WslWorkerLaunch",
        ),
        "line": {"linux": 0.92, "windows": 0.90},
        "branch": {"linux": 0.82, "windows": 0.81},
    },
    # AUD-TST-01 (audit of 2026-11-15): the 2D projection of the semantic corpus, from computation to command. Measured
    # on pr-ci.yml run 43650742311 (main 89be3fb4, 2026-11-14), aggregate report of each system, identical on both:
    # line 0.979 (654/668), branch 0.887 (236/266). Floor = measure minus 2 points.
    "semantic-projection": {
        "prefixes": (
            "com/minos/application/semantic/PrincipalAxes", "com/minos/application/semantic/ProjectionPreparation",
            "com/minos/application/semantic/SemanticProjectionService",
            "com/minos/storage/local/store/FileSemanticProjectionStore",
            "com/minos/cli/command/SemanticProjectionCommand", "com/minos/semantic/SemanticProjection",
        ),
        "line": 0.95, "branch": 0.86,
    },
    # AUD-TST-30 (audit of 2026-12-27): the changes since the indexing, from the freshness of the snapshot to the impact
    # command. Measured on pr-ci.yml run 52184076518 (main 010973bb, 2026-12-28), aggregate report of each system,
    # identical on both: line 0.996 (277/278), branch 0.944 (117/124). Floor = measure minus 2 points.
    "snapshot-change-analysis": {
        "prefixes": (
            "com/minos/application/SnapshotFreshness", "com/minos/impact/ChangeImpact",
            "com/minos/output/SnapshotFreshnessRenderer", "com/minos/output/ChangeImpactResultRenderer",
            "com/minos/cli/command/ChangeImpactCommand",
        ),
        "line": 0.97, "branch": 0.92,
    },
    # AUD-TST-30: the architecture rules and the centrality, from the reading of the rules file to the commands. Same
    # run, identical on both systems: line 0.988 (424/429), branch 0.993 (133/134). Floor = measure minus 2 points.
    # ArchitectureRulesReader reads a file of the operator: 83/87 lines (0.954), 48/48 branches; class floor = measure
    # minus about 5 points.
    "architecture-rules": {
        "prefixes": (
            "com/minos/architecture/ArchitectureRule", "com/minos/architecture/ArchitectureRulesReader",
            "com/minos/architecture/ArchitectureCheckReport", "com/minos/architecture/ArchitectureViolation",
            "com/minos/architecture/ModuleCycles", "com/minos/application/ProjectHotspot",
            "com/minos/output/ArchitectureCheckResultRenderer", "com/minos/output/HotspotResultRenderer",
            "com/minos/cli/command/ArchitectureCheckCommand", "com/minos/cli/command/HotspotsCommand",
        ),
        "line": 0.96, "branch": 0.97,
        "prefixMinimums": {
            "com/minos/architecture/ArchitectureRulesReader": {"line": 0.90, "branch": 0.95},
        },
    },
    # AUD-TST-30: the rendering of the Git activity and the mask of its identities. Same run, identical on both systems:
    # line 1.000 (70/70), branch 0.969 (31/32). Floor = measure minus 2 points for the lines, minus one whole branch for
    # the branches, as one of 32 weighs 3 points. IdentityMask: 20/20 lines, 21/22 branches (0.955); class floor =
    # measure minus about 5 points.
    "git-activity-rendering": {
        "prefixes": ("com/minos/output/GitActivityRenderer", "com/minos/output/IdentityMask"),
        "line": 0.98, "branch": 0.93,
        "prefixMinimums": {
            "com/minos/output/IdentityMask": {"line": 0.95, "branch": 0.90},
        },
    },
    # AUD-TST-02: the confined I/O primitives (42 classes with their inner ones in the minos-engine report of
    # 2026-10-29, Windows line 0.829 / branch 0.732). Measures that set the floor: Linux line 0.801 / branch 0.701,
    # Windows 0.814 / 0.717 (pr-ci.yml runs 38719668720 (develop 83dd1fbb) and 38697957273 (develop ae7b02b0), 2026-10-15, aggregate report of each system). Floor = the lower measure minus 2 points. LeaseDeadline (0.812 / 0.750 on
    # Windows before it had a test of its own) is floored by class: 32/32 lines, 15/16 branches with LeaseDeadlineTest
    # alone on Windows; floor = measure minus about 5 points.
    "confined-io-primitives": {
        "prefixes": ("com/minos/io/", "com/minos/io/LeaseDeadline"),
        "line": 0.78, "branch": 0.68,
        "prefixMinimums": {
            "com/minos/io/LeaseDeadline": {"line": 0.95, "branch": 0.85},
        },
    },
    # AUD-TST-02: the retention of run directories (common code), Linux 0.913 / 0.843, Windows 0.898 / 0.843
    # (pr-ci.yml runs 38719668720 (develop 83dd1fbb) and 38697957273 (develop ae7b02b0), 2026-10-15, aggregate report of each system). Floor = the lower measure minus 2 points.
    "run-directory-retention": {
        "prefixes": ("com/minos/runtime/local/workspace/RunDirectoryRetention",),
        "line": 0.87, "branch": 0.82,
    },
    # SH-08 / AUD-ARC-05: the icacls launcher and the Windows platform access control of private storage. Linux line
    # 0.865 / branch 0.893, Windows 0.952 / 0.839 (pr-ci.yml run 40219944047, head 465f3bb7, 2026-10-25, module report
    # of minos-runtime-local on each system; the aggregate report adds the callers of other modules). Floor = the
    # lower measure minus 2 points.
    "platform-access-control": {
        "prefixes": ("com/minos/runtime/local/acl/",),
        "line": 0.84, "branch": 0.81,
    },
    "domain-invariants": {"prefixes": ("com/minos/domain/",), "line": 0.80, "branch": 0.60},
    "persistence-cache-indexes": {
        "prefixes": (
            "com/minos/storage/local/store/FileSymbolSnapshotStore", "com/minos/storage/local/store/ActiveSnapshotRepository",
            "com/minos/storage/codec/SnapshotCodec", "com/minos/storage/codec/SnapshotIntegrityService",
            "com/minos/store/InMemoryCodeKnowledgeStore", "com/minos/store/SnapshotQueryView",
            "com/minos/store/SnapshotReadView", "com/minos/store/CodeKnowledgeReader",
        ), "line": 0.50, "branch": 0.35,
    },
    "project-resolution": {"prefixes": ("com/minos/application/resolution/ProjectResolver",), "line": 0.70, "branch": 0.50},
    "public-api": {"prefixes": ("com/minos/api/",), "line": 0.60, "branch": 0.35},
    "mcp-mapping": {"prefixes": ("com/minos/mcp/",), "line": 0.55, "branch": 0.40},
    "program-graph-analysis": {
        "prefixes": (
            "com/minos/program/analysis/ProgramGraphService", "com/minos/program/analysis/ProgramGraphComposer",
            "com/minos/program/analysis/RelationshipProgramGraphProvider", "com/minos/program/analysis/FileProgramGraphProvider",
            "com/minos/program/analysis/ProgramGraphEvaluator",
        ), "line": 0.50, "branch": 0.30,
    },
    "java-advanced-provider": {
        "prefixes": (
            "com/minos/program/analysis/JavaSourceProgramGraphProvider", "com/minos/program/analysis/JavaSourceWorkspace",
            "com/minos/program/analysis/JavaAstParser", "com/minos/program/analysis/JavaAstSupport",
            "com/minos/program/analysis/JavaProgramModel", "com/minos/program/analysis/JavaSecurityRules",
            "com/minos/program/analysis/JavaProgramGraphContext", "com/minos/program/analysis/JavaDefUseAnalyzer",
            "com/minos/program/analysis/JavaControlFlowAnalyzer", "com/minos/program/analysis/JavaInterproceduralFlowResolver",
            "com/minos/program/analysis/JavaTaintAnalyzer", "com/minos/program/analysis/JavaProgramGraphAssembler",
            "com/minos/program/analysis/JavaProgramGraphEngine", "com/minos/program/analysis/FingerprintConstrainedJavaProgramGraphProvider",
        ), "line": 0.65, "branch": 0.45,
    },
    "advanced-impact-security": {
        "prefixes": ("com/minos/program/analysis/AdvancedImpactService", "com/minos/program/analysis/SecurityAnalysisService"),
        "line": 0.47, "branch": 0.27,
    },
    "semantic-vector-store": {"prefixes": ("com/minos/storage/local/store/FileSemanticVectorStore",), "line": 0.45, "branch": 0.20},
    "semantic-learned-provider": {"prefixes": ("com/minos/application/semantic/OllamaEmbeddingProvider",), "line": 0.52, "branch": 0.32},
    "semantic-hybrid-retrieval": {
        "prefixes": (
            "com/minos/application/semantic/SemanticDocumentFactory", "com/minos/application/semantic/SemanticIndexService",
            "com/minos/application/semantic/SemanticSearchService", "com/minos/application/semantic/HybridSearchService",
            "com/minos/application/semantic/HybridContextBuilder", "com/minos/application/semantic/LexicalCorpus",
            "com/minos/application/semantic/LexicalTextReader",
            # The search in the documents, and the cache both searches share.
            "com/minos/application/semantic/CorpusCache", "com/minos/application/semantic/DocumentSearchService",
            "com/minos/application/semantic/DocumentSections",
            "com/minos/source/DocumentAdmission", "com/minos/source/DocumentScope",
        ), "line": 0.50, "branch": 0.30,
        "prefixMinimums": {
            # What the search in the documents may open, nested classes included, measured on Windows only, module
            # reports (2026-12-30): DocumentAdmission 19/19 lines, 24/24 branches; DocumentSearchService 155/158
            # (0.981), 55/58 (0.948). Floor = measure minus about 5 points.
            "com/minos/source/DocumentAdmission": {"line": 0.95, "branch": 0.95},
            "com/minos/application/semantic/DocumentSearchService": {"line": 0.93, "branch": 0.89},
        },
    },
    "advanced-public-api": {
        "prefixes": (
            "com/minos/api/AdvancedCodeIntelligenceApi", "com/minos/api/LocalAdvancedCodeIntelligenceApi",
            "com/minos/api/SemanticCodeIntelligenceApi", "com/minos/api/LocalSemanticCodeIntelligenceApi",
            "com/minos/api/DocumentSearchApi", "com/minos/api/LocalDocumentSearchApi",
        ), "line": 0.65, "branch": 0.45,
    },
    # The catalogue is split by family: the scope follows the closed list of its files.
    "m19-m20-mcp-catalogue": {
        "prefixes": tuple(f"com/minos/mcp/{Path(source).stem}" for source in mcp_catalogue.FILES),
        "line": 0.50, "branch": 0.30,
    },
    "m24-polyglot-provider-platform": {
        "prefixes": (
            "com/minos/orchestration/ProviderConformanceKit", "com/minos/orchestration/ProviderOperationalProfile",
            "com/minos/adapter/scip/ScipIndexerCatalog", "com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager",
            "com/minos/adapter/scip/runtime/plan/BoundedProviderSourceProbe", "com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory",
            "com/minos/adapter/scip/runtime/plan/ScipClangProcessPlanFactory", "com/minos/adapter/scip/runtime/plan/ScipDotnetProcessPlanFactory",
            "com/minos/adapter/scip/runtime/plan/ScipGoProcessPlanFactory", "com/minos/adapter/scip/runtime/plan/RustAnalyzerScipProcessPlanFactory",
            "com/minos/adapter/scip/runtime/install/StrongOwnedProcessExecutors",
            # AUD-QUA-07: the manager and the three classes split from it (decouper-les-classes-de-plus-de-800-lignes).
            # Whole manager before the split, CI: Linux 0.711 / 0.572, Windows 0.668 / 0.548 (pr-ci.yml runs 38719668720
            # and 38697957273, 2026-10-15); local Windows report of minos-provider-scip: 358/514 lines, 174/292 branches
            # before, 360/516 and 174/292 for the four classes after (no covered line or branch lost). What stays on the
            # manager is its least covered part (pinned acquisition at 11 %): 225/377 = 0.597, 131/242 = 0.541 locally.
            # The CI Windows report read 0.028 lower in lines and 0.048 lower in branches than the local one for the
            # whole class, so each floor = local measure - that gap - about 5 points: manager 0.52 / 0.44,
            # ManagedToolInstallation (28/28, 6/8; Linux CI 5/8 branches) 0.90 / 0.57, BoundedZipExtraction (30/30, 13/14) 0.90 / 0.80,
            # ScipJavaClasspathInstallation (77/81, 24/28) 0.85 / 0.75. The Linux measure is the Verify (ubuntu-24.04) job.
            "com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager",
            "com/minos/adapter/scip/runtime/install/ManagedToolInstallation",
            "com/minos/adapter/scip/runtime/install/BoundedZipExtraction",
            "com/minos/adapter/scip/runtime/install/ScipJavaClasspathInstallation",
        ),
        "line": 0.50,
        "branch": 0.28,
        "prefixMinimums": {
            "com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager": {"line": 0.52, "branch": 0.44},
            "com/minos/adapter/scip/runtime/install/ManagedToolInstallation": {"line": 0.90, "branch": 0.57},
            "com/minos/adapter/scip/runtime/install/BoundedZipExtraction": {"line": 0.90, "branch": 0.80},
            "com/minos/adapter/scip/runtime/install/ScipJavaClasspathInstallation": {"line": 0.85, "branch": 0.75},
            # AUD-TST-03: aggregate report of pr-ci.yml run 44075151765 (main fc1002e0, 2026-11-17), every class the prefix
            # matches (nested classes included, as this gate sums them). ManagedPolyglotScipRuntimeManager: Linux 239/302
            # lines, 100/149 branches; Windows 236/302, 99/149. ScipJavaProcessPlanFactory: Linux 143/179, 55/74; Windows
            # 138/179, 50/74. Floor = lower measure minus about 5 points, never under TRUST_BOUNDARY_MINIMUMS.
            "com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager": {"line": 0.73, "branch": 0.61},
            "com/minos/adapter/scip/runtime/plan/BoundedProviderSourceProbe": {"line": 0.55, "branch": 0.35},
            "com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory": {"line": 0.72, "branch": 0.62},
        },
    },
    "m25-remote-distributed-indexing": {
        "prefixes": (
            "com/minos/remote/", "com/minos/integration/git/JGitRemoteRepositoryMaterializer", "com/minos/integration/git/JGitCloneDeadline",
            "com/minos/integration/git/RemoteRepositoryCachePolicy", "com/minos/runtime/local/distributed/DistributedArtifactBundleStore",
            "com/minos/runtime/local/distributed/DistributedArtifactCachePolicy", "com/minos/runtime/local/distributed/DistributedIndexerExecutor",
            "com/minos/runtime/local/LocalIsolatedIndexWorker", "com/minos/runtime/local/sandbox/WorkerSandboxBackend",
            "com/minos/runtime/local/sandbox/WorkerSandboxQualification", "com/minos/cli/operations/LocalRemoteIndexOperations",
            # AUD-ARC-01: the remote indexing use case (lease, registration, pin, distribution, rollback).
            "com/minos/application/remote/", "com/minos/application/remote/RemoteIndexingUseCase",
            # A2 / ADR 0042: the concrete M25 wiring of the composition root.
            "com/minos/bootstrap/LocalRemoteIndexingRuntime",
            "com/minos/cli/command/RemoteIndexCommand",
            # AUD-SEC-11: the fail-closed clone budget (vanished measured root) shared by the materializer.
            "com/minos/integration/git/RemoteCloneBudget",
            # AUD-SEC-01: the owner check and the filter neutralisation every analysed repository is opened through.
            "com/minos/integration/git/TrustedRepositoryOpening",
            # The owner that opening expects: the throw-away file, then the account of the process.
            "com/minos/integration/git/NewFileOwner", "com/minos/integration/git/ProcessAccount",
            # AUD-TST-30: the grammar that decides which remote of an analysed repository is rendered.
            "com/minos/integration/git/NetworkRemote",
            # The files of a project under the exclusion rules of Git, written by the analysed repository.
            "com/minos/integration/git/GitIgnoreRules", "com/minos/integration/git/GitIgnorePattern",
            "com/minos/integration/git/GitProjectFileListing", "com/minos/integration/git/ProjectTreeWalk",
        ),
        "line": 0.70,
        "branch": 0.50,
        "prefixMinimums": {
            "com/minos/integration/git/JGitCloneDeadline": {"line": 0.48, "branch": 0.42},
            # RemoteCloneBudget, nested classes included: 76/87 lines (0.874), 26/32 branches (0.813), measured on
            # Windows only, module report of minos-integration-git's own tests (2026-12-14); the aggregate report can
            # only add callers. Floor = measure minus about 5 points.
            "com/minos/integration/git/RemoteCloneBudget": {"line": 0.82, "branch": 0.76},
            # TrustedRepositoryOpening, nested classes included: 73/80 lines (0.912), 19/26 branches (0.731), identical on
            # both systems (pr-ci.yml run 49031702940, 2026-12-12, aggregate reports); floor = measure minus about 5 points.
            "com/minos/integration/git/TrustedRepositoryOpening": {"line": 0.86, "branch": 0.68},
            # RemoteIndexingUseCase owns the RemoteMaterialization release lifecycle (AUDIT-01):
            # a per-class floor stops that specific coverage from being able to hide behind the
            # rest of this scope's well-covered siblings while quietly regressing itself.
            "com/minos/application/remote/RemoteIndexingUseCase": {"line": 0.65, "branch": 0.35},
            # AUD-TST-30: nested classes included, pr-ci.yml run 52184076518 (main 010973bb, 2026-12-28), aggregate
            # report of each system. NetworkRemote 113/113 lines, 166/168 branches (0.988) and NewFileOwner 29/30
            # (0.967), 6/10 (0.600) on both; ProcessAccount, which has code of each system: Linux 17/25 (0.680), 11/14
            # (0.786), Windows 20/25 (0.800), 12/14 (0.857). Floor = lower measure minus about 5 points, or one whole
            # branch when it weighs more (NewFileOwner, ProcessAccount).
            "com/minos/integration/git/NetworkRemote": {"line": 0.95, "branch": 0.93},
            "com/minos/integration/git/NewFileOwner": {"line": 0.91, "branch": 0.50},
            "com/minos/integration/git/ProcessAccount": {"line": 0.63, "branch": 0.71},
            # Nested classes included, measured on Windows only, module report of minos-integration-git (2026-12-30):
            # GitIgnoreRules 81/88 lines (0.920), 49/52 branches (0.942); GitIgnorePattern 229/241 (0.950), 285/340
            # (0.838), whose rest is the named classes; GitProjectFileListing 88/94 (0.936), 51/58 (0.879);
            # ProjectTreeWalk 46/57 (0.807), 39/56 (0.696), whose rest is the entry that cannot be read. Floor = measure
            # minus 3 to 10 points.
            "com/minos/integration/git/GitIgnorePattern": {"line": 0.90, "branch": 0.78},
            "com/minos/integration/git/GitIgnoreRules": {"line": 0.89, "branch": 0.91},
            "com/minos/integration/git/GitProjectFileListing": {"line": 0.86, "branch": 0.78},
            "com/minos/integration/git/ProjectTreeWalk": {"line": 0.75, "branch": 0.64},
        },
    },
    "provider-execution-trust-boundary": {
        "prefixes": (
            "com/minos/runtime/local/process/ProcessIndexerExecutor", "com/minos/runtime/local/StrongProcessOwnershipIndexerExecutor",
            "com/minos/runtime/local/workspace/LocalProviderWorkspace", "com/minos/runtime/local/workspace/ProviderWorkspaceFiles",
            "com/minos/runtime/local/sandbox/WorkerSandboxBackend", "com/minos/runtime/local/sandbox/WorkerSandboxQualification",
            "com/minos/runtime/local/sandbox/WorkerSandboxBackends", "com/minos/runtime/local/sandbox/WorkerResourceContainment",
            "com/minos/runtime/local/process/CommandLocator", "com/minos/runtime/local/process/ProviderProcessEnvironment",
            "com/minos/runtime/local/process/ProcessTreeTermination", "com/minos/runtime/local/workspace/ProviderResidueReclamation",
        ),
        "line": 0.68,
        "branch": 0.48,
        "prefixMinimums": {
            # AUD-TST-03: StrongProcessOwnershipIndexerExecutor, nested classes included, once its Linux and Windows
            # boundaries live in LinuxCgroupOwnershipBoundary and WindowsJobObjectOwnershipBoundary (decision D2, option A,
            # judged in provider-sandbox-linux and provider-sandbox-windows): 75/80 lines, 25/25 branches (local Windows
            # module report of its own tests, 2026-11-17); everything left in it runs on both systems.
            # ProviderProcessEnvironment once its rules of both systems are tested on each system: 59/59 lines, 40/40
            # branches (local Windows report of its own tests, 2026-11-17; Linux 51/58, 23/40 before those tests).
            # Floor = lower measure minus about 5 points, never under TRUST_BOUNDARY_MINIMUMS.
            "com/minos/runtime/local/StrongProcessOwnershipIndexerExecutor": {"line": 0.88, "branch": 0.95},
            "com/minos/runtime/local/process/ProviderProcessEnvironment": {"line": 0.95, "branch": 0.95},
        },
    },
    "provider-write-quota-supervisor": {
        "prefixes": ("com/minos/runtime/local/workspace/ProviderWriteQuotaSupervisor",),
        "line": 0.55,
        "branch": 0.35,
    },
    "provider-sandbox-linux": {
        "prefixes": (
            "com/minos/runtime/local/sandbox/LinuxBubblewrapWorkerSandboxBackend",
            "com/minos/runtime/local/sandbox/LinuxCgroupJob",
            # AUD-TST-02: the cgroup v2 ownership of a process tree is Linux code.
            "com/minos/runtime/local/sandbox/CgroupJobOwnership",
            # AUD-TST-03 (decision D2, option A): the Linux boundary of the strong-ownership executor, Linux code.
            "com/minos/runtime/local/LinuxCgroupOwnershipBoundary",
        ),
        "platform": "linux",
        "line": 0.55,
        "branch": 0.35,
        # Measured on Linux (pr-ci.yml runs 38719668720 (develop 83dd1fbb) and 38697957273 (develop ae7b02b0), 2026-10-15, aggregate report of each system): line 175/180 (0.972), branch 89/96 (0.927). Floor = measure minus about
        # 5 points, so the class cannot hide behind its siblings.
        "prefixMinimums": {
            "com/minos/runtime/local/sandbox/CgroupJobOwnership": {"line": 0.92, "branch": 0.87},
        },
    },
    "provider-sandbox-windows": {
        "prefixes": (
            "com/minos/runtime/local/sandbox/WindowsAppContainerWorkerSandboxBackend",
            "com/minos/runtime/local/sandbox/WindowsContainmentScript",
            # AUD-TST-12: the Job Object ownership is Windows-only code (its test is @EnabledOnOs(WINDOWS)).
            "com/minos/runtime/local/sandbox/WindowsJobObjectProcessOwnership",
            # AUD-TST-03 (decision D2, option A): the Windows boundary of the strong-ownership executor, Windows code.
            "com/minos/runtime/local/WindowsJobObjectOwnershipBoundary",
        ),
        "platform": "windows",
        "line": 0.55,
        "branch": 0.35,
        # Measured on Windows (the class and its anonymous inner class), pr-ci.yml run 38470947827 (develop 90c24fd0),
        # confirmed by run 38466461171, 2026-10-14: line 67/68 (0.985), branch 15/20 (0.750). Floor = measure minus
        # about 5 points, so the class cannot hide behind its two siblings.
        "prefixMinimums": {
            "com/minos/runtime/local/sandbox/WindowsJobObjectProcessOwnership": {"line": 0.93, "branch": 0.70},
        },
    },
    "m26-runtime-dynamic-intelligence": {
        "prefixes": ("com/minos/dynamic/", "com/minos/application/dynamic/", "com/minos/storage/local/store/FileRuntimeObservationStore", "com/minos/cli/command/RuntimeCommand", "com/minos/output/RuntimeIntelligenceRenderer"),
        "line": 0.55, "branch": 0.35,
    },
    "m27-team-hosted-control-plane": {
        "prefixes": (
            "com/minos/hosted/", "com/minos/storage/local/store/FileHostedControlPlaneStore", "com/minos/storage/local/store/EnvironmentHostedTenantKeyProvider",
            "com/minos/cli/command/TeamCommand", "com/minos/api/LocalMinosTeamApi", "com/minos/output/HostedControlPlaneRenderer",
            "com/minos/application/team/",
        ), "line": 0.45, "branch": 0.25,
    },
    "m29-backend-routing": {
        "prefixes": (
            "com/minos/app/McpBackend", "com/minos/app/McpBackendConfiguration", "com/minos/app/McpBackendConfigurationStore",
            "com/minos/app/McpBackendRouter",
        ),
        # minos-app's own tests are not carried by the aggregate report (0 of 10 lines there), so the scope reads
        # the report of the module that owns the classes, wherever its POM writes it.
        "report_of": "minos-app",
        "line": 0.55, "branch": 0.30,
    },
    # A3 / ADR 0044: DockerRuntimeBootstrap moved from minos-app to minos-cli (same FQN) with its tests. minos-app's
    # own report no longer contains it and the aggregate report does not carry minos-app's own test execution, so
    # it keeps the m29 floors in a scope of its own on the aggregate report (where minos-cli's tests are counted).
    "m29-docker-runtime-bootstrap": {
        "prefixes": ("com/minos/cli/DockerRuntimeBootstrap",),
        "line": 0.55, "branch": 0.30,
    },
    "m30-storage-backend-selection": {
        "prefixes": (
            "com/minos/storage/StorageBackend", "com/minos/storage/StorageBackendConfiguration", "com/minos/storage/StorageBackendProvider",
            "com/minos/application/StorageBackends", "com/minos/storage/local/LocalStorageBackend", "com/minos/storage/MinosRuntimeSettings",
            # A2 / ADR 0042: the selection logic moved verbatim from StorageBackends to the composition root.
            "com/minos/bootstrap/StorageBackendSelection",
        ), "line": 0.52, "branch": 0.32,
    },
    "m30-postgresql-pgvector": {
        "prefixes": (
            "com/minos/storage/postgresql/",
            # AUD-TST-04: the class prefix is declared beside the package prefix (a class matching both is counted
            # once) so that the runtime observation store cannot hide behind its 41 siblings.
            "com/minos/storage/postgresql/snapshot/PostgresRuntimeObservationStore",
        ),
        "line": 0.60,
        "branch": 0.40,
        # Measured on Linux (the only system that runs PostgreSQL; the scope is skipped on Windows), pr-ci.yml run
        # 38470947827 (develop 90c24fd0), confirmed by run 38466461171, 2026-10-14: line 65/65 (1.000),
        # branch 18/20 (0.900). Floor = measure minus about 5 points.
        "prefixMinimums": {
            "com/minos/storage/postgresql/snapshot/PostgresRuntimeObservationStore": {"line": 0.95, "branch": 0.85},
        },
    },
    "nexus-export": {"prefixes": ("com/minos/nexus/", "com/minos/integration/nexus/",
                                 "com/minos/application/export/"), "line": 0.30, "branch": 0.12},
    # The lifecycle orchestrator behind every indexing run (register -> execute providers -> stage
    # -> promote -> persist, with commit-uncertain recovery and failure rollback). It is exercised
    # almost entirely indirectly through IndexingLifecycleService's test suite rather than directly,
    # so nothing previously stopped that indirect coverage from silently eroding.
    # AUD-ARC-09 (audit of 2026-11-15): the executor keeps the entry point and the order of the phases; each phase is a
    # class of its own with a class floor (measure minus about 5 points), measured on Windows, JDK 21, minos-engine
    # module report of 2026-11-18: IndexingRunContext 63/63 lines, 10/12 branches (0.833); IndexingTargetExecution
    # 100/119 (0.840), 40/54 (0.741); IndexingSnapshotPublication 29/32 (0.906), 6/10 (0.600); IndexingRunOutcomes
    # 113/120 (0.942), 39/50 (0.780). With the executor and IndexingRunResumption, the run covers 445/485 lines and
    # 137/175 branches, against 420/460 and 137/175 for the single class it replaces.
    "critical-orchestration": {
        "prefixes": (
            "com/minos/orchestration/IndexingRunExecutor", "com/minos/orchestration/IndexingRunContext",
            "com/minos/orchestration/IndexingTargetExecution", "com/minos/orchestration/IndexingSnapshotPublication",
            "com/minos/orchestration/IndexingRunOutcomes",
        ),
        "line": 0.75,
        "branch": 0.55,
        "prefixMinimums": {
            "com/minos/orchestration/IndexingRunContext": {"line": 0.95, "branch": 0.78},
            "com/minos/orchestration/IndexingTargetExecution": {"line": 0.79, "branch": 0.69},
            "com/minos/orchestration/IndexingSnapshotPublication": {"line": 0.85, "branch": 0.55},
            "com/minos/orchestration/IndexingRunOutcomes": {"line": 0.89, "branch": 0.73},
        },
    },
    # R1 (ADR 0039): resuming an interrupted indexing run. The planner decides which artifacts are
    # reused (fail-closed on every discrepancy), the reconciler turns abandoned runs into
    # INTERRUPTED and the executor re-verifies reused artifacts before staging. A silent coverage
    # erosion here would let a stale artifact be published as a complete index.
    "resume-orchestration": {
        "prefixes": (
            "com/minos/orchestration/IndexingResumePlanner",
            "com/minos/orchestration/AuthoritativeProjectStateReconciler",
            "com/minos/orchestration/IndexingRunExecutor",
            # AUD-ARC-09: the resumption of an interrupted run, out of the executor; 77/83 lines (0.928), 24/28
            # branches (0.857) on the measure of critical-orchestration above.
            "com/minos/orchestration/IndexingRunResumption",
        ),
        "line": 0.75,
        "branch": 0.55,
        "prefixMinimums": {
            "com/minos/orchestration/IndexingRunResumption": {"line": 0.88, "branch": 0.80},
        },
    },
}


# AUD-TST-01: zones created after the reference measure of 2026-10-15. Each must keep a named scope, and each class
# listed here must be declared in that scope's prefixes (so its disappearance is a dead prefix) and floored by class.
ZONE_SCOPES = {
    "explorer-surface": (
        "com/minos/explorer/RequestGuard", "com/minos/explorer/SessionToken", "com/minos/explorer/ListeningPolicy",
    ),
    "wsl-lane": (),
    "semantic-projection": (),
    "storage-codec-and-state": (
        "com/minos/storage/codec/QueryViewMemoryBudget", "com/minos/storage/codec/SnapshotEntityCodec",
        "com/minos/storage/codec/SnapshotInput", "com/minos/storage/codec/SnapshotEncodingSink",
        "com/minos/storage/codec/SnapshotStringEncoding",
    ),
    "critical-orchestration": (
        "com/minos/orchestration/IndexingRunContext", "com/minos/orchestration/IndexingTargetExecution",
        "com/minos/orchestration/IndexingSnapshotPublication", "com/minos/orchestration/IndexingRunOutcomes",
    ),
    "resume-orchestration": ("com/minos/orchestration/IndexingRunResumption",),
    # AUD-TST-30: the zones delivered since 25 December 2026. The class floor of IdentityMask is held by
    # TRUST_BOUNDARY_MINIMUMS, which also refuses a lowered one.
    "snapshot-change-analysis": (),
    "architecture-rules": ("com/minos/architecture/ArchitectureRulesReader",),
    "git-activity-rendering": (),
}


def missing_zone_declarations(scopes: dict) -> list[str]:
    """What the given scope table lacks among the zone scopes and their class floors; empty when complete."""
    problems: list[str] = []
    for name, floored in ZONE_SCOPES.items():
        config = scopes.get(name)
        if config is None:
            problems.append(f"{name}: scope not declared")
            continue
        prefixes = tuple(config.get("prefixes", ()))
        minimums = config.get("prefixMinimums", {})
        for clazz in floored:
            if clazz not in prefixes:
                problems.append(f"{name}: {clazz} not declared in prefixes")
            if clazz not in minimums:
                problems.append(f"{name}: {clazz} has no class floor")
    return problems


# AUD-TST-03, AUD-TST-19, AUD-TST-30: the classes of the trust boundaries (provider processes, analysed repositories,
# account of the process, masked identities) and the minimum each named counter of their class floor must keep, wherever
# their scope is judged. A class floor is one number per counter, so it holds on both systems.
TRUST_BOUNDARY_MINIMUMS = {
    ("provider-execution-trust-boundary", "com/minos/runtime/local/process/ProviderProcessEnvironment"): {"branch": 0.80},
    ("provider-execution-trust-boundary", "com/minos/runtime/local/StrongProcessOwnershipIndexerExecutor"): {"branch": 0.50},
    ("m24-polyglot-provider-platform", "com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory"): {"branch": 0.50},
    ("m24-polyglot-provider-platform", "com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager"): {"branch": 0.50},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/TrustedRepositoryOpening"): {"line": 0.80, "branch": 0.65},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/RemoteCloneBudget"): {"line": 0.75, "branch": 0.70},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/NetworkRemote"): {"line": 0.90, "branch": 0.88},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/NewFileOwner"): {"line": 0.85, "branch": 0.45},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/ProcessAccount"): {"line": 0.58, "branch": 0.65},
    ("git-activity-rendering", "com/minos/output/IdentityMask"): {"line": 0.90, "branch": 0.85},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/GitIgnoreRules"): {"line": 0.84, "branch": 0.86},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/GitIgnorePattern"): {"line": 0.85, "branch": 0.72},
    ("m25-remote-distributed-indexing", "com/minos/integration/git/GitProjectFileListing"): {"line": 0.80, "branch": 0.72},
    ("semantic-hybrid-retrieval", "com/minos/source/DocumentAdmission"): {"line": 0.90, "branch": 0.90},
}


def trust_boundary_floor_problems(scopes: dict) -> list[str]:
    """Trust-boundary classes of the given table without a class floor, or with a floor under its minimum."""
    problems: list[str] = []
    for (name, clazz), minimums in TRUST_BOUNDARY_MINIMUMS.items():
        config = scopes.get(name)
        if config is None:
            problems.append(f"{name}: scope not declared")
            continue
        if clazz not in tuple(config.get("prefixes", ())):
            problems.append(f"{name}: {clazz} not declared in prefixes")
        floor = config.get("prefixMinimums", {}).get(clazz)
        if floor is None:
            problems.append(f"{name}: {clazz} has no class floor")
            continue
        problems.extend(f"{name}: {clazz} {counter} floor {floor[counter]:.2f} is below the minimum {minimum:.2f}"
                        for counter, minimum in minimums.items() if floor[counter] < minimum)
    return problems


def ratio(covered: int, missed: int) -> float:
    total = covered + missed
    return 1.0 if total == 0 else covered / total


def counters_for(classes: list[ET.Element]) -> dict[str, tuple[int, int]]:
    totals = {"LINE": [0, 0], "BRANCH": [0, 0]}
    for clazz in classes:
        for counter in clazz.findall("counter"):
            kind = counter.attrib.get("type")
            if kind not in totals:
                continue
            totals[kind][0] += int(counter.attrib.get("covered", "0"))
            totals[kind][1] += int(counter.attrib.get("missed", "0"))
    return {kind: (value[0], value[1]) for kind, value in totals.items()}


def load_classes(report: Path, cache: dict[Path, list[ET.Element]]) -> list[ET.Element]:
    if report not in cache:
        if not report.is_file():
            raise FileNotFoundError(report)
        cache[report] = ET.parse(report).getroot().findall(".//class")
    return cache[report]


def floor_for(value: float | dict[str, float], platform: str) -> float | None:
    """A floor written once for every system, or per system ({"linux": .., "windows": ..}); None when absent here."""
    if isinstance(value, dict):
        return float(value[platform]) if platform in value else None
    return float(value)


def current_platform() -> str:
    if sys.platform.startswith("win"):
        return "windows"
    if sys.platform.startswith("linux"):
        return "linux"
    return "other"


ROOT = Path(__file__).resolve().parents[2]
ROOT_TARGET = "${maven.multiModuleProjectDirectory}/target"
MODULE_REPORT = Path("site/jacoco/jacoco.xml")
POM_NAMESPACE = {"m": "http://maven.apache.org/POM/4.0.0"}


def module_report(module: str, root: Path = ROOT) -> Path:
    """Where `module` writes its own JaCoCo report, read from its POM instead of assumed (AUD-TST-08).

    minos-app redirects its build directory to the root target/ (the shaded jar and the distribution scripts
    expect it there), so its report is the root one; a module without <directory> writes under its own target/.
    Any other value is refused: reading some other report would measure something else.
    """
    pom = root / module / "pom.xml"
    if not pom.is_file():
        raise ValueError(f"{module}: pom.xml not found, cannot tell where its JaCoCo report is written")
    directory = ET.parse(pom).getroot().findtext("m:build/m:directory", default="", namespaces=POM_NAMESPACE).strip()
    if not directory:
        return Path(module) / "target" / MODULE_REPORT
    if directory == ROOT_TARGET:
        return Path("target") / MODULE_REPORT
    raise ValueError(f"{module}: unrecognised build directory {directory!r}, cannot tell where its JaCoCo report is written")


def self_test() -> int:
    """Exercises the gate's own decision logic on synthetic reports (``jacoco_gate_self_test.py``)."""
    import jacoco_gate_self_test

    return jacoco_gate_self_test.run_self_test(sys.modules[__name__])


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("xml", nargs="?", default="target/site/jacoco-aggregate/jacoco.xml", help="JaCoCo aggregate XML report")
    parser.add_argument("--output", default="target/m21-quality/jacoco-gate.json", help="machine-readable gate result")
    parser.add_argument(
        "--skip-scope", action="append", default=[], choices=sorted(SCOPES),
        help="Skip one environment-inapplicable scope. May be repeated.",
    )
    parser.add_argument(
        "--self-test", action="store_true",
        help="Verify the gate's own decision logic on synthetic reports and exit.",
    )
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    default_report = Path(args.xml)
    if not default_report.is_file():
        print(f"ERROR: JaCoCo aggregate report not found: {default_report}", file=sys.stderr)
        return 2

    skipped = set(args.skip_scope)
    platform = current_platform()
    cache: dict[Path, list[ET.Element]] = {}
    results: dict[str, object] = {"report": str(default_report), "platform": platform, "scopes": {}}
    failures: list[str] = []

    for name, config in SCOPES.items():
        required_platform = config.get("platform")
        if name in skipped or (required_platform is not None and required_platform != platform):
            reason = "explicit environment-specific exclusion" if name in skipped else f"platform={platform}"
            results["scopes"][name] = {"classes": 0, "status": "SKIPPED", "reason": reason}
            print(f"JaCoCo {name}: SKIPPED ({reason})")
            continue

        if "report_of" in config:
            try:
                report = module_report(config["report_of"])
            except ValueError as error:
                failures.append(f"{name}: {error}")
                results["scopes"][name] = {"classes": 0, "status": "FAIL"}
                continue
        else:
            report = Path(str(config.get("report", default_report)))
        try:
            all_classes = load_classes(report, cache)
        except FileNotFoundError:
            failures.append(f"{name}: JaCoCo report not found: {report}")
            results["scopes"][name] = {"classes": 0, "report": str(report), "status": "FAIL"}
            continue

        prefixes = tuple(config["prefixes"])
        # AUD-TST-01: classes left out by name (e.g. com/minos/app/, whose own tests the aggregate report does not
        # carry). Each exclusion must still designate a class of the scope, like a prefix.
        exclusions = tuple(config.get("exclusions", ()))
        dead_exclusions = sorted(
            exclusion for exclusion in exclusions
            if not any(clazz.attrib.get("name", "").startswith(exclusion) for clazz in all_classes
                       if clazz.attrib.get("name", "").startswith(prefixes)))
        if dead_exclusions:
            failures.append(f"{name}: exclusion(s) match no class of the scope in {report}: {', '.join(dead_exclusions)}")
            results["scopes"][name] = {"classes": 0, "report": str(report), "status": "FAIL",
                                       "deadExclusions": dead_exclusions}
            continue
        classes = [clazz for clazz in all_classes if clazz.attrib.get("name", "").startswith(prefixes)
                   and not clazz.attrib.get("name", "").startswith(exclusions)]
        if not classes:
            failures.append(f"{name}: no classes matched {prefixes} in {report}")
            results["scopes"][name] = {"classes": 0, "report": str(report), "status": "FAIL"}
            continue

        # Every declared prefix must still designate real code. Without this, a renamed or deleted
        # class silently stops being measured as soon as any sibling prefix in the same scope keeps
        # matching, and the scope keeps reporting PASS over a shrinking surface.
        prefix_matches = {
            prefix: [clazz for clazz in all_classes if clazz.attrib.get("name", "").startswith(prefix)]
            for prefix in prefixes
        }
        dead = [prefix for prefix, matches in prefix_matches.items() if not matches]
        if dead:
            failures.append(
                f"{name}: declared prefix(es) match no class in {report} "
                f"(renamed or deleted?): {', '.join(sorted(dead))}"
            )
            results["scopes"][name] = {
                "classes": len(classes), "report": str(report), "status": "FAIL", "deadPrefixes": sorted(dead),
            }
            continue

        counters = counters_for(classes)
        line = ratio(*counters["LINE"])
        branch = ratio(*counters["BRANCH"])
        line_min = floor_for(config["line"], platform)
        branch_min = floor_for(config["branch"], platform)
        if line_min is None or branch_min is None:
            # A scope that floors each system separately and has no floor here fails: it is not skipped.
            failures.append(f"{name}: no line/branch floor for platform {platform} (line={line:.3f}, "
                            f"branch={branch:.3f})")
            results["scopes"][name] = {"classes": len(classes), "report": str(report), "line": round(line, 6),
                                       "branch": round(branch, 6), "status": "FAIL",
                                       "reason": f"no floor for platform {platform}"}
            continue
        passed = line >= line_min and branch >= branch_min
        if not passed:
            failures.append(f"{name}: line={line:.3f} (min {line_min:.3f}), branch={branch:.3f} (min {branch_min:.3f})")

        prefix_results: dict[str, object] = {}
        for prefix, minimums in config.get("prefixMinimums", {}).items():
            if prefix not in prefix_matches:
                failures.append(f"{name}: prefix minimum references undeclared prefix: {prefix}")
                passed = False
                prefix_results[prefix] = {"status": "FAIL", "reason": "undeclared prefix"}
                continue
            prefix_counters = counters_for(prefix_matches[prefix])
            prefix_line = ratio(*prefix_counters["LINE"])
            prefix_branch = ratio(*prefix_counters["BRANCH"])
            prefix_line_min = float(minimums["line"])
            prefix_branch_min = float(minimums["branch"])
            prefix_passed = prefix_line >= prefix_line_min and prefix_branch >= prefix_branch_min
            if not prefix_passed:
                failures.append(
                    f"{name}: prefix {prefix} line={prefix_line:.3f} (min {prefix_line_min:.3f}), "
                    f"branch={prefix_branch:.3f} (min {prefix_branch_min:.3f})"
                )
                passed = False
            prefix_results[prefix] = {
                "classes": len(prefix_matches[prefix]),
                "line": round(prefix_line, 6),
                "lineMinimum": prefix_line_min,
                "branch": round(prefix_branch, 6),
                "branchMinimum": prefix_branch_min,
                "status": "PASS" if prefix_passed else "FAIL",
            }

        result = {
            "classes": len(classes), "report": str(report), "line": round(line, 6), "lineMinimum": line_min,
            "branch": round(branch, 6), "branchMinimum": branch_min, "status": "PASS" if passed else "FAIL",
        }
        if prefix_results:
            result["prefixes"] = prefix_results
        if exclusions:
            result["exclusions"] = list(exclusions)
        results["scopes"][name] = result

    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(results, indent=2) + "\n", encoding="utf-8")

    for name, result in results["scopes"].items():
        if result.get("status") == "SKIPPED":
            continue
        print(
            f"JaCoCo {name}: {result.get('status')} line={result.get('line', 'n/a')} "
            f"branch={result.get('branch', 'n/a')} classes={result.get('classes')} report={result.get('report')}"
        )

    if gate_cli.report_failure_list("MINOS JACOCO GATE", failures):
        return 1

    print("MINOS JACOCO GATE SUCCESS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())