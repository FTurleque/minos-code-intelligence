**Profil :** complet — le classement rendu, un réglage d'opérateur et des valeurs publiques changent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Sémantique et explorateur » (classement), « Surfaces et contrats »
(noms rendus), « Distribution » (variable des fichiers compose), « Qualité et gouvernance » (condition de promotion).
Dépend de `mesurer-la-pertinence-sur-un-corpus-annote`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Lecture du code ; aucun build lancé. `S` désigne
`minos-application/src/main/java/com/minos/application/semantic/`.

| Fait | Preuve |
|---|---|
| Fusion linéaire de trois scores, bornée à [0, 1] | `S/HybridSearchService.java:89-91` |
| Le signal de graphe ne vaut que pour un document `SYMBOL` | `S/HybridSearchService.java:87-88` |
| La profondeur sémantique dépend de `limit` : `max(limit × 10, min(documents, 200))`, 1 000 au plus | `S/HybridSearchService.java:188` |
| `semanticScores` ne lit que `hits()` ; les limitations sont perdues | `S/HybridSearchService.java:189-193` |
| Les métadonnées, puis les documents d'un corpus absent du cache, sont lus après l'état, chacun par `orElseThrow()` | `S/HybridSearchService.java:66-71`, `:163-164` (`corpus`) |
| Le corpus garde, par terme, la liste des documents : la fréquence s'en déduit | `S/LexicalCorpus.java:24-26`, `:106` |
| `lexicalBaseline` rend le signal lexical seul | `S/HybridSearchService.java:119-135` |
| Un réglage inconnu du fournisseur sémantique est refusé au démarrage | `minos-application/src/main/java/com/minos/application/MinosApplicationRuntimeConfiguration.java`, `configureSemanticProvider` |
| Le classement actuel est figé octet pour octet | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridRankingEquivalenceTest.java` |
| Les parts 50 / 35 / 15 % sont écrites en dur dans la page | `minos-explorer/src/main/resources/com/minos/explorer/web/app.js:376`, `index.html:58` |
| Les valeurs de `scoreKind` sont tenues par deux tests de contrat | `minos-explorer/src/test/java/com/minos/explorer/ExplorerContractValuesTest.java:45`, `minos-api/src/test/java/com/minos/api/SemanticExplorationApiContractTest.java:283` |

### Essai préalable, hors dépôt

[Proposition] Hypothèse, pas une preuve. Classes du HEAD, 90 % des fichiers de MINOS (scip-java 0.13.1), `local-hash`, une
seule passe, poids essayés sur les requêtes qui les jugent, aucune question en langage naturel. Rappel à 10 / rang
réciproque :

| Fusion, documents actuels | Noms de types, 64 dim. | Noms de types, 384 dim. | Commentaires, 64 dim. | Commentaires, 384 dim. |
|---|---|---|---|---|
| Linéaire (actuelle) | 0,850 / 0,434 | 0,890 / 0,445 | 0,716 / 0,689 | 0,767 / 0,723 |
| Structurée seule | 0,995 / 0,665 | 0,995 / 0,665 | 0,741 / 0,706 | 0,741 / 0,706 |
| Rang, poids 1:1 | 0,980 / 0,597 | 0,995 / 0,630 | 0,724 / 0,661 | 0,750 / 0,714 |
| Rang, poids 2:1 | 1,000 / 0,698 | 1,000 / 0,727 | 0,741 / 0,691 | 0,767 / 0,713 |
| Rang, poids 4:1 | 0,995 / 0,728 | 0,995 / 0,736 | 0,741 / 0,701 | 0,750 / 0,708 |

Deux lectures : la fusion par rang corrige les noms de types ; à 384 dimensions, elle perd un peu sur les commentaires. La
règle « aucune catégorie dégradée » peut donc refuser la promotion. La pondération par rareté n'a été essayée que dans la
fusion linéaire : neutre sur les types, favorable aux commentaires quand le document porte le corps.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| E2 : une sémantique annoncée disponible avec des scores nuls | dossier `recherche-semantique.md`, section Écarts | `S/HybridSearchService.java#semanticScores` | Corrigé ici |
| E4 : index supprimé entre deux lectures, exception | même dossier | `S/HybridSearchService.java:70-71`, `:163-164` | Corrigé ici, avec E2 |
| E5 : modèle injoignable, erreur sans repli | même dossier | `S/SemanticSearchService.java#queryVector` | Laissé tel quel, hors périmètre |
| `local-hash` pèse autant qu'un modèle appris | BE-0089, point 5 | `S/HybridSearchService.java:90` | Traité par la fusion par rang et la mesure par fournisseur |

## Exigences couvertes

- recherche-semantique › Le profil par rang fusionne deux classements au lieu de deux échelles : D1, D2.
- recherche-semantique › Un terme rare pèse plus qu'un terme fréquent dans le profil par rang : D3.
- recherche-semantique › L'opérateur choisit le profil de classement et la réponse le nomme : D4.
- recherche-semantique › Le profil linéaire garde son classement : D4.
- recherche-semantique › Le profil par défaut ne change que sur une comparaison favorable : D5.
- recherche-semantique › Une limitation de la recherche sémantique est reprise par la recherche hybride : D6.
- recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé : D3.
- recherche-semantique › Un index modifié pendant une requête reste détecté : D4, D6.
- surfaces-publiques › Le profil de classement hybride est le même et visible sur chaque surface : D4.
- exploration-semantique › L'explorateur décrit le score hybride du profil servi : D7.

## Objectifs et non-objectifs

Objectif : qu'activer la sémantique ne fasse plus perdre une réponse que les signaux structurés trouvent. Non-objectif :
régler finement des poids par langage ou par projet.

## Responsabilités et frontières des composants

- `HybridRankingProfile` (nouvelle énumération, même package) : `LINEAR`, `RANK_FUSION`, valeur lue, `rankingMode` rendu, constante `DEFAULT`.
- `RankFusion` (nouvelle classe, même package) : fusion de deux listes ordonnées, sans dépendance au magasin.
- `LexicalCorpus.Query` : gagne le signal pondéré ; le signal actuel reste, pour `linear` et `lexicalBaseline`.
- `HybridSearchService` : choisit le profil reçu à la construction, reprend les limitations.
- `MinosApplicationRuntimeConfiguration` : lit et refuse la variable.
- `scripts/quality/check-retrieval-corpus.py` : lit `DEFAULT` et exige les comparaisons.

Aucune dépendance de module nouvelle (ARCH-0068).

## Modèle de domaine et invariants

Voir le classDiagram. Invariants : la fusion ne lit que des rangs ; un document d'aucune des deux listes n'est pas rendu ; le
score est borné par construction.

## Traitements et interactions

Voir la séquence. Sous `rank-fusion`, les deux listes ont une profondeur fixe de 1 000, qui est
`SemanticSearchService.MAX_RESULTS` : le résultat pour `limit` 10 est le début de celui pour `limit` 50. La liste
sémantique ne garde que les similarités strictement positives, comme aujourd'hui.

## États et transitions

Non applicable : aucun cycle de vie. L'état `READY` de l'index est celui du dossier, vue V2.

## Contrats d'interface

| Élément | Avant | Après |
|---|---|---|
| `MINOS_HYBRID_RANKING_PROFILE` | absente | `linear`, `rank-fusion` ; vide ou absente : défaut ; autre : refus au démarrage |
| `rankingMode` | `LEXICAL_GRAPH_SEMANTIC`, `LEXICAL_GRAPH` | ajoute `RANK_FUSION_LEXICAL_GRAPH_SEMANTIC`, `RANK_FUSION_LEXICAL_GRAPH` |
| `score` | somme pondérée, 0 à 1 | sous `rank-fusion`, score de rang, 0 à 1 |
| `minimumScore` | borne la somme | borne le score rendu : sous `rank-fusion`, il coupe sur le rang, pas sur la ressemblance |
| `lexicalScore`, `graphScore`, `semanticScore`, `signals` | valeurs des signaux | inchangés de sens ; le lexical est pondéré par la rareté sous `rank-fusion` |
| `rankingProfile` dans `minos hybrid status` | absent | `linear` ou `rank-fusion` |
| `scoreKind` (explorateur) | `COSINE_SIMILARITY`, `HYBRID_SCORE` | ajoute `HYBRID_RANK_FUSION_SCORE` |

Le sens de `minimumScore` change avec le profil : la documentation et la description de l'outil MCP le disent. Le plugin
IntelliJ affiche ces valeurs sans les interpréter.

## Persistance et intégrité

Aucun format ne change ; aucun index n'est reconstruit. La fréquence des termes se lit dans les listes déjà en mémoire.

## Transactions, concurrence et idempotence

Le contrôle de cohérence de `SemanticSearchService` (trois tentatives) ne change pas ; son échec devient visible. Le corpus
en cache est le même pour les deux profils.

## Sécurité et isolation

Une variable d'opérateur, lue comme `MINOS_SEMANTIC_PROVIDER` ; le message de refus ne recopie que le nom de la variable et
les valeurs admises. Aucune sortie nouvelle ne porte de chemin.

## Erreurs et reprise

Valeur inconnue : refus au démarrage. Index changé, non prêt ou disparu : réponse structurée, limitation déclarée. Modèle
injoignable : erreur actuelle.

## Observabilité

`rankingMode` par résultat, `rankingProfile` dans l'état, limitations dans la réponse.

## Performance et mesure

Deux listes triées de 1 000 éléments au plus s'ajoutent. Mesure : `HybridSearchBenchmark` avant et après, même corpus en
cache. Seuil repris de la décision du propriétaire du 26 décembre 2026 pour la recherche hybride : durée de requête
+25 % au plus (`docs/project/sprints/campaigns/AUDIT-S31-S32.json`). [Proposition] l'appliquer ici, réversible.

## Compatibilité, migration et retour arrière

Additif. Retour arrière sans mise à jour : `MINOS_HYBRID_RANKING_PROFILE=linear`. Aucune donnée à migrer.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où le profil est-il choisi, appliqué et rendu ? | Sémantique, Surfaces, Qualité | recherche-semantique › L'opérateur choisit le profil de classement et la réponse le nomme | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment une requête est-elle classée par rang, et quand se replie-t-elle ? | Sémantique | recherche-semantique › Une limitation de la recherche sémantique est reprise par la recherche hybride | même dossier, évolution de la vue V1 |
| Activité ou décision | flowchart (activité) | Quand le profil par rang devient-il le défaut ? | Qualité et gouvernance | recherche-semantique › Le profil par défaut ne change que sur une comparaison favorable | même dossier |
| Domaine | classDiagram (UML) | Quels types portent la fusion ? | minos-application | recherche-semantique › Le profil par rang fusionne deux classements au lieu de deux échelles | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ajouté |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format persisté ne change |  |  |  |
| Packages | flowchart (packages) | Non applicable : deux types nouveaux dans un package existant |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande ni aucun outil nouveau |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : une variable de plus dans des services inchangés |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Où le profil est-il choisi, appliqué et rendu ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : recherche-semantique › L'opérateur choisit le profil de classement et la réponse le nomme

```mermaid
flowchart LR
  subgraph reglage["minos-application : composition"]
    config["MinosApplicationRuntimeConfiguration"]
  end
  subgraph semantique["Sémantique : com.minos.application.semantic"]
    profil["HybridRankingProfile (cible)"]
    hybride["HybridSearchService"]
    fusion["RankFusion (cible)"]
    lexical["LexicalCorpus"]
    recherche["SemanticSearchService"]
  end
  subgraph surfaces["Surfaces et contrats"]
    sorties["CLI, API Java, MCP, NEXUS, explorateur"]
  end
  subgraph qualite["Qualité et gouvernance"]
    gate["check-retrieval-corpus.py"]
  end
  config -.->|"lit ou refuse"| profil
  profil -.-> hybride
  hybride --> lexical
  hybride --> recherche
  hybride -.-> fusion
  sorties --> hybride
  gate -.->|"lit DEFAULT"| profil
```

### Comment une requête est-elle classée par rang, et quand se replie-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : recherche-semantique › Une limitation de la recherche sémantique est reprise par la recherche hybride

```mermaid
sequenceDiagram
  autonumber
  participant C as Surface
  participant H as HybridSearchService
  participant L as LexicalCorpus
  participant S as SemanticSearchService
  participant F as RankFusion
  C->>H: requête, limite
  H->>L: signal lexical pondéré
  L-->>H: classement structuré, avec le graphe
  H->>S: 1 000 voisins au plus
  alt index prêt et stable
    S-->>H: classement sémantique
    H->>F: deux classements
    F-->>H: score de rang
    H-->>C: résultats, semanticAvailable vrai
  else index changé, non prêt ou disparu
    S-->>H: limitation, aucun classement
    H->>F: classement structuré seul
    H-->>C: résultats, semanticAvailable faux, limitation reprise
  end
```

Le profil `linear` suit le même chemin et le même repli ; seule la combinaison finale diffère.

### Quand le profil par rang devient-il le défaut ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : recherche-semantique › Le profil par défaut ne change que sur une comparaison favorable

```mermaid
flowchart TD
  debut(["Profil par rang livré, défaut linear"]) --> dev["Choisir poids et rareté sur la partition de développement"]
  dev --> fige["Figer les valeurs dans le code"]
  fige --> reserve{"Partition réservée : favorable avec chaque fournisseur ?"}
  reserve -->|"non"| garde(["Défaut linear, résultat consigné"])
  reserve -->|"oui"| duree{"Durée de requête dans le seuil ?"}
  duree -->|"non"| garde
  duree -->|"oui"| promu(["Défaut rank-fusion, BE-0089 amendé"])
```

La partition réservée se lit une fois par jeu de valeurs figé. La relire après un nouveau réglage demande un corpus de
version 2.

### Quels types portent la fusion ?

Type : classDiagram (UML, classes) · Portée : existant et cible · Exigences : recherche-semantique › Le profil par rang fusionne deux classements au lieu de deux échelles

```mermaid
classDiagram
  class HybridRankingProfile {
    <<enumeration>>
    LINEAR
    RANK_FUSION
    +DEFAULT
    +rankingMode(boolean semanticAvailable) String
  }
  class RankFusion {
    +int DEPTH
    +score(int structuredRank, int semanticRank) double
  }
  class HybridHit {
    <<record>>
    +double score
    +String rankingMode
    +List signals
  }
  class HybridSearchService
  HybridSearchService --> HybridRankingProfile
  HybridSearchService ..> RankFusion
  HybridSearchService ..> HybridHit
```

## Décisions

### D1 — Fusion par rang réciproque pondérée

[Proposition] `score = Σ poids / (60 + rang)`, divisé par sa valeur maximale sur les classements disponibles. La constante
60 est celle de la publication d'origine de la méthode et n'est pas réglée. Le poids structuré se choisit parmi 1, 2, 4 et 8
contre 1, sur la partition de développement. Alternatives écartées : garder la somme avec d'autres poids, qui dépend encore
de l'échelle du modèle ; ne plus utiliser `local-hash`, qui règle ce cas et laisse le défaut entier avec un modèle appris.

### D2 — Classement structuré : la formule actuelle

[Proposition] `0.70 × lexical + 0.30 × graphe`, celle du repli d'aujourd'hui. Le graphe reste un départage de documents qui
ont un mot de la requête, jamais une liste à part.

### D3 — Rareté par la fréquence documentaire

[Proposition] `ln(1 + (N − n + 0,5) / (n + 0,5))` par terme, en part du total de la requête ; le bonus de phrase ne change
pas. Aucune structure ajoutée. L'exigence sur la segmentation affirmait une égalité au bit près de tout signal lexical : elle
devient propre au profil `linear`. Si la partition de développement montre que la rareté dégrade une catégorie, elle est
retirée du profil **et de ce delta** avant toute lecture de la partition réservée.

### D4 — Un réglage d'opérateur, pas un paramètre de requête

[Proposition] Le profil est un moyen de retour arrière, pas un choix d'agent. Un paramètre toucherait quatre surfaces et
deux records publics pour un usage temporaire.

### D5 — Promotion : aucune catégorie dégradée

[Décision] Propriétaire, 28 décembre 2026 : aucune catégorie dégradée face à l'état actuel, sur requêtes réservées.
[Proposition] retenue par le coordinateur, réversible : la règle s'applique avec `local-hash` 384 **et** avec le modèle
appris. Le contrôle lit `DEFAULT` dans `HybridRankingProfile.java` et les paires de rapports de
`benchmarks/retrieval/reports/promotion/`.

### D6 — Repli déclaré pour E2 et E4, sous les deux profils

Trois points de sortie : les métadonnées absentes, les documents absents dans `HybridSearchService#corpus`, et une réponse
sémantique sans classement. Chacun reprend la recherche avec le corpus structuré du snapshot.

[Proposition] L'écart E4 posait la question « erreur ou repli » : le repli est celui d'un index absent, déjà spécifié et
déclaré. C'est une correction de défaut : elle vaut aussi pour `linear`.

### D7 — Une valeur de `scoreKind`, pas un champ de plus

[Proposition] L'explorateur ne reçoit pas `rankingMode`. `scoreKind` a pour rôle de dire ce qu'est un score ; ses valeurs
anglaises peuvent s'étendre, seule la liste française est close.

### D8 — Recherche d'une solution existante

[Existant vérifié] Le JDK et les dépendances déclarées ne fournissent pas de fusion de classements. Lucene en a une ; BE-0089
(point 8) ne l'introduit pas, et une dizaine de lignes suffisent. Aucune dépendance ajoutée.

## Qualification des capacités

Profil `linear` : qualifié, inchangé. Profil `rank-fusion` : **partiel** tant que la comparaison réservée n'est pas
favorable, puis qualifié pour Java et TypeScript sur le corpus versionné. Il ne prouve rien pour un autre langage.

## Risques et compromis

- [Risque] La règle stricte refuse la promotion → le profil reste utilisable sur choix, le résultat est consigné ; la reprise de l'étape 9 se fait alors sur le profil par défaut du moment.
- [Risque] Un client compare `score` à un seuil fixe → `rankingMode` change de valeur, note de version, retour arrière par variable.
- [Risque] Réglage sur la partition réservée → valeurs figées par un commit avant sa lecture.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-explorer,minos-api,minos-mcp,minos-nexus,minos-bootstrap,minos-app -am test` ;
`HybridRankingEquivalenceTest` sous `linear` ; `check-retrieval-corpus.py`, `check-semantic-retrieval-consistency.py`,
`check-explorer-front.py` ; `python .claude/scripts/run_gates.py`. La mesure avec un modèle appris se fait sur un poste.

## Documentation durable à mettre à jour

Dossiers `recherche-semantique.md` (vues, écarts E2 et E4 fermés) et `exploration-semantique.md` ;
`docs/developer/semantic-hybrid-intelligence.md` ; `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/semantic-explorer.md`,
`docs/user/docker-runtime.md`, `docs/user/configuration.md` si elle existe ; `docs/developer/semantic-explorer.md` ; notes de version ; BE-0089 en cas de promotion ; ROADMAP.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Une limitation de la recherche sémantique est reprise par la recherche hybride | les quatre scénarios | D6, séquence | 1.1, 1.2 | à écrire |
| recherche-semantique › Le profil par rang fusionne deux classements au lieu de deux échelles | les cinq scénarios | D1, D2, classes | 2.1, 2.2 | à écrire |
| recherche-semantique › Un terme rare pèse plus qu'un terme fréquent dans le profil par rang | les quatre scénarios | D3 | 2.1, 2.2 | à écrire |
| recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé | les trois scénarios | D3 | 2.2 | `HybridSegmentationEquivalenceTest`, existant |
| recherche-semantique › Un index modifié pendant une requête reste détecté | les deux scénarios | D4, D6 | 1.2, 2.2 | tests existants de `SemanticSearchService`, `HybridRankingEquivalenceTest` |
| recherche-semantique › Le profil linéaire garde son classement | Référence de classement | D4 | 2.2 | `HybridRankingEquivalenceTest`, existant |
| recherche-semantique › L'opérateur choisit le profil de classement et la réponse le nomme | les trois scénarios | D4, composants | 3.1, 3.2 | à écrire |
| surfaces-publiques › Le profil de classement hybride est le même et visible sur chaque surface | les trois scénarios | D4 | 3.1, 3.2 | à écrire |
| exploration-semantique › L'explorateur décrit le score hybride du profil servi | les trois scénarios | D7 | 3.3, 3.4 | à écrire |
| recherche-semantique › Le profil par défaut ne change que sur une comparaison favorable | les quatre scénarios | D5, activité | 4.1, 4.2 | à écrire, auto-test |

## Questions ouvertes

Aucune.
