# Proposal

## Why

AUD-SEC-18 (audit du 15 novembre 2026, sprint 14, vérification [`ETAT-2026-12-02.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-12-02.md)) : `guard_bash.py` demande confirmation quand `-c` ou `--config-env` définit un alias, une inclusion, un dossier de hooks ou un réglage de push, mais la même configuration écrite par `git config` ou passée par l'environnement (`GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`) passe sans demande. La confirmation laisse croire qu'un alias qui redirige un push est vu, alors que les écritures voisines ne le sont pas.

## What Changes

- Une commande `git config` qui écrit ou renomme vers une clé `alias.*`, `include.path`, `includeIf.*`, `core.hooksPath`, `push.*`, `remote.*` ou `url.*`, quelle que soit sa forme (`git config <clé> <valeur>`, `--add`, `--replace-all`, `--rename-section`, `git config set`) et sa portée de fichier, demande confirmation, comme `git remote set-url --push`. Une clé illisible (variable, substitution), une clé sans point et une option inconnue aussi.
- Les lectures (`--get`, `--get-all`, `--get-regexp`, `-l`, `--list`, `git config get`, `git config list`), les suppressions (`--unset`, `--remove-section`) et l'écriture des autres clés passent.
- Une commande qui affecte ou exporte `GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, `GIT_CONFIG_GLOBAL` ou `GIT_CONFIG_SYSTEM` (préfixe, `env`, `export`, `declare -x`, `$env:` et `Set-Item env:` en PowerShell) demande confirmation.
- Un refus de la même ligne l'emporte toujours (exigence existante de la capacité).
- `docs/developer/ai-configuration.md` déplace ces formes des « non suivis » vers ce que le garde juge.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : deux exigences ajoutées, sur l'écriture de configuration par `git config` et sur la configuration passée par l'environnement. La capacité est créée par l'archivage de `fermer-les-contournements-des-garde-fous-d-agent`, qui doit précéder celui de ce changement.

## Hors périmètre

- Un alias ou un réglage déjà présent dans la configuration avant la commande : non suivi, déclaré dans `ai-configuration.md` ; le ruleset « Protect main » reste l'autorité côté serveur.
- L'écriture directe de `.git/config` ou de `~/.gitconfig` par le shell (`echo >>`, `sed -i`, `Set-Content`) : non suivie, comme toute écriture shell (réserve d'AUD-SEC-16).
- `git config` exécuté par `eval`, `sh -c`, un alias du shell ou `xargs` : non suivi, déclaré.
- `HOME=`, `XDG_CONFIG_HOME=` (autre `~/.gitconfig`) et `[Environment]::SetEnvironmentVariable` : non suivis, déclarés.
- La suppression d'une clé (`--unset`, `--remove-section`) : elle passe, déclarée.
- AUD-SEC-17 (`epingler-les-plugins-d-agent`), AUD-ARC-20 et AUD-TST-16 (`refuser-la-superclasse-et-eprouver-les-throws-de-la-facade`), AUD-QUA-16 et AUD-QUA-17 (`aligner-la-documentation-courante-apres-le-sprint-13`).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La confirmation ne lit que `-c` et `--config-env` | [Existant vérifié] | `.claude/hooks/guard_bash.py:53-54`, `:143-170`, `:281-285` |
| Les écritures `git config`, `git config set`, `--add`, `--global`, `GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS` et `$env:GIT_CONFIG_*` passent | [Existant vérifié] | rejeu du garde au commit `b64e8ff6` (design, « État vérifié au HEAD ») |
| Les affectations sont retirées avant le jugement de la commande ; le préfixe est déjà lu pour `GIT_DIR` et `GIT_WORK_TREE` | [Existant vérifié] | `.claude/hooks/_shell.py:248-262`, `:295-296` (Bash), `:547-557` (PowerShell) |
| La page nomme `GIT_CONFIG_*` parmi les non suivis | [Existant vérifié] | `docs/developer/ai-configuration.md:43-44` |

## Impact

- **Modules du reactor** : aucun ; `.claude/hooks/guard_bash.py`, éventuellement `.claude/hooks/_shell.py`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `run_gates.py --fast`.
- **Plateformes** : outils Bash et PowerShell du garde ; CRLF rejoué ; le garde s'exécute sous Windows et Linux.
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md`, dossier `garde-fous-d-agent.md`.

## Questions ouvertes

Aucune : D1 (portée de la confirmation) tranchée le 2026-12-05, voir le design.
