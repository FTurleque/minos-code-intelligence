#!/usr/bin/env python3
"""Tests of benchmarks/scalability/run-semantic-benchmark.ps1, the launcher of the semantic benchmark.

The launcher runs under Windows PowerShell 5.1 and PowerShell 7 on Windows, and under PowerShell 7 on Linux. What is
proved here, without Maven, without a JDK and without any measure:

* an output directory inside the repository, or inside the MINOS home to measure, is refused before anything is written
  or launched, also when a junction or a symbolic link leads there;
* the harness is compiled by the Maven wrapper of the system, and the JVM receives the arguments of the configuration;
* two PowerShell versions of one host pass the same arguments, but for the run identifier and the output paths;
* ``environment.txt`` keeps its keys on both systems, and no file of the run holds the PostgreSQL password;
* a run on an existing index passes no synthetic dataset, and neither ``summary.json`` nor ``environment.txt`` holds the
  reference of the project or a path.

Each launch copies the script into a temporary Git repository whose ``mvnw`` and ``java`` only record what they receive.
The functions of the launcher that depend on the system take the platform as a parameter: they are extracted by the
PowerShell parser and called for both platforms, so that their Linux cases also fail on a Windows host. Every PowerShell
of the host is used; one that is expected and missing fails the tests in CI, and is named on stderr elsewhere.
"""
from __future__ import annotations

import contextlib
import io
import json
import os
import re
import secrets
import shutil
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "benchmarks" / "scalability" / "run-semantic-benchmark.ps1"
DECODING = {"encoding": "utf-8", "errors": "replace"}
WINDOWS = os.name == "nt"
MARKER = "zqxmarker"

CONFIGURATION = {
    "mainClass": "fixture.Benchmark", "jvmArguments": ["-Xmx1g"], "dimensions": 48, "seed": 7, "warmup": 3,
    "iterations": 15, "deepPage": 4, "maxPoints": 1000, "maxMemoryMegabytes": 2, "requestTimeoutSeconds": 30,
    "datasets": [
        {"storage": "local", "documents": 300},
        {"storage": "local", "documents": 500, "expectRefusal": ["SEARCH", "DOCUMENTS"]},
        {"storage": "postgresql", "documents": 300},
    ],
}

ENVIRONMENT_KEYS = ["date", "gitCommit", "os", "processor", "logicalProcessors", "totalPhysicalMemoryBytes",
                    "jvmArguments", "datasets", "warmup", "iterations", "contentPaddingChars", "postgresHost"]

FAKE_TOOL = r'''
import json, os, sys
tool, arguments = sys.argv[1], sys.argv[2:]
with open(os.environ["FAKE_TOOLS_LOG"], "a", encoding="utf-8") as log:
    log.write(json.dumps({"tool": tool, "args": arguments,
                          "password": os.environ.get("MINOS_POSTGRES_PASSWORD")}) + "\n")
if tool.startswith("mvnw"):
    for argument in arguments:
        if argument.startswith("-Dmdep.outputFile="):
            with open(argument.split("=", 1)[1], "w", encoding="utf-8") as classpath:
                classpath.write("fixture-dependency.jar\n")
elif arguments == ["--version"]:
    print("fixture-jdk 21")
    print("Picked up JAVA_TOOL_OPTIONS: zqxmarker", file=sys.stderr)
else:
    print("METRIC\tdataset\tfixture\tdocuments\t300")
    print("REFUSED\tprojection\tfixture\tfixture reason")
    print("diagnostic", file=sys.stderr)
    sys.exit(int(os.environ.get("FAKE_JAVA_EXIT", "0")))
'''

# Defines the functions of the launcher in the calling script, extracted by the PowerShell parser: the launcher itself
# cannot be dot-sourced, it runs a whole benchmark.
EXTRACT = r'''
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest
$tokens = $null; $errors = $null
$ast = [System.Management.Automation.Language.Parser]::ParseFile($env:LAUNCHER, [ref] $tokens, [ref] $errors)
if ($errors.Count -gt 0) { throw "parse failed: $($errors[0].Message)" }
$isFunction = { param($node) $node -is [System.Management.Automation.Language.FunctionDefinitionAst] }
foreach ($function in $ast.FindAll($isFunction, $true)) {
    . ([scriptblock]::Create($function.Extent.Text))
}
'''


def powershell_runtimes() -> list[tuple[str, str]]:
    """Every PowerShell the launcher supports on this host; a missing one is a failure in CI, and said elsewhere."""
    found, missing = [], []
    if WINDOWS:
        legacy = (Path(os.environ.get("SystemRoot", r"C:\Windows")) / "System32" / "WindowsPowerShell" / "v1.0"
                  / "powershell.exe")
        if legacy.is_file():
            found.append(("Windows PowerShell 5.1", str(legacy)))
        else:
            missing.append("Windows PowerShell 5.1")
    core = shutil.which("pwsh")
    if core:
        found.append(("pwsh", core))
    else:
        missing.append("pwsh")
    if missing and os.environ.get("CI"):
        raise AssertionError(f"expected in CI and missing: {', '.join(missing)}")
    if missing:
        print(f"not on this host, its cases do not run: {', '.join(missing)}", file=sys.stderr)
    return found


def clean_environment(**added: str) -> dict[str, str]:
    """The environment of the host without what would change the launch; the names are compared without case."""
    removed = ("JAVA_HOME", "PSMODULEPATH", "NODEFAULTCURRENTDIRECTORYINEXEPATH", "MINOS_POSTGRES_PASSWORD",
               "MINOS_TEST_POSTGRES_PASSWORD")
    environment = {key: value for key, value in os.environ.items()
                   if key.upper() not in removed and not key.upper().startswith("GIT_")}
    environment.update(added)
    return environment


def run_powershell(executable: str, arguments: list[str], environment: dict[str, str],
                   directory: Path) -> subprocess.CompletedProcess:
    options = ["-NoProfile", "-NonInteractive"] + (["-ExecutionPolicy", "Bypass"] if WINDOWS else [])
    return subprocess.run([executable, *options, "-File", *arguments], capture_output=True, timeout=180,
                          env=environment, cwd=directory, check=False, **DECODING)


def link_directory(link: Path, target: Path) -> None:
    """A junction on Windows, which needs no privilege; a symbolic link elsewhere."""
    if WINDOWS:
        import _winapi
        _winapi.CreateJunction(str(target), str(link))
    else:
        link.symlink_to(target, target_is_directory=True)


class Tree:
    """A temporary Git repository with the launcher, its configuration, and a recording Maven wrapper and JVM."""

    def __init__(self) -> None:
        self.directory = tempfile.TemporaryDirectory(prefix="minos-semantic-bench-", ignore_cleanup_errors=True)
        # The long name of the directory: the launcher compares paths as they are written.
        self.base = Path(self.directory.name).resolve()
        self.root = self.base / "repository"
        self.script = self.root / "benchmarks" / "scalability" / SCRIPT.name
        self.script.parent.mkdir(parents=True)
        shutil.copyfile(SCRIPT, self.script)
        (self.script.parent / "semantic.json").write_text(json.dumps(CONFIGURATION), encoding="utf-8")
        tools = self.base / "tools"
        tools.mkdir()
        fake = tools / "fake_tool.py"
        fake.write_text(FAKE_TOOL, encoding="utf-8")
        for name, folder in (("mvnw", self.root), ("java", tools)):
            posix = folder / name
            posix.write_text(f'#!/bin/sh\nexec "{Path(sys.executable).as_posix()}" "{fake.as_posix()}" {name} "$@"\n',
                             encoding="utf-8", newline="\n")
            posix.chmod(posix.stat().st_mode | stat.S_IXUSR)
            (folder / f"{name}.cmd").write_text(f'@"{sys.executable}" "{fake}" {name}.cmd %*\r\n',
                                                encoding="utf-8", newline="")
        self.tools = tools
        self.log = self.base / "tools.log"
        for command in (["init", "--quiet"], ["add", "."],
                        ["-c", "user.name=fixture", "-c", "user.email=fixture@example.invalid", "-c",
                         "commit.gpgsign=false", "commit", "--quiet", "-m", "fixture"]):
            subprocess.run(["git", "-c", "core.autocrlf=false", *command], cwd=self.root, check=True,
                           env=clean_environment(), capture_output=True)

    def close(self) -> None:
        self.directory.cleanup()

    def launch(self, executable: str, options: list[str], **added: str) -> subprocess.CompletedProcess:
        self.log.write_text("", encoding="utf-8")
        environment = clean_environment(FAKE_TOOLS_LOG=str(self.log), **added)
        environment["PATH"] = str(self.tools) + os.pathsep + environment.get("PATH", "")
        return run_powershell(executable, [str(self.script), *options], environment, self.base)

    def calls(self) -> list[dict]:
        return [json.loads(line) for line in self.log.read_text(encoding="utf-8").splitlines()]

    def harness_call(self) -> dict:
        launched = [call for call in self.calls() if call["tool"].startswith("java") and call["args"] != ["--version"]]
        if len(launched) != 1:
            raise AssertionError(f"the harness is launched once: {self.calls()}")
        return launched[0]

    def files(self) -> list[str]:
        return sorted(path.relative_to(self.base).as_posix() for path in self.base.rglob("*") if path != self.log)


def keys_of(environment: str) -> dict[str, str]:
    head = environment.split("=== java --version ===")[0]
    return dict(line.split("=", 1) for line in head.splitlines() if line)


class LauncherCase(unittest.TestCase):
    runtimes: list[tuple[str, str]]

    @classmethod
    def setUpClass(cls) -> None:
        cls.runtimes = powershell_runtimes()
        if not cls.runtimes:
            raise unittest.SkipTest("no PowerShell on this host")

    def new_tree(self) -> Tree:
        tree = Tree()
        self.addCleanup(tree.close)
        return tree

    def each_runtime(self):
        """One tree per PowerShell: a run never sees the files of another one."""
        for label, executable in self.runtimes:
            yield label, executable, self.new_tree()

    def assert_refused_untouched(self, tree: Tree, executable: str, options: list[str], message: str) -> None:
        before = tree.files()
        result = tree.launch(executable, options)
        self.assertNotEqual(result.returncode, 0, result.stdout)
        # PowerShell wraps an error at the width of the console, inside words, and colours it.
        written = re.sub(r"\x1b\[[0-9;]*m|[\s|]+", "", result.stderr)
        self.assertIn(message.replace(" ", ""), written)
        self.assertEqual(tree.calls(), [], "refused before anything is launched")
        self.assertEqual(tree.files(), before, "refused before anything is written")


class RuntimeTest(unittest.TestCase):
    """What the tests do of a PowerShell this host does not have."""

    def runtimes_without_pwsh(self, **environment: str) -> tuple[list[tuple[str, str]], str]:
        said = io.StringIO()
        with mock.patch.dict(os.environ, environment), mock.patch("shutil.which", return_value=None), \
                contextlib.redirect_stderr(said):
            if not environment:
                os.environ.pop("CI", None)
            return powershell_runtimes(), said.getvalue()

    def test_a_missing_powershell_is_named_outside_ci(self) -> None:
        found, said = self.runtimes_without_pwsh()
        self.assertNotIn("pwsh", [label for label, _ in found])
        self.assertIn("not on this host, its cases do not run: pwsh", said)

    def test_a_missing_powershell_fails_in_ci(self) -> None:
        with self.assertRaisesRegex(AssertionError, "expected in CI and missing: .*pwsh"):
            self.runtimes_without_pwsh(CI="true")

    def test_the_comparison_is_skipped_when_there_is_nothing_to_compare(self) -> None:
        class OneRuntime(SyntheticRunTest):
            @classmethod
            def setUpClass(cls) -> None:
                super().setUpClass()
                cls.runtimes = cls.runtimes[:1]

        if not powershell_runtimes():
            self.skipTest("no PowerShell on this host")
        result = unittest.TestResult()
        unittest.TestSuite([OneRuntime("test_every_powershell_passes_the_same_arguments")]).run(result)
        self.assertEqual((result.errors, result.failures), ([], []))
        self.assertEqual([reason for _, reason in result.skipped], ["fewer than two PowerShell on this host"])


class SyntheticRunTest(LauncherCase):

    def test_an_output_directory_inside_the_repository_is_refused_before_anything_is_written(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                for output in (tree.root, tree.root / "run", tree.root / "benchmarks" / "scalability" / "run",
                               tree.base / "outside" / ".." / "repository" / "run"):
                    with self.subTest(output=str(output)):
                        self.assert_refused_untouched(tree, executable, ["-OutputDirectory", str(output)],
                                                      "must stay outside the repository")

    def test_a_link_that_leads_into_the_repository_is_refused_and_one_that_leads_out_is_accepted(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                outside = tree.base / "outside"
                outside.mkdir()
                link_directory(tree.base / "to-repository", tree.root)
                link_directory(tree.base / "to-benchmarks", tree.root / "benchmarks")
                link_directory(outside / "chained", tree.base / "to-benchmarks")
                for output in (tree.base / "to-repository", tree.base / "to-repository" / "absent" / "run",
                               outside / "chained" / "run"):
                    with self.subTest(output=str(output)):
                        self.assert_refused_untouched(tree, executable, ["-OutputDirectory", str(output)],
                                                      "must stay outside the repository")
                link_directory(tree.base / "to-outside", outside)
                result = tree.launch(executable, ["-OutputDirectory", str(tree.base / "to-outside" / "run")])
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertTrue((outside / "run" / "result.tsv").is_file())

    def test_the_repository_is_recognized_when_the_launcher_is_reached_by_a_link(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                link_directory(tree.base / "to-repository", tree.root)
                tree.script = tree.base / "to-repository" / "benchmarks" / "scalability" / SCRIPT.name
                self.assert_refused_untouched(tree, executable, ["-OutputDirectory", str(tree.root / "run")],
                                              "must stay outside the repository")

    def test_a_directory_whose_name_only_starts_like_the_repository_is_accepted(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                output = tree.base / "repository-run"
                result = tree.launch(executable, ["-OutputDirectory", str(output)])
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertTrue((output / "result.tsv").is_file())

    def test_a_directory_that_holds_a_run_is_refused(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                (tree.base / "run" / "work").mkdir(parents=True)
                self.assert_refused_untouched(tree, executable, ["-OutputDirectory", str(tree.base / "run")],
                                              "already holds a benchmark run")

    def test_the_wrapper_of_the_system_compiles_and_the_harness_receives_the_configuration(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                output = tree.base / "run with space"
                result = tree.launch(executable, ["-OutputDirectory", str(output)])
                self.assertEqual(result.returncode, 0, result.stderr)

                wrapper = tree.calls()[0]
                self.assertEqual(wrapper["tool"], "mvnw.cmd" if WINDOWS else "mvnw")
                self.assertEqual(wrapper["args"], ["-q", "-pl", "minos-explorer", "-am", "test-compile",
                                                   "dependency:build-classpath",
                                                   f"-Dmdep.outputFile={output / 'classpath.txt'}"])
                arguments = tree.harness_call()["args"]
                self.assertEqual(arguments[:3], ["-Xmx1g", f"-Duser.home={output / 'user-home'}", "-classpath"])
                self.assertEqual(arguments[3].split(os.pathsep), [
                    str(tree.root / "minos-explorer" / "target" / "test-classes"),
                    str(tree.root / "minos-explorer" / "target" / "classes"),
                    str(tree.root / "minos-bootstrap" / "src" / "test" / "postgresql-backend"),
                    "fixture-dependency.jar"])
                self.assertEqual([value for value in arguments[4:] if not value.startswith("--run-id=")], [
                    "fixture.Benchmark", f"--work={output / 'work'}", "--dimensions=48", "--seed=7", "--warmup=3",
                    "--iterations=15", "--deep-page=4", "--max-points=1000", "--max-memory-bytes=2097152",
                    "--request-timeout-seconds=30", "--dataset=local:300",
                    "--dataset=local:500:expect-refusal=SEARCH+DOCUMENTS", "--dataset=postgresql:300"])
                self.assertTrue(any(re.fullmatch(r"--run-id=[0-9]{14}", value) for value in arguments), arguments)

                status = subprocess.run(["git", "status", "--porcelain"], cwd=tree.root, check=True, capture_output=True,
                                        env=clean_environment(), **DECODING)
                self.assertEqual(status.stdout, "", "a run leaves the repository unchanged")

    def test_the_files_of_a_run_describe_the_host_and_the_results(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                output = tree.base / "run"
                result = tree.launch(executable, ["-OutputDirectory", str(output), "-Only", "local:300", "-Warmup", "0",
                                                  "-Iterations", "2"])
                self.assertEqual(result.returncode, 0, result.stderr)
                environment = (output / "environment.txt").read_text(encoding="utf-8")
                keys = keys_of(environment)
                self.assertEqual(list(keys), ENVIRONMENT_KEYS)
                self.assertRegex(keys["gitCommit"], r"\A[0-9a-f]{40}\Z")
                self.assertRegex(keys["os"], "Windows" if WINDOWS else "Unix")
                self.assertTrue(keys["processor"].strip())
                self.assertRegex(keys["totalPhysicalMemoryBytes"], r"\A[1-9][0-9]{8,}\Z")
                self.assertEqual((keys["datasets"], keys["warmup"], keys["iterations"], keys["postgresHost"]),
                                 ("local:300", "0", "2", "none"))
                self.assertIn("fixture-jdk 21", environment)
                self.assertNotIn(MARKER, environment, "what the JVM prints on its error stream may hold a path")
                summary = json.loads((output / "summary.json").read_text(encoding="utf-8-sig"))
                self.assertEqual(summary["metrics"], {"dataset/fixture": {"documents": "300"}})
                self.assertEqual([entry["reason"] for entry in summary["refused"]], ["fixture reason"])
                self.assertEqual(summary["exitCode"], 0)

    def test_several_datasets_are_chosen_by_one_argument(self) -> None:
        """`-File` passes `a,b` as one string: only the shell of an open session makes a list of it."""
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                result = tree.launch(executable, ["-OutputDirectory", str(tree.base / "run"), "-Only",
                                                  "local:300, postgresql:300"])
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual([value for value in tree.harness_call()["args"] if value.startswith("--dataset=")],
                                 ["--dataset=local:300", "--dataset=postgresql:300"])

    def test_a_choice_that_matches_no_dataset_is_refused(self) -> None:
        for label, executable, tree in self.each_runtime():
            for only in ("local:999", ",", "local:300;local:500"):
                with self.subTest(runtime=label, only=only):
                    self.assert_refused_untouched(tree, executable, ["-OutputDirectory", str(tree.base / "run"),
                                                                     "-Only", only], "No dataset of the configuration")

    def test_the_exit_code_of_the_harness_is_the_one_of_the_launcher(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                result = tree.launch(executable, ["-OutputDirectory", str(tree.base / "run")], FAKE_JAVA_EXIT="1")
                self.assertEqual(result.returncode, 1, result.stderr)

    def test_the_postgresql_password_reaches_the_jvm_by_its_environment_and_no_file(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                password = secrets.token_hex(16)
                output = tree.base / "run"
                result = tree.launch(executable, ["-OutputDirectory", str(output), "-PostgresUrl",
                                                  f"jdbc:postgresql://u:{password}@127.0.0.1:55432/bench", "-PostgresUser",
                                                  "bench"], MINOS_TEST_POSTGRES_PASSWORD=password)
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertEqual(tree.harness_call()["password"], password)
                self.assertEqual(keys_of((output / "environment.txt").read_text(encoding="utf-8"))["postgresHost"],
                                 "127.0.0.1:55432")
                for path in output.rglob("*"):
                    if path.is_file():
                        self.assertNotIn(password.encode(), path.read_bytes(), path.name)

    def test_every_powershell_passes_the_same_arguments(self) -> None:
        if len(self.runtimes) < 2:
            self.skipTest("fewer than two PowerShell on this host")
        tree = self.new_tree()
        received = []
        for number, (_, executable) in enumerate(self.runtimes):
            output = tree.base / f"run{number}"
            result = tree.launch(executable, ["-OutputDirectory", str(output)])
            self.assertEqual(result.returncode, 0, result.stderr)
            received.append([value.replace(str(output), "<output>") for value in tree.harness_call()["args"]
                             if not value.startswith("--run-id=")])
        for arguments in received[1:]:
            self.assertEqual(arguments, received[0])


class ExistingIndexRunTest(LauncherCase):

    def options(self, tree: Tree, output: Path) -> list[str]:
        home = tree.base / f"home {MARKER}"
        home.mkdir(exist_ok=True)
        return ["-OutputDirectory", str(output), "-ExistingHome", str(home), "-ExistingProject", f'pro "{MARKER}" ject']

    def test_the_index_is_passed_without_any_synthetic_dataset(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                output = tree.base / "run"
                result = tree.launch(executable, self.options(tree, output))
                self.assertEqual(result.returncode, 0, result.stderr)
                arguments = tree.harness_call()["args"]
                home = tree.base / f"home {MARKER}"
                self.assertIn(f"--existing-home={home}", arguments)
                if not WINDOWS:  # The recording JVM is a .cmd file on Windows, whose %* alters quotes.
                    self.assertIn(f'--existing-project=pro "{MARKER}" ject', arguments)
                for prefix in ("--dataset=", "--dimensions=", "--content-padding-chars=", "--postgres-",
                               "--prepare-existing=", "-Duser.home="):
                    self.assertFalse(any(value.startswith(prefix) for value in arguments), f"{prefix} in {arguments}")

    def test_no_result_file_names_the_project_or_a_path(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                output = tree.base / "run"
                result = tree.launch(executable, self.options(tree, output))
                self.assertEqual(result.returncode, 0, result.stderr)
                for name in ("summary.json", "environment.txt"):
                    content = (output / name).read_text(encoding="utf-8-sig")
                    self.assertNotIn(MARKER, content, name)
                    self.assertNotIn(tree.base.name, content, name)
                keys = keys_of((output / "environment.txt").read_text(encoding="utf-8"))
                self.assertEqual(list(keys), ENVIRONMENT_KEYS)
                self.assertEqual((keys["datasets"], keys["postgresHost"]), ("existing-index", "unknown"))

    def test_the_preparation_is_asked_by_its_option_only(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                result = tree.launch(executable, self.options(tree, tree.base / "run") + ["-PrepareProjection"])
                self.assertEqual(result.returncode, 0, result.stderr)
                self.assertIn("--prepare-existing=true", tree.harness_call()["args"])

    def test_incompatible_options_are_refused_before_anything_is_launched(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                existing = self.options(tree, tree.base / "run")
                for options, message in (
                        (existing[:4], "go together"),
                        (existing[:2] + existing[4:], "go together"),
                        (existing[:2] + ["-PrepareProjection"], "-PrepareProjection needs"),
                        (existing + ["-Only", "local:300"], "-Only applies to the synthetic datasets"),
                        (existing + ["-ContentPaddingChars", "10"], "-ContentPaddingChars applies to the synthetic"),
                        (existing + ["-PostgresUser", "bench"], "-PostgresUser applies to the synthetic datasets")):
                    with self.subTest(message=message, options=options[2:]):
                        self.assert_refused_untouched(tree, executable, options, message)

    def test_an_output_directory_inside_the_existing_home_is_refused(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                options = self.options(tree, tree.base / f"home {MARKER}" / "run")
                self.assert_refused_untouched(tree, executable, options, "must stay outside the MINOS home")

    def test_a_link_between_the_output_directory_and_the_existing_home_is_followed(self) -> None:
        for label, executable, tree in self.each_runtime():
            with self.subTest(runtime=label):
                home = tree.base / f"home {MARKER}"
                home.mkdir()
                link_directory(tree.base / "to-home", home)
                into_home = self.options(tree, tree.base / "to-home" / "run")
                home_by_link = self.options(tree, home / "run")
                home_by_link[3] = str(tree.base / "to-home")
                area = tree.base / "area"
                (area / "home").mkdir(parents=True)
                link_directory(tree.base / "to-area", area)
                home_below_link = self.options(tree, tree.base / "to-area" / "home" / "run")
                home_below_link[3] = str(area / "home")
                for options in (into_home, home_by_link, home_below_link):
                    with self.subTest(options=options):
                        self.assert_refused_untouched(tree, executable, options, "must stay outside the MINOS home")


class PlatformFunctionTest(LauncherCase):
    """The system-dependent functions, for both platforms whatever the host."""

    def evaluate(self, expressions: list[str], **added: str) -> list:
        """The value of each expression with the functions of the launcher; the same in every PowerShell."""
        answers = []
        with tempfile.TemporaryDirectory(prefix="minos-semantic-bench-") as directory:
            script = Path(directory) / "case.ps1"
            values = ",".join(f"({expression})" for expression in expressions)
            script.write_text(f"{EXTRACT}\nConvertTo-Json -Compress -InputObject @({values})\n", encoding="utf-8")
            for label, executable in self.runtimes:
                result = run_powershell(executable, [str(script)], clean_environment(LAUNCHER=str(SCRIPT), **added),
                                        Path(directory))
                self.assertEqual(result.returncode, 0, f"{label}: {result.stderr}")
                answers.append(json.loads(result.stdout))
        for answer in answers[1:]:
            self.assertEqual(answer, answers[0])
        return answers[0]

    def test_the_wrapper_and_the_jvm_have_the_name_of_the_platform(self) -> None:
        self.assertEqual(self.evaluate(["Get-MavenWrapperName 'Unix'", "Get-MavenWrapperName 'Win32NT'",
                                        "Get-JavaName 'Unix'", "Get-JavaName 'Win32NT'"]),
                         ["mvnw", "mvnw.cmd", "java", "java.exe"])

    def test_a_directory_contains_itself_and_what_is_below_with_the_separator_of_the_platform(self) -> None:
        cases = [("/srv/minos", "/srv/minos", "Unix", True), ("/srv/minos/run", "/srv/minos", "Unix", True),
                 ("/srv/minos/run", "/srv/minos/", "Unix", True), ("/srv/minos-run", "/srv/minos", "Unix", False),
                 ("/srv/Minos/run", "/srv/minos", "Unix", False), ("/srv", "/srv/minos", "Unix", False),
                 ("/srv", "/", "Unix", True),
                 (r"C:\Minos\run", r"c:\minos", "Win32NT", True), (r"C:\minos", r"C:\minos" + "\\", "Win32NT", True),
                 (r"C:\minos-run", r"C:\minos", "Win32NT", False)]
        self.assertEqual(self.evaluate([f"Test-InsideDirectory '{path}' '{directory}' '{platform}'"
                                        for path, directory, platform, _ in cases]),
                         [expected for *_, expected in cases])

    def test_the_processor_and_the_memory_of_linux_are_read_or_said_unknown(self) -> None:
        with tempfile.TemporaryDirectory(prefix="minos-semantic-bench-") as directory:
            described = Path(directory) / "cpuinfo"
            described.write_text("processor\t: 0\nvendor_id\t: Fixture\nmodel name\t: Fixture CPU @ 3.20GHz\n"
                                 "processor\t: 1\nmodel name\t: Other\n", encoding="utf-8")
            memory = Path(directory) / "meminfo"
            memory.write_text("MemTotal:       16384000 kB\nMemFree:         1000 kB\n", encoding="utf-8")
            silent = Path(directory) / "silent"
            silent.write_text("processor\t: 0\n", encoding="utf-8")
            self.assertEqual(self.evaluate([
                f"Get-ProcessorName 'Unix' '{described}'", f"Get-ProcessorName 'Unix' '{silent}'",
                f"Get-ProcessorName 'Unix' '{directory}/absent'",
                f"Get-PhysicalMemoryBytes 'Unix' '{memory}'", f"Get-PhysicalMemoryBytes 'Unix' '{silent}'",
                f"Get-PhysicalMemoryBytes 'Unix' '{directory}/absent'"]),
                ["Fixture CPU @ 3.20GHz", "unknown", "unknown", "16777216000", "unknown", "unknown"])

    def test_an_argument_is_quoted_so_that_the_jvm_reads_it_unchanged(self) -> None:
        self.assertEqual(self.evaluate([
            "ConvertTo-NativeArgument '--seed=7'", r"ConvertTo-NativeArgument 'C:\a\b'",
            r"ConvertTo-NativeArgument 'C:\a b\'", "ConvertTo-NativeArgument 'say \"hi\"'",
            "ConvertTo-NativeArgument ''"]),
            ["--seed=7", r"C:\a\b", '"C:\\a b\\\\"', r'"say \"hi\""', '""'])


if __name__ == "__main__":
    unittest.main()
