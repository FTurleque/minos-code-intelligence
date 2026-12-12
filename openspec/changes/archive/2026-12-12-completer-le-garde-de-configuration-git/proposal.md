# Proposal

## Why

Deux constats de l'audit du 15 novembre 2026, sprint 15, fiches dans `docs/project/audits/2026-11-15/ETAT-2026-12-06.md` :

- **AUD-SEC-19** (Faible, Sécurité) : le garde laisse passer `New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1`, alors que `docs/developer/ai-configuration.md` annonce `New-Item` sur `env:` ; il laisse passer `git config commit.gpgsign false`, alors qu'il refuse `git -c commit.gpgsign=false commit`. Un agent désactive donc la signature en deux commandes au lieu d'une.
- **AUD-TST-17**, première moitié (Faible, Tests) : deux mutants de la lecture de `git config` survivent aux auto-tests (option inconnue, actions contradictoires), parce que les cas existants demandent aussi confirmation par leur clé.

## What Changes

- Une commande `git config` qui écrit une valeur fausse dans `commit.gpgsign` est **refusée**, dans toutes ses formes (`git config <clé> <valeur>`, `set`, `--add`, `--replace-all`) et portées (`--global`, `--local`, `-f <fichier>`…), clé comparée sans casse. Les valeurs fausses sont celles de git : `false`, `no`, `off`, `0` et ses écritures, valeur vide.
- Une valeur que le garde ne lit pas (variable, substitution, texte que git ne tient pas pour un booléen) demande confirmation, comme le renommage d'une section vers `commit`.
- Écrire une valeur vraie, lire la clé et la supprimer passent.
- La forme `-c` est lue de la même façon devant `commit`, `merge`, `rebase`, `cherry-pick`, `revert` et `pull` : clé sans casse et toutes les valeurs fausses, au lieu du seul texte `commit.gpgsign=false`. Une valeur illisible, `--config-env` compris, demande confirmation. Un message de commit qui cite ce texte n'est plus refusé.
- En PowerShell, `New-Item`, `ni`, `mkdir` et `md` dont `-Path` (ou l'argument positionnel) est la racine du lecteur `Env:` et dont `-Name` désigne une variable de configuration git demandent confirmation, quel que soit l'ordre des arguments. `Env:/NOM` et un paramètre attaché (`-Path:env:NOM`) sont lus aussi.
- Les auto-tests tuent isolément les deux mutants d'AUD-TST-17, en Bash et en PowerShell.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : une exigence ajoutée (refus d'une configuration qui désactive la signature) ; deux exigences modifiées (écriture de configuration par `git config`, configuration passée par l'environnement).

## Hors périmètre

- Seconde moitié d'AUD-TST-17 (lecture des supertypes de la façade, gate A11) : autre changement.
- `tag.gpgsign`, `gpg.program`, `gpg.format` et `user.signingkey` : non jugés, déclarés dans `docs/developer/ai-configuration.md` (D4 du design).
- `git clone -c`, `git am`, une clé et sa valeur tenues par une seule expansion (`git config $X`, `git config {clé,valeur}`) : non suivis, déclarés.
- `Copy-Item`, `Rename-Item` et `Set-Location Env:` suivi d'un nom relatif : non suivis, déclarés.
- Une configuration déjà en place avant la commande, l'écriture d'un fichier de configuration par le shell : non suivies, déjà déclarées.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Une écriture qui désactive la signature est refusée, pas confirmée | [Décision] | décision du propriétaire, transmise avec la demande du 2026-12-12 |
| Écritures `git config commit.gpgsign` et `New-Item -Path Env: -Name` acceptées | [Existant vérifié] | rejeu du garde au commit `ab708c62` (design, « État vérifié au HEAD ») |
| Valeurs que git 2.51 tient pour fausses | [Existant vérifié] | `git -c commit.gpgsign=<valeur> config --type=bool commit.gpgsign` (design) |
| `New-Item`, `mkdir` et `md` acceptent `-Name` sur `Env:` ; `Set-Item`, `Set-Content` et `New-ItemProperty` non | [Existant vérifié] | essai sous PowerShell 7 avec une variable sans effet (design) |

## Impact

- **Modules du reactor** : aucun ; `.claude/hooks/guard_bash.py`, `.claude/hooks/_shell.py`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `run_gates.py --fast`.
- **Plateformes** : outils Bash et PowerShell du garde, CRLF rejoué ; le garde s'exécute sous Windows et Linux.
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md` ; dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` à l'archivage.

## Questions ouvertes

Aucune.
