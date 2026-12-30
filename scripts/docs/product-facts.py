#!/usr/bin/env python3
"""Generate/check mechanically verifiable MINOS product facts from source code, documented settings included.

The hand-written public reference is compared to the same sources: the commands of the CLI guide, the numbers of MCP tools
and the exit codes. With ``--check``, each command and MCP tool added since the latest release is announced in the notes of
the next version."""

from __future__ import annotations

import argparse
import importlib.util
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CATALOGUE = "docs/developer/generated/product-facts.md"
OUTPUT = ROOT / CATALOGUE

# Lines of the CLI help that are not commands: a closed list, any other line must be read as a command.
USAGE_LINE = "Usage: minos <command> [arguments]"
CLOSING_LINE = "Run `minos <command> --help` for command options."
SECTION_TITLE = re.compile(r"[A-Z][^:]*:")
EXIT_CODES_TITLE = "Exit codes:"
EXIT_CODE_LINE = re.compile(r"[0-9]+ {2,}[^ ].*")
COMMAND_LINE = re.compile(r"([a-z][a-z0-9-]*(?: [a-z][a-z0-9-]*)?) {2,}[^ ].*")

# Settings of the Java code: what the user page documents, or a closed list of internal names, each with its reason.
CONFIGURATION_PAGE = "docs/user/configuration.md"
CONFIGURATION_FILE = "minos.properties"
PROPERTY_NAME = r"minos\.[A-Za-z0-9][A-Za-z0-9.-]*"
SETTING_NAME = rf"{PROPERTY_NAME}|MINOS_[A-Z0-9_]+"
# A property is read wherever its whole literal stands. A variable is not: most `MINOS_...` literals are codes.
SETTING_DECLARATION = re.compile(
    rf'"(?P<property>{PROPERTY_NAME})"'
    r'|\b(?:static\s+final|final\s+static)\s+String\s+\w+\s*=\s*"(?P<constant>MINOS_[A-Z0-9_]+)"\s*;'
    r'|\bget(?:env|Property)\s*\(\s*"(?P<read>MINOS_[A-Z0-9_]+)"'
    r'|"(?P<token>MINOS_[A-Z0-9_]+_TOKEN)"')
# A Java literal is matched before a comment, so that `//` inside a string does not open one.
JAVA_LITERAL_OR_COMMENT = re.compile(
    r'(?P<literal>"""(?:\\.|[^\\])*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\')|/\*.*?\*/|//[^\n]*', re.S)
# In the page: a name, preceded by `-D` at most, and the `<` that opens the free part of a family of variables.
DOCUMENTED_SETTING = re.compile(rf"(?:(?<=-D)|(?<![\w.]))(?P<name>{SETTING_NAME})(?P<family><)?")
INTERNAL_SETTINGS = {
    "minos.tools.platform": "replaces the detected platform in tests",
    "MINOS_EXPLORER_CONTAINER_LISTEN": "set by the Compose file of the explorer, refused outside a container",
    "MINOS_RUNTIME_LOCATION": "set by the Docker image: a fact about the launcher, not a choice",
    "minos.runtime.location": "property form of MINOS_RUNTIME_LOCATION",
    "MINOS_MCP_SCRATCH_SIZE": "read by Compose; the code only names it in a message",
    "MINOS_PROVIDES_CODE_LOCAL_SIGNALS_NEXUS_OWNS_GLOBAL_RANKING_SELECTION_AND_MULTI_SOURCE_BUDGET":
        "sentence of the NEXUS contract, not a setting",
}

# The public reference written by hand, and the sources it is compared to.
CLI_SOURCE = "minos-cli/src/main/java/com/minos/cli/MinosCli.java"
IDE_SOURCE = "minos-cli/src/main/java/com/minos/cli/command/IdeIntelligenceCommand.java"
EXIT_CODES_SOURCE = "minos-cli/src/main/java/com/minos/cli/support/CliExitCodes.java"
CLI_GUIDE = "docs/user/cli.md"
SURFACES_GUIDE = "docs/developer/public-surfaces.md"
# The documents whose numbers of tools must be current: a closed list of files and directories, then what it leaves out.
CURRENT_DOCUMENTS = ("README.md", "docs/user", "docs/developer", "docs/architecture", "docs/project/governance")
NOT_CURRENT = re.compile(r"docs/user/release-notes/[0-9].*|docs/developer/generated/.*|docs/architecture/adr/.*")
# `36 tools`, `**36** outils`, `36 read-only MCP tools`; not `M27 tools`, where the digits belong to a name.
WORD_GAP = r"[*_`]*\s[\s*_`]*"
TOOL_NUMBER = re.compile(
    rf"(?<![^\W_])(?P<number>[0-9]+){WORD_GAP}(?:(?:MCP|read-only){WORD_GAP})*(?:tools|outils)\b", re.I)

# The notes that announce what the catalogue gained since the latest release, and the sections of the catalogue compared.
RELEASE_NOTES = "docs/user/release-notes"
UNRELEASED_NOTES = f"{RELEASE_NOTES}/unreleased.md"
ANNOUNCED_SECTIONS = ("## Catalogue MCP", "## Commandes CLI")


def load_script(relative: str):
    """The module of a script of the repository whose file name is not a Python identifier."""
    path = ROOT / relative
    name = path.stem.replace("-", "_")
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


markdown = load_script("scripts/docs/check-capability-dossiers.py")
mcp_catalogue = load_script("scripts/quality/mcp_catalogue.py")
current_docs = load_script("scripts/docs/check-current-docs.py")


def read(relative: str, root: Path = ROOT) -> str:
    path = root / relative
    if not path.is_file():
        raise RuntimeError(f"missing {relative}")
    return path.read_text(encoding="utf-8")


def require(pattern: str, text: str, label: str, flags: int = 0) -> str:
    match = re.search(pattern, text, flags)
    if not match:
        raise RuntimeError(f"cannot derive {label}")
    return match.group(1)


def cli_commands(source: str) -> list[str]:
    usage = require(
        r'private static final String USAGE = """(.*?)"""\.stripTrailing\(\);',
        source,
        "CLI usage",
        re.S,
    )
    commands: list[str] = []
    section = ""
    for raw in usage.splitlines():
        line = raw.strip()
        if not line or line in (USAGE_LINE, CLOSING_LINE):
            continue
        if SECTION_TITLE.fullmatch(line):
            section = line
            continue
        if section == EXIT_CODES_TITLE and EXIT_CODE_LINE.fullmatch(line):
            continue
        match = COMMAND_LINE.fullmatch(line)
        if not match:
            raise RuntimeError(
                f"cannot read this line of the CLI help, expected 'name', two spaces or more, 'description': {line}")
        commands.append(match.group(1))
    return commands


def enum_values(source: str, enum_name: str) -> list[str]:
    body = require(
        rf"public enum {re.escape(enum_name)}\s*\{{(.*?);",
        source,
        f"{enum_name} values",
        re.S,
    )
    values = [value.lower() for value in re.findall(r"\b([A-Z][A-Z0-9_]*)\b", body)]
    if not values:
        raise RuntimeError(f"cannot derive values for {enum_name}")
    return values


def qualified_descriptor_methods(source: str) -> list[str]:
    """Derive the current provider order from the authoritative qualified catalog methods."""
    methods: list[str] = []
    for catalog in ("regressionReplayProviders", "qualifiedProviders"):
        body = require(
            rf"public static List<IndexerProvider> {catalog}\(\) \{{(.*?)\n    \}}",
            source,
            catalog,
            re.S,
        )
        for method in re.findall(r"provider\((\w+)\(\)", body):
            if method not in methods:
                methods.append(method)
    if len(methods) != 7:
        raise RuntimeError(f"qualified provider catalog must expose 7 providers, derived={methods}")
    return methods


def resolve_string(source: str, raw_value: str, label: str) -> str:
    value = raw_value.strip()
    if value.startswith('"') and value.endswith('"'):
        return value.strip('"')
    return require(
        rf'public static final String {re.escape(value)}\s*=\s*"([^"]+)"',
        source,
        label,
    )


def provider_facts(source: str) -> list[tuple[str, str, str, list[str], list[str]]]:
    facts: list[tuple[str, str, str, list[str], list[str]]] = []
    for method in qualified_descriptor_methods(source):
        block = require(
            rf"public static IndexerDescriptor {method}\(\) \{{(.*?)\n    \}}",
            source,
            method,
            re.S,
        )
        descriptor = re.search(r"new IndexerDescriptor\(\s*([^,]+),\s*([^,]+),", block, re.S)
        if not descriptor:
            raise RuntimeError(f"cannot derive provider descriptor for {method}")
        provider_id = resolve_string(source, descriptor.group(1), f"provider id for {method}")
        provider_version = resolve_string(source, descriptor.group(2), f"provider version for {method}")
        qualification = require(
            r"IndexerQualification\.([A-Z0-9_]+)", block, f"provider qualification for {method}")
        languages = sorted(set(re.findall(r"Language\.([A-Z0-9_]+)", block)))
        capabilities = sorted(set(re.findall(r"IndexerCapability\.([A-Z0-9_]+)", block)))
        facts.append((provider_id, provider_version, qualification, languages, capabilities))
    return facts


def check_authoritative_documentation() -> None:
    """Reject stale mutable prose that contradicts authoritative release/security facts."""
    status = read("docs/project/governance/STATUS.md")
    roadmap = read("docs/project/governance/ROADMAP.md")
    risk_register = read("docs/architecture/risks/register.md")
    readme = read("README.md")
    production = read("docs/user/production-installation.md")

    check_release_101_note(status, read("docs/user/release-notes/1.0.1.md"))
    # Audit 2026-09, constat A1 : les primitives #98 existent mais la qualification « code non
    # fiable » est refusée, et depuis l'ADR 0041 (2026-09-26) elle l'est PAR DÉCISION : le quota
    # d'écriture reste supervisé, jamais présenté comme OS_ENFORCED. STATUS doit exposer ce fait
    # exact et citer la décision ; l'ancienne revendication « QUALIFIÉE » est obsolète.
    if ("#98 sandbox OS réelle" not in status or "primitives **implémentées**" not in status
            or "qualification code non fiable **refusée**" not in status):
        raise RuntimeError("STATUS no longer exposes the authoritative #98 sandbox qualification fact")
    if "IMPLÉMENTÉE + QUALIFIÉE" in status:
        raise RuntimeError("stale #98 qualification claim in docs/project/governance/STATUS.md (audit 2026-09, A1)")
    if "ADR 0041" not in status:
        raise RuntimeError("STATUS must cite ADR 0041: the #98 refusal is a decision, not a pending defect")
    check_sandbox_claims_match_the_code()

    current_docs = {
        "docs/project/governance/STATUS.md": status,
        "docs/project/governance/ROADMAP.md": roadmap,
        "docs/architecture/risks/register.md": risk_register,
    }
    for path, text in current_docs.items():
        integrated_lines = [
            line for line in text.splitlines()
            if "#227" in line and ("intégr" in line.casefold() or "merged" in line.casefold())
        ]
        if not integrated_lines:
            raise RuntimeError(f"{path} must expose PR #227 as integrated")
        for line in text.splitlines():
            lowered = line.casefold()
            if "#227" in line and ("non intégr" in lowered or "en qualification" in lowered):
                raise RuntimeError(f"stale PR #227 integration state in {path}: {line.strip()}")

    stale_markers = {
        "README.md": [
            "#98 sandbox OS worker réelle     🚧 OPEN",
            "L'issue **#98** reste ouverte",
            "qualifiée Linux + Windows",
            "currentOsBackendsFailClosedUntilStorageIsOsEnforced",
        ],
        "docs/user/production-installation.md": [
            "1.0.1` reste **NON PUBLIÉE**",
            "1.0.1 reste **NON PUBLIÉE**",
        ],
    }
    documents = {
        "README.md": readme,
        "docs/user/production-installation.md": production,
    }
    for path, markers in stale_markers.items():
        for marker in markers:
            if marker in documents[path]:
                raise RuntimeError(f"stale product fact in {path}: {marker}")

    # « qualifiée » n'est plus une formulation acceptée pour #98 : l'issue est fermée sur les
    # primitives, la qualification code non fiable est refusée par décision (ADR 0041).
    if not re.search(r"#98[^\n]*(?:CLOSED|fermée|completed)", readme, re.I):
        raise RuntimeError("README must expose #98 as closed on its primitives")
    if re.search(r"#98[^\n]*qualifiée", readme, re.I):
        raise RuntimeError("README must not present #98 as qualified for untrusted code (ADR 0041, A1)")
    if "ADR 0041" not in readme:
        raise RuntimeError("README sandbox section must cite ADR 0041 (closed by decision)")


def check_release_101_note(status: str, note: str) -> None:
    """The note of the release 1.0.1 carries the publication date and the commit that STATUS gives."""
    date = require(
        r"La release \*\*MINOS v1\.0\.1\*\* a été publiée le \*\*([^*]+)\*\*",
        status,
        "v1.0.1 publication date from STATUS",
    )
    commit = require(
        r"v1\.0\.1 → ([0-9a-f]{40})",
        status,
        "v1.0.1 immutable tag SHA from STATUS",
    )
    for expected in (f"**{date}**", f"v1.0.1 → {commit}"):
        if expected not in note:
            raise RuntimeError(f"docs/user/release-notes/1.0.1.md must expose the fact of STATUS: {expected}")


def check_sandbox_claims_match_the_code() -> None:
    """The documented untrusted-code requirement must be exactly what the code enforces.

    `WorkerResourceContainment.unmetRequirements()` requires OS_ENFORCED on the write quota
    (bytes and entries); the developer page once said "at least SUPERVISED_HARD_KILL", which was
    false. Both the code and the pages are checked, so neither can drift alone.
    """
    containment = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WorkerResourceContainment.java")
    unmet = require(
        r"public List<String> unmetRequirements\(\) \{(.*?)\n    \}", containment, "unmetRequirements body", re.S)
    for dimension in ("FILESYSTEM_WRITE_BYTES", "FILESYSTEM_WRITE_ENTRIES"):
        if f'requireOsEnforced(unmet, "{dimension}"' not in unmet:
            raise RuntimeError(f"untrusted-code qualification no longer requires OS_ENFORCED on {dimension}")
    qualification = read("minos-runtime-local/src/main/java/com/minos/runtime/local/sandbox/WorkerSandboxQualification.java")
    if '"WORKER_UNTRUSTED_CODE_CLOSED_BY_DECISION_ADR_0041"' not in qualification:
        raise RuntimeError("WorkerSandboxQualification must carry the ADR 0041 decision limitation")

    disposition = read("docs/developer/remote-worker-sandbox-disposition.md")
    if "au minimum `SUPERVISED_HARD_KILL` sur le wall-clock, le quota d’écriture" in disposition:
        raise RuntimeError(
            "docs/developer/remote-worker-sandbox-disposition.md presents a supervised write quota as "
            "sufficient for untrusted code; the code requires OS_ENFORCED (A1, ADR 0041)")
    if "`OS_ENFORCED` sur le quota d’écriture (octets **et** nombre d’entrées)" not in disposition:
        raise RuntimeError("remote-worker-sandbox-disposition.md must state the OS_ENFORCED write-quota requirement")
    if "## Backends qualifiés" in disposition:
        raise RuntimeError("remote-worker-sandbox-disposition.md must not title the integrated backends as qualified")
    if "ADR 0041" not in disposition:
        raise RuntimeError("remote-worker-sandbox-disposition.md must cite ADR 0041")
    # V30 : les backends intégrés ne sont pas « la » sandbox qualifiée du plan remote worker.
    if "exige une sandbox OS explicitement qualifiée (Bubblewrap+cgroup v2 délégué, ou AppContainer)" in disposition:
        raise RuntimeError(
            "remote-worker-sandbox-disposition.md presents Bubblewrap/AppContainer as the qualified "
            "remote-worker sandbox; both are rejected for untrusted code by decision (ADR 0041, V30)")

    remote_indexing = read("docs/user/remote-indexing.md")
    for stale in ("n’atteignent pas encore cette qualification", "n’est pas encore un quota stockage"):
        if stale in remote_indexing:
            raise RuntimeError(f"docs/user/remote-indexing.md presents the refusal as pending, not decided: {stale}")
    if "ADR 0041" not in remote_indexing:
        raise RuntimeError("docs/user/remote-indexing.md must cite ADR 0041")
    # V30 : les prérequis Linux servent l'indexation locale gérée et ne rouvrent pas remote index ;
    # le message de refus dépend de la cause, il ne cite un backend écarté que par décision.
    for stale in ("Sans elles, MINOS reste fail-closed sur `remote index`",
                  "avec un message qui cite le backend écarté et les codes exacts des dimensions non OS-enforced"):
        if stale in remote_indexing:
            raise RuntimeError(f"docs/user/remote-indexing.md claims more than the refusal causes allow: {stale}")
    if "ne rouvrent pas `remote index`" not in remote_indexing:
        raise RuntimeError(
            "docs/user/remote-indexing.md must say that the Linux operator prerequisites do not reopen "
            "remote index (closed by decision, ADR 0041)")
    cli_doc = read("docs/user/cli.md")
    if "qui cite le backend écarté et les dimensions manquantes, et" in cli_doc:
        raise RuntimeError("docs/user/cli.md presents the decision-only refusal message as the only one (V30)")


def check_architecture_doc_version(maven_version: str) -> None:
    """The architecture README states its own version in prose; keep it from drifting behind the
    Maven reactor version (the source of truth) the way it did until MINOS 1.1.0-SNAPSHOT."""
    architecture_readme = read("docs/architecture/README.md")
    declared = require(
        r"Version : ([0-9]+\.[0-9]+\.[0-9]+(?:-SNAPSHOT)?)",
        architecture_readme,
        "docs/architecture/README.md declared version",
    )
    if declared != maven_version:
        raise RuntimeError(
            f"docs/architecture/README.md declares version {declared} but pom.xml <revision> is "
            f"{maven_version} -- update the architecture README header")


def declared_settings(root: Path) -> dict[str, str]:
    """Each setting name that the main code of the Maven modules declares, with the first file that declares it."""
    declared: dict[str, str] = {}
    modules = re.findall(r"<module>([^<]+)</module>", (root / "pom.xml").read_text(encoding="utf-8"))
    sources = (path.relative_to(root).as_posix()
               for module in modules for path in (root / module / "src/main/java").rglob("*.java"))
    for relative in sorted(sources):
        code = JAVA_LITERAL_OR_COMMENT.sub(
            lambda match: match["literal"] or " ", (root / relative).read_text(encoding="utf-8"))
        for match in SETTING_DECLARATION.finditer(code):
            name = match["property"] or match["constant"] or match["read"] or match["token"]
            if name != CONFIGURATION_FILE:
                declared.setdefault(name, relative)
    return declared


def documented_settings(page: str, declared: dict[str, str]) -> set[str]:
    """Each setting name of the page; a family `NAME_<...>` stands for the declared `NAME_`, else for `NAME`."""
    names: set[str] = set()
    for match in DOCUMENTED_SETTING.finditer(re.sub(r"<!--.*?-->", " ", page, flags=re.S)):
        name = match["name"].rstrip(".-")
        if match["family"] and name not in declared and name.removesuffix("_") in declared:
            name = name.removesuffix("_")
        if name != CONFIGURATION_FILE:
            names.add(name)
    return names


def check_settings(root: Path, internal: dict[str, str]) -> None:
    """Every declared setting is documented or internal, never both, and neither list names another setting."""
    page = root / CONFIGURATION_PAGE
    if not page.is_file():
        raise RuntimeError(f"missing {CONFIGURATION_PAGE}")
    declared = declared_settings(root)
    if not declared:
        raise RuntimeError("no setting found in the Java sources: the declarations are no longer readable")
    documented = documented_settings(page.read_text(encoding="utf-8"), declared)
    failures = [f"{CONFIGURATION_PAGE} does not document {name}, declared by {declared[name]}"
                for name in sorted(declared.keys() - documented - internal.keys())]
    failures += [f"{CONFIGURATION_PAGE} names {name}, which the code does not declare"
                 for name in sorted(documented - declared.keys())]
    failures += [f"{name} is an exception that the code no longer declares"
                 for name in sorted(internal.keys() - declared.keys())]
    failures += [f"{name} is both an exception and documented in {CONFIGURATION_PAGE}"
                 for name in sorted(internal.keys() & documented)]
    if failures:
        raise RuntimeError("settings: " + "\n - ".join(["the page and the code differ", *failures]))


def mcp_tool_names(source: str) -> list[str]:
    declared = int(require(r"TOOL_COUNT\s*=\s*(\d+)", source, "MCP tool count"))
    names = re.findall(r'tool\("([^"]+)"', source)
    if len(names) != declared:
        raise RuntimeError(f"MCP TOOL_COUNT={declared} but {len(names)} tool specifications were derived")
    return names


def mcp_source(root: Path) -> str:
    """The text of every file of the MCP catalogue, the families in the published order."""
    return mcp_catalogue.joined(mcp_catalogue.sources(lambda relative: read(relative, root), root))


def ide_operations(source: str) -> list[str]:
    """The operations that the help of `ide` lists: the lines under `Operations:`, up to an empty line or the end."""
    usage = require(r'private static final String USAGE = """(.*?)"""', source, "help of ide", re.S)
    operations: list[str] = []
    for line in require(r"\n *Operations:\n(.*?)(?:\n *\n|\Z)", usage, "operations of the help of ide", re.S).splitlines():
        if not line.strip():
            continue
        match = re.match(r"\s*([a-z][a-z0-9-]*)(?: |$)", line)
        if not match:
            raise RuntimeError(f"cannot read this operation of the help of ide, expected 'name <arguments>': {line.strip()}")
        operations.append(match.group(1))
    if not operations:
        raise RuntimeError(f"no operation in the help of ide, {IDE_SOURCE}")
    return operations


def shown_code(page: str) -> list[str]:
    """The lines of the code blocks and the code spans of a Markdown page, single-spaced, without its HTML comments."""
    text = re.sub(r"<!--.*?-->", " ", page, flags=re.S)
    lines = [content for _, content, kind in markdown.classified_lines(text.splitlines()) if kind == markdown.INSIDE]
    return [" ".join(code.split()) for code in (*lines, *(span for _, span in markdown.code_spans(text)))]


def absent_names(codes: list[str], names: list[str]) -> list[str]:
    """Each name that none of the single-spaced ``codes`` starts with; `minos` or `minos.cmd` may precede it."""
    shown = [re.sub(r"^minos(?:\.cmd)? ", "", code) + " " for code in codes]
    return [name for name in names if not any(code.startswith(f"{name} ") for code in shown)]


def guide_failures(page: str, commands: list[str]) -> list[str]:
    """Each command that no code of the guide starts with."""
    return [f"{CLI_GUIDE} does not show `{command}`: write its syntax, given by `minos {command.split()[0]} --help`, "
            "at the start of a line of a code block or between backticks"
            for command in absent_names(shown_code(page), commands)]


def current_documents(root: Path) -> list[str]:
    documents: list[str] = []
    for name in CURRENT_DOCUMENTS:
        paths = [root / name] if (root / name).is_file() else (root / name).rglob("*.md")
        found = sorted(relative for relative in (path.relative_to(root).as_posix() for path in paths)
                       if not NOT_CURRENT.fullmatch(relative))
        if not found:
            raise RuntimeError(f"no current document in {name}: correct CURRENT_DOCUMENTS if it moved")
        documents += found
    return documents


def tool_number_failures(root: Path, count: int) -> list[str]:
    """Each number of tools of a current document that is not the number of the catalogue."""
    failures: list[str] = []
    for document in current_documents(root):
        text = read(document, root)
        failures += [f"{document}:{text.count(chr(10), 0, match.start()) + 1} announces {match['number']} tools, the MCP "
                     f"catalogue has {count}: remove the number and link to {CATALOGUE}, or write {count}; "
                     "write the number of a subset in letters"
                     for match in TOOL_NUMBER.finditer(text) if int(match["number"]) != count]
    return failures


def declared_exit_codes(source: str) -> set[int]:
    code = JAVA_LITERAL_OR_COMMENT.sub(lambda match: match["literal"] or " ", source)
    values = re.findall(r"public\s+(?:static\s+final|final\s+static)\s+int\s+\w+\s*=\s*([^;]*?)\s*;", code)
    if not values or not all(value.isdecimal() for value in values):
        raise RuntimeError(f"cannot read the exit codes of {EXIT_CODES_SOURCE}, expected 'public static final int NAME = 0;'")
    return {int(value) for value in values}


def listed_exit_codes(page: str) -> set[int]:
    block = require(r"^Codes de sortie stables\s*:\s*\n```\w*\n(.*?)^```", page,
                    f"exit codes of {SURFACES_GUIDE}, expected a code block after 'Codes de sortie stables :'", re.S | re.M)
    lines = [line for line in block.splitlines() if line.strip()]
    codes = [re.match(r"([0-9]+)\s+\S", line) for line in lines]
    if not lines or not all(codes):
        raise RuntimeError(f"cannot read the exit codes of {SURFACES_GUIDE}, expected 'code description' on each line")
    return {int(code.group(1)) for code in codes}


def exit_code_failures(page: str, source: str) -> list[str]:
    declared, listed = declared_exit_codes(source), listed_exit_codes(page)
    return [f"{SURFACES_GUIDE} does not list the exit code {code}, declared by {EXIT_CODES_SOURCE}: "
            "add its line to the block 'Codes de sortie stables'" for code in sorted(declared - listed)] + [
            f"{SURFACES_GUIDE} lists the exit code {code}, which {EXIT_CODES_SOURCE} does not declare: "
            "remove its line" for code in sorted(listed - declared)]


def check_public_reference(root: Path) -> None:
    """The commands of the CLI guide, the numbers of MCP tools and the listed exit codes are those of the sources."""
    commands = cli_commands(read(CLI_SOURCE, root))
    commands += [f"ide {operation}" for operation in ide_operations(read(IDE_SOURCE, root))]
    failures = guide_failures(read(CLI_GUIDE, root), commands)
    failures += tool_number_failures(root, len(mcp_tool_names(mcp_source(root))))
    failures += exit_code_failures(read(SURFACES_GUIDE, root), read(EXIT_CODES_SOURCE, root))
    if failures:
        raise RuntimeError("public reference: " + "\n - ".join(["the pages and the sources differ", *failures]))


def catalogue_entries(catalogue: str, origin: str) -> list[str]:
    """The MCP tools, then the commands, that the text of a generated catalogue lists; ``origin`` names it in a refusal."""
    entries: list[str] = []
    for title in ANNOUNCED_SECTIONS:
        listed = [match.group(1) for line in markdown.section(catalogue, title) or []
                  if (match := re.fullmatch(r"- `([^`]+)`", line))]
        if not listed:
            raise RuntimeError(f"cannot read the entries of the section '{title}' of {origin}")
        entries += listed
    return entries


def git(root: Path, *arguments: str) -> str | None:
    """The output of a Git command in ``root``, or None when it fails."""
    try:
        result = subprocess.run(["git", *arguments], cwd=root, capture_output=True, encoding="utf-8")
    except FileNotFoundError as error:
        raise RuntimeError("git is not in the PATH: it reads the catalogue of the latest release") from error
    return result.stdout if result.returncode == 0 else None


def released_catalogue(root: Path, version: str) -> list[str]:
    """The entries of the catalogue at the tag of the release ``version``."""
    tag = f"refs/tags/v{version}"
    if git(root, "rev-parse", "--verify", "--quiet", f"{tag}^{{commit}}") is None:
        raise RuntimeError(f"cannot read the tag v{version} of the latest release in this clone: "
                           "run `git fetch --tags`, then this check again; if the tag does not exist yet, "
                           f"{current_docs.STATUS} names a release that is not published")
    catalogue = git(root, "show", f"{tag}:{CATALOGUE}")
    if catalogue is None:
        raise RuntimeError(f"cannot read {CATALOGUE} at the tag v{version}")
    return catalogue_entries(catalogue, f"{CATALOGUE} at the tag v{version}")


def next_notes(root: Path, latest: str) -> list[str]:
    """The notes of what follows the release ``latest``: the unreleased ones and those of any higher version, since the
    pull request of a release renames the first into the second before the tag exists."""
    return [f"{RELEASE_NOTES}/{path.name}" for path in sorted((root / RELEASE_NOTES).glob("*.md"))
            if path.name == Path(UNRELEASED_NOTES).name or re.fullmatch(current_docs.VERSION, path.stem)
            and current_docs.version_key(path.stem) > current_docs.version_key(latest)]


def check_announcements(root: Path, catalogue: str) -> None:
    """Every entry of ``catalogue`` that the latest release did not have is named, between backticks, in the next notes."""
    latest = max(current_docs.published_releases(read(current_docs.STATUS, root)), key=current_docs.version_key)
    released = released_catalogue(root, latest)
    added = [entry for entry in catalogue_entries(catalogue, CATALOGUE) if entry not in released]
    # An HTML comment is not published, and a code block shows an example: only a code span announces.
    texts = [re.sub(r"<!--.*?-->", " ", read(note, root), flags=re.S) for note in next_notes(root, latest)]
    announced = [" ".join(span.split()) for text in texts for _, span in markdown.code_spans(text)]
    failures = [f"`{entry}` is not in the release {latest} and no note announces it: name it between backticks in "
                f"{UNRELEASED_NOTES}" for entry in absent_names(announced, added)]
    if failures:
        raise RuntimeError("release notes: " + "\n - ".join(["an addition is not announced", *failures]))


def render() -> str:
    check_settings(ROOT, INTERNAL_SETTINGS)
    pom = read("pom.xml")
    api = read("minos-api/src/main/java/com/minos/api/MinosApi.java")
    symbol_formats_source = read("minos-application/src/main/java/com/minos/output/SymbolOutputFormat.java")
    architecture_formats_source = read("minos-cli/src/main/java/com/minos/cli/command/ArchitectureOutputFormat.java")
    providers = read("minos-provider-scip/src/main/java/com/minos/adapter/scip/ScipIndexerCatalog.java")

    version = require(r"<revision>([^<]+)</revision>", pom, "product version")
    api_version = require(r'CONTRACT_VERSION\s*=\s*"([^"]+)"', api, "API contract version")
    tool_names = mcp_tool_names(mcp_source(ROOT))
    commands = cli_commands(read(CLI_SOURCE))
    provider_values = provider_facts(providers)
    symbol_formats = enum_values(symbol_formats_source, "SymbolOutputFormat")
    architecture_formats = enum_values(architecture_formats_source, "ArchitectureOutputFormat")

    lines = [
        "# MINOS — Facts produit générés", "",
        "> Ce fichier est généré depuis les sources par `scripts/docs/product-facts.py`.",
        "> Ne pas modifier manuellement.", "",
        "## Versions", "", f"- version Maven : `{version}`", f"- contrat API Java : `v{api_version}`", "",
        "## Catalogue MCP", "", f"Nombre de tools : **{len(tool_names)}**", "",
    ]
    lines.extend(f"- `{name}`" for name in tool_names)
    lines.extend(["", "## Commandes CLI", ""])
    lines.extend(f"- `{command}`" for command in commands)
    lines.extend(["", "## Providers qualifiés", ""])
    for provider_id, provider_version, qualification, languages, capabilities in provider_values:
        lines.append(f"### `{provider_id}` `{provider_version}`")
        lines.append("")
        lines.append(f"Disposition : `{qualification}`")
        lines.append("")
        lines.append("Langages : " + ", ".join(f"`{value}`" for value in languages))
        lines.append("")
        lines.append("Capabilities : " + ", ".join(f"`{value}`" for value in capabilities))
        lines.append("")
    lines.extend([
        "## Formats calculables", "",
        "- formats symboles : " + ", ".join(f"`{value}`" for value in symbol_formats),
        "- formats architecture : " + ", ".join(f"`{value}`" for value in architecture_formats), "",
    ])
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="fail if generated facts are stale")
    args = parser.parse_args()
    try:
        expected = render()
        maven_version = require(r"<revision>([^<]+)</revision>", read("pom.xml"), "product version")
        check_authoritative_documentation()
        check_architecture_doc_version(maven_version)
        check_public_reference(ROOT)
        if args.check:
            check_announcements(ROOT, expected)
    except Exception as exception:
        print(f"PRODUCT FACTS ERROR: {exception}", file=sys.stderr)
        return 2
    if args.check:
        if not OUTPUT.is_file():
            print(f"PRODUCT FACTS ERROR: missing {OUTPUT.relative_to(ROOT)}", file=sys.stderr)
            return 1
        actual = OUTPUT.read_text(encoding="utf-8")
        if actual != expected:
            print("PRODUCT FACTS OUT OF DATE", file=sys.stderr)
            print("Run: python scripts/docs/product-facts.py", file=sys.stderr)
            return 1
        print("M15 PRODUCT FACTS CONSISTENCY SUCCESS")
        return 0
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(expected, encoding="utf-8")
    print(f"Generated {OUTPUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
