**Profil :** complet — un outil MCP est ajouté, avec une règle de divulgation.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Surfaces et contrats » (`minos-mcp`), « Intelligence de code »
(`minos-application`, package `context`). La lecture reste celle de `LocalSourceReader` ; ce changement ajoute une
plage demandée et un contrôle d'appartenance au snapshot.

## État vérifié au HEAD

[Existant vérifié] au commit `6fb832e40`, avant toute modification de code : catalogue de 32 outils.

| Fait | Preuve |
|---|---|
| `getSource` résout le projet puis lit le fichier entier, sans consulter le snapshot | `minos-application/src/main/java/com/minos/application/ProjectQueryService.java:92-95` |
| `readFull` accepte tout fichier régulier sous la racine | `minos-application/src/main/java/com/minos/context/LocalSourceReader.java:146-166`, `:231-257` |
| Un `fileId` absolu ou qui sort de la racine lève `IllegalArgumentException` | même fichier, `:245-252` |
| La lecture passe par l'ouverture confinée et un plafond de 16 Mio | même fichier, `:29`, `:175-195` |
| Un extrait se coupe au budget de tokens et dit s'il est tronqué | même fichier, `SourceFile.excerpt`, `:81-133` |
| Le snapshot rend les symboles d'un fichier | `minos-engine/src/main/java/com/minos/store/CodeKnowledgeReader.java:35` |
| Le MCP ne classe en erreur d'argument que `UsageException` | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:219-222`, exigence « Le MCP ne rend comme erreur d'argument que l'erreur d'usage explicite » |
| Le contexte de source des outils existants est borné à 50 lignes autour du nom | `minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:46`, `:56` |
| L'ouverture confinée refuse tout lien, même vers un fichier de la racine, et un répertoire lié | `minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java:240-263`, `:306-319` ; `LocalSourceReaderConfinementTest` |
| Les `fileId` d'une ingestion SCIP sont des chemins relatifs normalisés, ou `file:<empreinte>` | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipIngestionRequest.java:73-92`, `ScipIngestionAdapter.java:387-393` |
| Le golden montre un extrait de cinq lignes pour une classe | `minos-app/src/test/resources/characterization/mcp-all-tools.golden:17` (`GreetingService`, lignes 1 à 5) |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une opération de lecture existe sans règle de périmètre | `ProjectQueryService.getSource` | exigences `surfaces-publiques` de non-divulgation (racine absolue, e-mails) | La nouvelle voie MCP porte sa règle ; la CLI reste inchangée, voir « Hors périmètre » de la proposition |

## Exigences couvertes

- surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif : D1, D3, « Contrats d'interface ».
- surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif : D2, D4.
- surfaces-publiques › Une source rendue par le MCP déclare qu'elle vient du disque : D5.

## Objectifs et non-objectifs

Objectif : lire la suite d'un emplacement rendu par un autre outil. Non-objectif : un explorateur de fichiers du dépôt.

## Responsabilités et frontières des composants

- `ProjectQueryService` (`minos-application`) gagne une lecture de plage : résout le projet, charge le lecteur du
  snapshot actif, vérifie l'appartenance, puis délègue à `LocalSourceReader` (`readIndexedSource`).
- `LocalSourceReader` ne change pas de rôle : confinement et budget. La plage demandée réutilise `SourceFile.excerpt`
  avec un contexte nul (`SourceFile.range`).
- `MinosMcpBackend` et `MinosMcpTools` portent l'outil et son schéma.

Direction : surface → application → moteur. Aucune dépendance ajoutée (ARCH-0068).

## Modèle de domaine et invariants

`IndexedSource` associe un `SourceExcerpt` inchangé et l'identifiant du snapshot qui a servi au contrôle ; sa limitation
est fixe, donc aucune réponse ne peut l'omettre.

## Traitements et interactions

Voir la vue d'activité (ordre des contrôles) et la vue de séquence.

## États et transitions

Non applicable.

## Contrats d'interface

Outil MCP `minos_source`, lecture seule.

| Argument | Type | Contrainte |
|---|---|---|
| `project` | chaîne, requis | référence de projet, comme les autres outils |
| `fileId` | chaîne, requis | au plus 2048 octets UTF-8 (`McpArgumentBounds.QUALIFIED_NAME_MAX_UTF8_BYTES`), chemin relatif tel que rendu par les autres outils |
| `startLine` | entier, facultatif | au moins 1 |
| `endLine` | entier, facultatif | au moins `startLine` |
| `maxTokens` | entier, facultatif | 256 à 32768, défaut 4000 (`MinosApplicationMcpBackend.DEFAULT_MAX_TOKENS`) |

Réponse : `{"source":{…},"snapshotId":…,"limitations":[…]}`, où `source` a la forme de `CodeSearchRenderer.renderSource`
(`fileId`, `startLine`, `endLine`, `fullFile`, `truncated`, `estimatedTokens`, `totalFileLines`, `totalFileTokens`,
`content`). Erreurs d'argument : texte fixe `error: no readable source of the active snapshot has this fileId`, plage
invalide, budget hors bornes. `fullFile` vaut vrai quand toutes les lignes sont rendues ; `endLine` au-delà du fichier est
ramenée à la dernière ligne ; les lignes sont séparées par `\n`, sans fin de ligne finale. Compatibilité : additive. Idempotent ; sans effet.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Le snapshot actif est lu une fois par appel ; si une indexation le remplace pendant l'appel, la réponse porte
l'identifiant du snapshot qui a servi au contrôle.

## Sécurité et isolation

- Le contrôle d'appartenance précède toute ouverture : un fichier non indexé n'est jamais ouvert, et la réponse est la
  même qu'il existe ou non (pas d'oracle d'existence).
- Le `fileId` est comparé tel quel à ceux du snapshot : `./`, `..`, antislash, autre casse, `::$DATA`, chemin absolu ou
  relatif à un lecteur (`C:.env`) ne sont pas des fichiers connus, sans liste de formes à tenir.
- Le `fileId` reçu n'est jamais recopié dans une erreur : il peut avoir la forme d'un chemin.
- Le contenu d'un dépôt analysé est une donnée hostile : rendu comme chaîne JSON échappée, jamais interprété.
- La lecture garde `ConfinedFileOpener` : un lien posé après l'indexation n'est pas suivi, ni hors de la racine
  ni vers un autre fichier de la racine. Un lien physique ne se distingue pas d'une copie : il rend le contenu que le
  fichier indexé porte sur le disque. Sous Windows, la garantie est celle du repli décrit par le risque R-20.
- Limite assumée : un fichier indexé qui contient un secret en clair (une constante dans une source) est rendu, comme il
  l'est déjà par `includeSource` de `minos_search_code`.

## Erreurs et reprise

Refus d'appartenance, plage et budget : `UsageException`, donc erreur d'argument. Fichier indexé devenu illisible,
disparu ou plus grand que 16 Mio : même texte fixe que le refus d'appartenance. Un échec du chargement du snapshot
garde la voie des autres outils (refus de mémoire nommé, sinon erreur opaque avec référence).

## Observabilité

Non applicable : aucun journal nouveau.

## Performance et mesure

Une lecture de la vue du snapshot, une recherche de symbole bornée à un résultat, une lecture de fichier bornée à
16 Mio. Aucun objectif chiffré.

## Compatibilité, migration et retour arrière

Additif. Retour arrière : retirer l'outil.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Par quelles parties passe une lecture de source ? | Surfaces et contrats, Intelligence de code, Persistance et secrets | surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Qu'est-ce qui est lu, et dans quel ordre ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | Dans quel ordre les refus tombent-ils, et lequel précède l'ouverture du fichier ? | Intelligence de code | surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif | même dossier |
| Domaine | classDiagram (UML) | Non applicable : un couple immuable, `IndexedSource`, sans cycle de vie | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance ajoutée | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas, montré par la séquence | | | |
| Déploiement | flowchart (déploiement) | Non applicable : même processus ; en Docker, le projet est monté en lecture seule | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Par quelles parties passe une lecture de source ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    tools["minos-mcp : MinosMcpTools, minos_source (cible)"]
    cli["minos-cli : GetSourceCommand"]
  end
  subgraph intelligence["Intelligence de code : minos-application"]
    query["ProjectQueryService"]
    range["lecture de plage avec appartenance (cible)"]
    reader["context : LocalSourceReader"]
  end
  subgraph persistance["Persistance et secrets : minos-engine"]
    view["CodeKnowledgeReader : findFileSymbols"]
    opener["ConfinedFileOpener"]
  end
  cli --> query
  query --> reader
  tools -.->|"cible"| range
  range -.-> view
  range -.-> reader
  reader --> opener
```

La voie de la CLI (trait plein) lit sans consulter le snapshot ; la voie du MCP (pointillé) passe d'abord par lui.

### Qu'est-ce qui est lu, et dans quel ordre ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant Q as ProjectQueryService
  participant V as CodeKnowledgeReader
  participant R as LocalSourceReader
  A->>T: minos_source(project, fileId, plage, maxTokens)
  T->>Q: lecture de plage
  Q->>V: findFileSymbols(fileId, 1)
  alt aucun symbole dans ce fichier
    V-->>Q: liste vide
    Q-->>T: UsageException, texte fixe
    T-->>A: erreur d'argument, sans fileId
  else fichier connu du snapshot
    V-->>Q: un symbole
    Q->>R: read(fileId) puis extrait de la plage
    alt fichier disparu ou non confiné
      R-->>Q: vide ou refus
      Q-->>T: UsageException, même texte fixe
      T-->>A: erreur d'argument
    else lu
      R-->>Q: SourceExcerpt
      Q-->>T: extrait, snapshotId, limitation de provenance
      T-->>A: résultat d'outil
    end
  end
```

Le fichier n'est ouvert qu'après la réponse du snapshot.

### Dans quel ordre les refus tombent-ils ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif

```mermaid
flowchart TD
  debut(["Appel de minos_source"]) --> bornes{"maxTokens et plage dans leurs bornes ?"}
  bornes -->|"non"| usage["Erreur d'argument : borne nommée"]
  bornes -->|"oui"| snapshot{"Snapshot actif présent ?"}
  snapshot -->|"non"| fixe["Erreur d'argument : texte fixe"]
  snapshot -->|"oui"| connu{"fileId porte un symbole ?"}
  connu -->|"non"| fixe
  connu -->|"oui"| ouvre["Ouverture confinée du fichier"]
  ouvre --> lu{"Lu sous la racine ?"}
  lu -->|"non"| fixe
  lu -->|"oui"| rend(["Extrait, snapshotId, limitation"])
```

Trois causes différentes rendent le même texte : c'est voulu, pour que la réponse ne dise pas si un fichier existe.

## Décisions

### D1 — Nom `minos_source`

[Proposition] Court, sans verbe, comme `minos_impact`. Écarté : `minos_get_source`, calqué sur la CLI.

### D2 — Périmètre : fichier porteur d'au moins un symbole du snapshot actif

[Proposition] C'est la seule liste de fichiers que le snapshot connaît sans format nouveau. Écartés : toute la racine
(divulgue les fichiers non indexés) ; une liste d'extensions (liste de formes, que la forme voisine contourne).
Conséquence déclarée : un fichier source sans symbole (fichier vide, script sans déclaration) n'est pas lisible.

### D3 — Plage par lignes, pas par symbole

[Proposition] Le snapshot ne connaît pas l'étendue d'un corps (voir la question ouverte de la proposition). L'agent
demande une plage à partir de l'emplacement qu'il a reçu.

### D4 — Un seul texte de refus

[Décision de conception] Fichier non indexé, absent, hors racine ou devenu illisible : même message, sans valeur reçue.

### D5 — La provenance est toujours déclarée

[Proposition] Comparer le fichier à l'empreinte de l'indexation coûterait un hachage par appel et n'existe pas pour
tous les snapshots. La limitation est donc rendue à chaque réponse, sur le modèle de
`PROGRAM_GRAPH_REFLECTS_DISK_AS_OF_AT_MOST_5_SECONDS_AGO_NOT_INDEXED_STATE` (`docs/user/mcp.md`).

### D6 — Comparer le `fileId` tel quel

[Décision de conception] L'appartenance se décide par égalité avec un `fileId` du snapshot, sans normaliser la valeur
reçue. Écarté : normaliser puis comparer, qui demanderait les règles de chemin des deux plateformes et ouvrirait une
forme oubliée.

## Qualification des capacités

Qualifiée sous Linux et Windows pour un fichier indexé, liens symboliques compris. Mesuré le 26 décembre 2026 :

| Hôte | Tests | Résultat |
|---|---|---|
| Ubuntu sous WSL 2, OpenJDK 21, copie de l'arbre sur ext4 | `ProjectQueryServiceIndexedSourceTest`, dont les trois scénarios de lien | 15 exécutés, 0 échec, 0 sauté |
| Windows 10, Java 21, compte qui peut créer un lien | les mêmes | 15 exécutés, 0 échec, 0 sauté |

Un compte Windows sans le droit de créer un lien compte les trois scénarios de lien comme sautés, pas comme réussis
(`TestSymbolicLinks.createOrSkip`) ; ailleurs, un lien impossible à créer fait échouer le test.

## Risques et compromis

- [Risque] Un agent lit de gros fichiers par tranches et consomme son contexte → budget par appel et `truncated`.
- [Risque] Une source indexée contient un secret → limite assumée, écrite dans `docs/user/mcp.md`.

## Vérification

`./mvnw -B -ntp -pl minos-mcp,minos-application,minos-app -am test`, `python scripts/quality/check-private-io.py`,
`python .claude/scripts/run_gates.py`. Les scénarios du lien se rejouent sous Linux par WSL, sur une copie de l'arbre.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (catalogue, périmètre de lecture, limite assumée), `docs/user/cli.md` et `docs/user/README.md` (nombre
de tools), `docs/developer/public-surfaces.md`,
`docs/developer/generated/product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/surfaces-publiques.md`,
`docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif | Plage demandée ; Sans plage | D1, D3, séquence | 1.1, 1.2 | `ProjectQueryServiceIndexedSourceTest#theRequestedLinesAreReturnedExactly`, `ProjectQueryServiceIndexedSourceTest#aRangeThatCoversTheFileReturnsEveryLine`, `MinosMcpSourceTest#aRequestedRangeIsRenderedWithItsSnapshotAndItsProvenance`, `MinosMcpSourceTest#withoutARangeTheWholeFileIsReturned` |
| idem | Budget dépassé ; Budget hors bornes ; Plage invalide | « Contrats d'interface », activité | 1.1, 1.2 | `ProjectQueryServiceIndexedSourceTest#contentBeyondTheBudgetIsCutAndTheLastReturnedLineIsStated`, `ProjectQueryServiceIndexedSourceTest#aRangeThatEndsBeforeItStartsIsRefusedWithoutReading`, `ProjectQueryServiceIndexedSourceTest#aRangeThatStartsAfterTheLastLineIsRefused`, `MinosMcpSourceTest#theDefaultBudgetAndTheAcceptedBoundsApply`, `MinosMcpSourceTest#aBudgetOutsideItsBoundsIsAnArgumentError`, `MinosMcpSourceTest#anInvalidRangeIsAnArgumentErrorThatNamesTheBound` |
| surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif | Fichier présent mais non indexé ; Fichier absent ; Chemin qui sort de la racine ; Autre écriture d'un fichier | D2, D4, D6, activité | 2.1, 2.2 | `ProjectQueryServiceIndexedSourceTest#aFileWithoutAnIndexedSymbolIsRefusedLikeAnAbsentOneAndNeverOpened`, `ProjectQueryServiceIndexedSourceTest#anotherSpellingOfAFileIsRefusedAndNeverOpened`, `ProjectQueryServiceIndexedSourceTest#anIndexedFileThatCannotBeReadGetsTheSameRefusal`, `ProjectQueryServiceIndexedSourceTest#aProjectWithoutAnActiveSnapshotGetsTheSameRefusal`, `MinosMcpSourceTest#everyFileThatIsNotServedGetsTheSameAnswer` |
| idem | Fichier indexé accepté | D2 | 2.1, 2.2 | `ProjectQueryServiceIndexedSourceTest#anIndexedFileIsReadOnce` |
| idem | Lien symbolique à la place d'un fichier indexé ; Lien symbolique vers un autre fichier du projet | « Sécurité et isolation » | 2.3, 2.4 | `ProjectQueryServiceIndexedSourceTest#anIndexedFileReplacedByALinkToAnOutsideFileIsRefused`, `ProjectQueryServiceIndexedSourceTest#anIndexedFileReplacedByALinkToAnUnindexedFileOfTheProjectIsRefused`, `ProjectQueryServiceIndexedSourceTest#anIndexedFileReachedThroughALinkedDirectoryOfTheProjectIsRefused` (Linux et Windows) |
| surfaces-publiques › Une source rendue par le MCP déclare qu'elle vient du disque | Fichier inchangé ; Fichier modifié | D5 | 1.1, 1.2 | `ProjectQueryServiceIndexedSourceTest#theAnswerDeclaresTheDiskAndTheSnapshotEvenWhenTheFileChanged` |

Les tests vivent dans `minos-application` (`ProjectQueryServiceIndexedSourceTest`) et `minos-mcp` (`MinosMcpSourceTest`).
`minos-app` prouve l'outil sur une session STDIO réelle (`MinosMcpServerIntegrationTest`) et par
`mcp-all-tools.golden`.

## Questions ouvertes

Aucune qui change ce changement. L'étendue des corps de déclaration est posée dans la proposition.
