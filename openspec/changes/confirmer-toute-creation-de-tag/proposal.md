# Proposal

## Why

La documentation pose qu'un tag se fait à la demande de l'utilisateur. Depuis le commit `ba9413c76`, qui voulait seulement
laisser passer les lectures, six motifs de `.claude/settings.json` ne reconnaissent qu'une partie des écritures de `git tag` ;
les autres ne demandent plus de confirmation hors du mode par défaut, et aucun motif ne vaut pour PowerShell (**AUD-SEC-28**).
Un tag ainsi créé reste local tant qu'il n'est pas poussé.

À fusionner après `borner-l-accord-d-une-campagne-fury` : les deux changements écrivent la même page et le même dossier, sans
dépendance de code.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- `guard_bash.py` demande confirmation pour toute commande `git tag` qui n'est pas une lecture reconnue, en Bash et en PowerShell.
- Les lectures passent sans question ; les refus actuels, sur un tag `vX.Y.Z` supprimé ou déplacé, restent.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : une exigence ajoutée, sur `git tag`

## Hors périmètre

- Les six motifs de `.claude/settings.json`, gardés tels quels (design, D3).
- Les autres façons de créer un tag, comme `git update-ref` et `git fetch --tags` : déclarées non suivies.
- Pousser un tag : le jugement de `git push` ne change pas.
- Étendre le refus d'un tag `vX.Y.Z` déplacé aux options courtes groupées : la commande demandera confirmation.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le garde ne juge que `-d`, `-f`, `--delete` et `--force` sur un tag `vX.Y.Z` | [Existant vérifié] | `.claude/hooks/guard_bash.py`, `check_git`, branche `sub == "tag"` |
| Un auto-test attend qu'une création passe | [Existant vérifié] | `scripts/quality/test_guard_bash_hook.py:222` |
| `--sort`, `--format`, `--column`, `--color`, `-i` et `--omit-empty` suivis d'un nom créent le tag | [Existant vérifié] | essais du 2026-12-28 avec git 2.51 sur un dépôt jetable |
| Un tag se fait à la demande | [Exigence] | `docs/developer/ai-configuration.md`, « Principes » |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-capability-dossiers.py`
- **Plateformes** : Windows et Linux ; même décision en Bash et en PowerShell
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md`, dossier `garde-fous-d-agent`

## Questions ouvertes

Aucune.
