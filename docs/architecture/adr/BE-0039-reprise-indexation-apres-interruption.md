---
id: BE-0039
title: "Reprendre une indexation interrompue au lieu de tout réindexer"
domain: backend
rules: false
---

# Reprendre une indexation interrompue au lieu de tout réindexer

## Context

Une indexation lance un ou plusieurs indexeurs, les *providers*, sur les parties d'un projet. Chaque exécution, un *run*, produit des artefacts SCIP, prépare un snapshot (*staging*), puis le rend actif (*promotion*). Le travail coûteux est celui des providers. Un redémarrage, un `kill`, un terminal fermé ou une coupure de courant peut arrêter le processus alors que presque tout ce travail a abouti.

Sans reprise, le run interrompu est perdu et l'indexation suivante recommence tout : un monorepo à plusieurs providers, arrêté au dernier module, repart de zéro.

Deux propriétés rendent une reprise possible. L'artefact de chaque provider est écrit durablement sous `MINOS_HOME/runs/<runId>/`, à un chemin reproductible. Le verrou d'indexation d'un projet est libéré par le système à la mort du processus. Le danger est de réutiliser un artefact qui ne correspond plus aux sources, donc de publier un index faux.

### Critères de décision

1. Un index partiel ou périmé n'est jamais présenté comme complet. Ce critère prime : au moindre doute, l'indexation est complète.
2. Après une coupure, seuls s'exécutent les providers qui n'ont pas produit d'artefact valide.
3. La reprise est visible, et l'utilisateur peut la refuser ou l'exiger.
4. Un run interrompu ne bloque jamais une nouvelle indexation.

### Alternatives

Étudiées dans la conception du 2026-09-26 :

- **Finaliser tout run abandonné en échec et réindexer** — écarté : le travail déjà abouti est perdu, et « le processus est mort » se confond avec « l'indexation a échoué ».
- **Reprendre à l'intérieur d'un provider** — écarté : les indexeurs SCIP ne savent pas repartir d'un fichier donné.
- **Ouvrir un nouveau run et y copier les artefacts** — écarté : rouvrir le même run évite de déplacer ou de copier des artefacts qui peuvent atteindre 512 Mio.

Décision du propriétaire du 2026-10-21 (changement `hacher-l-arbre-source-une-fois-par-indexation`) :

- **Comparer taille et date au lieu de hacher les sources en fin de run** — écarté : une modification qui conserve la taille et la date passerait inaperçue.

## Decision

**Statut : acceptée (2026-09-26).** Origine : constat R1 de l'audit de septembre 2026.

Les paragraphes 1 à 7 et les lettres (a) à (l) sont cités par le code : ils gardent leur numéro.

### 1. Un run est reprenable, avec des points de contrôle par cible

L'unité de reprise est la **cible d'exécution** de l'orchestrateur, `IndexingExecutionTarget = (indexerId, projectRelativeRoot)`. Sa clé stable est :

```text
targetKey = sha256(indexerId + "\u0000" + providerVersion + "\u0000" + portable(projectRelativeRoot))
```

Chaque cible terminée laisse un point de contrôle durable, porté par `IndexingRun.IndexerExecution` :

| Champ | Rôle |
|---|---|
| `language`, `indexerId` | identifient l'indexeur |
| `projectRelativeRoot` | identifie la partie du projet indexée, le *scope* |
| `providerVersion` | invalide la réutilisation après mise à jour d'un indexeur |
| `finalArtifact` | désigne l'artefact |
| `artifactBytes`, `artifactSha256` | vérifient l'intégrité avant réutilisation |
| `scopeFingerprint` | empreinte des sources du scope au moment de la production |
| `mode` | `FULL` ou `INCREMENTAL`, avec la liste des fichiers ciblés en incrémental |
| `completedAt` | donne l'âge du point de contrôle |

- **(a) Tout ou rien.** Ces champs vivent dans un record optionnel, `IndexingRun.ExecutionCheckpoint`. Son absence signifie « jamais reprenable ». Un point de contrôle incomplet ou douteux n'est pas persisté, ou est abandonné à la lecture ; il n'est jamais cru en partie.
- **(b) Empreinte de l'artefact.** `ProcessIndexerExecutor` calcule le SHA-256 de l'artefact quand il le promeut et l'écrit durablement à côté, dans `index.scip.sha256`. L'orchestrateur recalcule ce SHA-256 par une lecture bornée qui refuse les liens, et le compare au fichier compagnon s'il existe. Un désaccord n'échoue pas le run : il rend la cible non reprenable. Un compagnon impossible à écrire n'échoue pas le run non plus.
- **(c) Empreinte du scope.** `scopeFingerprint` réutilise `ProjectFingerprintService` et `FileFingerprint`, restreints au sous-arbre du scope.
  - Elle est capturée **avant** le lancement du provider, une fois par scope et par run : une modification pendant l'exécution invalide la reprise.
  - Elle couvre aussi les fichiers de contrôle de la racine (`.gitignore`, `.minosignore`) et les descripteurs de build et d'outillage des répertoires ancêtres (`pom.xml`, fichiers de verrouillage, `tsconfig*.json`, `.npmrc`, `.mvn/**`), sous la politique d'ignore de la racine.
  - Un scope qui traverse un lien symbolique est refusé. Au-delà de 100 000 fichiers ou de 2 Gio de sources, aucun point de contrôle n'est persisté.
  - Pour le scope racine, l'orchestration peut fournir l'empreinte de référence qu'elle a capturée avant la découverte (`ReferenceFingerprint`), si elle vient du service qui sert aux points de contrôle. Sinon l'empreinte est recapturée. L'empreinte de fin de run reste un hachage complet.
- **(i) Format persistant.** `runFormatVersion` vaut 1 pour un run écrit sans point de contrôle : il reste lisible, jamais reprenable. Une valeur absente ou invalide est traitée comme 1, sans bloquer `listRuns`. Le format courant vaut 2. À l'écriture, seules les 3 265 premières exécutions gardent leur point de contrôle, pour tenir sous la borne d'entrées du fichier de run. À la lecture, jusqu'à 10 000 exécutions restent lisibles.

### 2. Un état `INTERRUPTED` distinct de `FAILED`

`IndexingRun.Status` comprend `INTERRUPTED`, et `ProjectIndexState` porte un champ `resumableRunId`.

```mermaid
stateDiagram-v2
    [*] --> RUNNING
    RUNNING --> SUCCEEDED: promotion et métadonnées,<br/>ou promotion déjà effective
    RUNNING --> FAILED: échec explicite d'un provider,<br/>ou run abandonné sans rien à reprendre
    RUNNING --> INTERRUPTED: run abandonné retrouvé<br/>avec un point de contrôle ou un snapshot préparé
    INTERRUPTED --> RUNNING: reprise, même runId, attempt + 1
    INTERRUPTED --> FAILED: reprise refusée, annulée ou remplacée
```

- `AuthoritativeProjectStateReconciler.recoverAbandonedRuns` traite un run abandonné dans cet ordre. Si le snapshot préparé est déjà l'actif, le run passe `SUCCEEDED`. Sinon, s'il possède au moins un point de contrôle **ou** un `stagedSnapshotId`, il passe `INTERRUPTED`. Sinon, il passe `FAILED`.
- L'état du projet reste `STALE`, ou `FAILED` s'il n'a pas de snapshot actif, et porte en plus `resumableRunId`.
- `INTERRUPTED` est terminal du point de vue de la disponibilité : il ne bloque jamais un nouveau run, il offre seulement une reprise.
- Une `InterruptedException` pendant un provider suit la même règle : le run devient `INTERRUPTED` s'il existe un point de contrôle ou un snapshot préparé, `FAILED` sinon. Le marqueur, le run puis l'état du projet sont écrits dans cet ordre, et le drapeau d'interruption du thread est rétabli.
- **(d) Une seule offre par projet.** Un nouveau run qui ne reprend pas, parce que la reprise est interdite (`NO_RESUME`), refusée ou annulée, remplace le run offert : celui-ci passe `FAILED` avec la mention « superseded » et perd son marqueur. La réparation « snapshot stable » du réconciliateur fait de même.
- **Persistance.** Les backends en fichiers et PostgreSQL stockent, relisent et retirent `resumableRunId` de la même façon. PostgreSQL le garde dans la colonne `resumable_run_id` de `project_index_state` (schéma v5). La rétention des runs protège le run offert comme le dernier run. Un run interrompu avant cette version du schéma n'a pas d'offre : l'indexation suivante est complète.

### 3. La reprise réutilise le même `runId`

Reprendre, c'est **rouvrir** le run interrompu : même `runId`, donc même répertoire `runs/<runId>/`, sans déplacer d'artefact. Un compteur `attempt` est incrémenté et tracé dans le message du run.

Sous le bail exclusif du projet, `IndexingRunExecutor` demande un plan à `IndexingResumePlanner` (`minos-engine`, package `com.minos.orchestration`) :

1. charger le run `INTERRUPTED` désigné par `resumableRunId`, un au plus par projet ;
2. pour chaque cible du nouveau plan, chercher un point de contrôle de même `targetKey` ;
3. le retenir seulement si **toutes** ces conditions sont vraies :
   - l'artefact existe, c'est un fichier régulier et non un lien symbolique, il est sous `MINOS_HOME/runs/<runId>/`, et sa taille et son SHA-256 sont ceux du point de contrôle ;
   - la version du provider et la sélection d'indexeur sont celles négociées maintenant ;
   - le mode est identique : un artefact produit en incrémental ne sert pas un run `FULL` ;
   - l'empreinte du scope recalculée égale `scopeFingerprint` ;
   - le point de contrôle a moins de `resumeTtl` (24 h par défaut, borné par la rétention des runs) ;
4. réexécuter normalement toute cible non retenue. Un écart inattendu, comme un artefact illisible, un SHA-256 différent ou une empreinte incalculable, **annule la reprise entière** : l'indexation est complète et la raison est journalisée.

Les cibles retenues entrent dans `context.artifacts` et `context.executions` sans lancer le provider. Les temporaires d'un provider interrompu (`index.partial.scip`) sont supprimés à l'ouverture de la reprise. Un échec explicite d'un provider pendant une tentative rouverte consomme les points de contrôle : le run passe `FAILED`.

- **(h) Réutilisation déclarée par provider.** Un artefact n'est réutilisable que si son indexeur déclare `IndexerCapability.RESUMABLE_ARTIFACT`. Cette capacité est absente par défaut, et `ResumableArtifactPolicy` se fonde sur elle, jamais sur une liste d'identifiants. `scip-java` est le seul à la déclarer, au niveau `FULL` : l'empreinte couvre ses sources et ses descripteurs Maven. `scip-typescript`, `scip-python` et les providers polyglottes la déclarent `UNSUPPORTED`.

### 4. Reprendre aussi les phases de staging et de promotion

- **Coupure en `PROVIDER_EXECUTION`** : la reprise repart aux providers manquants.
- **Coupure en `STAGING`** : tous les artefacts sont là. Aucun provider n'est relancé et le snapshot est préparé de nouveau.
- **Coupure en `PROMOTION`** : si le snapshot préparé est déjà l'actif, le run passe `SUCCEEDED`. Sinon, la reprise promeut directement le `stagedSnapshotId` connu, aux conditions de (g).
- **(g) Conditions de la promotion directe.** Toutes les cibles du plan courant ont un point de contrôle valide, et leurs clés égalent celles des exécutions du run interrompu. Sinon le snapshot préparé est périmé : le run repasse par les providers manquants et la préparation. Un échec de cette promotion annule la reprise et déclenche un run complet.
- **(e) Temporaires orphelins.** `SnapshotRetentionService` supprime les `.snapshot-*.tmp` et les `.active-*.tmp` de plus de 24 h. L'âge est vérifié et la suppression faite sous le même bail, `SnapshotProjectLease`. Aucun run ne référence ces fichiers : un snapshot préparé est publié sous son nom final avant d'être référencé.

### 5. La rétention ne détruit pas ce qu'on veut reprendre

Un fichier marqueur, `runs/<runId>/.resumable`, retient le répertoire d'un run. Il permet à `RunDirectoryRetention` (`minos-runtime-local`), qui ne connaît pas le modèle de run, de protéger ce répertoire.

- **(k) Vie du marqueur.** Il est posé avant le premier provider d'un run neuf : une indexation lancée par un autre processus ne peut pas effacer ses artefacts. Il est retiré à la fin du run, quel qu'en soit le résultat, sauf si le run est offert à la reprise.
- **Durée de vie.** `RunDirectoryRetention.Policy.lifetime` la fixe à un seul endroit : `maxAge` (7 jours) pour un run ordinaire, `max(maxAge, resumeTtl)` pour un run marqué. Elle se mesure depuis la plus récente de deux dates, celle du marqueur et celle de la dernière écriture. Au-delà, même un run marqué est supprimé.
- **Budget.** La rétention garde au plus 16 runs et 4 Gio. Les runs marqués sont supprimés **en dernier**, et seulement si le budget l'exige encore. Un parcours tronqué de `runs/` ne justifie pas la suppression d'un run marqué. Le run en cours reste protégé (`protectedRunRoot`).
- **Horloge.** Une date dans le futur est ramenée à l'instant présent par la première passe de rétention qui la voit.
- **(f) Durée de 24 h.** `IndexingResumePlanner.DEFAULT_RESUME_TTL`, `RunDirectoryRetention.DEFAULT_RESUME_TTL` et `SnapshotRetentionService.DEFAULT_ORPHAN_MAX_AGE` sont trois constantes distinctes, dans trois modules. Elles restent alignées à la main.

La reprise ne dépend pas du marqueur pour être correcte : si le répertoire a disparu, la vérification du § 3 échoue et l'indexation est complète.

### 6. La reprise est visible et pilotable

- `minos index` reprend par défaut. `--no-resume` force un run complet. `--resume-only` échoue sans créer de run si aucune reprise n'est possible, ce qui sert en CI.
- La sortie de `minos index` indique le nombre de cibles réutilisées et réexécutées, et la raison d'une reprise refusée. En texte : `resumed: attempt 2, 5/8 targets reused, 3 re-executed`, `resumed: refused (<raison>), 8 re-executed` ou `resumed: none`. En JSON : l'objet `resumed` (`attempt`, `reusedTargets`, `reexecutedTargets`, `refusalReason`).
- `minos_index_status`, `minos index-status` et `minos doctor` exposent `resumableRunId`, l'âge du point de contrôle et le nombre de cibles réutilisables. `doctor` liste tous les projets qui offrent une reprise (section `resumableRuns`, absente si aucun n'en offre), sans changer son verdict.
- Aucun chemin absolu n'apparaît dans ces messages (`PublicErrorMessages`).
- **(j) Drapeaux.** `--no-resume` implique `--force-full` : un projet inchangé est réindexé au lieu de répondre `NO_CHANGES`. `--dry-run` n'exécute rien et n'a pas de politique de reprise : `--dry-run --no-resume` et `--dry-run --resume-only` sont refusés avec le code 2. Le run reprenable se lit avec `minos index-status`.

### 7. Sécurité et intégrité

Les artefacts réutilisés viennent de `MINOS_HOME`, mais la reprise les valide comme des données non sûres : chemin canonique confiné sous `runs/<runId>/`, liens symboliques refusés, taille bornée par `IndexArtifactLimits.MAX_SCIP_ARTIFACT_BYTES`, SHA-256 vérifié avant ingestion. Chaque artefact réutilisé est revérifié juste avant la préparation du snapshot, même quand toutes les cibles sont réutilisées. Le principe est **fail-closed** : en cas de doute, réindexation complète, jamais un index partiel présenté comme complet.

### Verrous d'un projet (l)

Tout code qui prend plusieurs verrous d'un même projet suit un seul ordre :

| Rang | Verrou | Pris par |
|---|---|---|
| 1 | bail de cycle de vie `ProjectIndexLease` (`IndexStateStore.acquireProjectLease`) | l'indexation, pendant toute sa durée |
| 2 | verrou de rétention `retention-locks/<projet>.lock` | la seule rétention, toujours sous le rang 1 |
| 3 | bail de mutation `SnapshotProjectLease` (`MINOS_HOME/.project-mutation-leases/<projet>.lock`) | la publication et la promotion des snapshots structurels et des empreintes, leur compaction, le store sémantique |
| 4 | verrou de synchronisation sémantique | la synchronisation sémantique, toujours sous le rang 3 |
| 5 | moniteurs en mémoire | en dernier : aucun autre verrou n'est pris ensuite |

- Un verrou de rang inférieur ne se prend jamais en tenant un verrou de rang supérieur. Un bail de mutation n'est pas réentrant : le thread qui le tient ne le reprend pas.
- **Une lecture d'état ne prend ni le rang 1 ni le rang 2, et n'écrit pas.** `minos_index_status` répond avec le dernier état publié par le run, `INDEXING` tant que le run n'a pas publié sa fin. Le snapshot actif rapporté est toujours celui qui fait autorité.
- La réparation d'un état en retard appartient aux écritures, sous le rang 1. `IndexingLifecycleService.recoverProjectState` est une mutation et porte ce nom.
- La rétention s'exécute sous le rang 1 parce que son unique appelant le tient ; elle ne le prend pas elle-même.

Périmètre : orchestration de l'indexation (`minos-engine`), répertoires de run (`minos-runtime-local`), état et snapshots (`minos-storage`), surfaces CLI et MCP. Hors périmètre : la reprise sur une autre machine ou un autre `MINOS_HOME`, la reprise d'une indexation distante, et la garantie d'une reprise après suppression manuelle de `MINOS_HOME/runs`.

## Do's and Don'ts

### Do

- Écrire un point de contrôle complet par cible terminée, ou n'en écrire aucun.
- Rouvrir le run interrompu sous le même `runId`, en incrémentant `attempt`.
- Ajouter toute nouvelle condition de réutilisation à celles du § 3 : elle s'additionne et ne remplace rien.
- Journaliser la raison de tout refus de reprise et basculer en run complet.
- Changer ensemble les trois constantes de 24 h.
- Suivre l'ordre des verrous (l), et tester un nouvel `IndexStateStore` par le contrat commun.

### Don't

- Ne pas présenter un index partiel comme complet.
- Ne pas exposer de chemin absolu dans un message de reprise.
- Ne pas laisser un run `INTERRUPTED` bloquer un nouveau run.
- Ne pas réutiliser pour un run `FULL` un artefact produit en incrémental.
- Ne pas déclarer `RESUMABLE_ARTIFACT` pour un indexeur dont l'artefact dépend d'un état que l'empreinte ne couvre pas.
- Ne pas prendre de bail ni écrire depuis une lecture d'état.

## Consequences

### Positive

- Avec un provider dont l'artefact est réutilisable, une coupure coûte au pire le provider en cours et la préparation du snapshot.
- Une machine qui redémarre ou un terminal fermé devient transparent pour l'utilisateur.
- `INTERRUPTED` distingue « le processus est mort » de « l'indexation a échoué ».
- Le scope et l'empreinte des artefacts, gardés avec le run, servent aussi au diagnostic et à l'indexation incrémentale.

### Negative

- Les cibles d'un indexeur sans `RESUMABLE_ARTIFACT` sont toujours réexécutées.
- Entre 24 h et 7 jours, un répertoire marqué ne sert plus qu'au diagnostic et occupe le budget de volume. C'est le prix d'un marqueur qui ne raccourcit jamais la vie d'un run.
- Chaque artefact est haché : environ une seconde pour 512 Mio.
- Un run écrit au format 1 n'est jamais reprenable.

### Risks

- **Réutiliser un artefact périmé et publier un index faux.** L'empreinte du scope, le SHA-256, la version du provider et la durée de 24 h le préviennent, et tout doute mène au run complet.
- **Artefact dépendant d'un état externe.** Pour `scip-java`, une dépendance SNAPSHOT remplacée aux mêmes coordonnées échappe à l'empreinte. Ce cas est accepté.
- **Constantes de 24 h désalignées.** Chacune est affirmée par un test local, mais aucun mécanisme ne les relie.

### Réversibilité

`--no-resume` désactive la reprise pour une exécution. La désactiver partout revient à traiter tout run interrompu en échec : aucune donnée n'est à restaurer, et le coût est une indexation complète. Les points de contrôle déjà écrits et la colonne PostgreSQL resteraient sans usage.

## Compliance and Enforcement

### Automated Enforcement

Les tests se lancent par `./mvnw verify`.

- `IndexingResumePlannerTest`, `IndexingResumeTest`, `InterruptedRunRecoveryTest` et `IndexingInterruptionTest` (`minos-engine`) : conditions de réutilisation, état `INTERRUPTED`, interruption d'un provider.
- `ResumeAfterHardKillIntegrationTest` (`minos-bootstrap`) : une JVM fille tuée en cours d'indexation, puis reprise dans une nouvelle JVM.
- `IndexStateStoreContract` (contrat de test de `minos-engine`), exécuté par `FileIndexStateStoreContractTest` et `PostgresIndexStateStoreContractTest` (`minos-storage`) : l'offre de reprise se garantit de la même façon dans les deux backends.
- `RunDirectoryRetentionTest` (`minos-runtime-local`) et `SnapshotRetentionOrphanTest` (`minos-storage`) : runs marqués et temporaires orphelins.
- `ScipResumableArtifactCapabilityTest` (`minos-provider-scip`) : providers qui déclarent `RESUMABLE_ARTIFACT`.
- `NoResumeIndexingTest` et `IndexCommandResumeFlagsTest` (`minos-cli`) : drapeaux de reprise.
- `ProjectInspectionServiceResumableRunTest` (`minos-application`), `MinosCliRunnerResumeStatusTest` et `DoctorCommandResumableRunsTest` (`minos-cli`) : offre de reprise lue sans écriture ni bail, et rendue par `index-status` et `doctor`.
- `ProjectStatusReadIsLeaseFreeTest` (`minos-bootstrap`) et `LocalStorageRetentionPreparedSnapshotTest` (`minos-storage`) : lecture d'état sans bail, ordre des verrous.
- Portée `resume-orchestration` de `scripts/quality/check-jacoco.py` (job `verify`) : au moins 75 % des lignes et 55 % des branches de `IndexingResumePlanner`, `AuthoritativeProjectStateReconciler`, `IndexingRunExecutor` et `IndexingRunResumption`.

### Manual Enforcement

- Toute nouvelle condition de reprise échoue vers le run complet, jamais vers un index partiel.
- Tout nouveau code qui prend deux verrous d'un projet respecte l'ordre (l).

## References

- Changements OpenSpec : `hacher-l-arbre-source-une-fois-par-indexation` (§ 1, lettre c), `persister-la-reprise-dans-postgresql` (§ 2).
- Vues : [section 6](../arc42/06-vue-execution.md) ; [persistance des snapshots](../diagrams/capacites/persistance-snapshots.md).
- Audit : [`AUDIT-2026-09.md`](../../project/audits/archive/2026-09/AUDIT-2026-09.md) (constats R1, R4, R5, R7, Q3, Q4, Q20) ; inventaire des verrous et preuves : [`FIAB-SUIVI.md`](../../project/audits/archive/2026-09/FIAB-SUIVI.md), § 8.
- Mise en œuvre, plan par lots et écarts arbitrés dans leur texte d'origine : [fiche BE-0039](../../project/history/adr/mise-en-oeuvre/BE-0039.md).
- Décisions complétées : [DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md) (promotion atomique), [BE-0014](BE-0014-safe-incremental-indexing.md) (indexation incrémentale), et, archivées, [ADR 0021](../../project/history/adr/0021-native-runtime-autonomous-indexing.md) et [ADR 0038](../../project/history/adr/0038-aggregate-worker-resource-containment.md) (rétention des répertoires de run).
