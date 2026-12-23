## Why

La montée de `sonarqube-scan-action` en v9.0.0 a laissé `docs/developer/supply-chain.md` décrire la v8.5.1, son commit
et ses garanties (**AUD-DEP-20**). L'action reçoit `SONAR_TOKEN` : sa relecture écrite doit porter sur la version
exécutée.

## What Changes

- `supply-chain.md` décrit la v9.0.0 : commit, avis de sécurité, version du scanner, signature.
- `check-workflow-pins.py` refuse un écart entre le commit et la version de l'action du workflow et ceux de la page.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : nouvelle exigence, la relecture écrite porte sur l'action qui reçoit le jeton d'analyse.

## Hors périmètre

- La version de l'action elle-même et le workflow `pr-ci.yml`.
- Les autres actions épinglées, qui ne reçoivent pas ce jeton.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le workflow épingle `df8fcbf68e4d0aa897a60b23717c13dec6bfe079`, commit de la v9.0.0 | [Existant vérifié] | `.github/workflows/pr-ci.yml` ; API GitHub lue le 2026-12-23 |
| Les deux avis publiés touchent des versions antérieures à 6.0.0 | [Existant vérifié] | avis `GHSA-5xq9-5g24-4g6f` et `GHSA-f79p-9c5r-xg88`, même date |
| Scanner 8.5.0.16571 par défaut et `skipSignatureVerification` à `false` | [Existant vérifié] | `action.yml` de la v9.0.0, même date |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-workflow-pins.py`, `test_check_workflow_pins.py`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune question bloquante.
