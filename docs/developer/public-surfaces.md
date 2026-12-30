# Surfaces publiques : CLI, API Java, MCP, IntelliJ et NEXUS

MINOS expose un même cœur métier par plusieurs adapters. Une capacité n’est jamais réimplémentée différemment pour chaque transport.

Les facts mécaniquement calculables — version, catalogue MCP, commandes CLI, formats et providers — sont générés depuis le code dans [`generated/product-facts.md`](generated/product-facts.md). Cette page décrit les responsabilités et invariants.

## Composition partagée

```mermaid
classDiagram
    class MinosApplication {
      <<application facade>>
      projectInspectionService()
      projectQueryService()
      architectureQuery()
      architectureCheckQuery()
      hotspotQuery()
      healthQuery()
      impactQuery()
      changeImpactQuery()
      snapshotComparisonQuery()
      snapshotFreshnessService()
      programGraphService()
      advancedImpactService()
      securityAnalysisService()
      semanticIndexService()
      semanticSearchService()
      semanticCorpusQueryService()
      semanticProjectionService()
      hybridSearchService()
      hybridContextBuilder()
      documentSearchService()
      workspaceIntelligence()
      runtimeIntelligenceService()
      teamControlPlane()
      projectIndexing()
      projectIndexingViaWsl()
      remoteIndexing()
      knowledgeExport()
    }
    class MinosCli { <<adapter>> }
    class MinosIdeProtocolV1 { <<external JSON protocol>> }
    class MinosIntellijPlugin { <<Java 21 client>> }
    class MinosApi { <<public interface v1>> }
    class MinosMultiRepositoryApi { <<public multi-repository interface v1>> }
    class ProviderPlatformApi { <<public provider diagnostics v1>> }
    class AdvancedCodeIntelligenceApi { <<public advanced analysis v1>> }
    class SemanticCodeIntelligenceApi { <<public semantic/hybrid v1>> }
    class SemanticExplorationApi { <<public semantic exploration v1>> }
    class DocumentSearchApi { <<public document search v1>> }
    class MinosTeamApi { <<public team control plane>> }
    class MinosMcpServer { <<read-only adapter>> }
    class ExplorerSession { <<optional read-only local HTTP surface>> }
    class NexusExportService { <<structured contract v1>> }
    class NexusSemanticSignalService { <<semantic signals v2 - non qualifié>> }

    MinosCli --> MinosApplication
    MinosIdeProtocolV1 --> MinosApplication
    MinosIntellijPlugin --> MinosIdeProtocolV1
    MinosApi --> MinosApplication
    MinosMultiRepositoryApi --|> MinosApi
    ProviderPlatformApi --> MinosApplication
    AdvancedCodeIntelligenceApi --> MinosApplication
    SemanticCodeIntelligenceApi --> MinosApplication
    SemanticExplorationApi --> MinosApplication
    DocumentSearchApi --> MinosApplication
    MinosTeamApi --> MinosApplication
    MinosMcpServer --> MinosApplication
    ExplorerSession --> MinosApplication
    NexusExportService --> MinosApplication
    NexusSemanticSignalService --> MinosApplication
```

Le diagramme montre les cas d’usage que rend la façade. Les accesseurs publics de `minos-application/src/main/java/com/minos/application/MinosApplication.java` font foi. Il omet l’ouverture, la fermeture, `home()`, `storageBackendId()` et `semanticVectorStore()`, qui rend un port de `minos-domain`. L’explorateur est décrit dans son [dossier de capacité](../architecture/diagrams/capacites/exploration-semantique.md).

`MinosApplication` est la composition locale partagée d’un `MINOS_HOME`. Les stores, caches, runtimes provider et services ne doivent pas être reconstruits par les transports.

La composition de production du `ProgramGraph` inclut le provider de relations, le provider Java avancé M22 et les sidecars fichiers. Les contract tests doivent partir de `MinosApplication.open()` afin d’empêcher qu’un provider qualifié isolément soit absent du produit livré.

## Couches d’intelligence

```text
snapshot structuré MINOS
   ├── symboles / relations / architecture / Git
   ├── ProgramGraph M19/M22
   │      ├── Impact v2
   │      └── Security paths
   ├── SemanticDocument M20/M23
   │      ↓ EmbeddingProvider optionnel
   │  SemanticVectorStore reconstruisible
   │      ├── SemanticSearch
   │      ├── HybridSearch
   │      └── HybridContext
   └── corrélations runtime M26
          └── OBSERVED_PARTIAL, jamais exhaustif
```

Le snapshot structuré reste autoritatif. `ProgramGraph` est une vue reconstructible capability-honest. L’index vectoriel est reconstructible. Les observations runtime ne mutent pas les facts statiques.

## CLI

`MinosCli` reste le dispatcher administratif et utilisateur. Le protocole `minos-ide` constitue l’adapter processus externe réservé aux clients IDE.

Administration :

```text
doctor
tools list / install / verify
providers [provider-id]
project add / list / inspect
index <project>
import-scip <project> ...
remote ...
runtime ...
team ...
```

Intégration IDE :

```text
ide handshake
ide program-graph
ide impact-v2
ide security-paths
ide semantic-index-status
ide semantic-index-sync
ide semantic-search
ide hybrid-search
ide hybrid-context
ide document-search
git-activity <project>
```

Codes de sortie stables :

```text
0 success
1 execution failure / diagnostic action required / architecture rule broken
2 usage error
3 partial result: valid for what was read, unreadable registry entries were counted and ignored
```

Les mutations restent explicites : une recherche ou une lecture ne déclenche ni indexation, ni import runtime, ni mutation team cachée.

## IntelliJ — protocole `minos-ide` v1

Le plugin `minos-intellij/` reste un client Java 21 externe du runtime MINOS Java 21. Il n’embarque aucune classe métier `com.minos:*`.

```text
IntelliJ plugin Java 21
   ↓ processus local JSON
minos-ide v1
   ↓
MinosApplication Java 21
```

Le PSI sert uniquement à identifier le contexte sous le caret ; les facts finaux viennent du snapshot et des services MINOS. Les positions suivent le contrat ligne base 1, colonne base 0 et encodage explicite UTF-8/16/32/UNKNOWN.

Opérations additives négociées par capabilities :

```text
program-graph
impact-v2
security-paths
semantic-index-status
semantic-index-sync
semantic-search
hybrid-search
hybrid-context
document-search
```

Le serveur IDE délègue à `ProgramGraphService`, `AdvancedImpactService`, `SecurityAnalysisService`, `SemanticIndexService`, `SemanticSearchService`, `HybridSearchService`, `HybridContextBuilder` et `DocumentSearchService`. Le plugin n’appelle pas `document-search`. Il ne produit aucune arête lui-même.

La compatibilité reste qualifiée avec **Plugin Verifier** sur les IDE cibles de la branche 261 ; aucun support d’une autre branche IntelliJ n’est revendiqué sans preuve dédiée.

Invariants UX :

- absence de security path ≠ preuve de sûreté ;
- score sémantique = `HEURISTIC` ;
- signaux lexical/graph = `DERIVED` ;
- ranking hybride = décision de sélection, pas fact structurel ;
- fallback structuré explicite si le sémantique est indisponible ;
- aucune colonne de source inventée.

## API Java

### `MinosApi` v1

Contrat historique fournisseur-indépendant M11/M12. Il n’expose ni SCIP, ni les stores, ni MCP.

Les extensions restent additives (`default methods`) : `getArchitectureGraph(...)`, `team()` et `importScipOutcome(...)`. Cette dernière restitue le `commitStatus` de l'import (`COMMITTED`, durabilité et/ou métadonnées en attente) et un diagnostic assaini, faits que `IndexImportDto` ne portait pas ; `importScip(...)` conserve son contrat exact et `CONTRACT_VERSION` reste `1`.

Une façade qui étend `MinosApi` doit **redéléguer** chaque opération plutôt qu'hériter d'un `default` : un `default` conçu pour une implémentation tierce répondrait `UNAVAILABLE` pour une capacité que l'application possède. L'invariant est vérifié par réflexion sur `LocalMinosMultiRepositoryApi`, sans liste de méthodes maintenue à la main.

Un argument `null` fourni par un appelant est classé `INVALID_REQUEST` par validation à la frontière publique (`MinosApiSupport.required`) — jamais par capture de `NullPointerException` dans `execute()`, qui présenterait un défaut interne de MINOS comme une erreur du client.

### `ProviderPlatformApi` v1

Contrat additif M17 : providers, versions, écosystèmes, profiles de capabilities, conformance et diagnostics runtime.

### `AdvancedCodeIntelligenceApi` v1

```java
ProgramGraphDto getProgramGraph(...)
AdvancedImpactDto analyzeImpactV2(...)
SecurityReportDto analyzeSecurityPaths(...)
```

Capabilities, natures, confiances, preuves et limitations restent explicites. Les traversées sont bornées.

### `SemanticCodeIntelligenceApi` v1

```java
SemanticIndexStatusDto getSemanticIndexStatus(String project)
SemanticIndexUpdateDto synchronizeSemanticIndex(String project)
SemanticSearchDto semanticSearch(String project, SemanticQuery query)
HybridSearchDto hybridSearch(String project, HybridQuery query)
HybridContextDto buildHybridContext(String project, ContextQuery query)
```

La synchronisation est administrative et explicite. Les recherches ne déclenchent pas de mutation cachée.

### `DocumentSearchApi` v1

```java
DocumentSearchDto searchDocuments(String project, DocumentQuery query)
```

Recherche dans la documentation ou la configuration, à part du contrat sémantique : un résultat ne porte aucun symbole.

### `MinosTeamApi`

Le contrôle team/tenant M27 est opt-in. Il expose workspaces, membres, bindings exact-snapshot, tokens, rétention, rotation et audit derrière authentification et RBAC fail-closed. Il ne constitue pas à lui seul un SaaS opéré : IdP, KMS, TLS, isolation processus, sauvegarde et disponibilité restent des frontières opérateur.

## MCP

MCP reste **strictement read-only**. Il n’expose pas `project add`, `tools install`, `index`, `import-scip`, l’import runtime, la synchronisation vectorielle mutante ni les mutations team.

Chemin d’appel :

```text
MCP tool
  ↓ validation/schema
MinosApplicationMcpBackend
  ↓
service typé MinosApplication
  ↓
renderer JSON déterministe
```

Catalogue courant : **37 tools**.

### Choix des outils publiés

`minos mcp --tools <all|core>` fixe le catalogue d'une session à son lancement ; sans l'option, tout est publié. `McpCommandLine` (`minos-cli`) lit le choix avant d'ouvrir quoi que ce soit et le passe à la route par `McpToolSelection`. `McpToolProfile` (`minos-mcp`) porte la liste de `core` ; `MinosMcpServer` filtre les tools construits, et le SDK refuse ensuite tout nom absent. `McpToolSelectionParityTest` tient les deux énumérations égales, car `minos-cli` ne dépend pas de `minos-mcp`.

`core` est un contrat public de quinze outils. Il contient tout tool que ses descriptions, ses schémas, ses messages ou les instructions du serveur nomment : `McpToolProfileTest` échoue sinon. Avec Docker, `DockerMcpTransport` exige l'étiquette d'image `io.minos.mcp.tools` avant de transmettre `core`, car un serveur ancien ignore ses arguments. Le choix raccourcit le catalogue ; il ne limite aucun accès.

`MinosMcpTools` garde le nombre d'outils, leur ordre et les refus ; une classe par famille déclare les siens. La liste des fichiers du catalogue lue par les gates est dans `scripts/quality/mcp_catalogue.py` : une nouvelle famille s'y ajoute.

### Liste des projets

`minos_projects` rend l’inventaire d’état du registre (`ProjectInspectionService.statusInventory`) : même isolement des entrées illisibles que `project list`, sans découverte des dépôts. Schéma sans argument, borne fixe de 1000 lignes (`MinosApplicationMcpBackend.MAX_LISTED_PROJECTS`), racine réduite à son nom. Un registre impossible à lister est une erreur nommée, tracée sous sa référence (`McpClientFailure.RegistryUnreadable`).

Le message d’une référence de projet inconnue ou ambiguë reste celui de `ProjectResolver`, commun aux trois surfaces ; `MinosMcpTools` y ajoute le nom de `minos_projects` et retire la mention de la commande `minos project list`, qu’un client MCP ne peut pas lancer.

### Textes publiés par le serveur MCP

Les descriptions du catalogue et les instructions de `MinosMcpServer` sont des constantes en anglais, sans numéro de jalon. Un tool dont le schéma publie `symbolId` nomme `minos_find_symbols` dans sa description. `MinosMcpToolsTest` lit le catalogue construit et le vérifie ; `MinosMcpServerIntegrationTest` vérifie les instructions sur une session réelle.

### Désignation d’un symbole

Les dix tools dont le schéma publie `symbolId` publient aussi `qualifiedName`. `McpToolArguments` lit exactement un des deux, valide les autres arguments, puis demande l’identifiant à `MinosMcpBackend.symbolIdOf` : les requêtes du backend ne portent qu’un `symbolId`. `ProjectQueryService.localSymbolIds` rend les identifiants des symboles non externes qui portent ce nom exact ; `MinosApplicationMcpBackend` refuse zéro ou plusieurs candidats par une `UsageException` à texte fixe, qui donne leur nombre et jamais le nom reçu. La résolution et l’opération lisent chacune le snapshot actif : si une indexation s’intercale, le tool répond comme pour un identifiant inconnu.

### Lecture d’une source

`minos_source` passe par `ProjectQueryService.readIndexedSource`, dans cet ordre : plage cohérente, projet résolu, snapshot actif, `CodeKnowledgeReader.findFileSymbols` borné à un symbole, puis seulement ouverture du fichier par `LocalSourceReader`. Le `fileId` reçu est comparé tel quel à ceux du snapshot : une autre écriture du même chemin (`./`, `..`, antislash, casse, flux NTFS) n’est pas un fichier connu. L’ouverture reste celle de `ConfinedFileOpener`, qui refuse tout lien symbolique, même vers un fichier du projet.

Un fichier non indexé, absent, hors racine ou illisible et un projet sans snapshot actif lèvent la même `UsageException` : la réponse n’apprend pas si un fichier non indexé existe. Le contenu vient du disque, ce que `IndexedSource.limitations()` déclare à chaque réponse. `get-source` (CLI) garde sa propre lecture, sans contrôle d’appartenance : son appelant a déjà accès au disque.

### Fraîcheur du snapshot

`minos_snapshot_freshness` passe par `SnapshotFreshnessService` : projet résolu, identifiant du snapshot actif, référence de `ProjectFingerprintSnapshotStore`, puis lecture de l’arbre par `ProjectFingerprintService.capture` et comparaison. Le service ne reçoit que ces ports de lecture : ni registre d’indexeurs, ni runtimes, ni bail. Une référence dont `indexSnapshotId` n’est pas le snapshot actif ne compte pas, parce qu’un import ou une indexation sur un arbre instable garde la référence précédente.

`SnapshotFreshness` a deux formes, `Compared` et `Unknown` : un état inconnu n’a aucun compteur. Une comparaison est réutilisée 5 secondes par projet et snapshot (64 projets et 1 Mi caractères de chemins au plus, soit 2 Mio, sans part de `HeapShare` : le cache est recensé dans `WeightedCacheInventoryTest`) ; le délai part de la fin de la lecture et les appels concurrents d’un projet partagent une lecture. Un état inconnu n’est jamais réutilisé. Un échec d’entrée-sortie pendant la lecture de l’arbre suit la voie opaque, avec référence.

### Règles d’architecture

`architecture-check` est une commande de la CLI seulement. Elle lit le fichier de l’opérateur (`ArchitectureRulesReader`), puis appelle `ProjectArchitectureCheckQuery`, réalisée par `LocalProjectArchitectureQuery` : un chargement du projet, le graphe d’`ArchitectureDependencyService`, puis `ArchitectureRuleChecker`. Le vérificateur ne dérive aucune dépendance : il juge les arêtes que `architecture` rend, et le rapport reprend leurs limitations.

Le format des règles est une surface publique, version 1 : clés fermées, lues en flux pour refuser une clé en double. L’ordre des refus est fixe : forme du fichier, avant toute ouverture de `MINOS_HOME` ; projet et snapshot ; snapshot dont aucun symbole ne porte de module (`ModuleFilterGuard`, même message que le filtre par module) ; module inconnu. Chaque défaut lève `ArchitectureRulesException`, dont `publicMessage()` retire une valeur qui ressemble à un chemin ou à un secret. Aucun fichier de règles n’est cherché dans le dépôt analysé.

### Activité et centralité par module

`hotspots` est une commande de la CLI seulement. Elle appelle `ProjectHotspotQuery`, réalisée par `ProjectHotspotService`, qui compose deux lectures : `ProjectArchitectureViewQuery` (vue de `architecture`, racine du projet et présence de modules dans le snapshot, en un seul chargement), puis `ProjectGitQuery.analyze`, avec les bornes et défauts de `GitActivityLimits` et sans jamais demander les adresses. `HotspotResultRenderer` ne rend rien du dépôt ni de ses auteurs.

Le rattachement des fichiers est décrit dans [`multi-repo-git.md`](multi-repo-git.md#activité-par-module). `ModuleHotspot` n’a aucun composant qui combine les deux signaux ; chacun porte sa nature. Une vue sans module se juge comme le filtre par module (`ModuleFilterGuard.recordsModules`), mais elle donne ici un rapport et non un refus : l’activité reste vraie, sans module à qui l’attribuer.

### Santé d’un dépôt

`health` est une commande de la CLI seulement. Elle lit le fichier de règles comme `architecture-check`, puis appelle `ProjectHealthQuery`, réalisée par `ProjectHealthService`. Une seule vue de `ProjectArchitectureViewQuery` sert les cycles, les règles (`ArchitectureRuleChecker`) et la répartition de l’activité (`ProjectHotspotService.distribute`) : les trois ne peuvent pas venir de deux snapshots. La fraîcheur, lue sur demande par `SnapshotFreshnessService`, n’est gardée que si elle porte sur ce snapshot.

`HealthSection` est scellée : une section a ses faits ou une raison, jamais les deux. Un refus du dépôt Git (`GIT_ACTIVITY_REFUSED`) et un arbre illisible (`ProjectTreeUnreadableException`, `PROJECT_TREE_UNREADABLE`) ne retirent que leur section ; un échec du registre, du stockage ou de MINOS après la lecture Git fait échouer la commande. `ProjectHealthRenderer` ne conclut rien.

### Impact de fichiers modifiés

`change-impact` et `minos_change_impact` appellent la même requête (`ProjectChangeImpactQuery`, réalisée par `ChangeImpactService`), avec les mêmes bornes et défauts (`ChangeImpactRequest`) et le même rendu (`ChangeImpactResultRenderer`). Le service charge une vue du snapshot actif et y lit tout : symboles non externes des fichiers, parcours unique depuis tous les symboles de départ (`ImpactAnalysisService`), relations `RELATED_TEST` entrantes. Un chemin reçu est une clé du snapshot, jamais un fichier à ouvrir.

Sans liste, le port `ChangedFilesSource` rend les fichiers changés depuis l’indexation de cette vue. `MinosApplication` le câble sur `SnapshotFreshnessService`, qui partage la lecture de l’arbre et sa réutilisation avec `minos_snapshot_freshness`. Le port garde `com.minos.impact` sans dépendance vers `com.minos.application`. L’absence de référence lève `ChangedFilesUnavailableException` : la CLI y ajoute `--files`, le MCP l’argument `files` (`McpClientFailure.ChangedFilesRequired`). Elle ne devient jamais une liste vide.

### Comparaison de deux snapshots

`compare` est une commande de la CLI seulement. Elle appelle `SnapshotComparisonQuery`, réalisée par `SnapshotComparisonService`, qui lit trois ports : `CodeKnowledgeSnapshotStore` (`retainedSnapshots`, `readRetained`, puis la vue active), `ProjectFingerprintSnapshotStore` et le registre. `SymbolInventory` réduit chaque snapshot à ses clés (genre, nom qualifié, signature, fichier, nom) ; `SymbolPairing` les apparie dans un ordre fixe. Aucune des deux ne lit `Symbol.id`, qui contient parfois la position.

`FileDifferences` est scellée : « fichiers non comparés » porte une raison et ne se lit jamais comme « aucun fichier changé ». Un refus est une `UsageException` qui nomme les snapshots conservés ; chaque identifiant passe seul par `PublicErrorMessages`, pour qu’un identifiant masqué ne masque pas les autres. La lecture d’un snapshot conservé est décrite dans [`indexing-and-storage.md`](indexing-and-storage.md#lire-un-snapshot-conservé).

### Activité Git

`minos_git_activity` et `git-activity` lisent la même requête (`ProjectGitQuery`), les mêmes bornes et défauts (`GitActivityLimits`) et le même rendu (`GitActivityRenderer`, `minos-application`), qui a deux formes : `render` garde tout, pour un appelant local ; `renderWithoutIdentity`, pour le MCP, omet `authorName`, `authorEmail` et `workTree`. Les clés sont absentes, pas masquées. La requête du MCP ne demande jamais les adresses.

`IdentityMask` retire du sujet d’un commit la première ligne d’identité et ce qui la suit (Git replie le premier paragraphe sur une ligne, sa fin n’est donc plus connue), puis chaque adresse que la ponctuation couperait en plusieurs mots ou dont le domaine est un littéral entre crochets, puis chaque mot qui contient une adresse ; la branche et le remote ne perdent que leurs adresses. Le texte vient d’un dépôt non fiable : chaque motif le lit une seule fois, et chaque regard autour d'un `@` a une longueur fixe. Après une ponctuation, seul un nom de domaine d'au moins deux labels, sans `_`, est reconnu. L’analyse Git a déjà borné le sujet, en le coupant entre deux mots : une adresse n’arrive jamais au masque en partie seulement (voir [`multi-repo-git.md`](multi-repo-git.md#frontière-de-ressources-de-lanalyse)). Les chemins ne sont pas filtrés.

Un `IOException` ou un `IllegalArgumentException` de la requête devient `McpClientFailure.GitActivityUnreadable` : un texte fixe et la référence de trace, parce que le message d’origine nomme des comptes du poste. Seule exception, `UnsupportedObjectFormatException` devient `McpClientFailure.GitObjectFormatUnsupported` : un second texte fixe, sans référence, puisque le client reçoit toute la cause ; la CLI et l’API Java (`IO_FAILURE`) rendent le message d’origine. Toute autre exception suit la voie opaque. Le compte attendu du dépôt se lit sur un fichier témoin de `MINOS_HOME` ou, si ce répertoire est en lecture seule, auprès du système sans rien écrire (voir [`multi-repo-git.md`](multi-repo-git.md)).

### Journalisation du serveur MCP

stdout est réservé au protocole ; tout journal part sur **stderr**. MINOS journalise par `System.Logger` ; le SDK MCP et JGit journalisent par SLF4J, dont le seul fournisseur du jar ombré est `slf4j-jdk14` (`org.slf4j.jul.JULServiceProvider`). Les deux passent donc par `java.util.logging` et sa console (stderr, niveau `INFO` par défaut). Le réglage est celui du JDK : `-Djava.util.logging.config.file=<fichier>` ou `JAVA_TOOL_OPTIONS`. Limite : MINOS ne fournit pas de commande de réglage du niveau ; sans configuration, le niveau est celui par défaut de `java.util.logging`.

### Intelligence avancée

```text
minos_program_graph
minos_impact_v2
minos_security_paths
```

### Sémantique et hybride

```text
minos_semantic_index_status
minos_semantic_search
minos_hybrid_search
minos_hybrid_context
```

### Recherche dans les documents

`minos_search_documents`, `ide document-search` et `DocumentSearchApi` appellent `DocumentSearchService` ; les deux premiers partagent la projection `SemanticAnalysisResultRenderer.documentSearch`. La portée reste un texte jusqu’à `DocumentRequest.of`, qui refuse une valeur absente ou inconnue en nommant les deux admises, avant toute lecture. Le service est décrit dans [`semantic-hybrid-intelligence.md`](semantic-hybrid-intelligence.md).

Un `IOException` du service devient `McpClientFailure.DocumentsUnsearchable` : un texte fixe et la référence de trace, parce que le message d’origine peut nommer un compte du poste. Un registre illisible garde son propre traitement. L’API Java rend `IO_FAILURE`.

### M26 — runtime et dynamique

```text
minos_runtime_sessions
minos_runtime_report
minos_runtime_symbol
```

Chaque réponse runtime porte `OBSERVED_PARTIAL`, `exhaustive: false`, l’identité du snapshot et les limitations d’absence. L’absence d’observation ne prouve jamais la non-exécution.

### M27 — team / hosted control plane

```text
minos_team_tenant
minos_team_workspaces
minos_team_workspace
minos_team_members
minos_team_audit
```

Les tools team lisent `MINOS_TEAM_TOKEN` depuis le processus et n’acceptent aucun credential dans leurs arguments. Les mutations team restent des actions CLI/API explicites.

## NEXUS

`minos-nexus` est un module de contrat : il traduit l'export applicatif dans le contrat JSON NEXUS, et `minos-cli` est la seule surface qui en dépend. `NexusExportService` projette le snapshot actif vers le contrat structuré v1, servi par `minos nexus-export`. `NexusSemanticSignalService` (candidats code-local avec score, nature et limitations, contrat v2) est non qualifié par un client : aucune commande ni aucun client ne le consomme, et il n'est pas présenté comme une capacité disponible.

```text
MINOS → facts de code + retrieval/ranking local au code
NEXUS → ranking global multi-source + sélection finale + budget global de contexte
```

Les limitations `NEXUS_GLOBAL_RANKING_NOT_PERFORMED_BY_MINOS` et `NEXUS_MULTI_SOURCE_CONTEXT_BUDGET_NOT_OWNED_BY_MINOS` empêchent l’ambiguïté contractuelle.

## Runtime natif, remote et hosted

```text
runtime natif = administration + providers + CLI + MCP local + IDE + sémantique opt-in
worker remote = workspace éphémère + provenance/bundle vérifiés + sandbox backend explicite
hosted M27    = contrôle tenant embarqué opt-in, pas SaaS opéré complet
Docker MCP    = consommation read-only durcie optionnelle
```

Un workspace éphémère n’est pas présenté comme sandbox OS. La politique réseau `DENY` reste fail-closed tant qu’un backend qualifié Windows/Linux ne prouve pas son enforcement.

## Ajouter un provider ou une capability

1. implémenter le SPI approprié ;
2. déclarer uniquement les capabilities prouvées ;
3. fournir identités, nature, provenance et preuves ;
4. ajouter fixture et ground truth ;
5. qualifier discovery, runtime, snapshot et surfaces publiques ;
6. exposer toutes les limitations ;
7. ajouter un test vertical depuis `MinosApplication.open()` lorsque le claim concerne le produit livré.

## Ajouter un backend vectoriel

Un backend remplaçant `FileSemanticVectorStore` doit implémenter `SemanticVectorStore`, conserver snapshot/provider/model/dimensions et rester intégralement reconstruisible. Un ANN ou moteur externe n’est justifié que par des mesures reproductibles, conformément à ADR-0025 et `KEEP_CURRENT_M20_BACKEND`.

## Ajouter une nouvelle surface

1. réutiliser `MinosApplication` ;
2. définir des DTO/serialisations externes propres ;
3. imposer les mêmes bornes ;
4. conserver nature/provenance/limitations ;
5. ne pas déplacer le métier vers le transport ;
6. choisir explicitement read-only vs administratif ;
7. tester l’absence de fuite des types internes ;
8. ajouter une preuve verticale de composition.

## Qualité et cohérence

- tests composition root : provider wiring et capabilities depuis `MinosApplication.open()` ;
- tests API/MCP/IDE : mappings, bornes, erreurs et provenance ;
- tests M19/M22 : graphes, CFG, def-use, flux interprocéduraux et sécurité ;
- tests M20/M23 : vector store, Recall@K/MRR/nDCG, fallback, budgets et invalidation ;
- tests M25 : confinement, provenance, artefact, sandbox backend et `DENY` fail-closed ;
- tests M26 : format strict, corrélation et caractère partiel ;
- tests M27 : RBAC, isolation tenant, tampering, rotation, rétention et audit HMAC ;
- facts générés : `scripts/docs/product-facts.py --check` ;
- architecture : `scripts/architecture/check-module-boundaries.py` ;
- qualité : `scripts/quality/check-jacoco.py`.

Voir aussi [Intelligence sémantique et hybride — M20](semantic-hybrid-intelligence.md), [Plugin IntelliJ](../user/intellij-plugin.md), [Team / Hosted](team-hosted-mode.md) et [BE-0089](../architecture/adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md).
