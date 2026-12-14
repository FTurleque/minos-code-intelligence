# Proposal

## Why

Réserve (2) d'`AUD-SEC-19` (`docs/project/audits/2026-11-15/findings.json`, champ `verification`, vérification du 2026-12-13) : le garde refuse `-c commit.gpgSign=no` ou `=0` en ligne de commande, mais, dans un argument de `git rebase`, il ne cherche que le texte `commit.gpgsign=false`. `git rebase -x 'git -c commit.gpgsign=0 commit --amend' x` désactive la signature et passe.

## What Changes

- Le texte `commit.gpgsign=<valeur>` porté par un argument de `git rebase` est lu comme une valeur passée par `-c` : une valeur fausse de git est refusée, une valeur illisible ou que git rejette demande confirmation, une valeur vraie passe.
- La page `docs/developer/ai-configuration.md` le dit.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : « Une configuration git qui désactive la signature des commits est refusée » (texte complété, un scénario ajouté).

## Hors périmètre

- Les autres commandes de `git rebase --exec` (`git config commit.gpgsign false`, `--no-gpg-sign`), qui restent « non suivies ».
- Une clé illisible dans ce texte (`commit.$K=false`), `git am`, les autres réglages de signature et les autres réserves d'`AUD-SEC-19`.
- La mise à jour de `findings.json` et de `SUIVI.md`, faite à l'archivage.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Seul le littéral `commit.gpgsign=false` est cherché dans un argument de `git rebase` | [Existant vérifié] | `.claude/hooks/guard_bash.py:468` à `0b829679` |
| `-c` lit les valeurs selon la grammaire booléenne de git | [Existant vérifié] | `.claude/hooks/guard_bash.py:61-62`, `:312-319` |
| Une seule lecture des valeurs fausses partout | [Exigence] | réserve (2) d'`AUD-SEC-19`, demande du propriétaire |

## Impact

- **Modules du reactor** : aucun ; `.claude/hooks/guard_bash.py`, `scripts/quality/test_guard_bash_hook.py`, `docs/developer/ai-configuration.md`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : Windows et Linux, sans branche propre à l'une.
- **Documentation durable** : `docs/developer/ai-configuration.md` ; le dossier de la capacité garde les mêmes vues et lignes de traçabilité.
