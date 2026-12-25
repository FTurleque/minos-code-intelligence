# Tasks

## 1. Règle des secrets d'env (AUD-SEC-23)

- [x] 1.1 Rouge : ajouter à `scripts/quality/test_check_workflow_pins.py` les cas des trois scénarios de refus, chacun apparié à un cas accepté ; constater leur échec
- [x] 1.2 Correction selon D1 et D2 dans `scripts/quality/check-workflow-pins.py`, docstring comprise (formes lues et refusées)
- [x] 1.3 Preuve : l'auto-test et le gate passent ; sur une copie, chaque forme du constat fait échouer le gate

## 2. Conteneurs et services d'un job (AUD-SEC-23)

- [x] 2.1 Rouge : ajouter à l'auto-test les cas des trois scénarios (`env:`, `credentials:`, formes illisibles) ; constater leur échec
- [x] 2.2 Correction selon D3 dans `scripts/quality/check-workflow-pins.py`, docstring comprise
- [x] 2.3 Preuve : l'auto-test et `python scripts/quality/check-workflow-pins.py` passent

## 3. Références d'une étape (AUD-SEC-23)

- [x] 3.1 Rouge : ajouter à l'auto-test chaque écriture d'une référence, une étape sans secret acceptée, et les règles de l'analyse ; constater leur échec
- [x] 3.2 Correction selon D4 dans `scripts/quality/check-workflow-pins.py`, docstring comprise
- [x] 3.3 Preuve : l'auto-test et le gate passent ; sur une copie des vrais workflows, chaque écriture du jeton d'analyse est reconnue

## 4. Documentation (AUD-SEC-23)

- [x] 4.1 Aligner `docs/developer/supply-chain.md` et `docs/developer/quality-gates.md` sur la règle, et reporter la vue dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 5. Clôture

- [x] 5.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [ ] 5.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de chacune des trois exigences au dossier de la capacité, puis vérifier que la spec garde sa section `## Documentation liée`.
