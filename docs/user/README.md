# Guide utilisateur MINOS

Ce guide s'adresse à une personne qui veut **installer, alimenter et interroger MINOS sans modifier son code source**.

Le parcours utilisateur normal commence par une **GitHub Release Windows**. Il ne faut pas cloner le dépôt MINOS ni lancer Maven pour installer le produit.

## Trouver une information en moins d'une minute

| Je veux... | Ouvrir directement |
|---|---|
| Installer / mettre à jour / désinstaller MINOS | **[Installation PROD Windows](production-installation.md)** |
| Utiliser MINOS directement dans IntelliJ | **[Plugin IntelliJ](intellij-plugin.md)** |
| **Voir le graphe d'architecture** | **[Visualiser le graphe d'architecture](architecture-graph.md)** |
| Comprendre `--format text/json/mermaid/dot` | [Référence CLI](cli.md) |
| Connecter Copilot, Claude ou Codex à MINOS par MCP | [Serveur MCP](mcp.md) |
| Comprendre / lancer l'indexation automatique | [Indexation autonome](autonomous-indexing.md) |
| Activer le retrieval sémantique learned local | [Semantic Retrieval 2.0](../developer/semantic-retrieval-2.md) |
| Parcourir l'index sémantique dans un navigateur, en lecture seule | [Explorer l'index sémantique](semantic-explorer.md) |
| Indexer C/C++, C#, Go ou Rust | [Providers polyglottes qualifiés avec contraintes](polyglot-providers.md) |
| Indexer une révision GitHub/GitLab exacte | [Remote & Distributed Indexing](remote-indexing.md) |
| Lire le contenu de l'index sémantique PostgreSQL du runtime Docker | [Inspecter PostgreSQL avec pgAdmin](inspecter-postgresql-avec-pgadmin.md) |
| Importer et lire des observations runtime partielles | [Runtime & Dynamic Intelligence](runtime-intelligence.md) |
| Administrer des espaces partagés opt-in | [Team / Hosted Mode](team-hosted-mode.md) |
| Utiliser MINOS depuis Java | [API Java locale](java-api.md) |
| Exporter vers NEXUS | [Intégration NEXUS](nexus.md) |
| **Configurer MINOS** : stockage, PostgreSQL, modèle sémantique, mémoire, journal | [Configurer MINOS](configuration.md) |
| Diagnostiquer un problème | [Dépannage](troubleshooting.md) |
| Retrouver la cause d'une erreur interne opaque | [Diagnostiquer un échec interne](diagnostic-d-un-echec-interne.md) |
| Développer MINOS depuis les sources | [Installation depuis les sources](installation.md) |

### Je veux juste voir mon graphe maintenant

MINOS propose deux façons complémentaires de visualiser l'architecture :

- **dans IntelliJ**, via la Tool Window du [plugin MINOS](intellij-plugin.md) ;
- **hors IDE**, en exportant le graphe en JSON, Mermaid ou Graphviz DOT.

```powershell
# Données du graphe
minos.cmd architecture my-project --format json

# Source Mermaid
minos.cmd architecture my-project --format mermaid |
  Set-Content .\architecture.mmd -Encoding utf8

# Source Graphviz DOT
minos.cmd architecture my-project --format dot |
  Set-Content .\architecture.dot -Encoding utf8
```

Pour savoir **quoi ouvrir ensuite, comment obtenir un SVG/PNG, comment filtrer un gros projet et comment diagnostiquer un graphe vide**, utiliser la page dédiée :

**→ [Visualiser le graphe d'architecture MINOS](architecture-graph.md)**

---

## Parcours recommandé

```text
GitHub Release
   ↓
MINOS-<version>-windows-x64-setup.exe
   ↓
installation Windows
   ├── runtime Java MINOS
   ├── CLI
   ├── PATH utilisateur optionnel
   ├── plugin IntelliJ optionnel
   ├── backend MCP, un seul choix : natif, Docker ou aucun
   └── intégrations des clients IA optionnelles
        ├── Copilot JetBrains / IntelliJ
        ├── Copilot CLI
        ├── Claude Code
        ├── Claude Desktop
        └── OpenAI Codex
   ↓
minos doctor
   ↓
minos tools install <provider>
   ↓
minos project add <path> --name <name>
   ↓
minos index <name>
   ↓
CLI / IntelliJ / API Java / MCP / NEXUS
```

Le `setup.exe` est le **canal recommandé** pour un poste Windows. Le ZIP reste disponible comme distribution **portable / automatisation / diagnostic**. Le plugin IntelliJ est, lui, distribué sous forme de ZIP installable depuis l'IDE.

L'étape `minos tools install <provider>` ne sert qu'aux indexeurs que l'installation n'embarque pas (accès réseau requis) : la distribution Windows complète livre scip-java et scip-typescript et les amorce sans réseau ([§2 bis](production-installation.md)). Sous Windows natif, elle est refusée pour scip-java.

L'utilisateur normal ne prépare plus `index.scip` manuellement. `minos index <project>` découvre le projet, sélectionne le provider qualifié, calcule la portée d'indexation, exécute le provider puis promeut le nouveau snapshot de manière atomique. Le plugin IntelliJ réutilise exactement ce lifecycle lorsqu'il déclenche une indexation ou un reindex.

---

## 1. Installer MINOS

Commencer ici :

**[Installation PROD Windows](production-installation.md)**

Le guide couvre :

- téléchargement depuis GitHub Releases ;
- `setup.exe` recommandé et ZIP portable ;
- différence release stable / pre-release ;
- vérification SHA-256 ;
- installation utilisateur sans droits administrateur ;
- ajout de MINOS au `PATH` ;
- choix d'un seul backend MCP dans le setup : natif, Docker (Docker Desktop déjà démarré) ou aucun ;
- choix optionnel des clients IA à connecter ;
- GitHub Copilot JetBrains / CLI, Claude Code, Claude Desktop et Codex ;
- emplacement du programme et de `MINOS_HOME` ;
- premier démarrage ;
- providers qualifiés Java, TypeScript, Python, C/C++, C#, Go et Rust, avec leurs contraintes de plateforme ;
- premier projet et visualisation du graphe ;
- mise à jour, rollback et désinstallation ;
- publication d'une release pour les mainteneurs.

Le parcours `git clone` / Maven est volontairement séparé dans [Installation depuis les sources](installation.md).

Pour installer l'intégration IDE native après MINOS : **[Plugin IntelliJ — installation et configuration](intellij-plugin.md)**.

---

## 2. Démarrage rapide après installation

Dans un nouveau PowerShell :

```powershell
minos.cmd --version
minos.cmd doctor
minos.cmd tools list
minos.cmd ide handshake --format json
```

Un projet Java s'indexe depuis Windows par WSL2 : préparer la distribution ([§2 ter](production-installation.md#2-ter-indexer-un-projet-java-depuis-windows-par-wsl2)), puis ajouter `--via-wsl` à `minos.cmd index`. `tools install scip-java` est refusé sous Windows natif.

Puis :

```powershell
minos.cmd project add N:\workspace-dev\my-project --name my-project
minos.cmd inspect my-project
minos.cmd index my-project --dry-run
minos.cmd index my-project
minos.cmd index-status my-project
minos.cmd search my-project GreetingPort --format json
```

Pour voir le graphe de dépendances entre modules :

```powershell
minos.cmd architecture my-project --format json
minos.cmd architecture my-project --format mermaid
minos.cmd architecture my-project --format dot
```

**Guide dédié : [Visualiser le graphe d'architecture](architecture-graph.md).**

Dans IntelliJ, la Tool Window **MINOS** fournit le statut projet/provider/snapshot, le graphe, l'impact, les tests liés, l'activité Git factuelle et les actions d'indexation. Les capabilities Program Graph / Impact v2 / security paths / semantic / hybrid sont négociées via le protocole `minos-ide` v1 et restent dépendantes des facts/providers réellement disponibles. Voir [Plugin IntelliJ](intellij-plugin.md).

---

## 3. Retrieval sémantique learned local — M23

La couche sémantique est **désactivée par défaut**. Sans embeddings, MINOS conserve les facts structurés et le retrieval lexical/graph.

### Référence déterministe

```powershell
$env:MINOS_SEMANTIC_PROVIDER='local-hash'
```

`local-hash` sert à valider le pipeline. Il est local et déterministe mais **n'est pas un modèle learned**.

### Modèle learned local

M23 peut utiliser un modèle d'embeddings déjà installé et servi localement par Ollama :

```powershell
$env:MINOS_SEMANTIC_PROVIDER='ollama'
$env:MINOS_SEMANTIC_MODEL='<model-local>'
$env:MINOS_SEMANTIC_DIMENSIONS='<dimensions>'
$env:MINOS_SEMANTIC_ENDPOINT='http://127.0.0.1:11434/api/embed' # optionnel
$env:MINOS_SEMANTIC_TIMEOUT_SECONDS='30'                        # optionnel
```

Règles importantes :

- MINOS **ne télécharge pas** le modèle ;
- l'endpoint intégré est **loopback-only** ;
- le modèle et ses dimensions doivent être explicitement cohérents ;
- changer provider/modèle/dimensions invalide l'ancien index et déclenche un rebuild sûr ;
- les résultats sémantiques restent `HEURISTIC` ;
- une similarité vectorielle ne devient jamais une relation de code ;
- le backend reste un scan cosine exact tant qu'une mesure ne justifie pas un ANN.

Le store écrit `index-v3.bin` en float32 et lit encore les anciens `index-v1.bin` et `index-v2.bin`, remplacés à la prochaine écriture de l'index. Les snapshots structurés ne sont pas modifiés par cette migration.

Pour le contrat détaillé et la qualification Recall@3/MRR/nDCG@3 : [Semantic Retrieval 2.0](../developer/semantic-retrieval-2.md).

---

## 4. MCP natif et MCP Docker

Le `setup.exe` propose un choix exclusif : **MCP natif Windows** (recommandé), **MCP Docker** ou **ne pas configurer maintenant**. Un seul backend est actif à la fois. Les clients IA utilisent le même point d'entrée dans les deux modes :

```text
command = <installation>\app\minos.exe
args    = mcp
env     = MINOS_HOME=%LOCALAPPDATA%\MINOS\data
```

Le `setup.exe` peut enregistrer cette configuration dans les clients sélectionnés par l'utilisateur :

```text
GitHub Copilot — JetBrains / IntelliJ
GitHub Copilot CLI
Claude Code
Claude Desktop
OpenAI Codex
```

Avec le backend natif, Docker n'est nécessaire pour aucune de ces intégrations.

Si l'utilisateur choisit **MCP Docker** à la place du natif, le `setup.exe` configure, construit, démarre et valide ce runtime. Docker Desktop doit déjà être installé et démarré : MINOS ne l'installe pas, et le setup ne bascule pas vers le natif s'il ne répond pas. Il faut alors démarrer Docker ou revenir choisir un autre mode. Les projets s'exposent ensuite un par un : [Projets exposés au runtime Docker](docker-runtime.md#projets-exposés-au-runtime-docker).

Le MCP expose **37 tools read-only**. Le catalogue courant inclut notamment `minos_projects` (la liste des projets enregistrés), `minos_snapshot_freshness` (l'index est-il à jour avec les fichiers du disque), `minos_source` (les lignes d'un fichier source indexé), `minos_git_activity` (l'activité Git récente, sans identité d'auteur), `minos_change_impact` (l'impact et les tests liés de fichiers modifiés), `minos_architecture_graph`, `minos_program_graph`, `minos_impact_v2`, `minos_security_paths`, `minos_semantic_search`, `minos_hybrid_search`, `minos_hybrid_context`, `minos_search_documents` (les pages Markdown ou les fichiers de configuration, sur demande), `minos_runtime_sessions`, `minos_runtime_report`, `minos_runtime_symbol` et les cinq vues `minos_team_*`. La liste exacte est générée dans [`product-facts.md`](../developer/generated/product-facts.md).

Le plugin IntelliJ est distinct du MCP : il fonctionne sans LLM et ajoute une UX native, de la navigation et des actions locales d'administration. Les deux intégrations peuvent être installées simultanément.

---

## 5. Fonctionnalités principales

| Besoin | Commande / surface |
|---|---|
| Diagnostiquer l'installation | `doctor` |
| Négocier la compatibilité IDE | `ide handshake` |
| Gérer les providers | `tools list/install/verify` |
| Enregistrer un projet | `project add` ou bouton **Register** IntelliJ |
| Voir les projets | `project list` |
| Inspecter l'état | `inspect`, `index-status`, Tool Window IntelliJ |
| Indexer automatiquement | `index`, boutons **Index/Reindex Full** IntelliJ |
| Importer un SCIP explicitement | `import-scip` |
| Rechercher du contexte | `search` |
| Trouver un symbole | `find-symbol` |
| Lire un fichier source | `get-source` |
| Trouver les usages | `find-usages` ou menu contextuel IntelliJ |
| Implémentations/appels/dépendances | commandes relationnelles / actions IntelliJ |
| Trouver les tests liés | `related-tests` / action IntelliJ |
| Lire l'architecture | `architecture` |
| Voir l'architecture dans l'IDE | [Plugin IntelliJ](intellij-plugin.md) |
| **Voir/exporter le graphe** | `architecture --format json|mermaid|dot` — [guide](architecture-graph.md) |
| Vérifier des règles d'architecture | `architecture-check` — [guide](architecture-graph.md#vérifier-des-règles-darchitecture) |
| Rapprocher activité Git et centralité par module | `hotspots` — [guide](architecture-graph.md#rapprocher-activité-et-centralité) |
| Lire cycles, règles, activité et fraîcheur sur une page | `health` — [guide](architecture-graph.md#lire-la-santé-dun-dépôt) |
| Estimer un impact baseline | `impact` / action IntelliJ |
| Estimer l'impact de fichiers modifiés | `change-impact` / MCP |
| Voir ce qui a changé depuis un index précédent | `compare` — [guide](cli.md#comparer-deux-index) |
| Program Graph / Impact v2 / security paths | API Java avancée / MCP / IntelliJ selon capability |
| Semantic index / semantic & hybrid retrieval | API Java sémantique / MCP / IntelliJ, provider optionnel |
| Lire l'activité Git factuelle | `git-activity` / onglet Git Activity IntelliJ |
| Consommer depuis Java | `MinosApi` + APIs additives Provider/Advanced/Semantic |
| Lire le graphe depuis Java | `MinosApi.getArchitectureGraph` |
| Exposer MINOS à un agent | `minos mcp` |
| Lire le graphe depuis un agent | `minos_architecture_graph` / `minos_program_graph` |
| Exporter vers NEXUS | `nexus-export` + signaux sémantiques v2 |

---

## 6. Import SCIP manuel

Le chemin manuel est conservé pour le diagnostic ou pour un provider non piloté par MINOS :

```powershell
minos.cmd import-scip my-project `
  --file N:\temp\index.scip `
  --provider external-provider
```

`minos index --scip ...` reste temporairement accepté pour compatibilité mais est déprécié.

---

## 7. Où MINOS stocke ses données

Par défaut :

```text
programme        : %LOCALAPPDATA%\Programs\MINOS
MINOS_HOME       : %LOCALAPPDATA%\MINOS\data
intégrations MCP : %LOCALAPPDATA%\MINOS\mcp-client-integrations.json
Docker           : %LOCALAPPDATA%\MINOS\docker + docker-data
```

Les réglages du plugin IntelliJ sont stockés dans la configuration du projet IDE ; ils référencent le launcher MINOS et éventuellement `MINOS_HOME`, mais le plugin ne possède pas de copie des snapshots.

La séparation est volontaire : mettre à jour ou désinstaller le programme ne doit pas supprimer automatiquement les données persistantes.

---

## 8. En cas de problème

Commencer par :

```powershell
minos.cmd --version
minos.cmd doctor --format json
minos.cmd ide handshake --format json
minos.cmd project list --format json
```

Pour un problème de graphe :

```powershell
minos.cmd index-status my-project --format json
minos.cmd architecture my-project --format json
```

Pour un problème sémantique M23, vérifier en plus :

```powershell
$env:MINOS_SEMANTIC_PROVIDER
$env:MINOS_SEMANTIC_MODEL
$env:MINOS_SEMANTIC_DIMENSIONS
$env:MINOS_SEMANTIC_ENDPOINT
```

Puis consulter **[Visualiser le graphe — diagnostic rapide](architecture-graph.md#le-graphe-est-vide--diagnostic-rapide)**, **[Plugin IntelliJ — Dépannage](intellij-plugin.md#dépannage)** ou [Dépannage](troubleshooting.md).

Pour les intégrations MCP du setup :

```powershell
Get-Content "$env:LOCALAPPDATA\MINOS\mcp-clients.log" -Tail 200
```
