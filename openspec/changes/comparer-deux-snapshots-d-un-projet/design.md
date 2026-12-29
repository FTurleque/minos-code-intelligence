# Design

**Profil :** complet. Le changement ajoute deux lectures à un port et une commande publique.

## Contexte

Motivation : `proposal.md`. Le point délicat n'est pas de lire un ancien snapshot, mais de comparer sans prendre un décalage de ligne pour un changement : l'identifiant de symbole contient parfois la position.

## État vérifié au HEAD

Relu au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Le port ne lit que l'actif ; ses ajouts récents sont des méthodes par défaut | `minos-engine/src/main/java/com/minos/store/CodeKnowledgeSnapshotStore.java:13`, `:54` |
| Deux historiques conservés en plus de l'actif | `minos-engine/src/main/java/com/minos/storage/PersistentRetentionPolicy.java:9` |
| Rétention PostgreSQL : même nombre, triée par `created_at` | `minos-storage/src/main/java/com/minos/storage/postgresql/project/PostgresStorageRetentionService.java:40-68` |
| Nom de fichier : empreinte de l'identifiant, puis SHA-256 du contenu | `minos-storage/src/main/java/com/minos/storage/local/store/FileSymbolSnapshotStore.java:378` |
| L'identifiant en clair est dans l'en-tête, avant les symboles | `minos-storage/src/main/java/com/minos/storage/codec/SnapshotBinaryCodecSupport.java:265`, `:380` |
| Mettre une vue en cache retire les autres vues du projet | `FileSymbolSnapshotStore.java:297-320` |
| Le poids se réserve avant tout décodage ; il vient des nombres d'entités et de la taille persistée | `FileSymbolSnapshotStore.java:263`, `:419` |
| Un fichier de snapshot n'a pas de nombres dans son en-tête : chacun précède sa liste | `SnapshotBinaryCodecSupport.java:377-395` |
| Les empreintes de fichiers se lisent déjà par identifiant de snapshot | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintSnapshotStore.java:21`, `:25` |
| La comparaison de deux empreintes existe | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:157` |
| L'empreinte manque si un fichier a changé pendant l'indexation | `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:273-279` |
| La position entre dans l'identité quand la signature est vide ou quand il n'y a pas de nom qualifié | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipSymbolNormalizer.java:172-214` |

Mesure du 28 décembre 2026, sur deux index réels importés tels quels, puis avec toutes les lignes décalées d'une :

| Corpus | Symboles | Sans nom qualifié | Identifiants changés | Clé D2 : collisions, non appariés |
|---|---|---|---|---|
| `fixtures/typescript/typescript-modules` (scip-typescript) | 19 | 0 | 19 | 0, 0 |
| Un projet Java réel (scip-java) | 4 587 | 2 398, tous des variables locales | 0 | 0, 0 |

Non mesuré : Python, C#, Go, Rust, C et C++ ; surcharges TypeScript ; PostgreSQL ; durée et mémoire d'une comparaison.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Comparer par `Symbol.id` annoncerait un projet TypeScript entier comme retiré puis ajouté | `Symbol.id`, tenu pour une identité | `ScipSymbolNormalizer.java:172-214` | Clé D2 ; l'identité persistée ne change pas |
| Le stockage fichier date un snapshot par son fichier, PostgreSQL par `created_at` | rétention fichier | `PostgresStorageRetentionService.java:46` | Même ordre rendu ; une copie du répertoire qui perd les dates change l'ordre, comme pour la rétention |

## Exigences couvertes

| Exigence | Section |
|---|---|
| persistance-snapshots › Les snapshots conservés d'un projet se listent et se lisent par identifiant | D1, D6 |
| persistance-snapshots › La lecture d'un snapshot historique n'entre pas dans le cache de vues | D4 |
| surfaces-publiques › minos compare rend les différences entre un snapshot conservé et l'actif | D3, Contrats |
| surfaces-publiques › Un symbole déplacé de ligne n'est pas une différence | D2 |
| surfaces-publiques › Une comparaison de snapshots déclare ce qu'elle ne peut pas dire | D2, D7 |
| surfaces-publiques › Un snapshot qui n'est pas conservé est refusé explicitement | D5 |

## Objectifs et non-objectifs

Objectif : répondre « qu'est-ce qui a changé depuis la dernière indexation », avec des limites dites. Non-objectif : un différentiel sémantique ou un remplaçant de `git diff`.

## Responsabilités et frontières des composants

- `minos-engine` : le port `CodeKnowledgeSnapshotStore` et son type `RetainedSnapshot`.
- `minos-storage` : les deux lectures, chacune dans son store, par `KnowledgeSnapshotCodecs`.
- `minos-application` : `SnapshotComparisonService` (`com.minos.application`) apparie et assemble ; `SnapshotComparisonRenderer` (`com.minos.output`) rend.
- `minos-cli` : `CompareCommand` analyse les options et choisit le code de sortie.

La direction des dépendances ne change pas (ARCH-0068). L'appariement ne lit aucun identifiant de fournisseur (ARCH-0064).

## Modèle de domaine et invariants

Voir la vue « Domaine ». Invariants : une liste de différences ne contient jamais une clé ambiguë ; un nombre n'est jamais coupé ; `files` indisponible porte une raison et aucun nombre.

## Traitements et interactions

Voir la vue « Séquence ». Le snapshot historique est lu en premier et réduit à ses clés, puis libéré ; la vue active est lue ensuite. Deux snapshots décodés ne sont jamais tenus ensemble par la comparaison.

## États et transitions

Non applicable : aucun cycle de vie n'est créé ; la rétention garde ses règles.

## Contrats d'interface

`minos compare <projet> [--from <snapshot>] [--limit <1..1000>] [--format <text|json>]`, lecture seule, idempotente.

| Élément | Contrat |
|---|---|
| `--from` | Identifiant d'un snapshot conservé, autre que l'actif |
| `--limit` | 100 par défaut, 1 000 au plus [Proposition] : même plafond que `SnapshotFreshnessService.MAX_CHANGED_FILES` |
| Sortie JSON | `projectId`, `from`, `to` (`snapshotId`, `publishedAt`), `comparedSymbolCount`, `added`, `removed`, `moved`, `signatureChanged` (chacun `count` et `items`), `ambiguousKeyCount`, `uncomparableSymbolCount`, `files`, `truncated`, `limitations` |
| Une entrée | `kind`, `qualifiedName`, `signature`, `file` ; plus `previousFile` ou `previousSignature` |
| `files` | `available` ; vrai : nombres et chemins relatifs ; faux : `reason` |
| Codes | 0 rapport rendu ; 1 refus ou échec ; 2 usage |

Limitations : `SYMBOL_BODIES_NOT_COMPARED`, `RELATIONSHIPS_NOT_COMPARED`, `SYMBOLS_WITHOUT_QUALIFIED_NAME_NOT_COMPARED`, `AMBIGUOUS_KEYS_NOT_PAIRED`, `INDEXER_DIFFERS`, `FILE_FINGERPRINT_UNAVAILABLE`. Compatibilité : additive. Le contrat exécutable est le golden `cli-compare` de `minos-app`.

## Persistance et intégrité

Aucune écriture, aucun format, aucune colonne. Sur fichier, l'identifiant se lit dans l'en-tête ; l'empreinte attendue vient du nom du fichier, que le codec vérifie en décodant. Sur PostgreSQL, elle vient de la colonne `sha256`.

## Transactions, concurrence et idempotence

Pas de bail : une lecture qui bloquerait la rétention retarderait une indexation. Un snapshot effacé entre la liste et la lecture donne le refus de D5. L'actif est celui dont la vue a été obtenue ; son identifiant est dans le rapport.

## Sécurité et isolation

Les valeurs lues dans le dépôt (noms, signatures, chemins) passent par `TerminalText` en texte et par `DeterministicJson` en JSON. Aucun chemin absolu. Ouverture des fichiers par les primitives existantes du dépôt de snapshots.

## Erreurs et cas limites

| Cas | Comportement |
|---|---|
| Aucun historique ; identifiant inconnu, effacé ou actif | Code 1, raison et identifiants conservés |
| Historique altéré | Code 1, message de l'intégrité, aucune comparaison |
| Mémoire insuffisante | Message existant « insufficient memory to load this snapshot » |
| Deux snapshots identiques | Code 0, nombres à zéro, limitations présentes |

## Observabilité et diagnostic

Un échec interne suit la trace privée existante de la CLI. Aucun journal nouveau.

## Performance et volumétrie

Lister lit l'en-tête de trois fichiers environ. Comparer lit l'historique deux fois sur fichier (compter, puis décoder), puis l'actif. Aucun seuil n'a de source : la tâche 3.4 mesure durée et tas sur le corpus du banc de scalabilité et écrit le résultat, sans en faire une borne.

## Compatibilité et migration

Méthodes par défaut : les doublures de test du port restent valides (exigence existante « Une implémentation existante du port de snapshot reste valide »). Retour arrière : retirer la commande, sans trace persistée.

## Diagrammes

### Vues du changement

| Vue | Statut |
|---|---|
| Composants | Dessinée |
| Séquence nominale et refus | Dessinée |
| Activité ou décision | Dessinée : appariement des symboles |
| Domaine | Dessinée |
| États | Non applicable : aucun statut ni cycle de vie |
| Persistance | Non applicable : ni format ni schéma modifié |
| Packages | Non applicable : aucune dépendance nouvelle entre modules ou packages |
| Cas d'utilisation | Dessinée |
| Déploiement | Non applicable : ni processus, ni conteneur, ni installeur |
| Contexte externe | Non applicable : aucun système externe |

### Quelles parties lisent un snapshot conservé et le comparent ?

Type : composants (flowchart) · Portée : cible, nouveautés marquées « nouveau » · Exigences : les six.

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats"]
    cmd["CompareCommand (nouveau)"]
    rend["SnapshotComparisonRenderer (nouveau)"]
  end
  subgraph app["minos-application"]
    svc["SnapshotComparisonService (nouveau)"]
  end
  subgraph engine["minos-engine"]
    port["CodeKnowledgeSnapshotStore<br/>+ retainedSnapshots, readRetained"]
    fps["ProjectFingerprintSnapshotStore"]
    cmp["ProjectFingerprintService"]
  end
  subgraph storage["minos-storage"]
    file["FileSymbolSnapshotStore"]
    pg["PostgresCodeKnowledgeSnapshotStore"]
    codec["KnowledgeSnapshotCodecs"]
    budget["QueryViewMemoryBudget"]
  end
  cmd --> svc
  cmd --> rend
  svc --> port
  svc --> fps
  svc --> cmp
  file -. implémente .-> port
  pg -. implémente .-> port
  file --> codec
  pg --> codec
  file --> budget
  pg --> budget
```

Le service ne voit que des ports : il compare sans savoir quel stockage répond.

### Dans quel ordre les deux snapshots sont-ils lus, et où tombent les refus ?

Type : séquence UML · Portée : `minos compare` · Exigences : lecture par identifiant, hors cache, refus explicite.

```mermaid
sequenceDiagram
  actor U as Utilisateur
  participant C as CompareCommand
  participant S as SnapshotComparisonService
  participant P as CodeKnowledgeSnapshotStore
  participant F as ProjectFingerprintSnapshotStore
  U->>C: minos compare projet --from s1
  alt options invalides
    C-->>U: code 2, MINOS_HOME non ouvert
  else options valides
    C->>S: compare(projet, s1, limite)
    S->>P: retainedSnapshots(projectId)
    P-->>S: actif s3, s2, s1
    alt s1 absent, actif, ou aucun historique
      S-->>C: refus avec les identifiants conservés
      C-->>U: code 1, sortie standard vide
    else s1 conservé
      S->>P: readRetained(projectId, s1, réduction en clés)
      Note over P: contrôle la taille, compte, réserve le poids, décode, vérifie, libère, sans cache
      alt snapshot effacé, altéré ou trop lourd
        P-->>S: absent ou erreur d'E/S
        S-->>C: refus nommé
        C-->>U: code 1
      else lu
        P-->>S: clés de s1
        S->>P: loadActiveReadView(projectId)
        P-->>S: vue active s3
        S->>F: load(projectId, s1) et load(projectId, s3)
        F-->>S: empreintes, ou absence
        S-->>C: différences et limitations
        C-->>U: code 0
      end
    end
  end
```

La réduction en clés se fait pendant la lecture : la réservation couvre donc toute la durée où le snapshot historique est en mémoire.

### Comment deux ensembles de symboles sont-ils appariés ?

Type : activité (flowchart) · Portée : `SnapshotComparisonService` · Exigences : symbole déplacé de ligne, limites déclarées.

```mermaid
flowchart TD
  a["Symboles déclarés dans le projet"] --> b{"nom qualifié présent ?"}
  b -- non --> c["compté non comparable"]
  b -- oui --> d["clé : genre, nom qualifié, signature, fichier, nom"]
  d --> e{"même clé des deux côtés ?"}
  e -- "oui, même nombre" --> f["inchangé"]
  e -- "oui, nombres différents" --> g["clé ambiguë"]
  e -- non --> h{"clé sans le fichier, unique des deux côtés ?"}
  h -- oui --> i["changé de fichier"]
  h -- non --> j{"clé sans la signature, unique des deux côtés ?"}
  j -- oui --> k["signature changée"]
  j -- non --> l["ajouté ou retiré"]
```

L'ordre des trois essais est fixe, donc le résultat est déterministe. Un symbole à la fois déplacé et à signature changée est rendu retiré puis ajouté : la comparaison ne devine pas.

### Quels types portent la comparaison ?

Type : classes UML · Portée : cible · Exigences : les six.

```mermaid
classDiagram
  class CodeKnowledgeSnapshotStore {
    <<interface>>
    +retainedSnapshots(UUID) List~RetainedSnapshot~
    +readRetained(UUID, String, Function) Optional
  }
  class RetainedSnapshot {
    +String snapshotId
    +Optional~Instant~ publishedAt
    +boolean active
  }
  class SnapshotComparison {
    +String projectId
    +int comparedSymbolCount
    +int ambiguousKeyCount
    +int uncomparableSymbolCount
    +boolean truncated
    +List~String~ limitations
  }
  class SymbolDifferences {
    +int count
    +List~SymbolDifference~ items
  }
  class FileDifferences {
    <<sealed>>
  }
  class Compared
  class Unavailable {
    +Reason reason
  }
  CodeKnowledgeSnapshotStore ..> RetainedSnapshot
  SnapshotComparison "1" --> "2" RetainedSnapshot : from, to
  SnapshotComparison "1" *-- "4" SymbolDifferences : added, removed, moved, signatureChanged
  SnapshotComparison "1" *-- "1" FileDifferences
  FileDifferences <|-- Compared
  FileDifferences <|-- Unavailable
```

`FileDifferences` est scellée, comme `SnapshotFreshness` : un lecteur ne peut pas prendre « inconnu » pour « aucun fichier changé ».

### Que peut demander un utilisateur du terminal ?

Type : cas d'utilisation (flowchart) · Portée : ajout à la CLI · Exigences : `minos compare`, refus explicite.

```mermaid
flowchart LR
  u(("Utilisateur"))
  subgraph cli["CLI MINOS"]
    a(["Comparer l'index actif au précédent"])
    b(["Comparer l'index actif à un snapshot conservé"])
    c(["Lire les identifiants conservés dans un refus"])
  end
  u --> a
  u --> b
  b -. "identifiant inconnu" .-> c
```

Il n'y a pas de commande de liste : le refus nomme les identifiants, et trois valeurs ne justifient pas une commande.

## Décisions

### D1 — Deux méthodes par défaut sur le port existant

[Proposition] `retainedSnapshots` rend par défaut le seul actif ; `readRetained` applique une fonction au snapshot décodé et rend vide pour tout autre identifiant. Écartés : un second port, que les deux mêmes stores implémenteraient, et une méthode abstraite, qui casserait les doublures existantes. Recherché dans le port, dans `SnapshotReadView` et dans les services de rétention : aucune lecture d'historique n'existe.

### D2 — Clé sans position ni identifiant de fournisseur

[Proposition] Genre, nom qualifié, signature, fichier, nom. Le symbole brut du fournisseur est écarté : il contient la version du paquet. « Sans nom qualifié » tient lieu de « variable locale » : dans les deux corpus mesurés, les deux ensembles coïncident, et le critère ne dépend d'aucun indexeur. Les symboles externes au projet ne sont pas comparés.

### D3 — La CLI seule

[Proposition] Pas d'outil MCP tant que l'usage n'est pas connu : chaque outil coûte du contexte à toutes les sessions.

### D4 — Hors du cache, sous le budget

[Exigence] DATA-0085, point 13 : le poids est le plus grand de la somme des comptes et de la taille amplifiée, plus l'index des arêtes entrantes ; le terme des comptes « ne se retire pas ». Point 15 : le poids se réserve avant de décoder.

[Proposition] Compter, puis réserver. La taille persistée est contrôlée avant toute lecture. Sur fichier, une passe bornée lit ensuite les nombres d'entités : elle parcourt le flux une entité à la fois, sans en garder aucune ni construire de snapshot. PostgreSQL les a déjà en colonnes. Le poids est alors celui de `SnapshotLimits.viewWeightBytes`, réservé avant le décodage qui construit le snapshot et vérifie son empreinte. Écarté : des nombres à zéro, qui sous-estimeraient un corpus riche en relations.

La comparaison ne construit aucune vue indexée et ne garde que des clés. ARCH-0056 est respecté : la vue neutre reste la seule voie de lecture de l'actif, et rien n'est persisté ni mis en cache. Le poids d'une vue majore donc le tas réellement tenu. La règle existante d'éviction sous pression reste celle du budget.

### D5 — Refus sans bail

[Proposition] Un bail de lecture bloquerait la rétention pour un cas rare et sans danger. Le refus est explicite et la commande se relance.

### D6 — Doublon d'identifiant : le dernier publié

[Proposition] Un réimport du même contenu encodé dans un autre format laisse deux fichiers pour un identifiant ; un contenu différent reste un conflit d'identité (DATA-0085, point 8). La date de fichier la plus récente l'emporte, à égalité le nom ; si l'identifiant est celui de l'actif, seul l'actif est listé.

### D7 — États comparables

[Décision] Propriétaire, 28 décembre 2026 : l'actif et les deux historiques déjà gardés, sans nouvelle rétention.

## Qualification des capacités

Symboles Java et TypeScript : partielle, clé mesurée sur un corpus chacun ; la commande est mesurée sur les corpus que 3.4 nomme. Autres langages : non qualifiée, dite dans `docs/user/cli.md`. Fichiers : qualifiée quand les deux empreintes existent.

## Risques et retour arrière

| Risque | Parade |
|---|---|
| Un indexeur change ses signatures entre deux versions et tout diffère | Limitation `INDEXER_DIFFERS` |
| Des surcharges sans signature rendent beaucoup de clés ambiguës | Comptées et déclarées ; corpus à étendre (3.4) |
| Tas insuffisant sur un grand projet | Refus existant, réservation avant la construction du snapshot |

## Vérification

`./mvnw -B -ntp -pl minos-engine,minos-storage,minos-application,minos-cli,minos-app -am test`, tests PostgreSQL sur le serveur de test, puis `run_gates.py` complet.

## Documentation durable à mettre à jour

Dossiers `persistance-snapshots.md` (composants, séquence) et `surfaces-publiques.md` (activité, domaine, cas d'utilisation) ; `docs/user/cli.md`, `docs/developer/indexing-and-storage.md`, `docs/user/release-notes/unreleased.md`, `product-facts.md` régénéré, `ROADMAP.md`.

## Traçabilité

| Exigence | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| Les snapshots conservés d'un projet se listent et se lisent par identifiant | quatre scénarios | D1, D6, séquence | 1.1 à 1.4 | À écrire : tests des deux stores et du port |
| La lecture d'un snapshot historique n'entre pas dans le cache de vues | trois scénarios | D4 | 1.1 à 1.4 | À écrire : tests des deux stores |
| minos compare rend les différences entre un snapshot conservé et l'actif | quatre scénarios | D3, séquence | 2.1, 2.2, 3.1, 3.2 | À écrire : service, commande, golden |
| Un symbole déplacé de ligne n'est pas une différence | deux scénarios | D2, activité | 2.1, 2.2 | À écrire : service |
| Une comparaison de snapshots déclare ce qu'elle ne peut pas dire | trois scénarios | D2, D7, domaine | 2.1, 2.2 | À écrire : service et rendu |
| Un snapshot qui n'est pas conservé est refusé explicitement | trois scénarios | D5 | 2.1, 3.1 | À écrire : service et commande |

## Questions ouvertes

- [Question] Faut-il un outil MCP ? À poser après usage de la commande ; ne change rien à ce lot.
