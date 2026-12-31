# Proposal

## Why

Une erreur publique ne nomme pas les comptes du poste. Le propriétaire a décidé que le refus de propriétaire ne garde que l'action à faire.

## What Changes

Type : fonctionnel. Partie touchée : « Git et indexation distante ».

- Le message du refus ne nomme plus aucun compte.
- L'exigence `analyse-git` qui demandait les deux noms est modifiée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : « Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu » modifiée.

## Hors périmètre

- La règle de propriétaire elle-même, et le message d'un propriétaire illisible.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-integration-git`.
- **Surfaces publiques** : texte d'erreur de la CLI et de l'API Java.
- **ADR** : aucun.
- **Gates à rejouer** : `run_gates.py`.
- **Plateformes** : identique.
- **Documentation** : dossier de capacité, notes de version.

## Questions ouvertes

Aucune.
