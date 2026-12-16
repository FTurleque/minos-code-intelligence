## ADDED Requirements

### Requirement: Le gate de couverture applique les deux planchers d'une classe
Pour chaque classe qui porte un plancher dans un scope, `check-jacoco.py` SHALL échouer quand sa couverture de lignes est sous son plancher de lignes, ou sa couverture de branches sous son plancher de branches, chaque mesure étant comparée à son propre plancher, et SHALL nommer la classe. Son auto-test MUST constater chacun des deux refus séparément.

#### Scenario: Lignes sous le plancher, branches au-dessus
- **GIVEN** l'auto-test du gate, avec une classe au plancher de lignes 0,80 et de branches 0,50, mesurée à 0,60 en lignes et 0,90 en branches, dans un scope dont les seuils sont atteints
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté
- **THEN** le cas constate le code 1 et un message qui nomme la classe, sa mesure de lignes et le plancher 0,800

#### Scenario: Branches sous le plancher, lignes au-dessus
- **GIVEN** l'auto-test du gate, avec une classe dont les lignes dépassent leur plancher et les branches non
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate le code 1, le scope en échec et un message qui nomme la classe
