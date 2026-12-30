# MINOS — Code Intelligence Engine

**MINOS** construit une connaissance structurée, persistante, interrogeable et explicable d'un codebase pour les développeurs, outils et agents IA.

MINOS est **local-first**, multi-langages, indépendant des fournisseurs d'IA et capability-honest : une capacité absente ou non qualifiée n'est jamais présentée comme acquise.

## État courant

```text
C0 → M30                         ✅ terminés / intégrés
MINOS 1.0.0                      ✅ publiée le 1er août 2026 / immuable
MINOS 1.0.1                      ✅ publiée le 9 août 2026 / immuable
MINOS 1.1.0                      ✅ publiée le 27 août 2026 / immuable
MINOS 1.2.0                      ✅ publiée le 31 août 2026 / immuable
MINOS 1.3.0                      ✅ publiée le 10 novembre 2026 / immuable
ligne de développement           1.4.0-SNAPSHOT (<revision> du pom.xml)
M29 #107                         ✅ CLOSED / PR #108 merged
M30                              ✅ PR #110 + promotion #111 merged
hardening #113/#117              ✅ merged
readiness 1.0.1 #118/#119        ✅ merged / qualifiée
correctifs installateur #122–127 ✅ merged / qualifiés
#98 sandbox OS worker réelle     ✅ CLOSED / primitives Linux + Windows ; code non fiable refusé (fail-closed)
```

La dernière release est la **1.3.0**. Elle ramène le socle à Java 21, embarque les indexeurs dans le setup et le zip complet, indexe un projet Java depuis Windows par une distribution WSL2 (`--via-wsl`) et joint le plugin IntelliJ à la release : voir sa note, [`docs/user/release-notes/1.3.0.md`](docs/user/release-notes/1.3.0.md).

Le tag, le SHA et les assets de chaque release sont consignés dans [`docs/project/governance/STATUS.md`](docs/project/governance/STATUS.md), qui fait foi pour l'état courant. Voir aussi [`docs/project/governance/ROADMAP.md`](docs/project/governance/ROADMAP.md) et les [notes de version](docs/user/release-notes/).

### Livré sur `main`, pas encore dans une version publiée

| Capacité | État de qualification |
|---|---|
| [Explorateur de l'index sémantique](docs/user/semantic-explorer.md) (`explorer serve`) | Partielle : testé automatiquement sous Windows et Linux, parcours dans un navigateur incomplet ; service Docker non qualifié |
| [Carte 2D de l'index](docs/user/semantic-explorer.md) (`semantic projection prepare`) | Partielle : parcourue dans Chrome sous Windows seulement, mesurée sur des index synthétiques ; non supportée en Docker |
| [pgAdmin](docs/user/inspecter-postgresql-avec-pgadmin.md) à côté du PostgreSQL géré | Qualifié sur Docker Desktop sous Windows ; hôte Linux et PostgreSQL externe non supportés |
| [Impact de fichiers modifiés](docs/user/cli.md#impact-de-fichiers-modifiés) (`change-impact`) | Partielle : surestime, car tous les symboles d'un fichier comptent comme modifiés ; tests liés limités aux conventions reconnues |
| [Règles d'architecture](docs/user/architecture-graph.md#vérifier-des-règles-darchitecture) (`architecture-check`) | Partielle : juge les dépendances du graphe de modules seulement ; l'absence de violation ne prouve pas la conformité |
| [Activité et centralité par module](docs/user/architecture-graph.md#rapprocher-activité-et-centralité) (`hotspots`) | Partielle : demande un snapshot qui porte des modules et un dépôt Git lisible ; une liste tronquée est déclarée |
| [Santé d'un dépôt](docs/user/architecture-graph.md#lire-la-santé-dun-dépôt) (`health`) | Partielle : réunit les faits de `architecture-check`, de `hotspots` et de la fraîcheur, avec leurs limites ; ni note ni verdict ; une section qui manque dit pourquoi |
| [Comparer deux index](docs/user/cli.md#comparer-deux-index) (`compare`) | Partielle : éprouvée en TypeScript et en Java ; ni les corps de méthode ni les relations ne sont comparés ; seuls l'index actif et les deux précédents sont conservés |

## Capacités principales

MINOS sait notamment :

- découvrir projets, modules, langages et systèmes de build ;
- négocier et exécuter des providers/indexeurs qualifiés ;
- maintenir des snapshots structurés persistants ;
- rechercher symboles, occurrences, références et relations ;
- analyser architecture, dépendances, impact, tests liés et ProgramGraph ;
- exploiter Git et des workspaces multi-dépôts ;
- proposer un retrieval sémantique/hybride local optionnel ;
- importer des observations runtime partielles ;
- exposer le moteur via CLI, API Java, MCP STDIO, IntelliJ et export NEXUS ;
- exécuter le MCP en natif Windows ou dans le backend Docker autonome M29 ;
- stocker localement ou dans PostgreSQL/pgvector ;
- utiliser `disabled | local-hash | ollama` comme provider sémantique.

## Architecture

Le reactor Maven contient les modules métier, runtime/provider/storage et surfaces publiques, dont la racine de composition est `minos-bootstrap` ([ADR-0042](docs/architecture/adr/ARCH-0042-racine-de-composition.md)) ; `minos-app` est l'assemblage final distribué (lanceur, JAR ombré, backends optionnels). La documentation architecture détaillée est sous [`docs/architecture/`](docs/architecture/README.md).

```mermaid
flowchart TB
    SRC[Projet / dépôt] --> DISC[Discovery & provider negotiation]
    DISC --> IDX[Providers / indexeurs]
    IDX --> SNAP[Snapshots structurés]
    SNAP --> APP[MINOS application services]
    APP --> CLI[CLI]
    APP --> API[API Java]
    APP --> MCP[MCP STDIO]
    APP --> IDE[IntelliJ]
    APP --> NEXUS[NEXUS export]
    APP --> LOCAL[(Local storage)]
    APP --> PG[(PostgreSQL / pgvector)]
```

## Installation Windows

Le parcours utilisateur normal ne nécessite pas de cloner le dépôt, ni d'installer Java pour exécuter MINOS. Le setup embarque son runtime Java.

Le wizard propose deux niveaux :

```text
Standard — recommandé
Avancée
```

En mode avancé, trois axes restent indépendants :

```text
runtime MCP   : native | docker | none
stockage      : local | postgresql
sémantique    : disabled | local-hash | ollama
```

### Mode MCP

Le choix est exclusif :

```text
MCP natif Windows — recommandé
MCP Docker — isolation renforcée
Ne pas configurer maintenant
```

Si Docker est explicitement sélectionné mais indisponible, le wizard bloque. Il n'existe aucun fallback silencieux vers le natif.

Tous les clients IA utilisent toujours le même point d'entrée :

```text
command = <installation>\app\minos.exe
args    = mcp
env     = MINOS_HOME=<data-root>
```

Le routage `native|docker` reste derrière `minos.exe mcp` ; changer de backend ne réécrit pas les clients.

### Clients IA détectés

La page d'intégration expose séparément :

- GitHub Copilot — JetBrains / IntelliJ ;
- GitHub Copilot CLI ;
- Claude CLI / Claude Code ;
- Claude Desktop ;
- OpenAI Codex CLI ;
- OpenAI Codex Desktop.

Une case n'est activable que lorsque son intégration est réellement détectée. Le faux launcher `copilot` de VS Code est rejeté. Codex CLI et Codex Desktop sont présentés séparément mais utilisent une seule intégration MINOS nommée : le wizard interdit de sélectionner les deux simultanément.

### PostgreSQL / pgvector et Ollama

En Docker, MINOS peut gérer PostgreSQL/pgvector et Ollama sur le réseau interne du runtime avec volumes persistants. Aucun port public n'est nécessaire au query plane.

En mode natif, PostgreSQL et Ollama sont des services externes/localement existants fournis par l'utilisateur. Une base PostgreSQL externe non-loopback doit utiliser `sslmode=verify-full`; les credentials restent séparés de l'URL JDBC. MINOS ne prétend pas installer un binaire Ollama natif.

La page **Résumé de l'installation** indique avant le lancement : programme/data roots, backend MCP, stockage, provider sémantique, clients IA sélectionnés et composants Docker réellement gérés.

Guide complet : [`docs/user/production-installation.md`](docs/user/production-installation.md).

## Runtime Windows packagé

Le runtime Java embarqué est calculé depuis le fat JAR final :

```text
fat JAR
→ jdeps JDK 21
→ modules racines
→ jpackage
→ runtime/bin/java --list-modules
→ assertion java.xml
```

Depuis la 1.0.1, ce calcul évite le défaut `NoClassDefFoundError: org/w3c/dom/Node` de la 1.0.0.

## Sécurité et gates de release

Le hardening post-audit impose notamment :

- Jackson 2 et Jackson 3 sur des versions corrigées ;
- scan OSV bloquant sur les dépendances ;
- PostgreSQL/pgvector réel obligatoire sur le gate Linux ;
- CI sur PR puis sur les HEAD intégrés de `main` ;
- JaCoCo étendu aux responsabilités M29/M30 ;
- handshake MCP réel sur ZIP et setup installé ;
- build + Plugin Verifier IntelliJ ;
- smoke install/handshake/uninstall du setup Windows ;
- publication fail-closed sur provenance, tag, release, assets et checksums.

## Développement

Pré-requis principaux : JDK 21 et Maven Wrapper du dépôt.

```powershell
.\mvnw.cmd clean verify
```

Sous Linux :

```bash
./mvnw clean verify
```

macOS n'est pas qualifié : la CI ne teste que Windows et Linux.

La qualification Linux exige en plus un Docker utilisable pour les tests PostgreSQL/pgvector.

## Documentation

- état : [`docs/project/governance/STATUS.md`](docs/project/governance/STATUS.md)
- roadmap : [`docs/project/governance/ROADMAP.md`](docs/project/governance/ROADMAP.md)
- architecture : [`docs/architecture/README.md`](docs/architecture/README.md)
- ADR : [`docs/architecture/adr/README.md`](docs/architecture/adr/README.md)
- installation Windows : [`docs/user/production-installation.md`](docs/user/production-installation.md)
- Docker runtime : [`docs/user/docker-runtime.md`](docs/user/docker-runtime.md)
- dernière release (1.3.0) : [`docs/user/release-notes/1.3.0.md`](docs/user/release-notes/1.3.0.md)
- notes de version : [`docs/user/release-notes/`](docs/user/release-notes/)

## Sandbox worker OS

L'issue **#98** est **fermée / completed** depuis le **9 août 2026** sur le plan des **primitives** : les backends `LinuxBubblewrapWorkerSandboxBackend` (`bubblewrap`/namespaces, job cgroup v2) et `WindowsAppContainerWorkerSandboxBackend` (AppContainer + Job Object) existent et sont testés. En revanche, la **qualification pour du code non fiable est refusée par décision** ([ADR 0041](docs/project/history/adr/0041-indexation-distante-de-code-non-fiable.md), 2026-09-26) : le quota d'écriture disque (octets/entrées) reste supervisé par MINOS (`SUPERVISED_HARD_KILL`), pas appliqué par l'OS, et `WorkerSandboxQualification` rétrograde donc les deux backends en `UNTRUSTED_CODE_UNSUPPORTED` avec la limitation `WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041` (verrouillé par le test `currentOsBackendsStayFailClosedByDecisionAdr0041`). Conséquence : `remote index` n'exécute aucun provider distant, sur tous les OS, en `ALLOW` comme en `DENY` (fail-closed, sans option de contournement) ; il refuse **avant** toute matérialisation, le backend écarté et ses dimensions non OS-enforced sont journalisés en WARNING, et `minos doctor` (section `workerSandbox`) dit si l'indexation distante est disponible et sinon pourquoi — prérequis manquant ou décision. Seule l'indexation **locale** des providers gérés utilise ces sandbox, sous le contrat plus étroit `supportsManagedLocalProvider`. Voir le constat A1 de [`docs/project/audits/archive/2026-09/AUDIT-2026-09.md`](docs/project/audits/archive/2026-09/AUDIT-2026-09.md) et [`docs/user/remote-indexing.md`](docs/user/remote-indexing.md).

## Licence

MINOS Code Intelligence est un logiciel **propriétaire source-available**. La visibilité publique du dépôt donne accès au code source mais ne transforme pas MINOS en logiciel open source, libre ou dans le domaine public.

Aucun droit général d'utilisation, d'exécution, de déploiement, de modification, de redistribution ou de commercialisation n'est accordé sans autorisation écrite préalable du titulaire des droits, sous réserve des droits imposés par la loi ou les conditions contraignantes de GitHub.

Voir [`LICENSE`](LICENSE) pour les conditions complètes et [`CONTRIBUTING.md`](CONTRIBUTING.md) pour la politique de contribution.

## Étude d'évolution — octobre 2026

[Étude inspirée de Semble et Serena](docs/project/research/minos-evolution-2026-10/README.md), avec [roadmap détaillée](docs/project/research/minos-evolution-2026-10/ROADMAP.md), protocole d'évaluation et guide Claude. **Conception proposée ; aucune capacité nouvelle annoncée comme livrée.**
