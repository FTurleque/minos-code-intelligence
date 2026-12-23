## 1. Formes de saut (AUD-TST-22)

- [x] 1.1 AUD-TST-22 — Rouge : ajouter à l'auto-test de `check-test-platform-guards.py` un cas par forme refusée et les formes acceptées (controles-de-fusion › Un saut décidé par la présence d'un lien est refusé hors d'un catch) ; vérifier que les six formes refusées échouent
- [x] 1.2 AUD-TST-22 — Correction selon D1 ; vérifier que `--self-test` passe et que le gate reste vert sur le dépôt
- [x] 1.3 AUD-TST-22 — Écrire les limites de D2 dans la docstring et dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` ; vérifier par `check-capability-dossiers.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste
  - Fait : `docs/developer/quality-gates.md` (formes refusées et limites), limites de la ligne existante du dossier `controles-de-fusion.md`
  - Reste du pilote : `docs/project/audits/2026-11-15/SUIVI.md` (AUD-TST-22) et la ligne de la nouvelle exigence dans le dossier de capacité, à l'archivage

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive refuser-un-saut-decide-par-la-presence-du-lien -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
