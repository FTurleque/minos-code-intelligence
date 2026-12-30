#!/usr/bin/env python3
"""Tests of the way scripts/ci/qualify-docker-explorer.sh starts, fails and cleans, without a real Docker.

The script runs with a ``docker`` that keeps the containers, volumes, networks and images it is asked for in a
JSON file, next to resources of somebody else. What is proved here:

* whatever the end (a step that fails, SIGINT, SIGTERM), the resources and the work directory of the execution are
  gone, the resources of others and the two images received as arguments are untouched;
* a resource that cannot be removed fails the script and is named;
* the password reaches ``docker`` through standard input only, and no variable of the caller changes the project;
* the journals kept after a failure carry neither the token nor the password.

The verdict itself is proved by test_docker_explorer_checks.py, and the whole script by the release qualification.
The cases need a POSIX ``bash`` (Git Bash on Windows, never the WSL launcher); the signal cases are skipped on
Windows, where a signal sent to a process does not exist.
"""
from __future__ import annotations

import json
import os
import shutil
import signal
import stat
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PREFIX = "fixture-explorer"
IMAGES = ["fixture.invalid/admin:one", "fixture.invalid/query:one"]
OTHERS = {"containers": {"somebody-else": "other-project"}, "networks": {"other-network": "other-project"},
          "volumes": {"other-volume": "other-project", "other-postgres-data": None}, "images": [*IMAGES, "other"]}

FAKE_DOCKER = r'''
import json, os, pathlib, sys, time
arguments = sys.argv[1:]
root = pathlib.Path(os.environ["FAKE_DOCKER_ROOT"])
piped = arguments[:1] == ["compose"] and "-ec" in arguments and "cat >" in arguments[-1]
text = sys.stdin.read() if piped else ""
with open(root / "calls.jsonl", "a", encoding="utf-8") as log:
    log.write(json.dumps({"args": arguments, "stdin": text}) + "\n")
state_file = root / "state.json"
state = json.loads(state_file.read_text(encoding="utf-8"))


def end(status=0):
    state_file.write_text(json.dumps(state), encoding="utf-8")
    sys.exit(status)


def option(name):
    return arguments[arguments.index(name) + 1]


def listed(kind):
    key, _, value = option("--filter").partition("=")
    for name, project in state[kind].items():
        if (key == "label" and value == "com.docker.compose.project=" + str(project)) or value == "^" + name + "$":
            print(name)


if arguments[:2] == ["image", "inspect"]:
    end(0 if all(name in state["images"] for name in arguments[4:]) else 1)
if arguments[:2] == ["volume", "create"]:
    state["volumes"][arguments[-1]] = None
    end()
if arguments[:2] == ["volume", "rm"]:
    if os.environ.get("FAKE_DOCKER_STUCK_VOLUME"):
        end(1)
    state["volumes"].pop(arguments[-1], None)
    end()
if arguments[:2] in (["volume", "ls"], ["network", "ls"]):
    listed(arguments[0] + "s")
    end()
if arguments[0] == "ps" and os.environ.get("FAKE_DOCKER_BROKEN_PS"):
    end(1)
if arguments[0] == "ps":
    listed("containers")
    end()
if arguments[0] == "rm":
    state["containers"].pop(arguments[-1], None)
    end()
if arguments[0] in ("rmi", "image"):
    state["images"] = [name for name in state["images"] if name not in arguments]
    end()
if arguments[0] == "inspect":
    print("[{}]")
    end()
if arguments[0] != "compose":
    end(64)

project = option("--project-name")
command = arguments[arguments.index("explorer") + 1:]
if command[0] in ("run", "up"):
    state["networks"][project + "_runtime"] = project
    state["volumes"][project + "_tools"] = project
    state["containers"][project + "-" + command[-1].split("/")[-1][:12] + "-" + command[0]] = project
elif command[0] == "down":
    for kind in ("containers", "networks", "volumes"):
        state[kind] = {name: owner for name, owner in state[kind].items() if owner != project}
elif command[0] == "ps":
    print("0123")
elif command[0] == "logs":
    environment = pathlib.Path(option("--env-file")).read_text(encoding="utf-8")
    port = environment.split("MINOS_EXPLORER_PORT=")[1].split()[0]
    password = pathlib.Path(option("--env-file")).with_name("postgres.password").read_text(encoding="utf-8")
    print("http://127.0.0.1:" + port + "/#token=" + "t0" * 20 + "\npassword " + password)
elif command[0] == "exec":
    print(12)
if "semantic-index -type f" in command[-1]:
    print(0)
state_file.write_text(json.dumps(state), encoding="utf-8")
step = os.environ.get("FAKE_DOCKER_STEP")
if step and step in command:
    (root / "reached").touch()
    if os.environ.get("FAKE_DOCKER_BLOCK"):
        time.sleep(1.5)
    else:
        sys.exit(1)
'''


def posix_bash() -> str | None:
    """A POSIX bash: Git Bash next to git.exe on Windows (System32\\bash.exe starts WSL), bash elsewhere."""
    if os.name != "nt":
        return shutil.which("bash")
    git = shutil.which("git")
    for ancestor in list(Path(git).resolve().parents)[:3] if git else []:
        for candidate in (ancestor / "bin" / "bash.exe", ancestor / "usr" / "bin" / "bash.exe"):
            if candidate.is_file():
                return str(candidate)
    return None


BASH = posix_bash()


@unittest.skipIf(BASH is None, "no POSIX bash on this host")
class QualificationTest(unittest.TestCase):
    def setUp(self) -> None:
        directory = tempfile.TemporaryDirectory(prefix="minos-qualify-explorer-")
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.temporary = self.root / "tmp"
        self.kept = self.root / "evidence"
        self.bin = self.root / "bin"
        for path in (self.temporary, self.kept, self.bin):
            path.mkdir()
        (self.root / "state.json").write_text(json.dumps(OTHERS), encoding="utf-8")
        python = Path(sys.executable).as_posix()
        fake = self.root / "fake_docker.py"
        fake.write_text(FAKE_DOCKER, encoding="utf-8")
        self.executable("docker", f'exec "{python}" "{fake.as_posix()}" "$@"')
        self.executable("python3", 'if [ "$2" = "$FAKE_ACCEPTED_COMMAND" ]; then cat >/dev/null; exit 0; fi\n'
                                   f'exec "{python}" "$@"')
        # The checkout and its commit, whatever git makes of a worktree shared between two systems.
        self.executable("git", f'if [ "$2" = HEAD ]; then echo {"ab" * 20}; else echo "{ROOT.as_posix()}"; fi')

    def executable(self, name: str, line: str) -> None:
        path = self.bin / name
        path.write_text(f"#!/bin/sh\n{line}\n", encoding="utf-8", newline="\n")
        path.chmod(path.stat().st_mode | stat.S_IXUSR)

    def start(self, **variables: str) -> subprocess.Popen:
        environment = dict(os.environ, FAKE_DOCKER_ROOT=self.root.as_posix(), TMPDIR=self.temporary.as_posix(),
                           MINOS_EXPLORER_QUALIFICATION_PREFIX=PREFIX, PYTHONUTF8="1", FAKE_ACCEPTED_COMMAND="none")
        environment.update(variables)
        environment["PATH"] = str(self.bin) + os.pathsep + environment.get("PATH", "")
        return subprocess.Popen([BASH, "scripts/ci/qualify-docker-explorer.sh", *IMAGES, self.kept.as_posix()],
                                cwd=ROOT, env=environment, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                encoding="utf-8", errors="replace")

    def run_script(self, **variables: str) -> tuple[int, str]:
        process = self.start(**variables)
        output, _ = process.communicate(timeout=180)
        return process.returncode, output

    def calls(self) -> list[dict]:
        return [json.loads(line) for line in (self.root / "calls.jsonl").read_text(encoding="utf-8").splitlines()]

    def password(self) -> str:
        return next(call["stdin"] for call in self.calls() if "postgres.password" in call["args"][-1])

    def assert_only_others_remain(self) -> None:
        self.assertEqual(OTHERS, json.loads((self.root / "state.json").read_text(encoding="utf-8")))
        self.assertEqual([], list(self.temporary.iterdir()), "the work directory must be removed")
        for call in self.calls():
            self.assertNotIn("rmi", call["args"])
            self.assertNotIn("--rmi", call["args"])
            self.assertNotIn(["image", "rm"], [call["args"][:2]])
            self.assertNotIn("prune", call["args"])

    def test_a_failure_at_any_step_leaves_nothing_behind(self) -> None:
        steps = {"minos-data-bootstrap": "data directory", "--wait": "managed PostgreSQL",
                 "import-scip": "import and local-hash index", "semantic-index-sync": "import and local-hash index",
                 "minos-explorer": "start of minos-explorer"}
        for step, name in steps.items():
            with self.subTest(step=step):
                status, output = self.run_script(FAKE_DOCKER_STEP=step)
                self.assertEqual(1, status, output)
                self.assertIn(f"explorer qualification FAILED: {name}", output)
                self.assert_only_others_remain()

    def test_an_accepted_judgement_succeeds_and_leaves_nothing_behind(self) -> None:
        status, output = self.run_script(FAKE_ACCEPTED_COMMAND="judge")
        self.assertEqual(0, status, output)
        self.assertNotIn("FAILED", output)
        self.assert_only_others_remain()

    def test_a_refused_judgement_fails_and_leaves_nothing_behind(self) -> None:
        # Nothing answers on the port and `docker inspect` describes nothing: the judgement must not pass.
        status, output = self.run_script()
        self.assertEqual(1, status, output)
        self.assertIn("read.page", output)
        self.assertIn("explorer qualification FAILED: judgement", output)
        self.assert_only_others_remain()
        created = {call["args"][-1] for call in self.calls() if call["args"][:2] == ["volume", "create"]}
        self.assertTrue(all(name.startswith(PREFIX + "-") for name in created), created)

    def test_the_secrets_are_neither_arguments_nor_output_nor_evidence(self) -> None:
        _, output = self.run_script()
        password = self.password()
        self.assertRegex(password, r"^[0-9a-f]{48}$")
        self.assertNotIn(password, json.dumps([call["args"] for call in self.calls()]))
        kept = sorted(path.name for path in self.kept.iterdir())
        self.assertEqual(["explorer-checks.json", "explorer-inspect.json", "explorer.log", "postgres.log"], kept)
        for text in (output, *(path.read_text(encoding="utf-8") for path in self.kept.iterdir())):
            self.assertNotIn(password, text)
            self.assertNotIn("t0" * 20, text)
        self.assertIn("[removed]", (self.kept / "postgres.log").read_text(encoding="utf-8"))

    def test_the_variables_of_the_caller_do_not_reach_compose(self) -> None:
        probe = "env >> \"$FAKE_DOCKER_ROOT/environment.txt\"\n"
        docker = self.bin / "docker"
        docker.write_text(docker.read_text(encoding="utf-8").replace("exec ", probe + "exec ", 1),
                          encoding="utf-8", newline="\n")
        self.run_script(FAKE_DOCKER_STEP="minos-data-bootstrap", MINOS_DATA_DIR="/real/data",
                        MINOS_POSTGRES_VOLUME="real-volume", COMPOSE_PROFILES="ollama")
        environment = (self.root / "environment.txt").read_text(encoding="utf-8")
        for name in ("MINOS_DATA_DIR", "MINOS_POSTGRES_VOLUME", "COMPOSE_PROFILES"):
            self.assertNotIn(f"\n{name}=", environment)

    def test_a_resource_that_stays_is_named(self) -> None:
        status, output = self.run_script(FAKE_ACCEPTED_COMMAND="judge", FAKE_DOCKER_STUCK_VOLUME="yes")
        self.assertEqual(1, status, "an accepted service does not excuse what stays")
        self.assertRegex(output, r"may remain: " + PREFIX + r"-[0-9a-f]{12}-\d+-postgres-data")

    def test_an_inventory_that_cannot_be_read_is_not_a_clean_end(self) -> None:
        status, output = self.run_script(FAKE_ACCEPTED_COMMAND="judge", FAKE_DOCKER_BROKEN_PS="yes")
        self.assertEqual(1, status, output)
        self.assertIn("may remain: not readable", output)

    def test_the_files_of_a_local_index_are_counted_or_the_count_fails(self) -> None:
        self.run_script()
        command = next(call["args"][-1] for call in self.calls() if "semantic-index -type f" in call["args"][-1])
        data = self.root / "data"
        command = command.replace("/var/lib/minos", data.as_posix())

        def count(before: str = "") -> tuple[int, str]:
            done = subprocess.run([BASH, "-ec", before + command], capture_output=True, text=True, timeout=60,
                                  check=False)
            return done.returncode, done.stdout.strip()

        self.assertNotEqual(0, count()[0], "a data directory that cannot be entered is not an absent index")
        data.mkdir()
        self.assertEqual((0, "0"), count())
        (data / "semantic-index" / "project").mkdir(parents=True)
        self.assertEqual((0, "0"), count())
        for name in ("one", "two"):
            (data / "semantic-index" / "project" / name).touch()
        self.assertEqual((0, "2"), count())
        # A function, not a file of PATH: Git Bash puts its own tools first.
        broken = "find() { echo semantic-index/one; return 1; }\n"
        self.assertNotEqual(0, count(broken)[0], "a list that was not read to its end must not be counted")

    def test_an_absent_image_stops_before_anything_is_created(self) -> None:
        state = dict(OTHERS, images=["other"])
        (self.root / "state.json").write_text(json.dumps(state), encoding="utf-8")
        status, _ = self.run_script()
        self.assertNotEqual(0, status)
        self.assertEqual(["image"], [call["args"][0] for call in self.calls()])
        self.assertEqual([], list(self.temporary.iterdir()))

    def test_bad_arguments_are_a_usage_error(self) -> None:
        done = subprocess.run([BASH, "scripts/ci/qualify-docker-explorer.sh", "one"], cwd=ROOT, capture_output=True,
                              timeout=60, check=False)
        self.assertEqual(2, done.returncode)
        for prefix in ("UPPER", "a b", "-a", "a/b"):
            with self.subTest(prefix=prefix):
                self.assertEqual(2, self.run_script(MINOS_EXPLORER_QUALIFICATION_PREFIX=prefix)[0])
        self.assertFalse((self.root / "calls.jsonl").exists())

    @unittest.skipIf(os.name == "nt", "Windows has no signal to send to a process")
    def test_a_signal_leaves_nothing_behind(self) -> None:
        for name, status in (("SIGINT", 130), ("SIGTERM", 143)):
            for step in ("minos-data-bootstrap", "--wait", "import-scip", "minos-explorer"):
                with self.subTest(signal=name, step=step):
                    reached = self.root / "reached"
                    reached.unlink(missing_ok=True)
                    process = self.start(FAKE_DOCKER_STEP=step, FAKE_DOCKER_BLOCK="yes")
                    deadline = time.monotonic() + 60
                    while not reached.exists() and process.poll() is None and time.monotonic() < deadline:
                        time.sleep(0.02)
                    self.assertTrue(reached.exists(), "the step was not reached")
                    process.send_signal(getattr(signal, name))
                    output, _ = process.communicate(timeout=120)
                    self.assertEqual(status, process.returncode, output)
                    self.assert_only_others_remain()


if __name__ == "__main__":
    unittest.main()
