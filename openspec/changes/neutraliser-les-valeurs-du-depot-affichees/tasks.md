## 1. Sorties texte (suite d'AUD-SEC-22)

- [x] 1.1 AUD-SEC-22 — Relever chaque valeur lue dans un dépôt et écrite en texte par la CLI, et remplir la table du design ; vérifier par la relecture de chaque écriture de `minos-cli/src/main` et des rendus de `com.minos.output`
- [x] 1.2 AUD-SEC-22 — Rouge : écrire les tests des trois exigences de `surfaces-publiques` dans le module de chaque rendu ; vérifier qu'ils échouent faute de neutralisation
- [x] 1.3 AUD-SEC-22 — Correction selon D1 à D5 ; vérifier par `mvnw -pl minos-cli,minos-application -am test` et `check-module-boundaries.py`
- [x] 1.4 AUD-SEC-22 — Documentation : règle d'affichage dans `docs/user/cli.md` et ligne du nom de projet dans le dossier `surfaces-publiques` ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 1.5 AUD-SEC-22 — Avertissements de `minos-engine` et de `minos-runtime-local` selon D6 : tests rouges, puis correction ; vérifier par les deux tests cités en traçabilité

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast` ; vérifier qu'il passe
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Restes de la tâche 2.4, au commit d'archivage : une ligne par exigence nouvelle dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, et la limite d'AUD-SEC-22 dans `docs/project/audits/2026-11-15/SUIVI.md`.
- Archiver le changement (`openspec archive neutraliser-les-valeurs-du-depot-affichees -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
