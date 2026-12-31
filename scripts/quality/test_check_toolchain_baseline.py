#!/usr/bin/env python3
"""Self-test of check-toolchain-baseline.py: one witness per place that can drift away from the Gradle wrapper
or from the Java release of the root POM."""
from __future__ import annotations

import importlib.util
import shutil
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-toolchain-baseline.py"
_SPEC = importlib.util.spec_from_file_location("check_toolchain_baseline", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

REPOSITORY = Path(__file__).resolve().parents[2]


GRADLE_SUM = "971fcd7150ca4ba04852c0b2ca0d2d0ab9468e14b03473eab19528809914c76b"
MAVEN_SUM = "7d69999d218e025cf1c14691ba748a09706e47999bd505009403cef9d757c2df"


def wrapper(version: str) -> str:
    return ("distributionBase=GRADLE_USER_HOME\n"
            f"distributionSha256Sum={GRADLE_SUM}\n"
            f"distributionUrl=https\\://services.gradle.org/distributions/gradle-{version}-bin.zip\n")


MAVEN_WRAPPER = ("wrapperVersion=3.3.4\n"
                 "distributionType=only-script\n"
                 "distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.2/"
                 "apache-maven-3.10.2-bin.zip\n"
                 f"distributionSha256Sum={MAVEN_SUM}\n")


# A release job that builds the plugin as the pull-request CI does: setup-gradle for its cache only, then the wrapper.
WRAPPER_RELEASE = ("jobs:\n  build:\n    steps:\n      - uses: gradle/actions/setup-gradle@abc # v6\n"
                   "        with:\n          cache-provider: basic\n"
                   "      - working-directory: minos-intellij\n        run: ./gradlew --no-daemon test buildPlugin\n"
                   "      - working-directory: minos-intellij\n        shell: pwsh\n"
                   "        run: ./gradlew.bat --no-daemon verifyPlugin\n")


def installs_gradle(value: str) -> str:
    """The release job of the pull request #427: setup-gradle installs a Gradle of its own (line 6)."""
    return ("jobs:\n  build:\n    steps:\n      - uses: gradle/actions/setup-gradle@abc # v6\n"
            f"        with:\n          gradle-version: {value}\n"
            "      - working-directory: minos-intellij\n        run: gradle --no-daemon test buildPlugin\n")


def refused(line: int, stated: str) -> str:
    return (f"{gate.WORKFLOWS}/release.yml:{line} installs Gradle {stated} through `gradle-version:`: build the plugin "
            "with the wrapper (`./gradlew` or `gradlew.bat` in minos-intellij) and remove `gradle-version:`")


class ToolchainBaselineTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.WRAPPER, wrapper("9.8.1"))
        self.write(gate.POLICY, "### IntelliJ plugin\n\n- Java: **21**.\n- Gradle: **9.8.1**, through the wrapper.\n")
        self.write(gate.AGENTS, "| Plugin | Java **21**, Gradle **9.8.1** (`minos-intellij/gradlew`) |\n")
        self.write(f"{gate.WORKFLOWS}/release.yml", WRAPPER_RELEASE)
        self.write(f"{gate.WORKFLOWS}/plugin.yml",
                   "jobs:\n  build:\n    steps:\n      - run: ./gradlew --no-daemon test\n")

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_gradle(self.root)[0]

    def test_a_tree_in_agreement_with_its_wrapper_is_accepted(self):
        failures, version, compared = gate.check_gradle(self.root)
        self.assertEqual([], failures)
        self.assertEqual("9.8.1", version)
        self.assertEqual(2, compared, "the policy and AGENTS.md; a workflow that builds with the wrapper states nothing")

    def test_a_raised_wrapper_is_refused_until_the_policy_follows(self):
        self.write(gate.WRAPPER, wrapper("9.9.0"))
        self.assertEqual([f"{gate.POLICY} states Gradle 9.8.1, the wrapper is 9.9.0",
                          f"{gate.AGENTS} states Gradle 9.8.1, the wrapper is 9.9.0"], self.failures(),
                         "the workflows build with the wrapper: they follow it by construction")

    def test_a_workflow_that_installs_the_wrapper_version_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/release.yml", installs_gradle("'9.8.1'"))
        failures, _version, compared = gate.check_gradle(self.root)
        self.assertEqual([refused(6, "9.8.1")], failures)
        self.assertEqual(2, compared, "a refused gradle-version: is no place in agreement")

    def test_a_release_workflow_left_on_an_older_gradle_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/release.yml", "        with:\n          gradle-version: \"9.6.1\"  # pinned\n")
        self.assertEqual([refused(2, "9.6.1")], self.failures())

    def test_a_gradle_version_written_as_an_expression_or_left_empty_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/release.yml", installs_gradle("${{ env.GRADLE }}"))
        self.assertEqual([refused(6, "${{ env.GRADLE }}")], self.failures())
        self.write(f"{gate.WORKFLOWS}/release.yml", installs_gradle(""))
        self.assertEqual([refused(6, "(empty)")], self.failures())

    def test_a_workflow_with_the_wrapper_alone_is_accepted(self):
        self.write(f"{gate.WORKFLOWS}/release.yml", WRAPPER_RELEASE
                   + "      # gradle-version: is not needed, the wrapper names the distribution\n")
        self.assertEqual([], self.failures())

    def test_a_policy_that_no_longer_states_the_baseline_is_refused(self):
        self.write(gate.POLICY, "### IntelliJ plugin\n\n- Gradle through the wrapper.\n")
        self.assertEqual([f"{gate.POLICY} does not state the Gradle baseline (expected `Gradle: **X**`)"], self.failures())

    def test_an_agents_file_with_another_version_is_refused(self):
        self.write(gate.AGENTS, "| Plugin | Java **21**, Gradle **9.6.1** |\n")
        self.assertEqual([f"{gate.AGENTS} states Gradle 9.6.1, the wrapper is 9.8.1"], self.failures())

    def test_a_missing_policy_or_agents_file_is_refused(self):
        (self.root / gate.POLICY).unlink()
        (self.root / gate.AGENTS).unlink()
        self.assertEqual([f"{gate.POLICY} is missing", f"{gate.AGENTS} is missing"], self.failures())

    def test_a_missing_wrapper_is_refused(self):
        (self.root / gate.WRAPPER).unlink()
        self.assertEqual([f"{gate.WRAPPER} is missing: the Gradle baseline has no reference"], self.failures())

    def test_a_wrapper_without_a_readable_distribution_is_refused(self):
        self.write(gate.WRAPPER, "distributionBase=GRADLE_USER_HOME\n")
        self.assertEqual([f"{gate.WRAPPER} must name exactly one Gradle distribution, found 0"], self.failures())

    def test_a_workflow_that_builds_with_the_wrapper_needs_no_version(self):
        (self.root / gate.WORKFLOWS / "release.yml").unlink()
        failures, _version, compared = gate.check_gradle(self.root)
        self.assertEqual([], failures)
        self.assertEqual(2, compared)

    def test_the_repository_is_in_agreement_with_its_wrapper(self):
        failures, version, compared = gate.check_gradle(REPOSITORY)
        self.assertEqual([], failures)
        self.assertTrue(version)
        self.assertGreaterEqual(compared, 2)

    def test_a_copy_of_the_repository_with_a_raised_wrapper_is_refused(self):
        for relative in (gate.WRAPPER, gate.POLICY, gate.AGENTS):
            target = self.root / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(REPOSITORY / relative, target)
        shutil.rmtree(self.root / gate.WORKFLOWS)
        shutil.copytree(REPOSITORY / gate.WORKFLOWS, self.root / gate.WORKFLOWS)
        self.assertEqual([], self.failures())
        properties = (self.root / gate.WRAPPER).read_text(encoding="utf-8")
        self.write(gate.WRAPPER, gate.DISTRIBUTION.sub(
            lambda match: match.group(0).replace(match.group("version"), "99.0"), properties))
        self.assertTrue(any("the wrapper is 99.0" in failure for failure in self.failures()))

    def test_a_copy_of_the_release_workflow_that_installs_gradle_again_is_refused(self):
        shutil.rmtree(self.root / gate.WORKFLOWS)
        shutil.copytree(REPOSITORY / gate.WORKFLOWS, self.root / gate.WORKFLOWS)
        self.assertEqual([], self.failures())
        release = self.root / gate.WORKFLOWS / "intellij-plugin-release.yml"
        text = release.read_text(encoding="utf-8")
        self.assertIn("          cache-provider: basic\n", text)
        release.write_text(text.replace("          cache-provider: basic\n",
                                        "          gradle-version: '9.8.1'\n          cache-provider: basic\n", 1),
                           encoding="utf-8")
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertRegex(failures[0], r"^\.github/workflows/intellij-plugin-release\.yml:\d+ installs Gradle 9\.8\.1 "
                                      r"through `gradle-version:`")


class WrapperDistributionSumTest(unittest.TestCase):
    """Rule 13: each build wrapper pins the SHA-256 of its distribution, served over https from the expected host."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER)
        self.write(gate.WRAPPER, wrapper("9.9.2"))

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content.encode("utf-8"))

    def failures(self) -> list[str]:
        return gate.check_wrapper_sums(self.root)[0]

    def test_both_wrappers_with_their_sums_are_accepted(self):
        self.assertEqual(([], 2), gate.check_wrapper_sums(self.root))

    def test_crlf_line_endings_are_tolerated(self):
        self.write(gate.WRAPPER, wrapper("9.9.2").replace("\n", "\r\n"))
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("\n", "\r\n"))
        self.assertEqual(([], 2), gate.check_wrapper_sums(self.root))

    def test_a_missing_sum_is_refused_for_each_wrapper(self):
        for relative, text, line in ((gate.MAVEN_WRAPPER, MAVEN_WRAPPER, f"distributionSha256Sum={MAVEN_SUM}\n"),
                                     (gate.WRAPPER, wrapper("9.9.2"), f"distributionSha256Sum={GRADLE_SUM}\n")):
            with self.subTest(wrapper=relative):
                self.setUp()
                self.write(relative, text.replace(line, ""))
                self.assertEqual([f"{relative} must hold exactly one distributionSha256Sum, found 0: "
                                  "the distribution would run unverified"], self.failures())

    def test_an_empty_short_or_uppercase_sum_is_refused(self):
        for value in ("", "00", MAVEN_SUM.upper(), MAVEN_SUM + "0"):
            with self.subTest(value=value):
                self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace(MAVEN_SUM, value))
                self.assertEqual([f"{gate.MAVEN_WRAPPER}:4 distributionSha256Sum must be 64 lowercase hexadecimal "
                                  f"characters, found '{value}'"], self.failures())

    def test_a_doubled_sum_is_refused(self):
        self.write(gate.WRAPPER, wrapper("9.9.2") + f"distributionSha256Sum={GRADLE_SUM}\n")
        self.assertEqual([f"{gate.WRAPPER} must hold exactly one distributionSha256Sum, found 2: "
                          "the distribution would run unverified"], self.failures())

    @staticmethod
    def unread_by_mvnw(number: int, key: str) -> str:
        return (f"{gate.MAVEN_WRAPPER}:{number} must start with `{key}=` (the key at the start of the line, `=` right "
                "after it): mvnw splits the line on `=` alone and would not read this one")

    def test_a_maven_sum_that_mvnw_would_not_read_is_refused_with_its_line(self):
        read_line = "distributionSha256Sum="
        for written in ("distributionSha256Sum =", "distributionSha256Sum\t=", "distributionSha256Sum:",
                        "  distributionSha256Sum=", "\tdistributionSha256Sum="):
            with self.subTest(written=written):
                self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace(read_line, written))
                self.assertEqual(([self.unread_by_mvnw(4, "distributionSha256Sum")], 1),
                                 gate.check_wrapper_sums(self.root))

    def test_a_maven_url_that_mvnw_would_not_read_is_refused_with_its_line(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("distributionUrl=", "distributionUrl :"))
        failures = self.failures()
        self.assertEqual(self.unread_by_mvnw(3, "distributionUrl"), failures[0], failures)

    def test_a_bare_sum_key_after_the_sum_is_refused_because_mvnw_keeps_the_last_value(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER + "distributionSha256Sum\n")
        self.assertEqual([self.unread_by_mvnw(5, "distributionSha256Sum")], self.failures())

    @staticmethod
    def unterminated(number: int) -> str:
        return f"{gate.MAVEN_WRAPPER}:{number} must end with a newline: mvnw does not read a last line without one"

    def test_a_maven_sum_without_a_final_newline_is_refused_with_its_line(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.rstrip("\n"))
        self.assertEqual(([self.unterminated(4)], 1), gate.check_wrapper_sums(self.root))

    def test_a_maven_url_without_a_final_newline_is_refused_with_its_line(self):
        url = next(line for line in MAVEN_WRAPPER.splitlines() if line.startswith("distributionUrl="))
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace(url + "\n", "") + url)
        self.assertEqual([self.unterminated(4)], self.failures())

    def test_a_missing_final_newline_after_another_line_or_in_the_gradle_wrapper_is_accepted(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER + "# a comment")
        self.write(gate.WRAPPER, wrapper("9.9.2").rstrip("\n"))
        self.assertEqual(([], 2), gate.check_wrapper_sums(self.root))

    def test_a_copy_of_the_repository_without_the_final_newline_is_refused(self):
        for relative in (gate.MAVEN_WRAPPER, gate.WRAPPER):
            self.write(relative, (REPOSITORY / relative).read_text(encoding="utf-8"))
        lines = (REPOSITORY / gate.MAVEN_WRAPPER).read_text(encoding="utf-8").splitlines()
        self.assertTrue(lines[-1].startswith("distributionSha256Sum="), lines[-1])
        self.write(gate.MAVEN_WRAPPER, "\n".join(lines))
        self.assertEqual([self.unterminated(len(lines))], self.failures())

    def test_spaces_after_the_equals_sign_and_the_gradle_escape_are_accepted(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("distributionSha256Sum=", "distributionSha256Sum= ")
                   + "# distributionSha256Sum : a comment is no key\n! distributionUrl : neither is this one\n")
        self.assertIn("distributionUrl=https\\://services.gradle.org/", wrapper("9.9.2"))
        self.assertEqual(([], 2), gate.check_wrapper_sums(self.root))

    def test_the_gradle_wrapper_is_still_read_as_a_java_properties_file(self):
        self.write(gate.WRAPPER, wrapper("9.9.2").replace("distributionSha256Sum=", "  distributionSha256Sum : "))
        self.assertEqual(([], 2), gate.check_wrapper_sums(self.root))

    def test_a_copy_of_the_repository_with_a_space_before_the_equals_sign_is_refused(self):
        for relative in (gate.MAVEN_WRAPPER, gate.WRAPPER):
            self.write(relative, (REPOSITORY / relative).read_text(encoding="utf-8"))
        text = (REPOSITORY / gate.MAVEN_WRAPPER).read_text(encoding="utf-8")
        self.assertEqual(1, text.count("distributionSha256Sum="))
        number = next(index for index, line in enumerate(text.splitlines(), start=1)
                      if line.startswith("distributionSha256Sum="))
        self.write(gate.MAVEN_WRAPPER, text.replace("distributionSha256Sum=", "distributionSha256Sum ="))
        self.assertEqual([self.unread_by_mvnw(number, "distributionSha256Sum")], self.failures())

    def test_a_distribution_over_http_is_refused(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("https://repo.maven", "http://repo.maven"))
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.MAVEN_WRAPPER}:3 distributionUrl http://repo.maven.apache.org/"),
                        failures[0])
        self.assertIn("is not served over https under https://repo.maven.apache.org/maven2/", failures[0])

    def test_a_distribution_outside_the_expected_host_is_refused(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("repo.maven.apache.org/maven2/", "evil.example/maven2/"))
        self.write(gate.WRAPPER, wrapper("9.9.2").replace("services.gradle.org", "services.gradle.org.evil.example"))
        failures = self.failures()
        self.assertEqual(2, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.MAVEN_WRAPPER}:3 distributionUrl https://evil.example/"))
        self.assertTrue(failures[1].startswith(f"{gate.WRAPPER}:3 distributionUrl "
                                               "https://services.gradle.org.evil.example/"))
        self.assertIn("under https://services.gradle.org/distributions/", failures[1])

    def test_a_missing_url_is_refused(self):
        self.write(gate.MAVEN_WRAPPER, "distributionType=only-script\n" f"distributionSha256Sum={MAVEN_SUM}\n")
        self.assertEqual([f"{gate.MAVEN_WRAPPER} must hold exactly one distributionUrl, found 0"], self.failures())

    def test_a_maven_wrapper_that_would_download_a_jar_is_refused(self):
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER.replace("distributionType=only-script", "distributionType=bin"))
        self.assertEqual([f"{gate.MAVEN_WRAPPER} must hold distributionType=only-script (no maven-wrapper.jar is "
                          "downloaded), found 'bin'"], self.failures())

    def test_a_missing_wrapper_file_is_refused(self):
        (self.root / gate.MAVEN_WRAPPER).unlink()
        self.assertEqual(([f"{gate.MAVEN_WRAPPER} is missing: the distribution of the build has no pinned sum"], 1),
                         gate.check_wrapper_sums(self.root))

    def test_the_repository_pins_both_distributions(self):
        self.assertEqual(([], 2), gate.check_wrapper_sums(REPOSITORY))

    def test_a_copy_of_the_repository_without_its_sums_is_refused(self):
        for relative in (gate.MAVEN_WRAPPER, gate.WRAPPER):
            text = (REPOSITORY / relative).read_text(encoding="utf-8")
            self.write(relative, "".join(line for line in text.splitlines(keepends=True)
                                         if not line.startswith("distributionSha256Sum")))
        failures = self.failures()
        self.assertEqual(2, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.MAVEN_WRAPPER} must hold exactly one distributionSha256Sum"))
        self.assertTrue(failures[1].startswith(f"{gate.WRAPPER} must hold exactly one distributionSha256Sum"))


class MavenMentionTest(unittest.TestCase):
    """Rule 14: a Maven version written in a current document is the wrapper's or the image's."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.MAVEN_WRAPPER, MAVEN_WRAPPER)
        self.write(gate.RELEASE_DOCKERFILE, "FROM eclipse-temurin:21@sha256:" + "a" * 64 + "\nARG MAVEN_VERSION=3.9.16\n")
        for relative in gate.MAVEN_DOCUMENTS:
            self.write(relative, "# Page\n\nThe wrapper Maven, version of `.mvn/wrapper/maven-wrapper.properties`.\n")

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_maven_mentions(self.root)[0]

    def test_documents_that_refer_to_the_wrapper_are_accepted(self):
        self.assertEqual(([], 0), gate.check_maven_mentions(self.root))

    def test_a_stale_wrapper_version_is_refused_with_both_references(self):
        self.write(gate.STATUS, "# Status\n\n- Maven Wrapper : Maven 3.10.0 avec checksum SHA-256 ;\n")
        self.assertEqual([f"{gate.STATUS}:3 states Maven 3.10.0; the wrapper downloads 3.10.2 and the image ships "
                          f"3.9.16: refer to {gate.MAVEN_WRAPPER} instead of copying a version"], self.failures())

    def test_the_version_of_the_image_is_accepted(self):
        self.write(gate.DOCKER_RUNTIME, "Toolchains: JDK 21, **Apache Maven 3.9.16**, Coursier.\n")
        self.assertEqual(([], 1), gate.check_maven_mentions(self.root))

    def test_the_version_of_the_wrapper_is_accepted(self):
        self.write(gate.ROADMAP, "- core: wrapper Maven 3.10.2 with checksum;\n")
        self.assertEqual(([], 1), gate.check_maven_mentions(self.root))

    def test_a_stale_archive_name_is_refused(self):
        self.write(gate.SUPPLY_CHAIN, "The image unpacks apache-maven-3.10.1-bin.zip.\n")
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.SUPPLY_CHAIN}:1 states Maven 3.10.1;"), failures[0])

    def test_a_version_after_the_word_wrapper_is_refused(self):
        self.write(gate.CODE_AUDIT, "| Maven | wrapper du dépôt (3.10.0, plage Enforcer `[3.9,4.0)`) | exécuté |\n")
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.CODE_AUDIT}:1 states Maven 3.10.0;"), failures[0])

    def test_versions_outside_a_maven_context_are_ignored(self):
        self.write(gate.POLICY, "- Gradle: **9.9.2**; Python 3.13.7; dependency-check-maven:13.0.0; plugin Maven "
                                "4.10.4.1; Maven 3.9.x, enforced as `[3.9,4.0)`.\n")
        self.assertEqual(([], 0), gate.check_maven_mentions(self.root))

    def test_a_missing_document_is_refused(self):
        (self.root / gate.CODE_AUDIT).unlink()
        self.assertEqual([f"{gate.CODE_AUDIT} is missing: the Maven versions it states cannot be checked"],
                         self.failures())

    def test_missing_references_are_refused(self):
        (self.root / gate.RELEASE_DOCKERFILE).unlink()
        self.write(gate.MAVEN_WRAPPER, "distributionType=only-script\n")
        self.assertEqual([f"{gate.MAVEN_WRAPPER} names no Maven distribution version",
                          f"{gate.RELEASE_DOCKERFILE} declares no ARG MAVEN_VERSION"], self.failures())

    def test_the_repository_writes_no_stale_maven_version(self):
        failures, compared = gate.check_maven_mentions(REPOSITORY)
        self.assertEqual([], failures)
        self.assertGreaterEqual(compared, 1, "docker-runtime.md names the Maven of the image")


class GradleMentionTest(unittest.TestCase):
    """Rule 2, on the current documents: a Gradle version written after the word Gradle is the wrapper's."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.WRAPPER, wrapper("9.9.4"))
        for relative in gate.MAVEN_DOCUMENTS:
            self.write(relative, "# Page\n\nNo version here.\n")

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def mentions(self) -> list[str]:
        """What the whole gate says of the Gradle versions written in the current documents."""
        listed = tuple(f"{relative}:" for relative in gate.MAVEN_DOCUMENTS)
        return [failure for failure in gate.check(self.root)[0]
                if failure.startswith(listed) and " states Gradle " in failure]

    def expected(self, line: int, stated: str) -> str:
        return (f"{gate.STATUS}:{line} states Gradle {stated}; the wrapper of {gate.WRAPPER} is 9.9.4: write Gradle 9.9.4 "
                "or refer to that file")

    def test_a_stale_version_is_refused_with_its_line(self):
        # (text, line of the number, version stated)
        stale = (("Docker 29 with Gradle 9.9.3.\n", 3, "9.9.3"), ("Gradle **9.9.3** builds it.\n", 3, "9.9.3"),
                 ("Gradle `9.9.3` builds it.\n", 3, "9.9.3"), ("built by gradle 9.9.3\n", 3, "9.9.3"),
                 ("Gradle 9.9 builds it.\n", 3, "9.9"), ("built by Gradle\n9.9.3 today\n", 4, "9.9.3"))
        for text, line, stated in stale:
            with self.subTest(text=text):
                self.write(gate.STATUS, f"# Status\n\n{text}")
                self.assertEqual([self.expected(line, stated)], self.mentions())

    def test_the_version_of_the_wrapper_is_accepted_in_the_same_writings(self):
        for text in ("Docker 29 with Gradle 9.9.4.\n", "Gradle **9.9.4** builds it.\n", "Gradle `9.9.4` builds it.\n",
                     "built by gradle 9.9.4\n", "built by Gradle\n9.9.4 today\n"):
            with self.subTest(text=text):
                self.write(gate.STATUS, f"# Status\n\n{text}")
                self.assertEqual([], self.mentions())

    def test_the_version_of_another_tool_is_not_read(self):
        for text in ("Gradle / IntelliJ Platform 2026.1\n", "Gradle, Java 21\n", "IntelliJ Platform Gradle Plugin 2.6.0\n",
                     "(`build.gradle.kts`) et `gson-2.14.0.jar`\n", "Gradle:\n\n9.9.3 is a number of its own\n"):
            with self.subTest(text=text):
                self.write(gate.STATUS, f"# Status\n\n{text}")
                self.assertEqual([], self.mentions())

    def test_a_missing_document_is_refused(self):
        (self.root / gate.CODE_AUDIT).unlink()
        self.assertIn(f"{gate.CODE_AUDIT} is missing: the Gradle versions it states cannot be checked",
                      gate.check(self.root)[0])


class TemurinMentionTest(unittest.TestCase):
    """Rule 15: a Temurin major written in a current document is the Java baseline of the product."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        for relative in gate.MAVEN_DOCUMENTS:
            self.write(relative, "# Page\n\nThe images start from the Java baseline of the root POM.\n")

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_temurin_mentions(self.root, "21")[0]

    def test_documents_without_a_temurin_major_are_accepted(self):
        self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def test_a_status_line_on_another_temurin_major_is_refused(self):
        self.write(gate.STATUS, "# Status\n\n- le Dockerfile MCP local utilise une base Temurin 25 JRE par digest.\n")
        self.assertEqual([f"{gate.STATUS}:3 states Temurin 25; the POM compiles for 21: write Temurin 21"],
                         self.failures())

    def test_a_policy_on_another_temurin_major_in_bold_is_refused(self):
        self.write(gate.POLICY, "- Java support: Temurin **25** (LTS) receives updates until at least **2031-09**.\n")
        self.assertEqual([f"{gate.POLICY}:1 states Temurin 25; the POM compiles for 21: write Temurin 21"],
                         self.failures())

    def test_an_image_reference_on_another_major_is_refused(self):
        self.write(gate.DOCKER_RUNTIME, "The image starts from `eclipse-temurin:25.0.1_8-jre-noble`.\n")
        self.assertEqual([f"{gate.DOCKER_RUNTIME}:1 states Temurin 25; the POM compiles for 21: write Temurin 21"],
                         self.failures())

    def test_the_same_lines_on_the_baseline_are_accepted(self):
        self.write(gate.STATUS, "- le Dockerfile MCP local utilise une base Temurin 21 JRE par digest.\n")
        self.write(gate.POLICY, "- Java support: Temurin **21** (LTS) receives updates until at least **2029-12**.\n")
        self.write(gate.DOCKER_RUNTIME, "The image starts from `eclipse-temurin:21.0.13.1_2-jre-noble`.\n")
        self.assertEqual(([], 3), gate.check_temurin_mentions(self.root, "21"))

    def test_temurin_without_a_major_is_ignored(self):
        self.write(gate.SUPPLY_CHAIN, "| `docker` | l'image de base Temurin (le majeur suit `maven.compiler.release`) |\n"
                                      "Docker Hub refused `eclipse-temurin` and `golang`.\n")
        self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def assert_major(self, written: str, line: int = 1) -> None:
        """``written`` holds one ``{}``: refused at ``line`` with 25, accepted and counted with 21."""
        with self.subTest(written=written):
            self.write(gate.STATUS, written.format("25") + "\n")
            self.assertEqual([f"{gate.STATUS}:{line} states Temurin 25; the POM compiles for 21: write Temurin 21"],
                             self.failures())
            self.write(gate.STATUS, written.format("21") + "\n")
            failures, agreeing = gate.check_temurin_mentions(self.root, "21")
            self.assertEqual([], failures)
            self.assertGreaterEqual(agreeing, 1, "the accepted form is read, not ignored")

    def test_a_major_is_read_whatever_the_case(self):
        for written in ("base temurin {} JRE", "base TEMURIN {}", "`Eclipse-Temurin:{}`"):
            self.assert_major(written)

    def test_a_major_after_a_hyphen_is_read(self):
        for written in ("base Temurin-{}.", "`temurin-{}-jre`"):
            self.assert_major(written)

    def test_a_major_after_jdk_or_jre_is_read(self):
        for written in ("Temurin JDK {} en CI", "Temurin JRE {} dans l'image", "temurin-jdk-{}", "Temurin JDK **{}**"):
            self.assert_major(written)

    def test_a_major_between_backticks_or_in_bold_is_read(self):
        for written in ("Temurin `{}`", "Temurin **`{}`**", "Temurin __{}__", "`Temurin` {}", "**Temurin** **{}**",
                        "`eclipse-temurin` {}"):
            self.assert_major(written)

    def test_a_major_on_the_next_line_is_read_and_named_by_its_own_line(self):
        for written in ("Une base Temurin\n{} JRE.", "- une base Temurin\n  {} JRE.", "> une base Temurin\n> `{}`.",
                        "Une base Temurin JDK\n{}."):
            self.assert_major(written, line=2)
        self.assert_major("Temurin 21 ou\n{} selon l'image", line=2)

    def test_the_second_major_of_an_enumeration_is_read(self):
        for written in ("Temurin 21 ou {}", "Temurin 21/{}", "Temurin 21 et {} selon l'image", "Temurin 21, {}.",
                        "Temurin 21 or {}", "Temurin 21 and {}", "Temurin **21** ou **{}**", "Temurin 21 JDK ou {} JRE",
                        "Temurin 21 ou JDK {}", "Temurin 21, 21 ou {}", "Temurin 21.0.13 ou {}", "eclipse-temurin:21 / {}"):
            self.assert_major(written)

    def test_every_stale_major_of_an_enumeration_is_named(self):
        self.write(gate.STATUS, "Temurin 17, 21 ou 25, puis Temurin 25.\n")
        self.assertEqual([f"{gate.STATUS}:1 states Temurin {major}; the POM compiles for 21: write Temurin 21"
                          for major in ("17", "25")], self.failures())

    def test_an_unrelated_number_after_the_baseline_is_not_read(self):
        for written in ("Temurin 21, 25 octobre 2026", "Temurin 21 et 25 October 2026", "Temurin 21, 2029-12", "Temurin 21, 25/12/2026",
                        "Temurin 21 et 12 mois", "Temurin 21, 24.04", "Temurin 21/24.04", "Temurin 21, Maven 3.9.16",
                        "Temurin 21 et 64 bits", "Temurin 21, 95 % des cas", "Temurin 21 sur Ubuntu 24.04",
                        "Temurin **21** (LTS) until **2029-12**, **12 months** before", "Temurin 21 et 3 images", "Temurin 21\n\n25"):
            with self.subTest(written=written):
                self.write(gate.STATUS, written + "\n")
                self.assertEqual(([], 1), gate.check_temurin_mentions(self.root, "21"))

    def test_an_unrelated_number_after_temurin_alone_is_not_read(self):
        for written in ("Temurin, 25 images", "Temurin\n\n25 images", "Temurin 2029-12", "Temurin\n25 octobre 2026", "Temurin 25/12/2026",
                        "Les images de Temurin\n1. Construire", "1. Installer Temurin\n2. Construire",
                        "1. Installer Temurin\n2) Construire", "Temurin " + "*" * 40 + "25", "- Temurin\n- 25 images", "Temurin et Maven 3.9.16"):
            with self.subTest(written=written):
                self.write(gate.STATUS, written + "\n")
                self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def test_the_number_of_the_next_list_item_is_not_read(self):
        for item in ("9. Construire", "10. Construire", "12. element", "25. Point suivant", "25) Point suivant"):
            for before in ("Liste des paquets Temurin{}", "11. Installer Temurin{}", "11. Installer **Temurin**{}", "Temurin JDK{}"):
                for line_break in ("\n", "\n   ", "\n> ", "\n  > "):
                    with self.subTest(item=item, before=before, line_break=line_break):
                        self.write(gate.STATUS, before.format(line_break + item) + "\n")
                        self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def test_the_number_of_the_next_list_item_is_not_the_end_of_an_enumeration(self):
        for written in ("11. Temurin 21,\n12. Construire", "11. Temurin 21 et\n   12. Construire", "> 11. Temurin 21,\n> 12. Construire"):
            with self.subTest(written=written):
                self.write(gate.STATUS, written + "\n")
                self.assertEqual(([], 1), gate.check_temurin_mentions(self.root, "21"))

    def test_a_major_that_ends_a_sentence_on_the_next_line_is_read(self):
        for written in ("Une base Temurin\n{}.", "Une base Temurin\n{}.\n\nSuite.", "> Une base Temurin\n> {}."):
            self.assert_major(written, line=2)

    def test_a_wrapped_major_followed_by_a_sentence_is_a_declared_limit(self):
        """It reads like the number of a list item: the docstring and the specification say so."""
        self.write(gate.STATUS, "Une base Temurin\n25. Puis une autre phrase.\n")
        self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def test_a_month_that_is_also_a_verb_does_not_hide_a_major(self):
        self.assert_major("Temurin {} may be used")

    def test_a_document_outside_the_closed_list_is_not_read(self):
        self.write("docs/user/java-api.md", "Temurin 25\n")
        self.assertEqual(6, len(gate.MAVEN_DOCUMENTS))
        self.assertEqual(([], 0), gate.check_temurin_mentions(self.root, "21"))

    def test_a_missing_document_is_refused(self):
        (self.root / gate.ROADMAP).unlink()
        self.assertEqual([f"{gate.ROADMAP} is missing: the Temurin majors it states cannot be checked"],
                         self.failures())

    def test_the_repository_writes_no_other_temurin_major(self):
        failures, compared = gate.check_temurin_mentions(REPOSITORY, gate.check_java(REPOSITORY)[1])
        self.assertEqual([], failures)
        self.assertGreaterEqual(compared, 1, "the toolchain policy dates the support of its Temurin")

    def test_a_copy_of_the_status_on_another_major_is_refused(self):
        text = (REPOSITORY / gate.STATUS).read_text(encoding="utf-8")
        self.write(gate.STATUS, text + "\n- base Temurin 25 JRE.\n")
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.STATUS}:"), failures[0])
        self.assertTrue(failures[0].endswith("states Temurin 25; the POM compiles for 21: write Temurin 21"), failures[0])


def pom(release: str, enforced: str) -> str:
    return ("<project>\n  <properties>\n"
            f"    <maven.compiler.release>{release}</maven.compiler.release>\n"
            "  </properties>\n  <build><plugins><plugin><configuration><rules>\n"
            f"    <requireJavaVersion><version>{enforced}</version></requireJavaVersion>\n"
            "    <requireMavenVersion><version>[3.9,4.0)</version></requireMavenVersion>\n"
            "  </rules></configuration></plugin></plugins></build>\n</project>\n")


def workflow(*jobs: tuple[str, str]) -> str:
    """One job per (job id, java version), each with one setup-java step."""
    return "jobs:\n" + "".join(
        f"  {job}:\n    steps:\n      - uses: actions/setup-java@abc # v5\n        with:\n"
        f"          distribution: temurin\n          java-version: '{version}'\n" for job, version in jobs)


# The fixtures model a product on a Java other than the plugin's (21), so the closed list of plugin steps is
# exercised; one test covers the product on 21.
POLICY_JAVA = ("### Core\n\n- Java: **27**, enforced as `[27,28)` by Maven Enforcer.\n"
               "- Java support: Temurin **27** receives updates until at least **2031-09**.\n\n"
               "### IntelliJ plugin\n\n- Java: **21**.\n")


class JavaBaselineTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.POM, pom("27", "[27,28)"))
        self.write(gate.POLICY, POLICY_JAVA)
        self.write(gate.AGENTS, "| Noyau, CLI, MCP, stockage, providers | Java **27**, Maven **3.9+** |\n"
                                "| Plugin `minos-intellij` | Java **21**, Gradle **9.8.1** |\n")
        self.write(gate.OPENSPEC_CONFIG, "context: |\n  - Noyau, CLI, MCP, stockage, providers : Java 27 et Maven 3.9.x\n"
                                         "  - Plugin minos-intellij : Java 21\n")
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", workflow(("verify", "27")))
        self.write(f"{gate.WORKFLOWS}/intellij-plugin.yml", workflow(("plugin", "21"), ("windows-ownership", "21")))
        self.write("docker/Dockerfile.mcp", "# syntax=docker/dockerfile:1\nFROM eclipse-temurin:27.0.1_1-jre@sha256:" + "a" * 64 + "\n")

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_java(self.root)[0]

    def test_a_tree_in_agreement_with_its_pom_is_accepted(self):
        failures, version, compared = gate.check_java(self.root)
        self.assertEqual([], failures)
        self.assertEqual("27", version)
        self.assertEqual(9, compared, "enforcer, three workflow steps, one image, policy (version and support), AGENTS.md, openspec config")

    def test_a_workflow_left_on_the_previous_java_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", workflow(("verify", "26")))
        self.assertEqual([f"{gate.WORKFLOWS}/pr-ci.yml:7 installs Java 26, the POM compiles for 27"], self.failures())

    def test_an_enforcer_left_on_the_previous_java_is_refused(self):
        self.write(gate.POM, pom("27", "[26,27)"))
        self.assertEqual([f"{gate.POM} enforces Java [26,27), the POM compiles for 27 (expected [27,28))"], self.failures())

    def test_a_widened_enforcer_range_is_refused(self):
        self.write(gate.POM, pom("27", "[27,29)"))
        self.assertEqual([f"{gate.POM} enforces Java [27,29), the POM compiles for 27 (expected [27,28))"], self.failures())

    def test_an_image_left_on_the_previous_java_is_refused(self):
        self.write("docker/Dockerfile.mcp", "FROM eclipse-temurin:26.0.2_12-jre@sha256:" + "b" * 64 + "\n")
        self.assertEqual(["docker/Dockerfile.mcp:1 is built on eclipse-temurin 26, the POM compiles for 27"], self.failures())

    def test_a_policy_without_an_end_of_support_date_is_refused(self):
        self.write(gate.POLICY, "### Core\n\n- Java: **27**, enforced as `[27,28)` by Maven Enforcer.\n")
        self.assertEqual([f"{gate.POLICY} does not date the end of support of the Java baseline "
                          "(expected `Java support: ... **27** ... until [at least] **YYYY-MM**`)"], self.failures())

    def test_a_support_line_about_another_java_is_refused(self):
        self.write(gate.POLICY, POLICY_JAVA.replace("Temurin **27**", "Temurin **26**"))
        self.assertEqual([f"{gate.POLICY} dates the support of Java 26, the POM compiles for 27"], self.failures())

    def test_a_policy_that_states_another_java_is_refused(self):
        self.write(gate.POLICY, POLICY_JAVA.replace("- Java: **27**, enforced as `[27,28)`", "- Java: **26**, enforced as `[26,27)`"))
        self.assertEqual([f"{gate.POLICY} states Java 26 enforced as [26,27), the POM compiles for 27"], self.failures())

    def test_an_agents_file_or_an_openspec_config_with_another_java_is_refused(self):
        self.write(gate.AGENTS, "| Noyau, CLI, MCP, stockage, providers | Java **26**, Maven **3.9+** |\n")
        self.write(gate.OPENSPEC_CONFIG, "  - Noyau, CLI, MCP, stockage, providers : Java 26 et Maven 3.9.x\n")
        self.assertEqual([f"{gate.AGENTS} states Java 26 for the product, the POM compiles for 27",
                          f"{gate.OPENSPEC_CONFIG} states Java 26 for the product, the POM compiles for 27"], self.failures())

    def test_a_file_that_no_longer_states_the_java_baseline_is_refused(self):
        self.write(gate.AGENTS, "| Plugin `minos-intellij` | Java **21** |\n")
        self.assertEqual([f"{gate.AGENTS} does not state the Java baseline of the product"], self.failures())

    def test_the_plugin_steps_in_java_21_are_accepted_by_a_closed_list(self):
        self.assertIn(("intellij-plugin.yml", "plugin"), gate.PLUGIN_JAVA_STEPS)
        self.assertEqual([], self.failures())

    def test_a_product_on_the_java_of_the_plugin_has_no_closed_list_to_keep(self):
        self.write(gate.POM, pom("21", "[21,22)"))
        self.write(gate.POLICY, POLICY_JAVA.replace("**27**", "**21**").replace("[27,28)", "[21,22)"))
        self.write(gate.AGENTS, "| Noyau, CLI, MCP, stockage, providers | Java **21**, Maven **3.9+** |\n")
        self.write(gate.OPENSPEC_CONFIG, "  - Noyau, CLI, MCP, stockage, providers : Java 21 et Maven 3.9.x\n")
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", workflow(("verify", "21")))
        self.write("docker/Dockerfile.mcp", "FROM eclipse-temurin:21.0.12.1_1-jre@sha256:" + "a" * 64 + "\n")
        self.assertEqual([], self.failures())
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", workflow(("verify", "25")))
        self.assertEqual([f"{gate.WORKFLOWS}/pr-ci.yml:7 installs Java 25, the POM compiles for 21"], self.failures())

    def test_java_21_outside_the_closed_list_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", workflow(("verify", "21")))
        self.assertEqual([f"{gate.WORKFLOWS}/pr-ci.yml:7 installs Java 21, the POM compiles for 27"], self.failures())

    def test_a_second_java_21_step_in_a_listed_job_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/intellij-plugin.yml",
                   workflow(("plugin", "21")) + "      - uses: actions/setup-java@abc # v5\n        with:\n          java-version: '21'\n")
        self.assertEqual([f"{gate.WORKFLOWS}/intellij-plugin.yml job `plugin` installs Java 21 in 2 steps, "
                          "the closed list of plugin steps allows 1"], self.failures())

    def test_a_plugin_job_raised_above_21_without_the_list_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/intellij-plugin.yml", workflow(("plugin", "22")))
        self.assertEqual([f"{gate.WORKFLOWS}/intellij-plugin.yml:7 installs Java 22, the POM compiles for 27"], self.failures())

    def test_an_upgrade_qualification_installs_no_other_java_than_the_baseline(self):
        for name, job in (("docker-upgrade-qualification.yml", "real-docker-upgrade"),
                          ("release-promotion-gate.yml", "docker-upgrade-qualification")):
            with self.subTest(workflow=name):
                self.write(f"{gate.WORKFLOWS}/{name}", workflow((job, "27")))
                self.assertEqual([], self.failures())
                self.write(f"{gate.WORKFLOWS}/{name}", workflow((job, "25")))
                self.assertEqual([f"{gate.WORKFLOWS}/{name}:7 installs Java 25, the POM compiles for 27"], self.failures())
                self.write(f"{gate.WORKFLOWS}/{name}", workflow((job, "25"), (job + "-b", "27")))
                self.assertEqual(1, len(self.failures()), "the refusal does not depend on the job name")
                (self.root / gate.WORKFLOWS / name).unlink()

    def test_a_pom_without_a_single_release_is_refused(self):
        self.write(gate.POM, "<project/>\n")
        self.assertEqual([f"{gate.POM} must state exactly one maven.compiler.release, found 0"], self.failures())

    def test_a_missing_pom_is_refused(self):
        (self.root / gate.POM).unlink()
        self.assertEqual([f"{gate.POM} is missing: the Java baseline has no reference"], self.failures())

    def test_the_repository_is_in_agreement_with_its_pom(self):
        failures, version, compared = gate.check_java(REPOSITORY)
        self.assertEqual([], failures)
        self.assertTrue(version)
        self.assertGreaterEqual(compared, 20, "enforcer, product and plugin workflow steps, two images, three documents")

    def test_a_copy_of_the_repository_with_a_raised_release_names_every_place_left_behind(self):
        for relative in (gate.POM, gate.POLICY, gate.AGENTS, gate.OPENSPEC_CONFIG):
            target = self.root / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(REPOSITORY / relative, target)
        for directory in (gate.WORKFLOWS, "docker"):
            shutil.rmtree(self.root / directory)
            shutil.copytree(REPOSITORY / directory, self.root / directory)
        self.assertEqual([], self.failures())
        text = (self.root / gate.POM).read_text(encoding="utf-8")
        self.write(gate.POM, gate.RELEASE.sub("<maven.compiler.release>99</maven.compiler.release>", text))
        failures = self.failures()
        for place in (gate.POM, gate.POLICY, gate.AGENTS, gate.OPENSPEC_CONFIG, "pr-ci.yml", "docker/Dockerfile.mcp:",
                      "docker/Dockerfile.mcp.release:"):
            self.assertTrue(any(place in failure for failure in failures), place)
        self.assertFalse(any("intellij-plugin.yml" in failure for failure in failures), "the plugin stays in Java 21")

    def test_the_whole_gate_reports_both_baselines(self):
        failures, versions, compared = gate.check(REPOSITORY)
        self.assertEqual([], failures)
        self.assertRegex(versions, r"^gradle=\S+, java=\d+$")
        self.assertGreaterEqual(compared, 22)


# Written out, not read from the gate: a page that leaves the list of rule 16 must fail here.
PREREQUISITE_PAGES = ("README.md", "docs/user/installation.md", "docs/user/production-installation.md",
                      "docs/user/troubleshooting.md", "docs/user/docker-runtime.md", "docs/user/mcp.md",
                      "docs/developer/README.md", "docs/developer/testing.md",
                      "docs/developer/runtime-dynamic-intelligence.md", "docs/developer/semantic-hybrid-intelligence.md")
INSTALLATION = "docs/user/installation.md"


class JavaMentionTest(unittest.TestCase):
    """Rule 16: a Java major written in a page that gives a prerequisite is the Java baseline of the product."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.POM, pom("21", "[21,22)"))
        for relative in PREREQUISITE_PAGES:
            self.write(relative, "# Page\n\nThe build needs the Java baseline of the root POM.\n")
        self.unwritten = gate.check(self.root)[2]

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def mentions(self) -> tuple[list[str], int]:
        """(what the whole gate says of the Java majors of the pages, number of majors it found in agreement)."""
        failures, _versions, compared = gate.check(self.root)
        return [failure for failure in failures if " states Java " in failure], compared - self.unwritten

    @staticmethod
    def expected(relative: str, line: int, stated: str = "24") -> str:
        return f"{relative}:{line} states Java {stated}; the POM compiles for 21: write Java 21"

    def assert_major(self, written: str, line: int = 1) -> None:
        """``written`` holds one ``{}``: refused at ``line`` with 24, accepted and counted with 21."""
        with self.subTest(written=written):
            self.write(INSTALLATION, written.format("24") + "\n")
            self.assertEqual(([self.expected(INSTALLATION, line)], 0), self.mentions())
            self.write(INSTALLATION, written.format("21") + "\n")
            self.assertEqual(([], 1), self.mentions(), "the accepted form is read, not ignored")

    def test_a_stale_major_is_refused_and_the_baseline_accepted_in_the_same_writing(self):
        for written in ("JDK     {}.x uniquement", "Java {}", "Java **{}**", "java {}", "JDK `{}`", "**JDK** {}",
                        "_Java_ {}", "un JDK {}.0.1 ;", "(Java {})"):
            self.assert_major(written)

    def test_a_major_on_the_next_line_is_named_by_its_own_line(self):
        for written in ("Le build exige Java\n{} partout", "> un JDK\n> `{}`"):
            self.assert_major(written, line=2)

    def test_every_page_of_the_list_is_read(self):
        for relative in PREREQUISITE_PAGES:
            with self.subTest(page=relative):
                page = (self.root / relative).read_text(encoding="utf-8")
                self.write(relative, page + "Java 24\n")
                self.assertEqual(([self.expected(relative, 4)], 0), self.mentions())
                self.write(relative, page)

    def test_an_unrelated_writing_is_not_read(self):
        for written in ("Java `[21,22)`", "API Java v1", "JavaScript 24", "scip-java            0.13.2", "Java, 24 heures",
                        "openjdk 24", "/usr/lib/jvm/java-24-openjdk-amd64", "1. Installer Java\n2. Construire", "Java\n\n24",
                        "Java 24 mois", "Java 24/12/2026", "Java 100"):
            with self.subTest(written=written):
                self.write(INSTALLATION, written + "\n")
                self.assertEqual(([], 0), self.mentions())

    def test_a_later_version_allowed_after_the_baseline_is_accepted(self):
        self.write(INSTALLATION, "un Java 21 ou plus récent\n")
        self.assertEqual(([], 1), self.mentions())

    def test_the_second_major_of_an_enumeration_is_a_declared_limit(self):
        self.write(INSTALLATION, "Java 21 ou 25\n")
        self.assertEqual(([], 1), self.mentions())

    def test_a_page_outside_the_closed_list_is_not_read(self):
        self.write("docs/developer/quality-gates.md", "Java 24\n")
        self.assertEqual(([], 0), self.mentions())

    def test_a_missing_page_is_refused(self):
        for relative in PREREQUISITE_PAGES:
            with self.subTest(page=relative):
                page = self.root / relative
                content = page.read_text(encoding="utf-8")
                page.unlink()
                self.assertIn(f"{relative} is missing: the Java majors it states cannot be checked", gate.check(self.root)[0])
                self.write(relative, content)

    def test_a_copy_of_the_installation_page_on_another_major_is_refused(self):
        text = (REPOSITORY / INSTALLATION).read_text(encoding="utf-8")
        self.assertIn("JDK     21.x uniquement\n", text)
        self.write(INSTALLATION, text)
        self.assertEqual([], self.mentions()[0])
        self.write(INSTALLATION, text.replace("JDK     21.x uniquement\n", "JDK     24.x uniquement\n", 1))
        line = text[:text.index("JDK     21.x uniquement\n")].count("\n") + 1
        self.assertEqual([self.expected(INSTALLATION, line)], self.mentions()[0])


PLUGIN_BUILD = """buildscript {
    dependencyLocking {
        lockMode = LockMode.STRICT
    }
    configurations.classpath {
        resolutionStrategy.activateDependencyLocking()
    }
}

plugins {
    java
}

// Not lockAllConfigurations(): IDE distributions differ by system.
dependencyLocking {
    lockMode = LockMode.STRICT
    ignoredDependencies.add("idea:*")
}

configurations {
    named("runtimeClasspath") { resolutionStrategy.activateDependencyLocking() }
}

dependencies {
    implementation("com.google.code.gson:gson:2.14.0")
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    intellijPlatform {
        intellijIdea("2026.1")
    }
}
"""

PLUGIN_LOCK = """# This is a Gradle generated file for dependency locking.
com.google.code.gson:gson:2.14.0=compileClasspath,runtimeClasspath
org.junit.jupiter:junit-jupiter:6.1.3=testCompileClasspath,testRuntimeClasspath
empty=
"""


VERIFICATION = """<?xml version="1.0" encoding="UTF-8"?>
<verification-metadata xmlns="https://schema.gradle.org/dependency-verification">
   <configuration>
      <verify-metadata>true</verify-metadata>
      <verify-signatures>false</verify-signatures>
      <trusted-artifacts>
         <trust group="com.jetbrains.intellij.java" reason="IDE build"/>
         <trust group="com.jetbrains.intellij.platform" name="util-jdom" reason="IDE build"/>
         <trust group="^(bundledModule|bundledPlugin|localIde|idea)$" regex="true" reason="IDE distribution"/>
      </trusted-artifacts>
   </configuration>
   <components>
      <component group="com.google.code.gson" name="gson" version="2.14.0">
         <artifact name="gson-2.14.0.jar">
            <sha256 value="%s" origin="Generated by Gradle"/>
         </artifact>
      </component>
   </components>
</verification-metadata>
""" % ("ab" * 32)


class PluginLockTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(gate.PLUGIN_BUILD, PLUGIN_BUILD)
        self.write(gate.PLUGIN_LOCK, PLUGIN_LOCK)
        self.write(gate.PLUGIN_SETTINGS, "rootProject.name = \"plugin\"\n")
        self.write(gate.PLUGIN_BUILDSCRIPT_LOCK, "empty=classpath\n")
        self.write(gate.PLUGIN_VERIFICATION, VERIFICATION)

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_plugin_locks(self.root)[0]

    def test_a_strict_lock_that_agrees_with_the_declarations_is_accepted(self):
        self.assertEqual(([], 2), gate.check_plugin_locks(self.root))

    def test_a_missing_lock_file_is_refused(self):
        for relative in (gate.PLUGIN_LOCK, gate.PLUGIN_BUILDSCRIPT_LOCK):
            (self.root / relative).unlink()
        failures = self.failures()
        self.assertEqual(2, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.PLUGIN_LOCK} is missing"))
        self.assertTrue(failures[1].startswith(f"{gate.PLUGIN_BUILDSCRIPT_LOCK} is missing"))

    def test_a_lock_that_is_not_strict_or_not_activated_is_refused(self):
        for mutated in (PLUGIN_BUILD.replace("LockMode.STRICT", "LockMode.LENIENT", 1),
                        PLUGIN_BUILD.replace("    configurations.classpath {\n        resolutionStrategy."
                                             "activateDependencyLocking()\n    }\n", "")):
            self.write(gate.PLUGIN_BUILD, mutated)
            failures = self.failures()
            self.assertEqual(1, len(failures))
            self.assertIn("does not lock both the build script classpath and the project configurations", failures[0])

    def test_locking_every_configuration_is_refused_but_a_comment_naming_it_is_not(self):
        self.write(gate.PLUGIN_BUILD, PLUGIN_BUILD.replace("    ignoredDependencies.add(\"idea:*\")\n",
                                                           "    ignoredDependencies.add(\"idea:*\")\n    lockAllConfigurations()\n"))
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertIn("locks every configuration (lockAllConfigurations())", failures[0])

    def test_an_ide_distribution_in_the_lock_is_refused(self):
        self.write(gate.PLUGIN_LOCK, PLUGIN_LOCK + "idea:idea:2026.1=compileClasspath\n"
                                                  "com.jetbrains.intellij.idea:ideaIC:2026.1=intellijPlatformDependency\n")
        failures = self.failures()
        self.assertEqual(2, len(failures))
        self.assertIn("locks the IDE distribution com.jetbrains.intellij.idea:ideaIC:2026.1", failures[0])
        self.assertIn("locks the IDE distribution idea:idea:2026.1", failures[1])

    def test_a_declaration_raised_without_its_lock_is_refused(self):
        self.write(gate.PLUGIN_BUILD, PLUGIN_BUILD.replace("gson:2.14.0", "gson:2.15.0"))
        self.assertEqual([f"{gate.PLUGIN_BUILD} declares com.google.code.gson:gson:2.15.0 but {gate.PLUGIN_LOCK} locks "
                          "2.14.0: the lock would ship 2.14.0, run --write-locks"], self.failures())

    def test_a_declaration_missing_from_the_lock_is_refused(self):
        self.write(gate.PLUGIN_BUILD, PLUGIN_BUILD.replace(
            "    implementation(\"com.google.code.gson:gson:2.14.0\")\n",
            "    implementation(\"com.google.code.gson:gson:2.14.0\")\n"
            "    implementation(\"org.apache.commons:commons-lang3:3.18.0\")\n"))
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertIn("declares org.apache.commons:commons-lang3:3.18.0, which", failures[0])

    def test_missing_verification_metadata_is_refused(self):
        (self.root / gate.PLUGIN_VERIFICATION).unlink()
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(f"{gate.PLUGIN_VERIFICATION} is missing"))

    def test_metadata_that_does_not_verify_or_records_no_sum_is_refused(self):
        self.write(gate.PLUGIN_VERIFICATION, VERIFICATION.replace("<verify-metadata>true", "<verify-metadata>false"))
        self.assertIn("does not verify metadata", self.failures()[0])
        self.write(gate.PLUGIN_VERIFICATION, VERIFICATION.replace("<sha256 value=", "<sha1 value="))
        self.assertEqual([f"{gate.PLUGIN_VERIFICATION} records no SHA-256 sum"], self.failures())

    def test_a_trust_outside_the_ide_components_is_refused(self):
        for trust in ('<trust group="com.google.code.gson"/>', '<trust group=".*" regex="true"/>',
                      '<trust group="com.jetbrains.intellij.java" version="261.1"/>'):
            self.write(gate.PLUGIN_VERIFICATION, VERIFICATION.replace(
                "</trusted-artifacts>", f"   {trust}\n      </trusted-artifacts>"))
            failures = self.failures()
            self.assertEqual(1, len(failures), trust)
            self.assertIn(f"trusts {trust}, outside the IDE components", failures[0])

    def test_the_repository_locks_its_plugin_dependencies(self):
        failures, agreeing = gate.check_plugin_locks(REPOSITORY)
        self.assertEqual([], failures)
        self.assertGreaterEqual(agreeing, 3)


BUILD = gate.PLUGIN_BUILD
SETTINGS = gate.PLUGIN_SETTINGS
LOCK = gate.PLUGIN_BUILDSCRIPT_LOCK
PLATFORM = 'id("org.jetbrains.intellij.platform") version "2.19.0"'

GRADLE_PLUGINS = f"""// A plugin named in a comment, id("com.example.old") version "1.0", is not declared.
buildscript {{
    repositories {{ maven("https://example.org/a//b") }}
}}

plugins {{
    java
    `java-library`
    id("jacoco")
    {PLATFORM}
    /* id("com.example.older") version "0.9" */
    id("com.github.spotbugs") version "6.5.15" apply false // audit only
}}
"""

GRADLE_LOCK = """# This is a Gradle generated file for dependency locking.
com.example:platform-bom:1.0=classpath
com.github.spotbugs.snom:spotbugs-gradle-plugin:6.5.15=classpath
com.github.spotbugs:com.github.spotbugs.gradle.plugin:6.5.15=classpath
org.jetbrains.intellij.platform:org.jetbrains.intellij.platform.gradle.plugin:2.19.0=classpath
empty=
"""


def component(coordinate: str, extension: str = "pom", value: str = "ab" * 32) -> str:
    group, name, version = coordinate.split(":")
    return (f'<component group="{group}" name="{name}" version="{version}"><artifact name="{name}-{version}.{extension}">'
            f'<sha256 value="{value}" origin="Generated by Gradle"/></artifact></component>\n')


def metadata(*components: str) -> str:
    return VERIFICATION.replace("   </components>", "".join(components) + "   </components>")


SPOTBUGS = component("com.github.spotbugs.snom:spotbugs-gradle-plugin:6.5.15", "jar")
COMPONENTS = (component("com.example:platform-bom:1.0"), SPOTBUGS,
              component("com.github.spotbugs:com.github.spotbugs.gradle.plugin:6.5.15"),
              component("org.jetbrains.intellij.platform:org.jetbrains.intellij.platform.gradle.plugin:2.19.0"))


class GradlePluginLockTest(unittest.TestCase):
    """Rule 11 for the Gradle plugins: declaration, build script lock and SHA-256 sums agree."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(BUILD, GRADLE_PLUGINS)
        self.write(SETTINGS, "pluginManagement {\n    repositories { mavenCentral() }\n}\n")
        self.write(LOCK, GRADLE_LOCK)
        self.write(gate.PLUGIN_VERIFICATION, metadata(*COMPONENTS))

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check_gradle_plugins(self.root)[0]

    def assert_refused(self, *expected: str) -> None:
        failures = self.failures()
        self.assertEqual(len(expected), len(failures), failures)
        for start, failure in zip(expected, failures):
            self.assertTrue(failure.startswith(start), failure)

    def declare(self, written: str) -> None:
        self.write(BUILD, GRADLE_PLUGINS.replace(PLATFORM, written))

    def test_plugins_at_their_locked_version_are_accepted(self):
        self.assertEqual(([], 2), gate.check_gradle_plugins(self.root))

    def test_a_plugin_raised_without_its_lock_is_refused(self):
        self.declare(PLATFORM.replace("2.19.0", "2.20.1"))
        self.assertEqual([f"{BUILD}:10 declares the Gradle plugin org.jetbrains.intellij.platform at 2.20.1 but {LOCK} "
                          "locks 2.19.0: run --write-locks"], self.failures())

    def test_a_lock_changed_without_its_declaration_is_refused(self):
        self.write(LOCK, GRADLE_LOCK.replace("spotbugs.gradle.plugin:6.5.15", "spotbugs.gradle.plugin:6.5.13"))
        self.assert_refused(f"{BUILD}:12 declares the Gradle plugin com.github.spotbugs at 6.5.15 but {LOCK} locks 6.5.13",
                            f"{LOCK} locks com.github.spotbugs:com.github.spotbugs.gradle.plugin:6.5.13, of which "
                            f"{gate.PLUGIN_VERIFICATION} records no SHA-256 sum")

    def test_a_plugin_locked_at_two_versions_is_refused(self):
        self.write(LOCK, GRADLE_LOCK + "com.github.spotbugs:com.github.spotbugs.gradle.plugin:6.5.13=other\n")
        self.assertIn(f"but {LOCK} locks 6.5.13, 6.5.15", self.failures()[0])

    def test_a_plugin_missing_from_the_lock_is_refused(self):
        self.declare(PLATFORM + '\n    id("com.example.unlocked") version "1.0"')
        self.assert_refused(f"{BUILD}:11 declares the Gradle plugin com.example.unlocked at 1.0, which {LOCK} does not lock")

    def test_a_plugin_of_the_settings_is_compared_with_the_same_lock(self):
        self.write(SETTINGS, 'pluginManagement {\n    plugins {\n        id("com.github.spotbugs") version "6.5.15"\n    }\n}\n')
        self.assertEqual(([], 3), gate.check_gradle_plugins(self.root))
        self.write(SETTINGS, 'pluginManagement {\n    plugins {\n        id("com.github.spotbugs") version "6.5.13"\n    }\n}\n'
                             'plugins { id("com.example.unlocked") version "1.0" }\n')
        self.assert_refused(f"{SETTINGS}:3 declares the Gradle plugin com.github.spotbugs at 6.5.13 but",
                            f"{SETTINGS}:6 declares the Gradle plugin com.example.unlocked at 1.0, which")

    def test_the_other_kotlin_forms_of_a_version_are_compared(self):
        for written in ('id("org.jetbrains.intellij.platform").version("{}")', 'id( "org.jetbrains.intellij.platform" ) version("{}")',
                        'id("org.jetbrains.intellij.platform")\n        .version("{}")\n        .apply(false)',
                        'id("org.jetbrains.intellij.platform") version "{}";', 'id("org.jetbrains.intellij.platform") version\n "{}"'):
            with self.subTest(written=written):
                self.declare(written.format("2.19.0"))
                self.assertEqual(([], 2), gate.check_gradle_plugins(self.root))
                self.declare(written.format("2.20.1"))
                self.assert_refused(f"{BUILD}:10 declares the Gradle plugin org.jetbrains.intellij.platform at 2.20.1 but")

    def test_the_kotlin_shorthand_is_compared_under_its_full_id(self):
        self.declare(PLATFORM + '\n    kotlin("jvm") version "2.4.21"')
        self.assert_refused(f"{BUILD}:11 declares the Gradle plugin org.jetbrains.kotlin.jvm at 2.4.21, which")

    def test_a_declaration_the_gate_cannot_read_is_refused(self):
        for written in ("alias(libs.plugins.platform)", 'id("org.jetbrains.intellij.platform") version platformVersion',
                        'id("org.jetbrains.intellij.platform") version "$platform"', 'id("org.jetbrains.intellij.platform")',
                        'id(platformId) version "2.19.0"', 'id("org.jetbrains.intellij.platform") version "2.19.0" apply maybe',
                        'if (audit) { id("org.jetbrains.intellij.platform") version "2.19.0" }'):
            with self.subTest(written=written):
                self.declare(written)
                self.assert_refused(f"{BUILD}:10 declares a Gradle plugin in a form this gate does not read: {written}")

    def test_a_missing_or_unclosed_plugins_block_is_refused(self):
        self.write(BUILD, GRADLE_PLUGINS.replace("plugins {", "dependencies {"))
        self.assertEqual([f"{BUILD} has no `plugins` block: its Gradle plugins cannot be compared with {LOCK}"], self.failures())
        self.write(BUILD, GRADLE_PLUGINS.rstrip().removesuffix("}"))
        self.assertEqual([f"{BUILD}:6 opens a `plugins` block that is not closed"], self.failures())

    def test_a_missing_file_is_refused(self):
        for relative in (BUILD, SETTINGS, LOCK, gate.PLUGIN_VERIFICATION):
            with self.subTest(missing=relative):
                self.setUp()
                (self.root / relative).unlink()
                self.assertTrue(any(failure.startswith(f"{relative} is missing")
                                    for failure in gate.check_plugin_locks(self.root)[0]))

    def test_a_lock_line_the_gate_cannot_read_is_refused(self):
        self.write(LOCK, GRADLE_LOCK.replace("com.example:platform-bom:1.0=classpath", "com.example:platform-bom"))
        self.assertEqual([f"{LOCK}:2 is not a `group:name:version=configurations` line: com.example:platform-bom"],
                         self.failures())

    def test_a_locked_coordinate_without_a_sum_is_refused(self):
        coordinate = "com.github.spotbugs.snom:spotbugs-gradle-plugin:6.5.15"
        older = component(coordinate.replace("6.5.15", "6.5.13"), "jar")
        for written in ("", older, SPOTBUGS.replace("ab" * 32, "ab"), SPOTBUGS.replace("<sha256 ", "<sha1 "),
                        f"<!-- {SPOTBUGS} -->"):
            with self.subTest(written=written):
                self.write(gate.PLUGIN_VERIFICATION, metadata(*(COMPONENTS[:1] + (written,) + COMPONENTS[2:])))
                self.assertEqual([f"{LOCK} locks {coordinate}, of which {gate.PLUGIN_VERIFICATION} records no SHA-256 sum: "
                                  "run --write-verification-metadata sha256"], self.failures())

    def test_a_coordinate_whose_only_sum_is_the_one_of_its_pom_or_module_is_accepted(self):
        for extension in ("pom", "module"):
            with self.subTest(extension=extension):
                self.write(gate.PLUGIN_VERIFICATION, metadata(component("com.example:platform-bom:1.0", extension), *COMPONENTS[1:]))
                self.assertEqual([], self.failures())

    def test_metadata_that_is_not_readable_xml_is_refused(self):
        self.write(gate.PLUGIN_VERIFICATION, metadata(*COMPONENTS).replace("</components>", ""))
        self.assert_refused(f"{gate.PLUGIN_VERIFICATION} is not readable XML")

    def copy_the_repository(self) -> None:
        for relative in (BUILD, SETTINGS, LOCK, gate.PLUGIN_LOCK, gate.PLUGIN_VERIFICATION):
            self.write(relative, (REPOSITORY / relative).read_text(encoding="utf-8"))

    def replaced(self, relative: str, old: str, new: str) -> None:
        text = (self.root / relative).read_text(encoding="utf-8")
        self.assertIn(old, text)
        self.write(relative, text.replace(old, new))

    def test_a_copy_of_the_repository_with_a_partial_raise_is_refused(self):
        text = (REPOSITORY / BUILD).read_text(encoding="utf-8")
        version = text.split('id("com.github.spotbugs") version "')[1].split('"')[0]
        declaration = 'id("com.github.spotbugs") version "{}"'.format
        self.copy_the_repository()
        self.assertEqual([], gate.check_plugin_locks(self.root)[0])
        self.replaced(BUILD, declaration(version), declaration("99.0"))
        self.assertEqual(1, len(gate.check_plugin_locks(self.root)[0]), "declaration without its lock")
        self.replaced(LOCK, f":{version}=", ":99.0=")
        failures = gate.check_plugin_locks(self.root)[0]
        self.assertEqual(2, len(failures), "lock without its sums: the marker and the implementation")
        self.assertTrue(all("records no SHA-256 sum" in failure for failure in failures), failures)

    def test_the_repository_declares_no_plugin_outside_its_lock(self):
        failures, agreeing = gate.check_gradle_plugins(REPOSITORY)
        self.assertEqual([], failures)
        self.assertGreaterEqual(agreeing, 3)


if __name__ == "__main__":
    unittest.main()
