## 1. Script

- [x] 1.1 Rouge : `scripts/release/test-offline-evidence.ps1`, sur le modèle de `test-release-signature.ps1`, un cas par scénario des deux exigences : verdict et code pour chaque situation, identité du paquet, chemins retirés (casse et barres mêlées), seconde preuve sans écrasement, dossier non inscriptible (un fichier à la place du dossier), dossier jetable impossible à créer. Il lit aussi, par l'analyseur PowerShell, que `qualify-offline-install.ps1` appelle l'écriture avant d'afficher le succès et avant de supprimer le dossier jetable, et que la création de ce dossier et l'ouverture du port témoin sont dans le `try`. Les fonctions reprises à l'identique (`Test-Case` et toute autre) sont déclarées dans `TWINS` de `scripts/quality/check-twin-script-functions.py`. Vérifier : le test échoue, `python scripts/quality/check-twin-script-functions.py` et `python scripts/quality/test_check_twin_script_functions.py` passent
- [x] 1.2 Correction : `scripts/release/offline-evidence.ps1` et son emploi dans `qualify-offline-install.ps1`, paramètre `-EvidenceDirectory` compris. Élargir le `try` à la création du dossier jetable et à l'ouverture du port témoin (`:121-132` au relevé), et rendre le `finally` sûr quand le port n'a pas été ouvert. Câbler le test à côté de celui de la signature, dans le job des invariants et dans le job Windows (5.1). Vérifier : 1.1 passe avec 5.1 et 7 ; les deux appels se lisent dans `.github/workflows/pr-ci.yml` (`check-ci-wiring.py` ne voit pas un test `.ps1`). Mutations à tuer : preuve écrite dans le dossier jetable ; code 0 pour une répétition ; succès affiché avant l'écriture ; dossier jetable supprimé après une répétition en échec ; création du dossier remise hors du `try`
- [x] 1.3 Preuve : si un ZIP Windows complet est présent sur le poste, une répétition réelle `-AllowOnline` sous Windows PowerShell 5.1. Vérifier : code 3, dossier jetable supprimé, preuve `REHEARSAL` dont le SHA-256 égale `Get-FileHash` du ZIP, aucun chemin du poste ; sans `-AllowOnline` et réseau joignable : code 2, aucun fichier. Sans ZIP, écrire dans le design « répétition réelle non faite » : `test-offline-evidence.ps1` prouve alors seul les fonctions

## 2. Documentation

- [x] 2.1 Corriger la ligne TypeScript de `docs/user/production-installation.md` (D5), la section de `docs/developer/quality-gates.md` (codes, emplacement, BE-0065), le point 4 du skill `minos-release-promotion` et la ligne de la feuille de route, qui renvoie à BE-0065 et se limite à scip-typescript. Vérifier : aucune page n'affirme le critère rempli sans date ni version ; `python .claude/scripts/run_gates.py --fast`
- [x] 2.2 Reporter les deux vues et les deux exigences au dossier `chaine-de-livraison.md`. Vérifier : `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque cas cité a été exécuté en 5.1 et en 7
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict`. Vérifier : tout passe
- [x] 3.3 Lister les documents à mettre à jour avant l'archivage ; `STATUS.md` et `ROADMAP.md` disent « outil prêt, essai hors ligne à faire ». Vérifier : chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- Le journal de la CI montre `test-offline-evidence.ps1` sous PowerShell 7 (invariants) et sous Windows PowerShell 5.1.
- Propriétaire : carte réseau désactivée, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts\release\qualify-offline-install.ps1 -Package <ZIP complet>`, puis `$LASTEXITCODE`, puis carte réactivée ; une interruption par Ctrl+C ne laisse pas de preuve ; le verdict est lu dans la preuve.
- Après cet essai : consigner dans `STATUS.md` version, SHA-256, date et verdict, et ajuster `docs/user/production-installation.md` (« prouvé » après un `PASS`, l'échec décrit sinon). Le SHA-256 est celui de la somme publiée ou du ZIP essayé.

## Workflow follow-up

- Archiver par `openspec archive conserver-la-preuve-d-installation-hors-ligne -y`, puis vérifier la section `## Documentation liée` de la spec.
