## ADDED Requirements

### Requirement: Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin
Sans descripteurs de répertoire (Windows), une ouverture confinée SHALL résoudre le même nombre de chemins réels quelle que soit la profondeur du fichier sous la racine. Chaque répertoire parent SHALL rester contrôlé avant l'ouverture, puis de nouveau canal ouvert, par une lecture d'attributs qui ne suit pas les liens. Le chemin réel du fichier SHALL être comparé à la racine canal ouvert.

#### Scenario: Fichier peu profond et fichier profond
- **GIVEN** sous Windows, un fichier à un niveau de la racine et un autre à douze niveaux, et un compteur de résolutions fourni par le test
- **WHEN** chacun est ouvert par l'ouverture confinée
- **THEN** les deux compteurs sont égaux et strictement positifs

#### Scenario: Parents contrôlés deux fois
- **GIVEN** le même fichier à douze niveaux et un compteur de lectures d'attributs fourni par le test
- **WHEN** il est ouvert
- **THEN** chaque répertoire parent est lu une fois avant l'ouverture et une fois après

### Requirement: L'ouverture confinée refuse un parent qui sort de la racine à tout niveau
L'ouverture confinée SHALL refuser un fichier dont un répertoire parent, à quelque niveau que ce soit, est un lien symbolique, une jonction, un objet spécial ou n'est pas un répertoire, même si sa cible est dans la racine. Sans descripteurs de répertoire, un parent encore remplacé au second contrôle SHALL être refusé ; l'identité des parents n'y est pas prouvée, limite que déclare la Javadoc de `ConfinedFileOpener`. Une ouverture refusée SHALL ne rendre aucun octet.

#### Scenario: Jonction au milieu du chemin
- **GIVEN** sous Windows, un fichier dont le troisième parent sur cinq est une jonction vers un dossier hors de la racine, puis vers un dossier de la racine
- **WHEN** il est ouvert par l'ouverture confinée
- **THEN** les deux ouvertures échouent par un refus de confinement

#### Scenario: Parent remplacé juste avant l'ouverture
- **GIVEN** un parent contrôlé, remplacé par une jonction (Windows) ou un lien (Linux) dans le traitement que le test insère avant l'ouverture, et encore remplacé au second contrôle
- **WHEN** le fichier est ouvert
- **THEN** sous Windows, l'ouverture échoue par un refus de confinement ; sous Linux, elle échoue ou rend le fichier du répertoire d'origine, jamais celui de la cible

#### Scenario: Nom court d'un répertoire
- **GIVEN** sous Windows, sur un volume qui crée des noms courts, une racine désignée par son nom 8.3
- **WHEN** un fichier régulier de cette racine est ouvert
- **THEN** il est rendu

### Requirement: Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine
Sous Windows, l'ouverture confinée SHALL refuser un chemin dont un segment, fichier compris, finit par un point ou une espace, avant tout accès au disque sous la racine. Un nom qui porte un point ou une espace ailleurs SHALL rester lisible. Sous Linux, qui ne réécrit pas ces noms, ils SHALL rester lisibles.

#### Scenario: Segment réécrit refusé
- **GIVEN** sous Windows, des chemins dont le premier segment, un segment du milieu ou le fichier finit par un point, et un compteur de lectures fourni par le test
- **WHEN** chacun est ouvert par l'ouverture confinée
- **THEN** l'ouverture échoue par un refus de confinement, sans lecture d'attribut ni résolution de chemin autre que celle de la racine

#### Scenario: Point ou espace ailleurs dans le nom
- **GIVEN** des fichiers dont un segment commence par un point, ou contient un point ou une espace au milieu
- **WHEN** chacun est ouvert par l'ouverture confinée
- **THEN** son contenu est rendu

#### Scenario: Même nom sous Linux
- **GIVEN** sous Linux, un fichier dont un segment finit par un point ou une espace
- **WHEN** il est ouvert par l'ouverture confinée
- **THEN** son contenu est rendu
