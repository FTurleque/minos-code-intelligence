## ADDED Requirements

### Requirement: Le point d'entrée du gate des jalons exécute chacune de ses règles
L'auto-test de `check-milestone-identifiers.py` SHALL exécuter le point d'entrée du gate sur un arbre temporaire et SHALL échouer si l'appel de la règle des gates permanents ou de celle des workflows de jalon est retiré.

#### Scenario: Arbre qui enfreint les deux règles
- **GIVEN** un arbre temporaire avec `scripts/quality/check-m24-x.py` et un workflow `m0-x.yml` déclenché par `push`
- **WHEN** `python scripts/quality/check-milestone-identifiers.py --self-test` exécute le point d'entrée sur cet arbre
- **THEN** le cas constate le code 1 et un message pour chacun des deux fichiers

#### Scenario: Arbre conforme
- **GIVEN** le même arbre sans ces deux fichiers
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate le code 0

#### Scenario: Appel retiré
- **GIVEN** une copie du gate où l'une des deux règles n'est plus appelée par le point d'entrée
- **WHEN** son auto-test est exécuté
- **THEN** il échoue
