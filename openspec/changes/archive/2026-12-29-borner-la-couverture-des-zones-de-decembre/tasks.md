## 1. Mesure

- [x] 1.1 AUD-TST-30 : vérifier que `prouver-les-bornes-et-le-masque-des-sorties` et `prouver-la-lecture-du-compte-sous-windows` sont intégrés à la branche de campagne ; prendre les artefacts `pr-validation-Linux-1` et `pr-validation-Windows-1` du run vert 52184076518 (`main`, commit `010973bbd`, disponibles jusqu'au 2027-01-10), y lire `target/site/jacoco-aggregate/jacoco.xml` et consigner dans le design, par scope et par classe de la table, lignes et branches couvertes sur total ; vérifier que chaque préfixe désigne au moins une classe dans les deux rapports

## 2. Scopes des zones (controles-de-fusion › Les zones créées après la mesure de référence sont sous un scope nominatif)

- [x] 2.1 Rouge : ajouter à `ZONE_SCOPES` les trois scopes, avec `ArchitectureRulesReader` comme classe à plancher, et à `scripts/quality/jacoco_gate_self_test.py` les copies privées de chaque scope, nommé en toutes lettres, puis de ce plancher ; vérifier que `python scripts/quality/check-jacoco.py --self-test` échoue en nommant les trois scopes non déclarés
- [x] 2.2 Correction : déclarer les trois scopes, leurs planchers et celui d'`ArchitectureRulesReader` selon D1 et D4, mesure, run et date en commentaire ; vérifier que l'auto-test passe et que le gate passe sur les deux rapports de 1.1, chacun sur son système : celui de Windows sur le poste, celui de Linux dans WSL ou dans l'image `python:3.13-slim`, avec `--skip-scope m29-backend-routing` ; relever dans chaque `jacoco-gate.json` que les trois scopes sont `PASS` avec leur mesure

## 3. Planchers des classes de frontière (controles-de-fusion › Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal)

- [x] 3.1 Rouge : ajouter les quatre classes à `TRUST_BOUNDARY_MINIMUMS` et, dans l'auto-test, pour chacune d'elles nommée en toutes lettres, les copies à plancher retiré, à classe retirée et à plancher abaissé, plus un rapport synthétique où `IdentityMask` s'érode sous un scope vert ; vérifier que l'auto-test échoue en nommant les classes sans plancher
- [x] 3.2 Correction : ajouter `NetworkRemote` aux préfixes de `m25-remote-distributed-indexing` et les planchers de classe selon D3 et D4 ; vérifier que l'auto-test passe et mettre à jour son nombre de scénarios
- [x] 3.3 Preuve par mutation, sans commit : retirer tour à tour chaque scope ajouté à `SCOPES`, chaque classe à plancher de ses préfixes puis de `prefixMinimums`, et chaque entrée ajoutée à `ZONE_SCOPES` et à `TRUST_BOUNDARY_MINIMUMS` ; vérifier que l'auto-test rougit à chaque fois, et consigner la liste dans le design ; un préfixe sans plancher n'en fait pas partie (design, « Risques et compromis »)

## 4. Documentation

- [x] 4.1 Mettre à jour `docs/developer/quality-gates.md` (scopes, classes, date et run de la mesure) ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 4.2 Reporter la vue d'activité et les preuves dans `docs/architecture/diagrams/capacites/controles-de-fusion.md`, et le nombre de vues dans l'index des dossiers s'il change ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 5. Clôture

- [x] 5.1 Remplir la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 5.2 Rejouer les contrôles ciblés : l'auto-test du gate, `check-ci-wiring.py`, `check-single-execution.py`, `check-current-docs.py`, `check-capability-dossiers.py` et son auto-test, `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe. La série complète `python .claude/scripts/run_gates.py` est lancée par le pilote sur le résultat intégré
- [x] 5.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- `jacoco-gate.json` des deux jobs « Verify » : les trois scopes et les cinq classes sont `PASS`, avec leur mesure.
- Si un plancher échoue, le corriger par la mesure de ce run selon D4, sans descendre sous le minimum de `TRUST_BOUNDARY_MINIMUMS`.

## Workflow follow-up

- À l'archivage, ajouter au dossier `controles-de-fusion` la ligne de l'exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive borner-la-couverture-des-zones-de-decembre -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
