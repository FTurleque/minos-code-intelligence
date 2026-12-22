---
id: GEN-0077
title: "Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur"
domain: general
rules: true
---

# Socle d'exécution : Java 21, Maven par le wrapper, sans framework serveur

## Context

Le socle d'exécution est ce avec quoi MINOS est compilé, livré et lancé : une version de Java, un outil de build, et le choix d'un framework ou de son absence. Il est distinct des langages que MINOS analyse.

Ce socle doit fonctionner sous Windows, Linux et macOS, en local, avec un bon support de Protobuf, un outillage mature, des performances suffisantes pour des services locaux, une maintenance longue et des builds reproductibles.

Trois contraintes pèsent sur la version de Java :

- **Correctifs de sécurité.** Une version sans support long (LTS) n'est plus corrigée six mois après sa sortie, alors que le jar, les images Docker et le runtime de l'installateur Windows en dépendent.
- **Lancement par MORPHEUS.** Cet outil lance MINOS comme serveur MCP, le protocole par lequel un agent IA appelle des outils. Son runtime Java embarqué est en version 21 : un jar compilé pour Java 25 n'y démarre pas.
- **Dispersion.** La version de Java s'écrit dans des dizaines de fichiers (POM, workflows, Dockerfiles, scripts, documentation), qui divergent sans contrôle.

Le plugin IntelliJ dépend d'IntelliJ Platform, qui exécute ses plugins en Java 21 ([ARCH-0027](ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md)).

Une mesure du 2026-11-06 montre que le passage à Java 21 est possible : la seule construction de langage à remplacer est la variable sans nom `_`, tous les tests passent sous le JDK 21, et le jar ombré répond sous un Java 21 réel.

### Critères de décision

1. Le jar démarre sur le runtime du pair MCP qui le lance. Ce critère prime.
2. Le JDK reçoit des correctifs de sécurité assez longtemps pour qualifier la baseline suivante.
3. Une seule version est écrite partout, et un gate le vérifie.
4. Le cœur ne porte aucune dépendance dont il n'a pas besoin.

### Alternatives

Pour la version de Java :

| Critère | Java 21 (LTS) | Java 25 (LTS) | Chaque version semestrielle |
|---|---|---|---|
| Démarre sur le runtime de MORPHEUS | oui | non | non |
| Support | Temurin jusqu'en décembre 2029 au moins | plus long que Java 21 | six mois |
| Qualification Linux, Windows, Docker et installateur | à chaque changement de LTS | à chaque changement de LTS | incompatible avec le rythme de qualification |
| Plugin IntelliJ | même baseline | deux baselines | deux baselines |

Autres options écartées :

- **Un framework serveur dans le cœur** (ADR 0004) : temps de démarrage, dépendances, configuration et abstractions réseau inutiles, couplage prématuré.
- **Une plage de deux versions dans Maven Enforcer** (ADR 0059) : un livrable construit sur une autre version resterait possible, ce que la politique de toolchain refuse.
- **Reporter le contrôle de la baseline** (ADR 0059) : les fichiers qui écrivent la version divergent.

Maven 3.9.x est retenu pour sa stabilité, son support des projets Java et de la CI, et parce que l'auteur le maîtrise. Une migration vers Maven 4 reste possible quand elle apportera un bénéfice réel.

## Decision

**Statut : acceptée (2026-11-06).** Origine : décision du propriétaire du 2026-11-06, après une compilation et une exécution mesurées sous Java 21.

Java 21 est la version avec support long que le pair MCP sait exécuter, et une seule baseline couvre alors le produit et le plugin.

1. **Java 21 pour le produit.** Le noyau, la CLI, le MCP, le stockage et les providers sont compilés pour Java 21 (`maven.compiler.release`), et Maven Enforcer exige `[21,22)`. Les images Docker partent d'`eclipse-temurin:21`, avec tag et digest. Le JDK 21 produit le runtime de l'installateur Windows.
2. **Une source de vérité gardée.** `maven.compiler.release` du POM racine fait foi. `scripts/quality/check-toolchain-baseline.py` échoue quand l'enforcer, un `java-version:` de workflow, une image `eclipse-temurin`, `docs/developer/TOOLCHAIN_POLICY.md`, `AGENTS.md` ou `openspec/config.yaml` énonce une autre version.
3. **Plugin IntelliJ en Java 21.** Sa baseline suit IntelliJ Platform, pas le produit. Tant que le produit est en Java 21, ses étapes de workflow sont des étapes du produit. Si le produit change de version, elles forment une liste fermée du gate ; Java 21 ailleurs, ou toute troisième version, est refusé. Le plugin reste un client externe du protocole CLI.
4. **Fin de support suivie.** La politique de toolchain écrit la date de fin de support de la baseline et ouvre le changement suivant au plus tard douze mois avant. Une baseline hors support figure au registre des risques tant qu'elle n'est pas remplacée.
5. **Majeur du JDK hors propositions automatiques.** La règle `ignore` de Dependabot sur les montées majeures d'`eclipse-temurin` est gardée : le majeur du JDK suit cette politique.
6. **Maven par le wrapper.** Le build utilise Apache Maven 3.9.x par le Maven Wrapper versionné (`mvnw`, `mvnw.cmd`), point d'entrée canonique du build.
7. **Aucun framework serveur dans le cœur.** Le domaine et les services ne dépendent d'aucun framework serveur (Spring, Quarkus, Micronaut).
   - La CLI, le MCP et l'API restent des adaptateurs périphériques. Une couche réseau future peut choisir son framework, sans qu'il pénètre le domaine.
   - Les objets de transport (DTO) et les objets du domaine ne dépendent pas du framework d'exposition.
   - Les adaptateurs d'indexeurs externes sont isolés du domaine, et les outils externes restent exécutables comme processus séparés quand c'est nécessaire.

Périmètre : tous les modules du reactor Maven, les workflows, les images Docker, l'installateur Windows, et la version Java de `minos-intellij`. Hors périmètre : la version de Gradle et les verrous de dépendances du plugin, qui relèvent de la [politique de toolchain](../../developer/TOOLCHAIN_POLICY.md) ; les langages analysés ([ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md)).

### Architecture et migration

```mermaid
flowchart LR
    pom["maven.compiler.release du POM racine"] --> gate["check-toolchain-baseline.py"]
    gate --> enforcer["Maven Enforcer"]
    gate --> workflows["java-version des workflows"]
    gate --> images["images eclipse-temurin"]
    gate --> documents["TOOLCHAIN_POLICY.md, AGENTS.md, openspec/config.yaml"]
    pom --> jar["jar livré"]
    jar --> morpheus["lancé par MORPHEUS, Java 21"]
    jar --> docker["images Docker"]
    jar --> installateur["installateur Windows"]
```

Un changement de baseline tient dans une seule PR : modifier `maven.compiler.release`, puis corriger chaque fichier que le gate nomme. Il ne touche aucune donnée persistée.

## Do's and Don'ts

### Do

- Changer la version Java par `maven.compiler.release` du POM racine, puis aligner dans la même PR chaque fichier que nomme le gate.
- Construire avec `mvnw` ou `mvnw.cmd`.
- Nommer `ignored` toute exception volontairement ignorée : la variable sans nom `_` n'existe qu'à partir de Java 22.
- Relire la date de fin de support contre la page de l'éditeur.

### Don't

- Ne pas ajouter Spring, Quarkus ou Micronaut à un POM du dépôt.
- Ne pas élargir la plage de l'enforcer au-delà d'une version majeure.
- Ne pas employer une construction de langage ou une API postérieure à Java 21.
- Ne pas retirer la règle `ignore` des majeurs d'`eclipse-temurin` dans `.github/dependabot.yml`.

## Consequences

### Positive

- Le jar s'exécute sur le runtime Java 21 du pair MCP qui le lance.
- Une montée de baseline est un changement d'une ligne, puis un gate rouge nomme chaque fichier à corriger.
- L'installateur Windows et les images Docker embarquent leur runtime et ne demandent rien à l'utilisateur ([ARCH-0069](ARCH-0069-backends-mcp-natif-et-docker.md)).
- Le cœur démarre vite et se teste sans configuration de framework.
- Une seule baseline Java couvre le produit et le plugin.

### Negative

- Une installation par jar exige un JDK 21.
- Le produit n'emploie ni les constructions de langage ni les API de Java 22 à 25.
- Le support de Temurin 21 s'achève avant celui de Temurin 25, donc le changement de baseline suivant arrive plus tôt.

### Risks

- Le gate ne prouve ni la date écrite dans la politique, ni la qualification du JDK. Celle-ci repose sur les jobs `Verify` et sur les workflows d'image et d'installateur.
- L'indexation réelle par les providers et le bac à sable dépendent du JDK d'exécution. La décision ne les requalifie pas sous Java 21.

### Réversibilité

Changer de version de Java coûte une PR et une requalification sous Linux, Windows, Docker et l'installateur, sans donnée à restaurer. Revenir à Java 25 empêcherait MORPHEUS de lancer le jar tant que son runtime reste en version 21. Introduire un framework serveur dans le cœur serait bien plus coûteux à défaire, parce que ses types entreraient dans le domaine. Un ADR qui remplace celui-ci est nécessaire.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-toolchain-baseline.py` et son auto-test `scripts/quality/test_check_toolchain_baseline.py` (job `invariants`), où `N` est `maven.compiler.release` :
  - règle 4 : l'enforcer exige exactement `[N,N+1)` ;
  - règle 5 : chaque `java-version:` de workflow vaut `N`, hors liste fermée des étapes du plugin quand `N` n'est pas 21 ;
  - règle 6 : chaque `FROM eclipse-temurin:` a le majeur `N` ;
  - règle 7 : `TOOLCHAIN_POLICY.md` énonce `N` et la date de fin de support, `AGENTS.md` et `openspec/config.yaml` énoncent `N` ;
  - règle 13 : les wrappers Maven et Gradle portent une empreinte SHA-256 et une adresse `https` sous l'hôte attendu, et le wrapper Maven reste en `distributionType=only-script` ;
  - règle 14 : une version de Maven écrite dans un document de la liste `MAVEN_DOCUMENTS` est celle du wrapper ou celle de l'image ;
  - règle 15 : un majeur de Temurin écrit dans ces mêmes documents vaut `N`.
- Compilation : `maven.compiler.release` à 21 refuse toute construction de langage ou API postérieure.
- Maven Enforcer (`pom.xml`) : `requireJavaVersion` `[21,22)` et `requireMavenVersion` `[3.9,4.0)`.
- `GEN-0077-socle-d-execution-java-21-et-maven.rules.ts`, lancée par `archgate check`, hors CI :
  - `enforcer-matches-java-release`, `workflow-java-steps-match-release`, `temurin-images-match-release` et `documents-state-java-release` sont les seconds exécutants des règles 4 à 7 ;
  - `no-server-framework-in-poms` refuse un `groupId` Spring, Quarkus ou Micronaut dans un `pom.xml`. Aucun gate Python ne fait ce contrôle.

### Manual Enforcement

- La version de Maven que télécharge le wrapper respecte le point 6 : le gate vérifie son empreinte, pas sa version.
- La règle `ignore` des majeurs d'`eclipse-temurin` est présente dans `.github/dependabot.yml`.
- Aucun framework serveur n'entre dans le domaine ou les services, et les adaptateurs d'indexeurs restent isolés du domaine.

### Suivi après déploiement

| Indicateur | Seuil de réexamen | Échéance | Responsable | Action |
|---|---|---|---|---|
| Fin de support de Temurin 21, au plus tôt décembre 2029 | douze mois avant | décembre 2028 | propriétaire | ouvrir le changement de baseline suivant |
| Version du runtime Java de MORPHEUS | différente de 21 | non datée | propriétaire | réexaminer la version Java du produit |
| Bénéfice d'une migration vers Maven 4 | un bénéfice réel est établi | non datée | propriétaire | réviser le point 6 |

### Écarts constatés

- **Point 6, à trancher par le propriétaire** (relevé le 2026-10-23, toujours ouvert au 2026-12-22). La décision retient Maven 3.9.x, comme `docs/developer/TOOLCHAIN_POLICY.md:11`. Le wrapper télécharge Maven 3.10.3 (`.mvn/wrapper/maven-wrapper.properties:3`), que l'enforcer accepte (`pom.xml:208`), et `AGENTS.md:15` écrit « Maven 3.9+ ».

## References

- Changement OpenSpec : `aligner-java-21`.
- Vues arc42 : capacité [socle d'exécution](../diagrams/capacites/socle-d-execution.md).
- Politique : [`TOOLCHAIN_POLICY.md`](../../developer/TOOLCHAIN_POLICY.md) ; support de Temurin : [Adoptium](https://adoptium.net/support/), lu le 2026-11-06.
- Audit : [`findings.md`](../../project/audits/archive/2026-10-10/findings.md) (AUD-DEP-01) ; étude initiale : [`VALIDATION_C0.md`](../../project/history/c0/VALIDATION_C0.md).
- Mesures datées et détail des règles du gate : [fiche GEN-0077](../../project/history/adr/mise-en-oeuvre/GEN-0077.md).
- Décisions liées : [ARCH-0057](ARCH-0057-finaliser-les-frontieres-hexagonales.md) (aucun framework serveur dans les frontières hexagonales), [ADR 0004](../../project/history/adr/0004-stack-java-maven-core-sans-framework.md) et [ADR 0059](../../project/history/adr/0059-migrer-le-socle-vers-java-25-lts.md) (Maven, cœur sans framework et gate de baseline, archivées).
- Remplace : [GEN-0067](../../project/history/adr/GEN-0067-socle-d-execution-java-25-et-maven.md) (Java 25).
