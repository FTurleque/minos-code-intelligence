#!/usr/bin/env python3
"""Fail when the CI wiring that makes MINOS' controls binding has come undone (AUD-DEP-09, AUD-TST-07, AUD-DEP-03).

Rules, all anchored on the structure of the workflows and never on a sentence (docs/developer/milestone-artifacts.md):

1. Every status check listed in .github/required-checks.json resolves to exactly one job, in the workflow the list
   names, and that job can report on a pull request: its workflow starts on ``pull_request`` for every branch the
   ruleset protects, without ``paths:`` or ``paths-ignore:`` (a required check of a filtered workflow stays pending
   on every pull request outside the filter). A job-level ``if:`` is fine: a skipped job counts as passed.
   A target that cannot be found is a failure, never "nothing to verify".
2. Every gate self-test is run by a step of the ``invariants`` job of pr-ci.yml: each scripts/**/test_*.py (history
   excluded) and each script that declares ``--self-test`` (called with that option).
3. No workflow calls scripts/quality/verify-ruleset.py without ``--from-json``: reading a ruleset needs an
   administration token that a pull request must never receive.
4. Every npm lockfile shipped with the product (a ``*package-lock.json`` under a ``src/main/resources`` directory)
   is passed to the vulnerability scan of pr-ci.yml by a ``--lockfile=package-lock.json:<path>`` line of its
   ``scan-args``. The scanner recognises an npm lockfile by its file name, and the shipped ones are prefixed with
   the name of their tool: without that line they are not scanned. The list is computed from the tree, so a
   lockfile added later cannot be forgotten; an argument that names a file that does not exist is refused too.
5. A workflow that publishes a GitHub Release (``publish-windows-release.ps1`` without ``-ValidateOnly``, or
   ``gh release create``) calls ``intellij-plugin-release.yml`` from one of its jobs (AUD-DEP-07): a release created
   with the workflow token triggers no ``release:`` event, so nothing else would attach the plugin. That workflow
   starts on ``workflow_call`` and has no ``release:`` trigger, which would publish the plugin a second time.
6. A repository that builds with Maven (a root ``pom.xml``) scans the inventory Maven resolves: the ``verify`` job of
   pr-ci.yml writes it with ``makeAggregateBom`` as ``minos.cdx``, runs check-maven-inventory.py on it, passes it to
   an ``osv-scanner-action`` step by ``--lockfile=target/sbom/minos.cdx.json``, and declares no
   ``continue-on-error``. The scanner does not resolve the transitive dependencies of the reactor by itself.
7. Every gate (``scripts/**/check-*.py``, history excluded) has a self-test (AUD-TST-09): it declares ``--self-test``
   or has a ``test_<name>.py`` twin in its directory. The gates that have none yet are listed, each with its reason,
   in ``GATES_WITHOUT_SELF_TEST``: a closed list that only shrinks, where an entry whose script now has a self-test
   or no longer exists is a failure.

8. A job that reports a required check and declares ``needs:`` also declares a job-level ``if:`` that calls
   ``always()`` (``if: always()`` or ``if: ${{ always() }}``, alone or in a condition): without it, a job upstream that
   failed, was cancelled or was skipped leaves the check without a verdict, and the pull request waits for it forever
   (AUD-DEP-03). A required job without ``needs:`` is not concerned.

What this does not prove: that the ruleset configured on GitHub contains these checks (that is
scripts/quality/verify-ruleset.py, run by hand), nor that a step runs on every event, nor that the scanner
accepts the arguments, nor that a release really carries the plugin (that is the run of the job itself).

Self-test: scripts/quality/test_check_ci_wiring.py.
"""
from __future__ import annotations

import itertools
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - après l'ajout du dossier du script au chemin

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ".github/workflows"
MANIFEST = ".github/required-checks.json"
PR_CI = "pr-ci.yml"
INVARIANTS_JOB = "invariants"

TOP_LEVEL_KEY = re.compile(r"^[A-Za-z_\"'][^\s:]*\s*:")
JOB_HEADER = re.compile(r"^  ([\w-]+):\s*$")
JOB_FIELD = re.compile(r"^    (name|uses):\s*(.+?)\s*$")
JOB_NEEDS = re.compile(r"^    needs\s*:")
JOB_CONDITION = re.compile(r"^    if\s*:\s*(.*)$")
ALWAYS = re.compile(r"\balways\s*\(\s*\)")
EVENT_HEADER = re.compile(r"^  ([\w-]+):\s*(.*?)\s*$")
INLINE_LIST = re.compile(r"\[(.*)\]")
MATRIX_ENTRY = re.compile(r"^\s+([\w-]+):\s*\[(.*)\]\s*$")
MATRIX_REFERENCE = re.compile(r"\$\{\{\s*matrix\.([\w-]+)\s*\}\}")
SELF_TEST_OPTION = re.compile(r"""add_argument\(\s*["']--self-test["']""")
VERIFY_RULESET = "scripts/quality/verify-ruleset.py"
SHIPPED_RESOURCES = "/src/main/resources/"
NPM_LOCKFILE_SUFFIX = "package-lock.json"
# Build output, installed packages and the fixtures (analysed projects, excluded from the scan) ship nothing.
NOT_SHIPPED_DIRECTORIES = frozenset({".git", "target", "build", "node_modules", "fixtures", "__pycache__"})
SCAN_ARGUMENTS = re.compile(r"^(\s+)scan-args\s*:")
LOCKFILE_ARGUMENT = re.compile(r"^\s*--lockfile=package-lock\.json:(?:\./)?(\S+)\s*$")
PLUGIN_RELEASE = "intellij-plugin-release.yml"
VERIFY_JOB = "verify"
# What the verify job must hold for rule 6: what to look for, and what to say when it is not there.
MAVEN_INVENTORY_PARTS = (
    (re.compile(r":makeAggregateBom\b"), "a step that writes it with makeAggregateBom"),
    (re.compile(r"-DoutputName=minos\.cdx(?=\s|$)"), "the name -DoutputName=minos.cdx"),
    (re.compile(r"scripts/quality/check-maven-inventory\.py"), "the check scripts/quality/check-maven-inventory.py"),
    (re.compile(r"^\s*(?:-\s+)?uses:\s*google/osv-scanner-action/osv-scanner-action@"),
     "an osv-scanner-action step"),
    (re.compile(r"^\s*--lockfile=target/sbom/minos\.cdx\.json\s*$"),
     "the scan argument --lockfile=target/sbom/minos.cdx.json"),
)
# A step that creates the release: the publication script outside its validation-only mode, or the CLI itself.
RELEASE_PUBLICATION = re.compile(r"publish-windows-release\.ps1(?!.*-ValidateOnly)|\bgh\s+release\s+create\b")
_CLOSED_AUDIT_GATE = "remediation gate of a closed audit, to equip with a self-test or to retire (AUD-TST-09, D4)"
# Gates tolerated without a self-test (rule 7): a closed list that only shrinks, one reason per entry.
GATES_WITHOUT_SELF_TEST: dict[str, str] = {
    "scripts/release/check-supply-chain.py": "release gate without a self-test, to equip or to retire (AUD-TST-09, D4)",
    "scripts/remediation/check-audit-remediation-v2.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-minos-01.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-mnd.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-mne.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-p0-p2.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-post-mne.py": _CLOSED_AUDIT_GATE,
    "scripts/remediation/check-post228-hardening.py": _CLOSED_AUDIT_GATE,
}
PLUGIN_RELEASE_CALL = re.compile(rf"^    uses:\s*['\"]?\./{re.escape(WORKFLOWS)}/{re.escape(PLUGIN_RELEASE)}['\"]?\s*$")


def code_lines(text: str) -> list[tuple[int, str]]:
    """Numbered lines that are not blank and not comments; line endings normalised."""
    return [(number, raw.rstrip("\r")) for number, raw in enumerate(text.splitlines(), start=1)
            if raw.strip() and not raw.lstrip().startswith("#")]


def top_level_block(lines: list[tuple[int, str]], key: str) -> list[tuple[int, str]]:
    """The lines nested under the top-level ``key:`` (its own line included)."""
    block: list[tuple[int, str]] = []
    inside = False
    for number, line in lines:
        if re.match(rf"^{re.escape(key)}\s*:", line) or re.match(rf"^[\"']{re.escape(key)}[\"']\s*:", line):
            inside = True
            block.append((number, line))
            continue
        if inside:
            if TOP_LEVEL_KEY.match(line):
                break
            block.append((number, line))
    return block


def strip_quotes(value: str) -> str:
    value = value.strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "'\"":
        return value[1:-1]
    return value


def event_sections(block: list[tuple[int, str]]) -> dict[str, list[str]]:
    """The lines nested under each event of an ``on:`` block (the event's inline value comes first when present)."""
    sections: dict[str, list[str]] = {}
    current: str | None = None
    for _, line in block[1:]:
        header = EVENT_HEADER.match(line)
        if header and not line.startswith("   "):
            current = header.group(1)
            sections[current] = [header.group(2)] if header.group(2) else []
        elif current is not None:
            sections[current].append(line)
    return sections


def branches_of(body: list[str]) -> list[str] | None:
    """The ``branches:`` filter of one event (inline list or block items), None when the event has none."""
    for index, line in enumerate(body):
        match = re.match(r"^\s{4}branches\s*:\s*(.*)$", line)
        if not match:
            continue
        inline = INLINE_LIST.search(match.group(1))
        if inline:
            return [strip_quotes(item) for item in inline.group(1).split(",") if item.strip()]
        items: list[str] = []
        for following in body[index + 1:]:
            item = re.match(r"^\s{6}-\s*(.+?)\s*$", following)
            if not item:
                break
            items.append(strip_quotes(item.group(1)))
        return items
    return None


def pull_request_trigger(text: str) -> dict | None:
    """``{"branches": [...] | None, "filtered": bool}`` for the pull_request trigger, None when absent."""
    block = top_level_block(code_lines(text), "on")
    if not block:
        return None
    head = block[0][1].split(":", 1)[1].strip()
    if head:  # on: [push, pull_request]  /  on: pull_request
        events = [item.strip() for item in re.sub(r"[\[\]]", "", head).split(",")]
        return {"branches": None, "filtered": False} if "pull_request" in events else None
    body = event_sections(block).get("pull_request")
    if body is None:
        return None
    filtered = any(re.match(r"^\s{4}(paths|paths-ignore)\s*:", line) for line in body)
    return {"branches": branches_of(body), "filtered": filtered}


def scan_job(lines: list[tuple[int, str]]) -> dict:
    """The ``name:``, whether it ``uses:`` a reusable workflow, and the inline matrix axes of one job's lines."""
    job: dict = {"raw_name": None, "uses": False, "lines": lines, "matrix": {}}
    for _, line in lines:
        field = JOB_FIELD.match(line)
        if field and field.group(1) == "name" and job["raw_name"] is None:
            job["raw_name"] = strip_quotes(field.group(2))
        elif field and field.group(1) == "uses":
            job["uses"] = True
        entry = MATRIX_ENTRY.match(line)
        if entry and not line.startswith("    name"):
            job["matrix"][entry.group(1)] = [strip_quotes(v) for v in entry.group(2).split(",") if v.strip()]
    return job


def expanded_names(raw_name: str, matrix: dict[str, list[str]]) -> list[str]:
    """The check names a job reports: ``${{ matrix.key }}`` replaced by every combination of its axes."""
    keys = sorted(set(MATRIX_REFERENCE.findall(raw_name)))
    axes = [matrix.get(key, []) for key in keys]
    if not keys or not all(axes):
        return [raw_name]
    names: list[str] = []
    for combination in itertools.product(*axes):
        values = dict(zip(keys, combination))
        names.append(MATRIX_REFERENCE.sub(lambda match: values[match.group(1)], raw_name))
    return names


def jobs_of(text: str) -> dict[str, dict]:
    """``{job id: {"names": [...], "uses": bool, "lines": [...]}}`` with matrix names expanded."""
    grouped: dict[str, list[tuple[int, str]]] = {}
    current: str | None = None
    for number, line in top_level_block(code_lines(text), "jobs")[1:]:
        header = JOB_HEADER.match(line)
        if header:
            current = header.group(1)
            grouped[current] = []
        elif current is not None:
            grouped[current].append((number, line))
    jobs = {job_id: scan_job(lines) for job_id, lines in grouped.items()}
    for job_id, job in jobs.items():
        job["names"] = expanded_names(job["raw_name"] or job_id, job["matrix"])
    return jobs


def load_manifest(root: Path) -> tuple[dict | None, str | None]:
    """The ``rulesets`` of the manifest, or (None, why it cannot be used)."""
    path = root / MANIFEST
    if not path.is_file():
        return None, f"{MANIFEST}: missing, the required checks are not declared"
    try:
        return json.loads(path.read_text(encoding="utf-8"))["rulesets"], None
    except (ValueError, KeyError) as error:
        return None, f"{MANIFEST}: unreadable ({error})"


def reporting_jobs(jobs: dict[str, dict], context: str, source: str) -> list[str]:
    """The jobs that report ``context``: by name, or by calling job for a reusable workflow (``caller / called``)."""
    if source == "reusable":
        return [job_id for job_id, job in jobs.items()
                if job["uses"] and any(context.startswith(name + " / ") for name in job["names"])]
    return [job_id for job_id, job in jobs.items() if context in job["names"]]


def reachability_problem(trigger: dict | None, workflow: str, branches: list[str]) -> str | None:
    """Why a workflow cannot report on a pull request to every protected branch, or None when it can."""
    if trigger is None:
        return f"{workflow} does not start on pull_request, the check would never report"
    if trigger["filtered"]:
        return (f"{workflow} filters pull_request by paths/paths-ignore, the check would stay "
                f"pending on every pull request outside the filter")
    declared = trigger["branches"]
    uncovered = [branch for branch in branches if declared is not None and branch not in declared]
    if uncovered:
        return f"{workflow} does not start on pull_request for {', '.join(uncovered)}"
    return None


def check_problem(root: Path, ruleset: str, branches: list[str], check: dict) -> str | None:
    """Why one declared check does not resolve to a job that can report, or None when it does."""
    context = check.get("context", "")
    label = f"{MANIFEST}: '{context}' ({ruleset})"
    workflow = check.get("workflow", "")
    path = root / WORKFLOWS / workflow
    if not workflow or not path.is_file():
        return f"{label}: workflow '{workflow}' not found in {WORKFLOWS}"
    text = path.read_text(encoding="utf-8")
    matches = reporting_jobs(jobs_of(text), context, check.get("source", ""))
    if len(matches) != 1:
        return f"{label}: expected exactly one job of {workflow} to report it, found {len(matches)}"
    problem = reachability_problem(pull_request_trigger(text), workflow, branches)
    if problem is None:
        problem = waiting_problem(jobs_of(text)[matches[0]], matches[0], workflow)
    return f"{label}: {problem}" if problem else None


def waiting_problem(job: dict, job_id: str, workflow: str) -> str | None:
    """Why a required job that waits for others could stay without a verdict, or None when it always runs."""
    lines = [line for _, line in job["lines"]]
    if not any(JOB_NEEDS.match(line) for line in lines):
        return None
    conditions = [match.group(1) for line in lines if (match := JOB_CONDITION.match(line))]
    if any(ALWAYS.search(condition) for condition in conditions):
        return None
    return (f"job '{job_id}' of {workflow} declares needs: without 'if: always()': a job upstream that failed, was "
            f"cancelled or was skipped would leave this required check without a verdict")


def check_required_checks(root: Path) -> tuple[list[str], int]:
    rulesets, unusable = load_manifest(root)
    if rulesets is None:
        return [unusable], 0
    failures: list[str] = []
    resolved = 0
    for ruleset, definition in rulesets.items():
        branches = definition.get("branches", [])
        for check in definition.get("checks", []):
            problem = None if check.get("source") == "application" else check_problem(root, ruleset, branches, check)
            if problem:
                failures.append(problem)
            else:
                resolved += 1
    return failures, resolved


def invariants_lines(root: Path) -> list[str] | None:
    path = root / WORKFLOWS / PR_CI
    if not path.is_file():
        return None
    jobs = jobs_of(path.read_text(encoding="utf-8"))
    if INVARIANTS_JOB not in jobs:
        return None
    return [line for _, line in jobs[INVARIANTS_JOB]["lines"]]


def gate_self_tests(root: Path) -> list[str]:
    """Repository-relative paths of the self-tests that must be wired, sorted."""
    found: set[str] = set()
    scripts = root / "scripts"
    if not scripts.is_dir():
        return []
    for path in scripts.rglob("*.py"):
        relative = path.relative_to(root).as_posix()
        if "/history/" in relative or "__pycache__" in relative:
            continue
        if path.name.startswith("test_"):
            found.add(relative)
        elif SELF_TEST_OPTION.search(path.read_text(encoding="utf-8")):
            found.add(relative)
    return sorted(found)


def check_self_tests_are_wired(root: Path) -> tuple[list[str], int]:
    lines = invariants_lines(root)
    if lines is None:
        return [f"{WORKFLOWS}/{PR_CI}: no '{INVARIANTS_JOB}' job found, the gate self-tests have no executor"], 0
    failures: list[str] = []
    wanted = gate_self_tests(root)
    for relative in wanted:
        option_script = not Path(relative).name.startswith("test_")
        wired = any(relative in line and (not option_script or "--self-test" in line) for line in lines)
        if not wired:
            how = f"'{relative} --self-test'" if option_script else f"'{relative}'"
            failures.append(f"{WORKFLOWS}/{PR_CI}: no step of the '{INVARIANTS_JOB}' job runs {how}")
    return failures, len(wanted)


def check_no_ruleset_reading_in_ci(root: Path) -> list[str]:
    failures: list[str] = []
    directory = root / WORKFLOWS
    files = sorted(list(directory.glob("*.yml")) + list(directory.glob("*.yaml"))) if directory.is_dir() else []
    for path in files:
        for number, line in code_lines(path.read_text(encoding="utf-8")):
            if VERIFY_RULESET in line and "--from-json" not in line:
                failures.append(f"{WORKFLOWS}/{path.name}:{number}: runs {VERIFY_RULESET} without --from-json, "
                                f"which needs an administration token a pull request must not receive")
    return failures


def shipped_npm_lockfiles(root: Path) -> list[str]:
    """Repository-relative paths of the npm lockfiles under a production resources directory, sorted."""
    found: list[str] = []
    for path in gate_cli.repository_files(root, NOT_SHIPPED_DIRECTORIES):
        relative = path.relative_to(root).as_posix()
        if path.name.endswith(NPM_LOCKFILE_SUFFIX) and SHIPPED_RESOURCES in f"/{relative}":
            found.append(relative)
    return found


def scanned_lockfiles(root: Path) -> list[str]:
    """The paths that the ``scan-args`` of the jobs of pr-ci.yml pass as ``--lockfile=package-lock.json:<path>``."""
    path = root / WORKFLOWS / PR_CI
    if not path.is_file():
        return []
    declared: list[str] = []
    for job in jobs_of(path.read_text(encoding="utf-8")).values():
        indentation: int | None = None
        for _, line in job["lines"]:
            header = SCAN_ARGUMENTS.match(line)
            if header:
                indentation = len(header.group(1))
                continue
            if indentation is None:
                continue
            if len(line) - len(line.lstrip()) <= indentation:
                indentation = None
                continue
            argument = LOCKFILE_ARGUMENT.match(line)
            if argument:
                declared.append(argument.group(1))
    return declared


def check_shipped_lockfiles_are_scanned(root: Path) -> tuple[list[str], int]:
    shipped = shipped_npm_lockfiles(root)
    declared = scanned_lockfiles(root)
    failures = [f"{WORKFLOWS}/{PR_CI}: the shipped npm lockfile '{relative}' is not passed to the vulnerability "
                f"scan, add the scan-args line '--lockfile=package-lock.json:{relative}'"
                for relative in shipped if relative not in declared]
    failures += [f"{WORKFLOWS}/{PR_CI}: the scan-args pass the lockfile '{relative}', which is not a file of the "
                 f"repository"
                 for relative in declared if not (root / relative).is_file()]
    return failures, len(shipped)


def workflow_triggers(text: str) -> list[str]:
    """The events of the ``on:`` block (inline form or one key per event)."""
    block = top_level_block(code_lines(text), "on")
    if not block:
        return []
    head = block[0][1].split(":", 1)[1].strip()
    if head:
        return [item.strip() for item in re.sub(r"[\[\]]", "", head).split(",") if item.strip()]
    return list(event_sections(block))


def check_releases_publish_the_plugin(root: Path) -> list[str]:
    """Rule 5: the plugin is published by the workflow that publishes the release, and only by it."""
    failures: list[str] = []
    workflows = root / WORKFLOWS
    publishing = 0
    for workflow in sorted(workflows.glob("*.y*ml")) if workflows.is_dir() else []:
        if workflow.name == PLUGIN_RELEASE:
            continue
        text = workflow.read_text(encoding="utf-8")
        if not any(RELEASE_PUBLICATION.search(line) for _, line in code_lines(text)):
            continue
        publishing += 1
        if not any(PLUGIN_RELEASE_CALL.match(line) for job in jobs_of(text).values() for _, line in job["lines"]):
            failures.append(f"{WORKFLOWS}/{workflow.name}: publishes a GitHub Release but no job calls "
                            f"./{WORKFLOWS}/{PLUGIN_RELEASE}: the release would ship without the IntelliJ plugin")
    plugin = workflows / PLUGIN_RELEASE
    if not plugin.is_file():
        if publishing:
            failures.append(f"{WORKFLOWS}/{PLUGIN_RELEASE}: missing, no workflow can attach the IntelliJ plugin to a "
                            f"release")
        return failures
    triggers = workflow_triggers(plugin.read_text(encoding="utf-8"))
    if "workflow_call" not in triggers:
        failures.append(f"{WORKFLOWS}/{PLUGIN_RELEASE}: does not start on workflow_call, the release workflow cannot "
                        f"call it")
    if "release" in triggers:
        failures.append(f"{WORKFLOWS}/{PLUGIN_RELEASE}: still starts on a release: event, which would publish the "
                        f"plugin a second time beside the call of the release workflow")
    return failures


PERMISSION_LEVELS = {"none": 0, "read": 1, "write": 2}
LOCAL_WORKFLOW_CALL = re.compile(rf"^    uses:\s*['\"]?\./{re.escape(WORKFLOWS)}/([\w.-]+\.ya?ml)['\"]?\s*$")


def permission_block(lines: list[str], indent: int) -> dict[str, str] | None:
    """The scopes of the ``permissions:`` block written at ``indent`` among ``lines``, None when there is none."""
    header = re.compile(rf"^{' ' * indent}permissions:\s*(.*?)\s*$")
    entry = re.compile(rf"^{' ' * (indent + 2)}([\w-]+):\s*(\w+)\s*$")
    for index, line in enumerate(lines):
        match = header.match(line)
        if not match:
            continue
        inline = match.group(1)
        if inline in ("read-all", "write-all"):
            level = inline.split("-")[0]
            return {scope: level for scope in ("actions", "attestations", "checks", "contents", "deployments",
                                               "id-token", "issues", "packages", "pages", "pull-requests",
                                               "security-events", "statuses")}
        scopes: dict[str, str] = {}
        for following in lines[index + 1:]:
            scope = entry.match(following)
            if not scope:
                break
            scopes[scope.group(1)] = scope.group(2)
        return scopes
    return None


def check_called_workflows_get_their_permissions(root: Path) -> list[str]:
    """Rule 6: a job of a called workflow never asks more permissions than the calling job grants.

    GitHub refuses to start a run whose called job asks a scope above what the caller grants; the run ends in
    ``startup_failure`` before any job, which no other check sees.
    """
    failures: list[str] = []
    workflows = root / WORKFLOWS
    for workflow in sorted(workflows.glob("*.y*ml")) if workflows.is_dir() else []:
        text = workflow.read_text(encoding="utf-8")
        caller_lines = [line for _, line in code_lines(text)]
        caller_default = permission_block(caller_lines, 0)
        for job_id, job in jobs_of(text).items():
            job_lines = [line for _, line in job["lines"]]
            called = next((match.group(1) for line in job_lines if (match := LOCAL_WORKFLOW_CALL.match(line))), None)
            if called is None or not (workflows / called).is_file():
                continue
            granted = permission_block(job_lines, 4)
            if granted is None:
                granted = caller_default
            if granted is None:
                continue
            called_text = (workflows / called).read_text(encoding="utf-8")
            called_default = permission_block([line for _, line in code_lines(called_text)], 0) or {}
            for called_job, called_body in jobs_of(called_text).items():
                asked = permission_block([line for _, line in called_body["lines"]], 4)
                asked = called_default if asked is None else asked
                excess = sorted(f"{scope}: {level}" for scope, level in asked.items()
                                if PERMISSION_LEVELS.get(level, 0) > PERMISSION_LEVELS.get(granted.get(scope, "none"), 0))
                if excess:
                    failures.append(f"{WORKFLOWS}/{workflow.name}: job '{job_id}' calls ./{WORKFLOWS}/{called}, whose "
                                    f"job '{called_job}' asks {', '.join(excess)} beyond what the calling job grants: "
                                    f"GitHub refuses to start the run")
    return failures


def twin_test_name(gate_name: str) -> str:
    """The name of the ``test_*.py`` twin of a gate: ``check-foo-bar.py`` -> ``test_check_foo_bar.py``."""
    return "test_" + Path(gate_name).stem.replace("-", "_") + ".py"


def has_self_test(path: Path) -> bool:
    return (path.with_name(twin_test_name(path.name)).is_file()
            or bool(SELF_TEST_OPTION.search(path.read_text(encoding="utf-8"))))


def check_every_gate_has_a_self_test(root: Path, waivers: dict[str, str] | None = None
                                     ) -> tuple[list[str], int, int]:
    """Rule 7: ``(failures, gates with a self-test, listed gates waiting for one)``."""
    waivers = GATES_WITHOUT_SELF_TEST if waivers is None else waivers
    gates: dict[str, Path] = {}
    for path in gate_cli.repository_files(root, NOT_SHIPPED_DIRECTORIES):
        relative = path.relative_to(root).as_posix()
        if (path.name.startswith("check-") and path.suffix == ".py" and relative.startswith("scripts/")
                and "/history/" not in relative):
            gates[relative] = path
    failures: list[str] = []
    equipped = 0
    for relative, path in gates.items():
        if has_self_test(path):
            equipped += 1
        elif relative not in waivers:
            failures.append(f"{relative}: gate without a self-test: declare --self-test or add "
                            f"{twin_test_name(path.name)}, or list it in GATES_WITHOUT_SELF_TEST with its reason")
    for relative in sorted(waivers):
        if relative not in gates:
            failures.append(f"GATES_WITHOUT_SELF_TEST: '{relative}' names no script of the repository, "
                            f"remove the entry")
        elif has_self_test(gates[relative]):
            failures.append(f"GATES_WITHOUT_SELF_TEST: '{relative}' now has a self-test, remove the entry")
    return failures, equipped, sum(1 for relative in waivers if relative in gates)


def check_maven_inventory_is_scanned(root: Path) -> list[str]:
    """Rule 6: the resolved Maven inventory is written, checked and scanned in the ``verify`` job."""
    path = root / WORKFLOWS / PR_CI
    if not (root / "pom.xml").is_file() or not path.is_file():
        return []
    job = jobs_of(path.read_text(encoding="utf-8")).get(VERIFY_JOB, {"lines": []})
    lines = [line for _, line in job["lines"]]
    label = f"{WORKFLOWS}/{PR_CI}: the resolved Maven inventory is not scanned, job '{VERIFY_JOB}'"
    failures = [f"{label} lacks {what}" for pattern, what in MAVEN_INVENTORY_PARTS
                if not any(pattern.search(line) for line in lines)]
    if any(line.strip().removeprefix("- ").startswith("continue-on-error:") for line in lines):
        failures.append(f"{label} declares continue-on-error: a finding would not fail the check")
    return failures


def check(root: Path) -> tuple[list[str], int, int, int]:
    failures, resolved = check_required_checks(root)
    wiring_failures, wired = check_self_tests_are_wired(root)
    failures += wiring_failures
    failures += check_no_ruleset_reading_in_ci(root)
    lockfile_failures, lockfiles = check_shipped_lockfiles_are_scanned(root)
    failures += lockfile_failures
    failures += check_maven_inventory_is_scanned(root)
    failures += check_releases_publish_the_plugin(root)
    failures += check_called_workflows_get_their_permissions(root)
    failures += check_every_gate_has_a_self_test(root)[0]
    return failures, resolved, wired, lockfiles


def check_and_count(root: Path) -> tuple[list[str], int, int, int, int, int]:
    """``check`` plus the counts of rule 7, for the success message."""
    _, equipped, waiting = check_every_gate_has_a_self_test(root)
    return (*check(root), equipped, waiting)


def main() -> int:
    return gate_cli.run(
        __doc__, DEFAULT_ROOT, check_and_count, "CI WIRING GATE",
        lambda resolved, wired, lockfiles, equipped, waiting: (
            f"CI WIRING GATE SUCCESS (required checks resolved={resolved}, gate self-tests wired in "
            f"'{INVARIANTS_JOB}'={wired}, shipped npm lockfiles passed to the vulnerability scan={lockfiles}, "
            f"gates with a self-test={equipped}, gates waiting in GATES_WITHOUT_SELF_TEST={waiting})"))


if __name__ == "__main__":
    raise SystemExit(main())
