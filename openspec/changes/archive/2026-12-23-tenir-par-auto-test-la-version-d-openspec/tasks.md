Le rouge de ce changement est le mutant : le cas ajouté échoue sur la copie mutée et passe sur l'original.

## 1. Règle de version (AUD-TST-23)

- [x] 1.1 AUD-TST-23 — Ajouter à `scripts/quality/test_check_agent_plugins.py` les cas P7 et P2 de D1 (garde-fous-d-agent › Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests) ; vérifier que P2 et P7 font chacun échouer l'auto-test, puis qu'il passe

## 2. Signal de session (AUD-TST-23)

- [x] 2.1 AUD-TST-23 — Ajouter à `scripts/quality/test_claude_hooks_worktree.py` les cas S2 et S4 de D1 (même exigence) ; vérifier que S2 et S4 font chacun échouer l'auto-test, puis qu'il passe

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, les deux auto-tests touchés et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent (suite complète : rejouée par le pilote après intégration, voir le design)
- [x] 3.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 3.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive tenir-par-auto-test-la-version-d-openspec -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
