**Profil :** complet — le classement d'un échec d'ouverture et deux textes publics changent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Persistance et secrets » (`minos-engine`, `minos-storage`), « Surfaces et contrats » (tests de `minos-cli`, `minos-app`), et `minos-domain` pour la liste des codes.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Le fichier de mot de passe est lu pendant la résolution de la configuration, avant l'ouverture du backend | `minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java:72-93` |
| Cette résolution a lieu dans l'ouverture de l'application | `minos-application/src/main/java/com/minos/application/MinosApplication.java:261-262`, `MinosApplicationAssembler.java:56` |
| Seule une `SQLException` de la migration est classée | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:69` |
| `doctor` rend le code d'un `StorageOpenFailure`, sinon `STORAGE_OPEN_FAILED` et le message protégé | `minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java:223-228` |
| Le message d'un `StorageOpenFailure` est construit à partir du code seul | `minos-domain/src/main/java/com/minos/diagnostics/StorageOpenFailure.java:22-26` |
| Les noms de réglages manquants sont vérifiés par un test qu'il faudra changer | `PostgresConnectionFactoryConfigurationTest.java:55-57` |
| L'API Java remplace le message d'un échec d'E/S à l'ouverture par celui de la façade, code compris | `minos-api/src/main/java/com/minos/api/MinosApiSupport.java:146-147` |
| Deux tests lisent dans le message public le texte du refus d'un chemin relatif et le nom du fichier ; après D2, ce texte est dans la cause | `minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java:253-254`, `:272-273` |
| La ligne `MINOS bootstrap failed` n'est écrite que par `MinosLauncher.launch`, visible du seul package | `minos-cli/src/main/java/com/minos/cli/MinosLauncher.java:60`, `:91`, `:97` |
| Les textes de la politique d'URL aussi | `PostgresJdbcUrlPolicyShapeTest.java:22-24`, `:95` |

Relevé des textes fixes passés par la liste de mots de `looksSensitive` : dix masqués (huit de `MinosRuntimeSettings`, un de `PostgresConnectionFactory`, un de `PostgresJdbcUrlPolicy`).
S'y ajoutent les refus de `BoundedProperties.readUtf8` sur « MINOS secret file », et un paramètre d'URL refusé dont le nom contient un de ces mots.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le dépannage renvoie à un message réduit à `IOException` | `docs/user/troubleshooting.md:471` | `DoctorCommand` | Ce changement |
| Le fichier de mot de passe est lu même quand le stockage choisi est local : un réglage resté en place et cassé bloque le stockage local | `StorageBackendConfiguration.java:74-81` | usage attendu, aucune exigence | Vu par lecture, non reproduit ; hors périmètre. Le code rendu nommera au moins le fichier ; le dépannage le dira |

## Exigences couvertes

- persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause : D1.
- persistance-snapshots › Un mot de passe PostgreSQL indisponible a son propre code : D1, D2.
- surfaces-publiques › Un refus de configuration PostgreSQL reste lisible en sortie publique : D1, D3.

## Objectifs et non-objectifs

Objectif : que chaque refus de configuration PostgreSQL dise quoi corriger. Non-objectif : un code par défaut du fichier.

## Responsabilités et frontières des composants

- `minos-domain` : deux valeurs dans `StorageOpenCause`, dont la Javadoc annonce la liste fermée.
- `minos-engine` : `StorageBackendConfiguration.resolve` classe l'échec de lecture ; `MinosRuntimeSettings.secret` reste neutre et garde ses textes, conservés dans la cause chaînée.
- `minos-api` : `MinosApiSupport.openApplication` rend un réglage invalide en requête invalide.
- `minos-storage` : `PostgresConnectionFactory` classe le mot de passe manquant ; `PostgresJdbcUrlPolicy` reformule deux textes.

Direction respectée (ARCH-0068) : `minos-engine` et `minos-storage` dépendent déjà de `minos-domain`. Aucune interface nouvelle.

## Modèle de domaine et invariants

Voir la vue de domaine. Invariant existant : aucun code n'est masqué par `PublicErrorMessages`.

## Traitements et interactions

Voir la séquence.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

`minos doctor --format json` : `storage.cause` accepte deux valeurs de plus. Codes de sortie inchangés. Les appelants Java qui attrapent `IOException` ne changent pas : `StorageOpenFailure` en est une.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable : échec avant toute connexion.

## Sécurité et isolation

Aucune valeur, aucun chemin et aucun nom de fichier n'entre dans un message public. Le détail reste dans la cause chaînée ; le refus d'une valeur qui n'est pas un chemin y est un texte fixe. Le journal privé applique en plus la règle de SEC-0084. Le refus
reste fail-closed : ni repli sur un autre stockage, ni mot de passe vide accepté.

## Erreurs et reprise

`IOException` et `InvalidPathException` levées par la lecture du secret sont classées, la seconde comme un réglage invalide (`StorageOpenFailure#isInvalidSetting`), que l'API Java rend `INVALID_REQUEST` ; toute autre exception garde sa voie. Corriger le réglage, puis relancer.

## Observabilité

`minos doctor` et la ligne d'échec portent le code ; le dépannage associe chaque code à ce qu'il faut vérifier.

## Performance et mesure

Non applicable.

## Compatibilité, migration et retour arrière

Additif. Un script qui attendait `STORAGE_OPEN_FAILED` pour ce cas lit un autre code : note de version. Aucune migration.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui classe un mot de passe indisponible ? | Surfaces, Persistance et secrets, domaine | Un mot de passe PostgreSQL indisponible a son propre code | `docs/architecture/diagrams/capacites/persistance-snapshots.md`, en faisant évoluer la vue « Qui classe la cause d'une ouverture PostgreSQL en échec » |
| Séquence nominale et refus | sequenceDiagram (UML) | Où l'ouverture s'arrête-t-elle quand le mot de passe manque ? | Surfaces, Persistance et secrets | Un refus de configuration PostgreSQL reste lisible en sortie publique | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Activité ou décision | flowchart (activité) | Quel refus reçoit un code, et lequel garde son texte ? | Persistance et secrets | les trois exigences | `persistance-snapshots.md` |
| Domaine | classDiagram (UML) | Quels codes la liste fermée contient-elle ? | domaine | Un échec d'ouverture PostgreSQL nomme la classe de sa cause | `persistance-snapshots.md`, vue « Quel type porte le code de cause » mise à jour |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ne change | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance nouvelle entre modules | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : l'échec précède toute connexion au serveur | | | |

### Qui classe un mot de passe indisponible ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant, cible en pointillé · Exigences : persistance-snapshots › Un mot de passe PostgreSQL indisponible a son propre code

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    doctor["minos-cli : DoctorCommand"]
    launcher["minos-cli : MinosLauncher"]
  end
  subgraph persistance["Persistance et secrets"]
    configuration["minos-engine : StorageBackendConfiguration"]
    settings["minos-engine : MinosRuntimeSettings"]
    pool["minos-storage : PostgresConnectionFactory"]
    migrator["minos-storage : PostgresSchemaMigrator"]
  end
  subgraph domaine["minos-domain : com.minos.diagnostics"]
    failure["StorageOpenFailure et StorageOpenCause"]
  end
  configuration -->|"lit le fichier désigné"| settings
  migrator -->|"états SQL"| failure
  configuration -.->|"cible : fichier indisponible"| failure
  pool -.->|"cible : aucun mot de passe"| failure
  doctor -->|"lit le code"| failure
  launcher -->|"rend le message, qui porte le code"| failure
```

Le classement se fait là où le sens est connu : le lecteur de réglages ne sait pas que ce secret est celui de PostgreSQL. L'API Java, omise, ne rend pas le code (hors périmètre).

### Où l'ouverture s'arrête-t-elle quand le mot de passe manque ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › Un refus de configuration PostgreSQL reste lisible en sortie publique

```mermaid
sequenceDiagram
  autonumber
  actor O as Opérateur
  participant D as DoctorCommand
  participant C as StorageBackendConfiguration
  participant S as MinosRuntimeSettings
  participant P as PostgresConnectionFactory
  O->>D: minos doctor
  D->>C: ouverture de l'application, resolve
  C->>S: secret(...)
  alt fichier désigné inutilisable
    S-->>C: IOException
    C-->>D: StorageOpenFailure(POSTGRES_CREDENTIAL_FILE_UNAVAILABLE)
    D-->>O: storage UNAVAILABLE et ce code, sortie 1
  else ni valeur ni fichier
    S-->>C: aucun mot de passe
    C->>P: configuration sans mot de passe
    P-->>D: StorageOpenFailure(POSTGRES_CREDENTIAL_MISSING)
    D-->>O: storage UNAVAILABLE et ce code, sortie 1
  else mot de passe lu
    S-->>C: mot de passe
    C->>P: configuration complète
    P-->>D: stockage ouvert, ou échec classé par état SQL
  end
```

Dans les deux refus, aucune connexion n'est tentée. La création du backend par la racine de composition est omise.

### Quel refus reçoit un code, et lequel garde son texte ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les trois exigences du changement

```mermaid
flowchart TD
  debut(["Configuration PostgreSQL"]) --> fichier{"fichier désigné, et utilisable ?"}
  fichier -->|"désigné, inutilisable"| c1(["POSTGRES_CREDENTIAL_FILE_UNAVAILABLE"])
  fichier -->|"utilisable, ou non désigné"| reglages{"URL et utilisateur présents ?"}
  reglages -->|"non"| t1(["texte qui nomme le réglage"])
  reglages -->|"oui"| passe{"mot de passe présent ?"}
  passe -->|"non"| c2(["POSTGRES_CREDENTIAL_MISSING"])
  passe -->|"oui"| url{"URL acceptée ?"}
  url -->|"non, paramètre au nom retenu"| t2(["texte sans le nom du paramètre"])
  url -->|"non, autre défaut"| t3(["texte qui nomme le défaut"])
  url -->|"oui"| sql(["connexion, puis classement par état SQL"])
```

L'ordre est celui du code actuel. Une valeur directe du mot de passe prime sur le fichier, qui n'est alors pas lu.

### Quels codes la liste fermée contient-elle ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause

```mermaid
classDiagram
  class StorageOpenFailure {
    <<exception>>
    +StorageOpenCause openCause()
    +String getMessage()
  }
  class StorageOpenCause {
    <<enumeration>>
    POSTGRES_UNREACHABLE
    POSTGRES_AUTHENTICATION_REFUSED
    POSTGRES_DATABASE_NOT_FOUND
    POSTGRES_PRIVILEGE_REFUSED
    POSTGRES_CREDENTIAL_FILE_UNAVAILABLE
    POSTGRES_CREDENTIAL_MISSING
    POSTGRES_OPEN_FAILED
  }
  class IOException
  IOException <|-- StorageOpenFailure
  StorageOpenFailure --> "1" StorageOpenCause
```

Les deux codes `CREDENTIAL` sont nouveaux ; les cinq autres existent.

## Décisions

### D1 — Deux codes, sans mot que la protection écarte

[Décision de conception] « CREDENTIAL » n'est pas dans la liste de mots de `looksSensitive`, contrairement à « SECRET » et « PASSWORD ». L'audit proposait `STORAGE_SECRET_UNAVAILABLE` : la ligne d'échec des
autres commandes l'aurait masqué. Écarté : un code par défaut du fichier, que l'opérateur corrige au même endroit ; reformuler seulement les textes, qui laisserait `storage.cause` à `STORAGE_OPEN_FAILED`.

### D2 — Classer dans `StorageBackendConfiguration`

[Décision de conception] Écarté : faire lever le type classé par `MinosRuntimeSettings.secret`, méthode sans lien avec PostgreSQL.

### D3 — Garder les textes d'URL, réparer deux d'entre eux

[Décision de conception] « external PostgreSQL requires sslmode=verify-full » dit mieux quoi corriger qu'un code. Ce texte et celui du PostgreSQL géré (`PostgresJdbcUrlPolicy.java:85`, `:91`) nomment la règle, pas `MINOS_POSTGRES_URL` : l'exigence l'admet et ils ne changent pas. Le refus du préfixe est écrit sans la chaîne « jdbc: ». Le nom d'un paramètre refusé ou répété est
rendu seulement s'il suit `[A-Za-z][A-Za-z0-9_]*`, si le segment contient `=` et si `PublicErrorMessages.looksSensitive` l'accepte, sinon le texte dit qu'il est retenu. La comparaison avec les paramètres admis reste brute.

## Qualification des capacités

Qualifiée sous Windows et Linux. Le refus par droits de lecture n'est prouvé que sous Linux.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un script compare `STORAGE_OPEN_FAILED` | note de version |
| Un futur texte retombe sous la protection | le test 2.1 passe chaque refus par la sortie réelle |

## Vérification

`./mvnw -B -ntp -pl minos-domain,minos-engine,minos-storage,minos-api,minos-cli,minos-app -am test` ; les gates nommés dans la proposition. Aucun serveur PostgreSQL n'est nécessaire.

## Documentation durable à mettre à jour

Dossiers `persistance-snapshots.md` et `surfaces-publiques.md`, index des dossiers ; `docs/user/troubleshooting.md` (deux lignes, et la ligne `STORAGE_OPEN_FAILED`) ; `docs/user/cli.md:121` (« l'un des cinq codes », à écrire sans nombre) ; `docs/user/release-notes/unreleased.md`.

Bilan : tous faits, plus le paragraphe du dépannage sur un double BOM, dont le message n'est plus rendu pour le fichier de mot de passe. Reste à l'archivage : déplacer dans « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » des deux dossiers.

## Réalisation

Faits de « État vérifié au HEAD » relus au commit `78edbddd5`, avant toute modification : inchangés.

Rouges observés avant la correction : `IOException` au lieu de `StorageOpenFailure` (trois tests de `minos-engine`, un de `minos-storage`, un de `minos-app`), code `STORAGE_OPEN_FAILED` rendu par `doctor` pour un fichier absent. Après D1 et D2, seuls restaient rouges
le préfixe d'URL et le paramètre au nom sensible, dans `minos-storage` et `minos-app`.

Un test non prévu a changé : `PostgresStorageBackendProviderTest` lisait `MINOS_POSTGRES_PASSWORD` dans le message public ; il affirme maintenant le code, et ce nom dans la cause.

Textes publics changés, pour la relecture de sécurité :

| Refus | Avant, dans l'exception | Après | Sortie de `doctor` avant |
|---|---|---|---|
| Fichier de mot de passe inutilisable | texte de `MinosRuntimeSettings` | `unable to initialize MINOS PostgreSQL backend (POSTGRES_CREDENTIAL_FILE_UNAVAILABLE)` ; l'ancien texte est dans la cause | `IOException` |
| Aucun mot de passe | `missing required PostgreSQL setting: MINOS_POSTGRES_PASSWORD` | `unable to initialize MINOS PostgreSQL backend (POSTGRES_CREDENTIAL_MISSING)` ; l'ancien texte est dans la cause | `IOException` |
| URL sans le préfixe | `MINOS_POSTGRES_URL must use jdbc:postgresql://` | `MINOS_POSTGRES_URL must start with the JDBC prefix of PostgreSQL` | `IOException` |
| Paramètre refusé ou répété, au nom sensible | texte suivi du nom | même texte suivi de `(name withheld)` | `IOException` |
| Paramètre refusé ou répété, sans la forme d'un nom simple suivi de `=` | texte suivi du nom | même texte suivi de `(name withheld)` | texte suivi du nom |

API Java : les codes d'erreur ne changent pas. Une valeur de `minos.postgres.passwordFile` qui n'est pas un chemin valide reste `INVALID_REQUEST`, avec le message à code ; un fichier absent reste `IO_FAILURE`.

Statut proposé pour l'audit : AUD-QUA-36, corrigé par ce changement ; le suivi de l'audit n'est pas modifié ici.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause | les six scénarios existants | D1, domaine | 1.2 | tests existants : `PostgresStorageBackendProviderTest#anUnreachableServerFailsOpeningWithoutLeakingTheSecret`, `PostgresOpenFailureTest`, `PostgresOpenFailureServerTest` (sauté sans serveur) |
| persistance-snapshots › Un mot de passe PostgreSQL indisponible a son propre code | Chaque défaut du fichier | D1, D2, activité | 1.1, 1.2 | `StorageBackendConfigurationTest#everyDefectOfThePasswordFileHasTheSameCodeAndAPublicMessageWithoutTheFile` |
| même exigence | Chaque défaut du fichier, valeur qui n'est pas un chemin | D2 | 1.1, 1.2 | `StorageBackendConfigurationTest#onlyAPasswordFileThatIsNotAPathIsAnInvalidSetting`, `StorageOpenFailureTest#onlyAFailureBuiltOnAnIllegalArgumentIsAnInvalidSetting` |
| même exigence | Fichier sans droit de lecture | D1, D2 | 1.1, 1.2 | `AbsoluteSecretFileTest#aSecretTheAccountMayNotReadHasTheCodeOfAnUnavailableFile` : Linux seulement, sauté sur le poste Windows, à constater dans le job Linux |
| même exigence | Aucun mot de passe configuré | D1 | 1.1, 1.2 | `PostgresConnectionFactoryConfigurationTest#aMissingPasswordHasItsOwnCode`, `PostgresStorageBackendProviderTest#refusesAMissingPasswordByItsCodeWithoutTryingAConnection` |
| même exigence | URL ou utilisateur manquant | D1 | 1.1 | `PostgresConnectionFactoryConfigurationTest#aMissingSettingIsNamedByItsEnvironmentVariableAndNeverEchoesTheOthers` |
| même exigence | Fichier lisible | D2 | 1.1 | `AbsoluteSecretFileTest#anAbsoluteSecretIsRead`, `StorageBackendConfigurationTest#resolvesPasswordFromFileWithoutPuttingItInMainConfiguration` (existants) |
| surfaces-publiques › Un refus de configuration PostgreSQL reste lisible en sortie publique | Fichier de mot de passe absent, par doctor | séquence | 2.1 | `PostgresConfigurationRefusalTest#doctorNamesAnAbsentPasswordFileInBothFormatsWithoutItsPath` (`minos-app`) |
| même exigence | Autre commande | séquence | 2.1 | `PostgresConfigurationRefusalTest#anotherCommandFailsWithTheCodeOfTheUnavailablePassword`, `StorageUnavailableCliTest#anotherCommandNamesAnUnavailablePassword` (`minos-cli`, échec injecté) |
| même exigence | Serveur externe sans vérification TLS | D3 | 2.1 | `PostgresConfigurationRefusalTest#doctorNamesTheTlsRuleAnExternalServerBreaks` (vert avant la correction) |
| même exigence | URL sans le préfixe attendu | D3, activité | 2.1, 2.2 | `PostgresConfigurationRefusalTest#doctorNamesTheSettingWhoseUrlLacksTheExpectedPrefix`, `PostgresJdbcUrlPolicyShapeTest#aUrlThatIsNotAPostgresJdbcUrlIsRefused` |
| même exigence | Paramètre d'URL au nom sensible | D3, activité | 2.1, 2.2 | `PostgresConfigurationRefusalTest#doctorWithholdsOnlyTheNameOfAParameterThatLooksLikeASecret`, `PostgresJdbcUrlPolicyShapeTest#theNameOfAParameterThatLooksLikeASecretIsWithheldAndTheRefusalStaysReadable` |
| même exigence | Paramètre d'URL sans la forme d'un nom | D3 | 2.2 | `PostgresJdbcUrlPolicyShapeTest#whatHasNotTheShapeOfAParameterNameIsWithheld` |
| surfaces-publiques › Tout échec d'ouverture de l'API Java est une erreur publique classée et redactée (inchangée) | Valeur de configuration sensible | Erreurs et reprise | 1.2 | `OpenFailureTranslationTest#aPasswordFileSettingThatIsNotAPathIsAnInvalidRequestThatEchoesNoValue`, `OpenFailureTranslationTest#anAbsentPasswordFileIsAnInputOutputFailure` |

## Questions ouvertes

Aucune.
