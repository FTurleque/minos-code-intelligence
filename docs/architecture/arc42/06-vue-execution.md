# Section 6 — Vue d'exécution

> Preuves : `MinosCliRunner`, `LocalAutonomousIndexOperations`, `ProjectIndexingUseCase`, `RemoteIndexingUseCase`, `ProviderPlatformService`, `IndexingLifecycleService`, `DoctorCommand`,
> `McpBackendRouter`, `DockerMcpTransport`, `MinosMcpServer`, DATA-0006, SEC-0070, ARCH-0064 (points 9 à 12 et 16), ARCH-0069, BE-0039.

Relu contre le code le 2026-10-07 : les noms exacts des classes sont dans les tableaux sous chaque diagramme, et les mêmes diagrammes sont dans [`diagrams/`](../diagrams/README.md), qui fait foi en cas d'écart.

---

## 6.1 Scénario nominal — Indexation et requête de symbole

Ce scénario décrit le flux typique : un développeur demande d'indexer un projet Java,
puis interroge la définition d'un symbole.

### 1. Indexer un projet

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Développeur
    participant CLI as CLI
    participant Ops as Orchestration<br/>de l'indexation
    participant Eng as Moteur
    participant Prov as Provider SCIP
    participant Sto as Stockage

    Dev->>CLI: minos index projet
    CLI->>Ops: execute(projet, options)
    Ops->>Sto: prend le bail du projet
    Ops->>Eng: empreinte, puis découverte
    Ops->>Eng: négocie le provider
    Ops->>Eng: planifie (complet ou incrémental)
    Ops->>Prov: le runtime est-il READY ?
    Ops->>Eng: lance le run
    Eng->>Prov: exécute l'indexeur
    Prov-->>Eng: artefact .scip
    Eng->>Sto: prépare puis promeut le snapshot
    Eng-->>Ops: run SUCCEEDED
    Ops->>Eng: empreinte après le run
    alt espace de travail inchangé
        Ops->>Sto: promeut la nouvelle baseline
    else modifié pendant le run
        Note over Ops: baseline non promue
    end
    Ops-->>CLI: résumé du run
    CLI-->>Dev: résultat, code de sortie 0
```

| Participant | Classes (module) |
|---|---|
| CLI | `MinosLauncher`, `MinosCliRunner`, `IndexCommand` (`minos-cli`) ; l'application est ouverte par `MinosApplication.open(home)` |
| Orchestration de l'indexation | `ProjectIndexingUseCase` (`minos-application`), appelé par `LocalAutonomousIndexOperations` (`minos-cli`) |
| Moteur | `ProjectFingerprintService`, `ProjectDiscoveryService`, `ProjectInvalidationService`, `IndexerRegistry`, `IncrementalIndexingPlanner`, `IndexingLifecycleService` / `IndexingRunExecutor` (`minos-engine`) |
| Provider SCIP | `ProviderRuntimeManager` (port) et `IndexerExecutor` (`IndexingRuntimePorts`), réalisés par `minos-provider-scip` |
| Stockage | `IndexStateStore`, `SnapshotStager`, `SnapshotPromoter`, `ProjectFingerprintSnapshotStore` (ports d'`minos-engine`, réalisés par `minos-storage`) |

Points à retenir : l'empreinte est prise **avant** la découverte (spec [`decouverte-et-negociation`](../../../openspec/specs/decouverte-et-negociation/spec.md), « L'empreinte de référence est capturée avant la découverte ») ; la promotion du snapshot est
atomique (DATA-0006) ; la baseline d'empreinte n'est promue que si l'espace de travail n'a pas changé pendant le run
(`ProjectIndexingUseCase`).

### 2. Interroger un symbole

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Développeur
    participant CLI as CLI
    participant Q as Service de requête
    participant Sto as Stockage

    Dev->>CLI: minos find-symbol projet MyClass
    CLI->>Q: findSymbols(projet, critères)
    Q->>Sto: charge la vue du snapshot actif
    Sto-->>Q: vue de requête
    Q-->>CLI: symboles avec preuves
    CLI-->>Dev: texte ou JSON
```

| Participant | Classes (module) |
|---|---|
| CLI | `FindSymbolCommand` (`minos-cli`) |
| Service de requête | `ProjectQueryService.findSymbols` (`minos-application`), qui construit un `SymbolQueryService` |
| Stockage | `CodeKnowledgeSnapshotStore.loadActiveReadView` ; sans snapshot actif, la requête échoue (« project has no active symbol snapshot ») |

---

## 6.2 Scénario d'erreur — Provider SCIP indisponible

Ce scénario illustre le comportement lorsque le runtime d'un provider (par exemple `scip-java`) n'est pas installé ou n'est pas prêt.

### 1. `minos index` refuse de démarrer

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Développeur
    participant CLI as CLI
    participant Ops as Orchestration<br/>de l'indexation
    participant Eng as Registre<br/>d'indexeurs
    participant Prov as Provider SCIP

    Dev->>CLI: minos index projet
    CLI->>Ops: execute(projet, options)
    Ops->>Eng: négocie le provider
    alt aucun provider ne couvre les langages
        Eng-->>Ops: négociation incomplète
        Ops-->>CLI: échec « no qualified provider »
    else provider négocié
        Ops->>Prov: état du runtime ?
        Prov-->>Ops: NOT_INSTALLED ou BLOCKED + diagnostics
        Ops-->>CLI: échec « provider runtime is not ready »
    end
    CLI-->>Dev: « error: … » sur stderr, code 1
    Note over Ops: aucun run créé, aucun snapshot promu
```

| Participant | Classes (module) |
|---|---|
| CLI | `IndexCommand`, `CliCommandSupport.run` : message `error: …`, code `CliExitCodes.EXECUTION_ERROR` (= 1) |
| Orchestration de l'indexation | `ProjectIndexingUseCase.prepare` / `executeLocked` (`minos-application`) |
| Registre d'indexeurs | `IndexerRegistry.negotiate` (`minos-engine`) |
| Provider SCIP | `ManagedScipProviderRuntimeManager.inspect` (`minos-provider-scip`) : états `READY`, `BLOCKED`, `NOT_INSTALLED` |

### 2. Diagnostiquer et réparer

```mermaid
sequenceDiagram
    autonumber
    actor Dev as Développeur
    participant CLI as CLI
    participant Ops as Orchestration<br/>de l'indexation
    participant Prov as Provider SCIP

    Dev->>CLI: minos doctor
    CLI->>Ops: providers()
    Ops->>Prov: état de chaque provider
    Prov-->>CLI: états et diagnostics
    CLI-->>Dev: rapport, verdict READY ou ACTION_REQUIRED

    Dev->>CLI: minos tools install scip-java
    CLI->>Ops: installProvider(scip-java)
    alt Windows natif
        Ops->>Prov: demande l'installation
        Prov-->>CLI: refus avant tout téléchargement, nomme --via-wsl
        CLI-->>Dev: erreur, code 1
    else Linux
        Ops->>Prov: installe le provider géré
        Prov-->>CLI: READY, ou diagnostics restants
        CLI-->>Dev: état du provider
    end
```

| Participant | Classes (module) |
|---|---|
| CLI | `DoctorCommand`, `ToolsCommand` (`minos-cli`) |
| Orchestration de l'indexation | `LocalAutonomousIndexOperations.providers` et `installProvider` (`minos-cli`), sur `ProviderPlatformService.runtimes` et `installRuntime` (`minos-application`) |
| Provider SCIP | `ManagedScipProviderRuntimeManager.inspect` et `install` |

Le rapport de `doctor` contient aussi les commandes trouvées, le stockage privé et l'état du sandbox des workers
(`workerSandbox`, SEC-0070). La CLI les obtient par `HostDiagnosticsService` (`minos-application`), qui interroge
la sonde des sandboxes et le localisateur de commandes de la racine de composition, et lit la confidentialité des
emplacements de `MINOS_HOME` sans rien écrire. Sous Windows seulement, la section `wslJava` donne l'état des
prérequis de la voie WSL2 de l'indexation Java : `HostDiagnosticsService.wslJava()` interroge le port
`wslPrerequisiteDiagnostics()` de la racine de composition, que `minos-bootstrap` ne fournit que sous Windows.

---

## 6.3 Scénario d'exploitation — Démarrage du serveur MCP STDIO

Ce scénario décrit le démarrage de `minos mcp` en backend natif et la première requête MCP.

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client MCP
    participant L as Lanceur
    participant R as Routeur
    participant App as Application
    participant S as Serveur MCP
    participant Sto as Stockage

    Client->>L: lance « minos mcp »
    L->>R: run(home)
    R->>R: lit runtime/backend.properties
    Note over R: backend = NATIVE
    R->>App: ouvre l'application
    R->>S: démarre le serveur STDIO

    Client->>S: initialize
    S-->>Client: outils en lecture seule
    Client->>S: tools/call minos_find_symbols
    S->>App: findSymbols(projet, critères)
    App->>Sto: charge le snapshot actif
    Sto-->>App: vue de requête
    App-->>S: résultats bornés
    S-->>Client: JSON des symboles

    Client->>L: ferme l'entrée standard
    R->>App: ferme l'application
```

| Participant | Classes (module) |
|---|---|
| Lanceur | `MinosLauncher` puis `McpCommandLine` (`minos-cli`), qui lit `--tools`, puis résout la route par `META-INF/services` puis `McpLaunchRouteProvider` (`minos-app`) |
| Routeur | `McpBackendRouter` (`minos-app`) : valide `MINOS_HOME`, lit la configuration par `McpBackendConfigurationStore.loadOrMigrate` |
| Application | `MinosApplication.open(home)` (composée par `minos-bootstrap`) ; `ProjectQueryService.findSymbols` |
| Serveur MCP | `MinosMcpServer.run(application, profile)`, `McpToolProfile`, `MinosMcpTools`, `MinosApplicationMcpBackend` (`minos-mcp`) |
| Stockage | `CodeKnowledgeSnapshotStore.loadActiveReadView` (`minos-storage`) |

L'application reste ouverte pendant toute la session et n'est fermée qu'une fois, au retour du serveur.

---

## 6.4 Scénario d'exploitation — Bascule vers backend Docker

Quand `backend.properties` porte `backend=docker`, aucune application n'est ouverte côté hôte : le routeur relaie
la session MCP vers le conteneur.

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client MCP
    participant R as Routeur
    participant T as Transport Docker
    participant D as docker
    participant C as Conteneur

    Client->>R: minos mcp
    R->>R: lit runtime/backend.properties
    Note over R: backend = DOCKER
    R->>T: run(configuration)
    T->>D: docker version (sonde)
    D-->>T: version du démon
    T->>D: docker inspect (conteneur démarré ?)
    D-->>T: true
    T->>D: docker exec -i
    D->>C: MinosMcpServer
    C-->>Client: session MCP relayée
```

| Participant | Classes (module) |
|---|---|
| Routeur | `McpBackendRouter` (`minos-app`) |
| Transport Docker | `DockerMcpTransport` (`minos-app`) : sonde `docker version`, `docker inspect --format {{.State.Running}}`, identifiant et étiquette `io.minos.mcp.tools` si la liste réduite est demandée, puis `docker exec -i` ; délais bornés |
| Conteneur | `MinosMcpServer` exécuté dans l'image du backend Docker |
