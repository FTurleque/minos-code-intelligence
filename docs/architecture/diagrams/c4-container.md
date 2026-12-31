# Diagramme — Modules du reactor Maven, par couche

> Vue de niveau 2, volontairement simplifiée : une flèche relie des couches, pas chaque paire de modules. Les
> arêtes Maven exactes sont dans [module-dependencies.md](module-dependencies.md) (fichier généré, qui fait foi).
> Détail de chaque module : [arc42 § 5.2](../arc42/05-vue-blocs.md). Preuves : `pom.xml` (14 modules),
> ARCH-0042 (racine de composition dans `minos-bootstrap`), ARCH-0068.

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

Deux familles d'arêtes réelles sont dessinées pour ne pas masquer la dette : la flèche pointillée `surfaces → minos-engine` (les surfaces consomment encore des types du moteur ; ARCH-0068 la déclare, ARCH-0042 point 13 vise à la résorber) et la boucle sur « Adaptateurs » (`minos-provider-scip` → `minos-storage` et `minos-runtime-local`). Le détail exact est dans [module-dependencies.md](module-dependencies.md), fichier généré qui fait foi.
