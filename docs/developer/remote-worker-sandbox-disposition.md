# Remote worker — disposition d’isolation et de confinement

L’indexation distante traite le provider et le dépôt matérialisé comme du code non fiable. Une copie dans une workspace éphémère et un processus distinct ne suffisent donc jamais : le provider doit être lancé par un backend OS dont la qualification annonce `UNTRUSTED_CODE_SUPPORTED` sur la plateforme courante. **Aucun backend intégré ne l’annonce aujourd’hui, par décision** ([ADR 0041](../project/history/adr/0041-indexation-distante-de-code-non-fiable.md)) : voir « Backends intégrés » ci-dessous.

## Contrat fail-closed

`LocalIsolatedIndexWorker` vérifie la qualification avant toute copie ou exécution, indépendamment de la politique réseau :

- `ALLOW` autorise le réseau **dans** une sandbox OS qualifiée ;
- `DENY` exige en plus une preuve de blocage réseau `OS_ENFORCED` ;
- `native-process-ephemeral-workspace-v1` reste `UNTRUSTED_CODE_UNSUPPORTED` et est refusé avec `ALLOW` comme avec `DENY` ;
- aucun opt-in unsafe permettant d’exécuter du code distant avec les droits de l’hôte n’existe.

Cette disposition conserve l'invariant diagnostique `WORKER_SANDBOX_CLAIM_PROHIBITED` : un backend process-only ne peut jamais revendiquer le statut d'une sandbox OS qualifiée.

La provenance, les checksums, le bundle distribué, le rejet des symlinks, les budgets de source et les règles `.gitignore`/`.minosignore` restent appliqués en complément de la sandbox.

## Trois responsabilités distinctes, jamais confondues

Le backend Docker MCP recouvre trois plans qui ne partagent ni le même modèle de menace ni la même garantie :

| Plan | Rôle | Isolation |
|---|---|---|
| **Docker MCP query** (`minos-mcp`) | sert l'index déjà construit aux clients MCP | conteneur `read_only`, non-root, `network_mode: none` (pile connectée : réseau interne `minos-runtime` seulement) |
| **Docker MCP admin** (`minos-admin`) | administre (`doctor`, `tools`, `project add`, `index-status`, `semantic`, `hybrid`) ; **n'exécute aucun provider** : `index` y est refusé (`UNSUPPORTED_BY_BACKEND`), `remote index` aussi, avant tout processus fils | conteneur durci (`cap_drop: [ALL]`, non-root, `no-new-privileges`, racine en lecture seule) ; il ne peut pas obtenir de sandbox OS (pas de `bwrap`, user namespaces refusés par le profil seccomp par défaut, cgroup en lecture seule), donc aucun code de projet n'y est compilé ni lancé |
| **Remote worker** (`LocalIsolatedIndexWorker`) | exécute un provider sur du dépôt/code **non fiable** | exigerait une sandbox OS qualifiée pour le code non fiable (`UNTRUSTED_CODE_SUPPORTED`) ; **aucun backend intégré ne l’est** — Bubblewrap+cgroup v2 et AppContainer sont écartés par décision ([ADR 0041](../project/history/adr/0041-indexation-distante-de-code-non-fiable.md)) — donc refuse fail-closed |

Le plan admin Docker n'est **pas** le sandbox remote-worker qualifié : à l'intérieur d'un conteneur déjà durci, MINOS ne peut structurellement pas construire une seconde sandbox Bubblewrap/cgroup2 imbriquée. C'est attendu, pas une panne — mais cela ne doit jamais être confondu avec une qualification remote-worker, ni la remplacer silencieusement. Faute de sandbox, le plan admin **ne lance aucun provider** : la garde `StrongProcessOwnershipIndexerExecutor` (sélection `strongestAvailableForManagedLocalProvider`) refuse avant de copier le projet, et `StrongProcessOwnershipIndexerExecutorTest` verrouille ce refus. L'indexation par provider se fait sur l'hôte natif (sandbox qualifiée pour les providers locaux gérés) ; le plan Docker sert l'index déjà construit.

### Invariant

> Une capability volontairement non disponible pour le backend sélectionné ne bloque pas une installation sans rapport avec cette capability. En revanche, toute exécution de code non fiable nécessitant cette capability reste strictement interdite tant qu'un sandbox remote-worker qualifié n'est pas disponible.

Concrètement (`ProviderRuntimeStatus.State`, `com.minos.runtime`) :

- un provider dont la sandbox « managed local provider » (`WorkerSandboxBackend.supportsManagedLocalProvider()`) n'est pas fournie par le backend Docker est rapporté `UNSUPPORTED_BY_BACKEND` — jamais `READY` (la capability plus forte reste réellement absente) et jamais `BLOCKED` (ce n'est pas une panne : le conteneur est déjà la frontière pour ce plan) ;
- sur un hôte natif, la même absence de sandbox qualifiée reste `BLOCKED` — là, la sandbox aurait dû être qualifiable, et son absence est une vraie panne bloquante ;
- `ToolsCommand`'s `tools verify`/`tools verify --all` exclut explicitement `UNSUPPORTED_BY_BACKEND` du calcul « notReady », mais bloque toujours sur tout autre état non-`READY` — un provider réellement requis et cassé continue de faire échouer la porte d'installation, `--all` ou non ;
- ce mécanisme ne touche ni aux critères de qualification de `supportsUntrustedCode()`, ni au sélecteur strict `WorkerSandboxBackends.selectForUntrustedCode()` utilisé par `LocalIsolatedIndexWorker` et par le refus précoce de `remote index` (`strongestAvailable()` en rend le même backend) : le contrat remote-worker ci-dessus reste inchangé et fail-closed dans tous les cas.

## Confinement agrégé des ressources

`WorkerResourceContainment` décrit, dimension par dimension, ce que la plateforme garantit réellement. Trois dispositions distinctes ne sont jamais confondues :

| Disposition | Signification |
|---|---|
| `OS_ENFORCED` | le noyau refuse lui-même le dépassement ; ni un `fork`, ni la mort de MINOS ne contournent la limite |
| `SUPERVISED_HARD_KILL` | MINOS observe la dimension **pendant** l’exécution, à une période bornée, et détruit toute la frontière de job au premier dépassement |
| `MEASURED_ONLY` | valeur connue seulement après coup : diagnostic, jamais une garantie |
| `UNAVAILABLE` | la primitive n’existe pas sur cet hôte ou cette configuration |

Une limite **par processus** (`RLIMIT_AS`, `RLIMIT_NOFILE`, `RLIMIT_CPU`) est multipliée par chaque `fork` : elle reste une défense en profondeur et n’est jamais déclarée `OS_ENFORCED` sur une dimension agrégée. `RLIMIT_NPROC` n’est pas posé : il compte toutes les tâches de l’utilisateur réel, hôte compris, et ferait échouer le lancement d’un compte déjà chargé (MINOS-AUD-H17, ADR 0038) ; le nombre de processus est borné par `pids.max`.

Sous Linux, le cgroup du job est monté en lecture seule sur `/sys/fs/cgroup` dans le bac à sable (`LinuxBubblewrapWorkerSandboxBackend.jobCgroupView`) : dans son espace de noms cgroup, le provider y lit `memory.max` et `cpu.max` de son propre job, et une JVM y dimensionne son tas et ses threads au lieu de les calculer sur l'hôte, ce qui garde ses réservations sous la limite `RLIMIT_AS`. Aucune option ni variable n'est posée, donc aucune JVM n'écrit de bandeau dans la sortie du build analysé. Ce n'est pas une limite : la mémoire et la CPU restent bornées par `memory.max` et `cpu.max`, que le provider ne peut pas modifier.

`UNTRUSTED_CODE_SUPPORTED` exige (`WorkerResourceContainment.unmetRequirements()`) :

- `OS_ENFORCED` sur le nombre de processus agrégé, la mémoire agrégée, la CPU agrégée et la terminaison des descendants ;
- `OS_ENFORCED` sur le quota d’écriture (octets **et** nombre d’entrées) ;
- au minimum `SUPERVISED_HARD_KILL` sur le wall-clock et la récupération du scratch.

Le contrat plus étroit des providers **locaux gérés** (`managedLocalProviderUnmetRequirements()`) accepte un quota d’écriture `SUPERVISED_HARD_KILL` ; c’est lui que l’indexation locale utilise.

Le constructeur de `WorkerSandboxQualification` refuse toute autre combinaison : la revendication ne peut pas diverger du confinement réel. Un backend qui déclare `UNTRUSTED_CODE_SUPPORTED` avec un quota d’écriture seulement supervisé est **rétrogradé** en `UNTRUSTED_CODE_UNSUPPORTED`, avec les limitations `WORKER_UNTRUSTED_CODE_FAIL_CLOSED_INCOMPLETE_HARD_CONTAINMENT`, `WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041` et les codes exacts des dimensions manquantes. C’est le cas des deux backends intégrés.

| Dimension | Linux | Windows |
|---|---|---|
| Processus agrégés | `OS_ENFORCED` — `pids.max` | `OS_ENFORCED` — `JOB_OBJECT_LIMIT_ACTIVE_PROCESS` |
| Mémoire agrégée | `OS_ENFORCED` — `memory.max` + `memory.swap.max` | `OS_ENFORCED` — `JOB_OBJECT_LIMIT_JOB_MEMORY` |
| CPU agrégée | `OS_ENFORCED` — `cpu.max` | `OS_ENFORCED` — hard cap CPU + `JOB_OBJECT_LIMIT_JOB_TIME` |
| Descendants terminés | `OS_ENFORCED` — `cgroup.kill` | `OS_ENFORCED` — `KILL_ON_JOB_CLOSE` + `TerminateJobObject` |
| Wall-clock | `SUPERVISED_HARD_KILL` — timeout MINOS | `SUPERVISED_HARD_KILL` — timeout MINOS |
| Quota d’écriture (octets/entrées) | `SUPERVISED_HARD_KILL` | `SUPERVISED_HARD_KILL` |
| Récupération du scratch | `SUPERVISED_HARD_KILL` | `SUPERVISED_HARD_KILL` |

## Backends intégrés (rétrogradés pour le code non fiable, ADR 0041)

Les deux backends ci-dessous sont **qualifiés pour les providers locaux gérés** et **rétrogradés `UNTRUSTED_CODE_UNSUPPORTED`** pour l’indexation distante : leur quota d’écriture est `SUPERVISED_HARD_KILL`. `WorkerSandboxBackends.selectForUntrustedCode` les écarte en le journalisant (WARNING, codes de dimension, sans chemin) et `WorkerSandboxSelection` distingue trois causes de refus : `NO_OS_BACKEND_AVAILABLE` (prérequis manquant), `REJECTED_BY_DECISION` (ce cas), `EXECUTOR_NOT_SANDBOX_CAPABLE` (exécuteur sans capacité sandbox).

| Plateforme | Backend | Frontière de job | `ALLOW` | `DENY` |
|---|---|---|---|---|
| Linux | `linux-bubblewrap-cgroup2-v5` | bubblewrap (namespaces, racine hôte read-only, capacités supprimées) + cgroup v2 dédié au run | namespace réseau hôte explicitement partagé | namespace réseau isolé |
| Windows | `windows-appcontainer-job-v3` | AppContainer, ACL éphémères ciblées, vérification du token, Job Object configuré avant la création du processus | seule capacité `internetClient` (`S-1-15-3-1`) | ensemble de capacités vide |
| Autre | aucun | — | refus | refus |

### Linux

La découverte sonde réellement `bubblewrap`, `prlimit`, les user namespaces, la politique LSM **et** la délégation cgroup v2. Le cgroup est :

- résolu depuis `MINOS_SANDBOX_CGROUP_ROOT` ou depuis le cgroup du processus MINOS lui-même ;
- vérifié par une sonde qui crée, configure et supprime réellement un cgroup avant toute revendication ;
- créé par run/provider/scope, avant l’exécution, avec `memory.max`, `memory.swap.max`, `pids.max` et `cpu.max` relus depuis le noyau ;
- rejoint par le processus sandbox **avant** l’exec du code non fiable, donc hérité par tous ses descendants ;
- non modifiable depuis la sandbox : `--unshare-all` isole le cgroup namespace, et `/sys/fs/cgroup` n’y montre que le cgroup du job, en lecture seule ;
- détruit par `cgroup.kill` puis supprimé, quel que soit le résultat.

Sans frontière cgroup délégée, le backend Linux n’existe pas : `PlatformDisposition.BLOCKED_NO_AGGREGATE_RESOURCE_JOB_BOUNDARY` est déclaré, le sélecteur retombe sur le backend process-only et l’exécution distante échoue avant le provider. L'absence des primitives namespace/seccomp reste signalée par `BLOCKED_NO_NAMESPACE_SECCOMP_BACKEND`; aucune de ces situations ne déclenche un fallback d'exécution native.

Le scratch `/tmp` de la sandbox est un `tmpfs` privé dont les pages sont comptabilisées dans `memory.max` : son volume et son nombre d’inodes sont donc bornés par la frontière de job elle-même. Le bac à sable a d’autres zones inscriptibles en mémoire : les `tmpfs` que bubblewrap crée pour `/` et pour `/dev`, `/dev/shm` compris. Elles sont elles aussi privées au job et comptées dans `memory.max`. Le superviseur d’écriture ne parcourt aucune de ces zones : il ne couvre que des racines de l’hôte.

### Windows

La découverte exige Windows PowerShell 5.1 et le lanceur AppContainer. Le lanceur :

- crée et configure le Job Object **avant** de créer le processus contenu ;
- crée le processus `CREATE_SUSPENDED`, vérifie `TokenIsAppContainer`, l’assigne au job puis vérifie `IsProcessInJob` avant `ResumeThread` — aucun enfant ne peut donc exister hors du job ;
- relit les limites appliquées avec `QueryInformationJobObject` et refuse explicitement `JOB_OBJECT_LIMIT_BREAKAWAY_OK` / `SILENT_BREAKAWAY_OK` ;
- appelle `TerminateJobObject` sur tous les chemins de sortie, en plus de `KILL_ON_JOB_CLOSE` ;
- prouve sa **propriété** sur son sandbox (MINOS-AUD-A01) : avant de créer le profil, il prend un verrou exclusif `Minos.Worker.<guid>.lock` (`CreateNew`, `FileShare.None`, handle non héritable) dans `sandbox/appcontainer-recovery-v2`, qu'il garde jusqu'à sa toute dernière étape, après la suppression du journal. S'il ne peut pas le créer, il échoue avant tout profil, sans provider ni mode dégradé. Le balayage de reprise ne récupère que les sandbox dont le verrou est **libre**, c'est-à-dire dont le propriétaire est mort : Windows le libère à la mort du processus, sans horloge ni identifiant de processus réutilisable. Verrou absent, illisible ou erreur d'entrée-sortie : rien n'est récupéré et le journal est signalé par un avertissement. Les journaux de l'ancien emplacement `appcontainer-recovery` ne sont plus examinés. Cette garantie n'est **prouvée que par les tests qui lancent le vrai lanceur sous Windows** (`WindowsAppContainerRecoveryOwnershipTest`) ; le test d'assemblage ne prouve que la fidélité du script.

## Quota d’écriture filesystem

Ni Linux ni Windows n’offrent de quota disque par job à un utilisateur non privilégié. MINOS ne prétend donc pas à une garantie OS sur cette dimension : `ProviderWriteQuotaSupervisor` échantillonne, à période bornée (250 ms par défaut), **toutes** les racines de l’hôte que MINOS ouvre en écriture au provider (workspace, artifact, run) et détruit la frontière de job dès que le budget d’octets **ou** d’entrées est dépassé. Chaque échantillon est lui-même borné — le parcours s’arrête au dépassement — et ne suit jamais les symlinks. Sous Windows, le dossier privé que le système donne au profil AppContainer est échantillonné à part, par le lanceur, qui termine le Job Object au dépassement.

Le superviseur s’auto-limite : il attend au minimum sa période nominale et, sur une grande workspace, se met en attente proportionnellement au coût — lui-même borné par le budget d’entrées — de son propre parcours. La supervision ne consomme donc jamais plus qu’une fraction bornée d’un cœur, et la latence de détection reste bornée.

La limite honnête de ce mécanisme est le dépassement possible pendant une période d’échantillonnage : le provider peut écrire au débit du disque pendant au plus une période avant d’être détruit. Le budget effectif est donc « budget + une période d’écriture », borné et documenté, et non « budget exact ». C’est précisément la raison pour laquelle cette dimension est déclarée `SUPERVISED_HARD_KILL` et non `OS_ENFORCED`.

Après succès, erreur, timeout ou dépassement, `ProviderResidueReclamation` supprime tout ce que le provider a écrit dans le run, ne conservant que les diagnostics écrits par MINOS. La workspace éphémère du worker est supprimée dans tous les cas par `LocalIsolatedIndexWorker`.

## Rétention des runs

`RunDirectoryRetention` traite un run précédent comme du résidu non fiable. Un run illisible ou dépassant le budget de mesure n’interrompt plus la rétention : il est classé récupérable en priorité et supprimé en premier. La suppression est bornée par invocation ; ce qui ne tient pas dans le budget est déplacé par renommage dans `runs/.quarantine` et terminé par les invocations suivantes. Rien n’est jamais supprimé hors de `runs` et aucun symlink n’est suivi.

## Limites et qualification

La qualification est propre à la plateforme et protégée par des tests négatifs réseau/filesystem, des tests adversariaux de confinement (mémoire agrégée, nombre de processus, CPU, descendants survivants, provider hostile en écriture) ainsi que par un test du chemin réel `ProcessIndexerExecutor → sandbox OS → provider → artefact`. `ALLOW` ne relâche ni les ACL/mounts, ni les limites mémoire/processus/CPU, ni les contrôles de provenance. `DENY` ne doit être annoncé que lorsque la primitive réseau OS est effectivement exercée.
