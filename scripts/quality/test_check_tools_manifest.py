#!/usr/bin/env python3
"""Self-test of check-tools-manifest.py: one witness per way the tools description can drift."""
from __future__ import annotations

import hashlib
import importlib.util
import json
import re
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-tools-manifest.py"
_SPEC = importlib.util.spec_from_file_location("check_tools_manifest", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

TOOL_BYTES = b"pinned tool"
TOOL_SHA = hashlib.sha256(TOOL_BYTES).hexdigest()
OTHER_SHA = hashlib.sha256(b"something else").hexdigest()
TREE_BYTES = b"assembled tree"
TREE_SHA = hashlib.sha256(TREE_BYTES).hexdigest()


def catalog(sha: str = TOOL_SHA) -> dict:
    return {
        "formatVersion": 1,
        "providers": [
            {"id": "scip-java", "version": "1.0.0", "license": "Apache-2.0",
             "dockerArgs": {"version": "SCIP_JAVA_VERSION"}, "components": ["maven", "classpath"]},
            {"id": "scip-go", "version": "2.0.0", "license": "Apache-2.0",
             "dockerArgs": {"version": "SCIP_GO_VERSION"}, "components": []},
        ],
        "artifacts": [
            {"id": "maven", "platform": "any", "version": "3.9.16", "format": "zip",
             "url": "https://repo.example/maven.zip", "sha256": sha, "sizeBytes": len(TOOL_BYTES),
             "license": "Apache-2.0", "embedded": True, "payload": "artifacts/maven-3.9.16-any.zip",
             "dockerArgs": {"version": "MAVEN_VERSION", "sha256": "MAVEN_ZIP_SHA256"}},
        ],
        "assembled": [
            {"id": "classpath", "platform": "windows-x64", "provider": "scip-java", "version": "1.0.0",
             "recipe": "coursier-fetch", "coordinate": "org.example:classpath:1.0.0",
             "lock": "classpath.lock.json", "license": "Apache-2.0", "embedded": True,
             "payload": "assembled/classpath-1.0.0-windows-x64.zip"},
        ],
    }


def lock(version: str = "1.0.0", coordinate: str = "org.example:classpath:1.0.0", jars=None) -> dict:
    if jars is None:
        jars = [{"name": f"classpath-{version}.jar", "size": 10, "sha256": TOOL_SHA},
                {"name": "dependency-2.jar", "size": 20, "sha256": OTHER_SHA}]
    return {"coordinate": coordinate, "version": version, "jars": jars}


def inventory(sdk: str = "${dotnet_sdk_version}", toolchain: str = "${go_toolchain_version}",
              runtime: str = "Node ${node_runtime_version}") -> str:
    """The RUN instruction that writes the provider inventory, shaped like the one of the release Dockerfile."""
    return ('RUN set -eux; \\\n'
            '    go_toolchain_version="$(go env GOVERSION)"; \\\n'
            "    printf '%s\\n' \\\n"
            "      '{' \\\n"
            f'      "    {{\\"id\\":\\"scip-typescript\\",\\"version\\":\\"${{SCIP_TYPESCRIPT_VERSION}}\\",\\"runtime\\":\\"{runtime}\\"}}," \\\n'
            f'      "    {{\\"id\\":\\"scip-dotnet\\",\\"sdk\\":\\"{sdk}\\"}}," \\\n'
            f'      "    {{\\"id\\":\\"scip-go\\",\\"version\\":\\"${{SCIP_GO_VERSION}}\\",\\"toolchain\\":\\"{toolchain}\\"}}" \\\n'
            "      '}' > /opt/minos/provider-evidence/provider-inventory.json\n")


# The RUN instruction that verifies the archive pinned by MAVEN_ZIP_SHA256, shaped like the one of the release Dockerfile:
# two mirrors, a partial file removed between them, the check, then the use of the archive.
MAVEN_CHECK = "    printf '%s  %s\\n' \"${MAVEN_ZIP_SHA256}\" \"/tmp/${maven_archive}\" | sha256sum -c -; \\\n"
MAVEN_UNZIP = '    unzip -q "/tmp/${maven_archive}" -d /opt; \\\n'
MAVEN_RUN = ('RUN set -eux; \\\n'
             '    maven_archive="apache-maven-${MAVEN_VERSION}-bin.zip"; \\\n'
             '    for maven_url in "https://one.example/${maven_archive}" "https://two.example/${maven_archive}"; do \\\n'
             '      if curl --continue-at - -fsSLo "/tmp/${maven_archive}" \\\n'
             '        "${maven_url}"; then \\\n'
             '        break; \\\n'
             '      fi; \\\n'
             '      rm -f "/tmp/${maven_archive}"; \\\n'
             '    done; \\\n'
             + MAVEN_CHECK + MAVEN_UNZIP +
             '    rm -f "/tmp/${maven_archive}"\n')


def cs_run(checked: str = "/tmp/cs.gz", before_check: str = "") -> str:
    """A RUN instruction shaped like the Coursier one: literal paths, one download, one check."""
    return ('RUN set -eux; \\\n'
            '    curl -fsSLo /tmp/cs.gz "https://one.example/${MAVEN_VERSION}/cs.gz"; \\\n'
            f"{before_check}"
            f"    printf '%s  %s\\n' \"${{MAVEN_ZIP_SHA256}}\" {checked} | sha256sum -c -; \\\n"
            '    gunzip /tmp/cs.gz\n')


def dockerfile(sha: str = TOOL_SHA, maven: str = "3.9.16", java: str = "1.0.0", extra: str = "",
               inventory_block: str | None = None, maven_run: str = MAVEN_RUN) -> str:
    return (f"FROM eclipse-temurin:24@sha256:{'a' * 64}\nARG MAVEN_VERSION={maven}\nARG MAVEN_ZIP_SHA256={sha}\n"
            f"ARG SCIP_JAVA_VERSION={java}\nARG SCIP_GO_VERSION=2.0.0\n{maven_run}{extra}"
            f"{inventory() if inventory_block is None else inventory_block}")


def node(platform: str, version: str) -> dict:
    return {"id": "nodejs", "platform": platform, "version": version, "format": "zip",
            "url": f"https://nodejs.example/node-v{version}-{platform}.zip", "sha256": OTHER_SHA,
            "sizeBytes": 1, "license": "MIT", "embedded": False}


PROVIDER_CATALOG = '''
public static final String SCIP_GO_VERSION = "2.0.0";
public static final String SCIP_PYTHON_VERSION = "0.1";
public static final String SCIP_CLANG_VERSION = "0.1";
public static final String SCIP_DOTNET_VERSION = "0.1";
public static final String RUST_ANALYZER_SCIP_VERSION = "0.1";
return new IndexerDescriptor("scip-java", "1.0.0", "scip-java");
return new IndexerDescriptor("scip-typescript", "0.4.0", "scip-typescript");
'''


class CheckToolsManifestTest(unittest.TestCase):

    def tree(self, directory: Path, **overrides) -> Path:
        files = {
            str(gate.CATALOG): json.dumps(overrides.get("catalog", self.minimal_catalog())),
            str(gate.DOCKERFILE): overrides.get("dockerfile", dockerfile()),
            str(gate.PROVIDER_CATALOG): overrides.get("provider_catalog", self.minimal_provider_catalog()),
            str(gate.MANAGER): 'SCIP_JAVA_VERSION = "1.0.0"; SCIP_TYPESCRIPT_VERSION = "0.4.0";',
            str(gate.JAVA_SOURCES / "Other.java"): overrides.get("java", "class Other { }"),
            str(gate.BUILD_SCRIPT): "python build-embedded-tools.py",
            str(gate.PAYLOAD_BUILDER): "reads embedded-tools.json",
            str(gate.SYNC_SCRIPT): "reads embedded-tools.json",
        }
        if overrides.get("lock", True) is not None:
            files[str(gate.CATALOG.parent / "classpath.lock.json")] = json.dumps(overrides.get("lock", lock()))
        for name, content in files.items():
            path = directory / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(content, encoding="utf-8")
        return directory

    @staticmethod
    def minimal_catalog() -> dict:
        value = catalog()
        # The gate expects every provider of ScipIndexerCatalog; the fixture catalogue carries them all.
        for provider_id, version in (("scip-python", "0.1"), ("scip-clang", "0.1"), ("scip-dotnet", "0.1"),
                                     ("rust-analyzer-scip", "0.1"), ("scip-typescript", "0.4.0")):
            value["providers"].append({"id": provider_id, "version": version, "license": "MIT", "components": []})
        return value

    @staticmethod
    def minimal_provider_catalog() -> str:
        return PROVIDER_CATALOG

    def run_gate(self, distribution=None, variant: str = "full", **overrides) -> list[str]:
        with tempfile.TemporaryDirectory() as directory:
            root = self.tree(Path(directory), **overrides)
            if callable(distribution):
                distribution = distribution(root)
            failures, _ = gate.check(root, distribution, variant)
            return failures

    def test_a_consistent_tree_passes(self):
        self.assertEqual([], self.run_gate())

    def test_a_dockerfile_hash_that_differs_from_the_catalogue_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(sha=OTHER_SHA))
        self.assertTrue(any("MAVEN_ZIP_SHA256" in failure for failure in failures), failures)

    def test_a_dockerfile_version_that_differs_from_the_catalogue_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(maven="3.9.17"))
        self.assertTrue(any("MAVEN_VERSION" in failure for failure in failures), failures)

    def test_a_provider_version_that_differs_from_the_dockerfile_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(java="0.9.0"))
        self.assertTrue(any("SCIP_JAVA_VERSION" in failure for failure in failures), failures)

    def test_a_second_copy_of_a_hash_in_the_dockerfile_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(extra=f"RUN echo {OTHER_SHA} | sha256sum -c -\n"))
        self.assertTrue(any("instead of coming from an ARG" in failure for failure in failures), failures)

    def test_an_undescribed_hash_arg_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(extra=f"ARG TOOL_LINUX_SHA256={OTHER_SHA}\n"))
        self.assertTrue(any("TOOL_LINUX_SHA256" in failure for failure in failures), failures)

    def test_a_pinned_sha256_written_in_java_is_refused(self):
        failures = self.run_gate(java=f'class Other {{ static final String PIN = "{OTHER_SHA}"; }}')
        self.assertTrue(any("Other.java:1" in failure for failure in failures), failures)

    def test_a_catalogue_version_that_differs_from_the_provider_catalogue_is_refused(self):
        provider_catalog = PROVIDER_CATALOG.replace('"scip-java", "1.0.0"', '"scip-java", "1.1.0"')
        failures = self.run_gate(provider_catalog=provider_catalog)
        self.assertTrue(any("scip-java" in failure and "ScipIndexerCatalog" in failure for failure in failures), failures)

    def test_a_coursier_fetch_component_without_a_lock_file_is_refused(self):
        failures = self.run_gate(lock=None)
        self.assertTrue(any("missing or unreadable" in f for f in failures), failures)

    def test_a_lock_that_does_not_match_the_catalogue_version_is_refused(self):
        failures = self.run_gate(lock=lock(version="0.9.0"))
        self.assertTrue(any("coordinate and version" in f for f in failures), failures)

    def test_a_lock_for_another_coordinate_is_refused(self):
        failures = self.run_gate(lock=lock(coordinate="org.other:classpath:1.0.0"))
        self.assertTrue(any("coordinate and version" in f for f in failures), failures)

    def test_a_lock_that_does_not_pin_the_artifact_itself_is_refused(self):
        failures = self.run_gate(lock=lock(jars=[{"name": "dependency-2.jar", "size": 20, "sha256": OTHER_SHA}]))
        self.assertTrue(any("does not pin" in f for f in failures), failures)

    def test_a_lock_with_a_malformed_or_duplicated_jar_is_refused(self):
        for jars in ([{"name": "classpath-1.0.0.jar", "size": 10, "sha256": "not-a-hash"}],
                     [{"name": "classpath-1.0.0.jar", "size": 10, "sha256": TOOL_SHA},
                      {"name": "classpath-1.0.0.jar", "size": 10, "sha256": TOOL_SHA}],
                     [{"name": "classpath-1.0.0.jar", "size": 0, "sha256": TOOL_SHA}]):
            with self.subTest(jars=jars):
                failures = self.run_gate(lock=lock(jars=jars))
                self.assertTrue(any("malformed or duplicated" in f for f in failures), failures)

    def test_an_empty_lock_is_refused(self):
        failures = self.run_gate(lock=lock(jars=[]))
        self.assertTrue(any("lists no jar" in f for f in failures), failures)

    # A forced version corrects one transitive dependency for one advisory: named, justified and pinned.

    @staticmethod
    def forced(**fields) -> dict:
        entry = {"module": "org.example:dependency", "version": "2", "advisory": "GHSA-aaaa-bbbb-cccc",
                 "reason": "R-00: dependency 1 is affected; fixed in 2."}
        entry.update(fields)
        return entry

    def forced_lock(self, *entries) -> dict:
        value = lock()
        value["forcedVersions"] = list(entries)
        return value

    def test_a_named_justified_and_pinned_forced_version_passes(self):
        self.assertEqual([], self.run_gate(lock=self.forced_lock(self.forced())))

    def test_a_forced_version_without_a_reason_or_an_advisory_is_refused(self):
        for field in ("reason", "advisory", "version"):
            with self.subTest(field=field):
                failures = self.run_gate(lock=self.forced_lock(self.forced(**{field: "  "})))
                self.assertTrue(any("forced version" in f and "org.example:dependency" in f
                                    and "classpath.lock.json" in f for f in failures), failures)

    def test_a_forced_module_that_is_not_organisation_colon_name_is_refused(self):
        for module in ("dependency", "org.example:dependency:2", "org example:dependency", ":dependency"):
            with self.subTest(module=module):
                failures = self.run_gate(lock=self.forced_lock(self.forced(module=module)))
                self.assertTrue(any("forced version" in f for f in failures), failures)

    def test_a_module_forced_twice_is_refused(self):
        failures = self.run_gate(lock=self.forced_lock(self.forced(), self.forced()))
        self.assertTrue(any("forced twice" in f and "org.example:dependency" in f for f in failures), failures)

    def test_a_forced_jar_absent_from_the_lock_is_refused(self):
        failures = self.run_gate(lock=self.forced_lock(self.forced(version="3")))
        self.assertTrue(any("dependency-3.jar" in f and "does not pin" in f for f in failures), failures)

    def test_scip_java_itself_cannot_be_forced(self):
        failures = self.run_gate(lock=self.forced_lock(self.forced(module="org.example:classpath", version="1.0.0")))
        self.assertTrue(any("cannot force" in f for f in failures), failures)

    def test_forced_versions_that_are_not_a_list_of_objects_are_refused(self):
        for value in ("guava", {"module": "a:b"}, ["a:b:1"]):
            with self.subTest(value=value):
                broken = lock()
                broken["forcedVersions"] = value
                failures = self.run_gate(lock=broken)
                self.assertTrue(any("forcedVersions" in f or "forced version" in f for f in failures), failures)

    def test_an_embedded_artifact_without_a_payload_is_refused(self):
        broken = self.minimal_catalog()
        del broken["artifacts"][0]["payload"]
        failures = self.run_gate(catalog=broken)
        self.assertTrue(any("names no payload" in failure for failure in failures), failures)

    def test_a_provider_that_needs_an_undescribed_component_is_refused(self):
        broken = self.minimal_catalog()
        broken["providers"][0]["components"].append("ghost")
        failures = self.run_gate(catalog=broken)
        self.assertTrue(any("ghost" in failure for failure in failures), failures)

    def test_a_build_script_that_does_not_call_the_payload_builder_is_refused(self):
        with tempfile.TemporaryDirectory() as directory:
            root = self.tree(Path(directory))
            (root / gate.BUILD_SCRIPT).write_text("nothing here", encoding="utf-8")
            failures, _ = gate.check(root)
        self.assertTrue(any("does not call build-embedded-tools.py" in failure for failure in failures), failures)

    # ------------------------------------------------------------------ Node runtime

    def test_node_majors_that_differ_between_platforms_are_refused(self):
        broken = self.minimal_catalog()
        broken["artifacts"] += [node("windows-x64", "24.20.0"), node("linux-x64", "20.20.2")]
        failures = self.run_gate(catalog=broken)
        self.assertTrue(any("24.20.0" in failure and "20.20.2" in failure for failure in failures), failures)

    def test_node_of_the_same_major_on_every_platform_is_accepted(self):
        aligned = self.minimal_catalog()
        aligned["artifacts"] += [node("windows-x64", "24.20.0"), node("linux-x64", "24.19.1")]
        self.assertEqual([], self.run_gate(catalog=aligned))

    # ------------------------------------------------------------------ provider inventory

    def test_a_literal_version_in_the_provider_inventory_is_refused_with_its_line(self):
        for field, block in (("toolchain", inventory(toolchain="1.97.1")),
                             ("sdk", inventory(sdk="10.0.302")),
                             ("runtime", inventory(runtime="Node 20")),
                             ("toolchain", inventory(toolchain="${go_toolchain_version:-1.97.1}"))):
            with self.subTest(block=block):
                text = dockerfile(inventory_block=block)
                line = next(number for number, content in enumerate(text.splitlines(), start=1)
                            if f'\\"{field}\\"' in content)
                failures = self.run_gate(dockerfile=text)
                self.assertTrue(any(f"{gate.DOCKERFILE}:{line}:" in failure and field in failure
                                    for failure in failures), failures)

    def test_an_inventory_version_read_into_a_shell_variable_is_accepted(self):
        block = inventory(sdk="${dotnet_sdk_version}", toolchain="$rust_toolchain_version",
                          runtime="Node ${node_runtime_version}")
        self.assertEqual([], self.run_gate(dockerfile=dockerfile(inventory_block=block)))

    def test_an_inventory_version_that_comes_from_no_variable_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(inventory_block=inventory(toolchain="stable")))
        self.assertTrue(any("toolchain" in failure and "shell variable" in failure for failure in failures), failures)

    def test_a_dockerfile_that_writes_no_provider_inventory_is_refused(self):
        failures = self.run_gate(dockerfile=dockerfile(inventory_block=""))
        self.assertTrue(any("provider-inventory.json" in failure for failure in failures), failures)

    # ------------------------------------------------------------------ distribution

    @staticmethod
    def write_distribution(root: Path, tool: bytes = TOOL_BYTES, tree: bytes = TREE_BYTES, listed_tool_sha=None,
                           extra: bool = False, drop_tool: bool = False, notices: str | None = None) -> Path:
        distribution = root / "dist"
        tools = distribution / "tools"
        (tools / "artifacts").mkdir(parents=True)
        (tools / "assembled").mkdir(parents=True)
        if not drop_tool:
            (tools / "artifacts" / "maven-3.9.16-any.zip").write_bytes(tool)
        (tools / "assembled" / "classpath-1.0.0-windows-x64.zip").write_bytes(tree)
        if extra:
            (tools / "stowaway.exe").write_bytes(b"x")
        manifest = {"formatVersion": 1, "platform": "windows-x64", "files": [
            {"id": "maven", "kind": "artifact", "version": "3.9.16", "path": "artifacts/maven-3.9.16-any.zip",
             "sha256": listed_tool_sha or hashlib.sha256(tool).hexdigest(), "sizeBytes": len(tool),
             "license": "Apache-2.0"},
            {"id": "classpath", "kind": "assembled", "version": "1.0.0",
             "path": "assembled/classpath-1.0.0-windows-x64.zip", "sha256": hashlib.sha256(tree).hexdigest(),
             "sizeBytes": len(tree), "license": "Apache-2.0"},
        ]}
        (tools / "TOOLS-MANIFEST.json").write_text(json.dumps(manifest), encoding="utf-8")
        supply = distribution / "supply-chain"
        supply.mkdir()
        (supply / "minos.cdx.json").write_text(json.dumps({"components": [
            {"name": "maven", "version": "3.9.16"}, {"name": "classpath", "version": "1.0.0"}]}), encoding="utf-8")
        (supply / "THIRD-PARTY-NOTICES.txt").write_text(
            notices if notices is not None else "maven:3.9.16\nclasspath:1.0.0\n", encoding="utf-8")
        return distribution

    def test_a_distribution_that_carries_exactly_the_catalogued_tools_passes(self):
        self.assertEqual([], self.run_gate(distribution=lambda root: self.write_distribution(root)))

    def test_an_embedded_artifact_altered_after_the_build_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_distribution(root, tool=b"altered"))
        self.assertTrue(any("is not the pinned" in failure for failure in failures), failures)

    def test_a_manifest_hash_that_does_not_match_its_file_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_distribution(root, listed_tool_sha=OTHER_SHA))
        self.assertTrue(any("does not match the file it lists" in failure for failure in failures), failures)

    def test_a_catalogued_tool_missing_from_the_distribution_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_distribution(root, drop_tool=True))
        self.assertTrue(any("absent from the distribution" in failure for failure in failures), failures)

    def test_a_file_shipped_but_described_nowhere_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_distribution(root, extra=True))
        self.assertTrue(any("stowaway.exe" in failure for failure in failures), failures)

    def test_an_embedded_component_without_a_notice_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_distribution(root, notices="maven:3.9.16\n"))
        self.assertTrue(any("has no notice" in failure for failure in failures), failures)


    @staticmethod
    def write_lite(root: Path, with_tools: bool = False, sbom_names=()) -> Path:
        distribution = root / "dist-lite"
        (distribution / "supply-chain").mkdir(parents=True)
        (distribution / "supply-chain" / "minos.cdx.json").write_text(
            json.dumps({"components": [{"name": name, "version": "1"} for name in sbom_names]}), encoding="utf-8")
        if with_tools:
            (distribution / "tools").mkdir()
            (distribution / "tools" / "TOOLS-MANIFEST.json").write_text("{}", encoding="utf-8")
        return distribution

    def test_a_lite_distribution_without_tools_passes(self):
        self.assertEqual([], self.run_gate(distribution=lambda root: self.write_lite(root), variant="lite"))

    def test_a_lite_distribution_that_ships_tools_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_lite(root, with_tools=True), variant="lite")
        self.assertTrue(any("lite distribution must not ship" in failure for failure in failures), failures)

    def test_a_lite_sbom_that_names_an_embedded_tool_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_lite(root, sbom_names=("maven",)), variant="lite")
        self.assertTrue(any("lite SBOM names" in failure for failure in failures), failures)

    def test_a_full_distribution_without_tools_is_refused(self):
        failures = self.run_gate(distribution=lambda root: self.write_lite(root), variant="full")
        self.assertTrue(any("missing from the distribution" in failure for failure in failures), failures)


class ArchiveCheckTest(unittest.TestCase):
    """Every SHA-256 ARG of the catalogue is checked by `sha256sum -c -`, fail-closed, before its archive is used."""

    def failures(self, maven_run: str, extra: str = "") -> list[str]:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / gate.DOCKERFILE
            path.parent.mkdir(parents=True)
            path.write_bytes(dockerfile(maven_run=maven_run, extra=extra).encode("utf-8"))
            failures: list[str] = []
            verified = gate.check_archive_checks(Path(directory), catalog(), failures)
        self.assertEqual(0 if failures else 1, verified)
        return failures

    def assert_refused(self, maven_run: str, expected: str, extra: str = "") -> None:
        failures = self.failures(maven_run, extra)
        self.assertEqual(1, len(failures), failures)
        self.assertIn("MAVEN_ZIP_SHA256", failures[0])
        self.assertRegex(failures[0], r"^docker/Dockerfile\.mcp\.release:\d+: ")
        self.assertIn(expected, failures[0])

    def test_a_fail_closed_check_before_any_use_is_accepted(self):
        self.assertEqual([], self.failures(MAVEN_RUN))

    def test_crlf_line_endings_are_tolerated(self):
        self.assertEqual([], self.failures(MAVEN_RUN.replace("\n", "\r\n")))

    def test_a_check_followed_by_or_true_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace("sha256sum -c -;", "sha256sum -c - || true;"),
                            "disarms its check (`|| true`)")

    def test_a_check_followed_by_or_colon_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace("sha256sum -c -;", "sha256sum -c - || :;"),
                            "disarms its check (`|| true`)")

    def test_a_check_followed_by_another_or_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace("sha256sum -c -;", "sha256sum -c - || echo mismatch;"),
                            "is followed by `||`")

    def test_an_instruction_without_errexit_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace("RUN set -eux;", "RUN set -ux;"), "does not start with `set -e`")

    def test_errexit_turned_off_in_the_instruction_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK, "    set +e; \\\n" + MAVEN_CHECK),
                            "disarms its check (`set +e`)")

    def test_a_trap_in_the_instruction_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK, "    trap 'exit 0' ERR; \\\n" + MAVEN_CHECK),
                            "disarms its check (`trap`)")

    def test_an_archive_named_through_a_glob_is_refused(self):
        for written in ("/tmp/apache-maven-*-bin.zip", "/tmp/apache-maven-?.zip", "/tmp/apache-maven-[0-9].zip",
                        '"/tmp"/*.zip'):
            with self.subTest(written=written):
                self.assert_refused(MAVEN_RUN.replace(MAVEN_UNZIP, f"    unzip -q {written} -d /opt; \\\n"),
                                    "holds a shell glob")

    def test_a_glob_before_the_check_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK, "    unzip -q /tmp/*.zip -d /opt; \\\n" + MAVEN_CHECK),
                            "holds a shell glob")

    def test_a_quoted_pattern_and_a_test_bracket_are_no_glob(self):
        mutated = MAVEN_RUN.replace(MAVEN_CHECK, MAVEN_CHECK + "    [ -d /opt ]; echo \"$?\" 'a*b' \"[x]?\"; \\\n")
        self.assertEqual([], self.failures(mutated))

    def test_an_archive_unzipped_before_its_check_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK + MAVEN_UNZIP, MAVEN_UNZIP + MAVEN_CHECK),
                            "/tmp/${maven_archive} is used before the check of ARG MAVEN_ZIP_SHA256")

    def test_a_missing_check_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK, '    echo "${MAVEN_ZIP_SHA256}"; \\\n'),
                            "is checked 0 times")

    def test_a_doubled_check_is_refused(self):
        self.assert_refused(MAVEN_RUN.replace(MAVEN_CHECK, MAVEN_CHECK + MAVEN_CHECK), "is checked 2 times")

    def test_an_arg_consumed_by_no_run_is_refused(self):
        self.assert_refused("", "docker/Dockerfile.mcp.release:3: ARG MAVEN_ZIP_SHA256 is consumed by no RUN")

    def test_an_arg_consumed_by_two_runs_is_refused(self):
        self.assert_refused(MAVEN_RUN, "is consumed by 2 RUN instructions", extra=MAVEN_RUN)

    def test_a_partial_file_removed_then_downloaded_again_before_the_check_is_accepted(self):
        mutated = MAVEN_RUN.replace(MAVEN_CHECK, '    rm -f "/tmp/${maven_archive}"; \\\n'
                                                 '    curl -fsSLo "/tmp/${maven_archive}" "https://one.example/x"; \\\n'
                                    + MAVEN_CHECK)
        self.assertEqual([], self.failures(mutated))

    def test_an_archive_used_by_its_relative_name_before_its_check_is_refused(self):
        for written in ('"${maven_archive}"', '"$maven_archive"'):
            with self.subTest(written=written):
                self.assert_refused(
                    MAVEN_RUN.replace(MAVEN_CHECK, f"    cd /tmp; \\\n    tar -xJf {written}; \\\n" + MAVEN_CHECK),
                    "/tmp/${maven_archive} is used before the check of ARG MAVEN_ZIP_SHA256")

    def test_a_literal_archive_used_by_its_base_name_before_its_check_is_refused(self):
        self.assert_refused(cs_run(before_check="    cd /tmp; \\\n    gunzip cs.gz; \\\n"),
                            "/tmp/cs.gz is used before the check of ARG MAVEN_ZIP_SHA256")

    def test_a_download_url_that_ends_with_the_archive_name_is_accepted(self):
        mutated = MAVEN_RUN.replace(MAVEN_CHECK, '    echo "https://one.example/${maven_archive}"; \\\n' + MAVEN_CHECK)
        self.assertEqual([], self.failures(mutated))

    def test_a_longer_name_that_contains_the_base_name_is_accepted(self):
        for written in ("mycs.gz", "old-cs.gz", "cs.gz.sig", "cs.gz-old"):
            with self.subTest(written=written):
                self.assertEqual([], self.failures(cs_run(before_check=f"    ls {written}; \\\n")))

    def test_a_target_quoted_in_part_is_the_file_the_check_reads(self):
        run = ('RUN set -eux; \\\n'
               '    curl -fsSLo "$dir"/cs.gz "https://one.example/cs.gz"; \\\n'
               "    printf '%s  %s\\n' \"${MAVEN_ZIP_SHA256}\" \"$dir\"/cs.gz | sha256sum -c -; \\\n"
               '    gunzip "$dir"/cs.gz\n')
        self.assertEqual([], self.failures(run))

    def test_errexit_turned_off_by_its_long_name_is_refused(self):
        for command in ("set +o errexit", "set +x +o errexit", "set -u +o errexit", "set +uo errexit"):
            with self.subTest(command=command):
                self.assert_refused(MAVEN_RUN.replace("RUN set -eux;", f"RUN set -eux; {command};"),
                                    "disarms its check (`set +o errexit`)")

    def test_another_long_option_turned_off_is_accepted(self):
        self.assertEqual([], self.failures(MAVEN_RUN.replace("RUN set -eux;", "RUN set -eux; set +o xtrace;")))

    def test_a_check_of_a_file_no_curl_writes_is_refused(self):
        self.assert_refused(cs_run(checked="/tmp/other.gz"),
                            "reads /tmp/other.gz, which no `curl -o` of this RUN instruction writes")

    def test_a_check_of_the_curl_target_after_a_change_of_directory_is_accepted(self):
        for option in ("-o", "-Lo", "-fsSLo"):
            with self.subTest(option=option):
                run = ('RUN set -eux; \\\n'
                       '    cd /tmp; \\\n'
                       f'    curl {option} cs.gz "https://one.example/cs.gz"; \\\n'
                       "    printf '%s  %s\\n' \"${MAVEN_ZIP_SHA256}\" cs.gz | sha256sum -c -; \\\n"
                       '    gunzip cs.gz\n')
                self.assertEqual([], self.failures(run))

    def test_an_echoed_curl_does_not_write_the_checked_file(self):
        failures = self.failures(cs_run(checked="/tmp/other.gz", before_check='    echo curl -o /tmp/other.gz; \\\n'))
        self.assertTrue(any("which no `curl -o` of this RUN instruction writes" in f for f in failures), failures)


CLASSPATH_FETCH = ('    for repository in central https://mirror.example/maven2; do \\\n'
                   '      export COURSIER_REPOSITORIES="$repository"; \\\n'
                   '      if cs fetch "org.example:tool:1" > /tmp/tool.classpath; then \\\n'
                   '        break; \\\n'
                   '      fi; \\\n'
                   '    done; \\\n')
CLASSPATH_SUMS = ("    xargs sha256sum < /tmp/tool.classpath | sed 's# .*/#  #' | LC_ALL=C sort "
                  "> /tmp/tool.sums; \\\n")
CLASSPATH_SHOW = "    cat /tmp/tool.sums; \\\n"
CLASSPATH_CHECK = "    printf '%s  %s\\n' \"${SCIP_JAVA_CLASSPATH_SHA256}\" /tmp/tool.sums | sha256sum -c -; \\\n"
CLASSPATH_LAUNCH = '    cs launch "org.example:tool:1" --mode offline -- --version; \\\n'
CLASSPATH_BOOTSTRAP = '    cs bootstrap "org.example:tool:1" --mode offline -o /usr/local/bin/tool\n'
CLASSPATH_RUN = ("RUN set -eux; \\\n" + CLASSPATH_FETCH + CLASSPATH_SUMS + CLASSPATH_SHOW + CLASSPATH_CHECK + CLASSPATH_LAUNCH
                 + CLASSPATH_BOOTSTRAP)


class ClasspathCheckTest(unittest.TestCase):
    """The jars Coursier resolves for the image are compared with the catalogue before any of them is executed."""

    def failures(self, run: str, verified: int = 1) -> list[str]:
        described = catalog()
        described["providers"][0]["classpathSha256"] = OTHER_SHA
        described["providers"][0]["dockerArgs"]["classpathSha256"] = "SCIP_JAVA_CLASSPATH_SHA256"
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / gate.DOCKERFILE
            path.parent.mkdir(parents=True)
            path.write_bytes(dockerfile(extra=f"ARG SCIP_JAVA_CLASSPATH_SHA256={OTHER_SHA}\n{run}").encode("utf-8"))
            failures: list[str] = []
            count = gate.check_archive_checks(Path(directory), described, failures)
        self.assertEqual(verified if failures else 2, count)
        return failures

    def assert_refused(self, run: str, expected: str, verified: int = 1) -> None:
        self.assertNotEqual(CLASSPATH_RUN, run, "the mutation changed nothing")
        failures = self.failures(run, verified)
        self.assertEqual(1, len(failures), failures)
        self.assertIn("SCIP_JAVA_CLASSPATH_SHA256", failures[0])
        self.assertIn(expected, failures[0])

    def test_a_classpath_checked_before_any_launch_is_accepted(self):
        self.assertEqual([], self.failures(CLASSPATH_RUN))

    def test_a_launch_before_the_check_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_CHECK + CLASSPATH_LAUNCH, CLASSPATH_LAUNCH + CLASSPATH_CHECK),
                            "`cs launch` runs before the check")

    def test_a_launch_that_may_download_after_the_check_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_LAUNCH, CLASSPATH_LAUNCH.replace(" --mode offline", "")),
                            "`cs launch` after the check")

    def test_a_bootstrap_that_may_download_after_the_check_is_refused(self):
        self.assert_refused(
            CLASSPATH_RUN.replace(CLASSPATH_BOOTSTRAP, CLASSPATH_BOOTSTRAP.replace(" --mode offline", "")),
            "`cs bootstrap` after the check")

    def test_a_second_fetch_after_the_check_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_CHECK, CLASSPATH_CHECK + '    cs fetch "org.example:x:1"; \\\n'),
                            "`cs fetch` after the check")

    def test_a_check_of_a_file_that_does_not_hold_the_jar_hashes_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_SUMS, "    cp /tmp/known.sums /tmp/tool.sums; \\\n"),
                            "is not written from the SHA-256 of the jars `cs fetch` listed")

    def test_the_hashes_of_another_list_than_the_fetched_one_are_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace("sha256sum < /tmp/tool.classpath", "sha256sum < /tmp/other.classpath"),
                            "is not written from the SHA-256 of the jars `cs fetch` listed")

    def test_jars_run_from_the_list_before_the_check_are_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_CHECK, '    java -cp "$(paste -sd: /tmp/tool.classpath)" Main; \\\n'
                                                  + CLASSPATH_CHECK),
                            "/tmp/tool.classpath is used before the check")

    def test_a_list_rewritten_before_it_is_hashed_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_SUMS, "    echo /tmp/known.jar > /tmp/tool.classpath; \\\n"
                                                  + CLASSPATH_SUMS),
                            "/tmp/tool.classpath is used before the check")

    def test_coursier_named_by_its_path_or_after_options_is_seen(self):
        for command in ("/usr/local/bin/cs launch", "cs --quiet launch"):
            with self.subTest(command=command):
                self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_CHECK, f'    {command} "org.example:tool:1"; \\\n'
                                                          + CLASSPATH_CHECK), "`cs launch` runs before the check")
                self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_LAUNCH, f'    {command} "org.example:tool:1"; \\\n'),
                                    "`cs launch` after the check")

    def test_the_offline_mode_of_the_launched_application_does_not_count(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_LAUNCH,
                                                  '    cs launch "org.example:tool:1" -- --mode offline; \\\n'),
                            "`cs launch` after the check")

    def test_each_command_of_a_chain_after_the_check_is_offline(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_LAUNCH, '    cs launch "org.example:tool:1" && '
                                                  + CLASSPATH_LAUNCH.lstrip()), "`cs launch` after the check")

    def test_a_launch_chained_to_the_fetch_is_refused(self):
        failures = self.failures(CLASSPATH_RUN.replace("> /tmp/tool.classpath; then",
                                                       '> /tmp/tool.classpath && cs launch "x:y:1"; then'))
        self.assertTrue(any("`cs launch` runs before the check" in failure for failure in failures), failures)

    def test_coursier_in_another_instruction_is_refused(self):
        run = CLASSPATH_RUN + 'RUN cs bootstrap "org.example:tool:1" -f -o /usr/local/bin/tool\n'
        self.assert_refused(run, "`cs bootstrap` runs outside the RUN instruction", verified=2)

    def test_the_installation_of_coursier_in_another_instruction_is_accepted(self):
        self.assertEqual([], self.failures("RUN install -m 0755 /tmp/cs /usr/local/bin/cs; \\\n    cs --help >/dev/null\n"
                                           + CLASSPATH_RUN))

    def test_a_disarmed_check_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace("sha256sum -c -;", "sha256sum -c - || true;"), "disarms its check")

    def test_a_missing_classpath_check_is_refused(self):
        self.assert_refused(CLASSPATH_RUN.replace(CLASSPATH_CHECK, '    echo "${SCIP_JAVA_CLASSPATH_SHA256}"; \\\n'),
                            "is checked 0 times")


class ShippedTreeTest(unittest.TestCase):
    def test_the_repository_itself_passes(self):
        failures, components = gate.check(gate.DEFAULT_ROOT)
        self.assertEqual([], failures)
        self.assertGreater(components, 0)

    def test_the_shipped_dockerfile_verifies_every_catalogued_archive(self):
        shipped = json.loads((gate.DEFAULT_ROOT / gate.CATALOG).read_text(encoding="utf-8"))
        hash_args = [name for name, (value, _origin) in gate.expected_docker_args(shipped).items()
                     if gate.SHA256.fullmatch(value)]
        self.assertGreaterEqual(len(hash_args), 7)
        self.assertIn("SCIP_JAVA_CLASSPATH_SHA256", hash_args)
        self.assertEqual(len(hash_args), gate.verified_archives(gate.DEFAULT_ROOT))

    def test_the_shipped_dockerfile_with_a_disarmed_maven_check_is_refused(self):
        shipped = (gate.DEFAULT_ROOT / gate.DOCKERFILE).read_text(encoding="utf-8")
        mutated, count = re.subn(r'("\$\{MAVEN_ZIP_SHA256\}" \S+ \| sha256sum -c -);', r"\g<1> || true;", shipped,
                                 count=1)
        self.assertEqual(1, count, "the shipped Dockerfile no longer checks the Maven archive")
        shipped_catalog = json.loads((gate.DEFAULT_ROOT / gate.CATALOG).read_text(encoding="utf-8"))
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / gate.DOCKERFILE
            path.parent.mkdir(parents=True)
            path.write_text(mutated, encoding="utf-8")
            failures: list[str] = []
            gate.check_archive_checks(Path(directory), shipped_catalog, failures)
        self.assertEqual(1, len(failures), failures)
        self.assertRegex(failures[0], r"^docker/Dockerfile\.mcp\.release:\d+: the RUN instruction that verifies "
                                      r"ARG MAVEN_ZIP_SHA256 disarms its check")

    def shipped_archive_failures(self, mutated: str) -> list[str]:
        shipped_catalog = json.loads((gate.DEFAULT_ROOT / gate.CATALOG).read_text(encoding="utf-8"))
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / gate.DOCKERFILE
            path.parent.mkdir(parents=True)
            path.write_text(mutated, encoding="utf-8")
            failures: list[str] = []
            gate.check_archive_checks(Path(directory), shipped_catalog, failures)
        return failures

    def test_the_shipped_dockerfile_with_the_node_check_after_tar_is_refused(self):
        lines = (gate.DEFAULT_ROOT / gate.DOCKERFILE).read_text(encoding="utf-8").split("\n")
        check = next(index for index, line in enumerate(lines) if '"${NODE_LINUX_SHA256}"' in line)
        tar = next(index for index, line in enumerate(lines) if "tar -xJf" in line)
        self.assertLess(check, tar, "the shipped Dockerfile no longer checks the Node archive before extracting it")
        moved = lines.pop(check)
        lines.insert(tar, moved)  # popping the check moved `tar` up by one: this is the line right after it
        failures = self.shipped_archive_failures("\n".join(lines))
        self.assertEqual(1, len(failures), failures)
        self.assertTrue(failures[0].startswith(f"docker/Dockerfile.mcp.release:{tar}: "), failures[0])
        self.assertIn("is used before the check of ARG NODE_LINUX_SHA256", failures[0])

    def test_the_shipped_dockerfile_extracting_the_node_archive_through_a_glob_is_refused(self):
        shipped = (gate.DEFAULT_ROOT / gate.DOCKERFILE).read_text(encoding="utf-8")
        used = 'tar -xJf "${node_archive}"'
        self.assertEqual(1, shipped.count(used), "the shipped Node RUN instruction no longer extracts by name")
        failures = self.shipped_archive_failures(shipped.replace(used, "tar -xJf node-v*.tar.xz"))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("verifies ARG NODE_LINUX_SHA256 holds a shell glob", failures[0])

    def test_the_shipped_dockerfile_with_errexit_turned_off_by_its_long_name_is_refused(self):
        shipped = (gate.DEFAULT_ROOT / gate.DOCKERFILE).read_text(encoding="utf-8")
        anchor = "RUN set -eux; \\\n    maven_archive="
        self.assertEqual(1, shipped.count(anchor), "the shipped Maven RUN instruction changed its first line")
        failures = self.shipped_archive_failures(
            shipped.replace(anchor, "RUN set -eux; set +o errexit; \\\n    maven_archive="))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("verifies ARG MAVEN_ZIP_SHA256 disarms its check (`set +o errexit`)", failures[0])

    def test_the_shipped_catalogue_with_an_older_node_major_on_linux_is_refused(self):
        shipped = json.loads((gate.DEFAULT_ROOT / gate.CATALOG).read_text(encoding="utf-8"))
        linux = next(artifact for artifact in shipped["artifacts"]
                     if artifact["id"] == gate.NODE_RUNTIME and artifact["platform"] == "linux-x64")
        linux["version"] = "20.20.2"
        failures: list[str] = []
        gate.check_node_runtime(shipped, failures)
        self.assertTrue(any("linux-x64 is 20.20.2" in failure for failure in failures), failures)

    def test_the_shipped_dockerfile_with_a_literal_toolchain_is_refused(self):
        shipped = (gate.DEFAULT_ROOT / gate.DOCKERFILE).read_text(encoding="utf-8")
        mutated, count = re.subn(r'(\\"toolchain\\":\\")[^"\\]*(\\")', r"\g<1>1.97.1\g<2>", shipped, count=1)
        self.assertEqual(1, count, "the shipped Dockerfile no longer writes a toolchain field")
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / gate.DOCKERFILE
            path.parent.mkdir(parents=True)
            path.write_text(mutated, encoding="utf-8")
            failures: list[str] = []
            gate.check_provider_inventory(Path(directory), failures)
        self.assertTrue(any("toolchain" in failure and "1.97.1" in failure for failure in failures), failures)


_SYNC_SPEC = importlib.util.spec_from_file_location("sync_tools_manifest", gate.DEFAULT_ROOT / gate.SYNC_SCRIPT)
sync_script = importlib.util.module_from_spec(_SYNC_SPEC)
_SYNC_SPEC.loader.exec_module(sync_script)


class SyncToolsManifestTest(unittest.TestCase):
    """sync-tools-manifest.py --write changes the ARG values and nothing else, line endings included."""

    def write_tree(self, directory: Path, newline: str) -> Path:
        dockerfile_path = directory / gate.DOCKERFILE
        dockerfile_path.parent.mkdir(parents=True)
        dockerfile_path.write_bytes(dockerfile(java="0.9.0").replace("\n", newline).encode("utf-8"))
        catalogue_path = directory / gate.CATALOG
        catalogue_path.parent.mkdir(parents=True)
        catalogue_path.write_text(json.dumps(catalog()), encoding="utf-8")
        return dockerfile_path

    def test_write_keeps_the_crlf_line_endings_of_the_dockerfile(self):
        with tempfile.TemporaryDirectory() as directory:
            path = self.write_tree(Path(directory), "\r\n")
            self.assertEqual([], sync_script.sync(Path(directory), write=True))
            written = path.read_bytes()
        self.assertEqual(dockerfile().replace("\n", "\r\n").encode("utf-8"), written)

    def test_write_keeps_the_lf_line_endings_of_the_dockerfile(self):
        with tempfile.TemporaryDirectory() as directory:
            path = self.write_tree(Path(directory), "\n")
            self.assertEqual([], sync_script.sync(Path(directory), write=True))
            written = path.read_bytes()
        self.assertEqual(dockerfile().encode("utf-8"), written)

    def test_check_reports_the_differing_arg_without_writing(self):
        with tempfile.TemporaryDirectory() as directory:
            path = self.write_tree(Path(directory), "\r\n")
            before = path.read_bytes()
            failures = sync_script.sync(Path(directory), write=False)
            self.assertEqual(before, path.read_bytes())
        self.assertTrue(any("ARG SCIP_JAVA_VERSION is 0.9.0" in failure for failure in failures), failures)


if __name__ == "__main__":
    unittest.main()
