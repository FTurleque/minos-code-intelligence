---
id: BE-0031
title: "Utiliser un modèle d'embeddings appris et local, et n'ajouter un index vectoriel approché que sur mesure"
domain: backend
rules: false
---

# Utiliser un modèle d'embeddings appris et local, et n'ajouter un index vectoriel approché que sur mesure

## Context

La couche sémantique de MINOS est optionnelle, reconstructible, et ses résultats restent `HEURISTIC` ([BE-0029](BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md)). Son provider de référence, `local-hash`, prouve que la chaîne fonctionne, pas que la recherche comprend le sens d'une question. Il faut donc un vrai modèle appris pour améliorer la qualité, sans transformer un score de similarité en fait de code.

Le coût de la recherche est connu. La mesure d'échelle du jalon M21 (profil STANDARD, lot S8) porte sur le backend exact, qui parcourt tous les vecteurs. Elle conclut `KEEP_CURRENT_M20_BACKEND` : aucun index approché (ANN, *approximate nearest neighbours*) ni base vectorielle n'est nécessaire pour tenir le seuil mesuré.

### Critères de décision

1. Le code envoyé au modèle ne quitte ni le poste ni le réseau Docker géré par MINOS. Ce critère prime.
2. La qualité d'un modèle est mesurée, jamais affirmée.
3. Une structure plus complexe ne s'ajoute que sur un goulot mesuré.
4. Un index déjà écrit reste lisible ou se reconstruit sans toucher aux snapshots structurés.

### Alternatives

Étudiées au jalon M23 (2026-07-28) :

- **Renommer `local-hash` en modèle sémantique de production** — écarté : c'est un hachage signé de caractéristiques, pas un modèle appris.
- **Télécharger automatiquement un modèle** — écarté : la reproductibilité locale, le contrôle des licences et le fonctionnement hors ligne en seraient affaiblis.
- **Accepter n'importe quel endpoint HTTP d'embeddings** — écarté : le provider intégré est volontairement local. Un provider distant ou cloud demande un contrat explicite séparé.
- **Ajouter un index approché tout de suite** — écarté : le backend est déjà mesuré, avec le verdict `KEEP_CURRENT_M20_BACKEND`. L'architecture ne prime pas sur les mesures.

Pour un endpoint `minos-ollama` hors de Docker, décision du propriétaire du 2026-10-17 (changement `reserver-minos-ollama-au-runtime-docker`, D1) :

- **Refuser à l'ouverture de l'application** — écarté : un lanceur natif ne pourrait plus ouvrir un `MINOS_HOME` configuré pour Docker, même sans recherche sémantique.
- **Désactiver le provider en silence** — écarté : une capacité configurée disparaîtrait sans le dire.

## Decision

**Statut : acceptée (2026-07-28).** Origine : jalon M23, dont la qualification finale, condition de la promotion, a réussi à la même date.

1. **Provider appris.** MINOS fournit un provider d'embeddings appris, adossé à un endpoint **Ollama local `/api/embed`** géré par l'opérateur.
2. **Hôtes acceptés.** Le transport du provider appris intégré accepte les adresses de bouclage (*loopback*) : `localhost`, `127.0.0.0/8` et le bouclage IPv6. La seule exception est `minos-ollama`, le service du réseau Docker géré par MINOS, joint **seulement depuis le runtime Docker** (`MINOS_RUNTIME_LOCATION=docker`).
   - Le transport ne vise jamais un hôte cloud, ne suit aucune redirection, ne télécharge aucun modèle et ne gère aucun identifiant Ollama. Vers ces hôtes, HTTP en clair est admis.
   - Hors du runtime Docker, le provider qui vise `minos-ollama` se construit et l'application s'ouvre, mais chaque `embed` échoue avant toute résolution de nom. L'erreur nomme le paramètre `minos.semantic.endpoint` et l'emplacement attendu. Aucun autre endpoint n'est essayé.
   - Dans ce cas, le provider déclare la limite `OLLAMA_MANAGED_SERVICE_UNREACHABLE_OUTSIDE_DOCKER` aux statuts et rapports sémantiques.
   - L'emplacement d'exécution vient de `MinosRuntimeSettings.runtimeLocation()`, qui lit la propriété système `minos.runtime.location` puis la variable `MINOS_RUNTIME_LOCATION`, **jamais** le fichier `minos.properties`, partagé par tous les lanceurs d'un même `MINOS_HOME`. Une valeur inconnue est refusée en la nommant.
   - Les délais et la taille des réponses sont bornés : 16 Mio pour une réponse valide. Pour un statut hors 2xx, au plus 4 Kio sont lus et 512 caractères retenus sur une ligne, filtrés par `PublicErrorMessages.sanitize`. Un extrait sensible, comme un chemin ou un justificatif, est omis ; le statut reste.
3. **Identité de l'index.** L'opérateur configure explicitement le modèle et les dimensions. Leur absence est une erreur de configuration, jamais une valeur par défaut implicite. Le provider, le modèle et les dimensions font partie de l'identité de l'index sémantique : en changer un seul interdit la réutilisation et force une reconstruction sûre.
4. **Promotion sur mesure.** La promotion d'un modèle appris ne se déduit pas d'appels HTTP réussis. Un corpus contrôlé et des seuils bloquants de Recall@K, MRR et nDCG s'exécutent sur le modèle réellement configuré sur la machine de qualification. Le contrôle échoue quand le modèle local est indisponible.
5. **`local-hash`.** Il reste disponible comme provider de référence déterministe, sur activation explicite, et n'est jamais présenté comme appris.
6. **Format de l'index.** Le magasin de vecteurs en fichiers écrit le **format v2, à composantes float32**, et garde la lecture des index v1 en float64. La synchronisation réussie suivante réécrit l'index en v2. Les snapshots structurés ne sont pas touchés.
7. **Cache de requêtes.** Les embeddings de requête sont gardés seulement dans un cache LRU borné en mémoire, de 256 entrées. Son contenu est jetable et ne fait jamais autorité.
8. **Recherche exacte.** Le parcours linéaire par cosinus exact reste le backend de référence. MINOS n'ajoute **pas** HNSW, Lucene, une base vectorielle ni un autre backend approché, parce que la mesure a donné `KEEP_CURRENT_M20_BACKEND`. Un changement demande un nouveau goulot mesuré et une décision séparée.
9. **Contrats publics.** Les contrats de l'API Java, du MCP et d'IntelliJ restent additifs et compatibles. Les réponses de statut et de recherche exposent l'identité du provider et du modèle, et marquent les résultats `HEURISTIC`.

Périmètre : provider appris et recherche sémantique de `minos-application`, index vectoriel en fichiers de `minos-storage`. Hors périmètre : un provider distant ou cloud ; TLS vers Ollama.

## Do's and Don'ts

### Do

- Faire installer et choisir le modèle par l'opérateur, puis exiger son nom et ses dimensions.
- Rejouer le contrôle de qualité sur chaque modèle avant de le dire qualifié.
- Écrire en v2 et tester la lecture d'un index v1.
- Faire échouer chaque `embed` vers `minos-ollama` hors du runtime Docker avant toute résolution de nom, par une erreur qui nomme `minos.semantic.endpoint`.

### Don't

- Ne pas ajouter d'hôte accepté, ni suivre une redirection, télécharger un modèle ou gérer des identifiants Ollama.
- Ne pas conclure qu'un modèle est bon parce que ses appels HTTP réussissent.
- Ne jamais présenter `local-hash` comme un modèle appris.
- Ne pas ajouter HNSW, Lucene ou une base vectorielle sans nouveau goulot mesuré ni décision séparée.
- Ne jamais lire l'emplacement d'exécution dans `minos.properties`.

## Consequences

### Positive

- La qualité sémantique vient d'un vrai modèle appris, sans dépendance cloud obligatoire, et elle est mesurée.
- Le float32 divise par deux la taille brute des composantes par rapport au float64.
- Une requête répétée ne recalcule pas son embedding, dans la limite d'un cache propre au processus.
- Hors de Docker, le nom `minos-ollama` n'est jamais résolu. Une machine du réseau qui répondrait à ce nom par DNS, LLMNR, NBT-NS ou mDNS ne reçoit donc pas le code en HTTP clair.

### Negative

- L'opérateur installe et lance Ollama, et choisit un modèle lui-même.
- La qualité et les dimensions dépendent du modèle. Un modèle qui échoue au contrôle ne peut pas servir de preuve de qualification.
- Le float32 introduit une perte de précision bornée par rapport à la représentation en double précision.
- La recherche exacte reste proportionnelle au nombre de vecteurs.

### Risks

- Un index beaucoup plus gros que ceux mesurés peut rendre le parcours linéaire trop lent. Une nouvelle mesure qui montre ce goulot déclenche le réexamen du point 8.
- Un endpoint `minos-ollama` écrit dans un `MINOS_HOME` partagé rend la recherche sémantique inutilisable par un lanceur natif. Le message d'erreur et la limite déclarée disent quel paramètre changer.

### Réversibilité

Désactiver le provider appris suffit à revenir à la recherche lexicale et par graphe ; les snapshots structurés restent intacts. Une version de MINOS antérieure au format v2 ne lit pas un index v2 : il se supprime et se reconstruit. Accepter un autre hôte ou un index approché demande une nouvelle décision.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-semantic-retrieval-consistency.py` : contrat sémantique, guide et textes exigés de cet ADR. Il est lancé seulement par `scripts/m23/run-final.ps1` et `scripts/m24/run-final.ps1` ; aucun workflow ne l'exécute.
- `OllamaEmbeddingProviderTest` et `OllamaEmbeddingProviderRuntimeLocationTest` (`minos-application`), par `./mvnw verify` : bouclage et `minos-ollama` acceptés, hôtes distants refusés, `minos-ollama` hors de Docker refusé à l'usage avant toute résolution de nom.
- `FileSemanticVectorStoreTest` (`minos-storage`) : écriture v2 en float32, lecture v1 et migration au remplacement suivant.

### Manual Enforcement

- Aucun hôte n'est accepté en plus du bouclage et de `minos-ollama`, et aucun backend approché n'entre sans mesure.
- Le contrôle de qualité d'un modèle (`scripts/m23/evaluate-learned-quality.py`) se lance à la main, sur une machine où Ollama tourne.

### Écarts constatés

- Relevé le 2026-10-23 : le cache des embeddings de requête est aussi borné en octets, à 8 Mio, ce que le point 7 ne dit pas. Preuve : `minos-application/src/main/java/com/minos/application/semantic/SemanticSearchService.java:20`. Sa part du tas est fixée par [DATA-0085](DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md) (point 19). Suite prévue : non fixée.

## References

- Jalon et qualification : [`M23_EXECUTION.md`](../../project/roadmap/M23_EXECUTION.md) ; mesure d'échelle : [`semantic-scale-qualification.md`](../../developer/semantic-scale-qualification.md).
- Changement OpenSpec : `reserver-minos-ollama-au-runtime-docker` (point 2, constat AUD-SEC-07).
- Vues arc42 : [section 8](../arc42/08-concepts-transverses.md), [section 11](../arc42/11-risques-dette.md) ; [recherche sémantique](../diagrams/capacites/recherche-semantique.md).
- Développeur : [`semantic-retrieval-2.md`](../../developer/semantic-retrieval-2.md).
- Mise en œuvre et qualification sur une installation Docker : [fiche BE-0031](../../project/history/adr/mise-en-oeuvre/BE-0031.md).
- Décision liée : [BE-0029](BE-0029-optional-rebuildable-semantic-layer-and-hybrid-ranking.md) (couche sémantique optionnelle).
