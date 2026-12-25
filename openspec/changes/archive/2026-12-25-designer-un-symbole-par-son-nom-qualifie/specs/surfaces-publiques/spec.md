## ADDED Requirements

### Requirement: Un outil MCP qui désigne un symbole accepte son nom qualifié
Tout outil MCP dont le schéma publie `symbolId` SHALL publier aussi `qualifiedName` et exiger exactement un des deux. Avec un `qualifiedName` porté par un seul symbole non externe du snapshot actif, la réponse SHALL être identique à celle du même appel fait avec l'identifiant de ce symbole.

#### Scenario: Nom qualifié unique
- **GIVEN** un projet indexé où `com.example.GreetingService` désigne un seul symbole
- **WHEN** `minos_find_usages` est appelé avec ce `qualifiedName`, puis avec le `symbolId` du même symbole
- **THEN** les deux réponses sont identiques octet pour octet

#### Scenario: Les dix outils
- **GIVEN** le catalogue MCP
- **WHEN** le test relève les outils dont le schéma publie `symbolId`
- **THEN** l'ensemble n'est pas vide et chacun publie aussi `qualifiedName`
- **AND** aucun ne liste `symbolId` ni `qualifiedName` dans `required`

#### Scenario: Appel par identifiant inchangé
- **GIVEN** un appel d'avant ce changement, avec `symbolId` seul
- **WHEN** il est rejoué
- **THEN** sa réponse est identique à celle d'avant

#### Scenario: Les deux arguments
- **WHEN** un outil est appelé avec `symbolId` et `qualifiedName`
- **THEN** la réponse est une erreur d'argument qui demande exactement un des deux, et l'outil n'est pas exécuté

#### Scenario: Aucun des deux
- **WHEN** un outil est appelé sans `symbolId` ni `qualifiedName`
- **THEN** la réponse est la même erreur d'argument

### Requirement: Un nom qualifié absent ou ambigu est refusé sans exécuter l'outil
Un `qualifiedName` qui ne désigne aucun symbole non externe du snapshot actif, ou qui en désigne plusieurs, SHALL produire une erreur d'argument qui donne le nombre de symboles trouvés et nomme `minos_find_symbols`. L'erreur SHALL NOT recopier la valeur reçue, et l'opération SHALL NOT être exécutée.

#### Scenario: Nom absent
- **GIVEN** un projet indexé
- **WHEN** `minos_impact` est appelé avec un `qualifiedName` inconnu
- **THEN** l'erreur dit qu'aucun symbole ne porte ce nom et nomme `minos_find_symbols`
- **AND** elle ne contient pas la valeur reçue

#### Scenario: Surcharges
- **GIVEN** un projet où deux méthodes partagent le même nom qualifié
- **WHEN** `minos_find_callers` est appelé avec ce `qualifiedName`
- **THEN** l'erreur dit que 2 symboles portent ce nom et nomme `minos_find_symbols`
- **AND** le backend de test n'a enregistré aucune requête de relation

#### Scenario: Symbole externe seul
- **GIVEN** un nom qualifié porté seulement par un symbole externe (une dépendance)
- **WHEN** un outil est appelé avec ce `qualifiedName`
- **THEN** la réponse est l'erreur « aucun symbole »

#### Scenario: Symbole local et symbole externe
- **GIVEN** un nom qualifié porté par un symbole du projet et par un symbole externe
- **WHEN** un outil est appelé avec ce `qualifiedName`
- **THEN** le symbole du projet est résolu, ce qui prouve que le filtre des externes ne refuse pas tout
