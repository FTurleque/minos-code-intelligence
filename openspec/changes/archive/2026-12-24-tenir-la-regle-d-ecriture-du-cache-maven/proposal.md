# Proposal

## Why

Une entrée du cache Maven est immuable : le premier job qui l'écrit en fixe le contenu. La règle « seul `Verify` écrit,
sur `main` » n'est tenue par aucun gate, et `docs/developer/supply-chain.md` tait l'exception de `release-windows.yml`
(**AUD-DEP-22**).

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- `check-workflow-pins.py` refuse un job qui écrirait le cache Maven hors de `Verify` sur `main` et de l'exception nommée.
- Il refuse `actions/cache` et `actions/cache/save` dans un workflow lancé par une pull request ; `actions/cache/restore` reste permis.
- `supply-chain.md` écrit l'exception et sa raison.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur l'écriture du cache Maven

## Hors périmètre

- Toute modification d'un workflow : l'état actuel respecte la règle.
- Le cache Gradle (`cache-provider: basic`).
- La justesse de l'étape de repli (`path`, préfixe de clé).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `Verify` écrit seulement sur `main` | [Existant vérifié] | `.github/workflows/pr-ci.yml:480` |
| `release-windows.yml` écrit sans restriction | [Existant vérifié] | `.github/workflows/release-windows.yml:130-134` |
| Aucun gate ne lit ces clés | [Existant vérifié] | recherche de `cache-read-only` dans `scripts/`, constat AUD-DEP-22 |
| Garder l'exception plutôt que modifier la release | [Décision] | action du constat, propriétaire 2026-12-24 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-workflow-pins.py` et son auto-test, `check-ci-wiring.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune.
