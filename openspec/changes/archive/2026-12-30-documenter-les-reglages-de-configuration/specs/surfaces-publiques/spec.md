## ADDED Requirements

### Requirement: Chaque réglage de configuration lu par MINOS est documenté
`docs/user/configuration.md` SHALL nommer chaque propriété `minos.*` et chaque variable `MINOS_*` déclarée dans le code principal du reactor, sauf une liste fermée de noms internes, chacun avec sa raison. Le nom de fichier `minos.properties` n'est pas un réglage. La page SHALL NOT nommer un réglage que le code ne déclare pas. `product-facts.py --check` SHALL échouer sinon, en nommant le réglage, et sur une exception devenue inutile.

#### Scenario: Réglage non documenté
- **GIVEN** l'auto-test du générateur, avec une source Java qui déclare `minos.exemple.delai` et `MINOS_EXEMPLE_DELAI`, absents de la page et de la liste fermée
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** les deux noms sont refusés, chacun avec le fichier qui le déclare

#### Scenario: Propriété écrite hors d'une constante
- **GIVEN** le même auto-test, avec une source qui passe `"minos.passe"` à une méthode, sans constante
- **WHEN** l'auto-test est exécuté
- **THEN** `minos.passe` est refusé, avec le fichier qui le déclare
- **AND** le littéral `"minos.properties"` n'est pas lu comme un réglage

#### Scenario: Jeton déclaré dans un ensemble
- **GIVEN** le même auto-test, avec une source qui déclare `Set.of("MINOS_EXEMPLE_TOKEN", "EXEMPLE_TOKEN")`
- **WHEN** l'auto-test est exécuté
- **THEN** `MINOS_EXEMPLE_TOKEN` est refusé s'il n'est pas documenté, et accepté s'il l'est
- **AND** un littéral `"MINOS_EXEMPLE_REFUSED"`, code de diagnostic, n'est pas lu comme un réglage

#### Scenario: Famille de variables
- **GIVEN** le même auto-test, avec une page qui écrit `MINOS_TEAM_KEY_<…>` et `MINOS_REMOTE_TOKEN_<…>`, et des sources qui déclarent `MINOS_TEAM_KEY_` et `MINOS_REMOTE_TOKEN`
- **WHEN** l'auto-test est exécuté
- **THEN** les deux écritures sont acceptées, et `MINOS_INCONNU_<…>` est refusé

#### Scenario: Réglage documenté que le code ne déclare plus
- **GIVEN** le même auto-test, avec une page qui nomme `MINOS_ANCIEN`, absent des sources
- **WHEN** l'auto-test est exécuté
- **THEN** le nom est refusé, message nommant la page

#### Scenario: Exception inutile
- **GIVEN** le même auto-test, avec une exception dont le nom n'est plus déclaré, puis une exception aussi documentée
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Page absente ou relevé vide
- **GIVEN** le même auto-test, sans la page, puis avec des sources où le relevé ne trouve aucun nom
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, jamais accepté par défaut

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt avec `docs/user/configuration.md`
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: La documentation dit d'où chaque réglage est lu
Pour chaque réglage, `docs/user/configuration.md` SHALL donner la propriété JVM et la variable d'environnement quand elles existent, dire si `config/minos.properties` est lu, le défaut et les valeurs admises. Elle SHALL écrire l'ordre propriété, variable, fichier. Pour un secret, elle SHALL recommander le fichier et nommer les cas refusés. Ce contenu est vérifié par relecture contre le code.

#### Scenario: Réglage que le fichier ne porte pas
- **GIVEN** `minos.storage.viewHeapPercent`, lu dans une propriété JVM ou une variable, jamais dans le fichier
- **WHEN** un exploitant lit sa ligne
- **THEN** elle dit que `config/minos.properties` n'est pas lu, le défaut 50 et la plage 10 à 80

#### Scenario: Mot de passe PostgreSQL
- **GIVEN** un exploitant qui configure un PostgreSQL externe à la main
- **WHEN** il lit la section PostgreSQL
- **THEN** il y trouve l'URL, l'utilisateur, le fichier de mot de passe et sa limite de 64 Kio, l'interdiction d'identifiants dans l'URL et l'exigence `sslmode=verify-full` hors bouclage

#### Scenario: Page trouvée depuis le guide
- **GIVEN** `docs/user/README.md` et `docs/user/troubleshooting.md`
- **WHEN** un exploitant cherche comment configurer MINOS
- **THEN** les deux renvoient à `docs/user/configuration.md`
