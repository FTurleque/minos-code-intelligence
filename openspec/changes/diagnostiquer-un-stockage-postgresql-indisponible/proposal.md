## Why

Quand le stockage PostgreSQL ne s'ouvre pas, toute commande native rend la même ligne, quelle que soit la cause :
`error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend`. `PostgresSchemaMigrator` remplace toute
`SQLException` de l'ouverture par ce message
(`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:68-70`) : serveur
injoignable, mot de passe refusé, base absente et droit manquant sont indiscernables.

`minos doctor`, la commande de diagnostic, échoue de la même façon : elle appelle `operations.providers()`
(`minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java:166`), poignée paresseuse sur l'application
(`minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java:123`), dont l'échec d'ouverture remonte au lanceur
(`minos-cli/src/main/java/com/minos/cli/MinosLauncher.java:86-89`).

Constaté le 25 décembre 2026 sur le poste du mainteneur (MINOS 1.3.0 installé, backend MCP Docker, conteneur
`minos-postgres` sain) : `minos.exe project list` et `minos.exe doctor` rendent tous deux cette ligne et le code 1. La
cause n'a pas pu être établie depuis la sortie, ce qui est le défaut.

## What Changes

- Un échec d'ouverture PostgreSQL porte un code de cause pris dans une liste fermée (injoignable, authentification
  refusée, base absente, droit refusé, non classé), sans message du serveur, URL, utilisateur ni mot de passe.
- `minos doctor` rend son rapport quand le stockage ne s'ouvre pas : section `storage` à l'état `UNAVAILABLE` avec le
  code, sections qui dépendent du stockage rendues vides et nommées dans `notInspected`, verdict `ACTION_REQUIRED`, code 1.
- Quand le stockage s'ouvre, `doctor` gagne une section `storage` à l'état `AVAILABLE` (additif).
- Les autres commandes gardent la ligne `MINOS bootstrap failed`, complétée du code et d'un renvoi à `minos doctor`.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `persistance-snapshots` : une exigence ajoutée (cause classée d'un échec d'ouverture PostgreSQL).
- `surfaces-publiques` : deux exigences ajoutées (`doctor` diagnostique un stockage indisponible ; l'échec d'amorçage
  d'une commande renvoie à `doctor`).

## Hors périmètre

- Réparer l'installation 1.3.0 du poste : la règle « natif en stockage local » existe déjà (exigence
  `stockage-prive-et-secrets` › Le MINOS_HOME natif d'une installation PostgreSQL gérée par Docker est en stockage local) ;
  une installation antérieure se corrige par une réinstallation ou par la procédure de `docs/user/troubleshooting.md`.
- Un repli vers le stockage local quand PostgreSQL est indisponible : écarté, fail-closed.
- Le serveur MCP dont le stockage ne s'ouvre pas : il sort avec la même ligne sur stderr ; lui donner une réponse de
  protocole est un autre changement.
- Classer un échec propre à l'extension `vector` : son code SQL n'a pas été mesuré (question ouverte).
- Les échecs de migration d'étape, déjà nommés par `applyMigrationsAfter`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Toute `SQLException` d'ouverture devient un message unique | [Existant vérifié] | `PostgresSchemaMigrator.java:68-70` |
| Un test fige ce message à l'égalité pour un serveur injoignable | [Existant vérifié] | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresStorageBackendProviderTest.java:58-71` |
| Le code sait déjà reconnaître une perte de connexion (classe SQL `08`) | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:598-604` |
| `doctor` dépend de l'ouverture de l'application | [Existant vérifié] | `DoctorCommand.java:164-166`, `MinosCliRunner.java:123`, `MinosLauncher.java:86-89` |
| Le corps d'une commande laisse remonter `OpenFailure` jusqu'au lanceur | [Existant vérifié] | `minos-cli/src/main/java/com/minos/cli/support/CliCommandSupport.java:156-159` |
| `doctor` 1.3.0 échoue sur un stockage indisponible | [Existant vérifié] | exécution du 25 décembre 2026 sur le poste du mainteneur, sortie citée ci-dessus |
| Classes SQL retenues : `08`, `28`, `3D000`, `42501` | [Proposition] | design, D1 ; codes standard de PostgreSQL |
| Code SQL d'une extension `vector` absente | [Question] | non mesuré |

## Impact

- **Modules du reactor** : `minos-storage` (classement), `minos-domain` (type d'échec public, package `diagnostics`),
  `minos-cli` (`doctor`, lanceur), `minos-app` (golden `cli-doctor.golden`).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, additif — clé JSON `storage` et lignes texte de
  `doctor`, suffixe du message d'amorçage. API Java : inchangée, `MinosApiSupport` remplace déjà le message d'un
  échec d'entrée-sortie à l'ouverture par celui de la façade. MCP, plugin, NEXUS : inchangés ; le plugin affiche le texte de `doctor` tel quel.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/architecture/check-private-io.py` (messages sans chemin), `scripts/architecture/check-module-boundaries.py`,
  `scripts/quality/check-comment-language.py`, scopes JaCoCo de `minos-storage` et `minos-cli`.
- **Plateformes** : Windows et Linux — même classement ; les scénarios qui exigent un serveur PostgreSQL réel ne
  s'exécutent que là où il est fourni (job Linux de la CI, `scripts/dev/start-test-postgres`).
- **Documentation durable et diagrammes** : `docs/user/troubleshooting.md`, `docs/user/cli.md` (`doctor`),
  `docs/user/docker-runtime.md`, dossiers `docs/architecture/diagrams/capacites/persistance-snapshots.md` et
  `surfaces-publiques.md`, `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

- Non bloquante : code SQL rendu quand l'extension `vector` n'est pas installable ; à mesurer sur un PostgreSQL sans
  pgvector avant d'ajouter un code à la liste. D'ici là ce cas rend le code non classé.
