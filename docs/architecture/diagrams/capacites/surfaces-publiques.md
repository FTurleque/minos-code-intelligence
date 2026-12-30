# Capacité `surfaces-publiques` — dossier durable

Spec de référence : [openspec/specs/surfaces-publiques/spec.md](../../../../openspec/specs/surfaces-publiques/spec.md)
· Relevé au commit `64d131e4` (2026-11-03) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; V6 relue et V11 à V13 ajoutées
sur la base `8242bc147` (2026-12-25) ; V14 et V15 ajoutées sur la base `26840f07f` (2026-12-25) ;
V14 relue, V16 et V17 ajoutées sur la base `561319bb9` (2026-12-25) ; V6 relue, V18 à V20 ajoutées sur la base
`6fb832e40` (2026-12-26) ; V6 relue, V21 à V23 ajoutées sur la base `ed66e9512` (2026-12-26) ;
V6 relue sur la base `784b14440` (2026-12-26) ; V7 relue, V24 ajoutée sur la base `0a664457e` (2026-12-26) ;
V22 relue sur la base `2ec445117` (2026-12-29) ; V25 ajoutée sur la base `390d33e8a` (2026-12-29) ; V26
ajoutée sur la base `78edbddd5` (2026-12-29) ; V27 et V28 ajoutées sur la base `0ab7d78b9` (2026-12-30) ; V29
ajoutée sur la base `9b4427e94` (2026-12-30) ; V30 à V32 ajoutées sur la base `05b47f394` (2026-12-30) ; V6 relue et V33 ajoutée sur la base `9a8253ac2`
(2026-12-30) ; V6 et V16 relues, V34 à V39 ajoutées sur la base `7099ce05b` (2026-12-30).

## Objet et périmètre

[Exigence] Les trois surfaces publiques (CLI, API Java, MCP STDIO en lecture seule, ARCH-0017) rendent des
erreurs actionnables pour l'usage et opaques pour l'interne, sans chemin absolu, secret ni valeur d'argument ; le
statut MCP n'a aucun effet de bord et ne présente jamais un état non inspecté comme inspecté ; un argument hors du
schéma publié est refusé. Acteurs : l'utilisateur d'un terminal, un code Java appelant, un client MCP (agent IA,
plugin IntelliJ via la CLI). Hors périmètre : le contenu fonctionnel de chaque requête.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V1, V11 (liste des projets), V14 (textes publiés par le MCP), V16 (symbole désigné par son nom), V18 (lecture d'une source), V21 (fraîcheur du snapshot), V27 (réglages et leur documentation), V34 (choix des outils MCP) |
| Séquence nominale et refus | V2 (MCP), V7 (CLI), V8 (API Java), V12 (liste des projets), V15 (textes publiés par le MCP), V19 (lecture d'une source), V22 (fraîcheur du snapshot), V24 (`doctor`, stockage indisponible), V25 (mémoire d'une lecture de source), V26 (mot de passe PostgreSQL indisponible), V29 (aide générale), V35 (choix des outils MCP) |
| Activité ou décision | V3, V10, V17 (symbole désigné par son nom), V20 (lecture d'une source), V28 (réglages et leur documentation), V30 (appariement de deux snapshots), V36 (choix des outils MCP) |
| Domaine | V9 (contrat Java), V31 (comparaison de deux snapshots), V37 (choix des outils MCP) |
| États | V23 (fraîcheur du snapshot : états constatés, non gérés) ; pour le reste, une requête ne laisse aucun état propre à la surface |
| Persistance | Non applicable : les surfaces ne possèdent aucun magasin ; le journal privé relève de [journalisation](journalisation.md) |
| Packages | Couvert par [`docs/architecture/diagrams/module-dependencies.md`](../module-dependencies.md) (une surface par module) |
| Cas d'utilisation | V4 (CLI), V5 (API Java), V6 (MCP), V13 (projet inconnu), V32 (comparaison de deux snapshots), V33 (recherche dans les documents), V38 (choix des outils MCP) |
| Déploiement | V39 (choix des outils MCP avec Docker) ; pour le reste, [`docs/architecture/diagrams/deployment-native.md`](../deployment-native.md) |
| Contexte externe | Couvert par [`docs/architecture/diagrams/c4-context.md`](../c4-context.md) |

### Par où passent une requête et ses erreurs, d'une surface à l'autre ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Les échecs internes
restent opaques et sans fuite », « Tout échec d'ouverture de l'API Java est une erreur publique classée et
redactée », « Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite »

```mermaid
flowchart LR
  subgraph surfaces["Surfaces publiques"]
    CLI["CLI : MinosLauncher, CliCommandSupport"]
    API["API Java : LocalMinosApi, MinosApiSupport"]
    MCP["MCP STDIO : MinosMcpServer, MinosMcpTools"]
  end
  APP["Application : ProjectResolver.publicMessage, services"]
  SAN["PublicErrorMessages (sanitize, looksSensitive)"]
  CLI --> APP
  API --> APP
  MCP --> APP
  CLI -.->|"erreurs"| SAN
  API -.->|"erreurs"| SAN
  MCP -.->|"erreurs"| SAN
  CLI -->|"stdout : résultat ; stderr : error: ...; codes 0, 1, 2, 3"| U1["Terminal ou plugin IntelliJ"]
  API -->|"MinosApiException classée, sans cause"| U2["Code Java appelant"]
  MCP -->|"stdout : JSON-RPC seul ; isError ; journaux sur stderr"| U3["Client MCP"]
```

La règle de message d'une référence de projet est unique : `ProjectResolver.ResolutionException.publicMessage()`
(`minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java#publicMessage`). Toute autre
erreur publique passe par `PublicErrorMessages`
(`minos-domain/src/main/java/com/minos/diagnostics/PublicErrorMessages.java`). Codes de sortie de la CLI : 0
succès, 1 erreur d'exécution, 2 erreur d'usage, 3 résultat partiel
(`minos-cli/src/main/java/com/minos/cli/support/CliExitCodes.java#PARTIAL_RESULT` et constantes voisines). L'API classe chaque échec (requête
invalide, indisponibilité, E/S, accès refusé, échec d'exécution) sans attacher de cause.

### Comment un outil MCP traite-t-il ses arguments et ses échecs ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un argument MCP absent du
schéma publié est refusé », « Le refus d'un argument inconnu n'expose aucune valeur d'argument », « Un échec
d'outil MCP est diagnostiquable par l'opérateur sans exposer son message », « Les échecs d'usage et de
configuration connus du MCP sont diagnostiquables »

```mermaid
sequenceDiagram
  autonumber
  participant C as "Client MCP"
  participant T as "MinosMcpTools.execute"
  participant B as "Backend applicatif"
  C->>T: tools/call (nom, arguments)
  alt argument absent du schéma
    T-->>C: isError, première clé inconnue bornée, jamais sa valeur, opération non exécutée
  else arguments conformes
    T->>B: invocation
    alt ResolutionException (projet inconnu, ambigu, invalide)
      T-->>C: isError, message public actionnable sans écho sensible
    else UsageException sans cause ni message sensible
      T-->>C: isError, message borné à 240 caractères
    else registre illisible, mémoire ou espace de travail insuffisants
      T-->>C: isError, message public
    else mode équipe désactivé ou jeton absent
      T-->>C: isError, message fixe
    else autre échec
      T->>T: journal WARNING (outil, classes, origine, référence, sans message ni arguments)
      T-->>C: isError, error: MINOS tool execution failed (ref ...)
    else succès
      alt résultat au-delà du budget
        T-->>C: isError, budget de résultat dépassé
      else
        T-->>C: résultat
      end
    end
  end
```

`minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java#MinosMcpTools.execute` refuse d'abord tout
argument hors schéma (la validation du SDK est désactivée parce qu'elle recopierait la clé sans borne), puis
classe l'échec. Le serveur lit au plus 1 Mio par message entrant et n'écrit sur stdout que le protocole.

### Comment une erreur d'argument est-elle classée ?

Type : flowchart · Portée : existant vérifié par tests (`MinosMcpUsageErrorTest`, `MinosApiUsageErrorTest`) · Exigences :
changement `distinguer-l-erreur-d-usage-de-l-echec-interne` › « Le MCP ne rend comme erreur d'argument que l'erreur
d'usage explicite », « L'API Java ne classe en requête invalide que l'erreur d'usage explicite »

```mermaid
flowchart TD
    E["exception levée pendant l'appel"] --> R{"ResolutionException ?"}
    R -- oui --> P["message public de référence"]
    R -- non --> U{"UsageException ?"}
    U -- oui --> S{"MCP : cause présente ou message sensible ?"}
    S -- non --> A["erreur d'usage : message rendu (MCP), INVALID_REQUEST (API)"]
    S -- oui --> I
    U -- "oui, API" --> A
    U -- non --> X{"IndexChangedException ou RefusedException ?"}
    X -- oui --> N["UNAVAILABLE (API), message public, aucune ligne"]
    X -- non --> I["échec interne : erreur opaque (MCP), EXECUTION_FAILURE, IO_FAILURE ou UNAVAILABLE (API), ligne de diagnostic"]
```

Seule l'erreur voulue publique (`UsageException`, document inconnu compris) atteint « message rendu ». Une
`IllegalArgumentException` simple, sous-classes du JDK comprises, est un défaut interne.

### Que peut demander un utilisateur du terminal à la CLI ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Les codes de sortie
de la CLI ont une seule définition », « Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur
actionnable sans fuite »

```mermaid
flowchart LR
  U(["Utilisateur du terminal"])
  I(["Plugin IntelliJ"])
  M(["Client MCP"])
  O(["Membre d'un tenant"])
  subgraph cli["CLI MINOS"]
    P(["Gérer et indexer un projet : project add, list, inspect, index, import-scip, index-status"])
    R(["Indexer un dépôt distant : remote materialize, remote index"])
    D(["Diagnostiquer l'installation : doctor, providers, tools list, install, verify"])
    Q(["Interroger le code : search, find-symbol, find-usages, find-callers, dependencies"])
    A(["Analyser : architecture, impact, compare, related-tests, git-activity"])
    S(["Lire la sémantique et le runtime : semantic, hybrid status, runtime"])
    X(["Exporter ou explorer : nexus-export, explorer serve"])
    H(["Parler au plugin : ide handshake, ide program-graph, ide hybrid-context"])
    MC(["Démarrer le serveur : mcp"])
    T(["Administrer l'équipe : team"])
  end
  U --> P
  U --> R
  U --> D
  U --> Q
  U --> A
  U --> S
  U --> X
  I --> H
  I --> P
  M --> MC
  O --> T
```

Les commandes viennent de l'aide et de l'aiguillage de la CLI
(`minos-cli/src/main/java/com/minos/cli/MinosCli.java`, `minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java`) ;
`mcp` et `explorer` sont aiguillées avant elles par `minos-cli/src/main/java/com/minos/cli/MinosLauncher.java`. Le
diagramme abrège les groupes : `get-source`, `find-implementations`, `find-callees` et `dependents` suivent les
requêtes de code. La CLI est la seule surface qui démarre une indexation et les deux autres surfaces.

### Que peut demander un code Java appelant ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Tout échec
d'ouverture de l'API Java est une erreur publique classée et redactée »

```mermaid
flowchart LR
  J(["Code Java appelant"])
  O(["Membre d'un tenant (jeton)"])
  subgraph api["API Java"]
    P(["Enregistrer un projet, importer un index SCIP (MinosApi)"])
    Q(["Lire symboles, usages, relations, architecture, impact (MinosApi)"])
    W(["Grouper et analyser plusieurs dépôts, lire l'activité Git (MinosMultiRepositoryApi)"])
    V(["Lister les providers (ProviderPlatformApi)"])
    S(["Synchroniser et interroger l'index sémantique (SemanticCodeIntelligenceApi)"])
    E(["Parcourir le corpus et sa projection (SemanticExplorationApi)"])
    D(["Chercher dans la documentation ou la configuration (DocumentSearchApi)"])
    A(["Lire graphe de programme, impact v2, chemins de sécurité (AdvancedCodeIntelligenceApi)"])
    T(["Administrer un tenant (MinosTeamApi)"])
  end
  J --> P
  J --> Q
  J --> W
  J --> V
  J --> S
  J --> E
  J --> D
  J --> A
  O --> T
```

Chaque cas nomme l'interface de `minos-api/src/main/java/com/minos/api/` qui le porte. L'API n'expose aucune
indexation par provider : elle importe un index SCIP déjà produit
(`minos-api/src/main/java/com/minos/api/MinosApi.java`). `MinosApi.team()` donne accès à la façade d'équipe.

### Que peut demander un client MCP, et avec quelles limites ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Le statut MCP n'a
aucun effet de bord », « L'état d'exécution des runtimes n'est jamais présenté comme inspecté par le statut MCP »,
« Le statut d'index ne dépend pas de la découverte du dépôt », « Tout outil MCP répond sur un répertoire de données
qu'il ne peut pas écrire »

```mermaid
flowchart LR
  C(["Client MCP (agent IA)"])
  O(["Membre d'un tenant (MINOS_TEAM_TOKEN)"])
  subgraph mcp["MCP STDIO : 37 outils, lecture seule"]
    P(["Situer un projet : minos_projects, minos_project_structure, minos_index_status, minos_snapshot_freshness, minos_git_activity"])
    Q(["Lire le code : minos_search_code, minos_find_symbols, minos_find_usages, minos_symbol_context, minos_source"])
    R(["Suivre les relations : minos_find_callers, minos_find_callees, minos_dependencies, minos_dependents"])
    A(["Lire l'architecture : minos_architecture, minos_architecture_graph, minos_module_context"])
    I(["Mesurer un impact : minos_impact, minos_change_impact, minos_impact_v2, minos_program_graph, minos_security_paths"])
    S(["Chercher par le sens : minos_semantic_search, minos_hybrid_search, minos_hybrid_context"])
    D(["Chercher dans les documents : minos_search_documents"])
    X(["Lire les traces : minos_runtime_sessions, minos_runtime_report, minos_runtime_symbol"])
    T(["Lire l'équipe : minos_team_tenant, minos_team_members, minos_team_audit"])
  end
  C --> P
  C --> Q
  C --> R
  C --> A
  C --> I
  C --> S
  C --> D
  C --> X
  O --> T
```

Le catalogue est assemblé par `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java` ; une classe par famille déclare
ses outils. C'est le catalogue par défaut ; V34 à V39 décrivent la liste réduite. Le diagramme omet
`minos_find_implementations`, `minos_related_tests`, `minos_semantic_index_status` et les deux outils
d'espaces de travail. Aucun outil n'indexe ni ne modifie : la mutation passe par la CLI ou l'API Java.
`minos_index_status` rend l'état des runtimes comme non inspecté et ne lance pas la découverte du dépôt, ce que
fait `minos_project_structure` ; `minos_snapshot_freshness` est le seul outil de ce groupe qui lit tous les fichiers du projet, et
`minos_git_activity` le seul qui ouvre son dépôt Git (voir [analyse-git](analyse-git.md))
(`minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectStatusWithoutDiscoveryTest.java#theStatusNeverCallsTheDiscoveryWhereTheStructureViewDoes`).

### Comment une commande de la CLI aboutit-elle à un code de sortie ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Les codes de sortie de la CLI ont
une seule définition », « Une erreur d'exécution d'une opération IDE n'est pas rapportée comme un échec de
démarrage », « Un échec d'exécution de la CLI est tracé quand le journal privé est actif »

```mermaid
sequenceDiagram
  autonumber
  actor U as "Terminal ou plugin IntelliJ"
  participant L as "MinosLauncher"
  participant K as "Commande et CliCommandSupport.run"
  participant A as "LazyApplication"
  participant R as "InternalFailureReporter"
  U->>L: commande et arguments
  L->>K: MinosCliRunner.run (MINOS_HOME pas encore ouvert)
  K->>K: lecture des arguments
  alt argument ou commande invalide
    K-->>U: stderr error et usage, code 2, application jamais ouverte
  else arguments valides
    K->>A: get, au premier besoin
    alt ouverture impossible
      A-->>L: OpenFailure
      L-->>U: stderr MINOS bootstrap failed et renvoi à doctor, code 1
    else application ouverte
      A-->>K: MinosApplication
      alt échec pendant l'exécution
        K->>R: trace si le journal est actif et l'erreur non publique
        K-->>U: stderr error, référence si tracé, code 1
      else résultat partiel
        K-->>U: stdout résultat, code 3
      else succès
        K-->>U: stdout résultat, code 0
      end
    end
  end
```

L'ordre « arguments d'abord, application ensuite » vient de
`minos-cli/src/main/java/com/minos/cli/support/CliCommandSupport.java` et de
`minos-cli/src/main/java/com/minos/cli/support/LazyApplication.java`. Une erreur publique connue (référence de projet,
registre illisible, mémoire ou espace de travail insuffisants) ne laisse pas de trace. `mcp`, `explorer` et le
worker WSL prennent un autre chemin dans `MinosLauncher`. `doctor` ne laisse pas l'échec d'ouverture au lanceur : il le rend
dans son rapport (V24).

### Comment l'API Java ouvre-t-elle l'application et classe-t-elle un échec ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Tout échec d'ouverture de l'API
Java est une erreur publique classée et redactée », « Un échec interne de l'API Java est tracé sans changer
l'exception publique », « Une indisponibilité non classée de l'API Java est tracée »

```mermaid
sequenceDiagram
  autonumber
  participant C as "Code Java appelant"
  participant F as "Façade (LocalMinosApi)"
  participant S as "MinosApiSupport"
  participant A as "MinosApplication"
  participant R as "InternalFailureReporter"
  C->>F: ouverture sur un MINOS_HOME
  F->>S: openApplication
  S->>A: open
  alt ouverture refusée
    S-->>C: MinosApiException (INVALID_REQUEST, UNAVAILABLE, IO_FAILURE ou EXECUTION_FAILURE), message redacté, sans cause
  else application ouverte
    C->>F: requête
    F->>S: execute
    S->>A: appel du service
    alt UsageException ou ResolutionException
      S-->>C: INVALID_REQUEST
    else accès refusé
      S-->>C: ACCESS_DENIED
    else échec interne, E/S ou indisponibilité inattendue
      S->>R: trace avec référence
      S-->>C: EXECUTION_FAILURE, IO_FAILURE ou UNAVAILABLE, sans cause
    else succès
      S-->>C: résultat typé
    end
  end
```

La classification tient dans `minos-api/src/main/java/com/minos/api/MinosApiSupport.java#openApplication` et
`minos-api/src/main/java/com/minos/api/MinosApiSupport.java#MinosApiSupport.execute`. `isTraced` écarte de la trace
l'index remplacé pendant une lecture et le refus attendu d'un service.

### De quels types le contrat Java est-il fait ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « L'API Java ne classe en requête
invalide que l'erreur d'usage explicite », « Tout échec d'ouverture de l'API Java est une erreur publique classée et
redactée »

```mermaid
classDiagram
  direction LR
  class MinosApi {
    <<interface>>
    addProject()
    importScip()
    findSymbols()
    getArchitecture()
    analyzeImpact()
    team()
  }
  class MinosMultiRepositoryApi {
    <<interface>>
    createWorkspace()
    analyzeGitActivity()
    analyzeWorkspace()
  }
  class MinosTeamApi {
    <<interface>>
    bootstrap()
    grantMember()
    audit()
  }
  class LocalMinosApi
  class LocalMinosMultiRepositoryApi
  class LocalMinosTeamApi
  class MinosApiException {
    code()
  }
  class ErrorCode {
    <<enumeration>>
    INVALID_REQUEST
    ACCESS_DENIED
    UNAVAILABLE
    IO_FAILURE
    EXECUTION_FAILURE
  }
  class ImportCommitStatus {
    <<enumeration>>
    COMMITTED
    COMMITTED_DURABILITY_PENDING
    COMMITTED_METADATA_PENDING
    COMMITTED_DURABILITY_AND_METADATA_PENDING
  }
  MinosApi <|-- MinosMultiRepositoryApi
  MinosApi <|.. LocalMinosApi
  MinosMultiRepositoryApi <|.. LocalMinosMultiRepositoryApi
  MinosTeamApi <|.. LocalMinosTeamApi
  MinosApi ..> MinosTeamApi : team
  MinosApi ..> MinosApiException : lève
  MinosApi ..> ImportCommitStatus : importScipOutcome
  MinosApiException --> "1" ErrorCode
```

L'exception et les deux énumérations sont imbriquées dans `minos-api/src/main/java/com/minos/api/MinosApi.java`.
Les méthodes sont abrégées ; les quatre autres interfaces de la vue V5 ont chacune une classe `Local…` du même package
et lèvent la même exception.

### Comment une valeur hostile est-elle neutralisée avant le terminal ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Le nom d'un projet n'agit pas
sur le terminal », « Une valeur lue dans un dépôt n'agit pas sur le terminal », « Une valeur entre guillemets est
échappée sans perte dans le texte », « Une erreur du lanceur n'agit pas sur le terminal », « Un avertissement n'agit
pas sur le terminal »

```mermaid
flowchart TD
  V["Valeur non fiable : nom de projet, chemin, symbole, message"] --> K{"Quelle sortie ?"}
  K -->|"JSON"| J["DeterministicJson : valeur d'origine échappée"]
  K -->|"texte, valeur nue"| T["TerminalText.value, lines ou row"]
  K -->|"texte, entre guillemets"| G["TerminalText.quote : échappement sans perte"]
  K -->|"erreur"| E["PublicErrorMessages.sanitize"]
  K -->|"avertissement"| W["DegradedEntry.printable"]
  E --> S{"Message sensible ?"}
  S -->|oui| F["Texte de repli fixe"]
  S -->|non| W
  T --> W
  W --> N["Caractères de contrôle, de format et séparateurs de ligne remplacés par _"]
  J --> OUT["Terminal, sans séquence active"]
  G --> OUT
  F --> OUT
  N --> OUT
```

`minos-application/src/main/java/com/minos/output/TerminalText.java` porte la règle du texte et délègue le
remplacement à `minos-domain/src/main/java/com/minos/domain/registry/DegradedEntry.java#printable`. La sortie JSON garde
la valeur exacte, échappée ; seul le texte nu perd les caractères remplacés.

### Qui fournit la liste des projets au client MCP ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« Le MCP liste les projets enregistrés sans chemin absolu »

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    tools["minos-mcp : MinosMcpTools"]
    backend["minos-mcp : MinosApplicationMcpBackend.projects"]
    json["minos-application : ProjectJson, DeterministicJson"]
  end
  subgraph application["minos-application : ProjectInspectionService"]
    statuses["statusInventory : état d'index, sans découverte"]
    inventory["inventory : état et structure, avec découverte"]
  end
  subgraph persistance["Persistance et secrets"]
    registry["minos-engine : ProjectRegistry"]
  end
  CLI["minos-cli : project list"] --> inventory
  tools --> backend
  backend --> statuses
  backend --> json
  statuses -->|"lecture, verrou partagé"| registry
  inventory --> registry
```

Les deux inventaires partagent l'isolement d'une entrée illisible
(`minos-application/src/main/java/com/minos/application/ProjectInspectionService.java#statusInventory`) ; celui du MCP
ne descend jamais vers le dépôt d'un projet.

### Que rend la liste des projets selon l'état du registre ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences :
« Le MCP liste les projets enregistrés sans chemin absolu », « La liste des projets du
MCP isole une entrée de registre illisible », « La liste des projets du MCP est bornée »

```mermaid
sequenceDiagram
  autonumber
  actor A as "Agent IA"
  participant T as "MinosMcpTools"
  participant B as "MinosApplicationMcpBackend"
  participant I as "ProjectInspectionService"
  participant R as "ProjectRegistry"
  A->>T: tools/call minos_projects
  alt argument présent
    T-->>A: isError, unknown MCP argument
  else aucun argument
    T->>B: projects()
    B->>I: statusInventory()
    I->>R: inventory()
    alt registre impossible à lister
      R-->>I: IOException
      I-->>B: IOException
      B-->>T: RegistryUnreadable
      T->>T: journal WARNING, cause sous sa référence
      T-->>A: isError, registre illisible (ref ...), sans chemin
    else registre listé
      R-->>I: projets lisibles et entrées illisibles
      I-->>B: vues d'état, entrées dégradées
      B-->>T: JSON borné à 1000, racines réduites à leur nom
      T-->>A: résultat d'outil
    end
  end
```

Une entrée illisible est une ligne `UNREADABLE` et une entrée de `degraded`. Au-delà de la borne, `truncated` vaut vrai et
`total` compte le registre (`minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#projects`).

### Que peut faire un agent qui ne connaît aucun projet ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Une référence de projet
inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite »

```mermaid
flowchart LR
  agent(["Agent IA"])
  subgraph minos["Serveur MCP MINOS, lecture seule"]
    lister(["Lister les projets : minos_projects"])
    interroger(["Interroger un projet par son nom ou son identifiant"])
    erreur(["Recevoir une erreur de projet inconnu ou ambigu"])
  end
  agent --> lister
  agent --> interroger
  lister -.->|"donne un nom, un identifiant"| interroger
  interroger -.->|"extend : référence non résolue"| erreur
  erreur -.->|"nomme l'outil"| lister
```

Le message commun aux trois surfaces cite la commande `minos project list` quand la référence n'est pas recopiée ; le MCP
remplace cette mention par le nom de l'outil
(`minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java#projectReferenceError`).

### Quelle classe porte quel texte publié par le MCP ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« La description d'un outil MCP ne cite aucun jalon interne », « Les instructions du
serveur MCP nomment l'outil d'entrée »

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    server["MinosMcpServer : instructions"]
    tools["MinosMcpTools : descriptions"]
    schemas["McpToolSchemas : schémas, dont symbolId et qualifiedName"]
  end
  client["Client MCP"]
  client -->|"initialize"| server
  client -->|"tools/list"| tools
  tools --> schemas
```

Les textes sont des constantes (`minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java#INSTRUCTIONS`,
`minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java#specifications`). Le contrôle lit dans le schéma quels outils
publient `symbolId`
(`minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java#everyToolThatPublishesASymbolIdNamesTheToolThatProvidesIt`).

### Quand un client lit-il les textes du MCP, et que fait-il ensuite ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences :
« Les instructions du serveur MCP nomment l'outil d'entrée », « Un outil MCP qui exige
un identifiant de symbole dit d'où il vient »

```mermaid
sequenceDiagram
  autonumber
  actor A as "Agent IA"
  participant S as "MinosMcpServer"
  participant T as "MinosMcpTools"
  A->>S: initialize
  S-->>A: instructions (premier appel minos_projects, lecture seule)
  A->>T: tools/list
  T-->>A: descriptions sans jalon
  A->>T: minos_projects
  T-->>A: noms et identifiants
  A->>T: minos_find_symbols
  T-->>A: symboles, dont leur id
  A->>T: minos_find_usages (symbolId)
  T-->>A: usages
```

Le serveur n'impose pas cet enchaînement : les textes le rendent lisible
(`minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java#theServerInstructionsNameAListedEntryToolTheReadOnlyRuleAndTheLimitations`).

### Qui résout le nom qualifié d'un symbole, et que reçoit le backend ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« Un outil MCP qui désigne un symbole accepte son nom qualifié », « Un nom
qualifié absent ou ambigu est refusé sans exécuter l'outil »

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    tools["MinosMcpTools : dix outils"]
    designation["symbolDesignation : exactement un des deux arguments"]
    backend["MinosApplicationMcpBackend : opérations par identifiant"]
    unique["MinosApplicationMcpBackend.symbolIdOf : un seul candidat, ou refus"]
  end
  subgraph application["minos-application : ProjectQueryService"]
    local["localSymbolIds : symboles non externes de ce nom exact"]
    query["requêtes par identifiant"]
  end
  tools --> designation
  designation -->|"symbolId"| backend
  designation -->|"qualifiedName"| unique
  unique --> local
  unique -->|"identifiant"| backend
  backend --> query
```

Les requêtes du backend ne portent qu'un identifiant : rien ne change en aval de la résolution
(`minos-mcp/src/main/java/com/minos/mcp/McpToolArguments.java#symbolDesignation`,
`minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java#symbolIdOf`,
`minos-application/src/main/java/com/minos/application/ProjectQueryService.java#localSymbolIds`). Le schéma ne porte pas
la règle : les deux propriétés sont facultatives et leur description la dit
(`minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java#symbolProperties`).

### Comment les deux arguments deviennent-ils un identifiant ou un refus ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences :
« Un outil MCP qui désigne un symbole accepte son nom qualifié », « Un nom
qualifié absent ou ambigu est refusé sans exécuter l'outil »

```mermaid
flowchart TD
  debut(["Appel d'un des dix outils"]) --> combien{"symbolId et qualifiedName : combien sont présents ?"}
  combien -->|"zéro ou deux"| e1["Erreur : exactement un des deux"]
  combien -->|"un seul"| autres{"Tous les arguments sont valides ?"}
  autres -->|"non"| e0["Erreur d'argument habituelle"]
  autres -->|"oui, symbolId"| run(["Exécuter avec cet identifiant"])
  autres -->|"oui, qualifiedName"| cherche["Chercher les symboles non externes de ce nom"]
  cherche --> n{"Combien ?"}
  n -->|"0"| e2["Erreur : aucun symbole, voir minos_find_symbols"]
  n -->|"1"| run
  n -->|"2 ou plus"| e3["Erreur : n symboles, voir minos_find_symbols"]
```

Aucune branche d'erreur n'exécute l'opération, et aucune ne recopie le nom reçu
(`minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#anUnknownNameIsRefusedWithoutItsValue`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#anOverloadedNameIsRefusedWithTheNumberOfSymbols`).

### Par quelles parties passe une lecture de source ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« Le MCP rend une plage bornée d'une source du snapshot actif »

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    tools["minos-mcp : MinosMcpTools, minos_source"]
    cli["minos-cli : GetSourceCommand"]
  end
  subgraph intelligence["Intelligence de code : minos-application"]
    full["ProjectQueryService.getSource : fichier entier"]
    range["ProjectQueryService.readIndexedSource : appartenance, puis plage"]
    reader["LocalSourceReader"]
  end
  subgraph persistance["Persistance et secrets : minos-engine"]
    view["CodeKnowledgeReader.findFileSymbols"]
    opener["ConfinedFileOpener"]
  end
  cli --> full
  full --> reader
  tools --> range
  range -->|"1. fichier connu ?"| view
  range -->|"2. lecture"| reader
  reader --> opener
```

La voie de la CLI lit sans consulter le snapshot ; celle du MCP passe d'abord par lui
(`minos-application/src/main/java/com/minos/application/ProjectQueryService.java#readIndexedSource`,
`minos-application/src/main/java/com/minos/context/LocalSourceReader.java#range`). Les deux voies gardent la même ouverture confinée
(`minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java#openConfinedRegularFile`).

### Qu'est-ce qui est lu, et dans quel ordre ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences :
« Le MCP rend une plage bornée d'une source du snapshot actif », « Le MCP ne lit que les fichiers connus du snapshot
actif », « Une source rendue par le MCP déclare qu'elle vient du disque »

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant Q as ProjectQueryService
  participant V as CodeKnowledgeReader
  participant R as LocalSourceReader
  A->>T: minos_source(project, fileId, plage, maxTokens)
  T->>Q: readIndexedSource
  Q->>V: findFileSymbols(fileId, 1)
  alt aucun symbole dans ce fichier
    V-->>Q: liste vide
    Q-->>T: UsageException, texte fixe
    T-->>A: erreur d'argument, sans fileId
  else fichier connu du snapshot
    V-->>Q: un symbole
    Q->>R: read(fileId)
    alt fichier absent, lien ou illisible
      R-->>Q: vide ou refus
      Q-->>T: UsageException, même texte fixe
      T-->>A: erreur d'argument
    else fichier lu
      R-->>Q: lignes du disque
      Q-->>T: plage, snapshotId, limitation de provenance
      T-->>A: résultat d'outil
    end
  end
```

Le fichier n'est ouvert qu'après la réponse du snapshot
(`minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#aFileWithoutAnIndexedSymbolIsRefusedLikeAnAbsentOneAndNeverOpened`).

### Dans quel ordre les refus d'une lecture de source tombent-ils ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences :
« Le MCP ne lit que les fichiers connus du snapshot actif »

```mermaid
flowchart TD
  debut(["Appel de minos_source"]) --> bornes{"maxTokens et plage cohérents ?"}
  bornes -->|"non"| usage["Erreur d'argument : borne nommée"]
  bornes -->|"oui"| snapshot{"Snapshot actif présent ?"}
  snapshot -->|"non"| fixe["Erreur d'argument : texte fixe"]
  snapshot -->|"oui"| connu{"fileId, tel quel, porte un symbole ?"}
  connu -->|"non"| fixe
  connu -->|"oui"| ouvre["Ouverture confinée du fichier"]
  ouvre --> lu{"Fichier physique lu sous la racine ?"}
  lu -->|"non"| fixe
  lu -->|"oui"| debutPlage{"startLine dans le fichier ?"}
  debutPlage -->|"non"| usage
  debutPlage -->|"oui"| rend(["Plage, snapshotId, limitation"])
```

Les causes différentes d'un même texte ne se distinguent pas : la réponse ne dit pas si un fichier non indexé existe
(`minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anotherSpellingOfAFileIsRefusedAndNeverOpened`,
`minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anIndexedFileReplacedByALinkToAnUnindexedFileOfTheProjectIsRefused`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#everyFileThatIsNotServedGetsTheSameAnswer`).

### Quels ports le service de fraîcheur lit-il, et lesquels n'a-t-il pas ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences :
« La lecture de fraîcheur n'écrit rien et n'interroge aucun provider »

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    tool["MinosMcpTools, minos_snapshot_freshness"]
  end
  subgraph application["minos-application"]
    fresh["SnapshotFreshnessService"]
    plan["ProjectIndexingUseCase : plan à blanc"]
  end
  subgraph moteur["Indexation : minos-engine"]
    active["CodeKnowledgeSnapshotStore : identifiant actif"]
    baseline["ProjectFingerprintSnapshotStore : référence"]
    capture["ProjectFingerprintService"]
    registry["IndexerRegistry"]
  end
  tool --> fresh
  fresh --> active
  fresh --> baseline
  fresh --> capture
  plan --> baseline
  plan --> capture
  plan --> registry
```

Seul le plan à blanc touche au registre d'indexeurs ; le service de fraîcheur ne le reçoit pas
(`minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java#compare`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#noProviderIsSolicitedAndTheHomeIsLeftUntouched`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#anIndexingInProgressDoesNotDelayTheAnswer`).

### Quand l'arbre est-il lu, et quand le résultat est-il réutilisé ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences :
« Le MCP dit si les sources ont changé depuis l'indexation », « La lecture de fraîcheur n'écrit rien et n'interroge
aucun provider », « Une fraîcheur réutilisée est déclarée »

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant F as SnapshotFreshnessService
  participant B as ProjectFingerprintSnapshotStore
  participant C as ProjectFingerprintService
  A->>T: minos_snapshot_freshness(project, limit)
  T->>F: freshness
  alt aucun snapshot actif
    F-->>T: UNKNOWN, raison
  else comparaison de ce snapshot finie depuis moins de 5 secondes
    F-->>T: la même comparaison, coupée à limit
  else à comparer
    F->>B: loadActive
    alt référence absente, d'un autre snapshot ou illisible, ou racine absente
      F-->>T: UNKNOWN, raison, arbre non lu
    else référence du snapshot actif
      F->>C: capture(racine), puis compare
      C-->>F: fichiers ajoutés, modifiés, supprimés
      F->>F: garder 1000 chemins, truncated si plus de 1000 changements
      F->>F: buildDefinitionChanged seulement si un fichier a changé
      opt plus de chemins gardés que limit
        F->>F: couper à limit, truncated à vrai
      end
      F-->>T: FRESH ou STALE, compteurs complets, chemins, truncated
    end
  end
  T-->>A: résultat, limitation de délai
```

Des appels concurrents d'un même projet partagent une lecture de l'arbre, et le délai part de la fin de cette lecture
(`minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java#rememberedOrCompared`,
`minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#concurrentCallersShareOneReadOfTheTree`,
`minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#twoCallsWithinTheDelayReadTheTreeOnce`).
Quand `limit` vaut 1000, la seconde coupe ne joue pas : seul le nombre de changements déclare la liste incomplète
(`minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#aListCutAtTheLargestLimitIsDeclared`).

### Qu'est-ce qui fait passer un snapshot de FRESH à STALE ou UNKNOWN ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences :
« Le MCP dit si les sources ont changé depuis l'indexation »

```mermaid
stateDiagram-v2
  [*] --> UNKNOWN: aucun snapshot actif
  UNKNOWN --> FRESH: indexation réussie sur un arbre stable
  FRESH --> STALE: fichier ajouté, modifié ou supprimé
  STALE --> FRESH: nouvelle indexation, ou modification annulée
  FRESH --> UNKNOWN: import, référence illisible ou racine absente
  STALE --> UNKNOWN: import, référence illisible ou racine absente
```

MINOS ne gère aucune de ces transitions : il les constate à chaque lecture. `UNKNOWN` n'est jamais rendu comme `FRESH`
(`minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#theReferenceOfAnotherSnapshotIsNeverCompared`,
`minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#anUnknownStateCarriesAReasonAndNoCount`).

### Que fait `doctor` quand le stockage ne s'ouvre pas ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences :
« doctor rend son diagnostic quand le stockage ne s'ouvre pas », « Un échec d'amorçage du stockage renvoie à doctor »

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant D as DoctorCommand
  participant L as LazyApplication
  participant S as stockage
  participant H as HostDiagnosticsService
  U->>D: minos doctor
  D->>L: providers()
  L->>S: ouverture
  alt ouverture réussie
    S-->>L: backend
    L-->>D: providers, puis runs à reprendre
    D->>H: commandes, permissions, bac à sable
    D-->>U: rapport, storage AVAILABLE, verdict selon les providers
  else ouverture en échec
    S-->>L: échec, avec ou sans code
    L-->>D: OpenFailure
    D->>H: commandes, permissions, bac à sable
    D-->>U: rapport, storage UNAVAILABLE (code), sections non inspectées, ACTION_REQUIRED, code 1
  end
```

Les sondes de l'hôte ne dépendent pas de l'application : elles sont rendues dans les deux branches
(`minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorRendersTheSectionsOfTheHostAsWithAnOpenStorage`).
Un échec sans code rend `STORAGE_OPEN_FAILED`, et son message public sort sur stderr
(`minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorKeepsThePublicMessageOfAFailureWithoutACode`).
Toute autre commande laisse l'échec au lanceur, qui renvoie à `doctor` (V7).

### Que garde la lecture d'une plage de source ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « La mémoire d'une lecture de source
suit sa taille et non son nombre de lignes »

```mermaid
sequenceDiagram
  autonumber
  actor A as Appelant
  participant S as LocalSourceReader
  participant C as ConfinedFileOpener
  A->>S: read(fileId)
  S->>C: openConfinedRegularFile(racine, chemin relatif)
  alt chemin hors du projet, ou plus de 16 Mio
    S-->>A: refus, rien n'est gardé
  else source admise
    C-->>S: canal
    S->>S: texte aux fins de ligne normalisées
    S->>S: compter les lignes, puis noter le début de chacune
    S-->>A: SourceFile
    A->>S: range ou excerpt
    S-->>A: sous-chaîne, mêmes numéros et mêmes totaux
  end
```

Une source gardée coûte son texte et quatre octets par ligne, jamais un objet par ligne
(`minos-application/src/main/java/com/minos/context/LocalSourceReader.java#readWithNormalizedLineEnds`,
`minos-application/src/main/java/com/minos/context/LocalSourceReader.java#lineStarts`). La recherche de code, `minos_source` et le
corpus sémantique passent par cette lecture.

### Où l'ouverture s'arrête-t-elle quand le mot de passe PostgreSQL manque ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Un refus de configuration PostgreSQL
reste lisible en sortie publique »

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
    P-->>D: stockage ouvert, refus d'URL, ou échec classé par état SQL
  end
```

Dans les deux refus, aucune connexion n'est tentée. `LazyApplication` et la racine de composition sont omises (V24). Un
refus d'URL n'a pas de code : son texte sort sur stderr, sans l'URL
(`minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#doctorNamesTheTlsRuleAnExternalServerBreaks`).
Quels refus ont un code : V16 de [persistance-snapshots](persistance-snapshots.md). L'API Java, omise, remplace le message
d'un échec d'E/S à l'ouverture par celui de sa façade (V8) ; un fichier de mot de passe désigné par une valeur qui n'est pas
un chemin y reste une requête invalide
(`minos-api/src/test/java/com/minos/api/OpenFailureTranslationTest.java#aPasswordFileSettingThatIsNotAPathIsAnInvalidRequestThatEchoesNoValue`).

### Qui compare les réglages du code à leur documentation ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Chaque réglage de
configuration lu par MINOS est documenté »

```mermaid
flowchart LR
  subgraph code["Code principal du reactor"]
    SBC["StorageBackendConfiguration"]
    APP["MinosApplication"]
    AUTRES["autres classes qui déclarent un nom"]
  end
  subgraph gate["product-facts.py --check"]
    REL["declared_settings : relevé des noms"]
    EXC["INTERNAL_SETTINGS : liste fermée des noms internes"]
    CMP["check_settings : comparaison"]
  end
  PAGE["docs/user/configuration.md"]
  SBC --> REL
  APP --> REL
  AUTRES --> REL
  REL --> CMP
  EXC --> CMP
  PAGE --> CMP
```

Le relevé lit les modules nommés par le `pom.xml` racine, donc pas le plugin IntelliJ
(`scripts/docs/product-facts.py#declared_settings`). La comparaison précède le rendu du catalogue
(`scripts/docs/product-facts.py#render`). Les formes lues et la limite du relevé :
[gates qualité](../../../developer/quality-gates.md#catalogue-généré-product-factspy).

### Quand un nom de réglage est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Chaque réglage de configuration
lu par MINOS est documenté »

```mermaid
flowchart TD
  S(["Relevé et page"]) --> V{"Page présente et relevé non vide ?"}
  V -->|"non"| KO(["Refus nommé"])
  V -->|"oui"| N["Pour chaque nom du relevé, de la page ou de la liste fermée"]
  N --> C{"Déclaré dans le code ?"}
  C -->|"non"| KO
  C -->|"oui"| I{"Documenté, interne, ou les deux ?"}
  I -->|"aucun des deux"| KO
  I -->|"les deux"| KO
  I -->|"un seul"| OK(["Accepté"])
```

Tous les écarts sont rendus en une fois (`scripts/docs/product-facts.py#check_settings`). Une famille de la page, écrite
`MINOS_TEAM_KEY_<ID>`, vaut pour le préfixe déclaré (`scripts/docs/product-facts.py#documented_settings`). Où MINOS lit un
réglage, et dans quel ordre : [Configurer MINOS](../../../user/configuration.md#où-écrire-un-réglage).

### Comment l'aide générale est-elle rendue ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigence ajoutée par le changement
`aligner-la-reference-publique-sur-le-catalogue` : « L'aide générale nomme chaque commande publique acceptée »

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur du terminal
  participant L as MinosLauncher
  participant C as MinosCli
  participant R as MinosCliRunner
  alt minos --help
    U->>L: --help
    L->>C: usage()
    C-->>L: texte, une ligne au moins par commande publique
    L-->>U: stdout, code 0
  else minos mcp --help
    U->>L: mcp --help
    L->>R: isStatelessHelpRequest, runStatelessHelp
    R-->>L: usage de mcp
    L-->>U: stdout, code 0
  else commande inconnue
    U->>L: nom inconnu
    L->>R: run
    R->>C: run
    C-->>U: erreur d'usage sur stderr, code 2
  end
```

Aucune des deux aides n'ouvre `MINOS_HOME`. Les commandes acceptées sont celles de
`minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java#statelessHelpCommands`, plus les commandes publiques du lanceur,
`minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java#LAUNCHER_COMMANDS`. La commande interne du worker WSL2 n'est dans
aucune des deux listes ni dans l'aide. Le test compare le premier mot de chaque ligne, dans les deux sens, et exige en plus
la ligne `semantic projection` ; le second mot des autres lignes n'est pas comparé au routage. Une commande routée par le lanceur sans être dans
`LAUNCHER_COMMANDS` n'est pas vue.

### Comment les symboles de deux snapshots sont-ils appariés ?

Type : activité (flowchart) · Portée : existant vérifié · Exigences : « Un symbole déplacé de ligne n'est pas une
différence », « Une comparaison de snapshots déclare ce qu'elle ne peut pas dire »

```mermaid
flowchart TD
  a["Symboles du projet, sans les externes"] --> b{"nom qualifié présent ?"}
  b -- non --> c["compté non comparable"]
  b -- oui --> d["clé : genre, nom qualifié, signature, fichier, nom"]
  d --> e{"même clé des deux côtés ?"}
  e -- "oui, même nombre" --> f["inchangé"]
  e -- "oui, nombres différents" --> g["clé ambiguë"]
  e -- non --> h{"clé sans le fichier, unique des deux côtés ?"}
  h -- oui --> i["changé de fichier"]
  h -- non --> j{"clé sans la signature, unique des deux côtés ?"}
  j -- oui --> k["signature changée"]
  j -- non --> l["ajouté ou retiré"]
```

L'ordre des essais est fixe
(`minos-application/src/main/java/com/minos/application/SymbolPairing.java#pair`). « Unique » se juge sur tous les symboles du
snapshot, inchangés compris : une seconde déclaration à côté de la première est un ajout, pas un déplacement
(`minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#aSecondDeclarationNextToAnUnchangedOneIsAdded`).
Un symbole dont le fichier était inconnu n'est pas dit déplacé. La clé ne lit ni position ni `Symbol.id`
(`minos-application/src/main/java/com/minos/application/SymbolInventory.java#Key`).

### Quels types portent la comparaison de deux snapshots ?

Type : classes UML · Portée : existant vérifié · Exigences : les quatre de « Exigences »

```mermaid
classDiagram
  class SnapshotComparisonQuery {
    <<interface>>
    +compare(String project, Optional~String~ from, int limit) SnapshotComparison
  }
  class SnapshotComparison {
    +String projectId
    +int comparedSymbolCount
    +int ambiguousKeyCount
    +int uncomparableSymbolCount
    +boolean truncated
    +List~String~ limitations
  }
  class RetainedSnapshot {
    +String snapshotId
    +Optional~Instant~ publishedAt
    +boolean active
  }
  class SymbolDifferences {
    +int count
    +List~SymbolDifference~ items
  }
  class SymbolDifference {
    +SymbolKind kind
    +String qualifiedName
    +String signature
    +String file
    +Previous previous
  }
  class FileDifferences {
    <<sealed>>
  }
  class Compared
  class Unavailable {
    +Reason reason
  }
  SnapshotComparisonQuery ..> SnapshotComparison
  SnapshotComparison "1" --> "2" RetainedSnapshot : from, to
  SnapshotComparison "1" *-- "4" SymbolDifferences : added, removed, moved, signatureChanged
  SymbolDifferences "1" *-- "*" SymbolDifference
  SnapshotComparison "1" *-- "1" FileDifferences
  FileDifferences <|-- Compared
  FileDifferences <|-- Unavailable
```

`FileDifferences` est scellée : un lecteur ne peut pas prendre « non comparé » pour « aucun fichier changé »
(`minos-application/src/main/java/com/minos/application/FileDifferences.java#Unavailable`). Un nombre n'est jamais coupé ;
seule la liste l'est (`minos-application/src/main/java/com/minos/application/SymbolDifferences.java`).

### Que peut comparer un utilisateur du terminal ?

Type : cas d'utilisation (flowchart, adaptation UML) · Portée : existant vérifié · Exigences : « minos compare rend les
différences entre un snapshot conservé et l'actif », « Un snapshot qui n'est pas conservé est refusé explicitement »

```mermaid
flowchart LR
  u(["Utilisateur du terminal"])
  subgraph cli["CLI MINOS"]
    a(["Comparer l'index actif au précédent"])
    b(["Comparer l'index actif à un snapshot conservé"])
    c(["Lire les identifiants conservés dans un refus"])
  end
  u --> a
  u --> b
  a -. "aucun index antérieur" .-> c
  b -. "identifiant inconnu, effacé ou actif" .-> c
```

Il n'y a pas de commande de liste : le refus nomme les identifiants
(`minos-application/src/main/java/com/minos/application/SnapshotComparisonService.java#refused`). Ni le MCP ni l'API Java ne
comparent.

### Qui peut faire quoi avec la recherche dans les documents ?

Type : cas d'utilisation (flowchart, adaptation UML) · Portée : existant vérifié · Exigences : recherche dans les documents (voir
« Exigences »)

```mermaid
flowchart LR
  agent(["Client MCP (agent IA)"])
  dev(["Utilisateur du terminal"])
  java(["Code Java appelant"])
  subgraph minos["MINOS"]
    doc(["Chercher dans la documentation"])
    conf(["Chercher dans la configuration"])
    ecarter(["Écarter un fichier par .minosignore"])
  end
  agent --> doc
  agent --> conf
  dev --> doc
  dev --> conf
  dev --> ecarter
  java --> doc
  java --> conf
```

La portée est toujours demandée, jamais devinée ; les trois surfaces appellent le même service
(`minos-application/src/main/java/com/minos/application/semantic/DocumentSearchService.java#search`). Un agent lit ainsi des
fichiers que `minos_source` refuse ; celui qui gère le projet décide lesquels. Les contrôles d'admission sont dans
[recherche-semantique](recherche-semantique.md).

### Quelle partie lit le choix des outils MCP, et laquelle l'applique ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Le lancement du MCP choisit
les outils exposés », « Un choix d'outils MCP inconnu est refusé avant toute ouverture »

```mermaid
flowchart LR
  subgraph cli["minos-cli"]
    launcher["MinosLauncher"]
    line["McpCommandLine : lit --tools"]
    route["McpLaunchRoute"]
  end
  subgraph app["minos-app"]
    router["McpBackendRouter"]
    docker["DockerMcpTransport"]
  end
  subgraph mcp["minos-mcp"]
    server["MinosMcpServer"]
    profile["McpToolProfile : applique la liste"]
    tools["MinosMcpTools : ordre et refus"]
    fam["Six classes, une par famille d'outils"]
  end
  launcher --> line --> route
  router -. "implémente, par ServiceLoader" .-> route
  router --> server
  router --> docker
  docker -. "docker exec" .-> server
  server --> profile
  server --> tools --> fam
```

`minos-cli` ne dépend pas de `minos-mcp` : un test de l'assemblage tient les deux énumérations égales. Le filtre passe
avant la création du serveur
(`minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java#serve`) ; le SDK refuse ensuite tout autre outil.

### Que se passe-t-il entre `minos mcp --tools core` et la liste publiée ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié ; côté Docker, transport simulé · Exigences : « Le
lancement du MCP choisit les outils exposés », « Un conteneur qui ignore le choix d'outils MCP est refusé »

```mermaid
sequenceDiagram
  actor K as Client MCP
  participant L as McpCommandLine
  participant R as McpBackendRouter
  participant D as DockerMcpTransport
  participant S as MinosMcpServer
  K->>L: minos mcp --tools core
  alt choix refusé
    L-->>K: code 2, sortie standard vide
  else choix admis
    L->>R: run(home, CORE)
    alt backend natif
      R->>S: run(application, CORE)
      S-->>K: tools/list, quinze outils
    else backend Docker
      R->>D: run(configuration, CORE)
      D->>D: lire l'identifiant et l'étiquette du conteneur
      alt étiquette absente
        D-->>K: code 1, recréer le conteneur
      else étiquette présente
        D->>S: docker exec sur l'identifiant, arguments --tools core
        S-->>K: tools/list, quinze outils
      end
    end
  end
```

Le texte reçu n'est jamais transmis au conteneur : seule la valeur de l'énumération l'est. Pour `core`, la session s'ouvre
sur l'identifiant lu avec l'étiquette : le conteneur vérifié est celui qui sert
(`minos-app/src/main/java/com/minos/app/DockerMcpTransport.java#requireAcceptedTools`).

### Comment le choix devient-il un catalogue ou un refus ?

Type : flowchart (activité, adaptation UML) · Portée : existant vérifié · Exigences : « Sans choix, le catalogue MCP
complet est inchangé », « Un choix d'outils MCP inconnu est refusé avant toute ouverture », « Un conteneur qui ignore le
choix d'outils MCP est refusé »

```mermaid
flowchart TD
  a["arguments après mcp"] --> b{"aucun ?"}
  b -- oui --> all["catalogue complet"]
  b -- non --> c{"exactement --tools et une valeur admise ?"}
  c -- non --> x["code 2, home non ouvert"]
  c -- "all" --> all
  c -- "core" --> d{"backend Docker ?"}
  d -- non --> core["catalogue réduit"]
  d -- oui --> e{"l'image déclare core ?"}
  e -- oui --> core
  e -- non --> y["code 1, aucune session"]
```

Pour le catalogue complet, l'étiquette n'est pas lue : un conteneur ancien répond comme avant.

### Quels types portent le choix des outils MCP ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Le lancement du MCP choisit les outils
exposés », « Un catalogue MCP réduit contient tout outil que ses textes nomment »

```mermaid
classDiagram
  class McpLaunchRoute {
    <<interface>>
    +run(Path home, McpToolSelection tools) int
  }
  class McpToolSelection {
    <<enumeration>>
    ALL
    CORE
    +value() String
  }
  class McpToolProfile {
    <<enumeration>>
    ALL
    CORE
    +exposes(String toolName) boolean
    +value() String
  }
  class MinosMcpTools {
    +int TOOL_COUNT
    +specifications() List
  }
  McpLaunchRoute ..> McpToolSelection
  McpToolSelection .. McpToolProfile : mêmes noms, test de minos-app
  McpToolProfile ..> MinosMcpTools : retient une partie du catalogue
```

Invariant : la liste réduite contient tout outil que ses descriptions, ses schémas, ses messages ou les instructions du
serveur nomment (`minos-mcp/src/main/java/com/minos/mcp/McpToolProfile.java#exposes`).

### Que choisit la personne qui configure un client MCP ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant vérifié · Exigences : « Le lancement du MCP
choisit les outils exposés », « Sans choix, le catalogue MCP complet est inchangé »

```mermaid
flowchart LR
  u(["Utilisateur"])
  a(["Assistant IA"])
  subgraph mcp["MINOS MCP"]
    complet(["Publier le catalogue complet"])
    reduit(["Publier la liste réduite"])
    appel(["Appeler un outil publié"])
  end
  u -->|"par défaut"| complet
  u -->|"--tools core"| reduit
  a --> appel
```

La liste réduite allège le catalogue. Elle ne protège rien, et aucun effet sur la réussite d'un assistant n'est mesuré.

### Où l'étiquette du conteneur est-elle posée et lue ?

Type : flowchart (déploiement, adaptation UML) · Portée : existant vérifié par contrat sur les Dockerfiles ; essai sur une
image construite non fait · Exigence : « Un conteneur qui ignore le choix d'outils MCP est refusé »

```mermaid
flowchart LR
  subgraph poste["Poste"]
    cli["minos mcp"]
    subgraph moteur["Docker"]
      new["Conteneur d'une image récente<br/>étiquette io.minos.mcp.tools = all,core"]
      old["Conteneur d'une image antérieure<br/>sans étiquette"]
    end
  end
  cli -- "docker inspect, puis docker exec" --> new
  cli -- "docker inspect, refus si core" --> old
```

L'étiquette est écrite dans `docker/Dockerfile.mcp` et sur les étapes `query` et `admin` de
`docker/Dockerfile.mcp.release`.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite | nom sensible prouvé de bout en bout sur le MCP seul ; ambigu, vide, trop long au niveau du résolveur | V1, V2, V4 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectReferenceErrorTest.java#aReferenceShapedLikeAPathOrASecretGetsAnActionableErrorThatDoesNotEchoIt`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectReferenceErrorTest.java#everyUnresolvedReferenceNamesTheListingToolAndNeverTheCliCommand`, `minos-cli/src/test/java/com/minos/cli/ProjectReferenceErrorTest.java#aPathShapedReferenceIsReportedAsUnknownWithTheWayToFixIt`, `minos-api/src/test/java/com/minos/api/ProjectReferenceErrorApiTest.java#aPathShapedReferenceIsAnInvalidRequestWithAnActionableMessageAndNoCause`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectResolverTest.java#publicMessageOfAnAmbiguousNameIsRedactedOnlyWhenTheNameIsSensitive` | partielle |
| Les échecs d'usage et de configuration connus du MCP sont diagnostiquables | tous | V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectReferenceErrorTest.java#aNameNotFoundBesideAnUnreadableRegistryEntryCountsThemAndSaysExistenceCannotBeEstablished`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpTypedErrorsTest.java#aTeamToolSaysThatATeamTokenIsRequiredWithoutEchoingAnyToken` | couverte |
| Les échecs internes restent opaques et sans fuite | tous | V1, V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpErrorRedactionTest.java#internalBackendFailureNeverReturnsOperationalDetails`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpErrorRedactionTest.java#anUnexpectedFailureIsTheGenericErrorWithoutItsMessage` | couverte |
| Un échec d'outil MCP est diagnostiquable par l'opérateur sans exposer son message | tous | V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpFailureLoggingTest.java#anOpaqueFailureLogsTheToolAndBothClassesButNeitherTheMessageNorTheArguments`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpFailureLoggingTest.java#aFailureWithoutACauseNamesItselfAsItsRoot` | couverte |
| Le statut MCP n'a aucun effet de bord | inspection réelle par les commandes explicites non prouvée | V6 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpReadOnlyHomeTest.java#statusAndStructureNeverInspectTheProviderRuntimesNorChangeTheHome` | partielle |
| L'état d'exécution des runtimes n'est jamais présenté comme inspecté par le statut MCP | tous par tests unitaires (le golden masque la valeur, E2) | V6 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpReadOnlyHomeTest.java#theProfilesDeclareTheRuntimeStateAsNotInspectedAndNeverSimulateAState`, `minos-mcp/src/test/java/com/minos/mcp/ProviderProfilesKeyOrderTest.java#everyProfileKeepsItsDeclaredKeyOrderAndSortedCapabilities` | couverte |
| Le statut d'index ne dépend pas de la découverte du dépôt | commandes de structure prouvées pour la vue de structure seulement | V6 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProjectStatusWithoutDiscoveryTest.java#theStatusNeverCallsTheDiscoveryWhereTheStructureViewDoes`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpIndexStatusWithoutDiscoveryTest.java#indexStatusAnswersWithoutDiscoveringTheRepositoryEvenWhenDiscoveryWouldFail` | partielle |
| Une combinaison de bornes acceptée par le schéma publié n'est pas refusée par les défauts | tous | — | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpHybridContextBoundsTest.java#theDefaultPerDocumentCapIsBoundedByMaxTokens`, `minos-cli/src/test/java/com/minos/cli/command/IdeIntelligenceCommandTest.java` | couverte |
| Tout échec d'ouverture de l'API Java est une erreur publique classée et redactée | « aucune ressource conservée » non prouvé (E3) | V1, V8, V9 | `minos-api/src/test/java/com/minos/api/OpenFailureTranslationTest.java#theOpeningFailuresAreClassifiedLikeEveryOtherCall`, `minos-api/src/test/java/com/minos/api/OpenFailureTranslationTest.java#aSensitiveOpeningMessageIsRedactedAndNoCauseIsAttached` | partielle |
| Une erreur d'exécution d'une opération IDE n'est pas rapportée comme un échec de démarrage | tous | V1, V7 | `minos-cli/src/test/java/com/minos/cli/command/IdeIntelligenceCommandTest.java#anIoFailureOfAServiceIsAnExecutionErrorNotABootstrapFailure`, `minos-cli/src/test/java/com/minos/cli/LazyWiringGuardTest.java#anOpenFailureIsStillReportedAsABootstrapFailureByEveryCommandThatNeedsTheApplication` | couverte |
| Un chemin absolu masqué par une séquence de contrôle ou accolé à un mot est détecté | tous | V1 | `minos-domain/src/test/java/com/minos/diagnostics/PublicErrorMessagesTest.java#anAbsolutePathBehindAnAnsiSequenceIsRejected`, `minos-domain/src/test/java/com/minos/diagnostics/PublicErrorMessagesTest.java#aWindowsDriveGluedToAWordIsRejected` | couverte |
| Un chemin relatif n'est pas pris pour un chemin absolu | tous | V1 | `minos-domain/src/test/java/com/minos/diagnostics/PublicErrorMessagesTest.java#aRelativeMultiSegmentPathIsPublishedUnchanged`, `minos-domain/src/test/java/com/minos/diagnostics/PublicErrorMessagesTest.java#aDomainNameIsNotMistakenForAnAbsolutePath` | couverte |
| Un argument MCP absent du schéma publié est refusé | tous, en STDIO réel et sur tout le catalogue | V2 | `minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java#unknownArgumentIsRefusedOverStdioWithoutEchoingCallerValues`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUnknownArgumentTest.java#everyToolRefusesAnUnknownKeyWithoutRunningItsOperation` | couverte |
| Le refus d'un argument inconnu n'expose aucune valeur d'argument | tous | V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUnknownArgumentTest.java#theRefusalNamesTheFirstUnknownKeyInNaturalOrderAndNeverItsValue`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUnknownArgumentTest.java#anAbsolutePathShapedKeyYieldsTheGenericErrorWithoutTheKey` | couverte |
| Le MCP n'expose pas la racine absolue d'un projet | tous (plugin par un JSON simulé) | V1 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectRootExposureTest.java#projectStructureRendersTheRootDirectoryNameNotTheAbsolutePath`, `minos-app/src/test/resources/characterization/mcp.golden` | couverte |
| Un run d'indexation en échec donne une erreur actionnable sans chemin absolu | code de sortie 1 non vérifié par une exécution de la CLI | — | `minos-cli/src/test/java/com/minos/cli/operations/IndexRunFailureMessageTest.java` | partielle |
| Un échec de provider nomme ses traces sans chemin absolu | dépendance non accordable simulée par un fichier absent | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessIndexerExecutorArtifactPreservationTest.java#hostileProviderFailureWithNonEmptyDirectoryStillRestoresPreexistingArtifact`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsSandboxAclAndProbeRefusalTest.java#aRefusedDependencyIsNamedByItsFileNameWithoutItsDirectory` | partielle |
| Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire | tous | V6 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#noToolFailsInternallyOnAWriteProtectedHome`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#theRuntimeSessionsAreListedOnAWriteProtectedHome` | couverte |
| L'erreur opaque d'un outil MCP porte la référence de sa trace | tous | V2 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#theResponseAndTheStderrLineShareTheReferenceAndTheLineNamesTheOriginInMinosCode`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpInternalFailureTraceTest.java#aMessageCarryingAPathAndATokenReachesNeitherTheResponseNorTheLine` | couverte |
| Un échec d'exécution de la CLI est tracé quand le journal privé est actif | tous | V1, V7 | `minos-cli/src/test/java/com/minos/cli/CliInternalFailureTraceTest.java#anUnexpectedFailureKeepsItsErrorLineAndAddsTheReferenceOfItsJournalEntry`, `minos-cli/src/test/java/com/minos/cli/CliInternalFailureTraceTest.java#withoutTheSettingTheOutputIsUnchangedAndNothingIsWritten`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliTextOutputsAreUnchanged`, `minos-cli/src/test/java/com/minos/cli/CliInternalFailureTraceTest.java#anUnknownProjectIsAPublicErrorAndLeavesNoEntryNorReferenceLine`, `minos-cli/src/test/java/com/minos/cli/CliInternalFailureTraceTest.java#aUsageErrorAnswersWithCode2AndLeavesNoEntry` | couverte |
| Un échec interne de l'API Java est tracé sans changer l'exception publique | tous | V1, V8 | `minos-api/src/test/java/com/minos/api/MinosApiInternalFailureTraceTest.java#anExecutionFailureIsTracedAndTheCallerGetsACauseFreeException`, `minos-api/src/test/java/com/minos/api/MinosApiInternalFailureTraceTest.java#anInvalidRequestIsNotTraced` | couverte |
| Le MCP ne rend comme erreur d'argument que l'erreur d'usage explicite | tous | V3 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUsageErrorTest.java#everyDocumentedInvalidInputIsAnActionableUsageErrorAndNeverTheOpaqueError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUsageErrorTest.java#aPlainIllegalArgumentExceptionOfAServiceIsAnInternalFailureNotAnArgumentError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUsageErrorTest.java#aUsageErrorWhoseMessageCarriesAnAbsolutePathIsTheOpaqueError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUsageErrorTest.java#anUnknownSymbolKindIsAnArgumentErrorThatNamesTheArgumentWithoutTheValue` | couverte |
| L'API Java ne classe en requête invalide que l'erreur d'usage explicite | tous | V3, V8, V9 | `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#aNullParameterIsAnInvalidRequestThatNamesTheParameter`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#aPlainIllegalArgumentExceptionOfAServiceIsAnExecutionFailureWithoutCauseAndIsTraced`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#anUnknownProjectIsAnInvalidRequestWithThePublicMessage`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#anUnknownDocumentStaysAnInvalidRequestWithoutADiagnosticLine` | couverte |
| Une indisponibilité non classée de l'API Java est tracée | 2/3 (« refus attendu du service » sans test : `RefusedException` est inatteignable depuis l'API) | V1, V8 | `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#anIllegalStateOfAServiceIsUnavailableAndTracedWithoutItsMessage`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#anUnavailabilityClassifiedByTheFacadeLeavesNoDiagnosticLine`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#theIndexReplacedDuringAReadIsUnavailableWithItsPublicMessageAndNoDiagnosticLine` | partielle |
| Les erreurs d'usage de chaque surface sont tenues par une table testée | table du MCP prouvée ; côté API, cas de `MinosApiUsageErrorTest` seulement, sans table par méthode de façade | V3 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpUsageErrorTest.java#everyDocumentedInvalidInputIsAnActionableUsageErrorAndNeverTheOpaqueError`, `minos-api/src/test/java/com/minos/api/MinosApiUsageErrorTest.java#aUsageErrorIsAnInvalidRequestAndLeavesNoDiagnosticLine` | partielle |
| Les codes de sortie de la CLI ont une seule définition | 2/3 (« aucun alias » prouvé pour le code Java par l'absence des champs dans `FindSymbolCommand` ; la recherche dans `docs/` n'est pas rejouée en CI) | V4, V7 | `minos-cli/src/test/java/com/minos/cli/support/CliExitCodesTest.java#exitCodesKeepTheirPublishedValues`, `minos-cli/src/test/java/com/minos/cli/support/CliExitCodesTest.java#noCommandDeclaresAnExitCodeAlias`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliTextOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged` | partielle |
| Les codes de sortie de la surface d'exploration suivent ceux de la CLI | tous | — | `minos-app/src/test/java/com/minos/app/ExitCodeContractParityTest.java#explorerExitCodesFollowTheCliContract`, `minos-app/src/test/java/com/minos/app/ExitCodeContractParityTest.java#divergentValueIsRefusedByName`, `minos-app/src/test/java/com/minos/app/ExitCodeContractParityTest.java#codeUnknownToTheCliIsRefusedByName` | couverte |
| La CLI ne recopie pas à l'identique un résumé applicatif | 2/3 (« miroirs supprimés » vérifié sur les classes imbriquées de `RemoteIndexOperations` seulement, pas sur tout `minos-cli/src/main`) | — | `minos-cli/src/test/java/com/minos/cli/operations/RemoteIndexOperationsShapeTest.java#theRemotePortDeclaresNoStrictMirrorOfAnApplicationSummary`, `minos-cli/src/test/java/com/minos/cli/command/RemoteIndexCommandTest.java#rendersProjectRelativeRootInJsonAndTextOutput`, `minos-cli/src/test/java/com/minos/cli/operations/LocalRemoteIndexOperationsIntegrationTest.java#remoteRevisionFlowsThroughWorkerTransportStagingAndAtomicLocalSnapshot`, `minos-application/src/test/java/com/minos/application/remote/RemoteSummaryValidationTest.java#artifactEvidenceWithABlankDigestIsRefusedByName` | partielle |
| Une vue conservée de la CLI couvre toutes les composantes de son résumé | tous | — | `minos-cli/src/test/java/com/minos/cli/operations/CliViewParityTest.java#everyKeptViewCoversEveryComponentOfItsSummary`, `minos-cli/src/test/java/com/minos/cli/operations/CliViewParityTest.java#aComponentAddedToTheSummaryAloneIsRefused`, `minos-cli/src/test/java/com/minos/cli/operations/CliViewParityTest.java#anExclusionWithoutAReasonIsRefused`, `minos-cli/src/test/java/com/minos/cli/operations/CliViewParityTest.java#aStaleExclusionIsRefused` | couverte |
| Le nom d'un projet n'agit pas sur le terminal | tous | V10 | `minos-cli/src/test/java/com/minos/cli/command/DoctorCommandResumableRunsTest.java#theNameOfAProjectCannotDriveTheTerminalNorForgeAVerdict`, `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#aControlSequenceInTheNameIsReplacedInEveryTextOutput`, `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#anOrdinaryNameIsShownUnchangedInEveryTextOutput`, `minos-cli/src/test/java/com/minos/cli/command/ProjectNameTextOutputTest.java#theJsonOutputKeepsTheOriginalNameEscaped`, `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#theNameOfAProjectLeftByARemovedMountCannotDriveTheTerminal`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#theTextReportsNeutraliseTheNameOfTheProjectAndOfItsRootModule`, `minos-application/src/test/java/com/minos/output/ArchitectureResultRendererProjectNameTest.java#aGraphForATerminalNeutralisesTheNameAndTheSharedGraphIsUnchanged` | couverte |
| Une valeur lue dans un dépôt n'agit pas sur le terminal | tous | V10 | `minos-cli/src/test/java/com/minos/cli/command/RepositoryValueTextOutputTest.java#aControlSequenceInAValueIsReplacedInEveryTextOutput`, `minos-cli/src/test/java/com/minos/cli/command/RepositoryValueTextOutputTest.java#anOrdinaryPathIsShownUnchangedInEveryTextOutput`, `minos-cli/src/test/java/com/minos/cli/command/RepositoryValueTextOutputTest.java#theJsonOutputKeepsTheOriginalValueEscaped`, `minos-cli/src/test/java/com/minos/cli/command/RepositoryValueTextOutputTest.java#theRuntimeReportsNeutraliseTheObservedSymbol`, `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#theRootsOfTheMappingCannotDriveTheTerminal`, `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java#aControlSequenceInABareValueIsReplaced`, `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java#aGraphForATerminalNeutralisesEveryModuleAndTheSharedGraphIsUnchanged` | couverte |
| Une valeur entre guillemets est échappée sans perte dans le texte | tous | V10 | `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java#aControlSequenceInAQuotedValueIsEscaped`, `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java#aSupplementaryFormatCharacterIsEscapedAsItsSurrogatePair`, `minos-application/src/test/java/com/minos/output/RepositoryValueTextOutputTest.java#anOrdinaryValueIsShownUnchanged`, `minos-application/src/test/java/com/minos/output/json/DeterministicJsonEncodingTest.java#moreCharactersCanBeEscapedWithoutChangingTheValue` | couverte |
| Une erreur du lanceur n'agit pas sur le terminal | tous | V10 | `minos-cli/src/test/java/com/minos/cli/PublicCliDiagnosticTest.java#aFormatCharacterInAFailureIsReplacedByTheLauncherAndTheDockerBootstrap`, `minos-cli/src/test/java/com/minos/cli/PublicCliDiagnosticTest.java#launcherAndDockerBootstrapUseTheSharedPublicRedactionPolicy` | couverte |
| Un avertissement n'agit pas sur le terminal | tous | V10 | `minos-engine/src/test/java/com/minos/discovery/UnreadableMarkerDiscoveryTest.java#aControlCharacterInTheNameOfAnUnreadableFileIsReplacedInTheTrace`, `minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWorkspaceFilesUnreadableDirectoryTest.java#aControlCharacterInTheNameOfASkippedDirectoryIsReplacedInTheTrace` | couverte |
| Le MCP liste les projets enregistrés sans chemin absolu | tous | V11, V12 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#twoRegisteredProjectsAreListedInIdentifierOrderWithTheNameOfTheirRootOnly`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#anEmptyRegistryIsAnEmptyListNotAnError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#aProjectWhoseRootIsGoneIsListedAsUnavailable`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#theProjectsAreListedOnAWriteProtectedHome`, `minos-application/src/test/java/com/minos/application/ProjectInspectionServiceStatusInventoryTest.java#theStatusInventoryListsTheProjectWithoutTheDiscoveryThatTheInventoryRuns` | couverte |
| La liste des projets du MCP isole une entrée de registre illisible | tous | V12, V13 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#aTruncatedEntryIsAnUnreadableRowBesideTheHealthyProject`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#twoRegisteredProjectsAreListedInIdentifierOrderWithTheNameOfTheirRootOnly`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#aRegistryThatCannotBeListedIsAnErrorThatNamesItWithoutAPath` | couverte |
| La liste des projets du MCP est bornée | tous | V12 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#aThousandProjectsAreAllListed`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#theProjectBeyondAThousandIsCountedAndTheFirstIdentifiersAreKept`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpProjectsTest.java#anArgumentIsRefused` | couverte |
| La description d'un outil MCP ne cite aucun jalon interne | tous | V14 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java#noToolDescriptionIsBlankOrCitesAnInternalMilestone`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java#theMilestoneCheckNamesTheToolThatCitesOne`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java#theMilestoneCheckAcceptsWordsThatAreNotMilestones` | couverte |
| Un outil MCP qui exige un identifiant de symbole dit d'où il vient | tous | V15 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java#everyToolThatPublishesASymbolIdNamesTheToolThatProvidesIt` | couverte |
| Les instructions du serveur MCP nomment l'outil d'entrée | tous, en STDIO réel | V14, V15 | `minos-app/src/test/java/com/minos/app/mcp/MinosMcpServerIntegrationTest.java#theServerInstructionsNameAListedEntryToolTheReadOnlyRuleAndTheLimitations` | couverte |
| Un outil MCP qui désigne un symbole accepte son nom qualifié | tous | V16, V17 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#aUniqueQualifiedNameGivesTheAnswerOfTheIdentifier`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#everyToolThatPublishesASymbolIdAnswersTheSameByQualifiedName`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#everyToolThatPublishesASymbolIdPublishesTheQualifiedNameAndRequiresNeither`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#bothArgumentsAreRefusedWithoutRunningTheTool`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#noneOfTheTwoArgumentsIsRefusedWithoutRunningTheTool` | couverte |
| Un nom qualifié absent ou ambigu est refusé sans exécuter l'outil | tous | V16, V17 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#anUnknownNameIsRefusedWithoutItsValue`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#anOverloadedNameIsRefusedWithTheNumberOfSymbols`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#aNameCarriedByAnExternalSymbolOnlyIsRefusedAsUnknown`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpQualifiedNameTest.java#aNameSharedWithAnExternalSymbolDesignatesTheLocalOne`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceQualifiedNameTest.java#onlyTheSymbolsOfTheProjectThatCarryTheExactNameAreReturned` | couverte |
| Le MCP rend une plage bornée d'une source du snapshot actif | tous | V18, V19 | `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#theRequestedLinesAreReturnedExactly`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#aRangeThatCoversTheFileReturnsEveryLine`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#contentBeyondTheBudgetIsCutAndTheLastReturnedLineIsStated`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#aSingleLineIsTheFullFileOnlyWhenItIsNotCut`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#aRangeThatStartsAfterTheLastLineIsRefused`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#aRequestedRangeIsRenderedWithItsSnapshotAndItsProvenance`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#withoutARangeTheWholeFileIsReturned`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#theDefaultBudgetAndTheAcceptedBoundsApply`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#aBudgetOutsideItsBoundsIsAnArgumentError`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#anInvalidRangeIsAnArgumentErrorThatNamesTheBound` | couverte |
| Le MCP ne lit que les fichiers connus du snapshot actif | tous | V19, V20 | `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#aFileWithoutAnIndexedSymbolIsRefusedLikeAnAbsentOneAndNeverOpened`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anotherSpellingOfAFileIsRefusedAndNeverOpened`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anIndexedFileIsReadOnce`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anIndexedFileReplacedByALinkToAnOutsideFileIsRefused`, `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#anIndexedFileReplacedByALinkToAnUnindexedFileOfTheProjectIsRefused`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java#everyFileThatIsNotServedGetsTheSameAnswer` | couverte |
| Une source rendue par le MCP déclare qu'elle vient du disque | tous | V19 | `minos-application/src/test/java/com/minos/application/ProjectQueryServiceIndexedSourceTest.java#theAnswerDeclaresTheDiskAndTheSnapshotEvenWhenTheFileChanged` | couverte |
| Le MCP dit si les sources ont changé depuis l'indexation | tous | V22, V23 | `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#anUnchangedTreeIsFresh`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#aModifiedFileIsNamedByItsRelativePath`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#anAddedAndARemovedFileAreCountedApart`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#theSampleIsBoundedAndTheCountsAreNot`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#aListCutAtTheLargestLimitIsDeclared`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#anotherBuildHashWithoutAChangedFileIsFresh`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#aSnapshotWithoutAReferenceIsUnknown`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#changedFilesAreCountedAndNamedWithoutTheRoot` | couverte |
| La lecture de fraîcheur n'écrit rien et n'interroge aucun provider | tous | V21, V22 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#theFreshnessIsReadOnAWriteProtectedHome`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#noProviderIsSolicitedAndTheHomeIsLeftUntouched`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSnapshotFreshnessTest.java#anIndexingInProgressDoesNotDelayTheAnswer` | couverte |
| Une fraîcheur réutilisée est déclarée | tous | V22 | `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#twoCallsWithinTheDelayReadTheTreeOnce`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#aCallAfterTheDelayReadsTheTreeAgain`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#theAnswerOfAnotherSnapshotIsNeverReused`, `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java#everyAnswerDeclaresTheReuseDelay` | couverte |
| doctor rend son diagnostic quand le stockage ne s'ouvre pas | tous | V24 | `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorRendersItsTextReportWithTheCodeOfTheCause`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorRendersItsJsonReportWithTheCodeOfTheCause`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorRendersTheSectionsOfTheHostAsWithAnOpenStorage`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorSaysThatAnOpenStorageIsAvailable`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorPublishesNothingOfTheCause`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#doctorKeepsThePublicMessageOfAFailureWithoutACode`, `minos-app/src/test/java/com/minos/app/PostgresUnavailableDoctorTest.java#doctorNamesTheCauseInBothFormatsAndPublishesNoConnectionSetting` | couverte |
| Un échec d'amorçage du stockage renvoie à doctor | tous | V7, V24 | `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#anotherCommandNamesTheCauseAndRefersToDoctor`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#anotherCommandKeepsThePublicMessageOfAFailureWithoutACode`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#aRouteThatOpensTheStorageItselfRefersToDoctorToo`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#helpAndAUsageErrorDoNotOpenTheStorage`, `minos-app/src/test/java/com/minos/app/PostgresUnavailableDoctorTest.java#anotherCommandFailsWithTheClassifiedCause` | couverte |
| La mémoire d'une lecture de source suit sa taille et non son nombre de lignes | 4/4, le premier en JVM fille | V25 | `minos-application/src/test/java/com/minos/context/LocalSourceReaderHeapTest.java#aRangeAtTheEndOfTheLargestSourceMadeOfShortLinesIsRead`, `minos-application/src/test/java/com/minos/context/LocalSourceReaderTest.java#aSourceIsReadUpToTheLimitOfSizeAndRefusedBeyond`, `minos-application/src/test/java/com/minos/context/LocalSourceReaderTest.java#everyRangeAndExcerptIsThatOfAReadingLineByLine`, `minos-application/src/test/java/com/minos/context/LocalSourceReaderTest.java#charactersBeyondAsciiAndInvalidSequencesAreThoseOfAReadingLineByLine` | couverte |
| Un refus de configuration PostgreSQL reste lisible en sortie publique | tous ; « Autre commande » en deux parties : le code avec le produit assemblé, la ligne d'échec avec un échec injecté | V24, V26 | `minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#doctorNamesAnAbsentPasswordFileInBothFormatsWithoutItsPath`, `minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#anotherCommandFailsWithTheCodeOfTheUnavailablePassword`, `minos-cli/src/test/java/com/minos/cli/StorageUnavailableCliTest.java#anotherCommandNamesAnUnavailablePassword`, `minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#doctorNamesTheSettingWhoseUrlLacksTheExpectedPrefix`, `minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#doctorNamesTheTlsRuleAnExternalServerBreaks`, `minos-app/src/test/java/com/minos/app/PostgresConfigurationRefusalTest.java#doctorWithholdsOnlyTheNameOfAParameterThatLooksLikeASecret`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyShapeTest.java#theNameOfAParameterThatLooksLikeASecretIsWithheldAndTheRefusalStaysReadable`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyShapeTest.java#whatHasNotTheShapeOfAParameterNameIsWithheld` | couverte |
| Chaque réglage de configuration lu par MINOS est documenté | tous | V27, V28 | `scripts/docs/test_product_facts.py#test_a_setting_absent_from_the_page_is_refused_with_its_source`, `scripts/docs/test_product_facts.py#test_a_whole_property_literal_is_a_setting_wherever_it_stands`, `scripts/docs/test_product_facts.py#test_a_token_declared_in_a_set_is_a_setting_and_a_diagnostic_code_is_not`, `scripts/docs/test_product_facts.py#test_a_family_is_compared_with_and_without_its_last_underscore`, `scripts/docs/test_product_facts.py#test_a_documented_name_that_the_code_does_not_declare_is_refused`, `scripts/docs/test_product_facts.py#test_an_internal_name_is_accepted_and_a_useless_exception_is_refused`, `scripts/docs/test_product_facts.py#test_an_absent_page_is_refused`, `scripts/docs/test_product_facts.py#test_sources_without_any_setting_are_refused`, `scripts/docs/test_product_facts.py#test_the_real_help_is_read_and_the_catalogue_is_current` | couverte |
| La documentation dit d'où chaque réglage est lu | tous par relecture contre le code, comme l'exigence le demande ; aucun test | — | `docs/user/configuration.md`, `docs/user/README.md`, `docs/user/troubleshooting.md` | couverte |
| L'aide générale nomme chaque commande publique acceptée | tous | V29 | `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java#theTopLevelHelpHasTheLinesOfTheLauncherCommandsWithoutOpeningMinosHome`, `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java#theCommandTableMatchesTheTopLevelUsage`, `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java#aCommandWithoutItsOwnLineIsNamed`, `minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java#aLineWithoutAnAcceptedCommandIsNamed`, `minos-cli/src/test/java/com/minos/cli/WslWorkerLaunchTest.java` | couverte |
| minos compare rend les différences entre un snapshot conservé et l'actif | tous | V31, V32 | `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#anAddedARemovedAndAChangedSymbolAreEachInTheirList`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#aSymbolInAnotherFileIsMovedNeitherAddedNorRemoved`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#theListsAreCutAndTheCountsAreNot`, `minos-cli/src/test/java/com/minos/cli/command/CompareCommandTest.java#theLimitIsBoundedBeforeTheServiceIsCalled`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliCompareOutputsAreUnchanged` | couverte |
| Un symbole déplacé de ligne n'est pas une différence | tous | V30 | `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#shiftedLinesWithOtherIdentifiersAreNoDifference`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#anotherNumberOfSymbolsUnderOneKeyIsAmbiguousAndInNoList`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliCompareOutputsAreUnchanged` | couverte |
| Une comparaison de snapshots déclare ce qu'elle ne peut pas dire | tous | V30, V31 | `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#theChangedFilesComeFromTheTwoFingerprints`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#aMissingFingerprintMakesTheFilesUnavailableNotEmpty`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#symbolsWithoutAQualifiedNameAreCountedAndInNoList` | couverte |
| Un snapshot qui n'est pas conservé est refusé explicitement | tous | V32 | `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#anUnknownSnapshotIsRefusedWithTheRetainedOnes`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#aProjectIndexedOnceHasNothingToCompare`, `minos-application/src/test/java/com/minos/application/SnapshotComparisonServiceTest.java#aSnapshotDeletedSinceItWasListedIsRefusedWithWhatIsLeft`, `minos-cli/src/test/java/com/minos/cli/command/CompareCommandTest.java#everyRefusalExitsWithOneAndPrintsNoReport` | couverte |
| Une recherche dans la documentation et la configuration est offerte sur demande | 4/4 | V6, V33 | `minos-app/src/test/java/com/minos/app/application/DocumentSearchSurfacesTest.java#theThreeSurfacesReturnTheSameSections`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSearchDocumentsTest.java#aMissingOrUnknownScopeIsAnArgumentErrorThatNamesBoth`, `minos-cli/src/test/java/com/minos/cli/command/IdeIntelligenceCommandTest.java#theScopeOfADocumentSearchIsRequiredAndNamed`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSearchDocumentsTest.java#noOtherSearchReturnsAPage`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSearchDocumentsTest.java#nothingIsWrittenInTheHomeNorInTheProject` | couverte |
| Le MCP ne lit que les fichiers connus du snapshot actif | scénario ajouté : page trouvée par la recherche dans la documentation | V19, V20 | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSearchDocumentsTest.java#aPageFoundHereIsStillRefusedByTheSourceTool` | couverte |
| Le lancement du MCP choisit les outils exposés | 3/3 (backend Docker : transport simulé et contrat d'image) | V34, V35, V37, V38 | `minos-app/src/test/java/com/minos/characterization/McpToolChoiceCharacterizationTest.java#theReducedCatalogueIsUnchangedAndKeepsTheEntriesOfTheCompleteOne`, `minos-app/src/test/java/com/minos/characterization/McpToolChoiceCharacterizationTest.java#aToolOutsideTheReducedCatalogueIsUnknownToTheSession`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpServerToolChoiceTest.java#aToolThatIsNotExposedIsRefusedWithoutCallingTheBackend`, `minos-app/src/test/java/com/minos/app/McpBackendRouterTest.java#theReducedCatalogueIsHandedToAContainerThatDeclaresIt`, `minos-app/src/test/java/com/minos/app/McpToolSelectionParityTest.java#theChoicesOfTheCommandLineAreTheProfilesOfTheServer` | partielle |
| Sans choix, le catalogue MCP complet est inchangé | 1/1 | V36, V38 | `minos-app/src/test/java/com/minos/characterization/McpToolChoiceCharacterizationTest.java#withoutTheOptionTheCompleteCatalogueIsUnchanged`, `minos-app/src/test/resources/characterization/mcp-tools-list.golden` | couverte |
| Un choix d'outils MCP inconnu est refusé avant toute ouverture | 2/2 | V34, V36 | `minos-cli/src/test/java/com/minos/cli/McpCommandLineTest.java#aRefusedCommandLeavesTheStandardOutputEmptyAndCreatesNoHome`, `minos-cli/src/test/java/com/minos/cli/McpCommandLineTest.java#aUsageErrorNamesTheAcceptedValuesAndNeverResolvesTheRoute`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpServerToolChoiceTest.java#theServerStartedWithAnInvalidChoiceExitsWithTheUsageCodeAndAnEmptyOutput` | couverte |
| Un catalogue MCP réduit contient tout outil que ses textes nomment | 2/2 | V37 | `minos-mcp/src/test/java/com/minos/mcp/McpToolProfileTest.java#theDescriptionsTheSchemasAndTheInstructionsOnlyNameExposedTools`, `minos-mcp/src/test/java/com/minos/mcp/McpToolProfileTest.java#theMessagesOnlyNameExposedTools` | couverte |
| Un conteneur qui ignore le choix d'outils MCP est refusé | 2/2 par transport simulé ; essai sur une image réelle non fait | V35, V36, V39 | `minos-app/src/test/java/com/minos/app/McpBackendRouterTest.java#aContainerThatDoesNotDeclareTheReducedCatalogueIsRefusedAndNoSessionOpens`, `minos-app/src/test/java/com/minos/app/McpBackendRouterTest.java#anAnswerThatIsNotOneIdentifierAndItsLabelIsRefused`, `minos-app/src/test/java/com/minos/app/McpBackendRouterTest.java#theCompleteCatalogueAsksNothingMoreOfAContainer`, `minos-app/src/test/java/com/minos/packaging/DockerMcpToolChoiceLabelContractTest.java#everyImageThatStartsTheServerDeclaresTheAcceptedChoices` | partielle |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | L'exigence demande un message qui nomme la cause et l'action corrective ; une référence vide donne « project identifier must not be blank », sans action corrective (le scénario n'exige qu'« identifiant invalide ») | `minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java#requireReference` | [Proposition] Ajouter l'action corrective au message |
| E2 | Le golden de caractérisation masque `runtimeState` et `runtimeDiagnostics` en `<host>` alors que leur valeur est désormais fixe (`NOT_INSPECTED`) : il ne prouve plus rien sur ce point | `minos-app/src/test/java/com/minos/characterization/CharacterizationNormalizer.java#normalizeProviderRuntimeHostFacts` | [Proposition] Ne plus masquer ces champs pour le MCP, avec justification de la mise à jour du golden |
| E3 | Aucun test ne prouve qu'un échec d'ouverture de l'API ne garde aucune ressource ; la fermeture est déléguée à l'ouverture de l'application | `minos-api/src/main/java/com/minos/api/MinosApiSupport.java#openApplication` | [Proposition] Test de l'échec d'ouverture avec contrôle des ressources |
| E4 | Une quatrième classe d'erreur (`EXECUTION_FAILURE`) existe et est testée, absente de l'énumération de l'exigence | `minos-api/src/main/java/com/minos/api/MinosApiSupport.java#MinosApiSupport.execute` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E5 | Limite figée par les tests : un chemin POSIX accolé à un mot (`v1.2/home/u`) n'est pas détecté ; l'exigence ne vise que la forme Windows | `minos-domain/src/test/java/com/minos/diagnostics/PublicErrorMessagesTest.java#aPosixPathGluedToAnIdentifierWithoutControlSequenceIsAKnownLimit` | [Question] Limite à déclarer dans la spec ? |

## Questions ouvertes

Aucune.
