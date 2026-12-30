# Configurer MINOS

Cette page donne tous les réglages de MINOS : leur nom, leur effet, leur défaut et l'endroit où MINOS les lit.
Sans aucun réglage, MINOS fonctionne avec un stockage local et sans recherche sémantique.

| Je veux régler... | Section |
|---|---|
| le dossier de données | [Dossier de données](#dossier-de-données) |
| le stockage, local ou PostgreSQL | [Stockage](#stockage) |
| la recherche par le sens | [Recherche sémantique](#recherche-sémantique) |
| la mémoire des lectures | [Mémoire](#mémoire) |
| l'indexation Java | [Indexation Java](#indexation-java) |
| le téléchargement des outils, le bac à sable Linux | [Outils et bac à sable](#outils-et-bac-à-sable) |
| le journal de diagnostic | [Journal de diagnostic](#journal-de-diagnostic) |
| le mode équipe | [Mode équipe](#mode-équipe) |
| l'accès à un dépôt Git distant privé | [Dépôts distants](#dépôts-distants) |

## Où écrire un réglage

Un réglage peut avoir deux noms : une **propriété JVM** (`minos.storage.backend`) et une **variable d'environnement** (`MINOS_STORAGE_BACKEND`). MINOS cherche dans cet ordre et garde la première valeur trouvée :

1. la propriété JVM, passée par `-D` quand MINOS est lancé par la commande `java` ;
2. la variable d'environnement ;
3. le fichier `config/minos.properties` du dossier de données, où la clé est le nom de la propriété ;
4. le défaut.

Le fichier n'est **pas** lu pour tous les réglages. La colonne « Fichier » de chaque tableau le dit.

```mermaid
flowchart TD
  D(["Lecture d'un réglage"]) --> P{"Propriété JVM non vide ?"}
  P -->|"oui"| R(["Valeur retenue"])
  P -->|"non"| E{"Variable d'environnement non vide ?"}
  E -->|"oui"| R
  E -->|"non"| L{"Colonne « Fichier » : oui ?"}
  L -->|"non"| F(["Défaut"])
  L -->|"oui"| M{"Clé présente et non vide dans le fichier ?"}
  M -->|"oui"| R
  M -->|"non"| F
```

Une valeur vide compte comme absente. Seule exception : le [budget de mémoire](#mémoire), où une valeur vide est refusée.

Une valeur non admise fait échouer le démarrage, sauf quand le tableau ou le texte qui le suit dit autre chose. Un jeton refusé ne fait échouer que la commande qui s'en sert.

### Le fichier `config/minos.properties`

Le fichier est facultatif. Il vaut pour tous les programmes qui ouvrent ce dossier de données : la commande `minos`, le serveur MCP et l'API Java. Exemple, avec un serveur et un compte fictifs :

```properties
# Stockage dans un PostgreSQL externe
minos.storage.backend=postgresql
minos.postgres.url=jdbc:postgresql://base.exemple.invalid:5432/minos?sslmode=verify-full
minos.postgres.user=compte_minos
minos.postgres.passwordFile=secrets/postgres.password

# Recherche sémantique avec un modèle servi sur le poste
minos.semantic.provider=ollama
minos.semantic.model=nom-du-modele
minos.semantic.dimensions=768
```

- Le fichier est en UTF-8, de 256 Kio au plus, avec 512 clés au plus.
- Il doit être un vrai fichier. MINOS refuse de démarrer sur un lien ou un dossier de ce nom.
- `\` est un caractère d'échappement : écrire un chemin Windows avec `/` ou `\\`.
- Une clé inconnue, ou un réglage que le fichier ne porte pas, est ignorée **sans message**.

Sous Windows, chaque passage de l'installateur, mise à jour comprise, réécrit dans ce fichier les seules clés de stockage et de recherche sémantique qu'il gère. Les autres lignes, commentaires compris, sont conservées ; `minos.postgres.password` suit les clés de stockage et disparaît quand le stockage est réécrit. Le stockage ne change que si vous le choisissez à la page « Stockage » de l'installation avancée ; en mode Standard ou silencieux, il reste celui du fichier (`local` sur une première installation). La recherche sémantique, elle, suit toujours l'assistant. Un fichier qui n'est pas en UTF-8 ou dépasse 256 Kio est refusé sans être modifié.

Pour contrôler le résultat, lancer `minos doctor` : il dit si le stockage s'ouvre et ce qui manque aux indexeurs.

### Une variable d'environnement

Elle ne vaut que pour le programme lancé avec elle. Un client MCP démarre MINOS avec son propre environnement : y ajouter la variable dans la configuration du client, ou utiliser le fichier.

```powershell
$env:MINOS_STORAGE_BACKEND = 'local'   # PowerShell, pour la session en cours
```

```bash
export MINOS_STORAGE_BACKEND=local     # Linux, pour la session en cours
```

## Dossier de données

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.home`<br>`MINOS_HOME` | Choisit le dossier où MINOS range ses index, ses outils et sa configuration. | `.minos` dans le dossier personnel ; `%LOCALAPPDATA%\MINOS\data` avec le lanceur de l'installation Windows | un dossier réservé à MINOS, pas le dossier personnel lui-même | non : le fichier est dans ce dossier |

## Stockage

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.storage.backend`<br>`MINOS_STORAGE_BACKEND` | Choisit où MINOS enregistre les index. | `local` | `local`, `postgresql` | oui |

MINOS ne passe jamais seul de PostgreSQL au stockage local : si la base ne s'ouvre pas, la commande échoue.

### PostgreSQL

Ces réglages servent quand le stockage vaut `postgresql`. L'URL, l'utilisateur et le mot de passe sont alors obligatoires.

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.postgres.url`<br>`MINOS_POSTGRES_URL` | Désigne le serveur et la base. | aucun | `jdbc:postgresql://<hôte>[:<port>]/<base>`, avec `sslmode` pour seul paramètre possible | oui |
| `minos.postgres.user`<br>`MINOS_POSTGRES_USER` | Donne le compte de connexion. | aucun | un compte du serveur | oui |
| `minos.postgres.passwordFile`<br>`MINOS_POSTGRES_PASSWORD_FILE` | Désigne le fichier qui contient le mot de passe. | aucun | un fichier non vide, en UTF-8, de 64 Kio au plus | oui |
| `minos.postgres.password`<br>`MINOS_POSTGRES_PASSWORD` | Donne le mot de passe directement. Prime sur le fichier désigné. | aucun | texte ; préférer le réglage précédent | oui, à éviter |
| `minos.postgres.schema`<br>`MINOS_POSTGRES_SCHEMA` | Choisit le schéma où MINOS crée ses tables. | `minos` | lettres sans accent, chiffres et `_`, sans chiffre au début, 63 caractères au plus | oui |
| `minos.postgres.managed`<br>`MINOS_POSTGRES_MANAGED` | Dit que la base est celle que MINOS gère dans Docker. Posé par l'installation : ne pas le régler à la main. | `false` | `true`, `false` | oui |

**Chiffrement.** Un serveur externe exige `sslmode=verify-full` dans l'URL. Seul un serveur du même poste en est dispensé : `localhost`, `127.x.x.x` ou `[::1]`.

**Certificat.** Avec `verify-full`, MINOS a besoin du certificat racine de l'autorité qui a signé celui du serveur, au format PEM. Le placer dans `%APPDATA%\postgresql\root.crt` sous Windows, ou `~/.postgresql/root.crt` sous Linux, pour le compte qui lance MINOS. Sans ce fichier, la connexion échoue. Son emplacement ne se règle pas : `sslrootcert` dans l'URL est refusé.

**URL.** Elle ne contient ni compte ni mot de passe. Tout autre paramètre que `sslmode`, écrit exactement ainsi, est refusé.

**Fichier de mot de passe.** Un chemin relatif part du dossier de données et doit y rester, liens compris. Un chemin absolu peut désigner un fichier monté par un gestionnaire de secrets, même par un lien. Les espaces et les retours à la ligne autour du mot de passe sont retirés.

**Base.** Si le schéma n'existe pas, le compte doit avoir le droit `CREATE` sur la base. Un administrateur peut créer à l'avance le schéma et l'extension `vector` : le compte n'a alors pas besoin de ce droit, mais des droits `USAGE` et `CREATE` sur le schéma. Le plus simple est qu'il en soit propriétaire. Sans le droit `USAGE`, MINOS refuse d'ouvrir la base et ne crée aucune table ailleurs.

**Refus.** Un fichier de mot de passe désigné mais inutilisable donne `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`, même avec le stockage local. L'absence de tout mot de passe donne `POSTGRES_CREDENTIAL_MISSING`. Dans les deux cas, MINOS ne tente aucune connexion. Tous les codes et leurs remèdes : [Le stockage ne s'ouvre pas](troubleshooting.md#le-stockage-ne-souvre-pas).

## Recherche sémantique

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.semantic.provider`<br>`MINOS_SEMANTIC_PROVIDER` | Choisit ce qui calcule les vecteurs du code. | `disabled` | `disabled` ; `local-hash`, sans modèle, pour essayer ; `ollama` (ou `local-ollama`) | oui |
| `minos.semantic.model`<br>`MINOS_SEMANTIC_MODEL` | Nomme le modèle à utiliser. MINOS ne le télécharge pas. | aucun, obligatoire avec `ollama` | un modèle déjà présent dans Ollama | oui |
| `minos.semantic.dimensions`<br>`MINOS_SEMANTIC_DIMENSIONS` | Donne la taille des vecteurs du modèle. | aucun, obligatoire avec `ollama` | entier de 32 à 16384, celui du modèle | oui |
| `minos.semantic.endpoint`<br>`MINOS_SEMANTIC_ENDPOINT` | Donne l'adresse d'Ollama. | `http://127.0.0.1:11434/api/embed` | URL `http` ou `https` du même poste, avec un chemin ; `minos-ollama` dans le runtime Docker seulement, sinon seule la recherche sémantique est refusée | oui |
| `minos.semantic.timeoutSeconds`<br>`MINOS_SEMANTIC_TIMEOUT_SECONDS` | Limite l'attente d'une réponse d'Ollama, en secondes. | `30` | entier de 1 à 300 | oui |

Les quatre derniers réglages ne sont lus qu'avec `ollama`. Changer de fournisseur, de modèle ou de dimensions demande de refaire l'index sémantique. Mode d'emploi : [Recherche sémantique / hybride](cli.md#recherche-sémantique--hybride).

## Mémoire

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.storage.viewHeapPercent`<br>`MINOS_VIEW_HEAP_PERCENT` | Fixe la part de la mémoire Java que les index chargés peuvent occuper, en pour cent. | `50` | entier de 10 à 80 | non |

Une valeur vide, ou hors de ces bornes, fait échouer chaque chargement : MINOS ne reprend pas le défaut. Le runtime Docker ne reçoit pas ce réglage : sa mémoire se règle autrement, voir [Limites de ressources](docker-runtime.md#limites-de-ressources).

## Indexation Java

Ces deux réglages servent sous Linux, ou dans la distribution WSL2 qui indexe pour Windows.

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.scip.java.project-jdk`<br>`MINOS_SCIP_JAVA_PROJECT_JDK` | Désigne le JDK qui compile le projet analysé. | le JDK de `JAVA_HOME` | chemin absolu d'un JDK qui contient `bin/javac` | oui |
| `minos.scip.java.maven-repository`<br>`MINOS_SCIP_JAVA_MAVEN_REPOSITORY` | Désigne le dépôt Maven où le build hors ligne prend ses dépendances. | aucun, obligatoire pour un projet Maven | chemin absolu d'un dépôt Maven dédié, sans lien symbolique | oui |

Une valeur non admise n'empêche pas MINOS de démarrer : seule l'indexation Java est refusée, avec la cause.

Conditions complètes : [JDK et Maven de `scip-java`](troubleshooting.md#linux--jdk-et-maven-de-scip-java-dans-le-bac-à-sable) et [dépôt Maven désigné](troubleshooting.md#linux--dépôt-maven-désigné-build-hors-ligne).

## Outils et bac à sable

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.tools.offline`<br>`MINOS_TOOLS_OFFLINE` | Interdit à MINOS de télécharger les artefacts épinglés ; npm, Coursier et `go install` ne le lisent pas. | téléchargement permis | `1`, `true`, `yes` ou `on` pour interdire ; toute autre valeur laisse le défaut | non |
| `minos.embedded.tools`<br>`MINOS_EMBEDDED_TOOLS_DIR` | Remplace le dossier des outils livrés avec MINOS. Sert à l'image Docker et aux essais. | le dossier `tools` de l'installation | un dossier `tools` complet fourni par MINOS, que seul un compte de confiance peut modifier. Dossier absent ou lien : aucun outil livré n'est utilisé. Dossier sans manifeste valide : les outils livrés sont refusés | non |
| `MINOS_SANDBOX_CGROUP_ROOT` (variable seule) | Linux : désigne le groupe de contrôle délégué où MINOS limite les indexeurs. | le groupe du processus MINOS | un dossier sous `/sys/fs/cgroup`, délégué au compte MINOS ; sinon MINOS essaie le défaut | non |

Préparer un poste Linux : [prérequis du bac à sable](remote-indexing.md#prérequis-opérateur--sandbox-linux-indexation-locale-gérée).

## Journal de diagnostic

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.diagnostic.log`<br>`MINOS_DIAGNOSTIC_LOG` | Garde la cause complète d'une erreur interne dans un fichier privé. | éteint | `enabled`, en minuscules ; toute autre valeur laisse le journal éteint | non |

Lire le journal et ses limites : [Diagnostiquer un échec interne](diagnostic-d-un-echec-interne.md).

## Mode équipe

| Propriété / variable | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `minos.hosted.mode`<br>`MINOS_HOSTED_MODE` | Active les espaces partagés. | `disabled` | `enabled`, `disabled` | oui |
| `MINOS_TEAM_KEY_<ID>` (variable seule) | Donne une clé maîtresse. `<ID>` est l'identifiant de la clé en majuscules, où tout caractère autre qu'une lettre ou un chiffre devient `_`. | aucun, obligatoire pour chaque clé utilisée | 32 octets écrits en base64 | non |
| `MINOS_TEAM_TOKEN` (variable seule) | Donne le jeton du membre aux commandes `minos team` et aux outils MCP d'équipe. | aucun | le jeton rendu par MINOS | non |

Mode d'emploi : [Team / Hosted Mode](team-hosted-mode.md).

## Dépôts distants

Ces variables portent un jeton d'accès. MINOS ne lit que celle que la commande nomme par `--credential-env`.

| Variable seule | Effet | Défaut | Valeurs admises | Fichier |
|---|---|---|---|---|
| `MINOS_REMOTE_TOKEN` ou `MINOS_REMOTE_TOKEN_<SUFFIXE>` | Donne le jeton d'un dépôt privé, GitHub ou GitLab. | aucun | un jeton en lecture seule | non |
| `MINOS_GITHUB_TOKEN` | Donne le jeton d'un dépôt de github.com seulement. | aucun | un jeton en lecture seule | non |
| `MINOS_GITLAB_TOKEN` | Donne le jeton d'un dépôt de gitlab.com seulement. | aucun | un jeton en lecture seule | non |

Mode d'emploi, et noms usuels aussi admis : [Indexer une révision distante](remote-indexing.md#dépôt-privé).

## Protéger les secrets

- Pour PostgreSQL, préférer le fichier de mot de passe. Une variable reste visible de tout programme lancé avec elle, et `config/minos.properties` se copie facilement.
- Réserver le fichier de secret au compte qui lance MINOS.
- Les clés d'équipe et les jetons n'existent qu'en variable : les faire poser par un gestionnaire de secrets, jamais sur une ligne de commande.
- MINOS ne transmet aux indexeurs aucune variable dont le nom commence par `MINOS_`.

## Ce que cette page ne couvre pas

- Le fichier `.env` et les limites des conteneurs : [Runtime Docker](docker-runtime.md). Ce runtime a son propre dossier de données, donc son propre `config/minos.properties` : [Deux `MINOS_HOME`](docker-runtime.md#deux-minos_home--natif-et-docker).
- Un conteneur lancé sans les fichiers Compose de MINOS : ce qu'il doit déclarer est dans [Runtime Docker](docker-runtime.md#minos-ollama--réservé-au-runtime-docker).
- Le choix du serveur MCP, natif ou Docker, enregistré dans `runtime/backend.properties` : [Mode MCP](production-installation.md#5-mode-mcp).
- Les réglages de l'IDE : [Plugin IntelliJ](intellij-plugin.md).
- Les choix de l'installateur Windows : [Installation PROD Windows](production-installation.md).
