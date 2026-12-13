# Design

## Contexte

Motivation : voir `proposal.md`. Changement d'outillage de test, design réduit. La direction des dépendances (ARCH-0068) est sans objet : l'aide vit dans le test-jar de `minos-engine`, déjà dépendance de test des deux autres modules.

## État vérifié au HEAD

Commit `0b829679` (`origin/main`).

| Fait | Preuve |
|---|---|
| L'aide booléenne rend `false` sur tout échec, le test retourne | `minos-engine/src/test/java/com/minos/io/BoundedFileLeaseSymlinkTest.java:22`, `:38-45` |
| Variante par `catch` | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/MinosApplicationTest.java:136-140` |
| Le gate ne cherchait pas les gardes de capacité | docstring de `scripts/quality/check-test-platform-guards.py` avant ce changement |

Écart avec le suivi : il compte 34 sites dans `minos-engine` et `minos-storage` ; huit variantes s'y ajoutent, dont trois dans `minos-bootstrap`.

## Décisions

**D1 — Saut réservé à Windows.** [Décision] Seul Windows exige un privilège pour créer un lien symbolique. Partout ailleurs, un refus est un défaut de l'environnement de test et le fait échouer. Le message système n'est pas lu (il est traduit).

**D2 — Une erreur de fixture n'est jamais un saut.** [Décision] `FileAlreadyExistsException` et `NoSuchFileException` échouent aussi sous Windows.

**D3 — Étendre le gate existant.** [Décision] `check-test-platform-guards.py` lit déjà toutes les sources de test ; la règle est lexicale : appel nié d'une aide dont le nom contient `Link`, ou `catch` d'une création de lien finissant par `return;` sans saut. Une aide nommée autrement lui échappe.

## Vérification

`check-test-platform-guards.py` (42 refus avant correctif, 0 après) et `--self-test` ; `TestSymbolicLinksTest` couvre les deux systèmes par injection ; tests des trois modules par `mvnw.cmd`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Un test sans lien symbolique est sauté ou en échec, jamais réussi | État du dépôt | D3 | 1.1, 1.3 | exécution du gate |
| idem | Garde par aide | D3 | 1.1 | cas « link helper guard » |
| idem | Retour dans un catch | D3 | 1.1 | cas « return in the catch of a link creation » |
| idem | Refus sous Windows et ailleurs | D1, D2 | 1.2 | `TestSymbolicLinksTest` |

## Questions ouvertes

Aucune.
