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

La release **1.0.1** corrige le runtime Windows 1.0.0, intègre le backend Docker autonome M29, l'installateur avancé M30, PostgreSQL/pgvector et Ollama, puis applique le hardening sécurité/CI/release issu de l'audit complet.

Tag publié et immuable :

```text
v1.0.1 → f762025d66e33c40324c811079f1527d122f90f9
```

Release : [MINOS v1.0.1](https://github.com/FTurleque/minos-code-intelligence/releases/tag/v1.0.1).

La publication finale a été effectuée après validation utilisateur réelle du setup Windows. Le workflow transactionnel a reconstruit le candidat exact, rejoué le Plugin Verifier IntelliJ et les smokes Windows, publié **10 assets**, puis re-téléchargé et vérifié les **5 paires payload/SHA-256**.

Les releases 1.1.0, 1.2.0 et 1.3.0 sont publiées depuis ; leurs tags, SHA et assets sont consignés dans [`docs/project/governance/STATUS.md`](docs/project/governance/STATUS.md), qui fait foi pour l'état courant.

Voir [`docs/project/governance/STATUS.md`](docs/project/governance/STATUS.md), [`docs/project/governance/ROADMAP.md`](docs/project/governance/ROADMAP.md), la note de la dernière release [`docs/user/release-notes/1.3.0.md`](docs/user/release-notes/1.3.0.md), celle de [`docs/user/release-notes/1.0.1.md`](docs/user/release-notes/1.0.1.md) et le dossier des [notes de version](docs/user/release-notes/).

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

## Installation Windows 1.0.1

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

## Runtime Windows corrigé

Le runtime 1.0.1 est calculé depuis le fat JAR final :

```text
fat JAR
→ jdeps JDK 21
→ modules racines
→ jpackage
→ runtime/bin/java --list-modules
→ assertion java.xml
```

Cela corrige le défaut 1.0.0 `NoClassDefFoundError: org/w3c/dom/Node` sans modifier le tag 1.0.0.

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

Sur Linux/macOS :

```bash
./mvnw clean verify
```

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
- release 1.0.1 : [`docs/user/release-notes/1.0.1.md`](docs/user/release-notes/1.0.1.md)

## Sandbox worker OS

L'issue **#98** est **fermée / completed** depuis le **9 août 2026** sur le plan des **primitives** : les backends `LinuxBubblewrapWorkerSandboxBackend` (`bubblewrap`/namespaces, job cgroup v2) et `WindowsAppContainerWorkerSandboxBackend` (AppContainer + Job Object) existent et sont testés. En revanche, la **qualification pour du code non fiable est refusée par décision** ([ADR 0041](docs/architecture/adr/archive/0041-indexation-distante-de-code-non-fiable.md), 2026-09-26) : le quota d'écriture disque (octets/entrées) reste supervisé par MINOS (`SUPERVISED_HARD_KILL`), pas appliqué par l'OS, et `WorkerSandboxQualification` rétrograde donc les deux backends en `UNTRUSTED_CODE_UNSUPPORTED` avec la limitation `WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041` (verrouillé par le test `currentOsBackendsStayFailClosedByDecisionAdr0041`). Conséquence : `remote index` n'exécute aucun provider distant, sur tous les OS, en `ALLOW` comme en `DENY` (fail-closed, sans option de contournement) ; il refuse **avant** toute matérialisation, le backend écarté et ses dimensions non OS-enforced sont journalisés en WARNING, et `minos doctor` (section `workerSandbox`) dit si l'indexation distante est disponible et sinon pourquoi — prérequis manquant ou décision. Seule l'indexation **locale** des providers gérés utilise ces sandbox, sous le contrat plus étroit `supportsManagedLocalProvider`. Voir le constat A1 de [`docs/project/audits/archive/2026-09/AUDIT-2026-09.md`](docs/project/audits/archive/2026-09/AUDIT-2026-09.md) et [`docs/user/remote-indexing.md`](docs/user/remote-indexing.md).

## Licence

MINOS Code Intelligence est un logiciel **propriétaire source-available**. La visibilité publique du dépôt donne accès au code source mais ne transforme pas MINOS en logiciel open source, libre ou dans le domaine public.

Aucun droit général d'utilisation, d'exécution, de déploiement, de modification, de redistribution ou de commercialisation n'est accordé sans autorisation écrite préalable du titulaire des droits, sous réserve des droits imposés par la loi ou les conditions contraignantes de GitHub.

Voir [`LICENSE`](LICENSE) pour les conditions complètes et [`CONTRIBUTING.md`](CONTRIBUTING.md) pour la politique de contribution.

## Étude d'évolution — octobre 2026

[Étude inspirée de Semble et Serena](docs/project/research/minos-evolution-2026-10/README.md), avec [roadmap détaillée](docs/project/research/minos-evolution-2026-10/ROADMAP.md), protocole d'évaluation et guide Claude. **Conception proposée ; aucune capacité nouvelle annoncée comme livrée.**
