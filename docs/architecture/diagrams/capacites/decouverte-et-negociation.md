# Capacité `decouverte-et-negociation` — dossier durable

Spec de référence : [openspec/specs/decouverte-et-negociation/spec.md](../../../../openspec/specs/decouverte-et-negociation/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] La découverte d'un projet écarte sans échec les répertoires illisibles ignorés ou durcis, échoue de
façon actionnable sur les autres, capture l'empreinte de référence avant la découverte, et le produit n'a qu'une
orchestration d'indexation. Acteurs : l'utilisateur qui indexe ou inspecte un projet (CLI, MCP, API). Hors
périmètre : l'exécution des providers eux-mêmes.

[Exigence] La négociation (`IndexerRegistry.negotiate`) retient un provider qualifié par langage découvert, ou fait
refuser l'indexation avant tout run (vues V1, V4 et V6).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3 |
| Séquence nominale et refus | V1 |
| Activité ou décision | V4 (négociation), V5 (chemin illisible) |
| Domaine | V6 |
| États | V2 |
| Persistance | Non applicable : la capacité n'écrit que par des ports du moteur ; les formats relèvent de [persistance-snapshots](persistance-snapshots.md) |
| Packages | Non applicable : les packages `discovery`, `orchestration`, `incremental` et `indexing` sont situés en V3 ; les modules sont dans [module-dependencies.md](../module-dependencies.md) |
| Cas d'utilisation | Couvert par [usecase-acteurs-et-surfaces.md](../application/usecase-acteurs-et-surfaces.md) : indexer et inspecter un projet |
| Déploiement | Non applicable : découverte et négociation s'exécutent dans la JVM MINOS, sans processus ni service propre |
| Contexte externe | Non applicable : aucun système externe ; la découverte ne lit que les fichiers du projet |

### Dans quel ordre une indexation capture, découvre, négocie et promeut ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'empreinte de référence est
capturée avant la découverte », « Un répertoire illisible ignoré ou durci est écarté sans faire échouer le
projet », « Un répertoire illisible non ignoré échoue de façon actionnable », « Une baseline d'empreinte illisible
est déclarée », « Le produit n'a qu'une orchestration d'indexation »

```mermaid
sequenceDiagram
  autonumber
  participant UC as "ProjectIndexingUseCase"
  participant FP as "ProjectFingerprintService"
  participant DS as "ProjectDiscoveryService / ProjectIgnorePolicy"
  participant RG as "IndexerRegistry"
  participant LC as "IndexingLifecycleService"
  UC->>UC: acquireProjectLease
  UC->>FP: capture (empreinte de référence, avant la découverte)
  UC->>DS: discover
  alt racine illisible, ou répertoire illisible non ignoré
    DS-->>UC: même type d'exception, chemin relatif, mention de .minosignore
  else répertoire illisible ignoré ou durci
    DS->>DS: trace bornée (10 puis synthèse), répertoire écarté
  end
  UC->>UC: fingerprintStore.loadActive (illisible : indexation complète déclarée)
  UC->>RG: negotiate(découverte, SYMBOLS + REFERENCES)
  alt langue non couverte
    RG-->>UC: négociation incomplète
    UC-->>UC: refus avant tout run
  else runtime d'un provider retenu non READY
    UC-->>UC: refus avant tout run, avec ses diagnostics
  else rien à indexer, sans forçage
    UC-->>UC: NO_CHANGES, aucun run
  else indexation à faire
    UC->>LC: execute ou executePlanned
    LC-->>UC: run
    UC->>FP: capture après le run
    alt empreinte inchangée
      UC->>UC: promoteFingerprint
    else arbre modifié pendant le run
      UC->>UC: diagnostic, baseline non promue
    end
  end
```

`ProjectIndexingUseCase`
(`minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java`) est la seule
orchestration ; la CLI y délègue (`minos-cli/src/main/java/com/minos/cli/operations/LocalAutonomousIndexOperations.java#plan`).
L'empreinte est capturée avant la découverte (`minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java#prepare`) : une structure apparue
pendant la découverte empêche la promotion de la baseline. La décision « écarter ou échouer » pour un répertoire
illisible est prise par `ProjectIgnorePolicy.onUnreadable`
(`minos-engine/src/main/java/com/minos/discovery/ProjectIgnorePolicy.java#onUnreadable`), et la même règle s'applique
à la copie de travail d'un provider.

### Quels états de disponibilité un projet indexé traverse-t-il ?

Type : stateDiagram-v2 (UML, machine à états) · Portée : existant vérifié · Exigences : « Le produit n'a qu'une
orchestration d'indexation »

```mermaid
stateDiagram-v2
  [*] --> NEVER_INDEXED
  NEVER_INDEXED --> INDEXING: run démarré, aucun snapshot actif
  READY --> REFRESHING: run démarré, snapshot actif
  STALE --> REFRESHING: run démarré, snapshot actif
  FAILED --> INDEXING: run démarré, aucun snapshot actif
  INDEXING --> READY: run réussi, snapshot promu
  REFRESHING --> READY: run réussi, snapshot promu
  INDEXING --> FAILED: échec ou interruption, aucun snapshot actif
  REFRESHING --> STALE: échec ou interruption, snapshot actif conservé
  note right of INDEXING: un second run est refusé en INDEXING ou REFRESHING
```

États de `ProjectIndexState.Availability`
(`minos-engine/src/main/java/com/minos/orchestration/ProjectIndexState.java#Availability`) ; transitions posées par
l'exécuteur de run (`IndexingRunExecutor` et ses phases, dont `IndexingRunOutcomes` pour les issues). Invariants : `READY` et `STALE` exigent un snapshot actif ; un run reprenable n'existe
qu'en `STALE` ou `FAILED`. Le réconciliateur d'état ramène un état incohérent à `READY`, `STALE` ou `FAILED`.

### Quels composants participent, et dans quelle partie de l'application ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Le produit n'a qu'une
orchestration d'indexation », « La copie de travail d'un provider écarte les répertoires illisibles ignorés », « Le BOM
UTF-8 d'un fichier d'ignore n'altère pas sa première règle »

```mermaid
flowchart LR
  subgraph SURF["Surfaces et contrats (minos-cli)"]
    OPS["LocalAutonomousIndexOperations"]
  end
  subgraph DISC["Découverte et indexation (minos-application, minos-engine)"]
    UC["ProjectIndexingUseCase"]
    DS["ProjectDiscoveryService"]
    FP["ProjectFingerprintService"]
    POL["ProjectIgnorePolicy"]
    RULES["ProjectIgnoreRules"]
    INV["ProjectInvalidationService"]
    REG["IndexerRegistry"]
    PLN["IncrementalIndexingPlanner"]
    LIFE["IndexingLifecycleService"]
  end
  subgraph PORTS["Ports du moteur, réalisés par d'autres parties"]
    RTM["ProviderRuntimeManager"]
    STORES["IndexStateStore, ProjectFingerprintSnapshotStore"]
  end
  subgraph CONF["Confinement et exécution (minos-runtime-local)"]
    PWF["ProviderWorkspaceFiles"]
  end
  OPS --> UC
  UC --> DS & FP & INV & REG & PLN & LIFE
  UC --> RTM & STORES
  DS & FP --> POL --> RULES
  PWF --> RULES
```

`ProjectIndexingUseCase` enchaîne tout ; les autres composants ne s'appellent pas entre eux pour orchestrer. Les
règles d'exclusion (`minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java`) sont partagées par
la découverte, l'empreinte et la copie de travail d'un provider : un même `.minosignore` y a le même effet.

### Comment un indexeur est-il retenu pour chaque langage ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « La négociation retient un
provider qualifié pour chaque langage ou refuse l'indexation »

```mermaid
flowchart TD
  A["negotiate(découverte, exigences)"] --> S["candidats triés dans un ordre déterministe"]
  S --> L{"langage détecté suivant"}
  L -->|"candidat qui le prend en charge"| X{"EXPERIMENTAL, sans autorisation ?"}
  X -->|"oui"| RX["REJECTED_EXPERIMENTAL"]
  X -->|"non"| B{"systèmes de build acceptés ?"}
  B -->|"non"| RB["REJECTED_BUILD_SYSTEM"]
  B -->|"oui"| C{"capacités requises toutes présentes ?"}
  C -->|"non"| RC["REJECTED_MISSING_CAPABILITIES"]
  C -->|"oui"| F{"premier candidat retenu ?"}
  F -->|"oui"| OK["SELECTED"]
  F -->|"non"| LOW["NOT_SELECTED_LOWER_PRIORITY"]
  L -->|"aucun candidat retenu"| U["langage non couvert"]
  U --> K["ProjectIndexingUseCase refuse : aucun run"]
```

Chaque candidat examiné laisse une évaluation avec son motif : le choix reste explicable
(`minos-engine/src/main/java/com/minos/orchestration/IndexerRegistry.java#negotiate`). Par défaut, `SYMBOLS` et
`REFERENCES` sont requis et l'expérimental est exclu
(`minos-engine/src/main/java/com/minos/orchestration/IndexingRequirements.java#baseline`) ; désigner un provider autorise
l'expérimental.

### Que devient un chemin que le parcours ne peut pas lire ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un répertoire illisible ignoré
ou durci est écarté sans faire échouer le projet », « Un répertoire illisible non ignoré échoue de façon actionnable »,
« La racine du projet ou du scope illisible échoue toujours », « La copie de travail d'un provider écarte les
répertoires illisibles ignorés »

```mermaid
flowchart TD
  A["visitFileFailed : chemin illisible"] --> R{"racine du projet ou du parcours ?"}
  R -->|"oui"| F1["échec d'origine relancé"]
  R -->|"non"| I{"durci, ou ignoré comme dossier ou comme fichier ?"}
  I -->|"oui"| T{"dix traces déjà écrites ?"}
  T -->|"non"| W["avertissement : chemin relatif et classe de l'erreur"]
  T -->|"oui"| Y["une seule synthèse, puis silence"]
  W --> C["chemin écarté, parcours poursuivi"]
  Y --> C
  I -->|"non"| F2["échec du même type : chemin relatif, renvoi à .minosignore"]
```

Le système signale l'échec avant que le type du chemin soit connu : la règle essaie donc les deux interprétations
(`minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java#isSkippableWhenUnreadable`). L'échec garde le
type de l'exception d'origine, dont dépend la classification publique
(`minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java#unreadableFailure`). La découverte et l'empreinte
passent par `ProjectIgnorePolicy.onUnreadable` ; la copie de travail applique les mêmes règles par `ProviderWorkspaceFiles`.

### Quels concepts la découverte et la négociation échangent-elles ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Le produit n'a qu'une
orchestration d'indexation », « La négociation retient un provider qualifié pour chaque langage ou refuse l'indexation »

```mermaid
classDiagram
  class ProjectDiscovery {
    <<record>>
    +String name
    +Set~Language~ languages
    +Set~BuildSystem~ buildSystems
  }
  class DiscoveredModule {
    <<record>>
    +Path relativePath
    +Set~BuildSystem~ buildSystems
  }
  class SourceRoot {
    <<record>>
    +Path relativePath
    +SourceRootKind kind
    +Language language
  }
  class IndexingRequirements {
    <<record>>
    +Set~IndexerCapability~ requiredCapabilities
    +boolean allowExperimental
  }
  class IndexerDescriptor {
    <<record>>
    +String id
    +Set~Language~ languages
    +Set~IndexerCapability~ capabilities
    +IndexerQualification qualification
    +int priority
  }
  class IndexerNegotiationResult {
    <<record>>
    +Set~Language~ uncoveredLanguages
    +complete() boolean
  }
  class IndexerSelection {
    <<record>>
    +Language language
  }
  class IndexerEvaluation {
    <<record>>
    +String indexerId
    +EvaluationStatus status
    +String reason
  }
  class IndexerRegistry {
    +negotiate(discovery, requirements) IndexerNegotiationResult
  }
  ProjectDiscovery "1" *-- "1..*" DiscoveredModule
  DiscoveredModule "1" *-- "0..*" SourceRoot
  IndexerRegistry "1" o-- "0..*" IndexerDescriptor
  IndexerRegistry ..> ProjectDiscovery
  IndexerRegistry ..> IndexingRequirements
  IndexerRegistry ..> IndexerNegotiationResult
  IndexerNegotiationResult "1" *-- "0..*" IndexerSelection
  IndexerNegotiationResult "1" *-- "0..*" IndexerEvaluation
  IndexerSelection --> IndexerDescriptor : indexer
```

La découverte ne crée aucun identifiant de projet : elle décrit des faits
(`minos-engine/src/main/java/com/minos/discovery/ProjectDiscovery.java`). Un projet sans module reconnu a un seul
module, sa racine (`minos-engine/src/main/java/com/minos/discovery/ProjectDiscoveryService.java#discover`). La négociation
croise ces faits avec les descripteurs enregistrés, sans connaître de provider particulier.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Un répertoire illisible ignoré ou durci est écarté sans faire échouer le projet | 3/4 (borne et absence de chemin des traces non assertées) | V1, V5 | `minos-engine/src/test/java/com/minos/discovery/UnreadableDirectoryDiscoveryTest.java#anIgnoredUnreadableDirectoryIsSkippedAndTheProjectIsDiscovered`, `minos-engine/src/test/java/com/minos/discovery/UnreadableDirectoryDiscoveryTest.java#aHardenedUnreadableDirectoryIsSkippedWithoutAnyIgnoreRule`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectInspectionUnreadableDirectoryTest.java#aProjectWithAnIgnoredUnreadableDirectoryIsInspectedNormally` | partielle |
| Un répertoire illisible non ignoré échoue de façon actionnable | 2/3 (classification publique non traversée par l'API ou le MCP) | V1, V5 | `minos-engine/src/test/java/com/minos/discovery/UnreadableDirectoryDiscoveryTest.java#anUnreadableDirectoryThatIsNotIgnoredStillFailsButWithAnActionableMessageOfTheSameType`, `minos-engine/src/test/java/com/minos/discovery/UnreadableDirectoryDiscoveryTest.java#addingTheDirectoryToMinosignoreAsDocumentedTurnsTheFailureIntoASkip` | partielle |
| La racine du projet ou du scope illisible échoue toujours | 1/1 | V1, V5 | `minos-engine/src/test/java/com/minos/discovery/UnreadableDirectoryDiscoveryTest.java#anUnreadableProjectRootStillFails`, `minos-engine/src/test/java/com/minos/incremental/ProjectFingerprintUnreadableDirectoryTest.java#anUnreadableScopeRootStillFails` | couverte |
| La copie de travail d'un provider écarte les répertoires illisibles ignorés | 2/2 | V3, V5 | `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWorkspaceFilesUnreadableDirectoryTest.java#anIgnoredUnreadableDirectoryIsLeftOutOfTheCopy`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWorkspaceFilesUnreadableDirectoryTest.java#anUnreadableDirectoryThatIsNotIgnoredFailsActionablyWithTheSameType` | couverte |
| Le BOM UTF-8 d'un fichier d'ignore n'altère pas sa première règle | 3/3 | V3 | `minos-engine/src/test/java/com/minos/discovery/ProjectIgnoreByteOrderMarkTest.java#theFirstRuleOfAGitignoreWithAByteOrderMarkStillApplies`, `minos-engine/src/test/java/com/minos/discovery/ProjectIgnoreByteOrderMarkTest.java#theFirstRuleOfAMinosignoreWithAByteOrderMarkStillApplies`, `minos-engine/src/test/java/com/minos/discovery/ProjectIgnoreByteOrderMarkTest.java#aFileWithoutAByteOrderMarkIsReadAsBefore` | couverte |
| L'empreinte de référence est capturée avant la découverte | 2/2 (module créé pendant la découverte, pas après, voir E4) | V1 | `minos-application/src/test/java/com/minos/application/indexing/IndexingBaselineAndLeaseTest.java#aStructureCreatedDuringDiscoveryPreventsThePromotionOfTheBaseline`, `minos-application/src/test/java/com/minos/application/indexing/IndexingBaselineAndLeaseTest.java#aStableTreePromotesTheBaseline`, `minos-cli/src/test/java/com/minos/cli/IndexPlanCaptureOrderTest.java` | couverte |
| scip-java écrit ses fichiers intermédiaires hors de l'arbre de build du projet | 1/2 (reactor dont le dernier module construit dans le target racine : non trouvé) | — | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactoryTargetRootTest.java#theLinuxPlanGivesScipJavaATargetRootInTheRunOutsideTheWorkspace`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactoryCommandTest.java#theTargetRootIsInTheRunBesideTheArtifactAndOutsideTheWorkspace` | partielle |
| Le produit n'a qu'une orchestration d'indexation | 2/3 (« coordinateur retiré » contredit par une Javadoc de test, E1) | V1, V2, V3, V6 | `minos-application/src/test/java/com/minos/application/indexing/ProjectIndexingUseCaseTest.java#aCompleteThenAnUnchangedThenAnIncrementalIndexingFollowTheProductPath`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java` | partielle |
| Une baseline d'empreinte illisible est déclarée | 2/2 | V1 | `minos-application/src/test/java/com/minos/application/indexing/IndexingBaselineAndLeaseTest.java#anUnreadableBaselineRequiresAFullIndexingAndIsDeclaredWithoutItsPath` | couverte |
| Une indexation à cible racine hache l'arbre source au plus deux fois | 2/3 (réutilisation prouvée par la valeur, aucun compte de captures) | — | `minos-application/src/test/java/com/minos/application/indexing/RootScopeFingerprintReuseTest.java#theRootScopeReusesTheReferenceFingerprintInsteadOfHashingTheTreeAgain`, `minos-engine/src/test/java/com/minos/orchestration/ReferenceFingerprintTest.java#anyOtherInstanceForcesANewCaptureOfTheRootScope`, `minos-engine/src/test/java/com/minos/orchestration/IndexingRunExecutorCheckpointTest.java#scopeFingerprintIsCapturedOncePerScopeBeforeItsFirstProvider` | partielle |
| La réutilisation ne change ni l'empreinte persistée ni la preuve de stabilité | 2/3 (reprise d'un run antérieur non rejouée) | — | `minos-application/src/test/java/com/minos/application/indexing/RootScopeFingerprintReuseTest.java#theReusedValueIsExactlyTheCaptureOfTheRootScopeSoAResumeAcceptsIt`, `minos-application/src/test/java/com/minos/application/indexing/RootScopeFingerprintReuseTest.java#aContentChangeThatKeepsSizeAndDateIsStillAChangeOfTheWorkspace` | partielle |
| La négociation retient un provider qualifié pour chaque langage ou refuse l'indexation | 4/4 | V1, V4, V6 | `minos-engine/src/test/java/com/minos/orchestration/IndexerRegistryTest.java#selectsHighestPriorityCompatibleIndexerDeterministically`, `minos-engine/src/test/java/com/minos/orchestration/IndexerRegistryTest.java#explainsBuildAndCapabilityRejections`, `minos-engine/src/test/java/com/minos/orchestration/IndexerRegistryTest.java#excludesExperimentalIndexersUnlessExplicitlyAllowed`, `minos-application/src/test/java/com/minos/application/indexing/ProjectIndexingUseCaseTest.java#anIncompleteNegotiationIsRefusedBeforeAnyRun` | couverte |
| L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation | 1/2 (remise du refus éprouvée seule, aucun parcours qui l'appelle n'est joué avec un budget épuisé) | V3 | `minos-engine/src/test/java/com/minos/source/ProjectIgnoreRulesHostileInputTest.java#theIndexRefusesBeyondABudgetSharedByAllThePaths`, `minos-engine/src/test/java/com/minos/source/ProjectIgnoreRulesHostileInputTest.java#theRefusalOfAWalkIsHandedOverAsTheFailureItIs` | partielle |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le scénario « Coordinateur sans appelant retiré » exige qu'aucune source de test ne nomme `IncrementalIndexingCoordinator` ; une Javadoc de test le nomme encore (aucune occurrence en production) | `minos-application/src/test/java/com/minos/application/indexing/IndexingBaselineAndLeaseTest.java#IndexingBaselineAndLeaseTest` | [Proposition] Retirer le nom de la Javadoc, ou restreindre le scénario au code exécutable |
| E2 | La capacité s'appelle « découverte et négociation » mais aucune exigence ne porte sur la négociation par capacités, pourtant implémentée et testée (`ProjectIndexingUseCaseTest#anIncompleteNegotiationIsRefusedBeforeAnyRun`) | `minos-engine/src/main/java/com/minos/orchestration/IndexerRegistry.java#negotiate` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E3 | La trace de découverte dit « project file » même pour un répertoire, et y écrit le chemin relatif avec le séparateur de l'OS, alors que la copie provider le normalise en `/` | `minos-engine/src/main/java/com/minos/discovery/ProjectIgnorePolicy.java#reportUnreadable`, `minos-runtime-local/src/main/java/com/minos/runtime/local/workspace/ProviderWorkspaceFiles.java#skipUnreadable` | [Proposition] Aligner le libellé et la normalisation des séparateurs |
| E4 | Le scénario parle d'un module créé « après » la découverte ; le test le crée pendant | `minos-application/src/test/java/com/minos/application/indexing/IndexingBaselineAndLeaseTest.java#aStructureCreatedDuringDiscoveryPreventsThePromotionOfTheBaseline` | [Question] Préciser le scénario |
| E5 | Un test de contrat exige la chaîne `target/scip-targetroot` dans la fabrique du plan scip-java ; elle n'y figure plus qu'en commentaire, le `--targetroot` réel étant `scip-java-targetroot` dans le run : un gate littéral protège un commentaire | `minos-app/src/test/java/com/minos/packaging/M29DockerAdministrationContractTest.java#packagedWorkflowBootstrapsAndProbesEveryAdvertisedProviderOffline`, `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory.java#targetRoot` | [Proposition] Faire porter l'assertion sur le comportement (racine cible hors de l'espace de travail) plutôt que sur un littéral ([règle des gates](../../../developer/milestone-artifacts.md)) |

## Questions ouvertes

- Le statut d'index n'appelle aucune découverte (il ne peut donc pas en échouer) : la spec, qui dit « la
  découverte ne fait pas échouer la réponse », doit-elle décrire ce mécanisme plus précisément ?
