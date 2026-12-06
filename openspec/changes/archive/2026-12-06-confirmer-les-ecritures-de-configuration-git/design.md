# Design

## Contexte

Motivation : voir `proposal.md`. Le garde `.claude/hooks/guard_bash.py` juge les commandes Bash et PowerShell de l'agent ; `.claude/hooks/_shell.py` les découpe en mots. Auto-tests : `scripts/quality/test_guard_bash_hook.py` (job `invariants`, `pr-ci.yml:226`).

## État vérifié au HEAD

Commit `b64e8ff6` (`origin/main`).

| Fait | Preuve |
|---|---|
| `CONFIG_ALWAYS` (alias, inclusions, `core.hooksPath`) et `CONFIG_ON_PUSH` (`push.*`, `remote.*`, `url.*`) ne s'appliquent qu'aux clés de `-c` et `--config-env`, lues par `parse_git` | `.claude/hooks/guard_bash.py:53-54`, `:143-170` |
| `check_configuration` est appelé par `check_git` avant la sous-commande ; aucune branche ne juge `sub == "config"` | `guard_bash.py:281-289` |
| En Bash, les mots d'affectation (`NOM=valeur`) sont retirés de la commande avant son jugement ; le préfixe retiré (`export` compris) est déjà lu pour repérer `GIT_DIR` et `GIT_WORK_TREE` (`GIT_REDIRECTED`, champ `redirects_git`) | `.claude/hooks/_shell.py:248-262`, `:62`, `:94`, `:295-296` |
| En PowerShell, `$env:GIT_CONFIG_COUNT=1` est découpé en `env.GIT_CONFIG_COUNT`, `=`, `1`, puis retiré par `without_assignment` ; `GIT_VARIABLE` et `ITEM_WRITERS` repèrent déjà `GIT_DIR` et `GIT_WORK_TREE` | `_shell.py:547-557`, `:76`, `:77` |
| L'auto-test aléatoire ne tire ni `config` ni variable `GIT_CONFIG_*` ; les cas rejoués en CRLF sont listés dans `NEW_CASE_TESTS` | `scripts/quality/test_guard_bash_hook.py:955-963`, `:119-128` |
| `DocumentationTest` exige `eval`, `xargs` et `MCP` dans la page ; `SettingsWiringTest` lit `.claude/settings.json` | `test_guard_bash_hook.py:991-993`, `:1048-1054` |
| La page déclare `GIT_CONFIG_*` et les alias déjà présents comme non suivis | `docs/developer/ai-configuration.md:43-44` |

Rejeu du garde (événement `PreToolUse` envoyé à `guard_bash.py`, dossier sur une branche thématique) :

| Commande | Outil | Décision |
|---|---|---|
| `git -c alias.p=push p origin main` | Bash | ask |
| `git config alias.p push && git p origin main` | Bash | allow |
| `git config set alias.p push` | Bash | allow |
| `git config --global alias.p push` | Bash | allow |
| `git -C . config alias.p push` | Bash | allow |
| `git config core.hooksPath /tmp/h` | Bash | allow |
| `git config --add remote.origin.push refs/heads/x:refs/heads/main` | Bash | allow |
| `git config remote.origin.push refs/heads/feat/x:refs/heads/main && git push` | Bash | allow |
| `GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main` | Bash | allow |
| `env GIT_CONFIG_COUNT=1 … git p origin main` | Bash | allow |
| `GIT_CONFIG_PARAMETERS="'alias.p'='push'" git p origin main` | Bash | allow |
| `$env:GIT_CONFIG_COUNT=1; …; git p origin main` | PowerShell | allow |
| `git config alias.p push; git p origin main` | PowerShell | allow |
| `git config alias.p push && git push --force` | Bash | deny (le refus du push forcé tient) |
| `git config user.name x`, `git config --get alias.p`, `git config -l` | Bash | allow |

Passent aussi, relevé par la contre-vérification : `git config --get-regexp`, `--unset`, `--unset-all remote.origin.push`, `--remove-section`, `--rename-section`, `-e`, `--file .git/config alias.p push`, `git -c remote.origin.push=x status`, `GIT_CONFIG_COUNT=1; export GIT_CONFIG_COUNT` et `Set-Item env:GIT_CONFIG_COUNT 1`.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit cite trois formes ; `core.hooksPath`, `--global`, `--add`, `git config set`, `GIT_CONFIG_PARAMETERS`, `env` et `$env:` passent aussi | `findings.json`, AUD-SEC-18 | rejeu ci-dessus | Couverts par D1 et D2 |
| L'action propose de confirmer tout `git config` hors lecture ; `git config user.name` est courant et sans effet sur ce que git exécute ou envoie | `findings.json`, AUD-SEC-18 | `guard_bash.py:51-54` | Juger la clé, comme pour `-c` (D1) |
| `CONFIG_ON_PUSH` ne vaut que sur un push pour `-c` ; une clé écrite par `git config` agit sur les push suivants | `guard_bash.py:283` | rejeu (`remote.origin.push`) | Les deux familles de clés demandent confirmation à l'écriture (D3) |
| Des écritures voisines ne sont ni dans l'audit ni lues : `--rename-section x alias`, `git remote set-url --push`, `export NOM` sans `=`, `declare -x`, `Set-Item env:` | contre-vérification | rejeu | Couvertes (D1, D2, D4) |
| `HOME=`, `XDG_CONFIG_HOME=` et `[Environment]::SetEnvironmentVariable` désignent aussi une autre configuration | contre-vérification | `_shell.py` | Déclarés non suivis : `HOME` est trop courant pour être confirmé, l'appel de méthode .NET n'est pas lu |

## Exigences couvertes

`garde-fous-d-agent` › « Une écriture de configuration git qui redirige git demande confirmation » (D1, D3) et « Une configuration git passée par l'environnement demande confirmation » (D2).

## Objectifs et non-objectifs

Objectif : les écritures de configuration de la même commande que juge déjà `-c` sont jugées pareil. Non-objectif : lire la configuration existante du dépôt ou de l'utilisateur.

## Responsabilités et frontières des composants

Non applicable : aucun module du reactor.

## Modèle de domaine et invariants

Une clé jugée est comparée en minuscules (les noms de section et de clé de git ne distinguent pas la casse), comme `CONFIG_ALWAYS` aujourd'hui.

## Traitements et interactions

Dans `check_git`, une branche `sub == "config"` saute les options de portée (`--global`, `--system`, `--local`, `--worktree`) et les options à valeur (`-f`/`--file`, `--blob`, `--type`, `--default`, `--comment`, `--value`) avec leurs préfixes abrégés, puis lit la forme à sous-commande (`set`, `get`, `list`, `unset`, `rename-section`…) ou la forme historique (`<clé> [<valeur>]`, `--add`, `--replace-all`, `--rename-section <ancien> <nouveau>`). Les variables d'environnement s'ajoutent au mécanisme qui repère déjà `GIT_DIR` et `GIT_WORK_TREE` : préfixe Bash calculé par `bash_commands`, `without_assignment` et `ITEM_WRITERS` en PowerShell.

## États et transitions

Non applicable : jugement d'une commande, sans état.

## Contrats d'interface

Le garde garde son protocole de hook (décision `ask` ou `deny`, raison en français). Deux raisons nouvelles : écriture de configuration git, configuration git passée par l'environnement.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Défense en profondeur seulement : le ruleset « Protect main » côté serveur reste l'autorité. Le changement retire une fausse impression de couverture ; il n'ajoute aucun refus.

## Erreurs et reprise

Une clé illisible (variable, substitution, accolades) dans une écriture `git config` demande confirmation : le garde ne la laisse pas passer en silence.

## Observabilité

Non applicable : raison affichée par Claude Code.

## Performance et mesure

Non applicable : quelques comparaisons par commande.

## Compatibilité, migration et retour arrière

Une commande légitime `git config alias.st status` demande confirmation : bruit accepté, rare. Retour arrière par annulation du commit.

## Diagrammes

Non applicable : changement d'outillage.

## Décisions

**D1 — Juger la clé écrite, pas tout `git config`.** [Décision] Recommandation : confirmation pour une écriture ou un renommage vers une clé `CONFIG_ALWAYS` ou `CONFIG_ON_PUSH`, ou de clé illisible ; lectures, suppressions (`--unset`, `--remove-section`) et autres clés passent. Alternatives : confirmer toute écriture `git config` (bruit sur `user.*`, `core.autocrlf`) ; retirer la confirmation de `-c` et tout déclarer non suivi (perd une protection qui fonctionne). Retenue par le propriétaire le 2026-12-05, avec D2, D3 et D4 selon leur recommandation.

**D2 — L'environnement de configuration demande confirmation sans lire les clés.** [Décision] Une affectation de `GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, `GIT_CONFIG_GLOBAL` ou `GIT_CONFIG_SYSTEM`, n'importe où dans la commande (préfixe, `env`, `export`, `$env:`), demande confirmation. Lire `GIT_CONFIG_KEY_<n>` serait plus fin pour un cas rare ; `GIT_CONFIG_GLOBAL` et `GIT_CONFIG_SYSTEM` désignent un fichier que le garde ne lit pas.

**D4 — Ce que le garde ne sait pas lire demande confirmation.** [Décision] Une « clé » sans point (valeur d'une option à valeur mal sautée) ou une option inconnue de `git config` demande confirmation : une option ajoutée par une version future de git ne fait pas passer l'écriture en silence. `git remote set-url --push` écrit `remote.<nom>.pushurl` : jugé comme une clé `remote.*`.

**D3 — Les deux familles de clés à l'écriture.** [Décision] `push.*`, `remote.*` et `url.*` écrits par `git config` persistent et agissent sur le prochain push : ils demandent confirmation à l'écriture, quelle que soit la suite de la commande.

## Qualification des capacités

Qualifiée pour les écritures de la commande jugée quand les tâches sont faites. Non supportés et déclarés : configuration déjà présente, écriture de fichier par le shell, `git config` derrière `eval`, `sh -c`, un alias ou `xargs`.

## Risques et compromis

- [Faux positif sur `git config alias.*` légitime] → confirmation, pas refus.
- [Une option de portée nouvelle de git n'est pas sautée et la clé est mal lue] → une clé non reconnue comme lecture ni comme clé lisible demande confirmation.

## Vérification

`python scripts/quality/test_guard_bash_hook.py -v` (dont l'auto-test aléatoire, aux `PIECES` complétées, et les cas CRLF de `NEW_CASE_TESTS`), `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `run_gates.py --fast`. Rejeu manuel du tableau de l'état vérifié.

## Documentation durable à mettre à jour

`docs/developer/ai-configuration.md` (puce « Configuration de ligne de commande » et « Non suivis »), dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` (traçabilité, à l'archivage).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Une écriture de configuration git qui redirige git demande confirmation | Écriture d'une clé jugée | D1, D3 | 1.1, 1.2 | `test_a_configuration_write_that_redirects_git_asks_for_confirmation` (`CommandShapeTest`, `PowerShellMainFolderOnMainTest`, rejoué en CRLF), constante `CONFIGURATION_WRITES_TO_CONFIRM` |
| idem | Clé sans point ou option inconnue | D4 | 1.1, 1.2 | idem, constante `CONFIGURATION_UNREADABLE_WRITES` |
| idem | Lecture, suppression et autres clés | D1 | 1.1, 1.2 | idem, constante `CONFIGURATION_WRITES_WITHOUT_EFFECT` |
| idem | Refus de la même ligne | D1 | 1.1 | idem (dernier cas de la méthode) |
| garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation | Variable de configuration en Bash | D2 | 2.1, 2.2 | `test_a_configuration_passed_by_the_environment_asks_for_confirmation` (mêmes classes, rejoué en CRLF), constante `ENVIRONMENT_CONFIGURATION_BASH` |
| idem | Variable de configuration en PowerShell | D2 | 2.1, 2.2 | idem, constante `ENVIRONMENT_CONFIGURATION_POWERSHELL` |

## Questions ouvertes

Aucune : D1 tranchée le 2026-12-05.
