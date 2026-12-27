## Why

Un index publié par `import-scip` ou `index --scip` ne dit pas à quel module appartient chaque symbole.
`LocalProjectOperations` ne transmet que la valeur de `--module`, absente par défaut
(`minos-application/src/main/java/com/minos/application/LocalProjectOperations.java:152-166`), alors que l'indexation
autonome rattache chaque symbole par `ModuleAssignmentRule`
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycle.java:173-185`).

Conséquence : sur le même projet, `architecture-check` refuse le snapshot, `hotspots` rend une liste vide et le filtre
`--module` est refusé, avec pour seul remède une réindexation que l'utilisateur d'un index importé ne peut pas toujours faire.

## What Changes

Type : correction fonctionnelle, additive.

- L'import découvre le projet et rattache chaque symbole local à son module, par la règle de l'indexation autonome.
- `--module <id>` garde son sens : la valeur donnée vaut pour tous les symboles.
- Si la découverte échoue, l'import réussit sans module et le diagnostic de l'import le dit.
- L'identifiant de snapshot par défaut distingue deux imports du même artefact dont le contenu publié diffère.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `program-graph-et-architecture` : trois exigences ajoutées.

## Hors périmètre

- Les snapshots déjà importés : ils gardent leur contenu ; un nouvel import les remplace.
- Les symboles externes et les fichiers hors de tout module, qui restent sans module.
- L'indexation autonome et la voie WSL, qui rattachent déjà.
- Un outil MCP d'import : le MCP reste en lecture seule.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'import ne transmet que `--module` | [Existant vérifié] | `LocalProjectOperations.java:152-166` |
| L'indexation autonome rattache par symbole, jamais par portée | [Existant vérifié] | `ScipProjectSnapshotLifecycle.java:168-185` |
| Une découverte est déjà disponible dans `application` | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/ProjectInspectionService.java`, `discoveryService.discover` |
| L'identifiant par défaut dérive du seul contenu de l'artefact, et l'importeur le revérifie | [Existant vérifié] | `LocalProjectOperations.java:157-161`, `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporter.java:220-226` |
| Avec PostgreSQL, un même identifiant et un contenu différent est un conflit | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java:338-357` ; DATA-0085, point 8 |
| Traiter ce défaut | [Décision] | propriétaire, 2026-12-26 |

## Impact

- **Modules du reactor** : `minos-application`, `minos-engine` (`ScipSymbolSnapshotRequest`), `minos-provider-scip`, `minos-app` (tests).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : `import-scip`, `index --scip` et `importScip` de l'API publient des symboles avec module. La valeur du `snapshotId` par défaut change de forme ; c'est un identifiant opaque. Une session d'exécution (`runtime`) exportée avant un réimport cite l'ancien identifiant et sera refusée : l'exporter de nouveau. `moduleId`, déjà présent dans les sorties, est renseigné partout où ces snapshots sont lus.
- **ADR** : aucun nouveau. ARCH-0064 (règle de module dans le cœur, format SCIP dans l'adaptateur), ARCH-0016 (additif) et DATA-0085, point 8 (un contenu différent reste un conflit) sont respectés.
- **Gates à rejouer** : `scripts/architecture/check-module-boundaries.py`, `scripts/docs/check-current-docs.py`, `scripts/remediation/check-post-mne.py` (littéraux de `ScipProjectSnapshotLifecycle.java`).
- **Plateformes** : Windows et Linux, identifiants de module identiques.
- **Documentation durable et diagrammes** : `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/indexing-and-storage.md`, `docs/user/release-notes/unreleased.md`, dossier `program-graph-et-architecture.md`.

## Questions ouvertes

Aucune.
