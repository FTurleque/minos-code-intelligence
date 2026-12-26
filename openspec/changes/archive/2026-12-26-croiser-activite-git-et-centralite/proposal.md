## Why

MINOS rend deux signaux sur un projet sans jamais les rapprocher. L'activité Git dit où le code change, par fichier et
par zone de répertoires (`minos-domain/src/main/java/com/minos/domain/git/FileActivity.java:6-12`). L'architecture dit
quels modules sont les plus dépendus (`minos-application/src/main/java/com/minos/architecture/ArchitectureModuleCentrality.java:17-26`).
Un développeur qui cherche où un refactoring rapporte le plus doit lancer `minos git-activity` et `minos architecture`,
puis rapprocher à la main des zones de répertoires et des modules.

Le rapprochement est possible sans donnée nouvelle : chaque module a un chemin relatif
(`minos-application/src/main/java/com/minos/architecture/ArchitectureModule.java:14-17`), et chaque fichier actif a le sien.

## What Changes

- Nouvelle commande `minos hotspots <projet>` : une ligne par module, avec son activité Git sur la fenêtre et sa centralité.
- Les deux signaux sont rendus côte à côte, chacun avec sa nature ; aucun score combiné n'est calculé.
- Les fichiers actifs hors de tout module sont comptés à part.
- Aucune identité d'auteur n'est rendue : seulement des nombres de commits et de fichiers.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : trois exigences ajoutées (activité par module, signaux séparés sans score, fichiers hors module comptés).

## Hors périmètre

- Un outil MCP : à proposer après `rendre-l-activite-git-par-le-mcp`, avec le même rendu.
- Un classement par « importance » : l'activité n'est pas l'importance (`docs/user/intellij-plugin.md`, « Git Activity »).
- Le couplage temporel entre fichiers (fichiers modifiés ensemble) et la complexité du code.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'activité Git est rendue par fichier et par zone de répertoires | [Existant vérifié] | `FileActivity.java:6-12`, `minos-domain/src/main/java/com/minos/domain/git/ZoneActivity.java:6-11` |
| La centralité est rendue par module | [Existant vérifié] | `ArchitectureModuleCentrality.java:17-26` |
| Un module porte un chemin relatif | [Existant vérifié] | `ArchitectureModule.java:14-17` |
| La documentation interdit de déduire l'importance de la fréquence des commits | [Existant vérifié] | `docs/user/intellij-plugin.md`, « Git Activity » |
| Bornes de la fenêtre reprises de `git-activity` | [Existant vérifié] | `minos-cli/src/main/java/com/minos/cli/command/GitActivityCommand.java:39-42` |
| Rattachement d'un fichier au module de plus long chemin préfixe | [Proposition] | design, D2 |

## Impact

- **Modules du reactor** : `minos-application` (nouveau service, packages `architecture` et Git applicatif), `minos-cli`, `minos-bootstrap` (composition), `minos-app` (golden).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, additif (ARCH-0016) — une commande. Les autres surfaces sont inchangées.
- **ADR** : aucun nouveau ; DATA-0019 (faits Git) respecté.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-remote-distributed-consistency.py`, `scripts/architecture/check-module-boundaries.py`, scopes JaCoCo.
- **Plateformes** : Windows et Linux — identique ; chemins comparés avec `/`.
- **Documentation durable et diagrammes** : `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/multi-repo-git.md`, `product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/analyse-git.md`, notes de version.

## Questions ouvertes

Aucune question bloquante.
