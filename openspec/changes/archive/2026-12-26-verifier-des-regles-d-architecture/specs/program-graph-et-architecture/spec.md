## ADDED Requirements

### Requirement: Une dépendance interdite entre modules est rapportée comme violation
`minos architecture-check <projet> --rules <fichier>` SHALL rapporter une violation pour chaque règle `forbidden` dont le module `from` a au moins une dépendance agrégée vers le module `to` dans le graphe du snapshot actif, avec la règle, les deux modules, `dependencyCount` et l'échantillon de dépendances du graphe. Avec au moins une violation, le code de sortie SHALL valoir 1.

#### Scenario: Dépendance interdite présente
- **GIVEN** un projet indexé où le module `packages/api` dépend de `packages/db`, et des règles qui interdisent `packages/api` vers `packages/db`
- **WHEN** `minos architecture-check <projet> --rules <fichier> --format json` est exécuté
- **THEN** `violations` contient une entrée de type `FORBIDDEN_DEPENDENCY` avec ces deux modules et un `dependencyCount` strictement positif
- **AND** le code de sortie vaut 1

#### Scenario: Dépendance interdite absente
- **GIVEN** le même projet et des règles qui interdisent `packages/db` vers `packages/api`, dépendance qui n'existe pas
- **WHEN** la commande est exécutée
- **THEN** `violations` est vide et le code de sortie vaut 0

#### Scenario: Dépendance interne à un module
- **GIVEN** des règles qui interdisent un module vers lui-même
- **WHEN** la commande est exécutée
- **THEN** le fichier de règles est refusé : une dépendance interne n'est pas une arête du graphe

#### Scenario: Sortie texte
- **GIVEN** le projet du premier scénario
- **WHEN** la commande est exécutée en texte
- **THEN** une ligne nomme la règle violée et les deux modules, et la dernière ligne est `verdict: VIOLATIONS`

### Requirement: Un cycle entre modules est rapporté quand la règle le demande
Quand les règles portent `acyclic` à vrai, la commande SHALL rapporter une violation `MODULE_CYCLE` par composante fortement connexe de plus d'un module, avec ses modules triés. Sans `acyclic`, ou à faux, aucun cycle SHALL NOT être cherché ni rapporté.

#### Scenario: Deux modules en cycle
- **GIVEN** un projet où `a` dépend de `b` et `b` de `a`, et des règles `acyclic` à vrai
- **WHEN** la commande est exécutée
- **THEN** `violations` contient une entrée `MODULE_CYCLE` dont `modules` vaut `["a","b"]`

#### Scenario: Graphe sans cycle
- **GIVEN** un projet où `a` dépend de `b` et `b` de `c`, et les mêmes règles
- **WHEN** la commande est exécutée
- **THEN** aucune violation `MODULE_CYCLE` n'est rendue, ce qui prouve que la règle ne signale pas toute dépendance

#### Scenario: Règle absente
- **GIVEN** le projet en cycle et des règles sans `acyclic`
- **WHEN** la commande est exécutée
- **THEN** aucune violation `MODULE_CYCLE` n'est rendue

#### Scenario: Cycle de trois modules
- **GIVEN** un projet où `a` dépend de `b`, `b` de `c` et `c` de `a`
- **WHEN** la commande est exécutée avec `acyclic` à vrai
- **THEN** une seule violation `MODULE_CYCLE` liste les trois modules

### Requirement: Un fichier de règles d'architecture invalide est refusé avant toute analyse
Le fichier de règles SHALL être un objet JSON de `version` 1, aux seules clés `version`, `forbidden` et `acyclic`. Un fichier illisible, mal formé, d'une autre version, porteur d'une clé inconnue, d'une règle sans `from` ou `to`, ou qui nomme un module absent du graphe SHALL faire sortir la commande avec le code 1, sans violation rendue, par un message qui nomme le défaut sans recopier le chemin absolu du fichier.

#### Scenario: Clé inconnue
- **GIVEN** un fichier de règles qui contient la clé `forbiden`
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et nomme la clé inconnue
- **AND** aucune violation n'est rendue

#### Scenario: Module inconnu
- **GIVEN** des règles qui nomment un module absent du graphe du projet
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et nomme ce module

#### Scenario: Version non prise en charge
- **GIVEN** un fichier de règles de `version` 2
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et dit que seule la version 1 est lue

#### Scenario: Option manquante
- **WHEN** `minos architecture-check <projet>` est exécuté sans `--rules`
- **THEN** elle sort avec le code 2, avant toute ouverture de `MINOS_HOME`

#### Scenario: Fichier de règles vide de règles
- **GIVEN** un fichier `{"version":1}`
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 0, `rulesChecked` vaut 0 et le verdict le dit

### Requirement: Une vérification sans violation ne prouve pas la conformité
Sans violation, le verdict SHALL être `NO_VIOLATION_OBSERVED`, jamais « conforme ». La réponse SHALL reprendre les limitations du graphe d'architecture, dont `OCCURRENCE_REFERENCES_NOT_PROJECTED` quand le snapshot la porte, et le nombre de dépendances non rattachées à un module.

#### Scenario: Snapshot aux références par occurrence
- **GIVEN** un snapshot SCIP dont les références sont des occurrences, et des règles sans violation observée
- **WHEN** la commande est exécutée en JSON
- **THEN** `verdict` vaut `NO_VIOLATION_OBSERVED` et `limitations` contient `OCCURRENCE_REFERENCES_NOT_PROJECTED`

#### Scenario: Dépendances non rattachées
- **GIVEN** un graphe dont des dépendances ne sont rattachées à aucun module
- **WHEN** la commande est exécutée
- **THEN** `unassignedDependencyCount` est rendu avec sa valeur

#### Scenario: Projet sans module
- **GIVEN** un snapshot sans module
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et le message existant du filtre par module, sans verdict
