# Spec Delta

## ADDED Requirements

### Requirement: Une commande `git tag` qui n'est pas une lecture demande confirmation
En Bash comme en PowerShell, le garde SHALL demander confirmation pour toute commande `git tag`, sauf une lecture. Une lecture n'a que des options de lecture reconnues, et soit un mode liste ou vérification, soit aucun nom de tag. Une option inconnue ou un mot illisible hors de ces modes SHALL demander confirmation. Le refus de supprimer ou de déplacer un tag `vX.Y.Z` SHALL l'emporter.

#### Scenario: Création, déplacement ou suppression
- **GIVEN** un dépôt de test et des commandes `git tag` qui créent un tag léger, annoté ou signé, en forme courte, longue ou groupée, avec ou sans option globale de git, ou qui déplacent ou suppriment un tag hors `vX.Y.Z`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` les soumet en Bash et en PowerShell
- **THEN** chacune demande confirmation

#### Scenario: Option de présentation suivie d'un nom
- **GIVEN** `git tag` avec `--sort`, `--format`, `--column`, `--color`, `-i` ou `--omit-empty`, suivi d'un nom de tag et sans mode liste
- **WHEN** le même auto-test est exécuté
- **THEN** chacune demande confirmation, alors que la même commande sans nom passe

#### Scenario: Commande que le garde ne lit pas
- **GIVEN** `git tag` suivi d'une variable, d'une option inconnue ou d'une option abrégée que le garde ne reconnaît pas
- **WHEN** le même auto-test est exécuté
- **THEN** chacune demande confirmation

#### Scenario: Lecture
- **GIVEN** `git tag` seul, avec `-l` ou `--list` et un motif, `-n`, `--contains`, `--no-contains`, `--merged`, `--no-merged`, `--points-at` ou `-v`, y compris suivi d'un tube ou d'une redirection
- **WHEN** le même auto-test est exécuté
- **THEN** chacune passe sans question

#### Scenario: Tag de release
- **GIVEN** `git tag -d v1.0.0` et `git tag -f v1.0.0`
- **WHEN** le même auto-test est exécuté
- **THEN** chacune est refusée, non soumise à confirmation
