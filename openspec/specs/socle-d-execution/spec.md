# socle-d-execution Specification

## Purpose
Définit ce que MINOS garantit sur les runtimes qu'il livre ou sur lesquels il tourne : un runtime Node maintenu et de même majeur sur chaque plateforme, et un inventaire de provenance de l'image Docker qui reflète les binaires réellement installés plutôt que des versions recopiées. La baseline Java du produit est une exigence de cette capacité, et son gate relève de l'ADR GEN-0077.

## Requirements

### Requirement: Le runtime Node livré est maintenu et de même majeur sur chaque plateforme
Le catalogue `embedded-tools.json` SHALL déclarer, pour chaque plateforme livrée, un runtime Node d'une ligne LTS maintenue et de même version majeure. Les `ARG` du Dockerfile de release SHALL correspondre au catalogue. La qualification de l'image contrôle la version de Node sans lancer de provider Node : cette exécution MUST être déclarée non qualifiée. Une limitation de compatibilité SHALL NOT figurer dans l'inventaire sans avoir été mesurée.

#### Scenario: Majeurs différents entre plateformes
- **GIVEN** une copie du catalogue où `linux-x64` déclare Node 20 et `windows-x64` Node 24
- **WHEN** `python scripts/quality/check-tools-manifest.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant les deux versions

#### Scenario: Dockerfile en retard sur le catalogue
- **GIVEN** une copie du dépôt où `NODE_VERSION` du Dockerfile diffère du catalogue
- **WHEN** le gate est exécuté sur cette copie
- **THEN** le gate échoue

#### Scenario: Providers Node qualifiés dans l'image
- **GIVEN** l'image de release construite avec le Node du catalogue
- **WHEN** `scripts/ci/qualify-docker-release.sh` est exécuté
- **THEN** la version de Node de l'image est celle du catalogue et l'artefact SCIP versionné de la fixture TypeScript est importé
- **AND** aucun provider Node n'est lancé

### Requirement: L'inventaire de provenance de l'image reflète les binaires installés
Les versions de .NET, Go, Rust et Node écrites dans `provider-inventory.json` SHALL être lues sur les binaires de l'image pendant sa construction. Le Dockerfile SHALL NOT contenir de version littérale pour ces champs. La construction SHALL échouer si une version ne peut pas être lue.

#### Scenario: Littéral de version dans l'inventaire
- **GIVEN** une copie du Dockerfile dont le bloc d'inventaire contient `"toolchain":"1.97.1"`
- **WHEN** `python scripts/quality/check-tools-manifest.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant la ligne

#### Scenario: Inventaire comparé aux binaires
- **GIVEN** l'image de release construite
- **WHEN** `scripts/ci/qualify-docker-release.sh` compare chaque version de l'inventaire à la sortie du binaire correspondant dans le conteneur
- **THEN** les quatre valeurs sont égales

#### Scenario: Version illisible à la construction
- **GIVEN** une construction où la commande de version d'une toolchain ne rend rien
- **WHEN** l'étape qui écrit l'inventaire s'exécute
- **THEN** la construction échoue et aucun inventaire n'est écrit

### Requirement: Le produit se construit et s'exécute sur un JDK LTS maintenu
Le noyau, la CLI, le MCP, le stockage et les providers SHALL être compilés pour Java 21 et SHALL refuser de se construire sur un autre JDK majeur. Les images Docker et le runtime de l'installateur Windows SHALL embarquer un JDK 21. Le plugin IntelliJ SHALL rester en Java 21.

#### Scenario: Construction sur le JDK de la baseline
- **GIVEN** un JDK 21 et le wrapper Maven
- **WHEN** `./mvnw -B -ntp verify` est exécuté sous Linux puis sous Windows
- **THEN** le reactor se construit et tous les tests passent

#### Scenario: Refus d'un autre JDK
- **GIVEN** un JDK 17 ou 25 désigné par `JAVA_HOME`
- **WHEN** `./mvnw -B -ntp validate` est exécuté
- **THEN** Maven Enforcer échoue en nommant la version exigée

#### Scenario: Exécution sur le runtime Java 21 d'un pair MCP
- **GIVEN** le jar ombré produit par le reactor et un Java 21 réel, avec un `MINOS_HOME` vide et temporaire
- **WHEN** `java -jar <jar> mcp` reçoit `initialize`, `tools/list` puis `minos_index_status` en STDIO
- **THEN** le serveur répond à chaque requête, déclare les outils attendus et sort avec le code 0 à la fermeture de l'entrée

#### Scenario: Runtime embarqué
- **GIVEN** l'image Docker de release et l'installation Windows produites par la CI
- **WHEN** `java -version` est exécuté dans l'image et par le runtime de l'installation
- **THEN** la version affichée est une version 21

### Requirement: La version de Java est énoncée une seule fois et contrôlée partout
La propriété `maven.compiler.release` du POM racine SHALL être la source de vérité. Le gate `check-toolchain-baseline.py` SHALL échouer quand la borne de l'enforcer, un `java-version:` de workflow, une image `eclipse-temurin`, `docs/developer/TOOLCHAIN_POLICY.md`, `AGENTS.md` ou `openspec/config.yaml` énonce une autre version. Les étapes du plugin IntelliJ SHALL être reconnues par une liste fermée.

#### Scenario: Workflow resté sur l'ancienne version
- **GIVEN** une copie du dépôt où un workflow du produit déclare `java-version: '24'`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur cette copie
- **THEN** le gate échoue et nomme le fichier, la ligne et la version attendue

#### Scenario: Image restée sur l'ancienne version
- **GIVEN** une copie du dépôt où un Dockerfile déclare `FROM eclipse-temurin:24.0.2_12-jre`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** le gate échoue et nomme le Dockerfile

#### Scenario: Étape du plugin en Java 21
- **GIVEN** le dépôt réel, où les étapes du plugin IntelliJ déclarent `java-version: '21'`
- **WHEN** le gate est exécuté
- **THEN** il réussit et son message compte les sites comparés

#### Scenario: Version inconnue hors de la liste fermée
- **GIVEN** une copie du dépôt où un workflow hors de la liste du plugin déclare `java-version: '21'`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** le gate échoue

### Requirement: La politique de toolchain nomme la fin de support de chaque baseline
`docs/developer/TOOLCHAIN_POLICY.md` SHALL indiquer, pour le JDK du produit, la date de fin de correctifs connue et le délai avant cette date auquel un changement de baseline est ouvert. Une baseline hors support SHALL figurer au registre des risques avec une échéance tant qu'elle n'est pas remplacée.

#### Scenario: Politique sans date de fin de support
- **GIVEN** une copie du dépôt où la section Java de la politique ne contient aucune date de fin de support
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant la section

#### Scenario: Politique à jour
- **GIVEN** le dépôt réel après la migration
- **WHEN** `python scripts/docs/check-current-docs.py` et le gate de baseline sont exécutés
- **THEN** les deux réussissent

### Requirement: Aucun workflow n'installe une baseline Java précédente
Aucun workflow SHALL NOT installer une version de Java autre que celle du POM racine, hors des étapes du plugin IntelliJ reconnues par leur liste fermée. Le gate `check-toolchain-baseline.py` SHALL NOT comporter d'exception pour une baseline précédente : une étape `java-version:` d'une autre version SHALL le faire échouer, y compris dans un workflow de qualification de mise à niveau.

#### Scenario: Étape Java 25 dans un workflow de qualification
- **GIVEN** une copie du dépôt où `release-promotion-gate.yml` ou `docker-upgrade-qualification.yml` déclare une étape `java-version: '25'`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant le fichier, la ligne et la version attendue

#### Scenario: Dépôt réel
- **GIVEN** les workflows du dépôt après le changement
- **WHEN** le gate est exécuté
- **THEN** il réussit et aucun workflow ne contient d'étape `java-version` autre que la baseline et les étapes du plugin

#### Scenario: Candidat A construit pour une autre version
- **GIVEN** une qualification de mise à niveau lancée à la main depuis un candidat A dont le POM impose une version de Java que le runner n'a pas
- **WHEN** `scripts/ci/qualify-docker-upgrade.ps1` résout le JDK de ce candidat
- **THEN** la qualification échoue avant tout build en nommant la version requise, sans construire le candidat avec un autre JDK

### Requirement: Chaque wrapper de build exige l'empreinte de sa distribution
`.mvn/wrapper/maven-wrapper.properties` et `minos-intellij/gradle/wrapper/gradle-wrapper.properties` SHALL porter chacun exactement une ligne `distributionSha256Sum=` de 64 caractères hexadécimaux minuscules et une `distributionUrl` en `https` sous l'hôte attendu. Le wrapper Maven SHALL rester en `distributionType=only-script`. `check-toolchain-baseline.py` SHALL échouer en nommant le fichier dans tout autre cas, fichier absent compris.

#### Scenario: Somme retirée par une montée de wrapper
- **GIVEN** une copie du dépôt où la ligne `distributionSha256Sum` de `.mvn/wrapper/maven-wrapper.properties` est supprimée
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `.mvn/wrapper/maven-wrapper.properties`
- **AND** la même suppression dans `minos-intellij/gradle/wrapper/gradle-wrapper.properties` échoue de même

#### Scenario: Somme mal formée ou doublée
- **GIVEN** l'auto-test du gate, avec un wrapper dont la somme vaut `00`, puis un wrapper qui porte deux lignes `distributionSha256Sum`
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas constate le refus et le message qui nomme le fichier

#### Scenario: Distribution servie hors de l'hôte attendu
- **GIVEN** une copie du dépôt où la `distributionUrl` du wrapper Maven commence par `http://`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme l'URL refusée

#### Scenario: Wrapper Maven qui téléchargerait un jar
- **GIVEN** une copie du dépôt où `distributionType=only-script` est remplacé par `distributionType=bin`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** le gate se termine avec le code 1

#### Scenario: Dépôt au HEAD
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0 et compte les deux wrappers parmi les sites comparés

### Requirement: Chaque archive épinglée de l'image est vérifiée avant usage
Pour chaque `ARG` d'empreinte que `embedded-tools.json` attribue à `docker/Dockerfile.mcp.release`, une seule instruction `RUN` SHALL le consommer. Elle SHALL commencer par `set -e`, contenir une fois `sha256sum -c -` sur cet `ARG`, sans `||`, `set +e` ni `trap`, et n'utiliser le fichier avant ce contrôle que pour le télécharger ou l'effacer. `check-tools-manifest.py` SHALL échouer sinon, en nommant l'`ARG` et la ligne.

#### Scenario: Contrôle neutralisé par un OU logique
- **GIVEN** une copie du dépôt où la ligne de contrôle de `MAVEN_ZIP_SHA256` finit par `sha256sum -c - || true; \`
- **WHEN** `python scripts/quality/check-tools-manifest.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `MAVEN_ZIP_SHA256` et la ligne

#### Scenario: Instruction sans arrêt sur erreur
- **GIVEN** une copie du dépôt où l'instruction qui vérifie `NODE_LINUX_SHA256` commence par `set -ux`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il se termine avec le code 1 et nomme `NODE_LINUX_SHA256`

#### Scenario: Archive utilisée avant son contrôle
- **GIVEN** l'auto-test du gate, avec un Dockerfile où `unzip` de l'archive Maven précède la ligne de contrôle
- **WHEN** `python scripts/quality/test_check_tools_manifest.py` est exécuté
- **THEN** le cas constate le refus et le message qui nomme l'`ARG`

#### Scenario: Contrôle supprimé pour un outil du catalogue
- **GIVEN** une copie du dépôt où la ligne de contrôle de `SCIP_DOTNET_NUPKG_SHA256` est supprimée
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il se termine avec le code 1 et nomme `SCIP_DOTNET_NUPKG_SHA256`

#### Scenario: Dockerfile au HEAD
- **WHEN** `python scripts/quality/check-tools-manifest.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0 et les six `ARG` d'empreinte du catalogue sont reconnus vérifiés

### Requirement: Les versions de Maven écrites dans la documentation courante sont celles du wrapper ou de l'image
Dans la liste fermée des documents courants qui décrivent la toolchain (`STATUS.md`, `ROADMAP.md`, `TOOLCHAIN_POLICY.md`, `code-audit.md`, `docker-runtime.md`, `supply-chain.md`), toute version de Maven écrite SHALL être celle de `.mvn/wrapper/maven-wrapper.properties` ou le `MAVEN_VERSION` de `docker/Dockerfile.mcp.release`. `check-toolchain-baseline.py` SHALL échouer sinon, en nommant le fichier, la ligne et les deux références.

#### Scenario: Version de wrapper périmée dans l'état du produit
- **GIVEN** une copie du dépôt où `docs/project/governance/STATUS.md` écrit « Maven Wrapper : Maven 3.10.0 » alors que le wrapper télécharge 3.10.2
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `STATUS.md`, la ligne, 3.10.2 et la version de l'image

#### Scenario: Version de l'image citée par la page utilisateur
- **GIVEN** le dépôt où `docs/user/docker-runtime.md` écrit « Apache Maven 3.9.16 », égal au `MAVEN_VERSION` du Dockerfile
- **WHEN** le gate est exécuté
- **THEN** cette mention est acceptée

#### Scenario: Document de la liste absent
- **GIVEN** l'auto-test du gate, avec un arbre où un document de la liste fermée manque
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** le cas constate le refus, qui nomme le document manquant

#### Scenario: Dépôt après réécriture des documents
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: La somme du wrapper Maven est écrite sous la forme que lit mvnw
Dans `.mvn/wrapper/maven-wrapper.properties`, toute ligne non commentaire qui porte la clé `distributionUrl` ou `distributionSha256Sum` SHALL commencer par cette clé suivie aussitôt de `=` et finir par un saut de ligne. `check-toolchain-baseline.py` SHALL échouer en nommant le fichier et la ligne sur une clé indentée, suivie d'une espace, séparée par `:`, ou en dernière ligne sans saut de ligne. `gradle-wrapper.properties` SHALL rester lu comme un fichier de propriétés Java.

#### Scenario: Espace avant le signe égal
- **GIVEN** une copie du dépôt où la ligne de somme du wrapper Maven devient `distributionSha256Sum =<somme>`
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `.mvn/wrapper/maven-wrapper.properties` et la ligne

#### Scenario: Deux-points ou clé indentée
- **GIVEN** l'auto-test du gate, avec un wrapper Maven dont la ligne est `distributionSha256Sum:<somme>`, puis `  distributionSha256Sum=<somme>`
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas constate le refus et le message qui nomme la ligne

#### Scenario: Somme sans saut de ligne final
- **GIVEN** une copie du dépôt dont le wrapper Maven finit par la ligne de somme, sans saut de ligne
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `.mvn/wrapper/maven-wrapper.properties` et la ligne

#### Scenario: Espaces après le signe égal
- **GIVEN** l'auto-test du gate, avec `distributionSha256Sum= <somme>` dans le wrapper Maven et `distributionUrl=https\://services.gradle.org/…` dans le wrapper Gradle
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate que les deux wrappers sont acceptés

### Requirement: Le contrôle d'une archive de l'image porte sur le fichier téléchargé avant tout usage
Pour chaque `ARG` d'empreinte du catalogue, le fichier du contrôle `sha256sum -c -` SHALL être une cible de `curl -o` du même `RUN`. Aucune commande qui précède le contrôle, hors `curl` et `rm -f`, SHALL nommer ce fichier, ni son nom de base sans `/` qui le précède. `set +o errexit` SHALL compter comme un désarmement. `check-tools-manifest.py` SHALL échouer sinon, en nommant l'`ARG` et la ligne.

#### Scenario: Archive extraite par son nom relatif avant le contrôle
- **GIVEN** une copie du dépôt où la ligne de contrôle de `NODE_LINUX_SHA256` suit `tar -xJf "${node_archive}"`
- **WHEN** `python scripts/quality/check-tools-manifest.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `NODE_LINUX_SHA256` et la ligne du `tar`

#### Scenario: Arrêt sur erreur désactivé par son nom long
- **GIVEN** une copie du dépôt où le `RUN` qui vérifie `MAVEN_ZIP_SHA256` commence par `set -eux; set +o errexit;`
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il se termine avec le code 1 et nomme `MAVEN_ZIP_SHA256`

#### Scenario: Contrôle d'un autre fichier
- **GIVEN** l'auto-test du gate, avec un `RUN` qui télécharge `/tmp/cs.gz` et contrôle `/tmp/other.gz`
- **WHEN** `python scripts/quality/test_check_tools_manifest.py` est exécuté
- **THEN** le cas constate le refus et le message qui nomme l'`ARG`

#### Scenario: Dockerfile au HEAD
- **WHEN** `python scripts/quality/check-tools-manifest.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0 et les six `ARG` d'empreinte sont reconnus vérifiés

### Requirement: Le numéro de Temurin écrit dans la documentation courante est celui de la baseline
Dans la liste fermée `MAVEN_DOCUMENTS` de `check-toolchain-baseline.py`, tout majeur écrit après Temurin SHALL être celui de la baseline Java du produit, quels que soient la casse, le tiret, `JDK` ou `JRE`, le gras, les backticks ou un retour à la ligne, y compris les majeurs joints au premier (« 21 ou 25 »). Un nombre de date, de durée, de liste numérotée ou de version d'un autre outil SHALL NOT être lu. Le gate SHALL échouer sur un autre majeur et sur un document de la liste absent.

#### Scenario: Temurin d'un autre majeur
- **GIVEN** l'auto-test du gate, avec une copie de `STATUS.md` qui écrit « base Temurin 25 JRE » sous une baseline 21, puis une copie de la politique de toolchain qui écrit `Temurin **25**`
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier, la ligne et le majeur attendu
- **AND** les mêmes copies qui écrivent « Temurin 21 » et `Temurin **21**` sont acceptées

#### Scenario: Autres écritures du majeur
- **GIVEN** l'auto-test du gate, avec « temurin 25 », « Temurin-25 », « Temurin JDK 25 », « Temurin JRE 25 », « Temurin » suivi de 25 entre backticks, et « Temurin » suivi de 25 à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne qui porte le nombre
- **AND** chaque même écriture avec 21 est acceptée

#### Scenario: Second majeur d'une énumération
- **GIVEN** l'auto-test du gate, avec « Temurin 21 ou 25 », « Temurin 21/25 », « Temurin 21 et 25 » et « Temurin 21, 25 »
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé pour le seul majeur 25

#### Scenario: Nombre sans rapport
- **GIVEN** l'auto-test du gate, avec « Temurin 21, 25 octobre 2026 », « Temurin 21 et 12 mois », « Temurin 21, 24.04 », « Temurin 21, Maven 3.9.16 », « Temurin » suivi du numéro de l'élément suivant d'une liste, et un nombre séparé de « Temurin » par une ligne vide
- **WHEN** le même auto-test est exécuté
- **THEN** aucun de ces nombres n'est lu comme un majeur

#### Scenario: Numéro de l'élément suivant d'une liste
- **GIVEN** l'auto-test du gate, avec une ligne qui finit par « Temurin » puis une ligne « 12. élément », « 25. Point suivant » ou « 9) Construire », la même paire dans une citation ou en retrait, et « Temurin 21, » suivi de « 12. élément »
- **WHEN** le même auto-test est exécuté
- **THEN** aucun de ces numéros n'est lu comme un majeur

#### Scenario: Majeur en fin de phrase à la ligne suivante
- **GIVEN** l'auto-test du gate, avec « Une base Temurin » suivi de « 25. » seul sur la ligne suivante
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé, message nommant la ligne qui porte le nombre
- **AND** la même écriture avec 21 est acceptée
- **AND** « 25. » suivi d'un texte sur la même ligne n'est pas lu, car il s'écrit comme un numéro de liste : limite déclarée

#### Scenario: Documentation du dépôt
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: Aucun motif de shell ne désigne une archive vérifiée de l'image
L'instruction `RUN` de `docker/Dockerfile.mcp.release` qui vérifie l'empreinte d'une archive SHALL ne porter aucun motif de shell (`*`, `?`, `[...]`) hors guillemets, avant comme après le contrôle. `check-tools-manifest.py` SHALL échouer sinon, en nommant l'`ARG` et la ligne.

#### Scenario: Archive désignée par un motif
- **GIVEN** l'auto-test du gate, avec le Dockerfile livré où `tar -xJf "${node_archive}"` devient `tar -xJf node-v*.tar.xz`
- **WHEN** `python scripts/quality/test_check_tools_manifest.py` est exécuté
- **THEN** le cas constate le refus, message nommant `NODE_LINUX_SHA256` et le motif

#### Scenario: Motif entre guillemets
- **GIVEN** l'auto-test du gate, avec une instruction qui écrit `'a*b'`, `"$?"` et `[ -d /opt ]`
- **WHEN** le même auto-test est exécuté
- **THEN** l'instruction est acceptée

### Requirement: Les versions de Gradle écrites dans la documentation courante sont celles du wrapper
Dans la liste fermée `MAVEN_DOCUMENTS` de `check-toolchain-baseline.py`, toute version écrite après le mot Gradle, séparée de lui par des espaces, du gras, des backticks ou un retour à la ligne, SHALL être celle du wrapper de `minos-intellij`. La version d'un autre outil SHALL NOT être lue. Le gate SHALL échouer sur une autre version, en nommant le fichier, la ligne et la version attendue.

#### Scenario: Version périmée dans l'état du produit
- **GIVEN** une copie du dépôt où `docs/project/governance/STATUS.md` écrit « Gradle 9.9.3 » alors que le wrapper télécharge 9.9.4
- **WHEN** `python scripts/quality/check-toolchain-baseline.py --root <copie>` est exécuté
- **THEN** le gate se termine avec le code 1 et nomme `STATUS.md`, la ligne, 9.9.3 et 9.9.4

#### Scenario: Autres écritures de la version
- **GIVEN** l'auto-test du gate, avec dans un document de la liste « Gradle **9.9.3** », « Gradle » suivi de 9.9.3 entre backticks, « gradle 9.9.3 », « Gradle 9.9 » sans correctif, puis « Gradle » en fin de ligne suivi de « 9.9.3 » à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la ligne qui porte le numéro
- **AND** chaque même écriture avec la version du wrapper est acceptée

#### Scenario: Version d'un autre outil
- **GIVEN** l'auto-test du gate, avec « Gradle / IntelliJ Platform 2026.1 », « Gradle, Java 21 », « IntelliJ Platform Gradle Plugin 2.6.0 » et « `build.gradle.kts`) et `gson-2.14.0.jar` »
- **WHEN** le même auto-test est exécuté
- **THEN** aucune de ces écritures n'est refusée

#### Scenario: Dépôt après correction
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: La version majeure de Java écrite dans les pages de prérequis est celle de la baseline
Dans la liste fermée des pages qui donnent un prérequis d'installation ou de construction, tout majeur écrit après « JDK » ou « Java », séparé par des espaces, du gras, des backticks ou un retour à la ligne, SHALL être celui de `maven.compiler.release` du POM racine. Un mot précédé d'une lettre, d'un chiffre ou d'un tiret n'est pas lu. `check-toolchain-baseline.py` SHALL échouer sinon, en nommant la page, la ligne et le majeur attendu, et sur une page de la liste absente.

#### Scenario: Majeur périmé
- **GIVEN** l'auto-test du gate, avec une baseline 21 et une page de la liste qui écrit « JDK     24.x uniquement », « Java 24 », « Java **24** », « java 24 », « JDK » suivi de 24 entre backticks, puis « Java » en fin de ligne suivi de 24 à la ligne suivante
- **WHEN** `python scripts/quality/test_check_toolchain_baseline.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la page, la ligne qui porte le nombre et 21
- **AND** chaque même écriture avec 21 est acceptée

#### Scenario: Écriture sans rapport
- **GIVEN** le même auto-test, avec « Java `[21,22)` », « API Java v1 », « JavaScript 24 », « scip-java            0.13.2 », « Java, 24 heures » et « Java 21 ou plus récent »
- **WHEN** l'auto-test est exécuté
- **THEN** aucune de ces écritures n'est refusée

#### Scenario: Page de la liste absente
- **GIVEN** le même auto-test, avec un arbre où une page de la liste manque
- **WHEN** l'auto-test est exécuté
- **THEN** le cas est refusé, message nommant la page

#### Scenario: Dépôt après correction
- **GIVEN** le dépôt, dont `docs/user/installation.md` demande un JDK 21
- **WHEN** `python scripts/quality/check-toolchain-baseline.py` est exécuté
- **THEN** il se termine avec le code 0

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [socle-d-execution](../../../docs/architecture/diagrams/capacites/socle-d-execution.md)
