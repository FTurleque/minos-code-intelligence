# Spec Delta

## MODIFIED Requirements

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

#### Scenario: Valeur que le gate ne lit pas
- **GIVEN** un job qui lance `./mvnw` et dont une autre étape a, dans son `env:` ou son `with:`, une valeur à étiquette YAML (`!!…`), un alias ou un caractère échappé précédé d'une ligne de commentaire, ou une expression entre guillemets jamais fermée qui référence `secrets`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée avec le nom de l'étape, et la même étape seule dans son job est acceptée
