# Capacité `persistance-snapshots` — dossier durable

Spec de référence : [openspec/specs/persistance-snapshots/spec.md](../../../../openspec/specs/persistance-snapshots/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
V12 relue, V13 à V15 ajoutées sur la base `0a664457e` (2026-12-26) ; V13 et V15 relues, V16 ajoutée sur la base
`78edbddd5` (2026-12-29) ; V17 et V18 ajoutées sur la base `05b47f394` (2026-12-30).

## Objet et périmètre

[Exigence] Les snapshots de connaissance et l'état d'indexation sont persistés de façon atomique et vérifiée, dans
le backend local (fichiers) comme dans le backend PostgreSQL : un arrêt brutal laisse l'actif précédent intact, un
snapshot altéré n'est ni publié ni mis en cache, les deux backends partagent le même codec versionné, les
migrations sont rejouables, et les lectures de statut ne chargent pas le snapshot. Acteurs : l'indexation (qui
publie), les requêtes (qui lisent la vue active), l'opérateur (migrations, rétention). Hors périmètre : la
production des faits par les providers.

[Existant vérifié] Les deux backends sont des packages du module `minos-storage` (`com.minos.storage.local`,
`com.minos.storage.postgresql`, `com.minos.storage.codec`) ; les dossiers `minos-storage-local` et
`minos-storage-postgresql` ne sont pas des modules du reactor.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V10, V13 (échec d'ouverture PostgreSQL), V17 (snapshot conservé) |
| Séquence nominale et refus | V1, V4, V5, V6, V8, V9, V18 (snapshot conservé) |
| Activité ou décision | V3, V12, V14 (échec d'ouverture PostgreSQL), V16 (refus de configuration PostgreSQL) |
| Domaine | V11, V15 (échec d'ouverture PostgreSQL) |
| États | V7 |
| Persistance | V2 |
| Packages | V10 (les packages de `minos-storage` y sont nommés) |
| Cas d'utilisation | Non applicable : aucun acteur n'appelle le stockage directement ; le seul geste de l'utilisateur dessiné ici est `import-scip` (V4) |
| Déploiement | Couvert par [deployment-native](../deployment-native.md) pour `MINOS_HOME` et par [deployment-docker-connecte](../application/deployment-docker-connecte.md) pour `minos-postgres` |
| Contexte externe | Couvert par [c4-context](../c4-context.md) : PostgreSQL y est le seul système externe du stockage |

### Comment un snapshot est-il publié sans jamais laisser un actif incohérent ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un arrêt brutal pendant une
publication laisse le snapshot actif précédent intact », « Un snapshot altéré n'est ni publié ni mis en cache »,
« La mise en place SCIP passe par des magasins de travail injectés », « Les deux backends lisent et écrivent les
snapshots par le même codec »

```mermaid
sequenceDiagram
  autonumber
  participant X as "IndexingSnapshotPublication"
  participant LC as "ScipProjectSnapshotLifecycle"
  participant ST as "FileSymbolSnapshotStore"
  participant SR as "SnapshotRepository / ActiveSnapshotRepository"
  X->>X: run en phase STAGING (saveRun)
  X->>LC: stage (magasins de travail sous staged-snapshots/run)
  X->>X: run en phase PROMOTION (saveRun)
  X->>LC: promote(projet, run, snapshot mis en place)
  alt snapshot mis en place absent ou identifiant différent
    LC-->>X: refus, snapshot actif inchangé
  else
    LC->>ST: publish
    ST->>ST: codec versionné choisi, écriture de .snapshot-*.tmp, taille vérifiée
    ST->>SR: sous bail de mutation : publication du snapshot puis du pointeur actif (remplacements atomiques)
    alt arrêt brutal avant le remplacement du pointeur
      SR-->>ST: ancien pointeur intact, temporaires récupérés plus tard
    else succès
      ST->>ST: invalidation du cache de vues
    end
    LC->>LC: suppression de l'arbre de staging
  end
  alt engagement incertain
    X->>X: vérifie si la cible est devenue active
  end
```

La publication locale
(`minos-storage/src/main/java/com/minos/storage/local/store/FileSymbolSnapshotStore.java#publishSnapshot`)
écrit le snapshot dans un temporaire, le nomme d'après son empreinte, puis remplace atomiquement le snapshot et le
pointeur `active.pointer` sous le bail de mutation du projet. En PostgreSQL, la même publication insère dans
`knowledge_snapshots` puis met à jour `knowledge_active` sous un verrou consultatif. La reprise d'un run
interrompu suit BE-0039 (`docs/architecture/adr/BE-0039-reprise-indexation-apres-interruption.md`).

### Comment l'état persisté est-il structuré dans le backend PostgreSQL ?

Type : erDiagram (entité-relation, non UML) · Portée : existant vérifié · Exigences : « Une base PostgreSQL
peuplée migre jusqu'à la version courante sans perte », « L'état d'indexation conserve l'offre de reprise quel que
soit le backend »

```mermaid
erDiagram
  workspaces |o--o{ projects : "regroupe (clé étrangère)"
  projects ||--o{ knowledge_snapshots : "possède"
  projects ||--o| knowledge_active : "pointe"
  knowledge_active }o--|| knowledge_snapshots : "désigne"
  projects ||--o| project_index_state : "état"
  projects ||--o{ indexing_runs : "historique"
  projects ||--o{ fingerprint_snapshots : "empreintes"
  projects ||--o| fingerprint_active : "empreinte active"
  projects ||--o{ runtime_sessions : "observations"
  projects ||--o| semantic_index_meta : "index sémantique"
  projects {
    uuid id PK
    uuid workspace_id FK
  }
  knowledge_snapshots {
    uuid project_id PK
    text snapshot_id PK
    bytea payload
    char sha256
  }
  knowledge_active {
    uuid project_id PK
    text snapshot_id
  }
  project_index_state {
    uuid project_id PK
    text availability
    text active_snapshot_id
    uuid latest_run_id
    uuid resumable_run_id
  }
  indexing_runs {
    uuid id PK
    uuid project_id
    jsonb payload
  }
  fingerprint_snapshots {
    uuid project_id PK
    text snapshot_id PK
    jsonb payload
  }
  runtime_sessions {
    uuid project_id PK
    text session_id PK
    jsonb payload
  }
  semantic_index_meta {
    uuid project_id PK
    text snapshot_id
    integer document_count
    integer document_version "schéma 7, sans défaut"
  }
```

Seul `projects.workspace_id` porte une clé étrangère SQL ; les autres liens sont logiques, par `project_id`. Deux
colonnes marquées PK dans une table forment une clé composée. `semantic_index_meta` est abrégée ici : les tables
sémantiques sont décrites dans le dossier [recherche-semantique](recherche-semantique.md).

Tables créées par `PostgresSchemaMigrator` (version de schéma courante 7 ; `resumable_run_id` ajoutée en v5, `semantic_index_meta.document_count` en v6 : le nombre de documents de chaque index sémantique est tenu à l'écriture, dans la transaction qui écrit les documents, et repris par la migration pour un index existant ; `semantic_index_meta.document_version` en v7, 1 pour un index existant et sans valeur par défaut : un binaire de schéma 6 encore démarré échoue à écrire un index sémantique). Le
backend local porte les mêmes informations en fichiers sous `MINOS_HOME` : `symbol-snapshots/<projet>/`
(`active.pointer`, snapshots versionnés), `index-state/projects/` et `index-state/runs/`.

### Comment le poids estimé d'une vue décide-t-il de son admission au cache ?

Type : flowchart · Portée : existant vérifié · Exigences : « Un snapshot de la taille de ce dépôt est admis au cache de vues »,
« Le poids estimé d'une vue ne sous-évalue pas le tas qu'elle retient »

```mermaid
flowchart LR
    F["Taille persistée du snapshot"] --> A{"Format ?"}
    A -- "V3 (mesuré)" --> V3["× 125 %"]
    A -- "V1 ou V2 (non mesuré)" --> V2["× 200 %"]
    C["Comptes : 1 024 par symbole, 640 par occurrence, 1 024 par relation"] --> M{"max"}
    V3 --> M
    V2 --> M
    M --> W["+ index des arêtes : poids estimé"]
    W --> P{"≤ plafond effectif du cache ?"}
    P -- oui --> Y["Vue en cache : lectures suivantes en millisecondes"]
    P -- non --> N["Vue retenue seule par le store : comptée par le budget, cache du store vidé"]
```

Les trois valeurs (plafond de persistance 400 Mio, amplifications, plafond configuré du cache 512 Mio) viennent de `SnapshotLimits`
(`minos-storage/src/main/java/com/minos/storage/codec/SnapshotLimits.java`), et `requireCacheCoversPersistable` impose que le plafond du
cache couvre le plafond de persistance multiplié par l'amplification de V3. La décision est dans
`docs/architecture/adr/DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md` (points 12 à 14).
Le plafond effectif du cache vaut `min(512 Mio, budget de mémoire des vues)` (`QueryViewMemoryBudget`, 50 % du tas
maximal par défaut) : sous un petit tas, il descend sous le plafond configuré. Une vue admise par le budget mais plus
lourde que ce plafond est retenue seule par son store (`BudgetedViewCache`) : elle sert les lectures suivantes, reste
comptée comme poids résident et quitte le store par l'éviction du budget, une publication du projet ou l'arrivée d'une
autre vue. L'invariant ne porte que sur l'amplification : `SnapshotLimits.largestPersistableViewWeightBytes(symboles,
occurrences, relations)` donne le poids complet, index des arêtes entrantes compris.

### Quand l'import applique-t-il la rétention, et que rend-il si elle ne tourne pas ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un import manuel applique la même
rétention que l'indexation », « Un verrou de rétention occupé ne fait pas échouer un import publié »

```mermaid
sequenceDiagram
    participant CLI as "import-scip"
    participant Ops as LocalProjectOperations
    participant Imp as ScipArtifactImporter
    participant State as IndexStateStore
    participant Ret as PublishedSnapshotRetention
    participant Port as StorageRetentionService
    CLI->>Ops: importScip(projet, artefact, ...)
    Ops->>State: acquireProjectLease(projectId)
    alt artefact refusé ou import en échec
        Ops-->>CLI: exception d'origine (aucune rétention)
    else snapshot publié
        Ops->>Imp: importSnapshot(...)
        Imp-->>Ops: ScipSymbolSnapshotReport
        Ops->>State: saveProjectState (2 essais)
        Ops->>Ret: compact(projectId)
        Ret->>Port: compact(projectId)
        alt rétention appliquée
            Port-->>Ret: RetentionResult
            Ret-->>Ops: aucun diagnostic
        else IOException (verrou occupé, base indisponible)
            Port-->>Ret: IOException
            Ret-->>Ops: "storage retention did not run ..."
        end
        Ops-->>CLI: IndexImportResult (commitStatus inchangé, diagnostic combiné)
    end
```

L'import compacte sous le bail du projet, après l'enregistrement de l'état : le store fichier protège alors le snapshot
importé par le pointeur actif et par l'état, et un état resté en attente protège encore celui qu'il désigne.
`PublishedSnapshotRetention` (`minos-application/src/main/java/com/minos/application/indexing/PublishedSnapshotRetention.java`)
sert aussi aux deux chemins de succès de l'indexation : une `IOException` y devient la même ligne de diagnostic, sans
cause ni chemin, et le statut de validation n'en dépend pas. Sur PostgreSQL, la rétention réutilise la session du bail
de cycle de vie et ne regarde que les pointeurs actifs, jamais les runs : un snapshot importé sans run est compacté.

### Comment un chargement de vue est-il admis, mis en attente ou refusé ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un chargement de vue non mise en
cache réserve son poids avant décodage », « Une vue plus lourde que le budget de mémoire des vues est refusée à
l'admission », « PostgreSQL lit la taille d'un snapshot avant de rapatrier sa charge utile »

```mermaid
sequenceDiagram
    participant Q as "Requête projet B"
    participant S as "FileSymbolSnapshotStore / PostgresCodeKnowledgeSnapshotStore"
    participant B as "QueryViewMemoryBudget (processus)"
    participant C as "Caches de vues inscrits"
    Q->>S: loadActiveReadView(B)
    S->>S: pointeur ou métadonnées (octet_length, en-tête)
    S->>B: reserve(poids estimé)
    alt poids > budget
        B-->>S: SnapshotMemoryExhaustedException (refus immédiat)
    else place libre insuffisante
        B->>C: vider les vues en cache
        alt chargements en cours occupent encore le budget
            B->>B: attendre une libération (30 s au plus)
            B-->>S: accordé, ou SnapshotMemoryExhaustedException à l'échéance
        end
    end
    S->>S: lire, vérifier l'empreinte, décoder, indexer
    S->>B: convertir la réservation en poids résident (ou libérer)
    S-->>Q: SnapshotReadView
```

Le refus précède toute lecture de charge utile ; l'éviction ne vide que des vues en cache ; seule l'occupation par des
chargements en cours provoque une attente, bornée. Le budget (`minos.storage.viewHeapPercent`,
`MINOS_VIEW_HEAP_PERCENT`, de 10 à 80, 50 par défaut) est commun au cache et aux chargements d'un processus. PostgreSQL
compte en plus le transitoire du pilote (310 % de la charge utile, pire cas mesuré de 305 % arrondi au-dessus). L'attente se fait sous
le verrou de build du projet.

### Que fait une classe de test PostgreSQL ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Chaque classe de test PostgreSQL
travaille dans sa propre base », « Les tests PostgreSQL utilisent un serveur fourni de l'extérieur »

```mermaid
sequenceDiagram
    participant C as "Classe de test"
    participant P as "PostgresTestSupport"
    participant PG as "Serveur de test"
    C->>P: @BeforeAll
    P->>PG: connexion d'administration (URL fournie)
    P->>PG: CREATE DATABASE minos_t_<aléa>
    loop chaque test
        C->>P: @BeforeEach
        P->>PG: migration du schéma minos, TRUNCATE
    end
    C->>P: @AfterAll
    P->>PG: DROP DATABASE minos_t_<aléa> WITH (FORCE)
```

Le serveur est fourni par `scripts/dev/start-test-postgres.sh` (ou `.ps1`) : conteneur de l'image épinglée lié à
`127.0.0.1`, mot de passe généré. `createFreshDatabase` et `createFactoryForDatabase` restent disponibles pour
`PostgresSchemaMigratorTest`, sur le même serveur.

### Quel est le sort d'une vue admise selon son poids ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences : « Une vue admise plus lourde que le plafond du
cache reste comptée par le budget », « Un snapshot de la taille de ce dépôt est admis au cache de vues »

```mermaid
stateDiagram-v2
    [*] --> Reservee: reserve(poids)
    Reservee --> EnCache: poids <= plafond effectif
    Reservee --> RetenueSeule: plafond effectif < poids <= budget
    Reservee --> [*]: échec du chargement (réservation libérée)
    EnCache --> [*]: éviction, publication, remplacement
    RetenueSeule --> [*]: éviction du budget, publication, arrivée d'une autre vue
```

Dans les deux états le poids est résident, donc compté. Le refus au-delà du budget a lieu avant la réservation.

### Que demande PostgreSQL quand le snapshot actif change entre les métadonnées et la charge utile ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « PostgreSQL rapatrie la charge utile de la
version dont la taille a été réservée »

```mermaid
sequenceDiagram
    participant S as PostgresCodeKnowledgeSnapshotStore
    participant B as QueryViewMemoryBudget
    participant P as PostgreSQL
    S->>P: métadonnées du snapshot actif (A, sha, taille)
    S->>B: reserve(poids de A)
    S->>P: charge utile WHERE project_id, snapshot_id=A, sha256
    alt A n'est plus actif
        P-->>S: aucune ligne
        S->>B: libère la réservation
        S->>P: métadonnées du nouveau snapshot actif, puis nouvelle réservation (4 tentatives au plus)
    else A est toujours actif
        P-->>S: charge utile de A
    end
```

La charge utile demandée est toujours celle dont la taille a été réservée ; une ligne absente n'est jamais lue comme une
absence de snapshot (`minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java`).

### Que fait PostgreSQL quand la zone de travail ne contient pas la charge utile ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une zone de travail PostgreSQL
insuffisante donne un refus explicite »

```mermaid
sequenceDiagram
    participant S as PostgresCodeKnowledgeSnapshotStore
    participant Z as Zone de travail
    participant P as PostgreSQL
    S->>Z: espace utilisable ?
    alt espace < taille de la charge utile
        S-->>S: SnapshotScratchSpaceExhaustedException (réservation libérée, rien demandé)
    else espace suffisant
        S->>P: charge utile de la version réservée
        P-->>S: flux copié dans un fichier de la zone
        alt écriture en échec et espace restant < reste à copier
            S-->>S: fichier partiel supprimé, même refus explicite
        else autre échec
            S-->>S: erreur d'origine
        end
    end
```

Le message du refus donne la taille de la charge utile et l'espace disponible, sans chemin ; la CLI et le serveur MCP le
rendent tel quel.

### Quels composants écrivent et lisent un snapshot, et qui choisit le backend ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Les deux backends lisent et
écrivent les snapshots par le même codec », « La mise en place SCIP passe par des magasins de travail injectés »

```mermaid
flowchart LR
  subgraph BOOT["minos-bootstrap"]
    CMP["DefaultMinosApplicationComposer"]
    SEL["StorageBackendSelection"]
  end
  subgraph APP["minos-application"]
    IDX["ProjectIndexingUseCase, LocalProjectOperations"]
    REQ["LocalProjectImpactQuery, RuntimeIntelligenceService"]
  end
  subgraph PROV["minos-provider-scip"]
    LC["ScipProjectSnapshotLifecycle"]
  end
  subgraph ENG["minos-engine : ports"]
    BP["StorageBackendProvider"]
    SP["CodeKnowledgeSnapshotStore, StagingSnapshotStores"]
  end
  subgraph STO["minos-storage"]
    LOC["storage.local : LocalStorageBackend, FileSymbolSnapshotStore"]
    PGB["storage.postgresql : PostgresStorageBackend, PostgresCodeKnowledgeSnapshotStore"]
    COD["storage.codec : KnowledgeSnapshotCodecs, QueryViewMemoryBudget"]
  end
  HOME[("MINOS_HOME")]
  PG[("PostgreSQL")]
  CMP --> SEL
  CMP -->|"injecte FileSymbolSnapshotStore::new"| LC
  SEL -->|"local"| LOC
  SEL -. "postgresql, ServiceLoader" .-> BP
  PGB -. "fournit" .-> BP
  IDX --> SP
  REQ --> SP
  LC --> SP
  LOC -. "implémente" .-> SP
  PGB -. "implémente" .-> SP
  LOC --> COD
  PGB --> COD
  LOC --> HOME
  PGB --> PG
```

`StorageBackendSelection` (`minos-bootstrap/src/main/java/com/minos/bootstrap/StorageBackendSelection.java`) construit
le backend local directement et cherche tout autre identifiant par `ServiceLoader` : zéro ou plusieurs fournisseurs
donnent une `IOException`. L'application et le provider SCIP ne voient que les ports de `minos-engine`. La mise en place
SCIP travaille toujours dans des magasins de fichiers, quel que soit le backend actif.

### Quels types portent le contrat de stockage et la vue de lecture ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Les requêtes du snapshot actif sont
servies par un port de lecture neutre », « L'ancien contrat de vue reste disponible sans seconde construction d'index »,
« Une implémentation existante du port de snapshot reste valide », « Une lecture de statut ou une réconciliation ne
charge pas le snapshot actif », « Les contrôles d'identité du snapshot actif ne le chargent pas »

```mermaid
classDiagram
  class StorageBackendProvider {
    <<interface>>
    +id()
    +open(StorageBackendConfiguration)
  }
  class StorageBackend {
    <<interface>>
    +snapshotStore()
    +indexStateStore()
    +fingerprintStore()
    +retentionService()
  }
  class CodeKnowledgeSnapshotStore {
    <<interface>>
    +publish()
    +loadActiveKnowledge()
    +loadActiveReadView()
    +loadActiveQueryView() déprécié
    +activeSnapshotId()
  }
  class IndexStateStore {
    <<interface>>
    +findProjectState()
    +saveRun()
    +acquireProjectLease()
  }
  class StorageRetentionService {
    <<interface>>
    +compact() RetentionResult
  }
  class SnapshotReadView
  class SnapshotDescriptor {
    formatVersion
    snapshotId
    sha256
  }
  class CodeKnowledgeReader {
    <<interface>>
    +findSymbolById()
    +findSymbols()
    +findUsages()
    +findRelationships()
  }
  StorageBackendProvider ..> StorageBackend : ouvre
  StorageBackend <|.. LocalStorageBackend
  StorageBackend <|.. PostgresStorageBackend
  StorageBackend --> CodeKnowledgeSnapshotStore
  StorageBackend --> IndexStateStore
  StorageBackend --> StorageRetentionService
  CodeKnowledgeSnapshotStore <|.. FileSymbolSnapshotStore
  CodeKnowledgeSnapshotStore <|.. PostgresCodeKnowledgeSnapshotStore
  CodeKnowledgeSnapshotStore ..> SnapshotReadView : rend
  SnapshotReadView --> SnapshotDescriptor
  SnapshotReadView --> CodeKnowledgeReader
  CodeKnowledgeReader <|.. InMemoryCodeKnowledgeStore
```

Le diagramme ne montre que les opérations utiles à la capacité. `loadActiveReadView` et `activeSnapshotId` sont des
méthodes par défaut de `minos-engine/src/main/java/com/minos/store/CodeKnowledgeSnapshotStore.java` : un store écrit pour
l'ancien contrat reste valide, et les deux backends les redéfinissent pour partager une vue ou ne lire que
l'identifiant. `InMemoryCodeKnowledgeStore` implémente `CodeKnowledgeReader` par `CodeKnowledgeStore`.

### Quel objet un refus à l'ouverture nomme-t-il ?

Type : flowchart (activité) · Portée : existant vérifié · Exigences : « Un pointeur actif illisible fait échouer
l'ouverture de façon explicite », « Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte », et
« Une chaîne d'audit stockée altérée est refusée à la lecture » de
[controle-tenant-heberge](controle-tenant-heberge.md)

```mermaid
flowchart TD
  A["Ouverture ou lecture"] --> B{"Quel objet ?"}
  B -->|pointeur actif| C{"Fichier régulier, en-tête, version et longueur valides ?"}
  C -->|non| C1["IOException : nomme active.pointer"]
  C -->|oui| OK["Lecture poursuivie"]
  B -->|schéma PostgreSQL| D{"Étape vers la version n appliquée ?"}
  D -->|non| D1["Transaction annulée, IOException : nomme la version n"]
  D -->|oui, étape suivante| D
  D -->|toutes appliquées| OK
  B -->|tenant hébergé| E{"Chaîne d'audit cohérente ?"}
  E -->|non| E1["IOException : altered hosted audit chain"]
  E -->|oui| F{"Reste du contenu valide ?"}
  F -->|non| F1["IOException : invalid hosted tenant payload"]
  F -->|oui| OK
```

Le message porte le nom de l'objet, jamais un chemin, un identifiant de tenant ni un texte SQL : le détail reste dans la
cause. L'objet refusé n'est ni réparé ni remplacé. Un serveur PostgreSQL injoignable n'atteint aucune étape : son message,
`unable to initialize MINOS PostgreSQL backend`, finit par le code de sa cause (V13 à V15)
(`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java#migrate`).

### Qui classe la cause d'une ouverture PostgreSQL en échec, et qui la rend ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« Un échec d'ouverture PostgreSQL nomme la classe de sa cause », « Un mot de passe PostgreSQL indisponible a son propre
code »

```mermaid
flowchart TB
  subgraph surfaces["minos-cli"]
    launcher["MinosLauncher"]
    doctor["DoctorCommand"]
    lazy["LazyApplication : OpenFailure"]
  end
  subgraph moteur["minos-engine"]
    configuration["StorageBackendConfiguration"]
    settings["MinosRuntimeSettings"]
  end
  subgraph persistance["minos-storage"]
    pool["PostgresConnectionFactory"]
    migrator["PostgresSchemaMigrator"]
    classifier["PostgresOpenFailures"]
  end
  subgraph domaine["minos-domain : com.minos.diagnostics"]
    failure["StorageOpenFailure et StorageOpenCause"]
  end
  doctor --> lazy
  launcher --> lazy
  lazy -->|"résout la configuration"| configuration
  configuration -->|"lit le fichier désigné"| settings
  configuration -->|"fichier indisponible"| failure
  lazy -->|"ouvre, par la racine de composition"| pool
  pool -->|"aucun mot de passe"| failure
  lazy -->|"puis migre"| migrator
  migrator -->|"SQLException"| classifier
  classifier -->|"construit"| failure
  doctor -->|"lit le code"| failure
  launcher -->|"rend le message, qui porte le code"| failure
```

Chaque cause est classée là où son sens est connu : le fichier de mot de passe à la résolution de la configuration, car
le lecteur de réglages ne sait pas quel secret il lit, le mot de passe absent à la création du pool, l'état SQL dans
l'adaptateur. Les surfaces ne connaissent que le type du domaine (`minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java#postgresPassword`,
`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java#requirePassword`,
`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java#migrate`,
`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresOpenFailures.java#of`,
`minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java#readStorage`). Rien n'est tenté sur un autre stockage.

### Comment un état SQL devient-il un code de cause ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences :
« Un échec d'ouverture PostgreSQL nomme la classe de sa cause »

```mermaid
flowchart TD
  debut(["SQLException de l'ouverture"]) --> chaine["Parcourir l'exception et ses suivantes"]
  chaine --> c08{"un état commence par 08 ?"}
  c08 -->|"oui"| unreachable(["POSTGRES_UNREACHABLE"])
  c08 -->|"non"| c28{"un état commence par 28 ?"}
  c28 -->|"oui"| auth(["POSTGRES_AUTHENTICATION_REFUSED"])
  c28 -->|"non"| c3d{"un état vaut 3D000 ?"}
  c3d -->|"oui"| base(["POSTGRES_DATABASE_NOT_FOUND"])
  c3d -->|"non"| c42{"un état vaut 42501 ?"}
  c42 -->|"oui"| droit(["POSTGRES_PRIVILEGE_REFUSED"])
  c42 -->|"non"| autre(["POSTGRES_OPEN_FAILED"])
```

L'ordre fixe la réponse quand la chaîne porte plusieurs états. Tout état hors liste, ou absent, rend le code général
(`minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#everyListedStateHasItsOwnCode`,
`minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#anUnreachableServerPrevailsOverTheOtherStatesOfTheChain`).
Une étape de migration en échec et un schéma plus récent que MINOS n'entrent pas dans ce classement : ils gardent leur
message propre. Le code rendu pour une extension `vector` que le serveur ne peut pas installer n'est pas mesuré.

### Quel type porte le code de cause jusqu'à la surface ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences :
« Un échec d'ouverture PostgreSQL nomme la classe de sa cause »

```mermaid
classDiagram
  class StorageOpenFailure {
    <<exception>>
    +StorageOpenCause openCause()
    +String getMessage()
  }
  class StorageOpenCause {
    <<enumeration>>
    POSTGRES_UNREACHABLE
    POSTGRES_AUTHENTICATION_REFUSED
    POSTGRES_DATABASE_NOT_FOUND
    POSTGRES_PRIVILEGE_REFUSED
    POSTGRES_CREDENTIAL_FILE_UNAVAILABLE
    POSTGRES_CREDENTIAL_MISSING
    POSTGRES_OPEN_FAILED
  }
  class IOException
  IOException <|-- StorageOpenFailure
  StorageOpenFailure --> "1" StorageOpenCause
```

Le message public est construit à partir du code seul
(`minos-domain/src/test/java/com/minos/diagnostics/StorageOpenFailureTest.java#theMessageIsBuiltFromTheCodeAloneAndIsPublic`) ;
aucun code ne contient un mot que la protection des messages publics écarte. Le message du serveur, qui peut nommer
l'utilisateur, la base ou l'hôte, reste dans la cause chaînée
(`minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#theMessageOfTheServerStaysInTheCause`). Le type étend
`IOException` : le contrat de `StorageBackendProvider.open` ne change pas.

### Quel refus de configuration PostgreSQL reçoit un code, et lequel garde son texte ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences :
« Un mot de passe PostgreSQL indisponible a son propre code », et « Un refus de configuration PostgreSQL reste lisible en
sortie publique » de [surfaces-publiques](surfaces-publiques.md)

```mermaid
flowchart TD
  debut(["Configuration du stockage"]) --> direct{"mot de passe donné directement ?"}
  direct -->|"oui, le fichier n'est pas lu"| reglages{"URL et utilisateur présents ?"}
  direct -->|"non"| fichier{"fichier désigné, et utilisable ?"}
  fichier -->|"désigné, inutilisable"| c1(["POSTGRES_CREDENTIAL_FILE_UNAVAILABLE"])
  fichier -->|"utilisable, ou non désigné"| reglages
  reglages -->|"non"| t1(["texte qui nomme le réglage"])
  reglages -->|"oui"| passe{"mot de passe présent ?"}
  passe -->|"non"| c2(["POSTGRES_CREDENTIAL_MISSING"])
  passe -->|"oui"| url{"URL acceptée ?"}
  url -->|"non, paramètre au nom retenu"| t2(["texte sans le nom du paramètre"])
  url -->|"non, autre défaut"| t3(["texte qui nomme le défaut"])
  url -->|"oui"| sql(["connexion, puis classement par état SQL (V14)"])
```

Tous ces refus précèdent la connexion. Un seul code couvre chaque défaut du fichier : absent, vide, non régulier, illisible,
de plus de 64 Kio, mal encodé, relatif et hors de `MINOS_HOME`, ou désigné par une valeur qui n'est pas un chemin valide
(`minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java#everyDefectOfThePasswordFileHasTheSameCodeAndAPublicMessageWithoutTheFile`).
Les refus d'URL gardent leur texte, plus précis qu'un code
(`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicy.java#validateJdbcParameters`,
`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicy.java#publicName`). La vue omet les autres refus :
un schéma, un booléen ou un nom de stockage invalide, et un PostgreSQL géré sans URL hors de Docker.
Le fichier est lu avant que le stockage choisi soit examiné : désigné et inutilisable, il bloque aussi le stockage local
(`minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java#resolve`).

### Quelles parties lisent un snapshot conservé ?

Type : composants (flowchart) · Portée : existant vérifié · Exigences : les deux de « Exigences »

```mermaid
flowchart LR
  svc["SnapshotComparisonService (minos-application)"]
  subgraph engine["minos-engine"]
    port["CodeKnowledgeSnapshotStore : retainedSnapshots, readRetained"]
    kept["RetainedSnapshot"]
  end
  subgraph storage["minos-storage"]
    file["FileSymbolSnapshotStore"]
    files["RetainedSnapshotFiles"]
    pg["PostgresCodeKnowledgeSnapshotStore"]
    insp["SnapshotPayloadInspector"]
    codec["KnowledgeSnapshotCodecs"]
    budget["QueryViewMemoryBudget"]
  end
  svc --> port
  port --> kept
  file -. implémente .-> port
  pg -. implémente .-> port
  file --> files
  files --> insp
  files --> codec
  files --> budget
  pg --> codec
  pg --> budget
```

Le service ne voit que le port : il compare sans savoir quel stockage répond. Une implémentation qui ne redéfinit rien ne
connaît que l'actif (`minos-engine/src/main/java/com/minos/store/CodeKnowledgeSnapshotStore.java#retainedSnapshots`).
`SnapshotPayloadInspector` lit l'en-tête et compte les entités d'un fichier ; PostgreSQL les a en colonnes
(`minos-storage/src/main/java/com/minos/storage/codec/SnapshotPayloadInspector.java#countVerified`).

### Dans quel ordre un snapshot conservé est-il lu, et où tombent les refus ?

Type : séquence UML · Portée : existant vérifié · Exigences : les deux de « Exigences »

```mermaid
sequenceDiagram
  participant S as SnapshotComparisonService
  participant P as Magasin (fichier ou PostgreSQL)
  participant B as QueryViewMemoryBudget
  S->>P: retainedSnapshots(projet)
  P-->>S: actif, puis historiques du plus récent au plus ancien
  S->>P: readRetained(projet, identifiant, réduction en clés)
  alt snapshot effacé depuis la liste
    P-->>S: vide
  else présent
    P->>P: contrôle la taille, obtient les nombres d'entités
    P->>B: réserve le poids de la vue équivalente
    alt budget insuffisant
      B-->>P: refus
      P-->>S: insufficient memory to load this snapshot
    else accordé
      P->>P: décode et vérifie l'empreinte
      alt charge altérée
        P-->>S: échec d'intégrité
      else valide
        P->>S: donne le snapshot à la réduction
        S-->>P: clés
        P-->>S: clés
      end
      P->>B: rend la réservation
    end
  end
  Note over S,P: la vue active est chargée ensuite, par la voie habituelle
```

La réduction a lieu pendant la réservation, donc toute la durée où le snapshot est en mémoire est comptée. Rien n'entre dans
le cache de vues
(`minos-storage/src/main/java/com/minos/storage/local/store/FileSymbolSnapshotStore.java#readRetained`,
`minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java#readRetained`).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Un arrêt brutal pendant une publication laisse le snapshot actif précédent intact | arrêt entre les deux renommages : probabiliste, pas déterministe | V1 | `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotPublicationCrashTest.java#aPublicationKilledAtAnyPointLeavesAValidActiveSnapshot` | partielle |
| Un pointeur actif illisible fait échouer l'ouverture de façon explicite | tous | V1 | `minos-storage/src/test/java/com/minos/storage/local/store/ActivePointerCorruptionTest.java#anEmptyPointerIsRefused`, `minos-storage/src/test/java/com/minos/storage/local/store/ActivePointerCorruptionTest.java#aPointerCutInTheMiddleIsRefused`, `minos-storage/src/test/java/com/minos/storage/local/store/ActivePointerCorruptionTest.java#aPointerOfAnUnknownVersionIsRefused`, `minos-storage/src/test/java/com/minos/storage/local/store/ActivePointerCorruptionTest.java#aPointerThatIsNotARegularFileIsRefused` | couverte |
| Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte | tous (serveur PostgreSQL de test requis) | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV1Test.java#aPopulatedV1DatabaseMigratesToTheCurrentVersionWithItsData`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV1Test.java#aFailingStepRollsBackTheWholeMigration`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV1Test.java#aStepRefusedByTheServerNamesItsVersionAndLeavesTheDatabaseUsable` | couverte |
| Les pointeurs temporaires orphelins sont récupérés sans toucher une écriture en cours | tous | V1 | `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotRetentionOrphanTest.java#deletesOnlyPreparedSnapshotAndPointerTemporariesOlderThanTheMaxAge`, `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotRetentionOrphanTest.java#policyApplicationSweepsOrphanPreparedSnapshotsUnderTheSameLease` | couverte |
| La validation réseau des connexions du pool PostgreSQL est bornée | tous | — | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryValidationTest.java#anImmediateBorrowAndReturnPaysNoValidationRoundTrip`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryValidationTest.java#aConnectionFoundInvalidAfterTheThresholdIsClosedAndReplaced` | couverte |
| Une connexion rendue dans un état incertain n'est pas réutilisée | message de l'erreur rejouée non vérifié | — | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryValidationTest.java#aConnectionReturnedAfterAnyFailureOfItsCallIsClosedAndNeverReused`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryValidationTest.java#aWriteThatAlreadyRanIsNeverReplayed` | partielle |
| Une recherche de symbole par identifiant utilise l'index de la vue | tous | V11 | `minos-application/src/test/java/com/minos/application/dynamic/RuntimeIntelligenceServiceTest.java#symbolReportReadsTheActiveQueryViewAndNeverTheRawSnapshot`, `minos-application/src/test/java/com/minos/impact/ReadViewSubstitutionTest.java#theRuntimeReportOfASymbolReadsTheSubstituteReader` | couverte |
| Le poids d'une vue en cache compte ses index dérivés | cache du graphe de programme : poids sans mesure du tas | — | `minos-storage/src/test/java/com/minos/storage/local/store/QueryViewWeightTest.java#estimatedWeightIsNotBelowTheHeapRetainedByTheView`, `minos-engine/src/test/java/com/minos/store/SymbolEdgeIndexTest.java#weightIsChargedPerRelationshipAndSaturates` | partielle |
| Un snapshot de la taille de ce dépôt est admis au cache de vues | snapshot de plus de 64 Mio persistés non reproduit : les tests abaissent les plafonds (V3 admis en un chargement, V1 et V2 amplifiés à 200 %, vue plus lourde que le plafond retenue seule et chargée une fois) ; mesure réelle sur un snapshot de 339,5 Mio dans `docs/developer/indexing-and-storage.md` | V3, V7 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewAdmissionTest.java`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewAdmissionTest.java` (serveur PostgreSQL de test requis), `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreCacheTest.java` | partielle |
| Le poids estimé d'une vue ne sous-évalue pas le tas qu'elle retient | l'amplification de V3 (125 %) ne couvre pas seule le tas des corpus riches en relations (0,84 à 0,88 du tas retenu) : la somme des comptes porte la garantie ; V1 et V2 gardent 200 % ; corpus de plus de 300 Mio non rejoué dans le test | V3 | `minos-storage/src/test/java/com/minos/storage/local/store/QueryViewWeightTest.java#estimatedWeightIsNotBelowTheHeapRetainedByTheView`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java` | partielle |
| Un snapshot altéré n'est ni publié ni mis en cache | tous | V1 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreIntegrityTest.java`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotVerifiedReadTest.java#truncatedContentIsAChecksumMismatchNotADecodingError` | couverte |
| Un snapshot décodé partage une instance par chaîne distincte | tous | — | `minos-storage/src/test/java/com/minos/storage/codec/SnapshotDecodeStringSharingTest.java#utf8DecodingSharesEqualStrings`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotDecodeStringSharingTest.java#sharingIsLocalToOneDecodingPass` | couverte |
| Une seconde publication identique ne change pas l'état persisté | « duplication détectée » : mutation manuelle ; serveur PostgreSQL de test requis | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreTest.java#isIdempotentForSameContent` | partielle |
| Une migration rejouée laisse le schéma à la version courante | tous (serveur PostgreSQL de test requis) | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaMigratorTest.java#isIdempotentWhenCalledRepeatedly`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaMigratorTest.java#rejectsSchemaVersionNewerThanRuntime` | couverte |
| L'attente d'un verrou de mutation est prouvée par un signal observé | « verrou retiré » : mutation manuelle ; serveur PostgreSQL de test requis pour les preuves PostgreSQL, que la CI ne démarre que sous Linux | — | `minos-storage/src/test/java/com/minos/storage/postgresql/project/PostgresRetentionMutationLockTest.java#retentionWaitsForTheSharedProjectMutationBoundary`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresAdvisoryLockWaiterTest.java#observesASessionWaitingForTheProjectLock`, `minos-storage/src/test/java/com/minos/storage/postgresql/project/ProjectMutationIndexStateStoreTest.java#secondLifecycleLeaseWaitsUntilFirstIsReleased`, `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotProjectLeaseTest.java#sameProjectSerializesPublicationAndRetentionMutations`, `minos-storage/src/test/java/com/minos/storage/local/store/ProjectMutationSemanticVectorStoreInvariantTest.java#structuralPromotionCannotInterleaveBetweenSemanticRecheckAndCommit`, `minos-application/src/test/java/com/minos/application/remote/RemoteIndexLeaseTest.java#sameSourceSerializesCompetingOperations` ; signal jamais observé : `minos-engine/src/test/java/com/minos/testsupport/ParkedThreadsTest.java#failsAtTheDeadlineWhenTheCallerWaitsElsewhere`, `minos-engine/src/test/java/com/minos/testsupport/ParkedThreadsTest.java#failsWhenTheCallerCompletedWithoutWaiting` | partielle |
| Une panne du stockage de l'état d'index a un type unique | tous | — | `minos-storage/src/test/java/com/minos/storage/local/orchestration/FileIndexStateStoreErrorContractTest.java#anUnreadableProjectStateIsAStoreFailureWithoutTheRoot`, `minos-storage/src/test/java/com/minos/storage/postgresql/project/PostgresIndexStateStoreTest.java#aStorageFailureIsReportedWithTheOperationAndItsCause` | couverte |
| Un défaut de programmation n'est pas requalifié en panne d'E/S | tous | — | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectIndexStateReconcilerErrorContractTest.java#aNullPointerExceptionOfTheStoreIsNotRequalifiedAsAnIoFailure` | couverte |
| Les messages du port d'état d'index ne contiennent aucun chemin absolu | tous | — | `minos-storage/src/test/java/com/minos/storage/local/orchestration/FileIndexStateStoreErrorContractTest.java#aMissingPropertyIsNamedWithoutAnyPath` | couverte |
| Les requêtes du snapshot actif sont servies par un port de lecture neutre | tous | V11 | `minos-application/src/test/java/com/minos/impact/ReadViewSubstitutionTest.java#queriesThroughANonMemoryReaderAnswerAsTheMemoryIndex`, `minos-application/src/test/java/com/minos/impact/ReadViewSubstitutionTest.java#withoutAnActiveSnapshotTheReadsFailAsBefore` | couverte |
| Les résultats des requêtes sont inchangés | tous (volet PostgreSQL avec le serveur de test) | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java`, `minos-application/src/test/java/com/minos/impact/ImpactReferenceReportsTest.java` | couverte |
| L'ancien contrat de vue reste disponible sans seconde construction d'index | tous | V11 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreReadViewTest.java#theReadViewAndTheLegacyViewShareOneBuildAndOneIncomingIndex`, `minos-engine/src/test/java/com/minos/store/PublishedStoreContractTest.java` | couverte |
| Une implémentation existante du port de snapshot reste valide | tous | V11 | `minos-engine/src/test/java/com/minos/store/SnapshotReadViewTest.java#aStoreWrittenForTheLegacyContractServesTheReadViewByDerivation` | couverte |
| La vue neutre garde la cohérence pendant une promotion concurrente | tous | — | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreReadViewTest.java#aPromotionDuringTheBuildServesTheNewSnapshotAndCachesNothingOfTheOldOne` | couverte |
| Le rang de correspondance d'un symbole est calculé une fois par candidat | tous | — | `minos-engine/src/test/java/com/minos/store/SymbolMatchRankTest.java#textSearchComputesTheRankOncePerCandidate`, `minos-engine/src/test/java/com/minos/store/SymbolMatchRankTest.java#absentCriteriaIsRefusedBeforeAnyRank` | couverte |
| Le calcul unique du rang ne change ni le contenu ni l'ordre des résultats | tous | — | `minos-engine/src/test/java/com/minos/store/SymbolMatchRankTest.java#textSearchKeepsTheCapturedContentAndOrder` | couverte |
| L'état d'indexation conserve l'offre de reprise quel que soit le backend | tous (PostgreSQL avec le serveur de test) | V2 | `minos-storage/src/test/java/com/minos/storage/local/orchestration/FileIndexStateStoreContractTest.java`, `minos-storage/src/test/java/com/minos/storage/postgresql/project/PostgresIndexStateStoreContractTest.java`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV4Test.java#aPopulatedV4DatabaseGainsTheResumeColumnAndKeepsItsStates` | couverte |
| La rétention protège le run offert à la reprise | tous | — | `minos-storage/src/test/java/com/minos/storage/local/orchestration/IndexRunRetentionServiceTest.java#compactionProtectsTheResumableRunLikeTheLatestRun`, `minos-storage/src/test/java/com/minos/storage/postgresql/project/PostgresStorageRetentionServiceTest.java#compactionProtectsTheRunOfferedForResumeLikeTheLatestRun` | couverte |
| Les deux backends lisent et écrivent les snapshots par le même codec | tous | V1, V10 | `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotFormatCompatibilityTest.java#v2StoresWrittenByTheBaseStillOpenUntouchedWithEveryTrapString`, `minos-storage/src/test/java/com/minos/storage/codec/KnowledgeSnapshotCodecsTest.java#aPayloadDeclaringAnUnknownVersionIsRefused`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Le pointeur actif garde son format à l'octet près | tous | V1 | `minos-storage/src/test/java/com/minos/storage/local/store/ActiveSnapshotPointerBytesTest.java#everyHistoricalPointerIsRewrittenByteForByte`, `minos-storage/src/test/java/com/minos/storage/local/store/ActiveSnapshotPointerBytesTest.java#aPointerFollowedByAnExtraByteIsRefused` | couverte |
| La mise en place SCIP passe par des magasins de travail injectés | tous | V1, V10 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycleTest.java#opensEveryWorkingStoreThroughThePortUnderTheStagingRunRoot`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycleTest.java#promotionWithoutAStagedSnapshotFailsAndLeavesTheActiveStoreUnchanged` | couverte |
| Une lecture de statut ou une réconciliation ne charge pas le snapshot actif | tous | V11 | `minos-application/src/test/java/com/minos/application/ActiveSnapshotReadCostTest.java#aStatusViewDoesNotLoadTheActiveSnapshot`, `minos-application/src/test/java/com/minos/application/ActiveSnapshotReadCostTest.java#aStateThatReferencesAMissingSnapshotFailsClosedWithoutWriting` | couverte |
| L'ancien contrat de réconciliation reste disponible et cohérent | tous | — | `minos-application/src/test/java/com/minos/application/ActiveSnapshotReadCostTest.java#theDeprecatedStatusReadLoadsTheSnapshotOnce`, `minos-application/src/test/java/com/minos/application/ActiveSnapshotReadCostTest.java#theDeprecatedRepairLoadsTheSnapshotOnce` | couverte |
| Un snapshot de plus de 256 Mio est persisté jusqu'au plafond de persistance | tous, avec des plafonds abaissés en test (un snapshot réel de plus de 256 Mio n'est pas rejoué ; mesure réelle de 339,5 Mio dans `docs/developer/indexing-and-storage.md`) ; PostgreSQL avec le serveur de test | V3 | `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotPersistenceCeilingTest.java#aSnapshotAboveTheFormerCeilingIsPublishedUnderTheCurrentOneAndReadBack`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotReadCeilingTest.java#aSnapshotPublishedUnderARaisedCeilingIsReadUnderIt` | partielle |
| Un snapshot au-delà du plafond de persistance est refusé sans rien écrire | tous | V3 | `minos-storage/src/test/java/com/minos/storage/local/store/PersistedSnapshotLimitTest.java#oversizedSnapshotLeavesNoFileAndKeepsTheActiveSnapshot`, `minos-storage/src/test/java/com/minos/storage/local/store/PersistedSnapshotLimitTest.java#theProductionCeilingIsFourHundredMebibytesAndTheRefusalNamesIt` | couverte |
| Le plafond du cache de vues couvre tout snapshot persistable | tous (volet PostgreSQL avec le serveur de test) | V3 | `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java#theProductionCacheCeilingCoversTheLargestPersistableSnapshot`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java#aCacheCeilingBelowThePersistableViewWeightIsRefusedNamingTheThreeValues`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreLimitsTest.java`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreLimitsTest.java` | couverte |
| Un import manuel applique la même rétention que l'indexation | tous ; mesure réelle sur un projet de 340 Mio non refaite | V4 | `minos-cli/src/test/java/com/minos/cli/ImportScipRetentionTest.java#fourDistinctImportsKeepTheActiveSnapshotAndTwoHistoricalOnes`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aPublishedImportCompactsTheProjectOnceAfterItsStateIsSaved`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aRefusedArtifactAppliesNoRetention` | couverte |
| Un verrou de rétention occupé ne fait pas échouer un import publié | tous | V4 | `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aBusyRetentionLeavesTheImportCommittedWithADiagnosticWithoutItsCause`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aBusyRetentionAfterAPendingStateKeepsBothDiagnosticsInOrder`, `minos-application/src/test/java/com/minos/application/indexing/PublishedSnapshotRetentionTest.java#anInputOutputFailureIsAFixedDiagnosticWithoutItsCause` | couverte |
| La rétention après un import s'applique au store PostgreSQL | tous (serveur PostgreSQL de test requis) ; l'import complet n'est pas rejoué sur PostgreSQL, seule la rétention | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/project/PostgresStorageRetentionServiceTest.java#compactsSnapshotsImportedWithoutAnyRun` | partielle |
| Les contrôles d'identité du snapshot actif ne le chargent pas | tous | V11 | `minos-application/src/test/java/com/minos/application/ActiveSnapshotReadCostTest.java#aHostedBindingToTheActiveSnapshotIsAcceptedWithoutLoadingIt`, `minos-application/src/test/java/com/minos/application/indexing/PromotedSnapshotIdentityTest.java` | couverte |
| Un chargement de vue non mise en cache réserve son poids avant décodage | tous ; part du tas de 50 % mesurée sous Windows et sous Linux | V5 | `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#aWaitingReservationIsGrantedWhenAnotherOneIsReleased`, `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#anExpiredWaitIsRefusedWithAPublicMessageAndLeavesTheOtherReservation`, `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#cachedViewsAreEvictedToAdmitALoadWithoutWaiting`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#aSecondLoadWaitsForTheFirstThenSucceedsWithinTheBudget`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#anExpiredWaitRefusesTheSecondLoadBeforeItDecodesAnything`, `minos-storage/src/test/java/com/minos/storage/local/store/QueryViewAdmissionChildJvmTest.java#withAdmissionOneViewIsLoadedAndTheOtherWaitsOrIsRefusedWithoutOutOfMemory` | couverte |
| Une vue plus lourde que le budget de mémoire des vues est refusée à l'admission | tous | V5 | `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#aWeightAboveTheBudgetIsRefusedAtOnceWithAPublicMessage`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#aViewHeavierThanTheBudgetIsRefusedAtOnceWithoutReadingTheSnapshot` | couverte |
| Le plafond effectif du cache de vues dérive du tas maximal | tous | V3 | `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#underASmallHeapTheEffectiveCacheCeilingIsTheBudget`, `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#underALargeHeapTheEffectiveCacheCeilingIsTheConfiguredOne`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#underASmallHeapTheEffectiveCacheCeilingIsTheBudget` | couverte |
| Le budget de mémoire des vues est réglable et une valeur invalide est refusée | tous | — | `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#theSystemPropertyComesBeforeTheVariableAndFiftyIsTheDefault`, `minos-storage/src/test/java/com/minos/storage/codec/QueryViewMemoryBudgetTest.java#anInvalidSettingRefusesEveryLoadNamingTheSettingAndTheRange`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#anInvalidBudgetSettingRefusesTheLoadWithoutReadingTheSnapshot` | couverte |
| PostgreSQL lit la taille d'un snapshot avant de rapatrier sa charge utile | tous (serveur PostgreSQL de test requis) ; transitoire du pilote mesuré à 305 % et réservé à 310 % | V5 | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aRowAboveThePersistedCeilingIsRefusedWithoutFetchingItsPayload`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aFetchTransientAboveTheBudgetIsRefusedAtAdmissionBeforeThePayloadIsFetched`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java#theFetchTransientIsTheMeasuredAmplificationOfThePayloadRoundedUpAndSaturated` | couverte |
| Un refus de mémoire est rendu par la CLI et le MCP avec son message | tous | — | `minos-cli/src/test/java/com/minos/cli/command/SnapshotMemoryRefusalCliTest.java#aMemoryRefusalIsPrintedOnTheErrorOutputWithExitCodeOne`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotMemoryRefusalTest.java#aMemoryRefusalIsRenderedWithItsMessage`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotMemoryRefusalTest.java#aMemoryRefusalWrappedInAnUncheckedExceptionIsRenderedToo` | couverte |
| Les tests PostgreSQL utilisent un serveur fourni de l'extérieur | tous | V6 | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#propertiesWinOverTheEnvironmentAndThePasswordFallsBackToIt`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#missingPasswordNamesBothSources` | couverte |
| Un serveur absent ou injoignable fait échouer les tests en mode requis | tous | — | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#missingUrlFailsInRequiredModeNamingTheProperty`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#unreachableServerFailsInRequiredModeWithoutThePassword` | couverte |
| Sans mode requis, l'absence de serveur saute les tests et les compte | tous ; décompte du job Windows relevé sur le run 42868644914 | — | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#missingUrlIsSkippedWithAReasonThatNamesTheProperty`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#unreachableServerIsSkippedOutsideRequiredMode` | couverte |
| Chaque classe de test PostgreSQL travaille dans sa propre base | suppression de la base relevée (aucune base laissée), non assertée par un test | V6 | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupportContractTest.java#databaseNamesAreUniqueAndPrefixed`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupport.java` | partielle |
| Le mot de passe du serveur de test de la CI est généré par le job | tous ; masquage relevé dans le journal de `Verify (ubuntu-24.04)`, run 42868644914 | — | `scripts/dev/test_start_test_postgres.py#test_github_env_masks_and_exports_without_printing_the_password`, `scripts/dev/test_start_test_postgres.py#test_two_starts_two_passwords_never_in_the_arguments` | couverte |
| Le script local démarre le conteneur de test épinglé | tous (Docker simulé) | — | `scripts/dev/test_start_test_postgres.py#test_print_image_reads_the_compose_default`, `scripts/dev/test_start_test_postgres.py#test_unpinned_default_is_refused_before_docker`, `scripts/dev/test_start_test_postgres.py#test_custom_port_is_bound_to_loopback`, `scripts/dev/test_start_test_postgres.py#test_unhealthy_container_is_removed_and_fails`, `scripts/dev/test_start_test_postgres.py#test_the_previous_container_is_removed_with_its_volume_before_the_start` | couverte |
| L'arbre de dépendances ne contient ni Testcontainers ni docker-java | relevé `dependency:tree` sans test automatique ; rapport Dependency-Check des tests non produit | — | `scripts/quality/test_check_image_pins.py#test_the_testcontainers_image_list_is_gone`, `minos-storage/pom.xml` | partielle |
| Une fermeture refusée depuis un autre fil laisse le bail tenu | tous ; rouge constaté à la main sur une copie locale mutée, qui ne départage anciens et nouveaux tests que pour le bail en mémoire ; « plus d'affirmation constante » : la recherche du scénario ne rend aucune ligne | — | `minos-storage/src/test/java/com/minos/storage/local/orchestration/ProjectLeaseOwnershipTest.java#inMemoryWrongThreadCloseKeepsLeaseHeldUntilOwnerCloses`, `minos-storage/src/test/java/com/minos/storage/local/orchestration/ProjectLeaseOwnershipTest.java#physicalFileLeaseWrongThreadCloseKeepsLeaseHeldUntilOwnerCloses`, `minos-storage/src/test/java/com/minos/storage/local/orchestration/ProjectLeaseOwnershipTest.java#fileStoreWrongThreadCloseKeepsLeaseHeldUntilOwnerCloses`, `minos-storage/src/test/java/com/minos/storage/local/store/SnapshotProjectLeaseTest.java#wrongThreadCloseKeepsLeaseHeldUntilOwnerCloses` | couverte |
| PostgreSQL rapatrie la charge utile de la version dont la taille a été réservée | 4/4 (serveur PostgreSQL de test requis) | V8 | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aLargerSnapshotPublishedBeforeThePayloadFetchIsNeverFetchedUnderTheFormerReservation`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aNewVersionHeavierThanTheBudgetIsRefusedWithoutFetchingItsPayload`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aStableActiveVersionIsFetchedOnce`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#anActiveVersionReplacedBeforeEveryFetchExhaustsTheRetriesWithoutCopyingAPayload` | couverte |
| Une vue admise plus lourde que le plafond du cache reste comptée par le budget | 4/4 à plafond abaissé (ordres de grandeur réels non mesurés) | V3, V7 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#aViewAboveTheCacheCeilingIsHeldAloneAndCountedAsResident`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#theCachedViewsGiveWayToAHeldView`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#aHeldViewIsReleasedToAdmitAnotherLoadWithoutWaiting`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewBudgetTest.java#aPublicationOfTheProjectReleasesItsHeldView`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreViewBudgetTest.java#aViewAboveTheCacheCeilingIsHeldAloneAndCountedAsResident` | partielle |
| Le poids de la vue la plus lourde persistable se calcule index dérivés compris | 3/3 | — | `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java#withoutAnyEntityTheLargestPersistableViewIsTheAmplifiedCeilingPlusTheFixedPartOfTheIndex`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotLimitsTest.java#whenTheSumOverTheCountsDominatesTheWeightIsThatSumPlusTheIndex`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreViewAdmissionTest.java#theLimitsGiveTheWeightTheStoreEstimatesForASnapshotOfTheCeilingSize` | couverte |
| Une zone de travail PostgreSQL insuffisante donne un refus explicite | 4/4 (serveur PostgreSQL de test requis ; espace injecté) | V9 | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest.java#aScratchAreaSmallerThanThePayloadRefusesItBeforeItIsFetched`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest.java#aScratchAreaFilledDuringTheCopyGivesTheSameRefusalAndRemovesThePartialFile`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest.java#theRefusalMessageCarriesNoPath`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreScratchSpaceTest.java#aWriteFailureThatIsNotALackOfSpaceKeepsItsOwnError` | couverte |
| Un refus de zone de travail est rendu par la CLI et le MCP avec son message | 2/2 | V9 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotMemoryRefusalTest.java#aScratchSpaceRefusalIsRenderedWithItsMessage`, `minos-cli/src/test/java/com/minos/cli/command/SnapshotMemoryRefusalCliTest.java#aScratchSpaceRefusalIsPrintedOnTheErrorOutputWithExitCodeOne` | couverte |
| La mesure du tas retenu par une vue ne dépend d'aucun délai fixe | 2/2 | — | `minos-storage/src/test/java/com/minos/storage/local/store/QueryViewWeightTest.java#estimatedWeightIsNotBelowTheHeapRetainedByTheView`, `minos-engine/src/test/java/com/minos/testsupport/SettledHeapTest.java#theMeasureIsTheCommonValueOfTheFirstTwoEqualConsecutiveReadings`, `minos-engine/src/test/java/com/minos/testsupport/SettledHeapTest.java#aHeapThatNeverSettlesFailsTheMeasure` | couverte |
| Un échec d'ouverture PostgreSQL nomme la classe de sa cause | tous (serveur réel : sauté sans serveur fourni) | V13, V14, V15 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#everyListedStateHasItsOwnCode`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#anyOtherStateHasTheGeneralCode`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#theStateOfAFollowingExceptionIsRead`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresOpenFailureTest.java#theMessageOfTheServerStaysInTheCause`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresStorageBackendProviderTest.java#anUnreachableServerFailsOpeningWithoutLeakingTheSecret`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresOpenFailureServerTest.java#aRefusedPasswordIsAnAuthenticationRefusal`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresOpenFailureServerTest.java#anAbsentDatabaseIsNamedByItsCode`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresOpenFailureServerTest.java#aUserWithoutTheRightToCreateTheSchemaIsAPrivilegeRefusal` | couverte |
| Un mot de passe PostgreSQL indisponible a son propre code | tous ; « Fichier sans droit de lecture » sous Linux seulement, sauté sous Windows et si le compte lit tout | V13, V15, V16 | `minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java#everyDefectOfThePasswordFileHasTheSameCodeAndAPublicMessageWithoutTheFile`, `minos-engine/src/test/java/com/minos/storage/AbsoluteSecretFileTest.java#aSecretTheAccountMayNotReadHasTheCodeOfAnUnavailableFile`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryConfigurationTest.java#aMissingPasswordHasItsOwnCode`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresStorageBackendProviderTest.java#refusesAMissingPasswordByItsCodeWithoutTryingAConnection`, `minos-engine/src/test/java/com/minos/storage/AbsoluteSecretFileTest.java#anAbsoluteSecretIsRead`, `minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java#resolvesPasswordFromFileWithoutPuttingItInMainConfiguration`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryConfigurationTest.java#aMissingSettingIsNamedByItsEnvironmentVariableAndNeverEchoesTheOthers` | couverte |
| Les snapshots conservés d'un projet se listent et se lisent par identifiant | tous | V17, V18 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#theActiveSnapshotComesFirstThenTheHistoricalOnesFromTheMostRecent`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#anAlteredHistoricalSnapshotIsRefusedAndTheActiveOneStaysReadable`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#theSameContentInTwoFormatsIsOneSnapshot`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#aContentPublishedAgainIsAsRecentAsItsLastPublication`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#aContentPublishedAgainKeepsTheDateOfItsFirstPublication`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#theActiveSnapshotComesFirstThenTheHistoricalOnesFromTheMostRecent`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#anAlteredHistoricalSnapshotIsRefusedAndTheActiveOneStaysReadable`, `minos-engine/src/test/java/com/minos/store/CodeKnowledgeSnapshotStoreRetainedDefaultsTest.java#onlyTheActiveSnapshotIsRead` | couverte |
| La lecture d'un snapshot historique n'entre pas dans le cache de vues | tous | V18 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#theActiveViewIsStillServedByTheCacheAfterAHistoricalRead`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#aFailedReadReleasesItsReservation`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreRetainedTest.java#aSnapshotHeavierThanTheBudgetIsRefusedBeforeItIsBuilt`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#theActiveViewIsStillServedByTheCacheAfterAHistoricalRead`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#aFailedReadReleasesItsReservation`, `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStoreRetainedTest.java#aSnapshotHeavierThanTheBudgetIsRefusedBeforeItsPayloadIsAsked` | couverte |

Les tests PostgreSQL se connectent à un serveur fourni de l'extérieur (`minos.postgresql.test.url`, `.user`,
`.password`, repli sur `MINOS_TEST_POSTGRES_*`) ; sans serveur, ils se sautent et sont comptés, sauf avec
`-Dminos.postgresql.tests.required=true` (`minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupport.java`).
`Verify (ubuntu-24.04)` les exécute en mode requis ; `Verify (windows-2022)` les saute.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E5 | Le test de migration écrit en dur la liste des versions 1 à 7 ; le scénario « Base plus récente que le runtime » cite une version supérieure à la courante, le test 999 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV1Test.java#aPopulatedV1DatabaseMigratesToTheCurrentVersionWithItsData`, `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java#CURRENT_VERSION` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E6 | Un échec de suppression de l'arbre de staging après promotion est ignoré ; rien ne prouve sa récupération ultérieure | `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycle.java#promote` | [Question] Récupération par la rétention, à vérifier |

## Questions ouvertes

Aucune.
