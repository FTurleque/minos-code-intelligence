# analyse-git Specification

## Purpose
Définit les conditions dans lesquelles MINOS lit un dépôt Git qu'il n'a pas créé : le dépôt analysé n'est pas de confiance. Son propriétaire est contrôlé avant toute lecture, aucun filtre qu'il déclare n'est exécuté, les filtres de l'utilisateur sont laissés en place, un dépôt trouvé au-dessus de la racine du projet reste accepté mais signalé, et l'écart de fidélité qui en résulte est déclaré dans la sortie.

## Requirements

### Requirement: Aucun filtre déclaré par le dépôt analysé ne s'exécute
L'analyse Git (`inspect`, `analyze`, `git-activity`) SHALL NOT exécuter de commande déclarée par la configuration du dépôt qu'elle ouvre, qu'elle provienne de `.git/config`, d'un fichier inclus, de `.gitattributes` ou de `info/attributes`. Le champ `clean` SHALL rester calculé ; il vaut `false`, avec `WORK_TREE_STATUS_NOT_ESTABLISHED`, quand l'état n'est pas établi.

#### Scenario: Filtre clean déclaré par un dépôt parent piégé
- **GIVEN** un dossier parent contenant un `.git` dont la configuration déclare `filter.piege.clean` sur une commande qui crée un fichier témoin, un `.gitattributes` `* filter=piege` et une entrée d'index dont la date force la vérification de contenu
- **WHEN** `GitIntelligenceService.inspect` est appelé sur un sous-dossier de ce dépôt
- **THEN** le fichier témoin n'existe pas après l'appel et la vue du dépôt est renvoyée avec un champ `clean` défini

#### Scenario: Filtre déclaré par un fichier inclus
- **GIVEN** un `.git/config` contenant `include.path` vers un fichier qui déclare le filtre piégé
- **WHEN** `inspect` est appelé
- **THEN** le fichier témoin n'est pas créé

#### Scenario: Dépôt livré avec son propre .git
- **GIVEN** un projet dont la racine contient un `.git` extrait d'une archive et appartenant à l'utilisateur, avec le filtre piégé
- **WHEN** `analyze` est appelé sur la racine du projet
- **THEN** le fichier témoin n'est pas créé

#### Scenario: Filtre du dépôt principal atteint depuis un worktree lié
- **GIVEN** un dépôt principal dont `.git/config` déclare le filtre piégé, et un worktree lié dont le fichier suivi porte `* filter=piege` et une date qui force la vérification de contenu
- **WHEN** `inspect` est appelé sur le worktree lié
- **THEN** le fichier témoin n'est pas créé
- **AND** la vue rendue déclare la limitation `REPOSITORY_FILTERS_NOT_APPLIED`

### Requirement: Les filtres de l'utilisateur ne sont pas retirés
Seuls les filtres de la configuration du dépôt SHALL être écartés ; les filtres de la configuration de l'utilisateur et du système SHALL rester appliqués par JGit comme avant.

#### Scenario: Filtre de la configuration de l'utilisateur
- **GIVEN** un filtre `clean` déclaré uniquement dans la configuration de l'utilisateur et un dépôt qui l'utilise par `.gitattributes`
- **WHEN** `inspect` est appelé
- **THEN** le comportement est celui d'avant le changement : la configuration de l'utilisateur n'est ni lue autrement ni modifiée

### Requirement: Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu
Le dépôt trouvé SHALL être analysé seulement si le propriétaire de son répertoire Git est celui des fichiers que crée le processus. Sinon l'appel SHALL échouer par une erreur qui dit quoi faire et SHALL NOT nommer aucun compte, sans lire index ni objet, ni lancer de statut ; la configuration MAY être chargée avant. Un propriétaire illisible SHALL échouer avec un message distinct.

#### Scenario: Dépôt parent d'un autre propriétaire
- **GIVEN** un dépôt parent dont le propriétaire diffère du propriétaire attendu (propriétaire injecté par le seam de test)
- **WHEN** `inspect` est appelé sur un sous-dossier
- **THEN** l'appel échoue par un message qui demande de changer le propriétaire, sans aucun nom de compte, et aucun statut n'est calculé

#### Scenario: Propriétaire illisible
- **GIVEN** un système de fichiers dont la lecture du propriétaire lève une `IOException`
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue avec un message distinct de celui du propriétaire différent

#### Scenario: Dépôt appartenant à l'utilisateur
- **GIVEN** un dépôt créé par le processus de test à la racine du projet
- **WHEN** `inspect` est appelé
- **THEN** la vue du dépôt est renvoyée comme avant le changement

### Requirement: La remontée vers un dépôt parent légitime reste possible et visible
Un projet situé dans un sous-dossier d'un dépôt appartenant au bon propriétaire SHALL continuer d'être analysé. Quand la racine du dépôt n'est pas la racine du projet, le résultat SHALL porter la limitation `REPOSITORY_ABOVE_PROJECT_ROOT`.

#### Scenario: Projet dans un sous-dossier d'un monorepo
- **GIVEN** un dépôt à `racine/` et un projet enregistré à `racine/service-a`
- **WHEN** `inspect` est appelé sur `racine/service-a`
- **THEN** la vue renvoie le dépôt `racine/` et la liste des limitations contient `REPOSITORY_ABOVE_PROJECT_ROOT`

#### Scenario: Projet à la racine du dépôt
- **WHEN** `inspect` est appelé sur la racine du dépôt
- **THEN** la liste des limitations ne contient pas `REPOSITORY_ABOVE_PROJECT_ROOT`

### Requirement: L'écart de fidélité dû au retrait des filtres est déclaré
Quand au moins un filtre déclaré par la configuration du dépôt a été écarté, le résultat SHALL porter la limitation `REPOSITORY_FILTERS_NOT_APPLIED`. Sans filtre écarté, elle SHALL être absente.

#### Scenario: Dépôt déclarant un filtre
- **GIVEN** un dépôt dont `.git/config` déclare un filtre `clean`
- **WHEN** `inspect` est appelé
- **THEN** la liste des limitations contient `REPOSITORY_FILTERS_NOT_APPLIED`

#### Scenario: Dépôt sans filtre
- **GIVEN** un dépôt dont la configuration ne contient aucune section `filter`
- **WHEN** `inspect` est appelé
- **THEN** la liste des limitations ne contient pas `REPOSITORY_FILTERS_NOT_APPLIED`

### Requirement: L'environnement Git du processus ne redirige toujours pas l'analyse
`GIT_DIR`, `GIT_WORK_TREE` et `GIT_CEILING_DIRECTORIES` SHALL rester ignorés : le dépôt analysé est celui trouvé depuis la racine demandée.

#### Scenario: GIT_DIR pointant vers un autre dépôt
- **WHEN** le test `theGitEnvironmentCannotRedirectTheAnalysedRepository` est exécuté après le changement
- **THEN** il réussit sans modification

### Requirement: L'e-mail d'un auteur n'est rendu que sur demande explicite
Par défaut, l'activité Git rendue par la CLI et par l'API Java SHALL NOT contenir l'adresse e-mail d'un auteur : le champ `authorEmail` SHALL rester présent avec un masque fixe. L'adresse SHALL n'être rendue que sur demande explicite de l'appelant. Le masquage SHALL NOT modifier le décompte des auteurs distincts. Aucun outil MCP SHALL rendre cette adresse.

#### Scenario: Sortie par défaut de la CLI
- **GIVEN** un dépôt dont un commit a pour auteur `a2@example.invalid`
- **WHEN** `minos git-activity` est exécuté au format JSON sans option
- **THEN** chaque commit porte la clé `authorEmail` et la sortie ne contient pas `a2@example.invalid`

#### Scenario: Demande explicite par la CLI
- **GIVEN** le même dépôt
- **WHEN** la commande est exécutée avec l'option d'affichage des e-mails
- **THEN** `authorEmail` vaut `a2@example.invalid`

#### Scenario: Valeur par défaut de l'API Java
- **GIVEN** le même dépôt
- **WHEN** l'activité Git est demandée par l'API Java sans paramètre d'affichage
- **THEN** `GitCommitDto.authorEmail()` rend le masque et non l'adresse

#### Scenario: Décompte des auteurs inchangé
- **GIVEN** un fichier modifié par deux auteurs de même nom et d'adresses différentes
- **WHEN** l'activité Git est demandée sans affichage des e-mails
- **THEN** le nombre d'auteurs distincts du fichier vaut 2

#### Scenario: Catalogue MCP
- **GIVEN** le même dépôt indexé
- **WHEN** chaque outil MCP du catalogue est appelé
- **THEN** aucune réponse ne contient `a2@example.invalid`

### Requirement: Le remote rendu ne contient ni identifiant ni chemin local
L'activité Git rendue par la CLI, l'API Java et le MCP SHALL rendre `originRemote` seulement pour une URL `https`, `http`, `ssh` ou `git` à hôte et chemin, ou une forme SCP, sans identifiants, requête ni fragment. SHALL donner `null` et `ORIGIN_REMOTE_NOT_DISCLOSED` : un caractère non admis, un hôte SCP d'une liste fermée de noms, plus de 2 048 caractères, ou un hôte de boucle locale hors `http(s)`. L'identité du dépôt SHALL NOT dépendre de cette règle.

#### Scenario: URL réseau à identifiants
- **GIVEN** un dépôt dont `remote.origin.url` vaut `https://user:secret@example.com/org/repo.git?token=x`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` vaut `https://example.com/org/repo`

#### Scenario: URL non analysable à identifiants
- **GIVEN** un remote `https://user:p ss@example.com/org/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` est `null`, la limitation `ORIGIN_REMOTE_NOT_DISCLOSED` est présente et la sortie ne contient pas `p ss`

#### Scenario: Remote local
- **GIVEN** un remote `/srv/depots/repo.git`, `C:\depots\repo` ou `file:///srv/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` est `null` et la limitation `ORIGIN_REMOTE_NOT_DISCLOSED` est présente

#### Scenario: Forme SCP
- **GIVEN** un remote `git@github.com:org/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` vaut `github.com:org/repo`

#### Scenario: Identité inchangée
- **GIVEN** un dépôt à remote local connu avant ce changement
- **WHEN** son identité est recalculée
- **THEN** `repositoryId` est identique

#### Scenario: Valeur hors grammaire
- **GIVEN** des remotes hors grammaire, un par famille : schéma sans `//`, requête ou fragment sur une forme SCP, assistant de transport, séparateur d'identifiants dans un chemin, caractère de contrôle, valeur de plus de 2 048 caractères
- **WHEN** l'activité Git de chacun est demandée par la CLI, l'API Java et le MCP
- **THEN** `originRemote` est `null`, la limitation est présente et la sortie ne contient aucun fragment de l'adresse

#### Scenario: Boucle locale
- **GIVEN** les remotes `ssh://git@localhost/srv/repo.git`, `127.0.0.1:/srv/repo.git` et `http://localhost:3000/org/repo.git`
- **WHEN** l'activité Git de chacun est demandée par la CLI, l'API Java et le MCP
- **THEN** les deux premiers donnent `null` et la limitation, et le troisième `http://localhost:3000/org/repo`

#### Scenario: Formes courantes conservées
- **GIVEN** des remotes `ssh://git@example.com:2222/org/repo.git`, `https://example.com/groupe/sous-groupe/mon.projet_x.git` et `example.com:~equipe/repo.git`
- **WHEN** l'activité Git de chacun est demandée
- **THEN** chacun est rendu sans identifiant ni suffixe `.git`

### Requirement: La matérialisation d'un dépôt distant n'exécute aucun pilote de filtre
Le clone d'un dépôt distant et l'extraction de son arbre de travail SHALL NOT exécuter de commande `filter.*` (`clean`, `smudge`), ni de filtre intégré choisi par `useJGitBuiltin`, que le pilote soit déclaré par la configuration du dépôt, de l'utilisateur ou du système. Le contenu extrait SHALL être le contenu brut des objets Git. L'analyse d'un dépôt local n'est pas concernée.

#### Scenario: Pilote de la configuration de l'utilisateur choisi par le dépôt distant
- **GIVEN** un dépôt de fixture dont `.gitattributes` contient `* filter=x`, et une configuration d'utilisateur de test qui déclare `filter.x.smudge` et `filter.x.clean` sur une commande créant un fichier témoin
- **WHEN** `./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=RemoteMaterializationFilterTest" "-Dsurefire.failIfNoSpecifiedTests=false"` matérialise ce dépôt dans une JVM fille dont le répertoire personnel est celui de test
- **THEN** le fichier témoin n'existe pas
- **AND** le fichier extrait a le contenu brut de l'objet Git

#### Scenario: Pilote déclaré avec un filtre intégré
- **GIVEN** la même fixture, et une configuration d'utilisateur de test qui déclare `filter.x.useJGitBuiltin = true`
- **WHEN** le dépôt est matérialisé par le même test
- **THEN** le fichier extrait a le contenu brut de l'objet Git
- **AND** le pilote redirigé porte `useJGitBuiltin = false` dans la configuration en mémoire

#### Scenario: Dépôt distant sans filtre
- **GIVEN** un dépôt de fixture sans attribut `filter`
- **WHEN** il est matérialisé
- **THEN** l'extraction est identique à celle d'avant le changement et la revalidation la déclare propre

### Requirement: La revalidation d'une extraction distante passe par l'ouverture de confiance
La revalidation d'un dépôt matérialisé, après le clone et à chaque réutilisation d'une entrée du cache, SHALL ouvrir le dépôt par l'ouverture de confiance du module : propriétaire du répertoire Git contrôlé avant toute lecture, aucun pilote de filtre exécuté pendant le calcul de l'état. Un contrôle impossible SHALL rendre l'entrée inutilisable, jamais valide.

#### Scenario: Revalidation d'une entrée du cache à filtre piégé
- **GIVEN** une entrée du cache dont un fichier suivi porte un attribut `filter=x`, une date qui force la vérification de contenu, et une configuration d'utilisateur de test dont `filter.x.clean` crée un fichier témoin
- **WHEN** la même requête distante est rejouée et réutilise le cache
- **THEN** le fichier témoin n'existe pas

#### Scenario: Entrée du cache appartenant à un autre compte
- **GIVEN** un matérialiseur construit avec un fournisseur de propriétaire attendu de test, et une entrée du cache dont le répertoire Git appartient à un autre propriétaire
- **WHEN** la requête distante est rejouée
- **THEN** l'entrée n'est pas réutilisée et son contenu n'est pas lu
- **AND** aucun message public ne contient de chemin absolu

#### Scenario: Extraction dont le HEAD ne correspond pas
- **GIVEN** une extraction dont le HEAD diffère du commit attendu
- **WHEN** elle est revalidée
- **THEN** la matérialisation échoue comme avant le changement

### Requirement: Aucun dépôt analysé n'est ouvert hors de l'ouverture de confiance
Le code principal de `minos-integration-git` SHALL NOT ouvrir un dépôt existant par `Git.open` ni construire un `FileRepositoryBuilder` ailleurs que dans le type qui porte l'ouverture de confiance. Un gate statique SHALL parcourir tous les fichiers de `minos-integration-git/src/main` et échouer sur une ouverture directe ; son auto-test SHALL couvrir ce refus.

#### Scenario: Ouverture directe réintroduite
- **GIVEN** un arbre temporaire où un fichier quelconque de `minos-integration-git/src/main`, autre que le type d'ouverture, contient `Git.open(` ou `new FileRepositoryBuilder`
- **WHEN** `python scripts/quality/check-remote-distributed-consistency.py --self-test` rejoue le gate sur cet arbre
- **THEN** le gate se termine avec un code non nul en nommant le fichier

#### Scenario: Type d'ouverture exempté
- **GIVEN** un arbre temporaire où seul le type d'ouverture construit un `FileRepositoryBuilder`
- **WHEN** le même auto-test exécute le gate
- **THEN** le gate ne signale rien

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après le changement
- **WHEN** `python scripts/quality/check-remote-distributed-consistency.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: La mesure du budget d'un clone distant échoue quand sa racine disparaît
La mesure du budget d'un clone distant SHALL échouer quand sa racine disparaît pendant le parcours, même si le système termine le listage sans erreur, ou quand l'existence de la racine ne peut pas être établie. Seule l'absence constatée avant le parcours SHALL donner une mesure nulle. Une entrée sous la racine qui disparaît SHALL être ignorée, après avoir été comptée. Toute autre erreur d'accès SHALL faire échouer la mesure. Le message d'échec SHALL NOT contenir de chemin absolu.

#### Scenario: Racine absente au moment du parcours
- **GIVEN** un budget de clone dont la racine mesurée n'existe pas
- **WHEN** `./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=RemoteCloneBudgetTest" "-Dsurefire.failIfNoSpecifiedTests=false"` parcourt cette racine avec le compteur du budget
- **THEN** le parcours échoue par une `IOException`
- **AND** le message de l'exception ne contient pas le chemin absolu de la racine

#### Scenario: Racine qui disparaît à la fin de son listage
- **GIVEN** le compteur d'un budget de clone
- **WHEN** le même test lui signale la fin du listage de la racine mesurée avec une `NoSuchFileException`
- **THEN** le compteur échoue par une `IOException` dont le message ne contient pas de chemin absolu

#### Scenario: Répertoire sous la racine qui disparaît pendant un parcours réel
- **GIVEN** une racine qui contient deux répertoires, et un parcours réel qui supprime le second pendant la visite du premier
- **WHEN** le même test parcourt la racine avec le compteur du budget, sur Windows et sur Linux
- **THEN** le parcours se termine sans exception
- **AND** le répertoire supprimé compte parmi les entrées parcourues, pas parmi les répertoires

#### Scenario: Autre erreur d'accès à une entrée
- **GIVEN** le compteur d'un budget de clone
- **WHEN** le même test lui signale une `AccessDeniedException` sur une entrée sous la racine
- **THEN** le compteur relance cette exception et la mesure échoue

#### Scenario: Arbre stable
- **GIVEN** un arbre de clone qui ne change pas pendant la mesure
- **WHEN** le même test mesure cet arbre
- **THEN** les octets, fichiers et répertoires rendus sont ceux d'avant le changement

#### Scenario: Racine supprimée pendant un parcours réel
- **GIVEN** une racine qui contient un répertoire, et un parcours réel qui supprime ce répertoire puis la racine dès que le répertoire est listé
- **WHEN** le même test parcourt la racine avec le compteur du budget, sur Windows et sur Linux
- **THEN** la mesure échoue par une `IOException` dont le message ne contient pas de chemin absolu, même si le système ne signale aucune erreur de listage

#### Scenario: Racine dont l'existence ne peut pas être établie
- **GIVEN** une racine dont le système refuse la lecture des attributs par une erreur autre que l'absence du fichier
- **WHEN** le même test demande la mesure de cette racine, sur Windows et sur Linux
- **THEN** la mesure échoue par une `IOException` dont le message ne contient pas de chemin absolu

#### Scenario: Racine qui n'existe pas encore
- **GIVEN** un budget dont la racine n'a pas encore été créée
- **WHEN** le même test demande la mesure de cette racine
- **THEN** la mesure rendue est nulle : aucun octet, fichier, répertoire ni entrée parcourue

### Requirement: Le MCP rend l'activité Git sans identité d'auteur
L'outil `minos_git_activity` SHALL rendre, pour un projet, le dépôt (`repositoryId`, `originRemote`, `branch`, `headCommit`, `detachedHead`, `shallow`, `clean`), les commits récents (`commitId`, `committedAt`, `message`, `changedPaths`), les fichiers, les zones et les limitations. La réponse SHALL NOT contenir de clé `authorName`, `authorEmail` ni `workTree`, ni recopier la valeur du champ auteur d'un commit.

#### Scenario: Commit d'un auteur connu
- **GIVEN** un dépôt de test dont l'unique commit a pour auteur « Ada Test » et l'e-mail `ada@example.invalid`
- **WHEN** `minos_git_activity` est appelé avec le projet seul
- **THEN** la réponse contient l'identifiant du commit, son message et le fichier modifié
- **AND** elle ne contient ni « Ada Test », ni `example.invalid`, ni les clés `authorName`, `authorEmail` et `workTree`

#### Scenario: Nombre d'auteurs conservé
- **GIVEN** un fichier modifié par deux auteurs distincts
- **WHEN** `minos_git_activity` est appelé
- **THEN** l'entrée de ce fichier porte `uniqueAuthorCount` à 2

#### Scenario: Aucun chemin absolu
- **GIVEN** un projet dont la racine est un répertoire temporaire connu du test
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse ne contient pas le chemin de ce répertoire

#### Scenario: Remote local non divulgué
- **GIVEN** un dépôt dont le remote `origin` est un chemin local
- **WHEN** `minos_git_activity` est appelé
- **THEN** `originRemote` vaut `null` et `limitations` contient `ORIGIN_REMOTE_NOT_DISCLOSED`, comme pour la CLI

#### Scenario: Garde des e-mails toujours tenu
- **GIVEN** le catalogue complet, nouvel outil compris
- **WHEN** `McpAuthorEmailGuardTest` appelle chaque outil sur son dépôt d'épreuve
- **THEN** aucune réponse ne contient l'adresse de l'auteur, et le nombre d'outils appelés vaut `MinosMcpTools.TOOL_COUNT`

### Requirement: Le MCP retire du sujet d'un commit les adresses et les lignes d'identité
`minos_git_activity` SHALL rendre dans `message` le seul sujet du commit. Il SHALL couper ce sujet à sa première ligne d'identité (étiquette finissant par `-by`, ou `By`, `Cc`, `From`, `Author`, `Co-author`, `Committer`) et remplacer par `[masked]` chaque mot du sujet, de la branche et du remote qui contient une adresse e-mail. Un nom écrit sans l'une de ces formes et les chemins de fichiers restent rendus ; la documentation SHALL le dire.

#### Scenario: Ligne d'identité dans le corps du message
- **GIVEN** un commit dont le message finit, après une ligne vide, par `Co-authored-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` est le sujet seul, et la réponse ne contient ni « Grace Test » ni `example.invalid`

#### Scenario: Ligne d'identité repliée dans le sujet
- **GIVEN** un commit dont le message est `fix the lexer`, suivi sans ligne vide de `Signed-off-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` vaut `fix the lexer [masked]`

#### Scenario: Adresse dans le sujet ou dans la branche
- **GIVEN** un sujet qui contient `ada@example.invalid` et une branche nommée `ada@example.invalid/fix`
- **WHEN** `minos_git_activity` est appelé
- **THEN** l'adresse est remplacée par `[masked]` dans le sujet, et `branch` vaut `[masked]`

#### Scenario: Identifiants dans l'adresse du remote
- **GIVEN** un remote `origin` dont l'URL porte un utilisateur, un mot de passe et un jeton
- **WHEN** `minos_git_activity` est appelé
- **THEN** `originRemote` est rendu sans aucune de ces valeurs

#### Scenario: Référence de version conservée
- **GIVEN** le sujet `bump lodash@4.17.21`
- **WHEN** le sujet est rendu pour le MCP
- **THEN** il est inchangé

#### Scenario: Chaque étiquette d'identité, sans adresse
- **GIVEN** les sujets `fix By: Ada Test`, `fix Cc: Ada Test`, `fix From: Ada Test`, `fix Author: Ada Test`, `fix Co-author: Ada Test` et `fix Committer: Ada Test`
- **WHEN** chaque sujet est rendu pour le MCP
- **THEN** chacun vaut `fix [masked]`

#### Scenario: Mot d'étiquette sans deux-points
- **GIVEN** le sujet `restore the author from the backup`
- **WHEN** le sujet est rendu pour le MCP
- **THEN** il est inchangé

### Requirement: Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause
Quand la racine est absente, qu'aucun dépôt ne la contient ou que le propriétaire du dépôt n'est pas confirmé, `minos_git_activity` SHALL rendre une erreur d'outil au texte fixe, la même pour toutes ces causes, suivie de la référence de trace. Un format d'objets non pris en charge SHALL recevoir un second texte fixe, qui le dit. Ces textes SHALL NOT contenir de chemin ni de nom de compte. Un échec imprévu SHALL rester l'erreur générique.

#### Scenario: Projet hors de tout dépôt Git
- **GIVEN** un projet enregistré dont la racine n'est dans aucun dépôt Git
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui commence par `error: the Git activity of this project cannot be read`, sans le nom du répertoire

#### Scenario: Dépôt d'un autre compte
- **GIVEN** une ouverture refusée parce que le dépôt appartient à un autre compte
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est la même erreur, sans nom de compte, et le journal de l'opérateur porte la même référence sans ce message

#### Scenario: Échec imprévu
- **GIVEN** une analyse qui échoue par une exception imprévue
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est l'erreur générique d'exécution d'outil

#### Scenario: Format d'objets non pris en charge
- **GIVEN** un projet dont le dépôt est au format SHA-256
- **WHEN** `minos_git_activity` est appelé
- **THEN** la réponse est une erreur qui dit que le format d'objets du dépôt n'est pas pris en charge et que seuls les dépôts SHA-1 sont lus, sans chemin ni identifiant d'objet

### Requirement: Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible
Quand MINOS ne peut pas créer son fichier témoin, le propriétaire attendu d'un dépôt SHALL être le compte du processus, demandé au système sans rien écrire ni lancer : propriétaire de `/proc/self` sous Linux, utilisateur du jeton sous Windows. Il SHALL NOT venir de `user.name` ni remplacer le témoin dès qu'il redevient possible. Un compte indéterminable, dont celui d'un processus Windows élevé, SHALL faire refuser l'analyse.

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un répertoire de données protégé en écriture et un projet dans un dépôt Git du compte qui exécute MINOS, non élevé
- **WHEN** `minos_git_activity` est appelé (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpWriteProtectedHomeTest"`)
- **THEN** la réponse contient le commit du dépôt et n'est pas une erreur
- **AND** l'état du répertoire de données est identique avant et après l'appel

#### Scenario: Dépôt d'un autre compte sans fichier témoin
- **GIVEN** un fichier témoin impossible à créer et un dépôt dont le propriétaire n'est pas le compte du processus
- **WHEN** le dépôt est analysé
- **THEN** l'analyse est refusée par le message du propriétaire différent, qui ne nomme aucun compte

#### Scenario: Compte indéterminable
- **GIVEN** un fichier témoin impossible à créer et un jeton Windows élevé, sans nom de compte ou au niveau d'intégrité illisible
- **WHEN** un dépôt est analysé
- **THEN** l'analyse est refusée par le message du propriétaire illisible, et l'échec n'est pas gardé pour l'appel suivant

#### Scenario: Fichier témoin possible
- **GIVEN** un répertoire de données inscriptible
- **WHEN** un dépôt est analysé
- **THEN** le propriétaire du fichier témoin décide, comme avant, et le compte du processus n'est pas demandé

#### Scenario: Processus Windows élevé
- **GIVEN** un processus Windows élevé, dont les fichiers neufs appartiennent à un groupe
- **WHEN** le compte du processus est demandé au système
- **THEN** la lecture échoue par l'erreur interne qui dit inconnu le propriétaire par défaut d'un jeton élevé, et non par une autre
- **AND** la réponse de `minos_git_activity` reste le texte fixe, sans cette cause

#### Scenario: Jeton lu sous Windows
- **GIVEN** un processus Windows, élevé ou non
- **WHEN** MINOS lit le jeton du processus
- **THEN** le domaine et le nom lus sont ceux que le système donne pour ce processus, chacun à sa place
- **AND** ils ne changent pas quand `user.name` désigne un autre compte

#### Scenario: Cas que le système courant ne peut pas jouer
- **GIVEN** un système dont le processus de test est élevé
- **WHEN** les tests du compte s'exécutent
- **THEN** le cas du compte non élevé est compté comme sauté avec sa raison, et le cas du refus est joué

### Requirement: L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail
`minos_git_activity` SHALL accepter `days` (1 à 3650, défaut 30), `maxCommits` et `maxFiles` (1 à 10000, défaut 500) et `zoneDepth` (1 à 8, défaut 2), comme `minos git-activity`. Il SHALL NOT accepter d'argument qui rende une identité d'auteur.

#### Scenario: Bornes de la fenêtre
- **WHEN** `minos_git_activity` est appelé avec `days` à 0, à 1, à 3650 puis à 3651
- **THEN** les appels à 0 et à 3651 rendent une erreur d'argument, et ceux à 1 et à 3650 sont exécutés

#### Scenario: Option d'e-mail refusée
- **WHEN** `minos_git_activity` est appelé avec l'argument `includeAuthorEmails`
- **THEN** la réponse est `error: unknown MCP argument: includeAuthorEmails` et aucune activité n'est rendue

#### Scenario: Défauts de la commande
- **GIVEN** un dépôt de test
- **WHEN** `minos_git_activity` est appelé avec le projet seul
- **THEN** l'objet `query` de la réponse porte `maxCommits` à 500, `maxFiles` à 500 et `zoneDepth` à 2

### Requirement: Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée
Après le déplacement du rendu JSON vers `minos-application`, `minos git-activity` SHALL rendre, en texte et en JSON, exactement la sortie d'avant ce changement, avec et sans `--include-author-emails`.

#### Scenario: Sortie JSON caractérisée
- **GIVEN** le dépôt de caractérisation de la CLI
- **WHEN** `minos git-activity <projet> --format json` est exécuté, puis avec `--include-author-emails`
- **THEN** chaque sortie est identique, octet pour octet, à celle relevée avant le déplacement

#### Scenario: E-mail masqué par défaut en CLI
- **GIVEN** le même dépôt
- **WHEN** `minos git-activity <projet> --format json` est exécuté sans option
- **THEN** `authorEmail` vaut `[masked]` et `authorName` est rendu, comme avant

### Requirement: L'activité Git est rendue par module d'architecture
`minos hotspots <projet>` SHALL rendre, pour chaque module du snapshot actif, son activité Git sur la fenêtre (`commitTouches`, `changedFileCount`, `lastChangedAt`) et sa centralité (`incomingModuleCount`, `outgoingModuleCount`, `incomingDependencyCount`). Un fichier SHALL être rattaché au module dont le chemin relatif est son plus long préfixe de répertoires. Les lignes SHALL être triées par `commitTouches` décroissant, puis par chemin de module.

#### Scenario: Deux modules, un seul actif
- **GIVEN** un projet de modules `packages/api` et `packages/db`, dont trois commits de la fenêtre modifient chacun un fichier de `packages/api`
- **WHEN** `minos hotspots <projet> --format json` est exécuté
- **THEN** la première ligne est `packages/api` avec `commitTouches` à 3, la seconde `packages/db` avec `commitTouches` à 0
- **AND** les compteurs de centralité de chaque ligne s'accordent avec les arêtes `moduleDependencies` que rend `minos architecture --format json`

#### Scenario: Modules imbriqués
- **GIVEN** des modules `app` et `app/plugins/x`, et un commit qui modifie `app/plugins/x/src/a.ts`
- **WHEN** la commande est exécutée
- **THEN** le fichier est compté dans `app/plugins/x` et pas dans `app`

#### Scenario: Préfixe de nom, pas de répertoire
- **GIVEN** des modules `core` et `core-utils`, et un commit qui modifie `core-utils/a.ts`
- **WHEN** la commande est exécutée
- **THEN** le fichier est compté dans `core-utils` et pas dans `core`

#### Scenario: Fenêtre bornée
- **WHEN** la commande est exécutée avec `--days` à 0, à 1, à 3650 puis à 3651
- **THEN** les valeurs 0 et 3651 sont des erreurs d'usage (code 2) et les deux autres sont acceptées

### Requirement: Les signaux d'activité et de centralité restent séparés
La sortie de `minos hotspots` SHALL rendre l'activité comme un fait Git et la centralité comme une dérivation, chacune avec sa nature, et SHALL NOT calculer de score, de rang ni de classement qui les combine. Elle SHALL porter la limitation `ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE` et reprendre les limitations de l'activité Git et du graphe d'architecture.

#### Scenario: Aucun score combiné
- **GIVEN** un projet de deux modules
- **WHEN** `minos hotspots <projet> --format json` est exécuté
- **THEN** aucune clé de ligne ne s'appelle `score`, `rank` ni `hotness`, et `limitations` contient `ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE`

#### Scenario: Historique tronqué déclaré
- **GIVEN** un dépôt dont la fenêtre contient plus de commits que `--max-commits`
- **WHEN** la commande est exécutée
- **THEN** `historyTruncated` vaut vrai, comme pour `minos git-activity`

#### Scenario: Aucune identité d'auteur
- **GIVEN** un dépôt de test dont l'auteur a un nom et un e-mail connus du test
- **WHEN** la commande est exécutée en texte et en JSON
- **THEN** aucune sortie ne contient ce nom ni cet e-mail

### Requirement: L'activité hors de tout module est comptée à part
Les fichiers de la fenêtre qui ne sont dans aucun module SHALL être comptés dans `unassigned` (`commitTouches`, `changedFileCount`) et SHALL NOT être attribués à un module. Un projet dont le snapshot n'a aucun module SHALL rendre toute l'activité dans `unassigned`, avec la limitation `NO_MODULE_IN_SNAPSHOT`.

#### Scenario: Fichier à la racine
- **GIVEN** un projet de modules `packages/api` et `packages/db`, et un commit qui modifie `README.md`
- **WHEN** la commande est exécutée
- **THEN** `unassigned.commitTouches` vaut 1 et aucun module ne compte ce fichier

#### Scenario: Snapshot sans module
- **GIVEN** un projet dont le snapshot n'a aucun module et dont la fenêtre contient deux commits
- **WHEN** la commande est exécutée
- **THEN** la liste des modules est vide, `unassigned.commitTouches` compte les fichiers des deux commits et `limitations` contient `NO_MODULE_IN_SNAPSHOT`

#### Scenario: Somme conservée
- **GIVEN** le projet du premier scénario de cette exigence
- **WHEN** la commande est exécutée
- **THEN** la somme des `commitTouches` des modules et de `unassigned` égale le nombre de couples commit-fichier de la fenêtre

### Requirement: Le texte retenu par l'analyse Git est borné et la coupe est déclarée
L'activité Git SHALL borner la longueur du sujet, du nom et de l'e-mail d'auteur de chaque commit, celle de chaque chemin, et deux totaux, coût fixe de chaque entrée compris : textes de commit, chemins et auteurs suivis. Elle SHALL compter les auteurs distincts par leur identité entière, jamais par une empreinte. Un texte coupé ou retiré SHALL être déclaré dans `limitations`. Un historique sous les bornes SHALL être rendu comme avant.

#### Scenario: Sujet et nom à la borne exacte
- **GIVEN** un commit au sujet de 1 024 caractères et au nom d'auteur de 256
- **WHEN** l'activité est analysée
- **THEN** le sujet et le nom sont rendus entiers et `limitations` ne contient pas `COMMIT_TEXT_TRUNCATED`

#### Scenario: Sujet et nom juste au-delà
- **GIVEN** un commit au sujet de 1 025 caractères et au nom d'auteur de 257
- **WHEN** l'activité est analysée
- **THEN** le sujet a au plus 1 024 caractères, le nom 256, et `limitations` contient `COMMIT_TEXT_TRUNCATED`
- **AND** aucun texte rendu ne finit sur la moitié d'une paire de substitution

#### Scenario: E-mail trop long
- **GIVEN** un commit dont l'e-mail d'auteur a 257 caractères, et une demande avec les e-mails
- **WHEN** l'activité est analysée
- **THEN** l'e-mail rendu est `[masked]`, et non une adresse coupée, et `limitations` contient `COMMIT_TEXT_TRUNCATED`

#### Scenario: Auteurs distincts aux identités très longues
- **GIVEN** deux auteurs dont les e-mails de plus de 256 caractères ne diffèrent que par la fin, et un même fichier modifié par chacun
- **WHEN** l'activité est analysée
- **THEN** le fichier compte deux auteurs

#### Scenario: Identité d'auteur au-delà de sa borne
- **GIVEN** un fichier modifié par un auteur ordinaire, puis par un auteur dont l'e-mail a 4 097 caractères
- **WHEN** l'activité est analysée
- **THEN** le fichier compte un auteur et deux commits, et `limitations` contient `FILE_TRACKING_TRUNCATED`

#### Scenario: Chemin trop long
- **GIVEN** un commit qui modifie un chemin de 4 096 caractères et un autre de 4 097
- **WHEN** l'activité est analysée
- **THEN** le premier est rendu, le second n'est ni rendu ni suivi, et `limitations` contient `PATHS_TRUNCATED`

#### Scenario: Total des textes de commit atteint
- **GIVEN** un budget de test dont ce total est atteint au milieu de l'historique
- **WHEN** l'activité est analysée
- **THEN** chaque commit suivant garde son identifiant, sa date et ses chemins, avec un sujet et un nom vides
- **AND** `limitations` contient `COMMIT_TEXT_TRUNCATED`, sans limitation de chemin

#### Scenario: Total du suivi atteint
- **GIVEN** un budget de test dont ce total est atteint au milieu de l'historique
- **WHEN** l'activité est analysée
- **THEN** chaque commit suivant garde son sujet et son nom, sans chemin
- **AND** `limitations` contient `PATHS_TRUNCATED`, `FILE_TRACKING_TRUNCATED` et `ZONE_TRACKING_TRUNCATED`

#### Scenario: Chemins courts et nombreux
- **GIVEN** un historique dont la somme des longueurs de chemin tient dans le total du suivi, mais pas avec le coût fixe de chaque entrée
- **WHEN** l'activité est analysée
- **THEN** `limitations` contient `ZONE_TRACKING_TRUNCATED` et l'ensemble des chemins suivis cesse de croître

### Requirement: Un commit parcouru ne garde pas son message en mémoire
L'analyse de l'activité SHALL libérer le contenu brut de chaque commit dès qu'il est traité, qu'il soit rendu ou plus ancien que la date demandée. Les commits lus d'avance, parents compris, SHALL NOT garder leur message. La mémoire du parcours SHALL NOT croître avec la taille des messages des autres commits.

#### Scenario: Commits rendus
- **GIVEN** un historique dont les messages réunis dépassent la mémoire donnée à une JVM fille, chaque message y tenant largement
- **WHEN** l'activité de tous ces commits est analysée dans cette JVM
- **THEN** l'analyse réussit et rend le nombre exact de commits

#### Scenario: Commits plus anciens que la date demandée
- **GIVEN** le même historique, sous un commit récent, et une date de départ qui n'admet que ce dernier
- **WHEN** l'activité est analysée dans la même JVM
- **THEN** l'analyse réussit et rend un seul commit

#### Scenario: Commits lus d'avance
- **GIVEN** un historique dont les commits lus d'avance ont des messages qui, réunis, dépassent la mémoire de la JVM fille
- **WHEN** l'activité est analysée dans cette JVM
- **THEN** l'analyse réussit et rend le nombre exact de commits

### Requirement: La lecture des commits a un coût borné
L'analyse SHALL borner le coût de lecture de chaque commit et celui, messages compris, de tout l'historique. Chaque entrée vue SHALL compter, avec la longueur de son chemin, qu'elle soit rendue, écartée ou inchangée. Au-delà du premier, elle SHALL garder les chemins déjà lus et déclarer `DIFF_SCAN_TRUNCATED`. Au-delà du second, elle SHALL s'arrêter là et déclarer `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`. Un commit ordinaire SHALL NOT être déclaré tronqué.

#### Scenario: Parcours au-delà du budget
- **GIVEN** un commit de test dont le parcours dépasse le budget
- **WHEN** l'activité est analysée dans une JVM fille au délai borné
- **THEN** l'analyse se termine dans le délai et `limitations` contient `DIFF_SCAN_TRUNCATED`

#### Scenario: Grand commit ordinaire
- **GIVEN** un commit qui modifie 2 000 fichiers parmi 200 000
- **WHEN** l'activité est analysée avec le budget par défaut
- **THEN** les 2 000 chemins sont rendus et `limitations` ne contient pas `DIFF_SCAN_TRUNCATED`

#### Scenario: Budget exact
- **GIVEN** un budget de test égal au coût du parcours d'un commit, puis inférieur d'une unité
- **WHEN** l'activité est analysée avec chacun
- **THEN** le commit est rendu entier avec le premier
- **AND** avec le second, il garde les chemins déjà lus et `limitations` contient `DIFF_SCAN_TRUNCATED`

#### Scenario: Entrées non rendues
- **GIVEN** un commit dont l'arbre contient aussi des entrées inchangées et une entrée au chemin trop long, et un budget de test égal à son coût, puis inférieur d'une unité
- **WHEN** l'activité est analysée avec chacun
- **THEN** seul le second donne `DIFF_SCAN_TRUNCATED`

#### Scenario: Total de l'analyse
- **GIVEN** trois commits et un total de test égal à leur coût, puis inférieur d'une unité
- **WHEN** l'activité est analysée avec chacun
- **THEN** les trois commits sont rendus avec le premier
- **AND** avec le second, deux commits sont rendus avec leurs chemins, et `limitations` contient `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`

#### Scenario: Message d'un commit hors période
- **GIVEN** un commit récent, des commits plus anciens que la date demandée et un total de test inférieur d'une unité à leur coût
- **WHEN** l'activité est analysée
- **THEN** le commit récent est rendu et `limitations` contient `HISTORY_SCAN_LIMIT`

### Requirement: Un commit à l'identité illisible n'empêche pas l'analyse
Quand l'auteur ou le committer d'un commit ne peut pas être lu, l'activité SHALL rendre les autres commits et déclarer `COMMIT_IDENTITY_UNREADABLE`. Sans auteur lisible, le commit SHALL être rendu avec un nom vide, sans adresse, et son auteur n'est pas compté. Sans date lisible, il SHALL prendre celle d'après laquelle Git l'ordonne, l'origine des temps à défaut.

#### Scenario: Auteur illisible
- **GIVEN** un commit à l'auteur illisible entre deux commits ordinaires
- **WHEN** l'activité est analysée
- **THEN** les trois commits sont rendus, celui du milieu avec son sujet et ses chemins, un nom vide et `[masked]`
- **AND** `limitations` contient `COMMIT_IDENTITY_UNREADABLE`

#### Scenario: Date illisible
- **GIVEN** un commit au committer illisible et une demande sans limite de date
- **WHEN** l'activité est analysée
- **THEN** il est rendu à l'origine des temps et `limitations` contient `COMMIT_IDENTITY_UNREADABLE`

#### Scenario: Date illisible et période demandée
- **GIVEN** le même commit et une demande qui part du premier commit ordinaire
- **WHEN** l'activité est analysée
- **THEN** seuls les commits ordinaires sont rendus et `limitations` contient `COMMIT_IDENTITY_UNREADABLE`

### Requirement: Un sujet de commit coupé finit sur un mot entier
Quand l'analyse Git coupe un sujet, elle SHALL le faire au dernier espacement situé dans la borne ou juste après elle, de sorte qu'aucun mot ne soit rendu en partie. Un sujet trop long sans espacement SHALL être rendu vide. Une adresse e-mail située à la coupe SHALL NOT apparaître, même en partie, dans la réponse du MCP.

#### Scenario: Adresse à cheval sur la borne
- **GIVEN** un sujet de plus de 1 024 caractères où une adresse e-mail commence avant la borne et finit après
- **WHEN** `minos_git_activity` est appelé
- **THEN** le sujet rendu garde les mots qui précèdent l'adresse
- **AND** il ne contient aucun fragment de l'adresse, et `limitations` contient `COMMIT_TEXT_TRUNCATED`

#### Scenario: Espacement juste après la borne
- **GIVEN** un sujet dont un mot finit au 1 024e caractère, suivi d'un espace puis d'autres mots
- **WHEN** l'activité est analysée
- **THEN** le sujet rendu a exactement 1 024 caractères et finit par ce mot

#### Scenario: Aucun espacement
- **GIVEN** un sujet de 1 025 caractères sans espacement
- **WHEN** l'activité est analysée
- **THEN** le sujet rendu est vide et `limitations` contient `COMMIT_TEXT_TRUNCATED`

### Requirement: Le format d'objets d'un dépôt est lu avant tout objet Git
L'ouverture de confiance SHALL lire le format d'objets déclaré par la configuration du dépôt après le contrôle du propriétaire et avant de lire une référence, l'index ou un objet. Un format absent SHALL valoir SHA-1. La configuration de l'utilisateur ou du système SHALL NOT décider du format.

#### Scenario: Dépôt sans déclaration de format
- **GIVEN** un dépôt créé sans option, dont la configuration ne déclare aucun format d'objets
- **WHEN** son activité est lue
- **THEN** la lecture réussit

#### Scenario: Dépôt qui déclare SHA-1
- **GIVEN** un dépôt dont la configuration déclare `extensions.objectformat` à `sha1`
- **WHEN** son activité est lue
- **THEN** la lecture réussit

#### Scenario: Propriétaire refusé d'abord
- **GIVEN** un dépôt au format SHA-256 dont le propriétaire n'est pas le compte attendu
- **WHEN** son activité est lue
- **THEN** le refus porte sur le propriétaire et ne dit rien du format

#### Scenario: Arbre de travail lié
- **GIVEN** un arbre de travail lié à un dépôt principal au format SHA-256
- **WHEN** l'activité de cet arbre est lue
- **THEN** elle est refusée pour son format, lu dans la configuration commune

### Requirement: Un dépôt au format d'objets non pris en charge est refusé en nommant le format
Quand un dépôt déclare un format d'objets autre que SHA-1, toute lecture Git SHALL être refusée par un message qui nomme SHA-256, ou un format inconnu, et dit que seuls les dépôts SHA-1 sont lus. Le message SHALL NOT contenir de chemin, de nom de compte, d'identifiant d'objet ni la valeur écrite dans le dépôt. Une lecture refusée SHALL NOT rendre de résultat partiel.

#### Scenario: Activité d'un dépôt SHA-256
- **GIVEN** un projet dont le dépôt est au format SHA-256 et contient un commit
- **WHEN** `minos git-activity` est exécuté
- **THEN** la commande échoue avec le code 1, nomme SHA-256 et n'écrit rien sur la sortie standard

#### Scenario: Dépôt SHA-256 sans commit
- **GIVEN** un dépôt au format SHA-256 sans aucun commit
- **WHEN** son activité est lue
- **THEN** elle est refusée pour son format, et non rendue comme un historique vide

#### Scenario: Activité par module
- **GIVEN** un projet indexé dont le dépôt est au format SHA-256
- **WHEN** `minos hotspots` est exécuté
- **THEN** la commande échoue avec le même motif, sans rendre la centralité seule

#### Scenario: Valeur de format inconnue
- **GIVEN** un dépôt dont la configuration déclare un format d'objets inconnu
- **WHEN** son activité est lue
- **THEN** elle est refusée, et la valeur déclarée n'apparaît pas dans le message

#### Scenario: Version de format du dépôt restée à zéro
- **GIVEN** un dépôt qui déclare SHA-256 avec `core.repositoryformatversion` à `0`
- **WHEN** son activité est lue
- **THEN** elle est refusée pour son format

#### Scenario: Déclaration sur la ligne de l'en-tête
- **GIVEN** un dépôt, avec ou sans commit, dont la configuration écrit une clé sur la ligne de l'en-tête `[extensions]`
- **WHEN** son activité est lue
- **THEN** elle est refusée pour un format inconnu, quelle que soit la valeur écrite

### Requirement: Un commit distant de 64 caractères est refusé avant tout accès réseau
Quand le commit attendu d'un dépôt distant est un identifiant hexadécimal de 64 caractères, la demande SHALL être refusée avant tout accès réseau et avant toute écriture dans le cache distant, par un message qui dit que c'est un identifiant SHA-256 et que seuls les dépôts SHA-1 sont pris en charge.

#### Scenario: Commit de 64 caractères
- **GIVEN** une demande de matérialisation avec un commit de 64 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est refusée en nommant SHA-256, sans connexion ni entrée de cache

#### Scenario: Longueur voisine
- **GIVEN** un commit de 63 ou de 65 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est refusée par le message existant, qui demande un commit SHA-1 complet de 40 caractères

#### Scenario: Commit SHA-1 complet
- **GIVEN** un commit de 40 caractères hexadécimaux
- **WHEN** la demande est construite
- **THEN** elle est acceptée comme avant

### Requirement: Les révisions rendues pour un dépôt SHA-1 sont celles de Git
Pour un dépôt SHA-1, le commit de tête et les identifiants de commit rendus par l'activité Git SHALL être les identifiants complets de 40 caractères que rend l'exécutable Git sur le même dépôt, dans le même état.

#### Scenario: Comparaison avec Git
- **GIVEN** un dépôt SHA-1 créé par l'exécutable Git, avec plusieurs commits
- **WHEN** son activité est lue
- **THEN** le commit de tête égale `git rev-parse HEAD` et la liste des commits égale celle de `git rev-list HEAD`

#### Scenario: Références compactées
- **GIVEN** le même dépôt après `git pack-refs --all` et `git gc`
- **WHEN** son activité est lue de nouveau
- **THEN** les identifiants rendus sont inchangés

### Requirement: La lecture d'un dépôt analysé tient dans des limites fixes
MINOS SHALL lire la configuration d'un dépôt analysé, ses listes, ses arbres et ses renommages dans des limites qu'aucun réglage du dépôt ne change. Au-delà d'une limite de configuration ou de liste, l'ouverture SHALL être refusée par un message sans chemin. Au-delà d'une limite d'arbre ou de renommage, le commit SHALL être rendu avec ses premiers chemins et `DIFF_SCAN_TRUNCATED` ; au-delà du total de l'analyse, l'historique SHALL s'arrêter et déclarer `HISTORY_SCAN_LIMIT`.

#### Scenario: Configuration à sa limite puis au-delà
- **GIVEN** un dépôt dont la configuration est à la limite exacte de volume, de nombre d'inclusions, de longueur de ligne ou de nombre de filtres
- **WHEN** `inspect` est appelé, puis rappelé après avoir dépassé cette limite d'une unité
- **THEN** le premier appel rend la vue du dépôt
- **AND** le second échoue par un message qui dit que la configuration dépasse les limites, sans chemin

#### Scenario: Liste gardée entière au-delà de sa limite
- **GIVEN** un dépôt dont la liste des références compactées, ou celle des commits où l'historique s'arrête, dépasse sa limite de taille
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par un message sans chemin

#### Scenario: Arbres ouverts ensemble
- **GIVEN** un commit dont les répertoires imbriqués dépassent ensemble la limite
- **WHEN** `analyze` est appelé
- **THEN** l'analyse se termine et `limitations` contient `DIFF_SCAN_TRUNCATED`

#### Scenario: Arbres de toute l'analyse
- **GIVEN** un historique dont les arbres dépassent d'un octet le total permis à l'analyse
- **WHEN** l'historique est parcouru
- **THEN** `limitations` contient `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`

#### Scenario: Recherche des renommages au-delà de sa limite
- **GIVEN** un commit dont la recherche des renommages dépasse son coût
- **WHEN** `analyze` est appelé
- **THEN** le commit est rendu avec ses premiers chemins, et `limitations` contient `DIFF_SCAN_TRUNCATED`

#### Scenario: Réglage du dépôt sur les renommages
- **GIVEN** un commit qui renomme trois fichiers et une configuration du dépôt qui règle `diff.renameLimit`
- **WHEN** `analyze` est appelé
- **THEN** les trois renommages sont reconnus quelle que soit cette valeur

### Requirement: Un chemin désigné par le dépôt analysé mène à un endroit local
Un chemin que le dépôt désigne (`gitdir`, `commondir`, `core.worktree`, objets empruntés à chaque niveau, fichier inclus) SHALL être lu dans une limite et jugé avant d'être suivi, liens compris. Il SHALL mener à un fichier ou à un répertoire local ; un partage réseau n'est accepté pour un chemin de dépôt que si le projet est sous la même racine. Sinon l'ouverture SHALL échouer par un message sans chemin. Un endroit local absent n'est pas un refus, sauf si le chemin en remonte (`..`).

#### Scenario: Usages ordinaires
- **GIVEN** un worktree lié, un sous-module, un clone qui emprunte les objets d'un dépôt local et un dépôt nu
- **WHEN** chacun est analysé
- **THEN** sa vue et ses commits sont rendus comme avant le changement

#### Scenario: Endroit qui n'est pas local
- **GIVEN** un dépôt dont l'un de ces chemins ne mène pas à un endroit local
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par un message fixe qui ne contient ni ce chemin ni celui du projet

#### Scenario: Objets empruntés à plusieurs niveaux
- **GIVEN** un dépôt qui emprunte des objets à un répertoire local, lequel en emprunte à un endroit qui n'est pas local
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par le même message

#### Scenario: Projet sur un partage réseau sous Windows
- **GIVEN** un projet dont la racine est un partage Windows
- **WHEN** le dépôt désigne un chemin du même serveur et du même partage, puis d'un autre
- **THEN** le premier est accepté, sans tenir compte de la casse, et le second est refusé

#### Scenario: Répertoire système sous Linux
- **GIVEN** un dépôt dont un chemin mène sous `/dev`, `/proc` ou `/sys`
- **WHEN** `inspect` est appelé sous Linux
- **THEN** l'appel échoue par un message sans chemin

#### Scenario: Projet placé en mémoire partagée sous Linux
- **GIVEN** un projet que l'utilisateur a placé sous `/dev/shm`
- **WHEN** `inspect` est appelé sous Linux
- **THEN** la vue du dépôt est rendue
- **AND** un chemin du dépôt vers le reste de `/dev` est refusé

#### Scenario: Chemin qui remonte depuis un répertoire absent
- **GIVEN** un dépôt dont un chemin traverse un répertoire absent puis `..`
- **WHEN** ce chemin est jugé
- **THEN** l'appel échoue par un message sans chemin

#### Scenario: Nombre d'emprunts et taille d'un fichier qui désigne un chemin
- **GIVEN** un dépôt à la limite exacte du nombre d'emprunts ou de la taille d'un tel fichier
- **WHEN** `inspect` est appelé, puis rappelé après avoir dépassé cette limite d'une unité
- **THEN** le premier appel rend la vue et le second échoue par un message sans chemin

### Requirement: Les fichiers internes d'un dépôt analysé sont ordinaires
`HEAD`, les références qu'elle suit et les fichiers de chaque répertoire d'objets SHALL être des fichiers ordinaires et locaux, dans des limites fixes de nombre et de taille. Un index SHALL NOT annoncer plus que son fichier ne contient. Le format de références `reftable` SHALL être refusé par un message qui le nomme. Tout refus SHALL être sans chemin.

#### Scenario: Dépôt ordinaire empaqueté
- **GIVEN** un dépôt empaqueté dont l'index est en version 1 ou 2, avec un graphe de commits
- **WHEN** `analyze` est appelé
- **THEN** ses commits sont rendus comme avant le changement

#### Scenario: Fichier interne qui n'est pas ordinaire
- **GIVEN** un dépôt dont une référence suivie ou un fichier d'objets n'est pas un fichier ordinaire et local
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par un message sans chemin

#### Scenario: `HEAD` d'un dépôt ou d'un worktree lié
- **GIVEN** un dépôt ou un worktree lié dont `HEAD`, ou la branche qu'elle nomme, ne contient ni un identifiant ni une référence
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par le message d'un dépôt inutilisable
- **AND** une `HEAD` qui nomme une branche sans commit reste acceptée

#### Scenario: Index qui annonce plus que son contenu
- **GIVEN** un dépôt dont un index annonce plus d'objets que son fichier n'en contient
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par le message d'un dépôt inutilisable

#### Scenario: Nombre et taille à leur limite puis au-delà
- **GIVEN** des répertoires d'objets à la limite exacte du nombre de fichiers ou de la taille des index
- **WHEN** ils sont jugés, puis jugés de nouveau après avoir dépassé cette limite d'une unité
- **THEN** le premier jugement les accepte et le second échoue par un message sans chemin

#### Scenario: Format de références que MINOS ne lit pas
- **GIVEN** un dépôt dont la configuration déclare le format `reftable`
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue par un message qui nomme ce format

### Requirement: Un état du dossier de travail non établi est déclaré
La comparaison du dossier de travail au dernier commit SHALL tenir dans des limites fixes et ne SHALL PAS lire un fichier de règles que la configuration du dépôt place hors de ce dossier. Quand elle ne peut pas conclure, `clean` SHALL valoir `false` et `limitations` SHALL contenir `WORK_TREE_STATUS_NOT_ESTABLISHED`. Une différence déjà vue suffit à conclure. Une extraction distante dont l'état n'est pas établi SHALL être refusée.

#### Scenario: Dépôt ordinaire
- **GIVEN** un dépôt dans les limites, propre ou avec une différence de chaque genre
- **WHEN** `inspect` est appelé
- **THEN** `clean` a la valeur que donne l'état calculé par JGit, sans cette limitation

#### Scenario: Limite atteinte
- **GIVEN** un dépôt dont l'index, le parcours, les règles ou le contenu à relire dépassent leur limite
- **WHEN** `inspect` est appelé
- **THEN** `clean` vaut `false` et `limitations` contient `WORK_TREE_STATUS_NOT_ESTABLISHED`

#### Scenario: Différence vue avant la limite
- **GIVEN** un dépôt modifié dont la comparaison atteint ensuite une limite
- **WHEN** l'état est calculé
- **THEN** le dossier est déclaré différent, sans cette limitation

#### Scenario: Règles placées hors du dossier de travail par le dépôt
- **GIVEN** une configuration de dépôt dont `core.excludesFile` ou `core.attributesFile` sort du dossier de travail
- **WHEN** `inspect` est appelé
- **THEN** le fichier désigné n'est pas lu et l'état est déclaré non établi

#### Scenario: Valeur que MINOS n'interprète pas
- **GIVEN** une configuration de dépôt dont `core.excludesFile` ou `core.attributesFile` commence par `~`
- **WHEN** `inspect` est appelé
- **THEN** l'état est déclaré non établi

#### Scenario: Extraction distante
- **GIVEN** une extraction distante dont l'état n'est pas établi
- **WHEN** elle est validée
- **THEN** la matérialisation échoue par un message sans chemin absolu

### Requirement: Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné
Le texte rendu par `minos_git_activity` SHALL masquer aussi une adresse dont la partie avant `@` est suivie ou entourée de ponctuation (accolades, chevrons, parenthèses, crochets, virgule, point, guillemets) devant un domaine d'au moins deux labels sans `_`, ou dont le domaine est un littéral entre crochets. Une version suivie d'un nom de domaine SHALL être masquée ; une référence de paquet versionnée SHALL rester rendue.

#### Scenario: Partie locale entre signes
- **GIVEN** les sujets `cc {ada,grace}@example.invalid` et `thank <ada>@example.invalid`
- **WHEN** ils sont rendus pour le MCP
- **THEN** chaque adresse, partie locale comprise, vaut `[masked]`

#### Scenario: Domaine littéral ou versionné
- **GIVEN** les sujets `from ada@[192.168.10.20]` et `from ada@10.1.2-mail.example.invalid`
- **WHEN** ils sont rendus
- **THEN** chacun vaut `from [masked]`

#### Scenario: Références gardées
- **GIVEN** un sujet avec `kit@2.0.0-beta.1` et `@types/node@20`
- **WHEN** il est rendu
- **THEN** il est inchangé

#### Scenario: Annotation après deux-points ou point-virgule
- **GIVEN** un sujet `fix(core):@annotation.name`
- **WHEN** il est rendu
- **THEN** il est inchangé

### Requirement: Une entrée .git non reconnue ne laisse pas la place au dépôt parent
La recherche du dépôt SHALL s'arrêter à la première entrée `.git`. Quand cette entrée n'est pas reconnue comme un dépôt, la lecture SHALL être refusée par le message d'un dépôt inutilisable ; elle SHALL NOT rendre l'activité d'un dépôt parent ni répondre que le projet n'est pas dans un dépôt Git.

#### Scenario: Entrée non reconnue sous un dépôt
- **GIVEN** un dépôt parent et un sous-dossier dont `.git` est un répertoire vide, un fichier vide ou un fichier d'une autre forme
- **WHEN** `inspect` est appelé sur le sous-dossier ou plus bas
- **THEN** le refus d'un dépôt inutilisable est rendu

#### Scenario: Sous-dossier sans entrée
- **GIVEN** un sous-dossier d'un dépôt, sans entrée `.git`
- **WHEN** `inspect` est appelé
- **THEN** le dépôt parent est rendu avec `REPOSITORY_ABOVE_PROJECT_ROOT`

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [analyse-git](../../../docs/architecture/diagrams/capacites/analyse-git.md)
