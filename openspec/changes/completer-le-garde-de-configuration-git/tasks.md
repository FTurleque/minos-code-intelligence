# Tasks

## 1. Signature désactivée par configuration (AUD-SEC-19)

- [x] 1.1 Rouge : dans `scripts/quality/test_guard_bash_hook.py`, écrire pour les deux shells les cas des scénarios de garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée, ajoutés à `NEW_CASE_TESTS` (rejeu en CRLF), et la comparaison des valeurs booléennes avec git ; constater que les cas `deny` et `ask` nouveaux échouent et que les cas qui passent déjà restent verts
  - Preuve (2026-12-12) : 45 échecs par shell, rejoués en CRLF (`'deny' != 'passe'`, `'ask' != 'passe'`, `'deny' != 'ask'`, et `'passe' != 'deny'` sur le message de commit qui cite le réglage) ; `boolean_value` absent du garde.
- [x] 1.2 Correction : dans `.claude/hooks/guard_bash.py`, lire la valeur de `git config` et de `-c` selon la grammaire booléenne de git (D1, D2), ajouter `commit` aux sections d'un renommage jugé ; vérifier que tout `test_guard_bash_hook.py` passe, refus avant confirmation compris
  - Preuve : `boolean_value`, `check_signing_value`, `may_be_signing_key` et `check_configuration` dans `guard_bash.py` ; `test_guard_bash_hook.py` : `Ran 84 tests … OK`.
  - Relecture (2026-12-12) : trois formes corrigées après un rejeu comparé à `ab708c62`. `git rebase -x 'git -c commit.gpgsign=false …'` (refus perdu) et `git -c $'commit.gpgsign=false' commit` (refus devenu confirmation) sont refusés ; `git config --file=$X`, `-f$X` et `--file $(…)` ne masquent plus une valeur fausse. Sept cas ajoutés à `SIGNING_TURNED_OFF`, deux à `CONFIGURATION_UNREADABLE_WRITES`.

## 2. Variable nommée à part du lecteur `Env:` (AUD-SEC-19)

- [x] 2.1 Rouge : ajouter à `ENVIRONMENT_CONFIGURATION_POWERSHELL` et `ENVIRONMENT_WITHOUT_CONFIGURATION_POWERSHELL` les cas des scénarios « Variable nommée à part du lecteur Env » et « Autre variable ou autre lecteur » de garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation ; constater l'échec des seuls cas `ask`
  - Preuve : 15 échecs `'ask' != 'passe'`, aucun sur les cas sans effet ; `New-Item -Path Env: -Name GIT_DIR` suivi d'un push passait aussi (`test_unfollowed_location_is_refused`).
- [x] 2.2 Correction : dans `.claude/hooks/_shell.py`, joindre la valeur de `-Name` à la racine `Env:` pour `New-Item`, `ni`, `mkdir` et `md`, lire `Env:/NOM` et un paramètre attaché (D3) ; compléter les `PIECES` de l'auto-test aléatoire, graine inchangée ; vérifier que `test_guard_bash_hook.py` et `test_claude_hooks_worktree.py` passent
  - Preuve : `named_items`, `ITEM_CREATORS` et `ENVIRONMENT_ROOT` dans `_shell.py` ; `test_claude_hooks_worktree.py` : `Ran 19 tests … OK`.

## 3. Mutants de la lecture de `git config` (AUD-TST-17, première moitié)

- [x] 3.1 Ajouter à `CONFIGURATION_UNREADABLE_WRITES` `git config --frobnicate user.name x` et `git config --get --add user.name x` ; prouver sur une copie que retirer le refus d'une option inconnue, puis celui d'actions contradictoires, fait rougir l'auto-test en Bash et en PowerShell
  - Preuve : sur copie, la contradiction retirée ne fait rougir que `git config --get --add user.name x`, dans les deux shells ; l'option inconnue retirée fait rougir 5 cas par shell, dont `--frobnicate user.name x`.
- [x] 3.2 Preuve : muter sur copie chaque branche nouvelle des groupes 1 et 2 et constater qu'au moins un test rougit ; nommer tout survivant
  - Preuve : 26 mutants, 26 tués ; le seul survivant du premier passage (`--config-env` lu comme une valeur) est tué par le cas ajouté `git --config-env=commit.gpgsign=ON commit -m x`.

## 4. Documentation (AUD-SEC-19)

- [x] 4.1 `docs/developer/ai-configuration.md` : tableau des hooks, puces « Configuration de ligne de commande », « Écriture de configuration git », « Configuration git par l'environnement » et « Non suivis » (D4 et formes non suivies du design), en gardant `eval`, `xargs` et `MCP` (exigés par `DocumentationTest`) ; vérifier par `test_guard_bash_hook.py` et `check-agent-plugins.py`

## 5. Clôture

- [x] 5.1 Renseigner la matrice de traçabilité du design avec les noms réels des tests ; rejouer le tableau de l'état vérifié contre le garde modifié
  - Preuve : chaque décision de la colonne « Attendue » est obtenue, en Bash et en PowerShell.
- [x] 5.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py`, `python .claude/scripts/run_gates.py --fast` et `archgate check`
  - Preuve : 24 éléments valides, 23 dossiers cohérents, câblage CI conforme, 31/31 gates, 11/11 règles Archgate.
- [ ] 5.3 Archiver le changement après fusion : lignes de traçabilité et diagramme du dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`, lignes AUD-SEC-19 et AUD-TST-17 de `docs/project/audits/2026-11-15/SUIVI.md`, puis `check-capability-dossiers.py`

## Workflow follow-up

- La seconde moitié d'AUD-TST-17 (façade, A11) est traitée par une autre branche : le constat ne se ferme qu'avec les deux.
