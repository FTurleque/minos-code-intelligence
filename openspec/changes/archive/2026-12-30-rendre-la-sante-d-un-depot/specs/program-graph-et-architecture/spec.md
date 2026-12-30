## ADDED Requirements

### Requirement: La santé d'un dépôt réunit cycles, règles et activité sans score
`minos health <projet>` SHALL rendre les cycles entre modules, cherchés sans fichier de règles, les dépendances interdites observées quand `--rules` est donné, et les modules les plus modifiés sur la fenêtre `--days`, chacun avec ses limitations. Il SHALL NOT rendre de note, de rang ni de verdict global. Il SHALL sortir avec le code 0 dès que le rapport est rendu, même avec des cycles ou des violations.

#### Scenario: Projet avec un cycle
- **GIVEN** un projet Git où les modules `a` et `b` dépendent l'un de l'autre
- **WHEN** `minos health <projet> --format json` est exécuté sans `--rules`
- **THEN** la section d'architecture contient un cycle `["a","b"]`, la section d'activité contient les deux modules et la commande sort avec le code 0

#### Scenario: Aucun score
- **GIVEN** le même projet
- **WHEN** le rapport JSON est lu
- **THEN** aucune clé ne s'appelle `score`, `rank`, `grade`, `hotness` ni `verdict`

#### Scenario: Règle non tenue
- **GIVEN** un fichier de règles qui interdit la dépendance de `a` vers `b`
- **WHEN** la commande est exécutée avec `--rules`
- **THEN** la dépendance interdite figure dans la section d'architecture et la commande sort avec le code 0

#### Scenario: Aucune règle donnée
- **GIVEN** un projet sans cycle
- **WHEN** la commande est exécutée sans `--rules`
- **THEN** le rapport dit qu'aucune dépendance interdite n'a été donnée et reprend les limitations du graphe

#### Scenario: Activité tronquée
- **GIVEN** un historique dont une partie des fichiers modifiés dépasse la borne de lecture
- **WHEN** la commande est exécutée
- **THEN** le nombre de modules modifiés est rendu comme un minorant, en texte et en JSON

#### Scenario: Fichier de règles invalide
- **GIVEN** un fichier de règles qui contient une clé inconnue
- **WHEN** la commande est exécutée avec `--rules`
- **THEN** elle sort avec le code 1, nomme la clé et ne rend aucune section

### Requirement: Une section de santé indisponible est déclarée sans faire échouer le rapport
Une section qui ne peut pas être calculée SHALL être rendue indisponible avec une raison stable : `NO_MODULE_IN_SNAPSHOT`, `NOT_A_GIT_REPOSITORY`, `GIT_ACTIVITY_REFUSED`, `PROJECT_TREE_UNREADABLE` ou la raison de fraîcheur inconnue. Elle SHALL NOT être rendue vide ni omise. Un projet inconnu, l'absence de snapshot actif ou un échec du stockage SHALL faire échouer la commande avec le code 1.

#### Scenario: Projet hors de tout dépôt Git
- **GIVEN** un projet indexé dont la racine n'est dans aucun dépôt Git
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `NOT_A_GIT_REPOSITORY`, les cycles sont rendus et la commande sort avec le code 0

#### Scenario: Snapshot sans module
- **GIVEN** un projet Git dont le snapshot n'a aucun module
- **WHEN** la commande est exécutée
- **THEN** la section d'architecture est indisponible avec `NO_MODULE_IN_SNAPSHOT` et l'activité est rendue hors de tout module

#### Scenario: Dépôt Git refusé
- **GIVEN** un dépôt Git que MINOS refuse d'ouvrir parce que son propriétaire n'est pas l'utilisateur
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED` et ne contient aucune donnée de ce dépôt
- **AND** aucune sortie ne contient de chemin absolu

#### Scenario: Dépôt Git au format SHA-256
- **GIVEN** un projet indexé dont le dépôt Git emploie le format d'objets SHA-256
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED`, les cycles sont rendus et la commande sort avec le code 0

#### Scenario: Dépôt Git présent mais inutilisable
- **GIVEN** un projet indexé dont l'entrée `.git` existe et ne peut pas servir, par exemple avec un `HEAD` vide, sans dépôt valide au-dessus
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED`, jamais avec `NOT_A_GIT_REPOSITORY`

#### Scenario: Fichier illisible pendant la lecture de la fraîcheur
- **GIVEN** un projet indexé dont un fichier ne peut pas être lu
- **WHEN** la commande est exécutée avec `--freshness`
- **THEN** la section de fraîcheur est indisponible avec `PROJECT_TREE_UNREADABLE`, les autres sont rendues et la commande sort avec le code 0

#### Scenario: Projet jamais indexé
- **GIVEN** un projet enregistré sans snapshot actif
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et la sortie standard est vide

### Requirement: Les sections de santé portent sur le même snapshot
Les cycles, les règles et la répartition de l'activité par module SHALL venir d'une seule lecture du snapshot actif, dont le rapport donne l'identifiant. La fraîcheur SHALL n'être calculée qu'avec `--freshness`. Si le snapshot actif a changé entre-temps, la fraîcheur SHALL être rendue indisponible avec `SNAPSHOT_CHANGED`, jamais attribuée au snapshot du rapport.

#### Scenario: Fraîcheur non demandée
- **GIVEN** un projet indexé
- **WHEN** la commande est exécutée sans `--freshness`
- **THEN** l'arbre source n'est pas relu et la section dit que la fraîcheur n'a pas été demandée

#### Scenario: Fraîcheur demandée
- **GIVEN** un projet dont un fichier a été modifié depuis l'indexation
- **WHEN** la commande est exécutée avec `--freshness`
- **THEN** la section rend un fichier modifié et l'identifiant du même snapshot que le rapport

#### Scenario: Promotion entre deux lectures
- **GIVEN** un snapshot promu après la lecture de l'architecture et avant celle de la fraîcheur
- **WHEN** le rapport est rendu avec `--freshness`
- **THEN** la section de fraîcheur est indisponible avec `SNAPSHOT_CHANGED`
