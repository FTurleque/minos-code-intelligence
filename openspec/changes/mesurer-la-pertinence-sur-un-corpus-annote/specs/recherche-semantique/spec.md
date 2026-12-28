## ADDED Requirements

### Requirement: Le corpus de pertinence est versionné et gelé par empreinte
Le dépôt SHALL porter un corpus de 80 à 100 requêtes annotées, chacune avec un identifiant unique, une catégorie, une langue, une partition (`development` ou `reserved`) et ses fichiers attendus. Un corpus gelé SHALL ne contenir que des annotations relues, et son contenu SHALL correspondre à l'empreinte enregistrée à côté de lui. Une version gelée sur la base de fusion SHALL rester inchangée ; un changement SHALL prendre un numéro de version nouveau.

#### Scenario: Corpus gelé valide
- **GIVEN** le corpus gelé du dépôt
- **WHEN** `python scripts/quality/check-retrieval-corpus.py` est exécuté
- **THEN** il se termine avec le code 0 et affiche le nombre de requêtes par catégorie et par partition

#### Scenario: Annotation modifiée après le gel
- **GIVEN** une copie du corpus gelé dont un fichier attendu a été changé
- **WHEN** le contrôle est exécuté sur cette copie
- **THEN** il se termine avec un code non nul et demande une version nouvelle

#### Scenario: Corpus et empreinte modifiés ensemble
- **GIVEN** une branche qui change une annotation d'une version gelée sur la base de fusion avec `origin/main`, et recalcule son empreinte
- **WHEN** le contrôle est exécuté
- **THEN** il se termine avec un code non nul et demande une version nouvelle

#### Scenario: Base de fusion introuvable
- **GIVEN** un dépôt sans référence `origin/main`
- **WHEN** le contrôle est exécuté
- **THEN** il se termine avec un code non nul et dit que l'immuabilité n'a pas pu être vérifiée

#### Scenario: Annotation non relue
- **GIVEN** un corpus déclaré gelé dont une annotation n'est pas marquée relue
- **WHEN** le contrôle est exécuté
- **THEN** il se termine avec un code non nul et nomme l'identifiant de la requête

#### Scenario: Bornes de taille
- **GIVEN** quatre corpus valides de 79, 80, 100 et 101 requêtes
- **WHEN** le contrôle est exécuté sur chacun
- **THEN** ceux de 80 et 100 sont acceptés, ceux de 79 et 101 refusés

#### Scenario: Catégorie absente d'une partition
- **GIVEN** un corpus dont une catégorie n'a aucune requête réservée
- **WHEN** le contrôle est exécuté
- **THEN** il se termine avec un code non nul et nomme la catégorie

#### Scenario: Fins de ligne de Windows
- **GIVEN** le corpus gelé extrait avec des fins de ligne CRLF
- **WHEN** le contrôle est exécuté
- **THEN** l'empreinte est la même et le contrôle est accepté

### Requirement: Le banc de pertinence mesure chaque catégorie séparément
Le banc de pertinence SHALL rendre, pour chaque catégorie et chaque partition demandée, le nombre de requêtes, le rappel à 10, le rang réciproque et le nDCG à 10 de la recherche hybride, au grain du fichier. Les requêtes sans réponse attendue SHALL être comptées à part et SHALL NOT entrer dans une moyenne. La partition réservée SHALL n'être évaluée que sur demande explicite. Le banc SHALL NOT s'exécuter pendant `mvn verify`.

#### Scenario: Mesure sur les fixtures
- **GIVEN** les index SCIP TypeScript versionnés du dépôt et les requêtes qui les visent
- **WHEN** le banc est exécuté avec `local-hash`
- **THEN** le rapport porte une ligne par catégorie présente, avec les trois mesures et le nombre de requêtes

#### Scenario: Réponse connue
- **GIVEN** un corpus de test de deux requêtes d'une même catégorie, dont les fichiers attendus sont classés au rang 1 et au rang 2
- **WHEN** le banc est exécuté
- **THEN** le rappel à 10 vaut 1,0 et le rang réciproque 0,75

#### Scenario: Requête sans réponse
- **GIVEN** une requête dont la liste de fichiers attendus est vide et la catégorie `sans-reponse`
- **WHEN** le banc est exécuté
- **THEN** elle est comptée dans sa catégorie, sans rappel, rang ni nDCG, et les autres moyennes ne changent pas

#### Scenario: Partition réservée non demandée
- **GIVEN** le corpus gelé
- **WHEN** le banc est exécuté sans option de partition
- **THEN** seule la partition de développement est évaluée, et le rapport le dit

### Requirement: Une mesure de pertinence dit sur quoi elle porte
Un rapport de pertinence SHALL nommer la version et l'empreinte du corpus, la révision de chaque source, l'empreinte de chaque index SCIP lu, la révision de MINOS mesurée, le fournisseur de vecteurs, le modèle, les dimensions et le mode de classement rendu. Il SHALL NOT contenir de chemin absolu.

#### Scenario: Rapport complet
- **GIVEN** une exécution du banc avec `local-hash` à 384 dimensions
- **WHEN** le rapport est lu
- **THEN** chaque champ d'identité est présent et non vide, et les dimensions valent 384

#### Scenario: Chemin absolu absent
- **GIVEN** un dossier de travail et des sources désignés par un chemin absolu
- **WHEN** le rapport est écrit
- **THEN** aucun de ces chemins n'y figure, et les fichiers attendus y sont relatifs à leur source

### Requirement: Une mesure de pertinence non exécutée n'est jamais un succès
Quand une source, un index ou le fournisseur de vecteurs manque, le banc SHALL marquer la mesure concernée `NOT_RUN` avec sa cause, et SHALL se terminer avec un code non nul. Une catégorie que MINOS ne sait pas servir SHALL être marquée `NOT_SUPPORTED`. Aucun de ces états SHALL être rendu comme une valeur nulle dans une moyenne.

#### Scenario: Modèle appris injoignable
- **GIVEN** un fournisseur `ollama` configuré sur une adresse de bouclage où rien n'écoute
- **WHEN** le banc est exécuté
- **THEN** le rapport marque la mesure `NOT_RUN` avec la cause, sans valeur de rappel, et le code de sortie est non nul

#### Scenario: Catégorie non servie
- **GIVEN** une requête de la catégorie `documentation`, dont le fichier attendu ne porte aucun symbole
- **WHEN** le banc est exécuté sur un MINOS sans recherche dans la documentation
- **THEN** la catégorie est marquée `NOT_SUPPORTED`, et le code de sortie ne dépend pas d'elle

### Requirement: Une comparaison de pertinence échoue dès qu'une catégorie est dégradée
La comparaison de deux rapports SHALL être favorable seulement si, pour chaque catégorie mesurée, ni le rappel à 10 ni le rang réciproque du candidat n'est inférieur à celui de la référence. Elle SHALL refuser deux rapports dont le corpus, les sources, les index, le fournisseur, les dimensions ou la partition diffèrent, et tout rapport qui porte un `NOT_RUN`.

#### Scenario: Aucune catégorie dégradée
- **GIVEN** deux rapports comparables, le candidat étant égal ou supérieur partout
- **WHEN** `python scripts/quality/check-retrieval-corpus.py --compare <référence> <candidat>` est exécuté
- **THEN** le verdict est favorable et le code est 0

#### Scenario: Une seule catégorie dégradée
- **GIVEN** un candidat meilleur en moyenne, mais dont le rang réciproque baisse dans une catégorie
- **WHEN** la comparaison est exécutée
- **THEN** le verdict est défavorable, la catégorie et l'écart sont nommés, et le code est non nul

#### Scenario: Rapports non comparables
- **GIVEN** deux rapports, l'un à 384 dimensions et l'autre à 768
- **WHEN** la comparaison est exécutée
- **THEN** elle est refusée avec le nom du champ qui diffère, sans verdict

#### Scenario: Catégorie disparue
- **GIVEN** un candidat où une catégorie mesurée dans la référence est absente ou `NOT_SUPPORTED`
- **WHEN** la comparaison est exécutée
- **THEN** le verdict est défavorable et la catégorie est nommée
