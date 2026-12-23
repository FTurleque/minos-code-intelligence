## 1. Sorties texte (AUD-SEC-22)

- [ ] 1.1 AUD-SEC-22 — Relever toutes les sorties texte de la CLI qui affichent un nom de projet et compléter la table du design ; vérifier par une recherche de `projectName()`, `displayName()` et `name()` dans les rendus
- [ ] 1.2 AUD-SEC-22 — Rouge : ajouter les tests des trois scénarios dans le module de chaque rendu (surfaces-publiques › Le nom d'un projet n'agit pas sur le terminal) ; vérifier qu'ils échouent
- [ ] 1.3 AUD-SEC-22 — Correction selon D1 et D2 ; vérifier par `mvnw -pl minos-cli,minos-application -am test` et `check-module-boundaries.py`

## 2. Clôture

- [ ] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 2.2 Rejouer `python .claude/scripts/run_gates.py` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent
- [ ] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive neutraliser-le-nom-d-un-projet-affiche -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
