## ADDED Requirements

### Requirement: La déclaration de la façade et ses clauses `throws` ne contournent pas A11
A11 SHALL lire la déclaration de `MinosApplication` jusqu'au corps de la classe et la fin de signature de chacun de ses constructeurs et méthodes publics. Un type de `minos-engine` ou `MinosApplicationComposer` nommé dans un paramètre de type, une borne, `extends`, `implements`, `permits` ou `throws` SHALL faire échouer le garde, qui nomme l'endroit et le type. Une déclaration de classe introuvable SHALL le faire échouer.

#### Scenario: Type du moteur dans la déclaration de la classe
- **GIVEN** l'auto-test de la façade, avec tour à tour un paramètre de type borné par `ProjectRegistry`, `extends ProjectRegistry`, `implements AutoCloseable, ProjectRegistry` et `permits ProjectRegistry`, le type écrit importé, qualifié, coupé autour de ses points ou avec un échappement Unicode
- **WHEN** `python scripts/architecture/test_check_module_boundaries_facade.py` est exécuté
- **THEN** chaque variante est refusée en A11, message nommant la déclaration de `MinosApplication` et `registry.ProjectRegistry`

#### Scenario: Type du moteur dans une clause throws
- **GIVEN** l'auto-test de la façade, avec une méthode d'instance, une méthode statique, un constructeur et une méthode à crochets après les paramètres, chacun déclarant `throws` d'un type de `com.minos.io`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque variante est refusée en A11, message nommant la méthode et le type du moteur

#### Scenario: Racine de composition dans la déclaration
- **GIVEN** l'auto-test de la façade, avec `implements java.util.function.Supplier<MinosApplicationComposer>`
- **WHEN** le même auto-test est exécuté
- **THEN** la déclaration est refusée en A11, message nommant `MinosApplicationComposer`

#### Scenario: Déclaration et clauses sans type du moteur
- **GIVEN** l'auto-test de la façade, avec `implements AutoCloseable`, `public void close() throws java.io.IOException`, et un `Builder` dont une méthode déclare `throws` d'un type du moteur
- **WHEN** le même auto-test est exécuté
- **THEN** la règle réussit

#### Scenario: Déclaration de classe introuvable
- **GIVEN** l'auto-test de la façade, avec une source `MinosApplication.java` qui ne déclare pas `class MinosApplication`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'échec du garde en A11, message disant que la déclaration est introuvable

#### Scenario: Façade au HEAD
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
