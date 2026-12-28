## 1. Script

- [ ] 1.1 Rouge : `scripts/release/test-offline-evidence.ps1`, sur le modèle de `test-release-signature.ps1`, un cas par scénario des deux exigences : verdict et code pour chaque situation, identité du paquet, chemins retirés (casse et barres mêlées), seconde preuve sans écrasement, dossier non inscriptible (un fichier à la place du dossier). Il lit aussi, par l'analyseur PowerShell, que `qualify-offline-install.ps1` appelle l'écriture avant d'afficher le succès et avant de supprimer le dossier jetable. Les fonctions reprises à l'identique (`Test-Case` et toute autre) sont déclarées dans `TWINS` de `scripts/quality/check-twin-script-functions.py`. Vérifier : le test échoue, `python scripts/quality/check-twin-script-functions.py` et `python scripts/quality/test_check_twin_script_functions.py` passent
- [ ] 1.2 Correction : `scripts/release/offline-evidence.ps1` et son emploi dans `qualify-offline-install.ps1`, paramètre `-EvidenceDirectory` compris. Câbler le test à côté de celui de la signature, dans le job des invariants et dans le job Windows (5.1). Vérifier : 1.1 passe avec 5.1 et 7 ; les deux appels se lisent dans `.github/workflows/pr-ci.yml` (`check-ci-wiring.py` ne voit pas un test `.ps1`) et le journal de la CI montre les deux exécutions. Mutations à tuer : preuve écrite dans le dossier jetable ; code 0 pour une répétition ; succès affiché avant l'écriture ; dossier jetable supprimé après une répétition en échec
- [ ] 1.3 Preuve : une répétition réelle `-AllowOnline` sous Windows PowerShell 5.1 sur un ZIP complet. Vérifier : code 3, dossier jetable supprimé, preuve `REHEARSAL` dont le SHA-256 égale `Get-FileHash` du ZIP, aucun chemin du poste. Sans `-AllowOnline` et réseau joignable : code 2, aucun fichier

## 2. Documentation

- [ ] 2.1 Corriger la ligne TypeScript de `docs/user/production-installation.md` (D5), la section de `docs/developer/quality-gates.md` (codes, emplacement, BE-0065), le point 4 du skill `minos-release-promotion` et la ligne de la feuille de route, qui renvoie à BE-0065 et se limite à scip-typescript. Vérifier : aucune page n'affirme le critère rempli sans date ni version ; `python .claude/scripts/run_gates.py --fast`
- [ ] 2.2 Reporter les deux vues et les deux exigences au dossier `chaine-de-livraison.md`. Vérifier : `python scripts/docs/check-capability-dossiers.py`

## 3. Essai réel

- [ ] 3.1 **(manuelle)** Propriétaire : carte réseau désactivée, `scripts\release\qualify-offline-install.ps1 -Package <ZIP complet de la version>` sous Windows PowerShell 5.1, puis réactiver la carte et transmettre la preuve. Vérifier : verdict lu dans le fichier
- [ ] 3.2 Consigner le résultat dans `STATUS.md` (version, SHA-256, date, verdict) et ajuster la page d'installation : « prouvé » après un `PASS`, l'échec décrit sinon. Vérifier : le SHA-256 est celui de la somme publiée ou du ZIP essayé

## 4. Clôture

- [ ] 4.1 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque cas cité a été exécuté en 5.1 et en 7
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier et `openspec validate --all --strict`. Vérifier : tout passe
- [ ] 4.3 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste

## Workflow follow-up

- Le groupe 3 attend le propriétaire ; les groupes 1 et 2 peuvent être fusionnés avant lui.
- Archiver par `openspec archive conserver-la-preuve-d-installation-hors-ligne -y`, puis vérifier la section `## Documentation liée` de la spec.
