---
id: ARCH-0069
title: "Choisir explicitement le backend MCP, natif ou Docker, sans repli de Docker vers le natif"
domain: architecture
rules: false
---

# Choisir explicitement le backend MCP, natif ou Docker, sans repli de Docker vers le natif

## Context

MINOS sert les clients IA (Copilot, Claude, Codex) par le protocole MCP. Deux environnements peuvent exécuter ce serveur : le poste lui-même, ou un conteneur Docker. Ils n'ont pas les mêmes forces.

Les indexeurs sémantiques (`scip-java`, `scip-typescript` et les autres providers) doivent fonctionner avec les toolchains, wrappers, dépendances et conventions réelles du projet. Certains déclenchent une compilation ou exigent Node et npm. Le conteneur MCP, lui, est une surface de lecture durcie : image JRE minimale, aucun port réseau, `network_mode: none`, système de fichiers et projets montés en lecture seule. En faire un environnement de build universel alourdirait l'image et y amènerait des toolchains, des correspondances de chemins, des caches de build et un accès réseau potentiel.

Docker doit pourtant pouvoir servir de backend autonome sans casser les intégrations des clients IA. Deux dangers dominent : masquer une indisponibilité de Docker en ouvrant l'application native, et obliger chaque client à connaître la topologie du backend.

Ouvrir `MinosApplication` initialise immédiatement le registre, les snapshots, l'état d'index, les empreintes, le magasin de vecteurs et les runtimes des providers. Le choix du backend intervient donc avant cette ouverture.

### Critères de décision

1. L'utilisateur sait toujours quel runtime répond ; une indisponibilité est visible. Ce critère prime.
2. Un changement de backend ne modifie aucune configuration de client IA.
3. Les providers s'exécutent dans l'environnement réel du projet.
4. Le conteneur qui répond aux requêtes garde une surface minimale.

### Alternatives

Rejetées par l'[ADR-0021](../../project/history/adr/0021-native-runtime-autonomous-indexing.md) (2026-07-24) :

- **Tout exécuter dans le conteneur MCP** — incompatible avec un conteneur minimal en lecture seule, et trop dépendant de la diversité des toolchains des projets.
- **Abandonner Docker** — il reste utile comme surface MCP locale durcie, sans réseau et en lecture seule.

Rejetées par l'[ADR-0037](../../project/history/adr/0037-first-class-native-and-docker-runtime-backends.md) (2026-08-02) :

- **Configurer chaque client IA directement vers `docker exec`** — le backend deviendrait visible dans chaque configuration tierce, et chaque bascule une mutation risquée de plusieurs clients.
- **Essayer Docker puis tomber silencieusement sur le natif** — le runtime utilisé deviendrait ambigu et les données pourraient diverger. Un utilisateur qui demande l'isolation Docker obtiendrait un comportement natif sans le savoir.
- **Partager automatiquement le même chemin physique de home** — Windows et Linux ont des emplacements différents. Une identité logique et une correspondance typée remplacent la substitution de chaînes.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire, qui réunit les décisions de l'ADR-0021 (jalon M14) et de l'ADR-0037 (jalon M29).

Le backend est un choix explicite et versionné, lu derrière un point d'entrée unique. Une indisponibilité de Docker est une erreur, jamais un repli.

### 1. Runtime natif

- Le runtime natif local est le chemin principal pour la CLI, l'administration des projets, l'exécution des providers, l'indexation autonome, et le MCP local lorsqu'aucune isolation Docker n'est demandée. Il utilise les chemins réels du poste et exécute les providers dans l'environnement du projet.
- L'installation utilisateur native embarque son propre runtime Java : l'exécution de MINOS ne dépend pas du `JAVA_HOME` de l'utilisateur. Les prérequis du build du projet restent ceux du provider et du projet. Le JDK de ce runtime est celui de [GEN-0077](GEN-0077-socle-d-execution-java-21-et-maven.md).
- L'installation native est versionnée et reproductible.
- Les providers sont gérés et diagnostiqués séparément du runtime MINOS, et les commandes qu'un provider exécute sont tracées explicitement.
- MINOS n'installe jamais silencieusement les dépendances métier d'un projet.
- Les correspondances entre registre natif et Docker restent explicites si les deux modes partagent des données.

### 2. Docker : backend autonome, plan de requête durci

- Docker est un backend autonome de premier rang, et pas nécessairement un simple MCP en lecture seule non autonome.
- L'administration Docker forme un plan distinct, afin de ne pas affaiblir le serveur MCP en lecture seule. Elle couvre l'administration, l'inventaire et la vérification des outils. Elle refuse l'indexation et ne lance aucun provider ([SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md), qui prévaut par décision du propriétaire du 2026-12-22).
- Le conteneur MCP est une surface de lecture sans chaîne de compilation. `docker/Dockerfile.mcp.release` construit deux cibles : `query` (JRE et jar), utilisée par `minos-mcp` et par les tâches qui n'exécutent que `java` ou `sh`, et `admin` (image complète), utilisée par les services qui administrent l'installation ou sondent les outils des providers.
- Les projets de l'hôte sont montés en lecture seule, un montage par projet exposé, sans racine des projets montée ([SEC-0075](SEC-0075-exposer-au-runtime-docker-seulement-les-projets-inscrits.md)).
- Le plan de requête lit sans écrire. Les fichiers Compose montent le répertoire de données en lecture seule pour `minos-mcp`. Les lectures du registre et des observations runtime prennent un bail partagé sur le verrou existant, ouvert en lecture (`BoundedFileLease.acquireShared`), sans rien créer, durcir ni migrer. Les écritures gardent leur bail exclusif.

### 3. Point d'entrée stable

Les clients IA invoquent `minos.exe mcp`. Le lanceur résout le home client, puis charge une configuration de backend versionnée avant toute initialisation métier propre au runtime.

### 4. Contrat de backend

- Le format courant est `formatVersion=1` et accepte exclusivement `backend=native` ou `backend=docker`. La configuration est stockée sous `<MINOS_HOME>/runtime/backend.properties`. Elle contient aussi le nom du conteneur Docker géré et le délai de sonde.
- Une installation sans fichier, antérieure à ce contrat, est migrée une seule fois vers une configuration native explicite. Cette migration de compatibilité n'est pas un repli à l'exécution.
- Dès qu'un fichier existe, une version, un backend ou une propriété inconnus, ou une valeur invalide, échouent fermé.

### 5. Routage

```mermaid
flowchart TD
    client["client IA"] --> entry["minos.exe mcp"]
    entry --> config{"backend.properties"}
    config -->|invalide ou inconnu| error["échec explicite"]
    config -->|native| native["MinosApplication et MinosMcpServer<br/>dans le processus courant"]
    config -->|docker| daemon{"démon disponible ?"}
    daemon -->|non| error
    daemon -->|oui| container{"conteneur configuré Running ?"}
    container -->|non| error
    container -->|oui| session["session STDIO docker exec -i"]
```

- **`native`** : le routeur ouvre `MinosApplication` sur le home résolu et démarre `MinosMcpServer` dans le processus courant.
- **`docker`** : le routeur n'ouvre pas `MinosApplication` côté hôte. Il vérifie dans l'ordre `docker version` et la disponibilité du démon, puis l'existence et l'état `Running` du conteneur MINOS configuré. Seulement ensuite, il ouvre une session STDIO `docker exec -i` vers `com.minos.mcp.MinosMcpServer`. L'entrée, la sortie et stderr de la session sont reliées directement au processus `minos.exe`, ce qui préserve le transport MCP STDIO ([ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)).
- Si Docker, le démon ou le conteneur est indisponible, MINOS échoue explicitement : **aucun repli de Docker vers le natif**.
- Les sondes sont bornées dans le temps. Une interruption détruit le processus enfant et restaure le statut d'interruption Java. Les erreurs d'amorçage gardent le code d'erreur d'exécution existant de la CLI ; une session MCP normale retourne succès.

### 6. Bascule de backend

La bascule prépare le backend cible, le valide, fait le handshake, écrit atomiquement `backend.properties`, et seulement ensuite retire ce qui peut l'être de l'ancien backend. Une validation échouée laisse la configuration active inchangée.

### 7. Parité

L'acceptation de cette décision n'établit pas la parité fonctionnelle de Docker avec le natif : aucun document ne la déduit de cet ADR.

Périmètre : routage MCP de `minos-app`, fichiers et image Docker, installation native. Hors périmètre : l'emplacement des classes de routage (`com.minos.app`, route `minos mcp` par le SPI `McpLaunchRoute`), réglé par [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) ; l'indexation Java depuis Windows, que le runtime Docker n'assure pas ([SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md)) ; la reprise d'une indexation interrompue ([BE-0039](BE-0039-reprise-indexation-apres-interruption.md)).

## Do's and Don'ts

### Do

- Utiliser le runtime natif, avec son runtime Java embarqué, comme chemin principal de la CLI, de l'administration, des providers et de l'indexation autonome.
- Tracer explicitement les commandes exécutées par un provider.
- Garder `minos.exe mcp` comme point d'entrée stable des clients IA et charger `backend.properties` avant toute initialisation métier propre au runtime.
- Échouer fermé, dès qu'un fichier existe, sur une version, un backend, une propriété ou une valeur inconnus ou invalides.
- Pour `docker`, sonder le démon puis l'état `Running` du conteneur configuré, avec des sondes bornées, avant d'ouvrir la session.
- Préparer et valider le conteneur avant de sélectionner `docker`.
- Servir le MCP Docker depuis la cible `query`, sur des données montées en lecture seule.

### Don't

- Ne pas installer silencieusement les dépendances métier d'un projet.
- Ne pas faire dépendre l'exécution de MINOS du `JAVA_HOME` de l'utilisateur.
- Ne pas tomber de Docker vers le natif, ni ouvrir `MinosApplication` côté hôte quand le backend est `docker`.
- Ne pas configurer chaque client IA directement vers `docker exec`.
- Ne pas faire du conteneur MCP de requête un environnement de build universel.
- Ne pas déduire la parité de Docker de l'acceptation de cette décision.

## Consequences

### Positive

- Le projet, la CLI et le provider voient les mêmes chemins. Les wrappers Maven et Gradle et le Node installés pour le projet sont réutilisés, et les diagnostics des providers sont proches de l'environnement du développeur.
- Les configurations des clients IA restent stables ; une bascule n'exige pas de les réécrire. Le backend est versionné et testable.
- Sélectionner Docker ne crée ni registre, ni snapshot, ni magasin de vecteurs natif par effet de bord.
- L'indisponibilité de Docker est visible et déterministe.
- Le serveur MCP Docker garde un profil de sécurité minimal.

### Negative

- Le home côté hôte conserve la petite configuration de routage même lorsque les données métier vivent dans le volume Docker.
- Le conteneur doit être préparé et validé avant de sélectionner `docker`.
- Deux images Docker sont construites et qualifiées : `query` et `admin`.

### Risks

- Un lecteur peut croire que Docker égale le natif parce que les deux backends sont de premier rang. Le § 7 interdit cette déduction ; l'écart consigné plus bas montre que le sujet reste ouvert.

### Réversibilité

Changer de backend est une bascule (§ 6), sans effet sur les clients IA. Analyse du 2026-12-22 : retirer le backend Docker obligerait ses utilisateurs à recréer leurs projets et leurs index en natif, car les données vivent dans le volume Docker. Autoriser un repli vers le natif demanderait un ADR qui remplace celui-ci.

## Compliance and Enforcement

### Automated Enforcement

- `McpBackendRouterTest` et `McpBackendRouterLifecycleTest` (`minos-app`, par `./mvnw verify`) : configuration invalide ou inconnue refusée, home et configuration vérifiés avant tout effet Docker, Docker indisponible sans repli natif, ordre démon, conteneur puis STDIO, backend natif seul en mode `native`, application native fermée une fois la session terminée.
- Portée JaCoCo `m29-backend-routing` de `scripts/quality/check-jacoco.py` (job `verify`) : couverture des classes `McpBackend*` de `minos-app`.
- `M29DockerQueryImageContractTest` (`minos-app`) : la cible `query` ne porte aucune chaîne de compilation, et chaque service de `docker/compose-mcp.prod.yaml` et `docker/compose-mcp.connected.yaml` utilise l'image de son rôle.
- `BoundedFileLeaseSharedTest` et `BoundedFileLeaseSharedProcessTest` (`minos-engine`) : une lecture prend un bail partagé sur un verrou protégé en écriture, sans le créer ni le modifier.
- Aucun gate Python ne garde cette décision.

### Manual Enforcement

- Aucun chemin d'erreur Docker n'ouvre l'application native.
- Un provider ne déclenche aucune installation silencieuse de dépendances du projet, et ses commandes sont tracées.
- Aucun document n'annonce la parité de Docker sur la seule foi de cet ADR.

### Écarts constatés

- Relevé le 2026-10-23, non tranché par le propriétaire. L'ADR-0037 déclare « parité Docker non acquise », alors que la roadmap présente le jalon M29 « Autonomous Docker Runtime & Native Parity » comme terminé. Preuve : `docs/project/governance/ROADMAP.md:52`. Le § 7 reste en vigueur tant qu'une décision n'a pas tranché.

## References

- Vues arc42 : [section 9](../arc42/09-decisions.md) ; vue : [`distribution-docker.md`](../diagrams/capacites/distribution-docker.md).
- Exploitation : [`docker-runtime.md`](../../user/docker-runtime.md) (« Deux images : requête et administration », « Le plan de requête lit sans écrire »), [`mcp.md`](../../user/mcp.md), [`production-installation.md`](../../user/production-installation.md).
- Jalons : [`M14_EXECUTION.md`](../../project/roadmap/M14_EXECUTION.md), [`M29_EXECUTION.md`](../../project/roadmap/M29_EXECUTION.md) ; [`ROADMAP.md`](../../project/governance/ROADMAP.md).
- Remplace : [ADR-0021](../../project/history/adr/0021-native-runtime-autonomous-indexing.md) (§ 1, image et lecture sans écriture du § 2), [ADR-0037](../../project/history/adr/0037-first-class-native-and-docker-runtime-backends.md) (§ 2 à § 7).
- Décision liée : [ADR-0040](../../project/history/adr/0040-distribution-auto-portante-indexeurs-embarques.md), archivée (distribution auto-portante, qui complète l'ADR-0037).
