## ADDED Requirements

### Requirement: Chaque greffon Gradle déclaré par le plugin est verrouillé à sa version
Tout greffon déclaré avec une version dans un bloc `plugins` de `minos-intellij/build.gradle.kts` ou `minos-intellij/settings.gradle.kts` SHALL être verrouillé à cette version, par son marqueur `<id>:<id>.gradle.plugin`, dans `minos-intellij/buildscript-gradle.lockfile`. `check-toolchain-baseline.py` SHALL échouer sur une autre version, un greffon absent du verrou, une déclaration ou une ligne de verrou non lisible, et un fichier absent.

#### Scenario: Greffon monté sans son verrou
- **GIVEN** une copie du dépôt où seule la version de `com.github.spotbugs` change dans `minos-intellij/build.gradle.kts`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme le greffon, la version déclarée et la version verrouillée

#### Scenario: Greffon absent du verrou
- **GIVEN** l'auto-test du gate, avec un greffon déclaré dans `build.gradle.kts`, puis dans `settings.gradle.kts`, sans marqueur dans le verrou
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier, la ligne et le greffon

#### Scenario: Déclaration non lisible
- **GIVEN** l'auto-test du gate, avec `alias(libs.plugins.spotbugs)`, une version lue dans une variable, un greffon tiers sans version, puis un bloc `plugins` absent ou non refermé
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, aucun n'est ignoré en silence

#### Scenario: Déclarations au HEAD
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
- **AND** les greffons du cœur de Gradle, sans version, et un greffon cité en commentaire ne sont pas comparés

### Requirement: Chaque coordonnée du verrou des greffons a une somme SHA-256
Chaque coordonnée `groupe:nom:version` de `minos-intellij/buildscript-gradle.lockfile` SHALL avoir au moins une somme SHA-256, sur un artefact quelconque (JAR, POM ou `.module`), dans `minos-intellij/gradle/verification-metadata.xml`. `check-toolchain-baseline.py` SHALL échouer en nommant la coordonnée sans somme, et sur des métadonnées qui ne sont pas du XML lisible.

#### Scenario: Verrou monté sans ses sommes
- **GIVEN** une copie du dépôt où la déclaration et le verrou du greffon SpotBugs passent à une version sans composant dans les métadonnées
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme chaque coordonnée sans somme

#### Scenario: Somme retirée, mal formée ou en commentaire
- **GIVEN** l'auto-test du gate, avec un composant dont la somme est absente, puis tronquée, puis le composant mis en commentaire XML
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé en nommant la coordonnée

#### Scenario: Coordonnée sans JAR
- **GIVEN** l'auto-test du gate, avec une coordonnée de plateforme (bom) ou un marqueur de greffon dont les métadonnées ne portent que la somme du POM
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate que la coordonnée est acceptée

#### Scenario: Métadonnées illisibles
- **GIVEN** l'auto-test du gate, avec un `verification-metadata.xml` dont une balise n'est pas refermée
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate le refus et le message qui nomme le fichier
