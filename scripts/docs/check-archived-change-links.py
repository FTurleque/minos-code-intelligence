#!/usr/bin/env python3
"""Refuse a broken relative link in the archived OpenSpec changes.

`openspec archive` moves `openspec/changes/<name>/` one level down, to `openspec/changes/archive/<date>-<name>/`,
without touching the links: a relative link that was valid before the move is broken after it. Rules, on every
Markdown file under `openspec/changes/archive/`:

1. The target of every relative link (inline link, image, reference definition) names an existing file or directory
   of the repository, case included: the verdict is the same on Windows and Linux. A target that starts with `/` is
   read from the repository root, as GitHub does. Only `/` separates directories.
2. Fenced code blocks, code spans, URLs and pure anchors (`#section`) are not relative links.
3. A link whose target is gone for good is tolerated only by an entry of TOLERATED_LINKS with its reason; an entry
   without a reason, or that matches no broken link, is refused: the list only shrinks.
4. A missing archive directory, or one without any Markdown file, is a failure.
5. The gate and its self-test run in the `invariants` job of the PR workflow.

What this gate does not prove: that an anchor exists in the target file, that the target says what the link
announces, or that a target present on this machine is tracked by Git. Files are read line by line: a code span that
wraps onto another line and an indented code block are still read as text. HTML links are not read.

Self-test: scripts/docs/test_check_archived_change_links.py.
"""
from __future__ import annotations

import os
import posixpath
import re
import sys
from collections.abc import Iterator, Mapping
from pathlib import Path, PurePosixPath
from urllib.parse import unquote

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "quality"))
import gate_cli  # noqa: E402 - after scripts/quality is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
ARCHIVE = "openspec/changes/archive"
CI_STEPS = ("scripts/docs/check-archived-change-links.py", "scripts/docs/test_check_archived_change_links.py")

# (file relative to the repository root, link target as written) -> why the target is gone.
TOLERATED_LINKS: dict[tuple[str, str], str] = {}

# An opening fence, possibly the first line of a list item. Backticks after the fence make it a code span instead.
FENCE = re.compile(r"^[\s>]*(?:(?:[-*+]|\d+[.)])\s+)*(`{3,}(?=[^`]*$)|~{3,})")
CODE_SPAN = re.compile(r"(?<!`)(`+)(?!`).+?(?<!`)\1(?!`)")
INLINE_LINK = re.compile(r"\]\(\s*(<[^>]*>|[^)\s]+)")
# Only a title may follow the target; `[^1]: ...` is a footnote.
REFERENCE_DEFINITION = re.compile(r"""^\s{0,3}\[[^\]^][^\]]*\]:\s*(<[^>]*>|\S+)\s*(?:["'(].*)?$""")
# `design.md:42` and `C:/x` look like a URL scheme; they are broken links, not URLs.
NOT_RELATIVE = re.compile(r"^(?:[A-Za-z][A-Za-z0-9+-]+:|//|#)")


def text_lines(text: str) -> Iterator[tuple[int, str]]:
    """Numbered lines outside the fenced code blocks, with the code spans blanked."""
    fence = ""
    for number, line in enumerate(text.splitlines(), start=1):
        if fence:
            content = line.strip(" \t>")
            if content.startswith(fence) and not content.strip(fence[0]):
                fence = ""
        elif match := FENCE.match(line):
            fence = match.group(1)
        else:
            yield number, CODE_SPAN.sub("code", line)


def relative_links(text: str) -> list[tuple[int, str]]:
    """The relative link targets of a Markdown text, as (line number, target as written)."""
    found = []
    for number, line in text_lines(text):
        for target in INLINE_LINK.findall(line) + REFERENCE_DEFINITION.findall(line):
            target = target.strip("<>")
            if target and not NOT_RELATIVE.match(target):
                found.append((number, target))
    return found


def target_exists(root: Path, directory: Path, target: str) -> bool:
    """Whether ``target``, written in a file of ``directory``, names a path of the repository, case included."""
    file_part = unquote(target.split("#", 1)[0])
    base = "" if file_part.startswith("/") else directory.relative_to(root).as_posix()
    # POSIX rules on every system: a backslash is not a separator, so `..\docs` is refused on Windows too.
    relative = posixpath.normpath(posixpath.join(base, file_part.lstrip("/")))
    current = root
    # A `..` left by a target above the root is in no listing, so it is refused like any missing name.
    for part in PurePosixPath(relative).parts:
        if not current.is_dir() or part not in os.listdir(current):
            return False
        current /= part
    return True


def broken_link_message(root: Path, directory: Path, label: str, target: str) -> str:
    deeper = f"../{target}"
    advice = f"; the file sits one level deeper once archived: write `{deeper}`" if target_exists(root, directory, deeper) else ""
    return f"{label}: broken relative link `{target}`{advice}"


def check(root: Path, tolerated: Mapping[tuple[str, str], str] | None = None) -> tuple[list[str], int, int]:
    """The failures, then the number of Markdown files and of relative links read."""
    root = root.resolve()
    tolerated = TOLERATED_LINKS if tolerated is None else tolerated
    failures = gate_cli.find_ci_wiring_violations(root, CI_STEPS)
    files = sorted((root / ARCHIVE).rglob("*.md"))
    if not files:
        failures.append(f"no Markdown file under {ARCHIVE}: nothing was checked")
    links = 0
    used: set[tuple[str, str]] = set()
    for path in files:
        name = path.relative_to(root).as_posix()
        for number, target in relative_links(path.read_text(encoding="utf-8")):
            links += 1
            if target_exists(root, path.parent, target):
                continue
            if (name, target) in tolerated:
                used.add((name, target))
            else:
                failures.append(broken_link_message(root, path.parent, f"{name}:{number}", target))
    for entry, reason in tolerated.items():
        if not reason.strip():
            failures.append(f"TOLERATED_LINKS: {entry} has no reason")
        if entry not in used:
            failures.append(f"TOLERATED_LINKS: {entry} matches no broken link: remove the entry")
    return failures, len(files), links


def main() -> int:
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8", errors="backslashreplace")
    return gate_cli.run(__doc__, DEFAULT_ROOT, check, "ARCHIVED CHANGE LINKS",
                        lambda files, links: f"Archived change links consistent: {links} relative link(s) in "
                                             f"{files} Markdown file(s).")


if __name__ == "__main__":
    sys.exit(main())
