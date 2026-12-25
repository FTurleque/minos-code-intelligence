## Why

Le signal lexical de la recherche hybride ne reconnaît pas les mots d'un identifiant composé. Le texte d'un document est
mis en minuscules et découpé sur tout caractère qui n'est ni une lettre, ni un chiffre, ni `_`
(`minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:251-271`) : `GreetingService`
devient le seul terme `greetingservice`, et `greeting_service` reste un seul terme. Un terme de requête n'est compté que
s'il est présent entre deux espaces (`:272-284`). La requête « greeting service » ne trouve donc ni l'un ni l'autre.

`minos_hybrid_search` et `minos_hybrid_context` sont les outils décrits pour une recherche « par intention »
(`docs/user/mcp.md`, exemple « où la politique d'authentification est-elle appliquée ? ») : une question en mots
courants n'y atteint presque jamais un nom de code, qui est le plus souvent composé. Sans index sémantique, ce signal
pèse 70 % du score (`HybridSearchService.java:95`).

## What Changes

- Le signal lexical segmente les identifiants composés du contenu et de la requête : `_`, passage d'une minuscule ou d'un
  chiffre à une majuscule, fin d'une suite de majuscules. L'identifiant entier reste un terme.
- Un document sans identifiant composé, interrogé par une requête qui n'en contient pas, garde exactement son signal.
- Aucun format persisté ne change : le texte normalisé est calculé en mémoire à la construction du corpus.
- Le classement des recherches hybrides change pour les requêtes et documents à identifiants composés : c'est l'effet
  recherché, mesuré avant et après sur le corpus de classement des tests.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : deux exigences ajoutées (mots d'un identifiant composé reconnus ; signal inchangé hors
  identifiants composés).

## Hors périmètre

- La pondération des termes rares (BM25), la fusion par rang et les profils de classement : pistes de l'étude
  d'octobre 2026, dont l'ADR proposé 0049 a été archivé sans suite le 2026-10-23
  (`docs/project/history/adr/0049-retrieval-hybride-explicable.md`). À rouvrir par une proposition propre, avec son banc.
- Le parcours linéaire du corpus à chaque requête (`HybridSearchService.java:82`) : coût, pas exactitude ; à mesurer
  avant toute proposition.
- La recherche de symboles (`minos_find_symbols`), qui compare déjà par sous-chaîne
  (`minos-engine/src/main/java/com/minos/store/InMemoryCodeKnowledgeStore.java:417-435`).
- La recherche vectorielle et le contenu des documents sémantiques : inchangés, donc aucun index à reconstruire.
- La racinisation et les synonymes : `greet` ne trouve pas `GreetingService`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `_` est un caractère de terme et la casse est perdue avant tout découpage | [Existant vérifié] | `HybridSearchService.java:251-271` |
| Un terme n'est compté que délimité par des espaces | [Existant vérifié] | même fichier, `:272-284`, `:315-322` |
| Le texte normalisé est calculé une fois par corpus, en mémoire | [Existant vérifié] | même fichier, `:161-164` |
| Le poids du cache compte déjà le texte normalisé | [Existant vérifié] | même fichier, `estimateCorpusWeight`, `:201-218` |
| Un test fige le classement à l'octet près sur un corpus | [Existant vérifié] | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridRankingCorpus.java:129-151`, `HybridRankingEquivalenceTest.java` |
| Aucun ADR accepté ne fixe la formule lexicale | [Existant vérifié] | `docs/architecture/adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md:74` (point 15 : nature des signaux seulement) |
| Segmentation appliquée par défaut, sans profil | [Proposition] | design, D1 — décision du propriétaire attendue |
| Gain de rappel sur des questions en mots courants | [Question] | non mesuré ; tâche 1.1 |

## Impact

- **Modules du reactor** : `minos-application` (package `semantic`) ; `minos-bootstrap` et `minos-app` pour leurs tests
  et goldens.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune option, aucun champ nouveau. Les scores et
  l'ordre rendus par la recherche et le contexte hybrides changent sur les quatre surfaces qui les exposent (MCP,
  `minos ide hybrid-search`, API Java, plugin par le protocole IDE). NEXUS : les signaux sémantiques exportés ne passent
  pas par ce calcul, à confirmer en tâche 2.3.
- **ADR** : aucun nouveau ; la règle est une dérivation lexicale au sens du point 15 de BE-0089. À consigner dans le
  dossier de capacité.
- **Gates à rejouer** : `scripts/remediation/check-mnd.py` et `scripts/remediation/check-mne.py` (littéraux exigés dans
  `HybridSearchService.java`), `scripts/quality/check-semantic-retrieval-consistency.py`, scope JaCoCo qui nomme
  `HybridSearchService` (`scripts/quality/check-jacoco.py:162`).
- **Plateformes** : Windows et Linux — calcul pur, identique ; `Locale.ROOT` conservé.
- **Documentation durable et diagrammes** : `docs/developer/semantic-hybrid-intelligence.md`, `docs/user/mcp.md`,
  dossier `docs/architecture/diagrams/capacites/recherche-semantique.md`, `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

- À trancher par le propriétaire avant l'application (D1) : segmentation par défaut, ou derrière un réglage. La
  recommandation est « par défaut » : il n'existe aucun mécanisme de profil, et le défaut actuel rend l'outil muet sur
  les questions en mots courants.
