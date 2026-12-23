## 1. Gate (AUD-QUA-27)

- [x] 1.1 AUD-QUA-27 — Rouge : ajouter à `scripts/docs/test_check_capability_dossiers.py` les quatre premiers scénarios (controles-de-fusion › Une preuve de dossier désigne une définition unique), en Python et en Java ; vérifier qu'ils échouent
- [x] 1.2 AUD-QUA-27 — Correction de `check_members` selon D1 et D2 ; vérifier que l'auto-test passe
- [x] 1.3 AUD-QUA-27 — Décrire la forme `Classe.méthode` et la limite du contrôle dans `docs/developer/openspec-detailed-uml.md` et la docstring ; vérifier par `check-current-docs.py`

## 2. Dossiers (AUD-QUA-27)

- [x] 2.1 AUD-QUA-27 — Corriger chaque citation refusée selon D3 ; vérifier que le gate passe sur le dépôt et que la suppression de `GradleMentionTest.test_a_missing_document_is_refused` sur une copie le fait échouer si elle est citée

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent. Fait ici : `run_gates.py --fast` et le gate, verts ; ouvert : la suite complète (plus de 10 minutes), rejouée par le pilote
- [x] 3.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 3.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste. Fait : `docs/developer/openspec-detailed-uml.md`, cinq dossiers de capacité. Reste au pilote : `SUIVI.md` de l'audit et du sprint, ligne de l'exigence nouvelle au dossier `controles-de-fusion` (à l'archivage)

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive verifier-une-preuve-par-sa-methode-exacte -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
