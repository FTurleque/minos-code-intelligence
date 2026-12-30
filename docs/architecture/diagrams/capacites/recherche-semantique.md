# Capacité `recherche-semantique` — dossier durable

Spec de référence : [openspec/specs/recherche-semantique/spec.md](../../../../openspec/specs/recherche-semantique/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ; vues du signal lexical relevées au commit `9bcd854aa` (2026-12-26) ; vues du contexte hybride relevées au commit `fb2bf267e` (2026-12-26) ; vue de la mesure du tas ajoutée sur la base du commit `dca88474d` (2026-12-29) ; vues de la recherche dans les documents ajoutées sur la base du commit `c0c0b7432` (2026-12-30).

## Objet et périmètre

[Exigence] La recherche sémantique et hybride répond à coût borné (un seul chargement du snapshot actif, aucun
vecteur chargé à la requête), détecte un index remplacé pendant la requête, synchronise l'index par différentiel
sans écriture inutile, et n'utilise le service géré `minos-ollama` que depuis le runtime Docker. Acteurs :
l'utilisateur de la CLI (`semantic-search`, `hybrid-search`), un agent par MCP, l'API Java. Hors périmètre : la
qualité des embeddings du modèle.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3, V8, V11, V14 |
| Séquence nominale et refus | V1, V4, V7, V9, V13, V15 |
| Activité ou décision | V10, V12, V16 ; les autres décisions (repli structurel, réutilisation d'un vecteur, refus) sont les `alt` de V1, V4 et V7 |
| Domaine | V5, V17 |
| États | V2 |
| Persistance | V6 |
| Packages | Non applicable : les services tiennent dans le seul package `com.minos.application.semantic` ; les ports et leurs adaptateurs sont en V3 et V14 |
| Cas d'utilisation | Non applicable : une seule intention, chercher, servie par quatre surfaces (V3) |
| Déploiement | Couvert par [deployment-docker-connecte](../application/deployment-docker-connecte.md) : `minos-ollama` et `minos-postgres` ; rien de propre en natif |
| Contexte externe | V7 : Ollama est le seul système externe interrogé |

### Comment une recherche hybride combine-t-elle les signaux et quand se replie-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une requête hybride lit le
snapshot actif au plus une fois », « Une requête hybride ne charge aucun vecteur et ne calcule aucune taille
d'index », « Un index modifié pendant une requête reste détecté »

```mermaid
sequenceDiagram
  autonumber
  participant SURF as "IdeIntelligenceCommand / MinosApplicationMcpBackend / LocalSemanticCodeIntelligenceApi"
  participant H as "HybridSearchService"
  participant ST as "Snapshots (store de connaissance)"
  participant IX as "SemanticIndexService"
  participant SS as "SemanticSearchService"
  participant VS as "SemanticVectorStore"
  SURF->>H: search(projet, requête)
  H->>ST: loadActiveKnowledge (seul chargement complet)
  alt aucun snapshot actif
    H-->>SURF: IllegalStateException
  end
  H->>IX: statusWithoutSize (identifiant actif léger + métadonnées)
  alt état différent de READY (DISABLED, MISSING, STALE)
    H-->>SURF: score lexical + graphe, SEMANTIC_SIGNAL_UNAVAILABLE_STRUCTURED_FALLBACK_USED
  else READY
    H->>VS: documents() si le corpus en cache ne correspond plus (sans vecteurs)
    H->>SS: search (jusqu'à 3 tentatives)
    SS->>VS: search(vecteur de la requête)
    alt statut avant et après différents, tentatives épuisées
      SS-->>H: aucun hit, SEMANTIC_INDEX_CHANGED_DURING_QUERY
      Note over H: limitation non reprise (écart E2)
    else index stable
      SS-->>H: hits
    end
    H-->>SURF: score sémantique + lexical + graphe
  end
```

`HybridSearchService.search`
(`minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java#search`) charge le
snapshot actif une fois, lit l'état de l'index sans calculer sa taille, réutilise le corpus en cache tant que
l'identité de l'index ne change pas, puis pondère : avec index, 0,50 sémantique, 0,35 lexical, 0,15 graphe ; sans
index, 0,70 lexical, 0,30 graphe avec une limitation déclarée. `SemanticSearchService` relit le statut avant et
après la recherche et rejoue au plus trois fois
(`minos-application/src/main/java/com/minos/application/semantic/SemanticSearchService.java#MAX_SNAPSHOT_READ_ATTEMPTS`).

### Quels états l'index sémantique traverse-t-il ?

Type : stateDiagram-v2 (UML, machine à états) · Portée : existant vérifié · Exigences : « Une synchronisation
sans changement n'écrit rien », « Le différentiel est équivalent à un remplacement complet »

```mermaid
stateDiagram-v2
  [*] --> DISABLED: aucun provider d'embedding
  [*] --> NO_ACTIVE_SNAPSHOT: provider présent, aucun snapshot actif
  [*] --> MISSING: snapshot actif, aucune métadonnée d'index
  [*] --> STALE: snapshot, modèle ou version des documents différent de l'index
  [*] --> READY: snapshot, modèle et version des documents identiques
  MISSING --> READY: synchronize (documents, embeddings, replaceConditionally)
  STALE --> READY: synchronize (vecteurs réutilisés par empreinte)
  READY --> READY: synchronize sans changement, aucune écriture
  READY --> STALE: nouveau snapshot promu, modèle ou version des documents changé
  MISSING --> MISSING: synchronize devancée par un nouveau snapshot, rien écrit
  STALE --> STALE: synchronize devancée par un nouveau snapshot, rien écrit
```

Les états sont ceux de `SemanticIndexService.State`
(`minos-application/src/main/java/com/minos/application/semantic/SemanticIndexService.java#State`), calculés à
chaque lecture (ils ne sont pas persistés). La limitation dit ce qui diffère : `SEMANTIC_INDEX_SNAPSHOT_STALE`,
`SEMANTIC_INDEX_MODEL_STALE` ou `SEMANTIC_INDEX_DOCUMENTS_STALE`. Une synchronisation écrit par `replaceConditionally` : si un nouveau
snapshot est promu entre-temps, elle est refusée et l'index précédent reste en place. L'indexation déclenche la
synchronisation après promotion, sans la rendre fatale.

Le corpus hybride, les vecteurs de requête et l'index vectoriel local gardent au plus le plus petit de leur plafond
configuré et de leur part du tas (`HeapShare` : 6 %, 1 % et 2 %) ; une entrée plus lourde n'est pas gardée et la
requête rend le même résultat. Une recherche sur un index local plus lourd que son cache le décode en entier à chaque
requête : limite déclarée (ADR DATA-0085, point 19).

### Quels composants servent une recherche ou une synchronisation ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Une requête hybride lit le
snapshot actif au plus une fois », « Une synchronisation sans changement n'écrit rien »

```mermaid
flowchart LR
  subgraph SURF["surfaces"]
    CLI["minos-cli : IdeIntelligenceCommand"]
    MCP["minos-mcp : MinosApplicationMcpBackend"]
    API["minos-api : LocalSemanticCodeIntelligenceApi"]
    NEX["minos-nexus : NexusSemanticSignalService"]
  end
  subgraph APP["minos-application"]
    HS["HybridSearchService, HybridContextBuilder"]
    SS["SemanticSearchService"]
    IX["SemanticIndexService : compare la version des documents"]
    DF["SemanticDocumentFactory : porte la version courante"]
    EP["EmbeddingProvider : LocalHashEmbeddingProvider, OllamaEmbeddingProvider"]
    IDX["ProjectIndexingUseCase"]
  end
  subgraph PORTS["ports"]
    VS["minos-domain : SemanticVectorStore"]
    KS["minos-engine : CodeKnowledgeSnapshotStore"]
  end
  subgraph STO["minos-storage"]
    FV["ProjectMutationSemanticVectorStore, FileSemanticVectorStore"]
    PV["PostgresSemanticVectorStore"]
  end
  CLI --> HS
  CLI --> SS
  CLI --> IX
  MCP --> HS
  MCP --> SS
  API --> HS
  NEX --> HS
  HS --> SS
  SS --> IX
  IDX -->|"après promotion"| IX
  IX --> DF
  IX --> EP
  IX --> VS
  IX --> KS
  FV -. "implémente" .-> VS
  PV -. "implémente" .-> VS
```

Seules les dépendances principales sont tracées : l'API Java atteint aussi `SemanticSearchService` et
`SemanticIndexService`, et la recherche emploie le même fournisseur pour vectoriser la requête. `ProjectIndexingUseCase`
appelle la synchronisation après une indexation réussie et rend son échec comme diagnostic
(`minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java#semanticRefresh`).

### Que fait une synchronisation, et quand n'écrit-elle rien ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une synchronisation sans changement
n'écrit rien », « La construction des documents sémantiques ouvre chaque fichier source une fois », « L'écriture
PostgreSQL est proportionnelle aux documents modifiés », « Le différentiel est équivalent à un remplacement complet »

```mermaid
sequenceDiagram
  autonumber
  participant C as "Appelant"
  participant IX as "SemanticIndexService"
  participant KS as "CodeKnowledgeSnapshotStore"
  participant DF as "SemanticDocumentFactory"
  participant EP as "EmbeddingProvider"
  participant VS as "SemanticVectorStore"
  C->>IX: synchronize(projet)
  alt aucun fournisseur
    IX-->>C: DISABLED, rien n'est écrit
  end
  IX->>VS: metadata (snapshot, modèle, version des documents)
  IX->>KS: activeSnapshotId, si un index existe
  alt même snapshot, même modèle et même version des documents
    IX-->>C: READY, aucun document construit ni écrit
  end
  IX->>KS: loadActiveKnowledge
  alt aucun snapshot actif
    IX-->>C: IllegalStateException
  end
  IX->>DF: build (chaque fichier source lu une fois)
  alt mémoire de travail estimée au-delà de la borne
    IX-->>C: IOException, index précédent intact
  end
  IX->>VS: checksums, si le modèle est le même et la réutilisation tient en mémoire
  loop chaque document nouveau ou changé
    IX->>EP: embed
  end
  IX->>VS: replaceConditionally(index en version courante, snapshot attendu)
  alt un autre snapshot est devenu actif
    VS-->>IX: StaleSemanticSyncException, index précédent intact
    IX-->>C: échec
  else snapshot inchangé
    VS-->>IX: index remplacé
    IX-->>C: READY, comptes ajoutés, changés, retirés, réutilisés
  end
```

Un document de même clé stable et de même empreinte part sans vecteur (`IndexedDocument.reusingStoredVector`) : le magasin
garde celui qu'il a, et PostgreSQL n'envoie que les vecteurs nouveaux
(`minos-storage/src/main/java/com/minos/storage/postgresql/semantic/PostgresSemanticWriteQueries.java#replace`). Quand la
réutilisation ne tient pas dans la borne, tout est recalculé avec la limitation
`SEMANTIC_REUSE_SKIPPED_WORKING_SET_BUDGET`.

### Quels types décrivent un index sémantique et ses ports ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Le différentiel est équivalent à un
remplacement complet », « Une requête hybride ne charge aucun vecteur et ne calcule aucune taille d'index »

```mermaid
classDiagram
  class SemanticVectorStore {
    <<interface>>
    +metadata(projectId) IndexMetadata
    +documents(projectId) IndexDocuments
    +checksums(projectId) IndexChecksums
    +search(projectId, query, limit, minimumScore) VectorHit
    +replaceConditionally(next, expectedActiveSnapshotId, reader)
  }
  class IndexSnapshot {
    projectId
    snapshotId
    providerId
    modelId
    dimensions
    documentVersion
  }
  class IndexMetadata {
    snapshotId
    providerId
    modelId
    dimensions
    documentVersion
    documentCount
  }
  class IndexedDocument {
    +reusesStoredVector()
    +reusingStoredVector(SemanticDocument)
  }
  class SemanticDocument {
    stableKey
    kind
    fileId
    content
    checksum
  }
  class SemanticDocumentKind {
    <<enumeration>>
    SYMBOL
    FILE
    CHUNK
  }
  class SemanticVector {
    stableKey
    +dimensions()
  }
  class EmbeddingProvider {
    <<interface>>
    +id()
    +modelId()
    +dimensions()
    +embed(stableKey, text) SemanticVector
    +limitations()
  }
  SemanticVectorStore ..> IndexSnapshot : remplace
  SemanticVectorStore ..> IndexMetadata : lit
  IndexSnapshot *-- IndexedDocument
  IndexedDocument --> SemanticDocument
  IndexedDocument --> "0..1" SemanticVector
  SemanticDocument --> SemanticDocumentKind
  EmbeddingProvider ..> SemanticVector
  EmbeddingProvider <|.. LocalHashEmbeddingProvider
  EmbeddingProvider <|.. OllamaEmbeddingProvider
```

`metadata`, `documents` et `checksums` séparent ce qu'une requête lit de l'index complet : la recherche hybride n'a pas
besoin des vecteurs. `documentVersion` est la version du contenu et du découpage des documents : la version courante est
une constante de la fabrique
(`minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java#DOCUMENT_VERSION`), et un
index qui n'en a enregistré aucune se lit en version 1. L'identité d'un index est le triplet snapshot, modèle (fournisseur, nom, dimensions) et projet
(`minos-domain/src/main/java/com/minos/semantic/SemanticVectorStore.java`). Les lectures paginées du même port sont
décrites dans [exploration-semantique](exploration-semantique.md).

### Comment l'index sémantique est-il persisté ?

Type : erDiagram (entité-relation, non UML) · Portée : existant vérifié · Exigences : « L'écriture PostgreSQL est
proportionnelle aux documents modifiés », « Le différentiel est équivalent à un remplacement complet »

```mermaid
erDiagram
  projects ||--o| semantic_index_meta : "index"
  semantic_index_meta ||--o{ semantic_documents : "compte"
  semantic_index_meta {
    uuid project_id PK
    text snapshot_id
    text provider_id
    text model_id
    integer dimensions
    integer document_version
    bigint built_at
    integer document_count
  }
  semantic_documents {
    uuid project_id PK
    text stable_key PK
    text document_id
    text snapshot_id
    text kind
    text source_id
    text file_id
    text content
    text checksum
    vector embedding
  }
```

Aucune clé étrangère SQL ne relie ces tables : le lien est `project_id`, et la clé de `semantic_documents` est composée
(`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java`). `embedding` est du type
`vector` de pgvector. En stockage local, les mêmes informations tiennent dans un fichier `index-v3.bin` par projet
(`minos-storage/src/main/java/com/minos/storage/local/store/FileSemanticVectorStore.java`). Un fichier `index-v1.bin` ou
`index-v2.bin` reste lu, en version de documents 1 ; il est supprimé après la publication de l'index suivant.

### Quand le service Ollama est-il joint, et que rend-il en cas d'échec ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Le service géré minos-ollama n'est
joint que depuis le runtime Docker », « Un MINOS_HOME configuré pour Docker reste ouvrable par un lanceur natif »,
« Le corps d'une réponse d'erreur Ollama est borné et assaini »

```mermaid
sequenceDiagram
  autonumber
  participant B as "Composition"
  participant E as "OllamaEmbeddingProvider"
  participant S as "SemanticIndexService / SemanticSearchService"
  participant O as "Ollama (bouclage ou minos-ollama)"
  B->>E: construction (adresse, modèle, RuntimeLocation)
  alt hôte ni de bouclage ni minos-ollama
    E-->>B: IllegalArgumentException
  end
  Note over E: minos-ollama hors Docker : construit, avec une limitation déclarée
  S->>E: embed(clé, texte)
  alt minos-ollama hors du runtime Docker
    E-->>S: IOException de configuration, aucune connexion
  else adresse joignable depuis ce runtime
    E->>O: POST /api/embed, sans proxy ni redirection
    alt statut hors 2xx
      O-->>E: corps d'erreur
      E-->>S: IOException : statut et extrait assaini
    else réponse non conforme
      O-->>E: vecteur absent, de mauvaise dimension ou non fini
      E-->>S: IOException
    else réponse valide
      O-->>E: un vecteur
      E-->>S: SemanticVector
    end
  end
```

L'extrait d'erreur lit au plus 4 Kio, garde 512 caractères et passe par `PublicErrorMessages.sanitize`, qui retire un
texte sensible (`minos-application/src/main/java/com/minos/application/semantic/OllamaEmbeddingProvider.java#readErrorExcerpt`).
La limitation est `OLLAMA_MANAGED_SERVICE_UNREACHABLE_OUTSIDE_DOCKER` : l'application s'ouvre et le statut l'annonce.

### Où les identifiants composés sont-ils lus, et qui reçoit le résultat ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : segmentation des identifiants
composés, texte sans identifiant composé inchangé

```mermaid
flowchart LR
  subgraph SURF["lecteurs du signal lexical"]
    CLI["minos-cli : ide hybrid-search, hybrid-context"]
    MCP["minos-mcp : minos_hybrid_search, minos_hybrid_context"]
    API["minos-api : LocalSemanticCodeIntelligenceApi"]
    NEX["minos-nexus : NexusSemanticSignalService"]
    EXP["SemanticCorpusQueryService : mode hybride de l'explorateur"]
  end
  subgraph APP["minos-application"]
    CB["HybridContextBuilder"]
    HS["HybridSearchService : combine les signaux, garde les meilleurs documents"]
    LC["LexicalCorpus : textes normalisés et termes par document"]
    LR["LexicalTextReader : texte normalisé, identifiants et mots"]
    DF["SemanticDocumentFactory : contenu non segmenté"]
  end
  CLI --> HS
  MCP --> HS
  API --> HS
  NEX --> HS
  EXP --> HS
  CLI --> CB
  MCP --> CB
  API --> CB
  CB --> HS
  HS --> DF
  HS --> LC
  LC --> LR
```

Le contenu des documents n'est pas segmenté : l'index sémantique et `DOCUMENT_VERSION` n'en dépendent pas. Seule la
lecture en mémoire l'est, par une classe unique pour le contenu et pour la requête
(`minos-application/src/main/java/com/minos/application/semantic/LexicalTextReader.java#read`).

### Quand le contenu et la requête sont-ils lus en termes ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : segmentation des identifiants composés

```mermaid
sequenceDiagram
  autonumber
  participant S as Surface
  participant H as HybridSearchService
  participant C as "corpus en cache"
  participant L as LexicalCorpus
  S->>H: search(projet, requête)
  alt corpus absent du cache ou d'une autre identité
    H->>L: of(contenus), une passe par texte
    H->>C: ranger documents et termes, poids compté
  else corpus en cache
    C-->>H: documents et termes
  end
  H->>L: query(requête), lue comme un contenu
  loop chaque document
    L-->>H: part des termes présents, bonus de phrase
  end
  H-->>S: meilleurs résultats, signal LEXICAL
```

Le contenu est lu une fois par corpus, la requête une fois par appel. Les termes comptent dans le poids du corpus
(`minos-application/src/main/java/com/minos/application/semantic/LexicalCorpus.java#weight`), donc dans le plafond du cache.

### Comment un identifiant devient-il des termes ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : segmentation des identifiants
composés, texte sans identifiant composé inchangé

```mermaid
flowchart TD
  jeton(["Identifiant : suite de lettres, chiffres et _"]) --> entier["Terme : l'identifiant en minuscules"]
  entier --> frontiere{"Une frontière : _ , minuscule ou chiffre puis majuscule, fin d'une suite de majuscules avant une minuscule ?"}
  frontiere -->|"non"| un(["Un seul terme"])
  frontiere -->|"oui"| mots["Couper à chaque frontière, mettre en minuscules"]
  mots --> court{"Mot de moins de deux caractères ?"}
  court -->|"oui"| ecarte["Mot écarté"]
  court -->|"non"| garde["Mot ajouté aux termes"]
  ecarte --> fin(["Termes : l'identifiant entier et ses mots"])
  garde --> fin
```

Une lettre suivie d'un chiffre n'est pas une frontière : `sha256Hex` donne `sha256` et `hex`. Un fragment (« greet »)
n'est pas un terme ; le document `GreetingService` reste rendu avec 0,25, car le bonus de phrase cherche la requête
entière comme suite de caractères (`minos-application/src/main/java/com/minos/application/semantic/LexicalCorpus.java#Query.score`).

### D'où viennent deux documents pour un même symbole, et où l'un est-il écarté ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : un document par symbole
dans le contexte hybride

```mermaid
flowchart LR
  subgraph APP["minos-application"]
    DF["SemanticDocumentFactory"]
    SD["document SYMBOL : sourceId du symbole"]
    CD["document CHUNK : même sourceId"]
    FD["document FILE : sourceId du fichier"]
    HS["HybridSearchService : classement de tous les documents"]
    CB["HybridContextBuilder : un document par sourceId de symbole, le CHUNK s'il est classé"]
  end
  DF --> SD
  DF --> CD
  DF --> FD
  SD --> HS
  CD --> HS
  FD --> HS
  HS --> CB
```

La sélection vit dans le constructeur de contexte : la recherche hybride rend toujours les deux documents
(`minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java#build`).

### Comment un résultat classé est-il gardé, remplacé, écarté ou coupé ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : un document par symbole dans le
contexte hybride, omission d'un doublon déclarée

```mermaid
flowchart TD
  suivant(["Résultat suivant du classement"]) --> plein{"maxDocuments atteint ou budget épuisé ?"}
  plein -->|"oui"| tronque(["truncated vrai, arrêt"])
  plein -->|"non"| genre{"Document SYMBOL ou CHUNK ?"}
  genre -->|"non : FILE"| garde["Garder, compter ses tokens"]
  genre -->|"oui"| vu{"sourceId déjà gardé ?"}
  vu -->|"oui"| ecarte["Écarter, noter l'omission"]
  vu -->|"non"| source{"CHUNK du symbole parmi les résultats lus ?"}
  source -->|"oui"| extrait["Prendre le contenu du CHUNK, au rang et au score du résultat"]
  source -->|"non"| garde
  extrait --> garde
  garde --> suivant
  ecarte --> suivant
```

Quand le résultat est le `SYMBOL` et que le `CHUNK` prend sa place, le `SYMBOL` est écarté : l'omission est notée. Le
mieux classé n'est pas toujours celui qui porte les lignes de source : le signal `GRAPH` ne s'ajoute qu'aux documents
`SYMBOL` (`minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java#search`).

### Dans quel ordre le poids d'un corpus hybride est-il comparé au tas ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié (tests) · Exigences : mesure du tas retenu par le
corpus hybride sans délai fixe

```mermaid
sequenceDiagram
  participant T as HybridCorpusWeightTest
  participant H as SettledHeap
  participant S as HybridSearchService
  T->>T: charger le snapshot et l'état de l'index
  T->>H: mesurer
  H-->>T: tas avant
  T->>S: première recherche, construit le corpus
  T->>H: mesurer
  alt deux lectures consécutives égales
    H-->>T: tas après
    T->>S: corpusCacheStats
    S-->>T: poids estimé
    T->>T: poids estimé supérieur ou égal au tas retenu
  else limite de tours atteinte
    H-->>T: erreur d'assertion, aucun verdict sur le poids
  end
```

La première mesure échoue de la même façon. L'aide est partagée par les tests et les outils qui mesurent un tas retenu
(`minos-engine/src/test/java/com/minos/testsupport/SettledHeap.java#bytes`) ; la règle est dans
[testing.md](../../../developer/testing.md), « Mesure de tas ».

### Qui parcourt, qui refuse et qui classe dans les documents ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié (tests) · Exigences : recherche dans les documents (voir
« Exigences »)

```mermaid
flowchart LR
  subgraph semantique["minos-application"]
    service["DocumentSearchService"]
    sections["DocumentSections"]
    lexical["LexicalCorpus"]
    cache["CorpusCache"]
    hybride["HybridSearchService"]
  end
  subgraph moteur["minos-engine"]
    admission["DocumentAdmission"]
    regles["ProjectIgnoreRules"]
    port["ProjectFileListing"]
    lecteur["ConfinedFileOpener"]
  end
  subgraph git["minos-integration-git"]
    adaptateur["GitProjectFileListing"]
    reglesgit["GitIgnoreRules"]
    confiance["TrustedRepositoryOpening"]
  end
  service --> admission
  service --> regles
  service --> port
  service --> lecteur
  service --> sections
  service --> lexical
  service --> cache
  hybride --> cache
  adaptateur -->|"implémente"| port
  adaptateur --> confiance
  adaptateur --> reglesgit
  adaptateur --> regles
```

`minos-integration-git/src/main/java/com/minos/integration/git/GitProjectFileListing.java#list` rend les fichiers que ni Git ni
MINOS n'ignorent ; `minos-application/src/main/java/com/minos/application/semantic/DocumentSearchService.java#search` choisit, lit
et classe. Les trois surfaces qui l'appellent sont dans
[surfaces-publiques](surfaces-publiques.md).

### Comment une recherche dans les documents répond-elle, et quand est-elle refusée ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié (tests) · Exigences : recherche dans les documents (voir
« Exigences »)

```mermaid
sequenceDiagram
  autonumber
  participant A as Appelant
  participant S as DocumentSearchService
  participant G as ProjectFileListing
  participant D as DocumentAdmission
  participant L as Lecture confinée
  A->>S: projet, requête, portée
  S->>G: fichiers que ni Git ni MINOS n'ignorent
  alt dépôt refusé ou règles illisibles
    G-->>S: échec
    S-->>A: erreur, aucun fichier ouvert
  else liste rendue, ou projet hors de Git
    G-->>S: chemins, tailles, dates
    S->>D: format et nom
    D-->>S: admis ou refusé
    opt identité changée depuis le dernier corpus
      S->>L: lire les fichiers admis
      L-->>S: contenus
      S->>S: découper et construire le corpus
    end
    S-->>A: sections classées, compteurs, limitations
  end
```

Un refus n'est jamais remplacé par une recherche plus large
(`minos-integration-git/src/main/java/com/minos/integration/git/GitIgnoreRules.java#ignored`).

### Quels contrôles un document passe-t-il avant d'être ouvert ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié (tests) · Exigences : recherche dans les documents (voir
« Exigences »)

```mermaid
flowchart TD
  debut(["Fichier du projet"]) --> git{"Écarté par les règles de Git ?"}
  git -->|"oui"| ignore(["Écarté, non compté"])
  git -->|"non, ou hors de Git"| minos{"Écarté par les règles de MINOS ?"}
  minos -->|"oui"| ignore
  minos -->|"non"| format{"Format de la portée ?"}
  format -->|"non"| ignore
  format -->|"oui"| secret{"Un composant au nom de secret ?"}
  secret -->|"oui"| refuse(["Écarté et compté"])
  secret -->|"non"| lien{"Fichier ordinaire, sans lien ?"}
  lien -->|"non"| ignore
  lien -->|"oui"| lisible{"16 Mio au plus et UTF-8 ?"}
  lisible -->|"non"| refuse
  lisible -->|"oui"| admis(["Découpé et cherché"])
```

Le nom suffit à refuser
(`minos-engine/src/main/java/com/minos/source/DocumentAdmission.java#secretNamed`). Une valeur sensible dans un fichier au nom
ordinaire n'est pas détectée ; chaque réponse le dit.

### Quels types portent la recherche dans les documents ?

Type : classDiagram (UML, classes) · Portée : existant vérifié (tests) · Exigences : recherche dans les documents (voir
« Exigences »)

```mermaid
classDiagram
  class ProjectFileListing {
    <<interface>>
    +list(Path projectRoot, ProjectIgnoreRules ignoreRules, SourceBudgetPolicy budget) FileListing
  }
  class FileListing {
    <<record>>
    +boolean gitRulesApplied
    +boolean nestedRepositoriesLeftOut
    +boolean conditionalConfigurationLeftOut
    +List files
  }
  class DocumentScope {
    <<enumeration>>
    DOCUMENTATION
    CONFIGURATION
  }
  class DocumentAdmission {
    +inScope(DocumentScope scope, String relativePath) boolean
    +secretNamed(String relativePath) boolean
  }
  class DocumentHit {
    <<record>>
    +String fileId
    +int startLine
    +int endLine
    +String heading
    +String content
    +double score
    +boolean truncated
  }
  class CorpusCache {
    +stats() CorpusCacheStats
  }
  class DocumentSearchService {
    +search(String projectReference, DocumentRequest request) DocumentResponse
  }
  class HybridSearchService
  DocumentSearchService --> ProjectFileListing
  DocumentSearchService --> CorpusCache
  HybridSearchService --> CorpusCache
  DocumentSearchService ..> DocumentAdmission
  DocumentSearchService ..> DocumentHit
  ProjectFileListing ..> FileListing
  DocumentAdmission ..> DocumentScope
```

Le corpus hybride et ceux des documents vivent dans un seul cache, sous un seul plafond
(`minos-application/src/main/java/com/minos/application/semantic/CorpusCache.java#keep`).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Une requête hybride lit le snapshot actif au plus une fois | 2/2 | V1, V3 | `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#aHybridSearchLoadsTheActiveSnapshotAtMostOnce`, `minos-storage/src/test/java/com/minos/storage/local/store/ActiveSnapshotIdTest.java#theIdentifierIsReadWithoutOpeningTheSnapshotFile` | couverte |
| Une requête hybride ne charge aucun vecteur et ne calcule aucune taille d'index | 3/3 | V1, V5 | `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#aHybridSearchLoadsNoVectorAndComputesNoIndexSize`, `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#aSecondHybridSearchOverTheSameIndexReadsNoDocument`, `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#theIndexStatusStillReportsItsSize` | couverte |
| Un index modifié pendant une requête reste détecté | 2/2 sur le résultat final (nombre de tentatives non compté) | V1 | `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#hitsOfAnotherIndexAreNeverReturned`, `minos-application/src/test/java/com/minos/application/semantic/SemanticQueryPathStatesTest.java#aReplacedIndexIsReadAgainAndItsDocumentsReplaceTheCachedOnes` | partielle |
| La construction des documents sémantiques ouvre chaque fichier source une fois | 4/4 | V4 | `minos-application/src/test/java/com/minos/application/semantic/SemanticDocumentFactorySourceReadsTest.java#aFileWithTwentySymbolsIsReadOnce`, `minos-application/src/test/java/com/minos/application/semantic/SemanticDocumentFactorySourceReadsTest.java#theDocumentsAreThoseOfTheReadingPerSymbol`, `minos-application/src/test/java/com/minos/application/semantic/SemanticDocumentFactorySourceReadsTest.java#theSymbolsOfAFileMissingFromTheDiskFallBackToTheirOwnText` | couverte |
| Aucun contenu de source n'est conservé après la construction | 1/1 par reconstruction (pas par une demande d'extrait) | — | `minos-application/src/test/java/com/minos/application/semantic/SemanticDocumentFactorySourceReadsTest.java#aFileChangedAfterABuildIsReadAgainByTheNextOne` | partielle |
| Une synchronisation sans changement n'écrit rien | tous au niveau du service (pas par `minos index`) | V2, V3, V4, V5, V6 | `minos-application/src/test/java/com/minos/application/semantic/SemanticSynchronizeCostTest.java#anUnchangedReadyIndexIsNeitherRebuiltNorRewritten`, `minos-application/src/test/java/com/minos/application/semantic/SemanticSynchronizeCostTest.java#anotherModelTakesTheFullPath`, `minos-application/src/test/java/com/minos/application/semantic/SemanticSynchronizeCostTest.java#anIndexOfAnotherDocumentVersionIsStaleAndOnlyItsChangedDocumentsAreEmbedded`, `minos-application/src/test/java/com/minos/application/semantic/SemanticDocumentVersionGuardTest.java#theDocumentsOfTheFixtureAreThoseOfTheirVersion`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticVectorStoreTest.java#readsFormatV2AsVersionOneAndMigratesOnNextReplace`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresSchemaUpgradeFromV4Test.java#aV6DatabaseReadsItsSemanticIndexAsVersionOneAndTheReplayedStepKeepsALaterVersion` | partielle |
| L'écriture PostgreSQL est proportionnelle aux documents modifiés | 3/3 (serveur PostgreSQL de test requis ; sauté sans lui) | V4, V6 | `minos-storage/src/test/java/com/minos/storage/postgresql/semantic/PostgresSemanticDifferentialSyncTest.java#oneChangedDocumentOutOfNIsTheOnlyVectorSent`, `minos-storage/src/test/java/com/minos/storage/postgresql/semantic/PostgresSemanticDifferentialSyncTest.java#aMovedDocumentLeavesTheRowsOfAFullReplacement`, `minos-domain/src/test/java/com/minos/semantic/SemanticVectorReuseTest.java#aDocumentWithoutAVectorMustBeMarkedAsReusingItsStoredVector` | couverte |
| Le différentiel est équivalent à un remplacement complet | 2/2 (serveur PostgreSQL de test requis) | V2, V4, V5, V6 | `minos-storage/src/test/java/com/minos/storage/postgresql/semantic/PostgresSemanticDifferentialSyncTest.java#anEntirelyReusedTargetLeavesTheRowsOfAFullReplacement`, `minos-storage/src/test/java/com/minos/storage/postgresql/semantic/PostgresSemanticDifferentialSyncTest.java#aFailureAfterTheRemovalOfDocumentsLeavesThePreviousIndex` | couverte |
| Le service géré minos-ollama n'est joint que depuis le runtime Docker | 3/3 | V7 | `minos-application/src/test/java/com/minos/application/semantic/OllamaEmbeddingProviderRuntimeLocationTest.java#theManagedServiceFromTheDockerLocationIsAcceptedAndNotDeclaredUnusable`, `minos-application/src/test/java/com/minos/application/semantic/OllamaEmbeddingProviderRuntimeLocationTest.java#theManagedServiceFromTheDefaultNativeLocationFailsAtUseBeforeAnyNameResolution`, `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/M23SemanticProviderConfigurationTest.java#openRefusesAnUnknownRuntimeLocationByName` | couverte |
| Un MINOS_HOME configuré pour Docker reste ouvrable par un lanceur natif | 2/2 | V7 | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/M23SemanticProviderConfigurationTest.java#nativeOpenOfADockerConfiguredHomeSucceedsAndReportsTheProviderUnusable` | couverte |
| Le corps d'une réponse d'erreur Ollama est borné et assaini | 2/2 | V7 | `minos-application/src/test/java/com/minos/application/semantic/OllamaEmbeddingProviderErrorBodyTest.java#aLargeErrorBodyIsBoundedInTheMessage`, `minos-application/src/test/java/com/minos/application/semantic/OllamaEmbeddingProviderErrorBodyTest.java#anErrorBodyNamingAnAbsolutePathIsOmittedButTheStatusRemains` | couverte |
| La preuve inter-processus du verrou de synchronisation échoue quand son détenteur ne démarre pas | 3/3 | — | `minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticSyncConsistencyTest.java#crossJvmFileLockBlocksConditionalReplaceUntilReleased`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticSyncConsistencyTest.java#lockHolderThatCannotStartFailsTheProofInsteadOfSkippingIt`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticSyncConsistencyTest.java#lockHolderFailureKeepsOnlyTheBoundedTailOfALargeErrorOutput` | couverte |
| Les caches de la recherche sémantique sont plafonnés par une part du tas | 4/4 | — | `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#underASmallHeapTheCorpusAndQueryCeilingsAreTheirShares`, `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#underALargeHeapTheCorpusAndQueryCeilingsAreTheConfiguredOnes`, `minos-application/src/test/java/com/minos/application/semantic/HybridQueryCostTest.java#aCorpusHeavierThanTheCeilingIsNotKeptAndTheAnswerIsTheSame`, `minos-engine/src/test/java/com/minos/store/cache/HeapShareTest.java#aShareOutsideOneToHundredPercentIsRefusedByName`, `minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticVectorStoreTest.java#underASmallHeapTheIndexCacheCeilingIsItsShare` | couverte |
| Le signal lexical hybride reconnaît les mots d'un identifiant composé | 6/6 | V8, V9, V10 | `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#theWordsOfAMixedCaseIdentifierAreFound`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#theWordsOfAnIdentifierWithUnderscoresAreFoundByWordsAndByAnotherSpelling`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#theEndOfARunOfCapitalsIsABoundary`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#theWholeIdentifierStaysATermAndRanksFirst`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#aFragmentOfAWordIsNoTermAndEarnsNothingMoreThanThePhraseBonus`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#aLetterFollowedByADigitIsNoBoundary`, `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridSegmentationEquivalenceTest.java#aFragmentOfAWordKeepsItsSignalAndAWordEarnsMore` | couverte |
| La segmentation ne change pas le signal d'un texte sans identifiant composé | 3/3 | V10 | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridSegmentationEquivalenceTest.java#aTextWithoutCompoundIdentifierKeepsItsRankingBitForBit`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#aWordOfOneCharacterIsNoTerm`, `minos-application/src/test/java/com/minos/application/semantic/HybridIdentifierSegmentationTest.java#accentedWordsAndScriptsWithoutCaseKeepTheirSignal` | couverte |
| Le contexte hybride ne rend qu'un document par symbole | 8/8 | V11, V12 | `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theSourceLinesTakeTheRankOfTheSymbolDocument`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theSourceLinesRankedBeyondTheBudgetAreStillReturned`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theSymbolDocumentIsReturnedWhenItsSourceLinesAreNotRanked`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#aDeclarationIsReturnedOnceByItsSourceLines`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theBudgetOfTheDocumentLeftOutGoesToTheNextOne`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theDocumentOfAFileIsKeptNextToTheChunkOfItsSymbol`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theHybridSearchStillReturnsBothDocuments`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theSameRequestGivesTheSameContext` | couverte |
| Une omission de doublon dans le contexte hybride est déclarée | 4/4 | V12 | `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theSourceLinesRankedBeyondTheBudgetAreStillReturned`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#theOmissionFollowsTheLimitationsOfTheRanking`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#withoutDuplicateTheContextIsTheOneOfTheRanking`, `minos-application/src/test/java/com/minos/application/semantic/HybridContextDeduplicationTest.java#aDuplicateBeyondTheBudgetIsNotDeclared` | couverte |
| La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe | 3/3 | V13 | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridCorpusWeightTest.java#estimateBoundsTheRetainedHeapForEveryAlphabetAndLineLength`, `minos-engine/src/test/java/com/minos/testsupport/SettledHeapTest.java#aHeapThatNeverSettlesFailsTheMeasure`, `minos-engine/src/test/java/com/minos/testsupport/SettledHeapTest.java#aHeapThatSettlesAtTheLastRoundIsMeasured` | couverte |
| La recherche dans les documents ne lit qu'une liste fermée de formats | 2/2 | V14, V16 | `minos-engine/src/test/java/com/minos/source/DocumentAdmissionTest.java#anyOtherFileBelongsToNoScope`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#eachScopeOpensItsFormatsOnly`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#theSearchCallsNoModelAndReadsNoIndex` | couverte |
| Un fichier ignoré n'est jamais lu par la recherche dans les documents | 9/9 ; le lien symbolique est éprouvé sous Linux seulement | V14, V15, V16 | `minos-integration-git/src/test/java/com/minos/integration/git/GitProjectFileListingTest.java#theListedFilesAreThoseGitDoesNotIgnore`, `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/DocumentSearchCompositionTest.java#theComposedSearchLeavesOutWhatGitMinosAndTheNamesSetAside` | couverte |
| La recherche dans les documents déclare une configuration Git non lue | 1/1 | V17 | `minos-integration-git/src/test/java/com/minos/integration/git/GitProjectFileListingTest.java#aConditionalConfigurationIsDeclared`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#aProjectOutsideGitSaysSo` | couverte |
| Un fichier au nom de secret est toujours refusé | 3/3 | V16 | `minos-engine/src/test/java/com/minos/source/DocumentAdmissionTest.java#aSecretNameIsRefusedAsAFileAsADirectoryAndInAnyCase`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#aSecretNameIsNeverOpenedAndIsCounted` | couverte |
| Un résultat de recherche dans les documents est situé et déclaré | 4/4 | V15, V17 | `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#theFirstResultIsTheSectionThatAnswers`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#theOrderIsTheScoreThenThePathThenTheLine` | couverte |
| La recherche dans les documents est bornée | 3/3 | V15, V17 | `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#tooManyDocumentsAreAnErrorAndNeverAPartialAnswer`, `minos-application/src/test/java/com/minos/application/semantic/DocumentSearchServiceTest.java#theTwoSearchesShareOneCeilingAndAnswerTheSame` | couverte |

Les tests PostgreSQL se sautent sans serveur de test (`minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupport.java`) :
`Verify (ubuntu-24.04)` les exécute en mode requis, `Verify (windows-2022)` les saute.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E2 | La recherche hybride ignore les limitations de la recherche sémantique : un index changé pendant la requête donne des scores sémantiques nuls tout en restant annoncé `semanticAvailable=true`, contraire au principe capability-honest | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java#semanticScores` | [Proposition] Défaut à corriger par un changement (reprendre la limitation dans la réponse hybride), avec test rouge |
| E3 | Aucun test ne compte les tentatives (trois au plus) | `minos-application/src/main/java/com/minos/application/semantic/SemanticSearchService.java#MAX_SNAPSHOT_READ_ATTEMPTS` | [Proposition] Test complémentaire |
| E4 | Un index supprimé entre la lecture du statut et celle des métadonnées donne une `NoSuchElementException`, pas une limitation | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java#search` | [Question] Cas non spécifié ; à trancher avec E2 |
| E5 | Un modèle injoignable au moment de la requête propage une `IOException`, sans repli lexical ; la spec ne fixe rien | `minos-application/src/main/java/com/minos/application/semantic/SemanticSearchService.java#queryVector` | [Question] Décision métier : erreur ou repli déclaré ? |

## Questions ouvertes

Aucune.
