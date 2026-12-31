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

## Runtime Docker : base PostgreSQL existante

- L'image du PostgreSQL géré passe de pgvector `0.8.7-pg17` à `1.0.0-pg17`, qui apporte une autre version de la bibliothèque
  C. **Sur une base existante, les index de texte sont à reconstruire** : sans cela, une recherche peut manquer une ligne.
  MINOS ne le fait pas lui-même.
- Après la mise à jour, lancer `prod-mcp-release.ps1 -Action Status`. `Status` et `Start` comparent les versions de la
  collation et de l'extension `vector` à celles de l'image, et un écart affiche un avertissement. L'installateur ne fait pas ce
  contrôle, et un serveur PostgreSQL externe n'est jamais interrogé. Marche à suivre :
  [Image PostgreSQL](../docker-runtime.md#mise-à-jour-dune-installation-existante--image-postgresql).
- Une installation dont les projets sont dans PostgreSQL et qui montait encore une racine unique est toujours refusée. Le refus
  vient désormais avant toute écriture quand le poste peut lire les données Docker ; sinon, le message dit que les fichiers du
  runtime ont déjà été remplacés.

## scip-java : à réinstaller sous Linux et WSL2

- La liste des bibliothèques de scip-java change : Guava passe à `33.7.2-jre`. **Une
  installation faite par la version précédente est refusée à l'indexation** : relancer `minos tools install scip-java` sous
  Linux, ou dans la distribution WSL2 qui indexe pour Windows
  ([mise en place](../production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)).
- Sous Windows natif, `minos tools install scip-java` est refusé avant tout téléchargement, avec le code 1. Le message renvoie à
  `minos index <projet> --via-wsl`, la seule voie pour indexer un projet Java depuis Windows.
- Quand le JDK du projet ne convient pas, le message nomme `JAVA_HOME` sans afficher sa valeur.

## Refus nommés à l'ouverture

- Un pointeur de snapshot actif illisible est refusé par un message qui finit par `(active.pointer)`.
- Une étape de migration PostgreSQL en échec donne `PostgreSQL schema migration to version <n> failed` ; la base reste
  inchangée.
- Un tenant dont la chaîne d'audit est altérée est refusé par `altered hosted audit chain`, au lieu de
  `invalid hosted tenant payload`.

## Bac à sable Linux : le plafond d'échange est exigé

- Sous Linux et WSL2, MINOS écrit `memory.swap.max` à zéro dans le cgroup de chaque provider et le relit. **Un hôte dont le
  noyau ne permet pas ce plafond est désormais refusé** : activer la comptabilité d'échange des cgroups v2. Le journal nomme
  le fichier en cause (`memory.swap.max`).

## Règles d'exclusion : un coût cumulé borné à l'indexation

- L'indexation, l'empreinte et les copies des providers évaluent `.gitignore` et `.minosignore` dans un budget cumulé, très
  au-dessus d'un dépôt ordinaire. Au-delà, l'opération est refusée par `The ignore rules of the project cost too much to
  evaluate; simplify them`.

## Activité Git : dépôt, adresses et refus

- Une entrée `.git` que MINOS ne reconnaît pas est refusée, même sous un dépôt parent : l'activité du parent n'est plus
  rendue à sa place. Corriger ou supprimer cette entrée.
- Le MCP masque aussi les adresses e-mail entourées de ponctuation et celles dont le domaine est littéral ou versionné.
- Le refus d'un dépôt d'un autre propriétaire ne nomme plus aucun compte. Un script qui lisait ces noms dans le message ne
  les y trouve plus.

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

## Explorer l'index sémantique dans un navigateur

- La commande `minos explorer serve` ouvre sur le poste une page web en lecture seule. Elle liste les documents de l'index
  sémantique, montre leur contenu à côté de la source actuelle, lance une recherche et trouve les documents voisins. Voir
  [Explorer l'index sémantique](../semantic-explorer.md).
- Elle n'écoute que sur la machine, à une adresse qui porte un jeton valable pour cette exécution : ne pas la partager. Sans
  cette commande, une installation native n'ouvre aucun port. L'accès depuis une autre machine n'existe pas.
- Elle est refusée en mode équipe, et sur un poste dont le backend est Docker.
- **Ce qui n'est pas qualifié** : le parcours complet dans un navigateur n'a pas encore été validé, ni l'usage avec un
  PostgreSQL externe. Le runtime Docker connecté déclare un service optionnel `minos-explorer`, arrêté par défaut, qui n'est
  qualifié ni avec des données réelles, ni avec le PostgreSQL géré, ni sur un hôte Linux. La qualification de l'image de
  release sait maintenant le démarrer sur un index PostgreSQL et contrôler son exposition ; il reste **non qualifié**.

## Carte 2D de l'index sémantique

- `minos semantic projection prepare <projet>` calcule une carte des documents de l'index et `minos semantic projection status <projet>`
  dit si elle est à jour. La page de `minos explorer serve` l'affiche ; elle ne la calcule jamais. Voir
  [Carte 2D](../semantic-explorer.md#carte-2d).
- Deux points proches sur la carte ne sont pas forcément proches dans l'index : la carte est une projection (PCA), et la
  recherche classe toujours sur les vecteurs d'origine.
- **Qualification partielle** : essayée dans Chrome sous Windows, mesurée sur des index synthétiques. Un index réel, un modèle
  d'embeddings appris, la préparation sur PostgreSQL, Linux et les autres navigateurs ne sont pas qualifiés. La carte n'est pas
  prise en charge dans le runtime Docker.

## API Java : exploration de l'index sémantique

`SemanticExplorationApi` (contrat `1`) lit l'index sémantique sans rien écrire : projets, documents par page, détail d'un
document, recherche et documents voisins. `SemanticCodeIntelligenceApi` ne change pas. Voir
[API Java](../java-api.md#exploration-de-lindex-sémantique).

## Runtime Docker : inspecter PostgreSQL avec pgAdmin

- Les actions `EnablePgAdmin`, `StopPgAdmin` et `RemovePgAdmin` de `prod-mcp-release.ps1` gèrent un pgAdmin optionnel, à côté du
  PostgreSQL géré. Il n'existe pas tant qu'il n'est pas activé, et n'est publié que sur `127.0.0.1`. Voir
  [Inspecter PostgreSQL avec pgAdmin](../inspecter-postgresql-avec-pgadmin.md).
- Il se connecte par le rôle `minos_inspect`, limité à la lecture d'une liste fermée de tables, sans le dossier des projets. Il
  lit le contenu indexé, donc des extraits de code.
- Qualifié sous Windows avec Docker Desktop et pgAdmin 9.19.0 ; l'image livrée, 9.20.0, n'a pas été requalifiée. Un PostgreSQL
  externe et un hôte Linux ne sont pas pris en charge.
- La désinstallation du runtime garde le rôle dans la base : lancer `RemovePgAdmin` avant.

## Runtime Docker : état et retrait d'un projet

- `Status` n'échoue plus quand aucun projet n'est exposé, et liste chaque montage sur sa ligne.
- `RemoveProject` nomme les projets encore inscrits sous le montage retiré. Si leur liste ne peut pas être établie, une ligne le
  dit et le retrait reste acquis.

## Mémoire des index chargés

- Les index chargés par un processus partagent un budget, 50 % de sa mémoire Java par défaut. Un index trop lourd est refusé par
  `insufficient memory to load this snapshot`, avec le code 1 en CLI, au lieu d'épuiser la mémoire du processus. Le réglage est
  `minos.storage.viewHeapPercent` ou `MINOS_VIEW_HEAP_PERCENT`, de 10 à 80. Voir [Mémoire](../configuration.md#mémoire).
- Les autres caches sont aussi limités à une part de cette mémoire. Avec peu de mémoire, les données de recherche hybride d'un
  gros dépôt ne sont plus gardées : elles sont reconstruites à chaque requête, ce qui la ralentit.
- Dans le runtime Docker, le serveur MCP prend 35 % de la limite du conteneur au lieu de 25 % (`MINOS_MCP_HEAP_PERCENT`). Voir
  [Limites de ressources](../docker-runtime.md#limites-de-ressources).
- Avec PostgreSQL dans ce runtime, la zone de travail en mémoire se règle par `MINOS_MCP_SCRATCH_SIZE` (`384m` par défaut). Trop
  petite, elle donne `insufficient scratch space to load this snapshot`. Sa taille est calculée pour deux processus MCP
  simultanés, pas mesurée.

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
  Si un dépôt valide se trouve au-dessus, c'est toujours lui qui est lu, avec la limite `REPOSITORY_ABOVE_PROJECT_ROOT`, sauf
  quand les droits de l'entrée sont refusés : la commande échoue alors.
- Avec l'API Java, ce cas est rendu `IO_FAILURE` au lieu de `EXECUTION_FAILURE`.
- Un dépôt SHA-256 dont la `HEAD` est détachée est refusé par le nom de son format, aussi par `minos_git_activity`. Dans les autres
  cas, la réponse de ce tool ne change pas.
- La recherche dans la documentation refuse les mêmes dépôts qu'avant, avec ce même message.

## Dépôts Git : limites de lecture

- La configuration d'un dépôt analysé est lue dans des limites fixes ; au-delà, le dépôt est refusé. Un fichier inclus doit être
  un fichier local ordinaire.
- Les autres emplacements qu'un dépôt désigne (`gitdir`, `commondir`, `core.worktree`, objets empruntés) doivent être locaux, ou
  sur le même partage que le projet. Les worktrees liés, les sous-modules et `git clone --shared` local ne changent pas.
- Les fichiers internes d'un dépôt doivent être des fichiers ordinaires, dans des limites de nombre et de taille. Un très
  grand dépôt demande un tas Java à sa mesure. Un fichier
  dédupliqué par Windows Server ne se distingue pas d'un fichier spécial : dans le répertoire Git, le dépôt est refusé ; dans le
  dossier de travail, l'état peut être déclaré non établi.
- Un dépôt au format de références `reftable` est refusé par un message qui le nomme : MINOS ne lit pas ce format.
- `clean` vaut `false` avec la nouvelle limite `WORK_TREE_STATUS_NOT_ESTABLISHED` quand l'état du dossier de travail ne peut pas
  être établi, par exemple si la configuration du dépôt place ses règles d'exclusion hors de ce dossier. Un dépôt distant dans ce
  cas est refusé.
- Le coût de la recherche des renommages est fixé par MINOS : `diff.renameLimit` n'est plus lu. Un commit
  au-delà est signalé par `DIFF_SCAN_TRUNCATED`.
- Un dépôt qui déclare des sous-modules (`.gitmodules`) porte la nouvelle limite `SUBMODULES_NOT_ANALYSED` : `clean` ne dit rien
  du contenu des sous-modules. Pour connaître l'état de l'un d'eux, lancer `git status` dans son dossier.
- `minos remote materialize` garde le contenu enregistré dans le dépôt distant, sans appliquer de filtre Git, même
  configuré sur le poste. Un fichier suivi par Git LFS y est donc un fichier pointeur, pas son contenu.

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

## CLI : indexations à reprendre dans `minos doctor`

- `minos doctor` liste les indexations interrompues que `minos index` peut reprendre, pour tous les projets : section
  `resumableRuns` en JSON, une ligne `resumableRun[<run>]` par projet en texte. Voir [Référence CLI](../cli.md).
- La section est absente quand il n'y a rien à reprendre. Le verdict et le code de sortie ne changent pas.

## CLI : valeurs d'un dépôt dans les sorties texte

- Dans un nom de projet, un chemin, une branche ou un symbole, un caractère de contrôle, de formatage ou de séparation de ligne
  s'affiche `_`, ou sous sa forme échappée (`\uXXXX`) entre guillemets.
- Une valeur ordinaire, accents et chemins Windows compris, s'affiche comme avant. Le JSON, l'API Java et le MCP ne changent pas.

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
- La comparaison est éprouvée sur des index TypeScript et Java. Python, C#, Go, Rust, C et C++ ne sont pas qualifiés : de
  fausses différences y sont possibles.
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
- Une règle comme `a**/x.md` écarte les `x.md` à toute profondeur sous les dossiers qui commencent par `a`. Git 2.56 garde les
  fichiers des sous-dossiers : la recherche en lit alors moins que ce que Git suit.
- Les recherches de code ne changent pas, et `minos_source` refuse toujours ces fichiers. Voir
  [Serveur MCP](../mcp.md#recherche-dans-la-documentation-et-la-configuration).

## CLI : chemin refusé par `minos get-source`

Sous Windows, un `file-id` relatif à un lecteur (`C:nom`) est refusé avec `fileId must be a project-relative path` ; il
était lu comme le fichier `nom` de la racine du projet.

## MCP : genre de symbole inconnu

Un genre de symbole inconnu (`kind`) est une erreur d'argument qui nomme l'argument sans recopier la valeur envoyée ; il
était rendu par l'erreur générique d'exécution d'outil.

## Installateur Windows

- La page des clients IA ne bloque plus quand Codex CLI ou Codex Desktop est déjà configuré : l'autre case est décochée
  et désactivée, avec sa raison. Ce correctif n'a pas encore été essayé dans un installateur lancé.
- Un setup lancé depuis PowerShell 7 extrait correctement son paquet lors d'une mise à jour.
- L'échec d'une mise à jour écrit sa cause dans le journal de l'installateur.

## PostgreSQL : droits du compte

- Un compte qui a les droits `USAGE` et `CREATE` sur un schéma déjà créé n'a plus besoin du droit `CREATE` sur la base, si
  l'extension `vector` est déjà installée.
- MINOS refuse d'ouvrir une base dont le compte ne peut pas utiliser le schéma configuré (`POSTGRES_PRIVILEGE_REFUSED`) : lui
  donner les droits `USAGE` et `CREATE` sur ce schéma. Voir [Configurer MINOS](../configuration.md#postgresql).

## MCP : environnement du client Docker

- `minos mcp` avec Docker lance le client `docker` avec un environnement choisi : `DOCKER_HOST`, `DOCKER_CONTEXT`,
  `DOCKER_CONFIG`, TLS, version d'API, agent SSH et proxy. Si votre installation dépend d'une autre variable, faire ce réglage
  dans la configuration de Docker. Voir [Utiliser MINOS via MCP](../mcp.md).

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

## Runtime Docker : stockage local et dossier de données neuf

- `minos-mcp` et `minos-explorer` de `compose-mcp.connected.yaml` ne démarraient pas avec le stockage local et un dossier de
  données neuf (`read-only file system` sur `postgresql-snapshot-scratch`). `minos-data-bootstrap` crée maintenant ce point
  de montage. Relancer l'installateur, ou `prod-mcp-release.ps1 -Action Validate`, sur une installation concernée.

## Windows : la mise à jour conserve les réglages ajoutés à la main

- L'installateur ne remplace plus tout `config\minos.properties` : il réécrit ses clés de stockage et de recherche
  sémantique et garde les autres lignes. `minos.postgres.password` est retiré quand le stockage est réécrit.
- Pendant la configuration Docker, une copie `minos.properties.before-update` est gardée à côté du fichier ; un passage
  interrompu est réparé par le suivant.
- Le stockage ne change que sur un choix à la page « Stockage » de l'installation avancée. En mode Standard ou silencieux,
  un PostgreSQL déjà choisi reste en place.
- Les scripts `configure-runtime-settings.ps1`, `switch-mcp-backend.ps1` et `configure-docker-mcp.ps1` sans
  `-StorageBackend` gardent le stockage enregistré au lieu d'écrire `local`. `configure-docker-mcp.ps1` refuse alors un
  dossier Docker sur une base PostgreSQL que MINOS ne gère pas.
