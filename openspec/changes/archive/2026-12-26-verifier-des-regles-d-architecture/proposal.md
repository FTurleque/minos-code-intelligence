## Why

MINOS dérive le graphe des dépendances entre modules d'un projet
(`minos-application/src/main/java/com/minos/architecture/ArchitectureDependencyGraph.java:17-27`) et le rend en texte,
JSON, Mermaid ou DOT (`minos-cli/src/main/java/com/minos/cli/command/ArchitectureCommand.java:18-26`). Il ne sait pas
répondre à la question suivante : « ce graphe respecte-t-il les règles que je me suis fixées ? ». La commande sort
toujours avec le code 0 (`ArchitectureCommand.java:38-41`), et aucun code du package `architecture` ne cherche de cycle.

Le dépôt de MINOS tient lui-même ses frontières par des gates écrits à la main
(`scripts/architecture/check-module-boundaries.py`, règles Archgate) : la vérification existe, mais hors du produit, et
pour ce seul dépôt.

## What Changes

- Nouvelle commande `minos architecture-check <projet> --rules <fichier>` : confronte le graphe de modules du snapshot actif à un fichier de règles.
- Deux règles : dépendance interdite d'un module vers un autre, et absence de cycle entre modules.
- Code de sortie 0 sans violation observée, 1 avec au moins une violation ; chaque violation nomme la règle, les modules et un échantillon de dépendances.
- Le verdict d'un graphe incomplet est « aucune violation observée », jamais « conforme » : les limitations du graphe sont reprises.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `program-graph-et-architecture` : quatre exigences ajoutées (dépendance interdite, cycle, fichier de règles validé, verdict qui ne prouve pas la conformité).

## Hors périmètre

- Lire les règles dans le dépôt analysé : un dépôt n'est pas de confiance ; le fichier est désigné par l'opérateur.
- Un outil MCP : un chemin de fichier en argument divulguerait l'arborescence du poste ; à proposer avec des règles enregistrées, si le besoin apparaît.
- Des règles sur les packages, les couches ou les symboles : seules les dépendances entre modules sont agrégées aujourd'hui.
- Remplacer `check-module-boundaries.py` ou Archgate dans ce dépôt.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le graphe porte des arêtes module vers module, avec compte et échantillon | [Existant vérifié] | `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleDependency.java:16-23` |
| La commande `architecture` n'a pas de verdict | [Existant vérifié] | `ArchitectureCommand.java:38-41` |
| Aucune détection de cycle dans le package | [Existant vérifié] | recherche de « cycle » dans `minos-application/src/main/java/com/minos/architecture/` : aucune occurrence |
| Le graphe agrège les dépendances persistées, pas les occurrences | [Existant vérifié] | spec `program-graph-et-architecture`, « L'architecture déclare les références par occurrence non agrégées » |
| Un précédent lit des règles dans le dépôt analysé et le déclare | [Existant vérifié] | `minos-application/src/main/java/com/minos/program/analysis/JavaSourceProgramGraphProvider.java:23` ; exigence « Les règles de sécurité fournies par le dépôt analysé sont déclarées » |
| Format JSON des règles, version 1 | [Proposition] | design, D2 |

## Impact

- **Modules du reactor** : `minos-application` (package `architecture`), `minos-cli`, `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, additif (ARCH-0016) — une commande. Les autres surfaces sont inchangées.
- **ADR** : aucun nouveau. Le format du fichier de règles devient un contrat versionné : à consigner dans `docs/user/architecture-graph.md`.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-private-io.py` (lecture du fichier de règles), `scripts/quality/check-partial-result-consumers.py`, scopes JaCoCo.
- **Plateformes** : Windows et Linux — identique ; les modules sont désignés par leur chemin relatif avec `/`.
- **Documentation durable et diagrammes** : `docs/user/architecture-graph.md`, `docs/user/cli.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/program-graph-et-architecture.md`, notes de version.

## Questions ouvertes

Aucune question bloquante. Le format des règles (D2) est à confirmer par le propriétaire avant l'application.
