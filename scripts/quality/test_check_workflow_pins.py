#!/usr/bin/env python3
"""Self-test of check-workflow-pins.py: for each rule of the gate, one witness refused and one accepted,
on temporary trees and on mutated copies of the real workflows."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import re
import shutil
import tempfile
import unittest
from unittest import mock
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-workflow-pins.py"
_SPEC = importlib.util.spec_from_file_location("check_workflow_pins", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

REPOSITORY = Path(__file__).resolve().parents[2]
SHA = "3d3c42e5aac5ba805825da76410c181273ba90b1"
OTHER_SHA = "0123456789abcdef0123456789abcdef01234567"
PR_WORKFLOW = f"{gate.WORKFLOWS}/pr-ci.yml"
SONAR_HEADING = "## Jeton SonarCloud"
SONAR_REVIEW = f"{SONAR_HEADING} et code d'une pull request\n\nAction du scanner : `v8`, commit `{SHA}`.\n\n"
RELEASE_SCRIPTS = ("scripts/release/build-windows-installer.ps1", "scripts/release/iscc-provenance.ps1",
                   "scripts/release/test-iscc-provenance.ps1")

COVERED_PATHS = ("      - 'scripts/quality/check-workflow-pins.py'\n"
                 "      - '.github/workflows/release-windows.yml'\n")
WINDOWS_INSTALLER = ("name: Windows Installer Validation\n\non:\n"
                     f"  pull_request:\n    branches: [main, develop]\n    paths:\n{COVERED_PATHS}"
                     f"  push:\n    branches: [main, develop]\n    paths:\n{COVERED_PATHS}"
                     "\njobs:\n  qualify:\n    runs-on: windows-2022\n    timeout-minutes: 75\n    steps:\n"
                     f"      - uses: actions/checkout@{SHA} # v7\n        with:\n          persist-credentials: false\n")
INSTALLER_SCRIPT = ("param([string]$IsccPath, [string]$RequiredIsccVersion)\n"
                    "if ([string]::IsNullOrWhiteSpace($IsccPath) -ne [string]::IsNullOrWhiteSpace($RequiredIsccVersion)) {\n"
                    "  throw 'IsccPath and RequiredIsccVersion go together.'\n}\n"
                    "if ([string]::IsNullOrWhiteSpace($IsccPath)) {\n  $IsccCandidates = @('C:/Inno/ISCC.exe')\n}\n"
                    "Assert-IsccEngineVersion -Log $log -Expected $RequiredIsccVersion\n")

INNO_STEP = ("jobs:\n  build:\n    runs-on: windows-2022\n    steps:\n"
             "      - name: Install Inno Setup\n        shell: pwsh\n        run: |\n"
             "          choco install innosetup --version=6.7.1 --yes\n"
             "          $path = 'C:/Program Files (x86)/Inno Setup 6/ISCC.exe'\n"
             "          \"ISCC_PATH=$path\" >> $env:GITHUB_ENV\n"
             "      - name: Build\n        shell: pwsh\n"
             "        run: ./scripts/release/publish-windows-release.ps1 -IsccPath $env:ISCC_PATH "
             "-RequiredIsccVersion 6.7.1\n")


class TreeTest(unittest.TestCase):
    """A temporary tree in which the whole gate passes; each test mutates one place."""

    # The closed list of Docker Hub logins seen by the test: none in a temporary tree, the real one for the repository.
    docker_login_kept: dict | None = {}
    # The named writers of the Maven cache, on the same principle.
    maven_cache_writers: dict | None = {}

    def setUp(self):
        for name, entries in (("DOCKER_LOGIN_KEPT", self.docker_login_kept),
                              ("MAVEN_CACHE_WRITERS", self.maven_cache_writers)):
            if entries is not None:
                patcher = mock.patch.object(gate, name, entries)
                patcher.start()
                self.addCleanup(patcher.stop)
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(f"{gate.WORKFLOWS}/windows-installer.yml", WINDOWS_INSTALLER)
        self.write(RELEASE_SCRIPTS[0], INSTALLER_SCRIPT)
        self.write(RELEASE_SCRIPTS[1], "function Assert-IsccEngineVersion {}\n")
        self.write(RELEASE_SCRIPTS[2], "# tests\n")
        self.write(PR_WORKFLOW, job_workflow(TOKEN_CHECK + REFUSAL + scanner_step()))
        self.write(gate.SUPPLY_CHAIN_DOC, SONAR_REVIEW)

    def write(self, relative: str, content: str) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def failures(self) -> list[str]:
        return gate.check(self.root)[0]


class PinRulesTest(unittest.TestCase):

    def test_an_action_pinned_by_commit_sha_is_accepted_and_counted(self):
        failures, checked = gate.find_pin_violations("x.yml", f"    steps:\n      - uses: actions/checkout@{SHA} # v7\n")
        self.assertEqual([], failures)
        self.assertEqual(1, checked)

    def test_an_action_on_a_mutable_tag_is_refused(self):
        failures, checked = gate.find_pin_violations("x.yml", "    steps:\n      - uses: actions/checkout@v7\n")
        self.assertEqual(["x.yml:2: mutable uses ref actions/checkout@v7"], failures)
        self.assertEqual(1, checked)

    def test_a_local_action_is_neither_checked_nor_counted(self):
        self.assertEqual(([], 0), gate.find_pin_violations("x.yml", "      - uses: ./.github/actions/setup@main\n"))

    def test_an_inno_setup_pinned_to_the_qualified_version_is_accepted(self):
        text = "        run: choco install innosetup --version=6.7.1 --yes\n"
        self.assertEqual(([], 0), gate.find_pin_violations("x.yml", text))

    def test_an_unpinned_inno_setup_is_refused(self):
        failures, _checked = gate.find_pin_violations("x.yml", "        run: choco install innosetup --yes\n")
        self.assertEqual([f"x.yml:1: Inno Setup must be pinned to {gate.INNO_VERSION}"], failures)

    def test_an_inno_setup_version_read_from_a_pinned_env_is_accepted(self):
        text = ("env:\n  INNO_SETUP_VERSION: '6.7.1'\n"
                "        run: choco install innosetup --version=$env:INNO_SETUP_VERSION --yes\n")
        self.assertEqual(([], 0), gate.find_pin_violations("x.yml", text))

    def test_an_inno_setup_version_read_from_an_env_with_another_version_is_refused(self):
        text = ("env:\n  INNO_SETUP_VERSION: '6.2.0'\n"
                "        run: choco install innosetup --version=$env:INNO_SETUP_VERSION --yes\n")
        failures, _checked = gate.find_pin_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("x.yml:3: 'choco install innosetup' reads $env:INNO_SETUP_VERSION"))


class RunBlockTest(unittest.TestCase):

    def test_an_expression_inside_a_run_block_is_refused(self):
        text = "      - run: |\n          echo start\n          echo ${{ inputs.version }}\n"
        failures = gate.find_run_block_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("x.yml:3: '${{ ... }}' interpolated directly inside a run: block"))

    def test_an_expression_inside_an_inline_run_is_refused(self):
        failures = gate.find_run_block_violations("x.yml", "      - run: echo ${{ github.head_ref }}\n")
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("x.yml:1: "))

    def test_an_expression_routed_through_env_is_accepted(self):
        text = ("      - env:\n          VERSION: ${{ inputs.version }}\n        run: |\n"
                "          echo \"$VERSION\"\n          # a comment may name ${{ inputs.version }}\n"
                "      - uses: actions/checkout@abc\n        with:\n          ref: ${{ github.sha }}\n")
        self.assertEqual([], gate.find_run_block_violations("x.yml", text))

    def test_a_closed_enum_step_outcome_is_accepted(self):
        text = "      - run: echo ${{ steps.build.outcome }} ${{ steps.build.conclusion }}\n"
        self.assertEqual([], gate.find_run_block_violations("x.yml", text))


class InnoProvenanceTest(unittest.TestCase):

    def test_a_workflow_without_inno_setup_is_not_concerned(self):
        self.assertEqual([], gate.find_inno_setup_provenance_violations("x.yml", "jobs: {}\n"))

    def test_a_named_install_step_that_exports_and_forwards_iscc_path_is_accepted(self):
        self.assertEqual([], gate.find_inno_setup_provenance_violations("x.yml", INNO_STEP))

    def test_choco_install_outside_a_named_inno_setup_step_is_refused(self):
        text = INNO_STEP.replace("- name: Install Inno Setup", "- name: Install compiler")
        self.assertEqual(["x.yml: 'choco install innosetup' found outside an identifiable Inno Setup install step "
                          "(expected a step name containing 'Inno Setup'); cannot verify compiler provenance."],
                         gate.find_inno_setup_provenance_violations("x.yml", text))

    def test_an_ambiguous_iscc_search_is_refused(self):
        text = INNO_STEP.replace("          $path = 'C:/Program Files (x86)/Inno Setup 6/ISCC.exe'\n",
                                 "          $path = (Get-Command ISCC.exe).Source\n")
        failures = gate.find_inno_setup_provenance_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertIn("('Get-Command ISCC.exe')", failures[0])

    def test_an_install_step_that_does_not_export_iscc_path_is_refused(self):
        text = INNO_STEP.replace("          \"ISCC_PATH=$path\" >> $env:GITHUB_ENV\n", "")
        failures = gate.find_inno_setup_provenance_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertIn("does not export a resolved ISCC_PATH", failures[0])

    def test_a_workflow_that_never_forwards_iscc_path_is_refused(self):
        text = INNO_STEP.replace(" -IsccPath $env:ISCC_PATH", "")
        failures = gate.find_inno_setup_provenance_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertIn("no step forwards -IsccPath", failures[0])


class IsccPropagationTest(unittest.TestCase):

    def test_a_setup_building_invocation_with_both_flags_is_accepted(self):
        self.assertEqual([], gate.find_iscc_propagation_violations("x.yml", INNO_STEP))

    def test_a_setup_building_invocation_without_the_qualified_compiler_is_refused(self):
        text = INNO_STEP.replace(" -IsccPath $env:ISCC_PATH -RequiredIsccVersion 6.7.1", " -ValidateOnly")
        failures = gate.find_iscc_propagation_violations("x.yml", text)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("x.yml:13: publish-windows-release.ps1 can compile a setup here but "
                                               "the invocation does not pass -IsccPath, -RequiredIsccVersion"))

    def test_a_publish_only_invocation_is_exempt(self):
        text = INNO_STEP.replace(" -IsccPath $env:ISCC_PATH -RequiredIsccVersion 6.7.1", " -PublishOnly")
        self.assertEqual([], gate.find_iscc_propagation_violations("x.yml", text))

    def test_a_workflow_that_does_not_install_inno_setup_is_not_concerned(self):
        text = "        run: ./scripts/release/build-local-windows-candidate.ps1\n"
        self.assertEqual([], gate.find_iscc_propagation_violations("x.yml", text))


class WindowsQualificationCoverageTest(TreeTest):

    def coverage(self) -> list[str]:
        return gate.find_windows_qualification_coverage_violations(self.root)

    def test_filters_that_cover_the_release_workflow_and_the_gate_are_accepted(self):
        self.assertEqual([], self.coverage())

    def test_a_missing_windows_qualification_workflow_is_refused(self):
        (self.root / gate.WORKFLOWS / "windows-installer.yml").unlink()
        self.assertEqual([".github/workflows/windows-installer.yml: Windows qualification workflow not found"],
                         self.coverage())

    def test_a_trigger_without_paths_filter_is_refused(self):
        self.write(f"{gate.WORKFLOWS}/windows-installer.yml",
                   WINDOWS_INSTALLER.replace(f"  push:\n    branches: [main, develop]\n    paths:\n{COVERED_PATHS}",
                                             "  push:\n    branches: [main, develop]\n"))
        self.assertEqual([".github/workflows/windows-installer.yml: no 'push' paths filter found; cannot verify that "
                          "Windows qualification covers the release workflow."], self.coverage())

    def test_filters_that_no_longer_cover_the_release_workflow_are_refused(self):
        self.write(f"{gate.WORKFLOWS}/windows-installer.yml",
                   WINDOWS_INSTALLER.replace("      - '.github/workflows/release-windows.yml'\n", ""))
        self.assertEqual([f".github/workflows/windows-installer.yml: '{trigger}' paths filter does not include "
                          "'.github/workflows/release-windows.yml'; changing it would skip Windows qualification."
                          for trigger in ("pull_request", "push")], self.coverage())

    def test_pull_request_and_push_filters_that_differ_are_refused(self):
        self.write(f"{gate.WORKFLOWS}/windows-installer.yml",
                   WINDOWS_INSTALLER.replace("  push:\n    branches: [main, develop]\n    paths:\n",
                                             "  push:\n    branches: [main, develop]\n    paths:\n      - 'docker/**'\n"))
        self.assertEqual([".github/workflows/windows-installer.yml: pull_request and push paths filters differ; a "
                          "change qualified on a PR must be re-qualified on the branch it lands on."], self.coverage())


class InstallerScriptTest(TreeTest):

    def script_failures(self) -> list[str]:
        return gate.check_build_windows_installer_script(self.root)

    def test_a_script_that_honours_and_proves_the_qualified_compiler_is_accepted(self):
        self.assertEqual([], self.script_failures())

    def test_a_missing_installer_script_is_refused(self):
        (self.root / RELEASE_SCRIPTS[0]).unlink()
        self.assertEqual([f"{RELEASE_SCRIPTS[0]}: script not found"], self.script_failures())

    def test_a_script_without_an_iscc_path_parameter_is_refused(self):
        self.write(RELEASE_SCRIPTS[0], "param([string]$Version)\n")
        failures = self.script_failures()
        self.assertEqual(1, len(failures))
        self.assertIn("does not accept an -IsccPath parameter", failures[0])

    def test_a_script_that_never_branches_on_iscc_path_is_refused(self):
        self.write(RELEASE_SCRIPTS[0], "param([string]$IsccPath)\nAssert-IsccEngineVersion\n")
        failures = self.script_failures()
        self.assertTrue(any("does not branch on whether -IsccPath was supplied" in failure for failure in failures))
        self.assertTrue(any("does not reject a half-qualified invocation" in failure for failure in failures))

    def test_an_ambiguous_search_before_the_guard_is_refused(self):
        self.write(RELEASE_SCRIPTS[0], "$IsccCandidates = @('a')\n" + INSTALLER_SCRIPT)
        failures = self.script_failures()
        self.assertEqual(1, len(failures))
        self.assertIn("ambiguous ISCC candidate search appears before the -IsccPath guard", failures[0])

    def test_a_script_that_does_not_assert_the_engine_version_is_refused(self):
        self.write(RELEASE_SCRIPTS[0], INSTALLER_SCRIPT.replace("Assert-IsccEngineVersion", "Write-Host"))
        failures = self.script_failures()
        self.assertEqual(1, len(failures))
        self.assertIn("does not assert the engine version", failures[0])

    def test_a_script_that_accepts_a_half_qualified_invocation_is_refused(self):
        self.write(RELEASE_SCRIPTS[0], INSTALLER_SCRIPT.replace(
            " -ne [string]::IsNullOrWhiteSpace($RequiredIsccVersion)", ""))
        failures = self.script_failures()
        self.assertEqual(1, len(failures))
        self.assertIn("does not reject a half-qualified invocation", failures[0])

    def test_a_missing_provenance_helper_is_refused(self):
        (self.root / RELEASE_SCRIPTS[1]).unlink()
        self.assertEqual([f"{RELEASE_SCRIPTS[1]}: required Inno Setup provenance file not found"], self.script_failures())


class FloatingRunnerTest(TreeTest):

    def runners(self, text: str) -> tuple[list[str], int]:
        return gate.find_floating_runner_violations("x.yml", text)

    def test_a_versioned_runner_image_is_accepted_and_counted(self):
        self.assertEqual(([], 2), self.runners("jobs:\n  a:\n    runs-on: ubuntu-24.04\n  b:\n    runs-on: 'windows-2022'\n"))

    def test_a_floating_runner_image_is_refused(self):
        failures, count = self.runners("jobs:\n  a:\n    runs-on: ubuntu-latest\n    timeout-minutes: 10\n")
        self.assertEqual(["x.yml:3: floating runner image 'ubuntu-latest' -- pin a versioned runner image "
                          "(ubuntu-24.04, windows-2022): '-latest' changes without a commit."], failures)
        self.assertEqual(1, count)

    def test_a_floating_label_in_a_flow_or_block_sequence_is_refused(self):
        flow = self.runners("jobs:\n  a:\n    runs-on: [self-hosted, linux-latest]\n")[0]
        block = self.runners("jobs:\n  a:\n    runs-on:\n      - self-hosted\n      - windows-latest\n    steps: []\n")[0]
        self.assertEqual(1, len(flow))
        self.assertTrue(flow[0].startswith("x.yml:3: floating runner image 'linux-latest'"))
        self.assertEqual(1, len(block))
        self.assertTrue(block[0].startswith("x.yml:5: floating runner image 'windows-latest'"))

    def test_a_floating_label_chosen_through_a_matrix_is_refused(self):
        text = ("jobs:\n  verify:\n    strategy:\n      matrix:\n        os: [ubuntu-24.04, macos-latest]\n"
                "    runs-on: ${{ matrix.os }}\n")
        failures, count = self.runners(text)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith("x.yml:5: floating runner image 'macos-latest'"))
        self.assertEqual(1, count)

    def test_comments_and_non_runner_names_ending_in_latest_are_accepted(self):
        text = ("# ubuntu-latest used to float under this workflow\njobs:\n  a:\n"
                "    runs-on: ubuntu-24.04  # was ubuntu-latest\n    steps:\n"
                "      - run: docker pull example/image:latest && echo cache-latest\n")
        self.assertEqual(([], 1), self.runners(text))

    def test_the_whole_gate_names_a_floating_runner_of_any_workflow(self):
        self.write(f"{gate.WORKFLOWS}/release.yml", "jobs:\n  publish:\n    runs-on: ubuntu-latest\n    timeout-minutes: 5\n")
        failures = self.failures()
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(".github/workflows/release.yml:3: floating runner image 'ubuntu-latest'"))


class WholeGateTest(TreeTest):

    def test_a_tree_in_agreement_is_accepted_with_its_counters(self):
        self.assertEqual(([], 2, 2), gate.check(self.root))

    def test_the_root_option_points_the_gate_at_another_tree(self):
        stdout, stderr = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            self.assertEqual(0, gate.main(["--root", str(self.root)]))
        self.assertIn("WORKFLOW SUPPLY-CHAIN PIN GATE SUCCESS (external uses=2, runs-on=2, Inno=6.7.1)", stdout.getvalue())
        self.write(f"{gate.WORKFLOWS}/release.yml", "jobs:\n  a:\n    runs-on: ubuntu-latest\n")
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            self.assertEqual(1, gate.main(["--root", str(self.root)]))
        self.assertIn("WORKFLOW SUPPLY-CHAIN PIN GATE FAILED", stderr.getvalue())
        self.assertIn(" - .github/workflows/release.yml:3: floating runner image 'ubuntu-latest'", stderr.getvalue())


class RepositoryTest(TreeTest):

    docker_login_kept = None
    maven_cache_writers = None

    def copy_repository(self) -> None:
        shutil.rmtree(self.root / gate.WORKFLOWS)
        shutil.copytree(REPOSITORY / gate.WORKFLOWS, self.root / gate.WORKFLOWS)
        for relative in RELEASE_SCRIPTS:
            (self.root / relative).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(REPOSITORY / relative, self.root / relative)
        # The section alone: the rest of the page names scripts that this copy does not hold.
        page = (REPOSITORY / gate.SUPPLY_CHAIN_DOC).read_text(encoding="utf-8")
        self.assertIn(SONAR_HEADING, page)
        self.write(gate.SUPPLY_CHAIN_DOC,
                   SONAR_HEADING + page.split(SONAR_HEADING, 1)[1].split("\n## ", 1)[0] + "\n")

    def mutate(self, name: str, old: str, new: str) -> None:
        path = self.root / gate.WORKFLOWS / name
        text = path.read_text(encoding="utf-8")
        self.assertIn(old, text)
        path.write_text(text.replace(old, new, 1), encoding="utf-8")

    def test_the_repository_passes_the_gate(self):
        failures, checked, runners = gate.check(REPOSITORY)
        self.assertEqual([], failures)
        self.assertGreater(checked, 0)
        self.assertGreater(runners, 0)

    def test_a_copy_of_the_repository_is_accepted_then_each_mutation_is_named(self):
        self.copy_repository()
        self.assertEqual([], self.failures())
        self.mutate("intellij-plugin-release.yml", "runs-on: ubuntu-24.04", "runs-on: ubuntu-latest")
        self.mutate("release-windows.yml", f"actions/checkout@{SHA}", "actions/checkout@v7")
        self.mutate("pr-ci.yml", "os: [ubuntu-24.04, windows-2022]", "os: [ubuntu-latest, windows-2022]")
        failures = self.failures()
        for expected in (".github/workflows/intellij-plugin-release.yml:", "floating runner image 'ubuntu-latest'",
                         ".github/workflows/release-windows.yml:", "mutable uses ref actions/checkout@v7",
                         ".github/workflows/pr-ci.yml:"):
            self.assertTrue(any(expected in failure for failure in failures), expected)
        self.assertEqual(3, len(failures))

    def test_job_hardening_mutations_of_the_repository_are_named(self):
        self.copy_repository()
        self.mutate("secret-scan.yml", "          persist-credentials: false\n", "")
        self.mutate("pr-ci.yml", "    timeout-minutes: 90\n", "")
        self.mutate("docker-release-validation.yml", "          docker logout\n", "")
        failures = self.failures()
        for expected in (".github/workflows/secret-scan.yml:", "actions/checkout without 'persist-credentials: false'",
                         "job 'verify' runs on a runner without timeout-minutes",
                         "job 'provider-complete-image' runs code while logged in to Docker Hub"):
            self.assertTrue(any(expected in failure for failure in failures), expected)
        self.assertEqual(3, len(failures))

    def test_a_kept_login_that_disappears_from_the_repository_is_a_stale_entry(self):
        self.copy_repository()
        self.mutate("docker-upgrade-qualification.yml", "uses: docker/login-action@", "uses: example/not-a-login@")
        self.assertEqual([".github/workflows/docker-upgrade-qualification.yml: job 'real-docker-upgrade' is listed in "
                          "DOCKER_LOGIN_KEPT but no longer logs in to Docker Hub -- remove the entry."], self.failures())

    def test_the_test_jobs_log_out_after_pulling_the_postgresql_test_image(self):
        self.assertNotIn(("pr-ci.yml", "verify"), gate.DOCKER_LOGIN_KEPT)
        self.assertNotIn(("code-audit.yml", "mutation"), gate.DOCKER_LOGIN_KEPT)
        self.copy_repository()
        self.mutate("pr-ci.yml", "          trap log_out EXIT\n", "")
        self.mutate("pr-ci.yml", "log_out() { docker logout || ", "log_out() { true || ")
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        self.assertIn("job 'verify' runs code while logged in to Docker Hub", failures[0])

    def test_the_testcontainers_guard_is_neither_required_nor_accepted(self):
        # AUD-DEP-14: no test starts a container any more, so no job declares a Testcontainers pull policy.
        for name in ("TESTCONTAINERS_PREPULL", "TESTCONTAINERS_GUARD_ENV", "TESTCONTAINERS_GUARD_CLASS"):
            self.assertFalse(hasattr(gate, name), name)
        self.copy_repository()
        for workflow in ("pr-ci.yml", "code-audit.yml"):
            self.assertNotIn("TESTCONTAINERS_", (self.root / gate.WORKFLOWS / workflow).read_text(encoding="utf-8"))
        self.mutate("code-audit.yml", "    env:\n      DOCKERHUB_USERNAME:",
                    "    env:\n      TESTCONTAINERS_PULL_POLICY: example.Policy\n      DOCKERHUB_USERNAME:")
        self.assertEqual([], self.failures())

    def assert_trap_mutation_refused(self, workflow: str, job: str, mutated: str) -> None:
        self.copy_repository()
        self.mutate(workflow, "          trap log_out EXIT\n", mutated)
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        self.assertIn(f"job '{job}' writes 'docker logout' in the step after the login but never runs it", failures[0])

    def test_removing_or_commenting_the_exit_trap_of_the_real_workflows_is_refused(self):
        for workflow, job, mutated in (("pr-ci.yml", "verify", ""),
                                       ("pr-ci.yml", "verify", "          # trap log_out EXIT\n"),
                                       ("pr-ci.yml", "verify", "          trap - EXIT\n"),
                                       ("code-audit.yml", "mutation", ""),
                                       ("code-audit.yml", "mutation", "          # trap log_out EXIT\n")):
            with self.subTest(workflow=workflow, mutated=mutated):
                self.assert_trap_mutation_refused(workflow, job, mutated)

    def test_the_logout_step_of_a_test_job_runs_no_repository_code(self):
        self.copy_repository()
        self.mutate("pr-ci.yml", '          docker pull "$IMAGE"\n',
                    '          docker pull "$IMAGE"\n          bash scripts/dev/start-test-postgres.sh --github-env\n')
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        self.assertIn("job 'verify' runs repository code in the step that logs out of Docker Hub", failures[0])

    def test_no_exception_list_for_a_secret_and_repository_code_is_declared(self):
        # Scenario "Entrée de liste sans objet": the step-level closed list is gone, and no other takes its place.
        self.assertFalse(hasattr(gate, "SECRET_WITH_REPOSITORY_CODE_KEPT"))
        self.assertEqual([], [name for name in vars(gate) if name.startswith("SECRET_") and name.endswith("_KEPT")])
        self.assertEqual([], gate.check(REPOSITORY)[0])
        stdout = io.StringIO()
        with contextlib.redirect_stdout(stdout):
            self.assertEqual(0, gate.main(["--root", str(REPOSITORY)]))
        self.assertNotIn("secret + repository code kept", stdout.getvalue())

    def test_the_token_moved_to_the_job_is_named(self):
        self.copy_repository()
        self.mutate("pr-ci.yml", "    name: SonarCloud analysis (Linux and Windows coverage)\n",
                    "    name: SonarCloud analysis (Linux and Windows coverage)\n    env:\n"
                    "      SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}\n")
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        self.assertIn("pr-ci.yml", failures[0])
        self.assertIn("job env: references secrets.SONAR_TOKEN", failures[0])

    def test_the_docker_hub_identifier_of_each_real_job_env_is_judged_by_its_reference(self):
        # AUD-SEC-23, scenario "Dépôt conforme", then each form of the finding on the real workflows.
        self.copy_repository()
        self.assertEqual([], self.failures())
        judged = {path.name: path.read_text(encoding="utf-8")
                  for path in sorted((self.root / gate.WORKFLOWS).glob("*.yml"))
                  if IDENTIFIER_ENTRY in path.read_text(encoding="utf-8")
                  and gate.triggers_on_pull_request(path.read_text(encoding="utf-8"))}
        self.assertIn("pr-ci.yml", judged)
        token = IDENTIFIER_ENTRY.replace("secrets.DOCKERHUB_USERNAME", "secrets.SONAR_TOKEN")
        folded = "      DOCKERHUB_USERNAME: >-\n        ${{ secrets.SONAR_TOKEN }}\n"
        for name, text in judged.items():
            line = text.splitlines().index(IDENTIFIER_ENTRY.rstrip("\n")) + 1
            for mutated, refused in ((token, line), (folded, line),
                                     *((IDENTIFIER_ENTRY + entry, line + 1) for entry in UNREADABLE_ENTRIES)):
                with self.subTest(workflow=name, mutated=mutated):
                    self.write(f"{gate.WORKFLOWS}/{name}", text.replace(IDENTIFIER_ENTRY, mutated, 1))
                    self.assert_only_failure(f"{gate.WORKFLOWS}/{name}:{refused}: job env")
            self.write(f"{gate.WORKFLOWS}/{name}", text)

    def test_the_analysis_job_of_the_repository_runs_no_repository_code(self):
        # Scenario "Job à secret qui compile dans une autre étape", on the real workflow.
        self.copy_repository()
        self.mutate("pr-ci.yml", "      - name: Check that the analysis token is available\n",
                    "      - name: Build the candidate\n        shell: bash\n        run: ./mvnw -B -ntp -DskipTests install\n\n"
                    "      - name: Check that the analysis token is available\n")
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        for expected in (".github/workflows/pr-ci.yml:", "job 'sonar'", "step 'Check that the analysis token is available'",
                         "step 'Build the candidate'", "SONAR_TOKEN"):
            self.assertIn(expected, failures[0])

    def test_the_analysis_token_of_the_repository_is_seen_in_every_form(self):
        build = ("      - name: Check that the analysis token is available\n",
                 "      - name: Build the candidate\n        shell: bash\n        run: ./mvnw -B -ntp -DskipTests install\n\n"
                 "      - name: Check that the analysis token is available\n")
        for value in ("secrets['SONAR_TOKEN']", "SECRETS.SONAR_TOKEN", "toJSON(secrets)"):
            with self.subTest(value=value):
                self.copy_repository()
                text = (self.root / PR_WORKFLOW).read_text(encoding="utf-8")
                self.write(PR_WORKFLOW, text.replace("${{ secrets.SONAR_TOKEN }}", f"${{{{ {value} }}}}"))
                self.assertEqual([], self.failures())
                self.mutate("pr-ci.yml", *build)
                self.assert_only_failure(f"{PR_WORKFLOW}:", "job 'sonar'", "step 'Build the candidate'")

    def test_the_verify_job_of_the_repository_is_not_named_for_its_registry_login(self):
        # Scenario "Connexion à un registre": docker/login-action keeps its own rule (AUD-DEP-13).
        text = (REPOSITORY / gate.WORKFLOWS / "pr-ci.yml").read_text(encoding="utf-8")
        self.assertIn("password: ${{ secrets.DOCKERHUB_TOKEN }}", text)
        self.assertEqual([], gate.find_secret_violations(".github/workflows/pr-ci.yml", text))

    def test_the_analysis_job_of_the_repository_refuses_a_scanner_configuration(self):
        # Scenario "Job d'analyse sans contrôle du fichier de configuration", on the real workflow.
        self.copy_repository()
        text = (self.root / gate.WORKFLOWS / "pr-ci.yml").read_text(encoding="utf-8")
        self.assertIn("sonar-project.properties", text)
        path = self.root / gate.WORKFLOWS / "pr-ci.yml"
        path.write_text(text.replace("sonar-project.properties", "scanner.cfg"), encoding="utf-8")
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        for expected in (".github/workflows/pr-ci.yml:", "job 'sonar'", "sonar-project.properties"):
            self.assertIn(expected, failures[0])

    def test_the_analysis_step_of_the_repository_writes_its_host(self):
        # Scenario "Hôte de l'analyse absent du workflow", on the real workflow.
        self.copy_repository()
        self.mutate("pr-ci.yml", "-Dsonar.host.url=https://sonarcloud.io", "-Dsonar.verbose=false")
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        for expected in (".github/workflows/pr-ci.yml:", "job 'sonar'", "sonar.host.url"):
            self.assertIn(expected, failures[0])

    def test_the_analysis_action_of_the_repository_moved_without_its_review_is_refused(self):
        # AUD-DEP-20, on the real workflow and the real section of the page.
        self.copy_repository()
        text = (self.root / PR_WORKFLOW).read_text(encoding="utf-8")
        commit, version = re.search(r"sonarqube-scan-action@([0-9a-f]{40}) # (v[0-9.]+)", text).groups()
        for moved in (f"{OTHER_SHA} # {version}", f"{commit} # v0.0.1"):
            with self.subTest(moved=moved):
                self.write(PR_WORKFLOW, text.replace(f"{commit} # {version}", moved))
                failures = self.failures()
                self.assertEqual(1, len(failures), failures)
                for expected in (PR_WORKFLOW, gate.SUPPLY_CHAIN_DOC, *moved.split(" # "), commit, version):
                    self.assertIn(expected, failures[0])

    def assert_only_failure(self, *expected: str) -> None:
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        for part in expected:
            self.assertIn(part, failures[0])

    def step_line(self, workflow: str, name: str) -> int:
        lines = (self.root / gate.WORKFLOWS / workflow).read_text(encoding="utf-8").splitlines()
        return lines.index(f"      - name: {name}") + 1

    def test_a_maven_cache_of_the_repository_that_is_no_longer_read_only_is_named(self):
        # Scenario "Lecture seule retirée", on the real workflows.
        for mutated in ("", "          cache-read-only: false\n"):
            with self.subTest(mutated=mutated):
                self.copy_repository()
                self.assertEqual([], self.failures())
                self.mutate("m0-java-ci.yml", "          cache-read-only: true\n", mutated)
                text = (self.root / gate.WORKFLOWS / "m0-java-ci.yml").read_text(encoding="utf-8")
                line = next(number for number, step in gate._steps(gate._jobs(text)[0][2])
                            if any("actions/setup-java@" in content for content in step))
                self.assert_only_failure(f"{gate.WORKFLOWS}/m0-java-ci.yml:{line}: ", "cache-read-only: true")

    def test_verify_writing_the_maven_cache_outside_main_is_named(self):
        # Scenario "Verify écrit depuis une pull request", on the real workflow.
        expression = "${{ github.ref != 'refs/heads/main' }}"
        for mutated in ("false", "true", "${{ github.ref == 'refs/heads/main' }}",
                        "${{ github.ref != 'refs/heads/main' && false }}", "${{ github.event_name != 'pull_request' }}"):
            with self.subTest(mutated=mutated):
                self.copy_repository()
                self.assertEqual([], self.failures())
                self.mutate("pr-ci.yml", f"cache-read-only: {expression}", f"cache-read-only: {mutated}")
                self.assert_only_failure(f"{PR_WORKFLOW}:", "job 'verify'", expression)

    def test_a_fallback_of_the_repository_that_saves_a_cache_is_named(self):
        # Scenario "Cache enregistré par une pull request", on the real workflow.
        for action in ("actions/cache", "actions/cache/save"):
            with self.subTest(action=action):
                self.copy_repository()
                self.assertEqual([], self.failures())
                line = self.step_line("windows-installer.yml", "Fall back to the latest Maven cache of main (pull request)")
                self.mutate("windows-installer.yml", "uses: actions/cache/restore@", f"uses: {action}@")
                self.assert_only_failure(f"{gate.WORKFLOWS}/windows-installer.yml:{line}: ", f"{action} ",
                                         "actions/cache/restore")

    def test_a_release_that_no_longer_writes_the_maven_cache_is_a_stale_exception(self):
        # Scenario "Exception périmée", on the real workflow.
        for mutated in ("", "          cache: maven\n          cache-read-only: true\n"):
            with self.subTest(mutated=mutated):
                self.copy_repository()
                self.assertEqual([], self.failures())
                self.mutate("release-windows.yml", "          cache: maven\n", mutated)
                self.assert_only_failure(f"{gate.WORKFLOWS}/release-windows.yml", "job 'build'", "MAVEN_CACHE_WRITERS")

    def test_a_named_writer_whose_workflow_is_gone_is_a_stale_exception(self):
        self.copy_repository()
        (self.root / gate.WORKFLOWS / "release-windows.yml").unlink()
        self.assertTrue(any("MAVEN_CACHE_WRITERS" in failure for failure in self.failures()))

    def test_each_named_writer_of_the_maven_cache_has_a_reason(self):
        self.assertEqual({("release-windows.yml", "build")}, set(gate.MAVEN_CACHE_WRITERS))
        self.assertTrue(all(reason.strip() for reason in gate.MAVEN_CACHE_WRITERS.values()))


class MavenCacheTest(TreeTest):
    """AUD-DEP-22: the forms of a step the Maven cache rule reads, on small workflows."""

    LABEL = f"{gate.WORKFLOWS}/x.yml"

    def workflow(self, steps: str, on: str = "push") -> list[str]:
        self.write(self.LABEL, f"name: x\non:\n  {on}:\njobs:\n  build:\n    runs-on: ubuntu-24.04\n"
                               f"    timeout-minutes: 10\n    steps:\n{steps}")
        return self.failures()

    def setup_java(self, inputs: str, action: str = "actions/setup-java") -> str:
        return f"      - name: Java\n        # a comment\n        uses: {action}@{SHA}\n        with:\n{inputs}"

    def test_a_read_only_maven_cache_is_accepted_quoted_or_not(self):
        for cache, read_only in (("maven", "true"), ("'maven'", '"true"'), ("maven # why", "true # why")):
            with self.subTest(cache=cache):
                self.assertEqual([], self.workflow(self.setup_java(
                    f"          cache: {cache}\n          # why\n          cache-read-only: {read_only}\n")))

    def test_a_maven_cache_that_may_be_written_is_refused_at_the_line_of_its_step(self):
        for inputs in ("          cache: maven\n", "          cache: 'maven'\n          cache-read-only: 'false'\n",
                       "          Cache: maven\n", '          "cache": maven\n',
                       "          cache: maven\n          # cache-read-only: true\n",
                       "          cache: maven\n          cache-read-only: ${{ github.ref != 'refs/heads/main' }}\n"):
            with self.subTest(inputs=inputs):
                failures = self.workflow(self.setup_java(inputs))
                self.assertEqual(1, len(failures), failures)
                self.assertTrue(failures[0].startswith(f"{self.LABEL}:9: "), failures[0])

    def test_the_option_of_another_step_or_mapping_does_not_make_a_cache_read_only(self):
        steps = (self.setup_java("          cache: maven\n") + "        env:\n          cache-read-only: true\n"
                 + f"      - uses: example/other@{SHA}\n        with:\n          cache-read-only: true\n")
        self.assertEqual(1, len(self.workflow(steps)))

    def test_a_step_written_without_a_name_or_with_its_inputs_first_is_read(self):
        for step in (f"      - uses: actions/setup-java@{SHA}\n        with:\n          cache: maven\n",
                     f"      - with:\n          cache: maven\n        uses: Actions/Setup-Java@{SHA}\n"):
            with self.subTest(step=step):
                self.assertEqual(1, len(self.workflow(step)))

    def test_a_cache_the_gate_cannot_read_is_refused(self):
        flow = f"      - uses: actions/setup-java@{SHA}\n        with: {{cache: maven, cache-read-only: true}}\n"
        for step in (self.setup_java("          cache: ${{ matrix.cache }}\n          cache-read-only: true\n"),
                     self.setup_java("          cache: >-\n            maven\n"), flow):
            with self.subTest(step=step):
                failures = self.workflow(step)
                self.assertEqual(1, len(failures), failures)
                self.assertIn(f"{self.LABEL}:9: ", failures[0])

    def test_a_java_setup_without_a_maven_cache_is_not_concerned(self):
        for inputs in ("          java-version: '21'\n", "          cache: gradle\n", "          cache: ''\n"):
            with self.subTest(inputs=inputs):
                self.assertEqual([], self.workflow(self.setup_java(inputs)))
        self.assertEqual([], self.workflow(self.setup_java("          cache: maven\n", action="example/other")))

    def test_saving_a_cache_is_refused_only_when_a_pull_request_starts_the_workflow(self):
        for action, expected in (("actions/cache", 1), ("actions/cache/save", 1), ("actions/cache/restore", 0)):
            with self.subTest(action=action):
                step = f"      - uses: {action}@{SHA}\n        with:\n          path: x\n          key: y\n"
                failures = self.workflow(step, on="pull_request")
                self.assertEqual(expected, len(failures), failures)
                self.assertTrue(all(failure.startswith(f"{self.LABEL}:9: {action} ") for failure in failures), failures)
                self.assertEqual([], self.workflow(step, on="push"))

    def test_a_named_writer_is_accepted_for_its_job_only(self):
        with mock.patch.object(gate, "MAVEN_CACHE_WRITERS", {("x.yml", "build"): "reason"}):
            self.assertEqual([], self.workflow(self.setup_java("          cache: maven\n")))
        with mock.patch.object(gate, "MAVEN_CACHE_WRITERS", {("x.yml", "other"): "reason"}):
            failures = self.workflow(self.setup_java("          cache: maven\n"))
        self.assertEqual(2, len(failures), failures)
        self.assertIn("job 'other' is listed in MAVEN_CACHE_WRITERS", failures[1])

    def test_an_input_written_below_its_key_is_refused(self):
        for inputs in ("          cache:\n            maven\n", "          {cache: maven}\n",
                       "          <<: *inputs\n", "          cache: gradle\n            maven\n"):
            with self.subTest(inputs=inputs):
                failures = self.workflow(self.setup_java(inputs))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("a cache this gate cannot read", failures[0])
        self.assertEqual([], self.workflow(self.setup_java(
            "          java-version: |\n            21\n            17\n          cache: maven\n"
            "          cache-read-only: true\n")), "another input may span several lines")


class WorkflowStructureTest(TreeTest):
    """The keys of a workflow, of its jobs and of its steps are plain: any other form would hide a step from the rules."""

    LABEL = f"{gate.WORKFLOWS}/x.yml"
    HEAD = "name: x\non:\n  push:\n"
    JOB = "  build:\n    runs-on: ubuntu-24.04\n    timeout-minutes: 10\n"
    JAVA = f"actions/setup-java@{SHA}"

    def refusals(self, text: str) -> list[str]:
        self.write(self.LABEL, text)
        return [failure for failure in self.failures() if "cannot read" in failure]

    def steps(self, steps: str) -> str:
        return f"{self.HEAD}jobs:\n{self.JOB}{steps}"

    def assert_unreadable(self, text: str, line: int) -> None:
        failures = self.refusals(text)
        self.assertEqual(1, len(failures), failures)
        self.assertTrue(failures[0].startswith(f"{self.LABEL}:{line}: "), failures[0])

    def test_plain_steps_are_accepted_in_every_layout(self):
        for steps in (f"    steps:\n      - name: a\n        uses: {self.JAVA} # v6\n      - run: echo ok\n",
                      f"    steps:\n    - uses: {self.JAVA}\n    -\n      uses: '{self.JAVA}'\n",
                      "    steps:\n      - uses: ./.github/actions/x\n      - uses: './.github/actions/y'\n",
                      "    steps:\n      - run: |\n          *) echo \"uses\": x ;;\n          &1\n"):
            with self.subTest(steps=steps):
                self.assertEqual([], self.refusals(self.steps(steps)))

    def test_a_step_that_is_not_a_block_of_plain_keys_is_refused(self):
        for step in (f"{{uses: {self.JAVA}, with: {{cache: maven}}}}", "*java", f"&java\n        uses: {self.JAVA}",
                     f'"uses": {self.JAVA}', f"'uses': {self.JAVA}", f"name: a\n        \"uses\": {self.JAVA}",
                     f"? uses\n        : {self.JAVA}", f"uses : {self.JAVA}", f"<<: *java\n        name: a",
                     f"\n        {{uses: {self.JAVA}}}", ""):
            with self.subTest(step=step):
                self.assert_unreadable(self.steps(f"    steps:\n      - {step}\n"), 9)

    def test_an_action_the_gate_cannot_read_is_refused(self):
        for value in (f"\n          {self.JAVA}", f">-\n          {self.JAVA}", "*action", f"&action {self.JAVA}",
                      "actions/setup-java", "docker://alpine:3"):
            with self.subTest(value=value):
                self.assert_unreadable(self.steps(f"    steps:\n      - name: a\n        uses: {value}\n"), 9)

    def test_a_list_of_steps_that_is_not_a_block_sequence_is_refused(self):
        for steps in ("    steps: *steps\n", "    steps: &steps\n      - run: echo ok\n",
                      f"    steps: [{{uses: {self.JAVA}}}]\n", f"    steps:\n      [{{uses: {self.JAVA}}}]\n"):
            with self.subTest(steps=steps):
                self.assert_unreadable(self.steps(steps), 8)

    def test_a_job_or_a_workflow_that_hides_its_steps_is_refused(self):
        hidden = f"{{runs-on: ubuntu-24.04, steps: [{{uses: {self.JAVA}}}]}}"
        for body, line in ((f"jobs: {{build: {hidden}}}\n", 4), (f"jobs:\n  {{build: {hidden}}}\n", 5),
                           (f"jobs:\n  build: {hidden}\n", 5), (f"jobs:\n  build:\n    {hidden}\n", 6),
                           (f"jobs:\n{self.JOB}  other: *build\n", 8), (f"jobs:\n{self.JOB}  \"other\":\n    x: y\n", 8),
                           (f"jobs:\n{self.JOB}    \"steps\":\n      - uses: {self.JAVA}\n", 8),
                           (f"\"jobs\":\n{self.JOB}", 4), (f"jobs:\n{self.JOB}    env: *env\n", 8)):
            with self.subTest(body=body):
                self.assert_unreadable(self.HEAD + body, line)

    def test_the_mutations_of_a_real_workflow_are_refused(self):
        with mock.patch.object(gate, "MAVEN_CACHE_WRITERS", {}):
            text = (REPOSITORY / PR_WORKFLOW).read_text(encoding="utf-8")
            self.assertEqual([], gate.find_unreadable_structure_violations(PR_WORKFLOW, text))
            mutated = text.replace("        uses: actions/setup-java@", '        "uses": actions/setup-java@', 1)
            self.assertNotEqual(text, mutated)
            self.assertEqual(1, len(gate.find_unreadable_structure_violations(PR_WORKFLOW, mutated)))


class PullRequestTriggerTest(unittest.TestCase):
    """The forms of `on:` that start a workflow on a pull request, which the secret and cache rules depend on."""

    STARTED = ("on:\n  pull_request:\n", "on:\n  pull_request: {}\n", "on:\n  pull_request: {branches: [main]}\n",
               "on:\n- pull_request\n", "on:\n- push\n- pull_request\n", "on:\n  - pull_request\n",
               "on: pull_request\n", "on: [push, pull_request]\n", "on: [push,\n  pull_request]\n",
               "on:\n  [push, pull_request]\n", "on: {pull_request: {}}\n", "on:\n  'pull_request':\n",
               "\"on\":\n  pull_request: null\n", "on:\n  pull_request_target: {}\n", "on:\n- pull_request_target\n")
    NOT_STARTED = ("on:\n  push:\n", "on:\n  pull_request_review: {}\n", "on:\n- pull_request_review\n",
                   "on: [push, pull_request_review]\n", "on:\n  pull_request_review_comment:\n",
                   "on:\n  push:\n    paths: ['docs/pull_request.md']\n", "on:\n- push\npermissions:\n  pull_request: x\n",
                   "on:\n  workflow_dispatch:\n    inputs:\n      n:\n        description: number of the pull_request\n")

    def test_each_form_of_the_trigger_is_recognized(self):
        for on in self.STARTED:
            with self.subTest(on=on):
                self.assertTrue(gate.triggers_on_pull_request(f"name: x\n{on}jobs:\n"))

    def test_another_trigger_or_a_text_is_not_confused_with_it(self):
        for on in self.NOT_STARTED:
            with self.subTest(on=on):
                self.assertFalse(gate.triggers_on_pull_request(f"name: x\n{on}jobs:\n"))

    def test_the_secret_and_cache_rules_follow_each_form(self):
        text = ("jobs:\n  a:\n    steps:\n      - name: s\n        env:\n          T: ${{ secrets.T }}\n        run: ./mvnw\n"
                f"      - uses: actions/cache@{SHA}\n")
        for forms, expected in ((self.STARTED, 1), (self.NOT_STARTED, 0)):
            for on in forms:
                with self.subTest(on=on):
                    self.assertEqual(expected, len(gate.find_secret_violations("x.yml", on + text)))
                    self.assertEqual(expected, len(gate.find_maven_cache_violations("x.yml", on + text)[0]))


CHECKOUT_STEP = f"      - name: Checkout\n        uses: actions/checkout@{SHA} # v7\n"
CHECKOUT_STEP_WITHOUT_CREDENTIALS = CHECKOUT_STEP + "        with:\n          persist-credentials: false\n"
LOGIN_STEP = (f"      - name: Log in\n        uses: docker/login-action@{SHA} # v4\n"
              "        with:\n          username: x\n")


class JobHardeningTest(TreeTest):

    def hardening(self, text: str, label: str = ".github/workflows/x.yml") -> tuple[list[str], set[str]]:
        return gate.find_job_hardening_violations(label, text)

    def job(self, steps: str, keys: str = "    runs-on: ubuntu-24.04\n    timeout-minutes: 10\n") -> str:
        return f"name: x\non: push\njobs:\n  build:\n{keys}    steps:\n{steps}"

    def test_a_checkout_that_does_not_persist_the_token_is_accepted(self):
        text = self.job(CHECKOUT_STEP + "        with:\n          fetch-depth: 0\n          persist-credentials: false\n")
        self.assertEqual(([], set()), self.hardening(text))

    def test_a_checkout_written_as_a_first_key_is_read_too(self):
        text = self.job(f"      - uses: actions/checkout@{SHA}\n        with: {{persist-credentials: 'false'}}\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures), "a flow mapping is not read: the key must be written on its own line")
        text = self.job(f"      - uses: actions/checkout@{SHA}\n        with:\n          persist-credentials: 'false'\n")
        self.assertEqual(([], set()), self.hardening(text))

    def test_a_checkout_that_persists_the_token_is_refused(self):
        for with_block in ("", "        with:\n          fetch-depth: 0\n",
                           "        with:\n          persist-credentials: true\n"):
            failures, _kept = self.hardening(self.job(CHECKOUT_STEP + with_block))
            self.assertEqual([".github/workflows/x.yml:8: actions/checkout without 'persist-credentials: false' -- "
                              "the repository token stays in .git/config for every later step of job 'build'."],
                             failures, with_block)

    def test_the_option_of_another_step_does_not_cover_a_checkout(self):
        text = self.job(CHECKOUT_STEP + f"      - uses: actions/setup-java@{SHA}\n        with:\n"
                        "          persist-credentials: false\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures))
        self.assertTrue(failures[0].startswith(".github/workflows/x.yml:8: actions/checkout without"))

    def test_a_job_on_a_runner_without_a_timeout_is_refused(self):
        text = self.job("      - run: echo ok\n", keys="    runs-on: ubuntu-24.04\n")
        self.assertEqual(([".github/workflows/x.yml:4: job 'build' runs on a runner without timeout-minutes -- a "
                           "stuck step would hold the runner for GitHub's 360-minute default."], set()),
                         self.hardening(text))

    def test_a_step_timeout_does_not_stand_for_the_job_timeout(self):
        text = self.job("      - run: echo ok\n        timeout-minutes: 5\n", keys="    runs-on: ubuntu-24.04\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures))
        self.assertIn("job 'build' runs on a runner without timeout-minutes", failures[0])

    def test_a_matrix_runner_with_a_timeout_is_accepted(self):
        keys = ("    strategy:\n      matrix:\n        os: [ubuntu-24.04, windows-2022]\n"
                "    runs-on: ${{ matrix.os }}\n    timeout-minutes: 90\n")
        self.assertEqual(([], set()), self.hardening(self.job("      - run: echo ok\n", keys=keys)))

    def test_a_reusable_workflow_call_needs_no_timeout(self):
        text = ("jobs:\n  scan:\n    uses: ./.github/workflows/osv.yml\n    permissions:\n      contents: read\n"
                "  after:\n    needs: scan\n    runs-on: ubuntu-24.04\n    timeout-minutes: 5\n    steps:\n"
                "      - run: echo ok\n")
        self.assertEqual(([], set()), self.hardening(text))

    def test_keys_outside_the_jobs_block_are_not_jobs(self):
        text = "on:\n  workflow_dispatch:\n    inputs:\n      runs-on:\n        type: string\njobs: {}\n"
        self.assertEqual(([], set()), self.hardening(text))

    def test_a_login_followed_by_a_logout_before_any_other_code_is_accepted(self):
        text = self.job(LOGIN_STEP + f"      - uses: actions/setup-java@{SHA}\n"
                        "      - name: Pull, then log out\n        run: |\n          docker pull a@sha256:0\n"
                        "          docker logout\n      - run: ./build.sh\n")
        self.assertEqual(([], set()), self.hardening(text))

    def test_repository_code_in_the_logout_step_is_refused(self):
        for code in ("python3 scripts/list.py", "./scripts/list.sh", "./mvnw -q help:evaluate"):
            with self.subTest(code=code):
                text = self.job(LOGIN_STEP + f"      - run: |\n          {code}\n          docker logout\n")
                failures, _kept = self.hardening(text)
                self.assertEqual(1, len(failures), failures)
                self.assertIn("runs repository code in the step that logs out of Docker Hub", failures[0])
        text = self.job(LOGIN_STEP + '      - run: |\n          docker pull "$IMAGES"\n          docker logout\n')
        self.assertEqual(([], set()), self.hardening(text))

    def test_code_run_while_logged_in_is_refused(self):
        text = self.job(LOGIN_STEP + "      - name: Build\n        run: ./build.sh\n"
                        "      - run: docker logout\n")
        failures, _kept = self.hardening(text)
        self.assertEqual([".github/workflows/x.yml:12: job 'build' runs code while logged in to Docker Hub -- pull "
                          "the pinned images, then 'docker logout' in the first run: step after the login, or name "
                          "the job in DOCKER_LOGIN_KEPT with its reason."], failures)

    def test_a_logout_written_in_a_comment_does_not_count(self):
        text = self.job(LOGIN_STEP + "      - run: |\n          # docker logout\n          ./build.sh\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures))
        self.assertIn("runs code while logged in to Docker Hub", failures[0])

    # The logout the gate accepts is one that runs: a command of the script, or a function under an active EXIT trap.

    LOG_OUT = ('log_out() { docker logout || { echo "logging out of Docker Hub failed" >&2; exit 1; }; }\n')

    def logout_step(self, script: str) -> str:
        body = "".join(f"          {line}\n" for line in script.splitlines())
        return self.job(LOGIN_STEP + f"      - name: Pull, then log out\n        shell: bash\n        run: |\n{body}")

    def test_the_logout_function_of_the_workflows_under_its_exit_trap_is_accepted(self):
        for script in (f"set -euo pipefail\n{self.LOG_OUT}trap log_out EXIT\nfor image in $IMAGES; do docker pull \"$image\"; done",
                       f"trap log_out EXIT\n{self.LOG_OUT}docker pull a",
                       "set -e\nlog_out() {\n  docker logout\n}\ntrap log_out EXIT\ndocker pull a",
                       "log_out()\n{\n  docker logout\n}\ntrap 'log_out' EXIT\ndocker pull a",
                       "function log_out {\n  docker logout\n}\ntrap log_out ERR EXIT\ndocker pull a"):
            with self.subTest(script=script):
                self.assertEqual(([], set()), self.hardening(self.logout_step(script)))

    def test_a_logout_command_of_the_script_is_accepted(self):
        for script in ("docker pull a\ndocker logout", "docker pull a && docker logout",
                       "docker pull a; docker logout", "if true; then docker logout; fi"):
            with self.subTest(script=script):
                self.assertEqual(([], set()), self.hardening(self.logout_step(script)))
        self.assertEqual(([], set()), self.hardening(self.job(LOGIN_STEP + "      - run: docker logout\n")))

    def test_a_logout_function_whose_trap_is_removed_is_refused(self):
        failures, _kept = self.hardening(self.logout_step(f"{self.LOG_OUT}docker pull a"))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("job 'build' writes 'docker logout' in the step after the login but never runs it", failures[0])

    def test_a_commented_trap_is_refused(self):
        failures, _kept = self.hardening(self.logout_step(f"{self.LOG_OUT}# trap log_out EXIT\ndocker pull a"))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("never runs it", failures[0])

    def test_a_trap_of_another_function_or_another_signal_is_refused(self):
        for trap in ("trap other EXIT", "trap log_out ERR", "trap log_out", "trap - EXIT"):
            with self.subTest(trap=trap):
                failures, _kept = self.hardening(self.logout_step(f"{self.LOG_OUT}{trap}\ndocker pull a"))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("never runs it", failures[0])

    def test_a_trap_cleared_after_it_was_set_is_refused(self):
        failures, _kept = self.hardening(self.logout_step(f"{self.LOG_OUT}trap log_out EXIT\ndocker pull a\ntrap - EXIT"))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("never runs it", failures[0])

    def test_a_logout_inside_a_function_is_not_a_logout_command(self):
        for script in ("log_out() {\n  docker logout\n}\ndocker pull a", "function log_out { docker logout; }\ndocker pull a"):
            with self.subTest(script=script):
                failures, _kept = self.hardening(self.logout_step(script))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("never runs it", failures[0])

    def test_a_logout_that_exists_only_as_a_comment_or_a_name_is_refused(self):
        text = self.job(LOGIN_STEP + "      - name: Pull, docker logout, build\n        run: |\n          # docker logout\n"
                        "          docker pull a\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures), failures)
        self.assertIn("runs code while logged in to Docker Hub", failures[0])
        text = self.job(LOGIN_STEP + "      - name: docker logout\n        run: ./build.sh\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures), failures)
        self.assertIn("runs code while logged in to Docker Hub", failures[0])

    def test_the_run_of_a_step_ends_where_the_next_key_begins(self):
        text = self.job(LOGIN_STEP + "      - run: |\n          docker pull a\n        env:\n          NOTE: docker logout\n")
        failures, _kept = self.hardening(text)
        self.assertEqual(1, len(failures), failures)
        self.assertIn("runs code while logged in to Docker Hub", failures[0])

    def test_a_job_of_the_closed_list_keeps_its_login_and_is_reported_as_kept(self):
        with mock.patch.object(gate, "DOCKER_LOGIN_KEPT", {("x.yml", "build"): "The tests pull images while they run."}):
            text = self.job(LOGIN_STEP + "      - run: ./mvnw verify\n")
            self.assertEqual(([], {"build"}), self.hardening(text))
            self.assertEqual([], gate.find_stale_docker_login_entries({("x.yml", "build")}))

    def test_a_stale_entry_of_the_closed_list_is_refused(self):
        with mock.patch.object(gate, "DOCKER_LOGIN_KEPT", {("x.yml", "build"): "reason"}):
            text = self.job("      - run: ./mvnw verify\n")
            failures, kept = self.hardening(text)
            self.assertEqual(([], set()), (failures, kept))
            self.assertEqual([".github/workflows/x.yml: job 'build' is listed in DOCKER_LOGIN_KEPT but no longer logs "
                              "in to Docker Hub -- remove the entry."], gate.find_stale_docker_login_entries(kept))

    def test_the_whole_gate_refuses_a_closed_list_entry_whose_workflow_is_gone(self):
        with mock.patch.object(gate, "DOCKER_LOGIN_KEPT", {("gone.yml", "verify"): "reason"}):
            self.assertEqual([".github/workflows/gone.yml: job 'verify' is listed in DOCKER_LOGIN_KEPT but no longer "
                              "logs in to Docker Hub -- remove the entry."], self.failures())

    def test_the_whole_gate_names_each_hardening_failure_of_a_workflow(self):
        self.write(f"{gate.WORKFLOWS}/release.yml",
                   "jobs:\n  publish:\n    runs-on: ubuntu-24.04\n    steps:\n" + CHECKOUT_STEP)
        failures = self.failures()
        self.assertEqual(2, len(failures))
        self.assertTrue(failures[0].startswith(".github/workflows/release.yml:2: job 'publish' runs on a runner"))
        self.assertTrue(failures[1].startswith(".github/workflows/release.yml:5: actions/checkout without"))


ATTEST_STEP = (f"      - uses: actions/attest-build-provenance@{SHA} # v4\n"
               "        with:\n          subject-path: target/dist/*.exe\n")
PUBLISH_STEP = "      - run: ./scripts/release/publish-windows-release.ps1 -Version 1.0.0 -PublishOnly\n"


class ReleaseAttestationTest(TreeTest):

    def publishing_job(self, steps: str, permissions: str = "      contents: write\n      id-token: write\n"
                       "      attestations: write\n", top: str = "permissions:\n  contents: read\n") -> str:
        return (f"name: release\non: workflow_dispatch\n{top}jobs:\n  publish:\n    runs-on: windows-2022\n"
                f"    timeout-minutes: 30\n    permissions:\n{permissions}    steps:\n{steps}")

    def attestation(self, text: str) -> list[str]:
        return gate.find_release_attestation_violations("x.yml", text)

    def test_a_publication_attested_first_with_job_permissions_is_accepted(self):
        self.assertEqual([], self.attestation(self.publishing_job(ATTEST_STEP + PUBLISH_STEP)))

    def test_a_publication_without_attestation_is_refused_and_names_the_job(self):
        self.assertEqual(["x.yml:6: job 'publish' publishes release assets without attesting their provenance first "
                          "(actions/attest-build-provenance)."], self.attestation(self.publishing_job(PUBLISH_STEP)))

    def test_an_attestation_after_the_publication_does_not_count(self):
        failures = self.attestation(self.publishing_job(PUBLISH_STEP + ATTEST_STEP))
        self.assertEqual(1, len(failures))
        self.assertIn("without attesting their provenance first", failures[0])

    def test_each_cli_publication_counts(self):
        for command in ("gh release create v1 a.zip", "gh release upload \"$TAG\" a.zip --repo x"):
            failures = self.attestation(self.publishing_job(f"      - run: {command}\n"))
            self.assertEqual(1, len(failures), command)

    def test_a_validation_only_run_and_a_commented_upload_publish_nothing(self):
        steps = ("      - run: ./scripts/release/publish-windows-release.ps1 -Version 1.0.0 -ValidateOnly\n"
                 "      - run: |\n          # gh release upload v1 a.zip --clobber\n          echo done\n")
        self.assertEqual([], self.attestation(self.publishing_job(steps, permissions="      contents: read\n")))

    def test_missing_job_permissions_are_refused_one_by_one(self):
        failures = self.attestation(self.publishing_job(ATTEST_STEP + PUBLISH_STEP,
                                                        permissions="      contents: write\n      id-token: write\n"))
        self.assertEqual(["x.yml:6: job 'publish' publishes release assets without 'attestations: write' in its own "
                          "permissions; the provenance attestation needs it."], failures)
        failures = self.attestation(self.publishing_job(ATTEST_STEP + PUBLISH_STEP, permissions="      contents: write\n"))
        self.assertEqual(2, len(failures))

    def test_write_all_at_job_level_grants_the_permissions(self):
        text = self.publishing_job(ATTEST_STEP + PUBLISH_STEP, permissions="").replace(
            "    permissions:\n    steps:", "    permissions: write-all\n    steps:")
        self.assertEqual([], self.attestation(text))

    def test_attestation_permissions_granted_to_the_whole_workflow_are_refused(self):
        top = "permissions:\n  contents: read\n  id-token: write\n  attestations: write\n"
        failures = self.attestation(self.publishing_job(ATTEST_STEP + PUBLISH_STEP, top=top))
        self.assertEqual(["x.yml: 'id-token: write' granted to the whole workflow -- grant it to the publishing job "
                          "only.",
                          "x.yml: 'attestations: write' granted to the whole workflow -- grant it to the publishing "
                          "job only."], failures)
        self.assertEqual(2, len(self.attestation(self.publishing_job(ATTEST_STEP + PUBLISH_STEP,
                                                                      top="permissions: write-all\n"))))

    def test_a_documented_script_that_does_not_exist_is_refused(self):
        self.write(gate.SUPPLY_CHAIN_DOC, SONAR_REVIEW + "Run `scripts/release/build-windows-installer.ps1`, then\n"
                                          "```powershell\n.\\scripts\\m21\\run-s5.ps1 -ExpectedHead <sha>\n```\n")
        self.assertEqual(["docs/developer/supply-chain.md:7: names .\\scripts\\m21\\run-s5.ps1, which is not a file "
                          "of the repository."], self.failures())

    def test_the_repository_attests_what_its_releases_publish(self):
        for name, job in (("release-windows.yml", "publish"), ("intellij-plugin-release.yml", "publish")):
            text = (REPOSITORY / gate.WORKFLOWS / name).read_text(encoding="utf-8")
            self.assertEqual([], gate.find_release_attestation_violations(name, text))
            mutated = text.replace("uses: actions/attest-build-provenance@", "uses: example/not-attest@", 1)
            failures = gate.find_release_attestation_violations(name, mutated)
            self.assertEqual(1, len(failures), name)
            self.assertIn(f"job '{job}' publishes release assets without attesting", failures[0])


ANALYSIS = "SonarCloud analysis"
SONAR_TOKEN_ENV = "        env:\n          SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}\n"
SCANNER_ACTION = f"SonarSource/sonarqube-scan-action@{SHA}"
SCANNER_ARGS = ("          args: >-\n            -Dsonar.sources=.\n            -Dsonar.host.url=https://sonarcloud.io\n"
                "            -Dsonar.organization=example\n            -Dsonar.projectKey=example_project\n")


def pull_request_workflow(step_env: str = "", script: str = "./mvnw -B -ntp test-compile", job_env: str = "",
                          workflow_env: str = "", on: str = "pull_request", step_name: str = ANALYSIS) -> str:
    """A workflow whose job `sonar` has one step; each argument is a block written where its name says."""
    return job_workflow(run_step(step_name, script, step_env), on=on, job_env=job_env, workflow_env=workflow_env)


def job_workflow(steps: str, on: str = "pull_request", job_env: str = "", workflow_env: str = "") -> str:
    """A workflow whose job `sonar` has the given steps."""
    return (f"name: x\non:\n  {on}:\n    branches: [main]\n{workflow_env}"
            f"jobs:\n  sonar:\n    runs-on: ubuntu-24.04\n    timeout-minutes: 10\n{job_env}    steps:\n{steps}")


def run_step(name: str, script: str, env: str = "") -> str:
    return f"      - name: {name}\n{env}        shell: bash\n        run: |\n          {script}\n"


def scanner_step(args: str = SCANNER_ARGS, env: str = SONAR_TOKEN_ENV, name: str = ANALYSIS) -> str:
    return f"      - name: {name}\n        uses: {SCANNER_ACTION} # v8\n{env}        with:\n{args}"


TOKEN_CHECK = run_step("Check the token", 'test -n "$SONAR_TOKEN" || exit 1', SONAR_TOKEN_ENV)
REFUSAL = run_step("Refuse a scanner configuration",
                   "if find . -name sonar-project.properties | grep -q .; then exit 1; fi")
BUILD = run_step("Build the candidate", "./mvnw -B -ntp -DskipTests install")

# The entry of the real workflows, and the lines of the `env:` of a job that hide a token from a line-by-line reading.
IDENTIFIER_ENTRY = "      DOCKERHUB_USERNAME: ${{ secrets.DOCKERHUB_USERNAME }}\n"
UNREADABLE_ENTRIES = (
    "      SONAR.TOKEN: ${{ secrets.SONAR_TOKEN }}\n",
    '      "SONAR TOKEN": ${{ secrets.SONAR_TOKEN }}\n',
    '      "SONAR # TOKEN": ${{ secrets.SONAR_TOKEN }}\n',
    '      "SONAR\\u005FTOKEN": ${{ secrets.SONAR_TOKEN }}\n',
    "      ? SONAR_TOKEN\n      : ${{ secrets.SONAR_TOKEN }}\n",
    "      SONAR_TOKEN: >-\n        ${{ secrets.SONAR_TOKEN }}\n",
    '      SONAR_TOKEN: "${{ \\x73ecrets.SONAR_TOKEN }}"\n',
    "      SONAR_TOKEN: *token\n",
    "      SONAR_TOKEN: &token x\n",
    "      SONAR_TOKEN: !!str x\n",
    "      <<: *tokens\n",
)


class SecretWithRepositoryCodeTest(TreeTest):
    """AUD-DEP-05: a job that hands a secret to a step runs no code of the repository, in any of its steps."""

    def violations(self, text: str) -> list[str]:
        return gate.find_secret_violations(".github/workflows/pr-ci.yml", text)

    def test_the_analysis_token_given_to_a_compilation_is_refused(self):
        failures = self.violations(pull_request_workflow(SONAR_TOKEN_ENV))
        self.assertEqual(1, len(failures), failures)
        for expected in ("pr-ci.yml:", "job 'sonar'", f"step '{ANALYSIS}'", "SONAR_TOKEN"):
            self.assertIn(expected, failures[0])

    def test_a_step_that_receives_a_secret_and_runs_a_script_of_the_repository_is_refused(self):
        for script in ("python3 scripts/quality/check-x.py", "./scripts/dev/start.sh", "bash scripts\\dev\\start.sh"):
            with self.subTest(script=script):
                failures = self.violations(pull_request_workflow(SONAR_TOKEN_ENV, script=script))
                self.assertEqual(1, len(failures), failures)
                self.assertIn(f"step '{ANALYSIS}'", failures[0])

    def test_a_job_that_compiles_in_another_step_than_the_one_with_the_secret_is_refused(self):
        for steps in (BUILD + TOKEN_CHECK + scanner_step(), TOKEN_CHECK + BUILD):
            with self.subTest(steps=steps):
                failures = self.violations(job_workflow(steps))
                self.assertEqual(1, len(failures), failures)
                for expected in ("pr-ci.yml:", "job 'sonar'", "step 'Check the token'", "step 'Build the candidate'",
                                 "SONAR_TOKEN"):
                    self.assertIn(expected, failures[0])

    def test_a_job_that_runs_a_script_or_a_local_action_in_another_step_is_refused(self):
        for step, name in ((run_step("Lay out", "bash scripts/ci/lay-out.sh"), "Lay out"),
                           ("      - name: Local setup\n        uses: ./.github/actions/setup\n", "Local setup")):
            with self.subTest(name=name):
                failures = self.violations(job_workflow(step + TOKEN_CHECK))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("job 'sonar'", failures[0])
                self.assertIn(f"step '{name}'", failures[0])

    def test_a_secret_passed_through_with_counts_as_given_to_the_job(self):
        for with_block in ("        with:\n          token: ${{ secrets.SONAR_TOKEN }}\n",
                           "        with:\n          api-key: ${{ secrets.SONAR_TOKEN }}\n",
                           "        with:\n          args: >-\n            -Dsonar.token=${{ secrets.SONAR_TOKEN }}\n"):
            with self.subTest(with_block=with_block):
                upload = f"      - name: Upload\n        uses: example/upload@{SHA}\n{with_block}"
                failures = self.violations(job_workflow(BUILD + upload))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("job 'sonar'", failures[0])
                self.assertIn("step 'Upload'", failures[0])

    def test_a_registry_login_then_the_wrapper_is_left_to_the_registry_rule(self):
        login = (f"      - name: Log in\n        uses: docker/login-action@{SHA} # v4\n        with:\n"
                 "          username: ${{ env.DOCKERHUB_USERNAME }}\n          password: ${{ secrets.DOCKERHUB_TOKEN }}\n")
        logout = run_step("Log out", "docker logout")
        self.assertEqual([], self.violations(job_workflow(login + logout + BUILD)))

    def test_a_job_whose_secret_steps_run_no_repository_code_is_accepted(self):
        self.assertEqual([], self.violations(job_workflow(TOKEN_CHECK + REFUSAL + scanner_step())))
        self.assertEqual([], self.violations(pull_request_workflow(script="./mvnw -B -ntp test-compile")))

    def test_a_secret_raised_to_the_job_or_to_the_workflow_is_refused(self):
        job_env = "    env:\n      SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}\n"
        workflow_env = "env:\n  SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}\n"
        for level, text in (("job", pull_request_workflow(job_env=job_env, script="echo ok")),
                            ("workflow", pull_request_workflow(workflow_env=workflow_env, script="echo ok"))):
            with self.subTest(level=level):
                failures = self.violations(text)
                self.assertEqual(1, len(failures), failures)
                for expected in ("pr-ci.yml:", f"{level} env:", "SONAR_TOKEN"):
                    self.assertIn(expected, failures[0])

    def test_the_docker_hub_identifier_may_stay_in_the_job_env(self):
        job_env = "    env:\n      DOCKERHUB_USERNAME: ${{ secrets.DOCKERHUB_USERNAME }}\n"
        self.assertEqual([], self.violations(pull_request_workflow(job_env=job_env)))
        job_env += "      DOCKERHUB_TOKEN: ${{ secrets.DOCKERHUB_TOKEN }}\n"
        failures = self.violations(pull_request_workflow(job_env=job_env))
        self.assertEqual(1, len(failures), failures)
        self.assertIn("DOCKERHUB_TOKEN", failures[0])

    def test_a_quoted_name_after_the_docker_hub_identifier_is_refused(self):
        for name in ('"SONAR_TOKEN"', "'SONAR_TOKEN'", "SONAR_TOKEN "):
            with self.subTest(name=name):
                job_env = ("    env:\n      DOCKERHUB_USERNAME: ${{ secrets.DOCKERHUB_USERNAME }}\n"
                           f"      {name}: ${{{{ secrets.SONAR_TOKEN }}}}\n")
                failures = self.violations(pull_request_workflow(job_env=job_env))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("SONAR_TOKEN", failures[0])
        self.assertEqual([], self.violations(pull_request_workflow(
            job_env="    env:\n      \"DOCKERHUB_USERNAME\": ${{ secrets.DOCKERHUB_USERNAME }}\n")))

    def shared_env(self, body: str, level: str = "job") -> list[str]:
        """The failures of an `env:` written at a level, whose body (what follows `env:`) is indented as in a job."""
        block = f"    env:{body}"
        if level == "workflow":
            block = re.sub(r"(?m)^    ", "", block)
            return self.violations(pull_request_workflow(workflow_env=block, script="echo ok"))
        return self.violations(pull_request_workflow(job_env=block, script="echo ok"))

    def assert_shared_env_refused(self, body: str, line: int, *expected: str) -> None:
        """Refused at both levels, at the given line of the block (1: the line of `env:`)."""
        for level, start in (("job", 9), ("workflow", 5)):
            with self.subTest(level=level, body=body):
                failures = self.shared_env(body, level)
                self.assertEqual(1, len(failures), failures)
                self.assertTrue(failures[0].startswith(f".github/workflows/pr-ci.yml:{start + line - 1}: {level} env"),
                                failures[0])
                for part in expected:
                    self.assertIn(part, failures[0])

    def assert_shared_env_accepted(self, body: str) -> None:
        for level in ("job", "workflow"):
            with self.subTest(level=level, body=body):
                self.assertEqual([], self.shared_env(body, level))

    def test_a_token_under_the_name_of_the_identifier_is_refused(self):
        # AUD-SEC-23, scenario "Jeton sous le nom autorisé": the reference is judged, not the name alone.
        self.assert_shared_env_accepted(f"\n{IDENTIFIER_ENTRY}")
        for value, reference in (("${{ secrets.SONAR_TOKEN }}", "secrets.SONAR_TOKEN"),
                                 ("'${{ secrets.SONAR_TOKEN }}' # the identifier", "secrets.SONAR_TOKEN"),
                                 ("${{ secrets.DOCKERHUB_USERNAME }}${{ secrets.SONAR_TOKEN }}", "secrets.SONAR_TOKEN"),
                                 ("${{ secrets.DOCKERHUB_USERNAME || secrets.SONAR_TOKEN }}", "secrets.SONAR_TOKEN"),
                                 ("${{ secrets.DOCKERHUB_USERNAME_2 }}", "secrets.DOCKERHUB_USERNAME_2"),
                                 ("${{ secrets['SONAR_TOKEN'] }}", "secrets['SONAR_TOKEN']"),
                                 ("${{ secrets [ 'SONAR_TOKEN' ] }}", "SONAR_TOKEN"),
                                 ("${{ secrets . SONAR_TOKEN }}", "SONAR_TOKEN"),
                                 ("${{ SECRETS.SONAR_TOKEN }}", "SECRETS.SONAR_TOKEN"),
                                 ("${{ secrets.* }}", "secrets"), ("${{ toJSON(secrets) }}", "secrets")):
            self.assert_shared_env_refused(f"\n      DOCKERHUB_USERNAME: {value}\n", 2, reference, "(DOCKERHUB_USERNAME)")

    def test_the_identifier_under_another_name_is_refused(self):
        # AUD-SEC-23, scenario "Identifiant sous un autre nom".
        for name in ("AUTRE", '"AUTRE"', "dockerhub_username"):
            self.assert_shared_env_refused(f"\n      {name}: ${{{{ secrets.DOCKERHUB_USERNAME }}}}\n", 2,
                                           "secrets.DOCKERHUB_USERNAME", name.strip('"'))

    def test_a_line_the_gate_cannot_read_after_the_identifier_is_refused(self):
        # AUD-SEC-23, scenario "Ligne illisible après l'identifiant": no line takes the name of the entry above it.
        for entry in UNREADABLE_ENTRIES:
            self.assert_shared_env_refused(f"\n{IDENTIFIER_ENTRY}{entry}", 3, "cannot read")
        for value in (">-\n        ${{ secrets.SONAR_TOKEN }}", "|\n        ${{ secrets.SONAR_TOKEN }}",
                      '"\n        ${{ secrets.SONAR_TOKEN }}"', '"x # ${{ secrets.SONAR_TOKEN }}"'):
            self.assert_shared_env_refused(f"\n      DOCKERHUB_USERNAME: {value}\n", 2, "cannot read")
        for value in ("\n        ${{ secrets.SONAR_TOKEN }}", "${{ github.actor ||\n        secrets.SONAR_TOKEN }}"):
            self.assert_shared_env_refused(f"\n      DOCKERHUB_USERNAME: {value}\n", 3, "cannot read")

    def test_an_env_that_is_not_a_block_of_entries_is_refused(self):
        self.assert_shared_env_accepted(" {}\n")
        for body in (" {DOCKERHUB_USERNAME: '${{ secrets.SONAR_TOKEN }}'}\n", " ${{ secrets }}\n",
                     " {A: b,\n      SONAR_TOKEN: '${{ secrets.SONAR_TOKEN }}'}\n",
                     " ${{ github.event.x ||\n      secrets }}\n"):
            self.assert_shared_env_refused(body, 1, "cannot read")
        for body in ("\n      {SONAR_TOKEN: '${{ secrets.SONAR_TOKEN }}'}\n", "\n      ${{ secrets }}\n"):
            self.assert_shared_env_refused(body, 2, "cannot read")

    def test_simple_entries_of_a_shared_env_are_accepted(self):
        self.assert_shared_env_accepted(
            "\n      # secrets.SONAR_TOKEN goes to the analysis step\n"
            "      DOCKERHUB_USERNAME: '${{ secrets.DOCKERHUB_USERNAME }}' # not secrets.SONAR_TOKEN\n\n"
            "      EXPECTED_HEAD: ${{ github.event.pull_request.head.sha || github.sha }}\n"
            "      'QUOTED-NAME' : 'it''s 6.7.1'\n      EMPTY:\n      NOTE: no secrets here, it's text\n"
            '      DOUBLE: "a: b"\n      OUTPUT: ${{ needs.a.outputs.secrets }}\n')

    def test_a_shared_env_is_judged_only_when_a_pull_request_starts_the_workflow(self):
        for entry in ("      DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}\n", *UNREADABLE_ENTRIES):
            with self.subTest(entry=entry):
                self.assertEqual([], self.violations(pull_request_workflow(
                    job_env=f"    env:\n{entry}", script="echo ok", on="workflow_dispatch")))

    def test_the_env_of_a_step_keeps_its_own_rule(self):
        step_env = "        env:\n          DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}\n          NOTE: >-\n            a\n"
        self.assertEqual([], self.violations(pull_request_workflow(step_env, script="echo ok")))
        self.assertEqual(1, len(self.violations(pull_request_workflow(step_env))))

    def job_keys(self, block: str) -> list[str]:
        return self.violations(pull_request_workflow(job_env=block, script="echo ok"))

    def assert_job_keys_refused(self, block: str, line: int, *expected: str) -> None:
        """Refused at the given line of a block of keys written in the job (1: its first line)."""
        with self.subTest(block=block):
            failures = self.job_keys(block)
            self.assertEqual(1, len(failures), failures)
            self.assertTrue(failures[0].startswith(f".github/workflows/pr-ci.yml:{8 + line}: "), failures[0])
            for part in expected:
                self.assertIn(part, failures[0])

    def test_the_env_of_a_container_or_of_a_service_is_judged_like_the_env_of_the_job(self):
        for head, level in (("    container:\n      image: a\n", "container"),
                            ("    services:\n      db:\n        image: a\n", "service 'db'")):
            pad = "" if level == "container" else "  "
            line = head.count("\n") + 1
            identifier, token = (f"{pad}        DOCKERHUB_USERNAME: ${{{{ secrets.{name} }}}}\n"
                                 for name in ("DOCKERHUB_USERNAME", "SONAR_TOKEN"))
            self.assertEqual([], self.job_keys(f"{head}{pad}      env:\n{identifier}{pad}        MODE: test\n"))
            self.assertEqual([], self.job_keys(f"{head}{pad}      env: {{}}\n"))
            self.assert_job_keys_refused(f"{head}{pad}      env:\n{token}", line + 1, f"{level} env:", "secrets.SONAR_TOKEN")
            for entry in UNREADABLE_ENTRIES:
                entry = "".join(f"  {pad}{part}" for part in entry.splitlines(keepends=True))
                self.assert_job_keys_refused(f"{head}{pad}      env:\n{identifier}{entry}", line + 2, level, "cannot read")
            for inline in ("{T: '${{ secrets.SONAR_TOKEN }}'}", "${{ matrix.env }}"):
                self.assert_job_keys_refused(f"{head}{pad}      env: {inline}\n", line, level, "cannot read")

    def test_the_registry_credentials_of_a_container_or_of_a_service_are_accepted(self):
        # The runner removes them before the first step; docker/login-action, which leaves them on disk, has its own rule.
        container = ("    container:\n      image: a\n      credentials:\n        username: ${{ secrets.DOCKERHUB_USERNAME }}\n"
                     "        password: ${{ secrets.DOCKERHUB_TOKEN }}\n      ports:\n        - 80\n      options: >-\n"
                     "        --cpus 1\n")
        service = "    services:\n      db:\n" + "".join(f"  {line}\n" for line in container.splitlines()[1:])
        for block in (container, service):
            self.assertEqual([], self.violations(pull_request_workflow(job_env=block)), block)
        for credentials in (" *registry\n", " {username: a, password: b}\n", "\n        <<: *registry\n",
                            "\n        password: >-\n          a\n"):
            line = 3 if credentials.startswith(" ") else 4
            self.assert_job_keys_refused(f"    container:\n      image: a\n      credentials:{credentials}", line,
                                         "container", "cannot read")

    def test_a_container_or_services_the_gate_cannot_read_is_refused(self):
        for block in ("    container: node:24\n", "    container: 'node:24' # why\n", "    services: {}\n"):
            with self.subTest(block=block):
                self.assertEqual([], self.job_keys(block))
        for block, line in (("    container: {image: a, env: {T: '${{ secrets.T }}'}}\n", 1),
                            ("    container: ${{ matrix.container }}\n", 1),
                            ("    container:\n      {image: a}\n", 2), ("    container:\n      <<: *container\n", 2),
                            ("    container:\n      image: a\n      \"env\":\n        T: b\n", 3),
                            ("    services: {db: {image: a}}\n", 1),
                            ("    services:\n      {db: {image: a}}\n", 2), ("    services:\n      db: *db\n", 2),
                            ("    services:\n      db: {image: a, env: {T: b}}\n", 2),
                            ("    services:\n      'db':\n        image: a\n", 2),
                            ("    services:\n      db:\n        <<: *db\n", 3)):
            self.assert_job_keys_refused(block, line, "cannot read")
        for block in ("    container: *container\n", "    services: *services\n", "    \"container\":\n      image: a\n"):
            with self.subTest(block=block):  # refused by the rule on the keys of a job
                self.write(f"{gate.WORKFLOWS}/x.yml", pull_request_workflow(job_env=block, script="echo ok"))
                failures = self.failures()
                self.assertEqual(1, len(failures), failures)
                self.assertIn("x.yml:9: YAML form this gate cannot read", failures[0])

    def secret_step(self, keys: str) -> str:
        return f"      - name: Upload\n        uses: example/upload@{SHA}\n{keys}"

    def test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step(self):
        for value in ("${{ secrets['SONAR_TOKEN'] }}", "'${{ secrets[''SONAR_TOKEN''] }}'", "${{ SECRETS.SONAR_TOKEN }}",
                      "${{ secrets . SONAR_TOKEN }}", "${{ secrets.* }}", "${{ toJSON(secrets) }}",
                      "${{ secrets[format('{0}', github.job)] }}", "${{ format('}}{0}', secrets.SONAR_TOKEN) }}",
                      '"x # ${{ secrets.SONAR_TOKEN }}"', "|\n            # ${{ secrets.SONAR_TOKEN }}",
                      ">-\n            ${{ github.job ||\n            secrets.SONAR_TOKEN }}",
                      '\n            "${{ secrets.SONAR_TOKEN }}"', '"${{ \\x73ecrets.SONAR_TOKEN }}"',
                      '"\\u0024{{ secrets.SONAR_TOKEN }}"', "*token", "&token x",
                      # each recognized by one rule only: a tag, a comment before the value, an expression left open
                      "!!binary x", "\n            # note\n            *token",
                      '\n            # note\n            "${{ \\x73ecrets.SONAR_TOKEN }}"',
                      '"${{ secrets.SONAR_TOKEN"'):
            for mapping in ("env", "with"):
                with self.subTest(mapping=mapping, value=value):
                    step = self.secret_step(f"        {mapping}:\n          FIRST: a\n          T: {value}\n")
                    failures = self.violations(job_workflow(BUILD + step))
                    self.assertEqual(1, len(failures), failures)
                    self.assertIn("step 'Upload' receives", failures[0])
                    self.assertEqual([], self.violations(job_workflow(step)))

    def test_a_mapping_of_a_step_that_is_not_a_block_of_plain_entries_counts_too(self):
        for body in (" {A: b,\n          T: '${{ secrets.SONAR_TOKEN }}'}", " {A: b,\n          T: '${{ secrets.SONAR_TOKEN }}'\n        }",
                     "\n          {A: b,\n          T: '${{ secrets.SONAR_TOKEN }}'}", " ${{ github.job &&\n          secrets }}",
                     " {T: *token}", "\n          <<: *tokens", '\n          "A B": "\\x24{{ secrets.SONAR_TOKEN }}"',
                     "\n          ? T\n          : ${{ secrets.SONAR_TOKEN }}"):
            for mapping in ("env", "with"):
                with self.subTest(mapping=mapping, body=body):
                    step = self.secret_step(f"        {mapping}:{body}\n")
                    failures = self.violations(job_workflow(BUILD + step))
                    self.assertEqual(1, len(failures), failures)
                    self.assertIn("step 'Upload' receives", failures[0])

    def test_a_secret_written_in_the_script_of_a_step_counts(self):
        for script in ("echo ${{ secrets.SONAR_TOKEN }}", "# ${{ secrets.SONAR_TOKEN }}",
                       "echo ${{ github.job ||\n          secrets['SONAR_TOKEN'] }}"):
            with self.subTest(script=script):
                failures = self.violations(job_workflow(BUILD + run_step("Send", script)))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("step 'Send' receives", failures[0])

    def test_a_step_that_only_names_secrets_receives_none(self):
        for keys in ("        # secrets.SONAR_TOKEN goes elsewhere\n        env:\n          NOTE: no secrets here\n"
                     "          HEAD: ${{ github.sha }} # secrets\n          OUT: ${{ needs.a.outputs.secrets }}\n",
                     "        with:\n          args: >-\n            ${{ github.sha }}\n            secrets\n"
                     "            ${{ github.job }}\n",
                     "        env: {A: '${{ github.sha }}'}\n", "        with:\n          path: a\\x\n"):
            with self.subTest(keys=keys):
                self.assertEqual([], self.violations(job_workflow(BUILD + self.secret_step(keys))))
        script = "echo ${{ steps.a.outcome }}\n          echo \"secrets are not given; secrets.X\""
        self.assertEqual([], self.violations(job_workflow(BUILD + run_step("Note", script))))

    def test_only_the_action_of_a_step_leaves_its_inputs_to_the_registry_rule(self):
        keys = (f"        with:\n          note: \"uses: docker/login-action@{SHA}\"\n"
                "          token: ${{ secrets.SONAR_TOKEN }}\n")
        self.assertEqual(1, len(self.violations(job_workflow(BUILD + self.secret_step(keys)))))

    def test_a_workflow_that_no_pull_request_starts_is_not_concerned(self):
        for on in ("workflow_dispatch", "schedule"):
            with self.subTest(on=on):
                text = job_workflow(TOKEN_CHECK + BUILD, on=on,
                                    job_env="    env:\n      SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}\n")
                self.write(f"{gate.WORKFLOWS}/analysis.yml", text)
                self.assertEqual([], self.failures())
        self.write(f"{gate.WORKFLOWS}/analysis.yml", job_workflow(TOKEN_CHECK + BUILD))
        failures = self.failures()
        self.assertTrue(any("runs repository code" in failure for failure in failures), failures)

    def test_a_trigger_written_inline_is_read_too(self):
        text = ("on: [push, pull_request]\njobs:\n  sonar:\n    runs-on: ubuntu-24.04\n    timeout-minutes: 5\n"
                "    steps:\n      - name: A\n        env:\n          T: ${{ secrets.T }}\n        run: echo ok\n"
                "      - name: B\n        run: ./mvnw -B test\n")
        self.assertEqual(1, len(self.violations(text)))


class ScannerConfigurationTest(TreeTest):
    """AUD-DEP-05, D4: the analysis reads no scanner configuration the pull request brings."""

    def violations(self, text: str) -> list[str]:
        return gate.find_scanner_configuration_violations(".github/workflows/pr-ci.yml", text)

    def test_an_analysis_job_that_refuses_the_configuration_and_writes_its_parameters_is_accepted(self):
        self.assertEqual([], self.violations(job_workflow(TOKEN_CHECK + REFUSAL + scanner_step())))
        self.write(f"{gate.WORKFLOWS}/pr-ci.yml", job_workflow(TOKEN_CHECK + REFUSAL + scanner_step()))
        self.assertEqual([], self.failures())

    def test_an_analysis_job_without_the_refusal_is_refused(self):
        for steps in (TOKEN_CHECK + scanner_step(), TOKEN_CHECK + scanner_step() + REFUSAL):
            with self.subTest(steps=steps):
                failures = self.violations(job_workflow(steps))
                self.assertEqual(1, len(failures), failures)
                for expected in ("pr-ci.yml:", "job 'sonar'", "sonar-project.properties"):
                    self.assertIn(expected, failures[0])

    def test_an_analysis_step_without_its_host_is_refused_and_names_the_parameter(self):
        for args in (SCANNER_ARGS.replace("            -Dsonar.host.url=https://sonarcloud.io\n", ""),
                     SCANNER_ARGS.replace("https://sonarcloud.io", "${{ vars.SONAR_HOST }}")):
            with self.subTest(args=args):
                failures = self.violations(job_workflow(TOKEN_CHECK + REFUSAL + scanner_step(args)))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("sonar.host.url", failures[0])
                self.assertNotIn("sonar.organization", failures[0])

    def test_the_token_is_recognized_in_every_form_of_its_reference(self):
        for value in ("${{ secrets['SONAR_TOKEN'] }}", "${{ Secrets.sonar_token }}", "${{ toJSON(secrets) }}"):
            with self.subTest(value=value):
                env = f"        env:\n          SONAR_TOKEN: {value}\n"
                failures = self.violations(job_workflow(scanner_step(env=env)))
                self.assertEqual(1, len(failures), failures)
                self.assertIn("sonar-project.properties", failures[0])
        env = "        env:\n          T: ${{ secrets['OTHER'] }}\n"
        self.assertEqual([], self.violations(job_workflow(scanner_step(env=env))))

    def test_each_missing_parameter_is_named(self):
        failures = self.violations(job_workflow(TOKEN_CHECK + REFUSAL + scanner_step("          args: -Dsonar.sources=.\n")))
        self.assertEqual(1, len(failures), failures)
        for parameter in ("sonar.host.url", "sonar.organization", "sonar.projectKey"):
            self.assertIn(parameter, failures[0])

    def test_a_job_without_the_analysis_token_or_a_workflow_without_pull_request_is_not_concerned(self):
        self.assertEqual([], self.violations(job_workflow(BUILD)))
        self.assertEqual([], self.violations(job_workflow(TOKEN_CHECK + scanner_step(), on="workflow_dispatch")))


class SonarReviewTest(TreeTest):
    """AUD-DEP-20: the written review covers the action that receives the SonarCloud token."""

    PINNED = f"uses: {SCANNER_ACTION} # v8"

    def change(self, relative: str, old: str, new: str) -> None:
        text = (self.root / relative).read_text(encoding="utf-8")
        self.assertIn(old, text)
        self.write(relative, text.replace(old, new))

    def assert_refused(self, *expected: str) -> None:
        failures = self.failures()
        self.assertEqual(1, len(failures), failures)
        for part in (PR_WORKFLOW, gate.SUPPLY_CHAIN_DOC, *expected):
            self.assertIn(part, failures[0])

    def test_a_review_of_the_pinned_action_is_accepted(self):
        self.assertEqual([], self.failures())

    def test_another_commit_in_the_workflow_is_refused_and_names_both_commits(self):
        self.change(PR_WORKFLOW, SCANNER_ACTION, SCANNER_ACTION.replace(SHA, OTHER_SHA))
        self.assert_refused(SHA, OTHER_SHA)

    def test_another_version_beside_the_right_commit_is_refused(self):
        self.change(PR_WORKFLOW, self.PINNED, self.PINNED.replace("# v8", "# v9.0.0"))
        self.assert_refused(f"v8 {SHA}", f"v9.0.0 {SHA}")

    def test_the_right_version_elsewhere_in_the_section_does_not_hide_a_wrong_review(self):
        self.change(PR_WORKFLOW, self.PINNED, self.PINNED.replace("# v8", "# v9.0.0"))
        self.change(gate.SUPPLY_CHAIN_DOC, "Action du scanner", "Voir `v9.0.0`. Action du scanner")
        self.assert_refused("v9.0.0")

    def test_a_page_without_the_section_is_refused(self):
        for page in ("# Supply chain\n", SONAR_REVIEW.replace(SONAR_HEADING, "## Autre jeton")):
            with self.subTest(page=page):
                self.write(gate.SUPPLY_CHAIN_DOC, page)
                self.assert_refused("Jeton SonarCloud")
        (self.root / gate.SUPPLY_CHAIN_DOC).unlink()
        self.assert_refused("Jeton SonarCloud")

    def test_a_review_written_under_another_heading_is_refused(self):
        self.write(gate.SUPPLY_CHAIN_DOC, f"{SONAR_HEADING}\n\nRien.\n\n" + SONAR_REVIEW.replace(SONAR_HEADING, "## Autre"))
        self.assert_refused("no reviewed version")

    def test_a_workflow_without_the_version_beside_the_commit_is_refused(self):
        for comment in ("", " # pinned"):
            with self.subTest(comment=comment):
                self.write(PR_WORKFLOW, job_workflow(TOKEN_CHECK + REFUSAL + scanner_step()))
                self.change(PR_WORKFLOW, self.PINNED, self.PINNED.replace(" # v8", comment))
                self.assert_refused("version comment")

    def test_a_workflow_where_no_action_receives_the_token_is_refused(self):
        self.write(PR_WORKFLOW, job_workflow(REFUSAL))
        self.assert_refused("SONAR_TOKEN")
        (self.root / PR_WORKFLOW).unlink()
        self.assert_refused("SONAR_TOKEN")

    def test_an_action_that_receives_the_token_in_another_form_needs_a_review_too(self):
        for value in ("${{ secrets['SONAR_TOKEN'] }}", "${{ SECRETS.SONAR_TOKEN }}", "${{ toJSON(secrets) }}"):
            with self.subTest(value=value):
                step = f"      - name: Other\n        uses: example/other@{OTHER_SHA} # v2\n        with:\n          t: {value}\n"
                self.write(PR_WORKFLOW, job_workflow(TOKEN_CHECK + REFUSAL + scanner_step() + step))
                self.assert_refused("example/other", OTHER_SHA)

    def test_the_action_is_found_by_the_token_it_receives_not_by_its_name(self):
        given = f"        with:\n          token: ${{{{ secrets.SONAR_TOKEN }}}}\n{SCANNER_ARGS}"
        step = (f"      - name: Scan\n        # why this action\n        uses: example/scan@{OTHER_SHA} # v2.1\n{given}")
        self.write(PR_WORKFLOW, job_workflow(CHECKOUT_STEP_WITHOUT_CREDENTIALS + REFUSAL + step))
        self.assert_refused("example/scan", OTHER_SHA, "v2.1")
        self.write(gate.SUPPLY_CHAIN_DOC, SONAR_REVIEW.replace("`v8`", "`v2.1`").replace(SHA, OTHER_SHA))
        self.assertEqual([], self.failures())


if __name__ == "__main__":
    unittest.main()
