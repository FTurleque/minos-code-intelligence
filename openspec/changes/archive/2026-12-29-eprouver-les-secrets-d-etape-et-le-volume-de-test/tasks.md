# Tasks

Le code est déjà correct : le rouge s'obtient par la mutation, sur une copie de l'arbre, jamais dans l'arbre.

## 1. Lecture des secrets d'une étape (AUD-TST-31, point 3)

- [x] 1.1 Ajouter à `scripts/quality/test_check_workflow_pins.py` (`test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step`) une valeur à étiquette sans expression visible, un alias puis un caractère échappé, chacun après une ligne de commentaire, et une expression entre guillemets non fermée (`controles-de-fusion` › Toute référence au contexte secrets compte comme un secret reçu par l'étape) ; vérifier que l'auto-test passe sur le gate intact
- [x] 1.2 Preuve : sur copie, retirer `!` des débuts de valeur, retirer la boucle qui saute un commentaire, puis lire une expression non fermée comme vide ; vérifier que chaque mutation fait échouer l'auto-test sur les seules entrées qui lui correspondent (les deux entrées à commentaire pour la deuxième)
- [x] 1.3 Compléter la ligne de l'exigence dans `docs/architecture/diagrams/capacites/controles-de-fusion.md` si sa preuve change ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 2. Volume de la base de test (AUD-TST-31, point 4)

- [x] 2.1 Dans `scripts/dev/test_start_test_postgres.py`, garder les appels enregistrés de chaque exécutable (`PowerShellScriptTest.run_script` vide le journal avant chaque PowerShell), puis ajouter à la classe `Contract` un cas qui, pour chacun, vérifie que `rm -f -v minos-test-postgres` précède `run` (`persistance-snapshots` › Le script local démarre le conteneur de test épinglé) ; vérifier qu'il passe pour le shell et pour chaque PowerShell présent
- [x] 2.2 Preuve : sur copie, retirer `-v` de l'appel qui précède `run` dans `scripts/dev/start-test-postgres.sh`, puis l'appel `Remove-TestContainer` qui précède `run` dans `scripts/dev/start-test-postgres.ps1` ; vérifier que chaque mutation fait échouer le nouveau cas
- [x] 2.3 Ajouter le test à la ligne de l'exigence dans `docs/architecture/diagrams/capacites/persistance-snapshots.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design, cas sautés compris, avec le système de chaque exécution
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 3.3 Consigner le résultat dans design.md

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Suivi de l'audit : résultat écrit une fois en fin de campagne.

## Workflow follow-up

- À l'archivage, recopier les blocs depuis la spec courante si un autre changement les a modifiés entre-temps ; `lire-l-etendue-d-une-declaration` touche `persistance-snapshots` par d'autres exigences.
