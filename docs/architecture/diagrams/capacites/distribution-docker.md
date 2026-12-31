# Capacité `distribution-docker` — dossier durable

Spec de référence : [openspec/specs/distribution-docker/spec.md](../../../../openspec/specs/distribution-docker/spec.md)
· Relevé au commit `50ec096c` (2026-11-05) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ; guides utilisateur relus
contre l'installeur au commit `a0c71aeaf` (2026-12-29) ; qualification de l'explorateur ajoutée le 2026-12-30.

## Objet et périmètre

[Exigence] MINOS se distribue par Docker avec deux images : une **image de requête** (JRE et jar) pour le plan
de requête MCP et les amorçages, une **image d'administration** qui porte seule la chaîne de compilation et les
outils de provider. Acteurs : l'utilisateur ou l'installeur Windows (scripts de cycle de vie), la qualification
de release (CI). Hors périmètre : l'exécution des providers (la CI n'en exécute aucun dans Docker), le contenu
de l'index.

[Exigence] Le runtime Docker ne monte aucune racine des projets : chaque projet inscrit a son propre montage en
lecture seule sous `/workspace/projects`, ajouté par `-Action AddProject` et retiré par `-Action RemoveProject`
(décision `SEC-0075`). Une installation à racine unique migre vers cette table au premier `Install`, sauf avec
PostgreSQL géré, où la migration est refusée.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2 (images par service), V7 (parties de l'application), V14 (qualification de l'explorateur) |
| Séquence nominale et refus | V1 (`Start`) |
| Activité ou décision | V5 (journaux), V6 (zone de travail), V9 (`AddProject`), V11 (versions PostgreSQL), V13 (moment du refus d'une racine unique PostgreSQL), V15 (échecs de la qualification de l'explorateur) |
| Domaine | V12 (table des montages) |
| États | V10 (correspondance des chemins enregistrée) |
| Persistance | Non applicable : la capacité n'ajoute aucune table ; la correspondance est un fichier unique `project-paths.properties` (V10) et les volumes sont dans V8 |
| Packages | Couvert par [module-dependencies.md](../module-dependencies.md) : la capacité ne crée aucun module, elle emploie `minos-cli`, `minos-application`, `minos-domain`, `minos-engine` et `minos-storage` |
| Cas d'utilisation | Non applicable : un seul acteur, l'opérateur du poste, lance toutes les actions du script (directement ou par l'installeur) ; V7 le montre |
| Déploiement | V3 (montages), V4 (pgAdmin), V8 (pile connectée) |
| Contexte externe | V8 (images tierces, réseau sortant de `minos-admin`) |

### Comment le cycle de vie refuse-t-il un plan de requête incohérent avant de le démarrer ?

Type : sequenceDiagram (UML, séquence) · Portée : existant vérifié · Exigences : « Une installation sans image
de requête échoue de façon actionnable », « Chaque service Docker utilise l'image qui correspond à son rôle »

```mermaid
sequenceDiagram
  autonumber
  actor U as "Utilisateur ou installeur"
  participant L as "mcp-lifecycle.ps1 (-Action Start)"
  participant F as "Runtime : compose + .env"
  participant D as "Docker Engine / Compose"
  U->>L: Start
  L->>F: Test-ComposeUsesQueryImage, Read-EnvironmentValue MINOS_QUERY_IMAGE
  alt compose demande l'image de requête et la variable est vide
    L-->>U: échec, commande de réparation nommée, aucun appel Docker
  else variable définie ou runtime à une seule image
    L->>F: Require-Installed
    L->>D: docker image inspect (Assert-QueryImagePlane)
    alt label io.minos.image.plane différent de query
      D-->>L: plan lu
      L-->>U: échec, aucun conteneur démarré
    else image de requête valide
      opt runtime d'une version à une seule image
        L-->>U: avertissement qui nomme -Action Install
      end
      L->>D: compose run minos-bootstrap list-project-mounts
      L->>D: compose up -d --force-recreate minos-mcp
      L-->>U: plan de requête démarré
    end
  end
```

Le premier refus (`Assert-QueryImageConfigured`, `docker/scripts/mcp-lifecycle.ps1`) précède tout appel à
Docker ; le second (`Assert-QueryImagePlane`, même script) lit le label de l'image
par `docker image inspect` et refuse sans démarrer de conteneur. Un runtime installé par une version à une seule
image démarre avec un avertissement (action `Start`). Les actions Start, Validate,
Admin, AddProject et RemoveProject passent par la première garde ; Stop et Uninstall non, pour qu'un runtime non
migré puisse encore être arrêté.

### Quelle image chaque service utilise-t-il ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « L'image du plan de
requête ne contient ni compilateur ni outil de provider », « Chaque service Docker utilise l'image qui
correspond à son rôle »

```mermaid
flowchart LR
  subgraph build["docker/Dockerfile.mcp.release"]
    qry["cible query : JRE + jar, plane=query"]
    adm["cible admin : JDK, toolchains, outils de provider, plane=admin"]
  end
  mcp["minos-mcp (plan de requête persistant), minos-explorer (pile connectée)"] -->|"MINOS_QUERY_IMAGE"| qry
  qjobs["minos-bootstrap, minos-data-bootstrap, minos-ollama-bootstrap"] -->|"MINOS_QUERY_IMAGE"| qry
  ajobs["minos-admin, minos-tools-bootstrap, minos-provider-probe"] -->|"MINOS_IMAGE"| adm
  tiers["minos-postgres, minos-ollama, minos-pgadmin (pile connectée)"] -->|"MINOS_POSTGRES_IMAGE, MINOS_OLLAMA_IMAGE, MINOS_PGADMIN_IMAGE"| ext["images tierces épinglées par empreinte"]
```

Les fichiers `docker/compose-mcp.prod.yaml` et `docker/compose-mcp.connected.yaml` attribuent l'image de requête
aux services qui n'exécutent que `java`, `sh` ou `sleep` (`docker/compose-mcp.prod.yaml#minos-mcp`,
`docker/compose-mcp.prod.yaml#minos-bootstrap`, `docker/compose-mcp.prod.yaml#minos-data-bootstrap`) et l'image
d'administration aux services d'administration, de copie ou de sonde des outils embarqués
(`docker/compose-mcp.prod.yaml#minos-admin`, `docker/compose-mcp.prod.yaml#minos-tools-bootstrap`,
`docker/compose-mcp.prod.yaml#minos-provider-probe`). Les services `minos-postgres`, `minos-ollama` et `minos-pgadmin`
de la pile connectée utilisent leurs propres images (`docker/compose-mcp.connected.yaml#MINOS_POSTGRES_IMAGE`,
`docker/compose-mcp.connected.yaml#MINOS_OLLAMA_IMAGE`,
`docker/compose-mcp.connected.yaml#MINOS_PGADMIN_IMAGE`).

### Que voit chaque conteneur d'un projet exposé ?

Type : flowchart (vue de déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Le runtime Docker ne
monte aucune racine des projets », « Exposer un projet Docker ajoute son montage puis l'inscrit », « L'override
des montages est régénéré depuis la table », « Retirer un projet Docker retire son montage sans perdre son index »,
« Le retrait d'un montage nomme les projets encore inscrits »

```mermaid
flowchart LR
  subgraph hote["Hôte"]
    a["dossier alpha"]
    b["dossier team/beta"]
    n["dossier voisin non inscrit"]
    t["table des montages (format 2, 64 montages au plus)"]
  end
  t -->|"régénère à chaque appel"| ov["compose-mcp.projects.yaml"]
  ov -->|"lecture seule"| mcp["minos-mcp : /workspace/projects/alpha, /workspace/projects/team/beta"]
  ov -->|"lecture seule"| adm["minos-admin : mêmes montages"]
  a --> ov
  b --> ov
  n -. "aucun montage" .-> mcp
```

`AddProject` contrôle le dossier sur l'hôte avant toute écriture, ajoute le montage à la table, régénère l'override
et recrée `minos-mcp` ; `RemoveProject` retire le montage et recrée `minos-mcp`, le projet restant inscrit avec
`rootAvailable: false` (`docker/scripts/mcp-lifecycle.ps1`, actions `AddProject` et `RemoveProject`). L'amorce
`remove-project-mount` nomme les projets encore inscrits sous le montage, ou dit qu'elle n'a pas pu les lister : c'est
toujours le cas avec PostgreSQL, qu'elle n'atteint pas. Relevé sur un
Docker Desktop réel le 2026-11-05 : après la mise à jour d'une installation à racine unique, `minos-mcp` et
`minos-admin` listent seulement `alpha` et `team`, le dossier voisin est absent et l'écriture dans un montage est
refusée.

### Comment pgAdmin atteint-il PostgreSQL sans l'exposer ?

Type : flowchart (vue de déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « pgAdmin est un service
optionnel publié sur la seule boucle locale », « pgAdmin se connecte par un rôle PostgreSQL limité à la lecture »,
« Retirer pgAdmin ne supprime aucune donnée MINOS »

```mermaid
flowchart LR
  subgraph hote["Hôte Windows"]
    nav["navigateur"]
    sec["fichiers privés : secrets/pgadmin.password, secrets/pgadmin.pgpass"]
    srv["pgadmin-servers.json (sans secret)"]
  end
  pga["minos-pgadmin (profil pgadmin, aucune capacité, racine en lecture seule)"]
  subgraph run["réseau minos-runtime (interne)"]
    pg["minos-postgres : aucun port publié"]
    mcp["minos-mcp"]
  end
  nav -->|"127.0.0.1:MINOS_PGADMIN_PORT par minos-inspect-ingress"| pga
  sec -. "montés en lecture seule" .-> pga
  srv -. "monté en lecture seule" .-> pga
  pga -->|"rôle minos_inspect : SELECT, liste fermée"| pg
  mcp -->|"rôle applicatif"| pg
  pga --- vol["volume minos-pgadmin-data (configuration de pgAdmin)"]
  pg --- pgvol["volume minos-postgres-data (externe, jamais nommé par le retrait)"]
```

Un conteneur attaché au seul réseau interne ne publie aucun port (relevé du 2026-11-13, Docker 29.9.3) : pgAdmin
entre par le réseau `minos-inspect-ingress` et atteint PostgreSQL par `minos-runtime`. `EnablePgAdmin` applique le
script du rôle avant de démarrer le service ; `RemovePgAdmin` retire le conteneur, le volume `minos-pgadmin-data`,
les fichiers privés et le rôle (`docker/scripts/mcp-lifecycle.ps1`, actions `EnablePgAdmin` et `RemovePgAdmin`).
Limite : hôte Windows et PostgreSQL géré seulement.

### Quels services publiés bornent leur journal ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié par le gate `check-compose-limits.py` · Exigences : changement
`fiabiliser-la-surface-de-l-explorateur` › « Le journal des services Docker publiés sur la boucle locale est borné »

```mermaid
flowchart LR
    X["minos-explorer"] -->|"logging: json-file, max-size 1m, max-file 2"| L["journal du conteneur"]
    P["minos-pgadmin"] -->|"logging: json-file, max-size 1m, max-file 2"| L
    G["check-compose-limits.py"] -. "exige driver, max-size et max-file" .-> X
    G -.-> P
```

Les deux services sont publiés sur la boucle locale de l'hôte ; la rotation réelle d'un conteneur n'est pas observée
par ce dépôt (aucun Docker lancé pour ce relevé).

### Comment la zone de travail PostgreSQL du plan de requête est-elle dimensionnée ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié par `M29DockerQueryImageContractTest` · Exigences : changement
`dimensionner-la-zone-de-travail-postgresql-du-plan-de-requete` › « La zone de travail PostgreSQL du plan de requête est
dimensionnée pour le nombre déclaré de JVM »

```mermaid
flowchart LR
    B["budget par défaut d'une JVM (3 Gio × 35 % × 50 %)"] --> C["charge utile admissible : réservation de 310 % sous le budget"]
    D["docs/user/docker-runtime.md : 2 JVM simultanées"] --> M["taille minimale = JVM × charge utile admissible"]
    C --> M
    M --> T["tmpfs postgresql-snapshot-scratch de minos-mcp et minos-explorer : MINOS_MCP_SCRATCH_SIZE, 384m par défaut"]
    T --> L{"JVM × tas + zone ≤ limite mémoire par défaut ?"}
```

Le réglage est reporté par la régénération du `.env` (`Get-PreservedCeilingOverrides`, deux scripts jumeaux) ; une zone
trop petite fait échouer la lecture par un refus public sans chemin. Calculé, non mesuré : aucun conteneur lancé pour ce
relevé.

Sous le tas par défaut du plan de requête, le budget des vues (50 %), la marge de décodage d'une vue (34 %) et les
parts des caches applicatifs (13 %) tiennent sous le tas, en stockage local et PostgreSQL :
`M29DockerQueryImageContractTest` le vérifie, `WeightedCacheInventoryTest` recense les caches pondérés.

### Quelles parties de l'application la distribution Docker met-elle en jeu ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Chaque service Docker
utilise l'image qui correspond à son rôle », « L'installeur Windows ne demande aucune racine des projets Docker »,
« L'override des montages est régénéré depuis la table »

```mermaid
flowchart LR
  op["Opérateur ou installeur Windows"]
  subgraph dist["Distribution"]
    sw["switch-mcp-backend.ps1, configure-docker-mcp.ps1"]
    lc["mcp-lifecycle.ps1"]
    cmp["compose-mcp.prod.yaml, compose-mcp.connected.yaml"]
    ovr["compose-mcp.projects.yaml (généré)"]
  end
  subgraph surf["Surfaces et contrats"]
    boot["DockerRuntimeBootstrap (minos-cli)"]
    mcps["MinosMcpServer (minos-mcp)"]
  end
  subgraph deco["Découverte et indexation"]
    svc["ProjectPathMappingService (minos-application)"]
    port["ProjectPathMappings (port, minos-engine)"]
  end
  subgraph pers["Persistance et secrets"]
    loc["LocalProjectPathMappings (minos-storage)"]
  end
  op --> sw --> lc
  op --> lc
  lc -->|"docker compose"| cmp
  lc -->|"écrit"| ovr
  lc -->|"run minos-bootstrap"| boot
  lc -->|"Attach : docker exec"| mcps
  boot --> svc --> port
  loc -. "réalise" .-> port
```

`mcp-lifecycle.ps1` ne modifie jamais lui-même la table des montages. Il la demande à
`DockerRuntimeBootstrap` (`minos-cli/src/main/java/com/minos/cli/DockerRuntimeBootstrap.java`), qui passe par
`ProjectPathMappingService` et le port `ProjectPathMappings`, réalisé par `LocalProjectPathMappings`. Le port est fourni
par la partie « Composition et frontières » (`ProjectPathMappingService#forHome` résout le compositeur de l'application).

### Où s'exécutent les services de la pile connectée et que publient-ils ?

Type : flowchart (vue de déploiement, adaptation UML) · Portée : existant vérifié · Exigences : « Chaque service Docker
utilise l'image qui correspond à son rôle », « pgAdmin est un service optionnel publié sur la seule boucle locale »

```mermaid
flowchart LR
  host["Hôte : 127.0.0.1"]
  net["Réseau externe"]
  subgraph interne["réseau minos-runtime (internal: true)"]
    mcp["minos-mcp"]
    exp["minos-explorer (profil explorer)"]
    adm["minos-admin (éphémère)"]
    pg["minos-postgres (profil postgresql)"]
    oll["minos-ollama (profil ollama)"]
    pga["minos-pgadmin (profil pgadmin)"]
  end
  data[("MINOS_DATA_DIR")]
  tools[("minos-provider-tools")]
  pgvol[("minos-postgres-data, externe")]
  ollvol[("minos-ollama-models, externe")]
  host -->|"MINOS_EXPLORER_PORT, 8765 par défaut, par minos-explorer-ingress"| exp
  host -->|"MINOS_PGADMIN_PORT, 5050 par défaut, par minos-inspect-ingress"| pga
  adm -->|"minos-admin-egress"| net
  mcp -->|"lecture seule"| data
  exp -->|"lecture seule"| data
  adm -->|"lecture et écriture"| data
  mcp -->|"lecture seule"| tools
  exp -->|"lecture seule"| tools
  adm -->|"lecture seule"| tools
  exp -->|"lit l'index"| pg
  adm -->|"importe et indexe"| pg
  pg --- pgvol
  oll --- ollvol
```

Seuls `minos-explorer` et `minos-pgadmin` publient un port, sur la boucle locale
(`docker/compose-mcp.connected.yaml#MINOS_EXPLORER_PORT`,
`docker/compose-mcp.connected.yaml#MINOS_PGADMIN_PORT`) ; `minos-mcp` n'est que sur le
réseau interne (`docker/compose-mcp.connected.yaml#networks: [minos-runtime]`). Les services
d'amorçage (`minos-bootstrap`, `minos-data-bootstrap`, `minos-tools-bootstrap`, `minos-provider-probe`,
`minos-ollama-bootstrap`), omis ici, ont `network_mode: none`. Dans la pile de base (`docker/compose-mcp.prod.yaml#network_mode: none`),
`minos-mcp` n'a aucun réseau. Vue lue dans les fichiers compose. La qualification de l'explorateur (V14) relève sur les
conteneurs démarrés le port, les montages et les droits de `minos-explorer`, et l'absence de port publié par `minos-postgres` ;
elle ne contrôle pas la route sortante que `minos-explorer-ingress` laisse à l'explorateur.

### Quelles étapes et quels refus précèdent l'exposition d'un projet ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Exposer un projet
Docker ajoute son montage puis l'inscrit », « Un dossier de projet dangereux est refusé avant tout montage », « La table
des montages est bornée et sans chevauchement », « L'override des montages est régénéré depuis la table »

```mermaid
flowchart TD
  a(["-Action AddProject"]) --> b{"Get-ProjectFolderRefusal : dossier absolu, existant, sans lien ni zone protégée ?"}
  b -->|"non"| r1["Refus sans chemin, rien n'est changé"]
  b -->|"oui"| c{"nom de montage valide ?"}
  c -->|"non"| r2["Refus : passer -Name"]
  c -->|"oui"| q{"Assert-QueryImagePlane"}
  q -->|"image refusée"| r3["Refus, aucun conteneur démarré"]
  q -->|"plan query"| u1["Update-ProjectMountsOverride"]
  u1 --> d{"add-project-mount : table valide ?"}
  d -->|"64 montages ou chevauchement"| r4["Refus, table inchangée"]
  d -->|"oui"| u2["Table enregistrée, override régénéré"]
  u2 --> e["compose up --force-recreate minos-mcp"]
  e --> f["minos-admin project add /workspace/projects/nom"]
  f --> z(["Projet exposé en lecture seule"])
```

L'ordre est celui de l'action `AddProject` de `docker/scripts/mcp-lifecycle.ps1`. Le dossier est contrôlé sur l'hôte
par `Get-ProjectFolderRefusal`, puis la table par `ProjectPathMapping.withMount`, qui ne voit que des chemins.
`Update-ProjectMountsOverride` écrit d'abord un override vide, relit la table et rejoue le contrôle de chaque dossier :
un dossier absent ou devenu dangereux est omis avec un avertissement et l'action continue.

### Par quels états passe la correspondance des chemins d'un runtime Docker ?

Type : stateDiagram-v2 (UML, états) · Portée : existant vérifié · Exigences : « Une racine unique migre vers un montage
par projet inscrit », « La migration d'une racine unique stockée dans PostgreSQL est refusée », « Le runtime Docker ne
monte aucune racine des projets »

```mermaid
stateDiagram-v2
  state "Absente (formatVersion 0)" as Absente
  state "Racine unique (formatVersion 1)" as Racine
  state "Table des montages (formatVersion 2)" as Table
  [*] --> Absente
  Absente --> Table : init-project-mounts, table vide
  Absente --> Racine : configure-project-paths
  Racine --> Table : migrate-project-mounts, un montage par projet inscrit
  Racine --> Racine : migration refusée, PostgreSQL ou inscription illisible
  Racine --> Racine : configure-project-paths --replace
  Table --> Table : add-project-mount, remove-project-mount
  Table --> Table : init ou migrate, inchangée
  Table --> Table : configure-project-paths refusé
```

Les numéros sont ceux que rend `list-project-mounts` ; l'état est enregistré dans `project-paths.properties`. Aucune
transition ne ramène une table à une racine unique. Le moment du refus d'une racine unique stockée dans PostgreSQL est
dans la vue V13. `Invoke-ProjectMountMigration` calcule d'abord un plan
(`--dry-run`), contrôle chaque dossier sur l'hôte, puis migre avec un `--skip` par dossier refusé. Un projet inscrit à la
racine (`ROOT`), détaché (`DETACHED`) ou refusé (`REFUSED`) n'est pas monté et un avertissement le nomme
(`minos-application/src/main/java/com/minos/application/ProjectPathMappingService.java#migrate`).

### Comment un écart de version du PostgreSQL géré est-il détecté ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « Un écart de collation
ou d'extension du PostgreSQL géré est signalé »

```mermaid
flowchart TD
  a(["Status : 1 essai, Start : 5 essais"]) --> b{"Test-ManagedPostgresql ?"}
  b -->|"non"| z(["Fin, aucune requête"])
  b -->|"oui"| c{"conteneur minos-postgres en marche ?"}
  c -->|"non"| n["Une ligne : versions non contrôlées"]
  c -->|"oui"| d["psql en session de lecture seule, 5 s au plus"]
  d --> e{"réponse conforme ?"}
  e -->|"non"| n
  e -->|"oui"| f{"collation et vector : enregistrée = fournie ?"}
  f -->|"égales"| z
  f -->|"une version vide"| m["Une ligne : version non comparée"]
  f -->|"différentes"| w["Avertissement : deux versions et section de docker-runtime.md"]
  n --> z
  m --> z
  w --> z
```

`Write-ManagedPostgresVersionCheck` (`docker/scripts/mcp-lifecycle.ps1`) ne corrige rien : reconstruire les index bloque
les tables, l'opérateur choisit le moment. Toute erreur est dite en une ligne sans sa cause, et le code de sortie que lit
l'appelant est restauré. Seul un échec de connexion (code 2 de `psql`) est rejoué, une seconde plus tard.

### Que porte la table des montages et que refuse-t-elle ?

Type : classDiagram (UML, classes) · Portée : existant vérifié · Exigences : « La table des montages est bornée et sans
chevauchement », « Le retrait d'un montage nomme les projets encore inscrits »

```mermaid
classDiagram
  direction LR
  class ProjectPathMapping {
    <<record>>
    +String hostRoot
    +String containerRoot
    +int MAX_MOUNTS = 64
    +withMount(name, hostFolder) ProjectPathMapping
    +withoutMount(name) ProjectPathMapping
    +mountTable() boolean
  }
  class ProjectMount {
    <<record>>
    +String path
    +String hostRoot
  }
  class ProjectPathMappings {
    <<interface>>
    +loadOptional()
    +save(mapping)
    +registeredRoots(mapping)
    +migrateToTable(table)
  }
  class ProjectPathMappingService {
    +initialize(containerRoot) Outcome
    +addMount(name, hostFolder) ProjectPathMapping
    +removeMount(name) Removal
    +migrate(refusedPaths, dryRun) Migration
  }
  class Removal {
    <<record>>
    +Optional projects
  }
  class LocalProjectPathMappings
  ProjectPathMapping "1" *-- "0..64" ProjectMount : mounts
  ProjectPathMappingService --> ProjectPathMappings : store
  ProjectPathMappings <|.. LocalProjectPathMappings
  ProjectPathMappings ..> ProjectPathMapping
  ProjectPathMappingService ..> Removal : produit
  Removal --> ProjectPathMapping : table
```

Une table a `hostRoot` nul. Son constructeur refuse plus de 64 montages, deux chemins de montage qui se recouvrent et deux
dossiers de l'hôte égaux ou imbriqués
(`minos-domain/src/main/java/com/minos/domain/registry/ProjectPathMapping.java#validateTable`). `Removal.projects` est
vide quand les projets encore inscrits n'ont pas pu être listés : le retrait, déjà enregistré, reste acquis.

### À quel moment l'installation d'une racine unique PostgreSQL est-elle refusée ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié · Exigences : « La migration d'une
racine unique stockée dans PostgreSQL est refusée »

```mermaid
flowchart TD
  I(["Install"]) --> H{"L'hôte lit la racine de données ?"}
  H -->|"oui"| P{"Format 1 et PostgreSQL ?"}
  P -->|"oui"| R1(["Refus, rien n'a changé"])
  P -->|"non"| W["Fichiers du runtime sauvegardés s'il était installé, puis remplacés"]
  H -->|"non"| W
  W --> C{"Le conteneur lit format 1 et PostgreSQL ?"}
  C -->|"oui"| R2(["Refus, correspondance inchangée, sauvegarde nommée"])
  C -->|"non"| OK(["Installation poursuivie"])
```

Le premier refus est celui de `Assert-ProjectMountMigrationSupported` (`docker/scripts/mcp-lifecycle.ps1`) et, par
l'installeur, de `docker/scripts/configure-docker-mcp.ps1`, avant qu'il réécrive la configuration. Les deux lisent le format
et le stockage par la même fonction `Get-PropertiesLineValue` : séparateur `=`, `:` ou blanc, dernière définition retenue,
entier égal à 1 (`1`, `01`, `+1`). Une clé ou une valeur échappée, ou continuée sur la ligne suivante, n'est pas décodée.
Le second refus est celui de `Invoke-ProjectMountMigration`.

### Quel fichier fait quoi dans la qualification de l'explorateur ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié, première exécution dans la CI à venir ·
Exigences : « La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL »

```mermaid
flowchart LR
  workflow["docker-release-validation.yml"] --> release["qualify-docker-release.sh"]
  release -->|"images construites"| explorer["qualify-docker-explorer.sh"]
  explorer --> compose["compose-mcp.connected.yaml"]
  explorer -->|"observations"| checks["docker_explorer_checks.py"]
  checks --> preuves["target/qualification/docker-release"]
  tests["test_docker_explorer_checks.py"] --> checks
  deroulement["test_qualify_docker_explorer.py, faux docker"] --> explorer
  contrat["M29DockerReleaseCiGateContractTest"] -. "vérifie l'appel" .-> release
```

Le script démarre, observe et nettoie ; le module Python juge et n'appelle jamais Docker. Les images appartiennent au
script appelant : le script de l'explorateur ne les supprime jamais.

### Qu'est-ce qui fait échouer la qualification de l'explorateur ?

Type : flowchart (diagramme d'activité, adaptation UML) · Portée : existant vérifié, première exécution dans la CI à venir ·
Exigences : « La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL », « La qualification de
l'explorateur échoue sur une exposition élargie », « Le jeton de l'explorateur n'apparaît pas dans les preuves de
qualification »

```mermaid
flowchart TB
  a["PostgreSQL sain, fixture importée, index local-hash demandé"] --> l{"documents lisibles dans PostgreSQL, aucun index local ?"}
  l -->|"non"| ko["échec nommé, journaux sans secret"]
  l -->|"oui"| b["minos-explorer démarré"]
  b --> c{"adresse lue avant la limite ?"}
  c -->|"non"| ko
  c -->|"oui"| o["lectures, refus, rafale, docker inspect"]
  o --> d{"page, liste non vide, détail, voisins, recherche ?"}
  d -->|"non"| ko
  d -->|"oui"| p{"total de l'explorateur égal au compte de PostgreSQL ?"}
  p -->|"non"| ko
  p -->|"oui"| e{"401 sans jeton, 403 pour un hôte étranger, rafale résumée ?"}
  e -->|"non"| ko
  e -->|"oui"| f{"configuration Docker conforme ?"}
  f -->|"non"| ko
  f -->|"oui"| g{"preuves sans jeton ni mot de passe ?"}
  g -->|"non"| ko
  g -->|"oui"| ok["explorer : PASS"]
  ko --> n["nettoyage"]
  ok --> n
```

Les observations sont jugées ensemble : un échec nomme chaque contrôle refusé, pas seulement le premier. Le nettoyage a
lieu aussi après `SIGINT` et `SIGTERM` ; une ressource qui reste fait échouer la qualification.

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| L'image du plan de requête ne contient ni compilateur ni outil de provider | 3/3 | V1, V2 | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#queryTargetOfTheReleaseDockerfileCarriesNoToolchain`, `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#toolchainReintroducedInTheQueryTargetIsRefusedWithItsLine`, `scripts/ci/qualify-docker-release.sh#ABSENT_FROM_QUERY_IMAGE` (sonde des commandes), `.github/workflows/docker-release-validation.yml` | couverte |
| Chaque service Docker utilise l'image qui correspond à son rôle | 2/2 | V2, V7, V8 | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#everyComposeServiceUsesTheImageOfItsRole`, `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#queryServiceOnTheAdministrationImageIsRefusedWithItsName` | couverte |
| Une installation sans image de requête échoue de façon actionnable | 3/4 (avertissement non asserté) | V1 | `scripts/install/test_mcp_lifecycle_query_image.py#test_start_without_the_query_image_fails_before_any_docker_call`, `scripts/install/test_mcp_lifecycle_query_image.py#test_start_refuses_a_query_image_that_is_not_a_query_plane_image`, `scripts/install/test_mcp_lifecycle_query_image.py#test_start_of_a_single_image_runtime_still_works`, `scripts/ci/qualify-docker-upgrade.ps1` (mise à niveau, `workflow_dispatch` et promotion seulement) | partielle |
| Le runtime Docker ne monte aucune racine des projets | 2/2 | V3, V10 | `minos-app/src/test/java/com/minos/packaging/M29DockerAdministrationContractTest.java#noShippedComposeFileMountsAProjectsRoot`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#initializeCreatesAnEmptyTableOnceAndRefusesASingleRoot`, `scripts/install/test_mcp_lifecycle_query_image.py#test_an_empty_table_mounts_nothing` | couverte |
| Exposer un projet Docker ajoute son montage puis l'inscrit | 3/3 | V3, V9 | `scripts/install/test_mcp_lifecycle_query_image.py#test_a_dedicated_folder_is_mounted_then_registered`, `scripts/install/test_mcp_lifecycle_query_image.py#test_the_profile_is_refused_before_the_bootstrap`, `scripts/install/test_mcp_lifecycle_query_image.py#test_a_link_to_a_project_folder_is_refused_before_the_bootstrap`, relevé Docker Desktop du 2026-11-05 (`AddProject` d'un troisième dossier : trois projets disponibles, poignée de main MCP) | couverte |
| La table des montages est bornée et sans chevauchement | 3/3 | V3, V9, V12 | `minos-domain/src/test/java/com/minos/domain/registry/ProjectPathMappingMountTableTest.java#withMountAddsANewNameAndRefusesInvalidOnes`, `minos-domain/src/test/java/com/minos/domain/registry/ProjectPathMappingMountTableTest.java#aHostFolderEqualToOrContainingAnotherIsRefused`, `minos-domain/src/test/java/com/minos/domain/registry/ProjectPathMappingMountTableTest.java#theTableIsCappedAtSixtyFourMounts` | couverte |
| L'override des montages est régénéré depuis la table | 3/3 | V3, V7, V9 | `scripts/install/test_mcp_lifecycle_query_image.py#test_an_override_edited_by_hand_is_rewritten`, `scripts/install/test_mcp_lifecycle_query_image.py#test_docker_compose_accepts_the_override_with_special_characters`, `scripts/install/test_mcp_lifecycle_query_image.py#test_a_missing_folder_is_omitted_with_a_warning_and_the_start_goes_on` | couverte |
| Retirer un projet Docker retire son montage sans perdre son index | 2/2 (index existant non mesuré) | V3 | `scripts/install/test_mcp_lifecycle_query_image.py#test_remove_project_needs_a_name_and_recreates_the_query_plane`, `minos-domain/src/test/java/com/minos/domain/registry/ProjectPathMappingMountTableTest.java#withoutMountRemovesAKnownNameAndRefusesAnUnknownOne`, relevé Docker Desktop du 2026-11-05 (`RemoveProject` : projet inscrit, `rootAvailable: false`, projet jamais indexé) | partielle |
| Une racine unique migre vers un montage par projet inscrit | 3/3 | V10 | `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#migrationMountsEachProjectOnItsContainerPathAndSkipsTheRootAndDetachedOnes`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#anUnreadableRegistryRefusesTheMigrationBeforeAnyWrite`, `minos-storage/src/test/java/com/minos/storage/local/registry/ProjectMountMigrationTest.java#theMigrationSavesTheSingleRootFileThenWritesTheTable`, `scripts/ci/qualify-docker-upgrade.ps1` (run 41541452830), relevé Docker Desktop du 2026-11-05 (v1.2.0 vers 1.3.0, deux montages, dossier voisin absent) | couverte |
| La migration d'une racine unique stockée dans PostgreSQL est refusée | tous, sans Docker réel ; une valeur échappée ou continuée n'est pas lue par la garde | V10, V13 | `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#aHomeWhoseProjectsAreInPostgresqlIsNotMigratedAndTheRefusalGivesTheRemedy`, `scripts/install/test_docker_script_contexts.py#test_the_migration_is_refused_before_any_change_with_the_remedy`, `scripts/install/test_docker_script_contexts.py#test_another_form_of_the_properties_syntax_is_refused_before_the_settings_are_rewritten`, `scripts/install/test_mcp_lifecycle_query_image.py#PostgresqlMigrationRefusalTests.test_the_refusal_comes_before_any_modification`, `scripts/install/test_mcp_lifecycle_query_image.py#PostgresqlMigrationRefusalTests.test_the_format_is_read_as_the_java_store_reads_it`, `scripts/install/test_mcp_lifecycle_query_image.py#PostgresqlMigrationRefusalTests.test_the_storage_is_read_as_the_java_settings_read_it`, `scripts/install/test_mcp_lifecycle_query_image.py#PostgresqlMigrationRefusalTests.test_a_data_root_the_host_may_not_read_is_refused_by_the_migration_itself` | couverte |
| L'installeur Windows ne demande aucune racine des projets Docker | 2/2 | V7 | `minos-app/src/test/java/com/minos/packaging/DockerProjectsRootIgnoredContractTest.java#installerAsksForNoRootAndNamesTheCommandThatExposesAProject`, `minos-app/src/test/java/com/minos/packaging/DockerProjectsRootIgnoredContractTest.java#scriptsAcceptLegacyParametersWithAWarningAndForwardNoRoot`, parcours de l'assistant du candidat 1.3.0 par le propriétaire le 2026-11-02 | couverte |
| Un dossier de projet dangereux est refusé avant tout montage | 3/3 | V9 | `scripts/install/test_mcp_lifecycle_query_image.py#test_the_profile_is_refused_before_the_bootstrap`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#aDryRunWritesNothingAndARefusedFolderIsNotMounted`, `scripts/install/test_mcp_lifecycle_query_image.py#test_a_dedicated_folder_is_mounted_then_registered` | couverte |
| La qualification interroge le plan de requête sur des données en lecture seule | 2/3 (pas de cas fautif) | — | `scripts/ci/qualify-docker-release.sh#.write-probe` (montage `readonly`, écriture refusée), `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#qualificationQueriesTheMcpServerWithTheDataRootMountedReadOnly` | partielle |
| Le plan de requête Docker fixe le tas de sa JVM en proportion de sa limite mémoire | contrat des fichiers livrés testé ; tas effectif mesuré à la main sur l'image locale sous `--memory 3g` (1 076 Mio), sans test automatique | — | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#theQueryPlaneSetsOneMaxRamPercentageEverywhereAndOnlyThere`, `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#theDefaultQueryHeapGivesAViewBudgetThatHoldsTheHeaviestPersistableView` | partielle |
| pgAdmin est un service optionnel publié sur la seule boucle locale | 4/4 | V4, V8 | `scripts/install/test_mcp_lifecycle_pgadmin.py#test_compose_resolves_no_pgadmin_and_no_port_without_the_profile`, `scripts/install/test_mcp_lifecycle_pgadmin.py#test_compose_resolves_one_loopback_port_with_the_profile`, `scripts/install/test_mcp_lifecycle_pgadmin.py#test_compose_resolves_one_loopback_port_per_optional_service`, `scripts/install/test_mcp_lifecycle_pgadmin.py#test_a_missing_password_file_variable_is_refused_by_name`, `scripts/install/test_mcp_lifecycle_pgadmin.py#test_secrets_come_from_read_only_files_and_never_from_the_environment`, relevé Docker Desktop du 2026-11-13 (seul port publié : `127.0.0.1` vers pgAdmin) | couverte |
| pgAdmin se connecte par un rôle PostgreSQL limité à la lecture | 2/2 | V4 | `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresInspectionRoleTest.java#writesAreRefusedByThePrivilegesOnceTheSessionIsNoLongerReadOnly`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresInspectionRoleTest.java#theRootOfAProjectIsNotReadableWhileItsOtherColumnsAre`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresInspectionRoleTest.java#onlyTheClosedListOfTablesIsReadable` | couverte |
| Retirer pgAdmin ne supprime aucune donnée MINOS | 1/1 | V4 | `scripts/install/test_mcp_lifecycle_pgadmin.py#test_removal_takes_pgadmin_and_the_role_and_nothing_else`, `minos-storage/src/test/java/com/minos/storage/postgresql/PostgresInspectionRoleTest.java#removingTheRoleLeavesTheDataUntouched`, relevé Docker Desktop du 2026-11-13 (après `RemovePgAdmin` : conteneur, volume et rôle absents, 5 lignes de `semantic_documents` inchangées) | couverte |
| Le contrat de l'image de requête publie les seuils de relations calculés | 2/2 | — | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#theResourceLimitsAnnounceTheComputedRelationshipThresholds` | couverte |
| La zone de travail PostgreSQL du plan de requête est dimensionnée pour le nombre déclaré de JVM | 3/3 (mémoire réelle du conteneur non mesurée) | V6 | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#theScratchAreaOfTheQueryRoleHoldsOnePayloadPerDeclaredJvm` | couverte |
| Le réglage de taille de la zone de travail survit à la régénération du fichier d'environnement | 2/2 | V6 | `scripts/install/test_mcp_lifecycle_query_image.py#test_the_scratch_size_is_carried_over`, `scripts/install/test_mcp_lifecycle_query_image.py#test_an_invalid_scratch_size_is_refused_by_name` | couverte |
| Le budget des vues et les caches applicatifs tiennent sous le tas par défaut du plan de requête | 3/3 | V6 | `minos-app/src/test/java/com/minos/packaging/M29DockerQueryImageContractTest.java#theViewBudgetAndTheApplicationCachesFitTheDefaultQueryHeap`, `minos-app/src/test/java/com/minos/packaging/WeightedCacheInventoryTest.java#everyWeightedCacheOfProductionIsBoundedByAHeapShareOrListedWithItsReason` | couverte |
| Les fichiers de distribution Docker ne présentent pas le plan d'administration comme lançant des providers | 3/4 (runtime : `qualify-docker-upgrade.ps1` ne s'exécute que dans la qualification Docker d'une PR concernée, aucun test) | V2 | `minos-app/src/test/java/com/minos/packaging/M29DockerAdministrationContractTest.java#aCommentThatAnnouncesTheLaunchOfProvidersIsRefusedAndNamedByFileAndLine`, `minos-app/src/test/java/com/minos/packaging/M29DockerAdministrationContractTest.java#theShippedFilesDoNotPresentTheAdministrationPlaneAsLaunchingProviders`, `minos-app/src/test/java/com/minos/packaging/M29DockerAdministrationContractTest.java#theProbeServiceIsNotConcernedByTheAdministrationServiceRule`, `scripts/ci/qualify-docker-upgrade.ps1#UNSUPPORTED_BY_BACKEND` | partielle |
| Le journal des services Docker publiés sur la boucle locale est borné | tous (rotation effective sur un conteneur non observée) | V5 | `scripts/quality/test_check_compose_limits.py#test_the_real_repository_is_bounded_and_wired`, `scripts/quality/test_check_compose_limits.py#test_a_published_service_without_logging_is_refused_by_name`, `scripts/quality/test_check_compose_limits.py#test_a_max_size_without_a_max_file_is_refused_naming_the_key`, `scripts/quality/test_check_compose_limits.py#test_a_driver_other_than_json_file_without_a_size_is_refused` | couverte |
| Un écart de collation ou d'extension du PostgreSQL géré est signalé | tous, par une doublure de `docker` ; requête jouée aussi sur un conteneur de test à versions altérées, hors de la CI | V11 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_stale_collation_is_reported_with_both_versions_and_the_section`, `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_stale_vector_extension_is_reported_with_both_versions`, `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_equal_versions_print_no_version_warning`, `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_failed_read_is_said_without_its_message_and_does_not_fail_the_action`, `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_without_a_managed_postgresql_no_query_is_sent` | couverte |
| Le retrait d'un montage nomme les projets encore inscrits | 3/3 (aucun Docker réel) | V3, V12 | `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#removingAMountNamesTheProjectsStillRegisteredUnderIt`, `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#anUnreadableRegistryIsReportedWithoutAPathAndTheMountStaysRemoved`, `minos-cli/src/test/java/com/minos/cli/DockerRuntimeBootstrapTest.java#projectsStoredInPostgresqlAreReportedAsNotListed`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#removingAMountNamesTheProjectsUnderIt`, `minos-application/src/test/java/com/minos/application/ProjectPathMappingServiceTest.java#aRemovalStandsWhenTheProjectsCannotBeListed`, `minos-storage/src/test/java/com/minos/storage/local/registry/ProjectMountMigrationTest.java#aTableListsTheProjectsOfItsMountsAndThoseNoMountExposes` | couverte |
| Le guide utilisateur décrit un seul backend MCP actif et aucune racine des projets | 3/3, par `git grep` et relecture (aucun test automatique ; écran d'un installeur construit non vérifié) | — | `docs/user/mcp.md`, `docs/user/production-installation.md`, `docs/user/README.md`, `docs/user/docker-runtime.md`, comparés à `packaging/windows/minos-installer.iss.template#McpModePage` et `packaging/windows/minos-installer.iss.template#ShouldSkipPage` | partielle |
| La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL | tous, par les contrôles purs ; script exécuté une fois sous Docker Desktop, exécution dans la CI à venir | V8, V14, V15 | `scripts/ci/test_docker_explorer_checks.py#CommandTest.test_a_conforming_service_passes_and_keeps_clean_evidence`, `scripts/ci/test_docker_explorer_checks.py#StorageTest.test_an_index_in_postgresql_passes`, `scripts/ci/test_docker_explorer_checks.py#StorageTest.test_an_index_elsewhere_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ReadsTest.test_the_detail_keeps_its_content_and_announces_the_missing_source`, `scripts/ci/test_docker_explorer_checks.py#CommandTest.test_an_empty_index_fails_and_is_named`, `scripts/ci/test_docker_explorer_checks.py#ReadsTest.test_an_accepted_call_is_refused`, `minos-app/src/test/java/com/minos/packaging/M29DockerReleaseCiGateContractTest.java#theQualificationProvesTheExplorerServiceOfTheShippedComposeFile` | partielle |
| La qualification de l'explorateur échoue sur une exposition élargie | tous, par les contrôles purs ; configuration livrée et rafale relevées une fois sous Docker Desktop, exécution dans la CI à venir | V8, V15 | `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_the_shipped_configuration_passes`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_a_port_bound_elsewhere_than_the_loopback_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_writable_data_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_a_writable_root_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_capabilities_are_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_new_privileges_are_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_an_unbounded_journal_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_a_published_postgresql_port_is_refused`, `scripts/ci/test_docker_explorer_checks.py#ExposureTest.test_an_absent_field_is_a_refusal`, `scripts/ci/test_docker_explorer_checks.py#BurstTest.test_a_burst_that_is_served_or_written_is_refused` | partielle |
| Le jeton de l'explorateur n'apparaît pas dans les preuves de qualification | tous | V15 | `scripts/ci/test_docker_explorer_checks.py#SecretsTest.test_the_kept_journal_carries_a_mark_instead_of_the_token`, `scripts/ci/test_docker_explorer_checks.py#SecretsTest.test_a_secret_left_in_a_file_is_refused_without_repeating_it`, `scripts/ci/test_docker_explorer_checks.py#CommandTest.test_a_secret_already_in_the_evidence_fails_and_its_file_is_removed`, `scripts/ci/test_qualify_docker_explorer.py#QualificationTest.test_the_secrets_are_neither_arguments_nor_output_nor_evidence` | couverte |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E5 | La garde contrôle 10 commandes (`cc`, `rustc`, `npm` en plus des 7 de la spec) | `scripts/ci/qualify-docker-release.sh#ABSENT_FROM_QUERY_IMAGE` | Aucun : sur-ensemble conforme |
| E6 | L'exigence dit « avant tout appel à Docker » ; le refus « image qui n'en est pas une » vient après `docker image inspect` (le scénario dit seulement « sans démarrer de conteneur ») | `docker/scripts/mcp-lifecycle.ps1#Assert-QueryImagePlane` | [Question] Énoncé de l'exigence plus strict que son scénario ; à préciser |

## Questions ouvertes

- Le scénario de mise à niveau n'est exercé que par `workflow_dispatch` et la promotion de release, pas par
  chaque PR : est-ce la couverture voulue ?
- Aucun test n'injecte une image dont une lecture écrirait sur le montage : faut-il un cas fautif explicite ?
- Le maintien d'un index existant après `RemoveProject` n'est mesuré que par `rootAvailable: false` : le plan
  d'administration Docker n'indexe pas, donc aucun index réel n'a pu être produit pour le vérifier.
- Un runtime dont les projets sont dans PostgreSQL géré et qui monte encore une racine unique n'est pas migré
  (limite déclarée) : faut-il prévoir un inventaire par `minos-admin` ?
