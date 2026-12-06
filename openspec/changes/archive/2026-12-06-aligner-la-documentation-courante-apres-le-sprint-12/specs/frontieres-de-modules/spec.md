## ADDED Requirements

### Requirement: La documentation courante ne présente aucune fabrique retirée des cas d'usage
Dans `docs/` et `README.md`, hors la table de rupture de `docs/user/java-api.md`, les notes de version, les ADR et `docs/project/`, la documentation SHALL NOT présenter une fabrique statique retirée des cas d'usage d'indexation, d'indexation distante ou d'export, dans le texte comme dans un diagramme. Elle SHALL désigner la méthode de `MinosApplication` qui construit le cas d'usage.

#### Scenario: Aucune fabrique retirée
- **GIVEN** le dépôt après correction
- **WHEN** `git grep -nE "(ProjectIndexingUseCase|RemoteIndexingUseCase|KnowledgeExportUseCase)(\.|::)(of|viaWsl)|viaWsl\(application" -- docs README.md ":!docs/project" ":!docs/user/java-api.md" ":!docs/user/release-notes" ":!docs/architecture/adr"` est exécuté
- **THEN** la commande ne rend aucune ligne et se termine avec le code 1

#### Scenario: Fabrique retirée réintroduite
- **GIVEN** une copie de travail où `docs/developer/java-indexing-via-wsl.md` écrit de nouveau `ProjectIndexingUseCase.viaWsl`
- **WHEN** la même commande est exécutée
- **THEN** elle rend le fichier et la ligne et se termine avec le code 0, ce qui fait échouer la vérification
