# Design

**Profil :** complet. Le changement ajoute une option publique, un refus et un découpage de classe lu par des gates.

## Contexte

Motivation : `proposal.md`. Le mécanisme est simple ; ce qui demande du soin est de ne jamais laisser croire que le choix est appliqué quand il ne l'est pas, et de ne rien changer pour les clients configurés.

## État vérifié au HEAD

Relu au commit `7099ce05b`, avant l'implémentation : les lignes citées sont celles de ce commit.

| Fait | Preuve |
|---|---|
| 37 outils, dans une liste écrite en une méthode | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:121`, `specifications()` |
| Le catalogue d'une session est fixé à la construction, `listChanged` faux | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java`, `run(MinosApplication)` |
| `main` du serveur ignore ses arguments ; c'est l'entrée du conteneur | `MinosMcpServer.java:35-37` ; `docker/Dockerfile.mcp:49`, `docker/Dockerfile.mcp.release:72` |
| `minos mcp` n'est reconnu qu'avec un seul argument | `minos-cli/src/main/java/com/minos/cli/MinosLauncher.java:113` |
| La route passe par une interface sans paramètre d'outils | `minos-cli/src/main/java/com/minos/cli/McpLaunchRoute.java`, `run(Path)` |
| `docker exec` lance le serveur sans argument | `minos-app/src/main/java/com/minos/app/DockerMcpTransport.java:77-79` |
| `explorer serve` montre comment analyser une option avant d'ouvrir le home | `minos-cli/src/main/java/com/minos/cli/ExplorerCommandLine.java` |
| Installeur, clients JSON (Copilot JetBrains, Claude Desktop) : seul l'argument unique `mcp` est reconnu ; sinon l'entrée est conservée avec un avertissement, à l'installation et à la désinstallation | `scripts/install/configure-mcp-clients.ps1:359-383`, `:458-462`, `:503-507` |
| Installeur, Codex Desktop : un bloc marqué différent est réécrit avec `args = ["mcp"]` ; à la désinstallation, un bloc modifié est conservé | `scripts/install/configure-codex-mcp.ps1:208-238`, `:263-265` |
| Installeur, clients en ligne de commande (Copilot CLI, Claude Code, Codex CLI) : les arguments ne sont pas comparés ; l'entrée est conservée à l'installation et supprimée à la désinstallation si MINOS l'a créée | `scripts/install/configure-mcp-clients.ps1:680-689`, `:819-830` ; `scripts/install/configure-codex-mcp.ps1:285-290`, `:318-321` |

Mesure du 30 décembre 2026, réponse `tools/list` en octets, sans la fin de ligne : complet 34 112 ; `core` 16 341 ; équipe 1 592 (5 outils) ; observations d'exécution 2 834 (3) ; sémantique 1 360 (2) ; recherche dans les documents 1 172 (1). En tokens, seulement une estimation : environ 8 500 pour le catalogue complet, à 4 octets par token.

`core` : `minos_projects`, `minos_snapshot_freshness`, `minos_find_symbols`, `minos_find_usages`, `minos_find_callers`, `minos_find_callees`, `minos_find_implementations`, `minos_symbol_context`, `minos_source`, `minos_hybrid_search`, `minos_hybrid_context`, `minos_related_tests`, `minos_change_impact`, `minos_impact`, `minos_architecture`.

Non vérifié : comportement réel dans un conteneur ; effet de `core` sur la réussite d'un assistant.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une classe de 646 lignes porte tout le catalogue | AUD-ARC-21 | `MinosMcpTools.java` | Groupe 1 |
| Une entrée à trois arguments est conservée, réécrite ou supprimée par l'installeur, selon le client | besoin d'un `core` configuré | les trois lignes « Installeur » ci-dessus | Documenté par client ; l'installeur ne change pas (D6) |

## Exigences couvertes

| Exigence | Section |
|---|---|
| surfaces-publiques › Le lancement du MCP choisit les outils exposés | D1, D3, séquence |
| surfaces-publiques › Sans choix, le catalogue MCP complet est inchangé | D2 |
| surfaces-publiques › Un choix d'outils MCP inconnu est refusé avant toute ouverture | D4 |
| surfaces-publiques › Un catalogue MCP réduit contient tout outil que ses textes nomment | D1 |
| surfaces-publiques › Un conteneur qui ignore le choix d'outils MCP est refusé | D5 |

## Objectifs et non-objectifs

Objectif : un catalogue plus court, choisi explicitement. Non-objectif : sécurité par masquage, ou promesse de gain non mesurée.

## Responsabilités et frontières des composants

- `minos-cli` : `McpCommandLine` analyse `minos mcp`, porte son aide et les valeurs admises (`McpToolSelection`), puis appelle la route.
- `minos-app` : `McpBackendRouter` transmet le choix au serveur natif ou à `DockerMcpTransport`.
- `minos-mcp` : `McpToolProfile` donne la liste réduite ; `MinosMcpServer` filtre le catalogue ; `main` lit le même argument.

`minos-cli` ne dépend pas de `minos-mcp` (ARCH-0042) : les deux énumérations sont tenues égales par un test de parité dans `minos-app`, comme `ExitCodeContractParityTest`.

## Modèle de domaine et invariants

Voir la vue « Domaine ». Invariant : `core` est inclus dans `all`, et fermé sur les noms cités par ses textes.

## Traitements et interactions

Voir les vues « Séquence » et « Activité ».

## États et transitions

Non applicable : le choix est fixé au lancement et ne change pas pendant la session.

## Contrats d'interface

`minos mcp [--tools <all|core>]`. Aide : `minos mcp --help`, sans ouvrir le home. Codes : 0 fin de session ; 1 échec ou conteneur trop ancien ; 2 usage. Configuration d'un client : `args = ["mcp", "--tools", "core"]`. Protocole MCP inchangé. Contrats exécutables : golden `mcp-all-tools` inchangé ; golden `mcp-tools-list` ajouté avant le découpage, car `mcp-all-tools` ne garde ni les descriptions ni les schémas ; golden `mcp-core-tools` ajouté.

## Persistance et intégrité

Non applicable : rien n'est écrit ; le choix n'est pas mémorisé dans `MINOS_HOME`.

## Transactions, concurrence et idempotence

Deux sessions peuvent avoir deux choix : chaque processus porte le sien.

## Sécurité et isolation

Le serveur reste en STDIO et en lecture seule (ARCH-0017). La valeur est comparée à une liste fermée avant d'être passée à `docker exec` : seule la forme canonique de l'énumération est transmise, jamais le texte reçu. Le refus n'écrit pas sur la sortie standard.

## Erreurs et cas limites

| Cas | Comportement |
|---|---|
| `--tools` sans valeur, inconnue, répétée, ou autre argument | Code 2, home non ouvert |
| Conteneur sans étiquette, avec `core` | Code 1, message de recréation |
| Conteneur sans étiquette, sans option | Session complète, comme aujourd'hui |

## Observabilité et diagnostic

Aucun journal nouveau. Le client voit la liste réduite dans `tools/list`.

## Performance et volumétrie

Le filtre est appliqué une fois. Le gain mesuré porte sur les octets publiés, pas sur la qualité des réponses.

## Compatibilité et migration

Additive. Une CLI ancienne refuse déjà `minos mcp --tools core` comme commande invalide. Retour arrière : retirer l'option, après l'avoir annoncée.

## Diagrammes

### Vues du changement

| Vue | Statut |
|---|---|
| Composants | Dessinée |
| Séquence nominale et refus | Dessinée |
| Activité ou décision | Dessinée : traitement du choix |
| Domaine | Dessinée |
| États | Non applicable : choix fixe pour la session |
| Persistance | Non applicable : aucune écriture |
| Packages | Non applicable : aucune dépendance nouvelle entre modules ; les classes de familles restent dans `com.minos.mcp` |
| Cas d'utilisation | Dessinée |
| Déploiement | Dessinée : une étiquette d'image décide du refus |
| Contexte externe | Non applicable : les clients MCP sont inchangés |

### Quelle partie analyse le choix, et laquelle l'applique ?

Type : composants (flowchart) · Portée : cible, nouveautés marquées « nouveau » · Exigences : choix, refus.

```mermaid
flowchart LR
  subgraph cli["minos-cli"]
    launcher["MinosLauncher"]
    line["McpCommandLine (nouveau)"]
    route["McpLaunchRoute"]
  end
  subgraph app["minos-app"]
    router["McpBackendRouter"]
    docker["DockerMcpTransport"]
  end
  subgraph mcp["minos-mcp"]
    server["MinosMcpServer"]
    profile["McpToolProfile (nouveau)"]
    tools["MinosMcpTools"]
    fam["Familles d'outils (nouveau, AUD-ARC-21)"]
  end
  launcher --> line --> route
  router -. "implémente, par ServiceLoader" .-> route
  router --> server
  router --> docker
  docker -. "docker exec" .-> server
  server --> profile
  server --> tools --> fam
```

### Que se passe-t-il entre la commande et la liste publiée ?

Type : séquence UML · Portée : `minos mcp --tools core` · Exigences : choix, refus, conteneur ancien.

```mermaid
sequenceDiagram
  actor K as Client MCP
  participant L as McpCommandLine
  participant R as McpBackendRouter
  participant D as DockerMcpTransport
  participant S as MinosMcpServer
  K->>L: minos mcp --tools core
  alt valeur inconnue
    L-->>K: code 2, sortie standard vide
  else valeur admise
    L->>R: run(home, CORE)
    alt backend natif
      R->>S: run(application, CORE)
      S-->>K: tools/list, quinze outils
    else backend Docker
      R->>D: run(configuration, CORE)
      D->>D: lire l'identifiant et l'étiquette du conteneur
      alt étiquette absente
        D-->>K: code 1, recréer le conteneur
      else présente
        D->>S: docker exec sur l'identifiant, arguments --tools core
        S-->>K: tools/list, quinze outils
      end
    end
  end
```

### Comment le choix devient-il un catalogue ou un refus ?

Type : activité (flowchart) · Portée : lancement · Exigences : les cinq.

```mermaid
flowchart TD
  a["arguments après mcp"] --> b{"aucun ?"}
  b -- oui --> all["catalogue complet"]
  b -- non --> c{"exactement --tools et une valeur admise ?"}
  c -- non --> x["code 2, home non ouvert"]
  c -- "all" --> all
  c -- "core" --> d{"backend Docker ?"}
  d -- non --> core["catalogue réduit"]
  d -- oui --> e{"conteneur déclare le choix ?"}
  e -- oui --> core
  e -- non --> y["code 1, aucune session"]
```

### Quels types portent le choix ?

Type : classes UML · Portée : cible · Exigences : choix, fermeture sur les noms cités.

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
  }
  class McpToolProfile {
    <<enumeration>>
    ALL
    CORE
    +exposes(String toolName) boolean
  }
  class MinosMcpTools {
    +int TOOL_COUNT
    +specifications() List
  }
  McpLaunchRoute ..> McpToolSelection
  McpToolSelection .. McpToolProfile : parité testée dans minos-app
  McpToolProfile ..> MinosMcpTools : filtre
```

### Que peut choisir la personne qui configure un client ?

Type : cas d'utilisation (flowchart) · Portée : lancement du MCP · Exigences : choix, défaut inchangé.

```mermaid
flowchart LR
  u(("Utilisateur"))
  a(("Assistant IA"))
  subgraph mcp["MINOS MCP"]
    complet(["Exposer le catalogue complet"])
    reduit(["Exposer le catalogue réduit"])
    appel(["Appeler un outil exposé"])
  end
  u -->|"par défaut"| complet
  u -->|"--tools core"| reduit
  a --> appel
```

### Où l'étiquette du conteneur est-elle posée et lue ?

Type : déploiement (flowchart) · Portée : backend Docker · Exigence : conteneur ancien refusé.

```mermaid
flowchart LR
  subgraph poste["Poste"]
    cli["minos mcp"]
    subgraph moteur["Docker"]
      new["Conteneur MINOS<br/>étiquette io.minos.mcp.tools = all,core"]
      old["Conteneur antérieur<br/>sans étiquette"]
    end
  end
  cli -- "docker inspect, puis docker exec" --> new
  cli -- "docker inspect, refus si core" --> old
```

## Décisions

### D1 — Deux valeurs, et une liste fermée

[Proposition] `all` et `core`, au lieu des quatre profils de U6-01 : chaque profil est un contrat à tenir et à tester. `core` couvre le parcours trouver, comprendre, lire, mesurer l'impact. Un test relève les noms cités, pour que la liste reste fermée. `minos_search_documents`, ajouté par `chercher-dans-la-documentation-et-la-configuration`, reste hors de `core`.

La taille de `core` s'écrit en lettres dans les documents durables : le gate de `aligner-la-reference-publique-sur-le-catalogue` refuse tout nombre d'outils en chiffres différent de celui du catalogue.

### D2 — Le défaut ne change pas

[Exigence] ARCH-0016. Un client configuré avec `mcp` garde le catalogue complet, quel que soit son nombre d'outils.

### D3 — Filtrer à la composition du serveur

[Proposition] Les outils sont construits, puis filtrés avant `McpServer`. Le SDK refuse alors lui-même un outil absent ; aucun second contrôle à l'appel. À prouver par le test « Outil non exposé ».

### D4 — Analyser avant d'ouvrir

[Proposition] `McpCommandLine` suit `ExplorerCommandLine` et réutilise `CliOptions` ; `main` du serveur, utilisé seul dans le conteneur, refuse de même.

### D5 — Une étiquette d'image, pas une version

[Proposition] L'étiquette `io.minos.mcp.tools` est ajoutée aux images `docker/Dockerfile.mcp` et `docker/Dockerfile.mcp.release`, et lue par `docker inspect`, déjà appelé avant chaque session. Pour `core`, le même appel rend l'identifiant du conteneur, et `docker exec` vise cet identifiant : le conteneur vérifié est celui qui sert, même si son nom change de titulaire. La réponse doit être une seule ligne, 64 chiffres hexadécimaux puis l'étiquette ; toute autre forme est refusée. Pour `all`, les commandes ne changent pas. Écarté : comparer des numéros de version, faux pour une image de développement ; laisser faire et documenter, qui publierait le catalogue complet à qui a demandé l'inverse.

### D6 — L'installeur ne propose pas `core`

[Proposition] Tant que la mesure manque. Le sort d'une entrée modifiée à la main dépend du client. JSON : conservée, ni mise à jour ni retirée. Codex Desktop : réécrite à l'installation, donc choix perdu, et conservée à la désinstallation. Clients en ligne de commande : conservée à l'installation, supprimée à la désinstallation. La page `docs/user/mcp.md` le dit, avec ce qu'il faut refaire pour Codex Desktop.

### D7 — Découper par famille

[Proposition] `MinosMcpTools` garde `TOOL_COUNT`, l'ordre, la fabrique d'outils, les refus et les bornes ; les déclarations et leurs lecteurs d'arguments vont dans une classe par famille : `McpProjectTools`, `McpSymbolTools`, `McpGitTools`, `McpAnalysisTools`, `McpRetrievalTools`, `McpTeamAndRuntimeTools`. Chaque famille est une suite d'outils voisins dans l'ordre publié : les mettre bout à bout redonne cet ordre à l'octet. Les lecteurs communs sont dans `McpToolArguments`. Gates qui lisaient le fichier : `scripts/docs/product-facts.py:57`, `scripts/quality/check-hosted-control-plane-consistency.py:18`, `scripts/quality/check-runtime-dynamic-consistency.py:16`, `scripts/remediation/check-p0-p2.py:195`, `scripts/remediation/check-post-mne.py:101` ; scopes JaCoCo `m19-m20-mcp-catalogue` et `mcp-mapping` de `scripts/quality/check-jacoco.py`. La liste des fichiers est écrite une fois, dans `scripts/quality/mcp_catalogue.py`, et elle est fermée : un fichier du paquet qui déclare un outil sans y figurer fait échouer les gates. Chaque interdiction est vérifiée fichier par fichier. `check-post-mne.py` garde sa lecture de `MinosMcpTools` seul : ses trois exigences portent sur le budget de sortie, resté dans cette classe ; les chercher dans tout le catalogue les affaiblirait. DATA-0034 cite l'une d'elles par le nom de la classe : sa puce nomme l'ensemble des fichiers du catalogue.

## Qualification des capacités

Choix en natif : qualifié par tests. En Docker : partielle, prouvée par un transport simulé et un contrat d'image ; l'essai sur une image reconstruite vient après la fusion. Bénéfice pour un assistant : non qualifié, mesure U6-03 `NOT_RUN`.

## Risques et retour arrière

| Risque | Parade |
|---|---|
| Un gate d'interdiction ne voit plus une famille déplacée | Mutation par gate (1.3) |
| `core` pris pour une protection | Phrase explicite dans la page utilisateur |
| Sonar juge les classes déplacées comme neuves | Tests existants du module, seuil vérifié après le push |

## Vérification

Tests ciblés des modules `minos-mcp`, `minos-cli` et `minos-app`, golden inchangé, gates. La suite entière et la série complète des gates sont lancées sur le résultat intégré de la campagne.

## Documentation durable à mettre à jour

`docs/architecture/diagrams/capacites/surfaces-publiques.md` (six vues), `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/docker-runtime.md`, `docs/developer/public-surfaces.md`, `docs/architecture/diagrams/seq-mcp-startup.md`, `docs/user/release-notes/unreleased.md`, `ROADMAP.md`, et la puce de DATA-0034.

Bilan : tous faits, avec `docs/architecture/arc42/06-vue-execution.md`, qui répète la séquence de démarrage. Restes : `STATUS.md` et la ligne AUD-ARC-21 du suivi d'audit, que le pilote met à jour à la clôture de la campagne, et le rattachement des exigences dans le dossier, à l'archivage.

## Traçabilité

| Exigence | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| Le lancement du MCP choisit les outils exposés | Catalogue réduit | D1, D3, séquence | 2.1, 2.2 | `McpToolChoiceCharacterizationTest#theReducedCatalogueIsUnchangedAndKeepsTheEntriesOfTheCompleteOne`, golden `mcp-core-tools` |
| ci-dessus | Outil non exposé | D3 | 2.3 | `MinosMcpServerToolChoiceTest#aToolThatIsNotExposedIsRefusedWithoutCallingTheBackend`, `McpToolChoiceCharacterizationTest#aToolOutsideTheReducedCatalogueIsUnknownToTheSession` |
| ci-dessus | Backend Docker | D5, séquence | 3.1, 3.2 | `McpBackendRouterTest#theReducedCatalogueIsHandedToAContainerThatDeclaresIt` (transport simulé), `McpToolSelectionParityTest` ; essai réel après la fusion |
| Sans choix, le catalogue MCP complet est inchangé | Lancement sans option | D2 | 1.2, 2.2 | `McpToolChoiceCharacterizationTest#withoutTheOptionTheCompleteCatalogueIsUnchanged`, golden `mcp-tools-list` |
| Un choix d'outils MCP inconnu est refusé avant toute ouverture | Valeur inconnue | D4, activité | 2.1, 2.2 | `McpCommandLineTest#aRefusedCommandLeavesTheStandardOutputEmptyAndCreatesNoHome`, `McpCommandLineTest#aUsageErrorNamesTheAcceptedValuesAndNeverResolvesTheRoute` |
| ci-dessus | Serveur lancé directement | D4 | 2.1, 2.2 | `MinosMcpServerToolChoiceTest#theServerStartedWithAnInvalidChoiceExitsWithTheUsageCodeAndAnEmptyOutput` |
| Un catalogue MCP réduit contient tout outil que ses textes nomment | Descriptions et schémas | D1, domaine | 2.1, 2.2 | `McpToolProfileTest#theDescriptionsTheSchemasAndTheInstructionsOnlyNameExposedTools` |
| ci-dessus | Symbole introuvable | D1 | 2.1, 2.2 | `McpToolProfileTest#theMessagesOnlyNameExposedTools`, `MinosMcpQualifiedNameTest#anUnknownNameIsRefusedWithoutItsValue` |
| Un conteneur qui ignore le choix d'outils MCP est refusé | Conteneur ancien avec core | D5, déploiement | 3.1 à 3.3 | `McpBackendRouterTest#aContainerThatDoesNotDeclareTheReducedCatalogueIsRefusedAndNoSessionOpens`, `DockerMcpToolChoiceLabelContractTest` ; essai réel après la fusion |
| ci-dessus | Conteneur ancien sans option | D5 | 3.1, 3.2 | `McpBackendRouterTest#theCompleteCatalogueAsksNothingMoreOfAContainer` ; essai réel après la fusion |

## Questions ouvertes

- [Question] Recommander `core` ? Après la mesure U6-03, par le propriétaire.
