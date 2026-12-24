## MODIFIED Requirements

### Requirement: Une lecture du registre des projets n'écrit rien
Une lecture du registre local (recherche, liste ou inventaire de projets et d'espaces) SHALL NOT créer, durcir ni ouvrir en écriture un fichier, fichier de verrou compris, y compris quand le registre vient d'être rouvert. Une mutation du registre SHALL garder son verrou exclusif.

#### Scenario: Lectures sur un registre protégé en écriture
- **GIVEN** un registre contenant un projet rattaché à un espace, puis protégé en écriture
- **WHEN** les six lectures sont appelées (`./mvnw -B -ntp -pl minos-storage -am test "-Dtest=InterProcessLocalProjectRegistryWriteProtectedStorageTest"`)
- **THEN** chacune rend le projet ou l'espace, et l'état du répertoire est identique avant et après

#### Scenario: Registre rouvert sur un support protégé
- **GIVEN** un registre protégé en écriture
- **WHEN** une nouvelle instance l'ouvre puis recherche le projet
- **THEN** le projet est rendu et rien n'a été modifié

### Requirement: La lecture par canal et la publication de répertoire échouent fermées
Le moteur SHALL offrir une lecture par canal d'un fichier régulier qui refuse lien et objet spécial, et une publication de répertoire par rename atomique vers un nom inexistant. Un système de fichiers sans rename atomique SHALL faire échouer la publication, sans repli par copie.

#### Scenario: Canal sur un lien
- **GIVEN** un lien symbolique à la place du fichier à lire
- **WHEN** `ConfinedFileOpenerChannelTest` ouvre le canal
- **THEN** une `ConfinementException` sans chemin est levée

#### Scenario: Répertoire vers une cible existante
- **GIVEN** un répertoire source et une cible qui existe déjà
- **WHEN** `DurableAtomicFileMoveDirectoryTest` publie le répertoire
- **THEN** la publication échoue et la source est intacte

#### Scenario: Rename atomique non supporté
- **GIVEN** une plateforme simulée où `ATOMIC_MOVE` est refusé
- **WHEN** le répertoire est publié
- **THEN** une `IOException` est levée et aucune copie n'est faite

### Requirement: La liste de tolérance des écritures brutes ne fait que se resserrer
Chaque occurrence existante d'une API refusée SHALL être inscrite par une entrée nominative (fichier, API, maximum, justification écrite). Le gate SHALL échouer quand un fichier listé compte une occurrence de plus que son maximum, quand un maximum dépasse le décompte réel, et quand la liste est illisible ou contient un dossier, un joker ou une justification vide : il SHALL NOT se replier sur une liste vide ou ignorée.

#### Scenario: Une occurrence de plus dans un fichier listé
- **GIVEN** un fichier listé pour deux `Files.move` qui en contient trois
- **WHEN** le gate est exécuté
- **THEN** il échoue et cite le maximum de l'entrée

#### Scenario: Entrée périmée après migration
- **GIVEN** une entrée dont le fichier ne contient plus l'API listée
- **WHEN** le gate est exécuté
- **THEN** il échoue et demande de retirer ou d'abaisser l'entrée

#### Scenario: Liste illisible
- **GIVEN** une liste de tolérance qui n'est pas un tableau JSON d'entrées complètes
- **WHEN** le gate est exécuté
- **THEN** il échoue sans examiner les sources comme si la liste était vide

#### Scenario: Dépôt réel
- **GIVEN** le dépôt, dont chaque occurrence existante est inscrite
- **WHEN** `python scripts/architecture/check-private-io.py` est exécuté
- **THEN** il réussit
