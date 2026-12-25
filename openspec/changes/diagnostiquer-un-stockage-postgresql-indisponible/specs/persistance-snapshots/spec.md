## ADDED Requirements

### Requirement: Un échec d'ouverture PostgreSQL nomme la classe de sa cause
Un échec d'ouverture du stockage PostgreSQL SHALL porter un code parmi `POSTGRES_UNREACHABLE` (état SQL de classe `08`), `POSTGRES_AUTHENTICATION_REFUSED` (classe `28`), `POSTGRES_DATABASE_NOT_FOUND` (`3D000`), `POSTGRES_PRIVILEGE_REFUSED` (`42501`) et `POSTGRES_OPEN_FAILED` pour tout autre état. Son message public SHALL NOT contenir le message du serveur, l'URL, l'utilisateur ni le mot de passe.

#### Scenario: Serveur injoignable
- **GIVEN** une configuration PostgreSQL qui désigne le port 1 de la boucle locale, où rien n'écoute
- **WHEN** `PostgresStorageBackendProviderTest` ouvre le stockage
- **THEN** l'ouverture échoue avec le code `POSTGRES_UNREACHABLE`
- **AND** ni le message ni aucune cause chaînée ne contient le mot de passe de la configuration

#### Scenario: Classement de chaque état de la liste
- **GIVEN** des `SQLException` de test d'états `08001`, `08006`, `28000`, `28P01`, `3D000` et `42501`
- **WHEN** le classement leur est appliqué
- **THEN** elles rendent respectivement `POSTGRES_UNREACHABLE` (deux fois), `POSTGRES_AUTHENTICATION_REFUSED` (deux fois), `POSTGRES_DATABASE_NOT_FOUND` et `POSTGRES_PRIVILEGE_REFUSED`

#### Scenario: État hors liste
- **GIVEN** des `SQLException` d'état `0A000`, d'état `42P01` et sans état
- **WHEN** le classement leur est appliqué
- **THEN** chacune rend `POSTGRES_OPEN_FAILED`

#### Scenario: Cause chaînée
- **GIVEN** une `SQLException` sans état dont l'exception suivante a l'état `28P01`
- **WHEN** le classement lui est appliqué
- **THEN** il rend `POSTGRES_AUTHENTICATION_REFUSED`

#### Scenario: Message du serveur non recopié
- **GIVEN** une `SQLException` d'état `28P01` dont le message contient un nom d'utilisateur et une adresse d'hôte
- **WHEN** l'échec d'ouverture est construit
- **THEN** son message public ne contient ni ce nom ni cette adresse

#### Scenario: Mot de passe refusé par un serveur réel
- **GIVEN** le serveur PostgreSQL de test fourni de l'extérieur et un mot de passe faux
- **WHEN** le stockage est ouvert
- **THEN** l'ouverture échoue avec `POSTGRES_AUTHENTICATION_REFUSED`
- **AND** le test est compté comme sauté là où aucun serveur n'est fourni
