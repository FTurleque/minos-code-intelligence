# Tasks

## 1. Règle des secrets d'env (AUD-SEC-23)

- [x] 1.1 Rouge : ajouter à `scripts/quality/test_check_workflow_pins.py` les cas des trois scénarios de refus, chacun apparié à un cas accepté ; constater leur échec
- [x] 1.2 Correction selon D1 et D2 dans `scripts/quality/check-workflow-pins.py`, docstring comprise (formes lues et refusées)
- [x] 1.3 Preuve : l'auto-test et le gate passent ; sur une copie, chaque forme du constat fait échouer le gate

## 2. Documentation (AUD-SEC-23)

- [x] 2.1 Aligner `docs/developer/supply-chain.md` et `docs/developer/quality-gates.md` sur la règle, et reporter la vue dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de l'exigence au dossier de la capacité, puis vérifier que la spec garde sa section `## Documentation liée`.
