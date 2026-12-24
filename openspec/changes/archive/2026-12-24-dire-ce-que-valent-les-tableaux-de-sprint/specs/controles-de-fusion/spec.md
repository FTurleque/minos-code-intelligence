## ADDED Requirements

### Requirement: La page des sprints dit ce que vaut un tableau généré
`docs/project/sprints/README.md` SHALL nommer l'outil qui génère les tableaux de sprint, dire qu'un tableau constate l'intégration locale à sa date et n'est jamais mis à jour après la fusion, et renvoyer à l'index des audits, dont le suivi fait foi pour la fusion et l'archivage.

#### Scenario: Page présente et reliée
- **GIVEN** le dépôt après le changement
- **WHEN** `git grep -nE "FURY|intégration locale|audits/README.md" -- docs/project/sprints/README.md` est exécuté
- **THEN** la commande rend au moins une ligne pour chacun des trois termes

#### Scenario: Renvoi cassé
- **GIVEN** une copie de travail où la page renvoie à un index d'audits absent
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il échoue en nommant la page, la ligne et la cible
