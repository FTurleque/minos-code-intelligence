## MODIFIED Requirements

### Requirement: La migration d'une racine unique stockée dans PostgreSQL est refusée
Une installation Docker à racine unique stockée dans PostgreSQL SHALL NOT être migrée : elle SHALL échouer par un message sans chemin qui donne le remède. Quand l'hôte lit le format et le stockage, chacun sur une seule ligne sans échappement, l'échec SHALL précéder toute modification. Quand seul le conteneur lit la racine de données, la correspondance SHALL rester inchangée et le message SHALL dire que les fichiers du runtime ont été remplacés et où est leur sauvegarde.

#### Scenario: Runtime PostgreSQL à racine unique
- **GIVEN** des données Docker lisibles par l'hôte, au format 1, dont `minos.storage.backend` vaut `postgresql`
- **WHEN** l'installation de cette version configure le runtime Docker
- **THEN** elle échoue avec le remède, la configuration et la correspondance sont inchangées et aucune action du cycle de vie n'est lancée

#### Scenario: Autre forme de la syntaxe Properties
- **GIVEN** les mêmes données où les valeurs sont écrites `formatVersion 1`, `formatVersion=01` ou `formatVersion=+1`, et `minos.storage.backend postgresql`
- **WHEN** la garde précoce est exécutée
- **THEN** chaque forme est refusée avant toute modification, et `formatVersion=2` ou `formatVersion=11` ne l'est pas

#### Scenario: Racine de données illisible par l'hôte
- **GIVEN** des données au format 1 stockées dans PostgreSQL, que seul le conteneur peut lire
- **WHEN** l'installation atteint la migration
- **THEN** elle échoue avec le remède, la correspondance est inchangée et le message annonce que les fichiers du runtime ont été remplacés

### Requirement: Une racine unique migre vers un montage par projet inscrit
À l'installation sur des données Docker au format 1, chaque projet inscrit SHALL recevoir un montage sur son chemin conteneur actuel, sans réécrire le registre local. Un projet inscrit à la racine elle-même, isolé ou refusé par la règle des racines dangereuses SHALL NOT être monté et SHALL être signalé. Une inscription illisible SHALL arrêter la migration avant l'écriture de la correspondance.

#### Scenario: Projets sous l'ancienne racine
- **GIVEN** des données Docker au format 1 de racine `R` et deux projets inscrits sous `a` et `team/b`
- **WHEN** l'installation de cette version est exécutée
- **THEN** la table contient `a` et `team/b`, les inscriptions sont inchangées octet pour octet, et un dossier non inscrit sous `R` est absent de `/workspace/projects`

#### Scenario: Projet inscrit à la racine
- **GIVEN** un projet inscrit avec `rootRelativePath=.`
- **WHEN** la migration est exécutée
- **THEN** aucun montage de `R` n'est créé et un avertissement nomme le projet

#### Scenario: Inscription illisible
- **GIVEN** une inscription illisible dans le registre
- **WHEN** l'installation de cette version est exécutée
- **THEN** elle échoue, le fichier de correspondance reste au format 1, et les fichiers du runtime déjà remplacés sont dans la sauvegarde la plus récente
