## ADDED Requirements

### Requirement: Le MCP dit si les sources ont changé depuis l'indexation
L'outil `minos_snapshot_freshness` SHALL rendre `state` à `FRESH` quand l'empreinte courante de l'arbre égale celle de la dernière indexation, à `STALE` sinon, avec `addedCount`, `modifiedCount`, `removedCount`, `buildDefinitionChanged`, `snapshotId` et au plus `limit` chemins relatifs dans `changedFiles` (1 à 1000, défaut 100). Sans référence d'empreinte lisible, sans snapshot actif ou sans racine disponible, `state` SHALL valoir `UNKNOWN` avec une raison.

#### Scenario: Arbre inchangé
- **GIVEN** un projet indexé dont aucun fichier n'a changé
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `FRESH`, les trois compteurs valent 0 et `changedFiles` est vide

#### Scenario: Fichier modifié
- **GIVEN** le même projet, dont un fichier source a été modifié après l'indexation
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `STALE`, `modifiedCount` vaut 1 et `changedFiles` contient le chemin relatif de ce fichier

#### Scenario: Fichier ajouté et fichier supprimé
- **GIVEN** un projet indexé auquel un fichier a été ajouté et dont un autre a été supprimé
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `addedCount` et `removedCount` valent 1 et `state` vaut `STALE`

#### Scenario: Échantillon borné
- **GIVEN** un projet indexé dont 150 fichiers ont été modifiés
- **WHEN** `minos_snapshot_freshness` est appelé sans `limit`, puis avec `limit` à 1000
- **THEN** le premier appel rend 100 chemins et `truncated` à vrai, le second 150 chemins et `truncated` à faux
- **AND** `modifiedCount` vaut 150 dans les deux cas

#### Scenario: Référence absente
- **GIVEN** un projet dont le snapshot actif n'a pas de référence d'empreinte
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `UNKNOWN` et `reason` vaut `NO_FINGERPRINT_BASELINE`, sans compteur

#### Scenario: Aucun chemin absolu
- **GIVEN** un projet dont la racine est connue du test
- **WHEN** `minos_snapshot_freshness` rend des fichiers modifiés
- **THEN** aucun chemin rendu n'est absolu et la réponse ne contient pas le chemin de la racine

### Requirement: La lecture de fraîcheur n'écrit rien et n'interroge aucun provider
`minos_snapshot_freshness` SHALL NOT écrire dans `MINOS_HOME`, prendre un bail d'indexation, négocier un provider, inspecter un runtime ni lancer de processus. Il SHALL répondre pendant une indexation, avec l'état du snapshot actif.

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un `MINOS_HOME` peuplé que le processus ne peut pas écrire
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** l'état est rendu et aucun fichier n'est créé ni modifié sous `MINOS_HOME`

#### Scenario: Aucun provider sollicité
- **GIVEN** une application de test dont le registre d'indexeurs compte ses négociations et ses inspections de runtime
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** les deux compteurs valent 0
- **AND** le même appel a bien lu l'empreinte de référence, ce qui prouve qu'il a travaillé

#### Scenario: Indexation en cours
- **GIVEN** un projet dont une indexation tient le bail
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** il répond sans attendre le bail

### Requirement: Une fraîcheur réutilisée est déclarée
Le résultat d'une lecture de fraîcheur SHALL être réutilisé pour le même projet et le même snapshot pendant au plus 5 secondes, sans relire l'arbre. Toute réponse SHALL porter la limitation `FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO`.

#### Scenario: Deux appels dans le délai
- **GIVEN** un service de fraîcheur dont l'horloge et le compteur de lectures de l'arbre sont ceux du test
- **WHEN** l'outil est appelé deux fois à moins de 5 secondes d'écart
- **THEN** l'arbre est lu une fois et les deux réponses sont identiques

#### Scenario: Appel après le délai
- **GIVEN** le même service, et un fichier modifié entre les deux appels
- **WHEN** le second appel survient plus de 5 secondes après le premier
- **THEN** l'arbre est relu et le second appel rend `STALE`

#### Scenario: Nouveau snapshot dans le délai
- **GIVEN** un résultat mémorisé pour un snapshot
- **WHEN** une indexation publie un autre snapshot puis l'outil est rappelé dans le délai
- **THEN** le résultat mémorisé n'est pas réutilisé
