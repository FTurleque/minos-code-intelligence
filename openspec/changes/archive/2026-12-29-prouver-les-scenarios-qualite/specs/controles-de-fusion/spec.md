# Spec Delta

## ADDED Requirements

### Requirement: Un scénario qualité cite une preuve qui existe ou se dit non automatisé
La vérification de chaque scénario `QS-n` de la section arc42 10 et de `docs/architecture/quality/scenarios.md` SHALL citer au moins une preuve du dépôt par chemin, avec son membre pour un test, ou commencer par « Non automatisé : » suivi d'une raison. `check-capability-dossiers.py` SHALL refuser un fichier ou un membre absent, un nom de test sans chemin et une vérification vide, en nommant la page et le scénario.

#### Scenario: Test cité par son seul nom
- **GIVEN** une arborescence de test où un scénario a pour vérification « Test unitaire » et le nom d'une classe de test sans chemin
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme la page et le scénario

#### Scenario: Fichier ou membre absent
- **GIVEN** un scénario qui cite un fichier absent, puis un scénario qui cite un membre absent d'un fichier existant
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé et l'erreur cite le chemin ou le membre

#### Scenario: Vérification vide, absente ou sans raison
- **GIVEN** un scénario sans ligne de vérification, un autre dont la cellule est vide et un autre réduit à « Non automatisé »
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Limite déclarée
- **GIVEN** un scénario dont la vérification est « Non automatisé : aucune capture réseau dans la CI »
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est accepté

#### Scenario: Dépôt conforme
- **GIVEN** les deux pages du dépôt
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il réussit

### Requirement: Les deux relevés des scénarios qualité listent les mêmes scénarios
La section arc42 10 et `docs/architecture/quality/scenarios.md` SHALL porter les mêmes identifiants `QS-n`, chacun une seule fois. `check-capability-dossiers.py` SHALL échouer quand un identifiant manque d'un côté, est en double, quand une des deux pages est absente ou quand aucun scénario n'y est lu.

#### Scenario: Scénario présent d'un seul côté
- **GIVEN** une arborescence de test où un scénario n'est que dans une des deux pages, dans chaque sens
- **WHEN** l'auto-test du contrôle est exécuté
- **THEN** chaque cas est refusé et l'erreur nomme l'identifiant et la page qui ne l'a pas

#### Scenario: Identifiant en double
- **GIVEN** une page qui porte deux fois le même identifiant
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Page absente ou sans scénario
- **GIVEN** une arborescence sans une des deux pages, puis une page dont aucun scénario n'est lisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé ; un ensemble vide n'est jamais une réussite
