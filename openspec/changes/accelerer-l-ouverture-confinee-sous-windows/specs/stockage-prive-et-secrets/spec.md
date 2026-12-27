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
L'ouverture confinée SHALL refuser un fichier dont un répertoire parent, à quelque niveau que ce soit, est un lien symbolique, une jonction, un objet spécial ou n'est pas un répertoire, même si sa cible est dans la racine. Un parent remplacé entre le premier contrôle et l'ouverture SHALL être refusé. Aucun octet de la cible SHALL n'être rendu.

#### Scenario: Jonction au milieu du chemin
- **GIVEN** sous Windows, un fichier dont le troisième parent sur cinq est une jonction vers un dossier hors de la racine, puis vers un dossier de la racine
- **WHEN** il est ouvert par l'ouverture confinée
- **THEN** les deux ouvertures échouent par un refus de confinement

#### Scenario: Parent remplacé juste avant l'ouverture
- **GIVEN** un parent contrôlé, remplacé par une jonction (Windows) ou un lien (Linux) dans le traitement que le test insère avant l'ouverture
- **WHEN** le fichier est ouvert
- **THEN** sous Windows, l'ouverture échoue par un refus de confinement ; sous Linux, elle échoue ou rend le fichier du répertoire d'origine, jamais celui de la cible

#### Scenario: Nom court d'un répertoire
- **GIVEN** sous Windows, sur un volume qui crée des noms courts, une racine désignée par son nom 8.3
- **WHEN** un fichier régulier de cette racine est ouvert
- **THEN** il est rendu
