# Capacité `tests-lies-et-impact` — dossier durable

Spec de référence : [openspec/specs/tests-lies-et-impact/spec.md](../../../../openspec/specs/tests-lies-et-impact/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; vues V7 à V9 relevées au commit
`e0a1f8854` (2026-12-26) ; vues V10 à V12 relevées sur le code du changement `alleger-le-parcours-d-impact` (2026-12-30).

## Objet et périmètre

[Exigence] L'analyse d'impact (base et avancée) et la dérivation des tests liés rendent un résultat borné,
reproductible et honnête : une réponse vide ou courte n'est jamais présentée comme preuve d'absence de chemin
quand des références ne sont pas projetées. Acteurs : l'utilisateur de la CLI (`impact`, `change-impact`,
`related-tests`), un agent par MCP (`minos_impact`, `minos_change_impact`, `minos_impact_v2`,
`minos_related_tests`), l'API Java. Hors périmètre : la qualité des index SCIP produits par les providers.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3, V7 (impact de fichiers modifiés), V10 (parcours commun) |
| Séquence nominale et refus | V1 (impact de base), V6 (impact avancé), V8 (impact de fichiers modifiés), V11 (construction des chemins) |
| Activité ou décision | V4 (fichier de test), V5 (dérivation d'un test lié), V9 (origine des fichiers modifiés), V12 (choix d'un candidat) |
| Domaine | V2 |
| États | Non applicable : un rapport d'impact et une relation `RELATED_TEST` sont immuables, sans cycle de vie |
| Persistance | Non applicable : les relations dérivées sont enregistrées avec les autres relations du snapshot, sans table ni format propres |
| Packages | Couvert par [module-dependencies.md](../module-dependencies.md) : dérivation dans `minos-engine`, impact dans `minos-application` |
| Cas d'utilisation | Non applicable : trois lectures (impact d'un symbole, impact de fichiers, tests liés) pour un seul rôle (V3, V7) |
| Déploiement | Non applicable : calcul dans le processus de la surface ou de l'indexation |
| Contexte externe | Non applicable : aucun système externe ; la seule entrée est le snapshot |

### Comment une requête d'impact est-elle servie et quelles limites déclare-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'analyse d'impact déclare les
références par occurrence non projetées », « Les index d'impact sont construits une fois par vue ou par graphe
en cache »

```mermaid
sequenceDiagram
  autonumber
  participant SURF as "ImpactCommand (CLI) / MinosApplicationMcpBackend (MCP)"
  participant LQ as "LocalProjectImpactQuery"
  participant ST as "CodeKnowledgeSnapshotStore"
  participant IA as "ImpactAnalysisService"
  participant V as "SnapshotReadView"
  SURF->>LQ: analyzeImpact(projet, requête)
  LQ->>ST: loadActiveReadView(projectId)
  alt aucun snapshot actif
    ST-->>LQ: vide
    LQ-->>SURF: IllegalStateException, pas de snapshot actif
  else vue active (en cache)
    ST-->>LQ: SnapshotReadView
    LQ->>IA: analyze(vue, requête)
    alt symbole racine inconnu, externe ou généré
      IA-->>SURF: IllegalArgumentException
    else symbole racine valide
      IA->>V: incomingRelationships() (index construit une fois par vue)
      IA->>IA: baselineLimitations : 3 limites de base, + OCCURRENCE_REFERENCES_NOT_PROJECTED si occurrences résolues
      IA->>IA: traverse et rankWithinLimit : MAX_DEPTH_REACHED, MAX_RESULTS_REACHED
      IA-->>SURF: ImpactAnalysisReport (impacts, tests potentiellement impactés, limitations)
    end
  end
```

`LocalProjectImpactQuery.analyzeImpact`
(`minos-application/src/main/java/com/minos/impact/LocalProjectImpactQuery.java#analyzeImpact`) charge la vue active en
cache, qui porte l'index des arêtes entrantes construit une fois pour elle. `ImpactAnalysisService` pose les
limitations de base et ajoute `OCCURRENCE_REFERENCES_NOT_PROJECTED` dès que le snapshot contient une occurrence
de référence résolue (`minos-engine/src/main/java/com/minos/query/SnapshotCoverageLimitations.java#hasResolvedReferenceOccurrences`). L'ordre
des limitations rendues suit l'ordre de déclaration de l'énumération
(`minos-application/src/main/java/com/minos/impact/ImpactLimitation.java`). L'impact avancé
(`AdvancedImpactService`, MCP `minos_impact_v2`) appelle d'abord cette analyse de base puis ajoute seulement les
symboles absents de la base, par l'adjacence du graphe de programme en cache.

### Que contient un rapport d'impact ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Les sorties d'impact restent
additives et reproductibles », « L'impact avancé conserve la limite de l'impact de base »

```mermaid
classDiagram
  direction LR
  class ProjectImpactQuery {
    <<interface>>
    analyzeImpact(projet, requête) ImpactAnalysisReport
  }
  class LocalProjectImpactQuery
  class ImpactAnalysisService
  class AdvancedImpactService
  class ImpactAnalysisReport {
    <<record>>
    snapshotId
    rootSymbol
  }
  class ImpactedSymbol {
    <<record>>
  }
  class ImpactLimitation {
    <<enumeration>>
    OCCURRENCE_REFERENCES_NOT_PROJECTED
    MAX_DEPTH_REACHED
    MAX_RESULTS_REACHED
  }
  class SnapshotCoverageLimitations
  ProjectImpactQuery <|.. LocalProjectImpactQuery
  LocalProjectImpactQuery --> ImpactAnalysisService
  AdvancedImpactService --> ProjectImpactQuery : impact de base d'abord
  ImpactAnalysisService ..> SnapshotCoverageLimitations
  ImpactAnalysisService ..> ImpactAnalysisReport : produit
  ImpactAnalysisReport "1" *-- "0..*" ImpactedSymbol : impacts
  ImpactAnalysisReport "1" *-- "0..*" ImpactedSymbol : potentiallyImpactedTests
  ImpactAnalysisReport "1" *-- "0..*" ImpactLimitation : limitations
```

Le record `ImpactAnalysisReport` (`minos-application/src/main/java/com/minos/impact/ImpactAnalysisReport.java`)
porte la liste des impacts, celle des tests potentiellement impactés (arêtes `RELATED_TEST` heuristiques
traversées) et les limitations. L'énumération est abrégée aux trois valeurs utiles ici ; elle en compte neuf.

### Quelles parties de l'application calculent l'impact et les tests liés ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Les sorties d'impact restent
additives et reproductibles », « Un symbole de test polyglotte n'est pas un impact de production ordinaire »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["ImpactCommand, RelationshipCommand, IdeIntelligenceCommand (minos-cli)"]
    mcp["MinosApplicationMcpBackend (minos-mcp)"]
  end
  subgraph intel["Intelligence de code"]
    liq["LocalProjectImpactQuery, ImpactAnalysisService (minos-application)"]
    adv["AdvancedImpactService (minos-application)"]
    pgs["ProgramGraphService (minos-application)"]
    pqs["ProjectQueryService (minos-application)"]
    der["RelatedTestDerivationService (minos-engine)"]
  end
  subgraph prov["Providers"]
    ing["ScipIngestionAdapter (minos-provider-scip)"]
  end
  subgraph pers["Persistance et secrets"]
    store["Snapshot : symboles, occurrences, relations"]
  end
  cli --> liq
  cli --> adv
  cli --> pqs
  mcp --> liq
  mcp --> adv
  mcp --> pqs
  adv --> liq
  adv --> pgs
  ing -->|"à l'ingestion"| der
  ing -->|"relations RELATED_TEST"| store
  liq --> store
  pqs --> store
  pgs --> store
```

Les tests liés sont dérivés une fois, à l'ingestion de l'index SCIP
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapter.java`), puis lus comme toute
autre relation : une requête ne les recalcule pas. L'impact, lui, est calculé à chaque requête sur le snapshot actif. Un
changement de la règle de dérivation ne se voit donc qu'après une nouvelle indexation. L'API Java, omise, passe par les
mêmes services.

### Quand un fichier est-il classé comme fichier de test ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Les fichiers de test des
conventions polyglottes sont classés comme tests », « Un symbole de test polyglotte n'est pas un impact de production
ordinaire »

```mermaid
flowchart TD
  a(["isTestPath(fileId), casse et séparateurs normalisés"]) --> b{"nom de fichier de test ?"}
  b -->|"*.test.*, *.spec.*, *_test.go, *_test.py, *_test.cc, test_*.py"| t(["Test"])
  b -->|"non"| c{"dossier suivant ?"}
  c -->|"aucun"| p(["Production"])
  c -->|"src/main"| p
  c -->|"src/test, src/tests, src/it, src/integrationtest, src/integration-test"| t
  c -->|"__tests__, *.Tests, *.Test"| t
  c -->|"test ou tests"| d{"premier dossier, ou source hors JVM ?"}
  d -->|"oui"| t
  d -->|"non"| c
  c -->|"autre"| c
```

Le nom du fichier l'emporte sur les dossiers ; ensuite le premier dossier qui décide gagne, de la racine vers le fichier
(`minos-engine/src/main/java/com/minos/query/RelatedTestDerivationService.java#isTestPath`). Un dossier `test` profond d'une
source Java, Kotlin, Scala ou Groovy peut être un package de production : il ne suffit pas. Le mot « test » contenu dans un
nom (`contest.py`, `latest/`) ne compte jamais.

### Comment une relation de test lié est-elle dérivée et ses preuves bornées ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Les preuves d'une
relation de test lié sont bornées et l'omission est déclarée », « Sous le plafond, les sorties de tests liés sont
inchangées », « Les noms comparés par la dérivation des tests liés sont normalisés par une règle stable »

```mermaid
flowchart TD
  a(["derive(symboles, occurrences, relations)"]) --> b["Écarte les symboles externes et générés"]
  b --> c["Ancres de test par fichier : types, sinon fonctions, sinon OTHER"]
  c --> n["Nom normalisé égal : NAMING_CONVENTION 0,55"]
  c --> o["Occurrence résolue, ancre unique : DIRECT_REFERENCE 0,65"]
  c --> r["Relation FACTUAL : DIRECT_CALL 0,80 ou DIRECT_REFERENCE 0,65"]
  n --> k["Candidat (test, production)"]
  o --> k
  r --> k
  k --> x["Contexte : TEST_LOCATION 0,10, PACKAGE_PROXIMITY 0,20"]
  x --> m{"plus de 5 emplacements pour un type de preuve ?"}
  m -->|"oui"| s["5 premiers gardés + une preuve de synthèse sans emplacement"]
  m -->|"non"| f{"référence ou appel direct ?"}
  s --> f
  f -->|"oui"| d1(["RELATED_TEST : DERIVED, RESOLVED"])
  f -->|"non"| d2(["RELATED_TEST : HEURISTIC"])
```

Le contexte seul ne crée jamais de candidat : il s'ajoute à un nom, une occurrence ou une relation. Le plafond
(`MAX_LOCATIONS_PER_EVIDENCE_TYPE`) ne change ni les paires ni la confiance, car le poids d'un type est un maximum. Les noms
sont comparés en minuscules `Locale.ROOT`, sans caractère hors `a-z0-9` ; un nom devenu vide ne lie rien
(`minos-engine/src/main/java/com/minos/query/RelatedTestDerivationService.java#derive`).

### Qu'ajoute l'impact avancé à l'impact de base ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'impact avancé conserve la limite de
l'impact de base », « Les index d'impact sont construits une fois par vue ou par graphe en cache »

```mermaid
sequenceDiagram
  autonumber
  participant M as "MinosApplicationMcpBackend / IdeIntelligenceCommand"
  participant A as "AdvancedImpactService"
  participant B as "ProjectImpactQuery"
  participant G as "ProgramGraphService"
  M->>A: analyze(projet, requête)
  A->>B: analyzeImpact(projet, requête)
  alt pas de snapshot actif ou symbole racine invalide
    B-->>M: IllegalStateException ou UsageException
  else impact de base rendu
    B-->>A: ImpactAnalysisReport
    A->>G: impactGraph(projet)
    G-->>A: graphe et adjacence, construite une fois par graphe en cache
    loop tant que la file et les bornes le permettent
      A->>A: suit l'adjacence, garde les symboles absents de la base
      opt nœud déjà visité
        A->>A: CYCLE_OBSERVED
      end
    end
    A->>A: limitations du parcours : MAX_DEPTH_REACHED, MAX_RESULTS_REACHED
    A-->>M: AdvancedImpactReport (baseline, advancedAdded, limitations)
  end
```

Le rapport de base est rendu tel quel dans `baseline`, avec ses propres limitations ; `advancedAdded` ne contient que des
symboles que la base n'a pas trouvés
(`minos-application/src/main/java/com/minos/program/analysis/AdvancedImpactService.java`). `DYNAMIC_DISPATCH_NOT_PROVEN` et
`RUNTIME_CONFIGURATION_NOT_PROVEN` sont toujours déclarées.

### Quelles parties l'impact de fichiers modifiés assemble-t-il ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'impact d'un ensemble de
fichiers agrège leurs symboles »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["ChangeImpactCommand (minos-cli)"]
    mcp["MinosApplicationMcpBackend (minos-mcp)"]
  end
  subgraph intel["Intelligence de code (minos-application)"]
    ren["ChangeImpactResultRenderer"]
    chg["ChangeImpactService"]
    port["ChangedFilesSource (port)"]
    ana["ImpactAnalysisService"]
    fresh["SnapshotFreshnessService"]
  end
  subgraph pers["Persistance et secrets"]
    store["Snapshot actif : symboles, relations"]
    ref["Empreinte de référence du snapshot"]
  end
  tree["Fichiers du projet"]
  cli --> chg
  mcp --> chg
  cli --> ren
  mcp --> ren
  chg --> ana
  chg --> store
  ana --> store
  chg -->|"sans liste"| port
  fresh -.->|"réalise"| port
  fresh --> ref
  fresh -->|"lit et hache"| tree
```

Les deux surfaces appellent la même requête et le même rendu : leur JSON est identique
(`minos-app/src/test/java/com/minos/app/impact/ChangeImpactSurfacesTest.java#bothSurfacesGiveTheSameAnswer`). Avec une liste,
aucun fichier du projet n'est lu : un chemin reçu est une clé du snapshot. `MinosApplication` câble le port sur la comparaison
qui sert aussi `minos_snapshot_freshness`.

### Dans quel ordre l'impact de fichiers modifiés est-il calculé, et quand est-il refusé ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « L'impact d'un ensemble de fichiers agrège
leurs symboles », « Sans liste, l'impact porte sur les fichiers changés depuis l'indexation », « L'impact d'un ensemble de
fichiers est borné et déclare sa granularité »

```mermaid
sequenceDiagram
  autonumber
  participant S as "ChangeImpactCommand / MinosApplicationMcpBackend"
  participant C as "ChangeImpactService"
  participant F as "ChangedFilesSource"
  participant V as "SnapshotReadView"
  participant I as "ImpactAnalysisService"
  S->>S: ChangeImpactRequest : liste vide, plus de 500 fichiers ou borne invalide, erreur d'usage
  S->>C: analyzeChangeImpact(projet, requête)
  C->>V: vue du snapshot actif, lue une seule fois
  opt sans liste
    C->>F: changedSince(projet, snapshot de cette vue)
    alt rien à comparer
      F-->>S: ChangedFilesUnavailableException, la surface demande la liste
    else arbre comparé
      F-->>C: fichiers indexés changés, fichiers ajoutés
    end
  end
  C->>V: symboles non externes des fichiers, 1000 au plus
  C->>I: analyzeRoots(racines, profondeur, limite)
  I-->>C: impactés hors racines, limitations
  C->>V: relations RELATED_TEST entrantes des racines
  C-->>S: ChangeImpactReport
```

Un seul parcours part de toutes les racines : un symbole atteint depuis plusieurs d'entre elles garde son meilleur chemin
(`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java#analyzeRoots`). Un test lié à plusieurs racines
est rendu une fois, avec sa relation la mieux prouvée. `truncated` vaut vrai dès qu'une borne coupe la réponse, et
`limitations` nomme laquelle.

### D'où viennent les fichiers modifiés, et que devient un fichier inconnu du snapshot ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Sans liste, l'impact porte
sur les fichiers changés depuis l'indexation », « L'impact d'un ensemble de fichiers est borné et déclare sa granularité »

```mermaid
flowchart TD
  a(["Demande d'impact"]) --> b{"liste de fichiers donnée ?"}
  b -->|"oui"| g["FILES_GIVEN : chemins tels quels, triés, sans doublon"]
  b -->|"non"| r{"empreinte du snapshot actif et racine lisibles ?"}
  r -->|"non"| x(["Refus : demander la liste"])
  r -->|"oui"| c["CHANGED_SINCE_INDEX : modifiés et supprimés, puis ajoutés"]
  c --> m{"plus de 500 fichiers ?"}
  m -->|"oui"| k["500 premiers, MAX_CHANGED_FILES_REACHED"]
  m -->|"non"| q
  k --> q
  g --> q{"symbole non externe du snapshot dans ce fichier ?"}
  q -->|"oui"| s["tous ses symboles sont des racines"]
  q -->|"non"| w["filesWithoutSymbols"]
  s --> z(["Parcours et tests liés"])
  w --> z
```

Un fichier ajouté depuis l'indexation, un chemin hors du projet et un chemin écrit autrement suivent la même voie : aucun
n'est ouvert, tous sont listés
(`minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#anIdentifierOutsideTheRootMatchesNothing`). Le
snapshot ne dit pas à quelle déclaration appartient une ligne : tout le fichier est pris, ce que chaque réponse déclare
(`minos-application/src/main/java/com/minos/impact/ChangeImpactLimitation.java`).

### Qui profite d'un parcours moins coûteux ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Le chemin d'un symbole
impacté n'est construit que s'il est rendu »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["minos impact, minos change-impact, minos ide impact-v2"]
    mcp["minos_impact, minos_impact_v2, minos_change_impact"]
  end
  subgraph intel["Intelligence de code : minos-application"]
    query["LocalProjectImpactQuery"]
    change["ChangeImpactService"]
    adv["AdvancedImpactService"]
    service["ImpactAnalysisService"]
  end
  subgraph pers["Persistance : minos-engine"]
    edges["IncomingRelationships"]
  end
  cli --> query
  cli --> change
  cli --> adv
  mcp --> query
  mcp --> change
  mcp --> adv
  adv --> query
  query --> service
  change --> service
  service --> edges
```

Toutes les voies d'impact passent par le même parcours, d'un symbole
(`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java#analyze`) ou de plusieurs racines
(`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java#analyzeRoots`). L'API Java, omise, suit la voie de
`LocalProjectImpactQuery`.

### À quel moment un chemin est-il construit ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Le chemin d'un symbole
impacté n'est construit que s'il est rendu »

```mermaid
sequenceDiagram
  autonumber
  actor U as Appelant
  participant Q as LocalProjectImpactQuery
  participant S as ImpactAnalysisService
  participant E as IncomingRelationships
  U->>Q: analyzeImpact(projet, symbole, profondeur, limite)
  Q->>S: analyze(vue, requête)
  alt racine inconnue, externe ou générée
    S-->>Q: UsageException
    Q-->>U: erreur d'usage, aucun parcours
  else racine locale
    loop chaque candidat retiré de la file
      S->>E: incoming(symbole)
      E-->>S: relations entrantes
      S->>S: candidats liés à leur parent, sans chemin
    end
    S->>S: rankWithinLimit
    S->>S: chemin de chaque symbole ou test rendu
    S-->>Q: ImpactAnalysisReport
    Q-->>U: ImpactAnalysisReport
  end
```

Le chemin naît après la coupe (`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java#pathOf`) : la limite de
résultats borne le nombre de chemins construits, pas le parcours, qui reste complet pour que les limitations soient exactes.

### Que devient un candidat atteint par une relation ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le chemin d'un symbole
impacté n'est construit que s'il est rendu »

```mermaid
flowchart TD
  debut(["relation entrante suivie"]) --> lien["Candidat : parent, relation, profondeur, confiance"]
  lien --> connu{"symbole déjà atteint ?"}
  connu -->|"non"| garde["Retenu et mis en file"]
  connu -->|"oui"| prof{"profondeur ou confiance différente ?"}
  prof -->|"oui, meilleur"| garde
  prof -->|"oui, moins bon"| rejet(["Écarté, aucun chemin construit"])
  prof -->|"non"| ids["Comparer les identifiants de relation, de la racine vers la feuille"]
  ids -->|"meilleur"| garde
  ids -->|"égal ou moins bon"| rejet
  garde --> rendu{"rendu dans la limite ?"}
  rendu -->|"non"| fin(["Aucun chemin construit"])
  rendu -->|"oui"| chemin(["Chemin reconstruit par les parents"])
```

La comparaison par identifiants (`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java#comparePaths`) ne sert
qu'entre candidats de même profondeur, 32 au plus. Un candidat n'est développé qu'une fois son
meilleur chemin connu : son lien vers le parent ne change plus. Un candidat atteint par `RELATED_TEST` passe la même
comparaison une seconde fois, parmi les seuls chemins de test du symbole : il peut donc être rendu comme test sans être le meilleur chemin.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| L'analyse d'impact déclare les références par occurrence non projetées | 3/4 (parité Windows/Linux de l'ordre non testée) | V1 | `minos-application/src/test/java/com/minos/impact/ImpactAnalysisServiceTest.java#declaresOccurrenceReferencesNotProjectedEvenWhenNoImpactIsFound`, `minos-application/src/test/java/com/minos/impact/ImpactAnalysisServiceTest.java#doesNotDeclareOccurrenceReferencesWithoutResolvedReferenceOccurrences`, `minos-app/src/test/java/com/minos/app/impact/ImpactAnalysisRealFixtureTest.java#replaysVersionedTypeScriptMultiModuleImpactGraph`, `minos-app/src/test/resources/characterization/cli-json.golden` | couverte |
| L'impact avancé conserve la limite de l'impact de base | 1/1 | V1, V2, V6 | `minos-bootstrap/src/test/java/com/minos/bootstrap/program/analysis/ProgramGraphAnalysisTest.java#impactV2KeepsTheBaselineOccurrenceReferenceLimitation` | couverte |
| Les sorties d'impact restent additives et reproductibles | 1/1 sur l'hôte qui exécute les goldens (comparaison inter-OS non prouvée) | V2, V3 | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#mcpEveryToolOutputIsUnchanged` | partielle |
| Les fichiers de test des conventions polyglottes sont classés comme tests | 4/4 | V4 | `minos-engine/src/test/java/com/minos/query/RelatedTestHeuristicsTest.java#theProjectTestConventionsAreTestPaths`, `minos-engine/src/test/java/com/minos/query/RelatedTestHeuristicsTest.java#aDirectoryThatMerelyContainsTheWordTestIsNotATestPath` | couverte |
| Un symbole de test polyglotte n'est pas un impact de production ordinaire | 1/2 (relation obtenue par occurrence, pas par nommage seul) | V3, V4 | `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#recognisesAGoTestFileByItsSuffixConvention`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#doesNotTreatAGoFileThatMerelyEndsWithTheWordTestAsATest` | partielle |
| Les index d'impact sont construits une fois par vue ou par graphe en cache | 4/4 | V1, V6 | `minos-application/src/test/java/com/minos/impact/ImpactIndexReuseTest.java#twoAnalysesOnTheSameViewBuildTheIncomingIndexOnce`, `minos-application/src/test/java/com/minos/impact/ImpactIndexReuseTest.java#simultaneousFirstAnalysesAllRenderTheExpectedReport`, `minos-application/src/test/java/com/minos/program/analysis/AdvancedImpactAdjacencyReuseTest.java#twoAdvancedImpactsOnTheSameCachedGraphBuildTheAdjacencyOnce` | couverte |
| Les preuves d'une relation de test lié sont bornées et l'omission est déclarée | 3/3 | V5 | `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#keepsFirstLocationsUpToTheCapAndDeclaresTheOmittedCount`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#capChangesNeitherPairsNorConfidencesNorOrder`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#keepsTheSameLocationsWhateverTheOccurrenceOrder` | couverte |
| Sous le plafond, les sorties de tests liés sont inchangées | 3/3 (format de snapshot vérifié en lecture seulement) | V5 | `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#keepsExactlyCapLocationsWithoutSummary`, `minos-storage/src/test/java/com/minos/storage/codec/SnapshotCodecV3Test.java#readsBackEveryEvidenceOfARelatedTestBeyondTheDerivationCap` | couverte |
| Les noms comparés par la dérivation des tests liés sont normalisés par une règle stable | 5/5 | V5 | `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#linksAMixedCaseProductionNameWithASeparatorByNamingConvention`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#keepsANonAsciiCharacterWhoseRootLowerCaseIsAsciiLetter`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#normalisesNamesIndependentlyOfTheHostDefaultLocale`, `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#createsNoNamingLinkWhenNoAsciiLetterOrDigitRemains` (« Sorties inchangées » : les autres tests de la classe, inchangés) | couverte |
| L'impact d'un ensemble de fichiers agrège leurs symboles | 5/5 | V7, V8 | `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#theSymbolsOfAChangedFileAreTheRootsAndNeverImpacted`, `minos-app/src/test/java/com/minos/app/impact/ChangeImpactSurfacesTest.java#aChangedFileReachesItsDependentsAndItsTestsButNeverItself`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#aTestOfTwoChangedFilesIsNamedOnceWithItsStrongestProof`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#aFileUnknownToTheSnapshotIsListedAndTheOthersAreAnalyzed`, `minos-app/src/test/java/com/minos/app/impact/ChangeImpactSurfacesTest.java#bothSurfacesGiveTheSameAnswer`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#everyAnswerKeepsTheLimitationsOfTheImpactAndDeclaresItsGranularity` | couverte |
| Sans liste, l'impact porte sur les fichiers changés depuis l'indexation | 3/3 | V8, V9 | `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#theChangedFilesTellTheIndexedOnesFromTheAddedOnes`, `minos-app/src/test/java/com/minos/app/impact/ChangeImpactSurfacesTest.java#withoutAListTheCommandAnalyzesTheFilesChangedOnTheDisk`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#anUnchangedTreeHasNoChangedFile`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#theChangesOfASnapshotWithoutAReadableReferenceAreUnavailable`, `minos-app/src/test/java/com/minos/app/impact/ChangeImpactSurfacesTest.java#withoutAReferenceBothSurfacesAskForTheFiles` | couverte |
| L'impact d'un ensemble de fichiers est borné et déclare sa granularité | 5/5 | V8, V9 | `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#fiveHundredFilesAreAcceptedAndOneMoreIsAUsageError`, `minos-cli/src/test/java/com/minos/cli/command/ChangeImpactCommandTest.java#fiveHundredFilesAreAcceptedAndOneMoreIsAUsageError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpChangeImpactTest.java#aListOutsideItsBoundsIsAnArgumentError`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#theRootsBeyondTheBoundAreCutAndDeclared`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#oneThousandRootsAreNotACut`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#everyAnswerKeepsTheLimitationsOfTheImpactAndDeclaresItsGranularity`, `minos-application/src/test/java/com/minos/impact/ChangeImpactServiceTest.java#anIdentifierOutsideTheRootMatchesNothing`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpChangeImpactTest.java#theGivenFilesAreAnalyzed`, `minos-cli/src/test/java/com/minos/cli/command/ChangeImpactCommandTest.java#anotherFailureKeepsItsOwnMessageWithoutAPath` | couverte |
| Le chemin d'un symbole impacté n'est construit que s'il est rendu | 5/5 (rapports de référence sous Linux : job `Verify`) | V10, V11, V12 | `minos-application/src/test/java/com/minos/impact/ImpactPathConstructionTest.java#aLowResultLimitBuildsOnlyTheRenderedPaths`, `minos-application/src/test/java/com/minos/impact/ImpactPathConstructionTest.java#renderingEveryResultBuildsFewerPathsThanRelationshipsFollowed`, `minos-application/src/test/java/com/minos/impact/ImpactPathConstructionTest.java#severalRootsBuildOnlyTheRenderedPaths`, `minos-application/src/test/java/com/minos/impact/ImpactPathConstructionTest.java#equalPathsAreOrderedByTheirRelationshipIdentifiersFromTheRoot`, `minos-application/src/test/java/com/minos/impact/ImpactPathConstructionTest.java#generatedGraphsAnswerLikeTheTraversalThatBuildsEveryPath`, `minos-application/src/test/java/com/minos/impact/ImpactReferenceReportsTest.java#snapshotPathRendersTheReference` | couverte |

Aucun gate `scripts/**/check-*.py` ne garde cette capacité.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le scénario parle d'une occurrence « visant ce symbole » ; le code déclare la limitation dès qu'une occurrence résolue existe dans le snapshot (conforme au texte de l'exigence, plus large que le scénario) | `minos-engine/src/main/java/com/minos/query/SnapshotCoverageLimitations.java#hasResolvedReferenceOccurrences` | [Question] Préciser le scénario ou l'exigence |
| E2 | Le scénario Go demande une relation « par convention de nommage » ; le test l'obtient par une occurrence de référence | `minos-engine/src/test/java/com/minos/query/RelatedTestDerivationServiceTest.java#recognisesAGoTestFileByItsSuffixConvention` | [Proposition] Test complémentaire sans occurrence |
| E4 | Une requête de tests liés ne déclare jamais `OCCURRENCE_REFERENCES_NOT_PROJECTED` : un résultat vide n'annonce aucune limite, en tension avec le Purpose de la spec | `minos-engine/src/main/java/com/minos/query/SnapshotCoverageLimitations.java#relationshipLimitations` | [Question] Décision métier : faut-il une limite déclarée pour les tests liés ? |

## Questions ouvertes

- La reproductibilité « identique sous Windows et sous Linux » repose sur l'exécution des goldens par les deux
  jobs `Verify` ; aucun test ne compare les deux sorties entre elles.
