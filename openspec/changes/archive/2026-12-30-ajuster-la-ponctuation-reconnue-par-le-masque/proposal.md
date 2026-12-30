# Proposal

## Why

Le masque doit laisser les annotations écrites après un deux-points et reconnaître le point et les guillemets.

## What Changes

Type : fonctionnel. Partie touchée : « Surfaces et contrats ».

- Liste des signes reconnus avant `@` ajustée.
- La limite est écrite.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : « Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné » modifiée.

## Hors périmètre

- Les autres règles du masque.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Comportement demandé | [Décision] | propriétaire, 2026-12-30 |
| Comportement actuel | [Existant vérifié] | voir le design, « État vérifié au HEAD » |

## Impact

- **Modules du reactor** : `minos-application`.
- **Surfaces publiques** : MCP `minos_git_activity`.
- **ADR** : aucun.

## Questions ouvertes

Aucune.
