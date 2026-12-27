**Profil :** complet — le contenu publié par un import change.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Application » (`minos-application`), « Indexation » (`minos-engine`, port d'import), « Adaptateur SCIP ».

## État vérifié au HEAD

[Existant vérifié] au commit `ef2c2f446`.

| Fait | Preuve |
|---|---|
| L'import prend le bail du projet, lit l'artefact, publie, enregistre l'état, compacte, écrit l'historique | `minos-application/src/main/java/com/minos/application/LocalProjectOperations.java:135-194` |
| La demande d'import porte un module facultatif et une table de fichiers | `minos-engine/src/main/java/com/minos/orchestration/ScipSymbolSnapshotRequest.java:14-23` |
| La règle de rattachement est pure et vit dans `minos-engine` | `minos-engine/src/main/java/com/minos/discovery/ModuleAssignmentRule.java:25-62` |
| Le chemin autonome l'applique au symbole normalisé, hors externes | `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycle.java:173-185` |
| L'identifiant `scip-` suivi de 24 chiffres hexadécimaux est revérifié contre l'artefact figé | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporter.java:92-94`, `:220-226` |
| PostgreSQL refuse un même identifiant au contenu différent | `minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java:338-357` |
| Un snapshot sans module est refusé par le filtre et par `architecture-check` | `minos-engine/src/main/java/com/minos/query/ModuleFilterGuard.java:27-43` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le même artefact donne des modules par une voie et aucun par l'autre | `LocalProjectOperations.java:163-166` | `ScipProjectSnapshotLifecycle.java:168-185` | Ce changement |
| Une ingestion enrichie ferait refuser un réimport sous PostgreSQL | identifiant dérivé du seul artefact | contenu comparé à l'existant | D3 |

## Exigences couvertes

- program-graph-et-architecture › Un import SCIP explicite renseigne le module de chaque symbole local : D1, D2.
- program-graph-et-architecture › Un import sans découverte possible reste publié et le dit : D4.
- program-graph-et-architecture › Réimporter un artefact ne crée pas de conflit d'identité : D3.

## Objectifs et non-objectifs

Objectif : une seule règle de rattachement pour toutes les voies de publication. Non-objectif : réécrire les snapshots existants.

## Responsabilités et frontières des composants

- `minos-application` découvre le projet, construit la règle et calcule l'identifiant par défaut.
- `minos-engine` porte la règle dans `ScipSymbolSnapshotRequest`, avec `ModuleAssignmentRule.none()` pour les constructeurs existants.
- `minos-provider-scip` applique la règle à un seul endroit, employé par l'import et par le chemin autonome ; la copie de `withModule` disparaît.

Direction des dépendances inchangée (ARCH-0068).

## Modèle de domaine et invariants

`ScipSymbolSnapshotRequest` gagne `moduleAssignment`. Invariant : un module imposé et une règle non vide ne coexistent pas.

## Traitements et interactions

Voir la vue de séquence.

## États et transitions

Non applicable : les états d'un import ne changent pas.

## Contrats d'interface

CLI et API : mêmes options, mêmes champs. `snapshotId` par défaut : `scip-<24 hexa>-<12 hexa>`. Le diagnostic de l'import, champ existant, peut porter une phrase de plus.

## Persistance et intégrité

Aucun format ne change. L'historique garde l'ancien snapshot jusqu'à la rétention.

## Transactions, concurrence et idempotence

La découverte se fait sous le bail déjà pris par l'import. Import répété : même identifiant, même contenu.

## Sécurité et isolation

La découverte lit un dépôt non fiable par les primitives confinées existantes et n'exécute rien. Le contrôle de l'artefact figé reste : l'importeur vérifie la partie de l'identifiant qui vient de l'artefact, pour les deux formes.

## Erreurs et reprise

Découverte en échec : import publié sans module, diagnostic opaque, échec journalisé par sa classe d'exception seule. Publication en échec : comportement existant.

## Observabilité

Le diagnostic de l'import.

## Performance et mesure

Une découverte de plus par import, comme pour une indexation. Aucun seuil.

## Compatibilité, migration et retour arrière

Aucune migration. Les snapshots importés avant restent lisibles et sans module. Retour arrière : retirer la règle de la demande.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où la règle de module est-elle appliquée, et par qui est-elle fournie ? | Application, Indexation, Adaptateur SCIP | Un import SCIP explicite renseigne le module de chaque symbole local | `docs/architecture/diagrams/capacites/program-graph-et-architecture.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Que fait un import, et que devient-il sans découverte ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : rien de tel ne change | | | |
| Domaine | classDiagram (UML) | Non applicable : un seul composant ajouté à un record, décrit en prose | | | |
| États | stateDiagram-v2 (UML) | Non applicable : rien de tel ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ne change | | | |
| Packages | flowchart (packages) | Non applicable : rien de tel ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : rien de tel ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : rien de tel ne change | | | |

### Où la règle de module est-elle appliquée, et par qui est-elle fournie ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : program-graph-et-architecture › Un import SCIP explicite renseigne le module de chaque symbole local

```mermaid
flowchart LR
  subgraph application["minos-application"]
    ops["LocalProjectOperations"]
    auto["ProjectIndexingUseCase"]
  end
  subgraph moteur["minos-engine"]
    disc["ProjectDiscoveryService"]
    regle["ModuleAssignmentRule"]
    demande["ScipSymbolSnapshotRequest"]
  end
  subgraph scip["minos-provider-scip"]
    importeur["ScipSymbolSnapshotImporter"]
    cycle["ScipProjectSnapshotLifecycle"]
  end
  ops -.->|"cible"| disc
  disc --> regle
  regle -.->|"cible"| demande
  ops --> demande
  demande --> importeur
  auto --> cycle
  cycle --> importeur
  regle --> cycle
```

### Que fait un import, et que devient-il sans découverte ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor U as Utilisateur
  participant O as LocalProjectOperations
  participant D as ProjectDiscoveryService
  participant I as ScipSymbolSnapshotImporter
  participant S as Stockage de snapshots
  U->>O: import-scip, sans --module
  O->>D: découvrir le projet
  alt modules trouvés
    D-->>O: règle d'attribution
  else découverte en échec ou sans module
    D-->>O: règle vide
    Note over O: diagnostic : modules non attribués
  end
  O->>O: identifiant (artefact, règle, révision)
  O->>I: demande avec la règle
  alt artefact modifié depuis
    I-->>U: échec, snapshot actif inchangé
  else artefact figé conforme
    I->>S: publier les symboles rattachés
    S-->>U: snapshot actif, diagnostic
  end
```

## Décisions

### D1 — La même règle, appliquée au même endroit

[Décision de conception] Écarté : rattacher à la lecture, qui coûterait à chaque requête et laisserait le snapshot persisté différent selon la voie.

### D2 — `--module` l'emporte

[Décision de conception] L'option existe et son effet est connu ; elle dispense de découvrir.

### D3 — Un identifiant qui suit ce qui est publié

[Décision de conception] Le suffixe est l'empreinte du module imposé, du provider et de sa version, de la règle (modules, racines de source) et d'une révision d'ingestion, constante augmentée quand l'ingestion produit d'autres faits pour le même artefact. Sans lui, PostgreSQL refuserait le réimport. Écarté : assouplir la comparaison de PostgreSQL, contraire au point 8 de DATA-0090. Un identifiant donné par `--snapshot` garde le refus existant.

### D4 — Publier sans module plutôt que refuser

[Décision de conception] L'import sert de diagnostic et de repli ; il réussit aujourd'hui sans découverte. L'absence de module est dite, puis refusée par les commandes qui en dépendent.

## Qualification des capacités

Qualifiée pour les projets dont les modules sont découverts. Partielle : un artefact dont les chemins ne suivent pas l'arbre du projet reste sans module.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un test ou un client compare la forme de l'identifiant | recherche faite : seul l'importeur en dépend en production ; dix goldens et l'enveloppe d'exécution de `A2SurfaceCharacterizationTest` la portent (tâche 2.2) |
| Une session d'exécution exportée avant le réimport est refusée (`RuntimeIntelligenceService.java:86-90`) | dit dans les notes de version |
| `scripts/ci/qualify-docker-release.sh:324` importe sans `--module` | relu en tâche 2.2 ; preuve par le contrôle Docker de la pull request |

## Vérification

`./mvnw -B -ntp -pl minos-provider-scip,minos-application,minos-storage,minos-app -am test`, serveur PostgreSQL de test démarré.

## Documentation durable à mettre à jour

`docs/user/cli.md`, `docs/user/architecture-graph.md` (deux passages disent qu'un index importé n'a pas de module), `docs/developer/indexing-and-storage.md`, notes de version, dossier `program-graph-et-architecture.md`.

Fait dans ce changement : les quatre pages, les vues V7, V11 et V12 du dossier et le nombre de vues de son index. Reste pour
l'archivage : la ligne de traçabilité de chaque exigence nouvelle dans le dossier.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| program-graph-et-architecture › Un import SCIP explicite renseigne le module de chaque symbole local | 4/4 | D1, D2 | 1.1, 1.2 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#theExplicitImportAttributesTheModulesOfTheAutonomousPath` (même attribution, hors module, externe), `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#anImposedModuleIsThatOfEverySymbolWithoutDiscovery`, `minos-app/src/test/java/com/minos/app/architecture/ArchitectureCheckSurfaceTest.java#anIndexImportedWithoutAModuleOptionGivesAVerdict`, `minos-app/src/test/java/com/minos/app/architecture/HotspotsSurfaceTest.java#theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporterBehaviorTest.java#aLocalSymbolTakesTheModuleOfItsFileAndTheOthersKeepNone` |
| program-graph-et-architecture › Un import sans découverte possible reste publié et le dit | 1/1 | D4 | 1.1, 1.2 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedModuleAttributionTest.java#aFailedDiscoveryPublishesWithoutModulesAndSaysSoWithoutItsCause`, `minos-application/src/test/java/com/minos/application/LocalProjectOperationsRetentionTest.java#aFailedDiscoveryIsADiagnosticAfterThatOfTheRetention` |
| program-graph-et-architecture › Réimporter un artefact ne crée pas de conflit d'identité | 4/4, stockages fichier et PostgreSQL | D3 | 2.1, 2.2 | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#anArtifactImportedWithoutModulesIsImportedAgain`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#aModuleIsImposedAfterAnImportWithoutDiscovery`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#aRepeatedImportKeepsItsIdentifier`, `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityPostgresTest.java#anArtifactReplacedDuringItsImportIsRefused`, les mêmes dans `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ImportedSnapshotIdentityLocalTest.java`, `minos-engine/src/test/java/com/minos/orchestration/ImportedSnapshotIdTest.java`, `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipSymbolSnapshotImporterIntegrityTest.java#hashDerivedSnapshotIdMustMatchTheFrozenArtifact` |

## Questions ouvertes

Aucune.
