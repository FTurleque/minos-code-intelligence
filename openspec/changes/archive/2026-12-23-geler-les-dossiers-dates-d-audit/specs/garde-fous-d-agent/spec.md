## ADDED Requirements

### Requirement: Un dossier daté d'audit est figé dès qu'il existe
Une écriture par un outil d'édition dans un dossier `docs/project/audits/<audit>/versions/<date>/` qui existe déjà SHALL demander confirmation, que le fichier existe ou non et quel que soit son sous-dossier. La création d'un dossier daté nouveau SHALL passer. Tout fichier sous `docs/project/audits/archive/` SHALL demander confirmation.

#### Scenario: Fichier ajouté à un dossier daté existant
- **GIVEN** un dépôt de test où `docs/project/audits/2026-01-01/versions/2026-01-05/etat.md` existe
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet l'écriture de `versions/2026-01-05/nouveau.md` puis de `versions/2026-01-05/sous/nouveau.md`
- **THEN** chaque écriture demande confirmation

#### Scenario: Dossier daté nouveau
- **GIVEN** le même dépôt, sans dossier `versions/2026-01-09/`
- **WHEN** le même auto-test soumet l'écriture de `versions/2026-01-09/etat.md`
- **THEN** l'écriture passe

#### Scenario: Dossier d'archive
- **GIVEN** le même dépôt, sans `docs/project/audits/archive/versions/`
- **WHEN** le même auto-test soumet l'écriture de `docs/project/audits/archive/versions/x.md`
- **THEN** l'écriture demande confirmation
