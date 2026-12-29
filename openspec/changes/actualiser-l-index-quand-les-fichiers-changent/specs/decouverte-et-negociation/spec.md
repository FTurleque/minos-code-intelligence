## ADDED Requirements

### Requirement: La surveillance d'un projet est une commande explicite au premier plan
`minos watch <projet>` SHALL surveiller les fichiers visibles d'un projet enregistré et mettre son index à jour par l'orchestration d'indexation existante, jusqu'à son arrêt demandé, avec le code 0. Une surveillance SHALL NOT être lancée par le MCP, par une autre commande ou à l'installation. Un projet inconnu ou qui ne peut pas être indexé sur ce poste SHALL être refusé au démarrage, avec le code 1.

#### Scenario: Fichier modifié
- **GIVEN** un projet indexé et surveillé
- **WHEN** un fichier source est modifié, puis que la période de calme s'écoule
- **THEN** une indexation est exécutée, le snapshot actif change et la commande l'annonce en une ligne

#### Scenario: Index périmé au démarrage
- **GIVEN** un projet dont un fichier a changé depuis la dernière indexation
- **WHEN** la surveillance démarre
- **THEN** une indexation est exécutée sans attendre une nouvelle modification

#### Scenario: Projet non indexable ici
- **GIVEN** un poste Windows natif et un projet Java
- **WHEN** `minos watch <projet>` est exécuté
- **THEN** la commande sort avec le code 1 et la raison rendue par `minos index`, sans commencer à surveiller

#### Scenario: Le MCP ne surveille pas
- **GIVEN** un serveur MCP ouvert sur un projet indexé
- **WHEN** un fichier source est modifié et qu'un outil est appelé
- **THEN** aucun run d'indexation n'est créé et `minos_snapshot_freshness` répond `STALE`

### Requirement: Une rafale de modifications donne une seule indexation
La surveillance SHALL attendre qu'aucune modification visible ne survienne pendant la période de calme avant d'indexer. Elle SHALL exécuter au plus une indexation à la fois pour le projet. Une modification d'un fichier ignoré par la politique d'exclusion du projet SHALL NOT déclencher d'indexation.

#### Scenario: Changement de branche
- **GIVEN** un projet surveillé
- **WHEN** cent fichiers changent à un intervalle inférieur à la période de calme
- **THEN** une seule indexation est exécutée et son snapshot contient l'état final des cent fichiers

#### Scenario: Fichier ignoré
- **GIVEN** un projet dont `.gitignore` exclut `build/`
- **WHEN** des fichiers sont écrits dans `build/`, puis un fichier source est modifié
- **THEN** aucun run n'est créé après les premières écritures et un seul l'est après la seconde

### Requirement: Une modification pendant l'indexation donne un seul rattrapage
Les modifications survenues pendant une indexation SHALL donner une seule indexation de rattrapage, après une nouvelle période de calme. Sans modification nouvelle, la surveillance SHALL NOT relancer d'indexation, même si la précédente a échoué ou n'a pas promu l'empreinte de référence.

#### Scenario: Modification en cours d'indexation
- **GIVEN** une indexation en cours lancée par la surveillance
- **WHEN** trois fichiers sont modifiés avant sa fin, puis plus aucun
- **THEN** une seule indexation de rattrapage suit, elle promeut l'empreinte et aucun autre run n'est créé

#### Scenario: Arbre stable
- **GIVEN** un projet surveillé dont l'index est à jour
- **WHEN** plusieurs périodes de calme s'écoulent sans modification
- **THEN** aucun run n'est créé

### Requirement: Une perte d'événements de fichiers est rattrapée ou refusée
Quand des événements ont pu être perdus, la surveillance SHALL relire l'arbre et indexer seulement si l'empreinte diffère de celle de la dernière tentative. Quand elle ne peut pas couvrir tout l'arbre visible, elle SHALL s'arrêter avec le code 1 et une raison actionnable. Elle SHALL NOT continuer en couvrant une partie de l'arbre sans le dire.

#### Scenario: Débordement
- **GIVEN** une source d'événements de test qui signale un débordement après une modification non transmise
- **WHEN** la surveillance traite ce signal
- **THEN** elle relit l'arbre et exécute une seule indexation

#### Scenario: Débordement après un échec
- **GIVEN** une surveillance dont la dernière indexation a échoué, et un arbre inchangé depuis
- **WHEN** la source d'événements signale un débordement
- **THEN** l'arbre est relu et aucun run n'est créé
- **AND** le même signal après une modification non transmise donne une seule indexation

#### Scenario: Répertoire créé après le démarrage
- **GIVEN** un projet surveillé
- **WHEN** un répertoire est créé avec un fichier source déjà présent, puis que ce fichier est modifié
- **THEN** le snapshot actif contient l'état final de ce fichier

#### Scenario: Limite du système atteinte
- **GIVEN** un système qui refuse une surveillance supplémentaire
- **WHEN** la surveillance démarre ou qu'un répertoire est créé
- **THEN** la commande sort avec le code 1, nomme la limite et ne rend aucun chemin absolu

### Requirement: Un échec d'indexation surveillée garde le snapshot actif
Quand une indexation lancée par la surveillance échoue, le snapshot actif SHALL rester celui d'avant, l'échec SHALL être annoncé avec sa raison publique et la surveillance SHALL continuer. Elle SHALL NOT réessayer avant une nouvelle modification, signalée ou constatée par une relecture. Un arrêt demandé pendant une indexation SHALL laisser le projet dans un état que `minos index` sait reprendre.

#### Scenario: Provider en échec
- **GIVEN** un projet surveillé dont le fichier modifié fait échouer l'indexeur
- **WHEN** la période de calme s'écoule
- **THEN** l'échec est annoncé, le snapshot actif est inchangé et aucun autre run n'est créé avant une nouvelle modification
- **AND** une modification qui corrige le fichier donne un nouveau snapshot actif

#### Scenario: Arrêt pendant une indexation
- **GIVEN** une indexation lancée par la surveillance
- **WHEN** l'arrêt est demandé, puis `minos index <projet>` exécuté
- **THEN** le snapshot actif d'avant est resté lisible entre les deux et l'indexation réussit
