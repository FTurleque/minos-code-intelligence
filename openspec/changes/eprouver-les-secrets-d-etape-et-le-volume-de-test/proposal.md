# Proposal

## Why

Quatre mutations du code livré en décembre passent leurs auto-tests (**AUD-TST-31**, points 3 et 4) : trois dans la lecture
des secrets d'une étape de workflow, une dans le nettoyage de la base PostgreSQL de test. Le code en place est correct ; une
régression de l'une de ces règles passerait la CI sans être vue.

Aucune dépendance envers un autre changement. Les points 1 et 2 du même constat sont traités par
`borner-l-accord-d-une-campagne-fury`.

## What Changes

Changement de tests, parties « Qualité et gouvernance » et « Persistance et secrets ». Aucun gate ni script ne change.

- L'auto-test de `check-workflow-pins.py` couvre une valeur à étiquette YAML, une valeur précédée d'un commentaire et une
  expression non fermée.
- L'auto-test du serveur PostgreSQL de test vérifie que le conteneur précédent est supprimé avec son volume avant le démarrage.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : un scénario ajouté à « Toute référence au contexte secrets compte comme un secret reçu par l'étape »
- `persistance-snapshots` : une phrase et un scénario ajoutés à « Le script local démarre le conteneur de test épinglé »

## Hors périmètre

- Les mutants des hooks FURY (points 1 et 2 du constat) : `borner-l-accord-d-une-campagne-fury`.
- Toute modification de `check-workflow-pins.py`, de `start-test-postgres.sh` ou de `start-test-postgres.ps1`.
- Un outil de mutation pour les scripts Python : les mutations restent jouées à la main, sur copie.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les trois mutants de la lecture d'une valeur survivent | [Existant vérifié] | rejoués sur une copie de `010973bbd`, `scripts/quality/check-workflow-pins.py:712-720` |
| Le mutant du volume survit, celui de `--stop` est tué | [Existant vérifié] | rejoués sur la même copie, `scripts/dev/start-test-postgres.sh:101` et `:75` |
| Le volume précédent est supprimé avant un démarrage | [Existant vérifié] | `scripts/dev/start-test-postgres.sh:101`, `scripts/dev/start-test-postgres.ps1:89` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_check_workflow_pins.py`, `scripts/dev/test_start_test_postgres.py`, `check-capability-dossiers.py`
- **Plateformes** : Windows et Linux ; la variante PowerShell est jouée par chaque PowerShell présent, sautée s'il n'y en a pas
- **Documentation durable et diagrammes** : dossiers `controles-de-fusion` et `persistance-snapshots`, lignes de traçabilité

## Questions ouvertes

Aucune.
