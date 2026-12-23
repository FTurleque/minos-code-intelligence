## Why

`check-milestone-identifiers.py` appelle dans `main()` les deux règles sur les gates permanents et les workflows de
jalon, mais son auto-test les appelle directement (**AUD-TST-24**). Retirer l'appel de `main()` passerait la CI, alors que
cette ligne est leur seule garde.

## What Changes

- L'auto-test exécute `main()` sur un arbre temporaire qui enfreint les deux règles et attend l'échec et les deux messages.
- Il l'exécute aussi sur un arbre conforme et attend le succès.

Aucune règle ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : nouvelle exigence, le point d'entrée du gate des jalons exécute chacune de ses règles.

## Hors périmètre

- Les règles elles-mêmes et la liste décroissante.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le mutant qui retire l'appel survit | [Existant vérifié] | vérification du 2026-12-23, `findings.json` AUD-TST-24 |
| L'appel est dans `main()` | [Existant vérifié] | `scripts/quality/check-milestone-identifiers.py`, `main` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-milestone-identifiers.py` et `--self-test`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : dossier `audit-qualite-code`

## Questions ouvertes

Aucune question bloquante.
