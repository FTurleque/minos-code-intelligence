## ADDED Requirements

### Requirement: L'activité Git est rendue par module d'architecture
`minos hotspots <projet>` SHALL rendre, pour chaque module du snapshot actif, son activité Git sur la fenêtre (`commitTouches`, `changedFileCount`, `lastChangedAt`) et sa centralité (`incomingModuleCount`, `outgoingModuleCount`, `incomingDependencyCount`). Un fichier SHALL être rattaché au module dont le chemin relatif est son plus long préfixe de répertoires. Les lignes SHALL être triées par `commitTouches` décroissant, puis par chemin de module.

#### Scenario: Deux modules, un seul actif
- **GIVEN** un projet de modules `packages/api` et `packages/db`, dont trois commits de la fenêtre modifient chacun un fichier de `packages/api`
- **WHEN** `minos hotspots <projet> --format json` est exécuté
- **THEN** la première ligne est `packages/api` avec `commitTouches` à 3, la seconde `packages/db` avec `commitTouches` à 0
- **AND** les compteurs de centralité de chaque ligne s'accordent avec les arêtes `moduleDependencies` que rend `minos architecture --format json`

#### Scenario: Modules imbriqués
- **GIVEN** des modules `app` et `app/plugins/x`, et un commit qui modifie `app/plugins/x/src/a.ts`
- **WHEN** la commande est exécutée
- **THEN** le fichier est compté dans `app/plugins/x` et pas dans `app`

#### Scenario: Préfixe de nom, pas de répertoire
- **GIVEN** des modules `core` et `core-utils`, et un commit qui modifie `core-utils/a.ts`
- **WHEN** la commande est exécutée
- **THEN** le fichier est compté dans `core-utils` et pas dans `core`

#### Scenario: Fenêtre bornée
- **WHEN** la commande est exécutée avec `--days` à 0, à 1, à 3650 puis à 3651
- **THEN** les valeurs 0 et 3651 sont des erreurs d'usage (code 2) et les deux autres sont acceptées

### Requirement: Les signaux d'activité et de centralité restent séparés
La sortie de `minos hotspots` SHALL rendre l'activité comme un fait Git et la centralité comme une dérivation, chacune avec sa nature, et SHALL NOT calculer de score, de rang ni de classement qui les combine. Elle SHALL porter la limitation `ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE` et reprendre les limitations de l'activité Git et du graphe d'architecture.

#### Scenario: Aucun score combiné
- **GIVEN** un projet de deux modules
- **WHEN** `minos hotspots <projet> --format json` est exécuté
- **THEN** aucune clé de ligne ne s'appelle `score`, `rank` ni `hotness`, et `limitations` contient `ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE`

#### Scenario: Historique tronqué déclaré
- **GIVEN** un dépôt dont la fenêtre contient plus de commits que `--max-commits`
- **WHEN** la commande est exécutée
- **THEN** `historyTruncated` vaut vrai, comme pour `minos git-activity`

#### Scenario: Aucune identité d'auteur
- **GIVEN** un dépôt de test dont l'auteur a un nom et un e-mail connus du test
- **WHEN** la commande est exécutée en texte et en JSON
- **THEN** aucune sortie ne contient ce nom ni cet e-mail

### Requirement: L'activité hors de tout module est comptée à part
Les fichiers de la fenêtre qui ne sont dans aucun module SHALL être comptés dans `unassigned` (`commitTouches`, `changedFileCount`) et SHALL NOT être attribués à un module. Un projet dont le snapshot n'a aucun module SHALL rendre toute l'activité dans `unassigned`, avec la limitation `NO_MODULE_IN_SNAPSHOT`.

#### Scenario: Fichier à la racine
- **GIVEN** un projet de modules `packages/api` et `packages/db`, et un commit qui modifie `README.md`
- **WHEN** la commande est exécutée
- **THEN** `unassigned.commitTouches` vaut 1 et aucun module ne compte ce fichier

#### Scenario: Snapshot sans module
- **GIVEN** un projet dont le snapshot n'a aucun module et dont la fenêtre contient deux commits
- **WHEN** la commande est exécutée
- **THEN** la liste des modules est vide, `unassigned.commitTouches` compte les fichiers des deux commits et `limitations` contient `NO_MODULE_IN_SNAPSHOT`

#### Scenario: Somme conservée
- **GIVEN** le projet du premier scénario de cette exigence
- **WHEN** la commande est exécutée
- **THEN** la somme des `commitTouches` des modules et de `unassigned` égale le nombre de couples commit-fichier de la fenêtre
