# Tasks

## 1. Règles du gate (AUD-QUA-32)

- [ ] 1.1 Rouge : ajouter à `scripts/docs/test_check_capability_dossiers.py` les cas des scénarios « Ligne citée dans la table des écarts », « Membre absent hors de la traçabilité » et « Citations admises » ; constater l'échec des deux premiers
- [ ] 1.2 Correction : les deux règles dans `scripts/docs/check-capability-dossiers.py`, appelées pour chaque dossier ; docstring à jour (règles 6 et 9, formes non lues de D3)
- [ ] 1.3 Preuve : l'auto-test passe ; sur une copie, retirer l'appel de chaque règle le fait échouer

## 2. Conversion des dossiers (AUD-QUA-32)

- [ ] 2.1 Relire puis convertir chaque citation de ligne des dossiers selon D2 ; consigner dans le design toute preuve trouvée fausse et sa correction
- [ ] 2.2 Preuve : `python scripts/docs/check-capability-dossiers.py` et `python scripts/docs/check-archived-change-links.py` se terminent avec le code 0

## 3. Documentation (AUD-QUA-32)

- [ ] 3.1 Aligner `docs/developer/openspec-detailed-uml.md`, `docs/developer/quality-gates.md` et `.claude/rules/documentation.md` ; vérifier qu'aucun ne propose plus `chemin:ligne` pour un dossier
- [ ] 3.2 Reporter les deux vues dans le dossier `controles-de-fusion` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les preuves obtenues
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict`

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier, puis vérifier que la spec garde sa section `## Documentation liée`.
