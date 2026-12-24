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

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [recherche-semantique](../../../docs/architecture/diagrams/capacites/recherche-semantique.md)
