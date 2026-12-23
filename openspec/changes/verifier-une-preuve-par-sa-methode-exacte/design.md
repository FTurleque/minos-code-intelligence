## Contexte

Constat AUD-QUA-27 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Dossier | Citations à corriger |
|---|---|
| `garde-fous-d-agent` | 12 homonymes de `test_guard_bash_hook.py` |
| `frontieres-de-modules` | 4 homonymes |
| `socle-d-execution` | 2 homonymes (`test_a_missing_document_is_refused`, défini par trois classes) |
| `stockage-prive-et-secrets` | 3 noms non définis |
| `controle-tenant-heberge` | 1 nom non défini |

Les preuves citent des fichiers `.java` (843), `.py` (529) et `.mjs` (22).

## Décisions

### D1 — Une définition, pas une occurrence

[Proposition] Python : lecture par `ast` (fonctions, classes, affectations). Java et Kotlin : déclaration lue hors
commentaires et littéraux. JavaScript : fonction, constante ou titre de test déclaré. Une extension inconnue garde
la recherche, bornée au mot entier.

### D2 — `Classe.méthode` lève un homonyme

[Proposition] Un nom défini plus d'une fois sans classe est refusé, le message listant les classes. Des surcharges Java
d'une même classe comptent pour une définition. Une classe de base et sa sous-classe se citent par la classe qui porte la preuve voulue.

### D3 — Corriger les dossiers dans le même changement

[Proposition] Chaque citation refusée est remplacée par le test qui prouve la ligne, relu dans le fichier. Si aucun ne
la prouve, l'état de la ligne est abaissé : jamais un nom choisi pour satisfaire le gate.

## Qualification des capacités

Le gate prouve l'existence d'une définition unique, non la pertinence de la preuve ; la docstring l'écrit.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py` et le gate sur le dépôt ; suppression d'un homonyme sur une copie : refus.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Une preuve de dossier désigne une définition unique | Nom tronqué | D1 | 1.1, 1.2 | à compléter |
| idem | Nom présent dans un commentaire seulement | D1 | 1.1, 1.2 | à compléter |
| idem | Homonyme non qualifié | D2 | 1.1, 1.2 | à compléter |
| idem | Homonyme qualifié | D2 | 1.1, 1.2 | à compléter |
| idem | Dépôt réel | D3 | 2.1 | à compléter |

## Questions ouvertes

Aucune.
