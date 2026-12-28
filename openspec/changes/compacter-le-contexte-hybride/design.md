**Profil :** complet — les contrats du MCP, de la CLI et de l'API Java s'étendent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Sémantique et explorateur » (vue), « Surfaces et contrats »
(argument, champ, interface), « Qualité et gouvernance » (condition de livraison).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Lecture du code ; aucun build lancé.

| Fait | Preuve |
|---|---|
| Budget : contenus plus 32 tokens forfaitaires | `minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java:27`, `Selection#add` |
| Bornes : 1 à 100 documents, 128 à 65 536 tokens, 32 à `maxTokens` par document ; défauts 10, 4 000, 800 | `HybridContextBuilder.java:106-123` |
| Un document par symbole, omission déclarée | `HybridContextBuilder.java:53-104` |
| Le rendu MCP est un JSON déterministe | `minos-application/src/main/java/com/minos/output/SemanticAnalysisResultRenderer.java#renderContext` |
| La CLI construit sa propre réponse, mêmes champs | `minos-cli/src/main/java/com/minos/cli/command/IdeIntelligenceCommand.java#context` |
| `com.minos.output` dépend déjà de `com.minos.application.semantic` | `SemanticAnalysisResultRenderer.java:3-5` |
| Un extrait prend deux lignes de contexte de chaque côté, et en perd si 768 tokens ne suffisent pas | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:134-139`, `minos-application/src/main/java/com/minos/context/LocalSourceReader.java:94-112` |
| Un document garde les lignes de la **déclaration**, pas celles de l'extrait ; sans source, un `CHUNK` porte le texte du symbole | `SemanticDocumentFactory.java:104-111` |
| Les DTO de l'API Java sont des records publics | `minos-api/src/main/java/com/minos/api/SemanticCodeIntelligenceApi.java:162-191` |
| Une capacité Java nouvelle a déjà pris une interface séparée | `minos-api/src/main/java/com/minos/api/SemanticExplorationApi.java:16` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « contexte borné avant retour » ne borne pas la réponse | BE-0089, point 16 | `HybridContextBuilder.java:27` | Compteur dans la vue complète, borne réelle dans la vue compacte |

## Exigences couvertes

- recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code : D1.
- recherche-semantique › La vue compacte ne réunit que des extraits dont les lignes communes sont identiques : D2.
- recherche-semantique › Le budget de la vue compacte borne toute la réponse : D3.
- recherche-semantique › La vue compacte n'est livrée que sur un gain mesuré : D5.
- surfaces-publiques › Le contexte hybride annonce la taille de sa réponse entière : D4.
- surfaces-publiques › La vue compacte du contexte hybride s'obtient sur demande : D4, D6.

## Objectifs et non-objectifs

Objectif : moins de tokens pour les mêmes fichiers utiles. Non-objectif : changer le classement ou la sélection.

## Responsabilités et frontières des composants

- `HybridContextBuilder` : inchangé. Il sélectionne et déduplique pour les deux vues.
- `HybridContextCompactor` (nouvelle classe, `com.minos.output`) : prend un `ContextResponse`, réunit, borne, rend un `CompactContext`.
- `CompactContext` (nouveau record, même package) : la vue, avec sa forme JSON canonique.
- `SemanticAnalysisResultRenderer` : ajoute `estimatedResponseTokens` à la vue complète.
- `CompactContextApi` et `LocalCompactContextApi` (`minos-api`) : accès Java.

Placer la vue dans `com.minos.output` évite un cycle : ce package lit déjà la sémantique, l'inverse n'existe pas.

## Modèle de domaine et invariants

Voir le classDiagram. Invariants : un symbole n'est rendu qu'une fois ; l'ordre est celui du classement ; tout contenu rendu
est une suite de lignes d'un document sélectionné ; l'estimation du JSON ne dépasse pas `maxTokens`.

## Traitements et interactions

Voir la séquence et l'activité.

## États et transitions

Non applicable : calcul sans état.

## Contrats d'interface

| Élément | Avant | Après |
|---|---|---|
| `minos_hybrid_context`, argument `view` | absent, donc refusé | `full` (défaut) ou `compact` |
| `minos ide hybrid-context --view` | absent | mêmes valeurs |
| `estimatedResponseTokens` | absent | entier, dans les deux vues |
| `maxTokens`, vue complète | borne les contenus | inchangé |
| `maxTokens`, vue compacte | — | borne toute la réponse |

Réponse compacte :

```json
{"contractVersion":"1","view":"compact","mode":"HYBRID_CONTEXT","projectId":"…","snapshotId":"…",
 "rankingMode":"LEXICAL_GRAPH_SEMANTIC","maxTokens":4000,"truncated":false,
 "items":[{"kind":"CHUNK","fileId":"src/Exemple.java","startLine":10,"endLine":12,
   "symbolIds":["…","…"],"content":"…","truncated":false}],
 "limitations":["…"],"estimatedResponseTokens":512}
```

`rankingMode` est celui des éléments sélectionnés, le même pour tous. `ContextResponse` ne le porte pas : sans élément, il est
absent, et les limitations disent si le signal sémantique manquait. `contractVersion` est rendu avec la valeur que porte la vue complète. L'enveloppe MCP du protocole n'est pas comptée.

## Persistance et intégrité

Non applicable : aucune donnée écrite.

## Transactions, concurrence et idempotence

Même requête, même snapshot, même réponse. Aucun état partagé.

## Sécurité et isolation

Aucune donnée nouvelle ne sort : la vue compacte est un sous-ensemble de la vue complète, plus une réunion de textes déjà
rendus. Aucune lecture de source ajoutée.

## Erreurs et reprise

Valeur de `view` inconnue et budget trop petit : `UsageException`, donc message visible du client MCP et code 2 de la CLI,
comme les autres bornes.

## Observabilité

`estimatedResponseTokens` et `truncated` dans la réponse.

## Performance et mesure

Le coût est celui d'un second rendu JSON. La mesure décide : réduction médiane de `estimatedResponseTokens` et écart de
rappel des fichiers attendus parmi les éléments rendus, à arguments par défaut, sur la partition réservée. Seuils :
[Décision] du propriétaire, 28 décembre 2026.

## Compatibilité, migration et retour arrière

Additif. Un client qui valide strictement la réponse voit un champ de plus dans la vue complète, comme ARCH-0016 l'admet.
Retour arrière : ne pas demander la vue.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où la vue compacte est-elle construite, sans cycle ? | Sémantique, Surfaces | recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment une vue compacte est-elle rendue, et quand est-elle refusée ? | Sémantique, Surfaces | surfaces-publiques › La vue compacte du contexte hybride s'obtient sur demande | même dossier |
| Activité ou décision | flowchart (activité) | Quand deux extraits sont-ils réunis, et que retire-t-on d'abord ? | Sémantique | recherche-semantique › La vue compacte ne réunit que des extraits dont les lignes communes sont identiques ; › Le budget de la vue compacte borne toute la réponse | même dossier |
| Domaine | classDiagram (UML) | Que porte la vue compacte ? | Sémantique, Surfaces | recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : calcul sans état |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune donnée écrite |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance nouvelle entre packages ni modules |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil ni commande nouveaux, un argument de plus |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable |  |  |  |

### Où la vue compacte est-elle construite, sans cycle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats"]
    mcp["MinosMcpTools"]
    cli["IdeIntelligenceCommand"]
    api["LocalCompactContextApi (cible)"]
  end
  subgraph sortie["com.minos.output"]
    rendu["SemanticAnalysisResultRenderer"]
    compact["HybridContextCompactor (cible)"]
    vue["CompactContext (cible)"]
  end
  subgraph semantique["com.minos.application.semantic"]
    builder["HybridContextBuilder"]
  end
  estimateur["TokenEstimator"]
  mcp --> builder
  cli --> builder
  mcp --> rendu
  mcp -.-> compact
  cli -.-> compact
  api -.-> compact
  api -.-> builder
  compact -.-> vue
  compact -.->|"lit ContextResponse"| builder
  compact -.-> estimateur
  rendu -.-> estimateur
```

### Comment une vue compacte est-elle rendue, et quand est-elle refusée ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › La vue compacte du contexte hybride s'obtient sur demande

```mermaid
sequenceDiagram
  autonumber
  participant A as Assistant
  participant M as MinosMcpTools
  participant B as HybridContextBuilder
  participant C as HybridContextCompactor
  A->>M: minos_hybrid_context, view compact
  alt view inconnue
    M-->>A: erreur d'usage, deux valeurs admises
  else view admise
    M->>B: build
    B-->>M: documents choisis, dans l'ordre du classement
    M->>C: compact
    alt enveloppe plus grande que maxTokens
      C-->>M: erreur d'usage, minimum nécessaire
      M-->>A: erreur d'usage
    else
      C-->>M: vue bornée
      M-->>A: réponse et estimatedResponseTokens
    end
  end
```

### Quand deux extraits sont-ils réunis, et que retire-t-on d'abord ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : recherche-semantique › La vue compacte ne réunit que des extraits dont les lignes communes sont identiques ; recherche-semantique › Le budget de la vue compacte borne toute la réponse

```mermaid
flowchart TD
  debut(["Extrait suivant du classement"]) --> connu{"CHUNK entier, aux lignes exactes connues ?"}
  connu -->|"non"| seul["Élément à part"]
  connu -->|"oui"| recouvre{"Recouvre un extrait gardé du même fichier ?"}
  recouvre -->|"non"| seul
  recouvre -->|"oui"| meme{"Toutes les lignes communes identiques ?"}
  meme -->|"non"| seul
  meme -->|"oui"| taille{"Réunion dans maxTokensPerDocument ?"}
  taille -->|"non"| seul
  taille -->|"oui"| reuni["Réunir à la place du mieux classé"]
  seul --> budget{"Réponse JSON dans maxTokens ?"}
  reuni --> budget
  budget -->|"oui"| fin(["Rendre"])
  budget -->|"non, plusieurs éléments"| retire["Retirer le dernier élément"]
  retire --> budget
  budget -->|"non, un seul élément"| coupe["Raccourcir son contenu, ou refuser"]
  coupe --> fin
```

Le contrôle de budget se fait une fois tous les extraits traités.

### Que porte la vue compacte ?

Type : classDiagram (UML, classes) · Portée : existant et cible · Exigences : recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code

```mermaid
classDiagram
  class ContextResponse {
    <<record>>
    +int maxTokens
    +int usedTokens
    +List items
  }
  class CompactContext {
    <<record>>
    +String projectId
    +String snapshotId
    +String rankingMode
    +int maxTokens
    +int estimatedResponseTokens
    +boolean truncated
    +List limitations
  }
  class CompactItem {
    <<record>>
    +String kind
    +String fileId
    +int startLine
    +int endLine
    +List symbolIds
    +String content
    +boolean truncated
  }
  class HybridContextCompactor {
    +compact(ContextResponse, int maxTokensPerDocument) CompactContext
  }
  HybridContextCompactor ..> ContextResponse
  HybridContextCompactor ..> CompactContext
  CompactContext "1" *-- "*" CompactItem
```

## Décisions

### D1 — Un sous-ensemble fixe, pas une liste de champs à la carte

[Proposition] `symbolIds` reste, pour enchaîner avec les outils de symbole. Une vue dont l'appelant choisit les champs
multiplierait les contrats à tenir.

### D2 — Les lignes rendues restent celles des déclarations

[Proposition] Le document ne garde pas les lignes réelles de son extrait. La réunion les recalcule : début
`max(1, startLine − 2)`, et nombre de lignes attendu `endLine + 2 − début + 1`. Si le contenu n'a pas ce nombre de lignes
(contexte perdu, fin de fichier, repli sur le texte du symbole), les lignes exactes sont inconnues et l'extrait reste seul.
La constante 2 est partagée avec `SemanticDocumentFactory`, pas recopiée : la reprise de `lire-l-etendue-d-une-declaration`
change l'étendue de l'extrait, et la réunion devra la suivre. Alternative écartée : relire les sources, qui peuvent avoir
changé depuis l'index.

### D3 — Le budget de la vue compacte est un budget de réponse

[Proposition] C'est ce qu'un appelant attend de `maxTokens`, et la vue est nouvelle : aucun client n'est surpris. La
sélection reste celle du constructeur actuel, puis la vue retire depuis la fin.

### D4 — La vue complète garde `maxTokens` et gagne un compteur

[Proposition] Retenue par le coordinateur, réversible, **pas une décision du propriétaire**. Borner la réponse entière de
la vue actuelle rendrait moins de documents aux clients existants, sans qu'ils l'aient demandé.

### D5 — Seuils de livraison

[Décision] Propriétaire, 28 décembre 2026 : au moins 20 % de tokens en moins, au plus 2 points de rappel perdus.
[Proposition] lecture de ces seuils, réversible : réduction médiane par requête ; rappel moyen sur les requêtes réservées
qui ont une réponse attendue ; chaque fournisseur de référence. Avec une quarantaine de requêtes, une seule perdue pèse
plus de 2 points : en pratique, aucune ne doit l'être.

### D6 — Interface Java séparée

[Existant vérifié] `SemanticExplorationApi` a suivi ce chemin. Une méthode de plus dans une interface publique casse ses
implémentations, un composant de plus dans un record casse ses constructeurs.

### D7 — Recherche d'une solution existante

[Existant vérifié] `TokenEstimator` et `DeterministicJson` suffisent. Aucune dépendance ajoutée.

## Qualification des capacités

Vue compacte : absente jusqu'à la mesure ; qualifiée ensuite pour Java et TypeScript, sur le corpus versionné. L'estimation
de tokens est une approximation à quatre octets par token, pas le compte d'un modèle.

## Risques et compromis

- [Risque] Le gain mesuré est inférieur à 20 % : les documents réels sont plus longs que ceux de la référence → la vue n'est pas publiée, le compteur l'est ; le résultat est consigné.
- [Compromis] L'agent ne voit plus pourquoi un élément est classé → la vue complète reste le défaut.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-api,minos-bootstrap,minos-app -am test` ; goldens
`mcp-all-tools`, descripteurs MCP et `cli-semantic` ; `check-retrieval-corpus.py` et son auto-test ;
`python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

Dossiers `recherche-semantique.md` et `surfaces-publiques.md` ; `docs/user/mcp.md`, `docs/user/cli.md`,
`docs/user/java-api.md`, `docs/developer/public-surfaces.md` ; notes de version ; ROADMAP.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le contexte hybride annonce la taille de sa réponse entière | les deux scénarios | D4 | 1.1, 1.2 | à écrire |
| recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code | les quatre scénarios | D1, classes | 2.1, 2.2, 3.1 | à écrire |
| recherche-semantique › La vue compacte ne réunit que des extraits dont les lignes communes sont identiques | les cinq scénarios | D2, activité | 2.1, 2.2 | à écrire |
| recherche-semantique › Le budget de la vue compacte borne toute la réponse | les trois scénarios | D3, activité | 2.1, 2.2 | à écrire |
| surfaces-publiques › La vue compacte du contexte hybride s'obtient sur demande | les quatre scénarios | D6, séquence | 3.1, 3.2 | à écrire |
| recherche-semantique › La vue compacte n'est livrée que sur un gain mesuré | les quatre scénarios | D5 | 4.1, 4.2 | à écrire, auto-test |

## Questions ouvertes

Aucune.
