# Proposal

## Why

La règle qui interdit un secret dans l'`env:` d'un job ou d'un workflow juge le nom de la variable, pas le secret :
`DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une ligne que le gate ne lit pas hérite du nom autorisé de la
ligne précédente (**AUD-SEC-23**).

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- `check-workflow-pins.py` n'accepte à ces niveaux que `secrets.DOCKERHUB_USERNAME`, sous la variable du même nom.
- Une ligne d'un tel `env:` qui n'est pas une entrée lisible est refusée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur la référence de secret d'un `env:` de job ou de workflow

## Hors périmètre

- Toute modification d'un workflow : les cinq usages actuels sont conformes.
- L'`env:` d'une étape, régi par l'exigence « Un secret n'accompagne pas la compilation du code d'une pull request ».

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le gate compare le nom de l'entrée à la liste autorisée | [Existant vérifié] | `scripts/quality/check-workflow-pins.py:632` |
| Une ligne non lue garde le nom de l'entrée précédente | [Existant vérifié] | `scripts/quality/check-workflow-pins.py:575-579` |
| Refuser une forme illisible plutôt que la deviner | [Décision] | action du constat AUD-SEC-23 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-workflow-pins.py` et son auto-test, `check-ci-wiring.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune.
