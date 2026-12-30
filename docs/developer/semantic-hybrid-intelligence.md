# Intelligence sémantique et hybride — M20 / M23

M20 a ajouté une couche de retrieval conceptuel **optionnelle** au-dessus des facts structurés MINOS. M23 ajoute une voie d'embeddings learned locale et mesurée, sans changer l'autorité du système. Cette couche améliore le rappel et le ranking ; elle ne remplace jamais les identités, relations, graphes, preuves ou snapshots.

## Autorité des données

```text
facts structurés MINOS                 autoritatifs
  symboles / relations / ProgramGraph
                 ↓
        SemanticDocumentFactory        reconstruisible
                 ↓
        EmbeddingProvider              optionnel
          ├─ local-hash                référence non learned
          └─ local-ollama              learned, loopback-only
                 ↓
        SemanticVectorStore            cache reconstruisible
                 ↓
        semantic / hybrid ranking      HEURISTIC / DERIVED
```

Un résultat vectoriel ne doit jamais créer ou renforcer artificiellement une relation `CALLS`, `DEPENDS_ON`, `DATA_FLOW`, `IMPLEMENTS` ou autre.

## Documents sémantiques

`SemanticDocumentFactory` produit trois unités :

- `SYMBOL` — identité et métadonnées d'un symbole ;
- `CHUNK` — extrait de source autour d'un symbole localisé ;
- `FILE` — représentation bornée du contenu symbolique d'un fichier.

Chaque unité possède :

- un `stableKey` indépendant du snapshot ;
- un `checksum` de contenu ;
- un `id` lié au snapshot ;
- le projet/snapshot source ;
- le type, la source et la plage de lignes.

Le couple `stableKey + checksum` est la base de l'invalidation incrémentale.

## EmbeddingProvider

```java
String id();
String modelId();
int dimensions();
SemanticVector embed(String stableKey, String text);
```

Le provider est absent par défaut.

### Provider de référence M20

```text
MINOS_SEMANTIC_PROVIDER=local-hash
```

`LocalHashEmbeddingProvider` est déterministe, local et sans réseau. Il sert de provider de référence pour valider le pipeline et **n'est pas un modèle de langage ni un modèle learned**.

### Provider learned local M23

```text
MINOS_SEMANTIC_PROVIDER=ollama
MINOS_SEMANTIC_MODEL=<model-local>
MINOS_SEMANTIC_DIMENSIONS=<dimensions>
MINOS_SEMANTIC_ENDPOINT=http://127.0.0.1:11434/api/embed   # optionnel
```

`OllamaEmbeddingProvider` accepte uniquement un endpoint loopback (ou, depuis le runtime Docker seulement, le service géré `minos-ollama` ; hors Docker, `embed` le refuse avant toute résolution de nom, BE-0089), ne suit pas les redirects, borne timeout/réponse et vérifie les dimensions retournées. MINOS ne télécharge aucun modèle. La qualité du modèle est validée séparément par Recall@3/MRR/nDCG@3 ; un endpoint fonctionnel ne suffit pas à qualifier un modèle.

Un provider inconnu doit échouer explicitement ; il ne peut pas provoquer un fallback silencieux vers un service distant.

Voir [Semantic Retrieval 2.0 — M23](semantic-retrieval-2.md).

## Vector store

`SemanticVectorStore` conserve un `IndexSnapshot` avec :

```text
projectId
snapshotId
providerId
modelId
dimensions
builtAtEpochMilli
documents + vectors
```

M20 a introduit `index-v1.bin` avec composantes float64. M23 a introduit le float32 (`index-v2.bin`). Le magasin écrit `index-v3.bin`, en float32 avec la version des documents, et lit encore les deux formats précédents. Le remplacement reste atomique et le cache mémoire utilise exactement la même quantification float32 que le disque, afin qu'un redémarrage ne change pas le ranking à cause d'une divergence cache/persistance.

Le store peut être supprimé puis reconstruit depuis le snapshot actif. Un changement de provider, modèle ou dimensions invalide la réutilisation des anciens vecteurs. Un changement de la version des documents (`SemanticDocumentFactory.DOCUMENT_VERSION`, à augmenter quand leur contenu ou leur découpage change) rend l'index `STALE` avec `SEMANTIC_INDEX_DOCUMENTS_STALE` ; la synchronisation garde les vecteurs des documents dont le contenu est identique.

## Synchronisation incrémentale

`SemanticIndexService.synchronize(...)` :

1. construit les documents du snapshot actif ;
2. compare le modèle courant au précédent index ;
3. compare `stableKey + checksum` ;
4. réutilise les vecteurs inchangés ;
5. embed uniquement ajouts/modifications ;
6. retire les documents disparus ;
7. remplace atomiquement l'index ;
8. rapporte nombre d'embeddings, réutilisations, suppressions, durée et taille disque.

Lorsqu'un provider est activé dans le runtime natif, `minos index` déclenche cette synchronisation après la publication structurée. Une erreur sémantique est un diagnostic : elle ne rétrograde pas un snapshot structuré déjà publié avec succès.

## Semantic search

`SemanticSearchService` exige un index `READY` et calcule la similarité cosinus exacte avec des bornes de résultats.

Chaque hit porte :

```text
score
nature = HEURISTIC
providerId
modelId
limitations
```

Les limitations contractuelles incluent :

```text
VECTOR_SCORE_IS_RANKING_SIGNAL_NOT_STRUCTURAL_FACT
VECTOR_SEARCH_LINEAR_SCAN
ANN_NOT_ENABLED_M21_S8_KEEP_CURRENT_BACKEND
```

M23 ajoute un cache LRU process-local de 256 embeddings de requêtes maximum, clé par provider/modèle/dimensions/requête. Ce cache est jetable et n'est jamais autoritatif.

## Pourquoi le scan exact reste actif

M21-S8 a mesuré le STANDARD déterministe et conclu :

```text
status=PASS
decision=KEEP_CURRENT_M20_BACKEND
```

M23 n'introduit donc ni HNSW, ni Lucene, ni vector database. Une nouvelle structure ANN exige d'abord une nouvelle mesure démontrant un bottleneck réel.

## Hybrid ranking

`HybridSearchService` conserve les signaux séparés :

| Signal | Nature | Rôle |
|---|---|---|
| `LEXICAL` | `DERIVED` | correspondance de termes/phrase |
| `GRAPH` | `DERIVED` | centralité locale simple dans le snapshot |
| `SEMANTIC` | `HEURISTIC` | rappel conceptuel vectoriel |

Sans index sémantique READY, la recherche reste fonctionnelle en `LEXICAL_GRAPH`.

Avec index READY, le mode devient `LEXICAL_GRAPH_SEMANTIC`. La combinaison reste une décision de ranking, jamais un fait de code.

### Signal lexical et identifiants composés

`LexicalTextReader` lit de la même façon le contenu d'un document et la requête. Un terme est un identifiant entier, en
minuscules, d'au moins deux caractères ; un identifiant composé donne aussi ses mots :

| Frontière lue | Exemple | Termes |
|---|---|---|
| `_` | `greeting_service` | `greeting_service`, `greeting`, `service` |
| minuscule ou chiffre, puis majuscule | `sha256Hex` | `sha256hex`, `sha256`, `hex` |
| fin d'une suite de majuscules suivie d'une minuscule | `HTTPServerConfig` | `httpserverconfig`, `http`, `server`, `config` |

Le signal est la part des termes de la requête que porte le document, plus 0,25 quand son texte contient la requête
entière, dans la limite de 1. Ce bonus compare des caractères, pas des termes : un fragment de mot (« greet » dans
`GreetingService`) reçoit donc 0,25, sans compter comme terme.

Limites : le passage d'une lettre à un chiffre n'est pas une frontière (« sha » ne trouve pas `sha256` comme terme), une
écriture sans casse n'en a aucune, et un nom écrit tout en minuscules (`greetingservice`) reste un seul terme. Les mots
ne sont ni racinisés ni pondérés : « service » compte autant que « authentication ». La lecture du corpus est linéaire
en la longueur des textes ; `LexicalCorpus` la garde avec le corpus en cache, et son poids compte dans le plafond du
cache.

## Mesures de pertinence

`SemanticSearchEvaluator`, outil de test des sources de test de `minos-bootstrap` (`com.minos.bootstrap.semantic`, hors de la production depuis le changement `retirer-les-services-sans-appelant-de-production`), fournit :

- Recall@K ;
- MRR ;
- nDCG@K ;
- différence hybride vs baseline lexicale.

M20 possède une preuve contrôlée du pipeline. M23 ajoute une preuve bloquante contre le **modèle learned local réellement configuré** :

```text
Recall@3 >= 0.75
MRR      >= 0.70
nDCG@3   >= 0.72
```

Le corpus est versionné dans `fixtures/m23/semantic-quality-v1.json` et le rapport est écrit dans `target/m23-quality/learned-semantic-quality.json`.

## Recherche dans les documents

`DocumentSearchService` cherche par mots dans les fichiers Markdown (portée `documentation`) ou dans les fichiers YAML, JSON,
TOML, XML et `.properties` (portée `configuration`) d'un projet. Elle est à part : ses résultats ne portent aucun symbole, rien
n'est écrit dans l'index et aucun modèle n'est appelé. `minos_search_documents`, `ide document-search`
et `DocumentSearchApi` l'offrent.

- **Fichiers** : `ProjectFileListing` (moteur) les liste, `GitProjectFileListing` l'implémente : JGit ouvre le dépôt et lit
  sa configuration, `GitIgnorePattern` évalue chaque règle comme Git. `.gitignore` imbriqués, `info/exclude` et fichier
  d'exclusion de l'utilisateur s'appliquent, même à un fichier suivi. Une règle illisible ou inapplicable refuse la recherche ;
  un `includeIf` donne `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`. Hors de Git, la réponse porte `GIT_IGNORE_RULES_NOT_APPLICABLE` ; un dépôt imbriqué n'est pas
  parcouru et donne `NESTED_GIT_REPOSITORIES_NOT_SEARCHED`.
- **Noms de secrets** : `DocumentAdmission` écarte un fichier dont un composant du chemin porte un nom de secret, sans l'ouvrir.
  La réponse en donne le nombre. Une valeur sensible dans un fichier au nom ordinaire n'est pas détectée.
- **Extraits** : une section Markdown va d'un titre `#` au suivant ; les autres formats se coupent par blocs de lignes. Un extrait
  tient dans 768 tokens.
- **Bornes** : un nombre de pas pour les règles de Git et un autre pour celles de MINOS, `SourceBudgetPolicy` pour
  le parcours, `SemanticIndexBudget` pour les sections et leur texte, un quart du tas pour la construction. Un dépassement est une erreur, jamais une réponse partielle.
- **Cache** : `CorpusCache` garde ce corpus et le corpus hybride sous un seul plafond. Un fichier dont la taille ou la date change
  est relu à la requête suivante. Un corpus plus grand que ce plafond n'est pas gardé : chaque recherche relit alors les fichiers.

La pertinence n'est pas mesurée, faute de corpus annoté pour ces fichiers.

## Context builder v2

`HybridContextBuilder` applique avant retour :

- `maxDocuments <= 100` ;
- `maxTokens <= 65 536` ;
- `maxTokensPerDocument <= maxTokens` ;
- troncature explicite par document ;
- invariant `usedTokens <= maxTokens`.

Le contexte n'invente aucun score supplémentaire : il consomme le ranking hybride déjà calculé.

### Un document par symbole

Un symbole situé a deux documents de même `sourceId`, `SYMBOL` et `CHUNK`. Le contexte n'en rend qu'un, à la place du
mieux classé des deux, avec son score et ses signaux ; l'autre ne compte ni dans `maxDocuments` ni dans `maxTokens`. Le
contenu, le genre, la clé stable et les lignes sont ceux du `CHUNK` quand il figure parmi les résultats lus
(`maxDocuments` × 3), sinon ceux du `SYMBOL`. Quand il en écarte au moins un, `limitations` finit
par `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`. Un doublon situé au-delà des budgets n'est pas lu, donc pas
déclaré : `truncated` le couvre. `truncated` reste faux quand seuls des doublons manquent. Les documents `FILE` ne sont
pas concernés, et `HybridSearchService` rend toujours chaque document classé.

Le classement donne la place, pas le contenu. Le signal `GRAPH` ne porte que sur les documents `SYMBOL` : à signal
lexical égal, un symbole qui a au moins une relation est mieux classé par son `SYMBOL`, qui n'a aucune ligne de source.
`HybridContextSelectionTest` (`minos-bootstrap`) compare la règle au contexte sans sélection et à une règle qui rendrait
le mieux classé tel quel.

Recouvrements non traités : les signatures d'un `FILE` et les `CHUNK` du même fichier, et les lignes communes aux
`CHUNK` de symboles imbriqués ou voisins.

## API et MCP

API Java additive : `SemanticCodeIntelligenceApi` v1 ; `DocumentSearchApi` v1 pour les documents.

La couche sémantique expose cinq tools MCP ([catalogue complet](generated/product-facts.md#catalogue-mcp)) :

```text
minos_semantic_index_status
minos_semantic_search
minos_hybrid_search
minos_hybrid_context
minos_search_documents
```

Le MCP reste read-only : aucune synchronisation d'index n'est déclenchée par une requête MCP.

## NEXUS v2

`NexusSemanticSignalService` exporte uniquement des candidats code-local et leurs signaux.

Frontière contractuelle :

```text
MINOS : facts de code + candidats/signaux code-local
NEXUS : ranking global multi-source + sélection finale + budget global
```

Cette séparation évite que la couche sémantique transforme MINOS en orchestrateur de contexte général.

## Qualification

M20 a été qualifié par `scripts/m20/run-final.ps1`, archivé depuis (jalon clos, aucun appelant vivant — voir la [règle des scripts de jalon](milestone-artifacts.md)) :

```text
scripts/history/m20/run-final.ps1
```

M23 ajoute :

```text
scripts/m23/run-final.ps1
```

Le runner M23 vérifie le modèle learned local, le corpus Recall/MRR/nDCG, le reactor Java 21 complet, JaCoCo incluant `semantic-learned-provider`, la release Windows, la parité IntelliJ, les invariants M22 et l'exact-head final.
