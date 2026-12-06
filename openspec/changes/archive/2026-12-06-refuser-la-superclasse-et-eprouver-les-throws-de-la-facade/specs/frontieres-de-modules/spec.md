## ADDED Requirements

### Requirement: La façade n'hérite d'aucune classe et n'implémente que des interfaces listées
A11 SHALL refuser toute clause `extends` dans la déclaration de `MinosApplication`, paramètres de type exclus, et tout type de `implements` absent de `FACADE_SUPERTYPES`, liste fermée qui ne fait que se resserrer. Une entrée de la liste que la déclaration n'utilise pas SHALL faire échouer le garde. `permits` reste lu par la règle des types du moteur.

#### Scenario: Superclasse de la façade
- **GIVEN** l'auto-test de la façade, avec `public final class MinosApplication extends BaseFacade implements AutoCloseable` et une classe `BaseFacade` du même module dont une méthode publique rend un type de `minos-engine`
- **WHEN** `python scripts/architecture/test_check_module_boundaries_facade.py` est exécuté
- **THEN** le cas est refusé en A11, message nommant `extends BaseFacade`
- **AND** `public final class MinosApplication<T extends Comparable<T>> implements AutoCloseable` est accepté

#### Scenario: Interface hors de la liste
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable, FacadeApi`, `FacadeApi` étant une interface du même module
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé en A11, message nommant `FacadeApi` et `FACADE_SUPERTYPES`

#### Scenario: Entrée inutilisée de la liste
- **GIVEN** l'auto-test de la façade, avec `public final class MinosApplication {` sans `implements` et la liste du dépôt
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'échec du garde, message nommant l'entrée `AutoCloseable` inutilisée

#### Scenario: Façade au HEAD
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: Les clauses `throws` de la façade sont lues en entier
A11 SHALL refuser une clause `throws` d'un membre public de `MinosApplication` qui nomme `MinosApplicationComposer`, SHALL nommer chaque type du moteur d'une clause qui en cite plusieurs, SHALL lire une signature terminée par `;`, et SHALL échouer, message nommant la signature déséquilibrée, sur une fin de signature dont les parenthèses ne se referment pas ou qui n'a ni `{` ni `;`.

#### Scenario: Racine de composition et types multiples
- **GIVEN** l'auto-test de la façade, avec `public void a() throws MinosApplicationComposer {}`, puis `public void b() throws IndexingFailure, CommitUncertainException {}`, les deux types écrits dans l'arbre temporaire du moteur
- **WHEN** `python scripts/architecture/test_check_module_boundaries_facade.py` est exécuté
- **THEN** le premier cas est refusé en A11, message nommant `MinosApplicationComposer`
- **AND** le second rend deux problèmes, un par type du moteur

#### Scenario: Signature sans corps
- **GIVEN** l'auto-test de la façade, avec `public native void c() throws IndexingFailure;` comme dernier membre, sans corps de méthode après lui
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé en A11, message nommant `MinosApplication.c`

#### Scenario: Signature illisible
- **GIVEN** l'auto-test de la façade, avec une méthode publique dont la liste de paramètres est lue mais dont la fin de signature ne referme pas ses parenthèses, puis une méthode publique `throws java.io.IOException` sans `{` ni `;` en fin de fichier
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du garde en A11, message contenant `unbalanced`
