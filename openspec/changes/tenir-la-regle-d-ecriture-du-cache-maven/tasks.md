# Tasks

## 1. Règle du cache (AUD-DEP-22)

- [ ] 1.1 Rouge : ajouter à `scripts/quality/test_check_workflow_pins.py` les cas des scénarios « Lecture seule retirée », « Verify écrit depuis une pull request », « Cache enregistré par une pull request » et « Exception périmée », chacun apparié à un cas accepté ; constater leur échec
- [ ] 1.2 Correction : règle dans `scripts/quality/check-workflow-pins.py`, appelée depuis `check` ; docstring avec les formes lues et non lues (D3)
- [ ] 1.3 Preuve : l'auto-test et le gate passent ; sur une copie, retirer l'appel de la règle fait échouer l'auto-test, et les trois mutations du constat font échouer le gate

## 2. Documentation (AUD-DEP-22)

- [ ] 2.1 Écrire dans `docs/developer/supply-chain.md` l'exception de `release-windows.yml`, sa raison et le gate qui tient la règle ; vérifier l'accord avec `.claude/rules/workflows-ci.md`
- [ ] 2.2 Décrire la règle dans `docs/developer/quality-gates.md` et reporter les deux vues dans le dossier `controles-de-fusion` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/quality/check-ci-wiring.py` et `openspec validate --all --strict`

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier, puis vérifier que la spec garde sa section `## Documentation liée`.
