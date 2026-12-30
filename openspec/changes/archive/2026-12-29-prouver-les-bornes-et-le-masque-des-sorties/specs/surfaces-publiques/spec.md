## MODIFIED Requirements

### Requirement: Le MCP dit si les sources ont changé depuis l'indexation
L'outil `minos_snapshot_freshness` SHALL rendre `state` à `FRESH` quand l'empreinte des fichiers de l'arbre égale celle de la dernière indexation, à `STALE` sinon, avec `addedCount`, `modifiedCount`, `removedCount`, `buildDefinitionChanged`, `snapshotId` et au plus `limit` chemins relatifs dans `changedFiles` (1 à 1000, défaut 100). Sans référence d'empreinte lisible, sans snapshot actif ou sans racine disponible, `state` SHALL valoir `UNKNOWN` avec une raison.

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

#### Scenario: Liste coupée au maximum de l'outil
- **GIVEN** un projet indexé auquel 1000 fichiers ont été ajoutés, puis un de plus
- **WHEN** la fraîcheur est lue dans chaque état avec `limit` à 1000
- **THEN** le premier état rend 1000 chemins et `truncated` à faux
- **AND** le second rend 1000 chemins, `addedCount` à 1001 et `truncated` à vrai

#### Scenario: Empreinte de build différente sans fichier changé
- **GIVEN** une référence dont les fichiers sont ceux de l'arbre, mais dont l'empreinte de build a été calculée par une autre version de MINOS
- **WHEN** la fraîcheur est lue
- **THEN** `state` vaut `FRESH` et `buildDefinitionChanged` vaut faux

### Requirement: Le MCP rend une plage bornée d'une source du snapshot actif
L'outil `minos_source` SHALL rendre les lignes `startLine` à `endLine` du fichier `fileId` d'un projet, sous le budget `maxTokens` (256 à 32768, défaut 4000). Sans plage, il SHALL partir de la ligne 1. La réponse SHALL porter `startLine`, `endLine`, `truncated`, `estimatedTokens`, `totalFileLines` et `content`. Un contenu qui dépasse le budget SHALL être coupé et `truncated` SHALL valoir vrai. `fullFile` SHALL valoir vrai seulement quand tout le fichier est rendu.

#### Scenario: Plage demandée
- **GIVEN** un projet indexé dont le fichier `src/greeting.ts` a 14 lignes
- **WHEN** `minos_source` est appelé avec `fileId` à `src/greeting.ts`, `startLine` à 3 et `endLine` à 9
- **THEN** `content` contient exactement les lignes 3 à 9, `truncated` vaut faux et `totalFileLines` vaut 14

#### Scenario: Sans plage
- **GIVEN** le même fichier
- **WHEN** `minos_source` est appelé avec `fileId` seul
- **THEN** `startLine` vaut 1, `endLine` vaut 14 et `content` est le fichier entier

#### Scenario: Budget dépassé
- **GIVEN** un fichier indexé dont le contenu dépasse 256 tokens estimés
- **WHEN** `minos_source` est appelé avec `maxTokens` à 256
- **THEN** `estimatedTokens` vaut au plus 256, `truncated` vaut vrai et `endLine` est la dernière ligne rendue

#### Scenario: Plage invalide
- **WHEN** `minos_source` est appelé avec `startLine` à 9 et `endLine` à 3, puis avec `startLine` au-delà de la dernière ligne
- **THEN** chaque réponse est une erreur d'argument qui nomme la borne en cause
- **AND** aucun contenu de fichier n'est rendu

#### Scenario: Budget hors bornes
- **WHEN** `minos_source` est appelé avec `maxTokens` à 255, puis à 32769
- **THEN** chaque réponse est une erreur d'argument, et les valeurs 256 et 32768 sont acceptées

#### Scenario: Ligne unique plus longue que le budget
- **GIVEN** un fichier indexé d'une seule ligne, dont le contenu dépasse 256 tokens estimés
- **WHEN** `minos_source` est appelé avec `maxTokens` à 256
- **THEN** `startLine` et `endLine` valent 1, `truncated` vaut vrai et `fullFile` vaut faux
- **AND** le même fichier ramené sous le budget est rendu avec `truncated` à faux et `fullFile` à vrai
