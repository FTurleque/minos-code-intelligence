# Proposal

## Why

Un projet qui porte sa propre entrée `.git` désigne son dépôt. Quand MINOS ne la reconnaît pas, il doit le dire, et non répondre pour un dépôt situé au-dessus.

## What Changes

Type : fonctionnel. Partie touchée : « Git et indexation distante ».

- La recherche du dépôt s'arrête à la première entrée `.git`.
- Une entrée non reconnue est refusée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : une exigence ajoutée.

## Hors périmètre

- Les dépôts nus, la voie distante, qui ouvre une racine exacte.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-integration-git`.
- **Surfaces publiques** : CLI, API Java, MCP (`GIT_ACTIVITY_REFUSED` dans la santé), recherche documentaire.
- **ADR** : aucun ; portée SEC-0083.
- **Gates à rejouer** : `run_gates.py`.
- **Plateformes** : identique.
- **Documentation** : dossier de capacité, notes de version.

## Questions ouvertes

Aucune.
