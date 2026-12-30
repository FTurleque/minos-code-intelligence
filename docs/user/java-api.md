# Utiliser l’API Java locale

MINOS expose une API Java publique pour les consommateurs qui s’exécutent dans la même JVM ou dans une application locale intégrant le JAR MINOS.

## Contrats

```text
com.minos.api.MinosApi
com.minos.api.MinosMultiRepositoryApi
```

Versions :

```text
MinosApi.CONTRACT_VERSION = 1
MinosMultiRepositoryApi.MULTI_REPOSITORY_CONTRACT_VERSION = 1
```

Les ajouts au contrat v1 sont **additifs** : `getArchitectureGraph(...)`, `team()` et `importScipOutcome(...)` sont des `default methods`, afin de ne pas casser les implémentations tierces existantes. `LocalMinosApi` fournit l'implémentation complète, et `LocalMinosMultiRepositoryApi` redélègue **toutes** les opérations `MinosApi` : une façade plus riche ne perd jamais une capacité de la façade qu'elle étend (invariant vérifié par réflexion en test).

## Implémentations locales

Pour le contrat M11 :

```java
import com.minos.api.LocalMinosApi;
import com.minos.api.MinosApi;

import java.nio.file.Path;

MinosApi minos = new LocalMinosApi(Path.of("N:/minos-data"));
System.out.println(minos.contractVersion());
```

Le `Path` fourni est le home MINOS, pas la racine du projet analysé.

### Classpath requis : `minos-bootstrap`

Les constructeurs qui ouvrent un home (`new LocalMinosApi(Path)`, `new LocalMinosMultiRepositoryApi(Path)`,
`new LocalProviderPlatformApi(Path)`) passent par `MinosApplication.open(home)`, qui découvre la racine de
composition de MINOS par `ServiceLoader` ([ADR 0042](../architecture/adr/ARCH-0042-racine-de-composition.md)). Le module
**`com.minos:minos-bootstrap` doit donc être présent au classpath d'exécution** :

- le JAR distribué `minos-code-intelligence-*-all.jar` le contient déjà ;
- une dépendance Maven sur `com.minos:minos-api` l'apporte en portée `runtime` ;
- si vous assemblez vous-même le classpath, ajoutez `minos-bootstrap` et ses dépendances.

Il doit y en avoir **exactement un** : sans racine de composition, l'ouverture échoue immédiatement avec
`MINOS composition root is missing: the minos-bootstrap module must be on the classpath ...`, avant de créer
le home ; avec plusieurs, elle refuse de choisir (`MINOS refuses to choose a composition root ...`).

La règle vaut aussi pour `MinosApplication.builder(home)...build()`, **même quand le `Builder` surcharge
tous les défauts** (backend, magasins, runtimes, Git, cycle de vie des snapshots…) : la racine de
composition est résolue avant tout le reste, sans effet de bord. Elle est cherchée dans le chargeur de
classes de MINOS, jamais dans le chargeur de contexte du thread : un hôte qui positionne un autre chargeur
de contexte ne peut ni la masquer ni en substituer une autre.

### MINOS dans le chargeur de classes de votre application

Une application peut charger le JAR distribué dans un chargeur de classes à part, sans donner ce chargeur au thread. MINOS
n'utilise alors que ce que son propre chargeur voit : racine de composition, backend de stockage, contrôle d'accès et
identité de chemin sous Windows, et pilote PostgreSQL.

Le parent de ce chargeur ne doit voir ni MINOS ni un pilote PostgreSQL. C'est le cas éprouvé :

```java
new URLClassLoader(new URL[] {minosJar}, ClassLoader.getPlatformClassLoader())
```

Sans second argument, `URLClassLoader` prend pour parent le chargeur de votre application, et Java cherche d'abord chez le
parent : si votre application contient un pilote PostgreSQL, c'est lui que MINOS emploie, dans sa version. Sur un classpath
ordinaire qui contient deux pilotes, le premier l'emporte.

| Usage | État |
|---|---|
| JAR distribué dans un chargeur isolé comme ci-dessus, backend `local` : ouvrir l'API, lister les projets, fermer | éprouvé par un test |
| Même hôte, backend `postgresql` : trouver le backend et le pilote | éprouvé par un test, jusqu'au refus d'un serveur arrêté |
| Même hôte, backend `postgresql` : travailler sur un serveur démarré | non éprouvé |
| Fournisseur MINOS chargé par un autre chargeur que celui du JAR | non pris en charge |
| Conteneur OSGi, serveur d'applications | non éprouvé |

Un second fournisseur du backend `postgresql` placé à côté du JAR, dans le même chargeur, fait refuser l'ouverture de ce
backend ; le message nomme les deux classes. Le backend `local` s'ouvre toujours.

Fermer l'API (`close()`) avant de fermer le chargeur. Le pilote PostgreSQL s'inscrit de lui-même dans le registre JDBC de la
JVM quand il est chargé : une application qui recharge MINOS plusieurs fois avec ce backend garde donc l'ancien chargeur en
mémoire.

## Enregistrer un projet

```java
MinosApi.ProjectDto project = minos.addProject(
        Path.of("N:/workspace-dev/my-project"),
        "my-project"
);
```

## Importer un SCIP

```java
MinosApi.IndexImportRequest request = new MinosApi.IndexImportRequest(
        "scip-typescript",
        "0.4.0",
        null,
        null
);

MinosApi.IndexImportDto imported = minos.importScip(
        project.id(),
        Path.of("N:/workspace-dev/my-project/index.scip"),
        request
);
```

### Connaître l'état de commit du snapshot

`importScip(...)` répond « ce qui a été importé ». Un import peut être **committé et autoritatif** alors que l'acquittement de durabilité ou la réparation des métadonnées projet est encore en attente : c'est un fait distinct du succès, et un consommateur qui automatise autour de l'import (re-vérification planifiée, promotion différée, avertissement à l'utilisateur) doit pouvoir le voir.

```java
MinosApi.IndexImportOutcomeDto outcome = minos.importScipOutcome(
        project.id(),
        Path.of("N:/workspace-dev/my-project/index.scip"),
        request
);

switch (outcome.commitStatus()) {
    case COMMITTED -> { /* durable et métadonnées à jour */ }
    case COMMITTED_DURABILITY_PENDING -> { /* autoritatif, acquittement en attente */ }
    case COMMITTED_METADATA_PENDING -> { /* autoritatif, réparation métadonnées en attente */ }
    case COMMITTED_DURABILITY_AND_METADATA_PENDING -> { /* les deux */ }
}

if (outcome.durabilityAcknowledgementPending() || outcome.metadataRecoveryPending()) {
    System.err.println(outcome.diagnostic());
}
```

`outcome.index()` est **exactement** le `IndexImportDto` que `importScip(...)` aurait retourné. Le `diagnostic` est optionnel (`null` s'il n'y en a pas) et traverse la même politique de redaction publique que les messages d'erreur : ni chemin absolu, ni URL de connexion, ni secret.

**Compatibilité.** L'ajout est additif : `importScipOutcome(...)` est un `default method` du contrat v1, `importScip(...)` est inchangé, aucun record public existant n'a été modifié et `MinosApi.CONTRACT_VERSION` reste `1`. Une implémentation tierce écrite pour le contrat v1 compile et s'exécute sans modification ; par défaut elle répond `UNAVAILABLE` sur la nouvelle opération plutôt que d'annoncer `COMMITTED`, une capacité qu'elle n'a pas.

## Rechercher des symboles

```java
var symbols = minos.findSymbols(
        project.id(),
        MinosApi.SymbolQuery.lexical("GreetingPort", 20)
);
```

Une requête avancée peut filtrer par qualified name, kind et module.

## Usages et relations

```java
String symbolId = symbols.getFirst().id();

var usages = minos.findUsages(project.id(), symbolId, 100);

var outgoing = minos.findRelationships(
        project.id(),
        MinosApi.RelationshipQuery.outgoingSymbol(
                symbolId,
                java.util.Set.of("DEPENDS_ON"),
                100
        )
);
```

## Architecture

Vue agrégée :

```java
MinosApi.ArchitectureDto architecture = minos.getArchitecture(project.id());
```

Elle expose notamment les modules, langages, builds, compteurs de dépendances, modules centraux relatifs et technologies observées, ainsi que `limitations()` : la liste des limites de couverture du snapshot (`OCCURRENCE_REFERENCES_NOT_PROJECTED` quand les références ne sont que des occurrences). Le constructeur historique de `ArchitectureDto` reste disponible et renvoie une liste vide.

`findRelationships` ne porte pas de limitations dans cette version : la déclaration de limites est faite par la CLI et le MCP. `MinosApi.ImpactReportDto` expose les siennes dans `limitations()`.

### Graphe de dépendances inter-modules

Pour obtenir les **arêtes réelles** agrégées par MINOS :

```java
MinosApi.ArchitectureGraphDto graph = minos.getArchitectureGraph(project.id());

System.out.println(graph.moduleCount());
System.out.println(graph.edgeCount());

for (MinosApi.ArchitectureDependencyDto edge : graph.dependencies()) {
    System.out.printf(
            "%s -> %s : %d dépendances%n",
            edge.sourceModuleName(),
            edge.targetModuleName(),
            edge.dependencyCount()
    );
}
```

Une arête contient notamment :

```text
id
sourceModuleId / sourceModuleName
targetModuleId / targetModuleName
dependencyCount
sourceSymbolCount
targetSymbolCount
sampleDependencyIds
nature
confidence
```

Le graphe expose uniquement les dépendances observées et dérivées du snapshot actif ; aucune arête n'est inventée pour compléter la topologie.

Pour un rendu Mermaid ou Graphviz DOT, utiliser la CLI `architecture --format mermaid|dot` ou le tool MCP `minos_architecture_graph`.

## Impact

```java
MinosApi.ImpactReportDto impact = minos.analyzeImpact(
        project.id(),
        MinosApi.ImpactQuery.defaults(symbolId)
);
```

Le rapport doit être interprété comme un impact **potentiel** fondé sur le graphe observé.

## Erreurs

Toutes les opérations publiques utilisent `MinosApiException` avec un code stable :

```text
INVALID_REQUEST
UNAVAILABLE
IO_FAILURE
EXECUTION_FAILURE
```

Exemple :

```java
try {
    minos.getProject("unknown");
} catch (MinosApi.MinosApiException exception) {
    System.err.println(exception.code() + ": " + exception.getMessage());
}
```

## Multi-dépôts et Git

`MinosMultiRepositoryApi` ajoute workspaces, Git et relations cross-repository tout en étendant `MinosApi`.

Principales opérations :

```text
createWorkspace
listWorkspaces
listWorkspaceInventory
getWorkspace
lookupWorkspace
assignProjectToWorkspace
inspectGit
analyzeGitActivity
analyzeWorkspace
```

### Adresses e-mail des auteurs Git

`analyzeGitActivity` ne rend plus l'adresse e-mail d'un auteur par défaut : `GitCommitDto.authorEmail()` vaut le masque fixe `[masked]` (le composant reste présent, le décompte `uniqueAuthorCount` s'appuie toujours sur l'adresse réelle). L'adresse n'est rendue que sur demande explicite, par le cinquième composant de la requête.

Trois textes ne sont pas toujours rendus entiers, et `limitations` le dit. Avec `COMMIT_TEXT_TRUNCATED` : `message` est coupé entre deux mots au-delà de 1 024 caractères, ou vide ; `authorName` est coupé au-delà de 256, ou vide ; `authorEmail` vaut `[masked]`, même demandé, au-delà de 256. Avec `COMMIT_IDENTITY_UNREADABLE`, l'auteur ou la date d'un commit mal formé est illisible : `authorName` peut être vide, `authorEmail` vaut alors `[masked]`, et `committedAt` peut ne pas être la date réelle.

```java
// Défaut : authorEmail() == "[masked]" (la signature à quatre composants est conservée)
new MinosMultiRepositoryApi.GitActivityQuery(since, 100, 100, 2);
// Demande explicite : authorEmail() rend l'adresse du commit, sauf limitation déclarée
new MinosMultiRepositoryApi.GitActivityQuery(since, 100, 100, 2, true);
```

Un appelant qui lisait l'adresse sans le demander doit passer `true`. Dans `GitRepositoryDto`, `workTree` est le chemin absolu du dépôt ; `originRemote` n'est rendu que pour une adresse réseau reconnue : une URL `https`, `http`, `ssh` ou `git` à hôte et chemin, ou une forme SCP `utilisateur@hôte:chemin`, sans identifiants, requête, fragment, suffixe `.git` ni barre finale. L'hôte et le chemin s'écrivent en lettres et chiffres ASCII, avec `-`, `.`, `_` (hors hôte d'une URL) et, pour le chemin, `~`, `+`, `/` et des échappements comme `%20`. Toute autre valeur (chemin local, partage UNC, autre schéma, adresse IPv6, caractère accentué, plus de 2 048 caractères…) est rendue `null`, avec la limitation `ORIGIN_REMOTE_NOT_DISCLOSED`. C'est aussi le cas en `ssh`, en `git` et en forme SCP quand l'hôte désigne la machine elle-même (`localhost`, `127.0.0.1`…) ; en `http` et `https`, une forge locale reste rendue. Une forme SCP dont l'hôte est dans une liste fermée de noms (`git`, `file`, `smb`…) est tue. Deux limites : le nom propre de la machine n'est pas reconnu, et un secret écrit dans un segment ordinaire du chemin est indiscernable d'un nom, donc rendu ; seuls les identifiants placés devant l'hôte sont retirés.

### Dépôts Git au format SHA-256

`inspectGit` et `analyzeGitActivity` ne lisent que les dépôts au format d'objets SHA-1. Un dépôt SHA-256, même sans commit, échoue avec `IO_FAILURE` et le message `The Git repository uses the SHA-256 object format; only SHA-1 repositories are read`, sans résultat partiel. L'indexation du projet n'est pas concernée.

### Registre abîmé : lister et résoudre un espace de travail sans rien taire

`listWorkspaces` et `getWorkspace` sont **stricts** : une seule entrée de registre illisible les fait échouer, comme avant. Leur
signature, leur comportement et le DTO `WorkspaceDto` ne changent pas : un client qui ignore ce qui suit fonctionne à l'identique.

Deux opérations s'y ajoutent (méthodes `default` : une implémentation tierce du contrat v1 compile et se lie sans changement, et répond
`UNAVAILABLE` plutôt que d'inventer un inventaire complet) :

| Opération | Retour | Ce qu'elle dit |
|---|---|---|
| `listWorkspaceInventory()` | `WorkspaceInventoryDto(workspaces, unreadableWorkspaceEntries, unreadableProjectEntries)` | les espaces qui ont pu être établis, et combien d'entrées n'ont pas pu être lues |
| `lookupWorkspace(identifiant ou nom)` | `WorkspaceLookupDto(workspace, unreadableWorkspaceEntries, unreadableProjectEntries)` | l'espace trouvé parmi les entrées lisibles, et ce qui qualifie la réponse |

Les deux compteurs ne veulent pas dire la même chose :

- `unreadableProjectEntries > 0` : des fichiers de projet sont illisibles. Ils ne peuvent ni créer ni retirer un espace, mais ils peuvent lui
  appartenir : les `projectIds` des espaces listés sont **le rattachement qui a pu être lu**, pas nécessairement tout le rattachement.
- `unreadableWorkspaceEntries > 0` : des fichiers d'espace sont illisibles. Un espace de ce nom peut exister et manquer à la liste ; pour une
  résolution par nom, l'unicité du nom n'est pas prouvée.

Une liste dont un compteur est non nul est **valide pour ce qui a été lu, et incomplète** : elle ne doit pas être lue comme la liste de tous
les espaces. Ce sont des entiers, pas des messages. `minos project list` montre les entrées de **projet** illisibles ; aucune commande ne montre celles d'**espace** :
ce sont des fichiers de `registry/workspaces/` dans le répertoire MINOS_HOME.

`lookupWorkspace` distingue deux échecs qui ne se confondent jamais :

| Résultat | Code | Message | Ce que cela dit |
|---|---|---|---|
| espace inexistant, rien d'illisible qui pouvait le porter | `INVALID_REQUEST` | `Unknown workspace: <nom>` | l'espace n'existe pas |
| introuvable, des entrées d'espace sont illisibles | `IO_FAILURE` | `N registry entries are unreadable, so it cannot be told whether this workspace exists` | on ne sait pas : ce n'est pas une absence |

Par identifiant, seule l'entrée portant cet identifiant compte : un voisin abîmé ne concerne pas la résolution, et un identifiant dont l'entrée
est elle-même illisible échoue avec `IO_FAILURE` (« this workspace cannot be read »), jamais avec « inconnu ».

Un registre qu'on ne peut pas lister du tout (répertoire illisible, stockage en panne) échoue en `IO_FAILURE` : c'est une panne, jamais un
inventaire partiel. Un registre dont **toutes** les entrées sont abîmées est listé : une liste vide **avec** ses compteurs. Ni `assignProjectToWorkspace`,
ni `analyzeWorkspace`, ni `createWorkspace` ne changent : une mutation ou une analyse qui décide à partir de ce qu'elle a lu reste stricte.

Les limites sont validées dans les DTOs publics : jusqu’à 10 000 commits/fichiers/relations selon la requête et profondeur de zone Git 1..8.

## Exploration de l'index sémantique

`SemanticExplorationApi` (contrat `1`, implémentation `LocalSemanticExplorationApi`) lit l'index sémantique sans
rien écrire : `listProjects`, `listDocuments` (pages de 1 à 200 documents, par curseur), `getDocument` (contenu
indexé, source actuelle, divergence), `search` (mode `semantic` ou `hybrid`, classement et scores des services
existants, chaque score nommé par `scoreKind`) et `getNeighbors` (voisins classés depuis le vecteur stocké, sans
appel au provider). `SemanticCodeIntelligenceApi` est inchangée.

```java
SemanticExplorationApi exploration = new LocalSemanticExplorationApi(application);
var page = exploration.listDocuments("mon-projet", SemanticExplorationApi.DocumentPageQuery.firstPage());
var detail = exploration.getDocument("mon-projet", page.documents().getFirst().stableKey());
```

Chaque réponse porte l'identité de l'index lu (`IndexIdentityDto`) ; aucune ne contient la racine d'un projet.
Erreurs : document inconnu, curseur invalide ou borne dépassée → `INVALID_REQUEST` ; index remplacé pendant la
lecture → `UNAVAILABLE`, la lecture reprend à la première page.

## Recherche dans la documentation et la configuration

`DocumentSearchApi` (contrat `1`, implémentation `LocalDocumentSearchApi`) cherche des mots dans les fichiers Markdown
(`documentation`) ou les fichiers YAML, JSON, TOML, XML et properties (`configuration`) d'un projet, lus sur le disque.
Elle est à part de `SemanticCodeIntelligenceApi` : un résultat ne porte aucun symbole.

```java
DocumentSearchApi documents = new LocalDocumentSearchApi(application);
var found = documents.searchDocuments("mon-projet", DocumentSearchApi.DocumentQuery.of("installation", "documentation"));
```

La portée est obligatoire ; `DocumentQuery.of` demande 10 résultats, 100 au plus par le constructeur. Un fichier ignoré par
Git ou par `.minosignore`, ou dont le nom est celui d'un secret, n'est jamais cherché ; une valeur sensible dans un fichier au
nom ordinaire n'est pas détectée. `limitations` nomme les règles de Git qui n'ont pas été lues. Erreurs : argument nul, portée
ou borne refusée → `INVALID_REQUEST` ; dépôt ou règle d'exclusion illisible,
budget dépassé → `IO_FAILURE`, sans résultat partiel.

## Architecture du contrat

```mermaid
classDiagram
    class MinosApi {
      <<interface>>
      +contractVersion()
      +addProject(...)
      +importScip(...)
      +importScipOutcome(...)
      +findSymbols(...)
      +findUsages(...)
      +findRelationships(...)
      +getArchitecture(...)
      +getArchitectureGraph(...)
      +analyzeImpact(...)
    }
    class MinosMultiRepositoryApi {
      <<interface>>
      +createWorkspace(...)
      +inspectGit(...)
      +analyzeGitActivity(...)
      +analyzeWorkspace(...)
    }
    class LocalMinosApi
    class LocalMinosMultiRepositoryApi

    MinosMultiRepositoryApi --|> MinosApi
    LocalMinosApi ..|> MinosApi
    LocalMinosMultiRepositoryApi ..|> MinosMultiRepositoryApi
```

## Garantie de découplage

Les signatures publiques utilisent uniquement des types JDK et les DTOs des interfaces publiques. Un consommateur n’a pas besoin de dépendre directement des modèles SCIP, JGit, MCP ou des classes internes de domaine.

Pour les détails d’architecture, voir [../developer/public-surfaces.md](../developer/public-surfaces.md).

## Ruptures

### Accesseurs de `MinosApplication` retirés : façade sans port du moteur ([ARCH-0042](../architecture/adr/ARCH-0042-racine-de-composition.md)), prochaine version

Aucune signature de `com.minos.api` ne change, ni aucune sortie de la CLI, du serveur MCP, du plugin IntelliJ ou de l'export NEXUS. La classe interne `com.minos.application.MinosApplication` ne rend plus publiquement sa racine de composition ni aucun port de `minos-engine` : seize méthodes publiques cessent de l'être, sans période de dépréciation. Un code qui les appelait doit passer par le remplaçant indiqué et être recompilé (rupture de source et binaire) :

| Accesseur retiré | Remplaçant |
|---|---|
| `compositionRoot()` | aucun : l'application demande elle-même ses adaptateurs à la racine de composition ; ouvrir l'application par `MinosApplication.open(home)` ou `MinosApplication.builder(home)` |
| `projectRegistry()`, `snapshotStore()` | les services de requête de la façade (`projectQueryService()`, `projectInspectionService()`, `architectureQuery()`…), `knowledgeExport()` ; `new LocalProjectOperations(application)` pour enregistrer et importer |
| `indexStateStore()`, `fingerprintStore()`, `discoveryService()`, `fingerprintService()`, `snapshotStager()`, `snapshotPromoter()`, `incrementalIndexingPlanner()`, `invalidationService()`, `indexerRegistry(String)` | `projectIndexing()`, `projectIndexingViaWsl(distribution)`, `remoteIndexing()` ; l'état de reprise par `projectInspectionService().resumableRun(...)` |
| `retentionService()` | aucun remplaçant à la demande : la rétention s'applique après chaque indexation et chaque import qui publie un snapshot (`LocalProjectOperations.importScip`, voir [autonomous-indexing.md](autonomous-indexing.md)) |
| `runtimeObservationStore()` | `runtimeIntelligenceService()` |
| `providerRuntimeManager()`, `indexerDescriptors()` | `ProviderPlatformService.defaults(application)` (`listProviders()`, `runtimes()`, `installRuntime(...)`) |

Un hôte qui gérait lui-même les magasins ouvre le stockage par `StorageBackends.open(configuration)`, garde la référence au `StorageBackend` et le donne à `MinosApplication.builder(home).storageBackend(backend)`. `MinosApplication` reste nommée par les contrats publics comme type opaque (`MinosApplication.open`, `MinosApplication.builder`, constructeurs `Local*Api(MinosApplication)`) ; ses accesseurs sont internes.

### Cas d'usage obtenus par la façade ([ARCH-0042](../architecture/adr/ARCH-0042-racine-de-composition.md)), prochaine version

Aucune signature de `com.minos.api` ne change. Les cas d'usage reçoivent leurs collaborateurs et `com.minos.application.MinosApplication` les expose, construits à la première demande ; leurs fabriques statiques sont retirées (rupture de source et binaire de classes internes) :

| Signature retirée | Remplaçant |
|---|---|
| `ProjectIndexingUseCase.of(MinosApplication)` | `application.projectIndexing()` |
| `ProjectIndexingUseCase.of(MinosApplication, UnaryOperator<IndexerExecutor>)` | aucun remplaçant public : sur la façade, la décoration des exécuteurs est réservée aux tests (`MinosApplicationTestAccess` du `test-jar`) |
| `ProjectIndexingUseCase.viaWsl(MinosApplication, Optional<String>)` | `application.projectIndexingViaWsl(distribution)` |
| `RemoteIndexingUseCase.of(MinosApplication)` | `application.remoteIndexing()` |
| `RemoteIndexingUseCase.of(MinosApplication, RemoteRepositoryMaterializer, RemoteIndexingRuntime)` | `new RemoteIndexingUseCase(new RemoteIndexingUseCase.Dependencies(...))` |
| `KnowledgeExportUseCase.of(MinosApplication)` | `application.knowledgeExport()` |

`ProjectIndexStateReconciler`, `PublishedSnapshotRetention` et `ProviderRuntimeSummary` passent de `com.minos.application` à `com.minos.application.indexing` : un code qui les importait doit changer son import et être recompilé.

### Fournisseurs embarqués câblés par la racine de composition ([ARCH-0042](../architecture/adr/ARCH-0042-racine-de-composition.md)), prochaine version

Aucune signature de `com.minos.api` ne change. Le port interne `com.minos.application.MinosApplicationComposer` gagne trois méthodes abstraites, qu'une implémentation tierce du port doit ajouter (rupture de source) :

- `Optional<EmbeddingProvider> embeddingProvider(EmbeddingProviderSettings settings)` : fournisseur d'embeddings appris pour des réglages déjà validés ; vide quand l'identifiant n'est pas fourni, et l'ouverture refuse alors le réglage (« unsupported semantic provider ») ;
- `List<ProgramGraphProvider> programGraphProviders(ProjectFingerprintSnapshotStore fingerprints)` : liste de production des fournisseurs du graphe de programme ;
- `List<ProgramGraphProvider> completeProgramGraphProviders(List<ProgramGraphProvider> requested)` : complétion d'une liste (analyseur de sources Java à côté du fournisseur de relations, lecteur de sidecar toujours).

La classe interne `com.minos.program.analysis.ProgramGraphService` perd son constructeur `(ProjectRegistry, CodeKnowledgeSnapshotStore)` et ses deux méthodes statiques `productionProviders` ; son constructeur à liste explicite ne complète plus la liste reçue (rupture de source et binaire). Remplacement : `MinosApplication.open(home).programGraphService()`, ou le constructeur à liste explicite avec une liste complétée par `new DefaultMinosApplicationComposer().completeProgramGraphProviders(...)`.

### Port de l'historique d'import, prochaine version

Aucune signature de `com.minos.api` ne change. Le port interne `com.minos.application.MinosApplicationComposer` gagne la méthode abstraite `IndexImportHistoryStore indexImportHistoryStore(Path home)` : une implémentation tierce du port doit l'ajouter (rupture de source) ; celle de `minos-bootstrap` rend `com.minos.storage.home.FileIndexImportHistoryStore`. Le premier paramètre des deux constructeurs publics de `com.minos.application.ProjectInspectionService` passe de `Path home` à `IndexImportHistoryStore historyStore` (rupture de source et binaire) ; remplacement : `new FileIndexImportHistoryStore(home)`, ou `MinosApplication.open(home).projectInspectionService()`. Le format du fichier d'historique ne change pas.

### Adaptateurs de stockage dans un seul artefact, version 1.3.0

Les backends de stockage local et PostgreSQL sont livrés dans un seul artefact Maven, `com.minos:minos-storage`, à la place de `com.minos:minos-storage-local` et `com.minos:minos-storage-postgresql` ([ADR 0068](../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4). Le nom des classes ne change pas, ni les packages `com.minos.storage.local.*` et `com.minos.storage.postgresql.*`, à l'exception des classes partagées par les deux backends (section suivante). Le service `StorageBackendProvider` du backend PostgreSQL est déclaré par l'assemblage `minos-app` : le JAR distribué `minos-code-intelligence-*-all.jar` le contient, et un hôte qui dépend de `com.minos:minos-api` n'a que le backend local, comme avant. Un projet qui déclarait l'un des deux anciens artefacts déclare `minos-storage` ; il reçoit alors le pilote PostgreSQL et Jackson dans son graphe de dépendances, que le backend local ne charge pas. Aucun artefact de relocation n'est publié : MINOS ne publie pas ses modules dans un dépôt Maven.

### Codec des snapshots et correspondance des chemins, version 1.3.0

Les classes que les deux backends de stockage partagent vivent dans deux packages de `com.minos:minos-storage` ([ADR 0068](../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4). Pour les classes qui existaient en 1.2.0, seul le package change : leur nom, leur comportement, les formats V1 et V2, le pointeur actif et le fichier de correspondance restent identiques à l'octet près. Un code qui importait l'une de ces classes met à jour son import.

| Package 1.2.0 | Package 1.3.0 | Classes |
|---|---|---|
| `com.minos.store` (`minos-storage-local`) | `com.minos.storage.codec` | `CodeKnowledgeSnapshotBinaryCodec`, `SnapshotCodec`, `SnapshotCodecV1`, `SnapshotCodecV2`, `SnapshotIntegrityService` |
| `com.minos.registry` (`minos-application`) | `com.minos.storage.home` | `ProjectPathMappingStore` |

`com.minos.storage.codec` contient aussi trois classes absentes de la 1.2.0 : `SnapshotCodecV3` (format V3, chaînes en UTF-8), `KnowledgeSnapshotCodecs` et `SnapshotBinaryPrimitives` (en-tête versionné, chaîne et compte des formats binaires).

### Export NEXUS par un cas d'usage applicatif, version 1.3.0

Aucune signature de `com.minos.api` ne change, et le contrat JSON de l'export NEXUS ([ADR 0020](../architecture/adr/ARCH-0020-minos-nexus-json-boundary.md)) ni la commande `minos nexus-export` non plus. Le constructeur de `com.minos.nexus.NexusExportService` prend l'application ouverte ; `export(Path)` et les constantes `MAX_*` sont inchangés. Un code qui construisait le service lui-même doit être modifié et recompilé (rupture de source et binaire) :

| Signature 1.2.0 | Signature 1.3.0 |
|---|---|
| `new NexusExportService(ProjectRegistry, CodeKnowledgeSnapshotStore)` | `new NexusExportService(MinosApplication)` |

La sélection de l'export est faite par `com.minos.application.export.KnowledgeExportUseCase`, que le service obtient par `KnowledgeExportUseCase.of(application)`.

### Accesseurs de `MinosApplication` réservés à l'application, version 1.3.0

Aucune signature de `com.minos.api` ne change, ni aucune sortie de la CLI, du serveur MCP ou du plan Docker. Deux accesseurs publics en 1.2.0 de la classe interne `com.minos.application.MinosApplication`, qui rendaient un port de `minos-engine`, ne sont plus publics : seules les classes de `com.minos.application` les appellent. Un code qui les appelait directement doit passer par la façade indiquée et être recompilé (rupture de source et binaire) :

| Accesseur retiré | Remplaçant |
|---|---|
| `gitIntelligence()` | `new LocalProjectGitQuery(application)` (`ProjectGitQuery`) |
| `hostedControlPlaneService()` | `teamControlPlane()` (`TeamControlPlane`) |

Le catalogue des providers et l'import SCIP, sans accesseur public en 1.2.0, s'obtiennent par `ProviderPlatformService.defaults(application)` et `new LocalProjectOperations(application)` (`import-scip`).

La correspondance des chemins du plan Docker se configure par `com.minos.application.ProjectPathMappingService.forHome(home).configure(mapping)`.

### Staging injecté du cycle SCIP, version 1.3.0

Aucune signature de `com.minos.api` ni de `com.minos.application.MinosApplication` ne change, et `MinosApplicationComposer.snapshotLifecycle` garde la sienne. La classe interne `com.minos.adapter.scip.runtime.ScipProjectSnapshotLifecycle` n'a plus qu'un constructeur, qui reçoit le magasin actif et le port `com.minos.store.StagingSnapshotStores` par lequel elle ouvre ses magasins de travail ([mise en œuvre de l'ADR 0068](../project/history/adr/mise-en-oeuvre/ARCH-0068.md)). Un code qui la construisait lui-même doit être modifié et recompilé (rupture de source et binaire) :

| Signature 1.2.0 | Signature 1.3.0 |
|---|---|
| `new ScipProjectSnapshotLifecycle(Path)` | `new ScipProjectSnapshotLifecycle(home, new FileSymbolSnapshotStore(home.resolve("symbol-snapshots")), FileSymbolSnapshotStore::new, ScipIndexerCatalog.javaTypeScriptDescriptors())` |
| `new ScipProjectSnapshotLifecycle(Path, CodeKnowledgeSnapshotStore, List<IndexerDescriptor>)` | `new ScipProjectSnapshotLifecycle(Path, CodeKnowledgeSnapshotStore, StagingSnapshotStores, List<IndexerDescriptor>)` |

`com.minos:minos-provider-scip` ne dépend plus de `com.minos:minos-storage` qu'en portée `test` : un projet qui recevait le stockage par cette dépendance le déclare lui-même.

### Port de lecture des snapshots ([ADR 0056](../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md)), version 1.3.0

Aucune signature de `com.minos.api` ni de `com.minos.application.MinosApplication` ne change. Les types publics de `com.minos.store` publiés depuis la 1.2.0 sont conservés : `SnapshotQueryView`, ses accesseurs `queryStore()` et `indexMetrics()`, `CodeKnowledgeSnapshotStore.loadActiveQueryView` et `ImpactAnalysisService.analyze(SnapshotQueryView, ImpactAnalysisRequest)` sont dépréciés (`@Deprecated(since = "1.3.0")`, sans retrait programmé) et rendent le même résultat ; leur remplaçant est `SnapshotReadView`, obtenue par `CodeKnowledgeSnapshotStore.loadActiveReadView`. Les lectures de `CodeKnowledgeStore` sont déclarées par sa super-interface `CodeKnowledgeReader` : un appelant compilé contre la 1.2.0 les résout toujours.

Quatre signatures de classes publiques internes prennent le port de lecture au lieu du port complet. Un appel compile sans changement (un `CodeKnowledgeStore` est un `CodeKnowledgeReader`), mais un code précompilé qui appelait l'une d'elles doit être recompilé (rupture binaire) :

| Signature 1.2.0 | Signature 1.3.0 |
|---|---|
| `new SymbolQueryService(CodeKnowledgeStore)` | `new SymbolQueryService(CodeKnowledgeReader)` |
| `new RelationshipQueryService(CodeKnowledgeStore)` | `new RelationshipQueryService(CodeKnowledgeReader)` |
| `new CodeSearchService(CodeKnowledgeStore, SourceReader)` | `new CodeSearchService(CodeKnowledgeReader, SourceReader)` |
| `ModuleFilterGuard.require(CodeKnowledgeStore, String, SymbolSearchCriteria)` | `ModuleFilterGuard.require(CodeKnowledgeReader, String, SymbolSearchCriteria)` |

### Packages internes renommés : un package, un module ([ADR 0044](../project/history/adr/0044-un-package-un-module.md))

Aucune signature de `com.minos.api` ne change : les contrats publics ne nomment que `com.minos.api.*` et
`com.minos.application.MinosApplication`, comme type opaque ; les accesseurs de `MinosApplication` sont internes. Les points d'entrée de processus gardent leur nom
(`com.minos.cli.MinosLauncher`, `com.minos.cli.DockerRuntimeBootstrap`,
`com.minos.integration.nexus.NexusExportBridgeMain`, `com.minos.mcp.MinosMcpServer`).

Seuls changent des packages internes : un code qui importait directement l'une de ces classes doit mettre
à jour ses imports. Le nom simple des classes ne change pas.

| Ancien package (module) | Nouveau package | Classes |
|---|---|---|
| `com.minos.adapter.scip` (`minos-engine`) | `com.minos.orchestration` | `ScipSymbolSnapshotRequest`, `ScipSymbolSnapshotReport` |
| `com.minos.git` (`minos-integration-git`) | `com.minos.integration.git` | `GitIntelligenceService`, `JGitCloneDeadline`, `JGitRemoteGitClient`, `JGitRemoteRepositoryMaterializer`, `RemoteCloneBudget`, `RemoteRepositoryCachePolicy` (le port `com.minos.git.GitIntelligence` ne bouge pas) |
| `com.minos.runtime` (`minos-runtime-local`) | `com.minos.runtime.local` | les 34 classes d'exécution locale (`CommandLocator`, `ProcessIndexerExecutor`, `WorkerSandboxBackends`, `LocalIsolatedIndexWorker`…) ; les ports d'engine (`ProviderRuntimeManager`, `ProviderRuntimeStatus`, `WorkerSandboxProbe`, `HostCommandLocator`) restent dans `com.minos.runtime` |
| `com.minos.store` (`minos-storage-local`) | `com.minos.storage.local.store` | `ActiveSnapshotRepository`, `EnvironmentHostedTenantKeyProvider`, `FileHostedControlPlaneStore`, `FileRuntimeObservationStore`, `FileSemanticVectorStore`, `FileSymbolSnapshotStore`, `ProjectMutationSemanticVectorStore`, `SnapshotCompactionService`, `SnapshotProjectLease`, `SnapshotRepository`, `SnapshotRetentionPolicy`, `SnapshotRetentionService` ; les codecs sont dans `com.minos.storage.codec` (section « Codec des snapshots et correspondance des chemins ») ; les ports et modèles d'engine (`CodeKnowledgeSnapshot`, `CodeKnowledgeSnapshotStore`, `InMemoryCodeKnowledgeStore`…) restent dans `com.minos.store` |
| `com.minos.registry` (`minos-storage-local`) | `com.minos.storage.local.registry` | `LocalProjectRegistry`, `InterProcessLocalProjectRegistry` ; `ProjectPathMappingStore` est dans `com.minos.storage.home` ; les ports d'engine (`ProjectRegistry`, `RegisteredProject`, `ProjectPathMappings`…) restent dans `com.minos.registry` |
| `com.minos.storage` (`minos-storage-local`) | `com.minos.storage.local` | `LocalStorageBackend`, `LocalStorageRetentionService`, `SerializedRuntimeObservationStore` ; les ports d'engine (`StorageBackend`, `StorageBackendConfiguration`, `StorageBackendProvider`, `MinosRuntimeSettings`…) restent dans `com.minos.storage` |
| `com.minos.orchestration` (`minos-storage-local`) | `com.minos.storage.local.orchestration` | `FileIndexStateStore`, `IndexRunRetentionPolicy`, `IndexRunRetentionService`, `ProjectIndexLease` ; les ports et modèles d'engine (`IndexStateStore`, `IndexingRun`, `ProjectIndexState`…) restent dans `com.minos.orchestration` |
| `com.minos.incremental` (`minos-storage-local`) | `com.minos.storage.local.incremental` | `FileProjectFingerprintSnapshotStore` ; les ports, modèles et services d'engine (`ProjectFingerprintSnapshotStore`, `FileFingerprint`, `ProjectFingerprintService`…) restent dans `com.minos.incremental` |
| `com.minos.dynamic` (`minos-application`) | `com.minos.application.dynamic` | `RuntimeIntelligenceService`, `RuntimeObservationEnvelopeCodec` ; le modèle et le port des observations runtime (`RuntimeObservationSession`, `RuntimeObservationStore`…) restent dans `com.minos.dynamic`, désormais dans `minos-engine` |
| `com.minos.semantic` (`minos-application`) | `com.minos.application.semantic` | `EmbeddingProvider`, `HybridContextBuilder`, `HybridSearchService`, `LocalHashEmbeddingProvider`, `OllamaEmbeddingProvider`, `SemanticDocumentFactory`, `SemanticIndexBudget`, `SemanticIndexService`, `SemanticSearchService` ; les types de domaine (`SemanticDocument`, `SemanticVector`, `SemanticVectorStore`…) restent dans `com.minos.semantic` |
| `com.minos.storage` (`minos-application`) | `com.minos.application` | `StorageBackends` (façade `open(StorageBackendConfiguration)`, signature inchangée) ; les ports d'engine (`StorageBackend`, `StorageBackendConfiguration`…) restent dans `com.minos.storage` |
| `com.minos.cli` (`minos-app`) | `com.minos.app` | `McpBackend`, `McpBackendConfiguration`, `McpBackendConfigurationStore`, `McpBackendRouter`, `DockerMcpTransport` ; `MinosLauncher` et `DockerRuntimeBootstrap` gardent `com.minos.cli` et passent dans le jar de `minos-cli`, qui déclare le SPI `com.minos.cli.McpLaunchRoute` (route `minos mcp`, fournie par `minos-app`) |
| `com.minos.integration.nexus` (`minos-nexus`) | `com.minos.nexus` | `NexusExportContract`, `NexusExportService`, `NexusSemanticSignalContract`, `NexusSemanticSignalService` ; le contrat JSON versionné (ADR 0020) ne change pas, et `NexusExportBridgeMain` garde `com.minos.integration.nexus` |

**Signatures publiques de `MinosApplication` touchées.** `MinosApplication` ne bouge pas, mais six de ses signatures publiques nomment des types renommés : les accesseurs `semanticIndexService()`, `semanticSearchService()`, `hybridSearchService()`, `hybridContextBuilder()` (désormais `com.minos.application.semantic.*`) et `runtimeIntelligenceService()` (désormais `com.minos.application.dynamic.RuntimeIntelligenceService`), ainsi que `MinosApplication.Builder.embeddingProvider(EmbeddingProvider)` (`com.minos.application.semantic.EmbeddingProvider`). Ce que chaque accesseur retourne est inchangé ; seul le package du type change. C'est une rupture de source et binaire pour un code qui appelle directement ces méthodes : il doit mettre à jour ses imports et être recompilé. Aucune signature de `com.minos.api` n'est concernée.

**Alias supprimés.** Les quatre alias dépréciés de `minos-cli` — `com.minos.cli.ProjectOperations`, `com.minos.cli.ProjectSymbolQuery`, `com.minos.cli.LocalProjectOperations`, `com.minos.cli.LocalProjectSymbolQuery` — n'existent plus : ils ne faisaient que déléguer aux types de `com.minos.application` du même nom, à utiliser directement.

### Constructeurs télescopiques retirés ([ADR 0045](../project/history/adr/0045-constructeur-unique-et-point-d-entree-nomme.md))

Aucune signature de `com.minos.api` ni de `com.minos.application.MinosApplication` ne change : `MinosApplication` est regroupée par domaine en interne, et ses accesseurs gardent nom, type et instance retournée.

Deux classes publiques internes n'ont plus qu'un constructeur, privé, et un point d'entrée nommé. Les cinq constructeurs publics suivants n'existent plus (rupture de source et binaire pour un code qui les appelait directement) :

| Constructeur retiré | Remplaçant |
|---|---|
| `new LocalProjectArchitectureQuery(ProjectRegistry, CodeKnowledgeSnapshotStore)` | `LocalProjectArchitectureQuery.defaults(registry, snapshots, new ProjectDiscoveryService())` |
| `new LocalProjectArchitectureQuery(ProjectRegistry, CodeKnowledgeSnapshotStore, ProjectDiscoveryService)` | `LocalProjectArchitectureQuery.defaults(registry, snapshots, discovery)` |
| `new LocalProjectArchitectureQuery(ProjectResolver, CodeKnowledgeSnapshotStore, ProjectDiscoveryService)` | `LocalProjectArchitectureQuery.defaults(registry, snapshots, discovery)` (la résolution est construite sur le registre) |
| `new MinosCli(ProjectSymbolQuery)` | `MinosCli.builder(symbolQuery).build()` |
| `new MinosCli(ProjectSymbolQuery, ProjectOperations, ProjectArchitectureQuery, ProjectImpactQuery)` | `MinosCli.builder(symbolQuery).projectOperations(...).architectureQuery(...).impactQuery(...).build()` |

Un collaborateur de `MinosCli` que l'on ne fournit pas laisse sa commande « not configured in this CLI bootstrap », comme l'ancien `null` ; les mutateurs du `Builder` refusent `null`. Le contrat de la ligne de commande (`MinosCli.run`) ne change pas.

### Identifiants internes sans numéro de jalon ([règle des scripts de jalon](../developer/milestone-artifacts.md)), version 1.3.0

Aucune signature de `com.minos.api` ni de `com.minos.application.MinosApplication` ne change, et aucune sortie de la CLI, du serveur MCP ni du plugin IntelliJ (les identifiants d'action `Minos.*` sont conservés). Des méthodes et constantes publiques de classes internes perdent leur numéro de jalon, sans alias déprécié : un code qui les appelait directement doit être modifié et recompilé (rupture de source et binaire). Les listes et ensembles rendus sont identiques, dans le même ordre.

| Signature retirée | Remplaçant |
|---|---|
| `ScipIndexerCatalog.qualifiedM24Providers()` | `ScipIndexerCatalog.qualifiedProviders()` |
| `ScipIndexerCatalog.qualifiedM24Descriptors()` | `ScipIndexerCatalog.qualifiedDescriptors()` |
| `ScipIndexerCatalog.qualifiedM17Providers()` | `ScipIndexerCatalog.regressionReplayProviders()` |
| `ScipIndexerCatalog.qualifiedM17Descriptors()` | aucun (méthode sans appelant) : `regressionReplayProviders().stream().map(IndexerProvider::descriptor).toList()` |
| `ScipIndexerCatalog.qualifiedM1Descriptors()` | `ScipIndexerCatalog.javaTypeScriptDescriptors()` |
| `ScipIndexerCatalog.registerQualifiedM1(IndexerRegistry)` | `ScipIndexerCatalog.registerJavaTypeScript(IndexerRegistry)` |
| `BuildDescriptorPolicy.m24Defaults()` | `BuildDescriptorPolicy.currentDefaults()` |
| `BuildDescriptorPolicy.m17Defaults()` | `BuildDescriptorPolicy.legacyDefaults()` |

`ScipIndexerCatalog` est dans `com.minos.adapter.scip` (`minos-provider-scip`), `BuildDescriptorPolicy` dans `com.minos.incremental` (`minos-engine`). Le gate `scripts/quality/check-milestone-identifiers.py` refuse désormais un numéro de jalon dans un nom de production.
