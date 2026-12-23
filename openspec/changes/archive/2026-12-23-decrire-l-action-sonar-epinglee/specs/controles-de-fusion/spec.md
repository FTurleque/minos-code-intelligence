## ADDED Requirements

### Requirement: La relecture écrite porte sur l'action qui reçoit le jeton d'analyse
`docs/developer/supply-chain.md` SHALL écrire, dans la section du jeton SonarCloud, le commit et la version de l'action qui reçoit `SONAR_TOKEN` dans `pr-ci.yml`. `check-workflow-pins.py` SHALL échouer en nommant les deux fichiers si le commit ou la version diffère, si la section manque ou si le workflow n'écrit pas la version à côté du commit.

#### Scenario: Action montée sans relecture
- **GIVEN** une copie où le workflow épingle un autre commit que celui de la page
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme `pr-ci.yml`, `supply-chain.md` et les deux commits

#### Scenario: Version fausse à côté du bon commit
- **GIVEN** une copie où le commentaire de version du workflow ne correspond pas à celle de la page
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Section absente
- **GIVEN** une copie de la page sans la section du jeton SonarCloud
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après réécriture du paragraphe
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il se termine avec le code 0
