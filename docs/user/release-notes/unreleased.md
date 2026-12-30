# MINOS — prochaine version (non publiée)

Statut : **EN PRÉPARATION** — ces notes rejoignent le fichier `<version>.md` de la prochaine release.

## Schéma PostgreSQL 7 et format local 3 de l'index sémantique

- **Sauvegarder la base avant la mise à jour.** À la première ouverture, MINOS migre une base de schéma 1 à 6 vers le
  schéma 7, en une transaction. Une version antérieure de MINOS refuse ensuite cette base
  (`PostgreSQL schema is newer than this MINOS runtime`) : revenir en arrière demande la sauvegarde.
- Le schéma 7 ajoute `semantic_index_meta.document_version` : la version du contenu et du découpage des documents de
  chaque index sémantique. Un index existant prend la version 1, la version courante : il reste `READY`.
- Un MINOS plus ancien encore démarré sur la base migrée échoue à écrire un index sémantique jusqu'à son remplacement ;
  l'index existant reste inchangé. Arrêter les anciens processus avant la mise à jour.
- Avec le stockage local, l'index sémantique s'écrit dans `index-v3.bin`. Un `index-v1.bin` ou `index-v2.bin` reste lu, et
  il est supprimé à la prochaine écriture de l'index. Une version antérieure de MINOS ne voit pas `index-v3.bin` : elle
  annonce un index `MISSING`, à reconstruire par une synchronisation.
- L'état de l'index sémantique peut porter la limitation `SEMANTIC_INDEX_DOCUMENTS_STALE` (état `STALE`) : ses documents
  sont d'une autre version. Une synchronisation le reconstruit et ne recalcule que les vecteurs des contenus modifiés.

## Refus nommés à l'ouverture

- Un pointeur de snapshot actif illisible est refusé par un message qui finit par `(active.pointer)`.
- Une étape de migration PostgreSQL en échec donne `PostgreSQL schema migration to version <n> failed` ; la base reste
  inchangée.
- Un tenant dont la chaîne d'audit est altérée est refusé par `altered hosted audit chain`, au lieu de
  `invalid hosted tenant payload`.

## Diagnostic d'un stockage indisponible

- Un PostgreSQL qui ne s'ouvre pas nomme la famille de sa cause : le message
  `unable to initialize MINOS PostgreSQL backend` finit par un code entre parenthèses (`POSTGRES_UNREACHABLE`,
  `POSTGRES_AUTHENTICATION_REFUSED`, `POSTGRES_DATABASE_NOT_FOUND`, `POSTGRES_PRIVILEGE_REFUSED` ou
  `POSTGRES_OPEN_FAILED`). Un script qui le comparait à l'égalité doit comparer son préfixe.
- Un mot de passe PostgreSQL indisponible a son propre code : `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` quand le fichier
  désigné ne donne aucun mot de passe, `POSTGRES_CREDENTIAL_MISSING` quand rien n'est configuré. Ces cas étaient rendus
  par le nom d'une classe Java, sans cause ; `storage.cause` y valait `STORAGE_OPEN_FAILED`. Un script qui attendait
  cette valeur doit accepter les deux codes.
- Le refus d'une URL PostgreSQL sans le préfixe attendu, ou dont un paramètre a un nom qui ressemble à un secret, est
  désormais lisible. Le nom d'un paramètre refusé n'est rendu que s'il est simple (lettres, chiffres, `_`), suivi de `=`
  et sans ressemblance avec un secret ; sinon le message porte `(name withheld)`.
- `minos doctor` rend son rapport quand le stockage ne s'ouvre pas, au lieu d'échouer : section `storage` à l'état
  `UNAVAILABLE` avec le code, sections non inspectées nommées (`notInspected` en JSON), verdict `ACTION_REQUIRED`,
  code 1. Stockage ouvert, la section vaut `AVAILABLE`.
- Les autres commandes gardent `error: MINOS bootstrap failed: …`, suivi de ``; run `minos doctor` ``.
- Codes et remèdes : [Le stockage ne s'ouvre pas](../troubleshooting.md#le-stockage-ne-souvre-pas).

## Diagnostic des échecs internes

- Un échec interne du serveur MCP répond `error: MINOS tool execution failed (ref <référence>)` : la référence figure
  aussi sur la ligne de stderr du serveur (outil, classes, origine). Un client qui comparait la réponse à l'égalité doit
  comparer son préfixe `error: MINOS tool execution failed`.
- Un journal privé, désactivé par défaut (`MINOS_DIAGNOSTIC_LOG=enabled`), garde la pile de chaque échec interne du MCP,
  de la CLI, de l'API Java et de la voie WSL2 sous `MINOS_HOME/logs/internal-failures/`. Voir
  [Diagnostiquer un échec interne](../diagnostic-d-un-echec-interne.md).

## API Java : reclassement d'une erreur d'argument interne

Un appel de l'API Java ne rend `INVALID_REQUEST` que pour une erreur d'usage voulue pour l'appelant (paramètre invalide,
document inconnu, référence de projet non résolue). Une `IllegalArgumentException` levée par un service pendant un appel
aux paramètres valides, c'est-à-dire un défaut interne, est désormais rendue `EXECUTION_FAILURE` (sans cause, message
redacté) et tracée ; elle était rendue `INVALID_REQUEST`. Aucune valeur de `ErrorCode` n'est ajoutée ni retirée.
Un appelant qui traitait `INVALID_REQUEST` comme « corrigez votre requête » pour tout cas doit aussi traiter
`EXECUTION_FAILURE` comme un échec à signaler.

## MCP : liste des projets enregistrés

- Le tool `minos_projects` liste les projets enregistrés (identifiant, nom, nom du répertoire racine, état d'index,
  snapshot actif), sans argument, au plus 1000, sans chemin absolu. Voir
  [Serveur MCP](../mcp.md#catalogue-des-tools).
- Sur le MCP, l'erreur d'un projet inconnu ou ambigu finit par
  `; call the minos_projects tool to list the registered projects` et ne cite plus `minos project list`. Un client qui
  comparait ce message à l'égalité doit comparer son préfixe. Les messages de la CLI et de l'API Java ne changent pas.

## MCP : descriptions des tools et instructions du serveur

- Les descriptions de `tools/list` ne citent aucun jalon interne, et celle de chaque tool qui prend un `symbolId` nomme
  `minos_find_symbols`, qui le fournit. Elles précisent aussi ce que rendent `minos_module_context`,
  `minos_architecture_graph` avec un module, `minos_impact_v2` et `minos_runtime_report`.
- Les instructions rendues à l'initialisation nomment le premier tool à appeler, `minos_projects`, et disent qu'une liste
  vide accompagnée de `limitations` n'est pas une preuve d'absence.
- Aucun nom de tool ni réponse ne change. Un client qui compare une description à l'égalité voit une différence.

## MCP : symbole désigné par son nom qualifié

- Les dix tools qui prennent un `symbolId` acceptent à sa place `qualifiedName`, le nom qualifié exact d'un symbole du
  projet : la réponse est celle de l'appel par identifiant. Un nom inconnu, porté par une dépendance seulement ou porté
  par plusieurs symboles est refusé sans exécuter le tool. Voir [Serveur MCP](../mcp.md#catalogue-des-tools).
- Le schéma publié de ces tools ne liste plus `symbolId` dans `required` : la règle « exactement un des deux » est dans la
  description des deux arguments, et le serveur la vérifie. Un client qui construit ses appels depuis `required` doit lire
  ces descriptions.
- Les appels avec `symbolId` ne changent pas. Un appel sans aucun des deux répond
  `error: pass exactly one of symbolId and qualifiedName` au lieu de `error: missing required MCP argument: symbolId`.

## MCP : lecture d'une source indexée

- Le tool `minos_source` rend une plage de lignes d'un fichier à partir du `fileId` rendu par un autre tool, sous un
  budget de 256 à 32768 tokens. Le contenu vient du disque, ce que déclare la limitation
  `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE`.
- Seul un fichier qui porte au moins un symbole dans le snapshot actif est lu. Tout autre fichier, présent ou non, reçoit
  `error: no readable source of the active snapshot has this fileId` et n'est pas ouvert.
- Un secret écrit en clair dans une source indexée est rendu au modèle connecté. Voir
  [Serveur MCP](../mcp.md#catalogue-des-tools).
- `minos get-source` et l'API Java ne changent pas.

## MCP : fraîcheur du snapshot

- Le tool `minos_snapshot_freshness` dit si les fichiers du projet ont changé depuis l'indexation du snapshot actif :
  `FRESH`, `STALE` avec les nombres de fichiers ajoutés, modifiés et supprimés et une liste bornée de chemins relatifs, ou
  `UNKNOWN` avec une raison. Voir [Serveur MCP](../mcp.md#catalogue-des-tools).
- Il lit et hache tout l'arbre du projet, ce qui prend de quelques secondes à quelques dizaines de secondes sous Windows sur
  quelques milliers de fichiers. Un résultat est réutilisé 5 secondes au plus, ce que déclare `FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO`.
- Un snapshot importé, ou produit pendant qu'un fichier changeait, n'a pas d'empreinte de référence : la réponse est
  `UNKNOWN`.
- `minos_index_status` ne change pas et ne parcourt toujours aucun dépôt.

## Windows : lecture des fichiers d'un projet plus rapide

- Sous Windows, l'indexation, `minos_snapshot_freshness` et l'impact de fichiers modifiés lisent les fichiers du projet
  environ 4 fois plus vite, dans les mesures faites sur un poste. Voir « Coût » dans [Serveur MCP](../mcp.md#catalogue-des-tools).
- Les empreintes ne changent pas : un index existant reste à jour. Un lien ou une jonction dans le chemin d'un fichier reste
  refusé.
- Sous Windows, un fichier ou un répertoire dont le nom finit par un point ou une espace est refusé : le projet ne s'indexe pas
  tant que ce nom n'est pas changé, ou le fichier exclu par `.minosignore` (pour une espace finale, écrire `?` à sa place).
- Linux ne change pas.

## MCP : activité Git

- Le tool `minos_git_activity` rend les commits récents, les fichiers et les zones les plus modifiés du dépôt d'un projet,
  avec les bornes de `minos git-activity`. Voir
  [Serveur MCP](../mcp.md#catalogue-des-tools).
- Aucun nom ni adresse d'auteur n'est rendu, ni le chemin du dépôt. Les adresses et les lignes d'identité
  (`Signed-off-by:`…) écrites dans le sujet d'un commit sont remplacées par `[masked]` ; le reste du sujet est un texte
  libre, rendu tel quel au modèle connecté.
- Le tool répond sur un répertoire de données en lecture seule. Un dépôt qui appartient à un autre compte que celui de MINOS
  reste refusé ; c'est le cas courant du serveur MCP en Docker, qui a son propre compte.
- La sortie de `minos git-activity` et l'API Java ne changent pas.

## MCP : choisir les outils publiés

- `minos mcp --tools core` publie une liste réduite de quinze outils au lieu de tout le catalogue. Sans l'option, ou avec
  `--tools all`, rien ne change : même liste, mêmes descriptions, mêmes schémas. Voir
  [Publier moins d'outils](../mcp.md#publier-moins-doutils).
- Ce choix raccourcit le catalogue. Ce n'est pas une protection, et son effet sur les réponses d'un assistant n'est pas
  mesuré.
- Avec Docker, `--tools core` demande un conteneur créé depuis une image de cette version. Un conteneur plus ancien est
  refusé avec le code 1 ; sans l'option, il reste utilisable.
- Un argument inconnu de `minos mcp` donne le code 2, sans ouvrir `MINOS_HOME`. Le serveur lancé directement, comme dans le
  conteneur, refuse de même un argument inconnu, qu'il ignorait.
- L'installeur Windows ne connaît pas `--tools`. Il conserve en général une entrée modifiée, mais réécrit celle de Codex
  Desktop : y remettre le choix après chaque installation. Le détail par client est dans
  [Publier moins d'outils](../mcp.md#publier-moins-doutils).

## Activité Git : adresse du dépôt distant

- `originRemote` est rendu pour une URL `https`, `http`, `ssh` ou `git` à hôte et chemin, ou une forme SCP `hôte:chemin`,
  sans identifiants, requête, fragment, suffixe `.git` ni barre finale. La règle est la même pour `minos git-activity`,
  l'API Java et `minos_git_activity`.
- Toute autre valeur est rendue `null`, avec la limitation `ORIGIN_REMOTE_NOT_DISCLOSED`. C'est aussi le cas d'une adresse
  valide pour Git mais inhabituelle : caractères accentués, adresse IPv6, autre schéma (`ftp`, `svn+ssh`…), alias SSH qui
  porte un nom réservé (`git`, `file`…), plus de 2 048 caractères. Un client doit accepter `null`.
- En `ssh`, en `git` et en forme SCP, un hôte qui désigne la machine (`localhost`, `127.0.0.1`…) donne `null` ; une forge
  locale en `http` ou `https` reste rendue.
- `repositoryId` ne change pas. Voir [API Java](../java-api.md).

## Activité Git : textes très longs

- Un sujet de commit de plus de 1 024 caractères est rendu coupé, entre deux mots, et la réponse le signale par la limitation
  `COMMIT_TEXT_TRUNCATED`. La règle est la même pour `minos git-activity`, l'API Java et `minos_git_activity`.
- Un nom d'auteur ou une adresse demandée de plus de 256 caractères, et un chemin de plus de 4 096, ne sont plus rendus en
  entier non plus : la réponse le signale. Un historique ordinaire est rendu comme avant.
- Un commit mal formé, dont l'auteur ou la date sont illisibles, n'empêche plus de lire l'activité du dépôt : la réponse le
  signale par `COMMIT_IDENTITY_UNREADABLE`.
- La lecture d'un commit au contenu démesuré s'arrête et la réponse le signale par `DIFF_SCAN_TRUNCATED` ; celle d'un
  historique démesuré aussi, avec `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`.
- MINOS emploie moins de mémoire pour lire un long historique et pour lire un fichier source de nombreuses lignes. Le contenu
  rendu d'une source ne change pas.

## Dépôts Git au format SHA-256 : refus clair

- MINOS lit l'historique des dépôts Git au format d'objets SHA-1 seulement. Un dépôt SHA-256 est refusé par un message qui le
  dit, sur `minos git-activity`, `minos hotspots`, l'API Java (`IO_FAILURE`) et `minos_git_activity`. Il échouait auparavant
  par un message interne.
- Un dépôt SHA-256 **sans commit** était rendu comme un historique vide : il est maintenant refusé aussi.
- `minos remote materialize` et `minos remote index` refusent un `--commit` de 64 caractères en disant que c'est un
  identifiant SHA-256, avant tout accès réseau.
- L'indexation d'un projet dont le dépôt est en SHA-256 ne change pas, ni la lecture d'un dépôt SHA-1.

## Dépôt Git présent mais inutilisable

- Un projet dont l'entrée `.git` existe mais ne peut pas servir (droits refusés, `HEAD` altéré, fichier `.git` cassé) était
  annoncé hors de tout dépôt Git. `minos hotspots` et `minos git-activity` disent maintenant que son dépôt est inutilisable :
  `The Git repository of the project cannot be used: …`. Un script qui comparait l'ancien message doit accepter les deux.
  Si un dépôt valide se trouve au-dessus, c'est toujours lui qui est lu, avec la limite `REPOSITORY_ABOVE_PROJECT_ROOT`.
- Avec l'API Java, ce cas est rendu `IO_FAILURE` au lieu de `EXECUTION_FAILURE`.
- Un dépôt SHA-256 dont la `HEAD` est détachée est refusé par le nom de son format, aussi par `minos_git_activity`. Dans les autres
  cas, la réponse de ce tool ne change pas.
- La recherche dans la documentation refuse les mêmes dépôts qu'avant, avec ce même message.

## CLI et MCP : impact de fichiers modifiés

- La commande `minos change-impact` et le tool `minos_change_impact` estiment l'impact potentiel d'un ensemble de fichiers et
  nomment les tests liés à ces fichiers. Les deux rendent le même JSON. Le catalogue compte 37 tools. Voir
  [Référence CLI](../cli.md#impact-de-fichiers-modifiés) et [Serveur MCP](../mcp.md#catalogue-des-tools).
- Sans liste de fichiers, l'analyse porte sur les fichiers changés depuis l'indexation. Elle lit et hache alors tout l'arbre du
  projet, ce qui prend de quelques secondes à quelques dizaines de secondes sous Windows sur quelques milliers de fichiers.
- Tous les symboles d'un fichier sont pris comme modifiés, même si une seule ligne a changé ; chaque réponse le déclare.
- `minos impact`, `minos_impact` et l'API Java ne changent pas.

## Impact : moins de mémoire sur un projet dense

- L'analyse d'impact ne construit le chemin détaillé que des symboles rendus. Sur un graphe d'essai de 256 000 relations, à la
  profondeur 32, elle alloue environ 50 fois moins de mémoire. Aucun projet réel n'a été mesuré.
- `minos impact`, `minos change-impact`, `minos ide impact-v2`, `minos_impact`, `minos_impact_v2`, `minos_change_impact` et l'API
  Java en profitent. Leurs résultats, leur ordre et leurs limitations ne changent pas.

## CLI : aide générale

- `minos --help` liste désormais `minos mcp` et `minos semantic projection`. `minos mcp` existait déjà : seule sa
  ligne d'aide est nouvelle.

## CLI : règles d'architecture

- La commande `minos architecture-check` compare le graphe de modules à un fichier de règles : dépendances interdites et cycles.
  Elle sort en `1` quand une règle est violée, avec le rapport sur la sortie standard. Voir
  [Vérifier des règles d'architecture](../architecture-graph.md#vérifier-des-règles-darchitecture).
- Le fichier de règles est un JSON de version 1 à clés fermées. MINOS n'en cherche aucun dans le projet analysé.
- Aucune violation observée ne prouve pas la conformité : le rapport répète les limitations du graphe. Un snapshot
  dont aucun symbole ne porte de module est refusé.
- `minos architecture`, les tools MCP et l'API Java ne changent pas.

## CLI : activité et centralité par module

- La commande `minos hotspots` rend, pour chaque module, son activité Git sur une fenêtre et sa centralité dans le graphe
  d'architecture. Voir [Rapprocher activité et centralité](../architecture-graph.md#rapprocher-activité-et-centralité).
- Les deux signaux sont séparés : aucun score n'est calculé, et chaque rapport déclare que l'activité n'est pas l'importance.
- Les fichiers modifiés hors de tout module sont comptés à part. Aucun nom ni adresse d'auteur n'est rendu.
- Un snapshot dont aucun symbole ne porte de module rend une liste vide et la limitation `NO_MODULE_IN_SNAPSHOT`.
- `minos git-activity`, `minos architecture`, les tools MCP et l'API Java ne changent pas.

## CLI : santé d'un dépôt

- La commande `minos health` réunit sur une page les cycles entre modules, les dépendances interdites observées, les modules les
  plus modifiés et, avec `--freshness`, l'écart entre les fichiers et l'index. Voir
  [Lire la santé d'un dépôt](../architecture-graph.md#lire-la-santé-dun-dépôt).
- Elle ne donne ni note ni verdict, et sort en `0` dès que la page est rendue. `minos architecture-check` reste la commande qui
  fait échouer une CI.
- Une section qui ne peut pas être calculée dit pourquoi ; les autres sont rendues.
- Quand l'activité lue est incomplète, le nombre de modules modifiés est donné comme un minimum.
- `minos hotspots`, `minos architecture-check`, les tools MCP et l'API Java gardent leurs réponses,
  sauf pour un dépôt Git présent mais inutilisable, décrit plus haut.

## CLI : comparer deux index

- La commande `minos compare` montre les différences entre un index conservé et l'index actif : symboles ajoutés, retirés,
  changés de fichier ou de signature, et fichiers modifiés. Voir [Comparer deux index](../cli.md#comparer-deux-index).
- Un symbole qui a seulement changé de ligne n'est pas une différence. Les corps de méthode et les relations ne sont pas
  comparés, et chaque rapport le dit.
- Elle marche sur le stockage local et sur PostgreSQL. La durée de conservation des index ne change pas : l'actif et les deux
  précédents. Les tools MCP et l'API Java ne changent pas.
- Une implémentation tierce du port `CodeKnowledgeSnapshotStore` reste valide : ses deux nouvelles méthodes ont un
  comportement par défaut, qui ne connaît que l'index actif.

## Import SCIP : module de chaque symbole

- `import-scip`, `index --scip` et `importScip` de l'API Java rattachent chaque symbole local à son module, comme `minos index`.
  `architecture-check`, `hotspots` et le filtre par module répondent donc sur un index importé. `--module` garde son sens : sa
  valeur vaut pour tous les symboles.
- Un snapshot déjà importé garde son contenu, sans module : importer l'artefact de nouveau pour l'obtenir.
- Si la découverte du projet échoue, l'import réussit sans module et son `diagnostic` le dit.
- Le `snapshotId` par défaut d'un import a une nouvelle forme, `scip-<24 hexa>-<12 hexa>`. Une session d'exécution exportée avant le
  réimport cite l'ancien identifiant et `minos runtime import` la refuse : l'exporter de nouveau.

## Recherche hybride : mots d'un identifiant composé

- Le signal lexical reconnaît les mots d'un nom de code composé : « greeting service » trouve `GreetingService`,
  `greeting_service` et l'inverse. `minos_hybrid_search`, `minos_hybrid_context`, `minos ide hybrid-search`,
  `minos ide hybrid-context`, le mode hybride de l'explorateur, l'API Java et les candidats exportés vers NEXUS
  suivent cette règle. Il n'y a pas de réglage.
- **Les scores et l'ordre des résultats changent** quand un document ou la requête contient un nom composé : le signal
  `LEXICAL` d'un document monte, jamais il ne baisse pour une requête sans nom composé. Un client qui filtre par un
  score minimal reçoit plus de résultats ; un seuil choisi sur les anciens scores est à revoir.
- Sur une requête d'un mot, un symbole dont le nom contient ce mot passe devant l'extrait de code qui le contient seul.
  `minos_hybrid_context`, à nombre de documents égal, peut donc rendre plus de symboles et moins d'extraits.
- Aucun champ ni argument ne change, et l'index sémantique n'est pas à reconstruire. Voir
  [Serveur MCP](../mcp.md#recherche-sémantique-et-hybride).

## Contexte hybride : un élément par symbole

- `minos_hybrid_context`, `minos ide hybrid-context` et l'API Java ne rendent plus deux fois le même symbole, une fois par
  ses métadonnées (`SYMBOL`) et une fois par ses lignes de source (`CHUNK`). Les lignes de source sont rendues quand
  elles figurent parmi les résultats lus, sinon les métadonnées ; le budget libéré va aux symboles suivants.
- `limitations` porte `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED` quand un document est écarté pour cette raison.
- `rankingScore` et `signals` sont ceux du mieux classé des deux documents : un élément `CHUNK` peut porter le signal
  `GRAPH`.
- Un extrait long coûte plus de tokens que des métadonnées : le budget de tokens peut être atteint avec moins de symboles.
- `minos_hybrid_search` et la recherche sémantique rendent toujours chaque document classé. Voir
  [Serveur MCP](../mcp.md#recherche-sémantique-et-hybride).

## Recherche dans la documentation et la configuration

- Le tool `minos_search_documents`, la commande `minos ide document-search` et `DocumentSearchApi` cherchent des mots dans les
  fichiers Markdown ou les fichiers de configuration (YAML, JSON, TOML, XML, properties) d'un projet. La portée est
  obligatoire et les deux familles ne se mêlent pas. Aucun index n'est nécessaire.
- **Un agent relié au MCP peut désormais lire le texte de ces fichiers.** Un fichier ignoré par Git ou par `.minosignore`, ou
  dont le nom est celui d'un secret, n'est jamais cherché. Une valeur sensible écrite dans un fichier au nom ordinaire n'est pas
  détectée : écarter ce fichier par `.minosignore` avant de relier un agent.
- Une règle d'exclusion que MINOS ne peut pas lire ou appliquer refuse la recherche. Dans le runtime Docker, le fichier
  d'exclusion Git de votre compte n'est pas lu : reporter ses règles dans le `.minosignore` du projet.
- Les recherches de code ne changent pas, et `minos_source` refuse toujours ces fichiers. Voir
  [Serveur MCP](../mcp.md#recherche-dans-la-documentation-et-la-configuration).

## CLI : chemin refusé par `minos get-source`

Sous Windows, un `file-id` relatif à un lecteur (`C:nom`) est refusé avec `fileId must be a project-relative path` ; il
était lu comme le fichier `nom` de la racine du projet.

## MCP : genre de symbole inconnu

Un genre de symbole inconnu (`kind`) est une erreur d'argument qui nomme l'argument sans recopier la valeur envoyée ; il
était rendu par l'erreur générique d'exécution d'outil.

## API Java : backend PostgreSQL dans une application hôte

- Une application Java qui charge le JAR distribué dans son propre chargeur de classes peut ouvrir le backend `postgresql` :
  MINOS appelle le pilote livré dans le JAR. Il le cherchait par `DriverManager` et pouvait ne pas le trouver ; l'échec
  portait alors le code `POSTGRES_UNREACHABLE`, comme un serveur arrêté.
- Un pilote PostgreSQL apporté par l'application n'est plus utilisé, si le parent du chargeur de MINOS ne le voit pas.
  Lancé par `java -jar`, MINOS ne change pas.
- Ce qui est éprouvé et ce qui ne l'est pas :
  [API Java](../java-api.md#minos-dans-le-chargeur-de-classes-de-votre-application).

## API Java : accesseurs internes de `MinosApplication` retirés

Rupture d'une classe interne, sans changement de `com.minos.api` ni d'aucune sortie de la CLI, du MCP, du plugin IntelliJ
ou de NEXUS : `com.minos.application.MinosApplication` ne rend plus publiquement sa racine de composition
(`compositionRoot()`) ni les quinze accesseurs qui rendaient un port du moteur (`projectRegistry()`, `snapshotStore()`,
`providerRuntimeManager()`…). Un code qui les appelait passe par les services, les cas d'usage de la façade,
`LocalProjectOperations` ou `ProviderPlatformService`, et doit être recompilé. Table de remplacement :
[API Java, « Accesseurs de `MinosApplication` retirés »](../java-api.md#ruptures).

## API Java : fabriques statiques des cas d'usage retirées

Rupture de classes internes, sans changement de `com.minos.api` : les fabriques statiques de `ProjectIndexingUseCase`,
`RemoteIndexingUseCase` et `KnowledgeExportUseCase` sont retirées, et `com.minos.application.MinosApplication` expose les
cas d'usage. La décoration des exécuteurs (`ProjectIndexingUseCase.of(MinosApplication, UnaryOperator<IndexerExecutor>)`)
n'a pas de remplaçant public. Un code qui appelait ces fabriques doit être modifié et recompilé. Table de remplacement :
[API Java, « Cas d'usage obtenus par la façade »](../java-api.md#ruptures).

Le port interne `com.minos.application.MinosApplicationComposer` gagne aussi des méthodes abstraites, pour les
fournisseurs embarqués et pour l'historique d'import, qu'une implémentation tierce du port doit ajouter (rupture de
source) : voir les sections « Fournisseurs embarqués câblés par la racine de composition » et « Port de l'historique
d'import » de [API Java, « Ruptures »](../java-api.md#ruptures).
