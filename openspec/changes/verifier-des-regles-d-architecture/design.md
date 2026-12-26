**Profil :** complet — une commande CLI est ajoutée, avec un format de fichier lu.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Intelligence de code » (`minos-application`, package
`architecture`) et « Surfaces et contrats » (`minos-cli`).

## État vérifié au HEAD

[Existant vérifié] au commit `d3a4cd0de` (base `origin/main` `29975f807`). Les fichiers cités et leurs lignes sont ceux de ce commit.

| Fait | Preuve |
|---|---|
| Le graphe rend ses arêtes, ses comptes (dont les dépendances non rattachées) et ses limitations | `minos-application/src/main/java/com/minos/architecture/ArchitectureDependencyGraph.java:17-27` |
| Une arête porte modules source et cible, un compte et un échantillon d'identifiants | `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleDependency.java:16-23` |
| Un module a un identifiant, un nom et un chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureModule.java:14-17` |
| L'identifiant d'un module se déduit du projet et du chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureTopologyService.java:162` |
| `minos architecture` rend et sort toujours 0 | `minos-cli/src/main/java/com/minos/cli/command/ArchitectureCommand.java:37-43` |
| Un snapshot sans module est déjà refusé explicitement par le filtre | spec `program-graph-et-architecture`, « Le filtre par module refuse explicitement un snapshot sans module » |
| Cette absence de module se juge sur les symboles : aucun ne porte d'identifiant. Le graphe, lui, vient de la découverte et existe quand même | `minos-engine/src/main/java/com/minos/query/ModuleFilterGuard.java:25-31`, `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleResolver.java:29-39` |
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
- La lecture et la validation du fichier de règles vivent dans `minos-application` (`ArchitectureRulesReader`) ; `minos-cli`
  ne fait que désigner le fichier. L'import d'observations (`RuntimeObservationEnvelopeCodec`) lit un format TSV : il ne sert
  de modèle que pour l'ouverture par `ConfinedFileOpener`. Le JSON est lu en flux, pour voir une clé en double.
- Le port `ProjectArchitectureCheckQuery` est séparé de `ProjectArchitectureQuery`, que l'API Java et le MCP emploient.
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

`from` et `to` désignent un module par son chemin relatif, tel que rendu par `minos architecture --format json`. La comparaison
est exacte ; le module racine est `""`.

Cas que la spec ne nomme pas, tranchés par le refus du fichier : clé en double, type faux, `version` absente ou non entière,
`forbidden` vide, règle répétée, plus de 1000 règles, texte après l'objet, encodage autre qu'UTF-8 sans marque d'ordre des
octets, fichier de plus de 1 Mio, lien symbolique. `acyclic` à `false` et `forbidden` absent sont acceptés.

Pour un cycle, `dependencyCount` compte les dépendances entre les modules du cycle, et l'échantillon en prend une par arête, 5
au plus.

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

Voir la troisième exigence. Une erreur de règles ne rend aucun rapport partiel. `ArchitectureRulesException` porte un message
public : une valeur qui ressemble à un chemin ou à un secret en est retirée, le défaut reste nommé.

## Observabilité

Un fichier de règles refusé est une erreur publique attendue : il ne laisse aucune entrée au journal des échecs internes
(SEC-0084).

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
    check["ArchitectureCheckCommand (cible)"]
  end
  subgraph application["Intelligence de code : minos-application, package architecture"]
    dep["ArchitectureDependencyService"]
    rules["ArchitectureRulesReader (cible)"]
    verifier["ArchitectureRuleChecker : interdits et cycles (cible)"]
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
  participant C as ArchitectureCheckCommand
  participant R as ArchitectureRulesReader
  participant D as LocalProjectArchitectureQuery
  participant V as ArchitectureRuleChecker
  U->>C: projet, --rules fichier
  alt --rules absent
    C-->>U: erreur d'usage, code 2
  else
    C->>R: lire et valider la forme
    alt fichier illisible, mal formé, version ou clé inconnue
      R-->>C: défaut nommé
      C-->>U: erreur, code 1, sans rapport
    else forme valide
      C->>D: projet, règles
      opt aucun symbole ne porte de module
        D-->>C: message du filtre par module
        C-->>U: erreur, code 1, sans rapport
      end
      D->>V: modules, arêtes, limitations, règles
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
    +boolean acyclic
    +count() int
  }
  class ForbiddenDependency {
    <<record, cible>>
    +String from
    +String to
  }
  class ArchitectureViolation {
    <<record, cible>>
    +Type type
    +List~String~ modules
    +int dependencyCount
    +List~String~ sampleDependencyIds
  }
  class ArchitectureCheckReport {
    <<record, cible>>
    +int rulesChecked
    +int unassignedDependencyCount
    +verdict() Verdict
    +List~String~ limitations
  }
  class ArchitectureDependencyGraph
  ArchitectureRules "1" *-- "0..*" ForbiddenDependency
  ArchitectureCheckReport "1" *-- "0..*" ArchitectureViolation
  ArchitectureCheckReport ..> ArchitectureDependencyGraph : juge
```

`ArchitectureDependencyGraph` existe et n'est pas modifié. La version n'est pas un composant : une seule est lue, le lecteur la
vérifie.

## Décisions

### D1 — Une commande distincte de `architecture`

[Proposition] `minos architecture` garde son analyse d'options et son code 0. Écarté : une option `--check`, qui ferait
dépendre le code de sortie d'une commande de rendu.

### D2 — Règles en JSON, version 1, clés fermées

[Décision du propriétaire, 2026-12-25] JSON est déjà lu et écrit partout dans le produit ; une clé inconnue est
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

### D6 — Un snapshot sans module est celui que le filtre par module refuse

[Décision de conception — conséquence à confirmer par le propriétaire] Le scénario « Projet sans module » demande le message
existant du filtre. La commande reprend donc sa définition : aucun symbole du snapshot ne porte d'identifiant de module. Un
snapshot sans aucun symbole est refusé aussi, alors que le filtre y rend une liste vide : un graphe vide ne se juge pas. Un
artefact importé par `import-scip` ou `index --scip`, sans module lui non plus, n'est pas jugé, alors que `minos architecture` en rend
un graphe. Écarté : ne refuser que l'absence de module découvert, parce que la découverte rend toujours au moins un module et
que le scénario serait inatteignable.

## Qualification des capacités

Qualifiée pour un snapshot qui porte des modules et des dépendances agrégées. Partielle : les dépendances qui ne sont que des occurrences ne sont pas jugées (limitation reprise) ; les dépendances non rattachées à un module sont comptées, pas jugées.

## Risques et compromis

- [Risque] Lu comme une preuve de conformité → verdict `NO_VIOLATION_OBSERVED` et limitations dans le rapport.
- [Risque] Le chemin relatif d'un module change après un déplacement → le module devient inconnu et la commande le dit (code 1), au lieu de ne plus rien vérifier.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-app -am test` ; `python scripts/architecture/check-private-io.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/architecture-graph.md` (format des règles, sens du verdict), `docs/user/cli.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `program-graph-et-architecture.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| program-graph-et-architecture › Une dépendance interdite entre modules est rapportée comme violation | Dépendance interdite présente | D1, D3, composants | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aForbiddenDependencyOfTheGraphIsAViolationWithItsCountAndItsSample`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aRuleWrittenFromTheArchitectureViewFindsTheDependencyOfItsGraph` |
| idem | Dépendance interdite absente | composants | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aForbiddenDependencyInTheOtherDirectionIsNotAViolation`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aGraphThatKeepsTheRulesIsNotAProofOfConformity` |
| idem | Dépendance interne à un module | D2 | 1.3 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#everythingElseIsRefusedByItsName` |
| idem | Sortie texte | composants | 2.1 | `minos-application/src/test/java/com/minos/output/ArchitectureCheckResultRendererTest.java#theTextNamesEachRuleAndEndsWithTheVerdict`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliArchitectureCheckOutputsAreUnchanged` |
| program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande | Deux modules en cycle | D4 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#twoModulesInACycleAreOneViolationWithTheirDependencies` |
| idem | Graphe sans cycle | D4 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#anAcyclicGraphHasNoCycleViolation` |
| idem | Règle absente | D4 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aCycleIsNotReportedWithoutTheRule` |
| idem | Cycle de trois modules | D4 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aCycleOfThreeModulesIsOneViolation` |
| program-graph-et-architecture › Un fichier de règles d'architecture invalide est refusé avant toute analyse | Clé inconnue | D2, séquence | 1.3, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#everythingElseIsRefusedByItsName`, `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCheckCommandTest.java#invalidRulesNameTheirDefectAndNeverReachTheProject` |
| idem | Module inconnu | séquence | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#aRuleOnAModuleThatTheProjectDoesNotHaveIsRefusedAndNamed`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliArchitectureCheckOutputsAreUnchanged` |
| idem | Version non prise en charge | D2 | 1.3, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#everythingElseIsRefusedByItsName`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#withoutValidRulesTheStorageIsNotOpened` |
| idem | Option manquante | séquence | 2.1 | `minos-cli/src/test/java/com/minos/cli/command/ArchitectureCheckCommandTest.java#theRulesAreRequired`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#withoutValidRulesTheStorageIsNotOpened` |
| idem | Fichier de règles vide de règles | D5 | 1.3, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRulesReaderTest.java#theRulesAreOptionalAndTheOrderOfTheKeysIsFree`, `minos-application/src/test/java/com/minos/output/ArchitectureCheckResultRendererTest.java#theVerdictWithoutAViolationIsAnObservationAndSaysWhenNothingWasChecked`, `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliArchitectureCheckOutputsAreUnchanged` |
| program-graph-et-architecture › Une vérification sans violation ne prouve pas la conformité | Snapshot aux références par occurrence | D5 | 1.1, 1.2, 2.1 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#theLimitationsAndTheUnassignedDependenciesOfTheGraphAreRepeated`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#aGraphThatKeepsTheRulesIsNotAProofOfConformity` |
| idem | Dépendances non rattachées | D5 | 1.1, 1.2 | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java#theLimitationsAndTheUnassignedDependenciesOfTheGraphAreRepeated` |
| idem | Projet sans module | D6, séquence | 1.3, 2.1 | `minos-application/src/test/java/com/minos/architecture/ProjectArchitectureCheckTest.java#aSnapshotWithoutModulesIsRefusedBeforeTheRules`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#anIndexWhoseSymbolsRecordNoModuleGivesNoVerdict` |

## Questions ouvertes

- Non bloquante : refuser aussi un index importé, dont les symboles ne portent pas de module (D6). Recommandation : garder le
  refus, et faire porter le module aux symboles par l'import dans un changement à part.
