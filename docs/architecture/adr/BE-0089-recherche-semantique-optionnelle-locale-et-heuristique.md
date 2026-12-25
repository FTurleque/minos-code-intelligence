---
id: BE-0089
title: "Garder la recherche sémantique optionnelle, locale et heuristique, et n'ajouter un index approché que sur mesure"
domain: backend
rules: false
---

# Garder la recherche sémantique optionnelle, locale et heuristique, et n'ajouter un index approché que sur mesure

## Context

MINOS connaît le code par des faits structurés : symboles, relations, graphes, provenance et preuves. Une recherche sémantique compare des *embeddings*, des vecteurs qui résument le sens d'un texte. Elle retrouve mieux un code décrit par une formulation conceptuelle, mais la proximité de deux vecteurs ne prouve ni une relation de code, ni un flux d'exécution, ni une dépendance.

MINOS est par ailleurs local-first : il fonctionne sur le poste, sans envoyer le code ailleurs. Son provider de référence, `local-hash`, prouve que la chaîne fonctionne, pas que la recherche comprend le sens d'une question : il faut un modèle appris.

Le coût de la recherche est connu. La mesure d'échelle du jalon M21 (profil STANDARD, lot S8) porte sur le backend exact, qui parcourt tous les vecteurs. Elle conclut `KEEP_CURRENT_M20_BACKEND` : aucun index approché (ANN, *approximate nearest neighbours*) ni base vectorielle n'est nécessaire pour tenir le seuil mesuré.

### Critères de décision

1. Un résultat sémantique n'est jamais confondu avec un fait. Ce critère prime pour la couche sémantique.
2. Le code envoyé au modèle ne quitte ni le poste ni le réseau Docker géré par MINOS. Ce critère prime pour le choix d'un modèle.
3. MINOS reste pleinement utilisable sans embeddings, sans réseau et sans coût imposé.
4. La qualité d'un modèle est mesurée, jamais affirmée, et une structure plus complexe ne s'ajoute que sur un goulot mesuré.
5. L'index vectoriel se supprime et se reconstruit sans perte de connaissance, et un modèle se remplace sans modifier les services de recherche.

### Alternatives

Étudiées aux jalons M20 (2026-07-27) et M23 (2026-07-28) :

- **Intégrer un service cloud d'embeddings, ou accepter n'importe quel endpoint HTTP** — la capacité introduirait des coûts et déplacerait la confidentialité hors du modèle local-first. Un provider distant demande un contrat explicite séparé.
- **Renommer `local-hash` en modèle sémantique de production** — c'est un hachage signé de caractéristiques, pas un modèle appris.
- **Télécharger automatiquement un modèle** — la reproductibilité locale, le contrôle des licences et le fonctionnement hors ligne en seraient affaiblis.
- **Ajouter un index approché tout de suite** — le backend est déjà mesuré. L'architecture ne prime pas sur les mesures.

Pour un endpoint `minos-ollama` hors de Docker, décision du propriétaire du 2026-10-17 (changement `reserver-minos-ollama-au-runtime-docker`, D1) :

- **Refuser à l'ouverture de l'application** — un lanceur natif ne pourrait plus ouvrir un `MINOS_HOME` configuré pour Docker, même sans recherche sémantique.
- **Désactiver le provider en silence** — une capacité configurée disparaîtrait sans le dire.

Pour la version des documents dans l'index en fichiers, décision du propriétaire du 2026-12-24 (changement `nommer-les-refus-et-versionner-les-documents-semantiques`, D4 et D6) :

- **Garder le format v2, sans version des documents** — un index construit avec un autre contenu ou un autre découpage des documents resterait annoncé à jour.

## Decision

**Statut : acceptée (2026-12-24).** Origine : décision du propriétaire, qui reprend BE-0031 (jalon M23, 2026-07-28) et BE-0029 (jalon M20, 2026-07-27) et fixe le format de l'index en fichiers (point 6).

La couche sémantique s'ajoute aux faits structurés sans jamais les remplacer. Son modèle appris est local et choisi par l'opérateur.

### Modèle appris et index

1. **Provider appris.** MINOS fournit un provider d'embeddings appris, adossé à un endpoint **Ollama local `/api/embed`** géré par l'opérateur.
2. **Hôtes acceptés.** Le transport du provider appris intégré accepte les adresses de bouclage (*loopback*) : `localhost`, `127.0.0.0/8` et le bouclage IPv6. La seule exception est `minos-ollama`, le service du réseau Docker géré par MINOS, joint **seulement depuis le runtime Docker** (`MINOS_RUNTIME_LOCATION=docker`).
   - Le transport ne vise jamais un hôte cloud, ne suit aucune redirection, ne télécharge aucun modèle et ne gère aucun identifiant Ollama. Vers ces hôtes, HTTP en clair est admis.
   - Hors du runtime Docker, le provider qui vise `minos-ollama` se construit et l'application s'ouvre, mais chaque `embed` échoue avant toute résolution de nom. L'erreur nomme le paramètre `minos.semantic.endpoint` et l'emplacement attendu. Aucun autre endpoint n'est essayé.
   - Dans ce cas, le provider déclare la limite `OLLAMA_MANAGED_SERVICE_UNREACHABLE_OUTSIDE_DOCKER` aux statuts et rapports sémantiques.
   - L'emplacement d'exécution vient de `MinosRuntimeSettings.runtimeLocation()`, qui lit la propriété système `minos.runtime.location` puis la variable `MINOS_RUNTIME_LOCATION`, **jamais** le fichier `minos.properties`, partagé par tous les lanceurs d'un même `MINOS_HOME`. Une valeur inconnue est refusée en la nommant.
   - Les délais et la taille des réponses sont bornés : 16 Mio pour une réponse valide. Pour un statut hors 2xx, au plus 4 Kio sont lus et 512 caractères retenus sur une ligne, filtrés par `PublicErrorMessages.sanitize`. Un extrait sensible, comme un chemin ou un justificatif, est omis ; le statut reste.
3. **Identité de l'index.** L'opérateur configure explicitement le modèle et les dimensions. Leur absence est une erreur de configuration, jamais une valeur par défaut implicite. Le provider, le modèle et les dimensions font partie de l'identité de l'index sémantique : en changer un seul interdit la réutilisation et force une reconstruction sûre.
4. **Promotion sur mesure.** La promotion d'un modèle appris ne se déduit pas d'appels HTTP réussis. Un corpus contrôlé et des seuils bloquants de Recall@K, MRR et nDCG s'exécutent sur le modèle réellement configuré sur la machine de qualification. Le contrôle échoue quand le modèle local est indisponible.
5. **`local-hash`.** `LocalHashEmbeddingProvider` reste disponible comme provider de référence, déterministe et sans réseau, sur activation explicite. Il prouve le contrat, le stockage, l'invalidation et les surfaces, et n'est jamais présenté comme appris ni comme un modèle de langage.
6. **Format de l'index.** Le magasin de vecteurs en fichiers écrit le **format v3 : composantes float32 et version des documents** dans l'en-tête. Cette version identifie le contenu et le découpage des documents indexés. Le magasin garde la lecture des index v1, en float64, et v2, en float32 : tous deux se lisent en version de documents 1. La première synchronisation qui écrit un index le publie en v3, puis supprime l'ancien. Les snapshots structurés ne sont pas touchés.
7. **Cache de requêtes.** Les embeddings de requête sont gardés seulement dans un cache LRU borné en mémoire, de 256 entrées. Son contenu est jetable et ne fait jamais autorité.
8. **Recherche exacte.** Le parcours linéaire par cosinus exact reste le backend de référence. MINOS n'ajoute **pas** HNSW, Lucene, une base vectorielle ni un autre backend approché, parce que la mesure a donné `KEEP_CURRENT_M20_BACKEND`. Un changement demande un nouveau goulot mesuré et une décision séparée.
9. **Contrats publics.** Les contrats de l'API Java, du MCP et d'IntelliJ restent additifs et compatibles. Les réponses de statut et de recherche exposent l'identité du provider et du modèle, et marquent les résultats `HEURISTIC`.

### Place de la couche sémantique

10. **Optionnelle.** `MinosApplication.open(...)` démarre sans provider d'embeddings. Un provider se configure explicitement.
11. **Derrière `EmbeddingProvider`.** Le contrat expose l'identité du provider, le modèle et les dimensions. Aucune API métier ne dépend d'un SDK cloud, et un modèle se remplace sans modifier les services de recherche.
12. **Reconstructible.** L'index vectoriel est aligné sur un snapshot actif et peut être supprimé puis reconstruit depuis les faits de MINOS.
13. **`stableKey`.** Les documents possèdent une `stableKey` indépendante du snapshot. La somme de contrôle du contenu permet de réutiliser les vecteurs inchangés et de recalculer seulement ceux des unités modifiées.
14. **Score `HEURISTIC`.** Un score vectoriel peut participer au rappel et au classement. Il n'est jamais promu en relation, en preuve structurelle ou en vérité d'exécution.
15. **Classement hybride.** Les signaux lexical et de graphe sont des dérivations structurées ; le signal sémantique reste heuristique. Leur combinaison est exposée comme une décision de classement, pas comme un fait de code.
16. **Contexte borné avant retour.** Le nombre de documents, les tokens globaux et les tokens par document sont limités explicitement.
17. **MCP en lecture seule.** Les outils sémantiques et hybrides consultent l'état, la recherche et le contexte ; ils ne déclenchent pas silencieusement la construction d'un index.
18. **NEXUS garde sa responsabilité globale.** MINOS peut exporter des candidats locaux au code et leurs signaux. NEXUS reste propriétaire du classement multi-source, de la sélection finale et du budget de contexte global.

Périmètre : services sémantiques et hybrides de `minos-application`, provider appris, index vectoriels de `minos-storage`, surfaces API et MCP. Hors périmètre : un provider distant ou cloud ; TLS vers Ollama.

## Do's and Don'ts

### Do

- Faire installer et choisir le modèle par l'opérateur, puis exiger son nom et ses dimensions.
- Ajouter un modèle en implémentant `EmbeddingProvider`, et rejouer le contrôle de qualité avant de le dire qualifié.
- Tester l'ouverture de l'application et la recherche hybride sans aucun provider configuré.
- Écrire en v3 et tester la lecture d'un index v1 et d'un index v2.
- Faire échouer chaque `embed` vers `minos-ollama` hors du runtime Docker avant toute résolution de nom, par une erreur qui nomme `minos.semantic.endpoint`.
- Borner documents, tokens globaux et tokens par document avant de rendre un contexte hybride.

### Don't

- Ne jamais promouvoir un score vectoriel en relation, en preuve structurelle ou en vérité d'exécution.
- Ne pas ajouter d'hôte accepté, ni suivre une redirection, télécharger un modèle ou gérer des identifiants Ollama.
- Ne pas conclure qu'un modèle est bon parce que ses appels HTTP réussissent.
- Ne pas activer `local-hash` par défaut ni le présenter comme un modèle appris.
- Ne pas faire dépendre une API métier d'un SDK cloud, ni construire un index depuis un outil MCP.
- Ne pas ajouter HNSW, Lucene ou une base vectorielle sans nouveau goulot mesuré ni décision séparée.
- Ne jamais lire l'emplacement d'exécution dans `minos.properties`.

## Consequences

### Positive

- MINOS reste pleinement utilisable sans embeddings, et la recherche sémantique n'augmente pas la certitude des autres analyses.
- La qualité vient d'un vrai modèle appris, sans dépendance cloud obligatoire, et elle est mesurée.
- Le float32 divise par deux la taille brute des composantes par rapport au float64.
- Hors de Docker, le nom `minos-ollama` n'est jamais résolu. Une machine du réseau qui répondrait à ce nom par DNS, LLMNR, NBT-NS ou mDNS ne reçoit donc pas le code en HTTP clair.

### Negative

- L'opérateur installe et lance Ollama, et choisit un modèle lui-même. Un modèle qui échoue au contrôle ne peut pas servir de preuve de qualification.
- Un changement de modèle impose de recalculer tous les vecteurs.
- Le float32 introduit une perte de précision bornée.
- La recherche exacte coûte un temps proportionnel au nombre de vecteurs.

### Risks

- Un consommateur peut lire un score élevé comme une dépendance. La nature `HEURISTIC` jointe à chaque résultat réduit ce risque ; la retirer d'une surface impose de réexaminer la décision.
- Un index beaucoup plus gros que ceux mesurés peut rendre le parcours linéaire trop lent. Une nouvelle mesure qui montre ce goulot déclenche le réexamen du point 8.
- Un endpoint `minos-ollama` écrit dans un `MINOS_HOME` partagé rend la recherche sémantique inutilisable par un lanceur natif. Le message d'erreur et la limite déclarée disent quel paramètre changer.

### Réversibilité

Retirer la couche consiste à supprimer les index vectoriels et la configuration du provider : la recherche lexicale et par graphe demeure, et aucun fait structuré n'est perdu. Les surfaces publiques sémantiques, elles, sont versionnées et ne se retirent pas sans rupture. Une version de MINOS antérieure au format v3 ne voit pas un index v3 : elle annonce un index manquant, que la synchronisation reconstruit. Accepter un autre hôte ou un index approché demande une nouvelle décision.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-semantic-retrieval-consistency.py` : contrat sémantique, guide et textes exigés de cet ADR. Le job `invariants` de `.github/workflows/pr-ci.yml` le lance par son auto-test, qui l'évalue d'abord sur le dépôt ; les scripts `run-final` des jalons M23 à M26 l'appellent aussi.
- Tests lancés par `./mvnw verify` :
  - `OllamaEmbeddingProviderTest` et `OllamaEmbeddingProviderRuntimeLocationTest` (`minos-application`) : bouclage et `minos-ollama` acceptés, hôtes distants refusés, `minos-ollama` hors de Docker refusé à l'usage avant toute résolution de nom ;
  - `FileSemanticVectorStoreTest` (`minos-storage`) : écriture v3 en float32 avec la version des documents, lecture v1 et v2, migration au remplacement suivant ;
  - `SemanticCodeIntelligenceApiContractTest` (`minos-api`) : capacité sémantique désactivée par défaut, contexte hybride borné.

### Manual Enforcement

- Un résultat sémantique reste `HEURISTIC`, et aucun outil MCP ne construit d'index.
- Aucun hôte n'est accepté en plus du bouclage et de `minos-ollama`, et aucun backend approché n'entre sans mesure.
- Le contrôle de qualité d'un modèle (`scripts/m23/evaluate-learned-quality.py`) se lance à la main, sur une machine où Ollama tourne.

### Écarts constatés

- Relevé le 2026-10-23 : le cache des embeddings de requête est aussi borné en octets, à 8 Mio, ce que le point 7 ne dit pas. Preuve : `minos-application/src/main/java/com/minos/application/semantic/SemanticSearchService.java:22`. Sa part du tas est fixée par [DATA-0090](DATA-0090-port-de-connaissance-et-persistance-des-snapshots-etendue-des-declarations.md) (point 19). Suite prévue : non fixée.

## References

- Jalons : [`M20_EXECUTION.md`](../../project/roadmap/M20_EXECUTION.md), [`M23_EXECUTION.md`](../../project/roadmap/M23_EXECUTION.md) ; mesure d'échelle : [`semantic-scale-qualification.md`](../../developer/semantic-scale-qualification.md).
- Changements OpenSpec : `reserver-minos-ollama-au-runtime-docker` (point 2, constat AUD-SEC-07) et `nommer-les-refus-et-versionner-les-documents-semantiques` (point 6).
- Vues arc42 : [section 4](../arc42/04-strategie-solution.md), [section 8](../arc42/08-concepts-transverses.md), [section 11](../arc42/11-risques-dette.md) ; [recherche sémantique](../diagrams/capacites/recherche-semantique.md).
- Développeur : [`semantic-retrieval-2.md`](../../developer/semantic-retrieval-2.md), [`semantic-hybrid-intelligence.md`](../../developer/semantic-hybrid-intelligence.md).
- Mise en œuvre et qualification sur une installation Docker : [fiche BE-0031](../../project/history/adr/mise-en-oeuvre/BE-0031.md).
- Décisions liées : [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md) (MCP en lecture seule), [ARCH-0020](ARCH-0020-minos-nexus-json-boundary.md) (frontière avec NEXUS).
- Remplace : [BE-0031](../../project/history/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) (tous les points, aux mêmes numéros ; seul le point 6 change de sens), qui a remplacé [BE-0029](../../project/history/adr/BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md) (points 3, 5 et 10 à 18).
