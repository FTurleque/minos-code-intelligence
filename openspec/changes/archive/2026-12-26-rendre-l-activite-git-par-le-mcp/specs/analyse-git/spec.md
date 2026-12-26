## ADDED Requirements

### Requirement: Le MCP rend l'activité Git sans identité d'auteur
L'outil `minos_git_activity` SHALL rendre, pour un projet, le dépôt (`repositoryId`, `originRemote`, `branch`, `headCommit`, `detachedHead`, `shallow`, `clean`), les commits récents (`commitId`, `committedAt`, `message`, `changedPaths`), les fichiers, les zones et les limitations. La réponse SHALL NOT contenir de clé `authorName`, `authorEmail` ni `workTree`, ni recopier la valeur du champ auteur d'un commit.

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

### Requirement: Le MCP retire du sujet d'un commit les adresses et les lignes d'identité
`minos_git_activity` SHALL rendre dans `message` le seul sujet du commit. Il SHALL couper ce sujet à sa première ligne d'identité (étiquette finissant par `-by`, ou `Cc`, `From`, `Author`, `Committer`) et remplacer par `[masked]` chaque mot du sujet, de la branche et du remote qui contient une adresse e-mail. Un nom écrit sans l'une de ces formes et les chemins de fichiers restent rendus ; la documentation SHALL le dire.

#### Scenario: Ligne d'identité dans le corps du message
- **GIVEN** un commit dont le message finit, après une ligne vide, par `Co-authored-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` est le sujet seul, et la réponse ne contient ni « Grace Test » ni `example.invalid`

#### Scenario: Ligne d'identité repliée dans le sujet
- **GIVEN** un commit dont le message est `fix the lexer`, suivi sans ligne vide de `Signed-off-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` vaut `fix the lexer [masked]`

#### Scenario: Adresse dans le sujet ou dans la branche
- **GIVEN** un sujet qui contient `ada@example.invalid` et une branche nommée `ada@example.invalid/fix`
- **WHEN** `minos_git_activity` est appelé
- **THEN** l'adresse est remplacée par `[masked]` dans le sujet, et `branch` vaut `[masked]`

#### Scenario: Identifiants dans l'adresse du remote
- **GIVEN** un remote `origin` dont l'URL porte un utilisateur, un mot de passe et un jeton
- **WHEN** `minos_git_activity` est appelé
- **THEN** `originRemote` est rendu sans aucune de ces valeurs

#### Scenario: Référence de version conservée
- **GIVEN** le sujet `bump lodash@4.17.21`
- **WHEN** le sujet est rendu pour le MCP
- **THEN** il est inchangé

### Requirement: Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause
Quand la racine est absente, qu'aucun dépôt ne la contient ou que le propriétaire du dépôt n'est pas confirmé, `minos_git_activity` SHALL rendre une erreur d'outil au texte fixe, la même pour toutes ces causes, suivie de la référence de trace. Elle SHALL NOT contenir de chemin ni de nom de compte. Un échec imprévu SHALL rester l'erreur générique.

#### Scenario: Projet hors de tout dépôt Git
- **GIVEN** un projet enregistré dont la racine n'est dans aucun dépôt Git
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui commence par `error: the Git activity of this project cannot be read`, sans le nom du répertoire

#### Scenario: Dépôt d'un autre compte
- **GIVEN** une ouverture refusée par un message qui nomme les deux comptes
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est la même erreur, sans aucun des deux noms, et le journal de l'opérateur porte la même référence sans ce message

#### Scenario: Échec imprévu
- **GIVEN** une analyse qui échoue par une exception imprévue
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est l'erreur générique d'exécution d'outil

### Requirement: Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible
Quand MINOS ne peut pas créer son fichier témoin, le propriétaire attendu d'un dépôt SHALL être le compte du processus, demandé au système sans rien écrire ni lancer : propriétaire de `/proc/self` sous Linux, utilisateur du jeton sous Windows. Il SHALL NOT venir de `user.name` ni remplacer le témoin dès qu'il redevient possible. Un compte indéterminable, dont celui d'un processus Windows élevé, SHALL faire refuser l'analyse.

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un répertoire de données protégé en écriture et un projet dans un dépôt Git du compte qui exécute MINOS, non élevé
- **WHEN** `minos_git_activity` est appelé (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpWriteProtectedHomeTest"`)
- **THEN** la réponse contient le commit du dépôt et n'est pas une erreur
- **AND** l'état du répertoire de données est identique avant et après l'appel

#### Scenario: Dépôt d'un autre compte sans fichier témoin
- **GIVEN** un fichier témoin impossible à créer et un dépôt dont le propriétaire n'est pas le compte du processus
- **WHEN** le dépôt est analysé
- **THEN** l'analyse est refusée par le message qui nomme les deux comptes

#### Scenario: Compte indéterminable
- **GIVEN** un fichier témoin impossible à créer et un jeton Windows élevé, sans nom de compte ou au niveau d'intégrité illisible
- **WHEN** un dépôt est analysé
- **THEN** l'analyse est refusée par le message du propriétaire illisible, et l'échec n'est pas gardé pour l'appel suivant

#### Scenario: Fichier témoin possible
- **GIVEN** un répertoire de données inscriptible
- **WHEN** un dépôt est analysé
- **THEN** le propriétaire du fichier témoin décide, comme avant, et le compte du processus n'est pas demandé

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
