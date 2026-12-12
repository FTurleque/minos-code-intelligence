# Proposal

## Why

AUD-SEC-16 (audit du 15 novembre 2026, sprint 13, vérification [`ETAT-2026-11-29.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-11-29.md)) : des écritures simples d'une mise à jour de `main` passent les garde-fous d'agent de `.claude/hooks`, ces garde-fous se modifient sans confirmation, et leur description promet plus que ce qu'ils font. Le ruleset GitHub reste l'autorité côté serveur : il s'agit d'une défense en profondeur sur le poste.

## What Changes

- `git` et `gh` sont reconnus par leur nom de fichier, quels que soient le chemin, la casse et le suffixe `.exe`, derrière les enveloppes listées et leurs options.
- Une destination à accolades, ou en motif qui couvre `main`, est refusée.
- Un programme tenu par une variable ou une substitution, suivi de `push`, est jugé comme `git push` ; une sous-commande de git tenue ainsi demande confirmation, en Bash comme en PowerShell.
- Une configuration de ligne de commande qui définit un alias ou change ce qu'un push envoie demande confirmation.
- Un refus l'emporte sur une demande de confirmation émise par la même commande.
- Modifier `.claude/hooks/`, `.claude/settings.json` ou `.claude/settings.local.json` par un outil d'édition demande confirmation.
- La documentation énumère les écritures jugées et dit que toute autre n'est pas suivie.

## Capabilities

### New Capabilities

- `garde-fous-d-agent` : ce que les hooks du dépôt refusent ou font confirmer à un agent. Aucune capacité existante ne le couvre : `controles-de-fusion` porte sur les checks exigés côté serveur.

### Modified Capabilities

Aucune.

## Hors périmètre

- Suivre `eval`, les alias et fonctions du shell, les alias et réglages de push déjà présents dans la configuration git, `xargs`, `find -exec`, `case`, les autres interpréteurs, les scripts et `gh api` : écrits comme non suivis.
- Les écritures par le shell ou par un outil MCP sur les fichiers protégés, et les réglages du compte de l'utilisateur.
- Les listes `permissions` de `.claude/settings.json` et le ruleset GitHub : inchangés.
- Le code produit de MINOS.
- AUD-ARC-19, AUD-QUA-13 et AUD-QUA-14, chacun dans son changement.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `git` est reconnu par comparaison exacte en Bash | [Existant vérifié] | `.claude/hooks/guard_bash.py:259` |
| Une demande de confirmation termine le hook avant les refus suivants | [Existant vérifié] | `.claude/hooks/_common.py:77-86`, `guard_bash.py:161-164` |
| Les fichiers de `.claude/` n'ont aucune règle de confirmation | [Existant vérifié] | `.claude/hooks/guard_paths.py:31-54` |
| Le ruleset « Protect main » refuse le push côté serveur | [Existant vérifié] par l'audit, non rejoué ici | `docs/developer/ai-configuration.md:37` |

## Impact

- **Modules du reactor** : aucun ; `.claude/hooks/`, deux auto-tests de `scripts/quality/`, `docs/developer/ai-configuration.md`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `test_guard_bash_hook.py`, `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : Windows et Linux — la casse et le suffixe `.exe` sont reconnus sur les deux.
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md` ; dossier de capacité à créer avec l'archivage.

## Questions ouvertes

Non bloquante : créer la capacité `garde-fous-d-agent` (recommandé) ou traiter le changement comme de l'outillage (`skip_specs: true`), les auto-tests faisant seuls foi.
