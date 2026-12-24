# Proposal

## Why

Les tableaux `docs/project/sprints/<sprint>/SUIVI.md` disent « Intégré localement » et « CI et fusion non vérifiées »
après la fusion, sans que rien n'explique qu'ils figent l'intégration locale ni quel outil les génère (**AUD-QUA-31**).

## What Changes

Changement documentaire, partie « Qualité et gouvernance ».

- Une page `docs/project/sprints/README.md` nomme le générateur, dit ce que vaut un tableau et renvoie au suivi qui fait foi.
- `docs/project/README.md` et `.claude/rules/documentation.md` y renvoient.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur le sens des tableaux de sprint

## Hors périmètre

- Le contenu des tableaux générés, dont le texte appartient au plugin FURY, hors de ce dépôt.
- Un gate qui lirait les manifestes : une branche de sprint ne porte que ses propres changements, il y échouerait.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les deux tableaux disent « CI et fusion non vérifiées » | [Existant vérifié] | `docs/project/sprints/SPR-19/SUIVI.md:4`, `docs/project/sprints/SPR-20/SUIVI.md:4` |
| Leur générateur est le plugin FURY du poste | [Existant vérifié] | marqueur `FURY AUDIT-S19-S20`, première ligne de chaque tableau |
| Garder les tableaux versionnés et les expliquer | [Décision] | propriétaire, 2026-12-24 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-archived-change-links.py`, `check-current-docs.py`
- **Plateformes** : sans objet, documentation seulement
- **Documentation durable et diagrammes** : `docs/project/sprints/README.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune.
