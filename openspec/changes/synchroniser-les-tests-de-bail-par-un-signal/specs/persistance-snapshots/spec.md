## MODIFIED Requirements

### Requirement: L'attente d'un verrou de mutation est prouvée par un signal observé
Un écrivain concurrent d'un même projet ou d'une même source distante SHALL attendre la libération du verrou de mutation ou du bail. Le test qui le prouve SHALL observer l'entrée du concurrent dans l'attente (verrou PostgreSQL non accordé dans `pg_locks`, file d'attente d'un verrou de la JVM, ou signal positif borné pour un verrou de fichier) avant d'affirmer l'absence d'effet, et SHALL NOT s'appuyer sur un délai fixe.

#### Scenario: Concurrent en attente d'un verrou consultatif
- **GIVEN** un détenteur du verrou de mutation d'un projet et un concurrent dont le verrou figure comme non accordé dans `pg_locks`
- **WHEN** l'état du projet est relu avant la libération
- **THEN** il est inchangé, puis le concurrent aboutit après la libération

#### Scenario: Verrou retiré
- **GIVEN** une copie locale où l'acquisition du verrou est neutralisée
- **WHEN** le test de verrou correspondant est exécuté
- **THEN** il échoue

#### Scenario: Signal d'attente jamais observé
- **GIVEN** un concurrent qui n'entre pas en attente avant l'échéance du test
- **WHEN** l'échéance est atteinte
- **THEN** le test échoue avec un message et ne passe pas par défaut

#### Scenario: Bail d'indexation distante
- **GIVEN** un détenteur du bail d'indexation d'une source et un concurrent observé en attente de ce bail
- **WHEN** `mvnw -pl minos-application -am test -Dtest=RemoteIndexLeaseTest` l'exécute
- **THEN** le concurrent n'obtient le bail qu'après sa libération
