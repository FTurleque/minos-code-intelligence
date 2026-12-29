## Why

Réserve d'AUD-TST-06, reprise par l'audit du 27 décembre 2026. `HybridCorpusWeightTest` mesure le tas après quatre
collectes séparées par une pause fixe de 150 ms. `docs/developer/testing.md` l'interdit : une mesure répète collecte et
lecture jusqu'à deux lectures égales, et échoue sinon. La pause ne prouve rien (une lecture prise trop tôt passe pour le tas
retenu) et coûte 10,8 secondes par exécution. La segmentation des identifiants vient d'y ajouter deux corpus.

La même pause existe dans quatre outils de mesure, dont les chiffres fondent des décisions de budget mémoire.

## What Changes

Type : tests et outils de mesure.

- Une seule aide de mesure du tas, dans les aides de test partagées, extraite de `QueryViewWeightTest`.
- `HybridCorpusWeightTest`, `QueryViewWeightTest` et cinq outils de mesure l'utilisent.
- Une mesure dont le tas ne se stabilise pas échoue, au lieu de rendre une valeur arbitraire.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : exigence ajoutée « La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe ».

## Hors périmètre

- Le calcul du poids du corpus hybride et ses poids de référence.
- `SemanticExplorerBenchmark`, `SemanticProjectionMeasurementTest` et `HybridSearchBenchmark`, qui collectent sans pause fixe avant de mesurer autre chose.
- Les scripts figés de `scripts/history/` et `scripts/m15/`.
- Un gate qui chercherait les pauses entre deux collectes.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Neuf corpus, deux mesures chacun, quatre pauses de 150 ms par mesure | [Existant vérifié] | `HybridCorpusWeightTest.java:58-66`, `:77-80`, `:127-133` |
| Le test dure 35,3 s sous Windows et 15,2 s sous Linux | [Existant vérifié] | run 52177955916 de `pr-ci.yml`, 27 décembre 2026 |
| Deux lectures égales s'obtiennent dans `minos-storage` | [Existant vérifié] | `QueryViewWeightTest` vert dans le même run, sur les deux systèmes |
| Elles s'obtiennent aussi avec une application ouverte, dans `minos-bootstrap` | [Existant vérifié] | relevés des tâches 1.1 et 1.3, `design.md` : 17 tours au plus |

## Impact

- **Modules du reactor** : `minos-engine`, `minos-storage`, `minos-bootstrap`, `minos-provider-scip` (sources de test seulement).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun. DATA-0085 cite `QueryViewWeightTest` et deux outils de mesure par leur nom, qui ne change pas.
- **Gates à rejouer** : `scripts/architecture/check-module-boundaries.py`, `scripts/quality/check-comment-language.py`, `scripts/docs/check-capability-dossiers.py`, `scripts/docs/check-current-docs.py`.
- **Plateformes** : Windows et Linux, sans différence attendue.
- **Documentation durable et diagrammes** : `docs/developer/testing.md`, dossiers `recherche-semantique.md` et `persistance-snapshots.md`.
- **Ordre** : indépendant. `lire-l-etendue-d-une-declaration`, suspendu, mesurera le même corpus à sa reprise : ce changement doit passer avant.

## Questions ouvertes

Aucune bloquante.
