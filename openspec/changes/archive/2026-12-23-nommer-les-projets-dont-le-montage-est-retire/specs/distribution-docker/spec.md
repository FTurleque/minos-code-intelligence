## ADDED Requirements

### Requirement: Le retrait d'un montage nomme les projets encore inscrits
Après avoir retiré un montage de la table, `remove-project-mount` SHALL afficher une ligne par projet encore inscrit sous ce montage, par son nom. Si ces projets ne peuvent pas être listés, le retrait SHALL rester acquis, le code de sortie SHALL être nul, et une seule ligne sans chemin SHALL dire que la liste n'a pas pu être établie.

#### Scenario: Projets inscrits sous le montage
- **GIVEN** une table qui contient `app` et `lib`, deux projets inscrits sous `app`, un sous `lib`, et un projet dont le montage a déjà été retiré
- **WHEN** `remove-project-mount app` est exécuté
- **THEN** la sortie nomme les deux projets de `app` et aucun autre

#### Scenario: Registre illisible
- **GIVEN** une table qui contient `app` et une inscription illisible dans le registre
- **WHEN** `remove-project-mount app` est exécuté
- **THEN** le code de sortie est nul et une ligne sans chemin dit que les projets n'ont pas pu être listés
- **AND** la table ne contient plus `app`

#### Scenario: Projets stockés dans PostgreSQL
- **GIVEN** des données Docker dont `minos.storage.backend` vaut `postgresql` et une table qui contient `app`
- **WHEN** `remove-project-mount app` est exécuté
- **THEN** le code de sortie est nul, la même ligne est affichée et la table ne contient plus `app`
