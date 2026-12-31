# Spec Delta

## ADDED Requirements

### Requirement: Un document d'architecture ne cite un ADR archivé que par exception nommée
Dans `docs/architecture/`, hors `adr/`, sections arc42 09 et 11 et `SYNTHESE.md`, et dans `.claude/`, un document SHALL NOT citer le numéro d'un ADR archivé ou inconnu, sauf exception nommant le fichier, le numéro et la raison. `check-adr-citations.py` SHALL échouer en nommant le fichier, la ligne et le numéro. Une exception sans citation SHALL être refusée. Le contrôle et son auto-test SHALL s'exécuter dans le job des invariants.

#### Scenario: Citation d'un ADR archivé
- **GIVEN** un arbre de test où une page d'architecture cite un ADR archivé, sous la forme `ADR NNNN`, `ADR-NNNN` ou avec un préfixe de domaine, puis comme second numéro d'une énumération
- **WHEN** `python scripts/docs/test_check_adr_citations.py` est exécuté
- **THEN** chaque cas est refusé et l'erreur nomme le fichier, la ligne et le numéro

#### Scenario: Numéro inconnu
- **GIVEN** une page qui cite un numéro absent du registre et des archives
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Exception
- **GIVEN** une citation d'archivé déclarée en exception avec sa raison, puis la même exception après retrait de la citation, puis une exception sans raison
- **WHEN** le même auto-test est exécuté
- **THEN** le premier cas est accepté et les deux autres sont refusés

#### Scenario: Frontière du périmètre
- **GIVEN** la même citation dans `docs/architecture/adr/`, dans la section arc42 09, dans une page de `docs/developer/`, puis dans une règle de `.claude/`
- **WHEN** le même auto-test est exécuté
- **THEN** seule la dernière est refusée

#### Scenario: Registre ou archives absents
- **GIVEN** un arbre sans ADR en vigueur, puis sans archive, puis sans aucune page à lire
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé ; un ensemble vide n'est jamais une réussite

#### Scenario: Contrôle câblé
- **GIVEN** le job des invariants
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il réussit ; il échoue sur une copie du workflow sans l'étape de l'auto-test

### Requirement: Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture
Dans le même périmètre, la citation d'un ADR en vigueur SHALL porter son identifiant complet, préfixe de domaine compris. `check-adr-citations.py` SHALL refuser un numéro sans préfixe ou avec le préfixe d'un autre domaine, en nommant l'identifiant attendu.

#### Scenario: Numéro sans préfixe
- **GIVEN** une page de test qui cite un ADR en vigueur sous la forme `ADR-NNNN`, puis dans une énumération
- **WHEN** `python scripts/docs/test_check_adr_citations.py` est exécuté
- **THEN** chaque cas est refusé et l'erreur donne l'identifiant attendu

#### Scenario: Mauvais préfixe
- **GIVEN** une page de test qui cite le numéro d'un ADR en vigueur avec le préfixe d'un autre domaine
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé et l'erreur donne l'identifiant attendu

#### Scenario: Identifiant complet
- **GIVEN** une page qui cite le même ADR par son identifiant, en texte et dans la cible d'un lien
- **WHEN** le même auto-test est exécuté
- **THEN** elle est acceptée

#### Scenario: Dépôt conforme
- **GIVEN** les documents du dépôt
- **WHEN** `python scripts/docs/check-adr-citations.py` est exécuté
- **THEN** il réussit et annonce le nombre de citations lues
