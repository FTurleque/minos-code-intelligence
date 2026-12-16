## MODIFIED Requirements

### Requirement: Un test sans lien symbolique est sauté ou en échec, jamais réussi
Un test Java qui ne peut pas créer son lien symbolique SHALL être compté comme sauté sous Windows et SHALL échouer sur tout autre système. Le gate des gardes de test MUST refuser un saut ou un `return` sans valeur décidé par la réussite d'une création de lien (aide niée ou sondée, `catch` de la création, présence du lien testée après coup) et SHALL écrire les formes qu'il ne lit pas.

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
- **WHEN** `mvnw -pl minos-engine -am test -Dtest=TestSymbolicLinksTest "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** le test est abandonné (compté sauté) pour Windows et échoue pour Linux

#### Scenario: Capacité de lien vérifiée avant le code testé
- **GIVEN** un test dont le lien est créé par le code testé, et une création refusée avec le nom de système injecté
- **WHEN** `mvnw -pl minos-engine -am test -Dtest=TestSymbolicLinksTest "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** la vérification de la capacité abandonne le test pour Windows et le fait échouer pour Linux
- **AND** aucun fichier de la vérification ne reste dans le répertoire donné

#### Scenario: Sonde ou catch suivi d'un saut
- **GIVEN** un test qui appelle `assumeTrue(canCreateSymbolicLinks(dir), "…")`, et un test dont le `catch` d'un `createSymbolicLink` appelle `assumeTrue(false, "…")`, `abort("…")` ou lève `TestAbortedException`
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Drapeau posé par le try et le catch
- **GIVEN** `boolean linked; try { Files.createSymbolicLink(a, b); linked = true; } catch (IOException e) { linked = false; } assumeTrue(linked, "…");`
- **WHEN** le même auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Aide niée, quelle que soit sa casse
- **GIVEN** `if (!symlink(a, b)) return;`, `if (!supportsSymlinks(a, b)) return;`, `boolean linked = tryLink(a, b); if (!linked) return;` et une aide qui fait `catch (IOException e) { return; }` autour de la création
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Présence du lien testée après coup
- **GIVEN** une méthode de test qui fait `if (!Files.isSymbolicLink(link)) return;`, puis `if (Files.notExists(link, LinkOption.NOFOLLOW_LINKS)) return;`
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Formes acceptées
- **GIVEN** un test `@EnabledOnOs(OS.LINUX)` qui crée ses liens directement, un appel à `TestSymbolicLinks.createOrSkip`, `assertTrue(Files.isSymbolicLink(link))`, et la forme de l'aide elle-même (appel de création injecté dont le `catch` abandonne)
- **WHEN** le même auto-test les évalue
- **THEN** le cas constate le code 0
