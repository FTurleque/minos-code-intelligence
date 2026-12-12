# Design

## Contexte

Motivation : voir `proposal.md`. Le garde `.claude/hooks/guard_bash.py` juge les commandes Bash et PowerShell de l'agent ; `.claude/hooks/_shell.py` les découpe en mots. Auto-tests : `scripts/quality/test_guard_bash_hook.py` (job `invariants` de `pr-ci.yml`). Changement d'outillage : les sections d'architecture, de persistance et de concurrence du modèle ne s'appliquent pas.

## État vérifié au HEAD

Commit `ab708c62` (`origin/main`).

| Fait | Preuve |
|---|---|
| Le refus de la signature désactivée cherche le texte `commit.gpgsign=false` dans tous les mots d'un `commit`, `merge`, `rebase`, `cherry-pick`, `revert` ou `pull` | `.claude/hooks/guard_bash.py:417-421` |
| `parse_git` ne garde que la clé de `-c` et `--config-env`, en minuscules | `guard_bash.py:186-187` |
| `config_needs_confirmation` ne juge que la clé : la valeur n'est pas lue | `guard_bash.py:341-388` |
| Une option inconnue et des actions contradictoires demandent confirmation | `guard_bash.py:374-375`, `:379-380` |
| Les cas de ces deux branches portent une clé jugée ou sans point, qui suffit à demander confirmation | `scripts/quality/test_guard_bash_hook.py:71-73` |
| En PowerShell, `Set-Item`, `New-Item` et `Set-Content` ne sont lus que si un mot entier vaut `env:GIT_CONFIG_…` ou `env:\GIT_CONFIG_…` | `.claude/hooks/_shell.py:80-82`, `:583-585` |
| La page annonce `New-Item` sur `env:` sans réserve | `docs/developer/ai-configuration.md:49` |

Rejeu du garde (événement `PreToolUse`, dépôt temporaire sur `feat/x`), identique en Bash et en PowerShell pour les commandes `git` :

| Commande | Décision au HEAD | Attendue |
|---|---|---|
| `git config commit.gpgsign false && git commit -m x`, et avec `--global`, `set`, `--add`, `-f`, `--replace-all` | passe | deny |
| `git config commit.gpgsign $V` | passe | ask |
| `git config --rename-section x commit` | passe | ask |
| `git config commit.gpgsign true`, `--get`, `--unset` | passe | passe |
| `git -c commit.gpgsign=false commit -m x` | deny | deny |
| `git -c commit.gpgsign=no`, `git -c commit.gpgsign=`, `git -c Commit.GpgSign=FALSE` devant `commit -m x` | passe | deny |
| `git -c commit.gpgsign=$V commit -m x`, `git --config-env=commit.gpgsign=V commit -m x` | passe | ask |
| `git commit -m 'refuser commit.gpgsign=false'` | deny (faux refus) | passe |
| `New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1`, `ni … Env:\`, `mkdir -Path Env: -Name …` | passe | ask |
| `Set-Item Env:/GIT_CONFIG_COUNT 1`, `Set-Item -Path:env:GIT_CONFIG_COUNT -Value 1` | passe | ask |
| `git config --frobnicate user.name x`, `git config --get --add user.name x` | ask | ask |

Ce que les outils acceptent, mesuré sur le poste :

- **git 2.51** (`git -c commit.gpgsign=<valeur> config --type=bool commit.gpgsign`) : faux pour `false`, `no`, `off` (sans casse), la valeur vide et tout entier nul (`0`, `00`, `0x0`, `-0`, `+0`, `0k`, espace devant) ; vrai pour `true`, `yes`, `on`, une clé sans `=` et tout entier non nul ; erreur pour `n`, `f`, `t`, `08`, `0x`, `false` suivi d'un espace et tout autre texte. La clé ne distingue pas la casse ; une clé entourée d'espaces est rejetée.
- **PowerShell 7** (variable sans effet) : `New-Item`, `ni`, `mkdir` et `md` créent la variable avec `-Name` et `-Path` valant `Env:`, `Env:\`, `Env:/`, `Env:\\` ou `Env:.`, `-Path` positionnel, placé où que ce soit, les formes `-Name:X` et `-Name: X`, et les préfixes `-N`, `-Na`, `-P`, `-Pa`. `Set-Item`, `Set-Content`, `New-ItemProperty` et `Set-ItemProperty` ne la créent pas avec `-Name` ; `-Path . -Name Env:X` non plus. `Env:/X` et `-Path:env:X` désignent la variable pour `Set-Item`.

Non mesuré : Windows PowerShell 5.1 (non appelé), une version de git autre que 2.51.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit propose d'ajouter `commit.gpgsign` à la liste jugée (confirmation) ou de déclarer la limite | `docs/project/audits/2026-11-15/ETAT-2026-12-06.md` | décision du propriétaire | Refus (D1) |
| L'audit ne cite que le texte de `-c` ; les autres valeurs fausses et la casse y passent aussi | même fiche | rejeu | Même lecture pour `-c` et `git config` (D2) |
| Le texte `commit.gpgsign=false` dans un message de commit est refusé | `guard_bash.py:420` | rejeu | Lecture des seuls réglages de `-c` (D2) |
| L'audit ne cite que `New-Item` ; `mkdir`, `md`, `Env:/X` et `-Path:env:X` passent aussi | même fiche | essai PowerShell, rejeu | Couverts (D3) |

## Exigences couvertes

- `garde-fous-d-agent` › « Une configuration git qui désactive la signature des commits est refusée » : D1, D2.
- `garde-fous-d-agent` › « Une écriture de configuration git qui redirige git demande confirmation » : D5.
- `garde-fous-d-agent` › « Une configuration git passée par l'environnement demande confirmation » : D3.

## Décisions

**D1 — L'écriture qui désactive la signature est refusée.** [Décision du propriétaire] `git config` avec une valeur fausse de `commit.gpgsign` a la décision de `git -c commit.gpgsign=false commit`. Écrire une valeur vraie, lire et supprimer la clé passent. Alternative écartée : confirmation, qui rendrait la décision dépendante de la forme écrite. Un renommage vers la section `commit` peut y porter une valeur que le garde ne voit pas : il demande confirmation.

**D2 — Une seule lecture de la clé et de la valeur.** [Décision] La valeur est vraie, fausse ou illisible, selon la grammaire booléenne de git ; un texte que git rejette est illisible, donc confirmé. `-c` et `git config` partagent cette lecture. Pour `-c`, la portée reste les six sous-commandes déjà jugées ; une clé illisible qui peut désigner `commit.gpgsign` (`$X`, `commit.$K`) demande confirmation, une clé illisible d'une autre section (`remote.$R.url`) passe. `--config-env` lit sa valeur dans une variable : toujours illisible. Si la clé est fixée deux fois, une valeur fausse suffit au refus, sans calculer la dernière. Une commande de `git rebase --exec` n'est pas lue comme une commande : le texte `commit.gpgsign=false` y reste refusé, faute de quoi le refus actuel de `git rebase -x 'git -c commit.gpgsign=false commit --amend'` serait perdu. Pour `git config`, une valeur d'option attachée et illisible (`--file=$HOME/.gitconfig`) demande confirmation sans masquer ce refus, et une substitution non citée (`--file $(dirname a.txt)/c`) est lue comme une seule valeur.

**D3 — `-Name` est joint à la racine `Env:`.** [Décision] Pour `New-Item`, `ni`, `mkdir` et `md`, la valeur de `-Name` (ou d'un de ses préfixes : aucun autre paramètre ne commence par `n`) est jugée comme `env:<nom>` quand un autre argument est la racine du lecteur. Les paramètres qui prennent une valeur ne sont pas énumérés : `-Value Env:` avec un nom `GIT_CONFIG_*` sur un autre lecteur donnerait une confirmation de trop, jamais un oubli. Le même calcul sert `GIT_DIR` et `GIT_WORK_TREE`, lus au même endroit : un push qui dépend de la branche y est refusé comme avec `$env:GIT_DIR`.

**D4 — `tag.gpgsign` et les autres réglages de signature ne sont pas jugés.** [Décision] La garantie annoncée porte sur la signature des commits ; `--no-sign` d'un tag n'est pas jugé non plus. `tag.gpgsign`, `gpg.program`, `gpg.format`, `user.signingkey` et `git am` sont déclarés dans « Non suivis ». Retour possible : une clé de plus dans la même lecture.

**D5 — Les deux mutants d'AUD-TST-17 sont tués par une clé non jugée.** [Décision] `user.name` passe seule : seule l'option inconnue, ou la contradiction, peut demander confirmation.

**D6 — Les variables `GIT_CONFIG_*` gardent la confirmation.** [Décision] `GIT_CONFIG_KEY_0=commit.gpgsign` avec une valeur fausse demande confirmation par `GIT_CONFIG_COUNT`, sans lecture des clés ni refus : la décision du propriétaire porte sur l'écriture, et le garde ne lit pas ces clés (D2 du changement `confirmer-les-ecritures-de-configuration-git`).

Aucune décision structurante : aucun ADR.

## Qualification des capacités

Qualifiée pour les formes énumérées dans les exigences, en Bash et en PowerShell. Non supportés et déclarés dans « Non suivis » : D4, `git clone -c`, une clé et sa valeur tenues par une seule expansion, `Copy-Item`, `Rename-Item`, un nom relatif après `Set-Location Env:`, un chemin qualifié par le fournisseur (`Environment::X`), un `-Path` ou un `-Name` tenu par une variable, une commande qualifiée par son module, les autres commandes de `git rebase --exec`.

## Risques et compromis

- [Un dépôt de test créé par l'agent avec `git config commit.gpgsign false`] → refus assumé par la décision du propriétaire ; l'utilisateur peut lancer la commande lui-même.
- [Une version future de git change sa grammaire booléenne] → l'auto-test compare la lecture du garde à celle du git installé.
- Défense en profondeur seulement : le ruleset « Protect main » reste l'autorité côté serveur. Retour arrière : annulation du commit.

## Vérification

`python scripts/quality/test_guard_bash_hook.py` (dont CRLF et commandes aléatoires), `python scripts/quality/test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `python .claude/scripts/run_gates.py --fast`, rejeu du tableau ci-dessus, et mutations sur copie des branches de refus et de confirmation.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (ligne du tableau des hooks, puces « Configuration de ligne de commande », « Écriture de configuration git », « Configuration git par l'environnement » et « Non suivis ») ; dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` à l'archivage.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée | Écriture d'une valeur fausse | D1 | 1.1, 1.2 | `test_a_configuration_that_turns_commit_signing_off_is_refused` (`CommandShapeTest`, `PowerShellMainFolderOnMainTest`, rejoué en CRLF), constante `SIGNING_TURNED_OFF` |
| idem | Valeur fausse en ligne de commande | D2 | 1.1, 1.2 | idem, constantes `SIGNING_TURNED_OFF` et `SIGNING_KEPT` |
| idem | Valeur ou clé illisible | D1, D2 | 1.1, 1.2 | idem, constante `SIGNING_UNREADABLE` |
| idem | Valeur vraie, lecture et suppression | D1 | 1.1, 1.2 | idem, constante `SIGNING_KEPT` |
| idem | Confirmation et refus dans la même commande | D1 | 1.1, 1.2 | idem, constante `SIGNING_TURNED_OFF` (les deux ordres) |
| idem | Mêmes valeurs fausses que git | D2 | 1.1, 1.2 | `test_the_guard_and_git_read_the_same_boolean` (`BooleanReadingTest`), constante `BOOLEAN_VALUES` |
| garde-fous-d-agent › Une écriture de configuration git qui redirige git demande confirmation | Option inconnue ou actions contradictoires sur une clé non jugée | D5 | 3.1 | `test_a_configuration_write_that_redirects_git_asks_for_confirmation`, constante `CONFIGURATION_UNREADABLE_WRITES` |
| idem | Autres scénarios (inchangés) | — | — | `test_a_configuration_write_that_redirects_git_asks_for_confirmation` |
| garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation | Variable nommée à part du lecteur Env ; Autre variable ou autre lecteur | D3 | 2.1, 2.2 | `test_a_configuration_passed_by_the_environment_asks_for_confirmation` (PowerShell), constantes `ENVIRONMENT_CONFIGURATION_POWERSHELL` et `ENVIRONMENT_WITHOUT_CONFIGURATION_POWERSHELL` |
| idem | Autres scénarios (inchangés) | — | — | `test_a_configuration_passed_by_the_environment_asks_for_confirmation` |

## Questions ouvertes

Aucune.
