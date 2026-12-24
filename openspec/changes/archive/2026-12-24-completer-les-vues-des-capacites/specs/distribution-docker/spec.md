## MODIFIED Requirements

### Requirement: Une racine unique migre vers un montage par projet inscrit
À l'installation sur des données Docker au format 1, chaque projet inscrit SHALL recevoir un montage sur son chemin conteneur actuel, sans réécrire le registre local. Un projet inscrit à la racine elle-même, isolé ou refusé par la règle des racines dangereuses SHALL NOT être monté et SHALL être signalé. Une inscription illisible SHALL arrêter la migration avant toute écriture.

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
- **THEN** elle échoue, le fichier de correspondance reste au format 1 et l'ancien runtime est conservé
