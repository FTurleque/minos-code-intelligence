# Design

**Profil :** court, seuls des auto-tests changent ; aucun gate, script ni workflow n'est modifié.

## Contexte

Constat AUD-TST-31 de l'audit `docs/project/audits/2026-11-15/`, relevé le 2026-12-27. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Mutations jouées une par une sur une copie, sous Windows, le 2026-12-28.

| Mutation | Fichier | Auto-test actuel |
|---|---|---|
| `!` retiré des débuts de valeur illisibles | `scripts/quality/check-workflow-pins.py:714` | vert |
| commentaire placé avant la valeur non sauté | `scripts/quality/check-workflow-pins.py:712-713` | vert |
| expression non fermée lue comme vide | `scripts/quality/check-workflow-pins.py:720` | vert |
| `-v` retiré avant `run` | `scripts/dev/start-test-postgres.sh:101` | vert |
| témoin : `_value_secrets` ne rend rien | `scripts/quality/check-workflow-pins.py:723` | rouge |
| témoin : `-v` retiré de `--stop` | `scripts/dev/start-test-postgres.sh:75` | rouge |
| témoin : `-v` retiré de `Remove-TestContainer` | `scripts/dev/start-test-postgres.ps1:68` | rouge |

Entrées essayées : avec `!!binary x`, `*token` ou un caractère échappé après un commentaire, et `"${{ secrets.SONAR_TOKEN"`, le gate intact rend une
violation chacune ; la mutation correspondante, et elle seule, rend zéro.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La suppression du volume avant un démarrage n'est écrite dans aucune exigence | `scripts/dev/start-test-postgres.sh:101` | `persistance-snapshots` › Le script local démarre le conteneur de test épinglé | phrase ajoutée |

## Exigences couvertes

`controles-de-fusion` › Toute référence au contexte secrets compte comme un secret reçu par l'étape : D1.
`persistance-snapshots` › Le script local démarre le conteneur de test épinglé : D2.

## Sections non applicables

Objectifs, responsabilités, domaine, traitements, états, contrats, persistance, transactions, sécurité, erreurs, observabilité,
performance, compatibilité : non applicables, aucun comportement exécutable ne change.

## Diagrammes

Non applicable : profil court, aucune décision ni aucun composant ne change ; les vues des dossiers restent exactes.

## Décisions

- **D1.** [Proposition] Ajouter les entrées à `test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step`, qui joue déjà chaque valeur dans `env:` et `with:` et vérifie que la même étape, seule dans son job, passe. Choisir des entrées qu'une seule règle reconnaît : une étiquette suivie d'une expression visible serait refusée même sans la règle de l'étiquette. L'alias et le caractère échappé sont déjà joués sans commentaire, pas après un commentaire.
- **D2.** [Proposition] Ajouter le cas à la classe commune `Contract` : il vaut pour les deux variantes. L'assertion porte sur l'ordre des appels, pas seulement sur leur présence : l'appel après un conteneur malade a les mêmes arguments. `PowerShellScriptTest.run_script` vide le journal de la doublure avant chaque exécutable : garder les appels par exécutable, sinon seul le dernier PowerShell serait vérifié.

## Qualification des capacités

Inchangée : comportements déjà qualifiés, mieux prouvés.

## Risques et compromis

Le cas PowerShell ne tourne que si un PowerShell est présent ; un saut n'est pas une preuve et se lit dans le journal du job.

## Vérification

Les deux auto-tests, puis les quatre mutations rejouées sur copie, plus le retrait de l'appel `Remove-TestContainer` qui précède
`run` (`scripts/dev/start-test-postgres.ps1:89`), non essayé à ce jour.

## Documentation durable à mettre à jour

Lignes de traçabilité des dossiers `controles-de-fusion` et `persistance-snapshots`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Toute référence au contexte secrets compte comme un secret reçu par l'étape | Valeur que le gate ne lit pas | D1 | 1.1, 1.2 | à écrire : cas ajoutés à `test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step` |
| même exigence | Autre écriture d'une référence ; Étape sans secret ; Jeton d'analyse sous une autre écriture | inchangé | — | `scripts/quality/test_check_workflow_pins.py`, tests existants |
| `persistance-snapshots` › Le script local démarre le conteneur de test épinglé | Conteneur d'un démarrage précédent | D2 | 2.1, 2.2 | à écrire : cas de `Contract` |
| même exigence | Démarrage nominal ; Image non épinglée | inchangé | — | `scripts/dev/test_start_test_postgres.py`, tests existants |

## Questions ouvertes

Aucune.
