# Spec Delta

## ADDED Requirements

### Requirement: Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance
Une dérogation d'un fichier `osv-scanner.toml` versionné SHALL nommer un seul avis, sa raison et une date d'échéance. Elle SHALL NOT masquer un autre avis de la même version. Une dérogation dont l'avis ne vise plus aucune version verrouillée de son dossier SHALL être retirée.

#### Scenario: Avis dérogé
- **GIVEN** le dépôt, dont `minos-intellij/buildscript-gradle.lockfile` et `minos-intellij/gradle/verification-metadata.xml` portent `undertow-core` 2.4.4.Final
- **WHEN** OSV-Scanner est exécuté avec les arguments du job de pull request, avant l'échéance
- **THEN** l'analyse réussit et sa sortie dit que GHSA-3x3v-w654-m28m est ignoré avec sa raison

#### Scenario: Autre avis de la même version
- **GIVEN** une copie du dépôt où la dérogation d'`undertow-core` nomme un autre avis que celui qu'OSV rend pour cette version
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** l'analyse échoue et nomme `undertow-core` et GHSA-3x3v-w654-m28m

#### Scenario: Échéance atteinte
- **GIVEN** une copie du dépôt où l'échéance de la dérogation d'`undertow-core` est la date du jour
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** l'analyse échoue et nomme l'avis

#### Scenario: Dérogation devenue inutile
- **GIVEN** le dépôt sans `osv-scanner.toml` à côté des verrous npm livrés
- **WHEN** OSV-Scanner est exécuté avec les mêmes arguments
- **THEN** les deux verrous npm figurent parmi les sources analysées et aucun avis n'est signalé sur `glob` 7.2.3
