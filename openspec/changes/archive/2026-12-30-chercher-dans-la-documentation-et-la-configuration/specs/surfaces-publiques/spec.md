## ADDED Requirements

### Requirement: Une recherche dans la documentation et la configuration est offerte sur demande
Le MCP SHALL offrir l'outil en lecture seule `minos_search_documents`, avec les arguments obligatoires `project`, `query` et `scope`, et `limit` de 1 à 100, 10 par défaut. La CLI SHALL offrir `minos ide document-search`, et l'API Java une interface distincte. Les trois SHALL rendre les mêmes résultats. Aucun autre outil ni aucune autre recherche SHALL rendre de contenu de cette portée.

#### Scenario: Mêmes résultats sur trois surfaces
- **GIVEN** un projet dont `docs/guide.md` répond à une requête
- **WHEN** la requête est faite au MCP, à la CLI et à l'API Java avec la portée `documentation`
- **THEN** les fichiers, les lignes, les scores et les limitations sont identiques

#### Scenario: Portée absente ou inconnue
- **GIVEN** un projet enregistré
- **WHEN** l'outil est appelé sans `scope`, puis avec `scope` à `all`
- **THEN** chaque appel est refusé comme erreur d'argument, avec les deux valeurs admises, sans lecture de fichier

#### Scenario: Recherche de code inchangée
- **GIVEN** un projet dont seule la page `docs/guide.md` contient un mot
- **WHEN** ce mot est cherché par `minos_search_code`, `minos_hybrid_search` et `minos_hybrid_context`
- **THEN** aucun résultat ne porte `docs/guide.md`

#### Scenario: Aucune écriture
- **GIVEN** un répertoire de données que le serveur ne peut pas écrire
- **WHEN** `minos_search_documents` est appelé
- **THEN** il répond, et aucun fichier n'est créé dans le projet ni dans ce répertoire

## MODIFIED Requirements

### Requirement: Le MCP ne lit que les fichiers connus du snapshot actif
`minos_source` SHALL refuser tout `fileId` qui ne porte aucun symbole dans le snapshot actif du projet, que le fichier existe ou non sous la racine. Le refus SHALL être une erreur d'argument au texte fixe, identique dans les deux cas, sans le `fileId` reçu ni chemin absolu, et SHALL NOT ouvrir le fichier. Un projet sans snapshot actif SHALL être refusé de la même façon. `minos_search_documents` suit ses propres règles d'admission et n'élargit pas celle-ci.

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

#### Scenario: Page trouvée par la recherche dans la documentation
- **GIVEN** un fichier `docs/guide.md` sans symbole, rendu par `minos_search_documents`
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe
