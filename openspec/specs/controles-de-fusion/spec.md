# controles-de-fusion Specification

## Purpose
Définit ce qui rend un contrôle de qualité opposable à une fusion : la liste versionnée des checks que chaque ruleset doit exiger, la vérification hors ligne que chacun résout vers un job qui peut rendre un verdict sur une pull request, le câblage de chaque auto-test de gate dans le job des invariants, le verdict toujours rendu du plugin IntelliJ et le rapport de couverture lu dans le module qui produit les classes.

## Requirements

### Requirement: Les checks exigés pour une fusion sont déclarés dans le dépôt
Le dépôt SHALL déclarer, dans `.github/required-checks.json`, la liste des checks que chaque ruleset de branche doit exiger. Cette liste SHALL contenir au minimum `Verify (ubuntu-24.04)`, `Verify (windows-2022)`, `Dependency vulnerability gate / osv-scan`, `Static invariants (single run)`, `Gitleaks` et `IntelliJ plugin (gate)` pour le ruleset de la branche `main`.

#### Scenario: Liste complète
- **WHEN** `python scripts/quality/check-ci-wiring.py` s'exécute sur le dépôt
- **THEN** il se termine avec le code 0 et affiche le nombre de contextes résolus vers un job

#### Scenario: Contexte sans job
- **WHEN** un contexte de la liste ne correspond à aucun `name:` de job après développement des matrices
- **THEN** la commande se termine avec le code 1 et nomme le contexte et le workflow déclaré

### Requirement: Un check exigé peut toujours rendre un verdict
`check-ci-wiring.py` SHALL refuser un contexte exigé dont le workflow est déclenché par `pull_request` avec un filtre `paths:` ou `paths-ignore:`, car un tel check resterait en attente sur toute PR hors filtre. Un `if:` de niveau job SHALL rester admis. Une cible introuvable SHALL être un échec et jamais « rien à vérifier » (`docs/developer/milestone-artifacts.md`).

#### Scenario: Workflow filtré par chemins
- **WHEN** le workflow d'un contexte exigé déclare `paths:` sous `pull_request`
- **THEN** `check-ci-wiring.py` se termine avec le code 1 et nomme le workflow et le filtre

#### Scenario: Job renommé
- **WHEN** le `name:` du job `invariants` change sans que la liste soit mise à jour
- **THEN** `check-ci-wiring.py` se termine avec le code 1 sur le contexte `Static invariants (single run)`

#### Scenario: Workflow introuvable
- **WHEN** le workflow déclaré pour un contexte n'existe pas
- **THEN** la commande se termine avec le code 1 (jamais 0)

### Requirement: L'écart entre le ruleset réel et la liste déclarée se mesure à la demande
`scripts/quality/verify-ruleset.py` SHALL comparer les checks exigés des rulesets réels à `.github/required-checks.json`, lister les contextes manquants et les contextes en trop, et SHALL NOT modifier le ruleset. Il SHALL se terminer avec le code 2 quand l'état réel n'a pas pu être lu. Il SHALL NOT être exécuté par un workflow.

#### Scenario: Ruleset conforme
- **WHEN** `python scripts/quality/test_verify_ruleset.py` rejoue une charge JSON dont les checks exigés sont exactement ceux de la liste
- **THEN** la comparaison conclut à l'égalité (code 0)

#### Scenario: Contexte manquant ou en trop
- **WHEN** la charge rejouée ne contient pas `Gitleaks`, ou contient un contexte absent de la liste
- **THEN** la comparaison conclut à l'écart (code 1) et nomme chaque contexte

#### Scenario: Lecture impossible
- **WHEN** `gh` est absent, non authentifié ou répond une charge illisible
- **THEN** `verify-ruleset.py` se termine avec le code 2 et non avec le code 0

#### Scenario: Aucun appel en CI
- **WHEN** `python scripts/quality/check-ci-wiring.py` examine les workflows
- **THEN** aucune ligne `run:` de workflow ne lance `verify-ruleset.py` sans `--from-json`

### Requirement: Chaque auto-test de gate est exécuté par le job des invariants
Tout fichier `scripts/**/test_*.py` hors `history/`, et tout script qui déclare l'option `--self-test`, SHALL être exécuté par une étape du job `invariants` de `pr-ci.yml`. Les auto-tests des gates JaCoCo (`check-jacoco.py --self-test`) et du garde de références de jalons (`check-milestone-artifact-references.py --self-test`) SHALL en faire partie.

#### Scenario: Auto-test non câblé
- **WHEN** un script `scripts/quality/test_check_exemple.py` existe sans qu'aucune étape de `invariants` ne le lance
- **THEN** `check-ci-wiring.py` se termine avec le code 1 et nomme le fichier

#### Scenario: Option `--self-test` non câblée
- **WHEN** un script déclare `--self-test` et qu'aucune étape de `invariants` ne l'appelle avec cette option
- **THEN** `check-ci-wiring.py` se termine avec le code 1 et nomme le script

#### Scenario: État du dépôt
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` et `python scripts/quality/check-milestone-artifact-references.py --self-test` s'exécutent
- **THEN** les deux se terminent avec le code 0, et `check-ci-wiring.py` constate qu'une étape de `invariants` lance chacun

### Requirement: Un auto-test n'est pas compté comme une seconde exécution d'un gate
`check-single-execution.py` SHALL ne pas compter une ligne contenant `--self-test` comme exécution d'un des contrôles qu'il possède, et SHALL continuer à exiger exactement une exécution de chacun par système d'exploitation dans `pr-ci.yml`. Le gate de remédiation qui interdit l'exécution du gate JaCoCo dans le job `invariants` SHALL viser l'exécution sur un rapport, non la présence du nom du script.

#### Scenario: Auto-test et exécution
- **WHEN** `pr-ci.yml` contient une ligne `check-jacoco.py --self-test` et une seule exécution `check-jacoco.py` par système d'exploitation
- **THEN** `python scripts/quality/check-single-execution.py` se termine avec le code 0

#### Scenario: Deux exécutions
- **WHEN** `pr-ci.yml` contient deux exécutions de `check-jacoco.py` sans `--self-test` pour un même système d'exploitation
- **THEN** `check-single-execution.py` se termine avec le code 1 (`jacoco-linux must run exactly once, found 2`)

#### Scenario: Gate JaCoCo lancé dans les invariants
- **WHEN** une ligne du job `invariants` lance `check-jacoco.py` sans `--self-test`
- **THEN** `python scripts/remediation/check-audit-remediation-v2.py` se termine avec le code 1

### Requirement: Le plugin IntelliJ rend un verdict sur toute pull request
`intellij-plugin.yml` SHALL s'exécuter sur toute pull request vers `main`, sans filtre de chemins au niveau du workflow, et SHALL exposer un job `IntelliJ plugin (gate)` exécuté même si un job amont a échoué ou a été annulé. Ce job SHALL réussir seulement si le calcul de portée a réussi et que chaque job du plugin a réussi ou a été sauté parce que le plugin n'est pas dans la portée. Une erreur du calcul de portée SHALL lancer le plugin (fail-closed).

#### Scenario: Plugin hors portée
- **WHEN** `python scripts/ci/test_plugin_gate.py` rejoue une PR qui ne modifie que `README.md`
- **THEN** la portée est `false` et le verdict avec les jobs du plugin sautés est « réussi »

#### Scenario: Plugin touché et en échec
- **WHEN** le verdict reçoit `plugin=true` et le résultat `failure` (ou `cancelled`) pour un job du plugin
- **THEN** le verdict est « échec » (code 1)

#### Scenario: Saut injustifié
- **WHEN** le verdict reçoit la portée `true` et un job du plugin sauté
- **THEN** le verdict est « échec »

#### Scenario: Calcul de portée en erreur
- **WHEN** la base du diff est introuvable ou l'événement est `workflow_dispatch`
- **THEN** la portée est `true`

### Requirement: La CI du plugin se déclenche quand change le code qui produit le JSON qu'il consomme
La portée du plugin SHALL inclure `minos-application/src/main/java/com/minos/output/`, `minos-domain/`, `minos-app/src/test/resources/characterization/`, `minos-cli/`, `minos-integration-git/` et `minos-intellij/`. Chaque préfixe de la liste SHALL désigner un chemin existant du dépôt.

#### Scenario: Rendu JSON modifié
- **WHEN** la liste des fichiers modifiés contient `minos-application/src/main/java/com/minos/output/ProjectJson.java`
- **THEN** la portée est `true`

#### Scenario: Golden modifié
- **WHEN** la liste des fichiers modifiés contient `minos-app/src/test/resources/characterization/cli-json.golden`
- **THEN** la portée est `true`

#### Scenario: Préfixe devenu mort
- **WHEN** un répertoire de la liste de portée est renommé sans mise à jour de la liste
- **THEN** `python scripts/ci/test_plugin_gate.py` échoue en nommant le préfixe

### Requirement: Le rapport de couverture d'un scope est celui du module qui produit ses classes
`check-jacoco.py` SHALL déterminer le rapport d'un scope qui désigne un module à partir du `<build><directory>` du POM de ce module : `target/site/jacoco/jacoco.xml` à la racine quand le répertoire est `${maven.multiModuleProjectDirectory}/target`, `<module>/target/site/jacoco/jacoco.xml` quand il est absent, et un échec pour toute autre valeur. Le scope `m29-backend-routing` SHALL utiliser ce mécanisme.

#### Scenario: Module redirigé vers le target racine
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` rejoue un POM dont le `<directory>` est `${maven.multiModuleProjectDirectory}/target`
- **THEN** le rapport résolu est `target/site/jacoco/jacoco.xml`

#### Scenario: Module avec son propre target
- **WHEN** l'auto-test rejoue un POM sans `<directory>`
- **THEN** le rapport résolu est `<module>/target/site/jacoco/jacoco.xml`

#### Scenario: Répertoire de build non reconnu
- **WHEN** l'auto-test rejoue un POM dont le `<directory>` a une autre valeur
- **THEN** le gate échoue en nommant le module et la valeur, au lieu de lire un rapport quelconque

#### Scenario: Scope sur le dépôt
- **WHEN** `python scripts/quality/check-jacoco.py` s'exécute après un `verify` complet
- **THEN** le scope `m29-backend-routing` mesure les classes `com/minos/app/McpBackend*` sur le rapport de `minos-app` et son statut est celui des seuils (ligne 0,55, branche 0,30), jamais « rapport introuvable » ni une couverture nulle

### Requirement: La couverture globale du reactor est bornée sur chaque système de qualification
Le gate JaCoCo SHALL évaluer un scope `global` couvrant `com/minos/`, avec un plancher de lignes et de branches déclaré pour Linux et pour Windows. Il SHALL échouer quand la mesure est sous le plancher du système courant et SHALL écrire la mesure, le plancher et les exclusions nommées du scope dans `jacoco-gate.json`.

#### Scenario: Mesure sous le plancher du système courant
- **GIVEN** un rapport JaCoCo dont la couverture de `com/minos/` est inférieure au plancher déclaré pour le système courant
- **WHEN** `python scripts/quality/check-jacoco.py <rapport>` est exécuté
- **THEN** le gate échoue en nommant `global`, la mesure et le plancher

#### Scenario: Résultat publié
- **GIVEN** un rapport dont la couverture respecte le plancher
- **WHEN** le gate est exécuté
- **THEN** `jacoco-gate.json` contient pour `global` la mesure, le plancher du système courant et la liste des exclusions

#### Scenario: Exclusion sans objet
- **GIVEN** un scope dont une exclusion ne désigne aucune classe du rapport
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté
- **THEN** le scénario correspondant constate l'échec du scope

### Requirement: Un scope sans plancher pour le système courant échoue
Quand un scope déclare ses planchers par système, l'absence de plancher pour le système courant SHALL faire échouer le gate. Seuls un scope réservé à un autre système et une exclusion explicite en ligne de commande SHALL produire le statut `SKIPPED`, avec leur raison.

#### Scenario: Plancher manquant
- **GIVEN** un scope qui déclare un plancher pour Linux seulement, sans être réservé à Linux
- **WHEN** l'auto-test du gate l'évalue sur un autre système
- **THEN** le scope est en échec et non sauté

#### Scenario: Scope réservé à un autre système
- **GIVEN** un scope réservé à un système qui n'est pas le système courant
- **WHEN** le gate est exécuté
- **THEN** le scope est `SKIPPED` et la raison nomme le système courant

### Requirement: Les classes du cœur nommées sont sous un scope ciblé
Le codec binaire des snapshots, les stores d'état d'index et d'empreinte, le registre de projets, les primitives d'E/S de `com/minos/io/` et la rétention des dossiers de run SHALL chacun appartenir à un scope JaCoCo ciblé. Le gate SHALL échouer si l'une de ces classes disparaît du rapport ou passe sous son plancher.

#### Scenario: Classe renommée ou supprimée
- **GIVEN** un rapport JaCoCo où `SnapshotBinaryCodecSupport` n'apparaît plus
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant le préfixe qui ne désigne plus aucune classe

#### Scenario: Érosion d'une primitive d'E/S
- **GIVEN** un rapport où la couverture de `com/minos/io/` est sous le plancher du scope
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant le scope des primitives d'E/S confinées

### Requirement: Une classe propre à une plateforme est jugée sur sa plateforme
Une classe qui ne s'exécute que sur un système SHALL appartenir à un scope réservé à ce système et y porter un plancher de classe. La propriété de processus par cgroup SHALL être jugée sur Linux et la propriété par Job Object sur Windows ; aucune des deux SHALL NOT être évaluée sur l'autre système.

#### Scenario: Job Object sous Windows
- **GIVEN** un rapport produit sous Windows où `WindowsJobObjectProcessOwnership` est sous son plancher de classe
- **WHEN** le gate est exécuté sous Windows
- **THEN** il échoue en nommant le scope Windows et la classe

#### Scenario: Job Object sous Linux
- **GIVEN** le gate exécuté sous Linux
- **WHEN** il atteint le scope Windows
- **THEN** ce scope est `SKIPPED` et n'entre pas dans le verdict

### Requirement: Un plancher de classe empêche un store de se cacher dans son paquet
Dans un scope défini par un préfixe de paquet, une classe désignée SHALL porter son propre plancher. Le store PostgreSQL des observations d'exécution SHALL en porter un dans le scope du stockage PostgreSQL. Là où ce scope n'est pas évalué, le résultat SHALL le dire (`SKIPPED`) et SHALL NOT être présenté comme réussi.

#### Scenario: Classe faible dans un paquet bien couvert
- **GIVEN** un rapport où le paquet respecte son plancher mais où la classe désignée est sous le sien
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant la classe, sa mesure et son plancher

#### Scenario: Scope écarté sous Windows
- **GIVEN** le gate exécuté avec `--skip-scope m30-postgresql-pgvector`
- **WHEN** `jacoco-gate.json` est lu
- **THEN** le scope y figure avec le statut `SKIPPED` et sa raison

### Requirement: Les fonctions de scripts recopiées restent identiques
Une fonction PowerShell recopiée entre scripts livrés, d'installation, de release ou de CI SHALL figurer dans une liste fermée de jumelles. Un gate exécuté par le job des invariants SHALL échouer si deux copies listées diffèrent hors fins de ligne et espaces de fin de ligne, si un fichier ou une définition listée manque, si une entrée nomme moins de deux fichiers, ou si une copie identique n'est couverte par aucune entrée.

#### Scenario: Dépôt réel accepté
- **GIVEN** le dépôt, où chaque fonction listée a le même corps dans tous ses fichiers
- **WHEN** `python scripts/quality/check-twin-script-functions.py` est exécuté
- **THEN** le gate se termine avec le code 0 et affiche le nombre d'entrées et de copies comparées

#### Scenario: Correction faite dans une seule copie
- **GIVEN** une copie du dépôt où une ligne de `Read-BoundedUtf8` a été modifiée dans un seul des deux scripts
- **WHEN** le gate est exécuté avec `--root` sur cette copie
- **THEN** il se termine avec un code non nul en nommant la fonction et les deux fichiers

#### Scenario: Entrée morte
- **GIVEN** une copie du dépôt où un fichier listé est absent, ne définit plus la fonction listée, ou reste seul dans son entrée
- **WHEN** le gate est exécuté avec `--root` sur cette copie
- **THEN** il se termine avec un code non nul en nommant l'entrée

#### Scenario: Copie non déclarée
- **GIVEN** une copie du dépôt où une fonction d'un script du périmètre est recopiée à l'identique dans un autre script du périmètre sans entrée qui les couvre
- **WHEN** le gate est exécuté avec `--root` sur cette copie
- **THEN** il se termine avec un code non nul en nommant la fonction et les deux fichiers

#### Scenario: Fins de ligne différentes
- **GIVEN** deux copies listées dont les corps ne diffèrent que par CRLF et LF ou par des espaces de fin de ligne
- **WHEN** le gate est exécuté sur cet arbre
- **THEN** elles sont tenues pour identiques

#### Scenario: Auto-test du gate
- **GIVEN** le dépôt
- **WHEN** `python scripts/quality/test_check_twin_script_functions.py -v` est exécuté
- **THEN** il réussit, avec au moins un cas refusé par règle et le dépôt réel accepté

### Requirement: La vérification du câblage CI des gates n'est écrite qu'une fois
La vérification qu'un gate et son auto-test sont des étapes sans condition du job des invariants SHALL être définie dans un seul module de `scripts/quality`, importé par les gates qui s'en servent ; chaque gate SHALL garder son auto-test et son refus d'une étape absente ou conditionnée. Un gate qui ne peut pas importer ce module SHALL échouer avec un code non nul, sans repli sur une copie locale.

#### Scenario: Définition unique
- **GIVEN** le dépôt après le changement
- **WHEN** `git grep -l "def find_ci_wiring_violations" -- scripts` est exécuté
- **THEN** il ne renvoie qu'un fichier

#### Scenario: Auto-tests conservés
- **GIVEN** le dépôt après le changement
- **WHEN** `python scripts/quality/test_check_compose_limits.py -v` puis `python scripts/quality/test_check_image_pins.py -v` sont exécutés
- **THEN** les deux réussissent, y compris leurs cas où l'étape du gate manque ou porte une condition `if:`

#### Scenario: Étape conditionnée refusée
- **GIVEN** une copie du dépôt où l'étape du gate d'identité dans le job des invariants porte `if: false`
- **WHEN** `python scripts/quality/check-twin-script-functions.py` est exécuté avec `--root` sur cette copie
- **THEN** il se termine avec un code non nul en nommant l'étape

#### Scenario: Module partagé absent
- **GIVEN** une copie de `scripts/quality` sans le module partagé
- **WHEN** `check-compose-limits.py` ou `check-image-pins.py` de cette copie est exécuté
- **THEN** il se termine avec un code non nul

### Requirement: Le jeton du dépôt n'est pas conservé après le checkout
Chaque étape `actions/checkout` d'un workflow SHALL déclarer `persist-credentials: false`. Le gate des workflows SHALL échouer sur un checkout qui ne le déclare pas.

#### Scenario: Checkout sans l'option
- **GIVEN** une copie du dépôt où un workflow contient un `actions/checkout` sans `persist-credentials: false`
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le fichier et la ligne

#### Scenario: Dépôt réel
- **GIVEN** les workflows du dépôt
- **WHEN** le gate est exécuté
- **THEN** il réussit et compte les checkouts contrôlés

### Requirement: Chaque job a un délai maximal
Tout job qui s'exécute sur un runner SHALL déclarer `timeout-minutes`. Un job qui appelle un workflow réutilisable est la seule exception. Le gate SHALL échouer sur un job à `runs-on` sans délai.

#### Scenario: Job sans délai
- **GIVEN** une copie du dépôt où un job à `runs-on` n'a pas de `timeout-minutes`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le workflow et le job

#### Scenario: Appel de workflow réutilisable
- **GIVEN** un job défini par `uses:` sans `runs-on`
- **WHEN** le gate est exécuté
- **THEN** ce job n'est pas signalé

### Requirement: Le runner et l'outil de build d'un workflow sont épinglés
Aucun job SHALL NOT s'exécuter sur une image de runner flottante (`*-latest`). Un workflow qui construit le plugin IntelliJ SHALL utiliser le wrapper Gradle du dépôt et SHALL NOT installer une version de Gradle par `gradle-version:`.

#### Scenario: Runner flottant
- **GIVEN** une copie du dépôt où un job déclare `runs-on: ubuntu-latest`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le job

#### Scenario: Gradle installé hors wrapper
- **GIVEN** une copie du dépôt où un workflow déclare `gradle-version:`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le fichier et la ligne

### Requirement: Les identifiants de registre ne restent pas exposés au code d'une pull request sans nécessité
Dans un job qui se connecte à un registre d'images, une étape `run:` postérieure à la connexion SHALL être précédée d'une déconnexion, sauf pour les jobs d'une liste fermée dont la raison est écrite. Le jeton utilisé SHALL être en lecture seule et sa portée SHALL être documentée.

#### Scenario: Script exécuté sans déconnexion
- **GIVEN** une copie du dépôt où un job hors de la liste fermée exécute un script après `docker/login-action` sans `docker logout`
- **WHEN** le gate des workflows est exécuté sur cette copie
- **THEN** il échoue en nommant le job

#### Scenario: Job de la liste fermée
- **GIVEN** un job de la liste fermée, avec sa raison
- **WHEN** le gate est exécuté
- **THEN** ce job est accepté et la liste est affichée dans la sortie

#### Scenario: Entrée de liste sans objet
- **GIVEN** une liste fermée qui nomme un job qui ne se connecte plus à un registre
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant l'entrée périmée

### Requirement: Un script POSIX est extrait en LF quel que soit le réglage du clone
Tout fichier suivi par Git dont le nom finit par `.sh`, ou dont la première ligne désigne un interpréteur de commandes POSIX, SHALL porter l'attribut `eol=lf` et SHALL être enregistré sans retour chariot. Un gate du job des invariants SHALL échouer en nommant tout fichier qui déroge. Le wrapper Maven POSIX et son fichier de propriétés SHALL être couverts.

#### Scenario: État du dépôt
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-posix-script-eol.py` est exécuté
- **THEN** il se termine avec le code 0 et affiche le nombre de scripts POSIX contrôlés, supérieur à zéro

#### Scenario: Clone Windows avec conversion automatique
- **GIVEN** un clone neuf fait avec `git -c core.autocrlf=true clone`
- **WHEN** `git ls-files --eol '*.sh' mvnw` est exécuté dans ce clone
- **THEN** chaque ligne commence par `i/lf    w/lf` et porte `attr/text eol=lf`

#### Scenario: Script ajouté sans règle
- **GIVEN** un dépôt temporaire où un fichier `outil` commençant par `#!/usr/bin/env bash` est suivi sans attribut `eol=lf`
- **WHEN** `python scripts/quality/check-posix-script-eol.py --self-test` l'évalue
- **THEN** le cas constate le code 1 et un message qui nomme le fichier et la règle à ajouter à `.gitattributes`

#### Scenario: Script enregistré avec des retours chariot
- **GIVEN** un dépôt temporaire où un `*.sh` porte l'attribut mais a été enregistré en CRLF
- **WHEN** l'auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Auto-tests des scripts shell sur le poste
- **GIVEN** un clone Windows à `core.autocrlf=true` remis à niveau
- **WHEN** `python scripts/dev/test_start_test_postgres.py` et `python scripts/deploy/test_cgroup_root_validation.py` sont exécutés avec le bash de Git pour Windows
- **THEN** les deux se terminent avec le code 0

### Requirement: Le contrôle des fins de ligne échoue fermé
Le gate des fins de ligne SHALL lire les attributs et le contenu enregistré par Git lui-même. Quand Git est absent, quand la racine n'est pas un dépôt ou quand aucun script POSIX n'est trouvé, il SHALL se terminer avec le code 1 et un message qui nomme la cause ; il SHALL NOT conclure à un succès sur zéro fichier.

#### Scenario: Aucun script trouvé
- **GIVEN** un dépôt temporaire sans aucun script POSIX suivi
- **WHEN** l'auto-test du gate l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Racine hors dépôt
- **GIVEN** un dossier qui n'est pas un dépôt Git
- **WHEN** l'auto-test évalue le gate sur ce dossier
- **THEN** le cas constate le code 1 et un message qui nomme la cause sans afficher de chemin absolu

#### Scenario: Git absent
- **GIVEN** un dépôt temporaire conforme et un `PATH` qui ne nomme qu'un dossier vide
- **WHEN** l'auto-test évalue le gate sur ce dépôt
- **THEN** le cas constate le code 1 et un message qui dit que `git` est introuvable

#### Scenario: Auto-test câblé
- **GIVEN** un `pr-ci.yml` dont le job `invariants` ne lance pas `check-posix-script-eol.py --self-test`
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il se termine avec le code 1 et nomme le script

### Requirement: Tout gate a un auto-test
Tout script `scripts/**/check-*.py` hors `history/` SHALL déclarer l'option `--self-test` ou posséder un fichier `test_*.py` jumeau dans son dossier. `check-ci-wiring.py` SHALL échouer en nommant tout gate qui n'a ni l'un ni l'autre et qui ne figure pas dans la liste fermée des gates en attente.

#### Scenario: État du dépôt
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il se termine avec le code 0 et son message de succès compte les gates dotés d'un auto-test et les gates en attente

#### Scenario: Gate ajouté sans auto-test
- **GIVEN** un arbre où `scripts/quality/check-exemple.py` existe sans `--self-test`, sans `test_check_exemple.py` et hors de la liste fermée
- **WHEN** `python scripts/quality/test_check_ci_wiring.py` évalue cet arbre
- **THEN** le cas constate le code 1 et un message qui nomme `scripts/quality/check-exemple.py`

#### Scenario: Les dix gates du constat
- **GIVEN** les huit gates `check-*-consistency.py`, `check-current-docs-vertical-extension.py` et `scripts/docs/check-current-docs.py`
- **WHEN** chacun est lancé avec `--self-test`
- **THEN** chacun se termine avec le code 0 et affiche le nombre de mutations refusées, supérieur à zéro

### Requirement: L'auto-test d'un gate littéral refuse une mutation par fait affirmé
L'auto-test d'un gate qui affirme des chaînes ou des motifs lus dans des fichiers SHALL, pour chaque fait affirmé sur l'état du dépôt, appliquer une mutation qui le rend faux et constater que le gate échoue en nommant le fichier. Il SHALL échouer quand une mutation est acceptée, quand un fait n'a produit aucune mutation ou quand aucun fait n'a été relevé. Il SHALL NOT modifier un fichier du dépôt.

#### Scenario: Littéral exigé retiré
- **GIVEN** un fait « le fichier contient ce littéral » d'un gate de cohérence
- **WHEN** `--self-test` retire ce littéral d'une copie en mémoire du fichier et réévalue le gate
- **THEN** le gate échoue avec un message qui nomme le fichier

#### Scenario: Littéral interdit introduit
- **GIVEN** un fait « le fichier ne contient pas ce littéral »
- **WHEN** `--self-test` l'introduit dans la copie et réévalue le gate
- **THEN** le gate échoue

#### Scenario: Règle devenue vacuitaire
- **GIVEN** un gate dont une règle accepte la copie mutée
- **WHEN** `--self-test` est exécuté
- **THEN** il se termine avec le code 1 et nomme la règle, le fichier et le littéral

#### Scenario: Aucun fait relevé
- **GIVEN** un gate dont l'évaluation ne relève aucun fait
- **WHEN** `--self-test` est exécuté
- **THEN** il se termine avec le code 1 et non par un succès sur zéro mutation

#### Scenario: Dépôt intact
- **GIVEN** un arbre de travail propre
- **WHEN** les dix auto-tests sont exécutés
- **THEN** `git status --porcelain` ne liste aucun fichier

### Requirement: Les gates sans auto-test sont une liste fermée qui ne peut que diminuer
La liste des gates tolérés sans auto-test SHALL être déclarée dans `check-ci-wiring.py`, chaque entrée avec sa raison. Le gate SHALL échouer quand une entrée désigne un script absent ou un script qui a désormais un auto-test, de sorte que la liste ne puisse ni s'allonger sans relecture ni garder une entrée périmée.

#### Scenario: Entrée périmée
- **GIVEN** une liste fermée qui nomme un gate déclarant maintenant `--self-test`
- **WHEN** `python scripts/quality/test_check_ci_wiring.py` évalue cet arbre
- **THEN** le cas constate le code 1 et un message qui demande de retirer l'entrée

#### Scenario: Entrée sans script
- **GIVEN** une liste fermée qui nomme un script qui n'existe pas
- **WHEN** l'auto-test évalue cet arbre
- **THEN** le cas constate le code 1 et nomme l'entrée

### Requirement: Les zones créées après la mesure de référence sont sous un scope nominatif
Le gate JaCoCo SHALL évaluer un scope nominatif pour le module de l'explorateur sémantique, pour la voie d'indexation WSL2, pour la projection 2D, pour la fraîcheur et l'impact, pour les règles d'architecture et pour l'activité Git, chacun avec un plancher de lignes et de branches tiré d'une mesure citée du rapport agrégé de la CI. Il SHALL échouer quand un préfixe de ces scopes ne désigne plus aucune classe du rapport, et SHALL NOT laisser le scope `global` seul juge de ces zones.

#### Scenario: Les trois scopes sont évalués
- **GIVEN** un rapport agrégé produit par `./mvnw -B -ntp verify`
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** `jacoco-gate.json` contient `explorer-surface`, `wsl-lane` et `semantic-projection` avec leur mesure et leur plancher pour le système courant

#### Scenario: Les tests d'une zone disparaissent
- **GIVEN** un rapport où la couverture des classes de `com/minos/explorer/` est tombée sous le plancher du scope alors que `global` respecte le sien
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 1 et nomme `explorer-surface`, la mesure et le plancher

#### Scenario: Une zone est renommée sans son scope
- **GIVEN** un rapport où aucune classe ne commence par `com/minos/runtime/local/wsl/`
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant le préfixe mort du scope `wsl-lane`

#### Scenario: Déclaration retirée du gate
- **GIVEN** une copie de la table des scopes privée de `semantic-projection`
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` l'évalue
- **THEN** le cas correspondant de l'auto-test échoue en nommant le scope manquant

#### Scenario: Les zones de décembre 2026 sont évaluées
- **GIVEN** un rapport agrégé produit par `./mvnw -B -ntp verify`
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** `jacoco-gate.json` contient `snapshot-change-analysis`, `architecture-rules` et `git-activity-rendering` avec leur mesure et leur plancher pour le système courant

#### Scenario: Une zone de décembre perd son scope
- **GIVEN** trois copies de la table des scopes, chacune privée d'un de ces trois scopes
- **WHEN** l'auto-test du gate les évalue
- **THEN** chaque copie est refusée, message nommant le scope manquant

#### Scenario: Le lecteur de règles perd son plancher
- **GIVEN** une copie de la table où le lecteur du fichier de règles d'architecture n'a plus de plancher de classe
- **WHEN** l'auto-test du gate l'évalue
- **THEN** elle est refusée, message nommant `architecture-rules` et la classe

### Requirement: La garde de la surface HTTP locale a un plancher de classe
Dans le scope de l'explorateur, les classes qui décident de servir une requête (contrôle de l'hôte, de l'origine et du jeton, jeton de session, politique d'écoute) SHALL chacune porter un plancher de lignes et de branches. Le gate SHALL échouer quand l'une d'elles passe sous son plancher, même si le scope respecte le sien.

#### Scenario: Garde affaiblie dans un module bien couvert
- **GIVEN** un rapport où `explorer-surface` respecte son plancher et où `RequestGuard` est sous son plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `com/minos/explorer/RequestGuard`, sa mesure et son plancher

#### Scenario: Classe de garde absente du rapport
- **GIVEN** un rapport où `com/minos/explorer/SessionToken` ne figure plus
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant la classe et ne la compte pas comme conforme

### Requirement: Le budget mémoire des vues a un plancher de classe
La classe qui tient le budget mémoire des vues de requête SHALL appartenir à un scope ciblé du stockage et y porter un plancher de classe. Le gate SHALL échouer quand elle disparaît du rapport ou passe sous ce plancher.

#### Scenario: Budget sous son plancher
- **GIVEN** un rapport où `com/minos/storage/codec/QueryViewMemoryBudget` est sous son plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** le gate échoue en nommant la classe, sa mesure et son plancher

#### Scenario: État du dépôt
- **GIVEN** un rapport agrégé produit par `./mvnw -B -ntp verify` au commit candidat
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** il se termine avec le code 0 et `target/m21-quality/jacoco-gate.json` porte la mesure et le plancher de la classe

### Requirement: Aucun test ne passe à vide derrière un retour anticipé de plateforme
Dans les sources de test Java de tous les modules, plugin IntelliJ compris, une instruction `return` sans valeur gardée par une condition sur le système d'exploitation SHALL être refusée par un gate du job des invariants, que la garde tienne sur une ou plusieurs lignes et quelle que soit l'expression qui lit le système. Un test propre à un système SHALL être restreint par `@EnabledOnOs` et SHALL figurer comme sauté, avec sa raison, dans le rapport de l'autre système.

#### Scenario: État du dépôt
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-test-platform-guards.py` est exécuté
- **THEN** il se termine avec le code 0 et affiche le nombre de fichiers de test lus et le nombre d'exceptions déclarées

#### Scenario: Garde sur deux lignes
- **GIVEN** un fichier de test contenant `if (!CommandLocator.isWindows()) {` suivi de `return;` sur la ligne suivante
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` l'évalue
- **THEN** le cas constate le code 1 et un message qui nomme le fichier et la ligne

#### Scenario: Garde par variable locale
- **GIVEN** un fichier de test qui lit `os.name` dans une variable puis contient `if (!os.contains("linux")) return;`
- **WHEN** l'auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Test Windows sous Linux
- **GIVEN** les tests de `minos-runtime-local` exécutés sous Linux
- **WHEN** le rapport Surefire de `CommandLocatorTest` est lu
- **THEN** `realWindowsBatchInvocationUsesCanonicalSystem32Cmd` et `realWindowsCmdPreservesAdversarialQuotedArguments` y figurent comme sautés

#### Scenario: Aucun fichier lu
- **GIVEN** une racine sans aucune source de test Java
- **WHEN** l'auto-test évalue le gate sur cette racine
- **THEN** le cas constate le code 1 et non un succès sur zéro fichier

### Requirement: Les retours anticipés de plateforme tolérés sont une liste fermée et motivée
Un retour anticipé gardé par le système d'exploitation SHALL n'être toléré que hors d'une méthode de test (extension ou outillage de test) et seulement s'il figure dans la liste d'exceptions du gate, par fichier et par nombre d'occurrences, avec sa raison. Le gate SHALL échouer quand une exception ne correspond plus à aucune occurrence, et SHALL NOT accepter une exception située dans une méthode annotée `@Test`.

#### Scenario: Exception devenue sans objet
- **GIVEN** une liste d'exceptions qui déclare deux occurrences pour un fichier qui n'en contient plus qu'une
- **WHEN** l'auto-test du gate l'évalue
- **THEN** le cas constate le code 1 et un message qui nomme le fichier et les deux nombres

#### Scenario: Exception dans une méthode de test
- **GIVEN** une exception déclarée pour un fichier dont l'occurrence est dans une méthode annotée `@Test`
- **WHEN** l'auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Auto-test câblé
- **GIVEN** un `pr-ci.yml` dont le job `invariants` ne lance pas `check-test-platform-guards.py --self-test`
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il se termine avec le code 1 et nomme le script

### Requirement: Les deux chemins d'un renommage comptent dans une portée calculée
Le calcul de portée du plugin IntelliJ et celui de la qualification Docker SHALL lire le diff sans détection de renommage, de sorte que l'ancien chemin d'un fichier renommé ou supprimé compte comme son nouveau chemin. Une pull request qui déplace un fichier d'un chemin concerné vers un chemin exclu SHALL être déclarée concernée.

#### Scenario: Source principale déplacée sous les tests
- **WHEN** `python scripts/ci/test_docker_gate.py` rejoue, dans un dépôt temporaire, le renommage de `minos-engine/src/main/java/.../Cache.java` vers `minos-engine/src/test/java/.../Cache.java`
- **THEN** la portée Docker est `true`

#### Scenario: Source principale déplacée sous la documentation
- **WHEN** le même auto-test rejoue le renommage d'une source principale vers `docs/`
- **THEN** la portée Docker est `true`

#### Scenario: Rendu déplacé hors des chemins du plugin
- **WHEN** `python scripts/ci/test_plugin_gate.py` rejoue le renommage d'un fichier de `minos-application/src/main/java/com/minos/output/` vers `docs/`
- **THEN** la portée du plugin est `true`

#### Scenario: Renommage interne à la liste d'exclusion
- **WHEN** l'auto-test Docker rejoue le renommage de `docs/a.md` vers `openspec/a.md`
- **THEN** la portée Docker est `false`

### Requirement: Les classes de la frontière de confiance des providers ont un plancher de branches minimal
Le filtre d'environnement des processus de provider, l'exécuteur à propriété forte, la fabrique du plan de scip-java et le gestionnaire des runtimes polyglottes SHALL chacun porter un plancher de classe JaCoCo, jugé sur chaque système où leur scope est jugé. Ce plancher SHALL valoir au moins 0,50 en branches, et au moins 0,80 pour le filtre d'environnement. Un plancher inférieur ou absent MUST faire échouer l'auto-test du gate.

#### Scenario: Plancher abaissé sous le minimum
- **GIVEN** une copie de la table des scopes où le plancher de branches du filtre d'environnement vaut 0,20
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté sur cette copie
- **THEN** l'auto-test échoue en nommant la classe, son plancher et le minimum exigé

#### Scenario: Plancher de classe retiré
- **GIVEN** une copie de la table où l'une des quatre classes n'a plus de plancher de classe
- **WHEN** l'auto-test est exécuté
- **THEN** il échoue en nommant la classe sans plancher

#### Scenario: Érosion de la couverture du filtre d'environnement
- **GIVEN** un rapport JaCoCo où le filtre d'environnement a moins de branches couvertes que son plancher
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** le gate échoue en nommant le scope, la classe, sa mesure et son plancher

#### Scenario: Table réelle
- **GIVEN** la table des scopes du dépôt
- **WHEN** l'auto-test est exécuté
- **THEN** il réussit : les quatre classes portent un plancher de branches au moins égal à leur minimum

### Requirement: Les documents courants nomment les rulesets déclarés et aucun risque ouvert ne vise une branche retirée
Dans `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md` et les pages de `docs/developer/`, tout nom de ruleset cité sous la forme « Protect … » SHALL être un ruleset de `.github/required-checks.json`. Une ligne du registre des risques dont le statut est ouvert SHALL NOT citer la branche `develop`. Le gate des documents courants SHALL échouer dans les deux cas. Les relevés datés ne sont pas concernés.

#### Scenario: Ancien nom de ruleset dans l'état courant
- **GIVEN** une copie du dépôt où `STATUS.md` cite le ruleset « Protect main & develop »
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le fichier et le nom de ruleset inconnu

#### Scenario: Risque ouvert sur la branche retirée
- **GIVEN** une copie du dépôt où une ligne `OPEN` de `docs/architecture/risks/register.md` cite `develop`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant l'identifiant du risque

#### Scenario: Dépôt réel
- **GIVEN** les documents courants après le changement
- **WHEN** `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check` sont exécutés
- **THEN** les deux réussissent

#### Scenario: Relevé daté
- **GIVEN** une section de sprint de `STATUS.md` qui dit « fusionné dans `develop` » pour une PR antérieure au 2026-11-13
- **WHEN** le gate est exécuté
- **THEN** cette mention n'est pas signalée

### Requirement: Un secret n'accompagne pas la compilation du code d'une pull request
Dans un workflow déclenché par `pull_request`, un job dont une étape reçoit un secret par son `env:` d'étape ou par le `with:` d'une action autre que `docker/login-action` SHALL NOT contenir d'étape qui exécute le wrapper Maven, un script de `scripts/` ou une action locale, quelle que soit l'étape ; aucune liste d'exception n'est admise. Un `env:` de job ou de workflow SHALL NOT référencer de secret autre que `DOCKERHUB_USERNAME`.

#### Scenario: Compilation avec le jeton d'analyse
- **GIVEN** une copie du dépôt où une étape de `pr-ci.yml` déclare `SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}` et exécute `./mvnw … test-compile`
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le workflow, le job et l'étape

#### Scenario: Étape hors liste qui reçoit un secret et lance un script du dépôt
- **GIVEN** une copie du dépôt où une étape reçoit un secret et exécute un script de `scripts/`, le gate n'ayant plus aucune liste d'exception
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant l'étape

#### Scenario: Entrée de liste sans objet
- **GIVEN** le gate du dépôt, dont la liste d'exception `SECRET_WITH_REPOSITORY_CODE_KEPT` est supprimée
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** il réussit et affirme qu'aucune table d'exception pour un secret et du code du dépôt n'est déclarée par le gate

#### Scenario: Identifiant Docker Hub au niveau du job
- **GIVEN** les jobs du dépôt qui déclarent `DOCKERHUB_USERNAME` dans leur `env:` de job
- **WHEN** le gate est exécuté
- **THEN** cette déclaration n'est pas signalée par cette règle

#### Scenario: Job à secret qui compile dans une autre étape
- **GIVEN** une copie du dépôt où le job `sonar` de `pr-ci.yml` lance `./mvnw … install` dans une étape sans secret, puis donne `SONAR_TOKEN` à une étape suivante qui n'exécute aucun code du dépôt
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le workflow, le job, l'étape qui reçoit le secret et celle qui exécute le code du dépôt

#### Scenario: Job à secret qui lance un script ou une action locale
- **GIVEN** une copie du dépôt où un job d'un workflow `pull_request` donne un secret à une étape et lance, dans une autre étape, un script de `scripts/` ou une action `uses: ./…`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le job et l'étape fautive

#### Scenario: Secret passé par with
- **GIVEN** une copie du dépôt où un job d'un workflow `pull_request` passe `${{ secrets.SONAR_TOKEN }}` dans le `with:` d'une action et lance `./mvnw` dans une autre étape
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le job

#### Scenario: Connexion à un registre
- **GIVEN** le job `verify` du dépôt, qui passe `secrets.DOCKERHUB_TOKEN` à `docker/login-action`, se déconnecte, puis lance `./mvnw`
- **WHEN** le gate est exécuté
- **THEN** ce job n'est pas signalé par cette règle

#### Scenario: Secret remonté au niveau du job
- **GIVEN** une copie du dépôt où `SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}` est déclaré dans l'`env:` du job `sonar` ou du workflow `pr-ci.yml`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le workflow, le niveau et la variable

#### Scenario: Workflow sans déclencheur pull_request
- **GIVEN** un workflow lancé seulement à la demande ou par planification, dont un job donne un secret à une étape et lance le wrapper Maven
- **WHEN** le gate est exécuté
- **THEN** ce job n'est pas signalé par cette règle

#### Scenario: Dépôt réel
- **GIVEN** les workflows du dépôt, où le job `sonar` ne lance que le scanner sur les classes et rapports transmis par `Verify`
- **WHEN** le gate est exécuté
- **THEN** il réussit sans liste d'exception

### Requirement: Le gate de preuve Docker rend un verdict sur toute pull request
`release-promotion-gate.yml` SHALL s'exécuter sur toute pull request vers `main`, sans filtre de chemins, et SHALL exposer le job `Docker upgrade evidence gate`, exécuté même si un job amont a échoué, a été annulé ou a été sauté. Ce job SHALL réussir seulement si le calcul de portée a réussi et que, selon la portée, la preuve de qualification du candidat est valide ou la qualification a été sautée parce que la pull request n'est pas concernée.

#### Scenario: Pull request hors portée
- **WHEN** `python scripts/ci/test_docker_gate.py` rejoue le verdict avec un calcul de portée réussi, la portée `false` et une qualification sautée
- **THEN** le verdict est « réussi » et nomme la raison « non concerné »

#### Scenario: Pull request concernée dont la qualification échoue
- **WHEN** le verdict reçoit la portée `true` et le résultat `failure` ou `cancelled` de la qualification
- **THEN** le verdict est « échec » (code 1)

#### Scenario: Saut injustifié
- **WHEN** le verdict reçoit la portée `true` et une qualification sautée
- **THEN** le verdict est « échec »

#### Scenario: Calcul de portée en échec
- **WHEN** le verdict reçoit un calcul de portée qui n'a pas réussi, ou une portée vide
- **THEN** la pull request est traitée comme concernée et le verdict est « échec » sans preuve valide

#### Scenario: Check exigé toujours joignable
- **GIVEN** le workflow après le changement
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il se termine avec le code 0 et résout le contexte `Docker upgrade evidence gate` vers un job d'un workflow sans `paths:`

### Requirement: Un job exigé qui attend d'autres jobs s'exécute quel que soit leur résultat
Un job dont le nom est un check exigé et qui déclare `needs:` SHALL déclarer `if: always()` (sous cette forme ou `${{ always() }}`), afin de rendre un verdict quand un job amont a échoué, a été annulé ou a été sauté. `check-ci-wiring.py` SHALL échouer sur un tel job sans cette condition.

#### Scenario: Job exigé sans la condition
- **GIVEN** une copie du dépôt où le job `Docker upgrade evidence gate` déclare `needs:` sans `if: always()`
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté sur cette copie
- **THEN** il se termine avec le code 1 en nommant le workflow et le job

#### Scenario: Dépôt réel
- **GIVEN** les workflows du dépôt, où les deux jobs exigés à `needs:` (`IntelliJ plugin (gate)`, `Docker upgrade evidence gate`) déclarent la condition
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Job exigé sans dépendance
- **GIVEN** un job exigé qui ne déclare pas `needs:`
- **WHEN** le gate est exécuté
- **THEN** ce job n'est pas signalé par cette règle

### Requirement: Une pull request n'échappe à la qualification Docker que par une liste fermée de chemins
Le calcul de portée SHALL déclarer une pull request hors portée seulement si chacun de ses fichiers modifiés appartient à une liste fermée de chemins sans effet sur l'image ni sur sa mise à niveau. Un chemin inconnu, une base introuvable, une erreur Git ou un déclenchement manuel SHALL la déclarer concernée. La liste SHALL NOT contenir le workflow du gate, ses scripts, `docker/`, un POM ni les sources principales d'un module.

#### Scenario: Documentation seule
- **WHEN** `python scripts/ci/test_docker_gate.py` rejoue une pull request qui ne modifie que des fichiers sous `docs/` et `openspec/`
- **THEN** la portée est `false`

#### Scenario: Un fichier de l'image parmi des documents
- **WHEN** la pull request modifie `docs/user/cli.md` et `docker/Dockerfile.mcp.release`
- **THEN** la portée est `true`

#### Scenario: Chemin absent de la liste
- **WHEN** la pull request modifie un fichier d'un dossier que la liste ne nomme pas
- **THEN** la portée est `true`

#### Scenario: Base introuvable ou déclenchement manuel
- **WHEN** la base du diff est vide ou introuvable, ou l'événement est `workflow_dispatch`
- **THEN** la portée est `true`

#### Scenario: Liste élargie à un chemin de l'image
- **GIVEN** une copie du script de portée dont la liste fermée contient `docker/` ou `pom.xml`
- **WHEN** l'auto-test est exécuté sur cette copie
- **THEN** il échoue en nommant l'entrée interdite

### Requirement: L'analyse d'une pull request ne lit aucune configuration du scanner venue de la pull request
Dans un workflow déclenché par `pull_request`, un job qui donne `SONAR_TOKEN` à une étape SHALL écrire dans le workflow l'hôte, l'organisation et le projet de l'analyse, et SHALL échouer avant l'analyse si l'arbre extrait contient un fichier `sonar-project.properties`, à toute profondeur. Le gate des workflows SHALL refuser un tel job sans ce contrôle ou sans ces paramètres.

#### Scenario: Job d'analyse sans contrôle du fichier de configuration
- **GIVEN** une copie du dépôt où le job `sonar` de `pr-ci.yml` n'a plus d'étape qui refuse un `sonar-project.properties` avant l'analyse
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le workflow et le job

#### Scenario: Hôte de l'analyse absent du workflow
- **GIVEN** une copie du dépôt où l'étape d'analyse ne fixe plus `sonar.host.url`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue en nommant le paramètre manquant

#### Scenario: Dépôt réel
- **GIVEN** les workflows du dépôt
- **WHEN** le gate est exécuté
- **THEN** il réussit et le job `sonar` porte le contrôle et les trois paramètres

### Requirement: Un fichier à fin de ligne épinglée est enregistré sans retour chariot
Tout fichier suivi par Git dont l'attribut résolu porte `eol=lf` ou `eol=crlf` SHALL être enregistré sans retour chariot (`i/lf`), quelles que soient ses fins de ligne à l'extraction. `check-posix-script-eol.py` SHALL échouer en nommant tout fichier enregistré `i/crlf` ou `i/mixed` sous un tel attribut, avec la commande `git add --renormalize` qui le corrige. Les fichiers batch du wrapper Maven et du wrapper Gradle SHALL être couverts.

#### Scenario: Wrapper batch réécrit en CRLF par une PR de dépendance
- **GIVEN** un dépôt temporaire avec `*.cmd text eol=crlf` où `mvnw.cmd` est enregistré avec des retours chariot
- **WHEN** `python scripts/quality/check-posix-script-eol.py --self-test` évalue ce cas
- **THEN** le cas constate le code 1 et un message qui nomme `mvnw.cmd` et `git add --renormalize -- mvnw.cmd`

#### Scenario: Lanceur PowerShell enregistré en CRLF
- **GIVEN** un dépôt temporaire avec `*.ps1 text eol=crlf` où un `x.ps1` est enregistré avec des retours chariot
- **WHEN** l'auto-test du gate évalue ce cas
- **THEN** le cas constate le code 1

#### Scenario: Clone du dépôt avec un blob CRLF
- **GIVEN** un clone du dépôt où `git update-index --cacheinfo` enregistre pour `mvnw.cmd` un blob en CRLF, de sorte que `git ls-files --eol mvnw.cmd` affiche `i/crlf`
- **WHEN** `python scripts/quality/check-posix-script-eol.py --root <clone>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `mvnw.cmd`

#### Scenario: Dépôt au HEAD
- **WHEN** `python scripts/quality/check-posix-script-eol.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0, et `mvnw.cmd`, `minos-intellij/gradlew.bat` et `minos.cmd` comptent parmi les fichiers contrôlés

### Requirement: Les fichiers batch suivis ont leur fin de ligne épinglée
Tout fichier suivi par Git dont le nom finit par `.cmd` ou `.bat`, hors d'un dossier `fixtures/`, SHALL avoir l'attribut résolu `eol=crlf`. `check-posix-script-eol.py` SHALL échouer en nommant le fichier et la règle `.gitattributes` attendue, que le fichier soit enregistré avec ou sans retour chariot.

#### Scenario: Pin retiré des fichiers batch
- **GIVEN** un dépôt temporaire avec `*.cmd text` sans `eol=crlf` et un `mvnw.cmd` suivi
- **WHEN** `python scripts/quality/check-posix-script-eol.py --self-test` évalue ce cas
- **THEN** le cas constate l'échec et le message qui nomme `mvnw.cmd` et `*.cmd text eol=crlf`

#### Scenario: Fichier batch rendu binaire
- **GIVEN** un dépôt temporaire avec `*.bat binary` et un `gradlew.bat` suivi
- **WHEN** le même auto-test évalue ce cas
- **THEN** le cas constate l'échec et le message qui nomme `gradlew.bat`

#### Scenario: Dépôt au HEAD
- **WHEN** `python scripts/quality/check-posix-script-eol.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0
- **AND** `git ls-files --eol -- '*.cmd' '*.bat'` montre `attr/text eol=crlf` sur chaque ligne

### Requirement: Les documents d'état ne citent aucun décompte d'auto-test non relu
`docs/project/governance/STATUS.md` et `docs/project/governance/ROADMAP.md` SHALL NOT écrire le nombre de cas d'un auto-test de gate, qu'aucun gate ne compare au dépôt.

#### Scenario: Documents d'état sans décompte
- **GIVEN** le dépôt après correction
- **WHEN** `git grep -nE "[0-9]+ cas\b" -- docs/project/governance/STATUS.md docs/project/governance/ROADMAP.md` est exécuté
- **THEN** la commande ne rend aucune ligne et se termine avec le code 1

#### Scenario: Décompte réintroduit
- **GIVEN** une copie de travail où `STATUS.md` écrit de nouveau « garde de frontières testée règle par règle (332 cas) »
- **WHEN** la même commande est exécutée
- **THEN** elle rend cette ligne et se termine avec le code 0, ce que la revue refuse

#### Scenario: Faits produit inchangés
- **GIVEN** le dépôt après correction
- **WHEN** `python scripts/docs/check-current-docs.py` puis `python scripts/docs/product-facts.py --check` sont exécutés
- **THEN** les deux commandes se terminent avec le code 0

### Requirement: Les liens relatifs des changements archivés mènent à un fichier du dépôt
Dans les fichiers Markdown de `openspec/changes/archive/`, la cible de tout lien relatif SHALL exister dans le dépôt, à la casse près. `scripts/docs/check-archived-change-links.py` SHALL échouer en nommant le fichier, la ligne et la cible sinon, et SHALL échouer si le dossier des archives manque ou ne contient aucun fichier Markdown. Les blocs de code, le code en ligne, les URL et les ancres pures SHALL NOT être lus comme des liens.

#### Scenario: Archivage sans recalcul de la profondeur
- **GIVEN** un changement archivé dont la proposition garde `../../../docs/x.md`, cible valide avant l'archivage
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il se termine avec le code 1, nomme le fichier, la ligne et la cible
- **AND** il propose `../../../../docs/x.md`, qui existe

#### Scenario: Cible qui ne diffère que par la casse
- **GIVEN** un lien archivé vers `SUIVI.MD` alors que le fichier s'appelle `SUIVI.md`
- **WHEN** le gate est exécuté, sous Windows comme sous Linux
- **THEN** il se termine avec le code 1

#### Scenario: Cible séparée par des barres obliques inverses
- **GIVEN** un lien archivé vers un fichier existant, écrit avec `\` au lieu de `/`
- **WHEN** le gate est exécuté, sous Windows comme sous Linux
- **THEN** il se termine avec le code 1

#### Scenario: Cible hors du dépôt
- **GIVEN** un lien archivé dont les `..` remontent au-dessus de la racine du dépôt
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 1

#### Scenario: Texte qui n'est pas un lien relatif
- **GIVEN** un fichier archivé où une cible absente n'apparaît que dans un bloc de code ou du code en ligne, à côté d'une URL et d'une ancre pure
- **WHEN** le gate est exécuté
- **THEN** il ne signale aucune de ces formes

#### Scenario: Archives absentes
- **GIVEN** une racine sans `openspec/changes/archive/`, ou dont ce dossier n'a aucun fichier Markdown
- **WHEN** le gate est exécuté avec `--root` sur cette racine
- **THEN** il se termine avec le code 1

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des liens
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 0 et affiche le nombre de fichiers et de liens lus

### Requirement: Un lien archivé sans cible n'est toléré que par une liste nominative
Un lien relatif archivé dont la cible n'existe plus nulle part SHALL être toléré seulement par une entrée de `TOLERATED_LINKS` qui nomme le fichier, la cible et la raison. `check-archived-change-links.py` SHALL échouer sur une entrée sans raison et sur une entrée qui ne correspond plus à aucun lien cassé.

#### Scenario: Lien toléré
- **GIVEN** une entrée motivée pour le fichier et la cible exacts d'un lien cassé
- **WHEN** `python scripts/docs/test_check_archived_change_links.py` évalue ce cas
- **THEN** le gate ne signale pas ce lien, et signale toujours la même cible dans un autre fichier

#### Scenario: Entrée obsolète
- **GIVEN** une entrée dont le lien est corrigé, ou n'existe plus
- **WHEN** le même auto-test évalue ce cas
- **THEN** le gate échoue en nommant l'entrée à retirer

#### Scenario: Entrée sans raison
- **GIVEN** une entrée dont la raison est vide
- **WHEN** le même auto-test évalue ce cas
- **THEN** le gate échoue en nommant l'entrée

### Requirement: Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java
Les pages de `docs/architecture/arc42/` SHALL nommer le pilote PostgreSQL et les bibliothèques Java du produit sans leur numéro de version, et SHALL renvoyer au POM qui le porte.

#### Scenario: Vues sans version recopiée
- **GIVEN** le dépôt après correction
- **WHEN** `git grep -niE "(postgresql|pgjdbc|jackson|jgit|bindings|mcp) [0-9]+\.[0-9]" -- docs/architecture/arc42` est exécuté
- **THEN** la commande ne rend aucune ligne et se termine avec le code 1

#### Scenario: Version réintroduite
- **GIVEN** une copie de travail où `05-vue-blocs.md` écrit de nouveau `postgresql 42.7.14`
- **WHEN** la même commande est exécutée
- **THEN** elle rend cette ligne et se termine avec le code 0, ce que la revue refuse

### Requirement: L'ouverture de confiance des dépôts analysés garde un plancher de couverture minimal
La classe `com/minos/integration/git/TrustedRepositoryOpening` SHALL être déclarée dans un scope JaCoCo et y porter un plancher de classe d'au moins 0,80 en lignes et 0,65 en branches, jugé sur chaque système où ce scope est jugé. Un plancher absent, un plancher inférieur à l'un de ces minimums ou une classe retirée du scope MUST faire échouer l'auto-test du gate.

#### Scenario: Plancher retiré
- **GIVEN** une copie de la table des scopes où `TrustedRepositoryOpening` n'a plus de plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` juge cette copie
- **THEN** elle est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée de son scope
- **GIVEN** une copie de la table où la classe n'est plus ni dans les préfixes ni dans les planchers de son scope
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** une copie de la table où le plancher de la classe vaut 0,10 en lignes et en branches
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée pour chacun des deux compteurs, message nommant le plancher et le minimum

#### Scenario: Table réelle
- **GIVEN** la table des scopes du dépôt
- **WHEN** le même auto-test est exécuté
- **THEN** il se termine avec le code 0

### Requirement: Un test sans lien symbolique est sauté ou en échec, jamais réussi
Un test Java qui ne peut pas créer son lien symbolique SHALL être compté comme sauté sous Windows et SHALL échouer sur tout autre système. Le gate des gardes de test MUST refuser un saut ou un `return` sans valeur décidé par la réussite d'une création de lien (aide niée ou sondée, `catch` de la création, présence du lien testée après coup) et SHALL écrire les formes qu'il ne lit pas.

#### Scenario: État du dépôt
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-test-platform-guards.py` est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Garde par aide
- **GIVEN** un fichier de test contenant `if (!createSymbolicLink(link, target)) return;`
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` l'évalue
- **THEN** le cas constate le code 1 et un message qui nomme le fichier et la ligne

#### Scenario: Retour dans un catch
- **GIVEN** un fichier de test dont le `catch` d'un `createSymbolicLink` finit par `return;` sans saut
- **WHEN** le même auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Refus sous Windows et ailleurs
- **GIVEN** une création de lien refusée, avec le nom de système injecté
- **WHEN** `mvnw -pl minos-engine -am test -Dtest=TestSymbolicLinksTest "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** le test est abandonné (compté sauté) pour Windows et échoue pour Linux

#### Scenario: Capacité de lien vérifiée avant le code testé
- **GIVEN** un test dont le lien est créé par le code testé, et une création refusée avec le nom de système injecté
- **WHEN** `mvnw -pl minos-engine -am test -Dtest=TestSymbolicLinksTest "-Dsurefire.failIfNoSpecifiedTests=false"` est exécuté
- **THEN** la vérification de la capacité abandonne le test pour Windows et le fait échouer pour Linux
- **AND** aucun fichier de la vérification ne reste dans le répertoire donné

#### Scenario: Sonde ou catch suivi d'un saut
- **GIVEN** un test qui appelle `assumeTrue(canCreateSymbolicLinks(dir), "…")`, et un test dont le `catch` d'un `createSymbolicLink` appelle `assumeTrue(false, "…")`, `abort("…")` ou lève `TestAbortedException`
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Drapeau posé par le try et le catch
- **GIVEN** `boolean linked; try { Files.createSymbolicLink(a, b); linked = true; } catch (IOException e) { linked = false; } assumeTrue(linked, "…");`
- **WHEN** le même auto-test l'évalue
- **THEN** le cas constate le code 1

#### Scenario: Aide niée, quelle que soit sa casse
- **GIVEN** `if (!symlink(a, b)) return;`, `if (!supportsSymlinks(a, b)) return;`, `boolean linked = tryLink(a, b); if (!linked) return;` et une aide qui fait `catch (IOException e) { return; }` autour de la création
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Présence du lien testée après coup
- **GIVEN** une méthode de test qui fait `if (!Files.isSymbolicLink(link)) return;`, puis `if (Files.notExists(link, LinkOption.NOFOLLOW_LINKS)) return;`
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Formes acceptées
- **GIVEN** un test `@EnabledOnOs(OS.LINUX)` qui crée ses liens directement, un appel à `TestSymbolicLinks.createOrSkip`, `assertTrue(Files.isSymbolicLink(link))`, et la forme de l'aide elle-même (appel de création injecté dont le `catch` abandonne)
- **WHEN** le même auto-test les évalue
- **THEN** le cas constate le code 0

### Requirement: Le budget d'un clone distant garde un plancher de couverture minimal
La classe `com/minos/integration/git/RemoteCloneBudget` SHALL être déclarée dans un scope JaCoCo et y porter un plancher de classe d'au moins 0,75 en lignes et 0,70 en branches. Un plancher absent, un plancher inférieur à l'un de ces minimums ou une classe retirée du scope MUST faire échouer l'auto-test du gate.

#### Scenario: Plancher retiré
- **GIVEN** une copie de la table des scopes où `RemoteCloneBudget` n'a plus de plancher de classe
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` juge cette copie
- **THEN** elle est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée de son scope
- **GIVEN** une copie de la table où la classe n'est plus ni dans les préfixes ni dans les planchers
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** une copie de la table où le plancher de la classe vaut 0,10 en lignes et en branches
- **WHEN** le même auto-test juge cette copie
- **THEN** elle est refusée pour chacun des deux compteurs

### Requirement: Le gate de couverture applique les deux planchers d'une classe
Pour chaque classe qui porte un plancher dans un scope, `check-jacoco.py` SHALL échouer quand sa couverture de lignes est sous son plancher de lignes, ou sa couverture de branches sous son plancher de branches, chaque mesure étant comparée à son propre plancher, et SHALL nommer la classe. Son auto-test MUST constater chacun des deux refus séparément.

#### Scenario: Lignes sous le plancher, branches au-dessus
- **GIVEN** l'auto-test du gate, avec une classe au plancher de lignes 0,80 et de branches 0,50, mesurée à 0,60 en lignes et 0,90 en branches, dans un scope dont les seuils sont atteints
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté
- **THEN** le cas constate le code 1 et un message qui nomme la classe, sa mesure de lignes et le plancher 0,800

#### Scenario: Branches sous le plancher, lignes au-dessus
- **GIVEN** l'auto-test du gate, avec une classe dont les lignes dépassent leur plancher et les branches non
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate le code 1, le scope en échec et un message qui nomme la classe

### Requirement: Un saut décidé par la présence d'un lien est refusé hors d'un catch
Dans une méthode de test, `check-test-platform-guards.py` SHALL refuser un `assume*` qui lit `isSymbolicLink` ou `NOFOLLOW_LINKS`, et un `abort`, une `TestAbortedException` ou un `return` sans valeur décidé par un drapeau de lien, que la négation soit écrite `!`, `== false` ou par une branche `else`. Le gate SHALL nommer dans sa documentation `@EnabledIf` et les autres formes qu'il ne lit pas.

#### Scenario: Présence du lien lue par une hypothèse
- **GIVEN** des tests qui font `assumeTrue(Files.isSymbolicLink(a))`, puis `assumeTrue(Files.exists(a, LinkOption.NOFOLLOW_LINKS))` après une création au `catch` vide
- **WHEN** `python scripts/quality/check-test-platform-guards.py --self-test` les évalue
- **THEN** chaque cas constate le code 1 et un message qui nomme le fichier et la ligne

#### Scenario: Abandon hors du catch
- **GIVEN** des tests qui font `if (!linked) Assumptions.abort("x");`, puis `if (!linked) throw new TestAbortedException("x");`, où `linked` est posé par le `try` de la création
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Négation écrite autrement
- **GIVEN** des tests qui font `if (linked == false) return;`, puis `if (linked) { } else { return; }`
- **WHEN** le même auto-test les évalue
- **THEN** chaque cas constate le code 1

#### Scenario: Formes acceptées
- **GIVEN** `assertTrue(Files.isSymbolicLink(link))`, un appel à `TestSymbolicLinks.createOrSkip` et un `if (ready == false) return;` dans une aide sans lien
- **WHEN** le même auto-test les évalue
- **THEN** le cas constate le code 0

#### Scenario: Dépôt réel
- **GIVEN** le dépôt au commit candidat
- **WHEN** `python scripts/quality/check-test-platform-guards.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: Une preuve de dossier désigne une définition unique
Dans un dossier de capacité, le membre d'une preuve `chemin#membre` SHALL être défini sous ce nom exact dans le fichier cité. Un nom défini par plusieurs classes SHALL être écrit `Classe.membre`. `check-capability-dossiers.py` SHALL échouer sinon, en nommant le dossier, l'exigence et le membre ; une sous-chaîne, un commentaire ou un littéral SHALL NOT valoir définition.

#### Scenario: Nom tronqué
- **GIVEN** un dossier qui cite `LeaseTest.java#same`, le fichier ne définissant que `sameOwnerRenews`
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme l'exigence et `same`

#### Scenario: Nom présent dans un commentaire seulement
- **GIVEN** un dossier qui cite une méthode dont le nom n'apparaît que dans un commentaire et une chaîne du fichier
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Homonyme non qualifié
- **GIVEN** un fichier où deux classes définissent la même méthode, citée sans classe
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme les deux classes

#### Scenario: Homonyme qualifié
- **GIVEN** le même fichier et la citation `Classe.méthode`
- **WHEN** le même auto-test est exécuté, puis de nouveau après suppression de la méthode de cette classe
- **THEN** le premier cas est accepté et le second refusé

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des citations
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: La relecture écrite porte sur l'action qui reçoit le jeton d'analyse
`docs/developer/supply-chain.md` SHALL écrire, dans la section du jeton SonarCloud, le commit et la version de l'action qui reçoit `SONAR_TOKEN` dans `pr-ci.yml`. `check-workflow-pins.py` SHALL échouer en nommant les deux fichiers si le commit ou la version diffère, si la section manque ou si le workflow n'écrit pas la version à côté du commit.

#### Scenario: Action montée sans relecture
- **GIVEN** une copie où le workflow épingle un autre commit que celui de la page
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme `pr-ci.yml`, `supply-chain.md` et les deux commits

#### Scenario: Version fausse à côté du bon commit
- **GIVEN** une copie où le commentaire de version du workflow ne correspond pas à celle de la page
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Section absente
- **GIVEN** une copie de la page sans la section du jeton SonarCloud
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après réécriture du paragraphe
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: Les liens et ancres des documents courants mènent à leur cible
Dans les fichiers Markdown suivis de `docs/` et `.claude/`, hors `docs/project/history/` et `docs/project/audits/`, la cible d'un lien relatif SHALL exister à la casse près, et son ancre SHALL correspondre à un titre du fichier visé. `check-archived-change-links.py` SHALL échouer sinon en nommant le fichier, la ligne et la cible. Sa règle sur les archives OpenSpec SHALL NOT changer.

#### Scenario: Ancre sans titre
- **GIVEN** un document courant qui lie `page.md#ancien-titre`, la page n'ayant que « Nouveau titre »
- **WHEN** `python scripts/docs/test_check_archived_change_links.py` est exécuté
- **THEN** le cas constate un refus qui nomme le fichier, la ligne et l'ancre

#### Scenario: Document visé absent
- **GIVEN** un document de `docs/developer/` ou de `.claude/rules/` qui lie un ADR déplacé
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Ancres valides
- **GIVEN** des liens vers un titre accentué, un titre qui contient du code en ligne et le deuxième de deux titres identiques
- **WHEN** le même auto-test est exécuté
- **THEN** aucun n'est refusé

#### Scenario: Historique
- **GIVEN** un lien cassé dans `docs/project/audits/archive/`
- **WHEN** le même auto-test est exécuté
- **THEN** il n'est pas signalé

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des références
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il se termine avec le code 0

#### Scenario: Frontière du périmètre
- **GIVEN** le même lien cassé écrit tour à tour dans `docs/architecture/adr/`, `docs/user/`, `docs/project/roadmap/`, `docs/project/governance/`, `docs/project/sprints/` et `.claude/agents/`, puis dans le `SUIVI.md` d'un audit daté
- **WHEN** le même auto-test est exécuté
- **THEN** chaque document courant est refusé, message nommant le fichier, et le suivi d'audit ne l'est pas

### Requirement: Seul le contrôle Verify de main écrit le cache Maven
Toute étape `actions/setup-java` à `cache: maven` SHALL porter `cache-read-only: true`, sauf celle du job `Verify` de `pr-ci.yml`, en lecture seule hors de `refs/heads/main`, et celle de `release-windows.yml`, nommée avec sa raison. Un workflow lancé par une pull request SHALL NOT employer `actions/cache` ni `actions/cache/save`. `check-workflow-pins.py` SHALL échouer sinon en nommant le fichier et la ligne.

#### Scenario: Lecture seule retirée
- **GIVEN** une copie où un workflow autre que `pr-ci.yml` et `release-windows.yml` perd `cache-read-only: true`, ou l'écrit `false`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow et la ligne

#### Scenario: Verify écrit depuis une pull request
- **GIVEN** une copie où l'étape de `Verify` porte `cache-read-only: false` ou une expression autre que `github.ref != 'refs/heads/main'`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme `pr-ci.yml`

#### Scenario: Cache enregistré par une pull request
- **GIVEN** un workflow déclenché par `pull_request` dont l'étape de repli emploie `actions/cache`, puis `actions/cache/save`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, et la même étape avec `actions/cache/restore` est acceptée

#### Scenario: Exception périmée
- **GIVEN** une copie où `release-windows.yml` n'a plus d'étape qui écrit le cache Maven
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme l'exception sans objet

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après le changement
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: La page des sprints dit ce que vaut un tableau généré
`docs/project/sprints/README.md` SHALL nommer l'outil qui génère les tableaux de sprint, dire qu'un tableau constate l'intégration locale à sa date et n'est jamais mis à jour après la fusion, et renvoyer à l'index des audits, dont le suivi fait foi pour la fusion et l'archivage.

#### Scenario: Page présente et reliée
- **GIVEN** le dépôt après le changement
- **WHEN** `git grep -nE "FURY|intégration locale|audits/README.md" -- docs/project/sprints/README.md` est exécuté
- **THEN** la commande rend au moins une ligne pour chacun des trois termes

#### Scenario: Renvoi cassé
- **GIVEN** une copie de travail où la page renvoie à un index d'audits absent
- **WHEN** `python scripts/docs/check-archived-change-links.py` est exécuté
- **THEN** il échoue en nommant la page, la ligne et la cible

### Requirement: Un dossier de capacité ne cite aucune ligne de fichier
Hors des blocs de code, un dossier de capacité SHALL NOT citer entre accents graves une ligne de fichier (`chemin:ligne`, `chemin:début-fin`, nom de fichier seul compris). Tout membre cité `chemin#membre`, dans la traçabilité ou ailleurs dans le dossier, SHALL désigner une définition unique. `check-capability-dossiers.py` SHALL échouer sinon en nommant le dossier, la ligne du dossier et la citation.

#### Scenario: Ligne citée dans la table des écarts
- **GIVEN** un dossier dont la table des écarts cite `scripts/x.py:12`, puis `scripts/x.py:12-14`, puis `X.java:12`
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le dossier et la citation

#### Scenario: Membre absent hors de la traçabilité
- **GIVEN** un dossier dont une vue ou la table des écarts cite un membre que le fichier ne définit pas
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme le membre

#### Scenario: Citations admises
- **GIVEN** un dossier qui cite un chemin seul, `chemin#membre`, une adresse `127.0.0.1:55432` et une image `nom:1.2`
- **WHEN** le même auto-test est exécuté
- **THEN** aucune n'est refusée

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après conversion des citations
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: Un env de job ou de workflow ne référence que l'identifiant Docker Hub
Dans un workflow déclenché par `pull_request`, un `env:` de job ou de workflow SHALL NOT référencer d'autre secret que `secrets.DOCKERHUB_USERNAME`, sous la variable `DOCKERHUB_USERNAME`. Une ligne d'un tel `env:` que `check-workflow-pins.py` ne lit pas comme une entrée simple SHALL être refusée. Le refus SHALL nommer le workflow et la ligne.

#### Scenario: Jeton sous le nom autorisé
- **GIVEN** un workflow `pull_request` dont un job déclare `DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow et la ligne

#### Scenario: Identifiant sous un autre nom
- **GIVEN** un job qui déclare `AUTRE: ${{ secrets.DOCKERHUB_USERNAME }}`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Ligne illisible après l'identifiant
- **GIVEN** une ligne `DOCKERHUB_USERNAME` conforme suivie d'une clé à point, à espace, échappée ou complexe, ou une valeur multi-ligne, qui référence `secrets.SONAR_TOKEN`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée

#### Scenario: Dépôt conforme
- **GIVEN** les workflows du dépôt, dont chaque `env:` de job à secret porte `DOCKERHUB_USERNAME: ${{ secrets.DOCKERHUB_USERNAME }}`
- **WHEN** `python scripts/quality/check-workflow-pins.py` est exécuté
- **THEN** il réussit

### Requirement: L'env d'un conteneur ou d'un service de job suit la règle de l'env de job
Dans un workflow déclenché par `pull_request`, l'`env:` de `container:` et de chaque service de `services:` SHALL NOT référencer d'autre secret que `secrets.DOCKERHUB_USERNAME`, sous la variable `DOCKERHUB_USERNAME`. Leurs `credentials:` MAY référencer un secret. Un `container:`, un service, un `env:` ou des `credentials:` que `check-workflow-pins.py` ne lit pas SHALL être refusés.

#### Scenario: Jeton dans l'env d'un conteneur ou d'un service
- **GIVEN** un job dont le conteneur, ou un service, déclare dans son `env:` une variable qui référence `secrets.SONAR_TOKEN`
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** le cas constate un refus qui nomme le workflow, la ligne et le conteneur ou le service

#### Scenario: Identifiants de registre d'un conteneur
- **GIVEN** un job dont le conteneur, ou un service, déclare des `credentials:` en bloc d'entrées simples qui référencent un secret
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'absence de refus

#### Scenario: Conteneur ou service illisible
- **GIVEN** un `container:` ou un service écrit en ligne, tenu par une expression ou par un alias
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée

### Requirement: Toute référence au contexte secrets compte comme un secret reçu par l'étape
Dans un workflow déclenché par `pull_request`, une étape reçoit un secret dès qu'une expression de l'étape référence le contexte `secrets`, quelle que soit l'écriture, sur une ou plusieurs lignes, `with:` de `docker/login-action` excepté. Une valeur d'`env:` ou de `with:` que `check-workflow-pins.py` ne lit pas SHALL compter comme un secret. Une référence sans nom lisible SHALL compter comme `SONAR_TOKEN` pour les règles de l'analyse.

#### Scenario: Autre écriture d'une référence
- **GIVEN** un job qui lance `./mvnw` et dont une autre étape référence un secret par `secrets['NOM']`, une autre casse, le contexte entier, une valeur sur plusieurs lignes ou son script
- **WHEN** `python scripts/quality/test_check_workflow_pins.py` est exécuté
- **THEN** chaque forme est refusée avec le nom du job et des deux étapes

#### Scenario: Étape sans secret
- **GIVEN** une étape dont un texte ou un commentaire contient le mot `secrets` hors de toute expression
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate l'absence de refus

#### Scenario: Jeton d'analyse sous une autre écriture
- **GIVEN** une action externe qui reçoit `SONAR_TOKEN` par une autre écriture que `secrets.SONAR_TOKEN`
- **WHEN** le même auto-test est exécuté
- **THEN** le refus de la configuration du scanner et la relecture écrite de l'action sont exigés

#### Scenario: Valeur que le gate ne lit pas
- **GIVEN** un job qui lance `./mvnw` et dont une autre étape a, dans son `env:` ou son `with:`, une valeur à étiquette YAML (`!!…`), un alias ou un caractère échappé précédé d'une ligne de commentaire, ou une expression entre guillemets jamais fermée qui référence `secrets`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque forme est refusée avec le nom de l'étape, et la même étape seule dans son job est acceptée

### Requirement: L'index des dossiers donne le nombre réel de diagrammes
`docs/architecture/diagrams/capacites/README.md` SHALL porter une ligne et une seule par dossier de capacité, dont la colonne « Diagrammes » SHALL être égale au nombre de blocs Mermaid sous `## Vues` du dossier. `check-capability-dossiers.py` SHALL échouer sinon, en nommant le dossier, le nombre annoncé et le nombre compté.

#### Scenario: Nombre périmé
- **GIVEN** une arborescence de test où l'index annonce un diagramme de moins que le dossier
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme le dossier et les deux nombres

#### Scenario: Ligne absente, en double, orpheline ou illisible
- **GIVEN** un index sans la ligne d'un dossier, avec deux lignes pour lui, avec une ligne sans dossier, ou avec un nombre illisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Dépôt conforme
- **GIVEN** l'index et les dossiers du dépôt
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il réussit

### Requirement: Le catalogue généré refuse une ligne de commande qu'il ne sait pas lire
`product-facts.py` SHALL échouer, en citant la ligne, quand une ligne d'une section de commandes de l'aide de la CLI n'a pas la forme « nom, deux espaces au moins, description ». La section des codes de sortie et la phrase finale ne sont pas des commandes. Son auto-test SHALL s'exécuter dans le job des invariants.

#### Scenario: Un seul espace après le nom
- **GIVEN** une aide de test dont une commande n'est suivie que d'un espace
- **WHEN** l'auto-test dérive le catalogue
- **THEN** la dérivation échoue et l'erreur cite la ligne

#### Scenario: Aide réelle
- **GIVEN** l'aide actuelle de la CLI
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il réussit et le catalogue généré ne change pas

#### Scenario: Auto-test câblé
- **GIVEN** le job des invariants
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il réussit ; il échoue sur une copie du workflow sans l'étape de cet auto-test

### Requirement: Le retour à une version antérieure est documenté avec ses conditions
Le guide d'installation SHALL porter une section de retour arrière qui nomme la sauvegarde PostgreSQL, le format des snapshots et l'index sémantique. La section arc42 08 SHALL y renvoyer et SHALL NOT affirmer que reprendre le JAR précédent suffit. `check-current-docs.py` SHALL échouer sinon, en nommant le fichier et l'élément en cause.

#### Scenario: Promesse sans condition
- **GIVEN** la section arc42 08 où la phrase « revenir au JAR précédent suffit » est remise
- **WHEN** l'auto-test de `check-current-docs.py` évalue cette copie
- **THEN** elle est refusée et l'erreur nomme la page

#### Scenario: Renvoi absent
- **GIVEN** la section arc42 08 sans le lien vers la section de retour arrière du guide
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée

#### Scenario: Donnée oubliée dans la section
- **GIVEN** un guide dont la section de retour arrière ne nomme plus une des trois données, alors qu'une autre section la nomme encore
- **WHEN** le même auto-test évalue cette copie, une fois par donnée
- **THEN** chaque copie est refusée et l'erreur nomme la donnée absente

#### Scenario: Section absente ou en double
- **GIVEN** un guide sans la section de retour arrière, ou qui la porte deux fois
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée ; l'absence n'est jamais lue comme une réussite

#### Scenario: Dépôt conforme
- **GIVEN** le guide et la page du dépôt
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il réussit

### Requirement: Les sections arc42 relues portent la date de leur relecture
Les sections arc42 01, 02, 03, 04, 07, 08 et 12 SHALL porter dans leur en-tête la date et le commit de leur dernière relecture contre le code. `check-current-docs.py` SHALL échouer quand cette ligne manque ou n'a pas la forme attendue, en nommant la page. Il SHALL NOT présenter cette date comme une preuve de l'exactitude de la page.

#### Scenario: Ligne absente
- **GIVEN** une des sept sections sans sa ligne de relecture
- **WHEN** l'auto-test de `check-current-docs.py` évalue cette copie, une fois par section
- **THEN** chaque copie est refusée et l'erreur nomme la page

#### Scenario: Date sans commit
- **GIVEN** une section dont la ligne de relecture ne cite aucun commit
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée

#### Scenario: Limite écrite
- **GIVEN** `docs/developer/quality-gates.md`
- **WHEN** on lit la description du contrôle des documents courants
- **THEN** elle dit que la date ne prouve pas l'exactitude de la page

### Requirement: Un scénario qualité cite une preuve qui existe ou se dit non automatisé
La vérification de chaque scénario `QS-n` de la section arc42 10 et de `docs/architecture/quality/scenarios.md` SHALL citer au moins une preuve du dépôt par chemin, avec son membre pour un test, ou commencer par « Non automatisé : » suivi d'une raison. `check-capability-dossiers.py` SHALL refuser un fichier ou un membre absent, un nom de test sans chemin et une vérification vide, en nommant la page et le scénario.

#### Scenario: Test cité par son seul nom
- **GIVEN** une arborescence de test où un scénario a pour vérification « Test unitaire » et le nom d'une classe de test sans chemin
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme la page et le scénario

#### Scenario: Fichier ou membre absent
- **GIVEN** un scénario qui cite un fichier absent, puis un scénario qui cite un membre absent d'un fichier existant
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé et l'erreur cite le chemin ou le membre

#### Scenario: Vérification vide, absente ou sans raison
- **GIVEN** un scénario sans ligne de vérification, un autre dont la cellule est vide et un autre réduit à « Non automatisé »
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Limite déclarée
- **GIVEN** un scénario dont la vérification est « Non automatisé : aucune capture réseau dans la CI »
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est accepté

#### Scenario: Dépôt conforme
- **GIVEN** les deux pages du dépôt
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il réussit

### Requirement: Les deux relevés des scénarios qualité listent les mêmes scénarios
La section arc42 10 et `docs/architecture/quality/scenarios.md` SHALL porter les mêmes identifiants `QS-n`, chacun une seule fois. `check-capability-dossiers.py` SHALL échouer quand un identifiant manque d'un côté, est en double, quand une des deux pages est absente ou quand aucun scénario n'y est lu.

#### Scenario: Scénario présent d'un seul côté
- **GIVEN** une arborescence de test où un scénario n'est que dans une des deux pages, dans chaque sens
- **WHEN** l'auto-test du contrôle est exécuté
- **THEN** chaque cas est refusé et l'erreur nomme l'identifiant et la page qui ne l'a pas

#### Scenario: Identifiant en double
- **GIVEN** une page qui porte deux fois le même identifiant
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Page absente ou sans scénario
- **GIVEN** une arborescence sans une des deux pages, puis une page dont aucun scénario n'est lisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé ; un ensemble vide n'est jamais une réussite

### Requirement: Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal
Le masque d'identité, la grammaire des remotes rendus, la lecture du propriétaire des fichiers neufs et celle du compte du processus SHALL chacun porter un plancher de classe, jugé sur chaque système où leur scope l'est et au moins égal au minimum que le gate déclare pour la classe. Un plancher absent ou inférieur à ce minimum, ou une classe retirée de son scope, MUST faire échouer l'auto-test du gate, message nommant le scope et la classe.

#### Scenario: Table réelle
- **GIVEN** la table des scopes du dépôt
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté
- **THEN** il réussit : les quatre classes sont déclarées, avec un plancher de lignes et de branches au moins égal à leur minimum

#### Scenario: Plancher retiré
- **GIVEN** quatre copies de la table, chacune privée du plancher d'une de ces classes
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée du scope
- **GIVEN** quatre copies de la table, chacune sans l'une de ces classes, ni dans les préfixes ni dans les planchers
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** quatre copies de la table où le plancher d'une de ces classes vaut 0,10 en lignes et en branches
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée pour chacun des deux compteurs, message nommant le plancher et le minimum

#### Scenario: Érosion cachée par le scope
- **GIVEN** un rapport où le scope respecte son plancher et où le masque d'identité est sous le sien
- **WHEN** `python scripts/quality/check-jacoco.py` le juge
- **THEN** il se termine avec le code 1 et nomme la classe, sa mesure et son plancher

### Requirement: Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide
`product-facts.py` SHALL échouer quand `docs/user/cli.md` ne montre pas, dans un bloc de code ou entre accents graves, une commande de l'aide générale ou une opération de l'aide de `ide`. L'erreur SHALL nommer chaque absente. Un nom plus long qui commence par le même mot SHALL NOT compter. Une aide de `ide` sans opération lisible SHALL être un échec.

#### Scenario: Commande absente
- **GIVEN** un guide de test sans `hybrid status`
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme `hybrid status`

#### Scenario: Préfixe d'un autre nom
- **GIVEN** un guide de test qui montre `index-status` mais pas `index`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme `index`

#### Scenario: Opération ide absente ou illisible
- **GIVEN** un guide sans `ide program-graph`, puis une source de l'aide de `ide` sans liste d'opérations
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

#### Scenario: Guide du dépôt
- **GIVEN** le guide et les sources du dépôt
- **WHEN** `python scripts/docs/product-facts.py --check` est exécuté
- **THEN** il réussit

### Requirement: Un nombre d'outils MCP écrit dans un document courant est celui du catalogue
`product-facts.py` SHALL échouer quand un document courant écrit un nombre en chiffres, non précédé d'une lettre, suivi de « outils » ou « tools », avec « MCP » ou « read-only » admis entre les deux, et que ce nombre n'est pas celui du catalogue. L'erreur SHALL nommer le fichier, la ligne et le nombre. Les plans datés, l'historique, les ADR et les notes de version numérotées SHALL rester hors de cette lecture.

#### Scenario: Nombre périmé
- **GIVEN** une page développeur de test qui annonce un outil de moins que le catalogue
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme le fichier, la ligne et le nombre

#### Scenario: Numéro collé à une lettre
- **GIVEN** une page de test qui écrit « Five M27 tools », puis la même page avec « 27 tools »
- **WHEN** le même auto-test est exécuté
- **THEN** la première est acceptée, parce que `M27` n'est pas un nombre d'outils, et la seconde est refusée

#### Scenario: Document hors du périmètre
- **GIVEN** le même texte dans une note de version numérotée, puis dans un plan de `docs/project/roadmap/`
- **WHEN** le même auto-test est exécuté
- **THEN** aucun des deux n'est lu, et le même texte dans la note de la version à venir est refusé

#### Scenario: Aucun document lu
- **GIVEN** un arbre de test sans document courant
- **WHEN** le même auto-test est exécuté
- **THEN** le contrôle échoue ; un ensemble vide n'est jamais une réussite

### Requirement: Le guide des surfaces donne les codes de sortie de la CLI
La liste des codes de sortie de `docs/developer/public-surfaces.md` SHALL porter les mêmes valeurs que les constantes de codes de sortie de la CLI. `product-facts.py` SHALL échouer en nommant toute valeur absente ou en trop, et quand la liste ou les constantes ne sont pas lisibles.

#### Scenario: Code absent
- **GIVEN** un guide de test qui liste les codes 0, 1 et 2 pour une CLI qui a aussi le code 3
- **WHEN** `python scripts/docs/test_product_facts.py` est exécuté
- **THEN** le cas constate un refus qui nomme 3

#### Scenario: Code en trop
- **GIVEN** un guide de test qui liste un code que la CLI n'a pas
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme ce code

#### Scenario: Liste ou constantes illisibles
- **GIVEN** un guide sans la liste, puis une source sans constante lisible
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé

### Requirement: Un document d'architecture ne cite un ADR archivé que par exception nommée
Dans `docs/architecture/`, hors `adr/`, sections arc42 09 et 11 et `SYNTHESE.md`, et dans `.claude/`, un document SHALL NOT citer le numéro d'un ADR archivé ou inconnu, sauf exception nommant le fichier, le numéro et la raison. `check-adr-citations.py` SHALL échouer en nommant le fichier, la ligne et le numéro. Une exception sans citation SHALL être refusée. Le contrôle et son auto-test SHALL s'exécuter dans le job des invariants.

#### Scenario: Citation d'un ADR archivé
- **GIVEN** un arbre de test où une page d'architecture cite un ADR archivé, sous la forme `ADR NNNN`, `ADR-NNNN` ou avec un préfixe de domaine, puis comme second numéro d'une énumération
- **WHEN** `python scripts/docs/test_check_adr_citations.py` est exécuté
- **THEN** chaque cas est refusé et l'erreur nomme le fichier, la ligne et le numéro

#### Scenario: Numéro inconnu
- **GIVEN** une page qui cite un numéro absent du registre et des archives
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Exception
- **GIVEN** une citation d'archivé déclarée en exception avec sa raison, puis la même exception après retrait de la citation, puis une exception sans raison
- **WHEN** le même auto-test est exécuté
- **THEN** le premier cas est accepté et les deux autres sont refusés

#### Scenario: Frontière du périmètre
- **GIVEN** la même citation dans `docs/architecture/adr/`, dans la section arc42 09, dans une page de `docs/developer/`, puis dans une règle de `.claude/`
- **WHEN** le même auto-test est exécuté
- **THEN** seule la dernière est refusée

#### Scenario: Registre ou archives absents
- **GIVEN** un arbre sans ADR en vigueur, puis sans archive, puis sans aucune page à lire
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé ; un ensemble vide n'est jamais une réussite

#### Scenario: Contrôle câblé
- **GIVEN** le job des invariants
- **WHEN** `python scripts/quality/check-ci-wiring.py` est exécuté
- **THEN** il réussit ; il échoue sur une copie du workflow sans l'étape de l'auto-test

### Requirement: Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture
Dans le même périmètre, la citation d'un ADR en vigueur SHALL porter son identifiant complet, préfixe de domaine compris. `check-adr-citations.py` SHALL refuser un numéro sans préfixe ou avec le préfixe d'un autre domaine, en nommant l'identifiant attendu.

#### Scenario: Numéro sans préfixe
- **GIVEN** une page de test qui cite un ADR en vigueur sous la forme `ADR-NNNN`, puis dans une énumération
- **WHEN** `python scripts/docs/test_check_adr_citations.py` est exécuté
- **THEN** chaque cas est refusé et l'erreur donne l'identifiant attendu

#### Scenario: Mauvais préfixe
- **GIVEN** une page de test qui cite le numéro d'un ADR en vigueur avec le préfixe d'un autre domaine
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé et l'erreur donne l'identifiant attendu

#### Scenario: Identifiant complet
- **GIVEN** une page qui cite le même ADR par son identifiant, en texte et dans la cible d'un lien
- **WHEN** le même auto-test est exécuté
- **THEN** elle est acceptée

#### Scenario: Dépôt conforme
- **GIVEN** les documents du dépôt
- **WHEN** `python scripts/docs/check-adr-citations.py` est exécuté
- **THEN** il réussit et annonce le nombre de citations lues

### Requirement: Le registre des risques ne garde ni statut transitoire ni workflow absent
Dans `docs/architecture/risks/register.md`, le statut d'un risque actif SHALL NOT contenir « en qualification » ni « en cours ». Un workflow cité, par un nom de fichier `.yml` ou après le mot « workflow », SHALL exister dans `.github/workflows/`, par son fichier ou par son nom. `check-current-docs.py` SHALL échouer sinon, en nommant la ligne et la valeur, et quand le tableau des risques actifs ne se lit pas.

#### Scenario: Statut transitoire
- **GIVEN** l'auto-test du gate, avec un risque actif au statut « Remédiation en qualification », puis « Traitement en cours »
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne et le statut

#### Scenario: Workflow absent
- **GIVEN** le même auto-test, avec un registre qui cite le workflow `Post-228 Hardening Invariants`, puis le fichier `disparu.yml`
- **WHEN** l'auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne et le workflow

#### Scenario: Tableau illisible
- **GIVEN** le même auto-test, avec un registre sans tableau des risques actifs
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, où R-23 et R-24 sont dans les risques résolus et où le registre cite `release-windows.yml`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il se termine avec le code 0

### Requirement: L'état du projet n'est pas daté avant sa section la plus récente
La date écrite après « mis à jour le » en tête de `docs/project/governance/STATUS.md` SHALL être égale ou postérieure à la date la plus récente des titres `##` du document, écrite `AAAA-MM-JJ` ou `J mois AAAA`. `check-current-docs.py` SHALL échouer sinon, en nommant les deux dates et le titre, et quand la date d'en-tête manque.

#### Scenario: En-tête en retard
- **GIVEN** l'auto-test du gate, avec un en-tête au 13 octobre 2026 et un titre « Étude du 25 décembre 2026 », puis un titre daté `2026-12-25`
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** chaque cas est refusé, message nommant les deux dates et le titre

#### Scenario: En-tête sans date
- **GIVEN** le même auto-test, avec un en-tête sans « mis à jour le »
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé

#### Scenario: Date dans le corps
- **GIVEN** le dépôt, dont un paragraphe de `STATUS.md` écrit une échéance de 2027
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** cette date n'est pas comparée

### Requirement: Le suivi d'audit nomme chaque sprint qui a un tableau
Pour chaque dossier `SPR-<n>` de `docs/project/sprints/`, un `SUIVI.md` de `docs/project/audits/`, archives comprises, SHALL porter une section `## Sprint <n>`. Cette section dit le résultat, la pull request et l'archivage, ou pourquoi le sprint est écarté. `check-current-docs.py` SHALL échouer quand la section manque, en nommant le sprint.

#### Scenario: Sprint sans section
- **GIVEN** l'auto-test du gate, avec un suivi d'audit dont la section du sprint 30 est retirée
- **WHEN** `python scripts/docs/check-current-docs.py --self-test` est exécuté
- **THEN** le cas est refusé, message nommant `SPR-30`
- **AND** une section « Sprint 3 » ne compte pas pour le sprint 30

#### Scenario: Sprint écarté
- **GIVEN** le sprint 32, écarté avec 0 tâche faite sur 18
- **WHEN** un lecteur ouvre le suivi de l'audit
- **THEN** sa section dit qu'il est écarté, ce que la mesure a montré et la décision du propriétaire

#### Scenario: Dossier d'une autre forme
- **GIVEN** `docs/project/sprints/AUDIT-S21-S22-SUITES/` et `campaigns/`
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** aucun des deux n'est exigé par la règle

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [controles-de-fusion](../../../docs/architecture/diagrams/capacites/controles-de-fusion.md)
