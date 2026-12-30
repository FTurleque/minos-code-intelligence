# Proposal

## Why

La recherche documentaire évalue les règles d'exclusion sous un budget cumulé. La découverte, l'empreinte et la copie des providers doivent tenir la même garantie.

## What Changes

Type : fonctionnel. Partie touchée : « Découverte et indexation », « Confinement et exécution » et « Providers ».

- Chaque instance des règles a un budget d'étapes cumulé ; au-delà, l'opération est refusée par un message fixe.
- La limite est très au-dessus d'un dépôt ordinaire.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `decouverte-et-negociation` : une exigence ajoutée.

## Hors périmètre

- La syntaxe des règles, les budgets de la recherche documentaire et des règles Git.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-engine`, `minos-runtime-local`, `minos-provider-scip`.
- **Surfaces publiques** : un refus nouveau, sans option.
- **ADR** : aucun.
- **Gates à rejouer** : `run_gates.py`.
- **Plateformes** : identique sous Windows et Linux.
- **Documentation** : dossier de capacité, notes de version.

## Questions ouvertes

Aucune.
