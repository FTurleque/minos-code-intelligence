# Design

## Contexte

`scripts/architecture/module_boundary_facade.py` lit la clause `implements` de `MinosApplication` et la compare à la liste fermée `FACADE_SUPERTYPES`, parce qu'il ne lit pas les membres d'un supertype. Au commit `0b8296793`, chaque type écrit était réduit à son dernier segment : tout homonyme de `AutoCloseable` passait. Motivation : voir `proposal.md`.

## Décisions

### D1 — Comparer le nom désigné, liste en noms qualifiés

[Décision] `denoted_supertype` applique l'ordre de Java aux noms de la déclaration : un import simple l'emporte sur un type du paquet, qui masque `java.lang`. La même règle vaut pour le premier segment d'un nom qualifié (un type nommé `java` masque le paquet). Un nom sans import ni type du paquet n'est complété en `java.lang.<nom>` que si la liste le contient.

Écarté : refuser toute écriture autre que `AutoCloseable` et `java.lang.AutoCloseable` sans résolution, car l'écriture simple est justement celle qu'un homonyme détourne. Écarté : lire les jokers, qui rendent le nom ambigu avec `java.lang` et ne compilent pas.

### D2 — Où chercher un type du paquet

[Décision] Tous les `*/src/main/java/com/minos/application/*.java` du reactor, sous-paquets exclus, déclarations de premier niveau (secondaires comprises, fichier de la façade compris). Les sources de test et les types membres ne masquent rien dans la déclaration.

### D3 — ARCH-0087

[Proposition] ARCH-0087 est accepté : sa décision et sa ligne de contrôle restent vraies et ne sont pas réécrites. Compléter seulement « Mise en œuvre » par :

> - Règle A11, supertypes de la façade : changement OpenSpec `comparer-les-supertypes-de-la-facade-par-nom-qualifie` (réserve d'AUD-ARC-20) ; les interfaces de `FACADE_SUPERTYPES` sont comparées par le nom qualifié que désigne le type écrit (`java.lang.AutoCloseable`), un homonyme du module, du paquet ou importé est refusé.

## Vérification

- `python scripts/architecture/test_check_module_boundaries_facade.py` : rouge avant le correctif (24 échecs, cas de refus seuls), vert après.
- Mutations de contrôle du garde, une par une : nom simple, import ignoré, type du paquet ignoré, ordre import et paquet inversé, module applicatif seul, sources de test lues, sous-paquets lus, types membres lus, nom de fichier seul, `java.lang` implicite retiré. Les dix sont tuées.
- `python scripts/architecture/check-module-boundaries.py` sur le dépôt, les six auto-tests du garde, `run_gates.py --fast`, `openspec validate --all --strict`.
- Non joué : Linux.

## Traçabilité

Tests de `MinosApplicationDeclarationRuleTest` (`scripts/architecture/test_check_module_boundaries_facade.py`).

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| frontieres-de-modules › Seul le type du JDK admis passe la liste fermée des supertypes | Homonyme qualifié ou importé | D1 | 1.1, 1.2 | `test_a_qualified_or_imported_homonym_of_the_jdk_interface_is_refused` |
| idem | Homonyme du paquet | D2 | 1.1, 1.2 | `test_a_same_package_homonym_of_the_jdk_interface_is_refused`, `test_a_homonym_declared_beside_the_facade_in_its_file_is_refused` |
| idem | Paquet `java` masqué | D1 | 1.1, 1.2 | `test_a_qualified_jdk_name_shadowed_by_a_type_named_java_is_refused` |
| idem | Type du JDK sous chacune de ses écritures | D1, D2 | 1.1, 1.2 | `test_the_jdk_interface_is_accepted_however_it_is_written`, `test_a_single_import_of_the_jdk_interface_wins_over_a_same_package_homonym` |
| frontieres-de-modules › Les clauses de supertypes de la façade sont lues sans refus à tort | Joker borné, interface générique | D1 | 1.2 | `test_a_wildcard_bound_of_a_type_argument_is_no_extends_clause`, `test_an_implemented_generic_interface_is_read_without_its_type_arguments` |
| idem | Blanc, identificateur, sous-classe permise, chevron | inchangé | 1.2 | cas existants de la même classe |
