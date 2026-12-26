## ADDED Requirements

### Requirement: Le MCP rend une plage bornée d'une source du snapshot actif
L'outil `minos_source` SHALL rendre les lignes `startLine` à `endLine` du fichier `fileId` d'un projet, sous le budget `maxTokens` (256 à 32768, défaut 4000). Sans plage, il SHALL partir de la ligne 1. La réponse SHALL porter `startLine`, `endLine`, `truncated`, `estimatedTokens`, `totalFileLines` et `content`. Un contenu qui dépasse le budget SHALL être coupé et `truncated` SHALL valoir vrai.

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

### Requirement: Le MCP ne lit que les fichiers connus du snapshot actif
`minos_source` SHALL refuser tout `fileId` qui ne porte aucun symbole dans le snapshot actif du projet, que le fichier existe ou non sous la racine. Le refus SHALL être une erreur d'argument au texte fixe, identique dans les deux cas, sans le `fileId` reçu ni chemin absolu, et SHALL NOT ouvrir le fichier. Un projet sans snapshot actif SHALL être refusé de la même façon.

#### Scenario: Fichier présent mais non indexé
- **GIVEN** un projet indexé dont la racine contient un fichier `.env` qui ne porte aucun symbole
- **WHEN** `minos_source` est appelé avec `fileId` à `.env`
- **THEN** la réponse est l'erreur d'argument fixe et ne contient aucun octet du fichier
- **AND** le lecteur de sources du test n'a enregistré aucune ouverture

#### Scenario: Fichier absent
- **GIVEN** le même projet
- **WHEN** `minos_source` est appelé avec un `fileId` qui n'existe pas
- **THEN** la réponse est la même erreur, caractère pour caractère, que pour le fichier présent non indexé

#### Scenario: Chemin qui sort de la racine
- **WHEN** `minos_source` est appelé avec `fileId` à `../autre/secret.txt`, puis avec un chemin absolu
- **THEN** la réponse est la même erreur fixe et ne recopie pas la valeur reçue

#### Scenario: Autre écriture d'un fichier
- **GIVEN** le même projet, dont `src/greeting.ts` est indexé
- **WHEN** `minos_source` est appelé avec `./src/greeting.ts`, `src/../.env`, `src\greeting.ts`, `SRC/greeting.ts`, puis `src/greeting.ts::$DATA`
- **THEN** chaque réponse est la même erreur fixe
- **AND** le lecteur de sources du test n'a enregistré aucune ouverture

#### Scenario: Fichier indexé accepté
- **GIVEN** le même projet et un fichier qui porte au moins un symbole
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** son contenu est rendu, ce qui prouve que le contrôle ne refuse pas tout

#### Scenario: Lien symbolique à la place d'un fichier indexé
- **GIVEN** sous Linux, un fichier indexé remplacé après l'indexation par un lien vers un fichier extérieur à la racine
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe et ne contient aucun octet du fichier extérieur

#### Scenario: Lien symbolique vers un autre fichier du projet
- **GIVEN** un fichier indexé remplacé après l'indexation par un lien vers le fichier `.env` de la même racine
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe et ne contient aucun octet de `.env`

### Requirement: Une source rendue par le MCP déclare qu'elle vient du disque
Toute réponse réussie de `minos_source` SHALL porter la limitation `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE` et l'identifiant du snapshot actif dans `snapshotId`. L'outil SHALL NOT présenter le contenu comme celui de l'état indexé.

#### Scenario: Fichier inchangé depuis l'indexation
- **GIVEN** un fichier indexé et non modifié
- **WHEN** `minos_source` le rend
- **THEN** `limitations` contient `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE` et `snapshotId` vaut l'identifiant du snapshot actif

#### Scenario: Fichier modifié depuis l'indexation
- **GIVEN** un fichier indexé puis modifié sur le disque sans nouvelle indexation
- **WHEN** `minos_source` le rend
- **THEN** `content` est le contenu du disque et la même limitation est présente
