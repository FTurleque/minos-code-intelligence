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
