## ADDED Requirements

### Requirement: La garde des chemins demande confirmation quand elle échoue
Quand `guard_paths.py` ne peut pas juger une écriture (événement illisible, module voisin qui ne s'importe pas,
exception), il SHALL demander confirmation. Le motif SHALL nommer le type de l'erreur et SHALL NOT citer de chemin.

#### Scenario: Événement illisible
- **GIVEN** une entrée vide ou qui n'est pas un objet JSON
- **WHEN** le hook s'exécute
- **THEN** il demande confirmation

#### Scenario: Module voisin qui ne s'importe pas
- **GIVEN** une copie des hooks dont `_common.py` ou `_campaign.py` est mal formé
- **WHEN** le hook juge une écriture
- **THEN** il demande confirmation

#### Scenario: Exception pendant le jugement
- **GIVEN** un événement dont `edits` n'est pas une liste
- **WHEN** le hook juge l'écriture
- **THEN** il demande confirmation, sans citer de chemin

#### Scenario: Écriture ordinaire
- **GIVEN** une écriture d'un fichier ordinaire du dépôt
- **WHEN** le hook la juge
- **THEN** il ne dit rien
