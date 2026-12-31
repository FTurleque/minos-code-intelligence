## ADDED Requirements

### Requirement: Le registre des risques ne garde ni statut transitoire ni workflow absent
Dans `docs/architecture/risks/register.md`, le statut d'un risque actif SHALL NOT contenir « en qualification » ni « en cours ». Un workflow cité, par un nom de fichier `.yml` ou après le mot « workflow », SHALL exister dans `.github/workflows/`, par son fichier ou par son nom. `check-current-docs.py` SHALL échouer sinon, en nommant la ligne et la valeur, et quand le tableau des risques actifs ne se lit pas.

#### Scenario: Statut transitoire
- **GIVEN** l'auto-test du gate, avec un risque actif au statut « Remédiation en qualification », puis « Traitement en cours »
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne et le statut

#### Scenario: Workflow absent
- **GIVEN** le même auto-test, avec un registre qui cite le workflow `Post-228 Hardening Invariants`, puis le fichier `disparu.yml`
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne et le workflow

#### Scenario: Tableau illisible
- **GIVEN** le même auto-test, avec un registre sans tableau des risques actifs
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, où R-23 et R-24 sont dans les risques résolus et où le registre cite `release-windows.yml`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: L'état du projet n'est pas daté avant sa section la plus récente
La date écrite après « mis à jour le » en tête de `docs/project/governance/STATUS.md` SHALL être égale ou postérieure à la date la plus récente des titres `##` du document, écrite `AAAA-MM-JJ` ou `J mois AAAA`. `check-current-docs.py` SHALL échouer sinon, en nommant les deux dates et le titre, et quand la date d'en-tête manque.

#### Scenario: En-tête en retard
- **GIVEN** l'auto-test du gate, avec un en-tête au 13 octobre 2026 et un titre « Étude du 25 décembre 2026 », puis un titre daté `2026-12-25`
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant les deux dates et le titre

#### Scenario: En-tête sans date
- **GIVEN** le même auto-test, avec un en-tête sans « mis à jour le »
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Date dans le corps
- **GIVEN** le dépôt, dont un paragraphe de `STATUS.md` écrit une échéance de 2027
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** cette date n'est pas comparée

### Requirement: Le suivi d'audit nomme chaque sprint qui a un tableau
Pour chaque dossier `SPR-<n>` de `docs/project/sprints/`, un `SUIVI.md` de `docs/project/audits/`, archives comprises, SHALL porter une section `## Sprint <n>`. Cette section dit le résultat, la pull request et l'archivage, ou pourquoi le sprint est écarté. `check-current-docs.py` SHALL échouer quand la section manque, en nommant le sprint.

#### Scenario: Sprint sans section
- **GIVEN** l'auto-test du gate, avec un suivi d'audit dont la section du sprint 30 est retirée
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** le cas est refusé, message nommant `SPR-30`
- **AND** une section « Sprint 3 » ne compte pas pour le sprint 30

#### Scenario: Sprint écarté
- **GIVEN** le sprint 32, écarté avec 0 tâche faite sur 18
- **WHEN** un lecteur ouvre le suivi de l'audit
- **THEN** sa section dit qu'il est écarté, ce que la mesure a montré et la décision du propriétaire

#### Scenario: Dossier d'une autre forme
- **GIVEN** `docs/project/sprints/AUDIT-S21-S22-SUITES/` et `campaigns/`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** aucun des deux n'est exigé par la règle
