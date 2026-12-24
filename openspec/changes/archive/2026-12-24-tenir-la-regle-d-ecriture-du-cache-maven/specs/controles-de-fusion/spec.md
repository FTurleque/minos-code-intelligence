## ADDED Requirements

### Requirement: Seul le contrôle Verify de main écrit le cache Maven
Toute étape `actions/setup-java` à `cache: maven` SHALL porter `cache-read-only: true`, sauf celle du job `Verify` de `pr-ci.yml`, en lecture seule hors de `refs/heads/main`, et celle de `release-windows.yml`, nommée avec sa raison. Un workflow lancé par une pull request SHALL NOT employer `actions/cache` ni `actions/cache/save`. `check-workflow-pins.py` SHALL échouer sinon en nommant le fichier et la ligne.

#### Scenario: Lecture seule retirée
- **GIVEN** une copie où un workflow autre que `pr-ci.yml` et `release-windows.yml` perd `cache-read-only: true`, ou l'écrit `false`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow et la ligne

#### Scenario: Verify écrit depuis une pull request
- **GIVEN** une copie où l'étape de `Verify` porte `cache-read-only: false` ou une expression autre que `github.ref != 'refs/heads/main'`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme `pr-ci.yml`

#### Scenario: Cache enregistré par une pull request
- **GIVEN** un workflow déclenché par `pull_request` dont l'étape de repli emploie `actions/cache`, puis `actions/cache/save`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, et la même étape avec `actions/cache/restore` est acceptée

#### Scenario: Exception périmée
- **GIVEN** une copie où `release-windows.yml` n'a plus d'étape qui écrit le cache Maven
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme l'exception sans objet

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après le changement
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il se termine avec le code 0
