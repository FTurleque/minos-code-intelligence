#!/usr/bin/env python3
"""Validate durable MINOS current-state, release and installer invariants."""

from __future__ import annotations

import argparse
import datetime
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "quality"))
import literal_gate  # noqa: E402 - after scripts/quality is added to the path

ROOT = Path(__file__).resolve().parents[2]
FAILURE_PREFIX = "MINOS CURRENT DOCUMENTATION CONSISTENCY FAILED"

README = "README.md"
STATUS = "docs/project/governance/STATUS.md"
ROADMAP = "docs/project/governance/ROADMAP.md"
RELEASE_101 = "docs/user/release-notes/1.0.1.md"
PRODUCTION_INSTALL = "docs/user/production-installation.md"
POM = "pom.xml"
POSTGRES_POM = "minos-storage/pom.xml"
POSTGRES_SUPPORT = "minos-storage/src/test/java/com/minos/storage/postgresql/PostgresTestSupport.java"
PR_WORKFLOW = ".github/workflows/pr-ci.yml"
INTELLIJ_WORKFLOW = ".github/workflows/intellij-plugin.yml"
RELEASE_WORKFLOW = ".github/workflows/release-windows.yml"
JACOCO_CHECKER = "scripts/quality/check-jacoco.py"
INSTALLER = "packaging/windows/minos-installer.iss.template"
CLIENT_DETECTOR = "scripts/install/detect-mcp-clients.ps1"
INTELLIJ_DOC = "docs/user/intellij-plugin.md"
WINDOWS_DISTRIBUTION = "scripts/release/build-windows-distribution.ps1"
REQUIRED_CHECKS = ".github/required-checks.json"
DEVELOPER_DOCS = "docs/developer"
RISK_REGISTER = "docs/architecture/risks/register.md"

PUBLISHED_101_COMMIT = "f762025d66e33c40324c811079f1527d122f90f9"
PUBLISHED_101_URL = "https://github.com/FTurleque/minos-code-intelligence/releases/tag/v1.0.1"
TEMP_PUBLICATION_WORKFLOWS = (
    ".github/workflows/publish-v1.0.1-one-shot.yml",
    ".github/workflows/publish-v1.0.1-final.yml",
    ".github/workflows/report-v1.0.1-publication-status.yml",
)


def read(relative: str) -> str:
    return literal_gate.read(relative)


def normalized(value: str) -> str:
    value = value.replace("\ufeff", "").replace("\u00a0", " ")
    value = re.sub(r"[`*]+", "", value)
    value = re.sub(r"\s*:\s*", ":", value)
    return re.sub(r"\s+", " ", value).strip().casefold()


def require(relative: str, text: str, expected: str) -> None:
    literal_gate.require(relative, text, expected, f"{relative}: missing current invariant: {expected}", normalized)


def require_all(relative: str, text: str, tokens: tuple[str, ...]) -> None:
    for token in tokens:
        require(relative, text, token)


def forbid(relative: str, text: str, stale: str) -> None:
    literal_gate.forbid(relative, text, stale, f"{relative}: stale/unsafe current-state text is forbidden: {stale}",
                        normalized)


def require_regex(relative: str, text: str, pattern: str, label: str) -> None:
    literal_gate.require_pattern(relative, text, pattern, f"{relative}: missing {label}",
                                 re.IGNORECASE | re.MULTILINE)


def require_absent(relative: str) -> None:
    literal_gate.forbid_file(relative, relative,
                             f"temporary publication artifact must be absent after release: {relative}")


def validate_current_state() -> None:
    documents = {
        README: read(README),
        STATUS: read(STATUS),
        ROADMAP: read(ROADMAP),
    }
    require_all(README, documents[README], (
        "C0 → M30", "publiée", "immuable", "#98",
    ))
    require_all(STATUS, documents[STATUS], (
        "M29 issue #107", "CLOSED", "M29 PR #108", "M30 PR #110", "M30 promotion PR #111",
        "hardening PR #113", "M28 Windows CI PR #117", "v1.0.1", "PUBLIÉE",
        PUBLISHED_101_COMMIT, PUBLISHED_101_URL, "10 assets", "5 paires", "31288322126", "#98",
    ))
    require_all(ROADMAP, documents[ROADMAP], (
        "C0 → M30", "#113", "#117", "terminé", "Release 1.0.1", "publiée",
        PUBLISHED_101_COMMIT, PUBLISHED_101_URL, "10 assets", "Plugin Verifier", "#98",
    ))

    stale_markers = (
        "PRÉ-PUBLICATION",
        "NON PUBLIÉE",
        "NON PUBLI",
        "hardening release/installer      🚧 PR #113",
        "hardening post-audit en cours sur PR #113",
        "Avant le prochain candidat 1.0.1, la branche audit/release-installer-hardening doit converger",
        "La priorité immédiate est de terminer PR #113",
        "M30 non livré",
        "conflit du tag v1.0.1",
        "2de847bdc6bc39e63715f20987a30f07731cc717",
    )
    for relative, text in documents.items():
        for stale in stale_markers:
            forbid(relative, text, stale)


def validate_release_documentation() -> None:
    release_text = read(RELEASE_101)
    require_all(RELEASE_101, release_text, (
        "PUBLIÉE", "IMMUTABLE", PUBLISHED_101_COMMIT, PUBLISHED_101_URL,
        "10 assets", "5 paires", "31288322126",
        "Standard", "Avancée", "PostgreSQL", "pgvector", "Ollama",
        "Claude", "Codex CLI", "Codex Desktop", "OSV", "Jackson", "Plugin Verifier",
    ))
    for stale in ("PRÉ-PUBLICATION", "NON PUBLI", "2de847bdc6bc39e63715f20987a30f07731cc717"):
        forbid(RELEASE_101, release_text, stale)

    install_text = read(PRODUCTION_INSTALL)
    require_all(PRODUCTION_INSTALL, install_text, (
        "Standard", "Avancée", "MCP natif Windows", "MCP Docker", "PostgreSQL", "pgvector",
        "Ollama", "Claude CLI", "Claude Desktop", "Codex CLI", "Codex Desktop",
        "Résumé", "%LOCALAPPDATA%\\MINOS", "Non / conserver",
    ))

    for temporary in TEMP_PUBLICATION_WORKFLOWS:
        require_absent(temporary)


def validate_security_and_storage() -> None:
    pom = read(POM)
    require_all(POM, pom, (
        "<jackson2.version>2.23.1</jackson2.version>",
        "<jackson3.version>3.3.1</jackson3.version>",
        "com.fasterxml.jackson", "tools.jackson", "jackson-bom",
    ))
    forbid(POM, pom, "<jackson2.version>2.22.0</jackson2.version>")
    forbid(POM, pom, "<jackson3.version>3.0.3</jackson3.version>")

    postgres_pom = read(POSTGRES_POM)
    require_all(POSTGRES_POM, postgres_pom, ("jackson-databind",))
    # AUD-DEP-14 (R-27): the PostgreSQL tests connect to a server started outside the JVM; Testcontainers and the
    # docker-java client it embeds stay out of the dependency tree.
    for pom_path, pom_text in ((POM, pom), (POSTGRES_POM, postgres_pom)):
        forbid(pom_path, pom_text, "org.testcontainers")

    postgres_support = read(POSTGRES_SUPPORT)
    require_all(POSTGRES_SUPPORT, postgres_support, (
        "minos.postgresql.tests.required", "Boolean.getBoolean(REQUIRED_PROPERTY)",
        "PostgreSQL integration tests are required", "assumeTrue(serverAvailable",
    ))
    forbid(POSTGRES_SUPPORT, postgres_support, "org.testcontainers")


# Same detection as scripts/quality/check-single-execution.py: a Maven wrapper invocation that runs verify.
MAVEN_VERIFY = re.compile(r"(?:^|[\s/\\])mvnw(?:\.cmd)?(?=\s).*\bverify\b")
SANDBOX_TESTS_REQUIRED = "-Dminos.sandbox.tests.required=true"


def maven_verify_lines(workflow: str) -> list[tuple[int, str]]:
    """Numbered, non-comment lines of the workflow that run a Maven verify."""
    numbered = enumerate(workflow.splitlines(), start=1)
    return [(number, line) for number, line in numbered
            if MAVEN_VERIFY.search(line) and not line.lstrip().startswith("#")]


def require_sandbox_qualification_on_every_verify(workflow: str) -> None:
    """Each Maven verify of the PR workflow must make an unavailable OS confinement a failure, not a skip."""
    verifies = maven_verify_lines(workflow)
    literal_gate.check("Maven verify per operating system", len(verifies) >= 2,
                       f"{PR_WORKFLOW}: expected a Maven verify per operating system, found {len(verifies)}")
    missing = [number for number, line in verifies if SANDBOX_TESTS_REQUIRED not in line]
    literal_gate.check("sandbox qualification on every Maven verify", not missing,
                       f"{PR_WORKFLOW}:{missing[0] if missing else 0}: Maven verify does not pass "
                       f"{SANDBOX_TESTS_REQUIRED}: an unavailable sandbox would be skipped instead of failing the job")


def _edit_verify_lines(edit):
    """A mutation of the PR workflow that applies ``edit(index, line)`` to each of its Maven verify lines."""
    def mutate(workflow: str) -> str:
        lines = workflow.split("\n")
        for index, (number, line) in enumerate(maven_verify_lines(workflow)):
            lines[number - 1] = edit(index, line)
        return "\n".join(lines)
    return mutate


# Structured rules on the Maven verify lines of the PR workflow: the self-test removes the property from a single
# command, and turns every verify but the first into another goal.
STRUCTURED_MUTATIONS = {
    "Maven verify per operating system": [(PR_WORKFLOW, _edit_verify_lines(
        lambda index, line: line if index == 0 else re.sub(r"\bverify\b", "test", line)))],
    "sandbox qualification on every Maven verify": [(PR_WORKFLOW, _edit_verify_lines(
        lambda index, line: line.replace(SANDBOX_TESTS_REQUIRED, "") if index == 0 else line))],
}


# A ruleset is named between French quotation marks, always `Protect ...` (or `Release promotion gate ...`).
RULESET_NAME = re.compile(r"«\s*((?:Protect|Release promotion gate)[^»]*?)\s*»")
# The status cell (column 6) of a row of the active-risk table, when the risk is still open.
OPEN_STATUS = re.compile(r"\bOPEN\b")


def declared_rulesets() -> set[str]:
    return set(json.loads(read(REQUIRED_CHECKS))["rulesets"])


def documents_naming_rulesets() -> list[str]:
    """The current-state documents and every developer page, relative to the repository root."""
    developer = sorted(path.relative_to(ROOT).as_posix() for path in (ROOT / DEVELOPER_DOCS).rglob("*.md")
                       if "generated" not in path.parts)
    return [STATUS, ROADMAP, *developer]


def open_risk_rows(register: str) -> list[tuple[int, str]]:
    """Numbered rows of the active-risk table of the register whose status column says `OPEN`."""
    rows = []
    for number, line in enumerate(register.splitlines(), start=1):
        cells = [cell.strip() for cell in line.split("|")]
        if line.startswith("| R-") and len(cells) > 7 and OPEN_STATUS.search(cells[6]):
            rows.append((number, line))
    return rows


def validate_branch_model_documents() -> None:
    """The current documents name the rulesets that `.github/required-checks.json` declares, and no open risk
    targets a branch that is gone. Dated records (history, audits) are out of scope."""
    declared = declared_rulesets()
    unknown = []
    for relative in documents_naming_rulesets():
        unknown += [f"{relative}: « {name} »" for name in RULESET_NAME.findall(read(relative)) if name not in declared]
    literal_gate.check("current documents name the declared rulesets", not unknown,
                       f"{REQUIRED_CHECKS} declares {sorted(declared)}; the current documents name another ruleset: "
                       f"{', '.join(unknown)}")
    stale = [f"{line.split('|')[1].strip()} ({RISK_REGISTER}:{number})"
             for number, line in open_risk_rows(read(RISK_REGISTER)) if "develop" in line]
    literal_gate.check("no open risk names the removed branch develop", not stale,
                       f"an open risk of the register names the removed branch develop: {', '.join(stale)}")


def _append(text: str):
    """A mutation that adds ``text`` as a last line."""
    return lambda content: f"{content.rstrip()}\n{text}\n"


# Mutations of the two structured rules above: a ruleset the repository does not declare, in each kind of document
# the rule reads (current state, developer page), and an open risk that names `develop`.
OLD_RULESET = "« Protect main & develop »"
OPEN_RISK_ON_DEVELOP = "| R-99 | Promotion de develop | Faible | Faible | Faible | **OPEN** | Aucune. |"
STRUCTURED_MUTATIONS.update({
    "current documents name the declared rulesets": [
        (STATUS, _append(OLD_RULESET)),
        (ROADMAP, _append(OLD_RULESET)),
        ("docs/developer/quality-gates.md", _append(OLD_RULESET)),
    ],
    "no open risk names the removed branch develop": [(RISK_REGISTER, _append(OPEN_RISK_ON_DEVELOP))],
})


# The latest release and the release dates are read in STATUS, never in the Git tags (a clone may lack them).
USER_DOCS = "docs/user"
RELEASE_NOTES = "release-notes"
VERSION = r"\d+\.\d+\.\d+"
# Any title that looks like a release section; only the exact form `## Release X.Y.Z` is readable.
RELEASE_HEADING = re.compile(r"##\s+Release(?:\s+v?\d|.*\d+\.\d+).*", re.IGNORECASE)
LATEST_RELEASE = re.compile(r"dernière\s+release", re.IGNORECASE)
RELEASE_DATE = re.compile(r"a été publiée\s+le\s+\*\*([^*]+)\*\*")
DELIVERED_SECTION = "## Livré"
README_STATE_SECTION = "## État courant"
MARKDOWN_LINK = re.compile(r"\[[^\]]*\]\([^)]*\)")
# A closed list of forms: the value of `-Version`, `-Drevision=` or `$Version =`, and the `minos-X.Y.Z` file names.
# "Depuis 1.0.1" in prose is a dated fact, not a frozen version.
FROZEN_VERSION = re.compile(rf"(?:(?<![-\w])-Version[ \t:=]+|-Drevision=|\$Version[ \t]*=[ \t]*)['\"]?({VERSION})(?!\d|-SNAPSHOT)"
                            rf"|\bminos-({VERSION})(?!\d|-SNAPSHOT)", re.IGNORECASE)

LATEST_RULE = "welcome pages present the latest release"
TITLE_RULE = "welcome page titles name no other release"
ANNOUNCED_RULE = "welcome pages announce no other release as the latest"
STATUS_RULE = "releases of the project state are readable"
DATES_RULE = "release dates are those of the project state"
FROZEN_RULE = "user documentation freezes no published version"


def version_key(version: str) -> tuple[int, ...]:
    return tuple(int(part) for part in version.split("."))


def single_spaced(value: str) -> str:
    return " ".join(value.split())


def titles(text: str) -> list[tuple[int, str]]:
    """Numbered Markdown titles (`#`), outside the fenced code blocks."""
    found, fence = [], ""
    for number, line in enumerate(text.splitlines(), start=1):
        marker = re.match(r"\s*(`{3,}|~{3,})", line)
        if marker and not fence:
            fence = marker.group(1)
        elif marker and marker.group(1).startswith(fence):
            fence = ""
        elif not fence and re.match(r"#{1,6}\s", line):
            found.append((number, line))
    return found


def section_lines(text: str, heading: str) -> list[tuple[int, str]]:
    """Numbered lines of the `## ` section ``heading``, empty when it is absent."""
    lines = list(enumerate(text.splitlines(), start=1))
    start = next((number for number, line in lines if line.rstrip() == heading), None)
    if start is None:
        return []
    end = next((number for number, line in lines if number > start and line.startswith("## ")), len(lines) + 1)
    return lines[start:end - 1]


def published_releases(status: str) -> dict[str, str]:
    """The publication date of each `## Release X.Y.Z` section of STATUS; an unreadable section is refused."""
    releases: dict[str, str] = {}
    problems = []
    for number, title in titles(status):
        if not RELEASE_HEADING.fullmatch(title.rstrip()):
            continue
        version = title.rstrip().removeprefix("## Release ")
        body = "\n".join(line for _, line in section_lines(status, title.rstrip()))
        date = RELEASE_DATE.search(body)
        if not re.fullmatch(VERSION, version):
            problems.append(f"{STATUS}:{number}: read the title '{title}', expected '## Release X.Y.Z'")
        elif version in releases:
            problems.append(f"{STATUS}:{number}: a second section for the release {version}, expected one")
        elif not date:
            problems.append(f"{STATUS}:{number}: no publication date for the release {version}, "
                            "expected 'a été publiée le **J mois AAAA**'")
        else:
            releases[version] = single_spaced(date.group(1))
    if not releases and not problems:
        problems.append(f"{STATUS}: no release found, expected a section '## Release X.Y.Z'")
    literal_gate.check(STATUS_RULE, not problems, "; ".join(problems))
    return releases


def presentation_problems(page: str, text: str, version: str, date: str) -> list[str]:
    """What is missing for ``page`` to present the release: its version, its date on the same line, its note."""
    expected = f"expected the latest release {version} of {STATUS}"
    naming = [line for line in MARKDOWN_LINK.sub("", text).splitlines()
              if re.search(rf"(?<![\d.]){re.escape(version)}(?![\w-]|\.\w)", line)]
    problems = []
    if not naming:
        problems.append(f"{page}: does not name the version, {expected}")
    elif not any(date in single_spaced(line) for line in naming):
        problems.append(f"{page}: no line names the version with its date {date}, {expected}")
    note = f"{USER_DOCS}/{RELEASE_NOTES}/{version}.md"
    if f"]({note.removeprefix(page.rpartition('/')[0] + '/')})" not in text:
        problems.append(f"{page}: no link to {note}, {expected}")
    return problems


def other_releases(line: str, latest: str, releases: dict[str, str]) -> list[str]:
    """The published versions (a section of STATUS or a note) other than the latest that ``line`` names, once each."""
    noted = {path.stem for path in (ROOT / USER_DOCS / RELEASE_NOTES).glob("*.md")}
    named = dict.fromkeys(re.findall(rf"(?<![\d.]){VERSION}(?![\d-]|\.\d)", line))
    return [version for version in named if version != latest and version in noted | set(releases)]


def other_release_titles(page: str, text: str, latest: str, releases: dict[str, str]) -> list[str]:
    return [f"{page}:{number}: a title names {version}, expected no other release than {latest}"
            for number, title in titles(text) for version in other_releases(title, latest, releases)]


def stale_announcements(page: str, text: str, latest: str, releases: dict[str, str]) -> list[str]:
    """The lines of ``page`` that say « dernière release » and name another published version."""
    return [f"{page}:{number}: announces {version} as the latest release, expected {latest}"
            for number, line in enumerate(text.splitlines(), start=1) if LATEST_RELEASE.search(line)
            for version in other_releases(line, latest, releases)]


def date_problems(page: str, releases: dict[str, str], rows: list[tuple[int, str, str]]) -> list[str]:
    """``rows`` are the (line, version, date) that ``page`` states; each release has one, at the date of STATUS."""
    problems = []
    for version, date in releases.items():
        stated = [(number, read_date) for number, name, read_date in rows if name == version]
        if len(stated) != 1:
            problems.append(f"{page}: {len(stated)} lines for the release {version}, expected one dated {date}")
        problems += [f"{page}:{number}: dates {version} '{read_date}', expected '{date}' as in {STATUS}"
                     for number, read_date in stated if read_date != date]
    return problems


def roadmap_rows(text: str) -> list[tuple[int, str, str]]:
    """The `| date | Version X.Y.Z ... |` rows of the delivered table of the roadmap."""
    matches = [(number, re.match(rf"\|([^|]*)\|\s*Version ({VERSION})(?![\w.-])", line))
               for number, line in section_lines(text, DELIVERED_SECTION)]
    return [(number, row.group(2), single_spaced(row.group(1))) for number, row in matches if row]


def readme_rows(text: str) -> list[tuple[int, str, str]]:
    """The `MINOS X.Y.Z ... publiée le <date> / ...` lines of the current state of the README."""
    matches = [(number, re.match(rf"MINOS ({VERSION})\s(?:.*publiée le ([^/]*))?", line))
               for number, line in section_lines(text, README_STATE_SECTION)]
    return [(number, row.group(1), single_spaced(row.group(2) or "")) for number, row in matches if row]


def user_pages() -> list[str]:
    """The README and the pages of docs/user/, without the notes of the published versions."""
    pages = sorted(path.relative_to(ROOT).as_posix() for path in (ROOT / USER_DOCS).rglob("*.md"))
    return [README, *(page for page in pages if not page.startswith(f"{USER_DOCS}/{RELEASE_NOTES}/"))]


def frozen_versions(page: str, text: str) -> list[str]:
    return [f"{page}:{text.count(chr(10), 0, match.start()) + 1}: freezes the version "
            f"{match.group(1) or match.group(2)}, expected <version>" for match in FROZEN_VERSION.finditer(text)]


def validate_latest_release() -> None:
    """The welcome pages follow the releases of STATUS. Not proven: that STATUS knows the last published tag."""
    releases = published_releases(read(STATUS))
    latest = max(releases, key=version_key)
    welcome = {page: read(page) for page in (README, PRODUCTION_INSTALL)}

    problems = [problem for page, text in welcome.items()
                for problem in presentation_problems(page, text, latest, releases[latest])]
    literal_gate.check(LATEST_RULE, not problems, "; ".join(problems))
    problems = [problem for page, text in welcome.items()
                for problem in other_release_titles(page, text, latest, releases)]
    literal_gate.check(TITLE_RULE, not problems, "; ".join(problems))
    problems = [problem for page, text in welcome.items()
                for problem in stale_announcements(page, text, latest, releases)]
    literal_gate.check(ANNOUNCED_RULE, not problems, "; ".join(problems))
    problems = (date_problems(ROADMAP, releases, roadmap_rows(read(ROADMAP)))
                + date_problems(README, releases, readme_rows(welcome[README])))
    literal_gate.check(DATES_RULE, not problems, "; ".join(problems))
    problems = [problem for page in user_pages() for problem in frozen_versions(page, read(page))]
    literal_gate.check(FROZEN_RULE, not problems, "; ".join(problems))


def _latest() -> tuple[str, str]:
    """The latest release and its date on disk: the mutations below follow the next release without an edit."""
    releases = published_releases((ROOT / STATUS).read_text(encoding="utf-8"))
    version = max(releases, key=version_key)
    return version, releases[version]


def _replace(old: str, new: str):
    return lambda content: content.replace(old, new)


def _names(*fragments: str):
    return lambda: fragments


def _appended(page: str, text: str, *fragments: str) -> tuple:
    """The mutation of ``page`` that adds the line ``text``, refused with the number of that line."""
    def names() -> tuple[str, ...]:
        last = len((ROOT / page).read_text(encoding="utf-8").rstrip().splitlines())
        return (f"{page}:{last + 1}: ", *fragments)
    return page, _append(text), names


def _stale_announcement(page: str, start: str) -> tuple:
    """The mutation of ``page`` whose line that begins with ``start`` still announces the release 1.0.1."""
    def names() -> tuple[str, ...]:
        lines = (ROOT / page).read_text(encoding="utf-8").splitlines()
        number = next(number for number, line in enumerate(lines, start=1) if line.startswith(start))
        return f"{page}:{number}: ", "announces 1.0.1", f"expected {_latest()[0]}"
    return (page, lambda text: re.sub(rf"(?m)^({re.escape(start)}\D*){VERSION}", r"\g<1>1.0.1", text, count=1), names)


def _stale_page(page: str) -> list:
    """Mutations of a welcome page that loses the version, the date, then the note of the latest release."""
    return [
        (page, lambda text: re.sub(rf"(?<!/){re.escape(_latest()[0])}", "", text),
         lambda: (f"{page}: does not name the version", _latest()[0])),
        (page, lambda text: text.replace(_latest()[1], ""),
         lambda: (f"{page}: no line names the version with its date", *_latest())),
        (page, lambda text: text.replace(f"{RELEASE_NOTES}/{_latest()[0]}.md)", f"{RELEASE_NOTES}/)"),
         lambda: (f"{page}: no link to", _latest()[0])),
    ]


NEW_RELEASES = "\n\n".join(f"## Release {version}\n\nElle a été publiée le **2 janvier 2099**."
                           for version in ("99.10.0", "99.9.0"))
ROADMAP_120 = "| 31 août 2026 | Version 1.2.0 |"
README_120 = "publiée le 31 août 2026"
STRUCTURED_MUTATIONS.update({
    STATUS_RULE: [
        (STATUS, _replace("## Release ", "## Version "), _names(f"{STATUS}: no release found")),
        (STATUS, _replace("a été publiée le **31 août 2026**", "est publiée"),
         _names(STATUS, "no publication date for the release 1.2.0")),
        (STATUS, _append("## Release 1.2.0\n\nElle a été publiée le **31 août 2026**."),
         _names(STATUS, "a second section for the release 1.2.0")),
        (STATUS, _replace("## Release 1.2.0", "## Release 1.2"), _names(STATUS, "'## Release 1.2'")),
        _appended(STATUS, "## Release MINOS 1.4.0", "'## Release MINOS 1.4.0'"),
    ],
    LATEST_RULE: [
        *_stale_page(README),
        *_stale_page(PRODUCTION_INSTALL),
        # Versions compare as numbers: 99.10.0 follows 99.9.0.
        (STATUS, _append(NEW_RELEASES), _names(README, PRODUCTION_INSTALL, "latest release 99.10.0")),
    ],
    TITLE_RULE: [
        _appended(README, "## Installation Windows 1.0.1", "a title names 1.0.1"),
        _appended(PRODUCTION_INSTALL, "## 15. Release 1.0.1 — publiée", "a title names 1.0.1"),
    ],
    ANNOUNCED_RULE: [
        _stale_announcement(README, "La dernière release est la"),
        _stale_announcement(README, "- dernière release ("),
        _appended(PRODUCTION_INSTALL, "La dernière release est la 1.0.1.", "announces 1.0.1"),
    ],
    DATES_RULE: [
        (ROADMAP, _replace(ROADMAP_120, ROADMAP_120.replace("31", "30")),
         _names(ROADMAP, "1.2.0", "'30 août 2026'", "'31 août 2026'")),
        (README, _replace(README_120, README_120.replace("31", "30")),
         _names(README, "1.2.0", "'30 août 2026'", "'31 août 2026'")),
        (ROADMAP, lambda text: re.sub(r"(?m)^\|[^|\n]*\| Version 1\.3\.0.*\n", "", text),
         _names(f"{ROADMAP}: 0 lines for the release 1.3.0")),
        (ROADMAP, lambda text: re.sub(r"(?m)^(\|[^|\n]*\| Version 1\.3\.0.*\n)", r"\1\1", text),
         _names(f"{ROADMAP}: 2 lines for the release 1.3.0")),
    ],
    FROZEN_RULE: [
        _appended(page, frozen, f"freezes the version {version}")
        for page, frozen, version in (
            ("docs/user/installation.md", ".\\build.ps1 -Version 1.1.0", "1.1.0"),
            ("docs/user/cli.md", ".\\build.ps1 -Version '1.1.0'", "1.1.0"),
            ("docs/user/installation.md", "- construit le reactor avec `-Drevision=1.1.0` ;", "1.1.0"),
            (PRODUCTION_INSTALL, "$Version = '1.0.1'", "1.0.1"),
            ("docs/user/mcp.md", "target\\dist\\MINOS-1.1.0-windows-x64-setup.exe", "1.1.0"),
            (README, "minos-1.1.0-windows-x64.zip", "1.1.0"),
        )
    ],
})


# Going back to an earlier version: the conditions live in one section of the installation guide, and the arc42 page of
# the cross-cutting concepts leads to it. Not proven: that these conditions are the ones of the code.
ARC42 = "docs/architecture/arc42"
CONCEPTS = f"{ARC42}/08-concepts-transverses.md"
ROLLBACK_HEADING = "## 13 bis. Revenir à une version antérieure"
ROLLBACK_LINK = "](../../user/production-installation.md#13-bis-revenir-à-une-version-antérieure)"
# Each datum the section has to name: a line of the section holds all the words.
ROLLBACK_DATA = (("PostgreSQL", "sauvegarde"), ("snapshot",), ("index sémantique",))
ROLLBACK_PROMISE = re.compile(r"[\s`*>]+".join(("revenir", "au", "JAR", "précédent", "suffit")), re.IGNORECASE)

ROLLBACK_SECTION_RULE = "the installation guide has one rollback section"
ROLLBACK_DATA_RULE = "the rollback section names each persisted datum"
ROLLBACK_PROMISE_RULE = "arc42 does not promise a rollback without conditions"

# The arc42 pages read against the code; each header says when. The list is closed: 06 and 10 are not in it.
REVIEWED_PAGES = tuple(f"{ARC42}/{name}.md" for name in (
    "01-introduction-objectifs", "02-contraintes", "03-contexte-perimetre", "04-strategie-solution",
    "07-vue-deploiement", "08-concepts-transverses", "12-glossaire",
))
REVIEW_START = "> Relu contre le code"
REVIEW_LINE = re.compile(rf"{REVIEW_START} le (\d{{4}}-\d{{2}}-\d{{2}}), commit [0-9a-f]{{7,40}}\.")
REVIEW_FORM = f"'{REVIEW_START} le AAAA-MM-JJ, commit <7 à 40 chiffres hexadécimaux>.'"
REVIEW_RULE = "reviewed arc42 pages date their review"


def rollback_section(guide: str) -> list[tuple[int, str]]:
    """Numbered lines of the rollback section, bounded by real titles: a `## ` line of a code block is an example."""
    found = titles(guide)
    start = next((number for number, title in found if title.rstrip() == ROLLBACK_HEADING), None)
    if start is None:
        return []
    lines = list(enumerate(guide.splitlines(), start=1))
    end = next((number for number, title in found if number > start and title.startswith("## ")), len(lines) + 1)
    return lines[start:end - 1]


def missing_rollback_data(section: list[tuple[int, str]]) -> list[str]:
    lines = [single_spaced(line).casefold() for _, line in section]
    return [" + ".join(words) for words in ROLLBACK_DATA
            if not any(all(word.casefold() in line for word in words) for line in lines)]


def validate_rollback_conditions() -> None:
    guide = read(PRODUCTION_INSTALL)
    headings = [number for number, title in titles(guide) if title.rstrip() == ROLLBACK_HEADING]
    literal_gate.check(ROLLBACK_SECTION_RULE, len(headings) == 1,
                       f"{PRODUCTION_INSTALL}{f':{headings[-1]}' if headings else ''}: {len(headings)} sections "
                       f"'{ROLLBACK_HEADING}', expected one")
    missing = missing_rollback_data(rollback_section(guide))
    literal_gate.check(ROLLBACK_DATA_RULE, not missing,
                       f"{PRODUCTION_INSTALL}:{headings[0]}: no line of the section '{ROLLBACK_HEADING}' names: "
                       f"{', '.join(missing)}")

    concepts = read(CONCEPTS)
    promises = [concepts.count("\n", 0, match.start()) + 1 for match in ROLLBACK_PROMISE.finditer(concepts)]
    literal_gate.check(ROLLBACK_PROMISE_RULE, not promises,
                       f"{CONCEPTS}:{promises[0] if promises else 0}: promises that going back to the previous JAR is "
                       f"enough, expected a link to '{ROLLBACK_HEADING}'")
    require(CONCEPTS, concepts, ROLLBACK_LINK)


def is_review_line(line: str) -> bool:
    match = REVIEW_LINE.fullmatch(line.rstrip())
    try:
        return match is not None and bool(datetime.date.fromisoformat(match.group(1)))
    except ValueError:
        return False


def review_problems(page: str, text: str) -> list[str]:
    """What is wrong with the review line of ``page``: one is expected, before the first `## ` title."""
    lines = text.splitlines()
    header = next((index for index, line in enumerate(lines) if line.startswith("## ")), len(lines))
    stated = [(number, line) for number, line in enumerate(lines[:header], start=1) if line.startswith(REVIEW_START)]
    if len(stated) != 1:
        return [f"{page}: {len(stated)} review lines in the header, expected one: {REVIEW_FORM}"]
    return [f"{page}:{number}: read '{line}', expected {REVIEW_FORM}"
            for number, line in stated if not is_review_line(line)]


def validate_reviewed_pages() -> None:
    """The review line says when a page was read; it does not prove that the page is right."""
    problems = [problem for page in REVIEWED_PAGES for problem in review_problems(page, read(page))]
    literal_gate.check(REVIEW_RULE, not problems, "; ".join(problems))


def _line_of(page: str, start: str) -> int:
    lines = (ROOT / page).read_text(encoding="utf-8").splitlines()
    return next(number for number, line in enumerate(lines, start=1) if line.startswith(start))


def _in_rollback_section(edit):
    """A mutation of the guide that applies ``edit`` to the lines of the rollback section alone."""
    def mutate(guide: str) -> str:
        lines = guide.split("\n")
        for number, line in rollback_section(guide):
            lines[number - 1] = edit(line)
        return "\n".join(lines)
    return mutate


def _forgotten_datum(word: str, named: str) -> tuple:
    """The rollback section no longer holds ``word``; the rest of the guide still does."""
    return (PRODUCTION_INSTALL, _in_rollback_section(lambda line: re.sub(re.escape(word), "", line, flags=re.IGNORECASE)),
            lambda: (f"{PRODUCTION_INSTALL}:{_line_of(PRODUCTION_INSTALL, ROLLBACK_HEADING)}: ", f"names: {named}"))


def _example_before_empty_section(guide: str) -> str:
    """The whole section shown in a code block, then the real one without its text."""
    example = "\n".join(["~~~~text", ROLLBACK_HEADING, *(line for _, line in rollback_section(guide)), "~~~~", ""])
    return _in_rollback_section(lambda line: "")(guide).replace(ROLLBACK_HEADING, f"{example}\n{ROLLBACK_HEADING}", 1)


def accepted_cases() -> int:
    """A `## ` line of a code block does not end the rollback section: the data named after it still count."""
    guide = (ROOT / PRODUCTION_INSTALL).read_text(encoding="utf-8")
    shown = guide.replace(ROLLBACK_HEADING, f"{ROLLBACK_HEADING}\n\n```text\n## Exemple\n```", 1)
    missing = missing_rollback_data(rollback_section(shown))
    if shown == guide or missing:
        print(f"ACCEPTED CASE FAILED: {PRODUCTION_INSTALL}: a title shown in a code block of the section "
              f"'{ROLLBACK_HEADING}' hides: {', '.join(missing)}", file=sys.stderr)
        return 1
    return 0


def _bad_review(page: str, edit) -> tuple:
    return (page, lambda text: re.sub(rf"(?m)^{REVIEW_START}.*$", lambda match: edit(match.group()), text),
            lambda: (f"{page}:{_line_of(page, REVIEW_START)}: read ", REVIEW_FORM))


STRUCTURED_MUTATIONS.update({
    ROLLBACK_SECTION_RULE: [
        (PRODUCTION_INSTALL, _replace(ROLLBACK_HEADING, "## 13 bis. Autre sujet"),
         _names(f"{PRODUCTION_INSTALL}: 0 sections", ROLLBACK_HEADING)),
        _appended(PRODUCTION_INSTALL, ROLLBACK_HEADING, "2 sections"),
        # A title shown in a code block is an example, not the section.
        (PRODUCTION_INSTALL, _replace(ROLLBACK_HEADING, f"```text\n{ROLLBACK_HEADING}\n```"),
         _names(f"{PRODUCTION_INSTALL}: 0 sections")),
    ],
    ROLLBACK_DATA_RULE: [
        _forgotten_datum("PostgreSQL", "PostgreSQL + sauvegarde"),
        _forgotten_datum("sauvegarde", "PostgreSQL + sauvegarde"),
        _forgotten_datum("snapshot", "snapshot"),
        _forgotten_datum("index sémantique", "index sémantique"),
        (PRODUCTION_INSTALL, _example_before_empty_section,
         _names("names: " + ", ".join(" + ".join(words) for words in ROLLBACK_DATA))),
    ],
    ROLLBACK_PROMISE_RULE: [
        _appended(CONCEPTS, "- Rollback : revenir au JAR précédent suffit.", "previous JAR"),
        _appended(CONCEPTS, "Pour annuler, **revenir** au JAR\n  précédent suffit.", "previous JAR"),
    ],
    REVIEW_RULE: [
        *((page, lambda text: re.sub(rf"(?m)^{REVIEW_START}.*\n", "", text),
           _names(f"{page}: 0 review lines in the header")) for page in REVIEWED_PAGES),
        _bad_review(REVIEWED_PAGES[0], lambda line: line.partition(", commit")[0] + "."),
        _bad_review(REVIEWED_PAGES[1], lambda line: re.sub(r"\d{4}-\d{2}-\d{2}", "2026-13-40", line)),
        _bad_review(REVIEWED_PAGES[2], lambda line: re.sub(r"commit \w+", "commit abc123", line)),
        (CONCEPTS, lambda text: re.sub(rf"(?m)^({REVIEW_START}.*)$", r"\1\n\1", text),
         _names(f"{CONCEPTS}: 2 review lines in the header")),
        # Below the header, the line does not date the page.
        (CONCEPTS, lambda text: re.sub(rf"(?ms)^({REVIEW_START}[^\n]*\n)(.*)", r"\2\1", text),
         _names(f"{CONCEPTS}: 0 review lines in the header")),
    ],
})


# State documents that fall behind: a transitional risk status, a cited workflow that is gone, a project state dated
# before its own latest section, a sprint board without its section in an audit follow-up. Not proven: that the prose
# is true, nor that a section says what the sprint delivered.
ACTIVE_RISKS_SECTION = "## Risques actifs / résiduels"
TRANSIENT_STATUS = re.compile(r"en\s+qualification|en\s+cours", re.IGNORECASE)
WORKFLOW_DIRECTORY = ".github/workflows"
# A workflow is cited by a `.yml` file name, or by the quoted name that follows the word "workflow".
CITED_WORKFLOW = re.compile(r"\b[Ww]orkflows?\s+(?:`([^`\n]+)`|«\s*([^»\n]+?)\s*»)|(?<![\w.-])([\w-][\w.-]*\.yml)\b")
WORKFLOW_NAME = re.compile(r"(?m)^name:[ \t]*['\"]?(.*?)['\"]?[ \t]*$")
MONTHS = ("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre",
          "décembre")
WRITTEN_DATE = re.compile(rf"(?<![\d-])(\d{{4}}-\d{{2}}-\d{{2}})(?![\d-])|\b(1er|\d{{1,2}}) ({'|'.join(MONTHS)}) (\d{{4}})\b",
                          re.IGNORECASE)
HEADER_DATE = "mis à jour le "
AUDITS = "docs/project/audits"
SPRINTS = "docs/project/sprints"
SPRINT_BOARD = re.compile(r"SPR-(\d+)")
SPRINT_SECTION = re.compile(r"(?m)^## Sprint (\d+)\b")

RISK_TABLE_RULE = "the active risk table is readable"
RISK_STATUS_RULE = "no active risk keeps a transitional status"
WORKFLOW_RULE = "workflows cited by the risk register exist"
STATE_DATE_RULE = "the project state is not dated before its latest section"
SPRINT_RULE = "the audit follow-up names every sprint that has a board"


def table_cells(line: str) -> list[str]:
    return [cell.strip() for cell in re.split(r"(?<!\\)\|", line.strip())[1:-1]]


def active_risk_statuses(register: str) -> list[tuple[int, str, str]] | None:
    """(line, reference, status) of each active risk; None when the table cannot be read."""
    rows = [(number, table_cells(line)) for number, line in section_lines(register, ACTIVE_RISKS_SECTION)
            if line.startswith("|")]
    if len(rows) < 3 or "Statut" not in rows[0][1]:
        return None
    header, risks = rows[0][1], rows[2:]
    if any(len(cells) != len(header) or not cells[0].startswith("R-") for _, cells in risks):
        return None
    column = header.index("Statut")
    return [(number, cells[0], cells[column]) for number, cells in risks]


def missing_workflows(register: str) -> list[str]:
    files = sorted((literal_gate.root() / WORKFLOW_DIRECTORY).glob("*.yml"))
    contents = {path.name: read(f"{WORKFLOW_DIRECTORY}/{path.name}") for path in files}
    names = {name for content in contents.values() for name in WORKFLOW_NAME.findall(content)}
    problems = []
    for match in CITED_WORKFLOW.finditer(register):
        cited = next(group for group in match.groups() if group).strip()
        known = cited.rpartition("/")[2] in contents if cited.endswith(".yml") else cited in names
        if not known:
            line = register.count("\n", 0, match.start()) + 1
            problems.append(f"{RISK_REGISTER}:{line}: cites the workflow '{cited}', absent from {WORKFLOW_DIRECTORY}/")
    return problems


def validate_risk_register() -> None:
    register = read(RISK_REGISTER)
    statuses = active_risk_statuses(register)
    literal_gate.check(RISK_TABLE_RULE, statuses is not None,
                       f"{RISK_REGISTER}: the table of the section '{ACTIVE_RISKS_SECTION}' cannot be read: expected a "
                       "header with a 'Statut' column and one full row per risk")
    transient = [f"{RISK_REGISTER}:{number}: {reference} keeps the transitional status '{status}'"
                 for number, reference, status in statuses if TRANSIENT_STATUS.search(status)]
    literal_gate.check(RISK_STATUS_RULE, not transient, "; ".join(transient))
    missing = missing_workflows(register)
    literal_gate.check(WORKFLOW_RULE, not missing, "; ".join(missing))


def written_dates(text: str) -> list[tuple[datetime.date, str]]:
    """The dates of ``text``, written `AAAA-MM-JJ` or `J mois AAAA`; an impossible date is ignored."""
    found = []
    for match in WRITTEN_DATE.finditer(text):
        iso, day, month, year = match.groups()
        try:
            date = (datetime.date.fromisoformat(iso) if iso else
                    datetime.date(int(year), MONTHS.index(month.casefold()) + 1, int(day.removesuffix("er"))))
        except ValueError:
            continue
        found.append((date, match.group()))
    return found


def header_date(status: str) -> tuple[datetime.date, str] | None:
    """The date written after « mis à jour le » before the first `## ` title."""
    header = status.split("\n## ", 1)[0].replace("*", "").replace("\u00a0", " ")
    _, found, after = header.partition(HEADER_DATE)
    match = WRITTEN_DATE.match(after) if found else None
    return next(iter(written_dates(match.group())), None) if match else None


def validate_state_date() -> None:
    status = read(STATUS)
    stated = header_date(status)
    later = [] if stated is None else [
        f"{STATUS}:{number}: the header says '{stated[1]}', before '{written}' of the title '{title.rstrip()}'"
        for number, title in titles(status) if title.startswith("## ")
        for date, written in written_dates(title) if date > stated[0]]
    literal_gate.check(STATE_DATE_RULE, stated is not None and not later,
                       "; ".join(later) if later else
                       f"{STATUS}: no date after '{HEADER_DATE.strip()}' before the first section")


def validate_sprint_sections() -> None:
    root = literal_gate.root()
    boards = sorted(int(match.group(1)) for path in (root / SPRINTS).iterdir()
                    if path.is_dir() and (match := SPRINT_BOARD.fullmatch(path.name)))
    followups = sorted(path.relative_to(root).as_posix() for path in (root / AUDITS).rglob("SUIVI.md"))
    sections = {int(number) for followup in followups for number in SPRINT_SECTION.findall(read(followup))}
    missing = [f"SPR-{number}" for number in boards if number not in sections]
    literal_gate.check(SPRINT_RULE, bool(boards) and not missing,
                       f"{AUDITS}: no section '## Sprint <n>' in a SUIVI.md for: {', '.join(missing)}" if missing
                       else f"{SPRINTS}: no sprint board found")


AUDIT_FOLLOWUP = "docs/project/audits/2026-11-15/SUIVI.md"


def _risk_row(status: str) -> tuple:
    """A mutation that adds an active risk with ``status`` above R-04."""
    row = f"| R-99 | Essai | Faible | Faible | Faible | {status} | Aucune. |\n"
    return (RISK_REGISTER, _replace("| R-04 |", f"{row}| R-04 |"),
            lambda: (f"{RISK_REGISTER}:{_line_of(RISK_REGISTER, '| R-04 ')}: ", "R-99", status))


def _later_title(title: str) -> tuple:
    def names() -> tuple[str, ...]:
        return header_date((ROOT / STATUS).read_text(encoding="utf-8"))[1], "2099", title
    return STATUS, _append(title), names


STRUCTURED_MUTATIONS.update({
    RISK_TABLE_RULE: [
        (RISK_REGISTER, _replace(ACTIVE_RISKS_SECTION, "## Autres risques")),
        (RISK_REGISTER, _replace("| Statut |", "| Situation |")),
        (RISK_REGISTER, _replace("| R-04 |", "| R-04 | colonne en trop |")),
    ],
    RISK_STATUS_RULE: [_risk_row("Remédiation en qualification"), _risk_row("Traitement en cours")],
    WORKFLOW_RULE: [
        _appended(RISK_REGISTER, "Le workflow `Post-228 Hardening Invariants` joue ces tests.",
                  "'Post-228 Hardening Invariants'"),
        _appended(RISK_REGISTER, "Voir `disparu.yml`.", "'disparu.yml'"),
    ],
    STATE_DATE_RULE: [
        _later_title("## Étude du 25 décembre 2099"),
        _later_title("## Étude (2099-12-25)"),
        (STATUS, _replace(HEADER_DATE, "revu le "), _names(f"{STATUS}: no date after")),
    ],
    SPRINT_RULE: [
        (AUDIT_FOLLOWUP, _replace("## Sprint 30 ", "## Bilan 30 "), _names("SPR-30")),
        (AUDIT_FOLLOWUP, _replace("## Sprint 30 ", "## Sprint 3 "), _names("SPR-30")),
    ],
})


def validate_ci_contracts() -> None:
    workflow = read(PR_WORKFLOW)
    require_sandbox_qualification_on_every_verify(workflow)
    require_regex(PR_WORKFLOW, workflow, r"(?m)^\s*push:\s*$", "push qualification trigger")
    require_all(PR_WORKFLOW, workflow, (
        "branches: [main]", "Dependency vulnerability gate",
        "google/osv-scanner-action", "fail-on-vuln: true",
        "-Dminos.postgresql.tests.required=true",
        "--skip-scope m30-postgresql-pgvector",
    ))

    jacoco = read(JACOCO_CHECKER)
    require_all(JACOCO_CHECKER, jacoco, (
        "through M30", "m29-backend-routing", "m30-storage-backend-selection",
        "m30-postgresql-pgvector",
    ))

    intellij = read(INTELLIJ_WORKFLOW)
    require_regex(INTELLIJ_WORKFLOW, intellij, r"(?m)^\s*push:\s*$", "IntelliJ push trigger")
    require_all(INTELLIJ_WORKFLOW, intellij, (
        "branches: [main]", "Checkout exact candidate", "buildPlugin",
        "verifyPluginProjectConfiguration", "verifyPluginStructure", "verifyPlugin",
    ))

    release = read(RELEASE_WORKFLOW)
    require(RELEASE_WORKFLOW, release, "workflow_dispatch")
    forbid(RELEASE_WORKFLOW, release, "pull_request:")
    require_all(RELEASE_WORKFLOW, release, (
        "Preflight exact ref and immutable tag", "git ls-remote --tags", "already exists on origin",
        "IntelliJ Plugin Verifier", "verifyPlugin", "Set up Java 21 for MINOS release",
        "publish-windows-release.ps1", "TargetCommit $env:TARGET_COMMIT",
    ))


def validate_installer_contract() -> None:
    installer = read(INSTALLER)
    require_all(INSTALLER, installer, (
        "Standard — recommandé", "Avancée", "MCP natif Windows — recommandé",
        "MCP Docker — isolation renforcée", "Ne pas configurer maintenant",
        "GitHub Copilot — JetBrains / IntelliJ", "GitHub Copilot CLI",
        "Claude CLI / Claude Code", "Claude Desktop", "OpenAI Codex CLI", "OpenAI Codex Desktop",
        "Résumé de l''installation", "Composants gérés par MINOS",
        "PostgreSQL/pgvector Docker", "Ollama Docker", "aucun fallback silencieux",
    ))

    detector = read(CLIENT_DETECTOR)
    require_all(CLIENT_DETECTOR, detector, (
        "CopilotJetBrains", "CopilotCli", "ClaudeCode", "ClaudeDesktop",
        "CodexCli", "CodexDesktop", "Test-VsCodeCopilotShim",
    ))


def validate_intellij_launcher_path() -> None:
    r"""MINOS-AUD-H10: the launcher path the plugin documentation proposes must exist in a standard install.

    The installer installs into ``{localappdata}\Programs\MINOS`` and the distribution writes ``minos.cmd`` at
    its root (no ``bin`` folder): a documented path under ``Programs\MINOS\bin`` names a file that is never there.
    """
    installer = read(INSTALLER)
    require(INSTALLER, installer, r"DefaultDirName={localappdata}\Programs\MINOS")
    distribution = read(WINDOWS_DISTRIBUTION)
    require(WINDOWS_DISTRIBUTION, distribution, "(Join-Path $Distribution 'minos.cmd')")
    doc = read(INTELLIJ_DOC)
    forbid(INTELLIJ_DOC, doc, r"Programs\MINOS\bin\minos.cmd")
    require(INTELLIJ_DOC, doc, r"AppData\Local\Programs\MINOS\minos.cmd")


def evaluate() -> str:
    """Assert the facts of the gate; return its success message. Reads no command line (see the M28 extension)."""
    validators = (
        validate_current_state,
        validate_release_documentation,
        validate_security_and_storage,
        validate_ci_contracts,
        validate_branch_model_documents,
        validate_installer_contract,
        validate_intellij_launcher_path,
        validate_latest_release,
        validate_rollback_conditions,
        validate_reviewed_pages,
        validate_risk_register,
        validate_state_date,
        validate_sprint_sections,
    )
    for validator in validators:
        validator()
    return "MINOS CURRENT DOCUMENTATION CONSISTENCY SUCCESS"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=(__doc__ or "").splitlines()[0])
    parser.add_argument("--self-test", action="store_true",
                        help="refuse one in-memory mutation per asserted fact, then exit")
    if parser.parse_args(argv).self_test:
        return literal_gate.self_test(ROOT, evaluate, STRUCTURED_MUTATIONS) or accepted_cases()
    return literal_gate.run(ROOT, evaluate, FAILURE_PREFIX)


if __name__ == "__main__":
    raise SystemExit(main())
