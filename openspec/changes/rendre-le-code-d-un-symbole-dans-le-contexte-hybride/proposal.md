## Why

Le contexte hybride ne rend qu'un document par symbole, le mieux classé
(`openspec/specs/recherche-semantique/spec.md`, « Le contexte hybride ne rend qu'un document par symbole »). Le signal
`GRAPH` ne s'ajoute qu'aux documents `SYMBOL`
(`minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:87-88`) : dès qu'un symbole a
une relation, ses métadonnées passent souvent devant ses lignes de source et sont seules rendues. Sur
`HybridIntentCorpus` avec une relation par fichier, 40 déclarations sur 60 sont rendues sans leur code alors qu'il est
classé, et 3 requêtes sur 13 ne rendent aucune ligne de source.

[Décision] Le propriétaire a choisi, le 2026-12-26, de rendre le code source à la place des métadonnées.

## What Changes

- Le contexte hybride rend le `CHUNK` d'un symbole quand il figure parmi les résultats lus, sinon son `SYMBOL`.
- L'élément garde la place, le score et les signaux du mieux classé des deux documents.
- La limitation d'omission est rendue aussi quand le `CHUNK` prend la place du `SYMBOL`.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : deux exigences modifiées (un document par symbole ; omission déclarée).

## Hors périmètre

- Le classement : `minos_hybrid_search` et la recherche sémantique ne changent pas.
- Lire un `CHUNK` absent des résultats classés, ou l'extraire du disque : `minos_source` le fait.
- Le recouvrement de lignes entre un `FILE` et ses `CHUNK`, ou entre les `CHUNK` de symboles imbriqués.

## Statut des informations

- [Existant vérifié] Les faits cités ci-dessus, relus au commit `9b6a36452`.
- [Décision] Le contenu rendu est le `CHUNK` (propriétaire, 2026-12-26).
- [Décision de conception] Score et signaux du mieux classé (design, D2).

## Impact

- Type : fonctionnel. Partie : « Sémantique et explorateur ». Module de production : `minos-application`.
- Surfaces : `minos_hybrid_context`, `minos ide hybrid-context`, `SemanticCodeIntelligenceApi.buildHybridContext`. Mêmes
  champs, valeurs différentes. Plugin IntelliJ : client du protocole CLI, aucun code touché. NEXUS : non concerné.
- ADR : aucun à créer ; BE-0089 (bornes du contexte) et ARCH-0016 (contrats additifs) restent respectés.
- Gates : `check-semantic-retrieval-consistency.py`, `check-capability-dossiers.py`, scope JaCoCo `semantic-hybrid-retrieval`.
- Windows et Linux : même comportement, aucun code propre à un système.
