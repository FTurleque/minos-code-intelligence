**Profil :** complet — une commande CLI est ajoutée.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Analyse Git » et « Intelligence de code » en lecture
(`ProjectGitQuery`, services d'architecture), « Surfaces et contrats » (`minos-cli`).

## État vérifié au HEAD

[Existant vérifié] au commit `57c222b6e` (base `origin/main` `29975f807`). Les fichiers cités et leurs lignes sont ceux de ce commit.

| Fait | Preuve |
|---|---|
| `FileActivity` : chemin, nombre de commits, nombre d'auteurs, dernière modification | `minos-domain/src/main/java/com/minos/domain/git/FileActivity.java:6-12` |
| `ZoneActivity` agrège par préfixe de répertoires de profondeur fixe | `minos-domain/src/main/java/com/minos/domain/git/ZoneActivity.java:6-11` ; `GitActivityCommand.java:42` |
| `ArchitectureModuleCentrality` : comptes entrants et sortants par module | `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleCentrality.java:17-26` |
| `ArchitectureModule` : identifiant, nom, chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureModule.java:14-17` |
| Le chemin relatif d'un module est rendu portable | `minos-application/src/main/java/com/minos/architecture/ArchitectureTopologyService.java:159-162` |
| Le port applicatif Git rend le rapport d'activité | `minos-application/src/main/java/com/minos/application/ProjectGitQuery.java:24-28` |
| Le dépôt est cherché en remontant depuis le projet ; un chemin de fichier part de la racine du dépôt | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:62-77`, `minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:275`, `:413-418` |
| Les modules viennent de la découverte, qui en rend toujours au moins un | `minos-engine/src/main/java/com/minos/discovery/ProjectDiscoveryService.java:83-85` |
| « Snapshot sans module » se juge déjà sur les symboles | `minos-engine/src/main/java/com/minos/query/ModuleFilterGuard.java:35-39` |

## Écarts

Aucun écart avec un ADR. Trois écarts entre la première version de ce design ou la spec et le code :

- `minos architecture --format json` ne rend pas `incomingModuleCount` ni `outgoingModuleCount` : il rend les arêtes
  (`moduleDependencies`) dont ces nombres sont comptés. `hotspots` les lit dans la même vue ; le test les compare aux arêtes.
- Le câblage est dans `MinosApplication`, comme celui des autres requêtes ; `minos-bootstrap` ne change pas.
- Aucun des deux services n'a de cache : chaque appel relit la découverte, le snapshot et l'historique.

## Exigences couvertes

- analyse-git › L'activité Git est rendue par module d'architecture : D1, D2, D5, D7.
- analyse-git › Les signaux d'activité et de centralité restent séparés : D3.
- analyse-git › L'activité hors de tout module est comptée à part : D4, D5, D6.

## Objectifs et non-objectifs

Objectif : mettre sur une ligne ce qui change et ce dont on dépend. Non-objectif : dire quoi refactorer.

## Responsabilités et frontières des composants

- `minos-application` gagne `ProjectHotspotService`, qui lit le rapport d'activité (`ProjectGitQuery.analyze`) et la vue
  d'architecture, rattache les fichiers aux modules et rend un rapport.
- `ProjectArchitectureViewQuery`, réalisé par `LocalProjectArchitectureQuery`, rend en un seul chargement la vue de
  `minos architecture`, la racine du projet et la présence de modules dans le snapshot. `ProjectArchitectureQuery`, que l'API Java
  et le MCP emploient, ne change pas.
- `minos-cli` : nouvelle commande `HotspotsCommand` ; `MinosApplication` câble le service.
- Le service ne lit ni dépôt ni snapshot lui-même : il compose deux lectures existantes.

## Modèle de domaine et invariants

Non applicable : un record de rapport par module, sans invariant propre.

## Traitements et interactions

Voir la vue de séquence et la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

CLI : `minos hotspots <projet> [--days <1..3650>] [--max-commits <1..10000>] [--max-files <1..10000>] [--format <text|json>]`,
défauts de `git-activity`. Codes : 0, 1, 2. `commitTouches` d'un module est le nombre de couples commit-fichier de la
fenêtre dont le fichier est rattaché à ce module.

JSON : `projectId`, `snapshotId`, `query`, `historyTruncated`, `filesTruncated`, `modules` (liste de `module`,
`relativePath`, `commitTouches`, `changedFileCount`, `lastChangedAt`, `incomingModuleCount`, `outgoingModuleCount`,
`incomingDependencyCount`, `activityNature`, `centralityNature`), `unassigned`, `limitations`.

`module` est le nom du module ; `relativePath` l'identifie. `query` porte `since`, `maxCommits` et `maxFiles`. `lastChangedAt` est nul
pour un module sans changement. Le texte rend les mêmes faits, plus une note sur le sens de l'activité.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

- Le dépôt est ouvert par l'ouverture de confiance existante ; aucun appel JGit n'est ajouté.
- La requête d'activité ne demande pas les e-mails ; le rapport ne rend ni nom ni e-mail.
- Chemins de modules et de fichiers : relatifs, rendus échappés en texte (`TerminalText`).

## Erreurs et reprise

Projet sans dépôt Git, dépôt refusé ou sans snapshot actif : messages existants des deux lectures, code 1. L'architecture est lue
d'abord : un projet sans snapshot n'ouvre pas son dépôt.

## Observabilité

Non applicable.

## Performance et mesure

Coût : une analyse d'activité bornée par `--max-commits` et une vue d'architecture. Rattachement linéaire en fichiers × profondeur de chemin ; non mesuré.

## Compatibilité, migration et retour arrière

Additif. Retour arrière : retirer la commande.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles lectures existantes sont composées ? | Analyse Git, Intelligence de code, Surfaces et contrats | analyse-git › L'activité Git est rendue par module d'architecture | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre les deux signaux sont-ils lus ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | À quel module un fichier est-il rattaché ? | Intelligence de code | analyse-git › L'activité hors de tout module est comptée à part | même dossier |
| Domaine | classDiagram (UML) | Non applicable : un record de rapport sans invariant |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun acteur ni cas nouveau hors celui de la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Quelles lectures existantes sont composées ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : analyse-git › L'activité Git est rendue par module d'architecture

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-cli"]
    cmd["hotspots (cible)"]
  end
  subgraph application["minos-application"]
    svc["ProjectHotspotService (cible)"]
    gitq["ProjectGitQuery"]
    arch["LocalProjectArchitectureQuery"]
  end
  cmd -.-> svc
  svc -.-> gitq
  svc -.-> arch
```

### Dans quel ordre les deux signaux sont-ils lus ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor U as Développeur
  participant C as hotspots
  participant S as ProjectHotspotService
  participant A as LocalProjectArchitectureQuery
  participant G as ProjectGitQuery
  U->>C: projet, fenêtre
  alt option hors bornes
    C-->>U: erreur d'usage, code 2
  else
    C->>S: croiser
    S->>A: modules et centralité du snapshot actif
    A-->>S: racine, modules, centralité, limitations
    S->>G: analyze(racine, fenêtre, sans e-mails)
    G-->>S: fichiers actifs, limitations
    S-->>C: lignes par module, unassigned, limitations
    C-->>U: texte ou JSON
  end
```

### À quel module un fichier est-il rattaché ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › L'activité hors de tout module est comptée à part

```mermaid
flowchart TD
  f(["Fichier actif, chemin depuis la racine du dépôt"]) --> s{"Un symbole du snapshot porte-t-il un module ?"}
  s -->|"non"| u["Compté dans unassigned"]
  s -->|"oui"| p{"Le fichier est-il sous la racine du projet ?"}
  p -->|"non"| u
  p -->|"oui, préfixe du projet retiré"| c{"Un chemin de module est-il un préfixe de répertoires du fichier ?"}
  c -->|"aucun"| u
  c -->|"un ou plusieurs"| l["Module de plus long chemin"]
  l --> m["Compté dans ce module"]
```

Le préfixe est comparé segment par segment : `core` n'est pas un préfixe de `core-utils/a.ts`.

## Décisions

### D1 — Recompter par fichier, pas réutiliser les zones

[Proposition] Les zones ont une profondeur fixe qui ne coïncide pas avec les modules ; le rapport par fichier permet un
rattachement exact.

### D2 — Plus long préfixe de répertoires

[Proposition] Règle déterministe pour les modules imbriqués. Un module de chemin vide (racine) reçoit ce qu'aucun autre
ne prend ; sans un tel module, le reste va dans `unassigned`.

### D3 — Aucun score

[Décision de conception] Combiner les deux nombres demanderait une pondération sans source. La sortie trie par activité
et montre la centralité ; le lecteur juge.

### D4 — `unassigned` conserve la somme

[Proposition] Le total reste vérifiable : rien ne disparaît entre le rapport Git et le rapport par module.

### D5 — Le préfixe du projet est retiré des chemins Git

[Décision de conception] Un chemin de `FileActivity` part de la racine du dépôt, celui d'un module de la racine du projet. Sans
conversion, un projet sous-répertoire de son dépôt recevrait les fichiers d'un autre ou aucun, en silence. Le préfixe se calcule
entre la racine réelle du projet et `RepositoryView.workTree`. Un fichier du dépôt hors du projet va dans `unassigned`, même si le
projet a un module racine : l'exigence demande que la somme égale celle de la fenêtre, et l'écarter la romprait.
`REPOSITORY_ABOVE_PROJECT_ROOT`, déjà rendue par le rapport Git, le signale. Un dossier de travail qui ne contient pas le projet
laisse toute l'activité dans `unassigned`.

### D6 — Un snapshot sans module est celui dont aucun symbole ne porte de module

[Décision de conception — conséquence à confirmer par le propriétaire] La spec ne dit pas à quoi se reconnaît un snapshot sans
module. La découverte rend toujours au moins un module : la seule définition atteignable est celle du filtre par module, que
`architecture-check` emploie déjà. Un index importé rend donc une liste vide et `NO_MODULE_IN_SNAPSHOT`, alors que `minos architecture`
en rend un graphe. La sortie n'affirme rien de faux : l'activité est entière dans `unassigned`. La commande ne refuse pas, puisque
le scénario demande un rapport.

### D7 — Les chemins de l'historique restent ceux du rapport Git

[Décision de conception] Une suppression compte à l'ancien chemin, un renommage au nouveau, et les commits antérieurs au renommage à
l'ancien. Suivre un fichier à travers ses noms serait un fait nouveau, que le rapport ne porte pas. La documentation le dit.

## Qualification des capacités

Qualifiée pour un projet dont le snapshot porte des modules et dont le dépôt est lisible par l'ouverture de confiance. Partielle : `--max-files` peut tronquer la liste des fichiers actifs, ce que `filesTruncated` déclare ; les compteurs par module sont alors des minorants. `--max-commits` a le même effet, déclaré par `historyTruncated` ; un commit trop grand pour être lu en entier est déclaré par `DIFF_SCAN_TRUNCATED` seulement, comme pour `git-activity`.

## Risques et compromis

- [Risque] Lu comme un classement d'importance → limitation rendue, aucun score.
- [Risque] Fichiers tronqués par `--max-files` → compteurs minorants, déclarés.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-bootstrap,minos-app -am test` ; `python scripts/quality/check-remote-distributed-consistency.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/multi-repo-git.md`, `product-facts.md` (généré), dossier `analyse-git.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › L'activité Git est rendue par module d'architecture | Deux modules, un seul actif | D1, D2, D5, activité | 1.1, 1.2, 2.1 | `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theCentralityIsThatOfTheArchitectureView`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aProjectBelowTheRootOfItsRepositoryKeepsItsModules`, `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theMostChangedModuleComesFirstWithItsCentrality` |
| idem | Modules imbriqués | D2 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aFileBelongsToTheDeepestModuleThatContainsIt` |
| idem | Préfixe de nom, pas de répertoire | D2 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aSharedNamePrefixIsNotADirectory` |
| idem | Fenêtre bornée | séquence | 2.1 | `minos-cli/src/test/java/com/minos/cli/command/HotspotsCommandTest.java#theWindowGoesFromOneDayToTenYears`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliHotspotsOutputsAreUnchanged` |
| analyse-git › Les signaux d'activité et de centralité restent séparés | Aucun score combiné | D3 | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aLineHasNoCombinedScore`, `minos-application/src/test/java/com/minos/output/HotspotResultRendererTest.java#theJsonCarriesBothSignalsWithTheirNature`, `minos-application/src/test/java/com/minos/output/HotspotResultRendererTest.java#theTextKeepsTheSignalsApartAndSaysWhatTheActivityIsNot`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity` |
| idem | Historique tronqué déclaré | D4 | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theTruncationsAreThoseOfTheActivityReport`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aTruncatedReportSaysSoAndKeepsItsOwnSum` |
| idem | Aucune identité d'auteur | séquence | 1.1, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#theAddressesOfTheAuthorsAreNeverAskedFor`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theAuthorIsNamedInNoFormat` |
| analyse-git › L'activité hors de tout module est comptée à part | Fichier à la racine | D4, activité | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aFileOutsideEveryModuleIsCountedApartAndTheSumIsKept`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity` |
| idem | Snapshot sans module | D6 | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aSnapshotThatRecordsNoModuleLeavesTheWholeActivityUnassigned`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#anIndexWhoseSymbolsRecordNoModuleGivesNoModule` |
| idem | Somme conservée | D4, D5, D7 | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/application/ProjectHotspotServiceTest.java#aFileOutsideEveryModuleIsCountedApartAndTheSumIsKept`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#aRenameAndADeletionCountWhereTheGitReportPutsThem` |

## Questions ouvertes

- Non bloquante : rendre une liste vide pour un index importé, dont les symboles ne portent pas de module (D6). Recommandation : la
  garder, et faire porter le module aux symboles par l'import dans un changement à part, comme pour `architecture-check`.
