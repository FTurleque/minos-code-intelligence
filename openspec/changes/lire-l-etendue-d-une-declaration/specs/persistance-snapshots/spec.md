## ADDED Requirements

### Requirement: L'étendue d'une déclaration fournie par le provider est persistée
Quand l'occurrence de définition d'un symbole porte une étendue englobante valide, l'ingestion SHALL la garder comme étendue du symbole, et le snapshot publié au format 4 SHALL la rendre à l'identique après relecture, par les deux backends. L'emplacement du nom du symbole SHALL rester inchangé.

#### Scenario: Définition avec étendue
- **GIVEN** un index SCIP de test où la définition de `GreetingService` a son nom en ligne 3 et une étendue englobante des lignes 3 à 9
- **WHEN** l'index est importé puis le snapshot relu
- **THEN** le symbole a pour emplacement la ligne 3 et pour étendue les lignes 3 à 9

#### Scenario: Définition sans étendue
- **GIVEN** un index SCIP de test dont une définition n'a pas d'étendue englobante
- **WHEN** l'index est importé puis le snapshot relu
- **THEN** ce symbole n'a pas d'étendue et son emplacement est celui d'avant ce changement

#### Scenario: Aller-retour par chaque backend
- **GIVEN** un snapshot de format 4 qui porte des symboles avec et sans étendue
- **WHEN** un test du magasin fichier et un test du magasin PostgreSQL l'écrivent puis le relisent
- **THEN** chaque symbole retrouve son étendue ou son absence d'étendue
- **AND** le test PostgreSQL est compté comme sauté là où aucun serveur n'est fourni

#### Scenario: Fixture de format 4 figée
- **GIVEN** une fixture `v4-well-formed.knowledge` ajoutée aux formats de test
- **WHEN** elle est lue puis réencodée
- **THEN** le résultat a la même empreinte SHA-256

### Requirement: Un snapshot d'un format antérieur reste lisible, sans étendue
Les snapshots de format 1, 2 et 3 SHALL rester lisibles : leurs symboles SHALL être rendus sans étendue, le reste à l'identique. Aucune lecture SHALL NOT réécrire un snapshot antérieur. Un format supérieur à 4 SHALL être refusé comme format inconnu.

#### Scenario: Fixture de format 3
- **GIVEN** une fixture de format 3 des formats de test
- **WHEN** elle est lue par cette version
- **THEN** son contenu est celui attendu avant ce changement et aucun symbole n'a d'étendue

#### Scenario: Lecture sans réécriture
- **GIVEN** un `MINOS_HOME` dont le snapshot actif est de format 3
- **WHEN** une commande de lecture l'ouvre
- **THEN** le fichier du snapshot n'est pas modifié, à l'octet près

#### Scenario: Surrogate isolé
- **GIVEN** un snapshot dont un symbole porte une étendue et dont une chaîne contient un surrogate isolé
- **WHEN** il est publié puis relu
- **THEN** il est écrit en format 2, sa chaîne est rendue à l'identique et aucun symbole n'a d'étendue

#### Scenario: Format inconnu
- **GIVEN** une charge utile dont l'en-tête annonce le format 5
- **WHEN** elle est lue
- **THEN** la lecture échoue par le refus existant d'un format non pris en charge

### Requirement: Une étendue englobante invalide est écartée et comptée
Une étendue englobante SHALL être écartée quand elle ne contient pas la plage du nom, quand sa fin précède son début, ou quand `ScipRangeMapper` ne peut pas la lire. Le symbole SHALL alors être importé sans étendue, et le rapport d'ingestion SHALL compter les étendues écartées. Une étendue écartée SHALL NOT faire échouer l'import.

#### Scenario: Étendue qui ne contient pas le nom
- **GIVEN** une définition dont le nom est en ligne 20 et l'étendue englobante en lignes 3 à 9
- **WHEN** l'index est importé
- **THEN** le symbole est importé sans étendue et le compteur d'étendues écartées vaut 1

#### Scenario: Fin avant le début
- **GIVEN** une étendue englobante dont la ligne de fin précède la ligne de début
- **WHEN** l'index est importé
- **THEN** le symbole est importé sans étendue et l'import réussit

#### Scenario: Étendue valide non écartée
- **GIVEN** le même index et une définition à l'étendue valide
- **WHEN** l'index est importé
- **THEN** son étendue est gardée et n'est pas comptée parmi les écartées
