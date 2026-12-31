# Capacité `socle-d-execution` — dossier durable

Spec de référence : [openspec/specs/socle-d-execution/spec.md](../../../../openspec/specs/socle-d-execution/spec.md)
· Relevé au commit `3b516b1e` (2026-11-03) ; vues complétées et relues au commit `1a8223318`
(2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ;
V2 et V3 complétées par la règle 16 du gate de baseline, relevées sur la base du commit `0c1c8f3e3` (2026-12-29).

## Objet et périmètre

[Exigence] Les runtimes embarqués ou exigés par MINOS (JDK de la baseline, Node livré, toolchains de l'image)
sont des versions maintenues, énoncées une seule fois et contrôlées partout où elles sont écrites ; l'inventaire
de provenance de l'image reflète les binaires réellement installés. Acteurs : le mainteneur qui monte une
version, la CI qui la contrôle. Références : `docs/developer/TOOLCHAIN_POLICY.md`. Hors périmètre : la
qualification fonctionnelle des providers (la CI n'en exécute aucun).

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2 |
| Séquence nominale et refus | Non applicable : la capacité est faite de gates et d'une construction d'image ; l'activité remplace la séquence, refus compris |
| Activité ou décision | V1, V3, V4 |
| Domaine | Non applicable : les versions sont des valeurs de fichiers de configuration, sans type du domaine |
| États | Non applicable : une version est conforme ou refusée à chaque exécution, sans cycle de vie tenu par le code |
| Persistance | Non applicable : aucun schéma ; le catalogue `embedded-tools.json` et l'inventaire de l'image sont dans V1 et V2 |
| Packages | Non applicable : aucune dépendance entre packages ; les gates Python partagent seulement `gate_cli.py` |
| Cas d'utilisation | Non applicable : aucun acteur du produit ; le mainteneur édite une référence et la CI la contrôle (V2) |
| Déploiement | V5 |
| Contexte externe | Non applicable : les sources externes (images de base, archives des outils) sont dans V4 et V5 |

### Comment une version de Node ou de toolchain est-elle contrôlée, du catalogue à l'image qualifiée ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « Le runtime Node
livré est maintenu et de même majeur sur chaque plateforme », « L'inventaire de provenance de l'image reflète
les binaires installés »

```mermaid
flowchart LR
  CAT["embedded-tools.json : nodejs 24.20.0 (windows-x64, linux-x64), dockerArgs NODE_VERSION"] --> GATE
  subgraph GATE["check-tools-manifest.py (job invariants, chaque PR)"]
    N1{"majeurs Node identiques ?"}
    N2{"ARG du Dockerfile = catalogue ?"}
    N3{"inventaire sans littéral de version ?"}
    N4{"chaque archive épinglée vérifiée avant usage ?"}
  end
  N1 -->|non| R1["échec : plateformes et versions nommées"]
  N2 -->|non| R2["échec : Dockerfile:ligne"]
  N3 -->|non| R3["échec : literal version, ligne"]
  N4 -->|non| R6["échec : ARG d'empreinte et ligne"]
  GATE -->|"tout oui"| BUILD["construction de l'image : versions lues sur les binaires"]
  BUILD -->|"version vide ou non numérique"| R4["exit 1, inventaire non écrit"]
  BUILD --> INV["provider-inventory.json"]
  INV --> QUAL["qualify-docker-release.sh : inventaire comparé aux binaires du conteneur"]
  QUAL -->|écart| R5["échec : provider inventory toolchain mismatch"]
```

Le catalogue `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json` est la
source. Le gate `scripts/quality/check-tools-manifest.py` (fonctions `check_node_runtime`, `check_dockerfile`,
`check_provider_inventory`,
`check_archive_checks`) s'exécute à chaque PR ; la lecture des versions sur les binaires et l'arrêt sur une
version illisible ont lieu à la construction de l'image
(`docker/Dockerfile.mcp.release#unreadable toolchain version for the provider inventory`) ; la
comparaison finale n'a lieu que dans la qualification de release (`.github/workflows/docker-release-validation.yml`).
La baseline Java suit un contrôle parallèle (`scripts/quality/check-toolchain-baseline.py`, référence
`maven.compiler.release` de `pom.xml`), dessiné en V3.

### Quelle est la référence de chaque version, et qui doit s'y conformer ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigences : « La version de
Java est énoncée une seule fois et contrôlée partout », « Chaque wrapper de build exige l'empreinte de sa distribution »,
« Les versions de Maven écrites dans la documentation courante sont celles du wrapper ou de l'image », « Les versions de
Gradle écrites dans la documentation courante sont celles du wrapper », « La version majeure de Java écrite dans les pages
de prérequis est celle de la baseline »

```mermaid
flowchart LR
  subgraph REF["Références"]
    POM["pom.xml : maven.compiler.release"]
    MW[".mvn/wrapper/maven-wrapper.properties"]
    GW["minos-intellij/gradle/wrapper/gradle-wrapper.properties"]
    CAT["embedded-tools.json (Providers, minos-provider-scip)"]
  end
  subgraph GATES["Qualité et gouvernance"]
    TB["check-toolchain-baseline.py"]
    TM["check-tools-manifest.py"]
  end
  subgraph CONS["Sites contrôlés"]
    WF["workflows : java-version"]
    DF["Dockerfile : FROM eclipse-temurin"]
    ARG["Dockerfile.mcp.release : ARG de version et d'empreinte"]
    DOC["TOOLCHAIN_POLICY.md, AGENTS.md, openspec/config.yaml"]
    DOCS["STATUS, ROADMAP et pages de MAVEN_DOCUMENTS"]
    PRE["README.md et pages de prérequis de JAVA_DOCUMENTS"]
  end
  POM --> TB
  MW --> TB
  GW --> TB
  CAT --> TM
  TB -->|"Java"| WF
  TB -->|"Java"| DF
  TB -->|"Java et fin de support"| DOC
  TB -->|"Maven, Gradle, Temurin"| DOCS
  TB -->|"majeurs JDK et Java"| PRE
  TM -->|"valeur égale au catalogue"| ARG
```

Chaque version a une seule référence ; les autres écritures sont des copies que les gates comparent. La version de Maven
en a deux, le wrapper et l'`ARG MAVEN_VERSION` de l'image, et un document peut citer l'une ou l'autre
(`scripts/quality/check-toolchain-baseline.py#check_maven_mentions`). Les étapes du plugin IntelliJ sont reconnues par
une liste fermée, `PLUGIN_JAVA_STEPS`. Les pages de prérequis ont leur propre liste, `JAVA_DOCUMENTS` : les règles sur
Maven, Gradle et Temurin ne les lisent pas, sauf `docs/user/docker-runtime.md`, qui est dans les deux listes.

### Comment le gate de baseline juge-t-il Java, les wrappers et la documentation ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « La version de Java
est énoncée une seule fois et contrôlée partout », « La politique de toolchain nomme la fin de support de chaque
baseline », « Aucun workflow n'installe une baseline Java précédente », « La somme du wrapper Maven est écrite sous la
forme que lit mvnw », « Le numéro de Temurin écrit dans la documentation courante est celui de la baseline »,
« La version majeure de Java écrite dans les pages de prérequis est celle de la baseline »

```mermaid
flowchart TD
  A["check-toolchain-baseline.py"] --> J{"une seule valeur de maven.compiler.release ?"}
  J -->|"non"| KO["échec : fichier, ligne et version attendue"]
  J -->|"oui"| J1{"enforcer, java-version et images Temurin sur ce majeur ?"}
  J1 -->|"non"| KO
  J1 -->|"oui"| J2{"politique, AGENTS.md et config.yaml sur ce majeur, fin de support datée ?"}
  J2 -->|"non"| KO
  J2 -->|"oui"| T{"majeurs Temurin des documents courants égaux ?"}
  T -->|"non"| KO
  A --> W{"chaque wrapper : HTTPS et empreinte SHA-256 valide ?"}
  W -->|"non"| KO
  W -->|"oui"| W1{"forme lue par mvnw ?"}
  W1 -->|"non"| KO
  A --> V{"versions de Maven et de Gradle des documents égales à leur référence ?"}
  V -->|"non, ou document absent"| KO
  T -->|"oui"| P{"pages de prérequis présentes, majeurs JDK et Java égaux ?"}
  P -->|"non"| KO
  P -->|"oui"| OK["succès : nombre de sites comparés"]
  W1 -->|"oui"| OK
  V -->|"oui"| OK
```

Les branches sont indépendantes et leurs échecs se cumulent (`scripts/quality/check-toolchain-baseline.py#check`). Sans
baseline Java lisible, ni les majeurs Temurin ni ceux des pages de prérequis ne sont comparés : l'échec est déjà acquis.
Une page de prérequis sans majeur est acceptée (`#check_java_mentions`). `#mvnw_form_failures` existe
parce que `mvnw` ignore une somme mal écrite au lieu de la refuser. Le verrouillage des dépendances du plugin
(`#check_plugin_locks`) n'est pas dessiné.

### Comment une archive de l'image est-elle prouvée vérifiée avant son premier usage ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Chaque archive
épinglée de l'image est vérifiée avant usage », « Le contrôle d'une archive de l'image porte sur le fichier téléchargé
avant tout usage », « Aucun motif de shell ne désigne une archive vérifiée de l'image »

```mermaid
flowchart TD
  A["check-tools-manifest.py : chaque ARG d'empreinte du catalogue"] --> B{"consommé par une seule instruction RUN ?"}
  B -->|"non"| KO["échec : ARG et ligne"]
  B -->|"oui"| C{"RUN commence par set -e, sans rien qui désarme le contrôle ?"}
  C -->|"non"| KO
  C -->|"oui"| D{"une seule ligne sha256sum -c sur cet ARG ?"}
  D -->|"non"| KO
  D -->|"oui"| E{"motif de shell dans l'instruction ?"}
  E -->|"oui"| KO
  E -->|"non"| F{"origine du fichier ?"}
  F -->|"curl"| G{"fichier écrit par curl, sans usage avant le contrôle ?"}
  F -->|"Coursier"| H{"empreinte tirée de la liste de cs fetch, puis mode offline ?"}
  G -->|"non"| KO
  H -->|"non"| KO
  G -->|"oui"| OK["archive comptée comme vérifiée"]
  H -->|"oui"| OK
```

La preuve est statique : `scripts/quality/check-tools-manifest.py#check_archive_checks` lit le Dockerfile, sans construire
l'image. `#single_consumer` refuse une empreinte jamais utilisée, `#disarming_failures` un `|| true` ou un `set +e`,
`#use_before_check_failures` une extraction faite trop tôt. Les jars résolus par Coursier ont leurs propres règles
(`#classpath_failures`), car leur liste n'est connue qu'après la résolution.

### Quels runtimes chaque étape de l'image de release embarque-t-elle ?

Type : flowchart (adaptation d'un diagramme de déploiement UML) · Portée : existant vérifié · Exigences : « Le produit se
construit et s'exécute sur un JDK LTS maintenu », « L'inventaire de provenance de l'image reflète les binaires
installés »

```mermaid
flowchart LR
  subgraph SRC["Étapes sources, épinglées par digest"]
    RUST["rust-toolchain"]
    GO["go-toolchain"]
    NET["dotnet-toolchain"]
    LIC["licenses : eclipse-temurin 21 jdk"]
  end
  subgraph Q["query : eclipse-temurin 21 jre, utilisateur 10001"]
    QJ["minos.jar, com.minos.mcp.MinosMcpServer"]
  end
  subgraph AD["admin : eclipse-temurin 21 jdk, utilisateur 10001"]
    AJ["minos.jar"]
    NODE["Node 24.20.0, scip-typescript, scip-python"]
    TOOLS["Maven, Coursier, scip-clang, rust-analyzer, scip-dotnet"]
    INV["provider-inventory.json"]
  end
  LIC -->|"licences"| Q
  LIC -->|"licences"| AD
  RUST -->|"cargo, rustup"| AD
  GO -->|"go"| AD
  NET -->|"dotnet"| AD
  NODE -->|"version lue"| INV
```

L'image `query` ne contient ni toolchain ni provider ; seule `admin` porte de quoi indexer. Les versions de .NET, Go,
Rust et Node de l'inventaire sont lues sur les binaires copiés, dans la même construction
(`docker/Dockerfile.mcp.release#dotnet_sdk_version`). Le runtime Java de l'installeur Windows n'est pas dans cette vue : voir
[la vue de déploiement natif](../deployment-native.md).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Le runtime Node livré est maintenu et de même majeur sur chaque plateforme | 1/3 (`NODE_VERSION` contrôlé par la règle générique d'ARG ; providers Node non exécutés) | V1 | `scripts/quality/test_check_tools_manifest.py#test_node_majors_that_differ_between_platforms_are_refused`, `scripts/quality/test_check_tools_manifest.py#test_the_shipped_catalogue_with_an_older_node_major_on_linux_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_dockerfile_version_that_differs_from_the_catalogue_is_refused` | partielle |
| L'inventaire de provenance de l'image reflète les binaires installés | 2/3 (version illisible : logique du Dockerfile, aucun test exécuté) | V1, V5 | `scripts/quality/test_check_tools_manifest.py#test_a_literal_version_in_the_provider_inventory_is_refused_with_its_line`, `scripts/quality/test_check_tools_manifest.py#test_an_inventory_version_that_comes_from_no_variable_is_refused`, `scripts/ci/qualify-docker-release.sh#provider inventory toolchain mismatch` | partielle |
| Le produit se construit et s'exécute sur un JDK LTS maintenu | 1/4 (refus d'un autre JDK et runtime embarqué non exécutés ; dialogue MCP par `java -jar` sur un Java 21 réel : aucun test trouvé) | V5 | `scripts/quality/test_check_toolchain_baseline.py#test_an_enforcer_left_on_the_previous_java_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_an_image_left_on_the_previous_java_is_refused`, `.github/workflows/pr-ci.yml` (jobs `Verify` Linux et Windows) | partielle |
| La version de Java est énoncée une seule fois et contrôlée partout | 4/4 | V2, V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_workflow_left_on_the_previous_java_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_the_plugin_steps_in_java_21_are_accepted_by_a_closed_list`, `scripts/quality/test_check_toolchain_baseline.py#test_java_21_outside_the_closed_list_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_an_agents_file_or_an_openspec_config_with_another_java_is_refused` | couverte |
| La politique de toolchain nomme la fin de support de chaque baseline | 2/2 hors registre des risques (non contrôlé) | V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_policy_without_an_end_of_support_date_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_support_line_about_another_java_is_refused` | partielle |
| Aucun workflow n'installe une baseline Java précédente | 2/3 (candidat A construit pour une autre version : refus de `qualify-docker-upgrade.ps1` sans test exécuté) | V3 | `scripts/quality/test_check_toolchain_baseline.py#test_an_upgrade_qualification_installs_no_other_java_than_the_baseline`, `scripts/quality/test_check_toolchain_baseline.py#test_the_repository_is_in_agreement_with_its_pom`, `scripts/ci/qualify-docker-upgrade.ps1#Resolve-CandidateJavaHome` | partielle |
| Chaque wrapper de build exige l'empreinte de sa distribution | tous | V2, V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_missing_sum_is_refused_for_each_wrapper`, `scripts/quality/test_check_toolchain_baseline.py#test_an_empty_short_or_uppercase_sum_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_distribution_over_http_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_the_repository_pins_both_distributions` | couverte |
| Les versions de Gradle écrites dans la documentation courante sont celles du wrapper | 4/4 ; une version écrite sans le mot « Gradle » juste avant n'est pas lue | V2, V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_stale_version_is_refused_with_its_line`, `scripts/quality/test_check_toolchain_baseline.py#test_the_version_of_the_wrapper_is_accepted_in_the_same_writings`, `scripts/quality/test_check_toolchain_baseline.py#test_the_version_of_another_tool_is_not_read`, `scripts/quality/test_check_toolchain_baseline.py#GradleMentionTest.test_a_missing_document_is_refused`, `scripts/quality/check-toolchain-baseline.py` (dépôt réel) | couverte |
| Chaque archive épinglée de l'image est vérifiée avant usage | tous | V1, V4 | `scripts/quality/test_check_tools_manifest.py#test_a_check_followed_by_or_true_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_an_instruction_without_errexit_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_an_archive_unzipped_before_its_check_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_missing_check_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_the_shipped_dockerfile_verifies_every_catalogued_archive` | couverte |
| Les versions de Maven écrites dans la documentation courante sont celles du wrapper ou de l'image | tous | V2, V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_stale_wrapper_version_is_refused_with_both_references`, `scripts/quality/test_check_toolchain_baseline.py#test_the_version_of_the_image_is_accepted`, `scripts/quality/test_check_toolchain_baseline.py#test_the_repository_writes_no_stale_maven_version` | couverte |
| La somme du wrapper Maven est écrite sous la forme que lit mvnw | tous | V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_maven_sum_that_mvnw_would_not_read_is_refused_with_its_line`, `scripts/quality/test_check_toolchain_baseline.py#test_a_maven_sum_without_a_final_newline_is_refused_with_its_line`, `scripts/quality/test_check_toolchain_baseline.py#test_spaces_after_the_equals_sign_and_the_gradle_escape_are_accepted`, `scripts/quality/test_check_toolchain_baseline.py#test_a_copy_of_the_repository_with_a_space_before_the_equals_sign_is_refused` | couverte |
| Le contrôle d'une archive de l'image porte sur le fichier téléchargé avant tout usage | tous | V4 | `scripts/quality/test_check_tools_manifest.py#test_an_archive_used_by_its_relative_name_before_its_check_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_errexit_turned_off_by_its_long_name_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_check_of_a_file_no_curl_writes_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_the_shipped_dockerfile_with_the_node_check_after_tar_is_refused` | couverte |
| Le numéro de Temurin écrit dans la documentation courante est celui de la baseline | tous | V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_status_line_on_another_temurin_major_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_policy_on_another_temurin_major_in_bold_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_an_image_reference_on_another_major_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_copy_of_the_status_on_another_major_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#TemurinMentionTest.test_a_missing_document_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_the_same_lines_on_the_baseline_are_accepted`, `scripts/quality/test_check_toolchain_baseline.py#test_temurin_without_a_major_is_ignored`, `scripts/quality/test_check_toolchain_baseline.py#test_a_major_is_read_whatever_the_case`, `scripts/quality/test_check_toolchain_baseline.py#test_a_major_on_the_next_line_is_read_and_named_by_its_own_line`, `scripts/quality/test_check_toolchain_baseline.py#test_the_second_major_of_an_enumeration_is_read`, `scripts/quality/test_check_toolchain_baseline.py#test_an_unrelated_number_after_the_baseline_is_not_read`, `scripts/quality/test_check_toolchain_baseline.py#test_the_repository_writes_no_other_temurin_major`, `scripts/quality/check-toolchain-baseline.py`, `scripts/quality/test_check_toolchain_baseline.py#TemurinMentionTest` | couverte |
| Aucun motif de shell ne désigne une archive vérifiée de l'image | tous | V4 | `scripts/quality/test_check_tools_manifest.py#test_an_archive_named_through_a_glob_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_glob_before_the_check_is_refused`, `scripts/quality/test_check_tools_manifest.py#test_a_quoted_pattern_and_a_test_bracket_are_no_glob` | couverte |
| La version majeure de Java écrite dans les pages de prérequis est celle de la baseline | 4/4 ; seul le premier majeur d'une énumération est lu | V2, V3 | `scripts/quality/test_check_toolchain_baseline.py#test_a_stale_major_is_refused_and_the_baseline_accepted_in_the_same_writing`, `scripts/quality/test_check_toolchain_baseline.py#test_a_major_on_the_next_line_is_named_by_its_own_line`, `scripts/quality/test_check_toolchain_baseline.py#test_every_page_of_the_list_is_read`, `scripts/quality/test_check_toolchain_baseline.py#test_an_unrelated_writing_is_not_read`, `scripts/quality/test_check_toolchain_baseline.py#test_a_later_version_allowed_after_the_baseline_is_accepted`, `scripts/quality/test_check_toolchain_baseline.py#test_a_missing_page_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_copy_of_the_installation_page_on_another_major_is_refused`, `scripts/quality/check-toolchain-baseline.py` (dépôt réel) | couverte |

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | Le scénario « Providers Node qualifiés dans l'image » attend que la qualification indexe des fixtures TypeScript et Python avec scip-typescript et scip-python ; elle importe un artefact SCIP versionné sans exécuter de provider, et la fixture Python du dépôt (`fixtures/python/python-simple/pyproject.toml`) n'y est pas utilisée | `scripts/ci/qualify-docker-release.sh#import-scip` | Clos : spec précisée par le changement `completer-les-vues-des-capacites` |
| E2 | Le scénario « Politique sans date de fin de support » exige que le gate nomme la section ; il nomme seulement le fichier | `scripts/quality/test_check_toolchain_baseline.py#test_a_policy_without_an_end_of_support_date_is_refused` | [Proposition] Aligner le message ou le scénario |
| E3 | « Ligne LTS maintenue » : le gate ne compare que les majeurs | `scripts/quality/check-tools-manifest.py#check_node_runtime` | [Question] Comment prouver qu'une ligne est maintenue (date de fin de support au catalogue ?) |
| E4 | Le registre des risques pour une baseline proche de sa fin de support n'est contrôlé par aucun gate | `scripts/quality/check-toolchain-baseline.py` | [Proposition] Contrôle à ajouter ou exigence à préciser |

## Questions ouvertes

- Le refus d'un JDK hors baseline par Maven Enforcer n'est prouvé que par sa configuration (`pom.xml`) : faut-il
  une exécution de `validate` sous un autre JDK en CI ?
