## ADDED Requirements

### Requirement: Le README et le guide d'installation présentent la dernière release publiée
La dernière release est la version la plus haute des sections `## Release X.Y.Z` de `docs/project/governance/STATUS.md`. `README.md` et `docs/user/production-installation.md` SHALL nommer cette version, sa date et sa note, et SHALL NOT nommer une autre version publiée dans un titre ni sur une ligne contenant « dernière release ». `check-current-docs.py` SHALL échouer sinon, en nommant la page et la version, et si une release de `STATUS.md` est absente ou illisible.

#### Scenario: Page restée sur une release antérieure
- **GIVEN** l'auto-test du gate, avec un `README.md` puis un guide d'installation où la version, la date ou le lien vers la note de la dernière release est retiré
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la page et la version attendue

#### Scenario: Titre d'une autre version
- **GIVEN** le même auto-test, avec un titre « Installation Windows 1.0.1 » dans le `README.md`, puis « Release 1.0.1 — publiée » dans le guide
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Autre version annoncée comme dernière release
- **GIVEN** le même auto-test, où « La dernière release est la » puis « dernière release ( » du `README.md` sont suivis de 1.0.1, puis où le guide écrit « La dernière release est la 1.0.1 »
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Release de l'état du projet illisible
- **GIVEN** le même auto-test, avec un `STATUS.md` sans section `## Release X.Y.Z`, puis une section sans date de publication, puis un titre `## Release MINOS 1.4.0`
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant `STATUS.md`

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, où la 1.3.0 est la dernière release de `STATUS.md`
- **WHEN** `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check` sont exécutés
- **THEN** les deux réussissent

### Requirement: Les dates de release de la feuille de route et du README sont celles de l'état du projet
Pour chaque release qui a une section dans `docs/project/governance/STATUS.md`, le tableau « Livré » de `docs/project/governance/ROADMAP.md` et l'état courant du `README.md` SHALL porter une ligne et une seule, à la date de publication écrite dans cette section. `check-current-docs.py` SHALL échouer sinon, en nommant le document, la version et les deux dates. Une release sans section SHALL NOT être comparée.

#### Scenario: Date différente
- **GIVEN** l'auto-test du gate, avec une feuille de route puis un `README.md` qui date la 1.2.0 du 30 août 2026, alors que `STATUS.md` écrit le 31 août 2026
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant le document, 1.2.0 et les deux dates

#### Scenario: Release absente ou en double
- **GIVEN** le même auto-test, avec une feuille de route sans ligne pour la 1.3.0, puis avec deux lignes
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Release sans section
- **GIVEN** le dépôt, où la 1.0.0 figure dans la feuille de route sans section dans `STATUS.md`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il réussit

### Requirement: Une commande de la documentation utilisateur ne fige aucune version publiée
Dans `README.md` et les pages de `docs/user/` hors `release-notes/`, une version `X.Y.Z` SHALL NOT être écrite après `-Version`, `-Drevision=` ou `$Version =`, ni dans un nom de livrable `minos-X.Y.Z` ou `MINOS-X.Y.Z`. Ces écritures portent `<version>`. Une version `-SNAPSHOT` SHALL être acceptée. `check-current-docs.py` SHALL échouer sinon, en nommant la page, la ligne et la version.

#### Scenario: Version figée
- **GIVEN** l'auto-test du gate, avec une page qui écrit `-Version 1.1.0`, `-Version '1.1.0'`, `-Drevision=1.1.0`, `$Version = '1.0.1'`, puis `MINOS-1.1.0-windows-x64-setup.exe`
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne et la version

#### Scenario: Ligne de développement
- **GIVEN** le dépôt, dont `docs/user/docker-runtime.md` écrit `-Version '1.4.0-SNAPSHOT'`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** cette ligne n'est pas refusée

#### Scenario: Note d'une version publiée
- **GIVEN** `docs/user/release-notes/1.3.0.md`, qui nomme les livrables de la 1.3.0
- **WHEN** le gate est exécuté
- **THEN** cette note n'est pas lue par la règle
