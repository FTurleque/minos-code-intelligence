# Delta — frontieres-de-modules

## ADDED Requirements

### Requirement: Le pilote PostgreSQL est celui du chargeur de MINOS
Le backend PostgreSQL SHALL ouvrir ses connexions avec le pilote chargé par le chargeur de classes de MINOS. Il SHALL NOT dépendre du chargeur de contexte du thread, du chargeur système ni du registre `DriverManager`. Un pilote introuvable SHALL NOT être annoncé comme un serveur injoignable.

#### Scenario: Hôte dont le chargeur de contexte ne voit pas le pilote
- **GIVEN** MINOS et le pilote PostgreSQL dans un chargeur isolé, un thread dont le chargeur de contexte est celui de la plateforme, et une URL dont le port local est fermé
- **WHEN** une connexion est demandée
- **THEN** l'échec porte une cause `org.postgresql.util.PSQLException`, rendue par le pilote
- **AND** le message ne contient pas « No suitable driver »

#### Scenario: Pilote qui ne reconnaît pas l'URL
- **GIVEN** une source de connexion dont le pilote ne rend aucune connexion pour l'URL reçue
- **WHEN** une connexion est demandée
- **THEN** l'ouverture échoue par `POSTGRES_OPEN_FAILED`, jamais par `POSTGRES_UNREACHABLE`

#### Scenario: Connexion sur le classpath ordinaire
- **GIVEN** MINOS et le pilote sur le classpath de l'application, et un serveur PostgreSQL de test
- **WHEN** le backend `postgresql` est ouvert
- **THEN** la connexion aboutit avec les mêmes propriétés qu'avant : délais, schéma courant et nom d'application

## MODIFIED Requirements

### Requirement: Les fournisseurs optionnels sont découverts par le chargeur de MINOS
La découverte du backend de stockage optionnel et celle du fournisseur d'identité de chemin SHALL utiliser le chargeur de classes qui a chargé MINOS, et SHALL NOT dépendre du chargeur de contexte du thread. La règle SHALL valoir aussi pour le JAR distribué chargé par une application Java hôte. Un fournisseur absent SHALL produire le refus existant, jamais un mode dégradé.

#### Scenario: Chargeur de contexte vide, backend PostgreSQL
- **GIVEN** un thread dont le chargeur de contexte ne voit aucun service, et le fournisseur PostgreSQL sur le chemin de classes de MINOS
- **WHEN** le backend `postgresql` est sélectionné
- **THEN** le fournisseur PostgreSQL est trouvé

#### Scenario: Chargeur de contexte vide, identité de chemin
- **GIVEN** un thread dont le chargeur de contexte ne voit aucun service, sous Windows
- **WHEN** l'identité physique d'une racine de projet est capturée
- **THEN** l'identité est rendue par le fournisseur enregistré

#### Scenario: Fournisseur absent
- **GIVEN** un chargeur de MINOS sans fournisseur pour le backend demandé
- **WHEN** ce backend est sélectionné
- **THEN** l'ouverture échoue en disant que le fournisseur n'est pas disponible, et aucun autre backend n'est ouvert à sa place

#### Scenario: JAR distribué dans un hôte Java, backend local
- **GIVEN** le JAR distribué dans un chargeur isolé, un thread dont le chargeur de contexte ne voit pas MINOS, et un `MINOS_HOME` neuf
- **WHEN** l'hôte construit `LocalMinosApi` sur ce répertoire et liste les projets
- **THEN** la liste est vide, sans erreur, et la fermeture libère le répertoire

#### Scenario: JAR distribué dans un hôte Java, backend PostgreSQL
- **GIVEN** le même hôte, et une configuration `postgresql` dont le port local est fermé
- **WHEN** le backend est ouvert
- **THEN** le fournisseur du JAR est choisi et l'ouverture échoue avec le code `POSTGRES_UNREACHABLE`, dont la cause vient du pilote du JAR

#### Scenario: JAR distribué dans un hôte Java sous Windows, identité de chemin
- **GIVEN** le même hôte, sous Windows
- **WHEN** l'identité physique d'une racine de projet est capturée
- **THEN** elle est rendue par l'unique fournisseur déclaré dans le JAR

#### Scenario: JAR distribué privé de son fournisseur
- **GIVEN** le même hôte, dont le chargeur ne rend aucune déclaration `StorageBackendProvider`
- **WHEN** le backend `postgresql` est ouvert
- **THEN** l'ouverture échoue en disant que le fournisseur n'est pas disponible, et le répertoire de stockage local n'est pas créé

### Requirement: Des fournisseurs en double sont refusés
Deux fournisseurs de stockage de l'identifiant demandé, comparé sans casse avec `Locale.ROOT`, SHALL faire échouer l'ouverture avec un message qui nomme leurs classes. Plus d'un fournisseur d'identité de chemin SHALL rendre l'identité indisponible, donc le lancement refusé. Un fournisseur SHALL NOT être choisi par ordre de découverte.

#### Scenario: Deux fournisseurs de stockage de même identifiant
- **GIVEN** un chargeur qui expose deux fournisseurs d'identifiant `postgresql`
- **WHEN** le backend `postgresql` est sélectionné
- **THEN** l'ouverture échoue, le message nomme les deux classes et ne contient aucun chemin absolu

#### Scenario: Doublon sans effet sur le backend local
- **GIVEN** le même chargeur à deux fournisseurs `postgresql`
- **WHEN** le backend `local` est sélectionné
- **THEN** le stockage local est ouvert

#### Scenario: Deux fournisseurs d'identité de chemin
- **GIVEN** un chargeur qui expose deux fournisseurs d'identité de chemin, sur un système sans identité de fichier native
- **WHEN** une autorisation de chemin d'exécution est capturée
- **THEN** aucune autorisation n'est rendue et le lancement d'un provider local est refusé

#### Scenario: Doublon ajouté à côté du JAR distribué
- **GIVEN** le JAR distribué et un second élément de classpath qui déclare un fournisseur d'identifiant `postgresql`, dans le même chargeur isolé
- **WHEN** l'hôte ouvre le backend `postgresql`, puis le backend `local`
- **THEN** la première ouverture échoue en nommant les deux classes, sans chemin absolu, et la seconde aboutit
