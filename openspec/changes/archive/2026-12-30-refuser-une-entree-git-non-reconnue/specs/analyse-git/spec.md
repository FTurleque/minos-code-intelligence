## ADDED Requirements

### Requirement: Une entrée .git non reconnue ne laisse pas la place au dépôt parent
La recherche du dépôt SHALL s'arrêter à la première entrée `.git`. Quand cette entrée n'est pas reconnue comme un dépôt, la lecture SHALL être refusée par le message d'un dépôt inutilisable ; elle SHALL NOT rendre l'activité d'un dépôt parent ni répondre que le projet n'est pas dans un dépôt Git.

#### Scenario: Entrée non reconnue sous un dépôt
- **GIVEN** un dépôt parent et un sous-dossier dont `.git` est un répertoire vide, un fichier vide ou un fichier d'une autre forme
- **WHEN** `inspect` est appelé sur le sous-dossier ou plus bas
- **THEN** le refus d'un dépôt inutilisable est rendu

#### Scenario: Sous-dossier sans entrée
- **GIVEN** un sous-dossier d'un dépôt, sans entrée `.git`
- **WHEN** `inspect` est appelé
- **THEN** le dépôt parent est rendu avec `REPOSITORY_ABOVE_PROJECT_ROOT`
