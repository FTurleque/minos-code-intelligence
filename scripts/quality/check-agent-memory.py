#!/usr/bin/env python3
"""Fail when the versioned memory of an agent holds anything but lasting lessons (AUD-QUA-23).

`.claude/agent-memory/<agent>/` is shared by every workstation, and its index `MEMORY.md` is loaded at each session of
the agent: a dated state of work written there enters the context as a fact long after it stopped being true. The state
of work belongs to the follow-up of the current audit (`SUIVI.md`) and to OpenSpec.

Rules:

1. `.claude/agent-memory` holds at least one agent folder and no file of its own; each agent folder has its `MEMORY.md`.
2. Every other file of an agent folder is a `.md` file. It starts with a header closed by `---` made of `name`,
   `description` and `metadata`, whose `type` is `feedback` or `reference`. The types `project` (state of work) and
   `user` (personal data) of the agent's own memory format are refused, and so is a file or folder named after them
   (`project_x.md`). The header is read line by line: a line or a value YAML would read otherwise must be quoted.
3. The index and the files agree: each file is linked exactly once by a `- [title](file)` entry of `MEMORY.md`, each
   link names an existing file, and no link is written outside of such an entry.
4. The gate and its self-test are steps of the `invariants` job of `.github/workflows/pr-ci.yml`, with no `if:`
   (`gate_cli.find_ci_wiring_violations`).

What this gate does not prove: that the text of a lesson or of the index is true, or that it holds no state of work
under an admitted type. The review reads it.

`--root` points the gate at another tree (default: this repository).
Self-test: scripts/quality/test_check_agent_memory.py.
"""
from __future__ import annotations

import re
import sys
from collections import Counter
from collections.abc import Collection
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - after the script's directory is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
LABEL = "AGENT MEMORY"

MEMORY = ".claude/agent-memory"
INDEX = "MEMORY.md"
ADMITTED_TYPES = ("feedback", "reference")
REFUSED_NAME = re.compile(r"(?:project|user)[_-]", re.IGNORECASE)
HEADER = re.compile(r"\A---\n(?P<fields>.*?)^---$", re.DOTALL | re.MULTILINE)
HEADER_LINE = re.compile(r"(?P<nested>  )?(?P<key>[A-Za-z_]+):(?: (?P<value>.*))?")
HEADER_KEYS = {"name", "description", "metadata"}
QUOTED = re.compile(r"""(?:"[^"\\]*"|'[^']*')""")
# A plain value YAML reads as something else than its text: a mapping, a comment, or a first character with a meaning.
SPECIAL_VALUE = re.compile(r":(?:\s|$)|\s#|^[\[{&*!|>%@`\"'#]")
LINK = re.compile(r"\[[^\]]+\]\((?P<file>[^)]+)\)")
INDEX_ENTRY = re.compile(r"- \[[^\]]+\]\([^)]+\)")
CI_STEPS = ("scripts/quality/check-agent-memory.py", "scripts/quality/test_check_agent_memory.py")


def header_fields(header: str) -> tuple[dict[str, str], str | None]:
    """The fields of a header (`metadata.type` for a nested one) and why it is refused, or None."""
    fields: dict[str, str] = {}
    parent = ""
    for line in header.splitlines():
        match = HEADER_LINE.fullmatch(line)
        if match is None:
            return fields, f"has a header line that is not `key: value`: {line!a}"
        value = (match["value"] or "").strip()
        if not QUOTED.fullmatch(value) and SPECIAL_VALUE.search(value):
            return fields, f"has a header value to write between quotes: {line!a}"
        if not match["nested"]:
            parent = match["key"]
        key = f"{parent}.{match['key']}" if match["nested"] else parent
        if key in fields:
            return fields, f"gives `{key}` twice in its header"
        if "." not in key and key not in HEADER_KEYS:
            return fields, f"has an unexpected `{key}` in its header"
        fields[key] = value.strip("\"'")
    return fields, None


def header_problem(text: str) -> str | None:
    """Why the header of a memory is refused, or None."""
    header = HEADER.match(text)
    if header is None:
        return "has no header closed by `---`"
    fields, problem = header_fields(header["fields"])
    if problem:
        return problem
    for field in ("name", "description", "metadata.type"):
        if not fields.get(field):
            return f"has no `{field}` in its header"
    kind = fields["metadata.type"]
    if kind not in ADMITTED_TYPES:
        return (f"has type `{kind}`, expected one of {', '.join(ADMITTED_TYPES)}: "
                "a state of work belongs to the follow-up of the audit, not to the shared memory")
    return None


def memory_problem(path: Path, relative: str) -> str | None:
    """Why a memory file is refused, or None."""
    if path.suffix != ".md":
        return "is not a `.md` file"
    if any(REFUSED_NAME.match(part) for part in relative.split("/")):
        return "is named after a state of work or a person: only lasting lessons are shared"
    try:
        return header_problem(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError) as error:
        return f"is not readable as UTF-8 ({type(error).__name__})"


def index_problems(index: Path, memories: Collection[str]) -> list[str]:
    """What keeps the index of an agent from linking each of its memories once, and nothing else."""
    if not index.is_file():
        return ["not found: the agent would load none of its lessons"]
    try:
        text = index.read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError) as error:
        return [f"is not readable as UTF-8 ({type(error).__name__})"]
    entries = Counter(match["file"] for match in LINK.finditer(text))
    return ([f"has a link outside of a `- [title](file)` entry: {line!a}"
             for line in text.splitlines() if LINK.search(line) and not INDEX_ENTRY.match(line)]
            + [f"links {memory} {entries[memory]} times, expected once" for memory in memories if entries[memory] != 1]
            + [f"links {entry}, which does not exist" for entry in entries if entry not in memories])


def check_agent(root: Path, folder: Path) -> tuple[list[str], int]:
    """(failures, number of memories) of one agent folder."""
    name = folder.relative_to(root).as_posix()
    memories = {path.relative_to(folder).as_posix(): path for path in sorted(folder.rglob("*"))
                if path.is_file() and path != folder / INDEX}
    failures = [f"{name}/{relative} {problem}" for relative, path in memories.items()
                if (problem := memory_problem(path, relative))]
    failures += [f"{name}/{INDEX} {problem}" for problem in index_problems(folder / INDEX, memories)]
    return failures, len(memories)


def check(root: Path) -> tuple[list[str], int, int]:
    """(failures, number of agents, number of memories)."""
    failures = gate_cli.find_ci_wiring_violations(root, CI_STEPS)
    memory = root / MEMORY
    entries = sorted(memory.iterdir()) if memory.is_dir() else []
    failures += [f"{MEMORY}/{path.name} belongs to no agent folder: no index links it" for path in entries if not path.is_dir()]
    folders = [path for path in entries if path.is_dir()]
    if not folders:
        return [*failures, f"{MEMORY} holds no agent memory: nothing would be checked"], 0, 0
    total = 0
    for folder in folders:
        agent_failures, memories = check_agent(root, folder)
        failures += agent_failures
        total += memories
    return failures, len(folders), total


def success(agents: int, memories: int) -> str:
    return f"Agent memory OK: {memories} lasting lesson(s) indexed for {agents} agent(s)"


def main() -> int:
    return gate_cli.run(__doc__, DEFAULT_ROOT, check, LABEL, success)


if __name__ == "__main__":
    raise SystemExit(main())
