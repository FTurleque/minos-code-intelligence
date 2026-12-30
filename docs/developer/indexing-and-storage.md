# Indexation, lifecycle et stockage

M14 relie désormais le lifecycle interne historique à une exécution réelle de providers.

## Parcours autonome

```mermaid
sequenceDiagram
    participant C as ProjectIndexingUseCase
    participant D as ProjectDiscoveryService
    participant N as IndexerRegistry
    participant P as IncrementalIndexingPlanner
    participant L as IndexingLifecycleService
    participant E as IndexerExecutor
    participant ST as ScipProjectSnapshotLifecycle
    participant W as StagingSnapshotStores
    participant S as CodeKnowledgeSnapshotStore (actif)

    C->>D: discover(projectRoot)
    C->>N: negotiate(discovery, requirements)
    C->>P: plan(invalidation, negotiation)
    alt NONE
        P-->>C: no run
    else FULL / INCREMENTAL qualifié
        C->>L: executePlanned(...)
        loop providers
            L->>E: execute(request)
            E-->>L: stable IndexingArtifact
        end
        L->>ST: stage(artifacts)
        ST->>W: open(staged-snapshots/{run}/providers/…, puis …/project)
        ST-->>L: stagedSnapshotId
        L->>ST: promote(project, run, stagedSnapshot)
        ST->>W: open(staged-snapshots/{run}/project)
        ST->>S: publish active project snapshot
    end
```

Le chemin manuel M9 reste disponible séparément via `import-scip`.

## Discovery et négociation

`ProjectDiscoveryService` détecte langages, build systems et modules.

`IndexerRegistry` reste fournisseur-indépendant et choisit un provider uniquement si :

- le langage est supporté ;
- le build est compatible avec la qualification ;
- les capacités demandées sont présentes ;
- le niveau de qualification est admissible ;
- la priorité déterministe le place devant les autres candidats compatibles.

Un override CLI `--provider` réduit le catalogue considéré ; il ne contourne pas les contraintes de qualification.

## Runtime providers M14

Le runtime est séparé de l'orchestration :

```text
IndexerRegistry        = sait quel provider choisir
ProviderRuntimeManager = sait si son runtime est disponible/installable
IndexerExecutor        = sait exécuter un provider choisi
```

`ProcessIndexerExecutor` ne connaît aucun type SCIP. Il reçoit un `IndexerProcessPlan` construit par l'adapter provider.

Responsabilités génériques :

- working directory explicite ;
- arguments sans shell implicite ;
- adaptation `.cmd/.bat` Windows via `cmd.exe` lorsque nécessaire ;
- environnement contrôlé ;
- timeout ;
- stdout/stderr capturés ;
- destruction du process tree en cas de timeout ;
- préservation d'un artefact préexistant dans le projet ;
- copie du nouvel artefact sous `<MINOS_HOME>/runs/<runId>/<provider>/` ;
- métadonnées d'exécution et masquage minimal des arguments sensibles.

### Racines de lecture et fichiers masqués du plan

Un `IndexerProcessPlan` peut déclarer des **racines de lecture** (`readOnlyRoots`, répertoires que le provider lit sans jamais les écrire) et des **fichiers masqués** (`maskedFiles`, présentés vides). Le constructeur à cinq composantes n'en déclare aucun ; `withCommand` et `withEnvironment` les conservent, et chaque transformateur de plan passe par eux. `ProcessIndexerExecutor` refuse un plan dont un transformateur a perdu ces déclarations.

- `LinuxBubblewrapWorkerSandboxBackend` revérifie chaque racine juste avant de construire sa commande (chemin absolu, répertoire existant, aucun lien, composants appartenant à l'utilisateur ou à root et non inscriptibles par d'autres comptes, aucun chevauchement avec l'espace de travail, l'artefact, le run ou `MINOS_HOME`), la monte par `--ro-bind` vers elle-même après les montages inscriptibles, puis lie `/dev/null` sur chaque fichier masqué existant. Le réseau reste celui de la politique du plan.
- `WindowsAppContainerWorkerSandboxBackend`, `WindowsJobObjectProcessOwnership` et la propriété cgroup Linux sans bac à sable OS refusent un plan qui en déclare, avant tout fichier de plan, octroi ou processus.

Seul scip-java en déclare aujourd'hui (ADR SEC-0076) ; un autre usage (Gradle, NuGet) demande sa propre décision.

## Providers SCIP gérés

### TypeScript

Le runtime géré installe `@sourcegraph/scip-typescript` sous `MINOS_HOME/tools` sans modifier le PATH global.

MINOS exige `node`/`npm` mais ne lance jamais automatiquement l'installation des dépendances métier du projet.

### Java

Le runtime géré utilise Coursier pour lancer la version de `scip-java` verrouillée par M14.

Le projet doit fournir son JDK via `JAVA_HOME` et appartenir au périmètre de build qualifié. M14 ne transforme pas le runtime Java embarqué de MINOS en JDK du projet.

Hors Windows, le build Maven est hors ligne (ADR SEC-0076) : `ScipJavaMavenOffline` valide la désignation `minos.scip.java.maven-repository` (lue par `minos-bootstrap` dans les réglages de MINOS) et le Maven 3.9.x du `PATH`, écrit dans le run un `settings.xml` constant par `PrivateLocalStorage` et un dépôt de tête vide, puis le plan passe à scip-java, après `--`, `--batch-mode --offline -s … -gs … -Dmaven.repo.local=… -Dmaven.repo.local.tail=… clean verify -DskipTests`. Le dépôt désigné est la seule racine de lecture du plan ; `conf/settings.xml` et `conf/toolchains.xml` du Maven résolu sont masqués. Tout refus survient avant la copie du projet.

## Lifecycle d'un projet

```mermaid
stateDiagram-v2
    [*] --> NEVER_INDEXED
    NEVER_INDEXED --> INDEXING
    INDEXING --> READY: premier snapshot promu
    INDEXING --> FAILED: échec initial
    READY --> REFRESHING: refresh
    REFRESHING --> READY: nouveau snapshot promu
    REFRESHING --> STALE: refresh échoué
    STALE --> REFRESHING
    FAILED --> INDEXING
```

- `NEVER_INDEXED` : aucune connaissance active ;
- `INDEXING` : premier run en cours ;
- `REFRESHING` : refresh avec ancien snapshot encore actif ;
- `READY` : snapshot actif valide ;
- `STALE` : refresh échoué, ancien snapshot conservé ;
- `FAILED` : aucun snapshot utilisable après échec initial.

`FileIndexStateStore` rend ces états et les runs persistants entre processus CLI.

## États d'un run

```text
Status: RUNNING | SUCCEEDED | FAILED
Phase : PROVIDER_EXECUTION | STAGING | PROMOTION | COMPLETED
```

Un run `SUCCEEDED` est `COMPLETED` et possède un `activeSnapshotAfter`.

## Staging M14

Le chemin d'import direct historique :

```text
SCIP -> normalize -> active store
```

n'est plus utilisé par le parcours autonome.

Le parcours M14 est :

```text
artifact provider A ─┐
artifact provider B ─┼→ normalisation temporaire
                     ↓
            faits providers normalisés
                     ↓
            assemblage snapshot projet
                     ↓
                 staging
                     ↓
             promotion atomique
                     ↓
               active store
```

`ScipProjectSnapshotLifecycle` normalise chaque artefact dans un magasin de travail, puis publie le snapshot fusionné dans le magasin de mise en place ; la promotion le relit et le publie dans le magasin actif. Le cycle ne crée aucun magasin : il reçoit le magasin actif du backend choisi et ouvre ses magasins de travail par le port `StagingSnapshotStores` du moteur, sous `staged-snapshots/<run>` seulement. `minos-bootstrap` y passe `FileSymbolSnapshotStore::new` pour les deux backends : le travail de mise en place reste sur fichiers sous `MINOS_HOME`, et une promotion reprise par un autre processus relit le même arbre. Les collisions d'identifiants sont rejetées explicitement ; aucune fusion implicite contradictoire n'est effectuée.

## Promotion atomique

La règle ADR-0006 reste inchangée : **aucun nouveau snapshot n'est annoncé actif tant que tous les providers, le staging et la promotion n'ont pas réussi**.

En cas d'échec de refresh, l'ancien snapshot reste actif et l'état devient `STALE`.

## Fingerprints et indexation incrémentale

Le planner M7 reste source de vérité :

```text
NONE
FULL
INCREMENTAL
```

`INCREMENTAL` n'est permis que si tous les providers sélectionnés déclarent explicitement la capacité qualifiée.

Pour les runtimes M14 initiaux, cette capacité n'est pas revendiquée. Le comportement conservateur est donc :

```text
aucun changement -> NONE
changement       -> FULL
```

Le fingerprint n'est promu qu'après succès du run et si le workspace n'a pas changé pendant l'indexation.

## CLI

Parcours normal :

```text
minos index <project>
minos index <project> --dry-run
minos index <project> --force-full
```

Parcours de diagnostic/compatibilité :

```text
minos import-scip <project> --file <index.scip> --provider <id>
```

`index --scip` reste temporairement accepté avec warning de dépréciation.

Un import explicite rattache les symboles locaux à leur module par la règle de l'indexation autonome :
`LocalProjectOperations` découvre le projet et construit `ModuleAssignmentRule`, `ScipSymbolSnapshotRequest` la porte, et
`ScipSymbolSnapshotImporter` l'applique, seul endroit pour les deux voies. Un module imposé et une règle non vide s'excluent.

Son identifiant par défaut est `scip-<24 hexa>-<12 hexa>` (`ImportedSnapshotId`). La première partie vient de l'artefact ; la
seconde, du module imposé, du provider et de sa version, de l'empreinte de la règle et de `INGESTION_REVISION`. **Augmenter cette
révision** dès que l'ingestion publie d'autres faits pour le même artefact : sinon, son réimport est un conflit d'identité sous
PostgreSQL. L'importeur compare la première partie à l'artefact figé, aussi pour l'ancienne forme `scip-<24 hexa>`.

## Stockage M14

Selon les fonctionnalités utilisées :

```text
<MINOS_HOME>/
├── registry/
├── symbol-snapshots/
├── fingerprint-snapshots/
├── index-state/
├── staged-snapshots/
├── runs/
├── cli-index-history/
└── tools/
```

`cli-index-history/` garde l'historique du dernier import SCIP de chaque projet. `minos-application` le lit et l'écrit par le port `com.minos.orchestration.IndexImportHistoryStore` (`minos-engine`) ; l'implémentation fichier, `com.minos.storage.home.FileIndexImportHistoryStore` (`minos-storage`), seule détentrice du nom du dossier, des clés et des bornes de lecture, est fournie par `MinosApplicationComposer.indexImportHistoryStore(home)` pour tout backend, PostgreSQL compris.

Le code de requête dépend uniquement du snapshot MINOS actif, jamais du fichier SCIP brut.

### Rôle d'inspection PostgreSQL (pgAdmin)

Le runtime Docker peut donner à pgAdmin un rôle PostgreSQL `minos_inspect` ([guide utilisateur](../user/inspecter-postgresql-avec-pgadmin.md)). `PostgresSchemaMigrator` ne crée ni rôle ni droit : le rôle est créé par l'action d'administration `EnablePgAdmin` de `docker/scripts/mcp-lifecycle.ps1`, qui envoie à `psql` le script `$InspectRoleSql` (retrait : `$InspectRoleRemovalSql`). Ces deux blocs sont la source unique ; `PostgresInspectionRoleTest` (`minos-storage`) les lit dans ce fichier et les exécute contre PostgreSQL.

Le script accorde `SELECT` sur une **liste fermée** de tables et, pour `projects`, de colonnes ; il ne pose aucun `ALTER DEFAULT PRIVILEGES`. Conséquence pour toute montée de version du schéma :

- une table nouvelle reste invisible à pgAdmin tant qu'elle n'est pas ajoutée à la liste ;
- une colonne ajoutée à une table déjà accordée devient lisible aussitôt : **relire `$InspectRoleSql` à chaque migration** et passer la table en droits par colonne si la colonne ne doit pas être lue (chemin du poste, secret, contenu binaire) ;
- le test affirme la liste exacte des tables lisibles : il échoue si le script et la liste attendue divergent.

## Mesurer un gros snapshot

Deux `main` et un test des sources de `minos-storage`, hors `verify` (leur nom ne correspond à aucun motif Surefire), mesurent ce qu'un snapshot de plusieurs centaines de Mio coûte à lire et à mettre en cache. Un snapshot au-dessus du plafond de persistance (400 Mio, `SnapshotLimits`) ne se publie ni ne se lit : le mesurer demande un build dont le plafond (`SnapshotBinaryCodecSupport.MAX_PERSISTED_SNAPSHOT_BYTES`) est relevé localement, jamais commité.

| Outil | Rôle |
|---|---|
| `LargeSnapshotMeasurement` (`com.minos.storage.local.store`) | taille persistée, tas retenu par la vue avec l'index des arêtes, pic de tas au chargement, lectures successives et état du cache ; mode `synthetic <racine> <fichiers>` ou `existing <MINOS_HOME>/symbol-snapshots <projectId>` |
| `LargePostgresSnapshotMeasurement` (`com.minos.storage.postgresql.snapshot`) | publication d'un snapshot du magasin fichier, ou d'un dépôt synthétique, dans le store PostgreSQL, pic de tas du pilote pendant le rapatriement de la charge utile (huit rapatriements, rapport au poids de la charge utile), puis lectures successives ; serveur de test de `scripts/dev/start-test-postgres.sh` ; lancé par `-Dtest=LargePostgresSnapshotMeasurement` avec `-Dminos.largeSnapshot.store=… -Dminos.largeSnapshot.project=…` ou `-Dminos.largeSnapshot.files=<fichiers>` |
| `SnapshotReadCeilingTest` (`com.minos.storage.codec`) | exécuté par `verify` : le plafond borne aussi la lecture, sans chemin dans le message |

Le classpath du `main` sur poste Windows ajoute `minos-storage/src/test/platform-access-control` (fournisseur de contrôle d'accès des tests du module).

Mesures du 2026-11-07, `develop` `2e3da18b`, JDK 21.0.12.1, Windows, plafond relevé à 1 Gio dans un build jetable. Snapshot réel : `morpheus-engine` (1 488 fichiers Java, 60 472 symboles, 488 477 occurrences) ; snapshot synthétique : `QueryViewWeightFixtures`, 3 300 fichiers.

| Mesure | `morpheus-engine` (réel) | Synthétique (3 300 fichiers) |
|---|---|---|
| Taille persistée | 356 038 984 octets (339,5 Mio) | 330 621 486 octets (315,3 Mio) |
| Tas retenu par la vue, index des arêtes compris | 374 738 864 octets, soit 1,05 fois le fichier | 484 663 400 octets, soit 1,47 fois le fichier |
| Somme des comptes du poids estimé (1 024 par symbole et par relation, 640 par occurrence) | 363,4 Mio, soit 1,02 fois le tas retenu | 669 Mio, soit 1,45 fois |
| Lecture à froid, magasin fichier | 3,5 s | 4,2 s |
| Lectures suivantes | 3,0 à 3,2 s : la vue est refusée par le cache (poids estimé au-dessus de 512 Mio), 5 chargements complets pour 5 lectures | 3,3 à 3,9 s, même refus |
| Plus petit tas qui charge une vue | 512 Mo | non mesuré |
| Deux vues chargées en même temps | `OutOfMemoryError` sous 512 et 640 Mo, passe sous 768 Mo | non mesuré |
| Publication PostgreSQL (356 Mo), deux essais | 10,4 à 12,1 s | non mesuré |
| Lecture PostgreSQL | 9,5 à 13,7 s à chaque lecture (aucune mise en cache) | non mesuré |

Lecture : sur un corpus réel le tas retenu est proche de 1,05 à 1,14 fois le fichier (1,14 sur le code de production de MINOS, ADR 0047) ; le corpus synthétique, riche en relations, atteint 1,47. Le poids estimé est le plus grand de la somme des comptes et du produit d'une amplification par la taille du fichier : sur le corpus réel mesuré, la somme des comptes suffit déjà à ne pas sous-évaluer.

Mesures du 2026-11-07 avec un build non modifié de `develop` `bc2995a8` (persistance 400 Mio, cache 512 Mio), même JDK, poste de 48 Go (tas par défaut de la JVM : 12 Gio), import du SCIP de `morpheus-engine` (51,9 Mo) dans un `MINOS_HOME` temporaire :

| Mesure | Résultat |
|---|---|
| `import-scip` sous `-Xmx512m` | refusé avant décodage, rien d'écrit : `SCIP index exceeds safe decode heap budget`, estimation de 196 274 198 octets pour un budget de 178 956 970 (le tiers du tas) |
| `import-scip` sous `-Xmx576m`, `640m`, `768m`, `1g` et le tas par défaut | publié en 10,1 à 11,3 s |
| Occupation du tas avant une collection, tas par défaut | 1 432 à 1 451 Mio ; la JVM laisse croître un grand tas, ce chiffre n'est pas un minimum |
| Sonde MCP à trois appels `minos_find_symbols`, tas par défaut puis `-Xmx768m` | premier appel en 4 156 et 4 206 ms (chargement de la vue), deux suivants en 54 à 62 ms (vue en cache) |
| Ré-import du même SCIP, trois fois | un seul snapshot, adressé par son contenu : 339,5 Mio sur disque |
| Import de quatre variantes distinctes par `import-scip` | cinq snapshots conservés, 1 697,7 Mio : le build `bc2995a8` ne compacte qu'à l'indexation |
| `QueryViewWeightTest` avec `-Dminos.queryViewWeight.print=true` (150 fichiers, 14,8 à 15,0 Mo persistés) | tas retenu de 1,43 (ascii, latin1) à 1,48 (cjk) fois le fichier ; poids estimé de 1,53 à 1,57 fois le tas retenu ; amplification V3 seule de 0,84 à 0,88 |

Un import publié applique la même rétention que l'indexation : `PublishedSnapshotRetention` (`minos-application`) sert à `LocalProjectOperations.importScipLocked` et aux deux chemins de succès de `ProjectIndexingUseCase`. Quatre imports distincts laissent l'actif et deux historiques (`minos-cli/src/test/java/com/minos/cli/ImportScipRetentionTest.java`) ; un verrou occupé laisse l'import réussi avec un diagnostic sans cause ni chemin.

## Budget de mémoire des vues

Un processus a un seul budget de mémoire des vues de snapshot (`QueryViewMemoryBudget.shared()`, `com.minos.storage.codec`), commun aux deux stores (`FileSymbolSnapshotStore`, `PostgresCodeKnowledgeSnapshotStore`) et à toutes leurs instances, magasins de travail SCIP compris. Il vaut une fraction du tas maximal (`Runtime.maxMemory()`) : propriété système `minos.storage.viewHeapPercent`, puis variable `MINOS_VIEW_HEAP_PERCENT`, 50 par défaut ; une valeur qui n'est pas un entier de 10 à 80 fait échouer chaque chargement de vue (`MINOS_VIEW_HEAP_PERCENT (or -Dminos.storage.viewHeapPercent) must be an integer from 10 to 80`), sans repli. Le fichier de configuration de `MINOS_HOME` n'est pas lu : le tas est un fait du processus.

| Étape | Magasin fichier | PostgreSQL |
|---|---|---|
| Avant toute lecture de la charge utile | pointeur actif, présence du fichier, `Files.size` | métadonnées avec `octet_length(payload)` et les 8 octets d'en-tête ; une taille hors `[1, plafond de persistance]` est refusée (`snapshot payload exceeds persisted byte limit: <taille>/<plafond>`) sans demander la charge utile ni créer de fichier temporaire |
| Lecture de la charge utile | le fichier désigné par le pointeur, revérifié après la construction | la ligne désignée par `(project_id, snapshot_id, sha256)` des métadonnées ; si cette version n'est plus active, aucune ligne ne revient : la réservation est libérée et la résolution reprend depuis les métadonnées (4 tentatives au plus) |
| Réservation | poids estimé de la vue | le plus grand du poids estimé et du transitoire du pilote pendant le rapatriement (`SnapshotLimits.fetchTransientBytes`, 310 % de la charge utile : pire cas mesuré de 305 %, avant que le pilote passe au rapatriement binaire d'une requête préparée côté serveur) |
| Vue sous le plafond effectif du cache | mise en cache : la réservation devient du poids résident sous le verrou du budget | idem |
| Vue au-dessus du plafond effectif, sous le budget | retenue seule par le store (`BudgetedViewCache`), qui vide son cache : la réservation devient du poids résident, la vue sert les lectures suivantes et part à l'éviction du budget, à une publication du projet ou à l'arrivée d'une autre vue | idem |
| Erreur, pointeur ou version déplacés | la réservation est libérée | idem |

Une réservation plus lourde que tout le budget est refusée aussitôt (`SnapshotMemoryExhaustedException`, `minos-domain`, message `insufficient memory to load this snapshot: …` qui donne poids, budget, pourcentage et tas, et nomme `-Xmx`, `-XX:MaxRAMPercentage` et `MINOS_VIEW_HEAP_PERCENT`). Une réservation qui ne tient pas à côté des autres vide d'abord les vues en cache de tous les stores inscrits, puis attend une libération au plus `SnapshotLimits.VIEW_ADMISSION_WAIT` (30 s), et échoue alors par `insufficient memory to load this snapshot now: …`. Le plafond effectif du cache d'un store vaut le plus petit de `SnapshotLimits.maxQueryCacheWeightBytes()` (512 Mio) et du budget ; c'est lui que rapportent `cacheStats()` et `queryCacheStats()`. L'invariant `requireCacheCoversPersistable` porte sur le plafond configuré, jamais sur le plafond effectif, et sur la seule amplification : ni l'index des arêtes entrantes (96 octets par relation, plus 1 024 fixes) ni la somme des comptes n'y entrent, puisque le nombre de relations d'un snapshot persistable n'est pas borné. `SnapshotLimits.viewWeightBytes` est l'estimation commune aux deux stores ; `largestPersistableViewWeightBytes(symboles, occurrences, relations)` la donne pour un snapshot V3 de la taille du plafond de persistance. `cacheStats()` et `queryCacheStats()` rapportent le poids de la vue retenue seule (`heldWeightBytes`). La CLI rend le message avec le code de sortie 1, le serveur MCP le rend tel quel (`error: insufficient memory…`) au lieu de l'erreur générique.

Ordre des verrous : le verrou de projet d'un store, puis le verrou du budget, puis le verrou du cache du store ; un store n'appelle jamais le budget en tenant son verrou de cache. Une vue vidée du cache mais encore tenue par une requête en cours n'est plus comptée : la marge du budget (la moitié du tas) la couvre.

Preuves : `QueryViewMemoryBudgetTest` (réglage, refus, attente, éviction, conversion), `BudgetedViewCacheTest`, `FileSymbolSnapshotStoreViewBudgetTest` et `PostgresCodeKnowledgeSnapshotStoreViewBudgetTest` (vue retenue seule et comptée, libérée par l'éviction ou la publication ; côté PostgreSQL, version remplacée entre les métadonnées et la charge utile), et `QueryViewAdmissionChildJvmTest`, qui lance une JVM fille `-Xmx256m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` sur deux snapshots de 148 Mio chargés au même instant : sans admission elle meurt d'une `OutOfMemoryError` (code 3), avec un budget de 80 % du tas elle se termine avec le code 0. `LargeSnapshotMeasurement` rapporte le plafond effectif (`cache.maximum.bytes`) et le pic de tas d'une vue admise.

## Lire un snapshot conservé

La rétention garde l'actif et deux historiques (`PersistentRetentionPolicy`). `CodeKnowledgeSnapshotStore` les lit par deux méthodes, qui ont un comportement par défaut limité à l'actif :

- `retainedSnapshots(projectId)` rend l'actif, puis les historiques du plus récent au plus ancien, avec leur date de publication. Aucun symbole n'est décodé.
- `readRetained(projectId, snapshotId, reader)` donne un snapshot décodé et vérifié à `reader`, puis le libère. Elle rend vide quand le snapshot n'est pas conservé. `reader` ne doit pas garder le snapshot : la réservation de mémoire prend fin avec lui.

| Étape | Magasin fichier | PostgreSQL |
|---|---|---|
| Identifiant | dans l'en-tête du fichier ; le nom du fichier n'en porte que l'empreinte | colonne `snapshot_id` |
| Date et ordre | date du fichier ; à égalité, le nom | colonne `created_at` |
| Même identifiant dans deux formats | un seul est rendu : l'actif, sinon le plus récent | sans objet : une ligne par identifiant |
| Nombres d'entités, pour le poids | une première lecture du fichier les compte en sautant les champs, avec un tampon fixe | colonnes |
| Empreinte attendue | dans le nom du fichier | colonne `sha256` |

La taille est contrôlée avant toute lecture de la charge utile. Le poids réservé est celui qu'aurait la vue active du même contenu, dans le budget commun de la section précédente, et il est rendu même après un échec. Rien n'entre dans le cache de vues : la vue active reste servie sans rechargement.

Aucun bail ne protège une lecture : la rétention peut effacer le snapshot entre la liste et la lecture, qui rend alors vide. Un bail ferait attendre une indexation. Un fichier historique dont l'en-tête est illisible fait échouer la liste par le nom du fichier, il n'est pas ignoré. L'identité (projet et identifiant) est contrôlée de nouveau sur le snapshot décodé. Le nombre de références d'une entité ne compte dans le poids que par la taille du fichier, comme pour la vue active. Publier de nouveau un contenu déjà conservé change la date de son fichier mais pas `created_at` : l'ordre des deux magasins peut alors différer, comme pour la rétention.

## Parts du tas des caches applicatifs

Hors du budget des vues, chaque cache applicatif garde au plus le plus petit de son plafond configuré et de sa part du tas maximal (`HeapShare`, `minos-engine`, `com.minos.store.cache`). Les parts ont été fixées sur une mesure du tas retenu (`ApplicationCacheMeasurement`, sources de test de `minos-bootstrap`, lancé à la demande), qui montre que chaque estimation majore le retenu.

| Terme | Part du tas | Plafond configuré | Sous 1 076 Mio de tas |
|---|---|---|---|
| Budget des vues (`QueryViewMemoryBudget`) | 50 % | — | 538 Mio |
| Marge de décodage d'une vue | 34 % | — | 366 Mio |
| Corpus hybride et corpus de documents, dans un seul cache (`CorpusCache`) | 6 % | 256 Mio | 64,6 Mio |
| Graphe de programme (`ProgramGraphService`) | 2 % | 256 Mio | 21,5 Mio |
| Empreintes Java (`FingerprintConstrainedJavaProgramGraphProvider`) | 1 % | 128 Mio | 10,8 Mio |
| Projection décodée (`FileSemanticProjectionStore`) | 1 % | 256 Mio | 10,8 Mio |
| Vecteurs de requête (`SemanticSearchService`) | 1 % | 8 Mio | 8 Mio |
| Index vectoriel local (`FileSemanticVectorStore`) | 2 % | 256 Mio | 21,5 Mio |
| Travail des requêtes | 3 % | — | 32,3 Mio |

Une entrée plus lourde que son plafond n'est pas gardée ; la requête rend le même résultat. Une projection dont le poids décodé estimé (56 octets par point plus deux fois la taille du fichier) dépasse sa part est refusée avant décodage (`SemanticProjectionStore.ProjectionTooLargeException`). L'explorateur ne garde aucune table de symboles : il décrit les documents d'une page par les lectures indexées de la vue active (`findSymbolById`, `findFileSymbols`), et une vue évincée part avec ses symboles. `M29DockerQueryImageContractTest` vérifie que la somme tient sous le tas par défaut, en stockage local et PostgreSQL ; `WeightedCacheInventoryTest` refuse un cache pondéré de production qui ne passe pas par `HeapShare` sans figurer dans sa liste fermée.

Limites : la construction d'un cache alloue au-delà de sa part (corpus : 2,4 fois son poids retenu), et une recherche sur un index local plus lourd que son cache le décode en entier à chaque requête (451 à 479 Mio mesurés sous 1 076 Mio de tas).

## Cohérence concurrente

`IndexingLifecycleService` sérialise les runs par projet dans une instance : un projet déjà `INDEXING` ou `REFRESHING` ne peut pas démarrer un second run concurrent.

Le store persistant rend l'état observable entre processus. Une protection inter-processus stricte par verrou OS n'est pas ajoutée par M14 ; l'exploitation normale doit éviter deux commandes d'indexation concurrentes sur le même projet.

## Ajouter un provider

1. déclarer un `IndexerDescriptor` et ses capacités réellement prouvées ;
2. adapter/normaliser son format sans faire fuiter ses types dans `orchestration` ;
3. fournir un diagnostic/runtime géré ou externe ;
4. construire son `IndexerProcessPlan` ;
5. qualifier FULL et INCREMENTAL séparément ;
6. produire une fixture et un replay réel ;
7. conserver staging et promotion projet atomique.
