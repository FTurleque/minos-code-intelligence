#!/usr/bin/env python3
"""Fail when a toolchain baseline (Gradle of the plugin, Java of the product) is written with two versions.

docs/developer/TOOLCHAIN_POLICY.md says a baseline change is deliberate. The Gradle wrapper of `minos-intellij` is
what the pull-request CI builds the plugin with, and Dependabot raises it; the policy and AGENTS.md write
the version again. The release workflows used to install Gradle explicitly (`gradle-version:`): two raises
of the wrapper (9.6.1 to 9.8.0, then 9.8.1) left the policy and those workflows on 9.6.1, and a release
was built with a version the pull-request CI no longer qualified.

The wrapper is the reference. Rules:

1. `minos-intellij/gradle/wrapper/gradle-wrapper.properties` names one Gradle distribution version.
2. `docs/developer/TOOLCHAIN_POLICY.md` states that version (`Gradle: **X**`), and so does `AGENTS.md`
   (`Gradle **X**`). In the closed list MAVEN_DOCUMENTS, every version written after the word Gradle (`X.Y` or
   `X.Y.Z`, any case, behind blanks, bold or code marks and at most one line break) is that version too. A version
   behind another separator (a word, a parenthesis, punctuation: `Gradle (X.Y.Z today)`) is not read.
3. No workflow holds a `gradle-version:`, whatever its value: the release builds the plugin with the
   wrapper (`./gradlew` or `gradlew.bat` in `minos-intellij`), like the pull-request CI, so it has no
   version of its own to drift. `gradle/actions/setup-gradle` may stay for its cache, without it.

A raise of the wrapper therefore fails this gate until the policy and AGENTS.md follow: the change of
baseline is made in one pull request, in the open. What this gate does not prove: that the version is
qualified on Linux and Windows (the plugin jobs do), that a workflow which builds the plugin calls the
wrapper rather than a `gradle` found on the runner, nor that a version written outside the list, or in a form
rule 2 does not read, is current.

The Java baseline of the product follows the same model. `maven.compiler.release` of the root POM is the
reference `N`. Rules:

4. Maven Enforcer requires exactly `[N,N+1)`: a wider range would let a deliverable be built on another JDK.
5. Every `java-version:` of a workflow is `N`. The steps of the IntelliJ plugin stay in Java 21 (its baseline
   follows IntelliJ Platform, not the product): when `N` is not 21 they are a closed list of (workflow, job)
   with the number of Java 21 steps each may hold, and Java 21 anywhere else, or any third version, is refused.
   When `N` is 21 the plugin steps are product steps and the list has nothing to keep. No workflow installs a
   previous baseline: an upgrade qualification whose candidate A is built for another Java fails fail-closed.
6. Every `FROM eclipse-temurin:` of a Dockerfile of the repository has the major `N`.
7. `docs/developer/TOOLCHAIN_POLICY.md` states `Java: **N**, enforced as `[N,N+1)`` and dates the end of support of
   that JDK (`Java support: ... **N** ... until [at least] **YYYY-MM**`); `AGENTS.md` and
   `openspec/config.yaml` state `N` for the product.

What these rules do not prove: that the date written in the policy is the vendor's, that scripts with their
own version guard follow (they fail by themselves on the first run), nor that Java `N` is qualified (the
`Verify` jobs, the image and the installer workflows do).

The dependencies of the IntelliJ plugin are locked (AUD-DEP-04). Rules:

8. `minos-intellij/gradle.lockfile` (what the plugin ships, compiles against and tests with) and
   `minos-intellij/buildscript-gradle.lockfile` (the Gradle plugins of its build) exist.
9. `minos-intellij/build.gradle.kts` activates locking in strict mode for the build script and for the project, and
   never through `lockAllConfigurations()` (it would lock IDE distributions that differ by system and release).
10. `gradle.lockfile` names no IDE distribution (`idea:*`, `com.jetbrains.intellij.*`): MINOS does not ship it.
11. Every dependency declared with a version in `build.gradle.kts` (`implementation("g:a:v")`, ...) is locked at that
    version: a lock overrides a declaration silently, so a raise that forgot `--write-locks` would ship the old one.
    The Gradle plugins follow the same rule (AUD-DEP-19). Every statement of a `plugins` block of `build.gradle.kts` and
    `settings.gradle.kts` is either a core plugin without a version or `id("...")` / `kotlin("...")` with a literal
    version, and its marker `<id>:<id>.gradle.plugin` is locked at that version in `buildscript-gradle.lockfile`. Any
    other statement (catalogue alias, variable, third-party plugin without a version) fails: it would go unchecked.
    Every `group:name:version` of `buildscript-gradle.lockfile` has at least one SHA-256 sum in
    `gradle/verification-metadata.xml`, on any artifact: a bom or a plugin marker has no jar, only its pom.
12. `minos-intellij/gradle/verification-metadata.xml` exists, verifies metadata, records SHA-256 sums, and trusts
    nothing but the closed list TRUSTED_IDE_GROUPS: the components of an IntelliJ distribution, versioned by the IDE
    build selected at run time (option C of the change). Any other `<trust>` is refused.

What these rules do not prove: that the lock matches what Gradle resolves (the strict build of the plugin jobs fails
on a dependency outside the lock), that the sums cover what each system resolves (the plugin jobs fail on a missing
or wrong sum), nor that a locked version is free of known vulnerabilities (osv-scan reads it). Rule 11 compares a Gradle
plugin by its marker alone: the module that implements it has a name the plugin id does not give. It reads neither the
`classpath("g:a:v")` dependencies of the `buildscript` block nor a plugin applied outside a `plugins` block, and it does
not refuse a sum that no lock uses any more: that one is found by reading the diff of a raise.

The build wrappers download a distribution and run it. `mvnw`, `mvnw.cmd` and the Gradle wrapper check its SHA-256
only when `distributionSha256Sum` is present: a raise that drops or breaks the line would run the archive unverified.
Rule:

13. `.mvn/wrapper/maven-wrapper.properties` and `minos-intellij/gradle/wrapper/gradle-wrapper.properties` each hold
    exactly one `distributionSha256Sum` of 64 lowercase hexadecimal characters and exactly one `distributionUrl` served
    over https under the expected host (`https://repo.maven.apache.org/maven2/`, `https://services.gradle.org/
    distributions/`; the `\\:` escape of the properties format is read as `:`). The Maven wrapper keeps
    `distributionType=only-script`: no `maven-wrapper.jar` is downloaded, so no `wrapperSha256Sum` is needed. A
    missing file fails.
    In the Maven wrapper, every line that carries `distributionUrl` or `distributionSha256Sum` starts with that key
    followed at once by `=`. The reference is the parser of `mvnw` (`while IFS="=" read -r key value`), which reads an
    indented key, `key =value` or `key:value` as another key: without a sum it downloads unchecked, without a URL it
    stops. The failure names the file and the line; blanks after the `=` are accepted (`mvnw` trims the value). A last
    line that carries one of these keys ends with a newline: the `read` loop of `mvnw` skips an unterminated line. The
    Gradle wrapper keeps the tolerant reading (blanks, `=` or `:`, the `\\:` escape); a key with neither `=` nor `:`
    is not counted.

What this rule does not prove: that the sum is the one of the published archive (a wrong but well-formed sum fails
the first download, in the first `Verify` or plugin job), that `mvnw` reads a file whose lines end in a lone carriage
return, nor anything about `gradle-wrapper.jar` (setup-gradle validates it in the plugin jobs) or about
`MVNW_REPOURL`, which changes the URL at run time but not the sum checked.

The wrapper and the image each name one Maven version; a current document that copies a Maven version falls behind
at the next raise unless it names one of these two. Rule:

14. In the closed list MAVEN_DOCUMENTS (status, roadmap, toolchain policy, code audit method, Docker runtime page,
    supply chain page), every Maven version written (`Maven X.Y.Z`, `apache-maven-X.Y.Z`, or `X.Y.Z` after `wrapper`
    on the same line) is the version of `.mvn/wrapper/maven-wrapper.properties` or the `ARG MAVEN_VERSION` of
    `docker/Dockerfile.mcp.release`. A missing document or reference fails. The documents refer to the properties
    file rather than copy the wrapper's version, so a raise of the wrapper breaks nothing until a stale copy returns.

What this rule does not prove: that prose outside the list, or a version written in another form, is current. Dated
records (audits, history, archived ADRs) are deliberately outside the list.

The images are built on the Java baseline (rule 6); a current document that names their Temurin major in prose is not
a Dockerfile, and a stale `Temurin 25` stayed in the status and the roadmap under a baseline 21 (AUD-QUA-16). Rule:

15. In the same closed list MAVEN_DOCUMENTS, every Temurin major written is the `maven.compiler.release` of the root
    POM. The major is the number that follows the word Temurin, whatever the case: `Temurin N`, `Temurin-N`,
    `eclipse-temurin:N`, with `JDK` or `JRE` in between, in bold or between backticks, on the same line or the next one.
    The numbers joined to it by `,`, `/`, `ou`, `et`, `or` or `and` are majors too (`Temurin 21 ou N`). A date, a
    duration, a percentage, a number of bits, the number of the next item of a numbered list and, after the first major,
    a number with decimals are not. A missing document fails; the failure names the line of the number (AUD-QUA-21,
    AUD-QUA-24).

What this rule does not prove: that prose outside the list is current. The list is closed on purpose: adding a document
is a change of MAVEN_DOCUMENTS, and the dated records stay out. Nor does the rule read a major written before the word
Temurin or without it (`Java N`, `JDK N (Temurin)`), behind another separator (a parenthesis, a table cell, a range
`21-N`, `21 -> N`) or another word than JDK and JRE (`Temurin LTS N`), or as the second version of a list when it
carries its patch level (`21.0.1 ou N.0.1`), or at the start of a line where it ends a sentence that another one follows
(`N. Then`): that reads like the number of a list item. A bare count joined to the major (`Temurin 21 et 12 images`)
and the number of a list item that is empty or in bold are refused as a major: reword them.

The pages that tell a user or a developer which JDK to install name it without the word Temurin: the installation page
asked for a JDK 24 above a build that accepts only 21 (AUD-DOC-06). Rule:

16. In the closed list JAVA_DOCUMENTS (the pages that give a prerequisite), every number of one or two digits written after
    the word JDK or Java, whatever the case, is the `maven.compiler.release` of the root POM. Blanks, bold or code marks
    and at most one line break may stand between them. A word that follows a letter, a digit or a hyphen (`scip-java`,
    `openjdk`) is not read, nor is the number of a date, a duration or the next item of a numbered list. A page may write
    no major at all. A missing page fails; the failure names the line of the number.

What this rule does not prove: that a page outside the list is current. The rule does not read a major behind another
separator (`Java (N)`, `Java [N,N+1)`, `java-N`, a table cell) or another word (`JRE N`, or `JDK Temurin N`, which rule 15
reads in its own list), only the first major of an enumeration (`Java 21 ou N`), nor a major at the start of a line where it ends a
sentence that another one follows, as in rule 15. A count (`Java 3 modules`) is refused as a major: reword it. The rule
does not tell the JDK of the product from the one of an analysed project or of the IntelliJ plugin: another major written
for one of these is refused, to be decided then.

Self-test: scripts/quality/test_check_toolchain_baseline.py.
"""
from __future__ import annotations

import re
import sys
from collections.abc import Iterator
from pathlib import Path
from xml.etree import ElementTree

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - après l'ajout du dossier du script au chemin

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
WRAPPER = "minos-intellij/gradle/wrapper/gradle-wrapper.properties"
POLICY = "docs/developer/TOOLCHAIN_POLICY.md"
AGENTS = "AGENTS.md"
WORKFLOWS = ".github/workflows"

DISTRIBUTION = re.compile(r"^distributionUrl=.*/gradle-(?P<version>\d+(?:\.\d+)*)-(?:bin|all)\.zip\s*$", re.MULTILINE)
POLICY_VERSION = re.compile(r"Gradle: \*\*(?P<version>[^*]+)\*\*")
AGENTS_VERSION = re.compile(r"Gradle \*\*(?P<version>[^*]+)\*\*")
# Any `gradle-version:` key of a workflow (quoted key, empty value or expression included); a comment is not one.
WORKFLOW_VERSION = re.compile(r"^\s*(?:-\s+)?['\"]?gradle-version['\"]?\s*:(?P<value>.*)$")

POM = "pom.xml"
OPENSPEC_CONFIG = "openspec/config.yaml"
RELEASE = re.compile(r"<maven\.compiler\.release>(?P<version>[^<]*)</maven\.compiler\.release>")
ENFORCED = re.compile(r"<requireJavaVersion>\s*<version>(?P<range>[^<]*)</version>")
JOB = re.compile(r"^  (?P<job>[A-Za-z0-9_-]+):\s*(?:#.*)?$")
JAVA_STEP = re.compile(r"^\s*java-version:\s*['\"]?(?P<version>[^'\"\s#]+)['\"]?\s*(?:#.*)?$")
TEMURIN = re.compile(r"^\s*FROM\s+(?:--platform=\S+\s+)?eclipse-temurin:(?P<major>\d+)")
POLICY_JAVA = re.compile(r"- Java: \*\*(?P<version>\d+)\*\*, enforced as `(?P<range>\[[^`]*\))`")
POLICY_SUPPORT = re.compile(r"Java support: [^\n]*?\*\*(?P<version>\d+)\*\*[^\n]*?until (?:at least )?"
                            r"\*\*(?P<date>\d{4}-\d{2}(?:-\d{2})?)\*\*")
AGENTS_JAVA = re.compile(r"providers \| Java \*\*(?P<version>\d+)\*\*")
CONFIG_JAVA = re.compile(r"providers : Java (?P<version>\d+)\b")

# The IntelliJ plugin is an external client built for IntelliJ Platform: Java 21, whatever the product compiles
# for. (workflow, job) -> number of `java-version: '21'` steps that job holds. Adding a plugin job is a line here.
PLUGIN_JAVA = "21"
PLUGIN_JAVA_STEPS = {
    ("code-audit.yml", "intellij-plugin"): 1,
    ("intellij-plugin-release.yml", "build"): 1,
    ("intellij-plugin.yml", "plugin"): 1,
    ("intellij-plugin.yml", "windows-ownership"): 1,
    ("release-windows.yml", "build"): 1,
}
SKIPPED_DIRECTORIES = frozenset({".git", "target", "build", "node_modules", ".gradle", ".idea"})


def read(root: Path, relative: str) -> str | None:
    path = root / relative
    return path.read_text(encoding="utf-8") if path.is_file() else None


def stated_versions(text: str, pattern: re.Pattern[str]) -> list[str]:
    return [match.group("version").strip() for match in pattern.finditer(text)]


def stated_in_document(root: Path, relative: str, pattern: re.Pattern[str],
                       not_stated: str) -> tuple[list[str], list[str]]:
    """(failures, versions stated) for a document that must exist and state at least one version; ``not_stated`` follows
    the path in the failure of a document that states none."""
    text = read(root, relative)
    if text is None:
        return [f"{relative} is missing"], []
    stated = stated_versions(text, pattern)
    return ([] if stated else [f"{relative} {not_stated}"]), stated


def check_gradle(root: Path) -> tuple[list[str], str, int]:
    """(failures, wrapper version, number of places compared with it)."""
    failures: list[str] = []
    wrapper = read(root, WRAPPER)
    if wrapper is None:
        return [f"{WRAPPER} is missing: the Gradle baseline has no reference"], "", 0
    distributions = stated_versions(wrapper, DISTRIBUTION)
    if len(distributions) != 1:
        return [f"{WRAPPER} must name exactly one Gradle distribution, found {len(distributions)}"], "", 0
    version = distributions[0]
    compared = 0
    for relative, pattern, form in ((POLICY, POLICY_VERSION, "Gradle: **X**"), (AGENTS, AGENTS_VERSION, "Gradle **X**")):
        unstated, stated = stated_in_document(root, relative, pattern,
                                              f"does not state the Gradle baseline (expected `{form}`)")
        compared += len(stated)
        failures.extend(unstated)
        failures.extend(f"{relative} states Gradle {other}, the wrapper is {version}"
                        for other in stated if other != version)
    failures.extend(workflow_gradle_versions(root))
    return failures, version, compared


def workflow_gradle_versions(root: Path) -> list[str]:
    """Rule 3: a `gradle-version:` is refused whatever its value; it is no place in agreement with the wrapper."""
    failures: list[str] = []
    workflows = root / WORKFLOWS
    for workflow in sorted(workflows.glob("*.y*ml")) if workflows.is_dir() else []:
        for number, line in enumerate(workflow.read_text(encoding="utf-8").splitlines(), start=1):
            match = WORKFLOW_VERSION.match(line)
            if not match:
                continue
            stated = re.split(r"\s#", match.group("value"), maxsplit=1)[0].strip().strip("'\"") or "(empty)"
            failures.append(f"{WORKFLOWS}/{workflow.name}:{number} installs Gradle {stated} through `gradle-version:`: "
                            f"build the plugin with the wrapper (`./gradlew` or `gradlew.bat` in minos-intellij) "
                            f"and remove `gradle-version:`")
    return failures


def java_steps_failures(root: Path, version: str) -> tuple[list[str], int]:
    """Rule 5: every `java-version:` is the product baseline, except the closed list of plugin steps."""
    failures: list[str] = []
    compared = 0
    workflows = root / WORKFLOWS
    for workflow in sorted(workflows.glob("*.y*ml")) if workflows.is_dir() else []:
        job = ""
        plugin_steps: dict[str, int] = {}
        for number, line in enumerate(workflow.read_text(encoding="utf-8").splitlines(), start=1):
            declared = JOB.match(line)
            if declared:
                job = declared.group("job")
                continue
            step = JAVA_STEP.match(line)
            if not step:
                continue
            compared += 1
            stated = step.group("version")
            if stated == PLUGIN_JAVA != version and (workflow.name, job) in PLUGIN_JAVA_STEPS:
                plugin_steps[job] = plugin_steps.get(job, 0) + 1
            elif stated != version:
                failures.append(f"{WORKFLOWS}/{workflow.name}:{number} installs Java {stated}, the POM compiles for {version}")
        for job, count in plugin_steps.items():
            allowed = PLUGIN_JAVA_STEPS[(workflow.name, job)]
            if count > allowed:
                failures.append(f"{WORKFLOWS}/{workflow.name} job `{job}` installs Java {PLUGIN_JAVA} in {count} steps, "
                                f"the closed list of plugin steps allows {allowed}")
    return failures, compared


def java_images_failures(root: Path, version: str) -> tuple[list[str], int]:
    """Rule 6: every eclipse-temurin base image has the major of the product baseline."""
    failures: list[str] = []
    compared = 0
    for dockerfile in gate_cli.repository_files(root, SKIPPED_DIRECTORIES):
        if not dockerfile.name.startswith("Dockerfile"):
            continue
        relative = dockerfile.relative_to(root).as_posix()
        for number, line in enumerate(dockerfile.read_text(encoding="utf-8", errors="replace").splitlines(), start=1):
            image = TEMURIN.match(line)
            if not image:
                continue
            compared += 1
            if image.group("major") != version:
                failures.append(f"{relative}:{number} is built on eclipse-temurin {image.group('major')}, "
                                f"the POM compiles for {version}")
    return failures, compared


def java_documents_failures(root: Path, version: str, expected_range: str) -> tuple[list[str], int]:
    """Rule 7: the policy states and dates the baseline; AGENTS.md and the OpenSpec configuration state it."""
    failures: list[str] = []
    compared = 0
    policy = read(root, POLICY)
    if policy is None:
        failures.append(f"{POLICY} is missing")
    else:
        stated = list(POLICY_JAVA.finditer(policy))
        if not stated:
            failures.append(f"{POLICY} does not state the Java baseline of the product")
        for match in stated:
            compared += 1
            if match.group("version") != version or match.group("range") != expected_range:
                failures.append(f"{POLICY} states Java {match.group('version')} enforced as {match.group('range')}, "
                                f"the POM compiles for {version}")
        supported = list(POLICY_SUPPORT.finditer(policy))
        if not supported:
            failures.append(f"{POLICY} does not date the end of support of the Java baseline "
                            f"(expected `Java support: ... **{version}** ... until [at least] **YYYY-MM**`)")
        for match in supported:
            compared += 1
            if match.group("version") != version:
                failures.append(f"{POLICY} dates the support of Java {match.group('version')}, the POM compiles for {version}")
    for relative, pattern in ((AGENTS, AGENTS_JAVA), (OPENSPEC_CONFIG, CONFIG_JAVA)):
        unstated, versions = stated_in_document(root, relative, pattern, "does not state the Java baseline of the product")
        compared += len(versions)
        failures.extend(unstated)
        failures.extend(f"{relative} states Java {other} for the product, the POM compiles for {version}"
                        for other in versions if other != version)
    return failures, compared


def check_java(root: Path) -> tuple[list[str], str, int]:
    """(failures, Java release of the root POM, number of places compared with it)."""
    pom = read(root, POM)
    if pom is None:
        return [f"{POM} is missing: the Java baseline has no reference"], "", 0
    releases = stated_versions(pom, RELEASE)
    if len(releases) != 1 or not releases[0].isdigit():
        return [f"{POM} must state exactly one maven.compiler.release, found {len(releases)}"], "", 0
    version = releases[0]
    expected_range = f"[{version},{int(version) + 1})"
    failures: list[str] = []
    enforced = [match.group("range").strip() for match in ENFORCED.finditer(pom)]
    if not enforced:
        failures.append(f"{POM} does not enforce a Java version (expected {expected_range})")
    compared = len(enforced)
    for stated in enforced:
        if stated != expected_range:
            failures.append(f"{POM} enforces Java {stated}, the POM compiles for {version} (expected {expected_range})")
    for part_failures, part_compared in (java_steps_failures(root, version), java_images_failures(root, version),
                                         java_documents_failures(root, version, expected_range)):
        failures.extend(part_failures)
        compared += part_compared
    return failures, version, compared


PLUGIN_BUILD = "minos-intellij/build.gradle.kts"
PLUGIN_SETTINGS = "minos-intellij/settings.gradle.kts"
PLUGIN_LOCK = "minos-intellij/gradle.lockfile"
PLUGIN_BUILDSCRIPT_LOCK = "minos-intellij/buildscript-gradle.lockfile"
STRICT_LOCK_MODE = re.compile(r"^\s*lockMode\s*=\s*LockMode\.STRICT\s*$", re.MULTILINE)
ACTIVATED_LOCKING = re.compile(r"activateDependencyLocking\(\)")
LOCK_ALL = re.compile(r"lockAllConfigurations\(\)")
LOCK_ENTRY = re.compile(r"^(?P<module>[^#\s=]+:[^#\s=]+):(?P<version>[^#\s=]+)=", re.MULTILINE)
DECLARED_DEPENDENCY = re.compile(
    r"^\s*(?:implementation|api|compileOnly|runtimeOnly|testImplementation|testCompileOnly|testRuntimeOnly)"
    r"\(\s*\"(?P<module>[^\":\s]+:[^\":\s]+):(?P<version>[^\":\s]+)\"\s*\)", re.MULTILINE)
IDE_DISTRIBUTION = re.compile(r"^(?:idea|com\.jetbrains\.intellij\.[^:]+):")
PLUGIN_VERIFICATION = "minos-intellij/gradle/verification-metadata.xml"
VERIFY_METADATA = re.compile(r"<verify-metadata>\s*true\s*</verify-metadata>")
SHA256_ENTRY = re.compile(r"<sha256\s+value=\"[0-9a-f]{64}\"")
TRUST = re.compile(r"<trust\b(?P<attributes>[^>]*)/?>")
TRUST_ATTRIBUTE = re.compile(r"(?P<name>[\w-]+)=\"(?P<value>[^\"]*)\"")
# (group, name, regex) of every component Gradle may resolve without a sum: an IntelliJ distribution and the IDE-build
# libraries the IntelliJ Platform Gradle Plugin takes from it. Nothing that MINOS ships.
TRUSTED_IDE_GROUPS = frozenset({
    ("^(bundledModule|bundledPlugin|localIde|idea)$", None, "true"),
    ("com.jetbrains.intellij.java", None, None),
    ("com.jetbrains.intellij.platform", "util-jdom", None),
})


def verification_failures(root: Path) -> list[str]:
    """Rule 12: the sums of what the plugin build resolves are recorded, and only the IDE is trusted."""
    text = read(root, PLUGIN_VERIFICATION)
    if text is None:
        return [f"{PLUGIN_VERIFICATION} is missing: run `./gradlew --write-verification-metadata sha256` with the tasks "
                "of the plugin jobs, under Linux then Windows"]
    failures: list[str] = []
    if not VERIFY_METADATA.search(text):
        failures.append(f"{PLUGIN_VERIFICATION} does not verify metadata (<verify-metadata>true</verify-metadata>)")
    if not SHA256_ENTRY.search(text):
        failures.append(f"{PLUGIN_VERIFICATION} records no SHA-256 sum")
    for match in TRUST.finditer(text):
        attributes = {item.group("name"): item.group("value") for item in TRUST_ATTRIBUTE.finditer(match.group("attributes"))}
        key = (attributes.get("group"), attributes.get("name"), attributes.get("regex"))
        if key not in TRUSTED_IDE_GROUPS or set(attributes) - {"group", "name", "regex", "reason"}:
            failures.append(f"{PLUGIN_VERIFICATION} trusts {match.group(0).strip()}, outside the IDE components of "
                            "TRUSTED_IDE_GROUPS: record its SHA-256 instead")
    return failures


# A string, a character or a comment of a Kotlin script: what must be skipped before its braces and slashes are read.
KOTLIN_LITERAL = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])\''
                            r'|(?P<comment>//[^\n]*|/\*[\s\S]*?\*/)')
PLUGINS_BLOCK = re.compile(r"(?<![\w.])plugins\s*\{")
# One statement of a `plugins` block, up to its end of line: a third-party plugin, or a core one by its bare name.
PLUGIN_STATEMENT = re.compile(r"""
    (?: (?P<form>id|kotlin) \s*\(\s* "(?P<id>[\w.-]+)" \s*\)
        (?: (?:\s*\.\s*|[ \t]*) version \s* (?P<open>\()? \s* "(?P<version>[\w.+-]+)" (?(open)\s*\)) )?
        (?: \s*\.\s*apply\s*\(\s*(?:true|false)\s*\) | [ \t]+apply[ \t]+(?:true|false) )?
      | `?[A-Za-z][\w-]*`? )
    [ \t]* (?=[;\n]|$)""", re.VERBOSE)


def code_of(text: str) -> str:
    """A Kotlin build script without its comments, which may name what the code must not do; line numbers are kept."""
    return KOTLIN_LITERAL.sub(
        lambda match: " " + "\n" * match.group().count("\n") if match.group("comment") else match.group(), text)


def plugins_blocks(code: str) -> Iterator[tuple[int, int | None]]:
    """(offset after the opening brace, offset of the closing one or None) of each `plugins` block of ``code``."""
    structure = KOTLIN_LITERAL.sub(lambda match: " " * len(match.group()), code)
    for block in PLUGINS_BLOCK.finditer(structure):
        depth = 1
        for brace in re.finditer(r"[{}]", structure[block.end():]):
            depth += 1 if brace.group() == "{" else -1
            if depth == 0:
                yield block.end(), block.end() + brace.start()
                break
        else:
            yield block.end(), None


def declared_plugins(relative: str, code: str) -> tuple[list[str], list[tuple[int, str, str]]]:
    """(failures, [(line, plugin id, version)]) of the `plugins` blocks of a build script: every statement is read or
    refused."""
    failures: list[str] = []
    declared: list[tuple[int, str, str]] = []
    for start, end in plugins_blocks(code):
        if end is None:
            opening = code.count("\n", 0, start) + 1
            failures.append(f"{relative}:{opening} opens a `plugins` block that is not closed")
            continue
        block = code[start:end]
        for position, statement in plugin_statements(block):
            number = code.count("\n", 0, start + position) + 1
            plugin = statement.group("id") if statement else None
            if plugin and statement.group("form") == "kotlin":
                plugin = f"org.jetbrains.kotlin.{plugin}"
            if plugin and statement.group("version"):
                declared.append((number, plugin, statement.group("version")))
            elif statement is None or (plugin and "." in plugin):
                written = block[position:].split("\n", 1)[0].strip()
                failures.append(f"{relative}:{number} declares a Gradle plugin in a form this gate does not read: {written} "
                                "(expected `id(\"...\") version \"...\"`)")
    return failures, declared


def plugin_statements(block: str) -> Iterator[tuple[int, re.Match[str] | None]]:
    """(offset, match or None when unreadable) of each statement of a `plugins` block; an unreadable one ends with its
    line."""
    position = 0
    while True:
        position += len(re.match(r"[\s;]*", block[position:]).group())
        if position == len(block):
            return
        statement = PLUGIN_STATEMENT.match(block, position)
        yield position, statement
        end_of_line = block.find("\n", position)
        position = statement.end() if statement else end_of_line if end_of_line >= 0 else len(block)


def locked_coordinates(relative: str, lock: str) -> tuple[list[str], list[tuple[str, str]]]:
    """(failures, [(group:name, version)]) of a Gradle lock file; a line that is no coordinate is refused."""
    failures: list[str] = []
    locked: list[tuple[str, str]] = []
    for number, line in enumerate(lock.splitlines(), start=1):
        if not line.strip() or line.startswith(("#", "empty=")):
            continue
        entry = LOCK_ENTRY.match(line)
        if entry:
            locked.append((entry.group("module"), entry.group("version")))
        else:
            failures.append(f"{relative}:{number} is not a `group:name:version=configurations` line: {line}")
    return failures, locked


def summed_coordinates(verification: str) -> set[str]:
    """`group:name:version` of every component that records a SHA-256 sum, on any of its artifacts."""
    return {":".join(component.get(attribute, "") for attribute in ("group", "name", "version"))
            for component in ElementTree.fromstring(verification).iterfind(".//{*}component")
            if any(SHA256_SUM.fullmatch(entry.get("value", "")) for entry in component.iterfind("{*}artifact/{*}sha256"))}


def check_gradle_plugins(root: Path) -> tuple[list[str], int]:
    """(failures, number of Gradle plugins found at their locked version): rule 11 for the build script classpath.

    A missing build script, lock or metadata file is refused by `check_plugin_locks`, not here.
    """
    lock = read(root, PLUGIN_BUILDSCRIPT_LOCK)
    if lock is None:
        return [], 0
    lock_failures, coordinates = locked_coordinates(PLUGIN_BUILDSCRIPT_LOCK, lock)
    failures: list[str] = []
    agreeing = 0
    for relative in (PLUGIN_BUILD, PLUGIN_SETTINGS):
        text = read(root, relative)
        if text is None:
            if relative == PLUGIN_SETTINGS:
                failures.append(f"{relative} is missing: the Gradle plugins it declares cannot be compared with "
                                f"{PLUGIN_BUILDSCRIPT_LOCK}")
            continue
        code = code_of(text)
        if relative == PLUGIN_BUILD and not any(plugins_blocks(code)):
            failures.append(f"{relative} has no `plugins` block: its Gradle plugins cannot be compared with "
                            f"{PLUGIN_BUILDSCRIPT_LOCK}")
        unread, declared = declared_plugins(relative, code)
        failures.extend(unread)
        for number, plugin, version in declared:
            locked = sorted({other for module, other in coordinates if module == f"{plugin}:{plugin}.gradle.plugin"})
            place = f"{relative}:{number} declares the Gradle plugin {plugin} at {version}"
            if not locked:
                failures.append(f"{place}, which {PLUGIN_BUILDSCRIPT_LOCK} does not lock: run --write-locks")
            elif locked != [version]:
                failures.append(f"{place} but {PLUGIN_BUILDSCRIPT_LOCK} locks {', '.join(locked)}: run --write-locks")
            else:
                agreeing += 1
    return failures + lock_failures + unsummed_failures(root, coordinates), agreeing


def unsummed_failures(root: Path, coordinates: list[tuple[str, str]]) -> list[str]:
    """Rule 11: every coordinate of the build script lock has a recorded SHA-256 sum."""
    verification = read(root, PLUGIN_VERIFICATION)
    if verification is None:
        return []
    try:
        summed = summed_coordinates(verification)
    except ElementTree.ParseError as error:
        return [f"{PLUGIN_VERIFICATION} is not readable XML ({error}): its sums cannot be compared with "
                f"{PLUGIN_BUILDSCRIPT_LOCK}"]
    return [f"{PLUGIN_BUILDSCRIPT_LOCK} locks {module}:{version}, of which {PLUGIN_VERIFICATION} records no SHA-256 sum: "
            "run --write-verification-metadata sha256"
            for module, version in coordinates if f"{module}:{version}" not in summed]


def check_plugin_locks(root: Path) -> tuple[list[str], int]:
    """(failures, number of declared dependencies and Gradle plugins found at their locked version): rules 8 to 12."""
    failures: list[str] = []
    build = read(root, PLUGIN_BUILD)
    lock = read(root, PLUGIN_LOCK)
    for relative, text in ((PLUGIN_LOCK, lock), (PLUGIN_BUILDSCRIPT_LOCK, read(root, PLUGIN_BUILDSCRIPT_LOCK))):
        if text is None:
            failures.append(f"{relative} is missing: run `./gradlew dependencies buildEnvironment --write-locks` "
                            "in minos-intellij and commit the lock files")
    if build is None:
        return failures + [f"{PLUGIN_BUILD} is missing"], 0
    code = code_of(build)
    if LOCK_ALL.search(code):
        failures.append(f"{PLUGIN_BUILD} locks every configuration (lockAllConfigurations()), IDE distributions "
                        "included: lock the named configurations of the plugin only")
    if len(STRICT_LOCK_MODE.findall(code)) < 2 or len(ACTIVATED_LOCKING.findall(code)) < 2:
        failures.append(f"{PLUGIN_BUILD} does not lock both the build script classpath and the project "
                        "configurations in strict mode (lockMode = LockMode.STRICT, activateDependencyLocking())")
    failures.extend(verification_failures(root))
    plugin_failures, agreeing = check_gradle_plugins(root)
    failures.extend(plugin_failures)
    if lock is None:
        return failures, agreeing
    locked = {match.group("module"): match.group("version") for match in LOCK_ENTRY.finditer(lock)}
    for module in sorted(locked):
        if IDE_DISTRIBUTION.match(module):
            failures.append(f"{PLUGIN_LOCK} locks the IDE distribution {module}:{locked[module]}, which MINOS does "
                            "not ship: ignore it (dependencyLocking.ignoredDependencies)")
    for match in DECLARED_DEPENDENCY.finditer(code):
        module, version = match.group("module"), match.group("version")
        if module not in locked:
            failures.append(f"{PLUGIN_BUILD} declares {module}:{version}, which {PLUGIN_LOCK} does not lock: "
                            "run --write-locks")
        elif locked[module] != version:
            failures.append(f"{PLUGIN_BUILD} declares {module}:{version} but {PLUGIN_LOCK} locks "
                            f"{locked[module]}: the lock would ship {locked[module]}, run --write-locks")
        else:
            agreeing += 1
    return failures, agreeing


MAVEN_WRAPPER = ".mvn/wrapper/maven-wrapper.properties"
# (properties file, https prefix its distribution must be served under) of each build wrapper.
WRAPPER_HOSTS = (
    (MAVEN_WRAPPER, "https://repo.maven.apache.org/maven2/"),
    (WRAPPER, "https://services.gradle.org/distributions/"),
)
PROPERTY = re.compile(r"^\s*(?P<key>[A-Za-z0-9_.-]+)\s*[=:]\s*(?P<value>.*?)\s*$")
# A line that carries one of the two keys `mvnw` reads, however it is written; a comment line does not match.
MVNW_KEY = re.compile(r"^\s*(?P<key>distributionUrl|distributionSha256Sum)(?![A-Za-z0-9_.-])")
SHA256_SUM = re.compile(r"^[0-9a-f]{64}$")
MAVEN_DISTRIBUTION_TYPE = "only-script"


def properties_of(text: str) -> dict[str, list[tuple[int, str]]]:
    """Key -> [(line, value)] of a `.properties` file; comments skipped, `\\r` and the `\\:` escape tolerated."""
    entries: dict[str, list[tuple[int, str]]] = {}
    for number, line in enumerate(text.splitlines(), start=1):
        if line.lstrip().startswith(("#", "!")):
            continue
        match = PROPERTY.match(line)
        if match:
            entries.setdefault(match.group("key"), []).append((number, match.group("value").replace("\\:", ":")))
    return entries


def mvnw_form_failures(relative: str, text: str) -> list[str]:
    """Rule 13 for the Maven wrapper: a line that carries a key `mvnw` reads is written as `mvnw` reads it.

    The reference is the parser of `mvnw`: `while IFS="=" read -r key value; do case "${key-}" in`. Only `=`
    separates, and the key is everything before the first one, blanks included. `read` fails on a last line without a
    newline, so the loop body never runs for it.
    """
    failures: list[str] = []
    lines = text.splitlines()
    for number, line in enumerate(lines, start=1):
        carried = MVNW_KEY.match(line)
        if carried and not line.startswith(f"{carried.group('key')}="):
            key = carried.group("key")
            failures.append(f"{relative}:{number} must start with `{key}=` (the key at the start of the line, `=` right "
                            "after it): mvnw splits the line on `=` alone and would not read this one")
    if lines and not text.endswith("\n") and MVNW_KEY.match(lines[-1]):
        failures.append(f"{relative}:{len(lines)} must end with a newline: mvnw does not read a last line without one")
    return failures


def wrapper_failures(relative: str, text: str, prefix: str) -> list[str]:
    """Rule 13 for one wrapper: one well-formed sum, one https URL under the expected host."""
    failures = mvnw_form_failures(relative, text) if relative == MAVEN_WRAPPER else []
    entries = properties_of(text)
    sums = entries.get("distributionSha256Sum", [])
    if len(sums) != 1:
        failures.append(f"{relative} must hold exactly one distributionSha256Sum, found {len(sums)}: "
                        "the distribution would run unverified")
    elif not SHA256_SUM.match(sums[0][1]):
        failures.append(f"{relative}:{sums[0][0]} distributionSha256Sum must be 64 lowercase hexadecimal characters, "
                        f"found '{sums[0][1]}'")
    urls = entries.get("distributionUrl", [])
    if len(urls) != 1:
        failures.append(f"{relative} must hold exactly one distributionUrl, found {len(urls)}")
    elif not urls[0][1].startswith(prefix):
        failures.append(f"{relative}:{urls[0][0]} distributionUrl {urls[0][1]} is not served over https under {prefix}")
    if relative == MAVEN_WRAPPER:
        types = [value for _number, value in entries.get("distributionType", [])]
        if types != [MAVEN_DISTRIBUTION_TYPE]:
            found = ", ".join(types) if types else "none"
            failures.append(f"{relative} must hold distributionType={MAVEN_DISTRIBUTION_TYPE} (no maven-wrapper.jar is "
                            f"downloaded), found '{found}'")
    return failures


def check_wrapper_sums(root: Path) -> tuple[list[str], int]:
    """(failures, number of wrappers that pin their distribution): rule 13, fail-closed on a missing file."""
    failures: list[str] = []
    pinned = 0
    for relative, prefix in WRAPPER_HOSTS:
        text = read(root, relative)
        if text is None:
            failures.append(f"{relative} is missing: the distribution of the build has no pinned sum")
            continue
        found = wrapper_failures(relative, text, prefix)
        failures.extend(found)
        pinned += not found
    return failures, pinned


STATUS = "docs/project/governance/STATUS.md"
ROADMAP = "docs/project/governance/ROADMAP.md"
CODE_AUDIT = "docs/developer/quality/code-audit.md"
DOCKER_RUNTIME = "docs/user/docker-runtime.md"
SUPPLY_CHAIN = "docs/developer/supply-chain.md"
RELEASE_DOCKERFILE = "docker/Dockerfile.mcp.release"
# The current documents that describe the build toolchain: a closed list, dated records stay out of it.
MAVEN_DOCUMENTS = (STATUS, ROADMAP, POLICY, CODE_AUDIT, DOCKER_RUNTIME, SUPPLY_CHAIN)
WRAPPER_MAVEN = re.compile(r"/apache-maven-(?P<version>\d+\.\d+\.\d+)-bin\.zip\s*$", re.MULTILINE)
IMAGE_MAVEN = re.compile(r"^\s*ARG\s+MAVEN_VERSION=(?P<version>\d+\.\d+\.\d+)\s*$", re.MULTILINE)
# A Maven version as a document writes it: `Maven X.Y.Z`, `apache-maven-X.Y.Z`, or `X.Y.Z` after `wrapper` on the line.
MAVEN_MENTIONS = (
    re.compile(r"\bMaven\s+\**(?P<version>[34]\.\d+\.\d+)(?![.\d])"),
    re.compile(r"\bapache-maven-(?P<version>\d+\.\d+\.\d+)(?![.\d])"),
    re.compile(r"\b[Ww]rapper\b.*?(?<![\w.])(?P<version>[34]\.\d+\.\d+)(?![.\d])"),
)


def check_maven_mentions(root: Path) -> tuple[list[str], int]:
    """(failures, number of Maven versions found in agreement): rule 14."""
    failures: list[str] = []
    wrapper_text = read(root, MAVEN_WRAPPER) or ""
    image_text = read(root, RELEASE_DOCKERFILE) or ""
    wrapper = WRAPPER_MAVEN.search(wrapper_text)
    image = IMAGE_MAVEN.search(image_text)
    if wrapper is None:
        failures.append(f"{MAVEN_WRAPPER} names no Maven distribution version")
    if image is None:
        failures.append(f"{RELEASE_DOCKERFILE} declares no ARG MAVEN_VERSION")
    if failures:
        return failures, 0
    references = {wrapper.group("version"), image.group("version")}
    agreeing = 0
    for relative in MAVEN_DOCUMENTS:
        text = read(root, relative)
        if text is None:
            failures.append(f"{relative} is missing: the Maven versions it states cannot be checked")
            continue
        for number, line in enumerate(text.splitlines(), start=1):
            stated = {match.group("version") for pattern in MAVEN_MENTIONS for match in pattern.finditer(line)}
            for version in sorted(stated):
                if version in references:
                    agreeing += 1
                    continue
                failures.append(f"{relative}:{number} states Maven {version}; the wrapper downloads "
                                f"{wrapper.group('version')} and the image ships {image.group('version')}: refer to "
                                f"{MAVEN_WRAPPER} instead of copying a version")
    return failures, agreeing


# The number of a numbered list item at the start of a line, inside a quotation or not: one or two digits, as a major,
# then `.` or `)` and a blank. Two digits need a text after them: `25.` alone ends a sentence. Looked for right after the
# line break, so that no backtracking over the indentation can step past it.
ITEM_NUMBER = r"[^\S\n]*(?:>[^\S\n]*)*(?:\d[.)]\s|\d{2}[.)][^\S\n]+\S)"
# What may stand between the word Temurin and a major: bold or code marks, blanks, at most one line break (inside a
# quotation or not, never into the next item of a numbered list). The marks are bounded: adjacent unbounded runs
# would make a long row of `*` take a time that grows with a power of its length.
MARKS = r"[*_`]{0,4}"
BLANKS = rf"[^\S\n]*(?:\n(?!{ITEM_NUMBER})[^\S\n]*(?:>[^\S\n]*)*)?"
GAP = rf"{MARKS}(?:-|{BLANKS}){MARKS}"
KIND = rf"(?:(?:JDK|JRE){GAP})?"
# What tells that a number is no major: a longer number, a date, a month, a duration, bits or a percentage. `may` and
# `march` are also words of a sentence: only a year after them makes a date.
MONTHS = ("janvier|février|mars|avril|mai|juin|juillet|août|septembre|octobre|novembre|décembre|january|february|april|june|"
          "july|august|september|october|november|december|(?:may|march)\\s+\\d{4}")
DURATIONS = "secondes?|minutes?|heures?|jours?|semaines?|mois|ans|années?|seconds?|hours?|days?|weeks?|months?|years?"
NO_MAJOR = (rf"(?!\d|[-/.]\d{{1,2}}[-/.]\d{{4}}|{MARKS}{BLANKS}(?:(?:{MONTHS}|{DURATIONS})\b|%)|[-\s]?bits?\b)")
TEMURIN_MAJOR = re.compile(rf"(?<![a-z0-9])temurin{MARKS}(?::|{GAP}){KIND}{MARKS}(?P<major>\d{{1,2}}){NO_MAJOR}", re.IGNORECASE)
# The next major of an enumeration, read from the end of the previous one (the rest of its version or tag is skipped).
NEXT_MAJOR = re.compile(
    rf"[\w.+-]*{MARKS}(?:{BLANKS}(?:JDK|JRE|LTS)\b)?{MARKS}{BLANKS}(?:,{BLANKS}(?:(?:ou|et|or|and)\b)?|/|\b(?:ou|et|or|and)\b)"
    rf"{BLANKS}{MARKS}{KIND}{MARKS}(?P<major>\d{{2}})(?![.,]\d){NO_MAJOR}", re.IGNORECASE)


# A Gradle version as a document writes it: after the word Gradle, behind bold or code marks, blanks and at most one
# line break. Any other separator (a word, a parenthesis, punctuation) is left unread.
GRADLE_MENTION = re.compile(rf"\bgradle{MARKS}{BLANKS}{MARKS}(?P<version>\d+(?:\.\d+)+)", re.IGNORECASE)


def check_gradle_mentions(root: Path, version: str) -> tuple[list[str], int]:
    """(failures, number of Gradle versions found in agreement): rule 2, on the closed list MAVEN_DOCUMENTS."""
    failures: list[str] = []
    agreeing = 0
    for relative in MAVEN_DOCUMENTS:
        text = read(root, relative)
        if text is None:
            failures.append(f"{relative} is missing: the Gradle versions it states cannot be checked")
            continue
        for mention in GRADLE_MENTION.finditer(text):
            stated = mention.group("version")
            if stated == version:
                agreeing += 1
                continue
            number = text.count("\n", 0, mention.start("version")) + 1
            failures.append(f"{relative}:{number} states Gradle {stated}; the wrapper of {WRAPPER} is {version}: "
                            f"write Gradle {version} or refer to that file")
    return failures, agreeing


def temurin_majors(text: str) -> list[tuple[int, str]]:
    """(line of the number, major) of every Temurin major a document writes, without repeating one on the same line."""
    found: dict[tuple[int, str], None] = {}
    for mention in TEMURIN_MAJOR.finditer(text):
        match: re.Match[str] | None = mention
        while match:
            found[text.count("\n", 0, match.start("major")) + 1, match.group("major")] = None
            match = NEXT_MAJOR.match(text, match.end("major"))
    return list(found)


def check_temurin_mentions(root: Path, version: str) -> tuple[list[str], int]:
    """(failures, number of Temurin majors found in agreement): rule 15, on the closed list MAVEN_DOCUMENTS."""
    failures: list[str] = []
    agreeing = 0
    for relative in MAVEN_DOCUMENTS:
        text = read(root, relative)
        if text is None:
            failures.append(f"{relative} is missing: the Temurin majors it states cannot be checked")
            continue
        for number, major in temurin_majors(text):
            if major == version:
                agreeing += 1
                continue
            failures.append(f"{relative}:{number} states Temurin {major}; the POM compiles for {version}: "
                            f"write Temurin {version}")
    return failures, agreeing


# The pages that give an installation or build prerequisite: a closed list of its own, because rules 2, 14 and 15 do not
# apply to them. A page may be in both lists.
JAVA_DOCUMENTS = (
    "README.md",
    "docs/user/installation.md",
    "docs/user/production-installation.md",
    "docs/user/troubleshooting.md",
    DOCKER_RUNTIME,
    "docs/user/mcp.md",
    "docs/developer/README.md",
    "docs/developer/testing.md",
    "docs/developer/runtime-dynamic-intelligence.md",
    "docs/developer/semantic-hybrid-intelligence.md",
)
# The word itself starts after neither a letter, a digit nor a hyphen: `scip-java 0.13.2` is the version of a tool. An
# underscore before it is a mark (`_Java_ N`).
JAVA_MAJOR = re.compile(rf"(?<![^\W_])(?<!-)(?:jdk|java){MARKS}{BLANKS}{MARKS}(?P<major>\d{{1,2}}){NO_MAJOR}", re.IGNORECASE)


def check_java_mentions(root: Path, version: str) -> tuple[list[str], int]:
    """(failures, number of Java majors found in agreement): rule 16, on the closed list JAVA_DOCUMENTS."""
    failures: list[str] = []
    agreeing = 0
    for relative in JAVA_DOCUMENTS:
        text = read(root, relative)
        if text is None:
            failures.append(f"{relative} is missing: the Java majors it states cannot be checked")
            continue
        for mention in JAVA_MAJOR.finditer(text):
            major = mention.group("major")
            if major == version:
                agreeing += 1
                continue
            number = text.count("\n", 0, mention.start("major")) + 1
            failures.append(f"{relative}:{number} states Java {major}; the POM compiles for {version}: write Java {version}")
    return failures, agreeing


def check(root: Path) -> tuple[list[str], str, int]:
    """(failures, both baselines, number of places compared with their reference)."""
    gradle_failures, gradle, gradle_compared = check_gradle(root)
    written_failures, written = check_gradle_mentions(root, gradle) if gradle else ([], 0)
    java_failures, java, java_compared = check_java(root)
    lock_failures, locked = check_plugin_locks(root)
    sum_failures, pinned = check_wrapper_sums(root)
    mention_failures, mentions = check_maven_mentions(root)
    # Without a Java baseline, check_java has already failed: there is no major to compare with.
    temurin_failures, temurins = check_temurin_mentions(root, java) if java else ([], 0)
    major_failures, majors = check_java_mentions(root, java) if java else ([], 0)
    return (gradle_failures + written_failures + java_failures + lock_failures + sum_failures + mention_failures
            + temurin_failures + major_failures, f"gradle={gradle}, java={java}",
            gradle_compared + written + java_compared + locked + pinned + mentions + temurins + majors)


def main() -> int:
    return gate_cli.run(
        __doc__, DEFAULT_ROOT, check, "TOOLCHAIN BASELINE GATE",
        lambda versions, compared: f"TOOLCHAIN BASELINE GATE SUCCESS ({versions}, places in agreement with their reference={compared})")


if __name__ == "__main__":
    raise SystemExit(main())
