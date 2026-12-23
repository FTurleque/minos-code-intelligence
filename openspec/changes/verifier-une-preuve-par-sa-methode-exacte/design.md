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

[Existant vérifié] Refait par le gate corrigé au commit `8716a0853`, avant correction des dossiers : 22 citations refusées, mêmes dossiers
et mêmes nombres que la mesure lexicale. Les tests déplacés pendant le sprint n'ont rien changé à ce compte.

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

[Existant vérifié] Les 22 citations sont corrigées et aucun état n'est abaissé : chaque ligne a un test qui la prouve.

- Quand l'exigence vaut pour plusieurs classes, chacune est citée : Bash et PowerShell pour `garde-fous-d-agent` ;
  les règles A2, A10, R1 et l'isolation du stockage pour trois lignes de `frontieres-de-modules`.
- Deux lignes de `stockage-prive-et-secrets` reçoivent aussi les tests de leurs autres scénarios : le nom tronqué,
  une fois complété, n'en prouvait qu'un (URL PostgreSQL), ou qu'un des deux scripts (ACL du secret).

### D4 — Choix pris à la réalisation

[Existant vérifié] Un nom de niveau fichier défini aussi par une classe est refusé sans classe et ne peut pas être qualifié :
renommer l'un des deux. Aucun cas dans le dépôt. Un constructeur est la définition de sa classe. Ce qu'un corps de
méthode ou un initialiseur déclare n'est pas une définition citable. Un titre de test JavaScript répété est refusé.

## Qualification des capacités

Le gate prouve l'existence d'une définition unique, non la pertinence de la preuve ; la docstring l'écrit.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py` et le gate sur le dépôt ; suppression d'un homonyme sur une copie : refus.

- Rouge : les 12 tests ajoutés sur le contrôle d'origine, 46 échecs (sous-cas compris) ; vert après correction, 40 tests.
- Lecture Java comparée à une recherche indépendante de 13 048 méthodes de classe de premier niveau du dépôt : aucune manquante.
- Copie du dépôt : intacte, code 0 ; sans `GradleMentionTest.test_a_missing_document_is_refused`, code 1 ; sans l'homonyme de
  `MavenMentionTest`, non cité, code 0.
- `python .claude/scripts/run_gates.py --fast` est joué ici. La suite complète `run_gates.py` (plus de 10 minutes) ne l'est pas :
  le pilote la rejoue.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| controles-de-fusion › Une preuve de dossier désigne une définition unique | Nom tronqué | D1 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_truncated_name_is_refused` |
| idem | Nom présent dans un commentaire seulement | D1 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_name_in_a_comment_or_a_literal_is_refused` |
| idem | Homonyme non qualifié | D2 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_homonym_without_its_class_is_refused_by_naming_the_classes` |
| idem | Homonyme qualifié | D2 | 1.1, 1.2 | `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_homonym_with_its_class_is_accepted`, `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_qualified_name_is_refused_once_its_class_loses_the_method` |
| idem | Dépôt réel | D3 | 2.1 | `python scripts/docs/check-capability-dossiers.py` sur le dépôt : code 0, 23 dossiers pour 23 capacités |

## Questions ouvertes

Aucune.
