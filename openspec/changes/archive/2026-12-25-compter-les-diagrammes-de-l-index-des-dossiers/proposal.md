# Proposal

## Why

L'index des dossiers de capacité annonce 10 diagrammes pour `controles-de-fusion` et 11 pour `persistance-snapshots`, qui
en portent 16 et 12, et aucun gate ne lit cette colonne (**AUD-QUA-35**). Au commit `fab1f6661`,
BE-0089 dit qu'aucun workflow n'exécute son
gate, alors que le job `invariants` le joue à chaque pull request (**AUD-QUA-34**).

## What Changes

Changement d'outillage et de documentation, partie « Qualité et gouvernance ».

- `check-capability-dossiers.py` compare la colonne « Diagrammes » de l'index au nombre de blocs Mermaid de chaque dossier.
- Les deux nombres périmés sont corrigés.
- BE-0089 dit où son gate s'exécute. Sa décision ne change pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur le décompte de l'index des dossiers

## Hors périmètre

- La colonne « Vues dessinées » de l'index.
- Toute autre phrase de BE-0089, et BE-0031, qui est archivé.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'index annonce 10 et 11 diagrammes | [Existant vérifié] | `docs/architecture/diagrams/capacites/README.md:23`, `:33` |
| Le gate sémantique s'exécute en CI par son auto-test | [Existant vérifié] | `.github/workflows/pr-ci.yml:368` |
| Compter par le gate plutôt que retirer la colonne | [Décision] | action du constat AUD-QUA-35 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : BE-0089, correction factuelle de « Compliance and Enforcement », sans changement de décision
- **Gates à rejouer** : `check-capability-dossiers.py` et son auto-test, `check-semantic-retrieval-consistency.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : index et dossier `controles-de-fusion`, `docs/developer/openspec-detailed-uml.md`, `docs/developer/quality-gates.md`

## Questions ouvertes

Aucune.
