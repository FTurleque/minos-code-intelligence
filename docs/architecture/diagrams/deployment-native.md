# Diagramme — Déploiement : backend natif

> Relu contre le code le 2026-12-29. La voie WSL2 de l'indexation Java sous Windows est détaillée dans
> [arc42 § 7.3 bis](../arc42/07-vue-deploiement.md). Les snapshots sont écrits en v3,
> v1 et v2 restent lisibles (ADR-0046). Le backend Docker est décrit dans la
> [variante de seq-mcp-startup.md](seq-mcp-startup.md#2-variante--backend-docker).
> Sources : `McpBackendRouter`, `McpBackendConfigurationStore`, `MinosApplication.open`, `minos-bootstrap`,
> `LocalStorageBackend`, `WslIndexWorker`, `ManagedScipProviderRuntimeManager` (outils sous `MINOS_HOME/tools`), ADR-0017, ADR-0021, ADR-0027, ADR-0037.

```mermaid
flowchart TB
    agent(["Agent IA<br/>client MCP"])
    ide["Plugin IntelliJ<br/>(Java 21)"]

    subgraph poste["Poste développeur (Windows ou Linux)"]
        direction TB
        subgraph jvm["Processus JVM minos"]
            direction TB
            launcher["MinosLauncher"]
            router["McpBackendRouter"]
            mcp["Serveur MCP STDIO<br/>lecture seule"]
            cli["Commandes CLI"]
            app["MinosApplication<br/>moteur, stockage local"]
        end
        home[("MINOS_HOME<br/>backend.properties, stores, tools")]
        indexers["Indexeurs SCIP<br/>(sous-processus confinés)"]
        wsl["Distribution WSL2<br/>scip-java, depuis Windows"]
        sources[("Sources du projet")]
    end

    agent -->|"MCP STDIO"| launcher
    ide -->|"CLI JSON versionné"| launcher
    launcher -->|"minos mcp"| router
    launcher -->|"autres commandes"| cli
    router --> mcp
    mcp --> app
    cli --> app
    router -.->|"lit"| home
    app --> home
    app -->|"lance"| indexers
    app -.->|"index --via-wsl"| wsl
    indexers -->|"lisent"| sources
    wsl -.->|"lit"| sources
```

| Élément | Réalisation |
|---|---|
| Processus JVM minos | `minos-app` (JAR ombré ou `minos.exe`) ; `MinosLauncher` vient de `minos-cli`, `McpBackendRouter` de `minos-app`, le serveur MCP de `minos-mcp` |
| MinosApplication | composée par `minos-bootstrap` (ServiceLoader) ; moteur de `minos-engine`, stockage de `minos-storage` (backend local) |
| MINOS_HOME | répertoires privés, dont `config`, `runtime/backend.properties`, `registry` (projets et workspaces), `symbol-snapshots`, `staged-snapshots`, `index-state`, `fingerprint-snapshots`, `semantic-index`, `runtime-observations`, `runs`, `locks`, `wsl-exchange`, `hosted-control-plane`, `tools` |
| Indexeurs | providers du [catalogue généré](../../developer/generated/product-facts.md#providers-qualifiés), lancés par `minos-runtime-local` et `minos-provider-scip` ; outils sous `MINOS_HOME/tools`, sauf ceux que l'opérateur fournit |
| Distribution WSL2 | sous Windows, scip-java est bloqué en natif et ne tourne que là ([SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) ; sous Linux, c'est un sous-processus comme les autres |

Éléments optionnels non dessinés : backend de stockage PostgreSQL / pgvector (`minos-storage`, `com.minos.storage.postgresql`, câblé par
`minos-bootstrap`), couche sémantique (`disabled | local-hash | ollama`), plan de contrôle tenant.
