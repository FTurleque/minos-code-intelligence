# Spec Delta

## MODIFIED Requirements

### Requirement: Le script local démarre le conteneur de test épinglé
`scripts/dev/start-test-postgres.sh` et `scripts/dev/start-test-postgres.ps1` SHALL démarrer l'image pgvector lue dans sa source unique (défaut de `MINOS_POSTGRES_IMAGE`), liée à `127.0.0.1`, attendre son healthcheck dans un délai borné, puis afficher les propriétés à passer à `mvnw`. Un défaut d'image absent ou non épinglé SHALL faire échouer le script. Un conteneur de test déjà présent SHALL être supprimé avec son volume avant le démarrage.

#### Scenario: Démarrage nominal
- **GIVEN** un poste avec Docker
- **WHEN** `bash scripts/dev/start-test-postgres.sh` est exécuté
- **THEN** le script se termine avec le code 0 après un healthcheck sain et affiche `-Dminos.postgresql.test.url=jdbc:postgresql://127.0.0.1:<port>/…`
- **AND** `docker port` montre le port lié à `127.0.0.1` seulement

#### Scenario: Image non épinglée
- **GIVEN** un arbre temporaire dont `docker/compose-mcp.connected.yaml` donne à `MINOS_POSTGRES_IMAGE` un défaut sans `@sha256:`
- **WHEN** l'auto-test du script l'exécute sur cet arbre
- **THEN** le script échoue avec un code non nul et un message qui nomme `MINOS_POSTGRES_IMAGE`, sans démarrer de conteneur

#### Scenario: Conteneur d'un démarrage précédent
- **GIVEN** une doublure de `docker` qui enregistre ses arguments
- **WHEN** `python scripts/dev/test_start_test_postgres.py` lance chaque variante du script sans option
- **THEN** l'appel `rm -f -v minos-test-postgres` précède l'appel `run`, pour le shell et pour chaque PowerShell présent
