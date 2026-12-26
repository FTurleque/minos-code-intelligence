## Contexte

Profil : complet (le contenu rendu change). Motivation : `proposal.md`. Partie touchée : « Sémantique et explorateur ».

## État vérifié au HEAD

[Existant vérifié] au commit `9b6a36452`.

| Fait | Preuve |
|---|---|
| Le contexte garde le premier document lu de chaque `sourceId` | `minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:43-51` |
| Seul un document `SYMBOL` porte le signal `GRAPH` | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:87-88` |
| Il demande au classement `maxDocuments` × 3 résultats | `HybridContextBuilder.java:34` |
| Un `CHUNK` compte 768 tokens au plus | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:35` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Un symbole relié à d'autres est rendu sans son code, pourtant classé | Décision du propriétaire du 2026-12-26 | `HybridContextBuilder.java:43-62` | Ce changement |

## Exigences couvertes

- recherche-semantique › Le contexte hybride ne rend qu'un document par symbole : D1, D2.
- recherche-semantique › Une omission de doublon dans le contexte hybride est déclarée : D3.

## Objectifs et non-objectifs

Objectif : rendre le code d'un symbole dès qu'il est classé. Non-objectif : changer le classement ou lire le disque.

## Responsabilités et frontières des composants

`HybridContextBuilder` seul. Aucune dépendance entre modules ne change (ARCH-0068).

## Modèle de domaine et invariants

Aucun record modifié. Invariants : un `sourceId` de `SYMBOL` ou `CHUNK` apparaît au plus une fois dans `items` ;
`rankingScore` décroît le long de `items`.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

Aucun champ nouveau. Un élément `CHUNK` peut porter un signal `GRAPH`, qui vient du `SYMBOL` du même symbole.

## Persistance et intégrité

Non applicable : rien n'est écrit, l'index sémantique ne change pas.

## Sécurité

Le contenu rendu vient de documents déjà classés et déjà rendus par `minos_hybrid_search` : aucune donnée nouvelle.

## Performance et mesure

Une table bornée par les résultats lus (300 au plus). Relevé de `HybridContextSelectionTest`, bornes par défaut
(10 documents, 4 000 tokens, 800 par document) ; « sans code » compte les déclarations rendues par leur `SYMBOL` alors que
leur `CHUNK` est parmi les résultats lus.

| Corpus | Règle | Éléments | Déclarations | `CHUNK` | `usedTokens` | Sans code |
|---|---|---|---|---|---|---|
| `HybridIntentCorpus`, sans relation, 13 requêtes | mieux classé | 80 | 60 | 60 | 2 395 | 0 |
| | **ce changement** | 80 | 60 | 60 | 2 395 | 0 |
| idem, une relation par fichier | mieux classé | 80 | 60 | 20 | 2 577 | 40 |
| | **ce changement** | 80 | 60 | **60** | 2 395 | **0** |
| `HybridRankingCorpus`, 38 requêtes | mieux classé | 310 | 310 | 60 | 13 132 | 2 |
| | **ce changement** | 310 | 310 | 62 | 13 283 | 0 |
| Index SCIP TypeScript du golden `mcp-all-tools`, requête « greeting » | mieux classé | 10 | 10 | 1 | 306 | 9 |
| | **ce changement** | 10 | 10 | **10** | 382 | **0** |

Non mesuré : un projet réel de taille courante. Les extraits de ces corpus font quelques lignes ; avec des extraits longs, 4 000 tokens
peuvent être atteints avant dix symboles.

## Compatibilité, migration et retour arrière

Le contenu de `items` change, sa forme non. Retour arrière : rendre `hit.document()` tel quel.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Non redessinée : la vue « D'où viennent deux documents pour un même symbole » du dossier montre déjà les composants ; seul le libellé de `HybridContextBuilder` change | Sémantique et explorateur | recherche-semantique › Le contexte hybride ne rend qu'un document par symbole | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un seul appel interne, sans refus ; la vue d'activité montre toute la logique | | | |
| Activité ou décision | flowchart (activité) | Comment un résultat classé est-il gardé, remplacé, écarté ou coupé ? | Sémantique et explorateur | les deux exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun record modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format persisté | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance modifiée | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil nouveau | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Comment un résultat classé est-il gardé, remplacé, écarté ou coupé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux exigences du delta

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

Quand le résultat est le `SYMBOL` et que le `CHUNK` prend sa place, le `SYMBOL` est écarté : l'omission est notée.

## Décisions

### D1 — Rendre le `CHUNK` s'il est parmi les résultats lus

[Décision] Choix du propriétaire du 2026-12-26. Le `CHUNK` est cherché parmi tous les résultats lus, y compris au-delà du
point où les budgets arrêtent le parcours : sinon la même déclaration aurait son code ou non selon `maxDocuments`.

### D2 — Garder la place, le score et les signaux du mieux classé

[Décision de conception] Le score explique la place de l'élément. Écarté : le score propre du `CHUNK`, qui ferait
apparaître des scores non décroissants sans dire pourquoi.

### D3 — Un remplacement est une omission

[Décision de conception] Le `SYMBOL` remplacé est un document classé que la réponse ne rend pas : la même limitation le
déclare. Écarté : une seconde limitation, qui n'apprend rien de plus à l'appelant.

## Qualification des capacités

Qualifiée sur les deux systèmes. Partielle : un `CHUNK` absent des résultats lus n'est pas rendu.

## Risques et compromis

- [Compromis] Les métadonnées (`kind`, nom qualifié, signature, module) du symbole ne sont plus dans le contenu quand le
  code est rendu ; `minos_hybrid_search` et `minos_symbol_context` les donnent.
- [Risque] Des extraits longs consomment le budget de tokens plus vite → `truncated` le dit, et `maxTokensPerDocument`
  borne chaque extrait.

## Vérification

`./mvnw -B -ntp verify`, `python scripts/quality/check-semantic-retrieval-consistency.py`,
`python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md`, `docs/user/release-notes/unreleased.md`,
`docs/project/governance/ROADMAP.md`, dossier `docs/architecture/diagrams/capacites/recherche-semantique.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le contexte hybride ne rend qu'un document par symbole | Déclaration rendue une fois ; Lignes de source au rang des métadonnées | D1, D2, activité | 1.1, 1.2 | `HybridContextDeduplicationTest.aDeclarationIsReturnedOnceByItsSourceLines`, `theSourceLinesTakeTheRankOfTheSymbolDocument` |
| idem | Lignes de source classées au-delà du budget ; Lignes de source non classées | D1 | 1.1, 1.2 | `HybridContextDeduplicationTest.theSourceLinesRankedBeyondTheBudgetAreStillReturned`, `theSymbolDocumentIsReturnedWhenItsSourceLinesAreNotRanked` |
| idem | Budget rendu au document suivant ; Document de fichier conservé ; Recherche hybride inchangée ; Ordre déterministe | activité | 1.2 | `HybridContextDeduplicationTest.theBudgetOfTheDocumentLeftOutGoesToTheNextOne`, `theDocumentOfAFileIsKeptNextToTheChunkOfItsSymbol`, `theHybridSearchStillReturnsBothDocuments`, `theSameRequestGivesTheSameContext` |
| recherche-semantique › Une omission de doublon dans le contexte hybride est déclarée | Doublon écarté ; Métadonnées remplacées au dernier rang du budget ; Aucun doublon ; Doublon au-delà du budget | D3, activité | 1.1, 1.2 | `HybridContextDeduplicationTest.theOmissionFollowsTheLimitationsOfTheRanking`, `theSourceLinesRankedBeyondTheBudgetAreStillReturned`, `withoutDuplicateTheContextIsTheOneOfTheRanking`, `aDuplicateBeyondTheBudgetIsNotDeclared` |

## Questions ouvertes

Aucune.
