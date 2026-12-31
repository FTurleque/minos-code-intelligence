# Guide développeur MINOS

Ce guide décrit l’architecture interne, les invariants de domaine, les flux d’indexation, les surfaces publiques et les règles de validation du code MINOS.

## Principes structurants

MINOS suit plusieurs règles fortes :

- le domaine ne dépend pas des fournisseurs d’indexation ;
- les adaptateurs externes restent confinés à leurs packages ;
- faits, dérivations et heuristiques restent distingués ;
- provenance, preuves et confiance accompagnent les informations qui en ont besoin ;
- les couches CLI/MCP/API exposent le cœur mais ne réimplémentent pas la logique métier ;
- un nouveau snapshot n’est visible qu’après promotion ;
- une relation cross-repository n’est promue que sur une identité exacte et unique ;
- l’activité Git ne devient jamais automatiquement une mesure d’importance architecturale ;
- un score sémantique reste un signal de ranking heuristique, jamais une relation de code ;
- l’index vectoriel reste reconstruisible depuis les snapshots structurés ;
- un provider learned doit être qualifié sur le modèle réellement configuré, pas sur son nom ;
- un backend ANN/vectoriel n'est adopté qu'après mesure d'un bottleneck ;
- MINOS ne sélectionne pas le contexte final de NEXUS ;
- une release distribuée doit conserver une provenance et un inventaire supply-chain vérifiables ;
- une capability avancée n’est publiée que lorsque le provider courant produit réellement les facts correspondants ;
- le contrôle tenant reste opt-in, chiffré par clés externes et séparé des snapshots autoritatifs ;
- une séparation processus/workspace ne devient jamais automatiquement un claim de sandbox OS ;
- le mode hosted embarqué ne devient jamais automatiquement un claim SaaS, HA ou transport TLS opéré.

## Carte des sous-systèmes

```mermaid
flowchart TB
    DISC[discovery / registry] --> ORCH[orchestration]
    INC[incremental] --> ORCH
    SCIP[adapter.scip] --> ORCH
    ORCH --> STORE[store]
    STORE --> DOMAIN[domain]
    DOMAIN --> QUERY[query / context]
    QUERY --> ARCH[architecture]
    QUERY --> IMPACT[impact]
    STORE --> PROG[program graph / providers]
    QUERY --> PROG
    STORE --> SEM[semantic / hybrid]
    QUERY --> SEM
    STORE --> API[api]
    QUERY --> CLI[cli]
    QUERY --> MCP[mcp]
    PROG --> API
    PROG --> MCP
    SEM --> API
    SEM --> MCP
    STORE --> WORK[workspace]
    WORK --> GIT[git]
    REMOTE[remote source cache] --> ORCH
    ORCH --> WORKER[isolated worker]
    WORKER --> STORE
    STORE --> NEXUS[nexus]
    SEM --> NEXUS
```

## Packages principaux

| Package | Responsabilité |
|---|---|
| `com.minos.discovery` | découverte de projet, langages, builds, modules |
| `com.minos.registry` | ports et modèles du registre de projets et workspaces (moteur) |
| `com.minos.storage.local.registry` | registre local persisté des projets, workspaces et correspondances de chemins (adaptateur `minos-storage`) |
| `com.minos.orchestration` | négociation, lifecycle et promotion |
| `com.minos.storage.local.orchestration` | état d'indexation persisté, bail projet inter-JVM et rétention des runs (adaptateur `minos-storage`) |
| `com.minos.incremental` | fingerprints, invalidation, plans NONE/FULL/INCREMENTAL |
| `com.minos.storage.local.incremental` | snapshots d'empreintes persistés (adaptateur `minos-storage`) |
| `com.minos.adapter.scip` | lecture et normalisation SCIP |
| `com.minos.domain` | symboles, relations, origine, preuves et critères |
| `com.minos.program` | modèle provider-independent des graphes de programme M19 |
| `com.minos.semantic` | modèle sémantique : documents, vecteurs et port de stockage vectoriel (domaine) |
| `com.minos.application.semantic` | embeddings, indexation et recherche sémantique/hybride, provider learned local et budgets M20/M23 (services applicatifs) |
| `com.minos.store` | ports et modèles de snapshots, index reconstruisibles (moteur) |
| `com.minos.storage.local.store` | persistance locale des snapshots, vecteurs, observations runtime et plan de contrôle (adaptateur `minos-storage`) |
| `com.minos.storage.local` | backend de stockage local, rétention persistante et observations runtime sérialisées (adaptateur `minos-storage`) |
| `com.minos.query` | requêtes symboles/relations/tests |
| `com.minos.context` | recherche compacte, extraits et budgets |
| `com.minos.architecture` | topologie, dépendances, centralité, technologies |
| `com.minos.impact` | propagation d’impact potentielle |
| `com.minos.api` | contrats Java publics versionnés |
| `com.minos.cli` | exposition CLI stable, points d'entrée `MinosLauncher` et `DockerRuntimeBootstrap` ; sous-packages `command`, `operations`, `support` |
| `com.minos.app` | route `minos mcp` de l'assemblage final : router backend natif/Docker (`minos-app`) |
| `com.minos.mcp` | exposition MCP STDIO read-only |
| `com.minos.git` | ports Git du moteur (`GitIntelligence`, `ProjectFileListing`) |
| `com.minos.integration.git` | faits Git via JGit (adaptateur `minos-integration-git`) |
| `com.minos.workspace` | intelligence cross-repository |
| `com.minos.nexus` | projections versionnées vers NEXUS (`minos-nexus`) |
| `com.minos.integration.nexus` | point d'entrée de processus de NEXUS, `NexusExportBridgeMain` (`minos-app`) |
| `com.minos.output` | rendus texte/JSON |
| `com.minos.hosted` | identité, RBAC, espaces partagés, audit, rétention et frontières opérateur M27/M28 |
| `com.minos.runtime` | ports d'exécution des providers (`ProviderRuntimeManager`, `WorkerSandboxProbe`, `HostCommandLocator`) |
| `com.minos.runtime.local` | worker local, bundles distribués et disposition d’isolation remote M25/M28 (adaptateur `minos-runtime-local`) ; sous-packages `process`, `sandbox`, `workspace`, `distributed` |

## Parcours de lecture conseillé

1. [Architecture interne](architecture.md)
2. [Modèle de domaine](domain-model.md)
3. [Indexation, lifecycle et stockage](indexing-and-storage.md)
4. [Surfaces publiques](public-surfaces.md)
5. [Intelligence sémantique et hybride M20](semantic-hybrid-intelligence.md)
6. [Semantic Retrieval 2.0 — learned local M23](semantic-retrieval-2.md)
7. [Provider avancé Program Graph sidecar M21-S7](advanced-program-provider.md)
8. [Provider Java avancé de référence M22](java-advanced-provider.md)
9. [Providers polyglottes M24](polyglot-providers.md)
10. [Remote & Distributed Indexing M25](remote-distributed-indexing.md)
11. [Disposition d’isolation du worker remote M28](remote-worker-sandbox-disposition.md)
12. [Indexation Java depuis Windows par WSL2](java-indexing-via-wsl.md)
13. [Runtime & Dynamic Intelligence M26](runtime-dynamic-intelligence.md)
14. [Team / Hosted Mode M27](team-hosted-mode.md)
15. [Frontières de production Team/Hosted M28](hosted-production-boundaries.md)
16. [Qualification de scalabilité sémantique M21-S8](semantic-scale-qualification.md)
17. [Multi-dépôts et Git](multi-repo-git.md)
18. [Supply-chain et provenance de release](supply-chain.md)
19. [Tests et contribution](testing.md)
20. [Audit de code : SpotBugs et PIT](quality/code-audit.md)
21. [Configuration des assistants IA](ai-configuration.md)
22. [Archgate : règles rattachées aux ADR](archgate.md)
23. [Spécifier avec OpenSpec : le schéma detailed-uml](openspec-detailed-uml.md)
24. [Surface d'exploration sémantique](semantic-explorer.md)
25. [Tracer un échec interne : brancher une surface](internal-failure-trace.md)
26. [Scripts et workflows de jalon : règle de retrait](milestone-artifacts.md)

## Build développeur

```powershell
.\mvnw.cmd clean verify
```

La toolchain est contractualisée par Maven Enforcer : Java 21 et Maven 3 à partir de 3.9.

Le build du module final produit également le SBOM de distribution dans `target/sbom/minos-cyclonedx.json`.

## Règle de modification

Une évolution doit être placée au niveau architectural le plus bas qui porte réellement la responsabilité. Par exemple :

- un nouveau fournisseur d’index → adaptateur + orchestration, pas CLI ;
- une nouvelle relation métier → domaine/query, puis exposition ;
- un nouveau provider Program Graph → `ProgramGraphProvider`, avec capabilities/limitations explicites ;
- un nouveau provider d'embeddings → `EmbeddingProvider`, sans dépendance cloud implicite dans les services ;
- un nouveau backend vectoriel → `SemanticVectorStore`, en restant reconstruisible et en exigeant une mesure avant adoption ;
- un nouveau transport → couche d’exposition, sans dupliquer les services ;
- une nouvelle dérivation → preuve + nature + confiance explicites ;
- un backend worker durci → `WorkerSandboxBackend` + `WorkerSandboxQualification`, avec preuves par plateforme ;
- un adapter hosted opéré → port explicite, disposition qualifiée et aucun claim implicite depuis le mode embarqué.

## Documentation historique

Les ADR et documents `mX/` expliquent pourquoi les frontières existent. Ils doivent être consultés avant de modifier une décision structurante.
