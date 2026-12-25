## ADDED Requirements

### Requirement: Le MCP rend l'activité Git sans identité d'auteur
L'outil `minos_git_activity` SHALL rendre, pour un projet, le dépôt (`repositoryId`, `originRemote`, `branch`, `headCommit`, `detachedHead`, `shallow`, `clean`), les commits récents (`commitId`, `committedAt`, `message`, `changedPaths`), les fichiers, les zones et les limitations. La réponse SHALL NOT contenir de clé `authorName`, `authorEmail` ni `workTree`, ni la valeur d'un nom ou d'un e-mail d'auteur.

#### Scenario: Commit d'un auteur connu
- **GIVEN** un dépôt de test dont l'unique commit a pour auteur « Ada Test » et l'e-mail `ada@example.invalid`
- **WHEN** `minos_git_activity` est appelé avec le projet seul
- **THEN** la réponse contient l'identifiant du commit, son message et le fichier modifié
- **AND** elle ne contient ni « Ada Test », ni `example.invalid`, ni les clés `authorName`, `authorEmail` et `workTree`

#### Scenario: Nombre d'auteurs conservé
- **GIVEN** un fichier modifié par deux auteurs distincts
- **WHEN** `minos_git_activity` est appelé
- **THEN** l'entrée de ce fichier porte `uniqueAuthorCount` à 2

#### Scenario: Aucun chemin absolu
- **GIVEN** un projet dont la racine est un répertoire temporaire connu du test
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse ne contient pas le chemin de ce répertoire

#### Scenario: Remote local non divulgué
- **GIVEN** un dépôt dont le remote `origin` est un chemin local
- **WHEN** `minos_git_activity` est appelé
- **THEN** `originRemote` vaut `null` et `limitations` contient `ORIGIN_REMOTE_NOT_DISCLOSED`, comme pour la CLI

#### Scenario: Garde des e-mails toujours tenu
- **GIVEN** le catalogue complet, nouvel outil compris
- **WHEN** `McpAuthorEmailGuardTest` appelle chaque outil sur son dépôt d'épreuve
- **THEN** aucune réponse ne contient l'adresse de l'auteur, et le nombre d'outils appelés vaut `MinosMcpTools.TOOL_COUNT`

### Requirement: L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail
`minos_git_activity` SHALL accepter `days` (1 à 3650, défaut 30), `maxCommits` et `maxFiles` (1 à 10000, défaut 500) et `zoneDepth` (1 à 8, défaut 2), comme `minos git-activity`. Il SHALL NOT accepter d'argument qui rende une identité d'auteur.

#### Scenario: Bornes de la fenêtre
- **WHEN** `minos_git_activity` est appelé avec `days` à 0, à 1, à 3650 puis à 3651
- **THEN** les appels à 0 et à 3651 rendent une erreur d'argument, et ceux à 1 et à 3650 sont exécutés

#### Scenario: Option d'e-mail refusée
- **WHEN** `minos_git_activity` est appelé avec l'argument `includeAuthorEmails`
- **THEN** la réponse est `error: unknown MCP argument: includeAuthorEmails` et aucune activité n'est rendue

#### Scenario: Défauts de la commande
- **GIVEN** un dépôt de test
- **WHEN** `minos_git_activity` est appelé avec le projet seul
- **THEN** l'objet `query` de la réponse porte `maxCommits` à 500, `maxFiles` à 500 et `zoneDepth` à 2

### Requirement: Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée
Après le déplacement du rendu JSON vers `minos-application`, `minos git-activity` SHALL rendre, en texte et en JSON, exactement la sortie d'avant ce changement, avec et sans `--include-author-emails`.

#### Scenario: Sortie JSON caractérisée
- **GIVEN** le dépôt de caractérisation de la CLI
- **WHEN** `minos git-activity <projet> --format json` est exécuté, puis avec `--include-author-emails`
- **THEN** chaque sortie est identique, octet pour octet, à celle relevée avant le déplacement

#### Scenario: E-mail masqué par défaut en CLI
- **GIVEN** le même dépôt
- **WHEN** `minos git-activity <projet> --format json` est exécuté sans option
- **THEN** `authorEmail` vaut `[masked]` et `authorName` est rendu, comme avant
