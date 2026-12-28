**Profil :** complet — un format persisté change et le modèle de domaine gagne une donnée.

## Contexte

**Suspendu** le 28 décembre 2026 par décision du propriétaire. Conditions de reprise : `proposal.md` (Suspension). Les faits
ci-dessous datent du commit indiqué ; ils sont à relire à la reprise.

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

### Résultats du 27 décembre 2026

[Existant vérifié] Mesure de l'essai, faite sur la branche locale `fury/AUDIT-S31-S32-lire-l-etendue-d-une-declaration` (non
fusionnée). Corpus : 90 % des fichiers d'un index scip-java 0.13.1 de MINOS, 73 450 symboles, 148 457 documents ; 200 noms de
types ; `local-hash` à 64 dimensions ; quatre paires de processus alternées ; médiane [étendue].

| Mesure | Avant | Après | Seuil | Verdict |
|---|---|---|---|---|
| Rappel à 10, sans index sémantique | 0,995 [0,995-0,995] | 0,990 [0,985-0,990] | non dégradé | **dépassé** |
| Rang réciproque, sans index | 0,661 [0,657-0,665] | 0,662 [0,652-0,665] | non dégradé | tenu |
| Rappel à 10, avec index | 0,838 [0,835-0,840] | 0,790 [0,780-0,805] | non dégradé | **dépassé** |
| Rang réciproque, avec index | 0,415 [0,397-0,417] | 0,360 [0,355-0,377] | non dégradé | **dépassé** |
| Poids du corpus hybride | 229 142 394 octets | 226 249 325 (−1,3 %) | +50 % | tenu |
| Durée d'une requête, sans index | 17,2 ms | 14,2 ms (−17 %) | +25 % | tenu |
| Durée d'une requête, avec index | 525 ms | 506 ms (−4 %) | +25 % | tenu |
| Synchronisation sémantique | 14,65 s | 14,55 s (−0,7 %) | +25 % | tenu |
| Taille du snapshot | 395 398 358 octets | 396 571 648 (+0,3 %) | +10 % | tenu |
| Tas d'une vue rapporté à son fichier | 1,09 | 1,10 | 1,25 (DATA-0090, point 13) | tenu |

Second jeu, 116 requêtes tirées de commentaires de corps, rappel à 10 / rang réciproque :

| Condition | Avant | Après |
|---|---|---|
| Sans index | 0,759 / 0,712 | 1,000 / 0,991 |
| Avec index, 64 dimensions | 0,707 / 0,688 | 0,853 / 0,622 |
| Avec index, 384 dimensions, 40 % des fichiers | 0,745 / 0,710 | 1,000 / 0,975 |

À 384 dimensions et 40 % des fichiers, les noms de types passent de 0,975 / 0,661 à 0,960 / 0,629.

Part des définitions qui portent une étendue : scip-java 0.13.1, 76 906 sur 82 088 (93,7 %) ; scip-typescript 0.4.0, 57 sur
96 (59,4 %) ; autres providers, non mesuré.

### Cause probable

[Proposition] Hypothèse, tirée d'un essai hors dépôt en une seule passe, sur les mêmes requêtes. Deux faits la soutiennent.
Sans index sémantique, la perte est presque nulle : lire le corps ne casse pas la recherche par mots. Et l'index sémantique
abaisse déjà le rappel **avant** ce changement, de 0,995 à 0,838. La somme pondérée donne la moitié du score à une
similarité que le corps d'une méthode rend plus diffuse.

| Essai hors dépôt, étendue lue, rappel à 10 / rang réciproque | Noms de types, 384 dim. | Commentaires, 384 dim. |
|---|---|---|
| Fusion linéaire, extrait actuel (référence) | 0,890 / 0,445 | 0,767 / 0,723 |
| Fusion linéaire | 0,860 / 0,414 | 0,983 / 0,926 |
| Fusion par rang, poids 2:1 | 1,000 / 0,687 | 1,000 / 0,718 |
| Fusion linéaire, étendue refusée aux types | 0,860 / 0,406 | 0,983 / 0,922 |

La dernière ligne ne soutient pas l'option « ne pas prendre l'étendue des types » : elle ne récupère rien. La fusion par rang
rattrape les noms de types, mais reste derrière la fusion linéaire en rang réciproque sur les commentaires.

Autre effet à surveiller, vu dans les goldens de l'essai : trois méthodes passent du `CHUNK` au `SYMBOL` pour une même
requête, parce que l'extrait de l'étendue ne contient plus le nom de la classe qui se trouvait dans les deux lignes de
contexte.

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

- **Bloquante, à la reprise** : les seuils sont-ils tenus avec le classement alors en vigueur ? Mesure : tâches 1.5 et 3.4.
  Si un seuil est dépassé, la décision revient au propriétaire : garder l'étendue au format 4 sans D5 ni D6, accepter la
  perte, ou abandonner. L'option « étendue sauf pour les types » n'est plus recommandée : l'essai ne la soutient pas.
- **Bloquante, à la reprise** : le format 4 demande un ADR qui remplace DATA-0085. DATA-0090 en est le projet ; il n'est pas
  au registre. Aucune tâche de code ne se livre avant qu'il y soit accepté.
- Non bloquante : couverture de `enclosing_range` par provider (tâche 1.2) ; un provider qui ne l'émet pas garde le
  comportement actuel.
