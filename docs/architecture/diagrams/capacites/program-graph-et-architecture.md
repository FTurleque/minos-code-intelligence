# Capacité `program-graph-et-architecture` — dossier durable

Spec de référence : [openspec/specs/program-graph-et-architecture/spec.md](../../../../openspec/specs/program-graph-et-architecture/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ; vues V8 à V10
relevées au commit `47f7c05b4` (2026-12-26) ; V7 revue, V11 et V12 relevées le 2026-12-27 ; V13 relevée sur la
base `2ec445117` (2026-12-29) ; V14 à V17 relevées sur la base `9a8253ac2` (2026-12-30).

## Objet et périmètre

[Exigence] Les vues d'architecture, les requêtes de relations et le graphe de programme déclarent ce qu'ils ne
couvrent pas (références par occurrence non agrégées, absence de relations d'appel, graphe construit sans
empreinte exacte, règles de sécurité fournies par le dépôt analysé), refusent explicitement un filtre par module
inapplicable, servent le graphe depuis un cache borné dans le temps et échappent leurs sorties Mermaid. Le graphe de
modules se compare aux règles d'un fichier de l'opérateur, sans que l'absence de violation vaille preuve. Une page de santé réunit
ces faits, l'activité Git par module et la fraîcheur de l'index, sans note ni verdict. Acteurs :
l'utilisateur de la CLI (`architecture`, `architecture-check`, `health`, `ide program-graph`, `impact-v2`, `security-paths`), un agent par MCP
(`minos_architecture`, `minos_architecture_graph`, `minos_program_graph`, `minos_security_paths`), l'API Java.
Hors périmètre : la précision des providers de graphe eux-mêmes.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3, V8 (règles d'architecture), V11 (attribution du module), V14 (page de santé) |
| Séquence nominale et refus | V1, V9 (règles d'architecture), V12 (import SCIP), V15 (page de santé) |
| Activité ou décision | V4 (limites et filtre par module), V6 (chemins de sécurité), V7 (attribution du module), V13 (dépendances d'un cycle) |
| Domaine | V2 (architecture), V5 (graphe de programme), V10 (règles et violations), V16 (page de santé) |
| États | Non applicable : graphes et vues d'architecture sont des records immuables ; une entrée de cache est remplacée, jamais modifiée (V1) |
| Persistance | Non applicable : graphe et vue sont calculés depuis le snapshot actif et gardés en mémoire ; la capacité n'écrit aucune table |
| Packages | Couvert par [module-dependencies.md](../module-dependencies.md) : modèle dans `minos-domain`, règles dans `minos-engine`, services dans `minos-application` |
| Cas d'utilisation | V17 (page de santé) ; les autres lectures sont offertes à un seul rôle de lecteur (V3) |
| Déploiement | Non applicable : calcul dans le processus de la surface appelante, sans service propre |
| Contexte externe | Non applicable : aucun système externe ; les entrées sont le snapshot et les sources locales |

### Comment un graphe de programme est-il servi, depuis le cache ou reconstruit ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un graphe de programme servi
par le cache ne relit pas les sources dans le délai », « Une source modifiée est prise en compte au plus tard
après le délai », « Un graphe construit sans empreinte exacte est déclaré », « Les règles de sécurité fournies par
le dépôt analysé sont déclarées »

```mermaid
sequenceDiagram
  autonumber
  participant SURF as "MinosApplicationMcpBackend / IdeIntelligenceCommand"
  participant PG as "ProgramGraphService"
  participant C as "WeightedLruCache"
  participant J as "FingerprintConstrainedJavaProgramGraphProvider"
  participant M as "SourceStateKeyMemo"
  SURF->>PG: getGraph(projet, maxNodes, maxEdges)
  PG->>PG: resolve, loadActiveKnowledge
  alt aucun snapshot actif
    PG-->>SURF: IllegalStateException
  end
  PG->>J: clé du provider
  alt empreinte exacte dans le snapshot
    J-->>PG: clé = empreinte, aucune source lue
  else sans empreinte exacte
    J->>M: clé d'état des sources (gardée 5 s, horloge monotone)
    M-->>J: clé réutilisée ou recalculée
  end
  PG->>C: lecture (projet, snapshot, clé, budget)
  alt entrée en cache
    C-->>PG: graphe
  else absent
    PG->>J: analyze (verrou par projet, double vérification)
    J-->>PG: fragment, limitations (source divergente, règles du dépôt)
    PG->>C: put, entrées remplacées retirées
  end
  PG-->>SURF: graphe borné + limitations (dont l'absence d'empreinte exacte)
```

`ProgramGraphService.entry`
(`minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java#entry`) sert le graphe
depuis un cache pondéré dont la clé contient l'état des sources. Sans empreinte exacte, cet état est recalculé au
plus toutes les cinq secondes (`SOURCE_STATE_REUSE_SECONDS`) : une source modifiée
est vue au plus tard après ce délai, et le graphe porte la limitation qui le dit. Avec une empreinte exacte, une
source divergente produit un fragment dégradé qui le déclare (écart E2).

### Quels types portent une vue d'architecture ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « L'architecture déclare les
références par occurrence non agrégées », « Une requête de graphe d'architecture avec module découvre le dépôt une
seule fois », « Les libellés Mermaid du graphe d'architecture échappent les chevrons »

```mermaid
classDiagram
  direction LR
  class ProjectArchitectureQuery {
    <<interface>>
    getArchitectureIntelligenceForModule()
  }
  class LocalProjectArchitectureQuery
  class ArchitectureIntelligenceService
  class ArchitectureDependencyService
  class ArchitectureIntelligenceView {
    <<record>>
  }
  class ArchitectureModuleSelection {
    <<record>>
  }
  class ArchitectureDependencyGraph {
    <<record>>
  }
  class ArchitectureResultRenderer
  class SnapshotCoverageLimitations
  ProjectArchitectureQuery <|.. LocalProjectArchitectureQuery
  LocalProjectArchitectureQuery --> ArchitectureIntelligenceService : compose
  LocalProjectArchitectureQuery --> ArchitectureDependencyService
  ArchitectureDependencyService ..> SnapshotCoverageLimitations
  ArchitectureDependencyService ..> ArchitectureDependencyGraph : produit
  ArchitectureIntelligenceService ..> ArchitectureIntelligenceView : produit
  LocalProjectArchitectureQuery ..> ArchitectureModuleSelection : avec module
  ArchitectureModuleSelection *-- "1" ArchitectureIntelligenceView : view
  ArchitectureIntelligenceView *-- "1" ArchitectureDependencyGraph : dependencies
  ArchitectureResultRenderer ..> ArchitectureIntelligenceView : JSON, texte, Mermaid, DOT
```

`LocalProjectArchitectureQuery.getArchitectureIntelligenceForModule`
(`minos-application/src/main/java/com/minos/architecture/LocalProjectArchitectureQuery.java#getArchitectureIntelligenceForModule`) charge le
snapshot et découvre le dépôt une seule fois par requête ; il appelle ses six services de calcul, dont deux sont
montrés, et `ArchitectureIntelligenceService` compose leurs résultats. `ArchitectureDependencyService` pose la limitation des
références par occurrence ; `ArchitectureResultRenderer` la rend comme dernière clé JSON, comme ligne de texte ou
comme commentaire Mermaid ou DOT, en interdisant qu'un nom issu de la vue ouvre une directive Mermaid (`%%{`).

Le cache des graphes et celui des empreintes du provider Java gardent au plus le plus petit de leur plafond configuré
et de leur part du tas (`HeapShare` : 2 % et 1 %) ; un graphe plus lourd n'est pas gardé et la requête rend le même
graphe (ADR DATA-0085, point 19).

### Quelles parties de l'application produisent et servent ces vues ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'architecture déclare les
références par occurrence non agrégées », « Les requêtes d'appelants et d'appelés déclarent l'absence de relations
d'appel », « L'indexation autonome renseigne le module de chaque symbole local »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["ArchitectureCommand, RelationshipCommand, IdeIntelligenceCommand (minos-cli)"]
    mcp["MinosApplicationMcpBackend (minos-mcp)"]
  end
  subgraph intel["Intelligence de code"]
    arch["LocalProjectArchitectureQuery (minos-application)"]
    rel["ProjectQueryService (minos-application)"]
    pgs["ProgramGraphService (minos-application)"]
    sec["SecurityAnalysisService (minos-application)"]
    prov["ProgramGraphProvider : réalisations"]
  end
  subgraph deco["Découverte et indexation"]
    rule["ModuleAssignmentRule (minos-engine)"]
  end
  subgraph pers["Persistance et secrets"]
    store["CodeKnowledgeSnapshotStore : snapshot actif"]
  end
  comp["Composition et frontières : DefaultMinosApplicationComposer"]
  cli --> arch
  cli --> rel
  cli --> pgs
  mcp --> arch
  mcp --> rel
  mcp --> pgs
  sec --> pgs
  mcp --> sec
  cli --> sec
  pgs --> prov
  arch --> rule
  arch --> store
  rel --> store
  pgs --> store
  comp -. "fournit la liste" .-> prov
```

Toutes les requêtes lisent le snapshot actif ; aucune ne lance un provider d'indexation. `ProgramGraphService` ne connaît
que l'interface `ProgramGraphProvider` ; la liste des réalisations vient de `DefaultMinosApplicationComposer`
(`minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java#programGraphProviders`).
`LocalProjectArchitectureQuery` emploie `ModuleAssignmentRule` par `ArchitectureModuleResolver` : c'est la même règle que
l'indexation. L'API Java, omise ici, passe par les mêmes services.

### Quand une requête déclare-t-elle une limite ou refuse-t-elle le filtre par module ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Les requêtes
d'appelants et d'appelés déclarent l'absence de relations d'appel », « Les requêtes de dépendances déclarent les références
par occurrence non projetées », « Le filtre par module refuse explicitement un snapshot sans module »

```mermaid
flowchart TD
  a(["Requête sur le snapshot actif"]) --> k{"recherche de symboles ou relation ?"}
  k -->|"symboles"| m{"moduleId demandé ?"}
  m -->|"non"| ok["Résultats"]
  m -->|"oui"| s{"lacksModuleAttribution ?"}
  s -->|"oui"| ref["UsageException, message sans chemin"]
  s -->|"non"| flt["Résultats du module, liste vide si inconnu"]
  k -->|"relation"| t{"RelationshipKind ?"}
  t -->|"CALLS"| c{"au moins une relation CALLS ?"}
  c -->|"non"| l1["CALL_RELATIONS_NOT_PRODUCED"]
  c -->|"oui"| ok
  t -->|"DEPENDS_ON"| o{"occurrence résolue autre qu'une définition ?"}
  o -->|"oui"| l2["OCCURRENCE_REFERENCES_NOT_PROJECTED"]
  o -->|"non"| ok
  t -->|"IMPLEMENTS, RELATED_TEST"| ok
```

Le filtre est gardé par `ModuleFilterGuard.require`, commun à `SymbolQueryService` et `CodeSearchService`. Les limites
viennent de
`minos-engine/src/main/java/com/minos/query/SnapshotCoverageLimitations.java#relationshipLimitations` : elles portent sur
le snapshot entier et accompagnent les résultats, sans les retirer. Un refus est réservé au filtre qui ne peut pas
s'appliquer.

### Quels types portent un graphe de programme ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Un graphe construit sans empreinte exacte
est déclaré », « Une source modifiée est prise en compte au plus tard après le délai »

```mermaid
classDiagram
  direction LR
  class ProgramGraph {
    <<record>>
    +String projectId
    +String snapshotId
    +capabilities
    +limitations
  }
  class ProgramGraphNode {
    <<record>>
    +String id
    +String symbolId
    +ProgramNodeKind kind
    +InformationNature nature
    +Double confidence
  }
  class ProgramGraphEdge {
    <<record>>
    +String sourceNodeId
    +String targetNodeId
    +ProgramEdgeKind kind
    +InformationNature nature
  }
  class ProgramGraphProvider {
    <<interface>>
    +cacheKey()
    +resolveCacheKey()
    +analyze()
  }
  class ProgramGraphService
  class ProgramGraphComposer
  class RelationshipProgramGraphProvider
  class FingerprintConstrainedJavaProgramGraphProvider
  class JavaSourceProgramGraphProvider
  class FileProgramGraphProvider
  ProgramGraph *-- "0..*" ProgramGraphNode : nodes
  ProgramGraph *-- "0..*" ProgramGraphEdge : edges
  ProgramGraphService --> "1..*" ProgramGraphProvider : providers
  ProgramGraphService ..> ProgramGraphComposer : fusionne les fragments
  ProgramGraphComposer ..> ProgramGraph : produit
  ProgramGraphProvider <|.. RelationshipProgramGraphProvider
  ProgramGraphProvider <|.. FingerprintConstrainedJavaProgramGraphProvider
  ProgramGraphProvider <|.. JavaSourceProgramGraphProvider
  ProgramGraphProvider <|.. FileProgramGraphProvider
  FingerprintConstrainedJavaProgramGraphProvider --> JavaSourceProgramGraphProvider : delegate
```

Le modèle est dans `minos-domain` (package `com.minos.program`), les providers dans `minos-application`. Un graphe refuse
une arête dont un nœud est inconnu, et un fait non `FACTUAL` exige une confiance et une preuve. Avec une empreinte exacte,
`FingerprintConstrainedJavaProgramGraphProvider` compare les sources avant de déléguer ; une divergence donne un fragment
Java vide avec sa limitation. `FileProgramGraphProvider` lit un graphe fourni à côté du projet.

### Comment un chemin de sécurité est-il trouvé, marqué et borné ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un chemin assaini reste
rapporté et marqué », « Les règles de sécurité fournies par le dépôt analysé sont déclarées »

```mermaid
flowchart TD
  a(["SecurityAnalysisService.analyze"]) --> b["fullGraph : nœuds, arêtes, limitations du graphe"]
  b --> c["+ PATH_SEARCH_BOUNDED, ABSENCE_OF_PATH_IS_NOT_PROOF_OF_SAFETY"]
  c --> d{"au moins une source et un puits ?"}
  d -->|"non"| e["SECURITY_SOURCE_OR_SINK_ANNOTATIONS_UNAVAILABLE, aucun chemin"]
  d -->|"oui"| f["Parcours en largeur depuis chaque source"]
  f --> g{"nœud suivant ?"}
  g -->|"déjà sur le chemin"| h["CYCLE_OBSERVED, arête ignorée"]
  g -->|"SANITIZER"| i["ajouté à sanitizerNodeIds, parcours poursuivi"]
  g -->|"SINK"| j["SecurityPath, sanitizedPathObserved si assainisseur traversé"]
  g -->|"aucun, ou maxDepth ou maxResults"| k(["SecurityReport, limite déclarée"])
  h --> f
  i --> f
  j --> f
  e --> k
```

Un assainisseur ne retire jamais un chemin : il le marque
(`minos-application/src/main/java/com/minos/program/analysis/SecurityAnalysisService.java#traverseSource`). Les bornes
atteintes ajoutent `MAX_DEPTH_REACHED` ou `MAX_RESULTS_REACHED`. La limitation
`SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY` arrive avec celles du graphe, quand le dépôt analysé fournit ses propres
règles.

### Comment un symbole reçoit-il son module avant sa publication ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « L'indexation autonome
renseigne le module de chaque symbole local »

```mermaid
flowchart TD
  a(["Symbole normalisé, avant publication"]) --> b{"externe, ou module déjà connu ?"}
  b -->|"oui"| k["Symbole inchangé"]
  b -->|"non"| c{"règle vide ?"}
  c -->|"oui"| k
  c -->|"non"| d{"chemin relatif sûr ?"}
  d -->|"non"| k
  d -->|"oui"| e{"racine de sources qui préfixe le fichier ?"}
  e -->|"oui"| f["module de la plus longue racine de sources"]
  e -->|"non"| g{"dossier de module qui préfixe le fichier ?"}
  g -->|"oui"| h["module du plus long dossier"]
  g -->|"non"| k
  f --> z(["moduleId = module: + empreinte SHA-256"])
  h --> z
```

`IndexingLifecycleService` et, pour un import explicite, `LocalProjectOperations` construisent la règle depuis la découverte ;
`minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporter.java#withModule` l'applique
avant l'écriture du snapshot. Les séparateurs Windows et POSIX donnent le même identifiant. Un symbole sans module n'est
pas une erreur : c'est ce que `lacksModuleAttribution` constate quand aucun symbole n'en porte (V4).

### Qui calcule le graphe de modules, et qui le juge ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Une dépendance interdite
entre modules est rapportée comme violation », « Un cycle entre modules est rapporté quand la règle le demande »

```mermaid
flowchart LR
  op(["Fichier de règles de l'opérateur"])
  subgraph surf["Surfaces et contrats"]
    view["ArchitectureCommand (minos-cli)"]
    chk["ArchitectureCheckCommand (minos-cli)"]
  end
  subgraph intel["Intelligence de code (minos-application)"]
    read["ArchitectureRulesReader"]
    query["LocalProjectArchitectureQuery"]
    dep["ArchitectureDependencyService"]
    judge["ArchitectureRuleChecker"]
    cyc["ModuleCycles"]
    ren["ArchitectureCheckResultRenderer"]
  end
  subgraph pers["Persistance et secrets"]
    store["Snapshot actif"]
  end
  op --> read
  chk --> read
  chk --> query
  chk --> ren
  view --> query
  query --> dep
  query --> store
  query --> judge
  judge --> cyc
```

Le vérificateur ne dérive aucune dépendance : il juge les arêtes que `minos architecture` rend
(`minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java#check`). Le fichier vient de la ligne de
commande ; aucun n'est cherché dans le dépôt analysé
(`minos-application/src/test/java/com/minos/architecture/ProjectArchitectureCheckTest.java#aFileOfTheRepositoryNamedLikeRulesChangesNothing`).

### Dans quel ordre les règles et le graphe sont-ils lus, et où tombent les refus ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un fichier de règles d'architecture
invalide est refusé avant toute analyse », « Une vérification sans violation ne prouve pas la conformité »

```mermaid
sequenceDiagram
  autonumber
  actor U as Opérateur ou script
  participant C as "ArchitectureCheckCommand"
  participant R as "ArchitectureRulesReader"
  participant Q as "LocalProjectArchitectureQuery"
  participant V as "ArchitectureRuleChecker"
  U->>C: projet, --rules fichier
  alt --rules absent
    C-->>U: erreur d'usage, code 2
  else
    C->>R: read(fichier)
    alt illisible, trop grand, mal formé, autre version, clé inconnue ou en double
      R-->>U: défaut nommé sans chemin, code 1, MINOS_HOME non ouvert
    else forme valide
      C->>Q: checkArchitecture(projet, règles)
      alt aucun symbole du snapshot ne porte de module
        Q-->>U: refus du filtre par module, code 1
      else
        Q->>V: modules, graphe, règles
        alt module d'une règle inconnu du projet
          V-->>U: module nommé, code 1
        else
          V-->>C: ArchitectureCheckReport
          C-->>U: rapport, code 0, ou 1 avec violation
        end
      end
    end
  end
```

Un refus ne rend aucun rapport : la sortie standard est vide. `minos architecture` calcule son graphe par la découverte, même
quand aucun symbole ne porte de module ; la vérification refuse ce snapshot par `ModuleFilterGuard`, comme le filtre (V4).

### Quels types portent les règles, les violations et le verdict ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Une dépendance interdite entre modules est
rapportée comme violation », « Un cycle entre modules est rapporté quand la règle le demande », « Une vérification sans
violation ne prouve pas la conformité »

```mermaid
classDiagram
  direction LR
  class ProjectArchitectureCheckQuery {
    <<interface>>
    checkArchitecture()
  }
  class ArchitectureRules {
    <<record>>
    +boolean acyclic
    +count() int
  }
  class ForbiddenDependency {
    <<record>>
    +String from
    +String to
  }
  class ArchitectureCheckReport {
    <<record>>
    +int rulesChecked
    +int unassignedDependencyCount
    +List~String~ limitations
    +verdict() Verdict
  }
  class ArchitectureViolation {
    <<record>>
    +Type type
    +List~String~ modules
    +int dependencyCount
    +List~String~ sampleDependencyIds
  }
  class ArchitectureRulesException {
    +publicMessage() String
  }
  ProjectArchitectureCheckQuery ..> ArchitectureRules : reçoit
  ProjectArchitectureCheckQuery ..> ArchitectureCheckReport : rend
  ProjectArchitectureCheckQuery ..> ArchitectureRulesException : module inconnu
  ArchitectureRules "1" *-- "0..1000" ForbiddenDependency : forbidden
  ArchitectureCheckReport "1" *-- "0..*" ArchitectureViolation : violations
```

Le verdict se déduit des violations : `VIOLATIONS`, ou `NO_VIOLATION_OBSERVED`
(`minos-application/src/main/java/com/minos/architecture/ArchitectureCheckReport.java#verdict`). Une violation `MODULE_CYCLE`
correspond à une composante fortement connexe de plus d'un module, trouvée en temps linéaire et sans récursion
(`minos-application/src/main/java/com/minos/architecture/ModuleCycles.java#find`).

### Où la règle de module est-elle appliquée, et par qui est-elle fournie ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'indexation autonome renseigne
le module de chaque symbole local », « Un import SCIP explicite renseigne le module de chaque symbole local »

```mermaid
flowchart LR
  subgraph application["minos-application"]
    ops["LocalProjectOperations"]
    auto["IndexingLifecycleService"]
  end
  subgraph moteur["minos-engine"]
    disc["ProjectDiscoveryService"]
    regle["ModuleAssignmentRule"]
    demande["ScipSymbolSnapshotRequest"]
  end
  subgraph scip["minos-provider-scip"]
    cycle["ScipProjectSnapshotLifecycle"]
    importeur["ScipSymbolSnapshotImporter"]
  end
  ops --> disc
  auto --> disc
  disc --> regle
  regle -->|"import explicite"| demande
  regle -->|"indexation autonome"| cycle
  cycle --> demande
  demande --> importeur
```

Un seul endroit applique la règle, pour les deux voies. Un module imposé et une règle non vide ne coexistent pas dans une demande
(`minos-engine/src/main/java/com/minos/orchestration/ScipSymbolSnapshotRequest.java`).

### Que fait un import SCIP explicite, et que devient-il sans découverte ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un import SCIP explicite renseigne le module de
chaque symbole local », « Un import sans découverte possible reste publié et le dit », « Réimporter un artefact ne crée pas de
conflit d'identité »

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant O as LocalProjectOperations
  participant D as ProjectDiscoveryService
  participant I as ScipSymbolSnapshotImporter
  participant S as Stockage de snapshots
  U->>O: import-scip, sans --module
  O->>D: découvrir le projet
  alt modules trouvés
    D-->>O: modules, d'où la règle
  else découverte en échec ou sans module
    D-->>O: règle vide
    Note over O: diagnostic : modules non attribués
  end
  O->>O: identifiant (artefact, règle, révision)
  O->>I: demande avec la règle
  alt artefact modifié depuis
    I-->>U: échec, snapshot actif inchangé
  else artefact figé conforme
    I->>S: publier les symboles rattachés
    S-->>U: snapshot actif, diagnostic
  end
```

L'identifiant par défaut suit ce qui est publié
(`minos-engine/src/main/java/com/minos/orchestration/ImportedSnapshotId.java#of`) : le même artefact avec d'autres modules est un
autre snapshot, jamais un conflit sous PostgreSQL. L'importeur vérifie la partie qui vient de l'artefact, aussi pour l'ancienne
forme (`minos-engine/src/main/java/com/minos/orchestration/ImportedSnapshotId.java#accepts`).

### Quelle dépendance entre modules compte dans un cycle ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un cycle entre modules est
rapporté quand la règle le demande »

```mermaid
flowchart TB
  e(["Couple de modules dépendants : source, cible"]) --> s{"source dans un cycle ?"}
  s -->|"non"| n["non compté"]
  s -->|"oui"| m{"cible dans le même cycle ?"}
  m -->|"non, autre cycle compris"| n
  m -->|"oui"| c["ses dépendances s'ajoutent à dependencyCount"]
  c --> p{"moins de cinq preuves gardées ?"}
  p -->|"oui"| g["un de ses identifiants entre dans sampleDependencyIds"]
  p -->|"non"| f["compté sans preuve"]
```

Le décompte est complet, les preuves sont bornées
(`minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java#cycles`,
`minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#theProofsOfALongCycleAreBoundedAndItsCountIsNot`).

### Quelles parties fournissent les faits de la page de santé ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « La santé d'un dépôt réunit cycles,
règles et activité sans score », « Une section de santé indisponible est déclarée sans faire échouer le rapport », « Les sections
de santé portent sur le même snapshot »

```mermaid
flowchart LR
  subgraph cli["minos-cli"]
    cmd["HealthCommand"]
  end
  subgraph app["minos-application"]
    reader["ArchitectureRulesReader"]
    svc["ProjectHealthService"]
    rend["ProjectHealthRenderer"]
    view["ProjectArchitectureViewQuery"]
    checker["ArchitectureRuleChecker"]
    hot["ProjectHotspotService"]
    fresh["SnapshotFreshnessService"]
    gitport["ProjectGitQuery"]
  end
  subgraph git["minos-integration-git"]
    jgit["GitIntelligenceService"]
  end
  store["Identifiant du snapshot actif"]
  cmd --> reader
  cmd --> svc
  cmd --> rend
  svc --> view
  svc --> checker
  svc -->|"répartition"| hot
  svc --> gitport
  svc -. "--freshness" .-> fresh
  svc -. "fraîcheur inconnue" .-> store
  gitport --> jgit
```

Le service lit l'architecture une seule fois et passe la même vue au vérificateur et à la répartition
(`minos-application/src/main/java/com/minos/application/ProjectHealthService.java#health`). La répartition est celle de `hotspots`
(`minos-application/src/main/java/com/minos/application/ProjectHotspotService.java#distribute`) : les deux commandes ne peuvent pas
compter différemment.

### Dans quel ordre les sections de santé sont-elles calculées, et laquelle peut manquer ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une section de santé indisponible est déclarée
sans faire échouer le rapport », « Les sections de santé portent sur le même snapshot »

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant C as HealthCommand
  participant S as ProjectHealthService
  participant V as ProjectArchitectureViewQuery
  participant K as ArchitectureRuleChecker
  participant G as ProjectGitQuery
  participant F as SnapshotFreshnessService
  U->>C: health projet --rules fichier --freshness
  alt règles invalides
    C-->>U: défaut nommé, code 1, stockage non ouvert
  else forme valide
    C->>S: health(projet, règles, jours, fraîcheur)
    S->>V: getArchitectureProjectView(projet)
    alt projet inconnu ou sans snapshot
      V-->>U: erreur, code 1, aucune section
    else vue du snapshot s3
      alt aucun symbole ne porte de module
        S->>S: architecture indisponible, NO_MODULE_IN_SNAPSHOT
      else
        S->>K: check(aperçu, graphe, règles et cycles)
        K-->>S: cycles et dépendances interdites, ou module inconnu et code 1
      end
      S->>G: analyze(racine, fenêtre)
      alt hors Git, ou lecture refusée
        G-->>S: erreur
        S->>S: activité indisponible, raison sans la cause
      else
        G-->>S: activité, répartie sur la même vue
      end
      S->>F: freshness(projet)
      alt comparaison avec s3
        F-->>S: nombres de fichiers
      else autre snapshot
        S->>S: fraîcheur indisponible, SNAPSHOT_CHANGED
      else état inconnu
        S->>S: sa raison si s3 est encore actif, sinon SNAPSHOT_CHANGED
      else un fichier de l'arbre ne se lit pas
        F-->>S: ProjectTreeUnreadableException
        S->>S: PROJECT_TREE_UNREADABLE si s3 est encore actif, sinon SNAPSHOT_CHANGED
      end
      S-->>C: ProjectHealthReport
      C-->>U: page, code 0
    end
  end
```

Sans `--freshness`, l'arbre n'est pas lu et la section dit `NOT_REQUESTED`. Une section indisponible ne rend que sa raison : la
commande réussit, donc elle n'écrit ni ligne `diagnostic reference:` ni entrée de journal (SEC-0084). Un échec du registre ou du
stockage garde le code 1 : seule la lecture de l'arbre porte ce type d'erreur
(`minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java#captured`).

### Quels types portent la page de santé ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « La santé d'un dépôt réunit cycles, règles et activité
sans score », « Une section de santé indisponible est déclarée sans faire échouer le rapport », « Les sections de santé portent sur
le même snapshot »

```mermaid
classDiagram
  class ProjectHealthReport {
    <<record>>
    +String projectId
    +String snapshotId
  }
  class HealthSection~T~ {
    <<sealed>>
  }
  class Available~T~ {
    +T value
    +List~String~ limitations
  }
  class Unavailable~T~ {
    +UnavailableReason reason
  }
  class UnavailableReason {
    <<enumeration>>
    NO_MODULE_IN_SNAPSHOT
    NOT_A_GIT_REPOSITORY
    GIT_ACTIVITY_REFUSED
    NOT_REQUESTED
    SNAPSHOT_CHANGED
    PROJECT_TREE_UNREADABLE
    raisons de fraîcheur inconnue
  }
  class ArchitectureHealth {
    +List~ArchitectureViolation~ cycles
    +int forbiddenRulesChecked
    +List~ArchitectureViolation~ forbiddenDependencies
    +int unassignedDependencyCount
  }
  class ActivityHealth {
    +int days
    +boolean historyTruncated
    +boolean filesTruncated
    +int moduleCount
    +int changedModuleCount
    +boolean changedModuleCountIsLowerBound
    +List~ModuleHotspot~ modules
    +UnassignedActivity unassigned
  }
  class FreshnessHealth {
    +String snapshotId
    +boolean stale
    +int addedCount
    +int modifiedCount
    +int removedCount
  }
  ProjectHealthReport "1" *-- "3" HealthSection : architecture, activity, freshness
  HealthSection <|-- Available
  HealthSection <|-- Unavailable
  Unavailable ..> UnavailableReason
  Available ..> ArchitectureHealth
  Available ..> ActivityHealth
  Available ..> FreshnessHealth
```

Une section porte ses faits ou sa raison, jamais les deux
(`minos-application/src/main/java/com/minos/application/HealthSection.java`). La liste des modules est coupée à dix ;
`changedModuleCount` dit combien ont changé, et `changedModuleCountIsLowerBound` que d'autres ont pu changer sans être lus.

### Que peut demander un utilisateur du terminal sur la santé d'un projet ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « La santé d'un dépôt réunit cycles,
règles et activité sans score », « Une section de santé indisponible est déclarée sans faire échouer le rapport », « Les sections
de santé portent sur le même snapshot »

```mermaid
flowchart LR
  u(("Développeur"))
  ci(("Tâche de CI"))
  subgraph cli["CLI MINOS"]
    a(["Lire la santé du dépôt : health"])
    b(["Chercher ses dépendances interdites"])
    c(["Savoir si l'index est à jour"])
    d(["Échouer sur une violation : architecture-check"])
  end
  u --> a
  b -. "étend, --rules" .-> a
  c -. "étend, --freshness" .-> a
  ci --> d
```

`health` sort avec le code 0 dès que la page est rendue : seul `architecture-check` porte un code de sortie de blocage.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| L'architecture déclare les références par occurrence non agrégées | 4/4 hors sortie MCP (aucun test MCP de `limitations`) | V2, V3 | `minos-application/src/test/java/com/minos/architecture/ArchitectureDependencyServiceTest.java#declaresOccurrenceReferencesAsNotAggregated`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererLimitationsTest.java#jsonCarriesTheLimitationsAsTheLastKey`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererLimitationsTest.java#mermaidAndDotGetACommentAndKeepTheSameNodesAndEdges` | partielle |
| Le message de preuve d'architecture énonce sa couverture | 1/1 | V2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureDependencyServiceTest.java#proofMessageNamesPersistedDependenciesAsTheOnlyAggregatedSource` | couverte |
| Les requêtes d'appelants et d'appelés déclarent l'absence de relations d'appel | 4/4 | V3, V4 | `minos-engine/src/test/java/com/minos/query/SnapshotCoverageLimitationsTest.java#callRelationsAreOnlyThoseOfKindCalls`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectQueryServiceRelationshipLimitationsTest.java#callersAndCalleesDeclareTheAbsenceOfCallRelationsOnASnapshotWithoutAny`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpRelationshipLimitationsTest.java#callersCalleesAndDependentsDeclareTheirLimitationWhereImplementationsStayUnchanged` | couverte |
| Les requêtes de dépendances déclarent les références par occurrence non projetées | 2/2 | V4 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectQueryServiceRelationshipLimitationsTest.java#dependenciesDeclareThatOccurrenceReferencesAreNotProjected`, `minos-cli/src/test/java/com/minos/cli/command/RelationshipCommandTest.java#declaresTheLimitationsOfTheKindAskedForAndNothingForImplementations` | couverte |
| Le filtre par module refuse explicitement un snapshot sans module | 3/3 | V4 | `minos-app/src/test/java/com/minos/app/query/SymbolQueryServiceTest.java#aModuleFilterOnASnapshotWithoutAnyModuleIsRefusedExplicitly`, `minos-app/src/test/java/com/minos/app/query/SymbolQueryServiceTest.java#anUnknownModuleOnASnapshotThatRecordsModulesIsAnEmptyAnswerNotARefusal`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpModuleFilterRefusalTest.java#aModuleFilterOnASnapshotWithoutModulesIsAnActionableErrorAndTheUnfilteredSearchStillAnswers` | couverte |
| L'indexation autonome renseigne le module de chaque symbole local | 2/4 (bout en bout sur deux modules et symbole externe non trouvés ; parité OS simulée par les séparateurs) | V3, V7 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycleTest.java#stagingFillsTheModuleOfEachSymbolFromItsFileInAMultiModuleScope`, `minos-engine/src/test/java/com/minos/discovery/ModuleAssignmentRuleTest.java#backslashAndSlashSeparatorsDesignateTheSameFileAndTheSameIdentifier`, `minos-application/src/test/java/com/minos/architecture/ArchitectureModuleResolverParityTest.java#theArchitectureResolverAndTheAttributionRuleReturnTheSameIdentifierForEveryFile` | partielle |
| Une requête de graphe d'architecture avec module découvre le dépôt une seule fois | 4/4 (sortie comparée à l'ancien enchaînement, pas à un golden versionné) | V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpArchitectureGraphSingleDiscoveryTest.java#aMermaidGraphWithAModuleDiscoversOnceAndLoadsTheSnapshotOnce`, `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCommandSingleDiscoveryTest.java#aDotGraphWithAModuleDiscoversOnceAndLoadsTheSnapshotOnce`, `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCommandSingleDiscoveryTest.java#anUnknownModuleKeepsItsPublicErrorAfterASingleDiscovery` | couverte |
| Un graphe de programme servi par le cache ne relit pas les sources dans le délai | 3/3 | V1 | `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSourceStateReuseTest.java#secondCallWithExactFingerprintReadsNoSource`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSourceStateReuseTest.java#secondCallWithoutExactFingerprintReadsNoSourceInsideTheDelay`, `minos-application/src/test/java/com/minos/program/analysis/SourceStateKeyMemoTest.java#clockThatWentBackwardsIsNotTrusted` | couverte |
| Une source modifiée est prise en compte au plus tard après le délai | 2/2 | V1, V5 | `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSourceStateReuseTest.java#changedSourceIsServedFromCacheInsideTheDelayAndRebuiltAfterIt`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSourceStateReuseTest.java#modifiedSourceWithExactFingerprintIsStillRefusedByAFreshService` | couverte |
| Un graphe construit sans empreinte exacte est déclaré | 3/3 | V1, V5 | `minos-app/src/test/java/com/minos/app/application/ProgramGraphSourceStateLimitationSurfaceTest.java#everySurfaceRelaysTheSameIdentifierWithoutExactFingerprint`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSourceStateLimitationTest.java#snapshotWithoutJavaSourceDeclaresNothing` | couverte |
| Les libellés Mermaid du graphe d'architecture échappent les chevrons | 3/3 | V2 | `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererMermaidEscapingTest.java#aHostileModuleNameReachesTheOutputWithoutAnyChevron`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererMermaidEscapingTest.java#anAmpersandIsEscapedOnceAndTheChevronBesideIt` | couverte |
| Une ligne de commentaire Mermaid ne porte pas de directive issue de la vue | 2/2 (nom de projet seulement ; identifiant de snapshot hostile non testé) | V2 | `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererMermaidEscapingTest.java#aProjectNameCannotOpenAMermaidDirective` | couverte |
| Les règles de sécurité fournies par le dépôt analysé sont déclarées | 3/4 (aucun test de surface MCP ou CLI pour la limitation) | V1, V6 | `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSecurityRulesProvenanceTest.java#aRepositoryThatSuppliesItsRulesIsDeclaredByTheThreeAnalyses`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSecurityRulesProvenanceTest.java#aHostileRepositoryThatOmitsItsSourcesGetsNoPathButTheDeclaration` | partielle |
| Un chemin assaini reste rapporté et marqué | 2/2 (au niveau du service, pas de l'outil MCP) | V6 | `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphSecurityRulesProvenanceTest.java#aSanitizerOnThePathMarksItAndNeverRemovesIt`, `minos-bootstrap/src/test/java/com/minos/bootstrap/program/analysis/ProgramGraphAnalysisTest.java#impactV2AddsProgramFlowBeyondM8AndSecurityReportsSanitizedObservedPath` | couverte |
| Les caches du graphe de programme sont plafonnés par une part du tas | 3/3 | V1 | `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphCacheHeapShareTest.java#underASmallHeapBothCeilingsAreTheirShares`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphCacheHeapShareTest.java#underALargeHeapBothCeilingsAreTheConfiguredOnes`, `minos-application/src/test/java/com/minos/program/analysis/ProgramGraphCacheHeapShareTest.java#aGraphHeavierThanTheCeilingIsNotKeptAndTheAnswerIsTheSame` | couverte |
| Une dépendance interdite entre modules est rapportée comme violation | 4/4 | V8, V10 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aForbiddenDependencyOfTheGraphIsAViolationWithItsCountAndItsSample`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aRuleWrittenFromTheArchitectureViewFindsTheDependencyOfItsGraph`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aForbiddenDependencyInTheOtherDirectionIsNotAViolation`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aGraphThatKeepsTheRulesIsNotAProofOfConformity`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#everythingElseIsRefusedByItsName`, `minos-application/src/test/java/com/minos/output/ArchitectureCheckResultRendererTest.java#theTextNamesEachRuleAndEndsWithTheVerdict`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliArchitectureCheckOutputsAreUnchanged` | couverte |
| Un cycle entre modules est rapporté quand la règle le demande | 6/6 | V8, V10, V13 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#twoModulesInACycleAreOneViolationWithTheirDependencies`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#anAcyclicGraphHasNoCycleViolation`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aCycleIsNotReportedWithoutTheRule`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aCycleOfThreeModulesIsOneViolation`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#eachStronglyConnectedComponentIsOneViolation`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#theProofsOfALongCycleAreBoundedAndItsCountIsNot` | couverte |
| Un fichier de règles d'architecture invalide est refusé avant toute analyse | 5/5 | V9 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#everythingElseIsRefusedByItsName`, `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCheckCommandTest.java#invalidRulesNameTheirDefectAndNeverReachTheProject`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aRuleOnAModuleThatTheProjectDoesNotHaveIsRefusedAndNamed`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliArchitectureCheckOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#withoutValidRulesTheStorageIsNotOpened`, `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCheckCommandTest.java#theRulesAreRequired`, `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#theRulesAreOptionalAndTheOrderOfTheKeysIsFree`, `minos-application/src/test/java/com/minos/output/ArchitectureCheckResultRendererTest.java#theVerdictWithoutAViolationIsAnObservationAndSaysWhenNothingWasChecked` | couverte |
| Une vérification sans violation ne prouve pas la conformité | 3/3 | V9, V10 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#theLimitationsAndTheUnassignedDependenciesOfTheGraphAreRepeated`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aGraphThatKeepsTheRulesIsNotAProofOfConformity`, `minos-application/src/test/java/com/minos/architecture/ProjectArchitectureCheckTest.java#aSnapshotWithoutModulesIsRefusedBeforeTheRules`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#anIndexWhoseSymbolsRecordNoModuleGivesNoVerdict` | couverte |
| Un import SCIP explicite renseigne le module de chaque symbole local | 4/4 | V7, V11, V12 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#theExplicitImportAttributesTheModulesOfTheAutonomousPath`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#anImposedModuleIsThatOfEverySymbolWithoutDiscovery`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#anIndexImportedWithoutAModuleOptionGivesAVerdict`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporterBehaviorTest.java#aLocalSymbolTakesTheModuleOfItsFileAndTheOthersKeepNone` | couverte |
| Un import sans découverte possible reste publié et le dit | 1/1 | V12 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#aFailedDiscoveryPublishesWithoutModulesAndSaysSoWithoutItsCause`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aFailedDiscoveryIsADiagnosticAfterThatOfTheRetention` | couverte |
| Réimporter un artefact ne crée pas de conflit d'identité | 4/4 (stockages fichier et PostgreSQL) | V12 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#anArtifactImportedWithoutModulesIsImportedAgain`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#aModuleIsImposedAfterAnImportWithoutDiscovery`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#aRepeatedImportKeepsItsIdentifier`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#anArtifactReplacedDuringItsImportIsRefused`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityLocalTest.java#anArtifactImportedWithoutModulesIsImportedAgain`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporterIntegrityTest.java#hashDerivedSnapshotIdMustMatchTheFrozenArtifact` | couverte |
| La santé d'un dépôt réunit cycles, règles et activité sans score | 6/6 | V14, V16, V17 | `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aCycleAndTheActivityOfItsModulesAreOnOnePageAndTheCommandSucceeds`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#theSectionsRepeatTheFactsOfTheirCommands`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#aBrokenRuleIsApartFromTheCyclesWhateverTheRulesSayOfThem`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#withoutRuleNorCycleTheLimitationsOfTheGraphRemain`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#theTenMostChangedModulesAreListedAndTheOthersAreCounted`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#theNumberOfChangedModulesIsALowerBoundWhenSomeActivityWasLeftOut`, `minos-application/src/test/java/com/minos/output/ProjectHealthRendererTest.java#theAbsenceOfRulesIsSaid`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#invalidRulesRenderNoSectionAndDoNotOpenTheStorage`, `minos-cli/src/test/java/com/minos/cli/command/HealthCommandTest.java#aCycleAndABrokenRuleAreRenderedAndSucceed`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliHealthOutputsAreUnchanged` | couverte |
| Une section de santé indisponible est déclarée sans faire échouer le rapport | 7/7 (le propriétaire refusé est simulé au niveau du service ; son contrôle est prouvé par `GitIntelligenceTrustTest`) | V14, V15, V16 | `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#outsideGitTheArchitectureRemains`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#anIndexWithoutModuleKeepsTheActivityOutsideEveryModule`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#aRefusedRepositoryKeepsItsCyclesAndSaysOnlyWhy`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aDamagedRepositoryIsRefusedAndNotTakenForAProjectOutsideGit`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aRefusedRepositoryIsNeitherTracedNorReferencedWithTheJournalOn`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aFileLockedByAnotherProgramOnlyRemovesTheFreshness`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aFileWithoutReadPermissionOnlyRemovesTheFreshness`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#anUnreadableTreeIsToldFromAFailureOfTheStorage`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aSha256RepositoryIsRefusedAndTheArchitectureRemains`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#aProjectThatWasNeverIndexedFailsWithoutAnyOutput`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#neitherAPathNorAnAuthorIsShownAndThePageIsShort` | couverte |
| Les sections de santé portent sur le même snapshot | 3/3 | V14, V15 | `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#theTreeIsNotReadUnlessTheFreshnessIsAskedFor`, `minos-app/src/test/java/com/minos/app/architecture/HealthSurfaceTest.java#theFreshnessCountsTheFilesChangedSinceTheIndexOfTheReport`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#aSnapshotPromotedBetweenTheTwoReadsIsNeverComparedInTheNameOfTheReport`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#anUnknownFreshnessKeepsItsReasonOnlyForTheSnapshotOfTheReport`, `minos-application/src/test/java/com/minos/application/ProjectHealthServiceTest.java#aCycleIsFoundWithoutAnyRuleNextToTheActivityOfItsModules` | couverte |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | La sortie MCP de `minos_architecture` porte bien `limitations`, mais aucun test MCP ne le vérifie | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#architecture` | [Proposition] Test de surface MCP |
| E2 | « L'analyse Java est refusée » avec une empreinte exacte et une source divergente : le code ne lève pas d'erreur, il rend un fragment dégradé qui porte la limitation | `minos-application/src/main/java/com/minos/program/analysis/FingerprintConstrainedJavaProgramGraphProvider.java#analyze` | [Question] « Refus » au sens de la spec = déclaration par limitation ? À préciser |
| E3 | Les exigences qui citent des goldens (« sortie identique à l'octet », « goldens inchangés ») sont prouvées par comparaison à un rendu recalculé, pas par des fichiers versionnés | `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCommandSingleDiscoveryTest.java` | [Proposition] Reformuler les scénarios ou ajouter les goldens |
| E4 | Un filtre par module sur un projet vide rend une liste vide sans refus, comportement non spécifié | `minos-app/src/test/java/com/minos/app/query/SymbolQueryServiceTest.java` | [Proposition] Scénario à ajouter par un changement |

## Questions ouvertes

Aucune.
