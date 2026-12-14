# Spec Delta

## ADDED Requirements

### Requirement: Seul le type du JDK admis passe la liste fermée des supertypes
A11 SHALL lister dans `FACADE_SUPERTYPES` des noms qualifiés et comparer le nom que désigne chaque type implémenté : import simple, sinon type de premier niveau du paquet de la façade lu dans les sources de production du reactor, sinon `java.lang`. Un homonyme du module, du paquet ou importé SHALL être refusé sous son nom qualifié.

#### Scenario: Homonyme qualifié ou importé
- **GIVEN** l'auto-test de la façade, avec une interface `com.minos.application.other.AutoCloseable` à méthode `default` rendant un port du moteur, écrite qualifiée, importée, puis un type membre homonyme importé par `import static`
- **WHEN** `python scripts/architecture/test_check_module_boundaries_facade.py` est exécuté
- **THEN** chaque cas est refusé en A11, message nommant le type qualifié et `FACADE_SUPERTYPES`

#### Scenario: Homonyme du paquet
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable` et une interface `AutoCloseable` du paquet de la façade, déclarée tour à tour dans son fichier, dans un autre module, comme type secondaire d'un fichier voisin, puis dans le fichier de la façade
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé en A11, message nommant `com.minos.application.AutoCloseable`

#### Scenario: Paquet java masqué
- **GIVEN** l'auto-test de la façade, avec `implements java.lang.AutoCloseable` et un type `java` du paquet de la façade
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé en A11

#### Scenario: Type du JDK sous chacune de ses écritures
- **GIVEN** l'auto-test de la façade, avec `AutoCloseable`, `java.lang.AutoCloseable`, le nom coupé autour de ses points et `import java.lang.AutoCloseable;` devant un homonyme du paquet
- **AND** des homonymes d'un sous-paquet, des sources de test et un type membre d'un autre type
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est accepté

## MODIFIED Requirements

### Requirement: Les clauses de supertypes de la façade sont lues sans refus à tort
A11 SHALL ne reconnaître `extends`, `implements` et `permits` que comme mots entiers hors des arguments de type de la déclaration de `MinosApplication`, SHALL lire la section de paramètres de type qu'un blanc précède, SHALL comparer à `FACADE_SUPERTYPES` le nom qualifié que désigne le type implémenté, arguments de type retirés, SHALL ne pas compter un type de `permits` comme implémenté, et SHALL échouer, message `unbalanced`, sur un chevron fermant sans ouvrant.

#### Scenario: Joker borné dans un argument de type
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable, java.util.function.Supplier<java.util.List<? extends Number>>`
- **WHEN** `python scripts/architecture/test_check_module_boundaries_facade.py` est exécuté
- **THEN** avec la liste du dépôt, le cas est refusé en A11 pour le seul nom `java.util.function.Supplier`, sans message `MinosApplication extends`
- **AND** avec une liste qui contient `java.lang.AutoCloseable` et `java.util.function.Supplier`, le cas est accepté

#### Scenario: Interface générique
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable, Comparable<String>`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé en A11, message nommant `Comparable` sans son argument de type
- **AND** il est accepté quand la liste contient `java.lang.AutoCloseable` et `Comparable`
- **AND** `implements AutoCloseable, java.util.function.Function<String, Integer>` est refusé pour le seul nom `java.util.function.Function`, et accepté quand la liste le contient

#### Scenario: Blanc avant les paramètres de type
- **GIVEN** l'auto-test de la façade, avec `public final class MinosApplication <T extends Number> implements AutoCloseable`, le blanc étant tour à tour une espace, une fin de ligne et un commentaire
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est accepté

#### Scenario: Identificateur qui contient un mot-clé de clause
- **GIVEN** l'auto-test de la façade, avec tour à tour un type implémenté dont le nom finit par un mot-clé (`Reextends`, `Reimplements`, `Repermits`, `$extends`) ou commence par lui (`extendsApi`, `implementsApi`, `permitsApi`, `extends$`)
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé en A11 comme type absent de `FACADE_SUPERTYPES`, sous son nom entier et non comme clause
- **AND** il est accepté quand la liste contient ce nom

#### Scenario: Sous-classe permise
- **GIVEN** l'auto-test de la façade, avec `public sealed class MinosApplication implements AutoCloseable permits Sub`, `Sub` étant une classe du même module
- **WHEN** le même auto-test est exécuté avec la liste du dépôt
- **THEN** le cas est accepté

#### Scenario: Chevron fermant compensé plus loin
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable> Other<`, puis `implements AutoCloseable<String>> Other<`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du garde en A11, message contenant `unbalanced MinosApplication declaration`
