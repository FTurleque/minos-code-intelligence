# Tasks

Toutes les tâches portent AUD-SEC-28 et couvrent `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation. Écrire dans `.claude/hooks/` demande la confirmation du propriétaire.

## 1. Jugement de git tag

- [x] 1.1 Rouge, sans jamais lancer un vrai `git tag` (le garde ne reçoit que le texte de la commande) : ajouter à `scripts/quality/test_guard_bash_hook.py` les commandes confirmées et acceptées des cinq scénarios, jouées en Bash et en PowerShell, et déplacer `git tag --annotate v1.0.0-rc -m x` des commandes acceptées vers les confirmées ; constater que les créations échouent et que les lectures passent
- [x] 1.2 Correction selon D1 et D2 dans `check_git` de `.claude/hooks/guard_bash.py`, docstring du module comprise ; vérifier que tout l'auto-test passe, refus `vX.Y.Z` compris
- [x] 1.3 Preuve : sur copie, retirer tour à tour le mode liste, le contrôle du nom, la lecture de la valeur de `--sort`, le jugement d'une option inconnue, celui d'une variable et le refus d'un tag `vX.Y.Z` ; vérifier que chaque mutation fait échouer l'auto-test
- [x] 1.4 Documentation : aligner `docs/developer/ai-configuration.md` (tableau des hooks, options jugées, « Non suivis » avec `git update-ref` et `git fetch --tags`, ligne `git tag` du tableau PowerShell) ; ajouter le cas à la vue des commandes de `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` ; vérifier par `python scripts/quality/test_guard_bash_hook.py` et `python scripts/docs/check-capability-dossiers.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les noms des tests
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast` (la série complète est jouée sur la campagne intégrée) et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 2.3 Consigner le résultat dans design.md

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- `main` mis à jour en local (les hooks s'exécutent depuis le dossier principal) : dans une session réelle, constater en Bash qu'une lecture passe sans question et qu'une création demande confirmation, puis refuser la création.
- Suivi de l'audit : résultat écrit une fois en fin de campagne.

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de l'exigence au dossier `garde-fous-d-agent` et vérifier que la spec garde sa section `## Documentation liée`.
