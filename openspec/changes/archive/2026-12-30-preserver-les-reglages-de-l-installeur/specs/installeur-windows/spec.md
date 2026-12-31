## ADDED Requirements

### Requirement: L'installeur conserve les réglages qu'il ne gère pas
À chaque écriture de `config/minos.properties`, dossier natif ou Docker, l'installation SHALL conserver telles quelles les lignes qui ne portent aucune clé de stockage (`minos.postgres.password` comprise) ou de recherche sémantique gérée, commentaires compris. Elle SHALL refuser, sans le modifier, un fichier qui n'est pas en UTF-8 ou dépasse 256 Kio. `minos.semantic.timeoutSeconds` SHALL être conservé sans `-SemanticTimeoutSeconds`.

#### Scenario: Deux passages sur un fichier complété à la main
- **GIVEN** un fichier portant un commentaire, des clés non gérées et une valeur sur deux lignes
- **WHEN** `python scripts/install/test_runtime_settings_storage.py` lance l'installation deux fois, sous Windows PowerShell 5.1 et `pwsh`
- **THEN** ces lignes restent, les clés gérées sont remplacées et le second passage ne change rien

#### Scenario: Fichier absent ou vide
- **GIVEN** un dossier de données sans fichier, ou avec un fichier vide
- **WHEN** le même test lance l'installation
- **THEN** le fichier porte le stockage `local` et la recherche sémantique choisie

#### Scenario: Services Docker gérés
- **GIVEN** un fichier Docker complété à la main
- **WHEN** le même test lance l'écriture de `configure-m30-docker-services.ps1`
- **THEN** les réglages ajoutés restent et les clés gérées sont celles de l'exécution

#### Scenario: Fichier illisible refusé
- **GIVEN** un fichier qui n'est pas en UTF-8
- **WHEN** le même test lance l'installation
- **THEN** elle échoue, le fichier est inchangé et aucun état n'est écrit

### Requirement: Le stockage ne change que par un choix explicite
Sans choix explicite, l'installation SHALL conserver le stockage enregistré et ses clés `minos.postgres.*` ; sans fichier, elle SHALL écrire `local`. L'installeur SHALL NOT transmettre de stockage en mode Standard ou silencieux. La base gérée par Docker SHALL NOT rester dans le dossier natif. Dans le dossier Docker, une base non gérée SHALL faire refuser la configuration sans choix. Un échec avant l'enregistrement SHALL y rétablir le fichier trouvé, au passage suivant si le script est tué.

#### Scenario: PostgreSQL externe conservé
- **GIVEN** un dossier natif en `postgresql` sur un serveur externe
- **WHEN** `python scripts/install/test_runtime_settings_storage.py` lance l'installation sans `-StorageBackend`
- **THEN** le stockage et les clés `minos.postgres.*` sont inchangés

#### Scenario: Retour à local choisi
- **GIVEN** le même dossier
- **WHEN** le test lance l'installation avec `-StorageBackend local`
- **THEN** le stockage devient `local`, les clés `minos.postgres.*` disparaissent et les clés non gérées restent

#### Scenario: Base gérée par Docker hors du dossier natif
- **GIVEN** un dossier natif qui désigne l'hôte `minos-postgres`
- **WHEN** le test lance l'installation sans `-StorageBackend`
- **THEN** le stockage devient `local`

#### Scenario: Mise à jour du runtime Docker
- **GIVEN** un dossier Docker sur la base gérée
- **WHEN** le test lance `configure-docker-mcp.ps1` sans `-StorageBackend`
- **THEN** les services gérés sont configurés en `postgresql`

#### Scenario: Base Docker non gérée
- **GIVEN** un dossier Docker sur une base PostgreSQL non gérée
- **WHEN** le test lance `configure-docker-mcp.ps1` sans `-StorageBackend`
- **THEN** la configuration est refusée, aucun workflow n'est lancé et le fichier est inchangé

#### Scenario: Échec de la configuration Docker
- **GIVEN** un dossier Docker sur la base gérée
- **WHEN** le workflow Docker échoue
- **THEN** le fichier retrouve son contenu d'origine

#### Scenario: Mot de passe en clair
- **GIVEN** un fichier portant `minos.postgres.password`
- **WHEN** le test choisit `local`, un autre serveur ou la base gérée
- **THEN** cette clé disparaît, et elle reste sans choix sur un PostgreSQL externe

#### Scenario: Noms de la base gérée
- **GIVEN** un dossier Docker sur la base gérée avec son compte, sa base et son schéma
- **WHEN** le test lance `configure-docker-mcp.ps1`
- **THEN** les services gérés reçoivent ces trois noms

#### Scenario: Script tué pendant le workflow
- **GIVEN** un passage tué après la neutralisation du fichier
- **WHEN** le test relance la configuration
- **THEN** elle repart du fichier d'origine et ne laisse aucune copie

#### Scenario: Démarrage en échec après un choix local
- **GIVEN** un choix `local` enregistré
- **WHEN** le démarrage du plan de requête échoue
- **THEN** le fichier et le marqueur restent en `local`

#### Scenario: Stockage écrit avec des échappements
- **GIVEN** une clé ou une valeur de stockage échappée ou sur deux lignes
- **WHEN** le test lance l'installation sans `-StorageBackend`
- **THEN** le stockage est conservé

#### Scenario: Gabarit de l'installeur
- **GIVEN** le gabarit de l'installeur
- **WHEN** `powershell -File scripts/install/verify-installer-template.ps1` est exécuté
- **THEN** le stockage n'est transmis que d'une page affichée, présélectionnée d'après le fichier natif
