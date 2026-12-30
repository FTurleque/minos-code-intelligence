## MODIFIED Requirements

### Requirement: Un cycle entre modules est rapporté quand la règle le demande
Quand les règles portent `acyclic` à vrai, la commande SHALL rapporter une violation `MODULE_CYCLE` par composante fortement connexe de plus d'un module, avec ses modules triés, le nombre de dépendances entre ces seuls modules et au plus cinq d'entre elles, une par couple de modules dépendants. Sans `acyclic`, ou à faux, aucun cycle SHALL NOT être cherché ni rapporté.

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

#### Scenario: Deux cycles reliés
- **GIVEN** un projet où `a` et `b`, `b` et `c`, puis `x` et `y` dépendent l'un de l'autre une fois dans chaque sens, et où `c` dépend de `x`
- **WHEN** la commande est exécutée avec `acyclic` à vrai
- **THEN** deux violations `MODULE_CYCLE` sont rendues, `dependencyCount` valant 4 pour `a`, `b`, `c` et 2 pour `x`, `y`
- **AND** la dépendance de `c` vers `x` ne figure dans aucun `sampleDependencyIds`

#### Scenario: Preuves d'un long cycle
- **GIVEN** un cycle de cinq modules reliés par cinq dépendances, puis un cycle de six modules reliés par six
- **WHEN** la commande est exécutée sur chaque projet avec `acyclic` à vrai
- **THEN** `dependencyCount` vaut 5 puis 6, et `sampleDependencyIds` contient 5 identifiants dans les deux cas
