#!/usr/bin/env python3
"""Fail when a GitHub workflow uses a mutable third-party action, an unpinned Inno Setup,
an ambiguously-resolved Inno Setup compiler, a floating runner image, or interpolates a GitHub
Actions expression directly inside a shell run: block instead of routing it through env:.

A floating runner image (`ubuntu-latest`, any `runs-on` label ending in `-latest`) changes under
the workflow without a commit: the job then runs on a system no pull request qualified. Every
`runs-on` names a versioned image (`ubuntu-24.04`, `windows-2022`); a GitHub-hosted floating label
is refused anywhere in a workflow, so a matrix cannot reintroduce it through `${{ matrix.os }}`.

Readable structure: the other rules read a workflow line by line, so a form of YAML they would not see is refused. The
keys of the workflow, of its jobs and of their steps are plain keys (`"on":` excepted); `jobs:`, a job and `steps:` hold a
block; no such key takes an anchor, an alias or a tag; a step is a block mapping, never an alias or a flow mapping; and
`uses:` holds, on its line, `action@ref` or a local path. Below these keys, an anchor or an alias is not looked for.

Job hardening (AUD-DEP-12, AUD-DEP-13): every `actions/checkout` says `persist-credentials: false` (this repository
is public: its `git fetch` calls are anonymous; a private repository would authenticate them explicitly); every job
that runs on a runner declares `timeout-minutes`; a job that logs in to Docker Hub logs out in its first `run:` step
after the login, unless DOCKER_LOGIN_KEPT names it with a reason, and a stale entry of that list is refused; that
logout step runs no repository code (a script under scripts/, the Maven wrapper), which goes in a step before the
login. The logout must run: `docker logout` is a command of the step's script, or sits in a shell function that an
active `trap <function> EXIT` calls; a commented-out line, a function nobody traps and a trap that is cleared leave
the token on disk and are refused. The test jobs read the PostgreSQL test image before the login
(`scripts/dev/start-test-postgres.sh --print-image`) and start its container after the logout (AUD-DEP-14).

Secrets and the code of a pull request (AUD-DEP-05): in a workflow started by `pull_request`, a job one of whose steps
receives a secret (through its `env:`, its script, or the `with:` of an action other than docker/login-action) runs
neither the Maven wrapper, nor a script of the repository, nor a local action (`uses: ./...`) in any of its steps: that
code comes from the pull request and shares the runner with the secret. There is no exception list. Every reference to the
`secrets` context inside an expression counts, whatever its case, `secrets['NAME']` and the whole context included, on
one line or several, in a comment too; a value of an `env:` or a `with:` whose text is not visible there (alias, anchor,
tag, escaped character between double quotes) counts as a secret. An `env:` of a job or of the
workflow references no secret but `secrets.DOCKERHUB_USERNAME` (an identifier), under the variable of that name: raising
a token to the job would hand it to every step (AUD-SEC-23). Read there: `env: {}`, or a block of entries `NAME: value`,
each on its line, the name made of letters, digits, `_` and `-`, name and value quoted or not. Every reference of a value
is judged, `secrets['NAME']` and the whole `secrets` context included. Refused as unreadable, with or without a secret:
any other key (dot, space, escape, `?`, `<<`), a value that goes on below its line, a backslash between double quotes, an
anchor, an alias, a tag, a collection, and an `env:` held by a flow mapping or an expression. The `env:` of the
`container:` of a job and of each of its `services:` follows the same rule: the steps can read it. Their `credentials:`
may reference a secret, the runner removes them before the first step. A `container:` is an image name or a block of plain
keys, `services:` a block of such blocks; any other form is refused. A job that hands
SONAR_TOKEN to a step refuses a sonar-project.properties of the checked-out tree in a `run:` step before the analysis,
and its analysis step writes sonar.host.url, sonar.organization and sonar.projectKey as literal values.

Written review of the action that receives the SonarCloud token (AUD-DEP-20): the section "Jeton SonarCloud" of
docs/developer/supply-chain.md writes the version and the commit of every external action that receives SONAR_TOKEN in
pr-ci.yml, as "`vX.Y.Z`, commit `<sha>`", and no other. A bump of the action fails until its review is written. The gate
proves that both texts agree, not that the review is right.

Release provenance (AUD-DEP-06): a job that publishes release assets (`publish-windows-release.ps1` outside
`-ValidateOnly`, `gh release create`, `gh release upload`) runs `actions/attest-build-provenance` before it and holds
`id-token: write` and `attestations: write` at job level; no workflow grants either at its top level. Every script
path named by docs/developer/supply-chain.md is a file of the repository.

Writing the Maven cache (AUD-DEP-22): an entry is immutable, so the first job that saves it fixes its content. Every
`actions/setup-java` step with `cache: maven` says `cache-read-only: true`, except the one of the job `verify` of
pr-ci.yml, which carries exactly `${{ github.ref != 'refs/heads/main' }}`, and the jobs MAVEN_CACHE_WRITERS names with a
reason; a stale entry of that list is refused. A workflow started by a pull request uses neither `actions/cache` nor
`actions/cache/save`, only `actions/cache/restore`. Read: `cache` and `cache-read-only` as literal entries of the
step's `with:` block, quoted or not. A `cache` that is an expression or goes on below its line, and a `with:` that is not
a block of such entries, cannot be read and are refused. Not read: the content of a local action, a reusable workflow that a pull request
reaches only through a call, and a cache saved by another action.

`--root` points the gate at another tree (default: this repository).
Self-test: scripts/quality/test_check_workflow_pins.py.
"""
from __future__ import annotations

import re
import sys
from itertools import takewhile
from pathlib import Path
from typing import NamedTuple

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - après l'ajout du dossier du script au chemin

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ".github/workflows"
USES = re.compile(r"\buses:\s*[\"']?(?P<target>[^@\s\"']+)@(?P<ref>[^\s\"'#]+)")
SHA = re.compile(r"[0-9a-fA-F]{40}")
INNO_VERSION = "6.7.1"

# `run:` as a key of a step, including the first key of a step written `- run: ...`.
RUN_KEY = re.compile(r"^(?P<indent>[ \t]*)(?:-[ \t]+)?run:[ \t]*(?P<rest>.*)$")
BLOCK_SCALAR = re.compile(r"^[|>][+-]?\d*$")
GHA_EXPRESSION = re.compile(r"\$\{\{\s*(?P<inner>.*?)\s*\}\}")

# GitHub-runtime-controlled, closed-enum values that cannot carry attacker-influenced text no
# matter what a workflow input, PR title/branch, tag, or external event contains. These are exempt
# from the run: interpolation check; everything else must cross into the shell through env:.
SAFE_RUN_EXPRESSIONS = re.compile(r"^steps\.[A-Za-z0-9_-]+\.(outcome|conclusion)$")

ISCC_AMBIGUOUS_SEARCH_MARKERS = ("Get-Command ISCC.exe",)
ISCC_ENV_EXPORT = re.compile(r"ISCC_PATH=.*>>\s*\$env:GITHUB_ENV")

RUNS_ON = re.compile(r"^(?P<indent>[ \t]*)(?:-[ \t]+)?runs-on:[ \t]*(?P<value>.*)$")
# A runs-on label that floats with its provider: anything ending in `-latest`.
FLOATING_RUNNER = re.compile(r"(?<![\w.-])(?P<label>[\w.-]+-latest)(?![\w.-])")
# GitHub-hosted floating labels: only ever runner images, refused on any line (matrix, env, inputs).
HOSTED_FLOATING_RUNNER = re.compile(r"(?<![\w.-])(?P<label>(?:ubuntu|windows|macos)-latest)(?![\w.-])")


def relative(root: Path, path: Path) -> str:
    """Path of a file of the tree, with `/` separators on every system."""
    return path.relative_to(root).as_posix()


def _without_comment(line: str) -> str:
    """The YAML content of a line: a whole-line comment is empty, a trailing ` #` comment is dropped."""
    if line.strip().startswith("#"):
        return ""
    return re.split(r"\s#", line, maxsplit=1)[0]


def find_floating_runner_violations(label: str, text: str) -> tuple[list[str], int]:
    """(failures, number of runs-on keys read): no job runs on a runner image that floats.

    A `runs-on` value is read inline (scalar or flow sequence) and on the lines nested under it (block
    sequence, `labels:` of a runner group). A GitHub-hosted floating label is also refused on any other
    line, where it can only be a runner chosen through an expression (`${{ matrix.os }}`).
    """
    failures: list[str] = []
    flagged: set[int] = set()
    runs_on = 0
    lines = text.splitlines()
    nested_indent: int | None = None
    for number, line in enumerate(lines, start=1):
        content = _without_comment(line)
        if not content.strip():
            continue
        indent = len(line) - len(line.lstrip(" \t"))
        if nested_indent is not None and indent <= nested_indent:
            nested_indent = None
        match = RUNS_ON.match(content)
        if match:
            runs_on += 1
            nested_indent = indent
            candidates = FLOATING_RUNNER.finditer(match.group("value"))
        elif nested_indent is not None:
            candidates = FLOATING_RUNNER.finditer(content)
        else:
            candidates = HOSTED_FLOATING_RUNNER.finditer(content)
        for candidate in candidates:
            if number in flagged:
                break
            flagged.add(number)
            failures.append(
                f"{label}:{number}: floating runner image '{candidate.group('label')}' -- pin a versioned "
                f"runner image (ubuntu-24.04, windows-2022): '-latest' changes without a commit."
            )
    return failures, runs_on


TOP_LEVEL_JOBS = re.compile(r"^jobs:\s*$")
MAPPING_KEY = re.compile(r"^(?P<indent>[ \t]*)(?:-[ \t]+)?(?P<key>[A-Za-z0-9_-]+):(?:\s|$)")
STEP_ITEM = re.compile(r"^(?P<indent>[ \t]*)-(?:[ \t]|$)")
PERSIST_CREDENTIALS_FALSE = re.compile(r"^\s*persist-credentials:\s*['\"]?false['\"]?\s*$")
CHECKOUT = "actions/checkout"
DOCKER_LOGIN = "docker/login-action"

# Jobs that keep their Docker Hub login while the repository's code runs (AUD-DEP-13, decision D4 of
# durcir-les-workflows-github): {(workflow file, job id): reason}. Every other job that logs in pulls what it needs,
# then runs `docker logout` in the first `run:` step after the login. An entry that no longer names a job logging
# in is refused, so the list can only shrink with the workflows.
DOCKER_LOGIN_KEPT = {
    ("docker-upgrade-qualification.yml", "real-docker-upgrade"):
        "Candidate A is built from another commit, whose Dockerfile may name other base-image digests.",
    ("release-promotion-gate.yml", "docker-upgrade-qualification"):
        "Candidate A is real main, whose Dockerfile may name other base-image digests than the candidate's.",
}


# Secrets and the code of a pull request (AUD-DEP-05, decision D2 of isoler-l-analyse-sonarcloud-du-code-de-la-pr): in a
# workflow started by a pull request, a job that hands a secret to one of its steps runs no code of the repository in
# any step. The steps of a job share the runner, $HOME, ~/.m2 and .mvn/: code that a pull request brings (a Maven
# plugin, a build extension, a script) can reach a secret given to another step of the same job. There is no exception
# list; a login to Docker Hub is left to DOCKER_LOGIN_KEPT and its logout rule (AUD-DEP-13).
# The only secret an `env:` of a job or of a workflow may reference, under the variable of the same name: an identifier,
# not a token.
JOB_ENV_SECRET_ALLOWED = frozenset({"DOCKERHUB_USERNAME"})
# A readable entry of such an `env:`: its value is empty, a closed quoted scalar without escape, or a plain scalar. The
# trailing comment is already cut, so a quoted value that held a ` #` is no longer closed, and is refused.
SHARED_ENV_ENTRY = re.compile(
    r"""^[ ]*(?P<quote>["']?)(?P<name>[A-Za-z0-9_-]+)(?P=quote)[ ]*:"""
    r"""(?:[ ]+(?P<value>'(?:[^']|'')*'|"[^"\\]*"|[^\s"'|>&*!{}\[\]%@`].*))?\s*$""")
# Any use of the `secrets` context in an expression, whose names ignore case: `secrets.NAME`, `secrets['NAME']`, or the
# context itself. A property of another context (`needs.a.outputs.secrets`) is not one.
SECRETS_CONTEXT = re.compile(r"(?<![\w.-])secrets(?![\w-])(?:\s*\.\s*[\w*-]+|\s*\[[^\]]*\])?", re.IGNORECASE)
# The name a reference reads; a reference without one (the whole context, a computed name) may read any secret.
SECRET_NAME = re.compile(r"secrets\s*(?:\.\s*(?P<dotted>[\w-]+)|\[\s*'+(?P<quoted>[\w-]+)'+\s*\])", re.IGNORECASE)
# An expression, up to the `}}` outside its string literals, or to the end of the text.
EXPRESSION = re.compile(r"\$\{\{(?:'[^']*(?:'|\Z)|[^'])*?(?:\}\}|\Z)")
# In a value between double quotes: a character written by its code, or a line joined to the next one.
CHARACTER_ESCAPE = re.compile(r"\\[xuU\n]")
FLOW_ALIAS = re.compile(r"[\s,:{\[][*&]\w")
UNREADABLE_VALUE = "a value this gate cannot read"
UNREADABLE_CONTAINER = ("holds a line this gate cannot read -- write an image name or a block of plain keys, its env: and "
                        "credentials: as blocks of 'NAME: value' entries, without expression, anchor, alias nor flow "
                        "mapping in their place")
UNREADABLE_SHARED_ENV = ("holds a line this gate cannot read -- write each entry as 'NAME: value' on one line (letters, "
                         "digits, '_' and '-' in the name), without escape, anchor, alias, tag nor flow mapping")
STEP_NAME = re.compile(r"^\s*(?:-\s+)?name:\s*(?P<name>.+?)\s*$")
PULL_REQUEST_KEY = re.compile(r"^\s*(?:-\s+)?[\"']?pull_request(?:_target)?[\"']?\s*(?::.*)?$")
PULL_REQUEST_INLINE = re.compile(r"\bpull_request(?:_target)?\b")
# A step that calls an action of the repository itself (`uses: ./...`): its code comes from the pull request.
LOCAL_ACTION = re.compile(r"^\s*(?:-\s+)?uses:\s*[\"']?\./")

# The analysis of a pull request (AUD-DEP-05, decision D4): a job that hands the SonarCloud token to a step refuses, in
# a step before the analysis, a scanner configuration file of the checked-out tree, and writes in the workflow the
# parameters that go with the token. The scanner would otherwise read the host or the proxy the pull request chooses.
SONAR_TOKEN_SECRET = "SONAR_TOKEN"
SCANNER_CONFIGURATION = "sonar-project.properties"
SCANNER_PARAMETERS = ("sonar.host.url", "sonar.organization", "sonar.projectKey")

# Code of the repository in the step that logs out: a script under scripts/ or the Maven wrapper. That step runs while
# the token is on disk, so it only pulls what an earlier step computed.
REPOSITORY_CODE = re.compile(r"(?:^|[\s\"'./\\])scripts[/\\]|\bmvnw\b")


def _content_indent(line: str) -> int:
    return len(line) - len(line.lstrip(" \t"))


def _jobs(text: str) -> list[tuple[str, int, list[tuple[int, str]]]]:
    """(job id, line number of its key, [(line number, line)] of its body) for each job of the top-level `jobs:`."""
    jobs: list[tuple[str, int, list[tuple[int, str]]]] = []
    in_jobs = False
    job_indent: int | None = None
    for number, line in enumerate(text.splitlines(), start=1):
        content = _without_comment(line)
        if not content.strip():
            continue
        indent = _content_indent(content)
        if indent == 0:
            in_jobs = bool(TOP_LEVEL_JOBS.match(content))
            continue
        if not in_jobs:
            continue
        if job_indent is None:
            job_indent = indent
        key = MAPPING_KEY.match(content)
        if indent == job_indent and key:
            jobs.append((key.group("key"), number, []))
        elif jobs and indent > job_indent:
            jobs[-1][2].append((number, content))
    return jobs


def _child_keys(body: list[tuple[int, str]]) -> dict[str, int]:
    """{key: line number} of the direct keys of a job body."""
    if not body:
        return {}
    indent = _content_indent(body[0][1])
    keys: dict[str, int] = {}
    for number, line in body:
        key = MAPPING_KEY.match(line)
        if key and _content_indent(line) == indent and not STEP_ITEM.match(line):
            keys.setdefault(key.group("key"), number)
    return keys


def _steps(body: list[tuple[int, str]]) -> list[tuple[int, list[str]]]:
    """(line number, lines) of each item of the `steps:` sequence of a job body."""
    steps: list[tuple[int, list[str]]] = []
    steps_indent: int | None = None
    item_indent: int | None = None
    for number, line in body:
        indent = _content_indent(line)
        if steps_indent is None:
            key = MAPPING_KEY.match(line)
            if key and key.group("key") == "steps" and not STEP_ITEM.match(line):
                steps_indent = indent
            continue
        item = STEP_ITEM.match(line)
        if indent < steps_indent or (indent == steps_indent and not item):
            break
        if item and (item_indent is None or indent == item_indent):
            item_indent = indent
            steps.append((number, [line]))
        elif steps:
            steps[-1][1].append(line)
    return steps


def _step_uses(step: list[str], action: str) -> bool:
    return any((match := USES.search(line)) is not None and match.group("target") == action for line in step)


def _step_runs(step: list[str]) -> bool:
    return any(RUN_KEY.match(line) for line in step)


# A key the line-by-line rules can read, with its value: unquoted, its colon attached, without anchor, alias nor tag.
PLAIN_KEY = re.compile(r"^[ \t]*(?P<key>[A-Za-z0-9_-]+):(?:[ \t]+(?P<value>[^\s&*!].*?))?[ \t]*$")
QUOTED_ON = re.compile(r"^([\"'])on\1:")


def _unreadable_line(lines: list[tuple[int, str]], indent: int, blocks: frozenset[str] | None) -> int | None:
    """The first line at `indent`, or above, that is not a plain key, or gives an inline value to a key of `blocks` (to any
    key when None); list items are left aside."""
    for number, line in lines:
        if _content_indent(line) > indent or STEP_ITEM.match(line):
            continue
        entry = PLAIN_KEY.match(line)
        if entry is None or entry.group("value") and (blocks is None or entry.group("key") in blocks):
            return number
    return None


def _is_readable_step(step: list[str]) -> bool:
    lines = _step_lines(step)
    if not lines or _unreadable_line([(0, line) for line in lines], _content_indent(lines[0]), frozenset()) is not None:
        return False
    keys = [PLAIN_KEY.match(line) for line in lines if _content_indent(line) == _content_indent(lines[0])]
    actions = [key.group("value") or "" for key in keys if key and key.group("key") == "uses"]
    return all(USES.search(f"uses: {action}") or action.lstrip("'\"").startswith("./") for action in actions)


def _unreadable_job_lines(body: list[tuple[int, str]]) -> list[int]:
    """The lines of a job body that hide its steps, or a step, from the other rules."""
    if not body:
        return []
    steps = _steps(body)
    unreadable = _unreadable_line(body, _content_indent(body[0][1]), frozenset())
    if unreadable is None and not steps:
        unreadable = _child_keys(body).get("steps")
    if unreadable is not None:
        return [unreadable]
    return [line for line, step in steps if not _is_readable_step(step)]


def find_unreadable_structure_violations(label: str, text: str) -> list[str]:
    """The lines of a workflow whose YAML form would hide a job, a step or an action from the other rules."""
    lines = [(number, QUOTED_ON.sub("on:", _without_comment(line)))
             for number, line in enumerate(text.splitlines(), start=1)]
    lines = [(number, line) for number, line in lines if line.strip() and line.rstrip() != "---"]
    found = [_unreadable_line(lines, 0, frozenset({"jobs"}))]
    start = next((index + 1 for index, (_number, line) in enumerate(lines) if TOP_LEVEL_JOBS.match(line)), len(lines))
    jobs = list(takewhile(lambda entry: _content_indent(entry[1]) > 0, lines[start:]))
    if jobs:
        found.append(_unreadable_line(jobs, _content_indent(jobs[0][1]), None))
    if lines and _content_indent(lines[0][1]) > 0:
        found.append(lines[0][0])
    for _job, _job_line, body in _jobs(text):
        found.extend(_unreadable_job_lines(body))
    return [f"{label}:{number}: YAML form this gate cannot read -- write a plain key, a block of keys or steps, and "
            f"'uses: action@commit' on one line, without quotes around the key, flow mapping, anchor nor alias."
            for number in sorted({number for number in found if number is not None})]


DOCKER_LOGOUT = re.compile(r"\bdocker\s+logout\b")
# `docker logout` as a command of its own: at the start of a line, after a separator, or after a keyword.
DIRECT_DOCKER_LOGOUT = re.compile(r"(?:^|[;&|({]|\b(?:then|do|else)\b)\s*docker\s+logout\b")
SHELL_FUNCTION_START = re.compile(
    r"^\s*(?:function\s+(?P<keyword_name>\w+)(?:\s*\(\s*\))?|(?P<paren_name>\w+)\s*\(\s*\))\s*(?P<brace>\{)?(?P<rest>.*)$")
TRAP_ON_EXIT = re.compile(r"\btrap\s+(?:--\s+)?['\"]?(?P<name>[A-Za-z_]\w*)['\"]?(?:\s+[A-Z0-9]+)*?\s+(?:EXIT|0)\b")
TRAP_CLEARED = re.compile(r"\btrap\s+(?:--\s+)?(?:-|''|\"\")(?:\s+[A-Z0-9]+)*?\s+(?:EXIT|0)\b")


def _run_script(step: list[str]) -> list[str]:
    """The shell lines of a step's `run:` (inline value, then the block under it). Whole-line comments are already
    gone: the jobs are read through _without_comment."""
    script: list[str] = []
    key_column: int | None = None
    for line in step:
        if key_column is None:
            match = RUN_KEY.match(line)
            if match is None:
                continue
            body = line[len(match.group("indent")):]
            key_column = len(match.group("indent")) + (len(body) - len(body[1:].lstrip(" \t")) if body.startswith("-") else 0)
            rest = match.group("rest").strip()
            if rest and not BLOCK_SCALAR.match(rest):
                script.append(rest)
        elif _content_indent(line) > key_column:
            script.append(line)
        else:
            break
    return script


def _logout_runs(step: list[str]) -> bool:
    """Whether the `docker logout` of a step is executed: written as a command of the script itself, or inside a
    function that an active `trap <function> EXIT` calls. A logout inside a function nobody traps, or one whose trap is
    commented out or cleared, is text only: the token stays on disk while the next steps run.

    The reading is syntactic (the shell forms the workflows use): a function is `name() {` or `function name {` up to
    its balancing brace; any other way of arranging the call (an inline trap command, a sourced file) is not seen,
    so the step is refused and the logout is written in one of the two forms.
    """
    direct = False
    logout_functions: set[str] = set()
    trapped: set[str] = set()
    function: str | None = None
    pending: str | None = None
    depth = 0
    for line in _run_script(step):
        if pending is not None:
            if line.strip().startswith("{"):
                function, depth, line, pending = pending, 0, line.strip(), None
            else:
                pending = None
        if function is None:
            start = SHELL_FUNCTION_START.match(line)
            if start is not None:
                name = start.group("keyword_name") or start.group("paren_name")
                if start.group("brace"):
                    function, depth, line = name, 0, "{" + start.group("rest")
                elif not start.group("rest").strip():
                    pending = name
                    continue
        if function is not None:
            if DOCKER_LOGOUT.search(line):
                logout_functions.add(function)
            depth += line.count("{") - line.count("}")
            if depth <= 0:
                function = None
            continue
        if DIRECT_DOCKER_LOGOUT.search(line):
            direct = True
        if TRAP_CLEARED.search(line):
            trapped.clear()
        for trap in TRAP_ON_EXIT.finditer(line):
            trapped.add(trap.group("name"))
    return direct or bool(logout_functions & trapped)


def find_job_hardening_violations(label: str, text: str) -> tuple[list[str], set[str]]:
    """(failures, ids of the jobs kept logged in to Docker Hub) for the jobs of one workflow.

    * a checkout leaves the repository token in `.git/config` unless it says `persist-credentials: false`; every
      `git fetch` of the workflows is anonymous on this public repository, so none needs it;
    * a job that runs on a runner (`runs-on`) without `timeout-minutes` can hold it for GitHub's 360-minute default;
      a reusable-workflow call (`uses:` at job level) has no runner and cannot carry the key;
    * a job that logs in to Docker Hub runs `docker logout` in its first `run:` step after the login, unless it is
      named in DOCKER_LOGIN_KEPT with its reason.
    """
    workflow = label.rsplit("/", 1)[-1]
    failures: list[str] = []
    kept: set[str] = set()
    for job, job_line, body in _jobs(text):
        keys = _child_keys(body)
        if "runs-on" in keys and "timeout-minutes" not in keys:
            failures.append(
                f"{label}:{job_line}: job '{job}' runs on a runner without timeout-minutes -- a stuck step would "
                f"hold the runner for GitHub's 360-minute default."
            )
        logged_in = False
        for step_line, step in _steps(body):
            if _step_uses(step, CHECKOUT) and not any(PERSIST_CREDENTIALS_FALSE.match(line) for line in step):
                failures.append(
                    f"{label}:{step_line}: actions/checkout without 'persist-credentials: false' -- the repository "
                    f"token stays in .git/config for every later step of job '{job}'."
                )
            if _step_uses(step, DOCKER_LOGIN):
                logged_in = True
                if (workflow, job) in DOCKER_LOGIN_KEPT:
                    kept.add(job)
                continue
            if logged_in and _step_runs(step) and (workflow, job) not in DOCKER_LOGIN_KEPT:
                logged_in = False
                if not any(DOCKER_LOGOUT.search(line) for line in _run_script(step)):
                    failures.append(
                        f"{label}:{step_line}: job '{job}' runs code while logged in to Docker Hub -- pull the pinned "
                        f"images, then 'docker logout' in the first run: step after the login, or name the job in "
                        f"DOCKER_LOGIN_KEPT with its reason."
                    )
                elif not _logout_runs(step):
                    failures.append(
                        f"{label}:{step_line}: job '{job}' writes 'docker logout' in the step after the login but "
                        f"never runs it -- call it as a command of the script, or call the function that holds it "
                        f"with an active 'trap <function> EXIT': the token would stay on disk for the next steps."
                    )
                elif any(REPOSITORY_CODE.search(line) for line in step):
                    failures.append(
                        f"{label}:{step_line}: job '{job}' runs repository code in the step that logs out of Docker "
                        f"Hub -- compute what it needs in a step before the login; after the login, only pull."
                    )
    return failures, kept


ATTESTATION = "actions/attest-build-provenance"
ATTESTATION_PERMISSIONS = ("id-token", "attestations")
# A step that puts files on a GitHub Release: the publication script outside its validation-only mode, or the CLI.
RELEASE_ASSET_PUBLICATION = re.compile(
    r"publish-windows-release\.ps1(?!.*-ValidateOnly)|\bgh\s+release\s+(?:create|upload)\b")
TOP_LEVEL_PERMISSIONS = re.compile(r"^permissions:\s*(?P<value>\S*)\s*$")
SUPPLY_CHAIN_DOC = "docs/developer/supply-chain.md"
DOCUMENTED_SCRIPT = re.compile(r"(?:\.[\\/])?(?P<path>scripts[\\/][A-Za-z0-9_.\\/-]+\.(?:ps1|psm1|py|sh|json))")


def _permissions(lines: list[tuple[int, str]], indent: int) -> dict[str, str]:
    """{scope: access} of the `permissions:` key written at `indent` among `lines` (`write-all` grants every scope)."""
    granted: dict[str, str] = {}
    inside = False
    for _number, line in lines:
        current = _content_indent(line)
        key = MAPPING_KEY.match(line)
        if inside:
            if current <= indent:
                break
            if key:
                granted[key.group("key")] = line.split(":", 1)[1].strip().strip("'\"")
            continue
        if key and current == indent and key.group("key") == "permissions" and not STEP_ITEM.match(line):
            value = line.split(":", 1)[1].strip().strip("'\"")
            if value == "write-all":
                return {scope: "write" for scope in ATTESTATION_PERMISSIONS}
            inside = value == ""
    return granted


def find_release_attestation_violations(label: str, text: str) -> list[str]:
    """A job that publishes release assets attests them first, with the two permissions at job level only."""
    failures: list[str] = []
    lines = [(number, _without_comment(line)) for number, line in enumerate(text.splitlines(), start=1)]
    top_level = _permissions([(n, line) for n, line in lines if line.strip()], 0)
    for scope in ATTESTATION_PERMISSIONS:
        if top_level.get(scope) == "write":
            failures.append(
                f"{label}: '{scope}: write' granted to the whole workflow -- grant it to the publishing job only."
            )
    for job, job_line, body in _jobs(text):
        steps = _steps(body)
        publishing = [line for line, step in steps
                      if _step_runs(step) and any(RELEASE_ASSET_PUBLICATION.search(content) for content in step)]
        if not publishing:
            continue
        if not any(_step_uses(step, ATTESTATION) for line, step in steps if line < publishing[0]):
            failures.append(
                f"{label}:{job_line}: job '{job}' publishes release assets without attesting their provenance "
                f"first ({ATTESTATION})."
            )
        granted = _permissions(body, _content_indent(body[0][1]) if body else 0)
        for scope in ATTESTATION_PERMISSIONS:
            if granted.get(scope) != "write":
                failures.append(
                    f"{label}:{job_line}: job '{job}' publishes release assets without '{scope}: write' in its own "
                    f"permissions; the provenance attestation needs it."
                )
    return failures


def find_missing_documented_scripts(root: Path) -> list[str]:
    """Script paths named by the supply-chain documentation that are not files of the repository."""
    document = root / SUPPLY_CHAIN_DOC
    if not document.is_file():
        return []
    failures: list[str] = []
    for number, line in enumerate(document.read_text(encoding="utf-8").splitlines(), start=1):
        for match in DOCUMENTED_SCRIPT.finditer(line):
            if not (root / match.group("path").replace("\\", "/")).is_file():
                failures.append(
                    f"{SUPPLY_CHAIN_DOC}:{number}: names {match.group(0)}, which is not a file of the repository."
                )
    return failures


def find_stale_docker_login_entries(kept: set[tuple[str, str]]) -> list[str]:
    """Entries of DOCKER_LOGIN_KEPT that no longer name a job logging in to Docker Hub (missing workflow included)."""
    return [
        f"{WORKFLOWS}/{workflow}: job '{job}' is listed in DOCKER_LOGIN_KEPT but no longer logs in to Docker Hub "
        f"-- remove the entry."
        for workflow, job in sorted(DOCKER_LOGIN_KEPT) if (workflow, job) not in kept
    ]


def _trigger_lines(text: str) -> list[str]:
    """The lines of the value of `on:`: what follows the key, then the lines below it, a list without indentation
    included."""
    found: list[str] = []
    inside = False
    for line in map(_without_comment, text.splitlines()):
        if _content_indent(line) == 0 and not STEP_ITEM.match(line) and line.strip():
            key = re.match(r"^[\"']?on[\"']?:\s*(?P<inline>.*)$", line)
            inside = key is not None
            line = key.group("inline") if key else ""
        if inside and line.strip():
            found.append(line)
    return found


def triggers_on_pull_request(text: str) -> bool:
    """Whether the `on:` of a workflow lists `pull_request` (or `pull_request_target`): as its value, as a key whatever
    its own value, as an item of a list, or anywhere in a flow collection. `pull_request_review` is another event."""
    lines = _trigger_lines(text)
    if lines and lines[0].lstrip().startswith(("{", "[")):
        return any(PULL_REQUEST_INLINE.search(line) for line in lines)
    return any(PULL_REQUEST_KEY.match(line) for line in lines)


def _shared_env_violations(lines: list[tuple[int, str]], key_indent: int) -> list[tuple[int, str]]:
    """(line number, reason) of the refused lines of the `env:` of a job or of a workflow, written at `key_indent` among
    `lines`. Reading stops at the first line that is not a simple entry: what follows it cannot be attributed."""
    found: list[tuple[int, str]] = []
    inside = False
    entry_indent: int | None = None
    for number, line in lines:
        indent = _content_indent(line)
        if inside and indent > key_indent:
            entry_indent = indent if entry_indent is None else entry_indent
            entry = SHARED_ENV_ENTRY.match(line)
            if entry is None or indent != entry_indent:
                return [*found, (number, UNREADABLE_SHARED_ENV)]
            name = entry.group("name")
            expression = (entry.group("value") or "").partition("${{")[2]
            refused = [reference for reference in SECRETS_CONTEXT.findall(expression)
                       if name not in JOB_ENV_SECRET_ALLOWED or reference != f"secrets.{name}"]
            if refused:
                found.append((number, f"references {', '.join(refused)} ({name})"))
            continue
        inside = False
        key = MAPPING_KEY.match(line)
        if key and indent == key_indent and key.group("key") == "env" and not STEP_ITEM.match(line):
            inline = line.split(":", 1)[1].strip()
            if inline not in ("", "{}"):
                return [*found, (number, UNREADABLE_SHARED_ENV)]
            inside, entry_indent = True, None
    return found


def _blocks(lines: list[tuple[int, str]]) -> list[tuple[int, str, str, list[tuple[int, str]]]]:
    """(line number, key, inline value, lines below it) of each key of a block mapping; the key is empty when its line is
    not a plain key."""
    blocks: list[tuple[int, str, str, list[tuple[int, str]]]] = []
    for number, line in lines:
        if blocks and _content_indent(line) > _content_indent(lines[0][1]):
            blocks[-1][3].append((number, line))
            continue
        key = PLAIN_KEY.match(line)
        blocks.append((number, key.group("key") if key else "", key.group("value") or "" if key else "", []))
    return blocks


def _container_violations(level: str, lines: list[tuple[int, str]]) -> list[tuple[int, str, str]]:
    """(line number, place, reason) of the refused lines of a container, given the lines of its block. GitHub gives the
    `secrets` context to its `env:` and to its `credentials:` only."""
    if not lines:
        return []
    found = [(number, f"{level} env:", reason)
             for number, reason in _shared_env_violations(lines, _content_indent(lines[0][1]))]
    for number, key, value, below in _blocks(lines):
        if not key or key == "credentials" and value:
            found.append((number, f"{level}:", UNREADABLE_CONTAINER))
        elif key == "credentials":
            unreadable = [line_number for line_number, line in below
                          if not SHARED_ENV_ENTRY.match(line) or _content_indent(line) != _content_indent(below[0][1])]
            found.extend((line_number, f"{level} credentials:", UNREADABLE_CONTAINER) for line_number in unreadable[:1])
    return found


def _job_container_violations(body: list[tuple[int, str]]) -> list[tuple[int, str, str]]:
    """The refused lines of the `container:` and of the `services:` of a job, as _container_violations gives them."""
    found: list[tuple[int, str, str]] = []
    for number, key, value, below in _blocks(body):
        if key == "container":
            if value and (below or "${{" in value or not SHARED_ENV_ENTRY.match(f"container: {value}")):
                found.append((number, "container:", UNREADABLE_CONTAINER))
            else:
                found.extend(_container_violations("container", below))
        elif key == "services":
            if value and (below or value != "{}"):
                found.append((number, "services:", UNREADABLE_CONTAINER))
                continue
            for service_number, service, inline, service_lines in _blocks(below):
                if not service or inline:
                    found.append((service_number, "services:", UNREADABLE_CONTAINER))
                else:
                    found.extend(_container_violations(f"service '{service}'", service_lines))
    return found


def _step_name(step: list[str], step_line: int) -> str:
    named = next((match.group("name").strip("'\"") for line in step if (match := STEP_NAME.match(line))), "")
    return named or f"at line {step_line}"


def _raw_step(lines: list[str], step_line: int) -> list[str]:
    """The lines of a step as the workflow writes them, comments included, its dash replaced by a space: a ` #` inside
    quotes or a block scalar is content, which the lines read through _without_comment have lost."""
    first = lines[step_line - 1]
    return [first.replace("-", " ", 1), *takewhile(
        lambda line: not line.strip() or line.strip().startswith("#") or _content_indent(line) > _content_indent(first),
        lines[step_line:])]


def _raw_entries(lines: list[str]) -> list[tuple[str, str]]:
    """(name, raw value, continuation lines included) of each entry of a block mapping. The name is empty, and the value
    is the whole text, for a line at the level of the entries that is not one."""
    entries: list[tuple[str, str]] = []
    level: int | None = None
    for line in lines:
        content = line.strip()
        if content and not content.startswith("#") and level is None:
            level = _content_indent(line)
        if level is None:
            continue
        if not content or content[0] in "#}]-" and entries or _content_indent(line) > level:
            entries[-1] = (entries[-1][0], f"{entries[-1][1]}\n{line}")
            continue
        entry = STEP_INPUT.match(line)
        entries.append((entry.group("name"), entry.group("value") or "") if entry else ("", line))
    return entries


def _value_secrets(name: str, value: str) -> list[str]:
    """The references to the `secrets` context in the expressions of a raw value, or UNREADABLE_VALUE when the value may
    hide one. Between quotes, or in a flow collection, a quote does not delimit the literals of an expression alone:
    all the text from the first expression to the last one is read."""
    text = value.strip()
    while text.startswith("#"):
        text = text.partition("\n")[2].strip()
    if text.startswith(("*", "&", "!", "<<")):
        return [UNREADABLE_VALUE]
    if not name or text.startswith(("\"", "'", "{", "[")):
        if CHARACTER_ESCAPE.search(text) or not text.startswith(("\"", "'")) and FLOW_ALIAS.search(text):
            return [UNREADABLE_VALUE]
        start, end = text.find("${{"), text.rfind("}}")
        expressions = "" if start < 0 else text[start:end] if end > start else text[start:]
    else:
        expressions = "\n".join(EXPRESSION.findall(text))
    return SECRETS_CONTEXT.findall(expressions)


def _step_secrets(lines: list[str], step_line: int) -> list[str]:
    """The references of the secrets a step of a workflow (its raw lines) receives, through any of its keys. The `with:`
    of docker/login-action is left aside: the Docker Hub logout rule governs its token."""
    keys = _raw_entries(_raw_step(lines, step_line))
    login = any(name == "uses" and (action := USES.search(f"uses: {value}")) is not None
                and action.group("target") == DOCKER_LOGIN for name, value in keys)
    found: list[str] = []
    for name, value in keys:
        if name == "with" and login:
            continue
        inline, _newline, below = value.partition("\n")
        if name in ("env", "with") and not _without_comment(inline).strip():
            for entry, entry_value in _raw_entries(below.split("\n")):
                found += _value_secrets(entry, entry_value)
        else:
            found += _value_secrets(name, value)
    return found


def _receives(references: list[str], secret: str) -> bool:
    """Whether the references of a step may give it a secret: by its name, whatever its case, or by a reference that does
    not name what it reads."""
    names = [SECRET_NAME.fullmatch(reference) for reference in references]
    return any(name is None or (name.group("dotted") or name.group("quoted")).upper() == secret for name in names)


def _runs_repository_code(step: list[str]) -> bool:
    """Whether a step runs code of the repository: the Maven wrapper or a script of scripts/ in its `run:`, or an
    action of the repository itself (`uses: ./...`)."""
    return (any(REPOSITORY_CODE.search(line) for line in _run_script(step))
            or any(LOCAL_ACTION.match(line) for line in step))


def find_secret_violations(label: str, text: str) -> list[str]:
    """Failures of one workflow, which only a workflow started by a pull request is subject to.

    * the `env:` of the workflow or of a job references no secret but those of JOB_ENV_SECRET_ALLOWED, each under the
      variable of its name, and holds simple entries only;
    * the `env:` of the container and of the services of a job follows the same rule, and both are written in a form this
      gate reads;
    * a job one of whose steps receives a secret (`env:`, script, or `with:` of an action other than docker/login-action)
      runs no repository code (the Maven wrapper, a script of scripts/, a local action) in any of its steps.
    """
    if not triggers_on_pull_request(text):
        return []
    failures: list[str] = []
    lines = text.splitlines()
    top_level = [(number, _without_comment(line)) for number, line in enumerate(lines, start=1)]
    top_level = [(number, line) for number, line in top_level if line.strip()]
    allowed = ", ".join(f"secrets.{name}" for name in sorted(JOB_ENV_SECRET_ALLOWED))

    def check_shared_env(level: str, lines: list[tuple[int, str]], key_indent: int) -> None:
        for number, reason in _shared_env_violations(lines, key_indent):
            failures.append(
                f"{label}:{number}: {level} env: {reason} -- every step of the {level} receives this env, the code of "
                f"the pull request included; give a secret to the one step that needs it (only "
                f"{allowed} may stay here, under its own name: an identifier, not a token).")

    check_shared_env("workflow", top_level, 0)
    for job, _job_line, body in _jobs(text):
        if body:
            check_shared_env("job", body, _content_indent(body[0][1]))
        failures.extend(
            f"{label}:{number}: {place} {reason} -- job '{job}': its steps can read this env, the code of the pull "
            f"request included; give a secret to the one step that needs it (only {allowed} may stay here, under its own "
            f"name: an identifier, not a token)." for number, place, reason in _job_container_violations(body))
        secret_steps: list[tuple[int, str, str]] = []
        code_steps: list[tuple[int, str]] = []
        for step_line, step in _steps(body):
            secrets = _step_secrets(lines, step_line)
            if secrets:
                secret_steps.append((step_line, _step_name(step, step_line), secrets[0]))
            if _runs_repository_code(step):
                code_steps.append((step_line, _step_name(step, step_line)))
        if secret_steps and code_steps:
            secret_line, secret_step, reference = secret_steps[0]
            code_line, code_step = code_steps[0]
            failures.append(
                f"{label}:{secret_line}: job '{job}' step '{secret_step}' receives {reference} while step "
                f"'{code_step}' (line {code_line}) of the same job runs repository code (the Maven wrapper, a script "
                f"of scripts/ or a local action), which comes from the pull request and shares the runner with the "
                f"secret -- run that code in a job that receives no secret and hand its output over as an artifact.")
    return failures


def find_scanner_configuration_violations(label: str, text: str) -> list[str]:
    """Failures of one workflow started by a pull request whose jobs hand SONAR_TOKEN to a step.

    The analysis step is the first step that receives the token and calls an action (else the last step that receives
    it). A `run:` step before it refuses a sonar-project.properties of the tree, and the analysis step writes the host,
    the organization and the project as literal values (no expression).
    """
    if not triggers_on_pull_request(text):
        return []
    failures: list[str] = []
    lines = text.splitlines()
    for job, job_line, body in _jobs(text):
        steps = _steps(body)
        given = [index for index, (line, _step) in enumerate(steps)
                 if _receives(_step_secrets(lines, line), SONAR_TOKEN_SECRET)]
        if not given:
            continue
        index = next((i for i in given if any((match := USES.search(line)) is not None
                                              and not match.group("target").startswith("./") for line in steps[i][1])),
                     given[-1])
        line, step = steps[index]
        name = _step_name(step, line)
        if not any(_step_runs(before) and any(SCANNER_CONFIGURATION in content for content in _run_script(before))
                   for _before_line, before in steps[:index]):
            failures.append(
                f"{label}:{job_line}: job '{job}' gives SONAR_TOKEN to step '{name}' with no step before it that "
                f"refuses a {SCANNER_CONFIGURATION} of the checked-out tree -- the scanner would read the configuration "
                f"the pull request brings (host, proxy) along with the token.")
        missing = []
        for parameter in SCANNER_PARAMETERS:
            value = next((match.group(1) for content in step
                          if (match := re.search(rf"-D{re.escape(parameter)}=(\S+)", content))), None)
            if value is None or "$" in value:
                missing.append(parameter)
        if missing:
            failures.append(
                f"{label}:{line}: job '{job}' step '{name}' does not write {', '.join(missing)} as a literal value of "
                f"the workflow -- the parameters that go with the token are fixed here, never read from the pull "
                f"request or an expression.")
    return failures


# Jobs that write the Maven cache besides `verify` of pr-ci.yml: {(workflow file, job id): reason}. An entry that no
# longer names a job writing it is refused.
MAVEN_CACHE_WRITERS = {
    ("release-windows.yml", "build"):
        "The release runs on a commit of main, where Verify saves the entry under the same immutable key: the release "
        "writes only when that entry is missing. Its workflow does not check the Verify run, and a change to it is only "
        "proven by publishing.",
}

SETUP_JAVA = "actions/setup-java"
CACHE_SAVING_ACTIONS = ("actions/cache", "actions/cache/save")
MAVEN_CACHE_VERIFY_JOB = ("pr-ci.yml", "verify")
READ_ONLY_OUTSIDE_MAIN = "${{ github.ref != 'refs/heads/main' }}"
CACHE_INPUTS = ("cache", "cache-read-only")
# Values of `cache` that leave the Maven cache alone.
OTHER_JAVA_CACHES = frozenset({"", "gradle", "sbt"})
STEP_INPUT = re.compile(r"^\s*[\"']?(?P<name>[A-Za-z0-9_-]+)[\"']?\s*:(?:\s+(?P<value>.*?))?\s*$")


def _step_lines(step: list[str]) -> list[str]:
    """The lines of a step, its dash replaced by a space so that its first key is aligned with the others."""
    return [line for line in (step[0].replace("-", " ", 1), *step[1:]) if line.strip()]


def _read_inputs(block: list[str]) -> dict[str, str] | None:
    """{input name in lower case, as GitHub compares it: value without its quotes}; None when a line is not an entry, or
    when the value of a cache input goes on below its line."""
    inputs: dict[str, str] = {}
    name = ""
    for line in block:
        if _content_indent(line) > _content_indent(block[0]):
            if name in CACHE_INPUTS:
                return None
            continue
        entry = STEP_INPUT.match(line)
        if entry is None:
            return None
        name, value = entry.group("name").lower(), entry.group("value") or ""
        quoted = len(value) > 1 and value[0] == value[-1] and value[0] in "'\""
        inputs[name] = value[1:-1] if quoted else value
    return inputs


def _step_inputs(step: list[str]) -> dict[str, str] | None:
    """The inputs of the `with:` block of a step; None when they cannot be read."""
    lines = _step_lines(step)
    for index, line in enumerate(lines):
        entry = STEP_INPUT.match(line)
        if entry and entry.group("name") == "with" and _content_indent(line) == _content_indent(lines[0]):
            below = takewhile(lambda other: _content_indent(other) > _content_indent(lines[0]), lines[index + 1:])
            return None if entry.group("value") else _read_inputs(list(below))
    return {}


def _java_cache_problem(inputs: dict[str, str] | None, writes_on_main: bool, writer: bool) -> str | None:
    """What a setup-java step must change about its Maven cache, or None: `writes_on_main` for the job Verify,
    `writer` for a job of MAVEN_CACHE_WRITERS."""
    cache = None if inputs is None else inputs.get("cache", "")
    if cache in OTHER_JAVA_CACHES:
        return None
    if inputs is None or cache != "maven":
        return ("has a cache this gate cannot read -- write 'cache: maven' and 'cache-read-only: true' as literal entries "
                "of a with: block.")
    read_only = inputs.get("cache-read-only", "")
    if writes_on_main:
        return None if read_only == READ_ONLY_OUTSIDE_MAIN else (
            f"must write the Maven cache on main only -- write 'cache-read-only: {READ_ONLY_OUTSIDE_MAIN}'.")
    return None if writer or read_only == "true" else (
        "may write the Maven cache, whose entries are immutable -- write 'cache-read-only: true': only Verify of "
        "pr-ci.yml writes it, on main.")


def _writes_maven_cache(inputs: dict[str, str] | None) -> bool:
    return inputs is not None and inputs.get("cache") == "maven" and inputs.get("cache-read-only") != "true"


def _step_actions(step: list[str]) -> set[str]:
    """The external actions a step names, in lower case, as GitHub compares them."""
    return {match.group("target").lower() for line in step if (match := USES.search(line))}


def find_maven_cache_violations(label: str, text: str) -> tuple[list[str], set[str]]:
    """(failures, ids of the jobs of MAVEN_CACHE_WRITERS that write the Maven cache) for the jobs of one workflow."""
    workflow = label.rsplit("/", 1)[-1]
    refused = CACHE_SAVING_ACTIONS if triggers_on_pull_request(text) else ()
    failures: list[str] = []
    writers: set[str] = set()
    for job, _job_line, body in _jobs(text):
        writer = (workflow, job) in MAVEN_CACHE_WRITERS
        for step_line, step in _steps(body):
            actions = _step_actions(step)
            failures.extend(
                f"{label}:{step_line}: {action} in job '{job}' saves a cache entry in a workflow started by a pull "
                f"request -- use actions/cache/restore, which only reads."
                for action in refused if action in actions)
            if SETUP_JAVA not in actions:
                continue
            inputs = _step_inputs(step)
            problem = _java_cache_problem(inputs, (workflow, job) == MAVEN_CACHE_VERIFY_JOB, writer)
            if problem:
                failures.append(f"{label}:{step_line}: {SETUP_JAVA} in job '{job}' {problem}")
            if writer and _writes_maven_cache(inputs):
                writers.add(job)
    return failures, writers


def find_stale_maven_cache_writers(writers: set[tuple[str, str]]) -> list[str]:
    """Entries of MAVEN_CACHE_WRITERS that no longer name a job writing the Maven cache (missing workflow included)."""
    return [
        f"{WORKFLOWS}/{workflow}: job '{job}' is listed in MAVEN_CACHE_WRITERS but no longer writes the Maven cache "
        f"-- remove the entry."
        for workflow, job in sorted(MAVEN_CACHE_WRITERS) if (workflow, job) not in writers
    ]


PR_WORKFLOW = f"{WORKFLOWS}/pr-ci.yml"
SONAR_REVIEW_HEADING = re.compile(r"^##[ \t]+Jeton SonarCloud\b.*$", re.MULTILINE)
SECTION_END = re.compile(r"^##?[ \t]", re.MULTILINE)
# The reviewed release of an action, as the page writes it: "`v1.2.3`, commit `<sha>`".
REVIEWED_ACTION = re.compile(r"`(?P<version>v\d[\w.-]*)`,\s+commit\s+`(?P<commit>[0-9a-fA-F]{40})`")
VERSION_COMMENT = re.compile(r"\s#\s*(?P<version>v\d[\w.-]*)(?=\s|$)")


class TokenAction(NamedTuple):
    """An external action that receives SONAR_TOKEN; `version` is empty when the workflow writes none beside it."""
    line: int
    target: str
    commit: str
    version: str


def _external_action(lines: list[str], step_line: int, step: list[str]) -> TokenAction | None:
    """The external action a step calls, with the version comment that `lines`, the raw workflow, holds beside it."""
    if not any(USES.search(line) for line in step):
        return None
    # The lines of a step carry no comment: its `uses:` is the first one of the raw text from the start of the step.
    for number, line in enumerate(lines[step_line - 1:], start=step_line):
        match = USES.search(_without_comment(line))
        if match:
            if match.group("target").startswith("./"):
                return None
            version = VERSION_COMMENT.search(line)
            return TokenAction(number, match.group("target"), match.group("ref").lower(),
                               version.group("version") if version else "")
    return None


def sonar_token_actions(text: str) -> list[TokenAction]:
    """The external actions of a workflow that receive SONAR_TOKEN through the `env:` or the `with:` of their step."""
    lines = text.splitlines()
    return [action for _job, _job_line, body in _jobs(text) for step_line, step in _steps(body)
            if _receives(_step_secrets(lines, step_line), SONAR_TOKEN_SECRET)
            and (action := _external_action(lines, step_line, step)) is not None]


def _sonar_review_section(page: str) -> str | None:
    """The text under the heading "Jeton SonarCloud" of the supply-chain page, or None without that heading."""
    heading = SONAR_REVIEW_HEADING.search(page)
    if heading is None:
        return None
    end = SECTION_END.search(page, heading.end())
    return page[heading.end():end.start() if end else len(page)]


def _read_or_empty(path: Path) -> str:
    return path.read_text(encoding="utf-8") if path.is_file() else ""


def _releases(pairs: set[tuple[str, str]]) -> str:
    return ", ".join(f"{version} {commit}" for version, commit in sorted(pairs))


def find_sonar_review_violations(root: Path) -> list[str]:
    """The written review names the version and the commit of the actions that receive SONAR_TOKEN, and no other."""
    actions = sonar_token_actions(_read_or_empty(root / PR_WORKFLOW))
    if not actions:
        return [f"{PR_WORKFLOW}: no external action receives SONAR_TOKEN in the env: or with: of its step -- the review "
                f"written in {SUPPLY_CHAIN_DOC} cannot be checked."]
    unversioned = [f"{PR_WORKFLOW}:{action.line}: {action.target}@{action.commit} receives SONAR_TOKEN without a version "
                   f"comment (# vX.Y.Z) beside its commit -- {SUPPLY_CHAIN_DOC} reviews a version."
                   for action in actions if not action.version]
    if unversioned:
        return unversioned
    section = _sonar_review_section(_read_or_empty(root / SUPPLY_CHAIN_DOC))
    if section is None:
        return [f"{SUPPLY_CHAIN_DOC}: section 'Jeton SonarCloud' not found -- it holds the review of the action that "
                f"receives SONAR_TOKEN in {PR_WORKFLOW}."]
    pinned = {(action.version, action.commit) for action in actions}
    reviewed = {(match.group("version"), match.group("commit").lower()) for match in REVIEWED_ACTION.finditer(section)}
    if reviewed == pinned:
        return []
    names = ", ".join(sorted({action.target for action in actions}))
    return [f"{PR_WORKFLOW}:{actions[0].line}: {names} receives SONAR_TOKEN and is pinned to {_releases(pinned)}, while "
            f"the section 'Jeton SonarCloud' of {SUPPLY_CHAIN_DOC} reviews "
            f"{_releases(reviewed) or 'nothing: no reviewed version (`vX.Y.Z`, commit `<sha>`)'} -- read the release, its "
            f"advisories and its action.yml, then write the review of the pinned version."]


def _has_unsafe_interpolation(text: str) -> bool:
    matches = list(GHA_EXPRESSION.finditer(text))
    if not matches:
        return False
    return any(not SAFE_RUN_EXPRESSIONS.match(match.group("inner")) for match in matches)


def find_run_block_violations(label: str, text: str) -> list[str]:
    """Flag any `${{ ... }}` interpolated directly inside a run: shell block.

    Untrusted/external GitHub Actions values (workflow inputs, PR/ref/tag metadata, step
    outputs derived from them) must cross into the shell only through `env:`, never through
    direct expression interpolation into the script text -- interpolation happens before the
    shell parses the command, so a value containing a quote or shell metacharacter could break
    out of its surrounding literal. Whole-line comments are ignored to avoid flagging prose that
    merely mentions the `${{ }}` syntax (e.g. this file's own workflow-hardening comments).
    """
    failures: list[str] = []
    lines = text.splitlines()
    index = 0
    in_block = False
    block_content_indent: int | None = None
    while index < len(lines):
        line = lines[index]
        line_number = index + 1
        if in_block:
            if line.strip() == "":
                index += 1
                continue
            indent = len(line) - len(line.lstrip(" \t"))
            if block_content_indent is None:
                block_content_indent = indent
            elif indent < block_content_indent:
                in_block = False
                continue  # reprocess this line outside the block
            stripped = line.strip()
            if not stripped.startswith("#") and _has_unsafe_interpolation(line):
                failures.append(
                    f"{label}:{line_number}: "
                    f"'${{{{ ... }}}}' interpolated directly inside a run: block -- route it "
                    f"through env: instead: {stripped}"
                )
            index += 1
            continue

        match = RUN_KEY.match(line)
        if match:
            rest = match.group("rest").strip()
            if rest == "" or BLOCK_SCALAR.match(rest):
                in_block = True
                block_content_indent = None
                index += 1
                continue
            if not rest.startswith("#") and _has_unsafe_interpolation(rest):
                failures.append(
                    f"{label}:{line_number}: "
                    f"'${{{{ ... }}}}' interpolated directly inside a run: block -- route it "
                    f"through env: instead: {rest}"
                )
        index += 1
    return failures


def find_inno_setup_provenance_violations(label: str, text: str) -> list[str]:
    """A workflow that installs a pinned Inno Setup must also prove it uses exactly that binary.

    A textual `--version=X.Y.Z` pin on `choco install innosetup` does not, by itself, guarantee
    the compiler that later runs ISCC.exe is the one just installed: a stray pre-existing
    ISCC.exe reachable via PATH/chocolatey shim/another Inno Setup major version could still be
    picked up first. This check requires that any workflow installing Inno Setup via choco also
    (a) exports a resolved ISCC_PATH via GITHUB_ENV in the same step, rather than searching PATH
    or multiple install locations there, and (b) forwards that resolved path to the build script
    via -IsccPath.
    """
    failures: list[str] = []
    lines = text.splitlines()
    if not any("choco install innosetup" in line.lower() for line in lines):
        return failures

    install_block_lines: list[tuple[int, str]] = []
    in_install_step = False
    step_indent: int | None = None
    for index, line in enumerate(lines):
        stripped = line.strip()
        if stripped.lower().startswith("- name:") and "inno setup" in stripped.lower():
            in_install_step = True
            step_indent = len(line) - len(line.lstrip(" \t"))
            continue
        if in_install_step:
            indent = len(line) - len(line.lstrip(" \t"))
            if stripped and stripped.startswith("- ") and indent <= (step_indent or 0):
                in_install_step = False
                continue
            install_block_lines.append((index + 1, line))

    block_text = "\n".join(content for _, content in install_block_lines)
    if not block_text:
        # choco install innosetup exists but not inside a recognizably-named step: fail closed,
        # the invariant cannot be verified.
        failures.append(
            f"{label}: 'choco install innosetup' found outside an "
            f"identifiable Inno Setup install step (expected a step name containing "
            f"'Inno Setup'); cannot verify compiler provenance."
        )
        return failures

    for marker in ISCC_AMBIGUOUS_SEARCH_MARKERS:
        if marker in block_text:
            failures.append(
                f"{label}: Inno Setup install step still searches for "
                f"ISCC.exe ambiguously ('{marker}') instead of using the deterministic path the "
                f"choco package just installed."
            )

    if not ISCC_ENV_EXPORT.search(block_text):
        failures.append(
            f"{label}: Inno Setup install step does not export a resolved "
            f"ISCC_PATH via $env:GITHUB_ENV; downstream steps cannot prove which compiler they use."
        )

    if "-IsccPath" not in text:
        failures.append(
            f"{label}: workflow installs Inno Setup but no step forwards "
            f"-IsccPath to a release/installer build script; the resolved compiler is never "
            f"actually enforced downstream."
        )

    return failures


SETUP_BUILDING_INVOCATION = re.compile(
    r"scripts[\\/]release[\\/](?P<script>publish-windows-release\.ps1|build-local-windows-candidate\.ps1)")


def find_iscc_propagation_violations(label: str, text: str) -> list[str]:
    """Every setup-building invocation in an Inno-installing workflow must carry the qualified compiler.

    build-windows-installer.ps1 only honours a pinned compiler when it is actually told about one;
    with neither -IsccPath nor -RequiredIsccVersion it falls back to searching PATH and the Inno
    Setup install locations. A release/qualification workflow that installs a pinned Inno Setup and
    then omits those arguments on any build-capable call therefore silently reintroduces the
    ambiguity for that build -- which is exactly how the smoke setup once ended up compiled by the
    Chocolatey shim while the production setup used the qualified binary.

    Invocations passing -PublishOnly are exempt: that mode uploads already-built, already-verified
    artifacts and compiles nothing.
    """
    failures: list[str] = []
    if not any("choco install innosetup" in line.lower() for line in text.splitlines()):
        return failures

    for line_number, line in enumerate(text.splitlines(), start=1):
        match = SETUP_BUILDING_INVOCATION.search(line)
        if not match:
            continue
        if "-PublishOnly" in line:
            continue
        missing = [flag for flag in ("-IsccPath", "-RequiredIsccVersion") if flag not in line]
        if missing:
            failures.append(
                f"{label}:{line_number}: {match.group('script')} can compile a "
                f"setup here but the invocation does not pass {', '.join(missing)}; the build would "
                f"fall back to ambiguous ISCC.exe resolution."
            )
    return failures


def find_windows_qualification_coverage_violations(root: Path) -> list[str]:
    """windows-installer.yml must re-qualify Windows when the files defining release compilation change.

    The Windows qualification workflow is what actually proves the candidate builds, installs,
    handshakes over MCP and uninstalls. If the real publication workflow (or the supply-chain gate
    that constrains it) can be edited without triggering it, that proof silently stops covering the
    thing being changed.
    """
    failures: list[str] = []
    workflow = root / WORKFLOWS / "windows-installer.yml"
    label = relative(root, workflow)
    if not workflow.is_file():
        return [f"{label}: Windows qualification workflow not found"]

    trigger_paths = _trigger_path_filters(workflow.read_text(encoding="utf-8"))
    required_coverage = (
        ".github/workflows/release-windows.yml",
        "scripts/quality/check-workflow-pins.py",
    )
    for trigger in ("pull_request", "push"):
        if trigger not in trigger_paths:
            failures.append(
                f"{label}: no '{trigger}' paths filter found; cannot verify that "
                f"Windows qualification covers the release workflow."
            )
            continue
        for required in required_coverage:
            if required not in trigger_paths[trigger]:
                failures.append(
                    f"{label}: '{trigger}' paths filter does not include "
                    f"'{required}'; changing it would skip Windows qualification."
                )

    if "pull_request" in trigger_paths and "push" in trigger_paths:
        if trigger_paths["pull_request"] != trigger_paths["push"]:
            failures.append(
                f"{label}: pull_request and push paths filters differ; a change "
                f"qualified on a PR must be re-qualified on the branch it lands on."
            )
    return failures


def _trigger_path_filters(text: str) -> dict[str, list[str]]:
    """Extract {trigger: [path globs]} from a workflow's `on:` block without a YAML dependency."""
    filters: dict[str, list[str]] = {}
    lines = text.splitlines()
    in_on_block = False
    trigger: str | None = None
    paths_indent: int | None = None
    for raw in lines:
        stripped = raw.strip()
        if not stripped or stripped.startswith("#"):
            continue
        indent = len(raw) - len(raw.lstrip(" "))
        if indent == 0:
            in_on_block = stripped in ("on:", '"on":', "'on':")
            trigger = None
            paths_indent = None
            continue
        if not in_on_block:
            continue
        if paths_indent is not None:
            if indent > paths_indent and stripped.startswith("- "):
                filters[trigger].append(stripped[2:].strip().strip("'\""))
                continue
            paths_indent = None
        if indent == 2 and stripped.endswith(":"):
            trigger = stripped[:-1]
            continue
        if trigger is not None and stripped == "paths:":
            paths_indent = indent
            filters.setdefault(trigger, [])
    return filters


def check_build_windows_installer_script(root: Path) -> list[str]:
    """The installer build script must not let an explicit -IsccPath be second-guessed."""
    failures: list[str] = []
    script = root / "scripts" / "release" / "build-windows-installer.ps1"
    if not script.is_file():
        failures.append(f"{relative(root, script)}: script not found")
        return failures
    text = script.read_text(encoding="utf-8")
    if "$IsccPath" not in text:
        failures.append(
            f"{relative(root, script)}: does not accept an -IsccPath parameter; the release/CI "
            f"path cannot pin the compiler it uses."
        )
        return failures
    if not re.search(r"IsNullOrWhiteSpace\(\$IsccPath\)", text):
        failures.append(
            f"{relative(root, script)}: does not branch on whether -IsccPath was supplied; "
            f"an explicit release-qualified path could still be silently overridden by a search."
        )
    # The ambiguous multi-candidate search must only run when -IsccPath was NOT supplied. A
    # reasonable static proxy: the candidate-array search ($IsccCandidates) must textually appear
    # after an IsNullOrWhiteSpace($IsccPath) guard, i.e. inside its negative branch.
    guard_match = re.search(r"IsNullOrWhiteSpace\(\$IsccPath\)", text)
    candidates_match = re.search(r"\$IsccCandidates\s*=", text)
    if guard_match and candidates_match and candidates_match.start() < guard_match.start():
        failures.append(
            f"{relative(root, script)}: ambiguous ISCC candidate search appears before the "
            f"-IsccPath guard; an explicit release-qualified path could be shadowed."
        )

    # Package metadata proves what was installed, not what executed. The build must assert the
    # engine version reported by the compiler it actually ran.
    if "Assert-IsccEngineVersion" not in text:
        failures.append(
            f"{relative(root, script)}: does not assert the engine version reported by the "
            f"compiler it executes; installed-package metadata alone cannot prove which binary "
            f"produced the setup."
        )
    if not re.search(r"IsNullOrWhiteSpace\(\$IsccPath\)\s*-ne\s*\[string\]::IsNullOrWhiteSpace\(\$RequiredIsccVersion\)", text):
        failures.append(
            f"{relative(root, script)}: does not reject a half-qualified invocation; -IsccPath and "
            f"-RequiredIsccVersion must be required together so neither the binary nor its version "
            f"can go unproven."
        )

    helper = root / "scripts" / "release" / "iscc-provenance.ps1"
    tests = root / "scripts" / "release" / "test-iscc-provenance.ps1"
    for required in (helper, tests):
        if not required.is_file():
            failures.append(f"{relative(root, required)}: required Inno Setup provenance file not found")
    return failures


def find_pin_violations(label: str, text: str) -> tuple[list[str], int]:
    """(failures, number of external `uses:` read): actions pinned by commit SHA, Inno Setup by version."""
    failures: list[str] = []
    checked = 0
    for line_number, line in enumerate(text.splitlines(), start=1):
        match = USES.search(line)
        if match:
            target = match.group("target")
            ref = match.group("ref")
            if not target.startswith("./"):
                checked += 1
                if not SHA.fullmatch(ref):
                    failures.append(f"{label}:{line_number}: mutable uses ref {target}@{ref}")
        if "choco install innosetup" in line.lower() and f"--version={INNO_VERSION}" not in line and "$env:INNO_SETUP_VERSION" not in line:
            failures.append(f"{label}:{line_number}: Inno Setup must be pinned to {INNO_VERSION}")
        if "choco install innosetup" in line.lower() and "$env:INNO_SETUP_VERSION" in line:
            if not re.search(rf"INNO_SETUP_VERSION:\s*['\"]?{re.escape(INNO_VERSION)}\b", text):
                failures.append(
                    f"{label}:{line_number}: 'choco install innosetup' "
                    f"reads $env:INNO_SETUP_VERSION but no env: INNO_SETUP_VERSION: '{INNO_VERSION}' "
                    f"pin was found in this workflow."
                )
    return failures, checked


def check(root: Path) -> tuple[list[str], int, int]:
    """(failures, number of external `uses:` read, number of `runs-on` read) for the workflows of `root`."""
    failures: list[str] = []
    checked = 0
    runners = 0
    kept_logins: set[tuple[str, str]] = set()
    cache_writers: set[tuple[str, str]] = set()
    workflows = root / WORKFLOWS
    for workflow in sorted(workflows.glob("*.y*ml")) if workflows.is_dir() else []:
        label = relative(root, workflow)
        text = workflow.read_text(encoding="utf-8")
        failures.extend(find_unreadable_structure_violations(label, text))
        pin_failures, pin_checked = find_pin_violations(label, text)
        failures.extend(pin_failures)
        checked += pin_checked
        failures.extend(find_run_block_violations(label, text))
        failures.extend(find_inno_setup_provenance_violations(label, text))
        failures.extend(find_iscc_propagation_violations(label, text))
        runner_failures, runner_count = find_floating_runner_violations(label, text)
        failures.extend(runner_failures)
        runners += runner_count
        job_failures, kept = find_job_hardening_violations(label, text)
        failures.extend(job_failures)
        kept_logins.update((workflow.name, job) for job in kept)
        failures.extend(find_release_attestation_violations(label, text))
        failures.extend(find_secret_violations(label, text))
        failures.extend(find_scanner_configuration_violations(label, text))
        cache_failures, writers = find_maven_cache_violations(label, text)
        failures.extend(cache_failures)
        cache_writers.update((workflow.name, job) for job in writers)
    failures.extend(find_stale_docker_login_entries(kept_logins))
    failures.extend(find_stale_maven_cache_writers(cache_writers))
    failures.extend(find_missing_documented_scripts(root))
    failures.extend(find_sonar_review_violations(root))
    failures.extend(find_windows_qualification_coverage_violations(root))
    failures.extend(check_build_windows_installer_script(root))
    return failures, checked, runners


def main(argv: list[str] | None = None) -> int:
    failures, checked, runners = check(gate_cli.parse_root(__doc__, DEFAULT_ROOT, argv))
    if failures:
        print("WORKFLOW SUPPLY-CHAIN PIN GATE FAILED", file=sys.stderr)
        for failure in failures:
            print(f" - {failure}", file=sys.stderr)
        return 1
    print(f"WORKFLOW SUPPLY-CHAIN PIN GATE SUCCESS (external uses={checked}, runs-on={runners}, Inno={INNO_VERSION})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
