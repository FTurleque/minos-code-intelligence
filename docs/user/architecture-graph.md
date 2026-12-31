# Visualiser le graphe d'architecture MINOS

Cette page répond à une question unique : **comment voir concrètement le graphe produit par MINOS ?**

> À retenir : MINOS calcule et exporte le graphe, mais **n'ouvre pas aujourd'hui une fenêtre graphique intégrée**. Pour une visualisation graphique, MINOS produit du **Mermaid** ou du **Graphviz DOT**, puis un renderer compatible affiche le résultat.

## Parcours en 30 secondes

Prérequis : le projet doit être enregistré et avoir un snapshot actif.

```powershell
minos.cmd project list
minos.cmd index-status my-project
```

Si le projet n'est pas encore indexé :

```powershell
minos.cmd project add N:\workspace-dev\my-project --name my-project
minos.cmd index my-project
```

### Option A — voir les données du graphe immédiatement

```powershell
minos.cmd architecture my-project --format json
```

La liste des arêtes inter-modules est dans :

```text
moduleDependencies
```

Pour n'afficher que ces arêtes dans PowerShell :

```powershell
minos.cmd architecture my-project --format json |
  ConvertFrom-Json |
  Select-Object -ExpandProperty moduleDependencies
```

### Option B — produire un diagramme Mermaid

```powershell
minos.cmd architecture my-project --format mermaid |
  Set-Content .\architecture.mmd -Encoding utf8
```

Le fichier `architecture.mmd` contient un `flowchart` Mermaid, par exemple :

```mermaid
flowchart LR
  m0["application<br/>app"]
  m1["domain<br/>domain"]
  m0 -->|"37 deps"| m1
```

Ouvrir ensuite `architecture.mmd` dans un renderer compatible Mermaid, ou copier son contenu dans un bloc Mermaid Markdown.

Les noms de module, chemins, nom de projet et identifiant de snapshot viennent des fichiers du dépôt analysé, qui n'est pas de confiance : MINOS y échappe `&`, `<`, `>`, `"` et `|` (entités `&amp;`, `&lt;`, `&gt;`, `&quot;`, `&#124;`) et ne laisse aucune séquence `%%{` ouvrir une directive Mermaid dans les lignes de commentaire. Le seul balisage HTML émis est le saut de ligne `<br/>` des libellés. L'assainissement final de l'affichage reste à la charge du moteur de rendu (niveau de sécurité `strict` conseillé).

### Option C — produire un SVG ou PNG avec Graphviz

MINOS produit d'abord le fichier DOT :

```powershell
minos.cmd architecture my-project --format dot |
  Set-Content .\architecture.dot -Encoding utf8
```

Si la commande Graphviz `dot` est installée :

```powershell
dot -Tsvg .\architecture.dot -o .\architecture.svg
Start-Process .\architecture.svg
```

Pour un PNG :

```powershell
dot -Tpng .\architecture.dot -o .\architecture.png
Start-Process .\architecture.png
```

Graphviz est **optionnel** : MINOS n'en a pas besoin pour calculer le graphe. Il ne sert qu'à transformer le DOT en fichier graphique.

## Que représente exactement le graphe ?

MINOS construit un **graphe orienté de dépendances entre modules** à partir du snapshot actif.

```text
module A ──37 dépendances──> module B
```

signifie que MINOS a agrégé 37 dépendances observées depuis des symboles du module A vers des symboles du module B.

Le rendu Mermaid/DOT utilise directement les arêtes de `ArchitectureDependencyGraph.dependencies()` ; il n'invente pas de liens supplémentaires pour rendre le diagramme plus joli.

Le graphe n'agrège que les relations de dépendance **persistées**. Sur un snapshot SCIP, les références restent des occurrences et ne deviennent pas des arêtes : un graphe peu fourni n'est alors pas une preuve d'absence de couplage. La limitation `OCCURRENCE_REFERENCES_NOT_PROJECTED` est déclarée dans la clé JSON `limitations`, la ligne texte `limitations:`, le commentaire `%% limitation:` (Mermaid) et le commentaire `// limitation:` (DOT). Les commentaires n'ajoutent ni nœud ni arête : le diagramme reste valide.

## JSON : lire précisément les nœuds et les arêtes

Commande :

```powershell
$architecture = minos.cmd architecture my-project --format json | ConvertFrom-Json
```

Informations utiles :

```powershell
# Nombre de modules
$architecture.moduleCount

# Nombre d'arêtes inter-modules agrégées
$architecture.dependencies.moduleEdges

# Modules
$architecture.modules

# Arêtes
$architecture.moduleDependencies
```

Une arête contient notamment :

```json
{
  "sourceModuleId": "<source-module-id>",
  "sourceModuleName": "application",
  "targetModuleId": "<target-module-id>",
  "targetModuleName": "domain",
  "dependencyCount": 37,
  "sourceSymbolCount": 12,
  "targetSymbolCount": 9,
  "nature": "DERIVED",
  "confidence": 1.0
}
```

Les valeurs ci-dessus sont illustratives ; les champs correspondent à la sortie actuelle de `architecture --format json`.

## Gros projet : limiter le graphe à un module et ses voisins

Pour Mermaid ou DOT, `--module` conserve :

- le module demandé ;
- ses voisins directs entrants ;
- ses voisins directs sortants ;
- les arêtes qui relient ce voisinage au module demandé.

Exemple :

```powershell
minos.cmd architecture my-project `
  --module packages/api `
  --format mermaid |
  Set-Content .\architecture-api.mmd -Encoding utf8
```

Le paramètre `--module` accepte :

1. l'identifiant technique du module ;
2. son chemin relatif, par exemple `packages/api` ;
3. son nom, uniquement s'il est unique.

Si plusieurs modules portent le même nom, utiliser l'identifiant ou le chemin relatif.

Pour obtenir le contexte compact d'un seul module en JSON :

```powershell
minos.cmd architecture my-project --module packages/api --format json
```

Attention : `--module ... --format json` renvoie le **contexte compact du module**. Pour récupérer la liste complète `moduleDependencies`, utiliser `architecture my-project --format json` sans `--module`.

## Vérifier des règles d'architecture

`architecture-check` compare ce même graphe à des règles que vous écrivez, et rend un verdict qu'un script peut lire :

```powershell
minos.cmd architecture-check my-project --rules .\architecture-rules.json
```

### Fichier de règles

```json
{
  "version": 1,
  "forbidden": [
    { "from": "packages/api", "to": "packages/db" }
  ],
  "acyclic": true
}
```

| Clé | Valeur |
|---|---|
| `version` | obligatoire, l'entier `1` |
| `forbidden` | facultative : de 1 à 1000 dépendances interdites, chacune avec `from` et `to`, deux modules différents |
| `acyclic` | facultative : `true` interdit les cycles entre modules ; `false` vaut l'absence de la clé |

- **Nom d'un module.** `from` et `to` reprennent exactement le `relativePath` rendu par `architecture --format json`, avec `/` et
  la même casse. Le module racine a un chemin vide : `""`. Une autre écriture (`./packages/api`, `packages\api`, le nom du
  module) est un module inconnu.
- **Format fermé.** Une clé inconnue ou en double, un type faux, une autre version, une liste `forbidden` vide, une règle répétée
  ou un module inconnu du projet : le fichier entier est refusé et l'erreur nomme le défaut. Une faute de frappe ne désactive
  donc jamais une règle en silence.
- **Fichier.** JSON en UTF-8 sans marque d'ordre des octets, 1 Mio au plus, fichier ordinaire : un lien symbolique est refusé.
- **Origine des règles.** MINOS ne lit que le fichier que vous désignez. Il n'en cherche aucun dans le projet analysé, qui
  pourrait sinon s'autoriser lui-même. Si votre fichier de règles est versionné dans ce projet, relisez ses changements comme
  ceux d'un contrôle.

`{"version": 1}` est accepté : rien n'est vérifié, `rulesChecked` vaut `0` et le texte finit par
`verdict: NO_VIOLATION_OBSERVED (no rule checked)`.

### Rapport et code de sortie

```text
rulesChecked: 2
violations: 1
- FORBIDDEN_DEPENDENCY "packages/api" -> "packages/db" dependencies=7 samples=[…]
unassignedDependencies: 0
limitations: [OCCURRENCE_REFERENCES_NOT_PROJECTED]
verdict: VIOLATIONS
```

| Violation | Quand | `modules` |
|---|---|---|
| `FORBIDDEN_DEPENDENCY` | une arête du graphe va de `from` vers `to` | la source, puis la cible |
| `MODULE_CYCLE` | des modules dépendent les uns des autres en boucle ; une violation par groupe de modules qui s'atteignent tous | tous les modules du groupe, triés |

`dependencyCount` compte les dépendances entre ces modules et `sampleDependencyIds` en nomme 5 au plus.

| Code | Sens | Sortie standard |
|---|---|---|
| `0` | aucune violation observée | rapport |
| `1` | au moins une violation | rapport, `verdict` vaut `VIOLATIONS` |
| `1` | règles refusées, projet inconnu ou sans snapshot utilisable | vide ; l'erreur est sur stderr |
| `2` | erreur d'usage, dont `--rules` absent | vide |

### Ce que le verdict ne dit pas

`NO_VIOLATION_OBSERVED` n'est pas une preuve de conformité. Le rapport répète les `limitations` du graphe et
`unassignedDependencyCount`, le nombre de dépendances dont une extrémité n'appartient à aucun module. Avec
`OCCURRENCE_REFERENCES_NOT_PROJECTED`, des références existent dans l'index sans être des arêtes : elles ne sont pas jugées.

Un snapshot dont aucun symbole ne porte de module est refusé, sans verdict, même si `architecture` en rend un graphe. C'est le cas
d'un artefact importé quand la découverte du projet a échoué, ou par une version de MINOS qui n'attribuait pas les modules :
importer l'artefact de nouveau, ou indexer le projet avec `minos index`.

## Rapprocher activité et centralité

`hotspots` met sur une même ligne, pour chaque module, ce qui change et ce dont on dépend :

```powershell
minos.cmd hotspots my-project --days 90
```

```text
historyTruncated: false
filesTruncated: false
modules: 2
- "packages/api" activity(FACTUAL): commitTouches=12 changedFiles=4 lastChangedAt=2026-12-02T08:00:00Z | centrality(DERIVED): incomingModules=3 outgoingModules=0 incomingDependencies=41
- "packages/db" activity(FACTUAL): commitTouches=0 changedFiles=0 lastChangedAt=- | centrality(DERIVED): incomingModules=1 outgoingModules=0 incomingDependencies=7
unassigned: commitTouches=2 changedFiles=1
```

| Valeur | Sens |
|---|---|
| `commitTouches` | nombre de couples commit-fichier : un commit qui modifie trois fichiers du module compte pour 3 |
| `changedFileCount` | fichiers distincts modifiés |
| `incomingModuleCount`, `outgoingModuleCount` | modules qui dépendent de celui-ci, et dont il dépend |
| `incomingDependencyCount` | dépendances qui entrent dans le module, sur les arêtes que `architecture` rend |

- **L'activité n'est pas l'importance.** Un module très modifié n'est ni critique, ni central, ni à refactorer pour autant.
  Chaque rapport porte la limitation `ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE`. Les lignes sont triées par activité,
  puis par chemin ; ce tri ne tient pas compte de la centralité.
- **Rattachement.** Un fichier compte dans le module dont le chemin est son plus long préfixe de répertoires. Un module racine
  (`""`) reçoit ce qu'aucun autre module du projet ne contient.
- **`unassigned`.** Fichiers modifiés qui ne sont dans aucun module. Quand le projet est un sous-répertoire de son dépôt, les
  fichiers du reste du dépôt y sont comptés aussi, et `REPOSITORY_ABOVE_PROJECT_ROOT` le signale ; `--max-commits` et
  `--max-files` portent alors sur tout le dépôt.
- **Chemins de l'historique.** Un fichier supprimé compte à son ancien chemin. Un commit qui renomme un fichier compte au nouveau
  chemin ; les commits antérieurs restent à l'ancien, donc parfois dans un autre module.
- **Troncature.** Avec `historyTruncated` ou `filesTruncated` à `true`, les nombres sont des minorants et une ligne à zéro ne prouve
  pas l'absence de changement. La somme des modules et de `unassigned` reste celle des fichiers comptés. Trois limitations
  signalent de même une activité incomplète : `DIFF_SCAN_TRUNCATED` (un commit trop grand pour être lu en entier),
  `PATHS_TRUNCATED` (un chemin trop long n'est pas compté ; il peut aussi s'agir des seuls chemins rendus par commit, que
  `hotspots` n'affiche pas) et `FILE_TRACKING_TRUNCATED` (plus assez de place pour suivre d'autres fichiers ; il peut aussi
  s'agir du seul décompte des auteurs).
- **`NO_MODULE_IN_SNAPSHOT`.** Aucun symbole du snapshot ne porte de module : la liste est vide et toute l'activité est dans
  `unassigned`, même si `architecture` rend un graphe. C'est le cas d'un artefact importé quand la découverte du projet a échoué, ou
  par une version de MINOS qui n'attribuait pas les modules : importer l'artefact de nouveau, ou indexer avec `minos index`.

## Lire la santé d'un dépôt

`health` réunit sur une page les cycles entre modules, les dépendances interdites observées, les modules les plus modifiés et, sur
demande, l'écart entre les fichiers et l'index :

```powershell
minos.cmd health my-project --rules .\architecture-rules.json --freshness
```

```text
project: 7d1c2a52-…
snapshot: "s-20261230"
architecture:
  cycles: 1 observed
  - "packages/api", "packages/db" dependencies=9
  forbiddenRulesChecked: 1
  forbiddenDependencies: 0 observed
  unassignedDependencies: 0
  limitations: [OCCURRENCE_REFERENCES_NOT_PROJECTED]
activity:
  days: 30
  historyTruncated: false
  filesTruncated: false
  modules: 1 listed of 1 changed (2 in the project)
  - "packages/api" activity(FACTUAL): commitTouches=12 changedFiles=4 lastChangedAt=2026-12-02T08:00:00Z | centrality(DERIVED): incomingModules=1 outgoingModules=1 incomingDependencies=2
  unassigned: commitTouches=2 changedFiles=1
  limitations: [ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE, OCCURRENCE_REFERENCES_NOT_PROJECTED]
freshness:
  snapshot: "s-20261230"
  stale: true
  files: added=0 modified=1 removed=0
  limitations: [FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO]
```

- **Des faits, pas une note.** Le rapport ne donne ni score, ni rang, ni verdict. `0 observed` n'est pas une preuve : les
  `limitations` disent ce que chaque section ne voit pas.
- **Code de sortie.** `0` dès que le rapport est rendu, même avec un cycle ou une règle non tenue. Pour faire échouer un script,
  employer [`architecture-check`](#vérifier-des-règles-darchitecture).
- **Règles.** Les cycles sont cherchés sans fichier. `--rules` prend le même fichier que `architecture-check`, avec les mêmes refus ;
  sa clé `acyclic` est sans effet ici. Sans dépendance interdite à chercher, donc sans `--rules` ou avec un
  fichier qui n'en nomme aucune, le texte dit `forbiddenRulesChecked: 0 (no forbidden dependency was given)`.
- **Modules.** Les dix plus modifiés, parmi ceux qui ont changé. `changedModuleCount` compte ceux qui ont changé et
  `moduleCount` tous les modules du projet ; `hotspots` donne la liste entière. Les nombres se lisent comme ceux de
  [`hotspots`](#rapprocher-activité-et-centralité).
- **Activité incomplète.** Quand une partie de l'activité est laissée de côté, le texte dit `of at least N changed` et le JSON
  `"changedModuleCountIsLowerBound": true` : d'autres modules ont pu changer sans être ni comptés ni listés, et l'ordre de la liste
  n'est pas garanti. C'est le cas avec `historyTruncated` ou `filesTruncated` à `true`, et avec les trois limitations citées pour
  `hotspots`. `health` lit au plus 500 commits et 500 fichiers ; `hotspots --max-commits` et `--max-files` vont plus loin.
- **Un seul index.** Les cycles, les règles et la répartition par module viennent d'une seule lecture de l'index, que `snapshotId`
  nomme.

Une section qui ne peut pas être calculée le dit, et les autres sont rendues :

| Raison | Section | Sens |
|---|---|---|
| `NO_MODULE_IN_SNAPSHOT` | `architecture` | aucun symbole de l'index ne porte de module ; les règles ne sont pas évaluées |
| `NOT_A_GIT_REPOSITORY` | `activity` | le projet n'est dans aucun dépôt Git |
| `GIT_ACTIVITY_REFUSED` | `activity` | l'historique n'a pas pu être lu, par exemple un dépôt d'un autre propriétaire, au format SHA-256, ou dont l'entrée `.git` est illisible ou altérée ; `minos.cmd hotspots my-project` nomme la cause |
| `NOT_REQUESTED` | `freshness` | `--freshness` n'a pas été donné |
| `SNAPSHOT_CHANGED` | `freshness` | un autre index est devenu actif pendant la commande : la relancer |
| `NO_FINGERPRINT_BASELINE` | `freshness` | aucune empreinte des fichiers n'a été gardée pour cet index, par exemple après un import SCIP |
| `FINGERPRINT_BASELINE_UNREADABLE` | `freshness` | l'empreinte gardée pour cet index est illisible |
| `PROJECT_TREE_UNREADABLE` | `freshness` | un fichier du projet ne se lit pas, par exemple verrouillé par un autre programme ou sans droit de lecture, ou le projet dépasse les limites de lecture : libérer le fichier ou l'exclure par `.minosignore`, puis relancer |
| `NO_ACTIVE_SNAPSHOT`, `PROJECT_ROOT_UNAVAILABLE` | `freshness` | l'index ou le dossier du projet a disparu pendant la commande |

Un projet inconnu, jamais indexé ou dont le dossier est absent au départ n'a pas de page : la commande sort avec le code `1` et dit
pourquoi. C'est aussi le cas quand le stockage de MINOS ne se lit pas.

## Avec Copilot, Claude ou Codex via MCP

Le serveur MCP MINOS expose :

```text
minos_architecture_graph
```

Arguments :

```text
project  obligatoire
module   optionnel
format   json | mermaid | dot
```

Exemples de demandes à un agent :

```text
Utilise minos_architecture_graph sur le projet my-project au format json et explique les dépendances entre modules.
```

```text
Utilise minos_architecture_graph sur le projet my-project au format mermaid et renvoie le diagramme.
```

```text
Utilise minos_architecture_graph sur le projet my-project, module packages/api, au format mermaid.
```

Le tool MCP renvoie la représentation demandée. L'affichage graphique automatique du Mermaid/DOT dépend ensuite des capacités du client MCP utilisé ; la source du graphe reste toujours disponible.

## Le graphe est vide : diagnostic rapide

### 1. Vérifier que le projet existe

```powershell
minos.cmd project list --format json
```

### 2. Vérifier qu'un snapshot actif existe

```powershell
minos.cmd index-status my-project --format json
```

La commande `architecture` nécessite un snapshot actif. Si le projet n'en possède pas encore :

```powershell
minos.cmd index my-project
```

### 3. Vérifier le nombre d'arêtes

```powershell
$architecture = minos.cmd architecture my-project --format json | ConvertFrom-Json
$architecture.moduleCount
$architecture.dependencies.moduleEdges
$architecture.moduleDependencies.Count
```

Si `moduleEdges` vaut `0`, MINOS n'a aucune arête **inter-module** à dessiner dans le snapshot actif. Ce n'est pas une erreur du renderer Mermaid/DOT.

Un projet mono-module peut donc produire un diagramme avec un nœud mais aucune flèche.

### 4. Vérifier les modules découverts

```powershell
$architecture.modules |
  Select-Object id, name, relativePath, symbolCount
```

Cela permet aussi de récupérer la valeur exacte à fournir à `--module`.

## Résumé des formats

| Besoin | Commande |
|---|---|
| Lire l'architecture dans le terminal | `minos.cmd architecture my-project --format text` |
| Exploiter nœuds/arêtes par script | `minos.cmd architecture my-project --format json` |
| Produire un diagramme Mermaid | `minos.cmd architecture my-project --format mermaid` |
| Produire un fichier Graphviz | `minos.cmd architecture my-project --format dot` |
| Vérifier des dépendances interdites et les cycles | `minos.cmd architecture-check my-project --rules <fichier>` |
| Rapprocher activité Git et centralité par module | `minos.cmd hotspots my-project` |
| Lire cycles, règles, activité et fraîcheur sur une page | `minos.cmd health my-project` |
| Limiter Mermaid/DOT à un voisinage | `--module <id|chemin|nom-unique>` |
| Interroger depuis un agent MCP | `minos_architecture_graph` |

## Références liées

- [Guide utilisateur](README.md)
- [Référence CLI](cli.md)
- [Installation PROD Windows](production-installation.md)
- [MCP natif](mcp.md)
- [API Java locale](java-api.md)
