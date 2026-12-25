**Profil :** complet — le calcul d'un score rendu par quatre surfaces change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Sémantique et explorateur » (`minos-application`, package
`com.minos.application.semantic`). Aucun autre module de production ne change.

## État vérifié au HEAD

[Existant vérifié] au commit `d1eae9cc1` (code identique à `origin/main` `641f638a2` : aucun fichier de `minos-*`, `openspec/specs`, `scripts` ni `.claude` ne diffère). Lecture du code ; le défaut est établi par lecture, pas par exécution.

| Fait | Preuve |
|---|---|
| `normalize` met en minuscules, garde lettres, chiffres et `_`, remplace le reste par un espace | `minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:251-271` |
| `terms` découpe sur les espaces et écarte les termes de moins de deux caractères | même fichier, `:243-250` |
| `containsTerm` exige un espace ou un bord de chaque côté du terme | `:272-284` |
| Le score lexical est la part des termes présents, plus 0,25 si la requête entière est présente | `:315-322` |
| Le score final pèse le lexical à 0,35 avec index sémantique, 0,70 sans | `:93-95` |
| Chaque requête parcourt tous les documents du corpus | `:82`, `:116` |
| Le texte normalisé d'un corpus est calculé une fois et vit avec son entrée de cache | `:161-164` |
| Le contenu d'un document `SYMBOL` porte le nom et le nom qualifié tels quels | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:194-202` |
| Un corpus de test fige le classement à l'octet près | `minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridRankingCorpus.java:129-151` |
| Deux gates exigent des littéraux de ce fichier | `scripts/remediation/check-mne.py:132-133`, `scripts/remediation/check-mnd.py:107-109` |

Non mesuré : la part des requêtes réelles touchées, et le rappel avant ou après. La tâche 1.1 le mesure sur le corpus
de test avant toute correction.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'outil est présenté pour des questions en mots courants et ne peut pas les rapprocher d'un nom de code | `docs/user/mcp.md`, exemple de `minos_hybrid_search` | `HybridSearchService.java:251-284` | Ce changement |

## Exigences couvertes

- recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé : D2, D3, D4.
- recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé : D2, D5.

## Objectifs et non-objectifs

Objectif : rapprocher un mot de requête du mot correspondant d'un identifiant. Non-objectifs : pondérer les termes,
raciniser, changer les coefficients du score final.

## Responsabilités et frontières des composants

Tout se passe dans `HybridSearchService` : la normalisation du contenu (à la construction du corpus) et celle de la
requête (`LexicalQuery.compile`) appellent la même fonction de segmentation. Si elle dépasse une trentaine de lignes,
elle devient une classe du même package, sans visibilité publique.

## Modèle de domaine et invariants

Non applicable : aucun type public. Invariant de calcul : contenu et requête passent par la même fonction.

## Traitements et interactions

Voir la vue d'activité (segmentation d'un jeton) et la vue de séquence (où elle s'insère).

## États et transitions

Non applicable.

## Contrats d'interface

Aucun champ ni argument nouveau. `lexicalScore`, `score` et l'ordre des résultats de `minos_hybrid_search`,
`minos_hybrid_context`, `minos ide hybrid-search`, `minos ide hybrid-context` et de l'API Java changent de valeur pour
les textes à identifiants composés. `minimumScore` garde sa signification.

## Persistance et intégrité

Non applicable : rien de persisté ne dépend du texte normalisé. `SemanticDocumentFactory.DOCUMENT_VERSION` ne change
pas, car le contenu des documents est inchangé.

## Transactions, concurrence et idempotence

Non applicable : fonction pure ; l'identité du corpus en cache ne change pas, et un corpus déjà en cache dans un
processus en cours n'existe pas après une mise à jour du binaire.

## Sécurité et isolation

Le contenu vient d'un dépôt analysé : la segmentation est linéaire en la longueur du texte et n'utilise aucune
expression régulière à retour arrière. Un identifiant très long produit au plus un terme par frontière ; le poids du
texte segmenté est compté dans le plafond du cache (`estimateCorpusWeight`).

## Erreurs et reprise

Non applicable : aucun chemin d'erreur nouveau.

## Observabilité

Non applicable : les signaux rendus (`LEXICAL`, `GRAPH`, `SEMANTIC`) restent séparés et lisibles.

## Performance et mesure

Le texte normalisé grossit : chaque identifiant composé y figure entier, puis par mots. Stratégie de mesure, sans seuil
inventé : `HybridCorpusWeightTest` (poids estimé contre poids réel) et le banc
`benchmarks/scalability/run-semantic-benchmark.ps1` avant et après, sur le même corpus. [Question] : le surcoût mesuré
est-il acceptable ? Décision du propriétaire sur les chiffres de la tâche 2.2.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : rétablir la normalisation d'origine ; aucun état à nettoyer.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où la segmentation s'insère-t-elle, et qui lit son résultat ? | Sémantique et explorateur, Surfaces et contrats | les deux exigences | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Quand le contenu et la requête sont-ils segmentés ? | Sémantique et explorateur | recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé | même dossier |
| Activité ou décision | flowchart (activité) | Comment un jeton devient-il ses termes ? | Sémantique et explorateur | les deux exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type public ni record modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est persisté | | | |
| Packages | flowchart (packages) | Non applicable : un seul package touché | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun outil ni commande nouveau | | | |
| Déploiement | flowchart (déploiement) | Non applicable | | | |
| Contexte externe | flowchart (contexte) | Non applicable | | | |

### Où la segmentation s'insère-t-elle, et qui lit son résultat ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les deux exigences du delta

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    mcp["minos-mcp : minos_hybrid_search, minos_hybrid_context"]
    ide["minos-cli : ide hybrid-search, hybrid-context"]
    api["minos-api : SemanticCodeIntelligenceApi"]
  end
  subgraph semantique["Sémantique : minos-application"]
    context["HybridContextBuilder"]
    hybrid["HybridSearchService"]
    normalize["normalize et LexicalQuery"]
    segment["segmentation des identifiants (cible)"]
    factory["SemanticDocumentFactory"]
  end
  mcp --> hybrid
  ide --> hybrid
  api --> hybrid
  mcp --> context
  context --> hybrid
  hybrid --> normalize
  hybrid --> factory
  normalize -.->|"cible"| segment
```

Le contenu des documents (`SemanticDocumentFactory`) n'est pas modifié : seule sa forme normalisée, en mémoire, l'est.

### Quand le contenu et la requête sont-ils segmentés ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé

```mermaid
sequenceDiagram
  autonumber
  participant S as Surface
  participant H as HybridSearchService
  participant C as corpus en cache
  S->>H: search(projet, requête)
  alt corpus absent du cache ou d'une autre identité
    H->>H: construire les documents
    H->>H: normaliser et segmenter chaque contenu
    H->>C: ranger documents et textes segmentés, poids compté
  else corpus en cache
    C-->>H: textes segmentés
  end
  H->>H: normaliser et segmenter la requête
  H->>H: part des termes présents, par document
  H-->>S: résultats, signal LEXICAL
```

Le contenu est segmenté une fois par corpus, la requête une fois par appel.

### Comment un jeton devient-il ses termes ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux exigences du delta

```mermaid
flowchart TD
  jeton(["Jeton : suite de lettres, chiffres et _ , casse d'origine"]) --> entier["Terme : le jeton en minuscules"]
  entier --> frontieres{"Contient _ , minuscule ou chiffre puis majuscule, ou majuscules puis majuscule et minuscule ?"}
  frontieres -->|"non"| fin(["Un seul terme, comme aujourd'hui"])
  frontieres -->|"oui"| mots["Couper à chaque frontière ; mettre en minuscules"]
  mots --> court{"Mot de moins de deux caractères ?"}
  court -->|"oui"| ecarte["Mot écarté"]
  court -->|"non"| ajoute["Mot ajouté aux termes"]
  ecarte --> fin2(["Termes : le jeton entier et ses mots"])
  ajoute --> fin2
```

La branche « non » est celle de la seconde exigence : sans frontière, le résultat est celui d'aujourd'hui. Avec `_`, le
jeton entier garde ses soulignés, comme aujourd'hui.

## Décisions

### D1 — Segmentation par défaut, sans réglage

[Proposition — décision du propriétaire attendue] Aucun mécanisme de profil n'existe, et l'ADR proposé qui en
prévoyait un (0049) a été archivé sans suite. Alternative : un réglage `MINOS_HYBRID_LEXICAL` à deux valeurs, qui double
les chemins à tester et les goldens. Compromis du défaut : les scores changent pour tous dès la mise à jour.

### D2 — Détecter les frontières avant la mise en minuscules

[Proposition] `normalize` perd la casse à sa première ligne ; la segmentation lit donc le texte d'origine, jeton par
jeton, puis met en minuscules avec `Locale.ROOT`.

### D3 — Garder l'identifiant entier et ajouter ses mots

[Proposition] La recherche exacte d'un identifiant reste au score maximal, et le bonus de phrase continue de jouer.
Écarté : remplacer l'identifiant par ses mots, qui ferait perdre la correspondance exacte.

### D4 — Trois frontières, lettre puis chiffre exclue

[Proposition] Formes couvertes : `_`, minuscule ou chiffre puis majuscule, suite de majuscules puis majuscule et
minuscule. Formes déclarées non lues : lettre puis chiffre (`sha256` reste un mot), écritures sans casse. Le tiret, le point et la barre
oblique sont déjà des séparateurs.

### D5 — Le calcul d'origine reste dans les tests, comme oracle

[Proposition] La seconde exigence compare le calcul livré à une copie du calcul actuel, tenue dans le test. Sans cet
oracle, « inchangé » ne serait pas vérifiable.

## Qualification des capacités

Qualifiée pour les identifiants en écriture latine à casse, sur les deux systèmes. Partielle : aucun gain pour les
écritures sans casse ni pour les frontières lettre-chiffre. Le gain de rappel n'est pas qualifié tant que la tâche 1.1
n'a pas produit sa mesure.

## Risques et compromis

- [Risque] Des documents peu pertinents apparaissent avec un petit score (un mot sur trois) → `minimumScore` les écarte ;
  l'ordre met devant les documents qui portent tous les termes.
- [Risque] Mémoire du corpus en hausse → comptée par le plafond existant ; mesurée en tâche 2.2.
- [Risque] Goldens et classement figé à régénérer → relus ligne à ligne, différences expliquées dans la PR.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-app -am test` (`HybridRankingEquivalenceTest`,
`SemanticHybridIntelligenceTest`, `HybridCorpusWeightTest`, goldens), `python scripts/remediation/check-mnd.py`,
`python scripts/remediation/check-mne.py`, `python scripts/quality/check-semantic-retrieval-consistency.py`,
`python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/semantic-hybrid-intelligence.md` (règle de segmentation, formes non lues),
`docs/user/mcp.md` (ce que la recherche hybride rapproche), dossier `recherche-semantique.md`,
`docs/user/release-notes/unreleased.md` (scores modifiés).

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé | Identifiant en casse mixte ; à soulignés ; Suite de majuscules | D2, D4, activité | 2.1 | à écrire |
| idem | Identifiant entier conservé | D3 | 2.1 | à écrire |
| idem | Mot partiel refusé ; Passage d'une lettre à un chiffre non lu | D4 | 2.1 | à écrire |
| recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé | Corpus sans identifiant composé | D5 | 1.2, 2.1 | à écrire |
| idem | Mot d'un caractère ; Accents et écritures sans casse | activité | 2.1 | à écrire |

## Questions ouvertes

- Surcoût mémoire et temps mesurés en tâche 2.2 : acceptable ou non, au jugement du propriétaire.
