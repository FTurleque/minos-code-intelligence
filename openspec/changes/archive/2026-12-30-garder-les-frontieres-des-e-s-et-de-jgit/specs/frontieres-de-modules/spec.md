# Delta — frontieres-de-modules

## ADDED Requirements

### Requirement: Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique
`check-module-boundaries.py` SHALL refuser une source de production de `com.minos.io`, sous-packages compris, qui nomme un type `com.minos` hors de ce package et d'une liste fermée. L'import simple, statique ou joker et le nom qualifié comptent ; les commentaires et les littéraux ne comptent pas. Une entrée de la liste que plus rien n'emploie, et un package introuvable ou vide, SHALL être refusés.

#### Scenario: Une primitive nomme un port de stockage
- **GIVEN** un arbre où une classe de `com.minos.io` importe un type de `com.minos.storage`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme le fichier et le type
- **AND** le même arbre sans cet import passe

#### Scenario: Import joker d'un package dont un type est permis
- **GIVEN** une classe de `com.minos.io` qui importe `com.minos.domain.*`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme l'import

#### Scenario: Sous-package de com.minos.io
- **GIVEN** une classe de `com.minos.io.support` qui écrit un nom qualifié de `com.minos.registry`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme le fichier

#### Scenario: Entrée périmée
- **GIVEN** une liste fermée qui contient un type qu'aucune source de `com.minos.io` ne nomme
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme cette entrée

#### Scenario: Package introuvable
- **GIVEN** un arbre sans source sous `com.minos.io` dans `minos-engine`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 au lieu de réussir sur un ensemble vide

### Requirement: JGit n'est nommé en production que par le module d'intégration Git
`check-module-boundaries.py` SHALL refuser un POM autre que celui de `minos-integration-git`, POM racine compris, qui déclare une dépendance de groupe `org.eclipse.jgit` ou aux coordonnées non littérales, quelle que soit sa portée, et une source de production d'un autre module qui nomme un type `org.eclipse.jgit`. Le garde SHALL échouer si aucune source de production de `minos-integration-git` ne nomme JGit. Les sources de test SHALL rester libres.

#### Scenario: JGit déclaré par un autre module
- **GIVEN** un arbre où le POM de `minos-application` déclare une dépendance de groupe `org.eclipse.jgit`, y compris dans un `<profile>` ou un `<dependencyManagement>`, ou le POM racine
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme le POM

#### Scenario: Coordonnées écrites avec une propriété
- **GIVEN** un arbre où le POM de `minos-application` déclare une dépendance dont le `groupId` ou l'`artifactId` contient une propriété Maven
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1, nomme le POM et demande des coordonnées littérales

#### Scenario: JGit nommé par une source de la racine de composition
- **GIVEN** un arbre où une classe de production de `minos-bootstrap`, qui voit JGit par transitivité, importe un type `org.eclipse.jgit`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et nomme le fichier et le type

#### Scenario: JGit dans un test
- **GIVEN** un arbre où une classe de test de `minos-api` importe un type `org.eclipse.jgit`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Règle devenue aveugle
- **GIVEN** un arbre où aucune source de production de `minos-integration-git` ne nomme `org.eclipse.jgit`
- **WHEN** le garde est exécuté
- **THEN** il se termine avec le code 1 et dit que la règle ne lit plus rien
