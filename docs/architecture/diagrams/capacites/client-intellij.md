# Capacité `client-intellij` — dossier durable

Spec de référence : [openspec/specs/client-intellij/spec.md](../../../../openspec/specs/client-intellij/spec.md)
· Relevé au commit `64d131e4` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] Le plugin `minos-intellij` (Gradle, Java 21, hors du reactor Maven) reste un client externe du
protocole CLI versionné : il lance la CLI MINOS sans interpréteur pour un lanceur natif et sans altérer les
arguments d'un lanceur par lots, garde la frontière de propriété du processus (Job Object, scope systemd), ne
perd aucun échec de tâche d'arrière-plan, verrouille et analyse ses dépendances, et mesure sa couverture.
Acteurs : l'utilisateur de l'IDE ; le processus CLI MINOS. Hors périmètre : le contenu des analyses rendues,
qui relève des capacités du moteur (ARCH-0027).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2 |
| Séquence nominale et refus | V1 |
| Activité ou décision | V5 |
| Domaine | Non applicable : le plugin n'a pas de modèle métier, il présente le JSON rendu par la CLI |
| États | Non applicable : aucun cycle de vie propre ; la vie du processus lancé est décrite par V1 et V4 |
| Persistance | Non applicable : seuls les réglages de l'IDE et des plans de lancement supprimés après usage sont écrits |
| Packages | V2 |
| Cas d'utilisation | V3 |
| Déploiement | V4 |
| Contexte externe | Couvert par [`docs/architecture/diagrams/c4-context.md`](../c4-context.md) |

### Comment une action de l'IDE devient-elle un appel de la CLI, et comment échoue-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Le plugin reste un client
externe du protocole CLI inchangé », « Les arguments qu'un lanceur par lots ne peut pas recevoir sont refusés »,
« Le lancement par lots conserve la frontière de propriété du processus », « Un échec de tâche d'arrière-plan est
journalisé et jamais avalé », « Le superviseur de processus du plugin sonde à cadence bornée »

```mermaid
sequenceDiagram
  autonumber
  actor U as "Utilisateur de l'IDE"
  participant A as "MinosEditorActions / MinosToolWindowPanel"
  participant T as "MinosBackgroundTask"
  participant C as "MinosCliClient"
  participant L as "MinosCommandLine / MinosStrongProcessLauncher"
  participant S as "MinosProcessSupervisor"
  participant P as "Processus CLI MINOS"
  U->>A: action
  A->>T: run (tâche Backgroundable)
  T->>C: executeJson
  opt clé exécutable + MINOS_HOME + identité changée
    C->>P: ide handshake --format json
    alt version de protocole différente de 1
      C-->>T: Incompatible MINOS IDE protocol
    end
  end
  C->>L: build (lanceur .cmd via cmd.exe, natif en arguments directs)
  alt argument non transmissible intact (guillemet, %, contrôle)
    L-->>T: refus avant tout démarrage
  else commande valide
    L->>P: start (Job Object sous Windows, scope systemd sous Linux)
    C->>S: attente par tranches de 200 ms
    alt annulation par l'utilisateur
      S->>P: arrêt de l'arbre de processus
      C-->>T: ProcessCanceledException relancée
    else délai dépassé
      S->>P: arrêt
      C-->>T: command timed out
    else code de sortie non accepté
      C-->>T: command failed (exit N)
    else succès
      P-->>C: JSON
      C-->>T: résultat
    end
  end
  T-->>A: Outcome (échec journalisé, jamais avalé)
  A-->>U: showResult ou showError
```

`MinosCliClient.run` (`minos-intellij/src/main/java/com/minos/intellij/protocol/MinosCliClient.java#run`)
résout l'exécutable, construit la commande, fixe `MINOS_HOME`, démarre par le lanceur fort et supervise. La poignée
de main n'est rejouée que si l'exécutable, `MINOS_HOME` ou l'identité binaire changent. `MinosBackgroundTask`
(`minos-intellij/src/main/java/com/minos/intellij/task/MinosBackgroundTask.java#run`) relance annulations et
`Error`, et journalise toute autre exception avant de la rendre. Les codes de sortie acceptés dépendent de
l'appel (`project list` : 0 et 3 ; `doctor` : 0 et 1).

### De quelles parties le plugin est-il fait, et où s'arrête-t-il ?

Type : flowchart (composants et packages, adaptation UML) · Portée : existant vérifié · Exigences : « Le plugin reste
un client externe du protocole CLI inchangé », « La logique du plugin est testable sans la plateforme IntelliJ », « Une
seule tâche d'arrière-plan sert toutes les actions du plugin »

```mermaid
flowchart LR
  subgraph plugin["Plugin IntelliJ (com.minos.intellij, hors reactor Maven)"]
    ACT["actions : MinosEditorActions, MinosAdvancedAnalysisActions"]
    UI["ui : MinosToolWindowPanel, MinosResultPresentation"]
    SVC["service : MinosProjectService, MinosSymbolRanking"]
    TASK["task : MinosBackgroundTask"]
    NAV["navigation : MinosNavigation"]
    PROT["protocol : MinosCliClient, MinosStrongProcessLauncher, MinosProcessSupervisor"]
    SET["settings : MinosSettingsState, MinosSettingsRules"]
  end
  subgraph surf["Surfaces et contrats"]
    CLI["minos-cli : ide handshake et commandes JSON"]
  end
  ACT --> UI
  ACT --> SVC
  ACT --> TASK
  ACT --> NAV
  ACT --> PROT
  UI --> SVC
  UI --> TASK
  UI --> NAV
  UI --> PROT
  SVC --> PROT
  PROT --> SET
  PROT -->|"processus, JSON sur stdout"| CLI
```

Les flèches entre packages sont les imports lus sous `minos-intellij/src/main/java/com/minos/intellij/` ; `actions` et
`ui` lisent aussi `settings`. `task`, `navigation` et `settings` n'importent aucun autre package du plugin. Aucune
classe du moteur n'est importée : le seul lien est le processus de la CLI. Les classes sans plateforme sont nommées par
`minos-intellij/src/test/java/com/minos/intellij/PlatformFreeLogicTest.java#PLATFORM_FREE`.

### Que peut faire l'utilisateur de l'IDE avec MINOS ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Une seule tâche
d'arrière-plan sert toutes les actions du plugin », « La présentation des réponses du CLI par le plugin est testée hors
des classes d'interface »

```mermaid
flowchart LR
  U(["Utilisateur de l'IDE"])
  subgraph ide["Plugin MINOS"]
    P(["Enregistrer le projet et lire son état : Register, Refresh"])
    I(["Indexer : Index, Reindex Full, Plan"])
    D(["Diagnostiquer : Doctor"])
    V(["Voir l'architecture et l'activité Git : Architecture, Git"])
    E(["Interroger le symbole au curseur : définition, usages, dépendants, implémentations, tests, impact"])
    A(["Analyser : graphe de programme, impact v2, chemins de sécurité"])
    S(["Chercher par le sens : index sémantique, recherche hybride, contexte hybride"])
    C(["Régler l'exécutable, MINOS_HOME et les délais"])
  end
  CLI(["CLI MINOS"])
  U --> P
  U --> I
  U --> D
  U --> V
  U --> E
  U --> A
  U --> S
  U --> C
  P --> CLI
  I --> CLI
  D --> CLI
  V --> CLI
  E --> CLI
  A --> CLI
  S --> CLI
```

Les boutons viennent de `minos-intellij/src/main/java/com/minos/intellij/ui/MinosToolWindowPanel.java`, les actions de
`minos-intellij/src/main/resources/META-INF/plugin.xml`. Chaque cas relié à la CLI passe par la séquence de V1. Le
plugin n'indexe rien lui-même : il demande une commande et présente sa réponse.

### Sur quels processus le plugin s'exécute-t-il, et qui possède la CLI ?

Type : flowchart (déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Le lancement par lots
conserve la frontière de propriété du processus », « Le lanceur du plugin ne réécrit jamais la DACL d'un dossier qui
n'est pas à lui », « Les lanceurs natifs ne passent pas par un interpréteur de commandes »

```mermaid
flowchart TB
  subgraph poste["Poste de l'utilisateur"]
    IDE["JVM de l'IDE : plugin MINOS"]
    OS{"Système ?"}
    subgraph win["Windows"]
      PLAN[("MINOS_HOME/intellij/process-ownership : plan et lanceur, propriétaire seul")]
      PS["PowerShell : windows-cli-job-owner-v1.ps1"]
      JOB["Job Object : CLI et ses descendants"]
    end
    subgraph lin["Linux"]
      SD["systemd-run --user --scope"]
      SCOPE["Scope minos-intellij-… : CLI et ses descendants"]
    end
    REF["Refus : propriété forte indisponible"]
  end
  IDE --> OS
  OS -->|Windows| PLAN
  PLAN --> PS
  PS --> JOB
  OS -->|"Linux, systemd utilisateur utilisable"| SD
  SD --> SCOPE
  OS -->|"autre système, ou systemd inutilisable"| REF
```

`minos-intellij/src/main/java/com/minos/intellij/protocol/MinosStrongProcessLauncher.java#MinosStrongProcessLauncher.start` choisit la
frontière et n'a pas de repli sans elle. Sous Windows, le profil de l'utilisateur, ses parents, une racine de volume et
un dossier d'un autre compte sont refusés avant toute réécriture de DACL. Sous Linux, `systemctl` et `systemd-run` sont
pris dans des dossiers système appartenant à root, jamais dans le `PATH`.

### Quels contrôles un changement du plugin traverse-t-il ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un changement de fragment du
lanceur déclenche la CI du plugin », « Les dépendances du plugin IntelliJ sont verrouillées et analysées », « Les blocs
communs du lanceur Job Object du plugin sont identiques à ceux du moteur », « Une couverture du plugin sous son plancher
est refusée »

```mermaid
flowchart TD
  C["Changement proposé"] --> INV["Job invariants (pr-ci.yml)"]
  C --> SC{"plugin-gate.py scope : plugin concerné ou doute ?"}
  INV --> T["check-toolchain-baseline.py : verrous, sommes SHA-256, greffons"]
  INV --> P["check-job-object-launcher-parity.py : fragments et différences bornées"]
  INV --> DOC["check-current-docs.py : chemin documenté du lanceur"]
  SC -->|non| SK["Jobs du plugin sautés"]
  SC -->|oui| L["Linux : tests, planchers de couverture, Plugin Verifier"]
  SC -->|oui| W["Windows : tests de propriété du processus"]
  SK --> G{"plugin-gate.py verdict"}
  L --> G
  W --> G
  G -->|"aucun problème"| OK["Check IntelliJ plugin (gate) vert"]
  G -->|"échec, annulation, ou job sauté alors que requis"| KO["Refus"]
  T -->|écart| KO
  P -->|écart| KO
  DOC -->|écart| KO
```

La portée est la liste `PLUGIN_PATHS` de `scripts/ci/plugin-gate.py` : elle contient les fragments du lanceur du moteur
et le gate de parité. Un diff illisible compte comme « concerné ». Le verdict est rendu par
`scripts/ci/plugin-gate.py#verdict` ; les planchers de couverture ne sont jugés que par le job Linux
(`.github/workflows/intellij-plugin.yml`).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Un lanceur par lots démarre sous Windows et reçoit ses arguments intacts | tous (Windows seulement) | V1 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineBatchLaunchTest.java#aBatchLauncherStartsAndReceivesItsArgumentsIntact`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineBatchLaunchTest.java#theExitCodeOfTheBatchLauncherIsReported`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineTest.java#routesWindowsCmdLaunchersThroughCmdExeWithDelayedExpansionDisabled` | couverte |
| Les arguments qu'un lanceur par lots ne peut pas recevoir sont refusés | tous (« aucun processus démarré » déduit de l'ordre) | V1 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineTest.java#refusesAnArgumentThatABatchLauncherCannotReceiveIntactAndNamesItWithTheWorkaround`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineTest.java#stillRefusesControlCharactersForABatchLauncher` | couverte |
| Le lancement par lots conserve la frontière de propriété du processus | hors indisponibilité sur hôte non qualifié | V1, V4 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineBatchLaunchTest.java#stoppingABatchLaunchKillsTheLauncherAndItsChildAndLeavesNoOwnershipPlan`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosStrongProcessLauncherTest.java#aPlanCarryingTheRawCmdModeWithAnyOtherShapeIsRefusedBeforeAnyProcessStarts` | partielle |
| Les lanceurs natifs ne passent pas par un interpréteur de commandes | tous | V1, V4 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosCommandLineTest.java#passesNativeWindowsAndLinuxLaunchersEveryArgumentUnchangedWithoutAnInterpreter` | couverte |
| Le plugin reste un client externe du protocole CLI inchangé | hors arguments de poignée de main construits par le client ; garde limitée (E1) | V1, V2 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProtocolHandshakeTest.java#rejectsIncompatibleProtocolVersion`, `minos-cli/src/test/java/com/minos/cli/IdeCommandTest.java#exposesStableJsonHandshakeWithoutApplicationState`, `.github/workflows/intellij-plugin.yml` (étape « Verify no MINOS engine dependency leaks into plugin ») | partielle |
| Le lanceur par défaut documenté existe dans une installation standard | message sans ligne ni emplacement attendu (E2, E3) | V5 | `scripts/docs/check-current-docs.py#validate_intellij_launcher_path` | partielle |
| Un échec de tâche d'arrière-plan est journalisé et jamais avalé | tous | V1 | `minos-intellij/src/test/java/com/minos/intellij/task/MinosBackgroundTaskTest.java#anExceptionWithoutMessageIsLoggedWithItsStackAndItsType`, `minos-intellij/src/test/java/com/minos/intellij/task/MinosBackgroundTaskTest.java#anErrorIsRethrownAndNeverSwallowed`, `minos-intellij/src/test/java/com/minos/intellij/task/MinosBackgroundTaskTest.java#aCancellationIsRethrownWithoutALogEntry` | couverte |
| Une seule tâche d'arrière-plan sert toutes les actions du plugin | « aucune capture générique » vérifiée à la main (E4) | V1, V2, V3 | `scripts/architecture/check-module-boundaries.py` (règle A8, racine externe `minos-intellij`) | partielle |
| Le lanceur de développement ne résout pas java depuis le répertoire courant | tous | — | `scripts/install/test_dev_launcher.py#test_a_java_bat_in_the_current_directory_is_not_run`, `scripts/install/test_dev_launcher.py#test_java_home_wins_over_the_current_directory_and_the_path` | couverte |
| Les dépendances du plugin IntelliJ sont verrouillées et analysées | contrôle statique seulement ; dépendance vulnérable non prouvée | V5 | `scripts/quality/test_check_toolchain_baseline.py#test_a_missing_lock_file_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_declaration_raised_without_its_lock_is_refused` | partielle |
| L'intégrité des artefacts résolus par le plugin est vérifiée ou sa limite déclarée | somme altérée : comportement natif de Gradle, non testé | V5 | `scripts/quality/test_check_toolchain_baseline.py#test_missing_verification_metadata_is_refused` | partielle |
| Les blocs communs du lanceur Job Object du plugin sont identiques à ceux du moteur | tous | V5 | `scripts/quality/test_check_job_object_launcher_parity.py#test_a_shared_fragment_changed_on_the_engine_side_only_is_refused`, `scripts/quality/test_check_job_object_launcher_parity.py#test_a_missing_fragment_or_template_is_refused_never_skipped` | couverte |
| Toute différence assumée entre les deux lanceurs est nommée et bornée | affichage des justifications non asserté | V5 | `scripts/quality/test_check_job_object_launcher_parity.py#test_a_difference_outside_the_list_is_refused_and_located`, `scripts/quality/test_check_job_object_launcher_parity.py#test_an_assumed_difference_that_grows_beyond_its_maximum_is_refused` | partielle |
| Un changement de fragment du lanceur déclenche la CI du plugin | tous | V5 | `scripts/ci/test_plugin_gate.py#test_the_engine_launcher_and_the_parity_gate_are_in_scope`, `scripts/ci/test_plugin_gate.py#test_a_change_elsewhere_is_out_of_scope` | couverte |
| La couverture des tests du plugin est mesurée et publiée | par les étapes du workflow | V5 | `minos-intellij/build.gradle.kts`, `.github/workflows/intellij-plugin.yml` (étape « Require the plugin coverage report ») | couverte |
| Une couverture du plugin sous son plancher est refusée | « test supprimé » non prouvé ; planchers évalués sous Linux seulement | V5 | `minos-intellij/build.gradle.kts`, `.github/workflows/intellij-plugin.yml` | partielle |
| La logique du plugin est testable sans la plateforme IntelliJ | tous (liste gardée incomplète, E5) | V2 | `minos-intellij/src/test/java/com/minos/intellij/PlatformFreeLogicTest.java#theExtractedLogicUsesNoIntelliJType`, `minos-intellij/src/test/java/com/minos/intellij/service/MinosSymbolRankingTest.java#theSymbolInTheCaretFileAtTheCaretLineWins` | couverte |
| Le superviseur de processus du plugin sonde à cadence bornée | survivant après arrêt forcé non testé | V1 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorCadenceTest.java#aLiveProcessIsEnumeratedRarelyOnceTheInitialPhaseIsOver`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorOrphanTest.java#normalRootExitStillCleansPreviouslyOwnedDetachedChildOnUnix` | partielle |
| Le lanceur du plugin ne réécrit jamais la DACL d'un dossier qui n'est pas à lui | tous (cas Windows sur le job Windows) | V4 | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosStrongProcessLauncherHomeTest.java#theProfileItsAncestorsAndAVolumeRootAreRefusedAsMinosDirectory`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosStrongProcessLauncherHomeTest.java#aPreExistingDirectoryOfAnotherOwnerIsRefusedAndItsAclIsLeftAlone` | couverte |
| La cadence du superviseur du plugin est jugée sur le temps réellement mesuré | 3/3 | — | `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorCadenceTest.java#aWindowThatLastedLongerThanPlannedIsJudgedOnItsMeasuredDuration`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorCadenceTest.java#aCadenceAboveTheBoundIsRefusedWithItsMeasures`, `minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorCadenceTest.java#aSupervisorThatStoppedEnumeratingIsRefused` | couverte |
| La présentation des réponses du CLI par le plugin est testée hors des classes d'interface | 6/6 | V2, V3 | `minos-intellij/src/test/java/com/minos/intellij/ui/MinosResultPresentationTest.java#locationsOfANestedResponseAreCollectedInDocumentOrderWithTheirPath`, `minos-intellij/src/test/java/com/minos/intellij/ui/MinosResultPresentationTest.java#theArchitectureSummaryShowsItsCountsAndFallsBackOnMissingFields`, `minos-intellij/src/test/java/com/minos/intellij/settings/MinosSettingsRulesTest.java#aTypedTimeoutIsReadTrimmedAndFallsBackWhenOutOfBoundsOrNotANumber`, `minos-intellij/src/test/java/com/minos/intellij/settings/MinosSettingsRulesTest.java#aTypedGraphSizeIsReadTrimmedAndFallsBackWhenOutOfBoundsOrNotANumber`, `minos-intellij/src/test/java/com/minos/intellij/PlatformFreeLogicTest.java#theExtractedLogicUsesNoIntelliJType` | couverte |
| Les planchers de couverture du plugin suivent sa mesure | 3/3 | — | `minos-intellij/build.gradle.kts` (planchers relevés de la mesure du run 44107036156), `docs/user/intellij-plugin.md` | couverte |
| Chaque greffon Gradle déclaré par le plugin est verrouillé à sa version | tous | V5 | `scripts/quality/test_check_toolchain_baseline.py#test_a_plugin_raised_without_its_lock_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_plugin_missing_from_the_lock_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_plugin_of_the_settings_is_compared_with_the_same_lock`, `scripts/quality/test_check_toolchain_baseline.py#test_a_declaration_the_gate_cannot_read_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_missing_or_unclosed_plugins_block_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_the_repository_declares_no_plugin_outside_its_lock` | couverte |
| Chaque coordonnée du verrou des greffons a une somme SHA-256 | tous | V5 | `scripts/quality/test_check_toolchain_baseline.py#test_a_locked_coordinate_without_a_sum_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_coordinate_whose_only_sum_is_the_one_of_its_pom_or_module_is_accepted`, `scripts/quality/test_check_toolchain_baseline.py#test_metadata_that_is_not_readable_xml_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_copy_of_the_repository_with_a_partial_raise_is_refused` | couverte |

Exécution : les tests du plugin tournent dans `.github/workflows/intellij-plugin.yml` (Linux et Windows) ; ceux
qui exigent Windows ne s'exécutent que sur le job Windows. Les planchers de couverture ne sont vérifiés que sur
Linux.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | La spec interdit au plugin toute dépendance ou import `com.minos:*` ; la garde du workflow ne cherche que la chaîne `implementation("com.minos:` et ignore `compileOnly`, `testImplementation` et les imports | `.github/workflows/intellij-plugin.yml#Verify no MINOS engine dependency leaks into plugin` | [Proposition] Garde structurelle (toutes les configurations Gradle et les imports `com.minos.` hors `com.minos.intellij`) |
| E2 | Le scénario accepte `%LOCALAPPDATA%\Programs\MINOS\minos.cmd` dans la documentation ; le gate exige la chaîne `AppData\Local\Programs\MINOS\minos.cmd`, et une documentation écrite avec `%LOCALAPPDATA%` échouerait | `scripts/docs/check-current-docs.py#validate_intellij_launcher_path` | [Décision] Spec corrigée par le changement `completer-les-vues-des-capacites`, en vigueur à son archivage |
| E3 | Le scénario attend un message qui nomme la ligne et l'emplacement attendu ; le gate n'affiche que la chaîne interdite | `scripts/docs/check-current-docs.py#forbid` | [Proposition] Enrichir le message du gate |
| E4 | « Aucune capture générique (`catch (Throwable`) » repose sur une recherche manuelle, sans gate en CI | `openspec/specs/client-intellij/spec.md` | [Proposition] Ajouter la recherche au gate du plugin |
| E5 | La liste gardée par le test « sans plateforme » ne contient pas les classes d'interprétation des réponses de la CLI, qui n'importent pourtant pas la plateforme | `minos-intellij/src/test/java/com/minos/intellij/PlatformFreeLogicTest.java#PLATFORM_FREE` | [Proposition] Étendre la liste |
| E6 | Un survivant après l'arrêt forcé est signalé par le code mais aucun test ne le vérifie ; le test du superviseur est exclu de la mutation | `minos-intellij/src/main/java/com/minos/intellij/protocol/MinosProcessSupervisor.java#stop` | [Proposition] Test du cas survivant |
| E7 | Les périodes de suivi de propriété du plugin (10 ms pendant 1 000 ms, puis 100 ms) sont une copie de celles du runtime ; aucun contrôle ne compare les deux fichiers : les deux tests de cadence jugent la même borne de 15 énumérations par seconde mesurée, pas l'égalité des périodes | `minos-intellij/src/main/java/com/minos/intellij/protocol/MinosProcessSupervisor.java#INITIAL_POLL_MILLIS`, `minos-intellij/src/main/java/com/minos/intellij/protocol/MinosProcessSupervisor.java#INITIAL_PHASE_MILLIS`, `minos-intellij/src/main/java/com/minos/intellij/protocol/MinosProcessSupervisor.java#STEADY_POLL_MILLIS`, `minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProcessOwnershipTracker.java#INITIAL_POLL_MILLIS`, `minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProcessOwnershipTracker.java#INITIAL_PHASE_MILLIS`, `minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProcessOwnershipTracker.java#STEADY_POLL_MILLIS` | Limite déclarée (AUD-TST-06, design D2) |

## Questions ouvertes

Aucune.
