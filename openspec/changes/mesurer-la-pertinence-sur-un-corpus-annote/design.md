**Profil :** complet — un gate et un banc exécutables sont ajoutés.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Sémantique et explorateur » (mesurée, non modifiée), « Qualité et
gouvernance » (gate), « Composition et frontières » (`minos-bootstrap`, sources de test, où vivent déjà les bancs).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Lecture du code ; aucun build lancé.

| Fait | Preuve |
|---|---|
| Le banc hybride mesure poids, synchronisation, première requête et requêtes, à 64 dimensions, et n'affirme rien | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridSearchBenchmark.java:33-52` |
| Son nom ne correspond à aucun motif Surefire : il ne tourne pas dans `mvn verify` | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridSearchBenchmark.java:36-38` |
| `SemanticSearchEvaluator` calcule rappel, rang réciproque et nDCG sur une pertinence binaire | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/SemanticSearchEvaluator.java` |
| `local-hash` a 384 dimensions par défaut | `minos-application/src/main/java/com/minos/application/semantic/LocalHashEmbeddingProvider.java:16` |
| Budget d'un index : 250 000 documents, 192 Mio de contenu, 192 Mio de vecteurs | `minos-application/src/main/java/com/minos/application/semantic/SemanticIndexBudget.java:15-19` |
| Quatre index SCIP TypeScript sont versionnés | `fixtures/typescript/*/.minos-m0/scip-typescript/index.scip` |
| Le motif « contrôle Python, auto-test, câblage CI » existe | `scripts/quality/check-ci-wiring.py`, `.github/workflows/pr-ci.yml` |

Mesure faite pour ce design, hors dépôt : comptage des définitions de l'index scip-java 0.13.1 de MINOS (révision
`77ce7dfe3`), à raison de deux documents par définition et d'un par fichier. Le dépôt entier en donne environ 165 000, cinq
fois le plafond à 768 dimensions. `src/main` de `minos-application`, `minos-domain`, `minos-cli`, `minos-mcp` et
`minos-integration-git` en donne environ 29 600.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'étude prévoit 240 requêtes, quatre dépôts et 60/20/20 | `docs/project/research/minos-evolution-2026-10/EVALUATION.md`, section 2 | décision du propriétaire du 28 décembre 2026 : 80 à 100, MINOS et fixtures | La décision prime ; partition à deux parts (D3) |
| La mesure de rappel de l'étape 9 n'existe que sur une branche locale | commit `3f42d546e`, non fusionné | `HybridSearchBenchmark` au HEAD | Le banc nouveau la remplace ; rien n'est repris de la branche |
| Le banc actuel mesure à 64 dimensions, le produit sert 384 | `HybridSearchBenchmark`, constante `DIMENSIONS` | `LocalHashEmbeddingProvider.java:16` | Le banc de pertinence prend les dimensions du produit |

## Exigences couvertes

- recherche-semantique › Le corpus de pertinence est versionné et gelé par empreinte : D1, D2, D3.
- recherche-semantique › Le banc de pertinence mesure chaque catégorie séparément : D3, D4.
- recherche-semantique › Une mesure de pertinence dit sur quoi elle porte : D5.
- recherche-semantique › Une mesure de pertinence non exécutée n'est jamais un succès : D5.
- recherche-semantique › Une comparaison de pertinence échoue dès qu'une catégorie est dégradée : D6.

## Objectifs et non-objectifs

Objectif : décider d'un changement de classement sur une preuve rejouable. Non-objectif : comparer MINOS à d'autres outils,
ou annoncer une qualité absolue.

## Responsabilités et frontières des composants

- `benchmarks/retrieval/corpus-v1.json` : sources et requêtes annotées ; `corpus-v1.lock.json` : état et empreinte.
- `scripts/quality/check-retrieval-corpus.py` : seul juge de la validité du corpus et de la comparaison. Bibliothèque standard Python seulement.
- `RetrievalBenchmark` (sources de test de `minos-bootstrap`) : `main` qui importe les index, synchronise, interroge le vrai `HybridSearchService` et écrit le rapport.
- `RetrievalReport` (même package) : calcul par catégorie et rendu JSON, testé par `RetrievalReportTest` dans `mvn verify` sur les fixtures.

Aucune dépendance de production n'est ajoutée ; direction des modules inchangée (ARCH-0068).

## Modèle de domaine et invariants

Voir le classDiagram. Invariants : identifiant unique ; fichiers attendus relatifs à leur source, sans `..` ni racine ;
liste vide si et seulement si la catégorie est `sans-reponse` ; chaque catégorie présente dans les deux partitions.

## Traitements et interactions

Voir la séquence (mesure) et l'activité (comparaison).

## États et transitions

Deux états du corpus, `draft` et `frozen` ; une version gelée ne redevient jamais brouillon. Pas de diagramme : une seule
transition, portée par la tâche 2.5.

## Contrats d'interface

| Commande | Effet | Codes |
|---|---|---|
| `check-retrieval-corpus.py` | valide chaque corpus et son verrou | 0 valide, 1 refus nommé |
| `check-retrieval-corpus.py --self-test` | joue les mutations | 0 si toutes sont refusées |
| `check-retrieval-corpus.py --compare <référence> <candidat>` | verdict de comparaison | 0 favorable, 1 défavorable, 2 non comparable |
| `RetrievalBenchmark <corpus> <dossier des sources> <dossier de travail> <rapport> [--partition reserved]` | mesure | 0 mesuré, 1 si un `NOT_RUN` |

Le fournisseur se choisit par les réglages du produit (`MINOS_SEMANTIC_PROVIDER`, `MINOS_SEMANTIC_MODEL`,
`MINOS_SEMANTIC_DIMENSIONS`, `MINOS_SEMANTIC_ENDPOINT`).

Exemple d'une requête du corpus :

```json
{"id": "impl-fr-03", "category": "implementation-fr", "language": "fr", "partition": "reserved",
 "source": "minos", "query": "où les doublons du contexte hybride sont-ils écartés ?",
 "relevantFiles": ["minos-application/src/main/java/com/minos/application/semantic/HybridContextBuilder.java"],
 "justification": "Selection.accept écarte le second document d'un symbole", "reviewed": true}
```

## Persistance et intégrité

Versionnés : corpus, verrou, rapports de référence `benchmarks/retrieval/reports/<nom>.json`. Hors du dépôt : sources
extraites, index SCIP, dossier de travail, rapports d'essai. Le banc refuse un dossier de travail situé dans le dépôt.

## Transactions, concurrence et idempotence

Le banc part d'un dossier de travail vide et n'écrit le rapport qu'à la fin. Deux exécutions sur les mêmes index avec
`local-hash` donnent les mêmes mesures : l'identifiant de projet, qui départage des scores égaux, ne doit pas varier. Le
banc écrit donc, dans son dossier de travail, une fiche de registre à identifiant fixe, que
`LocalProjectRegistry#findProject` (`LocalProjectRegistry.java:202`) relit ; l'enregistrement normal tire un identifiant au hasard
(`LocalProjectRegistry.java:134`), cause de la dispersion relevée en décembre.

## Sécurité et isolation

Le corpus ne contient que des chemins relatifs et des requêtes écrites pour lui ; aucun code d'un tiers. Le modèle appris
est joint sur la boucle locale par `OllamaEmbeddingProvider`, dont les contrôles d'adresse ne changent pas. Le rapport ne
porte ni chemin absolu, ni adresse, ni nom d'hôte.

## Erreurs et reprise

Source absente, index illisible, budget dépassé ou modèle injoignable : `NOT_RUN` avec la cause courte, code 1. Aucune
reprise partielle : relancer.

## Observabilité

Le rapport liste, pour chaque requête de développement, le rang du premier fichier attendu. Pour la partition réservée, il
ne donne que les mesures par catégorie : lire le détail reviendrait à régler sur elle.

## Performance et mesure

Durée du banc non mesurée. [Question] non bloquante : la vectorisation d'environ 30 000 documents par un modèle appris
peut être longue ; la tâche 3.4 relève la durée, sans seuil.

## Compatibilité, migration et retour arrière

Aucune donnée d'utilisateur touchée. Retour arrière : supprimer les fichiers et l'étape de CI.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles pièces mesurent la pertinence, et sur quel service ? | Qualité et gouvernance, Composition, Sémantique | les cinq exigences | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment une mesure est-elle produite, et quand est-elle déclarée non exécutée ? | les mêmes | recherche-semantique › Une mesure de pertinence non exécutée n'est jamais un succès | même dossier |
| Activité ou décision | flowchart (activité) | Quand une comparaison est-elle favorable ? | Qualité et gouvernance | recherche-semantique › Une comparaison de pertinence échoue dès qu'une catégorie est dégradée | même dossier |
| Domaine | classDiagram (UML) | Que porte une requête annotée et que rend une mesure ? | Qualité et gouvernance | recherche-semantique › Le corpus de pertinence est versionné et gelé par empreinte | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : une seule transition, de `draft` à `frozen` |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format du produit ni schéma PostgreSQL ne change |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande ni aucun outil du produit |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : une JVM de mesure sur le poste, rien de distribué |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : Ollama est déjà décrit par la vue V7 du dossier |  |  |  |

### Quelles pièces mesurent la pertinence, et sur quel service ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les cinq exigences du delta

```mermaid
flowchart LR
  subgraph qualite["Qualité et gouvernance"]
    corpus[("corpus-v1.json et son verrou (cible)")]
    gate["check-retrieval-corpus.py (cible)"]
    rapports[("reports/*.json (cible)")]
  end
  subgraph composition["minos-bootstrap, sources de test"]
    banc["RetrievalBenchmark (cible)"]
    rapport["RetrievalReport (cible)"]
    calcul["SemanticSearchEvaluator"]
  end
  subgraph semantique["Sémantique : minos-application"]
    hybride["HybridSearchService"]
  end
  gate -.->|"valide"| corpus
  banc -.->|"lit"| corpus
  banc -.->|"interroge"| hybride
  banc -.-> rapport
  rapport -.-> calcul
  rapport -.->|"écrit"| rapports
  gate -.->|"compare"| rapports
```

Le banc interroge le service livré, pas une copie du calcul : une mesure vaut pour le produit.

### Comment une mesure est-elle produite, et quand est-elle déclarée non exécutée ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : recherche-semantique › Une mesure de pertinence non exécutée n'est jamais un succès

```mermaid
sequenceDiagram
  autonumber
  actor M as Mainteneur
  participant B as RetrievalBenchmark
  participant I as SemanticIndexService
  participant H as HybridSearchService
  participant R as RetrievalReport
  M->>B: corpus, sources, partition
  B->>B: vérifier l'empreinte du corpus
  alt source, index ou modèle absent
    B->>R: NOT_RUN et cause
    R-->>M: rapport, code 1
  else tout est présent
    B->>I: importer puis synchroniser
    loop chaque requête de la partition
      B->>H: rechercher
      H-->>B: documents classés
      B->>R: rang des fichiers attendus
    end
    R-->>M: mesures par catégorie, code 0
  end
```

### Quand une comparaison est-elle favorable ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : recherche-semantique › Une comparaison de pertinence échoue dès qu'une catégorie est dégradée

```mermaid
flowchart TD
  debut(["Deux rapports"]) --> run{"Un NOT_RUN ?"}
  run -->|"oui"| non["Non comparable"]
  run -->|"non"| meme{"Même corpus, sources, index, fournisseur, dimensions, partition ?"}
  meme -->|"non"| non
  meme -->|"oui"| absente{"Une catégorie mesurée a disparu ?"}
  absente -->|"oui"| defavorable["Défavorable, catégorie nommée"]
  absente -->|"non"| baisse{"Rappel ou rang réciproque en baisse dans une catégorie ?"}
  baisse -->|"oui"| defavorable
  baisse -->|"non"| favorable(["Favorable, code 0"])
  non --> c2(["Code 2"])
  defavorable --> c1(["Code 1"])
```

Le mode de classement et la révision de MINOS peuvent différer : c'est ce que l'on compare.

### Que porte une requête annotée et que rend une mesure ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : recherche-semantique › Le corpus de pertinence est versionné et gelé par empreinte

```mermaid
classDiagram
  class Corpus {
    +int version
    +String state
    +String sha256
  }
  class Source {
    +String id
    +String revision
    +List paths
  }
  class Query {
    +String id
    +String category
    +String language
    +String partition
    +List relevantFiles
    +boolean reviewed
  }
  class CategoryMeasure {
    +String category
    +String status
    +int queries
    +double recallAt10
    +double reciprocalRank
    +double ndcgAt10
  }
  Corpus "1" --> "1..*" Source
  Corpus "1" --> "80..100" Query
  Query "*" --> "1" Source
  CategoryMeasure "1" ..> "1..*" Query : résume
```

## Décisions

### D1 — 80 à 100 requêtes, sur MINOS et les fixtures

[Décision] Propriétaire, 28 décembre 2026. Alternative écartée : 240 requêtes sur quatre dépôts, trop lourd à relire pour
une première décision.

### D2 — Empreinte du JSON canonique

[Décision de conception] SHA-256 du JSON relu, clés triées et séparateurs fixes : l'empreinte ne dépend ni des fins de ligne
ni de la mise en forme. `.gitattributes` n'a pas à changer.

Une empreinte recalculée avec le corpus ne prouve rien seule. Le contrôle lit donc aussi le verrou de chaque version gelée à
la base de fusion avec `origin/main` (`git merge-base`, puis `git show`) et refuse qu'il ait changé ou disparu. Le job
`invariants` extrait déjà tout l'historique (`.github/workflows/pr-ci.yml:61`). Sans base lisible, le contrôle échoue.
Sans aucun corpus, il échoue aussi : il n'est câblé qu'avec le premier corpus (tâche 2.2).

### D3 — Huit catégories, deux partitions égales

[Proposition] réversible avant le gel. Répartition visée, 92 requêtes : `nom-de-type` 14, `nom-de-membre` 10,
`implementation-fr` 14, `implementation-en` 14, `architecture` 12, `texte-de-corps` 10, `documentation` 10,
`sans-reponse` 8. La moitié de chaque catégorie est réservée ; deux formulations d'une même question restent dans la même
partition. L'étude proposait trois parts : avec 92 requêtes, un cinquième ne laisserait que deux ou trois requêtes par
catégorie.

### D4 — Le grain est le fichier, la pertinence est binaire

[Proposition] C'est ce que calculent déjà `SemanticSearchEvaluator` et `HybridIntentCorpus`. Une plage de lignes périrait à
chaque version de la source.

### D5 — Un sous-ensemble de MINOS, à révision fixe

[Proposition] Les cinq répertoires `src/main` relevés plus haut, pour tenir sous 32 768 documents : les deux fournisseurs
mesurent alors le même corpus. L'index SCIP couvre tout le dépôt : le banc n'en importe que les fichiers de ces répertoires. S'y ajoute `docs/developer`, non indexé, où se trouvent les fichiers attendus de la
catégorie `documentation`. L'index SCIP n'est pas reproductible à l'octet près
(`benchmarks/scalability/README.md`) : son empreinte est donc relevée dans le rapport, pas fixée dans le corpus, et une
comparaison exige la même des deux côtés.

### D6 — Vecteurs de référence : `local-hash` 384 et un modèle appris local

[Proposition] Retenue par le coordinateur, réversible, **pas une décision du propriétaire**. Le modèle est
`embeddinggemma` à 768 dimensions, celui de l'exemple de `docs/user/polyglot-providers.md:185-186`. BE-0089, point 5, interdit de présenter `local-hash`
comme un modèle appris : décider sur lui seul le ferait.

### D7 — Recherche d'un outil existant

[Existant vérifié] Le calcul des mesures existe dans les sources de test. Aucune dépendance déclarée ne fournit de banc de
recherche ; aucune n'est ajoutée.

## Qualification des capacités

Banc : partiel. Java et TypeScript seulement, stockage local seulement, au grain du fichier. Un corpus lié à MINOS ne prouve
rien pour un autre dépôt.

## Risques et compromis

- [Risque] Cinq à sept requêtes réservées par catégorie : une seule requête déplacée pèse 14 à 20 points de rappel. La règle « aucune catégorie dégradée » est donc stricte et peut refuser un vrai gain. → Le rapport donne le nombre de requêtes ; agrandir le corpus crée une version 2.
- [Risque] Régler sur la partition réservée → option explicite, détail non rendu, et usage consigné dans le design du changement qui la lit.
- [Risque] Des annotations écrites par l'auteur du classement → relecture par le propriétaire avant le gel.

## Vérification

`RetrievalReportTest` (`./mvnw -B -ntp -pl minos-bootstrap -am test`) ; `python scripts/quality/check-retrieval-corpus.py`
et son `--self-test` ; `python scripts/quality/check-ci-wiring.py` ; `python .claude/scripts/run_gates.py`. La mesure
complète demande un index SCIP de MINOS et Ollama : elle n'est pas jouée en CI.

## Documentation durable à mettre à jour

`benchmarks/retrieval/README.md` (nouveau), `docs/developer/semantic-hybrid-intelligence.md`,
`docs/developer/quality-gates.md`, dossier `recherche-semantique.md`, `docs/project/governance/ROADMAP.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le corpus de pertinence est versionné et gelé par empreinte | Corpus gelé valide | D1, classes | 2.5 | à écrire |
| idem | Annotation modifiée ; corpus et empreinte modifiés ensemble ; base introuvable ; non relue ; bornes ; catégorie absente ; fins de ligne | D2, D3 | 1.1, 1.2 | à écrire, auto-test |
| recherche-semantique › Le banc de pertinence mesure chaque catégorie séparément | Mesure sur les fixtures ; Réponse connue ; Requête sans réponse ; Partition réservée non demandée | D3, D4, séquence | 3.1, 3.2 | à écrire |
| recherche-semantique › Une mesure de pertinence dit sur quoi elle porte | Rapport complet ; Chemin absolu absent | D5 | 3.1, 3.2 | à écrire |
| recherche-semantique › Une mesure de pertinence non exécutée n'est jamais un succès | Modèle appris injoignable ; Catégorie non servie | séquence | 3.1, 3.2 | à écrire |
| recherche-semantique › Une comparaison de pertinence échoue dès qu'une catégorie est dégradée | les quatre scénarios | D6, activité | 1.1, 1.2 | à écrire, auto-test |

## Questions ouvertes

- Non bloquante : durée de la mesure avec un modèle appris (tâche 3.4).
