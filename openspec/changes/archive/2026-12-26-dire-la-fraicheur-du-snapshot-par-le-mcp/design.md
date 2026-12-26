**Profil :** complet — un outil MCP est ajouté, avec une lecture de l'arbre du projet.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Indexation » en lecture (empreintes de `minos-engine`),
« Surfaces et contrats » (`minos-mcp`), composition dans `minos-bootstrap`.

## État vérifié au HEAD

[Existant vérifié] au commit `ed66e9512`, avant toute modification de code du change : catalogue de 33 outils.

| Fait | Preuve |
|---|---|
| Le plan capture l'empreinte courante avant la découverte, puis charge la référence | `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:444-452` |
| Une référence illisible devient un diagnostic et un plan complet | même fichier, `:453-461` |
| Le plan négocie ensuite les providers | même fichier, `:462-470` |
| `capture` parcourt la racine et hache chaque fichier (SHA-256 et taille) | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:60-61`, `:298-330` |
| `ProjectChangeSet` porte les fichiers ajoutés et modifiés et le changement de définition de build | `minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:14-22` |
| Un mémo par projet et snapshot, à délai monotone et 64 entrées au plus, existe déjà | `minos-application/src/main/java/com/minos/program/analysis/SourceStateKeyMemo.java:14-24` |
| Une référence d'empreinte nomme son snapshot, et la référence active n'est promue qu'après une indexation sur un arbre stable | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintSnapshot.java:14-18`, `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:349` |
| Les lectures d'état du MCP ne prennent aucun bail | spec `surfaces-publiques`, « Le statut MCP n'a aucun effet de bord » |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le mot « fraîcheur » n'a de réponse que pour l'index sémantique | `minos_semantic_index_status` (`STALE`) | snapshot structuré : aucun signal | Ce changement |

## Exigences couvertes

- surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation : D1, D2.
- surfaces-publiques › La lecture de fraîcheur n'écrit rien et n'interroge aucun provider : D2.
- surfaces-publiques › Une fraîcheur réutilisée est déclarée : D3.

## Objectifs et non-objectifs

Objectif : un signal explicite « l'index est en retard sur le disque ». Non-objectifs : réparer ce retard, ou le mesurer à chaque appel d'un autre outil.

## Responsabilités et frontières des composants

- `minos-application` gagne un service de fraîcheur, `SnapshotFreshnessService` : il résout le projet, lit l'identifiant du snapshot actif, charge
  la référence d'empreinte, capture l'empreinte courante et rend le jeu de changements. Il ne connaît ni registre
  d'indexeurs ni runtime.
- Le mémo à délai reprend dans le service les règles de `SourceStateKeyMemo` (délai monotone, une entrée par projet,
  64 au plus, une lecture partagée), sur `WeightedLruCache`. Son poids est plafonné à
  2 Mio, ou à la part « Travail des requêtes » du tas si elle est plus petite (DATA-0085, point 19) : un résultat gardé
  5 secondes sert des requêtes, et la somme des parts ne change pas. `SourceStateKeyMemo` ne change pas : la politique de
  frontières et une spécification le nomment.
- `minos-bootstrap` ne change pas : il fournit déjà les ports, et la façade `MinosApplication` construit le service comme
  ses autres requêtes. `minos-mcp` l'expose.

## Modèle de domaine et invariants

`SnapshotFreshness` est une interface scellée à deux formes : `Compared` et `Unknown`. Un état inconnu n'a pas de compteur,
donc aucun rendu ne peut le confondre avec un arbre inchangé.

## Traitements et interactions

Voir la vue de séquence et la vue d'états.

## États et transitions

Trois valeurs rendues, sans transition gérée par MINOS : voir la vue d'états, qui dit ce qui fait passer de l'une à l'autre.

## Contrats d'interface

Outil MCP `minos_snapshot_freshness`. Arguments : `project` (requis), `limit` (1 à 1000, défaut 100). Réponse :
`state`, `snapshotId`, `addedCount`, `modifiedCount`, `removedCount`, `buildDefinitionChanged`, `changedFiles`,
`truncated`, `limitations` ; ou `state:UNKNOWN` et `reason` parmi `NO_ACTIVE_SNAPSHOT`, `NO_FINGERPRINT_BASELINE`,
`FINGERPRINT_BASELINE_UNREADABLE`, `PROJECT_ROOT_UNAVAILABLE`. Chemins relatifs à la racine, séparateur `/`, les trois genres mêlés et triés. `buildDefinitionChanged` n'est vrai que si un fichier a changé : une référence gardée sous une ancienne politique de descripteurs a une autre empreinte de build pour les mêmes fichiers.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Aucun bail. Le mémo est indexé par projet et snapshot : une publication concurrente change la clé. Deux appels simultanés hors délai ne lisent l'arbre qu'une fois (verrou par projet, comme `SourceStateKeyMemo`). Le délai part de la fin de la lecture : voir D3.

## Sécurité et isolation

- L'arbre du projet est une donnée hostile : la capture d'empreinte existante ne suit pas les liens hors racine et
  respecte les règles d'exclusion (`ProjectIgnoreRules`) ; aucun fichier n'est exécuté ni interprété.
- Les chemins rendus sont relatifs ; un nom de fichier est une chaîne JSON échappée.
- Aucune écriture : le service ne reçoit que des ports de lecture.

## Erreurs et reprise

Racine indisponible, référence absente ou illisible : `UNKNOWN` avec raison, jamais une erreur d'outil. Échec d'entrée-sortie pendant le parcours : voie opaque avec référence.

## Observabilité

Non applicable.

## Performance et mesure

Coût : une empreinte complète de l'arbre par projet et par délai. Aucun seuil n'est fixé ici.

Mesuré le 26 décembre 2026 sur le corpus source de `benchmarks/scalability` : la copie du dépôt que préparent les deux
premières étapes de `prepare-corpus.ps1` (`git archive` au commit `ed66e9512`, sans `fixtures`, `minos-intellij`, `mvnw`,
`mvnw.cmd` ni `.mvn`), soit 4 098 fichiers et 53 350 381 octets dans l'empreinte. Machine : AMD Ryzen 7 5700G, 48 Go,
Windows 10 Pro 19045, antivirus temps réel actif, poste en usage. Tas : `-Xmx4g`.

| Hôte | Première capture | Captures suivantes (min / médiane / max) | Capture et comparaison |
|---|---|---|---|
| Windows, NTFS, Java 21.0.12.1 | 38,7 s | 37,2 / 50,4 / 64,3 s (4 captures) | 72,1 s |
| Ubuntu sous WSL 2, ext4, Java 21.0.13.1 | 1,3 s | 0,47 / 0,54 / 0,57 s (4 captures) | 0,69 s |

Commande : `java -Xmx4g -cp <classes de minos-engine et de minos-domain> MeasureCapture.java <corpus> 0 4` (`1 4` sous
Linux). `MeasureCapture` est un programme jetable, non versionné : il appelle `new ProjectFingerprintService().capture(racine)`
en boucle, puis `compare`, et affiche les durées de `System.nanoTime`.

Échelle retenue : le corpus une fois. Les répliques du banc (×5 et au-delà) n'ont pas été mesurées : à ce rythme, une seule
capture ×5 prendrait plusieurs minutes sous Windows. L'écart entre les deux systèmes ne vient pas du hachage ; des relevés de
pile pendant la mesure Windows montrent le temps dans `ConfinedFileOpener.verifyAncestorChain`, qui résout chaque répertoire
parent pour chaque fichier. L'indexation paie le même coût avant et après chaque exécution.

## Compatibilité, migration et retour arrière

Additif. Retour arrière : retirer l'outil.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quels ports le service de fraîcheur lit-il, et lesquels n'a-t-il pas ? | Indexation, Surfaces et contrats | surfaces-publiques › La lecture de fraîcheur n'écrit rien et n'interroge aucun provider | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Quand l'arbre est-il lu, et quand le résultat est-il réutilisé ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : les décisions sont dans la séquence et la vue d'états |  |  |  |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau |  |  |  |
| États | stateDiagram-v2 (UML) | Qu'est-ce qui fait passer un snapshot de FRESH à STALE ou UNKNOWN ? | Indexation | surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation | même dossier |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Quels ports le service de fraîcheur lit-il, et lesquels n'a-t-il pas ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : surfaces-publiques › La lecture de fraîcheur n'écrit rien et n'interroge aucun provider

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-mcp"]
    tool["minos_snapshot_freshness (cible)"]
  end
  subgraph application["minos-application"]
    fresh["service de fraîcheur (cible)"]
    plan["ProjectIndexingUseCase : plan à blanc"]
  end
  subgraph moteur["Indexation : minos-engine"]
    active["CodeKnowledgeSnapshotStore : identifiant actif"]
    capture["ProjectFingerprintService"]
    baseline["ProjectFingerprintSnapshotStore"]
    registry["IndexerRegistry"]
  end
  tool -.->|"cible"| fresh
  fresh -.-> active
  fresh -.-> capture
  fresh -.-> baseline
  plan --> capture
  plan --> baseline
  plan --> registry
```

Le plan à blanc et le service de fraîcheur lisent la même référence et la même empreinte ; seul le plan touche au registre d'indexeurs.

### Quand l'arbre est-il lu, et quand le résultat est-il réutilisé ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as minos_snapshot_freshness
  participant F as service de fraîcheur
  participant B as référence d'empreinte
  participant C as ProjectFingerprintService
  A->>T: project
  T->>F: fraîcheur(projet)
  alt résultat mémorisé pour ce snapshot, dans le délai
    F-->>T: résultat mémorisé
  else à calculer
    F->>B: loadActive
    alt référence absente, d'un autre snapshot ou illisible, ou racine absente
      B-->>F: vide ou échec
      F-->>T: UNKNOWN, raison
    else référence lue
      F->>C: capture(racine)
      C-->>F: empreinte courante
      F-->>T: FRESH ou STALE, compteurs, échantillon
    end
  end
  T-->>A: résultat, limitation de délai
```

### Qu'est-ce qui fait passer un snapshot de FRESH à STALE ou UNKNOWN ?

Type : stateDiagram-v2 (UML, états) · Portée : cible · Exigences : surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation

```mermaid
stateDiagram-v2
  [*] --> UNKNOWN: aucun snapshot actif
  UNKNOWN --> FRESH: indexation réussie sur un arbre stable
  FRESH --> STALE: fichier ajouté, modifié ou supprimé
  STALE --> FRESH: nouvelle indexation, ou modification annulée
  FRESH --> UNKNOWN: import, référence illisible ou racine absente
  STALE --> UNKNOWN: import, référence illisible ou racine absente
```

MINOS ne gère aucune de ces transitions : il les constate. `UNKNOWN` n'est jamais rendu comme `FRESH`.

## Décisions

### D1 — Un outil distinct de `minos_index_status`

[Proposition] Le statut reste une lecture sans parcours de dépôt, ce que deux exigences garantissent. Écarté : une clé
`freshness` dans le statut, qui en ferait une opération coûteuse.

### D2 — Un service qui ne reçoit que des ports de lecture d'empreinte

[Proposition] Réutiliser `ProjectIndexingUseCase.plan` ferait négocier les providers. Le service ne peut pas les
solliciter : il n'a pas le registre.

### D3 — Délai de 5 secondes, déclaré

[Proposition] Même valeur et même forme de limitation que le graphe de programme Java. Sans délai, un agent qui appelle
l'outil avant chaque requête relirait l'arbre à chaque fois.

Le délai se compte depuis la fin de la lecture, comme dans `SourceStateKeyMemo`. Conséquence assumée : quand la lecture
dure plus longtemps que le délai, le premier fichier lu peut être plus vieux que 5 secondes, dès la première réponse. La
limitation `FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO` date donc la fin de la lecture, seul fait vrai. Écarté :
compter depuis le début, qui ne rendrait pas la première réponse plus récente et ferait relire l'arbre à chaque appelant
concurrent d'un grand projet.

### D4 — `UNKNOWN` plutôt qu'une erreur

[Décision de conception] Ne pas savoir est une réponse ; elle ne doit jamais ressembler à `FRESH`.

### D5 — Une référence ne vaut que pour son snapshot

[Décision de conception] Un import, ou une indexation pendant laquelle un fichier change, active un snapshot et garde la
référence précédente. Le service compare `indexSnapshotId` au snapshot actif et rend `NO_FINGERPRINT_BASELINE` s'ils
diffèrent : comparer quand même rendrait un `FRESH` ou un `STALE` qui parle d'un autre snapshot.

## Qualification des capacités

Qualifiée sous Linux et Windows avec le stockage local. Avec PostgreSQL, la référence passe par le même port
`ProjectFingerprintSnapshotStore` ; aucun test de ce changement n'exécute l'outil sur ce backend. Tests du 26 décembre 2026 :

| Hôte | Tests | Résultat |
|---|---|---|
| Ubuntu sous WSL 2, Java 21, copie de l'arbre sur ext4 | `SnapshotFreshnessServiceTest`, `SnapshotFreshnessRendererTest`, `MinosMcpSnapshotFreshnessTest`, `MinosMcpWriteProtectedHomeTest` | 93 exécutés, 0 échec, 0 sauté |
| Windows 10, Java 21 | les mêmes | 93 exécutés, 0 échec, 0 sauté |

Le répertoire de données protégé est un refus d'écriture par ACL sous Windows ; sous Linux, des fichiers en `0400` et une
comparaison de l'état avant et après (`WriteProtectedTree`). Un vrai montage en lecture seule n'est pas testé ici.
Partielle : un snapshot produit pendant qu'un fichier changeait n'a pas de référence et rend `UNKNOWN`.

## Risques et compromis

- [Risque] Empreinte lente sur un grand dépôt, confirmée par la mesure → délai de réutilisation, coût dit dans la description de l'outil et dans `docs/user/mcp.md`, question ouverte.
- [Risque] Un agent lit `FRESH` vieux de quelques secondes → limitation rendue à chaque réponse.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-mcp,minos-app -am test` ; `python scripts/architecture/check-module-boundaries.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/mcp.md`, `docs/user/cli.md` et `docs/user/README.md` (nombre de tools), `docs/user/autonomous-indexing.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `surfaces-publiques.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation | Arbre inchangé ; Fichier modifié ; Fichier ajouté et fichier supprimé | D1, séquence, états | 2.1, 2.2 | `SnapshotFreshnessServiceTest#anUnchangedTreeIsFresh`, `SnapshotFreshnessServiceTest#aModifiedFileIsNamedByItsRelativePath`, `SnapshotFreshnessServiceTest#anAddedAndARemovedFileAreCountedApart`, `MinosMcpSnapshotFreshnessTest#anUnchangedTreeIsFresh`, `MinosMcpSnapshotFreshnessTest#changedFilesAreCountedAndNamedWithoutTheRoot` |
| idem | Échantillon borné ; Référence absente ; Aucun chemin absolu | « Contrats d'interface », D4, D5 | 2.1, 2.2 | `SnapshotFreshnessServiceTest#theSampleIsBoundedAndTheCountsAreNot`, `SnapshotFreshnessServiceTest#aSnapshotWithoutAReferenceIsUnknown`, `SnapshotFreshnessServiceTest#theReferenceOfAnotherSnapshotIsNeverCompared`, `MinosMcpSnapshotFreshnessTest#theLimitCutsTheSampleOnly`, `MinosMcpSnapshotFreshnessTest#aLimitOutsideItsBoundsIsAnArgumentError`, `MinosMcpSnapshotFreshnessTest#anUnknownStateCarriesAReasonAndNoCount`, `MinosMcpSnapshotFreshnessTest#aDamagedReferenceIsDeclaredWithoutItsCause`, `MinosMcpSnapshotFreshnessTest#changedFilesAreCountedAndNamedWithoutTheRoot` |
| surfaces-publiques › La lecture de fraîcheur n'écrit rien et n'interroge aucun provider | les trois scénarios | D2, composants | 2.1, 2.2, 2.4 | `MinosMcpWriteProtectedHomeTest#theFreshnessIsReadOnAWriteProtectedHome`, `MinosMcpSnapshotFreshnessTest#noProviderIsSolicitedAndTheHomeIsLeftUntouched`, `MinosMcpSnapshotFreshnessTest#anIndexingInProgressDoesNotDelayTheAnswer` |
| surfaces-publiques › Une fraîcheur réutilisée est déclarée | les trois scénarios | D3 | 2.3 | `SnapshotFreshnessServiceTest#twoCallsWithinTheDelayReadTheTreeOnce`, `SnapshotFreshnessServiceTest#aCallAfterTheDelayReadsTheTreeAgain`, `SnapshotFreshnessServiceTest#theAnswerOfAnotherSnapshotIsNeverReused`, `SnapshotFreshnessServiceTest#everyAnswerDeclaresTheReuseDelay`, `SnapshotFreshnessServiceTest#concurrentCallersShareOneReadOfTheTree` |

Les tests vivent dans `minos-application` (`SnapshotFreshnessServiceTest`, `SnapshotFreshnessRendererTest`) et `minos-mcp`
(`MinosMcpSnapshotFreshnessTest`, `MinosMcpWriteProtectedHomeTest`). `minos-app` prouve l'outil sur une session STDIO
réelle (`MinosMcpServerIntegrationTest`) et par `mcp-all-tools.golden`, pour un snapshot importé.

## Questions ouvertes

- Non bloquante : la mesure sous Windows (37 à 72 secondes pour 4 098 fichiers) peut dépasser ce qu'un client MCP attend.
  Proposition pour un changement suivant : réduire d'abord le coût par fichier de l'ouverture confinée, sans affaiblir le
  contrôle, ce qui profite aussi à l'indexation ; puis décider si une borne de temps reste utile.
