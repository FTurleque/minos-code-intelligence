# Capacité `analyse-git` — dossier durable

Spec de référence : [openspec/specs/analyse-git/spec.md](../../../../openspec/specs/analyse-git/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; V1, V3 et V7 relues, V8 et V9
ajoutées sur la base `784b14440` (2026-12-26) ; V10 à V12 relevées au commit `12266ac42` (2026-12-26) ; V4 relue sur la
base `06ff2ead0` (2026-12-27) ; V1 relue sur la base `1cb3040f2` (2026-12-29) ; V13 à V16 ajoutées sur la base
`390d33e8a` (2026-12-29) ; V1 à V3, V7, V9 et V14 relues, V17 ajoutée sur la base `9b4427e94` (2026-12-30) ; V1 relue sur la base
`7099ce05b` (2026-12-30) ; V1, V2, V13, V14 et V16 relues, V18 ajoutée sur la base `b2303d09e` (2026-12-30).

## Objet et périmètre

[Exigence] MINOS lit l'état et l'historique d'un dépôt Git analysé (commandes `git-activity` et `hotspots`, API Java
`inspectGit` / `analyzeGitActivity`, outil MCP `minos_git_activity`) sans exécuter de code fourni par ce dépôt, sans révéler d'identifiant ni de
chemin local, et en déclarant ce que la neutralisation des filtres change. Acteurs : l'utilisateur de la CLI ou
de l'API, l'agent connecté par MCP, à qui aucune identité d'auteur n'est rendue ; le dépôt analysé est **non fiable** (`.claude/rules/securite.md`, point 5). Le clone d'un dépôt distant
passe par la même ouverture, sans exécuter aucun pilote de filtre (ADR SEC-0083). Seuls les dépôts au
format d'objets SHA-1 sont lus ; un autre format est refusé. Hors périmètre : le diff entre deux révisions.

Composants : `GitActivityCommand` (`minos-cli`), `LocalMinosMultiRepositoryApi` (`minos-api`),
`MinosApplicationMcpBackend` (`minos-mcp`), `LocalProjectGitQuery`, `GitActivityRenderer` et `IdentityMask` (`minos-application`), port `GitIntelligence` (`minos-engine`), implémentation
`GitIntelligenceService`, ouverture de confiance `TrustedRepositoryOpening` et `PassThroughFilter`
(`minos-integration-git`), clone distant `JGitRemoteGitClient` et `JGitRemoteRepositoryMaterializer`, résultat `RepositoryView`
et refus `UnsupportedObjectFormatException` (`minos-domain`), câblage par `DefaultMinosApplicationComposer` (`minos-bootstrap`). Activité par module :
`HotspotsCommand` (`minos-cli`), `ProjectHotspotService` et `HotspotResultRenderer` (`minos-application`).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3, V8 (rendu partagé par la CLI et le MCP), V10 (activité par module), V13 (bornes de mémoire) |
| Séquence nominale et refus | V1 (dépôt local), V2 (dépôt distant), V9 (outil MCP), V11 (activité par module), V14 (contenu d'un commit) |
| Activité ou décision | V4 (remote rendu), V5 (mesure du budget), V12 (module d'un fichier), V15 (texte choisi par l'auteur), V17 (format d'objets), V18 (chemin désigné par le dépôt) |
| Domaine | V7, V16 (budget d'activité) |
| États | V6 (entrée du cache distant) |
| Persistance | Non applicable : aucune table ; le cache distant est une arborescence privée `remote-cache` (`repositories`, `locks`, `leases`) décrite avec V6 |
| Packages | Couvert par [module-dependencies.md](../module-dependencies.md) : `minos-integration-git` dépend de `minos-domain` et `minos-engine` |
| Cas d'utilisation | Non applicable : un seul acteur (utilisateur de la CLI, de l'API ou du MCP), trois usages : état, activité, matérialisation ; V3 les montre |
| Déploiement | Non applicable : JGit s'exécute dans le processus MINOS, sans service ni processus fils |
| Contexte externe | V3 (hôtes `github.com` et `gitlab.com`) |

### Dans quel ordre un dépôt analysé est-il ouvert, contrôlé et lu ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Le propriétaire du dépôt
trouvé est contrôlé avant toute lecture de son contenu », « Aucun filtre déclaré par le dépôt analysé ne
s'exécute », « L'environnement Git du processus ne redirige toujours pas l'analyse », « L'e-mail d'un auteur
n'est rendu que sur demande explicite », « Le format d'objets d'un dépôt est lu avant tout objet Git »

```mermaid
sequenceDiagram
  autonumber
  participant C as "GitActivityCommand / LocalMinosMultiRepositoryApi / MinosApplicationMcpBackend"
  participant Q as "LocalProjectGitQuery"
  participant S as "GitIntelligenceService"
  participant O as "TrustedRepositoryOpening"
  participant J as "JGit (FileRepositoryBuilder, Repository)"
  participant FS as "Système de fichiers"
  C->>Q: inspect ou analyze(projectRoot)
  Q->>S: inspect / analyze
  S->>O: openContaining(projectRoot)
  O->>FS: remonte jusqu'à la première entrée .git ou un dépôt, chaque chemin désigné jugé avant JGit (RepositoryPlaces)
  opt chemin désigné qui n'est pas local
    O-->>C: refus, message sans chemin
  end
  opt JGit ne reconnaît aucun dépôt
    O->>FS: cherche une entrée .git, de la racine au sommet du disque
    alt aucune entrée .git
      O-->>C: NotAGitRepositoryException : pas dans un dépôt Git
    else entrée illisible ou non reconnue
      O-->>C: refus, dépôt inutilisable ou format d'objets nommé
    end
  end
  O->>FS: configuration du dépôt et inclusions, lues dans des limites fixes ; dossier de travail désigné, jugé
  opt limite dépassée, ou inclusion qui n'est pas un fichier local ordinaire
    O-->>C: refus, message sans chemin
  end
  O->>J: build() (ouvre le Repository, analyse sa configuration sans rien exécuter)
  opt configuration du dépôt invalide
    O-->>C: refus, message sans chemin
  end
  O->>FS: Files.getOwner(gitDir) puis (commonDir)
  O->>FS: propriétaire attendu : fichier témoin (NewFileOwner)
  opt fichier témoin impossible à créer
    O->>FS: compte du processus, sans écrire (ProcessAccount)
  end
  alt propriétaire illisible, ou fichier témoin impossible dans un processus Windows élevé
    O-->>C: refus fail-closed, message sans chemin
  else autre propriétaire
    O-->>C: refus qui nomme les deux comptes
  else propriétaire attendu
    O->>FS: relit commonDir/config seul, pour le format et les filtres
    opt format d'objets déclaré autre que sha1
      O-->>C: refus qui nomme le format, sans la valeur lue
    end
    O->>FS: taille des listes, objets empruntés à chaque niveau
    opt limite dépassée, ou endroit qui n'est pas local
      O-->>C: refus, message sans chemin
    end
    O->>J: filter.* déclarés vers PassThroughFilter en mémoire
    S->>J: état du dossier de travail (WorkTreeState), remote, historique, tous bornés
    S-->>C: RepositoryView, limitations déclarées, e-mails masqués par défaut
  end
```

L'ouverture se fait dans `TrustedRepositoryOpening.openContaining`
(`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#openContaining`), qui rend le
dépôt après `adopt`
(`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#adopt`). Le contrôle du propriétaire porte sur le répertoire Git **et** sur le répertoire
commun d'un worktree lié : `adopt` appelle deux fois
`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#requireExpectedOwner`. L'ordre est celui de SEC-0083, point 2 : configuration analysée,
propriétaire contrôlé, format jugé. Le format d'objets est jugé avant toute référence et tout objet (`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#requireSha1Objects`, V17). Le propriétaire attendu
est celui d'un fichier témoin de `MINOS_HOME`
(`minos-integration-git/src/main/java/com/minos/integration/git/NewFileOwner.java#get`) ; si ce répertoire est en lecture seule, c'est le
compte du processus, demandé au système
(`minos-integration-git/src/main/java/com/minos/integration/git/ProcessAccount.java#read`), refusé sous Windows si le jeton est élevé (écart E7). Les pilotes `filter.<nom>.clean|smudge`
déclarés par la configuration du dépôt sont redirigés en mémoire vers le filtre neutre avant toute lecture du dossier de travail, avec
`useJGitBuiltin` forcé à faux ; la limitation `REPOSITORY_FILTERS_NOT_APPLIED` le déclare. L'appel `build()`
précède le contrôle du propriétaire : voir l'écart E1. Avant lui, la configuration du dépôt et ses inclusions sont lues dans des
limites de taille, de nombre et de longueur de ligne
(`minos-integration-git/src/main/java/com/minos/integration/git/DeclaredConfiguration.java#read`), et une inclusion n'est
suivie que vers un fichier local ordinaire
(`minos-integration-git/src/main/java/com/minos/integration/git/LocalFileLookup.java#regularFile`). Les autres chemins que
le dépôt désigne suivent la même règle (V18).

L'état `clean` se calcule sans garder la liste des différences
(`minos-integration-git/src/main/java/com/minos/integration/git/WorkTreeState.java#of`). L'index, le parcours, les règles
d'exclusion, les attributs et le contenu relu ont chacun leur limite
(`minos-integration-git/src/main/java/com/minos/integration/git/WorkTreeLimits.java#DEFAULT`). Au-delà, `clean` vaut faux
et `WORK_TREE_STATUS_NOT_ESTABLISHED` le déclare ; un dépôt distant dans ce cas est refusé.

### Dans quel ordre un dépôt distant est-il cloné, extrait puis revalidé ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « La matérialisation d'un dépôt
distant n'exécute aucun pilote de filtre », « La revalidation d'une extraction distante passe par l'ouverture de
confiance » (ajoutées par le changement `couvrir-le-clone-distant-par-l-ouverture-de-confiance`, ADR SEC-0083)

```mermaid
sequenceDiagram
  autonumber
  participant M as "JGitRemoteRepositoryMaterializer"
  participant C as "JGitRemoteGitClient"
  participant O as "TrustedRepositoryOpening"
  participant R as "Dépôt cloné"
  M->>C: cloneRepository(request, destination, secret, budget)
  C->>R: clone sans extraction (objets et HEAD)
  C->>O: openExact(destination)
  alt propriétaire inattendu ou illisible, format autre que SHA-1, limite dépassée ou chemin qui n'est pas local
    O-->>C: refus, répertoire temporaire supprimé par le matérialiseur
  else propriétaire attendu
    O->>R: tous les filter.* de la configuration effective vers PassThroughFilter, useJGitBuiltin à faux
    C->>R: extraction de HEAD (contenu brut), moniteur de budget
    M->>O: openExact(destination) pour la revalidation
    M->>R: HEAD, état propre (refus s'il n'est pas établi), origine
  end
```

`JGitRemoteGitClient.cloneFrom` clone avec `setNoCheckout(true)` puis extrait par `checkOutHead`, sur le dépôt
ouvert par `openExact` (`minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteGitClient.java#checkOutHead`).
`validateCheckout` ouvre par la même ouverture après le clone et à chaque réutilisation du cache
(`minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteRepositoryMaterializer.java#validateCheckout`).
Le gate `scripts/quality/check-remote-distributed-consistency.py` refuse toute autre ouverture JGit dans le code
principal du module. Un dépôt distant à git-lfs est indexé sur ses pointeurs. Un commit
attendu de 64 caractères est refusé plus tôt, à la construction de la demande, sans réseau
(`minos-engine/src/main/java/com/minos/remote/RemoteRepositoryRequest.java#RemoteRepositoryRequest`).

### Quelles parties de l'application lisent un dépôt Git ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Aucun dépôt analysé n'est
ouvert hors de l'ouverture de confiance », « La matérialisation d'un dépôt distant n'exécute aucun pilote de filtre »,
« Un dépôt au format d'objets non pris en charge est refusé en nommant le format »

```mermaid
flowchart LR
  user["Utilisateur CLI, API ou MCP"]
  subgraph surf["Surfaces et contrats"]
    cli["GitActivityCommand (minos-cli)"]
    api["LocalMinosMultiRepositoryApi (minos-api)"]
    mcp["MinosApplicationMcpBackend (minos-mcp)"]
    rem["RemoteIndexCommand (minos-cli)"]
  end
  subgraph git["Git et indexation distante"]
    lq["LocalProjectGitQuery (minos-application)"]
    uc["RemoteIndexingUseCase (minos-application)"]
    p1["GitIntelligence (port, minos-engine)"]
    p2["RemoteRepositoryMaterializer (port, minos-engine)"]
    gis["GitIntelligenceService"]
    mat["JGitRemoteRepositoryMaterializer"]
    tro["TrustedRepositoryOpening : propriétaire, format, filtres"]
    ref["UnsupportedObjectFormatException (minos-domain)"]
  end
  comp["Composition et frontières : DefaultMinosApplicationComposer"]
  hosts["github.com, gitlab.com (HTTPS)"]
  user --> cli --> lq
  user --> api --> lq
  user --> mcp --> lq
  user --> rem --> uc
  lq --> p1
  uc --> p2
  gis -. "réalise" .-> p1
  mat -. "réalise" .-> p2
  gis --> tro
  mat --> tro
  tro -->|"format autre que SHA-1"| ref
  mcp -->|"traduit"| ref
  mat -->|"clone de profondeur 1"| hosts
  comp -. "crée" .-> gis
  comp -. "crée" .-> mat
```

Les deux adaptateurs, dans `minos-integration-git`, partagent l'ouverture `TrustedRepositoryOpening` : aucune surface ni
aucun service d'application n'appelle JGit. Le refus du format remonte par le port : la CLI et l'API en rendent le message, le MCP
le traduit. `DefaultMinosApplicationComposer`
(`minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java`) les crée. Un seul
outil MCP, `minos_git_activity`, lit Git. `remote materialize` est disponible ; `remote index` est refusé avant tout effet de bord.

### Que devient l'adresse du remote avant d'être rendue ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le remote rendu ne
contient ni identifiant ni chemin local »

```mermaid
flowchart TD
  a(["remote origin lu dans la configuration"]) --> b{"absent ou vide ?"}
  b -->|"oui"| n1["originRemote nul, NO_ORIGIN_REMOTE"]
  b -->|"non"| m{"2 048 caractères au plus ?"}
  m -->|"non"| n2["originRemote nul, ORIGIN_REMOTE_NOT_DISCLOSED"]
  m -->|"oui"| c{"contient :// ?"}
  c -->|"oui"| d{"schéma https, http, ssh ou git, avec hôte et chemin ?"}
  d -->|"non"| n2
  c -->|"non"| f{"forme hôte:chemin, hôte de deux caractères ou plus, hors de la liste fermée de noms ?"}
  f -->|"non"| n2
  d -->|"oui"| j{"chaque partie dans son jeu de caractères admis ?"}
  f -->|"oui"| j
  j -->|"non"| n2
  j -->|"oui"| l{"hôte qui désigne la machine, hors http et https ?"}
  l -->|"oui"| n2
  l -->|"non"| z(["RepositoryView.originRemote : sans identifiants, requête, fragment, .git ni barre finale"])
```

La décision est celle de `NetworkRemote.rendered`
(`minos-integration-git/src/main/java/com/minos/integration/git/NetworkRemote.java#rendered`), une grammaire fermée décrite
dans [multi-repo-git.md](../../../developer/multi-repo-git.md#adresse-du-remote-rendue) : utilisateur, mot de passe, requête
et fragment ne sont jamais recopiés, et une valeur non reconnue est tue en entier. La CLI, l'API Java et le MCP lisent tous
cette décision ; le MCP masque en plus les adresses e-mail. L'identité du dépôt (`repositoryId`) est une empreinte SHA-256
calculée à part, par `sanitizeRemote` ou, sans remote, par le dossier de travail : retenir un remote local ne la change pas.

Deux limites : le nom propre de la machine n'a pas de forme reconnaissable, et un secret écrit dans un segment ordinaire du
chemin est indiscernable d'un nom (les identifiants sont retirés en position d'identifiants).

### Quand la mesure d'un clone distant échoue-t-elle ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « La mesure du budget
d'un clone distant échoue quand sa racine disparaît »

```mermaid
flowchart TD
  a(["checkpoint()"]) --> t{"délai dépassé ?"}
  t -->|"oui"| x1["Échec : délai"]
  t -->|"non"| r{"racine mesurée présente ?"}
  r -->|"absente"| z0(["Mesure vide"])
  r -->|"indécidable"| x2["Échec : racine illisible, sans chemin"]
  r -->|"oui"| w["Parcours : compte entrées, fichiers, dossiers, octets"]
  w --> l{"plafond franchi ?"}
  l -->|"oui"| x3["Échec : limite nommée"]
  l -->|"non"| v{"entrée devenue illisible ?"}
  v -->|"disparue, sous la racine"| w
  v -->|"racine disparue"| x4["Échec : racine disparue, sans chemin"]
  v -->|"autre erreur"| x5["Échec : erreur relancée"]
  v -->|"non, parcours fini"| q{"racine encore présente ?"}
  q -->|"non"| x4
  q -->|"oui"| z1(["TreeMetrics"])
```

`RemoteCloneBudget.checkpoint` distingue une racine absente avant le parcours (mesure vide : le clone n'a pas commencé)
d'une racine qui disparaît pendant le parcours (échec). Une entrée retirée sous la racine, comme un verrou de JGit, est
comptée puis ignorée. Le délai est contrôlé avant, pendant et après le parcours
(`minos-integration-git/src/main/java/com/minos/integration/git/RemoteCloneBudget.java#checkpoint`). Le message de
« autre erreur » est l'objet de l'écart E6.

### Par quels états passe une entrée du cache distant ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences : « La revalidation d'une extraction distante
passe par l'ouverture de confiance », « La matérialisation d'un dépôt distant n'exécute aucun pilote de filtre »

```mermaid
stateDiagram-v2
  state "Temporaire (.entry-uuid.tmp)" as Temporaire
  state "Publiée" as Publiee
  state "Épinglée (registered.pin)" as Epinglee
  state "Inutilisable" as Inutilisable
  [*] --> Temporaire : materialize sans entrée valide
  Temporaire --> Publiee : clone, contrôle, publication atomique
  Temporaire --> [*] : refus ou échec, supprimée
  Publiee --> Publiee : réutilisée après revalidation
  Publiee --> Epinglee : pin
  Epinglee --> Epinglee : réutilisée après revalidation
  Epinglee --> Publiee : unpin
  Publiee --> Inutilisable : revalidation en échec
  Epinglee --> Inutilisable : revalidation en échec
  Inutilisable --> [*] : supprimée puis clonée de nouveau
  Publiee --> [*] : évincée, plus ancien accès d'abord
```

`readValidEntry` rejoue à chaque réutilisation le contrôle des métadonnées, du budget, du propriétaire, du HEAD, de l'état
propre et de l'origine ; toute exception rend l'entrée inutilisable, jamais valide
(`minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteRepositoryMaterializer.java#readValidEntry`).
L'éviction (`#evict`) épargne l'entrée qui vient d'être publiée, une entrée épinglée et une entrée sous bail ; si les
limites restent dépassées, la matérialisation échoue. « Inutilisable » n'est pas enregistré : c'est le résultat du contrôle.

### Quels types portent la réponse d'une analyse Git ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « L'écart de fidélité dû au retrait des
filtres est déclaré », « La remontée vers un dépôt parent légitime reste possible et visible », « L'e-mail d'un auteur
n'est rendu que sur demande explicite », « Un dépôt au format d'objets non pris en charge est refusé en nommant le format »

```mermaid
classDiagram
  direction LR
  class GitIntelligence {
    <<interface>>
    +inspect(projectRoot) RepositoryView
    +analyze(projectRoot, query) ActivityReport
  }
  class GitIntelligenceService
  class RepositoryView {
    <<record>>
    +String repositoryId
    +String originRemote
    +String headCommit
    +boolean clean
    +List limitations
  }
  class ActivityQuery {
    <<record>>
    +int maxCommits
    +int maxFiles
    +int zoneDepth
    +boolean includeAuthorEmails
  }
  class ActivityReport {
    <<record>>
    +int scannedCommitCount
    +boolean historyTruncated
    +boolean filesTruncated
    +List limitations
  }
  class CommitActivity {
    <<record>>
    +String commitId
    +String authorEmail
  }
  class FileActivity {
    <<record>>
    +String path
    +int commitCount
  }
  class ZoneActivity {
    <<record>>
    +String zone
    +int commitTouches
  }
  class IOException
  class UnsupportedObjectFormatException {
    +sha256()$ UnsupportedObjectFormatException
    +unknown()$ UnsupportedObjectFormatException
  }
  class McpClientFailure {
    <<interface>>
    +clientMessage() String
  }
  class GitObjectFormatUnsupported
  GitIntelligence <|.. GitIntelligenceService
  IOException <|-- UnsupportedObjectFormatException
  IOException <|-- GitObjectFormatUnsupported
  McpClientFailure <|.. GitObjectFormatUnsupported
  GitIntelligence ..> UnsupportedObjectFormatException : lève
  GitObjectFormatUnsupported ..> UnsupportedObjectFormatException : traduit
  GitIntelligence ..> RepositoryView
  GitIntelligence ..> ActivityReport
  ActivityReport *-- "1" RepositoryView : repository
  ActivityReport *-- "1" ActivityQuery : query
  ActivityReport *-- "0..*" CommitActivity : recentCommits
  ActivityReport *-- "0..*" FileActivity : files
  ActivityReport *-- "0..*" ZoneActivity : zones
```

Les records sont dans `minos-domain` (package `com.minos.domain.git`) et le port dans `minos-engine` ; les champs sont
abrégés. `RepositoryView.limitations` porte `REPOSITORY_FILTERS_NOT_APPLIED` et `REPOSITORY_ABOVE_PROJECT_ROOT`.
`CommitActivity.authorEmail` vaut `[masked]` sauf si `includeAuthorEmails` est vrai ; le nombre d'auteurs distincts reste
calculé. `UnsupportedObjectFormatException` porte l'un de deux textes fixes ; `GitObjectFormatUnsupported` est imbriquée dans
`McpClientFailure` (`minos-mcp`) et n'est pas tracée.

### Où vit le rendu de l'activité, et qui l'appelle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'e-mail d'un auteur
n'est rendu que sur demande explicite », « Le MCP rend l'activité Git sans identité d'auteur », « Le rendu partagé de
l'activité Git laisse la sortie de la CLI inchangée »

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    cli["minos-cli : GitActivityCommand"]
    mcp["minos-mcp : minos_git_activity"]
  end
  subgraph application["minos-application"]
    limits["GitActivityLimits : bornes et défauts"]
    query["ProjectGitQuery"]
    render["GitActivityRenderer"]
    mask["IdentityMask"]
  end
  cli --> limits
  mcp --> limits
  cli --> query
  mcp --> query
  cli -->|"render : tout"| render
  mcp -->|"renderWithoutIdentity"| render
  render -->|"sujet, branche, remote"| mask
```

La forme complète reste celle de la CLI, octet pour octet
(`minos-cli/src/test/java/com/minos/cli/command/GitActivityCommandTest.java#theCompleteOutputIsRenderedAsItAlwaysWas`,
`minos-app/src/test/resources/characterization/cli-git.golden`). `minos-mcp` ne dépend pas de `minos-cli`
(`minos-application/src/main/java/com/minos/output/GitActivityRenderer.java#renderWithoutIdentity`).

### Qu'est-ce qui est retiré avant la réponse du MCP ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'e-mail d'un auteur n'est rendu que
sur demande explicite », « Le MCP rend l'activité Git sans identité d'auteur », « Un dépôt que le MCP ne peut pas lire
reçoit un refus sans cause »

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant B as MinosApplicationMcpBackend
  participant G as ProjectGitQuery
  participant R as GitActivityRenderer
  A->>T: minos_git_activity(project, bornes)
  alt argument inconnu ou hors bornes
    T-->>A: erreur d'argument
  else arguments valides
    T->>B: gitActivity
    B->>G: analyze(racine enregistrée), sans demander les adresses
    alt format d'objets non pris en charge
      G-->>B: UnsupportedObjectFormatException
      B-->>T: GitObjectFormatUnsupported
      T-->>A: refus au second texte fixe, qui dit le format, sans référence
    else pas de dépôt, propriétaire non confirmé ou lecture en échec
      G-->>B: IOException ou IllegalArgumentException
      B-->>T: GitActivityUnreadable
      T-->>A: refus au texte fixe et référence, sans compte ni chemin
    else rapport
      G-->>B: ActivityReport
      B->>R: renderWithoutIdentity
      R-->>B: JSON sans authorName, authorEmail, workTree, adresses et lignes d'identité masquées
      B-->>T: JSON
      T-->>A: résultat d'outil
    end
  end
```

Le sujet d'un commit reste un texte libre : un nom écrit dans une phrase est rendu
(`minos-application/src/main/java/com/minos/output/IdentityMask.java#subject`,
`minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aTextWithoutIdentityFormIsUnchanged`,
`minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#anIdentityLineOrAnAddressOfAMessageIsNotRendered`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason`).

### Quelles lectures l'activité par module compose-t-elle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'activité Git est rendue par
module d'architecture », « Les signaux d'activité et de centralité restent séparés »

```mermaid
flowchart LR
  cmd["HotspotsCommand (minos-cli)"]
  subgraph application["minos-application"]
    svc["ProjectHotspotService"]
    arch["LocalProjectArchitectureQuery"]
    git["LocalProjectGitQuery"]
    ren["HotspotResultRenderer"]
  end
  port["GitIntelligence (port, minos-engine)"]
  snap["Snapshot actif et découverte du projet"]
  cmd --> svc
  cmd --> ren
  svc -->|"modules, centralité, racine"| arch
  svc -->|"fichiers actifs"| git
  arch --> snap
  git --> port
```

Le service n'ouvre ni dépôt ni snapshot
(`minos-application/src/main/java/com/minos/application/ProjectHotspotService.java#analyzeHotspots`) : le dépôt passe par l'ouverture
de confiance de V1. La vue d'architecture est celle de `minos architecture`, lue avec la racine du projet en un seul chargement
(`minos-application/src/test/java/com/minos/architecture/ProjectArchitectureCheckTest.java#theProjectViewIsReadInOneLoad`).

### Dans quel ordre l'activité et la centralité sont-elles lues, et où tombent les refus ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'activité Git est rendue par module
d'architecture », « Les signaux d'activité et de centralité restent séparés », « L'activité hors de tout module est comptée à part »

```mermaid
sequenceDiagram
  autonumber
  actor U as Développeur
  participant C as HotspotsCommand
  participant S as ProjectHotspotService
  participant A as LocalProjectArchitectureQuery
  participant G as LocalProjectGitQuery
  U->>C: projet, fenêtre, bornes
  alt option hors bornes ou inconnue
    C-->>U: erreur d'usage, code 2, MINOS_HOME non ouvert
  else
    C->>S: analyzeHotspots
    S->>A: getArchitectureProjectView(projet)
    alt projet inconnu ou sans snapshot actif
      A-->>U: message de la lecture, code 1
    else
      A-->>S: racine, modules, centralité, limitations
      S->>G: analyze(racine, fenêtre), sans demander les adresses
      alt hors dépôt, ou dépôt refusé
        G-->>U: message de la lecture, code 1
      else
        G-->>S: fichiers actifs, troncatures, limitations
        S-->>C: ProjectHotspotReport
        C-->>U: texte ou JSON, code 0
      end
    end
  end
```

La requête ne demande pas les adresses, même si l'appelant le fait
(`minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theAddressesOfTheAuthorsAreNeverAskedFor`), et
le rapport n'a aucun champ d'auteur
(`minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theAuthorIsNamedInNoFormat`).

### À quel module un fichier actif est-il rattaché ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « L'activité Git est rendue par
module d'architecture », « L'activité hors de tout module est comptée à part »

```mermaid
flowchart TD
  f(["Fichier du rapport Git, chemin depuis la racine du dépôt"]) --> s{"Un symbole du snapshot porte-t-il un module ?"}
  s -->|"non : NO_MODULE_IN_SNAPSHOT"| u["Compté dans unassigned"]
  s -->|"oui"| p{"Le fichier est-il sous la racine du projet ?"}
  p -->|"non"| u
  p -->|"oui : préfixe du projet retiré"| c{"Un répertoire du fichier est-il un module ?"}
  c -->|"oui"| l["Compté dans le module le plus profond"]
  c -->|"non"| r{"Le projet a-t-il un module racine ?"}
  r -->|"oui"| m["Compté dans le module racine"]
  r -->|"non"| u
```

La comparaison se fait par répertoire : `core` ne contient pas `core-utils/a.ts`
(`minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aSharedNamePrefixIsNotADirectory`). Le préfixe du
projet évite d'attribuer à un module un fichier d'un autre projet du même dépôt
(`minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aProjectBelowTheRootOfItsRepositoryKeepsItsModules`).

### Où la mémoire d'une lecture d'un dépôt analysé est-elle bornée ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : les cinq exigences sur la lecture bornée de l'historique et
l'identité illisible, et « La mémoire d'une lecture de source suit sa taille et non son nombre de lignes » (`surfaces-publiques`)

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["minos-cli : GitActivityCommand"]
    api["minos-api : LocalMinosMultiRepositoryApi"]
    mcp["minos-mcp : MinosMcpTools"]
  end
  subgraph intel["Intelligence de code : minos-application"]
    query["LocalProjectGitQuery"]
    mask["IdentityMask"]
    source["LocalSourceReader : un texte et des positions"]
  end
  subgraph gitpart["Git et indexation distante : minos-integration-git"]
    service["GitIntelligenceService"]
    history["HistoryWalk : libère chaque commit"]
    walkbounds["DiffWalkBounds : parcours d'un commit"]
    renames["RenameSearch : coût des renommages"]
    worktree["WorkTreeState : état du dossier de travail"]
    retained["RetainedActivity : textes gardés"]
    budget["ActivityBudget : bornes"]
  end
  depot[("Dépôt analysé, non fiable")]
  cli --> query
  api --> query
  mcp --> query
  mcp --> mask
  mcp --> source
  query --> service
  service --> history
  service --> worktree
  history --> walkbounds
  history --> renames
  history --> retained
  retained --> budget
  history --> depot
  worktree --> depot
  source -->|"16 Mio au plus"| depot
```

La borne est posée à la source, avant toute surface : le masque reçoit un sujet déjà coupé entre deux mots. Les ports
intermédiaires sont omis (`minos-integration-git/src/main/java/com/minos/integration/git/RetainedActivity.java#record`,
`minos-integration-git/src/main/java/com/minos/integration/git/DiffWalkBounds.java#include`).

### Que garde l'analyse d'un commit, et quand le libère-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un commit parcouru ne garde pas son
message en mémoire », « La lecture des commits a un coût borné », « Un commit à l'identité illisible n'empêche
pas l'analyse »

```mermaid
sequenceDiagram
  autonumber
  actor A as Appelant
  participant G as GitIntelligenceService
  participant O as TrustedRepositoryOpening
  participant J as JGit
  participant R as RetainedActivity
  A->>G: analyze(racine, requête)
  G->>O: openContaining(racine)
  alt dépôt d'un autre propriétaire ou d'un autre format que SHA-1
    O-->>G: refus
    G-->>A: échec, aucun commit lu
  else dépôt de confiance
    O-->>G: dépôt ouvert
    loop chaque commit parcouru
      G->>J: commit suivant
      J-->>G: commit sans son message, parents compris
      G->>J: parseBody() de ce seul commit
      opt dans la période demandée
        G->>J: arbres du commit et du parent, parcours borné
        G->>R: record : garder les textes bornés
      end
      G->>J: disposeBody()
    end
    G-->>A: ActivityReport et limitations
  end
```

La libération a lieu dans tous les cas, y compris pour un commit ignoré ou un échec du traitement
(`minos-integration-git/src/main/java/com/minos/integration/git/HistoryWalk.java#truncates`). Les commits
que JGit lit d'avance pour ordonner le parcours n'ont pas de message en mémoire : les bornes portent sur ce que MINOS garde.
Au-delà du coût total de l'analyse, l'historique s'arrête (`HISTORY_SCAN_LIMIT`).
Un parcours d'arbres au-delà de son coût, ou une recherche de renommages au-delà du sien
(`minos-integration-git/src/main/java/com/minos/integration/git/RenameSearch.java#changes`), s'arrête et donne `DIFF_SCAN_TRUNCATED`
(`minos-integration-git/src/main/java/com/minos/integration/git/HistoryWalk.java#readFirstPaths`) ; un auteur ou une date illisibles
donnent `COMMIT_IDENTITY_UNREADABLE`
(`minos-integration-git/src/main/java/com/minos/integration/git/RetainedActivity.java#committedAt`).

### Que devient un texte choisi par l'auteur ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le texte retenu par l'analyse Git
est borné et la coupe est déclarée », « Un sujet de commit coupé finit sur un mot entier »

```mermaid
flowchart TD
  debut(["Texte à garder"]) --> long{"dépasse sa borne ?"}
  long -->|"non"| total{"texte et coût fixe : tiennent dans le total restant de leur nature ?"}
  long -->|"oui"| nature{"nature du texte"}
  nature -->|"sujet"| mot{"espacement dans la borne ou juste après ?"}
  mot -->|"oui"| coupe["Coupé à cet espacement, COMMIT_TEXT_TRUNCATED"]
  mot -->|"non"| sansmot["Sujet vide, COMMIT_TEXT_TRUNCATED"]
  nature -->|"nom"| nom["Coupé sans scinder un caractère, COMMIT_TEXT_TRUNCATED"]
  nature -->|"e-mail demandé"| mail["Valeur masquée, COMMIT_TEXT_TRUNCATED"]
  nature -->|"identité à compter"| cle(["Non comptée, FILE_TRACKING_TRUNCATED"])
  nature -->|"chemin"| chemin(["Ni suivi ni rendu, PATHS_TRUNCATED"])
  coupe --> total
  sansmot --> total
  nom --> total
  mail --> total
  total -->|"oui"| garde(["Gardé"])
  total -->|"non"| vide(["Retiré, limitation déclarée"])
```

Le total se mesure sur le texte après coupe ; au premier refus, il est tenu pour atteint. Une identité à compter n'est jamais
coupée ni remplacée : deux auteurs se confondraient, ou DATA-0019 serait enfreint
(`minos-integration-git/src/main/java/com/minos/integration/git/RetainedActivity.java#countAuthor`,
`minos-integration-git/src/main/java/com/minos/integration/git/RetainedActivity.java#subject`).

### Quelles bornes le budget d'activité porte-t-il ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Le texte retenu par l'analyse Git
est borné et la coupe est déclarée »

```mermaid
classDiagram
  class GitIntelligenceService {
    +ActivityReport analyze(Path, ActivityQuery)
  }
  class HistoryWalk {
    ~boolean truncates()
  }
  class RenameSearch {
    ~Optional changes(RevTree, RevTree, TreeFilter)
  }
  class RetainedActivity {
    ~Instant committedAt(RevCommit)
    ~void record(RevCommit, Instant, List)
  }
  class DiffWalkBounds {
    ~int changesLeftOut()
    ~boolean exhausted()
  }
  class ActivityBudget {
    <<record>>
    +int maxDiffEntriesPerCommit
    +int maxTrackedFiles
    +int maxTrackedZones
    +int maxRetainedChangedPaths
    +int maxSubjectChars
    +int maxAuthorNameChars
    +int maxAuthorEmailChars
    +int maxAuthorIdentityChars
    +int maxPathChars
    +long maxRetainedCommitTextChars
    +long maxRetainedTrackingChars
    +int maxDiffWalkCost
    +long maxTotalDiffWalkCost
  }
  class ActivityReport {
    <<record>>
    +List~String~ limitations
  }
  GitIntelligenceService --> "1" ActivityBudget
  GitIntelligenceService ..> HistoryWalk : un par analyse
  GitIntelligenceService ..> RetainedActivity : un par analyse
  HistoryWalk --> "1" RetainedActivity
  HistoryWalk --> "1" RenameSearch
  HistoryWalk ..> DiffWalkBounds : un par parcours d'arbres
  RetainedActivity --> "1" ActivityBudget
  GitIntelligenceService ..> ActivityReport : produit
```

Les valeurs et leur raison sont dans [multi-repo-git.md](../../../developer/multi-repo-git.md#frontière-de-ressources-de-lanalyse)
(`minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java#ActivityBudget`).

### Comment le format d'objets déclaré est-il jugé ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le format d'objets d'un dépôt est lu avant tout objet Git »,
« Un dépôt au format d'objets non pris en charge est refusé en nommant le format »

```mermaid
flowchart TB
  lire(["extensions.objectformat, configuration du dépôt seule"]) --> present{"valeur déclarée ?"}
  present -->|"non"| entete{"clé écrite sur la ligne d'un en-tête extensions ?"}
  entete -->|"non"| ok(["SHA-1 : suite de l'ouverture"])
  entete -->|"oui"| r2
  present -->|"oui"| sha256{"une ligne vaut sha256 ?"}
  sha256 -->|"oui"| r1["Refus : format SHA-256"]
  sha256 -->|"non"| sha1{"toutes les lignes valent sha1 ?"}
  sha1 -->|"oui"| entete
  sha1 -->|"non"| r2["Refus : format inconnu, valeur non reprise"]
```

Ce jugement suit l'analyse de la configuration et le contrôle du propriétaire (V1). La configuration de l'utilisateur et du système ne
compte pas, comme pour Git ; un fichier inclus par le dépôt compte, alors que Git l'ignore pour cette clé : dans le doute, MINOS refuse.
JGit ne lit pas une clé écrite sur la ligne de son en-tête, que Git accepte : un en-tête `[extensions]` suivi d'autre chose qu'un
blanc ou un commentaire, ou placé après un autre en-tête, est refusé, même pour `sha1`
(`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#declaresOnAHeaderLine`).

La comparaison est exacte, comme celle de Git : `SHA1`, une valeur vide ou une clé sans valeur sont un format inconnu. La version
de format du dépôt n'est pas consultée (`minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#requireSha1Objects`).
JGit rendrait un identifiant tronqué sans erreur : aucun résultat partiel n'est donc rendu. Le test
`minos-integration-git/src/test/java/com/minos/integration/git/JGitSha256SentinelTest.java#jgitDoesNotReadASha256RepositoryYet`
échouera le jour où JGit lira ce format, et son message dit quoi faire.

### Un chemin désigné par le dépôt est-il suivi ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigence du changement
`borner-la-lecture-d-un-depot-git` : « Un chemin désigné par le dépôt analysé mène à un endroit local »

```mermaid
flowchart TD
  lire(["Fichier qui désigne un chemin"]) --> taille{"dans sa limite ?"}
  taille -->|"non"| refus(["Refus, message sans chemin"])
  taille -->|"oui"| racine{"racine locale, ou celle du projet ?"}
  racine -->|"non"| refus
  racine -->|"oui"| pas["Composant suivant"]
  pas --> lien{"lien ?"}
  lien -->|"oui"| racine
  lien -->|"non"| genre{"fichier ou répertoire ordinaire ?"}
  genre -->|"non"| refus
  genre -->|"oui"| fin{"dernier composant ?"}
  fin -->|"non"| pas
  fin -->|"oui"| suivi(["Suivi"])
```

La règle vaut pour `gitdir`, `commondir`, `core.worktree`, les objets empruntés à chaque niveau et les entrées principales du
répertoire Git (`minos-integration-git/src/main/java/com/minos/integration/git/RepositoryPlaces.java#requireBeforeBuilding`,
`minos-integration-git/src/main/java/com/minos/integration/git/RepositoryPlaces.java#requireBeforeReading`). Sous Windows, la racine d'un
chemin, serveur et partage compris, se compare sans tenir compte de la casse, et avant toute lecture
(`minos-integration-git/src/main/java/com/minos/integration/git/LocalFileLookup.java#isLocal`). Un composant absent
arrête la recherche sans refus, sauf si le chemin remonte ensuite (`..`).

Les fichiers des répertoires d'objets suivent la même règle, dans des limites de nombre et de taille
(`minos-integration-git/src/main/java/com/minos/integration/git/ObjectFiles.java#require`), comme les références que `HEAD` suit. Le format
de références `reftable` est refusé.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Aucun filtre déclaré par le dépôt analysé ne s'exécute | 4/4 (champ `clean` de la vue non asserté) | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aParentRepositoryTrapIsNotExecutedWhenTheProjectIsBelowIt`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aTrapFilterReachedThroughAnIncludedFileIsNotExecuted`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryShippedInsideTheProjectIsNotExecutedByAnalyze`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aTrapOfTheMainRepositoryIsNotExecutedFromALinkedWorktree` | partielle |
| Les filtres de l'utilisateur ne sont pas retirés | 1/1 (non-modification de la configuration non assertée) | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aFilterOfTheUserConfigurationIsStillApplied` | couverte |
| Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu | 2/3 (refus depuis un sous-dossier non testé) | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryOfAnotherOwnerIsRefusedBeforeAnyStatus`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#anUnreadableOwnerFailsClosedWithADistinctMessage`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryOfTheExpectedOwnerIsAnalysedAsBefore` | partielle |
| La remontée vers un dépôt parent légitime reste possible et visible | 2/2 | V1, V7 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aProjectBelowTheRepositoryRootIsReportedAsSuch` | couverte |
| L'écart de fidélité dû au retrait des filtres est déclaré | 2/2 | V1, V7 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aTrapFilterInTheRepositoryConfigurationIsNotExecuted`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aRepositoryOfTheExpectedOwnerIsAnalysedAsBefore` | couverte |
| L'environnement Git du processus ne redirige toujours pas l'analyse | 1/1 (`GIT_DIR` seulement) | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceServiceTest.java#theGitEnvironmentCannotRedirectTheAnalysedRepository` | couverte |
| L'e-mail d'un auteur n'est rendu que sur demande explicite | 5/5 | V1, V7 | `minos-app/src/test/resources/characterization/cli-git.golden`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceServiceTest.java#authorEmailsAreMaskedUnlessRequestedAndStillCountDistinctAuthors`, `minos-api/src/test/java/com/minos/api/LocalMinosMultiRepositoryApiIntegrationTest.java`, `minos-app/src/test/java/com/minos/app/mcp/McpAuthorEmailGuardTest.java#noToolOfTheCatalogueRendersTheAuthorEmailOfAProject` | couverte |
| Le remote rendu ne contient ni identifiant ni chemin local | tous ; valeurs hors grammaire et formes courantes vérifiées aussi par la CLI, l'API et le MCP | V4 | `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#aNetworkRemoteIsDisclosedWithoutCredentials`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#aLocalOrUnparsableRemoteIsWithheldAndDeclared`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#theIdentityOfARepositoryWithALocalRemoteDoesNotChange`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#theIdentityDoesNotDependOnTheRenderedAddress`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#aValueOutsideTheGrammarIsWithheldAndDeclared`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRemoteDisclosureTest.java#aRandomValueOutsideTheGrammarIsWithheld`, `minos-integration-git/src/test/java/com/minos/integration/git/NetworkRemoteTest.java#anyOtherValueIsWithheld`, `minos-integration-git/src/test/java/com/minos/integration/git/NetworkRemoteTest.java#whatPrecedesAnAtSignIsNeverRendered`, `minos-integration-git/src/test/java/com/minos/integration/git/NetworkRemoteTest.java#aHostThatNamesTheMachineIsWithheldExceptOverHttp`, `minos-integration-git/src/test/java/com/minos/integration/git/NetworkRemoteTest.java#noSpellingOfALoopbackAddressIsRendered`, `minos-integration-git/src/test/java/com/minos/integration/git/NetworkRemoteTest.java#aValueIsReadUpToTheLimitOfLength`, `minos-app/src/test/java/com/minos/app/mcp/GitRemoteSurfacesTest.java#aValueOutsideTheGrammarIsWithheldEverywhere`, `minos-app/src/test/java/com/minos/app/mcp/GitRemoteSurfacesTest.java#aValueLongerThanTheLimitIsWithheldEverywhere`, `minos-app/src/test/java/com/minos/app/mcp/GitRemoteSurfacesTest.java#aCommonFormIsRenderedEverywhere` | couverte |
| La matérialisation d'un dépôt distant n'exécute aucun pilote de filtre | tous | V2, V3, V6 | `minos-integration-git/src/test/java/com/minos/integration/git/RemoteMaterializationFilterTest.java#aUserSmudgeFilterIsNotRunWhenARemoteRepositoryIsCloned`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteMaterializationFilterTest.java#aDriverThatAsksForABuiltInFilterIsNotRunEither`, `minos-integration-git/src/test/java/com/minos/integration/git/JGitRemoteRepositoryMaterializerTest.java#clonesOnceReusesAValidatedCacheAndNeverPersistsCredentialMaterial` (dépôt sans filtre) | couverte |
| La revalidation d'une extraction distante passe par l'ouverture de confiance | 2/3 (HEAD différent du commit attendu : aucun test ne fabrique une extraction dont le HEAD diverge ; seul un commit inexistant est refusé) | V2, V6 | `minos-integration-git/src/test/java/com/minos/integration/git/RemoteMaterializationFilterTest.java#aCachedEntryIsRevalidatedWithoutRunningAUserFilter`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteMaterializationFilterTest.java#anEntryOfAnotherAccountIsRefusedAtRevalidation`, `minos-integration-git/src/test/java/com/minos/integration/git/JGitRemoteRepositoryMaterializerTest.java#evictsLeastRecentEntryAndRejectsUnexpectedCommitOrMissingSecret` | partielle |
| Aucun dépôt analysé n'est ouvert hors de l'ouverture de confiance | tous | V1, V3 | `scripts/quality/check-remote-distributed-consistency.py#check_single_repository_opening` (fait `forbid` muté par `--self-test`, qui rejoue d'abord le gate sur le dépôt réel où le type d'ouverture est exempté), `.github/workflows/pr-ci.yml#check-remote-distributed-consistency.py --self-test` | couverte |
| La mesure du budget d'un clone distant échoue quand sa racine disparaît | tous | V5 | `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aMeasuredRootThatIsMissingWhenItIsWalkedFailsTheMeasure`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aMeasuredRootThatVanishesBeforeItsListingEndsFailsTheMeasure`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aDirectoryThatVanishesDuringARealWalkIsCountedAsAnEntryOnly`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aFileThatCannotBeReadFailsTheWalk`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aStableTreeIsMeasured`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aMeasuredRootRemovedWhileItIsListedFailsTheMeasure`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aMeasuredRootWhoseExistenceCannotBeDecidedFailsTheMeasure`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteCloneBudgetTest.java#aMeasuredRootThatDoesNotExistYetHasAnEmptyMeasure` | couverte |
| Le MCP rend l'activité Git sans identité d'auteur | tous | V8, V9 | `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#aCommitIsRenderedWithoutItsAuthorNorThePathOfTheWorkTree`, `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#theNumberOfDistinctAuthorsIsKept`, `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#theCredentialsOfARemoteAndALocalRemoteAreNotDisclosed`, `minos-app/src/test/java/com/minos/app/mcp/McpAuthorEmailGuardTest.java#noToolOfTheCatalogueRendersTheAuthorEmailOfAProject` | couverte |
| Le MCP retire du sujet d'un commit les adresses et les lignes d'identité | tous (un cas par étiquette, avec un nom sans adresse) | V9 | `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#anIdentityLineOrAnAddressOfAMessageIsNotRendered`, `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#anAddressInTheBranchNameIsNotRendered`, `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aSubjectIsCutAtItsFirstIdentityLine`, `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#anAddressIsMasked`, `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aTextWithoutIdentityFormIsUnchanged`, `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aHugeHostileSubjectIsReadOnce` | couverte |
| Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause | tous | V9 | `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#aProjectOutsideAnyRepositoryIsRefusedWithoutItsPath`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#anUnexpectedFailureStaysOpaque`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#anUnsupportedObjectFormatIsSaidWithoutAReference`, `minos-app/src/test/java/com/minos/app/mcp/GitObjectFormatSurfacesTest.java#theMcpToolSaysThatTheFormatIsNotSupported` | couverte |
| Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | tous (autre compte simulé dans le test ; sous Windows, réponse complète d'un compte non élevé prouvée sur un poste seulement, le runner de la CI étant élevé) | V1 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#theGitActivityIsReadOnAWriteProtectedHome`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#theGitActivityOfAnElevatedProcessIsRefusedOnAWriteProtectedHomeWithoutTheReason`, `minos-integration-git/src/test/java/com/minos/integration/git/NewFileOwnerTest.java#aFileThatCanBeCreatedDecidesAndTheAccountIsNotAsked`, `minos-integration-git/src/test/java/com/minos/integration/git/NewFileOwnerTest.java#aRepositoryOfAnotherAccountIsStillRefusedWhenTheAccountStandsIn`, `minos-integration-git/src/test/java/com/minos/integration/git/NewFileOwnerTest.java#anUnknownAccountIsAFailureThatIsNotKept`, `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java#theAccountIsTheOwnerOfTheFilesOfTheProcess`, `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java#theNameOfTheUserPropertyIsNotRead`, `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java#theAccountOfAnElevatedProcessIsNotTold`, `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java#theTokenIsTheOneOfTheProcessWhateverTheUserProperty`, `minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java#anElevatedAdministratorIsNotTold` | partielle |
| L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail | tous | V9 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#eachBoundIsInclusiveAndTheNextValueIsAnArgumentError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#theSchemaPublishesTheBoundsAndNoArgumentAboutAuthors`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpGitActivityTest.java#askingForTheAddressesIsRefused`, `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#theDefaultsAreThoseOfTheCommand` | couverte |
| Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée | tous | V8 | `minos-cli/src/test/java/com/minos/cli/command/GitActivityCommandTest.java#theCompleteOutputIsRenderedAsItAlwaysWas`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliGitActivityOutputsAreUnchanged` | couverte |
| L'activité Git est rendue par module d'architecture | 4/4 | V10, V11, V12 | `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theCentralityIsThatOfTheArchitectureView`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aProjectBelowTheRootOfItsRepositoryKeepsItsModules`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theMostChangedModuleComesFirstWithItsCentrality`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aFileBelongsToTheDeepestModuleThatContainsIt`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aSharedNamePrefixIsNotADirectory`, `minos-cli/src/test/java/com/minos/cli/command/HotspotsCommandTest.java#theWindowGoesFromOneDayToTenYears`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliHotspotsOutputsAreUnchanged` | couverte |
| Les signaux d'activité et de centralité restent séparés | 3/3 | V10, V11 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aLineHasNoCombinedScore`, `minos-application/src/test/java/com/minos/output/HotspotResultRendererTest.java#theJsonCarriesBothSignalsWithTheirNature`, `minos-application/src/test/java/com/minos/output/HotspotResultRendererTest.java#theTextKeepsTheSignalsApartAndSaysWhatTheActivityIsNot`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theTruncationsAreThoseOfTheActivityReport`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aTruncatedReportSaysSoAndKeepsItsOwnSum`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theAddressesOfTheAuthorsAreNeverAskedFor`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theAuthorIsNamedInNoFormat` | couverte |
| L'activité hors de tout module est comptée à part | 3/3 | V11, V12 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aFileOutsideEveryModuleIsCountedApartAndTheSumIsKept`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aSnapshotThatRecordsNoModuleLeavesTheWholeActivityUnassigned`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#anIndexWhoseSymbolsRecordNoModuleGivesNoModule`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aRenameAndADeletionCountWhereTheGitReportPutsThem` | couverte |
| Le texte retenu par l'analyse Git est borné et la coupe est déclarée | 9/9 | V13, V15, V16 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#aSubjectAndANameAtTheirLimitAreKeptWhole`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#aSubjectAndANameBeyondTheirLimitAreCutWithoutHalfACharacter`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#anAddressBeyondItsLimitIsMaskedRatherThanCut`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#longIdentitiesThatDifferByTheirEndAreTwoAuthors`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#anIdentityBeyondItsLimitIsNotCountedAndTheReportSaysSo`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#aPathBeyondItsLimitIsNeitherRenderedNorTracked`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#onceTheTotalOfTheCommitTextsIsReachedTheFactsAreKeptWithoutTexts`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#onceTheTotalOfTheTrackingIsReachedTheTextsAreKeptWithoutPaths`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#manyShortPathsReachTheTotalThroughTheFixedCostOfEachEntry` | couverte |
| Un commit parcouru ne garde pas son message en mémoire | 3/3, en JVM fille | V14 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceHeapTest.java#theMessagesOfTheReportedCommitsAreNotKept`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceHeapTest.java#theMessagesOfTheCommitsOlderThanTheRequestedDateAreNotKept`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceHeapTest.java#theMessagesOfTheCommitsReadAheadAreNotKept` | couverte |
| La lecture des commits a un coût borné | 6/6, le premier en JVM fille | V14, V16 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#aTreeOfPathsThatAreAllLeftOutIsReadInABoundedTime`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#aTreeOfDirectoriesWithoutFilesIsReadInABoundedTime`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#aLargeOrdinaryCommitIsReadWhole`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#aCommitIsReadWholeUpToTheExactCostOfItsWalk`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#anEntryCostsTheSameWhetherItIsHandedOverOrNot`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#theHistoryIsReadUpToTheExactTotalCostOfTheAnalysis`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceDiffWalkTest.java#theMessageOfACommitOlderThanTheRequestedDateIsPartOfTheTotalCost` | couverte |
| Un commit à l'identité illisible n'empêche pas l'analyse | 3/3 | V14 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceUnreadableIdentityTest.java#aCommitWithoutAReadableAuthorIsRenderedWithoutAName`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceUnreadableIdentityTest.java#aCommitWithoutAReadableDateIsRenderedAtTheOriginOfTime`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceUnreadableIdentityTest.java#aCommitLeftOutForItsUnreadableDateIsDeclared` | couverte |
| Un sujet de commit coupé finit sur un mot entier | 3/3 | V15 | `minos-app/src/test/java/com/minos/app/mcp/McpGitActivityTest.java#anAddressAcrossTheLimitOfASubjectIsNotRenderedEvenInPart`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#aCutSubjectKeepsTheWordThatEndsAtTheLimit`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceRetainedTextTest.java#aLongSubjectOfOneWordIsEmptyRatherThanCutInsideIt` | couverte |
| Le format d'objets d'un dépôt est lu avant tout objet Git | 4/4 | V1, V17 | `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aRepositoryThatDeclaresNoFormatIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aRepositoryThatDeclaresSha1IsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#theOwnerIsRefusedBeforeTheFormat`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aLinkedWorkTreeIsJudgedOnTheCommonConfiguration`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#theConfigurationOfTheUserDoesNotDecideTheFormat`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aDeclarationInAnIncludedFileIsRefused` | couverte |
| Un dépôt au format d'objets non pris en charge est refusé en nommant le format | 6/6 | V3, V7, V17 | `minos-app/src/test/java/com/minos/app/mcp/GitObjectFormatSurfacesTest.java#theCommandFailsWithTheCauseAndPrintsNoResult`, `minos-app/src/test/java/com/minos/app/mcp/GitObjectFormatSurfacesTest.java#theJavaApiReportsAnInputFailureWithTheCause`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aSha256RepositoryIsRefusedWithoutTheCentralityAlone`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aSha256RepositoryIsRefusedByTheNameOfItsFormat`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aSha256RepositoryWithoutACommitIsNotAnEmptyHistory`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#anyOtherValueIsRefusedWithoutBeingRepeated`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#theDeclarationCountsEvenWhenTheVersionOfTheRepositoryIsZero`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aSecondDeclarationDoesNotHideTheFirst`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aDeclarationOnTheLineOfAHeaderIsRefused`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#aHeaderFollowedByNoDeclarationIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/GitObjectFormatTest.java#theOpeningOfAMaterializedRepositoryAppliesTheSameRefusal`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRevisionParityTest.java#aRepositoryThatGitCreatedInSha256IsRefused` | couverte |
| Un commit distant de 64 caractères est refusé avant tout accès réseau | 3/3 | V2 | `minos-engine/src/test/java/com/minos/remote/RemoteRepositoryRequestTest.java#aSha256CommitIsRefusedByTheNameOfItsFormat`, `minos-engine/src/test/java/com/minos/remote/RemoteRepositoryRequestTest.java#anyOtherLengthOrCharacterKeepsTheExistingRefusal`, `minos-engine/src/test/java/com/minos/remote/RemoteRepositoryRequestTest.java#aCommitOfFortyCharactersIsAccepted`, `minos-cli/src/test/java/com/minos/cli/RemoteCommitFormatTest.java#materializeRefusesASha256CommitWithoutACacheEntry`, `minos-cli/src/test/java/com/minos/cli/RemoteCommitFormatTest.java#indexRefusesASha256CommitWithoutACacheEntry` | couverte |
| Les révisions rendues pour un dépôt SHA-1 sont celles de Git | 2/2, avec l'exécutable Git ; son absence fait échouer les tests | V14 | `minos-integration-git/src/test/java/com/minos/integration/git/GitRevisionParityTest.java#theRevisionsOfASha1RepositoryAreThoseOfGit`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRevisionParityTest.java#theRevisionsAreTheSameOnceReferencesAndObjectsArePacked`, `minos-integration-git/src/test/java/com/minos/integration/git/GitRevisionParityTest.java#anAbsentGitIsAFailureAndNotASkippedTest` | couverte |
| La lecture d'un dépôt analysé tient dans des limites fixes | 6/6 | V1, V13, V14 | `minos-integration-git/src/test/java/com/minos/integration/git/DeclaredConfigurationTest.java#theNumberOfInclusionsIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/DeclaredConfigurationTest.java#theLengthOfALineIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/DeclaredConfigurationTest.java#theNumberOfFilterDriversIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/DeclaredConfigurationTest.java#theVolumeOfTheFileIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theListsKeptWholeHaveALimit`, `minos-integration-git/src/test/java/com/minos/integration/git/OpenTreesTest.java#theAnalysisDeclaresTheTreesBeyondTheLimit`, `minos-integration-git/src/test/java/com/minos/integration/git/OpenTreesTest.java#theTreesOfTheWholeAnalysisAreWeighed`, `minos-integration-git/src/test/java/com/minos/integration/git/RenameSearchTest.java#aCommitWhoseRenamesCostTooMuchKeepsItsFirstPathsAndIsDeclared`, `minos-integration-git/src/test/java/com/minos/integration/git/RenameSearchTest.java#theLimitOfTheRepositoryConfigurationIsNotUsed` | couverte |
| Un chemin désigné par le dépôt analysé mène à un endroit local | 8/8 ; le partage du projet est prouvé sur la comparaison des racines, sans serveur | V1, V18 | `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aLinkedWorktreeIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aSubmoduleIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aRepositoryThatBorrowsItsObjectsIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aBareRepositoryIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theGitDirectoryIsLocal`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theSharedDirectoryIsLocal`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theWorkTreeIsLocal`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theObjectDirectoriesAreLocalAtEveryLevel`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aPlaceOnTheShareOfTheProjectIsAccepted`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theNumberOfObjectDirectoriesIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aFileThatNamesAPlaceHasALimit`, `minos-integration-git/src/test/java/com/minos/integration/git/DeclaredConfigurationTest.java#anInclusionInASystemDirectoryIsRefused`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aProjectInTheSharedMemoryIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aPathThatGoesBackUpFromNothingIsRefused` | couverte |
| Les fichiers internes d'un dépôt analysé sont ordinaires | 6/6 | V1, V18 | `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#aPackedRepositoryWithEveryIndexIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#anIndexOfTheFirstVersionIsRead`, `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#aLinkedObjectFileIsJudgedByWhereItLeads`, `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#aSpecialFileAmongTheObjectsIsRefused`, `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#theAnalysisRefusesAnIndexThatAnnouncesMoreThanItHolds`, `minos-integration-git/src/test/java/com/minos/integration/git/ObjectFilesTest.java#eachLimitIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#theReferenceHeadNamesIsAnOrdinaryFile`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#headIsAnIdentifierOrAReference`, `minos-integration-git/src/test/java/com/minos/integration/git/RepositoryPlacesTest.java#aRepositoryInTheReftableFormatIsRefused` | couverte |
| Un état du dossier de travail non établi est déclaré | 6/6 | V1, V2 | `minos-integration-git/src/test/java/com/minos/integration/git/WorkTreeStateTest.java#everyKindOfDifferenceIsSeen`, `minos-integration-git/src/test/java/com/minos/integration/git/WorkTreeStateTest.java#eachLimitIsExact`, `minos-integration-git/src/test/java/com/minos/integration/git/WorkTreeStateTest.java#aStateThatIsNotEstablishedIsDeclared`, `minos-integration-git/src/test/java/com/minos/integration/git/WorkTreeStateTest.java#aDifferenceSeenBeforeTheLimitIsStillADifference`, `minos-integration-git/src/test/java/com/minos/integration/git/WorkTreeStateTest.java#aConfiguredFileOutsideTheWorkTreeIsNotRead`, `minos-integration-git/src/test/java/com/minos/integration/git/IndexFileLimitsTest.java#theAnalysisDeclaresAnIndexBeyondTheLimits`, `minos-integration-git/src/test/java/com/minos/integration/git/RemoteMaterializationFilterTest.java#aCheckoutWhoseStateIsNotEstablishedIsRefused` | couverte |
| Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné | 3/3 | V9 | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#anAddressAroundPunctuationOrWithAnUnusualDomainIsMasked`, `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java#aTextWithoutIdentityFormIsUnchanged` | couverte |
| Une entrée .git non reconnue ne laisse pas la place au dépôt parent | 2/2 | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#anUnrecognisedGitEntryBelowARepositoryIsNeverReadAsTheParent`, `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#aProjectBelowTheRepositoryRootIsReportedAsSuch` | couverte |

Le gate `scripts/quality/check-remote-distributed-consistency.py` garde l'ouverture unique du clone distant ; les
autres preuves sont des tests Java, exécutés par les jobs `Verify` de `pr-ci.yml`.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le titre de l'exigence dit « avant toute lecture de son contenu » ; `builder.build()` ouvre le `Repository` avant `requireExpectedOwner`. Aucun index ni statut n'est lu avant le contrôle, et rien n'est exécuté | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#adopt` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |
| E2 | Le contrôle du propriétaire porte aussi sur le répertoire commun d'un worktree lié ; aucun test ne prouve le refus d'un worktree lié dont le répertoire commun appartient à un autre compte | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#adopt` | [Proposition] Test de refus, puis scénario par un changement |
| E3 | Le scénario « Propriétaire illisible » décrit une `IOException` du système de fichiers ; le test l'injecte par le fournisseur de propriétaire attendu | `minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java#anUnreadableOwnerFailsClosedWithADistinctMessage` | [Proposition] Test complémentaire sur `Files.getOwner` en échec |
| E4 | Une configuration de dépôt invalide est refusée (`IOException`), cas fail-closed non spécifié | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#adopt` | [Proposition] Scénario de refus à ajouter par un changement |
| E5 | Un pilote déclaré par le dépôt est neutralisé même si l'utilisateur définit un pilote du même nom | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java#declaredByTheRepository` | [Question] Comportement voulu ? Non spécifié et non testé |
| E6 | L'exigence sur la mesure du budget exclut un chemin absolu du message d'échec ; une erreur d'accès rencontrée par le parcours est relancée telle quelle, avec le chemin du système. Les sorties publiques passent par `PublicErrorMessages.sanitize` | `minos-integration-git/src/main/java/com/minos/integration/git/RemoteCloneBudget.java` (`tolerateVanishedEntry`) | [Question] Donner un message fixe à ces erreurs, ou limiter l'exigence aux refus portant sur la racine |
| E7 | Un processus Windows élevé dont le `MINOS_HOME` est en lecture seule ne connaît pas le propriétaire de ses fichiers sans écrire : `minos_git_activity` refuse, alors que « Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire » (`surfaces-publiques`) demande la même réponse que sur un répertoire inscriptible. Un processus non élevé et Linux répondent. Le runner Windows de la CI est élevé : les tests y attendent le refus et la lecture du jeton, pas la réponse à un compte non élevé, prouvée sur un poste seulement | `minos-integration-git/src/main/java/com/minos/integration/git/ProcessAccount.java#ownerOfNewFiles` | [Proposition] Lire le propriétaire par défaut du jeton quand la baseline Java offrira l'appel natif (`java.lang.foreign`) |

## Questions ouvertes

- `GIT_WORK_TREE` et `GIT_CEILING_DIRECTORIES` ne sont couverts que par construction (aucun `readEnvironment()`) :
  faut-il un test par variable ?
