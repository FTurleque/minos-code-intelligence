## ADDED Requirements

### Requirement: Le lancement du MCP choisit les outils exposés
`minos mcp` SHALL accepter l'option `--tools` avec la valeur `all` ou `core`, sans tenir compte de la casse. Avec `core`, le serveur SHALL publier exactement la liste réduite documentée, et un appel à un outil hors de cette liste SHALL être refusé comme un outil inconnu. Un outil publié par les deux choix SHALL avoir le même schéma, la même description et la même réponse. Le choix SHALL valoir pour toute la session.

#### Scenario: Catalogue réduit
- **GIVEN** un serveur lancé par `minos mcp --tools core` sur un `MINOS_HOME` de test
- **WHEN** un client liste les outils
- **THEN** il reçoit les quinze outils documentés de `core`, dont `minos_projects`, chacun identique à son entrée du catalogue complet
- **AND** `--tools CORE` donne la même liste

#### Scenario: Outil non exposé
- **GIVEN** la même session
- **WHEN** le client appelle `minos_team_audit`
- **THEN** l'appel est refusé comme outil inconnu et le backend n'est pas interrogé
- **AND** un appel à `minos_projects` dans la même session réussit

#### Scenario: Backend Docker
- **GIVEN** le backend Docker et un conteneur qui déclare prendre en charge le choix
- **WHEN** `minos mcp --tools core` est lancé
- **THEN** le choix est transmis au serveur du conteneur, qui publie la même liste réduite

### Requirement: Sans choix, le catalogue MCP complet est inchangé
Sans l'option `--tools`, `minos mcp` et le serveur du conteneur SHALL publier le catalogue complet, identique à celui de `--tools all`. Un client déjà configuré avec le seul argument `mcp` SHALL NOT voir de différence.

#### Scenario: Lancement sans option
- **GIVEN** le golden du catalogue MCP complet
- **WHEN** le serveur est lancé par `minos mcp`, puis par `minos mcp --tools all`
- **THEN** les deux listes sont égales au golden

### Requirement: Un choix d'outils MCP inconnu est refusé avant toute ouverture
Une valeur inconnue, absente ou répétée de `--tools`, ou un autre argument de `minos mcp`, SHALL faire sortir la commande avec le code 2, avant toute ouverture de `MINOS_HOME` et tout lancement de Docker. Le message SHALL être écrit sur la sortie d'erreur et nommer les valeurs admises. La sortie standard SHALL rester vide.

#### Scenario: Valeur inconnue
- **GIVEN** un `MINOS_HOME` qui n'existe pas
- **WHEN** `minos mcp --tools minimal` est exécuté
- **THEN** la commande sort avec le code 2, nomme `all` et `core` sur la sortie d'erreur et laisse la sortie standard vide
- **AND** `MINOS_HOME` n'est pas créé

#### Scenario: Serveur lancé directement
- **GIVEN** le point d'entrée du serveur utilisé dans le conteneur
- **WHEN** il reçoit une valeur inconnue
- **THEN** il sort avec le code 2 sans écrire sur la sortie standard

### Requirement: Un catalogue MCP réduit contient tout outil que ses textes nomment
Tout outil nommé par une description, un schéma ou un message d'erreur d'un outil de `core`, ou par les instructions du serveur, SHALL figurer dans `core`. Un ajout qui rompt cette règle SHALL faire échouer un test.

#### Scenario: Descriptions et schémas
- **GIVEN** le catalogue `core`
- **WHEN** le test relève chaque nom d'outil cité dans les descriptions, les schémas et les instructions
- **THEN** au moins un nom est relevé et chacun figure dans la liste réduite

#### Scenario: Symbole introuvable
- **GIVEN** une session `core`
- **WHEN** un outil est appelé avec un nom qualifié absent
- **THEN** le message renvoie à `minos_find_symbols`, qui figure dans la liste réduite

### Requirement: Un conteneur qui ignore le choix d'outils MCP est refusé
Avec le backend Docker et `--tools core`, MINOS SHALL vérifier que le conteneur déclare prendre en charge ce choix. Sinon il SHALL refuser de lancer la session, avec le code 1 et un message qui dit de recréer le conteneur, et SHALL NOT publier le catalogue complet à la place. Sans l'option, ou avec `all`, un conteneur ancien SHALL rester utilisable.

#### Scenario: Conteneur ancien avec core
- **GIVEN** un conteneur en marche dont l'image ne déclare pas le choix d'outils
- **WHEN** `minos mcp --tools core` est lancé
- **THEN** la commande sort avec le code 1, son message dit de recréer le conteneur et aucune session n'est ouverte

#### Scenario: Conteneur ancien sans option
- **GIVEN** le même conteneur
- **WHEN** `minos mcp` est lancé
- **THEN** la session s'ouvre comme avant ce changement
