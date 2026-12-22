---
id: SEC-0070
title: "Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable"
domain: security
rules: true
files: ["minos-runtime-local/src/main/java/**/WorkerSandboxQualification.java", "scripts/docs/product-facts.py"]
---

# Confiner tout provider par l'OS et garder fermée l'indexation distante de code non fiable

## Context

Pour indexer un projet, MINOS lance un provider : un outil externe qui lit le code, et parfois le compile. Ce code n'a pas été écrit par MINOS. Il n'est pas de confiance, pas plus que le réseau ni le worker, c'est-à-dire le processus qui exécute le provider pour le compte de MINOS.

Deux questions se posent :

- **Que faut-il croire ?** Une URL distante, une branche mobile ou un résultat de worker ne sont pas des preuves reproductibles. Un secret peut fuir dans une URL, un journal, la configuration Git ou un manifeste. Une archive non bornée, ou un `index.scip` dont la provenance est seulement déclarée, peut contourner la préparation et la promotion atomique des snapshots.
- **Qu'est-ce qui confine vraiment ?** Une séparation de processus n'est pas un bac à sable : elle ne prouve ni le refus du réseau ni le confinement du système de fichiers. La présence d'un exécutable ne prouve pas que le noyau et la politique de sécurité de l'hôte (LSM) autorisent le bac à sable. Une limite par processus, comme celles de `prlimit`, se multiplie à chaque `fork` ; seule une frontière de job agrégée borne tout l'arbre du provider.

Aucune des deux plateformes n'offre à un utilisateur non privilégié un quota disque par job appliqué par l'OS. Windows ne l'atteint pas avec l'architecture AppContainer. Linux l'atteindrait au prix d'un prérequis root de plus.

### Critères de décision

1. Une revendication d'isolation est exactement vraie. Ce critère prime : une revendication inexacte est pire qu'une absence de revendication.
2. Un contrôle impossible produit un refus avant l'exécution, jamais une garantie affaiblie.
3. Le résultat d'un worker se vérifie sans faire confiance au worker.
4. Le prérequis demandé à l'opérateur reste proportionné au besoin.

### Alternatives

Pour l'indexation distante de code non fiable, deux options ont été étudiées le 2026-09-26 ([ADR-0041](../../project/history/adr/0041-indexation-distante-de-code-non-fiable.md), § 2 à § 7) :

| Critère et seuil | Situation étudiée | Option (a) : quota de projet sous Linux | Option (b) : fermeture par décision | Preuve |
|---|---|---|---|---|
| Quota d'écriture `OS_ENFORCED` sur les octets et les entrées | supervisé par MINOS sur les deux OS | atteint sur un hôte Linux provisionné ; hors d'atteinte sous Windows | non atteint, et déclaré comme tel | ADR-0041, § 2.1 et § 3 |
| Revendication exacte sur tous les OS | exacte, mais refus sans diagnostic | conditionnelle : Linux provisionné seulement | exacte partout, refus diagnosticable | ADR-0041, § 6 |
| Prérequis de l'opérateur | aucun pour ce quota | exécution root à l'installation, volume XFS ou ext4 avec quota de projet | aucun | ADR-0041, § 4 et § 5 |
| Coût estimé | sans objet | 9 à 11 jours-personne | 4 à 5 jours-personne | ADR-0041, § 4 et § 5 |

L'option (a) est écartée parce qu'elle ne rend pas la revendication vraie sous Windows, ajoute un prérequis root et lie MINOS au système de fichiers de l'opérateur. Un besoin confirmé d'indexation distante inverserait le choix pour Linux ; aucune demande n'était documentée à la date de l'étude.

Les autres options sont écartées depuis les décisions d'origine :

- **Indexer directement le `HEAD` d'une branche** (ADR-0033) : le résultat n'est pas reproductible.
- **Placer un jeton dans l'URL ou le manifeste** (ADR-0033) : la fuite serait persistante.
- **Importer directement l'archive du worker** (ADR-0033) : elle contournerait la validation et la préparation.
- **Traiter une séparation de processus comme un bac à sable** (ADR-0036) : la revendication dépasserait ce que l'OS garantit.
- **Annoncer un bac à sable sur la présence d'un outil** (ADR-0036) : le noyau ou le LSM peut refuser les espaces de noms même quand `bwrap` est installé.
- **Rétrograder `DENY` en `ALLOW` sans le dire** (ADR-0036) : l'intention de sécurité de l'appelant serait violée.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire, qui réunit les décisions des ADR-0033, ADR-0036 (§ 3), ADR-0038 et ADR-0041.

L'option (b) est retenue : elle seule tient une revendication exacte sur tous les OS. Tout provider s'exécute sous une frontière, et l'indexation distante de code non fiable reste fermée.

### 1. Sources distantes épinglées

1. Une source distante est décrite par `RemoteRepositoryRequest` : endpoint HTTPS officiel `github.com` ou `gitlab.com`, ref canonique, commit SHA-1 complet, sous-répertoire relatif et politique `FETCH_ONLY`.
2. Un secret est référencé par le nom de sa variable d'environnement et résolu uniquement pendant le clone. Ni sa valeur ni sa référence ne sont écrites dans l'origin Git, les métadonnées de cache, les manifestes ou les évidences de la CLI.
3. `JGitRemoteRepositoryMaterializer` clone sans sous-module dans une entrée temporaire. Il vérifie l'origin, le `HEAD` exact, la propreté de l'arbre de travail et le confinement du sous-répertoire, puis publie atomiquement dans un cache reconstructible et borné.

### 2. Artefacts de worker vérifiés

4. `DistributedIndexing.Worker` ne dépend d'aucun provider. L'isolation déclarée est `PROCESS_EPHEMERAL_WORKSPACE` et la politique réseau est obligatoire. Un worker n'accepte `DENY` que s'il prouve réellement que l'OS applique ce refus du réseau.
5. Le transport `minos-distributed-artifact-v1` est un ZIP qui contient exactement `manifest.properties` et `index.scip`. Le manifeste porte la source, le commit, le run, le projet, le langage, le provider et sa version, le worker, l'isolation, le réseau, les temps, la taille et le SHA-256. Le format `minos-distributed-artifact-v2` y ajoute `projectRelativeRoot`, pour les monorepos à plusieurs modules.
6. Le coordinateur valide en mode fail-closed le format, les chemins, les bornes, la somme de contrôle et la concordance intégrale de la provenance. Il compare aussi le `projectRelativeRoot` du manifeste à celui de la requête, ce qui rend impossible un échange de portée entre modules. L'archive reçue est détruite après acceptation ou rejet ; seul subsiste le cache vérifié et borné.
7. L'artefact accepté passe par `ScipSymbolSnapshotImporter`, puis par la préparation et la promotion atomique ([DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md)). Les snapshots structurés restent l'autorité.

### 3. Revendications de bac à sable qualifiées par plateforme

- `WorkerSandboxBackend` expose une `NetworkGuarantee`. `WorkerSandboxQualification` expose les dispositions de refus réseau, de confiance et de plateforme.
- Le backend à processus seul reste explicite : `PROCESS_EPHEMERAL_WORKSPACE`, `NetworkGuarantee.NONE`, `FAIL_CLOSED_NOT_ENFORCED`, `UNTRUSTED_CODE_UNSUPPORTED`, `WORKER_SANDBOX_CLAIM_PROHIBITED`.
- `DENY` est rejeté avant l'exécution du provider dès que le backend choisi ne prouve pas que l'OS l'applique. Il n'est jamais rétrogradé en `ALLOW`.
- **Linux.** `LinuxBubblewrapWorkerSandboxBackend` utilise `bubblewrap --unshare-all` :
  - `DENY` donne un espace de noms réseau isolé ; seul `ALLOW` partage explicitement le réseau de l'hôte ;
  - la racine de l'hôte est montée en lecture seule, et seules les racines d'espace de travail, d'artefact et de run sont accessibles en écriture ;
  - les capacités sont retirées ;
  - `prlimit` borne par processus l'espace d'adressage, les fichiers ouverts et la CPU, tandis que le cgroup borne le nombre de processus (§ 4) ;
  - une sonde d'exécution bornée précède toute annonce `OS_ENFORCED` ;
  - la qualification sur Ubuntu 24.04 charge le profil AppArmor `bwrap-userns-restrict` fourni par la distribution, pour tester la même frontière d'espaces de noms non privilégiés que la production ;
  - si la politique du noyau ou du LSM, ou un outil requis, ne permet pas le bac à sable, la découverte échoue et MINOS reste en processus seul, fail-closed.
- **Windows.** `WindowsAppContainerWorkerSandboxBackend` utilise un jeton AppContainer :
  - son ensemble de capacités est vide pour `DENY` ; pour `ALLOW`, il porte la seule capacité système `internetClient` ;
  - `TokenIsAppContainer` est vérifié avant la reprise du processus fils ;
  - les droits ACL accordés sont temporaires et limités aux racines possédées par MINOS ou par le provider ; aucune ACL système de Windows n'est modifiée ;
  - un Job Object borne les processus actifs, la mémoire du job et la CPU, et tue ses processus à sa fermeture ; le § 4 le durcit.
- Une implémentation propre à un OS n'est acceptée qu'avec des tests négatifs d'évasion du réseau et des fichiers, et un test de chemin réel `ProcessIndexerExecutor → sandbox → provider → artefact`.

### 4. Confinement des ressources agrégé et par dimension

- `WorkerResourceContainment` décrit chaque dimension : processus agrégés, mémoire agrégée, CPU agrégée, durée réelle, octets écrits, entrées écrites, terminaison des descendants et récupération des fichiers de travail. Chacune porte une disposition parmi `OS_ENFORCED`, `SUPERVISED_HARD_KILL`, `MEASURED_ONLY` et `UNAVAILABLE`.
- `WorkerSandboxQualification` refuse structurellement `UNTRUSTED_CODE_SUPPORTED` sans une frontière de job `OS_ENFORCED` sur les quatre dimensions agrégées et au moins une application pendant l'exécution sur les autres. Une limite par processus n'est jamais présentée comme une garantie agrégée.
- **Linux : cgroup v2.** Un cgroup v2 est dédié au run, au provider et à la portée :
  - il est créé avant l'exécution et configuré avec `memory.max`, `memory.swap.max`, `pids.max` et `cpu.max`, relus depuis le noyau ;
  - le processus du bac à sable le rejoint avant l'exec du code non fiable, et il est invisible depuis le bac à sable ;
  - il est détruit par `cgroup.kill`, puis supprimé ;
  - `pids.max`, obligatoire, borne seul le nombre de processus de l'arbre du provider. `prlimit --nproc` n'est pas passé : `RLIMIT_NPROC` plafonne les tâches de l'utilisateur réel, threads de l'hôte compris, et ne borne ni un processus ni l'arbre du provider ;
  - `prlimit` garde `RLIMIT_AS`, `RLIMIT_NOFILE` et `RLIMIT_CPU` en défense en profondeur ;
  - sans racine cgroup déléguée et réellement sondée, le backend Linux n'existe pas et l'exécution non fiable échoue avant le lancement du provider.
- **Windows : Job Object durci.** Il est créé et configuré avant le processus contenu. Ce processus est créé suspendu, vérifié par `TokenIsAppContainer`, assigné, puis vérifié par `IsProcessInJob` avant `ResumeThread`. Les limites appliquées sont relues par `QueryInformationJobObject`. Tout breakaway, c'est-à-dire toute sortie du job, est refusé. Une limite de temps CPU de job s'ajoute, et `TerminateJobObject` est appelé sur tous les chemins de sortie.
- **Windows : droits accordés au SID du conteneur.** Chaque chemin est inscrit au journal de récupération du run avant `icacls /grant`. La reprise qui prouve la mort du propriétaire, par un verrou exclusif, retire chaque droit journalisé ; une propriété non prouvable n'est jamais récupérée. `scripts/windows/Find-MinosAppContainerGrants.ps1` recense en lecture seule les entrées que rien ne journalise, et ne les retire qu'avec `-Remove` et une confirmation. Les classes de tests qui démarrent le vrai bac à sable vérifient en fin de classe qu'aucune entrée nouvelle ne reste sur le JDK.
- **Résidus.** Le résidu du provider dans le run est récupéré après un succès, une erreur, un dépassement de délai ou un dépassement de budget. La rétention traite un ancien run illisible ou hors budget comme récupérable en priorité, borne la suppression par invocation et met le reliquat en quarantaine au lieu de propager un échec. [BE-0039](BE-0039-reprise-indexation-apres-interruption.md) complète cette rétention.
- **Aucun provider sans frontière.** Aucun exécuteur de `minos-runtime-local` ne lance un provider sans frontière :
  - `ProcessIndexerExecutor.execute` refuse, avec le message fixe « provider process requires an ownership or sandbox boundary », avant toute création de répertoire de run ;
  - toute exécution passe par `executeSandboxed`, avec le transformateur qu'une frontière fournit ;
  - le backend natif ne peut pas exécuter un exécuteur de processus nu ;
  - le constructeur de `StrongProcessOwnershipIndexerExecutor` sans politique réseau n'est pas visible hors de son package ;
  - un test qui exerce le processus lui-même passe par `UnboundedProcessForTests`, seul contournement nommé, qui ne prouve aucune frontière.

### 5. Quota d'écriture : supervision, jamais garantie de l'OS

Pendant l'exécution, MINOS applique un budget d'octets **et** d'entrées sur toutes les racines où le provider peut écrire, et détruit la frontière de job au dépassement. Il déclare ce budget `SUPERVISED_HARD_KILL`, jamais `OS_ENFORCED`.

Cette supervision est une décision, pas un état transitoire en attente d'une primitive. `UNTRUSTED_CODE_SUPPORTED` exige un quota `OS_ENFORCED` sur les octets et les entrées, et aucun backend intégré ne l'atteint.

### 6. Indexation distante de code non fiable fermée par décision

- L'indexation distante de code non fiable reste fermée par décision, sur tous les OS, en `ALLOW` comme en `DENY`. Un environnement sans bac à sable qualifié pour du code non fiable n'exécute aucun provider distant.
- `WorkerSandboxQualification` ajoute, dans son unique branche de rétrogradation, la limitation lisible par machine `WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041`. Ce point unique couvre tout backend futur. Cet identifiant est une sortie publique stable et reste inchangé : il nomme la décision par son numéro d'origine, que le présent ADR reprend.
- La sélection du backend est rapportée. `WorkerSandboxSelection` distingue trois causes :
  - `REJECTED_BY_DECISION`, seule cause qui cite la décision ;
  - `NO_OS_BACKEND_AVAILABLE` : prérequis manquant, ou plateforme sans backend intégré ;
  - `EXECUTOR_NOT_SANDBOX_CAPABLE` : refus du worker, en défense en profondeur.
- La sélection émet un WARNING qui porte les identifiants de backend et les codes des dimensions manquantes, jamais un chemin. Son libellé distingue un prérequis à fournir d'une plateforme sans backend.
- `minos doctor` comporte une section `workerSandbox`, en texte et en JSON : backend local géré retenu, backend « code non fiable » retenu, `remoteIndexing: UNAVAILABLE`, codes manquants et renvoi à la décision, sans chemin. Le verdict `ready` n'en dépend pas, car la fermeture est une décision et non une panne.
- `remote index` refuse **avant** toute matérialisation, tout enregistrement de projet et tout épinglage de source, avec le même diagnostic. Le contrôle vit dans `RemoteIndexingUseCase`, que `LocalRemoteIndexOperations` appelle. La sélection qu'il lit est obligatoire : aucune valeur ne désactive ce contrôle, et seuls les tests du transport injectent une sélection qualifiée factice.
- Le transport distant n'est pas supprimé. Il est fermé par décision, et ses tests prouvent le contrat qu'un futur backend devra honorer.
- Rouvrir l'indexation distante de code non fiable exige un ADR qui remplace celui-ci, fondé sur un besoin confirmé.

Périmètre : `minos-runtime-local` (exécution et confinement), `minos-engine` et `minos-integration-git` (sources et artefacts distants), `minos-application` et `minos-cli` (refus et diagnostic). Hors périmètre : GitHub ou GitLab Enterprise, SSH, sous-modules, LFS externe, ordonnanceur, workers non fiables et multi-tenant ; le transport entre Windows et une distribution WSL ([SEC-0079](SEC-0079-indexation-java-depuis-windows-par-wsl2.md)) ; les filtres Git d'un dépôt distant ([SEC-0083](SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md)).

### Architecture et migration

```mermaid
flowchart TD
    remote["remote index"] --> check{"bac à sable qualifié<br/>pour du code non fiable ?"}
    check -->|"non, sur tous les OS"| refusal["refus avant toute matérialisation,<br/>diagnostic et limitation publique"]
    check -.->|"seulement après un ADR de remplacement"| fetch["source épinglée et cache borné"]
    fetch -.-> worker["worker et artefact"]
    worker -.-> coordinator["coordinateur : validation fail-closed"]
    coordinator -.-> promotion["préparation et promotion atomique"]
    local["indexation locale d'un provider géré"] --> backend{"frontière de l'OS<br/>sondée avec succès ?"}
    backend -->|non| stop["refus avant le lancement"]
    backend -->|oui| boundary["bubblewrap et cgroup v2, ou<br/>AppContainer et Job Object"]
    boundary --> supervision["provider sous quota d'écriture supervisé"]
    supervision --> promotion
```

Les traits pointillés montrent le transport fermé par décision. L'indexation **locale** des providers gérés utilise les bacs à sable, sous le contrat plus étroit du provider local géré : le quota d'écriture supervisé y suffit.

La décision ne migre aucune donnée persistée : le cache des sources distantes et celui des artefacts sont reconstructibles. Les formats d'artefact v1 et v2 coexistent, et le manifeste nomme le sien. Le passage à une indexation distante ouverte a une seule porte : l'ADR de remplacement prévu au § 6.

## Do's and Don'ts

### Do

- Décrire une source distante par `RemoteRepositoryRequest` et ne résoudre un secret que pendant le clone, depuis le nom de sa variable d'environnement.
- Valider intégralement l'artefact d'un worker, `projectRelativeRoot` compris, avant de le faire passer par `ScipSymbolSnapshotImporter`, la préparation et la promotion atomique.
- Rejeter `DENY` avant l'exécution du provider quand le backend choisi ne prouve pas que l'OS l'applique.
- Accompagner toute implémentation propre à un OS d'une sonde d'exécution, de tests négatifs d'évasion et d'un test de chemin réel.
- Déclarer chaque dimension par `WorkerResourceContainment`, avec sa disposition réelle.
- Sous Linux, relire les limites du cgroup depuis le noyau avant l'exec, et borner le nombre de processus par `pids.max`.
- Sous Windows, vérifier `IsProcessInJob` avant `ResumeThread`, appeler `TerminateJobObject` sur tous les chemins de sortie et journaliser chaque droit avant `icacls /grant`.
- Récupérer le résidu du provider quelle que soit l'issue du run.
- Refuser `remote index` avant toute matérialisation, journaliser le refus et le rendre diagnosticable par `minos doctor`.
- Aligner les revendications (README, documents, `WorkerSandboxQualification`) sur ce que l'OS applique, et faire évoluer le test verrou avec la décision sans jamais le supprimer.

### Don't

- N'écrire ni la valeur ni la référence d'un secret dans l'origin Git, les métadonnées de cache, les manifestes ou les évidences de la CLI.
- Ne pas indexer directement le `HEAD` d'une branche ; ne pas importer directement le ZIP du worker.
- Ne pas traiter une séparation de processus comme un bac à sable, ni annoncer un bac à sable sur la seule présence d'un outil.
- Ne pas rétrograder silencieusement `DENY` en `ALLOW`.
- Ne pas déclarer `UNTRUSTED_CODE_SUPPORTED` sans frontière de job `OS_ENFORCED` sur les quatre dimensions agrégées, ni présenter une limite par processus comme une garantie agrégée.
- Ne pas passer `prlimit --nproc` ; ne pas exécuter de code non fiable sous Linux sans racine cgroup déléguée réellement sondée.
- Ne pas déclarer le quota d'écriture `OS_ENFORCED` : il est `SUPERVISED_HARD_KILL`.
- Ne pas lancer un provider sans frontière depuis `minos-runtime-local`.
- Ne pas laisser un résidu ni un ancien run hors budget bloquer le run suivant.
- Ne pas prévoir de valeur qui désactive le refus précoce de `remote index`.
- Ne pas rouvrir `remote index` pour du code non fiable sans ADR qui remplace celui-ci.
- Ne pas renommer la limitation publique `WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041`.

## Consequences

### Positive

- Une branche qui avance entre la demande et le clone produit un échec, jamais un autre snapshot silencieux. Le cache est une optimisation locale reconstructible, pas une autorité.
- Une revendication `UNTRUSTED_CODE_SUPPORTED` correspond exactement au confinement applicable sur l'hôte. Un `fork` ne multiplie aucune limite agrégée et aucun descendant ne survit au run.
- Un provider ne peut ni remplir le disque, ni épuiser les entrées, ni empoisonner `runsRoot` sans être détruit.
- L'absence d'une primitive se traduit par un refus avant exécution, journalisé et diagnosticable.
- La disponibilité du bac à sable est sondée, jamais déduite du nom d'un exécutable.
- Un futur backend conteneur ou machine virtuelle peut implémenter le même port et prouver `DENY` sans modifier le cœur ni la CLI.

### Negative

- `remote index` est indisponible sur tous les OS.
- Le backend natif de référence exige un `ALLOW` explicite, car il ne revendique pas une isolation réseau qu'il ne possède pas.
- Linux exige une délégation cgroup v2 (unité systemd `Delegate=yes` ou `MINOS_SANDBOX_CGROUP_ROOT`) et des primitives `bubblewrap` et util-linux que la politique LSM et celle des espaces de noms utilisateur autorisent. La qualification déplace le processus MINOS dans un cgroup enfant dédié, pour que la racine déléguée porte `cgroup.subtree_control`.
- Windows exige un cycle de vie correct des ACL et une interopérabilité entre PowerShell et Win32 pour l'AppContainer.
- La supervision d'écriture ajoute un parcours périodique borné des racines accessibles au provider.

### Risks

- Un index SCIP ne prouve ni flux de contrôle, ni def-use, ni flux de données, ni capacité de sécurité. [BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md), [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) et [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) s'appliquent à tout artefact distant accepté.
- Un chemin inscriptible ajouté hors des racines supervisées échapperait au budget d'écriture. Toute nouvelle racine se déclare dans la supervision.

### Réversibilité

- **Fermeture de `remote index`.** Le retour arrière est l'option (a) : un ADR de remplacement, décidé par le propriétaire sur un besoin confirmé, puis le provisionnement du quota de projet et la scission du test verrou. Le transport est conservé, il n'y a donc pas de point de non-retour. Windows resterait fermé. La variante est chiffrée dans l'ADR-0041, § 4.
- **Confinement des providers.** Analyse du 2026-12-22 : aucun retour arrière n'est prévu, car retirer une frontière rouvrirait l'exécution de code non fiable sans confinement. Un backend défaillant se retire seul : la découverte échoue et le provider est refusé.
- **Contrôle d'intégrité.** Les caches se reconstruisent ; le SHA-256 du manifeste et la revalidation de la source valent contrôle.

## Compliance and Enforcement

### Automated Enforcement

Gates du job `invariants` ; `scripts/remediation/check-post-mne.py` lance les deux premiers :

- `scripts/quality/check-remote-distributed-consistency.py` : validation de `RemoteRepositoryRequest` (hôtes, `https`, SHA-1 complet, `FETCH_ONLY`, ni `http://`, ni `ssh://`, ni `git@`), clone sans sous-module ni journalisation de secret, caches bornés, SHA-256 du manifeste, câblage par la racine de composition (`WorkerSandboxBackends.selectForUntrustedCode(home)`), noms des tests qui portent chaque contrat, et accord des documents (jalon M25, ADR-0033 archivé, guides utilisateur et développeur).
- `scripts/quality/check-vertical-decomposition-consistency.py` : `NetworkGuarantee.NONE` et `NetworkGuarantee.OS_ENFORCED` dans `WorkerSandboxBackend` ; `FAIL_CLOSED_NOT_ENFORCED`, `UNTRUSTED_CODE_UNSUPPORTED` et `WORKER_SANDBOX_CLAIM_PROHIBITED` dans `WorkerSandboxQualification` ; refus fail-closed de `DENY` dans `LocalIsolatedIndexWorker`.
- `scripts/docs/product-facts.py --check` : `OS_ENFORCED` exigé sur les octets et les entrées dans `WorkerResourceContainment.unmetRequirements()`, limitation littérale dans `WorkerSandboxQualification`, citation « ADR 0041 » dans `STATUS.md`, le README, `docs/developer/remote-worker-sandbox-disposition.md` et `docs/user/remote-indexing.md`, et refus de l'ancien nom du test verrou dans le README.

Règles Archgate, par `archgate check --adr SEC-0070`, dans `SEC-0070-code-non-fiable-confinement-et-indexation-distante.rules.ts` :

- `decision-limitation-in-code` refuse l'absence du littéral `"WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041"`, hors commentaires, dans `WorkerSandboxQualification`.
- `product-facts-requires-limitation` refuse que `scripts/docs/product-facts.py` cesse de comparer un texte à ce littéral.
- La frontière de job et la qualification d'un bac à sable n'ont pas de règle Archgate : ce sont des comportements, prouvés par sonde et tests négatifs.

Tests de `minos-runtime-local`, par `./mvnw verify` :

- `WorkerResourceContainmentTest`, dont le test verrou `currentOsBackendsStayFailClosedByDecisionAdr0041` : les backends intégrés restent rétrogradés pour du code non fiable ;
- `WorkerSandboxQualificationTest` : aucune revendication de `DENY` ni de code non fiable sans preuve de l'OS ;
- `WorkerSandboxBackendsTest` : sélection rapportée, trois causes, WARNING sans chemin ;
- `LinuxBubblewrapWorkerSandboxBackendTest` : réseau isolé pour `DENY`, aucun `--nproc` ;
- `LinuxCgroupJobContainmentTest` (Linux) et `WindowsJobObjectContainmentTest` (Windows) : limites agrégées réellement appliquées, aucun descendant survivant ;
- `ProcessIndexerExecutorBoundaryRefusalTest` : aucun provider sans frontière.

Tests de `minos-cli` : `LocalRemoteIndexOperationsRefusalTest` (refus avant toute matérialisation, sélection obligatoire) et `DoctorCommandTest` (indexation distante indisponible, cause et codes, sans chemin).

### Manual Enforcement

- Une nouvelle revendication de bac à sable s'appuie sur une sonde d'exécution et des tests négatifs.
- Une nouvelle dimension ou un nouveau backend déclare sa disposition réelle, sans promouvoir une supervision en garantie de l'OS.
- Tout nouveau chemin d'import d'artefact distant passe par la validation du coordinateur et par la préparation.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Besoin d'indexation distante de code non fiable | un besoin confirmé | non datée | propriétaire | écrire l'ADR de remplacement à partir de l'ADR-0041, § 4 |
| Disposition du quota d'écriture d'un backend | `OS_ENFORCED` prouvé sur les octets et les entrées | non datée | propriétaire | réexaminer le § 5 et le § 6 |
| Racines où un provider peut écrire | une racine hors supervision | à chaque PR | relecteur de la PR | la déclarer dans la supervision, ou refuser la PR |

## References

- Spécification courante : [`confinement-code-non-fiable`](../../../openspec/specs/confinement-code-non-fiable/spec.md) ; vue : [dossier de la capacité](../diagrams/capacites/confinement-code-non-fiable.md).
- Vues arc42 : [section 8](../arc42/08-concepts-transverses.md), [section 9](../arc42/09-decisions.md).
- Documentation : [`remote-indexing.md`](../../user/remote-indexing.md) (utilisateur), [`remote-distributed-indexing.md`](../../developer/remote-distributed-indexing.md) et [`remote-worker-sandbox-disposition.md`](../../developer/remote-worker-sandbox-disposition.md) (développeur).
- Preuves de qualification : [`M25_EXECUTION.md`](../../project/roadmap/M25_EXECUTION.md), [`M28_EXECUTION.md`](../../project/roadmap/M28_EXECUTION.md). La disposition du jalon M25 pour un worker natif en `ALLOW` n'est pas l'état d'exploitation : le § 6 prévaut.
- Mise en œuvre, contexte sourcé et contrôles détaillés : [fiche SEC-0070](../../project/history/adr/mise-en-oeuvre/SEC-0070.md).
- Remplace : [ADR-0033](../../project/history/adr/0033-immutable-remote-revisions-and-verified-worker-artifacts.md) (points 1 à 7), [ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) § 3 (§ 3), [ADR-0038](../../project/history/adr/0038-aggregate-worker-resource-containment.md) (§ 4 et § 5), [ADR-0041](../../project/history/adr/0041-indexation-distante-de-code-non-fiable.md) (§ 5 et § 6, étude des options et sources externes).
- Décisions liées : [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition), [ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) (fermeture de `remote index` tenue pour invariant), [SEC-0061](SEC-0061-deux-niveaux-de-confidentialite-pour-l-ecriture-de-fichiers-prives.md) (E/S privées), [SEC-0074](SEC-0074-java-non-indexable-depuis-windows-voie-wsl2.md) (frontière AppContainer à ne pas élargir), [SEC-0071](SEC-0071-plan-de-controle-d-equipe-embarque.md) et [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (autres parts de l'ADR-0036).
