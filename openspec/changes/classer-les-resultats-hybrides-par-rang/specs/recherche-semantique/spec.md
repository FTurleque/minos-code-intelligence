## ADDED Requirements

### Requirement: Le profil par rang fusionne deux classements au lieu de deux échelles
Sous le profil `rank-fusion`, le score d'un document SHALL ne dépendre que de son rang dans le classement structuré et de son rang dans le classement sémantique, chacun pondéré. Un document absent d'un classement SHALL n'en recevoir aucune part. Le score SHALL rester entre 0 et 1, et valoir 1 pour un document premier des deux. À score égal, l'ordre SHALL suivre la clé stable. Sans index sémantique, l'ordre SHALL être celui du classement structuré.

#### Scenario: Échelle sémantique sans effet
- **GIVEN** deux index du même corpus dont les similarités diffèrent, mais donnent le même ordre
- **WHEN** la même requête est exécutée sous `rank-fusion`
- **THEN** les documents, leur ordre et leurs scores sont identiques

#### Scenario: Premier des deux classements
- **GIVEN** un document premier du classement structuré et du classement sémantique
- **WHEN** la requête est exécutée
- **THEN** il est rendu premier avec un score de 1,0

#### Scenario: Document d'un seul classement
- **GIVEN** un document sans aucun mot de la requête, mais bien classé par la sémantique
- **WHEN** la requête est exécutée
- **THEN** il est rendu, avec un signal `SEMANTIC` et sans signal `LEXICAL`

#### Scenario: Petite limite, même début
- **GIVEN** un corpus de plus de 50 documents qui répondent à la requête
- **WHEN** la requête est exécutée avec `limit` à 10, puis à 50
- **THEN** les dix premiers documents sont les mêmes, dans le même ordre et avec les mêmes scores

#### Scenario: Aucun index sémantique
- **GIVEN** un projet sans index sémantique
- **WHEN** la requête est exécutée sous `rank-fusion`
- **THEN** `semanticAvailable` vaut faux et l'ordre est celui du classement structuré

### Requirement: Un terme rare pèse plus qu'un terme fréquent dans le profil par rang
Sous le profil `rank-fusion`, le signal lexical SHALL pondérer chaque terme de la requête par sa rareté dans le corpus, calculée sur le nombre de documents qui le portent. Un document qui porte tous les termes SHALL garder un signal de 1,0. Le poids en mémoire du corpus SHALL NOT augmenter pour cette pondération.

#### Scenario: Rare contre fréquent
- **GIVEN** un corpus où `snapshot` figure dans la moitié des documents et `quarantine` dans un seul, et deux documents qui ne portent chacun qu'un des deux mots
- **WHEN** la requête « snapshot quarantine » est exécutée sous `rank-fusion`
- **THEN** le signal lexical du document qui porte `quarantine` est strictement supérieur à celui de l'autre

#### Scenario: Tous les termes présents
- **GIVEN** un document qui porte tous les termes de la requête
- **WHEN** la requête est exécutée
- **THEN** son signal lexical vaut 1,0

#### Scenario: Terme absent du corpus
- **GIVEN** une requête d'un terme présent et d'un terme absent de tout le corpus
- **WHEN** elle est exécutée
- **THEN** elle ne lève aucune erreur et le document qui porte le premier terme a un signal strictement entre 0 et 1

#### Scenario: Poids du corpus inchangé
- **GIVEN** le même corpus
- **WHEN** son poids en cache est relevé sous chacun des deux profils
- **THEN** les deux valeurs sont égales

### Requirement: L'opérateur choisit le profil de classement et la réponse le nomme
MINOS SHALL lire le profil de classement hybride dans `MINOS_HYBRID_RANKING_PROFILE`, aux valeurs `linear` et `rank-fusion`, et appliquer le profil par défaut quand la variable est absente ou vide. Une autre valeur SHALL être refusée au démarrage. Chaque résultat SHALL nommer le profil dans `rankingMode`.

#### Scenario: Profil choisi
- **GIVEN** `MINOS_HYBRID_RANKING_PROFILE=rank-fusion` et un index sémantique prêt
- **WHEN** une recherche hybride est exécutée
- **THEN** chaque résultat porte `rankingMode` à `RANK_FUSION_LEXICAL_GRAPH_SEMANTIC`

#### Scenario: Profil linéaire
- **GIVEN** `MINOS_HYBRID_RANKING_PROFILE=linear` et un index sémantique prêt
- **WHEN** une recherche hybride est exécutée
- **THEN** chaque résultat porte `rankingMode` à `LEXICAL_GRAPH_SEMANTIC`, comme avant ce changement

#### Scenario: Valeur inconnue
- **GIVEN** `MINOS_HYBRID_RANKING_PROFILE=bm25`
- **WHEN** une commande ouvre l'application
- **THEN** elle échoue avec un message qui nomme la variable et les deux valeurs admises, et aucune recherche n'est rendue

### Requirement: Le profil linéaire garde son classement
Sous le profil `linear`, la recherche hybride SHALL rendre, sur un index stable, les mêmes documents, dans le même ordre et avec les mêmes scores et signaux qu'avant l'ajout du profil par rang.

#### Scenario: Référence de classement
- **GIVEN** le corpus de classement des tests et sa référence versionnée
- **WHEN** chaque requête est classée sous `linear`
- **THEN** le résultat est identique à la référence, octet pour octet

### Requirement: Le profil par défaut ne change que sur une comparaison favorable
Le profil `rank-fusion` SHALL NOT être le profil par défaut tant que le dépôt ne porte pas, pour chaque fournisseur de vecteurs de référence, une comparaison favorable au profil `linear` sur la partition réservée du corpus gelé. Un contrôle de fusion SHALL refuser un défaut `rank-fusion` sans ces comparaisons.

#### Scenario: Promotion prouvée
- **GIVEN** un défaut `rank-fusion` et une paire de rapports favorable pour chaque fournisseur de référence
- **WHEN** `python scripts/quality/check-retrieval-corpus.py` est exécuté
- **THEN** le code est 0

#### Scenario: Preuve manquante pour un fournisseur
- **GIVEN** un défaut `rank-fusion` et une paire de rapports pour `local-hash` seulement
- **WHEN** le contrôle est exécuté
- **THEN** le code est non nul et le fournisseur sans preuve est nommé

#### Scenario: Preuve de la mauvaise partition
- **GIVEN** un défaut `rank-fusion` et des rapports favorables sur la partition de développement
- **WHEN** le contrôle est exécuté
- **THEN** le code est non nul

#### Scenario: Défaut linéaire
- **GIVEN** un défaut `linear` et aucune comparaison versionnée
- **WHEN** le contrôle est exécuté
- **THEN** le code est 0

### Requirement: Une limitation de la recherche sémantique est reprise par la recherche hybride
Quand la recherche sémantique ne rend aucun classement parce que l'index a changé, n'est plus prêt ou a disparu pendant la requête, la recherche hybride SHALL répondre par les seuls signaux structurés, avec `semanticAvailable` à faux et la limitation de la recherche sémantique. Elle SHALL NOT annoncer une sémantique disponible aux scores nuls.

#### Scenario: Index changé à chaque tentative
- **GIVEN** un magasin de test dont l'index change à chaque tentative de lecture
- **WHEN** une recherche hybride est exécutée
- **THEN** `semanticAvailable` vaut faux, `limitations` contient `SEMANTIC_INDEX_CHANGED_DURING_QUERY` et `SEMANTIC_SIGNAL_UNAVAILABLE_STRUCTURED_FALLBACK_USED`
- **AND** les résultats sont ceux du classement structuré

#### Scenario: Index supprimé entre l'état et les métadonnées
- **GIVEN** un magasin de test qui perd l'index après la lecture de l'état
- **WHEN** une recherche hybride est exécutée
- **THEN** elle rend le classement structuré avec une limitation, et aucune exception ne sort

#### Scenario: Index supprimé avant la lecture des documents
- **GIVEN** aucun corpus en mémoire, et un magasin de test qui perd l'index entre la lecture des métadonnées et celle des documents
- **WHEN** une recherche hybride est exécutée
- **THEN** elle rend le classement structuré avec une limitation, et aucune exception ne sort

#### Scenario: Aucun document proche
- **GIVEN** un index prêt et stable, et une requête dont aucun vecteur n'est proche
- **WHEN** une recherche hybride est exécutée
- **THEN** `semanticAvailable` vaut vrai et aucune de ces deux limitations n'est rendue

## MODIFIED Requirements

### Requirement: La segmentation ne change pas le signal d'un texte sans identifiant composé
Pour un document et une requête qui ne contiennent aucun identifiant composé, le signal lexical SHALL être égal, au bit près, à celui que rend le calcul sans segmentation. Un mot d'un seul caractère issu de la segmentation SHALL NOT devenir un terme. L'égalité au bit près vaut pour le profil de classement `linear` ; le profil `rank-fusion` pondère les termes par leur rareté.

#### Scenario: Corpus sans identifiant composé
- **GIVEN** le corpus de classement des tests, réduit aux documents et requêtes sans `_` ni majuscule interne
- **WHEN** chaque requête est classée par le calcul de référence sans segmentation, gardé dans le test, puis par le calcul livré
- **THEN** les deux classements sont identiques octet pour octet, scores compris
- **AND** le corpus réduit n'est pas vide

#### Scenario: Mot d'un caractère
- **GIVEN** un document qui contient `xValue`
- **WHEN** la base lexicale est interrogée par « x », puis par « value »
- **THEN** la première requête est refusée ou ne rend rien, comme avant ce changement, et la seconde rend le document

#### Scenario: Accents et écritures sans casse
- **GIVEN** un document qui contient les mots « politique d'authentification » et un identifiant en écriture sans casse
- **WHEN** la base lexicale est interrogée par « authentification »
- **THEN** le document est rendu avec le même signal qu'avant ce changement

### Requirement: Un index modifié pendant une requête reste détecté
La recherche sémantique SHALL comparer l'identité de l'index avant et après la recherche vectorielle. Si elle a changé, la requête SHALL être rejouée ou signaler que l'index a changé pendant la requête ; elle SHALL NOT rendre des résultats rattachés à un autre index.

#### Scenario: Index remplacé pendant la recherche
- **GIVEN** un store qui change d'index entre la recherche vectorielle et le contrôle de fin
- **WHEN** une recherche sémantique est exécutée
- **THEN** la recherche est rejouée, puis signale `SEMANTIC_INDEX_CHANGED_DURING_QUERY` si le changement persiste

#### Scenario: Index stable
- **GIVEN** un index inchangé pendant la requête et le profil de classement `linear`
- **WHEN** une recherche hybride est exécutée
- **THEN** les résultats sont identiques, à l'octet, à ceux d'avant ce changement sur les fixtures de qualification
