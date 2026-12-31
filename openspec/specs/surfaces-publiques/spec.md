# surfaces-publiques Specification

## Purpose
Garantit que les surfaces publiques versionnées de MINOS (CLI, API Java, MCP) rapportent des
erreurs qui permettent à l'appelant de se corriger sans fuite d'information interne, que les
outils de statut respectent la lecture seule et restent légers, et que les valeurs par défaut
n'invalident pas ce que le schéma publié accepte.

## Requirements

### Requirement: Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite
Le système SHALL rapporter, sur la CLI, l'API Java et le MCP, une référence de projet inconnue, ambiguë ou invalide par un message qui nomme la cause et l'action corrective (nom enregistré ou identifiant, liste des projets). Le message MUST NOT recopier la valeur de l'appelant lorsqu'elle ressemble à un chemin absolu, à un secret ou à une chaîne de connexion.

#### Scenario: Référence de type chemin Windows sur le MCP
- **WHEN** un client appelle l'outil de statut d'index avec une référence de projet de la forme d'un chemin de lecteur Windows
- **THEN** la réponse est une erreur d'outil qui indique que le projet est inconnu et qu'il faut fournir un nom enregistré ou un identifiant de projet
- **AND** le texte ne contient ni la lettre de lecteur, ni aucun segment du chemin fourni

#### Scenario: Référence de type chemin POSIX sur le MCP
- **WHEN** un client appelle l'outil de statut d'index ou de structure de projet avec une référence de la forme d'un chemin absolu POSIX
- **THEN** la réponse est la même erreur actionnable, sans aucun segment du chemin

#### Scenario: Référence de type chemin sur la CLI
- **WHEN** l'utilisateur exécute la commande de statut d'index avec un chemin de dépôt comme référence
- **THEN** la sortie d'erreur indique que la référence est inconnue et comment la corriger, avec le code de sortie d'erreur d'exécution
- **AND** elle ne se réduit pas au nom d'une classe d'exception et ne contient pas le chemin

#### Scenario: Référence de type chemin sur l'API Java
- **WHEN** un appelant de l'API Java demande l'inspection d'un projet par une référence de la forme d'un chemin
- **THEN** il reçoit une erreur publique de requête invalide dont le message est actionnable et sans le chemin
- **AND** l'erreur n'expose aucune cause interne

#### Scenario: Nom contenant un mot sensible
- **WHEN** la référence est un simple nom qui contient un mot que la politique de redaction juge sensible (par exemple un nom de service contenant « api-key »)
- **THEN** le message actionnable est rendu sans recopier ce nom, sur les trois surfaces

#### Scenario: Nom inconnu non sensible conservé
- **WHEN** la référence est un simple nom inconnu qui ne ressemble ni à un chemin ni à un secret
- **THEN** le message commence par « unknown project: » suivi du nom sur les trois surfaces
- **AND** sur la CLI et l'API Java il s'arrête là, comme avant ce changement

#### Scenario: Nom ambigu
- **WHEN** la référence désigne plusieurs projets enregistrés de même nom
- **THEN** le message indique l'ambiguïté et demande l'identifiant du projet, sans recopier un nom qui ressemble à un secret

#### Scenario: Référence vide ou trop longue
- **WHEN** la référence est vide ou dépasse la limite d'octets acceptée
- **THEN** le message indique que l'identifiant est invalide, sans recopier la valeur

#### Scenario: Le MCP nomme son outil de liste
- **GIVEN** un registre qui contient le projet `demo`
- **WHEN** un client appelle `minos_index_status` avec le nom inconnu `autre`, puis avec une référence de la forme d'un chemin
- **THEN** chacune des deux erreurs d'outil nomme `minos_projects` comme moyen d'obtenir les noms enregistrés
- **AND** aucune ne renvoie à la commande `minos project list`, qu'un client MCP ne peut pas lancer

### Requirement: Les échecs d'usage et de configuration connus du MCP sont diagnostiquables
Le système SHALL rapporter sur le MCP, par un message fixe et sans donnée sensible, les échecs dont la cause est connue et sûre : registre dont des entrées sont illisibles, mode équipe désactivé, jeton d'équipe absent. Ces échecs MUST NOT être confondus avec l'erreur générique d'exécution d'outil.

#### Scenario: Nom introuvable à côté d'une entrée de registre illisible
- **WHEN** un client appelle un outil avec un nom absent alors qu'au moins une entrée du registre est illisible
- **THEN** l'erreur indique le nombre d'entrées illisibles et que l'existence du projet ne peut pas être établie
- **AND** elle ne contient aucun chemin

#### Scenario: Mode équipe désactivé
- **WHEN** un client appelle un outil d'équipe alors que le mode équipe est désactivé
- **THEN** l'erreur indique que le mode équipe est désactivé

#### Scenario: Jeton d'équipe absent
- **WHEN** un client appelle un outil d'équipe sans jeton d'équipe dans l'environnement du processus
- **THEN** l'erreur indique qu'un jeton d'équipe est requis
- **AND** elle ne contient aucune valeur de jeton

### Requirement: Les échecs internes restent opaques et sans fuite
Le système SHALL continuer de rapporter par l'erreur générique d'exécution d'outil tout échec dont la cause n'est pas connue et sûre, ou dont le message contient une chaîne de connexion, un secret, un jeton ou un chemin. Le message interne MUST NOT être exposé à l'appelant.

#### Scenario: Échec d'E/S contenant des informations d'exploitation
- **WHEN** un outil échoue par une erreur d'E/S dont le message contient une chaîne de connexion, un mot de passe et un chemin
- **THEN** la réponse est l'erreur générique d'exécution d'outil
- **AND** elle ne contient ni la chaîne de connexion, ni le mot de passe, ni le chemin

#### Scenario: Argument invalide dont le message contient un secret
- **WHEN** un outil échoue par une erreur d'argument dont le message contient un jeton et un chemin, et qui n'est pas une erreur de référence de projet
- **THEN** la réponse est l'erreur générique d'exécution d'outil, sans ces valeurs

#### Scenario: Échec imprévu
- **WHEN** un outil échoue par une exception imprévue
- **THEN** la réponse est l'erreur générique d'exécution d'outil

### Requirement: Un échec d'outil MCP est diagnostiquable par l'opérateur sans exposer son message
Quand un outil MCP échoue pour une cause interne, le système SHALL écrire dans le journal de l'opérateur le nom de l'outil, la classe de l'exception et la classe de sa cause racine. Le journal MUST NOT contenir le message de l'exception ni la valeur d'un argument de l'appelant.

#### Scenario: Cause racine journalisée
- **WHEN** un outil échoue par une exception qui enveloppe une cause racine
- **THEN** l'entrée de journal nomme l'outil, la classe de l'exception et la classe de la cause racine

#### Scenario: Aucun message dans le journal
- **WHEN** l'exception contient un secret ou un chemin dans son message
- **THEN** l'entrée de journal ne contient ni ce secret ni ce chemin

### Requirement: Le statut MCP n'a aucun effet de bord
Un appel à l'outil de statut d'index ou à l'outil de structure de projet SHALL NOT écrire, créer, supprimer ni modifier de fichier, SHALL NOT calculer de condensat de l'arbre des outils, SHALL NOT lancer de processus et SHALL NOT interroger l'état des runtimes providers, y compris au premier appel et sur Windows.

#### Scenario: Arborescence de MINOS_HOME inchangée
- **WHEN** un client appelle chacun des deux outils sur une application déjà ouverte
- **THEN** l'arborescence de MINOS_HOME (chemins, tailles, dates de modification) est identique avant et après l'appel

#### Scenario: Runtimes providers jamais interrogés
- **WHEN** un client appelle l'un des deux outils alors que le gestionnaire de runtimes compte ses appels
- **THEN** aucun appel d'inspection, de liste ou d'installation n'est observé

#### Scenario: Aucun artefact de sonde sous Windows
- **WHEN** l'un des deux outils est appelé sur Windows
- **THEN** aucun script lanceur ni répertoire de sonde d'isolation n'est créé ou modifié

#### Scenario: Les commandes d'inspection explicites inspectent toujours
- **WHEN** l'utilisateur exécute la commande de liste des providers ou le diagnostic de la CLI
- **THEN** l'état d'exécution réel des runtimes est inspecté et rapporté comme avant ce changement

### Requirement: L'état d'exécution des runtimes n'est jamais présenté comme inspecté par le statut MCP
Le champ `providerProfiles` de l'outil de statut d'index et de l'outil de structure de projet SHALL être conservé, avec ses neuf clés dans leur ordre et ses capacités triées, alimenté par les profils statiques des providers. Son état d'exécution MUST valoir « NOT_INSPECTED » avec un diagnostic qui renvoie aux commandes d'inspection, jamais un état obtenu sans inspection.

#### Scenario: Forme du champ conservée
- **WHEN** un client appelle l'un des deux outils sur un projet enregistré
- **THEN** chaque profil de provider contient les neuf clés habituelles dans le même ordre, avec ses capacités et ses limites

#### Scenario: État non inspecté explicite
- **WHEN** un client lit l'état d'exécution d'un profil
- **THEN** il vaut « NOT_INSPECTED » et le diagnostic indique d'utiliser la commande de liste des providers ou le diagnostic pour l'état réel

#### Scenario: Aucun état réel simulé
- **WHEN** le runtime d'un provider n'est pas installé sur l'hôte
- **THEN** le statut MCP ne rapporte ni « READY » ni aucun autre état déduit sans inspection

### Requirement: Le statut d'index ne dépend pas de la découverte du dépôt
Le système SHALL calculer l'état d'index d'un projet pour la commande de statut d'index de la CLI et pour l'outil de statut d'index du MCP sans parcourir l'arbre du dépôt. Un échec de découverte (répertoire illisible, budget de traversée dépassé) MUST NOT faire échouer le statut quand l'état d'index est lisible.

#### Scenario: Répertoire illisible dans la racine du projet
- **WHEN** la racine d'un projet enregistré contient un sous-répertoire que le processus ne peut pas lire
- **THEN** le statut répond avec l'état d'index, sans erreur

#### Scenario: Budget de traversée dépassé
- **WHEN** le budget de traversée de la découverte est trop petit pour le dépôt
- **THEN** le statut répond avec l'état d'index, sans erreur

#### Scenario: Découverte jamais invoquée
- **WHEN** le statut est demandé avec un service de découverte qui compte ses appels
- **THEN** la découverte n'est pas appelée

#### Scenario: Racine de projet absente
- **WHEN** la racine enregistrée du projet n'existe plus
- **THEN** le statut répond avec l'état d'index et indique que la racine n'est pas disponible

#### Scenario: Les commandes de structure découvrent toujours
- **WHEN** l'utilisateur demande l'inspection d'un projet ou la liste des projets
- **THEN** les langages, systèmes de build et modules sont toujours rapportés par découverte, comme avant ce changement

### Requirement: Une combinaison de bornes acceptée par le schéma publié n'est pas refusée par les défauts
Quand le client fournit `maxTokens` sans `maxTokensPerDocument`, le système SHALL borner le plafond par document par défaut à `maxTokens`. Une combinaison explicitement incohérente fournie par le client MUST rester refusée avec un message actionnable.

#### Scenario: maxTokens bas seul sur le MCP
- **WHEN** un client appelle l'outil de contexte hybride avec `maxTokens` égal à 500 et sans plafond par document
- **THEN** la requête est acceptée et le plafond par document effectif ne dépasse pas 500

#### Scenario: maxTokens bas seul sur la CLI
- **WHEN** l'utilisateur exécute la commande de contexte hybride de la CLI IDE avec un plafond total de 200 jetons et sans plafond par document
- **THEN** la commande est acceptée

#### Scenario: Valeur minimale du schéma
- **WHEN** `maxTokens` vaut la valeur minimale du schéma publié
- **THEN** la requête est acceptée

#### Scenario: Défaut inchangé au-dessus de 800
- **WHEN** `maxTokens` vaut 4 000 ou plus et que le plafond par document est absent
- **THEN** le plafond par document effectif vaut 800 comme avant ce changement

#### Scenario: Combinaison explicite incohérente refusée
- **WHEN** le client fournit `maxTokens` égal à 500 et un plafond par document de 900
- **THEN** la requête est refusée avec un message qui indique que le plafond par document doit être compris entre 32 et `maxTokens`

### Requirement: Tout échec d'ouverture de l'API Java est une erreur publique classée et redactée
Toute exception levée à l'ouverture d'une façade de l'API Java SHALL être traduite en `MinosApiException` : erreur de configuration en requête invalide, état indisponible en indisponibilité, erreur d'E/S en échec d'E/S, toute autre exception en échec d'exécution. Le message MUST passer par la politique de redaction publique et l'erreur MUST NOT exposer de cause interne.

#### Scenario: Backend de stockage inconnu
- **WHEN** la configuration désigne un backend de stockage non supporté et qu'un appelant ouvre une façade de l'API Java
- **THEN** il reçoit une `MinosApiException` de requête invalide, et non une exception d'exécution brute

#### Scenario: Racine de composition absente ou ambiguë
- **WHEN** l'ouverture échoue parce que la racine de composition est absente ou ambiguë
- **THEN** l'appelant reçoit une `MinosApiException` d'indisponibilité

#### Scenario: Exception imprévue
- **WHEN** l'ouverture lève une exception d'exécution qui n'est ni une valeur refusée ni un état indisponible
- **THEN** l'appelant reçoit une `MinosApiException` de code `EXECUTION_FAILURE`, sans cause interne

#### Scenario: Valeur de configuration sensible
- **WHEN** la valeur de configuration fautive ressemble à un chemin ou à un secret
- **THEN** le message public ne recopie pas cette valeur

#### Scenario: Les trois façades
- **WHEN** l'ouverture échoue pour une façade principale, multi-dépôts ou de plateforme de providers
- **THEN** les trois rapportent la même classe d'erreur publique

#### Scenario: Aucune ressource conservée
- **WHEN** l'ouverture échoue
- **THEN** l'application partiellement ouverte est fermée et aucune ressource n'est conservée

### Requirement: Une erreur d'exécution d'une opération IDE n'est pas rapportée comme un échec de démarrage
Quand une opération de la commande IDE de la CLI échoue à l'exécution par une erreur d'E/S ou une exception d'exécution, le système SHALL la rapporter comme une erreur de la commande, avec le code de sortie d'erreur d'exécution. Seul un échec d'ouverture de MINOS_HOME MUST être rapporté comme échec de démarrage.

#### Scenario: Erreur d'E/S d'un service
- **WHEN** un service appelé par une opération IDE lève une erreur d'E/S
- **THEN** la sortie d'erreur commence par « error: » sans mentionner un échec de démarrage, et le code de sortie est celui d'une erreur d'exécution

#### Scenario: Échec d'ouverture de MINOS_HOME conservé
- **WHEN** MINOS_HOME ne peut pas être ouvert
- **THEN** la sortie d'erreur mentionne l'échec de démarrage comme avant ce changement

#### Scenario: Erreur d'argument d'un service
- **WHEN** un service lève une erreur d'argument invalide
- **THEN** le comportement reste celui d'avant ce changement (erreur d'exécution, code de sortie 1)

### Requirement: Un chemin absolu masqué par une séquence de contrôle ou accolé à un mot est détecté
Avant d'analyser un message destiné à une sortie publique, le détecteur de message sensible SHALL en retirer les séquences d'échappement ANSI complètes et les caractères de contrôle. Il SHALL reconnaître la forme lecteur Windows (une lettre, `:`, puis `\` ou `/`) où qu'elle apparaisse, même accolée à un identifiant. Un message reconnu sensible SHALL être remplacé par le repli fourni par l'appelant.

#### Scenario: Chemin précédé d'une séquence ANSI
- **GIVEN** le message `\u001b[31m/home/u/x`
- **WHEN** `PublicErrorMessages.looksSensitive` l'analyse
- **THEN** il est classé sensible et `sanitize` rend le repli

#### Scenario: Lecteur Windows accolé à un mot
- **GIVEN** le message `cannot open abcC:\Users\u\token`
- **WHEN** le détecteur l'analyse
- **THEN** il est classé sensible

#### Scenario: Aucune séquence de contrôle dans un message publié
- **GIVEN** un message sans chemin qui contient une séquence ANSI de couleur
- **WHEN** `sanitize` le traite
- **THEN** le texte rendu ne contient ni caractère d'échappement ni reste de la séquence

### Requirement: Un chemin relatif n'est pas pris pour un chemin absolu
Le détecteur de message sensible SHALL NOT classer sensible un chemin relatif à plusieurs segments, ni un nom de domaine suivi d'un chemin, au seul motif qu'il contient des barres obliques. Un message d'erreur actionnable qui nomme un répertoire du projet par son chemin relatif SHALL rester publié tel quel.

#### Scenario: Chemin relatif d'un module
- **GIVEN** le message `module packages/app/src not found`
- **WHEN** `PublicErrorMessages.sanitize` le traite
- **THEN** le message est rendu inchangé

#### Scenario: Nom de domaine suivi d'un chemin
- **GIVEN** le message `request to example.com/status failed`
- **WHEN** le détecteur l'analyse
- **THEN** il n'est pas classé sensible

### Requirement: Un argument MCP absent du schéma publié est refusé
Tout outil MCP SHALL refuser un appel dont un argument n'est pas une propriété de son schéma publié. Le client SHALL recevoir une erreur, et l'opération SHALL NOT être exécutée avec les valeurs par défaut. Ce refus SHALL être prouvé de bout en bout par le transport STDIO, et pour chaque outil du catalogue.

#### Scenario: Argument mal orthographié par STDIO
- **GIVEN** un serveur MCP lancé en STDIO sur un projet indexé
- **WHEN** un client appelle un outil qui accepte `limit` avec l'argument `limt`
- **THEN** la réponse est une erreur et ne contient aucun résultat de l'outil

#### Scenario: Arguments du schéma
- **GIVEN** le même serveur
- **WHEN** le client appelle le même outil avec les seuls arguments de son schéma
- **THEN** l'appel est servi comme avant

#### Scenario: Chaque outil du catalogue
- **GIVEN** le catalogue des outils MCP
- **WHEN** chaque outil reçoit ses arguments requis et une clé supplémentaire inconnue
- **THEN** aucun outil n'exécute son opération

### Requirement: Le refus d'un argument inconnu n'expose aucune valeur d'argument
Lors du refus d'un argument inconnu, ni la réponse au client ni le journal de l'opérateur SHALL contenir la valeur d'un argument de l'appelant. Le nom de l'argument refusé, s'il est rendu ou journalisé, SHALL être borné en longueur et soumis au détecteur de message sensible.

#### Scenario: Valeur absente du journal
- **GIVEN** un appel par STDIO avec un argument inconnu dont la valeur est un chemin absolu
- **WHEN** le serveur refuse l'appel
- **THEN** ni stderr ni la réponse ne contiennent ce chemin

#### Scenario: Nom d'argument démesuré
- **GIVEN** un appel avec une clé inconnue de 10 000 caractères
- **WHEN** le serveur refuse l'appel
- **THEN** la réponse reste bornée et ne reproduit pas la clé entière

#### Scenario: Nom d'argument sensible
- **GIVEN** un appel avec une clé inconnue qui a la forme d'un chemin absolu
- **WHEN** le serveur refuse l'appel
- **THEN** la réponse est l'erreur générique et ne contient pas cette clé

### Requirement: Le MCP n'expose pas la racine absolue d'un projet
La réponse de `minos_project_structure` SHALL NOT contenir le chemin absolu de la racine du projet. La clé `rootPath` SHALL rester présente avec une valeur non absolue, et `rootAvailable` SHALL rester inchangé. La fiche projet rendue par la CLI SHALL rester inchangée, chemin absolu compris, pour les clients qui s'en servent.

#### Scenario: Fiche projet par le MCP
- **GIVEN** un projet enregistré dont la racine est un répertoire temporaire `T/demo`
- **WHEN** `minos_project_structure` est appelé
- **THEN** la réponse contient la clé `rootPath`, sa valeur n'est pas un chemin absolu et la réponse ne contient pas le chemin de `T`

#### Scenario: Fiche projet par la CLI
- **GIVEN** le même projet
- **WHEN** la fiche projet est demandée par la CLI au format JSON
- **THEN** `rootPath` vaut le chemin absolu de la racine, comme avant

#### Scenario: Racine indisponible
- **GIVEN** un projet enregistré dont la racine n'existe plus
- **WHEN** `minos_project_structure` est appelé
- **THEN** `rootAvailable` vaut faux et la réponse ne contient aucun chemin absolu

#### Scenario: Résolution du projet par le plugin IntelliJ
- **GIVEN** les tests de protocole du plugin
- **WHEN** ils sont exécutés après le changement
- **THEN** la résolution du projet ouvert par `rootPath` réussit comme avant

### Requirement: Un run d'indexation en échec donne une erreur actionnable sans chemin absolu
La CLI SHALL rapporter un run d'indexation qui n'a pas réussi par une ligne qui nomme l'identifiant du run et sa phase. Elle SHALL y joindre la cause enregistrée si elle est sûre ; sinon elle SHALL la remplacer par l'emplacement de l'enregistrement du run relatif à `MINOS_HOME`. La ligne MUST NOT contenir de chemin absolu ni se réduire au nom d'une classe d'exception. Le code de sortie reste 1.

#### Scenario: Cause qui cite un chemin absolu
- **GIVEN** un run en échec en phase `PROVIDER_EXECUTION` dont la cause enregistrée cite un chemin absolu
- **WHEN** la CLI rapporte l'échec de l'indexation
- **THEN** la ligne contient l'identifiant du run, `PROVIDER_EXECUTION` et `MINOS_HOME/index-state/runs`
- **AND** elle ne contient ni le chemin absolu ni seulement `IllegalStateException`, et le code de sortie est 1

#### Scenario: Cause sûre
- **GIVEN** un run en échec dont la cause enregistrée est `IllegalStateException: provider exited with code 1; see runs/r/scip-java/provider.stderr.log under MINOS_HOME`
- **WHEN** la CLI rapporte l'échec de l'indexation
- **THEN** la ligne contient cette cause telle quelle

#### Scenario: Cause qui contient un secret
- **GIVEN** un run en échec dont la cause enregistrée contient `password=`
- **WHEN** la CLI rapporte l'échec de l'indexation
- **THEN** la ligne ne contient pas la cause et renvoie à l'enregistrement du run

### Requirement: Un échec de provider nomme ses traces sans chemin absolu
Le message d'un provider sorti avec un code non nul SHALL nommer son journal d'erreur par un chemin relatif à `MINOS_HOME`. Le refus d'une dépendance que le bac à sable Windows ne peut pas accorder SHALL nommer le fichier par son seul nom. Ni l'un ni l'autre MUST NOT contenir de chemin absolu.

#### Scenario: Sortie non nulle
- **GIVEN** un provider qui sort avec le code 7
- **WHEN** l'exécuteur rapporte l'échec
- **THEN** le message contient `exited with code 7` et `provider.stderr.log`, et n'est pas jugé sensible par la règle commune

#### Scenario: Dépendance non accordable
- **GIVEN** sous Windows, un exécutable de provider que le compte courant ne peut pas accorder au conteneur
- **WHEN** le bac à sable refuse le plan
- **THEN** le message contient le nom du fichier et `without administrator privileges`, sans son répertoire

### Requirement: Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire
Sur une application ouverte dont le répertoire de données ne peut plus être écrit, un appel d'outil MCP SHALL rendre la même réponse que sur un répertoire inscriptible. Il SHALL NOT créer, supprimer, modifier ni rouvrir aux écritures un fichier de ce répertoire, fichiers de verrou compris. Un refus fonctionnel (symbole inconnu, mode désactivé) reste une réponse ; l'échec interne opaque n'en est pas une.

#### Scenario: Requête de symboles sur un répertoire protégé en écriture
- **GIVEN** un projet enregistré, un snapshot publié, puis le répertoire de données protégé en écriture
- **WHEN** `minos_find_symbols` est appelé (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpWriteProtectedHomeTest"`)
- **THEN** la réponse contient le symbole et n'est pas une erreur

#### Scenario: Aucun outil n'échoue en interne
- **GIVEN** le même répertoire protégé en écriture
- **WHEN** chaque outil de la liste publiée est appelé une fois
- **THEN** aucune réponse ne vaut « MINOS tool execution failed »

#### Scenario: Le répertoire est identique après les appels
- **GIVEN** l'état du répertoire relevé avant les appels (entrées, tailles, dates, permissions ou refus d'écriture)
- **WHEN** tous les outils ont été appelés
- **THEN** l'état relevé après est identique

### Requirement: L'erreur opaque d'un outil MCP porte la référence de sa trace
Quand un outil MCP échoue pour une cause interne, la réponse SHALL commencer par l'erreur générique d'exécution d'outil et SHALL se terminer par la référence de corrélation écrite dans la ligne de diagnostic. La réponse SHALL NOT contenir d'autre information sur l'échec.

#### Scenario: Référence commune à la réponse et au journal
- **GIVEN** un outil dont le service lève une exception imprévue
- **WHEN** l'outil est appelé (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpInternalFailureTraceTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** le texte de la réponse commence par `error: MINOS tool execution failed` et se termine par `(ref <référence>)`
- **AND** la même référence figure dans la ligne de diagnostic de stderr

#### Scenario: Aucune fuite par la référence
- **GIVEN** une exception dont le message contient un chemin et un jeton
- **WHEN** l'outil échoue
- **THEN** la réponse ne contient que l'erreur générique et une référence faite de chiffres hexadécimaux

### Requirement: Un échec d'exécution de la CLI est tracé quand le journal privé est actif
Journal de diagnostic privé actif, un échec d'exécution rendu par le cadre commun des commandes de la CLI ou par son lanceur, et qui n'est pas une erreur publique connue (référence de projet, registre illisible, refus de mémoire), SHALL journaliser sa pile et ajouter sur stderr une ligne qui donne la référence de l'entrée. Journal inactif, la sortie SHALL rester identique à l'octet.

#### Scenario: Journal actif
- **GIVEN** `MINOS_DIAGNOSTIC_LOG=enabled` et une commande du cadre commun dont l'application lève une exception imprévue
- **WHEN** la commande s'exécute (`./mvnw -B -ntp -pl minos-cli -am test "-Dtest=CliInternalFailureTraceTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** le code de sortie est `1`, stderr garde sa ligne `error:` et porte une ligne de référence, et le journal contient l'entrée de cette référence

#### Scenario: Journal inactif
- **GIVEN** aucun réglage de diagnostic
- **WHEN** la même commande échoue
- **THEN** stderr est identique à la sortie d'avant ce changement
- **AND** les goldens de caractérisation sont inchangés

#### Scenario: Erreur publique connue non tracée
- **GIVEN** le journal actif
- **WHEN** une commande échoue parce que le projet désigné est inconnu (code `1`)
- **THEN** aucune entrée n'est ajoutée au journal et stderr ne porte pas de ligne de référence

#### Scenario: Erreur d'usage non tracée
- **GIVEN** le journal actif
- **WHEN** une commande est refusée pour une option invalide (code `2`)
- **THEN** aucune entrée n'est ajoutée au journal

### Requirement: Un échec interne de l'API Java est tracé sans changer l'exception publique
Quand un appel de l'API Java échoue par un échec d'exécution ou d'E/S, le système SHALL écrire la ligne de diagnostic par le journal système et, journal privé actif, y ajouter la pile. La `MinosApiException` rendue SHALL rester sans cause, de même code et de même message qu'avant.

#### Scenario: Échec d'exécution tracé
- **GIVEN** une façade dont le service lève une exception imprévue et un enregistreur capturé
- **WHEN** l'appel échoue (`./mvnw -B -ntp -pl minos-api -am test "-Dtest=MinosApiInternalFailureTraceTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** l'appelant reçoit une `MinosApiException` d'échec d'exécution sans cause
- **AND** l'enregistreur a reçu une ligne avec la classe, la classe de la cause racine, l'origine et la référence, sans message

#### Scenario: Requête invalide non tracée
- **GIVEN** un appel refusé comme requête invalide
- **WHEN** il échoue
- **THEN** aucune ligne de diagnostic d'échec interne n'est écrite

### Requirement: Le MCP ne rend comme erreur d'argument que l'erreur d'usage explicite
Un outil MCP SHALL rendre un message d'erreur d'argument seulement quand l'échec est une erreur d'usage explicite, levée par la validation d'une entrée de l'appelant. Toute autre erreur d'argument levée pendant l'exécution, sous-classes du JDK comprises, SHALL être rendue par l'erreur générique d'exécution d'outil et journalisée comme échec interne.

#### Scenario: Entrée invalide de l'appelant
- **GIVEN** un outil appelé avec `limit` négatif
- **WHEN** la validation le refuse (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpUsageErrorTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** la réponse est une erreur qui nomme l'argument à corriger
- **AND** aucune ligne de diagnostic d'échec interne n'est écrite

#### Scenario: Précondition violée dans un service
- **GIVEN** un outil dont le service lève une `IllegalArgumentException` qui n'est pas une erreur d'usage explicite, de message `limit must be positive`
- **WHEN** l'outil est appelé avec des arguments valides
- **THEN** la réponse est l'erreur générique d'exécution d'outil et ne contient pas ce message
- **AND** la ligne de diagnostic nomme l'outil et la classe de l'exception

#### Scenario: Sous-classe du JDK
- **GIVEN** un service qui lève `NumberFormatException` ou `InvalidPathException` sur une donnée lue du stockage
- **WHEN** l'outil est appelé
- **THEN** la réponse est l'erreur générique d'exécution d'outil et l'échec est journalisé

#### Scenario: Erreur d'usage au message sensible
- **GIVEN** une erreur d'usage explicite dont le message contient un chemin absolu
- **WHEN** l'outil est appelé
- **THEN** la réponse est l'erreur générique d'exécution d'outil, sans ce chemin

#### Scenario: Genre de symbole inconnu
- **GIVEN** un outil de recherche de symboles appelé avec un genre qui n'existe pas
- **WHEN** la validation le refuse
- **THEN** la réponse est une erreur d'usage qui nomme l'argument `kind`
- **AND** elle ne recopie pas la valeur envoyée

### Requirement: L'API Java ne classe en requête invalide que l'erreur d'usage explicite
Un appel de l'API Java SHALL rendre une `MinosApiException` de requête invalide seulement pour une erreur d'usage explicite, document inconnu compris, ou une référence de projet non résolue. Toute autre erreur d'argument levée pendant l'appel SHALL être rendue comme échec d'exécution, sans cause, avec un message redacté, et journalisée comme échec interne.

#### Scenario: Paramètre invalide de l'appelant
- **GIVEN** un appel dont un paramètre requis est `null`
- **WHEN** la façade le valide (`./mvnw -B -ntp -pl minos-api -am test "-Dtest=MinosApiUsageErrorTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** l'appelant reçoit une `MinosApiException` de requête invalide qui nomme le paramètre

#### Scenario: Erreur d'argument interne
- **GIVEN** un service qui lève une `IllegalArgumentException` non explicite pendant un appel aux paramètres valides
- **WHEN** l'appel échoue
- **THEN** l'appelant reçoit une `MinosApiException` d'échec d'exécution, sans cause
- **AND** une ligne de diagnostic nomme la classe de l'exception

#### Scenario: Référence de projet inconnue
- **GIVEN** un nom de projet absent du registre
- **WHEN** un appel le désigne
- **THEN** l'appelant reçoit la requête invalide et le message public déjà partagé avec la CLI et le MCP

#### Scenario: Document inconnu de l'exploration sémantique
- **GIVEN** un index sémantique qui ne contient pas la clé demandée
- **WHEN** le détail ou les voisins de cette clé sont demandés par l'API d'exploration
- **THEN** l'appelant reçoit une `MinosApiException` de requête invalide, comme avant
- **AND** aucune ligne de diagnostic d'échec interne n'est écrite

### Requirement: Une indisponibilité non classée de l'API Java est tracée
Quand un appel de l'API Java échoue par une `IllegalStateException` qui n'est ni classée par la façade ni un refus attendu du service (index remplacé pendant la lecture, préparation de projection refusée), le système SHALL rendre l'indisponibilité comme avant et SHALL écrire une ligne de diagnostic d'échec interne qui nomme la classe et son origine, sans message.

#### Scenario: État illégal levé par un service
- **GIVEN** un service qui lève une `IllegalStateException` pendant un appel et un enregistreur capturé
- **WHEN** l'appel échoue
- **THEN** l'appelant reçoit une `MinosApiException` d'indisponibilité sans cause
- **AND** l'enregistreur a reçu une ligne avec la classe de l'exception et son origine, sans son message

#### Scenario: Refus attendu du service
- **GIVEN** un index sémantique remplacé pendant la lecture d'une page, ou une préparation de projection refusée
- **WHEN** l'appel échoue
- **THEN** l'appelant reçoit l'indisponibilité avec le message public du refus
- **AND** aucune ligne de diagnostic d'échec interne n'est écrite

#### Scenario: Indisponibilité classée par la façade
- **GIVEN** une opération que l'implémentation ne fournit pas et qui rend elle-même l'indisponibilité
- **WHEN** elle est appelée
- **THEN** aucune ligne de diagnostic d'échec interne n'est écrite

### Requirement: Les erreurs d'usage de chaque surface sont tenues par une table testée
Pour le MCP et l'API Java, un test SHALL énumérer les entrées invalides documentées de la surface et vérifier que chacune rend une erreur d'usage au message actionnable, et non l'erreur opaque. Une validation atteignable depuis la surface qui lèverait une erreur d'argument non explicite SHALL faire échouer ce test.

#### Scenario: Table du MCP
- **GIVEN** la table des entrées invalides des outils publiés (borne hors plage, genre de symbole inconnu, identifiant mal formé, argument inconnu) et celle de l'API Java (paramètre nul, borne hors plage, curseur invalide, document inconnu)
- **WHEN** chaque entrée est jouée (`./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=MinosMcpUsageErrorTest" "-Dsurefire.failIfNoSpecifiedTests=false"`)
- **THEN** aucune réponse ne vaut l'erreur générique d'exécution d'outil

#### Scenario: Validation oubliée
- **GIVEN** une validation de requête restée en `IllegalArgumentException` simple sur un chemin de la table
- **WHEN** le test est joué
- **THEN** il échoue en nommant l'entrée

### Requirement: Les codes de sortie de la CLI ont une seule définition
Les codes de sortie de la CLI (succès 0, erreur d'exécution 1, erreur d'usage 2, résultat partiel 3) SHALL être définis par la seule classe `CliExitCodes`. Aucune classe de commande SHALL en déclarer un alias, et aucune source de production ou de test SHALL lire un code de sortie par `FindSymbolCommand`.

#### Scenario: Aucun alias dans une commande
- **GIVEN** le dépôt après le changement
- **WHEN** on recherche `FindSymbolCommand\.(SUCCESS|EXECUTION_ERROR|USAGE_ERROR|PARTIAL_RESULT)` dans les sources Java de tous les modules et dans `docs/user/`, `docs/developer/` et `docs/architecture/` hors archives
- **THEN** la recherche ne retourne aucune ligne

#### Scenario: Valeurs inchangées
- **GIVEN** le dépôt après le changement
- **WHEN** un test de `minos-cli` lit les quatre constantes de `CliExitCodes`
- **THEN** elles valent 0, 1, 2 et 3

#### Scenario: Sorties caractérisées inchangées
- **GIVEN** le dépôt après le changement
- **WHEN** `./mvnw -B -ntp -pl minos-app -am verify` puis `git diff --exit-code minos-app/src/test/resources/characterization/` sont exécutés
- **THEN** la commande `git diff` se termine avec le code 0

### Requirement: Les codes de sortie de la surface d'exploration suivent ceux de la CLI
Chaque constante de code de sortie déclarée par `ExplorerSession` SHALL porter le nom et la valeur d'une constante de `CliExitCodes`. Un test de l'assemblage SHALL échouer quand une valeur diverge ou quand `ExplorerSession` déclare un code que `CliExitCodes` ne connaît pas.

#### Scenario: Parité au HEAD du changement
- **GIVEN** le dépôt après le changement
- **WHEN** `./mvnw -B -ntp -pl minos-app -am test "-Dtest=ExitCodeContractParityTest" "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** le test réussit pour `SUCCESS`, `EXECUTION_ERROR` et `USAGE_ERROR`

#### Scenario: Valeur divergente refusée
- **GIVEN** une table de constantes de test où `USAGE_ERROR` vaut 2 d'un côté et 64 de l'autre
- **WHEN** la comparaison du test de parité est appliquée à cette table
- **THEN** elle échoue en nommant `USAGE_ERROR` et les deux valeurs

#### Scenario: Code inconnu de la CLI refusé
- **GIVEN** une table de constantes de test où la surface déclare un code absent de la CLI
- **WHEN** la comparaison du test de parité est appliquée à cette table
- **THEN** elle échoue en nommant la constante sans équivalent

### Requirement: La CLI ne recopie pas à l'identique un résumé applicatif
`minos-cli` SHALL utiliser directement un résumé de `minos-application` quand la vue qu'elle en tirerait aurait les mêmes composantes, les mêmes types et les mêmes contrôles. La matérialisation distante et la preuve d'artefact SHALL être rendues depuis `RemoteMaterializationSummary` et `ArtifactEvidenceSummary`, sans enregistrement intermédiaire.

#### Scenario: Miroirs supprimés
- **GIVEN** le dépôt après le changement
- **WHEN** on recherche `record RemoteMaterializationView` et `record ArtifactEvidence(` dans `minos-cli/src/main`
- **THEN** la recherche ne retourne aucune ligne

#### Scenario: Sortie de la commande distante inchangée
- **GIVEN** le dépôt après le changement
- **WHEN** `./mvnw -B -ntp -pl minos-cli -am test "-Dtest=RemoteIndexCommandTest,LocalRemoteIndexOperationsIntegrationTest" "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** les sorties texte et JSON attendues par ces tests sont identiques à celles du HEAD

#### Scenario: Preuve d'artefact invalide refusée
- **GIVEN** une preuve d'artefact dont l'empreinte SHA-256 est vide
- **WHEN** le résumé applicatif est construit
- **THEN** la construction échoue en nommant le champ, comme le faisait la vue supprimée

### Requirement: Une vue conservée de la CLI couvre toutes les composantes de son résumé
Pour chaque vue de la CLI construite depuis un résumé de `minos-application`, toute composante du résumé SHALL avoir une composante dans la vue, par son nom ou par une correspondance déclarée, ou figurer dans une table d'exclusions portant une raison. Un test SHALL échouer quand une composante ajoutée au résumé n'a ni l'une ni l'autre.

#### Scenario: Parité au HEAD du changement
- **GIVEN** les couples plan, exécution, reprise, runtime de provider et indexation distante
- **WHEN** `./mvnw -B -ntp -pl minos-cli -am test "-Dtest=CliViewParityTest" "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** le test réussit pour chaque couple

#### Scenario: Composante ajoutée au résumé seulement
- **GIVEN** un couple d'enregistrements de test où le résumé porte une composante absente de la vue et des tables
- **WHEN** la comparaison du test de parité est appliquée à ce couple
- **THEN** elle échoue en nommant le résumé et la composante

#### Scenario: Exclusion sans raison
- **GIVEN** une table d'exclusions de test dont une entrée n'a pas de raison écrite
- **WHEN** la comparaison est appliquée
- **THEN** elle échoue en nommant l'entrée

#### Scenario: Exclusion périmée
- **GIVEN** une table d'exclusions de test qui nomme une composante que le résumé ne déclare plus
- **WHEN** la comparaison est appliquée
- **THEN** elle échoue en demandant de retirer l'entrée

### Requirement: Le nom d'un projet n'agit pas sur le terminal
Une sortie texte de la CLI qui affiche le nom d'un projet SHALL remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne de ce nom. Un nom sans ces caractères SHALL être affiché à l'identique. La sortie JSON SHALL garder la valeur d'origine, échappée.

#### Scenario: Séquence de contrôle dans doctor
- **GIVEN** un projet nommé `demo\u001b[31m\nverdict: READY` avec une exécution à reprendre
- **WHEN** le rendu texte de `minos doctor` est produit par `DoctorCommandResumableRunsTest`
- **THEN** la sortie ne contient ni `\u001b` ni ligne commençant par `verdict: READY` issue du nom

#### Scenario: Autres sorties texte
- **GIVEN** le même nom
- **WHEN** les tests de `minos-cli` et `minos-application` rendent en texte chaque sortie listée par le design
- **THEN** aucune ne contient de caractère de contrôle issu du nom

#### Scenario: Nom ordinaire et sortie JSON
- **GIVEN** un projet nommé `Démo projet 1`, puis le nom à séquence de contrôle
- **WHEN** les mêmes tests rendent le premier en texte et le second en JSON
- **THEN** le premier est affiché à l'identique et le second garde sa valeur d'origine échappée

### Requirement: Une valeur lue dans un dépôt n'agit pas sur le terminal
Une sortie texte de la CLI qui affiche sans guillemets une valeur lue dans un dépôt analysé ou dans son index SHALL y remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne. Une valeur sans ces caractères SHALL être affichée à l'identique. La sortie JSON SHALL garder la valeur d'origine.

#### Scenario: Chemin, branche et métadonnées
- **GIVEN** un chemin racine, une branche, une zone Git, un module, un symbole et une version de provider qui contiennent chacun une séquence d'échappement, une tabulation, un saut de ligne et une inversion bidirectionnelle
- **WHEN** les tests `RepositoryValueTextOutputTest` de `minos-cli` et de `minos-application` rendent en texte chaque sortie listée par le design
- **THEN** aucun de ces caractères issu de la valeur n'est écrit
- **AND** la valeur n'ajoute ni ligne ni colonne

#### Scenario: Chemin Windows ordinaire
- **GIVEN** le chemin racine `C:\Projets\Démo (1)\mon appli & co`
- **WHEN** les mêmes sorties sont rendues en texte
- **THEN** le chemin est affiché à l'identique, barres obliques inverses, accents et espaces compris

#### Scenario: Sortie JSON
- **GIVEN** les valeurs à séquence de contrôle
- **WHEN** les mêmes sorties sont rendues en JSON
- **THEN** elles gardent la valeur d'origine, sans `_` de remplacement

#### Scenario: Graphe partagé avec le MCP
- **GIVEN** un module dont le nom et le chemin portent ces caractères
- **WHEN** le graphe Mermaid ou DOT est rendu pour la CLI puis pour le MCP
- **THEN** celui de la CLI est neutralisé et celui du MCP est inchangé

### Requirement: Une valeur entre guillemets est échappée sans perte dans le texte
Une sortie texte de la CLI qui affiche entre guillemets une valeur lue dans un dépôt analysé ou dans son index SHALL y écrire tout caractère de contrôle, de formatage ou de séparation de ligne sous une forme échappée. La valeur d'origine SHALL rester lisible à partir de cette forme.

#### Scenario: Symbole, relation et source
- **GIVEN** un symbole, une relation, un usage et un extrait de source qui contiennent ces caractères
- **WHEN** `RepositoryValueTextOutputTest` de `minos-application` rend en texte `find-symbol`, `find-usages`, les relations, `search` et `get-source`
- **THEN** chaque caractère visé est écrit `\uXXXX`, ou sous sa forme courte (`\n`, `\t`)

#### Scenario: Caractère hors du plan de base
- **GIVEN** une source qui contient le caractère de formatage U+E0001
- **WHEN** `get-source` la rend en texte
- **THEN** il est écrit `\udb40\udc01`

#### Scenario: Valeur ordinaire
- **GIVEN** une valeur avec accents, idéogrammes et émoji simple
- **WHEN** les mêmes sorties sont rendues en texte
- **THEN** seules les barres obliques inverses et les guillemets y sont échappés

### Requirement: Une erreur du lanceur n'agit pas sur le terminal
Un message d'échec écrit par le lanceur de la CLI ou par l'amorce Docker SHALL remplacer par `_` tout caractère de formatage ou de séparation de ligne qu'il recopie, après le masquage des chemins et des secrets.

#### Scenario: Caractère de formatage dans un message d'échec
- **GIVEN** un échec dont le message recopie une valeur avec une inversion bidirectionnelle
- **WHEN** `PublicCliDiagnosticTest` rend ce message par le lanceur et par l'amorce Docker
- **THEN** le caractère est remplacé par `_`

#### Scenario: Message sensible
- **GIVEN** un échec dont le message contient un chemin absolu ou un secret
- **WHEN** le même test rend ce message
- **THEN** seul le nom de la classe de l'exception est écrit

### Requirement: Un avertissement n'agit pas sur le terminal
Un avertissement écrit sur l'erreur standard qui cite un fichier ou un répertoire illisible d'un dépôt analysé SHALL remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne de son chemin relatif.

#### Scenario: Fichier ou répertoire illisible
- **GIVEN** un fichier marqueur illisible et un répertoire ignoré illisible dont le chemin contient un caractère de contrôle
- **WHEN** `UnreadableMarkerDiscoveryTest` et `ProviderWorkspaceFilesUnreadableDirectoryTest` relèvent l'avertissement de la découverte et celui de la copie de travail
- **THEN** le caractère y est remplacé par `_`
- **AND** le reste du chemin relatif est inchangé

### Requirement: Le MCP liste les projets enregistrés sans chemin absolu
L'outil `minos_projects` SHALL rendre, pour chaque projet du registre, les clés `id`, `name`, `rootPath`, `rootAvailable`, `indexState` et `activeSnapshotId`, triées par identifiant, avec leur nombre dans `count`. `rootPath` SHALL valoir le nom du répertoire racine, jamais un chemin absolu. L'appel SHALL NOT parcourir un dépôt ni écrire dans `MINOS_HOME`.

#### Scenario: Deux projets enregistrés
- **GIVEN** un registre qui contient `demo`, indexé, de racine `T/demo`, et `vide`, jamais indexé
- **WHEN** `minos_projects` est appelé sans argument
- **THEN** la réponse est un objet JSON où `count` vaut 2 et où chaque projet porte les six clés
- **AND** `rootPath` de `demo` vaut `demo`, son `activeSnapshotId` est renseigné, et la réponse ne contient pas le chemin de `T`

#### Scenario: Registre vide
- **GIVEN** un `MINOS_HOME` sans projet enregistré
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse est un résultat d'outil, pas une erreur, où `count` vaut 0 et `projects` est une liste vide

#### Scenario: Racine disparue
- **GIVEN** un projet enregistré dont la racine n'existe plus
- **WHEN** `minos_projects` est appelé
- **THEN** le projet est rendu avec `rootAvailable` à faux
- **AND** la réponse ne contient aucun chemin absolu

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un `MINOS_HOME` peuplé que le processus ne peut pas écrire
- **WHEN** `minos_projects` est appelé
- **THEN** la liste est rendue et aucun fichier n'est créé ni modifié sous `MINOS_HOME`

#### Scenario: Dépôt non parcouru
- **GIVEN** un projet dont la racine contient un sous-répertoire illisible, qui fait échouer la découverte
- **WHEN** `minos_projects` est appelé
- **THEN** le projet est rendu avec son état d'index, comme par `minos_index_status`
- **AND** la réponse ne porte ni langage, ni système de build, ni nombre de modules

### Requirement: La liste des projets du MCP isole une entrée de registre illisible
Quand une entrée du registre est illisible, `minos_projects` SHALL rendre les projets lisibles, une ligne à l'état `UNREADABLE` pour l'entrée abîmée, et les clés `degradedCount` et `degraded`. La réponse SHALL rester un résultat d'outil et SHALL NOT contenir de chemin absolu ni de cause interne. Sans entrée illisible, ces deux clés SHALL être absentes.

#### Scenario: Une entrée abîmée parmi deux
- **GIVEN** un registre de deux projets dont le fichier d'une entrée est tronqué
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 2, le projet sain est rendu en entier, l'autre a `indexState` à `UNREADABLE`, et `degradedCount` vaut 1
- **AND** la réponse ne contient pas le chemin du fichier tronqué

#### Scenario: Registre sain
- **GIVEN** un registre dont toutes les entrées sont lisibles
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse ne contient ni `degradedCount` ni `degraded`

#### Scenario: Registre impossible à lister
- **GIVEN** un registre dont le répertoire des projets est lui-même illisible
- **WHEN** `minos_projects` est appelé
- **THEN** la réponse est une erreur d'outil qui nomme le registre illisible, sans chemin

### Requirement: La liste des projets du MCP est bornée
`minos_projects` SHALL rendre au plus 1000 projets, les premiers dans l'ordre des identifiants. Au-delà, la réponse SHALL porter `truncated` à vrai et `total` égal au nombre d'entrées du registre ; sinon `truncated` SHALL valoir faux. L'outil SHALL NOT accepter d'argument.

#### Scenario: À la borne
- **GIVEN** un registre de 1000 projets
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 1000 et `truncated` vaut faux

#### Scenario: Juste au-delà de la borne
- **GIVEN** un registre de 1001 projets
- **WHEN** `minos_projects` est appelé
- **THEN** `count` vaut 1000, `truncated` vaut vrai et `total` vaut 1001

#### Scenario: Argument refusé
- **WHEN** `minos_projects` est appelé avec l'argument `limit`
- **THEN** la réponse est l'erreur `error: unknown MCP argument: limit` et aucun projet n'est rendu

### Requirement: La description d'un outil MCP ne cite aucun jalon interne
Aucune description rendue par `tools/list` SHALL contenir un numéro de jalon, c'est-à-dire la lettre `M` ou `S` majuscule suivie de chiffres et délimitée comme un mot. Chaque outil SHALL avoir une description non vide. Les autres vocabulaires internes (noms de classes, identifiants d'audit) ne sont pas lus par cette règle.

#### Scenario: Catalogue complet
- **GIVEN** le catalogue MCP construit sur une application de test
- **WHEN** `MinosMcpToolsTest` lit la description de chaque outil
- **THEN** le nombre de descriptions lues vaut `MinosMcpTools.TOOL_COUNT` et aucune n'est vide
- **AND** aucune ne correspond au motif de jalon

#### Scenario: Jalon réintroduit
- **GIVEN** une description de test qui contient `M19 program graph`
- **WHEN** le même contrôle lui est appliqué
- **THEN** il la refuse en nommant l'outil

#### Scenario: Mot qui n'est pas un jalon
- **GIVEN** une description de test qui contient `MCP`, `Mermaid` et `SHA-256`
- **WHEN** le même contrôle lui est appliqué
- **THEN** il l'accepte

### Requirement: Un outil MCP qui exige un identifiant de symbole dit d'où il vient
La description de tout outil MCP dont le schéma publié porte la propriété `symbolId` SHALL nommer `minos_find_symbols` comme source de cet identifiant.

#### Scenario: Outils de relation, d'impact et d'observation
- **GIVEN** le catalogue MCP
- **WHEN** le test relève les outils dont le schéma publie la propriété `symbolId`
- **THEN** l'ensemble relevé n'est pas vide
- **AND** la description de chacun contient `minos_find_symbols`

#### Scenario: Outil sans identifiant de symbole
- **GIVEN** un outil dont le schéma ne publie pas `symbolId`, comme `minos_hybrid_search`
- **WHEN** le même test l'examine
- **THEN** aucune mention de `minos_find_symbols` n'est exigée de sa description

### Requirement: Les instructions du serveur MCP nomment l'outil d'entrée
Les instructions rendues par le serveur à l'initialisation SHALL nommer `minos_projects` comme premier appel, dire que tous les outils sont en lecture seule, et dire qu'une liste vide accompagnée de `limitations` n'est pas une preuve d'absence. Elles SHALL NOT contenir de chemin, de nom de projet ni de numéro de jalon.

#### Scenario: Initialisation d'une session
- **GIVEN** un serveur MCP lancé sur un `MINOS_HOME` de test
- **WHEN** `MinosMcpServerIntegrationTest` initialise une session et lit les instructions du serveur
- **THEN** elles contiennent `minos_projects`, `read-only` et `limitations`

#### Scenario: Outil d'entrée présent au catalogue
- **GIVEN** la même session
- **WHEN** le test liste les outils
- **THEN** l'outil nommé par les instructions figure dans `tools/list`

### Requirement: Un outil MCP qui désigne un symbole accepte son nom qualifié
Tout outil MCP dont le schéma publie `symbolId` SHALL publier aussi `qualifiedName` et exiger exactement un des deux. Avec un `qualifiedName` porté par un seul symbole non externe du snapshot actif, la réponse SHALL être identique à celle du même appel fait avec l'identifiant de ce symbole.

#### Scenario: Nom qualifié unique
- **GIVEN** un projet indexé où `com.example.GreetingService` désigne un seul symbole
- **WHEN** `minos_find_usages` est appelé avec ce `qualifiedName`, puis avec le `symbolId` du même symbole
- **THEN** les deux réponses sont identiques octet pour octet

#### Scenario: Les dix outils
- **GIVEN** le catalogue MCP
- **WHEN** le test relève les outils dont le schéma publie `symbolId`
- **THEN** l'ensemble n'est pas vide et chacun publie aussi `qualifiedName`
- **AND** aucun ne liste `symbolId` ni `qualifiedName` dans `required`

#### Scenario: Appel par identifiant inchangé
- **GIVEN** un appel d'avant ce changement, avec `symbolId` seul
- **WHEN** il est rejoué
- **THEN** sa réponse est identique à celle d'avant

#### Scenario: Les deux arguments
- **WHEN** un outil est appelé avec `symbolId` et `qualifiedName`
- **THEN** la réponse est une erreur d'argument qui demande exactement un des deux, et l'outil n'est pas exécuté

#### Scenario: Aucun des deux
- **WHEN** un outil est appelé sans `symbolId` ni `qualifiedName`
- **THEN** la réponse est la même erreur d'argument

### Requirement: Un nom qualifié absent ou ambigu est refusé sans exécuter l'outil
Un `qualifiedName` qui ne désigne aucun symbole non externe du snapshot actif, ou qui en désigne plusieurs, SHALL produire une erreur d'argument qui donne le nombre de symboles trouvés et nomme `minos_find_symbols`. L'erreur SHALL NOT recopier la valeur reçue, et l'opération SHALL NOT être exécutée.

#### Scenario: Nom absent
- **GIVEN** un projet indexé
- **WHEN** `minos_impact` est appelé avec un `qualifiedName` inconnu
- **THEN** l'erreur dit qu'aucun symbole ne porte ce nom et nomme `minos_find_symbols`
- **AND** elle ne contient pas la valeur reçue

#### Scenario: Surcharges
- **GIVEN** un projet où deux méthodes partagent le même nom qualifié
- **WHEN** `minos_find_callers` est appelé avec ce `qualifiedName`
- **THEN** l'erreur dit que 2 symboles portent ce nom et nomme `minos_find_symbols`
- **AND** le backend de test n'a enregistré aucune requête de relation

#### Scenario: Symbole externe seul
- **GIVEN** un nom qualifié porté seulement par un symbole externe (une dépendance)
- **WHEN** un outil est appelé avec ce `qualifiedName`
- **THEN** la réponse est l'erreur « aucun symbole »

#### Scenario: Symbole local et symbole externe
- **GIVEN** un nom qualifié porté par un symbole du projet et par un symbole externe
- **WHEN** un outil est appelé avec ce `qualifiedName`
- **THEN** le symbole du projet est résolu, ce qui prouve que le filtre des externes ne refuse pas tout

### Requirement: Le MCP rend une plage bornée d'une source du snapshot actif
L'outil `minos_source` SHALL rendre les lignes `startLine` à `endLine` du fichier `fileId` d'un projet, sous le budget `maxTokens` (256 à 32768, défaut 4000). Sans plage, il SHALL partir de la ligne 1. La réponse SHALL porter `startLine`, `endLine`, `truncated`, `estimatedTokens`, `totalFileLines` et `content`. Un contenu qui dépasse le budget SHALL être coupé et `truncated` SHALL valoir vrai. `fullFile` SHALL valoir vrai seulement quand tout le fichier est rendu.

#### Scenario: Plage demandée
- **GIVEN** un projet indexé dont le fichier `src/greeting.ts` a 14 lignes
- **WHEN** `minos_source` est appelé avec `fileId` à `src/greeting.ts`, `startLine` à 3 et `endLine` à 9
- **THEN** `content` contient exactement les lignes 3 à 9, `truncated` vaut faux et `totalFileLines` vaut 14

#### Scenario: Sans plage
- **GIVEN** le même fichier
- **WHEN** `minos_source` est appelé avec `fileId` seul
- **THEN** `startLine` vaut 1, `endLine` vaut 14 et `content` est le fichier entier

#### Scenario: Budget dépassé
- **GIVEN** un fichier indexé dont le contenu dépasse 256 tokens estimés
- **WHEN** `minos_source` est appelé avec `maxTokens` à 256
- **THEN** `estimatedTokens` vaut au plus 256, `truncated` vaut vrai et `endLine` est la dernière ligne rendue

#### Scenario: Plage invalide
- **WHEN** `minos_source` est appelé avec `startLine` à 9 et `endLine` à 3, puis avec `startLine` au-delà de la dernière ligne
- **THEN** chaque réponse est une erreur d'argument qui nomme la borne en cause
- **AND** aucun contenu de fichier n'est rendu

#### Scenario: Budget hors bornes
- **WHEN** `minos_source` est appelé avec `maxTokens` à 255, puis à 32769
- **THEN** chaque réponse est une erreur d'argument, et les valeurs 256 et 32768 sont acceptées

#### Scenario: Ligne unique plus longue que le budget
- **GIVEN** un fichier indexé d'une seule ligne, dont le contenu dépasse 256 tokens estimés
- **WHEN** `minos_source` est appelé avec `maxTokens` à 256
- **THEN** `startLine` et `endLine` valent 1, `truncated` vaut vrai et `fullFile` vaut faux
- **AND** le même fichier ramené sous le budget est rendu avec `truncated` à faux et `fullFile` à vrai

### Requirement: Le MCP ne lit que les fichiers connus du snapshot actif
`minos_source` SHALL refuser tout `fileId` qui ne porte aucun symbole dans le snapshot actif du projet, que le fichier existe ou non sous la racine. Le refus SHALL être une erreur d'argument au texte fixe, identique dans les deux cas, sans le `fileId` reçu ni chemin absolu, et SHALL NOT ouvrir le fichier. Un projet sans snapshot actif SHALL être refusé de la même façon. `minos_search_documents` suit ses propres règles d'admission et n'élargit pas celle-ci.

#### Scenario: Fichier présent mais non indexé
- **GIVEN** un projet indexé dont la racine contient un fichier `.env` qui ne porte aucun symbole
- **WHEN** `minos_source` est appelé avec `fileId` à `.env`
- **THEN** la réponse est l'erreur d'argument fixe et ne contient aucun octet du fichier
- **AND** le lecteur de sources du test n'a enregistré aucune ouverture

#### Scenario: Fichier absent
- **GIVEN** le même projet
- **WHEN** `minos_source` est appelé avec un `fileId` qui n'existe pas
- **THEN** la réponse est la même erreur, caractère pour caractère, que pour le fichier présent non indexé

#### Scenario: Chemin qui sort de la racine
- **WHEN** `minos_source` est appelé avec `fileId` à `../autre/secret.txt`, puis avec un chemin absolu
- **THEN** la réponse est la même erreur fixe et ne recopie pas la valeur reçue

#### Scenario: Autre écriture d'un fichier
- **GIVEN** le même projet, dont `src/greeting.ts` est indexé
- **WHEN** `minos_source` est appelé avec `./src/greeting.ts`, `src/../.env`, `src\greeting.ts`, `SRC/greeting.ts`, puis `src/greeting.ts::$DATA`
- **THEN** chaque réponse est la même erreur fixe
- **AND** le lecteur de sources du test n'a enregistré aucune ouverture

#### Scenario: Fichier indexé accepté
- **GIVEN** le même projet et un fichier qui porte au moins un symbole
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** son contenu est rendu, ce qui prouve que le contrôle ne refuse pas tout

#### Scenario: Lien symbolique à la place d'un fichier indexé
- **GIVEN** sous Linux, un fichier indexé remplacé après l'indexation par un lien vers un fichier extérieur à la racine
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe et ne contient aucun octet du fichier extérieur

#### Scenario: Lien symbolique vers un autre fichier du projet
- **GIVEN** un fichier indexé remplacé après l'indexation par un lien vers le fichier `.env` de la même racine
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe et ne contient aucun octet de `.env`

#### Scenario: Page trouvée par la recherche dans la documentation
- **GIVEN** un fichier `docs/guide.md` sans symbole, rendu par `minos_search_documents`
- **WHEN** `minos_source` est appelé avec son `fileId`
- **THEN** la réponse est la même erreur fixe

### Requirement: Une source rendue par le MCP déclare qu'elle vient du disque
Toute réponse réussie de `minos_source` SHALL porter la limitation `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE` et l'identifiant du snapshot actif dans `snapshotId`. L'outil SHALL NOT présenter le contenu comme celui de l'état indexé.

#### Scenario: Fichier inchangé depuis l'indexation
- **GIVEN** un fichier indexé et non modifié
- **WHEN** `minos_source` le rend
- **THEN** `limitations` contient `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE` et `snapshotId` vaut l'identifiant du snapshot actif

#### Scenario: Fichier modifié depuis l'indexation
- **GIVEN** un fichier indexé puis modifié sur le disque sans nouvelle indexation
- **WHEN** `minos_source` le rend
- **THEN** `content` est le contenu du disque et la même limitation est présente

### Requirement: Le MCP dit si les sources ont changé depuis l'indexation
L'outil `minos_snapshot_freshness` SHALL rendre `state` à `FRESH` quand l'empreinte des fichiers de l'arbre égale celle de la dernière indexation, à `STALE` sinon, avec `addedCount`, `modifiedCount`, `removedCount`, `buildDefinitionChanged`, `snapshotId` et au plus `limit` chemins relatifs dans `changedFiles` (1 à 1000, défaut 100). Sans référence d'empreinte lisible, sans snapshot actif ou sans racine disponible, `state` SHALL valoir `UNKNOWN` avec une raison.

#### Scenario: Arbre inchangé
- **GIVEN** un projet indexé dont aucun fichier n'a changé
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `FRESH`, les trois compteurs valent 0 et `changedFiles` est vide

#### Scenario: Fichier modifié
- **GIVEN** le même projet, dont un fichier source a été modifié après l'indexation
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `STALE`, `modifiedCount` vaut 1 et `changedFiles` contient le chemin relatif de ce fichier

#### Scenario: Fichier ajouté et fichier supprimé
- **GIVEN** un projet indexé auquel un fichier a été ajouté et dont un autre a été supprimé
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `addedCount` et `removedCount` valent 1 et `state` vaut `STALE`

#### Scenario: Échantillon borné
- **GIVEN** un projet indexé dont 150 fichiers ont été modifiés
- **WHEN** `minos_snapshot_freshness` est appelé sans `limit`, puis avec `limit` à 1000
- **THEN** le premier appel rend 100 chemins et `truncated` à vrai, le second 150 chemins et `truncated` à faux
- **AND** `modifiedCount` vaut 150 dans les deux cas

#### Scenario: Référence absente
- **GIVEN** un projet dont le snapshot actif n'a pas de référence d'empreinte
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** `state` vaut `UNKNOWN` et `reason` vaut `NO_FINGERPRINT_BASELINE`, sans compteur

#### Scenario: Aucun chemin absolu
- **GIVEN** un projet dont la racine est connue du test
- **WHEN** `minos_snapshot_freshness` rend des fichiers modifiés
- **THEN** aucun chemin rendu n'est absolu et la réponse ne contient pas le chemin de la racine

#### Scenario: Liste coupée au maximum de l'outil
- **GIVEN** un projet indexé auquel 1000 fichiers ont été ajoutés, puis un de plus
- **WHEN** la fraîcheur est lue dans chaque état avec `limit` à 1000
- **THEN** le premier état rend 1000 chemins et `truncated` à faux
- **AND** le second rend 1000 chemins, `addedCount` à 1001 et `truncated` à vrai

#### Scenario: Empreinte de build différente sans fichier changé
- **GIVEN** une référence dont les fichiers sont ceux de l'arbre, mais dont l'empreinte de build a été calculée par une autre version de MINOS
- **WHEN** la fraîcheur est lue
- **THEN** `state` vaut `FRESH` et `buildDefinitionChanged` vaut faux

### Requirement: La lecture de fraîcheur n'écrit rien et n'interroge aucun provider
`minos_snapshot_freshness` SHALL NOT écrire dans `MINOS_HOME`, prendre un bail d'indexation, négocier un provider, inspecter un runtime ni lancer de processus. Il SHALL répondre pendant une indexation, avec l'état du snapshot actif.

#### Scenario: Répertoire de données en lecture seule
- **GIVEN** un `MINOS_HOME` peuplé que le processus ne peut pas écrire
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** l'état est rendu et aucun fichier n'est créé ni modifié sous `MINOS_HOME`

#### Scenario: Aucun provider sollicité
- **GIVEN** une application de test dont le registre d'indexeurs compte ses négociations et ses inspections de runtime
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** les deux compteurs valent 0
- **AND** le même appel a bien lu l'empreinte de référence, ce qui prouve qu'il a travaillé

#### Scenario: Indexation en cours
- **GIVEN** un projet dont une indexation tient le bail
- **WHEN** `minos_snapshot_freshness` est appelé
- **THEN** il répond sans attendre le bail

### Requirement: Une fraîcheur réutilisée est déclarée
Le résultat d'une lecture de fraîcheur SHALL être réutilisé pour le même projet et le même snapshot pendant au plus 5 secondes, sans relire l'arbre. Toute réponse SHALL porter la limitation `FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO`.

#### Scenario: Deux appels dans le délai
- **GIVEN** un service de fraîcheur dont l'horloge et le compteur de lectures de l'arbre sont ceux du test
- **WHEN** l'outil est appelé deux fois à moins de 5 secondes d'écart
- **THEN** l'arbre est lu une fois et les deux réponses sont identiques

#### Scenario: Appel après le délai
- **GIVEN** le même service, et un fichier modifié entre les deux appels
- **WHEN** le second appel survient plus de 5 secondes après le premier
- **THEN** l'arbre est relu et le second appel rend `STALE`

#### Scenario: Nouveau snapshot dans le délai
- **GIVEN** un résultat mémorisé pour un snapshot
- **WHEN** une indexation publie un autre snapshot puis l'outil est rappelé dans le délai
- **THEN** le résultat mémorisé n'est pas réutilisé

### Requirement: doctor rend son diagnostic quand le stockage ne s'ouvre pas
Quand le stockage ne s'ouvre pas, `minos doctor` SHALL rendre son rapport avec une section `storage` à l'état `UNAVAILABLE` et le code de la cause, nommer dans `notInspected` les sections qui lisent le stockage (rendues vides, type inchangé), rendre le verdict `ACTION_REQUIRED` et sortir avec le code 1. Il SHALL NOT sortir sur la ligne `MINOS bootstrap failed`. Quand le stockage s'ouvre, la section SHALL valoir `AVAILABLE`.

#### Scenario: PostgreSQL injoignable, sortie texte
- **GIVEN** un `MINOS_HOME` configuré pour un PostgreSQL au port 1 de la boucle locale
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie standard contient `storage: UNAVAILABLE (POSTGRES_UNREACHABLE)` et `verdict: ACTION_REQUIRED`, et le code de sortie vaut 1
- **AND** la sortie d'erreur ne contient pas `MINOS bootstrap failed`

#### Scenario: PostgreSQL injoignable, sortie JSON
- **GIVEN** la même configuration
- **WHEN** `minos doctor --format json` est exécuté
- **THEN** la sortie est un objet JSON où `storage.state` vaut `UNAVAILABLE`, `storage.cause` vaut `POSTGRES_UNREACHABLE`, `providers` est une liste vide et `notInspected` contient `providers`

#### Scenario: Sections indépendantes du stockage toujours rendues
- **GIVEN** la même configuration
- **WHEN** `minos doctor` est exécuté
- **THEN** les lignes `command[…]` et la section `workerSandbox` sont rendues comme lorsque le stockage s'ouvre

#### Scenario: Stockage disponible
- **GIVEN** un `MINOS_HOME` en stockage local
- **WHEN** `minos doctor --format json` est exécuté
- **THEN** `storage.state` vaut `AVAILABLE`, ni `storage.cause` ni `notInspected` ne sont rendues et les autres sections sont inchangées

#### Scenario: Aucune fuite
- **GIVEN** un PostgreSQL injoignable dont l'URL contient un nom d'hôte et dont le mot de passe est connu du test
- **WHEN** `minos doctor` est exécuté dans les deux formats
- **THEN** aucune sortie ne contient ce nom d'hôte ni ce mot de passe
- **AND** ni la section `storage` ni les sections non inspectées ne contiennent un chemin absolu

#### Scenario: Échec d'ouverture sans code
- **GIVEN** un stockage dont l'ouverture échoue pour une cause sans code
- **WHEN** `minos doctor` est exécuté
- **THEN** la cause rendue vaut `STORAGE_OPEN_FAILED` et la sortie d'erreur porte le message public de l'échec

### Requirement: Un échec d'amorçage du stockage renvoie à doctor
Une commande de la CLI autre que `doctor` dont l'ouverture du stockage échoue SHALL garder le code de sortie 1 et la ligne `error: MINOS bootstrap failed:`, suivie du message public de l'échec, de son code de cause quand il en porte un, et de la mention `run \`minos doctor\``. La sortie standard SHALL rester vide.

#### Scenario: Commande de lecture sur un PostgreSQL injoignable
- **GIVEN** un `MINOS_HOME` configuré pour un PostgreSQL au port 1 de la boucle locale
- **WHEN** `minos project list` est exécuté
- **THEN** la sortie d'erreur contient `MINOS bootstrap failed`, `POSTGRES_UNREACHABLE` et `minos doctor`, le code vaut 1 et la sortie standard est vide

#### Scenario: Échec sans code de cause
- **GIVEN** un `MINOS_HOME` dont l'ouverture échoue pour une cause sans code, comme une configuration invalide
- **WHEN** `minos project list` est exécuté
- **THEN** la ligne garde le message public d'avant ce changement, suivi de la mention de `minos doctor`

#### Scenario: Aide et erreur d'usage inchangées
- **GIVEN** la même configuration injoignable
- **WHEN** `minos project list --help`, puis `minos project list --inconnu` sont exécutés
- **THEN** l'aide est rendue avec le code 0 et l'erreur d'usage avec le code 2, sans ouverture du stockage

### Requirement: La mémoire d'une lecture de source suit sa taille et non son nombre de lignes
La lecture d'un extrait ou d'une plage d'une source SHALL NOT créer d'objet par ligne du fichier. Tout fichier admis par la limite de taille SHALL être lu, quel que soit son nombre de lignes. Les numéros de ligne, le contenu, `truncated` et les totaux rendus SHALL rester ceux d'une lecture ligne à ligne, pour les fins de ligne `\n`, `\r\n` et `\r`.

#### Scenario: Fichier à la taille maximale fait de lignes courtes
- **GIVEN** un fichier de 16 Mio fait de lignes très courtes, et une JVM fille dont le tas ne suffirait pas à un objet par ligne
- **WHEN** une plage de sa fin est lue dans cette JVM
- **THEN** la plage est rendue avec ses numéros de ligne et le total exact de lignes

#### Scenario: Fichier au-delà de la taille maximale
- **GIVEN** un fichier de 16 Mio plus un octet
- **WHEN** une plage est lue
- **THEN** la lecture est refusée comme avant ce changement

#### Scenario: Fins de ligne et cas limites
- **GIVEN** un même texte écrit avec `\n`, `\r\n`, `\r`, puis un mélange des trois, avec et sans fin de ligne finale, ainsi qu'un fichier vide et un fichier d'une seule fin de ligne
- **WHEN** chaque plage et chaque extrait possible est lu
- **THEN** le résultat est égal à celui d'une lecture de référence par `BufferedReader.readLine`, champ par champ

#### Scenario: Caractères hors ASCII et séquences invalides
- **GIVEN** un fichier qui contient des caractères de deux, trois et quatre octets et une séquence UTF-8 invalide
- **WHEN** un extrait est lu
- **THEN** le contenu, `estimatedTokens` et `totalFileTokens` sont ceux de la lecture de référence

### Requirement: Un refus de configuration PostgreSQL reste lisible en sortie publique
Un refus de la configuration PostgreSQL SHALL atteindre `minos doctor` et la ligne d'échec des autres commandes sous un code de cause ou un texte qui nomme le réglage en cause ou la règle non respectée, et SHALL NOT s'y réduire au nom d'une classe d'exception. Il SHALL NOT contenir la valeur du mot de passe, le chemin du fichier qui le porte ni l'URL. Le nom d'un paramètre d'URL refusé SHALL être retenu, sans masquer le reste, s'il ressemble à un secret ou n'est pas un nom simple suivi de `=`.

#### Scenario: Fichier de mot de passe absent, par doctor
- **GIVEN** un `MINOS_HOME` configuré pour PostgreSQL dont le fichier de mot de passe désigné n'existe pas
- **WHEN** `minos doctor` est exécuté en texte, puis en JSON
- **THEN** la cause rendue vaut `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`, le verdict `ACTION_REQUIRED` et le code de sortie 1
- **AND** aucune sortie ne contient `IOException`, ni le chemin de ce fichier

#### Scenario: Autre commande
- **GIVEN** la même configuration, puis une configuration sans aucun mot de passe
- **WHEN** `minos project list` est exécuté sur chacune
- **THEN** la sortie d'erreur contient `MINOS bootstrap failed` et respectivement `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` et `POSTGRES_CREDENTIAL_MISSING`, et la sortie standard est vide

#### Scenario: URL sans le préfixe attendu
- **GIVEN** une URL PostgreSQL qui commence par `postgresql://`
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie d'erreur nomme `MINOS_POSTGRES_URL` et le défaut de préfixe, sans recopier l'URL

#### Scenario: Serveur externe sans vérification TLS
- **GIVEN** une URL PostgreSQL qui désigne un serveur externe sans `sslmode=verify-full`
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie d'erreur contient `sslmode=verify-full` et ne contient ni l'URL ni le nom du serveur

#### Scenario: Paramètre d'URL au nom sensible
- **GIVEN** une URL PostgreSQL qui porte un paramètre `password`, puis une autre qui porte le paramètre `inconnu`
- **WHEN** `minos doctor` est exécuté sur chacune
- **THEN** la sortie d'erreur nomme `MINOS_POSTGRES_URL` et un paramètre refusé dans les deux cas
- **AND** elle ne donne ni le nom ni la valeur du premier, et donne le nom du second

#### Scenario: Paramètre d'URL sans la forme d'un nom
- **GIVEN** des URL PostgreSQL dont la requête porte un segment sans `=`, puis un nom qui contient `%`, `-` ou `.`, ou qui commence par un chiffre
- **WHEN** la politique d'URL les examine
- **THEN** chaque refus nomme `MINOS_POSTGRES_URL` et un paramètre refusé, et porte `(name withheld)` à la place du segment

### Requirement: Chaque réglage de configuration lu par MINOS est documenté
`docs/user/configuration.md` SHALL nommer chaque propriété `minos.*` et chaque variable `MINOS_*` déclarée dans le code principal du reactor, sauf une liste fermée de noms internes, chacun avec sa raison. Le nom de fichier `minos.properties` n'est pas un réglage. La page SHALL NOT nommer un réglage que le code ne déclare pas. `product-facts.py --check` SHALL échouer sinon, en nommant le réglage, et sur une exception devenue inutile.

#### Scenario: Réglage non documenté
- **GIVEN** l'auto-test du générateur, avec une source Java qui déclare `minos.exemple.delai` et `MINOS_EXEMPLE_DELAI`, absents de la page et de la liste fermée
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** les deux noms sont refusés, chacun avec le fichier qui le déclare

#### Scenario: Propriété écrite hors d'une constante
- **GIVEN** le même auto-test, avec une source qui passe `"minos.passe"` à une méthode, sans constante
- **WHEN** l'auto-test est exécuté
- **THEN** `minos.passe` est refusé, avec le fichier qui le déclare
- **AND** le littéral `"minos.properties"` n'est pas lu comme un réglage

#### Scenario: Jeton déclaré dans un ensemble
- **GIVEN** le même auto-test, avec une source qui déclare `Set.of("MINOS_EXEMPLE_TOKEN", "EXEMPLE_TOKEN")`
- **WHEN** l'auto-test est exécuté
- **THEN** `MINOS_EXEMPLE_TOKEN` est refusé s'il n'est pas documenté, et accepté s'il l'est
- **AND** un littéral `"MINOS_EXEMPLE_REFUSED"`, code de diagnostic, n'est pas lu comme un réglage

#### Scenario: Famille de variables
- **GIVEN** le même auto-test, avec une page qui écrit `MINOS_TEAM_KEY_<…>` et `MINOS_REMOTE_TOKEN_<…>`, et des sources qui déclarent `MINOS_TEAM_KEY_` et `MINOS_REMOTE_TOKEN`
- **WHEN** l'auto-test est exécuté
- **THEN** les deux écritures sont acceptées, et `MINOS_INCONNU_<…>` est refusé

#### Scenario: Réglage documenté que le code ne déclare plus
- **GIVEN** le même auto-test, avec une page qui nomme `MINOS_ANCIEN`, absent des sources
- **WHEN** l'auto-test est exécuté
- **THEN** le nom est refusé, message nommant la page

#### Scenario: Exception inutile
- **GIVEN** le même auto-test, avec une exception dont le nom n'est plus déclaré, puis une exception aussi documentée
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Page absente ou relevé vide
- **GIVEN** le même auto-test, sans la page, puis avec des sources où le relevé ne trouve aucun nom
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, jamais accepté par défaut

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt avec `docs/user/configuration.md`
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: La documentation dit d'où chaque réglage est lu
Pour chaque réglage, `docs/user/configuration.md` SHALL donner la propriété JVM et la variable d'environnement quand elles existent, dire si `config/minos.properties` est lu, le défaut et les valeurs admises. Elle SHALL écrire l'ordre propriété, variable, fichier. Pour un secret, elle SHALL recommander le fichier et nommer les cas refusés. Ce contenu est vérifié par relecture contre le code.

#### Scenario: Réglage que le fichier ne porte pas
- **GIVEN** `minos.storage.viewHeapPercent`, lu dans une propriété JVM ou une variable, jamais dans le fichier
- **WHEN** un exploitant lit sa ligne
- **THEN** elle dit que `config/minos.properties` n'est pas lu, le défaut 50 et la plage 10 à 80

#### Scenario: Mot de passe PostgreSQL
- **GIVEN** un exploitant qui configure un PostgreSQL externe à la main
- **WHEN** il lit la section PostgreSQL
- **THEN** il y trouve l'URL, l'utilisateur, le fichier de mot de passe et sa limite de 64 Kio, l'interdiction d'identifiants dans l'URL et l'exigence `sslmode=verify-full` hors bouclage

#### Scenario: Page trouvée depuis le guide
- **GIVEN** `docs/user/README.md` et `docs/user/troubleshooting.md`
- **WHEN** un exploitant cherche comment configurer MINOS
- **THEN** les deux renvoient à `docs/user/configuration.md`

### Requirement: L'aide générale nomme chaque commande publique acceptée
`minos --help` SHALL porter une ligne pour chaque commande publique que la CLI accepte, y compris celles que le lanceur traite avant la table des commandes et la projection sémantique. Un nom contenu dans un autre nom ou dans une description SHALL NOT compter comme sa ligne. Une commande interne SHALL NOT y figurer.

#### Scenario: Commandes traitées par le lanceur
- **GIVEN** une installation de MINOS
- **WHEN** `minos --help` est exécuté
- **THEN** la sortie porte une ligne `mcp`, une ligne `explorer serve` et une ligne `semantic projection`, et le code est 0
- **AND** `MINOS_HOME` n'est pas ouvert

#### Scenario: Commande acceptée sans ligne propre
- **GIVEN** une aide de test où la ligne `index` est retirée alors que `index-status` reste
- **WHEN** la vérification de l'aide lit cette copie
- **THEN** elle nomme `index` comme commande absente

#### Scenario: Ligne sans commande
- **GIVEN** une aide de test qui annonce une commande que la CLI n'accepte pas
- **WHEN** la même vérification lit cette copie
- **THEN** elle nomme cette ligne

#### Scenario: Commande interne
- **GIVEN** la commande interne du worker WSL2, acceptée par le lanceur
- **WHEN** `minos --help` est exécuté
- **THEN** la sortie ne la nomme pas

### Requirement: minos compare rend les différences entre un snapshot conservé et l'actif
`minos compare <projet>` SHALL comparer le snapshot nommé par `--from`, ou à défaut l'historique le plus récent, au snapshot actif. Il SHALL rendre les deux identifiants, le nombre de symboles ajoutés, retirés, changés de fichier et à signature changée, et leur liste coupée à `--limit`, sans couper les nombres. Des différences SHALL NOT changer le code de sortie, qui vaut 0.

#### Scenario: Différences entre deux indexations
- **GIVEN** un projet réindexé après l'ajout d'une méthode, le retrait d'une classe et le changement des paramètres d'une autre méthode
- **WHEN** `minos compare <projet> --format json` est exécuté
- **THEN** la méthode ajoutée, la classe retirée et la signature changée figurent chacune dans leur liste, et la commande sort avec le code 0

#### Scenario: Symbole déplacé dans un autre fichier
- **GIVEN** une classe au même nom qualifié et à la même signature, dont le fichier a changé
- **WHEN** la comparaison est exécutée
- **THEN** elle figure parmi les symboles changés de fichier, avec les deux chemins relatifs, et ni parmi les ajoutés ni parmi les retirés

#### Scenario: Liste coupée
- **GIVEN** une comparaison de trois symboles ajoutés
- **WHEN** elle est exécutée avec `--limit 2`
- **THEN** deux entrées sont listées, le nombre d'ajouts vaut 3 et `truncated` vaut vrai

#### Scenario: Limite hors bornes
- **WHEN** `minos compare <projet> --limit 0` est exécuté
- **THEN** la commande sort avec le code 2, avant toute ouverture de `MINOS_HOME`

### Requirement: Un symbole déplacé de ligne n'est pas une différence
La comparaison SHALL apparier les symboles du projet par genre, nom qualifié, signature, fichier et nom, jamais par leur identifiant ni par leur position. Une clé portée par un nombre différent de symboles dans les deux snapshots SHALL être comptée comme ambiguë et SHALL NOT être appariée ni rendue comme ajout ou retrait.

#### Scenario: Toutes les lignes décalées
- **GIVEN** deux snapshots du même projet TypeScript, dont les positions du second sont toutes décalées d'une ligne et dont les identifiants de symbole diffèrent
- **WHEN** ils sont comparés
- **THEN** aucun symbole n'est ajouté, retiré, changé de fichier ni à signature changée
- **AND** le nombre de symboles comparés est supérieur à zéro

#### Scenario: Doublons en nombre différent
- **GIVEN** une clé portée par deux symboles dans le premier snapshot et par trois dans le second
- **WHEN** ils sont comparés
- **THEN** cette clé est comptée parmi les ambiguës et ne figure dans aucune liste de différences

### Requirement: Une comparaison de snapshots déclare ce qu'elle ne peut pas dire
Le rapport SHALL porter des limitations : corps modifié non détecté et relations non comparées, toujours ; symboles sans nom qualifié écartés, clés ambiguës, indexeur ou version différents, empreinte de fichiers absente, quand le cas se présente. Les symboles écartés SHALL être comptés. Sans les deux empreintes, la liste des fichiers changés SHALL être déclarée indisponible, jamais vide.

#### Scenario: Corps de méthode modifié
- **GIVEN** deux indexations autonomes entre lesquelles seul le corps d'une méthode a changé
- **WHEN** elles sont comparées
- **THEN** aucun symbole ne diffère, le fichier figure parmi les modifiés et les limitations disent que le corps n'est pas comparé

#### Scenario: Snapshot importé sans empreinte
- **GIVEN** un snapshot historique publié par `minos import-scip`, sans empreinte de fichiers
- **WHEN** il est comparé à l'actif
- **THEN** la partie des fichiers est rendue indisponible avec sa raison et la comparaison des symboles est rendue

#### Scenario: Variables locales
- **GIVEN** un snapshot qui contient des variables locales sans nom qualifié
- **WHEN** il est comparé
- **THEN** elles sont comptées comme non comparables et n'apparaissent dans aucune liste

### Requirement: Un snapshot qui n'est pas conservé est refusé explicitement
`minos compare` SHALL sortir avec le code 1 quand le snapshot demandé n'est pas conservé, a disparu pendant la lecture, est l'actif lui-même, ou quand aucun historique n'existe. Le message SHALL nommer la raison et les identifiants conservés, sans chemin absolu, et SHALL NOT rendre de comparaison partielle.

#### Scenario: Identifiant inconnu
- **GIVEN** un projet dont les snapshots conservés sont `s2` et `s3`
- **WHEN** `minos compare <projet> --from s1` est exécuté
- **THEN** la commande sort avec le code 1 et son message nomme `s2` et `s3`
- **AND** la sortie standard est vide

#### Scenario: Projet indexé une seule fois
- **GIVEN** un projet qui n'a que son snapshot actif
- **WHEN** `minos compare <projet>` est exécuté
- **THEN** la commande sort avec le code 1 et dit qu'aucun snapshot antérieur n'est conservé

#### Scenario: Snapshot effacé par la rétention pendant la lecture
- **GIVEN** un snapshot historique présent dans la liste puis effacé avant sa lecture
- **WHEN** la comparaison le lit
- **THEN** la commande sort avec le code 1 et le refus dit que le snapshot n'est plus conservé

### Requirement: Une recherche dans la documentation et la configuration est offerte sur demande
Le MCP SHALL offrir l'outil en lecture seule `minos_search_documents`, avec les arguments obligatoires `project`, `query` et `scope`, et `limit` de 1 à 100, 10 par défaut. La CLI SHALL offrir `minos ide document-search`, et l'API Java une interface distincte. Les trois SHALL rendre les mêmes résultats. Aucun autre outil ni aucune autre recherche SHALL rendre de contenu de cette portée.

#### Scenario: Mêmes résultats sur trois surfaces
- **GIVEN** un projet dont `docs/guide.md` répond à une requête
- **WHEN** la requête est faite au MCP, à la CLI et à l'API Java avec la portée `documentation`
- **THEN** les fichiers, les lignes, les scores et les limitations sont identiques

#### Scenario: Portée absente ou inconnue
- **GIVEN** un projet enregistré
- **WHEN** l'outil est appelé sans `scope`, puis avec `scope` à `all`
- **THEN** chaque appel est refusé comme erreur d'argument, avec les deux valeurs admises, sans lecture de fichier

#### Scenario: Recherche de code inchangée
- **GIVEN** un projet dont seule la page `docs/guide.md` contient un mot
- **WHEN** ce mot est cherché par `minos_search_code`, `minos_hybrid_search` et `minos_hybrid_context`
- **THEN** aucun résultat ne porte `docs/guide.md`

#### Scenario: Aucune écriture
- **GIVEN** un répertoire de données que le serveur ne peut pas écrire
- **WHEN** `minos_search_documents` est appelé
- **THEN** il répond, et aucun fichier n'est créé dans le projet ni dans ce répertoire

### Requirement: Le lancement du MCP choisit les outils exposés
`minos mcp` SHALL accepter l'option `--tools` avec la valeur `all` ou `core`, sans tenir compte de la casse. Avec `core`, le serveur SHALL publier exactement la liste réduite documentée, et un appel à un outil hors de cette liste SHALL être refusé comme un outil inconnu. Un outil publié par les deux choix SHALL avoir le même schéma, la même description et la même réponse. Le choix SHALL valoir pour toute la session.

#### Scenario: Catalogue réduit
- **GIVEN** un serveur lancé par `minos mcp --tools core` sur un `MINOS_HOME` de test
- **WHEN** un client liste les outils
- **THEN** il reçoit les quinze outils documentés de `core`, dont `minos_projects`, chacun identique à son entrée du catalogue complet
- **AND** `--tools CORE` donne la même liste

#### Scenario: Outil non exposé
- **GIVEN** la même session
- **WHEN** le client appelle `minos_team_audit`
- **THEN** l'appel est refusé comme outil inconnu et le backend n'est pas interrogé
- **AND** un appel à `minos_projects` dans la même session réussit

#### Scenario: Backend Docker
- **GIVEN** le backend Docker et un conteneur qui déclare prendre en charge le choix
- **WHEN** `minos mcp --tools core` est lancé
- **THEN** le choix est transmis au serveur du conteneur, qui publie la même liste réduite

### Requirement: Sans choix, le catalogue MCP complet est inchangé
Sans l'option `--tools`, `minos mcp` et le serveur du conteneur SHALL publier le catalogue complet, identique à celui de `--tools all`. Un client déjà configuré avec le seul argument `mcp` SHALL NOT voir de différence.

#### Scenario: Lancement sans option
- **GIVEN** le golden du catalogue MCP complet
- **WHEN** le serveur est lancé par `minos mcp`, puis par `minos mcp --tools all`
- **THEN** les deux listes sont égales au golden

### Requirement: Un choix d'outils MCP inconnu est refusé avant toute ouverture
Une valeur inconnue, absente ou répétée de `--tools`, ou un autre argument de `minos mcp`, SHALL faire sortir la commande avec le code 2, avant toute ouverture de `MINOS_HOME` et tout lancement de Docker. Le message SHALL être écrit sur la sortie d'erreur et nommer les valeurs admises. La sortie standard SHALL rester vide.

#### Scenario: Valeur inconnue
- **GIVEN** un `MINOS_HOME` qui n'existe pas
- **WHEN** `minos mcp --tools minimal` est exécuté
- **THEN** la commande sort avec le code 2, nomme `all` et `core` sur la sortie d'erreur et laisse la sortie standard vide
- **AND** `MINOS_HOME` n'est pas créé

#### Scenario: Serveur lancé directement
- **GIVEN** le point d'entrée du serveur utilisé dans le conteneur
- **WHEN** il reçoit une valeur inconnue
- **THEN** il sort avec le code 2 sans écrire sur la sortie standard

### Requirement: Un catalogue MCP réduit contient tout outil que ses textes nomment
Tout outil nommé par une description, un schéma ou un message d'erreur d'un outil de `core`, ou par les instructions du serveur, SHALL figurer dans `core`. Un ajout qui rompt cette règle SHALL faire échouer un test.

#### Scenario: Descriptions et schémas
- **GIVEN** le catalogue `core`
- **WHEN** le test relève chaque nom d'outil cité dans les descriptions, les schémas et les instructions
- **THEN** au moins un nom est relevé et chacun figure dans la liste réduite

#### Scenario: Symbole introuvable
- **GIVEN** une session `core`
- **WHEN** un outil est appelé avec un nom qualifié absent
- **THEN** le message renvoie à `minos_find_symbols`, qui figure dans la liste réduite

### Requirement: Un conteneur qui ignore le choix d'outils MCP est refusé
Avec le backend Docker et `--tools core`, MINOS SHALL vérifier que le conteneur déclare prendre en charge ce choix. Sinon il SHALL refuser de lancer la session, avec le code 1 et un message qui dit de recréer le conteneur, et SHALL NOT publier le catalogue complet à la place. Sans l'option, ou avec `all`, un conteneur ancien SHALL rester utilisable.

#### Scenario: Conteneur ancien avec core
- **GIVEN** un conteneur en marche dont l'image ne déclare pas le choix d'outils
- **WHEN** `minos mcp --tools core` est lancé
- **THEN** la commande sort avec le code 1, son message dit de recréer le conteneur et aucune session n'est ouverte

#### Scenario: Conteneur ancien sans option
- **GIVEN** le même conteneur
- **WHEN** `minos mcp` est lancé
- **THEN** la session s'ouvre comme avant ce changement

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [surfaces-publiques](../../../docs/architecture/diagrams/capacites/surfaces-publiques.md)
