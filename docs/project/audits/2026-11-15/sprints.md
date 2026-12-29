# Ordre de correction : sprints

Le plan en trois temps ([`plan-action.md`](plan-action.md)) classe par urgence ; ce document classe par **ordre d'exécution**. Quand ils divergent, c'est cet ordre qui s'applique : une correction dont le prérequis n'est pas livré ne peut pas être vérifiée.

L'affectation a été contrôlée par script (`consolidate.py`) : chaque constat actionnable est dans exactement un sprint, aucun Info n'est affecté, et aucun prérequis n'est dans un sprint postérieur à celui qui en dépend.

## Vue d'ensemble

Au 27/12 : les sprints 1 à 16, 18 à 21 et 23 sont exécutés et vérifiés. Les sprints 17, 22, 24 à 30 et 32 du mainteneur ne portent aucun constat de l'audit. Les 31 constats restants, tous ouverts ce jour, vont aux sprints 31 et 33 à 36 ([`versions/2026-12-27/etat.md`](versions/2026-12-27/etat.md)).

| Sprint | Titre | Constats | Composition | Charge (j) |
|---|---|---:|---|---|
| 1 | Remettre la mesure à niveau sur les zones nouvelles | 8 | 2 moyenne, 6 faible | 4,25 à 14 |
| 2 | Sécurité et chaîne d'intégration | 8 | 7 faible, 1 moyenne | 3,5 à 12 |
| 3 | Diagnostic et robustesse des surfaces | 5 | 2 moyenne, 3 faible | 2,75 à 9 |
| 4 | Performance de l'explorateur et de la projection | 4 | 2 moyenne, 2 faible | 2,5 à 8 |
| 5 | Budget mémoire et PostgreSQL | 4 | 1 moyenne, 3 faible | 1,75 à 6 |
| 6 | Voie WSL2 et hygiène des tests | 7 | 7 faible | 2,5 à 9 |
| 7 | Application : sortir les adaptateurs et réduire la façade | 6 | 2 moyenne, 4 faible | 7 à 20 |
| 8 | Garde de frontières, contrats et documentation | 5 | 5 faible | 4,75 à 14 |
| 9 | Reprises de la vérification du 19/11 | 2 | 2 faible | 0,5 à 2 |
| 10 | Reprises de la vérification du 20/11 | 4 | 4 faible | 1 à 4 |
| 11 | Reprises de la vérification du 25/11 | 11 | 11 faible | 3,5 à 13 |
| 12 | Reprises de la vérification du 27/11 | 8 | 8 faible | 2 à 8 |
| 13 | Reprises de la vérification du 29/11 | 4 | 4 faible | 1 à 4 |
| 14 | Reprises de la vérification du 02/12 | 7 | 1 moyenne, 6 faible | 2,5 à 9 |
| 15 | Reprises de la vérification du 06/12 | 7 | 7 faible | 1,75 à 7 |
| 16 | Reprises de la vérification du 13/12 | 4 | 4 faible | 1 à 4 |
| 18 | Reprises de la vérification du 15/12 | 5 | 5 faible | 2 à 7 |
| 19 | Reprises des vérifications du 16/12 et du 19/12 | 5 | 5 faible | 1,25 à 5 |
| 20 | Reprises de la vérification du 23/12 | 6 | 6 faible | 2,25 à 8 |
| 21 | Reprises de la seconde vérification du 23/12 | 4 | 4 faible | 1 à 4 |
| 23 | Reprises de la vérification du 25/12 | 4 | 4 faible | 1 à 4 |
| 31 | Déjà porté par la campagne AUDIT-S30-S32 (SPR-31) | 2 | 1 moyenne, 1 faible | 1,25 à 4 |
| 33 | Dispositif : dérogations, garde-fous et preuves manquantes | 9 | 9 faible | 2,25 à 9 |
| 34 | Bornes des lectures et message d'un secret absent | 4 | 4 faible | 1,75 à 6 |
| 35 | Documentation utilisateur et projet | 9 | 9 faible | 2,25 à 9 |
| 36 | Documentation d'architecture et développeur | 7 | 1 moyenne, 6 faible | 3,25 à 11 |

Total : 60,75 à 211 jours, dont 10,75 à 39 pour les sprints restants (31 et 33 à 36). Charge par sprint en bornes basse et haute (S 0,25 à 1 j, M 1 à 3 j, L 3 à 8 j) : c'est une enveloppe, qui ne couvre ni la revue, ni les allers-retours de CI, ni les ADR que demandent les sprints 2, 7 et 8.

## Chemin critique

**Au 27/12.** Aucun constat restant n'en bloque un autre. Trois passent d'abord, pour une autre raison : AUD-DEP-23 a une date (2027-01-15), la fusion de SPR-31 ferme AUD-SEC-25 et AUD-PERF-19 et précède AUD-SEC-24 (mêmes fichiers), et AUD-DOC-01 porte une procédure de retour arrière fausse. L'ordre ci-dessous est celui du 15/11.

Les constats qui débloquent le plus de travail en aval :

1. AUD-PERF-13 (S1, effort M) débloque AUD-PERF-01, AUD-PERF-02, AUD-PERF-03 : Le banc benchmarks/scalability ne mesure ni la projection 2D ni les pages de l'explorateur : les constats de performance de cet audit sont des estimations sans référence
1. AUD-TST-02 (S1, effort M) débloque AUD-PERF-10, AUD-QUA-03 : Le front de l'explorateur (app.js, 784 lignes, 45 fonctions) n'est jamais exécuté par un test : seules des recherches de sous-chaînes le vérifient, sans contrôle de syntaxe ni lint en CI
1. AUD-ARC-02 (S7, effort L) débloque AUD-ARC-04, AUD-ARC-07 : MinosApplication sert de localisateur de services : 36 méthodes publiques d'instance, dont 15 rendent un type du moteur et compositionRoot() rend la racine de composition ; les cas d'usage reçoivent l'objet entier et y puisent 14 collaborateurs
1. AUD-ARC-01 (S7, effort L) débloque AUD-ARC-04, AUD-ARC-07 : minos-application embarque et câble elle-même trois adaptateurs d'infrastructure (client HTTP Ollama, analyseur Java fondé sur javac, lecteur de fichiers sidecar), hors de la racine de composition

## Sprint 1 — Remettre la mesure à niveau sur les zones nouvelles

**Pourquoi ici.** Les corrections des sprints suivants touchent l'explorateur, la projection 2D et la voie WSL2, que seul le scope JaCoCo global voit, et un front qu'aucun test n'exécute. Ce sprint donne un filet à ces zones, un banc de mesure à l'explorateur et à la projection, et ferme les tests qui passent à vide, sans toucher au code applicatif.

**Critère de sortie.** Chaque zone créée depuis le 10/10 (explorateur, projection 2D, voie WSL2, budget mémoire des vues) a un scope JaCoCo nominatif exigé ; app.js est exécuté par au moins un test et contrôlé en CI ; benchmarks/scalability produit une référence de durée et de latence pour la projection et les routes de l'explorateur ; aucun test ne passe à vide sur un OS ni ne se saute quand sa précondition échoue ; tout gate a un auto-test câblé ; un clone Windows avec core.autocrlf=true produit des *.sh en LF.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-TST-01 | Moyenne | S | – | Fermé avec réserve | Les zones nouvelles depuis le 10/10 (minos-explorer 1 291 l., voie WSL2 2 367 l., projection 2D ~1 017 l., QueryViewMemoryBudget 327 l.) ne sont dans aucun scope JaCoCo nominatif : seul le scope global les voit |
| AUD-TST-02 | Moyenne | M | – | Fermé | Le front de l'explorateur (app.js, 784 lignes, 45 fonctions) n'est jamais exécuté par un test : seules des recherches de sous-chaînes le vérifient, sans contrôle de syntaxe ni lint en CI |
| AUD-PERF-13 | Faible | M | – | Fermé avec réserve | Le banc benchmarks/scalability ne mesure ni la projection 2D ni les pages de l'explorateur : les constats de performance de cet audit sont des estimations sans référence |
| AUD-TST-04 | Faible | S | – | Fermé | Quatre tests passent encore à vide sur Linux par un retour anticipé `if (!windows) { return; }` écrit sur deux lignes, forme que le contrôle du suivi ne voit pas |
| AUD-TST-05 | Faible | S | – | Fermé | Le test inter-JVM du verrou de synchronisation sémantique se saute au lieu d'échouer quand le processus détenteur du verrou ne démarre pas (stderr jeté) |
| AUD-TST-07 | Faible | S | – | Fermé | Les tests « une fermeture depuis un autre fil n'empoisonne pas le bail » n'affirment pas que le bail est toujours tenu après cette fermeture ; six `assertTrue(true)` en tiennent lieu |
| AUD-TST-09 | Faible | M | – | Fermé avec réserve | Neuf gates de cohérence et check-current-docs.py n'ont pas d'auto-test, alors que chaque autre gate en a un rejoué en CI |
| AUD-DEP-02 | Faible | S | – | Fermé avec réserve | `.gitattributes` n'épingle pas `eol=lf` pour les 13 scripts `*.sh` ni pour `mvnw` : sur le poste du mainteneur (core.autocrlf=true) ils sont extraits en CRLF et échouent sous bash (`set: pipefail\r: invalid option name`) |

## Sprint 2 — Sécurité et chaîne d'intégration

**Pourquoi ici.** Défauts courts et indépendants : filtres Git hérités au clone d'un dépôt distant, invariant de secret tenu par le contenu des listes, garde Windows qui s'ouvre sur une variable illisible, jetons présents pendant le code de PR, et un pipeline à remettre d'équerre après l'abandon de develop.

**Critère de sortie.** La décision sur les filtres Git au clone distant est écrite (ADR SEC-*), validateCheckout passe par l'ouverture de confiance et un test fixe le comportement retenu ; l'exclusion des noms de secrets s'applique à toute variable transmise à un processus ; la garde Windows refuse sur une entrée illisible ; SONAR_TOKEN n'est dans l'environnement d'aucune étape qui exécute ./mvnw sur le head de la PR, ou une entrée nominative de check-workflow-pins.py l'accepte avec sa raison ; aucune PR documentaire ne déclenche la qualification Docker A→B ; aucun workflow n'installe Temurin 25 ; aucun document courant ni risque ouvert du registre ne cite develop comme branche vivante ; les commentaires compose disent la même chose que SEC-0074.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-01 | Faible | M | – | Fermé avec réserve | Le clone distant (JGit) est hors du périmètre de la décision sur les filtres Git : il applique les pilotes filter.* de la configuration de l'utilisateur au contenu d'un dépôt non fiable, et sa revalidation ouvre le dépôt sans passer par l'ouverture de confiance (règle 5) |
| AUD-SEC-05 | Faible | S | – | Fermé | L'invariant « le motif de secret l'emporte sur toute liste » n'est pas appliqué aux variables héritées : il tient seulement par le contenu des listes statiques |
| AUD-QUA-05 | Faible | S | – | Fermé | Garde des autorisations trop larges du bac à sable Windows : une variable d'environnement non analysable est ignorée, et le contrôle s'ouvre au lieu de refuser |
| AUD-DEP-05 | Faible | S | – | Fermé avec réserve | Le jeton SonarCloud est dans l'environnement du build Maven du code de la PR (`./mvnw test-compile` + plugin sonar), schéma refusé pour le jeton Docker Hub par AUD-DEP-13 |
| AUD-DEP-03 | Moyenne | S | – | Fermé avec réserve | Depuis l'abandon de develop, la qualification Docker A→B de 90 min est un check exigé de chaque PR vers main, sans filtre de chemins, PR documentaires et Dependabot comprises : décision écrite dans le workflow, à réévaluer |
| AUD-DEP-04 | Faible | S | – | Fermé | L'exception « Java 25 pour le candidat A » est devenue sans objet : `main` est en Java 21, mais deux workflows installent encore Temurin 25 et le gate la garde ouverte |
| AUD-DEP-06 | Faible | S | – | Fermé | Suppression de `develop` : aucun déclencheur, gate ni Dependabot ne la référence encore, mais la documentation courante décrit toujours le ruleset « Protect main & develop » et des contrôles « vers main et develop » |
| AUD-DEP-01 | Faible | M | – | Fermé avec réserve | Les commentaires des deux compose affirment que minos-admin lance les providers, contrairement à SEC-0074 ; l'image admin embarque des toolchains et un scip-java hors verrou (risque R-13 assumé) qu'aucun service n'exécute |

## Sprint 3 — Diagnostic et robustesse des surfaces

**Pourquoi ici.** L'observabilité avant les corrections de fond : les sprints 4 à 8 changent des chemins chauds et des frontières ; un échec interne doit laisser une cause exploitable et ne plus se déguiser en erreur d'usage. L'explorateur (ExplorerServer, ExplorerApi) est traité d'un bloc, avec un seul critère de journalisation pour la trace (AUD-QUA-02) et la limitation des refus (AUD-SEC-02). Ordre recommandé : AUD-QUA-02 puis AUD-QUA-01.

**Critère de sortie.** Tout échec interne d'une surface (CLI, API, MCP, explorateur, worker WSL) laisse une trace avec la cause racine dans un journal privé sans chemin absolu ni jeton ; une IllegalArgumentException non émise par la validation d'entrée est rendue comme erreur interne ; une requête de l'explorateur abandonnée libère son créneau ; les refus de l'explorateur sont journalisés avec limitation.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-QUA-02 | Moyenne | M | – | Fermé avec réserve | MCP, explorateur et worker WSL ne conservent aucune trace de pile d'un échec interne : seul le type de l'exception est écrit, et l'explorateur ne donne même pas la cause racine |
| AUD-QUA-01 | Moyenne | M | – | Fermé avec réserve | Les trois surfaces (explorateur, API, MCP) traduisent toute IllegalArgumentException en erreur d'usage sans rien journaliser : un bogue interne s'affiche comme « requête invalide » |
| AUD-SEC-02 | Faible | S | – | Fermé avec réserve | minos-explorer journalise chaque requête refusée sans limitation ; en Docker, le journal json-file du conteneur n'a pas de rotation |
| AUD-SEC-03 | Faible | S | – | Fermé avec réserve | Une requête API de minos-explorer abandonnée au délai garde son créneau tant que la lecture sous-jacente ne rend pas la main : quatre lectures qui ignorent l'interruption rendent l'API indisponible (503 BUSY) |
| AUD-SEC-04 | Faible | S | – | Fermé | ExplorerServer.segments annonce refuser les segments « . » et « .. » mais les accepte |

## Sprint 4 — Performance de l'explorateur et de la projection

**Pourquoi ici.** Les relectures complètes d'index et le recomptage par page se corrigent une fois le banc de mesure et le test du front en place (sprint 1).

**Critère de sortie.** Mesuré sur le banc du sprint 1 : les passes d'ajustement de la projection ne relisent que l'échantillon ; aucune page de liste, détail ou voisinage ne décode l'index vectoriel entier en stockage local ; aucun COUNT(*) par page sous PostgreSQL ; le survol de la carte n'est pas linéaire en nombre de points ; chaque gain est mesuré avant/après sur un index réel.

**Prérequis des sprints antérieurs.** AUD-PERF-13 (S1), AUD-TST-02 (S1).
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-PERF-01 | Moyenne | S | AUD-PERF-13 | Fermé avec réserve | Préparation de la projection 2D sous PostgreSQL et pages de l'explorateur : chaque page de 1 000 vecteurs recompte tous les documents du projet (COUNT(*) par page, coût quadratique par passe, calculé et non mesuré) |
| AUD-PERF-02 | Faible | M | AUD-PERF-13 | Fermé avec réserve | Projection PCA : jusqu'à 43 lectures complètes de l'index (borne théorique, nombre réel de passes non relevé), y compris pour les passes d'ajustement qui ne retiennent qu'un échantillon |
| AUD-PERF-03 | Moyenne | M | AUD-PERF-13 | Fermé avec réserve | Explorateur sur stockage local : liste, détail et voisins chargent et décodent l'index vectoriel entier à chaque requête (la page triée en entier), au-delà d'environ 256 Mio sans cache ni coalescence |
| AUD-PERF-10 | Faible | S | AUD-TST-02 | Fermé avec réserve | Carte 2D côté navigateur : survol en recherche linéaire sur tous les points, filtre réalloué à chaque événement, jusqu'à 1 million de points chargés en 200 requêtes |

## Sprint 5 — Budget mémoire et PostgreSQL

> Ajouté le 17/11 en tête de sprint : **AUD-DEP-08** (Faible, effort S), défaut introduit par la correction d'AUD-DEP-03 ; voir [`ETAT-2026-11-17.md`](ETAT-2026-11-17.md).

**Pourquoi ici.** Mêmes fichiers que le budget des vues (DATA-0081) : les deux constats laissés ouverts le 11/11 et les caches qui échappent au budget se traitent ensemble, après le sprint 4 qui touche les mêmes stores.

**Critère de sortie.** Tout cache applicatif est soit compté dans le budget de mémoire des vues, soit plafonné par une fraction du tas écrite dans l'ADR ; la charge utile PostgreSQL est relue sur (project_id, snapshot_id, sha256) ; une vue hors cache reste comptée jusqu'à sa libération ; la zone de travail PostgreSQL du plan de requête est dimensionnée pour le nombre de JVM.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-PERF-04 | Moyenne | M | – | Fermé avec réserve | Caches applicatifs à taille fixe hors du budget de mémoire des vues : corpus hybride 256 Mio, index vectoriel 256 Mio, graphe de programme 256 Mio, projection jusqu'à 512 Mio de fichier, symboles retenus par l'explorateur |
| AUD-PERF-05 | Faible | S | – | Fermé avec réserve | AUD-PERF-16 toujours ouvert : la charge utile PostgreSQL est relue par project_id seul, hors de la version dont la taille a été réservée |
| AUD-PERF-06 | Faible | S | – | Fermé avec réserve | AUD-PERF-17 toujours ouvert : une vue plus lourde que le plafond effectif du cache mais sous le budget est admise, refusée par le cache puis rendue hors compte |
| AUD-PERF-09 | Faible | S | – | Fermé avec réserve | Plan de requête Docker : la zone de travail PostgreSQL est un tmpfs de 256 Mio partagé par toutes les JVM du conteneur, alors que chaque JVM y copie la charge utile entière |

## Sprint 6 — Voie WSL2 et hygiène des tests

**Pourquoi ici.** Les hachages et lectures répétés de la voie WSL2 se corrigent une fois son scope nominatif en place ; les tests fragiles et les planchers bas se resserrent en dernier, quand les chemins qu'ils protègent sont stabilisés.

**Critère de sortie.** La voie WSL2 hache l'arbre source au plus une fois par indexation et lit l'artefact SCIP au plus deux fois ; aucun test n'affirme une absence après un délai fixe ; les classes de la frontière de confiance des providers ont un plancher de branches d'au moins 0,5 ; les classes UI du plugin ont un test ; le document de mutation décrit les modules réels.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-PERF-07 | Faible | S | – | Fermé avec réserve | Voie WSL2 : l'arbre source est haché une fois de plus par indexation scip-java (seul indexeur de cette voie), en plus des empreintes déjà calculées par l'orchestration |
| AUD-PERF-08 | Faible | S | – | Fermé avec réserve | Voie WSL2 : l'artefact SCIP (jusqu'à 512 Mio) est lu cinq à six fois entre l'acceptation du paquet et sa copie sous runs/ |
| AUD-PERF-11 | Faible | S | – | Fermé | Dérivation des tests liés : une expression régulière recompilée par symbole via replaceAll |
| AUD-TST-06 | Faible | S | – | Fermé avec réserve | Des tests reposent encore sur un délai fixe ou une fenêtre d'horloge réelle : affirmation négative après Thread.sleep(200 ms), fenêtres de cadence de 2 s, mesure de tas après System.gc() |
| AUD-TST-03 | Faible | S | – | Fermé avec réserve | Planchers JaCoCo de classe très bas sur la frontière de confiance des providers : ProviderProcessEnvironment branche 0,20, ScipJavaProcessPlanFactory 0,35 / 0,15, StrongProcessOwnershipIndexerExecutor 0,35 / 0,18, ManagedPolyglotScipRuntimeManager 0,28 / 0,20 |
| AUD-TST-08 | Faible | M | – | Fermé avec réserve | Plugin IntelliJ : 8 classes (~1 020 lignes : panneau, actions avancées, réglages, service, contrôleur, navigation) sans aucune référence dans les tests ; plancher de couverture resté à 0,33 depuis le 15/10 |
| AUD-TST-10 | Faible | S | – | Fermé avec réserve | Mutation : le document de couverture PIT décrit des modules disparus (minos-storage-local, minos-storage-postgresql) et ne contient aucune mesure de minos-explorer ni du minos-storage fusionné |

## Sprint 7 — Application : sortir les adaptateurs et réduire la façade

**Pourquoi ici.** Chantier de fond, à précéder d'un ADR. Il vient après les sprints de diagnostic et de mesure, parce qu'il déplace du code sur les chemins que ces sprints instrumentent.

**Critère de sortie.** minos-application n'instancie plus d'adaptateur d'infrastructure (Ollama, analyseur javac, sidecar, historique CLI) : ils sont câblés par minos-bootstrap derrière un port ; les cas d'usage reçoivent leurs collaborateurs, pas MinosApplication ; minos-app ne porte plus de politique de lancement ; les codes de sortie viennent d'un seul contrat.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre ; la liste ci-dessous donne l’ordre recommandé.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-02 | Moyenne | L | – | Fermé avec réserve | MinosApplication sert de localisateur de services : 36 méthodes publiques d'instance, dont 15 rendent un type du moteur et compositionRoot() rend la racine de composition ; les cas d'usage reçoivent l'objet entier et y puisent 14 collaborateurs |
| AUD-ARC-01 | Moyenne | L | – | Fermé avec réserve | minos-application embarque et câble elle-même trois adaptateurs d'infrastructure (client HTTP Ollama, analyseur Java fondé sur javac, lecteur de fichiers sidecar), hors de la racine de composition |
| AUD-ARC-03 | Faible | S | – | Fermé | Un format de persistance (cli-index-history/<projet>.properties) est écrit et relu par deux classes de minos-application, sans port ni adaptateur de stockage |
| AUD-ARC-05 | Faible | S | – | Fermé avec réserve | minos-app continue d'accumuler du comportement : la politique de démarrage de l'explorateur (refus mode équipe, refus backend Docker) s'y ajoute, en double de celle d'ExplorerSession et appuyée sur la configuration du backend MCP |
| AUD-ARC-06 | Faible | S | – | Fermé | Le contrat des codes de sortie est importé depuis une commande particulière (FindSymbolCommand) dans 28 fichiers de production, dont 3 de minos-app, alors que CliExitCodes existe ; ExplorerSession redéfinit 0/1/2 |
| AUD-QUA-04 | Faible | S | – | Fermé | La CLI recopie champ à champ, dans des records miroirs identiques, des vues que minos-application expose déjà et qu'elle importe |

## Sprint 8 — Garde de frontières, contrats et documentation

**Pourquoi ici.** Le garde se simplifie après le sprint 7, qui en change les tables ; la langue du contrat de l'explorateur demande une décision (ADR ou v2 du contrat), pas un renommage dans v1 ; la documentation d'architecture se réécrit en dernier, sur le découpage final.

**Critère de sortie.** Les tables du garde de frontières ont une seule source lue par le garde et par ModuleArchitectureTest ; IndexingRunExecutor n'est plus une classe statique unique et SnapshotBinaryCodecSupport est découpé par section de format ; la langue du contrat de l'explorateur est tranchée par écrit et app.js suit ; minos-nexus est reclassé ou absorbé ; la prose d'architecture (ports du domaine, racines du moteur, explorateur) correspond au code.

**Prérequis des sprints antérieurs.** AUD-ARC-01 (S7), AUD-ARC-02 (S7), AUD-TST-02 (S1).
**Ordre interne.** AUD-ARC-08 avant AUD-ARC-07.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-08 | Faible | S | – | Fermé | minos-nexus est classé surface mais sert de bibliothèque de traduction à une autre surface : arête minos-cli → minos-nexus en portée compile, module de 4 classes (347 l.) dont une sans appelant |
| AUD-ARC-04 | Faible | M | AUD-ARC-01, AUD-ARC-02 | Fermé | Les tables du garde de frontières sont recopiées dans ModuleArchitectureTest : chaque mouvement de cliquet (82 commits sur check-module-boundaries.py, 1 912 l.) doit être fait deux fois |
| AUD-ARC-09 | Faible | L | – | Fermé avec réserve | Deux classes de plus de 1 000 lignes sur les chemins les plus modifiés : IndexingRunExecutor (1 025 l., classe statique de 81 méthodes, 37 commits) et SnapshotBinaryCodecSupport (1 106 l., 20 commits) |
| AUD-QUA-03 | Faible | S | AUD-TST-02 | Fermé avec réserve | Le contrat v1 de l'explorateur mélange constantes françaises (PRETE, PERIMEE, IDENTIQUE, SOURCE_INTROUVABLE) et anglaises (READY, STALE, INDEX_NOT_READY), et ses messages mêlent les deux langues |
| AUD-ARC-07 | Faible | S | AUD-ARC-01, AUD-ARC-02, AUD-ARC-08 | Fermé avec réserve | La documentation d'architecture diverge du code sur des points que la règle A9 ne contrôle pas (ports du domaine, racines du moteur, route de l'explorateur, nombre de modules) |

## Sprint 9 — Reprises de la vérification du 19/11

**Pourquoi ici.** Deux défauts courts introduits ou laissés par les corrections des sprints 5 et 7, ouverts après leur clôture ; indépendants, ils se traitent avec les restes partiels AUD-DEP-05 et AUD-ARC-02, qui demeurent dans leurs sprints d'origine.

**Critère de sortie.** Toute entrée retirée de la liste des adaptateurs embarqués alors que la classe nomme encore une API d'infrastructure fait échouer le garde (cas d'auto-test) ; la table de symboles de l'explorateur est libérée avec sa vue ou comptée dans le budget, prouvé par un test d'éviction.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-11 | Faible | S | – | Fermé avec réserve | Règle A19 : retirer une entrée encore valide de la liste des adaptateurs embarqués lève leur protection sans que le garde le voie |
| AUD-PERF-14 | Faible | S | – | Fermé avec réserve | La table de symboles de l'explorateur survit à l'éviction de sa vue jusqu'au prochain accès à la WeakHashMap, qui n'a lieu qu'après le chargement de la vue suivante : les symboles de l'ancien snapshot restent retenus hors de tout compte |

## Sprint 10 — Reprises de la vérification du 20/11

**Pourquoi ici.** Quatre défauts courts révélés par les sprints 8 et 9 et par le découpage du garde de frontières (PR #800, #802 à #804) : trois portent sur des gardes ou des tests qui disent plus qu'ils ne prouvent, un sur la mesure du correctif d'AUD-PERF-14. Indépendants entre eux, ils se traitent avec les restes partiels AUD-DEP-05 et AUD-ARC-02, qui demeurent dans leurs sprints d'origine.

**Critère de sortie.** Le câblage de main() du garde de frontières est prouvé pour toutes ses règles ; la racine du clone disparue échoue (fail-closed) avec un test sur un vrai parcours ; la prose d'architecture décrit le garde découpé ; le temps d'une page de l'explorateur est mesuré avant et après le correctif.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-12 | Faible | S | – | Fermé avec réserve | La prose d'architecture cite encore l'ancien garde de frontières (lignes 59-85, copie dans ModuleArchitectureTest, « liste MODULES du script ») et ne décrit nulle part son découpage en huit modules |
| AUD-TST-13 | Faible | S | – | Fermé | Le garde de frontières n'est pas vérifié sur le câblage de main() pour A2, A8, A9, A16 et A19, alors que la docstring de l'auto-test annonce « every rule » |
| AUD-SEC-11 | Faible | S | – | Fermé avec réserve | RemoteCloneBudget tolère maintenant la disparition de la racine du clone pendant la marche et rend 0 octet au lieu d'échouer |
| AUD-PERF-15 | Faible | S | – | Fermé avec réserve | L'explorateur trie tous les symboles du fichier à chaque document décrit, et le temps d'une page n'est pas mesuré depuis le correctif d'AUD-PERF-14 |

## Sprint 11 — Reprises de la vérification du 25/11

**Pourquoi ici.** Onze défauts courts révélés par le sprint 10 et par les montées de version : des gardes qui disent plus qu'ils ne prouvent (A11, test-jar, câblage du garde, sommes SHA-256 des wrappers, contrôle d'empreinte de l'image Maven) et de la prose restée derrière le code (report d'ARCH-0087, frontieres-de-modules, java-api, version de Maven). Indépendants entre eux et de gravité Faible.

**Critère de sortie.** Chaque garde nouvellement posé est prouvé par une mutation rouge ; la prose d'architecture, de l'API publique et de la chaîne d'approvisionnement décrit le code du HEAD.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-13 | Faible | S | – | Fermé | A11 ne voit que les types de retour : une signature publique de MinosApplication nomme encore un type du moteur en paramètre, et une méthode publique à paramètre moteur passe le garde |
| AUD-ARC-14 | Faible | M | – | Fermé avec réserve | Quatre classes publiques du package com.minos.application reçoivent encore l'application entière et y puisent leurs ports |
| AUD-ARC-15 | Faible | S | – | Fermé | Prose résiduelle sur le report du 2026-11-19 et sur ARCH-0087 après le sprint 10 |
| AUD-ARC-16 | Faible | S | – | Fermé avec réserve | Dossier frontieres-de-modules : libellés périmés après la PR #810 |
| AUD-DEP-09 | Faible | S | – | Fermé avec réserve | Aucun gate n'exige la somme SHA-256 des distributions Maven et Gradle : supprimer `distributionSha256Sum` d'un wrapper laisse tous les contrôles verts et le wrapper exécute alors sans vérifier |
| AUD-DEP-10 | Faible | S | – | Fermé avec réserve | Le contrôle d'empreinte de l'archive Maven de l'image n'est gardé que par des assertions textuelles faibles : `sha256sum -c - \|\| true` passe tous les gates et l'archive altérée est décompressée |
| AUD-DEP-11 | Faible | S | – | Fermé avec réserve | Deux pièges récurrents des PR Dependabot ne sont écrits que dans la mémoire d'agent, ni dans le skill minos-dependency-update ni dans un gate : instantané apt au moins aussi récent que l'image, mvnw.cmd en LF dans l'index |
| AUD-DEP-12 | Faible | S | – | Fermé avec réserve | La documentation courante dit « wrapper Maven 3.10.0 » alors que le wrapper est en 3.10.2 |
| AUD-QUA-08 | Faible | S | – | Fermé | java-api.md promet un remplaçant de retentionService() que la façade n'offre pas à la demande |
| AUD-SEC-12 | Faible | S | – | Fermé avec réserve | Le contenu « une seule classe » du test-jar n'est contrôlé ni par le garde ni par l'IT d'empaquetage |
| AUD-TST-14 | Faible | S | – | Fermé avec réserve | Liste de modules de rule_functions tenue à la main : un nouveau module de règles échappe au contrôle de câblage de main() |

## Sprint 12 — Reprises de la vérification du 27/11

**Pourquoi ici.** Huit défauts courts révélés par le sprint 11 : des gardes qui laissent passer des formes voisines de ce qu'ils interdisent (méthodes génériques pour A11, clés de somme que mvnw ignore, contrôle d'empreinte déplacé, pin de fins de ligne non gardé) et des chiffres ou renvois restés derrière le code (java-api.md, STATUS, ROADMAP, SUIVI, dossier des frontières). Indépendants entre eux et de gravité Faible.

**Critère de sortie.** Chaque garde nouvellement posé rougit sur ses variantes voisines, prouvé par une mutation rouge ; les documents courants citent des chiffres, des noms et des remplaçants exacts au HEAD ; la preuve d'injection des opérations locales exerce le chemin heureux.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-QUA-09 | Faible | S | – | Fermé | java-api.md:372 promet comme remplaçant une méthode que la façade n'expose plus publiquement (projectIndexing(executorDecorator)) |
| AUD-ARC-17 | Faible | S | – | Fermé avec réserve | A11 (retours et paramètres) ne voit pas les méthodes publiques génériques de MinosApplication |
| AUD-TST-15 | Faible | S | – | Fermé avec réserve | Preuve d'injection inégale des opérations locales : un test sans assertion et un chemin heureux non exercé |
| AUD-ARC-18 | Faible | S | – | Fermé avec réserve | Le dossier frontieres-de-modules écrit encore des nombres dérivés de la politique que sa propre exigence interdit, sans contrôle |
| AUD-QUA-10 | Faible | S | – | Fermé | STATUS.md:19 et ROADMAP.md:23 écrivent « 154 cas » pour l'auto-test du garde de frontières ; le décompte réel est 332 |
| AUD-DEP-16 | Faible | S | – | Fermé | Le gate des wrappers accepte des formes de clé que mvnw ignore : `distributionSha256Sum =`, `:` ou clé indentée laissent mvnw sans vérification |
| AUD-DEP-17 | Faible | S | – | Fermé avec réserve | Gate des outils livrés : un contrôle d'empreinte placé après `tar` (nom relatif après `cd /tmp`) ou portant sur un autre fichier reste vert |
| AUD-DEP-18 | Faible | S | – | Fermé | Le pin `eol=crlf` de .gitattributes:36 n'est pas lui-même gardé : le retirer neutralise la règle i/lf des .cmd |

## Sprint 13 — Reprises de la vérification du 29/11

**Pourquoi ici.** Quatre défauts courts révélés après le sprint 12 : une limite de lecture du garde A11 (clause throws, en-tête de classe), deux restes de documentation (fabrique viaWsl retirée, suivi qui omet un changement archivé) et des garde-fous d'agent qui se contournent simplement ou ne se protègent pas eux-mêmes. Indépendants entre eux, de gravité Faible, sans effet sur le produit livré.

**Critère de sortie.** A11 refuse un type du moteur dans throws et dans l'en-tête de classe, prouvé par une mutation rouge ; les documents courants et le suivi décrivent exactement les méthodes et les changements du HEAD ; le garde de push refuse les formes simples listées et les modifications de .claude/hooks et de settings.json demandent une confirmation.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-ARC-19 | Faible | S | – | Fermé avec réserve | A11 ne lit ni la clause `throws` ni l'en-tête de classe de MinosApplication (paramètres de type, extends, implements) |
| AUD-QUA-13 | Faible | S | – | Fermé avec réserve | La documentation courante cite encore la fabrique retirée `ProjectIndexingUseCase.viaWsl` |
| AUD-QUA-14 | Faible | S | – | Fermé | Le suivi du sprint 12 ne nomme pas le onzième changement archivé le 2026-11-28, `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` |
| AUD-SEC-16 | Faible | S | – | Fermé avec réserve | Les garde-fous d'agent de .claude/hooks se contournent par des écritures simples d'un push vers main et ne sont pas protégés contre leur propre désactivation |

## Sprint 14 — Reprises de la vérification du 02/12

**Pourquoi ici.** Sept défauts relevés après les PR #859 à #862 : des plugins Claude Code non épinglés (Moyenne), une confirmation de garde de push contournable, une limite de A11 sur les superclasses, six mutants du garde qui survivent aux auto-tests, un suivi du sprint 13 périmé, une base d'image fausse dans STATUS et ROADMAP, et des notes de version manquantes. Indépendants entre eux, aucun ne touche le produit livré.

**Critère de sortie.** Les plugins sont épinglés et documentés ; les écritures de configuration git équivalentes sont confirmées ou déclarées non suivies ; A11 refuse une superclasse ; les six mutants sont tués ; le suivi décrit l'état réel du sprint 13 ; STATUS et ROADMAP disent Temurin 21 ; les notes de version 1.3.0 existent.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-17 | Moyenne | S | – | Fermé avec réserve | Plugins Claude Code déclarés dans .claude/settings.json sans épinglage, sans gate et sans documentation de chaîne d'approvisionnement |
| AUD-SEC-18 | Faible | S | – | Fermé avec réserve | La confirmation sur `-c alias.*` / `core.hooksPath` se contourne par les formes équivalentes de la même ligne |
| AUD-ARC-20 | Faible | S | – | Fermé | A11 ne lit pas les membres publics d'une superclasse du même module (limite non déclarée) |
| AUD-TST-16 | Faible | S | – | Fermé avec réserve | Auto-tests de la lecture d'en-tête/throws : six mutants du garde survivent |
| AUD-QUA-15 | Faible | S | – | Fermé | Le suivi du sprint 13 est périmé : il décrit des changements « spécifiés » ou « implémentés en local, sans PR » alors que leur code est dans main |
| AUD-QUA-16 | Faible | S | – | Fermé avec réserve | STATUS.md et ROADMAP.md écrivent « Temurin 25 » pour le Dockerfile MCP local, qui part de Temurin 21 ; aucun gate ne lie ces phrases au Dockerfile |
| AUD-QUA-17 | Faible | M | – | Fermé avec réserve | Aucune note de version pour 1.1.0, 1.2.0 et 1.3.0 ; le README renvoie encore à 1.0.1 comme seule note de version |

## Sprint 15 — Reprises de la vérification du 06/12

**Pourquoi ici.** Sept défauts Faibles relevés après les PR #863 à #873 : deux écritures de configuration git que le garde ne voit pas, des mutants qui survivent aux auto-tests des gardes, un suivi et un index d'audits de nouveau en retard, une version de pilote PostgreSQL périmée dans arc42, des liens cassés dans les propositions archivées, des formes de Temurin que la règle 15 ne lit pas et une montée de greffon Gradle que la règle 11 ne compare pas au verrou. Indépendants entre eux, aucun ne touche le produit livré.

**Critère de sortie.** Les deux écritures sont confirmées ou déclarées non suivies ; les mutants survivants sont tués ou déclarés équivalents ; le suivi et l'index décrivent le HEAD ; arc42 cite la version du POM ; les liens archivés sont réparés ou exclus explicitement ; la règle 15 lit les formes relevées ; la règle 11 compare greffons, verrou et sommes.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-19 | Faible | S | – | Fermé avec réserve | Le garde de configuration git laisse passer `New-Item -Path Env:` et l'écriture `git config commit.gpgsign false`, que la page annonce couvertes ou que la forme `-c` refuse |
| AUD-TST-17 | Faible | S | – | Fermé avec réserve | Des mutants des gardes survivent à leurs auto-tests : deux dans la lecture de `git config`, sept dans la lecture des supertypes de la façade (côté sur-refus) |
| AUD-QUA-18 | Faible | S | – | Fermé avec réserve | Le suivi et l'index des audits décrivent un état antérieur au 2026-12-06 : `audits/README.md:9` (sprint 13 « à archiver », sprint 14 « spécifié ») et `SUIVI.md:337` (trois inexactitudes de java-api.md dites non corrigées, corrigées au HEAD) |
| AUD-QUA-19 | Faible | S | – | Fermé avec réserve | arc42 05-vue-blocs cite postgresql 42.7.14 alors que le POM de minos-storage est monté à 42.7.15 |
| AUD-QUA-20 | Faible | S | – | Fermé | Huit liens relatifs cassés dans les proposal.md archivés le 2026-12-06 (profondeur de répertoire non recalculée à l'archivage) |
| AUD-QUA-21 | Faible | S | – | Fermé avec réserve | Règle 15 : formes de Temurin non vues (minuscules, tiret, « JDK », backticks, retour à la ligne, second nombre de la ligne) et liste fermée de six documents |
| AUD-DEP-19 | Faible | S | – | Fermé avec réserve | La règle 11 de check-toolchain-baseline ne compare pas la version d'un greffon Gradle déclaré (plugins { id(...) version }) au buildscript-gradle.lockfile ni ne vérifie que ses sommes existent |

## Sprint 16 — Reprises de la vérification du 13/12

**Pourquoi ici.** Quatre défauts Faibles relevés après les PR #874 à #885 : un suivi qui ignore les deux dernières PR de restes, une mémoire d'agent versionnée qui contredit sa règle, un faux positif de la règle 15 sur une liste numérotée et un plancher de couverture qu'aucun gate ne tient. Indépendants entre eux, aucun ne touche le produit livré.

**Critère de sortie.** Le suivi consigne les PR #883 et #884 et l'état au 13/12 ; la mémoire d'agent ne garde que des faits durables ; la règle 15 ignore un numéro de liste ; retirer ou abaisser le plancher de TrustedRepositoryOpening rougit.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-QUA-22 | Faible | S | – | Fermé | Le suivi et l'index des audits ne consignent pas les PR #883 et #884 : AUD-SEC-01 garde « reste : rapport JaCoCo agrégé (tâche 2.4) » et l'index date les derniers archivages du 2026-12-12 |
| AUD-QUA-23 | Faible | S | – | Fermé avec réserve | La mémoire d'agent versionnée porte des états de chantier datés que sa propre règle interdit, et se contredit sur ARCH-0087 |
| AUD-QUA-24 | Faible | S | – | Fermé | Règle 15 : « Temurin » en fin de ligne suivi d'un élément de liste numéroté à deux chiffres est lu comme un majeur, contrairement à la spécification |
| AUD-TST-19 | Faible | S | – | Fermé avec réserve | Le plancher de couverture de TrustedRepositoryOpening (AUD-SEC-01) peut être retiré ou abaissé sans qu'aucun gate ni auto-test ne rougisse |

## Sprint 18 — Reprises de la vérification du 15/12

**Pourquoi ici.** Cinq défauts Faibles relevés après les PR #886 à #898 : une montée d'outil qui a réécrit un relevé daté, un dossier de capacité sans la ligne qu'une tâche cochée annonce, une règle des tests sans lien symbolique présentée comme générale alors que 27 fichiers sautent encore sous Linux, des mutants qui survivent dans le code ajouté, et des skills OpenSpec sortis du périmètre épinglé. Le numéro 17 est celui du sprint de réserves du mainteneur, sans constat. Indépendants entre eux, aucun ne touche le produit livré.

**Critère de sortie.** STATUS.md garde le relevé daté et le gate lit Gradle partout où il est cité ; le dossier persistance-snapshots porte la ligne du bail distant ; la règle des liens symboliques est générale ou sa limite écrite, et le gate voit les formes relevées ; les mutants relevés sont tués ; la version des skills OpenSpec est fixée et documentée.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-QUA-25 | Faible | S | – | Fermé avec réserve | La montée de Gradle 9.9.4 a réécrit un relevé daté (« Docker 29.9.3 » devenu « 29.9.4 » dans STATUS.md) et oublié la mention « 9.9.3 aujourd'hui » de code-audit.md ; le gate ne lit Gradle que dans deux documents |
| AUD-QUA-26 | Faible | S | – | Fermé avec réserve | Le dossier de capacité persistance-snapshots n'a pas reçu la ligne de traçabilité du bail d'indexation distante, alors que la tâche 2.3 du changement la déclare faite |
| AUD-TST-20 | Faible | M | – | Fermé avec réserve | La règle « un test sans lien symbolique est sauté sous Windows, en échec ailleurs » est spécifiée et documentée comme générale, mais au moins 27 fichiers de test sautent encore sous Linux par assumeTrue, et le gate laisse passer 6 formes de retour silencieux |
| AUD-TST-21 | Faible | S | – | Fermé | Des mutants du code ajouté par les sprints 16 et 17 survivent à leurs auto-tests : lecture de rebase --exec, gate de mémoire d'agent, application du plancher de lignes par check-jacoco |
| AUD-SEC-20 | Faible | S | – | Fermé avec réserve | Les skills OpenSpec quittent le périmètre épinglé : générés par la CLI globale de chaque poste, de version non fixée et absente de supply-chain.md |

## Sprint 19 — Reprises des vérifications du 16/12 et du 19/12

**Pourquoi ici.** Cinq défauts Faibles relevés dans le code du sprint 18, de la PR #899 et de la PR #905 : le gel des dossiers datés d'audit qui laisse ajouter un fichier dans un dossier figé, un gate de dossiers de capacités qui lit une preuve par sous-chaîne, des formes de saut décidé par la présence du lien que le gate des gardes de test ne voit pas, des mutants qui survivent dans la règle de version OpenSpec et le signal de session, et un gabarit d'ADR qui contredit la convention du registre (GEN-0073). Indépendants entre eux, aucun ne touche le produit livré.

**Critère de sortie.** Un ajout dans un dossier daté existant demande confirmation ; une preuve chemin#méthode est vérifiée sur la méthode exacte de la classe citée ; le gate des gardes de test refuse les formes relevées ou les déclare comme limites ; les mutants relevés sont tués ; le gabarit d'ADR et GEN-0073, l'index et /minos:adr disent la même chose.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-21 | Faible | S | – | Fermé | Le gel des versions datées d'un audit (guard_paths.py) laisse ajouter sans confirmation un fichier ou un sous-dossier dans un dossier daté existant, alors que la documentation ne libère que la création d'un nouveau dossier |
| AUD-QUA-27 | Faible | S | – | Fermé | check-capability-dossiers ne vérifie une preuve `chemin#méthode` que par sous-chaîne : un nom tronqué ou homonyme passe, et la ligne ajoutée au dossier socle-d-execution cite un test porté par trois classes |
| AUD-TST-22 | Faible | S | – | Fermé | Le gate des gardes de test laisse passer un saut décidé par la présence du lien (assume sur isSymbolicLink/NOFOLLOW_LINKS) ou un abort hors catch, formes absentes des limites qu'il déclare |
| AUD-TST-23 | Faible | S | – | Fermé | Quatre mutants de la règle de version OpenSpec et du signal de session survivent à leurs auto-tests |
| AUD-QUA-28 | Faible | S | – | Fermé avec réserve | Le gabarit d'ADR remplacé par la PR #905 contredit l'ADR accepté GEN-0073 et la commande /minos:adr : identifiant à trois chiffres, statut en français dans le corps, section « Mise en œuvre » retirée |

## Sprint 20 — Reprises de la vérification du 23/12

**Pourquoi ici.** Six défauts Faibles relevés dans le code et la documentation des PR #907 à #921 : la sortie texte de doctor qui n'échappe pas le nom d'un projet, la documentation de chaîne d'approvisionnement restée sur l'ancienne action Sonar, la reprise manuelle après le changement de glibc de l'image pgvector, des références périmées laissées par la refonte du registre d'ADR, un exemple de gabarit Light faux dans /minos:adr et un appel de règle non couvert par l'auto-test du gate des identifiants de jalon. Indépendants entre eux et du sprint 19.

**Critère de sortie.** Le nom d'un projet est neutralisé dans toutes les sorties texte ; supply-chain.md décrit l'action Sonar épinglée ; un changement de collation ou de version de l'extension vector est détecté ou sa procédure est tenue ; aucune référence à un ADR archivé, aucune ancre cassée ni preuve fichier:ligne fausse ; /minos:adr cite un exemple exact pour chaque niveau ; l'auto-test rougit si main() n'appelle plus les règles de GEN-0043.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-22 | Faible | S | – | Fermé | `minos doctor` (texte) écrit le nom affiché du projet sans neutraliser les séquences de contrôle, comme `project` et `index-status` |
| AUD-DEP-20 | Faible | S | – | Fermé avec réserve | La montée majeure sonarqube-scan-action v8.5.1 -> v9.0.0 (#919) laisse supply-chain.md décrire l'ancienne action, son commit et ses garanties |
| AUD-DEP-21 | Faible | M | – | Fermé avec réserve | Changement de glibc de l'image pgvector 1.0.0 (#914) : MINOS ne détecte ni la version de collation périmée ni l'extension vector non mise à jour ; la reprise est une procédure manuelle |
| AUD-QUA-29 | Faible | S | – | Fermé avec réserve | La refonte du registre d'ADR laisse des références périmées : ADR archivés cités par la configuration Claude, ancre cassée, preuves fichier:ligne fausses et chemin vers l'ancien dossier adr/archive |
| AUD-QUA-30 | Faible | S | – | Fermé | La commande /minos:adr donne ARCH-0020 comme modèle du gabarit Light, alors qu'il suit le gabarit standard ; aucun ADR du registre ne suit le gabarit Light |
| AUD-TST-24 | Faible | S | – | Fermé | check-milestone-identifiers : l'appel des règles reprises de la règle Archgate GEN-0043 (gates permanents, workflows de jalon) n'est pas couvert par l'auto-test |

## Sprint 21 — Reprises de la seconde vérification du 23/12

**Pourquoi ici.** Quatre défauts Faibles relevés dans les PR #922 à #930 : la règle d'écriture du cache Maven de la CI qu'aucun gate ne tient, les tableaux de sprint SPR-19 et SPR-20 restés à l'état local, des preuves fichier:ligne de dossiers de capacités décalées, et une frontière du contrôle des liens courants que l'auto-test ne fixe pas. Indépendants entre eux.

**Critère de sortie.** Un gate refuse un workflow qui écrit le cache Maven hors de Verify sur main, ou l'exception est écrite ; les tableaux de sprint disent l'état fusionné ou ne sont plus versionnés ; les preuves des dossiers de capacités pointent la bonne ligne ou sont contrôlées ; l'auto-test rougit si un dossier courant sort du périmètre des liens.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-DEP-22 | Faible | S | – | Fermé avec réserve | Cache Maven (#923) : la règle « seul Verify écrit, sur main » n'est tenue par aucun gate, et supply-chain.md omet l'exception de release-windows.yml |
| AUD-QUA-31 | Faible | S | – | Fermé avec réserve | Les tableaux de sprint SPR-19 et SPR-20 versionnés figent un état local (« Intégré localement », « CI et fusion non vérifiées ») que SUIVI.md contredit, et leur générateur n'est pas dans le dépôt |
| AUD-QUA-32 | Faible | S | – | Fermé avec réserve | Des preuves `fichier:ligne` des dossiers de capacité sont décalées par les PR de la période (POM, workflows, PR #926, PR #927) ; aucun gate ne les lit |
| AUD-TST-25 | Faible | S | – | Fermé avec réserve | L'auto-test de check-archived-change-links ne fixe pas la frontière du périmètre des documents courants : exclure docs/architecture, docs/user ou docs/project entier du contrôle des liens ne rougit rien |

## Sprint 23 — Reprises de la vérification du 25/12

**Pourquoi ici.** Quatre défauts Faibles relevés dans les PR #931 à #942 : la règle des secrets d'env: qui juge le nom de la variable et pas le secret référencé, le refus de migrer un runtime PostgreSQL à racine unique qui n'est pas toujours fait avant toute écriture, BE-0089 qui se trompe sur l'exécution de son gate en CI, et un index des dossiers de capacités au décompte de diagrammes périmé. Le numéro 22 est celui du sprint du mainteneur de la campagne AUDIT-S21-S22, qui ne porte aucun constat de l'audit.

**Critère de sortie.** Un secret n'est confié qu'à une variable dont le nom le permet, et les clés non lues échouent ; le refus de migration a lieu avant toute écriture ou la documentation dit quand il vient après ; BE-0089 décrit l'exécution réelle de son gate ; le décompte des diagrammes est juste ou contrôlé.

**Prérequis des sprints antérieurs.** aucun.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-23 | Faible | S | – | Fermé avec réserve | La règle des secrets d'`env:` de job ou de workflow juge le nom de la variable, pas le secret : `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une clé que ENV_ENTRY ne lit pas hérite du nom autorisé de la ligne précédente |
| AUD-QUA-33 | Faible | S | – | Fermé avec réserve | Le refus de migrer un runtime PostgreSQL à racine unique n'est « avant toute modification » que si l'hôte lit les deux fichiers sous leur forme canonique ; la documentation et la spec l'affirment sans condition |
| AUD-QUA-34 | Faible | S | – | Fermé | BE-0089 (ADR accepté le 24/12) affirme que check-semantic-retrieval-consistency.py n'est lancé que par les run-final M23/M24 et qu'aucun workflow ne l'exécute ; la CI le joue sur le dépôt à chaque PR |
| AUD-QUA-35 | Faible | S | – | Fermé | L'index des dossiers de capacité donne un nombre de diagrammes périmé après les sprints 21 et 22 (controles-de-fusion 10 au lieu de 15, persistance-snapshots 11 au lieu de 12) ; aucun gate ne lit cette colonne |

## Sprint 31 — Déjà porté par la campagne AUDIT-S30-S32 (SPR-31)

**Pourquoi ici.** Deux défauts dont le correctif est écrit sur la branche fury/AUDIT-S31-S32 et n'est pas dans main au 7380c26c. Aucun travail nouveau : ils se ferment à la vérification qui suit la fusion. Les numéros 24 à 30 et 32 sont ceux de sprints du mainteneur qui ne portent aucun constat de l'audit.

**Critère de sortie.** Dans main, l'adresse de remote rendue suit une grammaire fermée et null sinon ; une mesure Windows de la fraîcheur sur le même corpus est écrite et passe sous le délai d'un client MCP.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-PERF-19 | Moyenne | M | – | Ouvert · **nouveau 27/12** | Fraîcheur et change-impact sans liste relisent tout l'arbre : 37 à 72 s sous Windows pour 4 098 fichiers, correctif prêt hors de main |
| AUD-SEC-25 | Faible | S | – | Ouvert · **nouveau 27/12** | originRemote ne rend pas null pour toute valeur qui n'est pas un remote réseau reconnu, contrairement à la spec analyse-git |

## Sprint 33 — Dispositif : dérogations, garde-fous et preuves manquantes

**Pourquoi ici.** D'abord ce qui a une date (deux dérogations OSV au 2027-01-15, dont l'expiration bloque toute PR), puis les garde-fous d'agent et les tests qui laissent survivre des régressions du code livré depuis le 25/12. Presque aucun code applicatif.

**Critère de sortie.** Chaque dérogation OSV est renouvelée ou retirée, avec sa raison et sa date au suivi ; une écriture par outil sous .git/ et toute création de tag demandent confirmation ; chaque mutant nommé dans les constats rougit un test ; les zones créées depuis le 25/12 ont un scope JaCoCo ou une dispense écrite.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** AUD-DEP-23 en premier (échéance du 2027-01-15).

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-DEP-23 | Faible | S | – | Ouvert · **nouveau 27/12** | Deux dérogations OSV (glob, undertow-core) expirent le 2027-01-15 sans réévaluation planifiée ; le suivi n'en cite qu'une |
| AUD-SEC-27 | Faible | S | – | Ouvert · **nouveau 27/12** | Le registre qui prouve l'accord du propriétaire (`.git/fury/<campagne>.json`) n'est pas protégé par guard_paths.py contre les outils d'édition ; la documentation ne déclare que la voie du shell |
| AUD-SEC-28 | Faible | S | – | Ouvert · **nouveau 27/12** | Les six règles `ask` de `git tag` ne couvrent que les formes courtes : hors mode default, d'autres créations de tag passent sans confirmation |
| AUD-TST-26 | Faible | S | – | Ouvert · **nouveau 27/12** | Fraîcheur du snapshot : trois mutants survivent, dont deux qui taisent une liste de changements coupée |
| AUD-TST-27 | Faible | S | – | Ouvert · **nouveau 27/12** | Masque d'identité MCP : les étiquettes From, Committer et Co-author peuvent disparaître sans faire échouer un test |
| AUD-TST-28 | Faible | S | – | Ouvert · **nouveau 27/12** | Trois propriétés du code ne sont tenues par aucun test : décompte d'un cycle, cinq preuves au plus, fullFile d'une lecture coupée |
| AUD-TST-29 | Faible | S | – | Ouvert · **nouveau 27/12** | Lecture du compte du processus Windows : quand le runner est élevé, les tests acceptent n'importe quel refus et rien ne le signale |
| AUD-TST-30 | Faible | S | – | Ouvert · **nouveau 27/12** | Les zones créées depuis le 25/12 n'ont pas de scope JaCoCo nominatif, et NewFileOwner et ProcessAccount n'ont pas de plancher de classe |
| AUD-TST-31 | Faible | S | – | Ouvert · **nouveau 27/12** | Des mutants du code ajouté depuis le 25/12 survivent à leurs auto-tests : portée d'une campagne FURY, manifeste modifié après l'accord, lecture des secrets d'une étape, volume de la base de test |

## Sprint 34 — Bornes des lectures et message d'un secret absent

**Pourquoi ici.** Les fichiers touchés ici (analyse Git, lecture de source, impact, réglages PostgreSQL) ont vu leurs preuves renforcées au sprint 33. À faire après la fusion de SPR-31, qui modifie aussi l'analyse Git.

**Critère de sortie.** Texte des commits, nombre de lignes d'une source et symboles visités ont chacun une borne testée et une limitation déclarée dans la réponse ; un secret PostgreSQL absent, vide ou illisible a une cause nommée dans la sortie de doctor.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** AUD-SEC-24 après la fusion de SPR-31 (mêmes fichiers).

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-SEC-24 | Faible | S | – | Ouvert · **nouveau 27/12** | Le texte des commits (sujet, auteur) échappe au budget de ressources de l'analyse Git : un dépôt non fiable peut épuiser le tas |
| AUD-SEC-26 | Faible | S | – | Ouvert · **nouveau 27/12** | LocalSourceReader borne les octets d'une source mais pas le nombre de lignes : un fichier de 16 Mio de lignes vides retient environ 450 Mio |
| AUD-QUA-36 | Faible | S | – | Ouvert · **nouveau 27/12** | Un secret PostgreSQL absent, vide ou illisible n'est rapporté que par « IOException », alors que le dépannage renvoie à ce message |
| AUD-PERF-18 | Faible | M | – | Ouvert · **nouveau 27/12** | L'analyse d'impact n'est bornée ni en symboles visités ni en mémoire : `limit` ne coupe qu'après le parcours, et chaque arête recopie son chemin entier |

## Sprint 35 — Documentation utilisateur et projet

**Pourquoi ici.** Après le code, pour ne pas la réécrire deux fois. Pages d'installation, réglages, notes de version, statut, risques, suivi et feuille de route.

**Critère de sortie.** Une personne qui part de README installe la dernière release avec le bon JDK et trouve chaque réglage PostgreSQL ; STATUS, ROADMAP, registre des risques et suivi donnent le même état pour chaque sprint, au HEAD de fin de sprint.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** libre.

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-DOC-02 | Faible | S | – | Ouvert · **nouveau 27/12** | Les guides d'installation contredisent l'assistant Windows : modes MCP « simultanés » et racine des projets Docker qui n'est plus demandée |
| AUD-DOC-03 | Faible | S | – | Ouvert · **nouveau 27/12** | STATUS.md se contredit (date d'en-tête, sprints 5 à 11 « à traiter », SH-12 seul reste) et omet les sprints 23 et 30 |
| AUD-DOC-04 | Faible | S | – | Ouvert · **nouveau 27/12** | Le registre des risques garde des états d'août : R-23 et R-24 « en qualification », R-25 ouvert et clos, workflow supprimé cité |
| AUD-DOC-05 | Faible | S | – | Ouvert · **nouveau 27/12** | Le suivi de l'audit et l'index des audits ne disent rien des sprints 22 et 24 à 30, alors que les tableaux de sprint y renvoient pour la fusion |
| AUD-DOC-06 | Faible | S | – | Ouvert · **nouveau 27/12** | L'installation depuis les sources exige « JDK 24.x uniquement » alors que le build refuse tout JDK autre que 21 ; aucun gate ne lit cette page |
| AUD-DOC-07 | Faible | S | – | Ouvert · **nouveau 27/12** | Les pages d'installation donnent la 1.0.1 en exemple et des commandes de build en 1.1.0, alors que la 1.3.0 est publiée |
| AUD-DOC-12 | Faible | S | – | Ouvert · **nouveau 27/12** | Les notes de la prochaine version n'annoncent ni l'explorateur, ni la carte 2D, ni pgAdmin, livrés après la 1.3.0 |
| AUD-DOC-13 | Faible | S | – | Ouvert · **nouveau 27/12** | Aucune page utilisateur ne présente les réglages d'un PostgreSQL externe hors assistant (clés, variables, secret par fichier) |
| AUD-DOC-14 | Faible | S | – | Ouvert · **nouveau 27/12** | La feuille de route date la 1.2.0 du 30 août et renvoie, pour l'explorateur livré, à un plan qui dit « Aucun lot n'est implémenté » |

## Sprint 36 — Documentation d'architecture et développeur

**Pourquoi ici.** En dernier : elle décrit le code tel que les sprints précédents l'ont laissé. arc42 d'abord, parce que sa procédure de retour arrière est fausse.

**Critère de sortie.** arc42, contrats publics, scénarios qualité et ADR décrivent le code au HEAD de fin de sprint ; aucune page courante ne cite un ADR archivé comme décision en vigueur, un test inexistant ou un nombre d'outils recopié.

**Prérequis des sprints antérieurs.** aucun.
**Ordre interne.** AUD-DOC-01 en premier (procédure de retour arrière).

| ID | Sévérité | Effort | Dépend de | Statut (27/12) | Titre |
|---|---|---|---|---|---|
| AUD-DOC-01 | Moyenne | M | – | Ouvert · **nouveau 27/12** | Le dossier arc42, présenté comme courant, décrit un état dépassé, dont un retour arrière « au JAR précédent » que la base migrée refuse |
| AUD-DOC-08 | Faible | S | – | Ouvert · **nouveau 27/12** | cli.md omet semantic status, hybrid status et les opérations ide ; l'aide générale et le catalogue généré omettent mcp et semantic projection |
| AUD-DOC-09 | Faible | S | – | Ouvert · **nouveau 27/12** | Contrats publics périmés dans la documentation développeur : 16, 23 et 26 outils MCP au lieu de 36, code de sortie 3 absent des « codes stables » |
| AUD-DOC-10 | Faible | M | – | Ouvert · **nouveau 27/12** | 85 renvois d'arc42 et des diagrammes citent comme preuve ou principe en vigueur des ADR remplacés, sous une forme « ADR-NNNN » qui ne distingue pas les archives |
| AUD-DOC-11 | Faible | S | – | Ouvert · **nouveau 27/12** | Deux scénarios qualité citent des tests qui n'existent pas et un type de preuve inexistant ; la commande find-symbol donnée en exemple est refusée |
| AUD-DOC-15 | Faible | S | – | Ouvert · **nouveau 27/12** | ARCH-0072 (ADR en vigueur) affirme que check-java-ast-provider-consistency.py n'est lancé par aucun workflow ; la CI le joue à chaque PR |
| AUD-DOC-16 | Faible | S | – | Ouvert · **nouveau 27/12** | La documentation de l'accord FURY dit que l'effet finit avec l'arbre de travail et que la demande nomme les ADR ; les deux affirmations ont un contre-exemple |

## Constats Info, hors sprint

Ils documentent ce qui tient et ne demandent aucune action. Plusieurs expliquent pourquoi un risque est déjà borné : ne pas les « corriger » par erreur.

- **AUD-ARC-10** (Architecture) : Ce qui tient, à ne pas « corriger » : graphe de modules acyclique et conforme aux POM, garde vert avec 252 auto-tests, aucune arête d'import sans dépendance déclarée, explorateur correctement isolé
- **AUD-ARC-21** (Architecture) · **nouveau 27/12** : La façade et le catalogue MCP grossissent sans cliquet : 4 accesseurs et 5 outils de plus en deux jours, deux constructeurs de câblage au-delà de 80 lignes
- **AUD-DEP-07** (Dépendances) : Ce qui tient (à ne pas « corriger ») : 104 usages d'actions épinglés par SHA, aucun `pull_request_target`, permissions minimales, gates de chaîne d'approvisionnement verts, verrous npm sans avis, veille des outils fail-closed
- **AUD-PERF-12** (Performance) : Ce qui tient dans l'explorateur et la projection : calcul hors requête, réponses bornées, front léger, recherche pgvector exacte décidée
- **AUD-QUA-07** (Qualité) : Hygiène de base toujours solide et mesurée : 0 TODO/FIXME, 0 printStackTrace, 41 catch vides tous commentés, 0 cast générique ni type brut, duplication Java inférieure à 1 %, 13 méthodes de plus de 80 lignes (16 au 10/10), gates qualité verts
- **AUD-SEC-06** (Sécurité) : minos-explorer (nouveau) : la frontière HTTP locale tient — liaison loopback, Host/Origin/Sec-Fetch-Site, jeton 256 bits comparé en temps constant, CSP stricte, front sans innerHTML
- **AUD-SEC-07** (Sécurité) : Mode conteneur de minos-explorer : port joignable par les autres conteneurs des réseaux minos-runtime/minos-explorer-ingress et sortie réseau ouverte — limites documentées, le jeton reste la barrière
- **AUD-SEC-08** (Sécurité) : Voie WSL2 (nouvelle) : environnement en liste d'autorisation, wsl.exe absolu, scope systemd, sortie bornée, provider sous bac à sable Linux et artefact revérifié par empreinte
- **AUD-SEC-09** (Sécurité) : SQL : aucune concaténation de valeur ; toutes les requêtes sont paramétrées et les identifiants de schéma passent par enquoteIdentifier / format('%I')
- **AUD-SEC-10** (Sécurité) : Inspection pgAdmin : rôle minos_inspect en lecture seule par privilèges (liste fermée de tables, projects sans root_value), secrets en fichiers, port publié sur la boucle locale
- **AUD-TST-11** (Tests) : La voie WSL2 n'a aucun test bout en bout en CI : tous ses tests simulent wsl.exe ; la qualification réelle est manuelle (décision documentée)
- **AUD-TST-12** (Tests) : Ce qui tient : 0 @Disabled, 0 Mockito, 4 315 méthodes de test, 36 classes PostgreSQL réelles exigées en CI Linux, confinement en mode requis sur les deux OS, explorateur couvert côté sécurité, 62/62 gates verts et tous les test_*.py câblés
