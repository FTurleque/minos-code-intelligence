# Capacité `controles-de-fusion` — dossier durable

Spec de référence : [openspec/specs/controles-de-fusion/spec.md](../../../../openspec/specs/controles-de-fusion/spec.md)
· Relevé au commit `64d131e4` (2026-11-04) ; vues complétées et relues au commit `1a8223318`
(2026-12-23) ;
citations de ligne relues et converties en membres au commit `f46b6014f` (2026-12-24) ;
vue du contrôle des dossiers complétée et vue des scénarios qualité ajoutée au commit `0f406006e` (2026-12-29) ;
vue de la table des scopes de couverture ajoutée au commit `dca88474d` (2026-12-29) ;
V18 et V19 relues, V22 ajoutée sur la base `9b4427e94` (2026-12-30) ;
V10 complétée et V23 ajoutée sur la base `0c09e773d` (2026-12-30) ;
V24 et V25 ajoutées sur la base `9f341a80d` (2026-12-30).

## Objet et périmètre

[Exigence] Une pull request n'est fusionnable que si les checks déclarés dans le dépôt
(`.github/required-checks.json`) rendent tous un verdict vert ; chaque check exigé peut toujours rendre ce
verdict, chaque auto-test de gate est exécuté une fois, la couverture est jugée par scope et par système, et les
workflows sont durcis (actions et runners épinglés, délais, jeton non conservé). Acteurs : l'auteur d'une PR, la
CI, le mainteneur qui règle le ruleset GitHub. Hors périmètre : le contenu de chaque gate, couvert par la
capacité qu'il protège.

## Vues

| Vue | Où, ou pourquoi non applicable |
|---|---|
| Composants | V2, V11, V14, V18, V24 |
| Séquence nominale et refus | Non applicable : la capacité est faite de gates et de workflows ; l'activité de chaque famille (V3 à V10, V12, V13, V15 à V17, V19 à V23, V25) remplace la séquence, refus compris |
| Activité ou décision | V1, V3, V4, V5, V6, V7, V8, V9, V10, V12, V13, V15, V16, V17, V19, V20, V21, V22, V23, V25 |
| Domaine | Non applicable : les gates échangent des listes de messages d'échec ; le seul type partagé, `Fact` de `scripts/quality/literal_gate.py`, est décrit sous V7 |
| États | Non applicable : un gate rend un verdict en une exécution et ne garde aucun état d'une pull request à l'autre |
| Persistance | Non applicable : aucun schéma ; les fichiers écrits (`jacoco-gate.json`, preuve de mise à niveau) sont des artefacts d'un run |
| Packages | Non applicable : des scripts Python isolés, sans package ; leurs deux modules communs (`gate_cli.py`, `literal_gate.py`) sont dans V2 |
| Cas d'utilisation | Non applicable : une seule interaction, ouvrir une pull request ; la mesure manuelle du ruleset est dans V1 et V3 |
| Déploiement | Non applicable : rien n'est déployé ; les systèmes d'exécution (Ubuntu 24.04, Windows Server 2022) sont dans V1 et V4 |
| Contexte externe | V2 (GitHub, SonarCloud, Docker Hub) |

### Comment une pull request est-elle jugée avant fusion ?

Type : flowchart (organigramme de décision, non UML) · Portée : existant vérifié · Exigences : « Les checks exigés
pour une fusion sont déclarés dans le dépôt », « Un check exigé peut toujours rendre un verdict », « Chaque
auto-test de gate est exécuté par le job des invariants », « Un auto-test n'est pas compté comme une seconde
exécution d'un gate », « Le plugin IntelliJ rend un verdict sur toute pull request »

```mermaid
flowchart TD
  PR["Pull request vers main"] --> W["Workflows exigés sans filtre paths (pr-ci.yml, secret-scan.yml, intellij-plugin.yml, release-promotion-gate.yml)"]
  W --> INV["Job invariants : gates Python et leurs auto-tests"]
  W --> VER["Jobs Verify Linux et Windows : mvnw clean verify, gate JaCoCo une fois par système"]
  W --> PLG["IntelliJ plugin (gate) : portée calculée, verdict toujours rendu"]
  W --> DKR["Docker upgrade evidence gate : portée calculée, verdict toujours rendu"]
  W --> OTH["osv-scan, Gitleaks, SonarCloud"]
  INV --> CW{"check-ci-wiring.py : chaque contexte exigé = un job ; chaque auto-test exécuté ; chaque gate a un auto-test"}
  INV --> SE{"check-single-execution.py : chaque contrôle lourd une fois par système"}
  INV --> WP{"check-workflow-pins.py : SHA, timeout, jeton non conservé, runner épinglé"}
  CW -->|"non"| KO["check rouge : fusion bloquée"]
  SE -->|"non"| KO
  WP -->|"non"| KO
  VER -->|"seuil ou scope sans plancher"| KO
  PLG -->|"job en échec, annulé ou sauté à tort"| KO
  DKR -->|"preuve absente, qualification en échec ou sautée à tort"| KO
  OTH -->|"alerte"| KO
  CW --> OK{"tous les checks de required-checks.json verts et branche à jour ?"}
  SE --> OK
  WP --> OK
  OK -->|"oui"| M["fusion possible"]
  OK -->|"non"| KO
  RS["verify-ruleset.py, lancé à la main"] -.->|"compare le ruleset réel à required-checks.json"| OK
```

Le ruleset GitHub « Protect main » se règle à la main ; `scripts/quality/verify-ruleset.py` mesure à la
demande l'écart entre ce ruleset et la liste déclarée (0 conforme, 1 écart, 2 lecture impossible). L'exigence
« branche à jour » ne relève que de ce réglage manuel (écart E6). Le job `gate` du plugin s'exécute toujours
(`if: always()`) et refuse un job sauté alors que la portée l'incluait. Le check « Docker upgrade evidence gate »
relève du second ruleset déclaré, « Release promotion gate (main only) ».

Les portées calculées du plugin et de la qualification Docker lisent le diff sans détection de renommage
(`scripts/ci/plugin-gate.py`, fonction `changed_files`) : l'ancien chemin d'un fichier renommé compte comme le
nouveau, et déplacer une source vers `docs/` ou `src/test/` laisse la pull request concernée.

### Quelles parties portent les contrôles de fusion, et de quoi dépendent-elles ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Exigences : « Les checks
exigés pour une fusion sont déclarés dans le dépôt », « La vérification du câblage CI des gates n'est écrite qu'une
fois », « Les deux chemins d'un renommage comptent dans une portée calculée »

```mermaid
flowchart LR
  subgraph EXT["Systèmes externes"]
    GH["GitHub : rulesets et checks"]
    SC["SonarCloud"]
    DH["Docker Hub"]
  end
  subgraph QG["Qualité et gouvernance"]
    RC["required-checks.json"]
    WF["pr-ci.yml, secret-scan.yml, intellij-plugin.yml, release-promotion-gate.yml"]
    GQ["scripts/quality : gates de câblage, de couverture, de workflows et de sources"]
    GD["scripts/docs : gates des documents, liens et dossiers"]
    PG["scripts/ci/plugin-gate.py"]
    DG["scripts/ci/docker-gate.py"]
    CLI["gate_cli.py"]
    LG["literal_gate.py"]
  end
  subgraph DIST["Distribution"]
    EV["check-docker-upgrade-evidence.py"]
  end
  PLUG["Plugin IntelliJ (minos-intellij)"]
  GH -->|"déclenche"| WF
  RC -.->|"déclare ce que le ruleset doit exiger"| GH
  WF -->|"job invariants"| GQ
  WF -->|"job invariants"| GD
  WF --> PG
  WF --> DG
  WF --> EV
  WF -->|"analyse, SONAR_TOKEN"| SC
  WF -->|"images épinglées"| DH
  GQ -->|"lit"| RC
  GQ --> CLI
  GD --> CLI
  GQ --> LG
  GD --> LG
  DG -->|"changed_files"| PG
  PG -->|"portée"| PLUG
```

Les gates ne connaissent pas GitHub : ils lisent le dépôt extrait. Seul `scripts/quality/verify-ruleset.py`, lancé à
la main, interroge le ruleset réel. `scripts/ci/docker-gate.py#scope` réutilise
`scripts/ci/plugin-gate.py#changed_files`, donc une seule lecture du diff pour les deux portées. Le contrôle de câblage
commun est `scripts/quality/gate_cli.py#find_ci_wiring_violations`.

### Comment le dépôt garantit-il que chaque check exigé et chaque auto-test s'exécutent vraiment ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Un check exigé
peut toujours rendre un verdict », « Un job exigé qui attend d'autres jobs s'exécute quel que soit leur résultat »,
« Chaque auto-test de gate est exécuté par le job des invariants », « Tout gate a un auto-test », « Les gates sans
auto-test sont une liste fermée qui ne peut que diminuer », « L'écart entre le ruleset réel et la liste déclarée se
mesure à la demande »

```mermaid
flowchart TD
  M["check-ci-wiring.py lit required-checks.json"] --> A{"source application ?"}
  A -->|"oui"| T
  A -->|"non"| B{"workflow lancé sur pull_request, sans paths, un job portant ce nom ?"}
  B -->|"non"| KO["échec : contexte et cause nommés"]
  B -->|"oui"| C{"job avec needs sans if always() ?"}
  C -->|"oui"| KO
  C -->|"non"| T{"chaque test_*.py et chaque --self-test cité dans le job invariants ?"}
  T -->|"non"| KO
  T -->|"oui"| R{"verify-ruleset.py lancé par un workflow sur l'état réel ?"}
  R -->|"oui"| KO
  R -->|"non"| G{"chaque check-*.py a un auto-test, ou figure dans GATES_WITHOUT_SELF_TEST avec sa raison ?"}
  G -->|"non, ou entrée périmée"| KO
  G -->|"oui"| OK["câblage conforme"]
  H["verify-ruleset.py, à la main"] --> H1{"ruleset lu ?"}
  H1 -->|"non"| H2["code 2"]
  H1 -->|"oui"| H3["code 0 : conforme, code 1 : contextes manquants ou en trop"]
```

`scripts/quality/check-ci-wiring.py#check` cumule tous les échecs ; le dessin suit l'ordre de lecture d'un contexte
(`#check_required_checks`, `#reachability_problem`, `#waiting_problem`), puis celui des auto-tests
(`#check_self_tests_are_wired`, `#check_every_gate_has_a_self_test`). Un contexte de source `application` (SonarCloud)
est accepté sans vérification (écart E5). Les autres règles du gate (fichiers de verrouillage livrés, publication du
plugin, permissions des workflows appelés) ne sont pas dessinées : elles relèvent de la chaîne de livraison.

### Comment un scope de couverture est-il jugé sur le système courant ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Le rapport de
couverture d'un scope est celui du module qui produit ses classes », « Un scope sans plancher pour le système courant
échoue », « Une classe propre à une plateforme est jugée sur sa plateforme », « Le gate de couverture applique les deux
planchers d'une classe », « Un plancher de classe empêche un store de se cacher dans son paquet »

```mermaid
flowchart TD
  S["check-jacoco.py : scope de SCOPES"] --> P{"--skip-scope, ou scope d'un autre système ?"}
  P -->|"oui"| SK["SKIPPED avec sa raison"]
  P -->|"non"| M{"rapport du module trouvé ?"}
  M -->|"non, ou build directory inconnu"| KO["FAIL : cause nommée"]
  M -->|"oui"| X{"chaque préfixe et chaque exclusion désignent des classes ?"}
  X -->|"non"| KO
  X -->|"oui"| F{"plancher déclaré pour ce système ?"}
  F -->|"non"| KO
  F -->|"oui"| L{"lignes et branches du scope au plancher ?"}
  L -->|"non"| KO
  L -->|"oui"| C{"prefixMinimums : chaque classe au-dessus de ses deux planchers ?"}
  C -->|"non"| KC["FAIL : classe nommée"]
  C -->|"oui"| OK["PASS"]
  SK --> J["jacoco-gate.json"]
  KO --> J
  KC --> J
  OK --> J
  J --> E{"un FAIL ?"}
  E -->|"oui"| K1["code 1"]
  E -->|"non"| K0["code 0"]
```

La décision est celle de `scripts/quality/check-jacoco.py#main`, le rapport d'un module celui de `#module_report`, le
plancher du système celui de `#floor_for`. Un rapport agrégé absent arrête le gate avant tout scope, avec le code 2 ; les
autres échecs se cumulent. Le job Windows saute `m30-postgresql-pgvector`. Deux contrôles portent sur la
table elle-même et non sur un rapport : `#missing_zone_declarations` et `#trust_boundary_floor_problems` ne sont appelés
que par `scripts/quality/jacoco_gate_self_test.py#run_self_test`, donc par le job `invariants` ; leur décision est V21.

### Comment la portée d'une pull request décide-t-elle de la qualification Docker et du plugin ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Le gate de
preuve Docker rend un verdict sur toute pull request », « Une pull request n'échappe à la qualification Docker que par
une liste fermée de chemins », « Les deux chemins d'un renommage comptent dans une portée calculée », « Le plugin
IntelliJ rend un verdict sur toute pull request »

```mermaid
flowchart TD
  D["job changes : git diff --no-renames --name-only"] --> Q{"diff lisible ?"}
  Q -->|"non : base inconnue, erreur Git, déclenchement manuel"| IN["concernée"]
  Q -->|"oui"| K{"Docker : tous les chemins dans la liste d'exclusion ? Plugin : aucun chemin de PLUGIN_PATHS ?"}
  K -->|"non"| IN
  K -->|"oui"| OUT["hors portée : jobs lourds sautés"]
  IN --> RUN["docker-upgrade-qualification, ou plugin et windows-ownership"]
  RUN --> V
  OUT --> V["job de verdict, if always()"]
  V --> V1{"job changes réussi ?"}
  V1 -->|"non"| KO["check rouge"]
  V1 -->|"oui"| V2{"un job en échec ou annulé ?"}
  V2 -->|"oui"| KO
  V2 -->|"non"| V3{"job sauté alors que la portée l'incluait ?"}
  V3 -->|"oui"| KO
  V3 -->|"non"| V4{"Docker concerné : preuve de mise à niveau valide ?"}
  V4 -->|"non"| KO
  V4 -->|"oui, ou sans objet"| OK["check vert"]
```

Les deux listes ont des sens opposés : `scripts/ci/docker-gate.py#is_excluded` énumère ce qui n'a aucun effet sur
l'image, `scripts/ci/plugin-gate.py#in_scope` ce qui concerne le plugin. Dans le doute, les deux déclarent la pull
request concernée. Le verdict est rendu par `scripts/ci/docker-gate.py#decide` et `scripts/ci/plugin-gate.py#verdict` ;
la preuve Docker est relue ensuite par `scripts/release/check-docker-upgrade-evidence.py`. `FORBIDDEN_PROBES`, rejoué par
l'auto-test, empêche d'élargir la liste d'exclusion à un fichier de l'image.

### Qu'est-ce qui rend un workflow refusé avant même de s'exécuter sur main ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Le jeton du dépôt
n'est pas conservé après le checkout », « Chaque job a un délai maximal », « Le runner et l'outil de build d'un workflow
sont épinglés », « Les identifiants de registre ne restent pas exposés au code d'une pull request sans nécessité », « Un
secret n'accompagne pas la compilation du code d'une pull request », « L'analyse d'une pull request ne lit aucune
configuration du scanner venue de la pull request », « La relecture écrite porte sur l'action qui reçoit le jeton
d'analyse »

```mermaid
flowchart TD
  W["check-workflow-pins.py : chaque workflow"] --> A{"actions par SHA, runner non flottant ?"}
  A -->|"non"| KO["échec : fichier, ligne et job"]
  A -->|"oui"| B{"timeout-minutes sur chaque job à runs-on, persist-credentials false ?"}
  B -->|"non"| KO
  B -->|"oui"| C{"docker logout dès la première étape run après la connexion, ou job de DOCKER_LOGIN_KEPT ?"}
  C -->|"non"| KO
  C -->|"oui"| P{"lancé par pull_request ?"}
  P -->|"non"| R
  P -->|"oui"| S{"env de job ou de workflow refusé (V16), ou secret à côté de code du dépôt ?"}
  S -->|"oui"| KO
  S -->|"non"| T{"job à SONAR_TOKEN : sonar-project.properties refusé avant l'analyse, hôte, organisation et projet écrits ?"}
  T -->|"non"| KO
  T -->|"oui, ou sans objet"| R{"supply-chain.md décrit le commit et la version de l'action qui reçoit SONAR_TOKEN ?"}
  R -->|"non"| KO
  R -->|"oui"| OK["workflows conformes"]
```

Le gate cumule les échecs (`scripts/quality/check-workflow-pins.py#check`). Le délai, le jeton du dépôt et la connexion
au registre sont jugés par `#find_job_hardening_violations`, les secrets par `#find_secret_violations`, sans liste
d'exception, l'analyse par `#find_scanner_configuration_violations` et la relecture par `#find_sonar_review_violations`.
Le job `sonar` respecte cette séparation : il télécharge les rapports et les classes des jobs `verify` et ne compile rien.
Le refus de `gradle-version:` vient d'un autre gate, `scripts/quality/check-toolchain-baseline.py`.

### Comment l'auto-test d'un gate littéral prouve-t-il que chaque fait affirmé est gardé ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « L'auto-test d'un
gate littéral refuse une mutation par fait affirmé »

```mermaid
flowchart TD
  A["self_test : évaluer le gate sur le dépôt"] --> B{"gate vert et au moins un Fact relevé ?"}
  B -->|"non"| KO["auto-test en échec"]
  B -->|"oui"| C["fait suivant : file, absent, require, forbid, pattern, forbid-pattern, rule"]
  C --> D{"mutation en mémoire disponible ?"}
  D -->|"non"| P["problème : fait sans mutation"]
  D -->|"oui"| E["réévaluer le gate sur la copie mutée"]
  E --> F{"gate en échec ?"}
  F -->|"non"| P2["problème : mutation acceptée"]
  F -->|"oui"| G{"message nommant le fait ?"}
  G -->|"non"| P3["problème : échec pour une autre cause"]
  G -->|"oui"| N["mutation refusée, comptée"]
  P --> H{"dernier fait ?"}
  P2 --> H
  P3 --> H
  N --> H
  H -->|"non"| C
  H -->|"oui"| I{"un problème ?"}
  I -->|"oui"| KO
  I -->|"non"| OK["auto-test vert"]
```

`scripts/quality/literal_gate.py#Fact` enregistre le genre, le libellé, la valeur et les fichiers de chaque affirmation
faite par `require`, `forbid`, `require_pattern`, `forbid_pattern`, `require_file`, `forbid_file` ou `check`. La mutation
est dérivée du genre (`#_derived_mutation`), ou déclarée par le gate pour une règle libre. Elle ne touche que la lecture
en mémoire : aucun fichier du dépôt n'est modifié.

### Comment les fins de ligne et les copies de fonctions restent-elles saines dans les fichiers suivis ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Un script POSIX
est extrait en LF quel que soit le réglage du clone », « Le contrôle des fins de ligne échoue fermé », « Un fichier à fin
de ligne épinglée est enregistré sans retour chariot », « Les fichiers batch suivis ont leur fin de ligne épinglée »,
« Les fonctions de scripts recopiées restent identiques »

```mermaid
flowchart TD
  subgraph EOL["check-posix-script-eol.py"]
    A{"git présent, racine du dépôt, au moins un script POSIX ?"}
    B{"scripts POSIX et propriétés du wrapper : eol=lf et i/lf ?"}
    C{"autres fichiers épinglés : enregistrés sans retour chariot ?"}
    D{"fichiers .cmd et .bat hors fixtures : eol=crlf ?"}
  end
  subgraph TW["check-twin-script-functions.py"]
    F{"gate et auto-test câblés sans condition ?"}
    G{"chaque entrée de TWINS : deux fichiers, définitions présentes, corps identiques ?"}
    H{"copie identique hors de TWINS ?"}
  end
  A -->|"non"| KO["échec, code 1"]
  A -->|"oui"| B
  B --> C
  C --> D
  D --> OKE["fins de ligne conformes"]
  F --> G
  G --> H
  H -->|"non"| OKT["copies conformes"]
  B -->|"non"| KO
  C -->|"non"| KO
  D -->|"non"| KO
  F -->|"non"| KO
  G -->|"non"| KO
  H -->|"oui"| KO
```

Les attributs et le contenu enregistré viennent de Git (`scripts/quality/check-posix-script-eol.py#eol_entries`), jamais
de l'arbre extrait, qui dépend du réglage du clone. `#require_repository_root` et le refus sur zéro script empêchent un
succès à vide. Côté fonctions PowerShell, `scripts/quality/check-twin-script-functions.py#undeclared_copies` ferme la
liste dans l'autre sens : une copie identique non déclarée échoue aussi.

### Comment un test qui ne vérifie rien est-il empêché de compter comme réussi ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Aucun test ne
passe à vide derrière un retour anticipé de plateforme », « Les retours anticipés de plateforme tolérés sont une liste
fermée et motivée », « Un test sans lien symbolique est sauté ou en échec, jamais réussi », « Un saut décidé par la
présence d'un lien est refusé hors d'un catch »

```mermaid
flowchart TD
  A["check-test-platform-guards.py : sources de test Java"] --> Z{"au moins une source ?"}
  Z -->|"non"| KO["échec : fichier, ligne, extrait"]
  Z -->|"oui"| L{"saut ou return décidé par la réussite d'un lien symbolique ?"}
  L -->|"oui"| KL["échec sans exception possible : utiliser TestSymbolicLinks"]
  L -->|"non"| P{"return gardé par le système d'exploitation ?"}
  P -->|"non"| X
  P -->|"oui"| E{"fichier dans EXCEPTIONS ?"}
  E -->|"non"| KO
  E -->|"oui"| M{"garde dans une méthode de test ?"}
  M -->|"oui"| KO
  M -->|"non"| X{"chaque exception a une raison et son nombre exact d'occurrences ?"}
  X -->|"non"| KO
  X -->|"oui"| OK["gardes conformes"]
```

`scripts/quality/check-test-platform-guards.py#check` lit le texte Java masqué de ses commentaires et littéraux ; la
lecture est lexicale, d'où les formes non lues citées en traçabilité. L'aide `TestSymbolicLinks` saute le test sous
Windows et le fait échouer ailleurs. Un test propre à un système passe par `@EnabledOnOs`, qui le compte comme sauté.

### Comment les documents, leurs liens et leurs preuves sont-ils tenus au dépôt ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Les documents
courants nomment les rulesets déclarés et aucun risque ouvert ne vise une branche retirée », « Les liens relatifs des
changements archivés mènent à un fichier du dépôt », « Un lien archivé sans cible n'est toléré que par une liste
nominative », « Les liens et ancres des documents courants mènent à leur cible », « Une preuve de dossier désigne une
définition unique » ; ajoutées par le changement `relire-arc42-contre-le-code` : « Le retour à une version antérieure est
documenté avec ses conditions », « Les sections arc42 relues portent la date de leur relecture » ; par le changement
`citer-les-adr-en-vigueur-dans-l-architecture` : « Un document d'architecture ne cite un ADR archivé que par exception
nommée », « Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture »

```mermaid
flowchart TD
  I["job invariants"] --> D["check-current-docs.py"]
  I --> L["check-archived-change-links.py"]
  I --> C["check-capability-dossiers.py"]
  I --> A["check-adr-citations.py"]
  D --> D1{"rulesets cités déclarés, aucun risque ouvert sur develop ?"}
  D --> D2{"retour arrière : une section 13 bis, trois données nommées, arc42 08 y renvoie sans promesse ?"}
  D --> D3{"sept sections arc42 : une ligne de relecture datée, avec un commit ?"}
  L --> L0{"archives présentes ?"}
  L0 -->|"oui"| L1{"cible archivée existante, à la casse près ?"}
  L1 -->|"non"| L2{"entrée motivée de TOLERATED_LINKS ?"}
  L --> L3{"documents courants : cible et ancre existantes ?"}
  C --> C1{"chaque exigence tracée une fois, chaque preuve existante ?"}
  C1 -->|"oui"| C2{"chemin#35;membre : une seule définition ?"}
  A --> A1{"chaque ADR cité : en vigueur, identifiant complet, ou exception nommée ?"}
  D1 -->|"non"| KO["échec : fichier, ligne ou exigence nommés"]
  D2 -->|"non"| KO
  D3 -->|"non"| KO
  L0 -->|"non"| KO
  L2 -->|"non, ou entrée périmée"| KO
  L3 -->|"non"| KO
  C1 -->|"non"| KO
  C2 -->|"absente ou homonyme"| KO
  A1 -->|"non"| KO
  D1 -->|"oui"| OK["documents conformes"]
  D2 -->|"oui"| OK
  D3 -->|"oui"| OK
  L1 -->|"oui"| OK
  L2 -->|"oui"| OK
  L3 -->|"oui"| OK
  C2 -->|"oui"| OK
  A1 -->|"oui"| OK
```

Les quatre gates sont indépendants ; le dernier est détaillé en V23. Les noms de rulesets viennent de `.github/required-checks.json`
(`scripts/docs/check-current-docs.py#validate_branch_model_documents`). Le retour arrière est jugé par
`scripts/docs/check-current-docs.py#validate_rollback_conditions`, la ligne de relecture par
`scripts/docs/check-current-docs.py#validate_reviewed_pages` : cette date ne prouve pas que la page est exacte. `scripts/docs/check-archived-change-links.py#resolve`
compare la casse, pour qu'un lien valide sous Windows le soit aussi sous Linux. Une preuve homonyme se cite
`Classe.membre` (`scripts/docs/check-capability-dossiers.py#member_problem`). Aucun gate ne contrôle les décomptes
d'auto-test des documents d'état ni les versions écrites dans les vues arc42.

### Qui lit et qui écrit le cache Maven de la CI ?

Type : flowchart (adaptation d'un diagramme de composants UML) · Portée : existant vérifié · Règle : seul le contrôle
Verify de main écrit le cache Maven

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    PR["pr-ci.yml, job verify"]
    GATE["check-workflow-pins.py"]
    AUTRES["Autres workflows Maven"]
  end
  subgraph DIST["Distribution"]
    REL["release-windows.yml, job build"]
  end
  CACHE[("Cache Maven de main")]
  PR -->|"écrit, sur main seulement"| CACHE
  REL -->|"écrit, exception nommée"| CACHE
  CACHE -->|"lecture seule"| AUTRES
  GATE -.->|"contrôle"| PR
  GATE -.->|"contrôle"| REL
  GATE -.->|"contrôle"| AUTRES
```

Une entrée du cache est immuable : le premier job qui l'enregistre en fixe le contenu. L'exception et sa raison sont dans
`scripts/quality/check-workflow-pins.py#MAVEN_CACHE_WRITERS` ; la règle est décrite dans
[la page supply-chain](../../../developer/supply-chain.md#cache-maven-des-workflows).

### Quand une étape qui touche au cache est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Règle : seul le contrôle
Verify de main écrit le cache Maven

```mermaid
flowchart TD
  E(["Étape d'un workflow"]) --> S{"setup-java avec cache maven, ou cache illisible ?"}
  S -->|"illisible"| KO(["Refusée, fichier et ligne"])
  S -->|"maven"| V{"Job verify de pr-ci.yml ?"}
  V -->|"oui"| X{"Expression exacte sur main ?"}
  X -->|"oui"| OK(["Acceptée"])
  X -->|"non"| KO
  V -->|"non"| R{"cache-read-only vaut true ?"}
  R -->|"oui"| OK
  R -->|"non"| N{"Exception nommée ?"}
  N -->|"oui"| OK
  N -->|"non"| KO
  S -->|"non"| C{"actions/cache ou cache/save, workflow de pull request ?"}
  C -->|"oui"| KO
  C -->|"non"| OK
```

La décision est celle de `scripts/quality/check-workflow-pins.py#find_maven_cache_violations`. Une exception qui ne
correspond plus à aucune étape est refusée à part, après la lecture de tous les workflows
(`#find_stale_maven_cache_writers`). Le contenu d'une action locale n'est pas lu.

### Quels fichiers la règle des documents courants lit-elle ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Les liens et
ancres des documents courants mènent à leur cible »

```mermaid
flowchart TD
  F(["Fichier Markdown suivi par Git"]) --> D{"Sous docs/ ou .claude/ ?"}
  D -->|"non"| N(["Non lu par cette règle"])
  D -->|"oui"| H{"Sous docs/project/history/ ou docs/project/audits/ ?"}
  H -->|"oui"| N
  H -->|"non"| L{"Cible et ancre existantes ?"}
  L -->|"oui"| OK(["Accepté"])
  L -->|"non"| KO(["Refusé : fichier, ligne, cible"])
```

Le périmètre est celui de `scripts/docs/check-archived-change-links.py#current_documents`. L'auto-test écrit le même lien
cassé dans des zones courantes de `docs/` et de `.claude/`, qui le refusent, et dans le `SUIVI.md` d'un audit daté, qui
n'est pas lu. Une zone créée plus tard n'a pas de cas tant qu'il n'est pas ajouté.

### Que lit le contrôle des dossiers dans un dossier ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Un dossier de capacité
ne cite aucune ligne de fichier » (ajoutée par le changement `citer-les-preuves-de-dossier-par-membre`) ; ajoutées par le
changement `prouver-les-scenarios-qualite` : « Un scénario qualité cite une preuve qui existe ou se dit non automatisé »,
« Les deux relevés des scénarios qualité listent les mêmes scénarios »

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    G["check-capability-dossiers.py"]
    subgraph DOS["Dossier de capacité"]
      TR["Traçabilité"]
      VU["Vues"]
      EC["Écarts et autres sections"]
    end
  end
  subgraph DOC["Documentation"]
    S10["arc42 10 : Méthode de vérification"]
    SC["quality/scenarios.md : Vérification"]
  end
  SRC["Fichiers cités du dépôt"]
  G -->|"statuts, chemins, lignes interdites, membres"| TR
  G -->|"types, blocs Mermaid, lignes interdites, membres"| VU
  G -->|"lignes interdites, membres"| EC
  G -->|"scénarios et preuves"| S10
  G -->|"scénarios et preuves"| SC
  G -->|"existence, définitions"| SRC
```

Les deux règles qui lisent tout le dossier sont `scripts/docs/check-capability-dossiers.py#check_members` et
`scripts/docs/check-capability-dossiers.py#check_line_citations`. L'existence d'un chemin cité sans membre n'est
contrôlée que dans la traçabilité. Des deux relevés des scénarios qualité, le gate ne lit que les identifiants et la
vérification (`scripts/docs/check-capability-dossiers.py#check_quality_scenarios`).

### Quand une citation de dossier est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Un dossier de
capacité ne cite aucune ligne de fichier » (même changement)

```mermaid
flowchart TD
  C(["Texte entre accents graves, hors bloc de code"]) --> F{"Nom de fichier suivi de deux-points et d'un nombre ?"}
  F -->|"oui"| KO(["Refusée : dossier, ligne et citation"])
  F -->|"non"| M{"Forme chemin#35;membre ?"}
  M -->|"non"| OK(["Acceptée"])
  M -->|"oui"| E{"Fichier existant ?"}
  E -->|"non"| KO
  E -->|"oui"| L{"Java, Kotlin, Python ou JavaScript ?"}
  L -->|"oui"| D{"Une seule définition ?"}
  L -->|"non"| W{"Présent comme mot entier ?"}
  D -->|"oui"| OK
  D -->|"non"| KO
  W -->|"oui"| OK
  W -->|"non"| KO
```

Une version, une étiquette d'image ou une adresse IP avec port n'est pas un nom de fichier. Une ligne citée sans accents
graves, en toutes lettres ou sans son fichier (`:12`) et un membre cité sans son chemin ne sont pas lus : la revue les relève.

### Quand une ligne d'un env de job est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Règle : un env de job ou de
workflow ne référence que l'identifiant Docker Hub

```mermaid
flowchart TD
  L(["Ligne d'un env de workflow, de job, de conteneur ou de service, lancé par pull_request"]) --> E{"Entrée lisible, clé et valeur sur la ligne ?"}
  E -->|"non"| KO(["Refusée, fichier et ligne"])
  E -->|"oui"| S{"Référence un secret ?"}
  S -->|"non"| OK(["Acceptée"])
  S -->|"oui"| D{"Seul secret DOCKERHUB_USERNAME, sous ce nom ?"}
  D -->|"oui"| OK
  D -->|"non"| KO
```

La décision est celle de `scripts/quality/check-workflow-pins.py#_shared_env_violations`. La lecture d'un `env:` s'arrête
à sa première ligne illisible : ce qui la suit n'est rattaché à aucune entrée. L'`env:` d'une étape n'est pas jugé ici :
`#_step_secrets` relève toute référence au contexte `secrets` dans l'étape, et V6 refuse un tel secret à côté de code du
dépôt. `#_job_container_violations` lit `container:` et `services:`, dont elle admet les `credentials:`.
Les formes lues et refusées sont décrites dans
[la page supply-chain](../../../developer/supply-chain.md#jeton-sonarcloud-et-code-dune-pull-request-aud-dep-05).

### Quand l'index des dossiers est-il refusé ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Règle : l'index des dossiers
donne le nombre réel de diagrammes

```mermaid
flowchart TD
  T(["Index des dossiers"]) --> U{"Un seul tableau à colonnes Dossier et Diagrammes ?"}
  U -->|"non"| KO(["Refusé, cause et dossier nommés"])
  U -->|"oui, chaque ligne"| F{"Lien lisible vers un dossier existant ?"}
  U -->|"oui, chaque dossier"| L{"Une seule ligne dans l'index ?"}
  F -->|"non"| KO
  F -->|"oui"| L
  L -->|"non"| KO
  L -->|"oui"| E{"Nombre lisible ?"}
  E -->|"non"| KO
  E -->|"oui"| N{"Égal aux blocs Mermaid sous Vues ?"}
  N -->|"non"| KO
  N -->|"oui"| OK(["Accepté"])
```

La décision est celle de `scripts/docs/check-capability-dossiers.py#check_index`. Le décompte vient de `#mermaid_starts`,
que la règle « un seul diagramme par vue » partage : un bloc Mermaid montré dans un autre bloc de code est un exemple et
ne compte pas. La colonne « Vues dessinées » n'est pas lue.

### Quels fichiers le générateur du catalogue et son auto-test relient-ils ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences : « Le catalogue
généré refuse une ligne de commande qu'il ne sait pas lire » ; ajoutées par le changement
`aligner-la-reference-publique-sur-le-catalogue` : « Le guide de la CLI nomme chaque commande du catalogue et chaque
opération ide », « Un nombre d'outils MCP écrit dans un document courant est celui du catalogue », « Le guide des surfaces
donne les codes de sortie de la CLI »

```mermaid
flowchart LR
  subgraph PROD["Produit"]
    AIDE["MinosCli : USAGE"]
    IDE["IdeIntelligenceCommand : USAGE"]
    OUTILS["MinosMcpTools : TOOL_COUNT"]
    CODES["CliExitCodes"]
  end
  subgraph DOC["Documentation"]
    GUIDE["docs/user/cli.md"]
    SURF["public-surfaces.md"]
    PAGES["documents courants"]
  end
  subgraph QG["Qualité et gouvernance"]
    GEN["product-facts.py"]
    TEST["test_product_facts.py"]
    CAT["product-facts.md"]
    JOB["pr-ci.yml, job invariants"]
  end
  AIDE -->|"commandes"| GEN
  IDE -->|"opérations"| GEN
  OUTILS -->|"outils"| GEN
  CODES -->|"codes de sortie"| GEN
  GEN -.->|"compare les commandes et opérations montrées"| GUIDE
  GEN -.->|"compare les codes listés"| SURF
  GEN -.->|"compare les nombres d'outils"| PAGES
  GEN -->|"génère, compare avec --check"| CAT
  JOB -->|"--check"| GEN
  JOB -->|"exécute"| TEST
  TEST -.->|"aides de test et aide réelle"| GEN
```

Le générateur lit aussi les versions, les providers, les formats et les réglages, non dessinés ici. Il ne lit pas le routage de
la CLI : l'accord entre l'aide et les commandes acceptées est tenu par
`minos-cli/src/test/java/com/minos/cli/StableCliHelpTest.java#theCommandTableMatchesTheTopLevelUsage`. Le câblage de
l'auto-test est tenu par `scripts/quality/check-ci-wiring.py#check_self_tests_are_wired`.

### Que devient chaque ligne de l'aide de la CLI ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Règle : le catalogue généré
refuse une ligne de commande qu'il ne sait pas lire

```mermaid
flowchart TD
  L(["Ligne de l'aide"]) --> V{"Vide, ligne d'usage ou phrase finale, au texte exact ?"}
  V -->|"oui"| I(["Ignorée"])
  V -->|"non"| T{"Titre de section : majuscule au début, seul deux-points à la fin ?"}
  T -->|"oui"| S(["Section courante"])
  T -->|"non"| X{"Code de sortie, dans la section des codes de sortie ?"}
  X -->|"oui"| I
  X -->|"non"| C{"Nom d'un ou deux mots, deux espaces au moins, description ?"}
  C -->|"oui"| OK(["Commande du catalogue"])
  C -->|"non"| KO(["Échec, ligne citée"])
```

La décision est celle de `scripts/docs/product-facts.py#cli_commands`. L'aide propre à chaque commande n'est pas lue,
sauf la liste d'opérations de `ide` (V22).

### Quand un scénario qualité est-il refusé ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences ajoutées par le
changement `prouver-les-scenarios-qualite` : « Un scénario qualité cite une preuve qui existe ou se dit non automatisé »,
« Les deux relevés des scénarios qualité listent les mêmes scénarios »

```mermaid
flowchart TD
  P(["arc42 10 et quality/scenarios.md"]) --> A{"Présentes, avec au moins un scénario ?"}
  A -->|"non"| KO(["Refus : page, scénario, citation"])
  A -->|"oui"| B{"Mêmes identifiants lisibles, chacun une fois ?"}
  B -->|"non"| KO
  B -->|"oui"| V{"Une seule vérification, non vide ?"}
  V -->|"non"| KO
  V -->|"oui"| N{"Nom de test sans chemin, ou fichier de test sans membre ?"}
  N -->|"oui"| KO
  N -->|"non"| C{"Chaque preuve citée existe, membre compris ?"}
  C -->|"non"| KO
  C -->|"oui"| L{"Commence par Non automatisé ?"}
  L -->|"oui"| R{"Raison écrite après deux-points ?"}
  R -->|"non"| KO
  R -->|"oui"| OK(["Accepté"])
  L -->|"non"| D{"Au moins une preuve citée ?"}
  D -->|"non"| KO
  D -->|"oui"| OK
```

La décision est celle de `scripts/docs/check-capability-dossiers.py#verification_problems` pour une vérification, et de
`#check_quality_scenarios` pour l'accord des deux pages. Le gate cumule ses refus : l'ordre du dessin n'arrête pas la
lecture. Un titre ou une ligne écrits dans un bloc de code ou un commentaire
HTML ne comptent pas. Le gate ne juge ni si le test cité prouve le
scénario, ni si la raison écrite est bonne.

### Quand la table des scopes de couverture est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : « Les zones créées
après la mesure de référence sont sous un scope nominatif », « Les classes de la frontière de confiance des providers ont
un plancher de branches minimal » ; ajoutée par le changement `borner-la-couverture-des-zones-de-decembre` : « Les classes
qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal »

```mermaid
flowchart TB
  e["entrée de ZONE_SCOPES ou de TRUST_BOUNDARY_MINIMUMS"] --> s{"scope déclaré ?"}
  s -->|"non"| ko["refus : scope nommé, et la classe s'il y en a une"]
  s -->|"oui"| c{"classe nommée par l'entrée ?"}
  c -->|"non"| ok["entrée acceptée"]
  c -->|"oui"| p{"classe dans les préfixes ?"}
  p -->|"non"| ko
  p -->|"oui"| f{"plancher de classe présent ?"}
  f -->|"non"| ko
  f -->|"oui"| m{"minimum déclaré et plancher inférieur ?"}
  m -->|"oui"| ko
  m -->|"non"| ok
```

Une entrée de `scripts/quality/check-jacoco.py#ZONE_SCOPES` est jugée par
`scripts/quality/check-jacoco.py#missing_zone_declarations`, sans minimum ; une entrée de
`scripts/quality/check-jacoco.py#TRUST_BOUNDARY_MINIMUMS` par
`scripts/quality/check-jacoco.py#trust_boundary_floor_problems`. Les refus se cumulent : une classe absente des préfixes
est aussi jugée sur son plancher. Le retrait d'un préfixe sans plancher de classe n'est pas vu : la classe retombe sous
le scope `global`, et la relecture de la table est le seul contrôle.

### Quand la référence publique est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences ajoutées par le
changement `aligner-la-reference-publique-sur-le-catalogue` : « Le guide de la CLI nomme chaque commande du catalogue et
chaque opération ide », « Un nombre d'outils MCP écrit dans un document courant est celui du catalogue », « Le guide des
surfaces donne les codes de sortie de la CLI »

```mermaid
flowchart TD
  S(["product-facts.py --check"]) --> L{"Aides, codes et catalogue lisibles, documents trouvés ?"}
  L -->|"non"| KO(["Échec : élément nommé, code 2"])
  L -->|"oui"| G{"Chaque commande et opération ide montrée dans cli.md ?"}
  G -->|"non"| E["Écart noté : fichier, valeur, geste à faire"]
  G -->|"oui"| N{"Chaque nombre d'outils égal au catalogue ?"}
  E --> N
  N -->|"non"| E2["Écart noté"]
  N -->|"oui"| C{"Mêmes codes de sortie des deux côtés ?"}
  E2 --> C
  C -->|"non"| E3["Écart noté"]
  C -->|"oui"| B{"Au moins un écart noté ?"}
  E3 --> B
  B -->|"oui"| KO2(["Échec : tous les écarts, code 2"])
  B -->|"non"| J{"Catalogue généré à jour ?"}
  J -->|"non"| KO1(["Échec : régénérer, code 1"])
  J -->|"oui"| OK(["Conforme"])
```

La décision est celle de `scripts/docs/product-facts.py#check_public_reference`. Les documents courants sont la liste fermée
`scripts/docs/product-facts.py#CURRENT_DOCUMENTS`. Sans `--check`, les mêmes refus empêchent la régénération. Un nombre écrit
en toutes lettres et la prose qui entoure une commande ne sont pas lus
([gates qualité](../../../developer/quality-gates.md#catalogue-généré-product-factspy)).

### Quand une citation d'ADR est-elle refusée ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences ajoutées par le
changement `citer-les-adr-en-vigueur-dans-l-architecture` : « Un document d'architecture ne cite un ADR archivé que par
exception nommée », « Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture »

```mermaid
flowchart TD
  D(["Lecture"]) --> V{"Registre, archives, pages et citations non vides, aucun numéro des deux côtés ?"}
  V -->|"non"| KO(["Refus"])
  V -->|"oui"| N{"Pour chaque citation : où est le numéro ?"}
  N -->|"nulle part"| KO1(["Refus : page, ligne, numéro"])
  N -->|"archives"| X{"Exception pour cette page et ce numéro ?"}
  X -->|"non"| KO1
  X -->|"oui"| OK(["Citation acceptée"])
  N -->|"registre"| P{"Préfixe présent et exact ?"}
  P -->|"non"| KO2(["Refus : identifiant attendu"])
  P -->|"oui"| OK
  OK --> F{"À la fin : une exception sans raison, ou sans citation ?"}
  F -->|"oui"| KO3(["Refus : exception nommée"])
  F -->|"non"| S(["Conforme"])
```

Les pages lues sont celles de `scripts/docs/check-adr-citations.py#pages`, les formes reconnues celles de
`scripts/docs/check-adr-citations.py#citations`, la décision est dans `scripts/docs/check-adr-citations.py#refusal`. Tous
les refus d'une exécution sont listés. Le gate ne juge pas si l'ADR cité porte l'affirmation : la relecture le fait
([gates qualité](../../../developer/quality-gates.md#citations-dadr-check-adr-citationspy)).

### Quel document d'état est comparé à quelle source ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant vérifié · Exigences ajoutées par le changement
`reconcilier-l-etat-du-projet-et-le-registre-des-risques` : « Le registre des risques ne garde ni statut transitoire ni workflow absent », « L'état du projet n'est pas daté avant sa section la plus récente », « Le suivi d'audit nomme chaque sprint qui a un tableau »

```mermaid
flowchart LR
  CCD["check-current-docs.py"]
  subgraph etat["Documents d'état"]
    REG["register.md : risques actifs"]
    STATUS["STATUS.md : en-tête et titres"]
    SUIVI["audits/**/SUIVI.md : titres de sprint"]
  end
  subgraph sources["Sources comparées"]
    WF[".github/workflows/"]
    SPR["docs/project/sprints/SPR-n/"]
  end
  CCD --> REG
  CCD --> STATUS
  CCD --> SUIVI
  CCD --> WF
  CCD --> SPR
```

L'état du projet est comparé à lui-même : son en-tête contre ses titres.

### Quand un document d'état est-il refusé ?

Type : flowchart (adaptation d'un diagramme d'activité UML) · Portée : existant vérifié · Exigences : les trois mêmes

```mermaid
flowchart TD
  S(["evaluate"]) --> R{"Tableau des risques actifs lu, sans statut transitoire ?"}
  R -->|"non"| KO(["Refus : document, ligne ou titre, valeur"])
  R -->|"oui"| W{"Chaque workflow cité existe ?"}
  W -->|"non"| KO
  W -->|"oui"| D{"En-tête daté, pas avant le titre le plus récent ?"}
  D -->|"non"| KO
  D -->|"oui"| P{"Chaque SPR-n a sa section Sprint n ?"}
  P -->|"non"| KO
  P -->|"oui"| OK(["Accepté"])
```

Les décisions sont `scripts/docs/check-current-docs.py#validate_risk_register`,
`scripts/docs/check-current-docs.py#validate_state_date` et `scripts/docs/check-current-docs.py#validate_sprint_sections`.
Les trois règles sont indépendantes et leurs refus se cumulent : l'ordre du dessin n'arrête pas la lecture
([gates qualité](../../../developer/quality-gates.md#documents-détat-check-current-docspy)).

## Traçabilité

| Exigence | Scénarios couverts | Vue | Preuves | Statut |
|---|---|---|---|---|
| Les checks exigés pour une fusion sont déclarés dans le dépôt | la liste minimale n'est imposée nulle part (E1) | V1, V2, V3 | `scripts/quality/test_check_ci_wiring.py#test_a_consistent_tree_passes_and_counts_what_it_resolved`, `scripts/quality/test_check_ci_wiring.py#test_a_context_without_a_job_is_refused`, `.github/required-checks.json` | partielle |
| Un check exigé peut toujours rendre un verdict | tous | V1, V3 | `scripts/quality/test_check_ci_wiring.py#test_a_workflow_filtered_by_paths_is_refused`, `scripts/quality/test_check_ci_wiring.py#test_a_missing_workflow_file_is_refused_not_ignored`, `scripts/quality/test_check_ci_wiring.py#test_a_workflow_that_does_not_start_on_pull_request_is_refused` | couverte |
| L'écart entre le ruleset réel et la liste déclarée se mesure à la demande | comparaison testée ; exécution réelle manuelle | V1, V3 | `scripts/quality/test_verify_ruleset.py#test_a_missing_check_is_named`, `scripts/quality/test_verify_ruleset.py#test_an_unreadable_payload_exits_two_never_zero`, `scripts/quality/test_check_ci_wiring.py#test_reading_the_ruleset_in_a_workflow_without_a_recorded_payload_is_refused` | couverte |
| Chaque auto-test de gate est exécuté par le job des invariants | une étape conditionnée compte quand même (E2) | V1, V3 | `scripts/quality/test_check_ci_wiring.py#test_a_test_script_that_no_invariants_step_runs_is_refused`, `scripts/quality/test_check_ci_wiring.py#test_a_script_with_a_self_test_option_must_be_called_with_it`, `scripts/quality/test_check_ci_wiring.py#test_a_test_run_by_another_job_does_not_count` | couverte |
| Un auto-test n'est pas compté comme une seconde exécution d'un gate | refus « gate JaCoCo lancé dans les invariants » sans auto-test (E4) | V1 | `scripts/quality/test_check_single_execution.py#test_a_self_test_line_is_not_a_second_execution`, `scripts/quality/test_check_single_execution.py#test_a_real_second_execution_is_still_refused_next_to_a_self_test`, `scripts/remediation/check-audit-remediation-v2.py#main` | partielle |
| Le plugin IntelliJ rend un verdict sur toute pull request | `if: always()` du job gate non gardé | V1, V5 | `scripts/ci/test_plugin_gate.py#test_a_skipped_job_although_the_plugin_is_in_scope_fails`, `scripts/ci/test_plugin_gate.py#test_a_failed_scope_computation_fails_even_when_every_job_was_skipped`, `scripts/ci/test_plugin_gate.py#test_when_in_doubt_the_plugin_is_in_scope` | partielle |
| La CI du plugin se déclenche quand change le code qui produit le JSON qu'il consomme | tous | V5 | `scripts/ci/test_plugin_gate.py#test_the_renderers_that_produce_the_json_the_plugin_reads_are_in_scope`, `scripts/ci/test_plugin_gate.py#test_every_scope_path_exists_in_the_repository` | couverte |
| Le rapport de couverture d'un scope est celui du module qui produit ses classes | tous (scope réel prouvé par l'exécution CI) | V4 | `scripts/quality/check-jacoco.py#module_report` (couvert par `--self-test`) | couverte |
| La couverture globale du reactor est bornée sur chaque système de qualification | résultat publié non lu par le test | V1, V4 | `scripts/quality/check-jacoco.py#SCOPES` (scope `global`, couvert par `--self-test`) | partielle |
| Un scope sans plancher pour le système courant échoue | tous (raison du saut non assertée) | V4 | `scripts/quality/check-jacoco.py#floor_for` (couvert par `--self-test`) | couverte |
| Le gate de couverture applique les deux planchers d'une classe | tous | V4 | `scripts/quality/jacoco_gate_self_test.py` (cas `class-lines` et scénario 24), `scripts/quality/check-jacoco.py` (couvert par `--self-test`) | couverte |
| Les classes du cœur nommées sont sous un scope ciblé | présence des préfixes non gardée | V4 | `scripts/quality/check-jacoco.py#SCOPES` | partielle |
| Une classe propre à une plateforme est jugée sur sa plateforme | configuration nominative non gardée | V4 | `scripts/quality/check-jacoco.py#SCOPES` | partielle |
| Un plancher de classe empêche un store de se cacher dans son paquet | tous | V4 | `scripts/quality/check-jacoco.py#SCOPES`, `.github/workflows/pr-ci.yml` (étape JaCoCo Windows `--skip-scope m30-postgresql-pgvector`) | couverte |
| Les fonctions de scripts recopiées restent identiques | tous | V8 | `scripts/quality/test_check_twin_script_functions.py#test_a_fix_made_in_one_copy_only_is_refused`, `scripts/quality/test_check_twin_script_functions.py#test_an_undeclared_identical_copy_is_refused` | couverte |
| La vérification du câblage CI des gates n'est écrite qu'une fois | tous (définition unique vérifiée par recherche) | V2, V8 | `scripts/quality/gate_cli.py#find_ci_wiring_violations`, `scripts/quality/test_check_twin_script_functions.py#test_the_wiring_check_is_the_one_of_gate_cli` | couverte |
| Le jeton du dépôt n'est pas conservé après le checkout | tous | V1, V6 | `scripts/quality/test_check_workflow_pins.py#test_a_checkout_that_persists_the_token_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_checkout_that_does_not_persist_the_token_is_accepted` | couverte |
| Chaque job a un délai maximal | tous | V1, V6 | `scripts/quality/test_check_workflow_pins.py#test_a_job_on_a_runner_without_a_timeout_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_step_timeout_does_not_stand_for_the_job_timeout` | couverte |
| Le runner et l'outil de build d'un workflow sont épinglés | tous | V1, V6 | `scripts/quality/test_check_workflow_pins.py#test_a_floating_runner_image_is_refused`, `scripts/quality/test_check_toolchain_baseline.py#test_a_workflow_that_installs_the_wrapper_version_is_refused` | couverte |
| Les identifiants de registre ne restent pas exposés au code d'une pull request sans nécessité | portée du jeton Docker Hub : réglage manuel | V6 | `scripts/quality/test_check_workflow_pins.py#test_code_run_while_logged_in_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_stale_entry_of_the_closed_list_is_refused` | partielle |
| Un script POSIX est extrait en LF quel que soit le réglage du clone | 4/5 ; clone Windows `core.autocrlf=true` : relevé local sur un clone jetable, non rejoué en CI ; auto-tests shell sur un clone existant remis à niveau et sous WSL2 : manuels (E8) | V8 | `scripts/quality/check-posix-script-eol.py` (dépôt réel, puis cas « script without attribute », « shebang script without extension », « script recorded with CRLF », « attribute disabling text conversion » de `--self-test`), `scripts/dev/test_start_test_postgres.py`, `scripts/deploy/test_cgroup_root_validation.py`, `.gitattributes` | partielle |
| Le contrôle des fins de ligne échoue fermé | tous | V8 | `scripts/quality/check-posix-script-eol.py` (cas « repository without script », « directory outside a repository », « subdirectory of a repository », « git missing from the PATH » de `--self-test`), `.github/workflows/pr-ci.yml` (étapes du job `invariants`, câblage gardé par `scripts/quality/check-ci-wiring.py`) | couverte |
| Tout gate a un auto-test | tous ; les dix gates du constat par leur `--self-test` (étape « Literal gate self-tests » du job `invariants`) | V1, V3 | `scripts/quality/test_check_ci_wiring.py#test_the_repository_satisfies_the_rule_with_its_closed_list`, `scripts/quality/test_check_ci_wiring.py#test_a_gate_without_a_self_test_outside_the_list_is_refused_by_name`, `scripts/quality/test_check_ci_wiring.py#test_a_gate_with_a_twin_test_is_accepted`, `scripts/quality/test_check_ci_wiring.py#test_archived_gates_are_excluded` | couverte |
| L'auto-test d'un gate littéral refuse une mutation par fait affirmé | tous ; « dépôt intact » : le pilote compare l'arbre avant et après chaque auto-test | V7 | `scripts/quality/test_literal_gate.py#SoundGateTest`, `scripts/quality/test_literal_gate.py#test_a_rule_that_accepts_the_mutated_copy_is_named_with_its_file_and_literal`, `scripts/quality/test_literal_gate.py#test_a_gate_without_any_fact_fails`, `scripts/quality/test_literal_gate.py#test_a_forbidden_pattern_without_witness_has_no_mutation` | couverte |
| Les gates sans auto-test sont une liste fermée qui ne peut que diminuer | tous | V3 | `scripts/quality/test_check_ci_wiring.py#test_a_listed_gate_that_now_has_a_self_test_is_refused`, `scripts/quality/test_check_ci_wiring.py#test_a_listed_gate_with_a_twin_test_is_refused_too`, `scripts/quality/test_check_ci_wiring.py#test_an_entry_without_a_script_is_refused` | couverte |
| Les zones créées après la mesure de référence sont sous un scope nominatif | tous ; « les trois scopes sont évalués » : `JaCoCo explorer-surface: PASS`, `JaCoCo wsl-lane: PASS` et `JaCoCo semantic-projection: PASS` dans les deux jobs `Verify` du run 43731190854 de la PR #739 ; zones de décembre 2026 : `snapshot-change-analysis`, `architecture-rules` et `git-activity-rendering` `PASS` sur les rapports agrégés Linux et Windows du run 52184076518, rejoués localement, chacun sur son système | V4, V21 | `scripts/quality/check-jacoco.py#ZONE_SCOPES` (scopes `explorer-surface`, `wsl-lane`, `semantic-projection`, `snapshot-change-analysis`, `architecture-rules`, `git-activity-rendering`), `scripts/quality/check-jacoco.py#missing_zone_declarations`, `scripts/quality/jacoco_gate_self_test.py#run_self_test` (cas « real table declares the new zones and their class floors », « table deprived of a zone scope is refused », « table deprived of … is refused » pour chacune des zones de décembre et « removed floor of the architecture rules reader is refused » de `--self-test`), cas « threshold breach », « dead prefix beside live », « dead package prefix » de `--self-test` | couverte |
| La garde de la surface HTTP locale a un plancher de classe | tous | V4 | `scripts/quality/check-jacoco.py#SCOPES` (plancher de `RequestGuard`), `scripts/quality/jacoco_gate_self_test.py#run_self_test` (cas « guard class under its floor in a passing scope » et « guard class absent from the report » de `--self-test`) | couverte |
| Le budget mémoire des vues a un plancher de classe | tous ; « état du dépôt » : le rapport jacoco-gate.json de l'artefact pr-validation-Linux-1 du run 43749092436 (PR #743) porte la mesure et le plancher de `QueryViewMemoryBudget` | V4 | `scripts/quality/check-jacoco.py#SCOPES` (plancher de `QueryViewMemoryBudget`), `scripts/quality/jacoco_gate_self_test.py#run_self_test` (cas « weak live prefix » de `--self-test`) | couverte |
| Aucun test ne passe à vide derrière un retour anticipé de plateforme | tous ; « test Windows sous Linux » : rapports Surefire de `Verify (ubuntu-24.04)` du run 43744069549 (PR #742), tests Windows de `CommandLocatorTest`, `ManagedPolyglotScipRuntimeManagerTest` et `M24PolyglotProviderTest` comptés sautés | V9 | `scripts/quality/check-test-platform-guards.py` (dépôt réel, puis cas « two-line guard », « local variable from os.name », « no test source » de `--self-test`) | couverte |
| Les retours anticipés de plateforme tolérés sont une liste fermée et motivée | tous | V9 | `scripts/quality/check-test-platform-guards.py` (cas « stale exception refused », « exception in a test method refused », « exception without reason refused » de `--self-test`), `.github/workflows/pr-ci.yml` (étapes du job `invariants`, câblage gardé par `scripts/quality/check-ci-wiring.py`) | couverte |
| Les deux chemins d'un renommage comptent dans une portée calculée | 4/4 | V2, V5 | `scripts/ci/test_docker_gate.py#test_a_main_source_moved_under_test_sources_or_documents_is_in_scope`, `scripts/ci/test_docker_gate.py#test_a_document_renamed_within_the_excluded_list_stays_out_of_scope`, `scripts/ci/test_plugin_gate.py#test_a_renderer_moved_out_of_the_plugin_paths_is_in_scope` | couverte |
| Les classes de la frontière de confiance des providers ont un plancher de branches minimal | 4/4 | V4 | `scripts/quality/check-jacoco.py#trust_boundary_floor_problems`, `scripts/quality/jacoco_gate_self_test.py` (cas « lowered environment filter floor is refused », « removed class floor is refused », « eroded environment filter », « real table floors the trust-boundary classes ») | couverte |
| Les documents courants nomment les rulesets déclarés et aucun risque ouvert ne vise une branche retirée | tous (relevé daté : non lu par la règle, prouvé par le passage sur le dépôt réel) | V10 | `scripts/docs/check-current-docs.py#validate_branch_model_documents` (mutations STATUS, ROADMAP, `docs/developer/quality-gates.md` et registre des risques rejouées par `--self-test`), `.github/workflows/pr-ci.yml` (gate et auto-test, job `invariants`) | couverte |
| Un secret n'accompagne pas la compilation du code d'une pull request | tous | V6 | `scripts/quality/test_check_workflow_pins.py#test_the_analysis_token_given_to_a_compilation_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_step_that_receives_a_secret_and_runs_a_script_of_the_repository_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_no_exception_list_for_a_secret_and_repository_code_is_declared`, `scripts/quality/test_check_workflow_pins.py#test_a_job_that_compiles_in_another_step_than_the_one_with_the_secret_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_secret_raised_to_the_job_or_to_the_workflow_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_the_docker_hub_identifier_may_stay_in_the_job_env`, `scripts/quality/test_check_workflow_pins.py#test_a_workflow_that_no_pull_request_starts_is_not_concerned` | couverte |
| Le gate de preuve Docker rend un verdict sur toute pull request | tous | V1, V5 | `scripts/ci/test_docker_gate.py#test_a_pull_request_out_of_scope_with_a_skipped_qualification_passes_for_that_reason`, `scripts/ci/test_docker_gate.py#test_a_concerned_pull_request_whose_qualification_fails_or_is_cancelled_fails`, `scripts/ci/test_docker_gate.py#test_a_skip_that_the_scope_does_not_justify_fails`, `scripts/ci/test_docker_gate.py#test_a_scope_computation_that_did_not_succeed_fails_whatever_it_said`, `scripts/ci/test_docker_gate.py#test_an_empty_scope_is_treated_as_in_scope`, `.github/workflows/release-promotion-gate.yml#docker-upgrade-evidence`, `.github/workflows/pr-ci.yml` (auto-test, job `invariants`) | couverte |
| Un job exigé qui attend d'autres jobs s'exécute quel que soit leur résultat | tous | V3 | `scripts/quality/test_check_ci_wiring.py#test_a_required_job_with_needs_and_without_the_condition_is_refused`, `scripts/quality/test_check_ci_wiring.py#test_the_required_jobs_of_the_repository_that_wait_carry_the_condition`, `scripts/quality/test_check_ci_wiring.py#test_a_required_job_without_needs_is_not_concerned` | couverte |
| Une pull request n'échappe à la qualification Docker que par une liste fermée de chemins | tous | V5 | `scripts/ci/test_docker_gate.py#test_documentation_alone_is_out_of_scope`, `scripts/ci/test_docker_gate.py#test_a_file_of_the_image_among_documents_puts_the_pull_request_in_scope`, `scripts/ci/test_docker_gate.py#test_a_path_the_list_does_not_name_is_in_scope`, `scripts/ci/test_docker_gate.py#test_an_empty_base_an_unknown_base_and_a_git_failure_are_in_scope`, `scripts/ci/test_docker_gate.py#test_a_manual_dispatch_is_in_scope`, `scripts/ci/test_docker_gate.py#test_a_list_widened_to_a_path_of_the_image_is_refused_by_entry` | couverte |
| L'analyse d'une pull request ne lit aucune configuration du scanner venue de la pull request | tous | V6 | `scripts/quality/test_check_workflow_pins.py#test_an_analysis_job_that_refuses_the_configuration_and_writes_its_parameters_is_accepted`, `scripts/quality/test_check_workflow_pins.py#test_an_analysis_step_without_its_host_is_refused_and_names_the_parameter`, `scripts/quality/test_check_workflow_pins.py#test_the_analysis_job_of_the_repository_refuses_a_scanner_configuration`, `scripts/quality/test_check_workflow_pins.py#test_the_analysis_step_of_the_repository_writes_its_host` | couverte |
| Un fichier à fin de ligne épinglée est enregistré sans retour chariot | tous | V8 | `scripts/quality/check-posix-script-eol.py#self_test_cases`, `.gitattributes` | couverte |
| Les fichiers batch suivis ont leur fin de ligne épinglée | tous | V8 | `scripts/quality/check-posix-script-eol.py#self_test_cases`, `scripts/quality/check-posix-script-eol.py#batch_pin_failures`, `.gitattributes` | couverte |
| Les documents d'état ne citent aucun décompte d'auto-test non relu | tous (commandes des scénarios, aucun gate) | — | `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md` ; commande du scénario | partielle |
| Les liens relatifs des changements archivés mènent à un fichier du dépôt | tous | V10 | `scripts/docs/test_check_archived_change_links.py#test_an_archiving_without_depth_recomputation_is_refused_with_the_right_target`, `scripts/docs/test_check_archived_change_links.py#test_a_target_in_another_case_is_refused`, `scripts/docs/test_check_archived_change_links.py#test_a_backslash_is_not_a_separator`, `scripts/docs/test_check_archived_change_links.py#test_a_target_above_the_repository_is_refused`, `scripts/docs/test_check_archived_change_links.py#test_code_blocks_and_code_spans_are_not_links`, `scripts/docs/test_check_archived_change_links.py#test_urls_and_pure_anchors_are_ignored`, `scripts/docs/test_check_archived_change_links.py#test_a_missing_or_empty_archive_is_refused`, `scripts/docs/test_check_archived_change_links.py#test_the_archives_of_the_repository_hold_no_broken_link` | couverte |
| Un lien archivé sans cible n'est toléré que par une liste nominative | tous | V10 | `scripts/docs/test_check_archived_change_links.py#test_a_tolerated_link_is_accepted_in_its_file_only`, `scripts/docs/test_check_archived_change_links.py#test_an_obsolete_tolerance_is_refused`, `scripts/docs/test_check_archived_change_links.py#test_a_tolerance_without_reason_is_refused` | couverte |
| Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java | relevé par commande (`git grep`) et revue, aucun gate | — | `docs/architecture/arc42/04-strategie-solution.md`, `docs/architecture/arc42/05-vue-blocs.md`, `docs/architecture/arc42/08-concepts-transverses.md` | partielle |
| L'ouverture de confiance des dépôts analysés garde un plancher de couverture minimal | tous | V4 | `scripts/quality/check-jacoco.py`, `scripts/quality/jacoco_gate_self_test.py` | couverte |
| Un test sans lien symbolique est sauté ou en échec, jamais réussi | tous ; le gate ne lit pas une condition nommée par `@EnabledIf` ou `@DisabledIf`, une aide dont le nom ne contient pas « link », une valeur passée par plusieurs affectations (alias) ou un champ, la présence du lien gardée dans une variable ou lue par une aide, une négation écrite autrement que `!`, `== false`, `!= true` ou `else`, ni un échec avalé sans saut | V9 | `scripts/quality/check-test-platform-guards.py` (`--self-test`), `minos-engine/src/test/java/com/minos/testsupport/TestSymbolicLinksTest.java` | partielle |
| Le budget d'un clone distant garde un plancher de couverture minimal | tous | V4 | `scripts/quality/check-jacoco.py`, `scripts/quality/jacoco_gate_self_test.py` | couverte |
| Un saut décidé par la présence d'un lien est refusé hors d'un catch | tous ; `@EnabledIf` et les autres formes non lues sont nommées dans la documentation du gate | V9 | `scripts/quality/check-test-platform-guards.py#self_test_cases`, `scripts/quality/check-test-platform-guards.py` | couverte |
| Une preuve de dossier désigne une définition unique | tous ; le gate ne dit ni que le test cité s'exécute, ni qu'il est pertinent | V10 | `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_truncated_name_is_refused`, `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_name_in_a_comment_or_a_literal_is_refused`, `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_homonym_without_its_class_is_refused_by_naming_the_classes`, `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_homonym_with_its_class_is_accepted`, `scripts/docs/test_check_capability_dossiers.py#ProofMemberTest.test_a_qualified_name_is_refused_once_its_class_loses_the_method`, `scripts/docs/check-capability-dossiers.py` | couverte |
| La relecture écrite porte sur l'action qui reçoit le jeton d'analyse | tous ; le gate prouve l'accord des deux textes, non la qualité de la relecture | V6 | `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_another_commit_in_the_workflow_is_refused_and_names_both_commits`, `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_another_version_beside_the_right_commit_is_refused`, `scripts/quality/test_check_workflow_pins.py#SonarReviewTest.test_a_page_without_the_section_is_refused`, `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_the_repository_passes_the_gate` | couverte |
| Les liens et ancres des documents courants mènent à leur cible | tous ; un chemin ou un numéro d'ADR cité sans lien n'est pas lu | V10, V13 | `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_an_anchor_without_heading_is_refused`, `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_a_moved_document_is_refused`, `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_valid_anchors_are_accepted`, `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_history_audits_and_nested_checkouts_are_not_read`, `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_every_current_zone_is_read_beside_a_dated_audit_that_is_not`, `scripts/docs/test_check_archived_change_links.py#CheckArchivedChangeLinksTest.test_the_archives_of_the_repository_hold_no_broken_link` | couverte |
| Seul le contrôle Verify de main écrit le cache Maven | tous ; le contenu d'une action locale et un cache enregistré par une autre action ne sont pas lus | V11, V12 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_maven_cache_of_the_repository_that_is_no_longer_read_only_is_named`, `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_verify_writing_the_maven_cache_outside_main_is_named`, `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_fallback_of_the_repository_that_saves_a_cache_is_named`, `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_release_that_no_longer_writes_the_maven_cache_is_a_stale_exception`, `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_the_repository_passes_the_gate` | couverte |
| La page des sprints dit ce que vaut un tableau généré | tous ; la présence des trois termes se relit par commande (`git grep`), seul le renvoi est gardé par un gate | V10 | `docs/project/sprints/README.md`, `scripts/docs/check-archived-change-links.py` | partielle |
| Un dossier de capacité ne cite aucune ligne de fichier | tous ; une ligne écrite sans accents graves, en toutes lettres ou sans son fichier n'est pas lue | V14, V15 | `scripts/docs/test_check_capability_dossiers.py#test_rule10_refuses_a_line_cited_in_the_gaps_table`, `scripts/docs/test_check_capability_dossiers.py#test_rule9_refuses_a_member_absent_outside_the_traceability`, `scripts/docs/test_check_capability_dossiers.py#test_rules9_and_10_accept_the_other_citations`, `scripts/docs/check-capability-dossiers.py` | couverte |
| Un env de job ou de workflow ne référence que l'identifiant Docker Hub | tous | V6, V16 | `scripts/quality/test_check_workflow_pins.py#test_a_token_under_the_name_of_the_identifier_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_the_identifier_under_another_name_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_a_line_the_gate_cannot_read_after_the_identifier_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_an_env_that_is_not_a_block_of_entries_is_refused`, `scripts/quality/test_check_workflow_pins.py#test_the_docker_hub_identifier_of_each_real_job_env_is_judged_by_its_reference` | couverte |
| L'env d'un conteneur ou d'un service de job suit la règle de l'env de job | tous | V6, V16 | `scripts/quality/test_check_workflow_pins.py#test_the_env_of_a_container_or_of_a_service_is_judged_like_the_env_of_the_job`, `scripts/quality/test_check_workflow_pins.py#test_the_registry_credentials_of_a_container_or_of_a_service_are_accepted`, `scripts/quality/test_check_workflow_pins.py#test_a_container_or_services_the_gate_cannot_read_is_refused` | couverte |
| Toute référence au contexte secrets compte comme un secret reçu par l'étape | tous | V6 | `scripts/quality/test_check_workflow_pins.py#test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step`, `scripts/quality/test_check_workflow_pins.py#test_a_secret_written_in_the_script_of_a_step_counts`, `scripts/quality/test_check_workflow_pins.py#test_a_step_that_only_names_secrets_receives_none`, `scripts/quality/test_check_workflow_pins.py#test_the_token_is_recognized_in_every_form_of_its_reference` | couverte |
| L'index des dossiers donne le nombre réel de diagrammes | tous | V17 | `scripts/docs/test_check_capability_dossiers.py#test_rule11_refuses_a_stale_count_and_names_both_numbers`, `scripts/docs/test_check_capability_dossiers.py#test_rule11_refuses_a_dossier_without_a_row`, `scripts/docs/test_check_capability_dossiers.py#test_rule11_refuses_two_rows_for_one_dossier`, `scripts/docs/test_check_capability_dossiers.py#test_rule11_refuses_an_unreadable_number` | couverte |
| Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire | tous | V18, V19 | `scripts/docs/test_product_facts.py#test_a_single_space_after_the_name_is_refused_and_cited`, `scripts/docs/test_product_facts.py#test_the_real_help_is_read_and_the_catalogue_is_current`, `scripts/docs/test_product_facts.py#test_the_workflow_without_the_step_of_this_self_test_is_refused` | couverte |
| Le retour à une version antérieure est documenté avec ses conditions | tous ; que les conditions écrites sont celles du code relève de la relecture | V10 | `scripts/docs/check-current-docs.py#validate_rollback_conditions` (mutations du guide et de la section arc42 08 rejouées par `--self-test`), `.github/workflows/pr-ci.yml` (gate et auto-test, job `invariants`) | couverte |
| Les sections arc42 relues portent la date de leur relecture | tous ; « limite écrite » se relit, aucun gate | V10 | `scripts/docs/check-current-docs.py#validate_reviewed_pages` (une mutation par section et cinq formes refusées, rejouées par `--self-test`), `docs/developer/quality-gates.md` | couverte |
| Un scénario qualité cite une preuve qui existe ou se dit non automatisé | tous ; que le test cité prouve le scénario relève de la relecture | V14, V20 | `scripts/docs/test_check_capability_dossiers.py#test_rule12_refuses_a_test_cited_by_its_name_alone`, `scripts/docs/test_check_capability_dossiers.py#test_rule12_refuses_a_missing_file_or_member`, `scripts/docs/test_check_capability_dossiers.py#test_rule12_refuses_a_verification_that_is_absent_empty_or_without_reason`, `scripts/docs/test_check_capability_dossiers.py#test_rule12_accepts_a_declared_limit_and_a_proof_that_is_not_a_test`, `scripts/docs/test_check_capability_dossiers.py#test_rules12_and_13_hold_on_the_repository` | couverte |
| Les deux relevés des scénarios qualité listent les mêmes scénarios | tous | V14, V20 | `scripts/docs/test_check_capability_dossiers.py#test_rule13_refuses_a_scenario_of_one_page_only`, `scripts/docs/test_check_capability_dossiers.py#test_rule13_refuses_a_duplicated_identifier`, `scripts/docs/test_check_capability_dossiers.py#test_rule13_refuses_a_page_that_is_missing_or_without_scenario` | couverte |
| Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal | tous ; le jugement des deux systèmes est rejoué sur les rapports du run 52184076518, les jobs `Verify` du changement restent à lire | V4, V21 | `scripts/quality/check-jacoco.py#TRUST_BOUNDARY_MINIMUMS`, `scripts/quality/check-jacoco.py#trust_boundary_floor_problems`, `scripts/quality/jacoco_gate_self_test.py#run_self_test` (cas « real table floors the trust-boundary classes », « removed floor of … is refused », « … removed from its scope is refused », « lowered floors of … are refused » pour chacune des quatre classes, et « eroded identity mask » de `--self-test`) | couverte |
| Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide | tous | V18, V22 | `scripts/docs/test_product_facts.py#test_a_command_absent_from_the_guide_is_refused_with_what_to_write`, `scripts/docs/test_product_facts.py#test_a_longer_name_does_not_show_a_command`, `scripts/docs/test_product_facts.py#test_an_ide_operation_absent_from_the_guide_is_refused`, `scripts/docs/test_product_facts.py#test_an_ide_help_without_a_readable_operation_is_refused`, `scripts/docs/test_product_facts.py#test_the_real_help_is_read_and_the_catalogue_is_current`, `scripts/docs/test_product_facts.py#test_the_check_refuses_the_real_guide_without_a_command_or_an_ide_operation` | couverte |
| Un nombre d'outils MCP écrit dans un document courant est celui du catalogue | tous ; un nombre en toutes lettres n'est pas lu | V18, V22 | `scripts/docs/test_product_facts.py#test_a_stale_number_of_tools_is_refused_with_its_file_line_and_number`, `scripts/docs/test_product_facts.py#test_digits_that_belong_to_a_name_are_not_a_number_of_tools`, `scripts/docs/test_product_facts.py#test_only_the_current_documents_are_read`, `scripts/docs/test_product_facts.py#test_a_place_without_a_current_document_is_refused`, `scripts/docs/test_product_facts.py#test_the_check_refuses_a_stale_number_of_tools_in_a_real_page` | couverte |
| Le guide des surfaces donne les codes de sortie de la CLI | tous ; les libellés ne sont pas comparés | V18, V22 | `scripts/docs/test_product_facts.py#test_an_exit_code_absent_from_the_list_is_refused`, `scripts/docs/test_product_facts.py#test_an_exit_code_that_the_cli_does_not_have_is_refused`, `scripts/docs/test_product_facts.py#test_an_unreadable_list_of_exit_codes_is_refused`, `scripts/docs/test_product_facts.py#test_unreadable_exit_code_constants_are_refused`, `scripts/docs/test_product_facts.py#test_the_check_refuses_the_real_list_of_exit_codes_without_the_partial_result` | couverte |
| Un document d'architecture ne cite un ADR archivé que par exception nommée | tous | V10, V23 | `scripts/docs/test_check_adr_citations.py#test_an_archived_adr_is_refused_in_every_form`, `scripts/docs/test_check_adr_citations.py#test_an_archived_adr_is_refused_later_in_an_enumeration`, `scripts/docs/test_check_adr_citations.py#test_an_unknown_number_is_refused`, `scripts/docs/test_check_adr_citations.py#test_an_archived_adr_is_accepted_by_a_named_exception`, `scripts/docs/test_check_adr_citations.py#test_an_exception_without_citation_is_refused`, `scripts/docs/test_check_adr_citations.py#test_an_exception_without_reason_is_refused`, `scripts/docs/test_check_adr_citations.py#test_only_the_guiding_documents_are_read`, `scripts/docs/test_check_adr_citations.py#test_an_empty_registry_is_refused`, `scripts/docs/test_check_adr_citations.py#test_an_empty_archive_is_refused`, `scripts/docs/test_check_adr_citations.py#test_no_page_is_refused`, `scripts/docs/test_check_adr_citations.py#test_a_directory_of_the_scope_without_page_is_refused`, `scripts/docs/test_check_adr_citations.py#test_a_gate_that_ci_does_not_run_is_refused`, `scripts/quality/check-ci-wiring.py#check_self_tests_are_wired` | couverte |
| Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture | tous | V10, V23 | `scripts/docs/test_check_adr_citations.py#test_a_number_without_prefix_is_refused_with_the_expected_identifier`, `scripts/docs/test_check_adr_citations.py#test_the_prefix_of_another_domain_is_refused_with_the_expected_identifier`, `scripts/docs/test_check_adr_citations.py#test_the_full_identifier_is_accepted_in_text_and_in_a_link`, `scripts/docs/check-adr-citations.py#check` | couverte |
| Le registre des risques ne garde ni statut transitoire ni workflow absent | tous, par les mutations de l'auto-test | V24, V25 | `scripts/docs/check-current-docs.py#validate_risk_register` (auto-test `--self-test`) | couverte |
| L'état du projet n'est pas daté avant sa section la plus récente | tous, par les mutations de l'auto-test et le dépôt | V24, V25 | `scripts/docs/check-current-docs.py#validate_state_date` (auto-test `--self-test`) | couverte |
| Le suivi d'audit nomme chaque sprint qui a un tableau | tous, par les mutations de l'auto-test et le dépôt | V24, V25 | `scripts/docs/check-current-docs.py#validate_sprint_sections` (auto-test `--self-test`) | couverte |

`check-jacoco.py` porte son auto-test en option (`--self-test`), exécuté par le job `invariants` ; ses cas sont
des étiquettes de la fonction `run_self_test` de `scripts/quality/jacoco_gate_self_test.py`, d'où leur nom entre
guillemets dans les preuves.

`scripts/quality/check-test-platform-guards.py` (job `invariants`, auto-test `--self-test`) refuse un test qui
passe à vide derrière un retour anticipé de plateforme, et n'en tolère que la liste fermée hors méthode de test
(AUD-TST-04). Il refuse aussi, sans exception, un saut ou un `return` décidé par la réussite d'une création de lien
(AUD-TST-20). La lecture est lexicale : la règle reste partielle pour les formes citées dans sa ligne.

Tout gate a un auto-test (`check-ci-wiring.py`, règle 7, liste fermée `GATES_WITHOUT_SELF_TEST`) ; les gates
littéraux le tirent du pilote commun `scripts/quality/literal_gate.py`, qui refuse une mutation en mémoire par fait
affirmé (`scripts/quality/test_literal_gate.py`).

`.gitattributes` épingle `*.sh`, `mvnw` et `.mvn/wrapper/maven-wrapper.properties` en LF et `*.cmd` en CRLF
(AUD-DEP-02) ; `scripts/quality/check-posix-script-eol.py` et son `--self-test` (job `invariants`) refusent un
script POSIX sans attribut `eol=lf` ou enregistré en CRLF, et échouent fermés sans `git`, hors dépôt ou sur zéro
script. La remise à niveau d'un clone existant et l'exécution sous WSL2 restent des preuves manuelles (écart E8).

## Écarts

| Id | Écart | Preuve | Suite proposée |
|---|---|---|---|
| E1 | La spec énumère les checks exigés au minimum ; aucun gate n'impose cette liste : retirer un contexte de `required-checks.json` passe | `scripts/quality/check-ci-wiring.py#check_required_checks` | [Proposition] Faire porter la liste minimale par le gate |
| E2 | Le câblage des auto-tests accepte toute ligne du job `invariants` qui contient le chemin, y compris une étape conditionnée ; le contrôle commun de `gate_cli` refuse, lui, les étapes à `if:` | `scripts/quality/check-ci-wiring.py#check_self_tests_are_wired` | [Proposition] Réutiliser `gate_cli.find_ci_wiring_violations` |
| E3 | `check-single-execution.py` déduit le système de la présence de `--skip-scope`, pas de `runner.os` : un gate JaCoCo Windows sans cette option compterait comme Linux | `scripts/quality/check-single-execution.py#controls_of` | [Proposition] Ancrer sur la condition de l'étape ([règle des gates](../../../developer/milestone-artifacts.md)) |
| E4 | Le refus « gate JaCoCo lancé dans les invariants » n'a aucun auto-test, contrairement à la règle des gates | `scripts/remediation/check-audit-remediation-v2.py#main` | [Proposition] Auto-test ou reprise par un gate testé |
| E5 | Le contexte SonarCloud (`source: application`) est compté parmi les contextes « résolus » sans vérification | `scripts/quality/check-ci-wiring.py#check_required_checks` | [Proposition] Compter à part les contextes d'application |
| E6 | « Branche à jour » n'apparaît ni dans la spec, ni dans la liste déclarée, ni dans `verify-ruleset.py` | `scripts/quality/verify-ruleset.py#required_contexts` | [Question] À spécifier et à mesurer ? |
| E8 | Deux preuves des fins de ligne ne sont pas des commandes de la CI : la remise à niveau d'un clone existant et l'exécution de `mvnw` sous WSL2 sont manuelles | `scripts/quality/check-posix-script-eol.py` | [Proposition] Preuves manuelles consignées dans le suivi d'audit |

## Questions ouvertes

Aucune.
