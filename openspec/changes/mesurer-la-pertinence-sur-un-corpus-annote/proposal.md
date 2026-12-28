## Why

Aucune mesure versionnée ne dit si la recherche hybride trouve la bonne réponse. Les outils actuels mesurent autre chose :
`HybridIntentCorpus` porte 13 requêtes de test, `HybridRankingCorpus` prouve une équivalence de classement,
`fixtures/m23/semantic-quality-v1.json` a 12 documents, et `HybridSearchBenchmark` ne mesure que des durées et des poids.

Trois évolutions de la feuille de route en dépendent : mieux classer les résultats, rendre un contexte plus compact, et
reprendre l'étape 9 (`lire-l-etendue-d-une-declaration`), arrêtée le 27 décembre 2026 par une mesure faite sur deux jeux
fabriqués à partir des noms de types et des commentaires, sans question en langage naturel.

## What Changes

- Un corpus de 80 à 100 requêtes annotées, versionné sous `benchmarks/retrieval/`, sur un sous-ensemble de MINOS et les fixtures TypeScript du dépôt. Chaque annotation est relue par le propriétaire avant le gel.
- Deux partitions gelées par empreinte : « développement » pour régler, « réservée » pour décider.
- Un banc hors de `mvn verify`, qui rend par catégorie le rappel à 10, le rang réciproque et le nDCG à 10, et nomme le fournisseur de vecteurs, le modèle et les dimensions.
- Un comparateur de deux rapports, qui rend un verdict « aucune catégorie dégradée ».
- Un gate Python qui valide le corpus et son empreinte, avec auto-test, câblé dans le job `invariants`.
- Une première référence de l'état actuel, versionnée.

Aucun comportement livré à l'utilisateur ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : cinq exigences ajoutées (corpus gelé, mesure par catégorie, identité d'une mesure, mesure non exécutée, comparaison sans catégorie dégradée).

## Hors périmètre

- Tout changement du classement : `classer-les-resultats-hybrides-par-rang`.
- La vue compacte et son seuil : `compacter-le-contexte-hybride`.
- La reprise de `lire-l-etendue-d-une-declaration`, qui réutilisera ce banc.
- Les 240 requêtes sur quatre dépôts de l'étude d'octobre 2026, une comparaison avec d'autres outils et une mesure de tâches d'agent.
- Une mesure sous PostgreSQL : le classement y est calculé par le même service, sur des vecteurs lus d'un autre magasin.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le banc hybride ne mesure que durées et poids | [Existant vérifié] | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridSearchBenchmark.java:33-49` |
| Le calcul de rappel, rang réciproque et nDCG existe, en pertinence binaire | [Existant vérifié] | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/SemanticSearchEvaluator.java` |
| 80 à 100 requêtes, MINOS et fixtures, annotations relues par le propriétaire | [Décision] | propriétaire, 28 décembre 2026 |
| Aucune catégorie dégradée face à l'état actuel, sur requêtes réservées | [Décision] | propriétaire, 28 décembre 2026 |
| Vecteurs de référence : `local-hash` à 384 dimensions et un modèle appris local | [Proposition] | retenue par le coordinateur, réversible ; pas une décision du propriétaire |
| Un index à 768 dimensions tient au plus 32 768 documents | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/semantic/SemanticIndexBudget.java:15-19` (192 Mio de vecteurs, 8 octets par composante) |

## Impact

- **Modules du reactor** : `minos-bootstrap`, sources de test seulement.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun à écrire. BE-0089, points 4 (promotion sur mesure) et 5 (`local-hash` n'est pas un modèle appris), est appliqué.
- **Gates à rejouer** : `check-ci-wiring.py`, `check-comment-language.py`, `check-semantic-retrieval-consistency.py` ; gate nouveau `check-retrieval-corpus.py`.
- **Plateformes** : Windows et Linux — même banc Java et même script Python. L'index SCIP de la partie MINOS se produit sous Linux ou WSL, ou par le runner Windows décrit dans `benchmarks/scalability/README.md`.
- **Documentation durable et diagrammes** : `benchmarks/retrieval/README.md`, `docs/developer/semantic-hybrid-intelligence.md`, `docs/developer/quality-gates.md`, dossier `recherche-semantique.md`.
- **Ordre** : à livrer avant `classer-les-resultats-hybrides-par-rang`, `compacter-le-contexte-hybride` et la reprise de `lire-l-etendue-d-une-declaration`.

## Questions ouvertes

Aucune bloquante. La relecture des annotations par le propriétaire est une tâche manuelle (2.4).
