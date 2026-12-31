# Capacité `audit-qualite-code` — dossier durable

Spec de référence : [openspec/specs/audit-qualite-code/spec.md](../../../../openspec/specs/audit-qualite-code/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318` (2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24).

## Objet et périmètre

[Exigence] L'audit outillé (SpotBugs, PIT, Dependency-Check, Gitleaks) produit des rapports exploitables à la
demande sans alourdir le build habituel, ne masque aucune alerte et ne compte pas comme analysé ce qui ne l'a pas
été ; des gardes statiques tiennent les conventions de code (opérations bornées, cache LRU unique, langue des
commentaires, identifiants sans jalon) et les tests d'architecture importent tout le réacteur. Acteurs : le
mainteneur qui lance l'audit, la CI. Hors périmètre : la correction des alertes trouvées.

[Existant vérifié] SpotBugs, PIT et Dependency-Check ne tournent que dans `.github/workflows/code-audit.yml`,
déclenché à la main : leurs exigences ne sont prouvées sur aucune PR. Les gardes statiques, elles, tournent à
chaque PR dans le job `invariants`.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2, V5 (portée des dérogations OSV) |
| Séquence nominale et refus | Non applicable : la capacité est faite de workflows et de scripts, décrits par leurs décisions (V1, V3) |
| Activité ou décision | V1 (audit à la demande), V3 (gardes statiques), V6 (verdict d'`osv-scan`), V7 (veille des dérogations OSV) |
| Domaine | V4 (cache pondéré partagé, seul type de production que la capacité spécifie) |
| États | Non applicable : chaque exécution repart de zéro ; un rapport est complet ou ne l'est pas, sans cycle de vie |
| Persistance | Non applicable : les rapports sont des artefacts de CI, et les bases figées des fichiers versionnés sous `quality/` |
| Packages | Non applicable : aucun package propre à la capacité ; les règles de packages sont dans [frontieres-de-modules](frontieres-de-modules.md) |
| Cas d'utilisation | Non applicable : un seul acteur humain, le mainteneur, avec un seul geste, lancer le workflow ; les déclencheurs sont en V2 |
| Déploiement | Non applicable : rien n'est installé ; tout s'exécute sur les runners de GitHub Actions ou un poste de développement |
| Contexte externe | V2 (base NVD et service d'avis) |

### Que fait l'audit outillé à la demande, et quand échoue-t-il ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « SpotBugs produit
des rapports exploitables et un contrôle bloquant explicite », « Le périmètre analysé par SpotBugs est prouvé par
un décompte », « Une analyse PIT sans mutation couverte n'est pas un succès », « Dependency-Check distingue une
erreur d'un résultat », « Les composants hors du réacteur Maven restent visibles »

```mermaid
flowchart LR
  D["code-audit.yml (workflow_dispatch seul)"] --> SB["spotbugs : test-compile spotbugs:spotbugs"]
  D --> PIT["mutation : pitest:mutationCoverage sur un module"]
  D --> DC["dependency-check : aggregate livré puis tests, clé NVD"]
  D --> IJ["intellij-plugin : gradlew test spotbugsMain pitest"]
  SB --> SB1{"alerte absente de la base figée ?"}
  SB1 -->|"oui, si bloquant"| R1["échec"]
  SB --> SB2{"chaque module analysé en entier ?"}
  SB2 -->|"non"| R2["échec : UNPROVEN ou partiel"]
  PIT --> P1{"module conforme à minos-* ?"}
  P1 -->|"non"| R3["refus"]
  PIT --> P2{"rapport présent avec au moins un mutant couvert ?"}
  P2 -->|"non"| R4["échec"]
  DC --> DC1{"mise à jour NVD ou analyse en erreur, règle de suppression inutilisée ?"}
  DC1 -->|"oui"| R5["échec (distinct d'un résultat)"]
  SB --> ART["rapports publiés en artefacts"]
  PIT --> ART
  DC --> ART
  IJ --> ART
```

Chaque job a son entrée booléenne et tourne indépendamment. SpotBugs bloque contre une base d'alertes figée
(`quality/spotbugs-baseline`, comparée par `scripts/quality/audit-report-summary.py`), pas par `spotbugs:check`
(écart E2). Le périmètre réellement analysé est prouvé par un second passage en ligne de commande
(`scripts/quality/spotbugs-cli.py`). La couverture JaCoCo ne fait pas partie de ce workflow : elle est jugée à
chaque PR par `scripts/quality/check-jacoco.py` (capacité `controles-de-fusion`).

### Quels contrôles tournent à la demande, à chaque PR ou chaque semaine ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Le build habituel n'exécute ni SpotBugs ni PIT », « Les verrous npm livrés sont analysés par le gate de vulnérabilités », « Le catalogue des outils embarqués a une veille planifiée à couverture déclarée », « Gitleaks couvre l'historique complet et ne publie aucun secret », « Les tests d'architecture importent tout le réacteur avant d'appliquer une règle » ; : « Une dérogation OSV mal formée est refusée à chaque pull request », « La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile »

```mermaid
flowchart LR
  man(["Mainteneur"])
  pr(["Pull request"])
  cron(["Planification hebdomadaire"])
  subgraph gouv["Qualité et gouvernance (.github, scripts/quality)"]
    ca["code-audit.yml : SpotBugs, PIT, Dependency-Check"]
    sum["audit-report-summary.py, spotbugs-cli.py"]
    inv["pr-ci.yml, invariants : gardes statiques"]
    vul["pr-ci.yml, vulnerability-scan : verrous npm"]
    ver["pr-ci.yml, Verify"]
    gl["secret-scan.yml : Gitleaks"]
    eta["embedded-tools-advisories.yml : veille"]
    cat["check-embedded-tools-advisories.py"]
    wai["check-osv-waivers.py"]
    cli["osv_client.py"]
  end
  subgraph files["Plugin IntelliJ, Providers"]
    toml["osv-scanner.toml et verrous du même dossier"]
  end
  subgraph compo["Composition et frontières"]
    arch["ModuleArchitectureTest (minos-app)"]
  end
  nvd["Base NVD"]
  osv["Service d'avis de vulnérabilité"]
  man -->|"workflow_dispatch"| ca
  ca --> sum
  ca --> nvd
  pr --> inv
  pr --> vul
  pr --> ver
  pr --> gl
  ver --> arch
  cron --> eta
  eta --> cat
  eta -->|"--watch"| wai
  inv -->|"forme seule"| wai
  wai --> toml
  cat --> cli
  wai -->|"veille seulement"| cli
  cli --> osv
```

L'audit outillé ne part que d'un lancement manuel (`.github/workflows/code-audit.yml`) ; le build habituel ne charge
pas ses profils Maven. Les gardes statiques, le scan des verrous npm, Gitleaks et les tests d'architecture jugent
chaque PR. La veille des outils embarqués est planifiée à part : un avis publié dans la semaine ne bloque pas
une PR sans rapport (`.github/workflows/embedded-tools-advisories.yml`). Elle surveille aussi les dérogations OSV (V7),
dont une PR ne juge que la forme.

### Que refusent les gardes statiques du code à chaque PR ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Le nom d'une opération bornée dit son comportement au dépassement », « Un cache LRU pondéré n'est écrit qu'une fois », « La langue des commentaires de chaque module est déclarée », « Un fichier de production ne mêle pas deux langues hors d'une liste décroissante », « Le nombre de fichiers dont un commentaire cite un jalon ne peut que baisser », « Aucun identifiant de production ne porte un numéro de jalon », « Le tableau d'état de la mutation suit la liste des modules du reactor »

```mermaid
flowchart TD
  INV["job invariants : chaque gate, puis son auto-test"] --> BH["check-bounded-helpers.py"]
  INV --> MI["check-milestone-identifiers.py"]
  INV --> CL["check-comment-language.py"]
  INV --> MS["audit-report-summary.py mutation-status --check"]
  BH --> B1{"safeAdd ou safeMultiply, checkedAdd sans throw, carte à ordre d'accès hors du cache partagé et de la liste ?"}
  MI --> M1{"identifiant de production avec un jalon, hors de la liste connue ?"}
  CL --> C1{"langue non déclarée, langues mêlées hors liste ?"}
  CL --> C2{"compte de fichiers différent du maximum déclaré ?"}
  MS --> S1{"tableau de mutation différent des modules du reactor ?"}
  B1 & M1 & C1 & C2 & S1 -->|"oui"| KO["échec : fichier ou module nommé"]
  B1 & M1 & C1 & C2 & S1 -->|"non"| OK["succès"]
```

Les listes et les maxima ne peuvent que baisser : une entrée périmée échoue aussi, comme un compte devenu
inférieur au maximum (`scripts/quality/check-comment-language.py#check`). La configuration des langues est dans
`scripts/quality/comment-language.json`. Les règles du cache et des opérations bornées sont dans
`scripts/quality/check-bounded-helpers.py#check`.

### Quand l'inventaire Maven résolu fait-il échouer la pull request ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : cible, portée par le changement `scanner-l-inventaire-maven-resolu`

```mermaid
flowchart TD
  B(["clean verify réussi, Ubuntu"]) --> W["makeAggregateBom : target/sbom/minos.cdx.json"]
  W --> G{"Au moins un composant tiers versionné ?"}
  G -->|"non"| E(["Échec"])
  G -->|"oui"| S{"OSV-Scanner signale un avis, ou échoue ?"}
  S -->|"oui"| E
  S -->|"non"| OK(["Succès"])
```

### Comment le cache partagé tient-il ses bornes, et qui l'utilise ?

Type : classDiagram · Portée : existant vérifié · Exigences : « Un cache LRU pondéré n'est écrit qu'une fois », « Le cache partagé tient ses bornes et son poids », « Le cache partagé refuse un poids ou une borne invalide »

```mermaid
classDiagram
  class WeightedLruCache~K, V~ {
    -int maximumEntries
    -long maximumWeight
    -LinkedHashMap entries
    -long weight
    -long evictions
    +get(key) V
    +put(key, value, entryWeight) boolean
    +remove(key)
    +removeIf(filter)
    +size() int
    +weight() long
    -evictLeastRecentlyRead()
  }
  class Weighted~V~ {
    <<record>>
    V value
    long weight
  }
  class BudgetedViewCache
  class FileSemanticVectorStore
  class CorpusCache
  class SemanticSearchService
  class SemanticCorpusQueryService
  class ProgramGraphService
  class FingerprintConstrainedJavaProgramGraphProvider
  WeightedLruCache *-- Weighted
  BudgetedViewCache --> WeightedLruCache
  FileSemanticVectorStore --> WeightedLruCache
  CorpusCache --> WeightedLruCache
  SemanticSearchService --> WeightedLruCache
  SemanticCorpusQueryService --> WeightedLruCache
  ProgramGraphService --> WeightedLruCache
  FingerprintConstrainedJavaProgramGraphProvider --> WeightedLruCache
```

`minos-engine/src/main/java/com/minos/store/cache/WeightedLruCache.java` évince l'entrée lue le moins récemment tant
que le nombre d'entrées ou le poids dépasse sa borne ; un poids négatif ou une borne invalide est refusé. Les
utilisateurs sont dans `minos-storage` (`BudgetedViewCache`, `FileSemanticVectorStore`) et `minos-application` (les
autres). Les deux cartes à ordre d'accès admises ailleurs sont déclarées par nom dans
`scripts/quality/check-bounded-helpers.py`.

### Quel fichier de dérogation agit sur quel verrou ?

Type : flowchart (vue de composants, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance » ()

```mermaid
flowchart LR
  subgraph gouv["Qualité et gouvernance"]
    scan["pr-ci.yml, vulnerability-scan : osv-scan"]
  end
  subgraph prov["Providers : minos-provider-scip"]
    npm["scip-python-package-lock.json, scip-typescript-package-lock.json"]
  end
  subgraph plug["Plugin IntelliJ : minos-intellij"]
    locks["gradle.lockfile, buildscript-gradle.lockfile"]
    w1["osv-scanner.toml"]
    meta["gradle/verification-metadata.xml"]
    w2["gradle/osv-scanner.toml"]
  end
  scan --> npm
  scan --> locks
  scan --> meta
  w1 -->|"GHSA-3x3v-w654-m28m"| locks
  w2 -->|"GHSA-3x3v-w654-m28m"| meta
```

OSV-Scanner n'applique un `osv-scanner.toml` qu'aux verrous de son dossier, d'où les deux copies identiques. Les verrous
npm livrés n'ont pas de dérogation. Raison et échéance :
[chaîne d'approvisionnement](../../../developer/supply-chain.md#dépendances-du-plugin-intellij--verrou-et-sommes-aud-dep-04).

### Quand un avis fait-il échouer osv-scan ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance » ()

```mermaid
flowchart TD
  A(["OSV rend un avis pour une version verrouillée"]) --> F{"Dérogation dans le dossier du verrou ?"}
  F -->|"non"| KO(["Échec : paquet et avis nommés"])
  F -->|"oui"| I{"Même identifiant d'avis ?"}
  I -->|"non"| KO
  I -->|"oui"| D{"Échéance encore à venir ?"}
  D -->|"non"| KO
  D -->|"oui"| OK(["Avis ignoré, raison affichée"])
```

La dérogation se juge par identifiant d'avis : un nouvel avis sur une version déjà dérogée fait échouer le contrôle. Le jour
même de l'échéance, elle n'agit plus.

### Quand la veille signale-t-elle une dérogation OSV ?

Type : flowchart (activité ou décision, adaptation Mermaid) · Portée : existant vérifié · Exigences : « La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile » ()

```mermaid
flowchart TD
  D(["check-osv-waivers.py --watch"]) --> F{"Toutes les dérogations bien formées ?"}
  F -->|"non"| K1(["Code 1 : fichier et entrée"])
  F -->|"oui"| S{"OSV répond pour toutes les coordonnées ?"}
  S -->|"non"| K2(["Code 2 : alertes d'échéance affichées, aucun verdict sur l'utilité"])
  S -->|"oui"| E{"Échéance dans 21 jours ou moins ?"}
  E -->|"oui"| A["Alerte : à réévaluer"]
  E -->|"non"| M{"Échéance à plus de 180 jours ?"}
  M -->|"oui"| L["Alerte : date à rapprocher"]
  M -->|"non"| V{"Avis rendu pour un verrou du dossier ?"}
  L --> V
  A --> V
  V -->|"non"| R["Alerte : à retirer"]
  V -->|"oui"| N{"Autre dérogation ?"}
  R --> N
  N -->|"oui"| E
  N -->|"non"| B{"Une alerte au moins ?"}
  B -->|"oui"| K3(["Code 1 : fichier, avis, cause"])
  B -->|"non"| OK(["Code 0 : dérogations listées"])
```

Une dérogation inutile et proche de son échéance, ou à plus de 180 jours, donne les deux messages. Le même script, sans `--watch`, ne juge que
la forme à chaque PR, sans réseau et quelle que soit la date (`scripts/quality/check-osv-waivers.py#check`).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Le build habituel n'exécute ni SpotBugs ni PIT | aucun test ; configuration conforme | V2 | aucune ; configuration dans `pom.xml#audit-spotbugs` et `pom.xml#audit-mutation` (plugins liés aux seuls profils d'audit) | manquante |
| SpotBugs produit des rapports exploitables et un contrôle bloquant explicite | rapports par le workflow manuel ; `spotbugs:check` jamais lancé | V1 | `.github/workflows/code-audit.yml` (job `spotbugs`) | partielle |
| Aucune alerte n'est masquée pour obtenir un résultat vert | vrai aujourd'hui, non gardé | — | aucune ; filtre vide dans `quality/spotbugs-exclude.xml` | manquante |
| PIT ne mute qu'un périmètre déclaré et ajustable sans modifier de POM | par le workflow manuel seulement | V1 | `.github/workflows/code-audit.yml` (job `mutation`, `-DtargetClasses`) | partielle |
| Une analyse PIT sans mutation couverte n'est pas un succès | par le workflow manuel ; pas d'auto-test du résumé | V1 | `.github/workflows/code-audit.yml` (étape « Vérifier que PIT a réellement muté du code testé »), `scripts/quality/audit-report-summary.py` | partielle |
| Les commandes documentées correspondent à la configuration | aucun ; documentation partiellement périmée (E4) | — | aucune | manquante |
| L'état de la mutation par module est écrit une seule fois | aucun gate ; formule attendue absente (E5) | — | aucune | manquante |
| Un module sans rapport complet n'est pas compté comme analysé | code présent, ni test ni étape | — | aucune ; code dans `scripts/quality/audit-report-summary.py#pit_module` | manquante |
| Le nom d'une opération bornée dit son comportement au dépassement | tous | V3 | `scripts/quality/check-bounded-helpers.py` (auto-test `--self-test`) | couverte |
| Un cache LRU pondéré n'est écrit qu'une fois | tous | V3, V4 | `scripts/quality/check-bounded-helpers.py` (auto-test `--self-test`) | couverte |
| Le cache partagé tient ses bornes et son poids | tous | V4 | `minos-engine/src/test/java/com/minos/store/cache/WeightedLruCacheTest.java#evictsLeastRecentlyReadEntriesUntilTheWeightBoundHolds`, `minos-engine/src/test/java/com/minos/store/cache/WeightedLruCacheTest.java#concurrentReadsAndWritesKeepTheBoundsAndTheWeightConsistent` | couverte |
| Le cache partagé refuse un poids ou une borne invalide | tous | V4 | `minos-engine/src/test/java/com/minos/store/cache/WeightedLruCacheTest.java#negativeWeightIsRefusedWithoutChangingTheCache`, `minos-engine/src/test/java/com/minos/store/cache/WeightedLruCacheTest.java#invalidBoundsAreRefusedAtConstruction` | couverte |
| La langue des commentaires de chaque module est déclarée | tous (sous Linux) | V3 | `scripts/quality/check-comment-language.py` (auto-test `--self-test`), `scripts/quality/comment-language.json` | couverte |
| Un fichier de production ne mêle pas deux langues hors d'une liste décroissante | tous | V3 | `scripts/quality/check-comment-language.py` (auto-test `--self-test`) | couverte |
| Le nombre de fichiers dont un commentaire cite un jalon ne peut que baisser | tous | V3 | `scripts/quality/check-comment-language.py` (auto-test `--self-test`) | couverte |
| Les verrous npm livrés sont analysés par le gate de vulnérabilités | paquet vulnérable dans un verrou : pas de copie témoin | V2 | `.github/workflows/pr-ci.yml` (job `vulnerability-scan`) | partielle |
| Aucun verrou npm livré n'échappe au scan | tous | — | `scripts/quality/test_check_ci_wiring.py#test_a_shipped_lockfile_missing_from_the_scan_arguments_is_refused_by_name`, `scripts/quality/test_check_ci_wiring.py#test_the_repository_passes_its_shipped_lockfiles_and_a_copy_with_a_third_one_is_refused` | couverte |
| Le catalogue des outils embarqués a une veille planifiée à couverture déclarée | tous (veille réelle planifiée, comme voulu) | V2 | `scripts/quality/check-embedded-tools-advisories.py` (auto-test `--self-test`), `.github/workflows/embedded-tools-advisories.yml` | couverte |
| Aucun identifiant de production ne porte un numéro de jalon | tous | V3 | `scripts/quality/check-milestone-identifiers.py` (auto-test `--self-test`) | couverte |
| Retirer un jalon d'un identifiant ne change aucune surface publique | tous | — | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java`, `minos-intellij/src/test/java/com/minos/intellij/PluginDescriptorActionsTest.java#aChangedActionIdIsRefusedByName` | couverte |
| Le périmètre analysé par SpotBugs est prouvé par un décompte | par le workflow manuel ; pas d'auto-test | V1 | `scripts/quality/spotbugs-cli.py`, `.github/workflows/code-audit.yml` (étape « Prouver le périmètre analysé ») | partielle |
| Les tests d'architecture importent tout le réacteur avant d'appliquer une règle | tous (pas de test négatif « module non compilé ») | V2 | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleIsImportedCompletely` | couverte |
| Les règles d'architecture obligatoires reprennent uniquement des décisions établies | tous ; aucun contrôle ne lit l'ADR que cite une règle | — | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyPackageBelongsToOneModule`, `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleOnlyUsesItsAllowedModules` | partielle |
| Dependency-Check distingue une erreur d'un résultat | configuration et runs manuels consignés ; aucun test | V1 | `pom.xml`, `.github/workflows/code-audit.yml` (job `dependency-check`) | partielle |
| Les composants hors du réacteur Maven restent visibles | matrice sans gate ; Dependency-Check du plugin absent (E7) | V1 | `docs/developer/quality/code-audit-couverture.md` | partielle |
| Gitleaks couvre l'historique complet et ne publie aucun secret | historique complet et rédaction prouvés ; clone miroir et qualification manuels | V2 | `.github/workflows/secret-scan.yml`, `.gitleaks.toml` | partielle |
| Le tableau d'état de la mutation suit la liste des modules du reactor | 4/4 | V3 | `scripts/quality/audit-report-summary.py#mutation_status_problems`, `scripts/quality/audit-report-summary.py#mutation_status_self_test` (`mutation-status --check` et `--self-test`, job `invariants`) | couverte |
| Une mesure de mutation antérieure à une fusion de modules n'est pas reportée sur le module fusionné | 2/3 ; « Rapport produit par le workflow d'audit » attend une exécution de `.github/workflows/code-audit.yml` sur `main` | — | `docs/developer/quality/code-audit-couverture.md` (lignes `minos-storage` et `minos-explorer` « non exécuté »), `scripts/quality/audit-report-summary.py#mutation_status_self_test` | partielle |
| Le point d'entrée du gate des jalons exécute chacune de ses règles | tous ; « appel retiré » constaté sur des copies mutées, hors de la CI | — | `scripts/quality/check-milestone-identifiers.py#entry_point_problems` | couverte |
| Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance | 4/4, constatés à la main en local le 2026-12-30 avec OSV-Scanner v2.7.0 (la CI lance v2.7.1) sur l'arbre et des copies dégradées ; aucun test automatique | V5, V6 | `minos-intellij/osv-scanner.toml`, `minos-intellij/gradle/osv-scanner.toml`, `.github/workflows/pr-ci.yml` (job `vulnerability-scan`) | partielle |
| Une dérogation OSV mal formée est refusée à chaque pull request | 4/4 | V2 | `scripts/quality/check-osv-waivers.py`, `scripts/quality/test_check_osv_waivers.py#WaiverShapeTest` (job `invariants`) | couverte |
| La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile | 4/4, réponses simulées ; veille réelle lancée à la main le 2026-12-30 ; exécution planifiée à constater après la fusion | V2, V7 | `scripts/quality/check-osv-waivers.py#useless_waivers`, `scripts/quality/test_check_osv_waivers.py#WaiverWatchTest`, `.github/workflows/embedded-tools-advisories.yml` | couverte |
| Les dépendances Maven résolues sont analysées à chaque pull request | inventaire sans rien à juger et workflow sans l'analyse ; dépendance transitive vulnérable à constater en CI | V2 | `scripts/quality/check-maven-inventory.py`, `scripts/quality/test_check_maven_inventory.py#InventoryTest`, `scripts/quality/test_check_ci_wiring.py#MavenInventoryScanTest`, `.github/workflows/pr-ci.yml` | partielle |

Les gardes statiques portent leur auto-test en option (`--self-test`), exécuté par le job `invariants`.

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le scénario « Périmètre initial » attend trois classes `Hosted*` de `minos-engine` ; le POM mute toutes les classes `com.minos.*` du module, comme le dit la documentation | `pom.xml#targetClasses`, `docs/developer/quality/code-audit.md#La restriction initiale à trois classes` | Clos : spec corrigée par le changement `completer-les-vues-des-capacites` |
| E2 | La spec définit le contrôle bloquant SpotBugs comme `spotbugs:check` avec `failThreshold` ; le workflow bloque par comparaison à une base figée, qu'aucune exigence ne décrit | `.github/workflows/code-audit.yml#spotbugs_blocking`, `scripts/quality/audit-report-summary.py#compare_with_baseline` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |
| E3 | Le commentaire du POM nomme `target/spotbugs.html`, la spec et le workflow `target/reports/spotbugs.html` | `pom.xml#target/spotbugs.html` | [Proposition] Corriger le commentaire |
| E4 | La documentation dit que `code-audit.yml` n'a pas été exécuté hors du poste, alors que des runs GitHub l'ont exécuté ; elle donne aussi une commande `compile` là où le workflow exige `test-compile` | `docs/developer/quality/code-audit.md#Ce workflow n'a pas été exécuté sur GitHub`, `docs/developer/quality/code-audit.md#n'ont pas été exécutés hors de ce poste`, `docs/developer/quality/code-audit.md#compile spotbugs:check` | [Proposition] Mettre la documentation à jour |
| E5 | L'exigence attend la formule « modules sur 14 » une seule fois ; elle n'apparaît pas, le tableau unique utilisant une autre formulation | `docs/developer/quality/code-audit-couverture.md` | [Proposition] Ancrer le contrôle sur la structure du tableau, pas sur une phrase ([règle des gates](../../../developer/milestone-artifacts.md)) |
| E7 | Le job du plugin n'a pas de Dependency-Check, alors que la clé NVD est désormais validée en CI | `.github/workflows/code-audit.yml#Plugin IntelliJ (tests, SpotBugs, PIT)` | [Question] À ajouter ? |

## Questions ouvertes

- Faut-il qu'une partie de l'audit (SpotBugs contre sa base, par exemple) devienne un check de PR, ou la politique
  « audit à la demande seulement » est-elle définitive ?
