## ADDED Requirements

### Requirement: L'installation native de scip-java sous Windows est refusée avant tout travail
Tant que l'exécution de scip-java sous le bac à sable AppContainer n'est pas qualifiée, `minos tools install scip-java` SHALL échouer sous Windows natif sans rien télécharger, poser ni lancer. L'amorçage des outils embarqués n'en fait pas partie. Le message SHALL dire que cette exécution n'est pas qualifiée et nommer `minos index <project> --via-wsl` ; il MUST NOT nommer le runtime Docker ni dire l'installation incomplète.

#### Scenario: Répertoire vide
- **GIVEN** sous Windows, un `MINOS_HOME` sans outil, une installation sans outils embarqués et un `cs` dans le `PATH`
- **WHEN** l'installation de scip-java est demandée
- **THEN** elle échoue en nommant `--via-wsl`, `MINOS_HOME/tools` n'existe pas et `cs` n'a pas été lancé

#### Scenario: Outils déjà en place
- **GIVEN** sous Windows, scip-java dont tous les fichiers sont en place
- **WHEN** l'installation de scip-java est demandée
- **THEN** elle échoue avec le même message, les fichiers sont inchangés et l'état reste `BLOCKED`

#### Scenario: Linux inchangé
- **GIVEN** sous Linux, un Coursier dont le classpath résolu diffère du verrou
- **WHEN** l'installation de scip-java est demandée
- **THEN** le classpath est résolu puis refusé par la vérification du verrou, sans mention de Windows
