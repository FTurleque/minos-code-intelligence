## ADDED Requirements

### Requirement: Une valeur lue dans un dépôt n'agit pas sur le terminal
Une sortie texte de la CLI qui affiche sans guillemets une valeur lue dans un dépôt analysé ou dans son index SHALL y remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne. Une valeur sans ces caractères SHALL être affichée à l'identique. La sortie JSON SHALL garder la valeur d'origine.

#### Scenario: Chemin, branche et métadonnées
- **GIVEN** un chemin racine, une branche, une zone Git, un module, un symbole et une version de provider qui contiennent chacun une séquence d'échappement, une tabulation, un saut de ligne et une inversion bidirectionnelle
- **WHEN** les tests `RepositoryValueTextOutputTest` de `minos-cli` et de `minos-application` rendent en texte chaque sortie listée par le design
- **THEN** aucun de ces caractères issu de la valeur n'est écrit
- **AND** la valeur n'ajoute ni ligne ni colonne

#### Scenario: Chemin Windows ordinaire
- **GIVEN** le chemin racine `C:\Projets\Démo (1)\mon appli & co`
- **WHEN** les mêmes sorties sont rendues en texte
- **THEN** le chemin est affiché à l'identique, barres obliques inverses, accents et espaces compris

#### Scenario: Sortie JSON
- **GIVEN** les valeurs à séquence de contrôle
- **WHEN** les mêmes sorties sont rendues en JSON
- **THEN** elles gardent la valeur d'origine, sans `_` de remplacement

#### Scenario: Graphe partagé avec le MCP
- **GIVEN** un module dont le nom et le chemin portent ces caractères
- **WHEN** le graphe Mermaid ou DOT est rendu pour la CLI puis pour le MCP
- **THEN** celui de la CLI est neutralisé et celui du MCP est inchangé

### Requirement: Une valeur entre guillemets est échappée sans perte dans le texte
Une sortie texte de la CLI qui affiche entre guillemets une valeur lue dans un dépôt analysé ou dans son index SHALL y écrire tout caractère de contrôle, de formatage ou de séparation de ligne sous une forme échappée. La valeur d'origine SHALL rester lisible à partir de cette forme.

#### Scenario: Symbole, relation et source
- **GIVEN** un symbole, une relation, un usage et un extrait de source qui contiennent ces caractères
- **WHEN** `RepositoryValueTextOutputTest` de `minos-application` rend en texte `find-symbol`, `find-usages`, les relations, `search` et `get-source`
- **THEN** chaque caractère visé est écrit `\uXXXX`, ou sous sa forme courte (`\n`, `\t`)

#### Scenario: Caractère hors du plan de base
- **GIVEN** une source qui contient le caractère de formatage U+E0001
- **WHEN** `get-source` la rend en texte
- **THEN** il est écrit `\udb40\udc01`

#### Scenario: Valeur ordinaire
- **GIVEN** une valeur avec accents, idéogrammes et émoji simple
- **WHEN** les mêmes sorties sont rendues en texte
- **THEN** seules les barres obliques inverses et les guillemets y sont échappés

### Requirement: Une erreur du lanceur n'agit pas sur le terminal
Un message d'échec écrit par le lanceur de la CLI ou par l'amorce Docker SHALL remplacer par `_` tout caractère de formatage ou de séparation de ligne qu'il recopie, après le masquage des chemins et des secrets.

#### Scenario: Caractère de formatage dans un message d'échec
- **GIVEN** un échec dont le message recopie une valeur avec une inversion bidirectionnelle
- **WHEN** `PublicCliDiagnosticTest` rend ce message par le lanceur et par l'amorce Docker
- **THEN** le caractère est remplacé par `_`

#### Scenario: Message sensible
- **GIVEN** un échec dont le message contient un chemin absolu ou un secret
- **WHEN** le même test rend ce message
- **THEN** seul le nom de la classe de l'exception est écrit

### Requirement: Un avertissement n'agit pas sur le terminal
Un avertissement écrit sur l'erreur standard qui cite un fichier ou un répertoire illisible d'un dépôt analysé SHALL remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne de son chemin relatif.

#### Scenario: Fichier ou répertoire illisible
- **GIVEN** un fichier marqueur illisible et un répertoire ignoré illisible dont le chemin contient un caractère de contrôle
- **WHEN** `UnreadableMarkerDiscoveryTest` et `ProviderWorkspaceFilesUnreadableDirectoryTest` relèvent l'avertissement de la découverte et celui de la copie de travail
- **THEN** le caractère y est remplacé par `_`
- **AND** le reste du chemin relatif est inchangé
