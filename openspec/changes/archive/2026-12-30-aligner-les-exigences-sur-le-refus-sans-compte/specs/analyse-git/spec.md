## MODIFIED Requirements

### Requirement: Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause
Quand la racine est absente, qu'aucun dépôt ne la contient ou que le propriétaire du dépôt n'est pas confirmé, `minos_git_activity` SHALL rendre une erreur d'outil au texte fixe, la même pour toutes ces causes, suivie de la référence de trace. Un format d'objets non pris en charge SHALL recevoir un second texte fixe, qui le dit. Ces textes SHALL NOT contenir de chemin ni de nom de compte. Un échec imprévu SHALL rester l'erreur générique.

#### Scenario: Projet hors de tout dépôt Git
- **GIVEN** un projet enregistré dont la racine n'est dans aucun dépôt Git
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui commence par `error: the Git activity of this project cannot be read`, sans le nom du répertoire

#### Scenario: Dépôt d'un autre compte
- **GIVEN** une ouverture refusée parce que le dépôt appartient à un autre compte
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est la même erreur, sans nom de compte, et le journal de l'opérateur porte la même référence sans ce message

#### Scenario: Échec imprévu
- **GIVEN** une analyse qui échoue par une exception imprévue
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est l'erreur générique d'exécution d'outil

#### Scenario: Format d'objets non pris en charge
- **GIVEN** un projet dont le dépôt est au format SHA-256
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui dit que le format d'objets du dépôt n'est pas pris en charge et que seuls les dépôts SHA-1 sont lus, sans chemin ni identifiant d'objet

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
- **THEN** l'analyse est refusée par le message du propriétaire différent, qui ne nomme aucun compte

#### Scenario: Compte indéterminable
- **GIVEN** un fichier témoin impossible à créer et un jeton Windows élevé, sans nom de compte ou au niveau d'intégrité illisible
- **WHEN** un dépôt est analysé
- **THEN** l'analyse est refusée par le message du propriétaire illisible, et l'échec n'est pas gardé pour l'appel suivant

#### Scenario: Fichier témoin possible
- **GIVEN** un répertoire de données inscriptible
- **WHEN** un dépôt est analysé
- **THEN** le propriétaire du fichier témoin décide, comme avant, et le compte du processus n'est pas demandé

#### Scenario: Processus Windows élevé
- **GIVEN** un processus Windows élevé, dont les fichiers neufs appartiennent à un groupe
- **WHEN** le compte du processus est demandé au système
- **THEN** la lecture échoue par l'erreur interne qui dit inconnu le propriétaire par défaut d'un jeton élevé, et non par une autre
- **AND** la réponse de `minos_git_activity` reste le texte fixe, sans cette cause

#### Scenario: Jeton lu sous Windows
- **GIVEN** un processus Windows, élevé ou non
- **WHEN** MINOS lit le jeton du processus
- **THEN** le domaine et le nom lus sont ceux que le système donne pour ce processus, chacun à sa place
- **AND** ils ne changent pas quand `user.name` désigne un autre compte

#### Scenario: Cas que le système courant ne peut pas jouer
- **GIVEN** un système dont le processus de test est élevé
- **WHEN** les tests du compte s'exécutent
- **THEN** le cas du compte non élevé est compté comme sauté avec sa raison, et le cas du refus est joué
