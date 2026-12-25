**Profil :** complet — une commande CLI est ajoutée, avec un format de fichier lu.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Intelligence de code » (`minos-application`, package
`architecture`) et « Surfaces et contrats » (`minos-cli`).

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé.

| Fait | Preuve |
|---|---|
| Le graphe rend ses arêtes, ses comptes (dont les dépendances non rattachées) et ses limitations | `minos-application/src/main/java/com/minos/architecture/ArchitectureDependencyGraph.java:17-27` |
| Une arête porte modules source et cible, un compte et un échantillon d'identifiants | `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleDependency.java:16-23` |
| Un module a un identifiant, un nom et un chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureModule.java:14-17` |
| L'identifiant d'un module se déduit du projet et du chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureTopologyService.java:162` |
| `minos architecture` rend et sort toujours 0 | `minos-cli/src/main/java/com/minos/cli/command/ArchitectureCommand.java:38-41` |
| Un snapshot sans module est déjà refusé explicitement par le filtre | spec `program-graph-et-architecture`, « Le filtre par module refuse explicitement un snapshot sans module » |
| La CLI lit déjà un fichier désigné par l'opérateur | `docs/user/cli.md` : `runtime import --file`, `import-scip --file` |

## Écarts

Aucun écart constaté entre code, spec, ADR et documentation sur ce périmètre.

## Exigences couvertes

- program-graph-et-architecture › Une dépendance interdite entre modules est rapportée comme violation : D1, D3.
- program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande : D4.
- program-graph-et-architecture › Un fichier de règles d'architecture invalide est refusé avant toute analyse : D2.
- program-graph-et-architecture › Une vérification sans violation ne prouve pas la conformité : D5.

## Objectifs et non-objectifs

Objectif : un verdict exploitable par un script sur des règles simples de modules. Non-objectif : un langage de règles général.

## Responsabilités et frontières des composants

- `minos-application` (package `architecture`) gagne un vérificateur : il reçoit le graphe déjà calculé par
  `ArchitectureDependencyService` et des règles validées, et rend un rapport. La détection de cycle vit dans ce package.
- La lecture et la validation du fichier de règles vivent dans `minos-application` (l'analyse JSON est à calquer sur celle
  de l'import d'observations, `RuntimeObservationEnvelopeCodec`, ce que la tâche 1.3 confirme en lisant ce code) ; `minos-cli` ne fait que désigner le fichier.
- `minos-cli` : nouvelle commande, enregistrée comme les autres.

## Modèle de domaine et invariants

Voir le classDiagram : règles, violation, rapport.

## Traitements et interactions

Voir la vue de séquence.

## États et transitions

Non applicable.

## Contrats d'interface

CLI : `minos architecture-check <projet> --rules <fichier> [--format <text|json>]`. Codes : 0 aucune violation
observée, 1 violation ou erreur d'exécution (règles invalides comprises), 2 erreur d'usage. Le JSON distingue les deux
causes du code 1 : un rapport porte `verdict`, une erreur n'en porte pas.

Fichier de règles :

```json
{"version":1,
 "forbidden":[{"from":"packages/api","to":"packages/db"}],
 "acyclic":true}
```

`from` et `to` désignent un module par son chemin relatif, tel que rendu par `minos architecture --format json`.

Rapport JSON : `projectId`, `snapshotId`, `rulesChecked`, `violations` (`type`, `modules`, `dependencyCount`,
`sampleDependencyIds`), `unassignedDependencyCount`, `limitations`, `verdict` (`VIOLATIONS` ou `NO_VIOLATION_OBSERVED`).

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

- Le fichier de règles est désigné par l'opérateur sur la ligne de commande : il est de confiance pour son contenu, mais
  lu par les primitives de lecture bornée (taille plafonnée, pas d'exécution).
- Aucune règle n'est lue dans le dépôt analysé, qui pourrait sinon déclarer que tout lui est permis.
- Les erreurs ne recopient pas le chemin absolu du fichier ; les noms de modules viennent du snapshot et sont rendus
  échappés (texte : règle de `TerminalText`).

## Erreurs et reprise

Voir la troisième exigence. Une erreur de règles ne rend aucun rapport partiel.

## Observabilité

Non applicable.

## Performance et mesure

Composantes fortement connexes en temps linéaire sur le graphe de modules (quelques dizaines à quelques milliers d'arêtes) ; non mesuré.

## Compatibilité, migration et retour arrière

Additif. Le format des règles est versionné : une version inconnue est refusée. Retour arrière : retirer la commande.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui calcule le graphe, qui le juge ? | Intelligence de code, Surfaces et contrats | les quatre exigences | `docs/architecture/diagrams/capacites/program-graph-et-architecture.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre règles et graphe sont-ils lus, et où tombent les refus ? | les mêmes | program-graph-et-architecture › Un fichier de règles d'architecture invalide est refusé avant toute analyse | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : les décisions sont dans la séquence |  |  |  |
| Domaine | classDiagram (UML) | Quels objets portent règles, violations et verdict ? | Intelligence de code | les quatre exigences | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas, montré par la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Qui calcule le graphe, qui le juge ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les quatre exigences du delta

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-cli"]
    arch["ArchitectureCommand"]
    check["architecture-check (cible)"]
  end
  subgraph application["Intelligence de code : minos-application, package architecture"]
    dep["ArchitectureDependencyService"]
    rules["lecture et validation des règles (cible)"]
    verifier["vérificateur : interdits et cycles (cible)"]
  end
  arch --> dep
  check -.-> rules
  check -.-> verifier
  verifier -.-> dep
```

Le vérificateur ne recalcule rien : il juge le graphe que `minos architecture` rend déjà.

### Dans quel ordre règles et graphe sont-ils lus, et où tombent les refus ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : program-graph-et-architecture › Un fichier de règles d'architecture invalide est refusé avant toute analyse

```mermaid
sequenceDiagram
  autonumber
  actor U as Opérateur ou script
  participant C as architecture-check
  participant R as lecture des règles
  participant D as ArchitectureDependencyService
  participant V as vérificateur
  U->>C: projet, --rules fichier
  alt --rules absent
    C-->>U: erreur d'usage, code 2
  else
    C->>R: lire et valider la forme
    alt fichier illisible, mal formé, version ou clé inconnue
      R-->>C: défaut nommé
      C-->>U: erreur, code 1, sans rapport
    else forme valide
      C->>D: graphe du snapshot actif
      D-->>C: modules, arêtes, limitations
      C->>V: règles, graphe
      alt module de règle absent du graphe
        V-->>C: module nommé
        C-->>U: erreur, code 1, sans rapport
      else
        V-->>C: violations, verdict
        C-->>U: rapport, code 0 ou 1
      end
    end
  end
```

### Quels objets portent règles, violations et verdict ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : les quatre exigences du delta

```mermaid
classDiagram
  class ArchitectureRules {
    <<record, cible>>
    +int version
    +boolean acyclic
  }
  class ForbiddenDependency {
    <<record, cible>>
    +String fromModule
    +String toModule
  }
  class ArchitectureViolation {
    <<record, cible>>
    +ViolationType type
    +List~String~ modules
    +int dependencyCount
  }
  class ArchitectureCheckReport {
    <<record, cible>>
    +int rulesChecked
    +Verdict verdict
    +List~String~ limitations
  }
  class ArchitectureDependencyGraph
  ArchitectureRules "1" *-- "0..*" ForbiddenDependency
  ArchitectureCheckReport "1" *-- "0..*" ArchitectureViolation
  ArchitectureCheckReport ..> ArchitectureDependencyGraph : juge
```

Les noms sont proposés. `ArchitectureDependencyGraph` existe et n'est pas modifié.

## Décisions

### D1 — Une commande distincte de `architecture`

[Proposition] `minos architecture` garde son analyse d'options et son code 0. Écarté : une option `--check`, qui ferait
dépendre le code de sortie d'une commande de rendu.

### D2 — Règles en JSON, version 1, clés fermées

[Proposition — à confirmer par le propriétaire] JSON est déjà lu et écrit partout dans le produit ; une clé inconnue est
refusée pour qu'une faute de frappe ne désactive pas une règle en silence.

### D3 — Les règles viennent de l'opérateur, pas du dépôt

[Décision de conception] Un dépôt analysé n'est pas de confiance (règle 5 de `.claude/rules/securite.md`). Le précédent
des règles de sécurité Java lues dans le dépôt est déclaré par une limitation ; ici, une règle d'architecture fournie par
le dépôt jugé n'aurait aucune valeur.

### D4 — Un cycle est une composante fortement connexe

[Proposition] Une violation par composante, modules triés : résultat déterministe, sans énumérer tous les circuits.

### D5 — Verdict prudent

[Décision de conception] Le graphe ne voit pas les références restées en occurrences : « aucune violation observée »
est tout ce qui peut être affirmé.

## Qualification des capacités

Qualifiée pour un snapshot qui porte des modules et des dépendances agrégées. Partielle : les dépendances qui ne sont que des occurrences ne sont pas jugées (limitation reprise) ; les dépendances non rattachées à un module sont comptées, pas jugées.

## Risques et compromis

- [Risque] Lu comme une preuve de conformité → verdict `NO_VIOLATION_OBSERVED` et limitations dans le rapport.
- [Risque] Le chemin relatif d'un module change après un déplacement → le module devient inconnu et la commande le dit (code 1), au lieu de ne plus rien vérifier.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-app -am test` ; `python scripts/quality/check-private-io.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/architecture-graph.md` (format des règles, sens du verdict), `docs/user/cli.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `program-graph-et-architecture.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| program-graph-et-architecture › Une dépendance interdite entre modules est rapportée comme violation | les quatre scénarios | D1, D3, composants | 1.1, 1.2, 2.1 | à écrire |
| program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande | les quatre scénarios | D4 | 1.1, 1.2 | à écrire |
| program-graph-et-architecture › Un fichier de règles d'architecture invalide est refusé avant toute analyse | les cinq scénarios | D2, séquence, classes | 1.3, 2.1 | à écrire |
| program-graph-et-architecture › Une vérification sans violation ne prouve pas la conformité | les trois scénarios | D5 | 1.1, 1.2 | à écrire |

## Questions ouvertes

Aucune question bloquante. Le format des règles (D2) est à confirmer par le propriétaire avant l'application.
