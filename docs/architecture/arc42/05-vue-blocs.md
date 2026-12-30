# Section 5 — Vue des blocs

> Preuves : `pom.xml` (reactor modules), tous les `pom.xml` des modules,
> `minos-domain/src/main/java/com/minos/domain/`, `minos-engine/src/main/java/`,
> `minos-cli/src/main/java/com/minos/cli/MinosCli.java`,
> `minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java`,
> `minos-provider-scip/src/main/java/`, `minos-storage/src/main/java/`,
> `minos-application/src/main/java/`, ARCH-0068.

---

## 5.1 Diagramme C4 — Container (niveau 2)

```mermaid
flowchart TB
    clients(["Développeur, IDE, agent IA"])
    app["<b>minos-app</b><br/>assemblage distribué : lanceur, JAR ombré, routes MCP et explorateur"]
    surfaces["<b>Surfaces</b><br/>minos-cli · minos-mcp · minos-api · minos-explorer"]
    contract["<b>Module de contrat</b><br/>minos-nexus : contrat JSON NEXUS"]
    bootstrap["<b>minos-bootstrap</b><br/>racine de composition (ARCH-0042)"]
    application["<b>minos-application</b><br/>services applicatifs"]
    adapters["<b>Adaptateurs</b><br/>minos-storage (local · PostgreSQL optionnel)<br/>minos-provider-scip · minos-runtime-local · minos-integration-git"]
    engine["<b>minos-engine</b><br/>ports, indexation, requêtes"]
    domain["<b>minos-domain</b><br/>modèle de domaine pur"]

    clients --> app
    app --> surfaces
    app --> bootstrap
    surfaces --> application
    surfaces -->|"minos-cli"| contract
    contract --> application
    surfaces -.->|"ouvrent l'application (ServiceLoader)"| bootstrap
    bootstrap --> application
    bootstrap -->|"câble"| adapters
    application --> engine
    adapters --> engine
    adapters -->|"entre adaptateurs"| adapters
    surfaces -.->|"dette déclarée (ARCH-0068) : types du moteur"| engine
    engine --> domain
```

Lecture : les flèches descendent vers le cœur ; `minos-bootstrap` est le seul module non adaptateur qui connaît
des classes d'adaptateur (hors `minos-app`, assemblage final). Les surfaces ne dépendent pas des adaptateurs.
Aucune surface ne dépend d'une autre surface : `minos-nexus`, qui traduit un résultat applicatif dans le contrat
JSON NEXUS, est un module de contrat, entre l'application et les surfaces ; seule `minos-cli` en dépend.

---

## 5.2 Détail des containers

La version d'une dépendance tierce se lit dans le `pom.xml` du module qui la déclare (le pilote PostgreSQL dans `minos-storage/pom.xml`) ou dans les propriétés du `pom.xml` racine ; cette page ne la recopie pas.

### minos-domain
- **Responsabilité** : modèle de domaine pur, sans dépendance externe.
- **Types clés** : `Symbol`, `Relationship`, `Evidence`, `SymbolLocation`, `ProgramGraph`, `SemanticDocument`.
- **Interfaces** : `SemanticVectorStore` et `SemanticProjectionStore` (ports de l'index sémantique et de sa projection, implémentés par `minos-storage`), `SymbolReference` (référence résolue ou non d'une occurrence), `DiagnosticEntry` ; le reste du modèle est passif.
- **Dépendances** : aucune.
- **Sources** : `minos-domain/src/main/java/com/minos/domain/`, `com/minos/diagnostics/` (`PublicErrorMessages`), `com/minos/program/`, `com/minos/semantic/`.

### minos-engine
- **Responsabilité** : définit les ports (interfaces) du moteur et les services provider-indépendants : requêtes, découverte de projet, planification incrémentale et orchestration de l'indexation (cycle de vie, exécution des runs, reprise) — [ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md).
- **Types clés** : `CodeKnowledgeReader` (port de lecture), `CodeKnowledgeStore` (port d'écriture et de lecture), `SnapshotReadView` (vue de lecture du snapshot actif), `InMemoryCodeKnowledgeStore` (`com.minos.store`, implémentation interne du port de lecture, nommée par ce seul package — règle A18), `IndexerRegistry`, `IndexerProvider`, `SymbolQueryService`, `RelationshipQueryService`, `DependencyDerivationService`, `RelatedTestDerivationService`, `ProjectDiscoveryService`, `IndexingLifecycleService`, `IndexingRunExecutor`.
- **Interfaces** : `CodeKnowledgeReader`, `CodeKnowledgeStore`, `CodeKnowledgeSnapshotStore`, `IndexerRegistry`, `IndexerProvider`, `ProjectDiscovery`, `RuntimeObservationStore`, SPI discovery (`BuildSystemDetector`, `LanguageDetector`…), `PlatformAccessControl` (port d'ACL de plateforme du stockage privé `com.minos.io`, découvert par ServiceLoader ; le moteur ne lance aucun processus).
- **Dépendances** : `minos-domain`.
- **Sources** : `minos-engine/src/main/java/com/minos/store/` (dont `store/cache/`, cache LRU pondéré partagé), `com/minos/orchestration/`, `com/minos/query/`, `com/minos/discovery/`, `com/minos/incremental/`, `com/minos/hosted/` (modèle, ports et services du plan de contrôle d'équipe), `com/minos/dynamic/` (modèle et port des observations runtime), `com/minos/git/` (port Git), `com/minos/io/` (boîte à outils des E/S privées : ouverture confinée, écriture atomique, flux bornés), `com/minos/registry/` (ports du registre de projets), `com/minos/remote/` (indexation distante), `com/minos/runtime/` (dont `MinosVersion`), `com/minos/source/` (lecture des sources), `com/minos/storage/` (ports du stockage).

### minos-runtime-local
- **Responsabilité** : infrastructure générique d'exécution locale de processus providers (CommandLocator, ProcessIndexerExecutor).
- **Types clés** : `CommandLocator`, `ProcessIndexerExecutor`, `ProviderRuntimeManager`.
- **Interfaces** : implémente `ProviderRuntimeManager` et les ports de `IndexingRuntimePorts`, définis dans `minos-engine`.
- **Dépendances** : `minos-domain`, `minos-engine`.
- **Sources** : `minos-runtime-local/src/main/java/com/minos/runtime/local/` (racine : l'orchestration — `LocalIsolatedIndexWorker`, `StrongProcessOwnershipIndexerExecutor`, `CompositeProviderRuntimeManager` ; sous-packages `process` pour la localisation des commandes, l'environnement et l'exécution des processus, `docker` pour l'environnement du client Docker, `sandbox` pour les contrats et la sélection du bac à sable, bubblewrap et cgroup sous Linux, AppContainer et Job Object sous Windows, `workspace` pour l'espace de travail du provider, le quota d'écriture et la rétention, `distributed` pour les artefacts distribués, `acl` pour l'unique lanceur d'`icacls` et l'implémentation Windows du port `PlatformAccessControl` du moteur ; les dépendances vont de la racine vers tous, de `sandbox` vers `process`, `workspace` et `acl`, de `docker` vers `process`, de `process` vers `workspace`, jamais l'inverse). Les ressources restent dans `com/minos/runtime/local/` et se chargent par chemin absolu. Les types de `acl`, `docker`, `process`, `sandbox` et `workspace` sont publics pour se voir entre sous-packages ou pour `ServiceLoader` ; seuls ceux de la liste `RUNTIME_LOCAL_EXPORTED_TYPES` peuvent être nommés par un autre module, et aucun de `acl` (règle A10 de `check-module-boundaries.py`).

### minos-storage
- **Responsabilité** : adaptateurs de stockage ([ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4). Le backend local persiste les snapshots, les vecteurs sémantiques, les observations runtime et le control plane tenant. Le backend PostgreSQL/pgvector, optionnel, remplace l'ensemble de la couche locale, pas seulement le port de snapshot.
- **Types clés** : `LocalStorageBackend`, `FileSymbolSnapshotStore`, `FileSemanticVectorStore`, `FileRuntimeObservationStore`, `FileHostedControlPlaneStore` ; `PostgresStorageBackend`, `PostgresStorageBackendProvider`.
- **Interfaces** : implémente `StorageBackend`, `CodeKnowledgeStore`, `ProjectRegistry`, `ProjectFingerprintSnapshotStore`, `RuntimeObservationStore`, `IndexStateStore`, `HostedControlPlaneStore`, définies dans `minos-engine`, et `SemanticVectorStore`, défini dans `minos-domain`. Le module ne dépend pas de `minos-application` (un adaptateur n'en dépend jamais, ARCH-0042).
- **Dépendances** : `minos-domain`, `minos-engine`, `org.postgresql:postgresql`, Jackson.
- **Cloisonnement** : les deux backends sont séparés par des règles de packages, pas par Maven. `com.minos.storage.local` et `com.minos.storage.postgresql` ne se nomment pas l'un l'autre ; ils partagent `com.minos.storage.codec` (le codec des snapshots) et `com.minos.storage.home` (le fichier de correspondance des chemins de `MINOS_HOME`), qui ne nomment aucun backend, ni JDBC. La règle `check_storage_package_isolation` le vérifie sur les sources de production et de test, et `ModuleArchitectureTest` sur le bytecode. Ni `minos-bootstrap` ni `minos-provider-scip` ne nomment le backend PostgreSQL ou son pilote (règles R1 et R2) : la racine de composition le découvre par `ServiceLoader`, son service n'est déclaré que par l'assemblage `minos-app`, et la composition locale ne charge aucune de ses classes (`LocalCompositionLoadsNoPostgresqlClassTest`). Une règle ArchUnit (`ModuleArchitectureTest.onlyThePostgresqlBackendUsesPostgresql`) le vérifie aussi sur le bytecode. Les dépendances JDBC et Jackson sont dans le graphe de tout consommateur du module.
- **Sources** : `minos-storage/src/main/java/com/minos/storage/codec/`, `minos-storage/src/main/java/com/minos/storage/home/`, `minos-storage/src/main/java/com/minos/storage/local/` (sous-packages `store`, `registry`, `orchestration`, `incremental`) et `minos-storage/src/main/java/com/minos/storage/postgresql/` (racine : le backend et son fournisseur `ServiceLoader` ; sous-packages `support` pour la connexion, la politique d'URL JDBC, les migrations, les codecs et le verrou de mutation, `snapshot` pour les stores de snapshots et d'observations, `project` pour le registre, les états d'index et la rétention, `semantic` pour les requêtes et le store vectoriel ; les dépendances vont vers `support`, jamais l'inverse).

### minos-provider-scip
- **Responsabilité** : adapter SCIP — ingestion des artefacts `.scip`, normalisation vers le domaine MINOS, lifecycle des providers Java/TypeScript/polyglot.
- **Types clés** : `ScipIngestionAdapter`, `ScipSymbolNormalizer`, `ScipIndexerCatalog`, `ScipJavaProcessPlanFactory`, `ScipTypeScriptProcessPlanFactory`, `ManagedPolyglotScipRuntimeManager`.
- **Interfaces** : implémente `IndexerProvider`, défini dans `minos-engine`.
- **Dépendances** : `minos-domain`, `minos-engine`, `minos-runtime-local`, `minos-storage` (test : la production reçoit ses magasins de snapshots par les ports `CodeKnowledgeSnapshotStore` et `StagingSnapshotStores` du moteur, que la racine de composition lui fournit), `scip-java-bindings`.
- **Sources** : `minos-provider-scip/src/main/java/com/minos/adapter/scip/` (racine : `ScipIndexerCatalog` ; sous-packages `ingestion` pour la lecture et la normalisation des artefacts `.scip`, `runtime` pour le cycle de vie du snapshot, `runtime.install` pour l'installation des outils, `runtime.plan` pour les plans d'indexation ; les dépendances vont de `install` vers `plan`, jamais l'inverse). Les ressources empaquetées restent dans `com/minos/adapter/scip/runtime/` et se chargent par chemin absolu.

### minos-integration-git
- **Responsabilité** : adapter Git local via JGit — historique, activité, faits Git.
- **Types clés** : `GitIntelligenceService`.
- **Interfaces** : implémente le port Git de `minos-engine`.
- **Dépendances** : `minos-domain`, `minos-engine`, `org.eclipse.jgit`.
- **Sources** : `minos-integration-git/src/main/java/com/minos/integration/git/`.

### minos-application
- **Responsabilité** : services applicatifs partagés — architecture (`ArchitectureIntelligenceService`), impact (`ImpactAnalysisService`), recherche de code (`CodeSearchService`), output, workspace, sémantique, runtime dynamique ; ports vers les adaptateurs (ARCH-0042). Elle embarque trois familles d'adaptateurs — client d'embeddings appris, analyseur de sources Java, lecteur de sidecar du graphe de programme — que seul `minos-bootstrap` instancie, par les fabriques de `MinosApplicationComposer` ; la règle A19 du garde de frontières en tient la liste fermée ([ARCH-0042](../adr/ARCH-0042-racine-de-composition.md)).
- **Types clés** : `ArchitectureIntelligenceService`, `ImpactAnalysisService`, `CodeSearchService`, `HybridContextBuilder`, `EmbeddingProvider`.
- **Interfaces** : `EmbeddingProvider`, `ProgramGraphProvider`.
- **Dépendances** : `minos-domain`, `minos-engine`.
- **Sources** : `minos-application/src/main/java/com/minos/`.

### minos-nexus
- **Responsabilité** : module de contrat (ni surface ni adaptateur) : export read-only du snapshot normalisé au format contrat JSON NEXUS. Le cas d'usage `KnowledgeExportUseCase` (`minos-application`) sélectionne les faits et résout les chemins ; `NexusExportService` les traduit dans le contrat. Un module de contrat ne dépend que de `minos-domain` et de `minos-application`, et de `minos-bootstrap` en portée test ; aucun adaptateur, ni la racine de composition, ni l'application ne dépend de lui. `NexusSemanticSignalService` (contrat v2 du signal sémantique) n'est qualifié par aucun client.
- **Types clés** : `NexusExportContract`, `NexusExportService`.
- **Dépendances** : `minos-domain`, `minos-application`, `minos-bootstrap` (test) (voir [`module-dependencies.md`](../diagrams/module-dependencies.md)).
- **Sources** : `minos-nexus/src/main/java/`.

### minos-cli
- **Responsabilité** : surface CLI stable — dispatcher `MinosCli`, toutes les commandes (project, index, search, find-symbol, architecture, impact, runtime, team…).
- **Types clés** : `MinosCli`, `MinosCliRunner`, `MinosLauncher` et `DockerRuntimeBootstrap` (points d'entrée de processus, noms stables), SPI `McpLaunchRoute` (route `minos mcp`, fournie par `minos-app`).
- **Dépendances** : `minos-domain`, `minos-engine`, `minos-application`, `minos-bootstrap` (runtime), `minos-nexus`. Aucun adaptateur : la CLI ouvre l'application par `MinosApplication.open` et n'atteint la racine de composition qu'à l'exécution (ARCH-0042).
- **Sources** : `minos-cli/src/main/java/com/minos/cli/` (racine : les points d'entrée et le SPI ci-dessus, dont les noms qualifiés sont stables ; sous-packages `command` pour les commandes, `operations` pour les opérations d'indexation autonomes et distantes, `support` pour l'analyse d'options, le rendu JSON, l'exécution commune, l'ouverture différée de l'application et les codes de sortie `CliExitCodes` ; les dépendances vont de la racine vers `command`, de `command` vers `operations` et `support`, d'`operations` vers `support`, jamais l'inverse).

### minos-api
- **Responsabilité** : API Java publique versionnée exposant les contrats stables.
- **Dépendances** : `minos-domain`, `minos-engine`, `minos-application`, `minos-bootstrap` (runtime).
- **Sources** : `minos-api/src/main/java/`.

### minos-mcp
- **Responsabilité** : serveur MCP STDIO read-only, catalogue d'outils MCP.
- **Types clés** : `MinosMcpServer`, `MinosMcpApplicationTools`, `MinosApplicationMcpBackend`.
- **Dépendances** : `minos-domain`, `minos-engine`, `minos-application`, `minos-bootstrap` (runtime), `io.modelcontextprotocol.sdk:mcp`.
- **Sources** : `minos-mcp/src/main/java/com/minos/mcp/`.

### minos-explorer
- **Responsabilité** : surface HTTP locale, optionnelle et en lecture seule, d'exploration de l'index sémantique ([ARCH-0082](../adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md)) ; démarrée par `minos explorer serve`, seul module à porter une écoute HTTP.
- **Dépendances** : `minos-application`, `minos-bootstrap` (runtime), `minos-domain`, `minos-engine` (test).
- **Sources** : `minos-explorer/src/main/java/com/minos/explorer/`.

### minos-bootstrap
- **Responsabilité** : racine de composition ([ARCH-0042](../adr/ARCH-0042-racine-de-composition.md)) : seul module non adaptateur qui connaît des classes concrètes d'adaptateur ; découvert par `ServiceLoader` derrière `MinosApplication.open(home)` / `Builder.build()`.
- **Types clés** : `DefaultMinosApplicationComposer`, `StorageBackendSelection`, `LocalRemoteIndexingRuntime`, `LocalWorkerSandboxProbe`.
- **Dépendances** : `minos-application`, `minos-domain`, `minos-engine`, `minos-integration-git`, `minos-provider-scip`, `minos-runtime-local`, `minos-storage` (voir [`module-dependencies.md`](../diagrams/module-dependencies.md)).
- **Sources** : `minos-bootstrap/src/main/java/com/minos/bootstrap/`.

### minos-app
- **Responsabilité** : assemblage final (shaded JAR), point d'entrée NEXUS (`NexusExportBridgeMain`), routes `minos mcp` (`McpLaunchRouteProvider` → router backend natif/Docker) et `minos explorer serve` (`ExplorerLaunchRouteProvider`, qui câble la politique de lancement de l'explorateur), toutes deux dans `com.minos.app` et fournies à `MinosLauncher` par `META-INF/services` ([ARCH-0068](../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md)).
- **Dépendances** : tous les modules.
- **Sources** : `minos-app/src/main/java/`.

---

## 5.3 Diagramme C4 — Component (minos-application)

Le module `minos-application` est le plus complexe. Ce diagramme montre ses principaux composants.

```mermaid
flowchart TB
    facade["<b>MinosApplication</b><br/>façade ouverte par MinosApplication.open(home)"]

    queries["<b>Requêtes</b><br/>ProjectQueryService · ProjectArchitectureQuery<br/>ProjectImpactQuery · ProgramGraphService<br/>WorkspaceIntelligenceService · RuntimeIntelligenceService"]
    semantic["<b>Sémantique</b><br/>SemanticIndexService · SemanticSearchService<br/>HybridSearchService · HybridContextBuilder"]
    engine["<b>Exposés depuis minos-engine</b><br/>ProjectDiscoveryService · HostedControlPlaneService"]
    indexing["<b>Cas d'usage d'indexation</b><br/>ProjectIndexingUseCase (com.minos.application.indexing)"]
    team["<b>Plan de contrôle de l'équipe</b><br/>TeamControlPlane (com.minos.application.team)"]

    facade --> queries
    facade --> semantic
    facade --> engine
    facade --> indexing
    facade --> team
    team --> engine
```

Dépendances internes relevées dans le code : `ProjectQueryService` → `CodeSearchService` ;
`ProjectArchitectureQuery` est réalisée par `LocalProjectArchitectureQuery` (qui utilise
`ArchitectureIntelligenceService`) ; `ProjectImpactQuery` par `LocalProjectImpactQuery` (qui utilise
`ImpactAnalysisService`) ; `ProgramGraphService` utilise `ProgramGraphComposer`. Les autres liens entre
services n'ont pas été relevés.
