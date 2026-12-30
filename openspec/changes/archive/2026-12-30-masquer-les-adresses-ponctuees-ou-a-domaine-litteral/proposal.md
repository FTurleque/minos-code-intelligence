# Proposal

## Why

Le MCP rend le sujet d'un commit sans adresse e-mail. La règle doit valoir aussi quand de la ponctuation entoure la partie avant le signe `@`, et quand le domaine est littéral ou porte une forme de version.

## What Changes

Type : fonctionnel. Partie touchée : « Surfaces et contrats » (`minos-application`, rendu de l'activité Git).

- Une adresse dont la partie locale est suivie ou entourée de ponctuation est masquée en entier.
- Un domaine littéral entre crochets, ou une version suivie d'un nom de domaine, est masqué.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : une exigence ajoutée.

## Hors périmètre

- Les chemins de fichiers, les noms écrits dans une phrase, la CLI et l'API Java.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-application`.
- **Surfaces publiques** : MCP `minos_git_activity`, davantage de texte masqué.
- **ADR** : aucun.
- **Gates à rejouer** : `run_gates.py`.
- **Plateformes** : identique sous Windows et Linux.
- **Documentation** : `docs/user/mcp.md`, dossier de capacité, notes de version.

## Questions ouvertes

Aucune.
