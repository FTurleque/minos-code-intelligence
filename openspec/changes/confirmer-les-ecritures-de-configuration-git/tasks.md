# Tasks

## 1. Écriture par `git config` (AUD-SEC-18)

- [ ] 1.1 Rouge : dans `scripts/quality/test_guard_bash_hook.py`, classes thématiques Bash et PowerShell (`:594`, `:848`), écrire les cas des scénarios de garde-fous-d-agent › Une écriture de configuration git qui redirige git demande confirmation ; les ajouter à `NEW_CASE_TESTS` (`:119-128`) pour qu'ils soient rejoués en CRLF ; constater que les cas `ask` échouent parce que le garde laisse passer, et que les cas de lecture et de refus passent déjà
- [ ] 1.2 Correction : après décision D1 du propriétaire, juger `sub == "config"` et `remote set-url --push` dans `.claude/hooks/guard_bash.py` (D1, D3, D4 : options à valeur et leurs préfixes abrégés sautées, formes à sous-commande et historique, clé illisible, sans point ou option inconnue) ; ajouter `config`, `set`, `alias.p`, `GIT_CONFIG_COUNT=1` et `$env:GIT_CONFIG_COUNT=1` aux `PIECES` de l'auto-test aléatoire (`:955-963`, graine inchangée) ; vérifier que tout `test_guard_bash_hook.py` passe

## 2. Configuration par l'environnement (AUD-SEC-18)

- [ ] 2.1 Rouge : écrire les cas des scénarios de garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation, ajoutés à `NEW_CASE_TESTS` ; constater qu'ils échouent
- [ ] 2.2 Correction : étendre le mécanisme qui repère déjà `GIT_DIR` et `GIT_WORK_TREE` (D2) : en Bash, le préfixe calculé par `bash_commands` (`.claude/hooks/_shell.py:295-296`, `export` compris) et `GIT_REDIRECTED` (`:62`), plus `export NOM` sans `=` et `declare -x` ; en PowerShell, `without_assignment` (`:547-557`) avec un motif du type `GIT_VARIABLE` (`:76`) et `ITEM_WRITERS` (`:77`) pour `Set-Item env:` ; vérifier que `test_guard_bash_hook.py` et `test_claude_hooks_worktree.py` passent
- [ ] 2.3 Preuve : rejouer le tableau de l'état vérifié du design contre le garde modifié ; constater `ask` sur chaque écriture jugée, `deny` sur le push forcé, et aucune décision sur les lectures et les suppressions

## 3. Documentation (AUD-SEC-18)

- [ ] 3.1 `docs/developer/ai-configuration.md` : la puce « Configuration de ligne de commande » nomme `git config`, `git remote set-url --push` et les variables `GIT_CONFIG_*` jugées ; « Non suivis » garde la configuration déjà présente, l'écriture de fichier par le shell, `HOME=` et `XDG_CONFIG_HOME=`, `[Environment]::SetEnvironmentVariable`, la suppression d'une clé, et **garde** `eval`, `xargs` et `MCP` (exigés par `DocumentationTest`, `test_guard_bash_hook.py:991-993`) ; vérifier par `test_guard_bash_hook.py` et `git grep -n "GIT_CONFIG" docs/developer/ai-configuration.md`

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des tests ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py` et `python .claude/scripts/run_gates.py --fast`
- [ ] 4.3 Lister les documents à mettre à jour avant archivage (`ai-configuration.md`, dossier `garde-fous-d-agent.md`, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver après `fermer-les-contournements-des-garde-fous-d-agent`, qui crée la capacité `garde-fous-d-agent` et son dossier ; ajouter dans le même commit les lignes de traçabilité des deux exigences au dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` ; vérifier `check-capability-dossiers.py`.
