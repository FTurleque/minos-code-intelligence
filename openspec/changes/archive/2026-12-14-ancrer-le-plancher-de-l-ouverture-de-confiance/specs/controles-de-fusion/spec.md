## ADDED Requirements

### Requirement: L'ouverture de confiance des dépôts analysés garde un plancher de couverture minimal
La classe `com/minos/integration/git/TrustedRepositoryOpening` SHALL être déclarée dans un scope JaCoCo et y porter un plancher de classe d'au moins 0,80 en lignes et 0,65 en branches, jugé sur chaque système où ce scope est jugé. Un plancher absent, un plancher inférieur à l'un de ces minimums ou une classe retirée du scope MUST faire échouer l'auto-test du gate.

#### Scenario: Plancher retiré
- **GIVEN** une copie de la table des scopes où `TrustedRepositoryOpening` n'a plus de plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` juge cette copie
- **THEN** elle est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée de son scope
- **GIVEN** une copie de la table où la classe n'est plus ni dans les préfixes ni dans les planchers de son scope
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** une copie de la table où le plancher de la classe vaut 0,10 en lignes et en branches
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée pour chacun des deux compteurs, message nommant le plancher et le minimum

#### Scenario: Table réelle
- **GIVEN** la table des scopes du dépôt
- **WHEN** le même auto-test est exécuté
- **THEN** il se termine avec le code 0
