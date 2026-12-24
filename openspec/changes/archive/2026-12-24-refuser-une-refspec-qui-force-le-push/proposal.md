## Why

Un `+` devant une refspec force le push de cette branche, comme `--force`. `guard_bash.py` retirait ce `+` sans le
juger : `git push --force origin fix/x` était refusé et `git push origin +fix/x` passait. Trou constaté le 2026-12-23
en dessinant les vues UML de la capacité ; la règle « jamais de push forcé » d'`AGENTS.md` n'était pas tenue
localement pour une branche thématique, que le ruleset « Protect main » ne couvre pas.

## What Changes

- Un push dont une refspec est préfixée par `+` est refusé, avec le message du push forcé, en Bash et en PowerShell.
- Une exigence écrit le refus du push forcé, que la spec n'énonçait que dans son objet.
- La documentation des garde-fous décrit cette forme et celles qui restent non suivies.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : nouvelle exigence, un push forcé est refusé quelle que soit son écriture énumérée.

## Hors périmètre

- Un `+` apporté par une expansion dans la source d'une refspec : déclaré non suivi dans la documentation.
- `--force-with-lease`, qui demande toujours confirmation.
- `git fetch` avec un `+`, qui ne réécrit que des références locales.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le `+` était retiré avant tout jugement | [Existant vérifié] | `.claude/hooks/guard_bash.py:293` au commit `1b44da718` |
| `git push origin +fix/x` passait dans les deux shells | [Existant vérifié] | hook rejoué le 2026-12-23 |
| Aucune exigence ne portait sur le push forcé | [Existant vérifié] | `openspec/specs/garde-fous-d-agent/spec.md` : seul l'objet le nomme, un scénario ne l'emploie que derrière un alias |
| Même message que le push forcé | [Exigence] | demande du 2026-12-23 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-capability-dossiers.py`
- **Plateformes** : Windows et Linux, même code Python
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md` ; dossier `garde-fous-d-agent` à l'archivage

## Questions ouvertes

Aucune.
