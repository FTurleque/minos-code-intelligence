# Constats de l'audit du 15 novembre 2026

162 constats (150 actionnables dont 31 restent à traiter, 12 Info). Statuts vérifiés le 27/12 sur `7380c26c` : voir [`versions/2026-12-27/etat.md`](etat.md) ; vérifications précédentes : [`versions/2026-12-25/etat.md`](../../versions/2026-12-25/etat.md), [`versions/2026-12-23-soir/etat.md`](../../versions/2026-12-23-soir/etat.md), [`versions/2026-12-23/etat.md`](../../versions/2026-12-23/etat.md), [`versions/2026-12-19/etat.md`](../../versions/2026-12-19/etat.md), [`versions/2026-12-16/etat.md`](../../versions/2026-12-16/etat.md), [`versions/2026-12-15/etat.md`](../../versions/2026-12-15/etat.md), [`ETAT-2026-12-13.md`](../../ETAT-2026-12-13.md), [`ETAT-2026-12-06.md`](../../ETAT-2026-12-06.md), [`ETAT-2026-12-02.md`](../../ETAT-2026-12-02.md), [`ETAT-2026-11-29.md`](../../ETAT-2026-11-29.md), [`ETAT-2026-11-27.md`](../../ETAT-2026-11-27.md), [`ETAT-2026-11-25.md`](../../ETAT-2026-11-25.md), [`ETAT-2026-11-20.md`](../../ETAT-2026-11-20.md), [`ETAT-2026-11-19.md`](../../ETAT-2026-11-19.md), [`ETAT-2026-11-17.md`](../../ETAT-2026-11-17.md). Triés par sévérité puis par axe, les constats Documentation (axe ouvert le 27/12) en dernier ; l'ordre d'exécution est dans [`sprints.md`](sprints.md). `AUD-QUA-06` brut a été fusionné dans `AUD-TST-02` ; `AUD-DEP-08` a été ouvert le 17/11, `AUD-ARC-11` et `AUD-PERF-14` le 19/11, `AUD-ARC-12`, `AUD-TST-13`, `AUD-SEC-11` et `AUD-PERF-15` le 20/11, `AUD-ARC-13` à `AUD-ARC-16`, `AUD-QUA-08`, `AUD-SEC-12`, `AUD-TST-14` et `AUD-DEP-09` à `AUD-DEP-12` le 25/11, `AUD-QUA-09`, `AUD-QUA-10`, `AUD-ARC-17`, `AUD-ARC-18`, `AUD-TST-15` et `AUD-DEP-16` à `AUD-DEP-18` le 27/11, `AUD-ARC-19`, `AUD-QUA-13`, `AUD-QUA-14` et `AUD-SEC-16` le 29/11, `AUD-SEC-17`, `AUD-SEC-18`, `AUD-ARC-20`, `AUD-TST-16`, `AUD-QUA-15` à `AUD-QUA-17` le 02/12, `AUD-SEC-19`, `AUD-TST-17`, `AUD-QUA-18` à `AUD-QUA-21` et `AUD-DEP-19` le 06/12, `AUD-QUA-22`, `AUD-QUA-23`, `AUD-QUA-24`, `AUD-TST-19` le 13/12, `AUD-QUA-25`, `AUD-QUA-26`, `AUD-TST-20`, `AUD-TST-21`, `AUD-SEC-20` le 15/12, `AUD-SEC-21`, `AUD-QUA-27`, `AUD-TST-22`, `AUD-TST-23` le 16/12, `AUD-QUA-28` le 19/12, `AUD-SEC-22`, `AUD-DEP-20`, `AUD-DEP-21`, `AUD-QUA-29`, `AUD-QUA-30`, `AUD-TST-24` le 23/12, `AUD-DEP-22`, `AUD-QUA-31`, `AUD-QUA-32`, `AUD-TST-25` le 23/12 au soir, `AUD-SEC-23`, `AUD-QUA-33`, `AUD-QUA-34`, `AUD-QUA-35` le 25/12, `AUD-SEC-24` à `AUD-SEC-28`, `AUD-QUA-36`, `AUD-PERF-18`, `AUD-PERF-19`, `AUD-TST-26` à `AUD-TST-31`, `AUD-DEP-23`, `AUD-ARC-21` et `AUD-DOC-01` à `AUD-DOC-16` le 27/12 (AUD-DEP-13 à 15, AUD-QUA-11 et 12, AUD-SEC-13 à 15 désignent des constats de l'audit du 10/10 cités dans le texte).

| ID | Sévérité | Axe | Effort | Sprint | Statut | Titre |
|---|---|---|---|---|---|---|
| [AUD-SEC-17](#aud-sec-17) | Moyenne | Sécurité | S | 14 | Fermé avec réserve | Plugins Claude Code déclarés dans .claude/settings.json sans épinglage, sans gate et sans documentation de chaîne d'approvisionnement |
| [AUD-QUA-01](#aud-qua-01) | Moyenne | Qualité | M | 3 | Fermé avec réserve | Les trois surfaces (explorateur, API, MCP) traduisent toute IllegalArgumentException en erreur d'usage sans rien journaliser : un bogue interne s'affiche comme « requête invalide » |
| [AUD-QUA-02](#aud-qua-02) | Moyenne | Qualité | M | 3 | Fermé avec réserve | MCP, explorateur et worker WSL ne conservent aucune trace de pile d'un échec interne : seul le type de l'exception est écrit, et l'explorateur ne donne même pas la cause racine |
| [AUD-TST-01](#aud-tst-01) | Moyenne | Tests | S | 1 | Fermé avec réserve | Les zones nouvelles depuis le 10/10 (minos-explorer 1 291 l., voie WSL2 2 367 l., projection 2D ~1 017 l., QueryViewMemoryBudget 327 l.) ne sont dans aucun scope JaCoCo nominatif : seul le scope global les voit |
| [AUD-TST-02](#aud-tst-02) | Moyenne | Tests | M | 1 | Fermé | Le front de l'explorateur (app.js, 784 lignes, 45 fonctions) n'est jamais exécuté par un test : seules des recherches de sous-chaînes le vérifient, sans contrôle de syntaxe ni lint en CI |
| [AUD-ARC-01](#aud-arc-01) | Moyenne | Architecture | L | 7 | Fermé avec réserve | minos-application embarque et câble elle-même trois adaptateurs d'infrastructure (client HTTP Ollama, analyseur Java fondé sur javac, lecteur de fichiers sidecar), hors de la racine de composition |
| [AUD-ARC-02](#aud-arc-02) | Moyenne | Architecture | L | 7 | Fermé avec réserve | MinosApplication sert de localisateur de services : 36 méthodes publiques d'instance, dont 15 rendent un type du moteur et compositionRoot() rend la racine de composition ; les cas d'usage reçoivent l'objet entier et y puisent 14 collaborateurs |
| [AUD-PERF-01](#aud-perf-01) | Moyenne | Performance | S | 4 | Fermé avec réserve | Préparation de la projection 2D sous PostgreSQL et pages de l'explorateur : chaque page de 1 000 vecteurs recompte tous les documents du projet (COUNT(*) par page, coût quadratique par passe, calculé et non mesuré) |
| [AUD-PERF-03](#aud-perf-03) | Moyenne | Performance | M | 4 | Fermé avec réserve | Explorateur sur stockage local : liste, détail et voisins chargent et décodent l'index vectoriel entier à chaque requête (la page triée en entier), au-delà d'environ 256 Mio sans cache ni coalescence |
| [AUD-PERF-04](#aud-perf-04) | Moyenne | Performance | M | 5 | Fermé avec réserve | Caches applicatifs à taille fixe hors du budget de mémoire des vues : corpus hybride 256 Mio, index vectoriel 256 Mio, graphe de programme 256 Mio, projection jusqu'à 512 Mio de fichier, symboles retenus par l'explorateur |
| [AUD-PERF-19](#aud-perf-19) | Moyenne | Performance | M | 31 | Ouvert · **nouveau 27/12** | Fraîcheur et change-impact sans liste relisent tout l'arbre : 37 à 72 s sous Windows pour 4 098 fichiers, correctif prêt hors de main |
| [AUD-DEP-03](#aud-dep-03) | Moyenne | Dépendances | S | 2 | Fermé avec réserve | Depuis l'abandon de develop, la qualification Docker A→B de 90 min est un check exigé de chaque PR vers main, sans filtre de chemins, PR documentaires et Dependabot comprises : décision écrite dans le workflow, à réévaluer |
| [AUD-SEC-01](#aud-sec-01) | Faible | Sécurité | M | 2 | Fermé avec réserve | Le clone distant (JGit) est hors du périmètre de la décision sur les filtres Git : il applique les pilotes filter.* de la configuration de l'utilisateur au contenu d'un dépôt non fiable, et sa revalidation ouvre le dépôt sans passer par l'ouverture de confiance (règle 5) |
| [AUD-SEC-02](#aud-sec-02) | Faible | Sécurité | S | 3 | Fermé avec réserve | minos-explorer journalise chaque requête refusée sans limitation ; en Docker, le journal json-file du conteneur n'a pas de rotation |
| [AUD-SEC-03](#aud-sec-03) | Faible | Sécurité | S | 3 | Fermé avec réserve | Une requête API de minos-explorer abandonnée au délai garde son créneau tant que la lecture sous-jacente ne rend pas la main : quatre lectures qui ignorent l'interruption rendent l'API indisponible (503 BUSY) |
| [AUD-SEC-04](#aud-sec-04) | Faible | Sécurité | S | 3 | Fermé | ExplorerServer.segments annonce refuser les segments « . » et « .. » mais les accepte |
| [AUD-SEC-05](#aud-sec-05) | Faible | Sécurité | S | 2 | Fermé | L'invariant « le motif de secret l'emporte sur toute liste » n'est pas appliqué aux variables héritées : il tient seulement par le contenu des listes statiques |
| [AUD-SEC-11](#aud-sec-11) | Faible | Sécurité | S | 10 | Fermé avec réserve | RemoteCloneBudget tolère maintenant la disparition de la racine du clone pendant la marche et rend 0 octet au lieu d'échouer |
| [AUD-SEC-12](#aud-sec-12) | Faible | Sécurité | S | 11 | Fermé avec réserve | Le contenu « une seule classe » du test-jar n'est contrôlé ni par le garde ni par l'IT d'empaquetage |
| [AUD-SEC-16](#aud-sec-16) | Faible | Sécurité | S | 13 | Fermé avec réserve | Les garde-fous d'agent de .claude/hooks se contournent par des écritures simples d'un push vers main et ne sont pas protégés contre leur propre désactivation |
| [AUD-SEC-18](#aud-sec-18) | Faible | Sécurité | S | 14 | Fermé avec réserve | La confirmation sur `-c alias.*` / `core.hooksPath` se contourne par les formes équivalentes de la même ligne |
| [AUD-SEC-19](#aud-sec-19) | Faible | Sécurité | S | 15 | Fermé avec réserve | Le garde de configuration git laisse passer `New-Item -Path Env:` et l'écriture `git config commit.gpgsign false`, que la page annonce couvertes ou que la forme `-c` refuse |
| [AUD-SEC-20](#aud-sec-20) | Faible | Sécurité | S | 18 | Fermé avec réserve | Les skills OpenSpec quittent le périmètre épinglé : générés par la CLI globale de chaque poste, de version non fixée et absente de supply-chain.md |
| [AUD-SEC-21](#aud-sec-21) | Faible | Sécurité | S | 19 | Fermé | Le gel des versions datées d'un audit (guard_paths.py) laisse ajouter sans confirmation un fichier ou un sous-dossier dans un dossier daté existant, alors que la documentation ne libère que la création d'un nouveau dossier |
| [AUD-SEC-22](#aud-sec-22) | Faible | Sécurité | S | 20 | Fermé | `minos doctor` (texte) écrit le nom affiché du projet sans neutraliser les séquences de contrôle, comme `project` et `index-status` |
| [AUD-SEC-23](#aud-sec-23) | Faible | Sécurité | S | 23 | Fermé avec réserve | La règle des secrets d'`env:` de job ou de workflow juge le nom de la variable, pas le secret : `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une clé que ENV_ENTRY ne lit pas hérite du nom autorisé de la ligne précédente |
| [AUD-SEC-24](#aud-sec-24) | Faible | Sécurité | S | 34 | Ouvert · **nouveau 27/12** | Le texte des commits (sujet, auteur) échappe au budget de ressources de l'analyse Git : un dépôt non fiable peut épuiser le tas |
| [AUD-SEC-25](#aud-sec-25) | Faible | Sécurité | S | 31 | Ouvert · **nouveau 27/12** | originRemote ne rend pas null pour toute valeur qui n'est pas un remote réseau reconnu, contrairement à la spec analyse-git |
| [AUD-SEC-26](#aud-sec-26) | Faible | Sécurité | S | 34 | Ouvert · **nouveau 27/12** | LocalSourceReader borne les octets d'une source mais pas le nombre de lignes : un fichier de 16 Mio de lignes vides retient environ 450 Mio |
| [AUD-SEC-27](#aud-sec-27) | Faible | Sécurité | S | 33 | Ouvert · **nouveau 27/12** | Le registre qui prouve l'accord du propriétaire (`.git/fury/<campagne>.json`) n'est pas protégé par guard_paths.py contre les outils d'édition ; la documentation ne déclare que la voie du shell |
| [AUD-SEC-28](#aud-sec-28) | Faible | Sécurité | S | 33 | Ouvert · **nouveau 27/12** | Les six règles `ask` de `git tag` ne couvrent que les formes courtes : hors mode default, d'autres créations de tag passent sans confirmation |
| [AUD-QUA-03](#aud-qua-03) | Faible | Qualité | S | 8 | Fermé avec réserve | Le contrat v1 de l'explorateur mélange constantes françaises (PRETE, PERIMEE, IDENTIQUE, SOURCE_INTROUVABLE) et anglaises (READY, STALE, INDEX_NOT_READY), et ses messages mêlent les deux langues |
| [AUD-QUA-04](#aud-qua-04) | Faible | Qualité | S | 7 | Fermé | La CLI recopie champ à champ, dans des records miroirs identiques, des vues que minos-application expose déjà et qu'elle importe |
| [AUD-QUA-05](#aud-qua-05) | Faible | Qualité | S | 2 | Fermé | Garde des autorisations trop larges du bac à sable Windows : une variable d'environnement non analysable est ignorée, et le contrôle s'ouvre au lieu de refuser |
| [AUD-QUA-08](#aud-qua-08) | Faible | Qualité | S | 11 | Fermé | java-api.md promet un remplaçant de retentionService() que la façade n'offre pas à la demande |
| [AUD-QUA-09](#aud-qua-09) | Faible | Qualité | S | 12 | Fermé | java-api.md:372 promet comme remplaçant une méthode que la façade n'expose plus publiquement (projectIndexing(executorDecorator)) |
| [AUD-QUA-10](#aud-qua-10) | Faible | Qualité | S | 12 | Fermé | STATUS.md:19 et ROADMAP.md:23 écrivent « 154 cas » pour l'auto-test du garde de frontières ; le décompte réel est 332 |
| [AUD-QUA-13](#aud-qua-13) | Faible | Qualité | S | 13 | Fermé avec réserve | La documentation courante cite encore la fabrique retirée `ProjectIndexingUseCase.viaWsl` |
| [AUD-QUA-14](#aud-qua-14) | Faible | Qualité | S | 13 | Fermé | Le suivi du sprint 12 ne nomme pas le onzième changement archivé le 2026-11-28, `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` |
| [AUD-QUA-15](#aud-qua-15) | Faible | Qualité | S | 14 | Fermé | Le suivi du sprint 13 est périmé : il décrit des changements « spécifiés » ou « implémentés en local, sans PR » alors que leur code est dans main |
| [AUD-QUA-16](#aud-qua-16) | Faible | Qualité | S | 14 | Fermé avec réserve | STATUS.md et ROADMAP.md écrivent « Temurin 25 » pour le Dockerfile MCP local, qui part de Temurin 21 ; aucun gate ne lie ces phrases au Dockerfile |
| [AUD-QUA-17](#aud-qua-17) | Faible | Qualité | M | 14 | Fermé avec réserve | Aucune note de version pour 1.1.0, 1.2.0 et 1.3.0 ; le README renvoie encore à 1.0.1 comme seule note de version |
| [AUD-QUA-18](#aud-qua-18) | Faible | Qualité | S | 15 | Fermé avec réserve | Le suivi et l'index des audits décrivent un état antérieur au 2026-12-06 : `audits/README.md:9` (sprint 13 « à archiver », sprint 14 « spécifié ») et `SUIVI.md:337` (trois inexactitudes de java-api.md dites non corrigées, corrigées au HEAD) |
| [AUD-QUA-19](#aud-qua-19) | Faible | Qualité | S | 15 | Fermé avec réserve | arc42 05-vue-blocs cite postgresql 42.7.14 alors que le POM de minos-storage est monté à 42.7.15 |
| [AUD-QUA-20](#aud-qua-20) | Faible | Qualité | S | 15 | Fermé | Huit liens relatifs cassés dans les proposal.md archivés le 2026-12-06 (profondeur de répertoire non recalculée à l'archivage) |
| [AUD-QUA-21](#aud-qua-21) | Faible | Qualité | S | 15 | Fermé avec réserve | Règle 15 : formes de Temurin non vues (minuscules, tiret, « JDK », backticks, retour à la ligne, second nombre de la ligne) et liste fermée de six documents |
| [AUD-QUA-22](#aud-qua-22) | Faible | Qualité | S | 16 | Fermé | Le suivi et l'index des audits ne consignent pas les PR #883 et #884 : AUD-SEC-01 garde « reste : rapport JaCoCo agrégé (tâche 2.4) » et l'index date les derniers archivages du 2026-12-12 |
| [AUD-QUA-23](#aud-qua-23) | Faible | Qualité | S | 16 | Fermé avec réserve | La mémoire d'agent versionnée porte des états de chantier datés que sa propre règle interdit, et se contredit sur ARCH-0087 |
| [AUD-QUA-24](#aud-qua-24) | Faible | Qualité | S | 16 | Fermé | Règle 15 : « Temurin » en fin de ligne suivi d'un élément de liste numéroté à deux chiffres est lu comme un majeur, contrairement à la spécification |
| [AUD-QUA-25](#aud-qua-25) | Faible | Qualité | S | 18 | Fermé avec réserve | La montée de Gradle 9.9.4 a réécrit un relevé daté (« Docker 29.9.3 » devenu « 29.9.4 » dans STATUS.md) et oublié la mention « 9.9.3 aujourd'hui » de code-audit.md ; le gate ne lit Gradle que dans deux documents |
| [AUD-QUA-26](#aud-qua-26) | Faible | Qualité | S | 18 | Fermé avec réserve | Le dossier de capacité persistance-snapshots n'a pas reçu la ligne de traçabilité du bail d'indexation distante, alors que la tâche 2.3 du changement la déclare faite |
| [AUD-QUA-27](#aud-qua-27) | Faible | Qualité | S | 19 | Fermé | check-capability-dossiers ne vérifie une preuve `chemin#méthode` que par sous-chaîne : un nom tronqué ou homonyme passe, et la ligne ajoutée au dossier socle-d-execution cite un test porté par trois classes |
| [AUD-QUA-28](#aud-qua-28) | Faible | Qualité | S | 19 | Fermé avec réserve | Le gabarit d'ADR remplacé par la PR #905 contredit l'ADR accepté GEN-0073 et la commande /minos:adr : identifiant à trois chiffres, statut en français dans le corps, section « Mise en œuvre » retirée |
| [AUD-QUA-29](#aud-qua-29) | Faible | Qualité | S | 20 | Fermé avec réserve | La refonte du registre d'ADR laisse des références périmées : ADR archivés cités par la configuration Claude, ancre cassée, preuves fichier:ligne fausses et chemin vers l'ancien dossier adr/archive |
| [AUD-QUA-30](#aud-qua-30) | Faible | Qualité | S | 20 | Fermé | La commande /minos:adr donne ARCH-0020 comme modèle du gabarit Light, alors qu'il suit le gabarit standard ; aucun ADR du registre ne suit le gabarit Light |
| [AUD-QUA-31](#aud-qua-31) | Faible | Qualité | S | 21 | Fermé avec réserve | Les tableaux de sprint SPR-19 et SPR-20 versionnés figent un état local (« Intégré localement », « CI et fusion non vérifiées ») que SUIVI.md contredit, et leur générateur n'est pas dans le dépôt |
| [AUD-QUA-32](#aud-qua-32) | Faible | Qualité | S | 21 | Fermé avec réserve | Des preuves `fichier:ligne` des dossiers de capacité sont décalées par les PR de la période (POM, workflows, PR #926, PR #927) ; aucun gate ne les lit |
| [AUD-QUA-33](#aud-qua-33) | Faible | Qualité | S | 23 | Fermé avec réserve | Le refus de migrer un runtime PostgreSQL à racine unique n'est « avant toute modification » que si l'hôte lit les deux fichiers sous leur forme canonique ; la documentation et la spec l'affirment sans condition |
| [AUD-QUA-34](#aud-qua-34) | Faible | Qualité | S | 23 | Fermé | BE-0089 (ADR accepté le 24/12) affirme que check-semantic-retrieval-consistency.py n'est lancé que par les run-final M23/M24 et qu'aucun workflow ne l'exécute ; la CI le joue sur le dépôt à chaque PR |
| [AUD-QUA-35](#aud-qua-35) | Faible | Qualité | S | 23 | Fermé | L'index des dossiers de capacité donne un nombre de diagrammes périmé après les sprints 21 et 22 (controles-de-fusion 10 au lieu de 15, persistance-snapshots 11 au lieu de 12) ; aucun gate ne lit cette colonne |
| [AUD-QUA-36](#aud-qua-36) | Faible | Qualité | S | 34 | Ouvert · **nouveau 27/12** | Un secret PostgreSQL absent, vide ou illisible n'est rapporté que par « IOException », alors que le dépannage renvoie à ce message |
| [AUD-TST-03](#aud-tst-03) | Faible | Tests | S | 6 | Fermé avec réserve | Planchers JaCoCo de classe très bas sur la frontière de confiance des providers : ProviderProcessEnvironment branche 0,20, ScipJavaProcessPlanFactory 0,35 / 0,15, StrongProcessOwnershipIndexerExecutor 0,35 / 0,18, ManagedPolyglotScipRuntimeManager 0,28 / 0,20 |
| [AUD-TST-04](#aud-tst-04) | Faible | Tests | S | 1 | Fermé | Quatre tests passent encore à vide sur Linux par un retour anticipé `if (!windows) { return; }` écrit sur deux lignes, forme que le contrôle du suivi ne voit pas |
| [AUD-TST-05](#aud-tst-05) | Faible | Tests | S | 1 | Fermé | Le test inter-JVM du verrou de synchronisation sémantique se saute au lieu d'échouer quand le processus détenteur du verrou ne démarre pas (stderr jeté) |
| [AUD-TST-06](#aud-tst-06) | Faible | Tests | S | 6 | Fermé avec réserve | Des tests reposent encore sur un délai fixe ou une fenêtre d'horloge réelle : affirmation négative après Thread.sleep(200 ms), fenêtres de cadence de 2 s, mesure de tas après System.gc() |
| [AUD-TST-07](#aud-tst-07) | Faible | Tests | S | 1 | Fermé | Les tests « une fermeture depuis un autre fil n'empoisonne pas le bail » n'affirment pas que le bail est toujours tenu après cette fermeture ; six `assertTrue(true)` en tiennent lieu |
| [AUD-TST-08](#aud-tst-08) | Faible | Tests | M | 6 | Fermé avec réserve | Plugin IntelliJ : 8 classes (~1 020 lignes : panneau, actions avancées, réglages, service, contrôleur, navigation) sans aucune référence dans les tests ; plancher de couverture resté à 0,33 depuis le 15/10 |
| [AUD-TST-09](#aud-tst-09) | Faible | Tests | M | 1 | Fermé avec réserve | Neuf gates de cohérence et check-current-docs.py n'ont pas d'auto-test, alors que chaque autre gate en a un rejoué en CI |
| [AUD-TST-10](#aud-tst-10) | Faible | Tests | S | 6 | Fermé avec réserve | Mutation : le document de couverture PIT décrit des modules disparus (minos-storage-local, minos-storage-postgresql) et ne contient aucune mesure de minos-explorer ni du minos-storage fusionné |
| [AUD-TST-13](#aud-tst-13) | Faible | Tests | S | 10 | Fermé | Le garde de frontières n'est pas vérifié sur le câblage de main() pour A2, A8, A9, A16 et A19, alors que la docstring de l'auto-test annonce « every rule » |
| [AUD-TST-14](#aud-tst-14) | Faible | Tests | S | 11 | Fermé avec réserve | Liste de modules de rule_functions tenue à la main : un nouveau module de règles échappe au contrôle de câblage de main() |
| [AUD-TST-15](#aud-tst-15) | Faible | Tests | S | 12 | Fermé avec réserve | Preuve d'injection inégale des opérations locales : un test sans assertion et un chemin heureux non exercé |
| [AUD-TST-16](#aud-tst-16) | Faible | Tests | S | 14 | Fermé avec réserve | Auto-tests de la lecture d'en-tête/throws : six mutants du garde survivent |
| [AUD-TST-17](#aud-tst-17) | Faible | Tests | S | 15 | Fermé avec réserve | Des mutants des gardes survivent à leurs auto-tests : deux dans la lecture de `git config`, sept dans la lecture des supertypes de la façade (côté sur-refus) |
| [AUD-TST-19](#aud-tst-19) | Faible | Tests | S | 16 | Fermé avec réserve | Le plancher de couverture de TrustedRepositoryOpening (AUD-SEC-01) peut être retiré ou abaissé sans qu'aucun gate ni auto-test ne rougisse |
| [AUD-TST-20](#aud-tst-20) | Faible | Tests | M | 18 | Fermé avec réserve | La règle « un test sans lien symbolique est sauté sous Windows, en échec ailleurs » est spécifiée et documentée comme générale, mais au moins 27 fichiers de test sautent encore sous Linux par assumeTrue, et le gate laisse passer 6 formes de retour silencieux |
| [AUD-TST-21](#aud-tst-21) | Faible | Tests | S | 18 | Fermé | Des mutants du code ajouté par les sprints 16 et 17 survivent à leurs auto-tests : lecture de rebase --exec, gate de mémoire d'agent, application du plancher de lignes par check-jacoco |
| [AUD-TST-22](#aud-tst-22) | Faible | Tests | S | 19 | Fermé | Le gate des gardes de test laisse passer un saut décidé par la présence du lien (assume sur isSymbolicLink/NOFOLLOW_LINKS) ou un abort hors catch, formes absentes des limites qu'il déclare |
| [AUD-TST-23](#aud-tst-23) | Faible | Tests | S | 19 | Fermé | Quatre mutants de la règle de version OpenSpec et du signal de session survivent à leurs auto-tests |
| [AUD-TST-24](#aud-tst-24) | Faible | Tests | S | 20 | Fermé | check-milestone-identifiers : l'appel des règles reprises de la règle Archgate GEN-0043 (gates permanents, workflows de jalon) n'est pas couvert par l'auto-test |
| [AUD-TST-25](#aud-tst-25) | Faible | Tests | S | 21 | Fermé avec réserve | L'auto-test de check-archived-change-links ne fixe pas la frontière du périmètre des documents courants : exclure docs/architecture, docs/user ou docs/project entier du contrôle des liens ne rougit rien |
| [AUD-TST-26](#aud-tst-26) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Fraîcheur du snapshot : trois mutants survivent, dont deux qui taisent une liste de changements coupée |
| [AUD-TST-27](#aud-tst-27) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Masque d'identité MCP : les étiquettes From, Committer et Co-author peuvent disparaître sans faire échouer un test |
| [AUD-TST-28](#aud-tst-28) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Trois propriétés du code ne sont tenues par aucun test : décompte d'un cycle, cinq preuves au plus, fullFile d'une lecture coupée |
| [AUD-TST-29](#aud-tst-29) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Lecture du compte du processus Windows : quand le runner est élevé, les tests acceptent n'importe quel refus et rien ne le signale |
| [AUD-TST-30](#aud-tst-30) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Les zones créées depuis le 25/12 n'ont pas de scope JaCoCo nominatif, et NewFileOwner et ProcessAccount n'ont pas de plancher de classe |
| [AUD-TST-31](#aud-tst-31) | Faible | Tests | S | 33 | Ouvert · **nouveau 27/12** | Des mutants du code ajouté depuis le 25/12 survivent à leurs auto-tests : portée d'une campagne FURY, manifeste modifié après l'accord, lecture des secrets d'une étape, volume de la base de test |
| [AUD-ARC-03](#aud-arc-03) | Faible | Architecture | S | 7 | Fermé | Un format de persistance (cli-index-history/<projet>.properties) est écrit et relu par deux classes de minos-application, sans port ni adaptateur de stockage |
| [AUD-ARC-04](#aud-arc-04) | Faible | Architecture | M | 8 | Fermé | Les tables du garde de frontières sont recopiées dans ModuleArchitectureTest : chaque mouvement de cliquet (82 commits sur check-module-boundaries.py, 1 912 l.) doit être fait deux fois |
| [AUD-ARC-05](#aud-arc-05) | Faible | Architecture | S | 7 | Fermé avec réserve | minos-app continue d'accumuler du comportement : la politique de démarrage de l'explorateur (refus mode équipe, refus backend Docker) s'y ajoute, en double de celle d'ExplorerSession et appuyée sur la configuration du backend MCP |
| [AUD-ARC-06](#aud-arc-06) | Faible | Architecture | S | 7 | Fermé | Le contrat des codes de sortie est importé depuis une commande particulière (FindSymbolCommand) dans 28 fichiers de production, dont 3 de minos-app, alors que CliExitCodes existe ; ExplorerSession redéfinit 0/1/2 |
| [AUD-ARC-07](#aud-arc-07) | Faible | Architecture | S | 8 | Fermé avec réserve | La documentation d'architecture diverge du code sur des points que la règle A9 ne contrôle pas (ports du domaine, racines du moteur, route de l'explorateur, nombre de modules) |
| [AUD-ARC-08](#aud-arc-08) | Faible | Architecture | S | 8 | Fermé | minos-nexus est classé surface mais sert de bibliothèque de traduction à une autre surface : arête minos-cli → minos-nexus en portée compile, module de 4 classes (347 l.) dont une sans appelant |
| [AUD-ARC-09](#aud-arc-09) | Faible | Architecture | L | 8 | Fermé avec réserve | Deux classes de plus de 1 000 lignes sur les chemins les plus modifiés : IndexingRunExecutor (1 025 l., classe statique de 81 méthodes, 37 commits) et SnapshotBinaryCodecSupport (1 106 l., 20 commits) |
| [AUD-ARC-11](#aud-arc-11) | Faible | Architecture | S | 9 | Fermé avec réserve | Règle A19 : retirer une entrée encore valide de la liste des adaptateurs embarqués lève leur protection sans que le garde le voie |
| [AUD-ARC-12](#aud-arc-12) | Faible | Architecture | S | 10 | Fermé avec réserve | La prose d'architecture cite encore l'ancien garde de frontières (lignes 59-85, copie dans ModuleArchitectureTest, « liste MODULES du script ») et ne décrit nulle part son découpage en huit modules |
| [AUD-ARC-13](#aud-arc-13) | Faible | Architecture | S | 11 | Fermé | A11 ne voit que les types de retour : une signature publique de MinosApplication nomme encore un type du moteur en paramètre, et une méthode publique à paramètre moteur passe le garde |
| [AUD-ARC-14](#aud-arc-14) | Faible | Architecture | M | 11 | Fermé avec réserve | Quatre classes publiques du package com.minos.application reçoivent encore l'application entière et y puisent leurs ports |
| [AUD-ARC-15](#aud-arc-15) | Faible | Architecture | S | 11 | Fermé | Prose résiduelle sur le report du 2026-11-19 et sur ARCH-0087 après le sprint 10 |
| [AUD-ARC-16](#aud-arc-16) | Faible | Architecture | S | 11 | Fermé avec réserve | Dossier frontieres-de-modules : libellés périmés après la PR #810 |
| [AUD-ARC-17](#aud-arc-17) | Faible | Architecture | S | 12 | Fermé avec réserve | A11 (retours et paramètres) ne voit pas les méthodes publiques génériques de MinosApplication |
| [AUD-ARC-18](#aud-arc-18) | Faible | Architecture | S | 12 | Fermé avec réserve | Le dossier frontieres-de-modules écrit encore des nombres dérivés de la politique que sa propre exigence interdit, sans contrôle |
| [AUD-ARC-19](#aud-arc-19) | Faible | Architecture | S | 13 | Fermé avec réserve | A11 ne lit ni la clause `throws` ni l'en-tête de classe de MinosApplication (paramètres de type, extends, implements) |
| [AUD-ARC-20](#aud-arc-20) | Faible | Architecture | S | 14 | Fermé | A11 ne lit pas les membres publics d'une superclasse du même module (limite non déclarée) |
| [AUD-PERF-02](#aud-perf-02) | Faible | Performance | M | 4 | Fermé avec réserve | Projection PCA : jusqu'à 43 lectures complètes de l'index (borne théorique, nombre réel de passes non relevé), y compris pour les passes d'ajustement qui ne retiennent qu'un échantillon |
| [AUD-PERF-05](#aud-perf-05) | Faible | Performance | S | 5 | Fermé avec réserve | AUD-PERF-16 toujours ouvert : la charge utile PostgreSQL est relue par project_id seul, hors de la version dont la taille a été réservée |
| [AUD-PERF-06](#aud-perf-06) | Faible | Performance | S | 5 | Fermé avec réserve | AUD-PERF-17 toujours ouvert : une vue plus lourde que le plafond effectif du cache mais sous le budget est admise, refusée par le cache puis rendue hors compte |
| [AUD-PERF-07](#aud-perf-07) | Faible | Performance | S | 6 | Fermé avec réserve | Voie WSL2 : l'arbre source est haché une fois de plus par indexation scip-java (seul indexeur de cette voie), en plus des empreintes déjà calculées par l'orchestration |
| [AUD-PERF-08](#aud-perf-08) | Faible | Performance | S | 6 | Fermé avec réserve | Voie WSL2 : l'artefact SCIP (jusqu'à 512 Mio) est lu cinq à six fois entre l'acceptation du paquet et sa copie sous runs/ |
| [AUD-PERF-09](#aud-perf-09) | Faible | Performance | S | 5 | Fermé avec réserve | Plan de requête Docker : la zone de travail PostgreSQL est un tmpfs de 256 Mio partagé par toutes les JVM du conteneur, alors que chaque JVM y copie la charge utile entière |
| [AUD-PERF-10](#aud-perf-10) | Faible | Performance | S | 4 | Fermé avec réserve | Carte 2D côté navigateur : survol en recherche linéaire sur tous les points, filtre réalloué à chaque événement, jusqu'à 1 million de points chargés en 200 requêtes |
| [AUD-PERF-11](#aud-perf-11) | Faible | Performance | S | 6 | Fermé | Dérivation des tests liés : une expression régulière recompilée par symbole via replaceAll |
| [AUD-PERF-13](#aud-perf-13) | Faible | Performance | M | 1 | Fermé avec réserve | Le banc benchmarks/scalability ne mesure ni la projection 2D ni les pages de l'explorateur : les constats de performance de cet audit sont des estimations sans référence |
| [AUD-PERF-14](#aud-perf-14) | Faible | Performance | S | 9 | Fermé avec réserve | La table de symboles de l'explorateur survit à l'éviction de sa vue jusqu'au prochain accès à la WeakHashMap, qui n'a lieu qu'après le chargement de la vue suivante : les symboles de l'ancien snapshot restent retenus hors de tout compte |
| [AUD-PERF-15](#aud-perf-15) | Faible | Performance | S | 10 | Fermé avec réserve | L'explorateur trie tous les symboles du fichier à chaque document décrit, et le temps d'une page n'est pas mesuré depuis le correctif d'AUD-PERF-14 |
| [AUD-PERF-18](#aud-perf-18) | Faible | Performance | M | 34 | Ouvert · **nouveau 27/12** | L'analyse d'impact n'est bornée ni en symboles visités ni en mémoire : `limit` ne coupe qu'après le parcours, et chaque arête recopie son chemin entier |
| [AUD-DEP-01](#aud-dep-01) | Faible | Dépendances | M | 2 | Fermé avec réserve | Les commentaires des deux compose affirment que minos-admin lance les providers, contrairement à SEC-0074 ; l'image admin embarque des toolchains et un scip-java hors verrou (risque R-13 assumé) qu'aucun service n'exécute |
| [AUD-DEP-02](#aud-dep-02) | Faible | Dépendances | S | 1 | Fermé avec réserve | `.gitattributes` n'épingle pas `eol=lf` pour les 13 scripts `*.sh` ni pour `mvnw` : sur le poste du mainteneur (core.autocrlf=true) ils sont extraits en CRLF et échouent sous bash (`set: pipefail\r: invalid option name`) |
| [AUD-DEP-04](#aud-dep-04) | Faible | Dépendances | S | 2 | Fermé | L'exception « Java 25 pour le candidat A » est devenue sans objet : `main` est en Java 21, mais deux workflows installent encore Temurin 25 et le gate la garde ouverte |
| [AUD-DEP-05](#aud-dep-05) | Faible | Dépendances | S | 2 | Fermé avec réserve | Le jeton SonarCloud est dans l'environnement du build Maven du code de la PR (`./mvnw test-compile` + plugin sonar), schéma refusé pour le jeton Docker Hub par AUD-DEP-13 |
| [AUD-DEP-06](#aud-dep-06) | Faible | Dépendances | S | 2 | Fermé | Suppression de `develop` : aucun déclencheur, gate ni Dependabot ne la référence encore, mais la documentation courante décrit toujours le ruleset « Protect main & develop » et des contrôles « vers main et develop » |
| [AUD-DEP-08](#aud-dep-08) | Faible | Dépendances | S | 5 | Fermé | Portée calculée de la qualification Docker (PR #751) : un renommage d'un fichier de production vers src/test/ ou docs/ déclare la PR « non concernée », et le check exigé passe sans qualification |
| [AUD-DEP-09](#aud-dep-09) | Faible | Dépendances | S | 11 | Fermé avec réserve | Aucun gate n'exige la somme SHA-256 des distributions Maven et Gradle : supprimer `distributionSha256Sum` d'un wrapper laisse tous les contrôles verts et le wrapper exécute alors sans vérifier |
| [AUD-DEP-10](#aud-dep-10) | Faible | Dépendances | S | 11 | Fermé avec réserve | Le contrôle d'empreinte de l'archive Maven de l'image n'est gardé que par des assertions textuelles faibles : `sha256sum -c - \|\| true` passe tous les gates et l'archive altérée est décompressée |
| [AUD-DEP-11](#aud-dep-11) | Faible | Dépendances | S | 11 | Fermé avec réserve | Deux pièges récurrents des PR Dependabot ne sont écrits que dans la mémoire d'agent, ni dans le skill minos-dependency-update ni dans un gate : instantané apt au moins aussi récent que l'image, mvnw.cmd en LF dans l'index |
| [AUD-DEP-12](#aud-dep-12) | Faible | Dépendances | S | 11 | Fermé avec réserve | La documentation courante dit « wrapper Maven 3.10.0 » alors que le wrapper est en 3.10.2 |
| [AUD-DEP-16](#aud-dep-16) | Faible | Dépendances | S | 12 | Fermé | Le gate des wrappers accepte des formes de clé que mvnw ignore : `distributionSha256Sum =`, `:` ou clé indentée laissent mvnw sans vérification |
| [AUD-DEP-17](#aud-dep-17) | Faible | Dépendances | S | 12 | Fermé avec réserve | Gate des outils livrés : un contrôle d'empreinte placé après `tar` (nom relatif après `cd /tmp`) ou portant sur un autre fichier reste vert |
| [AUD-DEP-18](#aud-dep-18) | Faible | Dépendances | S | 12 | Fermé | Le pin `eol=crlf` de .gitattributes:36 n'est pas lui-même gardé : le retirer neutralise la règle i/lf des .cmd |
| [AUD-DEP-19](#aud-dep-19) | Faible | Dépendances | S | 15 | Fermé avec réserve | La règle 11 de check-toolchain-baseline ne compare pas la version d'un greffon Gradle déclaré (plugins { id(...) version }) au buildscript-gradle.lockfile ni ne vérifie que ses sommes existent |
| [AUD-DEP-20](#aud-dep-20) | Faible | Dépendances | S | 20 | Fermé avec réserve | La montée majeure sonarqube-scan-action v8.5.1 -> v9.0.0 (#919) laisse supply-chain.md décrire l'ancienne action, son commit et ses garanties |
| [AUD-DEP-21](#aud-dep-21) | Faible | Dépendances | M | 20 | Fermé avec réserve | Changement de glibc de l'image pgvector 1.0.0 (#914) : MINOS ne détecte ni la version de collation périmée ni l'extension vector non mise à jour ; la reprise est une procédure manuelle |
| [AUD-DEP-22](#aud-dep-22) | Faible | Dépendances | S | 21 | Fermé avec réserve | Cache Maven (#923) : la règle « seul Verify écrit, sur main » n'est tenue par aucun gate, et supply-chain.md omet l'exception de release-windows.yml |
| [AUD-DEP-23](#aud-dep-23) | Faible | Dépendances | S | 33 | Ouvert · **nouveau 27/12** | Deux dérogations OSV (glob, undertow-core) expirent le 2027-01-15 sans réévaluation planifiée ; le suivi n'en cite qu'une |
| [AUD-SEC-06](#aud-sec-06) | Info | Sécurité | S | – | Info | minos-explorer (nouveau) : la frontière HTTP locale tient — liaison loopback, Host/Origin/Sec-Fetch-Site, jeton 256 bits comparé en temps constant, CSP stricte, front sans innerHTML |
| [AUD-SEC-07](#aud-sec-07) | Info | Sécurité | S | – | Info | Mode conteneur de minos-explorer : port joignable par les autres conteneurs des réseaux minos-runtime/minos-explorer-ingress et sortie réseau ouverte — limites documentées, le jeton reste la barrière |
| [AUD-SEC-08](#aud-sec-08) | Info | Sécurité | S | – | Info | Voie WSL2 (nouvelle) : environnement en liste d'autorisation, wsl.exe absolu, scope systemd, sortie bornée, provider sous bac à sable Linux et artefact revérifié par empreinte |
| [AUD-SEC-09](#aud-sec-09) | Info | Sécurité | S | – | Info | SQL : aucune concaténation de valeur ; toutes les requêtes sont paramétrées et les identifiants de schéma passent par enquoteIdentifier / format('%I') |
| [AUD-SEC-10](#aud-sec-10) | Info | Sécurité | S | – | Info | Inspection pgAdmin : rôle minos_inspect en lecture seule par privilèges (liste fermée de tables, projects sans root_value), secrets en fichiers, port publié sur la boucle locale |
| [AUD-QUA-07](#aud-qua-07) | Info | Qualité | S | – | Info | Hygiène de base toujours solide et mesurée : 0 TODO/FIXME, 0 printStackTrace, 41 catch vides tous commentés, 0 cast générique ni type brut, duplication Java inférieure à 1 %, 13 méthodes de plus de 80 lignes (16 au 10/10), gates qualité verts |
| [AUD-TST-11](#aud-tst-11) | Info | Tests | S | – | Info | La voie WSL2 n'a aucun test bout en bout en CI : tous ses tests simulent wsl.exe ; la qualification réelle est manuelle (décision documentée) |
| [AUD-TST-12](#aud-tst-12) | Info | Tests | S | – | Info | Ce qui tient : 0 @Disabled, 0 Mockito, 4 315 méthodes de test, 36 classes PostgreSQL réelles exigées en CI Linux, confinement en mode requis sur les deux OS, explorateur couvert côté sécurité, 62/62 gates verts et tous les test_*.py câblés |
| [AUD-ARC-10](#aud-arc-10) | Info | Architecture | S | – | Info | Ce qui tient, à ne pas « corriger » : graphe de modules acyclique et conforme aux POM, garde vert avec 252 auto-tests, aucune arête d'import sans dépendance déclarée, explorateur correctement isolé |
| [AUD-ARC-21](#aud-arc-21) | Info | Architecture | M | – | Info · **nouveau 27/12** | La façade et le catalogue MCP grossissent sans cliquet : 4 accesseurs et 5 outils de plus en deux jours, deux constructeurs de câblage au-delà de 80 lignes |
| [AUD-PERF-12](#aud-perf-12) | Info | Performance | S | – | Info | Ce qui tient dans l'explorateur et la projection : calcul hors requête, réponses bornées, front léger, recherche pgvector exacte décidée |
| [AUD-DEP-07](#aud-dep-07) | Info | Dépendances | S | – | Info | Ce qui tient (à ne pas « corriger ») : 104 usages d'actions épinglés par SHA, aucun `pull_request_target`, permissions minimales, gates de chaîne d'approvisionnement verts, verrous npm sans avis, veille des outils fail-closed |
| [AUD-DOC-01](#aud-doc-01) | Moyenne | Documentation | M | 36 | Ouvert · **nouveau 27/12** | Le dossier arc42, présenté comme courant, décrit un état dépassé, dont un retour arrière « au JAR précédent » que la base migrée refuse |
| [AUD-DOC-02](#aud-doc-02) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Les guides d'installation contredisent l'assistant Windows : modes MCP « simultanés » et racine des projets Docker qui n'est plus demandée |
| [AUD-DOC-03](#aud-doc-03) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | STATUS.md se contredit (date d'en-tête, sprints 5 à 11 « à traiter », SH-12 seul reste) et omet les sprints 23 et 30 |
| [AUD-DOC-04](#aud-doc-04) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Le registre des risques garde des états d'août : R-23 et R-24 « en qualification », R-25 ouvert et clos, workflow supprimé cité |
| [AUD-DOC-05](#aud-doc-05) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Le suivi de l'audit et l'index des audits ne disent rien des sprints 22 et 24 à 30, alors que les tableaux de sprint y renvoient pour la fusion |
| [AUD-DOC-06](#aud-doc-06) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | L'installation depuis les sources exige « JDK 24.x uniquement » alors que le build refuse tout JDK autre que 21 ; aucun gate ne lit cette page |
| [AUD-DOC-07](#aud-doc-07) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Les pages d'installation donnent la 1.0.1 en exemple et des commandes de build en 1.1.0, alors que la 1.3.0 est publiée |
| [AUD-DOC-08](#aud-doc-08) | Faible | Documentation | S | 36 | Ouvert · **nouveau 27/12** | cli.md omet semantic status, hybrid status et les opérations ide ; l'aide générale et le catalogue généré omettent mcp et semantic projection |
| [AUD-DOC-09](#aud-doc-09) | Faible | Documentation | S | 36 | Ouvert · **nouveau 27/12** | Contrats publics périmés dans la documentation développeur : 16, 23 et 26 outils MCP au lieu de 36, code de sortie 3 absent des « codes stables » |
| [AUD-DOC-10](#aud-doc-10) | Faible | Documentation | M | 36 | Ouvert · **nouveau 27/12** | 85 renvois d'arc42 et des diagrammes citent comme preuve ou principe en vigueur des ADR remplacés, sous une forme « ADR-NNNN » qui ne distingue pas les archives |
| [AUD-DOC-11](#aud-doc-11) | Faible | Documentation | S | 36 | Ouvert · **nouveau 27/12** | Deux scénarios qualité citent des tests qui n'existent pas et un type de preuve inexistant ; la commande find-symbol donnée en exemple est refusée |
| [AUD-DOC-12](#aud-doc-12) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Les notes de la prochaine version n'annoncent ni l'explorateur, ni la carte 2D, ni pgAdmin, livrés après la 1.3.0 |
| [AUD-DOC-13](#aud-doc-13) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | Aucune page utilisateur ne présente les réglages d'un PostgreSQL externe hors assistant (clés, variables, secret par fichier) |
| [AUD-DOC-14](#aud-doc-14) | Faible | Documentation | S | 35 | Ouvert · **nouveau 27/12** | La feuille de route date la 1.2.0 du 30 août et renvoie, pour l'explorateur livré, à un plan qui dit « Aucun lot n'est implémenté » |
| [AUD-DOC-15](#aud-doc-15) | Faible | Documentation | S | 36 | Ouvert · **nouveau 27/12** | ARCH-0072 (ADR en vigueur) affirme que check-java-ast-provider-consistency.py n'est lancé par aucun workflow ; la CI le joue à chaque PR |
| [AUD-DOC-16](#aud-doc-16) | Faible | Documentation | S | 36 | Ouvert · **nouveau 27/12** | La documentation de l'accord FURY dit que l'effet finit avec l'arbre de travail et que la demande nomme les ADR ; les deux affirmations ont un contre-exemple |

## Moyenne

### AUD-SEC-17

**Plugins Claude Code déclarés dans .claude/settings.json sans épinglage, sans gate et sans documentation de chaîne d'approvisionnement**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (SHA lu en entier) et #888 (plugin OpenSpec retiré)
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/settings.json:2-20 : extraKnownMarketplaces `archgate` (source git, https://plugins.archgate.dev/archgate.git) et `ai-toolkit-registry` (github FTurleque/ai-toolkit-registry), sans ref ni sha ; enabledPlugins archgate@archgate, code-supervisor@ai-toolkit-registry, openspec@ai-toolkit-registry à true. Seul openspec@… est décrit (docs/developer/ai-configuration.md:15, CLAUDE.md:14) ; `grep` d'`extraKnownMarketplaces|enabledPlugins|archgate@` hors settings.json : aucun résultat ; aucun ADR ni gate ne couvre ce bloc. Recoupé par un second vérificateur.
- **Impact** : Les trois plugins (skills, agents, commandes, hooks possibles) sont chargés sur le poste de quiconque ouvre le dépôt et accepte la confiance du dossier, et suivent la tête de branche du marketplace : une mise à jour du dépôt FTurleque/ai-toolkit-registry ou de plugins.archgate.dev (domaine tiers, hors GitHub) change le code exécuté sans passage par une PR de ce dépôt ni empreinte. C'est l'exact écart que la règle 10 interdit pour les Actions et les images. Un plugin de hooks s'exécute avec les droits de l'utilisateur ; guard_paths.py ne demande confirmation que pour une écriture d'outil sur settings.json, pas pour une écriture shell (limite déclarée, AUD-SEC-16 ouvert). Risque limité par l'approbation interactive de Claude Code et par le fait que le marketplace principal est celui du mainteneur.
- **Action** : Épingler chaque marketplace et plugin (`ref` ou SHA de commit supporté par la source git/github du marketplace, version du plugin) ; documenter dans supply-chain.md et ai-configuration.md les trois plugins, leur source, ce qu'ils exécutent (hooks, MCP) et la raison écrite de chaque dépendance ; ajouter un gate (check-agent-plugins.py) qui échoue si une entrée d'extraKnownMarketplaces n'a pas de SHA/ref immuable ou si enabledPlugins cite un plugin hors liste documentée, et le brancher à pr-ci.yml (check-ci-wiring) ; ajouter /.claude/settings.json à CODEOWNERS.
- **Vérification (27/12)** : ref du marketplace archgate retiré -> check-agent-plugins rc=1.
- **Réserve** : 27/12 : inchangée. | Antérieure : Inchangée : le chargement réel des plugins depuis les commits épinglés n'est pas mesurable ici.

### AUD-QUA-01

**Les trois surfaces (explorateur, API, MCP) traduisent toute IllegalArgumentException en erreur d'usage sans rien journaliser : un bogue interne s'affiche comme « requête invalide »**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #759 (distinguer-l-erreur-d-usage-de-l-echec-interne) et PR #762 (explorateur), archivés
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Qualité · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 3 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-QUA-03 (10/10), même schéma de requalification étendu aux surfaces
- **Preuve d'origine** : minos-explorer/src/main/java/com/minos/explorer/ExplorerApi.java:133-135 (`catch (IllegalArgumentException usage) { return Answer.error(400, "INVALID_REQUEST", PublicErrorMessages.sanitize(...)) }`, aucun appel à `failures`) ; minos-api/src/main/java/com/minos/api/MinosApiSupport.java:70-71 et :106-107 (IAE -> INVALID_REQUEST, ISE -> UNAVAILABLE) ; minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:195-196 (IAE -> clientError, alors que :207 journalise les autres échecs). Sous-classes JDK d'IAE avalées de la même façon : NumberFormatException, InvalidPathException, PatternSyntaxException, IllegalFormatException.
- **Impact** : Une InvalidPathException sur un nom de fichier corrompu ou une précondition violée dans un service arrive à l'utilisateur en 400 / INVALID_REQUEST, avec un message nettoyé, et sans aucune trace côté serveur. Le bogue n'est pas vu et le diagnostic part sur une fausse piste (« corrigez votre requête »). C'est le schéma de requalification du 10/10 (AUD-QUA-03), cette fois sur les surfaces, et il est reconduit dans le nouveau minos-explorer.
- **Action** : Introduire un type d'erreur d'usage explicite (par ex. `UsageException` dans minos-application, levé par les validations de paramètres et par ProjectResolver) et ne mapper en 400 que ce type. Une IAE ou ISE résiduelle doit suivre la voie interne (500 opaque + journal du type et de la cause racine, comme MinosMcpTools.logInternalFailure). Ajouter un test par surface : une IAE levée par le service donne 500 et une ligne de journal.
- **Vérification (27/12)** : MinosMcpTools ne rend en erreur d'usage que UsageException. La nouvelle capture d'IllegalArgumentException (MinosApplicationMcpBackend.java:268) devient GitActivityUnreadable, tracée sous référence.
- **Réserve** : 27/12 : Inchangée : MinosApiSupport.java:148 traduit toujours une IAE d'ouverture en INVALID_REQUEST, avec trace. | Antérieure : Réserve inchangée : MinosApiSupport.openApplication traduit toujours toute IAE d'ouverture en INVALID_REQUEST. Les chemins de mutation (HostedTenantService/HostedTenantMutationWriter construisent HostedTenantState) peuvent remonter cette sous-classe comme avant (même type parent). Non tracé jusqu'aux surfaces.

### AUD-QUA-02

**MCP, explorateur et worker WSL ne conservent aucune trace de pile d'un échec interne : seul le type de l'exception est écrit, et l'explorateur ne donne même pas la cause racine**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #757 (OpenSpec tracer-les-echecs-internes-des-surfaces) ; PR #762 (explorateur) ; ADR SEC-0084 (Accepted)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Qualité · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 3 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-QUA-04 (10/10) : le plugin IntelliJ garde la pile dans idea.log (D2-a) ; les autres surfaces n'ont rien d'équivalent
- **Preuve d'origine** : minos-explorer/src/main/java/com/minos/explorer/ExplorerServer.java:205 (`log.accept("request failed: " + failure.getClass().getSimpleName())`), :276 et :295 (idem pour la cause d'ExecutionException) ; minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:259-262 (type + type de la cause racine seulement) ; minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslLinuxWorker.java:115-116 et :179-185 (`publicMessage` : message ou nom simple de classe, la pile est perdue) ; `rg 'MINOS_DEBUG|--debug|--verbose|stackTrace' **/src/main/**/*.java` -> 0 résultat.
- **Impact** : Pour un NullPointerException dans un worker WSL ou une route de l'explorateur, il ne reste que « request failed: NullPointerException ». Pas de fichier, pas de ligne, pas de pile. Le seul moyen de diagnostiquer est de reproduire, alors que la voie WSL et l'explorateur sont neufs et peu éprouvés. La doctrine « pas de chemin dans les sorties » (règle 7) est respectée, mais au prix de toute capacité de diagnostic.
- **Action** : Ajouter un journal de diagnostic privé et opt-in, sous MINOS_HOME/logs, écrit par les primitives confinées avec des permissions privées. Il recevrait la pile complète des échecs internes des trois surfaces et du worker, sous un identifiant de corrélation repris dans le message public. Le désactiver par défaut ou le borner en taille, et le documenter dans le skill d'incident. À défaut, aligner l'explorateur sur le MCP (type de la cause racine).
- **Vérification (27/12)** : InternalFailureReporter utilisé par la CLI, l'API, le MCP et l'explorateur ; traceReference couvre les deux nouveaux échecs nommés du MCP.
- **Réserve** : 27/12 : non rejoué : tests Java (pas de Maven) | Antérieure : Réserve du 20/11 inchangée ; code Java du journal non relu dans ma part, tests Java non exécutés.

### AUD-TST-01

**Les zones nouvelles depuis le 10/10 (minos-explorer 1 291 l., voie WSL2 2 367 l., projection 2D ~1 017 l., QueryViewMemoryBudget 327 l.) ne sont dans aucun scope JaCoCo nominatif : seul le scope global les voit**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #739, ci/borner-couverture-zones-nouvelles (OpenSpec borner-la-couverture-des-zones-nouvelles, archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-TST-02 (10/10), réserve résiduelle étendue aux modules créés depuis
- **Preuve d'origine** : scripts/quality/check-jacoco.py:19-24 (global : prefixes com/minos/, line linux 0.84 / windows 0.81, mesure de référence 0,865 / 0,834 du 2026-10-15) ; `grep -n 'explorer\|wsl\|Budget\|projection' scripts/quality/check-jacoco.py` -> 0 ligne ; minos-explorer/src/main/java/com/minos/explorer/RequestGuard.java:66-75 (contrôle Host/Origin/jeton de la surface HTTP) sans plancher ; minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/ (19 fichiers, 1 899 l.) ; minos-application/src/main/java/com/minos/application/semantic/PrincipalAxes.java, ProjectionPreparation.java ; voie WSL2 : 19 fichiers / 1 899 l. sous runtime/local/wsl, 27 fichiers / 2 367 l. avec bootstrap, application et cli
- **Impact** : Sur ~87 600 lignes mesurées, la marge du global (2 à 2,4 points) absorbe la perte totale de couverture de l'explorateur (≈1,5 %) ou de la voie WSL (≈2,2 %) sans échec : la garde de la surface HTTP locale (RequestGuard, SessionToken, ListeningPolicy) et le budget mémoire DATA-0081 peuvent perdre leurs tests sans signal.
- **Action** : Ajouter à check-jacoco.py des scopes « explorer-surface » (com/minos/explorer/, plancher de classe sur RequestGuard/SessionToken/ListeningPolicy), « wsl-lane » (com/minos/runtime/local/wsl/, com/minos/bootstrap/LocalWsl, com/minos/application/Wsl), « semantic-projection » et rattacher QueryViewMemoryBudget à storage-codec-and-state ; planchers = mesure CI moins 2 points.
- **Vérification (27/12)** : check-jacoco.py ne change que par quatre préfixes ajoutés (diff relu) ; `--self-test` OK (31 scénarios). Les scopes explorer-surface, wsl-lane et semantic-projection sont inchangés.
- **Réserve** : Rapport JaCoCo réel non lu ici ; les zones créées depuis le 25/12 reproduisent l'écart (AUD-TST-30).

### AUD-TST-02

**Le front de l'explorateur (app.js, 784 lignes, 45 fonctions) n'est jamais exécuté par un test : seules des recherches de sous-chaînes le vérifient, sans contrôle de syntaxe ni lint en CI**

- **Statut au 27/12** : Fermé · **Changement** : PR #741, ci/executer-front-explorateur-en-test (OpenSpec executer-le-front-de-l-explorateur-en-test, archivé) ; app.js retouché par PR #781 (AUD-QUA-03, codes d'erreur)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Moyenne · **Axes** : Tests, Qualité · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : AUD-PERF-10, AUD-QUA-03
- **Preuve d'origine** : minos-explorer/src/main/resources/com/minos/explorer/web/app.js (784 l. ; fonctions drawMap:581, pointAt:638, zoomMap:654, readToken:58…) ; minos-explorer/src/test/java/com/minos/explorer/WebResourcesContentTest.java:44 `assertTrue(resources.get("/app.js").contains("node.textContent = String(text)")` et :89-110 (comptage de chaînes) ; aucun package.json hors fixtures/, aucun appel node/npm/eslint dans .github/workflows/*.yml ; minos-explorer/src/main/resources/com/minos/explorer/web/app.js:38-45 (9 variables globales mutables) et :469-472 (objet `map` global) ; app.js:411-413 (`navigator.clipboard.writeText(...)` sans `.catch`, rejet non géré si l'autorisation est refusée) ; minos-explorer/src/test/java/com/minos/explorer/WebResourcesContentTest.java:36 (contrôle textuel du contenu, pas d'exécution) ; `rg -n 'node|eslint|\.js' .github/workflows/*.yml` -> aucune étape de lint ou de test JS.
- **Impact** : Une erreur de syntaxe, une régression de rendu de la carte 2D ou de pagination, ou une insertion HTML contournant le motif recherché (ex. insertAdjacentHTML non listé) passe tous les tests ; la page est la seule interface utilisateur de l'explorateur.
- **Action** : Ajouter au minimum `node --check` du fichier en CI (Node est déjà présent sur ubuntu-24.04), puis des tests unitaires des fonctions pures (géométrie, filtres, messages d'état) exécutés par node:test sans dépendance, et un test de non-régression des puits DOM par analyse syntaxique plutôt que par sous-chaîne. Gérer aussi le rejet de la promesse du presse-papiers (constat qualité fusionné).
- **Vérification (25/12)** : Rejoué sur copie git-initialisée du 641f638a : check-explorer-front.py rc=0 (Node 22, 39 tests). Mutation : retirer de app.js la nouvelle entrée `SEMANTIC_INDEX_DOCUMENTS_STALE` donne rc=1 (2 tests en échec sur 39, labels.test.mjs:46-50). Le libellé est rendu par textContent (app.js:139), et app.js/map.js ne contiennent aucun innerHTML (grep = 0).

### AUD-ARC-01

**minos-application embarque et câble elle-même trois adaptateurs d'infrastructure (client HTTP Ollama, analyseur Java fondé sur javac, lecteur de fichiers sidecar), hors de la racine de composition**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #785, changement OpenSpec cabler-les-adaptateurs-embarques-par-la-racine-de-composition (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Architecture · **Effort** : L · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : AUD-ARC-04, AUD-ARC-07
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/semantic/OllamaEmbeddingProvider.java:13-15 (import java.net.HttpURLConnection, Proxy, URI ; 227 l., Jackson) ; minos-application/src/main/java/com/minos/application/MinosApplicationRuntimeConfiguration.java:53 `builder.embeddingProvider(new OllamaEmbeddingProvider(` (sélection de l'adaptateur réseau dans la couche application, appelée par MinosApplication.java:236) ; minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java:96-97 `new RelationshipProgramGraphProvider(), new FingerprintConstrainedJavaProgramGraphProvider(fingerprints)` et :318-321 (ajout implicite de JavaSourceProgramGraphProvider et FileProgramGraphProvider) ; minos-application/src/main/java/com/minos/program/analysis/JavaAstParser.java:3-13 (com.sun.source.*, javax.tools.ToolProvider) : 1 805 l. dans les 13 classes Java* ; contraste : MinosApplication.java:327-331 obtient SemanticProjectionStore par `compositionRoot.semanticProjectionStore(home)` (DefaultMinosApplicationComposer.java:167) ; règle annoncée : docs/architecture/arc42/05-vue-blocs.md:90 « ports seulement vers les adaptateurs (ADR 0042) », docs/architecture/adr/ARCH-0042-racine-de-composition.md:25 « minos-bootstrap est le seul module non adaptateur qui connaît une classe concrète d'adaptateur »
- **Impact** : La règle A2 tient à la lettre (aucun module adaptateur nommé) mais pas dans l'esprit : deux familles de « providers » (embeddings, graphe de programme) sont des adaptateurs concrets codés en dur dans la couche application, alors que les providers d'indexation sont des modules adaptateurs injectés. Remplacer, désactiver ou confiner un de ces providers, ou en ajouter un pour un autre langage (ADR 0064 § 5), impose de modifier minos-application ; aucun garde (A2, A12, ArchUnit applicationOnlyKnowsPorts) ne voit ces dépendances parce qu'elles portent sur le JDK, pas sur un module.
- **Action** : Ajouter à MinosApplicationComposer deux méthodes de fabrique (embeddingProvider(settings), programGraphProviders(fingerprints)) implémentées par DefaultMinosApplicationComposer ; déplacer OllamaEmbeddingProvider et les classes Java*/FileProgramGraphProvider dans un module adaptateur (ou au minimum un package adaptateur gardé), ne laisser dans minos-application que les ports EmbeddingProvider/ProgramGraphProvider et les services ; ajouter au garde une règle interdisant java.net.HttpURLConnection/java.net.http et javax.tools dans minos-application.
- **Vérification (27/12)** : Garde rc=0 : A19, 17 classes embarquées listées, aucune autre ; `new OllamaEmbeddingProvider` seulement dans DefaultMinosApplicationComposer.java:185.
- **Réserve** : 27/12 : Inchangée : les adaptateurs restent dans minos-application. | Antérieure : Inchangée. L'ADR citée ARCH-0087 est archivée sous docs/project/history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md. Le contrat en vigueur est ARCH-0042-racine-de-composition.md, points 15 à 18 (:93-102).

### AUD-ARC-02

**MinosApplication sert de localisateur de services : 36 méthodes publiques d'instance, dont 15 rendent un type du moteur et compositionRoot() rend la racine de composition ; les cas d'usage reçoivent l'objet entier et y puisent 14 collaborateurs**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #816, sprint 10, ARCH-0087 Accepted (archivé 2026-11-24)
- **Historique** : Ouvert (17/11) → Partiel (19/11) → Partiel (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Architecture · **Effort** : L · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : AUD-ARC-04, AUD-ARC-07
- **Déjà connu** : AUD-ARC-01 (10/10), réserve résiduelle (« MinosApplication expose toujours 15 accesseurs qui rendent un type du moteur »)
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/MinosApplication.java:256-340 (36 méthodes publiques d'instance comptées avant la classe Builder l.363) ; :263 `public MinosApplicationComposer compositionRoot()` ; :266-288 accesseurs projectRegistry, snapshotStore, indexStateStore, snapshotStager, snapshotPromoter… ; minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:207-250 (`of(MinosApplication application)` puis application.projectRegistry(), .snapshotStore(), .indexStateStore(), .fingerprintStore(), .snapshotStager(), .snapshotPromoter(), .compositionRoot().resumableRunMarkers(...) l.223, .compositionRoot().wslIndexingRoute(...) l.248) ; minos-application/src/main/java/com/minos/application/remote/RemoteIndexingUseCase.java:101 ; scripts/architecture/check-module-boundaries.py:611 « runtimeObservationStore — Kept for a test only » ; garde : check-module-boundaries.py:869 (COMPOSITION_ROOT_USE, regex textuelle sur les surfaces)
- **Impact** : Les 15 accesseurs typés moteur restent publics uniquement parce que des cas d'usage de sous-packages tirent leurs dépendances de la façade ; toute surface qui tient un MinosApplication peut techniquement atteindre les ports de persistance ou la racine de composition, et seule une table à cliquet (Python + ArchUnit) l'en empêche. Chaque nouveau cas d'usage rajoute une dépendance implicite sur l'objet entier, ce qui rend les tests unitaires des cas d'usage dépendants d'une application complète.
- **Action** : Construire ProjectIndexingUseCase, RemoteIndexingUseCase et KnowledgeExportUseCase dans MinosApplicationAssembler (injection par constructeur de leurs Dependencies), exposer les cas d'usage eux-mêmes sur la façade, puis rendre package-private (ou supprimer) les accesseurs typés moteur et compositionRoot() ; retirer runtimeObservationStore de l'API publique en donnant au test un accès par le Builder.
- **Vérification (27/12)** : Mutation sur copie : accesseur public rendant ProjectRegistry -> rc=1 ; compositionRoot() et projectRegistry() restent package-private (MinosApplication.java:287, :290).
- **Réserve** : 27/12 : Réserve maintenue ; 4 accesseurs publics de plus (AUD-ARC-21). | Antérieure : Réserve inchangée en nature. La référence ARCH-0087 est archivée (docs/project/history/adr/). La règle vit désormais dans ARCH-0042:106-108 (points 19 à 21) et :189 (A11).

### AUD-PERF-01

**Préparation de la projection 2D sous PostgreSQL et pages de l'explorateur : chaque page de 1 000 vecteurs recompte tous les documents du projet (COUNT(*) par page, coût quadratique par passe, calculé et non mesuré)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #760, retirer-le-comptage-par-page-des-lectures-postgresql (archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 4 · **Dépend de** : AUD-PERF-13 · **Débloque** : aucun
- **Preuve d'origine** : minos-storage/src/main/java/com/minos/storage/postgresql/semantic/PostgresSemanticReadQueries.java:211-218 (vectorPage) : `(SELECT COUNT(*) FROM semantic_documents c WHERE c.project_id=m.project_id AND c.snapshot_id=m.snapshot_id)` évalué dans chaque requête de page, avec `embedding::text` reparsé (:215, :239) ; même sous-requête dans documentPage :133-135 et COUNT joint dans metadata :46-48 ; minos-domain/src/main/java/com/minos/semantic/SemanticVectorStore.java:131 `MAX_VECTOR_PAGE_SIZE = 1_000` ; minos-application/src/main/java/com/minos/application/semantic/ProjectionPreparation.java:73-81 : une passe `center`, jusqu'à `MAX_ITERATIONS` (40, SemanticProjectionService.java:24) passes `fit`, une passe `project`, plus la passe `select` (:102), chacune parcourant tout l'index par `walk` (:148-162) ; minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:97-98 : seuls PK(project_id, stable_key) et index (project_id), aucun index couvrant snapshot_id.
- **Impact** : Par passe, N/1 000 pages × COUNT de N lignes = N²/1 000 lignes visitées, × 43 passes : 4,3·10^8 visites à 100 000 documents, 4,3·10^10 à 1 million (ordre de grandeur calculé, non mesuré). La préparation PostgreSQL est écrite « non qualifiée » (docs/user/semantic-explorer.md:24), mais ce coût vient du SQL, pas d'un manque de mesure. Chaque page de points de l'explorateur et chaque page de documents repaye aussi un COUNT complet. Le nombre de passes vient de AUD-PERF-02 : l'effet propre de ce constat est par passe et par page de l'explorateur.
- **Action** : Lire le compte une seule fois par parcours (ou le stocker dans semantic_index_meta à l'écriture) et garder la cohérence par la comparaison des métadonnées que fait déjà ProjectionPreparation.walk ; retirer le COUNT des requêtes de page. Vérifier par EXPLAIN (ANALYZE, BUFFERS) que le prédicat `(CAST(? AS text) IS NULL OR p.stable_key > ?)` reste une condition d'index après le passage en plan générique (pgjdbc prepareThreshold=5) ; sinon scinder en deux requêtes (première page / page suivante). Mesure à faire : préparation sur 100 000 documents PostgreSQL avant/après.
- **Vérification (27/12)** : 0 COUNT( dans PostgresSemanticReadQueries.java ; le delta de PostgresSchemaMigrator ne touche que la classe d'échec à l'ouverture.
- **Réserve** : 27/12 : PostgreSQL non exécuté. | Antérieure : Réserve antérieure maintenue. Requêtes non exécutées contre pgvector (pas d'extension ni de pilote JDBC ici). Le contrat SemanticDocumentReadsContract.theDocumentVersionIsKeptAndRenderedByEveryReading couvre les six lectures en CI.

### AUD-PERF-03

**Explorateur sur stockage local : liste, détail et voisins chargent et décodent l'index vectoriel entier à chaque requête (la page triée en entier), au-delà d'environ 256 Mio sans cache ni coalescence**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #758, paginer-l-index-semantique-local-sans-le-charger (archivé) ; PR #777 (part du tas)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Performance · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 4 · **Dépend de** : AUD-PERF-13 · **Débloque** : aucun
- **Preuve d'origine** : FileSemanticVectorStore ne redéfinit ni documentPage ni storedDocument (grep : aucune occurrence dans minos-storage/src/main/java/com/minos/storage/local/store/FileSemanticVectorStore.java, qui ne redéfinit que vectorPage :220 et checksums :187) ; défauts du port minos-domain/src/main/java/com/minos/semantic/SemanticVectorStore.java:86-93 (`documents(projectId)` puis copie et `ordered.sort(...)` de tous les documents pour une page) et :115-126 (`load(projectId)` puis recherche linéaire) ; FileSemanticVectorStore.java:60 cache de 256 Mio, :106-147 décodage complet sans verrou par projet (deux requêtes froides décodent deux fois), vecteurs stockés en float relus en double[] (:137-140) ; SemanticCorpusQueryService.java:148 lots de 200 et :47 jusqu'à 2 000 documents balayés par page filtrée (jusqu'à 10 chargements et tris) ; ExplorerServer.java:286-289 : au délai de 30 s la réponse est 503 mais le travail continue en tâche de fond.
- **Impact** : Avec un modèle à 768 dimensions (~6 Kio de double[] par document plus le texte), le cache de 256 Mio couvre environ 30 000 documents ; au-delà, chaque clic de liste, de détail ou de voisins relit et décode le fichier complet (centaines de Mo alloués), et un utilisateur qui réessaie après un 503 empile jusqu'à 4 décodages simultanés. PostgreSQL n'a pas ce défaut (requêtes paginées redéfinies).
- **Action** : Implémenter documentPage et storedDocument dans FileSemanticVectorStore comme vectorPage (parcours séquentiel trié avec point de reprise, contenus des autres documents sautés) ; ajouter un verrou par projet autour du décodage complet ; garder les vecteurs en float[] en mémoire. Test : page de liste sur un index au-dessus du plafond de cache sans appel à load().
- **Vérification (25/12)** : FileSemanticVectorStore redéfinit toujours vectorPage (:275), documentPage (:307) et storedDocument (:341). Sonde javac sur le code du 641f638a : un index v3 de 60 documents se parcourt entièrement par pages de 7 vecteurs et de 9 documents avec point de reprise, et storedDocument rend le bon contenu. La même sonde échoue (« invalid semantic index string length ») quand on retire l'avance de position de l'en-tête v3 (:963) ou qu'on lit un v3 comme un v2.
- **Réserve** : Réserve antérieure maintenue. Pas de mesure de temps.

### AUD-PERF-04

**Caches applicatifs à taille fixe hors du budget de mémoire des vues : corpus hybride 256 Mio, index vectoriel 256 Mio, graphe de programme 256 Mio, projection jusqu'à 512 Mio de fichier, symboles retenus par l'explorateur**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #775 (mesure 1.1) et PR #777, borner-les-caches-applicatifs-par-le-tas (archivé 2026-11-17) ; ADR DATA-0085 point 19 (Proposed)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Performance · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 5 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-15 (10/10), réserve résiduelle : budget borné pour les vues seulement
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/semantic/HybridSearchService.java:32-33,42 (256 Mio) ; minos-storage/src/main/java/com/minos/storage/local/store/FileSemanticVectorStore.java:60,79 (256 Mio) ; minos-application/src/main/java/com/minos/program/analysis/ProgramGraphService.java:37,89 (256 Mio) ; minos-storage/src/main/java/com/minos/storage/local/store/FileSemanticProjectionStore.java:59 (fichier jusqu'à 512 Mio), :94-97 projection décodée gardée en cache sans poids ; minos-application/src/main/java/com/minos/application/semantic/SemanticCorpusQueryService.java:73-74 `lookups` = WeightedLruCache(4, 4) poids 1 par entrée, :722-732 `SymbolLookup.of` indexe tous les symboles du snapshot (deux HashMap) et :410-416 le remplit depuis `loadActiveKnowledge` (la vue du cache des snapshots) ; seuls FileSymbolSnapshotStore:64 et PostgresCodeKnowledgeSnapshotStore:72 sont des Tenant de QueryViewMemoryBudget (grep `implements QueryViewMemoryBudget.Tenant`).
- **Impact** : Dans une JVM du plan de requête Docker (tas ~1 075 Mio, DATA-0081 § 17), budget des vues 537 Mio + corpus 256 + graphe 256 (+ 256 de vecteurs en stockage local) dépassent le tas : l'OutOfMemoryError que AUD-PERF-15 voulait éliminer reste atteignable par les caches voisins. Les symboles retenus par `lookups` gardent en vie les objets d'une vue que le budget croit avoir libérée par evictAll, pour jusqu'à 4 projets. DATA-0081:118 ne couvre que la vue tenue par une requête en cours, pas un cache permanent.
- **Action** : Soit dériver ces plafonds de Runtime.maxMemory() (part fixe du tas hors budget, documentée dans DATA-0081), soit enregistrer ces caches comme Tenant du budget (residentWeightBytes/evictAll) ; pondérer `lookups` par le nombre de symboles et le vider sur evictAll ; ajouter au test de contrat Docker la somme budget + caches fixes ≤ tas. Mesure : tas retenu après une requête hybride, un graphe de programme et une page d'explorateur sur le plus gros snapshot persistable.
- **Vérification (27/12)** : HeapShare inchangé (13 % au total) et appliqué au corpus ; le nouveau cache de fraîcheur est borné à 64 projets et 2 Mio, ou 3 % du tas s'il est petit (SnapshotFreshnessService.java:50-71).
- **Réserve** : 27/12 : Réserve étendue : la segmentation alourdit le corpus de 15 % à part de tas constante (AUD-PERF-04). Fusion d'un constat proposé le 27/12 : au tas Docker par défaut (35 % de 3 Gio), la part du corpus hybride est de 67,6 Mo ; un corpus qui pesait de 58,7 à 67,6 Mo avant la segmentation n'est plus gardé en cache et se reconstruit à chaque requête. La limite générale est écrite (docker-runtime.md:492) et le propriétaire a accepté +50 % de poids ; restent à écrire ce seuil et à mesurer sous le tas Docker. | Antérieure : Réserves antérieures maintenues. Preuve :60,79 décalée (:67, :86).

### AUD-PERF-19

**Fraîcheur et change-impact sans liste relisent tout l'arbre : 37 à 72 s sous Windows pour 4 098 fichiers, correctif prêt hors de main**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Moyenne · **Axes** : Performance · **Effort** : M · **Confiance** : cause confirmée par lecture ; durées Windows reprises du dépôt, non rejouées ; contre-relu le 27/12
- **Sprint** : 31 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Coût déclaré dans docs/user/mcp.md et cli.md. Correctif sur la branche fury/AUDIT-S31-S32 (commit 06ff2ead, « accélérer l'ouverture confinée sous Windows »), non fusionné au 7380c26c et non relu ici.
- **Preuve d'origine** : SnapshotFreshnessService.java:164-177 (capture complète), réutilisée 5 s seulement (:49). Mesure et cause dans la conception du change dire-la-fraicheur-du-snapshot-par-le-mcp : ConfinedFileOpener.verifyAncestorChain revalide chaque répertoire parent pour chaque fichier ; appelée deux fois par ouverture dans openAndVerifyWhileHeld. Linux (WSL 2) : 0,5 à 1,3 s.
- **Impact** : Sous Windows, l'appel peut dépasser le délai d'un client MCP ; le même coût est payé avant et après chaque indexation. La contre-relecture proposait Info, le coût étant déclaré ; il reste compté parce que la correction est décidée et non livrée.
- **Action** : Livrer le changement planifié, sans affaiblir le contrôle de confinement, puis refaire la mesure Windows.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DEP-03

**Depuis l'abandon de develop, la qualification Docker A→B de 90 min est un check exigé de chaque PR vers main, sans filtre de chemins, PR documentaires et Dependabot comprises : décision écrite dans le workflow, à réévaluer**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #751, borner-la-qualification-docker-aux-pr-concernees (archivé le 2026-11-19) ; PR #767 (AUD-DEP-08)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Moyenne · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-DEP-13 (10/10) : le login conservé reste couvert par la décision D4 (DOCKER_LOGIN_KEPT)
- **Preuve d'origine** : .github/workflows/release-promotion-gate.yml:20-23 `on: pull_request: branches: [main]` sans `paths` ; release-promotion-gate.yml:37 `timeout-minutes: 90` ; release-promotion-gate.yml:55-60 login Docker Hub puis :95-107 `./scripts/ci/qualify-docker-upgrade.ps1` sans `docker logout` ; scripts/quality/check-workflow-pins.py:126-131 `DOCKER_LOGIN_KEPT` exempte ce job (« Candidate A is real main ») ; .github/required-checks.json : ruleset « Release promotion gate (main only) » exige `Docker upgrade evidence gate` ; release-promotion-gate.yml:51-54 sans secrets (Dependabot, forks) les pulls restent anonymes, quota 429 observé le 2026-10-09
- **Impact** : Avant la suppression de `develop`, ce gate ne tournait que sur les PR de promotion ; il bloque maintenant chaque fusion pendant deux builds Maven et deux builds d'image. Les PR Dependabot (5 écosystèmes chaque lundi, sans les secrets Docker Hub sauf secrets Dependabot dédiés) tirent les images de base anonymement et peuvent tomber sur la limite de débit : check exigé instable. La fenêtre où le jeton Docker Hub reste sur disque pendant le code du dépôt (décision D4 d'AUD-DEP-13) s'étend de quelques promotions à toutes les PR internes.
- **Action** : Décider explicitement le nouveau périmètre : filtrer le déclenchement sur les chemins qui changent l'image ou la mise à niveau (docker/**, packaging, scripts/install/**, poms, minos-storage) avec un job `gate` toujours présent qui rend « non concerné » (même schéma qu'intellij-plugin.yml et plugin-gate.py), ou garder le gate pour les seules PR de release. Ajouter DOCKERHUB_USERNAME/TOKEN aux secrets Dependabot si le gate reste exigé sur ses PR. Réévaluer l'entrée DOCKER_LOGIN_KEPT maintenant que A = base de la PR, dont les FROM sont lisibles avant le login.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

## Faible

### AUD-SEC-01

**Le clone distant (JGit) est hors du périmètre de la décision sur les filtres Git : il applique les pilotes filter.* de la configuration de l'utilisateur au contenu d'un dépôt non fiable, et sa revalidation ouvre le dépôt sans passer par l'ouverture de confiance (règle 5)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #764, couvrir-le-clone-distant-par-l-ouverture-de-confiance (archivé) ; ADR SEC-0083 (Proposed)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteGitClient.java:25-35 (Git.cloneRepository()...setDirectory(destination)... checkout complet, aucun FilterCommandRegistry ni SystemReader isolé) ; minos-integration-git/src/main/java/com/minos/integration/git/JGitRemoteRepositoryMaterializer.java:282-286 (`try (Git git = Git.open(repositoryRoot.toFile()))` puis `git.status().call()`, appelé aux lignes 202 et 253, y compris sur un cache réutilisé) ; minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:323-339 (seuls les pilotes déclarés dans la config du dépôt sont redirigés vers PassThroughFilter) ; minos-integration-git/src/test/java/com/minos/integration/git/GitIntelligenceTrustTest.java:150 `aFilterOfTheUserConfigurationIsStillApplied` (choix assumé pour un dépôt local) ; rg 'SystemReader|GIT_CONFIG_NOSYSTEM' dans le code principal -> aucune occurrence
- **Impact** : Un dépôt distant ne peut choisir, par son .gitattributes, que des pilotes que l'utilisateur a lui-même installés (git-lfs par exemple), comme avec un git clone natif ; mais aucune décision écrite ne couvre le clone distant (Non-Goal du changement du 13/10), et validateCheckout ouvre le dépôt sans l'ouverture de confiance que la règle 5 du dépôt impose à tout appel JGit qui lit l'index d'un dépôt analysé. Avec git-lfs, un .lfsconfig du dépôt oriente des requêtes sortantes vers l'URL qu'il choisit.
- **Action** : Écrire la décision pour le clone distant (ADR SEC-*) : soit étendre D3 en l'assumant, soit neutraliser la config utilisateur et système au clone (SystemReader dédié, pilotes redirigés vers PassThroughFilter). Dans les deux cas, faire passer validateCheckout par l'ouverture de confiance de GitIntelligenceService et fixer le comportement retenu par un test (dépôt de fixture avec `* filter=x` et un ~/.gitconfig de test).
- **Vérification (25/12)** : Au 641f638a, aucun fichier de minos-integration-git n'est dans diff-names.txt (JGitRemoteGitClient, JGitRemoteRepositoryMaterializer, GitIntelligenceService inchangés). La fermeture tient.
- **Réserve** : Réserve du 23/12 inchangée : case 2.4 `[ ]` du changement archivé, mesure 73/80-19/26 non relue. Tests JUnit non rejoués (pas de build Maven ici).

### AUD-SEC-02

**minos-explorer journalise chaque requête refusée sans limitation ; en Docker, le journal json-file du conteneur n'a pas de rotation**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : réserve nouvelle : check-compose-limits n'exige qu'une taille avec unité
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 3 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-explorer/src/main/java/com/minos/explorer/ExplorerServer.java:195-197 (`log.accept("refused request: " + ...)` à chaque refus, avant toute réponse) ; minos-explorer/src/main/java/com/minos/explorer/ExplorerSession.java:84,89 (journal = stderr, l'URL à jeton y est écrite) ; docker/compose-mcp.connected.yaml:108-163 (service minos-explorer, aucune clé `logging:` ; rg 'logging|max-size' -> aucune occurrence) ; docs/user/docker-runtime.md:381-383 (jeton dans `docker compose logs` jusqu'à suppression du conteneur, limite documentée)
- **Impact** : N'importe quelle page web ouverte dans le navigateur de l'utilisateur peut émettre en boucle des requêtes vers 127.0.0.1:8765 (img, fetch no-cors) refusées sur Origin/Sec-Fetch-Site : chaque refus ajoute une ligne au journal json-file non borné du conteneur (remplissage disque lent, bruit masquant l'URL utile). (Le jeton visible dans `docker compose logs` est une limite déjà documentée, docs/user/docker-runtime.md:381-383 : elle n'est pas comptée ici.)
- **Action** : Agréger les refus (compteur par raison, une ligne par fenêtre de temps) et poser `logging: {driver: json-file, options: {max-size: 1m, max-file: '2'}}` sur minos-explorer (et pgAdmin).
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-SEC-03

**Une requête API de minos-explorer abandonnée au délai garde son créneau tant que la lecture sous-jacente ne rend pas la main : quatre lectures qui ignorent l'interruption rendent l'API indisponible (503 BUSY)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #762 (OpenSpec fiabiliser-la-surface-de-l-explorateur, archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 3 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-explorer/src/main/java/com/minos/explorer/ExplorerServer.java:268-280 (le sémaphore n'est relâché que dans le finally de la tâche) ; :286-289 (TimeoutException -> `pending.cancel(true)` puis réponse 503, sans libérer le créneau) ; :44-45 MAX_CONCURRENT_API_CALLS = 4
- **Impact** : Une lecture PostgreSQL ou un appel d'embeddings (recherche) qui ignore l'interruption occupe un créneau au-delà des 30 s ; après quatre cas, toutes les requêtes reçoivent BUSY. Exige le jeton : déni de service local, pas d'escalade. Une seule correction (vrai abandon de la tâche, ou coalescence des lectures) ferme aussi la part de AUD-PERF-03 qui cite les mêmes lignes.
- **Action** : Poser un statement_timeout / délai réseau inférieur au délai de requête sur les lectures appelées par l'explorateur, et exposer dans le journal le nombre de tâches orphelines ; test : un Calls qui ignore l'interruption ne doit pas bloquer indéfiniment la surface.
- **Vérification (25/12)** : ExplorerServer.java et ExplorerSession.java absents de diff-names.txt : identiques au 1b44da71. Seul app.js change côté explorateur, par une entrée de libellé (app.js:33).
- **Réserve** : Réserve antérieure maintenue (pas de statement_timeout sous le délai de requête). Aucun test HTTP rejoué.

### AUD-SEC-04

**ExplorerServer.segments annonce refuser les segments « . » et « .. » mais les accepte**

- **Statut au 27/12** : Fermé · **Changement** : PR #762 (OpenSpec fiabiliser-la-surface-de-l-explorateur, archivé)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 3 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-explorer/src/main/java/com/minos/explorer/ExplorerServer.java:310-320 (javadoc « an empty segment, a dot segment or a broken escape is refused » ; seuls segment vide et NUL sont refusés) ; garde actuelle : minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java:76-78 (nom ou UUID seulement) et SemanticCorpusQueryService.java:421-424 (stableKey borné, lu en base)
- **Impact** : Sans effet aujourd'hui (aucun segment n'atteint le système de fichiers) ; une future route qui mapperait un segment sur un chemin hériterait d'une garantie documentée mais absente.
- **Action** : Refuser `.` et `..` (et `%2F` décodé en `/`) dans segments() et ajouter le cas à ExplorerUnitsTest, ou corriger la javadoc.
- **Vérification (27/12)** : ExplorerServer.java:432-445 refuse « . », « .. », segment vide et NUL ; minos-explorer sans aucun changement depuis 641f638a2. Dans ProjectResolver, seule la mention de la commande est extraite en constante.

### AUD-SEC-05

**L'invariant « le motif de secret l'emporte sur toute liste » n'est pas appliqué aux variables héritées : il tient seulement par le contenu des listes statiques**

- **Statut au 27/12** : Fermé · **Changement** : PR #763 (OpenSpec refuser-un-nom-de-secret-herite-et-une-garde-illisible, archivé) ; ProviderProcessEnvironment retouché par AUD-TST-03 (règles des deux systèmes testées partout)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-runtime-local/src/main/java/com/minos/runtime/local/process/ProviderProcessEnvironment.java:178-181 (héritées filtrées par isSafeInheritedKey seul) ; :152-155 (applyForTrustedLauncher : idem avec TRUSTED_LAUNCHER_KEYS) ; :189-190 (isDeniedName appliqué aux seules variables déclarées) ; javadoc :130-132 « The pattern wins over every list » ; .claude/rules/securite.md point 3 (exclusion « même s'ils figurent dans une liste »)
- **Impact** : Ajouter demain une entrée héritée correspondant au motif (ex. une variable *_KEY_PATH ou *_TOKEN_FILE jugée inoffensive) la transmettrait au provider sans que le code ni un test ne la bloque.
- **Action** : Appliquer `!isDeniedName(key)` aussi dans les boucles héritées (ou un test qui parcourt les trois listes et échoue si une entrée correspond au motif). Le même test relève le plancher de branches de ProviderProcessEnvironment (AUD-TST-03).
- **Vérification (25/12)** : ProviderProcessEnvironment.java absent de diff-names.txt : `isDeniedName` reste appliqué aux héritées et aux déclarées comme au 1b44da71. La fermeture tient.
- **Réserve** : Tests JUnit non rejoués (pas de build Maven ici).

### AUD-SEC-11

**RemoteCloneBudget tolère maintenant la disparition de la racine du clone pendant la marche et rend 0 octet au lieu d'échouer**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (plancher de couverture du budget de clone), archivé le 2026-12-14
- **Historique** : Ouvert (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 10 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-integration-git/src/main/java/com/minos/integration/git/RemoteCloneBudget.java:77-83 (visitFileFailed compte l'entrée puis appelle tolerateVanishedEntry, :120-122, qui ne rejette que ce qui n'est pas une NoSuchFileException) ; la racine passe par le même visiteur ; sonde javac sur la classe du 535a5017 : racine supprimée -> TreeMetrics[bytes=0, files=0, directories=0, traversalEntries=1] sans exception (avant la PR #800, la même situation lançait) ; la justification écrite (:116-119, « un fichier de verrou ») ne couvre que les entrées ; RemoteCloneBudgetTest.java:21-64 appelle les méthodes du visiteur avec des exceptions fabriquées, aucun test n'exerce Files.walkFileTree ni la racine absente. Appelants : JGitRemoteGitClient.java:87 et :167, JGitRemoteRepositoryMaterializer.java:235, :279, :341.
- **Impact** : Aucun contournement atteignable constaté : une entrée disparue est comptée avant d'être tolérée, les contrôles décisifs (JGitRemoteGitClient.java:87 après Git.close() et checkout, JGitRemoteRepositoryMaterializer.java:235) mesurent un arbre stable, et une racine absente fait échouer validateCheckout ou readProperties juste après. La règle de sécurité 1 (fail-closed) est pourtant affaiblie sur un cas que la PR n'avait pas à couvrir.
- **Action** : Ne tolérer la NoSuchFileException que si le chemin n'est pas la racine (`!file.equals(destination)`) ; ajouter à RemoteCloneBudgetTest un cas racine absente (attendu : IOException) et un cas réel (répertoire dont un frère est supprimé pendant la marche).
- **Vérification (27/12)** : RemoteCloneBudget.java inchangé depuis 641f638a2 ; statut antérieur reconduit.
- **Réserve** : Réserve antérieure non réexaminée ; aucun test rejoué.

### AUD-SEC-12

**Le contenu « une seule classe » du test-jar n'est contrôlé ni par le garde ni par l'IT d'empaquetage**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #823, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : ARCH-0087 § 2.3 (« seule classe du test-jar ») et Don't (« y publier une autre classe ou une déclaration de service ») ; minos-application/pom.xml:58 seul `<include>com/minos/application/MinosApplicationTestAccess.class</include>` ; ApplicationTestAccessPackagingIT.java:28-41 vérifie la présence de la classe et l'absence de META-INF/services, pas l'absence d'autres classes ; check_application_test_jar_scope (check-module-boundaries.py:148-162) ne lit que <scope>. Mutation sur copie : includes élargi à `com/minos/application/**` -> garde rc=0 ; l'IT resterait vert (classe présente, aucun service).
- **Impact** : Un élargissement des includes publierait dans un jar consommé par 7 modules des doubles de test ou classes internes sans qu'aucun contrôle ne rougisse ; les deux premières lignes de défense (portée test, absence du fat jar) ne couvrent pas ce cas.
- **Action** : Dans l'IT, affirmer que la liste des entrées .class du test-jar est exactement [MinosApplicationTestAccess] ; ou faire lire par le garde la valeur de <includes> de minos-application/pom.xml.
- **Vérification (23/12)** : La fermeture tient : <include> du test-jar (minos-application/pom.xml:60) élargi à `com/minos/application/**` sur copie -> check-module-boundaries rc=1 (« it publishes …MinosApplicationTestAccess.class only (ADR 0042) »). Référence renommée : ARCH-0087 § 2 est archivé (docs/project/history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) ; la règle vit dans ARCH-0042 points 19 à 21 (docs/architecture/adr/ARCH-0042-racine-de-composition.md:106-108), citée par check-module-boundaries.py:150-205 (check_application_test_jar_scope :150, check_application_test_jar_content :169) et pom.xml:46.
- **Réserve** : Pas de Maven : l'IT d'empaquetage et le test-jar construit ne sont pas rejoués.

### AUD-SEC-16

**Les garde-fous d'agent de .claude/hooks se contournent par des écritures simples d'un push vers main et ne sont pas protégés contre leur propre désactivation**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #862 (garde-fous d'agent), fusionnée ; changement OpenSpec encore actif
- **Historique** : Ouvert (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 13 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/hooks/guard_bash.py:259 (`if words[0] == "git"` : comparaison exacte, alors que _shell.py:469 normalise le chemin en PowerShell) ; _shell.py:156 (WRAPPERS sans exec/nohup) ; guard_bash.py:33 (UNREAD_MARKS sans `{`). Rejoué sur copie /tmp (branche feat/x) : `/usr/bin/git push origin main`, `git push origin {main,x}`, `git push origin refs/heads/ma{in,}`, `G=git; $G push origin main`, `S=push; git $S origin main`, `exec git push origin main`, `nohup git push origin main`, `git -c alias.p=push p origin main`, `eval "git push origin main"` -> allow ; PowerShell : `Set-Alias g git; g push origin main` -> allow. En PowerShell `& $git push` et `git $sub origin main` sont déjà refusés/ask (test_guard_bash_hook.py:426-435) : asymétrie Bash/PowerShell. Même comportement sur 4f4cac81 (non introduit au 29/11). docs/developer/ai-configuration.md:37 ne nomme que `bash -c`, `cmd /c`, Start-Process, Invoke-Expression. Recoupé par un second vérificateur.
- **Impact** : Défense en profondeur seulement : le ruleset GitHub « Protect main » refuse le push serveur ; mais l'auto-description du garde (« refusé quand la destination ne peut être lue ») est plus forte que son comportement, et un agent peut atteindre un push vers main sans demande de confirmation locale.
- **Action** : Normaliser le programme git par son nom de fichier en Bash (comme _shell.py:469), traiter `{`/`}` dans une destination comme UNREAD_MARKS, demander confirmation quand le programme ou la sous-commande est une variable (parité avec PowerShell), ajouter exec/nohup à WRAPPERS, et lister dans ai-configuration.md `eval`, alias et `xargs` parmi les non-suivis ; ajouter les cas à test_guard_bash_hook.py.
- **Vérification (25/12)** : La fermeture tient : _shell.py et _common.py identiques à 1b44da71 ; guard_bash.py ne change qu'à :3-7 (docstring) et :280-296 (refspec `+`, #932). Rejoué au hook par événement JSON sur une branche feat/x : `/usr/bin/git push origin main`, `exec`/`nohup git push origin main`, `$G push`, accolades -> deny ; `git $S origin main`, `-c alias.p=push` -> ask. test_guard_bash_hook.py : 87 tests OK (2 sautés : chemins MSYS sous Windows, parseur pwsh absent).
- **Réserve** : Inchangées : `eval` et `Set-Alias g git; g push origin main` passent, déclarés non suivis (ai-configuration.md:52).

### AUD-SEC-18

**La confirmation sur `-c alias.*` / `core.hooksPath` se contourne par les formes équivalentes de la même ligne**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #868 (confirmation des écritures de configuration git), archivé le 2026-12-06
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/hooks/guard_bash.py:282-287 (CONFIG_ALWAYS lu seulement dans `-c`/`--config-env`). Rejoué à b64e8ff6 : `git -c alias.p=push p origin main` -> ask, mais `git config alias.p push && git p origin main`, `GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main` et `git config remote.origin.push refs/heads/feat/x:refs/heads/main && git push` -> allow. ai-configuration.md « Non suivis » nomme `GIT_CONFIG_*` et « les alias … déjà présents », pas l'écriture `git config` dans la même commande.
- **Impact** : La confirmation donne l'impression qu'un alias qui redirige un push est vu, alors que trois écritures voisines passent sans demande. Défense en profondeur seulement (ruleset « Protect main » côté serveur).
- **Action** : Soit demander confirmation pour `git config` (hors lecture) et pour `GIT_CONFIG_COUNT`/`GIT_CONFIG_PARAMETERS` en préfixe de commande, soit retirer l'ask sur `-c` et écrire dans la page que toute configuration est non suivie ; ajouter les trois cas à test_guard_bash_hook.py.
- **Vérification (25/12)** : La fermeture tient : rejoué au hook, `git config alias.p push && git p origin main`, `GIT_CONFIG_COUNT=1 … git p origin main` et `git config remote.origin.push …:refs/heads/main && git push` -> ask ; partie configuration de guard_bash.py inchangée (diff limité à :3-7 et :280-296).
- **Réserve** : Inchangées (limites déclarées).

### AUD-SEC-19

**Le garde de configuration git laisse passer `New-Item -Path Env:` et l'écriture `git config commit.gpgsign false`, que la page annonce couvertes ou que la forme `-c` refuse**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (valeurs fausses lues dans rebase --exec), archivé le 2026-12-14
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : _shell.py:582-585 (ITEM_WRITERS : le mot suivant `New-Item`/`Set-Item`/`Set-Content` doit être lui-même `env:GIT_CONFIG_…` selon GIT_CONFIG_VARIABLE, _shell.py:81) ; rejoué à bf4ecbb0 : `New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1` -> allow, alors que `Set-Item env:GIT_CONFIG_COUNT 1`, `si env:…`, `Set-Content env:…` -> ask. docs/developer/ai-configuration.md (puce « Configuration git par l'environnement ») écrit « `Set-Item`, `New-Item` ou `Set-Content` sur `env:` » sans réserver la forme `-Path Env: -Name`. | Second défaut du même ensemble : guard_bash.py:420 (deny seulement si `commit.gpgsign=false` figure dans les mots d'un commit/merge/rebase/cherry-pick/revert/pull) ; rejoué à bf4ecbb0 sur feat/x et main : `git config commit.gpgsign false && git commit -m x` et `git config --global commit.gpgsign false` -> allow, `git -c commit.gpgsign=false commit -m x` -> deny (test_guard_bash_hook.py:383). Le design de confirmer-les-ecritures-de-configuration-git (D1, D3) ne cite pas cette clé ; ai-configuration.md range l'écriture des autres clés parmi ce qui passe.
- **Impact** : Défense en profondeur seulement (ruleset « Protect main ») : c'est la forme idiomatique de New-Item sur le fournisseur Env:, et la promesse documentée est plus large que le comportement. Doit encore être suivi d'un `git p origin main` (alias déjà défini) pour atteindre main. Même classe de contournement que SEC-18 sur une autre garantie annoncée (« signature désactivée » refusée) : un agent désactive la signature par une écriture de configuration puis commite. Défense en profondeur ; la signature obligatoire se vérifie aussi côté serveur si le ruleset l'exige (non mesuré).
- **Action** : Lire aussi `-Name`/`-Path Env:` (mot `GIT_CONFIG_*` après `-Name`) pour New-Item, ajouter le cas à ENVIRONMENT_CONFIGURATION_POWERSHELL (test_guard_bash_hook.py:92) ; ou nommer `New-Item -Name` dans « Non suivis ». Ajouter `commit.gpgsign` (valeur false) à la liste jugée à l'écriture, ou écrire la limite dans « Non suivis » ; ajouter le cas aux tests.
- **Vérification (25/12)** : La fermeture tient : `New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1` (PowerShell) -> ask ; `git config commit.gpgsign false && git commit`, `git config --global commit.gpgsign false`, `git -c commit.gpgsign=false commit` -> deny ; suite 87 OK.
- **Réserve** : Inchangées : clé coupée dans --exec, `New-Item -Path Env:,C:\` et GIT_CONFIG_* dans --exec, non suivis et déclarés.

### AUD-SEC-20

**Les skills OpenSpec quittent le périmètre épinglé : générés par la CLI globale de chaque poste, de version non fixée et absente de supply-chain.md**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #903 (fixer-la-version-de-la-cli-openspec), archivé le 2026-12-16 (PR #904)
- **Historique** : Ouvert (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 18 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/settings.json:18-21 (openspec@ai-toolkit-registry retiré par #888 ; il était épinglé au commit f676fb29) ; .claude/rules/openspec.md:8 (« Outil : `openspec` 2.2.x ; skills installés sur le poste par la CLI (`openspec init --tools claude --scope global`) ») ; ai-configuration.md:15 (« ni le dépôt ni un plugin n'en livre de copie ») ; .claude/skills/ ne contient que minos-* ; `grep -n -i openspec docs/developer/supply-chain.md` : 0 ligne ; aucun workflow n'installe ni ne fixe la CLI (grep .github/ : seuls des gates de liens). Documentation OpenSpec (Context7, /fission-ai/openspec) : en portée global, les skills vont dans ~/.agents/skills et `openspec update` les réécrit à la version de la CLI installée ; `--scope project` les écrirait dans .claude/skills/.
- **Impact** : Le texte des skills openspec-* que l'agent charge (propose, apply, archive…) dépend désormais de la version de la CLI npm de chaque poste, et non plus d'un commit relu par PR. Deux postes peuvent appliquer des consignes différentes au même changement, et une montée de la CLI change ces consignes sans passer par le dépôt. Impact faible : ce sont des instructions texte, sans hook ni MCP, et la CLI était déjà un prérequis (validate, archive). Mais la règle 10 de securite.md (« pas de nouvelle dépendance sans raison écrite », plugins épinglés) ne couvre plus cette source de consignes.
- **Action** : Soit versionner les skills (`openspec init --scope project --tools claude`) pour que leurs montées passent par PR, soit ajouter à supply-chain.md une ligne « CLI OpenSpec » (paquet, version exacte de référence, procédure de montée liée à openspec-detailed-uml.md « Comparer au schéma officiel ») et écrire la version exacte dans .claude/rules/openspec.md:8.
- **Vérification (27/12)** : Version OpenSpec 2.4.x dans la règle -> check-agent-plugins rc=1.
- **Réserve** : 27/12 : inchangée. | Antérieure : Réserve allégée : seule demeure la limite déclarée (CLI globale du poste, version signalée par session_start.py sans blocage).

### AUD-SEC-21

**Le gel des versions datées d'un audit (guard_paths.py) laisse ajouter sans confirmation un fichier ou un sous-dossier dans un dossier daté existant, alors que la documentation ne libère que la création d'un nouveau dossier**

- **Statut au 27/12** : Fermé · **Changement** : PR #924 (sprint 19), changement archivé le 2026-12-23
- **Historique** : Ouvert (16/12) → Ouvert (19/12) → Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 19 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/hooks/guard_paths.py:64 (CREATED_FREELY couvre tout `docs/project/audits/<x>/versions/`) et :103 (`not (tree / relative).exists()` porte sur le FICHIER, pas sur le dossier daté). Rejoué au hook par événement JSON sur copie de a7b430d2 : `versions/2026-12-15/etat.md` (existant) -> ask ; `versions/2026-12-15/nouveau.md` et `versions/2026-12-15/sous/nouveau.md` -> aucune décision (passe), alors que .claude/rules/documentation.md:105-107 dit « un dossier daté ne se modifie plus » et ai-configuration.md:35 « un nouveau dossier se crée sans confirmation ». test_claude_hooks_worktree.py:131-136 ne teste que la réécriture d'un fichier existant. Effet de bord : `docs/project/audits/archive/versions/x.md` (nouveau) passait en ask avant #899 et passe maintenant (chemin théorique, aucun `archive/versions/` au HEAD ; un audit archivé `archive/<date>/versions/` reste en ask). Le `..` est normalisé par _common.locate (:57) : `versions/nouveau/../2026-12-15/etat.md` -> ask. Recoupé par un second vérificateur : .claude/hooks/guard_paths.py:64 CREATED_FREELY `^(docs/architecture/adr/|docs/project/audits/[^/]+/versions/)` et :102-103 `if CREATED_FREELY.match(relative) and not (tree / relative).exists(): continue` : le test porte sur le fichier, pas sur le dossier daté. Rejoué (événement Write) : `versions/2026-12-15/ajout.md` (dossier existant) → aucune décision (passe) ; `versions/2026-12-15/etat.md` → ask ; `versions/2026-12-16/etat.md` → passe. docs/developer/ai-configuration.md:35 « un nouveau dossier se crée sans confirmation » ; .claude/rules/documentation.md:105-107 « un dossier daté ne se modifie plus ».
- **Impact** : Défense en profondeur seulement (les écritures shell ne sont pas suivies, limite déclarée) : un agent peut compléter en silence l'état figé d'une vérification passée (par ex. ajouter un findings corrigé dans versions/2026-12-15/), ce que la règle et la page annoncent impossible sans confirmation. Pas de sur-refus constaté (README.md de versions/ et fichiers vivants de l'audit passent).
- **Action** : Juger l'existence du dossier daté et non du fichier : extraire `^docs/project/audits/[^/]+/versions/\d{4}-\d{2}-\d{2}/` et ne laisser passer que si ce dossier n'existe pas ; exclure `archive/` de CREATED_FREELY (`audits/(?!archive/)[^/]+/versions/`) ; ajouter à test_claude_hooks_worktree.py « nouveau fichier dans un dossier daté existant -> ask » et « nouveau fichier sous audits/archive/versions/ -> ask ».
- **Vérification (27/12)** : ASK_RULES et CREATED_FREELY de guard_paths.py non touchés par le delta ; test_claude_hooks_worktree rc=0.

### AUD-SEC-22

**`minos doctor` (texte) écrit le nom affiché du projet sans neutraliser les séquences de contrôle, comme `project` et `index-status`**

- **Statut au 27/12** : Fermé · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-cli/src/main/java/com/minos/cli/command/DoctorCommand.java:302-306 (renderResumableRunsText : `.append(offered.projectName())` brut) ; le nom vient de RegisteredProject.displayName (ProjectInspectionService.java:176), que ProjectRegistryLimits.requireName (minos-engine/.../registry/ProjectRegistryLimits.java:14-25) ne contrôle que pour NUL et la taille : ESC, BEL, CSI 8 bits, saut de ligne et override bidirectionnel passent. La règle existe pourtant : DegradedEntry.printable (minos-domain/.../DegradedEntry.java:37-52) remplace ces caractères avant tout affichage d'une valeur lue dans un fichier (CliCommandSupport.java:223-241). Même défaut, antérieur, dans ProjectCommand.java:195 (`name: `) et :218 (`projectName: `). DoctorCommandResumableRunsTest n'essaie qu'un nom `demo`.
- **Impact** : Un nom de projet qui contient une séquence de contrôle (nom de dossier par défaut, ProjectCommand.java:264, ou `--name`) est exécuté par le terminal ; un saut de ligne fabrique une ligne `verdict: READY` dans la sortie texte de doctor, que l'on lit pour décider. Le JSON n'est pas concerné (DeterministicJson échappe ces caractères). Exploitation locale, sur un nom choisi lors de l'inscription.
- **Action** : Passer projectName par DegradedEntry.printable dans renderResumableRunsText, ProjectCommand.renderProject et renderIndexStatus, ou refuser les caractères de contrôle dans ProjectRegistryLimits.requireName. Ajouter un cas de test avec un nom qui contient \u001b et \n.
- **Vérification (27/12)** : DoctorCommand.java:370 et ProjectCommand.java:181,194,217 passent par TerminalText ; les trois nouvelles commandes aussi (HotspotResultRenderer, ArchitectureCheckResultRenderer, ChangeImpactResultRenderer : TerminalText.lines).
- **Réserve** : Aucun gate n'impose TerminalText à une nouvelle commande (limite écrite dans SUIVI.md:517).

### AUD-SEC-23

**La règle des secrets d'`env:` de job ou de workflow juge le nom de la variable, pas le secret : `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une clé que ENV_ENTRY ne lit pas hérite du nom autorisé de la ligne précédente**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #945 (juger-le-secret-d-un-env-de-job), archivé le 2026-12-25
- **Historique** : Ouvert (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 23 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-workflow-pins.py:170 JOB_ENV_SECRET_ALLOWED = {DOCKERHUB_USERNAME}, :632 `if name not in JOB_ENV_SECRET_ALLOWED` (nom de l'entrée), :575-579 (une ligne qui ne correspond pas à ENV_ENTRY garde `entry_name` de l'entrée précédente) ; docstring :29-30 et docs/developer/supply-chain.md:305 promettent « ne référence de secret, hors DOCKERHUB_USERNAME ». Rejoué sur copie git-initialisée de 641f638a, workflow pull_request dont le job lance ./mvnw : `env: DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` -> check-workflow-pins rc=0 (et check-ci-wiring rc=0) ; après une ligne DOCKERHUB_USERNAME, `SONAR.TOKEN: …`, `"SONAR TOKEN": …`, clé complexe `? SONAR_TOKEN` / `: …`, clé échappée `"SONAR\u005FTOKEN"` et valeur multi-ligne `DOCKERHUB_USERNAME: >-` puis `${{ secrets.SONAR_TOKEN }}` -> 0 violation (find_secret_violations). Le correctif #937 (ENV_ENTRY :172 qui lit une clé entre guillemets) tue la forme `"SONAR_TOKEN":` (rc=0 au 1b44da71, refus au 641f638a ; mutant « ENV_ENTRY d'avant » -> 4 échecs) mais pas ces formes voisines. Préexistant (même résultat sur 1b44da71) ; absent de findings-23s.json.
- **Impact** : Défense en profondeur : un jeton remonté au niveau du job d'un workflow pull_request est donné à chaque étape, code de la PR compris, sans que le gate le voie si la ligne porte le nom autorisé ou suit une entrée autorisée ; la garantie écrite (aucun secret hors l'identifiant Docker Hub) est plus forte que la règle. Il faut une écriture délibérée, visible en revue ; les PR de forks ne reçoivent pas les secrets.
- **Action** : Juger la référence et non le nom : n'accepter au niveau job/workflow que `secrets.DOCKERHUB_USERNAME` (et sous ce nom) ; refuser toute ligne d'un `env:` qui n'est pas une entrée lisible (clé hors [A-Za-z0-9_-], `?`, échappement) au lieu de la rattacher à l'entrée précédente ; ajouter ces cas à test_check_workflow_pins.py (test_a_quoted_name_after_the_docker_hub_identifier_is_refused).
- **Vérification (27/12)** : Toutes les formes de la preuve rejouées par le gate complet sur un workflow pull_request (jeton sous le nom autorisé, clé à point, à espace, complexe, échappée, entre guillemets, valeur multi-ligne) -> refusées ; `secrets.DOCKERHUB_USERNAME` sous son nom -> accepté. Formes voisines refusées aussi : clé `env` entre guillemets, avec espace ou échappée, env en ligne, ancre, alias, fusion, job ou `jobs` entre guillemets ou en ligne, CRLF, BOM, U+2028, env de conteneur (find_unreadable_structure_violations complète la règle). Le mutant qui ignore le nom et celui qui ignore la référence sont tués. | check-workflow-pins.py réécrit (SHARED_ENV_ENTRY, SECRETS_CONTEXT, _shared_env_violations). Rejoué sur pr-ci.yml, env: de workflow : `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` -> rc=1 ; `secrets["SONAR_TOKEN"]` -> rc=1 ; clé illisible `"A B"` -> rc=1 ; copie saine rc=0 ; auto-test 162 tests OK.
- **Réserve** : Un déclencheur écrit en clé complexe sous `on:` n'est pas reconnu (acceptation par GitHub non vérifiée) ; un secret référencé dans `container` ou `outputs` d'un job est hors de la règle écrite, qui porte sur `env:` ; les secrets passés à un workflow réutilisable sont une limite déclarée au suivi.

### AUD-SEC-24

**Le texte des commits (sujet, auteur) échappe au budget de ressources de l'analyse Git : un dépôt non fiable peut épuiser le tas**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité, Performance · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 34 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:164 (le sujet de chaque commit retenu est gardé entier, jusqu'à maxCommits) ; ActivityBudget (:517 et suivantes) borne diff, fichiers, zones et chemins, pas le texte ; MinosMcpTools.execute ne contrôle le plafond de 8 Mio qu'après le rendu complet. Mesure isolée sur copie, avec JGit 5.13.5 au lieu de 7.8.1 : épuisement du tas à 1 Gio. Tas Docker par défaut : 35 % de 3 Gio (docker/compose-mcp.prod.yaml).
- **Impact** : Déni de service local quand on analyse un dépôt non fiable : la requête échoue par une erreur de JVM au lieu du refus de budget annoncé. La faiblesse est antérieure pour la CLI et l'API ; minos_git_activity l'expose désormais dans un processus de longue durée. docs/developer/multi-repo-git.md:130-141 présente ActivityBudget comme la frontière de ressources sans signaler ce trou. Le comportement du serveur après l'erreur n'a pas été observé.
- **Action** : Couper le sujet (et le nom d'auteur) à une longueur fixe dès la lecture du commit, ajouter un budget total de texte à ActivityBudget avec une limitation déclarée, libérer le corps des commits parcourus ; test avec un sujet au-delà de la borne.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-SEC-25

**originRemote ne rend pas null pour toute valeur qui n'est pas un remote réseau reconnu, contrairement à la spec analyse-git**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 31 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : SPR-31, changement « rendre-seulement-un-remote-reconnu ». Correctif sur la branche fury/AUDIT-S31-S32 (commits efcb612a et e47aef2a), non fusionné au 7380c26c et non relu ici.
- **Preuve d'origine** : minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:65-66 et :445-464 (forme SCP trop large, schémas non énumérés) ; rejoué sur les classes compilées. openspec/specs/analyse-git/spec.md, exigence « Le remote rendu ne contient ni identifiant ni chemin local ».
- **Impact** : Fuite limitée à un remote atypique ou mal saisi, mais la règle « aucun chemin absolu » du MCP et la spec ne tiennent pas. Code antérieur au delta ; la sortie vers le modèle connecté est nouvelle.
- **Action** : N'admettre que des schémas réseau énumérés et une forme SCP stricte (hôte valide, reste sans « @ » ni « : » initial, schémas connus exclus de l'hôte) ; sinon null. Ajouter ces formes aux tests.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-SEC-26

**LocalSourceReader borne les octets d'une source mais pas le nombre de lignes : un fichier de 16 Mio de lignes vides retient environ 450 Mio**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité, Performance · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 34 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-application/src/main/java/com/minos/context/LocalSourceReader.java:31 (plafond de 16 Mio), :214-224 (un objet String par ligne, puis List.copyOf). Mesure sur la classe réelle, plage rendue de 256 tokens : 16 777 216 lignes, OutOfMemoryError à -Xmx512m, 450 Mio retenus à -Xmx1g et -Xmx2g.
- **Impact** : Le coût mémoire atteint environ 28 fois la taille du fichier, même pour une plage courte. Le fichier doit porter un symbole du snapshot actif. Lecture antérieure au delta (minos_search_code avec source), désormais appelable directement par minos_source ; des appels simultanés s'additionnent.
- **Action** : Plafonner le nombre de lignes avec le même refus fixe, ou garder le texte et un index des débuts de ligne ; test à la borne.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-SEC-27

**Le registre qui prouve l'accord du propriétaire (`.git/fury/<campagne>.json`) n'est pas protégé par guard_paths.py contre les outils d'édition ; la documentation ne déclare que la voie du shell**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (rejoué) ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/hooks/_campaign.py:1-10 et record_of/confirmed_files : ce fichier est la seule preuve de l'accord. .claude/hooks/guard_paths.py : ni DENY_PREFIXES ni ASK_RULES ne couvrent `.git/`. Rejoué sur un dépôt jetable : le hook ne dit rien pour une écriture par outil sur ce registre ; quand le registre et le manifeste nomment un ADR, sa modification passe sans demande, alors qu'elle demande confirmation sans eux. docs/developer/ai-configuration.md:66 ne déclare comme limite qu'« une commande shell qui écrirait ce fichier ». Réfutation tentée : Claude Code protège lui-même `.git` (doc officielle permission-modes) : demande en mode default et acceptEdits, refus en dontAsk, classifieur en auto, écriture permise en bypassPermissions. Le garde du dépôt n'ajoute donc rien là où la plateforme ne demande pas.
- **Impact** : L'accord exigé par f86feafa peut être remplacé par une écriture de l'agent dans les modes auto et bypassPermissions. Portée limitée aux ADR listés, dans l'arbre de la campagne ; la revue de PR voit toujours le changement.
- **Action** : Demander confirmation dans guard_paths.py pour toute écriture par outil sous `.git/`, sans tenir compte de la casse ; ajouter le cas à CampaignTest ; compléter la limite de ai-configuration.md:66.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-SEC-28

**Les six règles `ask` de `git tag` ne couvrent que les formes courtes : hors mode default, d'autres créations de tag passent sans confirmation**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé (rejoué) ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/settings.json (section ask), commit ba9413c7 : la règle unique qui couvrait toute commande `git tag` est remplacée par six motifs de forme courte ; les formes équivalentes de git ne sont plus en `ask` (motifs comparés à 641f638a2). guard_bash.py refuse toujours la suppression et le déplacement d'un tag vX.Y.Z. Aucun auto-test ne lit ces règles. Aucune règle `allow` ne couvre `git tag` : le mode default demande toujours.
- **Impact** : En mode auto ou bypassPermissions, ou avec une règle allow personnelle large, un tag de release se crée localement sans confirmation, contre le principe « tag à la demande » (ai-configuration.md, Principes). Le tag reste local : aucun workflow ne démarre sur un push de tag.
- **Action** : Juger `git tag` dans guard_bash.py : lecture (sans argument, -l/--list, -n, --contains, --merged, --points-at, --sort, -v) acceptée, tout le reste en confirmation ; ou garder `git tag*` en ask. Couvrir par test_guard_bash_hook.py et aligner ai-configuration.md:82.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-QUA-03

**Le contrat v1 de l'explorateur mélange constantes françaises (PRETE, PERIMEE, IDENTIQUE, SOURCE_INTROUVABLE) et anglaises (READY, STALE, INDEX_NOT_READY), et ses messages mêlent les deux langues**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #781, changement OpenSpec trancher-la-langue-du-contrat-de-l-explorateur (archivé 2026-11-19), ADR ARCH-0086
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 8 · **Dépend de** : AUD-TST-02 · **Débloque** : aucun
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/semantic/SemanticProjectionService.java:177 (`enum State { ABSENTE, PRETE, PERIMEE, ECHOUEE }`) puis :180-183 (`Refusal { INDEX_NOT_READY, NO_DOCUMENT_OF_THE_SELECTED_KINDS, MEMORY_BUDGET_EXCEEDED ...`) ; SemanticCorpusQueryService.java:456 (`enum Divergence { IDENTIQUE, DIFFERENTE, SOURCE_INTROUVABLE, NON_COMPARABLE }`) ; SemanticIndexService.java:266 (`enum State { DISABLED, NO_ACTIVE_SNAPSHOT, MISSING, STALE, READY }`) ; sérialisés tels quels par minos-explorer/.../ExplorerApi.java:192 et :298, repris par minos-api/.../SemanticExplorationApi.java et minos-cli/.../SemanticProjectionCommand.java ; messages : ExplorerServer.java:58-62 (page de refus en français) contre :269 et :289 (« too many requests at once; retry ») affichés tels quels par l'interface française (app.js:99 et :124).
- **Impact** : Ces noms sont figés dans un contrat versionné (ExplorerContract v1) et dans l'API Java publique. Les renommer après adoption impose une v2. Les clients doivent connaître deux conventions, et l'interface affiche des phrases anglaises au milieu d'un texte français.
- **Action** : Avant que le contrat v1 ne soit consommé ailleurs, choisir l'anglais pour les constantes (comme le reste du domaine) : READY/STALE/ABSENT/FAILED, IDENTICAL/DIFFERENT/SOURCE_MISSING/NOT_COMPARABLE. Garder les libellés français dans app.js, qui les traduit déjà via des tables. Faire porter aux erreurs de l'API un `code` stable que l'interface traduit, au lieu d'afficher `message`.
- **Vérification (25/12)** : app.js ne change que par l'ajout de `SEMANTIC_INDEX_DOCUMENTS_STALE` dans STALE_CAUSES (app.js:33). Le code ajouté est anglais, comme les deux autres (SemanticIndexService.java:113), et son libellé est français. ExplorerContractValuesTest et SemanticProjectionService sont inchangés.
- **Réserve** : Mêmes réserves : contrat v1 bilingue jusqu'à une v2. Tests de contrat Java non rejoués.

### AUD-QUA-04

**La CLI recopie champ à champ, dans des records miroirs identiques, des vues que minos-application expose déjà et qu'elle importe**

- **Statut au 27/12** : Fermé · **Changement** : PR #780, changement OpenSpec supprimer-les-vues-miroirs-de-la-cli (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-QUA-12 (10/10) relevait déjà les records miroirs comme source principale de duplication
- **Preuve d'origine** : minos-cli/src/main/java/com/minos/cli/operations/RemoteIndexOperations.java:47-73 (`record ArtifactEvidence(` : 12 champs et 10 contrôles identiques à) minos-application/src/main/java/com/minos/application/remote/ArtifactEvidenceSummary.java:10-36 ; RemoteIndexOperations.java:24-45 (`RemoteMaterializationView`) contre RemoteMaterializationSummary ; conversion : minos-cli/.../LocalRemoteIndexOperations.java:4,7,55,60 (importe les deux Summary et les recopie) ; même couple IndexPlanSummary / IndexPlanView dans LocalAutonomousIndexOperations.java:7,93. Détecteur de duplication (fenêtres de 10 lignes normalisées) : ces couples sont parmi les premiers de la liste.
- **Impact** : Chaque champ ajouté à une preuve d'artefact ou au plan d'indexation doit l'être à trois endroits (record application, record CLI, conversion). En cas d'oubli, la donnée disparaît en silence de la sortie CLI, sans erreur de compilation si le champ est facultatif.
- **Action** : Faire exposer directement les Summary de minos-application par les interfaces *Operations de la CLI (la CLI en dépend déjà, 29 fichiers importent com.minos.application). Si la séparation est voulue pour les doubles de test, la documenter dans la Javadoc et ajouter un test qui compare les composantes des records (réflexion sur getRecordComponents).
- **Vérification (27/12)** : Les nouvelles commandes lisent les records de minos-application ; le rendu Git est passé de la CLI à GitActivityRenderer, partagé avec le MCP.

### AUD-QUA-05

**Garde des autorisations trop larges du bac à sable Windows : une variable d'environnement non analysable est ignorée, et le contrôle s'ouvre au lieu de refuser**

- **Statut au 27/12** : Fermé · **Changement** : PR #763 (OpenSpec refuser-un-nom-de-secret-herite-et-une-garde-illisible, archivé)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité, Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WindowsAppContainerWorkerSandboxBackend.java:763-773 : `try { if (Path.of(raw).toAbsolutePath().normalize().startsWith(directory)) return true; } catch (RuntimeException ignored) { // An unparseable broad location cannot be compared and constrains nothing. }` puis `return false` (autorisation jugée non trop large).
- **Impact** : Si une des variables OVER_BROAD_GRANT_KEYS du processus MINOS (profil, SystemRoot…) n'est pas analysable comme chemin, la protection qu'elle porte disparaît et l'autorisation est accordée. Le risque est faible : il faut déjà agir sur l'environnement de MINOS. Mais c'est contraire à la règle 1 du dépôt (« un contrôle qui ne peut pas être fait échoue »), et le catch large masquerait aussi un bogue.
- **Action** : Ne capturer que InvalidPathException, et considérer dans ce cas l'autorisation comme trop large (return true) ou refuser le plan, avec un test unitaire. Transmettre à l'axe Sécurité pour arbitrage.
- **Vérification (25/12)** : WindowsAppContainerWorkerSandboxBackend.java absent de diff-names.txt. La garde reste fermée.
- **Réserve** : Tests Java non rejoués (pas de Maven, pas de Windows).

### AUD-QUA-08

**java-api.md promet un remplaçant de retentionService() que la façade n'offre pas à la demande**

- **Statut au 27/12** : Fermé · **Changement** : PR #821, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/user/java-api.md:359 (`retentionService()` -> « `new LocalProjectOperations(application)` (rétention des snapshots) ») ; LocalProjectOperations expose addProject, listProjects, inventory, inspectProject, inspection, statusInspection, importScip (lignes 63-100) : la rétention n'y est appelée qu'après un import (LocalProjectOperations.java:59, :142) ; aucune méthode publique ne compacte à la demande.
- **Impact** : Un hôte qui appelait retentionService().xxx() directement n'a pas de remplaçant documenté fonctionnel ; la rupture est annoncée mais son remède est inexact pour ce cas.
- **Action** : Écrire « aucun remplaçant à la demande ; la rétention suit l'indexation et l'import » ou exposer une opération de rétention dans la façade.
- **Vérification (23/12)** : La fermeture tient : docs/user/java-api.md:359 dit toujours « aucun remplaçant à la demande … ». Dans java-api.md, le diff ne change que les liens d'ADR (:350, :365, :380 ARCH-0087 → ARCH-0042 ; :434 ; :456).

### AUD-QUA-09

**java-api.md:372 promet comme remplaçant une méthode que la façade n'expose plus publiquement (projectIndexing(executorDecorator))**

- **Statut au 27/12** : Fermé · **Changement** : PR #834, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/user/java-api.md:372 : `ProjectIndexingUseCase.of(MinosApplication, UnaryOperator<IndexerExecutor>)` -> `application.projectIndexing(executorDecorator)` ; MinosApplication.java:371 : cette méthode est package-private depuis PR #823 (javap -p : non publique) ; le relais public n'existe que dans le test-jar (MinosApplicationTestAccess.java:87-89). La ligne :358 a été corrigée, pas :372 ; release-notes/unreleased.md:28-37 n'en parle pas. La spécification archivée (spec.md, exigence « La table de rupture de la façade ne promet aucun remplaçant absent ») ne vise que la table des accesseurs retirés. Recoupé par un second vérificateur.
- **Impact** : Un hôte qui décorait les exécuteurs par la fabrique statique retirée (publique en 1.2.0) est renvoyé vers une méthode qui ne compile pas ; il n'existe pas de remplaçant public. Le suivi dit que la méthode est « absente de v1.3.0 » : la table de rupture de la même version l'annonce pourtant.
- **Action** : Écrire à :372 « aucun remplaçant public ; la décoration des exécuteurs est réservée aux tests (MinosApplicationTestAccess) », ou supprimer la ligne ; ajouter une phrase aux notes de version non publiées ; étendre la règle de la spécification à toutes les tables de rupture de java-api.md. Non couvert par un constat de findings-25.json.
- **Vérification (27/12)** : docs/user/java-api.md:372 dit toujours « aucun remplaçant public ».

### AUD-QUA-10

**STATUS.md:19 et ROADMAP.md:23 écrivent « 154 cas » pour l'auto-test du garde de frontières ; le décompte réel est 332**

- **Statut au 27/12** : Fermé · **Changement** : PR #834, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/governance/STATUS.md:19, ROADMAP.md:23 ; `python3 scripts/architecture/test_check_module_boundaries*.py` au 4f4cac81 : 77+86+50+38+81 = 332 cas (335 avec `test_gate_runner.py`), contre 69+86+44+38+77 = 314 à 75e10c68 : « 154 » était déjà faux avant le sprint 11, que SUIVI.md:174 range « hors périmètre, pour `/minos:docs-sync` ». Recoupé par un second vérificateur.
- **Impact** : Les documents courants donnent à moitié le nombre réel de cas ; le gate `check-current-docs.py` ne lit pas ce nombre.
- **Action** : Retirer le nombre (« testée règle par règle ») ou le lire d'une source ; passer `/minos:docs-sync` comme le suivi l'annonce.
- **Vérification (25/12)** : Aucun « 154 cas » dans docs/project/governance, docs/developer, docs/user, README.md ni AGENTS.md (grep vide). STATUS.md ne change que par la section « Refus nommés et version des documents sémantiques (2026-12-24) » (:185-192).

### AUD-QUA-13

**La documentation courante cite encore la fabrique retirée `ProjectIndexingUseCase.viaWsl`**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #860 (docs, alignement après le sprint 12), fusionnée ; changement OpenSpec encore actif
- **Historique** : Ouvert (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 13 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/java-indexing-via-wsl.md:19 « `ProjectIndexingUseCase.viaWsl` construit le cas d'usage d'indexation habituel… » ; docs/architecture/diagrams/capacites/indexation-java-via-wsl.md:46 (nœud du diagramme) et :95 ; aucune méthode `viaWsl` ne subsiste dans minos-application (grep : seul IndexCommand.java:92,246,265 pour l'option CLI) ; docs/user/java-api.md:373 donne le remplaçant `application.projectIndexingViaWsl(distribution)` (MinosApplication.java:386) ; fabriques retirées par 76afac5ed (18/11, d'après SUIVI.md:199). check-current-docs.py et check-capability-dossiers.py rc=0 : aucun gate ne lit ces noms.
- **Impact** : Deux documents courants (guide développeur et dossier de capacité) renvoient à une API qui n'existe plus ; un lecteur qui la cherche ne la trouve pas. Même famille que AUD-QUA-08/-09 (remplaçants périmés), sans constat existant pour ces deux fichiers (findings-27.json ne cite java-indexing-via-wsl.md que dans AUD-TST-11).
- **Action** : Remplacer par `MinosApplication.projectIndexingViaWsl(distribution)` dans java-indexing-via-wsl.md:19 et indexation-java-via-wsl.md:46,95 ; ajouter ces fichiers à la commande de clôture de l'exigence « La table de rupture… » ou à un grep des noms de fabriques retirées.
- **Vérification (27/12)** : `viaWsl` ne subsiste dans docs/user, docs/developer et docs/architecture que dans la table des remplacements (java-api.md:373) et une exigence du dossier frontieres-de-modules (:426).
- **Réserve** : 27/12 : Inchangée. | Antérieure : Réserves (1) à (3) inchangées.

### AUD-QUA-14

**Le suivi du sprint 12 ne nomme pas le onzième changement archivé le 2026-11-28, `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres`**

- **Statut au 27/12** : Fermé · **Changement** : PR #860 (docs), fusionnée ; changement OpenSpec encore actif
- **Historique** : Ouvert (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 13 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : openspec/changes/archive/2026-11-28-* : 11 répertoires ; SUIVI.md:191-243 en nomme 10 (cinq du sprint + cinq suites d'AUD-ARC-17). `grep viser-le-bon-auto-test` dans docs/ : aucune occurrence. Ce changement porte 19 exigences MODIFIED de frontieres-de-modules (proposal.md : 28 puces WHEN réorientées vers l'auto-test qui porte le cas, « PR 840 » citée pour le fichier test_check_module_boundaries_facade.py) alors que SUIVI.md:212 affirme « Une seule exigence `MODIFIED` » pour le sprint et que l'en-tête dit « PR #831 à #838 ». Le sprint 12 compte aussi PR #839 à #841 non couvertes par le suivi.
- **Impact** : Le suivi est la mémoire du changement : un changement fusionné et archivé, hors constat, n'y figure pas ; l'affirmation « une seule exigence MODIFIED » est vraie du seul périmètre des huit constats. Aucun risque produit.
- **Action** : Ajouter une ligne « changement hors constat » au suivi (PR, objet, 19 exigences MODIFIED) et dire que l'inventaire « exigences MODIFIED » ne vaut que pour les constats du sprint.
- **Vérification (02/12)** : SUIVI.md nomme `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` (PR #844, archivé par la PR #848) dans le paragraphe « Hors constat » du sprint 12 et dans la table des PR #839 à #852 (le nom apparaît deux fois). Preuve : SUIVI.md nomme `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` (PR #844, archivé par la PR #848) dans le paragraphe « Hors constat » du sprint 12 et dans la table des PR #839 à #852 (le nom apparaît deux fois). openspec/changes/archive contient 11 répertoires `2026-11-28-*` : les 10 changements du sprint 12 (5 des constats + 5 suites d'AUD-ARC-17) et celui-ci ; les 11 noms sont présents dans SUIVI.md (compte de `grep -c` : 1 chacun, 2 pour `lire-les-methodes-generiques…` et `viser-le-bon-auto-test…`). Le changement porte 19 exigences `MODIFIED` et aucune `ADDED` (specs/frontieres-de-modules/spec.md), ce que dit le suivi. L'affirmation « une seule exigence MODIFIED parmi les cinq changements des constats ; les sept autres sont ADDED » est exacte : comptage des blocs `### Requirement` par section = 1 MODIFIED (aligner-la-documentation…-sprint-11, « La table de rupture de la façade ne promet aucun remplaçant absent ») et 7 ADDED (1+1+1+1+3) ; les cinq suites comptent 12 ADDED et 1 MODIFIED (`tenir-les-champs-et-types-imbriques…`), comme le suivi l'écrit (« 12 exigences ajoutées et l'exigence modifiée »).
- **Réserve** : Les numéros de PR (#839 à #852, #859 à #862) n'ont pas pu être vérifiés : `gh` n'a pas accès au dépôt dans cette session et il n'y a pas de .git dans l'extraction ; seuls les noms de répertoires d'archive et le contenu des specs sont prouvés. L'objet de chaque PR de la table #839-#852 n'est pas relu contre le journal git.

### AUD-QUA-15

**Le suivi du sprint 13 est périmé : il décrit des changements « spécifiés » ou « implémentés en local, sans PR » alors que leur code est dans main**

- **Statut au 27/12** : Fermé · **Changement** : blocs « État au » du 24 et du 25/12 du suivi
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/audits/2026-11-15/SUIVI.md:267 (titre : « spécifié le 2026-12-01 ; documentation implémentée en local, deux changements à implémenter »), :274-275 (AUD-QUA-13/14 « Implémenté en local, sans PR »), :273 et :276 (AUD-ARC-19 et AUD-SEC-16 « Spécifié »), :284 (« Restes » : branche docs/aligner-la-documentation-apres-le-sprint-12, commit et PR à faire ; `lire-l-en-tete-…` et `fermer-les-contournements-…` « spécifiés, à implémenter »), :288-295 (« Décisions en attente » SEC-16 : programme variable jugé comme git, enveloppes, capacité, dépôt public) et :297 (tâche manuelle « Confirmer l'entrée des fichiers du vérificateur dans la PR documentaire »). Contradictions avec le dépôt au b64e8ff6 : openspec/changes/aligner-la-documentation-courante-apres-le-sprint-12/tasks.md 13/13 `[x]`, `lire-l-en-tete-et-les-throws-de-la-facade-dans-a11/tasks.md` 10/10 `[x]`, `fermer-les-contournements-des-garde-fous-d-agent/tasks.md` 19 `[x]` et 2 `[ ]` (5.3 manuelle, 7.4 CI Linux) ; scripts/architecture/module_boundary_facade.py contient `facade_declaration`, `minos_application_engine_declaration`, `minos_application_engine_throws` (absents de b635b9bd) et 65 auto-tests passent sur copie ; guard_bash.py, _shell.py, _common.py et guard_paths.py sont modifiés avec leurs auto-tests (PR #860 à #862 fusionnées selon le journal git du brief) ; ETAT-2026-11-29.md, README.md, findings.*, sprints* du dossier sont versionnés ; les décisions « en attente » sont des exigences de la spécification `garde-fous-d-agent` déjà implémentées (ex. « Un programme variable suivi de `push` est jugé comme `git push` »). Le suivi ne nomme pas la tâche 7.4 (job `invariants` sous Linux) parmi les restes ; et docs/project/audits/README.md:9 dit « le sprint 13 traite les quatre constats ouverts, non revérifié » sans dire qu'il est fusionné.
- **Impact** : Le suivi, qui est la source que lit le mainteneur, annonce à tort du travail à faire et masque les deux restes réels (5.3 et 7.4, plus l'archivage des trois changements, la décision ARCH-0087 et la création du dossier `garde-fous-d-agent.md`). Une session qui suit le suivi risquerait de réimplémenter ou de rouvrir une PR documentaire déjà fusionnée.
- **Action** : Réécrire la section Sprint 13 et son titre : statut « fusionné » avec les PR #860, #861, #862, tâches restantes 5.3 et 7.4, archivage (+ ligne de traçabilité dans frontieres-de-modules.md, dossier garde-fous-d-agent.md), décision ARCH-0087 ; retirer ou trancher le tableau « Décisions en attente » ; ajouter une entrée « État au 2026-12-02 » en tête de fichier.
- **Vérification (25/12)** : La fermeture tient et la réserve du 23/12 est levée : SUIVI.md:5-11 porte « État au 2026-12-25 » et « État au 2026-12-24 » (le bloc le plus récent n'est plus celui du 16/12), et SUIVI.md:521-543 décrit le sprint 21 « archivé le 2026-12-24 » avec ses quatre changements, tous sous openspec/changes/archive/2026-12-24-*. Les tableaux SPR-19/SPR-20 (« Intégré localement ») sont désormais expliqués par docs/project/sprints/README.md:14-22, qui renvoie au suivi pour la fusion.

### AUD-QUA-16

**STATUS.md et ROADMAP.md écrivent « Temurin 25 » pour le Dockerfile MCP local, qui part de Temurin 21 ; aucun gate ne lie ces phrases au Dockerfile**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #866 (règle 15 de check-toolchain-baseline), archivé le 2026-12-06
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/governance/STATUS.md:324 « le Dockerfile MCP local utilise lui aussi une base Temurin 25 JRE par digest immuable » et docs/project/governance/ROADMAP.md:136 « Docker MCP local : base Temurin 25 JRE désormais épinglée par digest » ; docker/Dockerfile.mcp:12 et :22 `eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:…` / `…-jre-noble@sha256:…` (Dockerfile.mcp.release:26,37,73 identiques) ; STATUS.md:38 dit lui-même « les deux images partent d'`eclipse-temurin:21` ». `scripts/docs/check-current-docs.py` et `check-toolchain-baseline.py` rendent rc=0 sur copie : la contradiction passe les gates. Le suivi la relève (SUIVI.md:299, « Restes hors constat ») mais findings.json ne la porte pas (AUD-DEP-04 et AUD-DEP-12 ne la citent pas).
- **Impact** : Une base d'image fausse (25 au lieu de 21) dans les documents d'état qui font foi ; elle contredit la baseline Java 21 (GEN-0077) et la ligne 38 du même fichier.
- **Action** : Remplacer « Temurin 25 » par « Temurin 21 » aux deux endroits (ou retirer le numéro) ; ajouter à check-toolchain-baseline.py une règle qui rejette un numéro de Temurin différent de la baseline dans STATUS/ROADMAP.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). check-toolchain-baseline rc=0 (gradle 9.9.4, java 21, 50 lieux).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-QUA-17

**Aucune note de version pour 1.1.0, 1.2.0 et 1.3.0 ; le README renvoie encore à 1.0.1 comme seule note de version**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #866 (notes de version 1.1.0 à 1.3.0), archivé le 2026-12-06
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : M · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/user/release-notes/ ne contient que 1.0.0.md, 1.0.1.md et unreleased.md ; README.md:39 et :194 ne pointent que vers release-notes/1.0.1.md alors que README.md:15 et :37 déclarent 1.3.0 publiée et STATUS.md:246-261 la détaille ; unreleased.md:1-3 « prochaine version (non publiée) … rejoignent le fichier `<version>.md` de la prochaine release » est exact seulement pour la 1.4.0 (la 1.3.0 est publiée) ; scripts/docs/check-current-docs.py:21 ne cite que `RELEASE_101`.
- **Impact** : Un utilisateur qui lit la documentation ne trouve ni les ruptures de la 1.2.0/1.3.0 (par exemple « Signature 1.2.0 → 1.3.0 » de docs/user/java-api.md:411,434,447) ni la liste de ce que la 1.3.0 contient hors STATUS.md.
- **Action** : Écrire 1.3.0.md (et 1.1.0.md, 1.2.0.md ou une phrase qui assume leur absence) à partir de STATUS.md et de la table de rupture de java-api.md, et mettre à jour les liens du README.
- **Vérification (25/12)** : docs/user/release-notes/ contient 1.0.0 à 1.3.0 et unreleased.md ; README.md identique au 1b44da71. unreleased.md:5-27 ajoute le schéma PostgreSQL 7, le format local 3 et les refus nommés ; les messages cités existent dans le code (PostgresSchemaMigrator.java:62 « schema is newer », :83 « schema migration to version », FileHostedControlPlaneStore.java:191 « altered hosted audit chain », ActiveSnapshotRepository.java:130 « (active.pointer) », SemanticIndexService.java:111 SEMANTIC_INDEX_DOCUMENTS_STALE, applyV7 :181-186).
- **Réserve** : Inchangée (aucun gate sur les notes de version).

### AUD-QUA-18

**Le suivi et l'index des audits décrivent un état antérieur au 2026-12-06 : `audits/README.md:9` (sprint 13 « à archiver », sprint 14 « spécifié ») et `SUIVI.md:337` (trois inexactitudes de java-api.md dites non corrigées, corrigées au HEAD)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #881 (suivi et index des audits), archivé le 2026-12-12
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/audits/README.md:9 : « Les sprints 1 à 12 sont fusionnés et leurs changements archivés (2026-11-28) ; le sprint 13 est fusionné (PR #860 à #862), ses changements restent à archiver … 7 constats à traiter … spécifiés par le sprint 14 » ; SUIVI.md:7 : « Les quatorze sprints sont fusionnés et archivés » ; `ls openspec/changes` : seul `archive/` ; 7 répertoires archive/2026-12-06-*. docs/project/audits/2026-11-15/README.md:3 : bannière « État au 02/12/2026 » seule. | Second défaut du même ensemble : docs/project/audits/2026-11-15/SUIVI.md:337 : « Trois inexactitudes relevées dans `docs/user/java-api.md` ne sont pas corrigées : la colonne « Ancien package » … ; `providerCatalog()` et `scipArtifactImporter()` ne sont pas publics en 1.2.0 ; la section NEXUS décrit `MinosApplication.knowledgeExport()` » ; docs/user/java-api.md:400-407 (colonne « Package 1.2.0 »), :417 (`KnowledgeExportUseCase.of(application)`), :421-428 (accesseurs « sans accesseur public en 1.2.0 ») ; diff --strip-trailing-cr de b64e8ff6 à bf4ecbb0 : java-api.md modifié sur ces trois points.
- **Impact** : Le document d'entrée des audits dit à un lecteur qu'un archivage reste à faire et que le sprint 14 n'est que spécifié : c'est le défaut même d'AUD-QUA-15, sur une autre ligne que celles corrigées. Le suivi (source que lit le mainteneur) annonce un travail déjà fait ; le suivant risque de le refaire ou de rouvrir un constat.
- **Action** : Réécrire la cellule « État » de la ligne 2026-11-15 sur l'état du 2026-12-06 (sprints 1 à 14 fusionnés et archivés, restes manuels 5.3 et 2.4, texte d'ARCH-0087) et ajouter une bannière du 06/12 au README du dossier. Remplacer la phrase par « corrigées dans la PR … » ou la supprimer ; décider si la correction a une preuve consignée (tâche 2.1 ne la nomme pas).
- **Vérification (23/12)** : Aucune preuve Java dans ce constat (suivi et index des audits). Hors de ma part : je ne l'ai pas revérifié, je le signale à la vérification documentaire.
- **Réserve** : Non vérifié dans cette part.

### AUD-QUA-19

**arc42 05-vue-blocs cite postgresql 42.7.14 alors que le POM de minos-storage est monté à 42.7.15**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #881 (arc42 sans version du pilote)
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-storage/pom.xml:39 `<version>42.7.15</version>` (était 42.7.14 à b64e8ff6) ; docs/architecture/arc42/05-vue-blocs.md:76 « `postgresql 42.7.14` » ; aucun gate ne compare cette prose à un POM (check-toolchain-baseline rule 14/15 ne couvre que Maven et Temurin) ; absent de findings-02.json (AUD-ARC-07 vise d'autres divergences).
- **Impact** : Documentation d'architecture courante fausse après une montée Dependabot routinière ; la dérive se reproduira à chaque montée de pgJDBC.
- **Action** : Corriger en 42.7.15 ou retirer le numéro de version de la prose (renvoyer au POM).
- **Vérification (16/12)** : docs/architecture/arc42 identique au 40c0128d ; grep -niE "(postgresql|pgjdbc|jackson|jgit|bindings|mcp) [0-9]+\.[0-9]" docs/architecture/arc42 : vide.
- **Réserve** : Inchangée : aucun gate ne tient l'exigence.

### AUD-QUA-20

**Huit liens relatifs cassés dans les proposal.md archivés le 2026-12-06 (profondeur de répertoire non recalculée à l'archivage)**

- **Statut au 27/12** : Fermé · **Changement** : PR #881 (liens archivés, gate check-archived-change-links)
- **Historique** : Ouvert (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : openspec/changes/archive/2026-12-06-{aligner-la-documentation-courante-apres-le-sprint-12,…-sprint-13,confirmer-les-ecritures-de-configuration-git,epingler-les-plugins-d-agent,fermer-les-contournements-des-garde-fous-d-agent,lire-l-en-tete-et-les-throws-de-la-facade-dans-a11 (×2),refuser-la-superclasse-et-eprouver-les-throws-de-la-facade}/proposal.md : `../../../docs/project/audits/2026-11-15/{ETAT-2026-11-29,ETAT-2026-12-02,SUIVI}.md` ; il faut `../../../../docs/…` sous archive/. Script de liens : 316 liens relatifs dans 58 .md modifiés, 308 sans archive : 0 cassé, 99 ancres : 0 manquante ; les 8 cassés sont tous dans ces archives.
- **Impact** : Documentation d'historique non navigable ; aucun gate ne lit les liens des archives (12 liens relatifs cassés sur 15 dans toutes les archives, dont 4 plus anciens). La règle de rangement interdit de réécrire le texte archivé mais pas de corriger un lien.
- **Action** : Corriger la profondeur dans les 8 liens (ou écrire les liens depuis la racine) et noter la règle dans le skill d'archivage ; optionnel : étendre un gate de liens aux archives.
- **Vérification (16/12)** : check-archived-change-links rc=0 (« 18 relative link(s) in 955 Markdown file(s) ») ; les quatre archives 2026-12-16-* n'ont aucun lien relatif ; un lien `../../../docs/…/SUIVI.md` ajouté à leur proposal.md → rc=1 avec la profondeur conseillée ; auto-test OK.
- **Réserve** : Réserve antérieure (ancre, `<a href>`, `*.MD`) inchangée.

### AUD-QUA-21

**Règle 15 : formes de Temurin non vues (minuscules, tiret, « JDK », backticks, retour à la ligne, second nombre de la ligne) et liste fermée de six documents**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #880 (règle 15 de check-toolchain-baseline), archivé le 2026-12-12
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-toolchain-baseline.py:543-546 (`\bTemurin\s+\**(?P<major>\d+)(?!\d)`, sensible à la casse, une ligne à la fois) et :499 (MAVEN_DOCUMENTS) ; copies git-initialisées : `temurin 25`, `Temurin-25`, `Temurin JDK 25`, ``Temurin `25` ``, « Temurin\n25 JRE », « Temurin 21 ou 25 » et `Temurin 25` dans README.md ou docs/user/java-api.md : rc=0 ; `Temurin 25` / `Temurin **25**` / `eclipse-temurin:25` dans STATUS, ROADMAP, supply-chain, TOOLCHAIN_POLICY, docker-runtime : rc=1.
- **Impact** : Même profil que la réserve d'AUD-DEP-12 sur la règle 14 : une base d'image fausse écrite autrement que `Temurin N` repasse les gates ; la docstring ne déclare que « prose hors liste » et « Java sans le mot Temurin ».
- **Action** : Passer l'expression en insensible à la casse avec `[\s-]+(?:JDK\s+|JRE\s+)?[`*]*N`, ajouter un cas d'auto-test par forme, ou écrire ces formes dans « What this rule does not prove ».
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). check-toolchain-baseline rc=0 (gradle 9.9.4, java 21, 50 lieux).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-QUA-22

**Le suivi et l'index des audits ne consignent pas les PR #883 et #884 : AUD-SEC-01 garde « reste : rapport JaCoCo agrégé (tâche 2.4) » et l'index date les derniers archivages du 2026-12-12**

- **Statut au 27/12** : Fermé · **Changement** : blocs « État au » du 24 et du 25/12 du suivi
- **Historique** : Ouvert (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 16 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/audits/2026-11-15/SUIVI.md:58 « reste : rapport JaCoCo agrégé (tâche 2.4) », alors que scripts/quality/check-jacoco.py:232-234 pose le plancher de TrustedRepositoryOpening mesuré sur les rapports agrégés (run pr-ci 49031702940, 2026-12-12), soit l'objet de la tâche 2.4 (archive couvrir-le-clone-distant-…/tasks.md:13) ; SUIVI.md:5-7 (« État au 2026-12-12 ») et :345-374 (sprint 15) ne nomment ni #883 ni #884 ; SUIVI.md:168 nomme `refuser-une-mesure-partielle-du-clone` sans dire qu'il est fusionné et archivé ; docs/project/audits/README.md:9 « les derniers le 2026-12-12 » alors qu'existe openspec/changes/archive/2026-12-13-refuser-une-mesure-partielle-du-clone. La mémoire d'agent versionnée (project_sprint15_audit_2026_11_15.md) les mentionne, pas le suivi.
- **Impact** : Même défaut qu'AUD-QUA-15/18 sur d'autres lignes : un lecteur du suivi croit la tâche 2.4 d'AUD-SEC-01 ouverte et ignore la réponse aux réserves d'AUD-SEC-11 ; la réserve d'AUD-SEC-01 risque d'être reconduite à tort.
- **Action** : Ajouter « État au 2026-12-13 » (#883 : plancher JaCoCo de TrustedRepositoryOpening et instantané apt ; #884 : refuser-une-mesure-partielle-du-clone, archivé le 2026-12-13), mettre à jour SUIVI.md:58 et :168 et la phrase de README.md:9.
- **Vérification (27/12)** : Les lignes visées (#883, #884) restent consignées dans SUIVI.md, « État au 2026-12-13 ».
- **Réserve** : Le même défaut revient pour les sprints 22 et 24 à 30 : constat nouveau AUD-DOC-05.

### AUD-QUA-23

**La mémoire d'agent versionnée porte des états de chantier datés que sa propre règle interdit, et se contredit sur ARCH-0087**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #886 (mémoire d'agent réduite, gate check-agent-memory), archivé le 2026-12-14
- **Historique** : Ouvert (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 16 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/ai-configuration.md:22 : « N'y écrire que des règles durables et vraies pour tout poste, jamais de donnée personnelle ni d'état de chantier » ; ajoutés dans la période : .claude/agent-memory/archgate-developer/project_sprint14_audit_2026_11_15.md (numéros de PR, « plus aucun changement OpenSpec actif ») et project_sprint15_audit_2026_11_15.md (« PR #878 à #881 fusionnées le 2026-12-12 … aucun changement OpenSpec actif »), indexés par MEMORY.md:8-9 ; project_audit_2026_11_15_clos.md:8-9 (non modifié) dit encore « La proposition de texte pour ARCH-0087 attend le propriétaire », contredit par project_sprint14_audit_2026_11_15.md:16-17 (« ARCH-0087 complété ») et par ARCH-0087 (Accepted, compléments appliqués). Aucun chemin absolu, e-mail ni secret (0 occurrence sur 10 fichiers, 218 lignes ; `C:\...` de project_cloture_finale…:17 est un gabarit).
- **Impact** : MEMORY.md est chargé à chaque session de l'agent : des états périmés (ARCH-0087 en attente, « aucun changement actif ») entrent dans son contexte comme des faits ; la règle écrite n'est tenue par aucun contrôle.
- **Action** : Retirer ou réduire aux leçons durables (pièges squash/archivage, 429, osv) les fichiers project_* ; ou assouplir ai-configuration.md:22 en déclarant ces notes datées ; corriger project_audit_2026_11_15_clos.md:8-9.
- **Vérification (27/12)** : check-agent-memory.py rc=0, 8 leçons, aucun fichier project_*.
- **Réserve** : 27/12 : Inchangée : le gate ne lit pas le sens du texte (non rejouée). | Antérieure : Limite inchangée, rejouée : une ligne datée (« PR #942 fusionnée le 2026-12-25 : aucun changement actif ») ajoutée à un fichier reference_* passe (rc=0) ; le gate ne lit pas le sens du texte, ce qu'il déclare.

### AUD-QUA-24

**Règle 15 : « Temurin » en fin de ligne suivi d'un élément de liste numéroté à deux chiffres est lu comme un majeur, contrairement à la spécification**

- **Statut au 27/12** : Fermé · **Changement** : PR #886 (numéro de liste ignoré après Temurin), archivé le 2026-12-14
- **Historique** : Ouvert (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 16 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-toolchain-baseline.py:707 BLANKS `(?!\d[.)]\s)` n'exclut qu'un numéro d'un chiffre (commentaire :704 « up to 9 ») ; openspec/specs/socle-d-execution/spec.md, scénario « Nombre sans rapport » : « Temurin » suivi du numéro de l'élément suivant d'une liste SHALL NOT être lu. Copie : STATUS.md + « Liste des paquets Temurin\n12. élément » -> rc=1 « states Temurin 12 » ; « Paquets Temurin\n25. Point suivant » -> rc=1.
- **Impact** : Faux positif seulement (sens fail-closed, pas de contournement) : une liste numérotée de 10 éléments ou plus dont une ligne finit par « Temurin » bloque le gate ; la spécification promet le contraire sans borne.
- **Action** : Exclure `\d{1,2}[.)]\s` dans BLANKS, ajouter le cas « 12. » à l'auto-test, ou écrire la borne de 9 dans la spécification et la docstring.
- **Vérification (27/12)** : Copie : « Liste des paquets Temurin » suivi de « 12. element » dans STATUS.md : rc=0.

### AUD-QUA-25

**La montée de Gradle 9.9.4 a réécrit un relevé daté (« Docker 29.9.3 » devenu « 29.9.4 » dans STATUS.md) et oublié la mention « 9.9.3 aujourd'hui » de code-audit.md ; le gate ne lit Gradle que dans deux documents**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #903 (tenir-exacts-gradle-et-la-trace-du-bail-distant), archivé le 2026-12-16 (PR #904)
- **Historique** : Ouvert (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 18 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/governance/STATUS.md:291 « Qualifié le 2026-11-13 sur Docker Desktop (Windows, Docker 29.9.4, pgAdmin 9.19.0) » (29.9.3 au 062da0d9 ; seul changement de la ligne), contredit par docs/architecture/diagrams/capacites/distribution-docker.md:141 et openspec/changes/archive/2026-11-14-inspecter-postgresql-avec-pgadmin/design.md:25,36 « Docker 29.9.3 » le même jour. docs/developer/quality/code-audit.md:184 « wrapper Gradle (9.6.1 à l'origine, 9.9.3 aujourd'hui) », inchangé alors que gradle-wrapper.properties:4 est en 9.9.4 ; code-audit.md est dans MAVEN_DOCUMENTS (check-toolchain-baseline.py:657) mais la règle 2 ne lit Gradle que dans TOOLCHAIN_POLICY et AGENTS (:142-143, :204). Mutation : STATUS.md:320 « Gradle 9.9.3 » -> check-toolchain-baseline rc=0 ; AGENTS ou TOOLCHAIN_POLICY à 9.9.3 -> rc=1. Recoupé par un second vérificateur.
- **Impact** : Un relevé de qualification daté affirme une version de Docker non testée ; la documentation courante d'audit annonce une version de Gradle périmée. À chaque montée, STATUS, ROADMAP et code-audit ne sont tenus qu'à la main (remplacement textuel qui a touché « 29.9.3 » et manqué « 9.9.3 aujourd'hui »).
- **Action** : Rétablir « Docker 29.9.3 » dans STATUS.md:291 et écrire « 9.9.4 » (ou renvoyer au wrapper) dans code-audit.md:184 ; étendre la règle 2 (ou la règle 14) aux mentions « Gradle X.Y.Z » de MAVEN_DOCUMENTS, avec auto-test.
- **Vérification (27/12)** : Aucune mention périmée de Gradle 9.9.x dans la documentation courante ; STATUS.md porte « Docker 29.9.3 ».
- **Réserve** : 27/12 : Inchangée : liste fermée de documents ; installation.md y échappe (AUD-DOC-06). | Antérieure : Inchangée : formes non lues déclarées, relevé daté refusé.

### AUD-QUA-26

**Le dossier de capacité persistance-snapshots n'a pas reçu la ligne de traçabilité du bail d'indexation distante, alors que la tâche 2.3 du changement la déclare faite**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #903 (tenir-exacts-gradle-et-la-trace-du-bail-distant), archivé le 2026-12-16 (PR #904)
- **Historique** : Ouvert (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 18 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : openspec/changes/archive/2026-12-14-synchroniser-les-tests-de-bail-par-un-signal/tasks.md:13 « [x] 2.3 … ajouter la ligne de traçabilité à docs/architecture/diagrams/capacites/persistance-snapshots.md … — fait le 2026-12-14 » ; le dossier est identique au 13/12 (diff --strip-trailing-cr vide, absent de diff-names.txt) et ne cite pas RemoteIndexLeaseTest (0 occurrence) ; sa ligne de l'exigence, persistance-snapshots.md:324, ne nomme que deux tests PostgreSQL, alors que l'exigence modifiée couvre « une même source distante » et ajoute le scénario « Bail d'indexation distante » (openspec/specs/persistance-snapshots/spec.md:225, :242-245). check-capability-dossiers.py rc=0 (23 dossiers pour 23 specs) : le gate ne vérifie pas qu'un scénario a sa preuve.
- **Impact** : La traçabilité exigence → test est fausse pour le bail distant (AUD-TST-06, réserve levée par le sprint 17) et une case cochée affirme un travail non fait ; un lecteur du dossier ne trouve pas le test qui prouve le scénario.
- **Action** : Ajouter RemoteIndexLeaseTest (et les tests de bail locaux réécrits) à la ligne :324 ou à une ligne propre, avec la plateforme ; noter dans le suivi que la case 2.3 était fausse au moment de l'archivage.
- **Vérification (27/12)** : Preuve du bail tronquée -> check-capability-dossiers rc=1. | La citation de RemoteIndexLeaseTest est toujours dans persistance-snapshots.md, et la tronquer en `#same` donne rc=1.
- **Réserve** : L'en-tête porte maintenant des relectures du 23/12 et du 26/12 : la réserve « relevé au 04/11 » est levée. Reste qu'aucun gate ne vérifie qu'un scénario a sa preuve.

### AUD-QUA-27

**check-capability-dossiers ne vérifie une preuve `chemin#méthode` que par sous-chaîne : un nom tronqué ou homonyme passe, et la ligne ajoutée au dossier socle-d-execution cite un test porté par trois classes**

- **Statut au 27/12** : Fermé · **Changement** : PR #924 (sprint 19), changement archivé le 2026-12-23
- **Historique** : Ouvert (16/12) → Ouvert (19/12) → Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 19 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/docs/check-capability-dossiers.py:131-140 `if member not in read(file)` (docstring :23 « names a member that appears in that file », :132 « a renamed or invented test is not a proof ») ; docs/developer/openspec-detailed-uml.md:86 promet le refus d'« une méthode citée absente de son fichier ». Copie a7b430d2 : persistance-snapshots.md:324 `RemoteIndexLeaseTest.java#same` puis `#Test` → rc=0. socle-d-execution.md:62 (ajout du 16/12) cite `test_check_toolchain_baseline.py#test_a_missing_document_is_refused`, défini trois fois (MavenMentionTest :388, GradleMentionTest :455, TemurinMentionTest :601) : suppression de la méthode de GradleMentionTest → gate rc=0 et auto-test OK. Même ambiguïté dans garde-fous-d-agent.md pour 12 méthodes de test_guard_bash_hook.py définies deux fois. Absent de findings-15.json.
- **Impact** : La traçabilité exigence → preuve, sur laquelle reposent les fermetures documentaires (dont AUD-QUA-26), accepte une preuve tronquée, inventée par préfixe ou qui désigne un autre test ; un test supprimé ou renommé n'est pas détecté tant qu'un homonyme ou une sous-chaîne subsiste.
- **Action** : Exiger que le membre soit un identifiant défini (`def <m>(`, `void <m>(`, `<m>(` en Java/Python, borné par \b) ; accepter `Classe.méthode` pour lever les homonymes et l'utiliser à socle-d-execution.md:62 ; ajouter à test_check_capability_dossiers.py les cas « préfixe » et « nom dans un commentaire ».
- **Vérification (27/12)** : Nom de méthode tronqué `#same` -> rc=1. | Copie : `RemoteIndexLeaseTest.java#same` : rc=1.

### AUD-QUA-28

**Le gabarit d'ADR remplacé par la PR #905 contredit l'ADR accepté GEN-0073 et la commande /minos:adr : identifiant à trois chiffres, statut en français dans le corps, section « Mise en œuvre » retirée**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #907 et #915 (registre tenu selon trois gabarits, GEN-0088 remplace GEN-0073), aligné par la PR #920
- **Historique** : Ouvert (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 19 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/adr/gabarit/template.md:2 `id: <PREFIXE-NNN>` (trois chiffres) alors que GEN-0073 (Accepted), décision § 2, exige « {PRÉFIXE}-{NNNN} … numéro à quatre chiffres », que README.md:38, .claude/rules/documentation.md:76-78 et .claude/commands/minos/adr.md:10-11 écrivent {NNNN} et que la règle Archgate GEN-0073…rules.ts:14 lit `\d{4}` ; template.md:23 `**Statut : proposée (<date>).**` dans la section Decision, alors que README.md:7-12 et documentation.md:80 fixent les statuts `Proposed | Accepted | Superseded | Rejected` et que 33 des 49 ADR portent une ligne `- **Statut** : …` ; aucune section « Mise en œuvre » (21 ADR sur 49 en ont une), alors que /minos:adr (adr.md:12) la liste parmi les sections d'un nouvel ADR et que adr.md:15 et documentation.md:82 disent de ne compléter un ADR accepté que par elle ; sous-titres `Positive`, `Negative`, `Risks` (:39-45) au lieu de `Positives`, `Négatives`, `Risques` des 25 ADR existants. Le texte d'aide de l'ancien gabarit (préfixes par domaine, règle `rules: true`, titre `#` égal au `title`) a disparu. Rejoué sur copie e09fc586 : run_gates.py --fast 33/33 et check-current-docs SUCCESS, aucun gate Python ne lit le gabarit (GEN-0073:76 « aucun gate Python ne lit les ADR ») ; Archgate non exécuté ici.
- **Impact** : Un ADR rédigé depuis le gabarit, à la main ou par /minos:adr, part d'un identifiant que la règle Archgate refuse, d'un statut qui ne correspond pas à l'index, et sans la section où se consigne la mise en œuvre : la convention du registre ne tient plus que par la commande et la relecture. Aucun ADR n'a encore été écrit depuis ce gabarit.
- **Action** : Remettre dans le gabarit `id: <PRÉFIXE>-<NNNN>`, la ligne `- **Statut** : Proposed | Accepted | Superseded | Rejected` (avec la date et l'origine), la section « Mise en œuvre » et les sous-titres en français, ou bien amender GEN-0073 par un ADR et aligner README.md, documentation.md et /minos:adr sur le nouveau modèle ; ajouter à la règle Archgate ou à un gate un contrôle du gabarit (identifiant à quatre chiffres, sections exigées).
- **Vérification (27/12)** : Gabarit : `id: <PRÉFIXE-NNNN>` ; statuts « proposée » et « acceptée » concordants entre registre, règles et /minos:adr ; les 30 ADR ont le même statut et la même date dans le fichier et dans l'index.
- **Réserve** : archgate check non rejoué (outil absent).

### AUD-QUA-29

**La refonte du registre d'ADR laisse des références périmées : ADR archivés cités par la configuration Claude, ancre cassée, preuves fichier:ligne fausses et chemin vers l'ancien dossier adr/archive**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : (a) docs/developer/milestone-artifacts.md:39 (page ajoutée par la reclassification de GEN-0043) lie `quality-gates.md#garde-des-numéros-de-jalon-check-milestone-identifierspy` ; le titre réel est « Garde des numéros de jalon dans les noms de production (`check-milestone-identifiers.py`) » (quality-gates.md:114) : ancre absente. Contrôle des liens relatifs et ancres sur tout le dépôt (hors dossiers d'audit 2026-11-15) : c'est la seule rupture nouvelle par rapport à e09fc586 (21 contre 20, les 20 autres préexistantes dans audits/archive). (b) BE-0031…md:142 cite `SemanticSearchService.java:20` pour le plafond de 8 Mio ; la ligne 20 est `MAX_QUERY_CACHE_ENTRIES = 256`, la constante 8 Mio est à :22 — l'ADR du 19/12 citait correctement :22 (BE-0031:117 à e09fc586). (c) ARCH-0082…md:131 cite `docs/user/docker-runtime.md:400` (« Service non qualifié ») : la ligne 400 est une ligne vide ; le texte est à :435. (d) docs/project/roadmap/storage-hexagonal-2026-10/TASKS.md:63 (fichier modifié dans la période) cite `docs/architecture/adr/archive/0046-format-de-snapshot-v3-chaines-utf8.md`, dossier supprimé ; le fichier est docs/project/history/adr/0046-…md. Aucun gate ne les voit : check-current-docs, check-capability-dossiers et check-archived-change-links ne couvrent pas docs/developer, les ADR ni les ancres ; un lien ajouté de docs/developer/archgate.md vers ARCH-0087 supprimé laisse run_gates.py --fast à 33/33 (rejoué). Recoupé par un second vérificateur : .claude/agents/minos-architecture-reviewer.md:14 « (ADR 0042, 0058) », :18 « ADR 0068/0058 », :19 « (ADR 0016, 0017, 0018) » ; .claude/rules/java-production.md:13 « (ADR 0042, 0058) ». ARCH-0058 et ARCH-0018 sont archivés dans la période (docs/project/history/adr/ARCH-0058-declarer-les-usages-de-modules.md : « Superseded by ARCH-0068 (§ 6) » ; ARCH-0018-versioned-public-java-api.md : « Superseded by ARCH-0016 (points 4 à 6) »). Le fichier de l'agent a pourtant été modifié dans la même période (:23), et les scripts ont été réalignés (0057/0058/0087 -> ARCH-0042/ARCH-0068). .claude/rules/adr.md:48-50 exige, au regroupement, de « corriger les points cités dans le code, les gates et la documentation ». Aucun gate ne lit les numéros d'ADR cités dans .claude/.
- **Impact** : Le lecteur suit un lien qui n'ouvre pas la section, ou une preuve `fichier:ligne` qui ne montre pas ce qu'elle annonce, dans des ADR dont les Écarts se disent « preuves relues le 2026-12-22 » ; la refonte (une centaine de fichiers déplacés ou réécrits) ne repose que sur la relecture pour les liens hors capacités et archives OpenSpec.
- **Action** : Corriger l'ancre (#garde-des-numéros-de-jalon-dans-les-noms-de-production-check-milestone-identifierspy), BE-0031:142 (:22), ARCH-0082:131 (:435, ou citer la section sans numéro de ligne) et TASKS.md:63 ; étendre check-archived-change-links.py (ou un gate jumeau) aux .md courants de docs/ et .claude/, ancres comprises. Remplacer 0058 par ARCH-0068 § 6 (minos-architecture-reviewer.md:14, :18 ; java-production.md:13) et 0018 par ARCH-0016 points 4 à 6 (:19) ; ajouter .claude/ au périmètre du `git grep` de la procédure de regroupement.
- **Vérification (27/12)** : 1391 liens relatifs et ancres de la documentation courante contrôlés par script : aucun cassé. check-archived-change-links.py rc=0.
- **Réserve** : Réserve (1) rejouée : un lien cassé ajouté à README, AGENTS, CLAUDE, CONTRIBUTING, audits/README, SUIVI ou openspec/specs donne rc=0. S'y ajoutent les numéros d'ADR archivés d'arc42 (AUD-DOC-10).

### AUD-QUA-30

**La commande /minos:adr donne ARCH-0020 comme modèle du gabarit Light, alors qu'il suit le gabarit standard ; aucun ADR du registre ne suit le gabarit Light**

- **Statut au 27/12** : Fermé · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/commands/minos/adr.md:20 « Modèles par niveau : ARCH-0020 (light), SEC-0083 (standard), ARCH-0042 (extended) » ; ARCH-0020-minos-nexus-json-boundary.md porte `### Critères de décision` (:16), `### Alternatives` (:22) et `### Réversibilité` (:83), sous-sections du seul gabarit standard (gabarit/template.md:14,18,48), absentes de gabarit/adr-light.md (Context sans sous-section, Consequences sans Réversibilité, :10-41). Inventaire des 30 ADR (titres ###, fins de ligne CRLF retirées) : les 30 ont Critères/Alternatives/Réversibilité, 6 ont en plus Architecture et migration + Suivi (ARCH-0042, ARCH-0068, BE-0065, DATA-0085, GEN-0077, SEC-0070), aucun n'a la forme Light. La règle GEN-0088 ne contrôle que les sous-sections communes (rules.ts:23-28), donc ne voit pas l'écart (déclaré : rules/adr.md:95-97).
- **Impact** : Un rédacteur ou un agent qui suit /minos:adr pour un arbitrage court copie un ADR standard comme « modèle Light » : le niveau choisi et le modèle cité divergent, et le gabarit Light n'a aucun exemple réel dans le registre.
- **Action** : Citer un modèle Light réel (en réécrire un, p. ex. ARCH-0020 ou SEC-0075, au gabarit Light) ou retirer « (light) » de adr.md:20 ; éventuellement faire déclarer le niveau dans l'en-tête et le contrôler par la règle.
- **Vérification (27/12)** : .claude/commands/minos/adr.md dit le niveau light « sans exemple au registre ».

### AUD-QUA-31

**Les tableaux de sprint SPR-19 et SPR-20 versionnés figent un état local (« Intégré localement », « CI et fusion non vérifiées ») que SUIVI.md contredit, et leur générateur n'est pas dans le dépôt**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #937 (dire-ce-que-valent-les-tableaux-de-sprint), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici
- **Historique** : Ouvert (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 21 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/sprints/SPR-19/SUIVI.md:4 et SPR-20/SUIVI.md:4 « Suivi local déclaré par le pilote. CI et fusion non vérifiées. » ; :8-11 et :8-12, colonne État « Intégré localement » pour les neuf changements. Or docs/project/audits/2026-11-15/SUIVI.md (sections Sprint 19 et Sprint 20) les dit « Fusionné », et les neuf sont archivés sous openspec/changes/archive/2026-12-23-*. .claude/rules/documentation.md:31 déclare ces fichiers « généré, jamais édité à la main ». Pourtant aucun script du dépôt ne lit ni n'écrit docs/project/sprints/ : grep « campaigns » et « FURY » ne renvoient que les deux SUIVI, le JSON, docs/project/README.md:9, documentation.md:31 et SUIVI.md de l'audit. Aucun gate ne lit campaigns/AUDIT-S19-S20.json. Son contenu (9 changements, vagues, verrous, 5 décisions datées) concorde avec SUIVI.md et les archives (nombres de tâches 7/7 … 10/10 exacts).
- **Impact** : Un lecteur ou un agent qui ouvre le tableau du sprint (lien de docs/project/README.md:9) lit que la fusion et la CI ne sont pas vérifiées, alors qu'elles le sont. C'est la même famille qu'AUD-QUA-15/18/22, sur un nouveau type de fichier qu'on ne peut ni régénérer depuis le dépôt ni corriger à la main sans enfreindre la règle.
- **Action** : Régénérer les tableaux après fusion (état « Fusionné, archivé ») ou les dater (« état à l'intégration locale du 2026-12-23 ») avec un renvoi à SUIVI.md ; nommer dans documentation.md l'outil qui les génère, ou ne pas les versionner ; éventuellement, faire lire les manifestes campaigns/*.json par un gate (changements existants ou archivés).
- **Vérification (27/12)** : sprints/README.md explique le sens des tableaux ; SPR-23 à SPR-30 suivent ce format.
- **Réserve** : Le renvoi au suivi ne mène à rien pour les sprints 24 à 30 (AUD-DOC-05) ; le générateur reste hors dépôt.

### AUD-QUA-32

**Des preuves `fichier:ligne` des dossiers de capacité sont décalées par les PR de la période (POM, workflows, PR #926, PR #927) ; aucun gate ne les lit**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #937 (citer-les-preuves-de-dossier-par-membre), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici
- **Historique** : Ouvert (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 21 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Relu au 1b44da71 et comparé au d9a8508e : audit-qualite-code.md:95 cite pom.xml:403-405, mais `<artifactId>pitest-maven` est passé de :404 à :403 (PR #922). :96 cite code-audit.yml:80-90, mais l'étape « Résumer les rapports » est passée de :80 à :81. controles-de-fusion.md:95 cite release-promotion-gate.yml:154, qui est maintenant `uses: actions/upload-artifact…` (le `if: always()` est à :153). socle-d-execution.md:76 cite check-tools-manifest.py:142 (`name = f"assembled …"` est passé à :151, PR #927). decouverte-et-negociation.md:65 cite ProjectIgnorePolicy.java:105-118 (onUnreadable passe à :106) et :114 cite ProviderWorkspaceFiles.java:118 (le chemin du message passe à :119, PR #926). Dans la même période, le mainteneur a retiré les numéros de ligne de distribution-docker.md (mcp-lifecycle.ps1:702, :1290) et recalé socle-d-execution.md:46 (Dockerfile.mcp.release:323-338). L'écart vient donc d'une correction partielle, pas d'une convention « relevé au commit ». quality-gates.md:195 déclare que « un `fichier:ligne` … cité sans lien » n'est pas lu.
- **Impact** : Une preuve citée par un dossier de capacité montre une ligne voisine au lieu du texte annoncé (de 1 à 9 lignes d'écart). C'est le défaut (b)/(c) d'AUD-QUA-29, transposé aux dossiers, qu'aucun contrôle ne tient.
- **Action** : Recaler les six citations, ou citer un symbole ou une section plutôt qu'une ligne, comme distribution-docker.md et ARCH-0082 ; à terme, faire lire par check-capability-dossiers.py les `chemin:ligne` des tables d'écarts (fichier présent, ligne non vide) ou les interdire au profit de `chemin#membre`, déjà contrôlé.
- **Vérification (27/12)** : Citation `chemin:ligne` ajoutée à un dossier -> rc=1. | check-capability-dossiers.py rc=0.
- **Réserve** : Réserve (1) rejouée : `docker/scripts/mcp-lifecycle.ps1#12` passe (rc=0). Réserve (2) non rejouée.

### AUD-QUA-33

**Le refus de migrer un runtime PostgreSQL à racine unique n'est « avant toute modification » que si l'hôte lit les deux fichiers sous leur forme canonique ; la documentation et la spec l'affirment sans condition**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #945 (dire-quand-la-migration-postgresql-est-refusee), archivé le 2026-12-25
- **Historique** : Ouvert (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 23 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/scripts/mcp-lifecycle.ps1:438-452 : la garde précoce lit project-paths.properties sur l'hôte et rend la main sans refus si la lecture est refusée (:445) ou si aucune ligne ne correspond à `^\s*formatVersion\s*[=:]\s*1\s*$` (:448). Le refus tardif :460-465 vient après la copie du compose (:1342), la réécriture de .env (:1346-1364), l'override vidé (:1367), minos-data-bootstrap (:1376) et les outils (:1377), appelé en :1381 ; son message le dit (« the runtime files were already replaced »), et le commentaire :456-457 admet qu'un Install direct ne restaure rien. Le test test_mcp_lifecycle_query_image.py (test_a_data_root_the_host_may_not_read_is_refused_by_the_migration_itself) fige ce cas. Formes rejouées en Java (Properties + parseInt, comme ProjectPathMappingStore.java:171) contre la regex de la garde : `formatVersion 1`, `formatVersion=01`, `formatVersion=+1` et une ligne continuée valent 1 pour le store mais ne déclenchent pas la garde. Même lecture pour `minos.storage.backend` (:280 contre StorageBackendConfiguration). Affirmations inconditionnelles : docs/user/docker-runtime.md:119 (« l'installation échoue avant toute modification et l'ancien runtime reste en place », et pour une inscription illisible « l'ancien runtime est conservé »), docs/user/troubleshooting.md:245-248 (« refusée, sans rien écrire »), openspec/specs/distribution-docker/spec.md:180 et :185.
- **Impact** : Sur un hôte Linux dont la racine de données appartient à l'utilisateur du conteneur (cas que le script traite, :262-264), ou avec un fichier édité à la main, un Install direct laisse le compose et le .env de la nouvelle version et un override vide sur une table au format 1. Start ne monte alors aucun projet. La restauration est manuelle, depuis backups/, et seulement si installation.json existait (:1276). Il n'y a pas de perte de données : le bootstrap Java refuse lui aussi la migration (ProjectPathMappingService.java:134). L'opérateur lit pourtant que rien n'a changé.
- **Action** : Écrire l'exception dans docker-runtime.md:119, troubleshooting.md:248 et le scénario de la spec (hôte qui ne lit pas la racine de données, Install direct). Ou avancer le refus : dans la garde, demander le format et le stockage au conteneur (bootstrap en lecture, compose installé) quand l'hôte ne peut pas lire, et aligner la regex sur la syntaxe Properties.
- **Vérification (27/12)** : Get-PropertiesLineValue (mcp-lifecycle.ps1:280-292, copie dans configure-docker-mcp.ps1:82-93, copies comparées par check-twin-script-functions, mutation -> rc=1) et `^\+?0*1$` (:463). 60 000 fichiers Properties aléatoires comparés à java.util.Properties + trim + parseInt, regex transcrites en Python : 0 écart sans barre oblique inverse (l'ancienne regex en donnait 1 909) ; les écarts restants portent tous sur une valeur ou une clé échappée ou continuée, limite écrite dans la spec, le dossier (V13) et le commentaire. docker-runtime.md, troubleshooting.md et la spec distinguent refus précoce, hôte qui ne lit pas la racine et inscription illisible ; le retour de l'ancien runtime par l'installateur existe (switch-mcp-backend.ps1:306-311, :367-368, :521).
- **Réserve** : L'ancienne lecture reste à deux endroits de mcp-lifecycle.ps1 (:923-934 et :1284). Une valeur Properties échappée ou continuée n'est pas lue (limite déclarée). Tests PowerShell non joués (pwsh absent).

### AUD-QUA-34

**BE-0089 (ADR accepté le 24/12) affirme que check-semantic-retrieval-consistency.py n'est lancé que par les run-final M23/M24 et qu'aucun workflow ne l'exécute ; la CI le joue sur le dépôt à chaque PR**

- **Statut au 27/12** : Fermé · **Changement** : PR #945, commit « dire où s'exécute le gate de BE-0089 »
- **Historique** : Ouvert (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 23 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md:132 « Il est lancé seulement par scripts/m23/run-final.ps1 et scripts/m24/run-final.ps1 ; aucun workflow ne l'exécute ». Or .github/workflows/pr-ci.yml:368 (job invariants) lance `check-semantic-retrieval-consistency.py --self-test`, et literal_gate.py:314-317 évalue d'abord le gate sur le dépôt : sur copie, « n'ajoute **pas** HNSW » réécrit dans BE-0089 -> --self-test rc=1 (« the gate fails on the repository: … BE-0089 … missing required contract text »). scripts/m25/run-final.ps1:100, m26/run-final.ps1:99 et m24/m25/m26 run-final.sh l'appellent aussi. Phrase recopiée de BE-0031:134 (historique), où elle était déjà fausse au 1b44da71 (pr-ci.yml:368 identique).
- **Impact** : Le lecteur de l'ADR en vigueur croit son contrat sémantique non gardé en CI : il peut reformuler BE-0089 (textes exigés : « loopback », « float32 », « 256 », « KEEP_CURRENT_M20_BACKEND », « n'ajoute **pas** HNSW ») et voir la PR échouer, ou sous-estimer la garde réelle.
- **Action** : Réécrire BE-0089:132 : le gate s'exécute dans le job invariants de pr-ci.yml par son auto-test (qui l'évalue d'abord sur le dépôt) et dans les run-final M23 à M26 ; ou désigner la source (pr-ci.yml) sans recopier la liste.
- **Vérification (27/12)** : BE-0089, section Automated Enforcement : « Le job invariants de pr-ci.yml le lance par son auto-test, qui l'évalue d'abord sur le dépôt ; les scripts run-final des jalons M23 à M26 l'appellent aussi ». Vérifié : pr-ci.yml:368 ; m23 (ps1), m24, m25, m26 (ps1 et sh). Mutations rejouées sur BE-0089 : « float32 » retiré, ou « n'ajoute **pas** HNSW » reformulé -> gate et --self-test rc=1. | BE-0089:132 dit maintenant que le job `invariants` lance le gate par son auto-test, qui évalue d'abord le dépôt, et que les run-final M23 à M26 l'appellent. Vérifié : pr-ci.yml:368 et scripts/m23 à m26/run-final.*.
- **Réserve** : Même phrase fausse restée dans ARCH-0072:170 : voir AUD-DOC-15.

### AUD-QUA-35

**L'index des dossiers de capacité donne un nombre de diagrammes périmé après les sprints 21 et 22 (controles-de-fusion 10 au lieu de 15, persistance-snapshots 11 au lieu de 12) ; aucun gate ne lit cette colonne**

- **Statut au 27/12** : Fermé · **Changement** : PR #945 (compter-les-diagrammes-de-l-index-des-dossiers), archivé le 2026-12-25
- **Historique** : Ouvert (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 23 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/diagrams/capacites/README.md:23 « controles-de-fusion | 10 » et :33 « persistance-snapshots | 11 » ; les dossiers portent 15 et 12 blocs mermaid sous « ## Vues » (controles-de-fusion.md:405-508 : V11 à V15 ajoutées par les changements du sprint 21 ; persistance-snapshots.md:468 « Quel objet un refus à l'ouverture nomme-t-il ? », sprint 22). Les 21 autres lignes sont justes (comptage des blocs extraits). Sur copie, « 10 » -> « 99 » : check-capability-dossiers.py rc=0.
- **Impact** : L'index, introduit par la PR #934 pour dire ce que couvre chaque dossier, sous-compte les vues dès le lendemain ; une nouvelle vue ne met pas l'index à jour sans que rien ne le signale.
- **Action** : Corriger les deux nombres, ou retirer la colonne « Diagrammes » (le dossier fait foi) ; à défaut, faire compter les blocs par check-capability-dossiers.py et comparer à l'index.
- **Vérification (27/12)** : capacites/README.md:24 (17) et :34 (15) exacts, gate rc=0 pour 23 dossiers. Mutations toutes rc=1 : 99, 10, 11, ligne retirée, colonne renommée, vue ajoutée au dossier. 11 mutants sur 13 de la règle tués. La colonne « Vues dessinées » n'est pas lue : limite déclarée. | capacites/README.md donne 17 et 15 diagrammes ; check-capability-dossiers.py rend 0 au HEAD. Sur copie, « 17 » remplacé par « 99 » : rc=1, « announces 99 diagram(s) … which holds 17 ».
- **Réserve** : La colonne « Vues dessinées » n'est lue par aucun gate : limite déclarée dans SUIVI.md (sprint 23).

### AUD-QUA-36

**Un secret PostgreSQL absent, vide ou illisible n'est rapporté que par « IOException », alors que le dépannage renvoie à ce message**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé par rejeu de sanitize ; la CLI complète n'a pas été lancée (build Maven bloqué) ; contre-relu le 27/12
- **Sprint** : 34 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : MinosRuntimeSettings.java:43, :130, :153, :155, :158 (« configured MINOS secret file does not exist / is empty / is not readable… ») et PostgresConnectionFactory.java (require : « missing required PostgreSQL setting: MINOS_POSTGRES_PASSWORD ») passent par PublicErrorMessages.sanitize (CliCommandSupport.java:228-235, MinosLauncher.java:167-170) ; looksSensitive (PublicErrorMessages.java:105) refuse tout message qui contient « secret », « password » ou « jdbc: ». Rejoué en compilant PublicErrorMessages : 7 des 13 messages d'ouverture essayés deviennent « IOException » (les cinq du fichier de secret, le mot de passe manquant, « MINOS_POSTGRES_URL must use jdbc:postgresql:// »). doctor écrit alors « warning: storage could not be opened: IOException » avec STORAGE_OPEN_FAILED (DoctorCommand.java:223-227). Or troubleshooting.md, table « Le stockage ne s'ouvre pas », ligne STORAGE_OPEN_FAILED, demande de lire « le message que doctor écrit sur stderr », et la spec surfaces-publiques:1007-1010 veut « le message public de l'échec ». Les tests de StorageUnavailableCliTest n'exercent que UNCODED_MESSAGE (non sensible) et un message à chemin absolu. — Correction de la contre-relecture : La spec surfaces-publiques n'est pas violée : elle demande « le message public de l'échec », et le texte passé par sanitize est ce message public. Retirer cet argument ; garder troubleshooting.md:471.
- **Impact** : Un fichier de mot de passe déplacé ou vide est une panne courante. L'opérateur est renvoyé vers doctor, qui n'en dit pas plus que la commande ; le journal privé retient lui aussi le message par la même règle. Aucune fuite : le défaut est un excès de prudence sur des textes fixes sans donnée. La rédaction est antérieure à la période ; le renvoi et la documentation du 26/12 la rendent visible.
- **Action** : Donner à ces refus une cause typée (par exemple STORAGE_SECRET_UNAVAILABLE et STORAGE_SETTING_MISSING, dans StorageOpenCause), ou reformuler les textes fixes sans mot déclencheur ; ajouter un test qui fait passer chacun par la sortie réelle de doctor.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-03

**Planchers JaCoCo de classe très bas sur la frontière de confiance des providers : ProviderProcessEnvironment branche 0,20, ScipJavaProcessPlanFactory 0,35 / 0,15, StrongProcessOwnershipIndexerExecutor 0,35 / 0,18, ManagedPolyglotScipRuntimeManager 0,28 / 0,20**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #773, changement OpenSpec relever-les-planchers-de-la-frontiere-des-providers (archivé 2026-11-18) ; D2 option A (code propre à chaque système séparé, commit 072c0b234)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-jacoco.py:182 `"com/minos/runtime/local/process/ProviderProcessEnvironment": {"line": 0.70, "branch": 0.20}` ; :181 StrongProcessOwnershipIndexerExecutor 0.35/0.18 ; :143 ScipJavaProcessPlanFactory 0.35/0.15 ; :141 ManagedPolyglotScipRuntimeManager 0.28/0.20 ; .claude/rules/securite.md règle 3 (liste d'exclusion isDeniedName, ProviderProcessEnvironment.java:133-140)
- **Impact** : Le filtre d'environnement des processus non fiables (règle de sécurité n° 3) peut perdre 80 % de ses branches couvertes sans faire échouer le gate ; même chose pour le plan d'exécution de scip-java.
- **Action** : Relever ces planchers à la mesure CI actuelle moins 2 à 5 points (comme fait pour CgroupJobOwnership, LeaseDeadline) ; viser au moins 0,80 de branches sur ProviderProcessEnvironment, dont la logique est pure et testable sans OS.
- **Vérification (27/12)** : check-jacoco.py ne change que par quatre préfixes ajoutés (diff relu) ; `--self-test` OK (31 scénarios). Planchers de la frontière des providers inchangés.
- **Réserve** : 27/12 : Inchangée : gate réel non rejoué. | Antérieure : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : Idem.

### AUD-TST-04

**Quatre tests passent encore à vide sur Linux par un retour anticipé `if (!windows) { return; }` écrit sur deux lignes, forme que le contrôle du suivi ne voit pas**

- **Statut au 27/12** : Fermé · **Changement** : PR #742, fix/compter-sautes-tests-plateforme (OpenSpec compter-comme-sautes-les-tests-propres-a-une-plateforme, archivé)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-TST-06 (10/10), réserve résiduelle (forme multiligne et modules autres que runtime-local)
- **Preuve d'origine** : minos-runtime-local/src/test/java/com/minos/runtime/local/process/CommandLocatorTest.java:155 et :179 ; minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManagerTest.java:62 ; minos-app/src/test/java/com/minos/app/adapter/scip/M24PolyglotProviderTest.java:120 (`if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {` / `return;`) ; docs/developer/testing.md (« jamais derrière un if ») ; SUIVI.md:9 (grep monoligne -> 0)
- **Impact** : Ces tests sont comptés verts sous Linux sans rien exécuter ; la règle « compté comme sauté » n'est vraie que pour la forme monoligne.
- **Action** : Remplacer par @EnabledOnOs(OS.WINDOWS) et ajouter au gate du suivi une recherche multiligne (`if \(...os...\)\s*\{?\s*return;`) sur tous les modules.
- **Vérification (27/12)** : check-test-platform-guards.py OK (1 039 fichiers, 2 exceptions) et auto-test OK (54 cas) ; les tests Windows nouveaux portent @EnabledOnOs.

### AUD-TST-05

**Le test inter-JVM du verrou de synchronisation sémantique se saute au lieu d'échouer quand le processus détenteur du verrou ne démarre pas (stderr jeté)**

- **Statut au 27/12** : Fermé · **Changement** : PR #743, fix/faire-echouer-preuves-verrou-muettes (OpenSpec faire-echouer-les-preuves-de-verrou-muettes, archivé)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-storage/src/test/java/com/minos/storage/local/store/FileSemanticSyncConsistencyTest.java:239 `assumeTrue("READY".equals(ready), "subprocess did not signal READY ... skipping cross-JVM test")` ; :289-293 `.redirectError(ProcessBuilder.Redirect.DISCARD)` ; :285 et :288 assumeTrue sur la commande JVM et le classpath
- **Impact** : Une régression du lanceur de test (classpath, classe renommée, crash) rend muette la seule preuve inter-processus du verrou FileSemanticVectorStore, y compris en CI, sans trace de la cause.
- **Action** : Remplacer ces assumeTrue par des assertions (ou un mode requis comme minos.sandbox.tests.required) et conserver stderr du sous-processus dans le message d'échec.
- **Vérification (27/12)** : FileSemanticSyncConsistencyTest.java absent du delta ; le changement de check-jacoco.py est sans rapport.

### AUD-TST-06

**Des tests reposent encore sur un délai fixe ou une fenêtre d'horloge réelle : affirmation négative après Thread.sleep(200 ms), fenêtres de cadence de 2 s, mesure de tas après System.gc()**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (baux synchronisés par un signal), archivé le 2026-12-14
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-TST-10 (10/10), réserve résiduelle (hors tests de verrou)
- **Preuve d'origine** : minos-runtime-local/src/test/java/com/minos/runtime/local/workspace/ProviderWriteQuotaSupervisorTest.java:64-65 `Thread.sleep(200L); assertTrue(supervisor.breach().isEmpty(), ...)` (passe même si aucun échantillon n'a été pris) et :79-80 (positif après 200 ms) ; minos-runtime-local/src/test/java/com/minos/runtime/local/process/ProcessOwnershipTrackerCadenceTest.java:30-36 ; minos-intellij/src/test/java/com/minos/intellij/protocol/MinosProcessSupervisorCadenceTest.java:33-35 ; minos-storage/src/test/java/com/minos/storage/local/store/QueryViewWeightTest.java:97-101 (System.gc + sleep 150 ms)
- **Impact** : Faux verts (aucun échantillonnage observé) ou faux rouges sur runner chargé ; contraire à la règle « signal positif » de docs/developer/testing.md (§ Tests de concurrence).
- **Action** : Exposer un compteur d'échantillons du superviseur et attendre N échantillons bornés avant d'affirmer ; mesurer la cadence par compteur d'itérations injecté (horloge factice) ; isoler la mesure de tas dans un test étiqueté mesure.
- **Vérification (27/12)** : Sites du constat inchangés (QueryViewWeightTest et tests de cadence hors du delta), et aucune pause fixe ajoutée dans les tests du delta relus.
- **Réserve** : minos-bootstrap/src/test/java/com/minos/bootstrap/semantic/HybridCorpusWeightTest.java:127-130 garde quatre collectes séparées par Thread.sleep(150) ; la segmentation y ajoute deux mesures (compound-short, compound-long). C'est contraire à testing.md (« aucune pause fixe entre deux collectes »). Déjà relevé le 19/11, puis sorti de la réserve. Action : reprendre la lecture stabilisée de QueryViewWeightTest.settledHeap.

### AUD-TST-07

**Les tests « une fermeture depuis un autre fil n'empoisonne pas le bail » n'affirment pas que le bail est toujours tenu après cette fermeture ; six `assertTrue(true)` en tiennent lieu**

- **Statut au 27/12** : Fermé · **Changement** : PR #743, fix/faire-echouer-preuves-verrou-muettes (OpenSpec faire-echouer-les-preuves-de-verrou-muettes, archivé)
- **Historique** : Fermé (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-storage/src/test/java/com/minos/storage/local/orchestration/ProjectLeaseOwnershipTest.java:33-40 (closeFromAnotherThread -> IllegalStateException, puis close du propriétaire, puis réacquisition `assertTrue(true)`), idem :55, :71, :92 ; minos-storage/src/test/java/com/minos/storage/local/store/SnapshotProjectLeaseTest.java:67 et :88
- **Impact** : Une fermeture par un fil étranger qui lèverait l'exception APRÈS avoir libéré le verrou laisserait ces tests verts : deux indexations concurrentes du même projet redeviendraient possibles sans signal.
- **Action** : Après la fermeture refusée, tenter une acquisition concurrente bornée et affirmer son échec (ou ParkedThreads.awaitParkedIn), puis remplacer `assertTrue(true)` par une assertion sur le bail réacquis.
- **Vérification (27/12)** : ProjectLeaseOwnershipTest.java et SnapshotProjectLeaseTest.java absents du delta.

### AUD-TST-08

**Plugin IntelliJ : 8 classes (~1 020 lignes : panneau, actions avancées, réglages, service, contrôleur, navigation) sans aucune référence dans les tests ; plancher de couverture resté à 0,33 depuis le 15/10**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #774 et commit 629bc46dd, changement OpenSpec tester-la-logique-d-interface-du-plugin (archivé 2026-11-18) ; D1 option A (pas de fixture de plateforme), décision du propriétaire
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-TST-05 (10/10), réserve « 10 classes sans test » non levée
- **Preuve d'origine** : minos-intellij/build.gradle.kts:140-148 (mesure 2026-10-15, `minimum = "0.33"` ligne et branche, « raised with the coverage ») ; classes sans référence : minos-intellij/src/main/java/com/minos/intellij/ui/MinosToolWindowPanel.java (400 l.), actions/MinosAdvancedAnalysisActions.java (227), settings/MinosSettingsConfigurable.java (123), service/MinosProjectService.java (108), ui/MinosUiController.java (77), navigation/MinosNavigation.java (43), protocol/MinosRegistryNotice.java, ui/MinosToolWindowFactory.java
- **Impact** : Les régressions d'interface du plugin (affichage des résultats CLI, actions) ne sont détectées que manuellement.
- **Action** : Extraire la logique non-Swing de MinosToolWindowPanel/MinosAdvancedAnalysisActions (formatage, choix d'action) en classes testables, ajouter des tests de plateforme légers (BasePlatformTestCase) et relever le plancher.
- **Vérification (27/12)** : minos-intellij absent du delta.
- **Réserve** : 27/12 : Inchangée ; Gradle non exécuté. | Antérieure : Inchangée (classes UI sans test par décision) ; Gradle non exécuté.

### AUD-TST-09

**Neuf gates de cohérence et check-current-docs.py n'ont pas d'auto-test, alors que chaque autre gate en a un rejoué en CI**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #738, ci/doter-chaque-gate-d-un-auto-test (OpenSpec doter-chaque-gate-d-un-auto-test, archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-{advanced-provider,hosted-control-plane,java-ast-provider,polyglot-provider,remote-distributed,runtime-dynamic,semantic-retrieval,vertical-decomposition}-consistency.py, check-current-docs-vertical-extension.py, scripts/docs/check-current-docs.py (271 l.) : aucun `--self-test` ni test_*.py ; appelés par scripts/remediation/check-post-mne.py et pr-ci.yml (check-current-docs) ; les 8 gates de cohérence passent (code 0)
- **Impact** : Un gate qui affirme des chaînes littérales peut devenir vacuitaire après un renommage (motif qui ne trouve plus rien) sans qu'aucun test ne le voie ; check-current-docs garde notamment la présence de -Dminos.sandbox.tests.required.
- **Action** : Ajouter à chacun un `--self-test` (une mutation refusée par règle) et l'enregistrer dans check-ci-wiring.py.
- **Vérification (25/12)** : Les 8 gates de cohérence, check-current-docs-vertical-extension.py et scripts/docs/check-current-docs.py rendent `--self-test` rc=0 au 641f638a ; run_gates.py --fast 33/33 sur copie git-initialisée.
- **Réserve** : Inchangée.

### AUD-TST-10

**Mutation : le document de couverture PIT décrit des modules disparus (minos-storage-local, minos-storage-postgresql) et ne contient aucune mesure de minos-explorer ni du minos-storage fusionné**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #776, changement OpenSpec actualiser-le-document-de-mutation (archivé 2026-11-18)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-TST-11 (10/10), réserve (décision D3 : pas de plancher) ; seule la péremption du document est nouvelle
- **Preuve d'origine** : docs/developer/quality/code-audit-couverture.md:34, :38, :243, :247 (modules storage-local / storage-postgresql) ; aucune occurrence de minos-explorer dans ce document ; .github/workflows/code-audit.yml:6 et :117 (workflow_dispatch, `if: ${{ inputs.run_mutation }}`)
- **Impact** : La force des assertions des modules créés ou fusionnés depuis le 10/10 (dont la surface HTTP de l'explorateur) n'a jamais été mesurée.
- **Action** : Régénérer le document de mutation sur les modules réels et y ajouter minos-explorer et minos-storage ; l'absence de plancher PIT reste la décision D3 du 10/10.
- **Vérification (23/12)** : code-audit.yml ne gagne que `cache-read-only: true` (:62, :177, :235) ; job de mutation et code-audit-couverture.md inchangés.
- **Réserve** : Inchangée ; aucune mutation PIT rejouée.

### AUD-TST-13

**Le garde de frontières n'est pas vérifié sur le câblage de main() pour A2, A8, A9, A16 et A19, alors que la docstring de l'auto-test annonce « every rule »**

- **Statut au 27/12** : Fermé · **Changement** : PR #814, sprint 10 (archivé 2026-11-24)
- **Historique** : Ouvert (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 10 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/architecture/test_check_module_boundaries.py:3-7 (« main() is checked to run every rule (failing spies) ») et :415-484 (MainWiringTest : spies sur 13 fonctions seulement) ; appelées par main() sans spy : check_service_loader_class_loaders (check-module-boundaries.py:308), check_embedded_adapters (:305), check_package_cycles, check_architecture_documentation, check_pom_rules (check_hexagonal_boundaries, check_dependency_policy), check_java_layout, check_source_boundaries, check_assembly_classes. Rouge manquant mesuré sur copie : la ligne 308 remplacée par `service_loaders = 0` -> gate rc=0 et les cinq auto-tests OK ; la ligne 305 remplacée par `api_users, embedded_adapters = 0, 0` -> gate rc=0 et auto-tests rc=0. Le trou existait au 19/11 ; la PR a rendu la docstring et l'étape pr-ci.yml:164 « main wiring » plus affirmatives que les tests.
- **Impact** : Retirer ou perdre par refactor l'appel d'une règle de main() la rend muette sans qu'aucun contrôle rougisse ; cela touche A19, la règle que le sprint 9 vient de durcir (AUD-ARC-11). EveryRuleHasATest exige seulement que chaque check_* soit référencé par un test, pas que main() l'appelle.
- **Action** : Étendre run_main_with et MainWiringTest aux huit fonctions manquantes (boucle de sous-tests) ou faire dériver la liste des spies des appels de main() ; corriger la docstring tant que ce n'est pas fait.
- **Vérification (23/12)** : La fermeture tient : les 22 appels check_* de run_rules (check-module-boundaries.py:353-376) neutralisés un à un sur copie -> 22/22 rougissent test_check_module_boundaries.py ; le garde seul reste rc=0 pour 19 d'entre eux.

### AUD-TST-14

**Liste de modules de rule_functions tenue à la main : un nouveau module de règles échappe au contrôle de câblage de main()**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #822, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/architecture/test_check_module_boundaries.py:467 `modules = (_MODULE, BOUNDARY_POLICY, ADAPTERS, RATCHETS, PACKAGES, DOCUMENTS)` dérive les check_* de ces seuls modules ; la docstring (:3-7, :487-492) affirme « derives every check_* function of the gate and of its rule modules ». Rouge manquant mesuré sur copie : ajout de scripts/architecture/module_boundary_extra.py définissant check_extra_rule() (jamais appelé, hors du tuple) -> garde rc=0 et test_check_module_boundaries.py rc=0 (69 tests OK). À l'inverse une check_* ajoutée à un des six modules et non appelée fait rougir 3 tests. Aucun auto-test ne rapproche les fichiers module_boundary_*.py du tuple ; check-ci-wiring.py ne contrôle que l'exécution des test_*.py.
- **Impact** : Un développeur qui ajoute un septième module de règles, l'importe et appelle sa règle dans run_rules, n'a aucun contrôle qui rougisse si l'appel disparaît plus tard : le trou AUD-TST-13 se rouvre pour ce module, sous une docstring qui affirme le contraire.
- **Action** : Dériver le tuple de modules des fichiers scripts/architecture/module_boundary_*.py (importlib sur glob) ou ajouter un test qui exige que chaque module_boundary_*.py figure dans le tuple ; rouge : copie avec un module factice.
- **Vérification (25/12)** : scripts/architecture identique (diff -rq vide). Module factice module_boundary_extra.py (check_extra_rule non appelée) : test_check_module_boundaries.py FAILED (failures=3) ; copie saine 77 tests OK.
- **Réserve** : Inchangée : le garde seul (check-module-boundaries.py) reste rc=0 avec le module factice.

### AUD-TST-15

**Preuve d'injection inégale des opérations locales : un test sans assertion et un chemin heureux non exercé**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #831, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : LocalOperationsAssemblyTest.java:96-101 (theSymbolQueryOfAnApplicationIsBuiltOverItsQueryService) construit `new LocalProjectSymbolQuery(application)` sans aucune assertion (seul le NPE sur null est vérifié) ; le constructeur public `new LocalProjectOperations(MinosApplication)` n'est exercé que par un cas de refus d'artefact (LocalProjectOperationsRetentionTest.java:104-109, IllegalArgumentException avant toute lecture de port), alors que le chemin heureux passe par `localProjectOperationsDependencies()` (MinosApplication.java:309-313) seulement en production.
- **Impact** : Une erreur d'assemblage dans la façade (collaborateur permuté entre deux ports de même type, ou oublié dans localProjectOperationsDependencies) ne rougirait aucun test de minos-application ; seuls les tests des surfaces l'attraperaient. Aucun défaut observé : le code relu est correct.
- **Action** : Faire passer un import SCIP complet par `new LocalProjectOperations(fixture.application())` (retention + état comme dans importScip) et affirmer que le service de requête de LocalProjectSymbolQuery est celui de l'application (par un appel observable). Non couvert par un constat de findings-25.json.
- **Vérification (27/12)** : LocalOperationsAssemblyTest et LocalProjectOperations* absents du delta ; MinosApplication.java ne fait qu'ajouter des services.
- **Réserve** : 27/12 : Inchangée. | Antérieure : Réserve du 29/11 maintenue. Non compilé ni exécuté (pas de Maven/JUnit).

### AUD-TST-16

**Auto-tests de la lecture d'en-tête/throws : six mutants du garde survivent**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #867 (cas d'auto-test ajoutés), archivé le 2026-12-06
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Mutants de module_boundary_facade.py rejoués sur une copie complète avec les 424 auto-tests : survivants (0 échec) = (1) suppression de `COMPOSITION_ROOT_TYPE.search(tail)` dans minos_application_engine_throws (:429-442) : aucun auto-test ne met MinosApplicationComposer dans un throws (seul le cas d'en-tête existe) ; (2) `engine_types_in(tail)[:1]` : aucun cas à deux types moteur dans un throws ; (3) SIGNATURE_END réduit à `[{]` (:49) : aucun cas de signature terminée par `;` (native/abstract) ; (4) signature_tail sans échec sur parenthèses déséquilibrées et (5) sans échec sans corps ni `;` (:189-203) : chemins fail-closed non testés ; (6) arrêt au premier `)` : mutant équivalent tant que les annotations sont retirées avant lecture. 15 autres mutants (regex de classe, permits, implements, premier élément, normalisation CR, décodage \u, statiques, constructeurs, branchements) sont tués. Les rejeux sur la vraie source donnent bien rouge pour (1)-(3) (cas T composition root, two engine types, native), donc l'écart est de test, pas de comportement.
- **Impact** : Une régression future sur ces chemins passerait l'intégration continue.
- **Action** : Ajouter à MinosApplicationDeclarationRuleTest : throws MinosApplicationComposer, throws de deux types moteur, méthode native `…;`, signature déséquilibrée et sans corps (échec attendu).
- **Vérification (23/12)** : La fermeture tient : module_boundary_facade.py ne change que par des commentaires et messages ; mutants (1) `COMPOSITION_ROOT_TYPE.search(tail)` neutralisé (:553) et (2) `engine_types_in(tail)[:1]` (:552) -> test_check_module_boundaries_facade.py FAILED (failures=1) chacun ; 88 tests OK sur copie saine.
- **Réserve** : Inchangée (survivants côté sur-refus de la lecture des supertypes, non rejoués).

### AUD-TST-17

**Des mutants des gardes survivent à leurs auto-tests : deux dans la lecture de `git config`, sept dans la lecture des supertypes de la façade (côté sur-refus)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #878 et #879 (auto-tests des gardes), archivés le 2026-12-12
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Mutation sur copie /tmp de bf4ecbb0 : retirer `if None in kinds: return True` (guard_bash.py:374-375) ou `if len(set(actions)) > 1: return True` (guard_bash.py:379-380) laisse `test_guard_bash_hook.py -k configuration` et la suite complète verts (OK). CONFIGURATION_UNREADABLE_WRITES (test_guard_bash_hook.py:71-73) : `git config --option-inconnue x alias.p push` et `-X alias.p push` demandent aussi par la clé `alias.p`/`x` sans point. Les 18 autres mutations de refus ou de confirmation de configuration font rougir au moins un test. | Second défaut du même ensemble : Sur copie complète de bf4ecbb0 avec les 434 auto-tests (0 échec = survivant), mutants de module_boundary_facade.py : (a) SUPERTYPE_CLAUSE.match sans condition `depth == 0` (:444) : aucun cas `implements Comparable<? extends X>` ; (b) `start = 0` au lieu de l'offset du premier non-blanc (:476) : aucun cas `class MinosApplication <T extends X>` avec blanc avant `<` ; (c) lookbehind `(?<![\w$])` supprimé et (d) lookahead `(?![\w$])` supprimé (:428) : aucun identifiant contenant `extends`/`implements`/`permits` ; (e) `>` à profondeur 0 sans échec (:439) : seul `A>` est testé, pas `A> B<` qui rééquilibre la profondeur ; (f) type arguments conservés dans le nom implémenté (`.split('<',1)`, :483) : équivalent tant que la liste ne contient aucun type générique ; (g) clause `permits` comptée comme `implements` : aucun cas `sealed ... permits Autre`. Les 20 autres mutants tentés (clauses, liste, entrée inutilisée, rsplit, normalisation, balance des chevrons, parenthèse/accolade, détection de la déclaration introuvable) sont tués.
- **Impact** : La règle D4 (option ajoutée par une future version de git ne passe pas en silence) et le refus de contradictions d'actions ne sont protégés par aucun test isolé ; une régression passerait inaperçue. Le comportement actuel est correct (`git config --frobnicate user.name x` -> ask). Une régression de ces branches ne ferait que sur-refuser une déclaration valide ou accepter un texte non compilable ; aucun contournement de l'A11 sur du Java valide n'est ouvert. Le défaut est la protection du refus, pas son absence.
- **Action** : Ajouter à CONFIGURATION_UNREADABLE_WRITES `git config --frobnicate user.name x` et `git config --get --add user.name x` (clé non jugée), en Bash et PowerShell. Ajouter à MinosApplicationDeclarationRuleTest un cas `implements AutoCloseable, Comparable<? extends Number>` (vert), `class MinosApplication <T extends Number>` avec blanc avant `<` (vert), un nom de supertype contenant `extends` (ex. `Reextends`, refusé comme hors liste, non comme clause), `sealed ... permits Sub` (vert, Sub du module), `A> B<` (échec). (f) peut être déclaré équivalent.
- **Vérification (27/12)** : test_check_module_boundaries_facade.py OK et garde de frontières OK sur la MinosApplication modifiée (14 modules, 724 sources).
- **Réserve** : 27/12 : Inchangée ; mutants non rejoués, garde hors du delta. | Antérieure : Inchangée (M22 de _shell.py côté sur-demande, non rejoué).

### AUD-TST-19

**Le plancher de couverture de TrustedRepositoryOpening (AUD-SEC-01) peut être retiré ou abaissé sans qu'aucun gate ni auto-test ne rougisse**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #886 (plancher ancré dans TRUST_BOUNDARY_MINIMUMS), archivé le 2026-12-14
- **Historique** : Ouvert (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 16 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-jacoco.py:232-234 (plancher 0.86/0.68) ; :409-425 ZONE_SCOPES et :448-453 TRUST_BOUNDARY_MINIMUMS ne nomment pas la classe ; scripts/quality/jacoco_gate_self_test.py inchangé depuis bf4ecbb0. Rejoué sur rapports synthétiques : plancher retiré, plancher à 0.10/0.10, ou préfixe+plancher retirés, classe érodée à 60/80 lignes et 15/26 branches -> gate rc=0 et --self-test rc=0 ; plancher présent -> rc=1.
- **Impact** : La preuve de couverture de l'ouverture de confiance (contrôle du propriétaire, neutralisation des filtres) disparaît en silence dans une PR qui touche check-jacoco.py, alors que les classes analogues de la frontière de confiance des providers sont ancrées (TRUST_BOUNDARY_MINIMUMS, AUD-TST-03).
- **Action** : Ajouter ("m25-remote-distributed-indexing", "com/minos/integration/git/TrustedRepositoryOpening") à TRUST_BOUNDARY_MINIMUMS avec un minimum de branche (0.65 par exemple), ce que l'auto-test existant vérifie déjà ; mettre à jour SUIVI.md:58 et la tâche 2.4.
- **Vérification (27/12)** : Préfixe TrustedRepositoryOpening retiré -> check-jacoco --self-test rc=1. | Plancher 0,86/0,68 et minimum 0,80/0,65 en place ; l'abaisser à 0,10 fait échouer `--self-test` (rejoué).
- **Réserve** : NewFileOwner et ProcessAccount, qui portent désormais le propriétaire attendu, n'ont que le plancher global du scope (0,70 / 0,50) ; retirer leurs préfixes laisse l'auto-test vert. | Le propriétaire attendu, sorti dans NewFileOwner et ProcessAccount, n'est pas sous ce plancher (AUD-TST-30).

### AUD-TST-20

**La règle « un test sans lien symbolique est sauté sous Windows, en échec ailleurs » est spécifiée et documentée comme générale, mais au moins 27 fichiers de test sautent encore sous Linux par assumeTrue, et le gate laisse passer 6 formes de retour silencieux**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #903 (sauter-un-test-sans-lien-seulement-sous-windows), archivé le 2026-12-16 (PR #904)
- **Historique** : Ouvert (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : M · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 18 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : La spec controles-de-fusion (exigence « Un test sans lien symbolique est sauté ou en échec, jamais réussi » : « SHALL échouer sur tout autre système ») est déclarée « tous | couverte » à docs/architecture/diagrams/capacites/controles-de-fusion.md:105, et docs/developer/testing.md:148 écrit qu'« un test qui a besoin d'un lien symbolique le crée par TestSymbolicLinks.createOrSkip ». Seuls 21 fichiers l'utilisent. Au moins 27 autres sautent sur tout système par assumeTrue après une sonde ou dans un catch : ConfinedFileOpenerTest.java:52,79,140,155,212 ; LocalSourceReaderConfinementTest.java:39,55,69 ; IndexingArtifactConfinementTest.java:52,65,80 ; StorageBackendConfigurationTest.java:269,291 ; OpenRegularFileNoFollowTest.java:50,64 ; ArtifactConfinementTest.java:70,82 ; JavaSecurityConfigConfinementTest.java:37 ; ProcessTableTest.java:185,196 ; etc. SUIVI.md:432 le reconnaît (« non durcies ») ; la spec et le dossier, non. Mutants rejoués sur copie contre check-test-platform-guards.py, tous rc=0 : `if (!symlink(a, b)) return;`, `if (!supportsSymlinks(a, b)) return;` (NEGATED_LINK_CALL :182 sensible à la casse de « Link ») ; `boolean linked = tryLink(a, b); if (!linked) return;` ; un catch sans return suivi de `if (!Files.isSymbolicLink(a)) return;` ; `try { link(a, b); } catch (IOException e) { return; }` (LINK_CREATION :183 ne voit que createSymbolicLink et createLink) ; une création avalée dans un helper suivie de `if (Files.notExists(a, NOFOLLOW_LINKS)) return;`. Le design D3 ne déclare que la limite du nom d'aide.
- **Impact** : Plusieurs de ces tests sont des tests de confinement (échappement par lien symbolique, cf. .claude/rules/securite.md points 1 et 6). Sur un exécuteur Linux qui ne pourrait pas créer de lien, ils seraient comptés sautés au lieu d'échouer, alors que l'exigence et le dossier affirment le contraire. Le gate ne tient l'exigence que sous deux formes lexicales.
- **Action** : Migrer les sondes assumeTrue(canCreate…/false) vers TestSymbolicLinks.createOrSkip (ou une sonde qui n'abandonne que sous Windows). Étendre le gate à assumeTrue dans le catch d'une création de lien, et rendre NEGATED_LINK_CALL insensible à la casse. D'ici là, marquer la ligne :105 du dossier « partielle » avec la limite, et nuancer testing.md:148.
- **Vérification (27/12)** : Gate OK ; les trois tests de lien ajoutés passent par TestSymbolicLinks.createOrSkip ; la règle de testing.md est inchangée.
- **Réserve** : 27/12 : Inchangée (formes non lues déclarées). | Antérieure : Allégée : les formes de AUD-TST-22 sont maintenant refusées ; restent seulement les formes non lues que le gate déclare (@EnabledIf, aide sans « link », Boolean.FALSE.equals, ternaire, présence en variable).

### AUD-TST-21

**Des mutants du code ajouté par les sprints 16 et 17 survivent à leurs auto-tests : lecture de rebase --exec, gate de mémoire d'agent, application du plancher de lignes par check-jacoco**

- **Statut au 27/12** : Fermé · **Changement** : PR #903 (tenir-par-auto-test-les-regles-des-gardes), archivé le 2026-12-16 (PR #904)
- **Historique** : Ouvert (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 18 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : guard_bash.py:66 (EXEC_SIGNING) : 4 mutants sur 13 survivent à test_guard_bash_hook.py complet (85 tests, OK) : sans l'alternative `'…'` (G03), sans le préfixe `[\\`]?` (G04), `}` retiré des caractères d'arrêt (G06), `\\` retiré des caractères d'arrêt (G13). check-agent-memory.py : 6 mutants sur 23 survivent à test_check_agent_memory.py (20 tests) : :99 nom lu sur le chemin entier (M04), :44 en-tête sans `\A` (M06), :69 double accepté (M08), :71 clé inattendue acceptée (M09), :73 guillemets gardés (M22), :68 parent ignoré (M23). | Second défaut du même ensemble : scripts/quality/check-jacoco.py:670-672 ; mutants sur copie `prefix_passed = prefix_branch >= prefix_branch_min` et `prefix_line_min = float(minimums["branch"])` -> `check-jacoco.py --self-test` rc=0 (30 scénarios), au 40c0128d comme au 062da0d9 ; le seul scénario de plancher de classe (eroded-filter, jacoco_gate_self_test.py) a une branche sous le plancher et des lignes à 1,000. Le mutant du plancher de branche (:672) est tué.
- **Impact** : Des règles écrites dans le design D1 (valeur arrêtée à `}` et `\\`, préfixe illisible, guillemets simples) et dans le docstring du gate (clé inattendue, clé en double, en-tête en tête de fichier) ne sont tenues par aucun test. Un refactor peut les perdre sans signal ; G06 et G13 font passer `=0}` et `=0\\;` de deny à ask. Même classe qu'AUD-TST-17, sur du code ajouté depuis. Une régression de main() qui ignorerait la couverture de lignes d'une classe (TrustedRepositoryOpening, RemoteCloneBudget, ProviderProcessEnvironment…) passerait l'auto-test ; la défense repose alors sur la relecture. Aucune telle régression au HEAD (rejeu synthétique : classe à 0,69 de lignes et 0,63 de branches -> rc=1, mais du fait des deux compteurs).
- **Action** : Ajouter à SIGNING_TURNED_OFF `rebase -x 'git -c commit.gpgsign=0} x'` et `-x 'git -c commit.gpgsign=0\\;x'`, à SIGNING_UNREADABLE `-x 'git -c commit.gpgsign=\\false …'`, à SIGNING_KEPT `-x "git -c commit.gpgsign='yes' …"`. Ajouter à test_check_agent_memory.py : `type: project` au premier niveau, `metadata.type` en double (reference puis project), texte avant `---`, `x/project_y.md`, `type: "reference"` accepté, une clé imbriquée sous `name:`. Ajouter à jacoco_gate_self_test.py un scénario de classe dont seules les lignes passent sous le plancher (branches au-dessus), attendu rc=1 et nom de la classe dans l'échec ; idem en miroir pour les branches seules si absent.
- **Vérification (27/12)** : Mutant du plancher de lignes (`minimums["branch"]`) rejoué : tué par `check-jacoco.py --self-test`. test_check_agent_memory.py OK (24).

### AUD-TST-22

**Le gate des gardes de test laisse passer un saut décidé par la présence du lien (assume sur isSymbolicLink/NOFOLLOW_LINKS) ou un abort hors catch, formes absentes des limites qu'il déclare**

- **Statut au 27/12** : Fermé · **Changement** : PR #924 (sprint 19), changement archivé le 2026-12-23
- **Historique** : Ouvert (16/12) → Ouvert (19/12) → Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 19 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-test-platform-guards.py:200 (LINK_PRESENCE) n'est lu que par guarded_returns (:278), donc pour `if (...) return;` seulement ; decided_skips (:283-299) ne regarde que les assume* et ignore isSymbolicLink (LINK_QUERIES :194, exclu de calls_link :216) ; SKIP_OR_PASS (abort, TestAbortedException) n'est appliqué que dans les catch (:286-287) ; NEGATED_LINK_CALL (:190-191) et la règle des variables (:276) exigent un `!`. Mutants injectés dans minos-engine/src/test/java/com/minos/io/OpenRegularFileNoFollowTest.java d'une copie, tous rc=0 : `try { Files.createSymbolicLink(a, b); } catch (IOException e) { } assumeTrue(Files.isSymbolicLink(a));` ; même chose avec `assumeTrue(Files.exists(a, LinkOption.NOFOLLOW_LINKS))` ; `boolean linked = true; try { Files.createSymbolicLink(a, b); } catch (IOException e) { linked = false; } if (!linked) Assumptions.abort("x");` ; même drapeau avec `throw new TestAbortedException(...)` ou `if (linked == false) return;` ; `if (linked) { } else { return; }` ; `@EnabledIf("canLinkHere")` sur une sonde. La spec (openspec/specs/controles-de-fusion/spec.md:883) exige de refuser « un saut … décidé par la réussite d'une création de lien (… présence du lien testée après coup) » et d'« écrire les formes qu'il ne lit pas » ; docstring :36-39 et dossier controles-de-fusion.md:106 ne citent que l'aide sans « link », la valeur passée par plusieurs affectations ou un champ, l'échec avalé sans saut.
- **Impact** : Un test de confinement par lien peut à nouveau sauter sous Linux (compté sauté au lieu d'échouer) sous une forme aussi courte que la sonde retirée, sans que le gate ni la liste de ses limites le signalent. Aucune occurrence au HEAD : risque de régression seulement.
- **Action** : Étendre la règle (d) aux assume* et aux abort/TestAbortedException dont l'argument ou la condition lit isSymbolicLink ou NOFOLLOW_LINKS dans une méthode de test ; appliquer SKIP_OR_PASS (pas seulement return) à `if (...)` décidé par une variable de lien, et accepter `== false` et la branche else ; ajouter un cas refusé par forme à --self-test ; écrire dans la docstring et le dossier :106 ce qui reste non lu (@EnabledIf, aliases).
- **Vérification (27/12)** : Auto-test OK (54 cas) ; les changements de quality-gates.md et controles-de-fusion.md ne touchent pas cette règle.

### AUD-TST-23

**Quatre mutants de la règle de version OpenSpec et du signal de session survivent à leurs auto-tests**

- **Statut au 27/12** : Fermé · **Changement** : PR #924 (sprint 19), changement archivé le 2026-12-23
- **Historique** : Ouvert (16/12) → Ouvert (19/12) → Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 19 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Mutants sur copies de a7b430d2, test_check_agent_plugins.py (32 tests) ou test_claude_hooks_worktree.py (25 tests) restent OK : P2 `EXACT_VERSION.fullmatch` -> `match` (check-agent-plugins.py:171 : `2.4.1-rc.1` ou `2.4.1.0` acceptés comme exacts) ; P7 section absente -> page entière lue (:166-167 : une page sans section « CLI OpenSpec » mais avec `@fission-ai/openspec@2.4.1` ailleurs passe, alors que la spec garde-fous-d-agent:325 exige l'échec ; le cas « no section » de :199-208 n'a aucune version, il échoue par « writes no version ») ; S2 code de retour ignoré (session_start.py:45) ; S4 version non ancrée (:44). Tués : P1 (:183), P3, P4 (section_of), P5 (règle 6 non appelée), P6, S1, S3.
- **Impact** : La règle « section absente échoue » et la lecture d'une version exacte ne sont protégées par aucun test isolé : une régression passerait en silence. Comportement actuel correct ; S2/S4 ne feraient que sur-signaler.
- **Action** : Ajouter à test_check_agent_plugins.py une page sans la section mais avec `@fission-ai/openspec@2.4.1` sous un autre titre (refus nommant supply-chain.md), et `2.4.1-rc.1` / `2.4.1.0` dans la règle (refus) ; à test_claude_hooks_worktree.py une doublure qui sort en 1 en imprimant 2.5.0 et une qui imprime « openspec 2.5.0 (latest) » (aucun signal).
- **Vérification (27/12)** : session_start.py absent du delta ; test_claude_hooks_worktree.py OK (37) et test_check_agent_plugins.py OK (33). Mutants non rejoués.

### AUD-TST-24

**check-milestone-identifiers : l'appel des règles reprises de la règle Archgate GEN-0043 (gates permanents, workflows de jalon) n'est pas couvert par l'auto-test**

- **Statut au 27/12** : Fermé · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-milestone-identifiers.py:433 `failures += check_permanent_gates(arguments.root) + check_milestone_workflows(arguments.root)` ; le --self-test (:310-352, appelé par self_test :355) appelle les deux règles directement. Mutant sur copie de d9a8508e : ligne :433 remplacée par `pass` -> --self-test rc=0 (« SELF-TEST SUCCESS … permanent gates, subprocess gates and milestone workflows »), gate rc=0 même avec scripts/quality/check-m24-x.py ajouté, alors que la copie saine refuse ce fichier (rc=1). GEN-0043 et sa règle Archgate sont archivés dans la période (docs/project/history/adr/GEN-0043-retrait-des-artefacts-de-jalon.md) : cette ligne est désormais la seule garde de ces deux règles.
- **Impact** : Une régression du câblage de main() retirerait en silence l'interdiction des numéros de jalon dans les gates permanents et des workflows de jalon automatiques ; ni l'auto-test ni le dépôt propre ne rougiraient.
- **Action** : Ajouter au --self-test un cas qui exécute main() (ou check complet) sur un arbre temporaire contenant `scripts/quality/check-m24-x.py` et un workflow `m0-x.yml` en `on: push`, et qui attend rc=1 avec les deux messages.
- **Vérification (23/12)** : entry_point_problems (scripts/quality/check-milestone-identifiers.py:368-384), appelé par self_test (:447), exécute main() sur un arbre temporaire contenant scripts/quality/check-m24-x.py et .github/workflows/m0-x.yml en `on: push`, et attend rc=1 avec un message pour chacun, plus un cas de production et un arbre conforme. Mutants sur copie de 1b44da71 : ligne :465 remplacée par `pass` -> --self-test rc=1 ; ne garder que check_permanent_gates ou que check_milestone_workflows -> rc=1 ; `check()` court-circuité (:464) -> rc=1. Le même mutant `pass` sur d9a8508e -> --self-test rc=0. Le dépôt sain refuse check-m24-x.py ajouté (rc=1) ; auto-test branché pr-ci.yml:279.

### AUD-TST-25

**L'auto-test de check-archived-change-links ne fixe pas la frontière du périmètre des documents courants : exclure docs/architecture, docs/user ou docs/project entier du contrôle des liens ne rougit rien**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #937 (fixer-le-perimetre-des-liens-courants), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici
- **Historique** : Ouvert (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 21 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/docs/check-archived-change-links.py:53-54 `CURRENT_DIRECTORIES = ("docs", ".claude")`, `HISTORY = ("docs/project/history/", "docs/project/audits/")`. Les cas « courants » de test_check_archived_change_links.py n'écrivent que docs/developer/guide.md et .claude/rules/adr.md ; :224 ne vérifie que l'exclusion de history, d'audits/archive et des clones imbriqués. Mutants sur copie de 1b44da71 : `HISTORY = ("docs/project/",)` puis `("docs/project/", "docs/architecture/", "docs/user/", ".claude/agents/")` -> 44 tests OK ; le gate reste vert sur le dépôt (aucune rupture actuelle). Les autres mutants du gate (ancre non vérifiée, `.claude` retiré, suffixe -1 des titres répétés, catégories Unicode, ancre pure, ancre HTML, commentaires HTML, git illisible, arbre vide) sont tués.
- **Impact** : La règle 5, ajoutée pour AUD-QUA-29, pourrait perdre les ADR courants, la documentation utilisateur ou la feuille de route (docs/project/roadmap, sprints, governance) sans que la CI le voie ; ce sont justement les zones où la refonte des ADR a laissé des liens périmés.
- **Action** : Ajouter à test_history_audits_and_nested_checkouts_are_not_read le cas symétrique : un lien cassé dans docs/architecture/adr/X.md, docs/user/x.md, docs/project/roadmap/x.md, docs/project/governance/x.md et .claude/agents/x.md est refusé ; et un lien cassé dans docs/project/audits/<date>/SUIVI.md, exclu à dessein, reste accepté.
- **Vérification (25/12)** : scripts/docs/test_check_archived_change_links.py:224-231 (test_every_current_zone_is_read_beside_a_dated_audit_that_is_not) refuse un lien cassé dans docs/architecture/adr, docs/user, docs/project/roadmap, docs/project/governance, docs/project/sprints et .claude/agents, et accepte celui d'un SUIVI.md d'audit daté. Mutants de HISTORY (check-archived-change-links.py:54, inchangé) sur copie : `("docs/project/",)` -> 3 échecs, + architecture/user/.claude/agents -> 6, chacune des zones nommées par l'action ajoutée seule -> 1 échec, docs/developer -> 12, .claude/rules -> 1, audits retiré -> 3 ; 45 tests OK sur la copie saine.
- **Réserve** : Les zones courantes non nommées par l'auto-test restent sans protection : ajouter à HISTORY .claude/skills/, .claude/commands/, .claude/agent-memory/, docs/project/research/, docs/architecture/diagrams/ ou docs/project/README laisse les 45 tests verts (mutants survivants), alors que le gate les lit aujourd'hui.

### AUD-TST-26

**Fraîcheur du snapshot : trois mutants survivent, dont deux qui taisent une liste de changements coupée**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Méthode : domaine, moteur et application compilés par javac 21 dans une copie, tests du delta de ces modules exécutés par un mini-lanceur (doublure de l'API JUnit) : 285 cas verts, 1 sauté, avant mutation. Mutants verts (285/0) : (1) minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java:196 `changes.changedFileCount() > MAX_CHANGED_FILES` remplacé par `false` ; (2) :130 `compared.modifiedCount() + compared.removedCount()` réduit à `modifiedCount()` ; (3) :193 `changes.projectChanged() &&` retiré. Ils ne sont pas équivalents : trois cas écrits pour l'audit passent sur le code et échouent chacun sur son mutant (1 001 ajouts lus avec la limite 1 000 ; 1 001 fichiers retirés ; mêmes fichiers avec une autre empreinte de build). Aucun autre test ne couvre ces cas : `theSampleIsBoundedAndTheCountsAreNot` et MinosMcpSnapshotFreshnessTest#theLimitCutsTheSampleOnly s'arrêtent à 150 et 3 changements ; `theChangedFilesAreBoundedApart` ne dépasse la borne que par les ajouts ; la troisième condition n'est décrite que par le commentaire :192.
- **Impact** : Une régression rendrait `truncated:false` sur une liste incomplète de `minos_snapshot_freshness`, ou `truncated:false` à `change-impact` après le retrait de plus de 1 000 fichiers indexés (changement de branche), ou `FRESH` avec `buildDefinitionChanged:true` après une mise à jour de MINOS. Le client IA prendrait une réponse partielle pour complète. Le code actuel est juste.
- **Action** : Ajouter trois cas à SnapshotFreshnessServiceTest : 1 001 changements avec la limite 1 000 (truncated vrai), 1 001 fichiers retirés (complete faux), empreinte de build différente sur des fichiers identiques (buildDefinitionChanged faux).
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-27

**Masque d'identité MCP : les étiquettes From, Committer et Co-author peuvent disparaître sans faire échouer un test**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests, Sécurité · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Méthode : domaine, moteur et application compilés par javac 21 dans une copie, tests du delta de ces modules exécutés par un mini-lanceur (doublure de l'API JUnit) : 285 cas verts, 1 sauté, avant mutation. Retirer `"from"`, `"co-author"` ou `"committer"` de IDENTITY_LABELS (minos-application/src/main/java/com/minos/output/IdentityMask.java:21) laisse 285 cas verts ; retirer `by` ou `cc` échoue. minos-application/src/test/java/com/minos/output/IdentityMaskTest.java n'exerce que -by, by, Cc et Author ; McpGitActivityTest n'exerce que Co-authored-by, Signed-off-by et une adresse nue. Un cas `fix From: Ada Test` passe sur le code et échoue sur le mutant. La spec nomme pourtant ces étiquettes dans une exigence SHALL : openspec/specs/analyse-git/spec.md:278 (« Cc, From, Author, Committer »).
- **Impact** : La perte d'une étiquette rendrait un nom de contributeur dans `minos_git_activity` (l'adresse reste masquée par l'autre règle), contre la spec et la promesse d'une sortie sans identité.
- **Action** : Rendre le cas paramétré exhaustif sur les étiquettes de la spec (From, Committer, Co-author, avec un nom sans adresse) et ajouter Co-author à la spec, qui ne le cite pas.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-28

**Trois propriétés du code ne sont tenues par aucun test : décompte d'un cycle, cinq preuves au plus, fullFile d'une lecture coupée**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Méthode : domaine, moteur et application compilés par javac 21 dans une copie, tests du delta de ces modules exécutés par un mini-lanceur (doublure de l'API JUnit) : 285 cas verts, 1 sauté, avant mutation. Mutants verts : (1) minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java:82, l'identité `inside == insideByModule.get(pair.target())` remplacée par « la cible est dans un cycle quelconque » : une arête entre deux cycles distincts est alors comptée (6 au lieu de 2 dans le cas écrit) alors que le commentaire :81 l'exclut ; ArchitectureRuleCheckerTest#eachStronglyConnectedComponentIsOneViolation relie bien deux cycles mais n'affirme que les modules ; (2) :94 `.limit(CYCLE_SAMPLE_LIMIT)` retiré (7 preuves au lieu de 5) ; (3) minos-application/src/main/java/com/minos/context/LocalSourceReader.java:153 `&& !lines.truncated()` retiré : un fichier d'une seule ligne coupé au budget est rendu `fullFile:true,truncated:true`. MinosMcpSourceTest#theDefaultBudgetAndTheAcceptedBoundsApply a exactement ce cas mais ne lit que `truncated` et `estimatedTokens`. Chaque mutant est tué par un cas écrit pour l'audit. — Correction de la contre-relecture : La borne de cinq preuves n'est écrite que dans le code (CYCLE_SAMPLE_LIMIT, ArchitectureRuleChecker.java:19) ; ni cli.md:339 ni la spec ne la donnent.
- **Impact** : Un décompte de violations faux, une sortie `architecture-check` qui grossit avec le cycle, ou un fichier minifié annoncé entier alors qu'il est coupé passeraient la CI.
- **Action** : Affirmer `dependencyCount` et `sampleDependencyIds` dans le cas des deux cycles reliés, ajouter un cycle de plus de cinq arêtes, et affirmer `fullFile:false` dans le cas de la ligne unique coupée.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-29

**Lecture du compte du processus Windows : quand le runner est élevé, les tests acceptent n'importe quel refus et rien ne le signale**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : plausible : élévation du runner lue dans la documentation, aucun journal de CI Windows consulté ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-integration-git/src/test/java/com/minos/integration/git/ProcessAccountTest.java:38-42 et :51-55, et minos-mcp/src/test/java/com/minos/mcp/MinosMcpWriteProtectedHomeTest.java:232, choisissent l'attente selon `owner instanceof GroupPrincipal` : si le propriétaire des fichiers est un groupe, une IOException quelconque suffit. docs/developer/testing.md:152 dit le runner Windows « élevé par conception », et ProcessAccount.java explique qu'un compte élevé donne ses fichiers au groupe. La lecture réussie du jeton (`ProcessAccount#token`, puis `read`) n'a donc aucune preuve en CI Windows ; `anAccountThatIsNotElevatedIsTheUserOfTheToken` construit son Token à la main et contourne `token()`. Mutant laissé vert sur un tel runner, par lecture : intervertir domaine et nom dans `new Token(token.getDomain(), token.getName(), …)`, ou lever toujours l'IOException. La branche n'est ni sautée ni comptée. Le refus pour un processus élevé est une limite écrite (dossier analyse-git, E7) ; l'absence de preuve du cas non élevé ne l'est pas : design.md:255 du changement archivé dit la capacité « qualifiée sur les deux systèmes ». — Correction de la contre-relecture : Le cas non élevé a une preuve manuelle : design.md:256 du changement archivé (Windows 10, 93 tests exécutés). C'est la preuve en CI qui manque.
- **Impact** : Une régression du cas nominal Windows (compte ordinaire, MINOS_HOME en lecture seule) rendrait `minos_git_activity` inutilisable sans rougir la CI ; elle resterait fail-closed.
- **Action** : Affirmer la cause du refus (message du propriétaire par défaut inconnu) dans la branche élevée, comparer `token()` à NTSystem dans un test Windows, et écrire dans testing.md que le cas non élevé n'est prouvé que sur un poste ; ou le jouer sous un compte non élevé.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-30

**Les zones créées depuis le 25/12 n'ont pas de scope JaCoCo nominatif, et NewFileOwner et ProcessAccount n'ont pas de plancher de classe**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Prolonge AUD-TST-01 (zones créées après la mesure de référence) ; absent de AUDIT-S30-S32.json
- **Preuve d'origine** : Croisement de SCOPES (scripts/quality/check-jacoco.py) avec les fichiers de `git diff 641f638a2 HEAD` : aucun scope hors `global` pour SnapshotFreshnessService, ChangeImpactService, ArchitectureRuleChecker, ArchitectureRulesReader, ModuleCycles, ProjectHotspotService, IdentityMask, GitActivityRenderer, LocalSourceReader. Le delta n'ajoute que LexicalCorpus et LexicalTextReader (scope à 0,50 / 0,30) et NewFileOwner et ProcessAccount (:229), sans plancher de classe ni entrée dans TRUST_BOUNDARY_MINIMUMS, alors que TrustedRepositoryOpening qui s'appuie sur eux en a un (:241, :461) ; retirer la ligne :229 laisse `--self-test` vert (31 scénarios). Aucune règle n'impose un scope à chaque classe : l'exigence de openspec/specs/controles-de-fusion/spec.md:429-430 ne nomme que trois zones sous un titre général. Toutes ces classes ont des tests aujourd'hui. — Correction de la contre-relecture : LocalSourceReader existait déjà au 641f638a2 : ce n'est pas une zone nouvelle. Le sortir de la liste ou le dire « modifié ».
- **Impact** : Même mécanisme que AUD-TST-01 : la marge du scope global absorbe la perte des tests d'une zone entière ; SonarCloud ne juge que le nouveau code d'une PR, pas l'érosion ultérieure.
- **Action** : Ajouter un scope pour ces services et un plancher de classe pour IdentityMask, ArchitectureRulesReader, NewFileOwner et ProcessAccount (mesure de CI par système moins 2 à 5 points) ; ou écrire dans la spec le critère qui dispense une zone nouvelle.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-TST-31

**Des mutants du code ajouté depuis le 25/12 survivent à leurs auto-tests : portée d'une campagne FURY, manifeste modifié après l'accord, lecture des secrets d'une étape, volume de la base de test**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé (rejoué) ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Mutants joués un par un sur copie. (1) _campaign.py : OPENED_BY_A_CAMPAIGN élargi à `docs/**.md`, `approved is not True` remplacé par une valeur vraie quelconque -> OK. (2) guard_paths.py : dans opened_by_the_campaign, manifeste non relu (`return True`), nom de campagne ou liste du manifeste ignorés, dossier parent `.claude/worktrees` non vérifié ; dans text_after, `replace_all` et `edits` ignorés -> OK. (3) check-workflow-pins.py, _value_secrets : étiquette `!`, commentaire avant la valeur, expression non fermée -> auto-test OK, alors que chaque mutant accepte une entrée que le gate refuse (1 violation -> 0). (4) start-test-postgres.sh:101 : retrait de `-v` au nettoyage d'avant lancement -> OK (les lignes 75 et 122 sont tuées). Le code en place se comporte correctement sur tous ces cas. Second vérificateur, sur (4) : la même mutation sur --stop échoue bien (test_stop_removes_the_container).
- **Impact** : Un élargissement de ce qu'une campagne ouvre, ou une régression de la règle des secrets écrite dans supply-chain.md:308, passerait la CI.
- **Action** : Ajouter à CampaignTest : un document protégé hors adr/ listé, `approved` non booléen, manifeste retiré ou repassé à false après l'accord, arbre `fury-x` hors de .claude/worktrees, édition replace_all et edits ; à test_check_workflow_pins.py les trois valeurs d'étape ; à test_start_test_postgres.py l'appel `rm -f -v` d'avant `run`.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-ARC-03

**Un format de persistance (cli-index-history/<projet>.properties) est écrit et relu par deux classes de minos-application, sans port ni adaptateur de stockage**

- **Statut au 27/12** : Fermé · **Changement** : PR #782, changement OpenSpec porter-l-historique-d-import-derriere-un-port (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/LocalProjectOperations.java:63 `home.resolve("cli-index-history")` et :213-229 (writeHistory : DurableAtomicFile, PrivateLocalStorage.createPrivateTempFile, Properties) ; minos-application/src/main/java/com/minos/application/ProjectInspectionService.java:76 même littéral `"cli-index-history"` et :241-248 (readHistory : BoundedProperties.load, mêmes clés snapshotId/providerId/providerVersion/completedAt)
- **Impact** : Le format sur disque (nom de dossier, clés) est dupliqué entre l'écrivain et le lecteur ; avec le backend PostgreSQL cet historique reste sur fichiers, hors du backend sélectionné, sans que la documentation des backends le mentionne ; une évolution du format ne casse aucun contrat compilé.
- **Action** : Introduire un port IndexImportHistoryStore (cœur) avec une implémentation fichier dans minos-storage fournie par la racine de composition, ou au minimum regrouper écriture et lecture dans une seule classe qui détient le littéral et les clés.
- **Vérification (27/12)** : `cli-index-history` n'est nommé en production que par FileIndexImportHistoryStore (minos-storage).

### AUD-ARC-04

**Les tables du garde de frontières sont recopiées dans ModuleArchitectureTest : chaque mouvement de cliquet (82 commits sur check-module-boundaries.py, 1 912 l.) doit être fait deux fois**

- **Statut au 27/12** : Fermé · **Changement** : PR #791, changement OpenSpec donner-une-source-unique-aux-tables-du-garde-de-frontieres (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 8 · **Dépend de** : AUD-ARC-01, AUD-ARC-02 · **Débloque** : aucun
- **Preuve d'origine** : /home/claude/audit/work/audit-churn.txt : `sort | uniq -c` -> 118 SUIVI.md, 84 pr-ci.yml, 82 scripts/architecture/check-module-boundaries.py ; wc -l -> 1912 check-module-boundaries.py, 2146 test_check_module_boundaries.py ; tables littérales : check-module-boundaries.py:60 ALLOWED_DEPENDENCIES, :566 ENGINE_TYPES_NAMED_BY_SURFACE (nombre de fichiers par type), :599 MINOS_APPLICATION_ENGINE_ACCESSORS, :645 ADAPTER_TYPES_NAMED_BY_ADAPTER (nombre de fichiers par type), :676 PACKAGE_ROOTS_BY_MODULE, :1200 UNREFERENCED_PRODUCTION_TYPES ; doublons Java : minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java:58 `ALLOWED = Map.ofEntries(` et :93 `ENGINE_TYPES_USED_BY_SURFACE_BYTECODE` (égalité vérifiée par la règle A17)
- **Impact** : Le churn du garde est l'effet voulu des cliquets d'ARCH-0068 (toute dette nouvelle passe par une ligne de table vue en revue) ; ce qui coûte, c'est que ArchUnit en garde une seconde copie, à maintenir à la main et qui peut diverger.
- **Action** : Donner une source unique aux tables (fichier de données lu par le garde Python et par ModuleArchitectureTest), sans affaiblir aucune règle.
- **Vérification (23/12)** : La fermeture tient : ModuleArchitectureTest.java:53-74 lit POLICY ; sur copie, ADAPTERS remplacé par Set.of(...) -> rc=1 (« A17 ArchUnit policy (ADR 0068 … never copied) ») ; arête minos-cli -> minos-nexus retirée de allowedDependencies -> rc=1. Référence renommée : ADR 0058 archivé, la règle est ARCH-0068 § 6.1 (module_boundary_policy.py:20, module_boundary_documents.py:192).

### AUD-ARC-05

**minos-app continue d'accumuler du comportement : la politique de démarrage de l'explorateur (refus mode équipe, refus backend Docker) s'y ajoute, en double de celle d'ExplorerSession et appuyée sur la configuration du backend MCP**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #788, changement OpenSpec centraliser-la-politique-de-lancement-de-l-explorateur (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-ARC-11 (10/10), réserve résiduelle (« rien ne surveille le contenu de minos-app »)
- **Preuve d'origine** : minos-app/src/main/java/com/minos/app/ExplorerLaunchRouteProvider.java:31-34 TEAM_MODE_REFUSED et :78-81 (lecture de MINOS_HOSTED_MODE, refus si valeur ≠ "disabled") ; minos-explorer/src/main/java/com/minos/explorer/ExplorerSession.java:22-24 second TEAM_MODE_REFUSED (texte différent) et :74-77 (`application.teamControlPlane().isPresent()`) ; minos-application/src/main/java/com/minos/application/MinosApplicationRuntimeConfiguration.java:63-68 troisième interprétation ("enabled"/"disabled" insensibles à la casse, sinon exception) ; ExplorerLaunchRouteProvider.java:94-98 décide du refus Docker via `McpBackendConfigurationStore` / `McpBackend.DOCKER` ; minos-app/src/main/java/com/minos/app/DockerMcpTransport.java:114 et :190 `new ProcessBuilder` ; minos-app : 8 classes, 635 lignes de production
- **Impact** : Le module à la politique de dépendance la plus permissive (13 modules autorisés) porte désormais trois responsabilités applicatives (transport MCP Docker, persistance du choix de backend, politique de lancement de l'explorateur) ; la valeur de MINOS_HOSTED_MODE est interprétée à trois endroits avec trois règles, et le choix de backend « MCP » sert de fait de réglage d'exécution du home pour l'explorateur.
- **Action** : Centraliser l'interprétation du mode équipe dans une seule fonction de minos-application (par ex. HostedMode.from(settings)) utilisée par les trois sites ; renommer ou généraliser McpBackendConfiguration en configuration de backend d'exécution du home ; garder dans minos-app uniquement le câblage ServiceLoader.
- **Vérification (27/12)** : Aucun fichier de production de minos-app modifié depuis 641f638a2 ; A20 : 8 classes listées.
- **Réserve** : 27/12 : Inchangée. | Antérieure : Réserve inchangée.

### AUD-ARC-06

**Le contrat des codes de sortie est importé depuis une commande particulière (FindSymbolCommand) dans 28 fichiers de production, dont 3 de minos-app, alors que CliExitCodes existe ; ExplorerSession redéfinit 0/1/2**

- **Statut au 27/12** : Fermé · **Changement** : PR #779, changement OpenSpec unifier-le-contrat-des-codes-de-sortie (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 7 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-cli/src/main/java/com/minos/cli/command/FindSymbolCommand.java:20-28 (`SUCCESS = CliExitCodes.SUCCESS` …, alias) ; minos-cli/src/main/java/com/minos/cli/support/CliExitCodes.java:9-13 (définition réelle) ; `grep -rn FindSymbolCommand.<CONST>` -> 30 fichiers hors FindSymbolCommand, dont minos-app/src/main/java/com/minos/app/ExplorerLaunchRouteProvider.java:101, McpBackendRouter.java:79, DockerMcpTransport.java ; minos-explorer/src/main/java/com/minos/explorer/ExplorerSession.java:18-20 (SUCCESS=0, EXECUTION_ERROR=1, USAGE_ERROR=2 redéfinis) ; minos-intellij/src/main/java/com/minos/intellij/protocol/MinosProjectList.java:20 PARTIAL_RESULT_EXIT_CODE = 3
- **Impact** : Le contrat stable des codes de sortie (ADR ARCH-0016) dépend d'une commande métier : renommer ou supprimer find-symbol casse 30 fichiers dont l'assemblage ; trois définitions parallèles des mêmes valeurs peuvent diverger sans qu'aucun test ne le voie.
- **Action** : Remplacer les références FindSymbolCommand.SUCCESS/USAGE_ERROR/… par CliExitCodes, supprimer les alias, et faire rendre à ExplorerSession les constantes de CliExitCodes via la route (ou un test de parité).
- **Vérification (27/12)** : FindSymbolCommand n'est plus cité hors de lui-même que pour NAME, MAX_LIMIT et DEFAULT_LIMIT, jamais pour un code de sortie ; les nouvelles commandes utilisent CliExitCodes.
- **Réserve** : non rejoué : tests Java (pas de Maven)

### AUD-ARC-07

**La documentation d'architecture diverge du code sur des points que la règle A9 ne contrôle pas (ports du domaine, racines du moteur, route de l'explorateur, nombre de modules)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #792, changement OpenSpec aligner-la-prose-d-architecture-sur-le-code (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 8 · **Dépend de** : AUD-ARC-01, AUD-ARC-02, AUD-ARC-08 · **Débloque** : aucun
- **Déjà connu** : AUD-ARC-03 (10/10), réserve résiduelle (prose non gardée)
- **Preuve d'origine** : docs/architecture/arc42/05-vue-blocs.md:49 « Interfaces : aucune (modèle passif) » pour minos-domain, alors que minos-domain/src/main/java/com/minos/semantic/SemanticVectorStore.java et SemanticProjectionStore.java sont des ports de persistance (IOException, nouveau port de la projection 2D) ; arc42/05-vue-blocs.md:70 « SemanticVectorStore … définies dans minos-engine » (faux : minos-domain) ; arc42/05-vue-blocs.md:58 les sources de minos-engine omettent 7 des 14 racines, dont io (22 fichiers, 3 270 l., package le plus importé) et remote ; arc42/05-vue-blocs.md:17 et :131 minos-app décrit sans la route ExplorerLaunchRouteProvider ; arc42/05 « minos-explorer — Dépendances : … minos-engine » et diagrams/module-dependencies.md:99 idem, alors que minos-explorer/pom.xml:35-48 ne déclare minos-engine qu'en portée test ; openspec/specs/frontieres-de-modules/spec.md:58,114,137 « 14 modules » contre :822 « 13 modules » ; docs/architecture/diagrams/capacites/frontieres-de-modules.md:149 (E2) affirme que le reactor compte 13 modules (pom.xml:24-37 en déclare 14)
- **Impact** : Un lecteur de l'arc42 place les ports sémantiques dans le mauvais module et ignore la boîte à outils d'E/S privées du moteur (le cœur le plus couplé du dépôt) ; la spec de frontières se contredit, ce qui fragilise les futures vérifications OpenSpec.
- **Action** : Corriger arc42/05 (interfaces du domaine, liste complète des racines du moteur, route explorateur de minos-app, portée test de minos-explorer → minos-engine) ; écrire le nombre de modules une seule fois dans la spec ; faire afficher la portée dans module-dependencies.md généré ; étendre A9 aux listes « Interfaces » et « Sources » ou les retirer de l'arc42.
- **Vérification (23/12)** : La fermeture tient : racine `com/minos/io/` retirée de la ligne Sources de minos-engine (arc42/05-vue-blocs.md:65) sur copie -> rc=1 (« A9 … omits the package root(s) io ») ; copie saine rc=0.
- **Réserve** : Inchangée (route de l'explorateur en prose). Maven/ArchUnit non exécutés.

### AUD-ARC-08

**minos-nexus est classé surface mais sert de bibliothèque de traduction à une autre surface : arête minos-cli → minos-nexus en portée compile, module de 4 classes (347 l.) dont une sans appelant**

- **Statut au 27/12** : Fermé · **Changement** : PR #783, changement OpenSpec reclasser-minos-nexus-en-module-de-contrat (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 8 · **Dépend de** : aucun · **Débloque** : AUD-ARC-07
- **Preuve d'origine** : minos-cli/pom.xml (dépendance minos-nexus, portée compile) ; minos-cli/src/main/java/com/minos/cli/MinosCliRunner.java:28 et command/NexusExportCommand.java:7-8 (import com.minos.nexus.*) ; scripts/architecture/check-module-boundaries.py:51 SURFACE_MODULES contient minos-nexus ; :78 ALLOWED_DEPENDENCIES autorise minos-cli → minos-nexus ; :1222 NexusSemanticSignalService listé dans UNREFERENCED_PRODUCTION_TYPES ; docs/architecture/arc42/05-vue-blocs.md:13-25 (diagramme : les surfaces ne dépendent pas entre elles)
- **Impact** : La seule arête surface → surface du reactor contredit le diagramme C4 et brouille la règle « une surface ne dépend d'aucune autre » qu'ArchUnit impose à minos-explorer ; le module porte du code mort figé par cliquet.
- **Action** : Requalifier minos-nexus en module de contrat (famille Application/contrat) dans le garde et l'arc42, ou fusionner NexusExportService/NexusExportContract dans minos-application (export) ; décider du sort de NexusSemanticSignalService (supprimer ou brancher).
- **Vérification (27/12)** : Garde rc=0, règle A2 : minos-nexus en famille contrat, aucune surface ne dépend d'une autre ; minos-nexus sans changement.

### AUD-ARC-09

**Deux classes de plus de 1 000 lignes sur les chemins les plus modifiés : IndexingRunExecutor (1 025 l., classe statique de 81 méthodes, 37 commits) et SnapshotBinaryCodecSupport (1 106 l., 20 commits)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #784 (codec) et PR #786 (exécuteur), changement OpenSpec decouper-l-executeur-d-indexation-et-le-codec-de-snapshot (archivé 2026-11-19)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : L · **Confiance** : confirmé
- **Sprint** : 8 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-ARC-05 (10/10), décision documentée ADR 0068 (part concrète du moteur acceptée) ; seul le découpage interne est visé ici
- **Preuve d'origine** : minos-engine/src/main/java/com/minos/orchestration/IndexingRunExecutor.java:44 `final class IndexingRunExecutor` (constructeur privé, point d'entrée unique `static IndexingRun execute(RunRequest, Collaborators)` l.54, 33 imports, records Collaborators l.887 et Ports à 9 champs) ; minos-storage/src/main/java/com/minos/storage/codec/SnapshotBinaryCodecSupport.java (1 106 l.) ; churn : `grep -c` dans audit-churn.txt -> 37 et 20
- **Impact** : Le cœur de l'orchestration (bail, providers, staging, promotion, reprise ADR 0039) est une procédure statique unique : toute évolution de l'indexation (voie WSL2, reprise, budgets) passe par ce fichier, ce qui concentre le risque de régression. Le constat recoupe l'axe Qualité (taille de méthodes) ; ici, il est relevé pour le découpage des responsabilités.
- **Action** : Découper IndexingRunExecutor par phase (préparation/reprise, exécution des cibles, mise en place et promotion, métadonnées) en objets à collaborateurs injectés ; découper le codec par format (V1, V2, V3) et par primitive (pointeur actif, intégrité).
- **Vérification (25/12)** : IndexingRunExecutor.java et SnapshotBinaryCodecSupport.java absents du diff.
- **Réserve** : Réserve légèrement aggravée : FileSemanticVectorStore.java passe de 1 102 à 1 121 lignes (+19 pour le format v3), toujours sans gate de taille.

### AUD-ARC-11

**Règle A19 : retirer une entrée encore valide de la liste des adaptateurs embarqués lève leur protection sans que le garde le voie**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #796, changement OpenSpec proteger-les-adaptateurs-embarques-contre-le-retrait-de-leur-entree (archivé 2026-11-20)
- **Historique** : Ouvert (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture, Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 9 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : garde de la fermeture de AUD-ARC-01 (PR #785, règle A19)
- **Preuve d'origine** : scripts/architecture/check-module-boundaries.py:1176-1210 : A19 vérifie que chaque fichier qui nomme une API d'infrastructure figure dans INFRASTRUCTURE_API_USERS et qu'aucune source hors EMBEDDED_ADAPTER_CLASSES ne nomme une classe de cette liste, mais ne vérifie pas qu'une classe de INFRASTRUCTURE_API_USERS figure dans EMBEDDED_ADAPTER_CLASSES ; une entrée d'adaptateur n'est refusée comme périmée que si la classe n'existe plus (:1203). Mutation sur copie /tmp : suppression de `OllamaEmbeddingProvider` de embeddedAdapterClasses dans module-boundaries.json -> garde rc=0 (« 16 class(es) listed ») ; même mutation plus une référence `com.minos.application.semantic.OllamaEmbeddingProvider.class` ajoutée à MinosApplicationRuntimeConfiguration.java -> garde rc=0, alors que la même référence sans la suppression donne rc=1 (« A19 embedded adapters … names »). L'auto-test EmbeddedAdapterRuleTest (test_check_module_boundaries.py:1519-1587) n'a pas ce cas.
- **Impact** : La liste EMBEDDED_ADAPTER_CLASSES est une protection, pas une tolérance : sa réduction, présentée par ARCH-0087 comme le sens normal du cliquet (« les deux listes ne font que rétrécir »), suffit à autoriser la couche application à instancier de nouveau l'adaptateur HTTP ou l'analyseur javac. La garantie qui ferme AUD-ARC-01 repose alors sur la revue seule.
- **Action** : Dans A19, exiger que chaque classe de INFRASTRUCTURE_API_USERS (nom simple) figure dans EMBEDDED_ADAPTER_CLASSES, ou refuser le retrait d'une entrée dont la classe existe encore et nomme une API d'infrastructure ; ajouter le cas rouge correspondant à EmbeddedAdapterRuleTest.
- **Vérification (23/12)** : La fermeture tient : retrait un à un des 17 entrées de embeddedAdapterClasses sur copie -> 16 rc=1, FileProgramGraphProvider seul rc=0. Référence renommée : le résidu, consigné dans ARCH-0087 (archivé), l'est dans ARCH-0042:25 et :207.
- **Réserve** : Résidu FileProgramGraphProvider inchangé et consigné (ARCH-0042:207).

### AUD-ARC-12

**La prose d'architecture cite encore l'ancien garde de frontières (lignes 59-85, copie dans ModuleArchitectureTest, « liste MODULES du script ») et ne décrit nulle part son découpage en huit modules**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #810, sprint 10 (archivé 2026-11-24)
- **Historique** : Ouvert (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 10 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/diagrams/capacites/frontieres-de-modules.md:71-72 cite `check-module-boundaries.py:59-85` et « une copie identique » dans ModuleArchitectureTest ; au 535a5017 le script fait 414 lignes, la table est dans scripts/architecture/module-boundaries.json (module_boundary_policy.py) et A17 refuse toute copie ; docs/architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md (section Compliance and Enforcement) décrit encore « la liste MODULES du script » et une table « lue dans le script » alors que ARCH-0068…rules.ts:3-9 lit module-boundaries.json et module_boundary_ratchets.py ; ARCH-0058…md:17,:55 et ARCH-0068…md:64 désignent encore check-module-boundaries.py comme lieu des tables ; rg 'module_boundary_|gate_runner' docs openspec/specs -> aucun document ne décrit les huit modules du garde.
- **Impact** : Un lecteur cherche la table à une ligne qui n'existe plus et croit à une double copie que la PR #791 a supprimée ; le découpage du garde (PR #802 à #804) n'est écrit nulle part. Sans effet sur les gates (check-current-docs passe).
- **Action** : Corriger frontieres-de-modules.md:71 (source unique module-boundaries.json) et les deux puces d'ARCH-0068 (module-boundaries.json pour A7, module_boundary_ratchets.py pour A14) ; lister les huit modules du garde et gate_runner.py au chapitre « Gardes d'architecture » de docs/developer/quality-gates.md ; compléter ARCH-0058 et ARCH-0068 par une note de mise en œuvre, sans réécrire la décision.
- **Vérification (27/12)** : Aucun `check-module-boundaries.py:<ligne>` dans docs/developer, docs/architecture ni .claude.
- **Réserve** : 27/12 : Inchangée. | Antérieure : Inchangée.

### AUD-ARC-13

**A11 ne voit que les types de retour : une signature publique de MinosApplication nomme encore un type du moteur en paramètre, et une méthode publique à paramètre moteur passe le garde**

- **Statut au 27/12** : Fermé · **Changement** : PR #874 (ARCH-0087 complété)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : MinosApplication.java:359 `public ProjectIndexingUseCase projectIndexing(UnaryOperator<IndexerExecutor> executorDecorator)` ; javap : `UnaryOperator<com.minos.orchestration.IndexingRuntimePorts$IndexerExecutor>` (minos-engine). Appelants de production : MinosApplication.java:385 seulement ; appelants hors package : trois tests (minos-cli RemoteIndexingUseCases.java:21, minos-app IncrementalIndexingRealFixtureTest.java:67, minos-application UseCaseFacadeTest.java:66). module_boundary_ratchets.py:166-199 (minos_application_accessors ne lit que `returned`). Mutation sur copie : ajout de `public void leakParam(com.minos.registry.ProjectRegistry r) {}` -> garde rc=0. Les Builder.xxx(…) publics (MinosApplication.java:446 s.) prennent aussi des types du moteur par conception. Même constat en profondeur : ProjectInspectionService.view(RegisteredProject) et ProjectIndexingUseCase.execute(…, IndexingResumePolicy) restent publics avec des types moteur.
- **Impact** : La formulation d'ARCH-0087 § 2.2 (« rend ») est respectée à la lettre, mais « façade sans port du moteur » (ARCH-0057:66, java-api.md) est plus forte que ce que le garde prouve : un paramètre ou une signature de service peut rouvrir l'accès au moteur sans que A11 rougisse.
- **Action** : Soit écrire dans ARCH-0087 que le contrat porte sur les types de retour de MinosApplication (et justifier projectIndexing(decorator)), soit étendre A11 aux types de paramètres, soit rendre projectIndexing(UnaryOperator) package-private et l'ajouter à MinosApplicationTestAccess (3 appelants de test seulement).
- **Vérification (27/12)** : Mutation : méthode publique à paramètre ProjectRegistry -> rc=1 ; copie saine rc=0.

### AUD-ARC-14

**Quatre classes publiques du package com.minos.application reçoivent encore l'application entière et y puisent leurs ports**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #824, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : LocalProjectOperations.java:50-59 (value.projectRegistry(), snapshotStore(), indexStateStore(), scipArtifactImporter(), retentionService(), indexImportHistoryStore()) ; ProviderPlatformService.java:35-37 (providerCatalog(), providerRuntimeManager()) ; constructeurs publics LocalProjectGitQuery.java:16 et LocalProjectSymbolQuery.java:29 prennent MinosApplication. Le garde ne les voit pas : ports package-private, A11 n'inspecte que les surfaces.
- **Impact** : Le motif « localisateur de services » de AUD-ARC-02 survit dans le package pour les opérations locales ; les cas d'usage d'indexation, eux, reçoivent leurs Dependencies. Pas d'effet sur les surfaces, mais ces classes dépendent d'une application complète en test (cf. 217 appels de test à TestAccess).
- **Action** : Hors périmètre du constat clos ; à noter comme dette si l'on veut un ratchet « aucun accesseur package-private de plus » ou injecter des Dependencies comme pour ProjectIndexingUseCase.
- **Vérification (27/12)** : Les constructeurs publics recevant MinosApplication subsistent (LocalProjectSymbolQuery:29, LocalProjectGitQuery:17, LocalProjectOperations:76) ; les nouveaux services reçoivent leurs ports.
- **Réserve** : 27/12 : Un appelant de plus : MinosApplicationMcpBackend.java:267 construit LocalProjectGitQuery(application) à chaque appel. | Antérieure : Réserve inchangée (hors périmètre du garde). La trace « ARCH-0087:99 » se trouve désormais dans l'ADR archivé docs/project/history/adr/ARCH-0087-….

### AUD-ARC-15

**Prose résiduelle sur le report du 2026-11-19 et sur ARCH-0087 après le sprint 10**

- **Statut au 27/12** : Fermé · **Changement** : PR #821, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/audits/2026-11-15/SUIVI.md:7 (« … et le groupe 4 d'`injecter-les-collaborateurs-des-cas-d-usage`, reporté ») contredit SUIVI.md:157 et :227 ; .claude/agent-memory/archgate-developer/project_audit_2026_11_15_clos.md:20-21 (« reporté par le propriétaire ; ARCH-0087 reste `Proposed` »), alors que :41 du même fichier dit `Accepted` ; docs/architecture/adr/README.md:92 : colonne Origine = « Sprint 7 … (changements cabler-… et injecter-…) », sans `retirer-la-racine-de-composition-de-la-facade` que ARCH-0087…md:12 cite ; MinosApplication.java:66 Javadoc « Long-lived composition root » alors que la façade ne rend plus la racine ; ARCH-0042:333 écrit encore « via MinosApplication.compositionRoot() » sans mention du retrait.
- **Impact** : Le prochain lecteur (humain ou agent) lit que le groupe 4 est reporté et ARCH-0087 non accepté ; le suivi se contredit d'une ligne à l'autre.
- **Action** : Corriger SUIVI.md:7, la mémoire d'agent (lignes 20-21), la ligne 92 du README des ADR et le Javadoc de classe ; une note de renvoi à ARCH-0087 dans ARCH-0042:333.
- **Vérification (23/12)** : La fermeture tient pour le code : la Javadoc de MinosApplication.java:66-68 dit toujours « Facade … keeps its ports and composition root package-private », avec la référence passée de ADR 0087 à ADR 0042. La partie documentaire du constat (SUIVI, README des ADR) relève de la vérification de la documentation.
- **Réserve** : L'ARCH-0087 cité est archivé ; la Javadoc pointe maintenant vers ARCH-0042.

### AUD-ARC-16

**Dossier frontieres-de-modules : libellés périmés après la PR #810**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (dossier des frontières daté)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/diagrams/capacites/frontieres-de-modules.md:47 « minos-app (assemblage, dépend des 12 autres) » : module-boundaries.json donne 14 modules et allowedDependencies['minos-app'] en liste 13, minos-app/pom.xml en déclare 13 (+ minos-application en test) ; :86 « A17 tables Java et Python différentes » alors qu'A17 (module_boundary_documents.py:192-226) refuse une table copiée dans ModuleArchitectureTest, et la liste des règles s'arrête à A18 alors que le garde porte A19 et A20 (check-module-boundaries.py:print_rule_report, pr-ci.yml « A18 to A20 ») ; :219 « son périmètre (A2 à A18) » ; :209 (E3) « le test en affirme cinq » alors que test_check_module_boundaries_adapters.py:228 affirme assertEqual(6, check_service_loader_class_loaders()) (déjà 6 au 535a5017) ; docs/developer/quality-gates.md ne nomme pas test_gate_runner.py (rg vide) alors que le job invariants le lance (pr-ci.yml:179-180).
- **Impact** : Le lecteur compte 12 dépendances au lieu de 13, ne trouve pas A19 et A20 dans le dossier de capacité, et croit A17 comparatif ; les commandes de la spécification de la PR #810 ne cherchent que des numéros de ligne et ne les voient pas.
- **Action** : Corriger :47 (13 autres, ou ne plus écrire de nombre), :86 (A17 sans copie ; ajouter A19 et A20), :209 (6) et :219 (A2 à A20) ; nommer test_gate_runner.py dans la phrase des auto-tests de quality-gates.md:75.
- **Vérification (27/12)** : Gate des dossiers vert. | Dossier frontieres-de-modules non modifié ; :61 dit « dépend de tous les autres modules », sans nombre. | A19 et A20 toujours décrits (frontieres-de-modules.md:101-102, :139). En-têtes de recherche-semantique et persistance-snapshots mis à jour le 26/12.
- **Réserve** : L'en-tête de controles-de-fusion et de persistance-snapshots reste daté du 23/12 alors que des vues y ont été ajoutées depuis (15 -> 17 et 12 -> 15). | En-têtes des autres dossiers non relus. | L'en-tête de garde-fous-d-agent.md ne dit toujours pas sa retouche du 24/12 ; s'y ajoutent controles-de-fusion.md et distribution-docker.md, modifiés après le 24/12 sans que leur en-tête le dise. Aucun gate ne lit l'en-tête.

### AUD-ARC-17

**A11 (retours et paramètres) ne voit pas les méthodes publiques génériques de MinosApplication**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #832, sprint 12, puis PR #835 à #837 (archivés 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : module_boundary_ratchets.py:129-130 (PUBLIC_METHOD : après les modificateurs, le type de retour doit commencer par [A-Za-z_]) : `public <T> ...` n'est pas reconnu, ni par public_instance_methods (retours) ni par public_signatures (:148-159, paramètres). Mutations sur copies du dépôt au 4f4cac81 : `public <T> void leakGeneric(com.minos.registry.ProjectRegistry r) {}` -> rc=0 ; `public <T> ProjectRegistry leakRet() { return null; }` -> rc=0 (les mêmes fuites non génériques donnent rc=1). Pas de test auto couvrant ce cas (test_check_module_boundaries_ratchets.py:373-413). Recoupé par un second vérificateur.
- **Impact** : Le « cliquet à zéro » annoncé pour AUD-ARC-13 (et pour les retours depuis AUD-ARC-01/02) se contourne par une méthode générique publique ; le trou est antérieur pour les retours, il est repris par la nouvelle règle sur les paramètres.
- **Action** : Accepter `(?:<[^>]*>\s+)?` avant le type de retour dans PUBLIC_METHOD et ajouter deux variantes génériques à test_a_public_signature_taking_an_engine_type_is_refused. Non couvert par un constat existant de findings-25.json.
- **Vérification (27/12)** : Mutation : méthode publique générique à paramètre ProjectRegistry -> rc=1.
- **Réserve** : 27/12 : Inchangée. | Antérieure : Inchangée.

### AUD-ARC-18

**Le dossier frontieres-de-modules écrit encore des nombres dérivés de la politique que sa propre exigence interdit, sans contrôle**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #838, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : openspec/specs/frontieres-de-modules/spec.md:1709 (« Le dossier SHALL n'écrire aucun nombre dérivé de la politique (modules, dépendances, découvertes) ») contre docs/architecture/diagrams/capacites/frontieres-de-modules.md:221 (E2 : « 14 modules », « 13 modules ») et :223 (E4 : « 3, 4, 1 et 0 », « 14, 15, 4, 6 ») ; test_check_module_boundaries_documents.py:369-486 ne compare que des étiquettes A<n> et des noms de fichiers (mutants rejoués : « 12 autres modules » et retrait de « A1 et » restent rc=0). Recoupé par un second vérificateur.
- **Impact** : Les nombres de E2/E4 vieilliront (E4 compte le cliquet A11 qui ne fait que baisser) ; l'exigence n'est tenue que par la revue.
- **Action** : Réécrire E2 et E4 sans compte (ou marquer E2 clos : la spec n'écrit plus « 13 modules ») ; ajouter à l'auto-test une recherche des motifs « [0-9]+ (autres )?modules » hors tableau des écarts.
- **Vérification (27/12)** : Nombre de modules ajouté au dossier -> test_check_module_boundaries_documents rc=1.
- **Réserve** : 27/12 : inchangée. | Antérieure : Inchangée : la protection est portée par l'auto-test, pas par le garde.

### AUD-ARC-19

**A11 ne lit ni la clause `throws` ni l'en-tête de classe de MinosApplication (paramètres de type, extends, implements)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #861 (A11 : en-tête de classe et throws), fusionnée ; changement OpenSpec encore actif
- **Historique** : Ouvert (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 13 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : module_boundary_facade.py:44 (HEADER_END = [(;={}] : l'en-tête d'une méthode s'arrête à la parenthèse, la clause `throws` située après la liste de paramètres n'est jamais lue) et :98-118 (public_declarations ne regarde que les membres de profondeur 1, jamais la déclaration `public final class MinosApplication …`). Mutations sur copie de b635b9bd, garde rc=0 : `public final class MinosApplication<T extends com.minos.registry.ProjectRegistry> implements AutoCloseable`, `… extends com.minos.orchestration.IndexerRegistry implements AutoCloseable`, `… implements AutoCloseable, com.minos.registry.ProjectRegistry`, et `public void m() throws com.minos.io.CommitUncertainException {}` (type du moteur). Les formes équivalentes en retour/paramètre donnent rc=1.
- **Impact** : La promesse « façade sans port du moteur » (ARCH-0057:66, ARCH-0087 § 2.2) se contourne par une signature que le garde ne regarde pas : un type moteur dans `throws` (réaliste : exceptions d'E/S du moteur, ex. com.minos.io.CommitUncertainException) ou en supertype/paramètre de classe de la façade rouvre l'accès au moteur sans que A11 rougisse. SUIVI.md:244 ne déclare en limite que les méthodes héritées d'une interface, pas ces deux cas.
- **Action** : Étendre la lecture : (a) lire le texte entre `)` et `{`/`;` de chaque membre public et y chercher les types moteur ; (b) lire l'en-tête de classe jusqu'au premier `{` (type_parameters, extends, implements, permits) ; ajouter les quatre cas ci-dessus à test_check_module_boundaries_facade.py (rouge avant correction), ou écrire la limite dans ARCH-0087 et SUIVI.md:244. Non couvert par findings-27.json (aucun constat ne cite `throws`).
- **Vérification (27/12)** : Mutation : `throws CommitUncertainException` -> rc=1.
- **Réserve** : 27/12 : Mutations d'en-tête `implements` et de paramètre de type non rejouées. | Antérieure : Inchangée (limites de revue écrites).

### AUD-ARC-20

**A11 ne lit pas les membres publics d'une superclasse du même module (limite non déclarée)**

- **Statut au 27/12** : Fermé · **Changement** : PR #889 (supertypes comparés par nom qualifié), archivé le 2026-12-14
- **Historique** : Ouvert (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 14 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Copie git-initialisée de b64e8ff6 : `public class MinosApplication extends BaseFacade implements AutoCloseable` avec, dans minos-application/.../BaseFacade.java, `public void leak() throws com.minos.io.CommitUncertainException {}` et `public com.minos.registry.ProjectRegistry reg()` -> check-module-boundaries.py rc=0 (vert). La déclaration ne nomme aucun type moteur, donc minos_application_engine_declaration (module_boundary_facade.py:408) est satisfaite, et les membres hérités ne sont pas lus. Les limites déclarées (module_boundary_facade.py:471-474, SUIVI.md:244) citent la méthode héritée d'une interface, pas d'une superclasse ; MinosApplication.java:70 est `final` mais aucun garde n'exige `final` ni l'absence d'`extends`.
- **Impact** : Une fuite de type moteur par héritage rouvre l'accès au moteur sans rougir (même classe de contournement qu'AUD-ARC-19). Aucun effet au HEAD : la façade est final et sans extends.
- **Action** : Faire échouer A11 sur toute clause `extends` de MinosApplication (cliquet à zéro) ou exiger le modificateur final ; au minimum ajouter la superclasse aux limites déclarées de check_minos_application_accessors et de SUIVI.md.
- **Vérification (27/12)** : Mutation : `extends BaseFacade` -> rc=1.

### AUD-PERF-02

**Projection PCA : jusqu'à 43 lectures complètes de l'index (borne théorique, nombre réel de passes non relevé), y compris pour les passes d'ajustement qui ne retiennent qu'un échantillon**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #761, ajuster-la-projection-sur-l-echantillon-en-memoire (archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 4 · **Dépend de** : AUD-PERF-13 · **Débloque** : aucun
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/semantic/ProjectionPreparation.java:76-79 : `for (iteration < MAX_ITERATIONS && !still) walkSample("fit", ...)` ; :135-143 `walkSample` appelle `walk` qui relit tous les vecteurs de l'index et ignore ceux hors échantillon (`if (position == null) return;`) ; PrincipalAxes.java:19 `TOLERANCE = 1e-9` (convergence de l'itération de puissance à 1e-9, donc en pratique proche des 40 passes) ; SemanticProjectionService.java:25-26 : échantillon de 100 000 points par défaut, 1 000 000 au plus.
- **Impact** : Coût E/S et décodage de 43 × N vecteurs (N = taille de l'index, pas de l'échantillon) : une préparation dure des dizaines de fois une lecture de l'index ; le repère publié (30 s pour 25 000 documents à 256 dimensions, semantic-explorer.md:134-136) croît linéairement avec N et le nombre de dimensions (768 ou 1 024 pour un vrai modèle). Le parcours en flux est un choix de conception écrit (mémoire de quelques vecteurs, préparation hors requête) : le coût est en durée de préparation, pas en latence des requêtes.
- **Action** : Après la sélection, copier une fois les vecteurs de l'échantillon dans un tableau float[] compté sur le budget de travail (100 000 × 768 × 4 o = 293 Mio, à confronter au budget de 256 Mio ; sinon sous-échantillonner ou réduire d'abord par projection aléatoire), puis itérer en mémoire ; à défaut, itération par blocs (k > 2 vecteurs) pour diviser le nombre de passes. Mesurer avant/après sur un index réel à 768 dimensions.
- **Vérification (25/12)** : ProjectionPreparation.java et PrincipalAxes.java absents de diff-names.txt.
- **Réserve** : Réserve du 29/11 maintenue. Non mesuré.

### AUD-PERF-05

**AUD-PERF-16 toujours ouvert : la charge utile PostgreSQL est relue par project_id seul, hors de la version dont la taille a été réservée**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #769, compter-toute-vue-admise-et-lier-le-rapatriement-postgresql (archivé) ; ADR DATA-0085 point 16 (Proposed)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 5 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-16 (10/10, ajouté le 11/11), non corrigé au HEAD 89be3fb4
- **Preuve d'origine** : minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java:196-200 réservation sur `metadata.payloadBytes()` ; :202 `activeRow(projectId)` ; :428-433 `SELECT s.snapshot_id,s.payload,s.sha256 " + ACTIVE_SNAPSHOT_FROM` avec ACTIVE_SNAPSHOT_FROM (:403-404) filtré sur `a.project_id=?` seulement ; la discordance n'est vue qu'après le rapatriement (:205-207).
- **Impact** : Inchangé depuis le 11/11 : une publication concurrente d'un snapshot plus gros fait matérialiser par le pilote jusqu'à 3,1 × 400 Mio hors réservation.
- **Action** : Ajouter `AND s.snapshot_id=? AND s.sha256=?` (valeurs des métadonnées) à la requête de charge utile ; test via le crochet `beforePayloadFetch` (:201).
- **Vérification (25/12)** : PostgresCodeKnowledgeSnapshotStore.java absent de diff-names.txt.
- **Réserve** : Réserve maintenue (mesure 2.1 non faite).

### AUD-PERF-06

**AUD-PERF-17 toujours ouvert : une vue plus lourde que le plafond effectif du cache mais sous le budget est admise, refusée par le cache puis rendue hors compte**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #769, compter-toute-vue-admise-et-lier-le-rapatriement-postgresql (archivé) ; ADR DATA-0085 points 14 et 18 (Proposed)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 5 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-17 (10/10, ajouté le 11/11), non corrigé au HEAD 89be3fb4
- **Preuve d'origine** : minos-storage/src/main/java/com/minos/storage/codec/QueryViewMemoryBudget.java:127-131 plafond effectif = min(budget, 512 Mio) ; :202-214 `convert` libère la réservation quel que soit le résultat ; minos-engine/src/main/java/com/minos/store/cache/WeightedLruCache.java:80 `if (entryWeight > maximumWeight) return false;` ; résultat ignoré dans FileSymbolSnapshotStore.java:314 et PostgresCodeKnowledgeSnapshotStore.java:261 ; SnapshotLimits.java:127-129 `largestPersistableViewWeightBytes` sans l'index des arêtes entrantes, seul terme comparé par M29DockerQueryImageContractTest.java:259.
- **Impact** : Inchangé : vue rechargée à chaque requête et non comptée tant qu'elle est tenue ; le contrat Docker surestime la marge pour les snapshots riches en relations.
- **Action** : Comme au 11/11 : garder la réservation jusqu'à la libération de la vue non mise en cache, ou la refuser ; inclure l'index des arêtes entrantes dans requireCacheCoversPersistable et dans le test de contrat.
- **Vérification (25/12)** : QueryViewMemoryBudget.java, WeightedLruCache.java et SnapshotLimits.java absents de diff-names.txt.
- **Réserve** : Réserve maintenue.

### AUD-PERF-07

**Voie WSL2 : l'arbre source est haché une fois de plus par indexation scip-java (seul indexeur de cette voie), en plus des empreintes déjà calculées par l'orchestration**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #772, changement OpenSpec reduire-les-lectures-de-la-voie-wsl (archivé 2026-11-18)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-04 (10/10, fermé avec réserve) : régression sur la voie WSL2
- **Preuve d'origine** : minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslIndexerExecutor.java:73 `String fingerprint = fingerprints.capture(request.registeredProjectRoot()).projectSha256();` dans `execute`, appelé une fois par cible par minos-engine/src/main/java/com/minos/orchestration/IndexingRunExecutor.java:307,336, alors que :325-335 documente « N root providers cost one project hash, not N » et réutilise l'empreinte de référence (AUD-PERF-04) ; l'empreinte capturée par l'exécuteur WSL ne passe pas par ce mécanisme.
- **Impact** : Sous Windows avec la voie WSL2, chaque cible ajoute un hachage complet du projet (budget jusqu'à 100 000 fichiers / 2 Gio) : le gain d'AUD-PERF-04 est perdu et croît avec le nombre de cibles. Non mesuré ici.
- **Action** : Faire porter à IndexingExecutionRequest l'empreinte de scope déjà calculée (CheckpointMaterial) ou la référence de l'orchestration, et la réutiliser dans WslIndexerExecutor ; test qui compte les appels à ProjectFingerprintService.capture pour un projet à deux cibles WSL.
- **Vérification (25/12)** : WslIndexerExecutor.java absent de diff-names.txt.
- **Réserve** : Réserve du 29/11 maintenue. Non mesuré.

### AUD-PERF-08

**Voie WSL2 : l'artefact SCIP (jusqu'à 512 Mio) est lu cinq à six fois entre l'acceptation du paquet et sa copie sous runs/**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #772, changement OpenSpec reduire-les-lectures-de-la-voie-wsl (archivé 2026-11-18)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-runtime-local/src/main/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStore.java:184 extraction, :191 `sha256Exact(artifact, ...)`, :206 `sha256Exact(source, ...)` du paquet, :546 nouveau hachage de l'entrée en cache dans `validCached` ; puis WslIndexerExecutor.java:137-147 copie par tampon de 8 Kio et :152 `sha256Exact(target, ...)` relit la copie ; minos-engine/src/main/java/com/minos/orchestration/IndexArtifactLimits.java:7 plafond de 512 Mio.
- **Impact** : Plusieurs secondes d'E/S par cible pour un gros artefact, sans gain d'intégrité (le même octet est haché deux fois dans le même répertoire privé).
- **Action** : Hacher pendant la copie (DigestInputStream, comme PostgresCodeKnowledgeSnapshotStore.readRow) au lieu de relire la cible ; ne pas rehacher l'entrée de cache qu'on vient de vérifier dans la même acceptation.
- **Vérification (25/12)** : DistributedArtifactBundleStore.java et WslIndexerExecutor.java absents de diff-names.txt.
- **Réserve** : Réserve du 29/11 maintenue. Non mesuré.

### AUD-PERF-09

**Plan de requête Docker : la zone de travail PostgreSQL est un tmpfs de 256 Mio partagé par toutes les JVM du conteneur, alors que chaque JVM y copie la charge utile entière**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #770, dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete (archivé) ; ADR DATA-0085 point 17 (Proposed)
- **Historique** : Ouvert (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : probable
- **Sprint** : 5 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/compose-mcp.connected.yaml:95 (minos-mcp) et :151 (minos-explorer) `/var/lib/minos/postgresql-snapshot-scratch:...size=256m` ; minos-storage/src/main/java/com/minos/storage/postgresql/snapshot/PostgresCodeKnowledgeSnapshotStore.java:445-456 `readRow` copie toute la charge utile dans un fichier de cette zone ; le budget de DATA-0081 vaut par JVM (DATA-0081:117) et ne borne pas la somme des copies de plusieurs clients MCP (une JVM par client).
- **Impact** : Deux JVM qui chargent en même temps des snapshots de 150 Mio, ou une JVM au tas relevé qui admet un snapshot de plus de 256 Mio, échouent par « No space left on device » rendu comme erreur interne, et le tmpfs est compté dans mem_limit. Non reproduit ici.
- **Action** : Dimensionner le tmpfs sur le plafond de persistance (400 Mio) et le documenter avec la limite de JVM simultanées, ou décoder depuis le flux sans fichier intermédiaire quand la réservation est accordée ; traduire ENOSPC en refus explicite.
- **Vérification (25/12)** : docker/compose-mcp.connected.yaml ne change que par le commentaire de :531. La zone de travail reste à :99 et :163, `size=${MINOS_MCP_SCRATCH_SIZE:-384m}`. | Second vérificateur : compose-mcp.connected.yaml:99 et :163 `size=${MINOS_MCP_SCRATCH_SIZE:-384m}` inchangés. Mutation 384m -> 64m sur les deux lignes : les 6 gates Python rc=0 ; la garde est M29DockerQueryImageContractTest (Java, non exécuté).
- **Réserve** : Inchangée (mesure 3.1 non faite ; pas de démon Docker). | Inchangée (mesure 3.1 non faite ; pas de démon Docker) ; le défaut n'est tenu par aucun gate Python.

### AUD-PERF-10

**Carte 2D côté navigateur : survol en recherche linéaire sur tous les points, filtre réalloué à chaque événement, jusqu'à 1 million de points chargés en 200 requêtes**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #746 (OpenSpec rendre-le-survol-de-la-carte-independant-du-nombre-de-points, archivé le 2026-11-19) ; PR #747 (découpage app.js / map.js)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 4 · **Dépend de** : AUD-TST-02 · **Débloque** : aucun
- **Preuve d'origine** : minos-explorer/src/main/resources/com/minos/explorer/web/app.js:738 `pointermove` → hoverMap → pointAt (:640-651) qui parcourt `visiblePoints()` (:483-486, `map.points.filter(...)` réalloué quand un filtre de nature est actif), sans throttling (seul drawMap passe par requestAnimationFrame, :582-583) ; :553-563 boucle séquentielle de pages de 5 000 points ; SemanticProjectionService.java:26 `MAX_POINTS = 1_000_000`.
- **Impact** : Sans effet au défaut (100 000 points) ; à 1 million, chaque mouvement de souris coûte un parcours et une allocation d'un tableau d'un million d'entrées, et le chargement transfère ~150 Mo de JSON en 200 allers-retours (estimation).
- **Action** : Indexer les points dans une grille spatiale à la réception, mettre en cache la liste filtrée par nature, limiter hoverMap à une fois par frame ; envisager un format de points compact (tableaux parallèles) pour la route projection/points.
- **Vérification (25/12)** : app.js ne change que par une entrée de STALE_CAUSES (:33). Le survol et le chargement sont intacts. check-explorer-front.py rc=0 (39 tests node).
- **Réserve** : Réserve du 29/11 maintenue. Pas de mesure navigateur.

### AUD-PERF-11

**Dérivation des tests liés : une expression régulière recompilée par symbole via replaceAll**

- **Statut au 27/12** : Fermé · **Changement** : PR #768, changement OpenSpec normaliser-les-noms-de-tests-lies-sans-recompilation (archivé 2026-11-18)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 6 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-engine/src/main/java/com/minos/query/RelatedTestDerivationService.java:451-455 `value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "")`, appelé par symbole de production (:161) et deux fois par test (:169-170).
- **Impact** : Une compilation de Pattern par appel sur des centaines de milliers de symboles à chaque indexation ; coût de l'ordre de la seconde (estimé), hygiène.
- **Action** : Remplacer par une boucle sur les caractères ou un Pattern statique.
- **Vérification (25/12)** : RelatedTestDerivationService.java absent de diff-names.txt.

### AUD-PERF-13

**Le banc benchmarks/scalability ne mesure ni la projection 2D ni les pages de l'explorateur : les constats de performance de cet audit sont des estimations sans référence**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #740, feat/mesurer-projection-explorateur-banc (OpenSpec mesurer-la-projection-et-l-explorateur-au-banc, archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance, Tests · **Effort** : M · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : AUD-PERF-01, AUD-PERF-02, AUD-PERF-03
- **Preuve d'origine** : grep -rli 'projection\|explorer\|semantic' benchmarks/ -> aucune occurrence (benchmarks/scalability/README.md, prepare-corpus.ps1, run-scalability-benchmark.ps1, scalability.json) ; docs/architecture/adr/DATA-0081-port-de-connaissance-et-persistance-des-snapshots-budget-memoire-des-vues.md:44 (« sur une mesure du corpus réel par le banc benchmarks/scalability/, jamais sur une estimation »)
- **Impact** : Les corrections de AUD-PERF-01 à AUD-PERF-04 se feraient à l'aveugle, contre la règle que le projet s'est donnée dans DATA-0081, et le critère de sortie du sprint 4 (gain mesuré avant/après) ne peut pas être tenu.
- **Action** : Étendre benchmarks/scalability à un scénario sémantique : index local et PostgreSQL de 25 000 et 100 000 documents à 768 dimensions ; durée et passes de `semantic projection prepare`, latence p50/p95 des routes liste, détail, voisins et points de l'explorateur, tas retenu. Garder la sortie comme référence avant le sprint 4.
- **Vérification (25/12)** : benchmarks/scalability/README.md:34-43 et prepare-corpus.ps1:9-10,22-23,61-71 ne changent que pour l'outillage Windows (amorçage par `tools verify` au lieu de `tools install scip-java`, désormais refusé ; comparaison du corpus avec séparateur final). semantic.json et run-semantic-benchmark.ps1 sont inchangés : le banc ne mesure toujours ni la projection ni les pages de l'explorateur. | Second vérificateur : benchmarks/scalability ne change que prepare-corpus.ps1 (comparaison de chemins avec séparateur final :23, outils introuvables :62-72) et README.md:34-43 (amorçage par `minos tools verify`) ; le scénario sémantique reste (run-semantic-benchmark.ps1, semantic.json).
- **Réserve** : Réserve antérieure maintenue (pas de référence avant/après). | Inchangée : pas de référence d'exécution avant/après ; rien n'est exécuté ici (Windows, pwsh, Maven).

### AUD-PERF-14

**La table de symboles de l'explorateur survit à l'éviction de sa vue jusqu'au prochain accès à la WeakHashMap, qui n'a lieu qu'après le chargement de la vue suivante : les symboles de l'ancien snapshot restent retenus hors de tout compte**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #797, changement OpenSpec liberer-la-table-de-symboles-avec-sa-vue (archivé 2026-11-20)
- **Historique** : Ouvert (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé (sémantique de WeakHashMap observée par une sonde ; ordre des appels lu au HEAD ; tas retenu non mesuré sur MINOS)
- **Sprint** : 9 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : résidu de AUD-PERF-04 (caches comptés par le tas, PR #777)
- **Preuve d'origine** : minos-application/src/main/java/com/minos/application/semantic/SemanticCorpusQueryService.java:79 (`Map<SnapshotReadView, SymbolLookup> lookups = new WeakHashMap<>()`), :405-424 (lookup : snapshots.loadActiveReadView(...) :411 est appelé AVANT le premier accès à lookups :417, seul site qui touche la map avec le put :422), :708-739 (SymbolLookup.of garde dans deux HashMap les objets Symbol du snapshot de la vue) ; une WeakHashMap tient ses valeurs par des références fortes et ne purge une entrée dont la clé est collectée qu'au prochain appel de l'une de ses méthodes ; sonde indépendante /tmp/wh/WeakLookupProbe.java (JDK 21.0.12, même forme : clé = vue qui tient les symboles, valeur = table des mêmes symboles) -> « view collected=true symbols still reachable before any map access=true », puis « symbols still reachable after a map access=false » ; le test SemanticCorpusQueryServiceTest.java:691-701 ne vérifie que la collecte de la vue, pas celle des symboles ; DATA-0085 point 19 affirme « elle ne survit pas à une vue évincée ».
- **Impact** : Le budget évince les vues en cache justement quand une nouvelle vue a besoin de place (QueryViewMemoryBudget.reserve -> evictCachedViews). Dans la JVM de l'explorateur, la requête suivante charge et décode la nouvelle vue (réservation, puis jusqu'à 34 % du tas de marge de décodage) pendant que les symboles de la vue évincée sont encore retenus par l'entrée périmée. Ce tas n'est compté ni par le budget, ni par une part de HeapShare, ni par la marge déclarée. Les symboles et leurs chaînes sont une part importante d'une vue. C'est le dépassement que DATA-0081/0085 veulent rendre impossible (OutOfMemoryError plutôt que refus explicite), pour une JVM proche de son budget. L'ampleur est calculée, pas mesurée.
- **Action** : Purger les entrées périmées avant de charger la vue (par exemple `synchronized (cacheLock) { lookups.size(); }` en tête de lookup, ou vider la map quand la vue rendue n'est plus celle de la table), ou ne garder qu'une table par projet, remplacée dès que la vue diffère. Étendre SemanticCorpusQueryServiceTest.anEvictedViewIsNoLongerReachableFromTheService : une WeakReference vers un Symbol de la vue évincée doit être collectée sans nouvel appel au service. Corriger la phrase de DATA-0085 point 19.
- **Vérification (25/12)** : SemanticCorpusQueryService.java absent de diff-names.txt.
- **Réserve** : Réserve antérieure maintenue (temps d'une page non mesuré).

### AUD-PERF-15

**L'explorateur trie tous les symboles du fichier à chaque document décrit, et le temps d'une page n'est pas mesuré depuis le correctif d'AUD-PERF-14**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #813, sprint 10 (archivé 2026-11-24)
- **Historique** : Ouvert (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 10 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-14 (corrigé le 20/11, mesure non faite)
- **Preuve d'origine** : SemanticCorpusQueryService.java:722-750 (summarize puis fileSymbol : reader.findFileSymbols(projectId, fileId, Integer.MAX_VALUE) puis boucle complète) ; InMemoryCodeKnowledgeStore.java:225-239 (copie triée de tous les symboles du fichier à chaque appel) ; tâche 1.4 non faite : openspec/changes/archive/2026-11-20-liberer-la-table-de-symboles-avec-sa-vue/tasks.md:14 ; sonde javac mémoire seule : 1 à 3 ms par document de gros fichier (500 à 5 000 symboles).
- **Impact** : Coût CPU par page proportionnel à la taille des fichiers pour les documents FILE et CHUNK, jusqu'à 2 000 documents balayés par page filtrée ; borné et sous le délai de 30 s mais choisi sans mesure ; sur PostgreSQL le lecteur est le même (vue indexée), même ordre de grandeur attendu, non mesuré.
- **Action** : Faire la mesure 1.4 (avant/après sur une fixture à gros fichiers) ; si elle gêne, mémoïser la description par fileId pour la durée d'une requête (Map locale à DocumentWalk, libérée avec elle), sans table partagée.
- **Vérification (27/12)** : SemanticCorpusQueryService et l'explorateur sans changement de production.
- **Réserve** : 27/12 : Non mesuré. | Antérieure : Non rejoué : Maven, Gradle et Docker absents ; la réserve du 29/11 est maintenue telle quelle. Réserve antérieure : (1) La page la plus lente mesurée ne lit au plus que 200 000 symboles (colonne « Symboles rendus par page » : 200 000 pour 400 x 500 et 40 x 5 000, 40 000 pour 2 000 x 20) : la combinaison que l'audit décrivait (2 000 documents FILE balayés par page, chacun de

### AUD-PERF-18

**L'analyse d'impact n'est bornée ni en symboles visités ni en mémoire : `limit` ne coupe qu'après le parcours, et chaque arête recopie son chemin entier**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Performance · **Effort** : M · **Confiance** : confirmé (coût et épuisement du tas sur graphe synthétique) ; plausible sur un projet réel ; contre-relu le 27/12
- **Sprint** : 34 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Non déclaré. Le calcul du chemin est antérieur au delta ; la nouvelle commande lui donne jusqu'à 1 000 racines. « Aucun seuil n'est fixé » est écrit dans la conception.
- **Preuve d'origine** : minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java:81-82 et :129-130 (`traverse` complet, puis `rankWithinLimit`) ; :240, :372 et :379 (`append` et `pathSignature`, concaténation par `reduce`, calculés pour chaque arête, même quand le candidat est rejeté). Mesure rejouée (classes compilées par javac, graphe synthétique de 33 couches, 1 000 racines) : 66 000 symboles et 256 000 relations, profondeur 32 : 3,4 s et 3 930 Mio alloués avec `limit` 10000, 2,4 s et 3 928 Mio avec `limit` 1 ; profondeur 4 : 0,17 s et 31 Mio. À 264 000 symboles et 1,54 M relations : 17,9 s et 23 504 Mio alloués. Sous -Xmx1075m, avec 264 000 symboles et 768 000 relations : OutOfMemoryError dans traverse.
- **Impact** : `minos change-impact`, `minos_change_impact`, `minos impact` et `minos_impact` acceptent une profondeur de 32. Sur un graphe dense et profond, un appel valide peut durer des dizaines de secondes ou épuiser le tas, et baisser `limit` n'y change rien. Le défaut (profondeur 4) reste peu coûteux. La conception du 26/12 a mesuré 15 ms, mais sur un index de 26 005 relations seulement (design.md:118,125 du change estimer-l-impact-de-fichiers-modifies) ; aucun projet réel dense n'a été mesuré.
- **Action** : Garder dans Candidate un lien vers le candidat parent et ne reconstruire le chemin que pour les résultats rendus ; comparer les signatures sans les matérialiser, à ordre de sortie identique. Ajouter un plafond de symboles visités, déclaré par une limitation et par `truncated`. Mesurer sur un snapshot riche en relations d'appel.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DEP-01

**Les commentaires des deux compose affirment que minos-admin lance les providers, contrairement à SEC-0074 ; l'image admin embarque des toolchains et un scip-java hors verrou (risque R-13 assumé) qu'aucun service n'exécute**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #750, aligner-les-compose-sur-l-absence-de-provider-en-docker (archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : M · **Confiance** : probable
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : R-13 (registre, assumé) et SEC-0080 décision 7 pour le classpath non verrouillé ; AUD-DEP-15 (10/10) pour la séparation des images
- **Preuve d'origine** : docker/Dockerfile.mcp.release:73 `FROM eclipse-temurin:21.0.13_9-jdk-noble@sha256:... AS admin` ; docker/Dockerfile.mcp.release:257-262 « Coursier coordinates are immutable upstream inputs but their full transitive graph is not represented by a repository-owned lockfile » ; docker/Dockerfile.mcp.release:272-276 `cs bootstrap "org.scip-code:scip-java:${SCIP_JAVA_VERSION}" ... --standalone ... -o /usr/local/bin/scip-java` (aucun --force-version) ; minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/scip-java-classpath.lock.json:5 `guava 33.6.0-jre (maven-core 3.9.16, guice 5.1.0) is affected; fixed in 33.7.2-jre` ; minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json:231-240 entrée `scip-java-classpath` uniquement `windows-x64` (la veille scripts/quality/check-embedded-tools-advisories.py:116 lit ce verrou, pas l'image) ; docs/architecture/adr/SEC-0080-forcage-nominatif-d-une-dependance-du-verrou-de-scip-java.md:30 « le lanceur autonome de docker/Dockerfile.mcp.release, image qui n'exécute aucun provider » ; docs/architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md:20 « Son plan d'administration (minos-admin) ne lance aucun provider » ; contradiction : docker/compose-mcp.connected.yaml:168 et docker/compose-mcp.prod.yaml:71 « Administration image: indexing and tools list/verify launch the providers and their toolchains »
- **Impact** : Le classpath scip-java non verrouillé de l'image d'administration est un risque assumé (R-13, SEC-0080 § 7), et le code reste dans ce cadre : aucun provider n'y est lancé. Ce qui ne l'est pas : les commentaires des fichiers compose disent l'inverse de SEC-0074, ce qui peut conduire à exécuter un provider dans cette image en croyant suivre la documentation, et l'image transporte des toolchains inutiles.
- **Action** : Corriger les commentaires des deux compose selon SEC-0074 ; retirer de l'image d'administration les toolchains et le classpath scip-java qu'aucun service n'exécute, ou écrire pourquoi ils y restent.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-02

**`.gitattributes` n'épingle pas `eol=lf` pour les 13 scripts `*.sh` ni pour `mvnw` : sur le poste du mainteneur (core.autocrlf=true) ils sont extraits en CRLF et échouent sous bash (`set: pipefail\r: invalid option name`)**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #737, build/epingler-fins-de-ligne-posix (OpenSpec epingler-les-fins-de-ligne-des-scripts-posix, archivé)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 1 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .gitattributes:5-25 : seules les règles `*.ps1 text eol=crlf`, quelques golden/tsv/txt `eol=lf` et `minos-intellij/gradlew text eol=lf` (ligne 25, précédent MINOS-AUD-H09) ; aucune règle pour `*.sh` ni `mvnw` ; /home/claude/audit/work/gates.log : `ÉCHEC python scripts/deploy/test_cgroup_root_validation.py` et `ÉCHEC python scripts/dev/test_start_test_postgres.py` sur la première copie extraite avec autocrlf, message `scripts/dev/start-test-postgres.sh: line 16: set: pipefail\r: invalid option name` ; mêmes auto-tests verts sur la copie LF (`OK`, `OK (skipped=1)`) ; constat de l'orchestrateur : `git ls-files --eol` donne `i/lf w/crlf` pour scripts/dev/start-test-postgres.sh et mvnw dans la copie de travail du mainteneur ; docs/architecture/adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md:93 : `qualify-linux-offline-maven-index.sh` est rejoué sous WSL2 sur le poste
- **Impact** : La CI Linux extrait en LF et ne voit rien ; c'est le poste Windows qui casse : `start-test-postgres.sh`, `provision-linux-sandbox-cgroup.sh`, `qualify-linux-offline-maven-index.sh` ou `mvnw` lancés sous WSL2 ou montés dans un conteneur depuis la copie Windows échouent dès la première ligne `set -euo pipefail`, et les auto-tests correspondants sont rouges localement (faux négatif de `run_gates.py`).
- **Action** : Ajouter `*.sh text eol=lf` et `mvnw text eol=lf` (et `mvnw.cmd text eol=crlf`) à .gitattributes, puis `git add --renormalize .` dans le même changement ; éventuellement un cas dans un gate existant qui refuse un `*.sh` sans règle `eol=lf`.
- **Vérification (27/12)** : Règle `*.sh` retirée de .gitattributes -> check-posix-script-eol rc=1. | check-posix-script-eol rc=0 (17 scripts, 161 fichiers) ; start-test-postgres.{ps1,sh} ne changent que par « -v ».
- **Réserve** : Réserve antérieure inchangée.

### AUD-DEP-04

**L'exception « Java 25 pour le candidat A » est devenue sans objet : `main` est en Java 21, mais deux workflows installent encore Temurin 25 et le gate la garde ouverte**

- **Statut au 27/12** : Fermé · **Changement** : PR #851 (docs, 2026-11-28)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-DEP-01 (10/10), réserve « Exception Java 25 des workflows de qualification A → B » (SUIVI.md:407)
- **Preuve d'origine** : .github/workflows/release-promotion-gate.yml:71-79 « Remove this step, and its entry in check-toolchain-baseline.py, once no candidate A is built for Java 25 » puis `java-version: '25'` ; .github/workflows/docker-upgrade-qualification.yml:59-63 idem ; scripts/quality/check-toolchain-baseline.py:105-112 « Empty this table (and remove the steps) when `main` is built for the current baseline » `PREVIOUS_JAVA = "25"` ; pom.xml:207 `<requireJavaVersion><version>[21,22)</version>` au HEAD de main (89be3fb4), et release-promotion-gate.yml:103 prend A = `github.event.pull_request.base.sha` (main)
- **Impact** : Un JDK non utilisé est téléchargé à chaque PR ; la réserve d'AUD-DEP-01 reste ouverte alors que sa condition de levée est atteinte ; tant que la table n'est pas vidée, le gate tolère qu'un workflow réinstalle Java 25.
- **Action** : Retirer les deux étapes, vider `PREVIOUS_JAVA_STEPS` (et la constante) dans check-toolchain-baseline.py et son auto-test, puis clore la réserve AUD-DEP-01 dans SUIVI.md. Si `docker-upgrade-qualification.yml` doit encore partir d'une release 1.2.0 en Java 25 en `workflow_dispatch`, le garder uniquement là, en le disant.
- **Vérification (16/12)** : `.github/` identique au 40c0128d (diff -rq --strip-trailing-cr : 0 fichier) ; aucune `java-version: '25'` ; check-toolchain-baseline rc=0 (java=21) sur copie.

### AUD-DEP-05

**Le jeton SonarCloud est dans l'environnement du build Maven du code de la PR (`./mvnw test-compile` + plugin sonar), schéma refusé pour le jeton Docker Hub par AUD-DEP-13**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #812, sprint 10 (archivé 2026-11-24)
- **Historique** : Partiel (17/11) → Partiel (19/11) → Partiel (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-DEP-13 (10/10), même famille, autre secret
- **Preuve d'origine** : .github/workflows/pr-ci.yml:544-547 `env: SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}` au niveau de l'étape ; pr-ci.yml:582-588 `./mvnw -B -ntp -DskipTests -Djacoco.skip=true test-compile org.sonarsource.scanner.maven:sonar-maven-plugin:5.1.0.4751:sonar` sur le checkout `github.event.pull_request.head.sha` (pr-ci.yml:518) ; pr-ci.yml:551-552 invite à ajouter SONAR_TOKEN aux secrets Dependabot
- **Impact** : Tout plugin Maven ou processeur d'annotations résolu par le build de la PR (en particulier une montée Dependabot d'un plugin compromis) s'exécute avec le jeton dans son environnement. Portée limitée à ce que permet le jeton SonarCloud (publication d'analyses, voire administration du projet selon son type), d'où Faible ; les forks n'ont pas le secret.
- **Action** : Séparer la compilation (`./mvnw test-compile` sans le secret) de l'analyse (`sonar:sonar` seul, `-o` hors ligne si possible) et ne poser SONAR_TOKEN que sur la seconde commande ; vérifier que le jeton est un jeton d'analyse de projet, pas un jeton utilisateur.
- **Vérification (27/12)** : Étape mvnw insérée dans le job sonar -> check-workflow-pins rc=1. | Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-06

**Suppression de `develop` : aucun déclencheur, gate ni Dependabot ne la référence encore, mais la documentation courante décrit toujours le ruleset « Protect main & develop » et des contrôles « vers main et develop »**

- **Statut au 27/12** : Fermé · **Changement** : PR #851 et #852 (docs, 2026-11-28)
- **Historique** : Fermé avec réserve (17/11) → Fermé avec réserve (19/11) → Fermé avec réserve (20/11) → Fermé avec réserve (25/11) → Fermé avec réserve (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 2 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Les 15 workflows ne déclarent que `branches: [main]` (relevé YAML de chaque `on:`) ; .github/dependabot.yml : 5 × `target-branch: "main"` ; .github/required-checks.json : rulesets « Protect main » et « Release promotion gate (main only) », `branches: ["main"]` ; occurrences restantes de `develop` dans scripts/ = fixtures d'auto-tests (test_check_ci_wiring.py:22-79, test_check_workflow_pins.py:28, test_check_single_execution.py:18, test_check_image_pins.py:48) et commentaires de mesure (check-jacoco.py:16) — sans effet ; dérive documentaire : docs/project/governance/STATUS.md:15 « (ruleset « Protect main & develop ») », docs/project/governance/ROADMAP.md:19 idem, docs/developer/quality/code-audit.md:179 « secret-scan.yml (sur chaque PR vers main et develop) », docs/developer/quality-gates.md:55 ; scripts/quality/verify-ruleset.py:51-55 apparie les rulesets GitHub par nom exact (« ruleset '…' does not exist on GitHub ») ; docs/architecture/risks/register.md:22 (R-25 « OPEN — bloque la promotion » develop → main, faute de runner self-hosted, alors que le gate tourne sur ubuntu-24.04 hébergé : .github/workflows/release-promotion-gate.yml:13)
- **Impact** : Rien ne casse dans la CI. Le risque est de lecture : un contributeur ou un agent qui suit STATUS.md croit `develop` protégée ; et si le ruleset GitHub n'a pas été renommé en « Protect main », `verify-ruleset.py` (contrôle manuel) le signalera comme absent.
- **Action** : Lancer `python scripts/quality/verify-ruleset.py` contre GitHub (et confirmer que la branche distante `develop` et toute cible `develop` des rulesets sont supprimées) ; corriger STATUS.md:15, ROADMAP.md:19 et code-audit.md:179 ; laisser l'historique figé et les fixtures d'auto-test tels quels. Clore ou réécrire R-25 au registre des risques.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation.

### AUD-DEP-08

**Portée calculée de la qualification Docker (PR #751) : un renommage d'un fichier de production vers src/test/ ou docs/ déclare la PR « non concernée », et le check exigé passe sans qualification**

- **Statut au 27/12** : Fermé · **Changement** : PR #767, compter-l-ancien-chemin-d-un-renommage-dans-la-portee (archivé)
- **Historique** : Ouvert (17/11) → Fermé (19/11) → Fermé (20/11) → Fermé (25/11) → Fermé (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances, Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 5 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : introduit par la correction d'AUD-DEP-03 (PR #751)
- **Preuve d'origine** : scripts/ci/plugin-gate.py:58 `git diff --name-only <base>...<head>` (rename detection active par défaut : seul le nouveau chemin est listé), réutilisé par scripts/ci/docker-gate.py:105 ; docker-gate.py:42-51 exclut `^[^/]+/src/test/` et `docs/` ; reproduction dans /tmp/rn/repo : `git mv minos-engine/src/main/java/com/minos/store/Cache.java minos-engine/src/test/java/com/minos/store/Cache.java` -> `git diff --name-only` liste seulement le chemin src/test, et `docker-gate.scope('pull_request', B, H, root=/tmp/rn/repo)` -> False ; scripts/ci/test_docker_gate.py : aucun cas de renommage (grep renam -> 0), 26 tests OK
- **Impact** : Une PR qui retire une classe de l'image en la déplaçant sous src/test/ ou docs/ saute la qualification Docker A -> B, et le check exigé « Docker upgrade evidence gate » passe (« non concerné »). Cela contredit la règle annoncée (« tout doute répond concerné »). Les builds Verify tournent quand même.
- **Action** : Lire le diff avec `--name-status --no-renames` (ou `--no-renames` sur `--name-only`) pour que l'ancien chemin d'un renommage ou d'une suppression compte dans la portée ; ajouter le cas « renommage src/main -> src/test » et « src/main -> docs/ » à test_docker_gate.py.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation.

### AUD-DEP-09

**Aucun gate n'exige la somme SHA-256 des distributions Maven et Gradle : supprimer `distributionSha256Sum` d'un wrapper laisse tous les contrôles verts et le wrapper exécute alors sans vérifier**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #826, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .mvn/wrapper/maven-wrapper.properties:4 et minos-intellij/gradle/wrapper/gradle-wrapper.properties:3 portent la somme, mais check-toolchain-baseline.py:71,76 ne lit le wrapper Gradle que pour distributionUrl, et `distributionSha256Sum` n'apparaît dans scripts/ que dans une fixture (test_check_toolchain_baseline.py:22). Mutation : copie sans les deux lignes -> check-toolchain-baseline, check-tools-manifest, check-workflow-pins, check-image-pins, check-current-docs rc=0. mvnw:226-247 ne vérifie que `if [ -n "${distributionSha256Sum-}" ]` : harnais local (zip factice servi en http) -> somme correcte rc=0, somme altérée rc=1 « Failed to validate Maven distribution SHA-256 », somme absente rc=0 et le faux Maven s'exécute (STUB-MAVEN-EXECUTED). Le commentaire intellij-plugin.yml:73 ne couvre que gradle-wrapper.jar (setup-gradle), pas la distribution.
- **Impact** : Une montée Dependabot ou manuelle (deux montées de wrapper dans la période : Maven 3.10.1 -> 3.10.2, Gradle 9.9.1 -> 9.9.2) qui retire ou casse la ligne n'est détectée par aucune CI : la distribution est téléchargée et exécutée sans empreinte (fail-open). Le contrôle repose sur la relecture humaine.
- **Action** : Ajouter à check-toolchain-baseline.py (ou check-tools-manifest.py) une règle : chaque wrapper doit porter exactement une ligne `distributionSha256Sum=<64 hex>` ; test rouge dans l'auto-test existant. Optionnel : vérifier que l'URL du wrapper Maven reste sous https://repo.maven.apache.org/maven2/.
- **Vérification (27/12)** : distributionSha256Sum Maven commenté -> check-toolchain-baseline rc=1. | Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). Somme Maven commentée -> check-toolchain-baseline rc=1.
- **Réserve** : Réserve antérieure inchangée.

### AUD-DEP-10

**Le contrôle d'empreinte de l'archive Maven de l'image n'est gardé que par des assertions textuelles faibles : `sha256sum -c - || true` passe tous les gates et l'archive altérée est décompressée**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (motif de shell refusé près d'une archive vérifiée)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/Dockerfile.mcp.release:174 `printf … "${MAVEN_ZIP_SHA256}" … | sha256sum -c -; \` suivi de `unzip` (:175). M29DockerAdministrationContractTest.java:161-168 n'assertent que la présence de l'ARG, de `${MAVEN_ZIP_SHA256}` et de `sha256sum -c -` (satisfait aussi par :186,194,202,211,247) ; la reprise ajoute des assertions sur `curl --continue-at - --retry` (:164-167) mais aucune sur l'ordre ni sur l'absence de `|| true`. check-tools-manifest ne lit que les ARG (test_check_tools_manifest.py:151). Harnais (bloc RUN extrait, faux curl) : copie saine -> archive saine rc=0, 1er miroir en échec puis 2e rc=0, archive altérée rc=1 sans unzip, aucun miroir rc=1 (fail-closed, aucune variable d'environnement n'intervient) ; copie avec `|| true` -> archive altérée rc=0 et unzip exécuté ; gates Python rc=0 et assertions 161-168 émulées toutes vraies (le test Java lui-même n'a pas été exécuté).
- **Impact** : Le fail-closed actuel est correct mais non protégé contre une régression d'un changement futur (surtout un réglage « pour tolérer un miroir lent » comme le #815). Une archive Maven non vérifiée est exécutée à l'indexation dans l'image admin (mvn).
- **Action** : Remplacer l'assertion :168 par une expression régulière sur la ligne Maven (`"${MAVEN_ZIP_SHA256}" … | sha256sum -c -; \\` suivie de `unzip` dans le même RUN, sans `||` ni `true`), ou déléguer à scripts/ci/fetch-verified.sh déjà testé. Idem pour Node, Coursier, scip-clang, rust-analyzer.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). `sha256sum -c - || true` -> check-tools-manifest rc=1.
- **Réserve** : Réserve antérieure inchangée.

### AUD-DEP-11

**Deux pièges récurrents des PR Dependabot ne sont écrits que dans la mémoire d'agent, ni dans le skill minos-dependency-update ni dans un gate : instantané apt au moins aussi récent que l'image, mvnw.cmd en LF dans l'index**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #828, sprint 11 (archivé 2026-11-26)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .claude/agent-memory/archgate-developer/project_audit_2026_11_15_clos.md:46-49 : « relever l'instantané apt UBUNTU_APT_SNAPSHOT … avec chaque image Temurin » et « remettre mvnw.cmd en LF quand Dependabot le réécrit en CRLF ». grep 'snapshot|instantané|mvnw.cmd' dans .claude/skills/minos-dependency-update/SKILL.md : 0 occurrence ; l'étape 5 ne parle que de gradlew.bat. Mutation : UBUNTU_APT_SNAPSHOT ramené à 20261003T000000Z (Dockerfile.mcp.release:79) -> check-image-pins, check-tools-manifest, check-current-docs rc=0 (seul M29…Test.java:151, qui fige la date exacte, divergerait, et il ne compare pas à la date de l'image) ; mvnw.cmd `i/crlf` dans l'index -> check-posix-script-eol rc=0 (il ne regarde que *.sh, mvnw et les shebangs, check-posix-script-eol.py, fonctions shebang_scripts et sélection des `.sh`). Les commits « avancer l'instantané apt au 2026-11-20 » et « garder mvnw.cmd en fins de ligne LF » montrent que les deux pièges se sont produits dans la période.
- **Impact** : Chaque PR Dependabot Docker ou Maven-wrapper risque de ne casser que tard (installation apt de l'image, candidat Windows) ; le savoir tient à une mémoire locale non versionnée avec le code.
- **Action** : Ajouter ces deux points au skill minos-dependency-update (étapes 4 et 5). Optionnel : gate comparant UBUNTU_APT_SNAPSHOT à la date de l'image (non mesurable hors ligne) et i/lf de mvnw.cmd dans check-posix-script-eol.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-12

**La documentation courante dit « wrapper Maven 3.10.0 » alors que le wrapper est en 3.10.2**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #833 et #851 (2026-11-28)
- **Historique** : Ouvert (25/11) → Fermé avec réserve (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 11 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .mvn/wrapper/maven-wrapper.properties:3 `apache-maven-3.10.2` ; docs/project/governance/STATUS.md:303 et ROADMAP.md:131 « Maven 3.10.0 avec checksum », docs/developer/quality/code-audit.md:23 « wrapper du dépôt (3.10.0 … ) », docs/user/docker-runtime.md:166 « le Maven Wrapper, qui pointe sur Maven 3.10.0 », ADR GEN-0077:113 « le wrapper télécharge Maven 3.10.0 » avec la preuve `maven-wrapper.properties:3` ; code-audit-couverture.md:15. check-current-docs.py rc=0 : aucun gate ne lie ces mentions au wrapper (dérive déjà présente à 3.10.1 au 20/11, aggravée par la montée du 3.10.2).
- **Impact** : Documentation inexacte sur la version réellement exécutée par `mvnw` ; la baseline `[3.9,4.0)` est, elle, inchangée et cohérente (pom.xml:208, AGENTS.md:15). Risque de confusion lors d'une analyse d'incident ou d'avis de sécurité.
- **Action** : Écrire « wrapper Maven 3.10.x » (ou renvoyer à maven-wrapper.properties) dans STATUS, ROADMAP, code-audit.md, docker-runtime.md ; ne pas modifier l'ADR GEN-0077 (historique) sans note.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). check-toolchain-baseline rc=0 (gradle 9.9.4, java 21, 50 lieux).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-16

**Le gate des wrappers accepte des formes de clé que mvnw ignore : `distributionSha256Sum =`, `:` ou clé indentée laissent mvnw sans vérification**

- **Statut au 27/12** : Fermé · **Changement** : PR #833, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-toolchain-baseline.py:396 (PROPERTY = ^\s*key\s*[=:]\s*value) et :401-410 acceptent ces formes (rc=0 rejoué sur copie) ; mvnw:113-117 lit `while IFS="=" read -r key value` + `case distributionSha256Sum)` : la clé `distributionSha256Sum ` (espace), `distributionSha256Sum:...` ou `  distributionSha256Sum` ne correspond pas (rejoué : sum=[<unset>]), donc mvnw:226 `if [ -n "${distributionSha256Sum-}" ]` saute le contrôle. Auto-test sans cas pour ces formes.
- **Impact** : Une PR (ou une édition Dependabot/IDE) qui reformate la ligne passe « Static invariants » alors que mvnw (Linux CI, poste) exécute l'archive Maven non vérifiée : le fail-open d'AUD-DEP-09 renaît derrière un gate vert. Risque faible (modification volontaire ou formatage rare) mais c'est exactement la classe que la règle 13 prétend fermer.
- **Action** : Aligner properties_of() sur l'analyseur de mvnw pour distributionUrl et distributionSha256Sum : exiger `^(key)=value$` sans espace ni `:` ni indentation (clé exacte avant le premier `=`), avec cas d'auto-test `Sum =`, `Sum:`, clé indentée ; ne garder la tolérance `\:` que pour gradle-wrapper.properties (analyseur Java Properties).
- **Vérification (16/12)** : Copie : `distributionSha256Sum =`, `distributionSha256Sum:` et clé indentée dans maven-wrapper.properties → rc=1 chacun (« :4 must start with `distributionSha256Sum=` »).

### AUD-DEP-17

**Gate des outils livrés : un contrôle d'empreinte placé après `tar` (nom relatif après `cd /tmp`) ou portant sur un autre fichier reste vert**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #833, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé avec réserve (29/11) → Fermé avec réserve (02/12) → Fermé avec réserve (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Rejeu : dans docker/Dockerfile.mcp.release:183-190 (RUN Node : curl -> `cd /tmp` -> `tar -xJf "${node_archive}"`), déplacer la ligne `printf ... "${NODE_LINUX_SHA256}" "/tmp/${node_archive}" | sha256sum -c -` après le tar donne check-tools-manifest.py rc=0 (verified archives=6) : names() (:389-391) cherche `/tmp/${node_archive}` et ne voit pas `${node_archive}`. Un contrôle sur `/tmp/other.gz` (Coursier) ou `/tmp/nothing.zip` (Maven) donne aussi rc=0 (limite écrite dans la docstring). Le Dockerfile actuel est correct (contrôle avant usage, :186). Recoupé par un second vérificateur.
- **Impact** : Le contrôle déplacé après usage (le cas AUD-DEP-10 « contrôle après unzip ») n'est refusé que pour les ARG dont l'usage cite le chemin absolu ; l'archive Node serait extraite avant vérification sans que le gate rougisse. M29DockerAdministrationContractTest.java:168 ne rattrape rien (simple contains).
- **Action** : Dans use_before_check_failures, comparer aussi le nom de base du fichier (basename du token, variable shell comprise) et refuser tout `cd` avant le contrôle ; exiger que le fichier du contrôle soit celui écrit par le `curl -o` du même RUN. Ajouter les cas tar relatif et fichier différent à ArchiveCheckTest.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-18

**Le pin `eol=crlf` de .gitattributes:36 n'est pas lui-même gardé : le retirer neutralise la règle i/lf des .cmd**

- **Statut au 27/12** : Fermé · **Changement** : PR #833, sprint 12 (archivé 2026-11-28)
- **Historique** : Ouvert (27/11) → Fermé (29/11) → Fermé (02/12) → Fermé (06/12) → Fermé (13/12) → Fermé (15/12) → Fermé (16/12) → Fermé (19/12) → Fermé (23/12) → Fermé (23/12) → Fermé (25/12) → Fermé (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 12 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : check-posix-script-eol.py:130-133 (pinned_eol_files) ne retient que les fichiers dont l'attribut résolu contient eol=lf/eol=crlf. Rejeu : `*.cmd text` ou `*.cmd binary` à la place de `*.cmd text eol=crlf` avec mvnw.cmd en i/crlf : rc=0, compteur 159 -> 157, aucun message ; le test « CRLF file without eol attribute » de l'auto-test fige ce comportement.
- **Impact** : La même PR peut retirer le pin et enregistrer mvnw.cmd en CRLF (le piège que la règle vise : candidat Windows refusé car arbre modifié). Visible dans le diff de .gitattributes, mais aucun garde ne l'exige.
- **Action** : Lister dans le gate une liste fermée de motifs/fichiers dont le pin est requis (mvnw.cmd, minos.cmd, minos-intellij/gradlew.bat, *.sh, mvnw) et échouer si leur attribut résolu n'est pas eol=lf ou eol=crlf.
- **Vérification (02/12)** : scripts/quality/check-posix-script-eol.py (BATCH_EXTENSIONS, batch_pin_failures) inchangé ; .gitattributes:36 `*.cmd text eol=crlf` présent. Preuve : scripts/quality/check-posix-script-eol.py (BATCH_EXTENSIONS, batch_pin_failures) inchangé ; .gitattributes:36 `*.cmd text eol=crlf` présent. Copie git saine : rc=0 (POSIX scripts=17, fichiers à fin de ligne épinglée=159, batch=3). Rouge rejoué : retrait de la ligne, `*.cmd binary`, `*.cmd text`, `*.cmd text eol=lf` → rc=1 avec « minos.cmd / mvnw.cmd: no 'eol=crlf' attribute » ; auto-test 23 cas OK.
- **Réserve** : Un .cmd/.bat sous fixtures/ est exclu par conception ; aucun n'existe. Le gate lit l'index : la copie de vérification a été commitée, donc l'index réel du poste du mainteneur n'est pas mesuré.

### AUD-DEP-19

**La règle 11 de check-toolchain-baseline ne compare pas la version d'un greffon Gradle déclaré (plugins { id(...) version }) au buildscript-gradle.lockfile ni ne vérifie que ses sommes existent**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #889 (sommes du greffon 2.20.0 retirées)
- **Historique** : Ouvert (06/12) → Fermé avec réserve (13/12) → Fermé avec réserve (15/12) → Fermé avec réserve (16/12) → Fermé avec réserve (19/12) → Fermé avec réserve (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 15 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : scripts/quality/check-toolchain-baseline.py:394-403 : DECLARED_DEPENDENCY ne lit que les dépendances `implementation("g:a:v")` et les compare à PLUGIN_LOCK (gradle.lockfile) ; PLUGIN_BUILDSCRIPT_LOCK n'est lu que pour son existence (l.372-375). Mutations rejouées sur copie : minos-intellij/build.gradle.kts `com.github.spotbugs` 6.5.15 -> 6.5.13 : rc=0 ; buildscript-gradle.lockfile 6.5.15 -> 6.5.13 : rc=0 ; retrait des sommes du composant spotbugs-gradle-plugin 6.5.15 de gradle/verification-metadata.xml : rc=0. Les sommes 6.5.12 et 6.5.13 restent dans verification-metadata.xml:218-280 à côté de 6.5.15 (la procédure supply-chain.md « Montée » étape 4 demande de relire toute somme superflue).
- **Impact** : Une montée Dependabot partielle d'un greffon (déclaration sans verrou, ou verrou sans sommes) n'est arrêtée que par le build Gradle du plugin IntelliJ à la CI ; le gate local `check-toolchain-baseline` affiche SUCCESS alors que la déclaration et le verrou divergent, et les anciennes sommes laissées en place continuent d'autoriser la version abandonnée. Aucune exploitation constatée : la PR de la montée courante est cohérente (3 fichiers à 6.5.15).
- **Action** : Étendre la règle 11 aux `id("…") version "…"` du bloc plugins et au buildscript-gradle.lockfile (déclaration = verrou), exiger au moins une somme SHA-256 par coordonnée du buildscript lock, et retirer les sommes 6.5.12/6.5.13 devenues sans objet.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide). check-toolchain-baseline rc=0 (gradle 9.9.4, java 21, 50 lieux).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation ; réserve antérieure inchangée.

### AUD-DEP-20

**La montée majeure sonarqube-scan-action v8.5.1 -> v9.0.0 (#919) laisse supply-chain.md décrire l'ancienne action, son commit et ses garanties**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : .github/workflows/pr-ci.yml:746 `SonarSource/sonarqube-scan-action@df8fcbf68e4d0aa897a60b23717c13dec6bfe079 # v9.0.0` (v19 : 70bad232… # v8.5.1) et commentaire :741-743 inchangé ; docs/developer/supply-chain.md:268 « Action du scanner retenue le 2026-11-24 : `v8.5.1`, commit `70bad232163b09d998ea0707ee80c0ec80798c16` … scanner CLI (version 8.5.0.16571 par défaut) … `skipSignatureVerification` garde sa valeur par défaut, `false` ». Aucun gate ne lie ce paragraphe au workflow : check-current-docs, check-workflow-pins rc=0 ; mutation `# v8.5.1` mis sur la SHA v9 -> check-workflow-pins rc=0 (le commentaire de version n'est jamais comparé). Absent de findings-19.json (0 occurrence de v8.5.1 / 70bad232).
- **Impact** : L'action qui reçoit SONAR_TOKEN change de version majeure sans que la relecture écrite (avis de sécurité, vérification de signature du scanner, découpage des arguments sans shell) soit refaite ; la documentation affirme des garanties mesurées sur une autre version.
- **Action** : Relire les notes de version de la v9.0.0 (entrées, défaut de skipSignatureVerification, version du scanner CLI, avis GHSA) et réécrire supply-chain.md:268 avec la nouvelle version et le commit résolu ; éventuellement ajouter à la règle Sonar de check-workflow-pins (ou à check-current-docs) l'égalité entre la SHA du workflow et celle citée dans supply-chain.md.
- **Vérification (27/12)** : Version de sonarqube-scan-action remise à v8.5.1 -> rc=1. | `# v8.5.1` posé sur l'action Sonar v9 -> check-workflow-pins rc=1.
- **Réserve** : Réserve antérieure inchangée.

### AUD-DEP-21

**Changement de glibc de l'image pgvector 1.0.0 (#914) : MINOS ne détecte ni la version de collation périmée ni l'extension vector non mise à jour ; la reprise est une procédure manuelle**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #925 (sprint 20), changement archivé le 2026-12-23
- **Historique** : Ouvert (23/12) → Fermé avec réserve (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : M · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 20 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/compose-mcp.connected.yaml:359 passe de `pgvector/pgvector:0.8.7-pg17@…` à `1.0.0-pg17@sha256:5b07d56d…` ; docs/user/docker-runtime.md:372-405 (nouvelle section) : « MINOS ne reconstruit pas ces index lui-même » (:380), REINDEX DATABASE / REFRESH COLLATION VERSION / ALTER EXTENSION vector UPDATE à lancer à la main (:392-402) ; production-installation.md:527 et supply-chain.md:161 y renvoient. Aucun code ne lit `datcollversion`, `pg_database_collation_actual_version` ni `extversion` (rg sur *.java, *.ps1, *.sh, *.py : 0) ; le migrateur ne fait que `CREATE EXTENSION IF NOT EXISTS vector` (minos-storage/…/PostgresSchemaMigrator.java:49), qui ne met pas à jour une extension existante. Les clés primaires sont en partie textuelles (PostgresSchemaMigrator.java:89 `PRIMARY KEY(project_id, snapshot_id)` avec snapshot_id text, :103 `stable_key text`) et l'explorateur pagine par `ORDER BY stable_key` (docs/developer/semantic-explorer.md:43). Mutation : section entière retirée de docker-runtime.md -> tous les gates de chaîne d'approvisionnement et check-current-docs rc=0. Dependabot n'ignore pas les majeures pgvector (.github/dependabot.yml:81-93, pas de bloc ignore) : la majeure 1.0 a été prise volontairement.
- **Impact** : Après une mise à niveau du runtime Docker sur une base existante, si l'opérateur ne lit pas la section, les index sur du texte restent rangés selon l'ancienne glibc (recherches ou unicité pouvant manquer une ligne) et l'extension reste en 0.8.7, sans diagnostic MINOS : seul un WARNING PostgreSQL à la connexion, que le client JDBC ne remonte pas.
- **Action** : Faire lire par `doctor` / l'action Status du runtime Docker (et par le script d'Upgrade) `datcollversion` contre `pg_database_collation_actual_version(oid)` et `extversion` contre `default_version` de pg_available_extensions, et rendre un diagnostic actionnable qui renvoie à la section ; ajouter ce contrôle à la qualification A→B (qualify-docker-upgrade.ps1) pour qu'une PR d'image qui change de glibc le montre. À défaut, écrire cette limite dans un ADR (Docker / stockage).
- **Vérification (27/12)** : PostgresSchemaMigrator ne change que par le classement de l'échec (:68-69) ; contrôle de version PostgreSQL de mcp-lifecycle.ps1 hors du delta.
- **Réserve** : Réserve antérieure inchangée ; tests PowerShell sautés.

### AUD-DEP-22

**Cache Maven (#923) : la règle « seul Verify écrit, sur main » n'est tenue par aucun gate, et supply-chain.md omet l'exception de release-windows.yml**

- **Statut au 27/12** : Fermé avec réserve · **Changement** : PR #937 (tenir-la-regle-d-ecriture-du-cache-maven), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici
- **Historique** : Ouvert (23/12) → Fermé avec réserve (25/12) → Fermé avec réserve (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé (un vérificateur)
- **Sprint** : 21 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/supply-chain.md:274 « `Verify` … est le seul à écrire … Les autres workflows portent `cache-read-only: true` » ; or .github/workflows/release-windows.yml:130-134 (`cache: maven`, sans cache-read-only ; workflow_dispatch depuis main) écrit le cache Windows — exception écrite seulement dans .claude/rules/workflows-ci.md:18. Aucune occurrence de cache-read-only, cache/restore ni restore-keys dans scripts/. Mutations sur copie git-initialisée : `cache-read-only: true` retiré de m0-java-ci.yml:34 ; pr-ci.yml:480 mis à `false` (écriture depuis une PR) ; repli de windows-installer.yml remplacé par `actions/cache` (restaure et enregistre) -> check-workflow-pins, check-ci-wiring et run_gates.py --fast 33/33 restent verts.
- **Impact** : Pas d'empoisonnement de main : GitHub cloisonne une entrée écrite par une PR à sa référence (supply-chain.md:282). Mais la garantie de fiabilité qui motive #923 (entrée immuable complète, écrite par `clean verify`) repose sur la relecture : un workflow de main qui perd `cache-read-only: true`, ou release-windows lancé avant le Verify Windows d'un nouveau POM, fige une entrée incomplète sous la clé exacte ; la page affirme une règle sans exception que le code ne suit pas.
- **Action** : Ajouter à check-workflow-pins.py une règle : toute étape actions/setup-java à `cache: maven` porte `cache-read-only: true`, sauf le job Verify de pr-ci.yml (expression exacte sur refs/heads/main) et l'exception nommée release-windows.yml ; aucun `actions/cache` (save) dans un workflow pull_request ; auto-test rouge sur les trois mutations. Écrire l'exception release-windows (et pourquoi elle est sans risque : CI exact-head exigé avant) dans supply-chain.md:274.
- **Vérification (27/12)** : cache-read-only passé à false dans code-audit.yml -> rc=1. | `cache-read-only: false` dans verify -> check-workflow-pins rc=1 (pr-ci.yml:471).
- **Réserve** : Réserve antérieure inchangée.

### AUD-DEP-23

**Deux dérogations OSV (glob, undertow-core) expirent le 2027-01-15 sans réévaluation planifiée ; le suivi n'en cite qu'une**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé pour les dates et le check ; versions corrigées d'undertow non vérifiables (Maven Central et OSV inaccessibles) ; contre-relu le 27/12
- **Sprint** : 33 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Échéance de la dérogation glob déjà notée comme tâche manuelle dans l'état du 25/12 ; celle d'undertow n'y est pas.
- **Preuve d'origine** : minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/osv-scanner.toml:7 (GHSA-c6wh-w8c3-cv3g, glob 7.2.3) ; minos-intellij/osv-scanner.toml:14 et sa copie gradle/osv-scanner.toml:14 (undertow-core 2.4.4.Final, encore dans buildscript-gradle.lockfile:39). « Dependency vulnerability gate / osv-scan » est un check exigé (.github/required-checks.json:10). etat.md du 25/12:163 parle de « la dérogation OSV » au singulier et SUIVI.md:372 ne cite que glob ; aucune mention dans AUDIT-S30-S32.json ni ROADMAP.md. Registre npm lu le 27/12 : scip-python 0.6.8 est toujours la dernière version et demande glob ^7.2.0, donc la dérogation glob ne peut pas tomber par une montée.
- **Impact** : Passé l'échéance, osv-scan signale de nouveau les deux avis et bloque toute PR, sans rapport avec son contenu. L'expiration est voulue et documentée (supply-chain.md:185, :329) ; ce qui manque est une action planifiée avant la date.
- **Action** : Avant le 2027-01-15 : vérifier s'il existe une version corrigée d'undertow-core ou une montée des greffons Gradle, puis renouveler ou retirer chaque dérogation avec une nouvelle date et sa raison ; inscrire les deux échéances au suivi. À traiter en premier : l'échéance ne dépend pas du reste du sprint.
- **Vérification (27/12)** : Constat ouvert le 27/12.

## Info

### AUD-SEC-06

**minos-explorer (nouveau) : la frontière HTTP locale tient — liaison loopback, Host/Origin/Sec-Fetch-Site, jeton 256 bits comparé en temps constant, CSP stricte, front sans innerHTML**

- **Statut au 27/12** : Info · **Changement** : PR #781 (codes d'erreur fermés, libellés français), #788
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : ListeningPolicy.java:54-66,69-80 (127.0.0.1 et ::1 ; 0.0.0.0 seulement si variable interne + MINOS_RUNTIME_LOCATION=docker + marqueur de conteneur) ; RequestGuard.java:161-181 (Host exact parmi 3 noms avec port -> anti DNS rebinding ; Origin exact ; Sec-Fetch-Site cross-site refusé hors lecture de page ; jeton exigé pour /api/) ; SessionToken.java:32-51 (SecureRandom 32 octets, MessageDigest.isEqual, toString masqué) ; ExplorerServer.java:51-53,338-347 (CSP default-src 'none', frame-ancestors 'none', nosniff, no-store, no-referrer, CORP/COOP ; aucun en-tête CORS) ; :175-177 (jeton en fragment d'URL) ; :44,300-307 (corps borné 512 Kio) ; JsonObjectReader.java:13-14 (objet plat, 16 membres) ; WebResources.java:410-432 (ensemble fermé de ressources) ; app.js:2,5-11,59-66,80-84 (textContent uniquement, regex stricte du jeton, sessionStorage, credentials omit) ; ExplorerSession.java:71-74 (refus en mode équipe) ; LocalSourceReader.java:212-256 (source lue via ConfinedFileOpener depuis le fileId de l'index, jamais de la requête)
- **Impact** : Aucun : à conserver. Évite une « correction » qui ajouterait CORS, un cookie de session ou une écoute non loopback.
- **Action** : Aucune ; conserver les tests ExplorerRoutesTest/ExplorerServerTest qui verrouillent Host, Origin et jeton.
- **Vérification (27/12)** : minos-explorer inchangé. LocalSourceReader : lecture confinée inchangée, contrôle de racine resserré (getRoot() != null, couvre les chemins Windows relatifs à un lecteur).
- **Réserve** : Coût mémoire par ligne : AUD-SEC-26.

### AUD-SEC-07

**Mode conteneur de minos-explorer : port joignable par les autres conteneurs des réseaux minos-runtime/minos-explorer-ingress et sortie réseau ouverte — limites documentées, le jeton reste la barrière**

- **Statut au 27/12** : Info · **Changement** : PR #777 (taille du scratch PostgreSQL paramétrable), Dependabot pgvector
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/compose-mcp.connected.yaml:129 (MINOS_EXPLORER_CONTAINER_LISTEN: enabled), :145 (networks), :148-149 (publication 127.0.0.1 hôte seulement), :543-549 (réseau ingress non interne) ; docs/user/docker-runtime.md:385-395 (« Sortie réseau non coupée », « Autres conteneurs ») ; docs/architecture/adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md:29,46
- **Impact** : Un conteneur compromis du même réseau peut forger Host mais pas le jeton ; risque accepté et documenté.
- **Action** : Aucune immédiate ; si le service est qualifié, envisager une politique d'egress (réseau interne + proxy) comme pour minos-mcp.
- **Vérification (27/12)** : Aucun fichier de .github/, POM, compose, Dockerfile, wrapper, verrou ni dérogation ne change entre 641f638a2 et 7380c26c (git diff --stat vide).
- **Réserve** : Statut reconduit sur fichiers inchangés, sans nouvelle mutation.

### AUD-SEC-08

**Voie WSL2 (nouvelle) : environnement en liste d'autorisation, wsl.exe absolu, scope systemd, sortie bornée, provider sous bac à sable Linux et artefact revérifié par empreinte**

- **Statut au 27/12** : Info · **Changement** : PR #772 (AUD-PERF-07 : empreinte de provenance réutilisée, copie hachée au vol)
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : minos-runtime-local/src/main/java/com/minos/runtime/local/wsl/WslCommandEnvironment.java:25-43 (6 clés, PATH=System32, WSLENV vide, passage par sanitize) ; ProcessWslCommandRunner.java:33-37,80-92 (exécutable absolu, stderr écarté, stdout ≤ 1 Mio) ; WslIndexWorker.java:84-91 (nom de distribution validé), :149-151 (DENY exigé), :198-203 (commande sans shell) ; WslLinuxWorker.java:129-133 (refus sans sandbox cgroup délégué) ; WslIndexerExecutor.java:79-83,119-157 (bundle accepté par le magasin vérifié, provenance, copie privée et SHA-256 recontrôlé). Réserve : WslIndexWorker.java:200 lance `java` résolu par le PATH de la distribution, qui est la frontière de confiance de SEC-0079.
- **Impact** : Aucun constat ; la distribution WSL est de confiance par décision (ADR SEC-0079).
- **Action** : Aucune.
- **Vérification (23/12)** : L'Info tient : dans WslIndexerExecutor.java, WslRoutedRuntimes.java, LocalWslIndexingRoute.java et WslIndexingRoute.java, le diff ne touche que les références d'ADR en commentaire (SEC-0079 → SEC-0074), avec le même nombre de lignes. WslCommandEnvironment, ProcessWslCommandRunner et WslIndexWorker sont absents de diff-names.txt : la liste d'autorisation de l'environnement, wsl.exe absolu et la commande sans shell sont inchangés.
- **Réserve** : La réserve « java résolu par le PATH de la distribution » est maintenue. La frontière de confiance est maintenant décrite par SEC-0074 ; SEC-0079 est archivé sous docs/project/history/adr/.

### AUD-SEC-09

**SQL : aucune concaténation de valeur ; toutes les requêtes sont paramétrées et les identifiants de schéma passent par enquoteIdentifier / format('%I')**

- **Statut au 27/12** : Info · **Changement** : PR #769 (AUD-PERF-05 : relecture conditionnée au snapshot réservé)
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : rg 'createStatement|execute(Query|Update)?("..."+' -> une seule occurrence hors pooling : minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:21-50 (enquoteIdentifier, set_config paramétré, `format('CREATE SCHEMA IF NOT EXISTS %I', ...)`) ; rg sur concaténations '"...WHERE/FROM/VALUES..." + var' dans storage/application/engine -> aucune ; PostgresStorageRetentionService.java:45-66 (blocs de texte + setObject/setInt)
- **Impact** : Aucun.
- **Action** : Aucune.
- **Vérification (27/12)** : Le delta de PostgresSchemaMigrator et PostgresConnectionFactory n'ajoute aucune requête SQL. | PostgresSchemaMigrator : le diff ne change que le type d'exception (PostgresOpenFailures) ; un seul createStatement, :27. Le message public ne porte que le code de cause.

### AUD-SEC-10

**Inspection pgAdmin : rôle minos_inspect en lecture seule par privilèges (liste fermée de tables, projects sans root_value), secrets en fichiers, port publié sur la boucle locale**

- **Statut au 27/12** : Info · **Changement** : PR #777 (mcp-lifecycle.ps1 : validation de MINOS_MCP_SCRATCH_SIZE)
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Sécurité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docker/scripts/mcp-lifecycle.ps1:780-842 (REVOKE ALL puis GRANT SELECT sur 5 tables + colonnes de projects ; NOSUPERUSER, CONNECTION LIMIT 8 ; refus si membre d'un autre rôle ou propriétaire d'objet) ; docker/compose-mcp.connected.yaml:488-518 (mots de passe par *_FILE en bind lecture seule, `127.0.0.1:${MINOS_PGADMIN_PORT}:8080`, cap_drop ALL, read_only)
- **Impact** : Aucun ; noter que semantic_documents expose le contenu indexé du code à l'utilisateur pgAdmin (voulu).
- **Action** : Aucune.
- **Vérification (27/12)** : Rôle minos_inspect et compose hors du delta ; seul Get-PropertiesLineValue change dans mcp-lifecycle.ps1.

### AUD-QUA-07

**Hygiène de base toujours solide et mesurée : 0 TODO/FIXME, 0 printStackTrace, 41 catch vides tous commentés, 0 cast générique ni type brut, duplication Java inférieure à 1 %, 13 méthodes de plus de 80 lignes (16 au 10/10), gates qualité verts**

- **Statut au 27/12** : Info · **Changement** : PR #784 (codec découpé), #786, rejeu des comptages
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Qualité · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-QUA-12 (10/10) ; AUD-QUA-07 (10/10) sans aggravation (13 méthodes de plus de 80 lignes contre 16 ; CodeSearchService.search 120 l., sandboxPlan 104 l., LocalIsolatedIndexWorker.execute 109 l. toujours présentes)
- **Preuve d'origine** : Commandes listées. TODO|FIXME|XXX|HACK hors tests -> 0 ; printStackTrace -> 0 ; @SuppressWarnings en production -> 4, tous ("deprecation") ; NOSONAR Java -> 4 lignes, toutes nominatives (DistributedArtifactBundleStore.java:199, ScipSymbolSnapshotImporter.java:169, ProjectGitQuery.java:24,26) ; catch vides : 41, chacun avec un commentaire de justification (38 au 10/10, par ex. PostgresConnectionFactory.java:582, LinuxCgroupJob.java:781) ; catch (RuntimeException|Exception|Throwable) : 85, les plus denses étant des nettoyages qui agrègent les échecs (ProjectMutationIndexStateStore.java:214-233, RemoteIndexingUseCase.java:224-250) ou la classification des interruptions (IndexingRunExecutor.java:108 -> persistTerminalFailure :558-583) ; System.out/err hors CLI : 0 (seulement lanceurs CLI/MCP) ; casts `(Map<..>)` et types bruts : 0 ; duplication : 193 débuts de fenêtres de 10 lignes dupliqués sur 53 636 lignes utiles ; Python : 97 scripts, 0 `except:` nu, 0 `except Exception: pass`, 0 shell=True ; PowerShell : 101/106 avec $ErrorActionPreference='Stop', les 5 autres étant des bibliothèques dot-sourcées (scripts/lib/MinosExitCode.ps1:1). Plus gros fichier : SnapshotBinaryCodecSupport.java, 1 106 lignes (le 10/10 notait « aucun fichier > 1 040 ») ; cohérent (un codec, 70 méthodes, requalification des erreurs d'intégrité soignée :221-245).
- **Impact** : Ces catch commentés et ces relances sans cause sont une doctrine (pas de chemin dans les sorties, fail-closed). Un outil ou un relecteur qui les « corrigerait » en masse ferait réapparaître des fuites de chemin ou des contrôles qui s'ouvrent au lieu de refuser. Les seuls écarts relevés sont AUD-QUA-01, 02 et 05.
- **Action** : Aucune correction. Surveiller SnapshotBinaryCodecSupport : au prochain format, extraire lecture et écriture par version plutôt que de faire grossir le fichier.
- **Vérification (27/12)** : Le delta PostgreSQL n'ajoute ni catch vide ni sortie directe ; le catch du migrateur relance un type classé. | 0 TODO/FIXME/XXX/HACK, 0 printStackTrace, 4 @SuppressWarnings (deprecation), 7 lignes NOSONAR (6 au 25/12).
- **Réserve** : 17 méthodes de plus de 80 lignes selon mon script (16 au 641f638a2, même script) ; le « 13 » d'origine vient d'un autre décompte. Catch vides non recomptés.

### AUD-TST-11

**La voie WSL2 n'a aucun test bout en bout en CI : tous ses tests simulent wsl.exe ; la qualification réelle est manuelle (décision documentée)**

- **Statut au 27/12** : Info · **Changement** : PR #772 (WslIndexerExecutorTest ajouté)
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/java-indexing-via-wsl.md:119-120 « Aucun test de CI n'exécute une vraie distribution WSL2 : la qualification sur un poste réel… dans le dossier de capacité » ; minos-runtime-local/src/test/java/com/minos/runtime/local/wsl/ (10 classes, sorties factices) ; WslLinuxWorkerTest.java:134 @EnabledOnOs(LINUX)
- **Impact** : Borné : le worker Linux est exécuté réellement sous bac à sable sur le runner Linux ; seule la traversée wsl.exe reste non prouvée en CI. À ne pas « corriger » en ajoutant un test conditionnel à l'hôte.
- **Action** : Conserver ; rejouer la qualification manuelle à chaque changement de WslCommandEnvironment/ProcessWslCommandRunner et la dater dans le dossier de capacité.
- **Vérification (25/12)** : Aucun fichier de minos-runtime-local/…/wsl dans diff-names.txt. Les nouveaux tests Windows de scip-java (ManagedScipProviderRuntimeManagerToolchainTest, @EnabledOnOs(WINDOWS)) simulent cs par un faux outil. La décision documentée tient.
- **Réserve** : Non rejoué.

### AUD-TST-12

**Ce qui tient : 0 @Disabled, 0 Mockito, 4 315 méthodes de test, 36 classes PostgreSQL réelles exigées en CI Linux, confinement en mode requis sur les deux OS, explorateur couvert côté sécurité, 62/62 gates verts et tous les test_*.py câblés**

- **Statut au 27/12** : Info · **Changement** : rejeu complet au HEAD acd79cb8
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Tests · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : rg '@Disabled' -> seulement @DisabledOnOs motivés (6) ; rg 'org.mockito' -> 0 ; 4 315 @Test/@ParameterizedTest ; .github/workflows/pr-ci.yml:409 (-Dminos.postgresql.tests.required=true … -Dminos.sandbox.tests.required=true) et :425 ; minos-explorer/src/test/java/com/minos/explorer/ExplorerServerTest.java (18 tests : Host, Origin, Sec-Fetch-Site, jeton, CORS, en-têtes, corps borné, délai, concurrence, slowloris) et ExplorerUnitsTest.java:43-89 ; /home/claude/audit/work/gates.log « 62/62 gates passent. EXIT 0 » ; 28 test_*.py référencés dans pr-ci.yml ou run_gates.py ; méthodes sans assertion apparente (36) toutes vérifiées : assertions déléguées à des aides (CliArgumentRules.check, refusedBy, resolve)
- **Impact** : Base de tests saine : les constats ci-dessus sont des réserves ciblées, pas un défaut de discipline.
- **Action** : Aucune ; garder ces invariants (mode requis, interdiction des sauts silencieux) comme référence pour les nouveaux modules.
- **Vérification (23/12)** : Pour la partie chaîne d'approvisionnement : 33/33 gates `run_gates.py --fast` rc=0 et check-ci-wiring rc=0 (64 auto-tests câblés dans `invariants`, 37 gates avec auto-test, 8 en GATES_WITHOUT_SELF_TEST).
- **Réserve** : Décomptes de tests Java (4 315, 36 classes PostgreSQL) non recomptés dans ma part.

### AUD-ARC-10

**Ce qui tient, à ne pas « corriger » : graphe de modules acyclique et conforme aux POM, garde vert avec 252 auto-tests, aucune arête d'import sans dépendance déclarée, explorateur correctement isolé**

- **Statut au 27/12** : Info · **Changement** : PR #779-#788, #791 (sprints 7-8) ; rejeu des gardes
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Architecture · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-ARC-14 (10/10), toujours vrai
- **Preuve d'origine** : `python3 -I scripts/architecture/check-module-boundaries.py` -> M21 SUCCESS (14 modules, 648 sources, 0 cycle de packages, 72 packages chacun dans un seul module, 0 site de lancement de processus dans domain/engine/application) ; `python3 -I scripts/architecture/test_check_module_boundaries.py` -> 252 tests OK ; graphe reconstruit (/tmp/architecture/graph.py, imports com.minos.* de src/main) : aucune arête d'import sans <dependency> ; minos-explorer/src/main n'importe que minos-application (7) et minos-domain (1), minos-engine en portée test seulement (minos-explorer/pom.xml:35-48) ; ModuleArchitectureTest.java:242-277 (explorateur sans adaptateur de stockage ni autre surface, seul module à utiliser com.sun.net.httpserver, seul ExplorerLaunchRouteProvider l'atteint) ; mutation sur copie (/tmp/architecture/mut) : un import de com.minos.runtime.local.wsl.WslIndexerExecutor ajouté dans minos-provider-scip fait échouer A13 ; projection 2D derrière le port SemanticProjectionStore fourni par la racine de composition (DefaultMinosApplicationComposer.java:167), cache fichier pour les deux backends décidé (openspec/changes/archive/2026-11-14-projeter-l-index-semantique-en-2d/design.md:129-130, D3)
- **Impact** : Le risque de dérive des frontières entre modules est borné par deux mécanismes indépendants (sources et bytecode). Les packages wsl et distributed de minos-runtime-local ne sont pas dans A10, mais seuls minos-bootstrap et minos-app peuvent les nommer : A13 refuse un adaptateur et A2 une surface.
- **Action** : Aucune ; conserver ces gardes lors de la réduction de leur coût (AUD-ARC-04). Optionnel : ajouter wsl et distributed à RUNTIME_LOCAL_GUARDED_PACKAGES pour borner aussi ce que la racine de composition en nomme.
- **Vérification (25/12)** : Sur copie git-initialisée du 641f638a : check-module-boundaries.py rc=0 (modules=14, sources=682 contre 681 au 1b44da71, la seule différence étant HostedAuditChainException dans minos-engine). Les 8 fichiers d'auto-tests de scripts/architecture passent (77+111+54+88+47+70+63+3 = 513 tests). Mutation : une classe sous com.minos.hosted dans minos-storage donne rc=1 (A14, nouvelle racine de paquet).
- **Réserve** : Le garde ne lit pas les imports Java : un import com.minos.hosted.* ajouté dans minos-domain laisse rc=0, et seul javac/Maven le refuserait (minos-domain ne dépend pas de minos-engine). C'est cohérent avec sa conception (POM + règles), pas une régression.

### AUD-ARC-21

**La façade et le catalogue MCP grossissent sans cliquet : 4 accesseurs et 5 outils de plus en deux jours, deux constructeurs de câblage au-delà de 80 lignes**

- **Statut au 27/12** : Info · **nouveau 27/12**
- **Historique** : Info (27/12)
- **Sévérité** : Info · **Axes** : Architecture · **Effort** : M · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Suite d'AUD-ARC-02 (réserve : la façade reste un point d'accès unique).
- **Preuve d'origine** : Entre 641f638a2 et 7380c26c : méthodes publiques de MinosApplication 26 → 30 (même grep aux deux commits), TOOL_COUNT 31 → 36, MinosMcpTools.java 523 → 634 lignes, MinosApplicationMcpBackend.java 474 → 603, MinosCli.java 399 → 440. Méthodes de plus de 80 lignes, même script aux deux commits : 16 → 17 ; le constructeur de MinosApplication passe le seuil (82), celui de MinosCli va de 87 à 101. A11 ne limite que les types du moteur nommés par la façade, pas son nombre d'accesseurs.
- **Impact** : Chaque cas d'usage ajoute un accesseur, un composant de Queries, un paramètre et un champ de Builder CLI, et pour le MCP un schéma, un record, une méthode d'interface et une entrée de catalogue. Aucun défaut de comportement ni de frontière.
- **Action** : Rien d'urgent. Au prochain lot d'outils, regrouper les accesseurs par famille et découper le catalogue MCP par famille.
- **Vérification (27/12)** : Observation du 27/12, sans action.

### AUD-PERF-12

**Ce qui tient dans l'explorateur et la projection : calcul hors requête, réponses bornées, front léger, recherche pgvector exacte décidée**

- **Statut au 27/12** : Info · **Changement** : PR #781 (libellés français dans app.js)
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Performance · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-PERF-14 (10/10) pour pgvector
- **Preuve d'origine** : SemanticProjectionService.java:96-122 : aucune route ne calcule de projection, points paginés `limit` 1..5 000 ; FileSemanticProjectionStore.java:87-97 projection décodée une fois et mise en cache par empreinte taille/date ; ExplorerServer.java:44-48 corps ≤ 512 Kio, 4 appels API simultanés, délai 30 s, temps de lecture/écriture bornés ; SemanticCorpusQueryService.java:39-47 pages ≤ 200, voisins ≤ 200, balayage filtré ≤ 2 000 ; FileSemanticVectorStore.java:220-251 vectorPage avec point de reprise (pas de relecture quadratique en stockage local) ; PostgresSemanticReadQueries.java:282-288 similarité avec `ORDER BY ... LIMIT ?` ; PostgresSchemaMigrator.java:97 colonne `embedding vector` sans dimension ni index ANN, choix ADR 0031 § 8 déjà noté par AUD-PERF-14 ; front : app.js 31,8 Ko, index.html 4,4 Ko, app.css 5,0 Ko, sans dépendance (wc -c).
- **Impact** : Évite de « corriger » ce qui est déjà borné : la projection n'est pas recalculée par requête et sa complexité de lecture est O(page).
- **Action** : Aucune ; si un index HNSW est un jour justifié par mesure, prévoir d'abord la migration vers `vector(n)`.
- **Vérification (27/12)** : Aucun fichier de production de l'explorateur, de la projection ni de SemanticCorpusQueryService modifié.
- **Réserve** : Non mesuré.

### AUD-DEP-07

**Ce qui tient (à ne pas « corriger ») : 104 usages d'actions épinglés par SHA, aucun `pull_request_target`, permissions minimales, gates de chaîne d'approvisionnement verts, verrous npm sans avis, veille des outils fail-closed**

- **Statut au 27/12** : Info · **Changement** : PR #795 (fetch-verified.sh, repli Apache dans Dockerfile.mcp.release), Dependabot #752-#756
- **Historique** : Info (17/11) → Info (19/11) → Info (20/11) → Info (25/11) → Info (27/11) → Info (29/11) → Info (02/12) → Info (06/12) → Info (13/12) → Info (15/12) → Info (16/12) → Info (19/12) → Info (23/12) → Info (23/12) → Info (25/12) → Info (27/12)
- **Sévérité** : Info · **Axes** : Dépendances · **Effort** : S · **Confiance** : confirmé
- **Sprint** : hors sprint · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : AUD-DEP-17 (10/10)
- **Preuve d'origine** : check-workflow-pins.py → `SUCCESS (external uses=104, runs-on=29, Inno=6.7.1)` ; check-image-pins.py → `SUCCESS (files checked=4)` (FROM et défauts compose en `image:tag@sha256`) ; check-toolchain-baseline.py → `SUCCESS (gradle=9.9.0, java=21, places ... =38)` ; check-ci-wiring.py → `SUCCESS (required checks resolved=8 ...)` ; check-single-execution.py, check-tools-manifest.py (11 composants), check-compose-limits.py → SUCCESS, et leurs 7 auto-tests OK ; aucun `pull_request_target` dans .github/workflows ; tous les `actions/checkout` en `persist-credentials: false` ; écritures (`contents: write`, `id-token`, `attestations`) limitées aux jobs `publish` de release-windows.yml et intellij-plugin-release.yml, conditionnés à `refs/heads/main` (release-windows.yml:55) ; entrées `workflow_dispatch` passées par `env:` (release-windows.yml:24-33) ; .mvn/wrapper/maven-wrapper.properties et minos-intellij/gradle/wrapper/gradle-wrapper.properties avec `distributionSha256Sum` ; pom.xml:207-209 enforcer Java [21,22), Maven [3.9,4.0), `requirePluginVersions` ; minos-intellij/build.gradle.kts:7-8,51-52 `LockMode.STRICT` + gradle/verification-metadata.xml:4 `verify-metadata true` ; Dockerfile.mcp:48 et Dockerfile.mcp.release:70,382 `USER 10001:10001`, compose `cap_drop: [ALL]`, `no-new-privileges`, `read_only`, ports publiés sur 127.0.0.1 seulement, secrets par `*_FILE` ; téléchargements de l'image vérifiés par `sha256sum -c` (Dockerfile.mcp.release:164,176,184,192,201,237) et `npm ci --ignore-scripts` (:218,222) ; `npm audit --package-lock-only` sur les deux verrous embarqués → `found 0 vulnerabilities` ; check-embedded-tools-advisories.py sans accès OSV → code 2 « No verdict was reached: this is not 'no advisory' » ; embedded-tools-advisory-waivers.json : `waivers: []`
- **Impact** : Le risque de chaîne d'approvisionnement CI/CD est borné par ces garde-fous ; les « simplifier » (tags flottants, retrait de persist-credentials, digests) rouvrirait des constats fermés.
- **Action** : Aucune ; conserver.
- **Vérification (27/12)** : check-workflow-pins rc=0 (112 usages, 30 runs-on), check-image-pins rc=0 (4 fichiers), check-tools-manifest, check-compose-limits, check-ci-wiring rc=0.

## Documentation

### AUD-DOC-01

**Le dossier arc42, présenté comme courant, décrit un état dépassé, dont un retour arrière « au JAR précédent » que la base migrée refuse**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Moyenne · **Axes** : Documentation · **Effort** : M · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Partiel : diagrams/README.md déclare que le seul diagramme Docker du § 7.3 n'a pas été relu, et deployment-native.md relève « v2 » sans corriger arc42.
- **Preuve d'origine** : docs/architecture/README.md:4-5 présente le dossier comme celui de la 1.4.0-SNAPSHOT (« Dernière mise à jour : 2026-12-01 »). (1) docs/architecture/arc42/08-concepts-transverses.md:136 « Rollback : revenir au JAR précédent suffit ; les snapshots sont compatibles descendants », contredit par docs/user/release-notes/unreleased.md:7-16 (base au schéma 7 refusée par un MINOS antérieur, index-v3.bin invisible pour lui) et docs/user/production-installation.md:288 (retour = sauvegarde de la base). (2) « codec v2 » / « Fichier binaire v2 » : 08:34, 08:102, 07-vue-deploiement.md:147 ; KnowledgeSnapshotCodecs.java:12 « New snapshots are written in V3 ». (3) « Advanced Installer » : 04:62, 07:13, 08:135 ; l'installateur est Inno Setup (packaging/windows/minos-installer.iss.template). (4) Parité Docker « non encore acquise » / « en cours », y compris l'indexation autonome en conteneur : 02:62, 07:16, 07:100 ; aucun provider n'indexe en conteneur, par décision (SEC-0074, register.md R-13). (5) 03:28 Go, Rust, C/C++, .NET, Python « Futurs providers » : product-facts.md les liste qualifiés. (6) 04, liste des modules sans minos-explorer (14 modules au pom.xml:24-37), et 01:19 « ni un serveur HTTP » sans l'exception ARCH-0082 que porte 05. (7) 08:106-107 place empreintes et état d'index dans minos-application ; ils sont dans minos-storage (FileProjectFingerprintSnapshotStore, FileIndexStateStore). (8) 12-glossaire.md:11 cite DEFINITIONS, IMPLEMENTATIONS, CALL_RELATIONSHIPS et :34 PARTIAL, absents d'IndexerCapability et de ResolutionStatus (PARTIALLY_RESOLVED). — Correction de la contre-relecture : Point (2) : V2 reste écrit pour un snapshot qui porte un surrogate isolé (KnowledgeSnapshotCodecs.java:12-13) ; le format courant est bien V3. Les autres points tiennent, renvois SEC-0074 et R-13 compris.
- **Impact** : Un mainteneur qui suit 08:136 croit pouvoir revenir à un JAR antérieur sans sauvegarde, alors que la base migrée est refusée. Le reste donne une image fausse des modules, du format persisté et du rôle de Docker. Seule la section 05 est confrontée au code (règle A9).
- **Action** : Relire les sections 01 à 04, 07, 08 et 12 contre le code ; corriger d'abord 08:136 (renvoyer à production-installation.md). Préférer un renvoi à la source aux faits recopiés. Dater la relecture par section.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-02

**Les guides d'installation contredisent l'assistant Windows : modes MCP « simultanés » et racine des projets Docker qui n'est plus demandée**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : Mode MCP : docs/user/mcp.md:109-120 montre deux cases et « Les deux modes peuvent être activés simultanément » ; docs/user/README.md:227 parle d'une « option séparée » et :229 dit l'installation native valide si Docker manque. Or minos-installer.iss.template:1323-1330 crée une page à choix exclusif (« Un seul backend est actif à la fois »), comme le disent README.md:98 et docs/user/production-installation.md:239. Racine Docker : production-installation.md:40, :219 et :423 annoncent une « racine projets » dans l'assistant et dans le résumé ; l'assistant n'en demande plus (.iss.template:859-868 ignore /DOCKERPROJECTSROOT ; page Docker :1410 « données et instance »), ce que disent mcp.md (« aucune racine des projets »), docker-runtime.md:62 et SEC-0075. — Correction de la contre-relecture : La section mcp.md:109 est titrée « 1.0.1 » : elle décrit une ancienne version sans le dire clairement. mcp.md:150 dit déjà qu'aucune racine n'est demandée.
- **Impact** : L'utilisateur prépare un choix qui n'existe pas et ne sait pas, depuis le guide d'installation, qu'il doit exposer chaque projet par AddProject : le runtime Docker démarre sans projet visible.
- **Action** : Réécrire mcp.md:109-140 et docs/user/README.md § 4 sur le choix exclusif ; retirer la racine de production-installation.md:40, :219, :423 et y renvoyer à « Projets exposés au runtime Docker ». Décrire l'assistant dans une seule page.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-03

**STATUS.md se contredit (date d'en-tête, sprints 5 à 11 « à traiter », SH-12 seul reste) et omet les sprints 23 et 30**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/governance/STATUS.md:3 « mis à jour le 13 octobre 2026 (sprints 1 et 2 …, sprint 3 en partie) », alors que le fichier décrit des livraisons du 26/12 (:193-210). :32 « les sprints 5 à 11 … restent à traiter », contredit par les sections des sprints 5 à 11 du même fichier, toutes « fusionnées ». :159 « Reste au plan du chantier hexagonal : SH-12 », contredit par storage-hexagonal-2026-10/README.md (« Ouvertes : SH-01, SH-11, SH-12, et ce qui reste de SH-08, SH-09, SH-10 ») et ROADMAP.md § 7. Tableau « Étude du 25 décembre » : sprints 24, 25, 26 et 28 seulement ; aucune mention des trois livraisons de recherche archivées (segmenter-les-identifiants-…, dedupliquer-le-contexte-hybride, rendre-le-code-d-un-symbole-…) ni du sprint 23 (grep vide), que ROADMAP.md § 5 donne livrées. Audit du 15/11 : sections des sprints 1 et 4 seulement. — Correction de la contre-relecture : Les gates product-facts.py et check-post228-hardening.py exigent des textes précis dans STATUS (#98, ADR 0041, #228 et ses SHA) : toute réduction du fichier doit les garder ou changer le gate.
- **Impact** : AGENTS.md et README.md renvoient à STATUS pour l'état livré : un agent ou un lecteur y trouve sept sprints « à traiter » qui sont faits, et ignore un changement visible (scores et ordre de la recherche hybride).
- **Action** : Corriger l'en-tête, :32 et :159 ; ajouter les sprints 23 et 30 et le changement du 27/12. À terme, réduire STATUS à l'état produit et renvoyer aux SUIVI pour le récit des sprints. Un contrôle simple : la date d'en-tête n'est pas antérieure à la date la plus récente du texte.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-04

**Le registre des risques garde des états d'août : R-23 et R-24 « en qualification », R-25 ouvert et clos, workflow supprimé cité**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/risks/register.md:3 « Dernière réconciliation : 21 août 2026 » (le fichier contient des clôtures du 15/11) ; :5 « remédiation … actuellement en qualification » ; :7 R-25 « actuellement OPEN faute de runner self-hosted », alors que :42 le dit « Clos le 2026-11-15 ». R-23 et R-24 « Remédiation en qualification » : ProviderWriteQuotaSupervisor et son test sont dans main, et STATUS.md dit #224–#248 intégrés. :69 « le workflow `Post-228 Hardening Invariants` exécute Linux + Windows » : absent de .github/workflows, STATUS.md:302 le dit retiré. arc42/11 et ROADMAP désignent ce registre comme source de l'état actuel. — Correction de la contre-relecture : Ajouter :72, qui exige une qualification puis une fusion explicite pour clore R-23 et R-24 ; et le gate check-post228-hardening.py exige #228 et ses deux SHA dans ce registre.
- **Impact** : On ne peut pas savoir si R-23 et R-24 sont encore ouverts, et une barrière anti-régression annoncée n'existe plus sous ce nom.
- **Action** : Statuer sur R-23 et R-24 (clore avec preuve, ou dire ce qui manque), retirer :7 sur R-25, remplacer :69 par le job `invariants` et les jobs `Verify`, mettre à jour la date.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-05

**Le suivi de l'audit et l'index des audits ne disent rien des sprints 22 et 24 à 30, alors que les tableaux de sprint y renvoient pour la fusion**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Récidive d'AUD-QUA-22 (fermé) sur d'autres sprints.
- **Preuve d'origine** : docs/project/sprints/README.md (fin) : « Le suivi de l'audit en cours fait foi pour la fusion et l'archivage ». docs/project/audits/2026-11-15/SUIVI.md : dernier « État au 2026-12-25 », sections jusqu'au sprint 23, aucune section 22 ni 24 à 30 (grep SPR-2[4-9]|SPR-30 vide). docs/project/audits/README.md:9 s'arrête aux « sprints 1 à 22 » et range 4 constats « au sprint 23 », dont les changements sont fusionnés (PR #945) et archivés le 2026-12-25. Les six tableaux SPR-23 à SPR-30 disent « CI et fusion non vérifiées ». ROADMAP.md:143 dit « sprints 1 à 30 fusionnées », alors que les sprints 27 et 29 du manifeste AUDIT-S23-S29 n'ont pas eu lieu : leurs changements sont passés aux sprints 30 et 32 (AUDIT-S30-S32.json), ce qu'aucune page n'explique.
- **Impact** : Aucune page ne prouve la fusion des sprints 24 à 30 par sprint ; c'est la récidive du défaut fermé par AUD-QUA-15, -18 et -22.
- **Action** : Ajouter à SUIVI.md un bloc daté et une ligne par sprint (PR, archivage), ou désigner STATUS comme source pour les sprints sans constat d'audit et corriger sprints/README.md. Noter le report de 27 et 29.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-06

**L'installation depuis les sources exige « JDK 24.x uniquement » alors que le build refuse tout JDK autre que 21 ; aucun gate ne lit cette page**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/user/installation.md:8 « JDK     24.x uniquement », contredit six lignes plus bas (:14 « Java `[21,22)` … un JDK 21 ») et par l'enforcer du pom.xml, README.md:172 et TOOLCHAIN_POLICY.md. Ligne du 2026-08-04 (2de847bd), oubliée par les changements de socle. Sur copie, « 24.x » remplacé par « 17.x » : check-toolchain-baseline.py et check-current-docs.py rendent 0 ; la page n'est pas dans MAVEN_DOCUMENTS et la règle 15 déclare ne pas lire « JDK N ».
- **Impact** : Premier prérequis lu par qui construit MINOS : un JDK 24 installé pour rien, puis un build refusé.
- **Action** : Écrire « JDK 21 » (ou renvoyer à TOOLCHAIN_POLICY.md) ; faire lire « JDK N » / « Java N » de cette page au gate, avec auto-test.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-07

**Les pages d'installation donnent la 1.0.1 en exemple et des commandes de build en 1.1.0, alors que la 1.3.0 est publiée**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : README.md:77 « Installation Windows 1.0.1 », :18-35 et :141-150 (récit de la 1.0.1) ; docs/user/production-installation.md:7 « État au 10 août 2026 : v1.0.0 et v1.0.1 sont publiées », :67 `$Version = '1.0.1'`, § 15 consacré à la 1.0.1 ; docs/user/mcp.md:35, :109, :242, :337 (« candidat 1.0.1 »). La vérification d'attestation proposée juste après :67 garde `$Version` 1.0.1, version antérieure aux attestations (:80 « depuis la release qui suit … »). Version 1.1.0 dans les commandes de build : docs/user/cli.md:576, installation.md:89, :94, :106-109, :127, mcp.md:781. README.md ne cite ni l'explorateur, ni la carte 2D, ni change-impact, architecture-check et hotspots (grep vide). Cause : check-current-docs.py et product-facts.py exigent les textes de la 1.0.1 dans README et production-installation, aucun n'exige la dernière release. — Correction de la contre-relecture : Retirer « le nouvel utilisateur installe une version vieille de quatre mois » : la page donne des noms en `<version>`, et 1.0.1 n'est qu'un exemple de vérification. Les gates qui exigent les textes 1.0.1 sont dans scripts/docs/.
- **Impact** : Le nouvel utilisateur vérifie et installe une version vieille de quatre mois ; la commande d'attestation y vise une version qui ne devrait pas en avoir (non exécutée).
- **Action** : Mettre la dernière release en tête, garder la 1.0.1 dans sa note, écrire `<version>` dans les commandes. Faire vérifier par le gate que la version la plus récente de STATUS figure dans README et production-installation.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-08

**cli.md omet semantic status, hybrid status et les opérations ide ; l'aide générale et le catalogue généré omettent mcp et semantic projection**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Recouvrement possible avec SPR-31 (« reparer-le-corpus-du-banc-et-le-catalogue-genere », commit 135e975c, non fusionné) : à relire après sa fusion.
- **Preuve d'origine** : docs/user/cli.md (« Référence CLI ») : aucune occurrence de `semantic status`, `hybrid status`, `ide handshake`, ni des huit opérations `ide` (IdeIntelligenceCommand USAGE), dont `ide semantic-index-sync`, seule commande de synchronisation explicite ; elles sont dispersées dans docker-runtime.md:329, intellij-plugin.md et semantic-explorer.md. MinosCli.java USAGE ne liste ni `mcp` ni `semantic projection prepare|status`, pourtant routés (MinosCliRunner, MCP_COMMAND et SemanticProjectionCommand) ; cli.md:17 en fait « la source de vérité exécutable ». product-facts.py:27-43 lit ce seul USAGE : docs/developer/generated/product-facts.md ne les contient pas.
- **Impact** : Un utilisateur ne trouve ces commandes ni dans l'aide ni dans la référence ; le catalogue dit « généré depuis les sources » est incomplet sans le dire.
- **Action** : Ajouter les deux commandes au USAGE (sortie CLI additive, golden à relire), puis régénérer product-facts ; ajouter à cli.md une section `semantic status` / `hybrid status` et un tableau `ide` ; faire échouer product-facts si une commande routée manque au USAGE.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-09

**Contrats publics périmés dans la documentation développeur : 16, 23 et 26 outils MCP au lieu de 36, code de sortie 3 absent des « codes stables »**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/architecture.md:155 « 16 read-only tools » (diagramme d'exposition) ; docs/developer/semantic-hybrid-intelligence.md:232 « Le MCP expose 23 tools au total » (au présent) ; docs/developer/runtime-dynamic-intelligence.md:65 « Le MCP passe à 26 tools ». Réel : 36 (product-facts.md, McpToolSchemas/MinosMcpTools). docs/developer/public-surfaces.md:115-121 liste les codes « stables » 0, 1 et 2 ; CliExitCodes.PARTIAL_RESULT = 3, documenté dans cli.md § Codes de sortie et arc42 08. quality-gates.md:5 : « Dernière réconciliation : 9 août 2026 » sur une page réécrite jusqu'en décembre.
- **Impact** : Quatre nombres d'outils pour un même catalogue, et un code de sortie public oublié là où un contributeur cherche le contrat. La règle du dépôt (un fait chiffré s'écrit une fois) n'est tenue par aucun gate.
- **Action** : Retirer les nombres et renvoyer à product-facts.md ; ajouter le code 3 à public-surfaces.md ; faire refuser par product-facts.py un « N tools » différent du catalogue dans la documentation courante.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-10

**85 renvois d'arc42 et des diagrammes citent comme preuve ou principe en vigueur des ADR remplacés, sous une forme « ADR-NNNN » qui ne distingue pas les archives**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : M · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : Suite du périmètre d'AUD-QUA-29.
- **Preuve d'origine** : Comptage par script (hors 09, 11, SYNTHESE, registre et dossiers de capacité) : 85 citations d'ADR présents seulement dans docs/project/history/adr, dans 18 fichiers. 02-contraintes.md : 20 (« Imposée — ADR-0022 », ADR-0001, 0002, 0004, 0035…) ; 04 : 13, dont § 4.5 « Liens vers les ADR principaux », où trois des six liens (0001, 0022, 0037) vont aux archives ; 08 : 13 ; 07 et 03 : 5 chacun ; c4-context, c4-container, deployment-native, seq-mcp-startup. history/adr/README.md:11-30 : 0001 et 0002 → ARCH-0064, 0022 → ARCH-0068, 0035 → SEC-0071, 0037 → ARCH-0069. .claude/rules/adr.md demande de corriger ces numéros au regroupement et dit qu'aucun gate ne lit un numéro sans lien. AUD-QUA-29 a corrigé la configuration Claude, pas arc42.
- **Impact** : Le lecteur remonte à une décision remplacée et peut en appliquer une règle abandonnée.
- **Action** : Remplacer par l'ADR en vigueur (table de history/adr/README.md) ; ajouter à un gate la liste des numéros archivés interdits hors historique, avec exceptions nommées.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-11

**Deux scénarios qualité citent des tests qui n'existent pas et un type de preuve inexistant ; la commande find-symbol donnée en exemple est refusée**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/quality/scenarios.md:13 et arc42/10-exigences-qualite.md:34 : QS-1 vérifié par `RelationshipNormalizerTest` ; scenarios.md:18 et 10:109 : QS-6 par `SnapshotIntegrityServiceTest`. Aucun des deux n'existe au HEAD (git ls-files vide) ni dans l'historique, partiel, du clone (git log -S « class … » vide). 10:31 « Evidence{type=SCIP_INDEX} » : absent d'EvidenceType. 10:94 renvoie à `.minos-m0/benchmarks/`, non versionné. Commande invalide `minos find-symbol projet --name MyClass` : arc42/06-vue-execution.md:71, 10:44, diagrams/seq-indexation-nominale.md:65 ; FindSymbolCommand.java attend `<project> <symbol>` et n'a pas d'option `--name` (operand() refuse un argument en `--`, code 2). Les pages 06 et seq-* se disent « relu contre le code le 2026-10-07 » et nomment `loadActiveQueryView`, déprécié ; ProjectQueryService.java:103 appelle loadActiveReadView.
- **Impact** : Exactitude et résilience paraissent prouvées par des tests fantômes ; l'exemple copié échoue.
- **Action** : Nommer les tests réels (ou dire « non automatisé »), corriger la commande et l'appel, et étendre à ces deux pages le contrôle `chemin#membre` des dossiers de capacité.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-12

**Les notes de la prochaine version n'annoncent ni l'explorateur, ni la carte 2D, ni pgAdmin, livrés après la 1.3.0**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Déjà connu** : ROADMAP.md, action 6 : « Préparer la version 1.4.0 et ses notes », sans nommer ce manque.
- **Preuve d'origine** : docs/project/governance/STATUS.md § Release 1.3.0 : l'explorateur, la carte 2D et pgAdmin « sont postérieurs au tag : ils ne sont pas dans la 1.3.0 ». docs/user/release-notes/unreleased.md : seule occurrence, « le mode hybride de l'explorateur » (:155) ; aucune de `pgAdmin`, `semantic projection`, `explorer serve`, ni de la section `resumableRuns` de doctor (325e86e2, 22/12), ni du refus d'installation native de scip-java (b11bb951, 24/12).
- **Impact** : Une surface HTTP locale et un service Docker optionnel arriveraient sans note ni limites (qualification partielle), alors que des changements internes d'API y sont décrits.
- **Action** : Ajouter ces rubriques avec leurs limites (STATUS § État produit). Rapprocher unreleased.md des changements archivés depuis le tag avant la 1.4.0.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-13

**Aucune page utilisateur ne présente les réglages d'un PostgreSQL externe hors assistant (clés, variables, secret par fichier)**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : StorageBackendConfiguration.java:27-39 et resolve() : propriétés minos.storage.backend, minos.postgres.url, user, password, passwordFile, schema, managed, et leurs variables d'environnement. Recherche dans toute la documentation courante : zéro occurrence des variables MINOS_STORAGE_BACKEND et MINOS_POSTGRES_URL, _PASSWORD, _PASSWORD_FILE, _SCHEMA, _MANAGED ; les propriétés n'apparaissent qu'en dépannage (troubleshooting.md:466-479, docker-runtime.md:290-301). production-installation.md § 6 ne décrit que l'assistant. Même absence pour minos.semantic.model et minos.semantic.dimensions (seules les variables sont documentées). — Correction de la contre-relecture : MINOS_POSTGRES_USER est cité (docker-runtime.md:406) ; minos.storage.backend et cinq clés minos.postgres.* le sont dans docker-runtime.md, troubleshooting.md et inspecter-postgresql-avec-pgadmin.md, en dépannage. Zéro occurrence dans docs/ courant pour MINOS_STORAGE_BACKEND et MINOS_POSTGRES_URL, _PASSWORD, _PASSWORD_FILE, _SCHEMA, _MANAGED.
- **Impact** : Avec le ZIP ou le JAR sous Linux, un backend annoncé comme pris en charge ne se configure qu'en lisant le code ; le tableau des causes renvoie à des clés jamais présentées.
- **Action** : Ajouter une page « Configuration » (clé, variable, défaut, secret par fichier) et y renvoyer depuis troubleshooting.md et production-installation.md.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-14

**La feuille de route date la 1.2.0 du 30 août et renvoie, pour l'explorateur livré, à un plan qui dit « Aucun lot n'est implémenté »**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 35 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/project/governance/ROADMAP.md:268 « 30 août 2026 | Version 1.2.0 » ; STATUS.md:257, README.md:14 et release-notes/1.2.0.md:5 disent 31 août. ROADMAP.md:200 donne comme détail de l'étape 8 roadmap/explorateur-vectoriel-2026-11/README.md, dont l'état est « spécifié … Aucun lot n'est implémenté ni qualifié », alors que ses trois changements sont archivés le 2026-11-14 et que l'étape 8 liste l'explorateur, la carte 2D et pgAdmin sous « Fait ».
- **Impact** : Le lecteur de la page de pilotage tombe sur un état contraire en un clic ; la date publiée est fausse.
- **Action** : Corriger la date ; ajouter au plan un état daté (lots livrés, restes) ou le déclarer figé avec renvoi à STATUS.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-15

**ARCH-0072 (ADR en vigueur) affirme que check-java-ast-provider-consistency.py n'est lancé par aucun workflow ; la CI le joue à chaque PR**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation · **Effort** : S · **Confiance** : confirmé ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md:170 « Seuls scripts/m22/run-final.ps1, scripts/m23/run-final.ps1 et scripts/m24/run-final.ps1 le lancent, aucun workflow ». Or .github/workflows/pr-ci.yml:364 lance check-java-ast-provider-consistency.py --self-test, et literal_gate.self_test évalue d'abord le gate sur le dépôt ; m24/m25/m26 run-final.sh et m25/m26 run-final.ps1:98-99 l'appellent aussi. Le gate lit cet ADR (check-java-ast-provider-consistency.py:48, :66, :156-157).
- **Impact** : Même erreur qu'AUD-QUA-34, corrigée pour BE-0089 seulement : le lecteur croit l'ADR non gardé en CI.
- **Action** : Reprendre la formulation de BE-0089 (job invariants, auto-test, run-final M22 à M26) dans ARCH-0072:170.
- **Vérification (27/12)** : Constat ouvert le 27/12.

### AUD-DOC-16

**La documentation de l'accord FURY dit que l'effet finit avec l'arbre de travail et que la demande nomme les ADR ; les deux affirmations ont un contre-exemple**

- **Statut au 27/12** : Ouvert · **nouveau 27/12**
- **Historique** : Ouvert (27/12)
- **Sévérité** : Faible · **Axes** : Documentation, Sécurité · **Effort** : S · **Confiance** : confirmé (rejoué) ; contre-relu le 27/12
- **Sprint** : 36 · **Dépend de** : aucun · **Débloque** : aucun
- **Preuve d'origine** : docs/developer/ai-configuration.md:66. (1) « L'effet prend fin avec l'arbre de travail » : le registre n'est jamais effacé ; rejoué, un arbre supprimé puis recréé sous le même nom retrouve l'ouverture sans nouvelle demande. (2) « demande confirmation et le nomme » : quand text_after rend None, le motif est « contenu final illisible ; il peut ouvrir des ADR » sans aucun nom, et post_edit.py inscrit ensuite tous les ADR du manifeste sur disque (deux ADR inscrits au rejeu).
- **Impact** : Le propriétaire peut croire l'accord éteint, ou accepter une liste qu'il n'a pas vue.
- **Action** : Écrire que l'accord dure jusqu'à la suppression du registre, ou l'effacer en fin de campagne ; dans le cas illisible, lire et nommer les ADR du manifeste sur disque, ou ne rien inscrire.
- **Vérification (27/12)** : Constat ouvert le 27/12.
