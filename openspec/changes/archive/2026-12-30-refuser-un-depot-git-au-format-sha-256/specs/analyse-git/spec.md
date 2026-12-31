## ADDED Requirements

### Requirement: Le format d'objets d'un dépôt est lu avant tout objet Git
L'ouverture de confiance SHALL lire le format d'objets déclaré par la configuration du dépôt après le contrôle du propriétaire et avant de lire une référence, l'index ou un objet. Un format absent SHALL valoir SHA-1. La configuration de l'utilisateur ou du système SHALL NOT décider du format.

#### Scenario: Dépôt sans déclaration de format
- **GIVEN** un dépôt créé sans option, dont la configuration ne déclare aucun format d'objets
- **WHEN** son activité est lue
- **THEN** la lecture réussit

#### Scenario: Dépôt qui déclare SHA-1
- **GIVEN** un dépôt dont la configuration déclare `extensions.objectformat` à `sha1`
- **WHEN** son activité est lue
- **THEN** la lecture réussit

#### Scenario: Propriétaire refusé d'abord
- **GIVEN** un dépôt au format SHA-256 dont le propriétaire n'est pas le compte attendu
- **WHEN** son activité est lue
- **THEN** le refus porte sur le propriétaire et ne dit rien du format

#### Scenario: Arbre de travail lié
- **GIVEN** un arbre de travail lié à un dépôt principal au format SHA-256
- **WHEN** l'activité de cet arbre est lue
- **THEN** elle est refusée pour son format, lu dans la configuration commune

### Requirement: Un dépôt au format d'objets non pris en charge est refusé en nommant le format
Quand un dépôt déclare un format d'objets autre que SHA-1, toute lecture Git SHALL être refusée par un message qui nomme SHA-256, ou un format inconnu, et dit que seuls les dépôts SHA-1 sont lus. Le message SHALL NOT contenir de chemin, de nom de compte, d'identifiant d'objet ni la valeur écrite dans le dépôt. Une lecture refusée SHALL NOT rendre de résultat partiel.

#### Scenario: Activité d'un dépôt SHA-256
- **GIVEN** un projet dont le dépôt est au format SHA-256 et contient un commit
- **WHEN** `minos git-activity` est exécuté
- **THEN** la commande échoue avec le code 1, nomme SHA-256 et n'écrit rien sur la sortie standard

#### Scenario: Dépôt SHA-256 sans commit
- **GIVEN** un dépôt au format SHA-256 sans aucun commit
- **WHEN** son activité est lue
- **THEN** elle est refusée pour son format, et non rendue comme un historique vide

#### Scenario: Activité par module
- **GIVEN** un projet indexé dont le dépôt est au format SHA-256
- **WHEN** `minos hotspots` est exécuté
- **THEN** la commande échoue avec le même motif, sans rendre la centralité seule

#### Scenario: Valeur de format inconnue
- **GIVEN** un dépôt dont la configuration déclare un format d'objets inconnu
- **WHEN** son activité est lue
- **THEN** elle est refusée, et la valeur déclarée n'apparaît pas dans le message

#### Scenario: Version de format du dépôt restée à zéro
- **GIVEN** un dépôt qui déclare SHA-256 avec `core.repositoryformatversion` à `0`
- **WHEN** son activité est lue
- **THEN** elle est refusée pour son format

#### Scenario: Déclaration sur la ligne de l'en-tête
- **GIVEN** un dépôt, avec ou sans commit, dont la configuration écrit une clé sur la ligne de l'en-tête `[extensions]`
- **WHEN** son activité est lue
- **THEN** elle est refusée pour un format inconnu, quelle que soit la valeur écrite

### Requirement: Un commit distant de 64 caractères est refusé avant tout accès réseau
Quand le commit attendu d'un dépôt distant est un identifiant hexadécimal de 64 caractères, la demande SHALL être refusée avant tout accès réseau et avant toute écriture dans le cache distant, par un message qui dit que c'est un identifiant SHA-256 et que seuls les dépôts SHA-1 sont pris en charge.

#### Scenario: Commit de 64 caractères
- **GIVEN** une demande de matérialisation avec un commit de 64 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est refusée en nommant SHA-256, sans connexion ni entrée de cache

#### Scenario: Longueur voisine
- **GIVEN** un commit de 63 ou de 65 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est refusée par le message existant, qui demande un commit SHA-1 complet de 40 caractères

#### Scenario: Commit SHA-1 complet
- **GIVEN** un commit de 40 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est acceptée comme avant

### Requirement: Les révisions rendues pour un dépôt SHA-1 sont celles de Git
Pour un dépôt SHA-1, le commit de tête et les identifiants de commit rendus par l'activité Git SHALL être les identifiants complets de 40 caractères que rend l'exécutable Git sur le même dépôt, dans le même état.

#### Scenario: Comparaison avec Git
- **GIVEN** un dépôt SHA-1 créé par l'exécutable Git, avec plusieurs commits
- **WHEN** son activité est lue
- **THEN** le commit de tête égale `git rev-parse HEAD` et la liste des commits égale celle de `git rev-list HEAD`

#### Scenario: Références compactées
- **GIVEN** le même dépôt après `git pack-refs --all` et `git gc`
- **WHEN** son activité est lue de nouveau
- **THEN** les identifiants rendus sont inchangés

## MODIFIED Requirements

### Requirement: Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause
Quand la racine est absente, qu'aucun dépôt ne la contient ou que le propriétaire du dépôt n'est pas confirmé, `minos_git_activity` SHALL rendre une erreur d'outil au texte fixe, la même pour toutes ces causes, suivie de la référence de trace. Un format d'objets non pris en charge SHALL recevoir un second texte fixe, qui le dit. Ces textes SHALL NOT contenir de chemin ni de nom de compte. Un échec imprévu SHALL rester l'erreur générique.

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

#### Scenario: Format d'objets non pris en charge
- **GIVEN** un projet dont le dépôt est au format SHA-256
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui dit que le format d'objets du dépôt n'est pas pris en charge et que seuls les dépôts SHA-1 sont lus, sans chemin ni identifiant d'objet
