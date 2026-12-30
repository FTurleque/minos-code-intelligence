# Runtime Docker autonome MINOS

> **État courant : M29 est terminé et intégré.** Les références S3/S4/S5 ci-dessous sont des checkpoints historiques de qualification, pas l'état produit actuel. Le runtime Docker fait partie du routage `native|docker` décrit par [`STATUS.md`](../project/governance/STATUS.md). Les claims de sécurité et de supply-chain restent capability-honest : MINOS ne revendique pas une reproductibilité bit-à-bit du bootstrap Coursier `scip-java` tant que son graphe transitif n'est pas verrouillé par un lockfile possédé par le dépôt.

M29 sépare volontairement le runtime Docker en plusieurs plans afin que l'administration puisse écrire l'état MINOS sans rendre le serveur MCP mutable. Aucun de ces plans n'indexe : l'indexation par provider se fait sur l'hôte natif.

## Plans d'exécution

| Plan | Service Compose | Durée | État MINOS | Provider tools | Projets | Réseau |
|---|---|---:|---|---|---|---|
| MCP query | `minos-mcp` | persistant | read-only | read-only | read-only | `none` (pile connectée : `minos-runtime`, interne) |
| Administration | `minos-admin` | éphémère | read-write | read-only | read-only | sortie permise ; aucun provider n'y est lancé |
| Bootstrap mapping | `minos-bootstrap` | éphémère | read-write | non requis | non requis | `none` |
| Bootstrap providers | `minos-tools-bootstrap` | éphémère | non requis | initialise le volume géré | non requis | `none` |
| Probe providers | `minos-provider-probe` | éphémère | non requis | read-only | non requis | `none` |

Tous les plans conservent :

```text
container filesystem read-only
cap_drop: ALL
no-new-privileges: true
bounded tmpfs
MINOS_RUNTIME_LOCATION=docker
```

Les bootstraps et le probe provider gardent `network_mode: none`, comme le serveur MCP persistant de la pile de base ; dans la pile connectée, `minos-mcp` rejoint le seul réseau interne `minos-runtime`, sans sortie vers l'extérieur. Le plan admin est éphémère et dispose d'une sortie réseau ; cette exception ne sert jamais à installer implicitement les providers MINOS. **Il ne lance aucun provider** : faute de sandbox OS réalisable dans le conteneur, chaque provider y est rapporté `UNSUPPORTED_BY_BACKEND` et `minos index` y est refusé (`provider runtime is not ready`), de même que `remote index` ; aucun code de projet n'y est compilé ni exécuté. L'indexation par provider se fait sur l'hôte natif ; le plan Docker administre et sert l'index construit (voir [disposition des sandboxes](../developer/remote-worker-sandbox-disposition.md)).

Le plan admin n'obtient jamais le droit de modifier le code source. Il écrit état métier, caches et staging uniquement sous `/var/lib/minos`.

### Le plan de requête lit sans écrire

`minos-mcp` monte `/var/lib/minos` en lecture seule et répond sur ce montage : une requête ne crée, ne durcit ni n'ouvre en écriture aucun fichier, fichiers de verrou compris. Pour rester cohérent avec une commande d'administration lancée en même temps, il prend un verrou **partagé** sur les fichiers de verrou existants (registre des projets, observations runtime), ouverts en lecture ; une écriture de `minos-admin` attend la fin des lectures en cours et réciproquement, dans la limite de dix secondes. La qualification de l'image vérifie ce comportement sur un volume réellement monté en lecture seule (`scripts/ci/qualify-docker-release.sh`).

Limites :

- Le répertoire de données doit avoir été **initialisé par le plan d'administration** : sur un répertoire vide ou incomplet monté en lecture seule, le serveur MCP ne démarre pas, puisqu'il ne peut pas créer l'arborescence. Il en va de même après une mise à niveau qui laisse des fichiers à migrer : lancer une commande `minos-admin` avant la première requête.
- Une entrée de registre encore à l'ancien format (chemin absolu) est lue telle quelle par le plan de requête ; elle est réécrite au format portable par la prochaine commande d'administration qui modifie le registre.
- Hors conteneur, sous **Windows**, un volume en lecture seule n'est pas supporté : à l'ouverture, MINOS réécrit les ACL de son répertoire de données.

## Deux images : requête et administration

`docker/Dockerfile.mcp.release` construit **deux images** par release, une par cible (`docker build --target …`) ; le fichier `.env` du runtime les nomme par deux variables.

| Image | Cible | Variable | Contenu | Services |
|---|---|---|---|---|
| Requête | `query` | `MINOS_QUERY_IMAGE` | JRE 21, `minos.jar`, notices ; **aucun** JDK, compilateur C, Rust, Go, .NET, Node, `pip`/`npm`, ni outil de provider | `minos-mcp` (persistant), `minos-bootstrap`, `minos-data-bootstrap`, `minos-ollama-bootstrap` |
| Administration | `admin` | `MINOS_IMAGE` | l'image provider-complete décrite plus bas | `minos-admin`, `minos-tools-bootstrap`, `minos-provider-probe` |

Règle de classement : un service qui administre le runtime, copie les outils embarqués ou sonde les toolchains utilise l'image d'administration (aucun service Docker n'y lance un provider pour indexer : l'indexation y est refusée faute de bac à sable OS) ; tout autre utilise l'image de requête. Chaque service des fichiers compose porte, au-dessus de sa ligne `image:`, la raison de son classement ; un test de contrat (`M29DockerQueryImageContractTest`) refuse un service non classé ou mal classé, et une cible `query` qui copierait une toolchain ou installerait un paquet.

L'image de requête porte le nom de l'image d'administration suivi de `-query` (`minos-code-intelligence:<tag>` et `minos-code-intelligence:<tag>-query`). Les deux portent l'étiquette `io.minos.image.plane` (`admin` ou `query`) et la même révision. Tailles mesurées le 2026-10-13 (Docker Desktop, `linux/amd64`) : 5,83 Go pour l'image d'administration, 511 Mo pour l'image de requête, que la cible `query` construit en quelques secondes une fois le JRE de base présent.

Le conteneur persistant `minos-mcp` **n'utilise jamais l'image d'administration**. Si le fichier compose du runtime demande l'image de requête alors que `MINOS_QUERY_IMAGE` est absente ou vide du `.env`, `Start`, `Validate` et `Admin` échouent avant tout appel à Docker, avec la commande de réparation ; `Start` et `Validate` refusent aussi une `MINOS_QUERY_IMAGE` qui ne désigne pas une image de requête. `Stop` et `Uninstall` restent possibles.

La qualification de release (`scripts/ci/qualify-docker-release.sh`) construit les deux cibles et prouve le **contenu** de l'image de requête : `gcc`, `cc`, `cargo`, `rustc`, `go`, `dotnet`, `pip3`, `npm`, `node` et `javac` y sont cherchés et doivent être absents (les mêmes commandes doivent être trouvées dans l'image d'administration), puis le serveur MCP de cette image répond à la poignée de main et à une requête de symboles sur un index importé. Elle démarre enfin le service optionnel [`minos-explorer`](#service-optionnel-minos-explorer) sur un index PostgreSQL ; ce service reste non qualifié.

Le lanceur de développement (`docker/scripts/prod-mcp.ps1`) construit une seule image, celle de `docker/Dockerfile.mcp` (JRE et jar) : c'est déjà une image de requête, qu'il déclare sous les deux variables.

### Choisir les outils MCP du conteneur

`minos mcp --tools core` transmet le choix au serveur du conteneur (voir [Publier moins d'outils](mcp.md#publier-moins-doutils)). Les images portent pour cela l'étiquette `io.minos.mcp.tools`, qui donne les choix admis : `all,core`.

Un conteneur créé depuis une image antérieure n'a pas cette étiquette. Son serveur ignorerait le choix et publierait tout le catalogue. MINOS refuse donc `--tools core` avec le code 1 et demande de recréer le conteneur depuis une image à jour. Sans l'option, ou avec `all`, ce conteneur reste utilisable.

## Projets exposés au runtime Docker

Le runtime Docker ne monte **aucune racine des projets**. `/workspace/projects` ne contient qu'un montage en lecture seule par projet que vous avez exposé, le même dans `minos-mcp` et dans `minos-admin`. Un dossier que vous n'avez pas exposé n'est visible d'aucun conteneur, y compris `minos-admin`, qui a une sortie réseau. Sans projet exposé, le serveur MCP démarre et `/workspace/projects` est vide.

**Recherche dans les documents.** Le conteneur ne voit pas la configuration Git de l'hôte. `minos_search_documents` y applique les `.gitignore` et le `.git/info/exclude` du dépôt exposé, mais pas le fichier d'exclusion de votre compte (`core.excludesFile`, `~/.config/git/ignore`) : reporter ces règles dans le `.minosignore` du projet. Un dossier exposé sans l'entrée `.git` de son dépôt est traité comme hors de Git, et la réponse porte `GIT_IGNORE_RULES_NOT_APPLICABLE`. Voir [Serveur MCP](mcp.md#recherche-dans-la-documentation-et-la-configuration).

Les commandes ci-dessous sont celles de `docker\scripts\prod-mcp-release.ps1` du dossier d'installation (Windows PowerShell 5.1 ou PowerShell 7).

### Exposer un projet

```powershell
.\prod-mcp-release.ps1 -Action AddProject -ProjectPath D:\src\mon-projet
.\prod-mcp-release.ps1 -Action AddProject -ProjectPath D:\src\Mon Projet -Name mon-projet
```

L'action contrôle le dossier sur le poste, avant toute écriture : il doit exister, être donné par un chemin absolu, n'être ni une jonction ni un lien symbolique (ni se trouver sous un parent qui en est un), et ne pas être une racine de volume, le profil de l'utilisateur ou l'un de ses parents, ni être, contenir ou se trouver dans `%LOCALAPPDATA%`, `%APPDATA%` ou un dossier de MINOS. Un refus nomme la catégorie, jamais le chemin.

Le montage est nommé `-Name`, ou, à défaut, d'après le nom du dossier (minuscules, tout caractère hors de `a-z`, `0-9`, `.`, `_`, `-` remplacé par `-`). Un nom valide suit `[a-z0-9][a-z0-9._-]{0,62}` et n'est pas déjà pris (sans tenir compte de la casse). L'action ajoute le montage `/workspace/projects/<nom>`, **recrée `minos-mcp`** (les sessions MCP attachées sont interrompues : relancer le client), puis inscrit le projet par `project add /workspace/projects/<nom>`.

Sont refusés aussi : un dossier égal à un dossier déjà exposé, qui le contient ou qui s'y trouve, et un 65e montage (64 au plus).

### Retirer un projet

```powershell
.\prod-mcp-release.ps1 -Action RemoveProject -Name mon-projet
```

Le montage est retiré et `minos-mcp` est recréé. Les projets inscrits sous ce montage **restent inscrits avec leur index** et `project list` les signale `rootAvailable: false`. L'action les nomme ; si leur liste ne peut pas être établie (inscription illisible, ou projets stockés dans PostgreSQL), une ligne le dit et le retrait reste acquis. Exposer de nouveau le même dossier sous le même nom les rend disponibles. Un nom inconnu est refusé sans rien changer.

### Voir les projets exposés

```powershell
.\prod-mcp-release.ps1 -Action Status
.\prod-mcp-release.ps1 -Action Status -ShowHostPaths
```

La liste donne chaque montage par son nom et dit s'il est monté. Les dossiers du poste ne sont affichés qu'avec `-ShowHostPaths`. `installation.json` (`projectMounts`) ne garde que le compte et les noms.

### Table des montages

```text
<données Docker>/runtime/project-paths.properties   table des montages (format 2)
<installation Docker>/runtime/compose-mcp.projects.yaml   fichier Compose généré
```

La table est écrite seulement par le bootstrap Docker. Le fichier Compose des montages en est **régénéré** avant chaque démarrage de `minos-mcp`, chaque commande `minos-admin` et chaque validation : une modification à la main est écrasée. Un dossier exposé qui n'existe plus est omis, avec un avertissement qui nomme le montage, et ses projets répondent `rootAvailable: false` ; le serveur MCP démarre quand même.

Le registre garde `rootRelativePath`, relatif à `/workspace/projects`, jamais le chemin du poste.

### Mise à jour d'une installation qui montait une racine

À la première installation de cette version sur des données Docker qui montaient une racine des projets (format 1 de `project-paths.properties`), chaque projet inscrit reçoit un montage sur **son chemin conteneur actuel** (`/workspace/projects/<chemin relatif>`) : aucune inscription n'est réécrite. Un projet et ses sous-projets inscrits partagent un seul montage, celui du plus court.

Ne sont **pas** montés, avec un avertissement qui nomme le projet :

- un projet inscrit à la racine elle-même (le monter exposerait de nouveau toute la racine) ;
- un projet isolé par un ancien remplacement de racine ;
- un projet dont le dossier est refusé par le contrôle ci-dessus.

Ils restent inscrits avec leur index (`rootAvailable: false`) ; les exposer avec `AddProject` si besoin. Un dossier de l'ancienne racine qui n'était inscrit dans aucun registre **n'est plus visible** des conteneurs : c'est le but du changement.

L'ancienne correspondance est sauvegardée à côté (`project-paths.properties.<horodatage>.format1.bak`). Une inscription illisible arrête la migration avant l'écriture de la correspondance : l'installation échoue, après le remplacement des fichiers du runtime (voir ci-dessous).

**Limite : stockage PostgreSQL.** Une installation dont les projets sont stockés dans PostgreSQL et qui montait encore une racine n'est pas migrée : l'installation échoue. Remède : désinstaller le runtime Docker avec ses données, réinstaller cette version, puis exposer chaque projet par `AddProject`.

Ce que l'échec a changé dépend du moment du refus :

| Cas | Fichiers du runtime (`<installation Docker>/runtime`) | Correspondance des projets |
|---|---|---|
| PostgreSQL, et l'hôte lit les données Docker | inchangés | inchangée |
| PostgreSQL, et seul le conteneur lit les données Docker (hôte Linux où elles appartiennent au compte du conteneur) | déjà remplacés | inchangée |
| Inscription illisible | déjà remplacés | inchangée |

Dans les deux derniers cas, l'installateur Windows remet l'ancien runtime en place quand il met à jour une installation Docker. Une installation lancée directement par `-Action Install` ne le fait pas : si un runtime était déjà installé, ses fichiers sont dans le dossier le plus récent de `<installation Docker>/backups`. Pour y revenir, remplacer le contenu de `<installation Docker>/runtime` par celui de `<installation Docker>/backups/<horodatage>/runtime`.

Une version antérieure de MINOS refuse le format 2 (`unsupported project path mapping format`) sans le modifier.

### Paramètres hérités

`/DOCKERPROJECTSROOT` (installeur), `-ProjectsRoot` (scripts) et la valeur `ProjectsRoot` enregistrée par une installation antérieure ne montent plus rien : ils sont ignorés avec un avertissement dans le journal.

## Image provider-complete

C'est l'image d'**administration** (`MINOS_IMAGE`, cible `admin`). Elle prépare au BUILD :

```text
scip-java            0.13.2
scip-typescript      0.4.0
scip-python          0.6.6
scip-clang           0.4.0
scip-dotnet          0.2.14
scip-go              0.2.7
rust-analyzer-scip   0.3.2989 / 2026-07-27 / 12c3381
Apache Maven         3.9.16
```

Les toolchains nécessaires sont JDK 21, **Apache Maven 3.9.16**, Coursier, Node/npm, Python/pip, .NET SDK 10, Go et Rust/cargo/rustc/rust-analyzer.

L'image d'administration les embarque parce que le service `minos-provider-probe` les sonde (versions de `java`, `javac`, `mvn`, `scip-java`, des indexeurs et des toolchains) et que `tools list` et `tools verify` inventorient les providers. Aucun de ces outils n'indexe dans un conteneur : `index` est refusé dans `minos-admin` avant tout processus fils. Le lanceur `scip-java` de l'image n'est donc lancé que pour afficher sa version ; son graphe transitif reste hors de tout verrou du dépôt, mais ses jars sont comparés à une empreinte SHA-256 à la construction (R-13).

Le bundle provider est initialisé dans le volume Docker nommé :

```text
minos-provider-tools
```

monté sous `/var/lib/minos/tools`, read-only dans les plans métier. L'image produit aussi `provider-inventory.json` et `provider-binary-sha256.txt`. Les versions de .NET, Go, Rust et Node de cet inventaire sont lues sur les binaires installés pendant la construction de l'image.

Le probe `minos-provider-probe` reste le gate explicite offline. La CLI ajoute le gate capability-honest :

```text
minos tools verify --all
```

## Provenance et reproductibilité

La construction provider-complete applique désormais les invariants suivants :

- images de base Docker épinglées par digest OCI ;
- paquets Ubuntu résolus depuis l'archive datée `20261213T000000Z`, et non depuis les miroirs mouvants `archive/security` ;
- Maven 3.9.16 vérifié par le SHA-256 possédé par le dépôt (`MAVEN_ZIP_SHA256` de `docker/Dockerfile.mcp.release`), distinct du checksum du Maven Wrapper du dépôt (`.mvn/wrapper/maven-wrapper.properties`), qui porte sa propre version de Maven ;
- Node vérifié par une empreinte SHA-256 épinglée dans `embedded-tools.json` (la description unique des outils, voir `docs/developer/quality-gates.md`) ;
- launcher Coursier, `scip-clang` et `rust-analyzer` vérifiés par SHA-256 attendu ;
- jars de `scip-java` résolus par Coursier depuis Maven Central, ou depuis sa copie hébergée par Google si Maven Central refuse, et comparés à une empreinte SHA-256 du dépôt avant toute exécution ;
- `scip-typescript` et `scip-python` installés avec les lockfiles npm v3 du dépôt et `npm ci --ignore-scripts` ;
- `scip-dotnet` téléchargé comme `.nupkg` 0.2.14 exact, vérifié par SHA-256, puis installé avec une configuration NuGet contenant `<clear/>` et uniquement la source locale vérifiée ;
- `scip-go` installé à la version exacte via `proxy.golang.org` avec `sum.golang.org`, les bypass `GONOSUMDB`, `GOPRIVATE` et `GONOPROXY` étant vidés ;
- les exécutables finaux sont hashés dans `provider-binary-sha256.txt`.

### Limite Coursier `scip-java`

La coordonnée autoritative reste :

```text
org.scip-code:scip-java:0.13.2
```

Le launcher standalone construit via Coursier retourne actuellement `scip-java version 0.0.0-SNAPSHOT`; cette chaîne n'est pas la provenance de l'artefact. L'inventaire conserve séparément la coordonnée/version attendue et le checksum du binaire réellement exécuté.

La coordonnée et le launcher Coursier sont épinglés, et l'ensemble des jars résolus est comparé à une empreinte SHA-256 du dépôt. Le graphe transitif Maven n'est pas matérialisé par un lockfile repository-owned, et deux constructions du launcher à partir des mêmes jars diffèrent octet par octet. **MINOS ne présente donc pas cette étape comme bit-for-bit reproducible.** Cette limitation est explicitement suivie dans le registre des risques ; elle n'affecte pas la query plane persistante, qui reste offline et n'installe aucun provider à l'exécution.

JNA et le shim `javac` temporaire de scip-java ont besoin d'un emplacement exécutable. Le `/tmp` général reste `noexec`; les plans provider positionnent :

```text
JAVA_TOOL_OPTIONS=-Djava.io.tmpdir=/run/minos-native -Djna.tmpdir=/run/minos-native
```

`/run/minos-native` est un tmpfs `nosuid,nodev,exec`, borné à 16 MiB, exposé uniquement aux plans provider.

### Maven et staging Java

Le projet reste read-only. scip-java travaille dans :

```text
/var/lib/minos/runs/<run-id>/scip-java/workspace
```

Les arbres générés (`target`, `build`, `out`, `node_modules`, etc.) ne sont pas copiés. Le staging Linux exclut les launchers racine :

```text
mvnw
mvnw.cmd
```

`.mvn` reste disponible. L'image contient le Maven 3.9.16 qualifié. Le plan d'administration ne lance aucun provider ([ADR SEC-0074](../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) : les variables `HOME` et `MAVEN_OPTS` que posent les fichiers Compose sur ce conteneur n'atteignent aucun build Maven et ne confinent rien.

Le checkpoint historique `45536e2fc7d32ed67932e2715e458fa26a8239b1` avait précisément exposé `workspace/mvnw` / `error=2, No such file or directory`; ce défaut est corrigé.

## Routage provider → module/build root

Un projet enregistré peut être un monorepo dont la racine globale n'est pas une racine valide pour tous les providers. MINOS distingue désormais :

```text
registeredProjectRoot
projectRoot          = racine réelle d'exécution provider
projectRelativeRoot  = position portable de cette racine dans le projet
```

Exemple de qualification :

```text
fixtures/polyglot/m29-scoped-modules
├── pom.xml                         -> scip-java à la racine
├── src/main/java/...
└── ui
    ├── app/package.json            -> scip-typescript dans ui/app
    ├── app/tsconfig.json
    ├── lib/package.json            -> scip-typescript dans ui/lib
    └── lib/tsconfig.json
```

Il n'existe volontairement aucun `package.json` ni `tsconfig.json` à la racine globale.

Les exécutions scoped d'un même provider sont isolées sous :

```text
/var/lib/minos/runs/<run-id>/<provider>/scopes/module-<sha16>
```

Un chemin SCIP relatif au module comme `src/app.ts` est transformé en chemin projet `ui/app/src/app.ts` avant création du file ID et de l'identité structurelle path-based. Le snapshot projet n'est promu qu'après réussite de tous les scopes et du staging.

## Configuration sémantique persistante

Le workflow Docker persiste la sélection sémantique dans le fichier runtime `.env` et dans `installation.json` **format 5**. La même configuration est injectée dans `minos-admin` et `minos-mcp`, afin qu'un query container recréé relise le même store.

Modes packagés actuellement admis :

```text
disabled
local-hash
```

Exemple d'installation :

```powershell
.\docker\scripts\prod-mcp-release.ps1 `
  -Action Install `
  -Jar '.\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar' `
  -Version '1.4.0-SNAPSHOT' `
  -Commit (git rev-parse HEAD) `
  -SemanticProvider local-hash
```

`local-hash` expose le provider `minos-local-hash`, 384 dimensions. C'est un provider déterministe zéro-réseau destiné à valider le plumbing provider/store/search. **Ce n'est pas un modèle appris et il ne remplace pas la qualification de qualité M23.**

## Deux `MINOS_HOME` : natif et Docker

L'installeur Windows écrit deux dossiers de données distincts :

| Dossier | Lu par | Stockage quand PostgreSQL est géré par Docker |
|---|---|---|
| `%LOCALAPPDATA%\MINOS\data` (natif) | `minos.cmd` et les clients MCP en backend natif | `minos.storage.backend=local`, aucune clé `minos.postgres.*` |
| `%LOCALAPPDATA%\MINOS\docker-data` (Docker) | les conteneurs `minos-mcp` et `minos-admin` | `minos.storage.backend=postgresql`, `minos.postgres.managed=true`, URL `jdbc:postgresql://minos-postgres:5432/…`, mot de passe dans `secrets/postgres.password` |

Le PostgreSQL géré n'est joignable que depuis le runtime Docker : l'hôte `minos-postgres` n'existe que sur le réseau Docker géré par MINOS et aucun port n'est publié sur l'hôte. La commande native travaille donc sur son propre stockage local ; elle ne voit pas les projets ni les index enregistrés dans le runtime Docker, qui s'administre par `minos-admin` (section [Installation / administration](#installation--administration)). Le choix PostgreSQL reste consigné dans `installer-state.json`.

Une configuration native qui désigne un PostgreSQL géré sans URL de connexion (écrite par l'installeur 1.3.0) est refusée au démarrage, hors Docker, par :

```text
error: MINOS bootstrap failed: managed PostgreSQL storage is reachable only from the MINOS Docker runtime (MINOS_RUNTIME_LOCATION=docker) and this launcher has no PostgreSQL connection settings; ...
```

MINOS ne bascule pas de lui-même sur le stockage local. Remède : relancer l'installateur MINOS (il remet le stockage natif à `local` quand le fichier désigne la base gérée), ou remplacer `minos.storage.backend=postgresql` par `minos.storage.backend=local` et retirer `minos.postgres.managed` dans `config\minos.properties` du dossier natif.

`minos doctor` rend son rapport même quand le stockage ne s'ouvre pas : il affiche `storage: UNAVAILABLE` et un code de cause. Un PostgreSQL configuré mais injoignable, un mot de passe refusé ou une base absente ont chacun le leur : [Le stockage ne s'ouvre pas](troubleshooting.md#le-stockage-ne-souvre-pas).

## `minos-ollama` : réservé au runtime Docker

Le nom `minos-ollama` n'existe que sur le réseau Docker géré par MINOS. Le fournisseur d'embeddings ne l'utilise que si l'emplacement d'exécution est Docker : `MINOS_RUNTIME_LOCATION=docker`, posé par les images (`ENV`) et par les services `minos-mcp`, `minos-admin` et `minos-bootstrap` des fichiers `docker/compose-mcp.*.yaml`. Hors Docker, ce nom serait résolu par le DNS du réseau local, LLMNR ou NBT-NS : une autre machine pourrait y répondre et recevoir en clair le code envoyé pour l'embedding.

Le `MINOS_HOME` d'une installation Docker avec Ollama contient `minos.semantic.endpoint=http://minos-ollama:11434/api/embed`, y compris le dossier natif (voir [Deux `MINOS_HOME` : natif et Docker](#deux-minos_home--natif-et-docker)). Si un lanceur **natif** ouvre ce dossier, l'ouverture réussit et les commandes qui n'utilisent pas la recherche sémantique fonctionnent, le stockage natif étant local quand PostgreSQL est géré par Docker. Seule la recherche sémantique est refusée, avant toute résolution de nom, par une erreur qui nomme `minos.semantic.endpoint` et `MINOS_RUNTIME_LOCATION=docker`, et le statut de l'index sémantique porte la limite `OLLAMA_MANAGED_SERVICE_UNREACHABLE_OUTSIDE_DOCKER`. Aucun autre endpoint n'est essayé à la place. La valeur de `MINOS_RUNTIME_LOCATION` est `native` ou `docker` ; toute autre valeur est refusée en la nommant. Elle est lue dans la propriété système `minos.runtime.location` puis la variable d'environnement, jamais dans `minos.properties`.

Un conteneur lancé hors des fichiers compose fournis doit exporter `MINOS_RUNTIME_LOCATION=docker` pour garder la recherche sémantique.

## Vector store

Le store existant est conservé :

```text
/var/lib/minos/semantic-index/<projectId>/index-v3.bin
format v3
float32
exact scan
```

Aucun ANN, HNSW, Lucene ou vector DB externe n'est ajouté par M29. Le signal sémantique reste `HEURISTIC` et ne devient jamais un fait structurel.

Diagnostics :

```text
semantic status <project> [--format <text|json>]
hybrid status <project> [--format <text|json>]
```

`semantic status` reflète `DISABLED`, `NO_ACTIVE_SNAPSHOT`, `MISSING`, `STALE` ou `READY`.

`hybrid status` distingue :

```text
NO_ACTIVE_SNAPSHOT
READY_STRUCTURED_FALLBACK
READY_WITH_SEMANTIC
```

En `READY_WITH_SEMANTIC`, la limitation `SEMANTIC_SIGNAL_IS_HEURISTIC_NOT_STRUCTURAL_FACT` reste explicitement exposée.

## Inspection de PostgreSQL par pgAdmin

Le PostgreSQL géré ne publie aucun port. Pour lire le contenu d'un index sémantique, le runtime peut démarrer pgAdmin, service optionnel (profil Compose `pgadmin`) publié sur `127.0.0.1` seulement et connecté par le rôle `minos_inspect`, limité à la lecture d'une liste fermée de tables. Actions `EnablePgAdmin`, `StopPgAdmin` et `RemovePgAdmin`, droits du rôle et requêtes de diagnostic : [Inspecter PostgreSQL avec pgAdmin](inspecter-postgresql-avec-pgadmin.md).

## Installation / administration

Workflow :

```powershell
$Docker = '.\docker\scripts\prod-mcp-release.ps1'
& $Docker -Action Admin -MinosArguments @('doctor', '--format', 'json')
& $Docker -Action Admin -MinosArguments @('tools', 'verify', '--all', '--format', 'json')
& $Docker -Action AddProject -ProjectPath D:\src\my-project -Name my-project
# `index` est refusé dans ce plan (aucun provider n'y tourne) : indexer sur l'hôte natif.
& $Docker -Action Admin -MinosArguments @('index-status', 'my-project', '--format', 'json')
& $Docker -Action Admin -MinosArguments @('semantic', 'status', 'my-project', '--format', 'json')
& $Docker -Action Admin -MinosArguments @('hybrid', 'status', 'my-project', '--format', 'json')
```

Quand un provider s'exécute (hôte natif), ses sorties Java, TypeScript, C/C++, C#, Go et Rust restent sous le run directory MINOS. Tout provider exigeant une écriture dans `/workspace/projects` doit échouer et être corrigé ; le mount projet ne doit pas être rendu writable.

### Mise à jour d'une installation existante : nom du fichier compose

Les fichiers compose livrés s'appellent `compose-mcp.prod.yaml` et `compose-mcp.connected.yaml` (ils s'appelaient `compose.mcp.prod.yaml` et `compose.mcp.connected.yaml`). La copie active du runtime (`%LOCALAPPDATA%\MINOS\docker\runtime`) est **renommée automatiquement**, contenu intact (profil connecté compris), par la première action qui suit la mise à jour (`Start`, `Status`, `Install`...) : les conteneurs, volumes et le projet Compose (`MINOS_COMPOSE_PROJECT`) ne changent pas, rien n'est recréé du seul fait du renommage. Si l'ancien et le nouveau fichier coexistent, le nouveau est utilisé, l'ancien n'est ni supprimé ni écrasé et un avertissement le signale : le supprimer à la main après vérification. Un `Install` retire l'ancien fichier.

### Mise à jour d'une installation existante : image de requête

Une installation faite par une version antérieure n'a qu'**une** image, qui sert tous ses services. La mise à jour des fichiers du programme ne touche pas au runtime (`%LOCALAPPDATA%\MINOS\docker\runtime`) : c'est l'action `Install`, que l'installateur rejoue après la mise à jour, qui construit l'image de requête (l'image d'administration est réutilisée si elle existe déjà pour cette version), remplace le fichier compose et écrit `MINOS_QUERY_IMAGE` dans le `.env`. Aucune intervention manuelle ; les données (`docker-data`), les projets enregistrés, les volumes et le projet Compose sont conservés.

Entre la mise à jour des fichiers et cet `Install` :

- le runtime laissé par l'ancienne version reste cohérent (son fichier compose ne demande qu'une image) : `Start` fonctionne et avertit que le plan de requête tourne encore sur l'image complète ;
- un runtime à moitié migré (nouveau fichier compose, ancien `.env`) est refusé avant tout appel à Docker, sans rien modifier.

Réparation, dans tous les cas : relancer l'installateur MINOS, ou

```powershell
.\docker\scripts\prod-mcp-release.ps1 -Action Install -Jar <minos.jar> -Version <version>
```

Si la construction d'une des deux images échoue, le runtime installé n'est pas modifié. La qualification de mise à niveau (`scripts/ci/qualify-docker-upgrade.ps1`) rejoue ce passage d'une image à deux et vérifie que le plan de requête mis à niveau tourne sur l'image de requête.

### Mise à jour d'une installation existante : image PostgreSQL

L'image pgvector apporte aussi la bibliothèque C du système (glibc), qui fixe l'ordre de tri du texte. Quand une nouvelle image change de glibc, une base existante s'ouvre et MINOS fonctionne, mais ses index sur du texte restent rangés selon l'ancien ordre : une recherche peut manquer une ligne. PostgreSQL le signale dans son journal à chaque connexion :

```text
WARNING:  database "minos" has a collation version mismatch
```

MINOS ne reconstruit pas ces index lui-même. Le passage de pgvector `0.8.7-pg17` (glibc 2.36) à `1.0.0-pg17` (glibc 2.41) est concerné ; une base créée directement par la nouvelle image ne l'est pas.

`Status` et `Start` (`docker\scripts\prod-mcp-release.ps1`) comparent, dans la base MINOS du PostgreSQL géré, la version de collation et celle de l'extension `vector` à celles de l'image. Un écart affiche un avertissement qui nomme les deux versions et cette section ; des versions égales n'affichent rien. La lecture ne modifie pas la base. Une ligne « versions not checked » dit que la lecture a échoué ou que le conteneur est arrêté, une ligne « version not compared » que PostgreSQL ou l'image ne donne pas de version à comparer ; l'action se termine normalement.

Ce contrôle ne voit pas :

- un serveur PostgreSQL externe, jamais interrogé ;
- les bases `postgres` et `template1`, ni une collation choisie colonne par colonne ;
- l'état réel des index : l'avertissement disparaît dès que la version est enregistrée, index reconstruits ou non ;
- la mise à jour elle-même : l'installateur démarre PostgreSQL sans passer par `Start`. Après une mise à jour, lancer `-Action Status`.

Après le premier démarrage avec la nouvelle image, fermer les clients MCP, puis repérer le conteneur et lire les versions. `minos-mcp-prod` est le nom du projet Compose (`MINOS_COMPOSE_PROJECT` dans le `.env` du runtime) ; `minos` est le nom par défaut du rôle et de la base (`MINOS_POSTGRES_USER`, `MINOS_POSTGRES_DATABASE`).

```powershell
$Postgres = docker ps -q --filter label=io.minos.installation=minos-mcp-prod --filter label=io.minos.runtime-plane=storage
docker exec $Postgres psql -U minos -d minos -c 'SELECT datname, datcollversion, pg_database_collation_actual_version(oid) AS image FROM pg_database WHERE datallowconn'
```

Si `datcollversion` et `image` diffèrent, reconstruire les index, et seulement ensuite enregistrer la nouvelle version :

```powershell
docker exec $Postgres psql -U minos -d minos -c 'REINDEX DATABASE minos'
docker exec $Postgres psql -U minos -d minos -c 'ALTER DATABASE minos REFRESH COLLATION VERSION' -c 'ALTER DATABASE postgres REFRESH COLLATION VERSION' -c 'ALTER DATABASE template1 REFRESH COLLATION VERSION'
```

- `REINDEX` ne modifie pas les données, mais bloque les écritures, et le plus souvent les lectures, de chaque table pendant sa reconstruction. S'il échoue, ne pas lancer `REFRESH COLLATION VERSION` : cette commande fait taire l'avertissement sans rien réparer.
- `postgres` et `template1` ne contiennent aucune donnée de MINOS : enregistrer la version y suffit.

Mettre enfin à niveau l'extension, puis rejouer la requête de lecture : les deux colonnes doivent être égales.

```powershell
docker exec $Postgres psql -U minos -d minos -c 'ALTER EXTENSION vector UPDATE'
```

Une base PostgreSQL externe est exposée au même problème quand son serveur change de système : appliquer les mêmes commandes SQL avec un rôle propriétaire de la base.

## Service optionnel `minos-explorer`

Le fichier `compose-mcp.connected.yaml` déclare un service `minos-explorer`, **arrêté par défaut** (profil
Compose `explorer`), qui sert la page d'[exploration de l'index sémantique](semantic-explorer.md) :

- image de requête, racine en lecture seule, données et outils montés en lecture seule, aucune capacité ;
- plafonds du rôle « requêtes » (`MINOS_MCP_MEM_LIMIT`, `MINOS_MCP_PIDS_LIMIT`, `MINOS_MCP_CPUS`) ;
- port publié sur `127.0.0.1` de l'hôte seulement : `MINOS_EXPLORER_PORT` (défaut `8765`), le même dans le
  conteneur et sur l'hôte ;
- réseaux `minos-runtime` (PostgreSQL, Ollama) et `minos-explorer-ingress`, qui porte la publication du port.

L'adresse à ouvrir, avec le jeton de la session, est écrite dans le journal du conteneur
(`docker compose logs minos-explorer`) : ce journal contient donc le jeton jusqu'à la suppression du conteneur ;
le jeton cesse de valoir dès que le conteneur s'arrête.

Le journal Docker de `minos-explorer` et celui de `minos-pgadmin` sont **bornés** : pilote `json-file`, `max-size: 1m`,
`max-file: 2` (deux fichiers d'un mégaoctet au plus). Les requêtes refusées sont de plus résumées par au plus une ligne
par raison et par minute. Conséquence : la ligne de l'adresse à jeton peut sortir du journal quand il tourne ; pour en
obtenir une nouvelle, redémarrez le service (`docker compose restart minos-explorer`). Le pilote `json-file` reste la
configuration de `docker compose logs` ; un autre pilote du démon n'est pas borné par ce fichier.

Dans le conteneur, la surface écoute sur l'interface du conteneur et non sur sa boucle locale, parce qu'un port
publié n'atteint pas cette dernière. Ce comportement n'est activé que par la variable interne
`MINOS_EXPLORER_CONTAINER_LISTEN`, posée par le Compose et refusée hors d'un conteneur ; le jeton, le contrôle de
`Host` et celui d'`Origin` sont inchangés.

Limites connues, à lire avant usage :

- **Service non qualifié sur une installation réelle.** Relevé sur Docker Desktop (Windows) avec un
  `MINOS_HOME` vide : démarrage, port publié sur `127.0.0.1`, `401` sans jeton, `403` pour un hôte ou une
  origine étrangers, connexion refusée par une adresse non locale de l'hôte. Non relevé : données réelles,
  PostgreSQL géré, hôte Linux. Aucune action des scripts d'installation ne démarre ce service.
- **Un outil de qualification existe.** `scripts/ci/qualify-docker-explorer.sh` démarre ce service avec le
  PostgreSQL géré et un index `local-hash` d'un petit projet, lit la page et l'API, puis contrôle l'emplacement de
  l'index et la configuration que Docker applique (port, montages, droits, journal). Le service reste **non
  qualifié** : il ne le sera qu'après une exécution réussie sous Linux et une décision du propriétaire. Cet outil ne
  juge ni la pertinence des résultats, ni Ollama, ni la sortie réseau du conteneur.
- **Sortie réseau non coupée.** `minos-explorer-ingress` n'est pas un réseau interne : contrairement à
  `minos-mcp`, ce conteneur a une route sortante (constaté : une connexion sortante aboutit, y compris sans
  masquerading d'adresse sur Docker Desktop).
- **Autres conteneurs.** Un conteneur des mêmes réseaux peut joindre le port ; il lui faut le jeton pour l'API.
- **Source actuelle.** Les projets ne sont pas montés dans ce service : le détail d'un document affiche
  « source introuvable » ; le contenu indexé reste affiché.
- Le runtime hors ligne (`compose-mcp.prod.yaml`) n'a pas ce service.

## Limites de ressources

Chaque service des deux fichiers compose a un plafond **mémoire** et **PID**, défini une fois par rôle (blocs `x-limits-<rôle>` en tête de `docker/compose-mcp.prod.yaml` et `docker/compose-mcp.connected.yaml`, identiques dans les deux) et surchargeable depuis le `.env` du runtime. `memswap_limit` égale `mem_limit` : aucun swap. Les variables, leurs défauts et leurs unités sont aussi listés dans [`docker/.env.example`](../../docker/.env.example). Une ligne `MINOS_<RÔLE>_…` ajoutée au `.env` survit à une mise à jour (l'installation régénère le `.env` et reporte ces lignes). Docker applique ces clés hors Swarm : vérifié par `docker inspect` et par les fichiers cgroup du conteneur (`memory.max`, `memory.swap.max`, `pids.max`).

| Rôle | Services | Mémoire (octets, `<n>k`, `<n>m` ou `<n>g`) | PID (processus **et** threads) | CPU (nombre de CPU) |
|---|---|---|---|---|
| requêtes | `minos-mcp` | `MINOS_MCP_MEM_LIMIT` = `3g` | `MINOS_MCP_PIDS_LIMIT` = `1024` | `MINOS_MCP_CPUS` = `0` |
| administration | `minos-admin` | `MINOS_ADMIN_MEM_LIMIT` = `2g` | `MINOS_ADMIN_PIDS_LIMIT` = `256` | `MINOS_ADMIN_CPUS` = `0` |
| tâches ponctuelles | `minos-bootstrap`, `minos-data-bootstrap`, `minos-tools-bootstrap`, `minos-provider-probe`, `minos-ollama-bootstrap` | `MINOS_JOB_MEM_LIMIT` = `512m` | `MINOS_JOB_PIDS_LIMIT` = `128` | `MINOS_JOB_CPUS` = `0` |
| PostgreSQL géré | `minos-postgres` | `MINOS_POSTGRES_MEM_LIMIT` = `1g` | `MINOS_POSTGRES_PIDS_LIMIT` = `128` | `MINOS_POSTGRES_CPUS` = `0` |
| Ollama géré | `minos-ollama` | `MINOS_OLLAMA_MEM_LIMIT` = `2g` | `MINOS_OLLAMA_PIDS_LIMIT` = `256` | `MINOS_OLLAMA_CPUS` = `0` |
| pgAdmin (optionnel) | `minos-pgadmin` | `MINOS_PGADMIN_MEM_LIMIT` = `1g` | `MINOS_PGADMIN_PIDS_LIMIT` = `256` | `MINOS_PGADMIN_CPUS` = `0` |

**Aucun plafond CPU par défaut** (`0` = pas de plafond, la forme que Docker et Compose acceptent : une valeur vide fait échouer l'interpolation). Un plafond dur par défaut au-dessus du nombre de CPU de l'hôte fait refuser la création du conteneur par le démon (`range of CPUs is from 0.01 to N`) : un Docker Desktop ou une VM à 2 CPU ne démarrerait plus, avec une erreur du démon sans lien apparent avec MINOS. Un plafond de 1 CPU démarre partout, mais ralentirait le démarrage des JVM ; il reste donc au choix de l'opérateur (`MINOS_<RÔLE>_CPUS=2` dans le `.env`), qui connaît son hôte. La protection par défaut est la mémoire et les PID.

Les PID comptent les **threads** : une JVM MCP en pèse environ 30. Chaque client MCP (IDE, agent) lance sa propre JVM dans `minos-mcp` : la mémoire et les PID croissent avec le nombre de clients simultanés (environ 90 Mio et 30 PID chacun, mesuré). **Le nombre de threads d'une JVM dépend du nombre de CPU qu'elle voit** : sans plafond CPU (le défaut), chaque JVM voit tous les CPU de l'hôte et crée davantage de threads de ramasse-miettes et de compilation ; avec `MINOS_MCP_CPUS=4` le pic des 9 clients passe d'environ 280-313 à 218-240 PID. Un projet très volumineux, ou davantage de clients, se règle dans le `.env` (par exemple `MINOS_MCP_MEM_LIMIT=6g`). Le tas suit le plafond mémoire du conteneur (`UseContainerSupport`) ; aucun `-Xmx` n'est posé. Les JVM de l'image d'administration gardent le défaut de la JVM, 25 % du plafond (vérifié : 128 Mio sous 512m, 512 Mio sous 2g). L'image de requête pose `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=35`, et le service `minos-mcp` le repose avec `MINOS_MCP_HEAP_PERCENT` (défaut `35`, pourcentage du plafond mémoire) : sous 3 Gio, chaque JVM MCP a un tas d'environ 1 076 Mio (vérifié sur l'image de requête). La note `Picked up JAVA_TOOL_OPTIONS` de la JVM va sur la sortie d'erreur, jamais sur la sortie standard réservée au protocole. Les tâches ponctuelles lancées sur l'image de requête (`minos-bootstrap`, `minos-data-bootstrap`, `minos-ollama-bootstrap`) héritent de ces 35 %, soit environ 179 Mio sous 512 Mio ; `minos-tools-bootstrap` et la sonde providers (image d'administration) gardent 128 Mio. `MINOS_MCP_HEAP_PERCENT` n'est pas une variable de plafond : la mise à jour d'une installation ne la reporte pas dans le `.env` régénéré, elle se repose après la mise à jour.

Le serveur MCP garde en cache la vue de requête du snapshot actif : elle retient environ 1,05 à 1,5 fois la taille du snapshot (mesuré : 129,6 Mo de tas pour un snapshot de 114 Mo, 374,7 Mo pour un de 356 Mo, 1,47 fois sur un corpus synthétique riche en relations), le cache l'estime à 1,25 fois cette taille pour un snapshot de format V3 (2 fois pour un format plus ancien), ou à la somme de ses éléments si elle est plus grande. Les vues en cache et les chargements en cours d'une JVM partagent un **budget de mémoire des vues** de 50 % de son tas ; le plafond effectif du cache vaut le plus petit de 512 Mio et de ce budget. Un chargement réserve le poids estimé de sa vue avant de lire le snapshot : sous 3 Gio (budget d'environ 537 Mio), la vue V3 la plus lourde persistable (500 Mio estimés) est admise. Cette marge suppose peu de relations : l'index des arêtes entrantes (96 octets par relation) s'ajoute au poids. Pour une vue V3 de 400 Mio persistés sans symbole ni occurrence, le calcul donne 131 061 relations au plus sous le plafond du cache (512 Mio) et 410 681 au plus sous le budget ; ces seuils sont calculés, non mesurés, et baissent dès que la somme des éléments domine. Entre les deux, la vue est retenue seule par la JVM, comptée dans le budget, et vide les autres vues en cache ; au-delà du budget, elle est refusée ; un second gros chargement simultané vide d'abord les vues en cache, puis attend au plus 30 s la fin du premier et échoue alors par `insufficient memory to load this snapshot now: …` au lieu d'épuiser le tas ; une vue plus lourde que tout le budget est refusée aussitôt par `insufficient memory to load this snapshot: …`, message qui donne le poids estimé, le budget et le tas, et nomme le réglage à relever. La fraction se règle par la variable `MINOS_VIEW_HEAP_PERCENT` (entier de 10 à 80 ; une autre valeur fait échouer chaque chargement) ; le compose ne la transmet pas au conteneur. Le budget vaut **par JVM** : plusieurs clients MCP qui chargent chacun un gros snapshot additionnent leurs tas sous le plafond du conteneur ; à 35 %, deux JVM au tas plein tiennent sous 3 Gio. Pour un projet plus gros ou davantage de clients, relever `MINOS_MCP_MEM_LIMIT` (par exemple `6g`).

Avec le stockage PostgreSQL (installation connectée), chaque JVM copie la charge utile entière d'un snapshot dans une zone de travail en mémoire (`tmpfs` `postgresql-snapshot-scratch` de `minos-mcp` et de `minos-explorer`) avant de la décoder. Sa taille se règle par `MINOS_MCP_SCRATCH_SIZE` (défaut `384m`, même unité que `MINOS_MCP_MEM_LIMIT`), reportée par une mise à jour comme les plafonds ; elle est dimensionnée pour 2 JVM simultanées : sous le budget par défaut, une JVM n'admet pas de charge utile PostgreSQL au-delà d'environ 173 Mio (la réservation compte 310 % de la charge utile pendant son rapatriement), soit 347 Mio pour deux, et deux tas pleins plus la zone tiennent sous 3 Gio (calculé, non mesuré). `minos-explorer` n'a qu'une JVM mais garde la même taille. Le `tmpfs` compte dans la mémoire du conteneur : en relevant `MINOS_MCP_MEM_LIMIT` ou `MINOS_MCP_HEAP_PERCENT` pour de plus gros snapshots, relever aussi `MINOS_MCP_SCRATCH_SIZE`. Une zone trop petite pour une charge utile fait échouer la lecture par `insufficient scratch space to load this snapshot: …`, qui donne la taille de la charge utile et l'espace disponible, au lieu d'une erreur de système de fichiers.

Les caches applicatifs de chaque JVM (corpus de la recherche hybride, graphes de programme, index sémantique local, carte 2D) sont plafonnés par une part de son tas, 13 % au total. Sous le tas par défaut, le corpus d'un gros dépôt n'est pas gardé (pour un dépôt de la taille de MINOS, chaque requête hybride reconstruit son corpus en 10 à 12 s) et une carte 2D de plus d'environ 65 000 points est refusée (état `ECHOUEE`, raison `PROJECTION_TOO_LARGE`) ; relever `MINOS_MCP_MEM_LIMIT` relève ces plafonds. Une recherche sur un index sémantique local plus lourd que son cache le relit en entier à chaque requête. `minos_search_documents` partage la part du corpus hybride : avec le réglage par défaut, les documents d'un gros dépôt n'y tiennent pas et sont relus à chaque recherche, et ceux d'un dépôt plus petit peuvent en chasser le corpus hybride. Relever `MINOS_MCP_MEM_LIMIT` corrige les deux.

### Mesures et marges

Mesurées le 2026-10-02 (Ollama : le 2026-12-23, version 0.40.24) sur un hôte à 16 CPU, Docker Desktop (cgroup v2 : `memory.peak`, `pids.peak`). La mémoire de pic inclut le cache de pages et le tas paresseux de la JVM, que le noyau et le ramasse-miettes réduisent sous plafond : un pic « sans plafond » est un majorant, le **plancher** (le plus petit plafond pour lequel la charge réussit) est la vraie mesure. Méthode, rejouable : un conteneur configuré comme le service (`docker run --read-only --cap-drop ALL --security-opt no-new-privileges`, uid 10001, mêmes variables d'environnement et tmpfs que le compose, avec `--memory M --memory-swap M --pids-limit P`), la commande mesurée, puis lecture de `/sys/fs/cgroup/memory.peak`, `pids.peak`, `memory.events` (`oom_kill`) et `pids.events` (`max` = créations refusées) avant l'arrêt du conteneur.

| Rôle | Charge | Sans plafond (majorant) | Plancher mesuré | Plafond retenu | Marge |
|---|---|---|---|---|---|
| requêtes | 9 clients MCP simultanés en stdio (`initialize`, `tools/list`, `minos_index_status`, `minos_search_code`), hôte à 16 CPU, sans plafond CPU | 961 Mio, 292 PID | PID : sur mes 10 runs à 300, 350, 400, 500 et 1024, 9 clients sur 9 sans création refusée, pic 280-289 ; sur un second banc indépendant, 300 donne 5 clients sur 9 (28 créations refusées), 400, 500 et 1024 donnent 9/9 avec un pic de 308-313 ; plus bas, des créations de threads sont refusées (≈ 930 à 256) et des clients échouent (200 : 8 sur 9 ; 150 : 5 sur 9 à 0 sur 9 selon le banc). **Plancher à retenir : environ 320-400 PID**, le chiffre exact variant d'un run à l'autre. Mémoire : 1 Gio réussit (571 Mio) ; 512 Mio : un client tué | 3 Gio / 1024 PID (aux plafonds : 789 Mio, 283 PID, 9/9) | mémoire ×3,8 sur 789 Mio ; PID ×3,3 sur le pic le plus haut observé (313), ×2,6 sur le plancher de 400 |
| administration | la charge la plus lourde que le plan sache produire : `git-activity` (dépôt de 1 667 commits : 333 Mio, 39 PID ; dépôt de 636 Mo de `.git` : 187 Mio, 40 PID), `project add` (237 Mio, 39 PID), `index --dry-run` (113 à 269 Mio, 37 à 41 PID), `tools verify --all` (209 à 212 Mio, 43 PID), sonde providers (81 Mio, 25 PID) | **333 Mio, 43 PID** | `git-activity` : 128 Mio réussit ; `index --dry-run` : 64 Mio / 32 PID réussit, 24 PID échoue (`OutOfMemoryError: unable to create native thread`) | 2 Gio / 256 PID (aux plafonds : 120 Mio, 34 PID) | mémoire ×6 sur le pire cas mesuré ; PID ×6 sur 43 et ×8 sur le plancher de 32 |
| tâches ponctuelles | sonde providers (commande exacte du compose, `network none`), les quatre amorçages sous plafond via `docker compose run` | 81 Mio, 25 PID | 128 Mio / 32 PID | 512 Mio / 128 PID | ×6 mémoire, ×5 PID |
| PostgreSQL | 30 000 vecteurs de 768 dimensions (121 Mo), 8 recherches exactes simultanées ; puis construction d'un index HNSW (voir ci-dessous) | 448 Mio, 29 PID ; HNSW : 602 Mio | non cherché | 1 Gio / 128 PID | ×1,7 sur la construction HNSW, ×2,3 sur les recherches |
| Ollama | modèle par défaut `nomic-embed-text` : pull, chargement, 4 embeddings simultanés, sonde de santé du compose (`ollama list` toutes les 5 s) | 755 Mio pull compris, 518 Mio modèle déjà présent, 57 PID | 600 Mio réussit (2 runs sur 2) ; 512 Mio : conteneur tué 1 fois sur 3 ; 300 Mio échoue (voir Dépannage) | 2 Gio / 256 PID | mémoire ×2,7 sur le pic, ×3,4 sur le plancher ; PID ×4,5 |

**Le plafond d'administration de 2 Gio est un plafond généreux, non dérivé du pire cas.** Le pire cas mesuré est de 333 Mio sans plafond (et le plancher est inférieur à 128 Mio) ; 2 Gio laisse de la place pour ce qui n'a pas pu être mesuré : une indexation sémantique ou hybride par `minos-admin` (aucun instantané d'index n'est construisible dans le conteneur, puisqu'il ne lance aucun provider), un `import-scip` volumineux (l'import d'un fichier de 2,4 Mo, et `project add` sur toute l'arborescence de travail, ont échoué en `AccessDeniedException` avant de mesurer quoi que ce soit), un très gros projet. Il n'y a pas d'indexation réelle à mesurer dans Docker : le plan admin ne lance aucun provider (voir [disposition des sandboxes](../developer/remote-worker-sandbox-disposition.md)) ; la planification (`index --dry-run`) en tient lieu.

**Ollama, 2 Gio : dimensionné pour le modèle d'embedding par défaut** (`nomic-embed-text`, 274 Mo). Le modèle est configurable (`MINOS_SEMANTIC_MODEL`) : un modèle plus gros demande un plafond plus haut (`MINOS_OLLAMA_MEM_LIMIT`).

**PostgreSQL, 1 Gio, et pgvector.** Réglages effectifs de l'image pgvector épinglée dans le compose (`SHOW`, conteneur réel, aucun réglage posé par MINOS) : `shared_buffers` = 160 Mo, `work_mem` = 4 Mo, `maintenance_work_mem` = 64 Mo, `max_connections` = 100, `max_parallel_maintenance_workers` = 2. Ils tiennent largement sous 1 Gio. MINOS ne crée pas d'index ANN (le classement pgvector est exact) ; une construction HNSW réelle sur 30 000 vecteurs de 768 dimensions, **sous le plafond de 1 Gio**, a donc été mesurée à titre de précaution : 92 Mo d'index, 9 s, pic 602 Mio sans OOM avec `maintenance_work_mem` = 64 Mo (pgvector signale qu'il manque de mémoire et termine sur disque) ; 839 Mio avec 512 Mo et 876 Mio avec 1 Go (toujours sans OOM, le cache de pages étant récupérable). Un index plus gros ou un `maintenance_work_mem` plus haut se règlent dans `MINOS_POSTGRES_MEM_LIMIT`.

**pgAdmin, 1 Gio / 256 PID.** Relevé le 2026-11-13 sur Docker Desktop (`docker stats`, pgAdmin 9.19.0 démarré, aucune session ouverte) : 235 Mio et 5 processus, soit une marge de ×4 en mémoire. La charge d'une session de requêtes n'a pas été mesurée : le plafond est une précaution, à relever par `MINOS_PGADMIN_MEM_LIMIT` si pgAdmin est tué.

## Dépannage des plafonds

Quand un plafond est atteint, Docker ne le dit pas de lui-même : le conteneur est tué (code de sortie 137), ou un processus du conteneur l'est, ou une création de processus échoue. `docker\scripts\prod-mcp-release.ps1 -Action Status` interroge l'état réel des conteneurs du projet et nomme la variable à relever et le plafond en vigueur ; `-Action Admin` fait de même quand la commande échoue. Ces messages disent **ce que le conteneur rapporte**, pas pourquoi (ils n'affirment jamais qu'un modèle ou un projet est « trop gros »).

| Ce que vous voyez | Ce que cela indique | Variable à relever (dans le `.env` du runtime) |
|---|---|---|
| un service sort avec le code 137, ou `docker inspect --format '{{.State.OOMKilled}}' <conteneur>` donne `true` | le noyau a tué un processus pour avoir atteint le plafond mémoire | `MINOS_<RÔLE>_MEM_LIMIT` |
| `OutOfMemoryError: unable to create native thread`, `Resource temporarily unavailable`, ou `cat /sys/fs/cgroup/pids.events` (dans le conteneur) affiche `max` > 0 | des créations de processus ou de threads ont été refusées par le plafond de PID (une JVM qui échoue ainsi affiche une `OutOfMemoryError` trompeuse : ce n'est pas la mémoire) | `MINOS_<RÔLE>_PIDS_LIMIT` |
| `semantic` échoue avec `local Ollama embedding request failed with HTTP 500` et `docker logs <conteneur ollama>` contient `llama-server process has terminated: signal: killed` | le processus de chargement du modèle a été tué, alors que le conteneur Ollama reste `healthy` ; `OOMKilled` est alors `true` si c'est le plafond mémoire | `MINOS_OLLAMA_MEM_LIMIT` |
| un outil MCP répond `error: insufficient memory to load this snapshot…` | la vue de requête du snapshot ne tient pas dans le budget de mémoire des vues de la JVM MCP (variante `… now:` : d'autres chargements occupaient le budget pendant 30 s) | `MINOS_MCP_MEM_LIMIT`, ou `MINOS_MCP_HEAP_PERCENT` |
| un outil MCP répond `error: insufficient scratch space to load this snapshot…` | la zone de travail PostgreSQL ne contient pas la charge utile du snapshot (plusieurs gros chargements simultanés, ou une charge utile admise par un tas relevé) | `MINOS_MCP_SCRATCH_SIZE` |
| Docker refuse de créer un conteneur : `range of CPUs is from 0.01 to N` | un `MINOS_<RÔLE>_CPUS` supérieur au nombre de CPU de l'hôte | `MINOS_<RÔLE>_CPUS` |

`<RÔLE>` vaut `MCP`, `ADMIN`, `JOB`, `POSTGRES` ou `OLLAMA` (table ci-dessus). Après modification du `.env`, recréer le service (`docker compose up -d --force-recreate <service>`).

Testé avec un plafond volontairement trop bas (Ollama 0.40.24, sonde de santé du compose, sans politique de redémarrage) : sous 200 et 300 Mio, le conteneur est tué avant de répondre à une requête d'embedding (code 137, `OOMKilled=true`). Sous 475 et 512 Mio, les premières requêtes réussissent, puis le conteneur peut être tué : un premier essai réussi ne prouve donc pas que le plafond suffit. Sous 600 Mio, toutes les requêtes réussissent. Dans le runtime, `restart: unless-stopped` relance le conteneur tué : des redémarrages répétés d'Ollama désignent d'abord ce plafond.

## Ollama sans privilèges

`minos-ollama` s'exécute sous l'uid `10002`, sans capacité, avec `no-new-privileges` et un système de fichiers racine en lecture seule ; son `HOME` est `/home/ollama` et le volume de modèles est monté sur `/home/ollama/.ollama` (même disposition que l'ancien `/root/.ollama` : les modèles déjà téléchargés sont retrouvés tels quels).

Les volumes de modèles créés par les versions précédentes appartiennent à `root`. Le service ponctuel `minos-ollama-bootstrap` (image MINOS, `user: 0:0`, capacités `CHOWN` et `FOWNER` seulement, aucun réseau) remet le volume à l'uid `10002` avant le démarrage d'Ollama ; il ne touche rien quand la propriété est déjà correcte. Aucune action n'est requise sur un volume existant : le prochain `up` le migre. Retour arrière vers une version antérieure (Ollama en `root`, sans capacité `DAC_OVERRIDE`) : remettre d'abord la propriété du volume à `root` (`docker run --rm --user 0:0 -v <volume>:/v --entrypoint chown <image-minos> -R 0:0 /v`), sans quoi la clé privée de l'instance (mode `0600`, propriétaire `10002`) n'est plus lisible.

Prouvé en local avec l'image épinglée dans le compose : volume neuf (téléchargement de `nomic-embed-text` par `docker exec ollama pull`, chargement, requête d'embedding de 768 valeurs) ; volume préexistant créé en `root` (migration, `ollama list`, embedding sans nouveau téléchargement) ; second démarrage sans rien changer. Sans l'amorçage, le même conteneur échoue sur un volume appartenant à `root` : `Error: remove /home/ollama/.ollama/models/manifests: permission denied`.

## Qualification et historique M29

L'état produit courant est celui de [`STATUS.md`](../project/governance/STATUS.md) : **M29 terminé et intégré**. Les lignes suivantes sont conservées uniquement comme checkpoints historiques de la montée en qualification :

```text
3df1b40ca0daf50779596f6e955d966ed5eb4973
M29-S3 DOCKER ADMINISTRATION QUALIFICATION SUCCESS
M29-S4 PROVIDER-COMPLETE DOCKER IMAGE QUALIFICATION SUCCESS
```

À ce checkpoint historique, S5 n'était pas encore PASS et `run-s5.ps1` devait encore prouver provider scopes `ui/app` + `ui/lib`, structured READY, `index-v2.bin`, semantic READY, hybrid `READY_WITH_SEMANTIC`, second index `NONE/NO_CHANGES`, forced FULL, recreate query et worktree inchangé.

Cette phrase historique **ne décrit plus le HEAD courant** et ne doit pas être utilisée pour conclure que M29 ou la parité native/Docker sont encore en attente. Les nouveaux changements doivent être qualifiés sur leur propre exact HEAD par les gates actuels avant intégration.
