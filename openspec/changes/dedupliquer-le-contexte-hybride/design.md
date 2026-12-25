**Profil :** complet — la sélection des documents d'une réponse publique change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Sémantique et explorateur » (`minos-application`, classe
`HybridContextBuilder`). Aucune dépendance ne change.

## État vérifié au HEAD

[Existant vérifié] au commit `d1eae9cc1` (code identique à `origin/main` `641f638a2` : aucun fichier de `minos-*`, `openspec/specs`, `scripts` ni `.claude` ne diffère). Lecture du code ; la fréquence des doublons n'a pas été mesurée.

| Fait | Preuve |
|---|---|
| Document `SYMBOL` : `sourceId` vaut l'identifiant du symbole | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:87-90` |
| Document `CHUNK` : même `sourceId`, clé stable `chunk:<clé>:<lignes>` | même fichier, `:104-111` |
| Document `FILE` : `sourceId` vaut l'identifiant du fichier | même fichier, `:113-115` |
| Le `CHUNK` est l'extrait de source à deux lignes de contexte autour de la déclaration | même fichier, `:134-139` |
| Le contexte parcourt les résultats classés et s'arrête aux budgets, sans autre filtre | `minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:34-51` |
| Il demande au classement `maxDocuments` × 3 résultats | même fichier, `:27` |
| Le classement est trié par score décroissant puis par clé stable | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:99` |
| La réponse reprend les limitations du classement | `HybridContextBuilder.java:52-54` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le budget de documents ne mesure pas des déclarations distinctes | `docs/user/mcp.md`, « bornes strictes au nombre de documents » | `HybridContextBuilder.java:34-51` | Ce changement |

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
limitations du classement. Surfaces : `minos_hybrid_context`, `minos ide hybrid-context`,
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

Un ensemble de chaînes borné par `maxDocuments` (100 au plus). Mesure demandée en tâche 1.1 : nombre de doublons parmi
les dix premiers éléments, sur le corpus de test, avant correction. Aucun seuil.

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
`SYMBOL` (`HybridSearchService.java:99`). Écarté : préférer toujours le `CHUNK`, qui ajouterait une règle de contenu.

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

- [Risque] Le document gardé est le `SYMBOL` (métadonnées) quand il est mieux classé que le `CHUNK` → l'agent a le nom
  et l'emplacement ; le changement `lire-une-source-indexee-par-le-mcp` lui donne les lignes.
- [Risque] La sonde de trois fois `maxDocuments` devient juste quand les doublons abondent → au pire deux documents
  par symbole, donc une fois et demie le budget en déclarations distinctes : suffisant.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test`,
`python scripts/quality/check-semantic-retrieval-consistency.py`, `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md` (limitation nouvelle), dossier
`recherche-semantique.md`, `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le contexte hybride ne rend qu'un document par symbole | Déclaration rendue une fois ; Budget rendu au document suivant | D1, D2, activité | 1.2, 1.3 | à écrire |
| idem | Document de fichier conservé | D2 | 1.2, 1.3 | à écrire |
| idem | Recherche hybride inchangée | D3, composants | 1.2 | à écrire |
| idem | Ordre déterministe | D1 | 1.2, 1.3 | à écrire |
| recherche-semantique › Une omission de doublon dans le contexte hybride est déclarée | Doublon écarté ; Aucun doublon ; Doublon au-delà du budget | D4, activité | 1.2, 1.3 | à écrire |

## Questions ouvertes

Aucune.
