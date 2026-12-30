## ADDED Requirements

### Requirement: La recherche dans les documents ne lit qu'une liste fermée de formats
La portée `documentation` SHALL ne lire que les fichiers `.md` et `.markdown`, et la portée `configuration` que les fichiers `.yaml`, `.yml`, `.json`, `.toml`, `.xml` et `.properties`, sans égard à la casse de l'extension. Aucun autre fichier SHALL être ouvert. La recherche SHALL NOT calculer de vecteur, ni appeler de modèle, ni écrire dans l'index du projet.

#### Scenario: Formats admis
- **GIVEN** un projet qui contient `guide.md`, `LISEZMOI.MD`, `app.yaml`, `notes.txt` et `Dockerfile`, tous porteurs du même mot
- **WHEN** ce mot est cherché dans chaque portée
- **THEN** `documentation` rend `guide.md` et `LISEZMOI.MD`, `configuration` rend `app.yaml`, et les deux autres ne sont jamais ouverts

#### Scenario: Modèle configuré
- **GIVEN** un fournisseur de vecteurs configuré, dont le test compte les appels
- **WHEN** une recherche dans les documents est exécutée
- **THEN** aucun appel n'est compté et l'index sémantique est inchangé

### Requirement: Un fichier ignoré n'est jamais lu par la recherche dans les documents
La recherche dans les documents SHALL écarter, sans l'ouvrir, tout fichier que les règles d'exclusion de MINOS ou les règles d'exclusion Git écartent, y compris les `.gitignore` imbriqués et `.git/info/exclude`, même quand Git suit ce fichier. Elle SHALL NOT suivre de lien symbolique ni de jonction. Quand une de ces règles ne peut pas être lue ou appliquée, la recherche SHALL être refusée.

#### Scenario: Règle imbriquée
- **GIVEN** un dépôt Git dont `docs/.gitignore` écarte `brouillon.md`
- **WHEN** un mot de `docs/brouillon.md` est cherché
- **THEN** aucun résultat ne porte ce fichier, et le lecteur du test n'a enregistré aucune ouverture

#### Scenario: Exclusion locale
- **GIVEN** un dépôt Git dont `.git/info/exclude` écarte `prive.md`
- **WHEN** un mot de `prive.md` est cherché
- **THEN** aucun résultat ne porte ce fichier

#### Scenario: Règles de MINOS
- **GIVEN** un fichier écarté par `.minosignore`, un autre sous `node_modules`, et un troisième sous un dossier qu'une règle sans barre finale désigne
- **WHEN** un mot de chacun est cherché
- **THEN** aucun des trois n'est rendu

#### Scenario: Dépôt refusé
- **GIVEN** un dépôt Git dont l'ouverture de confiance est refusée, ou dont la configuration est illisible
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle échoue par une erreur sans chemin absolu, et aucun fichier n'est ouvert

#### Scenario: Dépôt Git inutilisable
- **GIVEN** un projet dont la racine, ou un dossier parent, porte une entrée `.git` qui n'est pas un dépôt lisible
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle est refusée sans chemin absolu, aucun fichier n'est ouvert et le projet n'est pas déclaré hors de Git

#### Scenario: Fichier de règles qui n'est pas en UTF-8
- **GIVEN** un `.gitignore` ou un `.minosignore` enregistré en UTF-16
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle échoue par une erreur sans chemin absolu, et aucun document n'est ouvert

#### Scenario: Règles au coût démesuré
- **GIVEN** un projet dont les règles d'exclusion, celles de Git ou celles de MINOS, demandent plus de comparaisons que leur plafond
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle est refusée, sans résultat partiel

#### Scenario: Projet hors de Git
- **GIVEN** un projet qui n'est dans aucun dépôt Git
- **WHEN** une recherche est demandée
- **THEN** les règles de MINOS s'appliquent, et la réponse porte la limitation `GIT_IGNORE_RULES_NOT_APPLICABLE`

#### Scenario: Lien vers un fichier extérieur
- **GIVEN** un lien symbolique `docs/lien.md`, ou une jonction sous Windows, vers un fichier hors de la racine
- **WHEN** un mot de ce fichier est cherché
- **THEN** aucun résultat ne le porte

### Requirement: La recherche dans les documents déclare une configuration Git non lue
Quand la configuration Git du dépôt ou du compte inclut un fichier sous condition, la réponse SHALL porter la limitation `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`.

#### Scenario: Inclusion conditionnelle
- **GIVEN** une configuration Git qui porte une section `includeIf`
- **WHEN** une recherche dans les documents est exécutée
- **THEN** elle répond, et `limitations` porte `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`

### Requirement: Un fichier au nom de secret est toujours refusé
La recherche dans les documents SHALL écarter, sans l'ouvrir, tout fichier dont un composant du chemin relatif porte un nom de secret d'une liste fermée, sans égard à la casse. Aucun réglage SHALL lever ce refus. La réponse SHALL porter le nombre de fichiers non ignorés ainsi écartés dans la portée, sans leurs noms, et une limitation qui dit qu'une valeur sensible dans un fichier au nom ordinaire n'est pas détectée.

#### Scenario: Noms refusés
- **GIVEN** un projet non ignoré qui contient `.env.yaml`, `config/secrets/base.yml`, `client-CREDENTIALS.json`, `api_key.properties` et `settings.xml`
- **WHEN** un mot de chacun est cherché dans la portée `configuration`
- **THEN** aucun n'est ouvert ni rendu, et la réponse porte `secretNamedFilesSkipped` à 5

#### Scenario: Nom ordinaire
- **GIVEN** `config/application.yml`, `docs/keyboard.md` et `docs/segmenter-les-identifiants.md`
- **WHEN** un mot de chacun est cherché dans sa portée
- **THEN** chacun est rendu

#### Scenario: Casse indépendante de la langue
- **GIVEN** une JVM dont la langue par défaut est le turc, et un fichier `CREDENTIALS.JSON`
- **WHEN** une recherche est exécutée
- **THEN** le fichier est écarté

### Requirement: Un résultat de recherche dans les documents est situé et déclaré
Chaque résultat SHALL porter le chemin relatif, les lignes de sa section, le titre Markdown le plus proche s'il existe, un extrait borné et un score de 0 à 1. Il SHALL NOT porter d'identifiant de symbole. La réponse SHALL porter la limitation `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE`. À score égal, l'ordre SHALL suivre le chemin puis la ligne.

#### Scenario: Section d'une page
- **GIVEN** une page Markdown de trois sections, dont la deuxième seule contient le mot cherché
- **WHEN** la recherche est exécutée
- **THEN** le premier résultat porte les lignes de la deuxième section et son titre

#### Scenario: Dièse dans un bloc de code
- **GIVEN** une page où un bloc de code contient une ligne `# commentaire`
- **WHEN** la page est découpée
- **THEN** cette ligne n'ouvre pas de section et n'est pas rendue comme titre

#### Scenario: Fichier modifié entre deux requêtes
- **GIVEN** une page déjà cherchée, puis modifiée sur le disque
- **WHEN** un mot ajouté est cherché, sans nouvelle indexation
- **THEN** la page est rendue avec son contenu nouveau

#### Scenario: Contenu qui ressemble à une consigne
- **GIVEN** une page qui contient une phrase adressée à un assistant
- **WHEN** elle est rendue
- **THEN** son texte figure seulement dans l'extrait et dans le titre de la section, et ni les limitations ni les autres champs ne le reprennent

### Requirement: La recherche dans les documents est bornée
La recherche dans les documents SHALL appliquer au parcours les budgets de fichiers et d'octets de l'indexation, et au corpus en mémoire les budgets de documents et de contenu de l'index sémantique. Un dépassement SHALL être une erreur, jamais un résultat partiel. Un fichier de plus de 16 Mio ou qui n'est pas en UTF-8 SHALL être écarté et compté. Un corpus gardé en mémoire SHALL compter dans la part du tas du corpus hybride.

#### Scenario: Budget dépassé
- **GIVEN** un budget injecté de deux documents et un projet qui en donne trois
- **WHEN** la recherche est exécutée
- **THEN** elle échoue par une erreur de budget, sans résultat

#### Scenario: Fichier illisible en UTF-8
- **GIVEN** une page valide et une page dont les octets ne sont pas en UTF-8
- **WHEN** un mot de la première est cherché
- **THEN** elle est rendue, et la réponse porte `unreadableFilesSkipped` à 1

#### Scenario: Plafond commun
- **GIVEN** un tas injecté dont la part ne contient qu'un seul des deux corpus
- **WHEN** une recherche hybride puis une recherche dans les documents sont exécutées
- **THEN** le poids gardé en mémoire ne dépasse pas cette part, et les deux réponses sont correctes
