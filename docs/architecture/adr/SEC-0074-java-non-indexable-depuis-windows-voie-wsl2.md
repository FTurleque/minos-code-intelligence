---
id: SEC-0074
title: "Bloquer scip-java sous Windows natif et indexer du Java depuis Windows par WSL2"
domain: security
rules: false
---

# Bloquer scip-java sous Windows natif et indexer du Java depuis Windows par WSL2

## Context

scip-java est le provider, c'est-à-dire l'outil d'indexation externe, qui analyse les projets Java. Il lance le build du projet analysé, donc du code qui n'est pas de confiance. Sous Windows, MINOS exécute un provider dans un conteneur AppContainer ([SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md)).

La chaîne scip-java ne fonctionne pas dans ce conteneur. Celui-ci ne peut lister ni la racine du volume ni les dossiers parents des racines qui lui sont accordées. Les appels natifs du script PowerShell, la compilation par `csc.exe` et l'initialisation de la JVM du projet échouent tous pour cette raison. Le runtime Docker ne prend pas le relais : son plan d'administration (`minos-admin`) ne lance aucun provider, et `index` y est refusé avant tout processus fils.

WSL2 exécute une vraie distribution Linux sur un poste Windows. Le bac à sable Linux de MINOS (bubblewrap pour les fichiers et le réseau, cgroup v2 pour les ressources) s'y qualifie quand `systemd-run --user --scope` place le processus dans un cgroup délégué. Lancé directement par `wsl --`, MINOS refuse le bac à sable (`LINUX_DELEGATED_CGROUP_V2_ROOT_MISSING`).

Le code existant impose cinq contraintes à la voie WSL2 :

- Le produit n'a qu'une orchestration d'indexation, `ProjectIndexingUseCase`, qui demande la disponibilité et l'exécuteur d'un provider à un `ProviderRuntimeManager`. Un provider `BLOCKED` n'atteint donc jamais un exécuteur.
- Le bac à sable d'un provider local géré (`strongestAvailableForManagedLocalProvider`) et celui du code non fiable distant (`selectForUntrustedCode`) se choisissent séparément. Le second est fermé par SEC-0070, décision 6.
- Les formats de transport `minos-distributed-artifact-v1` et `-v2` exigent un commit Git SHA-1 de 40 caractères. Un projet local s'identifie par une empreinte SHA-256 de 64 caractères.
- Un artefact retenu par `DistributedArtifactBundleStore` hors du répertoire du run reste en bail, c'est-à-dire réservé, jusqu'à la fermeture de son exécuteur. Or `IndexerExecutor` n'est pas fermable.
- Une surface ne nomme aucun type `com.minos.remote` ni aucune classe d'adaptateur ([ARCH-0042](ARCH-0042-racine-de-composition.md)).

### Critères de décision

1. Le confinement du code analysé n'est pas affaibli, et les blocages de SEC-0070 restent fermés. Ce critère prime.
2. Une capacité absente n'est ni déclarée prête ni annoncée (principe *capability-honest*).
3. Un artefact venu de la distribution est vérifié, provenance et réseau compris, avant tout import.
4. L'orchestration reste unique : préparation, verrou, promotion et rétention ne sont pas dupliqués.
5. La garantie vaut sous Windows et sous Linux.

### Alternatives

Choix de la voie, étudié dans `rendre-l-echec-de-scip-java-sous-windows-actionnable` (décision du 2026-10-31) :

| Voie | Ce qu'elle résout | Raison de l'écart |
|---|---|---|
| Compiler les shims et le patch à l'installation, hors conteneur, sous empreinte ; donner au script son emplacement courant par un `PSDrive` | le script PowerShell et `csc.exe` | la JVM du projet ne s'initialise toujours pas : insuffisante seule |
| Donner au conteneur une capacité AppContainer dédiée au listage de la racine du volume | la JVM du projet | élargit la surface du conteneur, contraire à SEC-0070 |
| Installer hors du profil un JDK géré par MINOS pour la JVM du provider | la JVM du provider | la compilation analysée a encore besoin du JDK du projet |
| Lancer un conteneur d'indexation `--privileged` avec un cgroup délégué | tout, mesuré le 2026-10-15 | le build analysé est du code non fiable, et un conteneur privilégié n'isole plus la machine virtuelle de Docker ni ses données |
| Lancer un conteneur d'indexation au profil seccomp assoupli | peut-être bubblewrap, non mesuré | affaiblit le durcissement du conteneur pour du code non fiable |

Réalisation de la voie, étudiée dans `indexer-java-depuis-windows-par-wsl2` (novembre 2026) :

| Option | Raison de l'écart |
|---|---|
| Classer la voie comme indexation distante et passer par `remote index` | la source est un projet local enregistré ; rouvrir l'indexation distante de code non fiable exige un ADR qui remplace SEC-0070 |
| Un coordinateur propre à la voie, à côté de `ProjectIndexingUseCase` | contraire à l'orchestration unique |
| Décorer l'exécuteur natif résolu par `ProviderRuntimeManager.executor` | l'exécuteur natif de scip-java n'existe pas sous Windows : la résolution refuse avant toute décoration |
| Lever le `BLOCKED` natif quand la voie est demandée | l'exécution native serait annoncée sans qualification |
| Importer directement le SCIP par `import-scip` | ne vérifie ni la provenance ni la politique réseau |
| Tronquer l'empreinte SHA-256 pour la loger dans `sourceCommit` (manifeste v2) | perd l'intégrité de la provenance et détourne le sens d'un champ Git |
| Livrer un script au lieu d'une commande | écarté par le propriétaire (design D1) |

## Decision

**Statut : acceptée (2026-10-31).** Origine : décision du propriétaire, changement OpenSpec `rendre-l-echec-de-scip-java-sous-windows-actionnable`. Réunit aussi SEC-0079 (décision du propriétaire du 2026-11-08, changement `indexer-java-depuis-windows-par-wsl2`).

L'exécution native reste bloquée. Un poste Windows indexe du Java par `minos index <projet> --via-wsl`, qui lance le provider dans une distribution WSL2 et importe son artefact après vérification.

### Blocage natif et choix de la voie

1. **Sous Windows natif, scip-java est `BLOCKED`.** L'installation et l'indexation Java y sont refusées avant tout lancement de provider. Le diagnostic dit que l'exécution sous le bac à sable n'est pas qualifiée, et ne nomme que des voies qui indexent réellement du Java : `--via-wsl` quand elle est qualifiée, sinon il dit qu'**aucune voie** n'existe depuis un poste Windows. Linux n'est pas concerné.
2. **Le blocage natif ne se lève que par un test de bout en bout** qui exécute, sous le conteneur AppContainer, un appel natif depuis Windows PowerShell 5.1 et une JVM (`File.createTempFile`, initialisation de `java.security`). La voie WSL2 ne le lève pas.
3. **La voie retenue est un MINOS Linux dans WSL2**, sous le bac à sable Linux qualifié (bubblewrap et cgroup v2 délégué par systemd). Elle ne s'annonce qu'après sa qualification, qui couvre :
   - l'installation ;
   - le lancement dans un scope systemd délégué ;
   - le JDK du projet et le dépôt Maven visibles du bac à sable sans sortie réseau ([SEC-0076](SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md)) ;
   - le propriétaire des fichiers sur `/mnt/<lecteur>` ;
   - une indexation réelle prouvée.
4. **Toute voie respecte les mêmes critères.** Le confinement n'est pas affaibli : aucun octroi de liste sur `C:\`, `C:\Users` ou le profil, aucune élévation, aucun conteneur privilégié. La garantie vaut sous Windows et sous Linux.

### Voie WSL2

```mermaid
sequenceDiagram
    participant U as ProjectIndexingUseCase (Windows)
    participant W as WslIndexerExecutor
    participant D as Distribution WSL2
    U->>W: exécuter scip-java
    W->>D: wsl.exe, scope systemd délégué, jar de Windows
    D->>D: scip-java sous bubblewrap et cgroup v2, réseau DENY
    D-->>W: bundle v3 (manifeste et index.scip)
    W->>W: vérifier, recopier sous le run, supprimer le bundle
    W-->>U: artefact vérifié
    U->>U: import, staging et promotion atomique
```

5. **Indexation locale.** Le provider tourne dans la distribution sous `strongestAvailableForManagedLocalProvider`, jamais par `selectForUntrustedCode`, `LocalRemoteIndexingRuntime` ni `remote index`. La décision 6 de SEC-0070 reste fermée.
6. **Provider routé, orchestration unique.** `ProjectIndexingUseCase` reste la seule orchestration.
   - Le port `WslIndexingRoute`, câblé dans `minos-bootstrap` sous Windows, lui fournit un `ProviderRuntimeManager`. Pour scip-java seul, celui-ci rend la disponibilité, tirée de la sonde des prérequis WSL, et l'exécuteur `WslIndexerExecutor`. Les autres providers, même dans un projet polyglotte, restent natifs. Le `BLOCKED` natif de scip-java reste intact : seule la voie demandée explicitement fournit une disponibilité.
   - `ProjectIndexingUseCase` garde la préparation, le verrou de mutation, l'exécution, l'import par le port d'import, le staging, la promotion atomique ([DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md)) et la rétention.
   - `WslIndexerExecutor` délègue à un `DistributedIndexing.Worker`. La distribution n'exécute que le provider : ni promotion ni rétention.
   - `DistributedArtifactBundleStore` est réutilisé. `DistributedIndexerExecutor`, lié à une matérialisation distante, ne l'est pas.
7. **Transport `minos-distributed-artifact-v3`.** Ce format décrit une source locale ; v1 et v2 ne changent pas.
   - Champs de source : `sourceKind=LOCAL_WSL`, `projectFingerprint` (64 caractères hexadécimaux, calculée par l'installation Windows avant le lancement) et `workerId=wsl:<distribution>` ; ni `sourceRepository` ni `sourceCommit`.
   - Le bundle contient exactement `manifest.properties` et `index.scip`. La taille et le SHA-256 du manifeste égalent ceux du fichier. Le réseau est `DENY`, avec `networkDenyEnforced=true`.
   - Le décodeur du magasin a une branche v3 au jeu de champs exact. Le vérificateur de la voie compare projet, portée, empreinte, langage, provider et worker à la requête.
   - La source est un type scellé du moteur, commun au manifeste et à `WorkerRequest`.
   - Chaque format n'est accepté que par son exécuteur : la voie refuse v1 et v2, `DistributedIndexerExecutor` refuse v3.
8. **Scope systemd délégué.** Le worker est lancé par `systemd-run --user --scope -p Delegate=yes`, et la voie refuse sans repli si ce scope manque. La découverte existante (`LinuxCgroupJob`) y place le provider et active `memory`, `pids` et `cpu`.
9. **Environnement de `wsl.exe` en liste d'autorisation.** `wsl.exe` est lancé depuis le répertoire système de Windows, jamais résolu par le `PATH`. Son environnement passe par `ProviderProcessEnvironment.sanitize(Map, Map)` et se limite à `SystemRoot`, `WINDIR`, `TEMP`, `TMP`, `USERPROFILE`, `LOCALAPPDATA` et à un `PATH` réduit au répertoire système ; `WSLENV` est vide. La requête du worker ne contient ni secret ni chemin Windows absolu.
10. **Limite déclarée.** `networkDenyEnforced` est une déclaration de la distribution. La confiance repose sur le même jar exécuté des deux côtés, sur la sonde du backend dans la distribution et sur la vérification du manifeste. La documentation de la voie l'écrit.
11. **Un seul jar.** Le jar de l'installation Windows (`lib/minos.jar`, indépendant de la plateforme), exécuté dans la distribution, est le « MINOS Linux dans WSL2 » du point 3. L'index produit revient dans l'installation Windows, seule source de vérité.
12. **Artefact recopié sous le run.** Le bundle est éphémère : il n'existe que le temps de sa vérification, puis il est supprimé. L'artefact accepté vit sous `runs/<runId>/` et relève du confinement du répertoire du run. Le bail du magasin est libéré avant le retour de `execute`.
13. **Worker Linux composé hors de la surface.** Il passe par un port de `minos-application` implémenté dans `minos-bootstrap`.
    - Le dépôt Maven désigné, le JDK du projet et l'installation de scip-java se lisent dans le fichier de configuration MINOS de la distribution, avec les clés de Linux natif : `minos.scip.java.maven-repository`, et `minos.scip.java.project-jdk` avec repli sur `JAVA_HOME`.
    - `wsl.exe --exec` ne transmet pas l'environnement de session de l'utilisateur, et le worker ne le cherche pas. Aucun shell de connexion ni profil utilisateur n'est exécuté pour découvrir un réglage.
    - Un réglage absent produit un refus qui nomme la clé et l'action.

Périmètre : scip-java sous Windows, voie d'indexation Java depuis un poste Windows, option `--via-wsl` de `minos-cli` et ses ports, câblage, exécution et transport. Hors périmètre : scip-java sous Linux natif, tout autre provider dans la distribution, tout octroi AppContainer ou élévation, l'ouverture du réseau du build ou le peuplement du dépôt Maven par MINOS (SEC-0076).

## Do's and Don'ts

### Do

- Refuser installation et indexation Java sous Windows natif avant tout lancement de provider, et ne lever ce blocage que par le test du point 2.
- Ne nommer dans le diagnostic et la documentation qu'une voie qualifiée ; dire qu'aucune n'existe quand c'est le cas.
- Fournir la voie WSL2 comme un `ProviderRuntimeManager` qui route scip-java seul, et importer par le port d'import, le staging et la promotion atomique existants.
- Exécuter le provider sous `strongestAvailableForManagedLocalProvider`, dans un scope systemd délégué, réseau `DENY`.
- Vérifier tout bundle par `DistributedArtifactBundleStore`, puis par le vérificateur de la voie, avant import ; recopier ensuite l'artefact sous le run, libérer le bail et supprimer le bundle.
- Lancer `wsl.exe` depuis le répertoire système, avec un environnement filtré et `WSLENV` vide.

### Don't

- Ne pas renvoyer l'utilisateur vers le runtime Docker pour indexer un projet Java, ni assouplir le profil seccomp ou le cgroup de `minos-admin` pour y faire tourner bubblewrap.
- N'ajouter aucun octroi au conteneur AppContainer, aucune élévation, aucun conteneur `--privileged`.
- Ne pas résoudre l'exécuteur natif d'un provider routé, ni créer de second coordinateur.
- Ne pas passer par `selectForUntrustedCode`, `LocalRemoteIndexingRuntime`, `DistributedIndexerExecutor` ni `remote index`.
- Ne pas loger une empreinte SHA-256 dans `sourceCommit`, ni accepter v1 ou v2 par la voie, ni v3 par `DistributedIndexerExecutor`.
- Ne pas laisser un bail du magasin ouvert après `execute`.
- Ne pas nommer depuis `minos-cli` un type `com.minos.remote` ni un adaptateur.
- Ne pas lancer le provider hors d'un cgroup délégué ni retomber sur un backend plus faible.
- Ne pas transmettre l'environnement hérité, ni rendre public `isDeniedName`, ni passer un réglage par `WSLENV`.
- Ne pas découvrir un réglage par un shell de connexion, ni installer scip-java à la volée.

## Consequences

### Positive

- Un projet Java s'indexe depuis Windows sous le même confinement que sous Linux natif, sans conteneur privilégié ni octroi AppContainer.
- Aucun second coordinateur ni second mécanisme de transport, et aucun décalage de version entre coordinateur et worker.
- `doctor`, `tools verify`, la page de dépannage et l'état produit disent la même chose, et aucun ne promet une voie absente.

### Negative

- En natif, `minos doctor` et `minos tools verify` rapportent `ACTION_REQUIRED`, parce que scip-java est requis par défaut.
- La voie dépend de la configuration WSL de l'utilisateur : WSL2, systemd, délégation des contrôleurs, bubblewrap, JVM 21, Maven 3.9.x, JDK du projet, dépôt désigné et scip-java installé dans la distribution. MINOS la vérifie, il ne l'installe pas. Sans WSL2, il reste à indexer sur un hôte Linux, ou à y produire un artefact SCIP importé par `minos import-scip`.
- Un format de transport de plus (v3), avec ses refus croisés, et une copie de l'artefact par run.
- La qualification de bout en bout est manuelle, sur un poste Windows : la CI n'a pas de WSL2 avec systemd.

### Risks

- `networkDenyEnforced` repose sur une déclaration de la distribution (point 10).
- Les droits POSIX sur `/mnt/<lecteur>` (DrvFs) n'ont pas de sens garanti, et ses performances diffèrent d'un système de fichiers Linux. Le dossier d'échange est créé privé côté Windows, et le propriétaire des fichiers est un critère de qualification.
- `systemd-run --user` échoue quand `wsl.exe` le lance sans bus utilisateur ni `XDG_RUNTIME_DIR`. La sonde des prérequis le contrôle avant tout lancement.

### Réversibilité

Le blocage natif se lève quand le test du point 2 réussit, sans donnée à migrer. L'option `--via-wsl` est additive et le format v3 éphémère : retirer la voie laisse lisibles les index promus, et le diagnostic natif redit alors qu'aucune voie n'existe. Accepter un octroi AppContainer ou un conteneur privilégié demande un ADR qui remplace celui-ci et SEC-0070 sur ce point.

## Compliance and Enforcement

### Automated Enforcement

Tests lancés par `./mvnw verify` :

- `minos-provider-scip` : `ManagedScipProviderRuntimeManagerToolchainTest` (`BLOCKED` et diagnostic sous Windows, aucun blocage sous Linux), `ScipJavaProcessPlanFactoryProjectJdkTest` (JDK désigné).
- `minos-cli` : `IndexCommandViaWslTest`, `IndexViaWslSideEffectsTest` (option et refus).
- `minos-application` : `WslIndexingRouteWiringTest` (port et câblage).
- `minos-bootstrap` : `LocalWslJarChecksTest`, `LocalWslIndexingRouteTest`, `LocalWslPrerequisiteDiagnosticsTest`.
- `minos-runtime-local`, sonde et environnement : `WslPrerequisiteProbeTest`, `WslJarProbeProtocolTest`, `WslCommandJarProbeTest`, `WslCommandEnvironmentTest`.
- `minos-runtime-local`, artefact : `WslArtifactProvenanceTest` (refus croisés v1, v2 et v3, empreinte, projet, bundle supprimé, bail libéré), `DistributedIndexerExecutorProvenanceTest`, `DistributedArtifactBundleStoreTest`, `WslIndexerExecutorTest`.
- `minos-runtime-local`, exécution : `WslIndexWorkerTest` (promotion, échec sans changement d'instantané, délai, scip-java seul routé), `WslLinuxWorkerTest` (refus sans cgroup délégué, réglage absent nommé, réseau `DENY`), `LinuxSandboxJobCgroupViewTest`, `LinuxCgroupJobContainmentTest`, `StrongProcessOwnershipIndexerExecutorTest` (aucun provider dans le plan d'administration Docker).

Gates du job `invariants` : `scripts/architecture/check-module-boundaries.py` (aucun type `com.minos.remote` nommé par `minos-cli`, aucune dépendance d'adaptateur dans `minos-application`) et `scripts/architecture/check-private-io.py` (dossier d'échange, bundle et copie sous le run par les primitives privées).

Aucune règle Archgate compagnon : les contraintes portent sur des appels et des comportements, tenus par les tests et la revue.

### Manual Enforcement

- Aucun octroi AppContainer, aucune élévation, aucun conteneur privilégié. La levée du blocage natif cite le test du point 2, et l'annonce de la voie WSL2 cite sa qualification.
- Le code de la voie ne référence ni `selectForUntrustedCode`, ni `LocalRemoteIndexingRuntime`, ni `DistributedIndexerExecutor`, ni `remote index`, et n'appelle pas l'exécuteur natif d'un provider routé.

## References

- Changements OpenSpec : `openspec/changes/archive/2026-10-31-rendre-l-echec-de-scip-java-sous-windows-actionnable/` (diagnostic complet dans `design.md`), `openspec/changes/archive/2026-11-08-indexer-java-depuis-windows-par-wsl2/` (design D1 à D8, écart E5) ; spécification `openspec/specs/indexation-java-via-wsl/spec.md`.
- Dossier de capacité et preuves de qualification : [`indexation-java-via-wsl.md`](../diagrams/capacites/indexation-java-via-wsl.md) ; développeur : [`java-indexing-via-wsl.md`](../../developer/java-indexing-via-wsl.md), [`remote-worker-sandbox-disposition.md`](../../developer/remote-worker-sandbox-disposition.md).
- Règle de sécurité : `.claude/rules/securite.md`, points 1, 3, 7 et 9.
- Mise en œuvre et mesures datées : fiches [SEC-0074](../../project/history/adr/mise-en-oeuvre/SEC-0074.md) et [SEC-0079](../../project/history/adr/mise-en-oeuvre/SEC-0079.md).
- Décisions liées : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (confinement, artefacts de worker vérifiés), [SEC-0076](SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) (dépôt Maven désigné), [DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md) (promotion atomique), [ARCH-0042](ARCH-0042-racine-de-composition.md) et [ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) (composition et dépendances), [ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md) (backends MCP), [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (providers livrés).
- Remplace : [ADR-0060](../../project/history/adr/0060-scip-java-windows-natif-bloque-indexation-java-par-docker.md), [SEC-0079](../../project/history/adr/SEC-0079-indexation-java-depuis-windows-par-wsl2.md) (points 5 à 13).
