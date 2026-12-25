# État de l'audit au 25 décembre 2026

Vérification de l'audit du 15/11 sur `origin/main` au commit `641f638a` (PR #942), 245 fichiers modifiés depuis la vérification du 23/12 au soir (`1b44da71`) : sprint 21 (PR #937, quatre changements archivés le 2026-12-24 pour AUD-DEP-22, AUD-TST-25, AUD-QUA-31, AUD-QUA-32), que le mainteneur a fermé lui-même dans `findings.json` (PR #942, « non revérifié par l'auditeur ») ; sprint 22 de la campagne AUDIT-S21-S22 et ses suites (refus nommés du pointeur actif, de la migration PostgreSQL et de la chaîne d'audit hébergée ; version des documents sémantiques et refus d'écriture par un MINOS de schéma 6 ; BE-0089 remplace BE-0031 ; ports annoncés et corpus du banc ; installation native de scip-java refusée sous Windows) ; garde du push forcé par refspec `+` (PR #932) ; migration PostgreSQL refusée avant l'écriture d'Install (PR #931) ; vues UML des 23 capacités ; AGENTS.md, CLAUDE.md et configuration IA (PR #938). Le suivi du mainteneur ([`SUIVI.md`](../../SUIVI.md)) et ses fermetures ont été confrontés au code par quatre vérificateurs indépendants : gates et garde-fous d'agent, code Java, Docker et scripts, documentation et suivi. Gates rejoués dans des copies versionnées : `run_gates.py --fast` 33 sur 33, série complète 97 sur 97 (hors scripts `.ps1`), auto-tests verts, `openspec validate --all --strict` 23 sur 23, 227 diagrammes Mermaid lus sans erreur. Build Maven complet `mvnw verify` sur le poste du mainteneur (JDK 21, Windows) : **BUILD SUCCESS** en 41 min, 15 modules, 5 232 tests, 0 échec, 0 erreur, 386 ignorés. **Non rejoués ce jour** : CLI Archgate, tests PowerShell (pwsh absent, dont les refus de la PR #931), démon Docker, tests Windows, migration PostgreSQL réelle avec pgvector, CI sur GitHub et numéros de PR.

## Bilan

| Statut | 23/12 soir | 25/12 |
|---|---:|---:|
| Fermé | 38 | 39 |
| Fermé avec réserve | 73 | 76 |
| Partiel | 0 | 0 |
| Ouvert | 4 | 4 |
| Info | 11 | 11 |

Sur 119 constats à traiter : **115 fermés** (39 sans réserve), 0 partiel et 4 ouverts. **4 restent à traiter**, tous Faibles et tous nouveaux ce jour, rangés au sprint 23. Les quatre constats du sprint 21, fermés par le mainteneur, sont confirmés fermés, mais avec réserve. AUD-QUA-15 et AUD-QUA-22 passent en « Fermé » (le suivi a ses blocs « État au » du 24 et du 25/12) ; AUD-SEC-02 reçoit une réserve (la borne de 1 Mio des journaux n'est gardée par aucun gate). Toutes les autres fermetures tiennent. Les 11 constats Info tiennent tous.

## Notes par axe

Même barème, calculé sur les constats non fermés. Une note de 100 dit qu'il ne reste aucun constat ouvert sur l'axe, pas que l'axe est sans défaut : les réserves des 76 fermetures « avec réserve » ne sont pas comptées, et la performance n'est mesurée qu'en mémoire.

| Axe | 15/11 | 17/11 | 19/11 | 20/11 | 25/11 | 27/11 | 29/11 | 02/12 | 06/12 | 13/12 | 15/12 | 16/12 | 19/12 | 23/12 | 23/12 soir | 25/12 | Fermés | Reste |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---|
| Sécurité | 95 | 100 | 100 | 99 | 99 | 100 | 99 | 95 | 99 | 100 | 99 | 99 | 99 | 98 | 100 | 99 | 14 / 15 | 1 faible |
| Qualité | 89 | 98 | 100 | 100 | 99 | 98 | 98 | 97 | 96 | 97 | 98 | 99 | 98 | 97 | 98 | 97 | 28 / 31 | 3 faible |
| Tests | 84 | 96 | 100 | 99 | 99 | 99 | 100 | 99 | 99 | 99 | 98 | 98 | 98 | 97 | 99 | 100 | 22 / 22 | rien |
| Architecture | 85 | 85 | 95 | 95 | 96 | 98 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 19 / 19 | rien |
| Performance | 79 | 90 | 99 | 99 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 14 / 14 | rien |
| Dépendances | 91 | 98 | 99 | 99 | 96 | 97 | 100 | 100 | 99 | 100 | 100 | 100 | 100 | 98 | 99 | 100 | 18 / 18 | rien |

## Confirmé par rejeu

- `run_gates.py --fast` 33 sur 33 et série complète 97 sur 97 (hors scripts `.ps1`) dans quatre copies versionnées de `641f638a` ; auto-tests verts (dont 143 pour `check-workflow-pins`, 45 pour `check-archived-change-links`, 53 pour `check-capability-dossiers`, 87 pour la garde Bash) ; `check-agent-memory` rc=0 ; `openspec validate --all --strict` 23 sur 23 ; 227 blocs Mermaid des vues de capacités lus sans erreur par l'analyseur Mermaid 11.
- **AUD-DEP-22** : les trois mutations du constat et les variantes (`save-always`, `actions/cache/save`, nouveau workflow sans `cache-read-only`, second job qui écrit dans `release-windows.yml`, exception périmée) échouent ; le gate du 23/12 laissait passer les trois premières ; 12 mutants du code ajouté tués ; `supply-chain.md:274-278` à jour.
- **AUD-TST-25** : les cinq zones de l'action et l'exclusion des audits datés sont tenues par l'auto-test (`test_check_archived_change_links.py:224-231`). **AUD-QUA-32** : une citation `fichier:ligne` est refusée dans un tableau comme dans une liste, ainsi que `:12-14`, `:12:5`, `#L12`, `#L12-L14`, que le gate du 23/12 acceptait ; pas de faux positif sur heures, URL, ports et images.
- **AUD-QUA-31** : `docs/project/sprints/README.md` nomme le générateur (plugin FURY, hors dépôt) et dit ce que valent « Intégré localement » et « CI et fusion non vérifiées » ; l'état écrit dans les tableaux SPR-19 à SPR-22 et des suites est juste au HEAD.
- **Sprint 22 et suites** : version des documents sémantiques comparée et écrite avec chaque index (`SemanticIndexService:106-111`, `:188-190`) ; refus d'écriture par un MINOS de schéma 6, fail-closed (colonne v7 `NOT NULL` sans défaut : l'écriture de la v6, rejouée sur PostgreSQL 16, échoue en 23502 et la transaction est annulée) ; refus nommés sans chemin absolu (`active.pointer`, chaîne d'audit altérée, version de l'étape de migration) ; installation native de scip-java refusée sous Windows avant tout téléchargement (`ManagedScipProviderRuntimeManager:347`) ; BE-0089 reprend BE-0031 à l'identique hors point 6.
- **Hors campagne** : la garde refuse les refspecs `+main`, `+HEAD:main`, `+refs/heads/x:refs/heads/main`, leurs formes PowerShell et la suppression `:main` (#932) ; la garde de migration de `mcp-lifecycle.ps1:1228-1230` passe avant le renommage du compose et la sonde Docker (#931) ; seuls minos-explorer et pgAdmin publient un port, sur 127.0.0.1, ce que `ComposeShapeTests` (rejoué avec `docker compose config`) tient ; configuration IA (#938) sans règle affaiblie ni renvoi cassé.

## Désaccords avec le suivi

- **Fermeture du sprint 21 par le mainteneur** : la PR #942 passe AUD-DEP-22, AUD-TST-25, AUD-QUA-31 et AUD-QUA-32 en « Fermé » dans `findings.json`, avec la mention « non revérifié par l'auditeur » ; la vérification les confirme fermés, mais avec réserve pour les quatre : un `actions/cache/save` hors `pull_request` passe (AUD-DEP-22), cinq zones des documents courants peuvent sortir du contrôle des liens sans rougir l'auto-test (AUD-TST-25), le générateur des tableaux est hors du dépôt (AUD-QUA-31), `chemin#<nombre>` et un lien `[x](chemin#L12)` passent (AUD-QUA-32). `sprints.md`, `sprints-meta.json` et le README de l'audit disaient encore « Ouvert » : remplacés ici.
- **BE-0089** : l'ADR accepté le 24/12 dit que `check-semantic-retrieval-consistency.py` n'est lancé que par les run-final M23/M24 et qu'aucun workflow ne l'exécute, alors que `pr-ci.yml:368` le lance à chaque PR (AUD-QUA-34).
- **Refus de migration (#931)** : la documentation (`docker-runtime.md:119`, `troubleshooting.md:245-248`, spec `distribution-docker:180,185`) promet un refus « avant toute modification » sans condition, alors que si l'hôte ne lit pas la racine de données, ou pour une forme non canonique de `formatVersion`, le refus tombe après la copie du compose, du `.env` et le bootstrap des données (AUD-QUA-33).
- **Règle des secrets** : la règle `env:` de `check-workflow-pins.py` juge le nom de la variable, pas le secret référencé (AUD-SEC-23).
- **Index des capacités** : `capacites/README.md:23` et `:33` donnent 10 et 11 diagrammes au lieu de 15 et 12 (AUD-QUA-35). Trois dossiers modifiés le 24/12 gardent un en-tête antérieur (réserve d'AUD-ARC-16, réduite).

## Constats qui ont changé de statut depuis le 23/12 au soir

Statut du 23/12 au soir : celui de l'auditeur. Le dépôt porte « Fermé » pour les quatre constats du sprint 21, par décision du mainteneur du 25/12.

| ID | Sév. | 23/12 soir | 25/12 | PR | Réserve |
|---|---|---|---|---|---|
| AUD-SEC-02 | Faible | Fermé | Fermé avec réserve | réserve nouvelle : check-compose-limits n'exige qu'une taille avec unité | Nouvelle, mesurée : la borne de 1 Mio documentée (docker-runtime.md, « deux fichiers d'un mégaoctet au plus ») n'est gardée par aucun gate Python ; 100m ou 10g passent. Le comportement du code n'a pas régressé. |
| AUD-QUA-15 | Faible | Fermé avec réserve | Fermé | blocs « État au » du 24 et du 25/12 du suivi | — |
| AUD-QUA-22 | Faible | Fermé avec réserve | Fermé | blocs « État au » du 24 et du 25/12 du suivi | — |
| AUD-DEP-22 | Faible | Ouvert | Fermé avec réserve | PR #937 (tenir-la-regle-d-ecriture-du-cache-maven), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici | (1) actions/cache ou actions/cache/save dans un workflow non déclenché par pull_request (push sur main, workflow_dispatch) n'est pas lu : un save sous la clé de setup-java passe (rc=0), seule la forme setup-java est tenue ; le texte « Garde » de supply-chain.md:278 borne bien la règle aux workflows pull_request, mais « Un seul job écrit, sauf une exception nommée » (:274) est plus large. (2) L'exception release-windows reste acceptée si le workflow gagne un déclencheur pull_request (rc=0) ; écriture alors cloisonnée à la référence de la PR. (3) Le comportement réel de GitHub (entrée non réécrite, release qui n'écrit que si l'entrée manque) n'est pas mesurable hors ligne. |
| AUD-QUA-31 | Faible | Ouvert | Fermé avec réserve | PR #937 (dire-ce-que-valent-les-tableaux-de-sprint), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici | Le texte vient du mainteneur, qui ferme sans réserve tout en écrivant « aucun gate ne compare un tableau à l'état réel » (findings.json, vérification 25/12). Restent verts sur copie (run_gates --fast 33/33) : retirer la phrase qui nomme FURY de sprints/README.md, éditer un tableau à la main (« Intégré localement » -> « Fusionné ») et nommer un changement inexistant dans un manifeste et son tableau. Le générateur reste hors dépôt : un tableau ne peut être ni régénéré ni contrôlé depuis le dépôt. Le volet « éventuellement un gate » de l'action est écarté par la proposition archivée (une branche de sprint ne porte que ses changements). |
| AUD-QUA-32 | Faible | Ouvert | Fermé avec réserve | PR #937 (citer-les-preuves-de-dossier-par-membre), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici | (1) `chemin#<nombre>` sur un fichier sans lecteur de définitions (.ps1, .yml, .xml, .md) passe : member_problem (:459-463) se replie sur une recherche de mot entier, et un nombre court figure presque toujours dans le fichier (`docker/scripts/mcp-lifecycle.ps1#12`, `pom.xml#1`, `.github/workflows/pr-ci.yml#12` -> rc=0) ; la docstring ne le déclare pas. (2) Non lus, dont une partie déclarée (:32-35) : `fichier, ligne 12`, `fichier: 12`, `fichier(12)`, la ligne sans accents graves ; non déclarés : lien Markdown `[x](chemin#L12)` et `<code>chemin:12</code>` -> rc=0. |
| AUD-TST-25 | Faible | Ouvert | Fermé avec réserve | PR #937 (fixer-le-perimetre-des-liens-courants), archivé le 2026-12-24 ; fermé par le mainteneur le 25/12 (PR #942), revérifié ici | Les zones courantes non nommées par l'auto-test restent sans protection : ajouter à HISTORY .claude/skills/, .claude/commands/, .claude/agent-memory/, docs/project/research/, docs/architecture/diagrams/ ou docs/project/README laisse les 45 tests verts (mutants survivants), alors que le gate les lit aujourd'hui. |

## Constats nouveaux (sprint 23) : 4

Identifiants vérifiés libres dans le dépôt.

**AUD-SEC-23** (Faible, Sécurité) — La règle des secrets d'`env:` de job ou de workflow juge le nom de la variable, pas le secret : `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une clé que ENV_ENTRY ne lit pas hérite du nom autorisé de la ligne précédente

- Preuve : scripts/quality/check-workflow-pins.py:170 JOB_ENV_SECRET_ALLOWED = {DOCKERHUB_USERNAME}, :632 `if name not in JOB_ENV_SECRET_ALLOWED` (nom de l'entrée), :575-579 (une ligne qui ne correspond pas à ENV_ENTRY garde `entry_name` de l'entrée précédente) ; docstring :29-30 et docs/developer/supply-chain.md:305 promettent « ne référence de secret, hors DOCKERHUB_USERNAME ». Rejoué sur copie git-initialisée de 641f638a, workflow pull_request dont le job lance ./mvnw : `env: DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` -> check-workflow-pins rc=0 (et check-ci-wiring rc=0) ; après une ligne DOCKERHUB_USERNAME, `SONAR.TOKEN: …`, `"SONAR TOKEN": …`, clé complexe `? SONAR_TOKEN` / `: …`, clé échappée `"SONAR\u005FTOKEN"` et valeur multi-ligne `DOCKERHUB_USERNAME: >-` puis `${{ secrets.SONAR_TOKEN }}` -> 0 violation (find_secret_violations). Le correctif #937 (ENV_ENTRY :172 qui lit une clé entre guillemets) tue la forme `"SONAR_TOKEN":` (rc=0 au 1b44da71, refus au 641f638a ; mutant « ENV_ENTRY d'avant » -> 4 échecs) mais pas ces formes voisines. Préexistant (même résultat sur 1b44da71) ; absent de findings-23s.json.
- Impact : Défense en profondeur : un jeton remonté au niveau du job d'un workflow pull_request est donné à chaque étape, code de la PR compris, sans que le gate le voie si la ligne porte le nom autorisé ou suit une entrée autorisée ; la garantie écrite (aucun secret hors l'identifiant Docker Hub) est plus forte que la règle. Il faut une écriture délibérée, visible en revue ; les PR de forks ne reçoivent pas les secrets.
- Action : Juger la référence et non le nom : n'accepter au niveau job/workflow que `secrets.DOCKERHUB_USERNAME` (et sous ce nom) ; refuser toute ligne d'un `env:` qui n'est pas une entrée lisible (clé hors [A-Za-z0-9_-], `?`, échappement) au lieu de la rattacher à l'entrée précédente ; ajouter ces cas à test_check_workflow_pins.py (test_a_quoted_name_after_the_docker_hub_identifier_is_refused).

**AUD-QUA-33** (Faible, Qualité) — Le refus de migrer un runtime PostgreSQL à racine unique n'est « avant toute modification » que si l'hôte lit les deux fichiers sous leur forme canonique ; la documentation et la spec l'affirment sans condition

- Preuve : docker/scripts/mcp-lifecycle.ps1:438-452 : la garde précoce lit project-paths.properties sur l'hôte et rend la main sans refus si la lecture est refusée (:445) ou si aucune ligne ne correspond à `^\s*formatVersion\s*[=:]\s*1\s*$` (:448). Le refus tardif :460-465 vient après la copie du compose (:1342), la réécriture de .env (:1346-1364), l'override vidé (:1367), minos-data-bootstrap (:1376) et les outils (:1377), appelé en :1381 ; son message le dit (« the runtime files were already replaced »), et le commentaire :456-457 admet qu'un Install direct ne restaure rien. Le test test_mcp_lifecycle_query_image.py (test_a_data_root_the_host_may_not_read_is_refused_by_the_migration_itself) fige ce cas. Formes rejouées en Java (Properties + parseInt, comme ProjectPathMappingStore.java:171) contre la regex de la garde : `formatVersion 1`, `formatVersion=01`, `formatVersion=+1` et une ligne continuée valent 1 pour le store mais ne déclenchent pas la garde. Même lecture pour `minos.storage.backend` (:280 contre StorageBackendConfiguration). Affirmations inconditionnelles : docs/user/docker-runtime.md:119 (« l'installation échoue avant toute modification et l'ancien runtime reste en place », et pour une inscription illisible « l'ancien runtime est conservé »), docs/user/troubleshooting.md:245-248 (« refusée, sans rien écrire »), openspec/specs/distribution-docker/spec.md:180 et :185.
- Impact : Sur un hôte Linux dont la racine de données appartient à l'utilisateur du conteneur (cas que le script traite, :262-264), ou avec un fichier édité à la main, un Install direct laisse le compose et le .env de la nouvelle version et un override vide sur une table au format 1. Start ne monte alors aucun projet. La restauration est manuelle, depuis backups/, et seulement si installation.json existait (:1276). Il n'y a pas de perte de données : le bootstrap Java refuse lui aussi la migration (ProjectPathMappingService.java:134). L'opérateur lit pourtant que rien n'a changé.
- Action : Écrire l'exception dans docker-runtime.md:119, troubleshooting.md:248 et le scénario de la spec (hôte qui ne lit pas la racine de données, Install direct). Ou avancer le refus : dans la garde, demander le format et le stockage au conteneur (bootstrap en lecture, compose installé) quand l'hôte ne peut pas lire, et aligner la regex sur la syntaxe Properties.

**AUD-QUA-34** (Faible, Qualité) — BE-0089 (ADR accepté le 24/12) affirme que check-semantic-retrieval-consistency.py n'est lancé que par les run-final M23/M24 et qu'aucun workflow ne l'exécute ; la CI le joue sur le dépôt à chaque PR

- Preuve : docs/architecture/adr/BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md:132 « Il est lancé seulement par scripts/m23/run-final.ps1 et scripts/m24/run-final.ps1 ; aucun workflow ne l'exécute ». Or .github/workflows/pr-ci.yml:368 (job invariants) lance `check-semantic-retrieval-consistency.py --self-test`, et literal_gate.py:314-317 évalue d'abord le gate sur le dépôt : sur copie, « n'ajoute **pas** HNSW » réécrit dans BE-0089 -> --self-test rc=1 (« the gate fails on the repository: … BE-0089 … missing required contract text »). scripts/m25/run-final.ps1:100, m26/run-final.ps1:99 et m24/m25/m26 run-final.sh l'appellent aussi. Phrase recopiée de BE-0031:134 (historique), où elle était déjà fausse au 1b44da71 (pr-ci.yml:368 identique).
- Impact : Le lecteur de l'ADR en vigueur croit son contrat sémantique non gardé en CI : il peut reformuler BE-0089 (textes exigés : « loopback », « float32 », « 256 », « KEEP_CURRENT_M20_BACKEND », « n'ajoute **pas** HNSW ») et voir la PR échouer, ou sous-estimer la garde réelle.
- Action : Réécrire BE-0089:132 : le gate s'exécute dans le job invariants de pr-ci.yml par son auto-test (qui l'évalue d'abord sur le dépôt) et dans les run-final M23 à M26 ; ou désigner la source (pr-ci.yml) sans recopier la liste.

**AUD-QUA-35** (Faible, Qualité) — L'index des dossiers de capacité donne un nombre de diagrammes périmé après les sprints 21 et 22 (controles-de-fusion 10 au lieu de 15, persistance-snapshots 11 au lieu de 12) ; aucun gate ne lit cette colonne

- Preuve : docs/architecture/diagrams/capacites/README.md:23 « controles-de-fusion | 10 » et :33 « persistance-snapshots | 11 » ; les dossiers portent 15 et 12 blocs mermaid sous « ## Vues » (controles-de-fusion.md:405-508 : V11 à V15 ajoutées par les changements du sprint 21 ; persistance-snapshots.md:468 « Quel objet un refus à l'ouverture nomme-t-il ? », sprint 22). Les 21 autres lignes sont justes (comptage des blocs extraits). Sur copie, « 10 » -> « 99 » : check-capability-dossiers.py rc=0.
- Impact : L'index, introduit par la PR #934 pour dire ce que couvre chaque dossier, sous-compte les vues dès le lendemain ; une nouvelle vue ne met pas l'index à jour sans que rien ne le signale.
- Action : Corriger les deux nombres, ou retirer la colonne « Diagrammes » (le dossier fait foi) ; à défaut, faire compter les blocs par check-capability-dossiers.py et comparer à l'index.

## Non-régression des constats dont un fichier ou un ADR cité a changé

| ID | Statut | Réserve au 25/12 |
|---|---|---|
| AUD-TST-02 | Fermé | — |
| AUD-PERF-13 | Fermé avec réserve | Réserve antérieure maintenue (pas de référence avant/après). \| Inchangée : pas de référence d'exécution avant/après ; rien n'est exécuté ici (Windows, pwsh, Maven). |
| AUD-TST-09 | Fermé avec réserve | Inchangée. |
| AUD-SEC-01 | Fermé avec réserve | Réserve du 23/12 inchangée : case 2.4 `[ ]` du changement archivé, mesure 73/80-19/26 non relue. Tests JUnit non rejoués (pas de build Maven ici). |
| AUD-SEC-05 | Fermé | Tests JUnit non rejoués (pas de build Maven ici). |
| AUD-QUA-05 | Fermé | Tests Java non rejoués (pas de Maven, pas de Windows). |
| AUD-DEP-05 | Fermé avec réserve | Inchangée : comportement de l'action d'analyse v9 non vérifiable hors ligne. |
| AUD-DEP-03 | Fermé avec réserve | Inchangée (secrets Dependabot pour Docker Hub, DOCKER_LOGIN_KEPT) ; aucune qualification A→B lisible ici. |
| AUD-DEP-01 | Fermé avec réserve | Inchangée : toolchains et lanceur scip-java qu'aucun service n'exécute toujours embarqués dans l'image admin (Dockerfile.mcp.release:74 `AS admin`) ; build Docker non exécuté. |
| AUD-QUA-01 | Fermé avec réserve | Réserve inchangée : MinosApiSupport.openApplication traduit toujours toute IAE d'ouverture en INVALID_REQUEST. Les chemins de mutation (HostedTenantService/HostedTenantMutationWriter construisent HostedTenantState) peuvent remonter cette sous-classe comme avant (même type parent). Non tracé jusqu'aux surfaces. |
| AUD-SEC-03 | Fermé avec réserve | Réserve antérieure maintenue (pas de statement_timeout sous le délai de requête). Aucun test HTTP rejoué. |
| AUD-SEC-04 | Fermé | — |
| AUD-PERF-01 | Fermé avec réserve | Réserve antérieure maintenue. Requêtes non exécutées contre pgvector (pas d'extension ni de pilote JDBC ici). Le contrat SemanticDocumentReadsContract.theDocumentVersionIsKeptAndRenderedByEveryReading couvre les six lectures en CI. |
| AUD-PERF-02 | Fermé avec réserve | Réserve du 29/11 maintenue. Non mesuré. |
| AUD-PERF-03 | Fermé avec réserve | Réserve antérieure maintenue. Pas de mesure de temps. |
| AUD-PERF-10 | Fermé avec réserve | Réserve du 29/11 maintenue. Pas de mesure navigateur. |
| AUD-PERF-04 | Fermé avec réserve | Réserves antérieures maintenues. Preuve :60,79 décalée (:67, :86). |
| AUD-PERF-05 | Fermé avec réserve | Réserve maintenue (mesure 2.1 non faite). |
| AUD-PERF-06 | Fermé avec réserve | Réserve maintenue. |
| AUD-PERF-09 | Fermé avec réserve | Inchangée (mesure 3.1 non faite ; pas de démon Docker). \| Inchangée (mesure 3.1 non faite ; pas de démon Docker) ; le défaut n'est tenu par aucun gate Python. |
| AUD-PERF-07 | Fermé avec réserve | Réserve du 29/11 maintenue. Non mesuré. |
| AUD-PERF-08 | Fermé avec réserve | Réserve du 29/11 maintenue. Non mesuré. |
| AUD-PERF-11 | Fermé | — |
| AUD-ARC-05 | Fermé avec réserve | Réserve inchangée. |
| AUD-QUA-04 | Fermé | — |
| AUD-ARC-09 | Fermé avec réserve | Réserve légèrement aggravée : FileSemanticVectorStore.java passe de 1 102 à 1 121 lignes (+19 pour le format v3), toujours sans gate de taille. |
| AUD-QUA-03 | Fermé avec réserve | Mêmes réserves : contrat v1 bilingue jusqu'à une v2. Tests de contrat Java non rejoués. |
| AUD-ARC-10 | Info | Le garde ne lit pas les imports Java : un import com.minos.hosted.* ajouté dans minos-domain laisse rc=0, et seul javac/Maven le refuserait (minos-domain ne dépend pas de minos-engine). C'est cohérent avec sa conception (POM + règles), pas une régression. |
| AUD-PERF-12 | Info | Non mesuré. |
| AUD-QUA-07 | Info | Catch vides (41) et catch larges (85) non recomptés sur tout le dépôt. |
| AUD-SEC-07 | Info | Références de ligne de la preuve obsolètes (docker-runtime.md:385-395, puis :439-442 citées ; :449-452 au 641f638a et déjà au 1b44da71). |
| AUD-SEC-10 | Info | Numéros de ligne de la preuve (:780-842) décalés (+80 environ). |
| AUD-TST-11 | Info | Non rejoué. |
| AUD-PERF-14 | Fermé avec réserve | Réserve antérieure maintenue (temps d'une page non mesuré). |
| AUD-SEC-11 | Fermé avec réserve | Réserve antérieure inchangée. Gate de couverture réel non rejoué (pas de jacoco.xml). |
| AUD-ARC-16 | Fermé avec réserve | Réserve (1) réduite à trois dossiers modifiés le 24/12 sans que leur en-tête le dise : garde-fous-d-agent.md:4 (refspec « + » de la PR #932, ligne de traçabilité :190), recherche-semantique.md:4 et persistance-snapshots.md:4 (version des documents et schéma 7 du sprint 22, vue V12) disent toujours « vues complétées et relues au commit 1a8223318 (2026-12-23) ». Aucun gate ne lit l'en-tête. |
| AUD-DEP-09 | Fermé avec réserve | Inchangée : authenticité des sommes non vérifiable hors ligne. |
| AUD-DEP-10 | Fermé avec réserve | Inchangée (formes de shell hors périmètre ; build Docker et M29DockerAdministrationContractTest non exécutés). |
| AUD-DEP-11 | Fermé avec réserve | Maintenue : seul le test Java M29 (non exécuté) figerait la date. |
| AUD-TST-14 | Fermé avec réserve | Inchangée : le garde seul (check-module-boundaries.py) reste rc=0 avec le module factice. |
| AUD-QUA-10 | Fermé | — |
| AUD-DEP-17 | Fermé avec réserve | Inchangée (limites écrites dans la docstring de check-tools-manifest.py, non rejouées ici). |
| AUD-QUA-13 | Fermé avec réserve | Réserves (1) à (3) inchangées. |
| AUD-SEC-16 | Fermé avec réserve | Inchangées : `eval` et `Set-Alias g git; g push origin main` passent, déclarés non suivis (ai-configuration.md:52). |
| AUD-SEC-17 | Fermé avec réserve | Inchangée : le chargement réel des plugins depuis les commits épinglés n'est pas mesurable ici. |
| AUD-SEC-18 | Fermé avec réserve | Inchangées (limites déclarées). |
| AUD-QUA-16 | Fermé avec réserve | Inchangée (prose hors liste fermée). |
| AUD-QUA-17 | Fermé avec réserve | Inchangée (aucun gate sur les notes de version). |
| AUD-SEC-19 | Fermé avec réserve | Inchangées : clé coupée dans --exec, `New-Item -Path Env:,C:\` et GIT_CONFIG_* dans --exec, non suivis et déclarés. |
| AUD-TST-17 | Fermé avec réserve | Inchangée (M22 de _shell.py côté sur-demande, non rejoué). |
| AUD-QUA-23 | Fermé avec réserve | Limite inchangée, rejouée : une ligne datée (« PR #942 fusionnée le 2026-12-25 : aucun changement actif ») ajoutée à un fichier reference_* passe (rc=0) ; le gate ne lit pas le sens du texte, ce qu'il déclare. |
| AUD-QUA-25 | Fermé avec réserve | Inchangée : formes non lues déclarées, relevé daté refusé. |
| AUD-SEC-21 | Fermé | — |
| AUD-QUA-27 | Fermé | — |
| AUD-QUA-28 | Fermé avec réserve | Réserves (1) à (4) du 23/12 inchangées. Archgate non rejoué. \| Réserves (1) à (4) inchangées ; archgate check non rejoué ici (outil absent). |
| AUD-DEP-20 | Fermé avec réserve | Inchangée : le gate prouve l'accord des deux textes, pas leur vérité ; appartenance de la SHA au tag non vérifiable hors ligne. |
| AUD-DEP-21 | Fermé avec réserve | Maintenue : justesse de la requête tenue par aucun test (doublure docker), mise à jour non contrôlée par l'installateur, qualify-docker-upgrade.ps1 non étendu ; pwsh absent, rien n'est exécuté ici. |
| AUD-QUA-29 | Fermé avec réserve | Réserve (1) maintenue : un lien cassé ajouté à AGENTS.md ou à docs/project/audits/2026-11-15/SUIVI.md donne rc=0 (rejoué). (2) et (3) inchangées. \| Réserves (1) à (3) inchangées (périmètre de liens, fichier:ligne non lus, Archgate non rejoué). Deux textes non courants citent encore BE-0031 comme décision en vigueur : docs/project/research/explorateur-vectoriel-2026-11/PGADMIN.md:179 et README.md:114 (documents de recherche, hors périmètre des gates). \| Réserve (1) inchangée, rejouée : un lien cassé ajouté à README.md, AGENTS.md, CLAUDE.md, CONTRIBUTING.md, openspec/specs/recherche-semantique/spec.md, audits/README.md ou 2026-11-15/SUIVI.md donne rc=0 ; AGENTS.md et CLAUDE.md, réécrits par la PR #938, restent donc hors du gate. Les autres réserves sont inchangées ; archgate non rejoué. |
| AUD-QUA-30 | Fermé | Le niveau d'un ADR n'est ni déclaré ni contrôlé (limite déclarée dans rules/adr.md, inchangée). |

## Code nouveau revu

- **Sprint 21** (PR #937) : règle d'écriture du cache Maven, périmètre des liens courants fixé, page des tableaux de sprint, citations de dossier par membre ; règle des secrets qui lit une clé entre guillemets.
- **Sprint 22 et suites** (PR #936, #939, #940, #941) : refus nommés, version des documents sémantiques et schéma 7, BE-0089, ports annoncés, corpus voisin du banc, scip-java natif refusé sous Windows.
- **Hors campagne** (PR #931 à #938) : refus de migration PostgreSQL avant l'écriture d'Install, refspec `+` refusée par la garde, vues UML des 23 capacités, consignes AGENTS.md et CLAUDE.md.

## Ce qui reste

- **Sprint 23** : AUD-SEC-23, AUD-QUA-33, AUD-QUA-34, AUD-QUA-35.
- **Réserves de fermeture** (non comptées dans la note) : voir le tableau de non-régression et le fichier `findings.md`.
- **Tâches manuelles** : la case 2.4 d'AUD-SEC-01 et les cases 2.4 et 5.3 des garde-fous restent décochées dans les archives (le suivi porte la preuve) ; montée du `ref` d'Archgate à chacune de ses publications ; échéance de la dérogation OSV au 2027-01-15.
- **Mesures manuelles** : référence du banc (AUD-PERF-13), jeu de 100 000 documents, mesures PIT de minos-storage et minos-explorer, rotation des journaux sous Docker, reprise d'une base existante après le changement de glibc, tests PowerShell (refus de migration, action Status), tests Windows de scip-java.
