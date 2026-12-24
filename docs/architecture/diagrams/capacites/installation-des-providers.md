# Capacité `installation-des-providers` — dossier durable

Spec de référence : [openspec/specs/installation-des-providers/spec.md](../../../../openspec/specs/installation-des-providers/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; V1, V6 et E4 relus au commit
`b11bb9511` (2026-12-24).

## Objet et périmètre

[Exigence] MINOS installe lui-même les outils de provider SCIP (scip-java et son classpath, Coursier, toolchains)
depuis un catalogue qui épingle versions et empreintes SHA-256 (ADR 0065), vérifie chaque artefact avant usage,
ne transmet jamais l'environnement complet ni un secret aux commandes d'installation, publie l'installation par
déplacement atomique, et ne déclare scip-java prêt que si son exécution est qualifiée (bac à sable Windows, Maven
hors ligne sous Linux). Acteurs : l'utilisateur (`minos tools install`, `minos doctor`), la CI. Hors périmètre :
l'exécution d'indexation elle-même (capacité `confinement-code-non-fiable`).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V4 |
| Séquence nominale et refus | V1 (installation), V3 (versions forcées) |
| Activité ou décision | V5 |
| Domaine | Non applicable : pas d'entité métier ; le verrou (`ClasspathLock`) et le catalogue (`EmbeddedToolsCatalog`) sont des données de contrôle, montrées en V1, V3 et V4 |
| États | V2 |
| Persistance | Non applicable : aucun schéma ; l'installation publie des fichiers sous `MINOS_HOME/tools` par déplacement atomique (V1) |
| Packages | Non applicable : la capacité tient dans les packages `runtime.install` et `runtime.plan` de `minos-provider-scip` ; les modules sont dans [module-dependencies.md](../module-dependencies.md) |
| Cas d'utilisation | Couvert par [usecase-acteurs-et-surfaces.md](../application/usecase-acteurs-et-surfaces.md) : l'installation est une commande de la CLI |
| Déploiement | Couvert par [deployment-native.md](../deployment-native.md) : outils gérés sous `MINOS_HOME/tools` sur le poste |
| Contexte externe | V6 |

### Comment un outil est-il installé, vérifié puis publié ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Le classpath de scip-java est
vérifié jar par jar avant tout usage », « L'installation n'exécute pas scip-java pour en lire la version »,
« Une commande d'installation ou de sondage ne reçoit pas l'environnement complet », « L'installation d'un outil
échoue fermée quand le déplacement atomique manque », « L'installation range une copie vérifiée du classpath de
scip-java », « L'installation native de scip-java sous Windows est refusée avant tout travail »

```mermaid
sequenceDiagram
  autonumber
  participant M as "ManagedScipProviderRuntimeManager.installJava"
  participant CAT as "EmbeddedToolsCatalog"
  participant SRC as "PinnedArtifactSource"
  participant L as "ClasspathLock"
  participant I as "ScipJavaClasspathInstallation"
  participant E as "InstallationProcessEnvironment"
  alt Windows natif
    M-->>M: refus nommant --via-wsl, rien acquis ni lancé
  else Linux
    M->>CAT: load (SHA-256 sur 64 caractères, HTTPS, formatVersion 1)
    M->>SRC: acquire coursier
    alt copie embarquée
      SRC->>SRC: copie en .partial, SHA-256 et taille calculés à l'écriture
    else réseau interdit (MINOS_TOOLS_OFFLINE) ou absent de la distribution
      SRC-->>M: refus
    else téléchargement par MINOS
      SRC->>SRC: HTTP 2xx exigé, SHA-256 comparé, .partial supprimé si écart
    end
    M->>L: packaged() (verrou absent : refus)
    M->>I: fetchVerifiedClasspath
    I->>E: apply (liste d'autorisation, motifs de secret retirés)
    I->>I: coursier fetch --classpath, puis verify jar par jar
    alt jar remplacé, en trop ou manquant
      I-->>M: refus, arbre précédent conservé
    else classpath conforme
      I->>I: copie dans .partial, revérification, lanceur, classpath.txt
      I->>I: dest vers .previous puis .partial vers dest (déplacement atomique)
      alt déplacement non atomique ou second déplacement en échec
        I-->>M: échec, ancien arbre restauré, aucune copie de repli
      end
    end
    M->>M: inspectJava (READY exigé)
  end
```

`ManagedScipProviderRuntimeManager.installJava`
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java#installJava`)
refuse sous Windows natif en première instruction, tant que l'exécution sous l'AppContainer n'est pas qualifiée
(`docs/architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md`). Les outils embarqués de la
distribution Windows viennent de l'amorçage, fait à l'inspection et sans réseau. Sous Linux, `installJava` enchaîne
l'acquisition vérifiée de Coursier, la lecture du verrou du classpath, la résolution par `fetch` seule et
la vérification jar par jar, puis la publication atomique (`DurableAtomicFile.moveDirectory`, sans repli par
copie). L'environnement de chaque commande est construit par `InstallationProcessEnvironment`, dont le motif de
refus est unique (`ProviderProcessEnvironment.isDeniedName`) ; l'environnement d'un provider et celui d'un lanceur de
confiance l'appliquent aussi aux variables héritées, même nommées par une liste d'autorisation
(`ProviderProcessEnvironmentInheritedSecretsTest`). L'entrée Coursier du catalogue suit la plateforme
(`windows-x64` ou `linux-x64`). Sous Linux, `CoursierLauncherInstallation` acquiert l'archive `gz` par
`PinnedArtifactSource` (borne `MAX_COURSIER_ARCHIVE_BYTES`, empreinte vérifiée sur l'archive), la décompresse avec
une borne de taille dans un fichier partiel créé privé, ne donne le droit d'exécution qu'au propriétaire, puis
publie `cs` par déplacement atomique sous `MINOS_HOME/tools/coursier/linux-x64-<commit court>/` et inscrit son
origine au registre des outils. Tout échec supprime l'archive et le partiel, et le diagnostic nomme Coursier sans
chemin. Un `cs` du `PATH` reste accepté quand aucun Coursier géré n'est installé.

### Quand scip-java est-il déclaré prêt ?

Type : stateDiagram-v2 (UML, machine à états) · Portée : existant vérifié · Exigences : « scip-java sous Windows
n'est pas déclaré prêt sans exécution qualifiée sous le bac à sable », « Sous Linux, scip-java n'est prêt que s'il
peut construire hors ligne », « Le plan d'indexation de scip-java n'exécute que le classpath revérifié »

```mermaid
stateDiagram-v2
  [*] --> NOT_INSTALLED: coursier, classpath ou runtime Windows absent
  NOT_INSTALLED --> READY: tout est installé, aucun diagnostic
  NOT_INSTALLED --> BLOCKED: tout est installé, un prérequis manque
  BLOCKED --> READY: prérequis réunis (Maven 3.9.x, dépôt désigné, JDK, bac à sable)
  READY --> BLOCKED: prérequis ou bac à sable perdu
  READY --> NOT_INSTALLED: liste du classpath ou lanceur absent
  READY --> UNSUPPORTED_BY_BACKEND: backend Docker, sans bac à sable géré
  [*] --> INVALID: charge utile embarquée refusée
  note right of BLOCKED
    Sous Windows, toujours BLOCKED une fois installé :
    exécution non qualifiée sous l'AppContainer.
    Le diagnostic nomme le réglage, jamais le chemin du dépôt.
  end note
```

États de `ProviderRuntimeStatus.State` (`minos-engine/src/main/java/com/minos/runtime/ProviderRuntimeStatus.java#State`),
recalculés à chaque inspection par
`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java#inspectJavaInstalled`,
puis ajustés selon le bac à sable de l'hôte par `StrongOwnedProcessExecutors`. L'inspection juge le classpath sur la
présence de ses fichiers : un jar altéré ne change pas l'état, c'est le plan d'indexation qui le refuse (V5). Un état
autre que `READY` arrête l'indexation avant tout run.

### Qui applique les versions forcées, et quand le verrou refuse-t-il ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'installation de scip-java
applique les versions forcées du verrou », « Le verrou de scip-java se régénère par le script de construction avec
ses versions forcées », « Une version forcée du classpath de scip-java est nominative et justifiée »

```mermaid
sequenceDiagram
    participant I as "ScipJavaClasspathInstallation"
    participant L as "ClasspathLock"
    participant C as "coursier (épinglé)"
    I->>L: packaged()
    alt "entrée forcée malformée"
        L-->>I: IOException (aucun lancement)
    else "verrou valide"
        L-->>I: jars + forcedVersions
        I->>C: "fetch --classpath --force-version com.google.guava:guava:33.7.2-jre org.scip-code:scip-java:0.13.2"
        C-->>I: classpath (jars du cache)
        I->>L: verify(jars)
        alt "jar absent, en trop ou somme différente"
            L-->>I: IllegalStateException (rien n'est gardé)
        else "conforme"
            L-->>I: ok, copie puis classpath.txt
        end
    end
```

Le forçage est lu dans le verrou qui sert ensuite à la vérification : forçage et contrôle ne divergent pas. Le script
de construction (`scripts/release/build-embedded-tools.py`) suit le même déroulé ; avec `--update-classpath-lock`, il
écrit le verrou au lieu de le comparer, après avoir contrôlé que chaque module forcé est résolu à sa version. Le repli
du lanceur Windows et le lanceur de l'image Docker résolvent sans forçage. La règle est décrite par
`docs/architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md`.

### Quels composants installent un outil et décident de sa disponibilité ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Une commande
d'installation ou de sondage ne reçoit pas l'environnement complet », « Le verrou est tenu par le catalogue et contrôlé
en CI », « Sous Linux, l'installation de scip-java installe Coursier depuis le catalogue »

```mermaid
flowchart LR
  subgraph SURF["Surfaces et contrats (minos-cli)"]
    CMD["ToolsCommand, DoctorCommand"]
  end
  subgraph COMP["Composition et frontières (minos-bootstrap)"]
    ROOT["DefaultMinosApplicationComposer"]
  end
  subgraph CONF["Confinement et exécution (minos-runtime-local)"]
    COMPOSITE["CompositeProviderRuntimeManager"]
    ENV["InstallationProcessEnvironment"]
  end
  subgraph PROV["Providers (minos-provider-scip)"]
    MJ["ManagedScipProviderRuntimeManager : scip-java, scip-typescript"]
    MP["ManagedScipPythonRuntimeManager"]
    MG["ManagedPolyglotScipRuntimeManager : C et C++, C#, Go, Rust"]
    CAT["EmbeddedToolsCatalog"]
    SRC["PinnedArtifactSource"]
    LOCK["ClasspathLock, ScipJavaClasspathInstallation"]
    LEDGER["ToolOriginLedger"]
    QUAL["StrongOwnedProcessExecutors"]
  end
  CMD -->|"port ProviderRuntimeManager"| COMPOSITE
  ROOT -->|"assemble"| COMPOSITE
  COMPOSITE --> MJ & MP & MG
  MJ & MG --> CAT
  MJ & MG --> SRC
  MJ --> LOCK
  MJ --> LEDGER
  MJ & MP & MG --> ENV
  MJ & MP & MG --> QUAL
```

Les surfaces ne connaissent que le port `ProviderRuntimeManager` de `minos-engine` ; le gestionnaire composite
(`minos-runtime-local/src/main/java/com/minos/runtime/local/CompositeProviderRuntimeManager.java`) aiguille vers le
gestionnaire du provider. Les trois gestionnaires construisent l'environnement de leurs commandes par la même liste
d'autorisation, et font qualifier leur état par `StrongOwnedProcessExecutors`
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/StrongOwnedProcessExecutors.java`).

### Quand le plan de scip-java est-il refusé avant toute préparation du projet ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Sans JDK de projet, le plan
scip-java est refusé avant toute préparation », « Une désignation de dépôt qui expose un dossier sensible est refusée
avant préparation », « Une désignation qui n'a pas la forme d'un dépôt Maven est refusée », « Les réglages Maven et le
dépôt de tête sont fixés par MINOS pour chaque run », « Les réglages globaux du Maven de l'hôte sont masqués et seul
Maven 3.9.x est accepté », « scip-java lance Maven hors ligne sur le dépôt désigné », « Le plan d'indexation de
scip-java n'exécute que le classpath revérifié », « scip-java sous Windows n'utilise que le PowerShell du répertoire
système »

```mermaid
flowchart TD
  A["ScipJavaProcessPlanFactory.create"] --> B{"pom.xml présent, mode non incrémental, JDK du projet avec javac ?"}
  B -->|"non"| R["refus : rien de préparé par le plan, provider jamais lancé"]
  B -->|"oui"| S{"Système"}
  S -->|"Windows"| W{"Coursier, script MINOS, PowerShell 5.1 du système et Maven géré présents ?"}
  W -->|"non"| R
  W -->|"oui"| WC{"classpath installé conforme au verrou ?"}
  WC -->|"non"| R
  WC -->|"oui"| WP["plan Windows : script lancé par PowerShell"]
  S -->|"Linux"| M{"Maven 3.9.x sous une racine montée ?"}
  M -->|"non"| R
  M -->|"oui"| D{"dépôt désigné admis, sans recouvrir le projet ni le run ?"}
  D -->|"absent, sensible, lien ou forme inattendue"| R
  D -->|"oui"| C{"classpath installé conforme au verrou, ou lanceur autonome s'il n'y en a aucun ?"}
  C -->|"non"| R
  C -->|"oui"| P["copie de travail, puis plan : java -jar, Maven hors ligne, dépôt en lecture seule, réglages de l'hôte masqués"]
```

Tous les contrôles précèdent la copie de travail du plan
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory.java#portablePlan`).
Sous Linux, `ScipJavaMavenOffline` juge Maven et la désignation, puis écrit les réglages constants et le dépôt de tête du run
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOffline.java#prepare`).
Un classpath installé mais altéré est refusé : le lanceur autonome du `PATH` ne sert que si aucun classpath n'est
installé. Le message de refus donne la commande de réparation, sans chemin.

### De quels services externes l'installation dépend-elle ?

Type : flowchart (contexte, adaptation C4) · Portée : existant vérifié · Exigences : « Sous Linux, l'installation de
scip-java installe Coursier depuis le catalogue », « Le classpath de scip-java est vérifié jar par jar avant tout
usage », « Une commande d'installation ou de sondage ne reçoit pas l'environnement complet »

```mermaid
flowchart LR
  USER(["Utilisateur : minos tools install"])
  DIST[("Charge utile de la distribution MINOS")]
  subgraph SYS["MINOS"]
    PIN["Téléchargement par MINOS, SHA-256 du catalogue"]
    TOOL["Outils d'installation : coursier, npm, dotnet, go"]
  end
  GHR["raw.githubusercontent.com : Coursier"]
  NODE["nodejs.org : Node.js"]
  GH["github.com : scip-clang, rust-analyzer"]
  NUGET["api.nuget.org : paquet scip-dotnet"]
  JARS["Dépôt Maven de Coursier : jars de scip-java"]
  NPMR["Registre npm : scip-typescript, scip-python"]
  GOP["proxy.golang.org : scip-go"]
  USER --> SYS
  DIST -->|"essayée d'abord"| PIN
  PIN --> GHR & NODE & GH & NUGET
  TOOL --> JARS & NPMR & GOP
```

Un artefact du catalogue est pris dans la charge utile de la distribution, sinon téléchargé par MINOS et comparé à son
empreinte (`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/PinnedArtifactSource.java#acquire`) ;
`MINOS_TOOLS_OFFLINE` interdit ce téléchargement. Maven fait exception : MINOS ne le prend que dans la charge utile
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java#ensureMaven`). Les outils d'installation joignent eux-mêmes leur registre, sous
environnement filtré : les jars de scip-java sont ensuite comparés au verrou, npm suit un fichier de verrou (`npm ci`), et
Go passe par un proxy et une base de sommes fixés par MINOS. Les adresses du catalogue sont dans
`minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json`.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Une commande d'installation ou de sondage ne reçoit pas l'environnement complet | tous (sonde de toolchain simulée, E6) | V1, V4, V6 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/InstallationEnvironmentIsolationTest.java#noInstallationOrProbeCommandReceivesAMinosOrCiSecret`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/InstallationProcessEnvironmentTest.java#controlPlaneAndCiSecretsAreNeverInherited` | couverte |
| Un motif de secret l'emporte sur toute liste d'autorisation | tous | V1 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/InstallationProcessEnvironmentTest.java#aSecretPatternWinsOverTheDeclaredValues`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/InstallationProcessEnvironmentTest.java#theDenyPatternMatchesSecretsAndSparesTheCacheDirectory` | couverte |
| Une variable déclarée par un plan d'indexation n'échappe pas au motif de secret | tous | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentDeclaredSecretsTest.java#aDeclaredVariableNamedLikeASecretIsNotForwardedBySanitize`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentDeclaredSecretsTest.java#theInstallationEnvironmentRefusesTheSameDeclaredNames` | couverte |
| Le classpath de scip-java est vérifié jar par jar avant tout usage | verrou absent non testé | V1, V6 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#aReplacedJarFailsAndNamesOnlyTheFile`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#anExtraJarFails`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#aMissingJarFails` | partielle |
| L'installation n'exécute pas scip-java pour en lire la version | tous | V1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#theInstallationFetchesTheClasspathAndNeverLaunchesScipJava`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerTest.java#fetchesPinnedScipJavaWithoutLaunchingIt` | couverte |
| Le verrou est tenu par le catalogue et contrôlé en CI | tous | V4 | `scripts/quality/test_check_tools_manifest.py#test_a_lock_that_does_not_match_the_catalogue_version_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_coursier_fetch_component_without_a_lock_file_is_refused` | couverte |
| Les tests du provider SCIP ne dépendent pas du JAVA_HOME de l'hôte | un test lit le `JAVA_HOME` de l'hôte et se saute sans lui (E1) | — | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java` | partielle |
| Sans JDK de projet, le plan scip-java est refusé avant toute préparation | tous | V2, V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#anUnsetJavaHomeIsRefusedBeforeAnythingIsStaged`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#aJavaHomeWithoutJavacIsRefusedBeforeAnythingIsStaged`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProjectJdkTest.java#theRefusalOfAJavaHomeWithoutJavacNamesTheVariableWithoutItsPath` | couverte |
| Un test du provider propre à Windows est compté comme sauté ailleurs | rapport Linux non lu automatiquement ; classe citée par la spec différente (E2) | — | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onWindowsAKotlinProjectGivesItsLanguageToTheRunner` | partielle |
| Le helper d'identité de chemin Windows n'hérite pas de l'environnement de MINOS | tous (capture réelle sous Windows) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsExecutionPathIdentityHelperEnvironmentTest.java#noSecretOfTheJvmEnvironmentReachesTheHelper`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsExecutionPathIdentityHelperEnvironmentTest.java#theHelperDoesNotInheritTheModulePathNorTheToolchainVariablesOfTheJvm` | couverte |
| scip-java sous Windows n'utilise que le PowerShell du répertoire système | tous (Windows) | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaPowerShellTest.java#lePlanUtiliseLePowerShellDuRepertoireSystemeQuelQueSoitLePath`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onWindowsAPowerShellOnPathIsNeverTheOneThePlanRuns` | couverte |
| scip-java sous Windows n'est pas déclaré prêt sans exécution qualifiée sous le bac à sable | 3/3 ; le diagnostic et le refus de l'exécuteur nomment `--via-wsl`, sans le runtime Docker | V2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onWindowsAnInstalledScipJavaIsBlockedUntilItsSandboxedExecutionIsQualified`, `ManagedScipProviderRuntimeManagerToolchainTest.java#onLinuxScipJavaIsNotBlockedByTheWindowsSandboxQualification`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerRuntimeTest.java#noExecutorIsHandedOutForARuntimeThatIsNotReady` | couverte |
| Sous Linux, l'installation de scip-java installe Coursier depuis le catalogue | 3/3 ; source épinglée simulée en test, téléchargement réel exercé par `minos tools install scip-java` dans une distribution WSL2 (dossier `indexation-java-via-wsl`, qualification) | V1, V4, V6 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerCoursierLinuxTest.java#theLauncherIsInstalledFromThePinnedSourceAsAnOwnerOnlyExecutable`, `ManagedScipProviderRuntimeManagerCoursierLinuxTest.java#aSourceThatServesOtherBytesIsRefusedAndLeavesNoCoursierFile`, `ManagedScipProviderRuntimeManagerCoursierLinuxTest.java#withTheNetworkRefusedTheDiagnosticNamesCoursierAndIsActionable` | couverte |
| L'installation d'un outil échoue fermée quand le déplacement atomique manque | tous | V1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedToolInstallationFilesTest.java#aMoveRefusedAsNotAtomicFailsTheInstallationWithoutCopyingAnything`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedToolInstallationFilesTest.java#aSwapWhoseSecondMoveFailsRestoresThePreviousTree` | couverte |
| scip-java lance Maven hors ligne sur le dépôt désigné | indexation réelle hors ligne non trouvée | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#theRunGetsTheFixedOfflineLineTheRepositoryAsOnlyRootAndTheHostSettingsMasked` | partielle |
| Une désignation de dépôt qui expose un dossier sensible est refusée avant préparation | tous sous Linux (dossiers système énumérés en partie) | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#theHomeDirectoryItsAncestorsMinosHomeAndSystemDirectoriesAreRefused`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#theRealDirectoryOfAHomeReachedThroughALinkIsRefused` | couverte |
| Une désignation qui n'a pas la forme d'un dépôt Maven est refusée | tous sous Linux | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#aDesignationThatIsNotShapedAsAMavenRepositoryIsRefused`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#aDesignationThatOverlapsTheRunOrTheProjectIsRefused` | couverte |
| Les réglages Maven et le dépôt de tête sont fixés par MINOS pour chaque run | tous sous Linux | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#theConstantSettingsDeclareNoServerMirrorProxyProfileLocalRepositoryOrOfflineFlag`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#anExistingHeadRepositoryIsRefused` | couverte |
| Le dépôt désigné n'apparaît dans aucune sortie publique ni journal par son chemin | diagnostic testé ; journaux et sortie de `minos doctor` non (E3) | V2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerOfflineMavenTest.java#aRefusedDesignationIsReportedByItsSettingAndStateWithoutItsPath` | partielle |
| Les réglages globaux du Maven de l'hôte sont masqués et seul Maven 3.9.x est accepté | masquage vérifié dans le plan, pas sous bac à sable réel | V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#maven4AndMaven38AreRefusedNamingTheQualifiedRangeWithoutRunningMaven` | partielle |
| Sous Linux, scip-java n'est prêt que s'il peut construire hors ligne | tous sous Linux | V2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerOfflineMavenTest.java#aMavenOutsideTheQualifiedRangeIsAMachinePrerequisiteAndIsNeverRun`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerOfflineMavenTest.java#withoutADesignatedRepositoryScipJavaIsNotReadyAndTheDiagnosticNamesTheSetting` | couverte |
| L'installation range une copie vérifiée du classpath de scip-java | tous | V1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaClasspathInstallationTest.java#theVerifiedJarsAreCopiedBesideARelativeListingAndTheirLauncher`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaClasspathInstallationTest.java#aJarThatDoesNotMatchTheLockIsNeverKeptAndThePreviousTreeSurvives` | couverte |
| Le plan d'indexation de scip-java n'exécute que le classpath revérifié | tous (Linux et Windows répartis) | V2, V5 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onLinuxAJarThatNoLongerMatchesTheLockIsRefusedBeforeAnythingIsStaged`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onWindowsAMissingClasspathIsRefusedRatherThanResolvedByTheRunner` | couverte |
| Le diagnostic d'un JAVA_HOME sans javac ne contient pas son chemin | tous | V2 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProjectJdkTest.java#theDiagnosticOfAJavaHomeWithoutJavacNamesTheVariableWithoutItsPath`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProjectJdkTest.java#theRefusalOfAJavaHomeWithoutJavacNamesTheVariableWithoutItsPath` | couverte |
| Une version forcée du classpath de scip-java est nominative et justifiée | tous | V3 | `scripts/quality/test_check_tools_manifest.py#test_a_forced_version_without_a_reason_or_an_advisory_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_module_forced_twice_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_forced_jar_absent_from_the_lock_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_scip_java_itself_cannot_be_forced`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#thePackagedLockForcesGuavaForItsAdvisory` | couverte |
| L'installation de scip-java applique les versions forcées du verrou | tous (Coursier simulé en test ; installation et indexation réelles sous bubblewrap dans WSL2 et dans `Verify (ubuntu-24.04)`, run 42868644914) | V3 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#theInstallationForcesTheVersionsOfTheLock`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#aLockWithoutForcedVersionsResolvesWithoutForcing`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ClasspathLockTest.java#aMalformedForcedVersionIsRefusedBeforeAnyResolution` | couverte |
| Le verrou de scip-java se régénère par le script de construction avec ses versions forcées | tous (Coursier simulé en test ; régénération réelle faite sous Windows) | V3 | `scripts/release/test_build_embedded_tools.py#test_the_fetch_command_forces_the_versions_of_the_lock_in_their_order`, `scripts/release/test_build_embedded_tools.py#test_the_regeneration_recomputes_every_jar_and_keeps_the_forced_versions`, `scripts/release/test_build_embedded_tools.py#test_a_forced_module_resolved_at_another_version_leaves_the_lock_untouched` | couverte |
| Une variable héritée à motif de secret n'atteint ni un provider ni un lanceur | tous | V1 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentInheritedSecretsTest.java#aSecretNamedVariableAdmittedByAnAllowlistIsNotForwardedToAProvider`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentInheritedSecretsTest.java#aSecretNamedVariableAdmittedByAnAllowlistIsNotForwardedToATrustedLauncher`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentInheritedSecretsTest.java#noInheritedAllowlistNamesASecret`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProviderProcessEnvironmentInheritedSecretsTest.java#anOrdinaryInheritedVariableIsStillForwarded` | couverte |
| L'installation native de scip-java sous Windows est refusée avant tout travail | 3/3, répartis entre Windows et Linux | V1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onWindowsInstallingScipJavaIsRefusedBeforeAnythingIsAcquired`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onWindowsInstallingACompleteScipJavaIsRefusedAndChangesNothing`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManagerToolchainTest.java#onLinuxAClasspathThatDoesNotMatchTheLockIsNeverKept` | couverte |

Beaucoup de tests de cette capacité ne tournent que sous un système (`@EnabledOnOs`) : chaque garantie n'est prouvée
que par le job `Verify` du système concerné.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | L'exigence veut qu'un test qui dépend du `JAVA_HOME` de l'hôte échoue sur tout système ; un test lit ce `JAVA_HOME` et se saute en silence quand il manque | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactoryTargetRootTest.java#theLinuxPlanGivesScipJavaATargetRootInTheRunOutsideTheWorkspace` | [Proposition] Fournir au test un JDK de projet qu'il pose lui-même, sans `assumeTrue` |
| E2 | La spec situe le test Windows de propagation Kotlin dans la classe du gestionnaire de runtime ; il vit dans la classe de la fabrique du plan | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onWindowsAKotlinProjectGivesItsLanguageToTheRunner` | [Proposition] Corriger la référence du scénario |
| E3 | L'exigence couvre les journaux WARNING ; aucun journal n'existe dans les classes concernées, donc rien à observer ni à tester | `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOffline.java` | [Question] Retirer la mention des journaux ou en prévoir ? |
| E4 | « Verrou absent… sans lancer Coursier » : sous Linux, seul système où l'installation s'exécute, Coursier est acquis avant la lecture du verrou et lancé après ; aucun test ne le prouve | `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java#installJava` | [Proposition] Test du verrou absent |
| E5 | Les dossiers système refusés ne sont testés que pour `/` et `/etc` | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaMavenOfflineTest.java#theHomeDirectoryItsAncestorsMinosHomeAndSystemDirectoriesAreRefused` | [Proposition] Énumérer les autres dossiers système dans le test |
| E6 | Le scénario « Sonde de toolchain » nomme `dotnet --version` et `go version` ; le test passe un programme Java par la même méthode | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/InstallationEnvironmentIsolationTest.java` | Aucun : le chemin de code est le même ; à préciser dans le scénario |

## Questions ouvertes

Aucune.
