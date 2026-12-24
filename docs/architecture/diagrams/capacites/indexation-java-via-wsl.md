# Capacité `indexation-java-via-wsl` — dossier durable

Spec de référence : [openspec/specs/indexation-java-via-wsl/spec.md](../../../../openspec/specs/indexation-java-via-wsl/spec.md)
· Conception : [design du changement archivé](../../../../openspec/changes/archive/2026-11-08-indexer-java-depuis-windows-par-wsl2/design.md)
· Fonctionnement pour les contributeurs : [java-indexing-via-wsl.md](../../../developer/java-indexing-via-wsl.md)
· Mise en place : [installation, §2 ter](../../../user/production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2) ·
Relevé au commit `85754ed8` (2026-11-08) ; références `fichier:ligne` relues au commit `b635b9bd` ; vues complétées et
relues au commit `1a8223318` (2026-12-23).

## Objet et périmètre

[Exigence] Sous Windows, `minos index <projet> --via-wsl` fait tourner scip-java dans une distribution
WSL2, sous le bac à sable Linux (bubblewrap et cgroup v2, réseau `DENY`), puis importe un artefact vérifié par la
promotion atomique existante. Décision : [SEC-0074](../../adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md),
points 3 et 5 à 13. Hors périmètre : le peuplement du dépôt Maven (fait par l'utilisateur, SEC-0076), le stockage et le
MCP dans WSL, tout autre provider que scip-java.

**État au HEAD : qualifiée** sur un poste réel (section « Qualification »). La voie est implémentée de bout en
bout : option du CLI, runtimes routés fournis par `minos-bootstrap` sous Windows, sonde des prérequis dont les
contrôles du jar faits dans la distribution, worker Linux dans un scope systemd délégué, manifeste v3,
vérification de provenance, recopie sous le run et import par la promotion atomique. Elle n'est offerte que
depuis une installation empaquetée (le jar exécuté par la distribution). Le diagnostic natif de scip-java sous
Windows renvoie vers `minos index <project> --via-wsl`. L'arrêt du scope sur délai ou interruption n'est observé
que sur une distribution simulée.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V1 |
| Séquence nominale et refus | V2 |
| Activité ou décision | V4 (diagnostic d'un échec du worker) ; les refus de l'indexation sont en V2 et V3 |
| Domaine | V6 |
| États | V3 |
| Persistance | Non applicable : la voie n'ajoute aucun stockage ; l'échange est supprimé à la fin du run et l'import passe par le stockage existant |
| Packages | Non applicable : la voie tient dans le package `com.minos.runtime.local.wsl` ; ses liens avec les autres modules sont en V1 |
| Cas d'utilisation | Non applicable : un seul acteur et une seule option de la commande `index`, montrés en V2 |
| Déploiement | V5 |
| Contexte externe | Non applicable : aucun service tiers ; la distribution est sur le même poste (V5) et le provider n'a pas de réseau |

### Quels composants participent à la voie, et dans quel module ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « L'indexation via WSL
n'est offerte que sous Windows », « Les prérequis de WSL sont vérifiés avant tout lancement d'indexation »,
« doctor rapporte la voie WSL sous Windows », « wsl.exe reçoit un environnement en liste d'autorisation », « Le
provider tourne dans la distribution sous le bac à sable Linux, réseau coupé », « L'artefact reçu de WSL est
vérifié avant tout import »

```mermaid
flowchart LR
  subgraph WIN["Installation Windows"]
    direction TB
    subgraph CLI["minos-cli"]
      IDX["IndexCommand : --via-wsl, --wsl-distro"]
      OPS["LocalAutonomousIndexOperations.executeViaWsl"]
      DOC["DoctorCommand : section wslJava"]
    end
    subgraph APP["minos-application"]
      FACADE["MinosApplication.projectIndexingViaWsl"]
      UC["ProjectIndexingUseCase"]
      PORT["port WslIndexingRoute.runtimes"]
      DIAG["HostDiagnosticsService.wslJava"]
    end
    subgraph BOOT["minos-bootstrap"]
      ROUTE["LocalWslIndexingRoute (Windows, installation empaquetée)"]
      LDIAG["LocalWslPrerequisiteDiagnostics"]
    end
    subgraph RTL["minos-runtime-local : com.minos.runtime.local.wsl"]
      RR["WslRoutedRuntimes : scip-java routé, autres natifs"]
      PROBE["WslPrerequisiteProbe"]
      JPROBE["WslCommandJarProbe + WslJarProbeProtocol"]
      RUN["ProcessWslCommandRunner + WslCommandEnvironment"]
      EXEC["WslIndexerExecutor"]
      PROV["WslArtifactProvenance"]
      WORKER["WslIndexWorker"]
    end
    STORE["DistributedArtifactBundleStore (décodeur v3)"]
    IMPORT["port d'import, staging, promotion (existants)"]
  end
  subgraph WSL["Distribution WSL2 : même jar"]
    direction TB
    SCOPE["systemd-run --user --scope -p Delegate=yes"]
    LAUNCH["WslWorkerLaunch : internal wsl-worker"]
    LW["WslLinuxWorker"]
    CHECKS["LocalWslJarChecks : mode --probe"]
    SANDBOX["bubblewrap + LinuxCgroupJob, réseau DENY"]
    SCIP["scip-java, Maven hors ligne, dépôt désigné"]
  end
  IDX --> OPS --> FACADE
  FACADE --> PORT
  FACADE --> UC
  OPS --> UC
  ROUTE -. "implémente" .-> PORT
  ROUTE --> RR
  RR --> PROBE --> RUN
  PROBE --> JPROBE --> RUN
  RR --> EXEC
  EXEC --> WORKER --> RUN
  EXEC --> STORE
  EXEC --> PROV
  UC --> IMPORT
  DOC --> DIAG
  LDIAG -. "implémente" .-> DIAG
  LDIAG --> PROBE
  RUN -. "wsl.exe du répertoire système" .-> SCOPE
  SCOPE --> LAUNCH --> LW --> SANDBOX --> SCIP
  RUN -. "wsl.exe --exec java, sans scope" .-> CHECKS
  LW -. "bundle v3 par /mnt" .-> STORE
```

La voie n'est pas une seconde orchestration : `MinosApplication.projectIndexingViaWsl(distribution)` construit
l'unique cas d'usage avec les runtimes que fournit le port `WslIndexingRoute`
(`minos-application/src/main/java/com/minos/application/MinosApplication.java#projectIndexingViaWsl`). Le port est
vide par défaut et `minos-bootstrap` le fournit sous Windows
(`minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java#wslIndexingRoute`) par
`LocalWslIndexingRoute`, offert seulement quand le code s'exécute depuis le jar de l'installation
(`minos-bootstrap/src/main/java/com/minos/bootstrap/LocalWslIndexingRoute.java#installationJar`). La route rend un
`WslRoutedRuntimes` (`minos-bootstrap/src/main/java/com/minos/bootstrap/LocalWslIndexingRoute.java#runtimes`) : scip-java y est `READY` ou `BLOCKED` selon la sonde,
tout autre provider reste natif, et le `BLOCKED` natif de scip-java n'est jamais levé
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslRoutedRuntimes.java#inspect`).

Côté Linux, le même jar reçoit la commande interne `internal wsl-worker`, absente de l'aide
(`minos-cli/src/main/java/com/minos/cli/WslWorkerLaunch.java`), que `minos-bootstrap` relie à `WslLinuxWorker`
sous Linux seulement (`minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java#wslIndexingWorker`). Le worker refuse avant tout lancement un autre
provider, un backend qui ne prend pas en charge le provider local géré ou n'applique pas `DENY`, et un scip-java
non prêt dans la distribution (`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslLinuxWorker.java#refusal`).
En mode `internal wsl-worker --probe`, le même jar applique les contrôles de scip-java de la distribution (Maven du
`PATH`, JDK du projet, dépôt désigné) sur les réglages MINOS du worker, sans lancer Maven, et écrit une ligne
`minos-wsl-probe-v1` par contrôle (`minos-bootstrap/src/main/java/com/minos/bootstrap/LocalWslJarChecks.java`).

### Comment `minos index --via-wsl` se déroule-t-il ?

Type : sequenceDiagram (UML séquence) · Portée : existant vérifié · Exigences : « L'indexation via WSL n'est offerte
que sous Windows », « Les prérequis de WSL sont vérifiés avant tout lancement d'indexation », « L'artefact reçu de
WSL est vérifié avant tout import », « Un artefact conforme est importé par la promotion atomique », « Un run via
WSL interrompu ne laisse rien tourner »

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant C as IndexCommand
  participant O as LocalAutonomousIndexOperations
  participant M as MinosApplication
  participant UC as ProjectIndexingUseCase
  participant RR as WslRoutedRuntimes
  participant P as WslPrerequisiteProbe
  participant E as WslIndexerExecutor
  participant W as WslIndexWorker
  participant D as Distribution WSL2
  U->>C: minos index projet --via-wsl [--wsl-distro nom]
  alt hors Windows, avec --scip ou --dry-run, nom de distribution invalide
    C-->>U: erreur d'usage qui nomme l'option, aucun run
  end
  C->>O: executeViaWsl(projet, distribution)
  O->>M: projectIndexingViaWsl(distribution)
  alt installation sans voie (non empaquetée, hors Windows)
    M-->>O: vide
    O-->>C: refus
    C-->>U: --via-wsl is not available on this installation
  else voie offerte
    M-->>O: ProjectIndexingUseCase routé
  end
  O->>UC: executeSummary(projet)
  UC->>RR: inspect(scip-java)
  RR->>P: probe(distribution), une fois par run
  P->>D: wsl.exe -l -v, puis script constant
  P->>D: wsl.exe --exec java internal wsl-worker --probe
  D-->>P: une ligne minos-wsl-probe-v1 par contrôle du jar
  alt contrôle MISSING, ou contrôle de l'hôte UNKNOWN
    RR-->>UC: BLOCKED avec l'action du contrôle
    UC-->>U: refus, aucun provider lancé
  end
  UC->>RR: executor(scip-java)
  RR-->>UC: WslIndexerExecutor de la distribution résolue
  UC->>E: execute(requête préparée)
  E->>E: empreinte du projet fournie par le run, sinon une capture par run
  E->>W: WorkerRequest locale, empreinte du projet, DENY
  W->>D: wsl.exe --exec systemd-run --user --scope Delegate=yes java internal wsl-worker
  D->>D: refus ou scip-java sous bubblewrap et cgroup v2, réseau DENY
  alt délai dépassé ou interruption
    W->>D: systemctl --user stop minos-wsl-<run>.scope
    W-->>E: échec, échange supprimé
  else ligne d'état REFUSED ou FAILED
    W-->>E: échec sans chemin absolu
  else ligne d'état OK et bundle v3
    W-->>E: bundle repris sous MINOS_HOME
    E->>E: magasin vérifié (paquet lu une fois, empreintes calculées à l'extraction), manifeste identique, provenance v3
    alt non conforme
      E-->>UC: rejet, bail libéré, bundle supprimé
    else conforme
      E->>E: copie hachée en flux sous runs/<runId>/, bail libéré, bundle supprimé
      E-->>UC: artefact
      UC->>UC: staging puis promotion atomique
    end
  end
  UC-->>U: résumé du run, instantané précédent actif sauf succès
```

Les refus d'usage vivent dans `IndexCommand.validateWslRoute`
(`minos-cli/src/main/java/com/minos/cli/command/IndexCommand.java#validateWslRoute`) et le refus d'une installation sans
voie dans `LocalAutonomousIndexOperations.executeViaWsl`
(`minos-cli/src/main/java/com/minos/cli/operations/LocalAutonomousIndexOperations.java#executeViaWsl`). La sonde bloque
sur tout contrôle `MISSING`, et sur un contrôle de l'hôte `UNKNOWN`. Un contrôle du jar `UNKNOWN` (jar qui n'a pas
pu répondre) ne bloque pas
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslProbeReport.java#runRefusal`) : le worker applique
les mêmes contrôles dans la distribution avant de lancer le provider. Le lancement, le délai et l'arrêt du scope sont dans `WslIndexWorker`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslIndexWorker.java#execute`) ; la vérification, la
recopie et la libération du bail dans `WslIndexerExecutor`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslIndexerExecutor.java#execute`).

### Par quels états passe un run via WSL ?

Type : stateDiagram-v2 (UML états) · Portée : existant vérifié · Exigences : « Les prérequis de WSL sont vérifiés
avant tout lancement d'indexation », « L'artefact reçu de WSL est vérifié avant tout import », « Un artefact
conforme est importé par la promotion atomique », « Un run via WSL interrompu ne laisse rien tourner »

```mermaid
stateDiagram-v2
  [*] --> Sonde : options valides, voie offerte
  [*] --> REFUSED : usage invalide ou voie absente
  Sonde --> REFUSED : contrôle MISSING, ou contrôle de l'hôte UNKNOWN
  Sonde --> Lancé : scip-java READY par la voie
  Lancé --> REFUSED : refus du worker (cgroup, DENY, dépôt, JDK, version)
  Lancé --> INTERRUPTED : délai ou interruption, scope arrêté
  Lancé --> FAILED : échec du provider ou ligne d'état absente
  Lancé --> Vérification : ligne OK et bundle v3
  Vérification --> FAILED : bundle ou provenance non conforme, bundle supprimé
  Vérification --> Import : artefact recopié sous le run
  Import --> FAILED : import refusé, instantané précédent actif
  Import --> SUCCEEDED : promotion atomique
  REFUSED --> [*]
  INTERRUPTED --> [*]
  FAILED --> [*]
  SUCCEEDED --> [*]
```

Seul `SUCCEEDED` change l'instantané actif. `REFUSED` regroupe les refus d'usage, de l'hôte et du worker : aucun
provider n'est lancé. `INTERRUPTED` arrête le scope par `systemctl --user stop`, qui termine tous les processus du
run, et supprime l'échange privé côté Windows (`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslIndexWorker.java#stopScope`). Le worker Linux supprime le
répertoire de run de la distribution dans tous les cas (`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslLinuxWorker.java#run`) : la distribution ne garde
ni promotion ni rétention.

### Par où passe le diagnostic d'un échec du worker WSL ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié par tests unitaires des deux côtés (aucune vraie
distribution) · Exigences : « Un échec interne du worker WSL transmet un diagnostic structuré
et vérifié » (décision [SEC-0084](../../adr/SEC-0084-journal-de-diagnostic-prive-et-opt-in-des-echecs-internes.md))

```mermaid
flowchart LR
    W["WslLinuxWorker (distribution)"] -->|"stdout : DIAGNOSTIC puis FAILED"| X["wsl.exe"]
    X --> I["WslIndexWorker (Windows)"]
    I --> G{"ligne conforme à la grammaire de WorkerDiagnostic ?"}
    G -- oui --> L["ligne stderr + journal privé de l'installation"]
    G -- non --> D["ligne ignorée"]
    I --> S["échec public : distribution + référence"]
```

Le stderr du worker reste jeté ; le diagnostic voyage par le canal déjà lu, après validation stricte. Aucun journal n'est
écrit dans la distribution. La preuve sur une vraie distribution reste manuelle.

### Quels processus tournent, et de quel côté de la frontière WSL2 ?

Type : flowchart (déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Le provider tourne dans la
distribution sous le bac à sable Linux, réseau coupé », « wsl.exe reçoit un environnement en liste d'autorisation »,
« MINOS ne peuple pas le dépôt Maven désigné », « Un run via WSL interrompu ne laisse rien tourner »

```mermaid
flowchart TB
  subgraph WIN["Poste Windows"]
    JVM["JVM MINOS : minos index --via-wsl"]
    WSLEXE["wsl.exe du répertoire système, environnement filtré"]
    JAR[("Jar de l'installation")]
    EX[("MINOS_HOME/wsl-exchange : request.properties, bundle.zip")]
    PROJ[("Projet sur un lecteur local")]
  end
  subgraph WSL["Distribution WSL2, même poste"]
    subgraph SCOPE["Scope systemd minos-wsl-‹run› (Delegate=yes)"]
      WORKER["JVM : internal wsl-worker"]
      subgraph SB["bubblewrap et cgroup v2, réseau DENY"]
        SCIP["scip-java et Maven hors ligne"]
      end
    end
    LHOME[("MINOS_HOME de la distribution : outils, runs/‹run›")]
    REPO[("Dépôt Maven désigné, lecture seule")]
  end
  JVM -->|"écrit la demande, relit le bundle"| EX
  JVM -->|"lance"| WSLEXE -->|"systemd-run --user --scope"| WORKER
  JAR -->|"par /mnt"| WORKER
  EX -->|"par /mnt"| WORKER
  PROJ -->|"par /mnt"| WORKER
  WORKER -->|"lance"| SCIP
  WORKER --> LHOME
  SCIP --> REPO
```

Les deux côtés exécutent le même jar. Le projet, le jar et l'échange sont vus sous `/mnt/<lecteur>` : seul un chemin de
lecteur local est accepté (`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslPaths.java#toDistribution`).
Le scope regroupe tous les processus du run : l'arrêter les termine tous. Le bac à sable intérieur est celui du dossier
[confinement-code-non-fiable](confinement-code-non-fiable.md).

### Quelles données traversent la frontière, et sur quoi porte la vérification ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Les prérequis de WSL sont vérifiés avant
tout lancement d'indexation », « L'artefact reçu de WSL est vérifié avant tout import », « La voie WSL réutilise
l'empreinte du projet connue de l'indexation », « Les sorties de la voie WSL ne contiennent aucun chemin absolu »

```mermaid
classDiagram
  class WslProbeReport {
    +distribution() Optional~String~
    +checks() List~WslCheck~
    +ready() boolean
    +runRefusal() Optional~String~
  }
  class WslCheck {
    <<record>>
    +String id
    +String action
  }
  class WslCheckState {
    <<enumeration>>
    OK
    MISSING
    UNKNOWN
  }
  class Readiness {
    <<record>>
    +Optional~String~ distribution
    +Optional~String~ refusal
  }
  class WslWorkerRequest {
    <<record>>
    +UUID runId
    +UUID projectId
    +String projectRoot
    +String providerVersion
    +String projectFingerprint
    +String workerId
  }
  class DistributedArtifactManifest {
    <<record>>
    +String format
    +WorkerNetworkPolicy networkPolicy
    +boolean networkDenyEnforced
    +long artifactSize
    +String artifactSha256
  }
  class LocalProject {
    <<record>>
    +String fingerprint
  }
  class WslArtifactProvenance {
    ~verify(request, worker, providerId, providerVersion, manifest)
  }
  WslProbeReport "1" *-- "8" WslCheck : contrôles
  WslCheck --> WslCheckState : state
  Readiness ..> WslProbeReport : calculée par of
  DistributedArtifactManifest "1" *-- "1" LocalProject : source du format v3
  WslWorkerRequest ..> DistributedArtifactManifest : le worker y répond
  WslArtifactProvenance ..> DistributedArtifactManifest : compare à la demande
```

`WslArtifactProvenance` compare chaque champ de provenance du manifeste à la demande : run, projet, racine relative,
empreinte, langage, provider, version, worker, isolation et réseau `DENY` appliqué
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslArtifactProvenance.java#verify`). Un seul écart rejette
le bundle. Un contrôle `OK` ne porte aucune action ; les autres en portent toujours une, sans chemin
(`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslCheck.java`). `Readiness` est soit une distribution,
soit un refus, jamais les deux.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| L'indexation via WSL n'est offerte que sous Windows | 2/2 | V2 | `minos-cli/src/test/java/com/minos/cli/command/IndexCommandViaWslTest.java#offWindowsTheOptionIsAUsageErrorThatNamesItBeforeReachingTheBackend`, `IndexCommandViaWslTest.java#theRouteIsNotCombinableWithAScipImportAndTheMessageNamesBothOptions`, `IndexCommandViaWslTest.java#theRouteIsNotCombinableWithADryRun`, `minos-cli/src/test/java/com/minos/cli/IndexViaWslSideEffectsTest.java#anInstallationWithoutTheRouteRefusesWithoutTouchingTheHome` | couverte |
| Les prérequis de WSL sont vérifiés avant tout lancement d'indexation | 3/3 au niveau de la sonde et de la route ; « aucun run créé » vérifié par `doctor` et le refus de la route sur l'hôte réel (qualification) | V1, V2, V3, V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslPrerequisiteProbeTest.java#wsl1DistributionNamesVersion2AndLaunchesNothingInside`, `WslPrerequisiteProbeTest.java#bubblewrapAbsentIsMissingWithoutPath`, `WslPrerequisiteProbeTest.java#noWslExecutableNamesWsl2AndRunsNothing`, `WslPrerequisiteProbeTest.java#noDistributionInstalledNamesWsl2`, `minos-bootstrap/src/test/java/com/minos/bootstrap/LocalWslIndexingRouteTest.java#aDistributionWithoutBubblewrapBlocksScipJavaWithoutAnyPath`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslRoutedRuntimesTest.java#aRefusedRouteBlocksScipJavaWithItsActionAndBuildsNoExecutor`, `LocalWslIndexingRouteTest.java#aJarCheckMissingInTheDistributionBlocksScipJavaBeforeAnyRun`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslCommandJarProbeTest.java#theJarRunsItsProbeModeInTheDistributionWithoutShellOrScope`, `minos-bootstrap/src/test/java/com/minos/bootstrap/LocalWslJarChecksTest.java#eachScipJavaPrerequisiteBecomesItsOwnCheck`, qualification (contrôles `project-jdk` et `maven-repository` `MISSING` avant la mise en place) | couverte |
| doctor rapporte la voie WSL sous Windows | 2/2 ; « section complète » prouvée sur l'hôte réel (huit contrôles `OK`) | V1 | `minos-cli/src/test/java/com/minos/cli/command/DoctorCommandWslJavaTest.java#aDistributionWithEveryPrerequisiteListsEachCheckOk`, `DoctorCommandWslJavaTest.java#theRealHostHasNoWslJavaSectionUnderLinux`, `DoctorCommandWslJavaTest.java#theRealHostReportsEveryWslPrerequisiteUnderWindows`, `minos-bootstrap/src/test/java/com/minos/bootstrap/LocalWslPrerequisiteDiagnosticsTest.java#anUnexpectedProbeFailureReportsEveryCheckUnknownInsteadOfFailingDoctor`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslJarProbeProtocolTest.java#anActionThatNamesAPathIsReplacedByTheFixedActionOfItsCheck`, qualification (`doctor --format json`) | couverte |
| Le provider tourne dans la distribution sous le bac à sable Linux, réseau coupé | 2/2 ; exécution réelle dans un scope délégué, build Maven hors ligne | V1, V3, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslLinuxWorkerTest.java#withoutADelegatedCgroupTheProviderIsNotLaunched`, `WslLinuxWorkerTest.java#theProviderRunsUnderTheManagedSandboxWithDenyAndTheBundleIsV3`, `minos-engine/src/test/java/com/minos/remote/DistributedArtifactManifestTest.java#v3RejectsARemoteRevisionAMalformedFingerprintAndAnUnenforcedDeny`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobContainmentTest.java#theProviderReadsItsOwnJobLimitsReadOnlyAndCannotRelaxThem`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactoryProjectJdkTest.java#theDesignatedJdkIsTheJavaHomeAndTheFirstPathEntryOfTheLinuxPlan`, qualification | couverte |
| wsl.exe reçoit un environnement en liste d'autorisation | 1/1 | V1, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslCommandEnvironmentTest.java#secretsAndInheritedWslenvNeverReachTheCommand`, `WslCommandEnvironmentTest.java#onlyTheRouteAllowlistIsKeptAndPathIsTheSystemDirectory`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslProcessCommandRunnerTest.java#returnsExitCodeAndStdoutWithTheRouteEnvironment` | couverte |
| MINOS ne peuple pas le dépôt Maven désigné | 1/1 | V3, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslLinuxWorkerTest.java#withoutADesignatedRepositoryTheWorkerRefusesByTheSettingAndRunsNoMaven`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ScipJavaProcessPlanFactoryToolchainTest.java#onLinuxWithoutADesignatedMavenRepositoryThePlanIsRefusedBeforeTheProjectIsStaged` | couverte |
| L'artefact reçu de WSL est vérifié avant tout import | 2/2 | V2, V3, V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslArtifactProvenanceTest.java#everyProvenanceFieldThatDiffersFromTheRequestRejectsTheBundle`, `WslArtifactProvenanceTest.java#aBundleWhoseArtifactDoesNotMatchItsManifestChecksumIsRejectedAndDeleted`, `WslArtifactProvenanceTest.java#remoteManifestsV1AndV2AreRefusedByTheWslRoute`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedIndexerExecutorProvenanceTest.java#aLocalV3ManifestOfTheWslRouteIsRejectedByTheRemoteExecutor` | couverte |
| Un artefact conforme est importé par la promotion atomique | 2/2 ; indexation réussie suivie de `index-status` `READY` et de `find-usages` sur l'hôte réel | V2, V3 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerTest.java#aConformingArtifactIsImportedByStagingAndPromotionAndNothingStaysInTheExchange`, `WslIndexWorkerTest.java#anImportThatFailsLeavesThePreviousSnapshotActive`, qualification | couverte |
| Un run via WSL interrompu ne laisse rien tourner | 1/1 sur une distribution simulée ; arrêt réel du scope non observé dans une vraie distribution | V2, V3, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerTest.java#aWorkerPastItsTimeoutHasItsScopeStoppedAndLeavesNoArtifact`, `WslIndexWorkerTest.java#anInterruptedWorkerHasItsScopeStoppedAndKeepsTheInterruption` | partielle |
| Les sorties de la voie WSL ne contiennent aucun chemin absolu | 1/1 | V2, V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerTest.java#aProviderFailureInTheDistributionIsReportedWithoutAnyAbsolutePath`, `WslIndexWorkerTest.java#statusLinesAreReadFromTheLastProtocolLineAndPathsAreWithheld` | couverte |
| La voie WSL réutilise l'empreinte du projet connue de l'indexation | 4/4 | V2, V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexerExecutorTest.java#twoTargetsCarryingTheProjectFingerprintCaptureNothing`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexerExecutorTest.java#twoTargetsWithoutTheProjectFingerprintCaptureItOncePerRun`, `minos-engine/src/test/java/com/minos/orchestration/IndexingExecutionRequestFingerprintTest.java#aMalformedFingerprintIsRefusedWithoutAnAbsolutePath`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexerExecutorTest.java#aManifestNamingAnotherFingerprintIsRefusedAndItsBundleDeleted` | couverte |
| L'artefact de WSL est lu au plus deux fois entre l'acceptation du paquet et son retour | 4/4 | V2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexerExecutorTest.java#theNominalPathReadsTheBundleOnceAndTheCacheEntryOnce`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java#aBundleWhoseArtifactDiffersFromItsManifestLeavesNeitherCacheEntryNorExtraction`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexerExecutorTest.java#aCacheEntryAlteredBeforeTheCopyFailsTheTargetWithoutCopy`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java#anIdenticalCacheEntryIsVerifiedAgainBeforeItIsReturned` | couverte |
| Le paquet produit dans la distribution est vérifié pendant son écriture | 3/3 | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java#roundTripsStrictManifestAndArtifactThenUsesVerifiedCache`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java#anArtifactChangedAfterItsManifestPublishesNoBundleAndLeavesNoTemporaryFile`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStoreTest.java#aBundleIsBuiltByReadingItsSourceArtifactOnce` | couverte |
| Un échec interne du worker WSL transmet un diagnostic structuré et vérifié | 4/4 sur une distribution simulée ; échec réel du worker dans une vraie distribution jamais provoqué (tâche 5.4, manuelle) | V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslLinuxWorkerDiagnosticTest.java#anExceptionOfTheProviderIsPrecededByADiagnosticLineWithTheSameReferenceAsTheStatus`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerDiagnosticTest.java#aConformingDiagnosticIsLoggedJournaledAndItsReferenceReachesThePublicFailure`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerDiagnosticTest.java#aDiagnosticWithAPathSeparatorOrTooLongIsIgnoredAndNothingOfItIsLoggedOrRendered`, `minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/WslIndexWorkerDiagnosticTest.java#theStatusLineIsAlwaysTheStatusNeverTheDiagnostic`, `minos-domain/src/test/java/com/minos/diagnostics/WorkerDiagnosticTest.java#aPayloadOutsideTheGrammarIsIgnored` | partielle |

Les exigences de `installation-des-providers` modifiées par le changement relèvent du dossier
[installation-des-providers](installation-des-providers.md) : Coursier
sous Linux et le diagnostic Windows qui cite la voie y sont tracés.

## Écarts

- **E1 à E5** : voir le design. E1, E2 et E4 portent sur l'aide provisoire et sont sans objet pour le produit ;
  E3 est mesuré (le JDK des paquets Ubuntu sert au build une fois désigné, voir « Qualification ») ; E5 est tranché
  par SEC-0074, point 11.
- **Journal du provider en cas d'échec.** La ligne d'échec renvoie à `runs/<run>/scip-java/provider.stderr.log` du
  `MINOS_HOME` de la distribution, que le worker supprime à la fin du run (`minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslLinuxWorker.java#run`) : la cause
  détaillée ne se lit qu'en rejouant l'indexation dans la distribution. Limite déclarée dans
  `docs/user/production-installation.md` (§2 ter).

## Qualification

Poste réel du 2026-11-08 (critères de SEC-0074, décision 3) : Windows 10 Pro 22H2, Ubuntu 24.04.3 sous WSL2
(noyau 6.18.54.1), systemd 255, bubblewrap 0.9.0, OpenJDK 21.0.12.1 du paquet `openjdk-21-jdk-headless`,
Maven 3.9.16 sous `/usr/local`, scip-java 0.13.2 installé dans la distribution par le jar, 16 cœurs, 24 Gio.

| Critère | Preuve |
|---|---|
| Installation | candidat 1.3.0 installé (`VERSION` : commit `65f59ec6`) ; `minos.cmd doctor` |
| Scope systemd délégué | `systemd-run --user --scope -p Delegate=yes` : contrôleurs `cpu memory pids`, 16 processeurs, `cpu.max` sans plafond |
| JDK et dépôt Maven visibles sans réseau | JDK `/usr/lib/jvm/java-21-openjdk-amd64` et dépôt dédié `~/minos-maven-repo` désignés dans `~/.minos/config/minos.properties` ; build `--offline` réussi sous `DENY` |
| Propriétaire des fichiers sur `/mnt/<lecteur>` | DrvFs `uid=1000,gid=1000` : projet et `MINOS_HOME` Windows vus comme appartenant à l'utilisateur de la distribution |
| Indexation réelle | `minos index <projet> --via-wsl` : `fixtures/java/java-simple` `SUCCEEDED` en 14 s ; projet Maven multi-module d'environ 1 500 fichiers Java `SUCCEEDED` en 190 à 434 s ; code Java de MINOS (15 modules) `SUCCEEDED` en 725 s ; `index-status` `READY` ; `find-usages` résout les usages (origine `scip-java`/SCIP) ; aucun run laissé dans la distribution |

`doctor` : avant la mise en place, `project-jdk` et `maven-repository` `MISSING` avec leur action ; après, huit
contrôles `OK` en 6 s.

La qualification a mis au jour deux défauts, corrigés et couverts par test : le `java` par défaut de la
distribution (`/opt/jdk-24`, non monté) servait au wrapper `javac` de scip-java, et les JVM du build se
dimensionnaient sur l'hôte au point d'atteindre la limite d'espace d'adressage par processus (8 Gio) ; le cgroup du job leur est montré en lecture seule, sans variable dont le bandeau casserait les tests d'un build. Les deux
indexations réelles ci-dessus ont été faites avec le jar complet de la branche corrigée, dans un `MINOS_HOME`
temporaire.

## Suite

Observer l'arrêt du scope sur délai ou interruption dans une vraie distribution ; garder le journal du provider
d'un run en échec lisible depuis Windows.
