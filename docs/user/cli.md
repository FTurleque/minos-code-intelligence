# Référence CLI MINOS

Le launcher stable est `com.minos.cli.MinosLauncher`.

Installation native Windows :

```powershell
minos.cmd <commande>
```

Checkout source sur la ligne de maintenance courante :

```powershell
java -jar .\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar <commande>
```

`--help` reste la source de vérité exécutable. Les commandes d'aide n'ont pas besoin d'initialiser un projet MINOS pour afficher leur syntaxe : `--help` est reconnu à n'importe quelle position après le nom d'une commande (`minos find-symbol p S --limit 5 --help`), et ni l'aide ni une erreur d'usage (code 2) n'ouvrent `MINOS_HOME`. Une commande n'ouvre `MINOS_HOME` qu'une fois ses arguments compris, et ne construit que ce dont elle a besoin : une commande de lecture ne crée pas de répertoire d'indexation distante dans `MINOS_HOME`.

## Version

```text
minos --version
```

Dans un artefact packagé, la version provient du manifest du JAR afin d'être identique à la release construite avec `-Drevision=<version>`.

Version de développement courante :

```text
1.4.0-SNAPSHOT
```

## Échec interne d'une commande

Une exception imprévue d'une commande rend la ligne `error: <label> failed: <message public>` et le code `1`. Avec
`MINOS_DIAGNOSTIC_LOG=enabled`, une ligne `diagnostic reference: <référence>` suit sur stderr et la pile est écrite dans
`MINOS_HOME/logs/internal-failures/` ; sans ce réglage, la sortie est identique. Un projet inconnu, un registre illisible,
un refus de mémoire et une erreur d'usage (code `2`, ou code `1` quand elle n'apparaît qu'à l'exécution, comme un fichier de
règles d'architecture refusé) ne sont pas tracés. Voir
[Diagnostiquer un échec interne](diagnostic-d-un-echec-interne.md).

## Formats de sortie

La plupart des commandes qui acceptent `--format` proposent deux représentations du même résultat métier :

- `text` : sortie compacte destinée au terminal ;
- `json` : sortie structurée destinée aux scripts et intégrations.

```text
--format <text|json>
```

En `text`, une valeur lue dans un dépôt (chemin, branche, module, symbole) ne peut pas agir sur le terminal : un caractère
de contrôle, de formatage ou de séparation de ligne y est écrit `_`, ou sous sa forme échappée (`\uXXXX`, `\n`) quand la
valeur est entre guillemets. Un chemin ordinaire s'affiche à l'identique. `json` garde toujours la valeur d'origine.

La commande `architecture` ajoute :

```text
--format <text|json|mermaid|dot>
```

- `mermaid` : graphe `flowchart` ;
- `dot` : graphe Graphviz DOT.

## Administration des projets

```text
project add <path> [--name <name>] [--format <text|json>]
project list [--format <text|json>]
project inspect <project> [--format <text|json>]
inspect <project> [--format <text|json>]
index-status <project> [--format <text|json>]
```

`project inspect` et `inspect` exposent les faits de découverte : langages, systèmes de build, modules et état d'indexation.

Les lectures d'état (`index-status`, `inspect`, `project list`, outils MCP `minos_projects`, `minos_index_status` et `minos_project_structure`) ne prennent aucun bail et n'écrivent rien : pendant une indexation elles répondent immédiatement avec le dernier état publié par le run (`INDEXING` tant que le run n'a pas publié sa fin) au lieu d'attendre le bail d'indexation puis d'échouer. Le snapshot actif rapporté est toujours l'autoritaire ; l'état publié peut avoir un court retard sur lui, et c'est le prochain run qui le répare.

`project list` isole les entrées abîmées : un fichier du registre illisible (date ou identifiant invalides, fichier tronqué, entrée remplacée par un répertoire), un historique d'indexation abîmé ou un répertoire illisible sous la racine d'un projet dégradent **ce** projet et pas l'inventaire. Le projet concerné reste une ligne de la liste, à l'état `UNREADABLE` (`-` pour son nom et sa racine quand c'est le registre lui-même qui est illisible), et la commande **sort avec le code 3** au lieu de 0. En texte, les lignes sont suivies d'un pied `degraded: <N>` puis d'une ligne `  <entrée>: <raison>` par entrée dégradée ; en JSON, les clés `degradedCount` et `degraded` (`[{"entry": …, "reason": …}]`) suivent `count` et `projects`. `count` compte toutes les lignes, dégradées comprises. Un avertissement `warning: project inventory is partial: <N> of <total> entries are degraded` est écrit sur la sortie d'erreur. Les raisons ne portent aucun chemin absolu ; `minos inspect <identifiant>` sur le projet concerné donne l'erreur complète. Sans entrée dégradée, la sortie et le code 0 sont inchangés, sans aucune de ces clés. Un registre qui ne peut pas être listé du tout (le répertoire `registry/projects` lui-même est illisible) échoue en bloc avec le code 1 : il n'y a alors rien à rapporter entrée par entrée.

`project add` reste stricte (code 1) tant qu'une entrée du registre est illisible : elle ne peut pas prouver qu'elle n'écrase pas l'entrée abîmée, et le dit (`N registry entries are unreadable, so the uniqueness of the registration cannot be guaranteed`). La résolution **par nom** de `inspect`, `project inspect` et `index-status` répond avec ce qu'elle a lu mais sort `3` (voir [Codes de sortie](#codes-de-sortie)) ; les autres commandes qui prennent un projet par nom restent strictes (code 1, `use its UUID`). Adresser un projet sain par son identifiant reste toujours possible.

Le catalogue provider courant couvre Java/Kotlin, TypeScript, Python, C/C++, C#, Go et Rust selon les profils et plateformes explicitement qualifiés. Une détection de langage/build ne vaut jamais preuve qu'un provider donné offre toutes les capabilities avancées.

## Diagnostic runtime

```text
doctor [--format <text|json>]
tools list [--format <text|json>]
tools verify [--format <text|json>]
tools install <provider> [--format <text|json>]
providers [provider-id] [--format <text|json>]
```

### `doctor`

`doctor` vérifie l'environnement MINOS et les runtimes nécessaires au parcours demandé.

Il distingue notamment :

- le runtime Java **embarqué** utilisé pour exécuter MINOS ;
- les toolchains du projet analysé ;
- les providers gérés ;
- Docker, qui reste optionnel ;
- les actions nécessaires pour rendre un provider utilisable ;
- la sandbox worker (section `workerSandbox`, texte et JSON) : backend retenu pour les providers locaux gérés, disponibilité de l'indexation distante de code non fiable (`remoteIndexing: AVAILABLE|UNAVAILABLE`) et, si elle est indisponible, la **cause** — `NO_OS_BACKEND_AVAILABLE` (prérequis opérateur manquant, nommé par code) ou `REJECTED_BY_DECISION` (backend OS écarté, dimensions non OS-enforced, décision `ADR 0041`). Cette section ne contient jamais de chemin. Une indexation distante indisponible ne change pas le verdict `READY` : ce n'est pas une action requise.
- sous Windows seulement, la voie WSL2 de l'indexation Java (section `wslJava`, texte et JSON, absente sous Linux) : distribution WSL par défaut (`null` ou `NONE` si aucune n'est trouvée) puis, pour chaque prérequis (`wsl-version`, `systemd`, `cgroup-delegation`, `bubblewrap`, `minos-jvm`, `maven`, `project-jdk`, `maven-repository`), un état `OK`, `MISSING` ou `UNKNOWN` et, s'il n'est pas `OK`, l'action attendue. La sonde ne lance ni Maven ni provider, mais elle démarre la distribution par défaut : sous Windows, `doctor` peut donc attendre ce démarrage (délais bornés : 30 s pour lister les distributions, 90 s pour les contrôles dans la distribution) ; les trois derniers contrôles sont faits dans la distribution par le jar de l'installation (délai borné : 90 s), et restent `UNKNOWN` si le jar ne répond pas. La voie est facultative : la section ne change pas le verdict et ne contient jamais de chemin.
- les runs d'indexation interrompus que `minos index` peut reprendre (section `resumableRuns` en JSON, une ligne `resumableRun[<run>]` par projet en texte), absente si aucun projet n'en offre. En JSON, chaque entrée porte `projectId`, `projectName` et les champs de reprise de `index-status` : `resumableRunId`, `resumableRunPhase`, `resumableCheckpointAgeSeconds`, `resumableTargets`. Un run à reprendre ne change pas le verdict. Un projet dont l'état est illisible est compté dans un avertissement sur stderr (`warning: resumable runs could not be read for N project(s)`).
- l'ouverture du stockage (section `storage`, texte et JSON) : `AVAILABLE`, ou `UNAVAILABLE` avec un code de cause.

Quand le stockage ne s'ouvre pas, `doctor` rend quand même son rapport : les sections qui lisent le stockage, `providers` et `resumableRuns`, ne sont pas inspectées et sont nommées comme telles, les autres sont inchangées, le verdict est `ACTION_REQUIRED` et le code de sortie 1.

```text
storage: UNAVAILABLE (POSTGRES_UNREACHABLE)
providers: NOT_INSPECTED (storage unavailable)
resumableRuns: NOT_INSPECTED (storage unavailable)
verdict: ACTION_REQUIRED
```

En JSON, `storage` vaut `{"state":"AVAILABLE"}` ou `{"state":"UNAVAILABLE","cause":"<code>"}`. La clé `notInspected`, présente seulement dans le second cas, liste les sections non inspectées ; `providers` est alors une liste vide, qui ne signifie pas « aucun provider ». Le code est l'un des codes `POSTGRES_*`, ou `STORAGE_OPEN_FAILED` pour un échec sans code : son message est alors écrit sur stderr (`warning: storage could not be opened: …`). Causes et remèdes : [Le stockage ne s'ouvre pas](troubleshooting.md#le-stockage-ne-souvre-pas).

Les autres commandes qui ouvrent le stockage sortent en code 1, sans rien écrire sur stdout, sur une ligne qui renvoie à `doctor` : ``error: MINOS bootstrap failed: <message>; run `minos doctor` ``.

Le verdict de `doctor` (`READY` ou `ACTION_REQUIRED`, code 0 ou 1), stockage ouvert, est le même que celui de `minos tools verify` : un provider requis qui n'est ni `READY` ni `UNSUPPORTED_BY_BACKEND` bloque ; `UNSUPPORTED_BY_BACKEND` (capacité volontairement absente du backend sélectionné, par exemple le plan Docker) est affiché tel quel, jamais présenté comme `READY`, mais ne rend pas l'installation « action requise » ([disposition des sandboxes](../developer/remote-worker-sandbox-disposition.md)).

Le runtime Windows packagé est aussi contrôlé à la construction par `jdeps`, `java --list-modules` et un vrai handshake MCP. Le fait que `doctor` ou `--version` fonctionne ne remplace donc pas les gates spécifiques du binaire de release.

### `tools`

```powershell
minos.cmd tools list
minos.cmd tools verify
minos.cmd tools install scip-typescript
minos.cmd tools install scip-python
```

Dans la distribution Windows complète, `scip-java` et `scip-typescript` sont embarqués : `tools list`, `tools verify`, `doctor` et `index` les amorcent sous `MINOS_HOME\tools` sans réseau, après vérification de leur SHA-256, et `tools install` d'un outil livré ne télécharge rien de nouveau (il réutilise la charge embarquée si elle est saine ; des versions plus récentes viennent avec un MINOS plus récent). Pour les autres providers, ou avec le ZIP lite, `tools install` télécharge le provider et ses dépendances (artefacts épinglés, SHA-256 vérifié) et nécessite un accès réseau ; `MINOS_TOOLS_OFFLINE=1` interdit le téléchargement des artefacts épinglés ; il ne couvre pas les résolutions faites par npm, Coursier et `go install`. Sous Windows natif, `tools install scip-java` est refusé (code 1) avant tout téléchargement : un projet Java s'indexe par `minos index <projet> --via-wsl` ([§2 ter](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)). Un diagnostic `tools origin: <composant>=embedded|downloaded` dit d'où vient chaque outil, et un diagnostic `machine prerequisite (not shipped by MINOS): …` nomme une dépendance externe manquante (JDK du projet, Git Bash, Go…) : MINOS embarque ses indexeurs, jamais la toolchain du projet analysé. Voir [l'installation de production](production-installation.md), §2 bis.

Les providers installables restent sous `MINOS_HOME\tools` lorsque le contrat du provider le prévoit.

### `providers`

```powershell
minos.cmd providers
minos.cmd providers scip-java
minos.cmd providers scip-go --format json
```

La vue expose notamment :

```text
id
version
languages
buildSystems
capabilities
conformanceScorePercent
limitations
runtimeState
runtimeDiagnostics
```

Les capabilities ont une disposition explicite. Une capacité absente n'est jamais interprétée comme supportée.

## Indexation autonome

```text
index <project> [options]
```

Options structurantes :

```text
--provider <id>       override de négociation
--force-full          exécution FULL explicite
--dry-run             calculer le plan sans lancer le provider (n'écrit rien dans MINOS_HOME)
--no-resume           ne rouvre jamais un run interrompu : le supplante et lance un index complet (implique --force-full)
--resume-only         échoue sans créer de run si aucun run interrompu ne peut être repris
--via-wsl             Windows : exécuter scip-java dans une distribution WSL2 (les autres providers restent natifs)
--wsl-distro <nom>    avec --via-wsl : distribution WSL à utiliser (défaut : la distribution WSL par défaut)
--format <text|json>
```

`--via-wsl` est une erreur d'usage (code 2) hors Windows, avec `--scip` ou avec `--dry-run`, et `--wsl-distro` sans `--via-wsl` aussi ; une installation qui n'offre pas la voie (lancée hors d'un setup ou d'un ZIP) la refuse. Prérequis de la distribution : [installation, §2 ter](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2).

Un run interrompu (arrêt brutal, redémarrage) est repris par défaut ; `minos index-status <projet>` indique le run reprenable et `minos doctor` liste ceux de tous les projets. `--dry-run` n'exécute rien : le combiner avec `--no-resume` ou `--resume-only` est une erreur d'usage (code 2).

Exemples :

```powershell
minos.cmd index nexus --dry-run
minos.cmd index nexus
minos.cmd index nexus --force-full --format json
```

Le plan expose les providers retenus, leurs runtimes, la portée (`NONE`, `INCREMENTAL`, `FULL`) et les raisons.

Quand la baseline d'empreinte active ne peut pas être lue, le plan est `FULL` et le résultat de l'exécution porte le diagnostic `active fingerprint baseline unreadable; a full indexing was required` (sans chemin ni cause). Un échec de publication de l'empreinte après un run réussi reste une erreur de la commande.

Une capacité incrémentale n'est utilisée que si le provider la déclare explicitement et si la planification MINOS l'autorise.

### Provider explicite

Pour diagnostic ou lorsqu'un projet possède plusieurs candidats :

```powershell
minos.cmd index my-project --provider scip-go --force-full --format json
```

L'override ne change ni les capacités réelles ni les limitations déclarées du provider.

## Import SCIP manuel

L'import manuel reste disponible pour diagnostic/fallback :

```text
import-scip <project> --file <index.scip> --provider <id> [options]
```

Options :

```text
--provider-version <version>
--module <module>
--snapshot <id>
--format <text|json>
```

Préférer `import-scip` au parcours historique `index --scip` lorsqu'un fichier SCIP externe doit être fourni explicitement.

Sans `--module`, chaque symbole local reçoit le module découvert qui contient son fichier, comme avec `minos index`. Un symbole
externe ou hors de tout module reste sans module. Avec `--module`, la valeur donnée vaut pour tous les symboles et rien n'est
découvert. Si la découverte du projet échoue, l'import réussit sans module et son `diagnostic` le dit
(`modules were not assigned to the imported symbols`).

Sans `--snapshot`, l'identifiant dépend de l'artefact et de ce que MINOS y ajoute (module imposé, provider et version, modules
découverts). Réimporter le même artefact dans le même état garde l'identifiant ; un autre découpage en modules en donne un
nouveau. Un identifiant donné par `--snapshot` et déjà pris par un autre contenu est refusé avec le stockage PostgreSQL.

## Recherche contextuelle

```text
search <project> <query> [options]
```

Options principales :

```text
--qualified-name <name>
--kind <kind>
--module <module>
--limit <1..20>
--depth <0..3>
--usages <0..50>
--relationships <0..50>
--context-lines <0..50>
--max-tokens <count>
--no-source
--format <text|json>
```

Exemple :

```powershell
minos.cmd search my-project GreetingPort --format json
```

## Symboles et sources

```text
find-symbol <project> <symbol> [options]
get-source <project> <file-id> [--format <text|json>]
find-usages <project> <symbol-id> [--limit <count>] [--format <text|json>]
```

Exemple :

```powershell
$symbols = minos.cmd find-symbol my-project GreetingService --format json | ConvertFrom-Json
$symbolId = $symbols.symbols[0].id
minos.cmd find-usages my-project $symbolId --format json
```

## Relations

```text
find-implementations <project> <symbol-id>
find-callers <project> <symbol-id>
find-callees <project> <symbol-id>
dependencies <project> <symbol-id>
dependents <project> <symbol-id>
related-tests <project> <symbol-id>
```

Une liste vide signifie qu'aucune relation correspondante n'est présente dans le snapshot observé ; elle ne prouve pas une absence runtime. Le profil provider indique séparément les capacités réellement supportées.

Une liste vide n'est donc pas une réponse « rien n'appelle ce symbole » quand le snapshot ne contient pas ce genre de relation. `find-callers`, `find-callees`, `dependencies` et `dependents` ajoutent alors une clé JSON `limitations` (dernière clé) et une ligne texte `limitations: [...]` :

| Limitation | Quand | Sens |
|---|---|---|
| `CALL_RELATIONS_NOT_PRODUCED` | `find-callers`, `find-callees` sur un snapshot sans aucune relation `CALLS` | aucun producteur d'appels n'a alimenté ce snapshot ; l'absence d'appelants ne prouve rien |
| `OCCURRENCE_REFERENCES_NOT_PROJECTED` | `dependencies`, `dependents` sur un snapshot qui contient des références résolues par occurrence | les références existent comme occurrences (`find-usages`) mais ne sont pas projetées en relations de dépendance |

`find-implementations` et `related-tests` gardent leur sortie historique.

Les preuves d'une relation `related-tests` sont bornées depuis les indexations postérieures à AUD-PERF-09 : au plus 5 emplacements par type de preuve (les premiers dans l'ordre fichier, ligne, colonne) ; au-delà, une preuve de synthèse du même type, sans emplacement, annonce le nombre d'emplacements omis (description `…: N additional locations omitted`). La confiance, l'ordre et l'ensemble des tests liés n'en dépendent pas ; un snapshot antérieur reste lu tel quel, preuves complètes.

## Architecture et graphe

```text
architecture <project> [--module <module>] [--format <text|json|mermaid|dot>]
```

MINOS dérive un graphe orienté de dépendances inter-modules à partir du snapshot actif.

### JSON

```powershell
$architecture = minos.cmd architecture my-project --format json | ConvertFrom-Json
$architecture.moduleDependencies
```

### Mermaid

```powershell
minos.cmd architecture my-project --format mermaid |
  Set-Content .\architecture.mmd -Encoding utf8
```

### Graphviz DOT

```powershell
minos.cmd architecture my-project --format dot |
  Set-Content .\architecture.dot -Encoding utf8
```

Avec `--module`, les formats graphiques bornent la vue au module choisi et à ses voisins directs.

## Règles d'architecture

```text
architecture-check <project> --rules <file> [--format <text|json>]
```

`architecture-check` compare le graphe de modules du snapshot actif aux règles du fichier désigné par `--rules` : dépendances interdites et absence de cycle. Le format du fichier, le rapport et le sens du verdict sont décrits dans [Vérifier des règles d'architecture](architecture-graph.md#vérifier-des-règles-darchitecture).

Clés du JSON : `projectId`, `snapshotId`, `rulesChecked`, `violations` (`type`, `modules`, `dependencyCount`, `sampleDependencyIds`), `unassignedDependencyCount`, `limitations`, `verdict` (`VIOLATIONS` ou `NO_VIOLATION_OBSERVED`). `dependencyCount` compte toutes les dépendances d'une violation ; `sampleDependencyIds` en nomme cinq au plus.

Codes de sortie : `0` sans violation observée ; `1` avec au moins une violation, le rapport étant alors sur la sortie standard, ou en cas d'échec, sortie standard vide ; `2` sans `--rules`. Aucune violation observée ne prouve pas la conformité. `architecture` ne juge rien et garde son code `0`.

## Activité et centralité par module

```text
hotspots <project> [--days <1..3650>] [--max-commits <1..10000>] [--max-files <1..10000>] [--format <text|json>]
```

`hotspots` rend une ligne par module du projet : combien de fois ses fichiers ont changé dans l'historique Git, et combien les autres modules dépendent de lui. Les deux signaux restent séparés ; aucun score ne les combine. La lecture du rapport est décrite dans [Rapprocher activité et centralité](architecture-graph.md#rapprocher-activité-et-centralité).

Défauts : 30 jours, 500 commits, 500 fichiers, comme `git-activity`.

Clés du JSON : `projectId`, `snapshotId`, `query` (`since`, `maxCommits`, `maxFiles`), `historyTruncated`, `filesTruncated`, `modules` (`module`, `relativePath`, `commitTouches`, `changedFileCount`, `lastChangedAt`, `incomingModuleCount`, `outgoingModuleCount`, `incomingDependencyCount`, `activityNature`, `centralityNature`), `unassigned` (`commitTouches`, `changedFileCount`), `limitations`. `lastChangedAt` est `null` pour un module sans changement dans la fenêtre.

Codes de sortie : `0` avec le rapport ; `1` pour un projet inconnu, sans snapshot actif ou hors d'un dépôt Git lisible, par exemple au [format SHA-256](#activité-git) ; `2` pour une erreur d'usage. Aucun nom ni adresse d'auteur n'est rendu, et aucune option ne les demande.

## Santé d'un dépôt

```text
health <project> [--rules <file>] [--freshness] [--days <1..3650>] [--format <text|json>]
```

`health` réunit sur une page les cycles entre modules, les dépendances interdites observées, les dix modules les plus modifiés au plus et, avec `--freshness`, l'écart entre les fichiers et l'index. Ce sont des faits côte à côte, sans note ni verdict. La lecture du rapport et les raisons d'une section indisponible sont décrites dans [Lire la santé d'un dépôt](architecture-graph.md#lire-la-santé-dun-dépôt).

- **`--rules`.** Même fichier que `architecture-check`. Les cycles sont cherchés sans lui.
- **`--freshness`.** Lit tous les fichiers du projet, comme [`minos_snapshot_freshness`](mcp.md) : de quelques secondes à quelques dizaines de secondes sous Windows sur quelques milliers de fichiers.
- **`--days`.** 30 jours par défaut ; au plus 500 commits et 500 fichiers sont lus.

Clés du JSON : `projectId`, `snapshotId`, puis `architecture`, `activity` et `freshness`. Chaque section porte `available` ; à `false`, elle n'a que `reason` ; à `true`, ses champs et `limitations`.

| Section | Champs |
|---|---|
| `architecture` | `cycles` et `forbiddenDependencies` (`modules`, `dependencyCount`, `sampleDependencyIds`), `forbiddenRulesChecked`, `unassignedDependencyCount` |
| `activity` | `days`, `historyTruncated`, `filesTruncated`, `moduleCount`, `changedModuleCount`, `changedModuleCountIsLowerBound`, `modules` et `unassigned` (mêmes clés que `hotspots`) |
| `freshness` | `snapshotId`, `stale`, `addedCount`, `modifiedCount`, `removedCount` |

Codes de sortie : `0` dès que le rapport est rendu, même avec un cycle, une règle non tenue ou une section indisponible ; `1` pour un projet inconnu, sans snapshot actif, un fichier de règles invalide ou un stockage illisible ; `2` pour une erreur d'usage. Pour faire échouer une CI, employer [`architecture-check`](#règles-darchitecture). Pour vérifier l'installation de MINOS et non un projet, employer `doctor`.

## Impact

```text
impact <project> <symbol-id> [--depth <1..32>] [--limit <1..10000>] [--format <text|json>]
```

L'impact reste une estimation potentielle fondée sur le graphe observé et les capabilities réellement disponibles.

Un impact vide n'est pas une preuve d'absence d'impact. Sur un snapshot SCIP, les références restent des occurrences : le rapport déclare `OCCURRENCE_REFERENCES_NOT_PROJECTED` parmi ses `limitations`, après les trois limitations de base (`DYNAMIC_DISPATCH_NOT_PROVEN`, `REFLECTION_NOT_PROVEN`, `RUNTIME_CONFIGURATION_NOT_PROVEN`). La même limitation est portée par `architecture` (clé JSON `limitations`, ligne texte, commentaire `%% limitation:` en Mermaid et `// limitation:` en DOT) : le graphe agrège les dépendances persistées, pas les occurrences.

## Impact de fichiers modifiés

```text
change-impact <project> [--files <id[,id...]>] [--depth <1..32>] [--limit <1..10000>] [--format <text|json>]
```

`change-impact` répond en un appel à « que peut toucher ce changement, et quels tests lancer ». Il part des symboles que le snapshot actif situe dans les fichiers donnés, et rend les symboles potentiellement impactés et les tests liés à ces fichiers.

- **Fichiers.** `--files` prend de 1 à 500 chemins séparés par des virgules, relatifs à la racine du projet et écrits avec `/`, comme les `fileId` des autres commandes. Un fichier dont le nom contient une virgule se passe par le tool MCP `minos_change_impact`. Aucun fichier de la liste n'est ouvert.
- **Sans `--files`.** L'analyse porte sur les fichiers modifiés ou supprimés depuis l'indexation du snapshot actif ; les fichiers ajoutés sont listés dans `filesWithoutSymbols`. La commande lit et hache alors **tout l'arbre du projet** : de quelques secondes à quelques dizaines de secondes sous Windows pour quelques milliers de fichiers (mesure : « Coût » de `minos_snapshot_freshness`, dans [Serveur MCP](mcp.md#catalogue-des-tools)). Avec `--files`, l'arbre n'est pas lu.
- **Granularité.** Tous les symboles d'un fichier donné sont pris comme modifiés, même si une seule ligne a changé : le résultat surestime l'impact. Chaque réponse le déclare (`ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED`), avec les limitations de `impact`.
- **Tests liés.** `relatedTests` nomme une seule fois chaque test lié à un symbole des fichiers donnés, avec sa relation la mieux prouvée. Cette liste ne remplace pas la suite de tests : elle dépend des relations que l'index contient.
- **Bornes.** L'analyse part de 1000 symboles au plus ; `--limit` borne les symboles impactés et, séparément, les tests liés. `truncated` vaut `true` quand une borne a coupé la réponse (fichiers, symboles de départ, profondeur, impactés ou tests), et `limitations` nomme laquelle.

Pour les fichiers d'une branche, depuis la racine du projet :

```powershell
$files = (git -c core.quotePath=false diff --name-only --relative main...HEAD) -join ','
minos.cmd change-impact my-project --files $files --format json
```

Sous Windows, `minos.cmd` hérite de la limite de 8 191 caractères par ligne de `cmd.exe` : au-delà, passer la liste par le tool MCP `minos_change_impact`.

Codes de sortie : `0`, même quand rien n'a changé ; `2` pour une liste vide, plus de 500 fichiers ou une valeur hors borne. Un snapshot sans empreinte de référence (artefact importé, ou fichier modifié pendant l'indexation) ne permet pas de savoir ce qui a changé : sans `--files`, la commande sort en `1` et demande la liste.

## Comparer deux index

```text
compare <project> [--from <snapshot>] [--limit <1..1000>] [--format <text|json>]
```

`compare` montre ce qui a changé entre un ancien index du projet et l'index actif : les symboles ajoutés, retirés, passés dans un autre fichier (`moved`) ou dont la signature a changé, et les fichiers modifiés. La commande ne relance aucune indexation et n'écrit rien.

```powershell
minos.cmd compare my-project
minos.cmd compare my-project --from <snapshot> --format json
```

- **Quel ancien index.** MINOS garde l'index actif et les deux précédents. Sans `--from`, la commande prend le plus récent des deux. Chaque nouvelle indexation ou importation qui change l'index efface le plus ancien : après trois d'entre elles, l'index actif d'aujourd'hui n'est plus conservé. Pour connaître les identifiants, donner un `--from` inconnu : le refus les nomme.
- **Le même index publié de nouveau.** Revenir à un code déjà indexé peut redonner un index conservé, à l'identique. Le stockage local le date alors de sa dernière publication ; PostgreSQL garde la date de la première. Le « plus récent » pris par défaut peut donc différer entre les deux : `--from` lève le doute.
- **Un ancien index illisible.** La commande s'arrête avec le code `1` et nomme le fichier en cause, même si un autre index est demandé ; elle ne l'ignore pas. L'index actif reste utilisable par les autres commandes.
- **Quand deux symboles sont le même.** Ils ont le même genre, le même nom qualifié, la même signature, le même fichier et le même nom. Un symbole qui a seulement changé de ligne n'est donc pas une différence. Un symbole qui a changé à la fois de fichier et de signature est rendu retiré puis ajouté : la commande ne devine pas.
- **Deux erreurs possibles.** En TypeScript, le nom qualifié ne contient pas le fichier : deux symboles homonymes sans lien, l'un retiré, l'autre ajouté dans un autre fichier, sont rendus comme un déplacement (`moved`). En Java, le nom qualifié contient le package : une classe qui change de package est rendue retirée puis ajoutée.
- **Signature inconnue.** Quand l'ancien index ne donnait pas la signature, le symbole est rendu dans `signatureChanged` avec `previousSignature` à `null`.
- **Les nombres sont complets.** `--limit` (100 par défaut) coupe chaque liste, jamais son nombre ; `truncated` le dit.

Ce que la commande ne dit pas figure dans `limitations` :

| Limitation | Sens |
|---|---|
| `SYMBOL_BODIES_NOT_COMPARED` | Toujours présente : une méthode dont seul le corps a changé n'est dans aucune liste ; son fichier figure parmi les modifiés. |
| `RELATIONSHIPS_NOT_COMPARED` | Toujours présente : les appels, usages et héritages ne sont pas comparés. |
| `SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED` | Des symboles sans nom qualifié, comme les variables locales, sont écartés ; `uncomparableSymbolCount` les compte. |
| `AMBIGUOUS_KEYS_NOT_PAIRED` | Des symboles que rien ne distingue, comme des surcharges sans signature, sont en nombre différent dans les deux index ; `ambiguousKeyCount` compte ces groupes, qui ne sont dans aucune liste. |
| `INDEXER_DIFFERS` | Les deux index ne viennent pas du même indexeur ou de la même version : des différences peuvent venir de lui et non du code. Quand aucun des deux index ne donne la version, un changement de version ne se voit pas. |
| `FILE_FINGERPRINT_UNAVAILABLE` | Les fichiers n'ont pas pu être comparés ; `files` donne la raison et aucun nombre. C'est le cas d'un index importé, ou d'un projet modifié pendant son indexation. |

Clés du JSON : `projectId`, `from` et `to` (`snapshotId`, `publishedAt`), `comparedSymbolCount`, `added`, `removed`, `moved`, `signatureChanged` (chacun `count` et `items`), `ambiguousKeyCount`, `uncomparableSymbolCount`, `files` (`available`, puis `added`, `modified` et `removed`, ou `reason`), `truncated`, `limitations`. Une entrée porte `kind`, `qualifiedName`, `signature` et `file`, plus `previousFile` ou `previousSignature`. `comparedSymbolCount` et `uncomparableSymbolCount` additionnent les deux index ; zéro symbole comparé veut dire que rien n'a été comparé, pas que rien n'a changé. Les dépendances externes ne sont ni comparées ni comptées.

Codes de sortie : `0` avec le rapport, même quand des différences existent ; `1` quand l'index demandé n'est pas conservé, est l'index actif, ou quand aucun index antérieur n'existe ; `2` pour une erreur d'usage.

La comparaison est éprouvée sur des index TypeScript et Java. Python, C#, Go, Rust, C et C++ ne sont **pas qualifiés** : leurs noms ou signatures peuvent donner de fausses différences ou beaucoup de groupes ambigus.

## ProgramGraph et intelligence avancée

Les surfaces avancées utilisent le modèle `ProgramGraph` lorsque le provider actif prouve les capabilities correspondantes.

Elles couvrent notamment :

```text
call graph
CFG
local def-use / data-flow
bounded interprocedural flow
security / taint primitives
provider provenance
confidence
limitations
```

Les résultats restent capability-honest : un provider SCIP polyglotte fournissant symboles/références n'est pas automatiquement présenté comme capable de CFG ou data-flow avancé.

## Recherche sémantique / hybride

La couche sémantique reste optionnelle. `local-hash` est un provider déterministe de référence et les providers learned restent opt-in.

Les résultats vectoriels restent `HEURISTIC`. La similarité ne crée jamais une relation structurée `CALLS`, `DEPENDS_ON`, `DATA_FLOW`, etc.

Profil local learned de référence documenté :

```powershell
$env:MINOS_SEMANTIC_PROVIDER='ollama'
$env:MINOS_SEMANTIC_MODEL='embeddinggemma'
$env:MINOS_SEMANTIC_DIMENSIONS='768'
$env:MINOS_SEMANTIC_ENDPOINT='http://127.0.0.1:11434/api/embed'
```

Voir `docs/developer/semantic-retrieval-2.md` pour les limitations et gates.

### `semantic status` et `hybrid status`

```text
semantic status <project> [--format <text|json>]
hybrid status <project> [--format <text|json>]
```

`semantic status` rend l'état de l'index sémantique du projet : `READY`, `STALE` (l'index ne décrit plus le snapshot actif, le
modèle ou la version des documents), `MISSING`, `NO_ACTIVE_SNAPSHOT` ou `DISABLED`. `hybrid status` dit avec quels signaux la
recherche hybride répondrait : `READY_WITH_SEMANTIC`, `READY_STRUCTURED_FALLBACK` (sans signal sémantique) ou
`NO_ACTIVE_SNAPSHOT`. Les deux portent leurs `limitations`, ne synchronisent rien et sortent en `0` quel que soit l'état
rendu.

### `semantic projection`

```bash
minos semantic projection prepare <projet> [--max-points <n>] [--seed <n>] [--kinds <CHUNK[,SYMBOL,FILE]>] [--max-memory-mb <n>] [--format <text|json>]
minos semantic projection status <projet> [--format <text|json>]
```

`prepare` calcule la projection 2D (PCA) d'un index sémantique `READY` et la publie sous
`MINOS_HOME/semantic-projections/` ; c'est la seule voie qui calcule une projection. Les vecteurs sont lus par
lots, sans appel au provider d'embeddings ; la progression va sur la sortie d'erreur, le rapport (points,
documents, échantillonnage, variance expliquée, durée) sur la sortie standard. Défauts : `--max-points 100000`,
`--seed 42`, `--kinds CHUNK`, `--max-memory-mb 256`. `status` rend l'état de la projection publiée (`ABSENTE`,
`PRETE`, `PERIMEE`, `ECHOUEE`) sans rien calculer. Codes de sortie : `0` succès, `1` échec (index non `READY`,
budget dépassé, index modifié pendant la préparation, préparation déjà en cours), `2` erreur d'usage. Détail :
[Explorer l'index sémantique](semantic-explorer.md#carte-2d).

### `explorer serve`

```bash
minos explorer serve [--port <n>]
```

Sert, jusqu'à `Ctrl+C`, la page locale et en lecture seule d'exploration de l'index sémantique. L'écoute est
limitée à la boucle locale ; l'adresse à ouvrir, qui porte le jeton de la session, est écrite sur la sortie
d'erreur. `--port` (0 à 65535, défaut 0 : port libre choisi par le système) est la seule option. La commande
refuse de démarrer en mode équipe et sur un poste dont le backend est Docker. Codes de sortie : `0` arrêt
demandé, `1` port indisponible, `2` erreur d'usage ou démarrage refusé. Détail :
[Explorer l'index sémantique](semantic-explorer.md).

## Protocole IDE

```text
ide handshake [--format <text|json>]
ide program-graph <project> [--max-nodes N] [--max-edges N]
ide impact-v2 <project> <symbolId> [--max-depth N] [--max-results N]
ide security-paths <project> [--source-node <nodeId>] [--max-depth N] [--max-results N]
ide semantic-index-status <project>
ide semantic-index-sync <project>
ide semantic-search <project> <query> [--limit N] [--minimum-score SCORE]
ide hybrid-search <project> <query> [--limit N] [--minimum-score SCORE]
ide hybrid-context <project> <query> [--max-documents N] [--max-tokens N] [--max-tokens-per-document N]
ide document-search <project> <query> --scope documentation|configuration [--limit N]
```

Ces opérations servent aux clients IDE, dont le [plugin IntelliJ](intellij-plugin.md). `ide handshake` rend la version du
protocole et les capacités offertes, en JSON par défaut. Les neuf autres ne rendent que du JSON : elles acceptent
`--format json` et refusent `--format text` (code 2). `ide semantic-index-sync` est la seule qui écrit : elle construit ou met à
jour l'index sémantique du projet.

`ide document-search` cherche des mots dans les fichiers Markdown (`documentation`) ou les fichiers YAML, JSON, TOML, XML et
properties (`configuration`) du projet, lus sur le disque. `--scope` est obligatoire ; `--limit` va de 1 à 100, 10 par défaut.
Un fichier ignoré par Git ou par `.minosignore`, ou dont le nom est celui d'un secret, n'est jamais cherché. Une valeur sensible
dans un fichier au nom ordinaire n'est pas détectée. Résultat, limites et refus :
[Serveur MCP](mcp.md#recherche-dans-la-documentation-et-la-configuration).

## Activité Git

```powershell
minos.cmd git-activity <projet> [--days 30] [--max-commits 500] [--max-files 500] [--zone-depth 2] [--include-author-emails] [--format text|json]
```

Activité factuelle du dépôt du projet (commits, fichiers, zones). En JSON, chaque commit porte `authorName` et `authorEmail` : **l'adresse e-mail est masquée par défaut** (`"authorEmail":"[masked]"`) et n'est rendue qu'avec `--include-author-emails`. Le masquage ne change pas le décompte des auteurs distincts d'un fichier (`uniqueAuthorCount`). Un sujet de plus de 1 024 caractères est coupé entre deux mots, un nom de plus de 256 est coupé, une adresse demandée de plus de 256 est rendue `[masked]` ; le sujet et le nom peuvent aussi être rendus vides. `limitations` contient alors `COMMIT_TEXT_TRUNCATED`. Un commit mal formé, à l'auteur ou à la date illisibles, est signalé par `COMMIT_IDENTITY_UNREADABLE`. Dans la section `repository`, `workTree` est le chemin absolu du dépôt (la CLI est locale) ; `originRemote` n'est rendu que pour une adresse réseau reconnue : une URL `https`, `http`, `ssh` ou `git` à hôte et chemin, ou une forme SCP `utilisateur@hôte:chemin`, sans identifiants, requête, fragment, suffixe `.git` ni barre finale. L'hôte et le chemin s'écrivent en lettres et chiffres ASCII, avec `-`, `.`, `_` (hors hôte d'une URL) et, pour le chemin, `~`, `+`, `/` et des échappements comme `%20`. Toute autre valeur (chemin local, partage UNC, autre schéma, adresse IPv6, caractère accentué, plus de 2 048 caractères…) est rendue `null`, avec la limitation `ORIGIN_REMOTE_NOT_DISCLOSED`. C'est aussi le cas en `ssh`, en `git` et en forme SCP quand l'hôte désigne la machine elle-même (`localhost`, `127.0.0.1`…) ; en `http` et `https`, une forge locale reste rendue. Une forme SCP dont l'hôte est dans une liste fermée de noms (`git`, `file`, `smb`…) est tue. Deux limites : le nom propre de la machine n'est pas reconnu, et un secret écrit dans un segment ordinaire du chemin est indiscernable d'un nom, donc rendu ; seuls les identifiants placés devant l'hôte sont retirés.

**Dépôts SHA-256.** MINOS lit l'historique des dépôts Git au format d'objets SHA-1, celui que Git emploie par défaut. Un dépôt créé avec `git init --object-format=sha256` est refusé, avec le code 1 et sans résultat partiel, par `git-activity` comme par `hotspots` :

```text
error: git-activity failed: The Git repository uses the SHA-256 object format; only SHA-1 repositories are read
```

`git rev-parse --show-object-format` donne le format d'un dépôt. L'indexation du projet n'est pas concernée : elle ne lit pas l'historique Git.

**Dépôt présent mais inutilisable.** Quand une entrée `.git` existe, dans le projet ou au-dessus, mais que MINOS ne peut pas s'en servir (droits refusés, `HEAD` altéré, fichier `.git` cassé), les deux commandes échouent avec le code 1. Elles ne disent un projet hors de tout dépôt Git que si aucune entrée `.git` n'existe :

```text
error: git-activity failed: The Git repository of the project cannot be used: its .git entry is unreadable, damaged or not supported
```

Si un dépôt valide se trouve au-dessus de l'entrée inutilisable, c'est lui qui est lu, avec la limite `REPOSITORY_ABOVE_PROJECT_ROOT`. Quand les droits de l'entrée sont refusés, la commande échoue sans chercher au-dessus.

**Limites de lecture.** Un dépôt dont la configuration dépasse 1 Mio, 64 inclusions, 256 filtres ou 8 192 octets par ligne est refusé, comme un dépôt qui désigne un emplacement réseau étranger au projet (`gitdir`, `core.worktree`, objets empruntés). Sont aussi refusés un dépôt au format de références `reftable`, que MINOS ne lit pas, et un dépôt dont un fichier interne n'est pas un fichier ordinaire ; un fichier dédupliqué par Windows Server est dans ce cas. Quand comparer le dossier de travail au dernier commit demande plus que ce que MINOS s'autorise à lire, `clean` vaut `false` et `limitations` contient `WORK_TREE_STATUS_NOT_ESTABLISHED` : l'état est alors inconnu, pas forcément modifié. `SUBMODULES_NOT_ANALYSED` signale un dépôt qui déclare des sous-modules : `clean` ne tient pas compte de leur contenu.

## Remote & Distributed Indexing

M25 ajoute les opérations remote sur révision immuable. Exemple conceptuel :

```powershell
minos.cmd remote materialize https://github.com/acme/project --ref main `
  --commit 0123456789abcdef0123456789abcdef01234567 --format json
```

L'indexation remote exige le commit exact, un SHA-1 complet de 40 caractères, et conserve provenance/bundle vérifié. Un commit SHA-256 (64 caractères) est refusé avant tout accès réseau.

La disposition sécurité est :

```text
ALLOW → réseau autorisé dans une sandbox OS qualifiée
DENY  → réseau bloqué dans une sandbox OS qualifiée
backend natif/process-only → refusé dans les deux modes
```

Linux utilise bubblewrap/namespaces et une frontière de job cgroup v2 (`memory.max`, `memory.swap.max` à zéro, sans lequel l’hôte est refusé, `pids.max`, `cpu.max`, `cgroup.kill`); Windows utilise AppContainer + Job Object. L’absence de primitive qualifiée provoque un échec avant l’exécution du provider distant.

État actuel : ces deux backends déclarent leur quota d'écriture disque `SUPERVISED_HARD_KILL` (supervisé par MINOS, non appliqué par l'OS) et sont donc rétrogradés en `UNTRUSTED_CODE_UNSUPPORTED` — **par décision** ([ADR 0041](../project/history/adr/0041-indexation-distante-de-code-non-fiable.md)), pas comme un défaut en attente. `remote index` échoue sur tous les OS, en `ALLOW` comme en `DENY`, sans contournement ; il refuse avant toute matérialisation avec un message `remote index failed: …` (exit 1) propre à la cause : le backend écarté et les dimensions manquantes (`REJECTED_BY_DECISION`), ou le prérequis manquant quand aucun backend OS n'est découvert (`NO_OS_BACKEND_AVAILABLE`) ; `doctor` expose la même cause. Le bloc ci-dessus décrit le contrat cible. Voir [`remote-indexing.md`](remote-indexing.md) et le constat A1 de [`../project/audits/archive/2026-09/AUDIT-2026-09.md`](../project/audits/archive/2026-09/AUDIT-2026-09.md).

## Runtime & Dynamic Intelligence

```text
runtime import <project> --file <path> [--format <text|json>]
runtime sessions <project> [--limit <1..128>] [--format <text|json>]
runtime report <project> [--session <id>] [--limit <1..1000>] [--format <text|json>]
runtime symbol <project> --symbol <id> [--session <id>] [--limit <1..1000>] [--format <text|json>]
```

L'import est l'opération d'écriture. Les lectures déclarent systématiquement leur caractère partiel (`OBSERVED_PARTIAL`, `exhaustive: false`) ; l'absence ne prouve jamais la non-exécution.

## Team / Hosted Mode

Le mode est opt-in et local-first. Les secrets restent injectés par l'environnement.

Exemple de bootstrap opérateur :

```powershell
$env:MINOS_HOSTED_MODE='enabled'
$env:MINOS_TEAM_KEY_KEY_A='<base64-32-bytes>'
minos.cmd team bootstrap --tenant <uuid> --name Team --key-id key-a `
  --owner alice --owner-name Alice --request-id bootstrap-1
```

Le token retourné ensuite est placé dans `MINOS_TEAM_TOKEN`, pas persisté dans une ligne de commande partagée.

Codes de sortie de `team` : toutes les options d'une opération sont validées avant le premier appel au plan de contrôle, donc une erreur d'usage ne suit jamais une mutation.

```text
0  succès
1  erreur d'exécution : token absent ou invalide, refus RBAC, ressource introuvable, stockage indisponible
2  erreur d'usage, avant tout appel au plan de contrôle : opération ou option inconnue, option manquante
   ou dupliquée, valeur invalide (UUID, rôle, entier) ou hors bornes documentées — `audit --limit`
   hors 1..10000, `--token-hours` hors 1..24, bornes de `retention-set` —, token passé en argument
```

Le contrôle tenant, RBAC, workspaces, audit, chiffrement et rétention ne constituent pas un service SaaS opéré.

## NEXUS

```text
nexus-export --root <project-root>
```

Le JSON versionné est écrit sur stdout. NEXUS reste propriétaire du ranking global et du budget multi-source.

## MCP

Le launcher accepte :

```text
minos mcp [--tools <all|core>]
```

La session MCP STDIO reste read-only et appelle les services applicatifs partagés.

- **`--tools`.** `all`, la valeur par défaut, publie tout le catalogue ; `core` publie une liste réduite de quinze outils. La casse de la valeur ne compte pas : `CORE` vaut `core`. Ce choix ne protège rien : voir [Publier moins d'outils](mcp.md#publier-moins-doutils).
- **Codes de sortie.** 0 à la fin de la session ; 1 en cas d'échec, ou si le conteneur Docker ne connaît pas le choix ; 2 pour un usage refusé, sans ouvrir `MINOS_HOME`.

Le catalogue courant contient **37 tools read-only**, notamment :

```text
minos_projects
minos_snapshot_freshness
minos_source
minos_git_activity
minos_change_impact
minos_program_graph
minos_impact_v2
minos_security_paths
minos_semantic_index_status
minos_semantic_search
minos_hybrid_search
minos_hybrid_context
minos_search_documents
minos_runtime_sessions
minos_runtime_report
minos_runtime_symbol
minos_team_tenant
minos_team_workspaces
minos_team_workspace
minos_team_members
minos_team_audit
```

Le catalogue exact est généré dans [`product-facts.md`](../developer/generated/product-facts.md). Voir aussi [Serveur MCP](mcp.md).

### Particularité Windows

Le binaire `app\minos.exe mcp` de la distribution Windows est désormais directement exercé par les gates de packaging. Une build locale du candidat peut être générée avec :

```powershell
.\scripts\release\build-local-windows-candidate.ps1 -Version '<version>'
```

Ce runner ne crée aucun tag, ne publie aucune release et ne déclenche aucun GitHub Actions.

## Règles des arguments

Toutes les commandes partagent le même analyseur d'arguments :

- un nom d'option est exact et sensible à la casse (`--Format` est inconnu) ; la valeur d'un choix (`--format JSON`, `--kind Class`, `--role viewer`) ne l'est pas ;
- une option à valeur exige une valeur : une valeur absente, vide ou commençant par `--` est refusée (`missing value for --limit`) au lieu d'avaler l'option suivante ; une valeur commençant par un seul tiret est une valeur (`--limit -5` est signalé hors borne) ;
- une option répétée est refusée (`duplicate option: --format`), qu'elle porte une valeur ou non ;
- une option inconnue (`unknown option: --x`) ou un argument en trop (`unexpected argument: x`) est refusé ;
- les bornes annoncées dans l'usage sont contrôlées avant tout accès aux données (`--limit must be between 1 and 10000`, code 2) ;
- `--help` ou `-h`, seul après la commande ou après son opération (`minos tools install --help`, `minos team audit --help`), affiche l'usage et sort 0 sans ouvrir `MINOS_HOME`, y compris pour `doctor` et `mcp` ; `--help` placé n'importe où après le nom de la commande (`minos find-symbol p S --limit 5 --help`) a le même effet. `-h` n'est reconnu que seul ou en dernière position de trois arguments : il peut être une valeur (`--name -h`).

## Codes de sortie

```text
0  succès
1  erreur d'exécution / diagnostic action requise / règle d'architecture violée
2  erreur d'usage : rien n'a été ouvert ni modifié
3  résultat partiel
```

Le code `3` a **un seul sens**, quelle que soit la commande : la sortie est valide pour ce qui a pu être lu, mais des entrées du
registre étaient illisibles et ont été écartées ; elles sont comptées et affichées, jamais ignorées en silence. Il est rendu par :

- `project list` : le registre est listé, les entrées abîmées sont comptées et montrées (voir [Administration des projets](#administration-des-projets)) ;
  si **toutes** les entrées sont abîmées, la liste n'a aucune ligne lisible et N lignes dégradées, toujours code `3`. Un registre qui ne peut pas être
  listé du tout (stockage inaccessible) est un échec (`1`), jamais un résultat partiel ;
- la résolution **par nom** de `inspect`, `project inspect` et `index-status` : le nom est trouvé parmi les entrées lisibles, le projet est affiché et
  le code est `3` avec `warning: N registry entries are unreadable, so this name cannot be proven unique` sur la sortie d'erreur ; le nom n'est pas
  trouvé alors que des entrées sont illisibles : `N registry entries are unreadable, so it cannot be told whether this project exists`, code `3`.
  Ce n'est pas « projet inexistant » (`unknown project: <nom>`, code `1`, registre sain) : le projet existe peut-être parmi les entrées illisibles.
  Une résolution par **identifiant** (UUID) ne lit que l'entrée demandée et sort `0`.

Un script qui traite tout code non nul comme un échec doit accepter `3` pour ces commandes s'il veut lire leur sortie : la sortie standard reste
exploitable, c'est le verdict qui dit qu'elle est incomplète. La liste de ces commandes est écrite une seule fois dans le dépôt,
`scripts/lib/partial-result-commands.json` ; `scripts/lib/MinosExitCode.ps1` la lit pour les scripts PowerShell, et un test de la CLI vérifie qu'elle
dit vrai.

Le code 2 est réservé aux erreurs d'usage détectées à l'analyse des arguments, avant tout appel de service. Une erreur levée ensuite par un service (projet inconnu, par exemple) est une erreur d'exécution (code 1), y compris pour les opérations `ide`.

En automatisation : utiliser `--format json` et tester le code de sortie avant de consommer stdout.
