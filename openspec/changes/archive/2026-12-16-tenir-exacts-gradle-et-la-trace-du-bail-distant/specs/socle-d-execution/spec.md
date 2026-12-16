## ADDED Requirements

### Requirement: Les versions de Gradle écrites dans la documentation courante sont celles du wrapper
Dans la liste fermée `MAVEN_DOCUMENTS` de `check-toolchain-baseline.py`, toute version écrite après le mot Gradle, séparée de lui par des espaces, du gras, des backticks ou un retour à la ligne, SHALL être celle du wrapper de `minos-intellij`. La version d'un autre outil SHALL NOT être lue. Le gate SHALL échouer sur une autre version, en nommant le fichier, la ligne et la version attendue.

#### Scenario: Version périmée dans l'état du produit
- **GIVEN** une copie du dépôt où `docs/project/governance/STATUS.md` écrit « Gradle 9.9.3 » alors que le wrapper télécharge 9.9.4
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `STATUS.md`, la ligne, 9.9.3 et 9.9.4

#### Scenario: Autres écritures de la version
- **GIVEN** l'auto-test du gate, avec dans un document de la liste « Gradle **9.9.3** », « Gradle » suivi de 9.9.3 entre backticks, « gradle 9.9.3 », « Gradle 9.9 » sans correctif, puis « Gradle » en fin de ligne suivi de « 9.9.3 » à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne qui porte le numéro
- **AND** chaque même écriture avec la version du wrapper est acceptée

#### Scenario: Version d'un autre outil
- **GIVEN** l'auto-test du gate, avec « Gradle / IntelliJ Platform 2026.1 », « Gradle, Java 21 », « IntelliJ Platform Gradle Plugin 2.6.0 » et « `build.gradle.kts`) et `gson-2.14.0.jar` »
- **WHEN** le même auto-test est exécuté
- **THEN** aucune de ces écritures n'est refusée

#### Scenario: Dépôt après correction
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
