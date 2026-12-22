# MINOS Toolchain Policy

MINOS intentionally targets narrow, reproducible build toolchains. The repository is not expected to compile on arbitrary newer or older JDK, Maven, Gradle or IntelliJ Platform versions until they have been explicitly qualified.

## Current baselines

### Core / CLI / MCP / storage / providers

- Java: **21**, enforced as `[21,22)` by Maven Enforcer. `maven.compiler.release` of the root `pom.xml` is the reference: `scripts/quality/check-toolchain-baseline.py` fails when the enforcer range, a `java-version:` of a workflow, an `eclipse-temurin` base image, this line, `AGENTS.md` or `openspec/config.yaml` states another version.
- Java support: Temurin **21** (LTS) receives updates until at least **2029-12** ([Adoptium support](https://adoptium.net/support/), read on 2026-11-06). The change of baseline is opened no later than **12 months** before that date. The product stays within what MORPHEUS, which launches MINOS as an MCP STDIO peer, runs: an embedded Java 21 runtime.
- Maven: **3**, from 3.9, enforced as `[3.9,4.0)`; the wrapper pins the exact version.
- Canonical build entry point: the checked-in Maven Wrapper (`mvnw` / `mvnw.cmd`). Current documents do not copy the Maven version it downloads: they refer to `.mvn/wrapper/maven-wrapper.properties`. Rule 14 of `scripts/quality/check-toolchain-baseline.py` refuses, in `STATUS.md`, `ROADMAP.md`, this policy, `docs/developer/quality/code-audit.md`, `docs/user/docker-runtime.md` and `docs/developer/supply-chain.md`, a Maven version that is neither the wrapper's nor the `MAVEN_VERSION` of `docker/Dockerfile.mcp.release`.
- Maven distribution: `.mvn/wrapper/maven-wrapper.properties` stays in `distributionType=only-script` (no `maven-wrapper.jar` is downloaded) and pins the SHA-256 of the distribution (`distributionSha256Sum`), served over https from `repo.maven.apache.org/maven2/`. `mvnw` and `mvnw.cmd` check the archive only when the sum is present: rule 13 of `scripts/quality/check-toolchain-baseline.py` fails when the sum is missing, malformed or doubled, when the URL leaves that host, or when the distribution type changes. Both keys are written at the start of their line with `=` right after them, and their line ends with a newline, as `mvnw` needs to read them; the same rule refuses an indented key, a blank before `=`, a `:` separator and an unterminated last line.
- CI qualification platforms: Ubuntu 24.04 and Windows Server 2022.

Local core development should use the Maven Wrapper so plugin and reactor behavior match CI. A locally installed Maven may be used for diagnostics, but it is not the release authority.

### IntelliJ plugin

- Java: **21**.
- Gradle: **9.9.4**, through the wrapper `minos-intellij/gradlew` (distribution SHA-256 pinned in `gradle/wrapper/gradle-wrapper.properties`, required with an https URL under `services.gradle.org/distributions/` by rule 13 of `scripts/quality/check-toolchain-baseline.py`), locally, in the pull-request CI and in the release workflows (`intellij-plugin-release.yml`, `release-windows.yml`), which build the plugin with `./gradlew` or `gradlew.bat` and install no Gradle of their own. The wrapper is the reference: `scripts/quality/check-toolchain-baseline.py` fails when this line or `AGENTS.md` states another version, and refuses any `gradle-version:` in a workflow, whatever its value. A Dependabot raise of the wrapper therefore stays red until the same pull request moves the policy and `AGENTS.md`: the baseline changes in the open, in one place (9.6.1 until two wrapper raises left the policy and the release workflows, which then installed Gradle explicitly, behind; realigned on 2026-10-12, release built by the wrapper since AUD-DEP-05).
- IntelliJ Platform: **2026.1**.
- IntelliJ Platform Gradle Plugin: version pinned in `minos-intellij/build.gradle.kts`.
- Qualification: Linux plugin build/structure/verifier plus Windows unit/process-ownership tests.

The IntelliJ plugin is deliberately an external MINOS client and must not acquire `com.minos:*` implementation dependencies. Its Java baseline follows IntelliJ Platform, not the product: it stays 21 whatever the product compiles for.

## Upgrade policy

A Java, Maven, Gradle or IntelliJ Platform baseline change is deliberate and must be handled as a compatibility change, not as routine dependency drift.

Before changing the core Java/Maven baseline:

1. verify the full Maven reactor on Linux and Windows;
2. run PostgreSQL-required verification on Linux;
3. run the targeted JaCoCo gates;
4. exercise provider/sandbox qualification paths affected by the runtime change;
5. validate Windows installer and Docker release workflows when their runtime is affected;
6. update developer documentation, CI setup actions, Docker images, installer prerequisites, and runtime diagnostics that state the supported version;
7. land the new baseline on `main` through a pull request whose required checks are all green.

Before changing the IntelliJ Java/Gradle/Platform baseline:

1. run the plugin unit suite on Linux and Windows;
2. run `buildPlugin`, `verifyPluginProjectConfiguration`, `verifyPluginStructure` and `verifyPlugin`;
3. re-run Windows process-ownership/cleanup qualification;
4. verify CLI protocol compatibility and the no-`com.minos:*` dependency boundary;
5. update `intellij-plugin.yml`, release qualification and user/developer documentation in the same change.

## When to upgrade

Review a baseline when at least one of the following becomes true:

- the current runtime is no longer appropriate for supported production environments;
- the end-of-support date written in "Current baselines" is less than 12 months away (a baseline that is already out of support is entered in `docs/architecture/risks/register.md` with a deadline until it is replaced);
- a required dependency or security fix requires a newer baseline;
- a newer runtime/platform provides a capability MINOS intentionally adopts;
- CI images, JetBrains compatibility or distribution tooling can no longer reliably provide the current baseline.

Do not widen accepted version ranges merely because newer versions exist. MINOS should first demonstrate that the complete affected runtime, provider, persistence, MCP, installer, sandbox or IDE surface behaves correctly.

## Dependency automation

Dependabot covers Maven, the `minos-intellij` Gradle build, and GitHub Actions. It also covers the Docker images (`docker` and `docker-compose` ecosystems). Major bumps of `eclipse-temurin` are ignored on purpose (`.github/dependabot.yml`): the JDK major follows this policy, not a proposal of the bot. Automated dependency PRs may propose library/plugin updates, but they must not silently change the Java, Maven, Gradle or IntelliJ Platform compatibility contract. Baseline changes require the qualification above.
