# recherche-semantique Specification

## Purpose
Définit le coût et la cohérence de la recherche sémantique et hybride : ce qu'une requête hybride prête relit du stockage (au plus un chargement du snapshot actif, aucun vecteur, aucune taille d'index), la détection d'un index remplacé pendant la requête, et la lecture des sources par la construction des documents sémantiques (une ouverture par fichier, aucun contenu conservé après). Elle fixe aussi le coût de la synchronisation de l'index : rien n'est écrit quand rien n'a changé, l'écriture PostgreSQL est proportionnelle aux documents modifiés et le différentiel produit le même état qu'un remplacement complet.

## Requirements

### Requirement: Une requête hybride lit le snapshot actif au plus une fois
Une recherche hybride sur un index sémantique prêt SHALL charger la vue du snapshot actif au plus une fois. Toute autre lecture de l'identité du snapshot actif pendant la requête SHALL passer par une lecture qui ne charge ni ne décode le snapshot.

#### Scenario: Décompte des chargements
- **GIVEN** un store de snapshots à compteurs et un index sémantique prêt
- **WHEN** une recherche hybride est exécutée
- **THEN** le compteur de chargements du snapshot vaut au plus 1

#### Scenario: Lecture légère conforme au chargement
- **GIVEN** chacun des deux stores réels, avec puis sans snapshot actif
- **WHEN** l'identifiant actif est lu par la lecture légère puis par le chargement complet
- **THEN** les deux lectures rendent la même réponse

### Requirement: Une requête hybride ne charge aucun vecteur et ne calcule aucune taille d'index
Sur le chemin de requête, l'identité du corpus SHALL venir des métadonnées de l'index et les documents SHALL être lus sans leurs embeddings. L'index vectoriel complet SHALL NOT être chargé et la taille de l'index SHALL NOT être calculée. L'outil de statut SHALL continuer de rendre la taille.

#### Scenario: Aucun chargement de vecteurs
- **GIVEN** un store vectoriel à compteurs et un index prêt
- **WHEN** une recherche hybride est exécutée
- **THEN** le compteur de chargements complets de l'index vaut 0 et celui des calculs de taille vaut 0

#### Scenario: Corpus déjà en cache
- **GIVEN** une première recherche hybride terminée et un index inchangé
- **WHEN** une seconde recherche hybride est exécutée
- **THEN** aucun document n'est relu

#### Scenario: Le statut rend toujours la taille
- **GIVEN** un index prêt
- **WHEN** le statut de l'index sémantique est demandé
- **THEN** la taille de l'index figure dans la réponse

### Requirement: Un index modifié pendant une requête reste détecté
La recherche sémantique SHALL comparer l'identité de l'index avant et après la recherche vectorielle. Si elle a changé, la requête SHALL être rejouée ou signaler que l'index a changé pendant la requête ; elle SHALL NOT rendre des résultats rattachés à un autre index.

#### Scenario: Index remplacé pendant la recherche
- **GIVEN** un store qui change d'index entre la recherche vectorielle et le contrôle de fin
- **WHEN** une recherche sémantique est exécutée
- **THEN** la recherche est rejouée, puis signale `SEMANTIC_INDEX_CHANGED_DURING_QUERY` si le changement persiste

#### Scenario: Index stable
- **GIVEN** un index inchangé pendant la requête
- **WHEN** une recherche hybride est exécutée
- **THEN** les résultats sont identiques, à l'octet, à ceux d'avant ce changement sur les fixtures de qualification

### Requirement: La construction des documents sémantiques ouvre chaque fichier source une fois
Pendant une construction de documents sémantiques, chaque fichier source SHALL être ouvert et décodé au plus une fois, quel que soit le nombre de ses symboles. Les documents produits SHALL être identiques, à l'octet, à ceux produits par une lecture par symbole.

#### Scenario: Fichier à plusieurs symboles
- **GIVEN** un snapshot dont un fichier porte vingt symboles et un lecteur de sources qui compte les ouvertures
- **WHEN** les documents sémantiques sont construits
- **THEN** le compteur d'ouvertures de ce fichier vaut 1

#### Scenario: Ouvertures égales au nombre de fichiers
- **GIVEN** un snapshot de fixture couvrant plusieurs fichiers
- **WHEN** les documents sémantiques sont construits
- **THEN** le nombre total d'ouvertures égale le nombre de fichiers distincts portant au moins un symbole

#### Scenario: Documents identiques
- **GIVEN** les fixtures de qualification, dont des fichiers aux fins de ligne `\n` et `\r\n`
- **WHEN** les documents sont construits
- **THEN** leurs empreintes sont celles relevées avant ce changement

#### Scenario: Fichier illisible
- **GIVEN** un fichier du snapshot supprimé du disque avant la construction
- **WHEN** les documents sont construits
- **THEN** la construction se termine et les documents de ce fichier sont ceux que produisait la lecture par symbole dans le même cas

### Requirement: Aucun contenu de source n'est conservé après la construction
Le contenu d'un fichier lu pour construire des documents SHALL NOT être conservé au-delà du traitement de ce fichier. Un extrait demandé après la construction SHALL refléter le contenu présent sur le disque à ce moment.

#### Scenario: Fichier modifié après la construction
- **GIVEN** une construction terminée, puis un fichier source modifié sur le disque
- **WHEN** un extrait de ce fichier est demandé
- **THEN** l'extrait contient le nouveau contenu

### Requirement: Une synchronisation sans changement n'écrit rien
Quand l'index sémantique en place est prêt et que son snapshot, son provider, son modèle, ses dimensions et sa version de documents sont ceux de la cible, la synchronisation SHALL se terminer sans construire de document, sans demander d'embedding et sans écrire dans le store.

#### Scenario: Indexation sans changement
- **GIVEN** un index sémantique prêt pour le snapshot actif et un store à compteurs
- **WHEN** `minos index` se termine en `NO_CHANGES` et déclenche la synchronisation
- **THEN** les compteurs de documents construits, d'embeddings demandés et d'écritures valent 0

#### Scenario: Modèle changé
- **GIVEN** un index prêt pour le même snapshot mais un autre modèle d'embeddings
- **WHEN** la synchronisation est exécutée
- **THEN** elle suit le chemin complet et l'index final porte le nouveau modèle

#### Scenario: Version des documents changée
- **GIVEN** un index prêt pour le même snapshot et le même modèle, écrit avec une version de documents antérieure
- **WHEN** la synchronisation est exécutée
- **THEN** les documents sont reconstruits et l'index final porte la version courante
- **AND** un embedding n'est demandé que pour les documents dont le contenu a changé

#### Scenario: Index écrit avant l'enregistrement de la version
- **GIVEN** un index local ou PostgreSQL sans version de documents
- **WHEN** son état est lu
- **THEN** il est lu en version 1, et reste prêt tant que la version courante est 1

### Requirement: L'écriture PostgreSQL est proportionnelle aux documents modifiés
La synchronisation sous PostgreSQL SHALL n'écrire d'embedding que pour les documents nouveaux ou dont le contenu a changé, et SHALL décider de la réutilisation sans lire les vecteurs en place. Un document réutilisé SHALL recevoir son rattachement au nouveau snapshot et ses positions à jour.

#### Scenario: Un document modifié sur N
- **GIVEN** un index de N documents et une cible où un seul document a changé de contenu
- **WHEN** la synchronisation est exécutée
- **THEN** un seul embedding est demandé et un seul vecteur est écrit

#### Scenario: Document déplacé sans changement de contenu
- **GIVEN** un document dont seules les lignes de début et de fin ont changé
- **WHEN** la synchronisation est exécutée
- **THEN** aucun vecteur n'est écrit et la ligne porte les nouvelles positions et le nouveau snapshot

#### Scenario: Document sans vecteur non marqué comme réutilisé
- **GIVEN** un document transmis au store sans vecteur et sans marque de réutilisation
- **WHEN** la synchronisation est exécutée
- **THEN** elle échoue et l'index précédent est inchangé

### Requirement: Le différentiel est équivalent à un remplacement complet
Après une synchronisation différentielle, le contenu de l'index SHALL être identique, ligne à ligne, à celui qu'aurait produit un remplacement complet de la même cible. Un échec en cours d'écriture SHALL laisser l'index précédent intact.

#### Scenario: Équivalence sur les cas de mutation
- **GIVEN** les cas ajout, modification, suppression, déplacement, changement de modèle, cible vide et tout réutilisé
- **WHEN** chaque cas est synchronisé par différentiel puis, sur une base témoin, par remplacement complet
- **THEN** les deux tables sont égales ligne à ligne

#### Scenario: Échec en cours d'écriture
- **GIVEN** une écriture qui échoue après la suppression des documents retirés
- **WHEN** la transaction est annulée
- **THEN** la lecture de l'index rend l'état d'avant la synchronisation

### Requirement: Le service géré minos-ollama n'est joint que depuis le runtime Docker
Le fournisseur d'embeddings Ollama SHALL n'émettre une requête vers l'hôte `minos-ollama` que si l'emplacement d'exécution résolu est Docker. Hors Docker, il SHALL refuser avant toute résolution de nom ou connexion, par une erreur de configuration qui nomme le paramètre d'endpoint, et SHALL NOT se rabattre sur un autre endpoint. Une valeur d'emplacement inconnue SHALL être refusée.

#### Scenario: Runtime Docker
- **GIVEN** un fournisseur configuré sur `http://minos-ollama:11434/api/embed` avec l'emplacement Docker
- **WHEN** il est construit
- **THEN** l'endpoint est accepté

#### Scenario: Runtime natif
- **GIVEN** le même endpoint avec l'emplacement natif
- **WHEN** `embed` est appelé
- **THEN** l'appel échoue par une erreur de configuration et aucune connexion n'est tentée

#### Scenario: Emplacement inconnu
- **GIVEN** `MINOS_RUNTIME_LOCATION=podman`
- **WHEN** la configuration sémantique est résolue
- **THEN** elle échoue en nommant la valeur refusée

### Requirement: Un MINOS_HOME configuré pour Docker reste ouvrable par un lanceur natif
Quand la configuration désigne `minos-ollama` et que l'emplacement d'exécution n'est pas Docker, l'ouverture de l'application SHALL réussir et les opérations qui n'utilisent pas le fournisseur d'embeddings SHALL fonctionner. Le statut de l'index sémantique SHALL signaler que le fournisseur configuré est inutilisable depuis cet emplacement.

#### Scenario: Commande sans recherche sémantique
- **GIVEN** un `MINOS_HOME` dont `minos.properties` désigne `minos-ollama`, ouvert par un lanceur natif
- **WHEN** la liste des projets est demandée
- **THEN** la commande réussit

#### Scenario: Statut sémantique
- **GIVEN** le même `MINOS_HOME` ouvert en natif
- **WHEN** le statut de l'index sémantique est demandé
- **THEN** la réponse signale le fournisseur inutilisable hors Docker, sans tenter de connexion

### Requirement: Le corps d'une réponse d'erreur Ollama est borné et assaini
Pour un statut HTTP hors 2xx, le fournisseur SHALL lire une quantité bornée du corps, très inférieure à la limite des réponses valides. Le message de l'exception SHALL porter le statut et au plus 512 caractères du corps, sur une ligne, soumis au détecteur de message sensible ; un extrait jugé sensible SHALL être omis.

#### Scenario: Corps d'erreur volumineux
- **GIVEN** un serveur local de test qui répond 500 avec un corps de 1 Mio
- **WHEN** `embed` est appelé
- **THEN** l'exception nomme le statut 500 et son message compte moins de 600 caractères

#### Scenario: Corps d'erreur contenant un chemin absolu
- **GIVEN** un serveur local de test qui répond 500 avec un corps contenant `/home/u/models`
- **WHEN** `embed` est appelé
- **THEN** le message de l'exception nomme le statut et ne contient pas ce chemin

### Requirement: La preuve inter-processus du verrou de synchronisation échoue quand son détenteur ne démarre pas
Le test qui prouve qu'un verrou de fichier tenu par un autre processus bloque la synchronisation sémantique d'un projet SHALL échouer quand le processus détenteur ne peut pas être lancé ou ne signale pas qu'il tient le verrou. Le message d'échec SHALL contenir le code de sortie et la sortie d'erreur bornée de ce processus. Le test SHALL NOT être compté comme sauté dans ces cas.

#### Scenario: Détenteur prêt
- **GIVEN** un processus détenteur qui signale `READY` après avoir pris le verrou de fichier du projet
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test "-Dtest=FileSemanticSyncConsistencyTest" "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** le test inter-processus s'exécute, observe la synchronisation en attente puis aboutie après la libération, et le rapport Surefire ne compte aucun test sauté pour cette classe

#### Scenario: Détenteur qui ne démarre pas
- **GIVEN** un lancement du détenteur avec une classe principale introuvable
- **WHEN** le test de garde de ce lanceur s'exécute
- **THEN** la preuve échoue par une erreur d'assertion dont le message contient le code de sortie du processus et un extrait de sa sortie d'erreur
- **AND** aucune hypothèse de saut n'est levée

#### Scenario: Sortie d'erreur volumineuse
- **GIVEN** un détenteur qui écrit une sortie d'erreur plus longue que la borne retenue
- **WHEN** la preuve échoue
- **THEN** le message ne contient que la fin bornée de cette sortie et le test ne reste pas bloqué sur un tube plein

### Requirement: Les caches de la recherche sémantique sont plafonnés par une part du tas
Le cache du corpus hybride, le cache des vecteurs de requête et le cache de l'index vectoriel du stockage local SHALL appliquer comme plafond de poids le plus petit de leur plafond configuré et de leur part déclarée du tas maximal de la JVM. Une entrée plus lourde que ce plafond SHALL NOT être gardée, et la requête SHALL rendre le même résultat que si elle l'était.

#### Scenario: Petit tas
- **GIVEN** un tas maximal injecté dont la part déclarée d'un cache est inférieure à son plafond configuré
- **WHEN** le service ou le store est construit et ses statistiques de cache sont lues
- **THEN** le plafond de poids rapporté est égal à cette part du tas

#### Scenario: Grand tas
- **GIVEN** un tas maximal injecté dont la part déclarée dépasse le plafond configuré
- **WHEN** les statistiques de cache sont lues
- **THEN** le plafond de poids rapporté est le plafond configuré

#### Scenario: Corpus plus lourd que le plafond effectif
- **GIVEN** un projet dont le corpus hybride pèse plus que le plafond effectif du cache
- **WHEN** la même requête hybride est exécutée deux fois
- **THEN** les deux réponses sont identiques à celles obtenues sous un plafond qui garde le corpus
- **AND** le poids rapporté par le cache du corpus reste nul

#### Scenario: Part du tas invalide
- **GIVEN** une part déclarée nulle, négative ou supérieure à cent pour cent
- **WHEN** un plafond effectif est calculé
- **THEN** le calcul échoue par une erreur d'argument qui nomme la part

### Requirement: Le signal lexical hybride reconnaît les mots d'un identifiant composé
Le signal lexical d'une recherche hybride SHALL compter comme présent un terme de requête qui est un mot d'un identifiant composé du document. Les frontières lues sont `_`, le passage d'une minuscule ou d'un chiffre à une majuscule, et la fin d'une suite de majuscules suivie d'une minuscule. L'identifiant entier SHALL rester un terme, et la requête SHALL être segmentée comme le contenu. Le passage d'une lettre à un chiffre n'est pas lu.

#### Scenario: Identifiant en casse mixte
- **GIVEN** un corpus dont un seul document contient `GreetingService`
- **WHEN** la base lexicale est interrogée par « greeting service »
- **THEN** ce document est rendu avec un signal `LEXICAL` strictement positif

#### Scenario: Identifiant à soulignés
- **GIVEN** un corpus dont un seul document contient `greeting_service`
- **WHEN** la base lexicale est interrogée par « greeting service », puis par `GreetingService`
- **THEN** ce document est rendu les deux fois avec un signal `LEXICAL` strictement positif

#### Scenario: Suite de majuscules
- **GIVEN** un document qui contient `HTTPServerConfig`
- **WHEN** la base lexicale est interrogée par « http », par « server », puis par « config »
- **THEN** le document est rendu les trois fois

#### Scenario: Identifiant entier conservé
- **GIVEN** un document qui contient `GreetingService` et un autre qui ne contient que le mot `greeting`
- **WHEN** la base lexicale est interrogée par `GreetingService`
- **THEN** le premier a un signal lexical de 1.0 et précède le second

#### Scenario: Mot partiel refusé
- **GIVEN** un document qui contient `GreetingService`
- **WHEN** la base lexicale est interrogée par « greet », puis par « greeting »
- **THEN** la première requête ne compte aucun terme et garde le signal du calcul sans segmentation
- **AND** la seconde a un signal strictement supérieur

#### Scenario: Passage d'une lettre à un chiffre non lu
- **GIVEN** un document qui contient `sha256Hex`
- **WHEN** la base lexicale est interrogée par « 256 », puis par « sha256 », puis par « hex »
- **THEN** la première requête ne compte aucun terme et garde le signal du calcul sans segmentation
- **AND** les deux suivantes ont un signal strictement supérieur

### Requirement: La segmentation ne change pas le signal d'un texte sans identifiant composé
Pour un document et une requête qui ne contiennent aucun identifiant composé, le signal lexical SHALL être égal, au bit près, à celui que rend le calcul sans segmentation. Un mot d'un seul caractère issu de la segmentation SHALL NOT devenir un terme.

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

### Requirement: Le contexte hybride ne rend qu'un document par symbole
Quand plusieurs documents `SYMBOL` ou `CHUNK` classés portent le même `sourceId`, le contexte hybride SHALL n'en rendre qu'un, à la place et avec le score du mieux classé, et ne compter que lui dans ses budgets. Il SHALL rendre le `CHUNK` s'il figure parmi les résultats lus, sinon le `SYMBOL`. Les documents `FILE` SHALL NOT être écartés par cette règle. La recherche hybride et la recherche sémantique SHALL continuer de rendre chaque document classé.

#### Scenario: Déclaration rendue une fois
- **GIVEN** un corpus où le symbole `S` a un document `SYMBOL` et un document `CHUNK` qui répondent tous deux à la requête
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 10
- **THEN** `items` contient exactement un élément dont `sourceId` est celui de `S`, et c'est le `CHUNK`

#### Scenario: Lignes de source au rang des métadonnées
- **GIVEN** un classement dont les trois premiers résultats sont le `SYMBOL` de `S`, le `CHUNK` de `S` et le `CHUNK` de `T`
- **WHEN** le contexte hybride est construit
- **THEN** le premier élément porte le contenu, le genre et les lignes du `CHUNK` de `S`
- **AND** son `rankingScore` et ses `signals` sont ceux du `SYMBOL` de `S`

#### Scenario: Lignes de source classées au-delà du budget
- **GIVEN** le classement du scénario précédent
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 1
- **THEN** le seul élément est le `CHUNK` de `S`, et `truncated` vaut vrai

#### Scenario: Lignes de source non classées
- **GIVEN** un symbole `S` dont seul le document `SYMBOL` répond à la requête
- **WHEN** le contexte hybride est construit
- **THEN** l'élément de `S` est son `SYMBOL`

#### Scenario: Budget rendu au document suivant
- **GIVEN** un classement dont les trois premiers résultats sont le `CHUNK` de `S`, le `SYMBOL` de `S` et le `CHUNK` de `T`
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 2
- **THEN** `items` contient un élément pour `S` et un pour `T`
- **AND** `usedTokens` ne compte pas le document écarté

#### Scenario: Document de fichier conservé
- **GIVEN** un classement qui contient le document `FILE` d'un fichier et le `CHUNK` d'un symbole de ce fichier
- **WHEN** le contexte hybride est construit
- **THEN** les deux figurent dans `items`

#### Scenario: Recherche hybride inchangée
- **GIVEN** le corpus du premier scénario
- **WHEN** la recherche hybride est exécutée avec la même requête
- **THEN** ses résultats contiennent le document `SYMBOL` et le document `CHUNK` de `S`

#### Scenario: Ordre déterministe
- **GIVEN** le même corpus et la même requête
- **WHEN** le contexte hybride est construit deux fois
- **THEN** les deux réponses sont identiques, élément gardé compris

### Requirement: Une omission de doublon dans le contexte hybride est déclarée
Quand au moins un document classé est écarté parce que l'élément rendu pour le même symbole est un autre document, la réponse du contexte hybride SHALL porter la limitation `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`. Sans document écarté, elle SHALL NOT la porter, et `items` SHALL être celui du classement coupé par les seuls budgets.

#### Scenario: Doublon écarté
- **GIVEN** le corpus où `S` a deux documents classés
- **WHEN** le contexte hybride est construit
- **THEN** `limitations` contient `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`

#### Scenario: Métadonnées remplacées au dernier rang du budget
- **GIVEN** un classement dont les deux premiers résultats sont le `SYMBOL` puis le `CHUNK` de `S`
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 1
- **THEN** `limitations` contient cette valeur, le `SYMBOL` de `S` ayant été écarté

#### Scenario: Aucun doublon
- **GIVEN** un corpus où chaque symbole n'a qu'un document qui répond à la requête
- **WHEN** le contexte hybride est construit
- **THEN** `limitations` ne contient pas cette valeur
- **AND** `items` est égal, élément par élément, à celui que rend le calcul de référence sans déduplication, gardé dans le test

#### Scenario: Doublon au-delà du budget
- **GIVEN** un classement dont le `SYMBOL` de `S` arrive après que `maxDocuments` éléments ont été gardés, dont le `CHUNK` de `S`
- **WHEN** le contexte hybride est construit
- **THEN** `truncated` vaut vrai et la limitation de doublon n'est pas rendue, aucun document n'ayant été écarté pour ce motif

### Requirement: La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe
Le test qui compare le poids estimé d'un corpus hybride au tas qu'il retient SHALL obtenir chaque mesure de tas par des collectes répétées jusqu'à ce que deux lectures consécutives soient égales, dans une limite de tours. Il SHALL NOT attendre une durée fixe entre les collectes. Si la limite est atteinte sans stabilité, la mesure MUST lever une erreur qui le dit, sans conclure sur le poids.

#### Scenario: Corpus de chaque alphabet
- **GIVEN** les corpus ASCII, latin, CJK, mêlé et à identifiants composés du test
- **WHEN** le tas est mesuré avant et après la première recherche hybride de chacun
- **THEN** chaque mesure est la valeur commune de deux lectures consécutives et le poids estimé est supérieur ou égal au tas retenu

#### Scenario: Tas jamais stable
- **GIVEN** l'aide de mesure appelée avec une source de lectures injectée dont les valeurs diffèrent à chaque tour
- **WHEN** la limite de tours est atteinte
- **THEN** elle lève une erreur d'assertion qui nomme l'instabilité, après exactement ce nombre de lectures

#### Scenario: Stabilité au dernier tour permis
- **GIVEN** une source injectée dont seules les deux dernières lectures permises sont égales
- **WHEN** le tas est mesuré
- **THEN** la mesure rend cette valeur commune

### Requirement: La recherche dans les documents ne lit qu'une liste fermée de formats
La portée `documentation` SHALL ne lire que les fichiers `.md` et `.markdown`, et la portée `configuration` que les fichiers `.yaml`, `.yml`, `.json`, `.toml`, `.xml` et `.properties`, sans égard à la casse de l'extension. Aucun autre fichier SHALL être ouvert. La recherche SHALL NOT calculer de vecteur, ni appeler de modèle, ni écrire dans l'index du projet.

#### Scenario: Formats admis
- **GIVEN** un projet qui contient `guide.md`, `LISEZMOI.MD`, `app.yaml`, `notes.txt` et `Dockerfile`, tous porteurs du même mot
- **WHEN** ce mot est cherché dans chaque portée
- **THEN** `documentation` rend `guide.md` et `LISEZMOI.MD`, `configuration` rend `app.yaml`, et les deux autres ne sont jamais ouverts

#### Scenario: Modèle configuré
- **GIVEN** un fournisseur de vecteurs configuré, dont le test compte les appels
- **WHEN** une recherche dans les documents est exécutée
- **THEN** aucun appel n'est compté et l'index sémantique est inchangé

### Requirement: Un fichier ignoré n'est jamais lu par la recherche dans les documents
La recherche dans les documents SHALL écarter, sans l'ouvrir, tout fichier que les règles d'exclusion de MINOS ou les règles d'exclusion Git écartent, y compris les `.gitignore` imbriqués et `.git/info/exclude`, même quand Git suit ce fichier. Elle SHALL NOT suivre de lien symbolique ni de jonction. Quand une de ces règles ne peut pas être lue ou appliquée, la recherche SHALL être refusée.

#### Scenario: Règle imbriquée
- **GIVEN** un dépôt Git dont `docs/.gitignore` écarte `brouillon.md`
- **WHEN** un mot de `docs/brouillon.md` est cherché
- **THEN** aucun résultat ne porte ce fichier, et le lecteur du test n'a enregistré aucune ouverture

#### Scenario: Exclusion locale
- **GIVEN** un dépôt Git dont `.git/info/exclude` écarte `prive.md`
- **WHEN** un mot de `prive.md` est cherché
- **THEN** aucun résultat ne porte ce fichier

#### Scenario: Règles de MINOS
- **GIVEN** un fichier écarté par `.minosignore`, un autre sous `node_modules`, et un troisième sous un dossier qu'une règle sans barre finale désigne
- **WHEN** un mot de chacun est cherché
- **THEN** aucun des trois n'est rendu

#### Scenario: Dépôt refusé
- **GIVEN** un dépôt Git dont l'ouverture de confiance est refusée, ou dont la configuration est illisible
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle échoue par une erreur sans chemin absolu, et aucun fichier n'est ouvert

#### Scenario: Dépôt Git inutilisable
- **GIVEN** un projet dont la racine, ou un dossier parent, porte une entrée `.git` qui n'est pas un dépôt lisible
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle est refusée sans chemin absolu, aucun fichier n'est ouvert et le projet n'est pas déclaré hors de Git

#### Scenario: Fichier de règles qui n'est pas en UTF-8
- **GIVEN** un `.gitignore` ou un `.minosignore` enregistré en UTF-16
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle échoue par une erreur sans chemin absolu, et aucun document n'est ouvert

#### Scenario: Règles au coût démesuré
- **GIVEN** un projet dont les règles d'exclusion, celles de Git ou celles de MINOS, demandent plus de comparaisons que leur plafond
- **WHEN** une recherche dans les documents est demandée
- **THEN** elle est refusée, sans résultat partiel

#### Scenario: Projet hors de Git
- **GIVEN** un projet qui n'est dans aucun dépôt Git
- **WHEN** une recherche est demandée
- **THEN** les règles de MINOS s'appliquent, et la réponse porte la limitation `GIT_IGNORE_RULES_NOT_APPLICABLE`

#### Scenario: Lien vers un fichier extérieur
- **GIVEN** un lien symbolique `docs/lien.md`, ou une jonction sous Windows, vers un fichier hors de la racine
- **WHEN** un mot de ce fichier est cherché
- **THEN** aucun résultat ne le porte

### Requirement: La recherche dans les documents déclare une configuration Git non lue
Quand la configuration Git du dépôt ou du compte inclut un fichier sous condition, la réponse SHALL porter la limitation `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`.

#### Scenario: Inclusion conditionnelle
- **GIVEN** une configuration Git qui porte une section `includeIf`
- **WHEN** une recherche dans les documents est exécutée
- **THEN** elle répond, et `limitations` porte `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`

### Requirement: Un fichier au nom de secret est toujours refusé
La recherche dans les documents SHALL écarter, sans l'ouvrir, tout fichier dont un composant du chemin relatif porte un nom de secret d'une liste fermée, sans égard à la casse. Aucun réglage SHALL lever ce refus. La réponse SHALL porter le nombre de fichiers non ignorés ainsi écartés dans la portée, sans leurs noms, et une limitation qui dit qu'une valeur sensible dans un fichier au nom ordinaire n'est pas détectée.

#### Scenario: Noms refusés
- **GIVEN** un projet non ignoré qui contient `.env.yaml`, `config/secrets/base.yml`, `client-CREDENTIALS.json`, `api_key.properties` et `settings.xml`
- **WHEN** un mot de chacun est cherché dans la portée `configuration`
- **THEN** aucun n'est ouvert ni rendu, et la réponse porte `secretNamedFilesSkipped` à 5

#### Scenario: Nom ordinaire
- **GIVEN** `config/application.yml`, `docs/keyboard.md` et `docs/segmenter-les-identifiants.md`
- **WHEN** un mot de chacun est cherché dans sa portée
- **THEN** chacun est rendu

#### Scenario: Casse indépendante de la langue
- **GIVEN** une JVM dont la langue par défaut est le turc, et un fichier `CREDENTIALS.JSON`
- **WHEN** une recherche est exécutée
- **THEN** le fichier est écarté

### Requirement: Un résultat de recherche dans les documents est situé et déclaré
Chaque résultat SHALL porter le chemin relatif, les lignes de sa section, le titre Markdown le plus proche s'il existe, un extrait borné et un score de 0 à 1. Il SHALL NOT porter d'identifiant de symbole. La réponse SHALL porter la limitation `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE`. À score égal, l'ordre SHALL suivre le chemin puis la ligne.

#### Scenario: Section d'une page
- **GIVEN** une page Markdown de trois sections, dont la deuxième seule contient le mot cherché
- **WHEN** la recherche est exécutée
- **THEN** le premier résultat porte les lignes de la deuxième section et son titre

#### Scenario: Dièse dans un bloc de code
- **GIVEN** une page où un bloc de code contient une ligne `# commentaire`
- **WHEN** la page est découpée
- **THEN** cette ligne n'ouvre pas de section et n'est pas rendue comme titre

#### Scenario: Fichier modifié entre deux requêtes
- **GIVEN** une page déjà cherchée, puis modifiée sur le disque
- **WHEN** un mot ajouté est cherché, sans nouvelle indexation
- **THEN** la page est rendue avec son contenu nouveau

#### Scenario: Contenu qui ressemble à une consigne
- **GIVEN** une page qui contient une phrase adressée à un assistant
- **WHEN** elle est rendue
- **THEN** son texte figure seulement dans l'extrait et dans le titre de la section, et ni les limitations ni les autres champs ne le reprennent

### Requirement: La recherche dans les documents est bornée
La recherche dans les documents SHALL appliquer au parcours les budgets de fichiers et d'octets de l'indexation, et au corpus en mémoire les budgets de documents et de contenu de l'index sémantique. Un dépassement SHALL être une erreur, jamais un résultat partiel. Un fichier de plus de 16 Mio ou qui n'est pas en UTF-8 SHALL être écarté et compté. Un corpus gardé en mémoire SHALL compter dans la part du tas du corpus hybride.

#### Scenario: Budget dépassé
- **GIVEN** un budget injecté de deux documents et un projet qui en donne trois
- **WHEN** la recherche est exécutée
- **THEN** elle échoue par une erreur de budget, sans résultat

#### Scenario: Fichier illisible en UTF-8
- **GIVEN** une page valide et une page dont les octets ne sont pas en UTF-8
- **WHEN** un mot de la première est cherché
- **THEN** elle est rendue, et la réponse porte `unreadableFilesSkipped` à 1

#### Scenario: Plafond commun
- **GIVEN** un tas injecté dont la part ne contient qu'un seul des deux corpus
- **WHEN** une recherche hybride puis une recherche dans les documents sont exécutées
- **THEN** le poids gardé en mémoire ne dépasse pas cette part, et les deux réponses sont correctes

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [recherche-semantique](../../../docs/architecture/diagrams/capacites/recherche-semantique.md)
