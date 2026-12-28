# Proposal

## Why

La tâche SH-10 du chantier `docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md` (issue #344, étape 7 de la feuille
de route) demande d'éprouver la découverte des services dans le JAR distribué, chargé par une application Java hôte. Les
tests actuels du JAR ne le font pas : l'un donne au thread le chargeur du JAR, l'autre lance un processus séparé.

La vérification a trouvé un défaut. MINOS trouve son fournisseur PostgreSQL par son propre chargeur, mais ouvre ensuite
la connexion par `DriverManager`, qui cherche les pilotes une seule fois par JVM, avec le chargeur de contexte du moment.
Dans un hôte isolé, le pilote n'est pas trouvé, et l'échec est annoncé comme un serveur injoignable (`POSTGRES_UNREACHABLE`).

## What Changes

Changement fonctionnel (un correctif) et de tests, parties « Persistance et secrets » et « Composition et frontières ».

- Le backend PostgreSQL ouvre ses connexions avec le pilote chargé par le chargeur de MINOS, sans `DriverManager`.
- Un test d'intégration ouvre `LocalMinosApi` depuis le JAR distribué, dans un chargeur isolé, avec un chargeur de
  contexte étranger, et vérifie les quatre découvertes : racine de composition, backend de stockage, identité de chemin,
  contrôle d'accès de plateforme.
- Il vérifie aussi un fournisseur absent, un doublon et le backend local.
- La documentation de l'API Java dit ce qui est éprouvé et ce qui ne l'est pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : une exigence ajoutée sur le pilote PostgreSQL ; scénarios du JAR distribué ajoutés à « Les
  fournisseurs optionnels sont découverts par le chargeur de MINOS » et à « Des fournisseurs en double sont refusés »

`stockage-prive-et-secrets` ne change pas : son scénario « JAR distribué » existe et reçoit seulement sa preuve.

## Hors périmètre

- Les extensions chargées par un autre chargeur que celui de MINOS : non prises en charge (ARCH-0042, point 6).
- Le backend PostgreSQL pour un hôte qui dépend de `minos-api` sans le JAR distribué : il n'a que le backend local.
- L'injection de l'identité de chemin par la racine de composition, report déjà accepté.
- Un hôte OSGi ou un serveur d'applications : non éprouvés.
- Le mot de passe PostgreSQL indisponible : changement `nommer-un-mot-de-passe-postgresql-indisponible`.

## Dépendances

Aucun changement n'est requis avant celui-ci. `clore-le-chantier-stockage-et-frontieres` vient après et cite ses preuves.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les connexions passent par `DriverManager::getConnection` | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:69` |
| Dans un chargeur isolé, `DriverManager` ne trouve pas le pilote si sa recherche a eu lieu sous un autre contexte, et rend l'état `08001` | [Existant vérifié] | essai du 2026-12-28, Java 21, pilote 42.7.15 (design) ; pas encore rejoué sur le JAR distribué |
| Un état de classe `08` devient `POSTGRES_UNREACHABLE` | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:599-601` |
| Aucun test n'ouvre l'API depuis le JAR sous un chargeur de contexte étranger | [Existant vérifié] | `minos-app/src/test/java/com/minos/packaging/ShadedJarCompositionRootIT.java:58-69` |
| Corriger ici plutôt que documenter la limite | [Proposition] | choix de rédaction, réversible |

## Impact

- **Modules du reactor** : `minos-storage` (correctif), `minos-app` (tests d'intégration)
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune signature ne change ; l'API Java d'un hôte isolé
  ouvre désormais le backend PostgreSQL
- **ADR** : ARCH-0042, point 6, à clarifier (le pilote JDBC suit la même règle)
- **Gates à rejouer** : `check-module-boundaries.py`, `check-comment-language.py`, `check-current-docs.py`,
  `check-capability-dossiers.py`, scopes JaCoCo de `com/minos/storage/postgresql/`
- **Plateformes** : Windows et Linux ; l'identité de chemin par fournisseur et l'ACL ne servent que sous Windows
- **Documentation durable et diagrammes** : `docs/user/java-api.md`, `docs/user/release-notes/unreleased.md`, dossiers
  `frontieres-de-modules` et `stockage-prive-et-secrets`

## Questions ouvertes

Aucune.
