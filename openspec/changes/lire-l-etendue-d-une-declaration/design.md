**Profil :** complet — un format persisté change et le modèle de domaine gagne une donnée.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Providers et ingestion » (`minos-provider-scip`), « Persistance et
secrets » (`minos-storage`, codec), le domaine (`minos-domain`) et « Sémantique » (`minos-application`). C'est le seul
changement de l'étude du 25 décembre 2026 qui touche un format persisté : il ne s'applique qu'après un ADR accepté.

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé. La mesure sur les fixtures est une exécution réelle (décodage des index) ; elle ne porte que sur scip-typescript.

| Fait | Preuve |
|---|---|
| L'occurrence de définition donne l'emplacement du symbole, par `rangeMapper.map` | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapter.java:373-381` |
| `ScipRangeMapper` lit `occurrence.getRangeList()` et rien d'autre | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipRangeMapper.java:16-51` |
| `Symbol` porte un seul `SymbolLocation` | `minos-domain/src/main/java/com/minos/domain/Symbol.java:11-27` |
| `SymbolLocation` : fichier, lignes et colonnes de début et de fin, encodage | `minos-domain/src/main/java/com/minos/domain/SymbolLocation.java:11-17` |
| Formats 1, 2 et 3 ; un autre numéro lève « unsupported knowledge snapshot format version » | `minos-storage/src/main/java/com/minos/storage/codec/SnapshotBinaryCodecSupport.java:48-51`, `KnowledgeSnapshotCodecs.java:51-57` |
| Le `CHUNK` d'un symbole situé est `source.excerpt(location, 2, CHUNK_MAX_TOKENS)` | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:134-139` |
| `DOCUMENT_VERSION` vaut 1 ; un index d'une autre version est périmé et reconstruit | même fichier, `:26-32` |
| Fixtures TypeScript : 16 sur 29, 6 sur 10, 18 sur 25 et 17 sur 32 définitions avec `enclosing_range` | décodage du 25 décembre 2026 des quatre `index.scip` de `fixtures/` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Un « chunk » ne contient pas le corps qu'il nomme | `docs/developer/semantic-hybrid-intelligence.md` (unités `SYMBOL`, `FILE`, `CHUNK`) | `SemanticDocumentFactory.java:134-139` | Ce changement |
| L'étude d'octobre 2026 écartait tout « V4 implicite » | `docs/project/research/minos-evolution-2026-10/README.md`, contrainte 7 | cible : format 4 | Format 4 explicite, par ADR ; décision du propriétaire |

## Exigences couvertes

- persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée : D1, D2.
- persistance-snapshots › Un snapshot d'un format antérieur reste lisible, sans étendue : D3.
- persistance-snapshots › Une étendue englobante invalide est écartée et comptée : D4.
- recherche-semantique › Le document CHUNK d'une déclaration couvre son étendue quand elle est connue : D5.
- recherche-semantique › L'absence d'étendue garde l'extrait actuel et se déclare : D5, D6.

## Objectifs et non-objectifs

Objectif : que MINOS connaisse l'étendue d'une déclaration quand un provider la prouve. Non-objectif : en inventer une quand il ne la prouve pas.

## Responsabilités et frontières des composants

- `minos-domain` : `Symbol` gagne une étendue facultative, de type `SymbolLocation` ; un constructeur de compatibilité
  garde les appels existants.
- `minos-provider-scip` : `ScipRangeMapper` lit aussi l'étendue englobante ; `ScipIngestionAdapter` la valide contre la
  plage du nom et alimente `ScipIngestionReport`.
- `minos-storage` : `SnapshotCodecV4` écrit l'étendue ; `KnowledgeSnapshotCodecs` écrit en 4, sinon en 2, et lit 1 à 4.
- `minos-application` : `SemanticDocumentFactory` choisit l'étendue quand elle existe.

Le champ est neutre (ARCH-0064) : rien dans le domaine ne nomme SCIP.

## Modèle de domaine et invariants

Voir le classDiagram. Invariants : l'étendue, quand elle existe, est dans le même fichier que l'emplacement et le contient ; son absence est un état valide.

## Traitements et interactions

Voir la vue de séquence (ingestion) et la vue d'activité (validation).

## États et transitions

Non applicable.

## Contrats d'interface

Aucune option nouvelle. `minos_semantic_index_status` et ses équivalents peuvent porter la limitation `DECLARATION_EXTENTS_NOT_PROVIDED_CHUNKS_COVER_NAME_LINES_ONLY`. Le contenu et les lignes des documents `CHUNK` rendus par la recherche changent.

## Persistance et intégrité

Format 4 du snapshot de connaissance : le format 3 plus, par symbole, un indicateur de présence et, s'il est posé, les
quatre entiers de l'étendue (lignes et colonnes de début et de fin). Le fichier et l'encodage de position sont ceux de
l'emplacement. Écriture en 4, sauf un snapshot dont une chaîne porte un surrogate isolé, écrit en 2 et sans étendue
(DATA-0090, point 7) ; lecture de 1 à 4 ; aucun snapshot existant n'est réécrit, il est remplacé à
l'indexation suivante. PostgreSQL : charge utile encodée par le même codec, aucun pas de migration de schéma. Voir
l'erDiagram.

## Transactions, concurrence et idempotence

Inchangé : publication atomique du snapshot (DATA-0006) ; le format ne change rien au pointeur actif.

## Sécurité et isolation

- Un index SCIP vient d'un provider exécuté sur du code non fiable : l'étendue est une donnée hostile. Elle est bornée
  par les limites d'ingestion existantes, validée (contient le nom, fin après début) et écartée sinon, sans échec.
- Un `CHUNK` plus long reste coupé au budget existant : aucun document ne grossit sans borne.
- Aucune sortie nouvelle ne porte de chemin.

## Erreurs et reprise

Étendue invalide : écartée et comptée. Format inconnu : refus existant. Un MINOS antérieur devant un snapshot de format 4 : même refus, à documenter dans les notes de version.

## Observabilité

`ScipIngestionReport` compte les étendues gardées et écartées ; la limitation de l'état sémantique dit quand aucune étendue n'est disponible.

## Performance et mesure

Taille du snapshot : un indicateur et quatre entiers de plus par symbole situé, à mesurer. Index sémantique : les
`CHUNK` grossissent jusqu'au budget, donc plus de texte à vectoriser et à garder en mémoire dans le corpus hybride.
Stratégie de mesure, sans seuil inventé : taille du snapshot, durée de synchronisation sémantique et poids du corpus
(`HybridCorpusWeightTest`), avant et après, sur le corpus du banc (tâche 3.3). [Question] : surcoût acceptable ou non,
au jugement du propriétaire.

## Compatibilité, migration et retour arrière

**Rupture descendante.** Montée : aucune action ; les snapshots de format 3 se lisent et sont remplacés à l'indexation
suivante ; les index sémantiques se reconstruisent une fois. Descente : un MINOS antérieur refuse un snapshot de
format 4 ; il faut réindexer avec l'ancienne version (procédure à écrire dans les notes de version). Runtime Docker :
la qualification d'upgrade A→B, contrôle exigé d'une pull request, part du `main` d'avant, qui écrit en format 3.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Par quels modules l'étendue passe-t-elle, de l'index à la recherche ? | Providers et ingestion, Persistance et secrets, Sémantique | les cinq exigences | `docs/architecture/diagrams/capacites/persistance-snapshots.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Quand l'étendue est-elle lue, validée, écrite et relue ? | les mêmes | persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée | même dossier |
| Activité ou décision | flowchart (activité) | Quand une étendue englobante est-elle gardée ou écartée ? | Providers et ingestion | persistance-snapshots › Une étendue englobante invalide est écartée et comptée | même dossier |
| Domaine | classDiagram (UML) | Que gagne le modèle `Symbol` ? | minos-domain | persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Que contient un symbole au format 4 ? | Persistance et secrets | persistance-snapshots › Un snapshot d'un format antérieur reste lisible, sans étendue | même dossier |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun acteur ni cas nouveau hors celui de la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Par quels modules l'étendue passe-t-elle, de l'index à la recherche ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les cinq exigences du delta

```mermaid
flowchart LR
  subgraph providers["Providers et ingestion : minos-provider-scip"]
    mapper["ScipRangeMapper"]
    adapter["ScipIngestionAdapter"]
  end
  subgraph domaine["minos-domain"]
    symbol["Symbol : emplacement, étendue (cible)"]
  end
  subgraph persistance["Persistance et secrets : minos-storage"]
    codec["SnapshotCodecV4 (cible)"]
  end
  subgraph semantique["Sémantique : minos-application"]
    factory["SemanticDocumentFactory"]
  end
  mapper --> adapter
  adapter --> symbol
  symbol --> codec
  codec --> factory
```

### Quand l'étendue est-elle lue, validée, écrite et relue ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée

```mermaid
sequenceDiagram
  autonumber
  participant I as ScipIngestionAdapter
  participant M as ScipRangeMapper
  participant S as store de snapshots
  participant C as SnapshotCodecV4
  participant F as SemanticDocumentFactory
  I->>M: plage du nom
  M-->>I: emplacement
  I->>M: étendue englobante
  alt absente ou invalide
    M-->>I: rien, étendue écartée comptée
  else valide
    M-->>I: étendue
  end
  I->>S: publier symboles
  S->>C: encoder au format 4
  F->>S: lire le snapshot actif
  S->>C: décoder (format 1 à 4)
  C-->>F: symboles, avec ou sans étendue
  F->>F: CHUNK sur l'étendue, sinon extrait actuel
```

### Quand une étendue englobante est-elle gardée ou écartée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : persistance-snapshots › Une étendue englobante invalide est écartée et comptée

```mermaid
flowchart TD
  d(["Occurrence de définition"]) --> p{"Étendue englobante présente ?"}
  p -->|"non"| sans(["Symbole sans étendue"])
  p -->|"oui"| l{"Lisible par ScipRangeMapper ?"}
  l -->|"non"| ecarte["Écartée, comptée"]
  l -->|"oui"| o{"Fin après le début, et plage du nom contenue ?"}
  o -->|"non"| ecarte
  o -->|"oui"| garde(["Symbole avec étendue"])
  ecarte --> sans
```

### Que gagne le modèle Symbol ?

Type : classDiagram (UML, classes) · Portée : existant et cible · Exigences : persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée

```mermaid
classDiagram
  class Symbol {
    <<record>>
    +String id
    +String fileId
    +SymbolLocation location
    +SymbolLocation extent
  }
  class SymbolLocation {
    <<record>>
    +String fileId
    +int startLine
    +int startColumn
    +int endLine
    +int endColumn
  }
  Symbol --> "0..1" SymbolLocation : location
  Symbol --> "0..1" SymbolLocation : extent
```

Le composant `extent` est la cible, facultatif ; son nom est proposé. `location` garde son sens : la plage du nom.

### Que contient un symbole au format 4 ?

Type : erDiagram (entité-relation) · Portée : cible · Exigences : persistance-snapshots › Un snapshot d'un format antérieur reste lisible, sans étendue

```mermaid
erDiagram
  SNAPSHOT_V4 ||--o{ SYMBOL : contient
  SYMBOL ||--o| LOCATION : "plage du nom"
  SYMBOL ||--o| EXTENT : "étendue, facultative"
  SYMBOL {
    string id
    string fileId
    bool hasExtent
  }
  LOCATION {
    int startLine
    int startColumn
    int endLine
    int endColumn
  }
  EXTENT {
    int startLine
    int startColumn
    int endLine
    int endColumn
  }
```

Dessin du contenu logique, pas de la disposition binaire, que fixera `SnapshotCodecV4`.

## Décisions

### D1 — Une étendue facultative sur `Symbol`, de type `SymbolLocation`

[Proposition — décision du propriétaire, par ADR] Réutilise un type existant et garde `location` intact pour la
navigation. Alternative : stocker l'étendue dans les occurrences, qui grossirait chaque occurrence pour une donnée propre
aux définitions.

### D2 — Format 4, écrit par défaut, lu avec 1 à 3

[Proposition — décision du propriétaire, par ADR] Un champ facultatif ne peut pas entrer dans le format 3 sans le rendre
illisible aux versions actuelles de toute façon ; un numéro neuf rend le refus explicite. Compromis : rupture descendante.

### D3 — Aucune réécriture des snapshots existants

[Proposition] Un snapshot de format 3 est lu tel quel et remplacé par l'indexation suivante : pas de migration à écrire
ni à interrompre.

### D4 — Valider, écarter, compter

[Décision de conception] Une étendue fausse ferait indexer le mauvais code ; l'écarter revient au comportement actuel.

### D5 — Le `CHUNK` prend l'étendue, sous le budget existant

[Proposition] `CHUNK_MAX_TOKENS` ne change pas. La version des documents passe à 2, mécanisme déjà prévu pour tout
changement de contenu.

### D6 — L'absence d'étendue est déclarée au niveau de l'index

[Proposition] Une limitation dans l'état sémantique, pas dans chaque résultat.

## Qualification des capacités

Qualifiée pour scip-typescript 0.4.0 sur les fixtures (57 définitions sur 96). Non qualifiée pour les autres providers tant que la tâche 1.2 n'a pas mesuré leur sortie ; pour eux, le comportement reste celui d'aujourd'hui, déclaré.

## Risques et compromis

- [Risque] Rupture descendante du format → ADR, note de version, qualification d'upgrade rejouée.
- [Risque] Index sémantiques plus lourds et synchronisation plus longue → mesure avant et après (tâche 3.3), décision du propriétaire.
- [Risque] Les classements changent → goldens et classement figé relus ; à appliquer après `segmenter-les-identifiants-de-la-recherche-hybride` pour ne régénérer qu'une fois si possible.
- [Risque] Un provider émet une étendue fausse → validation et compteur.

## Vérification

`./mvnw -B -ntp verify` complet sur le poste (format persisté et plusieurs modules) ; fixtures de formats ; `python scripts/quality/check-semantic-retrieval-consistency.py` ; `python .claude/scripts/run_gates.py` ; qualification d'upgrade Docker A→B par le contrôle exigé de la pull request.

## Documentation durable à mettre à jour

ADR de données nouveau et index des ADR ; `docs/developer/indexing-and-storage.md`, `docs/developer/domain-model.md`, `docs/developer/semantic-hybrid-intelligence.md`, `docs/developer/polyglot-providers.md` (couverture par provider), notes de version (rupture), dossiers `persistance-snapshots.md` et `recherche-semantique.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| persistance-snapshots › L'étendue d'une déclaration fournie par le provider est persistée | Définition avec étendue ; Définition sans étendue | D1, séquence, classes | 2.1, 2.2 | à écrire |
| idem | Aller-retour par chaque backend ; Fixture de format 4 figée | D2, entité-relation | 2.3, 2.4 | à écrire |
| persistance-snapshots › Un snapshot d'un format antérieur reste lisible, sans étendue | les trois scénarios | D2, D3 | 2.3, 2.4 | fixtures existantes, à étendre |
| persistance-snapshots › Une étendue englobante invalide est écartée et comptée | les trois scénarios | D4, activité | 2.1, 2.2 | à écrire |
| recherche-semantique › Le document CHUNK d'une déclaration couvre son étendue quand elle est connue | les trois scénarios | D5 | 3.1, 3.2 | à écrire |
| recherche-semantique › L'absence d'étendue garde l'extrait actuel et se déclare | les trois scénarios | D5, D6 | 3.1, 3.2 | à écrire |

## Questions ouvertes

- **Bloquante** : D5 dégrade la recherche par nom de type, au-delà des seuils du propriétaire (rappel et rang réciproque
  non dégradés). Mesure du 2026-12-27, 200 noms de types, 90 % des fichiers du corpus du banc, `local-hash` à
  64 dimensions, médiane de quatre passes : avec index sémantique, rappel à 10 de 0,838 à 0,790 et rang réciproque de
  0,415 à 0,360 ; sans index, rappel de 0,995 à 0,990. Les seuils de taille et de durée sont tenus. Options : (a) garder
  l'étendue au format 4 et le `CHUNK` actuel, sans D5 ni D6 ; (b) ne prendre l'étendue que des déclarations qui ne sont
  pas des types, puis mesurer de nouveau ; (c) accepter la perte, contre un rappel meilleur sur les textes de corps.
  Recommandation : (b), si la mesure tient les seuils.
- Le format 4 demande un ADR qui remplace DATA-0085. DATA-0090 en est le projet ; il n'est pas au registre : aucune tâche
  de code ne se livre avant qu'il y soit accepté.
- Non bloquante : couverture de `enclosing_range` par provider (tâche 1.2) ; un provider qui ne l'émet pas garde le
  comportement actuel.
