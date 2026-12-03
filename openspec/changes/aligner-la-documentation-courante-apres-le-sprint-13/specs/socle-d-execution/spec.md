## ADDED Requirements

### Requirement: Le numéro de Temurin écrit dans la documentation courante est celui de la baseline
Dans la liste fermée `MAVEN_DOCUMENTS` de `check-toolchain-baseline.py`, tout numéro de Temurin écrit (`Temurin N`, `Temurin **N**`, `eclipse-temurin:N`) SHALL être le majeur de la baseline Java du produit. Le gate SHALL échouer sur un autre majeur et sur un document de la liste absent.

#### Scenario: Temurin d'un autre majeur
- **GIVEN** l'auto-test du gate, avec une copie de `STATUS.md` qui écrit « base Temurin 25 JRE » sous une baseline 21, puis une copie de la politique de toolchain qui écrit `Temurin **25**`
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier, la ligne et le majeur attendu
- **AND** les mêmes copies qui écrivent « Temurin 21 » et `Temurin **21**` sont acceptées

#### Scenario: Documentation du dépôt
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
