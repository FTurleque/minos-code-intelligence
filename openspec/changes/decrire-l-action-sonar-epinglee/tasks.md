## 1. Relecture de l'action (AUD-DEP-20)

- [x] 1.1 AUD-DEP-20 — Rouge : ajouter à `scripts/quality/test_check_workflow_pins.py` les trois premiers scénarios (controles-de-fusion › La relecture écrite porte sur l'action qui reçoit le jeton d'analyse) ; vérifier qu'ils échouent
- [x] 1.2 AUD-DEP-20 — Étendre `check-workflow-pins.py` selon D2 ; vérifier que l'auto-test passe et que le gate échoue sur la page actuelle
- [x] 1.3 AUD-DEP-20 — Réécrire le paragraphe de `supply-chain.md` selon D1, après relecture de la release, des avis et d'`action.yml` par `gh api` ; vérifier que le gate passe
- [x] 1.4 AUD-DEP-20 — Décrire la règle dans `docs/developer/quality-gates.md` ; vérifier par `check-current-docs.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/quality/test_check_workflow_pins.py` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent (la suite complète `run_gates.py` est rejouée par le pilote après intégration)
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste. Restes nommés, au pilote : `SUIVI.md` de l'audit 2026-11-15 et le dossier de capacité `controles-de-fusion` ; `supply-chain.md` et `quality-gates.md` sont faits

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive decrire-l-action-sonar-epinglee -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
