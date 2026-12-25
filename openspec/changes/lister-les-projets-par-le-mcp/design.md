**Profil :** complet — un outil MCP est ajouté et un message d'erreur du MCP change.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées, selon la carte de `openspec/config.yaml` : « Surfaces et contrats »
(`minos-mcp`, rendu JSON de `minos-application`) et « Persistance et secrets » en lecture seule (registre des projets).
Aucune dépendance entre modules n'est ajoutée : `minos-mcp` dépend déjà de `minos-application` (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `d1eae9cc1`, tête de la branche `docs/versionner-la-verification-du-25-12` (code identique à `origin/main` `641f638a2` : aucun fichier de `minos-*`, `openspec/specs`, `scripts` ni `.claude` ne diffère). Aucun build ni
test n'a été lancé pour ce relevé : lecture du code seulement.

| Fait | Preuve |
|---|---|
| Le catalogue déclare 31 outils et aucun ne liste les projets | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:53`, `:105-170` |
| Le port du MCP n'a pas d'opération de liste | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:6-32` |
| Une référence inconnue est rendue par le message commun aux trois surfaces | `MinosMcpTools.java:205-208`, `minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java:49-56` |
| Ce message renvoie à `minos project list` quand la référence n'est pas recopiée | `ProjectResolver.java:21-24` |
| L'inventaire tolérant existe, mais assemble chaque vue par la découverte du dépôt | `minos-application/src/main/java/com/minos/application/ProjectInspectionService.java:89-107` (`view`, `:194`) |
| La vue d'état d'un projet ne parcourt pas son dépôt | même fichier, `statusView`, `:140-143` |
| Le MCP ne rend de la racine que son dernier segment | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java:89-111` |
| Un argument hors schéma est déjà refusé pour tout outil | `MinosMcpTools.java:173-182` (`tool`, `schemaProperties`), exigence « Un argument MCP absent du schéma publié est refusé » |
| Le golden du MCP fige `error: unknown project: a2-missing-project` | `minos-app/src/test/resources/characterization/mcp.golden:36` |
| `MinosMcpToolsTest` affirme le nombre 31 en dur | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java:27` |

Observation du 25 décembre 2026, hors dépôt : sur le poste du mainteneur (MINOS 1.3.0, backend MCP Docker),
`minos_index_status` et `minos_project_structure` appelés avec `minos-code-intelligence`, puis avec le chemin du dépôt,
ont rendu `unknown project`.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'action corrective annoncée n'est pas exécutable par un client MCP | spec `surfaces-publiques`, « … l'action corrective (nom enregistré ou identifiant, liste des projets) » | `ProjectResolver.java:21-24` : `see \`minos project list\`` | Ce changement : le MCP nomme `minos_projects` (D3) |
| Le scénario « Nom inconnu non sensible conservé » exige un message identique sur les trois surfaces | spec `surfaces-publiques` | cible : le MCP ajoute une phrase | Scénario réécrit dans le delta, titre conservé |

## Exigences couvertes

- surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu : D1, D2, « Contrats d'interface ».
- surfaces-publiques › La liste des projets du MCP isole une entrée de registre illisible : D2.
- surfaces-publiques › La liste des projets du MCP est bornée : D4.
- surfaces-publiques › Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite : D3.

## Objectifs et non-objectifs

Objectif : qu'un agent obtienne un nom ou un identifiant de projet en un appel, sans rien apprendre du poste. Non-objectif :
un outil de découverte de dépôt, ni un filtre ou une pagination (voir D4).

## Responsabilités et frontières des composants

- `ProjectInspectionService` (`minos-application`) gagne un inventaire d'état : le parcours tolérant de `inventory()`
  avec `statusView` à la place de `view`. Même domaine de panne par entrée, aucune découverte.
- `ProjectJson` (`minos-application`) porte la ligne rendue (`listed`) : la projection JSON d'un projet n'a qu'un lieu,
  gardé par `DuplicationGuardTest`.
- `MinosMcpBackend` gagne `projects()` ; `MinosApplicationMcpBackend` le rend en JSON déterministe et applique
  `rootDirectoryName` à chaque racine.
- `MinosMcpTools` déclare l'outil avec `emptySchema()` et ajoute la phrase d'aide à l'erreur de résolution.

Direction des dépendances inchangée : surface → application → moteur (ARCH-0068).

## Modèle de domaine et invariants

Non applicable : aucun type de domaine nouveau ; la ligne rendue reprend `ProjectInspectionService.ProjectView`.

## Traitements et interactions

Voir la vue de séquence. Points de décision : entrée illisible (ligne `UNREADABLE`), registre impossible à lister
(erreur d'outil nommée, `McpClientFailure.RegistryUnreadable`), plus de 1000 entrées (troncature déclarée).

## États et transitions

Non applicable : l'outil lit un état, il n'en crée pas.

## Contrats d'interface

Outil MCP `minos_projects`, lecture seule, schéma `emptySchema()` (`additionalProperties:false`, aucun argument).

Réponse (exemple, deux projets, registre sain) :

```json
{"count":2,"projects":[
 {"id":"<uuid>","name":"demo","rootPath":"demo","rootAvailable":true,"indexState":"READY","activeSnapshotId":"<id>"},
 {"id":"<uuid>","name":"vide","rootPath":"vide","rootAvailable":true,"indexState":"NEVER_INDEXED","activeSnapshotId":null}
],"truncated":false}
```

`indexState` reprend les valeurs de `minos_index_status`, plus `UNREADABLE`. Avec des entrées illisibles : clés
`degradedCount` et `degraded` (`[{"entry":…,"reason":…}]`), au format de `ProjectJson.degraded`, déjà sans chemin. Au-delà
de la borne : `truncated:true` et `total`. Erreurs : registre impossible à lister
(`error: the MINOS project registry is unreadable (ref <référence>)`, cause tracée sur stderr sous la même référence ;
le registre lève alors une `IOException` simple, que la voie commune rendrait opaque), argument inconnu (message existant).
`degraded` a la même borne de 1000 que `projects` ; `degradedCount` et `total` comptent tout le registre. Compatibilité : additive. Idempotent.

Message d'erreur de résolution sur le MCP : le message public actuel, suivi de
`; call the minos_projects tool to list the registered projects`. Quand le texte fixe remplace la référence, la mention
`see \`minos project list\`` y est remplacée par celle de l'outil.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

La lecture du registre prend le verrou partagé existant et n'écrit rien (exigence « Une lecture du registre des projets
n'écrit rien », capacité `stockage-prive-et-secrets`). Une indexation en cours n'est pas attendue : l'état rendu est le
dernier publié, comme pour `minos_index_status`.

## Sécurité et isolation

- Aucun chemin absolu : la racine passe par `rootDirectoryName` ; les raisons de dégradation viennent de
  `DegradedEntry`, déjà sans chemin.
- Le nom d'un projet est une valeur fournie à l'inscription : rendu en JSON échappé par `DeterministicJson`.
- Aucun dépôt n'est ouvert : pas de lecture d'un contenu hostile.
- Le garde `McpAuthorEmailGuardTest` appelle chaque outil du catalogue : il couvrira le nouvel outil sans modification.

## Erreurs et reprise

Voir « Contrats d'interface ». Un échec interne suit la voie opaque existante (`error: MINOS tool execution failed (ref …)`).

## Observabilité

Non applicable : aucun journal nouveau ; un échec interne est tracé par `InternalFailureReporter`, comme tout outil.

## Performance et mesure

Coût : une lecture du registre et, par projet, une lecture d'état d'index, sans parcours de dépôt. Aucun objectif
chiffré. [Question] non bloquante : mesurer l'appel sur un registre de 1000 projets (D4) avec les deux backends.

## Compatibilité, migration et retour arrière

Additif. Un client qui compare le nombre d'outils à 31 doit accepter 32 ; un client qui compare le message d'erreur de
projet inconnu à l'égalité doit le comparer au préfixe. Retour arrière : retirer l'outil et la phrase.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui fournit la liste, et par où passe-t-elle ? | Surfaces et contrats, Persistance et secrets | surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Que rend l'outil selon l'état du registre ? | Surfaces et contrats | les trois exigences ajoutées | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : la seule décision (entrée lisible ou non) est dans la séquence | | | |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ou de package ajoutée | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Que peut faire un agent qui ne connaît aucun projet ? | Surfaces et contrats | surfaces-publiques › Une référence de projet inconnue… | même dossier |
| Déploiement | flowchart (déploiement) | Non applicable : même processus MCP, natif ou Docker | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Qui fournit la liste, et par où passe-t-elle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    tools["minos-mcp : MinosMcpTools"]
    backend["minos-mcp : MinosApplicationMcpBackend"]
    json["minos-application : ProjectJson, DeterministicJson"]
  end
  subgraph application["minos-application"]
    inspection["ProjectInspectionService"]
    statusInventory["inventaire d'état sans découverte (cible)"]
  end
  subgraph persistance["Persistance et secrets"]
    registry["minos-engine : ProjectRegistry"]
  end
  tools --> backend
  backend --> inspection
  backend --> json
  inspection -.->|"cible"| statusInventory
  statusInventory -.->|"lecture, verrou partagé"| registry
  inspection --> registry
```

L'inventaire d'état est une méthode de `ProjectInspectionService`, pas un service nouveau : il réutilise la lecture
tolérante du registre et `statusView`. Rien ne descend vers le dépôt du projet.

### Que rend l'outil selon l'état du registre ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu ; › La liste des projets du MCP isole une entrée de registre illisible ; › La liste des projets du MCP est bornée

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant B as MinosApplicationMcpBackend
  participant I as ProjectInspectionService
  participant R as ProjectRegistry
  A->>T: tools/call minos_projects
  alt argument présent
    T-->>A: error: unknown MCP argument
  else aucun argument
    T->>B: projects()
    B->>I: inventaire d'état
    I->>R: inventory()
    alt registre impossible à lister
      R-->>I: IOException
      I-->>B: IOException
      B-->>T: RegistryUnreadable
      T-->>A: erreur d'outil, sans chemin
    else registre listé
      R-->>I: projets lisibles et entrées illisibles
      I-->>B: vues d'état, entrées dégradées
      B-->>T: JSON borné à 1000, racines réduites à leur nom
      T-->>A: résultat d'outil
    end
  end
```

Une entrée illisible ne fait pas échouer l'appel : elle devient une ligne `UNREADABLE` et une entrée de `degraded`.

### Que peut faire un agent qui ne connaît aucun projet ?

Type : flowchart (cas d'utilisation, adaptation UML) · Portée : existant et cible · Exigences : surfaces-publiques › Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite

```mermaid
flowchart LR
  agent["Agent IA"]
  subgraph minos["Serveur MCP MINOS, lecture seule"]
    lister(["Lister les projets (cible)"])
    interroger(["Interroger un projet par son nom ou son identifiant"])
    erreur(["Recevoir une erreur de projet inconnu"])
  end
  agent --> interroger
  agent -.->|"cible"| lister
  interroger -.->|"extend : référence inconnue"| erreur
  erreur -.->|"cible : nomme l'outil"| lister
```

Aujourd'hui, l'erreur est une impasse pour un agent ; la cible la relie à l'outil de liste.

## Décisions

### D1 — Nom `minos_projects`

[Proposition] Nom au pluriel, sur le modèle de `minos_team_workspaces` et `minos_runtime_sessions`. Écarté :
`minos_project_list`, qui mêle le verbe de la CLI au nom de l'outil.

### D2 — Inventaire d'état, sans découverte

[Proposition] La liste rend l'état d'index, pas la structure. `ProjectInspectionService.inventory()` appelle `view`, qui
parcourt chaque dépôt : sur N projets, un appel MCP lirait N arborescences et pourrait échouer sur un répertoire
illisible, ce que l'exigence « Le statut d'index ne dépend pas de la découverte du dépôt » écarte déjà pour un projet.

### D3 — La phrase d'aide est ajoutée par le MCP, pas par le résolveur

[Proposition] `ProjectResolver.publicMessage()` reste commun aux trois surfaces ; `MinosMcpTools` complète le message
pour les codes `PROJECT_NOT_FOUND` et `PROJECT_REFERENCE_AMBIGUOUS`. Écarté : changer le texte du résolveur, qui ferait
citer un outil MCP par la CLI et l'API Java.

### D4 — Borne fixe de 1000, sans argument

[Proposition] 1000 est le maximum déjà publié pour `limit` des recherches de symboles (`McpToolSchemas.java:34`). Un
outil sans argument ne peut pas être mal appelé. Écarté : pagination par curseur, sans besoin constaté.

## Qualification des capacités

Qualifiée pour les deux backends de stockage (la lecture passe par `ProjectRegistry`) et les deux systèmes. Partielle :
la liste ne dit rien des langages ni des modules (D2).

## Risques et compromis

- [Risque] Un nom de projet révèle un nom de client ou de produit au modèle connecté → c'est déjà le cas de
  `minos_project_structure` pour un projet nommé ; documenté dans `docs/user/mcp.md`.
- [Risque] Un test externe compare le message d'erreur à l'égalité → note de version.

## Vérification

- `./mvnw -B -ntp -pl minos-mcp,minos-application,minos-app -am test` : nouveaux tests de `MinosMcpToolsTest`,
  `MinosApplicationMcpBackend` et de `ProjectInspectionService`, goldens `mcp.golden` et `mcp-all-tools.golden`.
- `python scripts/docs/product-facts.py` puis `python scripts/docs/check-current-docs.py`.
- `python .claude/scripts/run_gates.py` avant tout push.
- La preuve en lecture seule (`MinosMcpWriteProtectedHomeTest`) n'est liée à aucun système : exécutée sous Windows sur le
  poste, sous Linux et Windows par la CI.
- Non vérifiable localement : le handshake du binaire Windows empaqueté (gate de release).

## Documentation durable à mettre à jour

`docs/user/mcp.md` (compte, catalogue, erreur de projet), `docs/user/README.md`, `docs/user/cli.md`,
`docs/developer/public-surfaces.md`, `docs/developer/generated/product-facts.md` (généré), dossier
`docs/architecture/diagrams/capacites/surfaces-publiques.md` (vues ci-dessus, libellé « 31 outils »),
`docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu | Deux projets enregistrés | D1, D2, séquence | 1.1, 1.2 | `MinosMcpProjectsTest#twoRegisteredProjectsAreListedInIdentifierOrderWithTheNameOfTheirRootOnly`, golden `mcp-all-tools.golden` |
| idem | Registre vide | séquence | 1.1, 1.2 | `MinosMcpProjectsTest#anEmptyRegistryIsAnEmptyListNotAnError` |
| idem | Racine disparue | « Sécurité et isolation » | 1.1, 1.2 | `MinosMcpProjectsTest#aProjectWhoseRootIsGoneIsListedAsUnavailable` |
| idem | Répertoire de données en lecture seule | « Transactions » | 1.3 | `MinosMcpWriteProtectedHomeTest#theProjectsAreListedOnAWriteProtectedHome`, `#noToolFailsInternallyOnAWriteProtectedHome` |
| idem | Dépôt non parcouru | D2 | 1.1, 1.2 | `MinosMcpProjectsTest#aProjectWhoseDiscoveryWouldFailIsListedWithItsIndexStateAndNoStructure` (échec de découverte simulé), `ProjectInspectionServiceStatusInventoryTest#theStatusInventoryListsTheProjectWithoutTheDiscoveryThatTheInventoryRuns` |
| surfaces-publiques › La liste des projets du MCP isole une entrée de registre illisible | Une entrée abîmée parmi deux | D2, séquence | 2.1, 2.2 | `MinosMcpProjectsTest#aTruncatedEntryIsAnUnreadableRowBesideTheHealthyProject`, `ProjectInspectionServiceStatusInventoryTest#anUnreadableEntryAndAnUnreadableStateAreRowsInIdentifierOrder` |
| idem | Registre sain | « Contrats d'interface » | 2.1, 2.2 | `MinosMcpProjectsTest#twoRegisteredProjectsAreListedInIdentifierOrderWithTheNameOfTheirRootOnly` (réponse comparée en entier) |
| idem | Registre impossible à lister | séquence | 2.1, 2.2 | `MinosMcpProjectsTest#aRegistryThatCannotBeListedIsAnErrorThatNamesItWithoutAPath`, `ProjectInspectionServiceStatusInventoryTest#aRegistryThatCannotBeListedFailsTheStatusInventory` |
| surfaces-publiques › La liste des projets du MCP est bornée | À la borne ; Juste au-delà de la borne | D4 | 2.3 | `MinosMcpProjectsTest#aThousandProjectsAreAllListed`, `#theProjectBeyondAThousandIsCountedAndTheFirstIdentifiersAreKept` |
| idem | Argument refusé | D4 | 2.3 | `MinosMcpProjectsTest#anArgumentIsRefused` |
| surfaces-publiques › Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite | Le MCP nomme son outil de liste ; Nom inconnu non sensible conservé | D3, cas d'utilisation | 3.1, 3.2 | `MinosMcpProjectReferenceErrorTest#everyUnresolvedReferenceNamesTheListingToolAndNeverTheCliCommand`, `#aPlainUnknownNameIsEchoedAndTheListingToolIsNamed`, `ProjectReferenceErrorTest` (CLI), `ProjectReferenceErrorApiTest` (API Java), golden `mcp.golden` |

## Questions ouvertes

- Coût mesuré sur 1000 projets (non bloquant ; voir « Performance et mesure »).
