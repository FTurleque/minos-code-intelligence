# Design

**Profil :** complet. Le changement ajoute une commande publique et un type d'erreur.

## Contexte

Motivation : `proposal.md`. Le rapport ne calcule rien de nouveau : il assemble des faits existants en gardant leurs limites.

## État vérifié au HEAD

Relu au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Une vue unique porte la racine, la présence de modules, l'aperçu et le graphe de dépendances | `minos-application/src/main/java/com/minos/architecture/ArchitectureProjectView.java:13`, `ArchitectureIntelligenceView.java:17-22` |
| Le vérificateur de règles prend un aperçu et un graphe, pas un projet | `minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java:25` |
| Les cycles se cherchent sans règle : `new ArchitectureRules(List.of(), true)` est valide | `minos-application/src/main/java/com/minos/architecture/ArchitectureRules.java:12` |
| `hotspots` lit déjà cette vue, puis l'activité Git | `minos-application/src/main/java/com/minos/application/ProjectHotspotService.java:32`, méthode `analyzeHotspots` |
| Sans module, `hotspots` répond et `architecture-check` refuse | `ProjectHotspotService.java:130` ; `minos-application/src/main/java/com/minos/architecture/LocalProjectArchitectureQuery.java:78` |
| « Hors Git » est une `IllegalArgumentException` sans type propre | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:73` |
| Un dépôt au propriétaire différent est refusé par une `IOException` | `TrustedRepositoryOpening.java:130-133` |
| La fraîcheur lit tout l'arbre, puis se réutilise 5 secondes | `minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java:43`, `REUSE_DELAY` |
| Coût annoncé de cette lecture : 4 à 26 s sous Windows pour 4 400 fichiers, moins de 2 s sous Linux | `docs/user/mcp.md`, « Coût » |

Non mesuré : durée totale de la commande.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Une même absence de module est une réponse dans une commande et un refus dans l'autre | `ProjectHotspotService.java:130` | `LocalProjectArchitectureQuery.java:78` | Conservé : le rapport la déclare par section |
| « Hors Git » ne se distingue d'une autre erreur d'argument que par son texte | `TrustedRepositoryOpening.java:73` | exigence de raison stable | D4 |

## Exigences couvertes

| Exigence | Section |
|---|---|
| program-graph-et-architecture › La santé d'un dépôt réunit cycles, règles et activité sans score | D1, D2, D3, D5 |
| program-graph-et-architecture › Une section de santé indisponible est déclarée sans faire échouer le rapport | D4 |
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
| `activity` | `days`, `historyTruncated`, `filesTruncated`, `moduleCount`, `modules` (10 au plus), `unassigned` |
| `freshness` | disponible : `snapshotId`, `stale`, `addedCount`, `modifiedCount`, `removedCount` ; indisponible : `NOT_REQUESTED`, `SNAPSHOT_CHANGED` ou la raison de fraîcheur inconnue |
| Codes | 0 rapport rendu ; 1 échec ou règles invalides ; 2 usage |

Compatibilité : additive. Contrat exécutable : golden `cli-health` de `minos-app`.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Une seule vue d'architecture sert trois faits : ils ne peuvent pas venir de deux snapshots. Pour la fraîcheur, l'identifiant rendu est comparé à celui de la vue (D6).

## Sécurité et isolation

Le dépôt passe par l'ouverture Git contrôlée existante ; un refus de propriété reste un refus et ne rend aucune donnée. Aucun auteur n'est demandé. Chemins de modules et noms passent par `TerminalText` ou `DeterministicJson`.

## Erreurs et cas limites

| Cas | Comportement |
|---|---|
| Aucun module | `architecture` indisponible ; règles non évaluées ; activité rendue hors module |
| Hors Git | `activity` indisponible, `NOT_A_GIT_REPOSITORY` |
| Dépôt au format SHA-256 (`UnsupportedObjectFormatException` de `refuser-un-depot-git-au-format-sha-256`) | `activity` indisponible, `GIT_ACTIVITY_REFUSED` |
| Autre échec de lecture Git | `activity` indisponible, `GIT_ACTIVITY_REFUSED`, cause dans la trace privée |
| Règles invalides ou module inconnu | Code 1, aucune section |
| Projet inconnu, sans snapshot, mémoire insuffisante, stockage en échec | Code 1, message existant |

## Observabilité et diagnostic

La cause d'un refus Git suit la trace privée existante de la CLI ; le rapport ne rend que la raison.

## Performance et volumétrie

Un chargement du snapshot, une découverte et une lecture d'historique bornée, donc le coût de `hotspots`. `--freshness` ajoute la lecture de l'arbre et n'est jamais implicite. Aucun seuil n'a de source.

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
      alt sN différent de s3
        S->>S: fraîcheur indisponible, SNAPSHOT_CHANGED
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

[Proposition] `NotAGitRepositoryException`, sous-type d'`IllegalArgumentException` dans `com.minos.domain.git`, lancé au même endroit avec le même message : les surfaces existantes ne changent pas. Écarté : reconnaître le texte du message. Toute autre erreur levée par la lecture Git donne `GIT_ACTIVITY_REFUSED`.

### D5 — Dix modules

[Proposition] « En une page » borne la liste ; `moduleCount` donne le total et `hotspots` la liste entière. Un module sans commit dans la fenêtre n'est pas listé. Si la page texte dépasse 50 lignes sur les projets de 2.5, la borne est de cinq modules.

### D6 — Fraîcheur à la demande

[Proposition] Elle peut coûter plusieurs secondes sous Windows. Le service de fraîcheur est inchangé.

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

`./mvnw -B -ntp -pl minos-domain,minos-integration-git,minos-application,minos-cli,minos-app -am test`, puis `run_gates.py` complet.

## Documentation durable à mettre à jour

`docs/architecture/diagrams/capacites/program-graph-et-architecture.md` (quatre vues), `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/user/release-notes/unreleased.md`, `product-facts.md`, `ROADMAP.md`.

## Traçabilité

| Exigence | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| La santé d'un dépôt réunit cycles, règles et activité sans score | cinq scénarios | D1 à D3, D5, composants | 1.3, 1.4, 2.1, 2.2 | À écrire : service, commande, golden |
| Une section de santé indisponible est déclarée sans faire échouer le rapport | cinq scénarios | D4, séquence, domaine | 1.1 à 1.4, 2.1 | À écrire : Git, service, commande |
| Les sections de santé portent sur le même snapshot | trois scénarios | D1, D6, séquence | 1.3, 1.4 | À écrire : service |

## Questions ouvertes

Aucune.
