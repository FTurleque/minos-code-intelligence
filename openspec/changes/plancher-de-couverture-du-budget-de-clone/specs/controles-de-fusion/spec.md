## ADDED Requirements

### Requirement: Le budget d'un clone distant garde un plancher de couverture minimal
La classe `com/minos/integration/git/RemoteCloneBudget` SHALL être déclarée dans un scope JaCoCo et y porter un plancher de classe d'au moins 0,75 en lignes et 0,70 en branches. Un plancher absent, un plancher inférieur à l'un de ces minimums ou une classe retirée du scope MUST faire échouer l'auto-test du gate.

#### Scenario: Plancher retiré
- **GIVEN** une copie de la table des scopes où `RemoteCloneBudget` n'a plus de plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` juge cette copie
- **THEN** elle est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée de son scope
- **GIVEN** une copie de la table où la classe n'est plus ni dans les préfixes ni dans les planchers
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** une copie de la table où le plancher de la classe vaut 0,10 en lignes et en branches
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée pour chacun des deux compteurs
