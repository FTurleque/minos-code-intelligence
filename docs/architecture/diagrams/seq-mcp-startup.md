# Diagramme — Démarrage du serveur MCP STDIO

> Relu contre le code le 2026-12-30. La classe du routeur est `McpBackendRouter`. Les noms exacts sont dans les tableaux.
> Sources : `MinosLauncher.main` (cas `minos mcp`), `McpLaunchRouteProvider`, `McpBackendRouter`,
> `McpBackendConfigurationStore`, `McpCommandLine`, `McpToolProfile`, `MinosMcpServer`, `MinosMcpTools`, ARCH-0017, ARCH-0069, ARCH-0068.

## 1. Backend natif

```mermaid
sequenceDiagram
    autonumber
    actor Client as Client MCP
    participant L as Lanceur
    participant R as Routeur
    participant App as Application
    participant S as Serveur MCP
    participant Sto as Stockage

    Client->>L: lance « minos mcp », avec ou sans --tools
    L->>L: lit le choix, ou refuse (code 2)
    L->>R: run(home, outils)
    R->>R: lit runtime/backend.properties
    Note over R: backend = NATIVE
    R->>App: ouvre l'application
    R->>S: démarre le serveur STDIO avec les outils choisis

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

Sans `--tools`, ou avec `all`, le serveur publie tout le catalogue ; avec `core`, il publie la liste réduite de
`McpToolProfile`. Un choix refusé n'ouvre ni `MINOS_HOME` ni Docker.

## 2. Variante : backend Docker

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
    R->>T: run(configuration, outils)
    T->>D: docker version (sonde)
    D-->>T: version du démon
    T->>D: docker inspect (conteneur démarré ?)
    D-->>T: true
    opt --tools core
        T->>D: docker inspect (identifiant et étiquette io.minos.mcp.tools)
        D-->>T: identifiant et all,core, sinon refus (code 1)
    end
    T->>D: docker exec -i, avec --tools core et l'identifiant s'il est choisi
    D->>C: MinosMcpServer
    C-->>Client: session MCP relayée
```

| Participant | Classes (module) |
|---|---|
| Routeur | `McpBackendRouter` (`minos-app`) |
| Transport Docker | `DockerMcpTransport` (`minos-app`) : sonde `docker version`, `docker inspect --format {{.State.Running}}`, identifiant et étiquette `io.minos.mcp.tools` si la liste réduite est demandée, puis `docker exec -i` ; délais bornés |
| Conteneur | `MinosMcpServer` exécuté dans l'image du backend Docker |
