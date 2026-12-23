## ADDED Requirements

### Requirement: Un saut décidé par la présence d'un lien est refusé hors d'un catch
Dans une méthode de test, `check-test-platform-guards.py` SHALL refuser un `assume*` qui lit `isSymbolicLink` ou `NOFOLLOW_LINKS`, et un `abort`, une `TestAbortedException` ou un `return` sans valeur décidé par un drapeau de lien, que la négation soit écrite `!`, `== false` ou par une branche `else`. Le gate SHALL nommer dans sa documentation `@EnabledIf` et les autres formes qu'il ne lit pas.

#### Scenario: Présence du lien lue par une hypothèse
- **GIVEN** des tests qui font `assumeTrue(Files.isSymbolicLink(a))`, puis `assumeTrue(Files.exists(a, LinkOption.NOFOLLOW_LINKS))` après une création au `catch` vide
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` les évalue
- **THEN** chaque cas constate le code 1 et un message qui nomme le fichier et la ligne

#### Scenario: Abandon hors du catch
- **GIVEN** des tests qui font `if (!linked) Assumptions.abort("x");`, puis `if (!linked) throw new TestAbortedException("x");`, où `linked` est posé par le `try` de la création
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Négation écrite autrement
- **GIVEN** des tests qui font `if (linked == false) return;`, puis `if (linked) { } else { return; }`
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Formes acceptées
- **GIVEN** `assertTrue(Files.isSymbolicLink(link))`, un appel à `TestSymbolicLinks.createOrSkip` et un `if (ready == false) return;` dans une aide sans lien
- **WHEN** le même auto-test les évalue
- **THEN** le cas constate le code 0

#### Scenario: Dépôt réel
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-test-platform-guards.py` est exécuté
- **THEN** il se termine avec le code 0
