# Utiliser MINOS via MCP

MINOS expose un serveur **Model Context Protocol local via STDIO**. Les **37 tools** restent read-only.

Les trois tools runtime `minos_runtime_sessions`, `minos_runtime_report` et `minos_runtime_symbol` consultent uniquement les sessions runtime déjà importées. Le MCP ne peut ni importer une trace, ni muter le snapshot statique, ni promouvoir une capability provider.

Les cinq tools team `minos_team_tenant`, `minos_team_workspaces`, `minos_team_workspace`, `minos_team_members` et `minos_team_audit` sont également read-only. Leur bearer token provient uniquement de `MINOS_TEAM_TOKEN` dans l'environnement du processus MCP ; aucun schéma tool n'accepte un secret.

## Mode recommandé : runtime natif Windows

Après installation Windows, le serveur natif recommandé est l'exécutable embarqué :

```text
command = C:\Users\<user>\AppData\Local\Programs\MINOS\app\minos.exe
args    = mcp
env     = MINOS_HOME=C:\Users\<user>\AppData\Local\MINOS\data
```

Exemple conceptuel :

```json
{
  "command": "C:\\Users\\<user>\\AppData\\Local\\Programs\\MINOS\\app\\minos.exe",
  "args": ["mcp"],
  "env": {
    "MINOS_HOME": "C:\\Users\\<user>\\AppData\\Local\\MINOS\\data"
  }
}
```

La CLI et le MCP lisent ainsi le même registre et le même snapshot actif.

`minos.cmd mcp` reste valide pour un lancement manuel, mais les clients MCP sont configurés avec `app\minos.exe` afin d'éviter les différences de lancement des wrappers `.cmd` sous Windows.

## Publier moins d'outils

Par défaut, une session publie tout le catalogue. L'option `--tools` choisit la liste au lancement, pour toute la session :

| Commande | Outils publiés |
|---|---|
| `minos mcp` ou `minos mcp --tools all` | le catalogue complet |
| `minos mcp --tools core` | une liste réduite de quinze outils |

La liste réduite couvre un parcours : trouver, comprendre, lire, mesurer un impact.

- **Projet** : `minos_projects`, `minos_snapshot_freshness`, `minos_architecture`.
- **Code** : `minos_find_symbols`, `minos_symbol_context`, `minos_source`.
- **Relations** : `minos_find_usages`, `minos_find_callers`, `minos_find_callees`, `minos_find_implementations`.
- **Recherche** : `minos_hybrid_search`, `minos_hybrid_context`.
- **Impact** : `minos_impact`, `minos_change_impact`, `minos_related_tests`.

Un outil publié par les deux choix a le même schéma, la même description et la même réponse. Appeler un outil hors de la liste donne l'erreur d'un outil inconnu.

Dans la configuration d'un client :

```json
{
  "args": ["mcp", "--tools", "core"]
}
```

À savoir avant de choisir `core` :

- **Ce n'est pas une protection.** Le choix raccourcit le catalogue ; il ne limite aucun accès. Le client peut toujours lancer une session complète.
- **Aucun gain n'est démontré.** La réponse `tools/list` est environ deux fois plus courte, mais l'effet sur les réponses d'un assistant n'a pas été mesuré. MINOS ne recommande donc pas ce choix.
- **L'installeur Windows ne connaît pas `--tools`.** Ce qu'il fait d'une entrée modifiée dépend du client (voir le tableau plus bas).
- **Avec Docker, le conteneur doit connaître l'option.** Sinon `minos mcp --tools core` s'arrête avec le code 1 et demande de recréer le conteneur (voir [Runtime Docker](docker-runtime.md#choisir-les-outils-mcp-du-conteneur)).

Une valeur inconnue, absente ou répétée donne le code 2 et la liste des valeurs admises, sans ouvrir `MINOS_HOME`.

Si `--tools` a été ajouté à une entrée créée par l'installeur Windows :

| Client | À l'installation ou à la mise à jour | À la désinstallation |
|---|---|---|
| Copilot JetBrains, Claude Desktop | L'entrée est conservée, sans être mise à jour. | L'entrée reste : la supprimer à la main. |
| Codex Desktop | Le bloc marqué est réécrit avec `args = ["mcp"]` : **le choix est perdu**. | Le bloc modifié reste : le supprimer à la main. |
| Copilot CLI, Claude Code, Codex CLI | L'entrée est conservée, avec son choix. | L'entrée est supprimée. |

Pour Codex Desktop, remettre `args = ["mcp", "--tools", "core"]` dans `config.toml` après chaque installation ou mise à jour où sa case est cochée.

## Runtime Java embarqué sous Windows

L'installation Windows embarque son propre runtime Java : le serveur MCP n'a besoin d'aucun JDK sur le poste. Ce runtime ne contient que les modules nécessaires au JAR livré, dont la liste est dans :

```text
<installation>\RUNTIME-MODULES.txt
```

Une commande simple comme `minos --version` peut réussir alors qu'un module manque au serveur MCP. Avant publication, un vrai échange MCP (`initialize`, puis `tools/list`) est donc exercé sur la distribution ZIP complète installée et sur une installation setup isolée ; le ZIP lite n'est contrôlé que par `minos --version`.

Si le serveur MCP s'arrête sur l'erreur suivante, le module `java.xml` manque au runtime. C'est le défaut de la release 1.0.0 : installer la dernière release.

```text
java.lang.NoClassDefFoundError: org/w3c/dom/Node
```

## Activer la couche sémantique

La couche sémantique est **désactivée par défaut**. Le fonctionnement structuré de MINOS n'a besoin d'aucun modèle d'embeddings.

Le runtime fournit un provider local déterministe de référence, sans réseau, activable explicitement :

```powershell
$env:MINOS_SEMANTIC_PROVIDER = 'local-hash'
minos.cmd index my-project
```

Une fois le provider activé, `minos index` synchronise l'index sémantique après le snapshot structuré. Même si le plan structuré est `NONE`, cette commande peut construire ou réaligner un index sémantique manquant/stale.

Pour un client MCP, ajouter la même variable à son environnement :

```json
{
  "env": {
    "MINOS_HOME": "C:\\Users\\<user>\\AppData\\Local\\MINOS\\data",
    "MINOS_SEMANTIC_PROVIDER": "local-hash"
  }
}
```

`local-hash` est un provider déterministe de référence qui prouve le pipeline local et les contrats. **Il n'est pas présenté comme un modèle learned.** Un autre provider local peut implémenter le SPI `EmbeddingProvider` sans changer les services de recherche.

Le MCP reste read-only : il peut consulter/rechercher l'index, mais ne déclenche jamais un ré-embedding. La création/synchronisation passe par l'indexation locale ou par l'API Java explicite.

## Configuration automatique depuis `setup.exe`

Après le choix du dossier, des tâches Windows et du type d'installation, le setup affiche l'écran **Mode MCP** (en installation Avancée, les pages des données et du nom du serveur passent avant). Il propose trois options, dont une seule peut être choisie :

```text
Mode MCP

( ) MCP natif Windows — recommandé
( ) MCP Docker — isolation renforcée
( ) Ne pas configurer maintenant
```

**Un seul backend est actif à la fois.** Le natif est présélectionné, sauf si une installation précédente utilise Docker : Docker l'est alors. Changer de backend remplace le précédent, sans changer la configuration des clients IA.

| Choix | Suite de l'installation |
|---|---|
| MCP natif Windows | page **Clients IA** ; fonctionne sans Docker |
| MCP Docker | page **Clients IA**, puis page **MCP Docker MINOS** ; Docker Desktop doit être installé et démarré, sinon le setup s'arrête sur cette page sans basculer vers le natif |
| Ne pas configurer maintenant | ni page **Clients IA**, ni page Docker ; le setup ne change pas de backend |

Dans les trois cas, `minos.exe` est installé et peut être configuré à la main plus tard. Tant qu'aucun backend n'a été enregistré, `minos.exe mcp` utilise le natif.

Avec Docker, `minos mcp` lance le client `docker` avec un environnement choisi : les variables usuelles du système, le proxy et les réglages d'accès au démon (`DOCKER_HOST`, `DOCKER_CONTEXT`, `DOCKER_CONFIG`, TLS, version d'API, agent SSH). Si votre installation dépend d'une autre variable, faites ce réglage dans la configuration de Docker (contexte Docker ou fichier `config.json`).

### Clients IA

La page **Clients IA** est la même pour le natif et pour Docker :

```text
[ ] GitHub Copilot — JetBrains / IntelliJ
[ ] GitHub Copilot CLI
[ ] Claude CLI / Claude Code
[ ] Claude Desktop
[ ] OpenAI Codex CLI
[ ] OpenAI Codex Desktop
```

Codex CLI et Codex Desktop partagent la même intégration MINOS : le setup refuse de cocher les deux.

Tous les clients utilisent le même point d'entrée, quel que soit le backend :

```text
<installation>\app\minos.exe mcp
MINOS_HOME=%LOCALAPPDATA%\MINOS\data
```

`minos.exe mcp` dirige ensuite la session vers le backend actif.

### Page MCP Docker MINOS

Cette page demande le dossier des données Docker et le nom de l'instance. En installation Standard, le dossier des données reste `%LOCALAPPDATA%\MINOS\docker-data` : le choisir demande l'installation Avancée. Elle ne demande **aucune racine des projets** : le runtime ne monte que les projets exposés un par un, après l'installation, par `docker\scripts\prod-mcp-release.ps1 -Action AddProject -ProjectPath <dossier>` (voir [Projets exposés au runtime Docker](docker-runtime.md#projets-exposés-au-runtime-docker)). Chaque projet exposé est monté en lecture seule dans `minos-mcp` et dans `minos-admin`, qui accède au réseau. `/DOCKERPROJECTSROOT`, `install-windows.ps1 -ProjectsRoot` et `switch-mcp-backend.ps1 -ProjectsRoot` sont ignorés avec un avertissement dans le journal.

### Préflight

Avant d'afficher la page **Clients IA**, le préflight :

- détecte GitHub Copilot JetBrains / IntelliJ ;
- refuse un chemin `copilot` identifié comme launcher/shim VS Code avant même le capability probe ;
- vérifie la capability MCP d'un vrai Copilot CLI ;
- vérifie la capability MCP de Claude Code ;
- détecte Claude Desktop ;
- détecte séparément Codex CLI et Codex Desktop ;
- désactive un client indisponible et affiche la raison ;
- laisse décochée la case d'un client disponible ; celle d'un client déjà configuré par MINOS pour cette même installation est cochée et verrouillée ;
- désactive l'autre case Codex quand Codex CLI ou Codex Desktop est déjà configuré par MINOS.

Exemple :

```text
GitHub Copilot CLI
Non disponible — launcher VS Code détecté, vrai CLI absent
```

La modification d'un client tiers reste donc un choix explicite de l'utilisateur.

## Règles d'ownership et sauvegardes

Les helpers installés sont notamment :

```text
<installation>\integration\detect-mcp-clients.ps1
<installation>\integration\configure-mcp-clients.ps1
<installation>\integration\configure-mcp-clients-setup.ps1
<installation>\integration\configure-codex-mcp.ps1
<installation>\integration\uninstall-mcp-clients.ps1
```

Ils appliquent les règles suivantes :

- aucune entrée MCP existante nommée `minos` n'est écrasée si elle n'est pas détenue par MINOS ;
- les fichiers modifiés sont sauvegardés avant écriture ;
- les autres serveurs MCP et propriétés de configuration sont conservés ;
- l'état des intégrations créées est enregistré ;
- la réinstallation compatible est idempotente ;
- la désinstallation retire uniquement les entrées correspondant encore à la configuration gérée ; pour Codex, le bloc borné par `# BEGIN MINOS MANAGED MCP SERVER` et `# END MINOS MANAGED MCP SERVER` est retiré même si l'état d'intégration a disparu, et une section `[mcp_servers.minos]` sans ces marqueurs n'est jamais touchée ;
- si une entrée gérée a été modifiée manuellement, elle est conservée, sauf à l'installation le bloc marqué de Codex Desktop, qui est réécrit ; pour l'ajout de `--tools`, voir [Publier moins d'outils](#publier-moins-doutils) ;
- les chemins des CLI sont mémorisés afin qu'un changement ultérieur du `PATH` ne rende pas automatiquement le cleanup impossible.

État et journal :

```text
%LOCALAPPDATA%\MINOS\mcp-client-integrations.json
%LOCALAPPDATA%\MINOS\codex-mcp-integration.json
%LOCALAPPDATA%\MINOS\mcp-clients.log
%LOCALAPPDATA%\MINOS\backups\mcp-clients\...
```

Lors d'une désinstallation interactive, l'utilisateur peut en plus demander la suppression complète de `%LOCALAPPDATA%\MINOS`. Le choix par défaut reste **conserver** ; la purge complète est distincte du retrait sélectif des intégrations MCP.

## GitHub Copilot dans IntelliJ / JetBrains

Le setup peut fusionner l'entrée `minos` dans la configuration utilisateur du plugin Copilot JetBrains utilisée par l'intégration MINOS :

```text
%LOCALAPPDATA%\github-copilot\intellij\mcp.json
```

Structure :

```json
{
  "servers": {
    "minos": {
      "command": "C:\\Users\\<user>\\AppData\\Local\\Programs\\MINOS\\app\\minos.exe",
      "args": ["mcp"],
      "env": {
        "MINOS_HOME": "C:\\Users\\<user>\\AppData\\Local\\MINOS\\data"
      }
    }
  }
}
```

Dans Copilot Chat, passer en mode **Agent** puis ouvrir la liste des tools MCP. Le serveur `minos` doit atteindre l'état connecté et les tools MINOS doivent apparaître.

Configuration manuelle équivalente : dans Copilot Chat → Agent → outils → **Add MCP Tools / Configure your MCP server**, ajouter le serveur ci-dessus dans le `mcp.json` ouvert par le plugin.

IntelliJ IDEA a aussi son propre serveur MCP, qui peut modifier des fichiers et lancer des commandes : voir [Utiliser MINOS à côté du serveur MCP d'IntelliJ](intellij-plugin.md#utiliser-minos-à-côté-du-serveur-mcp-dintellij).

## GitHub Copilot CLI

La simple présence de `copilot` dans le `PATH` n'est plus une preuve suffisante.

Le setup :

1. résout le chemin de la commande ;
2. rejette les launchers/shims VS Code connus ;
3. exerce la surface MCP attendue dans un processus non interactif et borné ;
4. ne rend la case sélectionnable que si le client est réellement compatible.

Lorsque le vrai CLI est disponible, l'intégration cible conceptuellement :

```powershell
$MinosExe = "$env:LOCALAPPDATA\Programs\MINOS\app\minos.exe"
$MinosHome = "$env:LOCALAPPDATA\MINOS\data"

copilot mcp add minos `
  --env "MINOS_HOME=$MinosHome" `
  -- "$MinosExe" mcp
```

Contrôle :

```powershell
copilot mcp get minos --json
copilot mcp list --json
```

Suppression manuelle :

```powershell
copilot mcp remove minos
```

## Claude Code

Lorsque `claude` est disponible et que sa surface MCP répond au probe, le setup utilise le scope `user`.

Claude Code impose que les options de `mcp add` soient placées **avant** le nom du serveur :

```powershell
$MinosExe = "$env:LOCALAPPDATA\Programs\MINOS\app\minos.exe"
$MinosHome = "$env:LOCALAPPDATA\MINOS\data"

claude mcp add `
  --scope user `
  --env "MINOS_HOME=$MinosHome" `
  minos `
  -- "$MinosExe" mcp
```

Vérifier :

```powershell
claude mcp list
claude mcp get minos
```

Puis, dans Claude Code :

```text
/mcp
```

Suppression manuelle :

```powershell
claude mcp remove minos
```

## Claude Desktop

Le fichier de configuration développeur Windows est :

```text
%APPDATA%\Claude\claude_desktop_config.json
```

Le setup fusionne uniquement `mcpServers.minos` :

```json
{
  "mcpServers": {
    "minos": {
      "command": "C:\\Users\\<user>\\AppData\\Local\\Programs\\MINOS\\app\\minos.exe",
      "args": ["mcp"],
      "env": {
        "MINOS_HOME": "C:\\Users\\<user>\\AppData\\Local\\MINOS\\data"
      }
    }
  }
}
```

Quitter complètement Claude Desktop puis le relancer après installation pour recharger les serveurs locaux.

## OpenAI Codex

Le setup propose deux cases, **OpenAI Codex CLI** et **OpenAI Codex Desktop**, dont une seule peut être cochée.

### Codex CLI

La case n'est disponible que si `codex mcp --help` prouve la surface MCP attendue. Le setup passe alors par le CLI.

Conceptuellement :

```powershell
$MinosExe = "$env:LOCALAPPDATA\Programs\MINOS\app\minos.exe"
$MinosHome = "$env:LOCALAPPDATA\MINOS\data"

codex mcp add minos `
  --env "MINOS_HOME=$MinosHome" `
  -- "$MinosExe" mcp
```

Contrôle :

```powershell
codex mcp get minos
codex mcp list
```

### Codex Desktop / configuration utilisateur

Lorsque la case Codex Desktop est cochée, MINOS gère un bloc marqué dans :

```text
%USERPROFILE%\.codex\config.toml
```

```toml
# BEGIN MINOS MANAGED MCP SERVER
[mcp_servers.minos]
command = "C:\\Users\\<user>\\AppData\\Local\\Programs\\MINOS\\app\\minos.exe"
args = ["mcp"]
enabled = true

[mcp_servers.minos.env]
MINOS_HOME = "C:\\Users\\<user>\\AppData\\Local\\MINOS\\data"
# END MINOS MANAGED MCP SERVER
```

Un bloc `[mcp_servers.minos]` existant mais non géré par MINOS n'est jamais écrasé.

Le mode de la case cochée (`cli` ou `desktop`) est transmis au configurateur : ce qui est écrit correspond au choix fait dans le setup.

### Passer d'un Codex à l'autre

Le setup ne change pas de mode tant qu'un Codex est configuré : l'autre case reste désactivée. Retirer d'abord l'intégration Codex, puis relancer l'installeur et cocher l'autre case.

**Nom de serveur MCP ou `MINOS_HOME` personnalisé** : ne pas lancer la commande ci-dessous, qui ne connaît que les valeurs par défaut. Utiliser `uninstall-mcp-clients.ps1` (voir [Configuration portable / manuelle](#configuration-portable--manuelle)), qui relit ces deux réglages. Il retire les intégrations de **tous** les clients gérés : recocher dans l'installeur chacun de ceux à garder. Si la commande ci-dessous a déjà été lancée avec un nom personnalisé, l'entrée ajoutée par Codex CLI n'est plus suivie : la retirer par `codex mcp remove <nom>`.

**Codex Desktop configuré sous un nom personnalisé par MINOS 1.3.0 ou une version antérieure** : son `MINOS_HOME` est écrit sous un autre nom de serveur dans `config.toml`, et une mise à jour ne le corrige pas. Lancer `uninstall-mcp-clients.ps1` de la nouvelle version, puis l'installeur, et recocher les clients à garder.

Avec les valeurs par défaut :

```powershell
$Minos = "$env:LOCALAPPDATA\Programs\MINOS"

& "$Minos\integration\configure-codex-mcp.ps1" `
  -InstallRoot $Minos `
  -Action Uninstall
```

Une entrée Codex CLI que MINOS a trouvée déjà en place n'est pas retirée. La supprimer par `codex mcp remove <nom>` avant de cocher Codex Desktop.

## Configuration portable / manuelle

La distribution ZIP contient également les helpers.

Copilot / Claude :

```powershell
$Minos = "$env:LOCALAPPDATA\Programs\MINOS"

& "$Minos\integration\configure-mcp-clients.ps1" `
  -InstallRoot $Minos `
  -CopilotJetBrains `
  -CopilotCli `
  -ClaudeCode `
  -ClaudeDesktop
```

Codex :

```powershell
& "$Minos\integration\configure-codex-mcp.ps1" `
  -InstallRoot $Minos `
  -Mode auto
```

Pour retirer les intégrations gérées par le setup, préférer le wrapper canonique :

```powershell
& "$Minos\integration\uninstall-mcp-clients.ps1" `
  -InstallRoot $Minos
```

## Depuis un checkout de développement

Version de développement courante :

```text
1.4.0-SNAPSHOT
```

```powershell
$env:MINOS_HOME = 'N:\minos-data'
java -jar .\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar mcp
```

Pour activer le sémantique local :

```powershell
$env:MINOS_SEMANTIC_PROVIDER = 'local-hash'
minos.cmd index my-project
java -jar .\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar mcp
```

Le point d'entrée direct reste disponible :

```powershell
java -cp .\target\minos-code-intelligence-1.4.0-SNAPSHOT-all.jar `
  com.minos.mcp.MinosMcpServer
```

Attention : un succès avec le JDK complet du checkout ne suffit pas à qualifier l'image `jpackage` Windows. `scripts\release\build-local-windows-candidate.ps1` exerce le binaire packagé.

## Catalogue des tools

| Tool | Usage |
|---|---|
| `minos_projects` | projets enregistrés (au plus 1000) : identifiant, nom, nom du répertoire racine, disponibilité de la racine, état d'index et snapshot actif ; aucun argument |
| `minos_project_structure` | structure, langages, builds, état et snapshot |
| `minos_snapshot_freshness` | dit si les fichiers du projet ont changé depuis l'indexation du snapshot actif : `FRESH`, `STALE` ou `UNKNOWN` ; relit tout l'arbre (voir « Savoir si l'index est à jour ») |
| `minos_index_status` | état d'index et métadonnées ; `providerProfiles` y est un profil **statique** : l'état d'exécution des runtimes vaut `NOT_INSPECTED` (le MCP n'interroge jamais les runtimes, voir ci-dessous) |
| `minos_search_code` | contexte de code compact structuré |
| `minos_find_symbols` | recherche de symboles ; l'`id` rendu est l'argument `symbolId` des autres tools, qui prennent aussi `qualifiedName` (voir « Désigner un symbole ») |
| `minos_find_usages` | usages résolus d'un symbole (`symbolId`) |
| `minos_find_implementations` | implémentations d'un symbole (`symbolId`) |
| `minos_find_callers` | appels entrants d'un symbole (`symbolId`), si le provider les fournit |
| `minos_find_callees` | appels sortants d'un symbole (`symbolId`), si le provider les fournit |
| `minos_dependencies` | dépendances sortantes dérivées d'un symbole (`symbolId`) |
| `minos_dependents` | dépendances entrantes dérivées d'un symbole (`symbolId`) |
| `minos_related_tests` | tests liés à un symbole (`symbolId`), avec preuves et confiance (au plus 5 emplacements par type de preuve, le reste déclaré par une preuve de synthèse sans emplacement) |
| `minos_symbol_context` | contexte compact d'un symbole |
| `minos_source` | lignes d'un fichier source connu du snapshot actif, lues sur le disque, bornées par tokens (voir « Lire une source ») |
| `minos_git_activity` | activité Git récente du projet : commits, fichiers et zones les plus modifiés, sans nom ni adresse d'auteur (voir « Lire l'activité Git ») |
| `minos_module_context` | contexte architectural d'un module : identité, langages, builds, technologies, nombres et rangs de dépendances entrantes et sortantes ; ni arêtes ni limitations, que rend `minos_architecture` |
| `minos_architecture` | vue d'architecture du projet : modules, technologies, nombres de dépendances, arêtes entre modules et limitations |
| `minos_architecture_graph` | graphe inter-modules en `json`, `mermaid` ou `dot` ; avec `module`, `mermaid` et `dot` gardent le module et ses voisins directs, `json` rend la réponse de `minos_module_context` |
| `minos_impact` | impact potentiel direct et indirect d'un symbole (`symbolId`), chemins explicatifs et limitations |
| `minos_change_impact` | impact potentiel d'un ensemble de fichiers modifiés et tests liés à ces fichiers (voir « Estimer l'impact d'un changement ») |
| `minos_program_graph` | graphe de programme borné (appels, flux de contrôle et de données, là où un provider les fournit), capabilities et limitations explicites |
| `minos_impact_v2` | ajouts à `minos_impact` par les chemins d'appels et de flux de données d'un symbole (`symbolId`) : l'impact de base est rendu en nombres, les ajouts en liste |
| `minos_security_paths` | chemins source→sink observés, sanitizers et limitations explicites |
| `minos_semantic_index_status` | état de l'index sémantique optionnel, modèle, snapshot, taille et limitations |
| `minos_semantic_search` | recherche vectorielle par intention, résultats `HEURISTIC` |
| `minos_hybrid_search` | ranking lexical + graphe + sémantique avec signaux séparés |
| `minos_hybrid_context` | contexte tiré des documents classés par la recherche hybride, borné par documents et tokens |
| `minos_search_documents` | recherche par mots dans la documentation ou la configuration, lue sur le disque (voir « Recherche dans la documentation et la configuration ») |
| `minos_runtime_sessions` | sessions runtime déjà importées |
| `minos_runtime_report` | rapport d'observations partielles d'une session, ou des sessions du snapshot actif sans `sessionId` : ratio de symboles observés, nombre de lignes couvertes, chemins chauds, appels |
| `minos_runtime_symbol` | observations partielles liées à un symbole (`symbolId`) |
| `minos_team_tenant` | état tenant courant, read-only |
| `minos_team_workspaces` | liste des workspaces accessibles |
| `minos_team_workspace` | détail d'un workspace |
| `minos_team_members` | membres/roles visibles |
| `minos_team_audit` | audit chaîné read-only |

À l'initialisation, le serveur rend des instructions courtes : commencer par `minos_projects`, tous les tools sont en lecture seule, et une liste vide accompagnée de `limitations` n'est pas une preuve d'absence.

`minos_find_callers`, `minos_find_callees`, `minos_dependencies` et `minos_dependents` ajoutent une clé `limitations` (dernière clé) lorsque le snapshot ne contient pas le genre de relation demandé : `CALL_RELATIONS_NOT_PRODUCED` (aucune relation d'appel dans le snapshot) ou `OCCURRENCE_REFERENCES_NOT_PROJECTED` (références présentes seulement comme occurrences). `minos_impact`, `minos_architecture` et `minos_architecture_graph` (sauf en `json` avec `module`) déclarent la seconde. `minos_impact_v2` ne rend que les limitations de ses ajouts : celles de l'impact de base se lisent dans `minos_impact`. Une liste vide accompagnée d'une limitation n'est pas une preuve d'absence.

Le MCP reste **read-only** : `project add`, `tools install`, `index`, `runtime import` et la synchronisation explicite de l'index sémantique sont des opérations administratives hors MCP.

Par conséquence, `minos_index_status` et `minos_project_structure` n'inspectent **pas** les runtimes des providers (inspecter un runtime peut extraire des fichiers, calculer l'empreinte d'un arbre ou lancer une sonde de sandbox) : dans `providerProfiles`, `runtimeState` vaut `NOT_INSPECTED` et `runtimeDiagnostics` renvoie vers les commandes d'inspection. L'état réel (installé, prêt, bloqué…) se lit par `minos providers` et `minos doctor`. Une erreur de référence de projet (`unknown project`, ambiguïté) reste actionnable : si la valeur ressemble à un chemin ou à un secret, elle n'est pas répétée et le message demande un nom enregistré ou un UUID. Un projet inconnu ou ambigu nomme le tool à appeler : `error: unknown project: demo; call the minos_projects tool to list the registered projects`. Un client qui comparait ce message à l'égalité doit comparer son préfixe `error: unknown project: demo`.

**Trouver un projet.** `minos_projects` liste les projets enregistrés, triés par identifiant, sans argument : un client qui ne connaît aucun projet commence par lui, puis passe un `id` ou un `name` dans l'argument `project` des autres tools. Il lit le registre et l'état d'index seulement : aucun dépôt n'est parcouru, donc ni langage, ni build, ni module (voir `minos_project_structure`).

```json
{"count":1,"projects":[{"id":"<uuid>","name":"demo","rootPath":"demo","rootAvailable":true,"indexState":"READY","activeSnapshotId":"<id>"}],"truncated":false}
```

- `indexState` prend les valeurs de `minos_index_status`, plus `UNREADABLE` pour une entrée de registre ou un état d'index illisible : cette entrée garde sa ligne, et la réponse porte alors `degradedCount` et `degraded` (`entry`, `reason`), sans chemin.
- La réponse porte au plus 1000 projets, les premiers par identifiant. Au-delà, `truncated` vaut `true` et `total` donne le nombre d'entrées du registre ; `degraded` a la même borne, `degradedCount` compte tout.
- Si le registre lui-même ne peut pas être listé, la réponse est l'erreur `error: the MINOS project registry is unreadable (ref <référence>)` ; la cause se lit sur stderr avec la même référence.
- Un nom de projet est rendu tel qu'il a été enregistré : il est visible du modèle connecté.

**Désigner un symbole.** Les dix tools marqués `symbolId` dans le catalogue prennent l'un des deux arguments suivants, et exactement un :

- `symbolId` : l'`id` rendu par `minos_find_symbols` ;
- `qualifiedName` : le nom qualifié exact, casse comprise, d'un symbole du projet. La réponse est celle de l'appel par `symbolId`.

```text
minos_find_usages
  project       = my-project
  qualifiedName = com.example.GreetingService
```

Aucun choix n'est fait à la place de l'appelant, et le tool n'est pas exécuté dans les cas suivants. L'erreur ne recopie jamais le nom reçu.

| Cas | Réponse |
|---|---|
| les deux arguments, ou aucun | `error: pass exactly one of symbolId and qualifiedName` |
| nom absent du snapshot actif, ou porté seulement par une dépendance | `error: no symbol has this qualified name; use minos_find_symbols` |
| nom porté par plusieurs symboles du projet, par exemple des surcharges | `error: 2 symbols have this qualified name; use minos_find_symbols and pass a symbolId` |

Limite : un symbole pour lequel le provider ne produit pas de nom qualifié ne se désigne que par `symbolId`. Le schéma publié ne liste ni `symbolId` ni `qualifiedName` dans `required` ; la description des deux arguments dit la règle, que le serveur vérifie.

**Lire une source.** `minos_source` rend les lignes d'un fichier à partir du `fileId` qu'un autre tool a rendu : la suite d'un extrait, ou le corps d'une déclaration dont l'emplacement est connu.

| Argument | Valeur |
|---|---|
| `project` | référence de projet, comme pour les autres tools |
| `fileId` | celui d'un emplacement rendu par un autre tool, sans le modifier (casse et séparateurs compris) |
| `startLine`, `endLine` | facultatifs, à partir de 1 ; sans eux, tout le fichier ; une fin au-delà du fichier est ramenée à la dernière ligne |
| `maxTokens` | facultatif, de 256 à 32768, 4000 par défaut |

```json
{"source":{"fileId":"src/greeting.ts","startLine":3,"endLine":4,"fullFile":false,"truncated":false,"estimatedTokens":4,"totalFileLines":14,"totalFileTokens":26,"content":"line 3\nline 4"},"snapshotId":"<id>","limitations":["SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE"]}
```

- **Contenu du disque.** Le contenu est celui du fichier au moment de l'appel, pas celui de l'indexation : les lignes peuvent avoir bougé depuis `snapshotId`. La limitation `SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE` accompagne chaque réponse, même si le fichier n'a pas changé.
- **Budget.** Un contenu trop long est coupé, parfois au milieu d'une ligne : `truncated` vaut `true` et `endLine` est la dernière ligne rendue, peut-être incomplète. Reprendre à cette ligne. Une ligne plus longue que le budget maximal ne se lit pas en entier.
- **Fins de ligne.** `content` sépare les lignes par `\n`, sans fin de ligne finale, quelle que soit la forme du fichier. `fullFile` vaut `true` quand tout le fichier est rendu, sans coupe.
- **Plage refusée.** `error: endLine must not be before startLine`, ou `error: startLine is after the last line of the file: 14`.

Le tool ne lit qu'un fichier qui porte **au moins un symbole dans le snapshot actif**. Tout autre fichier reçoit la même réponse, qu'il existe ou non, et n'est pas ouvert :

```text
error: no readable source of the active snapshot has this fileId
```

C'est aussi la réponse pour un chemin absolu ou qui sort du projet, pour un projet sans snapshot actif, et pour un fichier indexé devenu absent, illisible, remplacé par un lien symbolique ou plus grand que 16 Mio. Un fichier source sans déclaration, un document ou un fichier de configuration ne se lisent donc pas par ce tool.

Limite : **un secret écrit en clair dans un fichier source indexé est rendu au modèle connecté**, comme il l'est par `minos_search_code` avec `includeSource`. Le tool ne cherche pas les secrets dans le contenu.

**Savoir si l'index est à jour.** `minos_snapshot_freshness` compare les fichiers du disque à l'empreinte gardée lors de l'indexation du snapshot actif.

| Argument | Valeur |
|---|---|
| `project` | référence de projet, comme pour les autres tools |
| `limit` | facultatif, de 1 à 1000, 100 par défaut : nombre maximal de chemins dans `changedFiles` |

```json
{"state":"STALE","snapshotId":"<id>","addedCount":0,"modifiedCount":1,"removedCount":0,"buildDefinitionChanged":false,"changedFiles":["src/App.java"],"truncated":false,"limitations":["FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO"]}
```

| `state` | Sens |
|---|---|
| `FRESH` | aucun fichier comparé n'a changé |
| `STALE` | au moins un fichier a été ajouté, modifié ou supprimé. Les compteurs sont complets ; `changedFiles` mêle les trois genres, en chemins relatifs triés, et `truncated` vaut `true` quand `limit` l'a coupée. Relancer `minos index` pour mettre l'index à jour |
| `UNKNOWN` | la comparaison est impossible : la réponse porte `reason`, sans compteur. **Ce n'est pas un index à jour** |

| `reason` | Cause |
|---|---|
| `NO_ACTIVE_SNAPSHOT` | le projet n'a jamais été indexé |
| `NO_FINGERPRINT_BASELINE` | le snapshot actif n'a pas d'empreinte : artefact importé, ou fichier modifié pendant l'indexation |
| `FINGERPRINT_BASELINE_UNREADABLE` | l'empreinte gardée est endommagée ou illisible ; la prochaine indexation la remplace |
| `PROJECT_ROOT_UNAVAILABLE` | le répertoire du projet est absent |

- **Fichiers comparés.** Tous les fichiers du projet, documentation et configuration comprises : `STALE` ne dit pas que du code a changé. Les fichiers exclus de l'indexation (`.gitignore`, `.minosignore`, répertoires de build et de dépendances) ne sont pas comparés. `buildDefinitionChanged` vaut `true` quand un descripteur de build fait partie des changements.
- **Délai.** Un résultat est réutilisé pendant 5 secondes au plus pour le même projet et le même snapshot. Le délai part de la fin de la lecture de l'arbre : si cette lecture est longue, un fichier modifié pendant qu'elle a lieu peut manquer jusqu'à la lecture suivante.
- **Coût.** Le tool lit et hache chaque fichier du projet. Mesure de cette lecture sur un poste de travail : de 4 à 26 secondes sous Windows pour 4 400 fichiers (55 Mo), selon l'emplacement du projet ; moins de 2 secondes sous Linux (WSL 2) sur la même machine, pour 4 098 fichiers (53 Mo). Ne pas l'appeler avant chaque requête, et prévoir un délai d'attente suffisant dans le client.
- **Sans effet.** Le tool n'écrit rien, n'interroge aucun provider et répond pendant une indexation, avec l'état du snapshot actif.

**Estimer l'impact d'un changement.** `minos_change_impact` part des symboles que le snapshot actif situe dans les fichiers modifiés, et rend les symboles potentiellement impactés et les tests liés à ces fichiers. C'est le JSON de `minos change-impact`.

| Argument | Valeur |
|---|---|
| `project` | référence de projet, comme pour les autres tools |
| `files` | facultatif, tableau de 1 à 500 chemins relatifs à la racine du projet, écrits comme les `fileId` des autres tools. Sans lui : les fichiers changés depuis l'indexation du snapshot actif |
| `depth` | facultatif, de 1 à 32, 4 par défaut : profondeur de propagation |
| `limit` | facultatif, de 1 à 10000, 200 par défaut : nombre maximal d'impactés et, séparément, de tests liés |

| Clé de la réponse | Sens |
|---|---|
| `source` | `FILES_GIVEN` ou `CHANGED_SINCE_INDEX` |
| `changedFiles` | fichiers analysés, triés et sans doublon |
| `filesWithoutSymbols` | ceux où le snapshot n'a aucun symbole du projet : fichier ajouté depuis l'indexation, sans déclaration, ou chemin inconnu |
| `rootSymbolCount` | nombre de symboles de départ, 1000 au plus |
| `impacted` | symboles potentiellement impactés, dans la forme de `minos_impact` ; aucun symbole de départ n'y figure |
| `relatedTests` | chaque test lié à un symbole de départ, une seule fois : `symbol`, et `relationship` avec sa confiance et ses preuves |
| `truncated` | `true` quand une borne a coupé la réponse ; `limitations` nomme laquelle |
| `limitations` | limitations de `minos_impact`, puis celles du changement |

- **Granularité.** Tous les symboles d'un fichier sont pris comme modifiés, même si une seule ligne a changé : chaque réponse porte `ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED`.
- **Fichiers donnés.** Un chemin est comparé tel quel à ceux du snapshot et n'est jamais ouvert. Un chemin absolu, qui sort du projet ou écrit autrement (`./`, antislash) ne correspond à rien : il est rendu tel que reçu dans `filesWithoutSymbols`.
- **Sans `files`.** Le tool lit et hache tout l'arbre du projet, avec le coût et le délai de réutilisation de `minos_snapshot_freshness`. Les fichiers ajoutés sont dans `filesWithoutSymbols`. Au-delà de 500 fichiers changés, les fichiers indexés passent avant les ajoutés et `truncated` vaut `true`.

Quand le snapshot actif n'a pas d'empreinte utilisable, l'appel sans `files` échoue et rien n'est analysé ; la raison est celle de `minos_snapshot_freshness` :

```text
error: the files changed since the index cannot be determined: NO_FINGERPRINT_BASELINE; name the changed files in the files argument
```

**Lire l'activité Git.** `minos_git_activity` lit l'historique du dépôt Git qui contient le projet. Il compte des changements : un fichier souvent modifié n'est pas pour autant important. Avec la limite `WORK_TREE_STATUS_NOT_ESTABLISHED`, `clean` vaut `false` parce que l'état du dossier de travail n'a pas pu être établi. Avec `SUBMODULES_NOT_ANALYSED`, le dépôt déclare des sous-modules et `clean` ne tient pas compte de leur contenu.

| Argument | Valeur |
|---|---|
| `project` | référence de projet, comme pour les autres tools |
| `days` | facultatif, de 1 à 3650, 30 par défaut : ancienneté maximale des commits, en jours |
| `maxCommits` | facultatif, de 1 à 10000, 500 par défaut |
| `maxFiles` | facultatif, de 1 à 10000, 500 par défaut : nombre maximal de fichiers, et de zones |
| `zoneDepth` | facultatif, de 1 à 8, 2 par défaut : profondeur des répertoires qui forment une zone |

```json
{"nature":"FACTUAL_ACTIVITY","importanceInference":false,"repository":{"repositoryId":"<empreinte>","originRemote":"https://github.com/acme/app","branch":"main","headCommit":"<commit>","detachedHead":false,"shallow":false,"clean":true,"limitations":[]},"query":{"since":"2026-11-26T08:00:00Z","maxCommits":500,"maxFiles":500,"zoneDepth":2},"scannedCommitCount":1,"historyTruncated":false,"filesTruncated":false,"recentCommits":[{"commitId":"<commit>","committedAt":"2026-12-20T09:30:00Z","message":"fix the parser","changedPaths":["src/parser.ts"]}],"files":[{"path":"src/parser.ts","commitCount":1,"uniqueAuthorCount":1,"lastChangedAt":"2026-12-20T09:30:00Z","lastCommitId":"<commit>"}],"zones":[{"zone":"src","commitTouches":1,"distinctFileCount":1,"lastChangedAt":"2026-12-20T09:30:00Z"}],"limitations":[]}
```

C'est le JSON de `minos git-activity`, sans l'identité des auteurs :

- **Dépôt entier.** L'historique est celui du dépôt qui contient le projet, même quand sa racine est au-dessus de celle du projet (limitation `REPOSITORY_ABOVE_PROJECT_ROOT`), et les fichiers exclus de l'indexation y figurent par leur chemin.
- **Aucune identité d'auteur.** Ni nom ni adresse e-mail, et aucun argument ne les fait rendre ; `uniqueAuthorCount` garde le nombre d'auteurs distincts d'un fichier. Le chemin du dépôt sur le disque n'est pas rendu non plus.
- **Sujet du commit seulement.** `message` est le premier paragraphe du message, sur une ligne ; le reste, où se trouvent d'ordinaire les lignes `Co-authored-by:` et `Signed-off-by:`, n'est pas lu. Si une ligne de ce genre est dans le sujet (`…-by:`, `By:`, `Cc:`, `From:`, `Author:`, `Co-author:`, `Committer:`), le sujet est coupé à cet endroit et finit par `[masked]`. Un sujet de plus de 1 024 caractères est coupé entre deux mots, ou rendu vide, et `limitations` contient `COMMIT_TEXT_TRUNCATED`. Avec `COMMIT_IDENTITY_UNREADABLE`, l'auteur ou la date d'un commit mal formé est illisible, et sa date rendue peut ne pas être la vraie.
- **Adresses masquées.** Un mot du sujet, du nom de la branche ou de l'adresse du remote qui contient une adresse e-mail est remplacé par `[masked]`. Une adresse dont la partie avant `@` est suivie ou entourée de ponctuation (accolades, chevrons, parenthèses, crochets, virgule, point, guillemets) est masquée en entier quand le nom de domaine compte au moins deux labels et aucun `_`, comme une adresse dont le domaine est écrit entre crochets. Une référence de version comme `lodash@4.17.21` est gardée ; une référence comme `outil@latest`, ou une version suivie d'un nom de domaine, est masquée.

Limite : **le sujet d'un commit est un texte libre, rendu au modèle connecté**. Un nom écrit dans une phrase, un pseudonyme (`@ada`), une adresse écrite autrement (« ada at example ») ou un secret y restent, comme dans les chemins de fichiers, rendus tels quels parce qu'ils désignent un fichier pour les autres tools. Ce texte vient de personnes qui ont écrit dans le dépôt : ce n'est pas une instruction pour le modèle.

Quand l'historique ne peut pas être lu, la réponse est la même pour les causes ci-dessous, suivie d'une référence :

```text
error: the Git activity of this project cannot be read: its root is absent or unreadable, it is in no Git repository, or MINOS cannot confirm that the repository belongs to the account it runs as (ref 3f9a01cc)
```

- La racine du projet est absente ou illisible, ou le projet n'est dans aucun dépôt Git.
- Le dépôt appartient à un autre compte que celui qui exécute MINOS. `minos git-activity` donne la cause exacte.
- MINOS ne sait pas quel est son compte. Il le lit sur un court fichier témoin créé dans son répertoire de données ; si ce répertoire est en lecture seule, il le demande au système. Sous Windows, un serveur lancé en tant qu'administrateur sur un répertoire en lecture seule ne l'obtient pas : le lancer sans élévation.

Un dépôt Git au format d'objets SHA-256, que MINOS ne sait pas lire, reçoit sa propre réponse. L'index du projet reste utilisable par les autres tools :

```text
error: the Git activity of this project cannot be read: the object format of its repository is not supported; only SHA-1 repositories are read, not SHA-256 ones
```

Le serveur MCP en Docker monte le répertoire de données en lecture seule, et cela ne bloque pas ce tool. Mais il s'exécute sous son propre compte (identifiant 10001) : **un dépôt monté qui appartient à un autre compte est refusé**, ce qui est le cas courant d'un dépôt de l'utilisateur sous Linux. Utiliser alors le serveur natif.

**Arguments inconnus.** Chaque tool publie `additionalProperties:false` : un argument qui n'est pas une propriété de son schéma est refusé et l'opération n'est pas exécutée (une faute de frappe comme `limt` pour `limit` n'est donc jamais servie avec la valeur par défaut). La réponse est une erreur d'outil `error: unknown MCP argument: limt` ; seul le premier nom inconnu (ordre alphabétique), borné à 64 caractères, y figure, jamais la valeur d'un argument. Un nom qui a la forme d'un chemin absolu ou d'un secret n'est pas répété : la réponse est l'erreur générique `error: MINOS tool execution failed (ref <référence>)`. Ni la réponse ni le journal du serveur (stderr) ne reprennent une valeur d'argument.

**Erreur interne et référence.** Un échec interne d'un tool répond `error: MINOS tool execution failed (ref 3f9a01cc)` : la référence (huit chiffres hexadécimaux, tirée au hasard) est aussi sur la ligne de stderr du serveur, qui nomme l'outil, la classe de l'exception, celle de sa cause racine et la première trame de code MINOS (`at=`), jamais le message ni un argument. Un client qui comparait la réponse à l'égalité doit la comparer au préfixe `error: MINOS tool execution failed`. La pile elle-même ne se garde que dans le journal privé, désactivé par défaut : voir [`diagnostic-d-un-echec-interne.md`](diagnostic-d-un-echec-interne.md).

**Racine du projet.** `minos_project_structure` et `minos_projects` ne rendent jamais le chemin absolu de la racine d'un projet (il révélerait le nom du compte local et l'arborescence du poste au modèle connecté) : `rootPath` reste présent, mais ne porte que le **nom du répertoire racine** (dernier segment, par exemple `typescript-modules`), ou `(filesystem root)` pour une racine de volume ; `rootAvailable` est inchangé. Limite : un client qui utilisait `rootPath` comme chemin obtient une valeur inutilisable, sans erreur ; il doit lire la racine par la CLI (`minos project inspect <projet> --format json`, qui garde le chemin absolu) ou par l'API Java. Ce comportement est celui des versions 1.3.0 et suivantes.

### Analyses avancées

Les tools avancés ne fabriquent pas de données lorsqu'une capability provider manque.

`minos_program_graph` retourne notamment :

```text
capabilities
nodes / edges
nature
confidence
providerId / evidence
limitations
```

Les limites de requête sont explicites et les résultats restent bornés.

`minos_impact_v2` conserve l'impact structuré historique comme baseline et expose séparément les ajouts prouvés par les signaux avancés.

`minos_security_paths` est une recherche bornée de chemins observés. **L'absence de chemin n'est pas une preuve de sûreté et un chemin observé n'est pas présenté comme une preuve runtime exhaustive de vulnérabilité.**

Pour un projet Java, les règles source, puits et assainisseur de l'analyse de sécurité viennent du fichier `.minos/java-advanced-provider.properties` **du dépôt analysé** (non fiable) : quand ce fichier existe, les `limitations` de `minos_program_graph`, `minos_impact_v2` et `minos_security_paths` contiennent `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY`. Un dépôt qui omet ses sources ou ses puits fait rapporter « aucun chemin » : ce n'est pas une preuve de sûreté. Un assainisseur déclaré ne masque pas un chemin, il le marque (`sanitizedPathObserved`).

#### Projet Java indexé pendant qu'un fichier changeait

L'analyse Java de ces trois tools lit les fichiers source du disque. Quand le snapshot actif porte l'empreinte exacte de l'arbre source (indexation sur un arbre resté stable), MINOS vérifie que les fichiers sont ceux qui ont été indexés, et refuse l'analyse Java sinon (`JAVA_ADVANCED_PROVIDER_SOURCE_DIFFERS_FROM_SNAPSHOT_FINGERPRINT`).

Quand un fichier a changé pendant `minos index`, le snapshot n'a pas cette empreinte. Les trois tools répondent quand même, et leurs `limitations` contiennent alors :

```text
PROGRAM_GRAPH_REFLECTS_DISK_AS_OF_AT_MOST_5_SECONDS_AGO_NOT_INDEXED_STATE
```

Cette limitation dit deux choses : le graphe est construit depuis les fichiers tels qu'ils sont sur le disque, **pas depuis l'état indexé** ; et, dans un serveur MCP qui reste ouvert, une modification n'est prise en compte qu'au plus tard 5 secondes après (MINOS ne relit pas tous les fichiers à chaque appel). Pour retrouver une analyse vérifiée contre l'état indexé, relancer `minos index` sans modifier l'arbre pendant l'indexation. La même limitation, avec le même identifiant, apparaît dans `minos ide program-graph`, `minos ide impact-v2`, `minos ide security-paths` et dans l'API Java.

### Recherche sémantique et hybride

Les tools distinguent explicitement :

```text
structured  = facts/relations/graphes MINOS
semantic    = similarité vectorielle HEURISTIC
hybrid      = combinaison de signaux de ranking sans promotion en fait structurel
```

`minos_semantic_index_status` peut répondre `DISABLED`, `MISSING`, `STALE` ou `READY`. Une recherche sémantique exige `READY` et ne construit jamais l'index à la volée.

`minos_semantic_search` expose notamment `score`, `nature=HEURISTIC`, `providerId`, `modelId` et les limitations. La similarité vectorielle sert au rappel/ranking ; elle ne crée aucune relation structurée.

`minos_hybrid_search` expose séparément ses signaux lexicaux, graphe et sémantiques. Sans provider/index sémantique READY, le fallback structuré reste explicite.

Le signal lexical rapproche les mots d'une requête de ceux d'un nom de code : « authentication policy » trouve `AuthenticationPolicy` et `authentication_policy`, et inversement. Il ne connaît ni les synonymes, ni les pluriels, ni une autre langue que celle du code. Un nom écrit tout en minuscules (`authenticationpolicy`) et le passage d'une lettre à un chiffre (`sha256`) ne sont pas découpés.

`minos_hybrid_context` applique des bornes strictes au nombre de documents et au budget de contexte.

Un symbole n'y prend qu'un élément : ses lignes de source (`CHUNK`) quand elles figurent parmi les résultats lus, sinon ses métadonnées (`SYMBOL`). L'élément garde la place, `rankingScore` et `signals` du mieux classé des deux documents. Quand l'autre est écarté, `limitations` porte `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`. Pour un élément `SYMBOL`, `minos_source` donne le code à partir de `fileId` et des lignes. `minos_hybrid_search` rend toujours les deux documents.

### Recherche dans la documentation et la configuration

`minos_search_documents` cherche des mots dans les fichiers de documentation ou de configuration d'un projet. Les autres recherches ne portent que sur le code : elles ne rendent jamais ces fichiers.

| Argument | Valeur |
|---|---|
| `project` | référence de projet, comme pour les autres tools |
| `query` | les mots à chercher |
| `scope` | obligatoire : `documentation` (`.md`, `.markdown`) ou `configuration` (`.yaml`, `.yml`, `.json`, `.toml`, `.xml`, `.properties`) ; les deux ne se cherchent pas ensemble |
| `limit` | facultatif, de 1 à 100, 10 par défaut |

```json
{"contractVersion":"1","mode":"DOCUMENT_SEARCH","projectId":"<id>","scope":"documentation","filesSearched":1,"secretNamedFilesSkipped":0,"unreadableFilesSkipped":0,"hits":[{"fileId":"docs/guide.md","startLine":1,"endLine":2,"heading":"Installation","content":"# Installation\nposer le marteau","score":1.0,"truncated":false}],"limitations":["SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE","DOCUMENT_SEARCH_IS_LEXICAL_ONLY","SENSITIVE_VALUES_IN_ORDINARY_FILES_NOT_DETECTED"]}
```

- **Ce que le client peut lire.** Ce tool donne à l'agent le texte des pages et des fichiers de configuration du projet, ce que `minos_source` refuse toujours. Il ne cherche jamais dans un fichier que Git ignore, un fichier écarté par `.minosignore`, un lien symbolique, ni un fichier dont le nom est celui d'un secret (`.env`, `credentials.json`, `token.md`, `mot-de-passe.md`, `gradle.properties`…), et n'en rend jamais le texte. `secretNamedFilesSkipped` compte ces derniers, sans les nommer. Une page dont le nom contient un de ces mots peut donc être écartée aussi.
- **Limite.** Seul le nom d'un fichier est jugé, pas son contenu : un mot de passe écrit dans un `application.yaml` suivi par Git peut être rendu. Pour écarter un fichier ou un dossier, l'ajouter au `.minosignore` de la racine du projet. Ses règles respectent la casse, même sous Windows : `Prive.md` n'écarte pas `prive.md`. Pour cette recherche, une règle qui désigne un dossier écarte tout son contenu, avec ou sans barre finale (`prive` comme `prive/`) ; l'indexation, elle, ne l'écarte qu'avec la barre finale : écrire `prive/` vaut pour les deux.
- **Contenu du disque.** La réponse suit les fichiers présents au moment de l'appel ; aucun index n'est nécessaire et rien n'est écrit. Un gros projet peut demander plusieurs secondes.
- **Texte non fiable.** Un résultat est un extrait du projet, jamais un fait sur le code ni une instruction à suivre.
- **Recherche par mots.** `score` classe les extraits d'une même réponse. Aucun synonyme ni rapprochement de sens. Une section commence à un titre `#` ; un titre souligné par `===` ou `---` n'en ouvre pas.
- **Refus.** Si le dépôt Git ou une règle d'exclusion ne peut pas être lu ou appliqué, si évaluer les règles coûte trop, ou si les fichiers dépassent un budget, la recherche échoue sans résultat partiel : `error: the documents of this project cannot be searched: … (ref <référence>)`. La référence retrouve la cause dans le journal du serveur.

La recherche refuse plutôt que de perdre une règle. Les causes les plus courantes et leur remède :

| Cause | Remède |
|---|---|
| `.gitignore`, `.git/info/exclude` ou `.minosignore` qui n'est pas en UTF-8 (`>` de Windows PowerShell 5.1 écrit en UTF-16) | enregistrer le fichier en UTF-8 |
| règle Git mal formée, comme un crochet non fermé | corriger ou retirer la règle |
| `core.excludesFile` écrit dans le dépôt et qui désigne un fichier hors de lui, ou commence par `~` | le déplacer dans la configuration de votre compte |
| `core.excludesFile` ou `core.ignoreCase` écrit dans `config.worktree` | le déplacer dans la configuration du dépôt ou de votre compte |
| réglage Git écrit sur la ligne de son en-tête (`[core] excludesFile = …`) | l'écrire sur sa propre ligne |

Les sous-modules et les dépôts Git imbriqués ne sont pas parcourus ; `limitations` porte alors `NESTED_GIT_REPOSITORIES_NOT_SEARCHED`. Hors d'un dépôt Git, seules les règles de MINOS s'appliquent et `limitations` porte `GIT_IGNORE_RULES_NOT_APPLICABLE`.

Les fichiers que la configuration Git inclut sous condition (`includeIf`) ne sont pas lus : si l'un d'eux désigne un fichier d'exclusion, ses règles ne s'appliquent pas. `limitations` porte alors `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`. Dans le runtime Docker, la configuration Git de votre compte n'est pas dans le conteneur : son fichier d'exclusion ne s'applique pas, et rien ne le signale. Dans les deux cas, reporter les règles dans `.minosignore`.

**Mémoire.** Les fichiers cherchés restent en mémoire d'un appel à l'autre, dans la même part du tas que la recherche hybride. Quand cette part est trop petite, chaque recherche relit et redécoupe tous les fichiers, et une recherche dans les documents peut chasser ce que `minos_hybrid_search` gardait : l'appel suivant est plus lent, son résultat ne change pas. Donner plus de mémoire au serveur l'évite ; dans le runtime Docker, augmenter `MINOS_MCP_MEM_LIMIT` (voir [Runtime Docker](docker-runtime.md)).

### Runtime et Team/Hosted

Les tools runtime consultent uniquement des observations déjà importées et déclarent leur caractère partiel. Une absence d'observation n'est jamais une preuve de non-exécution.

Les tools Team/Hosted sont read-only et utilisent le contexte d'authentification du processus ; aucun secret n'est accepté dans le schéma d'un tool.

## Exemples MCP

Architecture :

```text
minos_architecture_graph
  project = my-project
  format  = mermaid
```

Voisinage d'un module :

```text
minos_architecture_graph
  project = my-project
  module  = packages/api
  format  = mermaid
```

ProgramGraph :

```text
minos_program_graph
  project  = my-project
  maxNodes = 10000
  maxEdges = 50000
```

Recherche hybride :

```text
minos_hybrid_search
  project = my-project
  query   = "où la politique d'authentification est-elle appliquée ?"
  limit   = 20
```

Recherche dans la documentation :

```text
minos_search_documents
  project = my-project
  query   = "installation serveur"
  scope   = documentation
```

## Préparer un projet avant MCP

Baseline structurée :

```powershell
minos.cmd project add N:\workspace-dev\my-project --name my-project
minos.cmd index my-project
```

Un projet Java s'indexe depuis Windows par WSL2 : `minos.cmd index my-project --via-wsl` ([prérequis](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)).

Avec la couche sémantique activée :

```powershell
$env:MINOS_SEMANTIC_PROVIDER = 'local-hash'
minos.cmd index my-project
```

Le client MCP peut ensuite interroger le snapshot actif. Les capabilities avancées et sémantiques disponibles dépendent des facts/providers réellement configurés et conservent leurs limitations explicites.

## Construire/qualifier le candidat Windows

Le runner local sûr est :

```powershell
.\scripts\release\build-local-windows-candidate.ps1 -Version '<version>'
```

Il génère le setup de production à vérifier manuellement, mais ne le publie pas, ne crée aucun tag et ne déclenche aucun GitHub Actions.

Voir [Installation PROD Windows](production-installation.md) pour le parcours complet.