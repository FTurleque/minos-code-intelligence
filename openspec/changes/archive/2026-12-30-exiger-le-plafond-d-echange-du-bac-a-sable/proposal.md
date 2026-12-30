# Proposal

## Why

SEC-0070 demande que le cgroup d'un provider soit configuré avec `memory.swap.max`, relu depuis le noyau. Un hôte doit soit tenir ce plafond, soit être refusé.

## What Changes

Type : fonctionnel. Partie touchée : « Confinement et exécution ».

- `memory.swap.max` est écrit à `0` puis relu, comme les autres limites.
- Un hôte qui ne permet pas ce plafond est refusé à la qualification, avant tout provider.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `confinement-code-non-fiable` : une exigence ajoutée.

## Hors périmètre

- Les autres limites du cgroup, le bac à sable Windows, le plan d'administration Docker.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-runtime-local`.
- **Surfaces publiques** : aucune nouvelle ; un hôte Linux sans comptabilité d'échange refuse désormais l'indexation.
- **ADR** : aucun ; SEC-0070 appliqué.
- **Gates à rejouer** : `scripts/**/check-*.py` par `run_gates.py`.
- **Plateformes** : Linux et WSL2.
- **Documentation** : dossier de capacité, notes de version.

## Questions ouvertes

Aucune.
