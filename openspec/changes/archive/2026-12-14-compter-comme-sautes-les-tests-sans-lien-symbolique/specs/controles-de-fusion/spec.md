## ADDED Requirements

### Requirement: Un test sans lien symbolique est sauté ou en échec, jamais réussi
Un test Java qui ne peut pas créer son lien symbolique SHALL être compté comme sauté sous Windows et SHALL échouer sur tout autre système. Le gate des gardes de test MUST refuser un `return` sans valeur gardé par une aide de lien niée, ou placé sans saut préalable dans le `catch` d'une création de lien.

#### Scenario: État du dépôt
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-test-platform-guards.py` est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Garde par aide
- **GIVEN** un fichier de test contenant `if (!createSymbolicLink(link, target)) return;`
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` l'évalue
- **THEN** le cas constate le code 1 et un message qui nomme le fichier et la ligne

#### Scenario: Retour dans un catch
- **GIVEN** un fichier de test dont le `catch` d'un `createSymbolicLink` finit par `return;` sans saut
- **WHEN** le même auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Refus sous Windows et ailleurs
- **GIVEN** une création de lien refusée, avec le nom de système injecté
- **WHEN** `mvnw -pl minos-engine -am test -Dtest=TestSymbolicLinksTest` est exécuté
- **THEN** le test est abandonné (compté sauté) pour Windows et échoue pour Linux
