# Tasks

## 1. Signature désactivée par configuration (AUD-SEC-19)

- [ ] 1.1 Rouge : dans `scripts/quality/test_guard_bash_hook.py`, écrire pour les deux shells les cas des scénarios de garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée, ajoutés à `NEW_CASE_TESTS` (rejeu en CRLF), et la comparaison des valeurs booléennes avec git ; constater que les cas `deny` et `ask` nouveaux échouent et que les cas qui passent déjà restent verts
- [ ] 1.2 Correction : dans `.claude/hooks/guard_bash.py`, lire la valeur de `git config` et de `-c` selon la grammaire booléenne de git (D1, D2), ajouter `commit` aux sections d'un renommage jugé ; vérifier que tout `test_guard_bash_hook.py` passe, refus avant confirmation compris

## 2. Variable nommée à part du lecteur `Env:` (AUD-SEC-19)

- [ ] 2.1 Rouge : ajouter à `ENVIRONMENT_CONFIGURATION_POWERSHELL` et `ENVIRONMENT_WITHOUT_CONFIGURATION_POWERSHELL` les cas des scénarios « Variable nommée à part du lecteur Env » et « Autre variable ou autre lecteur » de garde-fous-d-agent › Une configuration git passée par l'environnement demande confirmation ; constater l'échec des seuls cas `ask`
- [ ] 2.2 Correction : dans `.claude/hooks/_shell.py`, joindre la valeur de `-Name` à la racine `Env:` pour `New-Item`, `ni`, `mkdir` et `md`, lire `Env:/NOM` et un paramètre attaché (D3) ; compléter les `PIECES` de l'auto-test aléatoire, graine inchangée ; vérifier que `test_guard_bash_hook.py` et `test_claude_hooks_worktree.py` passent

## 3. Mutants de la lecture de `git config` (AUD-TST-17, première moitié)

- [ ] 3.1 Ajouter à `CONFIGURATION_UNREADABLE_WRITES` `git config --frobnicate user.name x` et `git config --get --add user.name x` ; prouver sur une copie que retirer le refus d'une option inconnue, puis celui d'actions contradictoires, fait rougir l'auto-test en Bash et en PowerShell
- [ ] 3.2 Preuve : muter sur copie chaque branche nouvelle des groupes 1 et 2 et constater qu'au moins un test rougit ; nommer tout survivant

## 4. Documentation (AUD-SEC-19)

- [ ] 4.1 `docs/developer/ai-configuration.md` : tableau des hooks, puces « Configuration de ligne de commande », « Écriture de configuration git », « Configuration git par l'environnement » et « Non suivis » (D4 et formes non suivies du design), en gardant `eval`, `xargs` et `MCP` (exigés par `DocumentationTest`) ; vérifier par `test_guard_bash_hook.py` et `check-agent-plugins.py`

## 5. Clôture

- [ ] 5.1 Renseigner la matrice de traçabilité du design avec les noms réels des tests ; rejouer le tableau de l'état vérifié contre le garde modifié
- [ ] 5.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py`, `python .claude/scripts/run_gates.py --fast` et `archgate check`
- [ ] 5.3 Archiver le changement après fusion : lignes de traçabilité et diagramme du dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`, lignes AUD-SEC-19 et AUD-TST-17 de `docs/project/audits/2026-11-15/SUIVI.md`, puis `check-capability-dossiers.py`

## Workflow follow-up

- La seconde moitié d'AUD-TST-17 (façade, A11) est traitée par une autre branche : le constat ne se ferme qu'avec les deux.
