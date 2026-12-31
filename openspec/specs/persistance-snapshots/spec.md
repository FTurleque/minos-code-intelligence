# persistance-snapshots Specification

## Purpose
Garantit qu'un snapshot de connaissance, une empreinte de projet et le schéma PostgreSQL restent dans un état
valide après un arrêt brutal ou une migration : le snapshot actif est toujours l'ancien ou le nouveau, entier ;
un pointeur actif illisible fait échouer l'ouverture de façon explicite au lieu de basculer en silence ; une
migration qui échoue n'est jamais appliquée à moitié ; les fichiers temporaires laissés par un arrêt sont
récupérés sans toucher une écriture en cours. Elle borne aussi la lecture d'un snapshot persisté : le cache des vues
de requête pèse chaque vue sans sous-évaluer le tas qu'elle retient, y admet un snapshot de la taille de ce dépôt, ne
publie ni ne met en cache un snapshot altéré, et le décodage partage une instance par chaîne distincte. Elle borne
enfin la taille et le nombre des snapshots : un plafond de persistance refuse sans rien écrire, le cache couvre tout
snapshot persistable, et la même rétention s'applique après une indexation et après un import publié, sur les deux
backends.

## Requirements

### Requirement: Un arrêt brutal pendant une publication laisse le snapshot actif précédent intact
Si le processus qui publie un snapshot local s'arrête brutalement entre l'écriture du fichier temporaire et son renommage, la réouverture du magasin SHALL exposer le snapshot actif précédent, intact et vérifiable, et SHALL NOT exposer le snapshot partiellement publié.

#### Scenario: Processus tué après l'écriture temporaire
- **WHEN** un processus publie un snapshot, s'arrête après l'écriture du fichier temporaire, et est tué
- **THEN** un nouveau processus qui ouvre le magasin lit le snapshot actif précédent, dont la somme de contrôle est valide

#### Scenario: Processus tué après le renommage du snapshot mais avant celui du pointeur
- **WHEN** le processus est tué après la publication du fichier de snapshot et avant la mise à jour du pointeur actif
- **THEN** la réouverture expose toujours le snapshot actif précédent

### Requirement: Un pointeur actif illisible fait échouer l'ouverture de façon explicite
Un fichier de pointeur actif vide, tronqué ou de version inconnue SHALL faire échouer l'ouverture avec un message qui nomme le fichier, et SHALL NOT basculer silencieusement vers un autre snapshot.

#### Scenario: Pointeur vide
- **WHEN** `active.pointer` existe et est vide
- **THEN** l'ouverture échoue avec un message qui nomme le pointeur

#### Scenario: Pointeur tronqué
- **WHEN** `active.pointer` est coupé au milieu de son contenu
- **THEN** l'ouverture échoue fermée, sans retour à un snapshot plus ancien

### Requirement: Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte
L'ouverture du stockage PostgreSQL sur une base peuplée à une version de schéma antérieure SHALL la migrer jusqu'à la version courante en une transaction, et les données existantes SHALL rester lisibles par l'API du magasin.

#### Scenario: Base v1 peuplée
- **WHEN** le stockage s'ouvre sur une base au schéma v1 contenant un projet et un snapshot
- **THEN** `schema_version` vaut la version courante et le projet et son snapshot se relisent à l'identique

#### Scenario: Échec pendant la migration
- **WHEN** une étape de migration échoue
- **THEN** la transaction est annulée, `schema_version` est inchangé et l'ouverture échoue avec un message qui nomme l'étape

### Requirement: Les pointeurs temporaires orphelins sont récupérés sans toucher une écriture en cours
Si la récupération est décidée, un fichier `.active-*.tmp` plus ancien que la borne de rétention des résidus SHALL être supprimé sous le verrou de mutation du projet, et un fichier plus récent ou en cours d'écriture SHALL NOT l'être.

#### Scenario: Orphelin ancien
- **WHEN** la rétention s'exécute et qu'un `.active-*.tmp` a plus de 24 heures
- **THEN** il est supprimé et la suppression est comptée dans le résultat de la rétention

#### Scenario: Écriture en cours
- **WHEN** un `.active-*.tmp` a moins de 24 heures
- **THEN** il est conservé

### Requirement: La validation réseau des connexions du pool PostgreSQL est bornée
Le pool SHALL NOT valider une connexion par un aller-retour réseau à sa restitution. À l'emprunt, il SHALL ne la valider que si elle est restée au repos au-delà du seuil d'inactivité ; une connexion invalide SHALL être fermée et remplacée.

#### Scenario: Emprunt puis restitution immédiats
- **GIVEN** un pool dont la connexion compte ses appels de validation
- **WHEN** une connexion est empruntée, utilisée et restituée deux fois de suite sans attente
- **THEN** le compteur de validations réseau vaut 0

#### Scenario: Emprunt après inactivité
- **GIVEN** une connexion au repos depuis plus longtemps que le seuil, selon l'horloge injectée
- **WHEN** elle est empruntée
- **THEN** elle est validée une fois avant d'être remise à l'appelant

#### Scenario: Connexion invalide après inactivité
- **GIVEN** une connexion au repos au-delà du seuil dont la validation échoue
- **WHEN** elle est empruntée
- **THEN** elle est fermée et l'appelant reçoit une connexion neuve

### Requirement: Une connexion rendue dans un état incertain n'est pas réutilisée
Une connexion restituée fermée, hors de son mode d'auto-commit attendu ou après une exception de l'appelant SHALL être fermée et retirée du pool. Une rupture de connexion constatée à la première instruction d'un appel SHALL produire le comportement défini par la décision du design, sans jamais rejouer une écriture.

#### Scenario: Restitution après une exception
- **GIVEN** un appel qui se termine par une exception SQL
- **WHEN** sa connexion est restituée
- **THEN** elle est fermée et l'emprunt suivant obtient une autre connexion

#### Scenario: Transaction laissée ouverte
- **GIVEN** une connexion restituée avec l'auto-commit désactivé
- **WHEN** le pool la reçoit
- **THEN** il la ferme et ne la remet pas au repos

#### Scenario: Connexion rompue sous le seuil
- **GIVEN** une connexion au repos depuis moins que le seuil, rompue côté serveur
- **WHEN** la première instruction d'un appel en lecture échoue par une erreur de connexion
- **THEN** la connexion est écartée et l'appel suit la décision retenue (nouvel essai unique ou erreur), avec une erreur publique sans URL ni chemin

#### Scenario: Aucune écriture rejouée
- **GIVEN** un appel qui a déjà exécuté une écriture puis subit une erreur de connexion
- **WHEN** l'erreur survient
- **THEN** l'appel échoue et aucune instruction n'est rejouée

### Requirement: Une recherche de symbole par identifiant utilise l'index de la vue
Un service de requête qui cherche un symbole par son identifiant SHALL utiliser l'index de la vue de requête active et SHALL NOT parcourir la liste des symboles du snapshot. Un identifiant inconnu SHALL produire la même réponse qu'auparavant.

#### Scenario: Rapport runtime d'un symbole
- **GIVEN** un store dont le chargement du snapshot brut échoue et dont la vue de requête est disponible
- **WHEN** le rapport runtime d'un symbole existant est demandé
- **THEN** le rapport est rendu

#### Scenario: Identifiant inconnu
- **GIVEN** une vue de requête active
- **WHEN** le rapport runtime d'un identifiant absent est demandé
- **THEN** la réponse est celle d'avant ce changement

### Requirement: Le poids d'une vue en cache compte ses index dérivés
Le poids d'une vue de requête et celui d'une entrée du cache de graphe de programme SHALL inclure les index dérivés qu'elles retiennent. Le poids estimé SHALL rester supérieur ou égal au tas retenu une fois ces index construits.

#### Scenario: Vue avec index d'arêtes construit
- **GIVEN** une vue de requête dont l'index des arêtes entrantes a été construit
- **WHEN** le test de poids compare l'estimation au tas retenu
- **THEN** l'estimation est supérieure ou égale à la mesure

### Requirement: Un snapshot de la taille de ce dépôt est admis au cache de vues
Les deux stores de snapshots SHALL estimer le poids d'une vue de requête d'après une amplification mesurée de la taille persistée. Un snapshot au format courant dont la vue tient sous le plafond effectif du cache SHALL être mis en cache : deux lectures consécutives de la vue active SHALL ne provoquer qu'un seul chargement complet.

#### Scenario: Snapshot de plus de 64 Mio persistés
- **GIVEN** un snapshot actif au format courant de plus de 64 Mio persistés, dont la vue pèse moins que le plafond effectif du cache
- **WHEN** la vue active est lue deux fois de suite
- **THEN** le compteur de chargements complets vaut 1

#### Scenario: Snapshot de plus de 300 Mio persistés
- **GIVEN** un snapshot actif au format courant de plus de 300 Mio persistés, dont le poids estimé est inférieur au plafond effectif du cache
- **WHEN** la vue active est lue deux fois de suite
- **THEN** le compteur de chargements complets vaut 1
- **AND** la seconde lecture est servie sans relire le fichier

#### Scenario: Vue plus lourde que le plafond
- **GIVEN** un snapshot dont la vue estimée dépasse le plafond effectif du cache sans dépasser le budget de mémoire des vues
- **WHEN** la vue active est lue deux fois de suite
- **THEN** elle est retenue seule par le store et le compteur de chargements complets vaut 1
- **AND** son poids est compté par le budget de mémoire des vues tant que le store la retient

### Requirement: Le poids estimé d'une vue ne sous-évalue pas le tas qu'elle retient
Pour chaque format de snapshot lisible, le poids estimé d'une vue SHALL être supérieur ou égal au tas qu'elle retient, mesuré par un test. Un format dont l'amplification n'a pas été mesurée SHALL conserver l'amplification prudente d'origine.

#### Scenario: Estimation comparée au tas retenu
- **GIVEN** une vue construite depuis un snapshot réel au format courant
- **WHEN** le test de poids mesure le tas retenu et le compare à l'estimation
- **THEN** l'estimation est supérieure ou égale à la mesure

#### Scenario: Corpus de plus de 300 Mio persistés
- **GIVEN** une vue construite depuis un snapshot réel de plus de 300 Mio persistés au format courant
- **WHEN** le test de poids mesure le tas retenu et le compare à l'estimation
- **THEN** l'estimation est supérieure ou égale à la mesure
- **AND** le rapport mesuré du tas à la taille persistée est consigné dans le rapport du banc

#### Scenario: Format non mesuré
- **GIVEN** un snapshot d'un format antérieur sans mesure d'amplification
- **WHEN** son poids est estimé
- **THEN** l'estimation utilise l'amplification prudente d'origine

### Requirement: Un snapshot altéré n'est ni publié ni mis en cache
Quel que soit le nombre de parcours du fichier, une vue SHALL NOT être rendue à l'appelant, mise en cache ni comptée comme chargée avant que l'empreinte du contenu lu ait été comparée à l'empreinte attendue. Un contenu altéré, tronqué ou prolongé SHALL produire l'erreur d'intégrité.

#### Scenario: Contenu altéré
- **GIVEN** un snapshot actif dont un octet a été modifié après publication
- **WHEN** la vue active est lue
- **THEN** la lecture échoue avec l'erreur d'intégrité, le cache est vide et le compteur de chargements complets n'a pas augmenté

#### Scenario: Contenu tronqué
- **GIVEN** un snapshot actif tronqué
- **WHEN** la vue active est lue
- **THEN** la lecture échoue avec l'erreur d'intégrité et non avec une erreur de décodage

#### Scenario: Seconde lecture après un échec
- **GIVEN** une lecture qui vient d'échouer sur un contenu altéré
- **WHEN** la vue active est lue de nouveau
- **THEN** elle échoue de la même façon

### Requirement: Un snapshot décodé partage une instance par chaîne distincte
Le décodage d'un snapshot SHALL rendre une seule instance par chaîne distincte lue dans une même passe, pour chaque format lisible. Le modèle décodé SHALL rester égal au modèle écrit. La table de partage SHALL NOT survivre à la passe de décodage.

#### Scenario: Chaînes répétées sur plusieurs entités
- **GIVEN** un snapshot écrit dont deux symboles, une occurrence et une relation portent le même identifiant de projet
- **WHEN** il est décodé au format courant puis au format précédent
- **THEN** ces champs désignent la même instance et le modèle décodé est égal au modèle écrit

#### Scenario: Deux décodages successifs
- **GIVEN** un même fichier décodé deux fois
- **WHEN** les deux modèles sont comparés
- **THEN** ils sont égaux et ne partagent pas leurs instances de chaînes

### Requirement: Une seconde publication identique ne change pas l'état persisté
Publier deux fois le même snapshot, ou la même empreinte, sous le même identifiant SHALL laisser le même nombre de lignes persistées et le même contenu rechargé qu'après la première publication. Le test d'idempotence de chaque store PostgreSQL SHALL relire l'état après le second appel et SHALL échouer si une ligne est dupliquée ou si le contenu rechargé diffère.

#### Scenario: Snapshot publié deux fois
- **GIVEN** un snapshot publié une fois dans le store PostgreSQL
- **WHEN** il est publié une seconde fois avec le même contenu
- **THEN** le nombre de lignes du projet est inchangé et le snapshot rechargé est égal au snapshot publié

#### Scenario: Empreinte publiée deux fois
- **GIVEN** une empreinte de projet publiée une fois
- **WHEN** elle est publiée une seconde fois
- **THEN** une seule empreinte active est relue et elle est égale à l'empreinte publiée

#### Scenario: Duplication détectée
- **GIVEN** une publication modifiée localement pour insérer sans contrôle d'existence
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am verify` est exécuté avec PostgreSQL disponible
- **THEN** le test d'idempotence échoue

### Requirement: Une migration rejouée laisse le schéma à la version courante
Exécuter deux fois la migration du schéma PostgreSQL SHALL laisser dans `schema_version` chaque version de 1 à la version courante exactement une fois. Une base dont la version est supérieure à la version courante SHALL être refusée sans modification.

#### Scenario: Migration rejouée
- **GIVEN** une base migrée à la version courante
- **WHEN** la migration est exécutée de nouveau
- **THEN** `schema_version` contient les mêmes versions, une fois chacune

#### Scenario: Schéma plus récent que le runtime
- **GIVEN** une base dont `schema_version` porte une version supérieure à la version courante
- **WHEN** la migration est exécutée
- **THEN** elle échoue en nommant la version trouvée et `schema_version` est inchangée

### Requirement: L'attente d'un verrou de mutation est prouvée par un signal observé
Un écrivain concurrent d'un même projet ou d'une même source distante SHALL attendre la libération du verrou de mutation ou du bail. Le test qui le prouve SHALL observer l'entrée du concurrent dans l'attente (verrou PostgreSQL non accordé dans `pg_locks`, file d'attente d'un verrou de la JVM, ou signal positif borné pour un verrou de fichier) avant d'affirmer l'absence d'effet, et SHALL NOT s'appuyer sur un délai fixe.

#### Scenario: Concurrent en attente d'un verrou consultatif
- **GIVEN** un détenteur du verrou de mutation d'un projet et un concurrent dont le verrou figure comme non accordé dans `pg_locks`
- **WHEN** l'état du projet est relu avant la libération
- **THEN** il est inchangé, puis le concurrent aboutit après la libération

#### Scenario: Verrou retiré
- **GIVEN** une copie locale où l'acquisition du verrou est neutralisée
- **WHEN** le test de verrou correspondant est exécuté
- **THEN** il échoue

#### Scenario: Signal d'attente jamais observé
- **GIVEN** un concurrent qui n'entre pas en attente avant l'échéance du test
- **WHEN** l'échéance est atteinte
- **THEN** le test échoue avec un message et ne passe pas par défaut

#### Scenario: Bail d'indexation distante
- **GIVEN** un détenteur du bail d'indexation d'une source et un concurrent observé en attente de ce bail
- **WHEN** `mvnw -pl minos-application -am test -Dtest=RemoteIndexLeaseTest` l'exécute
- **THEN** le concurrent n'obtient le bail qu'après sa libération

### Requirement: Une panne du stockage de l'état d'index a un type unique
Toute implémentation de production du port d'état d'index SHALL signaler une panne de stockage (E/S, SQL, contenu illisible, bail non obtenu ou non rendu) par le type d'échec unique déclaré par le port, cause conservée. Elle SHALL NOT la signaler par `UncheckedIOException` ni par `IllegalStateException`, réservée aux violations d'invariant.

#### Scenario: Fichier d'état illisible
- **GIVEN** un store fichier dont le fichier d'état d'un projet est corrompu
- **WHEN** l'état du projet est lu
- **THEN** l'échec est du type du port et sa cause est l'erreur d'origine

#### Scenario: Erreur SQL
- **GIVEN** un store PostgreSQL dont la connexion échoue
- **WHEN** un run est enregistré
- **THEN** l'échec est du type du port, pour le store simple comme pour le store à mutation de projet

#### Scenario: Violation d'invariant
- **GIVEN** un bail de cycle de vie acquis par un thread
- **WHEN** un autre thread le libère
- **THEN** l'échec est une `IllegalStateException` et non le type du port

#### Scenario: Interruption pendant une écriture
- **GIVEN** une écriture d'état interrompue par l'interruption du thread
- **WHEN** l'exécuteur de run traite l'échec
- **THEN** le run est marqué interrompu et proposé à la reprise, comme avant

### Requirement: Un défaut de programmation n'est pas requalifié en panne d'E/S
Les appelants du port d'état d'index SHALL n'attraper que le type d'échec du port. Une exception d'un autre type levée par un store SHALL remonter telle quelle et SHALL NOT être convertie en erreur de lecture ou d'écriture de l'état d'index.

#### Scenario: Store qui lève NullPointerException
- **GIVEN** un store dont la lecture de l'état du projet lève `NullPointerException`
- **WHEN** la réconciliation de l'état du projet est exécutée
- **THEN** l'exception remonte et aucune erreur « failed to read project index state » n'est produite

#### Scenario: Panne de stockage
- **GIVEN** un store dont la lecture lève le type d'échec du port
- **WHEN** la réconciliation est exécutée
- **THEN** elle échoue avec l'erreur d'E/S existante, qui nomme le projet

### Requirement: Les messages du port d'état d'index ne contiennent aucun chemin absolu
Le message d'un échec levé par une implémentation du port SHALL NOT contenir le chemin absolu d'un fichier d'état ni la racine de stockage. Il SHALL nommer la nature de l'état et son identifiant quand il est connu ; la cause technique SHALL rester chaînée.

#### Scenario: Lecture d'un fichier d'état en échec
- **GIVEN** un store fichier placé sous une racine temporaire, dont un fichier d'état est illisible
- **WHEN** l'état est lu et l'échec capturé
- **THEN** le message ne contient pas le chemin de la racine temporaire

#### Scenario: Propriété manquante
- **GIVEN** un fichier d'état auquel il manque une propriété obligatoire
- **WHEN** il est lu
- **THEN** le message nomme la propriété et ne contient aucun chemin absolu

### Requirement: Les requêtes du snapshot actif sont servies par un port de lecture neutre
Les cas d'usage de lecture (symboles, usages, relations, recherche de code, impact, rapport runtime d'un symbole) SHALL lire le snapshot actif par une vue neutre dont le lecteur est le port de lecture du cœur, sans recevoir la classe d'index mémoire ni ses écritures. Une implémentation de lecture qui n'est pas l'index mémoire SHALL suffire à les servir. Sans snapshot actif, ils SHALL échouer comme avant ce changement.

#### Scenario: Double de lecture non mémoire
- **GIVEN** un store de snapshots dont la vue neutre porte un lecteur de test qui n'est pas l'index mémoire
- **WHEN** `./mvnw -B -ntp -pl minos-application -am test` interroge symboles, usages, relations, impact et rapport runtime
- **THEN** les réponses sont celles obtenues avec l'index mémoire sur le même snapshot

#### Scenario: Aucun snapshot actif
- **GIVEN** un store de snapshots sans snapshot actif pour le projet
- **WHEN** `./mvnw -B -ntp -pl minos-application -am test` demande une recherche de symboles puis une analyse d'impact
- **THEN** chaque appel échoue avec la même exception et le même message qu'avant ce changement (`IllegalStateException`, « project has no active symbol snapshot » pour la recherche, « project has no active code knowledge snapshot » pour l'impact)

### Requirement: Les résultats des requêtes sont inchangés
Les réponses des requêtes de lecture, leur ordre, leurs limites et leurs budgets SHALL rester identiques à ceux d'avant ce changement, sous le store fichier et sous PostgreSQL. Les goldens existants SHALL NOT être régénérés pour ce changement.

#### Scenario: Goldens de caractérisation
- **GIVEN** les goldens de `minos-app/src/test/resources/characterization/` et les rapports d'impact de référence
- **WHEN** `./mvnw -B -ntp verify` est exécuté
- **THEN** les tests de caractérisation et d'impact passent sans fichier de référence modifié

#### Scenario: Store PostgreSQL, sous Linux seulement
- **GIVEN** un poste Linux avec un serveur PostgreSQL de test démarré par `scripts/dev/start-test-postgres.sh`
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test "-Dminos.postgresql.tests.required=true"` est exécuté avec les propriétés affichées par le script
- **THEN** les tests du cache de vues PostgreSQL passent avec les mêmes décomptes que le store fichier ; sans serveur fourni les tests sont sautés, ce qui n'est pas une preuve

### Requirement: L'ancien contrat de vue reste disponible sans seconde construction d'index
`SnapshotQueryView`, son accesseur de la classe mémoire, ses métriques et la lecture `loadActiveQueryView` SHALL rester disponibles, dépréciés, avec les mêmes résultats. Sous un store du dépôt, l'ancien et le nouveau contrat SHALL partager le même index : lire les deux pour un même snapshot actif SHALL construire une seule vue et au plus un index des arêtes entrantes.

#### Scenario: Les deux contrats sur un même snapshot
- **GIVEN** un store fichier à compteurs avec un snapshot actif
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test` lit la vue neutre puis l'ancienne vue et calcule l'impact par chacune
- **THEN** le compteur de constructions de vue vaut 1, celui de l'index des arêtes vaut au plus 1, et les deux rapports d'impact sont égaux

#### Scenario: Descripteurs binaires de la version publiée
- **GIVEN** les méthodes publiques de l'ancien contrat telles que publiées en 1.2.0 (lectures appelées par le port d'écriture, accesseur de la classe mémoire, métriques, ancienne lecture du port de snapshot)
- **WHEN** `./mvnw -B -ntp -pl minos-engine -am test` les résout par leur nom et leur descripteur exacts, sans recompiler d'appelant
- **THEN** chacune est trouvée ; une seule absente fait échouer le test

### Requirement: Une implémentation existante du port de snapshot reste valide
Une implémentation du port de snapshot qui ne redéfinit que `loadActiveQueryView` SHALL servir la nouvelle lecture par dérivation de l'ancienne. Une implémentation qui ne redéfinit que la nouvelle lecture SHALL obtenir l'ancienne vue par une fabrique dépréciée, sans boucle d'appels.

#### Scenario: Faux store écrit pour l'ancien contrat
- **GIVEN** un faux store de test du cœur qui ne redéfinit que `loadActiveQueryView`
- **WHEN** `./mvnw -B -ntp -pl minos-engine -am test` lit la vue neutre
- **THEN** elle porte le snapshot, le descripteur et l'index de l'ancienne vue

#### Scenario: Store qui ne sert que la vue neutre
- **GIVEN** un faux store dont la vue neutre porte un lecteur non mémoire
- **WHEN** `./mvnw -B -ntp -pl minos-engine -am test` obtient l'ancienne vue par la fabrique dépréciée
- **THEN** elle porte un index mémoire construit depuis le snapshot et l'appel se termine

### Requirement: La vue neutre garde la cohérence pendant une promotion concurrente
La vue neutre SHALL être publiée et mise en cache sous les mêmes règles que la vue actuelle : identité `(projectId, snapshotId)`, descripteur comparé avant un succès de cache, pointeur actif relu après construction. Une vue construite pour un snapshot qui n'est plus actif SHALL NOT être publiée.

#### Scenario: Promotion pendant la construction
- **GIVEN** un store fichier dont le snapshot actif est promu par une autre instance pendant la construction de la vue
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test` lit la vue neutre
- **THEN** la vue rendue est celle du nouveau snapshot actif et aucune vue de l'ancien n'est en cache

### Requirement: Le rang de correspondance d'un symbole est calculé une fois par candidat
La recherche de symboles par texte de la vue en mémoire SHALL calculer le rang de correspondance au plus une fois par candidat resté après les filtres de projet, de nature, de module et de nom qualifié, et SHALL réutiliser ce rang pour le filtre et pour le tri. Une recherche sans texte SHALL NOT calculer de rang. Un critère absent SHALL être refusé avant tout calcul.

#### Scenario: Recherche par texte sur tout un projet
- **GIVEN** une vue de N symboles d'un même projet, une fonction de rang qui compte ses appels, et un texte dont les correspondances exactes n'atteignent pas la limite
- **WHEN** le test de comptage de `minos-engine` est exécuté par `./mvnw -B -ntp -pl minos-engine -am test`
- **THEN** la fonction de rang a été appelée au plus N fois

#### Scenario: Recherche sans texte
- **GIVEN** la même vue et le même compteur, et un critère par nature seule
- **WHEN** la recherche est exécutée par le même test
- **THEN** la fonction de rang n'a pas été appelée

#### Scenario: Critère absent
- **GIVEN** une vue quelconque et le même compteur
- **WHEN** la recherche est appelée avec un critère nul
- **THEN** elle échoue par une `IllegalArgumentException` et la fonction de rang n'a pas été appelée

### Requirement: Le calcul unique du rang ne change ni le contenu ni l'ordre des résultats
Calculer le rang une seule fois SHALL NOT modifier le contenu ni l'ordre des résultats d'une recherche de symboles. Les sept rangs de correspondance, dont la correspondance sur la clé de symbole classée après toutes les autres, et le départage des ex æquo SHALL rester ceux d'avant la modification. Un symbole sans correspondance SHALL rester absent.

#### Scenario: Caractérisation de l'ordre
- **GIVEN** un jeu de symboles qui couvre chaque rang de correspondance et plusieurs ex æquo, et la liste de résultats capturée avant la modification
- **WHEN** la même recherche est exécutée après la modification par `./mvnw -B -ntp -pl minos-engine -am test`
- **THEN** la liste obtenue est identique à la liste capturée, élément par élément

#### Scenario: Correspondance sur la seule clé de symbole
- **GIVEN** un symbole dont seule la clé contient le texte cherché
- **WHEN** la recherche est exécutée
- **THEN** ce symbole est rendu, après tous les symboles qui correspondent par leur nom ou leur nom qualifié

#### Scenario: Symbole sans correspondance
- **GIVEN** un symbole dont ni le nom, ni le nom qualifié, ni la clé ne contiennent le texte cherché
- **WHEN** la recherche est exécutée
- **THEN** ce symbole n'est pas rendu

#### Scenario: Sorties des surfaces inchangées
- **GIVEN** les goldens de `minos-app/src/test/resources/characterization/` du HEAD
- **WHEN** `./mvnw -B -ntp -pl minos-app -am verify` est exécuté après la modification
- **THEN** `A2SurfaceCharacterizationTest` passe sans qu'aucun fichier de référence ait été modifié

### Requirement: L'état d'indexation conserve l'offre de reprise quel que soit le backend
Tout `IndexStateStore` SHALL relire `resumableRunId` tel qu'il a été enregistré, par la même instance et par une instance neuve, et SHALL relire une offre retirée comme absente. Le backend PostgreSQL SHALL stocker l'offre dans la colonne `resumable_run_id` de `project_index_state`, ajoutée par la migration de schéma v5. Une base v5 SHALL être refusée par un runtime de version de schéma inférieure.

#### Scenario: Aller-retour d'une offre
- **GIVEN** un état `FAILED` qui offre le run `R` à la reprise
- **WHEN** le contrat commun l'enregistre puis le relit avec `FileIndexStateStore` et avec `PostgresIndexStateStore`, chacun rouvert
- **THEN** les deux backends relisent `resumableRunId = R`

#### Scenario: Offre retirée
- **GIVEN** un état qui offrait `R`, remplacé par un état sans offre
- **WHEN** l'état est relu
- **THEN** `resumableRunId` est vide sur les deux backends

#### Scenario: Base v4 existante
- **GIVEN** une base au schéma v4 dont `project_index_state` contient un projet
- **WHEN** le stockage s'ouvre
- **THEN** `schema_version` contient chaque version de 1 à la version courante, le projet se relit sans offre, et une nouvelle offre est ensuite conservée

#### Scenario: Base plus récente que le runtime
- **GIVEN** une base dont `schema_version` contient une version supérieure à la version courante
- **WHEN** le stockage s'ouvre
- **THEN** l'ouverture échoue, avec un message qui dit que le schéma est plus récent que le runtime, sans rien modifier

### Requirement: La rétention protège le run offert à la reprise
La compaction des runs SHALL conserver le run désigné par `resumableRunId` de l'état du projet, comme celui désigné par `latestRunId`, quel que soit le plafond de runs non réussis et quel que soit le backend.

#### Scenario: Plafond à zéro
- **GIVEN** un run `INTERRUPTED` offert à la reprise et une politique `maxNonSucceededRuns = 0`
- **WHEN** la rétention compacte le projet sur le backend local puis sur PostgreSQL
- **THEN** le run existe encore sur les deux backends

#### Scenario: Run non offert
- **GIVEN** un second run `INTERRUPTED` qui n'est ni le dernier ni celui qui est offert
- **WHEN** la même compaction s'exécute
- **THEN** ce run est supprimé

### Requirement: Les deux backends lisent et écrivent les snapshots par le même codec
Les backends local et PostgreSQL SHALL encoder et décoder les snapshots de connaissance par le codec de `com.minos.storage.codec` seul. Chaque fixture V2 publiée SHALL se lire par chacun des deux backends, et la fixture V1 par le backend local, avec le contenu attendu. Une fixture SHALL se réencoder à l'identique, même empreinte SHA-256. Un format inconnu SHALL être refusé.

#### Scenario: Fixture V2 lue par chaque backend
- **GIVEN** `v2-well-formed.knowledge` et `v2-lone-surrogate.knowledge` de `src/test/resources/snapshot-formats/base-d9ae1005/`
- **WHEN** un test du magasin fichier et un test du magasin PostgreSQL les lisent, chacun de son côté
- **THEN** chacun obtient un snapshot égal à `LegacySnapshotContent`, substitut isolé compris

#### Scenario: Fixture V1 lue par le backend local
- **GIVEN** la fixture `v1-symbols`
- **WHEN** le magasin fichier l'ouvre
- **THEN** il obtient les symboles attendus par `LegacySnapshotContent`

#### Scenario: Réencodage identique
- **GIVEN** le snapshot lu depuis `v2-well-formed.knowledge`
- **WHEN** le codec V2 le réencode
- **THEN** les octets écrits ont la même empreinte SHA-256 que la fixture

#### Scenario: Version de format inconnue
- **GIVEN** une charge utile dont l'en-tête déclare la version 9
- **WHEN** le codec la lit
- **THEN** la lecture échoue par `unsupported knowledge snapshot format version: 9`, et aucun snapshot n'est renvoyé

### Requirement: Le pointeur actif garde son format à l'octet près
Le pointeur actif du backend local SHALL écrire et lire ses champs par les primitives publiques du codec (`SnapshotBinaryPrimitives`), sans dépendre d'un membre de paquet du codec. Chaque `active.pointer` des fixtures historiques SHALL se relire puis se réécrire à l'identique. Un pointeur suivi d'octets en trop SHALL être refusé.

#### Scenario: Pointeur historique réécrit
- **GIVEN** chaque fichier `active.pointer` des fixtures historiques
- **WHEN** le pointeur actif le lit, puis le réécrit dans un dossier temporaire
- **THEN** le fichier réécrit est identique, octet pour octet, au fichier d'origine

#### Scenario: Octets en trop
- **GIVEN** un `active.pointer` historique suivi d'un octet supplémentaire
- **WHEN** le pointeur actif le lit
- **THEN** la lecture échoue par `unexpected trailing data in active snapshot pointer`

### Requirement: La mise en place SCIP passe par des magasins de travail injectés
Le cycle de snapshot SCIP SHALL ouvrir ses magasins de normalisation et de mise en place par le port `StagingSnapshotStores` reçu à la construction, sous `MINOS_HOME/staged-snapshots/<exécution>` seulement. Le snapshot mis en place SHALL rester lisible par une promotion reprise dans un autre processus, et l'arbre écrit SHALL rester celui d'avant le port. Une promotion sans snapshot mis en place SHALL échouer sans toucher au magasin actif.

#### Scenario: Répertoires ouverts par le cycle
- **GIVEN** un cycle construit avec un `StagingSnapshotStores` qui enregistre les répertoires ouverts, et une exécution à deux fournisseurs
- **WHEN** `stage` puis `promote` s'exécutent
- **THEN** chaque répertoire ouvert est sous `staged-snapshots/<exécution>`, et aucun magasin n'est créé autrement

#### Scenario: Promotion reprise par un autre processus
- **GIVEN** un snapshot mis en place par un premier cycle, et un second cycle construit sur le même `MINOS_HOME`
- **WHEN** le second cycle promeut l'exécution
- **THEN** le magasin actif publie le snapshot mis en place, et `staged-snapshots/<exécution>` est supprimé

#### Scenario: Promotion sans snapshot mis en place
- **GIVEN** une exécution dont `staged-snapshots/<exécution>` n'existe pas
- **WHEN** `promote` s'exécute
- **THEN** il échoue par `staged project snapshot is missing for run`, et le magasin actif est inchangé

### Requirement: Une lecture de statut ou une réconciliation ne charge pas le snapshot actif
La réconciliation de l'état d'index avec le snapshot actif SHALL lire l'identité du snapshot actif par la lecture légère du port, et SHALL NOT charger ni décoder le snapshot, en lecture de statut comme en réparation. Les refus existants SHALL être conservés : un état qui référence un snapshot absent du store, ou une lecture du store en échec, échoue en `IOException`.

#### Scenario: Statut cohérent
- **GIVEN** un store à compteurs dont le snapshot actif est celui de l'état persistant
- **WHEN** le statut du projet est lu
- **THEN** le compteur de chargements complets vaut 0 et l'identifiant rendu est celui du snapshot actif

#### Scenario: Réparation d'un état en retard
- **GIVEN** un état persistant qui référence un snapshot antérieur au snapshot actif
- **WHEN** la réconciliation répare l'état
- **THEN** l'état réparé référence le snapshot actif et le compteur de chargements complets vaut 0

#### Scenario: État qui référence un snapshot absent
- **GIVEN** un état persistant qui référence un snapshot et un store sans snapshot actif
- **WHEN** le statut du projet est lu
- **THEN** la lecture échoue en `IOException` sans rien écrire

#### Scenario: Corps de snapshot endommagé
- **GIVEN** un store fichier dont le pointeur actif est lisible et dont le corps du snapshot est altéré
- **WHEN** le statut du projet est lu, puis le snapshot est chargé
- **THEN** le statut rend l'identifiant pointé et le chargement échoue fermé sur la somme de contrôle

### Requirement: L'ancien contrat de réconciliation reste disponible et cohérent
Le record `Reconciliation` et les méthodes qui le rendent SHALL rester disponibles, dépréciés, avec la même sémantique : le snapshot rendu SHALL avoir l'identifiant de l'état réconcilié. Ils SHALL charger le snapshot au plus une fois par appel sans promotion concurrente.

#### Scenario: Lecture par l'ancien contrat
- **GIVEN** un store à compteurs avec un snapshot actif
- **WHEN** le statut est lu par la méthode dépréciée
- **THEN** le snapshot rendu porte l'identifiant actif et le compteur de chargements complets vaut au plus 1

### Requirement: Les contrôles d'identité du snapshot actif ne le chargent pas
La liaison d'un projet hébergé à un snapshot et la reprise d'un run dont le snapshot a été promu SHALL comparer l'identifiant attendu à la lecture légère de l'identité active, sans charger le snapshot. Une liaison SHALL être refusée en `IOException` si aucun snapshot n'est actif ou si l'identifiant diffère.

#### Scenario: Liaison au snapshot actif
- **GIVEN** un store à compteurs dont le snapshot actif est `s1`
- **WHEN** un projet hébergé est lié à `s1`
- **THEN** la liaison est acceptée et le compteur de chargements complets vaut 0

#### Scenario: Liaison refusée
- **GIVEN** un store dont le snapshot actif est `s1`, puis un store sans snapshot actif
- **WHEN** un projet hébergé est lié à `s2`
- **THEN** la liaison échoue en `IOException` dans les deux cas

#### Scenario: Reprise d'un run promu
- **GIVEN** un run non réussi dont le snapshot préparé est le snapshot actif
- **WHEN** la reprise est évaluée
- **THEN** le run est reconnu comme promu sans chargement du snapshot, et un run dont le snapshot préparé n'est pas actif ne l'est pas

### Requirement: Un snapshot de plus de 256 Mio est persisté jusqu'au plafond de persistance
Les deux stores de snapshots SHALL publier un snapshot de connaissance dont l'encodage dépasse 256 Mio sans dépasser le plafond de persistance, et SHALL le relire avec la même garantie d'intégrité qu'un petit snapshot dès que le budget de mémoire des vues couvre sa réservation.

#### Scenario: Snapshot de plus de 256 Mio sous le plafond
- **GIVEN** un snapshot de connaissance dont l'encodage dépasse 256 Mio et ne dépasse pas le plafond de persistance
- **WHEN** il est publié par le store fichier, puis par le store PostgreSQL
- **THEN** le snapshot est publié et le pointeur actif le désigne
- **AND** sa relecture est authentifiée par l'empreinte et rend un modèle égal à l'original

#### Scenario: Relecture d'un snapshot de plus de 256 Mio
- **GIVEN** un snapshot de plus de 256 Mio publié sous le plafond de persistance, dans une JVM dont le budget de mémoire des vues couvre sa réservation
- **WHEN** la vue active est lue
- **THEN** la lecture réussit sans erreur de taille

### Requirement: Un snapshot au-delà du plafond de persistance est refusé sans rien écrire
Les deux stores de snapshots SHALL refuser, avant toute écriture, un snapshot dont l'encodage dépasse le plafond de persistance, avec un message qui ne contient que des tailles en octets, sans chemin.

#### Scenario: Snapshot au-delà du plafond
- **GIVEN** un snapshot de connaissance dont l'encodage dépasse le plafond de persistance
- **WHEN** sa publication est demandée
- **THEN** elle échoue par une erreur d'E/S dont le message commence par « knowledge snapshot is too large to persist: » et ne donne que la taille encodée et le plafond
- **AND** aucun fichier ni aucune ligne n'est écrit et le snapshot actif précédent reste actif

### Requirement: Le plafond du cache de vues couvre tout snapshot persistable
Le plafond configuré du cache de vues de requête SHALL être au moins égal au plafond de persistance multiplié par l'amplification estimée, de sorte qu'un snapshot persistable ne soit jamais refusé par le cache configuré pour son seul poids estimé. Le plafond effectif, dérivé du tas, SHALL NOT être soumis à cet invariant : sous un petit tas, une vue plus lourde que le budget est refusée à l'admission.

#### Scenario: Invariant respecté
- **GIVEN** le plafond de persistance, l'amplification estimée et le plafond du cache de chacun des deux stores
- **WHEN** le test d'invariant les compare
- **THEN** le plafond du cache est supérieur ou égal au produit du plafond de persistance par l'amplification

#### Scenario: Plafond de cache réduit sous l'invariant
- **GIVEN** un plafond de cache inférieur au produit du plafond de persistance par l'amplification
- **WHEN** le test d'invariant s'exécute
- **THEN** il échoue en nommant les trois valeurs

#### Scenario: Plafond effectif sous l'invariant dans un petit tas
- **GIVEN** une JVM dont le budget de mémoire des vues est inférieur au produit du plafond de persistance par l'amplification
- **WHEN** un store est ouvert
- **THEN** l'ouverture réussit et le plafond effectif rapporté est égal au budget

### Requirement: Un import manuel applique la même rétention que l'indexation
Après qu'un import SCIP explicite (`import-scip`, ou `index --scip`) a publié son snapshot, MINOS SHALL appliquer au projet la politique de rétention par défaut appliquée après une indexation, sans attendre la prochaine indexation. Le snapshot actif et celui que désigne l'état du projet SHALL rester. Un import refusé ou en échec SHALL NOT déclencher la rétention.

#### Scenario: Quatre imports distincts sur le store fichier
- **GIVEN** un projet inscrit sur le backend local, sans snapshot
- **WHEN** quatre imports successifs publient quatre snapshots d'identifiants distincts
- **THEN** chaque import réussit et le snapshot actif est le dernier importé
- **AND** il reste trois snapshots de connaissance au projet : l'actif et les deux historiques les plus récents ; le premier importé est supprimé

#### Scenario: Rétention après la publication
- **GIVEN** un import dont la publication du snapshot réussit
- **WHEN** l'import se termine
- **THEN** la rétention du projet a été appliquée une fois, après la publication du snapshot et l'enregistrement de l'état du projet

#### Scenario: Import refusé
- **GIVEN** un artefact SCIP qui n'est pas un fichier régulier
- **WHEN** l'import est demandé
- **THEN** l'import est refusé avec le message existant, qui ne cite que le nom de l'artefact
- **AND** aucune rétention n'est appliquée et aucun snapshot n'est supprimé

### Requirement: Un verrou de rétention occupé ne fait pas échouer un import publié
Si la rétention appliquée après un import publié échoue sur une erreur d'entrée-sortie (verrou occupé ou indisponible), l'import SHALL rester réussi, avec son statut de validation inchangé, et son diagnostic SHALL dire que la rétention n'a pas été appliquée, par la ligne que l'indexation rend dans ce cas. Ce diagnostic SHALL NOT contenir la cause de l'échec ni un chemin.

#### Scenario: Verrou occupé après un import
- **GIVEN** un import dont le snapshot est publié et l'état enregistré
- **AND** une rétention qui échoue avec un message citant un chemin absolu
- **WHEN** l'import se termine
- **THEN** l'import réussit, son statut de validation est `COMMITTED` et le snapshot importé est actif
- **AND** le diagnostic vaut « storage retention did not run (its lock was busy or unavailable); it runs after the next indexing » et ne contient pas le chemin

#### Scenario: Verrou occupé et validation en attente
- **GIVEN** un import dont le snapshot est publié mais dont l'état du projet n'a pas pu être enregistré
- **AND** une rétention qui échoue sur une erreur d'entrée-sortie
- **WHEN** l'import se termine
- **THEN** le statut de validation reste `COMMITTED_METADATA_PENDING`
- **AND** le diagnostic porte la ligne de la validation en attente puis celle de la rétention non appliquée

### Requirement: La rétention après un import s'applique au store PostgreSQL
Sur le backend PostgreSQL, la rétention appliquée après un import SHALL supprimer les snapshots de connaissance historiques au-delà de la politique par défaut, y compris ceux publiés sans run d'indexation, et SHALL conserver le snapshot actif et celui que désigne l'état du projet.

#### Scenario: Snapshots importés sans run
- **GIVEN** un projet PostgreSQL dont quatre snapshots ont été publiés par import, sans aucun run d'indexation
- **AND** un état du projet qui désigne le dernier snapshot, sans dernier run
- **WHEN** la rétention par défaut s'exécute sur le projet
- **THEN** il reste trois snapshots de connaissance : l'actif et les deux historiques les plus récents
- **AND** le snapshot actif et celui de l'état du projet sont conservés

### Requirement: Un chargement de vue non mise en cache réserve son poids avant décodage
Avant de lire ou de décoder un snapshot dont la vue n'est pas en cache, chaque store SHALL réserver le poids estimé de cette vue sur un budget de mémoire des vues commun à tout le processus. Si la réservation ne tient pas, le chargement SHALL attendre au plus la durée d'attente bornée, puis échouer par une erreur d'E/S explicite. Un dépassement du budget SHALL NOT se manifester par un `OutOfMemoryError`.

#### Scenario: Second chargement qui attend la fin du premier
- **GIVEN** un budget qui contient une vue du projet A mais pas les vues de A et de B ensemble, et la vue de A en cours de chargement
- **WHEN** la vue active du projet B est demandée et que le chargement de A se termine avant la fin de l'attente bornée
- **THEN** le chargement de B attend, puis réussit
- **AND** la somme des réservations et des vues en cache n'a jamais dépassé le budget

#### Scenario: Attente bornée expirée
- **GIVEN** la vue du projet A en cours de chargement et un budget qui ne contient pas aussi celle du projet B
- **WHEN** la vue de B est demandée et que l'attente bornée expire avant la fin du chargement de A
- **THEN** la lecture de B échoue par une erreur d'E/S dont le message commence par « insufficient memory to load this snapshot »
- **AND** aucun octet du snapshot de B n'a été décodé et le chargement de A se termine normalement

#### Scenario: Deux chargements simultanés dans une JVM au tas réduit
- **GIVEN** une JVM fille lancée avec un `-Xmx` réduit, où deux vues décodées en même temps dépassent le tas mais où une seule tient dans le budget
- **WHEN** les vues actives de deux projets sont demandées en même temps
- **THEN** l'une est chargée et l'autre attend puis réussit, ou échoue par l'erreur explicite de mémoire insuffisante
- **AND** la JVM fille se termine avec le code 0, sans `OutOfMemoryError`

### Requirement: Une vue plus lourde que le budget de mémoire des vues est refusée à l'admission
Un store SHALL refuser sans attendre, et avant toute lecture de la charge utile, le chargement d'une vue dont le poids estimé dépasse le budget de mémoire des vues. Le message SHALL commencer par « insufficient memory to load this snapshot », donner le poids estimé, le budget et le tas maximal en octets, et nommer le réglage à changer, sans chemin.

#### Scenario: Vue plus lourde que le budget
- **GIVEN** un snapshot actif dont le poids estimé de la vue dépasse le budget de mémoire des vues
- **WHEN** sa vue active est demandée, par le store fichier puis par le store PostgreSQL
- **THEN** la lecture échoue aussitôt par une erreur d'E/S dont le message nomme `MINOS_VIEW_HEAP_PERCENT` et le tas maximal
- **AND** aucune réservation n'est retenue, aucun fichier temporaire n'est créé et le message ne contient aucun chemin absolu

### Requirement: Le plafond effectif du cache de vues dérive du tas maximal
Le budget de mémoire des vues SHALL valoir la fraction réglée du tas maximal de la JVM. Le plafond effectif du cache de vues SHALL valoir le plus petit du plafond configuré et de ce budget. Les vues en cache et les chargements en cours SHALL tenir ensemble sous le budget ; une vue en cache SHALL pouvoir être évincée pour admettre un chargement.

#### Scenario: Petit tas
- **GIVEN** une JVM dont la fraction réglée du tas maximal est inférieure au plafond configuré du cache
- **WHEN** un store est ouvert
- **THEN** le plafond effectif rapporté par ses statistiques de cache est égal à cette fraction du tas maximal

#### Scenario: Grand tas
- **GIVEN** une JVM dont la fraction réglée du tas maximal dépasse le plafond configuré du cache
- **WHEN** un store est ouvert
- **THEN** le plafond effectif rapporté est le plafond configuré

#### Scenario: Éviction pour admettre un chargement
- **GIVEN** la vue du projet A en cache et un budget qui ne contient pas aussi la vue du projet B
- **WHEN** la vue de B est demandée et qu'aucun autre chargement n'est en cours
- **THEN** la vue de A est retirée du cache et la vue de B est chargée sans attendre l'expiration du délai

### Requirement: Le budget de mémoire des vues est réglable et une valeur invalide est refusée
La fraction du tas réservée aux vues SHALL se lire dans la propriété système `minos.storage.viewHeapPercent`, puis dans la variable `MINOS_VIEW_HEAP_PERCENT`, et valoir 50 par défaut. Une valeur qui n'est pas un entier de 10 à 80 SHALL être refusée au premier chargement de vue par une erreur qui nomme le réglage et la plage, sans repli silencieux sur la valeur par défaut.

#### Scenario: Valeur réglée
- **GIVEN** la propriété système `minos.storage.viewHeapPercent` fixée à 30
- **WHEN** le budget de mémoire des vues est résolu
- **THEN** il vaut 30 % du tas maximal, arrondi à l'octet inférieur

#### Scenario: Valeur invalide
- **GIVEN** la variable `MINOS_VIEW_HEAP_PERCENT` fixée à `95`, ou à `abc`
- **WHEN** une vue active est demandée
- **THEN** la lecture échoue par une erreur qui nomme `MINOS_VIEW_HEAP_PERCENT` et la plage de 10 à 80
- **AND** aucun snapshot n'est lu

### Requirement: PostgreSQL lit la taille d'un snapshot avant de rapatrier sa charge utile
Le store PostgreSQL SHALL lire la taille en octets et l'en-tête de format de la charge utile active avec ses métadonnées, avant de demander la charge utile. Une charge utile plus grande que le plafond de persistance SHALL être refusée sans être demandée au serveur, par une erreur sans chemin. Le transitoire du pilote pendant le rapatriement SHALL être compté dans la réservation de la vue.

#### Scenario: Ligne au-delà du plafond
- **GIVEN** une ligne active de `knowledge_snapshots` dont la charge utile dépasse le plafond de persistance du store, insérée directement en base
- **WHEN** la vue active du projet est demandée
- **THEN** la lecture échoue par une erreur d'E/S dont le message commence par « snapshot payload exceeds persisted byte limit »
- **AND** aucune requête ne sélectionne la colonne `payload` entière et aucun fichier temporaire n'est créé

#### Scenario: Réservation qui couvre le rapatriement
- **GIVEN** une charge utile dont le transitoire de rapatriement estimé dépasse le budget alors que le poids de la vue le respecte
- **WHEN** la vue active est demandée
- **THEN** la lecture est refusée à l'admission par l'erreur de mémoire insuffisante, avant toute demande de la charge utile

### Requirement: Un refus de mémoire est rendu par la CLI et le MCP avec son message
Une erreur de mémoire insuffisante d'un chargement de vue SHALL être rendue sur la CLI avec son message et le code de sortie d'erreur d'exécution existant, et par un outil MCP avec le même message au lieu de l'erreur générique. Le rendu SHALL rester additif : aucun code de sortie nouveau, aucun champ retiré, goldens inchangés.

#### Scenario: Outil MCP refusé faute de mémoire
- **GIVEN** un backend MCP dont la lecture de vue échoue par l'erreur de mémoire insuffisante
- **WHEN** un outil de requête est appelé
- **THEN** le résultat est une erreur d'outil dont le texte commence par « error: insufficient memory to load this snapshot »

#### Scenario: Commande CLI refusée faute de mémoire
- **GIVEN** une application dont la lecture de vue échoue par l'erreur de mémoire insuffisante
- **WHEN** une commande de requête de la CLI s'exécute
- **THEN** elle écrit le message sur la sortie d'erreur et se termine avec le code 1
- **AND** les goldens de caractérisation restent identiques à l'octet

### Requirement: Les tests PostgreSQL utilisent un serveur fourni de l'extérieur
Les tests d'intégration PostgreSQL SHALL se connecter au serveur désigné par les propriétés système `minos.postgresql.test.url`, `minos.postgresql.test.user` et `minos.postgresql.test.password`, et SHALL NOT démarrer eux-mêmes de conteneur ni dialoguer avec un démon Docker.

#### Scenario: Serveur démarré par le script local
- **GIVEN** un conteneur pgvector démarré par `scripts/dev/start-test-postgres.sh` (ou `.ps1`) et les propriétés qu'il affiche
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am verify "-Dminos.postgresql.tests.required=true"` est exécuté avec ces propriétés
- **THEN** les tests PostgreSQL s'exécutent contre ce serveur et passent
- **AND** `docker ps -a` ne liste aucun conteneur créé pendant le build

#### Scenario: Aucune bibliothèque de pilotage de Docker dans les tests
- **GIVEN** les sources de test du réacteur
- **WHEN** `grep -rlF "import org.testcontainers" --include=*.java .` est exécuté à la racine
- **THEN** la commande ne trouve aucun fichier

### Requirement: Un serveur absent ou injoignable fait échouer les tests en mode requis
Avec `-Dminos.postgresql.tests.required=true`, une URL de test absente, un serveur injoignable, une authentification refusée ou un droit de création de base manquant SHALL faire échouer chaque classe de test PostgreSQL avec un message qui nomme la propriété ou la cause, sans afficher le mot de passe.

#### Scenario: URL absente en mode requis
- **GIVEN** aucune propriété `minos.postgresql.test.url`
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test "-Dminos.postgresql.tests.required=true"` est exécuté
- **THEN** le build échoue et le rapport Surefire nomme `minos.postgresql.test.url`
- **AND** aucun test PostgreSQL n'est compté comme réussi ni comme sauté

#### Scenario: Serveur injoignable en mode requis
- **GIVEN** `minos.postgresql.test.url` désignant un port local sans serveur
- **WHEN** la même commande est exécutée
- **THEN** le build échoue avec un message qui dit que le serveur PostgreSQL de test est injoignable
- **AND** la sortie du build ne contient pas la valeur du mot de passe

### Requirement: Sans mode requis, l'absence de serveur saute les tests et les compte
Sans `-Dminos.postgresql.tests.required=true`, une URL de test absente ou un serveur injoignable SHALL marquer les tests PostgreSQL comme sautés, avec la raison, dans le décompte Surefire ; les autres tests du module SHALL s'exécuter normalement.

#### Scenario: Poste sans serveur
- **GIVEN** aucune propriété `minos.postgresql.test.url`
- **WHEN** `./mvnw -B -ntp -pl minos-storage -am test` est exécuté
- **THEN** le build réussit et le rapport Surefire compte les tests PostgreSQL comme `skipped` avec une raison qui nomme `minos.postgresql.test.url`

#### Scenario: Job Windows de la CI
- **GIVEN** le job `Verify (windows-2022)` de `pr-ci.yml`, qui ne démarre aucun PostgreSQL
- **WHEN** `python scripts/quality/check-jacoco.py --skip-scope m30-postgresql-pgvector` suit le `verify` Windows
- **THEN** le `verify` réussit, les tests PostgreSQL y sont comptés comme sautés et le gate JaCoCo passe

### Requirement: Chaque classe de test PostgreSQL travaille dans sa propre base
Chaque classe de test PostgreSQL SHALL disposer d'une base créée pour elle avant son premier test et supprimée après son dernier, au nom unique par exécution. Le résultat d'une classe SHALL NOT dépendre de l'ordre d'exécution des classes ni des données d'une autre classe.

#### Scenario: Ordre des classes inversé
- **GIVEN** un serveur de test démarré par le script local
- **WHEN** les tests PostgreSQL de `minos-storage` sont exécutés deux fois, avec `-Dsurefire.runOrder=alphabetical` puis `-Dsurefire.runOrder=reversealphabetical`
- **THEN** les deux exécutions donnent les mêmes décomptes de tests réussis

#### Scenario: Aucune base laissée derrière
- **GIVEN** la même exécution terminée
- **WHEN** `psql` liste les bases du serveur de test
- **THEN** aucune base créée par une classe de test ne subsiste

### Requirement: Le mot de passe du serveur de test de la CI est généré par le job
Le mot de passe du serveur PostgreSQL de test des jobs de CI SHALL être généré aléatoirement à chaque exécution du job et masqué dans ses journaux. Il SHALL NOT être écrit en clair dans un workflow, un script, un POM ni une source de test.

#### Scenario: Aucun mot de passe figé dans le dépôt
- **GIVEN** le dépôt au HEAD
- **WHEN** `grep -rn "test-secret" minos-storage/src .github/workflows scripts` est exécuté
- **THEN** la commande ne trouve rien

#### Scenario: Deux démarrages, deux mots de passe
- **GIVEN** le script `scripts/dev/start-test-postgres.sh` sous son auto-test
- **WHEN** l'auto-test démarre le conteneur deux fois avec un `docker` simulé
- **THEN** les deux mots de passe transmis diffèrent et aucun n'apparaît dans les arguments de la ligne de commande `docker`

### Requirement: Le script local démarre le conteneur de test épinglé
`scripts/dev/start-test-postgres.sh` et `scripts/dev/start-test-postgres.ps1` SHALL démarrer l'image pgvector lue dans sa source unique (défaut de `MINOS_POSTGRES_IMAGE`), liée à `127.0.0.1`, attendre son healthcheck dans un délai borné, puis afficher les propriétés à passer à `mvnw`. Un défaut d'image absent ou non épinglé SHALL faire échouer le script. Un conteneur de test déjà présent SHALL être supprimé avec son volume avant le démarrage.

#### Scenario: Démarrage nominal
- **GIVEN** un poste avec Docker
- **WHEN** `bash scripts/dev/start-test-postgres.sh` est exécuté
- **THEN** le script se termine avec le code 0 après un healthcheck sain et affiche `-Dminos.postgresql.test.url=jdbc:postgresql://127.0.0.1:<port>/…`
- **AND** `docker port` montre le port lié à `127.0.0.1` seulement

#### Scenario: Image non épinglée
- **GIVEN** un arbre temporaire dont `docker/compose-mcp.connected.yaml` donne à `MINOS_POSTGRES_IMAGE` un défaut sans `@sha256:`
- **WHEN** l'auto-test du script l'exécute sur cet arbre
- **THEN** le script échoue avec un code non nul et un message qui nomme `MINOS_POSTGRES_IMAGE`, sans démarrer de conteneur

#### Scenario: Conteneur d'un démarrage précédent
- **GIVEN** une doublure de `docker` qui enregistre ses arguments
- **WHEN** `python scripts/dev/test_start_test_postgres.py` lance chaque variante du script sans option
- **THEN** l'appel `rm -f -v minos-test-postgres` précède l'appel `run`, pour le shell et pour chaque PowerShell présent

### Requirement: L'arbre de dépendances ne contient ni Testcontainers ni docker-java
L'arbre de dépendances Maven du réacteur, portée test comprise, SHALL NOT contenir d'artefact `org.testcontainers` ni `com.github.docker-java`.

#### Scenario: Arbre de dépendances
- **GIVEN** le réacteur au HEAD
- **WHEN** `./mvnw -B -ntp dependency:tree` est exécuté et sa sortie filtrée sur `org.testcontainers` et `com.github.docker-java`
- **THEN** le filtre ne trouve aucune ligne

#### Scenario: Rapport Dependency-Check des tests
- **GIVEN** le profil `audit-dependency-check-tests` avec une base NVD à jour
- **WHEN** `./mvnw -B -ntp -Paudit-dependency-check-tests org.owasp:dependency-check-maven:aggregate` est exécuté
- **THEN** le rapport ne cite ni CVE-2026-71290, ni CVE-2026-64607, ni CVE-2026-54399, ni CVE-2026-54428

### Requirement: Une fermeture refusée depuis un autre fil laisse le bail tenu
Quand un fil qui n'est pas le propriétaire d'un bail de projet tente de le fermer, la fermeture SHALL être refusée et le bail SHALL rester tenu par son propriétaire. Les tests du bail en mémoire, du bail du magasin fichier, du bail de fichier d'indexation et du bail de snapshot SHALL le prouver en observant qu'un concurrent ne l'obtient pas après le refus, puis l'obtient après la fermeture par le propriétaire. Ils SHALL NOT tenir une affirmation constante pour preuve.

#### Scenario: Concurrent refusé après la fermeture étrangère
- **GIVEN** `./mvnw -B -ntp -pl minos-storage -am test "-Dtest=ProjectLeaseOwnershipTest,SnapshotProjectLeaseTest" "-Dsurefire.failIfNoSpecifiedTests=false"`, où un bail de fichier d'indexation est tenu par un fil et une fermeture tentée depuis un autre fil est refusée par une erreur d'état
- **WHEN** un troisième fil demande le même bail avec une échéance courte
- **THEN** sa demande échoue à l'échéance, puis réussit après la fermeture par le propriétaire

#### Scenario: Concurrent en attente sur un bail sans échéance
- **GIVEN** un bail en mémoire tenu par un fil et une fermeture étrangère refusée
- **WHEN** un autre fil demande le même bail
- **THEN** ce fil est observé en attente sur le verrou avant toute autre affirmation, et il obtient le bail après la fermeture par le propriétaire

#### Scenario: Plus d'affirmation constante
- **GIVEN** les sources de test du dépôt
- **WHEN** `grep -rn "assertTrue(true" --include=*.java minos-*/src/test` est exécuté
- **THEN** la recherche ne retourne aucune ligne

### Requirement: PostgreSQL rapatrie la charge utile de la version dont la taille a été réservée
Le store PostgreSQL SHALL demander la charge utile du snapshot actif en la désignant par le projet, l'identifiant de snapshot et l'empreinte lus avec les métadonnées qui ont servi à la réservation. Si cette version n'est plus la version active, il SHALL reprendre la résolution par une nouvelle lecture des métadonnées et une nouvelle réservation, dans la limite de tentatives existante. Il SHALL NOT demander la charge utile d'une autre version sous cette réservation.

#### Scenario: Publication concurrente d'un snapshot plus gros
- **GIVEN** un projet dont le snapshot actif A a été lu en métadonnées et sa réservation accordée, puis un snapshot B plus gros publié avant la demande de la charge utile
- **WHEN** le chargement de la vue active se poursuit
- **THEN** aucune requête ne rend la charge utile de B sous la réservation calculée pour A
- **AND** la résolution reprend, réserve d'après la taille de B et rend la vue de B

#### Scenario: Nouvelle version plus lourde que le budget
- **GIVEN** la même situation, où la réservation de B dépasse le budget de mémoire des vues
- **WHEN** la résolution reprend
- **THEN** la lecture échoue par l'erreur dont le message commence par « insufficient memory to load this snapshot »
- **AND** la charge utile de B n'a jamais été demandée et aucun fichier temporaire ne subsiste

#### Scenario: Version active stable
- **GIVEN** un projet dont le snapshot actif ne change pas pendant le chargement
- **WHEN** sa vue active est demandée
- **THEN** la charge utile est demandée une seule fois et la vue rendue est celle de ce snapshot

#### Scenario: Version active remplacée à chaque tentative
- **GIVEN** un projet dont le snapshot actif est remplacé avant chaque demande de charge utile
- **WHEN** la limite de tentatives est atteinte
- **THEN** la lecture échoue par l'erreur existante de dépassement de la limite de tentatives
- **AND** aucune réservation n'est retenue

### Requirement: Une vue admise plus lourde que le plafond du cache reste comptée par le budget
Une vue admise par le budget de mémoire des vues dont le poids estimé dépasse le plafond effectif du cache SHALL être retenue seule par son store et comptée comme poids résident tant qu'il la retient. Elle SHALL être servie aux lectures suivantes sans rechargement et libérée par l'éviction du budget, une publication du projet ou son remplacement. Un store SHALL NOT rendre une vue admise sans que son poids soit compté.

#### Scenario: Vue retenue et comptée
- **GIVEN** un snapshot dont la vue estimée dépasse le plafond effectif du cache sans dépasser le budget
- **WHEN** sa vue active est lue, par le store fichier puis par le store PostgreSQL
- **THEN** le poids résident rapporté par le budget est au moins égal au poids estimé de cette vue
- **AND** aucune réservation n'est retenue

#### Scenario: Les autres vues du cache lui cèdent la place
- **GIVEN** la vue du projet A en cache et une vue du projet B plus lourde que le plafond effectif, qui tient dans le budget
- **WHEN** la vue de B est lue
- **THEN** la vue de A n'est plus en cache et la somme des poids résidents et des réservations ne dépasse pas le budget

#### Scenario: Libération pour admettre un autre chargement
- **GIVEN** une vue retenue au-dessus du plafond effectif et un budget qui ne contient pas aussi la vue d'un autre projet
- **WHEN** la vue de cet autre projet est demandée
- **THEN** la vue retenue est libérée et le chargement est admis sans attendre l'expiration du délai

#### Scenario: Publication du projet
- **GIVEN** une vue retenue au-dessus du plafond effectif
- **WHEN** un nouveau snapshot du même projet est publié
- **THEN** la vue retenue est libérée et le poids résident du store revient à zéro

### Requirement: Le poids de la vue la plus lourde persistable se calcule index dérivés compris
Les limites de snapshot SHALL fournir le poids estimé d'une vue au format courant de la taille du plafond de persistance pour des nombres donnés de symboles, d'occurrences et de relations, index des arêtes entrantes compris. Ce poids SHALL être égal à celui que les deux stores estiment pour un snapshot de cette taille et de ces comptes, que l'amplification ou la somme des comptes domine.

#### Scenario: Même estimation que les stores
- **GIVEN** un plafond de persistance abaissé pour le test et un snapshot de cette taille portant des nombres connus de symboles, d'occurrences et de relations
- **WHEN** le test compare le poids fourni par les limites au poids que chaque store attribue à la vue
- **THEN** les valeurs sont égales

#### Scenario: Somme des comptes dominante
- **GIVEN** des comptes dont la somme pondérée dépasse le produit du plafond de persistance par l'amplification
- **WHEN** le poids est demandé pour ces comptes
- **THEN** il vaut cette somme des comptes augmentée du poids de l'index des arêtes entrantes pour ce nombre de relations

#### Scenario: Sans aucune entité
- **GIVEN** les limites de production
- **WHEN** le poids est demandé pour zéro symbole, zéro occurrence et zéro relation
- **THEN** il vaut le produit du plafond de persistance par l'amplification du format courant, augmenté de la part fixe de l'index des arêtes entrantes

### Requirement: Une zone de travail PostgreSQL insuffisante donne un refus explicite
Le store PostgreSQL SHALL vérifier, avant de demander une charge utile, que sa zone de travail peut la recevoir. Une zone insuffisante, constatée avant la demande ou pendant la copie, SHALL faire échouer la lecture par une erreur d'E/S dont le message commence par « insufficient scratch space to load this snapshot », donne la taille de la charge utile et l'espace disponible en octets, sans chemin. Elle SHALL NOT se manifester par l'erreur brute du système de fichiers.

#### Scenario: Espace insuffisant avant le rapatriement
- **GIVEN** un snapshot actif dont la charge utile dépasse l'espace disponible de la zone de travail
- **WHEN** sa vue active est demandée
- **THEN** la lecture échoue par l'erreur de zone de travail insuffisante, qui donne les deux tailles en octets
- **AND** la charge utile n'a pas été demandée au serveur, aucun fichier temporaire ne subsiste et aucune réservation n'est retenue

#### Scenario: Zone épuisée pendant la copie
- **GIVEN** une zone de travail suffisante au contrôle, qu'une autre écriture remplit pendant la copie de la charge utile
- **WHEN** l'écriture du fichier temporaire échoue faute d'espace
- **THEN** la lecture échoue par la même erreur de zone de travail insuffisante
- **AND** le fichier temporaire partiel est supprimé et la réservation de mémoire est libérée

#### Scenario: Message sans chemin
- **GIVEN** un refus de zone de travail insuffisante
- **WHEN** son message est contrôlé par le détecteur de messages sensibles du dépôt
- **THEN** il ne contient aucun chemin absolu ni nom de fichier temporaire

#### Scenario: Échec d'écriture qui n'est pas un manque d'espace
- **GIVEN** une zone de travail dont l'espace disponible couvre largement la charge utile
- **WHEN** l'écriture du fichier temporaire échoue pour une autre cause
- **THEN** la lecture échoue par l'erreur d'E/S d'origine, sans être requalifiée en manque d'espace

### Requirement: Un refus de zone de travail est rendu par la CLI et le MCP avec son message
Une erreur de zone de travail insuffisante SHALL être rendue sur la CLI avec son message et le code de sortie d'erreur d'exécution existant, et par un outil MCP avec le même message au lieu de l'erreur générique. Le rendu SHALL rester additif : aucun code de sortie nouveau, aucun champ retiré, goldens inchangés.

#### Scenario: Outil MCP refusé faute de zone de travail
- **GIVEN** un backend MCP dont la lecture de vue échoue par l'erreur de zone de travail insuffisante
- **WHEN** un outil de requête est appelé
- **THEN** le résultat est une erreur d'outil dont le texte commence par « error: insufficient scratch space to load this snapshot »

#### Scenario: Commande CLI refusée faute de zone de travail
- **GIVEN** une application dont la lecture de vue échoue par l'erreur de zone de travail insuffisante
- **WHEN** une commande de requête de la CLI s'exécute
- **THEN** elle écrit le message sur la sortie d'erreur et se termine avec le code 1
- **AND** les goldens de caractérisation restent identiques à l'octet

### Requirement: La mesure du tas retenu par une vue ne dépend d'aucun délai fixe
Le test qui compare le poids estimé d'une vue de requête au tas qu'elle retient SHALL obtenir chaque mesure de tas par des collectes répétées jusqu'à ce que deux lectures consécutives soient égales, dans une limite de tours. Il SHALL NOT attendre une durée fixe entre les collectes. Si la limite de tours est atteinte sans stabilité, la mesure MUST lever une erreur qui le dit, sans conclure sur le poids.

#### Scenario: Tas stabilisé
- **GIVEN** une vue chargée depuis un snapshot publié
- **WHEN** le tas est mesuré avant et après le chargement
- **THEN** chaque mesure est la valeur commune de deux lectures consécutives et le poids estimé est supérieur ou égal au tas retenu

#### Scenario: Tas jamais stable
- **GIVEN** l'aide de mesure appelée avec une source de lectures injectée dont les valeurs diffèrent à chaque tour
- **WHEN** la limite de tours est atteinte
- **THEN** elle lève une erreur d'assertion qui nomme l'instabilité

### Requirement: Un échec d'ouverture PostgreSQL nomme la classe de sa cause
Un échec d'ouverture du stockage PostgreSQL SHALL porter un code parmi `POSTGRES_UNREACHABLE` (état SQL de classe `08`), `POSTGRES_AUTHENTICATION_REFUSED` (classe `28`), `POSTGRES_DATABASE_NOT_FOUND` (`3D000`), `POSTGRES_PRIVILEGE_REFUSED` (`42501`) et `POSTGRES_OPEN_FAILED` pour tout autre état, ou le code d'un mot de passe indisponible. Son message public SHALL NOT contenir le message du serveur, l'URL, l'utilisateur ni le mot de passe.

#### Scenario: Serveur injoignable
- **GIVEN** une configuration PostgreSQL qui désigne le port 1 de la boucle locale, où rien n'écoute
- **WHEN** `PostgresStorageBackendProviderTest` ouvre le stockage
- **THEN** l'ouverture échoue avec le code `POSTGRES_UNREACHABLE`
- **AND** ni le message ni aucune cause chaînée ne contient le mot de passe de la configuration

#### Scenario: Classement de chaque état de la liste
- **GIVEN** des `SQLException` de test d'états `08001`, `08006`, `28000`, `28P01`, `3D000` et `42501`
- **WHEN** le classement leur est appliqué
- **THEN** elles rendent respectivement `POSTGRES_UNREACHABLE` (deux fois), `POSTGRES_AUTHENTICATION_REFUSED` (deux fois), `POSTGRES_DATABASE_NOT_FOUND` et `POSTGRES_PRIVILEGE_REFUSED`

#### Scenario: État hors liste
- **GIVEN** des `SQLException` d'état `0A000`, d'état `42P01` et sans état
- **WHEN** le classement leur est appliqué
- **THEN** chacune rend `POSTGRES_OPEN_FAILED`

#### Scenario: Cause chaînée
- **GIVEN** une `SQLException` sans état dont l'exception suivante a l'état `28P01`
- **WHEN** le classement lui est appliqué
- **THEN** il rend `POSTGRES_AUTHENTICATION_REFUSED`

#### Scenario: Message du serveur non recopié
- **GIVEN** une `SQLException` d'état `28P01` dont le message contient un nom d'utilisateur et une adresse d'hôte
- **WHEN** l'échec d'ouverture est construit
- **THEN** son message public ne contient ni ce nom ni cette adresse

#### Scenario: Mot de passe refusé par un serveur réel
- **GIVEN** le serveur PostgreSQL de test fourni de l'extérieur et un mot de passe faux
- **WHEN** le stockage est ouvert
- **THEN** l'ouverture échoue avec `POSTGRES_AUTHENTICATION_REFUSED`
- **AND** le test est compté comme sauté là où aucun serveur n'est fourni

### Requirement: Un mot de passe PostgreSQL indisponible a son propre code
L'ouverture du stockage PostgreSQL SHALL échouer avec `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` quand le fichier de mot de passe désigné ne donne aucun mot de passe (absent, vide, illisible, non régulier, trop gros, mal encodé, relatif et hors de `MINOS_HOME`, ou désigné par un chemin invalide), et avec `POSTGRES_CREDENTIAL_MISSING` quand ni valeur ni fichier n'est configuré. Elle SHALL échouer avant toute connexion et SHALL NOT basculer sur un autre stockage.

#### Scenario: Chaque défaut du fichier
- **GIVEN** des fichiers de mot de passe absent, vide, remplacé par un répertoire, de plus de 64 Kio, mal encodé en UTF-8, un chemin relatif qui sort de `MINOS_HOME`, et une valeur qui n'est pas un chemin
- **WHEN** la configuration du stockage est résolue avec chacun
- **THEN** chaque échec porte le code `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`
- **AND** ni son message public ni aucune cause chaînée ne contient le chemin absolu ou la valeur qui n'est pas un chemin

#### Scenario: Fichier sans droit de lecture
- **GIVEN** sous Linux, un fichier de mot de passe que le compte du test ne peut pas lire
- **WHEN** la configuration du stockage est résolue
- **THEN** l'échec porte le code `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`
- **AND** le test est compté comme sauté si le compte lit tout, comme `root`

#### Scenario: Aucun mot de passe configuré
- **GIVEN** une configuration PostgreSQL avec URL et utilisateur, sans mot de passe ni fichier
- **WHEN** le stockage est ouvert
- **THEN** l'ouverture échoue avec `POSTGRES_CREDENTIAL_MISSING`, sans tentative de connexion

#### Scenario: Fichier lisible
- **GIVEN** un fichier de mot de passe régulier et non vide, désigné par un chemin absolu puis relatif
- **WHEN** la configuration du stockage est résolue
- **THEN** le mot de passe est lu et aucun code n'est rendu

#### Scenario: URL ou utilisateur manquant
- **GIVEN** une configuration PostgreSQL sans URL, puis sans utilisateur
- **WHEN** le stockage est ouvert
- **THEN** l'échec garde le texte qui nomme `MINOS_POSTGRES_URL` ou `MINOS_POSTGRES_USER`, sans code de cause

### Requirement: Les snapshots conservés d'un projet se listent et se lisent par identifiant
Le port de snapshot SHALL lister les snapshots conservés d'un projet, l'actif d'abord puis les historiques du plus récent au plus ancien, avec leur identifiant et leur date de publication si elle est connue. Il SHALL lire l'un d'eux par son identifiant, avec la même vérification d'intégrité que l'actif. Un identifiant présent plusieurs fois SHALL n'apparaître qu'une fois. Les deux stockages SHALL rendre le même résultat, sauf la date et le rang d'un contenu identique republié, propres à chacun.

#### Scenario: Actif et deux historiques
- **GIVEN** un projet où les snapshots `s1`, `s2` puis `s3` ont été publiés, avec la rétention par défaut
- **WHEN** les snapshots conservés sont listés, par le store fichier puis par le store PostgreSQL
- **THEN** la liste est `s3` (actif), `s2`, `s1` et la lecture de `s1` rend les symboles publiés sous `s1`

#### Scenario: Snapshot historique altéré
- **GIVEN** un snapshot historique dont la charge utile a été modifiée après sa publication
- **WHEN** il est lu par son identifiant
- **THEN** la lecture échoue par une erreur d'E/S explicite, sans rendre de symbole ni de chemin absolu
- **AND** le snapshot actif reste lisible

#### Scenario: Même identifiant sous deux formats
- **GIVEN** un stockage fichier où le même contenu a été publié deux fois sous le même identifiant, en V2 puis en V3, et où cet identifiant est devenu historique
- **WHEN** les snapshots conservés sont listés puis lus
- **THEN** l'identifiant figure une seule fois et la lecture rend les symboles publiés

#### Scenario: Contenu identique publié de nouveau
- **GIVEN** un projet où `s1`, `s2`, `s1` à l'identique, puis `s3` ont été publiés
- **WHEN** les snapshots conservés sont listés
- **THEN** le stockage fichier rend `s3`, `s1`, `s2` et PostgreSQL rend `s3`, `s2`, `s1`

#### Scenario: Implémentation du port antérieure
- **GIVEN** une implémentation du port qui ne redéfinit aucune des deux nouvelles lectures
- **WHEN** les snapshots conservés sont listés
- **THEN** la liste ne contient que l'actif et la lecture de tout autre identifiant ne rend rien

### Requirement: La lecture d'un snapshot historique n'entre pas dans le cache de vues
La lecture d'un snapshot historique SHALL réserver son poids estimé, nombres d'entités compris, sur le budget de mémoire des vues avant de construire le snapshot, et le libérer à la fin de la lecture. Elle SHALL NOT mettre son résultat en cache ni y remplacer la vue active du projet. Un poids qui ne tient pas dans le budget SHALL être refusé par le message existant de mémoire insuffisante.

#### Scenario: Vue active toujours servie par le cache
- **GIVEN** une vue active en cache et un budget qui contient aussi le poids du snapshot historique
- **WHEN** le snapshot historique est lu, puis la vue active demandée
- **THEN** les statistiques du cache comptent un succès de plus et aucune nouvelle construction de vue

#### Scenario: Réservation libérée après un échec
- **GIVEN** un snapshot historique illisible
- **WHEN** sa lecture échoue
- **THEN** le poids réservé sur le budget revient à sa valeur d'avant la lecture

#### Scenario: Snapshot plus lourd que le budget
- **GIVEN** un snapshot historique dont le poids estimé dépasse le budget
- **WHEN** il est lu
- **THEN** la lecture échoue par une erreur dont le message commence par « insufficient memory to load this snapshot »
- **AND** aucun snapshot n'est construit et aucune entité n'est gardée en mémoire

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [persistance-snapshots](../../../docs/architecture/diagrams/capacites/persistance-snapshots.md)
