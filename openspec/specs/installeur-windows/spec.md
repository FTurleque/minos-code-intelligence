# installeur-windows Specification

## Purpose
Définit le comportement de l'installeur Windows de MINOS au-delà de la copie des fichiers : pendant la configuration, une rangée de progression par étape sélectionnée, alimentée par un protocole fermé que les scripts écrivent dans un fichier et dont l'état final découle de leur code de sortie ; à la désinstallation, le retrait de l'instance Docker (projet Compose, et sur purge ses volumes et images inutilisées), du bloc Codex borné par les marqueurs MINOS et du dossier vide du menu Démarrer, chaque échec étant journalisé et annoncé.

## Requirements

### Requirement: La désinstallation retire le projet Compose de l'instance Docker
À la désinstallation, l'installeur Windows SHALL arrêter puis retirer tous les conteneurs du projet Compose de l'instance, services des profils PostgreSQL et Ollama compris, puis ses réseaux, avant de supprimer ses fichiers. Avec la purge, il SHALL ensuite retirer les volumes du projet et les volumes externes de l'instance. Il SHALL NOT toucher les ressources d'un autre projet.

#### Scenario: Purge d'une instance avec PostgreSQL et Ollama
- **GIVEN** un démon simulé portant l'instance `minos-mcp-prod` (conteneurs PostgreSQL et Ollama en marche, volumes montés, deux réseaux) et une autre instance
- **WHEN** `powershell -File scripts/install/verify-docker-instance-removal.ps1` est exécuté
- **THEN** conteneurs, réseaux et volumes de `minos-mcp-prod` sont retirés et ceux de l'autre instance restent

#### Scenario: Ordre dans le désinstalleur
- **GIVEN** le gabarit de l'installeur
- **WHEN** `UninstallCleanupContractTest` est exécuté par `./mvnw -B -ntp -pl minos-app -am test`
- **THEN** `RemoveManagedDockerInstance` précède `RemoveMinosProgramPayload` et `DeleteMinosUserData`, et `compose down` inclut les profils `postgresql` et `ollama`

### Requirement: Sans purge, aucune donnée Docker n'est supprimée
Quand l'utilisateur refuse la purge, la désinstallation SHALL arrêter et retirer les conteneurs et les réseaux du projet Compose de l'instance, et SHALL NOT retirer aucun volume.

#### Scenario: Désinstallation sans purge
- **GIVEN** l'instance simulée `minos-mcp-prod`
- **WHEN** `verify-docker-instance-removal.ps1` appelle le script de retrait sans `-Purge`
- **THEN** aucun conteneur de l'instance ne tourne, tous les volumes restent et `docker volume rm` n'a pas été appelé

### Requirement: Un échec de retrait Docker est journalisé et annoncé
Chaque appel Docker du retrait SHALL être vérifié par son code de sortie. Un échec SHALL produire une ligne qui nomme l'objet, un verdict d'échec et un code de sortie non nul ; Docker indisponible SHALL donner un code distinct. Le désinstalleur SHALL recopier ces lignes dans son journal, toujours écrit, et annoncer l'échec hors mode silencieux, sauf Docker indisponible quand l'installation n'utilisait pas Docker.

#### Scenario: Volume refusé par le démon
- **GIVEN** un démon simulé qui refuse `docker volume rm`
- **WHEN** le script de retrait est exécuté avec `-Purge`
- **THEN** il sort en code 1, écrit `step=volume result=failed name=minos-mcp-prod-postgres-data` puis `MINOS DOCKER INSTANCE REMOVAL FAILED`

#### Scenario: Démon arrêté
- **GIVEN** un démon simulé qui ne répond pas
- **WHEN** le script de retrait est exécuté
- **THEN** il sort en code 3 et écrit `step=docker result=unavailable`

#### Scenario: Docker absent sans backend Docker
- **GIVEN** une installation dont le backend enregistré n'est pas `docker`, sur un poste sans Docker
- **WHEN** le désinstalleur reçoit le code 3 du script de retrait
- **THEN** le code est journalisé et aucun message n'est affiché

#### Scenario: Aucune redirection qui masque
- **GIVEN** le gabarit de l'installeur
- **WHEN** `powershell -File scripts/install/verify-installer-template.ps1` est exécuté
- **THEN** il exige `UninstallLogging=yes` et `LogScriptOutput`, et refuse `docker volume rm` dans le gabarit

### Requirement: La désinstallation retire le bloc Codex borné par les marqueurs MINOS
`configure-codex-mcp.ps1 -Action Uninstall` SHALL retirer, après sauvegarde, le bloc borné par `# BEGIN/END MINOS MANAGED MCP SERVER`, même adopté, et même si son état est absent ou sans mode connu, sans modifier le reste du fichier. Un bloc modifié depuis l'installation SHALL être conservé, avec un avertissement. Un état sans mode connu SHALL être signalé. Une section MINOS sans marqueurs SHALL NOT être modifiée. Un avertissement de retrait SHALL atteindre le journal de désinstallation.

#### Scenario: Fichier d'état absent
- **GIVEN** un `config.toml` avec un autre serveur, le bloc MINOS, une section qui le suit, et aucun fichier d'état
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` est exécuté
- **THEN** le bloc MINOS a disparu, les deux autres sections sont intactes et une sauvegarde existe

#### Scenario: Bloc modifié par l'utilisateur
- **GIVEN** un `config.toml` dont le bloc MINOS diffère de l'empreinte du fichier d'état
- **WHEN** l'action `Uninstall` est exécutée
- **THEN** le fichier est inchangé et un avertissement dit que la configuration de l'utilisateur est conservée

#### Scenario: Section non gérée
- **GIVEN** un `config.toml` contenant seulement `[mcp_servers.minos]` sans marqueurs, et aucun fichier d'état
- **WHEN** l'action `Uninstall` est exécutée
- **THEN** le fichier est inchangé

#### Scenario: État sans mode connu
- **GIVEN** un `config.toml` avec le bloc MINOS et un autre réglage, et un état dont le mode est absent ou inconnu
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` appelle l'action `Uninstall`
- **THEN** le bloc a disparu, l'autre réglage reste, et l'avertissement signale qu'une entrée Codex CLI peut rester

#### Scenario: État sans mode, bloc modifié
- **GIVEN** un bloc MINOS modifié, et un état sans mode qui porte l'empreinte du bloc d'origine
- **WHEN** le même script appelle l'action `Uninstall`
- **THEN** `config.toml` est inchangé et un avertissement le dit

### Requirement: La purge retire les images MINOS inutilisées
Avec la purge, la désinstallation SHALL retirer toutes les images `minos-code-intelligence:*` qu'aucun conteneur n'utilise, et la question de purge SHALL l'annoncer. Une image utilisée par un conteneur SHALL être gardée et journalisée, sans échec. Sans purge, le désinstalleur SHALL NOT demander le retrait des images. Une image d'un autre dépôt SHALL NOT être retirée.

#### Scenario: Images de plusieurs installations
- **GIVEN** un démon simulé portant trois images MINOS inutilisées, une image MINOS utilisée par une autre instance et une image d'un autre dépôt
- **WHEN** `verify-docker-instance-removal.ps1` appelle le script de retrait avec `-Purge -RemoveImages`
- **THEN** les trois images inutilisées sont retirées, l'image utilisée reste avec `result=kept-in-use`, l'autre dépôt reste, et le code de sortie est 0

#### Scenario: Paramètres du désinstalleur
- **GIVEN** le gabarit de l'installeur
- **WHEN** `UninstallCleanupContractTest` est exécuté
- **THEN** `-RemoveImages` n'est passé qu'avec `-Purge`, et la question de purge nomme les images Docker MINOS

### Requirement: Le dossier vide du menu Démarrer est retiré
La désinstallation SHALL retirer le dossier `{userprograms}\MINOS` une fois vide.

#### Scenario: Gabarit
- **GIVEN** le gabarit de l'installeur
- **WHEN** `UninstallCleanupContractTest` est exécuté
- **THEN** `[UninstallDelete]` contient `Type: dirifempty; Name: "{userprograms}\MINOS"`

### Requirement: Une rangée de progression par étape de configuration sélectionnée
Pendant la configuration post-installation, l'installeur Windows SHALL afficher sur la page d'installation une rangée (libellé et barre) pour chaque étape que les choix de l'assistant déclenchent : paramètres d'exécution, image Docker, PostgreSQL, Ollama, modèle Ollama, validation du backend, chaque client IA coché. Une étape non sélectionnée SHALL NOT avoir de rangée. Le libellé SHALL nommer l'étape sans son état, que seule la barre porte.

#### Scenario: Libellé sans état
- **GIVEN** le modèle de l'installeur au HEAD
- **WHEN** `InstallerSetupProgressContractTest.stepLabelNamesTheStepAndLeavesTheStateToTheBar` est exécuté
- **THEN** le libellé d'une rangée est le nom de son étape, sans « en attente », « en cours » ni « terminée »

#### Scenario: Backend Docker avec PostgreSQL et un client
- **GIVEN** le modèle de l'installeur au HEAD
- **WHEN** le test de contrat `InstallerSetupProgressContractTest` est exécuté par `./mvnw -B -ntp -pl minos-app -am test`
- **THEN** il constate que chaque rangée est créée sous la condition de sélection de son étape

#### Scenario: Installeur construit
- **GIVEN** un installeur construit par `scripts/release/build-local-windows-candidate.ps1`
- **WHEN** une installation interactive choisit le backend natif et un client IA
- **THEN** la page d'installation montre trois rangées, qui passent chacune au vert à la fin de leur étape

### Requirement: Les scripts signalent leurs étapes par un protocole fermé
Les scripts de configuration SHALL n'écrire la progression que si `-ProgressPath` est fourni, sous la forme `MINOS-PROGRESS step=<id> state=<état>[ percent=<n>]`, avec un identifiant d'une liste fermée, un état parmi `running`, `done`, `skipped` et un entier de 0 à 100. Toute autre valeur SHALL être ignorée sans écriture. Sans `-ProgressPath`, leur sortie SHALL rester inchangée.

#### Scenario: Ligne valide
- **GIVEN** la fonction d'émission extraite d'un script livré
- **WHEN** `python scripts/install/test_setup_progress.py -v` l'appelle avec `docker-image` et `running`
- **THEN** le fichier contient exactement `MINOS-PROGRESS step=docker-image state=running`

#### Scenario: Valeur refusée
- **GIVEN** la même fonction
- **WHEN** elle reçoit l'état `failed`, l'identifiant `Image Docker` ou le pourcentage 150
- **THEN** rien n'est écrit

#### Scenario: Sans chemin
- **GIVEN** la même fonction sans `-ProgressPath`
- **WHEN** elle est appelée
- **THEN** aucun fichier n'est créé

### Requirement: La progression est lue sans rediriger la sortie des scripts
L'installeur SHALL lancer les étapes par `Exec`, sans redirection de leur sortie, et SHALL lire le fichier de progression par un minuteur pendant l'attente. Il SHALL n'appliquer que les lignes terminées qui respectent la grammaire et désignent une rangée existante, et SHALL NOT afficher ni journaliser le reste du fichier.

#### Scenario: Contrat du modèle
- **GIVEN** le modèle de l'installeur
- **WHEN** `scripts/install/verify-installer-template.ps1` et le test de contrat sont exécutés
- **THEN** ils constatent `SetTimer`, `CreateCallback`, `KillTimer`, le passage de `-ProgressPath` aux scripts du backend et des clients, et l'absence d'`ExecAndLogOutput`

### Requirement: L'état final d'une étape découle du code de sortie
À la fin d'un script, l'installeur SHALL passer en vert les rangées en cours si le code est 0, et en rouge les rangées en cours si le code est non nul ; si aucune n'est en cours, la première rangée en attente, ou à défaut la dernière rangée du groupe, SHALL passer en rouge. Une rangée jamais signalée SHALL NOT passer au vert. Le message d'erreur existant SHALL être conservé.

#### Scenario: Échec du backend
- **GIVEN** le modèle de l'installeur
- **WHEN** le test de contrat lit la fin de l'étape du backend
- **THEN** l'échec marque les rangées en cours en rouge avant le `MsgBox` existant, et les rangées des clients restent « non exécutée »

### Requirement: Un pourcentage n'est affiché que s'il est fourni par l'outil
Une barre SHALL être indéterminée pendant une étape en cours, sauf si un pourcentage a été reçu pour elle. Seul le téléchargement du modèle Ollama SHALL émettre un pourcentage, lu dans la sortie de `ollama pull` ; si cette sortie n'en contient pas, aucun SHALL NOT être émis. La sortie reste conservée pour le message d'échec.

#### Scenario: Sortie d'Ollama avec retours chariot
- **GIVEN** la fonction d'analyse extraite de `configure-m30-docker-services.ps1`
- **WHEN** `python scripts/install/test_setup_progress.py -v` lui passe une sortie avec `\r`, séquences ANSI et `42%`
- **THEN** elle rend 42, et elle ne rend rien pour une sortie sans pourcentage

### Requirement: La progression ne contient aucun secret et laisse le mode smoke inchangé
Une ligne de protocole SHALL ne contenir ni chemin, ni URL, ni nom de modèle, ni mot de passe. En mode smoke (`IsSmokeBuild`), l'installeur SHALL NOT créer de rangée ni passer `-ProgressPath`. Les scripts livrés SHALL rester en ASCII seul.

#### Scenario: Fonctions d'émission sans texte libre
- **GIVEN** les scripts livrés
- **WHEN** le test de contrat et `M29InstallerBackendLifecycleContractTest` sont exécutés
- **THEN** chaque fonction d'émission n'a que les paramètres d'étape, d'état et de pourcentage, et les scripts sont en ASCII

#### Scenario: Mode smoke
- **GIVEN** le modèle de l'installeur
- **WHEN** le test de contrat lit la création des rangées
- **THEN** elle sort sur `IsSmokeBuild()` avant de créer une rangée

### Requirement: Une seule case Codex est présentée comme déjà configurée
Quand Codex CLI et Codex Desktop sont détectés, le préflight SHALL déclarer déjà configuré le seul Codex que nomme le mode enregistré par MINOS (`cli`, ou `toml` pour Desktop). Sans mode connu, il SHALL n'en déclarer aucun. La page « Clients IA » SHALL alors décocher et désactiver l'autre case Codex, avec sa raison. Elle SHALL NOT s'ouvrir avec les deux cases cochées.

#### Scenario: Codex CLI déjà configuré
- **GIVEN** Codex CLI et Codex Desktop détectés, et un état Codex de mode `cli` pour cette installation
- **WHEN** `powershell -File scripts/install/verify-mcp-client-preflight.ps1` est exécuté
- **THEN** `CodexCli` porte `AlreadyManaged=1`, `CodexDesktop` porte `AlreadyManaged=0`, et les deux restent disponibles

#### Scenario: Codex Desktop déjà configuré
- **GIVEN** les deux Codex détectés, et un état Codex de mode `toml` pour cette installation
- **WHEN** le même script est exécuté
- **THEN** `CodexDesktop` porte `AlreadyManaged=1` et `CodexCli` porte `AlreadyManaged=0`

#### Scenario: État sans mode connu
- **GIVEN** les deux Codex détectés, et un état Codex géré dont le mode est absent ou inconnu
- **WHEN** le même script est exécuté
- **THEN** les deux Codex portent `AlreadyManaged=0`, et le préflight réussit

#### Scenario: Aucun Codex configuré
- **GIVEN** les deux Codex détectés, sans fichier d'état Codex
- **WHEN** le même script est exécuté
- **THEN** les deux Codex portent `AlreadyManaged=0`

#### Scenario: Codex CLI configuré mais commande inutilisable
- **GIVEN** un état Codex de mode `cli`, Codex Desktop détecté, et une commande `codex` absente ou qui ne répond pas dans le délai
- **WHEN** le même script est exécuté
- **THEN** `CodexCli` est indisponible, `CodexDesktop` reste disponible, et les deux portent `AlreadyManaged=0`

#### Scenario: Autre case réservée dans le gabarit
- **GIVEN** le gabarit de l'installeur
- **WHEN** `powershell -File scripts/install/verify-installer-template.ps1` est exécuté
- **THEN** il constate qu'après le préflight, la case Codex configurée décoche et désactive l'autre, et que le refus de deux cases Codex cochées demeure

### Requirement: Configurer Codex Desktop enregistre son mode
Quand Codex Desktop est choisi et que le bloc MINOS marqué de `config.toml` est déjà conforme, `configure-codex-mcp.ps1` SHALL enregistrer le mode `toml` si l'état manque, nomme un autre mode ou n'en nomme aucun, sans modifier `config.toml`. Une section MINOS sans marqueurs SHALL être refusée, sans modifier l'état.

#### Scenario: Bloc conforme, état d'un autre mode ou sans mode
- **GIVEN** un bloc MINOS conforme, et un état de mode `cli` ou sans mode
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` est exécuté
- **THEN** l'état porte le mode `toml` et l'empreinte du bloc, et `config.toml` est inchangé

#### Scenario: Bloc périmé, état sans mode
- **GIVEN** un bloc MINOS marqué qui n'est plus conforme, et un état sans mode
- **WHEN** le même script est exécuté
- **THEN** le bloc est réparé, sans erreur de lecture de l'état

#### Scenario: Section sans marqueurs
- **GIVEN** une section `[mcp_servers.minos]` sans marqueurs, et un état de mode `cli` ou sans mode
- **WHEN** le même script est exécuté
- **THEN** la configuration est refusée ; `config.toml` et l'état sont inchangés

### Requirement: Un nom de serveur MCP personnalisé vaut pour toute la configuration
Sous un nom de serveur MCP personnalisé, la configuration des clients SHALL n'ajouter et ne retirer que des entrées de ce nom. Pour Codex Desktop, les deux tables du bloc SHALL porter ce nom, et une section utilisateur de ce nom sans marqueurs SHALL être refusée, sans modifier `config.toml`.

#### Scenario: Tables Codex sous un nom personnalisé
- **GIVEN** un `config.toml` avec une section utilisateur d'un autre nom, et les noms `perso`, `per-so` et `minos`
- **WHEN** `powershell -File scripts/install/verify-codex-mcp-integration.ps1` installe puis retire l'intégration sous chaque nom
- **THEN** le bloc ne contient que `[mcp_servers.<nom>]` et `[mcp_servers.<nom>.env]`, et le retrait rend le fichier d'origine

#### Scenario: Section utilisateur du même nom
- **GIVEN** une section `[mcp_servers.<nom>]` sans marqueurs, pour chacun des trois noms
- **WHEN** le même script lance l'installation sous ce nom
- **THEN** elle est refusée et `config.toml` est inchangé

#### Scenario: Client à configuration JSON
- **GIVEN** une configuration Claude Desktop qui porte déjà un serveur `minos` de l'utilisateur
- **WHEN** `powershell -File scripts/install/verify-mcp-client-backend-routing.ps1` installe puis retire MINOS sous le nom `per-so`
- **THEN** seule l'entrée `per-so` est ajoutée puis retirée, et le serveur `minos` reste intact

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

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [installeur-windows](../../../docs/architecture/diagrams/capacites/installeur-windows.md)
