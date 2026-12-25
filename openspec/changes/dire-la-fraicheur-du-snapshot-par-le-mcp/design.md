**Profil :** complet — un outil MCP est ajouté, avec une lecture de l'arbre du projet.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Indexation » en lecture (empreintes de `minos-engine`),
« Surfaces et contrats » (`minos-mcp`), composition dans `minos-bootstrap`.

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé.

| Fait | Preuve |
|---|---|
| Le plan capture l'empreinte courante avant la découverte, puis charge la référence | `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:444-452` |
| Une référence illisible devient un diagnostic et un plan complet | même fichier, `:453-461` |
| Le plan négocie ensuite les providers | même fichier, `:462-470` |
| `capture` parcourt la racine et hache chaque fichier (SHA-256 et taille) | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:60-61`, `:304-319` |
| `ProjectChangeSet` porte les fichiers ajoutés et modifiés et le changement de définition de build | `minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:14-22` |
| Un mémo par projet et snapshot, à délai monotone et 64 entrées au plus, existe déjà | `minos-application/src/main/java/com/minos/program/analysis/SourceStateKeyMemo.java:14-24` |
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

- `minos-application` gagne un service de fraîcheur : il résout le projet, lit l'identifiant du snapshot actif, charge
  la référence d'empreinte, capture l'empreinte courante et rend le jeu de changements. Il ne connaît ni registre
  d'indexeurs ni runtime.
- Le mémo à délai est celui de `SourceStateKeyMemo`, généralisé ou repris à l'identique dans le service.
- `minos-bootstrap` câble le service ; `minos-mcp` l'expose.

## Modèle de domaine et invariants

Non applicable.

## Traitements et interactions

Voir la vue de séquence et la vue d'états.

## États et transitions

Trois valeurs rendues, sans transition gérée par MINOS : voir la vue d'états, qui dit ce qui fait passer de l'une à l'autre.

## Contrats d'interface

Outil MCP `minos_snapshot_freshness`. Arguments : `project` (requis), `limit` (1 à 1000, défaut 100). Réponse :
`state`, `snapshotId`, `addedCount`, `modifiedCount`, `removedCount`, `buildDefinitionChanged`, `changedFiles`,
`truncated`, `limitations` ; ou `state:UNKNOWN` et `reason` parmi `NO_ACTIVE_SNAPSHOT`, `NO_FINGERPRINT_BASELINE`,
`FINGERPRINT_BASELINE_UNREADABLE`, `PROJECT_ROOT_UNAVAILABLE`. Chemins relatifs à la racine, séparateur `/`.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Aucun bail. Le mémo est indexé par projet et snapshot : une publication concurrente change la clé. Deux appels simultanés hors délai ne lisent l'arbre qu'une fois (verrou par projet, comme `SourceStateKeyMemo`).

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

Coût : une empreinte complète de l'arbre par projet et par délai. Mesure demandée en tâche 1.1 sur le corpus de `benchmarks/scalability` ; aucun seuil fixé ici.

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
    capture["ProjectFingerprintService"]
    baseline["ProjectFingerprintSnapshotStore"]
    registry["IndexerRegistry"]
  end
  tool -.->|"cible"| fresh
  fresh -.-> capture
  fresh -.-> baseline
  plan --> capture
  plan --> baseline
  plan --> registry
```

Le plan à blanc et le service de fraîcheur lisent les deux mêmes ports ; seul le plan touche au registre d'indexeurs.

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
    alt référence absente ou illisible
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
  FRESH --> UNKNOWN: référence d'empreinte illisible ou racine indisponible
  STALE --> UNKNOWN: référence d'empreinte illisible ou racine indisponible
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

### D4 — `UNKNOWN` plutôt qu'une erreur

[Décision de conception] Ne pas savoir est une réponse ; elle ne doit jamais ressembler à `FRESH`.

## Qualification des capacités

Qualifiée sur les deux systèmes et les deux backends de stockage (la référence passe par `ProjectFingerprintSnapshotStore`). Partielle : un snapshot produit pendant qu'un fichier changeait n'a pas de référence et rend `UNKNOWN`.

## Risques et compromis

- [Risque] Empreinte lente sur un grand dépôt → délai de réutilisation, mesure en tâche 1.1, question ouverte.
- [Risque] Un agent lit `FRESH` vieux de quelques secondes → limitation rendue à chaque réponse.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-mcp,minos-app -am test` ; `python scripts/architecture/check-module-boundaries.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/mcp.md`, `docs/user/autonomous-indexing.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `surfaces-publiques.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation | Arbre inchangé ; Fichier modifié ; Fichier ajouté et fichier supprimé | D1, séquence, états | 2.1, 2.2 | à écrire |
| idem | Échantillon borné ; Référence absente ; Aucun chemin absolu | « Contrats d'interface », D4 | 2.1, 2.2 | à écrire |
| surfaces-publiques › La lecture de fraîcheur n'écrit rien et n'interroge aucun provider | les trois scénarios | D2, composants | 2.1, 2.2 | à écrire |
| surfaces-publiques › Une fraîcheur réutilisée est déclarée | les trois scénarios | D3 | 2.3 | à écrire |

## Questions ouvertes

- Non bloquante : temps de l'empreinte sur le corpus du banc de scalabilité ; si elle dépasse ce qu'un client MCP attend, proposer une borne de temps dans un changement suivant.
