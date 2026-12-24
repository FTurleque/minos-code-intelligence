---
name: minos-dependency-update
description: Traiter une montée de dépendance ou d'image MINOS (PR Dependabot ou manuelle) — Maven, Gradle du plugin, GitHub Actions, images Docker, SLF4J — sans changer la baseline Java/Maven/Gradle/IntelliJ, avec les vérifications supply-chain et de convergence. À utiliser quand une PR build(deps) arrive, quand l'utilisateur demande « mets à jour X », ou pour évaluer une alerte OSV/Dependency-Check.
---

# Montée de dépendance

Dependabot couvre Maven (`/`), le build Gradle du plugin (`/minos-intellij`), GitHub Actions et les images Docker (deux écosystèmes : `docker` et `docker-compose`). Il ne doit **jamais** changer en silence la baseline : Java 21, Maven `[3.9,4.0)`, Gradle du wrapper (`minos-intellij/gradle/wrapper/gradle-wrapper.properties`) / IntelliJ Platform 2026.1 pour le plugin (`docs/developer/TOOLCHAIN_POLICY.md`). Une montée de baseline est une décision, à qualifier sur Linux et Windows.

## Tri d'une PR de dépendance
1. Lire le diff : une seule dépendance ? un groupe ? le tag **et** le digest d'une image bougent-ils ensemble ?
2. **Maven** : la version est gérée dans `dependencyManagement` ou une propriété de `pom.xml` (`slf4j.version`, `junit.version`, `jacoco.version`, `jgit.version`…) ; une version déclarée en dur dans un sous-module est une divergence à corriger. Lire les notes de version pour un changement de comportement (JGit, SDK MCP, pilote PostgreSQL).
3. **GitHub Actions** : épinglées par SHA de commit avec la version en commentaire ; `python scripts/quality/check-workflow-pins.py` doit passer.
4. **Images** : `image:tag@sha256:digest`, une seule source par image gérée ; `python scripts/quality/check-image-pins.py`. pgvector : seuls les tags de même suffixe (`-pg17`).
   **Image Temurin** : relever `UBUNTU_APT_SNAPSHOT` de `docker/Dockerfile.mcp.release` dans la même PR, à une date au moins égale à celle de l'image (un instantané plus ancien fait échouer l'installation apt), et déplacer avec lui la date figée par `M29DockerAdministrationContractTest.java` et par `docs/user/docker-runtime.md`. Aucun gate ne compare les deux dates : la date de l'image ne se lit pas hors ligne.
5. **Wrappers Maven et Gradle** : `.mvn/wrapper/maven-wrapper.properties` et `minos-intellij/gradle/wrapper/gradle-wrapper.properties` portent chacun la somme SHA-256 de leur distribution. Une montée relève `distributionUrl` et `distributionSha256Sum` ensemble (somme lue dans le fichier publié par Apache ou Gradle pour l'archive exacte), ne retire jamais la somme et garde `distributionType=only-script` pour Maven : la règle 13 de `check-toolchain-baseline.py` refuse sinon. `mvnw.cmd`, `minos.cmd` et `gradlew.bat` restent `i/lf` dans l'index (CRLF à l'extraction) : une PR qui les enregistre en CRLF se corrige par `git add --renormalize -- <fichier>`, et `check-posix-script-eol.py` refuse tout fichier à fin de ligne épinglée enregistré avec des retours chariot. La documentation courante ne recopie pas la version de Maven du wrapper : elle renvoie à `.mvn/wrapper/maven-wrapper.properties` (règle 14 de `check-toolchain-baseline.py`).
   **Dépendances du plugin** (AUD-DEP-04) : verrous `minos-intellij/gradle.lockfile` et `buildscript-gradle.lockfile`, sommes `minos-intellij/gradle/verification-metadata.xml`. Une montée régénère les deux dans la même PR (procédure « Montée d'une dépendance du plugin » de `docs/developer/supply-chain.md`) ; une PR Dependabot reste rouge tant que ce n'est pas fait (`check-toolchain-baseline.py`, build strict). Une somme qui change **sans** changement de version est un signal d'alerte, pas une formalité.
6. Convergence : `./mvnw -B -ntp dependency:tree -pl <module> -am` ; une seule version de `slf4j-api` dans le JAR ombré (2.0.x).

## Vérifications
`./mvnw -B -ntp -pl <modules> -am verify` ; gates (série complète avant le push) ; `ShadedJar*IT` si le JAR ombré change ; plugin : `IntelliJ plugin (gate)` ; sécurité : check OSV de la PR (`osv-scan`) et, à la demande, Dependency-Check (`code-audit.yml`, manuel).

## Décider
- Montée de correctif/sécurité sans changement d'API : fusionner après CI verte.
- Majeure ou comportement modifié : l'écrire dans la PR (ce qui change, ce qui a été testé), demander l'accord.
- Alerte sans correctif amont : consigner (justification, échéance) plutôt que supprimer l'alerte.
- Ne pas élargir une plage de versions parce qu'une plus récente existe.

Fusion : skill `minos-pr-flow` (une PR à la fois, branche à jour).
