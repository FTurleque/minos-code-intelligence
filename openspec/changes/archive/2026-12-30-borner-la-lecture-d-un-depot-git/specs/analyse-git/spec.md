## ADDED Requirements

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

## MODIFIED Requirements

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
