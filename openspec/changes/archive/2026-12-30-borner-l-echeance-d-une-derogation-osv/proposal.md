# Proposal

## Why

Une dérogation OSV n'a aucune durée maximale : une échéance écrite loin dans le futur passe la forme à chaque pull request
et la veille ne la signale pas. Le propriétaire a fixé la durée à 180 jours le 2026-12-30.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- La veille (`check-osv-waivers.py --watch`) échoue aussi quand une échéance est à plus de 180 jours.
- Les pull requests ne sont pas bloquées : sans `--watch`, aucune date n'est jugée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : « La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile »

## Hors périmètre

- Refuser en pull request une échéance lointaine.
- Les dérogations de la veille du catalogue (`scripts/quality/embedded-tools-advisory-waivers.json`).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Durée maximale de 180 jours, alerte de la veille sans blocage des PR | [Décision] | propriétaire, 2026-12-30 |
| Les deux dérogations en vigueur échoient à moins de 180 jours | [Existant vérifié] | `minos-intellij/osv-scanner.toml`, 2027-04-15 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-osv-waivers.py`, `test_check_osv_waivers.py`, `check-capability-dossiers.py`
- **Plateformes** : Windows et Linux, sans différence
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `audit-qualite-code`

## Questions ouvertes

Aucune.
