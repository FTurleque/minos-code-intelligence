# Capacité `stockage-prive-et-secrets` — dossier durable

Spec de référence : [openspec/specs/stockage-prive-et-secrets/spec.md](../../../../openspec/specs/stockage-prive-et-secrets/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; V9 et cartographie des
primitives relevées au commit `a6b8f0c23` (2026-12-30).

## Objet et périmètre

[Exigence] MINOS ne crée, n'écrit, ne lit et ne verrouille ses fichiers que par des primitives confinées
(`PrivateLocalStorage`, `DurableAtomicFile`, `ConfinedFileOpener`, `BoundedFileLease`, `BoundedProperties`) qui ne
suivent pas de lien, donnent des droits privés et publient sans écraser une cible ; un gate refuse toute écriture
brute nouvelle. Les secrets (mot de passe PostgreSQL, fichiers écrits par l'installation) n'existent jamais avec
une ACL héritée, et une connexion PostgreSQL externe exige un TLS vérifié reconnu à l'identique par le pilote.
Acteurs : MINOS et ses scripts d'installation ; l'attaquant considéré a un accès local non privilégié (liens
plantés, dossiers partagés). Hors périmètre : le contenu des fichiers.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V3, V7 |
| Séquence nominale et refus | V2, V5 |
| Activité ou décision | V1, V6, V8 |
| Domaine | V4 |
| États | Non applicable : une primitive aboutit ou refuse, et un `BoundedFileLease` n'a que deux situations, tenu ou fermé (V5) |
| Persistance | Non applicable : la capacité fixe les droits et la publication des fichiers, aucun format ni table |
| Packages | V9 (dépendances de `com.minos.io`) ; V3 nomme les packages des primitives et de l'ACL |
| Cas d'utilisation | Non applicable : aucune commande n'expose ces primitives à un acteur |
| Déploiement | Couvert par [deployment-native](../deployment-native.md) pour `MINOS_HOME` et par [deployment-docker-connecte](../application/deployment-docker-connecte.md) pour `minos-postgres` |
| Contexte externe | V2 : PostgreSQL est le seul système externe joint avec un secret de cette capacité |

### Quelle primitive sert quelle écriture, et quand l'écriture est-elle refusée ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « Une publication
n'écrase jamais une cible existante », « Une publication fail-closed quand l'absence d'écrasement n'est pas
garantie », « Une écriture en flux dans le stockage privé ne suit jamais un lien », « Un dossier privé préexistant
n'est durci que s'il appartient à l'utilisateur », « Un refus conditionnel n'est jamais retiré par le
durcissement », « Une écriture brute nouvelle hors des primitives est refusée par le gate »

```mermaid
flowchart TD
  A["Écriture de MINOS dans son stockage"] --> B{"Forme de l'écriture"}
  B -->|"flux remplaçable"| C["PrivateLocalStorage.openPrivateOutputStream"]
  B -->|"création exclusive"| D["PrivateLocalStorage.createPrivateOutputStream"]
  B -->|"fichier d'arbre installé"| T["PrivateLocalStorage.openNewTreeFile : 0600 sous POSIX, ACL héritée sous Windows"]
  B -->|"publication d'un fichier"| P["DurableAtomicFile.publish : lien physique exclusif"]
  B -->|"publication d'un répertoire"| M["DurableAtomicFile.moveDirectory : cible absente puis ATOMIC_MOVE"]
  C --> H{"dossier préexistant : profil, racine de volume ou autre propriétaire ?"}
  D --> H
  H -->|"oui"| R1["refus avant écriture"]
  H -->|"non"| HD{"durcissement possible ? (POSIX 0700/0600, ou ACL propriétaire seul sans refus conditionnel)"}
  HD -->|"non"| R2["refus, fichier créé supprimé"]
  HD -->|"oui"| W["écriture sans suivre de lien"]
  P -->|"cible existante"| R3["refus, cible intacte"]
  P -->|"lien physique impossible"| R4["refus, aucun repli par copie"]
  M -->|"cible existante ou renommage non atomique"| R5["refus, aucun repli par copie"]
  G["check-private-io.py (job invariants)"] -.->|"refuse toute écriture brute hors primitives et liste nominative"| A
```

Les primitives vivent dans `minos-engine/src/main/java/com/minos/io/`. Sous Windows, le durcissement passe par un
port d'ACL découvert par `ServiceLoader` (implémentation `WindowsIcaclsAccessControl` dans `minos-runtime-local`) :
zéro ou plusieurs implémentations font échouer l'opération (V4). Une publication de fichier crée un lien physique exclusif ;
une publication de répertoire contrôle l'absence de la cible puis renomme atomiquement, ce qui laisse une course
connue entre deux écrivains (écart E4). `DurableAtomicFile.replace`, non dessiné, remplace volontairement une cible par
un renommage atomique : pointeurs, configuration, métadonnées de cache.

### Comment un mot de passe PostgreSQL est-il lu et la connexion autorisée ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une connexion PostgreSQL externe
exige un mode TLS reconnu à l'identique par le pilote », « Un BOM UTF-8 initial n'altère ni une propriété ni un
secret », « Une configuration d'exécution présente mais non régulière est refusée », « Un PostgreSQL géré sans URL
est refusé hors Docker de façon actionnable »

```mermaid
sequenceDiagram
  autonumber
  participant SB as "StorageBackendConfiguration"
  participant RS as "MinosRuntimeSettings"
  participant CF as "ConfinedFileOpener / BoundedProperties"
  participant PF as "PostgresConnectionFactory"
  participant JP as "PostgresJdbcUrlPolicy"
  SB->>RS: load (configuration absente : vide, non régulière : refus, BOM retiré)
  SB->>RS: secret (valeur directe, sinon fichier de mot de passe)
  alt fichier absolu
    RS->>CF: openRegularFileNoFollow sur le chemin réel
  else fichier relatif
    RS->>CF: openConfinedRegularFile dans MINOS_HOME (aucune évasion par lien)
  end
  alt secret vide ou fichier refusé
    RS-->>SB: erreur qui ne nomme que le nom de fichier
  end
  SB->>SB: PostgreSQL géré sans URL hors Docker : refus actionnable
  SB->>PF: construction (URL, utilisateur, mot de passe)
  PF->>JP: validate (seul sslmode permis, verify-full pour un hôte externe)
  alt mode TLS absent, faible, dupliqué ou paramètre inconnu
    JP-->>PF: refus, aucune connexion ouverte
  else conforme
    PF->>PF: connexions servies ensuite par le pool
  end
```

La politique d'URL (`minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicy.java`)
lit la clé et la valeur de `sslmode` comme le pilote les lit, accepte le bouclage IPv4 et IPv6 sans TLS et exige
`verify-full` pour tout autre hôte. Le script d'installation applique le même contrôle à l'URL saisie.

### Quels composants passent par les primitives, et qui garde la règle ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigences : « Le stockage local écrit ses
fichiers par les primitives d'E/S privées », « Une écriture brute nouvelle hors des primitives est refusée par le gate »,
« La configuration du backend MCP est écrite par une primitive privée », « Le mécanisme d'ACL Windows est un port
découvert, fail-closed »

```mermaid
flowchart LR
  subgraph CONS["modules consommateurs"]
    STO["minos-storage : magasins locaux et fichiers de travail PostgreSQL"]
    SCIP["minos-provider-scip : outils installés, artefacts"]
    GIT["minos-integration-git : JGitRemoteRepositoryMaterializer"]
    APPL["minos-application : RemoteIndexLease, LocalSourceReader"]
    ASM["minos-app : McpBackendConfigurationStore"]
  end
  subgraph ENG["minos-engine"]
    IO["com.minos.io : PrivateLocalStorage, DurableAtomicFile, ConfinedFileOpener, BoundedFileLease, BoundedProperties"]
    PORT["com.minos.io : PlatformAccessControl"]
    CFG["com.minos.storage : StorageBackendConfiguration, MinosRuntimeSettings"]
  end
  subgraph RL["minos-runtime-local"]
    ACL["runtime.local.acl : WindowsIcaclsAccessControl, WindowsIcacls"]
    RLC["runtime.local.distributed : DistributedArtifactBundleStore"]
  end
  GATE["check-private-io.py et private-io-allowlist.json"]
  STO --> IO
  SCIP --> IO
  GIT --> IO
  APPL --> IO
  ASM --> IO
  RLC --> IO
  CFG --> IO
  IO --> PORT
  ACL -. "ServiceLoader" .-> PORT
  GATE -. "contrôle le code de production" .-> CONS
  GATE -. "contrôle le code de production" .-> RL
```

Les consommateurs dépendent de `minos-engine`, jamais l'inverse : seul le port d'ACL est fourni par `minos-runtime-local`.
Le gate (`scripts/architecture/check-private-io.py`) lit tous les modules du reactor et compte les appels bruts tolérés
dans `scripts/architecture/private-io-allowlist.json`. Les scripts d'installation, hors Java, ont leur propre suite (V6).

### Quels types portent la protection d'accès sous Windows ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « Le mécanisme d'ACL Windows est un port
découvert, fail-closed », « Un refus conditionnel n'est jamais retiré par le durcissement », « Le lanceur d'icacls
accepte les chemins longs », « Un octroi d'ACL du bac à sable est additif, borné et fail-closed »

```mermaid
classDiagram
  class PrivateLocalStorage {
    +ensurePrivateDirectory(Path)
    +createPrivateFile(Path)
    +writePrivateFile(Path, byte[])
    +openNewTreeFile(Path)
    +hardenExistingFile(Path)
    +verifyPrivateFile(Path)
  }
  class PlatformAccessControl {
    <<interface>>
    +protectFromInheritance(Path)
    +requireNoConditionalDeny(Path)
  }
  class PlatformAccessControlDiscovery {
    ~current() PlatformAccessControl
    ~discover(ClassLoader) PlatformAccessControl
  }
  class WindowsIcaclsAccessControl {
    +protectFromInheritance(Path)
    +requireNoConditionalDeny(Path)
  }
  class WindowsIcacls {
    +system() WindowsIcacls
    +extendedLength(String) String
  }
  PrivateLocalStorage ..> PlatformAccessControlDiscovery : current
  PlatformAccessControlDiscovery ..> PlatformAccessControl : une seule implémentation, sinon refus
  PlatformAccessControl <|.. WindowsIcaclsAccessControl
  WindowsIcaclsAccessControl --> WindowsIcacls
  WindowsAclGrants --> WindowsIcacls : octrois du bac à sable
```

Sans implémentation, avec plusieurs, ou si le chargement échoue, `PlatformAccessControlDiscovery` rend une implémentation
dont les deux méthodes lèvent une `IOException`
(`minos-engine/src/main/java/com/minos/io/PlatformAccessControlDiscovery.java#discover`). `requireNoConditionalDeny`
refuse une entrée de refus conditionnel et une DACL illisible, avant toute réécriture.

### Comment une lecture du registre s'exclut-elle d'une écriture sans rien écrire ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une lecture du registre des projets
n'écrit rien », « Une lecture du registre reste exclue par un écrivain », « Un fichier de verrou non conforme est refusé
à la lecture, jamais réparé », « Une lecture ne migre pas une entrée de registre héritée »

```mermaid
sequenceDiagram
  autonumber
  participant A as "Appelant"
  participant R as "InterProcessLocalProjectRegistry"
  participant L as "BoundedFileLease"
  participant F as ".registry.lock"
  participant P as "LocalProjectRegistry"
  alt mutation
    A->>R: registerProject, deleteProject, ...
    R->>L: acquire (10 s au plus)
    L->>F: création ou durcissement privé, verrou exclusif
    R->>P: écriture par le délégué
  else lecture
    A->>R: findProject, listProjects, inventory, ...
    R->>L: readShared (10 s au plus)
    alt fichier de verrou absent
      L->>P: lecture sous le seul verrou de la JVM, rien n'est créé
      opt fichier apparu pendant la lecture
        L->>P: seconde lecture sous verrou partagé
      end
    else fichier de verrou conforme
      L->>F: verifyPrivateFile, verrou partagé
      L->>P: lecture sans migration
    else fichier de verrou non conforme
      L-->>A: IOException, fichier laissé tel quel
    end
  end
  alt échéance dépassée
    L-->>A: IOException, aucune donnée rendue
  end
```

`InterProcessLocalProjectRegistry` garde deux instances de `LocalProjectRegistry` : le délégué qui migre une entrée
héritée sous bail exclusif, et le lecteur `readingWithoutMigration` qui la résout en mémoire. Le bail prend d'abord un
verrou de la JVM, puis le verrou de fichier (`minos-engine/src/main/java/com/minos/io/BoundedFileLease.java#readShared`).
Seul le fil qui l'a pris peut le rendre.

### Comment un script d'installation écrit-il ou conserve-t-il le mot de passe PostgreSQL ?

Type : flowchart (organigramme d'activité, non UML) · Portée : existant vérifié · Exigences : « Un secret écrit par un
script d'installation n'existe jamais avec une ACL héritée », « Un fichier de secret existant est revérifié »

```mermaid
flowchart TD
  S1["configure-runtime-settings.ps1 : mot de passe fourni par un fichier source"] --> N1["Write-PrivateSecretFile : fichier existant supprimé, fichier vide créé"]
  S2["configure-m30-docker-services.ps1 : New-ManagedPassword"] --> Q{"fichier déjà présent ?"}
  Q -- "non" --> G["mot de passe aléatoire généré"]
  G --> N1
  N1 --> R1["Restrict-FileToCurrentUser puis Assert-FileRestrictedToCurrentUser"]
  R1 --> V1{"héritage coupé et une seule entrée, celle du SID courant ?"}
  V1 -- "oui" --> W["secret écrit"]
  V1 -- "non" --> X1["fichier supprimé, secret jamais écrit, script en échec"]
  Q -- "oui" --> R2["Restrict-FileToCurrentUser puis Assert-FileRestrictedToCurrentUser"]
  R2 --> V2{"restriction vérifiée ?"}
  V2 -- "oui" --> K["contenu lu, puis conservé s'il n'est pas vide"]
  V2 -- "non" --> X2["contenu inchangé, échec qui signale une exposition possible"]
```

La vérification relit l'ACL réelle du fichier : le code de sortie d'`icacls.exe` n'est pas pris pour preuve. Les deux
scripts (`scripts/install/configure-runtime-settings.ps1`, `docker/scripts/configure-m30-docker-services.ps1`) portent
chacun leur copie de ces fonctions, couvertes par `scripts/install/test_secret_file_acl.py`. Un fichier existant vide
fait échouer le script.

### Qui paie le coût de l'ouverture confinée ?

Type : flowchart (vue de composants, non UML) · Portée : existant vérifié · Exigence : « L'ouverture confinée ne dépend
d'aucun état statique modifiable », « Le coût de l'ouverture confinée ne
dépend pas de la profondeur en résolutions de chemin », « L'ouverture confinée refuse un parent qui sort de la racine à tout
niveau » et « Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine »

```mermaid
flowchart LR
  index["minos index"] --> empreinte["ProjectFingerprintService"]
  fraicheur["minos_snapshot_freshness"] --> empreinte
  source["LocalSourceReader"] --> ouverture
  empreinte --> ouverture["ConfinedFileOpener.openConfinedRegularFile"]
  ouverture --> posix["descripteurs de répertoire : Linux"]
  ouverture --> chemins["chemins revalidés : Windows"]
```

L'empreinte d'un projet ouvre chaque fichier par cette primitive : le coût d'une ouverture se paie autant de fois qu'il y a
de fichiers. Sans descripteurs de répertoire, le nombre de chemins réels résolus ne dépend pas de la profondeur du fichier
(`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#theFallbackResolvesAsManyRealPathsWhateverTheDepth`,
`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#aDeepFileCostsAsManyRealPathsAsAShallowOne`).

### Quels contrôles un fichier passe-t-il avant d'être rendu sous Windows ?

Type : flowchart (organigramme d'activité, non UML) · Portée : existant vérifié · Exigences : les mêmes que la vue
précédente

```mermaid
flowchart TB
  debut["chemin relatif normalisé, racine résolue une fois"] --> noms{"un segment finit par un point ou une espace ?"}
  noms -->|"oui"| refus
  noms -->|"non"| avant["attributs de chaque parent, sans suivre de lien"]
  avant -->|"lien, jonction, objet spécial ou autre qu'un répertoire"| refus["refus de confinement"]
  avant --> ouvre["ouverture sans suivre de lien"]
  ouvre -->|"le fichier est un lien"| refus
  ouvre --> apres["attributs de chaque parent, canal ouvert"]
  apres -->|"parent encore remplacé"| refus
  apres --> feuille["attributs et chemin réel du fichier, liens suivis"]
  feuille -->|"pas un fichier régulier, ou hors de la racine"| refus
  feuille --> rendu["canal rendu"]
```

Sous Windows, un segment de chemin que le système réécrit (fin par un point ou une espace) est refusé avant tout accès au disque sous la racine
(`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerRewrittenNameTest.java#aSegmentEndingWithADotIsRefusedBeforeAnyRead`).
Un parent est refusé par ses attributs, à tout niveau et même si sa cible est dans la racine
(`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#refusesAJunctionInTheMiddleOfThePathThatStaysInTheRoot`,
`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#refusesAParentReplacedByAJunctionThatStaysInTheRootJustBeforeTheOpen`).
Chaque parent est lu une fois avant l'ouverture et une fois après
(`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#eachParentIsLookedAtOnceBeforeTheOpenAndOnceAfter`).
Son chemin réel n'est pas résolu : sous une racine canonique, une suite de répertoires ordinaires ne peut pas en sortir. Cette
voie ne prouve pas l'identité des parents, ce que la Javadoc de la classe déclare. Sous Linux, la descente se fait par
descripteurs de répertoire et un parent remplacé ne redirige rien
(`minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#aParentReplacedByALinkJustBeforeTheOpenNeverYieldsTheTarget`).

### De quoi les primitives d'entrée-sortie peuvent-elles dépendre, et qui les emploie ?

Type : flowchart (vue de packages, adaptation Mermaid) · Portée : existant vérifié · Exigence : « Les primitives d'entrée-sortie du moteur ne dépendent d'aucune politique »,
de la capacité `frontieres-de-modules`

```mermaid
flowchart LR
  subgraph DOM["minos-domain"]
    PRE["com.minos.domain.Preconditions"]
    DIA["com.minos.diagnostics.DiagnosticEntry"]
  end
  subgraph MOT["minos-engine"]
    IO["com.minos.io"]
    POL["com.minos.storage, registry, orchestration et les autres"]
  end
  CONS["minos-storage, minos-runtime-local, minos-provider-scip, minos-integration-git, minos-application, minos-app"]
  IO --> PRE
  IO --> DIA
  POL --> IO
  CONS --> IO
  IO -.->|"refusé par le garde"| POL
```

`com.minos.io` porte des mécanismes, sans aucune politique. Hors du package, il ne nomme que les types montrés ici :
`scripts/architecture/module_boundary_adapters.py#check_io_primitive_isolation` refuse tout autre type MINOS, et tout import
joker.

Cartographie des primitives. « Interne » : aucun code de production ne nomme le type hors du package.

| Primitives | Rôle | Modules qui les emploient | Destination |
|---|---|---|---|
| `PrivateLocalStorage` | création, écriture et droits privés | `minos-provider-scip`, `minos-storage`, `minos-runtime-local`, `minos-application`, `minos-app`, `minos-integration-git` | reste |
| `ConfinedFileOpener` | ouverture sans suivre de lien | `minos-provider-scip`, `minos-storage`, `minos-runtime-local`, `minos-application`, moteur | reste |
| `DurableAtomicFile` | publication atomique et durable | `minos-storage`, `minos-runtime-local`, `minos-provider-scip`, `minos-integration-git`, `minos-app` | reste |
| `BoundedFileLease` | bail borné entre processus | `minos-storage`, `minos-provider-scip`, `minos-integration-git`, `minos-application` | reste |
| `SharedCacheLeaseRegistry` | baux des entrées d'un cache partagé | `minos-runtime-local`, `minos-integration-git` | reste |
| `BoundedInputStream`, `BoundedLineReader`, `BoundedProperties` | lecture bornée | `minos-provider-scip`, `minos-storage`, `minos-application`, `minos-runtime-local`, `minos-integration-git`, `minos-app`, moteur | reste |
| `BoundedOutputStream`, `BoundedFileDigest`, `FixedTsv` | écriture, empreinte et découpage bornés | `minos-storage` pour le premier, `minos-application` pour les autres | reste |
| `PlatformAccessControl` | port d'ACL de plateforme | `minos-runtime-local`, qui l'implémente (V4) | déjà extrait : le moteur n'en garde que le port |
| `FileTreeOperations`, `StaleScratchReclamation` | arbres et répertoires de travail | `minos-runtime-local`, `minos-integration-git` ; le premier aussi par `minos-provider-scip` et le moteur | reste |
| `Sha256` | empreinte | tous les modules ci-dessus, `minos-app` excepté | reste |
| `CommitUncertainException`, `PrivateProperties`, `InternalFailureJournal` | mutation à l'issue inconnue, propriétés privées, journal des échecs internes | moteur, `minos-storage`, `minos-provider-scip` ; `minos-app` ; `minos-application`, `minos-runtime-local` | reste |
| `PlatformAccessControlDiscovery`, `LeaseDeadline`, `CapabilityProbe`, `ProcessOwner`, `WriteDenyDiagnosis` | soutien des précédentes | interne | reste |

Aucun déplacement n'est utile à ce jour. Ces primitives servent plusieurs modules, et un module ne se crée pas pour reproduire
un package ([ARCH-0068](../../adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md), § 1) ; les disperser affaiblirait
leur contrôle. À réexaminer si un consommateur de ces primitives ne doit pas dépendre du moteur.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Une connexion PostgreSQL externe exige un mode TLS reconnu à l'identique par le pilote | tous (absence de connexion déduite de l'ordre) | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#anExternalHostWithoutAModeOrWithAWeakerOneIsRefusedWithTheDocumentedMessage`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#anExternalUrlWithAnUpperCaseSslModeKeyIsRefusedBecauseTheDriverWouldIgnoreIt`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#anExternalUrlWithAPercentEncodedSslModeKeyIsRefusedBecauseTheDriverWouldIgnoreIt`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#theExactKeyIsAccepted`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#theValueIsReadLikeTheDriverReadsIt`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyDriverParityTest.java#everyExternalUrlTheMinosPolicyAcceptsIsReadByTheDriverAsVerifyFull`, `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#aDuplicateSslModeIsRefusedWhateverItsCase` | couverte |
| Tout URL accepté par la politique a le même mode TLS pour le pilote | assertion de l'installateur non testée par une exécution | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyDriverParityTest.java` | partielle |
| L'IPv6 de bouclage est reconnu comme bouclage | tous | V2 | `minos-storage/src/test/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicyTest.java#anotherIpv6AddressStillRequiresVerifyFull`, `minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java` | couverte |
| Un BOM UTF-8 initial n'altère ni une propriété ni un secret | tous | V2 | `minos-engine/src/test/java/com/minos/io/BoundedPropertiesTest.java`, `minos-engine/src/test/java/com/minos/storage/AbsoluteSecretFileTest.java` | couverte |
| Une publication n'écrase jamais une cible existante | tous | V1 | `minos-engine/src/test/java/com/minos/io/DurableAtomicFileTest.java#replaceStillReplacesAnExistingTarget` | couverte |
| Une publication fail-closed quand l'absence d'écrasement n'est pas garantie | tous | V1 | `minos-engine/src/test/java/com/minos/io/DurableAtomicFileTest.java#publishFailsClosedWhenTheFilesystemCannotLinkAndNeverOverwrites`, `minos-engine/src/test/java/com/minos/io/IoRefusalMessageTest.java` | couverte |
| Un secret écrit par un script d'installation n'existe jamais avec une ACL héritée | tous (Windows) | V6 | `scripts/install/test_secret_file_acl.py#test_the_secret_is_written_into_a_file_that_is_already_restricted`, `scripts/install/test_secret_file_acl.py#test_a_restriction_that_fails_leaves_no_file_and_never_writes_the_secret`, `scripts/install/test_secret_file_acl.py#test_a_new_password_is_written_into_a_file_that_is_already_restricted`, `scripts/install/test_secret_file_acl.py#test_a_restriction_that_fails_leaves_no_new_password_file` | couverte |
| Un fichier de secret existant est revérifié | tous (Windows) | V6 | `scripts/install/test_secret_file_acl.py#test_an_existing_file_of_inherited_acl_is_restricted_before_it_is_kept`, `scripts/install/test_secret_file_acl.py#test_an_existing_file_that_cannot_be_restricted_is_refused_and_left_unchanged` | couverte |
| Le message d'une primitive d'E/S privée ne contient pas de chemin absolu | tous | — | `minos-engine/src/test/java/com/minos/io/IoRefusalMessageTest.java#propertiesLoadOnADirectoryDoesNotNameTheAbsolutePath`, `minos-storage/src/test/java/com/minos/storage/local/incremental/FileProjectFingerprintSnapshotStoreSymlinkTest.java#rejectedSymlinkedProjectDirectoryDoesNotNameTheAbsolutePath` | couverte |
| Une configuration d'exécution présente mais non régulière est refusée | tous | V2 | `minos-engine/src/test/java/com/minos/storage/MinosRuntimeSettingsConfigurationFileTest.java` | couverte |
| Une écriture brute nouvelle hors des primitives est refusée par le gate | tous | V1, V3 | `scripts/architecture/test_check_private_io.py#test_each_forbidden_call_fails_on_its_own`, `scripts/architecture/test_check_private_io.py#test_a_process_output_redirected_to_a_file_is_caught` | couverte |
| La liste de tolérance des écritures brutes ne fait que se resserrer | liste illisible : refusée par le code, sans auto-test | V1, V3 | `scripts/architecture/test_check_private_io.py#test_a_stale_maximum_fails_so_the_list_only_shrinks`, `scripts/architecture/test_check_private_io.py#test_a_blank_or_missing_justification_is_refused` | partielle |
| L'ouverture confinée ne dépend d'aucun état statique modifiable | tous | — | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerStructureTest.java#hasNoStaticFieldThatCanBeReassigned`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerTest.java#refusesAFileReplacedByASymlinkBetweenValidationAndOpen` | couverte |
| Un refus conditionnel n'est jamais retiré par le durcissement | tous (Windows) | V1, V4 | `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageWindowsAclTest.java#anExplicitConditionalDenyIsRefusedAndStillThereAfterwards`, `minos-runtime-local/src/test/java/com/minos/runtime/local/acl/WindowsPrivateStorageEndToEndTest.java` | couverte |
| Un octroi d'ACL du bac à sable est additif, borné et fail-closed | tous | V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/WindowsAclGrantsTest.java` | couverte |
| Une écriture en flux dans le stockage privé ne suit jamais un lien | tous | V1 | `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageWritesTest.java#writePrivateFileNeverWritesThroughALink`, `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageStreamsTest.java#anExistingFileIsRefusedAndItsContentIsIntact` | couverte |
| La lecture par canal et la publication de répertoire échouent fermées | tous (classes de test autres que celles citées par la spec, E2) | V1 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerChannelTest.java#aLinkLeafIsRefusedWithoutBeingFollowed`, `minos-engine/src/test/java/com/minos/io/DurableAtomicFileMoveDirectoryTest.java#aFilesystemWithoutAtomicRenameFailsClosedAndNothingIsCopied` | couverte |
| Le magasin PostgreSQL n'écrit pas ses fichiers de travail par un appel brut | prouvé seulement avec Docker | V3 | `minos-storage/src/test/java/com/minos/storage/postgresql/snapshot/PostgresSnapshotScratchFileLinkTest.java` | partielle |
| Une entrée de cache de dépôt distant est publiée par un déplacement atomique de répertoire | tous | V1 | `minos-integration-git/src/test/java/com/minos/integration/git/JGitRemoteRepositoryMaterializerPublicationTest.java` | couverte |
| L'artefact d'un provider est lu sans suivre de lien et l'index figé est écrit par une primitive privée | tous | — | `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipArtifactOpeningTest.java#anIndexReplacedByALinkBetweenTheCheckAndTheOpenIsRefused` | couverte |
| Le stockage local écrit ses fichiers par les primitives d'E/S privées | aucun test d'écriture par lien substitué dans `minos-storage` | V1, V3 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreSymlinkTest.java`, `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageWritesTest.java` | partielle |
| Une sauvegarde de migration et une session publiée ne sont jamais écrasées | tous | — | `minos-storage/src/test/java/com/minos/storage/local/registry/LegacyRegistryBackupTest.java#aBackupWhichAlreadyExistsIsNeitherModifiedNorReplaced`, `minos-storage/src/test/java/com/minos/storage/local/store/FileRuntimeObservationStoreTest.java#aNameTakenMeanwhileByAnotherContentIsRefused` | couverte |
| L'historique d'indexation et les empreintes de sources ne suivent pas de lien | lien substitué au temporaire de l'historique non testé | — | `minos-application/src/test/java/com/minos/program/analysis/SourceFingerprintLeafNoFollowTest.java`, `minos-storage/src/test/java/com/minos/storage/home/FileIndexImportHistoryStoreTest.java` | partielle |
| La configuration du backend MCP est écrite par une primitive privée | lien substitué au temporaire non testé | V3 | `minos-app/src/test/java/com/minos/app/McpBackendConfigurationStoreSaveTest.java` | partielle |
| Le mécanisme d'ACL Windows est un port découvert, fail-closed | tous (découverte dans le JAR distribué : preuve obtenue sous Windows ; sous Linux, par la CI) | V3, V4 | `minos-engine/src/test/java/com/minos/io/PlatformAccessControlDiscoveryTest.java`, `minos-app/src/test/java/com/minos/packaging/ShadedJarEmbeddedHostIT.java#theAccessControlOfTheJarIsTheOnlyOneDiscovered` | couverte |
| Le lanceur d'icacls accepte les chemins longs | tous | V4 | `minos-runtime-local/src/test/java/com/minos/runtime/local/acl/WindowsIcaclsTest.java#aRelativeTargetIsRefusedBeforeAnyProcess` | couverte |
| La doublure de test du port reste alignée sur le mécanisme réel | tous | — | `minos-runtime-local/src/test/java/com/minos/runtime/local/acl/WindowsIcaclsParityTest.java`, `minos-bootstrap/src/test/java/com/minos/bootstrap/PlatformAccessControlRegistrationTest.java` | couverte |
| Un dossier privé préexistant n'est durci que s'il appartient à l'utilisateur | tous | V1 | `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageSharedLocationTest.java`, `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageWindowsAclTest.java` | couverte |
| Le MINOS_HOME natif d'une installation PostgreSQL gérée par Docker est en stockage local | tous (Windows) | — | `scripts/install/test_runtime_settings_storage.py` | couverte |
| Un PostgreSQL géré sans URL est refusé hors Docker de façon actionnable | tous | V2 | `minos-engine/src/test/java/com/minos/storage/StorageBackendConfigurationTest.java` | couverte |
| Un fichier d'arbre d'installation hérite de l'accès de son dossier privé | tous | — | `minos-provider-scip/src/test/java/com/minos/adapter/scip/runtime/install/ManagedToolInstallationFilesTest.java`, `minos-engine/src/test/java/com/minos/io/PrivateLocalStorageStreamsTest.java#aNewFileInheritsTheFolderAclAndItsDaclIsNotRewritten` | couverte |
| Une lecture du registre des projets n'écrit rien | tous | V5 | `minos-storage/src/test/java/com/minos/storage/local/registry/InterProcessLocalProjectRegistryWriteProtectedStorageTest.java` | couverte |
| Une lecture du registre reste exclue par un écrivain | échéance du bail de lecture non testée | V5 | `minos-engine/src/test/java/com/minos/io/BoundedFileLeaseSharedProcessTest.java#twoReadersOfTwoProcessesDoNotExcludeEachOther` | partielle |
| Un fichier de verrou non conforme est refusé à la lecture, jamais réparé | tous | V5 | `minos-engine/src/test/java/com/minos/io/BoundedFileLeaseSharedTest.java#aReaderDoesNotCreateAnAbsentLockFile`, `minos-storage/src/test/java/com/minos/storage/local/registry/InterProcessLocalProjectRegistrySymlinkTest.java#rejectsSymlinkedRegistryLock` | couverte |
| Une lecture ne migre pas une entrée de registre héritée | tous | V5 | `minos-storage/src/test/java/com/minos/storage/local/registry/InterProcessLocalProjectRegistryWriteProtectedStorageTest.java` | couverte |
| La lecture des observations runtime n'écrit rien | tous (exclusion par un import concurrent non testée) | — | `minos-storage/src/test/java/com/minos/storage/local/store/FileRuntimeObservationStoreTest.java#readsAnswerOnAWriteProtectedStoreAndLeaveItUntouched` | couverte |
| Un paquet d'artefact et une mise de côté de répertoire sont atomiques sans repli | refus de déplacement atomique d'un paquet non testé | V1 | `minos-engine/src/test/java/com/minos/io/DurableAtomicFileMoveDirectoryTest.java`, `minos-runtime-local/src/test/java/com/minos/runtime/local/distributed/DistributedArtifactBundlePublicationTest.java#theBundleIsTheOnlyEntryLeftInTheFolderOfTheCaller` | partielle |
| Le gate des messages reconnaît un chemin nommé par le suffixe Home | tous | — | `scripts/architecture/test_check_private_io.py#test_a_home_a_derived_path_or_a_diagnostic_in_an_optional_fails`, `scripts/architecture/test_check_private_io.py#test_a_home_site_takes_a_justified_entry_and_a_stale_entry_is_refused`, `scripts/architecture/test_check_private_io.py#test_the_two_real_project_jdk_messages_reverted_to_the_java_home_value_are_caught` | couverte |
| Le gate des messages reconnaît un chemin dérivé par un appel chaîné | tous | — | `scripts/architecture/test_check_private_io.py#test_a_home_a_derived_path_or_a_diagnostic_in_an_optional_fails`, `scripts/architecture/test_check_private_io.py#test_a_home_named_by_its_role_or_a_path_not_rendered_passes` | couverte |
| Le gate des messages lit un diagnostic préparé dans un Optional | tous | — | `scripts/architecture/test_check_private_io.py#test_a_home_a_derived_path_or_a_diagnostic_in_an_optional_fails`, `scripts/architecture/test_check_private_io.py#test_the_inventory_lists_a_diagnostic_in_an_optional_as_public` | couverte |
| Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | tous | V7, V8 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#aDeepFileCostsAsManyRealPathsAsAShallowOne`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#eachParentIsLookedAtOnceBeforeTheOpenAndOnceAfter` | couverte |
| L'ouverture confinée refuse un parent qui sort de la racine à tout niveau | tous ; un parent qui est un objet spécial autre qu'une jonction n'est pas testé | V8 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#refusesAJunctionInTheMiddleOfThePathThatLeavesTheRoot`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#refusesAParentReplacedByAJunctionThatStaysInTheRootJustBeforeTheOpen`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#readsAFileOfARootNamedByItsShortName` | partielle |
| Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine | tous ; l'espace finale est prouvée sur la règle seule | V8 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerRewrittenNameTest.java#aSegmentEndingWithADotIsRefusedBeforeAnyRead`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerRewrittenNameTest.java#aDotOrASpaceElsewhereInANameIsStillRead`, `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerRewrittenNameTest.java#aNameEndingWithADotOrASpaceIsReadWhereTheSystemKeepsIt` | couverte |

Beaucoup de preuves dépendent du système (`@EnabledOnOs`) ou de la capacité du compte à créer un lien symbolique ;
celles du magasin PostgreSQL exigent Docker.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Un scénario donne une commande `-pl minos-storage-local`, module absent du reactor ; le test vit dans `minos-storage` | `openspec/specs/stockage-prive-et-secrets/spec.md#Lectures sur un registre protégé en écriture` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E2 | Deux scénarios citent `ConfinedFileOpenerTest` et `DurableAtomicFileTest` ; les preuves sont dans `ConfinedFileOpenerChannelTest` et `DurableAtomicFileMoveDirectoryTest` | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerChannelTest.java#aLinkLeafIsRefusedWithoutBeingFollowed` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E3 | La spec demande le « même motif » de refus à l'installation et à l'exécution ; les messages diffèrent sans se contredire, et aucun test ne les compare | `scripts/install/configure-runtime-settings.ps1#Assert-ExternalPostgresUrl`, `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresJdbcUrlPolicy.java#validateJdbcParameters` | [Proposition] Test de parité des messages |
| E4 | Deux exigences demandent un renommage de répertoire « vers un nom inexistant » sans remplacer d'entrée ; la primitive contrôle puis renomme, et le reconnaît : deux écrivains en course peuvent remplacer un répertoire vide sous POSIX | `minos-engine/src/main/java/com/minos/io/DurableAtomicFile.java#moveDirectory` | [Question] Limite à déclarer dans l'exigence (noms créés par le seul appelant) ou à corriger ? |
| E5 | La publication d'un paquet d'artefact remplace une cible existante (atomique, mais pas « sans écrasement » comme les autres publications) | `minos-runtime-local/src/main/java/com/minos/runtime/local/distributed/DistributedArtifactBundleStore.java#createBundle` | [Question] Comportement voulu à écrire dans l'exigence ? |
| E6 | `PrivateLocalStorage` est présenté comme une primitive, mais le gate ne le compte pas parmi ses primitives : il porte des entrées nominatives dans la liste de tolérance | `scripts/architecture/check-private-io.py#PRIMITIVES` | [Proposition] Préciser le statut dans la spec |

## Questions ouvertes

Aucune.
