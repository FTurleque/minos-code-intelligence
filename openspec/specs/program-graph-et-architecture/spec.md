# program-graph-et-architecture Specification

## Purpose
Garantit que l'architecture factuelle et les requêtes de relations (appelants, appelés, dépendances)
disent quelles relations le snapshot ne contient pas, au lieu de présenter une liste vide ou un
graphe clairsemé comme une information complète, et que le filtre par module des symboles est fiable.

## Requirements

### Requirement: L'architecture déclare les références par occurrence non agrégées
Le graphe de dépendances d'architecture MUST porter une liste de limitations. Quand le snapshot contient au moins une occurrence résolue qui n'est pas une définition, cette liste MUST contenir `OCCURRENCE_REFERENCES_NOT_PROJECTED`, car le graphe n'agrège que les dépendances persistées. La liste MUST rester vide quand aucune telle occurrence n'existe.

#### Scenario: Architecture d'un snapshot avec références par occurrence
- **WHEN** l'architecture est calculée sur un snapshot contenant des occurrences résolues non définitionnelles
- **THEN** la sortie JSON de l'architecture contient une clé `limitations` avec `OCCURRENCE_REFERENCES_NOT_PROJECTED`
- **AND** la sortie texte contient une ligne `limitations`
- **AND** la vue d'architecture composée, le DTO de l'API Java et la sortie MCP portent la même information

#### Scenario: Formats de graphe
- **WHEN** le graphe d'architecture est rendu en Mermaid ou en DOT sur un tel snapshot
- **THEN** le rendu contient un commentaire déclarant la limitation
- **AND** le rendu reste un document Mermaid ou DOT valide

#### Scenario: Snapshot sans référence par occurrence
- **WHEN** l'architecture est calculée sur un snapshot sans occurrence résolue non définitionnelle
- **THEN** la liste des limitations est vide
- **AND** aucune limitation n'est affichée

#### Scenario: Compteurs inchangés
- **WHEN** la limitation est déclarée
- **THEN** les compteurs de dépendances (total, inter-modules, intra-module, non attribuées) et les arêtes de modules sont identiques à ceux calculés avant le changement

### Requirement: Le message de preuve d'architecture énonce sa couverture
Le message de preuve du graphe de dépendances d'architecture MUST indiquer que le graphe agrège uniquement les relations de dépendance persistées, et qu'il n'inclut pas les références exprimées seulement par des occurrences.

#### Scenario: Message de preuve
- **WHEN** le graphe de dépendances d'architecture est produit
- **THEN** son message de preuve mentionne les dépendances persistées comme seule source agrégée
- **AND** il mentionne l'exclusion des références par occurrence

### Requirement: Les requêtes d'appelants et d'appelés déclarent l'absence de relations d'appel
Quand le snapshot ne contient aucune relation d'appel, la réponse d'une requête d'appelants ou d'appelés MUST déclarer `CALL_RELATIONS_NOT_PRODUCED` en plus de sa liste vide, sur la CLI (JSON et texte) et sur MCP. Quand le snapshot contient au moins une relation d'appel, la réponse MUST NOT porter cette limitation.

#### Scenario: Snapshot SCIP sans relation d'appel
- **WHEN** les appelants d'un symbole sont demandés sur un snapshot qui ne contient aucune relation d'appel
- **THEN** la liste de relations est vide
- **AND** la réponse contient `CALL_RELATIONS_NOT_PRODUCED`

#### Scenario: Appelés
- **WHEN** les appelés d'un symbole sont demandés sur ce même snapshot
- **THEN** la réponse contient la même limitation

#### Scenario: Snapshot contenant des relations d'appel
- **WHEN** les appelants sont demandés sur un snapshot contenant au moins une relation d'appel
- **THEN** la réponse ne contient pas `CALL_RELATIONS_NOT_PRODUCED`

#### Scenario: Contrat de réponse additif
- **WHEN** une requête d'appelants ou d'appelés réussit
- **THEN** les clés `count` et `relationships` existantes sont inchangées et dans le même ordre
- **AND** la clé `limitations` n'est ajoutée qu'après elles

### Requirement: Les requêtes de dépendances déclarent les références par occurrence non projetées
La réponse d'une requête de dépendances ou de dépendants MUST déclarer `OCCURRENCE_REFERENCES_NOT_PROJECTED` quand le snapshot contient au moins une occurrence résolue non définitionnelle. Les requêtes d'implémentations et de tests liés MUST NOT recevoir cette limitation.

#### Scenario: Dépendants sur snapshot avec références par occurrence
- **WHEN** les dépendants d'un symbole sont demandés sur un snapshot contenant des occurrences résolues non définitionnelles
- **THEN** la réponse contient `OCCURRENCE_REFERENCES_NOT_PROJECTED`

#### Scenario: Implémentations
- **WHEN** les implémentations d'un symbole sont demandées sur le même snapshot
- **THEN** la réponse ne contient aucune limitation ajoutée par ce changement

### Requirement: Le filtre par module refuse explicitement un snapshot sans module
Quand une recherche de symboles est filtrée par module et que le snapshot actif ne contient aucun symbole portant un identifiant de module, la recherche MUST échouer avec un message explicite indiquant que le snapshot ne porte pas d'information de module, au lieu de renvoyer une liste vide. Le message MUST NOT contenir de chemin absolu ni de fragment de fichier.

#### Scenario: Filtre sur snapshot sans module
- **WHEN** `find-symbol` est exécuté avec `--module` sur un snapshot dont aucun symbole n'a de module
- **THEN** la commande échoue avec un message explicite sur l'absence d'information de module
- **AND** la même recherche par l'API MCP échoue de la même façon

#### Scenario: Recherche sans filtre de module
- **WHEN** la même recherche est exécutée sans `--module` sur le même snapshot
- **THEN** elle réussit comme avant

#### Scenario: Module inconnu sur snapshot renseigné
- **WHEN** `--module` désigne un module inexistant sur un snapshot dont des symboles portent un module
- **THEN** la liste de résultats est vide et la commande réussit

### Requirement: L'indexation autonome renseigne le module de chaque symbole local
Après une indexation autonome, chaque symbole local MUST porter l'identifiant du module découvert qui contient son fichier, selon la règle d'attribution utilisée par l'architecture, y compris quand un seul passage de l'indexeur couvre plusieurs modules. Un symbole externe ou sans module correspondant MUST rester sans module.

#### Scenario: Projet à deux modules indexé en un seul passage
- **WHEN** un projet de deux modules, couvert par un seul passage d'indexeur à sa racine, est indexé par le chemin autonome
- **THEN** une recherche filtrée par l'identifiant du premier module ne renvoie que ses symboles
- **AND** une recherche filtrée par l'identifiant du second module ne renvoie que les siens

#### Scenario: Identifiant cohérent avec l'architecture
- **WHEN** l'identifiant d'un module est lu dans la sortie d'architecture puis utilisé comme valeur de `--module`
- **THEN** la recherche renvoie les symboles de ce module

#### Scenario: Symbole sans module correspondant
- **WHEN** un symbole local est situé hors de tout module découvert, ou est externe
- **THEN** son identifiant de module reste absent
- **AND** l'indexation n'échoue pas pour autant

#### Scenario: Résultat indépendant du système d'exploitation
- **WHEN** le même projet est indexé sous Windows et sous Linux
- **THEN** les identifiants de module attribués aux symboles sont identiques

### Requirement: Une requête de graphe d'architecture avec module découvre le dépôt une seule fois
Une requête de graphe d'architecture en Mermaid ou DOT filtrée sur un module SHALL exécuter une seule découverte du dépôt et un seul chargement du snapshot actif, par le MCP comme par la CLI. La sortie SHALL être identique à celle d'avant et un module inconnu SHALL produire la même erreur publique.

#### Scenario: Graphe Mermaid avec module par le MCP
- **GIVEN** un service de découverte et un store de snapshots qui comptent leurs appels
- **WHEN** `minos_architecture_graph` est appelé en Mermaid avec un module existant
- **THEN** le compteur de découvertes vaut 1 et celui de chargements du snapshot vaut 1

#### Scenario: Graphe DOT avec module par la CLI
- **GIVEN** les mêmes compteurs
- **WHEN** la commande d'architecture est exécutée en DOT avec un module existant
- **THEN** le compteur de découvertes vaut 1 et celui de chargements du snapshot vaut 1

#### Scenario: Sortie inchangée
- **GIVEN** les fixtures et goldens d'architecture
- **WHEN** le graphe avec module est produit par chaque surface
- **THEN** la sortie est identique, à l'octet, à celle d'avant ce changement

#### Scenario: Module inconnu
- **GIVEN** un nom de module absent du projet
- **WHEN** le graphe avec module est demandé par le MCP puis par la CLI
- **THEN** chaque surface rend la même erreur publique qu'avant ce changement, après une seule découverte

### Requirement: Un graphe de programme servi par le cache ne relit pas les sources dans le délai
Avec une empreinte exacte du snapshot, un graphe en cache SHALL être servi sans lire aucune source. Sans empreinte exacte, la clé obtenue en hachant les sources SHALL être réutilisée pendant un délai borné de 5 secondes, mesuré sur une horloge monotone, puis recalculée une seule fois par les appels concurrents d'un même projet.

#### Scenario: Second appel avec empreinte exacte
- **GIVEN** un snapshot avec empreinte exacte et un compteur des fichiers source réellement lus
- **WHEN** le graphe de programme est demandé deux fois
- **THEN** le second appel ne lit aucune source et rend le même graphe

#### Scenario: Second appel sans empreinte exacte, dans le délai
- **GIVEN** un snapshot sans empreinte exacte, le même compteur et une horloge avancée de moins de 5 secondes
- **WHEN** le graphe de programme est demandé une seconde fois
- **THEN** le second appel ne lit aucune source et rend le même graphe

#### Scenario: Appel après le délai
- **GIVEN** un snapshot sans empreinte exacte, un graphe en cache et une horloge avancée de 5 secondes
- **WHEN** le graphe de programme est demandé deux fois de suite
- **THEN** le premier appel relit chaque source une fois et le suivant n'en relit aucune

### Requirement: Une source modifiée est prise en compte au plus tard après le délai
Sans empreinte exacte, la modification d'une source du snapshot SHALL faire reconstruire le graphe au premier appel qui suit l'expiration du délai. Avant l'expiration, le graphe en cache MAY être servi. Avec une empreinte exacte, une source qui diffère de l'état indexé SHALL toujours être refusée à la construction.

#### Scenario: Modification vue après le délai
- **GIVEN** un snapshot sans empreinte exacte, un graphe en cache et une source modifiée ensuite
- **WHEN** le graphe est demandé avant puis après l'expiration du délai
- **THEN** le premier appel rend le graphe en cache et le second un graphe reconstruit qui remplace l'ancien

#### Scenario: Source modifiée avec empreinte exacte
- **GIVEN** un snapshot avec empreinte exacte et une source modifiée avant la première construction
- **WHEN** le graphe de programme est demandé
- **THEN** l'analyse Java est refusée avec `JAVA_ADVANCED_PROVIDER_SOURCE_DIFFERS_FROM_SNAPSHOT_FINGERPRINT`

### Requirement: Un graphe construit sans empreinte exacte est déclaré
Quand le snapshot actif n'a pas d'empreinte exacte et que des sources Java sont lues, le graphe de programme, l'impact avancé et les chemins de sécurité SHALL porter la limitation `PROGRAM_GRAPH_REFLECTS_DISK_AS_OF_AT_MOST_5_SECONDS_AGO_NOT_INDEXED_STATE`. Elle SHALL être additive et SHALL NOT apparaître avec une empreinte exacte ni quand aucune source Java n'est lue.

#### Scenario: Même limitation sur les trois outils et les trois surfaces
- **GIVEN** un projet Java dont le snapshot n'a pas d'empreinte exacte
- **WHEN** les trois analyses sont appelées par le MCP, la CLI et l'API Java
- **THEN** chacune des neuf réponses contient cet identifiant une fois

#### Scenario: Aucune limitation avec empreinte exacte
- **GIVEN** le même projet avec une empreinte exacte
- **WHEN** les trois analyses sont appelées par le MCP, la CLI et l'API Java
- **THEN** aucune réponse ne contient cet identifiant et les goldens de caractérisation sont inchangés

#### Scenario: Aucune limitation sans source Java
- **GIVEN** un snapshot sans empreinte exacte qui ne référence aucun fichier Java
- **WHEN** le graphe de programme est demandé
- **THEN** la réponse ne contient pas cet identifiant

### Requirement: Les libellés Mermaid du graphe d'architecture échappent les chevrons
Le rendu Mermaid du graphe d'architecture SHALL échapper `<` et `>` dans tout texte issu du dépôt analysé (nom de module, chemin relatif). Le seul balisage HTML d'un libellé SHALL être le saut de ligne `<br/>` que MINOS insère après l'échappement. Un texte sans chevron SHALL être rendu comme avant.

#### Scenario: Nom de module hostile
- **GIVEN** une vue d'architecture dont un module se nomme `<img src=x onerror=alert(1)>`
- **WHEN** le graphe est rendu au format Mermaid
- **THEN** la sortie ne contient pas `<img` et le libellé porte le nom échappé

#### Scenario: Module nominal avec chemin
- **GIVEN** un module `core` de chemin relatif `packages/core`
- **WHEN** le graphe est rendu au format Mermaid
- **THEN** son libellé est `core<br/>packages/core`, identique au golden existant

#### Scenario: Esperluette et chevron ensemble
- **GIVEN** un module nommé `a&b<c`
- **WHEN** le graphe est rendu au format Mermaid
- **THEN** l'esperluette est échappée une seule fois et le chevron est échappé

### Requirement: Une ligne de commentaire Mermaid ne porte pas de directive issue de la vue
Dans une ligne de commentaire du rendu Mermaid, un texte issu de la vue (nom du projet, identifiant de snapshot, limitation) SHALL NOT produire la séquence `%%{`. La sortie SHALL rester un commentaire d'une seule ligne.

#### Scenario: Nom de projet contenant une directive
- **GIVEN** une vue dont le nom de projet est `demo %%{init: {"theme":"dark"}}%%`
- **WHEN** le graphe est rendu au format Mermaid
- **THEN** aucune ligne de la sortie ne contient `%%{`

#### Scenario: Nom de projet nominal
- **GIVEN** une vue dont le nom de projet ne contient ni `%` ni accolade
- **WHEN** le graphe est rendu au format Mermaid
- **THEN** la ligne de commentaire du projet est identique à celle produite au HEAD

### Requirement: Les règles de sécurité fournies par le dépôt analysé sont déclarées
Quand les règles source, puits et assainisseur de l'analyse Java sont lues dans le dépôt analysé, le graphe de programme et les réponses de `minos_program_graph`, `minos_impact_v2` et `minos_security_paths` SHALL porter la limitation `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY`. Elle SHALL être additive et SHALL NOT apparaître quand le dépôt ne fournit aucun fichier de règles.

#### Scenario: Dépôt qui fournit ses règles
- **GIVEN** un projet Java dont la racine contient `.minos/java-advanced-provider.properties`
- **WHEN** `minos_security_paths` est appelé
- **THEN** la réponse contient la limitation `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY`

#### Scenario: Dépôt hostile qui omet ses sources
- **GIVEN** un projet Java dont le fichier de règles ne déclare aucune source
- **WHEN** `minos_security_paths` est appelé
- **THEN** la réponse ne rapporte aucun chemin et contient cette limitation

#### Scenario: Dépôt sans fichier de règles
- **GIVEN** un projet Java sans fichier de règles
- **WHEN** le graphe de programme est demandé
- **THEN** la limitation est absente et `JAVA_SECURITY_RULES_NOT_CONFIGURED` est présente

#### Scenario: Même limitation sur les trois outils
- **GIVEN** un projet Java qui fournit ses règles
- **WHEN** les trois outils sont appelés par le MCP et par la CLI
- **THEN** chacun rend la limitation avec le même identifiant, sans autre changement de champ

### Requirement: Un chemin assaini reste rapporté et marqué
Un chemin source-puits qui traverse un assainisseur déclaré SHALL être rapporté par l'analyse de sécurité, avec la liste des assainisseurs traversés et l'indicateur d'assainissement à vrai. Un assainisseur déclaré SHALL NOT retirer un chemin de la réponse.

#### Scenario: Chemin traversant un assainisseur
- **GIVEN** un projet Java dont les règles déclarent une source, un puits et un assainisseur placé entre les deux
- **WHEN** `minos_security_paths` est appelé
- **THEN** le chemin figure dans la réponse avec l'indicateur d'assainissement à vrai

#### Scenario: Assainisseur déclaré mais non traversé
- **GIVEN** un projet Java dont les règles déclarent un assainisseur qui n'est sur aucun chemin entre la source et le puits
- **WHEN** `minos_security_paths` est appelé
- **THEN** le chemin figure dans la réponse avec l'indicateur d'assainissement à faux

### Requirement: Les caches du graphe de programme sont plafonnés par une part du tas
Le cache des graphes de programme et le cache des empreintes du provider Java SHALL appliquer comme plafond de poids le plus petit de leur plafond configuré et de leur part déclarée du tas maximal de la JVM. Un graphe plus lourd que ce plafond SHALL NOT être gardé, et la requête SHALL rendre le même graphe que s'il l'était.

#### Scenario: Petit tas
- **GIVEN** un tas maximal injecté dont la part déclarée du cache de graphes est inférieure à son plafond configuré
- **WHEN** le service est construit avec les valeurs par défaut et ses statistiques de cache sont lues
- **THEN** le plafond de poids rapporté est égal à cette part du tas

#### Scenario: Grand tas
- **GIVEN** un tas maximal injecté dont la part déclarée dépasse le plafond configuré
- **WHEN** les statistiques de cache sont lues
- **THEN** le plafond de poids rapporté est le plafond configuré

#### Scenario: Graphe plus lourd que le plafond effectif
- **GIVEN** un projet dont le graphe de programme pèse plus que le plafond effectif du cache
- **WHEN** la même requête de graphe est exécutée deux fois
- **THEN** les deux réponses sont identiques à celles obtenues sous un plafond qui garde le graphe
- **AND** le poids rapporté par le cache de graphes reste nul

### Requirement: Une dépendance interdite entre modules est rapportée comme violation
`minos architecture-check <projet> --rules <fichier>` SHALL rapporter une violation pour chaque règle `forbidden` dont le module `from` a au moins une dépendance agrégée vers le module `to` dans le graphe du snapshot actif, avec la règle, les deux modules, `dependencyCount` et l'échantillon de dépendances du graphe. Avec au moins une violation, le code de sortie SHALL valoir 1.

#### Scenario: Dépendance interdite présente
- **GIVEN** un projet indexé où le module `packages/api` dépend de `packages/db`, et des règles qui interdisent `packages/api` vers `packages/db`
- **WHEN** `minos architecture-check <projet> --rules <fichier> --format json` est exécuté
- **THEN** `violations` contient une entrée de type `FORBIDDEN_DEPENDENCY` avec ces deux modules et un `dependencyCount` strictement positif
- **AND** le code de sortie vaut 1

#### Scenario: Dépendance interdite absente
- **GIVEN** le même projet et des règles qui interdisent `packages/db` vers `packages/api`, dépendance qui n'existe pas
- **WHEN** la commande est exécutée
- **THEN** `violations` est vide et le code de sortie vaut 0

#### Scenario: Dépendance interne à un module
- **GIVEN** des règles qui interdisent un module vers lui-même
- **WHEN** la commande est exécutée
- **THEN** le fichier de règles est refusé : une dépendance interne n'est pas une arête du graphe

#### Scenario: Sortie texte
- **GIVEN** le projet du premier scénario
- **WHEN** la commande est exécutée en texte
- **THEN** une ligne nomme la règle violée et les deux modules, et la dernière ligne est `verdict: VIOLATIONS`

### Requirement: Un cycle entre modules est rapporté quand la règle le demande
Quand les règles portent `acyclic` à vrai, la commande SHALL rapporter une violation `MODULE_CYCLE` par composante fortement connexe de plus d'un module, avec ses modules triés, le nombre de dépendances entre ces seuls modules et au plus cinq d'entre elles, une par couple de modules dépendants. Sans `acyclic`, ou à faux, aucun cycle SHALL NOT être cherché ni rapporté.

#### Scenario: Deux modules en cycle
- **GIVEN** un projet où `a` dépend de `b` et `b` de `a`, et des règles `acyclic` à vrai
- **WHEN** la commande est exécutée
- **THEN** `violations` contient une entrée `MODULE_CYCLE` dont `modules` vaut `["a","b"]`

#### Scenario: Graphe sans cycle
- **GIVEN** un projet où `a` dépend de `b` et `b` de `c`, et les mêmes règles
- **WHEN** la commande est exécutée
- **THEN** aucune violation `MODULE_CYCLE` n'est rendue, ce qui prouve que la règle ne signale pas toute dépendance

#### Scenario: Règle absente
- **GIVEN** le projet en cycle et des règles sans `acyclic`
- **WHEN** la commande est exécutée
- **THEN** aucune violation `MODULE_CYCLE` n'est rendue

#### Scenario: Cycle de trois modules
- **GIVEN** un projet où `a` dépend de `b`, `b` de `c` et `c` de `a`
- **WHEN** la commande est exécutée avec `acyclic` à vrai
- **THEN** une seule violation `MODULE_CYCLE` liste les trois modules

#### Scenario: Deux cycles reliés
- **GIVEN** un projet où `a` et `b`, `b` et `c`, puis `x` et `y` dépendent l'un de l'autre une fois dans chaque sens, et où `c` dépend de `x`
- **WHEN** la commande est exécutée avec `acyclic` à vrai
- **THEN** deux violations `MODULE_CYCLE` sont rendues, `dependencyCount` valant 4 pour `a`, `b`, `c` et 2 pour `x`, `y`
- **AND** la dépendance de `c` vers `x` ne figure dans aucun `sampleDependencyIds`

#### Scenario: Preuves d'un long cycle
- **GIVEN** un cycle de cinq modules reliés par cinq dépendances, puis un cycle de six modules reliés par six
- **WHEN** la commande est exécutée sur chaque projet avec `acyclic` à vrai
- **THEN** `dependencyCount` vaut 5 puis 6, et `sampleDependencyIds` contient 5 identifiants dans les deux cas

### Requirement: Un fichier de règles d'architecture invalide est refusé avant toute analyse
Le fichier de règles SHALL être un objet JSON de `version` 1, aux seules clés `version`, `forbidden` et `acyclic`. Un fichier illisible, mal formé, d'une autre version, porteur d'une clé inconnue, d'une règle sans `from` ou `to`, ou qui nomme un module absent du graphe SHALL faire sortir la commande avec le code 1, sans violation rendue, par un message qui nomme le défaut sans recopier le chemin absolu du fichier.

#### Scenario: Clé inconnue
- **GIVEN** un fichier de règles qui contient la clé `forbiden`
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et nomme la clé inconnue
- **AND** aucune violation n'est rendue

#### Scenario: Module inconnu
- **GIVEN** des règles qui nomment un module absent du graphe du projet
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et nomme ce module

#### Scenario: Version non prise en charge
- **GIVEN** un fichier de règles de `version` 2
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et dit que seule la version 1 est lue

#### Scenario: Option manquante
- **WHEN** `minos architecture-check <projet>` est exécuté sans `--rules`
- **THEN** elle sort avec le code 2, avant toute ouverture de `MINOS_HOME`

#### Scenario: Fichier de règles vide de règles
- **GIVEN** un fichier `{"version":1}`
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 0, `rulesChecked` vaut 0 et le verdict le dit

### Requirement: Une vérification sans violation ne prouve pas la conformité
Sans violation, le verdict SHALL être `NO_VIOLATION_OBSERVED`, jamais « conforme ». La réponse SHALL reprendre les limitations du graphe d'architecture, dont `OCCURRENCE_REFERENCES_NOT_PROJECTED` quand le snapshot la porte, et le nombre de dépendances non rattachées à un module.

#### Scenario: Snapshot aux références par occurrence
- **GIVEN** un snapshot SCIP dont les références sont des occurrences, et des règles sans violation observée
- **WHEN** la commande est exécutée en JSON
- **THEN** `verdict` vaut `NO_VIOLATION_OBSERVED` et `limitations` contient `OCCURRENCE_REFERENCES_NOT_PROJECTED`

#### Scenario: Dépendances non rattachées
- **GIVEN** un graphe dont des dépendances ne sont rattachées à aucun module
- **WHEN** la commande est exécutée
- **THEN** `unassignedDependencyCount` est rendu avec sa valeur

#### Scenario: Projet sans module
- **GIVEN** un snapshot sans module
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et le message existant du filtre par module, sans verdict

### Requirement: Un import SCIP explicite renseigne le module de chaque symbole local
Après `import-scip`, `index --scip` ou l'import de l'API Java sans module imposé, chaque symbole local SHALL porter l'identifiant du module découvert qui contient son fichier, selon la règle de l'indexation autonome. Un symbole externe ou hors de tout module SHALL rester sans module. Un module imposé par `--module` SHALL être appliqué à tous les symboles, sans découverte.

#### Scenario: Même attribution que l'indexation autonome
- **GIVEN** un projet de deux modules et un artefact SCIP qui couvre les deux
- **WHEN** il est publié par l'import explicite, puis par le chemin autonome
- **THEN** les symboles locaux portent les mêmes identifiants de module, et les deux modules sont représentés

#### Scenario: Vérification d'architecture sur un index importé
- **GIVEN** le même projet, importé sans `--module`
- **WHEN** `minos architecture-check` puis `minos hotspots` sont exécutés
- **THEN** le premier rend un verdict et le second une ligne par module, sans `NO_MODULE_IN_SNAPSHOT`

#### Scenario: Module imposé
- **GIVEN** le même artefact, importé avec `--module equipe-a`
- **WHEN** ses symboles sont lus
- **THEN** ils portent tous `equipe-a`

#### Scenario: Fichier hors de tout module
- **GIVEN** un artefact dont un symbole local est hors de tout module découvert et dont un autre est externe
- **WHEN** il est importé
- **THEN** ces deux symboles restent sans module et l'import réussit

### Requirement: Un import sans découverte possible reste publié et le dit
Si la découverte du projet échoue ou ne trouve aucun module, l'import explicite SHALL publier le snapshot sans module et SHALL le dire dans le diagnostic de son résultat, sans chemin absolu ni cause interne. Il SHALL NOT publier une attribution partielle.

#### Scenario: Découverte en échec
- **GIVEN** un service de découverte qui échoue
- **WHEN** un artefact valide est importé
- **THEN** le snapshot est actif, aucun symbole n'a de module et le diagnostic dit que les modules n'ont pas été attribués
- **AND** le diagnostic ne contient aucun chemin absolu

### Requirement: Réimporter un artefact ne crée pas de conflit d'identité
L'identifiant de snapshot par défaut d'un import SHALL dépendre du contenu de l'artefact et de ce que MINOS y ajoute : module imposé, provider et version, attribution des modules, révision de l'ingestion. Deux imports du même artefact dans le même état SHALL garder le même identifiant. Un artefact modifié après le calcul de l'identifiant SHALL rester refusé.

#### Scenario: Artefact déjà importé sans module
- **GIVEN** un stockage, fichier puis PostgreSQL, qui contient un artefact importé sous son identifiant antérieur, sans module
- **WHEN** le même artefact est importé de nouveau
- **THEN** l'import réussit, le nouveau snapshot est actif et ses symboles portent leur module

#### Scenario: Module imposé après un import sans découverte
- **GIVEN** un stockage PostgreSQL qui contient un artefact importé sans découverte possible
- **WHEN** le même artefact est importé avec `--module equipe-a`
- **THEN** l'import réussit sous un autre identifiant et ses symboles portent `equipe-a`

#### Scenario: Import répété
- **GIVEN** un artefact importé, sans changement du projet
- **WHEN** il est importé une seconde fois
- **THEN** l'identifiant est le même et l'import réussit

#### Scenario: Artefact modifié pendant l'import
- **GIVEN** un artefact remplacé entre le calcul de l'identifiant et sa lecture
- **WHEN** l'import le lit
- **THEN** il échoue et le snapshot actif ne change pas

### Requirement: La santé d'un dépôt réunit cycles, règles et activité sans score
`minos health <projet>` SHALL rendre les cycles entre modules, cherchés sans fichier de règles, les dépendances interdites observées quand `--rules` est donné, et les modules les plus modifiés sur la fenêtre `--days`, chacun avec ses limitations. Il SHALL NOT rendre de note, de rang ni de verdict global. Il SHALL sortir avec le code 0 dès que le rapport est rendu, même avec des cycles ou des violations.

#### Scenario: Projet avec un cycle
- **GIVEN** un projet Git où les modules `a` et `b` dépendent l'un de l'autre
- **WHEN** `minos health <projet> --format json` est exécuté sans `--rules`
- **THEN** la section d'architecture contient un cycle `["a","b"]`, la section d'activité contient les deux modules et la commande sort avec le code 0

#### Scenario: Aucun score
- **GIVEN** le même projet
- **WHEN** le rapport JSON est lu
- **THEN** aucune clé ne s'appelle `score`, `rank`, `grade`, `hotness` ni `verdict`

#### Scenario: Règle non tenue
- **GIVEN** un fichier de règles qui interdit la dépendance de `a` vers `b`
- **WHEN** la commande est exécutée avec `--rules`
- **THEN** la dépendance interdite figure dans la section d'architecture et la commande sort avec le code 0

#### Scenario: Aucune règle donnée
- **GIVEN** un projet sans cycle
- **WHEN** la commande est exécutée sans `--rules`
- **THEN** le rapport dit qu'aucune dépendance interdite n'a été donnée et reprend les limitations du graphe

#### Scenario: Activité tronquée
- **GIVEN** un historique dont une partie des fichiers modifiés dépasse la borne de lecture
- **WHEN** la commande est exécutée
- **THEN** le nombre de modules modifiés est rendu comme un minorant, en texte et en JSON

#### Scenario: Fichier de règles invalide
- **GIVEN** un fichier de règles qui contient une clé inconnue
- **WHEN** la commande est exécutée avec `--rules`
- **THEN** elle sort avec le code 1, nomme la clé et ne rend aucune section

### Requirement: Une section de santé indisponible est déclarée sans faire échouer le rapport
Une section qui ne peut pas être calculée SHALL être rendue indisponible avec une raison stable : `NO_MODULE_IN_SNAPSHOT`, `NOT_A_GIT_REPOSITORY`, `GIT_ACTIVITY_REFUSED`, `PROJECT_TREE_UNREADABLE` ou la raison de fraîcheur inconnue. Elle SHALL NOT être rendue vide ni omise. Un projet inconnu, l'absence de snapshot actif ou un échec du stockage SHALL faire échouer la commande avec le code 1.

#### Scenario: Projet hors de tout dépôt Git
- **GIVEN** un projet indexé dont la racine n'est dans aucun dépôt Git
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `NOT_A_GIT_REPOSITORY`, les cycles sont rendus et la commande sort avec le code 0

#### Scenario: Snapshot sans module
- **GIVEN** un projet Git dont le snapshot n'a aucun module
- **WHEN** la commande est exécutée
- **THEN** la section d'architecture est indisponible avec `NO_MODULE_IN_SNAPSHOT` et l'activité est rendue hors de tout module

#### Scenario: Dépôt Git refusé
- **GIVEN** un dépôt Git que MINOS refuse d'ouvrir parce que son propriétaire n'est pas l'utilisateur
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED` et ne contient aucune donnée de ce dépôt
- **AND** aucune sortie ne contient de chemin absolu

#### Scenario: Dépôt Git au format SHA-256
- **GIVEN** un projet indexé dont le dépôt Git emploie le format d'objets SHA-256
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED`, les cycles sont rendus et la commande sort avec le code 0

#### Scenario: Dépôt Git présent mais inutilisable
- **GIVEN** un projet indexé dont l'entrée `.git` existe et ne peut pas servir, par exemple avec un `HEAD` vide, sans dépôt valide au-dessus
- **WHEN** la commande est exécutée
- **THEN** la section d'activité est indisponible avec `GIT_ACTIVITY_REFUSED`, jamais avec `NOT_A_GIT_REPOSITORY`

#### Scenario: Fichier illisible pendant la lecture de la fraîcheur
- **GIVEN** un projet indexé dont un fichier ne peut pas être lu
- **WHEN** la commande est exécutée avec `--freshness`
- **THEN** la section de fraîcheur est indisponible avec `PROJECT_TREE_UNREADABLE`, les autres sont rendues et la commande sort avec le code 0

#### Scenario: Projet jamais indexé
- **GIVEN** un projet enregistré sans snapshot actif
- **WHEN** la commande est exécutée
- **THEN** elle sort avec le code 1 et la sortie standard est vide

### Requirement: Les sections de santé portent sur le même snapshot
Les cycles, les règles et la répartition de l'activité par module SHALL venir d'une seule lecture du snapshot actif, dont le rapport donne l'identifiant. La fraîcheur SHALL n'être calculée qu'avec `--freshness`. Si le snapshot actif a changé entre-temps, la fraîcheur SHALL être rendue indisponible avec `SNAPSHOT_CHANGED`, jamais attribuée au snapshot du rapport.

#### Scenario: Fraîcheur non demandée
- **GIVEN** un projet indexé
- **WHEN** la commande est exécutée sans `--freshness`
- **THEN** l'arbre source n'est pas relu et la section dit que la fraîcheur n'a pas été demandée

#### Scenario: Fraîcheur demandée
- **GIVEN** un projet dont un fichier a été modifié depuis l'indexation
- **WHEN** la commande est exécutée avec `--freshness`
- **THEN** la section rend un fichier modifié et l'identifiant du même snapshot que le rapport

#### Scenario: Promotion entre deux lectures
- **GIVEN** un snapshot promu après la lecture de l'architecture et avant celle de la fraîcheur
- **WHEN** le rapport est rendu avec `--freshness`
- **THEN** la section de fraîcheur est indisponible avec `SNAPSHOT_CHANGED`

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [program-graph-et-architecture](../../../docs/architecture/diagrams/capacites/program-graph-et-architecture.md)
