## ADDED Requirements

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
