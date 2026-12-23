## Why

Le hook `guard_paths.py` laisse ajouter sans confirmation un fichier dans un dossier daté existant d'un audit
(**AUD-SEC-21**), alors que `.claude/rules/documentation.md` dit qu'un dossier daté ne se modifie plus. L'état figé
d'une vérification passée peut donc être complété en silence.

## What Changes

- Un fichier nouveau dans un dossier `versions/<date>/` qui existe déjà demande confirmation, sous-dossiers compris.
- Un dossier daté nouveau se crée toujours sans confirmation.
- Un fichier sous `docs/project/audits/archive/` demande confirmation, `archive/versions/` compris.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : nouvelle exigence, un dossier daté d'audit est figé dès qu'il existe.

## Hors périmètre

- Les écritures par le shell ou par un outil MCP, que le hook ne suit pas (limite déclarée).
- Les autres règles du hook.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'existence jugée est celle du fichier, non celle du dossier daté | [Existant vérifié] | `.claude/hooks/guard_paths.py:62` et `:101` |
| Modifier un hook demande la confirmation du propriétaire | [Existant vérifié] | `ASK_RULES` du même hook |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_claude_hooks_worktree.py`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md` si sa phrase change, dossier `garde-fous-d-agent`

## Questions ouvertes

Aucune question bloquante.
