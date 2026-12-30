# Tâches exécutables — stockage et frontières hexagonales

Date : 2026-10-05. Base d'observation : `develop` à `c9a339088f81b6b31c65c7ad12bc718be2a98a7b`.

La ligne « État » de chaque tâche porte son avancement ; les preuves, critère par critère, sont dans [VALIDATION.md](VALIDATION.md). Une tâche est faite quand chacun de ses critères est prouvé ou écarté par une décision nommée. P1/P2 indiquent un ordre de travail architectural, pas une nouvelle sévérité de vulnérabilité. Les chemins désignent la base observée ; appliquer la table de migration de SH-01 après déplacement.

[Backlog et démarrage](README.md) · [ADR 0055](../../history/adr/0055-unifier-les-adaptateurs-de-stockage.md) · [ADR 0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md) · [ADR 0057](../../history/adr/ARCH-0057-finaliser-les-frontieres-hexagonales.md)

## SH-01 — Établir la baseline et la cartographie de migration

- État : close sans livrable séparé (2026-11-03, issue [#335](https://github.com/FTurleque/minos-code-intelligence/issues/335)) — cartographie et baseline absorbées par SH-02 (décision D1 de `openspec/changes/archive/2026-10-27-fusionner-les-adaptateurs-de-stockage/design.md`) ; les cases restent vides, sans objet
- Priorité : P1
- Dépendances : aucune
- Point d'entrée : `pom.xml`, `scripts/architecture/check-module-boundaries.py`, `docs/project/audits/archive/2026-09/ARCHI-SUIVI.md`, `docs/architecture/adr/ARCH-0042-racine-de-composition.md`

### Actions

- [ ] Relever le SHA de main, les PR concurrentes #331/#332/#333 et leur état ; ne pas intégrer une PR non fusionnée implicitement.
- [ ] Inventorier tous les consommateurs des deux coordonnées Maven, test-jars, packages, services SPI, codecs, commandes -pl, couverture, scripts vivants et références documentaires.
- [ ] Capturer les hashes des golden de caractérisation, les fixtures V1/V2/V3, les versions et résultats baseline ; distinguer tests exécutés, indisponibles et déjà rouges.
- [ ] Produire une table ancien module/package → destination et un ordre de commits ; décider si les anciennes coordonnées nécessitent des POM de relocation.

### Critères d'acceptation

- [ ] La cartographie nomme chaque consommateur et son action ; aucune classe/ressource de service oubliée.
- Note (2026-10-21, AUD-ARC-02) : `IncrementalIndexingCoordinator` et `IncrementalIndexingResult` (`minos-engine`, `com.minos.orchestration`) ont été supprimés par SH-05 ; la cartographie n'a pas à les reprendre.
- [ ] La baseline et les limites d'environnement sont consignées ; pas de régénération des golden ni de clôture automatique de l'audit.

### Vérification

python scripts/architecture/check-module-boundaries.py ; python scripts/docs/check-current-docs.py ; ./mvnw clean verify selon la toolchain du dépôt.

## SH-02 — Fusionner les artefacts local et PostgreSQL dans minos-storage

- État : fait (2026-10-27, PR #581 et #582, changement OpenSpec archivé `2026-10-27-fusionner-les-adaptateurs-de-stockage`) ; preuves et limites dans le `tasks.md` du changement. `minos index` n'a pas été lancé sur le JAR ombré (outils des providers absents du poste).
- Priorité : P1
- Dépendances : SH-01
- Point d'entrée : `pom.xml`, `minos-storage-local/pom.xml`, `minos-storage-postgresql/pom.xml`, `minos-bootstrap/pom.xml`, `minos-provider-scip/pom.xml`, `minos-app/pom.xml`, `scripts/architecture/check-module-boundaries.py`

### Actions

- [x] Créer minos-storage et déplacer sources, tests et ressources sans renommer les packages backend ; dédoublonner uniquement après comparaison.
- [x] Réunir dépendances, configuration Surefire, test-jar et profil Windows/Testcontainers ; maintenir minos.postgresql.tests.required et son mode strict CI.
- [x] Réécrire tous les POM consommateurs et le reactor ; remplacer exactement les deux nœuds storage dans la politique de frontières et ses auto-tests, sans autoriser application/surfaces → adaptateurs.
- [x] Mettre à jour les chemins des scripts vivants, couverture agrégée, image Docker, installation, packaging, SBOM et services fusionnés du shaded JAR.
- [x] Conserver StorageBackendSelection dans minos-bootstrap et les IDs local/postgresql ; documenter l'effet des dépendances JDBC transitives.

### Critères d'acceptation

- [x] Un unique artefact storage est construit, aucune classe dupliquée, aucun package partagé entre modules, services présents une seule fois dans le JAR.
- [x] Le backend local démarre et opère sans PostgreSQL/Docker ; PostgreSQL ne se connecte que lorsqu'il est sélectionné.
- [x] Les deux suites de stockage, les consommateurs et les auto-tests de frontières passent ; aucun seuil de qualité abaissé.

### Vérification

./mvnw -pl minos-storage,minos-bootstrap,minos-app -am verify ; garde modules et ses auto-tests ; scénario local sans serveur ; PostgreSQL strict sur hôte Docker.

## SH-03 — Extraire le codec commun et interdire les dépendances entre backends

- État : fait (2026-10-27, PR #585, changement OpenSpec archivé `2026-10-27-extraire-le-codec-commun-du-stockage`)
- Priorité : P1
- Dépendances : SH-02
- Point d'entrée : `minos-storage/src/main/java/com/minos/storage/codec/KnowledgeSnapshotCodecs.java`, `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSnapshotPayloadCodec.java`, `docs/project/history/adr/0046-format-de-snapshot-v3-chaines-utf8.md`

### Actions

- [x] Après fusion, cartographier puis déplacer les types de codec réellement partagés vers com.minos.storage.codec, avec leurs tests.
- [x] Conserver les responsabilités fichiers locales hors codec ; aucun accès à JDBC ou au backend local depuis le codec.
- [x] Remplacer les imports PostgreSQL vers local.store ; préserver magic, versions, hash logique, plafonds, repli V2 des surrogates et compatibilité V1/V2/V3.
- [x] Ajouter une garde package local ↛ postgresql et postgresql ↛ local, codec ↛ backends ; prouver qu'une violation synthétique est rejetée.

### Critères d'acceptation

- [x] Les fixtures historiques se lisent depuis les deux backends (V2 par les deux, V1, antérieure à PostgreSQL, par le backend local) ; les bytes et identités encodés restent conformes au contrat existant.
- [x] Aucun import backend croisé ; aucun besoin d'un module Maven codec supplémentaire.

### Vérification

Tests existants de codecs, allocation, snapshots autoritatifs, ré-import et compaction ; auto-test négatif de la règle de packages.

## SH-04 — Introduire un port de lecture neutre pour SnapshotQueryView

- État : Implémenté (2026-10-23, changement OpenSpec `exposer-un-port-de-lecture-de-snapshot`) — port `CodeKnowledgeReader`, vue `SnapshotReadView` mise en cache par les deux stores, ancien contrat déprécié et conservé, cliquet A18 de `check-module-boundaries.py`
- Priorité : P1
- Dépendances : SH-01
- Point d'entrée : `minos-engine/src/main/java/com/minos/store/SnapshotQueryView.java`, `minos-engine/src/main/java/com/minos/store/CodeKnowledgeStore.java`, `minos-engine/src/main/java/com/minos/store/InMemoryCodeKnowledgeStore.java`

### Actions

- [x] Recenser les appels à queryStore(), indexMetrics(), les constructions de la vue et les consommateurs Java potentiels.
- [x] Définir CodeKnowledgeReader et des métriques neutres minimales ; séparer l'interface de construction/mutation de celle de lecture. (Aucune métrique neutre : aucun consommateur de production, décision D3.)
- [x] Consigner avant code le plan de compatibilité des records et signatures ; privilégier une transition additive, sans remplacement binaire silencieux.
- [x] Migrer les cas d'usage de lecture, garder le snapshot autoritatif et vérifier identité/immutabilité logique pendant une promotion concurrente.

### Critères d'acceptation

- [x] Un double non mémoire peut servir les requêtes ; les consommateurs de lecture n'ont pas besoin de la classe concrète ni de mutateurs.
- [x] Résultats et budgets inchangés ; compatibilité vérifiée ou rupture explicitement versionnée et approuvée avant retrait.

### Vérification

Tests query/context/architecture/impact, tests de cohérence snapshot concurrente et consommateur Java compilé avant migration.

## SH-05 — Déplacer le workflow d'indexation de la CLI dans un cas d'usage

- État : Fait (2026-10-21, changement OpenSpec `unifier-l-orchestration-d-indexation`) — cas d'usage `ProjectIndexingUseCase` dans `minos-application` ; le coordinateur sans appelant `IncrementalIndexingCoordinator` est supprimé (à noter dans la cartographie SH-01)
- Priorité : P1
- Dépendances : SH-01
- Point d'entrée : `minos-cli/src/main/java/com/minos/cli/operations/LocalAutonomousIndexOperations.java`, `minos-application/src/main/java/com/minos/application`, `minos-bootstrap/src/main/java/com/minos/bootstrap`

### Actions

- [x] Extraire coordination préparation/exécution/reprise/empreintes/sémantique/rétention dans un cas d'usage applicatif injecté.
- [x] La CLI conserve arguments, DTO de surface, formats et codes de sortie ; aucune nouvelle exposition d'écriture MCP.
- [x] Préserver portée des baux, ordre des effets, traitement d'un commit incertain, NO_CHANGES et arrêt/interruption.
- [x] Réutiliser les ports et bootstrap existants ; ne pas réintroduire un adaptateur dans application.

### Critères d'acceptation

- [x] Le workflow est invocable dans un test sans CLI ; la CLI délègue au même chemin de production.
- [x] Les golden restent byte-identiques et les tests reprise/crash/empreintes/verrous passent ; aucune double exécution.

### Vérification

Caractérisation A2 et golden, tests d'indexation/reprise existants ; scripts/quality/check-single-execution.py ; garde modules.

## SH-06 — Découpler le cycle SCIP de la persistance locale concrète

- État : fait (2026-10-28, PR #591, changement OpenSpec `injecter-le-staging-du-cycle-scip` archivé) ; CI verte, couverture Linux de `ScipProjectSnapshotLifecycle` 92,1 % des lignes
- Priorité : P2
- Dépendances : SH-03, SH-05
- Point d'entrée : `minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/ScipProjectSnapshotLifecycle.java`, `minos-engine/src/main/java/com/minos/orchestration`, `minos-bootstrap/src/main/java/com/minos/bootstrap`

### Actions

- [x] Inventorier créations FileSymbolSnapshotStore pour providers, staging et promotion ; définir les ports minimaux correspondants. Preuve : design du changement (4 créations), port `com.minos.store.StagingSnapshotStores`.
- [x] Injecter les implémentations depuis bootstrap ; conserver nettoyage, chemins autorisés et limites d'artefacts. Preuve : `DefaultMinosApplicationComposer.snapshotLifecycle` passe `FileSymbolSnapshotStore::new` ; `ScipProjectSnapshotLifecycleTest` (répertoires ouverts sous `staged-snapshots/<run>`), `ScipRuntimeStoragePrivacyTest`, `check-post-mne.py`.
- [x] Faire rester conversion et normalisation SCIP dans provider ; retirer sa dépendance au module storage si plus aucun usage légitime ne subsiste. Preuve : `minos-storage` en portée `test` dans `minos-provider-scip/pom.xml` (les tests gardent le vrai magasin fichier), garde `TEST_ONLY_DEPENDENCIES`, A13 sans entrée stockage.
- [x] Préserver la publication atomique et la reprise ; aucune dépendance provider → bootstrap/application. Preuve : tests « promotion reprise par un second cycle » et « promotion sans snapshot mis en place », `LocalStorageRetentionPreparedSnapshotTest`, règle A2.

### Critères d'acceptation

- [x] Tests du provider exécutables avec doubles des ports ; les tests intégrés confirment le même backend et les mêmes résultats. Preuve : double enregistreur de `StagingSnapshotStores` dans `ScipProjectSnapshotLifecycleTest` ; assertions existantes inchangées.
- [x] Graphe Maven sans dépendance inutile provider → storage ; absence d'inversion de dépendance cachée. Preuve : arête de compilation retirée, portée `test` seule ; aucune arête ajoutée (`check-module-boundaries.py`).

### Vérification

Tests ScipProjectSnapshotLifecycle, import/promotion multi-provider, reprise et invariants du reactor.

## SH-07 — Isoler l'adaptateur Ollama de la configuration applicative

- État : fait (2026-11-19, PR #785, changement OpenSpec archivé `2026-11-19-cabler-les-adaptateurs-embarques-par-la-racine-de-composition`) — `minos-bootstrap` seul construit l'adaptateur ; la classe reste dans `minos-application` par décision ([ARCH-0087](../../history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) § 1), et son déplacement s'ouvrira avec un second fournisseur appris
- Priorité : P2
- Dépendances : SH-01
- Point d'entrée : `minos-application/src/main/java/com/minos/application/semantic/OllamaEmbeddingProvider.java`, `minos-application/src/main/java/com/minos/application/semantic/EmbeddingProvider.java`, `minos-application/src/main/java/com/minos/application/MinosApplicationRuntimeConfiguration.java`, `minos-bootstrap/src/main/java/com/minos/bootstrap`

### Actions

- [x] Définir la frontière d'adaptateur (package technique bootstrap ou module dédié si isolation justifiée) et documenter son graphe avant déplacement. — ARCH-0087 § 1, tenue par la règle A19 du garde de modules.
- [ ] Déplacer HTTP/Ollama et sa construction hors application ; conserver port, modèles et algorithmes de ranking côté cœur/cas d'usage. — **Écarté par décision, ARCH-0087 § 1** pour le déplacement de la classe, donc non fait ; la construction est déplacée dans `DefaultMinosApplicationComposer`. Cette case vide ne bloque pas la clôture.
- [x] Préserver clés de configuration, opt-in, refus des endpoints non autorisés, timeouts, bornes, dimensions et redaction.
- [x] Coordonner avec l'étude #333 ; aucune modification du modèle, des scores ou des providers par défaut dans cette extraction. — #333 est une étude fusionnée ; la PR #785 garde les goldens inchangés.

### Critères d'acceptation

- [x] Les cas d'usage se testent sans endpoint HTTP ; l'assemblage réel sélectionne le même fournisseur. — `DefaultMinosApplicationComposerTest`, `M23SemanticProviderConfigurationTest` (`minos-bootstrap`).
- [x] Tests de validation et limites Ollama conservés ; sorties et comportement sans fournisseur identiques. — `OllamaEmbeddingProvider*Test` et `EmbeddingProviderLimitationsTest` (`minos-application`).

### Vérification

Tests Ollama existants déplacés, tests de bootstrap/provider absent et tests hybrid/semantic inchangés.

## SH-08 — Séparer progressivement politiques et mécanismes I/O du moteur

- État : fait (2026-12-30) — port d'ACL de plateforme (PR #564, changement archivé `2026-10-25-extraire-le-port-d-acl-de-plateforme`) ; cartographie et garde des dépendances de `com.minos.io` (`019cb7d6b`, changement archivé `2026-12-30-garder-les-frontieres-des-e-s-et-de-jgit`). Passage dans la CI à relever avec SH-12
- Priorité : P2
- Dépendances : SH-01
- Point d'entrée : `minos-engine/src/main/java/com/minos/io`, `scripts/architecture/check-private-io.py`, `scripts/architecture/private-io-allowlist.json`, `docs/project/audits/archive/2026-09/SEC-SUIVI.md`

### Actions

- [x] Cartographier chaque primitive, consommateur, contrat public, chargeur SPI et responsabilité de sécurité ; relier au résidu A5. — Dossier [`stockage-prive-et-secrets`](../../../architecture/diagrams/capacites/stockage-prive-et-secrets.md).
- [x] Produire un graphe de destination minimal : garder politiques et ports dans le cœur, regrouper mécanismes durcis dans une frontière technique cohérente. — Même dossier, V9 : aucun autre déplacement utile à ce jour.
- [x] Si un nouveau module ou une rupture est indispensable, écrire l'amendement ADR précis avant code ; ne pas déplacer à l'aveugle tout com.minos.io. — Aucun module ni rupture nécessaire ; le point 12 d'ARCH-0042 reste ouvert.
- [x] Procéder par petits déplacements avec preuve négative des gardes ; préserver ACL, jonctions, TOCTOU, verrous bornés et annulation. — Un seul déplacement, le port d'ACL (PR #564).

### Critères d'acceptation

- [x] Cartographie examinable avant extraction ; chaque déplacement protège les garanties existantes et n'introduit aucun cycle. — Réserve : le port d'ACL a été extrait avant la cartographie, avec sa propre spécification.
- [x] La liste blanche I/O n'augmente pas pour contourner une régression ; aucun claim de sécurité ajouté sans qualification OS. — 56 occurrences permises avant et après la PR #564, 54 aujourd'hui.

### Vérification

Garde private-io et ses auto-tests ; tests ciblés de primitives sous Windows/Linux ; garde modules.

## SH-09 — Clarifier les capacités applicatives et les façades publiques

- État : en partie — cas d'usage des surfaces livrés (PR #548, #565, #566, #573, #574 et #575), scission de `minos-api` évaluée (2026-12-30, ARCH-0042 point 13) ; reste à relever un run du plugin où les jobs « IntelliJ 2026.1 / Java 21 » et « Windows process ownership / Java 21 » sont exécutés et verts (le gate est vert même quand ils sont sautés)
- Priorité : P2
- Dépendances : SH-04, SH-05
- Point d'entrée : `minos-application/src/main/java`, `minos-api/src/main/java`, `minos-nexus/src/main/java/com/minos/nexus/NexusExportService.java`, `minos-mcp/src/main/java`, `minos-intellij/src/main/java`

### Actions

- [x] Cartographier indexation/recherche/analyse/sémantique/runtime observé/hosted et leurs dépendances ; éviter un module Maven par package. — Cas d'usage dans [`public-surfaces.md`](../../../developer/public-surfaces.md) ; types du moteur encore nommés dans la table A11, avec leur raison.
- [x] Définir des façades de capacité ciblées ; faire produire les données d'export NEXUS par un cas d'usage, garder traduction JSON dans l'adaptateur. — `KnowledgeExportUseCase`, `TeamControlPlane`, `HostDiagnosticsService`, `ProjectGitQuery`.
- [x] Maintenir API Java, schémas MCP, codes CLI et protocole IDE ; ne pas créer de nouvelles commandes ni modifier les résultats partiels. — Aucun golden existant modifié par ces PR.
- [x] Évaluer séparément l'intérêt d'un artefact API de contrats : consigner la décision sans imposer sa scission dans ce lot. — Aucun besoin relevé, option ouverte (ARCH-0042, « Écarts constatés », point 13).

### Critères d'acceptation

- [x] Les surfaces utilisent les cas d'usage sans lire un backend concret ; responsabilités et dépendances documentées. — Règle A11, `ModuleArchitectureTest`.
- [ ] Golden, contrat Java/NEXUS/MCP et plugin restent compatibles ; aucune nouvelle capacité revendiquée. — Prouvé pour les goldens, l'API Java, NEXUS et MCP ; **aucun run du plugin n'est relevé**.

### Vérification

Tests de contrat existants API/NEXUS/MCP/CLI ; compilation et vérification plugin pour les changements de protocole éventuels.

## SH-10 — Aligner la découverte SPI dans les hôtes Java embarqués

- État : en partie — chargeur explicite fait (2026-10-21, changement archivé `2026-10-22-decouvrir-les-fournisseurs-par-chargeur-explicite`) ; JAR distribué éprouvé dans un hôte Java (`a6b8f0c23`, changement archivé `2026-12-30-eprouver-le-jar-distribue-dans-un-hote-java`), sous Windows seulement : passage sous Linux dans la CI à relever
- Priorité : P2
- Dépendances : SH-02
- Point d'entrée : `minos-bootstrap/src/main/java/com/minos/bootstrap/StorageBackendSelection.java`, `minos-application/src/main/java/com/minos/application/MinosApplicationComposers.java`, `minos-engine/src/main/java/com/minos/orchestration/StableFileSystemIdentity.java`, `docs/architecture/adr/ARCH-0042-racine-de-composition.md`

### Actions

- [x] Reprendre le résidu de chargeur contextuel documenté dans ADR 0042 et ARCHI-SUIVI (A8), sans le déclarer corrigé par la fusion.
- [x] Choisir un chargeur explicite cohérent avec la composition et les extensions supportées ; qualifier hôte avec TCCL différent. (2026-10-21, `decouvrir-les-fournisseurs-par-chargeur-explicite` : chargeur du port, tests à chargeur de contexte vide.)
- [x] Définir diagnostics provider absent/ID dupliqué et maintien du backend local ; préserver le refus fermé.
- [x] Tester les services dans le JAR ombré, pas seulement dans le classpath Maven. — `ShadedJarCompositionRootIT`, `ShadedJarEmbeddedHostIT` (`minos-app`).

### Critères d'acceptation

- [x] Composer et backend visibles de façon déterministe sous le chargeur supporté ; pas de sélection arbitraire en cas de doublon.
- [ ] Tests hôte embarqué et SPI packagé couvrent absence, doublon et sélection local/PostgreSQL. — Tests écrits et verts sous Windows ; **passage sous Linux en attente de la CI**. OSGi et serveurs d'applications non éprouvés.

### Vérification

Tests classloader isolé, packaging shaded et services ; aucune connexion DB nécessaire à la simple découverte.

## SH-11 — Renforcer les règles d'architecture et intégrer les nouveaux chemins CI

- État : fait (2026-12-30) — règles livrées avec chaque lot ; la dernière, la propriété de JGit, par `019cb7d6b` (changement archivé `2026-12-30-garder-les-frontieres-des-e-s-et-de-jgit`). Passage dans la CI à relever avec SH-12
- Priorité : P1
- Dépendances : SH-01
- Point d'entrée : `scripts/architecture/check-module-boundaries.py`, `scripts/architecture/test_check_module_boundaries.py`, `.github/workflows/pr-ci.yml`, `scripts/quality/check-jacoco.py`, `scripts/docs/product-facts.py`

### Actions

- [x] Définir avant fusion les règles de packages et leurs contre-exemples ; implémenter leur adaptation dans les PR SH-02/03 puis étendre pour SH-04 à SH-09.
- [x] Conserver application/surfaces ↛ adaptateurs, un package/un module, comparaison au reactor et règles I/O.
- [x] Compléter avec analyse de classes/ArchUnit si un risque concret échappe au checker ; choisir une version compatible via documentation officielle lors de l'implémentation. — `ModuleArchitectureTest` (`minos-app`).
- [x] Mettre à jour tous chemins exécutables et seuils associés sans les abaisser, garder le pipeline unique ; ne pas éditer les archives historiques gelées. — `check-single-execution.py`, `check-jacoco.py`.
- [x] Documenter quels checks sont seulement exécutés et lesquels sont réellement requis par le ruleset ; aucune modification de permissions dans ce lot. — [`quality-gates.md`](../../../developer/quality-gates.md), « Checks exigés pour une fusion ».

### Critères d'acceptation

- [x] Chaque règle nouvelle possède un contre-exemple rejeté ; aucun module/package échappe au contrôle après fusion. — Auto-tests `scripts/architecture/test_check_module_boundaries*.py`.
- [x] Les chemins CI/JaCoCo/produit correspondent au nouveau reactor ; chaque PR reste vérifiable isolément.

### Vérification

Auto-tests Python, garde modules, garde private-io, check-single-execution, check-current-docs, product-facts --check.

## SH-12 — Qualifier la migration complète et livrer le guide de reprise

- État : en partie, run de la CI à relever — preuves, limites et retour arrière réunis dans [VALIDATION.md](VALIDATION.md) (2026-12-30) ; aucun run ne contient encore les commits `a6b8f0c23` et `019cb7d6b`
- Priorité : P1
- Dépendances : SH-02, SH-03, SH-04, SH-05, SH-06, SH-07, SH-08, SH-09, SH-10, SH-11
- Point d'entrée : `docs/architecture/diagrams/module-dependencies.md`, `docs/architecture/arc42`, `docs/developer`, `docs/user`, `docs/project/governance/ROADMAP.md`, `docs/project/governance/STATUS.md`, `docs/project/roadmap/storage-hexagonal-2026-10`

### Actions

- [x] Régénérer le diagramme Maven depuis les POMs réellement modifiés ; actualiser arc42, guide développeur et migration des coordonnées. — Diagramme comparé aux POM par `check-module-boundaries.py` ; coordonnées dans [`java-api.md`](../../../user/java-api.md).
- [ ] Qualifier local sans DB, PostgreSQL strict, reprise/promotion/concurrence, index sémantique, native/Docker et consommateurs publics selon les zones touchées. — Fait au commit `7380c26c9` ; en attente de la CI pour les commits de la campagne.
- [ ] Exécuter sous Windows et Linux les scénarios dépendant de l'OS ; consigner SHA, commandes, environnement et limites dans VALIDATION.md. — En attente du même run.
- [x] Mettre à jour tâches/ADR comme implémentés uniquement sur preuves ; conserver les écarts restants nommés. Livrer un prompt de reprise et le plan de rollback. — Retour arrière écrit ; prompt de reprise sans objet, plus rien n'étant à reprendre.

### Critères d'acceptation

- [ ] Tous les critères des lots sont reliés à des preuves ; aucune qualification PostgreSQL silencieusement sautée. — Restent le run de la campagne et celui du plugin (SH-09).
- [x] Les golden historiques sont inchangés ; la documentation décrit le code livré et distingue les tâches différées. — Jugé lot par lot : d'autres travaux ont changé des goldens depuis, volontairement.
- [x] Une réversion du code de refactoring conserve les données lisibles, car aucun format de stockage n'a changé. — Établi par lecture des changements ; aucune réversion exécutée.

### Vérification

./mvnw clean verify ; PostgreSQL avec -Dminos.postgresql.tests.required=true sur hôte Docker ; gardes documentaires/architecture ; smoke du JAR packagé.


