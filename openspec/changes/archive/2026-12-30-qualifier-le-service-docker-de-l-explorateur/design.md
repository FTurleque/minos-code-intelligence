**Profil :** complet — un script de qualification et un workflow changent.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Distribution » (`scripts/ci`, `.github/workflows/docker-release-validation.yml`, tests de contrat de `minos-app`).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Aucune commande Docker n'a été exécutée pour rédiger ce changement.

| Fait | Preuve |
|---|---|
| Profil `explorer`, image de requête, port `127.0.0.1` identique dedans et dehors | `docker/compose-mcp.connected.yaml:114-115`, `:123`, `:157-158` |
| Données en lecture seule, racine en lecture seule, aucune capacité, pas de nouveaux privilèges | même fichier, `:145-149`, `:159`, `:164-165` |
| Le backend n'est pas dans le Compose : il vient de `config/minos.properties` du dossier de données, sinon c'est `local` | `docker/scripts/configure-m30-docker-services.ps1:444-458` ; `StorageBackendConfiguration.resolve` |
| `minos-admin` ne monte aucun projet | `docker/compose-mcp.connected.yaml:196-204` |
| Journal `json-file`, `1m`, deux fichiers | même fichier, `:117-121` |
| PostgreSQL du profil `postgresql`, sans port, image épinglée par empreinte, volume externe | même fichier, `:353-388`, section `volumes` |
| Le point de montage de la zone de travail PostgreSQL est créé par le plan d'administration | même fichier, `:89-95` |
| La qualification construit les deux images, puis les supprime à sa sortie | `scripts/ci/qualify-docker-release.sh:49-59`, `:76-81` |
| Elle importe déjà un index SCIP de fixture sans exécuter de provider | même script, `:306-326` |
| Le workflow précharge les images épinglées connecté à Docker Hub, puis se déconnecte avant tout script du dépôt | `.github/workflows/docker-release-validation.yml:53-62` |
| Les preuves de `target/qualification/docker-release/` sont conservées 30 jours, même en échec | même workflow, `:103-110` |
| L'adresse et le jeton sont écrits au démarrage dans le journal du conteneur | `docs/user/docker-runtime.md`, section « Service optionnel `minos-explorer` » |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Service livré sans qualification | `docker/compose-mcp.connected.yaml` | `docs/user/docker-runtime.md`, « Limites connues » | Ce changement |
| Bornes du journal contrôlées dans le fichier, pas sur un conteneur | `check-compose-limits.py` | AUD-SEC-02, tâche archivée 4.3 | Deuxième exigence |

## Exigences couvertes

- distribution-docker › La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL : D1, D2, D3, D6.
- distribution-docker › La qualification de l'explorateur échoue sur une exposition élargie : D4.
- distribution-docker › Le jeton de l'explorateur n'apparaît pas dans les preuves de qualification : D5.

## Objectifs et non-objectifs

Objectif : prouver le service tel qu'il est livré. Non-objectif : changer le fichier Compose ; si un contrôle échoue sur la configuration livrée, la correction se fait ici et se dit dans la proposition.

## Responsabilités et frontières des composants

- `scripts/ci/qualify-docker-explorer.sh` (nouveau) : prépare, démarre, appelle, nettoie. Reçoit les deux images déjà construites.
- `scripts/ci/docker_explorer_checks.py` (nouveau, bibliothèque standard) : juge les réponses HTTP, les descriptions `docker inspect` et les preuves. Aucun appel à Docker.
- `scripts/ci/qualify-docker-release.sh` : appelle le premier après la requête MCP, avant l'écriture de `qualification.json`. Un signal qu'il reçoit est transmis, et les images ne sont supprimées qu'ensuite.
- `scripts/ci/test_qualify_docker_explorer.py` (nouveau) : le déroulement et le nettoyage du script, avec un faux `docker`.

## Modèle de domaine et invariants

Non applicable : aucun type du produit.

## Traitements et interactions

1. Dossier de données et mot de passe aléatoire dans l'espace temporaire du script ; `.env` complet, avec `MINOS_SEMANTIC_PROVIDER=local-hash`, projet Compose et volumes propres à l'exécution.
2. `minos-data-bootstrap`, puis, par un conteneur ponctuel au compte `10001`, le mot de passe dans `secrets/postgres.password` et `config/minos.properties` avec les clés de l'installeur : `minos.storage.backend=postgresql`, `minos.semantic.provider=local-hash`, `minos.postgres.managed=true`, `minos.postgres.url=jdbc:postgresql://minos-postgres:5432/minos`, `minos.postgres.user=minos`, `minos.postgres.passwordFile=secrets/postgres.password`, `minos.postgres.schema=minos`. Enfin `minos-postgres`, jusqu'à l'état sain.
3. Par `docker compose run --rm --volume <fixture>:/workspace/projects/typescript-modules:ro minos-admin` : `project add`, `import-scip`, `ide semantic-index-sync`. Ce montage ponctuel n'est ajouté ni au fichier Compose ni à `minos-explorer`.
4. `minos-explorer` ; attente bornée de la ligne d'adresse, lecture du jeton en mémoire.
5. Lectures, refus, rafale, configuration, comparaison du total avec PostgreSQL (D6), contrôle des preuves. L'emplacement de l'index est relevé dès la fin de l'étape 3 : voir « Exécution relevée ».
6. Nettoyage à toute sortie du script, `SIGINT` et `SIGTERM` compris. Un `SIGKILL` ne se rattrape pas : les noms propres à l'exécution permettent alors un nettoyage à la main.

## États et transitions

Non applicable : les états sont ceux des conteneurs, suivis par Compose.

## Contrats d'interface

`qualify-docker-explorer.sh <image admin> <image requête> <dossier de preuves>` ; code 0 seulement si tous les contrôles réussissent. `qualification.json` gagne un champ `explorer` valant `PASS`.

## Persistance et intégrité

Rien n'est conservé hors des preuves. Volume, réseau, conteneurs et dossier de données sont propres à l'exécution, et supprimés. Le volume PostgreSQL est externe au Compose : `docker compose down --volumes` ne le retire pas, le script le supprime par son nom. Le cache de construction, commun au poste, n'est pas purgé.

## Transactions, concurrence et idempotence

Le nom du projet Compose porte le commit et l'identifiant du processus : deux exécutions ne partagent rien. Le port est choisi libre au lancement.

## Sécurité et isolation

- Le jeton et le mot de passe passent par l'entrée standard ou l'environnement du processus Python, jamais par un argument (D5).
- Le mot de passe est créé dans le dossier de données par un conteneur au compte `10001`, avec des droits privés, comme l'exige le produit.
- Le conteneur garde une route sortante : limite acceptée, non contrôlée ici.
- Ne sont pas contrôlés non plus, faute d'exigence : un montage en lecture seule de plus, le profil seccomp, l'espace de processus (`PidMode`) et les périphériques (`Devices`) du conteneur.
- Le retrait du jeton dépend de la ligne d'adresse du journal : si elle en a disparu (rotation), une copie isolée du jeton n'est pas reconnue. Le jeton ne vit que le temps du conteneur.

## Erreurs et reprise

Toute étape qui échoue arrête la qualification avec son nom. Les journaux des conteneurs sont alors conservés, jeton retiré. Une attente a une limite de temps ; la dépasser est un échec.

## Observabilité

Preuves : `explorer-checks.json` (chaque contrôle et son résultat), `explorer-inspect.json` réduit aux champs jugés, `explorer.log` au jeton retiré.

## Performance et mesure

Aucun seuil. La durée ajoutée au workflow est relevée à la première exécution, après le push ; sa limite est de 90 minutes.

## Compatibilité, migration et retour arrière

Aucun effet sur une installation. Retour arrière : retirer l'appel du script.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel fichier fait quoi dans la qualification ? | Distribution, Qualité et gouvernance | distribution-docker › La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL | `docs/architecture/diagrams/capacites/distribution-docker.md`, nouvelle vue |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : script et workflow ; la vue d'activité la remplace | | | |
| Activité ou décision | flowchart (activité) | Qu'est-ce qui fait échouer la qualification ? | Distribution | les trois exigences | même dossier, nouvelle vue |
| Domaine | classDiagram (UML) | Non applicable : aucun type du produit | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état tenu | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format persisté | | | |
| Packages | flowchart (packages) | Non applicable : aucun module touché | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande du produit | | | |
| Déploiement | flowchart (déploiement) | Quels conteneurs, réseaux et ports sont démarrés ? | Distribution | distribution-docker › La qualification de l'explorateur échoue sur une exposition élargie | même dossier, V8 complétée |
| Contexte externe | flowchart (contexte) | Non applicable : Docker Hub est déjà employé par ce workflow | | | |

### Quel fichier fait quoi dans la qualification ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : distribution-docker › La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL

```mermaid
flowchart LR
  workflow["docker-release-validation.yml"] --> release["qualify-docker-release.sh"]
  release -->|"images construites"| explorer["qualify-docker-explorer.sh"]
  explorer --> compose["compose-mcp.connected.yaml"]
  explorer --> checks["docker_explorer_checks.py"]
  tests["test_docker_explorer_checks.py, job invariants"] --> checks
  contrat["M29DockerReleaseCiGateContractTest"] -. "vérifie l'appel" .-> release
  explorer --> preuves["target/qualification/docker-release"]
```

### Qu'est-ce qui fait échouer la qualification ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : distribution-docker › La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL ; La qualification de l'explorateur échoue sur une exposition élargie ; Le jeton de l'explorateur n'apparaît pas dans les preuves de qualification

```mermaid
flowchart TB
  a["PostgreSQL sain, index local-hash demandé"] --> l{"documents lisibles dans PostgreSQL, aucun index local ?"}
  l -->|"non"| ko
  l -->|"oui"| b["minos-explorer démarré"]
  b --> c{"adresse lue avant la limite ?"}
  c -->|"non"| ko["échec nommé, journaux sans jeton"]
  c -->|"oui"| d{"page, liste non vide, détail, voisins, recherche ?"}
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

### Quels conteneurs, réseaux et ports sont démarrés ?

Type : flowchart (déploiement, adaptation UML) · Portée : cible, configuration existante · Exigences : distribution-docker › La qualification de l'explorateur échoue sur une exposition élargie

```mermaid
flowchart LR
  subgraph hote["Runner Linux"]
    client["contrôles HTTP"]
    port["127.0.0.1, port choisi"]
    donnees[("dossier de données")]
    subgraph ingress["réseau minos-explorer-ingress"]
      explorer["minos-explorer"]
    end
    subgraph runtime["réseau interne minos-runtime"]
      postgres["minos-postgres, aucun port publié"]
      admin["minos-admin, ponctuel"]
    end
  end
  client --> port --> explorer
  explorer -->|"lit l'index"| postgres
  admin -->|"importe et indexe"| postgres
  donnees -->|"lecture seule"| explorer
  donnees -->|"écriture"| admin
```

`minos-explorer` est aussi raccordé à `minos-runtime`, par lequel il joint PostgreSQL.

## Décisions

### D1 — Employer le vrai fichier Compose

[Décision de conception] Un `docker run` équivalent prouverait une copie. Les volumes et le `.env` sont propres à l'exécution.

### D2 — Rester dans le workflow de release

[Décision de conception] Les images y sont déjà construites. Il reste non exigé pour fusionner ; une panne de registre ne bloque pas `main`.

### D3 — Un index `local-hash` sur une fixture importée

[Décision de conception] Sans réseau, sans modèle et sans provider, déjà importée par la qualification.

### D4 — Juger ce que Docker applique, par des fonctions pures

[Décision de conception] Les gates lisent le fichier Compose ; ici on lit `docker inspect`. Les fonctions sont testées sur des descriptions fautives, dans le job des invariants : le chemin d'échec est prouvé sans démarrer de conteneur dangereux.

### D5 — Le jeton reste en mémoire

[Décision de conception] Il ouvre l'API tant que le conteneur vit, et les preuves sont téléchargeables. Le retrait se fait avant l'écriture ; la recherche finale vérifie le résultat.

### D6 — Prouver où est l'index

[Décision de conception] Une configuration perdue donnerait un index local et des lectures toutes réussies. La qualification compte donc les lignes de `semantic_documents` du schéma `minos` par `psql` dans le conteneur `minos-postgres`, et relève les fichiers de `semantic-index/` du dossier de données. `docker_explorer_checks.py` compare ces valeurs au total de l'explorateur ; une valeur absente ou illisible est un échec. Les deux relevés précèdent le démarrage de l'explorateur, qui n'écrit rien : un index resté local arrête la qualification avec ce motif, avant un démarrage que Docker refuserait pour une autre raison.

## Qualification des capacités

Ce changement livre l'outil de qualification et garde le service **non qualifié**. Une exécution verte du workflow permettra de proposer « qualifié sous Linux, PostgreSQL géré, `local-hash` » ; l'écrire revient au propriétaire, parce qu'ARCH-0082 accepte la sortie réseau du conteneur « le service restant optionnel et non qualifié ». Docker Desktop pour Windows et Ollama restent « non qualifiés » sans relevé.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Limite de téléchargement de Docker Hub | l'image PostgreSQL est préchargée dans le pas existant, connecté ; son nom est lu dans le Compose par une étape antérieure à la connexion |
| Des fichiers du compte `10001` ne peuvent pas être supprimés par le runner | nettoyage par un conteneur ponctuel |
| Attente instable | conditions observées (état sain, ligne d'adresse), jamais une pause fixe |

## Vérification

`python scripts/ci/test_docker_explorer_checks.py -v` ; `./mvnw -B -ntp -pl minos-app -am test "-Dtest=M29Docker*" "-Dsurefire.failIfNoSpecifiedTests=false"` ; exécution du script sous WSL avec Docker si possible. Le workflow est vérifié après la fusion.

### Exécution relevée le 2026-12-30

**Sous WSL avec Docker : non exécuté.** L'intégration de Docker Desktop n'est pas active dans la distribution Ubuntu du poste : il n'y a pas de `/var/run/docker.sock`. L'activer change un réglage du poste.

**Sous Git Bash avec Docker Desktop (29.10.2, Compose v5.8.1)**, sans changer le script :

| Essai | Résultat |
|---|---|
| Script du dépôt | code 0, 19 contrôles réussis, 32 à 40 s ; 42 documents dans PostgreSQL et dans l'explorateur ; preuves relues, ni jeton, ni mot de passe, ni chemin du poste |
| Sans `ide semantic-index-sync` | échec : `read.documents: the list of documents is empty (total: 0)` |
| `config/minos.properties` sans `minos.storage.backend` | échec : `storage.postgresql: the index is not in PostgreSQL: the data directory has 2 file(s) of a local semantic index` |
| Copie du Compose aux données inscriptibles, sans `cap_drop` ni journal borné | échec, les trois contrôles nommés |
| `SIGTERM` pendant trois étapes | code 143 ; aucun conteneur, volume, réseau ni dossier de l'exécution |

Les images d'essai viennent des images 1.3.0 locales, dont le jar est remplacé par celui de ce commit : la 1.3.0 n'a pas la commande `explorer`. Aucune image n'a été téléchargée. Ces essais ne prouvent ni un hôte Linux, ni les droits réels du compte `10001` sur le dossier du runner.

**Signaux sous Linux** : `scripts/ci/test_qualify_docker_explorer.py`, exécuté sous WSL, envoie `SIGINT` puis `SIGTERM` au vrai script pendant quatre étapes, avec un faux `docker` qui tient l'inventaire. Rien de l'exécution ne reste ; les images reçues et les ressources des autres sont intactes.

**Sans configuration PostgreSQL, l'explorateur ne démarre pas** sur un dossier de données neuf : le point de montage `postgresql-snapshot-scratch` n'existe pas. L'emplacement de l'index est donc relevé avant ce démarrage, pour que l'échec nomme sa cause.

## Documentation durable à mettre à jour

- `docs/user/docker-runtime.md`, limites du service ; `docs/user/semantic-explorer.md`, matrice et renvoi au runtime Docker ; `docs/developer/quality-gates.md`.
- `docs/architecture/diagrams/capacites/distribution-docker.md` : trois vues, traçabilité.
- `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md` (étape 8), `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| distribution-docker › La qualification de l'image de release éprouve l'explorateur sur un index PostgreSQL | les six scénarios | D1, D2, D3, D6, activité | 1.1, 1.2, 2.1, 2.2, 2.4 | `test_docker_explorer_checks.py` : `CommandTest`, `ReadsTest`, `StorageTest` ; `M29DockerReleaseCiGateContractTest` ; exécution relevée ; dans la CI : après la fusion |
| distribution-docker › La qualification de l'explorateur échoue sur une exposition élargie | Configuration livrée ; Rafale de requêtes refusées | D4, déploiement | 2.2 | `ExposureTest.test_the_shipped_configuration_passes`, `BurstTest` ; exécution relevée ; dans la CI : après la fusion |
| même exigence | Port publié sur toutes les interfaces ; Durcissement retiré | D4 | 1.1, 1.2 | `ExposureTest`, un test par écart et `test_an_absent_field_is_a_refusal` |
| distribution-docker › Le jeton de l'explorateur n'apparaît pas dans les preuves de qualification | les deux scénarios | D5 | 1.1, 1.2, 2.2 | `SecretsTest`, `CommandTest.test_a_secret_already_in_the_evidence_fails_and_its_file_is_removed`, `test_qualify_docker_explorer.py` ; exécution relevée |

## Questions ouvertes

Aucune.
