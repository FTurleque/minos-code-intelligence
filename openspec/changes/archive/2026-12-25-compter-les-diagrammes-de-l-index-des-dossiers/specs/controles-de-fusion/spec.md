## ADDED Requirements

### Requirement: L'index des dossiers donne le nombre réel de diagrammes
`docs/architecture/diagrams/capacites/README.md` SHALL porter une ligne et une seule par dossier de capacité, dont la colonne « Diagrammes » SHALL être égale au nombre de blocs Mermaid sous `## Vues` du dossier. `check-capability-dossiers.py` SHALL échouer sinon, en nommant le dossier, le nombre annoncé et le nombre compté.

#### Scenario: Nombre périmé
- **GIVEN** une arborescence de test où l'index annonce un diagramme de moins que le dossier
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme le dossier et les deux nombres

#### Scenario: Ligne absente, en double, orpheline ou illisible
- **GIVEN** un index sans la ligne d'un dossier, avec deux lignes pour lui, avec une ligne sans dossier, ou avec un nombre illisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Dépôt conforme
- **GIVEN** l'index et les dossiers du dépôt
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il réussit
