## Why

Le contexte hybride peut rendre deux fois la même déclaration et dépenser ainsi son budget. Pour chaque symbole situé
dans un fichier, la fabrique de documents produit un document `SYMBOL` et un document `CHUNK` qui portent le même
`sourceId` (`minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:87-90`,
`:104-111`). Les deux contiennent le nom du symbole et répondent donc aux mêmes termes. `HybridContextBuilder` prend
les résultats dans l'ordre du classement sans regarder ce qu'ils décrivent
(`minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:34-51`) : sur un budget de
dix documents, une déclaration peut en occuper deux, et la réponse en couvrir cinq au lieu de dix.

`minos_hybrid_context` est l'outil prévu pour fournir un contexte borné à un agent
(`docs/user/mcp.md`, « contexte tiré des documents classés par la recherche hybride, borné par documents et tokens ») : chaque doublon est du budget perdu.

## What Changes

- Le contexte hybride ne garde, par symbole, que le mieux classé des documents `SYMBOL` et `CHUNK` ; le budget de
  documents et de tokens ne compte que les documents gardés.
- Quand un document est écarté pour cette raison, la réponse porte la limitation
  `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`.
- `minos_hybrid_search` et la recherche sémantique ne changent pas : ils rendent toujours chaque document classé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : deux exigences ajoutées (un document par symbole dans le contexte ; omission déclarée).

## Hors périmètre

- Le recouvrement entre un document `FILE` et les `CHUNK` de son fichier : contenus différents (liste de signatures
  d'un côté, lignes de source de l'autre), à mesurer avant de proposer.
- La fusion de plages voisines d'un même fichier et la diversification (tâche U3-01 de l'étude d'octobre 2026).
- Le comptage de l'enveloppe JSON dans le budget (`HybridContextBuilder.java:17` : surcoût fixe de 32 tokens).
- Supprimer l'un des deux genres de documents de l'index : changerait `DOCUMENT_VERSION` et tous les index.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Un symbole situé produit un document `SYMBOL` et un `CHUNK` de même `sourceId` | [Existant vérifié] | `SemanticDocumentFactory.java:87-90`, `:104-111` |
| Les deux contenus portent le nom du symbole | [Existant vérifié] | même fichier, `symbolText`, `:194-202` ; l'extrait de source contient la ligne de déclaration (`:134-139`) |
| Le contexte ne déduplique pas | [Existant vérifié] | `HybridContextBuilder.java:34-51` |
| À score égal, la clé stable départage : `chunk:` précède `symbol:` | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:264-265` |
| Un document `SYMBOL` porte le signal `GRAPH`, un `CHUNK` jamais | [Existant vérifié] | même fichier, `:87-88` |
| Le contexte sonde trois fois le nombre de documents demandés | [Existant vérifié] | `HybridContextBuilder.java:27` |
| `limitations` est une liste de chaînes déjà rendue par toutes les surfaces | [Existant vérifié] | `HybridContextBuilder.java:84-86`, `minos-application/src/main/java/com/minos/output/SemanticAnalysisResultRenderer.java` |
| Fréquence réelle des doublons dans une réponse | Mesurée sur les corpus de test ; [Question] sur un projet réel | `design.md`, « Performance et mesure » |

## Impact

- **Modules du reactor** : `minos-application` (package `semantic`) ; `minos-bootstrap` et `minos-app` pour leurs tests.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun champ nouveau. La liste `items` du contexte
  hybride peut changer (moins de doublons, plus de déclarations) et `limitations` peut gagner une valeur, sur MCP,
  `minos ide hybrid-context`, l'API Java et le plugin. NEXUS : non concerné.
- **ADR** : aucun.
- **Gates à rejouer** : scope JaCoCo qui nomme `HybridContextBuilder` (`scripts/quality/check-jacoco.py:163`),
  `scripts/quality/check-semantic-retrieval-consistency.py`.
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : `docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md`,
  dossier `docs/architecture/diagrams/capacites/recherche-semantique.md`, `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

Aucune question bloquante.
