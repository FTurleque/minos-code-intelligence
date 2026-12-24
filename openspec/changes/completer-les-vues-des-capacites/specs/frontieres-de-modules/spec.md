## MODIFIED Requirements

### Requirement: Les types du moteur nommés par une surface le sont par liste fermée
Le garde de frontières SHALL tenir, pour chaque surface (`minos-cli`, `minos-api`, `minos-mcp`) et chaque module de contrat (`minos-nexus`), les types de `minos-engine` qu'elle utilise, chacun avec le nombre de fichiers de production qui l'utilisent. Un type hors liste SHALL faire échouer le garde, ainsi qu'un compteur différent du nombre de fichiers observé, une entrée inutilisée ou une entrée désignant un type inexistant.

#### Scenario: Nouveau type du moteur importé par la CLI
- **GIVEN** une copie du dépôt où un fichier de `minos-cli` importe un type de `minos-engine` absent de la liste
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté sur cette copie
- **THEN** le garde échoue en nommant la surface, le fichier et le type

#### Scenario: Nouveau fichier qui nomme un type déjà listé
- **GIVEN** une copie du dépôt où un nouveau fichier de `minos-cli` importe `query.SymbolResult`, déjà listé pour un fichier
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en nommant le type, le compteur listé, le compteur observé et les fichiers qui l'utilisent

#### Scenario: Compteur devenu trop grand
- **GIVEN** une copie du dépôt où l'un des fichiers qui nomment un type listé ne le nomme plus
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en donnant le compteur à écrire

#### Scenario: Entrée devenue inutile
- **GIVEN** une copie du dépôt où le dernier usage d'un type listé a été retiré sans retirer l'entrée
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en nommant l'entrée à retirer

#### Scenario: Dépôt réel
- **GIVEN** le dépôt
- **WHEN** le garde est exécuté
- **THEN** il réussit et affiche, par surface et par module de contrat, le nombre de types listés et de fichiers qui les utilisent

### Requirement: Les familles de l'indexation ne sont plus nommées par les surfaces
Les sources de production de `minos-cli`, `minos-api` et `minos-mcp` SHALL NOT nommer de type de `com.minos.orchestration` ni de `com.minos.remote`, ni appeler `indexStateStore()`, `providerRuntimeManager()`, `indexerDescriptors()` ou `compositionRoot()` de `MinosApplication`. La table `ENGINE_TYPES_NAMED_BY_SURFACE` SHALL compter 4 entrées pour la CLI, 3 pour l'API, 1 pour le MCP et aucune pour NEXUS.

#### Scenario: Aucun nom ni accesseur retiré dans les surfaces
- **GIVEN** le dépôt après le changement
- **WHEN** on recherche `com\.minos\.(orchestration|remote)\.` puis `\.(indexStateStore|providerRuntimeManager|indexerDescriptors|compositionRoot)\(\)` dans `minos-cli/src/main`, `minos-api/src/main` et `minos-mcp/src/main`
- **THEN** aucune des deux recherches ne retourne de ligne

#### Scenario: Décomptes du cliquet
- **GIVEN** le dépôt après le changement
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté
- **THEN** il réussit et affiche `minos-api=3`, `minos-cli=4`, `minos-mcp=1` et `minos-nexus=0`

#### Scenario: Retour d'un type retiré refusé
- **GIVEN** un arbre temporaire de l'auto-test du garde, muni de la liste réelle de `minos-cli`, où une classe de production de la CLI importe `com.minos.remote.RemoteIndexingRuntime`
- **WHEN** `python scripts/architecture/test_check_module_boundaries_ratchets.py` est exécuté
- **THEN** le cas attend et obtient l'échec d'A11 nommant `minos-cli`, le fichier et le type

### Requirement: Le contrôle hébergé est consommé par une façade applicative
`minos-api`, `minos-cli` et `minos-mcp` SHALL obtenir le plan de contrôle de l'équipe par `TeamControlPlane` de `minos-application`, que rend `MinosApplication.teamControlPlane()`. Leurs sources de production SHALL NOT nommer ni utiliser un type de `com.minos.hosted`, par import, nom qualifié, chaînage d'accesseur ou en bytecode. Leurs sorties SHALL rester identiques.

#### Scenario: Le moteur réimporté dans l'API
- **GIVEN** une copie du dépôt où `LocalMinosTeamApi` importe de nouveau `com.minos.hosted.HostedRole`
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté sur cette copie
- **THEN** il échoue en A11 en nommant `minos-api`, le fichier et le type, absent de `ENGINE_TYPES_NAMED_BY_SURFACE`

#### Scenario: Un accesseur du moteur chaîné par la CLI
- **GIVEN** une copie du dépôt où `MinosApplication` expose un accesseur public `hostedControlPlaneService()` et où `MinosCliRunner` l'appelle
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en A11 sur `hosted.HostedControlPlaneService` pour `minos-cli`

#### Scenario: Aucune entrée hosted dans les tables
- **GIVEN** le dépôt
- **WHEN** `test_check_module_boundaries_ratchets.py` et `ModuleArchitectureTest` sont exécutés
- **THEN** ils sont verts et aucune surface n'a d'entrée `hosted.*` dans l'une ou l'autre table

#### Scenario: Sorties inchangées
- **GIVEN** le dépôt
- **WHEN** `A2SurfaceCharacterizationTest` et `RendererKeyOrderTest` sont exécutés
- **THEN** `team.golden`, `retention.golden`, `api.golden` et `mcp-all-tools.golden` sont égaux à l'octet et l'ordre des clés est inchangé

### Requirement: L'activité Git est consommée par une requête applicative
La CLI et l'API Java SHALL obtenir l'inspection et l'activité Git d'un projet par `ProjectGitQuery` de `minos-application`, qui rend les records de `com.minos.domain.git`. Les sources de production de `minos-cli` et `minos-api` SHALL NOT nommer ni utiliser `git.GitIntelligence`, ni par import, ni par nom qualifié, ni par l'accesseur `gitIntelligence()`, ni en bytecode.

#### Scenario: Le port Git réimporté par la commande
- **GIVEN** une copie du dépôt où `GitActivityCommand` importe de nouveau `com.minos.git.GitIntelligence`
- **WHEN** `python scripts/architecture/check-module-boundaries.py` est exécuté sur cette copie
- **THEN** il échoue en nommant `minos-cli`, le fichier et le type, absent de `ENGINE_TYPES_NAMED_BY_SURFACE`

#### Scenario: L'accesseur appelé par l'API
- **GIVEN** une copie du dépôt où `MinosApplication` expose un accesseur public `gitIntelligence()` et où `LocalMinosMultiRepositoryApi` l'appelle sans import
- **WHEN** le garde est exécuté sur cette copie
- **THEN** il échoue en nommant `minos-api` et `com.minos.git.GitIntelligence`

#### Scenario: Requête testée sans racine de composition
- **GIVEN** un faux port `GitIntelligence` dans un test de `minos-application`
- **WHEN** `LocalProjectGitQuery` inspecte et analyse un dépôt par lui
- **THEN** elle rend les réponses du port, refuse une requête absente sans appeler le port, et propage l'exception du port sans enveloppe

#### Scenario: Les bornes de la requête Git sont tenues par le domaine
- **GIVEN** `GitActivityFactsTest` dans `minos-domain`
- **WHEN** une `ActivityQuery` est construite hors de ses bornes
- **THEN** elle est refusée avec le message qui nomme la borne, et les adresses d'auteurs sont masquées par défaut

#### Scenario: Sortie inchangée
- **GIVEN** le dépôt
- **WHEN** `A2SurfaceCharacterizationTest`, `GitActivityCommandTest` et `LocalMinosMultiRepositoryApiIntegrationTest` sont exécutés
- **THEN** `cli-git.golden` est inchangé et les valeurs de `inspectGit` et `analyzeGitActivity` sont celles attendues aujourd'hui
