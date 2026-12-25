## ADDED Requirements

### Requirement: Le MCP liste les projets enregistrés sans chemin absolu
L'outil `minos_projects` SHALL rendre, pour chaque projet du registre, les clés `id`, `name`, `rootPath`, `rootAvailable`, `indexState` et `activeSnapshotId`, triées par identifiant, avec leur nombre dans `count`. `rootPath` SHALL valoir le nom du répertoire racine, jamais un chemin absolu. L'appel SHALL NOT parcourir un dépôt ni écrire dans `MINOS_HOME`.

#### Scenario: Deux projets enregistrés
- **GIVEN** un registre qui contient `demo`, indexé, de racine `T/demo`, et `vide`, jamais indexé
- **WHEN** `minos_projects` est appelé sans argument
- **THEN** la réponse est un objet JSON où `count` vaut 2 et où chaque projet porte les six clés
- **AND** `rootPath` de `demo` vaut `demo`, son `activeSnapshotId` est renseigné, et la réponse ne contient pas le chemin de `T`

#### Scenario: Registre vide
- **GIVEN** un `MINOS_HOME` sans projet enregistré
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse est un résultat d'outil, pas une erreur, où `count` vaut 0 et `projects` est une liste vide

#### Scenario: Racine disparue
- **GIVEN** un projet enregistré dont la racine n'existe plus
- **WHEN** `minos_projects` est appelé
- **THEN** le projet est rendu avec `rootAvailable` à faux
- **AND** la réponse ne contient aucun chemin absolu

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un `MINOS_HOME` peuplé que le processus ne peut pas écrire
- **WHEN** `minos_projects` est appelé
- **THEN** la liste est rendue et aucun fichier n'est créé ni modifié sous `MINOS_HOME`

#### Scenario: Dépôt non parcouru
- **GIVEN** un projet dont la racine contient un sous-répertoire illisible, qui fait échouer la découverte
- **WHEN** `minos_projects` est appelé
- **THEN** le projet est rendu avec son état d'index, comme par `minos_index_status`
- **AND** la réponse ne porte ni langage, ni système de build, ni nombre de modules

### Requirement: La liste des projets du MCP isole une entrée de registre illisible
Quand une entrée du registre est illisible, `minos_projects` SHALL rendre les projets lisibles, une ligne à l'état `UNREADABLE` pour l'entrée abîmée, et les clés `degradedCount` et `degraded`. La réponse SHALL rester un résultat d'outil et SHALL NOT contenir de chemin absolu ni de cause interne. Sans entrée illisible, ces deux clés SHALL être absentes.

#### Scenario: Une entrée abîmée parmi deux
- **GIVEN** un registre de deux projets dont le fichier d'une entrée est tronqué
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 2, le projet sain est rendu en entier, l'autre a `indexState` à `UNREADABLE`, et `degradedCount` vaut 1
- **AND** la réponse ne contient pas le chemin du fichier tronqué

#### Scenario: Registre sain
- **GIVEN** un registre dont toutes les entrées sont lisibles
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse ne contient ni `degradedCount` ni `degraded`

#### Scenario: Registre impossible à lister
- **GIVEN** un registre dont le répertoire des projets est lui-même illisible
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse est une erreur d'outil qui nomme le registre illisible, sans chemin

### Requirement: La liste des projets du MCP est bornée
`minos_projects` SHALL rendre au plus 1000 projets, les premiers dans l'ordre des identifiants. Au-delà, la réponse SHALL porter `truncated` à vrai et `total` égal au nombre d'entrées du registre ; sinon `truncated` SHALL valoir faux. L'outil SHALL NOT accepter d'argument.

#### Scenario: À la borne
- **GIVEN** un registre de 1000 projets
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 1000 et `truncated` vaut faux

#### Scenario: Juste au-delà de la borne
- **GIVEN** un registre de 1001 projets
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 1000, `truncated` vaut vrai et `total` vaut 1001

#### Scenario: Argument refusé
- **WHEN** `minos_projects` est appelé avec l'argument `limit`
- **THEN** la réponse est l'erreur `error: unknown MCP argument: limit` et aucun projet n'est rendu

## MODIFIED Requirements

### Requirement: Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite
Le système SHALL rapporter, sur la CLI, l'API Java et le MCP, une référence de projet inconnue, ambiguë ou invalide par un message qui nomme la cause et l'action corrective (nom enregistré ou identifiant, liste des projets). Le message MUST NOT recopier la valeur de l'appelant lorsqu'elle ressemble à un chemin absolu, à un secret ou à une chaîne de connexion.

#### Scenario: Référence de type chemin Windows sur le MCP
- **WHEN** un client appelle l'outil de statut d'index avec une référence de projet de la forme d'un chemin de lecteur Windows
- **THEN** la réponse est une erreur d'outil qui indique que le projet est inconnu et qu'il faut fournir un nom enregistré ou un identifiant de projet
- **AND** le texte ne contient ni la lettre de lecteur, ni aucun segment du chemin fourni

#### Scenario: Référence de type chemin POSIX sur le MCP
- **WHEN** un client appelle l'outil de statut d'index ou de structure de projet avec une référence de la forme d'un chemin absolu POSIX
- **THEN** la réponse est la même erreur actionnable, sans aucun segment du chemin

#### Scenario: Référence de type chemin sur la CLI
- **WHEN** l'utilisateur exécute la commande de statut d'index avec un chemin de dépôt comme référence
- **THEN** la sortie d'erreur indique que la référence est inconnue et comment la corriger, avec le code de sortie d'erreur d'exécution
- **AND** elle ne se réduit pas au nom d'une classe d'exception et ne contient pas le chemin

#### Scenario: Référence de type chemin sur l'API Java
- **WHEN** un appelant de l'API Java demande l'inspection d'un projet par une référence de la forme d'un chemin
- **THEN** il reçoit une erreur publique de requête invalide dont le message est actionnable et sans le chemin
- **AND** l'erreur n'expose aucune cause interne

#### Scenario: Nom contenant un mot sensible
- **WHEN** la référence est un simple nom qui contient un mot que la politique de redaction juge sensible (par exemple un nom de service contenant « api-key »)
- **THEN** le message actionnable est rendu sans recopier ce nom, sur les trois surfaces

#### Scenario: Nom inconnu non sensible conservé
- **WHEN** la référence est un simple nom inconnu qui ne ressemble ni à un chemin ni à un secret
- **THEN** le message commence par « unknown project: » suivi du nom sur les trois surfaces
- **AND** sur la CLI et l'API Java il s'arrête là, comme avant ce changement

#### Scenario: Nom ambigu
- **WHEN** la référence désigne plusieurs projets enregistrés de même nom
- **THEN** le message indique l'ambiguïté et demande l'identifiant du projet, sans recopier un nom qui ressemble à un secret

#### Scenario: Référence vide ou trop longue
- **WHEN** la référence est vide ou dépasse la limite d'octets acceptée
- **THEN** le message indique que l'identifiant est invalide, sans recopier la valeur

#### Scenario: Le MCP nomme son outil de liste
- **GIVEN** un registre qui contient le projet `demo`
- **WHEN** un client appelle `minos_index_status` avec le nom inconnu `autre`, puis avec une référence de la forme d'un chemin
- **THEN** chacune des deux erreurs d'outil nomme `minos_projects` comme moyen d'obtenir les noms enregistrés
- **AND** aucune ne renvoie à la commande `minos project list`, qu'un client MCP ne peut pas lancer
