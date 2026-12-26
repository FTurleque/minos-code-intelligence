## ADDED Requirements

### Requirement: doctor rend son diagnostic quand le stockage ne s'ouvre pas
Quand le stockage ne s'ouvre pas, `minos doctor` SHALL rendre son rapport avec une section `storage` à l'état `UNAVAILABLE` et le code de la cause, nommer dans `notInspected` les sections qui lisent le stockage (rendues vides, type inchangé), rendre le verdict `ACTION_REQUIRED` et sortir avec le code 1. Il SHALL NOT sortir sur la ligne `MINOS bootstrap failed`. Quand le stockage s'ouvre, la section SHALL valoir `AVAILABLE`.

#### Scenario: PostgreSQL injoignable, sortie texte
- **GIVEN** un `MINOS_HOME` configuré pour un PostgreSQL au port 1 de la boucle locale
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie standard contient `storage: UNAVAILABLE (POSTGRES_UNREACHABLE)` et `verdict: ACTION_REQUIRED`, et le code de sortie vaut 1
- **AND** la sortie d'erreur ne contient pas `MINOS bootstrap failed`

#### Scenario: PostgreSQL injoignable, sortie JSON
- **GIVEN** la même configuration
- **WHEN** `minos doctor --format json` est exécuté
- **THEN** la sortie est un objet JSON où `storage.state` vaut `UNAVAILABLE`, `storage.cause` vaut `POSTGRES_UNREACHABLE`, `providers` est une liste vide et `notInspected` contient `providers`

#### Scenario: Sections indépendantes du stockage toujours rendues
- **GIVEN** la même configuration
- **WHEN** `minos doctor` est exécuté
- **THEN** les lignes `command[…]` et la section `workerSandbox` sont rendues comme lorsque le stockage s'ouvre

#### Scenario: Stockage disponible
- **GIVEN** un `MINOS_HOME` en stockage local
- **WHEN** `minos doctor --format json` est exécuté
- **THEN** `storage.state` vaut `AVAILABLE`, ni `storage.cause` ni `notInspected` ne sont rendues et les autres sections sont inchangées

#### Scenario: Aucune fuite
- **GIVEN** un PostgreSQL injoignable dont l'URL contient un nom d'hôte et dont le mot de passe est connu du test
- **WHEN** `minos doctor` est exécuté dans les deux formats
- **THEN** aucune sortie ne contient ce nom d'hôte ni ce mot de passe
- **AND** ni la section `storage` ni les sections non inspectées ne contiennent un chemin absolu

#### Scenario: Échec d'ouverture sans code
- **GIVEN** un stockage dont l'ouverture échoue pour une cause sans code
- **WHEN** `minos doctor` est exécuté
- **THEN** la cause rendue vaut `STORAGE_OPEN_FAILED` et la sortie d'erreur porte le message public de l'échec

### Requirement: Un échec d'amorçage du stockage renvoie à doctor
Une commande de la CLI autre que `doctor` dont l'ouverture du stockage échoue SHALL garder le code de sortie 1 et la ligne `error: MINOS bootstrap failed:`, suivie du message public de l'échec, de son code de cause quand il en porte un, et de la mention `run \`minos doctor\``. La sortie standard SHALL rester vide.

#### Scenario: Commande de lecture sur un PostgreSQL injoignable
- **GIVEN** un `MINOS_HOME` configuré pour un PostgreSQL au port 1 de la boucle locale
- **WHEN** `minos project list` est exécuté
- **THEN** la sortie d'erreur contient `MINOS bootstrap failed`, `POSTGRES_UNREACHABLE` et `minos doctor`, le code vaut 1 et la sortie standard est vide

#### Scenario: Échec sans code de cause
- **GIVEN** un `MINOS_HOME` dont l'ouverture échoue pour une cause sans code, comme une configuration invalide
- **WHEN** `minos project list` est exécuté
- **THEN** la ligne garde le message public d'avant ce changement, suivi de la mention de `minos doctor`

#### Scenario: Aide et erreur d'usage inchangées
- **GIVEN** la même configuration injoignable
- **WHEN** `minos project list --help`, puis `minos project list --inconnu` sont exécutés
- **THEN** l'aide est rendue avec le code 0 et l'erreur d'usage avec le code 2, sans ouverture du stockage
