# Validation — stockage et frontières hexagonales

Relevé du 2026-12-30, sur la branche de la campagne AUDIT-S33-S39. **SH-12 reste ouverte** : aucun run de la CI ne contient encore les deux derniers changements du chantier.

[Plan](README.md) · [Tâches](TASKS.md)

## Bilan

| Tâche | État | Ce qui manque |
|---|---|---|
| SH-01 | close le 2026-11-03 sans livrable séparé | rien : cartographie et baseline absorbées par SH-02 |
| SH-02 à SH-06 | faites | rien |
| SH-07 | faite | une action écartée par décision : le déplacement de la classe Ollama |
| SH-08 | faite | rien ; le passage du garde dans la CI se relève avec SH-12 |
| SH-09 | en partie | un run du plugin IntelliJ, non relevé ici |
| SH-10 | en partie, prouvée sous Windows | passage sous Linux dans la CI |
| SH-11 | faite | rien ; le passage du garde dans la CI se relève avec SH-12 |
| SH-12 | en partie | run de la CI à relever sur les deux systèmes |

Une tâche est faite quand chacun de ses critères est prouvé ou écarté par une décision nommée : neuf sur douze.

Sens des verdicts ci-dessous : **prouvé** (la preuve citée existe et a été relue) ; **prouvé en local** (contrôle Python indépendant du système, relancé et vert sur un poste Windows, pas encore passé dans la CI) ; **en attente de la CI** (vert sous Windows en local, alors que le résultat peut dépendre du système, ou run à relever) ; **non prouvé** (aucune preuve relevée) ; **écarté** ou **sans objet**, avec la raison.

## Runs de la CI

Conclusions et journaux lus le 2026-12-30.

| Run | Commit | Résultat | Ce que dit le journal | Limite |
|---|---|---|---|---|
| `PR Validation` 52175955093, job Linux (Ubuntu 24.04) | `7380c26c9` | vert | `clean verify` lancé avec `-Dminos.postgresql.tests.required=true` ; 48 classes du package `com.minos.storage.postgresql`, 448 tests, **aucun sauté** ; `minos-storage` : 1 189 tests, aucun sauté ; `minos-app` : 18 tests d'intégration sur le JAR ombré ; planchers JaCoCo tenus | ne contient pas les commits `a6b8f0c23` et `019cb7d6b` |
| le même, job Windows (Windows Server 2022) | `7380c26c9` | vert | `clean verify` sans PostgreSQL : sur les mêmes 448 tests, **238 sont sautés** faute de base ; `minos-app` : 18 tests d'intégration, aucun sauté | même limite ; PostgreSQL n'est pas qualifié sous Windows par la CI |
| `Release Promotion Gate` 52177955509 | `4d623b81d` | vert | mise à niveau Docker du commit `7380c26c9` vers `4d623b81d` | voir ci-dessous |
| `Release Promotion Gate` 42751424244 | `8af928467` | vert | mise à niveau Docker du commit `0c71e8228` vers `8af928467` | voir ci-dessous |
| `Windows In-place Upgrade` 51843176726 | `74578cd51` | vert | scénarios de mise à jour et de retour arrière du programme, puis réinstallation réelle de la 1.4.0 en préparation sur elle-même | Windows Server 2022 seulement ; versions de départ simulées |

**Version de départ des mises à niveau Docker.** Les deux runs partent d'un commit de `main`, pas d'une version publiée : la qualification construit les deux images depuis les sources. Les quatre commits contiennent déjà `minos-storage`. **Aucun run ne prouve donc une mise à niveau depuis une version aux deux modules de stockage séparés**, comme la 1.2.0. Le script (`scripts/ci/qualify-docker-upgrade.ps1`) vérifie que les données persistantes et le projet inscrit survivent. Il n'y publie aucun snapshot : l'indexation est refusée dans ce conteneur, par conception.

Runs du commit publié en 1.4.0 (`b916cad33`), journaux lus le 2027-01-02 ; il contient `a6b8f0c23` et `019cb7d6b`.

| Run | Commit | Résultat | Ce que dit le journal | Limite |
|---|---|---|---|---|
| `PR Validation` 53074386847, job Linux (Ubuntu 24.04) | `b916cad33` | vert | `-Dminos.postgresql.tests.required=true` ; 50 classes du package `com.minos.storage.postgresql`, 470 tests, **aucun sauté** ; `minos-storage` : 1 230 tests, aucun sauté ; `minos-app` : 25 tests d'intégration sur le JAR, 1 sauté (propre à Windows) | |
| le même, job Windows (Windows Server 2022) | `b916cad33` | vert | `clean verify` sans PostgreSQL : sur les 470 tests, **253 sont sautés** faute de base ; `minos-app` : 25 tests d'intégration, aucun sauté | PostgreSQL n'est pas qualifié sous Windows par la CI |
| `Docker A-to-B Upgrade Qualification` 53074953579 | `b916cad33` | vert | mise à niveau de la version 1.3.0 vers ce commit | ne part pas d'une version aux deux modules de stockage séparés |
| `IntelliJ Plugin Validation` 53218300895, lancé à la main | `3503bd83e` | vert | « IntelliJ 2026.1 / Java 21 » et « Windows process ownership / Java 21 » exécutés et verts | `3503bd83e` ne diffère de `b916cad33` que par des documents |

## Critères, un par un

Les critères sont ceux de [TASKS.md](TASKS.md), abrégés. Sauf mention contraire, les tests Java cités existent au commit `7380c26c9` et ont passé dans le run 52175955093 : tous sous Linux, et sous Windows ceux qui ne demandent pas PostgreSQL (un cas de `DefaultMinosApplicationComposerTest` y est aussi sauté). Ce run prouve les tests dans leur version de `7380c26c9` ; certains ont été modifiés depuis : `A2SurfaceCharacterizationTest`, `IdeCommandTest`, `MinosApplicationComposersTest` et `MinosMcpSchemaBoundContractTest`.

### SH-01 — Baseline et cartographie

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Cartographie qui nomme chaque consommateur | sans objet | aucun livrable séparé : issue [#335](https://github.com/FTurleque/minos-code-intelligence/issues/335) ; cartographie reprise dans `openspec/changes/archive/2026-10-27-fusionner-les-adaptateurs-de-stockage/design.md`, décision D1 |
| Baseline et limites consignées, goldens non régénérés | sans objet | même décision ; identité des sorties tenue par `A2SurfaceCharacterizationTest` |

### SH-02 — Un seul module de stockage

Commits `b87c97ef2` (PR #581) et `93cb684be` (PR #582).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Un artefact, aucun package partagé, services présents une fois | prouvé | règle A3 et isolation du stockage dans `scripts/architecture/check-module-boundaries.py` ; `ShadedJarCompositionRootIT` |
| Backend local sans PostgreSQL ni Docker | prouvé | `LocalCompositionLoadsNoPostgresqlClassTest`, `StorageBackendSelectionTest`. `minos index` n'a pas été lancé sur le JAR ombré |
| Suites de stockage, consommateurs et garde verts, seuils non abaissés | prouvé | run 52175955093 ; couverture mesurée classe par classe dans le `tasks.md` du changement archivé |

### SH-03 — Codec commun

Commit `1407c5ca2` (PR #585).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Fixtures historiques lues par les deux backends | prouvé | `SnapshotFormatCompatibilityTest` (formats 1 et 2) ; `PostgresSnapshotFormatCompatibilityTest` (format 2, sous Linux seulement) ; `SnapshotCodecV3Test` |
| Aucun import croisé entre backends | prouvé | règles de packages du stockage dans `check-module-boundaries.py` ; `ModuleArchitectureTest` |

### SH-04 — Port de lecture

Commit `f09afea0a` (PR #547).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Un double non mémoire sert les requêtes | prouvé | `ReadViewSubstitutionTest`, `SnapshotReadViewTest` ; règle A18 |
| Résultats inchangés, compatibilité vérifiée | prouvé | aucun golden modifié par la PR ; `PublishedStoreContractTest` ; ruptures internes écrites dans [`java-api.md`](../../../user/java-api.md) |

### SH-05 — Indexation en cas d'usage

Commit `f5e89491a` (PR #526).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Workflow invocable sans la CLI, qui délègue au même chemin | prouvé | `ProjectIndexingUseCaseTest` |
| Goldens identiques, reprise et verrous conservés | prouvé | aucun golden modifié par la PR ; `ProjectIndexingUseCaseRecoveryTest`, `InterruptedRunRecoveryTest`, `IndexingCommitRecoveryTest` |

### SH-06 — Cycle SCIP

Commit `8d3e9c5a6` (PR #591).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Tests du provider avec des doubles des ports | prouvé | `ScipProjectSnapshotLifecycleTest` |
| Aucune dépendance de production du provider vers le stockage | prouvé | `minos-provider-scip/pom.xml`, portée `test` ; table `TEST_ONLY_DEPENDENCIES` et règle A13 du garde |

### SH-07 — Adaptateur Ollama

Commit `7b25315b4` (PR #785).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Action : déplacer HTTP et Ollama hors de l'application | écarté par décision | [ARCH-0087](../../history/adr/ARCH-0087-adaptateurs-embarques-et-facade-reduite.md) § 1, repris par [ARCH-0042](../../../architecture/adr/ARCH-0042-racine-de-composition.md) points 15 à 18. La construction a quitté l'application, la classe y reste, sous la règle A19 |
| Cas d'usage testables sans HTTP, même fournisseur assemblé | prouvé | `DefaultMinosApplicationComposerTest`, `M23SemanticProviderConfigurationTest` |
| Validations et limites Ollama conservées | prouvé | `OllamaEmbeddingProviderTest`, `OllamaEmbeddingProviderValidationTest`, `EmbeddingProviderLimitationsTest` |

### SH-08 — Entrées-sorties du moteur

Commits `47c02b89e` (PR #564, port d'ACL) et `019cb7d6b` (campagne, cartographie et garde).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Cartographie examinable avant extraction, garanties protégées | prouvé, avec une réserve d'ordre | cartographie dans le [dossier `stockage-prive-et-secrets`](../../../architecture/diagrams/capacites/stockage-prive-et-secrets.md). Le port d'ACL a été extrait avant elle, avec sa propre spécification ; rien n'a été déplacé depuis. Aucun cycle : règle A8 |
| Dépendances de `com.minos.io` gardées (ajout de la campagne) | prouvé en local | `IoPrimitiveIsolationRuleTest`, relancé avec tous les auto-tests du garde le 2026-12-30 ; mutations relevées dans `openspec/changes/archive/2026-12-30-garder-les-frontieres-des-e-s-et-de-jgit/design.md` |
| Liste blanche d'entrée-sortie non élargie | prouvé | `scripts/architecture/private-io-allowlist.json` : 56 occurrences permises avant la PR #564, 56 après, 54 aujourd'hui |

Aucun autre déplacement n'est utile à ce jour. Le point 12 d'ARCH-0042 reste ouvert.

### SH-09 — Façades publiques

Commits `410c72238`, `9b710cbee`, `e287fecfb`, `0d4df8c34`, `3546d7934` et `ee5cdba9c` (PR #548, #565, #566, #573, #574 et #575).

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Surfaces servies par des cas d'usage, sans backend concret | prouvé | règle A11 (liste fermée, raison écrite par type) et `ModuleArchitectureTest` ; accesseurs dans [`public-surfaces.md`](../../../developer/public-surfaces.md) |
| Goldens et contrats Java, NEXUS et MCP compatibles | prouvé | aucun golden modifié par ces PR, un golden ajouté (`nexus-export.golden`) ; `MinosApiContractTest`, `NexusExportContractTest`, `MinosMcpSchemaBoundContractTest` |
| Plugin IntelliJ compatible | prouvé | run 53218300895 : les jobs « IntelliJ 2026.1 / Java 21 » et « Windows process ownership / Java 21 » sont exécutés et verts |
| Scission de `minos-api` évaluée | prouvé | constat écrit dans ARCH-0042, « Écarts constatés », point 13 : aucun besoin relevé, option toujours ouverte |

### SH-10 — Hôtes Java embarqués

Commit `a6b8f0c23` (campagne). Résultats locaux : `openspec/changes/archive/2026-12-30-eprouver-le-jar-distribue-dans-un-hote-java/design.md`, « Réalisation ».

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Composition et backend déterministes, doublon refusé | prouvé | `StorageBackendSelectionTest`, `MinosApplicationComposersTest`, `StableFileSystemIdentityDiscoveryTest` ; règle A16 |
| Hôte embarqué et services du JAR : absence, doublon, sélection du backend | prouvé | `ShadedJarEmbeddedHostIT` (7 tests) et `PostgresDriverLoadingTest`, verts sous Windows et sous Linux (run 53074386847 ; sous Linux, le test propre à Windows est sauté). Non éprouvés : une session complète sur un serveur PostgreSQL depuis un hôte isolé, OSGi, un serveur d'applications |

### SH-11 — Règles d'architecture

Commit `019cb7d6b` (campagne) pour les deux dernières règles ; les autres ont été livrées avec leur lot.

| Critère | Verdict | Preuve et limite |
|---|---|---|
| Chaque règle a un contre-exemple rejeté | prouvé, en local pour les deux dernières règles | auto-tests `scripts/architecture/test_check_module_boundaries*.py` ; `JgitOwnershipRuleTest` et `IoPrimitiveIsolationRuleTest`, avec leurs mutations. Limites écrites du garde : un type JGit obtenu par `var` n'est pas vu |
| Chemins de CI, JaCoCo et produit conformes au reactor | prouvé | règles A7, A9 et A17 ; planchers JaCoCo tenus dans le run 52175955093 ; `check-single-execution.py`, `product-facts.py --check` |
| Checks exigés distingués des checks exécutés | prouvé | `.github/required-checks.json`, « Checks exigés pour une fusion » dans [`quality-gates.md`](../../../developer/quality-gates.md) ; l'écart avec le réglage réel de GitHub n'a pas été relu ici |

### SH-12 — Qualification

| Critère d'origine | Comment il est jugé | Verdict |
|---|---|---|
| Tous les critères reliés à des preuves, aucune qualification PostgreSQL sautée en silence | ce document ; sous Linux, le run 53074386847 n'en saute aucune | prouvé ; plugin : run 53218300895 |
| Goldens historiques inchangés | lot par lot, sur la PR de chaque lot, et non sur l'état actuel : d'autres changements ont modifié des goldens depuis, volontairement | prouvé : aucune PR citée ci-dessus ne modifie un golden existant |
| Documentation conforme au code livré, tâches différées distinguées | gates documentaires, `TASKS.md`, ARCH-0042 | prouvé |
| Une réversion du code garde les données lisibles | par lecture : aucun lot n'a changé un format, voir « Retour arrière » | établi par lecture ; aucune réversion exécutée |
| Action : livrer un prompt de reprise | sans objet : il n'y a plus de code à écrire, seulement des runs à relever ; `START-WITH-CLAUDE.md` est marqué historique | sans objet |

Reprise, promotion et concurrence : `InterruptedRunRecoveryTest`, `SnapshotCompactionConcurrencyTest` et, sous Linux, `PostgresProjectRegistryConcurrencyTest`. Index sémantique : `FileSemanticVectorStoreTest` et, sous Linux, `PostgresSemanticVectorStoreContractTest`. Tous ont passé dans le run 52175955093.

## Livraison

SH-02 à SH-06 sont dans la version 1.3.0. SH-07 et les changements de la campagne sont dans la version 1.4.0.

## Retour arrière

**Aucun lot du chantier n'impose de conversion** : les classes de codec, de schéma et de magasins ont été déplacées, sans changer de format. La lecture des formats de snapshot 1, 2 et 3 est tenue par les tests de SH-03.

**Réinstaller la version précédente ne suffit pourtant pas** : d'autres travaux ont changé des formats. Vers la 1.2.0, les snapshots locaux de format 3 sont aussi refusés ; ce format est antérieur au chantier et livré en 1.3.0.

| Format | Travail | Version |
|---|---|---|
| Snapshot local 3 | `a68c560ee`, 2026-09-29, avant le chantier | 1.3.0 |
| Schéma PostgreSQL 5, offre de reprise | `9858d7ef0`, 2026-10-26 | 1.3.0 |
| Table des montages Docker, format 2 | `b71b4876d`, 2026-11-01 | 1.3.0 |
| Schéma PostgreSQL 6, nombre de documents | `21e579c3a`, 2026-11-16 | 1.4.0 |
| Schéma PostgreSQL 7 et index sémantique local 3 | `1b4ae6f20`, 2026-12-24 | 1.4.0 |

Le retour sûr repose sur une sauvegarde prise avant la mise à jour : une version plus ancienne refuse une base migrée. Le guide d'installation dit ce que lit chaque version et la marche à suivre : [« Revenir à une version antérieure »](../../../user/production-installation.md#13-bis-revenir-à-une-version-antérieure). Aucun retour complet n'a été exécuté.

## Clôture des issues

Textes préparés pour le propriétaire, qui seul ferme les issues.

**#342 (SH-08)**

> Port d'ACL extrait (PR #564). Primitives de `com.minos.io` cartographiées, et leurs dépendances gardées par `check-module-boundaries.py` (`IoPrimitiveIsolationRuleTest`). La cartographie ne montre aucun autre déplacement utile à ce jour ; le point 12 d'ARCH-0042 reste ouvert, avec sa condition de réexamen. Preuves : `VALIDATION.md`, SH-08.

**#343 (SH-09)** :

> Les surfaces passent par les cas d'usage de `minos-application` ; les types du moteur encore nommés forment une liste fermée et motivée (règle A11). Scission de `minos-api` évaluée : aucun besoin relevé, l'option reste ouverte (ARCH-0042, point 13). Run du plugin IntelliJ : 53218300895. Preuves : `VALIDATION.md`, SH-09.

**#344 (SH-10)**

> Le JAR distribué est éprouvé dans un chargeur isolé : découverte, absence, doublon, choix du backend (`ShadedJarEmbeddedHostIT`). Le pilote PostgreSQL vient du chargeur de MINOS (`PostgresDriverLoadingTest`). Non éprouvés : OSGi, serveur d'applications, session PostgreSQL complète depuis un hôte isolé. Preuves : `VALIDATION.md`, SH-10.

**#345 (SH-11)**

> Règles de modules, de packages et de types gardées par `check-module-boundaries.py`, chacune avec un contre-exemple rejeté, et revérifiées sur le bytecode par `ModuleArchitectureTest`. JGit n'est déclaré et nommé en production que par `minos-integration-git` (`JgitOwnershipRuleTest`). Checks exigés listés dans `.github/required-checks.json`. Preuves : `VALIDATION.md`, SH-11.

**#346 (SH-12)** :

> Chaque critère du chantier est relié à sa preuve, à sa limite ou à la décision qui l'écarte dans `VALIDATION.md`, avec le retour arrière. Run de la CI sur les deux systèmes : 53074386847.

**#334 (chantier)** — à fermer en dernier :

> Les douze tâches sont closes : un seul module `minos-storage`, codec commun, ports de lecture et de staging, cas d'usage partagés, frontières gardées. SH-01 est close sans livrable séparé ; le déplacement de la classe Ollama est écarté par décision (ARCH-0042, points 15 à 18). Options laissées ouvertes : points 12 et 13 d'ARCH-0042. Preuves : `VALIDATION.md`.
