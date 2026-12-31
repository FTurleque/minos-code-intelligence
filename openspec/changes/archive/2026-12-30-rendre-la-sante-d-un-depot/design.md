# Design

**Profil :** complet. Le changement ajoute une commande publique et un type d'erreur.

## Contexte

Motivation : `proposal.md`. Le rapport ne calcule rien de nouveau : il assemble des faits existants en gardant leurs limites.

## État vérifié au HEAD

Relu au commit `010973bbd`, puis au commit `9a8253ac2` avant le développement ; les lignes citées sont celles de ce second relevé.

| Fait | Preuve |
|---|---|
| Une vue unique porte la racine, la présence de modules, l'aperçu et le graphe de dépendances | `minos-application/src/main/java/com/minos/architecture/ArchitectureProjectView.java:13`, `ArchitectureIntelligenceView.java:17-22` |
| Le vérificateur de règles prend un aperçu et un graphe, pas un projet | `minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java:25` |
| Les cycles se cherchent sans règle : `new ArchitectureRules(List.of(), true)` est valide | `minos-application/src/main/java/com/minos/architecture/ArchitectureRules.java:12` |
| `hotspots` lit déjà cette vue, puis l'activité Git | `minos-application/src/main/java/com/minos/application/ProjectHotspotService.java:32`, méthode `analyzeHotspots` |
| Sans module, `hotspots` répond et `architecture-check` refuse | `ProjectHotspotService.java:130` ; `minos-application/src/main/java/com/minos/architecture/LocalProjectArchitectureQuery.java:78` |
| « Hors Git » est une `IllegalArgumentException` sans type propre | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:80` |
| Un dépôt au propriétaire différent est refusé par une `IOException` | `TrustedRepositoryOpening.java:141-144` |
| La fraîcheur lit tout l'arbre, puis se réutilise 5 secondes | `minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java:43`, `REUSE_DELAY` |
| Coût annoncé de cette lecture : 4 à 26 s sous Windows pour 4 400 fichiers, moins de 2 s sous Linux | `docs/user/mcp.md`, « Coût » |

Durée totale de la commande : voir « Performance et volumétrie ».

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une même absence de module est une réponse dans une commande et un refus dans l'autre | `ProjectHotspotService.java:130` | `LocalProjectArchitectureQuery.java:78` | Conservé : le rapport la déclare par section |
| « Hors Git » ne se distingue d'une autre erreur d'argument que par son texte | `TrustedRepositoryOpening.java:80` | exigence de raison stable | D4 |

## Exigences couvertes

| Exigence | Section |
|---|---|
| program-graph-et-architecture › La santé d'un dépôt réunit cycles, règles et activité sans score | D1, D2, D3, D5 |
| program-graph-et-architecture › Une section de santé indisponible est déclarée sans faire échouer le rapport | D4, D6 |
| program-graph-et-architecture › Les sections de santé portent sur le même snapshot | D1, D6 |

## Objectifs et non-objectifs

Objectif : une page factuelle, relisible par un développeur en une minute. Non-objectif : dire si le dépôt est « bon ».

## Responsabilités et frontières des composants

- `ProjectHealthService` (`com.minos.application`) lit une vue d'architecture, fait juger le graphe, demande l'activité et, sur demande, la fraîcheur.
- `ProjectHotspotService` sépare sa lecture de son calcul : une méthode du paquet répartit une activité donnée sur une vue donnée ; sa méthode publique garde son contrat.
- `ProjectHealthRenderer` (`com.minos.output`) rend texte et JSON.
- `HealthCommand` lit les règles avant d'ouvrir le stockage, comme `ArchitectureCheckCommand`.

Aucune dépendance nouvelle entre modules (ARCH-0068).

## Modèle de domaine et invariants

Voir la vue « Domaine ». Invariants : une section est disponible avec ses données, ou indisponible avec une raison, jamais les deux ; `snapshotId` est celui de la vue lue.

## Traitements et interactions

Voir la vue « Séquence ».

## États et transitions

Non applicable : le rapport est un record immuable, sans statut persisté.

## Contrats d'interface

`minos health <projet> [--rules <fichier>] [--freshness] [--days <1..3650>] [--format <text|json>]`, lecture seule, idempotente.

| Élément | Contrat |
|---|---|
| `--rules` | Même format et mêmes refus que `architecture-check` ; `acyclic` y est sans effet, les cycles étant toujours cherchés |
| `--days` | Bornes et défaut de `hotspots` (30) ; plafonds de commits et de fichiers à leur défaut |
| Sortie JSON | `projectId`, `snapshotId`, `architecture`, `activity`, `freshness` |
| Section | `available` ; faux : `reason` ; vrai : ses champs et `limitations` |
| `architecture` | `cycles`, `forbiddenRulesChecked`, `forbiddenDependencies`, `unassignedDependencyCount` |
| `activity` | `days`, `historyTruncated`, `filesTruncated`, `moduleCount` (tous les modules), `changedModuleCount` (ceux qui ont changé), `changedModuleCountIsLowerBound` (une partie de l'activité a été laissée de côté), `modules` (10 au plus, mêmes clés que `hotspots`), `unassigned` |
| `freshness` | disponible : `snapshotId`, `stale`, `addedCount`, `modifiedCount`, `removedCount` ; indisponible : `NOT_REQUESTED`, `SNAPSHOT_CHANGED`, `PROJECT_TREE_UNREADABLE` ou la raison de fraîcheur inconnue |
| Codes | 0 rapport rendu ; 1 échec ou règles invalides ; 2 usage |

Compatibilité : additive. Contrat exécutable : golden `cli-health` de `minos-app`.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Une seule vue d'architecture sert trois faits : ils ne peuvent pas venir de deux snapshots. Pour la fraîcheur, l'identifiant rendu est comparé à celui de la vue (D6). Une fraîcheur inconnue ne nomme aucun snapshot : sa raison n'est gardée que si le snapshot de la vue est encore actif, sinon la section dit `SNAPSHOT_CHANGED`. La règle est la même pour un arbre illisible.

## Sécurité et isolation

Le dépôt passe par l'ouverture Git contrôlée existante ; un refus de propriété reste un refus et ne rend aucune donnée. Aucun auteur n'est demandé. Chemins de modules et noms passent par `TerminalText` ou `DeterministicJson`.

## Erreurs et cas limites

| Cas | Comportement |
|---|---|
| Aucun module | `architecture` indisponible ; règles non évaluées ; activité rendue hors module |
| Hors Git | `activity` indisponible, `NOT_A_GIT_REPOSITORY` |
| Dépôt au format SHA-256 (`UnsupportedObjectFormatException` de `refuser-un-depot-git-au-format-sha-256`) | `activity` indisponible, `GIT_ACTIVITY_REFUSED` |
| `.git` présent mais inutilisable : droits refusés, `HEAD` altéré, fichier `.git` cassé | `activity` indisponible, `GIT_ACTIVITY_REFUSED` |
| Défaut de MINOS après la lecture de l'historique | Code 1 : ce n'est pas un refus de Git |
| Autre échec de lecture Git | `activity` indisponible, `GIT_ACTIVITY_REFUSED` ; `hotspots` échoue avec la cause |
| Règles invalides ou module inconnu | Code 1, aucune section |
| Arbre illisible pendant `--freshness` (fichier verrouillé ou sans droit, limite de lecture dépassée) | `freshness` indisponible, `PROJECT_TREE_UNREADABLE` |
| Lecture interrompue | Code 1 : elle ne dit rien des fichiers |
| Activité tronquée | Nombre de modules modifiés rendu comme un minorant (D5) |
| Projet inconnu, sans snapshot, mémoire insuffisante, stockage en échec | Code 1, message existant |

## Observabilité et diagnostic

Le rapport ne rend que la raison d'une section indisponible, sans référence de diagnostic ni entrée de journal. SEC-0084 n'admet la ligne `diagnostic reference:` qu'après une ligne `error:`, et ne trace que l'échec interne, pas un refus attendu : ici la commande réussit. La cause se lit avec `hotspots`, dont c'est l'échec. Un échec de `health` (code 1) garde la trace existante de la CLI.

## Performance et volumétrie

Un chargement du snapshot, une découverte et une lecture d'historique bornée, donc le coût de `hotspots`. `--freshness` ajoute la lecture de l'arbre et n'est jamais implicite. Aucun seuil n'a de source.

Mesuré le 30 décembre 2026 sous Windows 10, hors Maven, un processus par commande, médiane de cinq exécutions :

| Projet | `health` | `health --freshness` | Page texte |
|---|---|---|---|
| Fixture `typescript-modules` | 5,2 s | 5,2 s | 19 lignes |
| Ce dépôt (4 694 fichiers, 45 modules découverts) | 14,1 s | 17,4 s | 29 lignes |

Pour `--freshness`, l'empreinte de référence a été capturée sur l'arbre du projet puis publiée et promue pour l'index importé, par
l'accès de test de l'application : la commande a donc relu et comparé tout l'arbre, comme après une indexation.

Le démarrage du processus est compris, et `hotspots` prend le même temps que `health` (5,5 s et 13,9 s, une exécution). Le second
projet porte un petit index importé, sans rapport avec ses sources : il mesure la découverte, l'historique Git et la lecture de
l'arbre, pas le chargement d'un grand snapshot. L'indexation réelle de ce dépôt est `NOT_RUN` : le provider Java ne s'exécute pas
sous Windows sans la voie WSL2, et rien n'a été installé.

## Compatibilité et migration

Les trois commandes existantes gardent leurs sorties. Retour arrière : retirer la commande.

## Diagrammes

### Vues du changement

| Vue | Statut |
|---|---|
| Composants | Dessinée |
| Séquence nominale et refus | Dessinée |
| Activité ou décision | Non applicable : chaque section a une seule condition, lisible dans la séquence et le tableau des erreurs |
| Domaine | Dessinée |
| États | Non applicable : record immuable |
| Persistance | Non applicable : aucune écriture |
| Packages | Non applicable : aucune dépendance nouvelle entre modules ou packages |
| Cas d'utilisation | Dessinée |
| Déploiement | Non applicable : ni processus, ni conteneur, ni installeur |
| Contexte externe | Non applicable : le dépôt Git local est déjà lu par `hotspots` |

### Quelles parties fournissent les faits du rapport ?

Type : composants (flowchart) · Portée : cible, nouveautés marquées « nouveau » · Exigences : les trois.

```mermaid
flowchart LR
  subgraph cli["minos-cli"]
    cmd["HealthCommand (nouveau)"]
    reader["ArchitectureRulesReader"]
  end
  subgraph app["minos-application"]
    svc["ProjectHealthService (nouveau)"]
    rend["ProjectHealthRenderer (nouveau)"]
    view["ProjectArchitectureViewQuery"]
    checker["ArchitectureRuleChecker"]
    hot["ProjectHotspotService"]
    fresh["SnapshotFreshnessService"]
    gitport["ProjectGitQuery"]
  end
  subgraph git["minos-integration-git"]
    jgit["GitIntelligenceService"]
  end
  cmd --> reader
  cmd --> svc
  cmd --> rend
  svc --> view
  svc --> checker
  svc --> hot
  svc --> gitport
  svc -. "--freshness" .-> fresh
  svc -. "fraîcheur inconnue" .-> active["Identifiant du snapshot actif"]
  gitport --> jgit
```

`ArchitectureRulesReader` vit dans `minos-application` et est appelé par la commande, comme aujourd'hui. Le service ne lit l'architecture qu'une fois et passe la même vue au vérificateur et à la répartition.

### Dans quel ordre les sections sont-elles calculées, et laquelle peut manquer ?

Type : séquence UML · Portée : `minos health` · Exigences : section indisponible, même snapshot.

```mermaid
sequenceDiagram
  actor U as Utilisateur
  participant C as HealthCommand
  participant S as ProjectHealthService
  participant V as ProjectArchitectureViewQuery
  participant K as ArchitectureRuleChecker
  participant G as ProjectGitQuery
  participant F as SnapshotFreshnessService
  U->>C: minos health projet --rules r.json --freshness
  alt règles invalides
    C-->>U: code 1, stockage non ouvert
  else
    C->>S: health(projet, règles, jours, fraîcheur)
    S->>V: getArchitectureProjectView(projet)
    alt projet inconnu ou sans snapshot
      V-->>U: erreur, code 1
    else vue du snapshot s3
      alt recordsModules faux
        S->>S: architecture indisponible, NO_MODULE_IN_SNAPSHOT
      else
        S->>K: check(aperçu, graphe, règles et cycles)
        K-->>S: cycles et dépendances interdites
      end
      S->>G: analyze(racine, fenêtre)
      alt hors Git ou dépôt refusé
        G-->>S: erreur typée
        S->>S: activité indisponible, raison
      else
        G-->>S: activité, répartie sur la même vue
      end
      S->>F: freshness(projet)
      F-->>S: comparaison du snapshot sN
      alt sN différent de s3, ou état inconnu et s3 plus actif
        S->>S: fraîcheur indisponible, SNAPSHOT_CHANGED
      else un fichier de l'arbre ne se lit pas
        S->>S: fraîcheur indisponible, PROJECT_TREE_UNREADABLE
      end
      S-->>C: rapport
      C-->>U: code 0
    end
  end
```

### Quels types portent le rapport ?

Type : classes UML · Portée : cible · Exigences : les trois.

```mermaid
classDiagram
  class ProjectHealthReport {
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

Le type scellé oblige le rendu à traiter l'absence : une section ne peut pas être vide par oubli.

### Que peut demander un utilisateur du terminal ?

Type : cas d'utilisation (flowchart) · Portée : ajout à la CLI · Exigences : les trois.

```mermaid
flowchart LR
  u(("Développeur"))
  ci(("Tâche de CI"))
  subgraph cli["CLI MINOS"]
    a(["Lire la santé du dépôt"])
    b(["Vérifier ses propres règles"])
    c(["Savoir si l'index est à jour"])
    d(["Échouer sur une violation : architecture-check"])
  end
  u --> a
  b -. "étend, --rules" .-> a
  c -. "étend, --freshness" .-> a
  ci --> d
```

La CI garde `architecture-check` : c'est lui qui porte un code de sortie de blocage.

## Décisions

### D1 — Une seule vue d'architecture pour trois faits

[Proposition] Écarté : appeler les trois requêtes existantes, qui chargeraient trois fois le contexte et pourraient lire deux snapshots. La phase d'exploration prévoyait de comparer les identifiants et de recommencer ; lire une seule fois supprime le cas.

### D2 — Ni note, ni verdict global

[Exigence] Prolonge « Les signaux d'activité et de centralité restent séparés ». Les cycles et l'activité se lisent côte à côte, sans formule.

### D3 — Code 0 dès que le rapport est rendu

[Proposition] Deux commandes qui bloquent pour la même raison avec deux règles différentes créeraient un doute en CI.

### D4 — Un type pour « hors Git »

[Proposition] `NotAGitRepositoryException`, sous-type d'`IllegalArgumentException` dans `com.minos.domain.git`, lancé au même endroit avec le même message, et seulement quand aucune entrée `.git` n'existe, de la racine du projet à celle du disque. JGit passe sans rien dire sur une entrée qu'il ne reconnaît pas : elle donne un refus (`IOException` sans chemin), ou le refus SHA-256 existant quand sa configuration déclare ce format, ce qui est le cas d'une `HEAD` détachée. La détection est celle de `GitProjectFileListing`, déplacée dans `TrustedRepositoryOpening`, avec un seul message. Un dépôt parent valide au-dessus d'une entrée non reconnue reste lu, comme avant. Dans ces cas, `hotspots` et `git-activity` changent de message, et l'API Java rend `IO_FAILURE` ; `minos_git_activity` ne change que pour le format SHA-256. Une autre sortie change : quand le nom du dossier est jugé sensible, `hotspots` et `git-activity` taisent le message et rendent à sa place le nom de la classe, donc `NotAGitRepositoryException` au lieu de `IllegalArgumentException`. Écarté : reconnaître le texte du message. Toute autre erreur levée par la lecture Git donne `GIT_ACTIVITY_REFUSED`.

### D5 — Dix modules

[Proposition] « En une page » borne la liste ; `moduleCount` donne le total et `hotspots` la liste entière. Un module sans commit dans la fenêtre n'est pas listé ; `changedModuleCount` dit combien ont changé, sans quoi une liste de dix ne dirait pas si elle est coupée. Ce nombre est un minorant quand l'activité lue est incomplète : `historyTruncated`, `filesTruncated`, ou l'une des limitations `DIFF_SCAN_TRUNCATED`, `PATHS_TRUNCATED` et `FILE_TRACKING_TRUNCATED`. Un module dont tous les fichiers sont laissés de côté n'est alors ni compté ni listé, et l'ordre n'est pas garanti ; la page le dit (`of at least N changed`, `changedModuleCountIsLowerBound`), et `hotspots --max-files` permet d'aller plus loin. Les cycles et les dépendances interdites ne sont pas coupés, comme dans `architecture-check`. La page texte tient en 29 lignes sur les projets de 2.5 : la borne reste de dix.

### D6 — Fraîcheur à la demande

[Proposition] Elle peut coûter plusieurs secondes sous Windows. `ProjectHealthService` relit l'identifiant du snapshot actif quand la fraîcheur manque. Le service de fraîcheur donne un type à l'échec de la lecture de l'arbre (`ProjectTreeUnreadableException`, sous-type d'`IOException`, même message), posé au seul endroit où il lit l'arbre : un échec du registre ou du stockage ne peut pas être pris pour lui et garde le code 1. La réponse de `minos_snapshot_freshness` ne change pas ; la trace de l'opérateur nomme le nouveau type, avec la même cause. `change-impact` reçoit l'échec d'origine : ni sa réponse ni sa trace ne changent.

### D7 — CLI seule

[Proposition] Même raison que pour `comparer-deux-snapshots-d-un-projet` : aucun outil MCP avant usage.

## Qualification des capacités

Cycles et règles : partielle, le graphe ne projette pas toutes les références par occurrence (limitation reprise). Activité : qualifiée sur un dépôt Git local de confiance.

## Risques et retour arrière

| Risque | Parade |
|---|---|
| Le rapport est lu comme une certification | Limitations dans chaque section, aucune formule de conformité |
| Les limitations noient la page texte | Rendues une fois par section, en codes |

## Vérification

`./mvnw -B -ntp -pl minos-domain,minos-integration-git,minos-application,minos-cli,minos-mcp,minos-app -am test -Dtest=…` sur les tests touchés, `run_gates.py --fast` et `archgate check`. La suite entière et `run_gates.py` complet reviennent au pilote de la campagne, avant le push.

## Documentation durable à mettre à jour

`docs/architecture/diagrams/capacites/program-graph-et-architecture.md` (quatre vues), `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/user/release-notes/unreleased.md`, `README.md`, `docs/user/README.md`, `docs/developer/public-surfaces.md`, le dossier `analyse-git.md` (V1), `product-facts.md`, `ROADMAP.md`.

## Traçabilité

| Exigence | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| La santé d'un dépôt réunit cycles, règles et activité sans score | Projet avec un cycle | D1, D3, composants | 1.3, 1.4, 2.1, 2.2 | `A2SurfaceCharacterizationTest#cliHealthOutputsAreUnchanged` (contrat de sortie, sans cycle), `HealthSurfaceTest#aCycleAndTheActivityOfItsModulesAreOnOnePageAndTheCommandSucceeds`, `ProjectHealthServiceTest#aCycleIsFoundWithoutAnyRuleNextToTheActivityOfItsModules` |
| | Aucun score | D2 | 2.1 | `HealthSurfaceTest#aCycleAndTheActivityOfItsModulesAreOnOnePageAndTheCommandSucceeds` (toutes les clés, à toute profondeur) |
| | Règle non tenue | D1, D3 | 1.3, 2.1 | `HealthSurfaceTest#theSectionsRepeatTheFactsOfTheirCommands`, `HealthCommandTest#aCycleAndABrokenRuleAreRenderedAndSucceed` |
| | Activité tronquée | D5 | 1.3, 1.4 | `ProjectHealthServiceTest#theNumberOfChangedModulesIsALowerBoundWhenSomeActivityWasLeftOut`, `ProjectHealthRendererTest#theTextHasOneSectionForEachSetOfFacts` |
| | Aucune règle donnée | D2 | 1.3, 1.4 | `ProjectHealthRendererTest#theAbsenceOfRulesIsSaid`, `ProjectHealthServiceTest#withoutRuleNorCycleTheLimitationsOfTheGraphRemain` |
| | Fichier de règles invalide | Contrats d'interface | 2.1 | `HealthCommandTest#invalidRulesNameTheirDefectAndNeverReachTheProject`, `HealthSurfaceTest#invalidRulesRenderNoSectionAndDoNotOpenTheStorage` |
| Une section de santé indisponible est déclarée sans faire échouer le rapport | Projet hors de tout dépôt Git | D4 | 1.1 à 1.4 | `GitIntelligenceServiceTest#aDirectoryOutsideAnyRepositoryHasItsOwnType`, `HealthSurfaceTest#outsideGitTheArchitectureRemains` |
| | Snapshot sans module | D4, séquence | 1.3, 1.4 | `HealthSurfaceTest#anIndexWithoutModuleKeepsTheActivityOutsideEveryModule`, `ProjectHealthServiceTest#aSnapshotWithoutModuleHasNoArchitectureAndItsActivityIsOutsideEveryModule` |
| | Dépôt Git refusé | D4, sécurité | 1.3, 2.1 | `ProjectHealthServiceTest#aRefusedRepositoryKeepsItsCyclesAndSaysOnlyWhy` (refus simulé ; le contrôle du propriétaire est celui de `GitIntelligenceTrustTest`), `HealthSurfaceTest#aRefusedRepositoryIsNeitherTracedNorReferencedWithTheJournalOn` |
| | Dépôt Git au format SHA-256 | D4 | 1.3 | `HealthSurfaceTest#aSha256RepositoryIsRefusedAndTheArchitectureRemains` |
| | Dépôt Git présent mais inutilisable | D4 | 1.1 à 1.4 | `GitIntelligenceServiceTest#aGitEntryThatCannotBeUsedIsRefusedAndNeverReadAsTheAbsenceOfARepository`, `GitIntelligenceServiceTest#aSha256RepositoryWithADetachedHeadIsRefusedByTheNameOfItsFormat`, `HealthSurfaceTest#aDamagedRepositoryIsRefusedAndNotTakenForAProjectOutsideGit` |
| | Fichier illisible pendant la lecture de la fraîcheur | D6 | 1.3, 1.4 | `HealthSurfaceTest#aFileLockedByAnotherProgramOnlyRemovesTheFreshness` (Windows), `HealthSurfaceTest#aFileWithoutReadPermissionOnlyRemovesTheFreshness` (Linux), `SnapshotFreshnessServiceTest#anUnreadableTreeIsToldFromAFailureOfTheStorage` |
| | Projet jamais indexé | Erreurs et cas limites | 2.1 | `HealthSurfaceTest#aProjectThatWasNeverIndexedFailsWithoutAnyOutput` |
| Les sections de santé portent sur le même snapshot | Fraîcheur non demandée | D6 | 1.3, 1.4 | `ProjectHealthServiceTest#theTreeIsNotReadUnlessTheFreshnessIsAskedFor` |
| | Fraîcheur demandée | D6 | 1.3, 1.4 | `HealthSurfaceTest#theFreshnessCountsTheFilesChangedSinceTheIndexOfTheReport` |
| | Promotion entre deux lectures | D1, D6 | 1.3, 1.4 | `ProjectHealthServiceTest#aSnapshotPromotedBetweenTheTwoReadsIsNeverComparedInTheNameOfTheReport`, `ProjectHealthServiceTest#anUnknownFreshnessKeepsItsReasonOnlyForTheSnapshotOfTheReport` |

## Questions ouvertes

Aucune.
