## Why

Constat AUD-QUA-36 (audit, 27 décembre 2026, relu et élargi au commit `010973bbd`). Quand le mot de passe PostgreSQL est absent, vide ou
illisible, `minos doctor` écrit seulement `warning: storage could not be opened: IOException`, et le code `STORAGE_OPEN_FAILED`.
`docs/user/troubleshooting.md` renvoie pourtant à ce message pour trouver la cause.

La règle qui protège les sorties publiques écarte tout message qui contient « secret », « password » ou « jdbc: »
(`minos-domain/src/main/java/com/minos/diagnostics/PublicErrorMessages.java:102-109`). Dix textes fixes de MINOS, sans aucune donnée,
tombent dessous. Un fichier de mot de passe déplacé ou vide est une panne courante.

## What Changes

Type : fonctionnel (diagnostic).

- Deux codes de cause s'ajoutent à la liste publiée : `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` (le fichier désigné ne donne aucun mot de passe) et `POSTGRES_CREDENTIAL_MISSING` (aucun mot de passe configuré).
- Le refus d'une URL sans le préfixe JDBC attendu est reformulé pour rester lisible.
- Le refus d'un paramètre d'URL reste lisible, sans son nom quand ce nom ressemble à un secret ou n'a pas la forme d'un nom simple suivi de `=`.
- La règle de protection des messages ne change pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `persistance-snapshots` : la liste fermée des codes d'ouverture accueille le mot de passe indisponible ; une exigence ajoutée définit les deux codes.
- `surfaces-publiques` : une exigence ajoutée (un refus de configuration PostgreSQL reste lisible en sortie de la CLI).

## Hors périmètre

- Assouplir `PublicErrorMessages` : les autres messages en dépendent.
- Dire dans la sortie publique pourquoi le fichier est refusé (absent, vide, droits…) : le code et le dépannage donnent la liste à vérifier.
- La lecture du fichier de mot de passe quand le stockage choisi est local : voir « Écarts » du design.
- L'API Java, qui remplace volontairement le message de tout échec d'E/S à l'ouverture (`minos-api/src/main/java/com/minos/api/MinosApiSupport.java:146-147`, fixé par `OpenFailureTranslationTest`) : `minos doctor` y reste la voie de diagnostic.
- Donner un code aux autres refus de configuration (URL, schéma, booléen) : leur message, déjà lisible, est plus précis qu'un code.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Huit refus de fichier de secret sont masqués | [Existant vérifié] | `minos-engine/src/main/java/com/minos/storage/MinosRuntimeSettings.java:43`, `:130`, `:153`, `:155`, `:158`, `:165`, `:177`, `:186` |
| Le mot de passe manquant est masqué, l'URL et l'utilisateur manquants ne le sont pas | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:87-89`, `:620-625` |
| Le refus du préfixe de l'URL est masqué | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicy.java:34-36` |
| Un code dont le nom contient « SECRET » ou « PASSWORD » serait lui-même masqué | [Existant vérifié] | `StorageOpenFailureTest#theMessageIsBuiltFromTheCodeAloneAndIsPublic` contrôle chaque code |
| Noms des deux codes | [Décision] de conception | design, D1 |

## Impact

- **Modules du reactor** : `minos-domain`, `minos-engine`, `minos-storage`, `minos-api` ; tests de `minos-cli` et `minos-app`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI, deux valeurs ajoutées à `storage.cause` (additif) ; là où la cause était `STORAGE_OPEN_FAILED`, un script qui la comparait lit un code plus précis. API Java : codes d'erreur inchangés. Un échec d'E/S à l'ouverture y garde le message de la façade ; un réglage de fichier qui n'est pas un chemin valide reste `INVALID_REQUEST`, avec le message à code. Le serveur MCP échoue au démarrage par la même ligne que la CLI. IntelliJ et NEXUS : aucun.
- **ADR** : aucun nouveau ; SEC-0084 respecté.
- **Gates à rejouer** : `scripts/quality/check-jacoco.py` (scopes `m30-storage-backend-selection` et `m30-postgresql-pgvector`), `scripts/architecture/check-private-io.py`, `scripts/architecture/check-module-boundaries.py`, `scripts/remediation/check-post-mne.py` (chaînes exactes de `PostgresJdbcUrlPolicy.java`).
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : dossiers `persistance-snapshots.md` et `surfaces-publiques.md`, `docs/user/troubleshooting.md`, `docs/user/cli.md`, `docs/user/release-notes/unreleased.md`.
- **Dépendances** : aucune ; à intégrer avant `documenter-les-reglages-de-configuration`, qui cite ces refus.

## Questions ouvertes

Aucune.
