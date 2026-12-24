## MODIFIED Requirements

### Requirement: Une synchronisation sans changement n'écrit rien
Quand l'index sémantique en place est prêt et que son snapshot, son provider, son modèle, ses dimensions et sa version de documents sont ceux de la cible, la synchronisation SHALL se terminer sans construire de document, sans demander d'embedding et sans écrire dans le store.

#### Scenario: Indexation sans changement
- **GIVEN** un index sémantique prêt pour le snapshot actif et un store à compteurs
- **WHEN** `minos index` se termine en `NO_CHANGES` et déclenche la synchronisation
- **THEN** les compteurs de documents construits, d'embeddings demandés et d'écritures valent 0

#### Scenario: Modèle changé
- **GIVEN** un index prêt pour le même snapshot mais un autre modèle d'embeddings
- **WHEN** la synchronisation est exécutée
- **THEN** elle suit le chemin complet et l'index final porte le nouveau modèle

#### Scenario: Version des documents changée
- **GIVEN** un index prêt pour le même snapshot et le même modèle, écrit avec une version de documents antérieure
- **WHEN** la synchronisation est exécutée
- **THEN** les documents sont reconstruits et l'index final porte la version courante
- **AND** un embedding n'est demandé que pour les documents dont le contenu a changé

#### Scenario: Index écrit avant l'enregistrement de la version
- **GIVEN** un index local ou PostgreSQL sans version de documents
- **WHEN** son état est lu
- **THEN** il est lu en version 1, et reste prêt tant que la version courante est 1
