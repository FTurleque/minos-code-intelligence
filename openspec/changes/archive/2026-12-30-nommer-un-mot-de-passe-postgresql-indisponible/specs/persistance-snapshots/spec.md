## MODIFIED Requirements

### Requirement: Un échec d'ouverture PostgreSQL nomme la classe de sa cause
Un échec d'ouverture du stockage PostgreSQL SHALL porter un code parmi `POSTGRES_UNREACHABLE` (état SQL de classe `08`), `POSTGRES_AUTHENTICATION_REFUSED` (classe `28`), `POSTGRES_DATABASE_NOT_FOUND` (`3D000`), `POSTGRES_PRIVILEGE_REFUSED` (`42501`) et `POSTGRES_OPEN_FAILED` pour tout autre état, ou le code d'un mot de passe indisponible. Son message public SHALL NOT contenir le message du serveur, l'URL, l'utilisateur ni le mot de passe.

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

## ADDED Requirements

### Requirement: Un mot de passe PostgreSQL indisponible a son propre code
L'ouverture du stockage PostgreSQL SHALL échouer avec `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` quand le fichier de mot de passe désigné ne donne aucun mot de passe (absent, vide, illisible, non régulier, trop gros, mal encodé, relatif et hors de `MINOS_HOME`, ou désigné par un chemin invalide), et avec `POSTGRES_CREDENTIAL_MISSING` quand ni valeur ni fichier n'est configuré. Elle SHALL échouer avant toute connexion et SHALL NOT basculer sur un autre stockage.

#### Scenario: Chaque défaut du fichier
- **GIVEN** des fichiers de mot de passe absent, vide, remplacé par un répertoire, de plus de 64 Kio, mal encodé en UTF-8, un chemin relatif qui sort de `MINOS_HOME`, et une valeur qui n'est pas un chemin
- **WHEN** la configuration du stockage est résolue avec chacun
- **THEN** chaque échec porte le code `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`
- **AND** ni son message public ni aucune cause chaînée ne contient le chemin absolu ou la valeur qui n'est pas un chemin

#### Scenario: Fichier sans droit de lecture
- **GIVEN** sous Linux, un fichier de mot de passe que le compte du test ne peut pas lire
- **WHEN** la configuration du stockage est résolue
- **THEN** l'échec porte le code `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`
- **AND** le test est compté comme sauté si le compte lit tout, comme `root`

#### Scenario: Aucun mot de passe configuré
- **GIVEN** une configuration PostgreSQL avec URL et utilisateur, sans mot de passe ni fichier
- **WHEN** le stockage est ouvert
- **THEN** l'ouverture échoue avec `POSTGRES_CREDENTIAL_MISSING`, sans tentative de connexion

#### Scenario: Fichier lisible
- **GIVEN** un fichier de mot de passe régulier et non vide, désigné par un chemin absolu puis relatif
- **WHEN** la configuration du stockage est résolue
- **THEN** le mot de passe est lu et aucun code n'est rendu

#### Scenario: URL ou utilisateur manquant
- **GIVEN** une configuration PostgreSQL sans URL, puis sans utilisateur
- **WHEN** le stockage est ouvert
- **THEN** l'échec garde le texte qui nomme `MINOS_POSTGRES_URL` ou `MINOS_POSTGRES_USER`, sans code de cause
