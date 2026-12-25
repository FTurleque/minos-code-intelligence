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
