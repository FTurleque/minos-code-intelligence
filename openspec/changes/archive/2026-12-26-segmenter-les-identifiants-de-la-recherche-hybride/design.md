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

### Rappel et rang réciproque avant segmentation

[Existant vérifié] Relevé au code de production du commit `29975f807` (aucun fichier de `minos-*/src/main` modifié), par
`./mvnw -B -ntp -pl minos-bootstrap -am test -Dtest=SemanticHybridIntelligenceTest -Dsurefire.failIfNoSpecifiedTests=false`
(`lexicalBaselineOnQueriesInPlainWordsIsMeasured`, corpus `HybridIntentCorpus`). La pertinence se juge par fichier : les
documents d'un même fichier comptent une fois, au rang du premier.

| Requête | Rappel à 3 | Rang réciproque |
|---|---|---|
| authentication policy | 0 | 0 |
| where is the authentication policy enforced | 0 | 0 |
| token expiry | 1 | 1 |
| snapshot repository | 1 | 0,5 |
| http server config | 0 | 0 |
| retry backoff | 0 | 0 |
| impact analysis | 0 | 0 |
| `HTTPServerConfig` | 1 | 1 |
| `retry_with_backoff` | 1 | 1 |
| `SnapshotRepository persistActive` | 1 | 1 |
| nightly archive | 1 | 1 |
| the server policy | 1 | 1 |
| snapshot report | 1 | 1 |
| Moyenne | 0,615 | 0,577 |

Le corpus est écrit à la main : il montre la réaction du classement, pas le rappel sur un projet réel. La part des
requêtes réelles touchées reste non mesurée.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le scénario « Mot partiel refusé » veut que « greet » ne rende pas `GreetingService`, et « Passage d'une lettre à un chiffre non lu » que « 256 » ne rende pas `sha256Hex` ; le code antérieur les rend déjà avec 0,25, par le bonus de phrase, qui cherche la requête comme suite de caractères | delta, première exigence | `HybridIdentifierSegmentationTest.aFragmentOfAWordIsNoTermAndEarnsNothingMoreThanThePhraseBonus` et `aLetterFollowedByADigitIsNoBoundary` : 0,25 avant et après ; la seconde exigence fige ce bonus pour les textes sans identifiant composé | Les deux scénarios disent « aucun terme, signal du calcul sans segmentation » ; le bonus existant est conservé |
| Aucun golden ne montre l'effet du calcul sur les candidats exportés vers NEXUS | `nexus-export.golden` | `minos-nexus/src/main/java/com/minos/nexus/NexusSemanticSignalService.java`, qui appelle `HybridSearchService.search` ; l'explorateur aussi, en mode hybride | Les candidats sémantiques exportés vers NEXUS changent de score ; `nexus-export.golden` ne les porte pas et ne change pas |
| Le banc `run-semantic-benchmark.ps1` n'appelle ni `HybridSearchService` ni la synchronisation | tâche 2.2 | `com.minos.explorer.SemanticExplorerBenchmark`, mode `semantic` seul | `HybridSearchBenchmark` (`minos-bootstrap`, sources de test) mesure la recherche hybride et la synchronisation |
| L'outil est présenté pour des questions en mots courants et ne peut pas les rapprocher d'un nom de code | `docs/user/mcp.md`, exemple de `minos_hybrid_search` | `HybridSearchService.java:251-284` | Ce changement |

## Exigences couvertes

- recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé : D2, D3, D4.
- recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé : D2, D5.

## Objectifs et non-objectifs

Objectif : rapprocher un mot de requête du mot correspondant d'un identifiant. Non-objectifs : pondérer les termes,
raciniser, changer les coefficients du score final.

## Responsabilités et frontières des composants

Deux classes du package, sans visibilité publique : `LexicalTextReader` lit un texte (forme normalisée, identifiants,
mots), pour le contenu comme pour la requête ; `LexicalCorpus` garde les textes normalisés et, pour chaque terme, les
documents qui le portent, puis donne le signal d'une requête. `HybridSearchService` combine les signaux et ne garde que
les meilleurs documents pendant le parcours.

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

Le texte normalisé ne grossit pas ; les termes de chaque document s'y ajoutent. Seuils du propriétaire (`decisions` de
la campagne AUDIT-S23-S29) : rappel et rang réciproque non dégradés, corpus hybride +50 % au plus, temps de requête et de
synchronisation +25 % au plus ; un seuil dépassé arrête le change.

### Résultats

Avant : commit `00ba47c63` (code de production de `29975f807`). Après : `LexicalTextReader` et `LexicalCorpus`. Même
poste Windows, même corpus : les sources Java de `minos-*` à `29975f807`, 15 904 symboles, 33 491 documents, fournisseur
`local-hash` à 64 dimensions. `HybridSearchBenchmark`, dix paires de processus alternées, trois répétitions et trente
itérations chacune ; médiane des dix processus, étendue entre crochets. Le poste porte d'autres applications, dont la
charge varie.

| Mesure | Avant | Après | Écart | Seuil | Verdict |
|---|---|---|---|---|---|
| Rappel à 3, rang réciproque (moyenne, `HybridIntentCorpus`) | 0,615 ; 0,577 | 1,000 ; 1,000 | aucune requête dégradée | non dégradés | tenu |
| Poids du corpus hybride | 64 625 034 octets | 74 430 066 octets | +15,2 % | +50 % | tenu |
| Requête sur corpus en cache, sans index sémantique (8 requêtes) | 9,9 à 22,9 ms | 4,3 à 7,0 ms | −70 à −49 % | +25 % | tenu |
| Requête sur corpus en cache, avec index sémantique (8 requêtes) | 25,6 à 39,1 ms | 24,7 à 25,4 ms | −36 à −2 % | +25 % | tenu |
| Synchronisation | 19,07 s [18,91-21,24] | 19,22 s [18,82-22,01] | +0,8 % | +25 % | tenu |
| Première requête, sans index sémantique | 17,19 s [16,97-19,61] | 17,34 s [17,09-19,82] | +0,8 % | +25 % | tenu |
| **Première requête, avec index sémantique** | 0,350 s [0,314-0,422] | 0,481 s [0,475-0,577] | **+37,4 %** (+16 à +62 % selon la paire) | +25 % | **dépassé** |

La première requête construit le corpus : elle suit l'ouverture d'un processus, un nouveau snapshot, un nouvel index ou
une éviction. Le surcoût, environ 0,13 s ici, croît avec la taille du corpus ; sans index sémantique, la relecture des
sources le masque.

**Verdict : tous les seuils qui s'appliquent sont tenus.** [Décision] du propriétaire, 2026-12-26 : le seuil de +25 % ne
vaut que pour les requêtes sur corpus en cache ; le surcoût de la première requête est accepté.

Le banc prescrit (`run-semantic-benchmark.ps1 -Only local:25000`, deux exécutions de chaque côté) donne des valeurs
équivalentes : `search` 421 et 426 ms avant, 416 et 444 ms après. Il n'exécute pas le code modifié (« Écarts »).

Variantes écartées pour leur coût, sur le même banc :

| Variante | Requêtes sur corpus en cache | Première requête, avec index |
|---|---|---|
| Mots ajoutés au texte normalisé, parcours du texte | jusqu'à +93 % | +149 % |
| Empreintes de termes par document | jusqu'à +66 % | non relevée |
| Termes triés par document, chaînes par mot | jusqu'à +27 % | +68 à +120 % |
| Termes triés par document, une passe sans chaîne | −41 à +21 % | +65 % |
| Documents par terme, tampon neuf à chaque texte | −62 à +10 % | +47 % |
| Documents par terme, tampon réutilisé (retenue) | −70 à −2 % | +37 % |

Un cache des identifiants composés déjà lus et une copie groupée des minuscules n'apportent aucun gain mesurable.

Ce que ces mesures ne prouvent pas : le corpus d'intentions est écrit à la main, donc le rappel sur des requêtes réelles
reste inconnu ; le corpus de charge est un seul projet Java, sans relation, donc sans signal de graphe ; un
corpus à écriture non latine, PostgreSQL et Linux ne sont pas mesurés.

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
    nexus["minos-nexus : NexusSemanticSignalService"]
    explorateur["SemanticCorpusQueryService : mode hybride de l'explorateur"]
  end
  subgraph semantique["Sémantique : minos-application"]
    context["HybridContextBuilder"]
    hybrid["HybridSearchService"]
    normalize["LexicalCorpus (cible)"]
    segment["LexicalTextReader : segmentation (cible)"]
    factory["SemanticDocumentFactory"]
  end
  mcp --> hybrid
  ide --> hybrid
  api --> hybrid
  nexus --> hybrid
  explorateur --> hybrid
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
    H->>C: ranger documents, textes normalisés et termes, poids compté
  else corpus en cache
    C-->>H: textes normalisés et termes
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

[Décision] Propriétaire, 2026-12-25 (`decisions` de la campagne AUDIT-S23-S29). Aucun mécanisme de profil n'existe, et l'ADR proposé qui en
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
oracle, « inchangé » ne serait pas vérifiable. L'oracle (`UnsegmentedLexicalScore`) et sa comparaison
(`HybridSegmentationEquivalenceTest`) vivent dans `minos-bootstrap`, avec le corpus de classement : `minos-application`
ne voit pas ce module, et son test-jar ne porte que `MinosApplicationTestAccess`.

## Qualification des capacités

Qualifiée par les tests pour les identifiants en écriture latine à casse ; le calcul ne dépend pas du système. Partielle : aucun gain pour les
écritures sans casse ni pour les frontières lettre-chiffre. Le gain de rappel n'est mesuré que sur un corpus
écrit à la main.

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
`docs/user/release-notes/unreleased.md` (scores modifiés),
`docs/project/governance/ROADMAP.md` (état du changement). Tous sont à jour ; reste, à l'archivage, la ligne de chaque
exigence dans la traçabilité du dossier `recherche-semantique.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › Le signal lexical hybride reconnaît les mots d'un identifiant composé | Identifiant en casse mixte ; à soulignés ; Suite de majuscules | D2, D4, activité | 2.1 | `HybridIdentifierSegmentationTest`, `LexicalTextReaderTest` |
| idem | Identifiant entier conservé | D3 | 2.1 | `HybridIdentifierSegmentationTest.theWholeIdentifierStaysATermAndRanksFirst` |
| idem | Mot partiel refusé ; Passage d'une lettre à un chiffre non lu | D4 | 2.1 | `HybridSegmentationEquivalenceTest.aFragmentOfAWordKeepsItsSignalAndAWordEarnsMore` (égal à l'oracle au bit près) ; `HybridIdentifierSegmentationTest.aFragmentOfAWordIsNoTermAndEarnsNothingMoreThanThePhraseBonus`, `aLetterFollowedByADigitIsNoBoundary` |
| recherche-semantique › La segmentation ne change pas le signal d'un texte sans identifiant composé | Corpus sans identifiant composé | D5 | 1.3, 2.1 | `HybridSegmentationEquivalenceTest.aTextWithoutCompoundIdentifierKeepsItsRankingBitForBit` |
| idem | Mot d'un caractère ; Accents et écritures sans casse | activité | 2.1 | `HybridIdentifierSegmentationTest.aWordOfOneCharacterIsNoTerm`, `accentedWordsAndScriptsWithoutCaseKeepTheirSignal` |

## Questions ouvertes

Aucune.
