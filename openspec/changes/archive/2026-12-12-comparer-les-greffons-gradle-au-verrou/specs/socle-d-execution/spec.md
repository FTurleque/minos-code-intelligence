## MODIFIED Requirements

### Requirement: Le numéro de Temurin écrit dans la documentation courante est celui de la baseline
Dans la liste fermée `MAVEN_DOCUMENTS` de `check-toolchain-baseline.py`, tout majeur écrit après Temurin SHALL être celui de la baseline Java du produit, quels que soient la casse, le tiret, `JDK` ou `JRE`, le gras, les backticks ou un retour à la ligne, y compris les majeurs joints au premier (« 21 ou 25 »). Un nombre de date, de durée ou de version d'un autre outil SHALL NOT être lu. Le gate SHALL échouer sur un autre majeur et sur un document de la liste absent.

#### Scenario: Temurin d'un autre majeur
- **GIVEN** l'auto-test du gate, avec une copie de `STATUS.md` qui écrit « base Temurin 25 JRE » sous une baseline 21, puis une copie de la politique de toolchain qui écrit `Temurin **25**`
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier, la ligne et le majeur attendu
- **AND** les mêmes copies qui écrivent « Temurin 21 » et `Temurin **21**` sont acceptées

#### Scenario: Autres écritures du majeur
- **GIVEN** l'auto-test du gate, avec « temurin 25 », « Temurin-25 », « Temurin JDK 25 », « Temurin JRE 25 », « Temurin » suivi de 25 entre backticks, et « Temurin » suivi de 25 à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne qui porte le nombre
- **AND** chaque même écriture avec 21 est acceptée

#### Scenario: Second majeur d'une énumération
- **GIVEN** l'auto-test du gate, avec « Temurin 21 ou 25 », « Temurin 21/25 », « Temurin 21 et 25 » et « Temurin 21, 25 »
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé pour le seul majeur 25

#### Scenario: Nombre sans rapport
- **GIVEN** l'auto-test du gate, avec « Temurin 21, 25 octobre 2026 », « Temurin 21 et 12 mois », « Temurin 21, 24.04 », « Temurin 21, Maven 3.9.16 », « Temurin » suivi du numéro de l'élément suivant d'une liste, et un nombre séparé de « Temurin » par une ligne vide
- **WHEN** le même auto-test est exécuté
- **THEN** aucun de ces nombres n'est lu comme un majeur

#### Scenario: Documentation du dépôt
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
