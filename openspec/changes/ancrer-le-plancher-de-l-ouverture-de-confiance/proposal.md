# Proposal

## Why

**AUD-TST-19** (vérification du 13/12 (`docs/project/audits/2026-11-15/ETAT-2026-12-13.md`), audit du 15 novembre 2026, sprint 16) : le plancher de couverture de `TrustedRepositoryOpening`, qui contrôle le propriétaire d'un dépôt analysé et neutralise ses filtres (AUD-SEC-01, ADR SEC-0083), n'est rattaché à aucune liste de contrôle. Le retirer ou l'abaisser à 0,10 dans `scripts/quality/check-jacoco.py` laisse le gate et son auto-test verts : la preuve disparaîtrait en silence.

## What Changes

- `TrustedRepositoryOpening` entre dans `TRUST_BOUNDARY_MINIMUMS` : plancher de classe d'au moins 0,80 en lignes et 0,65 en branches.
- Les minimums de cette table sont déclarés par compteur (lignes, branches) ; ceux des quatre classes existantes ne changent pas.
- L'auto-test prouve le refus d'un plancher retiré, d'une classe retirée de son scope et d'un plancher abaissé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur le plancher de l'ouverture de confiance.

## Hors périmètre

- Un plancher propre pour `RemoteCloneBudget` (réserve d'AUD-SEC-11) : la classe reste jugée par son scope.
- Des minimums de lignes pour les quatre classes de la frontière des providers : leur exigence ne porte que sur les branches.
- Les minimums des quatre classes de la frontière des providers, que l'auto-test ne protège pas tous d'un abaissement dans la table elle-même : état antérieur, hors du constat.
- Toute modification de `TrustedRepositoryOpening` ou de ses tests.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Plancher 0,86 en lignes et 0,68 en branches, mesure 73/80 et 19/26 | [Existant vérifié] | `scripts/quality/check-jacoco.py:232-234` au commit `062da0d9` |
| Ni `ZONE_SCOPES` ni `TRUST_BOUNDARY_MINIMUMS` ne nomment la classe | [Existant vérifié] | `scripts/quality/check-jacoco.py:409-425`, `:448-453` |
| La mesure elle-même n'est pas rejouée par ce changement | [Existant vérifié] | aucun build Maven : seul le gate change |

## Impact

- **Modules du reactor** et **surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun.
- **ADR** : aucun.
- **Gates à rejouer** : `check-jacoco.py --self-test`, scope `m25-remote-distributed-indexing` (CI), `run_gates.py`.
- **Plateformes** : le plancher est un seul nombre par compteur, jugé sous Windows et Linux.
- **Documentation durable** : `docs/developer/quality-gates.md`, dossier `controles-de-fusion.md`.

## Questions ouvertes

Aucune.
