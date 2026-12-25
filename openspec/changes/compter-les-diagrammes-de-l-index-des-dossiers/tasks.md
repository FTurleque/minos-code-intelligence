# Tasks

## 1. Décompte de l'index (AUD-QUA-35)

- [ ] 1.1 Rouge : ajouter à `scripts/docs/test_check_capability_dossiers.py` les cas des deux scénarios de refus, chacun apparié à un cas accepté ; constater leur échec
- [ ] 1.2 Correction selon D1 et D2 dans `scripts/docs/check-capability-dossiers.py`, docstring comprise ; constater que le gate refuse l'index actuel sur ses deux nombres
- [ ] 1.3 Corriger l'index, puis vérifier par `python scripts/docs/check-capability-dossiers.py`

## 2. Documentation (AUD-QUA-34, AUD-QUA-35)

- [ ] 2.1 Vérifier que « Compliance and Enforcement » de BE-0089 dit où son gate s'exécute (correction commitée à la préparation de la campagne), par `python scripts/quality/check-semantic-retrieval-consistency.py --self-test` et `archgate check`
- [ ] 2.2 Décrire la règle dans `docs/developer/openspec-detailed-uml.md` et `docs/developer/quality-gates.md`, reporter la vue dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` et son nombre dans l'index ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de l'exigence au dossier de la capacité, puis vérifier que la spec garde sa section `## Documentation liée`.
