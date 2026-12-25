## ADDED Requirements

### Requirement: La description d'un outil MCP ne cite aucun jalon interne
Aucune description rendue par `tools/list` SHALL contenir un numéro de jalon, c'est-à-dire la lettre `M` ou `S` majuscule suivie de chiffres et délimitée comme un mot. Chaque outil SHALL avoir une description non vide. Les autres vocabulaires internes (noms de classes, identifiants d'audit) ne sont pas lus par cette règle.

#### Scenario: Catalogue complet
- **GIVEN** le catalogue MCP construit sur une application de test
- **WHEN** `MinosMcpToolsTest` lit la description de chaque outil
- **THEN** le nombre de descriptions lues vaut `MinosMcpTools.TOOL_COUNT` et aucune n'est vide
- **AND** aucune ne correspond au motif de jalon

#### Scenario: Jalon réintroduit
- **GIVEN** une description de test qui contient `M19 program graph`
- **WHEN** le même contrôle lui est appliqué
- **THEN** il la refuse en nommant l'outil

#### Scenario: Mot qui n'est pas un jalon
- **GIVEN** une description de test qui contient `MCP`, `Mermaid` et `SHA-256`
- **WHEN** le même contrôle lui est appliqué
- **THEN** il l'accepte

### Requirement: Un outil MCP qui exige un identifiant de symbole dit d'où il vient
La description de tout outil MCP dont le schéma publié porte la propriété `symbolId` SHALL nommer `minos_find_symbols` comme source de cet identifiant.

#### Scenario: Outils de relation, d'impact et d'observation
- **GIVEN** le catalogue MCP
- **WHEN** le test relève les outils dont le schéma publie la propriété `symbolId`
- **THEN** l'ensemble relevé n'est pas vide
- **AND** la description de chacun contient `minos_find_symbols`

#### Scenario: Outil sans identifiant de symbole
- **GIVEN** un outil dont le schéma ne publie pas `symbolId`, comme `minos_hybrid_search`
- **WHEN** le même test l'examine
- **THEN** aucune mention de `minos_find_symbols` n'est exigée de sa description

### Requirement: Les instructions du serveur MCP nomment l'outil d'entrée
Les instructions rendues par le serveur à l'initialisation SHALL nommer `minos_projects` comme premier appel, dire que tous les outils sont en lecture seule, et dire qu'une liste vide accompagnée de `limitations` n'est pas une preuve d'absence. Elles SHALL NOT contenir de chemin, de nom de projet ni de numéro de jalon.

#### Scenario: Initialisation d'une session
- **GIVEN** un serveur MCP lancé sur un `MINOS_HOME` de test
- **WHEN** `MinosMcpServerIntegrationTest` initialise une session et lit les instructions du serveur
- **THEN** elles contiennent `minos_projects`, `read-only` et `limitations`

#### Scenario: Outil d'entrée présent au catalogue
- **GIVEN** la même session
- **WHEN** le test liste les outils
- **THEN** l'outil nommé par les instructions figure dans `tools/list`
