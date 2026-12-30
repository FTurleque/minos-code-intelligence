## Why

Une erreur interne de `guard_paths.py` laisse passer l'écriture : un fichier protégé peut être modifié sans demande
quand le hook ne peut pas juger. [Décision] Le propriétaire demande une confirmation dans ce cas.

## What Changes

- `guard_paths.py` demande confirmation quand il ne lit pas l'événement, qu'un module voisin ne s'importe pas ou
  qu'une exception interrompt son jugement. Le motif nomme le type de l'erreur, sans chemin.

**Hors périmètre** : les autres hooks ; l'absence de Python ou un fichier `guard_paths.py` lui-même illisible, que
le script ne peut pas traiter.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : la garde des chemins demande confirmation sur une erreur interne.

## Impact

Aucun module du reactor ni surface publique. Fichiers : `.claude/hooks/guard_paths.py`, commentaire de `_common.py`.
Test : `scripts/quality/test_claude_hooks_worktree.py`. Plateformes : Windows et Linux. Aucun ADR. Documentation :
`docs/developer/ai-configuration.md`, dossier `garde-fous-d-agent`.
