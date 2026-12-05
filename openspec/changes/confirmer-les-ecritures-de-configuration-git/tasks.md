# Tasks

## 1. Écriture par `git config` (AUD-SEC-18)

- [x] 1.1 Rouge : dans `scripts/quality/test_guard_bash_hook.py`, classes thématiques Bash et PowerShell (`:594`, `:848`), écrire les cas des scénarios de garde-fous-d-agent › Une écriture de configuration git qui redirige git demande confirmation ; les ajouter à `NEW_CASE_TESTS` (`:119-128`) pour qu'ils soient rejoués en CRLF ; constater que les cas `ask` échouent parce que le garde laisse passer, et que les cas de lecture et de refus passent déjà
  - Preuve (2026-12-05) : méthodes `test_a_configuration_write_that_redirects_git_asks_for_confirmation` placées dans `CommandShapeTest` et `PowerShellMainFolderOnMainTest` (arbre sur `fix/theme`), seules classes qui rejouent `NEW_CASE_TESTS` en CRLF ; rouge constaté : `FAILED (failures=58)`, `AssertionError: 'ask' != 'passe'` sur les 29 écritures par shell, aucun échec sur les lectures, suppressions et le refus.
- [x] 1.2 Correction : après décision D1 du propriétaire, juger `sub == "config"` et `remote set-url --push` dans `.claude/hooks/guard_bash.py` (D1, D3, D4 : options à valeur et leurs préfixes abrégés sautées, formes à sous-commande et historique, clé illisible, sans point ou option inconnue) ; ajouter `config`, `set`, `alias.p`, `GIT_CONFIG_COUNT=1` et `$env:GIT_CONFIG_COUNT=1` aux `PIECES` de l'auto-test aléatoire (`:955-963`, graine inchangée) ; vérifier que tout `test_guard_bash_hook.py` passe
  - Preuve : `config_needs_confirmation` et `remote_push_url` dans `.claude/hooks/guard_bash.py` ; `PIECES` complétées, graine `20261201` inchangée ; `test_guard_bash_hook.py` : `Ran 79 tests … OK`.

## 2. Configuration par l'environnement (AUD-SEC-18)

- [x] 2.1 Rouge : écrire les cas des scénarios de garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation, ajoutés à `NEW_CASE_TESTS` ; constater qu'ils échouent
  - Preuve : `test_a_configuration_passed_by_the_environment_asks_for_confirmation` (mêmes classes) ; rouge constaté : `FAILED (failures=17)`, `AssertionError: 'ask' != 'passe'` (11 cas Bash, 6 cas PowerShell).
- [x] 2.2 Correction : étendre le mécanisme qui repère déjà `GIT_DIR` et `GIT_WORK_TREE` (D2) : en Bash, le préfixe calculé par `bash_commands` (`.claude/hooks/_shell.py:295-296`, `export` compris) et `GIT_REDIRECTED` (`:62`), plus `export NOM` sans `=` et `declare -x` ; en PowerShell, `without_assignment` (`:547-557`) avec un motif du type `GIT_VARIABLE` (`:76`) et `ITEM_WRITERS` (`:77`) pour `Set-Item env:` ; vérifier que `test_guard_bash_hook.py` et `test_claude_hooks_worktree.py` passent
  - Preuve : `GIT_CONFIGURED`, `DECLARATIONS`, `GIT_CONFIG_VARIABLE`, `split_wrappers` et le champ `configures_git` de `SimpleCommand` dans `.claude/hooks/_shell.py` ; `test_guard_bash_hook.py` (81 tests) et `test_claude_hooks_worktree.py` passent.
- [x] 2.3 Preuve : rejouer le tableau de l'état vérifié du design contre le garde modifié ; constater `ask` sur chaque écriture jugée, `deny` sur le push forcé, et aucune décision sur les lectures et les suppressions
  - Preuve : rejeu des 30 commandes du tableau et de la contre-vérification contre le garde modifié (événement JSON sur l'entrée standard, dépôt temporaire sur `feat/x`) : `ask` sur chaque écriture jugée et chaque variable, `deny` sur le push forcé, aucune décision sur les lectures, les suppressions et `git -c remote.origin.push=x status` (clé de push hors push, exigence existante).

## 3. Documentation (AUD-SEC-18)

- [x] 3.1 `docs/developer/ai-configuration.md` : la puce « Configuration de ligne de commande » nomme `git config`, `git remote set-url --push` et les variables `GIT_CONFIG_*` jugées ; « Non suivis » garde la configuration déjà présente, l'écriture de fichier par le shell, `HOME=` et `XDG_CONFIG_HOME=`, `[Environment]::SetEnvironmentVariable`, la suppression d'une clé, et **garde** `eval`, `xargs` et `MCP` (exigés par `DocumentationTest`, `test_guard_bash_hook.py:991-993`) ; vérifier par `test_guard_bash_hook.py` et `git grep -n "GIT_CONFIG" docs/developer/ai-configuration.md`
  - Preuve : puces « Écriture de configuration git » et « Configuration git par l'environnement », ligne du tableau des hooks et « Non suivis » mises à jour ; `DocumentationTest` passe ; `git grep -n "GIT_CONFIG"` rend les lignes 30 et 45.

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des tests ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
  - Preuve : matrice du design renseignée avec les deux méthodes et leurs constantes.
- [x] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py` et `python .claude/scripts/run_gates.py --fast`
  - Preuve : `openspec validate --all --strict` (29 passed), `check-capability-dossiers.py` (22 dossiers), `check-ci-wiring.py` (SUCCESS), `run_gates.py --fast` (30/30).
- [x] 4.3 Lister les documents à mettre à jour avant archivage (`ai-configuration.md`, dossier `garde-fous-d-agent.md`, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste
  - Fait : `docs/developer/ai-configuration.md`. Restes, nommés : dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` (absent tant que `fermer-les-contournements-des-garde-fous-d-agent` n'est pas archivé, voir le suivi ci-dessous) ; ligne AUD-SEC-18 de `docs/project/audits/2026-11-15/SUIVI.md` (statut « Spécifié » à passer à « Implémenté » à la fusion).

## Workflow follow-up

- Archiver après `fermer-les-contournements-des-garde-fous-d-agent`, qui crée la capacité `garde-fous-d-agent` et son dossier ; ajouter dans le même commit les lignes de traçabilité des deux exigences au dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` ; vérifier `check-capability-dossiers.py`.
