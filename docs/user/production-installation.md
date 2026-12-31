# Installation PROD de MINOS sous Windows

Ce guide décrit le parcours utilisateur de MINOS sous Windows.

Le parcours normal ne nécessite **ni clone Git, ni Maven, ni JDK pour exécuter MINOS** : la distribution Windows contient son propre runtime Java, **et les indexeurs de MINOS** (voir §2 bis) : après l'installation, aucune commande `tools install` n'est à lancer, y compris sur un poste neuf sans réseau (l'essai réel, réseau coupé, reste à faire : voir §2 bis). Ce que la distribution ne contient pas, c'est la toolchain du **projet analysé** (JDK, Git Bash, Go, SDK .NET…) : elle appartient au poste de développement, MINOS la détecte et la nomme (`minos.cmd doctor`) sans l'installer. Voir l'[ADR 0040](../project/history/adr/0040-distribution-auto-portante-indexeurs-embarques.md).

> Dernière release : **1.3.0**, publiée le **10 novembre 2026** ([note de version](release-notes/1.3.0.md)). Le tag, le SHA et les assets de chaque release sont dans [`STATUS.md`](../project/governance/STATUS.md). L'issue #98 (sandbox worker OS réelle) est fermée sur le plan des primitives Linux/Windows, mais la qualification pour du code non fiable reste refusée : `remote index` est fail-closed sur tous les OS (voir le constat A1 de [`../project/audits/archive/2026-09/AUDIT-2026-09.md`](../project/audits/archive/2026-09/AUDIT-2026-09.md)).

## 1. Parcours recommandé

Utiliser le setup Windows :

```text
MINOS-<version>-windows-x64-setup.exe
        ↓
vérifier SHA-256
        ↓
lancer setup.exe
        ↓
Type d'installation
  ├── Standard — recommandé
  └── Avancée
        ↓
Mode MCP — un seul choix
  ├── MCP natif Windows — recommandé
  ├── MCP Docker — isolation renforcée
  └── Ne pas configurer maintenant
        ↓
[Avancée] Stockage
  ├── Local intégré
  └── PostgreSQL + pgvector
        ↓
[Avancée] Recherche sémantique
  ├── Désactivée
  ├── Hash local
  └── Ollama
        ↓
Clients IA détectés
        ↓
[Docker] données / instance
        ↓
Résumé de l'installation
        ↓
installation + validation + handshake
```

Le ZIP reste une distribution portable/automatisation/diagnostic. Le checkout source est réservé au développement.

## 2. Assets d'une release Windows

Une release complète publie :

```text
MINOS-<version>-windows-x64-setup.exe
MINOS-<version>-windows-x64-setup.exe.sha256
minos-<version>-windows-x64.zip
minos-<version>-windows-x64.zip.sha256
minos-<version>.cdx.json
minos-<version>.cdx.json.sha256
MINOS-<version>-THIRD-PARTY-NOTICES.txt
MINOS-<version>-THIRD-PARTY-NOTICES.txt.sha256
```

Exemple de vérification, où `<version>` est la version téléchargée :

```powershell
$Version = '<version>'
Get-FileHash ".\MINOS-$Version-windows-x64-setup.exe" -Algorithm SHA256
Get-Content ".\MINOS-$Version-windows-x64-setup.exe.sha256"
```

Les empreintes doivent être identiques. Ne pas exécuter un setup dont le hash ne correspond pas.

Depuis la 1.3.0, chaque fichier d'une release, hors `.sha256`, porte aussi une **attestation de provenance** GitHub, vérifiable avec la CLI `gh` :

```powershell
gh attestation verify ".\MINOS-$Version-windows-x64-setup.exe" --repo FTurleque/minos-code-intelligence
```

Elle prouve que le fichier a été produit par le workflow de release de ce dépôt, au commit de la release. **Les installateurs et exécutables ne sont pas signés Authenticode** : Windows SmartScreen peut avertir au premier lancement ; l'empreinte et l'attestation sont les preuves d'origine disponibles.

La release publie en plus la variante **lite** du ZIP (voir §2 bis) :

```text
minos-<version>-windows-x64-lite.zip
minos-<version>-windows-x64-lite.zip.sha256
minos-<version>-lite.cdx.json
minos-<version>-lite.cdx.json.sha256
MINOS-<version>-lite-THIRD-PARTY-NOTICES.txt
MINOS-<version>-lite-THIRD-PARTY-NOTICES.txt.sha256
```

## 2 bis. Variantes, outils embarqués et prérequis du poste

| Variante | Contenu | Taille du ZIP (mesure du 2026-10-02) | Usage |
|---|---|---|---|
| **Complète** (`minos-<version>-windows-x64.zip` et le setup) | MINOS, son runtime Java et le répertoire `tools\` : les indexeurs **scip-java** (Coursier, Apache Maven, classpath de scip-java) et **scip-typescript** (Node.js, paquets) | environ 220 Mio (67 Mio sans les outils, 154 Mio d'outils) | recommandée : poste neuf, poste sans réseau, rien à installer |
| **Lite** (`minos-<version>-windows-x64-lite.zip`) | la même chose sans `tools\` | 67 Mio | poste qui gère ses propres outils, ou place limitée ; `minos.cmd tools install <provider>` installe un outil à la demande (réseau requis), sauf scip-java, qui s'installe dans la distribution WSL2 ([§2 ter](#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)) |

Les outils de la variante complète sont décrits par `tools\TOOLS-MANIFEST.json` (identifiant, version, empreinte SHA-256, taille, licence, origine). Au premier usage (`doctor`, `tools verify`, `index`…), MINOS les copie vers `MINOS_HOME\tools` **après avoir comparé leur SHA-256 à celui du catalogue embarqué dans le JAR** (`embedded-tools.json`, la même description que celle de l'image Docker) : un outil altéré, supprimé ou remplacé par un lien est refusé (`INVALID`, avec la consigne de réinstaller le paquet), jamais remplacé en silence par un téléchargement. La garantie d'intégrité s'exerce à l'**amorçage** ; ensuite seuls les deux arbres assemblés (`node_modules` de scip-typescript, classpath de scip-java) sont revérifiés à chaque inspection (empreinte, marqueur d'origine, absence de lien ou de point de réanalyse), les artefacts épinglés extraits (Coursier, Maven, Node) ne le sont pas. Le répertoire d'installation reste en lecture seule ; rien ne s'exécute depuis lui. Deux composants (le `node_modules` de scip-typescript et le classpath de scip-java) sont assemblés à la construction : aucun amont n'en épingle les octets, leur empreinte est celle du manifeste du paquet signé, plus faible qu'un artefact épinglé ; elles sont vérifiées à l'amorçage et à chaque inspection.

`MINOS_TOOLS_OFFLINE=1` interdit le téléchargement des artefacts épinglés ; les résolutions faites par npm, Coursier et `go install` ne lisent pas ce réglage. Pour un outil livré, sauf scip-java (refusé sous Windows natif), `minos.cmd tools install <provider>` ne télécharge rien de nouveau : il réutilise la charge embarquée si elle est saine (pour obtenir des versions plus récentes des outils, installer un MINOS plus récent) ; il sert aux providers non livrés. Le répertoire de la charge se déduit du lanceur (`<installation>\tools`) ; la variable `MINOS_EMBEDDED_TOOLS_DIR` (et la propriété `minos.embedded.tools`) le remplace pour les tests et l'image Docker : elle relève de l'environnement de l'utilisateur, sans frontière de privilège, et chaque artefact épinglé reste comparé au SHA-256 du catalogue, quel que soit le répertoire. MINOS ne supprime ni les archives conservées sous `MINOS_HOME\tools`, ni les anciennes versions des outils : cet espace reste occupé après une mise à jour.

**Ce que le poste doit avoir** (jamais installé par MINOS) :

| Langage du projet | Prérequis du poste |
|---|---|
| TypeScript | rien d'autre : l'indexeur et son Node.js sont livrés. L'installation et l'indexation sur une machine **coupée du réseau** n'ont pas encore été essayées ; aucune version n'est donc qualifiée hors ligne à ce jour |
| Java (Maven) | un **JDK complet** (`JAVA_HOME` pointant sur un JDK avec `javac` et `jar` ; le runtime embarqué de MINOS n'en tient pas lieu), **Git for Windows** (`Git\bin\bash.exe`), **Windows PowerShell 5.1** et `csc.exe` (tous deux fournis par Windows). Sous Windows natif, scip-java reste `BLOCKED` ([ADR SEC-0074](../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) : un projet Java s'indexe par WSL2, voir [§2 ter](#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2) |
| Go, C#, Rust, C/C++, Python | Go, SDK .NET 10, cargo, toolchain C++ et Python 3.10+ ; ces indexeurs (scip-go, scip-dotnet, scip-clang, rust-analyzer, scip-python) ne sont pas embarqués (pas de binaire Windows amont, ou toolchain du poste requise) et restent installables comme avant |

Ce tableau décrit un poste Windows. Sous Linux, le JDK et le Maven 3.9.x de `scip-java` sont exécutés dans le bac à sable bubblewrap, sans réseau : voir [JDK et Maven de `scip-java` dans le bac à sable](troubleshooting.md#linux--jdk-et-maven-de-scip-java-dans-le-bac-à-sable). Le build Maven y lit ses greffons et dépendances dans un dépôt Maven que vous désignez : voir [dépôt Maven désigné, build hors ligne](troubleshooting.md#linux--dépôt-maven-désigné-build-hors-ligne).

`minos.cmd doctor` et `minos.cmd tools verify` nomment ce qui manque : un diagnostic préfixé `machine prerequisite (not shipped by MINOS)` est une dépendance externe, `tools origin: …=embedded` ou `=downloaded` dit d'où vient chaque outil géré. Les licences et les mentions obligatoires sont dans `supply-chain\THIRD-PARTY-NOTICES.txt` (dont l'offre de sources pour les composants EPL, CDDL et GPL avec exception classpath embarqués avec le classpath de scip-java ; le dépôt `coursier/launchers`, d'où vient `cs.exe`, ne porte pas de fichier LICENSE propre : la licence est celle du projet coursier, Apache-2.0).

**Mise à jour** : `integration\update-installation.ps1` traite `tools\` comme le reste du payload (copie en staging, bascule, rollback). Installer le ZIP lite sur une installation complète **supprime** l'ancien `tools\` géré (sauvegardé, restauré si l'activation échoue) ; les outils déjà amorcés sous `MINOS_HOME\tools` ne sont pas touchés.

## 2 ter. Indexer un projet Java depuis Windows par WSL2

`minos index <projet> --via-wsl` indexe un projet Java Maven depuis Windows : scip-java tourne dans une distribution WSL2, sous le bac à sable Linux (bubblewrap, cgroup v2 délégué par systemd, réseau coupé), avec le jar de l'installation Windows ; l'installation Windows vérifie l'index reçu puis l'importe. Les autres langages du projet restent indexés sous Windows. `--wsl-distro <nom>` choisit la distribution ; sans l'option, c'est la distribution WSL par défaut. Décision : [ADR SEC-0074](../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md).

**Ce que la distribution doit avoir** (jamais installé par MINOS) :

| Prérequis | Contrôle `doctor` (`wslJava`) |
|---|---|
| WSL2 (pas WSL1) et une distribution Linux | `wsl-version` |
| systemd actif (`[boot] systemd=true` dans `/etc/wsl.conf`) et son gestionnaire utilisateur | `systemd` |
| cgroup v2 avec les contrôleurs `cpu`, `memory` et `pids` délégués au gestionnaire utilisateur | `cgroup-delegation` |
| `bubblewrap` (`sudo apt install bubblewrap`) | `bubblewrap` |
| un Java 21 ou plus récent sur le `PATH`, pour lancer le jar de MINOS | `minos-jvm` |
| Maven 3.9.x installé sous `/usr` (par exemple `/usr/local/apache-maven-3.9.x`, avec `mvn` sur le `PATH`) | `maven` |
| un JDK du projet installé sous `/usr` (paquet `openjdk-21-jdk-headless` : `/usr/lib/jvm/java-21-openjdk-amd64`) | `project-jdk` |
| un dépôt Maven dédié dans le système de fichiers Linux, peuplé par vous, sans entrée cachée à sa racine | `maven-repository` |

Le bac à sable ne monte que `/usr`, `/bin`, `/lib`, `/lib64` et `/sbin` : un JDK ou un Maven installé ailleurs (`/opt`, dossier personnel) ne lui est pas visible. Le JDK du projet est désigné explicitement, même s'il est déjà le `java` par défaut de la distribution.

**Mise en place, dans la distribution** :

1. Désigner le JDK et le dépôt dans la configuration MINOS de la distribution, `~/.minos/config/minos.properties` (droits `600`) :

   ```properties
   minos.scip.java.project-jdk=/usr/lib/jvm/java-21-openjdk-amd64
   minos.scip.java.maven-repository=/home/<compte>/minos-maven-repo
   ```

2. Peupler le dépôt dédié sans lancer Maven dans le projet analysé : copier les dossiers visibles d'un dépôt existant (`~/.m2/repository/*`, sans `.locks` ni `.meta`), puis ajouter un artefact manquant par `mvn -Dmaven.repo.local=<dépôt> dependency:get -Dartifact=<groupe>:<artefact>:<version>` lancé hors du projet. Le build de l'indexation est hors ligne : un artefact absent du dépôt le fait échouer, et le diagnostic du run le nomme.
3. Installer scip-java dans la distribution avec le jar de l'installation Windows :

   ```bash
   java -cp /mnt/c/Users/<compte>/AppData/Local/Programs/MINOS/lib/minos.jar com.minos.cli.MinosLauncher tools install scip-java
   ```

**Vérifier puis indexer, sous Windows** :

```powershell
minos.cmd doctor
minos.cmd index <projet> --via-wsl
```

La section `wslJava` de `doctor` doit lister les huit contrôles à l'état `OK` ; un contrôle `MISSING` nomme l'action attendue et `minos index --via-wsl` refuse alors de lancer quoi que ce soit.

**Limites** :

- la voie n'existe que depuis une installation empaquetée (setup ou ZIP) et pour un projet sur un lecteur local (`X:\…`) ;
- la ligne d'échec d'un run renvoie à `runs/<run>/scip-java/provider.stderr.log` de la distribution, que le worker supprime à la fin du run : pour lire la cause, rejouer l'indexation dans la distribution (`minos index` du jar, lancé dans un scope `systemd-run --user --scope -p Delegate=yes`) ;
- chaque JVM du build se dimensionne sur les limites du bac à sable (8 Gio, 8 processeurs au plus) ;
- mesure de référence (Ubuntu 24.04, WSL2, 16 cœurs, 24 Gio) : `fixtures/java/java-simple` en 14 s, un projet Maven multi-module d'environ 1 500 fichiers Java en 190 à 430 s, et le code Java de MINOS (15 modules, sans `fixtures/`, `scripts/` ni `docs/`, écartés par un `.minosignore`) en 12 min.

## 3. Programme et données

Programme par défaut :

```text
%LOCALAPPDATA%\Programs\MINOS
```

Données par défaut :

```text
%LOCALAPPDATA%\MINOS\data
```

État global des intégrations et backups :

```text
%LOCALAPPDATA%\MINOS\mcp-client-integrations.json
%LOCALAPPDATA%\MINOS\codex-mcp-integration.json
%LOCALAPPDATA%\MINOS\mcp-clients.log
%LOCALAPPDATA%\MINOS\backups\mcp-clients\...
```

Le programme et les données sont séparés afin qu'un upgrade ou une désinstallation standard ne détruise pas les index/snapshots de l'utilisateur.

Le dossier programme porte sa propre preuve d'ownership :

```text
%LOCALAPPDATA%\Programs\MINOS\.minos-installation.json
```

Voir §11.2 pour son rôle exact dans la mise à jour transactionnelle.

## 4. Type d'installation

### Standard — recommandé

Standard conserve les defaults sûrs et limite les choix avancés. Le point d'entrée MCP reste sélectionnable et MINOS utilise ses defaults de stockage/sémantique.

### Avancée

Avancée expose :

- `MINOS_HOME` / data root ;
- nom du serveur MCP ;
- backend MCP ;
- stockage local ou PostgreSQL/pgvector ;
- provider sémantique ;
- configuration PostgreSQL externe si applicable ;
- configuration Ollama ;
- dossier de données et nom d'instance du runtime Docker.

Les trois axes principaux sont indépendants :

```text
runtime MCP   native | docker | none
storage       local | postgresql
semantic      disabled | local-hash | ollama
```

## 5. Mode MCP

Le wizard propose exactement :

```text
( ) MCP natif Windows — recommandé
( ) MCP Docker — isolation renforcée
( ) Ne pas configurer maintenant
```

Un seul choix est possible.

Lors d'un upgrade, le backend reconnu dans :

```text
%LOCALAPPDATA%\MINOS\data\runtime\backend.properties
```

ou dans l'état durable de l'installateur est présélectionné.

### Contrat backend-agnostic

Tous les clients utilisent :

```text
command = %LOCALAPPDATA%\Programs\MINOS\app\minos.exe
args    = mcp
env     = MINOS_HOME=%LOCALAPPDATA%\MINOS\data
```

Les configurations clientes ne contiennent ni `docker exec`, ni nom de conteneur, ni fichier Compose. Le routage se fait derrière `minos.exe mcp`.

Changer `native ↔ docker` ne nécessite donc pas de réécrire Copilot, Claude ou Codex.

### Docker fail-closed

Si **MCP Docker** est explicitement choisi, Docker Desktop et son daemon Linux doivent être disponibles.

Si Docker ne répond pas, le wizard bloque et indique de démarrer/corriger Docker ou de revenir choisir un autre mode. MINOS ne bascule jamais silencieusement vers le natif.

### Projets du runtime Docker

Le setup ne demande aucun dossier de projets et n'en monte aucun. Après l'installation, chaque projet s'expose un par un, en lecture seule, par `prod-mcp-release.ps1 -Action AddProject -ProjectPath <dossier>` : voir [Projets exposés au runtime Docker](docker-runtime.md#projets-exposés-au-runtime-docker).

## 6. Stockage

### Local intégré

Le backend local reste le choix par défaut et conserve les stores MINOS historiques.

### PostgreSQL + pgvector

Le backend PostgreSQL est réel et utilise pgvector pour le stockage/retrieval vectoriel applicable.

- avec runtime natif : le wizard demande une URL JDBC, un utilisateur, un secret et un schéma ; la base est externe au setup ;
- avec runtime Docker : MINOS peut gérer PostgreSQL/pgvector dans le stack Docker et un volume persistant dédié.

Pour une base PostgreSQL **externe non-loopback**, l'URL JDBC doit utiliser `sslmode=verify-full`. Le **nom** du paramètre doit être `sslmode`, exactement, en minuscules et sans encodage : le pilote JDBC ne reconnaît que cette clé et ignorerait `SSLMODE` ou `ssl%6Dode`, retombant sur un TLS opportuniste sans vérification de certificat ; MINOS refuse donc ces URL (`PostgresUrl contains unsupported parameter`) au lieu de les accepter. La **valeur** est insensible à la casse (`VERIFY-FULL`). Le bouclage IPv6 `[::1]` (ou `[0:0:0:0:0:0:0:1]`) est reconnu comme bouclage ; toute autre forme IPv6 (adresse mappée IPv4 comme `[::ffff:127.0.0.1]`, forme abrégée comme `[0::1]`) est traitée comme externe et exige `sslmode=verify-full`. Les credentials et secrets sont refusés dans l'URL JDBC et restent fournis séparément ; le secret peut être importé depuis un fichier dédié dont la lecture est bornée. Le PostgreSQL Docker géré par MINOS est explicitement identifié comme interne au runtime et n'est pas soumis à cette règle TLS externe.

Il n'existe pas de fallback silencieux PostgreSQL→local.

Pour changer ces réglages après l'installation, à la main : [Configurer MINOS](configuration.md#stockage). Un passage de l'installateur, mise à jour comprise, conserve les réglages qu'il ne gère pas et ne change le stockage que sur un choix à la page « Stockage » ([détail](configuration.md#le-fichier-configminosproperties)).

L'historique d'import SCIP (`MINOS_HOME/cli-index-history/<projet>.properties`) reste un fichier de `MINOS_HOME` quel que soit le backend : il n'est pas écrit en base. C'est une preuve secondaire, l'instantané actif fait foi ; un historique absent ou perdu se reconstruit au prochain `import-scip`.

MINOS migre le schéma de la base à l'ouverture, en une transaction. Une base migrée par une version de MINOS est refusée par une version plus ancienne (`PostgreSQL schema is newer than this MINOS runtime`) : revenir à une version antérieure demande la sauvegarde de la base prise avant la mise à jour ([§13 bis](#13-bis-revenir-à-une-version-antérieure)). Depuis le schéma 5, la base conserve l'offre de reprise d'une indexation interrompue, comme le stockage local ; le schéma 6 tient en plus le nombre de documents de chaque index sémantique ; le schéma 7 enregistre la version des documents de chaque index, sans demander de resynchronisation. Un MINOS plus ancien encore démarré sur la base échoue à écrire un index sémantique jusqu'à son remplacement ; l'index existant reste inchangé. Une étape en échec annule toute la migration et donne `PostgreSQL schema migration to version <n> failed`.

Une base PostgreSQL externe n'est jamais supprimée par l'uninstaller MINOS.

## 7. Recherche sémantique

Le wizard avancé propose :

```text
Désactivée — recommandé
Hash local — déterministe, sans modèle IA
Ollama — modèle local
```

La recherche structurée reste autoritative ; la recherche sémantique/hybride reste explicitement heuristique.

### Ollama avec runtime natif

MINOS se connecte à une instance Ollama locale existante via un endpoint loopback autorisé.

**Le setup MINOS n'installe pas de binaire Ollama natif.**

### Ollama avec runtime Docker

MINOS peut gérer un sidecar Ollama sur le réseau interne du stack. Aucun port public n'est nécessaire au query plane.

Le wizard peut demander le téléchargement/provisionnement d'un modèle. Dans ce cas, l'egress nécessaire au pull est temporaire et retiré ensuite.

## 8. Clients IA

La page **Clients IA** apparaît lorsqu'un backend MCP est sélectionné.

Une intégration indisponible :

- reste désactivée ;
- affiche une raison ;
- n'est jamais écrite automatiquement.

Une intégration disponible n'est configurée que si l'utilisateur coche explicitement la case.

Le wizard expose séparément :

```text
[ ] GitHub Copilot — JetBrains / IntelliJ
[ ] GitHub Copilot CLI
[ ] Claude CLI / Claude Code
[ ] Claude Desktop
[ ] OpenAI Codex CLI
[ ] OpenAI Codex Desktop
```

### GitHub Copilot — JetBrains / IntelliJ

MINOS gère l'entrée MCP dans la configuration JetBrains/Copilot détectée en conservant les autres serveurs.

### GitHub Copilot CLI

Le préflight ne se contente pas de `Get-Command`. Il vérifie une capability MCP compatible. Un launcher `copilot` provenant de VS Code est rejeté explicitement.

### Claude CLI / Claude Code

Le préflight vérifie la commande `claude` (PATH ou launcher embarqué connu) et sa capability MCP.

Après configuration :

```powershell
claude mcp get minos
claude mcp list
```

### Claude Desktop

MINOS fusionne `mcpServers.<nom>` dans la configuration Claude Desktop détectée, avec backup/ownership. Relancer complètement Claude Desktop après modification.

La détection couvre l'installation classique (`%APPDATA%\Claude`) et l'installation Microsoft Store/MSIX (`%LOCALAPPDATA%\Packages\Claude_*\LocalCache\Roaming\Claude`).

### OpenAI Codex CLI

Lorsque la capability MCP du CLI est prouvée, MINOS peut utiliser le mode `cli` pour enregistrer l'intégration.

### OpenAI Codex Desktop

Codex Desktop utilise le bloc géré dans :

```text
%USERPROFILE%\.codex\config.toml
```

Une section `mcp_servers.<nom>` non détenue par MINOS n'est jamais écrasée.

Codex CLI et Codex Desktop ciblent la même intégration MINOS nommée : le wizard les détecte séparément mais interdit de cocher les deux simultanément.

## 8 bis. Progression de la configuration

Après la copie des fichiers, la page d'installation affiche une rangée par étape que vos choix déclenchent, sous la barre de copie :

| Rangée | Présente si |
|---|---|
| Paramètres d'exécution MINOS | toujours |
| Image Docker MINOS | mode MCP Docker |
| PostgreSQL géré | mode MCP Docker et PostgreSQL |
| Service Ollama géré | mode MCP Docker et Ollama |
| Modèle Ollama | mode MCP Docker, Ollama et téléchargement du modèle coché |
| Validation du backend MCP | un mode MCP choisi |
| Client … | chaque client IA coché |

Chaque rangée passe d'« en attente » à « en cours », puis à « terminée » (barre verte). Une étape en échec reste **rouge** ; le message d'erreur qui suit en donne la cause, et les étapes suivantes restent « non exécutée ». « réutilisée » signale un runtime Docker de même version redémarré tel quel.

Un pourcentage n'est affiché que pour le téléchargement du modèle Ollama, et seulement si Ollama l'imprime. Les autres étapes, dont la construction de l'image Docker (une dizaine de minutes à la première installation), n'exposent pas d'avancement : leur barre défile tant que l'étape est en cours.

## 9. Ownership et backups

Règles :

- ne jamais écraser une entrée MCP tierce ;
- sauvegarder les fichiers utilisateur avant modification ;
- conserver les autres serveurs/propriétés ;
- enregistrer l'ownership MINOS ;
- préserver une entrée gérée si l'utilisateur l'a modifiée ;
- supprimer sélectivement uniquement ce qui appartient encore à MINOS.

## 10. Résumé avant installation

La page **Résumé de l'installation** est la dernière revue fonctionnelle avant installation.

Elle affiche :

- Standard / Avancée ;
- répertoire programme ;
- data root ;
- backend MCP ;
- nom serveur MCP ;
- stockage ;
- provider sémantique ;
- clients IA sélectionnés ;
- avec MCP Docker : données et instance Docker, et rappel qu'aucun dossier de projet n'est monté d'office ;
- PostgreSQL/pgvector géré par MINOS, si applicable ;
- Ollama Docker géré, si applicable ;
- téléchargement/provisionnement du modèle Ollama lorsque demandé.

Le but est de montrer **ce qui sera réellement installé/configuré** avant le lancement.

## 11. Transactions internes de l'installateur

MINOS a **deux** moteurs transactionnels distincts, chacun protégeant une couche différente. Ne pas les confondre.

### 11.1 Switch de backend MCP (natif ↔ Docker)

Le backend MCP est activé selon :

```text
prepare
→ validate
→ handshake MCP
→ commit backend.properties
→ retire ancien backend
```

Le handshake exige au minimum :

```text
initialize
notifications/initialized
tools/list
```

Un échec conserve ou restaure le backend précédent ; aucun fallback silencieux n'est utilisé.

Journal principal :

```text
%LOCALAPPDATA%\MINOS\data\runtime\backend-switch.log
```

Ce moteur ne touche jamais aux fichiers programme de MINOS (`app\`, `lib\`, `docker\`, `integration\`, `supply-chain\`) — il ne fait que sélectionner/valider quel backend MCP le binaire déjà installé doit utiliser.

### 11.2 Mise à jour du programme ({app})

Le remplacement des fichiers programme eux-mêmes (`%LOCALAPPDATA%\Programs\MINOS\{app,lib,docker,integration,supply-chain}` et les quelques fichiers plats à la racine) est géré par un second moteur, `update-installation.ps1`, invoqué depuis `PrepareToInstall` **avant** que le setup Inno n'écrive la moindre métadonnée :

```text
paquet candidat (zip embarqué dans le setup)
→ validation du paquet (RELEASE-MANIFEST.json)
→ vérification d'ownership du dossier cible
→ staging (.install-staging)
→ journal de transaction durable et auto-checksummé (.install-rollback\transaction.json)
→ arrêt des processus minos.exe concernés
→ activation (déplacement atomique, dossier par dossier)
→ commit (phase='committed')
→ nettoyage
```

En cas d'échec pendant l'activation, le dossier `{app}` est restauré exactement à son état précédent (fichiers **et** anciens fichiers programme devenus obsolètes réapparaissent tels quels) et le setup Inno affiche l'échec sans écrire aucune métadonnée — l'installation précédente reste donc l'installation active.

En cas d'interruption brutale (crash, coupure) pendant l'activation, le prochain lancement de l'installateur détecte le journal `phase='activating'`, le vérifie (checksum SHA-256) et termine soit une restauration, soit poursuit vers le paquet demandé — sans jamais laisser un mélange de fichiers de deux versions. Un journal dont le checksum ne correspond pas à son contenu est traité comme irrécupérable (`MINOS_UPDATE_RECOVERY_REQUIRED`) plutôt que d'être silencieusement accepté.

Le dossier `{app}` doit prouver qu'il appartient à MINOS avant toute mutation d'un dossier non vide — via le marqueur `.minos-installation.json`, via la présence de l'ancien triplet `RELEASE-MANIFEST.json`/`app\minos.exe`/`integration\switch-mcp-backend.ps1` (installations antérieures au marqueur), ou via un journal de transaction récupérable. Un dossier non vide sans aucune de ces preuves est refusé (`MINOS_UPDATE_UNSAFE_INSTALL_ROOT`), de même que toute racine dangereuse (`C:\`, `%USERPROFILE%`, `%LOCALAPPDATA%`, `%TEMP%`, etc.) ou tout point de reparse/jonction détecté n'importe où sur un chemin géré.

`.docker-mcp-managed`, à la racine de `{app}`, n'est ni dans la liste des répertoires remplacés ni jamais touché par ce moteur — il traverse une mise à jour sans modification, comme tout ce qui vit en dehors de `{app}` (§3).

## 12. Vérifier l'installation

Dans un nouveau terminal :

```powershell
minos.cmd --version
minos.cmd doctor
minos.cmd tools list
```

Pour les intégrations :

```powershell
Get-Content "$env:LOCALAPPDATA\MINOS\mcp-clients.log" -Tail 100
```

La preuve MCP réelle reste un handshake `initialize → tools/list` depuis le runtime packagé et, pour l'usage quotidien, un état `Connected` dans le client IA utilisé.

## 13. Upgrade

Télécharger le nouveau setup, vérifier son SHA-256, puis le lancer directement sur l'installation existante — sans désinstallation préalable. Le setup relance automatiquement dans le même dossier (`UsePreviousAppDir`), avec les mêmes choix par défaut que la dernière installation.

L'upgrade préserve :

- `MINOS_HOME` et ce qu'il contient (index, snapshots, logs, état runtime), **sauf** les clés de stockage et de recherche sémantique de `config\minos.properties`, réécrites d'après l'assistant, et le fichier de mot de passe PostgreSQL, réécrit quand l'assistant configure un serveur externe ([détail](configuration.md#le-fichier-configminosproperties)) ;
- backend MCP reconnu (`backend.properties`, jamais touché par le moteur §11.2) ;
- le dernier choix de stockage et de recherche sémantique fait dans l'assistant, présélectionné ; l'URL, l'utilisateur, le mot de passe et le schéma PostgreSQL, comme le modèle Ollama, sont à ressaisir ;
- ownership des intégrations MCP clientes (`%LOCALAPPDATA%\MINOS\mcp-client-integrations.json`) ;
- `.docker-mcp-managed` ;
- données locales ;
- volumes Docker gérés sauf purge explicitement demandée ;
- une base PostgreSQL externe (jamais supprimée, quel que soit le mode).

Tout cela vit en dehors de `{app}` (§3), donc le moteur transactionnel du programme (§11.2) ne le touche structurellement jamais.

L'upgrade supprime en revanche les fichiers programme de l'ancienne version absents de la nouvelle — aucun fichier obsolète ne survit dans `app\`, `lib\`, `docker\`, `integration\` ou `supply-chain\` après une mise à jour réussie.

Le switch backend (§11.1) reste rollback-safe et un runtime Docker compatible peut être réutilisé sans reconstruction inutile.

Quand la nouvelle version change l'image PostgreSQL du runtime Docker, une base existante peut demander une reconstruction de ses index : [Mise à jour d'une installation existante : image PostgreSQL](docker-runtime.md#mise-à-jour-dune-installation-existante--image-postgresql).

En cas d'échec de la mise à jour du programme (§11.2), la version précédente est automatiquement restaurée — aucune action manuelle requise. En cas d'interruption (crash, perte d'alimentation), relancer simplement le setup : la récupération est automatique au prochain lancement.

## 13 bis. Revenir à une version antérieure

Réinstaller l'ancien programme ne suffit pas : la version récente a pu écrire des données que l'ancienne refuse de lire. Le retour sûr repose sur une **sauvegarde prise avant la mise à jour**. MINOS n'en fait aucune lui-même et ne convertit aucune donnée vers un format plus ancien.

### Avant une mise à jour : sauvegarder

1. Fermer les clients MCP, l'IDE et toute commande MINOS en cours. Avec le runtime Docker, arrêter aussi le conteneur de requête par `prod-mcp-release.ps1 -Action Stop`. Cette action n'arrête que lui : le PostgreSQL géré continue de tourner, ce que demande l'étape 3.
2. Copier **en entier** le dossier de données : `%LOCALAPPDATA%\MINOS\data` sous Windows, `~/.minos` sous Linux, ou le dossier que vous avez choisi (`MINOS_HOME`). Avec le runtime Docker, copier **en plus** `%LOCALAPPDATA%\MINOS\docker-data`, ou le dossier de données Docker que vous avez choisi.
   - **Garder la copie hors de `%LOCALAPPDATA%\MINOS`** et hors des dossiers copiés : la purge proposée à la désinstallation (§14) supprime ces dossiers en entier, avec tout ce qu'ils contiennent.
   - La copie contient des extraits du code indexé et peut contenir des secrets : choisir un dossier que votre compte est seul à lire.
3. Avec le stockage PostgreSQL, faire au même moment une sauvegarde de la base avec l'outil de PostgreSQL (`pg_dump`) ou celui de votre serveur. Ne pas écrire le mot de passe dans la commande.
   - **PostgreSQL géré par le runtime Docker** : ses données sont dans le volume Docker `<projet Compose>-postgres-data`, pas dans `docker-data`, et il ne publie aucun port. `pg_dump` se lance donc **dans le conteneur**, par `docker exec` ; [Runtime Docker](docker-runtime.md#mise-à-jour-dune-installation-existante--image-postgresql) montre comment repérer ce conteneur et donne le rôle et la base par défaut.
   - Sous Windows PowerShell 5.1, `>` réécrit la sortie d'un programme et peut rendre la sauvegarde illisible : rediriger depuis l'invite de commandes (`cmd.exe`). Avant la mise à jour, vérifier que le fichier se relit, avec `pg_restore --list` pour une sauvegarde au format `custom` ; si l'outil n'est pas sur le poste, le lancer lui aussi dans le conteneur, par `docker exec -i`, en lui donnant le fichier en entrée. Cette sauvegarde par le conteneur n'a pas été essayée.

### Ce que lit la version visée

| Donnée | Retour à la 1.3.0, depuis une version plus récente | Retour à la 1.2.0 ou à une version plus ancienne, depuis la 1.3.0 ou une version plus récente |
|---|---|---|
| Base PostgreSQL | lit le schéma 5 au plus ; une base migrée au-delà est refusée (`PostgreSQL schema is newer than this MINOS runtime`) : restaurer la sauvegarde | lit le schéma 4 au plus (1 pour la 1.0.1) ; une base ouverte par la 1.3.0 ou une version plus récente est refusée : restaurer la sauvegarde |
| Format des snapshots, stockage local | formats 1 à 3 : lu | formats 1 et 2 seulement ; le format 3, écrit depuis la 1.3.0, est refusé (`unsupported active snapshot pointer version`) : restaurer la copie du dossier de données |
| Index sémantique, stockage local | `index-v3.bin`, écrit après la 1.3.0, n'est pas vu : l'index est annoncé `MISSING` et se reconstruit au prochain `minos index`, si un provider sémantique est configuré | comme pour la 1.3.0, mais il se reconstruit à partir d'un snapshot lisible |
| Table des montages Docker (`project-paths.properties`) | formats 1 et 2 : lue | format 1 seulement ; le format 2 est refusé (`unsupported project path mapping format`) : restaurer la copie du dossier de données |

Sous la 1.2.0, `minos index <projet>`, même avec `--force-full`, ne répare pas un snapshot refusé : la commande lit le snapshot actif avant d'indexer.

**Ce qui est vérifié, ce qui est déduit.** Les formats et les refus du tableau sont lus dans le code des versions publiées, de la 1.0.1 à la 1.3.0. Leurs conséquences en sont **déduites** : aucun retour complet n'a été exécuté, ni la lecture d'un snapshot de format 3 par la 1.2.0. Les autres données du dossier (registre, état d'indexation, observations d'exécution, plan d'équipe) n'ont pas été comparées version par version : c'est pourquoi la copie porte sur le dossier entier.

### Revenir avec la sauvegarde

> **PostgreSQL géré par le runtime Docker : ne pas suivre ces étapes telles quelles.** La désinstallation retire le serveur, mais garde son volume si les données sont conservées. D'après le code, l'ancienne version, installée sous le même nom de projet Compose, retrouverait ce volume, donc la base migrée, et la refuserait. MINOS ne fournit aucune commande pour restaurer cette base, et ce parcours n'a pas été essayé. Le plus sûr est de garder la version récente.

Sous Linux, remplacer le JAR par celui de la version visée tient lieu des étapes 2 et 5 ; vérifier son empreinte SHA-256 avant de le lancer.

1. Fermer les clients MCP, l'IDE et les commandes MINOS ; arrêter le runtime Docker s'il est utilisé.
2. Désinstaller MINOS en répondant **Non / conserver** à la purge des données (§14). Le setup ne compare pas les versions, et l'installation d'une version plus ancienne par-dessus une plus récente n'a pas été essayée.
3. Renommer le dossier de données actuel, sans le supprimer, puis remettre la copie à sa place, sous le même nom. Ne pas fusionner les deux dossiers. Avec le runtime Docker, faire de même pour `docker-data`.
4. Avec PostgreSQL, restaurer la sauvegarde dans une base **vide**. La restaurer par-dessus la base migrée peut y laisser le schéma récent. Ne jamais modifier `schema_version` à la main : le schéma resterait celui de la version récente.
5. Installer la version visée après avoir vérifié son empreinte SHA-256 (§2), avec les mêmes choix de stockage et de dossier de données. Cocher de nouveau les clients IA : la désinstallation a retiré leur configuration MINOS.
6. Lancer `minos.cmd doctor`, puis `minos.cmd index-status <projet>` et une recherche. Avec le runtime Docker, lancer les mêmes commandes par `prod-mcp-release.ps1 -Action Admin`, par exemple `-Action Admin -MinosArguments @('doctor')`. Ne supprimer l'ancien dossier et l'ancienne base qu'après ce contrôle.

Ce qui a été indexé ou enregistré après la sauvegarde n'y est pas : réindexer les projets concernés.

### Revenir sans sauvegarde

- **Vers la 1.3.0, stockage local** : d'après le code, les snapshots restent lisibles et l'index sémantique est à reconstruire. Les autres données n'ont pas été comparées : copier le dossier de données avant d'essayer.
- **Dans les autres cas** : garder les données actuelles de côté, partir d'un dossier de données neuf (et d'une base PostgreSQL vide), réinscrire les projets et les réindexer. Les observations d'exécution importées et les données du mode équipe ne se reconstruisent pas par une indexation. Le PostgreSQL géré par le runtime Docker appelle la même réserve que plus haut : son volume garde la base migrée.

## 14. Désinstallation

Par défaut, l'uninstaller supprime le programme et les intégrations toujours détenues par MINOS mais **conserve les données**.

En désinstallation interactive, MINOS demande explicitement si l'utilisateur souhaite également purger les données :

```text
Supprimer également toutes les données MINOS locales ?

Oui  → purge explicite
Non / conserver → choix par défaut
```

Le bouton par défaut est **Non / conserver**.

Avec le backend MCP Docker, la désinstallation arrête puis retire, dans les deux cas, les conteneurs et les réseaux du projet Compose de l'instance (services PostgreSQL et Ollama compris). Sans purge, les volumes Docker restent : une réinstallation retrouve les données.

La purge complète peut supprimer :

- `%LOCALAPPDATA%\MINOS` ;
- snapshots/index/logs/backups ;
- runtime/data Docker MINOS ;
- volumes Docker de l'instance, dont les volumes PostgreSQL/Ollama gérés par MINOS ;
- images Docker `minos-code-intelligence:*` qu'aucun conteneur n'utilise (celles d'une autre instance encore installée restent).

Elle ne supprime jamais une base PostgreSQL externe.

Le désinstalleur écrit toujours son journal dans le dossier temporaire de l'utilisateur (`%TEMP%`). Un retrait Docker qui échoue (Docker Desktop arrêté, objet refusé par le démon) y est détaillé, ligne `MINOS-DOCKER-REMOVAL` par ligne, et une fenêtre l'annonce : voir [Dépannage](troubleshooting.md#ressources-docker-restées-après-une-désinstallation).

Les smoke/silent uninstall automatisés ne posent pas ce prompt et ne purgent pas les vraies données utilisateur.

## 15. Dernière release publiée

Sa version, sa date et sa note sont en tête de ce guide. Un tag publié n'est jamais déplacé : un défaut se corrige par une release suivante. Les [notes de version](release-notes/) décrivent chaque release.
