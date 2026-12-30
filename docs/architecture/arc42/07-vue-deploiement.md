# Section 7 — Vue de déploiement

> Preuves : ARCH-0069, `minos-app/pom.xml` (shade, jar, failsafe),
> `scripts/dev/start-test-postgres.sh` (serveur PostgreSQL de test),
> `docs/developer/TOOLCHAIN_POLICY.md` (Windows + Linux), ARCH-0027 (IntelliJ Java 21).
>
> Relu contre le code le 2026-12-29, commit 37522a32f.

---

## 7.1 Environnements

| Environnement | Description |
|--------------|-------------|
| **Poste développeur Windows** | Installation principale : setup Inno Setup, `minos.exe` et son runtime Java produits par jpackage |
| **Poste développeur Linux** | JAR ombré (`minos-code-intelligence-<version>-all.jar`) lancé par `java -jar`. macOS n'est pas qualifié : la CI ne teste que Windows et Linux |
| **CI (GitHub Actions / pipeline local)** | Build Maven `./mvnw clean verify` ; sous Linux, tests PostgreSQL contre le conteneur pgvector démarré par `scripts/dev/start-test-postgres.sh` (Docker Desktop et le `.ps1` en local Windows) |
| **Container Docker (opt-in)** | Backend de requête MCP, en lecture seule (ARCH-0069) ; n'indexe pas (SEC-0074) |

---

## 7.2 Diagramme de déploiement — Backend natif (mode principal)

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
| MINOS_HOME | répertoires privés, dont `config`, `runtime/backend.properties`, `registry` (projets et workspaces), `symbol-snapshots`, `staged-snapshots`, `index-state`, `fingerprint-snapshots`, `semantic-index`, `semantic-projections`, `runtime-observations`, `cli-index-history`, `runs`, `local-provider-workspaces`, `sandbox`, `wsl-exchange`, `remote-cache`, `distributed-artifacts`, `distributed-workers`, `locks`, `retention-locks`, `remote-index-leases`, `hosted-control-plane`, `logs/internal-failures`, `intellij/process-ownership` (écrit par le plugin sous Windows), `tools` ; avec PostgreSQL, `postgresql-snapshot-scratch`. Chaque dossier apparaît à son premier usage |
| Indexeurs | providers du [catalogue généré](../../developer/generated/product-facts.md#providers-qualifiés), lancés par `minos-runtime-local` et `minos-provider-scip` ; outils sous `MINOS_HOME/tools`, sauf ceux que l'opérateur fournit |
| Distribution WSL2 | sous Windows, scip-java est bloqué en natif et ne tourne que là (SEC-0074, § 7.3 bis) ; sous Linux, c'est un sous-processus comme les autres |

Éléments optionnels non dessinés : backend de stockage PostgreSQL / pgvector (`minos-storage`, `com.minos.storage.postgresql`, câblé par
`minos-bootstrap`), couche sémantique (`disabled | local-hash | ollama`), plan de contrôle tenant, explorateur
sémantique en HTTP sur la boucle locale (`minos-explorer`, ARCH-0082).

---

## 7.3 Diagramme de déploiement — Backend Docker (opt-in)

```mermaid
flowchart LR
    agent(["Agent IA<br/>client MCP"])
    subgraph hote["Poste hôte (Windows ou Linux)"]
        router["minos mcp, McpBackendRouter<br/>backend=docker"]
        config[("runtime/backend.properties")]
        donnees[("Données Docker<br/>MINOS_HOME des conteneurs")]
        projets[("Projets inscrits")]
        subgraph demon["Docker Daemon"]
            mcp["minos-mcp<br/>serveur MCP STDIO"]
        end
    end
    agent -->|"MCP STDIO"| router
    router -.->|"lit le backend et le nom du conteneur"| config
    router -->|"docker exec -i"| mcp
    mcp -->|"lecture seule"| donnees
    mcp -->|"lecture seule"| projets
```

Docker est un backend de **requête**. Aucun conteneur n'exécute de provider, et le plan d'administration (`minos-admin`) refuse
l'indexation ([SEC-0074](../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)). Les autres conteneurs, les réseaux et les
volumes de la pile connectée sont dans le [diagramme de déploiement Docker](../diagrams/application/deployment-docker-connecte.md).

---

## 7.3 bis Diagramme de déploiement — Indexation Java depuis Windows par WSL2

`minos index <projet> --via-wsl` (ADR SEC-0074) : l'installation Windows lance scip-java dans une distribution WSL2,
avec son propre jar, et importe l'artefact vérifié. La distribution n'exécute que le provider, sans promotion ni
rétention ; ses réglages (JDK du projet, dépôt Maven désigné, scip-java installé) sont ceux de son `~/.minos`.

```mermaid
flowchart LR
    subgraph win["«node» Poste Windows"]
        cli_w["minos.exe : index --via-wsl"]
        home_w[("MINOS_HOME Windows<br/>snapshots, wsl-exchange")]
        jar_w[["lib/minos.jar"]]
    end
    subgraph wsl["«node» Distribution WSL2 (systemd)"]
        scope["scope systemd utilisateur<br/>Delegate=yes"]
        worker["java -cp minos.jar<br/>internal wsl-worker"]
        sandbox["bubblewrap + cgroup v2<br/>réseau DENY"]
        scip["scip-java, Maven hors ligne"]
        home_l[("~/.minos de la distribution<br/>config, tools")]
        repo[("dépôt Maven désigné<br/>lecture seule")]
    end
    cli_w -->|"wsl.exe --exec, environnement en liste d'autorisation"| scope
    scope --> worker --> sandbox --> scip
    worker --> home_l
    scip --> repo
    worker -. "jar et projet par /mnt/&lt;lecteur&gt;" .-> jar_w
    worker -->|"bundle v3 par /mnt/&lt;lecteur&gt;"| home_w
    cli_w -->|"vérification, copie sous le run, promotion atomique"| home_w
```

---

## 7.4 Protocoles

| Protocole | Usage | Participants |
|-----------|-------|-------------|
| STDIO / JSON-RPC 2.0 | Transport MCP | Agent IA ↔ MinosMcpServer |
| ProcessBuilder / STDIO | Lancement indexeurs | minos-runtime-local → indexeurs SCIP |
| JDBC | Stockage PostgreSQL (opt-in) | minos-storage (PostgreSQL) → PostgreSQL |
| JGit (in-process) | Lecture Git | minos-integration-git → dépôt Git local |
| docker exec -i | Relay STDIO Docker | McpBackendRouter → conteneur MINOS |
| JSON / STDOUT | Export NEXUS | minos-nexus → orchestrateur NEXUS |
| Fichier binaire à format versionné | Snapshots MINOS ([dossier `persistance-snapshots`](../diagrams/capacites/persistance-snapshots.md)) | minos-storage (local) → système de fichiers |
| HTTP en boucle locale (opt-in) | Exploration de l'index sémantique | navigateur → minos-explorer |
