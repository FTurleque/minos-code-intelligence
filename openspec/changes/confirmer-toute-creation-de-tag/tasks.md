# Tasks

Toutes les tâches portent AUD-SEC-28 et couvrent `garde-fous-d-agent` › Une commande `git tag` qui n'est pas une lecture demande confirmation. Écrire dans `.claude/hooks/` demande la confirmation du propriétaire.

## 1. Jugement de git tag

- [ ] 1.1 Rouge : ajouter à `scripts/quality/test_guard_bash_hook.py` les commandes confirmées et acceptées des cinq scénarios, jouées en Bash et en PowerShell, et déplacer `git tag --annotate v1.0.0-rc -m x` des commandes acceptées vers les confirmées ; constater que les créations échouent et que les lectures passent
- [ ] 1.2 Correction selon D1 et D2 dans `check_git` de `.claude/hooks/guard_bash.py`, docstring du module comprise ; vérifier que tout l'auto-test passe, refus `vX.Y.Z` compris
- [ ] 1.3 Preuve : sur copie, retirer tour à tour le mode liste, le contrôle du nom, la lecture de la valeur de `--sort`, le jugement d'une option inconnue, celui d'une variable et le refus d'un tag `vX.Y.Z` ; vérifier que chaque mutation fait échouer l'auto-test
- [ ] 1.4 Documentation : aligner `docs/developer/ai-configuration.md` (tableau des hooks, options jugées, « Non suivis » avec `git update-ref` et `git fetch --tags`, ligne `git tag` du tableau PowerShell) ; ajouter le cas à la vue des commandes de `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` ; vérifier par `python scripts/quality/test_guard_bash_hook.py` et `python scripts/docs/check-capability-dossiers.py`

## 2. Clôture

- [ ] 2.1 Remplir la matrice de traçabilité du design avec les noms des tests
- [ ] 2.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 2.3 Ajouter le résultat à la section du sprint dans `docs/project/audits/2026-11-15/SUIVI.md`
- [ ] 2.4 **(manuelle)** Dans une session réelle, constater en Bash qu'une lecture passe sans question et qu'une création demande confirmation, puis refuser la création

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de l'exigence au dossier `garde-fous-d-agent` et vérifier que la spec garde sa section `## Documentation liée`.
