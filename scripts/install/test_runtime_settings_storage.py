#!/usr/bin/env python3
"""Tests of the storage selection written by configure-runtime-settings.ps1 into the native MINOS home.

With PostgreSQL managed by Docker, the connection settings exist only in the Docker data folder and name a host
that resolves only on the managed Docker network: the native MINOS home must select local storage, otherwise
every native command fails at bootstrap. Each case runs the *real* script in a temporary folder, under Windows
PowerShell 5.1 (the installer's runtime) and under ``pwsh``. Windows only: the script refuses other hosts, and
elsewhere the tests declare themselves skipped with their reason.

An update keeps the settings added by hand to ``config/minos.properties``, and never returns the storage to local
without an explicit ``-StorageBackend``: proved for the native home (whole script), for the Docker data folder (whole
``configure-docker-mcp.ps1`` with recording workflows) and for the managed-services writer (real function definitions
extracted with the PowerShell parser).
"""
from __future__ import annotations

import json
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "scripts" / "install" / "configure-runtime-settings.ps1"
WINDOWS = os.name == "nt"
SKIP_REASON = "the installation script targets Windows hosts: runs on Verify (windows-2022)"


def runtimes() -> list[tuple[str, str]]:
    """(label, executable) of every PowerShell the script must work under."""
    found = []
    legacy = Path(os.environ.get("SystemRoot", r"C:\Windows")) / "System32" / "WindowsPowerShell" / "v1.0" / "powershell.exe"
    if legacy.is_file():
        found.append(("Windows PowerShell 5.1", str(legacy)))
    core = shutil.which("pwsh")
    if core:
        found.append(("pwsh", core))
    return found


def readable_by_users(folder: Path) -> None:
    """Gives the secret folder an inheritable ACL that every local user can read, as a shared data volume has.

    Without it, the folder lives under a temporary directory created with a non-inheritable ACL, and a file
    created there carries the default ACL of the process token: under an elevated runner account that list
    keeps entries the restriction does not remove, and the script rightly refuses it. The secret file
    restriction itself is tested by test_secret_file_acl.py.
    """
    folder.mkdir(parents=True)
    icacls = Path(os.environ.get("SystemRoot", r"C:\Windows")) / "System32" / "icacls.exe"
    subprocess.run([str(icacls), str(folder), "/grant", "*S-1-5-32-545:(OI)(CI)R"],
                   capture_output=True, text=True, timeout=60, check=True)


def run_script(executable: str, work: Path, arguments: list[str]) -> tuple[dict[str, str], dict]:
    """Runs the script on an empty data folder; returns the written properties and the installer state."""
    native_home = work / "data"
    state = work / "installer-state.json"
    completed = subprocess.run(
        [executable, "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(SCRIPT),
         "-DataRoot", str(native_home), "-DockerDataRoot", str(work / "docker-data"),
         "-InstallerStatePath", str(state), *arguments],
        capture_output=True, text=True, timeout=180, check=False)
    if completed.returncode != 0:
        raise AssertionError(f"exit {completed.returncode}\n{completed.stdout}\n{completed.stderr}")
    properties = {}
    for line in (native_home / "config" / "minos.properties").read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            key, _, value = line.partition("=")
            properties[key] = value
    return properties, json.loads(state.read_text(encoding="utf-8-sig"))


@unittest.skipUnless(WINDOWS, SKIP_REASON)
class RuntimeSettingsStorageTest(unittest.TestCase):

    def for_each_runtime(self, check) -> None:
        available = runtimes()
        self.assertEqual(["Windows PowerShell 5.1", "pwsh"], [label for label, _ in available],
                         "both PowerShell runtimes are required: the installer runs under 5.1, development under pwsh")
        for label, executable in available:
            with self.subTest(runtime=label), tempfile.TemporaryDirectory(prefix="minos-runtime-settings-") as work:
                check(executable, Path(work))

    def test_postgresql_managed_by_docker_leaves_the_native_home_on_local_storage(self):
        def check(executable, work):
            properties, state = run_script(executable, work, [
                "-StorageBackend", "postgresql", "-McpBackend", "docker", "-ManagedDockerPostgres"])
            self.assertEqual("local", properties.get("minos.storage.backend"), properties)
            self.assertEqual([], [key for key in properties if key.startswith("minos.postgres.")], properties)
            self.assertEqual("postgresql", state["storageBackend"], "the installer keeps the user's choice")
            self.assertTrue(state["managedDockerPostgres"])

        self.for_each_runtime(check)

    def test_an_external_postgresql_is_still_selected_in_the_native_home(self):
        def check(executable, work):
            password = work / "password.txt"
            password.write_text("fixture-value\n", encoding="utf-8")
            readable_by_users(work / "data" / "secrets")
            properties, state = run_script(executable, work, [
                "-StorageBackend", "postgresql", "-McpBackend", "native",
                "-PostgresUrl", "jdbc:postgresql://127.0.0.1:5432/minos", "-PostgresUser", "minos",
                "-PostgresPasswordSourcePath", str(password)])
            self.assertEqual("postgresql", properties.get("minos.storage.backend"), properties)
            self.assertEqual("false", properties.get("minos.postgres.managed"), properties)
            self.assertEqual("jdbc:postgresql://127.0.0.1:5432/minos", properties.get("minos.postgres.url"))
            self.assertNotIn("fixture-value", json.dumps(properties))
            self.assertFalse(state["managedDockerPostgres"])

        self.for_each_runtime(check)


DOCKER_CONFIGURATOR = ROOT / "docker" / "scripts" / "configure-docker-mcp.ps1"
M30 = ROOT / "docker" / "scripts" / "configure-m30-docker-services.ps1"

HAND_SETTINGS = ("# MINOS runtime configuration managed by installer\n"
                 "# budget raised on this workstation\n"
                 "minos.storage.viewHeapPercent=60\n"
                 "minos.scip.java.project-jdk : C:/jdk-21\n"
                 "minos.diagnostic.log=en\\\n"
                 "    abled\n")
EXTERNAL_POSTGRESQL = ("minos.storage.backend=postgresql\n"
                       "minos.postgres.url=jdbc:postgresql://127.0.0.1:5432/minos\n"
                       "minos.postgres.user=minos\n"
                       "minos.postgres.passwordFile=secrets/postgres.password\n")
MANAGED_POSTGRESQL = ("minos.storage.backend=postgresql\n"
                      "minos.postgres.managed=true\n"
                      "minos.postgres.url=jdbc:postgresql://minos-postgres:5432/minos\n")


def seed(folder: Path, content: str | bytes) -> Path:
    target = folder / "config" / "minos.properties"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(content if isinstance(content, bytes) else content.encode("utf-8"))
    return target


def invoke(executable: str, script: Path, arguments: list[str], environment=None) -> subprocess.CompletedProcess:
    return subprocess.run([executable, "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", str(script), *arguments],
                          capture_output=True, timeout=180, check=False, env=environment, stdin=subprocess.DEVNULL,
                          encoding="utf-8", errors="replace")


def configure_docker(executable: str, work: Path, settings: str, extra: tuple[str, ...] = (),
                     workflow_fails: bool = False, workflow: str = "") -> tuple[int, str, str, str | None]:
    """Runs the real Docker configurator with recording workflows.

    Returns the exit code, the output, the settings the base workflow saw and the storage given to the managed services.
    """
    install = work / "install"
    scripts = install / "docker" / "scripts"
    again = scripts.exists()
    scripts.mkdir(parents=True, exist_ok=True)
    (install / "lib").mkdir(exist_ok=True)
    (install / "VERSION").write_text("version=1.3.0\ncommit=test\n", encoding="ascii")
    (install / "lib" / "minos.jar").write_bytes(b"jar")
    data = work / "docker-data"
    if not again:
        seed(data, settings)
    failure = "throw 'base workflow failed'\n" if workflow_fails else workflow
    (scripts / "prod-mcp-release.ps1").write_text(
        "param($Action, $DataRoot)\n"
        "if ($Action -eq 'Install') { Copy-Item -LiteralPath (Join-Path $DataRoot 'config\\minos.properties') "
        "-Destination (Join-Path $PSScriptRoot 'seen.properties') }\n" + failure, encoding="ascii")
    (scripts / "configure-m30-docker-services.ps1").write_text(
        "param($StorageBackend, $PostgresUser, $PostgresDatabase, $PostgresSchema)\n"
        "Set-Content -LiteralPath (Join-Path $PSScriptRoot 'm30.txt') -Value $StorageBackend\n"
        "Set-Content -LiteralPath (Join-Path $PSScriptRoot 'names.txt') "
        "-Value \"$PostgresUser,$PostgresDatabase,$PostgresSchema\"\n", encoding="ascii")
    bin_directory = work / "bin"
    bin_directory.mkdir(exist_ok=True)
    (bin_directory / "docker.cmd").write_text("@echo off\r\nexit /b 0\r\n", encoding="ascii")
    environment = dict(os.environ, PATH=str(bin_directory) + os.pathsep + os.environ.get("PATH", ""))
    completed = invoke(executable, DOCKER_CONFIGURATOR,
                       ["-InstallRoot", str(install), "-DockerInstallRoot", str(work / "docker"),
                        "-DockerDataRoot", str(data), "-LogPath", str(work / "setup.log"), "-Strict", *extra],
                       environment)
    seen = scripts / "seen.properties"
    managed = scripts / "m30.txt"
    return (completed.returncode, completed.stdout + completed.stderr,
            seen.read_text(encoding="utf-8") if seen.is_file() else "",
            managed.read_text(encoding="utf-8").strip() if managed.is_file() else None)


EXTRACT = r"""$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$ast = [System.Management.Automation.Language.Parser]::ParseFile('%SCRIPT%', [ref]$null, [ref]$null)
$found = @($ast.FindAll({ param($n) $n -is [System.Management.Automation.Language.FunctionDefinitionAst] }, $true) |
    Where-Object { @('Read-PropertiesEntries', 'Get-PreservedPropertiesLines', 'Write-MinosProperties') -contains $_.Name })
if ($found.Count -ne 3) { throw "functions not found: $($found.Count)" }
foreach ($definition in $found) { . ([scriptblock]::Create($definition.Extent.Text)) }
$values = [ordered]@{ 'minos.storage.backend' = 'postgresql'; 'minos.semantic.provider' = 'disabled' }
Write-MinosProperties -Path '%TARGET%' -Values $values
"""


def properties_of(text: str) -> list[str]:
    return text.replace("\r\n", "\n").splitlines()


@unittest.skipUnless(WINDOWS, SKIP_REASON)
class HandSettingsPreservationTest(unittest.TestCase):

    for_each_runtime = None  # assigned below from RuntimeSettingsStorageTest

    def native(self, executable: str, work: Path, content: str | None, *arguments: str) -> tuple[list[str], dict]:
        if content is not None:
            seed(work / "data", content)
        _, state = run_script(executable, work, list(arguments))
        return properties_of((work / "data" / "config" / "minos.properties").read_text(encoding="utf-8")), state

    def test_the_settings_added_by_hand_survive_two_passes(self):
        def check(executable, work):
            lines, _ = self.native(executable, work, HAND_SETTINGS, "-StorageBackend", "local")
            for kept in properties_of(HAND_SETTINGS)[1:]:
                self.assertIn(kept, lines)
            self.assertIn("minos.storage.backend=local", lines)
            self.assertEqual(1, sum(line.startswith("# MINOS runtime configuration") for line in lines), lines)
            again, _ = self.native(executable, work, None, "-StorageBackend", "local")
            self.assertEqual(lines, again)

        self.for_each_runtime(check)

    def test_an_absent_or_empty_file_gives_local_storage(self):
        def check(executable, work):
            for index, content in enumerate((None, "")):
                lines, state = self.native(executable, work / str(index), content)
                self.assertEqual(["# MINOS runtime configuration managed by installer",
                                  "minos.semantic.provider=disabled", "minos.storage.backend=local"],
                                 sorted(lines), content)
                self.assertEqual("local", state["storageBackend"])

        self.for_each_runtime(check)

    def test_without_an_explicit_choice_the_storage_is_kept(self):
        def check(executable, work):
            lines, state = self.native(executable, work, EXTERNAL_POSTGRESQL + HAND_SETTINGS)
            for kept in properties_of(EXTERNAL_POSTGRESQL):
                self.assertIn(kept, lines)
            self.assertNotIn("minos.storage.backend=local", lines)
            self.assertEqual("postgresql", state["storageBackend"])
            self.assertIsNone(state["postgres"]["url"])

        self.for_each_runtime(check)

    def test_an_explicit_local_choice_removes_the_postgresql_keys_only(self):
        def check(executable, work):
            lines, _ = self.native(executable, work, EXTERNAL_POSTGRESQL + HAND_SETTINGS, "-StorageBackend", "local")
            self.assertIn("minos.storage.backend=local", lines)
            self.assertEqual([], [line for line in lines if line.startswith("minos.postgres.")])
            self.assertIn("minos.storage.viewHeapPercent=60", lines)

        self.for_each_runtime(check)

    def test_the_managed_docker_database_is_never_kept_in_the_native_home(self):
        def check(executable, work):
            unmarked = MANAGED_POSTGRESQL.replace("minos.postgres.managed=true\n", "")
            for index, content in enumerate((MANAGED_POSTGRESQL, unmarked)):
                lines, _ = self.native(executable, work / str(index), content)
                self.assertIn("minos.storage.backend=local", lines)
                self.assertEqual([], [line for line in lines if line.startswith("minos.postgres.")])

        self.for_each_runtime(check)

    def test_a_semantic_timeout_set_by_hand_is_kept_unless_given(self):
        def check(executable, work):
            ollama = ("-StorageBackend", "local", "-SemanticProvider", "ollama")
            content = "minos.semantic.timeoutSeconds=120\n"
            lines, _ = self.native(executable, work / "kept", content, *ollama)
            self.assertEqual(["minos.semantic.timeoutSeconds=120"], [line for line in lines if "timeout" in line])
            lines, _ = self.native(executable, work / "given", content, *ollama, "-SemanticTimeoutSeconds", "45")
            self.assertEqual(["minos.semantic.timeoutSeconds=45"], [line for line in lines if "timeout" in line])

        self.for_each_runtime(check)

    def test_a_file_that_is_not_utf8_is_refused_and_left_as_it_is(self):
        def check(executable, work):
            content = b"minos.diagnostic.log=enabled\n# caf\xe9\n"
            target = seed(work / "data", content)
            completed = invoke(executable, SCRIPT, ["-DataRoot", str(work / "data"),
                                                    "-InstallerStatePath", str(work / "state.json")])
            self.assertNotEqual(0, completed.returncode, completed.stdout)
            self.assertEqual(content, target.read_bytes())
            self.assertFalse((work / "state.json").exists())

        self.for_each_runtime(check)

    def test_the_docker_configuration_keeps_the_managed_storage_and_the_hand_settings(self):
        def check(executable, work):
            code, output, seen, managed = configure_docker(executable, work, MANAGED_POSTGRESQL + HAND_SETTINGS)
            self.assertEqual(0, code, output)
            self.assertEqual("postgresql", managed, output)
            self.assertIn("minos.storage.viewHeapPercent=60", properties_of(seen))
            self.assertIn("minos.storage.backend=local", properties_of(seen), "the base profile has no PostgreSQL")

        self.for_each_runtime(check)

    def test_the_docker_configuration_follows_an_explicit_local_choice(self):
        def check(executable, work):
            code, output, seen, managed = configure_docker(executable, work, MANAGED_POSTGRESQL + HAND_SETTINGS,
                                                           ("-StorageBackend", "local"))
            self.assertEqual(0, code, output)
            self.assertIsNone(managed, "local storage needs no managed service")
            self.assertEqual([], [line for line in properties_of(seen) if line.startswith("minos.postgres.")])
            self.assertIn("minos.storage.viewHeapPercent=60", properties_of(seen))

        self.for_each_runtime(check)

    def test_the_docker_configuration_refuses_to_replace_an_unmanaged_database(self):
        def check(executable, work):
            code, output, seen, managed = configure_docker(executable, work, EXTERNAL_POSTGRESQL)
            self.assertNotEqual(0, code, output)
            self.assertIn("-StorageBackend", " ".join(output.split()))
            self.assertEqual(("", None), (seen, managed))
            kept = (work / "docker-data" / "config" / "minos.properties").read_text(encoding="utf-8")
            self.assertEqual(EXTERNAL_POSTGRESQL, kept)

        self.for_each_runtime(check)

    def test_a_failed_docker_configuration_restores_the_settings(self):
        def check(executable, work):
            code, output, _, _ = configure_docker(executable, work, MANAGED_POSTGRESQL, workflow_fails=True)
            self.assertNotEqual(0, code, output)
            kept = (work / "docker-data" / "config" / "minos.properties").read_text(encoding="utf-8")
            self.assertEqual(MANAGED_POSTGRESQL, kept)

        self.for_each_runtime(check)

    def test_the_managed_services_writer_keeps_the_hand_settings(self):
        def check(executable, work):
            target = seed(work, EXTERNAL_POSTGRESQL + HAND_SETTINGS)
            harness = work / "case.ps1"
            harness.write_text(EXTRACT.replace("%SCRIPT%", str(M30)).replace("%TARGET%", str(target)),
                               encoding="utf-8-sig")
            completed = invoke(executable, harness, [])
            self.assertEqual(0, completed.returncode, completed.stdout + completed.stderr)
            lines = properties_of(target.read_text(encoding="utf-8"))
            self.assertIn("minos.storage.viewHeapPercent=60", lines)
            self.assertEqual(["minos.storage.backend=postgresql"],
                             [line for line in lines if line.startswith("minos.storage.backend")])
            self.assertEqual([], [line for line in lines if line.startswith("minos.postgres.")])

        self.for_each_runtime(check)


HandSettingsPreservationTest.for_each_runtime = RuntimeSettingsStorageTest.for_each_runtime


def settings_of(work: Path) -> str:
    return (work / "docker-data" / "config" / "minos.properties").read_text(encoding="utf-8")


@unittest.skipUnless(WINDOWS, SKIP_REASON)
class UpdateEdgeCasesTest(unittest.TestCase):

    for_each_runtime = RuntimeSettingsStorageTest.for_each_runtime
    native = HandSettingsPreservationTest.native

    def test_a_password_in_clear_follows_the_storage(self):
        def check(executable, work):
            content = EXTERNAL_POSTGRESQL + "minos.postgres.password=old-fixture\n"
            kept, _ = self.native(executable, work / "kept", content)
            self.assertIn("minos.postgres.password=old-fixture", kept)
            local, _ = self.native(executable, work / "local", content, "-StorageBackend", "local")
            self.assertEqual([], [line for line in local if line.startswith("minos.postgres.")])
            managed, _ = self.native(executable, work / "managed",
                                     MANAGED_POSTGRESQL + "minos.postgres.password=old-fixture\n")
            self.assertEqual([], [line for line in managed if line.startswith("minos.postgres.")])
            password = work / "password.txt"
            password.write_text("new-fixture\n", encoding="utf-8")
            readable_by_users(work / "host" / "data" / "secrets")
            host, _ = self.native(executable, work / "host", content, "-StorageBackend", "postgresql",
                                  "-PostgresUrl", "jdbc:postgresql://localhost:5433/minos", "-PostgresUser", "minos",
                                  "-PostgresPasswordSourcePath", str(password))
            self.assertEqual([], [line for line in host if line.startswith("minos.postgres.password=")])

        self.for_each_runtime(check)

    def test_the_docker_writers_drop_a_password_in_clear(self):
        def check(executable, work):
            code, output, seen, _ = configure_docker(
                executable, work / "base", MANAGED_POSTGRESQL + "minos.postgres.password=old-fixture\n")
            self.assertEqual(0, code, output)
            self.assertNotIn("old-fixture", seen)
            target = seed(work, "minos.postgres.password=old-fixture\n")
            harness = work / "case.ps1"
            harness.write_text(EXTRACT.replace("%SCRIPT%", str(M30)).replace("%TARGET%", str(target)),
                               encoding="utf-8-sig")
            completed = invoke(executable, harness, [])
            self.assertEqual(0, completed.returncode, completed.stdout + completed.stderr)
            self.assertNotIn("old-fixture", target.read_text(encoding="utf-8"))

        self.for_each_runtime(check)

    def test_the_managed_database_keeps_its_user_database_and_schema(self):
        def check(executable, work):
            content = ("minos.storage.backend=postgresql\nminos.postgres.managed=true\n"
                       "minos.postgres.url=jdbc:postgresql://minos-postgres:5432/code\n"
                       "minos.postgres.user=reader\nminos.postgres.schema=team_a\n")
            code, output, _, _ = configure_docker(executable, work, content)
            self.assertEqual(0, code, output)
            names = (work / "install" / "docker" / "scripts" / "names.txt").read_text(encoding="utf-8")
            self.assertEqual("reader,code,team_a", names.strip())

        self.for_each_runtime(check)

    def test_a_killed_configuration_is_repaired_by_the_next_one(self):
        def check(executable, work):
            code, output, _, _ = configure_docker(executable, work, MANAGED_POSTGRESQL,
                                                  workflow="Stop-Process -Id $PID -Force\n")
            self.assertNotEqual(0, code, output)
            self.assertIn("minos.storage.backend=local", settings_of(work), "the process died half way")
            code, output, _, managed = configure_docker(executable, work, MANAGED_POSTGRESQL)
            self.assertEqual(0, code, output)
            self.assertEqual("postgresql", managed, output)
            self.assertEqual(["minos.properties"],
                             [path.name for path in (work / "docker-data" / "config").iterdir()])

        self.for_each_runtime(check)

    def test_a_failed_start_after_a_local_choice_keeps_local(self):
        def check(executable, work):
            code, output, _, _ = configure_docker(
                executable, work, MANAGED_POSTGRESQL, ("-StorageBackend", "local", "-Start"),
                workflow="if ($Action -eq 'Start') { throw 'start failed' }\n")
            self.assertNotEqual(0, code, output)
            self.assertIn("minos.storage.backend=local", settings_of(work))
            self.assertNotIn("minos.postgres.", settings_of(work))
            marker = (work / "install" / ".docker-mcp-managed").read_text(encoding="ascii")
            self.assertIn("storageBackend=local", marker)

        self.for_each_runtime(check)

    def test_the_storage_is_read_as_the_filter_reads_it(self):
        def check(executable, work):
            forms = ("minos.storage\\.backend=postgresql\n",
                     "minos.storage.backend=postgre\\\n    sql\n",
                     "minos.storage.\\u0062ackend=postgre\\u0073ql\n")
            for index, form in enumerate(forms):
                content = EXTERNAL_POSTGRESQL.replace("minos.storage.backend=postgresql\n", form)
                lines, state = self.native(executable, work / str(index), content)
                self.assertEqual("postgresql", state["storageBackend"], form)
                self.assertIn("minos.postgres.user=minos", lines, form)

        self.for_each_runtime(check)


if __name__ == "__main__":
    unittest.main()
