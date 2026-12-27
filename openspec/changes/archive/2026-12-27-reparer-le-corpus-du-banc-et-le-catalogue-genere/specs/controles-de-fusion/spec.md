## ADDED Requirements

### Requirement: Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire
`product-facts.py` SHALL échouer, en citant la ligne, quand une ligne d'une section de commandes de l'aide de la CLI n'a pas la forme « nom, deux espaces au moins, description ». La section des codes de sortie et la phrase finale ne sont pas des commandes. Son auto-test SHALL s'exécuter dans le job des invariants.

#### Scenario: Un seul espace après le nom
- **GIVEN** une aide de test dont une commande n'est suivie que d'un espace
- **WHEN** l'auto-test dérive le catalogue
- **THEN** la dérivation échoue et l'erreur cite la ligne

#### Scenario: Aide réelle
- **GIVEN** l'aide actuelle de la CLI
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il réussit et le catalogue généré ne change pas

#### Scenario: Auto-test câblé
- **GIVEN** le job des invariants
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il réussit ; il échoue sur une copie du workflow sans l'étape de cet auto-test
