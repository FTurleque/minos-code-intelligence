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
L'analyse de l'activité SHALL libérer le contenu brut de chaque commit dès qu'il est traité, qu'il soit rendu, plus ancien que la date demandée ou lu comme parent. La mémoire du parcours SHALL NOT croître avec la taille des messages déjà parcourus.

#### Scenario: Commits rendus
- **GIVEN** un historique dont les messages réunis dépassent la mémoire donnée à une JVM fille, chaque message y tenant largement
- **WHEN** l'activité de tous ces commits est analysée dans cette JVM
- **THEN** l'analyse réussit et rend le nombre exact de commits

#### Scenario: Commits plus anciens que la date demandée
- **GIVEN** le même historique, sous un commit récent, et une date de départ qui n'admet que ce dernier
- **WHEN** l'activité est analysée dans la même JVM
- **THEN** l'analyse réussit et rend un seul commit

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
