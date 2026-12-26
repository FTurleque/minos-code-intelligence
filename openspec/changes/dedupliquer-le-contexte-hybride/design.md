**Profil :** complet — la sélection des documents d'une réponse publique change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Sémantique et explorateur » (`minos-application`, classe
`HybridContextBuilder`). Aucune dépendance ne change.

## État vérifié au HEAD

[Existant vérifié] au commit `27e6780fb`, avant ce changement et après la segmentation des identifiants. Les lignes citées
de `HybridContextBuilder` sont celles de ce commit.

| Fait | Preuve |
|---|---|
| Document `SYMBOL` : `sourceId` vaut l'identifiant du symbole | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:87-90` |
| Document `CHUNK` : même `sourceId`, clé stable `chunk:<clé>:<lignes>` | même fichier, `:104-111` |
| Document `FILE` : `sourceId` vaut l'identifiant du fichier | même fichier, `:113-115` |
| Le `CHUNK` est l'extrait de source à deux lignes de contexte autour de la déclaration | même fichier, `:134-139` |
| Le contexte parcourt les résultats classés et s'arrête aux budgets, sans autre filtre | `minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:34-51` |
| Il demande au classement `maxDocuments` × 3 résultats | même fichier, `:27` |
| Le classement est trié par score décroissant puis par clé stable | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:100`, `:264-265` |
| Seul un document `SYMBOL` porte le signal `GRAPH` : un `CHUNK` ou un `FILE` vaut 0 | même fichier, `:87-88` |
| Sans index sémantique, le score vaut 0,70 × lexical + 0,30 × graphe ; avec, 0,50 × sémantique + 0,35 × lexical + 0,15 × graphe | même fichier, `:89-91` |
| La réponse reprend les limitations du classement | `HybridContextBuilder.java:52-54` |

### Doublons avant sélection

[Existant vérifié] Relevé au commit `5d37715e8` (code de production de `27e6780fb`), par
`./mvnw -B -ntp -pl minos-bootstrap -am test -Dtest=HybridContextSelectionTest -Dsurefire.failIfNoSpecifiedTests=false`.
Éléments rendus avec les bornes par défaut (dix au plus) qui répètent le `sourceId` d'un élément déjà rendu :

| Corpus | Requête | Éléments | Doublons |
|---|---|---|---|
| `SemanticHybridIntelligenceTest`, sans index sémantique | where is access enforced | 1 | 0 |
| idem | JwtGuard | 3 | 1 |
| idem, avec index sémantique | where is access enforced | 3 | 1 |
| idem | JwtGuard | 3 | 1 |

`HybridContextSelectionTest` garde le relevé requête par requête des autres corpus (« Performance et mesure »).

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le budget de documents ne mesure pas des déclarations distinctes | `docs/user/mcp.md`, « bornes strictes au nombre de documents » | `HybridContextBuilder.java:34-51` | Ce changement |
| « Un élément par déclaration » ne dit pas lequel : dès qu'un symbole a une relation, le mieux classé est souvent le `SYMBOL`, sans ligne de source | D1, qui raisonne à score égal | `HybridSearchService.java:87-91` ; relevé de « Performance et mesure » | Règle conservée ; alternative mesurée, en « Questions ouvertes » |

## Exigences couvertes

- recherche-semantique › Le contexte hybride ne rend qu'un document par symbole : D1, D2, D3.
- recherche-semantique › Une omission de doublon dans le contexte hybride est déclarée : D4.

## Objectifs et non-objectifs

Objectif : un élément de contexte par déclaration. Non-objectif : juger lequel des deux contenus est le meilleur
autrement que par le classement.

## Responsabilités et frontières des composants

`HybridContextBuilder` seul : il tient l'ensemble des `sourceId` déjà gardés pendant le parcours. `HybridSearchService`
ne change pas.

## Modèle de domaine et invariants

Non applicable : `ContextResponse` et `ContextItem` gardent leurs composants. Invariant : dans `items`, un `sourceId`
de document `SYMBOL` ou `CHUNK` apparaît au plus une fois.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Aucun champ nouveau. `limitations` peut contenir `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`, à la suite des
limitations du classement. `truncated` vaut vrai quand un budget arrête la lecture ou coupe un contenu, pas quand seuls
des doublons manquent. Surfaces : `minos_hybrid_context`, `minos ide hybrid-context`,
`SemanticCodeIntelligenceApi.buildHybridContext`. Compatibilité : additive (une valeur de plus dans une liste ouverte).

## Persistance et intégrité

Non applicable : rien n'est écrit, aucun index ne change.

## Transactions, concurrence et idempotence

Non applicable : calcul local à l'appel, déterministe pour un classement donné.

## Sécurité et isolation

Non applicable : aucune donnée nouvelle n'est lue ni rendue ; la règle retire des éléments.

## Erreurs et reprise

Non applicable.

## Observabilité

La limitation est le signal : un appelant sait que le classement contenait des doublons.

## Performance et mesure

Un ensemble de chaînes borné par `maxDocuments` (100 au plus). Aucun seuil.

Relevé par `HybridContextSelectionTest` (`minos-bootstrap`), bornes par défaut : 10 documents, 4 000 tokens, 800 par
document. Trois règles s'appliquent au même classement : **avant** (chaque document classé), **après** (la règle livrée,
comparée à la réponse réelle), **alternative** (le rang du mieux classé, mais le `CHUNK` pour contenu quand il est classé
aussi ; calculée dans le test seulement). « Source écartée » compte les déclarations rendues par leur seul `SYMBOL` alors
que leur `CHUNK` est parmi les trente résultats lus.

| Corpus (somme des requêtes) | Règle | Éléments | Déclarations distinctes | `CHUNK` | `usedTokens` | Source écartée |
|---|---|---|---|---|---|---|
| `HybridIntentCorpus`, 13 requêtes, sans relation | avant | 105 | 59 | 59 | 3 062 | 0 sur 59 |
| | après | 80 | 60 | 60 | 2 395 | 0 sur 60 |
| | alternative | 80 | 60 | 60 | 2 395 | 0 sur 60 |
| `HybridIntentCorpus`, une relation par fichier | avant | 105 | 57 | 52 | 3 070 | 5 sur 57 (9 %) |
| | **après** | 80 | 60 | **20** | 2 577 | **40 sur 60 (67 %)** |
| | alternative | 80 | 60 | 60 | 2 395 | 0 sur 60 |
| `SemanticHybridIntelligenceTest`, 2 requêtes, sans index sémantique | avant | 4 | 2 | 2 | 167 | 0 sur 2 |
| | après | 3 | 2 | 2 | 142 | 0 sur 2 |
| | alternative | 3 | 2 | 2 | 142 | 0 sur 2 |
| idem, avec index sémantique | avant | 6 | 2 | 2 | 206 | 0 sur 2 |
| | après | 4 | 2 | 2 | 156 | 0 sur 2 |
| | alternative | 4 | 2 | 2 | 156 | 0 sur 2 |
| `HybridRankingCorpus`, 38 requêtes, degrés inégaux | avant | 310 | 310 | 60 | 13 132 | 2 sur 310 |
| | après | 310 | 310 | 60 | 13 132 | 2 sur 310 |
| | alternative | 310 | 310 | 62 | 13 283 | 0 sur 310 |
| Index SCIP TypeScript du golden `mcp-all-tools`, requête « greeting » | avant | 10 | 9 | 1 | 267 | au moins 6 sur 9 |
| | **après** | 10 | 10 | **1** | 306 | **au moins 7 sur 10** |
| | alternative | non calculée | | | | |

Pour le golden, « source écartée » se lit sur les vingt premiers résultats de `minos_hybrid_search`, d'où « au moins ».
L'unique `CHUNK` rendu après sélection est celui d'un symbole dont le `SYMBOL` ne figure pas parmi ces vingt résultats.

Les deux corpus demandés n'ont aucune relation : le signal `GRAPH` y vaut 0 et la clé stable place le `CHUNK` devant. La
ligne « une relation par fichier » ajoute au premier une relation `CONTAINS` de chaque classe vers son membre : chaque
symbole a le degré maximal, le cas le plus favorable au `SYMBOL`. Dans ce cas la règle fait passer les extraits de source
de 52 à 20, et trois requêtes sur treize ne rendent plus aucune ligne de source (`retry backoff`, `impact analysis`,
`retry_with_backoff`).

Ce que ces mesures ne prouvent pas : les corpus sont écrits à la main ou tirés au hasard, leurs extraits font quelques
lignes, et aucun projet réel de taille courante n'est mesuré.

## Compatibilité, migration et retour arrière

La composition de `items` change quand il y avait des doublons. Retour arrière : retirer le filtre.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | D'où viennent deux documents pour un même symbole, et où sont-ils filtrés ? | Sémantique et explorateur | recherche-semantique › Le contexte hybride ne rend qu'un document par symbole | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un seul appel interne, sans refus ; la vue d'activité montre toute la logique | | | |
| Activité ou décision | flowchart (activité) | Comment un résultat classé est-il gardé, écarté ou coupé ? | Sémantique et explorateur | les deux exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun record modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable | | | |
| Persistance | erDiagram (entité-relation) | Non applicable | | | |
| Packages | flowchart (packages) | Non applicable | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil nouveau | | | |
| Déploiement | flowchart (déploiement) | Non applicable | | | |
| Contexte externe | flowchart (contexte) | Non applicable | | | |

### D'où viennent deux documents pour un même symbole, et où sont-ils filtrés ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : recherche-semantique › Le contexte hybride ne rend qu'un document par symbole

```mermaid
flowchart LR
  subgraph semantique["Sémantique : minos-application"]
    factory["SemanticDocumentFactory"]
    symbolDoc["document SYMBOL : sourceId du symbole"]
    chunkDoc["document CHUNK : même sourceId"]
    fileDoc["document FILE : sourceId du fichier"]
    hybrid["HybridSearchService : classement"]
    context["HybridContextBuilder"]
    filtre["un document par sourceId de symbole (cible)"]
  end
  factory --> symbolDoc
  factory --> chunkDoc
  factory --> fileDoc
  symbolDoc --> hybrid
  chunkDoc --> hybrid
  fileDoc --> hybrid
  hybrid --> context
  context -.->|"cible"| filtre
```

Le filtre vit dans le constructeur de contexte : le classement, lui, continue de tout rendre.

### Comment un résultat classé est-il gardé, écarté ou coupé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux exigences du delta

```mermaid
flowchart TD
  suivant(["Résultat suivant du classement"]) --> plein{"maxDocuments atteint ou budget épuisé ?"}
  plein -->|"oui"| tronque(["truncated vrai, arrêt"])
  plein -->|"non"| genre{"Document SYMBOL ou CHUNK ?"}
  genre -->|"non : FILE"| garde["Garder, compter ses tokens"]
  genre -->|"oui"| vu{"sourceId déjà gardé ?"}
  vu -->|"oui"| ecarte["Écarter, noter l'omission"]
  vu -->|"non"| garde
  garde --> suivant
  ecarte --> suivant
```

Le contrôle des budgets précède celui du doublon : un doublon qui arrive après l'arrêt n'est pas compté comme écarté,
ce que fixe le scénario « Doublon au-delà du budget ».

## Décisions

### D1 — Garder le mieux classé

[Proposition] Le classement décide déjà. À score égal, la clé stable place le `CHUNK` (lignes de source) avant le
`SYMBOL` (`HybridSearchService.java:264-265`). Le score n'est égal que si le symbole n'a aucune relation : sinon `GRAPH`
s'ajoute au seul `SYMBOL` (`:87-88`). Écarté : préférer toujours le `CHUNK`, qui ajouterait une règle de contenu.

### D2 — La règle porte sur `sourceId`, pour les genres `SYMBOL` et `CHUNK`

[Proposition] C'est le seul lien exact entre deux documents. Forme déclarée non lue : le recouvrement de lignes entre un
`FILE` et ses `CHUNK`, et entre les `CHUNK` de symboles imbriqués.

### D3 — Le filtre vit dans le contexte, pas dans le classement

[Proposition] `minos_hybrid_search` montre des signaux par document ; l'en priver changerait un second contrat.

### D4 — L'omission passe par `limitations`, sans champ nouveau

[Décision de conception] `HybridContextDto` est un record public de l'API Java
(`minos-api/src/main/java/com/minos/api/SemanticCodeIntelligenceApi.java:181`) : lui ajouter un composant casserait ses
constructeurs. `limitations` est une liste ouverte, déjà rendue partout.

## Qualification des capacités

Qualifiée sur les deux systèmes. Partielle : seuls les doublons exacts par symbole sont traités (D2).

## Risques et compromis

- [Risque] Le document gardé est le `SYMBOL` (métadonnées) quand il est mieux classé que le `CHUNK`. Quand chaque
  symbole du corpus d'intentions a une relation, 40 déclarations sur 60 sont rendues sans leur source, et les extraits
  passent de 52 à 20. L'agent garde le nom et l'emplacement ; `minos_source` donne les lignes, au prix d'un appel par déclaration.
- [Compromis] L'alternative « rang du mieux classé, contenu du `CHUNK` » rend 60 extraits sur 60 dans le même cas, avec
  moins de tokens que la règle livrée (2 395 contre 2 577), car les extraits du corpus sont courts. Sur des déclarations
  longues, un `CHUNK` peut coûter plus qu'un `SYMBOL` ; ce coût n'est pas mesuré.
- [Risque] La sonde de trois fois `maxDocuments` devient juste quand les doublons abondent → au pire deux documents
  par symbole, donc une fois et demie le budget en déclarations distinctes : suffisant.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test`,
`python scripts/quality/check-semantic-retrieval-consistency.py`, `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md` (limitation nouvelle), dossier
`recherche-semantique.md`, `docs/user/release-notes/unreleased.md`, `docs/project/governance/ROADMAP.md` (état du
changement). Tous sont à jour ; reste, à l'archivage, la ligne de chaque exigence dans la traçabilité du dossier
`recherche-semantique.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le contexte hybride ne rend qu'un document par symbole | Déclaration rendue une fois ; Budget rendu au document suivant | D1, D2, activité | 1.2, 1.3 | `HybridContextDeduplicationTest.aDeclarationIsReturnedOnceByItsBestRankedDocument`, `theSymbolDocumentIsKeptWhenTheGraphRanksItFirst`, `theBudgetOfTheDocumentLeftOutGoesToTheNextOne` |
| idem | Document de fichier conservé | D2 | 1.2, 1.3 | `HybridContextDeduplicationTest.theDocumentOfAFileIsKeptNextToTheChunkOfItsSymbol` |
| idem | Recherche hybride inchangée | D3, composants | 1.2 | `HybridContextDeduplicationTest.theHybridSearchStillReturnsBothDocuments` |
| idem | Ordre déterministe | D1 | 1.2, 1.3 | `HybridContextDeduplicationTest.theSameRequestGivesTheSameContext` |
| recherche-semantique › Une omission de doublon dans le contexte hybride est déclarée | Doublon écarté ; Aucun doublon ; Doublon au-delà du budget | D4, activité | 1.2, 1.3 | `HybridContextDeduplicationTest.theOmissionFollowsTheLimitationsOfTheRanking`, `withoutDuplicateTheContextIsTheOneOfTheRanking`, `aDuplicateBeyondTheBudgetIsNotDeclared` |

## Questions ouvertes

[Question] Faut-il rendre le `CHUNK` au rang du mieux classé quand il est classé aussi ? La règle livrée est celle que la
spécification fixe ; l'alternative change l'exigence « ne garder que le mieux classé ». Les chiffres sont en « Performance
et mesure ». Non bloquante.
