# Surface d'exploration sémantique

Comment la consultation de l'index sémantique est construite : lectures du port vectoriel, service applicatif,
API Java, surface HTTP locale. Usage : [Explorer l'index sémantique](../user/semantic-explorer.md). Décision :
[ARCH-0082](../architecture/adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md).

## Où vit quoi

| Élément | Module | Rôle |
|---|---|---|
| `SemanticVectorStore.documentPage`, `storedDocument` | `minos-domain` | lectures additives du port, à défaut dérivé de `documents()` et de `load()` |
| `PostgresSemanticReadQueries.documentPage`, `storedDocument` | `minos-storage` | une requête par lecture ; la page ne lit pas la colonne `embedding` |
| `ProjectMutationSemanticVectorStore` | `minos-storage` | délègue les deux lectures au magasin local, dont l'index chargé est en cache |
| `SemanticCorpusQueryService` | `minos-application` | projets, page de documents, détail, voisins, recherche déléguée |
| `SemanticVectorStore.vectorPage` | `minos-domain` | lecture additive des vecteurs par lots (1 000 au plus), à défaut dérivé de `load()` |
| `SemanticProjection`, `SemanticProjectionStore` | `minos-domain` | modèle d'une projection et port de son cache dérivé |
| `FileSemanticVectorStore.vectorPage`, `checksums` ; `PostgresSemanticReadQueries.vectorPage` | `minos-storage` | lots lus par parcours du fichier, ou par une requête sans le contenu ; jamais par `load()` |
| `FileSemanticProjectionStore` | `minos-storage` | cache `semantic-projections/<projet>/projection-v1.bin`, pour les deux backends |
| `SemanticProjectionService`, `ProjectionPreparation`, `PrincipalAxes` | `minos-application` | préparation (échantillon, PCA), statut, points |
| `SemanticProjectionCommand` | `minos-cli` | `minos semantic projection prepare\|status` |
| `SemanticExplorationApi`, `LocalSemanticExplorationApi` | `minos-api` | contrat Java v1, DTO propres |
| `ExplorerLaunchRoute`, `ExplorerCommandLine` | `minos-cli` | commande, options, codes de sortie |
| `ExplorerLaunchRouteProvider` | `minos-app` | route enregistrée par `META-INF/services`, refus avant ouverture |
| `ExplorerSession`, `ExplorerServer`, `RequestGuard`, `ExplorerApi` | `minos-explorer` | écoute, contrôles, routes, page embarquée |

`minos-cli` ne dépend pas de `minos-explorer` : comme pour `minos mcp`, le lanceur appelle une interface que
l'assemblage fournit par `ServiceLoader`. Le test ArchUnit `ModuleArchitectureTest` impose que seule
`ExplorerLaunchRouteProvider` atteigne la surface, que `minos-explorer` n'utilise ni adaptateur de stockage ni
JDBC, et qu'aucun autre module n'ouvre d'écoute réseau.

## Identité d'index et curseur

Une lecture nomme l'index qu'elle a lu : `(projectId, snapshotId, providerId, modelId, dimensions,
documentsFingerprint)`, où l'empreinte est le SHA-256 des couples clé stable / checksum triés. L'empreinte est
calculée une fois par index (les métadonnées, date de construction comprise, servent de clé de cache) à partir
de `checksums()`, qui ne lit ni contenu ni vecteur.

Le curseur d'une page est opaque : il porte l'empreinte de cette identité et la dernière clé stable rendue. Un
curseur présenté pour une autre identité, ou une page dont les métadonnées diffèrent de la première lue dans la
même requête, lève `IndexChangedException` (`409` en HTTP, `UNAVAILABLE` dans l'API Java).

L'ordre des clés stables est celui du magasin : comparaison de chaînes Java pour le magasin local,
`ORDER BY stable_key` (collation de la base) pour PostgreSQL. Il est cohérent d'une page à l'autre dans un même
magasin ; il n'est pas garanti identique entre les deux pour des clés non ASCII.

## Filtres

Les filtres s'appliquent dans le service, après la lecture d'une page du magasin, sur la description de chaque
document. Une page filtrée lit au plus 2 000 documents ; au-delà, elle est rendue courte avec un curseur et la
limite `SEMANTIC_DOCUMENT_FILTER_SCAN_BOUNDED`. Module et langage sont résolus, le temps de la requête, par les lectures de la vue active
(`CodeKnowledgeSnapshotStore.loadActiveReadView`) : un document de symbole ou de fragment par son symbole
(`findSymbolById`), un document de fichier par le symbole de plus petite clé de son fichier (`findFileSymbols`,
une lecture par document de fichier). Le service ne garde aucun symbole au-delà de la requête : une vue évincée
par le store emporte ses symboles. Si l'index ne décrit pas le snapshot actif, module et langage sont absents et
la limite `SEMANTIC_DOCUMENT_SYMBOLS_UNRESOLVED_INDEX_NOT_ALIGNED` est rendue.

Pour une recherche, le classement est celui de `SemanticSearchService` ou de `HybridSearchService`, bornes
comprises ; un filtre retire des résultats et chaque résultat garde le rang (`rank`) que le service lui a donné.

## Détail et source

`detail` lit le document et son vecteur par `storedDocument`, puis relit la source par `LocalSourceReader`, à
partir du `fileId` **stocké dans l'index** : aucun chemin ne vient de l'appelant. Un identifiant qui sort de la
racine du projet, un fichier absent ou illisible donnent `SOURCE_INTROUVABLE`, sans rien lire. Le contenu d'un
`CHUNK` est comparé à ce que l'indexation produirait aujourd'hui (`SemanticDocumentFactory.chunkContent`, la
fonction que la construction de l'index utilise) : `IDENTIQUE` ou `DIFFERENTE`. `SYMBOL` et `FILE` sont
`NON_COMPARABLE`.

## API HTTP, contrat 1

Préfixe `/api/v1/`. Toutes les réponses sont du JSON (`DeterministicJson`), avec `X-Content-Type-Options:
nosniff`. Autorisation de chaque route : `Authorization: Bearer <jeton>`, `Host` local, `Origin` absent ou égal
à l'origine servie, `Sec-Fetch-Site` absent, `same-origin` ou `none`.

Hors de l'API, `RequestGuard` classe la requête : le `GET` de `/`, `/app.css`, `/map.js` ou `/app.js` (`Target.PAGE_READ`)
est servi quel que soit `Sec-Fetch-Site`, pour qu'un lien suivi depuis une autre page ouvre la surface ; `Host`
et `Origin` y restent contrôlés. Toute autre requête hors API (`Target.OTHER`) garde le refus des requêtes
venues d'un autre site. Un refus hors API répond par un texte fixe (`text/plain`), identique quel que soit le
motif.

| Route | Entrées | Sortie |
|---|---|---|
| `GET projects` | — | `contractVersion`, `projects[]` : `projectId`, `name`, `indexState`, `providerId`, `modelId`, `dimensions`, `activeSnapshotId`, `indexedSnapshotId`, `documentCount`, `limitations` |
| `GET projects/{p}/documents` | `cursor`, `limit` 1–200 (défaut 50), `kind`, `module`, `language`, `filePrefix` | `index`, `totalDocuments`, `documents[]`, `nextCursor`, `limitations` |
| `GET projects/{p}/documents/{stableKey}` | — | `index`, `document`, `indexedContent`, `currentSource`, `divergence`, `limitations` |
| `GET projects/{p}/documents/{stableKey}/neighbors` | `limit` 1–200 (défaut 20) | `index`, `stableKey`, `neighbors[]` : `document`, `score`, `scoreKind`, `limitations` |
| `GET projects/{p}/projection` | — | `projectId`, `state`, `cause`, `prepareCommand`, `indexDocumentCount`, `projection` (`index`, `method`, `methodVersion`, `parameters`, `seed`, `kinds`, `maxPoints`, `pointCount`, `candidateCount`, `documentCount`, `sampled`, `explainedVariance`) ou `null` |
| `GET projects/{p}/projection/points` | `offset` (défaut 0), `limit` 1–5 000 (défaut 5 000) | les champs du statut, puis `offset`, `total`, `points[]` : `stableKey`, `kind`, `x`, `y` |
| `POST projects/{p}/search` | corps JSON plat : `query` (≤ 64 Kio), `mode` `semantic`\|`hybrid`, `limit` (≤ 1 000 / 500, défaut 20), `minimumScore`, filtres | `index`, `snapshotId`, `mode`, `rankedCount`, `hits[]` : `rank`, `document`, `score`, `scoreKind`, `signals[]`, `limitations` |

`{p}` est l'identifiant ou le nom du projet ; `{stableKey}` est encodé en un seul segment (`%2F` pour `/`).
Un `document` porte `stableKey`, `kind`, `sourceId`, `fileId`, `startLine`, `endLine`, `contentChecksum`,
`contentLength`, `symbol` (`name`, `qualifiedName`, `kind`, ou `null` s'il n'est pas résolu), `language`,
`moduleId`. `scoreKind` vaut `COSINE_SIMILARITY` ou `HYBRID_SCORE`.

Erreurs : `{"error":{"code","message"}}`. `400` usage (borne nommée), `401` jeton, `403` hôte ou origine (corps
vide pour ces deux refus), `404` projet, document ou route, `405` méthode (en-tête `Allow`), `409`
`INDEX_CHANGED`, `415` corps non JSON, `503` `BUSY` ou `TIMEOUT`, `500` opaque (la sortie d'erreur de la
commande reçoit le seul nom de la classe de l'exception).

Le contrat évolue de façon additive sous ce préfixe ; une rupture publie `/api/v2/` à côté.

**Langue des constantes (ARCH-0016).** Toute constante nouvelle du contrat (valeur sérialisée, code d'erreur)
s'écrit en anglais. Les huit valeurs françaises de la version 1 (état de projection `ABSENTE`, `PRETE`, `PERIMEE`,
`ECHOUEE` ; divergence `IDENTIQUE`, `DIFFERENTE`, `SOURCE_INTROUVABLE`, `NON_COMPARABLE`) forment une liste close :
aucune n'est ajoutée, renommée ni retirée sous `/api/v1/`. `ExplorerContractValuesTest` (`minos-explorer`),
`SemanticExplorationApiContractTest` (`minos-api`) et `SemanticProjectionCommandLineTest` (`minos-cli`) tiennent les
valeurs sérialisées champ par champ ; le champ `limitations`, liste ouverte, n'en fait pas partie.

**Codes d'erreur.** `ExplorerErrorCode` (visibilité package) est la liste fermée des codes ; `ExplorerApi.Answer.error`
ne reçoit que ce type, si bien qu'une réponse hors liste ne compile pas. Chaque code de
`ProjectResolver.ErrorCode` y a son code de même nom (`ExplorerErrorCode.of`). La page traduit le code par la table
`ERROR_LABELS` d'`app.js` et n'affiche jamais `error.message` ; un code sans libellé donne « La requête a échoué
(code …). », une réponse sans code « La requête a échoué (sans code, statut …). ». La reprise sur `409` se décide sur
le code `INDEX_CHANGED`, ou sur le statut quand la réponse n'a pas de code.

## Projection 2D

Une projection est un **cache dérivé** : elle se recalcule à volonté depuis l'index. Elle est préparée par la
commande `minos semantic projection prepare` et par elle seule ; les deux routes de projection sont des `GET`,
toute autre méthode rend `405`, et aucune lecture ne lit de vecteur ni ne calcule (`ExplorerProjectionRoutesTest`,
`SemanticProjectionServiceTest`).

**Préparation** (`ProjectionPreparation`). La sélection est un parcours de l'index par `vectorPage` ; les étapes
suivantes lisent soit une copie de l'échantillon en mémoire, soit l'index à nouveau, selon la mémoire :

1. *select* : parmi les documents des natures demandées, les `maxPoints` de plus petit rang sont retenus ; le rang
   d'un document est `sha256(graine ␟ stableKey)`, donc la même graine tire le même échantillon du même index ;
2. *copy* (stratégie `IN_MEMORY` seulement) : si la matrice `float` de l'échantillon (`points × dimensions × 4`
   octets, plus la position de chaque ligne) tient dans ce qui reste du budget (`WorkingMemory.fits`, une question
   sans effet sur la mémoire tenue ni sur le pic), un second parcours la remplit dans l'ordre où le magasin rend
   ses pages ; un index remplacé pendant la copie refuse la préparation ;
3. *center* : moyenne des vecteurs retenus ;
4. *fit* : itération de sous-espace à deux vecteurs, 40 itérations au plus, arrêt quand la base ne bouge plus
   (`PrincipalAxes.TOLERANCE`) ;
5. *project* : coordonnées des points retenus, rotation sur les deux axes principaux de la base, signe de chaque
   axe fixé (première valeur non nulle de sa direction positive), mise à l'échelle commune dans `[-1, 1]`.

En stratégie `IN_MEMORY`, l'index est lu deux fois (`passes` = 2) et *center*, *fit* et *project* parcourent la
copie ; en stratégie `STREAMED`, chacune de ces étapes (une par itération pour *fit*) est un parcours de l'index
(`passes` = 3 + le nombre d'itérations). `PreparationReport` porte la stratégie et le nombre d'itérations. Les
deux stratégies calculent sur la composante arrondie en `float` et visitent les vecteurs dans le même ordre : elles
publient les mêmes coordonnées, au bit près (`SemanticProjectionServiceTest`). Le calcul de l'arrondi est sans effet
pour le stockage local, dont les valeurs sont déjà des `float` ; il peut déplacer au dernier chiffre une
coordonnée préparée sous PostgreSQL.

Les sommes sont faites dans l'ordre où le magasin rend ses pages et les fonctions trigonométriques par `StrictMath` : deux
préparations identiques publient deux fichiers identiques octet pour octet (`SemanticProjectionCommandLineTest`).
La mémoire de travail est comptée (`ProjectionPreparation.WorkingMemory`) : un lot de vecteurs, six tableaux de
la taille d'un vecteur, par point retenu sa clé, son rang et ses coordonnées, et la matrice de l'échantillon en
stratégie `IN_MEMORY` ; au-delà du budget `--max-memory-mb`, la préparation échoue sans publier. L'index n'est
jamais chargé entier. Le pire cas que la synchronisation construit (32 768 documents à 768 dimensions) tient dans le
budget par défaut (`ProjectionPreparationTest`). Non compté : la table
des empreintes des documents, lue une fois au début et une fois avant publication pour l'identité de l'index ;
le texte des vecteurs d'une page PostgreSQL avant son décodage. Un index local au format hérité `index-v1.bin`
échappe au budget : ses lots passent par le chargement complet ; une resynchronisation le réécrit au format
courant.

Un document de l'échantillon est retrouvé par sa clé stable, pas par son rang dans le parcours : l'ordre des
pages est celui du magasin (PostgreSQL trie `stable_key` selon la collation de la base). Les points publiés sont
toujours dans l'ordre Java des clés. Les sommes suivent l'ordre du magasin : deux préparations sur le même
stockage sont identiques ; l'égalité entre un stockage local et PostgreSQL n'est ni garantie ni testée.

**Identité et états.** La projection porte l'identité de son index (projet, snapshot, provider, modèle,
dimensions, empreinte SHA-256 des clés stables et des empreintes de documents), la méthode, sa version, ses
paramètres, la graine et la sélection. L'identité est relue avant publication : un index modifié pendant la
préparation la fait échouer. À la lecture, `SemanticProjectionService` rend `ABSENTE` (aucun fichier), `PRETE`
(identités égales), `PERIMEE` (identités différentes, calculé, jamais stocké) ou `ECHOUEE` (fichier illisible).
Une préparation en cours ou en échec n'est pas un état lu : une lecture n'écrit rien et ne sonde aucun verrou, de
sorte qu'elle fonctionne sur des données montées en lecture seule ; l'échec est rendu par le code de sortie de la
commande.

**Fichier** `projection-v1.bin` (`FileSemanticProjectionStore`) : magie `MSPJ`, version, identité, méthode,
sélection, effectifs, variance expliquée, puis par point sa clé stable, sa nature et deux `float32`, enfin le
SHA-256 de tout ce qui précède. Un fichier tronqué, altéré, d'une autre version ou d'un autre projet est refusé
à la lecture. Publication par fichier temporaire du même dossier puis remplacement atomique
(`DurableAtomicFile.replace`), sous un bail de fichier par projet (`prepare.lock`) ; le fichier temporaire est
supprimé dans tous les cas. E/S par les primitives privées uniquement (`check-private-io.py`).

**Lots de vecteurs.** `FileSemanticVectorStore.vectorPage` parcourt l'index (`index-v3.bin`, ou un ancien `index-v2.bin`) sans décoder les contenus et
reprend à l'octet où la page précédente s'est arrêtée, tant que le fichier n'a pas été remplacé ; un index au
format hérité `index-v1.bin` passe par le chargement complet. `PostgresSemanticReadQueries.vectorPage` lit en une
requête les métadonnées de l'index, son effectif et une page `stable_key`, `kind`, `embedding`.

**Carte.** `map.js` dessine sur un `<canvas>` 2D, sans dépendance : couleur par nature, filtre de nature appliqué
à l'affichage, résultats de recherche mis en évidence, colonne « Carte » de la table. Les points sont lus par
pages de 5 000. Une projection `PERIMEE` n'est dessinée que sur demande.

## Bornes de la surface

| Borne | Valeur | Où |
|---|---|---|
| Corps d'une requête | 512 Kio | `ExplorerServer.MAX_BODY_BYTES` |
| Appels d'API simultanés | 4, le suivant reçoit `503` | `ExplorerServer.MAX_CONCURRENT_API_CALLS` |
| Durée d'un appel | 30 s, puis abandon et `503` | `ExplorerServer.DEFAULT_REQUEST_TIMEOUT` |
| Fils de connexion | 8, file de 64 | `ExplorerServer` |
| Page de documents, voisins | 200 | `SemanticCorpusQueryService` |
| Lecture d'une requête, écriture d'une réponse | 10 s et 60 s | propriétés `sun.net.httpserver.maxReqTime` et `maxRspTime`, posées par `ExplorerServer` si elles sont absentes |
| Empreintes d'index gardées | 64 projets | `SemanticCorpusQueryService` |

Le serveur HTTP du JDK lit ces deux propriétés une fois par JVM : une valeur déjà posée par l'hôte est gardée.
Des connexions qui n'achèvent pas leur requête occupent les fils de connexion jusqu'à ce délai ; une requête
arrivée entre-temps peut être coupée avec elles (`ExplorerServerTest`, test des connexions bloquées). Un appel
abandonné après 30 s garde son jeton de concurrence tant que la lecture sous-jacente n'a pas rendu la main.
Aucun seuil de performance n'est fixé. Mesure rejouable de la préparation et de la lecture d'une projection :
`./mvnw -B -ntp -pl minos-bootstrap -am test "-Dtest=SemanticProjectionMeasurementTest" "-Dminos.projection.measure=true" "-Dsurefire.failIfNoSpecifiedTests=false"`
(sautée sans la propriété ; relevé écrit dans `target/projection-measurements.md` à la racine du dépôt ; `-Dminos.projection.measure.keep=<dossier>` garde les `MINOS_HOME` mesurés pour les servir).
Elle ne couvre que la projection, en stockage local et à 256 dimensions. Mesure rejouable du temps d'une page de
documents filtrée sur des fichiers à nombreux symboles (de 20 à 5 000 par fichier) :
`./mvnw -B -ntp -pl minos-application -am test "-Dtest=SemanticCorpusPageMeasurementTest" "-Dminos.explorer.page.measure=true" "-Dsurefire.failIfNoSpecifiedTests=false"`
(sautée sans la propriété ; relevé écrit dans `minos-application/target/explorer-page-measurements.md` : temps de
construction de la vue, médiane et p95 de la page filtrée la plus lente, parcours complet, lectures
`findFileSymbols`). Elle mesure le service seul, sur un index en mémoire, sans HTTP ni chargement de la vue. Le banc sémantique de `benchmarks/scalability/` (section « Banc sémantique » de `benchmarks/scalability/README.md`) mesure la préparation de la projection et chaque route de l'API servie en HTTP sur la boucle locale, en stockage local et sous PostgreSQL, sur des index synthétiques à 768 dimensions, ou sur l'index `READY` d'un projet d'un `MINOS_HOME` existant, sans y écrire (prouvé en stockage local, non éprouvé sous PostgreSQL). Son lanceur sert Windows et Linux ; aucune mesure n'a encore été relevée sous Linux. Son harnais (`SemanticExplorerBenchmark`) est gardé par `SemanticExplorerBenchmarkSmokeTest`.

## Écoute

`ListeningPolicy` ne connaît que deux portées. Sur un poste : `127.0.0.1`, et `::1` si la machine a cette
adresse ; si elle l'a et que le port y est déjà pris, la surface ne démarre pas.
Dans le runtime Docker : l'interface du conteneur, parce qu'un port publié n'atteint pas la boucle locale du
conteneur ; elle n'est accordée que si la variable interne `MINOS_EXPLORER_CONTAINER_LISTEN=enabled` est posée
(par le Compose), que `MINOS_RUNTIME_LOCATION=docker`, **et** que le processus tourne sous Linux avec un
marqueur de conteneur (`/.dockerenv` ou `/run/.containerenv`). Toute autre combinaison est un refus de
démarrage, jamais un repli silencieux. Il n'existe pas d'option de ligne de commande pour l'écoute.

## Page embarquée

`minos-explorer/src/main/resources/com/minos/explorer/web/` : `index.html`, `map.js` (la carte 2D), `app.js` (le reste de la page), `app.css`, sans chaîne de
build ni dépendance. Deux scripts classiques partagent la portée globale de la page : `map.js`, chargé en premier,
ne définit que des déclarations et ne s'exécute qu'après le démarrage de `app.js`, qui fournit `$`, `api`,
`report`, `project`, `view`, `selectedKey` et `showDetail`. `WebResources` sert cet ensemble fermé ; aucun chemin de requête n'atteint le chargeur de
classes. La page est servie avec `Content-Security-Policy: default-src 'none'; script-src 'self'; style-src
'self'; connect-src 'self'; …`. `WebResourcesContentTest` refuse `innerHTML` et ses équivalents, toute URL
externe, tout script ou style en ligne.

Le script de la page est exécuté par des tests `node:test` (`minos-explorer/src/test/js/`, hors des ressources
livrées), sans paquet npm ni `package.json`. `harness.mjs` charge les vrais `map.js` puis `app.js` (l'ordre des balises `<script>` de `index.html`) dans un même contexte `node:vm` muni
d'un faux DOM qui refuse toute écriture de balisage (`innerHTML`, `outerHTML`, `insertAdjacentHTML`,
`document.write`, `createContextualFragment`, `DOMParser`, `srcdoc`, un attribut `on*` ou `srcdoc` posé par
`setAttribute`, y compris sous un nom calculé) et d'un contexte qui
refuse la génération de code depuis une chaîne (`eval`, `new Function`). Les scripts n'exportent rien et ne sont pas
modifiés pour les tests : ses fonctions sont des propriétés du contexte, son état se lit par une expression évaluée
dans le même contexte.

| Fichier | Ce qu'il fixe |
|---|---|
| `smoke.test.mjs` | refus sans jeton ; jeton retiré de l'adresse et envoyé par l'en-tête `Authorization` seulement |
| `sinks.test.mjs` | liste, en-tête, détail, voisins, recherche, textes et survol de la carte, bandeau rendus en texte avec `<script>alert(1)</script>` |
| `map.test.mjs` | point désigné (jeux à graine fixe, jusqu'à 100 000 points, égalités, rayon de 8 px), filtre de nature, bornes et point fixe du zoom, suite des requêtes de points, tracé sur le faux canevas, compteurs de rafale (table `CURRENT`) |
| `map-grid.test.mjs` | point désigné par la grille identique au parcours complet (100 000 points, zooms de 0,5 à 200), points examinés par recherche, liste filtrée calculée une fois par filtre, grille refaite à la relecture de la carte, survol traité une fois par image, clic immédiat |
| `labels.test.mjs` | tables des constantes du contrat et des codes d'erreur confrontées aux libellés, fonctions pures, affichage d'une erreur d'API par son code |
| `clipboard.test.mjs` | échec de « Copier la référence » signalé dans le bandeau, sans rejet non traité |

Lancer : `python scripts/quality/check-explorer-front.py` (Node 20 ou plus dans le `PATH`), ou un fichier seul par
`node --test minos-explorer/src/test/js/map.test.mjs`. Les compteurs de `map.test.mjs` sont des caractérisations
du comportement actuel, pas des seuils : une optimisation de la carte change la table `CURRENT` dans le même commit.
Ces tests ne prouvent rien d'un vrai navigateur (rendu, durées, événements réels).

Carte : les points reçus sont rangés dans une grille régulière sur le carré de -1 à 1 (environ deux points par
cellule, au plus 1 024 cellules de côté), construite une fois par couple (points, filtre de nature). Le survol et le
clic ne lisent que les cellules qui couvrent le rayon de capture de 8 px et rendent le même point que le parcours de
tous les points (le plus proche, le plus petit indice à distance égale). Un mouvement du pointeur enregistre sa
position ; l'image suivante cherche le point et dessine au plus une fois, le clic cherche à sa propre position sans
attendre. Le dessin reste linéaire en nombre de points. `map-bench.mjs` (`node minos-explorer/src/test/js/map-bench.mjs`)
mesure les recherches sous Node sur des jeux synthétiques : les durées ne valent pas mesure dans un navigateur.

## Tests

| Sujet | Test |
|---|---|
| Lectures du port, défaut dérivé | `minos-domain/.../SemanticVectorStorePagedReadsFallbackTest` |
| Contrat commun aux deux magasins | `minos-engine/src/test/.../testsupport/SemanticDocumentReadsContract`, exécuté par `FileSemanticDocumentReadsContractTest` et `PostgresSemanticDocumentReadsContractTest` |
| Service applicatif | `minos-application/.../SemanticCorpusQueryServiceTest` |
| Lots de vecteurs, défaut dérivé et contrat commun | `SemanticVectorStorePagedReadsFallbackTest`, `SemanticDocumentReadsContract`, `FileSemanticVectorStoreStreamedReadsTest` |
| Modèle et cache de projection | `minos-domain/.../SemanticProjectionTest`, `minos-storage/.../FileSemanticProjectionStoreTest` |
| Préparation, statut, points | `minos-application/.../SemanticProjectionServiceTest` |
| Commande et reproductibilité du fichier | `minos-cli/.../SemanticProjectionCommandLineTest`, `ExplorerCitedCommandsTest` |
| Routes de projection, carte | `minos-explorer/.../ExplorerProjectionRoutesTest`, `WebResourcesContentTest` |
| Script de la page exécuté sous Node | `minos-explorer/src/test/js/*.test.mjs`, par `scripts/quality/check-explorer-front.py` |
| API Java | `minos-api/.../SemanticExplorationApiContractTest` |
| Écoute, refus, en-têtes, bornes (sockets réels) | `minos-explorer/.../ExplorerServerTest` |
| Routes sur un `MINOS_HOME` réel, absence d'écriture et de chemin absolu | `minos-explorer/.../ExplorerRoutesTest` |
| Démarrage, refus en mode équipe et hors conteneur | `minos-explorer/.../ExplorerSessionTest`, `ExplorerUnitsTest` |
| Commande et route | `minos-cli/.../ExplorerCommandLineTest`, `minos-app/.../ExplorerLaunchRouteProviderTest` |
| JAR distribué, service Compose | `minos-app/.../ShadedJarExplorerEntryPointIT`, `ExplorerComposeServiceContractTest` |

Les tests PostgreSQL exigent le serveur de test (`scripts/dev/start-test-postgres.sh` ou `.ps1`).
