# Multi-dépôts et intelligence Git

M12 ajoute deux capacités distinctes :

1. des workspaces regroupant plusieurs projets MINOS ;
2. des faits Git locaux lus en Java pur avec JGit.

Ces capacités restent séparées des métriques d’architecture : une zone très modifiée n’est pas automatiquement un module important.

## Vue UML

```mermaid
classDiagram
    class LocalProjectRegistry
    class WorkspaceIntelligenceService {
      +createWorkspace(name)
      +assignProject(project, workspace)
      +analyze(workspace, maxRelationships)
    }
    class GitIntelligenceService {
      +inspect(projectRoot)
      +analyze(projectRoot, since, limits)
    }
    class FileSymbolSnapshotStore
    class MinosMultiRepositoryApi

    WorkspaceIntelligenceService --> LocalProjectRegistry
    WorkspaceIntelligenceService --> FileSymbolSnapshotStore
    GitIntelligenceService --> LocalProjectRegistry : via project root
    MinosMultiRepositoryApi --> WorkspaceIntelligenceService
    MinosMultiRepositoryApi --> GitIntelligenceService
```

## Workspaces

Un workspace associe plusieurs projets enregistrés. Il ne fusionne pas leurs snapshots : chaque projet conserve son propre snapshot actif.

L’analyse workspace construit une **vue dérivée** des relations inter-dépôts.

## Résolution cross-repository

La résolution est volontairement stricte.

Pour une relation non résolue du projet A, MINOS utilise :

```text
relationship.origin.providerId
relationship.unresolvedTarget
```

et cherche dans les symboles locaux des autres projets du même workspace une référence :

```text
symbol.providerReference.providerId
symbol.providerReference.externalId
```

La promotion n’a lieu que si la correspondance est exacte et unique.

```mermaid
sequenceDiagram
    participant W as WorkspaceIntelligenceService
    participant A as Snapshot projet A
    participant B as Snapshot projet B
    participant C as Snapshot projet C

    W->>A: relations non résolues
    A-->>W: (providerId, unresolvedTarget)
    W->>B: index ProviderReference locaux
    W->>C: index ProviderReference locaux
    alt exactement 1 correspondance
        W-->>W: CrossRepositoryRelationship confidence=1.0
    else aucune
        W-->>W: unresolvedTargetCount++
    else plusieurs
        W-->>W: ambiguousTargetCount++
    end
```

### Ce qui n’est pas utilisé comme preuve

MINOS ne résout pas automatiquement une relation cross-repository avec :

- le simple `name` ;
- le `qualifiedName` seul ;
- une ressemblance de chemin ;
- la fréquence Git ;
- une heuristique de proximité.

`resolutionBasis` vaut `EXACT_PROVIDER_REFERENCE` pour les relations promues.

## GitIntelligenceService

M12 utilise Eclipse JGit ; le cœur n’a pas besoin d’exécuter `git.exe` pour analyser le dépôt.

Informations de repository :

```text
repositoryId
workTree
originRemote (adresse réseau reconnue, sans identifiants ; sinon null et ORIGIN_REMOTE_NOT_DISCLOSED)
branch
headCommit
detachedHead
shallow
clean
limitations
```

### Adresse du remote rendue

La configuration d'un dépôt analysé n'est pas de confiance : `NetworkRemote` ne rend que ce qu'une grammaire fermée reconnaît, et tait le reste en entier, sans le réparer.

```text
url     = schéma "://" [identifiants "@"] hôte [":" port] "/" chemin ["?" requête] ["#" fragment]
scp     = [utilisateur "@"] hôte ":" chemin
schéma  = https | http | ssh | git
hôte    = étiquettes de lettres et chiffres ASCII et de "-", séparées par "." ; "_" aussi pour la forme SCP
chemin  = lettres et chiffres ASCII, "-", ".", "_", "~", "+", "/", et l'échappement d'une espace ou de l'un d'eux sauf "/"
```

- Identifiants, utilisateur, requête et fragment sont lus puis retirés, comme les barres finales du chemin et le suffixe `.git`. Un `@` ailleurs que devant l'hôte fait taire l'adresse.
- **Échappements.** Un échappement du chemin ne code qu'une espace (`%20`) ou un caractère déjà admis sans échappement, sauf `/`. Tout autre, `%25` et les caractères non ASCII compris, fait taire l'adresse.
- **Hôte d'une forme SCP.** Il a deux caractères au moins et n'est pas dans la liste fermée de noms `NetworkRemote.NOT_AN_SCP_HOST` (`https`, `ssh`, `git`, `file`, `smb`, `ext`…). Un alias SSH qui porte un de ces noms est donc tu, et c'est voulu : `git@git:org/repo.git` donne `null`. Un nom hors de la liste est lu comme un hôte.
- **Boucle locale.** En `ssh`, en `git` et en forme SCP, un hôte qui désigne la machine est tu, car le chemin qui le suit est un chemin de cette machine : `localhost`, `*.localhost`, `127.0.0.0/8`, `0.0.0.0`, et tout hôte écrit seulement en nombres décimaux ou hexadécimaux (`0x…`) sans être une IPv4 à quatre octets décimaux sans zéro de tête. En `http` et `https`, l'adresse d'une forge locale reste rendue (`http://localhost:3000/org/repo`).
- **Longueur.** Une valeur de plus de 2 048 caractères est tue (`NetworkRemote.MAX_LENGTH`).
- **Limites.** Le nom propre de la machine, ou un nom que sa configuration ramène à elle, n'a pas de forme reconnaissable : il est rendu. Les identifiants sont retirés en position d'identifiants ; un secret écrit dans un segment ordinaire du chemin est indiscernable d'un nom.
- Une valeur tue donne `null` et `ORIGIN_REMOTE_NOT_DISCLOSED` ; elle n'est écrite ni dans la sortie ni dans un journal.
- `repositoryId` se calcule à part (`GitIntelligenceService.sanitizeRemote`) : la grammaire ne le change pas. C'est une empreinte SHA-256 de l'adresse : elle en dépend, valeur tue comprise.
- L'analyse est un parcours linéaire, sans expression régulière.

### Dépôt trouvé : remontée, propriétaire, format, filtres

Un dépôt Git analysé n'est pas de confiance (cf. `.claude/rules/securite.md`, point 5).

- **Remontée.** Depuis la racine du projet, JGit remonte jusqu'au premier `.git` (monorepo, worktree, sous-module), et s’arrête là : une entrée `.git` non reconnue est refusée, jamais remplacée par un dépôt parent. `GIT_DIR`, `GIT_WORK_TREE` et `GIT_CEILING_DIRECTORIES` restent ignorés. Si la racine du dépôt n'est pas celle du projet, la limitation `REPOSITORY_ABOVE_PROJECT_ROOT` le dit.
- **Propriétaire.** Le propriétaire du répertoire Git trouvé (chemin résolu, et répertoire commun d'un worktree lié) doit être celui que le système attribue aux fichiers créés par le processus MINOS (comparé à un fichier-sonde créé dans le répertoire privé de MINOS (`minos.home`, `MINOS_HOME`, sinon `~/.minos`), jamais dans le dépôt ni dans le répertoire temporaire partagé, et non à `user.name`). Si ce fichier ne peut pas être créé, et seulement alors, `ProcessAccount` demande le compte au système sans rien écrire ni lancer : propriétaire de `/proc/self` sous Linux, utilisateur du jeton sous Windows ; cette réponse n'est pas mémorisée. Un jeton Windows élevé est refusé : ses fichiers reviennent d'ordinaire au groupe Administrateurs, que Java ne sait pas lire sans écrire. Sinon l'appel échoue avant toute lecture de l'index, avec un message actionnable ; un propriétaire illisible échoue aussi (fail-closed), par un message distinct. Limite : sous Windows, un dépôt créé par un compte élevé puis analysé par un processus non élevé (ou l'inverse) est refusé, comme le fait git (« dubious ownership »). Aucun contournement n'est proposé.
- **Format d'objets.** JGit ne lit que des identifiants SHA-1 : il ouvre un dépôt SHA-256 et rend des identifiants tronqués, sans erreur. L'ouverture lit donc `extensions.objectformat` juste après le contrôle du propriétaire, avant toute référence et tout objet, dans la seule configuration du dépôt (celle du répertoire commun pour un worktree lié, fichiers inclus compris). Aucune valeur : SHA-1. Toute valeur autre que `sha1` est refusée par `UnsupportedObjectFormatException` (`com.minos.domain.git`), quelle que soit `core.repositoryformatversion` et même si une autre ligne déclare `sha1`. Une clé écrite sur la ligne de l'en-tête `[extensions]`, que Git accepte et que JGit ne lit pas, est refusée comme un format inconnu, même pour `sha1` : la placer sur sa propre ligne. Git ignore un fichier inclus pour cette clé ; MINOS en tient compte et refuse. Le message nomme SHA-256 ou un format inconnu ; il ne reprend jamais la valeur lue. Un dépôt SHA-256 sans commit est refusé aussi. `JGitSha256SentinelTest` échouera le jour où JGit lira ce format : son message dit quoi faire. L'indexation n'ouvre pas le dépôt Git : elle n'est pas concernée.
- **Filtres.** Aucune commande déclarée par le dépôt ne s'exécute : les pilotes `filter.*` de sa configuration (celle du répertoire commun pour un worktree lié, fichiers inclus compris) sont redirigés en mémoire vers un filtre intégré transparent ; `.git/config` n'est jamais modifié. Les filtres de la configuration de l'utilisateur et du système restent appliqués. Un dépôt qui déclare lui-même un filtre (`git lfs install --local`) porte `REPOSITORY_FILTERS_NOT_APPLIED` : `clean` est alors calculé sur le contenu brut et peut être `false` à tort.

## Historique borné

Bornes de la **requête publique** (`ActivityQuery`) — elles décrivent la forme du résultat demandé :

```text
max commits  10000
max files    10000
zone depth   8
```

Un historique dépassant les bornes est signalé comme tronqué plutôt que présenté comme exhaustif.

### Frontière de ressources de l'analyse

`maxFiles` borne ce qui est **retourné**, pas ce que produire la réponse **coûte**. Les deux sont distincts et le rester est délibéré : détourner `maxFiles` en budget de travail changerait le sens d'un paramètre publié. `GitIntelligenceService.ActivityBudget` borne donc explicitement le travail pendant la marche d'historique :

```text
maxDiffEntriesPerCommit   2000
maxTrackedFiles          20000
maxTrackedZones           5000
maxRetainedChangedPaths  50000
maxDiffWalkCost        1000000
maxTotalDiffWalkCost  50000000
```

Un nombre d'éléments ne borne pas la mémoire, puisque l'auteur du dépôt choisit la longueur des textes. `RetainedActivity` borne donc aussi chaque texte, en caractères, au moment de le garder :

| Texte | Borne | Au-delà | Limitation |
|---|---|---|---|
| sujet de commit (`maxSubjectChars`) | 1 024 | coupé au dernier espacement situé dans la borne ou juste après elle ; vide sans espacement | `COMMIT_TEXT_TRUNCATED` |
| nom d'auteur rendu (`maxAuthorNameChars`) | 256 | coupé, jamais au milieu d'une paire de substitution | `COMMIT_TEXT_TRUNCATED` |
| e-mail rendu sur demande (`maxAuthorEmailChars`) | 256 | remplacé par `[masked]` | `COMMIT_TEXT_TRUNCATED` |
| identité qui sert au décompte des auteurs (`maxAuthorIdentityChars`) | 4 096 | non comptée ; jamais coupée ni remplacée par une empreinte (DATA-0019) | `FILE_TRACKING_TRUNCATED` |
| chemin (`maxPathChars`) | 4 096 | ni rendu ni suivi | `PATHS_TRUNCATED` |

Deux totaux séparés bornent l'ensemble : 16 Mi caractères pour les textes de commit (`maxRetainedCommitTextChars`), 32 Mi pour les chemins, zones et auteurs suivis (`maxRetainedTrackingChars`). Chaque entrée gardée compte pour sa longueur plus 64 caractères de coût fixe. Au premier texte refusé, le total est tenu pour atteint :

- textes de commit : les commits suivants gardent leur identifiant, leur date et leurs chemins, avec un sujet et un nom vides (`COMMIT_TEXT_TRUNCATED`) ;
- suivi : plus aucun chemin, fichier, zone ni auteur n'est ajouté (`PATHS_TRUNCATED`, `FILE_TRACKING_TRUNCATED`, `ZONE_TRACKING_TRUNCATED`), et ce qui est déjà suivi continue d'être compté.

`DiffWalkBounds` écarte un chemin nettement trop long pendant la lecture de l'arbre, avant d'en faire un texte.

Seul le commit en cours de traitement a son message en mémoire : il est lu à son tour, puis libéré, et le parcours ne garde ni celui des parents ni celui des commits lus d'avance. Les bornes portent sur ce que MINOS garde.

Un commit dont l'auteur ou le committer est illisible n'empêche pas de lire les autres. Il est rendu sans nom, et son auteur n'est pas compté ; sans date lisible, il prend celle d'après laquelle Git l'ordonne, l'origine des temps à défaut, et peut donc être écarté comme trop ancien. Dans tous les cas, `limitations` contient `COMMIT_IDENTITY_UNREADABLE`.

La taille du diff d'un commit est **mesurée avant matérialisation** : un `TreeWalk` garde les premiers chemins et s'arrête une entrée au-delà de `maxDiffEntriesPerCommit`, un chemin écarté comptant comme les autres. Le coût de ce parcours a sa propre borne, `maxDiffWalkCost` : ce qu'un parcours rend ne dit pas ce qu'il coûte. Chaque entrée vue compte pour 1, qu'elle soit gardée ou non, plus 1 par tranche de 32 octets de son chemin, et chaque répertoire modifié, à lire dans la base d'objets, pour 50. La valeur par défaut laisse 500 unités à chacune des 2 000 entrées du plus grand diff. Un commit dans les deux budgets passe ensuite par `DiffFormatter.scan`, ce qui conserve la détection de renommage — et donc les chemins restitués — à l'identique pour tout commit normal ; un commit au-delà est rendu avec les premiers chemins de cette marche (`DIFF_SCAN_TRUNCATED`).

Trois autres limites sont fixées dans le code, et donnent la même réponse pour un commit :

- **Arbres ouverts ensemble** (`OpenTrees`) : 16 Mio pour un répertoire, ceux qui le contiennent et leurs équivalents dans le parent. Leur taille est lue avant leur contenu.
- **Arbres lus** : 256 Mio par commit. Pour toute l'analyse, 16 Gio ; au-delà l'historique s'arrête comme pour `maxTotalDiffWalkCost`.
- **Renommages** (`RenameSearch`) : 2 Gio d'octets lus par commit et 8 Gio par analyse, une comparaison de deux fichiers comptant pour 512 octets. Au-delà de 400 fichiers ajoutés ou supprimés, seuls les fichiers de même contenu sont appariés. `diff.renameLimit` et `diff.renames` ne sont pas lus.

`maxTotalDiffWalkCost` borne la somme de ces coûts pour l'analyse, avec 1 par tranche de 32 octets de chaque message lu, commits hors période compris. Au-delà, l'historique s'arrête : les commits déjà lus sont rendus avec leurs chemins, celui en cours ne l'est pas, et `limitations` contient `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`. C'est un travail compté, pas une durée.

Toute limite atteinte est restituée dans `limitations` plutôt que de façonner silencieusement la réponse :

```text
DIFF_SCAN_TRUNCATED
PATHS_TRUNCATED
FILE_TRACKING_TRUNCATED
ZONE_TRACKING_TRUNCATED
COMMIT_TEXT_TRUNCATED
COMMIT_IDENTITY_UNREADABLE
```

La troncature reste déterministe (ordre d'arbre, puis tri), et les valeurs par défaut sont très au-dessus de tout commit d'ingénierie réaliste : un dépôt normal est analysé en entier. Une limitation ne cite ni texte, ni chemin, ni auteur.

### Limites de la configuration et du dossier de travail

Avant que JGit n'ouvre le dépôt, `DeclaredConfiguration` lit sa configuration dans des limites fixes : 1 Mio en tout, chaque inclusion comptant à chaque lecture, 64 inclusions, 8 192 octets par ligne et 256 pilotes de filtre. Une inclusion doit mener à un fichier local ordinaire. Un dépôt hors de ces limites est refusé, avec un message sans chemin.

`RepositoryPlaces` cherche le dépôt en remontant et juge chaque chemin que celui-ci désigne avant que JGit ne le suive : `gitdir`, `commondir`, `core.worktree`, objets empruntés (`objects/info/alternates`, 64 au plus, à chaque niveau). Le fichier qui désigne un chemin fait 64 Kio au plus ; `packed-refs` 32 Mio, `shallow` 8 Mio. Le chemin doit mener à un endroit local, liens compris ; un chemin qui remonte (`..`) depuis un répertoire absent est refusé. Sous Linux, un projet que l'utilisateur a placé sous `/dev/shm` est lu ; le reste de `/dev`, `/proc` et `/sys` reste refusé. Un projet placé sur un partage Windows peut désigner un chemin du même serveur et du même partage. Les worktrees liés, les sous-modules et `git clone --shared` ou `--reference` local sont lus normalement.

`HEAD` et les références qu'elle suit (cinq au plus) sont jugées une à une : nom valide sous `refs/`, fichier ordinaire. `HEAD` contient un identifiant ou une référence ; la branche nommée peut ne pas encore exister. Les autres références ne sont pas lues par nom. `ObjectFiles` juge les fichiers de chaque répertoire d'objets : ordinaires, 1 000 000 au plus dont 10 000 dans `pack`, 1 Gio d'index en tout, 256 octets par nom de pack dans l'index commun, et un index n'annonce pas plus que ce que son fichier contient. Un index dont la structure est fausse rend le dépôt inutilisable. Un très grand dépôt demande un tas Java à sa mesure.

Le format de références `reftable` est refusé : JGit 7.8 rend la branche du dépôt principal pour un worktree lié.

`clean` vient de `WorkTreeState`, qui rend le même résultat que l'état calculé par JGit sans garder les différences. Il lit l'index (128 Mio, 500 000 entrées), les répertoires, les règles d'exclusion, les attributs et le contenu des fichiers à comparer dans des limites fixes. La limite de contenu, 8 Gio, compte chaque fichier et l'objet enregistré : elle permet de relire environ 4 Gio de fichiers. Un fichier de règles que la configuration du dépôt place hors du dossier de travail n'est pas lu ; celui de l'utilisateur l'est. `core.attributesFile` relatif est lu depuis le dossier de travail ; une valeur du dépôt qui commence par `~` ou `%(` donne un état non établi, comme un `.gitignore` qui est un lien ou qui n'est pas en UTF-8. Un fichier que Windows range à part (déduplication) ne se distingue pas d'un fichier spécial : s'il faut le relire, l'état est non établi ; dans le répertoire Git, il fait refuser le dépôt. Quand la réponse ne peut pas être établie, `clean` vaut `false` et `limitations` contient `WORK_TREE_STATUS_NOT_ESTABLISHED`. `validateCheckout` refuse alors un dépôt distant.

Ces limites sont des quantités de travail, pas des durées.

## Activité par fichier

La vue fichier expose notamment :

```text
path
commitCount
uniqueAuthorCount
lastChangedAt
lastCommitId
```

Ce sont des faits d’activité observée, pas un score de criticité.

## Activité par zone

Une zone correspond à un préfixe de répertoire borné par `zoneDepth`. Les fichiers à la racine utilisent une zone dédiée.

La vue permet d’identifier où se concentre l’activité récente sans conclure automatiquement que cette zone est architecturalement centrale.

## Activité par module

`ProjectHotspotService` replie la vue fichier sur les modules d’architecture, pour `minos hotspots`. Il part des fichiers et non des zones, dont la profondeur fixe ne suit pas les modules.

- **Base des chemins.** Un chemin de `FileActivity` part de la racine du dépôt, un chemin de module de la racine du projet. Le service retire le préfixe du projet, calculé entre la racine réelle du projet et `RepositoryView.workTree`. Un fichier hors du projet n’est rattaché à aucun module, pas même au module racine. Un dossier de travail qui ne contient pas le projet (`core.worktree` d’un dépôt) laisse toute l’activité non rattachée.
- **Rattachement.** Les répertoires du fichier sont essayés du plus profond à la racine : le premier qui est un module l’emporte. La comparaison est exacte, casse comprise. Un sous-module Git est une entrée au nom de son répertoire, pas un fichier de ce répertoire.
- **Somme.** `commitTouches` additionne les `commitCount` des fichiers reçus : modules et `unassigned` redonnent toujours le total de ce rapport. Une limite atteinte fait des nombres des minorants ; `historyTruncated`, `filesTruncated` et les limitations du rapport Git sont repris tels quels.
- **Renommages et suppressions.** Le chemin est celui que le rapport Git donne à chaque commit : nouveau chemin d’un renommage, ancien chemin d’une suppression.

La centralité vient de la vue d’architecture. Aucun des deux signaux n’est déduit de l’autre (DATA-0019).

## Commits et merges

Le service analyse les chemins modifiés par commit. Les merges sont comparés au premier parent ; le commit racine est comparé à un arbre vide.
- **Sous-modules.** L'état du dépôt (`clean`) ignore les sous-modules : JGit ouvrirait sinon leur dépôt lui-même, hors de l'ouverture de confiance. Un dépôt qui déclare des sous-modules (`.gitmodules`) porte `SUBMODULES_NOT_ANALYSED` ; une modification à l'intérieur d'un sous-module n'est pas reportée dans `clean`.

## Remote

Le remote public est sanitisé avant exposition : informations d’authentification et éléments sensibles de l’URL ne doivent pas être renvoyés dans les DTOs.

## Limitations explicites

Exemples Git :

```text
NO_ORIGIN_REMOTE
DETACHED_HEAD
SHALLOW_HISTORY
UNBORN_HEAD
HISTORY_TRUNCATED
HISTORY_SCAN_LIMIT
FILES_TRUNCATED
COMMIT_TEXT_TRUNCATED
COMMIT_IDENTITY_UNREADABLE
REPOSITORY_ABOVE_PROJECT_ROOT
REPOSITORY_FILTERS_NOT_APPLIED
SUBMODULES_NOT_ANALYSED
WORK_TREE_STATUS_NOT_ESTABLISHED
```

Exemples workspace :

```text
PROJECT_WITHOUT_ACTIVE_SNAPSHOT
AMBIGUOUS_PROVIDER_IDENTITY
UNRESOLVED_CROSS_REPOSITORY_TARGETS
RELATIONSHIPS_TRUNCATED
```

## Outil MCP

`minos_git_activity` rend cette activité sans `authorName`, `authorEmail` ni `workTree`, et masque les adresses et les lignes d’identité écrites dans un sujet de commit : voir [`public-surfaces.md`](public-surfaces.md). Sur un répertoire privé en lecture seule (service `minos-mcp` de Docker), le contrôle du propriétaire passe par le compte du processus ; un dépôt monté qui appartient à un autre compte que celui du conteneur (10001) reste refusé. Un format d’objets non pris en charge a son propre texte fixe, sans référence de trace.

## API publique

`MinosMultiRepositoryApi` expose ces vues sans JGit dans ses signatures. Aucun type `org.eclipse.jgit` ne doit traverser le contrat public.
