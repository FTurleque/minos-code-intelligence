# Feuille de route — MINOS

État produit revérifié le **7 octobre 2026**, mis à jour le **13 octobre 2026** (sprints 1 et 2 de l'audit du 10 octobre, sprint 3 en partie) ; planification additionnelle du **4 au 5 octobre 2026** : **C0 → M30 terminés et intégrés ; MINOS 1.0.1, 1.1.0, 1.2.0 et 1.3.0 publiées ; hardening #113–#260, remédiation d'audit `develop` (PR #259, PR #272) et rafraîchissement Dependabot intégrés dans `main` (PR #284) ; `pom.xml` en 1.4.0-SNAPSHOT.** Releases revérifiées le **1er décembre 2026**.

Les versions historiques détaillées restent archivées sous [`history/reconciliations/`](../history/reconciliations/). L'état opérationnel courant est dans [`STATUS.md`](STATUS.md).

## Chantier accepté — stockage et frontières hexagonales (2026-10-05)

Décisions acceptées ; le port de lecture neutre des snapshots est en place (SH-04, 2026-10-23) ; restent la consolidation dans `minos-storage` et la finalisation des frontières. Le plan est basé sur `main`, qui contient déjà le bootstrap et les corrections A2/A3. [Backlog priorisé](../roadmap/storage-hexagonal-2026-10/README.md) · [12 tâches exécutables](../roadmap/storage-hexagonal-2026-10/TASKS.md) · [Démarrage Claude](../roadmap/storage-hexagonal-2026-10/START-WITH-CLAUDE.md). Commencer par SH-01, préparer SH-11, puis SH-02/03.

## Audit 2026-10 — remédiation préparée (2026-10-06)

L'[audit d'octobre 2026](../audits/archive/2026-10-06/README.md) (101 constats : 7 P1, 39 P2, 55 P3, aucun P0) a donné lieu à huit changements OpenSpec **préparés** (huit implémentés, voir plus bas), validés en mode strict : `fiabiliser-chaine-audit-tenant` (premier recommandé), `diagnostiquer-statut-mcp-et-erreurs`, `declarer-limites-impact-scip`, `isoler-recuperation-appcontainer-par-proprietaire`, `corriger-lancement-plugin-intellij-windows`, `durcir-configuration-postgresql-et-secrets`, `tolerer-repertoires-illisibles-a-la-decouverte` et `reconcilier-documentation-courante`. Ordre, dépendances et décisions à clarifier : [plan de remédiation](../audits/archive/2026-10-06/plan-de-remediation.md) ; dossiers archivés le 2026-10-07 sous [`openspec/changes/archive/`](../../../openspec/changes/archive/) (tâches de vérification de CI cochées sur la preuve de la CI de #352 ; tâches conditionnelles laissées ouvertes), spécifications principales sous [`openspec/specs/`](../../../openspec/specs/). Deux sont **implémentés en local, PR ouverte, CI de la PR à observer** : `fiabiliser-chaine-audit-tenant` (MINOS-AUD-B01 à B04) et `diagnostiquer-statut-mcp-et-erreurs` (MINOS-AUD-C01, C02, C03, C05, C06, C16), voir [constats § 6](../audits/archive/2026-10-06/constats.md#6-suivi-des-corrections). Le troisième, `declarer-limites-impact-scip` (MINOS-AUD-F01 lot 1, F02, F04), est **implémenté en local, non commité** ; la dérivation occurrence→relation reste une décision ouverte. Le quatrième, `isoler-recuperation-appcontainer-par-proprietaire` (MINOS-AUD-A01, A02), est **implémenté en local** ; A01 est prouvé sur le vrai lanceur Windows, la CI Linux et le job `windows-2022` restent à observer. Le cinquième, `corriger-lancement-plugin-intellij-windows` (MINOS-AUD-C04), est **implémenté en local** : prouvé par un vrai `.cmd` sous Windows via un harnais local, sans le build Gradle du plugin ni sa CI. Le sixième, `durcir-configuration-postgresql-et-secrets` (MINOS-AUD-B07, B08, B09, B13), est **implémenté en local** ; la CI Linux reste à observer. Le septième, `tolerer-repertoires-illisibles-a-la-decouverte` (MINOS-AUD-D01, D06, D10), est **implémenté en local** ; les tests d'illisibilité par permissions POSIX n'ont pas encore tourné sous Linux. Le huitième, `reconcilier-documentation-courante` (MINOS-AUD-G01, G09 à G19), est **implémenté en local** : documentation seule, sans fichier ADR modifié. Les auto-tests du garde de frontières (MINOS-AUD-E02) sont à traiter avant SH-02.

## Audit 2026-10-10 — sprint 1 intégré (2026-10-10)

Le sprint 1 de l'audit du 10 octobre 2026 (« remettre les dispositifs de mesure en marche », 9 constats) est **corrigé, fusionné dans `develop` et archivé** (PR #392 à #394 et #396 à #399) :

- **Checks exigés par le ruleset** : `Verify (ubuntu-24.04)`, `Verify (windows-2022)`, `Dependency vulnerability gate / osv-scan`, `Static invariants (single run)`, `Gitleaks`, `IntelliJ plugin (gate)` et `SonarCloud Code Analysis` (ruleset « Protect main ») ; `Docker upgrade evidence gate` pour `main` seul. La liste attendue est versionnée dans `.github/required-checks.json` ; `scripts/quality/check-ci-wiring.py` (job `invariants`) vérifie que chaque check résout un job qui peut rendre un verdict sur une PR, et `scripts/quality/verify-ruleset.py` (à la main) mesure l'écart avec le ruleset réel (code 0 constaté le 2026-10-10).
- **Auto-tests de gates** : `check-jacoco.py --self-test` et l'auto-test du garde de jalons sont rejoués dans `invariants` ; `check-ci-wiring.py` refuse tout auto-test qui n'y serait pas câblé.
- **Confinement** : `-Dminos.sandbox.tests.required=true` sur les deux jobs `verify` ; un bubblewrap, un cgroup v2 ou un AppContainer indisponible fait échouer le job de son système au lieu d'être sauté en silence. Les tests propres à une plateforme sont comptés comme sautés ailleurs.
- **Plugin IntelliJ** : workflow exécuté sur toute PR, portée calculée (`scripts/ci/plugin-gate.py`) et gate agrégatrice toujours rendue ; la portée inclut les rendus JSON de `minos-application`, le domaine et les goldens de caractérisation.
- **Architecture** : garde de frontières testée règle par règle, groupId interne lu dans le POM racine, **aucun cycle de packages** (règle A8, table `KNOWN_PACKAGE_CYCLES` vide, plugin compris), listes de dépendances d'`arc42/05` confrontées aux POM (règle A9), liste fermée des types de `minos-runtime-local` nommables par les autres modules (règle A10), dette d'architecture figée par quatre listes fermées en cliquet (règles A11 à A14 : types du moteur par surface, lanceurs de processus, types entre adaptateurs, racines de packages) et arêtes d'exécution par service écrites dans le document de dépendances généré. Les quatre cycles existants ont été levés par le déplacement de 13 classes de production (et de leurs tests) dans leur module.

Capacités OpenSpec créées ou étendues : `controles-de-fusion`, `frontieres-de-modules`, `confinement-code-non-fiable`. Le sprint 2 (sécurité et observabilité, 7 constats) est lui aussi corrigé, fusionné et archivé le 13 octobre 2026 (PR #406 à #410, #420 et #429 ; détail dans [`STATUS.md`](STATUS.md)). Les sprints 3 à 11 de l'audit (socle JDK, chemin de requête, chaîne de release, couverture réelle, sorties publiques, confinement et E/S privées, orchestration d'indexation, frontières d'architecture, hygiène) restent à traiter.

## Principes durables

- une capacité n'est acquise qu'avec une preuve reproductible ;
- facts, dérivations, heuristiques et observations partielles restent distincts ;
- les snapshots structurés restent autoritatifs ;
- les providers absents ou non qualifiés ne sont jamais extrapolés ;
- CLI, API, MCP, NEXUS et IntelliJ restent des surfaces au-dessus du métier ;
- remote/hosted/sandbox restent fail-closed lorsqu'une garantie n'est pas prouvée ;
- l'accès réseau d'un provider est `DENY` par défaut ;
- les exécutables qui constituent l'autorité de sandbox ne sont pas choisis dans un PATH utilisateur ;
- une release publiée est immuable ;
- le runtime packagé doit être testé, pas seulement le JAR ;
- une publication est bloquée par les vulnérabilités connues ou l'absence de qualification exacte du candidat ;
- l'indexation Windows ne requiert pas de droits administrateur ;
- `main` doit rester ancêtre de tout candidat afin qu'une fusion ne réintroduise pas une divergence d'historique.

## Trajectoire livrée

| Jalon | Résultat principal | État |
|---|---|---|
| C0 | cadrage fonctionnel et architectural | ✅ terminé |
| M0–M8 | discovery, indexation, symboles, relations, recherche, architecture, incrémental, impact | ✅ terminé |
| M9–M14 | CLI, MCP, API, multi-repo/Git, export NEXUS, installation PROD Windows | ✅ terminé |
| M15–M20 | reactor, scalabilité, provider platform, IntelliJ, advanced intelligence, semantic hybrid | ✅ terminé |
| M21–M28 | Production Integrity → Production Convergence | ✅ terminé |
| M29 | Autonomous Docker Runtime & Native Parity | ✅ M29 issue #107 CLOSED / M29 PR #108 intégrée |
| M30 | Advanced Installer, Ollama Docker & PostgreSQL/pgvector | ✅ M30 PR #110 + M30 promotion PR #111 |
| Hardening release/installer | supply-chain, Windows CI, sécurité release | ✅ #113 ; M28 Windows CI PR #117 |
| #98 Real OS worker sandbox | bubblewrap/cgroup + AppContainer/Job Object | ✅ primitives implémentées ; qualification code non fiable refusée par décision (ADR 0041), `remote index` fail-closed et diagnosticable (audit 2026-09, A1) |
| PR #227 | provider egress, provenance CommandLocator, reparse private storage et fallback confinement | ✅ intégrée |
| #224–#248 | confinement provider/filesystem, provenance, egress, installateur, Windows non-admin | ✅ intégrés |
| #258 | politique sécurité, maintenance dépendances, CODEOWNERS futur, toolchain, couverture, séparation CI historique | ✅ intégrée dans `develop` |
| #260 | confinement fingerprint/secrets, quotas/couverture ciblée, simplification Post-228 et durcissements restants | ✅ intégrée dans `develop` |
| Réconciliation audit 28 août 2026 | Docker A→B réel, I/O snapshot bornée, UTF-8 secrets strict, crypto hygiene, Gradle Dependabot, docs/topologie | ✅ intégrée (PR #260) |

## Ligne de sécurité courante

### Sandbox et providers

Le worker distant/hostile conserve le niveau fort : process/memory/CPU/descendants et filesystem bytes+entries doivent satisfaire le contrat hostile, notamment un quota filesystem `OS_ENFORCED`. Tant que ce hard quota disque n'existe pas, ce chemin reste fail-closed.

Le provider local géré possède un contrat distinct : réseau OS-enforced, job boundary agrégé OS, timeout, quotas filesystem supervisés et reclamation scratch. `SUPERVISED_HARD_KILL` reste accepté uniquement pour ce niveau local et ne modifie jamais `supportsUntrustedCode()`.

Sous Windows, la JVM hôte n'est jamais traitée comme runtime provider ; toute racine non accordable sans élévation échoue avant l'exécution. Les mutations ACL AppContainer restent additives et ciblées sur une identité, jamais un remplacement intégral de DACL sous concurrence.

### Secrets, formats persistés et hosted control plane

Les secrets relatifs restent physiquement confinés à `MINOS_HOME`. Tous les fichiers secrets utilisent désormais un lecteur UTF-8 borné et strict. Les snapshots structurés v1/v2/v3 imposent leur plafond **400 MiB pendant l'I/O** au moyen de flux d'entrée/sortie bornés, en complément des cardinalités déjà limitées.

Le hosted control plane conserve AES-256-GCM + AAD ; les buffers de clé maître et de clé dérivée temporaires sont nettoyés après usage.

### Git / PostgreSQL / source

Git distant conserve HTTPS, host/ref/SHA/path validation. PostgreSQL externe conserve sa politique TLS qualifiée et les requêtes préparées. Les lectures de source passent par le confinement objet `ConfinedFileOpener` et un plafond d'octets.

## Gates actuels

### PR Validation — autorité produit courante

Le workflow **PR Validation** porte :

- OSV ;
- Maven `clean verify` Linux + Windows ;
- PostgreSQL obligatoire Linux ;
- tests sandbox réels applicables ;
- JaCoCo ciblé Linux + Windows ;
- invariants architecture/supply-chain/docs, y compris le câblage des checks exigés (`check-ci-wiring.py`) et l'absence de cycle de packages ;
- qualification de confinement OS exigée (`minos.sandbox.tests.required`) ;
- contrôle que `origin/main` est ancêtre du HEAD candidat.

### Post-228 — invariants statiques ciblés

Le workflow **Post-228 Hardening Invariants** (`post-228-hardening.yml`) est **retiré** : ses invariants statiques vivent désormais dans le job `invariants` de `.github/workflows/pr-ci.yml` (Ubuntu, sans Maven), avec ceux des anciens workflows MND, MNE et post-MNE ; les tests/builds/couvertures sont autoritairement dans le job `verify` de PR Validation.

La preuve historique reste attachée aux SHA Post-#228 : candidat exact qualifié `1a551ff72f95db4e14e8a9597d897491b9c1589a`, merge `a042e97ac5e3e2ab7207fa603d85563ea1f71712`. Ces références décrivent la qualification #228 historique et ne réintroduisent aucune duplication Maven/Windows/JaCoCo dans le workflow courant.

### Qualifications historiques

Les replays M15/M28 sont disponibles par `workflow_dispatch` dans `historical-qualification.yml`, séparés du chemin de PR courant.

### IntelliJ

Le plugin reste qualifié séparément sous **Java 21 / Gradle 9.9.4 / IntelliJ Platform 2026.1**, avec `buildPlugin`, `verifyPluginProjectConfiguration`, `verifyPluginStructure`, **Plugin Verifier** et les tests Windows ownership. Dependabot couvre désormais `/minos-intellij` en plus de Maven et GitHub Actions. Le workflow s'exécute sur toute PR avec une portée calculée et une gate agrégatrice `IntelliJ plugin (gate)`, check exigé par le ruleset.

### Docker release et upgrade réel

`docker-release-validation.yml` valide l'image provider-complete exacte sur Linux/amd64.

La transition réelle d'une version Docker MCP à une autre possède maintenant une qualification dédiée :

- workflow manuel : `.github/workflows/docker-upgrade-qualification.yml` ; workflow automatique de promotion : `.github/workflows/release-promotion-gate.yml` (job `docker-upgrade-qualification`, puis `docker-upgrade-evidence` en dépendance) ;
- runner : **GitHub-hosted `ubuntu-24.04`** — aucun runner auto-hébergé, aucune machine personnelle, aucun repository d'infrastructure privé requis (dépôt public) ;
- script : `scripts/ci/qualify-docker-upgrade.ps1`, portable (pwsh), pilote `docker/scripts/mcp-lifecycle.ps1` (cœur portable extrait de `prod-mcp-release.ps1`, qui reste l'interface produit Windows) ;
- candidat A et candidat B construits depuis **deux commits/JAR distincts**, chacun avec son propre Dockerfile/Compose (`-SourceRoot` par candidat) ;
- vraies images provider-complete, vrai Compose et vrais providers ;
- projet Maven fixture enregistré et indexé avant l'upgrade ;
- handshake MCP avant et après ;
- persistance du `MINOS_HOME`, du projet et de l'index vérifiée ;
- un candidat suivant volontairement invalide doit échouer sans remplacer B, qui est re-handshaké après l'échec.

Le blocage historique `docker compose` interactif de #246 est ainsi couvert par un chemin de qualification reproductible au lieu d'une note de vérification manuelle ouverte.

## Supply-chain et toolchains

- cœur : Java 21 / Maven 3 à partir de 3.9 (plage `[3.9,4.0)`), wrapper Maven avec checksum (version dans `.mvn/wrapper/maven-wrapper.properties`) ; l'image Docker et les outils embarqués restent en Maven 3.9.16 ;
- IntelliJ : Java 21 / Gradle 9.9.4 / IntelliJ Platform 2026.1 ;
- Dependabot : Maven + Gradle `minos-intellij` + GitHub Actions ;
- workflows GitHub : actions épinglées par SHA ;
- Docker release : toolchains/images/checksums immuables lorsque cette garantie est revendiquée ;
- Docker MCP local : base Temurin 21 JRE désormais épinglée par digest et non plus par tag flottant.

## Release 1.0.1 — publiée

La **Release 1.0.1 est publiée** et reste immuable :

- tag/release : `v1.0.1` ;
- commit : `f762025d66e33c40324c811079f1527d122f90f9` ;
- URL : https://github.com/FTurleque/minos-code-intelligence/releases/tag/v1.0.1 ;
- **10 assets** publiés ;
- qualification incluant OSV, packaging et **Plugin Verifier**.

Les releases 1.1.0, 1.2.0 et 1.3.0 ont été publiées depuis (voir [`STATUS.md`](STATUS.md)) ; la ligne de développement courante est la `<revision>` du `pom.xml` (**1.4.0-SNAPSHOT**).

## Suite

### Compatibilité Git — identifiants d’objets SHA-1 et SHA-256

- [ ] **GIT-OID-01** — Indexer et interroger des dépôts Git des deux formats en conservant les identifiants complets. À planifier, sans version cible.

Critères de validation

- [ ] Détecter le format de stockage par dépôt avec `git rev-parse --show-object-format` ou une API équivalente. Signaler explicitement les formats non pris en charge.
- [ ] Vérifier les lecteurs Git, validations, schémas de stockage, clés de cache, snapshots et sorties CLI/API/MCP. Préserver les OID hexadécimaux complets (40 ou 64 caractères selon le format), indépendamment des empreintes internes de MINOS.
- [ ] Tester sur deux dépôts locaux créés avec `git init --object-format=sha1` et `git init --object-format=sha256`. Comparer les révisions à `git rev-parse HEAD` après indexation initiale, redémarrage et mise à jour incrémentale. Vérifier le rejet des OID mal formés et la relecture des index SHA-1 existants.
- [ ] Documenter les versions Git et les limites des bibliothèques vérifiées en CI. Référence — [formats Git sur GitHub](https://docs.github.com/fr/repositories/creating-and-managing-repositories/about-repositories).

### Audit du 10 octobre 2026 — sprints à traiter

| Sprint | Titre |
|---|---|
| 3 | Socle d'exécution supporté (JDK LTS, Node) — **fait** ; les CVE de Testcontainers (AUD-DEP-14) partent avec Testcontainers (`tester-postgresql-sans-testcontainers`) ; restent deux preuves à relever |
| 4 | Chemin de requête : ne plus relire le snapshot |
| 5 | Chaîne de release et d'approvisionnement |
| 6 | Couverture réelle et plugin IntelliJ |
| 7 | Sorties publiques : messages, MCP, rendus |
| 8 | Confinement et E/S privées — **fait**, sauf deux tâches manuelles de la migration des écritures brutes (indexation réelle sous AppContainer, ACL des artefacts) |
| 9 | Une seule orchestration d'indexation — **fait** |
| 10 | Frontières d'architecture |
| 11 | Hygiène de fond |

Les sprints 1 et 2 sont terminés ; suite ouverte par le sprint 2 : un changement de confinement « plan d'indexation Linux sur classpath vérifié ». Le sprint 3 était conditionné par la qualification du confinement réel (AUD-TST-03), désormais exigée en CI.

### Étude d'amélioration du 25 décembre 2026 — changements proposés

Étude de l'usage de MINOS par un agent (serveur MCP, recherche hybride, diagnostic) menée le 25 décembre 2026 sur `main` au commit `641f638a2`. Elle ouvre **treize changements OpenSpec**, réalisés par la campagne [`AUDIT-S23-S29`](../sprints/campaigns/AUDIT-S23-S29.json) : chacun porte ses preuves, ses décisions et ses mesures préalables dans `openspec/changes/<nom>/`, puis dans `openspec/changes/archive/` une fois livré. La dernière colonne dit l'état ; un changement sans état « fait » n'ajoute aucune capacité.

| Ordre | Changement | Objet | Préalable ou état |
|---|---|---|---|
| 1 | `lister-les-projets-par-le-mcp` | outil MCP qui liste les projets enregistrés ; l'erreur de projet inconnu nomme cet outil | **fait** (sprint 24) |
| 2 | `decrire-les-outils-mcp-sans-jalon` | descriptions d'outils sans numéro de jalon ; instructions du serveur | **fait** (sprint 24) |
| 3 | `lire-une-source-indexee-par-le-mcp` | plage de lignes d'un fichier connu du snapshot actif | **fait** (sprint 25) |
| 4 | `designer-un-symbole-par-son-nom-qualifie` | les outils qui exigent `symbolId` acceptent `qualifiedName` | **fait** (sprint 24) |
| 5 | `dire-la-fraicheur-du-snapshot-par-le-mcp` | état `FRESH`, `STALE` ou `UNKNOWN` du snapshot face au disque | **fait** (sprint 25) |
| 6 | `rendre-l-activite-git-par-le-mcp` | activité Git par le MCP, sans identité d'auteur | **fait** (sprint 25) |
| 7 | `diagnostiquer-un-stockage-postgresql-indisponible` | cause classée d'un échec d'ouverture PostgreSQL ; `doctor` rend son rapport | **fait** (sprint 26) |
| 8 | `segmenter-les-identifiants-de-la-recherche-hybride` | le signal lexical reconnaît les mots d'un identifiant composé | **fait** (sprint 30) ; surcoût de la première requête (+37,4 %) accepté par le propriétaire |
| 9 | `dedupliquer-le-contexte-hybride` | un document par symbole dans le contexte hybride | **fait** (sprint 30) ; les lignes de source sont rendues quand elles sont classées, choix du propriétaire (`rendre-le-code-d-un-symbole-dans-le-contexte-hybride`) |
| 10 | `estimer-l-impact-de-fichiers-modifies` | impact et tests liés d'un ensemble de fichiers (`minos change-impact`) | **fait** (sprint 28) |
| 11 | `verifier-des-regles-d-architecture` | `minos architecture-check` : dépendances interdites et cycles entre modules | **fait** (sprint 28) |
| 12 | `croiser-activite-git-et-centralite` | `minos hotspots` : activité Git et centralité par module, sans score | **fait** (sprint 28) |
| 13 | `lire-l-etendue-d-une-declaration` | étendue d'une déclaration lue dans l'index SCIP ; **format de snapshot 4** | ADR de données accepté avant tout code |

Pistes de la même étude **sans changement**, parce qu'une décision ou une mesure manque : chercher dans la documentation et la configuration d'un dépôt (change le contenu de tous les index sémantiques) ; comparer deux snapshots (le port du store ne lit que le snapshot actif) ; pondération des termes rares, fusion par rang, profils d'outils MCP et surveillance des fichiers (lots du programme ci-dessous, dont les ADR proposés sont archivés).

### Travaux ouverts en conception

| Sujet | Décision | État |
|---|---|---|
| Distribution auto-portante : les indexeurs sont livrés dans le paquet, plus aucune étape `tools install` à la charge de l'utilisateur | [ADR 0040](../history/adr/0040-distribution-auto-portante-indexeurs-embarques.md) | implémentée (scip-java, scip-typescript ; qualification hors ligne physique à confirmer) |
| Exploration de l'index sémantique dans un navigateur : pgAdmin optionnel et explorateur vectoriel ([plan](../roadmap/explorateur-vectoriel-2026-11/README.md), [étude](../research/explorateur-vectoriel-2026-11/README.md)) | [ARCH-0082](../../architecture/adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md), acceptée le 2026-11-13 | pgAdmin optionnel implémenté (`inspecter-postgresql-avec-pgadmin`, PostgreSQL géré du runtime Docker, hôte Windows) ; explorateur implémenté (`explorer-l-index-semantique-dans-un-navigateur` : lectures, API Java, `minos explorer serve`, service Docker non qualifié ; parcours navigateur du propriétaire à faire) ; carte 2D implémentée et archivée, qualification partielle (`projeter-l-index-semantique-en-2d` : préparation PCA par commande, cache fichier, routes en lecture, carte Canvas ; parcours navigateur fait sous Windows dans Chrome, seuils décidés, aucun changement ouvert pour UMAP, WebGL ni la 3D ; restent le parcours et les mesures sous Linux, sur un index réel et sur PostgreSQL) |

La reprise d'une indexation interrompue ([ADR 0039](../../architecture/adr/BE-0039-reprise-indexation-apres-interruption.md)) n'est plus en conception : l'ADR est acceptée et implémentée au sprint 2 (`IndexingResumePlanner`, `IndexingRun.Status.INTERRUPTED` dans `minos-engine`).

Aucun nouveau jalon fonctionnel livré n'est déclaré par l'étude d'octobre ; le programme proposé ci-dessous reste en conception. La dette durable de sécurité reste le hard filesystem quota pour une exécution réellement hostile : une primitive qui refuse l'écriture avant dépassement reste nécessaire avant de pouvoir renforcer cette claim. Les autres travaux doivent préserver les gates exact-head et l'ascendance de `main` dans tout candidat.

## Programme proposé — amélioration retrieval et intelligence IDE (4 octobre 2026)

L'[étude MINOS / Semble / Serena](../research/minos-evolution-2026-10/README.md) ouvre un programme de conception distinct des jalons historiques : **35 tâches TODO, U0–U8**, mesures préalables et options conditionnelles. Ses sept propositions d'ADR (0048–0054) sont archivées `Rejected` depuis le 2026-10-23 (aucune mise en œuvre, aucun changement OpenSpec) ; un lot du programme qui reprend démarre par un changement OpenSpec, et un ADR seulement si une décision durable en sort.

- [Roadmap intégrale, charges, dépendances et critères d'acceptation](../research/minos-evolution-2026-10/ROADMAP.md)
- [Protocole de qualification](../research/minos-evolution-2026-10/EVALUATION.md)
- [Reprise de développement avec Claude](../research/minos-evolution-2026-10/CLAUDE-HANDOFF.md)

Base de l'étude : develop `c9a339088f81b6b31c65c7ad12bc718be2a98a7b`. Priorité : recherche et contexte ; embeddings CPU et bridge IntelliJ soumis à go/no-go. Les travaux d'audit ouverts restent suivis dans leurs fichiers ; aucune implémentation, qualification ni release nouvelle n'est déclarée par cette section.
