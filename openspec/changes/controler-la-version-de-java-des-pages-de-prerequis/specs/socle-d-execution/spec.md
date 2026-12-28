## ADDED Requirements

### Requirement: La version majeure de Java écrite dans les pages de prérequis est celle de la baseline
Dans la liste fermée des pages qui donnent un prérequis d'installation ou de construction, tout majeur écrit après « JDK » ou « Java », séparé par des espaces, du gras, des backticks ou un retour à la ligne, SHALL être celui de `maven.compiler.release` du POM racine. Un mot précédé d'une lettre, d'un chiffre ou d'un tiret n'est pas lu. `check-toolchain-baseline.py` SHALL échouer sinon, en nommant la page, la ligne et le majeur attendu, et sur une page de la liste absente.

#### Scenario: Majeur périmé
- **GIVEN** l'auto-test du gate, avec une baseline 21 et une page de la liste qui écrit « JDK     24.x uniquement », « Java 24 », « Java **24** », « java 24 », « JDK » suivi de 24 entre backticks, puis « Java » en fin de ligne suivi de 24 à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne qui porte le nombre et 21
- **AND** chaque même écriture avec 21 est acceptée

#### Scenario: Écriture sans rapport
- **GIVEN** le même auto-test, avec « Java `[21,22)` », « API Java v1 », « JavaScript 24 », « scip-java            0.13.2 », « Java, 24 heures » et « Java 21 ou plus récent »
- **WHEN** l'auto-test est exécuté
- **THEN** aucune de ces écritures n'est refusée

#### Scenario: Page de la liste absente
- **GIVEN** le même auto-test, avec un arbre où une page de la liste manque
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé, message nommant la page

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, dont `docs/user/installation.md` demande un JDK 21
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté
- **THEN** il se termine avec le code 0
