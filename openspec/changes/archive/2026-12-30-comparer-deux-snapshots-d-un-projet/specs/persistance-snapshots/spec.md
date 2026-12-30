## ADDED Requirements

### Requirement: Les snapshots conservés d'un projet se listent et se lisent par identifiant
Le port de snapshot SHALL lister les snapshots conservés d'un projet, l'actif d'abord puis les historiques du plus récent au plus ancien, avec leur identifiant et leur date de publication si elle est connue. Il SHALL lire l'un d'eux par son identifiant, avec la même vérification d'intégrité que l'actif. Un identifiant présent plusieurs fois SHALL n'apparaître qu'une fois. Les deux stockages SHALL rendre le même résultat, sauf la date et le rang d'un contenu identique republié, propres à chacun.

#### Scenario: Actif et deux historiques
- **GIVEN** un projet où les snapshots `s1`, `s2` puis `s3` ont été publiés, avec la rétention par défaut
- **WHEN** les snapshots conservés sont listés, par le store fichier puis par le store PostgreSQL
- **THEN** la liste est `s3` (actif), `s2`, `s1` et la lecture de `s1` rend les symboles publiés sous `s1`

#### Scenario: Snapshot historique altéré
- **GIVEN** un snapshot historique dont la charge utile a été modifiée après sa publication
- **WHEN** il est lu par son identifiant
- **THEN** la lecture échoue par une erreur d'E/S explicite, sans rendre de symbole ni de chemin absolu
- **AND** le snapshot actif reste lisible

#### Scenario: Même identifiant sous deux formats
- **GIVEN** un stockage fichier où le même contenu a été publié deux fois sous le même identifiant, en V2 puis en V3, et où cet identifiant est devenu historique
- **WHEN** les snapshots conservés sont listés puis lus
- **THEN** l'identifiant figure une seule fois et la lecture rend les symboles publiés

#### Scenario: Contenu identique publié de nouveau
- **GIVEN** un projet où `s1`, `s2`, `s1` à l'identique, puis `s3` ont été publiés
- **WHEN** les snapshots conservés sont listés
- **THEN** le stockage fichier rend `s3`, `s1`, `s2` et PostgreSQL rend `s3`, `s2`, `s1`

#### Scenario: Implémentation du port antérieure
- **GIVEN** une implémentation du port qui ne redéfinit aucune des deux nouvelles lectures
- **WHEN** les snapshots conservés sont listés
- **THEN** la liste ne contient que l'actif et la lecture de tout autre identifiant ne rend rien

### Requirement: La lecture d'un snapshot historique n'entre pas dans le cache de vues
La lecture d'un snapshot historique SHALL réserver son poids estimé, nombres d'entités compris, sur le budget de mémoire des vues avant de construire le snapshot, et le libérer à la fin de la lecture. Elle SHALL NOT mettre son résultat en cache ni y remplacer la vue active du projet. Un poids qui ne tient pas dans le budget SHALL être refusé par le message existant de mémoire insuffisante.

#### Scenario: Vue active toujours servie par le cache
- **GIVEN** une vue active en cache et un budget qui contient aussi le poids du snapshot historique
- **WHEN** le snapshot historique est lu, puis la vue active demandée
- **THEN** les statistiques du cache comptent un succès de plus et aucune nouvelle construction de vue

#### Scenario: Réservation libérée après un échec
- **GIVEN** un snapshot historique illisible
- **WHEN** sa lecture échoue
- **THEN** le poids réservé sur le budget revient à sa valeur d'avant la lecture

#### Scenario: Snapshot plus lourd que le budget
- **GIVEN** un snapshot historique dont le poids estimé dépasse le budget
- **WHEN** il est lu
- **THEN** la lecture échoue par une erreur dont le message commence par « insufficient memory to load this snapshot »
- **AND** aucun snapshot n'est construit et aucune entité n'est gardée en mémoire
