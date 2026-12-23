---
id: SEC-0079
title: "Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié"
domain: security
rules: false
---

# Indexer du Java depuis Windows par WSL2 : provider routé, orchestration unique, artefact vérifié

> **Archivé le 2026-12-23** : Superseded by [SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (points 5 à 13), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-11-08
- **Remplacé par** : [SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md), points 5 à 13

## Context

Sous Windows natif, scip-java, le provider qui indexe les projets Java, est `BLOCKED` : sa chaîne ne fonctionne pas dans le conteneur AppContainer. [SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) retient comme voie de remplacement un MINOS Linux dans WSL2, sous le bac à sable Linux, et ne permet de l'annoncer qu'après sa qualification. [SEC-0076](../../../architecture/adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) fixe le dépôt Maven désigné, Maven hors ligne et le réseau `DENY` du build analysé.

Il reste à décider comment un poste Windows lance le provider dans la distribution et récupère son résultat. La voie se présente comme une option du CLI Windows, `minos index <projet> --via-wsl`. Elle exécute dans la distribution le jar de l'installation Windows (`lib/minos.jar`, indépendant de la plateforme). L'index SCIP produit revient dans l'installation Windows, seule source de vérité de l'index.

Le code existant impose cinq contraintes :

- Le produit n'a qu'une orchestration d'indexation, `ProjectIndexingUseCase`. Elle demande la disponibilité et l'exécuteur d'un provider à un `ProviderRuntimeManager`. Un provider `BLOCKED` n'atteint donc jamais un exécuteur.
- Le bac à sable d'un provider local géré (`strongestAvailableForManagedLocalProvider`) et celui du code non fiable distant (`selectForUntrustedCode`) se choisissent séparément. Le second est fermé par décision ([SEC-0070](../../../architecture/adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md), décision 6).
- Les formats de transport `minos-distributed-artifact-v1` et `-v2` exigent un commit Git SHA-1 de 40 caractères. Un projet local s'identifie par une empreinte SHA-256 de 64 caractères.
- Un artefact retenu par `DistributedArtifactBundleStore` hors du répertoire du run reste en bail, c'est-à-dire réservé, jusqu'à la fermeture de son exécuteur. Or `IndexerExecutor` n'est pas fermable.
- Une surface ne nomme aucun type `com.minos.remote` ni aucune classe d'adaptateur ([ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md)).

### Critères de décision

1. Le confinement reste celui de Linux natif, et les blocages de SEC-0070 et de SEC-0074 restent fermés. Ce critère prime.
2. Un artefact venu de la distribution est vérifié, provenance et réseau compris, avant tout import.
3. L'orchestration reste unique : préparation, verrou, promotion et rétention ne sont pas dupliqués.

### Alternatives

Étudiées dans le design du changement `indexer-java-depuis-windows-par-wsl2` (novembre 2026) :

| Option | Raison de l'écart |
|---|---|
| Classer la voie comme indexation distante et passer par `remote index` et `LocalRemoteIndexingRuntime` | la source est un projet local enregistré, pas une révision distante ; rouvrir l'indexation distante de code non fiable exige un ADR qui remplace SEC-0070 |
| Un coordinateur propre à la voie, à côté de `ProjectIndexingUseCase` | contraire à l'orchestration unique ; préparation, verrou, promotion et rétention seraient dupliqués |
| Décorer l'exécuteur natif résolu par `ProviderRuntimeManager.executor` | l'exécuteur natif de scip-java n'existe pas sous Windows : la disponibilité et la résolution refusent avant toute décoration |
| Lever le `BLOCKED` natif quand la voie est demandée | contraire à SEC-0074, décision 1 : l'exécution native serait annoncée sans qualification |
| Importer directement le SCIP par `import-scip` | ne vérifie ni la provenance ni la politique réseau |
| Tronquer l'empreinte SHA-256 pour la loger dans `sourceCommit` (manifeste v2) | perd l'intégrité de la provenance et détourne le sens d'un champ Git |
| Livrer un script au lieu d'une commande | écarté par le propriétaire (design D1) |

## Decision

**Statut : acceptée (2026-11-08).** Origine : décision du propriétaire, changement OpenSpec `indexer-java-depuis-windows-par-wsl2` ; option CLI choisie le 2026-11-07.

Cet ADR met en œuvre la décision 3 de SEC-0074, sans changer ses décisions 1, 2 et 4.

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

1. **Indexation locale.** Le provider tourne dans la distribution sous `strongestAvailableForManagedLocalProvider`, jamais par `selectForUntrustedCode`, `LocalRemoteIndexingRuntime` ni `remote index`. La décision 6 de SEC-0070 reste fermée.
2. **Provider routé, orchestration unique.** `ProjectIndexingUseCase` reste la seule orchestration.
   - Le port `WslIndexingRoute`, câblé dans `minos-bootstrap` sous Windows, lui fournit un `ProviderRuntimeManager`. Pour scip-java seul, celui-ci rend la disponibilité, tirée de la sonde des prérequis WSL, et l'exécuteur `WslIndexerExecutor`. Les autres providers, même dans un projet polyglotte, restent natifs. Le `BLOCKED` natif de scip-java reste intact.
   - `ProjectIndexingUseCase` garde la préparation, le verrou de mutation, l'exécution, l'import par le port d'import, le staging, la promotion atomique ([DATA-0006](../../../architecture/adr/DATA-0006-promouvoir-les-index-de-maniere-atomique.md)) et la rétention.
   - `WslIndexerExecutor` délègue à un `DistributedIndexing.Worker`. La distribution n'exécute que le provider : ni promotion ni rétention.
   - `DistributedArtifactBundleStore` est réutilisé. `DistributedIndexerExecutor`, lié à une matérialisation distante, ne l'est pas.
3. **Transport `minos-distributed-artifact-v3`.** Ce format décrit une source locale ; v1 et v2 ne changent pas.
   - Champs de source : `sourceKind=LOCAL_WSL`, `projectFingerprint` (64 caractères hexadécimaux, calculée par l'installation Windows avant le lancement) et `workerId=wsl:<distribution>` ; ni `sourceRepository` ni `sourceCommit`.
   - Le bundle contient exactement `manifest.properties` et `index.scip`. La taille et le SHA-256 du manifeste égalent ceux du fichier. Le réseau est `DENY`, avec `networkDenyEnforced=true`.
   - Le décodeur du magasin a une branche v3 au jeu de champs exact. Le vérificateur de la voie compare projet, portée, empreinte, langage, provider et worker à la requête.
   - La source est un type scellé du moteur, commun au manifeste et à `WorkerRequest`.
   - Chaque format n'est accepté que par son exécuteur : la voie refuse v1 et v2, `DistributedIndexerExecutor` refuse v3.
4. **Scope systemd délégué.** Le worker est lancé par `systemd-run --user --scope -p Delegate=yes`, et la voie refuse sans repli si ce scope manque. La découverte existante (`LinuxCgroupJob`) y place le provider et active `memory`, `pids` et `cpu`.
5. **Environnement de `wsl.exe` en liste d'autorisation.** `wsl.exe` est lancé depuis le répertoire système de Windows, jamais résolu par le `PATH`. Son environnement passe par `ProviderProcessEnvironment.sanitize(Map, Map)` et se limite à `SystemRoot`, `WINDIR`, `TEMP`, `TMP`, `USERPROFILE`, `LOCALAPPDATA` et à un `PATH` réduit au répertoire système ; `WSLENV` est vide. La requête du worker ne contient ni secret ni chemin Windows absolu.
6. **Limite déclarée.** `networkDenyEnforced` est une déclaration de la distribution. La confiance repose sur le même jar exécuté des deux côtés, sur la sonde du backend dans la distribution et sur la vérification du manifeste. La documentation de la voie l'écrit.
7. **Lecture de SEC-0074, décision 3.** Le jar de l'installation Windows exécuté dans la distribution est le « MINOS Linux dans WSL2 » de cette décision. La voie ne s'annonce qu'après sa qualification sur les critères de SEC-0074 : installation, scope délégué, JDK et dépôt Maven visibles sans réseau, propriétaire des fichiers sur `/mnt/<lecteur>`, indexation réelle.
8. **Artefact recopié sous le run.** Le bundle est éphémère : il n'existe que le temps de sa vérification, puis il est supprimé. L'artefact accepté vit sous `runs/<runId>/` et relève du confinement du répertoire du run. Le bail du magasin est libéré avant le retour de `execute`.
9. **Worker Linux composé hors de la surface.** Il passe par un port de `minos-application` implémenté dans `minos-bootstrap`.
   - Le dépôt Maven désigné, le JDK du projet et l'installation de scip-java se lisent dans le fichier de configuration MINOS de la distribution, avec les clés de Linux natif : `minos.scip.java.maven-repository`, et `minos.scip.java.project-jdk` avec repli sur `JAVA_HOME`.
   - `wsl.exe --exec` ne transmet pas l'environnement de session de l'utilisateur, et le worker ne le cherche pas. Aucun shell de connexion ni profil utilisateur n'est exécuté pour découvrir un réglage.
   - Un réglage absent produit un refus qui nomme la clé et l'action.

Périmètre : option `--via-wsl` de `minos-cli`, ports de `minos-application`, câblage de `minos-bootstrap`, package `com.minos.runtime.local.wsl` de `minos-runtime-local`, transport de `minos-engine`. Hors périmètre : tout octroi AppContainer ou élévation, la levée du `BLOCKED` natif, l'ouverture du réseau du build ou le peuplement du dépôt Maven par MINOS (SEC-0076), et tout autre provider que scip-java dans la distribution.

## Do's and Don'ts

### Do

- Fournir la voie comme un `ProviderRuntimeManager` qui route scip-java seul, et importer par le port d'import, le staging et la promotion atomique existants.
- Exécuter le provider sous `strongestAvailableForManagedLocalProvider`, dans un scope systemd délégué, réseau `DENY`.
- Vérifier tout bundle par `DistributedArtifactBundleStore`, puis par le vérificateur de la voie, avant import ; recopier ensuite l'artefact sous le run, libérer le bail et supprimer le bundle.
- Composer le worker Linux par un port de `minos-application` implémenté dans `minos-bootstrap`.
- Lancer `wsl.exe` depuis le répertoire système, avec un environnement filtré et `WSLENV` vide.

### Don't

- Ne pas résoudre l'exécuteur natif d'un provider routé, ni lever le `BLOCKED` natif de scip-java.
- Ne pas passer par `selectForUntrustedCode`, `LocalRemoteIndexingRuntime`, `DistributedIndexerExecutor` ni `remote index`, ni créer de second coordinateur.
- Ne pas loger une empreinte SHA-256 dans `sourceCommit`, ni accepter v1 ou v2 par la voie, ni v3 par `DistributedIndexerExecutor`.
- Ne pas laisser un bail du magasin ouvert après `execute`.
- Ne pas nommer depuis `minos-cli` un type `com.minos.remote` ni un adaptateur.
- Ne pas lancer le provider hors d'un cgroup délégué ni retomber sur un backend plus faible.
- Ne pas transmettre l'environnement hérité, ni rendre public `isDeniedName`, ni passer un réglage par `WSLENV`.
- Ne pas découvrir un réglage par un shell de connexion, ni installer scip-java à la volée.

## Consequences

### Positive

- Un projet Java s'indexe depuis Windows sous le même confinement que sous Linux natif, sans conteneur privilégié ni octroi AppContainer.
- Aucun second coordinateur ni second mécanisme de transport : la voie réutilise l'orchestration, le contrat de worker et le magasin vérifié.
- Seule la voie demandée explicitement fournit une disponibilité, et seulement pour scip-java.
- Le même jar s'exécute des deux côtés : aucun décalage de version entre coordinateur et worker.

### Negative

- Un format de transport de plus (v3), avec ses validations et ses refus croisés. La source scellée restructure des types internes du moteur (`DistributedArtifactManifest`, `WorkerRequest`).
- Une copie de l'artefact par run, sous le répertoire du run.
- La voie dépend de la configuration WSL de l'utilisateur : WSL2, systemd, délégation des contrôleurs, bubblewrap, JVM 21, Maven 3.9.x, JDK du projet, dépôt désigné et scip-java installé dans la distribution. MINOS la vérifie, il ne l'installe pas.
- La qualification de bout en bout est manuelle, sur un poste Windows : la CI n'a pas de WSL2 avec systemd.

### Risks

- `networkDenyEnforced` repose sur une déclaration de la distribution (décision 6).
- Les droits POSIX sur `/mnt/<lecteur>` (DrvFs) n'ont pas de sens garanti. Le dossier d'échange est créé privé côté Windows, et le propriétaire des fichiers est un critère de qualification.
- `systemd-run --user` échoue quand `wsl.exe` le lance sans bus utilisateur ni `XDG_RUNTIME_DIR`. La sonde des prérequis le contrôle avant tout lancement.

### Réversibilité

L'option est additive et le format v3 est éphémère : retirer la voie ne laisse aucune donnée à migrer, et les index déjà promus restent lisibles. Le poste Windows perd alors toute indexation Java, et le diagnostic natif redit qu'aucune voie n'existe (SEC-0074, décision 1).

## Compliance and Enforcement

### Automated Enforcement

- `minos-cli` : `IndexCommandViaWslTest`, `IndexViaWslSideEffectsTest` (option et refus).
- `minos-application` : `WslIndexingRouteWiringTest` (port et câblage par le composeur).
- `minos-bootstrap` : `LocalWslJarChecksTest`, `LocalWslIndexingRouteTest`, `LocalWslPrerequisiteDiagnosticsTest`.
- `minos-runtime-local`, sonde et environnement : `WslPrerequisiteProbeTest`, `WslJarProbeProtocolTest`, `WslCommandJarProbeTest`, `WslCommandEnvironmentTest`.
- `minos-runtime-local`, artefact : `WslArtifactProvenanceTest` (refus croisés v1, v2 et v3, empreinte, projet, bundle supprimé, bail libéré), cas v3 de `DistributedIndexerExecutorProvenanceTest`, `DistributedArtifactBundleStoreTest`, `WslIndexerExecutorTest`.
- `minos-runtime-local`, exécution : `WslIndexWorkerTest` (import par promotion, échec sans changement d'instantané, délai, scip-java seul routé), `WslLinuxWorkerTest` (refus sans cgroup délégué, réglage absent nommé, réseau `DENY`), `LinuxSandboxJobCgroupViewTest`, `LinuxCgroupJobContainmentTest`.
- `minos-provider-scip` : `ScipJavaProcessPlanFactoryProjectJdkTest` (JDK désigné).
- `scripts/architecture/check-module-boundaries.py` : aucun type `com.minos.remote` nommé par `minos-cli` (A11), aucune dépendance d'adaptateur dans `minos-application`.
- `scripts/architecture/check-private-io.py` : dossier d'échange, bundle et copie sous le run par les primitives privées.
- Aucune règle Archgate compagnon : les contraintes portent sur des appels et des comportements, tenus par les tests et la revue.

### Manual Enforcement

- Le code de la voie ne référence ni `selectForUntrustedCode`, ni `LocalRemoteIndexingRuntime`, ni `DistributedIndexerExecutor`, ni `remote index`.
- Aucun second coordinateur, aucun appel à l'exécuteur natif d'un provider routé.

## References

- Changement OpenSpec : `openspec/changes/archive/2026-11-08-indexer-java-depuis-windows-par-wsl2/` (design D1 à D8, écart E5) ; spécification `openspec/specs/indexation-java-via-wsl/spec.md`.
- Dossier de capacité et preuves de qualification : [`indexation-java-via-wsl.md`](../../../architecture/diagrams/capacites/indexation-java-via-wsl.md) ; développeur : [`java-indexing-via-wsl.md`](../../../developer/java-indexing-via-wsl.md).
- Règle de sécurité : `.claude/rules/securite.md`, points 1, 3, 7 et 9.
- Vues arc42 : [section 9](../../../architecture/arc42/09-decisions.md).
- Mise en œuvre et état du code à l'origine : [fiche SEC-0079](mise-en-oeuvre/SEC-0079.md).
- Décisions liées : [SEC-0074](../../../architecture/adr/SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (décision 3, mise en œuvre ici), [SEC-0076](../../../architecture/adr/SEC-0076-depot-maven-designe-en-lecture-seule-et-maven-hors-ligne.md) (dépôt Maven désigné), [SEC-0070](../../../architecture/adr/SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) (artefacts de worker vérifiés, indexation distante fermée), [DATA-0006](../../../architecture/adr/DATA-0006-promouvoir-les-index-de-maniere-atomique.md) (promotion atomique), [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) (racine de composition), [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md) (direction des dépendances).
