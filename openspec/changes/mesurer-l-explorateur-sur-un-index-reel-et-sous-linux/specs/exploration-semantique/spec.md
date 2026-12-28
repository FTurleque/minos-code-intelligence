## ADDED Requirements

### Requirement: Le banc sémantique mesure un index existant sans le modifier
Le banc sémantique SHALL pouvoir mesurer les routes de l'explorateur sur l'index `READY` d'un projet d'un `MINOS_HOME` existant, en stockage local ou PostgreSQL. Le harnais SHALL NOT y écrire de projet, de snapshot, d'index ni de projection. La préparation d'une projection SHALL être refusée et nommée dans le résultat, sauf si l'opérateur la demande explicitement. Le résultat SHALL donner l'état de la projection et son nombre de points.

#### Scenario: Index local existant
- **GIVEN** un `MINOS_HOME` de la version courante, avec un projet dont l'index sémantique est `READY`
- **WHEN** le banc est exécuté sur ce projet sans demande de préparation
- **THEN** chaque route est mesurée, le résultat dit si une projection existe et combien de points la route a servis, et les fichiers du registre, des snapshots, de l'index et des projections sont inchangés octet pour octet

#### Scenario: Index sans projection
- **GIVEN** un index `READY` sans projection préparée
- **WHEN** le banc est exécuté sans demande de préparation
- **THEN** le résultat porte l'état « absente » et zéro point, à côté des latences de la route des points

#### Scenario: Index PostgreSQL existant
- **GIVEN** un `MINOS_HOME` configuré pour PostgreSQL, avec un index `READY`
- **WHEN** le banc est exécuté sans demande de préparation
- **THEN** chaque route est mesurée, et le snapshot, la date de construction et le nombre de documents de l'index sont les mêmes avant et après

#### Scenario: Préparation non demandée
- **GIVEN** la même exécution
- **WHEN** le résultat est lu
- **THEN** la section de préparation porte une ligne de refus qui nomme l'option à passer, sans mesure, et ce refus seul laisse un code de sortie nul

#### Scenario: Préparation demandée
- **GIVEN** le même index et l'option de préparation
- **WHEN** le banc est exécuté
- **THEN** la préparation est mesurée et la projection est publiée dans ce `MINOS_HOME`

#### Scenario: Index non prêt
- **GIVEN** un projet dont l'index sémantique est absent ou obsolète
- **WHEN** le banc est exécuté sur ce projet
- **THEN** il refuse toutes les sections en nommant l'état de l'index, et se termine par un code non nul

#### Scenario: Index existant et jeu synthétique demandés ensemble
- **GIVEN** une exécution qui demande un index existant et un jeu synthétique
- **WHEN** le harnais lit ses arguments
- **THEN** il les refuse comme une erreur d'usage, avant toute mesure

### Requirement: Le résultat d'un index existant ne nomme ni projet ni chemin
Les fichiers `result.tsv`, `summary.json` et `environment.txt` d'une mesure sur un index existant SHALL désigner cet index par son stockage, son nombre de documents, sa dimension et l'identifiant de son provider d'embeddings. Ils SHALL NOT contenir le nom ni l'identifiant du projet, un chemin du poste, une clé de document ni un contenu indexé, même en cas de refus.

#### Scenario: Mesure réussie
- **GIVEN** un projet dont le nom, la racine, les fichiers et les contenus portent chacun un marqueur
- **WHEN** le banc mesure son index
- **THEN** aucun marqueur n'apparaît dans les trois fichiers

#### Scenario: Projet introuvable
- **GIVEN** une référence de projet qui ne désigne aucun projet enregistré
- **WHEN** le banc est exécuté
- **THEN** la ligne de refus dit que le projet est introuvable sans reprendre la référence, et le code de sortie est non nul

## MODIFIED Requirements

### Requirement: Le banc de scalabilité produit une référence pour la projection et les routes de l'explorateur
Le banc `benchmarks/scalability/` SHALL mesurer, sous Windows et sous Linux, sur des index sémantiques de tailles et de dimension déclarées dans sa configuration, la préparation d'une projection et chaque route de lecture de l'explorateur servie en HTTP sur la boucle locale, pour le stockage local et pour PostgreSQL. Il SHALL écrire ses résultats hors du dépôt et SHALL NOT s'exécuter pendant `mvn verify`.

#### Scenario: Mesure sur le stockage local
- **GIVEN** la configuration sémantique du banc et un dossier de sortie hors du dépôt
- **WHEN** le script de lancement du banc sémantique est exécuté
- **THEN** `result.tsv` contient, pour chaque taille d'index, la durée, le nombre de parcours de l'index, les vecteurs lus et la mémoire de travail de pointe de la préparation, puis la latence p50 et p95, les octets alloués par requête et le tas retenu des routes liste, détail, voisins, état de projection, points et recherche
- **AND** `git status --porcelain` du dépôt est inchangé

#### Scenario: Deux exécutions comparables
- **GIVEN** deux exécutions du banc avec la même configuration et la même graine
- **WHEN** leurs résultats sont comparés
- **THEN** le nombre de documents, le nombre de passes et le nombre de vecteurs lus sont identiques

#### Scenario: Sortie dans le dépôt refusée
- **GIVEN** un dossier de sortie situé dans le dépôt
- **WHEN** le script de lancement est exécuté
- **THEN** il se termine avec un code non nul avant toute mesure et n'écrit aucun fichier

#### Scenario: Banc absent du build
- **GIVEN** `./mvnw -B -ntp -pl minos-explorer -am test`
- **WHEN** le rapport Surefire est lu
- **THEN** la classe principale du banc n'y figure pas comme test

#### Scenario: Lancement sous Linux
- **GIVEN** un hôte Linux avec PowerShell 7 et un JDK 21
- **WHEN** le script de lancement est exécuté avec un dossier de sortie hors du dépôt
- **THEN** il compile le harnais par `mvnw`, écrit les mêmes fichiers que sous Windows, et `environment.txt` porte le système, le processeur et la mémoire de l'hôte

#### Scenario: Lancement sous Windows
- **GIVEN** un hôte Windows
- **WHEN** le script est exécuté par Windows PowerShell 5.1, puis par PowerShell 7
- **THEN** les deux exécutions passent les mêmes arguments au harnais, hors identifiant d'exécution et chemins de sortie
