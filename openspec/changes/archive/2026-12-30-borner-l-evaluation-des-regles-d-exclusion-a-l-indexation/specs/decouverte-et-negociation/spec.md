## ADDED Requirements

### Requirement: L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation
La découverte, l'empreinte et les copies de travail des providers SHALL évaluer `.gitignore` et `.minosignore` dans un budget d'étapes cumulé par chargement des règles. Au-delà, l'opération SHALL échouer par un message fixe sans chemin ni texte de règle, sans résultat partiel. Sous la limite, les verdicts SHALL rester inchangés.

#### Scenario: Budget dépassé
- **GIVEN** des règles chargées avec un budget de test
- **WHEN** les évaluations cumulées le dépassent
- **THEN** l'évaluation est refusée par le message fixe

#### Scenario: Refus rendu par le parcours
- **GIVEN** un parcours dont les règles ont épuisé leur budget
- **WHEN** il évalue un chemin
- **THEN** l'appelant reçoit une `IOException` au message fixe
