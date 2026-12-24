## 1. Garde

- [x] 1.1 Rouge : ajouter à `scripts/quality/test_guard_bash_hook.py` les formes préfixées par `+` et les cas sans `+` (garde-fous-d-agent › Un push forcé est refusé, par option comme par refspec), en Bash et en PowerShell ; vérifier que seules les premières échouent
- [x] 1.2 Correction de `check_git_push` selon D1 et D2 ; vérifier par `python scripts/quality/test_guard_bash_hook.py` et `python scripts/quality/test_claude_hooks_worktree.py`
- [x] 1.3 Décrire la forme jugée et la limite D3 dans `docs/developer/ai-configuration.md` ; vérifier par `check-current-docs.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py` et `python .claude/scripts/run_gates.py --fast` ; vérifier qu'ils passent
- [x] 2.3 Lister les documents à mettre à jour avant archivage. Fait : `docs/developer/ai-configuration.md`. Reste à l'archivage : ligne de l'exigence au dossier `docs/architecture/diagrams/capacites/garde-fous-d-agent.md`

## Workflow follow-up

- Archiver après fusion (`openspec archive refuser-une-refspec-qui-force-le-push -y`), ajouter dans le même commit la ligne de l'exigence au dossier de capacité, vérifier que la spec garde sa section `## Documentation liée`.
