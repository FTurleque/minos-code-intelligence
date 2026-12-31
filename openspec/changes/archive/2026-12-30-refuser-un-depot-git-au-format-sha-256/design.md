**Profil :** complet — le résultat de quatre commandes, d'une API et d'un outil MCP change pour un dépôt SHA-256.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Git et indexation distante » (`minos-integration-git`, `minos-domain`, `minos-engine`) et « Surfaces et contrats » (`minos-mcp`).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Une seule classe ouvre les dépôts analysés ; ses deux entrées passent par `adopt` | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:62-93`, `:95-114` |
| `adopt` contrôle le propriétaire du répertoire Git puis du répertoire commun, avant les filtres | même fichier, `:107-109` |
| La configuration propre au dépôt est déjà lue seule, sans celle de l'utilisateur | même fichier, `:166-175` |
| `analyze` lit `HEAD`, l'état et l'historique après l'ouverture, sans contrôle du format | `GitIntelligenceService.java:97-101`, `:207` |
| Un commit attendu qui n'a pas 40 caractères est refusé, sans distinguer le cas SHA-256 | `minos-engine/src/main/java/com/minos/remote/RemoteRepositoryRequest.java:33`, `:41-43` |
| Le MCP traduit `IOException` et `IllegalArgumentException` en un texte fixe unique, qui ne parle pas du format | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java:265-272`, `McpClientFailure.java:70-78` |
| Une exception `McpClientFailure` sans trace est rendue telle quelle | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:242-245` |

Essais du 2026-12-28, JGit 7.8.1 sur un dépôt créé par Git 2.51.0 avec `--object-format=sha256` : l'ouverture réussit ; `resolve(HEAD)` rend 40 caractères au lieu de 64, sans erreur ; la lecture de l'index, de l'état et de l'historique échoue ; sans commit, l'état est rendu « propre ». Avec un JAR MINOS antérieur au HEAD (1.3.0-SNAPSHOT du 10 novembre), `git-activity` échoue par `Missing unknown <identifiant tronqué>`, et rend un succès avec `UNBORN_HEAD` sans commit. **Non exécuté** au HEAD : le code relu est le même sur ce chemin ; la tâche 1.1 le prouve.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Les critères d'origine demandent de lire les deux formats | `docs/project/history/reconciliations/ROADMAP_2026-12-27.md` (GIT-OID-01) | JGit 7.8.1 et 8.0.0, 20 octets | Refus ici ; lecture quand le test sentinelle échouera |
| Les critères supposent qu'un index porte une révision Git | même source | l'indexation n'emploie pas le port Git | L'égalité avec Git se vérifie sur `git-activity` |

## Exigences couvertes

- analyse-git › Le format d'objets d'un dépôt est lu avant tout objet Git : D1, D2.
- analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format : D3, D4.
- analyse-git › Un commit distant de 64 caractères est refusé avant tout accès réseau : D6.
- analyse-git › Les révisions rendues pour un dépôt SHA-1 sont celles de Git : D8.
- analyse-git › Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause : D5.

## Objectifs et non-objectifs

Objectif : qu'un dépôt SHA-256 donne la même réponse compréhensible sur toutes les surfaces. Non-objectif : lire ce format, ou contourner la limite de JGit.

## Responsabilités et frontières des composants

- `TrustedRepositoryOpening` reste le seul point d'ouverture et porte le contrôle.
- `com.minos.domain.git.UnsupportedObjectFormatException` (nouveau, `minos-domain`, à côté d'`ActivityReport`) porte la cause. Le MCP ne peut nommer ni une classe de l'adaptateur (ARCH-0068), ni un type du moteur hors de la liste fermée A11 (`engineTypesNamedBySurface` et `engineTypesUsedBySurfaceBytecode` de `scripts/architecture/module-boundaries.json`), qui ne change pas.
- `RemoteRepositoryRequest` garde la validation du commit distant.

## Modèle de domaine et invariants

Voir la vue de domaine. L'exception étend `IOException` : la CLI et l'API Java la traduisent déjà. Invariant : après une ouverture réussie, le dépôt est en SHA-1. Le message est choisi entre deux textes fixes (SHA-256, format inconnu) ; il ne reprend jamais la valeur lue.

## Traitements et interactions

Voir la vue de séquence. Sur la voie distante, `openExact` applique le même contrôle, en défense : la demande de 64 caractères est déjà refusée à sa construction.

## États et transitions

Non applicable : aucun état n'est tenu.

## Contrats d'interface

Aucun champ ni option. CLI : code de sortie 1, préfixe existant `git-activity failed:` ou celui de `hotspots`. API Java : `IO_FAILURE`, comme les autres refus d'ouverture. MCP : `error:` et le second texte fixe, sans référence de trace, puisque le client reçoit toute la cause.

## Persistance et intégrité

Non applicable : rien n'est persisté ; le cache distant et les manifestes gardent leur format.

## Transactions, concurrence et idempotence

Non applicable : lecture d'un fichier de configuration à l'ouverture.

## Sécurité et isolation

Le dépôt est une donnée hostile. Le propriétaire est contrôlé d'abord (SEC-0083). La valeur du format n'est ni affichée ni journalisée. Une configuration illisible garde son refus existant. Le dépôt est fermé avant que le refus ne remonte, par le bloc de nettoyage de `adopt`.

## Erreurs et reprise

Le refus est définitif pour ce dépôt : aucune nouvelle tentative. L'utilisateur peut indexer le projet ; seules les lectures Git lui sont refusées.

## Observabilité

Le message suffit au diagnostic. Aucun journal nouveau.

## Performance et mesure

Une lecture supplémentaire d'un petit fichier par ouverture ; aucune mesure n'est demandée. `adopt` lit la configuration du dépôt une seule fois et la partage avec le relevé des filtres.

## Compatibilité, migration et retour arrière

Seul un dépôt SHA-256 change de réponse. Retour arrière : retirer le contrôle.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où le format est-il contrôlé, et qui reçoit le refus ? | Git et indexation distante, Surfaces et contrats | analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format | `docs/architecture/diagrams/capacites/analyse-git.md`, V3 complétée |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre propriétaire, format et contenu sont-ils lus ? | mêmes parties | analyse-git › Le format d'objets d'un dépôt est lu avant tout objet Git ; Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause | même dossier, V1 et V9 complétées |
| Activité ou décision | flowchart (activité) | Comment la valeur déclarée est-elle jugée ? | Git et indexation distante | analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format | même dossier, nouvelle vue |
| Domaine | classDiagram (UML) | Quel type porte le refus à travers le port ? | Git et indexation distante, Surfaces et contrats | mêmes exigences | même dossier, V7 complétée |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état tenu | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format persisté modifié | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance nouvelle, `minos-integration-git` et `minos-mcp` emploient déjà `com.minos.domain.git` | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande ni option nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : même processus | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau | | | |

### Où le format est-il contrôlé, et qui reçoit le refus ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats"]
    cli["git-activity, hotspots"]
    api["LocalMinosMultiRepositoryApi"]
    mcp["minos_git_activity"]
    remote["remote materialize, remote index"]
  end
  subgraph domaine["minos-domain"]
    refus["UnsupportedObjectFormatException"]
  end
  subgraph engine["minos-engine"]
    port["GitIntelligence"]
    demande["RemoteRepositoryRequest"]
  end
  subgraph git["minos-integration-git"]
    service["GitIntelligenceService"]
    materializer["JGitRemoteRepositoryMaterializer"]
    ouverture["TrustedRepositoryOpening : propriétaire, format, filtres"]
  end
  cli --> port
  api --> port
  mcp --> port
  remote --> demande
  remote --> materializer
  service -. "réalise" .-> port
  service --> ouverture
  materializer --> ouverture
  ouverture -->|"format autre que SHA-1"| refus
  mcp -->|"traduit"| refus
```

La voie distante refuse d'abord dans `RemoteRepositoryRequest`, sans réseau. Le contrôle de l'ouverture y reste actif.

### Dans quel ordre propriétaire, format et contenu sont-ils lus ?

Type : sequenceDiagram (UML) · Portée : cible · Exigences : analyse-git › Le format d'objets d'un dépôt est lu avant tout objet Git ; Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause

```mermaid
sequenceDiagram
  actor Client as Client MCP
  participant Backend as MinosApplicationMcpBackend
  participant Service as GitIntelligenceService
  participant Ouverture as TrustedRepositoryOpening
  participant Depot as Dépôt analysé
  Client->>Backend: minos_git_activity
  Backend->>Service: analyze(root, query)
  Service->>Ouverture: openContaining(root)
  Ouverture->>Depot: configuration, analysée sans rien exécuter
  Ouverture->>Depot: propriétaire des répertoires Git
  alt propriétaire non confirmé
    Ouverture-->>Backend: IOException
    Backend-->>Client: texte fixe commun et référence
  else propriétaire attendu
    Ouverture->>Ouverture: format déclaré par le dépôt
    alt format autre que SHA-1
      Ouverture-->>Backend: UnsupportedObjectFormatException
      Backend-->>Client: texte fixe qui nomme le format
    else SHA-1
      Ouverture-->>Service: dépôt ouvert, filtres écartés
      Service->>Depot: références, index, historique
      Service-->>Backend: ActivityReport
      Backend-->>Client: activité sans identité
    end
  end
```

L'ordre est celui de SEC-0083, point 2 : configuration analysée, propriétaire contrôlé, format jugé. Une configuration illisible est donc refusée avant le contrôle du propriétaire, par le message existant.

### Comment la valeur déclarée est-elle jugée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format

```mermaid
flowchart TB
  lire["extensions.objectformat, configuration du dépôt seule"] --> present{"valeur déclarée ?"}
  present -->|"non"| entete{"clé écrite sur la ligne d'un en-tête extensions ?"}
  entete -->|"non"| ok["dépôt SHA-1 : suite de l'ouverture"]
  entete -->|"oui"| r2
  present -->|"oui"| sha1{"égale à sha1 ?"}
  sha1 -->|"oui"| entete
  sha1 -->|"non"| sha256{"égale à sha256 ?"}
  sha256 -->|"oui"| r1["refus : format SHA-256"]
  sha256 -->|"non"| r2["refus : format inconnu, valeur non reprise"]
```

### Quel type porte le refus à travers le port ?

Type : classDiagram (UML) · Portée : cible · Exigences : analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format ; Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause

```mermaid
classDiagram
  class IOException
  class GitIntelligence {
    <<interface>>
    +inspect(Path) RepositoryView
    +analyze(Path, ActivityQuery) ActivityReport
  }
  class UnsupportedObjectFormatException {
    message fixe, sans valeur du dépôt
  }
  class McpClientFailure {
    <<interface>>
    +clientMessage() String
  }
  class GitObjectFormatUnsupported
  IOException <|-- UnsupportedObjectFormatException
  IOException <|-- GitObjectFormatUnsupported
  McpClientFailure <|.. GitObjectFormatUnsupported
  GitIntelligence ..> UnsupportedObjectFormatException : lève
  GitObjectFormatUnsupported ..> UnsupportedObjectFormatException : traduit
```

`GitObjectFormatUnsupported` est imbriquée dans `McpClientFailure`, comme ses voisines, et ne réalise pas `Traced`.

## Décisions

### D1 — Contrôler dans l'ouverture, après le propriétaire

[Décision de conception] `adopt` est le seul passage commun aux voies locale et distante. Écarté : un contrôle dans `GitIntelligenceService`, qui laisserait la voie distante sans lui.

### D2 — Lire la configuration du dépôt seulement

[Décision de conception] Comme Git, MINOS ne tient pas compte de la configuration de l'utilisateur ni du système : une valeur posée là ferait refuser tous les dépôts.

Un écart avec Git est voulu : Git ne suit pas les inclusions pour cette clé, MINOS si. Un dépôt dont un fichier inclus déclare `sha256` est donc refusé, alors que Git le lit en SHA-1. Dans le doute, le contrôle échoue ; Git n'écrit jamais cette clé dans un fichier inclus.

### D3 — Refuser toute valeur autre que `sha1`, même en version de format 0

[Décision de conception] Dans le doute, le contrôle échoue. La valeur n'est pas reprise dans le message.

Git lit aussi une clé écrite sur la ligne de l'en-tête (`[extensions] objectformat = sha256`), et plusieurs en-têtes sur une même ligne. JGit garde la fin de cette ligne comme un texte et n'en fait pas une valeur. MINOS refuse donc un en-tête `[extensions]` suivi d'autre chose qu'un blanc ou un commentaire, ou placé après un autre en-tête, pour un format inconnu.

La valeur de cette ligne n'est pas lue : `sha1` y est refusé aussi. Écarté : réécrire la ligne pour la donner à JGit, soit une seconde lecture du format de configuration pour une forme que Git n'écrit pas de lui-même. Remède pour l'utilisateur : placer la clé sur sa propre ligne.

### D4 — Refuser, sans résultat dégradé

[Décision] du propriétaire, 2026-12-28 : refus clair maintenant. JGit rend un identifiant tronqué sans erreur : aucune valeur Git n'est sûre. `hotspots` est refusé aussi, plutôt que réduit à la centralité.

### D5 — Un second texte fixe pour le MCP

[Décision de conception] Le format n'est ni un compte ni un chemin ; le taire priverait le client de la seule information utile. Le titre de l'exigence est conservé, comme l'exige l'archivage.

### D6 — Reconnaître les 64 caractères, sans changer le message existant

[Décision de conception] Le message `40-character Git SHA-1` et son motif restent, affirmés par un gate. Seule la longueur 64 reçoit le message dédié.

### D7 — Un test sentinelle sur le comportement de JGit

[Décision] du propriétaire, 2026-12-28. Le test ouvre un vrai dépôt SHA-256 par JGit, sans passer par MINOS, et exige que l'identifiant de `HEAD` diffère de celui de Git. Son message d'échec dit de rouvrir l'étape 10. Écarté : lire la constante `OBJECT_ID_LENGTH`, recopiée à la compilation.

### D8 — Des dépôts créés par l'exécutable Git

[Décision de conception] Seul Git crée un vrai dépôt SHA-256. Les tests de la sentinelle et de l'égalité des révisions le lancent avec une configuration isolée (`GIT_CONFIG_NOSYSTEM`, `GIT_CONFIG_GLOBAL` propre au test, sans maintenance automatique, références au format `files`) et un délai maximal. Git absent ou trop ancien fait **échouer** ces tests ; un saut ne prouverait rien. Les tests de refus écrivent la configuration eux-mêmes et n'ont pas besoin de Git.

## Qualification des capacités

Lecture de l'activité Git : qualifiée pour les dépôts SHA-1, sous Windows et Linux. SHA-256 : non pris en charge, déclaré dans la documentation et dans le refus.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Git 3.0 prévoit SHA-256 par défaut : le refus deviendra fréquent | feuille de route tenue ; la sentinelle rougit à la montée de JGit qui le permettra |
| La sentinelle bloque une montée de JGit bienvenue | voulu : son message dit quoi faire, et elle se retire avec la lecture du format |
| Un outil écrit `sha1` avec une autre casse | Git le refuse aussi ; MINOS refuse |

## Vérification

`./mvnw -B -ntp -pl minos-domain,minos-engine,minos-integration-git,minos-mcp,minos-app -am test` ; gates de la proposition ; relecture par l'agent `minos-security-reviewer`.

## Documentation durable à mettre à jour

- `docs/architecture/diagrams/capacites/analyse-git.md` : vues V1, V3, V7, V9, une vue nouvelle, traçabilité.
- `docs/developer/multi-repo-git.md`, `docs/developer/remote-distributed-indexing.md`, `docs/developer/public-surfaces.md` (texte du MCP).
- `docs/user/cli.md`, `docs/user/mcp.md`, `docs/user/java-api.md`, `docs/user/remote-indexing.md` ; `docs/user/release-notes/unreleased.md`.
- `docs/project/governance/ROADMAP.md`, étape 10 : son ancien critère demandait d'indexer les deux formats, ce que la décision D4 écarte. Il devient le refus clair ; la lecture attend JGit.

Bilan : tous faits, plus les vues V2 et V14 du dossier et les codes de sortie de `hotspots` dans `docs/user/cli.md`. Reste à l'archivage : déplacer dans « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » du dossier.

## Réalisation

Faits de « État vérifié au HEAD » relus au commit `9b4427e94`, avant toute modification. `borner-la-memoire-des-lectures-d-un-depot-analyse` a déplacé les lignes de `GitIntelligenceService` (`:93-98` pour l'ouverture, `:105` et `:204` pour `HEAD`) ; les faits tiennent, et ses tests passent sans changement.

Rouges observés avant la correction, par Maven :

- `GitObjectFormatTest` : 10 échecs sur 14, « nothing was thrown ». Un dépôt JGit qui déclare SHA-256 était lu comme un autre ; les quatre tests verts étaient les deux lectures SHA-1, le propriétaire et la configuration de l'utilisateur.
- `GitRevisionParityTest#aRepositoryThatGitCreatedInSha256IsRefused` : un vrai dépôt SHA-256 sans commit était accepté.
- `GitObjectFormatSurfacesTest` (3), `HotspotsSurfaceTest` (1) et `MinosMcpGitActivityTest` (1) : résultat rendu, ou texte commun du MCP.
- `RemoteRepositoryRequestTest` (1) et `RemoteCommitFormatTest` (2) : message existant au lieu du message dédié.

Après relecture, la déclaration sur la ligne de l'en-tête : `GitObjectFormatTest#aDeclarationOnTheLineOfAHeaderIsRefused` échouait dans ses 10 cas, « nothing was thrown ». Ce rouge et le vert qui suit ont été obtenus sans Maven : `javac --release 21` des fichiers modifiés sur une copie des classes déjà compilées, puis le lanceur JUnit sur les classes de test touchées. `git config --list` lit bien la valeur sur cette ligne, après un ou deux en-têtes.

Précisions apportées en réalisant, sans changer une décision :

- D3 : toutes les lignes qui déclarent le format comptent, pas seulement la dernière. Un dépôt qui écrit `sha256` puis `sha1` est refusé. Une clé vide ou sans valeur est un format inconnu.
- D5 : le second texte du MCP est `the Git activity of this project cannot be read: the object format of its repository is not supported; only SHA-1 repositories are read, not SHA-256 ones`. Il commence comme le premier et vaut pour les deux refus.
- D7 : si un JGit futur refuse le format au lieu de rendre un identifiant tronqué, la sentinelle reste verte, puisqu'il ne lit toujours pas. Un second test l'applique en permanence à un dépôt SHA-1 et vérifie qu'elle échoue avec ses instructions.
- D8 : les tests cherchent l'exécutable dans le `PATH` et échouent s'il manque ; un test le prouve sur un chemin de recherche sans Git.

Mutations tuées, une à la fois, fichier restauré après chacune ; celles de la ligne d'en-tête, sans Maven, sur une copie temporaire :

| Mutation | Test qui échoue |
|---|---|
| Format jugé avant le propriétaire | `GitObjectFormatTest#theOwnerIsRefusedBeforeTheFormat` |
| Refus limité à `sha256` | `GitObjectFormatTest#anyOtherValueIsRefusedWithoutBeingRepeated` |
| Refus seulement si `core.repositoryformatversion` dépasse 0 | `GitObjectFormatTest#theDeclarationCountsEvenWhenTheVersionOfTheRepositoryIsZero` |
| Configuration effective au lieu de celle du dépôt | `GitObjectFormatTest#theConfigurationOfTheUserDoesNotDecideTheFormat` |
| Dernière déclaration seule | `GitObjectFormatTest#aSecondDeclarationDoesNotHideTheFirst` |
| Ligne d'en-tête non contrôlée | `GitObjectFormatTest#aDeclarationOnTheLineOfAHeaderIsRefused` |
| Ligne d'en-tête : casse conservée | `GitObjectFormatTest#aDeclarationOnTheLineOfAHeaderIsRefused` |
| Ligne d'en-tête : second en-tête ignoré | `GitObjectFormatTest#aDeclarationOnTheLineOfAHeaderIsRefused` |
| Ligne d'en-tête : guillemets ou échappement d'une sous-section ignorés (deux mutations) | `GitObjectFormatTest#aDeclarationOnTheLineOfAHeaderIsRefused` |
| Ligne d'en-tête : commentaire refusé | `GitObjectFormatTest#aHeaderFollowedByNoDeclarationIsRead` |
| Ligne d'en-tête : `[extensions]` cherché dans une valeur | `GitObjectFormatTest#aHeaderFollowedByNoDeclarationIsRead` |
| Ligne d'en-tête : sous-section d'`extensions` refusée | `GitObjectFormatTest#aHeaderFollowedByNoDeclarationIsRead` |
| Message SHA-256 rendu de 63 à 65 caractères | `RemoteRepositoryRequestTest#anyOtherLengthOrCharacterKeepsTheExistingRefusal` |
| Identifiants de Git altérés dans la comparaison (2.1) | les deux comparaisons de `GitRevisionParityTest` |

## Traçabilité

Exécutés sous Windows ; aucun test cité n'est sauté. Linux : job « Verify (ubuntu-24.04) », après le push.

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le format d'objets d'un dépôt est lu avant tout objet Git | Dépôt sans déclaration de format ; Dépôt qui déclare SHA-1 ; Propriétaire refusé d'abord ; Arbre de travail lié | D1, D2, séquence | 1.1, 1.2 | `GitObjectFormatTest#aRepositoryThatDeclaresNoFormatIsRead`, `#aRepositoryThatDeclaresSha1IsRead`, `#theOwnerIsRefusedBeforeTheFormat`, `#aLinkedWorkTreeIsJudgedOnTheCommonConfiguration` ; fichier inclus : `#aDeclarationInAnIncludedFileIsRefused` ; configuration de l'utilisateur : `#theConfigurationOfTheUserDoesNotDecideTheFormat` |
| analyse-git › Un dépôt au format d'objets non pris en charge est refusé en nommant le format | Activité d'un dépôt SHA-256 ; Dépôt SHA-256 sans commit ; Valeur de format inconnue ; Version de format du dépôt restée à zéro ; Déclaration sur la ligne de l'en-tête | D3, D4, activité | 1.1, 1.2 | `GitObjectFormatSurfacesTest#theCommandFailsWithTheCauseAndPrintsNoResult`, `#theJavaApiReportsAnInputFailureWithTheCause` ; `GitObjectFormatTest#aSha256RepositoryIsRefusedByTheNameOfItsFormat`, `#aSha256RepositoryWithoutACommitIsNotAnEmptyHistory`, `#anyOtherValueIsRefusedWithoutBeingRepeated`, `#theDeclarationCountsEvenWhenTheVersionOfTheRepositoryIsZero`, `#aSecondDeclarationDoesNotHideTheFirst`, `#aDeclarationOnTheLineOfAHeaderIsRefused`, `#aHeaderFollowedByNoDeclarationIsRead`, `#theOpeningOfAMaterializedRepositoryAppliesTheSameRefusal` ; `GitRevisionParityTest#aRepositoryThatGitCreatedInSha256IsRefused` |
| même exigence | Activité par module | D4 | 1.3 | `HotspotsSurfaceTest#aSha256RepositoryIsRefusedWithoutTheCentralityAlone` |
| analyse-git › Un commit distant de 64 caractères est refusé avant tout accès réseau | Commit de 64 caractères ; Longueur voisine ; Commit SHA-1 complet | D6 | 1.4 | `RemoteRepositoryRequestTest#aSha256CommitIsRefusedByTheNameOfItsFormat`, `#anyOtherLengthOrCharacterKeepsTheExistingRefusal`, `#aCommitOfFortyCharactersIsAccepted` ; sans entrée de cache : `RemoteCommitFormatTest#materializeRefusesASha256CommitWithoutACacheEntry`, `#indexRefusesASha256CommitWithoutACacheEntry` |
| analyse-git › Les révisions rendues pour un dépôt SHA-1 sont celles de Git | Comparaison avec Git ; Références compactées | D8 | 2.1 | `GitRevisionParityTest#theRevisionsOfASha1RepositoryAreThoseOfGit`, `#theRevisionsAreTheSameOnceReferencesAndObjectsArePacked`, `#anAbsentGitIsAFailureAndNotASkippedTest`, `#aGitThatDoesNotEndIsStoppedAndNamed` |
| analyse-git › Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause | Format d'objets non pris en charge ; les trois scénarios existants | D5, séquence, domaine | 1.3 | `MinosMcpGitActivityTest#anUnsupportedObjectFormatIsSaidWithoutAReference`, `GitObjectFormatSurfacesTest#theMcpToolSaysThatTheFormatIsNotSupported` ; existants, inchangés : `McpGitActivityTest#aProjectOutsideAnyRepositoryIsRefusedWithoutItsPath`, `MinosMcpGitActivityTest#aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason`, `#anUnexpectedFailureStaysOpaque` |
| Aucune : décision du propriétaire | JGit lit SHA-256 | D7 | 2.2 | `JGitSha256SentinelTest#jgitDoesNotReadASha256RepositoryYet`, `#theSentinelFailsWithItsInstructionsOnARepositoryThatJGitReads` |

## Questions ouvertes

Aucune.
