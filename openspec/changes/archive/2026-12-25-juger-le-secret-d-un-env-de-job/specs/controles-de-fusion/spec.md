## ADDED Requirements

### Requirement: Un env de job ou de workflow ne référence que l'identifiant Docker Hub
Dans un workflow déclenché par `pull_request`, un `env:` de job ou de workflow SHALL NOT référencer d'autre secret que `secrets.DOCKERHUB_USERNAME`, sous la variable `DOCKERHUB_USERNAME`. Une ligne d'un tel `env:` que `check-workflow-pins.py` ne lit pas comme une entrée simple SHALL être refusée. Le refus SHALL nommer le workflow et la ligne.

#### Scenario: Jeton sous le nom autorisé
- **GIVEN** un workflow `pull_request` dont un job déclare `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow et la ligne

#### Scenario: Identifiant sous un autre nom
- **GIVEN** un job qui déclare `AUTRE: ${{ secrets.DOCKERHUB_USERNAME }}`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Ligne illisible après l'identifiant
- **GIVEN** une ligne `DOCKERHUB_USERNAME` conforme suivie d'une clé à point, à espace, échappée ou complexe, ou une valeur multi-ligne, qui référence `secrets.SONAR_TOKEN`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée

#### Scenario: Dépôt conforme
- **GIVEN** les workflows du dépôt, dont chaque `env:` de job à secret porte `DOCKERHUB_USERNAME: ${{ secrets.DOCKERHUB_USERNAME }}`
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il réussit

### Requirement: L'env d'un conteneur ou d'un service de job suit la règle de l'env de job
Dans un workflow déclenché par `pull_request`, l'`env:` de `container:` et de chaque service de `services:` SHALL NOT référencer d'autre secret que `secrets.DOCKERHUB_USERNAME`, sous la variable `DOCKERHUB_USERNAME`. Leurs `credentials:` MAY référencer un secret. Un `container:`, un service, un `env:` ou des `credentials:` que `check-workflow-pins.py` ne lit pas SHALL être refusés.

#### Scenario: Jeton dans l'env d'un conteneur ou d'un service
- **GIVEN** un job dont le conteneur, ou un service, déclare dans son `env:` une variable qui référence `secrets.SONAR_TOKEN`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow, la ligne et le conteneur ou le service

#### Scenario: Identifiants de registre d'un conteneur
- **GIVEN** un job dont le conteneur, ou un service, déclare des `credentials:` en bloc d'entrées simples qui référencent un secret
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'absence de refus

#### Scenario: Conteneur ou service illisible
- **GIVEN** un `container:` ou un service écrit en ligne, tenu par une expression ou par un alias
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée

### Requirement: Toute référence au contexte secrets compte comme un secret reçu par l'étape
Dans un workflow déclenché par `pull_request`, une étape reçoit un secret dès qu'une expression de l'étape référence le contexte `secrets`, quelle que soit l'écriture, sur une ou plusieurs lignes, `with:` de `docker/login-action` excepté. Une valeur d'`env:` ou de `with:` que `check-workflow-pins.py` ne lit pas SHALL compter comme un secret. Une référence sans nom lisible SHALL compter comme `SONAR_TOKEN` pour les règles de l'analyse.

#### Scenario: Autre écriture d'une référence
- **GIVEN** un job qui lance `./mvnw` et dont une autre étape référence un secret par `secrets['NOM']`, une autre casse, le contexte entier, une valeur sur plusieurs lignes ou son script
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** chaque forme est refusée avec le nom du job et des deux étapes

#### Scenario: Étape sans secret
- **GIVEN** une étape dont un texte ou un commentaire contient le mot `secrets` hors de toute expression
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'absence de refus

#### Scenario: Jeton d'analyse sous une autre écriture
- **GIVEN** une action externe qui reçoit `SONAR_TOKEN` par une autre écriture que `secrets.SONAR_TOKEN`
- **WHEN** le même auto-test est exécuté
- **THEN** le refus de la configuration du scanner et la relecture écrite de l'action sont exigés
