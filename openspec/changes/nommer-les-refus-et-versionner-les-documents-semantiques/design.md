# Design

**Profil :** complet. Quatre comportements exécutables et deux formats persistés changent.

## Contexte

Motivation : voir `proposal.md`. Les quatre corrections sont indépendantes. Trois ne changent qu'un message de refus ; la
quatrième ajoute une donnée persistée à l'index sémantique, dans les deux backends.

## État vérifié au HEAD

[Existant vérifié] au commit `1b44da718`. Aucun test Java n'a été exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| Quatre refus du pointeur, tous sans nom de fichier ; deux sont figés par test | `minos-storage/src/main/java/com/minos/storage/local/store/ActiveSnapshotRepository.java:88`, `minos-storage/src/test/java/com/minos/storage/local/store/ActivePointerCorruptionTest.java:28` |
| Les six étapes de migration partagent une transaction et un seul `catch` | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:62` |
| Le message générique est figé pour un serveur injoignable, cas sans étape | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresStorageBackendProviderTest.java:67` |
| La chaîne d'audit est contrôlée par le constructeur de `HostedTenantState`, par des `IllegalArgumentException` que le magasin enveloppe toutes de la même façon | `minos-engine/src/main/java/com/minos/hosted/HostedTenantState.java:56` |
| L'index est à jour si snapshot, provider, modèle et dimensions sont égaux | `minos-application/src/main/java/com/minos/application/semantic/SemanticIndexService.java:207` |
| Les vecteurs sont réutilisés par clé stable et somme de contrôle du document | `minos-application/src/main/java/com/minos/application/semantic/SemanticIndexService.java:146` |
| Le format local est nommé dans le fichier et gardé par un gate littéral | `scripts/quality/check-semantic-retrieval-consistency.py:121` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Message du pointeur | spec : nomme le fichier | code : générique | groupe 1 |
| Message de migration | spec : nomme l'étape | code : générique | groupe 2 |
| Message de chaîne altérée | spec : nomme une chaîne altérée | code : `invalid hosted tenant payload` | groupe 3 |
| Version des documents | spec : comparée | code : absente | groupe 4 |

## Exigences couvertes

| Exigence | Section |
|---|---|
| `persistance-snapshots` › Un pointeur actif illisible fait échouer l'ouverture de façon explicite | D1 |
| `persistance-snapshots` › Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte | D2 |
| `controle-tenant-heberge` › Une chaîne d'audit stockée altérée est refusée à la lecture | D3 |
| `recherche-semantique` › Une synchronisation sans changement n'écrit rien | D4, D5, D6, D7 |

## Objectifs et non-objectifs

Objectif : un opérateur sait quel objet est en cause sans lire la pile. Non-objectif : réparer cet objet.

## Responsabilités et frontières des composants

La version courante appartient à `SemanticDocumentFactory`, qui construit les documents. `minos-domain` ne fait que la
transporter, `minos-storage` que la conserver. Aucune dépendance entre modules n'est ajoutée (ARCH-0068).

## Modèle de domaine et invariants

- `documentVersion` est un entier supérieur ou égal à 1, porté par `IndexSnapshot` et `IndexMetadata`.
- Un index sans version enregistrée se lit en version 1, celle du format actuel.
- `HostedAuditChainException` étend `IllegalArgumentException` : les appelants actuels restent valables.

## Traitements et interactions

Voir les vues « synchronisation » et « refus à l'ouverture ».

## États et transitions

Voir la vue d'états de l'index. Aucun état n'est ajouté : une version différente donne `STALE`.

## Contrats d'interface

| Opération | Refus ou sortie | Compatibilité |
|---|---|---|
| Lecture du pointeur actif | `<refus actuel> (active.pointer)`, nom seul, jamais le chemin | Message seulement |
| Ouverture PostgreSQL, étape en échec | `PostgreSQL schema migration to version <n> failed` | Message seulement |
| Lecture d'un tenant | `altered hosted audit chain` | Message seulement |
| État de l'index sémantique | limitation `SEMANTIC_INDEX_DOCUMENTS_STALE` | Additif |

## Persistance et intégrité

- Local : `index-v3.bin` ajoute `documentVersion` à l'en-tête. Les formats 1 et 2 restent lus.
- PostgreSQL : le schéma 7 ajoute `semantic_index_meta.document_version integer NOT NULL`, supérieur ou égal à 1. Une
  ligne existante prend la version 1 ; la colonne ne garde aucune valeur par défaut (D7).

## Transactions, concurrence et idempotence

Inchangées : la migration reste une transaction sous verrou consultatif, l'index local un remplacement atomique, et
`replaceConditionally` relit le snapshot actif dans la frontière d'écriture.

## Sécurité et isolation

Les messages ne portent ni chemin absolu, ni identifiant de tenant, ni texte SQL. Le détail de l'erreur reste dans la
cause, que les surfaces ne publient pas. La chaîne altérée reste refusée : seul le message change.

## Erreurs et reprise

Le pointeur, la base et le tenant restent inchangés après un refus. Un index périmé se reconstruit à la synchronisation
suivante.

## Observabilité

Non applicable : aucun journal ni compteur nouveau.

## Performance et mesure

La comparaison d'un entier déjà lu avec les métadonnées ne coûte aucune lecture. Un changement de version relit les
sources du projet et ne demande d'embedding que pour les contenus modifiés. [Question] non bloquante : durée d'une
reconstruction sur un grand projet, non mesurée.

## Compatibilité, migration et retour arrière

- Montée : aucun index n'est invalidé, la version 1 étant à la fois la valeur lue par défaut et la valeur courante.
- Retour arrière local : un binaire antérieur ne voit pas `index-v3.bin` et signale un index manquant, reconstructible.
- Retour arrière PostgreSQL : un binaire antérieur refuse le schéma 7, comme pour toute version de schéma plus récente.

## Diagrammes

### Vues du changement

| Vue | Où, ou pourquoi non applicable | Destination durable |
|---|---|---|
| Composants | « Quelles parties changent ? » | dossier `recherche-semantique` |
| Séquence | « Que fait une synchronisation quand la version change ? » | dossier `recherche-semantique` |
| Activité | « Quel objet un refus à l'ouverture nomme-t-il ? » | dossiers `persistance-snapshots` et `controle-tenant-heberge` |
| Classes | « Qui porte la version des documents ? » | dossier `recherche-semantique` |
| États | « Quand l'index devient-il périmé ? » | dossier `recherche-semantique` |
| Entité-relation | « Quelle colonne le schéma 7 ajoute-t-il ? » | dossier `persistance-snapshots` |
| Packages | Non applicable : aucune dépendance entre modules ou packages n'est ajoutée | — |
| Cas d'utilisation | Non applicable : aucune commande, option ni outil ne change | — |
| Déploiement | Non applicable : aucun processus, conteneur ni port ne change | — |
| Contexte | Non applicable : PostgreSQL et Ollama sont déjà les seuls systèmes externes concernés | — |

### Quelles parties changent ?

Type : composants (`flowchart`), cible.

```mermaid
flowchart LR
  subgraph APP["minos-application"]
    SIS["SemanticIndexService<br/>compare la version"]
    SDF["SemanticDocumentFactory<br/>porte la version courante"]
  end
  subgraph DOM["minos-domain"]
    SVS["SemanticVectorStore<br/>IndexMetadata, IndexSnapshot"]
  end
  subgraph ENG["minos-engine"]
    HTS["HostedTenantState<br/>contrôle la chaîne"]
  end
  subgraph STO["minos-storage"]
    FSV["FileSemanticVectorStore"]
    PSV["PostgresSemanticVectorStore"]
    PSM["PostgresSchemaMigrator"]
    ASR["ActiveSnapshotRepository"]
    FHC["FileHostedControlPlaneStore"]
  end
  SIS --> SDF
  SIS --> SVS
  FSV --> SVS
  PSV --> SVS
  PSV --> PSM
  FHC --> HTS
```

### Que fait une synchronisation quand la version change ?

Type : séquence UML (`sequenceDiagram`), cible.

```mermaid
sequenceDiagram
  participant S as SemanticIndexService
  participant V as SemanticVectorStore
  participant F as SemanticDocumentFactory
  participant E as EmbeddingProvider
  S->>V: metadata(projectId)
  V-->>S: snapshot, modèle, documentVersion
  alt snapshot, modèle et version égaux
    S-->>S: READY, aucune écriture
  else l'un des trois diffère
    S->>F: build(projet, snapshot)
    F-->>S: documents et sommes de contrôle
    S->>V: checksums(projectId)
    loop document au contenu nouveau ou modifié
      S->>E: embed(clé, contenu)
      E-->>S: vecteur
    end
    S->>V: replaceConditionally(index en version courante)
    alt le snapshot actif a changé entre-temps
      V-->>S: StaleSemanticSyncException, index précédent conservé
    else
      V-->>S: index remplacé
    end
  end
```

### Quel objet un refus à l'ouverture nomme-t-il ?

Type : activité (`flowchart`), cible.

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

### Qui porte la version des documents ?

Type : classes UML (`classDiagram`), cible.

```mermaid
classDiagram
  class SemanticDocumentFactory {
    +int DOCUMENT_VERSION
    +build() List~SemanticDocument~
  }
  class IndexSnapshot {
    +String snapshotId
    +String modelId
    +int documentVersion
  }
  class IndexMetadata {
    +String snapshotId
    +String modelId
    +int documentVersion
    +int documentCount
  }
  class SemanticIndexService {
    +synchronize() UpdateReport
    +status() Status
  }
  SemanticIndexService ..> SemanticDocumentFactory : version courante
  SemanticIndexService ..> IndexMetadata : compare
  SemanticIndexService ..> IndexSnapshot : écrit
  IndexMetadata ..> IndexSnapshot : dérivé de
```

### Quand l'index devient-il périmé ?

Type : états UML (`stateDiagram-v2`), cible.

```mermaid
stateDiagram-v2
  [*] --> MISSING
  MISSING --> READY: synchronisation réussie
  READY --> STALE: snapshot, modèle ou version des documents différent
  STALE --> READY: synchronisation réussie
  STALE --> STALE: synchronisation en échec, index précédent conservé
```

### Quelle colonne le schéma 7 ajoute-t-il ?

Type : entité-relation (`erDiagram`), cible.

```mermaid
erDiagram
  SEMANTIC_INDEX_META ||--o{ SEMANTIC_DOCUMENTS : "project_id"
  SEMANTIC_INDEX_META {
    uuid project_id PK
    text snapshot_id
    text model_id
    integer document_count
    integer document_version "ajoutée, 1 pour une ligne existante, sans défaut"
  }
  SEMANTIC_DOCUMENTS {
    uuid project_id PK
    text stable_key PK
    text checksum
  }
```

## Décisions

- **D1.** [Proposition] Le nom `active.pointer` est ajouté entre parenthèses aux refus actuels. Alternative écartée : le chemin complet, interdit dans un message public.
- **D2.** [Proposition] Chaque étape est appliquée par une boucle qui connaît sa version cible et enveloppe son échec. Un échec hors étape garde le message générique. Alternative écartée : recopier le message SQL, qui peut porter des données.
- **D3.** [Proposition] Une exception propre à la chaîne, sous-type d'`IllegalArgumentException`, est levée par le domaine et reconnue par le magasin. Alternative écartée : reconnaître le texte du message.
- **D4.** [Proposition] La version est une constante entière de `SemanticDocumentFactory`, à augmenter quand le contenu ou le découpage des documents change. Alternative écartée : une empreinte du code, instable d'une compilation à l'autre.
- **D5.** [Proposition] Un test compare les documents d'une fixture à leurs sommes attendues : une modification du contenu sans changement de version échoue.
- **D6.** [Proposition] Une version différente donne `STALE` avec `SEMANTIC_INDEX_DOCUMENTS_STALE`. Alternative écartée : garder `READY`, qui annoncerait à jour un index qui ne l'est pas.
- **D7.** [Décision, 2026-12-24] La colonne `document_version` n'a pas de valeur par défaut : un MINOS de schéma 6 encore démarré échoue à écrire un index sémantique jusqu'à son remplacement, et l'index existant reste inchangé. Alternative écartée : `DEFAULT 1`, qui laisse passer cette écriture et garde sur ses documents la version enregistrée par un autre binaire.

## Qualification des capacités

Qualifié après exécution des tests sur Ubuntu 24.04 et Windows Server 2022, PostgreSQL compris.

## Risques et compromis

| Risque | Réponse |
|---|---|
| Un message figé par un test ou un gate littéral | Chercher l'ancien texte dans `scripts/` et les tests avant de le changer |
| Un oubli d'augmenter la version | Test de D5 |
| Un retour arrière PostgreSQL refusé | Règle déjà en vigueur, à dire dans les notes de version |

## Vérification

`./mvnw -B -ntp -pl minos-storage,minos-application -am test`, puis `python .claude/scripts/run_gates.py --fast`. Les
tests PostgreSQL demandent Docker et sont prouvés en CI s'ils ne peuvent pas l'être sur le poste.

## Documentation durable à mettre à jour

Dossiers `persistance-snapshots` (E2, E3, vue entité-relation), `controle-tenant-heberge` (E2) et `recherche-semantique`
(E1, vues de séquence, classes et états) ; notes de la prochaine version pour le schéma 7.

## Traçabilité

| Exigence | Scénario | Conception | Tâche | Preuve |
|---|---|---|---|---|
| `persistance-snapshots` › Un pointeur actif illisible fait échouer l'ouverture de façon explicite | Pointeur vide, Pointeur tronqué | D1 | 1.1, 1.2 | `ActivePointerCorruptionTest` (`anEmptyPointerIsRefused`, `aPointerCutInTheMiddleIsRefused` et les autres refus), `ActiveSnapshotPointerBytesTest` |
| `persistance-snapshots` › Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte | Échec pendant la migration | D2 | 2.1, 2.2 | `PostgresSchemaUpgradeFromV1Test` (`aFailingStepRollsBackTheWholeMigration`, `aStepRefusedByTheServerNamesItsVersionAndLeavesTheDatabaseUsable`) |
| `controle-tenant-heberge` › Une chaîne d'audit stockée altérée est refusée à la lecture | Événement retiré au milieu de la chaîne | D3 | 3.1, 3.2 | `FileHostedControlPlaneStoreRefusalTest` (`refusesAStoredAuditChainWhoseMiddleEventWasRemoved`, `refusesAStoredAuditChainWhoseEventsWerePermuted`, `refusesAStoredAuditChainWhoseSequenceAnchorIsNotTheLastEvent`), `HostedAuditChainTamperingTest` |
| `recherche-semantique` › Une synchronisation sans changement n'écrit rien | Version des documents changée, Index écrit avant l'enregistrement de la version | D4, D5, D6, D7 | 4.1 à 4.5 | `SemanticSynchronizeCostTest` (`anIndexOfAnotherDocumentVersionIsStaleAndOnlyItsChangedDocumentsAreEmbedded`), `FileSemanticVectorStoreTest` (`readsLegacyV1AndMigratesOnNextReplace`, `readsFormatV2AsVersionOneAndMigratesOnNextReplace`), `PostgresSchemaUpgradeFromV4Test` (`aV6DatabaseReadsItsSemanticIndexAsVersionOneAndTheReplayedStepKeepsALaterVersion`, `aWriterOfSchemaV6IsRefusedOnAMigratedDatabaseAndTheExistingIndexIsUnchanged`, `aWriterOfSchemaV6IsRefusedOnANewDatabaseAndTheExistingIndexIsUnchanged`), `SemanticDocumentVersionGuardTest`, `SemanticDocumentVersionTest` |

## Questions ouvertes

Aucune bloquante.
