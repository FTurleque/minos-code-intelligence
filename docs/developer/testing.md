# Tests, validation et contribution

MINOS utilise une discipline de validation stricte : un résultat local n’est une preuve que pour le **SHA exact** testé.

## Porte locale

Commande de référence :

```powershell
.\mvnw.cmd clean verify
```

Avant la commande :

```powershell
git status
git rev-parse HEAD
java -version
.\mvnw.cmd -version
```

Le build doit tourner réellement sous Java 21.

### Fins de ligne des scripts POSIX d'un clone Windows

`.gitattributes` épingle en LF les `*.sh`, `mvnw` et `.mvn/wrapper/maven-wrapper.properties`, et en CRLF les `*.cmd` (AUD-DEP-02) : un script extrait en CRLF par un clone à `core.autocrlf=true` est refusé par bash (`set: pipefail\r: invalid option name`), en particulier depuis WSL2 sur la même copie de travail. L'attribut agit sur les extractions suivantes, pas sur les fichiers déjà présents. Un clone ou un worktree créé avant la règle se remet à niveau une fois, depuis sa racine, en Git Bash :

```bash
git ls-files -z -- '*.sh' mvnw .mvn/wrapper/maven-wrapper.properties | xargs -0 rm --
git checkout -- '*.sh' mvnw .mvn/wrapper/maven-wrapper.properties
git ls-files --eol -- '*.sh' mvnw   # chaque ligne : i/lf w/lf attr/text eol=lf
```

`python scripts/quality/check-posix-script-eol.py` garde la règle pour chaque nouveau script ; il lit l'index et les attributs, pas la copie de travail.

## Pipeline Maven

Le build utilise notamment :

```text
maven-enforcer-plugin
maven-compiler-plugin
maven-surefire-plugin
maven-failsafe-plugin
maven-jar-plugin
maven-dependency-plugin
maven-shade-plugin
```

`verify` exécute aussi les tests d’intégration Failsafe lorsqu’ils correspondent aux conventions configurées.

## Types de tests

### Tests unitaires de domaine

Ils verrouillent les invariants : symboles, relations, critères, normalisation, scoring et bornes.

### Tests de stores

Ils vérifient la persistance, l’historique et la promotion des snapshots.

Un test d'idempotence relit l'état après le second appel (nombre de lignes, contenu rechargé par une instance neuve du store, `schema_version`) : un test qui se contente de survivre à deux appels reste vert quand une ligne est dupliquée en silence.

### Tests PostgreSQL

Les tests d'intégration PostgreSQL de `minos-storage` (classes qui étendent `PostgresTestSupport`) se connectent à un serveur pgvector **démarré hors de la JVM** : aucun test ne démarre de conteneur ni ne parle au démon Docker, et ni Testcontainers ni docker-java ne font partie des dépendances (R-27, AUD-DEP-14).

Démarrer le serveur, puis lancer les tests :

```bash
bash scripts/dev/start-test-postgres.sh          # ou scripts/dev/start-test-postgres.ps1 (Windows PowerShell 5.1, pwsh)
export MINOS_TEST_POSTGRES_PASSWORD=<valeur affichée par le script>
./mvnw -B -ntp -pl minos-storage -am verify "-Dminos.postgresql.tests.required=true" \
  "-Dminos.postgresql.test.url=jdbc:postgresql://127.0.0.1:55432/postgres" "-Dminos.postgresql.test.user=minos"
bash scripts/dev/start-test-postgres.sh --stop   # supprime le conteneur et son volume
```

- Le script démarre l'image épinglée lue dans sa source unique (défaut de `MINOS_POSTGRES_IMAGE` dans `docker/compose-mcp.connected.yaml`), liée à `127.0.0.1` seulement (`--port` / `-Port` pour un autre port), attend son healthcheck (60 s au plus, conteneur et volume supprimés sinon) et affiche les paramètres. Le mot de passe est généré à chaque démarrage et passé à `docker` par l'environnement, jamais en argument.
- Paramètres : propriété système, sinon variable d'environnement — `minos.postgresql.test.url` / `MINOS_TEST_POSTGRES_URL` (URL JDBC d'une base d'administration), `minos.postgresql.test.user` / `MINOS_TEST_POSTGRES_USER` (droit `CREATEDB`), `minos.postgresql.test.password` / `MINOS_TEST_POSTGRES_PASSWORD`. Le mot de passe passe de préférence par la variable, absente de la ligne de commande ; les JVM de PIT n'héritent que de l'environnement, pas des `-D` de Maven.
- Chaque classe travaille dans sa propre base (`minos_t_` + 12 caractères hexadécimaux), créée avant son premier test et supprimée (`DROP DATABASE … WITH (FORCE)`) après le dernier, avec les bases créées par `createFreshDatabase` : aucun résultat ne dépend de l'ordre des classes.
- `PostgresInspectionRoleTest` crée puis supprime le rôle `minos_inspect`, global au serveur : l'utilisateur de test doit pouvoir créer un rôle (celui du script est super-utilisateur). Il lit les deux scripts SQL du rôle dans `docker/scripts/mcp-lifecycle.ps1`, leur source unique.
- Sans serveur, les tests sont **sautés et comptés** par Surefire, avec une raison qui nomme le paramètre manquant ou la cause (serveur injoignable, authentification refusée, `CREATEDB` refusé). Avec `-Dminos.postgresql.tests.required=true`, la même situation **fait échouer** chaque classe ; aucun message ne contient le mot de passe.
- En CI, le job `Verify (ubuntu-24.04)` lit l'image avant la connexion à Docker Hub, la tire, se déconnecte, puis démarre le conteneur par `start-test-postgres.sh --github-env` (mot de passe masqué, transmis par `$GITHUB_ENV`) et passe le mode requis. Le job Windows ne démarre aucun PostgreSQL : les tests y sont sautés et le scope JaCoCo `m30-postgresql-pgvector` est exclu (`--skip-scope`). Le job `mutation` de `code-audit.yml` démarre le même conteneur.

### Tests de concurrence : prouver une attente

Un test qui affirme « le concurrent attend le verrou » ne s'appuie jamais sur un délai fixe (`Thread.sleep` puis assertion négative) : sur un runner chargé, un verrou retiré laisse ce test vert parce que le concurrent n'a pas encore tourné. Il observe un **signal positif** d'attente, avec une échéance qui fait échouer le test (jamais un passage par défaut), puis affirme l'absence d'effet. Trois moyens, selon le verrou :

| Verrou | Signal | Aide |
|---|---|---|
| Verrou de la JVM (`ReentrantLock`, bail en mémoire) et verrou de fichier pris par `BoundedFileLease` (même JVM ou autre JVM : l'attente y est une pause bornée entre deux `tryLock`) | le fil du concurrent est `WAITING` ou `TIMED_WAITING` avec un cadre de la classe qui porte l'attente | `com.minos.testsupport.ParkedThreads.awaitParkedIn` (test-jar de `minos-engine`) |
| Verrou consultatif PostgreSQL | `pg_locks` montre la demande **non accordée** sur la clé du projet, dans la base courante | `PostgresTestSupport.awaitAdvisoryLockWaiter` |
| Verrou bloquant dans un appel natif, sans fil observable | loquet posé juste avant l'appel bloquant, puis attente bornée d'un signal positif « acquis », attendu absent (preuve indirecte, à compléter par la preuve de non-vacuité) | trois lignes de `CountDownLatch` dans le test |

Le concurrent pose d'abord un loquet « démarré » et publie son `Thread` : avant ce loquet, un fil de pool attend dans la file de l'exécuteur, ce qui ne prouve rien.

**Preuve de non-vacuité.** Un test de verrou nouveau ou réécrit est vu rouge une fois : le verrou est neutralisé **localement, sans commit** (acquisition remplacée par un passage direct), le test doit échouer, la sortie rouge est consignée dans le changement OpenSpec, puis la production est restaurée (`git status -- '*/src/main/*'` vide avant de commiter). Un test qui reste vert sans verrou n'est pas terminé.

**Rejeu.** Un test de concurrence nouveau ou réécrit est rejoué 50 fois avant d'être déclaré stable : `@RepeatedTest(50)` temporaire (retiré avant commit) ou boucle sur `./mvnw -B -ntp -pl <module> -am test "-Dtest=Classe#methode"`. Un seul échec renvoie à la réécriture. Le décompte, et la plateforme qui n'a tourné qu'en CI, sont consignés.

**Absence d'un effet périodique.** Un test qui affirme qu'un superviseur périodique n'a rien fait (aucun dépassement, aucun arrêt) ou qui lit ce qu'il a observé attend d'abord des **échantillons comptés** : au moins deux (le premier a pu commencer avant l'écriture du test), dans une échéance qui fait échouer le test. Modèle : `ProviderWriteQuotaSupervisor.sampleCount()` et l'aide `awaitTwoSamples` de `ProviderWriteQuotaSupervisorTest`, dont le cas « superviseur qui n'échantillonne pas » prouve que l'aide échoue.

**Cadence.** Une borne de fréquence se juge sur la **durée mesurée** par `System.nanoTime()`, jamais sur la durée du sommeil demandé par le test : la fenêtre s'ouvre après un premier signal observé (première énumération) et la phase initiale, on lit l'horloge puis le compteur à l'ouverture, le compteur puis l'horloge à la fermeture, et un verdict pur (au moins un, au plus N par seconde mesurée) juge le couple ; ses cas à valeurs injectées sont des tests à part. Modèles : `ProcessOwnershipTrackerCadenceTest` (runtime) et `MinosProcessSupervisorCadenceTest` (plugin), dont les périodes sont recopiées sans contrôle d'égalité.

**Mesure de tas.** Une mesure de tas répète collecte et lecture jusqu'à deux lectures consécutives égales, dans une limite de tours, et échoue sinon (`com.minos.testsupport.SettledHeap.bytes`, test-jar de `minos-engine`) ; aucune pause fixe entre deux collectes.

**Affirmation constante.** `assertTrue(true)` n'est pas une preuve. Un test de bail affirme un fait observé : après une fermeture refusée, un concurrent sur un autre fil est vu en attente ou échoue à une échéance courte, puis obtient le bail après la fermeture par le propriétaire (`ProjectLeaseOwnershipTest`, `SnapshotProjectLeaseTest`, AUD-TST-07).

### Tests de frontières

Exemples :

```text
NamespaceConventionTest
ProviderBoundaryTest
MinosApiContractTest
MinosMultiRepositoryApiContractTest
```

Ils empêchent notamment une fuite de types fournisseur ou de packages internes vers les contrats publics.

### Tests du front de l'explorateur (Node)

Le script de la page de l'explorateur est exécuté par des tests `node:test` (`minos-explorer/src/test/js/`), lancés par `python scripts/quality/check-explorer-front.py`. Ce gate exige **Node 20 ou plus** dans le `PATH` : sans Node, il échoue (code 1), il ne saute pas. Aucun paquet npm n'est installé. Maven ne lance pas ces tests et ne les copie pas dans `target/classes` (ce ne sont pas des ressources). Détail : [semantic-explorer.md](semantic-explorer.md#page-embarquée) et [quality-gates.md](quality-gates.md).

### Variables d'environnement des tests

Un test ne lit jamais l'environnement de l'hôte pour décider de son résultat. Un test de processus fils pose lui-même l'environnement de ce processus (modèle : `ChildJvm` de `minos-provider-scip`, qui vide l'environnement puis pose `PATH` et `JAVA_HOME`). Une moitié de test propre à un système s'écrit dans un test `@EnabledOnOs`, compté comme sauté ailleurs, jamais derrière un `if`. `minos-provider-scip` retire `JAVA_HOME` du JVM de ses tests (`excludedEnvironmentVariables` de surefire) : un test qui lirait le `JAVA_HOME` de l'hôte y échoue partout, CI comprise (AUD-TST-18).

Un test de processus fils **échoue**, sans se sauter, quand son fils ne démarre pas ou ne signale pas qu'il est prêt : le message porte le code de sortie du fils et la fin bornée de sa sortie d'erreur, vidée en continu pour que le fils ne se bloque jamais sur un tube plein (modèle : `LockHolder` de `FileSemanticSyncConsistencyTest`, AUD-TST-05).

### Fixtures réelles

Le dépôt contient des fixtures qui servent à mesurer le comportement sur de vrais artefacts SCIP et de vrais graphes.

Les tests `*RealFixtureTest` doivent produire des mesures reproductibles, pas seulement des mocks.

### Qualification du confinement (bubblewrap, cgroup v2, AppContainer)

Les tests de `minos-runtime-local` qui qualifient le confinement des providers dépendent d'un mécanisme du système d'exploitation :

| Système | Prérequis | Classes concernées |
|---|---|---|
| Linux | bubblewrap + prlimit, racine cgroup v2 déléguée (`MINOS_SANDBOX_CGROUP_ROOT`, voir `scripts/ci/delegate-linux-cgroup.sh`), capacité de propriété de processus forte | `LinuxBubblewrapWorkerSandboxBackendTest`, `LinuxBubblewrapWorkerSandboxIsolationTest`, `LinuxCgroupJobContainmentTest`, `LinuxCgroupJobOwnershipIsolationTest`, `LinuxStrongProcessOwnershipContainmentTest`, `LinuxSandboxToolchainHomeTest` (JVM du JDK de `JAVA_HOME` lancée dans le bac à sable ; le cas du JDK de paquet est sauté par hypothèse nommée sans JDK Debian sous `/usr/lib/jvm`) |
| Windows | AppContainer + Job Object | `WindowsAppContainerWorkerSandboxBackendTest`, `WindowsJobObjectContainmentTest`, `WindowsStrongProcessOwnershipContainmentTest`, `WindowsAppContainerRecoveryOwnershipTest`, `WindowsNonElevatedIndexingTest` |

- Un test propre à une plateforme est restreint par `@EnabledOnOs` : il est **compté comme sauté** sur l'autre système (jamais un `return` anticipé qui le fait passer à vide). `python scripts/quality/check-test-platform-guards.py` (job `invariants`, voir [quality-gates.md](quality-gates.md)) refuse ce retour anticipé dans les sources de test de tous les modules, sur une ou plusieurs lignes.
- Un test qui a besoin d'un lien symbolique le crée par `com.minos.testsupport.TestSymbolicLinks.createOrSkip` ; quand c'est un rappel, un autre fil ou le code testé qui le crée, le test appelle d'abord `TestSymbolicLinks.requireSupport(dossier)`. Sous Windows sans privilège il est compté comme sauté, ailleurs l'échec de création fait échouer le test. Le même gate refuse un saut ou un `return;` décidé par la réussite d'une création de lien.
- Sur un poste, un mécanisme absent saute le test avec la raison de la découverte (comportement par défaut).
- Avec `-Dminos.sandbox.tests.required=true`, un mécanisme absent **fait échouer** le test, avec les diagnostics de la découverte. `pr-ci.yml` passe cette propriété sur les deux commandes Maven (Ubuntu et Windows) ; `check-current-docs.py` garde sa présence. C'est le même contrat que `minos.postgresql.tests.required`. Sous PowerShell, citer l'argument (`"-Dminos.sandbox.tests.required=true"`) : un nom pointé non cité est découpé.
- La décision est centralisée dans `SandboxTestSupport` (`requireBackend`, `requireDelegatedCgroupRoot`, `requireStrongCapability`). Ne pas écrire de `assumeTrue` direct pour exprimer la disponibilité d'un confinement.
- Sauts d'hypothèse conservés, sans rapport avec la disponibilité du confinement : `/dev/shm` absent, `python3` absent, compte détenant `WRITE_DAC` sur `%SystemRoot%`, verrou étranger ouvrable en écriture, et l'exemption volontaire de `WindowsNonElevatedIndexingTest` sur un runner de CI (élevé par conception).
- Compte du processus (`ProcessAccountTest`, `MinosMcpWriteProtectedHomeTest`) : un compte Windows élevé donne ses fichiers neufs à un groupe, et MINOS le refuse quand il ne peut pas créer de fichier témoin. Selon le propriétaire d'un fichier neuf, une hypothèse saute soit le cas du compte affirmé, soit celui du refus. La lecture du jeton est comparée à ce que le système en dit dans les deux cas. **Limite** : le runner Windows de la CI étant élevé, la réponse complète de `minos_git_activity` à un compte Windows non élevé, sur un répertoire de données en lecture seule, n'est prouvée que sur un poste. Rejouer ces deux classes dans un processus non élevé après toute modification de `ProcessAccount`.
- Si une image de runner dérive (AppArmor, délégation cgroup) et que la CI devient rouge, c'est le signal voulu : qualifier la nouvelle image ; ne retirer l'argument de l'étape concernée que par décision explicite, avec un commentaire daté.

### Replays d’intégration

Exemples :

```text
StableCliIntegrationTest
MinosMcpServerIntegrationTest
LocalMinosApiIntegrationTest
LocalMinosMultiRepositoryApiIntegrationTest
NexusExportIntegrationTest
```

Ils prouvent qu’une chaîne complète de composants fonctionne ensemble.

## UML du cycle de changement

```mermaid
stateDiagram-v2
    [*] --> Change
    Change --> UnitTests
    UnitTests --> IntegrationTests: unitaires verts
    UnitTests --> Change: échec
    IntegrationTests --> CleanVerify: replays verts
    IntegrationTests --> Change: échec
    CleanVerify --> ValidatedSHA: BUILD SUCCESS
    CleanVerify --> Change: échec
    ValidatedSHA --> Invalidated: nouveau commit sur la branche
    Invalidated --> CleanVerify: rejouer la porte
```

## Exact-head validation

À documenter dans une PR :

```text
HEAD exact
version Java
nombre de sources main/test
nombre de tests
failures/errors/skipped
BUILD SUCCESS/FAILURE
replay significatif
```

Un commit ajouté après le `BUILD SUCCESS` invalide cette preuve et impose une nouvelle validation.

## Ajouter une fonctionnalité

Ordre recommandé :

1. identifier le package propriétaire de la responsabilité ;
2. écrire/adapter le modèle et ses invariants ;
3. ajouter le service interne ;
4. ajouter les tests unitaires ;
5. ajouter une fixture/replay si le comportement dépend d’un provider ou d’un vrai projet ;
6. exposer ensuite en CLI/API/MCP si nécessaire ;
7. documenter les limitations ;
8. lancer `clean verify`.

## Ajouter un DTO public

Vérifier :

- uniquement des types JDK ou DTOs du contrat public ;
- collections copiées en immuable ;
- bornes validées dans le constructeur lorsque nécessaire ;
- aucune dépendance `adapter.*`, `store.*`, `domain.*`, `org.eclipse.jgit` ou protocole dans la signature publique ;
- test de contrat mis à jour.

## Ajouter une relation dérivée

Une relation non factuelle doit :

```text
nature != FACTUAL
confidence != null
0 <= confidence <= 1
evidence non vide
```

Le test doit vérifier à la fois le résultat et l’explication.

## Ajouter un provider externe

Ne pas importer la bibliothèque du provider dans le domaine. Placer l’intégration dans un adapter et normaliser immédiatement vers les modèles MINOS.

Ajouter au minimum :

- tests de mapping ;
- données invalides ;
- cas unresolved/external ;
- fixture réelle si possible ;
- limites et version du provider.

## Tests MCP

Ne pas écrire de logs applicatifs sur stdout lors d’un test serveur STDIO. Le protocole utilise ce canal.

Le replay MCP doit au minimum prouver : initialisation, catalogue des tools, appel réel, erreur bornée/schema et fermeture propre.

## Tests M13 NEXUS

Le côté MINOS doit prouver :

- version du contrat ;
- projet/snapshot ;
- résolution sûre des chemins ;
- symboles/relations réels ;
- limitations explicites ;
- JSON stdout déterministe.

Le replay inter-dépôt complet appartient à la qualification conjointe MINOS/NEXUS et doit conserver les versions Java propres aux deux moteurs.

## Git et PR

Avant commit :

```powershell
git status
git diff
git diff --check
```

Ne pas mélanger une refactorisation sans rapport avec un jalon fonctionnel. Préférer des commits atomiques dont le message explique la décision.

## Audit de code à la demande

SpotBugs (analyse statique) et PIT (tests de mutation) sont disponibles dans les profils Maven `audit-spotbugs` et `audit-mutation`. Ils ne font pas partie de `clean verify` ni de la CI de PR. Voir [Audit de code : SpotBugs et PIT](quality/code-audit.md).

## Documentation

Toute évolution de surface utilisateur doit mettre à jour :

- `docs/user/` ;
- les guides développeur impactés ;
- le document de jalon/ADR lorsqu’une décision d’architecture évolue.

Les diagrammes Mermaid doivent rester suffisamment abstraits pour survivre aux refactorings mineurs, tout en utilisant les vrais noms des composants structurants.
