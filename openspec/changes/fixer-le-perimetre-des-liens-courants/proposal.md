# Proposal

## Why

L'auto-test de `check-archived-change-links.py` ne fixe pas quels documents courants sont lus. Exclure
`docs/architecture/`, `docs/user/` ou tout `docs/project/` le laisse vert (**AUD-TST-25**).

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- L'auto-test refuse un lien cassé dans chaque zone courante, et l'accepte dans le suivi d'un audit daté.

La règle du gate ne change pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : un scénario ajouté à « Les liens et ancres des documents courants mènent à leur cible »

## Hors périmètre

- Étendre le contrôle à `README.md`, `AGENTS.md`, `openspec/specs/` ou aux audits.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'auto-test n'écrit de cas courants que dans `docs/developer/` et `.claude/rules/` | [Existant vérifié] | `scripts/docs/test_check_archived_change_links.py`, constat AUD-TST-25 |
| Deux mutants de `HISTORY` survivent | [Existant vérifié] | vérification du 2026-12-23 au soir, `findings.json` AUD-TST-25 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-archived-change-links.py` et son auto-test
- **Plateformes** : Windows et Linux, auto-test Python
- **Documentation durable et diagrammes** : dossier `controles-de-fusion`, preuve de l'exigence

## Questions ouvertes

Aucune.
