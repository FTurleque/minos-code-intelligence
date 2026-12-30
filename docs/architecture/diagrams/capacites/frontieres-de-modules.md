# Capacité `frontieres-de-modules` — dossier durable

Spec de référence : [openspec/specs/frontieres-de-modules/spec.md](../../../../openspec/specs/frontieres-de-modules/spec.md)
· Relevé au commit `87d24b8f` (2026-11-27) ; vues et traçabilité complétées depuis, aux archivages (le dernier au commit `0e969844c`, 2026-12-12) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; V6 complétée et V9 ajoutée le 2026-12-30 ; V3 complétée et V10 ajoutée le 2026-12-30.

## Objet et périmètre

[Exigence] Les frontières entre les modules du reactor suivent la direction domain → engine → runtime/storage →
adapters → application → surfaces (ARCH-0068), avec `minos-bootstrap` pour racine de composition (ARCH-0042) ;
elles sont tenues par trois mécanismes : le garde Python (le script d'entrée
`scripts/architecture/check-module-boundaries.py`, ses modules de règles et leurs auto-tests, décrits dans
[quality-gates.md](../../../developer/quality-gates.md)), les tests ArchUnit de `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java`
sur le bytecode, et les règles Archgate des ADR. Les dettes encore tolérées sont des listes fermées (cliquets) qui
ne peuvent que se resserrer. Acteurs : le développeur qui ajoute une dépendance ou déplace une classe, la CI.

La vue détaillée des dépendances réelles entre POM est générée :
[module-dependencies.md](../module-dependencies.md) (par `check-module-boundaries.py --write-doc`, ne pas éditer).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V1 (modules), V2 (façade), V7 (services, par partie de l'application), V8 (politique et ses lecteurs), V9 (chargeurs dans une application hôte), V10 (gardes des primitives d'entrée-sortie et de JGit) |
| Séquence nominale et refus | V6 (ouverture par la racine de composition) |
| Activité ou décision | V3 (ordre des règles), V4 (cliquet) |
| Domaine | Non applicable : la capacité n'a pas de type métier ; ses données sont les sections de `module-boundaries.json`, montrées avec leurs lecteurs en V8 |
| États | Non applicable : le garde relit tout l'arbre à chaque exécution et ne garde aucun état entre deux passages |
| Persistance | Non applicable : seul `module-dependencies.md` est écrit, sur `--write-doc` (V3) ; aucune donnée produit |
| Packages | V5 (stockage, propriété et sens permis) ; le graphe des modules est dans [module-dependencies.md](../module-dependencies.md) |
| Cas d'utilisation | Non applicable : une seule action, lancer le garde ou les tests, sans interaction d'acteur à décrire |
| Déploiement | Non applicable : les frontières se jugent à la compilation et en CI ; l'assemblage livré est couvert par [deployment-native.md](../deployment-native.md) |
| Contexte externe | Non applicable : le garde ne lit que le dépôt et n'appelle aucun système externe ; le plugin IntelliJ, hors reactor, est en V1 |

### Quelles dépendances entre modules sont autorisées ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Les adaptateurs de
stockage forment un seul module », « `minos-nexus` ne dépend plus de `minos-engine` », « La composition et le
provider SCIP ne nomment pas le backend PostgreSQL », « Le garde de cycles couvre le plugin IntelliJ hors du
reactor », « Un module de contrat reste sous les surfaces », « Aucune surface ne dépend d'une autre surface »

```mermaid
flowchart BT
  dom["minos-domain"]
  eng["minos-engine (ports)"]
  rt["minos-runtime-local"]
  sto["minos-storage"]
  git["minos-integration-git"]
  app["minos-application"]
  scip["minos-provider-scip"]
  boot["minos-bootstrap (racine de composition)"]
  subgraph surf["Surfaces"]
    cli["minos-cli"]
    api["minos-api"]
    mcp["minos-mcp"]
    exp["minos-explorer"]
  end
  subgraph contrat["Module de contrat"]
    nex["minos-nexus"]
  end
  asm["minos-app (assemblage, dépend de tous les autres modules)"]
  ij["minos-intellij (hors reactor, protocole CLI)"]
  eng --> dom
  rt --> eng
  sto --> eng
  git --> eng
  app --> eng
  scip --> rt
  scip -.->|"tests seulement"| sto
  boot --> app
  boot --> scip
  boot --> git
  boot --> sto
  cli --> app
  api --> app
  mcp --> app
  exp --> app
  cli --> nex
  nex --> app
  surf -.->|"runtime ou test seulement"| boot
  nex -.->|"test seulement"| boot
  asm --> surf
  ij -.->|"processus CLI versionné"| cli
```

Vue simplifiée de la section `allowedDependencies` de `scripts/architecture/module-boundaries.json`, source unique
que le garde et `ModuleArchitectureTest` lisent sans copie (la règle A17 refuse toute table recopiée) ; les flèches transitives vers le
domaine et le moteur sont omises. Les surfaces n'atteignent la racine de composition qu'en portée `runtime` ou
`test`, le module de contrat en portée `test` seulement. Aucune flèche ne relie deux surfaces : `minos-cli`
dépend du module de contrat `minos-nexus`, qui ne dépend que du domaine et de l'application. Le plugin IntelliJ
n'est pas un module : il n'entre que dans l'analyse des cycles (A8).

Règles du garde, par ce qu'elles refusent : A2 dépendance contraire aux rôles hexagonaux (dont une surface
qui dépend d'une autre surface, et un module de contrat qui dépend d'autre chose que du domaine et de
l'application) ; A3 package partagé
entre deux modules ; A7 liste des modules différente du reactor ; A8 nouveau cycle de packages ; A9 documentation
des dépendances différente des POM ; A10 type non exporté du runtime local nommé ailleurs ; A11 type du moteur
nommé par une surface ou un module de contrat hors liste ; A12 lancement de processus dans les couches internes ; A13 couplage entre
adaptateurs hors liste ; A14 nouvelle racine de packages ; A15 classe publique sans appelant ; A16
`ServiceLoader` sans chargeur explicite ; A17 table de politique recopiée dans `ModuleArchitectureTest` ; A18 index
mémoire ou port d'écriture hors du cœur ; A19 classe d'adaptateur embarquée nommée hors de sa famille, API
d'infrastructure du JDK nommée par un fichier non listé de `minos-application` ; A20 classe de production de
`minos-app` hors liste. Aucune règle ne porte les étiquettes A1 et A4 à A6. D'autres règles ont un nom et pas
d'étiquette : isolement du backend PostgreSQL (R1 et R2), isolation des packages de stockage (V5), isolation des
primitives d'entrée-sortie du moteur et propriété de JGit (V10).

### Que rend la façade `MinosApplication`, et à qui ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « La façade ne rend ni type
du moteur ni racine de composition », « Les tests lisent un port de l'application par un accès de test », « Les
accesseurs de MinosApplication typés moteur sont tenus par un cliquet », « Les opérations locales reçoivent leurs
collaborateurs et seule la façade lit ses ports », « Le test-jar de l'application ne publie que la classe
d'accès », « Les ports sans lecteur sont retirés de la façade »

```mermaid
flowchart LR
  surf["Surfaces et module de contrat (production)"] -->|"services, cas d'usage, types JDK ou du domaine"| app["MinosApplication (minos-application)"]
  app -->|"collaborateurs assemblés par la façade"| ops["LocalProjectOperations, ProviderPlatformService, LocalProjectGitQuery"]
  unit["ModuleArchitectureTest"] -.->|"refuse une autre classe de production qui lit un port"| app
  tests["Tests de minos-api, -app, -bootstrap, -cli, -explorer, -mcp, -nexus"] --> access["MinosApplicationTestAccess (test-jar, portée test)"]
  access -->|"privé au package"| app
  guard["Garde A11 : table vide, aucune signature publique nommant le moteur ou MinosApplicationComposer ; test-jar en portée test, réduit à la classe d'accès"] -.->|"refuse toute réintroduction"| app
```

`MinosApplication` ne déclare aucune méthode ni aucun constructeur public dont le type de retour ou un paramètre
nomme un type de `minos-engine` ou `MinosApplicationComposer`, `Builder` imbriqué excepté
([ARCH-0042](../../adr/ARCH-0042-racine-de-composition.md), points 19 à 21). Elle assemble les
collaborateurs des opérations locales et elle est la seule classe de production à lire ses ports. Le `test-jar` de
`minos-application` ne contient, hors `META-INF/`, que la classe d'accès de test ; aucun jar livré ne la contient.

### Dans quel ordre le garde applique-t-il ses familles de règles, et quand échoue-t-il ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Chaque règle de frontière du garde Python est couverte par un cas refusé et un cas accepté », « Le cliquet des cycles de packages ne se desserre pas », « Le point d'entrée du garde exécute chacune de ses règles », « Le lanceur partagé des gardes d'architecture a son propre auto-test », « Les arêtes d'exécution par service figurent dans le document de dépendances », « Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique », « JGit n'est nommé en production que par le module d'intégration Git »

```mermaid
flowchart TD
  M["check-module-boundaries.py : main"] --> G["gate_runner.py : run_gate"]
  G --> ARG{"argument autre que --write-doc ?"}
  ARG -->|"non"| F1["Reactor et POM : A7, A2, mise en page, test-jar, cycle Maven"]
  F1 --> F2["Sources des couches : disposition Java, A2, isolement de PostgreSQL"]
  F2 --> F3["Listes fermées : A10, A11, A12, A13, A20, A19"]
  F3 --> F4["Stockage, primitives, JGit, racines, services, port de lecture : sous-packages, com.minos.io, propriété de JGit, A14, A16, A18"]
  F4 --> F5["Types et packages : A15, A3, A8"]
  F5 --> F6["Documents et test ArchUnit : A9, A17"]
  F6 --> W{"--write-doc ?"}
  W -->|"oui"| GEN["écrit module-dependencies.md"]
  W -->|"non"| CMP{"module-dependencies.md à jour ?"}
  GEN --> OK["rapport par règle sur stdout, code 0"]
  CMP -->|"oui"| OK
  ARG -->|"oui"| KO["message FAILED sur stderr, code 1"]
  CMP -->|"non"| KO
  F1 & F2 & F3 & F4 & F5 & F6 -.->|"première violation : arrêt"| KO
```

L'ordre est celui de `scripts/architecture/check-module-boundaries.py#run_rules`. Une règle lève une erreur dès
qu'elle refuse : les suivantes ne tournent pas, et `scripts/architecture/gate_runner.py#run_gate` rend le code 1.
Les familles vivent dans les modules `module_boundary_*.py` du même dossier. Une politique illisible échoue plus
tôt, à l'import (vue V8). `scripts/architecture/test_check_module_boundaries.py#test_the_error_of_every_rule_turns_main_red`
prouve que l'erreur de chaque règle fait échouer le point d'entrée.

### Comment un cliquet refuse-t-il un nouvel usage et une entrée périmée ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les types de confinement de l'exécution locale ne sont nommés que par liste fermée », « Les types du moteur nommés par une surface le sont par liste fermée », « Les types d'un adaptateur nommés par un autre adaptateur le sont par liste fermée », « Un joker sur un type du module visé échoue en A11 et en A13 », « Un accesseur de MinosApplication appelé par une surface compte comme un usage du type rendu »

```mermaid
flowchart TD
  SRC["source de production lue par name_reading_code"] --> JOK{"import joker non statique d'un package ou type visé ?"}
  JOK -->|"oui"| R1["refus : importer chaque type par son nom"]
  JOK -->|"non"| USE["types visés nommés, et fichiers qui les nomment"]
  USE --> LST{"type présent dans la liste ?"}
  LST -->|"non"| R2["refus : type absent de la liste"]
  LST -->|"oui"| CNT{"nombre de fichiers égal au compte listé ?"}
  CNT -->|"plus élevé"| R3["refus : passer par un port"]
  CNT -->|"plus bas"| R4["refus : écrire le nouveau compte, le cliquet se resserre"]
  CNT -->|"égal"| ENT{"entrée de la liste inconnue ou plus nommée ?"}
  ENT -->|"oui"| R5["refus : corriger ou retirer l'entrée"]
  ENT -->|"non"| OK["accepté"]
```

C'est l'algorithme de `scripts/architecture/module_boundary_ratchets.py#named_type_ratchet_problems`, partagé par
A11 (types du moteur nommés par une surface) et A13 (adaptateur vers adaptateur). Il réunit tous les problèmes
avant de refuser ; la vue les montre un par un. Pour A11, l'appel d'un accesseur de `MinosApplication` compte comme
un usage du type rendu. A10 applique le même principe de liste fermée, sans compter les fichiers :
`scripts/architecture/module_boundary_adapters.py#check_runtime_local_exports`.

### À quel module appartient un package, et quels sens de dépendance sont permis dans le stockage ?

Type : flowchart (vue de packages, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Un module ne crée pas de nouvelle racine de packages », « Les backends de stockage ne se nomment pas l'un l'autre », « Le codec et le mapping de chemins ne dépendent d'aucun backend », « Les sous-packages de com.minos.storage appartiennent à minos-storage », « Le backend PostgreSQL ne dépend pas du backend local dans le bytecode »

```mermaid
flowchart TB
  subgraph eng["minos-engine"]
    ports["com.minos.storage (ports : StorageBackend, StorageBackendProvider)"]
  end
  subgraph sto["minos-storage"]
    local["com.minos.storage.local"]
    pg["com.minos.storage.postgresql"]
    codec["com.minos.storage.codec"]
    home["com.minos.storage.home"]
  end
  jdbc["JDBC et pilote PostgreSQL"]
  local --> ports
  pg --> ports
  local --> codec
  local --> home
  pg --> codec
  pg --> home
  pg --> jdbc
  local -.->|"interdit"| pg
  pg -.->|"interdit"| local
  codec -.->|"interdit"| jdbc
  home -.->|"interdit"| jdbc
```

La racine `com.minos.storage` porte les ports du moteur ; tout sous-package appartient à `minos-storage`, et la
liste des sous-packages est fermée (`scripts/architecture/module_boundary_adapters.py#check_storage_package_isolation`).
`codec` et `home` ne nomment pas non plus les deux backends (flèches omises). Le bytecode est contrôlé par
`minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#thePostgresqlBackendDoesNotUseTheLocalBackend`.
Pour tous les modules, A3 refuse un package partagé, A14 une racine hors de `PACKAGE_ROOTS_BY_MODULE` et A8 un
cycle, plugin compris (`scripts/architecture/module_boundary_packages.py#check_package_cycles`).

### Comment MINOS s'ouvre-t-il par la racine de composition, et quand refuse-t-il ?

Type : sequenceDiagram · Portée : existant vérifié · Exigences : « Les fournisseurs optionnels sont découverts par le chargeur de MINOS », « Des fournisseurs en double sont refusés », « Le mode local ne charge aucune classe PostgreSQL », « Le fournisseur d'embeddings appris est fourni par la racine de composition », « Les fournisseurs du graphe de programme sont fournis par la racine de composition »

```mermaid
sequenceDiagram
  participant S as Surface
  participant A as MinosApplication
  participant C as MinosApplicationComposers
  participant D as DefaultMinosApplicationComposer
  participant B as StorageBackendSelection
  participant P as StorageBackendProvider
  participant F as PostgresConnectionFactory
  participant V as org.postgresql.Driver
  S->>A: open(home)
  A->>C: resolve()
  alt aucune racine, ou plusieurs
    C-->>S: IllegalStateException, MINOS_HOME intact
  else une seule racine
    C-->>A: composer
    A->>A: ensurePrivateDirectory, MinosRuntimeSettings.load
    A->>D: openStorageBackend(configuration)
    D->>B: open(configuration)
    alt backend local
      B-->>A: LocalStorageBackend, sans découverte
    else autre backend, un seul fournisseur
      B->>P: open(configuration)
      P->>F: première connexion (backend postgresql)
      F->>V: connect(url, propriétés)
      alt serveur joint
        V-->>F: connexion
        P-->>A: StorageBackend
      else connexion refusée, ou URL non reconnue
        V-->>F: échec du pilote, ou aucune connexion
        P-->>S: StorageOpenFailure, code de la cause
      end
    else aucun fournisseur, ou plusieurs
      B-->>S: IOException, aucun repli
    end
    A->>D: embeddingProvider(réglages), si un modèle appris est configuré
    A->>D: adaptateurs demandés par MinosApplicationAssembler
    D-->>A: catalogue, import SCIP, Git, graphe de programme
    A-->>S: application ouverte
  end
```

`minos-application/src/main/java/com/minos/application/MinosApplication.java#open` résout la racine avant tout effet
sur le disque. `minos-bootstrap/src/main/java/com/minos/bootstrap/StorageBackendSelection.java#open` compare
l'identifiant sans casse et ne choisit jamais par ordre de découverte. Le backend local n'est pas découvert :
aucune classe PostgreSQL n'est chargée. Si la configuration échoue après l'ouverture du backend, il est refermé
et l'erreur est relancée : un fournisseur d'embeddings configuré mais absent fait donc échouer l'ouverture. Un pilote qui ne reconnaît pas l'URL donne `POSTGRES_OPEN_FAILED`, jamais `POSTGRES_UNREACHABLE`. Les retours vers `MinosApplication` passent par la racine ; la vue les raccourcit.

### Quels services sont découverts à l'exécution, et dans quelles parties de l'application vivent-ils ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les fournisseurs optionnels sont découverts par le chargeur de MINOS », « Aucune découverte de service de production n'omet le chargeur », « Les arêtes d'exécution par service figurent dans le document de dépendances »

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    mcpr["McpLaunchRoutes (minos-cli)"]
    expl["ExplorerCommandLine (minos-cli)"]
  end
  subgraph appl["minos-application"]
    comps["MinosApplicationComposers"]
  end
  subgraph moteur["minos-engine"]
    acl["PlatformAccessControlDiscovery"]
    ident["StableFileSystemIdentity"]
  end
  subgraph compo["Composition et frontières"]
    defc["DefaultMinosApplicationComposer (minos-bootstrap)"]
    sel["StorageBackendSelection (minos-bootstrap)"]
    routes["McpLaunchRouteProvider, ExplorerLaunchRouteProvider (minos-app)"]
  end
  subgraph pers["Persistance et secrets"]
    pg["PostgresStorageBackendProvider (minos-storage)"]
  end
  subgraph conf["Confinement et exécution (minos-runtime-local)"]
    icacls["WindowsIcaclsAccessControl"]
    wid["WindowsExecutionPathIdentityProvider"]
  end
  comps -->|"MinosApplicationComposer"| defc
  defc --> sel
  sel -->|"StorageBackendProvider"| pg
  mcpr -->|"McpLaunchRoute"| routes
  expl -->|"ExplorerLaunchRoute"| routes
  acl -->|"PlatformAccessControl"| icacls
  ident -->|"ExecutionPathIdentityProvider"| wid
```

Chaque flèche étiquetée est un appel `ServiceLoader.load` avec chargeur explicite ; l'étiquette nomme le service.
A16 refuse un appel sans chargeur (`scripts/architecture/module_boundary_ratchets.py#check_service_loader_class_loaders`).
Les fournisseurs sont déclarés dans `META-INF/services` ; celui de PostgreSQL l'est par `minos-app`, qui
l'assemble. Ces arêtes n'apparaissent pas dans les POM : le garde les écrit dans
[module-dependencies.md](../module-dependencies.md).

### Qui lit la politique de frontières, et qui empêche qu'elle soit recopiée ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « La politique de frontières partagée a une source unique », « Une source de politique illisible fait échouer les deux lecteurs », « Le test ArchUnit ne redéclare aucune table de politique », « Les types du moteur utilisés par le bytecode d'une surface le sont par liste fermée »

```mermaid
flowchart LR
  subgraph compo["Composition et frontières (scripts/architecture)"]
    json["module-boundaries.json"]
    pol["module_boundary_policy.py : load_policy"]
    rules["modules de règles module_boundary_*.py"]
    a17["A17 : check_architecture_test_policy"]
    own["tables propres au garde : A10, A12 à A15, A18"]
  end
  subgraph tests["minos-app (tests)"]
    jpol["ModuleBoundaryPolicy.load"]
    arch["ModuleArchitectureTest (ArchUnit)"]
    byte["bytecode des modules du reactor"]
  end
  src["sources Java et POM"]
  no["refus des deux lecteurs"]
  json --> pol
  json --> jpol
  pol --> rules
  own --> rules
  rules -->|"juge"| src
  jpol --> arch
  arch -->|"juge"| byte
  a17 -->|"refuse une table recopiée ou un autre lecteur"| arch
  pol -.->|"fichier absent, JSON illisible, clé, famille ou module inconnu"| no
  jpol -.->|"mêmes défauts"| no
```

Le garde juge les noms écrits dans les sources, ArchUnit les usages du bytecode : deux listes distinctes du même
fichier, `engineTypesNamedBySurface` et `engineTypesUsedBySurfaceBytecode`. Les deux lecteurs valident tout le
fichier : `scripts/architecture/module_boundary_policy.py#load_policy` et
`minos-app/src/test/java/com/minos/app/architecture/ModuleBoundaryPolicy.java#load`. A17
(`scripts/architecture/module_boundary_documents.py#check_architecture_test_policy`) garde l'unicité. Les tables que
seul le garde utilise restent dans son code.

### Dans une application Java hôte, quel chargeur rend quel service ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les fournisseurs optionnels sont découverts par le chargeur de MINOS », « Des fournisseurs en double sont refusés »

```mermaid
flowchart LR
  subgraph hote["Application Java hôte"]
    tccl["Chargeur de contexte du thread : ne voit pas MINOS"]
    dm["JDK : DriverManager"]
  end
  subgraph jar["Chargeur isolé : JAR distribué (Surfaces, Composition, Persistance)"]
    api["LocalMinosApi (minos-api)"]
    comp["MinosApplicationComposers"]
    sel["StorageBackendSelection"]
    pg["PostgresStorageBackendProvider"]
    fab["PostgresConnectionFactory"]
    pil["org.postgresql.Driver"]
    acl["PlatformAccessControlDiscovery"]
    ide["StableFileSystemIdentity"]
    rt["WindowsIcaclsAccessControl, WindowsExecutionPathIdentityProvider"]
  end
  api --> comp
  comp -->|"chargeur de MINOS"| sel
  sel -->|"chargeur de MINOS"| pg
  pg --> fab
  fab -->|"appel direct"| pil
  acl -->|"chargeur de MINOS"| rt
  ide -->|"chargeur de MINOS"| rt
  comp -.->|"jamais lu"| tccl
  fab -.->|"jamais demandé"| dm
```

Aucune découverte ne sort du chargeur isolé. `DriverManager` ne cherche les pilotes qu'une fois par JVM, avec le chargeur de
contexte du moment : `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresConnectionFactory.java`
appelle donc le pilote elle-même. Le pilote s'inscrit encore de lui-même dans ce registre quand il est chargé, et MINOS ne
l'en retire pas. Une session complète sur un serveur depuis un hôte isolé, un conteneur OSGi et un serveur d'applications ne
sont pas éprouvés.

### Qui garde les primitives d'entrée-sortie du moteur et l'emploi de JGit ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique », « JGit n'est nommé en production que par le module d'intégration Git »

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    GARDE["check-module-boundaries.py"]
    PRIV["check-private-io.py"]
    DIST["check-remote-distributed-consistency.py"]
  end
  subgraph ENG["Persistance et secrets (minos-engine)"]
    IO["com.minos.io"]
  end
  subgraph GIT["Git et indexation distante (minos-integration-git)"]
    OUV["TrustedRepositoryOpening"]
  end
  AUTRES["Les autres modules du reactor"]
  JGIT["org.eclipse.jgit"]
  OUV --> JGIT
  AUTRES --> IO
  GIT --> IO
  GARDE -.->|"aucun type MINOS hors liste fermée"| IO
  GARDE -.->|"JGit ni dans un POM, ni dans une source de production"| AUTRES
  PRIV -.->|"appels bruts comptés"| AUTRES
  DIST -.->|"ouverture de confiance"| OUV
```

`scripts/architecture/module_boundary_adapters.py#check_io_primitive_isolation` lit `com.minos.io` et ses sous-packages : hors
du package, seuls les types de `IO_PRIMITIVE_ALLOWED_TYPES` sont admis, un import joker est toujours refusé, et une entrée que
plus rien n'emploie aussi. `scripts/architecture/module_boundary_adapters.py#check_jgit_ownership` lit le POM racine et celui de
chaque module, profils et gestion de versions compris, y refuse des coordonnées écrites avec une propriété, puis les sources de production ; les tests restent libres. Le contrôle
de l'ouverture de confiance lit ainsi le seul module qui emploie JGit. Chacune des deux règles échoue si elle ne lit plus rien. La
cartographie des primitives est dans [stockage-prive-et-secrets.md](stockage-prive-et-secrets.md).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Chaque règle de frontière du garde Python est couverte par un cas refusé et un cas accepté | tous | V1, V3 | `scripts/architecture/test_check_module_boundaries.py#test_every_check_function_of_the_script_is_referenced_by_a_test`, `scripts/architecture/test_check_module_boundaries.py#test_a_surface_that_starts_depending_on_an_adapter_is_refused`, `scripts/architecture/test_check_module_boundaries.py#test_removing_a_permitted_dependency_is_accepted` | couverte |
| Une dépendance interne est reconnue par son artefact, non par un nom de groupe écrit en dur | tous | V3 | `scripts/architecture/test_check_module_boundaries.py#test_an_unresolved_group_is_refused`, `scripts/architecture/test_check_module_boundaries.py#test_a_look_alike_group_is_refused_instead_of_ignored_as_third_party`, `scripts/architecture/test_check_module_boundaries.py#test_the_real_root_group_is_the_one_the_modules_use` | couverte |
| Les règles de mise en page de build valent aussi dans un profil | tous | V3 | `scripts/architecture/test_check_module_boundaries.py#test_a_custom_source_directory_is_refused_at_the_root_and_in_a_profile`, `scripts/architecture/test_check_module_boundaries.py#test_compiler_includes_and_excludes_are_refused_at_the_root_and_in_a_profile` | couverte |
| Un cycle de packages absent de la table des cycles connus est refusé | tous | V5 | `scripts/architecture/test_check_module_boundaries_packages.py#test_a_new_cycle_is_refused_with_a_witness_edge_in_each_direction`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_known_cycle_that_grows_is_refused` | couverte |
| Le cliquet des cycles de packages ne se desserre pas | tous | V3 | `scripts/architecture/test_check_module_boundaries_packages.py#test_a_known_cycle_that_was_lifted_but_is_still_listed_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_known_cycle_that_shrinks_is_refused` | couverte |
| Le garde de cycles couvre le plugin IntelliJ hors du reactor | tous (racine synthétique, plugin réel par la configuration) | V1, V5 | `scripts/architecture/test_check_module_boundaries_packages.py#test_a_cycle_in_a_source_root_outside_the_reactor_is_refused`, `scripts/architecture/module_boundary_packages.py#EXTERNAL_SOURCE_ROOTS` | couverte |
| Les listes de dépendances de la documentation d'architecture courante sont confrontées aux POM | tous | V3 | `scripts/architecture/test_check_module_boundaries_documents.py#test_a_dependency_the_pom_does_not_declare_is_refused_with_the_expected_line`, `scripts/architecture/test_check_module_boundaries_documents.py#test_the_current_document_matches_the_real_poms` | couverte |
| Le code de production ne contient aucun cycle de packages | tous | V5 | `scripts/architecture/test_check_module_boundaries_packages.py#test_the_real_repository_has_no_package_cycle_and_no_excuse_for_one` | couverte |
| Les packages de `minos-application` sont séparables | recherche « pivot extrait » non vide (historique) | — | `scripts/architecture/test_check_module_boundaries_packages.py#test_the_real_repository_has_no_package_cycle_and_no_excuse_for_one`, `minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java` | partielle |
| L'incrémental ne dépend plus de l'orchestration en retour | réintroduction protégée seulement par A8 générique | — | `scripts/architecture/test_check_module_boundaries_packages.py#test_the_real_repository_has_no_package_cycle_and_no_excuse_for_one` | partielle |
| Le plugin IntelliJ n'a pas de cycle entre `protocol`, `service` et `ui` | protégé seulement par A8 générique | V1 | `scripts/architecture/test_check_module_boundaries_packages.py#test_a_cycle_in_a_source_root_outside_the_reactor_is_refused` | partielle |
| Le comportement observable est inchangé à l'octet | aucune étape `git diff --exit-code` sur les goldens | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliTextOutputsAreUnchanged` | partielle |
| Les gates et la couverture suivent les classes déplacées | les deux, en CI ; l'absence de l'ancien emplacement dans les scripts n'est gardée par aucun gate | — | `scripts/quality/check-jacoco.py#SCOPES` (scope `project-resolution`), `scripts/remediation/check-post-mne.py#ACTIVE_MILESTONE_GATES` | partielle |
| Le module PostgreSQL est rangé en sous-packages sans cycle | tous (par A8 générique) | — | `minos-app/src/test/java/com/minos/packaging/ShadedJarCompositionRootIT.java#shadedJarDeclaresExactlyOneCompositionRootAndNoTestDependency`, `scripts/architecture/test_check_module_boundaries_packages.py#test_the_real_repository_has_no_package_cycle_and_no_excuse_for_one` | couverte |
| Le module CLI est rangé en sous-packages sans cycle | tous (par A8 générique) | — | `minos-app/src/test/java/com/minos/packaging/ShadedJarMcpEntryPointIT.java#shadedJarDeclaresExactlyOneMcpEntryPoint`, `minos-app/src/test/java/com/minos/packaging/ShadedJarMcpEntryPointIT.java#realDiscoveryInsideTheShadedJarFindsTheSingleMcpEntryPoint` | couverte |
| Les types de confinement de l'exécution locale ne sont nommés que par liste fermée | tous | V4 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_single_import_of_a_type_that_is_not_exported_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_export_entry_no_other_module_names_any_more_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_names_only_exported_types` | couverte |
| Le module d'exécution locale est rangé en sous-packages sans cycle | tous (par A8 générique) | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsExecutionPathIdentityProviderTest.java#registeredRuntimeProviderEstablishesStrongAuthorization` | couverte |
| Les surfaces n'assemblent pas le cycle d'indexation | construction hors des surfaces : aucun garde automatisé | V1 | `scripts/architecture/test_check_module_boundaries.py#test_the_application_layer_may_not_depend_on_an_adapter`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#applicationOnlyKnowsPorts` | partielle |
| Une classe publique de production est référencée par la production ou déclarée | tous | V3 | `scripts/architecture/test_check_module_boundaries_packages.py#test_public_class_without_caller_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_class_named_only_by_a_test_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_repository_list_matches_the_head` | couverte |
| La liste des classes sans appelant est un cliquet justifié | tous | — | `scripts/architecture/test_check_module_boundaries_packages.py#test_stale_entry_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_entry_without_reason_is_refused` | couverte |
| Les fournisseurs optionnels sont découverts par le chargeur de MINOS | tous | V6, V7, V9 | `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#theLocalApiOpensANewHomeListsNothingAndReleasesIt`, `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#thePostgresqlBackendReportsTheRefusalOfTheDriverOfTheJar`, `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#thePathIdentityIsCapturedByTheProviderOfTheJar`, `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#aJarWithoutItsProviderRefusesPostgresqlAndOpensNoOtherBackend`, `minos-bootstrap/src/test/java/com/minos/bootstrap/StorageBackendSelectionTest.java#emptyContextClassLoaderStillFindsThePostgresqlProvider`, `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsExecutionPathIdentityProviderTest.java#emptyContextClassLoaderStillEstablishesTheAuthorization` | couverte |
| Des fournisseurs en double sont refusés | refus du lancement d'un provider prouvé jusqu'à l'identité indisponible | V6, V9 | `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#aProviderAddedBesideTheJarIsRefusedByNameAndTheLocalBackendStillOpens`, `minos-bootstrap/src/test/java/com/minos/bootstrap/StorageBackendSelectionTest.java#twoProvidersOfTheRequestedIdAreRefusedByName`, `minos-engine/src/test/java/com/minos/orchestration/StableFileSystemIdentityDiscoveryTest.java#twoProvidersMakeTheIdentityUnavailable` | partielle |
| Aucune découverte de service de production n'omet le chargeur | tous | V7 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_one_argument_call_in_production_is_refused_with_file_and_line`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_passes_a_loader_at_every_site` | couverte |
| Les types du moteur nommés par une surface le sont par liste fermée | tous (exemple de la spec périmé, E5) | V4 | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_an_imported_type_outside_the_list_is_refused_naming_surface_file_and_type`, `scripts/architecture/test_check_module_boundaries_ratchets.py#EngineTypesNamedBySurfaceRuleTest.test_a_dead_entry_is_refused`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#surfacesUseOnlyListedEngineTypes` | couverte |
| Le lancement de processus hors du runtime local est tenu par liste fermée | tous | V3 | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_process_builder_in_an_unlisted_engine_class_is_refused`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_real_tree_launches_no_process_in_the_inner_layers` | couverte |
| Les types d'un adaptateur nommés par un autre adaptateur le sont par liste fermée | tous | V4 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_postgresql_test_importing_the_local_backend_is_refused`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_listed_couple_without_a_reason_is_refused` | couverte |
| Un module ne crée pas de nouvelle racine de packages | tous | V5 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_new_root_in_the_engine_is_refused_naming_module_and_root`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_creates_no_new_root` | couverte |
| Les arêtes d'exécution par service figurent dans le document de dépendances | tous | V3, V7 | `scripts/architecture/test_check_module_boundaries_documents.py#test_the_real_tree_documents_the_cli_to_assembly_edge`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_document_without_the_edge_is_refused_naming_the_edge` | couverte |
| La classe d'index mémoire n'est nommée que par le cœur | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_imported_memory_index_outside_the_core_is_refused_naming_class_and_type`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_keeps_the_memory_index_in_the_core` | couverte |
| Les cas d'usage de lecture ne reçoivent pas le port d'écriture | tous | V3 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_write_port_named_by_the_application_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_write_port_stays_allowed_outside_the_application` | couverte |
| Les familles de l'indexation ne sont plus nommées par les surfaces | recherche des accesseurs retirés : commande, aucun gate | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_type_removed_by_the_first_lot_is_refused_again_against_the_real_cli_list`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_real_tree_names_only_listed_engine_types` | partielle |
| L'indexation distante est un cas d'usage qui refuse avant tout effet | tous | — | `minos-application/src/test/java/com/minos/application/remote/RemoteIndexingUseCaseRefusalTest.java#refusesBeforeAnyEffectWhenNoSandboxIsQualifiedForUntrustedCode`, `minos-cli/src/test/java/com/minos/cli/operations/LocalRemoteIndexOperationsRefusalTest.java#productionWiringRefusesBeforeAnyMaterializationOnTheCurrentHost` | couverte |
| L'état de reprise est lu sans écriture par l'application | tous | — | `minos-application/src/test/java/com/minos/application/ProjectInspectionServiceResumableRunTest.java#theResumableRunIsReadWithoutAnyWriteOrLease`, `minos-mcp/src/test/java/com/minos/mcp/MinosMcpReadOnlyHomeTest.java#theResumableRunIsReadFromARealHomeWithoutAnyTrace` | couverte |
| Les choix applicatifs couvrent les énumérations du moteur | tous | — | `minos-application/src/test/java/com/minos/application/indexing/IndexingResumeChoiceTest.java#everyEnginePolicyHasAChoiceOfTheSameNameAndBack`, `minos-application/src/test/java/com/minos/application/remote/RemoteSourceRequestTest.java#everyWorkerNetworkPolicyHasAChoiceOfTheSameNameAndBack` | couverte |
| Le premier lot ne change aucune sortie publique | contrôle des goldens par `git diff` manuel | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#javaApiOutputsAreUnchanged`, `minos-api/src/test/java/com/minos/api/ProviderDtoOrderTest.java#capabilitiesAreKeptSortedWhateverTheirInsertionOrder` | partielle |
| Un accesseur de MinosApplication appelé par une surface compte comme un usage du type rendu | tous (arbres synthétiques ; aucun accesseur réel n'est public, E8 levé pour cette exigence) | V4 | `scripts/architecture/test_check_module_boundaries_facade.py#test_an_accessor_called_without_naming_the_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_method_reference_counts_as_a_use`, `scripts/architecture/test_check_module_boundaries_facade.py#test_replacing_the_import_by_var_keeps_the_count`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_homonym_with_another_arity_is_ignored` | couverte |
| Les types du moteur utilisés par le bytecode d'une surface le sont par liste fermée | tous | V8 | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#surfacesUseOnlyListedEngineTypes`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#theBytecodeRatchetRefusesANewTypeAChangedCountAndADeadEntry` | couverte |
| Le mécanisme d'ACL du runtime local n'est nommé par aucun autre module | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_acl_package_is_guarded_and_exports_nothing` | couverte |
| Le diagnostic de l'hôte est consommé par un service applicatif | réintroductions couvertes par A11 générique ; un type cité non affirmé (E7) | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_cli_no_longer_uses_the_host_mechanisms_of_the_engine`, `minos-application/src/test/java/com/minos/application/HostDiagnosticsServiceTest.java#aHostCommandIsFoundOrReportedAbsent` | partielle |
| Le noyau transverse sans E/S est dans le domaine | redéclaration dans le moteur couverte par A3 et A14 génériques ; raison écrite non contrôlée | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_no_surface_uses_the_transverse_core_moved_to_the_domain`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#coreModulesStayAtTheBottom` | partielle |
| Le contrôle hébergé est consommé par une façade applicative | accesseur exposé puis appelé : aucun auto-test dédié | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_no_surface_uses_the_hosted_control_plane_of_the_engine`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#teamControlPlaneOutputsAreUnchanged` | partielle |
| L'activité Git est consommée par une requête applicative | accesseur exposé puis appelé : aucun auto-test dédié | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_surfaces_read_git_through_the_application_and_keep_only_the_published_read_models`, `minos-application/src/test/java/com/minos/application/LocalProjectGitQueryTest.java#theInspectionAndTheActivityAreThoseOfThePort` | partielle |
| La requête de symboles de l'API est construite par l'application | tous | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_surfaces_read_git_through_the_application_and_keep_only_the_published_read_models`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#javaApiOutputsAreUnchanged` | couverte |
| Les résultats de requête sont des modèles de lecture publiés | raison écrite des entrées non contrôlée | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_an_imported_type_outside_the_list_is_refused_naming_surface_file_and_type` | partielle |
| L'export NEXUS passe par un cas d'usage applicatif | tous | — | `minos-application/src/test/java/com/minos/application/export/KnowledgeExportRefusalTest.java#anUnregisteredProjectRootIsRefusedByItsName`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_nexus_export_no_longer_uses_the_engine` | couverte |
| `minos-nexus` ne dépend plus de `minos-engine` | usage transitif : pas de témoin négatif en bytecode | V1 | `scripts/architecture/test_check_module_boundaries.py#test_the_nexus_contract_module_may_not_depend_on_the_engine_again`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleOnlyUsesItsAllowedModules` | partielle |
| Les adaptateurs de stockage forment un seul module | tous | V1 | `scripts/architecture/test_check_module_boundaries_packages.py#test_reactor_module_absent_from_the_governed_list_fails`, `scripts/architecture/test_check_module_boundaries_documents.py#test_the_real_test_reads_the_single_source` | couverte |
| La composition et le provider SCIP ne nomment pas le backend PostgreSQL | tous | V1 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_import_of_the_backend_in_the_composition_root_is_refused`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#onlyThePostgresqlBackendUsesPostgresql` | couverte |
| Le mode local ne charge aucune classe PostgreSQL | tous | V6 | `minos-bootstrap/src/test/java/com/minos/bootstrap/LocalCompositionLoadsNoPostgresqlClassTest.java#theLocalCompositionLoadsNoPostgresqlClass`, `minos-bootstrap/src/test/java/com/minos/bootstrap/LocalCompositionLoadsNoPostgresqlClassTest.java#theCheckNamesAPostgresqlClassLoadedByTheComposition` | couverte |
| Le garde refuse l'ajout de sources par build-helper | tous | — | `scripts/architecture/test_check_module_boundaries.py#test_the_build_helper_plugin_is_refused_at_the_root_and_in_a_profile` | couverte |
| Les backends de stockage ne se nomment pas l'un l'autre | tous | V5 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_local_backend_naming_postgresql_by_qualified_name_is_refused` | couverte |
| Le codec et le mapping de chemins ne dépendent d'aucun backend | dépendance du codec en bytecode : pas de témoin négatif | V5 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_codec_importing_jdbc_is_refused`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#theSharedStoragePackagesUseNoBackend` | partielle |
| Le backend PostgreSQL ne dépend pas du backend local dans le bytecode | pas de témoin négatif | V5 | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#thePostgresqlBackendDoesNotUseTheLocalBackend` | partielle |
| Le provider SCIP ne nomme pas le stockage en production | tous | V1 | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_file_store_created_again_by_the_scip_lifecycle_is_refused_without_a_storage_couple`, `scripts/architecture/test_check_module_boundaries.py#test_the_scip_provider_sees_the_storage_module_in_tests_only` | couverte |
| Les sous-packages de com.minos.storage appartiennent à minos-storage | tous | V5 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_package_below_the_storage_root_outside_minos_storage_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_keeps_the_storage_packages_apart` | couverte |
| La part de code concret du moteur est mesurée sans cliquet | tous | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_each_file_counts_for_its_first_top_level_declaration_with_all_its_lines`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_the_real_engine_has_no_unclassified_file` | couverte |
| La correspondance des chemins Docker passe par une façade applicative | tous | — | `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#refusesToReplaceAnotherMappingAndWritesNothing`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_cli_no_longer_names_the_project_path_port` | couverte |
| Les accesseurs de MinosApplication typés moteur sont tenus par un cliquet | tous (table vide) | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_an_accessor_outside_the_list_is_refused_with_its_name_and_type`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_entry_added_to_the_empty_table_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_surface_reaching_the_composition_root_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_real_list_matches_the_real_application` | couverte |
| Un module de contrat reste sous les surfaces | tous | V1 | `scripts/architecture/test_check_module_boundaries.py#test_a_contract_module_may_not_depend_on_a_surface`, `scripts/architecture/test_check_module_boundaries.py#test_a_contract_module_sees_the_composition_root_in_tests_only`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_an_engine_type_back_in_nexus_is_refused_against_the_real_list`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#contractModulesSitBelowTheSurfaces` | couverte |
| Aucune surface ne dépend d'une autre surface | tous | V1 | `scripts/architecture/test_check_module_boundaries.py#test_no_surface_depends_on_another_surface_in_any_scope`, `scripts/architecture/test_check_module_boundaries.py#test_a_surface_may_depend_on_a_contract_module`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#noSurfaceUsesAnotherSurface` | couverte |
| Le signal sémantique NEXUS est déclaré non qualifié | « Documentation honnête » : recherche textuelle, sans test | — | `scripts/architecture/test_check_module_boundaries_packages.py#test_the_nexus_semantic_signal_stays_declared_as_not_qualified` | partielle |
| La politique de frontières partagée a une source unique | « Compteur de la vue bytecode » : aucune mutation du fichier exécutée | V8 | `scripts/architecture/test_check_module_boundaries.py#test_the_real_policy_is_the_source_of_the_guard_tables`, `scripts/architecture/test_check_module_boundaries.py#test_an_edge_removed_from_the_file_fails_the_dependency_policy`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#surfacesUseOnlyListedEngineTypes` | partielle |
| Une source de politique illisible fait échouer les deux lecteurs | tous | V8 | `scripts/architecture/test_check_module_boundaries.py#test_a_missing_file_is_refused`, `scripts/architecture/test_check_module_boundaries.py#test_an_unknown_key_is_refused`, `scripts/architecture/test_check_module_boundaries.py#test_an_unknown_module_in_an_edge_is_refused`, `minos-app/src/test/java/com/minos/app/architecture/ModuleBoundaryPolicyTest.java#aMissingFileIsRefused`, `minos-app/src/test/java/com/minos/app/architecture/ModuleBoundaryPolicyTest.java#anUnknownKeyIsRefused` | couverte |
| Le test ArchUnit ne redéclare aucune table de politique | tous | V8 | `scripts/architecture/test_check_module_boundaries_documents.py#test_a_copied_allowed_table_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_test_that_no_longer_reads_the_policy_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_the_real_test_reads_the_single_source` | couverte |
| La portée d'une dépendance hors compilation est écrite dans la documentation de dépendances | tous | — | `scripts/architecture/test_check_module_boundaries_documents.py#test_the_generated_document_writes_the_scope_outside_compilation`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_missing_scope_is_refused_naming_the_dependency_and_the_expected_scope`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_see_also_parenthesis_after_a_compile_dependency_is_not_a_scope`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_scope_written_for_a_compile_dependency_is_refused` | couverte |
| Les racines de packages citées par la documentation d'un module sont les siennes | tous | — | `scripts/architecture/test_check_module_boundaries_documents.py#test_a_package_root_omitted_from_the_sources_line_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_package_root_of_another_module_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_section_without_a_sources_line_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_sources_line_with_the_source_directory_only_is_accepted` | couverte |
| Les interfaces citées par la documentation d'un module existent et sont attribuées au bon module | tous | — | `scripts/architecture/test_check_module_boundaries_documents.py#test_a_port_attributed_to_the_wrong_module_is_refused_naming_its_real_module`, `scripts/architecture/test_check_module_boundaries_documents.py#test_none_is_refused_for_a_module_that_declares_a_public_interface`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_type_no_module_declares_is_refused`, `scripts/architecture/test_check_module_boundaries_documents.py#test_the_current_document_matches_the_real_poms` | couverte |
| L'historique d'import est lu et écrit par un port | 3/5 (littéral absent de l'application et détenteur unique du format : recherche textuelle, aucun gate) | — | `minos-cli/src/test/java/com/minos/cli/ImportHistoryFailureTest.java#aSuccessfulHistoryWriteStaysSilent`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportHistoryInspectionTest.java#theInspectionAfterAnImportShowsItsSnapshotProviderVersionAndDate`, `minos-bootstrap/src/test/java/com/minos/bootstrap/DefaultMinosApplicationComposerTest.java#theImportHistoryStoreIsTheFileStoreOfTheHomeAndAReadingCreatesNothing`, `scripts/architecture/check-module-boundaries.py` (A11, `.github/workflows/pr-ci.yml#Maven module-boundary fitness gate`) | partielle |
| Le format de l'historique d'import reste lisible | tous | — | `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#aHistoryInTheEarlierFormatIsReadWithAnEmptyVersionAsAbsent`, `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#aProjectWithoutHistoryReadsEmptyAndCreatesNothing`, `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#anAsciiHistoryIsWrittenAsPropertiesAndPrivate`, `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#aSecondWriteReplacesTheFirstAndLeavesNoTemporary` | couverte |
| Un historique d'import illisible est refusé sans fuite | tous | — | `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#aHistoryWithoutASnapshotIdIsRefusedByItsLeafName`, `minos-application/src/test/java/com/minos/application/ProjectInspectionServiceRefusalMessageTest.java#theRefusalOfTheHistoryPortIsRelayedWithoutAPath`, `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java#aHistoryBeyondTheByteBoundIsRefused`, `minos-cli/src/test/java/com/minos/cli/ImportHistoryFailureTest.java#aFailedHistoryWriteIsJournaledAndTheImportStillSucceeds` | couverte |
| Le fournisseur d'embeddings appris est fourni par la racine de composition | tous | V6 | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/M23SemanticProviderConfigurationTest.java#nativeOpenCanSelectExplicitLoopbackLearnedProvider`, `minos-bootstrap/src/test/java/com/minos/bootstrap/DefaultMinosApplicationComposerTest.java#theLearnedProviderIsOllamaWithItsDefaultsAndAnotherIdentifierIsNotSupplied`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_matches_both_tables`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_qualified_name_of_an_adapter_is_refused`, `minos-application/src/test/java/com/minos/application/LearnedEmbeddingProviderSettingsTest.java#aProviderTheRootDoesNotSupplyIsRefusedWithoutFallback`, `minos-application/src/test/java/com/minos/application/LearnedEmbeddingProviderSettingsTest.java#anInvalidSettingIsRefusedBeforeTheRootIsAsked` | couverte |
| Les fournisseurs du graphe de programme sont fournis par la racine de composition | tous | V6 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProgramGraphProviderCompositionTest.java#anOpenedApplicationHasTheProductionProvidersInOrder`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProgramGraphProviderCompositionTest.java#theRelationshipProviderAloneIsCompletedWithTheJavaAnalyserAndTheSidecar`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ProgramGraphProviderCompositionTest.java#anotherProviderIsCompletedWithTheSidecarOnly`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_service_naming_an_adapter_again_is_refused_with_the_file_and_the_class`, `minos-application/src/test/java/com/minos/application/ProgramGraphProviderAssemblyTest.java#anEmptyProductionListIsRefusedBeforeAnyCompletion` | couverte |
| Les API d'infrastructure du JDK nommées par l'application le sont par liste fermée | tous | V1 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_new_http_client_of_the_application_is_refused_with_the_file_and_the_api`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_matches_both_tables`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_listed_file_that_no_longer_names_an_api_is_refused_as_stale`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_api_mentioned_in_a_comment_or_a_literal_only_is_accepted` | couverte |
| Une classe d'adaptateur embarquée n'est nommée que par sa famille | tous | V1 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_service_naming_an_adapter_again_is_refused_with_the_file_and_the_class`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_listed_files_and_classes_are_accepted_and_the_family_names_itself`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_tree_matches_both_tables`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_adapter_entry_without_a_class_is_refused_as_stale`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_api_user_missing_from_the_adapters_is_refused_with_the_class_and_the_list`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_api_user_missing_from_the_adapters_is_refused_even_when_another_source_names_it`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_every_api_user_listed_as_an_adapter_is_accepted_and_an_adapter_may_name_no_api` | couverte |
| Le câblage des fournisseurs par la racine ne change aucune sortie publique | tous (goldens comparés par les tests de caractérisation ; `git diff --exit-code` non rejoué en CI) | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#mcpToolOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#javaApiOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2CompositionCharacterizationTest.java#assemblerConsultsTheSelectedBackendInAFixedOrderAndCloseIsIdempotent` | couverte |
| Les classes de production de minos-app sont tenues par liste fermée | tous | V1 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_assembly_matches_its_list`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_new_production_class_is_refused_with_its_name_and_the_advice`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_stale_entry_is_refused_with_the_request_to_remove_it`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_entry_without_a_role_is_refused` | couverte |
| Les cas d'usage reçoivent leurs collaborateurs et non l'application | tous | V1 | `minos-application/src/test/java/com/minos/application/UseCasePackagesDependencyTest.java#noUseCasePackageImportsATypeOfTheFacadePackage`, `scripts/architecture/check-module-boundaries.py` (A8, `.github/workflows/pr-ci.yml#Maven module-boundary fitness gate`), `minos-application/src/test/java/com/minos/application/indexing/ProjectIndexingUseCaseTest.java#aForcedIndexingIsCompleteAndADryRunWritesNoState`, `minos-application/src/test/java/com/minos/application/indexing/ProjectIndexingDependenciesTest.java#aMissingCollaboratorIsRefusedByName` | couverte |
| La façade expose les cas d'usage, construits à la demande | 3/4 (surfaces servies par la façade : recherche de `UseCase.of(` et `UseCase.viaWsl(` sans gate, garantie seulement par la compilation du reactor) | — | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java#aSymbolQueryAnswersOnAWriteProtectedHomeAndLeavesItUntouched`, `minos-application/src/test/java/com/minos/application/UseCaseFacadeTest.java#openingAsksNoUseCaseCollaboratorOfTheCompositionRoot`, `minos-application/src/test/java/com/minos/application/UseCaseFacadeTest.java#theLocalIndexingAndTheExportAreBuiltOnceOnFirstRequest`, `minos-application/src/test/java/com/minos/application/UseCaseFacadeTest.java#noWslRouteYieldsEmptyWithoutResolvingAnything`, `minos-application/src/test/java/com/minos/application/UseCaseFacadeTest.java#aFailingMaterializerIsPropagatedAndTheNextRequestTriesAgain` | partielle |
| L'injection des cas d'usage ne change aucune sortie publique | tous (goldens comparés par les tests de caractérisation ; `git diff --exit-code` non rejoué en CI) | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#mcpToolOutputsAreUnchanged`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#javaApiOutputsAreUnchanged`, `minos-cli/src/test/java/com/minos/cli/operations/LocalRemoteIndexOperationsRefusalTest.java#productionWiringRefusesBeforeAnyMaterializationOnTheCurrentHost` | couverte |
| La documentation courante ne cite aucune ligne du garde de frontières | tous | — | `docs/developer/quality-gates.md` ; commande `git grep` de la spécification, rejouée à la clôture du changement, aucun gate | partielle |
| La documentation des gates nomme chaque fichier du garde de frontières | tous | — | `docs/developer/quality-gates.md`, `scripts/architecture/test_check_module_boundaries_documents.py#test_quality_gates_names_every_file_of_the_guard`, `scripts/architecture/test_check_module_boundaries_documents.py#test_quality_gates_has_a_bullet_for_every_rule_of_the_guard` | couverte |
| Le point d'entrée du garde exécute chacune de ses règles | tous | V3 | `scripts/architecture/test_check_module_boundaries.py#test_the_real_run_passes_and_calls_every_rule`, `scripts/architecture/test_check_module_boundaries.py#test_the_error_of_every_rule_turns_main_red`, `scripts/architecture/test_check_module_boundaries.py#test_the_lists_of_exceptions_are_closed`, `scripts/architecture/test_check_module_boundaries.py#test_the_rule_modules_are_found_on_disk` | couverte |
| Le lanceur partagé des gardes d'architecture a son propre auto-test | tous | V3 | `scripts/architecture/test_gate_runner.py#test_a_report_is_printed_on_stdout_with_code_0`, `scripts/architecture/test_gate_runner.py#test_an_exception_is_reported_on_stderr_with_code_1`, `scripts/architecture/test_gate_runner.py#test_an_interruption_propagates_and_is_never_a_success` | couverte |
| La façade ne rend ni type du moteur ni racine de composition | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_composition_root_is_refused_and_a_package_private_one_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_engine_accessor_reintroduced_with_an_empty_table_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_entry_added_to_the_empty_table_is_refused`, `minos-application/src/test/java/com/minos/application/MinosApplicationTestAccessTest.java#theFacadeKeepsEveryRelayedPortPackagePrivate`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_signature_taking_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_package_private_signature_or_a_non_engine_parameter_is_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_builder_keeps_its_engine_parameters`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_real_application_takes_no_engine_type` | couverte |
| Les tests lisent un port de l'application par un accès de test | tous | — | `scripts/architecture/test_check_module_boundaries.py#test_the_test_jar_in_test_scope_is_accepted`, `scripts/architecture/test_check_module_boundaries.py#test_the_test_jar_in_another_scope_is_refused_with_module_type_and_scope`, `scripts/architecture/test_check_module_boundaries.py#test_the_real_poms_declare_the_test_jar_in_test_scope`, `minos-application/src/test/java/com/minos/application/MinosApplicationTestAccessTest.java#everyRelayReturnsTheInstanceTheApplicationWasBuiltWith`, `minos-app/src/test/java/com/minos/packaging/ApplicationTestAccessPackagingIT.java#neitherTheApplicationJarNorTheShadedJarCarriesTheTestAccess`, `minos-application/src/test/java/com/minos/application/UseCaseFacadeTest.java` | couverte |
| Le retrait des accesseurs de la façade ne change aucune sortie publique | tous | — | `minos-app/src/test/resources/characterization/` inchangé (`git diff --exit-code` à l'implémentation, PR #816) ; `minos-app/src/test/java/com/minos/packaging/ApplicationTestAccessPackagingIT.java#theTestJarOfTheApplicationCarriesTheTestAccessAndNoService` | partielle |
| La documentation courante ne présente pas la façade comme une racine de composition | tous | — | `docs/developer/public-surfaces.md`, `docs/architecture/adr/ARCH-0042-racine-de-composition.md`, `docs/architecture/adr/README.md` ; commandes `git grep` des scénarios, aucun gate | partielle |
| La table de rupture de la façade ne promet aucun remplaçant absent | tous | — | `docs/user/java-api.md` ; commande du scénario, aucun gate | partielle |
| Le test-jar de l'application ne publie que la classe d'accès | tous | V2 | `scripts/architecture/test_check_module_boundaries.py#test_a_widened_completed_or_missing_include_is_refused_with_the_value_found`, `scripts/architecture/test_check_module_boundaries.py#test_excludes_are_refused`, `scripts/architecture/test_check_module_boundaries.py#test_a_second_or_a_missing_test_jar_execution_is_refused`, `scripts/architecture/test_check_module_boundaries.py#test_the_real_pom_publishes_the_access_class_only`, `minos-app/src/test/java/com/minos/packaging/ApplicationTestAccessPackagingIT.java#theTestJarOfTheApplicationCarriesNothingButTheTestAccessOutsideMetaInf` | couverte |
| Les opérations locales reçoivent leurs collaborateurs et seule la façade lit ses ports | tous | V2 | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#onlyTheFacadeReadsItsPorts`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aMissingCollaboratorIsNamedBeforeTheRegistryIsRead`, `minos-application/src/test/java/com/minos/application/LocalOperationsAssemblyTest.java#theProviderPlatformReadsTheCatalogAtEachCall`, `minos-application/src/test/java/com/minos/application/LocalOperationsAssemblyTest.java#theGitQueryOfAnApplicationAsksItsGitPort` | couverte |
| Les points d'entrée publics des opérations locales sont conservés | signatures relevées par `javap -public`, aucun gate | — | `minos-application/src/test/java/com/minos/application/LocalOperationsAssemblyTest.java#theSymbolQueryOfAnApplicationIsBuiltOverItsQueryService`, `minos-application/src/test/java/com/minos/application/LocalOperationsAssemblyTest.java#theGitQueryOfAnApplicationAsksItsGitPort` | partielle |
| Les ports sans lecteur sont retirés de la façade | absence tenue par la compilation ; aucun test ne refuse une réintroduction privée au package | V2 | `minos-application/src/main/java/com/minos/application/MinosApplication.java` | partielle |
| Le dossier de la capacité nomme chaque règle du garde | tous | V1 | `scripts/architecture/test_check_module_boundaries_documents.py#test_the_dossier_lists_exactly_the_rules_of_the_guard`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_label_removed_from_the_documentation_is_seen`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_new_rule_module_or_label_is_seen` | couverte |
| Les points d'entrée publics des opérations locales sont éprouvés sur une application | tous | V2 | `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aPublishedImportThroughTheApplicationAppliesItsRetention`, `minos-application/src/test/java/com/minos/application/LocalOperationsAssemblyTest.java#theSymbolQueryOfAnApplicationIsBuiltOverItsQueryService` | couverte |
| Une méthode générique ou un import joker de la façade ne contourne pas A11 | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_signature_taking_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_generic_method_returning_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_static_method_returning_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_wildcard_import_of_an_engine_package_in_the_facade_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_generic_signature_without_an_engine_type_is_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_real_application_takes_no_engine_type` | couverte |
| Le dossier des frontières n'écrit aucun décompte de la politique | tous (nombres écrits en chiffres seulement ; preuves d'écart par la commande du scénario, aucun auto-test) | — | `scripts/architecture/test_check_module_boundaries_documents.py#test_the_dossier_writes_no_count_of_the_policy`, `scripts/architecture/test_check_module_boundaries_documents.py#test_a_count_written_back_into_the_dossier_is_seen` | partielle |
| L'écriture d'une déclaration de la façade ne contourne pas A11 | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_an_annotation_inside_a_declaration_does_not_hide_it`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_member_is_read_whatever_the_case_of_its_name`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_header_written_over_several_lines_is_read`, `scripts/architecture/test_check_module_boundaries_facade.py#test_declarations_without_an_engine_type_are_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_unreadable_member_header_fails_closed`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Un import qui passe par un type du moteur ne contourne pas A11 | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_wildcard_import_through_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_static_import_of_a_nested_engine_type_is_read`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_static_import_outside_the_engine_or_shadowed_is_accepted` | couverte |
| La façade ne rend pas la racine de composition par une méthode statique | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_static_composition_root_is_refused` | couverte |
| La façade n'a aucun champ public typé moteur | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_field_of_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_field_of_the_composition_root_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_field_without_an_engine_type_or_not_public_is_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_unreadable_public_field_fails_closed`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Le `Builder` est le seul type imbriqué public de la façade | tous | V2 | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_public_nested_type_other_than_the_builder_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_builder_and_non_public_nested_types_are_accepted` | couverte |
| Un import est lu quelle que soit sa position dans la ligne | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_an_import_is_read_wherever_it_stands_on_its_line`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_following_another_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_import_written_in_a_comment_or_a_literal_is_not_an_import`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_escaped_quote_does_not_close_a_text_block`, `scripts/architecture/test_check_module_boundaries_adapters.py#SourceBoundaryRuleTest.test_a_wildcard_import_following_another_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#RuntimeLocalExportRuleTest.test_a_wildcard_import_following_another_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#StoragePackageIsolationRuleTest.test_a_wildcard_import_following_another_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#PostgresqlBackendIsolationRuleTest.test_a_wildcard_import_following_another_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_cycle_closed_by_a_wildcard_following_another_import_on_its_line_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_package_wildcard_following_another_import_on_its_line_references_the_type`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Un joker sur un type du module visé échoue en A11 et en A13 | tous | V4 | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_of_an_engine_type_is_refused_in_a_surface_and_a_contract_module`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_of_a_listed_engine_type_is_refused_without_asking_to_remove_the_entry`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_of_a_type_of_another_adapter_is_refused`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_wildcard_imports_outside_the_engine_and_static_ones_are_not_refused` | couverte |
| Un joker sur une classe d'adaptateur échoue en A2 | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_wildcard_import_on_the_members_of_an_adapter_class_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_wildcard_import_on_the_members_of_a_domain_type_is_accepted` | couverte |
| Un nom coupé autour d'un point est lu en entier | tous | — | `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_name_cut_around_its_dots_is_read_in_a_surface`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_name_of_another_adapter_cut_around_its_dots_is_read`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_wildcard_import_of_another_adapter_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_wildcard_import_of_the_facade_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_cut_name_in_a_comment_or_a_literal_is_ignored_and_before_an_ellipsis_is_read`, `scripts/architecture/test_check_module_boundaries_adapters.py#SourceBoundaryRuleTest.test_a_name_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#RuntimeLocalExportRuleTest.test_a_name_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#StoragePackageIsolationRuleTest.test_a_name_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#PostgresqlBackendIsolationRuleTest.test_a_name_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_cycle_closed_by_a_name_cut_around_its_dots_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_name_cut_around_its_dots_references_the_type`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Un échappement Unicode ne cache rien aux règles de frontières | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#SourceBoundaryRuleTest.test_a_name_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#RuntimeLocalExportRuleTest.test_a_name_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#StoragePackageIsolationRuleTest.test_a_name_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#PostgresqlBackendIsolationRuleTest.test_a_name_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_call_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_word_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_escaped_line_break_ends_a_line_comment`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_escaped_backslash_opens_no_escape`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_name_written_with_a_unicode_escape_is_read`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_launcher_written_with_a_unicode_escape_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_package_declared_with_a_unicode_escape_is_the_same_package`, `scripts/architecture/test_check_private_io.py#test_an_escaped_line_break_ends_a_line_comment` | couverte |
| Une annotation dans un nom qualifié ne le cache pas | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_name_interrupted_by_an_annotation_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_annotation_holding_an_annotated_name_is_read_once_and_in_full`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_annotation_whose_arguments_do_not_close_fails_the_guard`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_an_annotation_inside_a_qualified_name_does_not_hide_it`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_name_of_another_adapter_interrupted_by_an_annotation_is_read`, `scripts/architecture/test_check_module_boundaries_ratchets.py#test_a_type_named_by_an_annotation_inside_a_name_is_still_read`, `scripts/architecture/test_check_module_boundaries_packages.py#test_a_cycle_closed_by_an_escaped_or_annotated_name_is_refused`, `scripts/architecture/test_check_module_boundaries_packages.py#test_an_escaped_annotated_or_annotating_name_references_the_type` | couverte |
| A19 lit le joker sur une API d'infrastructure | tous | — | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_wildcard_import_of_an_infrastructure_package_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_http_connection_under_a_wildcard_of_java_net_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_wildcard_of_java_net_without_the_http_connection_is_accepted`, `scripts/architecture/check-module-boundaries.py` | couverte |
| La documentation courante ne présente aucune fabrique retirée des cas d'usage | tous, par la commande de la spécification ; la réintroduction n'est rejouée que sur une copie, sans gate | — | `docs/developer/java-indexing-via-wsl.md`, `docs/architecture/diagrams/capacites/indexation-java-via-wsl.md` ; commande `git grep` de la spécification, rejouée à la clôture du changement, aucun gate | partielle |
| La déclaration de la façade et ses clauses `throws` ne contournent pas A11 | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_an_engine_type_in_the_declaration_of_the_class_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_engine_type_in_the_declaration_written_in_another_form_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_declaration_cut_by_any_line_ending_is_read`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_throws_clause_naming_an_engine_type_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_throws_clause_is_read_whatever_the_line_ending`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_composition_root_in_the_declaration_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_declaration_without_an_engine_type_is_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_jdk_the_builder_and_package_private_members_are_accepted`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_class_declaration_that_cannot_be_found_fails_closed`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_real_application_names_no_engine_type_in_its_declaration_or_throws_clauses`, `scripts/architecture/check-module-boundaries.py` | couverte |
| La façade n'hérite d'aucune classe et n'implémente que des interfaces listées | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_superclass_of_the_facade_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_bounded_type_parameter_is_no_extends_clause`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_interface_outside_the_facade_supertypes_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_unused_entry_of_the_facade_supertypes_is_refused`, `scripts/architecture/check-module-boundaries.py` | couverte |
| Les clauses `throws` de la façade sont lues en entier | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_the_composition_root_in_a_throws_clause_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_each_engine_type_of_a_throws_clause_is_reported`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_signature_ended_by_a_semicolon_as_last_member_is_read`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_signature_end_with_unclosed_parentheses_fails_closed`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_signature_without_body_or_semicolon_fails_closed` | couverte |
| Les clauses de supertypes de la façade sont lues sans refus à tort | tous | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_wildcard_bound_of_a_type_argument_is_no_extends_clause`, `scripts/architecture/test_check_module_boundaries_facade.py#test_an_implemented_generic_interface_is_read_without_its_type_arguments`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_type_parameter_section_after_a_blank_is_read`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_name_ending_with_a_clause_keyword_is_no_clause`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_name_starting_with_a_clause_keyword_is_no_clause`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_permitted_subclass_is_no_implemented_type`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_closing_chevron_balanced_by_a_later_opening_one_fails_closed` | couverte |
| Seul le type du JDK admis passe la liste fermée des supertypes | tous (un type ajouté au paquet de la façade par une dépendance hors reactor n'est pas lu) | — | `scripts/architecture/test_check_module_boundaries_facade.py#test_a_qualified_or_imported_homonym_of_the_jdk_interface_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_a_same_package_homonym_of_the_jdk_interface_is_refused`, `scripts/architecture/test_check_module_boundaries_facade.py#test_the_jdk_interface_is_accepted_however_it_is_written` | couverte |
| Le pilote PostgreSQL est celui du chargeur de MINOS | tous | V6, V9 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresDriverLoadingTest.java#theFirstConnectionUsesTheDriverOfTheLoaderOfMinos`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresDriverLoadingTest.java#aDriverThatDoesNotRecognizeTheUrlIsNotAnUnreachableServer`, `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#thePostgresqlBackendReportsTheRefusalOfTheDriverOfTheJar`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresConnectionFactoryPoolTest.java#aSessionOfTheProductionDriverHasTheTimeoutTheSchemaAndTheNameOfMinos` | couverte |
| Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique | tous | V3, V10 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_primitive_naming_a_storage_port_is_refused_with_the_file_and_the_type`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_wildcard_import_is_refused_even_when_a_type_of_the_package_is_listed`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_sub_package_is_held_to_the_same_list`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_stale_entry_is_refused_naming_it`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_missing_or_empty_package_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_primitives_name_only_the_listed_types` | couverte |
| JGit n'est nommé en production que par le module d'intégration Git | tous ; un type JGit obtenu sans être nommé n'est pas lu | V3, V10 | `scripts/architecture/test_check_module_boundaries_adapters.py#test_jgit_declared_by_another_module_is_refused_wherever_it_is_written`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_jgit_declared_by_the_root_pom_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_dependency_whose_coordinates_are_not_literal_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_a_production_source_of_another_module_naming_jgit_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_tests_comments_and_literals_may_name_jgit`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_an_owner_that_names_jgit_no_more_in_production_blinds_the_rule_and_is_refused`, `scripts/architecture/test_check_module_boundaries_adapters.py#test_the_real_reactor_names_jgit_in_one_module` | couverte |

Le garde et ses auto-tests tournent dans le job `invariants` de `pr-ci.yml` ; les tests ArchUnit dans les jobs
`Verify` (Linux et Windows).

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le nombre de cycles connus est écrit dans deux exigences (table des cycles, code de production) | `scripts/architecture/module_boundary_packages.py` (`KNOWN_PACKAGE_CYCLES`) | Clos : les deux exigences attendent une table vide, et le garde affiche ce décompte |
| E2 | Compte de modules faux dans le scénario du stockage réuni | `pom.xml`, `scripts/architecture/module-boundaries.json` (section `modules`) | Clos : le scénario n'écrit aucun nombre, les modules se lisent dans la liste de la politique (changement `aligner-la-prose-d-architecture-sur-le-code`) |
| E3 | Une exigence comptait les découvertes de service de production | `scripts/architecture/test_check_module_boundaries_adapters.py` (`test_the_real_tree_passes_a_loader_at_every_site`) | Clos : l'exigence « Aucune découverte de service de production n'omet le chargeur » ne compte plus les sites (changement `actualiser-le-dossier-des-frontieres-de-modules`) |
| E4 | Le scénario « Décomptes du cliquet » attend des décomptes figés que le cliquet a dépassés, dans un format d'affichage différent de celui du garde : il échouerait tel qu'écrit | `openspec/specs/frontieres-de-modules/spec.md#Les familles de l'indexation ne sont plus nommées par les surfaces`, `openspec/specs/frontieres-de-modules/spec.md#Décomptes du cliquet`, `scripts/architecture/module-boundaries.json` (section `engineTypesNamedBySurface`) | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E5 | L'exemple de type du moteur « déjà listé » pour la CLI (`io.PrivateLocalStorage`) est sorti de la liste ; le test s'appuie sur un autre type | `openspec/specs/frontieres-de-modules/spec.md#Nouveau fichier qui nomme un type déjà listé` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E6 | Un gate cité par une exigence (`check-polyglot-provider-consistency.py`) n'a pas d'étape à son nom dans un workflow | `scripts/remediation/check-post-mne.py#ACTIVE_MILESTONE_GATES`, `.github/workflows/pr-ci.yml#check-polyglot-provider-consistency.py --self-test` | Clos : le job `invariants` l'exécute par `check-post-mne.py`, et son auto-test évalue d'abord le dépôt |
| E7 | Le test du diagnostic de l'hôte n'affirme pas l'un des trois types que la spec cite (`runtime.HostCommandLocator`) | `scripts/architecture/test_check_module_boundaries.py` (`test_the_cli_no_longer_uses_the_host_mechanisms_of_the_engine`) | [Proposition] Compléter le test |
| E8 | Des scénarios appellent, sur une copie du dépôt, des accesseurs absents de `MinosApplication` : c'est la compilation qui échoue, pas la règle A11 | `openspec/specs/frontieres-de-modules/spec.md#Un accesseur du moteur chaîné par la CLI` (contrôle hébergé), `openspec/specs/frontieres-de-modules/spec.md#L'accesseur appelé par l'API` (activité Git) ; `minos-application/src/main/java/com/minos/application/MinosApplication.java` ne déclare aucun des accesseurs appelés | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E9 | La spec exige une raison écrite pour chaque entrée de la liste A11 | `scripts/architecture/module-boundaries.json` (section `engineTypesNamedBySurface`), `scripts/architecture/module_boundary_policy.py` (lecture stricte) | Clos : chaque entrée A11 porte une `reason` non vide, contrôlée à la lecture de la politique (AUD-ARC-04) |

## Questions ouvertes

Aucune.
