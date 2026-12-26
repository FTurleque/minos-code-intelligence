**Profil :** complet — le message d'un échec d'ouverture et le comportement de `minos doctor` changent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Persistance et secrets » (`minos-storage`), « Surfaces et
contrats » (`minos-cli`), et `minos-domain` pour le type d'échec public (package `com.minos.diagnostics`, où vivent déjà
`SnapshotMemoryExhaustedException` et `UsageException`).

## État vérifié au HEAD

[Existant vérifié] au commit `d1eae9cc1` (code identique à `origin/main` `641f638a2` : aucun fichier de `minos-*`, `openspec/specs`, `scripts` ni `.claude` ne diffère). Lecture du code, plus une exécution sur le poste du mainteneur (MINOS 1.3.0
installé, pas le HEAD).

| Fait | Preuve |
|---|---|
| L'amorçage du schéma enveloppe toute `SQLException` dans un message unique | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:68-70` |
| Un schéma plus récent que le runtime a déjà son message propre | même fichier, `:61-63` |
| Le fournisseur ferme le pool puis relaie l'échec tel quel | `minos-storage/src/main/java/com/minos/storage/postgresql/PostgresStorageBackendProvider.java:14-22` |
| Le test d'un serveur injoignable compare le message à l'égalité | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresStorageBackendProviderTest.java:58-71` |
| La classe SQL `08` est déjà reconnue, en parcourant la chaîne d'exceptions | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java:598-604` |
| `doctor` lit les providers par une poignée paresseuse sur l'application | `minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java:164-166`, `minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java:123` |
| Un échec d'ouverture traverse la commande et est rendu par le lanceur | `minos-cli/src/main/java/com/minos/cli/support/LazyApplication.java:24-25`, `:42-52`, `minos-cli/src/main/java/com/minos/cli/MinosLauncher.java:86-89` |
| Les commandes, les permissions privées, le bac à sable et WSL sont sondés sans l'application | `DoctorCommand.java:167-173` (`HostDiagnosticsService.defaults()`, `:155-161`, `:359-361`) |
| En JSON, `providers` est une liste | `DoctorCommand.java:216-227` |
| `doctor` est caractérisé par un golden | `minos-app/src/test/resources/characterization/cli-doctor.golden` |

Exécution du 25 décembre 2026, `%LOCALAPPDATA%\Programs\MINOS\app\minos.exe` (1.3.0) : `project list` et `doctor`
rendent `error: MINOS bootstrap failed: unable to initialize MINOS PostgreSQL backend`. Avec
`MINOS_DIAGNOSTIC_LOG=enabled`, aucun fichier n'est apparu sous `data\logs\internal-failures`. Non vérifié : la cause
réelle sur ce poste, et le comportement du HEAD exécuté (seul le chemin de code a été lu).

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| `doctor` ne diagnostique pas la panne la plus bloquante | `docs/user/cli.md`, « `doctor` vérifie l'environnement MINOS » | `DoctorCommand.java:166` : échec avant tout rendu | Ce changement |
| Le remède documenté suppose de connaître la cause | `docs/user/troubleshooting.md:453` (PostgreSQL géré sans URL) | message unique pour les autres causes | Ce changement, puis page de dépannage |

| Le scénario « Aucune fuite » exclut tout chemin absolu de toute la sortie | spec `surfaces-publiques` du changement | `doctor` rend déjà `MINOS_HOME`, `Java home` et `command[…]`, que le scénario « Sections indépendantes » garde | Lecture retenue : aucun chemin absolu dans les lignes ajoutées ; reformuler le scénario avant l'archivage (décision du pilote) |
| Une route qui ouvre elle-même le stockage (`explorer`, `mcp`) n'échoue pas par `OpenFailure` | D5 | second `catch` de `MinosLauncher#launch` | Le renvoi à `doctor` y est ajouté pour le seul `StorageOpenFailure` |
| Un échec sans code perdait son message dans `doctor` | D3, D4 | `StorageBackendConfiguration#requireManagedPostgresqlReachable` : le remède est dans le message | `doctor` écrit ce message public sur stderr : `warning: storage could not be opened: …` |

## Exécution du candidat

[Existant vérifié] Le 26 décembre 2026, sous Windows, JAR `-all` construit sur la base `0a664457e` avec ce changement,
`MINOS_HOME` temporaire, PostgreSQL du script `scripts/dev/start-test-postgres.ps1` :

| Serveur de test | Commande | Résultat |
|---|---|---|
| arrêté | `doctor`, texte et JSON | `UNAVAILABLE`, `POSTGRES_UNREACHABLE`, code 1 |
| arrêté | `project list` | ligne `MINOS bootstrap failed` avec `POSTGRES_UNREACHABLE` et le renvoi à `doctor`, stdout vide, code 1 |
| démarré | `doctor`, texte et JSON | `AVAILABLE`, sans `cause` ni `notInspected` (code 1 : aucun provider installé dans ce `MINOS_HOME`) |
| démarré, mot de passe faux | `doctor`, texte et JSON | `UNAVAILABLE`, `POSTGRES_AUTHENTICATION_REFUSED`, code 1 |
| démarré, base inexistante | `doctor`, texte | `UNAVAILABLE`, `POSTGRES_DATABASE_NOT_FOUND`, code 1 |

Aucune de ces sorties ne contient l'hôte ni le mot de passe.

## Exigences couvertes

- persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause : D1, D2.
- surfaces-publiques › doctor rend son diagnostic quand le stockage ne s'ouvre pas : D3, D4.
- surfaces-publiques › Un échec d'amorçage du stockage renvoie à doctor : D5.

## Objectifs et non-objectifs

Objectif : que la sortie dise quelle famille de cause chercher, sans rien divulguer. Non-objectif : réparer, réessayer
ou replier vers un autre stockage.

## Responsabilités et frontières des composants

- `minos-storage` classe l'état SQL et lève le type d'échec public avec son code.
- `minos-domain` (`com.minos.diagnostics`) porte le type et la liste fermée des codes : il est visible des adaptateurs
  et des surfaces sans dépendance nouvelle (direction domain → … → surfaces, ARCH-0068).
- `minos-cli` : `DoctorCommand` intercepte `LazyApplication.OpenFailure` autour de la lecture des providers et des
  reprises ; `MinosLauncher` complète la ligne d'amorçage.

## Modèle de domaine et invariants

Voir le classDiagram. Invariant : le message public est construit à partir du code seul, jamais du message de la cause.

## Traitements et interactions

Voir la vue de séquence (doctor) et la vue d'activité (classement).

## États et transitions

Non applicable : `AVAILABLE` et `UNAVAILABLE` sont deux valeurs constatées à l'exécution d'une commande, sans transition
gérée.

## Contrats d'interface

Message d'ouverture : `unable to initialize MINOS PostgreSQL backend (<CODE>)`. Le préfixe actuel est conservé.

`minos doctor`, texte — lignes ajoutées avant le verdict :

```text
storage: AVAILABLE
```

```text
storage: UNAVAILABLE (POSTGRES_UNREACHABLE)
providers: NOT_INSPECTED (storage unavailable)
resumableRuns: NOT_INSPECTED (storage unavailable)
verdict: ACTION_REQUIRED
```

`minos doctor --format json` — clés ajoutées : `storage` (`{"state":"AVAILABLE"}` ou
`{"state":"UNAVAILABLE","cause":"<CODE>"}`) et, seulement en cas d'indisponibilité, `notInspected` (liste de noms de
sections). `providers` reste une liste, vide dans ce cas. Cause d'un échec sans code : `STORAGE_OPEN_FAILED`.

Autres commandes : `error: MINOS bootstrap failed: <message public>; run \`minos doctor\``. Codes de sortie inchangés
(`scripts/lib/partial-result-commands.json` non concerné).

## Persistance et intégrité

Non applicable : aucune écriture ; l'échec survient avant toute migration validée (transaction annulée).

## Transactions, concurrence et idempotence

Non applicable : le classement est une fonction pure de la chaîne d'exceptions.

## Sécurité et isolation

- Le message du serveur PostgreSQL peut citer l'utilisateur, la base et l'hôte : il reste dans la cause chaînée, que
  seul le journal privé opt-in reçoit (capacité `journalisation`), et n'entre jamais dans le message public.
- Les codes sont des constantes ; aucune valeur de configuration n'est rendue.
- Fail-closed inchangé : aucune commande ne s'exécute sur un stockage de repli.

## Erreurs et reprise

Après l'échec, rien n'est modifié. L'utilisateur relance après avoir corrigé la cause.

## Observabilité

Le code de cause est la nouvelle information observable. La ligne `diagnostic reference` du journal privé est conservée
pour les commandes autres que `doctor`.

## Performance et mesure

Non applicable : aucun travail ajouté sur le chemin nominal, hors une ligne rendue.

## Compatibilité, migration et retour arrière

Additif pour le JSON de `doctor`. Le texte gagne une ligne : un script qui lit la dernière ligne `verdict:` n'est pas
affecté. Le message d'ouverture change de suffixe : un appelant qui le comparait à l'égalité doit comparer le préfixe.
Retour arrière : rétablir le message et retirer la section.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui classe la cause, et qui la rend ? | Persistance et secrets, Surfaces et contrats | les trois exigences | `docs/architecture/diagrams/capacites/persistance-snapshots.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Que fait `doctor` quand l'ouverture échoue ? | Surfaces et contrats | surfaces-publiques › doctor rend son diagnostic quand le stockage ne s'ouvre pas | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Activité ou décision | flowchart (activité) | Comment un état SQL devient-il un code ? | Persistance et secrets | persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause | `persistance-snapshots.md` |
| Domaine | classDiagram (UML) | Quel type porte le code jusqu'à la surface ? | minos-domain | même exigence | `persistance-snapshots.md` |
| États | stateDiagram-v2 (UML) | Non applicable : aucune transition gérée | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun schéma ni format modifié | | | |
| Packages | flowchart (packages) | Non applicable : `minos-storage` et `minos-cli` dépendent déjà de `minos-domain` | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus ni port nouveau | | | |
| Contexte externe | flowchart (contexte) | Non applicable : PostgreSQL est déjà au contexte ; son protocole ne change pas | | | |

### Qui classe la cause, et qui la rend ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les trois exigences du delta

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-cli"]
    launcher["MinosLauncher"]
    doctor["DoctorCommand"]
    lazy["LazyApplication : OpenFailure"]
  end
  subgraph persistance["Persistance et secrets : minos-storage"]
    migrator["PostgresSchemaMigrator"]
    classifier["classement de l'état SQL (cible)"]
  end
  subgraph domaine["minos-domain : com.minos.diagnostics"]
    failure["échec d'ouverture avec code (cible)"]
  end
  doctor --> lazy
  launcher --> lazy
  lazy -->|"ouvre"| migrator
  migrator -.->|"cible"| classifier
  classifier -.->|"lève"| failure
  doctor -.->|"cible : lit le code"| failure
  launcher -.->|"cible : lit le code"| failure
```

Le classement reste dans l'adaptateur PostgreSQL ; les surfaces ne connaissent que le type du domaine.

### Que fait doctor quand l'ouverture échoue ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › doctor rend son diagnostic quand le stockage ne s'ouvre pas

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant D as DoctorCommand
  participant L as LazyApplication
  participant S as stockage PostgreSQL
  participant H as HostDiagnosticsService
  U->>D: minos doctor
  D->>L: providers()
  L->>S: ouverture
  alt ouverture réussie
    S-->>L: backend
    L-->>D: providers
    D->>H: commandes, permissions, bac à sable
    D-->>U: rapport, storage AVAILABLE, verdict selon les providers
  else ouverture en échec
    S-->>L: échec avec code
    L-->>D: OpenFailure
    D->>H: commandes, permissions, bac à sable
    D-->>U: rapport, storage UNAVAILABLE (code), notInspected, ACTION_REQUIRED, code 1
  end
```

Les sondes de l'hôte ne dépendent pas de l'application : elles sont rendues dans les deux branches.

### Comment un état SQL devient-il un code ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause

```mermaid
flowchart TD
  debut(["SQLException de l'ouverture"]) --> chaine["Parcourir l'exception et ses suivantes"]
  chaine --> c08{"un état commence par 08 ?"}
  c08 -->|"oui"| unreachable(["POSTGRES_UNREACHABLE"])
  c08 -->|"non"| c28{"un état commence par 28 ?"}
  c28 -->|"oui"| auth(["POSTGRES_AUTHENTICATION_REFUSED"])
  c28 -->|"non"| c3d{"un état vaut 3D000 ?"}
  c3d -->|"oui"| base(["POSTGRES_DATABASE_NOT_FOUND"])
  c3d -->|"non"| c42{"un état vaut 42501 ?"}
  c42 -->|"oui"| droit(["POSTGRES_PRIVILEGE_REFUSED"])
  c42 -->|"non"| autre(["POSTGRES_OPEN_FAILED"])
```

L'ordre fixe la réponse quand la chaîne porte plusieurs états. Tout état hors liste, ou absent, rend le code général.

### Quel type porte le code jusqu'à la surface ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause

```mermaid
classDiagram
  class StorageOpenFailure {
    <<exception, cible>>
    +StorageOpenCause openCause()
    +String getMessage()
  }
  class StorageOpenCause {
    <<enumeration, cible>>
    POSTGRES_UNREACHABLE
    POSTGRES_AUTHENTICATION_REFUSED
    POSTGRES_DATABASE_NOT_FOUND
    POSTGRES_PRIVILEGE_REFUSED
    POSTGRES_OPEN_FAILED
  }
  class IOException
  IOException <|-- StorageOpenFailure
  StorageOpenFailure --> "1" StorageOpenCause
```

Le type étend `IOException` pour que le contrat de
`StorageBackendProvider.open` ne change pas.

## Décisions

### D1 — Liste fermée de quatre classes et un code général

[Proposition] `08` (connexion), `28` (autorisation), `3D000` (base inexistante), `42501` (droit insuffisant) sont les
causes qu'un opérateur corrige différemment. Formes déclarées non lues : toute autre classe, dont un échec de
`CREATE EXTENSION vector`, non mesuré. Écarté : rendre l'état SQL brut, qui n'est pas une information d'action.

### D2 — Le type d'échec vit dans `minos-domain`

[Proposition] `com.minos.diagnostics` porte déjà les échecs publics classés. Écarté : un type dans `minos-storage`,
que `minos-cli` ne doit pas nommer (un adaptateur n'est pas visible d'une surface).

### D3 — `doctor` intercepte l'échec, il ne contourne pas l'application

[Proposition] `DoctorCommand` intercepte `LazyApplication.OpenFailure` dans son corps, autour de la lecture des
providers et des reprises ; aujourd'hui le support de commande le relaie tel quel au lanceur
(`minos-cli/src/main/java/com/minos/cli/support/CliCommandSupport.java:156-159`). Écarté : faire lire les providers par `doctor` sans
l'application, qui dupliquerait la composition de `minos-bootstrap`.

### D4 — `providers` garde son type JSON

[Décision de conception] Une liste vide plus `notInspected` : un client typé ne casse pas. Une liste vide seule serait
lue comme « aucun provider ».

### D5 — Les autres commandes renvoient à `doctor`

[Proposition] Une phrase fixe ajoutée par le lanceur, pour toute cause d'amorçage.

## Qualification des capacités

Qualifiée sur les deux systèmes pour le classement (fonction pure) et pour un serveur injoignable (port fermé de la
boucle locale). Partielle : mot de passe refusé, base absente et droit refusé contre un serveur réel ne sont joués que
là où le serveur de test est fourni.

## Risques et compromis

- [Risque] Un pilote JDBC futur change un état SQL → le code général reste rendu ; rien n'est faux, seulement moins précis.
- [Risque] Le golden `cli-doctor.golden` change → relu ligne à ligne, jamais régénéré à l'aveugle.

## Vérification

`./mvnw -B -ntp -pl minos-storage,minos-cli,minos-app -am test` ; `python scripts/architecture/check-private-io.py` ;
`python .claude/scripts/run_gates.py`. Sur le poste Windows : un seul build Maven à la fois. Non vérifiable hors CI
Linux sans serveur : les scénarios à serveur réel.

## Documentation durable à mettre à jour

`docs/user/troubleshooting.md` (une entrée par code), `docs/user/cli.md` (section `doctor`),
`docs/user/docker-runtime.md`, dossiers `persistance-snapshots.md` et `surfaces-publiques.md`,
`docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause | Serveur injoignable | D1, composants | 1.1, 1.2 | `PostgresStorageBackendProviderTest#anUnreachableServerFailsOpeningWithoutLeakingTheSecret` ; assemblage : `PostgresUnavailableDoctorTest#anotherCommandFailsWithTheClassifiedCause` |
| idem | Classement de chaque état de la liste ; État hors liste ; Cause chaînée | D1, activité | 1.1, 1.2 | `PostgresOpenFailureTest#everyListedStateHasItsOwnCode`, `#anyOtherStateHasTheGeneralCode`, `#theStateOfAFollowingExceptionIsRead`, `#anUnreachableServerPrevailsOverTheOtherStatesOfTheChain` |
| idem | Message du serveur non recopié | « Sécurité et isolation », classes | 1.1, 1.2 | `PostgresOpenFailureTest#theMessageOfTheServerStaysInTheCause`, `StorageOpenFailureTest#theMessageIsBuiltFromTheCodeAloneAndIsPublic` |
| idem | Mot de passe refusé par un serveur réel | « Qualification » | 1.3, 1.4 | `PostgresOpenFailureServerTest#aRefusedPasswordIsAnAuthenticationRefusal` (sauté sans serveur) ; base absente et droit refusé dans la même classe |
| surfaces-publiques › doctor rend son diagnostic quand le stockage ne s'ouvre pas | PostgreSQL injoignable, texte et JSON | D3, D4, séquence | 2.1, 2.2 | `StorageUnavailableCliTest#doctorRendersItsTextReportWithTheCodeOfTheCause`, `#doctorRendersItsJsonReportWithTheCodeOfTheCause` ; assemblage : `PostgresUnavailableDoctorTest#doctorNamesTheCauseInBothFormatsAndPublishesNoConnectionSetting` |
| idem | Sections indépendantes ; Stockage disponible ; Aucune fuite | D3, D4 | 2.1, 2.2 | `StorageUnavailableCliTest#doctorRendersTheSectionsOfTheHostAsWithAnOpenStorage`, `#doctorSaysThatAnOpenStorageIsAvailable`, `#doctorPublishesNothingOfTheCause` (chemin absolu : lignes ajoutées seulement, voir « Écarts ») ; `cli-doctor.golden` |
| surfaces-publiques › Un échec d'amorçage du stockage renvoie à doctor | les trois scénarios | D5 | 3.1, 3.2 | `StorageUnavailableCliTest#anotherCommandNamesTheCauseAndRefersToDoctor`, `#anotherCommandKeepsThePublicMessageOfAFailureWithoutACode`, `#helpAndAUsageErrorDoNotOpenTheStorage` ; toutes les commandes de lecture : `LazyWiringGuardTest#anOpenFailureIsStillReportedAsABootstrapFailureByEveryCommandThatNeedsTheApplication` |

## Questions ouvertes

- État SQL d'une extension `vector` non installable (voir la proposition).
