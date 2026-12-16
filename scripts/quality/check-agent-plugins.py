#!/usr/bin/env python3
"""Fail when a Claude Code plugin marketplace or plugin declared by .claude/settings.json is not pinned (AUD-SEC-17),
or when the reference version of the OpenSpec CLI is not one exact version (AUD-SEC-20).

Agent plugins (skills, agents, commands, hooks, MCP servers) run with the rights of whoever opens the repository and
trusts the folder. A marketplace that follows a branch changes the code they load without a pull request of this
repository; pinning it by commit makes every change of that code a reviewed diff of `.claude/settings.json`.

Rules:

1. `.claude/settings.json` exists, reads as UTF-8 JSON and is an object; `extraKnownMarketplaces` and
   `enabledPlugins`, when present, are objects (fail-closed: an unreadable file is a failure, never a pass).
2. Every entry of `extraKnownMarketplaces` has a `source` object of type `github` or `git` (the two marketplace
   source types that accept a commit) whose `ref` is a full 40-character lowercase commit SHA. A branch, a tag, an
   abbreviated or uppercase SHA, or no `ref` fails, naming the marketplace.
3. Every value of `enabledPlugins` is a boolean, every key is `<plugin>@<marketplace>`, and the marketplace is
   declared in `extraKnownMarketplaces`, whether the plugin is enabled (`true`) or not (`false`).
4. Every enabled plugin (`true`) is named between backticks in `docs/developer/ai-configuration.md` and in
   `docs/developer/supply-chain.md`; both pages exist. The documentation is the list of admitted plugins: there is
   no second list in this gate.
5. The gate and its self-test are steps of the `invariants` job of `.github/workflows/pr-ci.yml`, with no `if:`
   (`gate_cli.find_ci_wiring_violations`).
6. The section « CLI OpenSpec » of `docs/developer/supply-chain.md` writes `@fission-ai/openspec@X.Y.Z`, and
   `.claude/rules/openspec.md` writes `` `openspec` X.Y.Z ``: every version written is exact and all of them are equal.
   A missing page, section or rule, or one that writes no version, fails.

What this gate does not prove: that the pinned commit exists or was reviewed (the review goes with each pull request
that changes a `ref`), that a plugin entry of a marketplace with its own remote source is pinned (read in the
marketplace file at the pinned commit, not here), anything about plugins a contributor installs outside the
repository or about a shell write to `.claude/settings.json`, and the version of the OpenSpec CLI installed on a
workstation or the text of the skills it writes there (`.claude/hooks/session_start.py` warns about the version).

`--root` points the gate at another tree (default: this repository).
Self-test: scripts/quality/test_check_agent_plugins.py.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - after the script's directory is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
LABEL = "AGENT PLUGINS"

SETTINGS = ".claude/settings.json"
DOCUMENTATION_PAGES = ("docs/developer/ai-configuration.md", "docs/developer/supply-chain.md")
PINNABLE_SOURCE_TYPES = frozenset({"github", "git"})
FULL_COMMIT_SHA = re.compile(r"[0-9a-f]{40}")
OPENSPEC_RULE = ".claude/rules/openspec.md"
OPENSPEC_PAGE = DOCUMENTATION_PAGES[1]
OPENSPEC_SECTION = "CLI OpenSpec"
HEADING = re.compile(r"(?P<marks>#{1,6})\s+(?P<title>.*)")
OPENSPEC_PACKAGE_SPEC = re.compile(r"@fission-ai/openspec@(?P<spec>[^\s`\"'),;]+)")
OPENSPEC_RULE_SPEC = re.compile(r"`openspec`\s+(?P<spec>[\^~<>=v]*\d[\w.*+-]*|latest\b)")
EXACT_VERSION = re.compile(r"\d+\.\d+\.\d+")
PLUGIN_KEY = re.compile(r"^(?P<plugin>[^@\s]+)@(?P<marketplace>[^@\s]+)$")
CI_STEPS = ("scripts/quality/check-agent-plugins.py", "scripts/quality/test_check_agent_plugins.py")


def read_settings(root: Path) -> tuple[dict | None, list[str]]:
    """The settings object, or None with the reason it cannot be read."""
    path = root / SETTINGS
    if not path.is_file():
        return None, [f"{SETTINGS} not found"]
    try:
        settings = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as error:
        return None, [f"{SETTINGS} is not readable JSON ({type(error).__name__})"]
    if not isinstance(settings, dict):
        return None, [f"{SETTINGS} is not a JSON object"]
    return settings, []


def object_entry(settings: dict, key: str, failures: list[str]) -> dict:
    """The object under ``key`` (empty when absent); a value of another type is a failure."""
    value = settings.get(key, {})
    if isinstance(value, dict):
        return value
    failures.append(f"{SETTINGS}: `{key}` is not a JSON object")
    return {}


def check_marketplaces(marketplaces: dict) -> list[str]:
    failures: list[str] = []
    for name, entry in marketplaces.items():
        source = entry.get("source") if isinstance(entry, dict) else None
        if not isinstance(source, dict):
            failures.append(f"{SETTINGS}: marketplace `{name}` has no `source` object")
            continue
        source_type = source.get("source")
        if source_type not in PINNABLE_SOURCE_TYPES:
            failures.append(f"{SETTINGS}: marketplace `{name}` has source type {json.dumps(source_type)}, which cannot "
                            f"be pinned by commit (expected one of {sorted(PINNABLE_SOURCE_TYPES)})")
            continue
        ref = source.get("ref")
        if not isinstance(ref, str) or not FULL_COMMIT_SHA.fullmatch(ref):
            failures.append(f"{SETTINGS}: marketplace `{name}` is not pinned: `ref` must be a full 40-character "
                            f"lowercase commit SHA, found {json.dumps(ref)}")
    return failures


def check_plugins(root: Path, marketplaces: dict, plugins: dict) -> tuple[list[str], int]:
    failures: list[str] = []
    pages: dict[str, str | None] = {}
    for page in DOCUMENTATION_PAGES:
        path = root / page
        if path.is_file():
            pages[page] = path.read_text(encoding="utf-8")
        else:
            pages[page] = None
            failures.append(f"{page} not found: enabled agent plugins cannot be checked against it")
    documented = 0
    for key, value in plugins.items():
        if not isinstance(value, bool):
            failures.append(f"{SETTINGS}: enabled plugin `{key}` has value {json.dumps(value)}, expected true or false")
            continue
        match = PLUGIN_KEY.match(key)
        if match is None:
            failures.append(f"{SETTINGS}: enabled plugin `{key}` is not of the form <plugin>@<marketplace>")
            continue
        if match["marketplace"] not in marketplaces:
            failures.append(f"{SETTINGS}: enabled plugin `{key}` names marketplace `{match['marketplace']}`, "
                            f"which `extraKnownMarketplaces` does not declare")
            continue
        if not value:
            continue
        missing = [page for page, text in pages.items() if text is not None and f"`{key}`" not in text]
        for page in missing:
            failures.append(f"{page} does not name the enabled plugin `{key}` between backticks")
        if not missing and all(text is not None for text in pages.values()):
            documented += 1
    return failures, documented


def section_of(text: str, title: str) -> str | None:
    """The lines under the heading that holds ``title``, up to the next heading of its level or above; a `#` line
    inside a code block is no heading. None without such a heading."""
    collected: list[str] = []
    level = 0
    fenced = False
    for line in text.splitlines():
        fenced ^= line.lstrip().startswith("```")
        heading = None if fenced else HEADING.fullmatch(line)
        if heading and level and len(heading["marks"]) <= level:
            break
        if level:
            collected.append(line)
        elif heading and title in heading["title"]:
            level = len(heading["marks"])
    return "\n".join(collected) if level else None


def openspec_versions(root: Path, relative: str, pattern: re.Pattern[str], section: str | None,
                      expected: str) -> tuple[list[str], set[str]]:
    """(failures, exact versions) of the CLI written by ``pattern`` in a page, or in one of its sections."""
    path = root / relative
    if not path.is_file():
        return [f"{relative} not found: it must write the reference version of the OpenSpec CLI"], set()
    text = path.read_text(encoding="utf-8")
    if section is not None:
        text = section_of(text, section)
        if text is None:
            return [f"{relative} has no section « {section} »"], set()
    specs = {match["spec"].rstrip(".") for match in pattern.finditer(text)}
    if not specs:
        return [f"{relative} writes no version of the OpenSpec CLI (expected {expected})"], set()
    inexact = sorted(spec for spec in specs if not EXACT_VERSION.fullmatch(spec))
    failures = [f"{relative} writes `{spec}` for the OpenSpec CLI: an exact version X.Y.Z is required"
                for spec in inexact]
    return failures, specs - set(inexact)


def check_openspec_version(root: Path) -> list[str]:
    """Rule 6."""
    page_failures, page = openspec_versions(root, OPENSPEC_PAGE, OPENSPEC_PACKAGE_SPEC, OPENSPEC_SECTION,
                                            "`@fission-ai/openspec@X.Y.Z`")
    rule_failures, rule = openspec_versions(root, OPENSPEC_RULE, OPENSPEC_RULE_SPEC, None, "`openspec` X.Y.Z")
    failures = page_failures + rule_failures
    if page and rule and len(page | rule) > 1:
        failures.append(f"{OPENSPEC_PAGE} writes the OpenSpec CLI {', '.join(sorted(page))} and {OPENSPEC_RULE} writes "
                        f"{', '.join(sorted(rule))}: they must write the same single version")
    return failures


def check(root: Path) -> tuple[list[str], int, int]:
    failures = gate_cli.find_ci_wiring_violations(root, CI_STEPS) + check_openspec_version(root)
    settings, unreadable = read_settings(root)
    if settings is None:
        return failures + unreadable, 0, 0
    marketplaces = object_entry(settings, "extraKnownMarketplaces", failures)
    plugins = object_entry(settings, "enabledPlugins", failures)
    failures.extend(check_marketplaces(marketplaces))
    plugin_failures, documented = check_plugins(root, marketplaces, plugins)
    failures.extend(plugin_failures)
    return failures, len(marketplaces), documented


def success(marketplaces: int, plugins: int) -> str:
    return f"Agent plugins OK: {marketplaces} marketplace(s) pinned by commit, {plugins} enabled plugin(s) documented"


def main() -> int:
    return gate_cli.run(__doc__, DEFAULT_ROOT, check, LABEL, success)


if __name__ == "__main__":
    raise SystemExit(main())
