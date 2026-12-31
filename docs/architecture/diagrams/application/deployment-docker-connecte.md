# Diagramme de déploiement — pile Docker connectée

> **Module** : `application` · **Type** : diagramme de déploiement · **Question** : quels conteneurs la pile Docker « connectée » démarre-t-elle, et par quels réseaux et volumes se parlent-ils ?

```mermaid
flowchart TB
    agent(["Agent IA, client MCP"])
    subgraph hote["Hôte Docker"]
        projets[("Projets exposés, un montage par projet")]
        donnees[("MINOS_DATA_DIR, MINOS_HOME")]
        subgraph runtimeNet["Réseau minos-runtime (internal)"]
            mcp["minos-mcp, image de requête"]
            admin["minos-admin, image d'administration"]
            pg[("minos-postgres, pgvector, profil postgresql")]
            ollama["minos-ollama, profil ollama"]
            explorer["minos-explorer, image de requête, profil explorer"]
            pgadmin["minos-pgadmin, profil pgadmin"]
        end
        subgraph sansReseau["Tâches ponctuelles sans réseau"]
            boot["minos-bootstrap, init-project-mounts"]
            dataBoot["minos-data-bootstrap"]
            toolsBoot["minos-tools-bootstrap"]
            probe["minos-provider-probe"]
            ollamaBoot["minos-ollama-bootstrap"]
        end
        outils[("volume minos-provider-tools")]
    end
    internet(["Réseau externe"])

    agent -->|"docker exec, MCP STDIO"| mcp
    mcp -->|"lecture seule"| donnees
    mcp -->|"lecture seule"| projets
    mcp -->|"lecture seule"| outils
    admin -->|"administration, écrit"| donnees
    admin -->|"lecture seule"| projets
    admin -->|"lecture seule"| outils
    admin -->|"minos-admin-egress"| internet
    mcp -.->|"optionnel"| pg
    mcp -.->|"optionnel, embeddings"| ollama
    explorer -->|"lecture seule"| donnees
    explorer -->|"lecture seule"| outils
    explorer -.->|"optionnel"| pg
    explorer -.->|"optionnel, embeddings"| ollama
    pgadmin -->|"inspection"| pg
    toolsBoot -->|"copie les outils"| outils
    dataBoot -->|"droits"| donnees
    boot -->|"table des montages"| donnees
    probe -->|"lecture seule"| outils
```

## Lecture

- Aucun conteneur n'exécute de provider ([SEC-0074](../../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) : `minos index` est refusé dans `minos-admin`, l'indexation se fait sur l'hôte natif.
- Séparation lecture / écriture : `minos-mcp` monte tout en lecture seule ; `minos-admin` administre (`doctor`, `tools`, `project add`) et écrit dans `MINOS_HOME`, comme les tâches ponctuelles qui préparent ce dossier.
- `minos-runtime` est un réseau `internal: true` : aucune sortie vers l'extérieur. `minos-admin` rejoint en plus `minos-admin-egress`, qui lui donne une sortie réseau. `minos-explorer` et `minos-pgadmin` rejoignent chacun un réseau d'entrée (`minos-explorer-ingress`, `minos-inspect-ingress`), non dessiné, qui publie leur port sur `127.0.0.1` et leur laisse aussi une sortie réseau.
- `minos-postgres`, `minos-ollama`, `minos-explorer` et `minos-pgadmin` ne démarrent qu'avec leur profil Compose ; `minos-mcp` et `minos-explorer` dépendent des deux premiers avec `required: false` ; `minos-pgadmin` exige `minos-postgres`. `minos-admin` ne déclare aucune dépendance envers eux et les joint par `minos-runtime`.
- Les projets ne sont pas montés par ce fichier : le script d'administration génère `compose-mcp.projects.yaml`, un montage en lecture seule par projet exposé, pour `minos-mcp` et `minos-admin`.
- Les tâches ponctuelles tournent en `network_mode: none`. Le service Compose `minos-bootstrap` est une commande du JAR, à ne pas confondre avec le module Maven du même nom.
- Non dessinés : les volumes de `minos-postgres`, de `minos-ollama` (préparé par `minos-ollama-bootstrap`) et de `minos-pgadmin`. `compose-mcp.prod.yaml` est la variante sans PostgreSQL, Ollama, explorateur ni pgAdmin.

## Sources

- `docker/compose-mcp.connected.yaml` — services, profils, réseaux, volumes, montages
- `docker/compose-mcp.prod.yaml` — variante de production, liste des services
- `docker/scripts/mcp-lifecycle.ps1` — fichier Compose généré des projets exposés
