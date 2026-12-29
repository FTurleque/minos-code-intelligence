**Profil :** complet — aucun code de production ne change, mais des tests et des outils de mesure exécutables changent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : Sémantique et explorateur, Persistance et secrets, pour leurs tests et leurs mesures.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Quatre collectes, 150 ms entre elles, aucune vérification de stabilité | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridCorpusWeightTest.java:127-133` |
| Mesure stabilisée, 20 tours au plus, source injectable, deux tests de l'aide | `minos-storage/src/test/java/com/minos/storage/local/store/QueryViewWeightTest.java:52-69`, `:121-143` |
| 4 pauses de 150 ms | `minos-storage/src/test/java/com/minos/storage/local/store/LargeSnapshotMeasurement.java:130-136` |
| 5 pauses de 200 ms | `minos-bootstrap/src/test/java/com/minos/bootstrap/application/ApplicationCacheMeasurement.java:394-400` |
| 3 pauses de 100 ms | `minos-bootstrap/src/test/java/com/minos/bootstrap/scalability/SnapshotScalabilityBenchmark.java:428-439` |
| 3 pauses de 20 ms | `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/InMemoryBackendBenchmark.java:339-344` |
| 4 collectes sans pause, sans contrôle de stabilité | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/LargePostgresSnapshotMeasurement.java:192-198` |
| `minos-bootstrap`, `minos-storage` et `minos-provider-scip` ont déjà le test-jar de `minos-engine` | leurs `pom.xml` ; package `com.minos.testsupport` |
| Le banc de montée en charge construit son classpath par Maven | `benchmarks/scalability/run-scalability-benchmark.ps1:53` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Six mesures ne suivent pas la règle écrite | fichiers ci-dessus | `docs/developer/testing.md:105` | Les ramener à l'aide unique |
| L'exigence existante ne vise que la vue de requête | persistance-snapshots › La mesure du tas retenu par une vue ne dépend d'aucun délai fixe | corpus hybride | Exigence jumelle dans `recherche-semantique` ; l'existante ne change pas |

## Exigences couvertes

- recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe : D1, D2, D3.

## Objectifs et non-objectifs

Objectif : une valeur de tas est une lecture confirmée, ou un échec. Non-objectif : une mesure plus précise que l'octet que rend la JVM.

## Responsabilités et frontières des composants

L'aide `SettledHeap` vit dans `com.minos.testsupport` (sources de test de `minos-engine`), à côté de `ParkedThreads`. Les modules la voient par le test-jar qu'ils ont déjà : aucune dépendance Maven nouvelle.

## Modèle de domaine et invariants

Invariant : la valeur rendue a été lue deux fois de suite. Au moins deux lectures sont donc nécessaires, et la limite de tours borne leur nombre.

## Traitements et interactions

Voir la séquence et la vue d'activité.

## États et transitions

Non applicable : aucun état conservé entre deux mesures.

## Contrats d'interface

Aide de test : une méthode sans argument qui collecte et lit, une autre qui reçoit la source des lectures et le nombre de tours, pour ses propres tests.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Un fil qui alloue pendant la mesure empêche l'égalité : c'est le cas que la limite de tours transforme en échec nommé.

## Sécurité et isolation

Non applicable : sources de test.

## Erreurs et reprise

Erreur d'assertion « heap never settled » avec le nombre de tours. Aucun repli sur la dernière lecture.

## Observabilité

Non applicable.

## Performance et mesure

Durée de référence de `HybridCorpusWeightTest` : 35,3 s sous Windows, 15,2 s sous Linux (run 52177955916), dont 10,8 s de pauses. La durée d'après est relevée sans seuil : la justesse est l'objet, pas la vitesse.

## Compatibilité, migration et retour arrière

Les relevés déjà publiés dans `docs/developer/indexing-and-storage.md` et DATA-0085 restent datés et ne sont pas recalculés.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles mesures partagent l'aide, et par quelle dépendance ? | Persistance et secrets, Sémantique et explorateur, Providers | recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe | aucune : vue propre au changement ; `docs/developer/testing.md` nomme l'aide |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre le poids d'un corpus est-il comparé au tas ? | Sémantique et explorateur | recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe | `docs/architecture/diagrams/capacites/recherche-semantique.md`, nouvelle vue |
| Activité ou décision | flowchart (activité) | Quand une lecture du tas est-elle acceptée ? | aides de test | recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe | `docs/developer/testing.md`, « Mesure de tas », en prose |
| Domaine | classDiagram (UML) | Non applicable : aucun type public, port ni record n'est ajouté ou modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ni schéma n'est touché | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance entre modules ou packages ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande, opération ni outil MCP n'est ajouté | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus, conteneur ni port réseau | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Quelles mesures partagent l'aide, et par quelle dépendance ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe

```mermaid
flowchart LR
  subgraph engine["minos-engine, test-jar existant"]
    heap["SettledHeap (cible)"]
  end
  subgraph boot["minos-bootstrap, tests"]
    b1["HybridCorpusWeightTest"]
    b2["ApplicationCacheMeasurement"]
    b3["SnapshotScalabilityBenchmark"]
  end
  subgraph storage["minos-storage, tests"]
    s1["QueryViewWeightTest"]
    s2["LargeSnapshotMeasurement"]
    s3["LargePostgresSnapshotMeasurement"]
  end
  scip["InMemoryBackendBenchmark (minos-provider-scip, tests)"]
  boot --> heap
  storage --> heap
  scip --> heap
```

### Dans quel ordre le poids d'un corpus est-il comparé au tas ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe

```mermaid
sequenceDiagram
  participant T as HybridCorpusWeightTest
  participant H as SettledHeap
  participant S as HybridSearchService
  T->>T: charger le snapshot et l'état de l'index
  T->>H: mesurer
  H-->>T: tas avant
  T->>S: première recherche, construit le corpus
  T->>H: mesurer
  alt deux lectures égales
    H-->>T: tas après
    T->>S: corpusCacheStats
    S-->>T: poids estimé
    T->>T: poids estimé supérieur ou égal au tas retenu
  else limite de tours atteinte
    H-->>T: erreur d'assertion, aucun verdict sur le poids
  end
```

### Quand une lecture du tas est-elle acceptée ?

Type : flowchart (activité, adaptation UML) · Portée : cible, reprise de `QueryViewWeightTest` · Exigences : recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe

```mermaid
flowchart TB
  a["collecter et lire"] --> b["collecter et lire encore"]
  b --> e{"égale à la précédente ?"}
  e -->|"oui"| ok["valeur rendue"]
  e -->|"non"| m{"limite de tours atteinte ?"}
  m -->|"non"| b
  m -->|"oui"| ko["erreur d'assertion"]
```

## Décisions

### D1 — Une aide partagée dans `minos-engine`

[Décision de conception] Copier `settledHeap` dans chaque classe laisserait sept versions. `com.minos.testsupport` est déjà le lieu des aides communes. Le JDK n'offre pas de lecture stabilisée du tas : `MemoryMXBean` rend l'usage courant.

### D2 — Mesurer la stabilité avant de remplacer

[Décision de conception] `minos-bootstrap` ouvre une application entière ; deux lectures égales n'y sont pas acquises. La première tâche le relève. Si le tas n'y est pas stable, chercher ce qui alloue et l'arrêter avant la mesure ; ne pas introduire de tolérance ni revenir à une pause sans modifier d'abord l'exigence. Sans stabilité obtenue, le change est écarté avec son relevé.

### D3 — Inclure les outils de mesure

[Décision de conception] La règle de `testing.md` vise toute mesure de tas, et ces outils produisent des chiffres cités par la documentation. `InMemoryBackendBenchmark` s'en sert aussi avant de remettre ses pics à zéro : la valeur rendue y est ignorée.

## Qualification des capacités

Sans objet pour le produit. Mesure jouée en CI sur les deux systèmes ; les outils se lancent à la main.

## Risques et compromis

Un échec intermittent si le tas ne se stabilise pas en 20 tours. D'où D2 et le rejeu de la tâche 1.3 avant de déclarer le test stable.

## Vérification

`./mvnw -B -ntp -pl minos-engine,minos-storage,minos-bootstrap,minos-provider-scip -am test` sous Windows, et sous WSL si le build y passe ; les deux jobs « Verify » après le push.

## Documentation durable à mettre à jour

`docs/developer/testing.md` (nom de l'aide), dossier `recherche-semantique.md` (vue, traçabilité), dossier `persistance-snapshots.md` (preuves des tests de l'aide, déplacés).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe | Corpus de chaque alphabet | D2, séquence | 1.1, 1.3 | `HybridCorpusWeightTest`, à modifier |
| même exigence | Tas jamais stable | D1, activité | 1.2 | à écrire : `SettledHeapTest` |
| même exigence | Stabilité au dernier tour permis | D1, activité | 1.2 | à écrire : `SettledHeapTest` |

## Questions ouvertes

Non bloquante : la stabilité du tas dans `minos-bootstrap`, relevée par la tâche 1.1 (D2).
