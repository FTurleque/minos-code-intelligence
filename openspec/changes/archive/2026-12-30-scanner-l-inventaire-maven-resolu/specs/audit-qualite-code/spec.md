## ADDED Requirements

### Requirement: Les dépendances Maven résolues sont analysées à chaque pull request
Sur chaque pull request, le job `verify` SHALL écrire l'inventaire CycloneDX des dépendances résolues par Maven,
portée de test comprise, et le faire analyser par OSV-Scanner : un avis SHALL faire échouer le job. Un inventaire
absent, illisible ou sans composant tiers versionné SHALL le faire échouer avant l'analyse. Un workflow qui omet ces
étapes SHALL être refusé.

#### Scenario: Dépendance transitive vulnérable
- **GIVEN** un module dont une dépendance transitive porte un avis
- **WHEN** le job `verify` analyse l'inventaire
- **THEN** le job échoue

#### Scenario: Inventaire sans rien à juger
- **GIVEN** un inventaire absent, illisible ou réduit aux modules `com.minos`
- **WHEN** le garde de l'inventaire s'exécute
- **THEN** il échoue

#### Scenario: Workflow sans l'analyse
- **GIVEN** un workflow auquel manque l'écriture, le garde ou l'analyse de l'inventaire
- **WHEN** `check-ci-wiring.py` s'exécute
- **THEN** il échoue et nomme la partie manquante
