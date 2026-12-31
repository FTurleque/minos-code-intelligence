## ADDED Requirements

### Requirement: La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL
La qualification de l'image de release SHALL démarrer le service `minos-explorer` du fichier Compose connecté, avec le PostgreSQL géré et un index sémantique non vide, puis lire par le port publié la page, la liste des documents, un détail, les voisins et une recherche. Une lecture qui échoue, une liste vide ou un index absent de PostgreSQL SHALL faire échouer la qualification.

#### Scenario: Lectures réussies
- **GIVEN** un projet de fixture importé et indexé par `local-hash` dans le PostgreSQL géré
- **WHEN** la qualification lit le service par `127.0.0.1` avec le jeton de session
- **THEN** la page est servie, la liste contient au moins un document, et le détail, les voisins et la recherche répondent `200`

#### Scenario: Index présent dans PostgreSQL
- **GIVEN** le même index
- **WHEN** la qualification compte ses documents dans la base du conteneur PostgreSQL
- **THEN** ce nombre est positif et égal au total rendu par l'explorateur, et le dossier de données ne contient aucun index sémantique local

#### Scenario: Index resté en stockage local
- **GIVEN** des lectures réussies, mais une base sans document, un nombre différent ou un index sémantique local dans le dossier de données
- **WHEN** le contrôle les compare
- **THEN** la qualification échoue en disant que l'index n'est pas dans PostgreSQL

#### Scenario: Source non montée
- **GIVEN** le même service, où le projet n'est pas monté
- **WHEN** le détail d'un document est lu
- **THEN** le contenu indexé est présent et la source actuelle est annoncée introuvable

#### Scenario: Index vide
- **GIVEN** un index sémantique sans document
- **WHEN** la qualification lit la liste
- **THEN** elle échoue en nommant la liste vide

#### Scenario: Accès refusés
- **GIVEN** le service démarré
- **WHEN** la qualification appelle l'API sans jeton, puis avec un en-tête `Host` étranger
- **THEN** elle attend `401` puis `403`, et échoue sur toute autre réponse

### Requirement: La qualification de l'explorateur échoue sur une exposition élargie
La qualification SHALL lire la configuration que Docker applique aux conteneurs démarrés. Elle SHALL échouer si l'explorateur publie autre chose qu'un port sur `127.0.0.1`, si ses données sont inscriptibles, si sa racine l'est, s'il garde une capacité, s'il peut gagner des privilèges, si son journal n'est pas borné, ou si PostgreSQL publie un port.

#### Scenario: Configuration livrée
- **GIVEN** les conteneurs démarrés depuis le fichier Compose du dépôt
- **WHEN** la qualification lit leur configuration
- **THEN** tous les contrôles réussissent

#### Scenario: Port publié sur toutes les interfaces
- **GIVEN** une description de conteneur dont le port est lié à `0.0.0.0`, à `::` ou à une adresse vide
- **WHEN** les contrôles l'évaluent
- **THEN** ils échouent en nommant le port

#### Scenario: Durcissement retiré
- **GIVEN** une description par défaut : données inscriptibles, racine inscriptible, capacités non retirées, privilèges non bloqués, journal sans taille ou sans nombre de fichiers, port PostgreSQL publié
- **WHEN** les contrôles évaluent chacune
- **THEN** chacune échoue avec un motif qui la nomme

#### Scenario: Rafale de requêtes refusées
- **GIVEN** le service démarré
- **WHEN** mille requêtes sans jeton lui sont envoyées en moins d'une minute
- **THEN** toutes sont refusées et le journal du conteneur ne gagne pas plus de deux lignes pour ce motif

### Requirement: Le jeton de l'explorateur n'apparaît pas dans les preuves de qualification
La qualification de l'explorateur SHALL NOT écrire le jeton de session ni le mot de passe PostgreSQL dans sa sortie, dans un argument de processus ni dans un fichier de preuve. Elle SHALL chercher les deux valeurs dans les fichiers de preuve avant de réussir, et SHALL échouer si l'une y figure.

#### Scenario: Preuves conservées
- **GIVEN** une qualification réussie
- **WHEN** ses fichiers de preuve sont relus
- **THEN** le journal conservé porte une marque de retrait à la place du jeton, et aucune des deux valeurs n'apparaît

#### Scenario: Secret laissé dans une preuve
- **GIVEN** un dossier de preuves où l'un des fichiers contient le jeton
- **WHEN** le contrôle final est exécuté
- **THEN** il échoue en nommant le fichier, sans répéter la valeur
