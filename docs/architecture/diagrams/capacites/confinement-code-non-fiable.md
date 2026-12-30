# Capacité `confinement-code-non-fiable` — dossier durable

Spec de référence : [openspec/specs/confinement-code-non-fiable/spec.md](../../../../openspec/specs/confinement-code-non-fiable/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] Le code d'un provider n'est exécuté que sous une frontière de système d'exploitation qualifiée
(bubblewrap et cgroup v2 sous Linux, AppContainer et Job Object sous Windows) ; un confinement indisponible fait
refuser l'exécution, jamais un mode dégradé. Les droits accordés à un conteneur sont retirés même après un arrêt
brutal, les résidus de travail ont une durée de vie bornée, et le bac à sable Linux ne monte que des racines de
lecture déclarées et revérifiées. Acteurs : l'utilisateur qui indexe, la CI qui qualifie le confinement sur les
deux systèmes. Hors périmètre : l'installation des outils (capacité `installation-des-providers`).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3 |
| Séquence nominale et refus | V2 (reprise des droits), V4 (exécution d'un provider) |
| Activité ou décision | V1 |
| Domaine | Non applicable : la capacité ne porte aucune entité métier ; ses types de qualification (`WorkerSandboxQualification`, `WorkerResourceContainment`) sont situés en V3 |
| États | V7 (AppContainer), V8 (cgroup) |
| Persistance | Non applicable : aucun schéma de données ; les seuls fichiers durables sont le journal et le verrou de reprise, montrés en V2 et V7 |
| Packages | Non applicable : la capacité tient dans `com.minos.runtime.local` et ses packages `sandbox`, `process` et `workspace` ; les modules sont dans [module-dependencies.md](../module-dependencies.md) |
| Cas d'utilisation | Non applicable : aucun acteur ne déclenche le confinement ; il s'applique à toute indexation d'un provider géré |
| Déploiement | V5 (Linux), V6 (Windows) |
| Contexte externe | Non applicable : le provider confiné n'a pas de réseau (politique `DENY`) et MINOS n'appelle aucun service pour le confiner |

### Comment un provider est-il confiné, et quand son exécution est-elle refusée ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « L'exécuteur de
processus refuse de lancer un provider sans frontière », « Un confinement indisponible fait échouer sa
qualification quand elle est exigée », « Les racines de lecture survivent à chaque transformation du plan ou font
refuser »

```mermaid
flowchart TD
  A["Indexation d'un provider géré"] --> B{"Système"}
  B -->|"Linux"| L["LinuxBubblewrapWorkerSandboxBackend.discover : bwrap, prlimit, racine cgroup déléguée, sonde réelle"]
  B -->|"Windows"| W["WindowsAppContainerWorkerSandboxBackend.discover : PowerShell, sonde réelle du lanceur"]
  B -->|"autre"| N["backend natif sans isolation"]
  L -->|"prérequis ou sonde en échec"| N
  W -->|"sonde en échec"| N
  N --> R1["StrongProcessOwnershipIndexerExecutor : refus, provider jamais lancé"]
  L --> P["espace de travail copié, répertoire de run, plan transformé (cgroup ou plan AppContainer et journal)"]
  W --> P
  P -->|"racine de lecture refusée, lanceur modifié, verrou impossible"| R2["refus avant le lancement"]
  P --> X["provider sous confinement, suivi de propriété, quota d'écriture"]
  X -->|"fin normale, délai ou quota dépassé"| K["arrêt de l'arbre : cgroup.kill sous Linux, fin du lanceur et de son Job Object sous Windows"]
  K --> C["nettoyage : résidus, confinement libéré, droits et profil retirés"]
```

Le backend le plus fort disponible est choisi par `WorkerSandboxBackends`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WorkerSandboxBackends.java#strongestAvailableForManagedLocalProvider`). Le
backend natif sans isolation n'exécute jamais un provider géré : `StrongProcessOwnershipIndexerExecutor` refuse
(`minos-runtime-local/src/main/java/com/minos/runtime/local/StrongProcessOwnershipIndexerExecutor.java#executeLocallyIsolated`),
et `ProcessIndexerExecutor` refuse toujours l'exécution nue. Le résultat de la sonde Windows est mis en cache par
JVM et par `MINOS_HOME`.

Sous Windows, une racine d'outillage n'est accordée en lecture que si aucun emplacement large (profil, données
d'application, programmes, lecteur système) ni la racine système ne la contient. Un emplacement défini mais qui
n'est pas un chemin analysable fait juger la racine trop large : elle n'est pas accordée, et la valeur de la
variable n'apparaît dans aucun message. Les deux prédicats reçoivent leur lecteur d'environnement et sont jugés par
`WindowsOverBroadGrantGuardTest` sur les deux systèmes.

### Comment le lanceur AppContainer garantit-il le retrait des droits, même après un arrêt brutal ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un sandbox vivant n'est jamais
altéré par un autre lanceur », « Un sandbox dont le propriétaire est mort est récupéré », « Une propriété non
prouvable n'est jamais récupérée », « Un lanceur qui ne prouve pas sa propre propriété refuse de démarrer », « Les
autorisations accordées à un conteneur sont retirées même après un arrêt brutal »

```mermaid
sequenceDiagram
  autonumber
  participant L as "Lanceur AppContainer (gabarit PowerShell)"
  participant R as "Répertoire de reprise (journaux, verrous)"
  participant OS as "Windows (profils, ACL)"
  L->>R: Recover-Stale (lit les journaux des autres lanceurs)
  alt verrou du propriétaire libéré par l'OS (propriétaire mort)
    L->>OS: retrait des droits journalisés, suppression du profil
    alt retraits et profil prouvés
      L->>R: suppression du journal
    else retrait ou profil non prouvé
      L->>R: journal réduit aux chemins en échec et verrou conservés, avertissement
    end
  else propriétaire vivant
    L->>L: ne touche à rien
  else propriété non prouvable
    L->>L: journal conservé, avertissement
  end
  L->>R: New-OwnershipLock (création exclusive)
  alt verrou impossible
    L-->>L: refus de démarrer, rien laissé
  end
  L->>OS: CreateProfile
  loop chaque chemin à accorder
    L->>R: Write-Recovery (journal avant l'octroi)
    L->>OS: octroi au SID du conteneur
  end
  L->>OS: RunSandbox (provider confiné)
  L->>OS: finally : retrait des droits, DeleteProfile
  alt retraits et profil prouvés
    L->>R: suppression du journal, puis du verrou (Close-OwnershipLock)
  else retrait ou profil non prouvé
    L->>R: journal réduit aux chemins en échec et verrou relâché conservés, avertissement
  end
```

La preuve de mort d'un propriétaire est un verrou de fichier tenu ouvert par le lanceur et libéré par le système à
sa mort (`minos-runtime-local/src/main/resources/com/minos/runtime/local/windows-fragments/appcontainer-recovery-ownership.ps1frag#Get-DeadOwnerLock`),
pas une horloge ni un PID. Chaque octroi est journalisé avant d'être appliqué, pour qu'un lanceur suivant puisse le
retirer. Un retrait se prouve par le code de sortie d'`icacls` ; le journal et son verrou ne sont supprimés qu'après
le retrait prouvé de chaque droit et la suppression prouvée du profil, sinon un lanceur suivant les rejoue.

### Quels composants décident et appliquent le confinement ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'exécuteur de
processus refuse de lancer un provider sans frontière », « Aucune entrée publique ne construit un exécuteur sans
politique réseau », « Le suivi de propriété par sondage est espacé sans rien céder au nettoyage »

```mermaid
flowchart LR
  subgraph PROV["Providers (minos-provider-scip)"]
    REQ["StrongOwnedProcessExecutors"]
    PLAN["fabriques IndexerProcessPlanFactory : plan et politique réseau"]
  end
  subgraph CONF["Confinement et exécution (minos-runtime-local)"]
    STRONG["StrongProcessOwnershipIndexerExecutor"]
    SEL["WorkerSandboxBackends"]
    QUAL["WorkerSandboxQualification, WorkerResourceContainment"]
    BWRAP["LinuxBubblewrapWorkerSandboxBackend"]
    APPC["WindowsAppContainerWorkerSandboxBackend"]
    NATIVE["NativeEphemeralWorkspaceBackend : sans isolation"]
    WS["LocalProviderWorkspace : copie de travail"]
    PROC["ProcessIndexerExecutor"]
    SUP["ProcessOwnershipTracker, ProviderWriteQuotaSupervisor"]
  end
  subgraph ENG["Persistance et secrets (minos-engine)"]
    RECL["StaleScratchReclamation"]
  end
  REQ --> STRONG
  STRONG --> SEL
  STRONG --> WS --> RECL
  SEL --> BWRAP & APPC & NATIVE
  BWRAP & APPC --> QUAL
  BWRAP & APPC -->|"executeSandboxed"| PROC
  PROC --> PLAN
  PROC --> SUP
```

Le provider ne choisit pas sa frontière : `StrongProcessOwnershipIndexerExecutor` la demande à
`WorkerSandboxBackends` (`minos-runtime-local/src/main/java/com/minos/runtime/local/StrongProcessOwnershipIndexerExecutor.java#executeLocallyIsolated`).
`ProcessIndexerExecutor` ne lance un processus que par `executeSandboxed`, avec le transformateur de plan du backend
(`minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProcessIndexerExecutor.java#executeSandboxed`).
Le backend natif existe pour nommer l'absence d'isolation, pas pour exécuter un provider géré.

### Comment une exécution confinée se déroule-t-elle, et où peut-elle être refusée ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'exécuteur de processus refuse de
lancer un provider sans frontière », « Les résidus de travail d'un run mort ont une durée de vie bornée », « Les
racines de lecture survivent à chaque transformation du plan ou font refuser », « Ce que MINOS relit dans une zone
inscriptible par le provider n'est jamais hérité »

```mermaid
sequenceDiagram
  autonumber
  participant S as "StrongProcessOwnershipIndexerExecutor"
  participant W as "LocalProviderWorkspace"
  participant B as "WorkerSandboxBackend"
  participant P as "ProcessIndexerExecutor"
  participant X as "Provider confiné"
  S->>B: supportsManagedLocalProvider, enforcesNetworkDeny
  alt aucun bac à sable qualifié, ou DENY non garanti
    S-->>S: refus, aucune copie, aucun processus
  end
  S->>W: create (résidus anciens balayés, projet copié)
  S->>B: execute(delegate, requête isolée, politique réseau)
  B->>P: executeSandboxed(requête, transformateur de plan)
  P->>P: création du plan, puis transformation par le backend
  alt montage déclaré que le backend ne monte pas, ou racine refusée
    P-->>S: refus avant le lancement
  end
  P->>P: ouverture des journaux de sortie, avant le provider
  P->>X: démarrage, suivi de propriété et quota d'écriture
  alt quota d'écriture dépassé
    P->>X: arrêt de l'arbre, status=WRITE_QUOTA_BREACH
    P-->>S: échec
  else délai dépassé
    P->>X: arrêt de l'arbre, status=TIMEOUT
    P-->>S: échec
  else provider terminé
    P->>X: arrêt des descendants restants
    P-->>S: artefact promu en index.scip, ou échec selon le code de sortie
  end
  P->>P: nettoyage du run, confinement libéré
  S->>S: contrôle de provenance (langage, provider, racine)
  S->>W: close (copie supprimée)
```

L'arbre du provider est arrêté dans tous les cas, fin normale comprise
(`minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProcessIndexerExecutor.java#awaitAndPromote`). `killContainedJob`
n'agit que sous Linux, où il écrit `cgroup.kill` ; sous Windows, l'arrêt passe par la fin du lanceur, dont le Job
Object tue ses membres à sa fermeture. Un artefact dont le langage, le provider ou la racine diffère de la demande est
refusé.

### Sous Linux, quels processus et quelles frontières entourent le provider ?

Type : flowchart (déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Un plan déclare ses racines
de lecture et le bac à sable Linux les monte exactement », « Le bac à sable Linux revérifie une racine de lecture
juste avant de la monter », « Le bac à sable Linux monte en lecture seule le JDK nommé par JAVA_HOME »

```mermaid
flowchart TB
  subgraph HOST["Hôte Linux"]
    subgraph ROOT["Racine cgroup v2 déléguée"]
      subgraph CTRL["cgroup minos-controller"]
        JVM["JVM MINOS"]
      end
      subgraph JOB["cgroup du job : 8 Gio, échange nul, 128 processus, 8 CPU"]
        SH["/bin/sh : entre dans le cgroup, sinon code 97"]
        PR["prlimit : bornes par processus"]
        BW["bwrap"]
        subgraph NS["Espaces de noms bubblewrap, sans réseau, sans capacité"]
          PROVIDER["Provider et ses descendants"]
        end
      end
    end
    RO[("Lecture seule : système, JDK, outil géré, racines déclarées")]
    RW[("Écriture : copie de travail, dossier de l'artefact, run")]
    TMP[("/tmp privé en mémoire")]
  end
  JVM -->|"lance"| SH --> PR --> BW --> PROVIDER
  JVM -->|"cgroup.kill"| JOB
  PROVIDER --> RO
  PROVIDER --> RW
  PROVIDER --> TMP
```

Le shell inscrit son propre PID dans le cgroup avant de céder la place à la chaîne : le provider naît dans sa
frontière (`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxCgroupJob.java#enterThenExec`). Le cgroup porte les
limites de l'ensemble de l'arbre ; `prlimit` n'est qu'une seconde ligne, par processus. Les racines déclarées sont
revérifiées puis montées après les racines inscriptibles, et les fichiers masqués le sont par `/dev/null`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRoots.java`). Le réseau n'est
partagé que si la politique est `ALLOW`.

### Sous Windows, quels processus et quelles frontières entourent le provider ?

Type : flowchart (déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Le lanceur de l'AppContainer
est publié sans écraser une cible existante », « Un emplacement large illisible fait refuser l'octroi d'une racine
d'outillage sous Windows », « Les autorisations accordées à un conteneur sont retirées même après un arrêt brutal »

```mermaid
flowchart TB
  subgraph HOST["Hôte Windows, compte de l'utilisateur"]
    JVM["JVM MINOS"]
    PS["powershell.exe 5.1 du système : lanceur AppContainer"]
    subgraph JOB["Job Object : 8 Gio, 128 processus, CPU 80 %, KILL_ON_JOB_CLOSE"]
      subgraph AC["AppContainer Minos.Worker.‹guid›, sans internetClient"]
        PROVIDER["Provider et ses descendants"]
      end
    end
    SCRIPT[("Script du lanceur, hors de MINOS_HOME")]
    PLANF[("Plan du lanceur, dans le run")]
    REC[("MINOS_HOME/sandbox/appcontainer-recovery-v2 : journal et verrou")]
    RO[("Lecture accordée : outil géré, racines d'outillage")]
    RW[("Modification accordée : copie de travail, run")]
  end
  JVM -->|"vérifie juste avant le lancement"| SCRIPT
  JVM -->|"écrit"| PLANF
  JVM -->|"lance"| PS
  PS -->|"lit"| PLANF
  PS -->|"tient"| REC
  PS -->|"crée et configure"| JOB
  PS -->|"crée suspendu, puis reprend"| PROVIDER
  PROVIDER --> RO
  PROVIDER --> RW
```

Le Job Object est configuré et relu avant la création du provider. Celui-ci naît suspendu : il ne reprend qu'une fois
son jeton AppContainer vérifié et son appartenance au job confirmée
(`minos-runtime-local/src/main/resources/com/minos/runtime/local/windows-appcontainer-sandbox-v4.ps1.template`).
La capacité `internetClient` n'est donnée que si la politique réseau est `ALLOW`. Les droits sont accordés au SID du
conteneur, jamais au compte de l'utilisateur.

### Par quels états passe un bac à sable AppContainer ?

Type : stateDiagram-v2 (UML, machine à états) · Portée : existant vérifié · Exigences : « Un sandbox vivant n'est jamais
altéré par un autre lanceur », « Un sandbox dont le propriétaire est mort est récupéré », « Une propriété non
prouvable n'est jamais récupérée », « Un lanceur qui ne prouve pas sa propre propriété refuse de démarrer », « Les
autorisations accordées à un conteneur sont retirées même après un arrêt brutal »

```mermaid
stateDiagram-v2
  state "Verrou tenu" as Lock
  state "Profil créé" as Profile
  state "Droits journalisés et accordés" as Granted
  state "Provider suspendu dans le job" as Suspended
  state "Provider en cours" as Running
  state "Nettoyage" as Cleaning
  state "Journal conservé, verrou relâché" as Kept
  state "Propriété non prouvable" as Unprovable
  [*] --> Lock: New-OwnershipLock
  [*] --> [*]: verrou impossible, refus
  Lock --> Profile: CreateProfile
  Profile --> Granted: Write-Recovery avant chaque octroi
  Granted --> Suspended: RunSandbox
  Suspended --> Running: jeton et job vérifiés, reprise
  Suspended --> Cleaning: vérification en échec
  Running --> Cleaning: fin, limite ou arrêt du job
  Granted --> Kept: lanceur tué
  Running --> Kept: lanceur tué
  Cleaning --> [*]: retraits et profil prouvés, journal supprimé
  Cleaning --> Kept: retrait ou profil non prouvé
  Kept --> Cleaning: Recover-Stale d'un lanceur suivant
  Kept --> Unprovable: verrou absent ou illisible
  note right of Unprovable: journal laissé en place et signalé
```

Ces états ne sont pas une énumération du code : ils se lisent dans l'ordre du script et dans la présence du journal et
du verrou. Un lanceur tué ferme son verrou et son Job Object par la seule action du système ; ses droits restent, mais
le journal les nomme tous, car il est écrit avant chaque octroi
(`minos-runtime-local/src/main/resources/com/minos/runtime/local/windows-fragments/appcontainer-recovery-ownership.ps1frag`).

### Par quels états passe le cgroup d'un provider sous Linux ?

Type : stateDiagram-v2 (UML, machine à états) · Portée : existant vérifié · Exigences : « L'exécuteur de processus
refuse de lancer un provider sans frontière », « La preuve de propriété ne dépend ni d'une horloge ni d'un identifiant
réutilisable »

```mermaid
stateDiagram-v2
  state "Racine qualifiée" as Root
  state "Cgroup configuré" as Configured
  state "Peuplé par le provider" as Populated
  state "Vide, vérifié" as Empty
  state "Échec de confinement" as Failed
  state "Orphelin" as Orphan
  [*] --> Root: qualifyRoot
  [*] --> [*]: aucune racine déléguée, refus
  Root --> Configured: create, limites écrites puis relues
  Root --> [*]: limite non appliquée, cgroup retiré, refus
  Configured --> Populated: enterThenExec
  Populated --> Empty: kill, puis lecture des membres
  Populated --> Failed: membres encore présents après les sondages
  Empty --> [*]: close, cgroup supprimé
  Configured --> Orphan: MINOS tué
  Populated --> Orphan: MINOS tué
  Orphan --> Empty: RECLAIM, propriétaire prouvé mort
  Orphan --> [*]: REMOVE_EMPTY, non marqué et vide
  Orphan --> Orphan: LEAVE, laissé et signalé
```

Une limite écrite est relue : une valeur non appliquée fait retirer le cgroup avant tout lancement
(`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/LinuxCgroupJob.java#configure`). Les orphelins sont examinés quand une
racine est qualifiée ; `RECLAIM`, `REMOVE_EMPTY` et `LEAVE` sont les valeurs de `CgroupJobOwnership.Decision`
(`minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/CgroupJobOwnership.java#Decision`). Tout doute donne `LEAVE`.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Un sandbox vivant n'est jamais altéré par un autre lanceur | sonde lancée depuis un autre processus non testée | V2, V7 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aLiveSandboxIsNotAlteredWhenAnotherLauncherStartsAndRunsToCompletion` | partielle |
| Un sandbox dont le propriétaire est mort est récupéré | sortie normale en échec du provider non testée | V2, V7 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aSandboxWhoseOwnerWasKilledIsRecoveredByTheNextLauncher`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aNormalExitLeavesNeitherJournalNorLockNorGrant` | partielle |
| Une propriété non prouvable n'est jamais récupérée | tous | V2, V7 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aJournalWithoutAnOwnerLockIsLeftInPlaceAndReported`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#anUnreadableOwnerLockIsNeverTreatedAsProofOfDeath` | couverte |
| La preuve de propriété ne dépend ni d'une horloge ni d'un identifiant réutilisable | aucun test Windows (saut d'horloge, PID réutilisé) ; équivalents Linux hors périmètre | V2, V8 | aucune pour Windows ; équivalent Linux `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobOwnershipIsolationTest.java#aJobWhoseOwnerPidWasReusedIsReclaimedOnItsKernelStartTicks` | manquante |
| Un lanceur qui ne prouve pas sa propre propriété refuse de démarrer | cas représentatif (accès refusé) | V2, V7 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aLauncherThatCannotCreateItsOwnLockRefusesToStartAndLeavesNothing` | couverte |
| Un répertoire de reprise d'un format antérieur n'est pas balayé par le nouveau lanceur | tous | V2 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aJournalOfThePreviousFormatIsNeverExaminedAndTheNewJournalGoesElsewhere` | couverte |
| Les résidus de travail d'un run mort ont une durée de vie bornée | tous | V1, V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/LocalProviderWorkspaceTest.java#creatingAWorkspaceReclaimsTheOrphanWorkspaceOfADeadRunOlderThanTheLifetime`, `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#anOldChildIsReclaimedWithItsWholeContentAndARecentOneIsKept`, `minos-integration-git/src/test/java/com/minos/integration/git/JGitRemoteRepositoryMaterializerTest.java#anExpiredCloneTemporaryIsReclaimedWhereAValidEntryAndARecentTemporaryAreKept` | couverte |
| Un résidu récent, protégé ou daté dans le futur n'est jamais supprimé | protection du run courant non testée | V1 | `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#theThresholdIsStrictAtTheLifetimeBoundary`, `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#aResidueDatedInTheFutureIsNeverReclaimed` | partielle |
| Le balayage des résidus ne sort jamais de sa racine et reste non fatal | tous (tests sautables selon le système) | V1 | `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#anOldSymbolicLinkIsRemovedWithoutWalkingOrTouchingItsTarget`, `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#anOldJunctionIsRemovedWithoutWalkingOrTouchingItsTarget`, `minos-engine/src/test/java/com/minos/io/StaleScratchReclamationTest.java#aResidueThatCannotBeRemovedIsReportedWithoutAnAbsolutePathAndTheSweepContinues` | couverte |
| Les autorisations accordées à un conteneur sont retirées même après un arrêt brutal | tous | V2, V6, V7 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aSandboxWhoseOwnerWasKilledIsRecoveredByTheNextLauncher`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aJournaledPathWhoseGrantWasNeverAppliedIsRecoveredAsANoOp`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aLiveSandboxIsNotAlteredWhenAnotherLauncherStartsAndRunsToCompletion`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aJournalWithoutAnOwnerLockIsLeftInPlaceAndReported`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aGrantThatCannotBeRemovedAtTheEndOfARunKeepsItsJournalForTheNextLauncher`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#aRecoveryWhoseGrantRemovalFailsKeepsTheJournalForTheNextLauncher` | couverte |
| Les autorisations orphelines existantes sont recensées | tous | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/OrphanAppContainerGrantDiagnosticTest.java#orphanGrantsAreReportedWithoutChangeAndRemovedOnlyOnRequest`, `scripts/windows/Find-MinosAppContainerGrants.ps1` | couverte |
| Un confinement indisponible fait échouer sa qualification quand elle est exigée | racine cgroup absente non forcée par un test | V1 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/SandboxTestSupportTest.java#requiredAndUnavailableFailsWithTheReason`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/SandboxTestSupportTest.java#anAbsentBackendFailsOrSkipsAccordingToTheProperty` | partielle |
| La CI exige la qualification du confinement sur chacun de ses deux systèmes | aucun gate ne compte les tests sautés | — | `scripts/docs/check-current-docs.py#require_sandbox_qualification_on_every_verify`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/SandboxTestSupportTest.java#requiredModeIsActiveOnThePullRequestVerificationJob` | partielle |
| Un test propre à une plateforme est compté comme sauté sur l'autre | aucun gate | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxBubblewrapWorkerSandboxBackendTest.java` | partielle |
| Les sauts d'hypothèse d'environnement des classes de confinement sont nommés | aucun gate ; cas « élevé sans CI » non testé | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/WindowsNonElevatedIndexingTest.java#currentProcessIsNotElevated` | partielle |
| L'exécuteur de processus refuse de lancer un provider sans frontière | tous | V1, V3, V4, V8 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessIndexerExecutorBoundaryRefusalTest.java#executeRefusesWithoutStartingAProcessOrCreatingARunDirectory`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessIndexerExecutorBoundaryRefusalTest.java#theNativeBackendCannotRunABareProcessExecutor` | couverte |
| Aucune entrée publique ne construit un exécuteur sans politique réseau | sauts Surefire non contrôlés | V3 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessIndexerExecutorBoundaryRefusalTest.java#everyPublicConstructorOfTheOwnershipExecutorTakesANetworkPolicy` | partielle |
| Le suivi de propriété par sondage est espacé sans rien céder au nettoyage | tous | V1, V3 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java#aLiveProcessIsEnumeratedRarelyOnceTheInitialPhaseIsOver`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCleanupFailureTest.java#aTreeThatSurvivesForcedTerminationIsReportedAndTheInterruptionIsPreserved` | couverte |
| Le lanceur de l'AppContainer est publié sans écraser une cible existante | tous | V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/SandboxLauncherScriptPublicationTest.java#aLauncherPublishedMeanwhileIsKeptNotReplaced`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsLauncherScriptPlacementTest.java#aLauncherThatChangedSinceItWasMaterialisedIsRefusedBeforeEveryLaunch` | couverte |
| La sortie de la sonde de l'AppContainer est bornée et privée | tous (Windows) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/AppContainerProbeBoundedOutputTest.java#anOutputBeyondTheBoundIsTruncatedWithTheMarkerAndTheProbeSucceeds`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/AppContainerProbeBoundedOutputTest.java#theOutputFileIsPrivate` | couverte |
| Le bac à sable Linux monte en lecture seule le JDK nommé par JAVA_HOME | tous (Linux) | V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#jdkRootIsMountedReadOnlyButNotItsParent`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#jdkReachedThroughASymbolicLinkIsVisibleAtTheNamedPath` | couverte |
| Les liens du JDK ne montent qu'une cible exacte de la configuration Java de /etc | tous (Linux ; cas Debian sautable) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#allowListedEtcLinkTargetIsMountedExactlyNeverItsDirectory`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#plantedLinksToTheProfileOrToEtcSecretsAreNeverMounted` | couverte |
| Une racine d'outillage trop large est refusée avant le lancement | tous (Linux) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#filesystemRootAsJavaHomeIsRefusedWithoutAPath`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#etcDirectoryAsJavaHomeIsRefused` | couverte |
| Une racine d'outillage qui n'est pas un JDK est refusée | tous (Linux) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#javaHomeLinkedToANonJdkProfileDirectoryIsRefusedAndNotMounted`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxToolchainHomeTest.java#jdkInsideMinosHomeIsRefusedUnlessItIsAManagedTool` | couverte |
| Un plan déclare ses racines de lecture et le bac à sable Linux les monte exactement | tous (Linux) | V1, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRootTest.java#aDeclaredRootIsMountedReadOnlyAloneAfterTheWritableRootsWithoutTheNetwork`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRootExecutionTest.java#aProviderReadsADeclaredRootButCannotWriteIntoIt` | couverte |
| Le bac à sable Linux revérifie une racine de lecture juste avant de la monter | tous (Linux) | V1, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRootTest.java#aRootReachedThroughALinkedComponentIsRefusedWithoutAPath`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRootTest.java#aRootUnderADirectoryWritableByOtherAccountsIsRefused` | couverte |
| Les racines de lecture survivent à chaque transformation du plan ou font refuser | tous (plan sans racine prouvé sous Linux) | V1, V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsSandboxMountsRefusalTest.java#theAppContainerBackendRefusesBeforeWritingAPlanOrGrantingAnything`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessPlanSandboxMountsPropagationTest.java`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxSandboxReadOnlyRootExecutionTest.java#cgroupOwnershipWithoutAnOsSandboxRefusesAPlanThatDeclaresARoot` | couverte |
| Ce que MINOS relit dans une zone inscriptible par le provider n'est jamais hérité | copie d'artefact conservée sous Windows non testée | V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/BoundedProcessOutputOpeningTest.java#aFileWhichReappearedUnderTheNameIsNotAdopted`, `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageStreamsTest.java#aNewFileInheritsTheFolderAclAndItsDaclIsNotRewritten` | partielle |
| L'absence de dépassement de quota est prouvée par des échantillons observés | 3/3 | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWriteQuotaSupervisorTest.java#aProviderStayingInsideItsBudgetIsNeverKilled`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWriteQuotaSupervisorTest.java#aSupervisorThatNeverSamplesFailsTheSampleWait`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWriteQuotaSupervisorTest.java#nestedRootsAreAccountedOnceAndSubRootsNeverDoubleCount` | couverte |
| La cadence du suivi de propriété est jugée sur le temps réellement mesuré | 4/4 | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java#aLiveProcessIsEnumeratedRarelyOnceTheInitialPhaseIsOver`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java#aWindowThatLastedLongerThanPlannedIsJudgedOnItsMeasuredDuration`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java#aCadenceAboveTheBoundIsRefusedWithItsMeasures`, `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java#aTrackerThatStoppedEnumeratingIsRefused` | couverte |
| Un emplacement large illisible fait refuser l'octroi d'une racine d'outillage sous Windows | tous | V1, V6 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsOverBroadGrantGuardTest.java#anUnparsableProfileLocationMakesTheGrantTooBroad`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsOverBroadGrantGuardTest.java#anUnparsableSystemRootMakesTheRootNotGrantableWithoutThrowing`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsOverBroadGrantGuardTest.java#parsableLocationsThatDoNotContainTheRootDoNotMakeItTooBroad`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsOverBroadGrantGuardTest.java#anAbsentOrBlankLocationConstrainsNothingAndTheOthersStayChecked` | couverte |
| Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé | 3/3 ; cgroup réel prouvé par le job Linux de la CI | V1, V8 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#theSwapLimitOfAJobIsZeroAndReadBack`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#aHostWithoutSwapControlIsRefused`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxCgroupJobFailClosedTest.java#aSwapLimitThatCannotBeWrittenIsRefused` | couverte |

Les tests de confinement passent par `SandboxTestSupport` : sautés si le confinement manque en local, en échec
quand la qualification est exigée (`-Dminos.sandbox.tests.required=true` sur les jobs `Verify`). Beaucoup ne
tournent que sur un système (`@EnabledOnOs`).

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E2 | Le message de la sonde Windows annonce un repli « vers un niveau de bac à sable plus faible », alors que l'exécution est ensuite refusée : le comportement est fail-closed, l'annonce est inexacte | `minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WindowsAppContainerWorkerSandboxBackend.java#discover` | [Proposition] Corriger le message |
| E3 | La spec annonce quatre tests pour la classe du backend bubblewrap ; elle en compte cinq | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/LinuxBubblewrapWorkerSandboxBackendTest.java` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E4 | La spec exige « aucun test sauté » pour la classe de reprise AppContainer ; un `assumeTrue` peut en sauter un, et aucun gate ne lit les rapports Surefire | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#anUnreadableOwnerLockIsNeverTreatedAsProofOfDeath` | [Proposition] Gate qui compte les tests sautés des classes de confinement |
| E5 | Les résidus `.entry-*.tmp` et `.accept-*` d'un « processus mort » sont balayés sur leur âge seul (24 heures), sans preuve de mort | `minos-engine/src/main/java/com/minos/io/StaleScratchReclamation.java#DEFAULT_LIFETIME` | [Question] Borne d'âge suffisante, à écrire dans l'exigence ? |
| E6 | Le scénario « Propriétaire illisible » attend les diagnostics de la découverte dans le refus ; le test passe une raison fixe | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAppContainerRecoveryOwnershipTest.java#fixture` | [Proposition] Aligner le test ou le scénario |

## Questions ouvertes

- La sonde Windows est mise en cache par JVM et par `MINOS_HOME` : un hôte dégradé après une sonde réussie n'est
  pas resondé. Faut-il une durée de validité ?
