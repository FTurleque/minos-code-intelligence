#!/usr/bin/env python3
"""Refuse a broken relative link in the archived OpenSpec changes and in the current documents, anchors included.

`openspec archive` moves `openspec/changes/<name>/` one level down, to `openspec/changes/archive/<date>-<name>/`,
without touching the links: a relative link that was valid before the move is broken after it. A moved document or a
reworded heading breaks the links of the current documents in the same way.

Rules 1 to 4 read every Markdown file under `openspec/changes/archive/`:

1. The target of every relative link (inline link, image, reference definition) names an existing file or directory
   of the repository, case included: the verdict is the same on Windows and Linux. A target that starts with `/` is
   read from the repository root, as GitHub does. Only `/` separates directories.
2. Fenced code blocks, code spans, URLs and pure anchors (`#section`) are not relative links.
3. A link whose target is gone for good is tolerated only by an entry of TOLERATED_LINKS with its reason; an entry
   without a reason, or that matches no broken link, is refused: the list only shrinks.
4. A missing archive directory, or one without any Markdown file, is a failure.

Rule 5 reads the current documents: the Markdown files of `docs/` and `.claude/` tracked by Git, except
`docs/project/history/` and `docs/project/audits/`, which are history. Without a `.git` at the root, every file of the
tree is read, except the nested checkouts. Rules 1 and 2 hold there, except that a pure anchor is read; HTML comments
are not text; no broken link is tolerated. The anchor of a link to a Markdown file names a heading of that file, as
GitHub computes it (see `slug` and `anchors`), or an explicit HTML `id` or `name`. For any other target (`A.java#L12`),
only the file is checked. No current document, or a `git` that cannot list them, is a failure.

6. The gate and its self-test run in the `invariants` job of the PR workflow.

What this gate does not prove: that an anchor of an archived link exists, that the target says what the link announces,
or that a target present on this machine is tracked by Git. Files are read line by line: a code span that wraps onto
another line and an indented code block are still read as text. HTML links (`<a href>`) and a reference `[x][ref]`
without a definition are not read.

Self-test: scripts/docs/test_check_archived_change_links.py.
"""
from __future__ import annotations

import os
import posixpath
import re
import subprocess
import sys
import unicodedata
from collections import Counter
from collections.abc import Iterable, Iterator, Mapping
from html import unescape
from pathlib import Path, PurePosixPath
from urllib.parse import unquote

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "quality"))
import gate_cli  # noqa: E402 - after scripts/quality is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
ARCHIVE = "openspec/changes/archive"
CURRENT_DIRECTORIES = ("docs", ".claude")
HISTORY = ("docs/project/history/", "docs/project/audits/")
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

# A code span is matched first: a comment marker inside it is text.
CODE_SPAN_OR_COMMENT = re.compile(CODE_SPAN.pattern + r"|(?P<comment><!--.*?(?P<end>-->|$))")
ATX_HEADING = re.compile(r"^ {0,3}(?:> ?)*#{1,6}(?:[ \t]+(.*?))?(?:[ \t]+#+)?[ \t]*$")
SETEXT_UNDERLINE = re.compile(r"^ {0,3}(?:=+|-+)[ \t]*$")
EXPLICIT_ANCHOR = re.compile(r"""<[A-Za-z][^>]*?\s(?:id|name)\s*=\s*["']([^"']+)["']""")
IMAGE = re.compile(r"!\[[^\]]*\]\([^)]*\)")
LINK_LABEL = re.compile(r"\[([^\]]*)\](?:\([^)]*\)|\[[^\]]*\])")
HTML_TAG = re.compile(r"</?[A-Za-z][\w-]*(?:\s[^>]*)?/?>")
UNDERSCORE_EMPHASIS = re.compile(r"(?<![\w\\])(_{1,3})(?=\S)(.+?)(?<=[^\s\\])\1(?!\w)")
# The Unicode categories GitHub keeps in an anchor, besides the hyphen: letters, marks, digits and connectors.
ANCHOR_CATEGORIES = ("L", "M", "Nd", "Nl", "Pc")


def lines_outside_fences(text: str) -> Iterator[tuple[int, str]]:
    """Numbered lines outside the fenced code blocks."""
    fence = ""
    for number, line in enumerate(text.splitlines(), start=1):
        if fence:
            content = line.strip(" \t>")
            if content.startswith(fence) and not content.strip(fence[0]):
                fence = ""
        elif match := FENCE.match(line):
            fence = match.group(1)
        else:
            yield number, line


def lines_outside_comments(lines: Iterable[tuple[int, str]]) -> Iterator[tuple[int, str]]:
    """The same lines without their HTML comments, which may span several of them."""
    inside = False
    for number, line in lines:
        if inside:
            _, end, line = line.partition("-->")
            inside = not end
        inside = inside or any(match["comment"] and not match["end"] for match in CODE_SPAN_OR_COMMENT.finditer(line))
        yield number, CODE_SPAN_OR_COMMENT.sub(lambda match: "" if match["comment"] else match[0], line)


def link_targets(lines: Iterable[tuple[int, str]]) -> Iterator[tuple[int, str]]:
    """The link targets outside the code spans, as (line number, target as written)."""
    for number, line in lines:
        line = CODE_SPAN.sub("code", line)
        for target in INLINE_LINK.findall(line) + REFERENCE_DEFINITION.findall(line):
            if target := target.strip("<>"):
                yield number, target


def relative_links(text: str) -> list[tuple[int, str]]:
    """The relative link targets of a Markdown text, pure anchors excluded."""
    return [(number, target) for number, target in link_targets(lines_outside_fences(text))
            if not NOT_RELATIVE.match(target)]


def current_links(text: str) -> list[tuple[int, str]]:
    """The relative link targets of a current document, pure anchors included and HTML comments excluded."""
    return [(number, target) for number, target in link_targets(lines_outside_comments(lines_outside_fences(text)))
            if target.startswith("#") or not NOT_RELATIVE.match(target)]


def heading_text(source: str) -> str:
    """The text a heading displays: labels for the links, contents for the code spans, neither tags nor emphasis."""
    codes: list[str] = []

    def keep_code(match: re.Match[str]) -> str:
        codes.append(match[0].strip("`"))
        return chr(0xE000 + len(codes) - 1)  # private use: no later rule can match it

    text = IMAGE.sub("", CODE_SPAN.sub(keep_code, source))
    text = HTML_TAG.sub("", LINK_LABEL.sub(r"\1", text))
    text = unescape(UNDERSCORE_EMPHASIS.sub(r"\2", text))
    for index, code in enumerate(codes):
        text = text.replace(chr(0xE000 + index), code)
    return text.strip()


def slug(heading: str) -> str:
    """The anchor GitHub gives to a displayed heading: lower case, no punctuation, one hyphen per space."""
    kept = (character for character in heading.lower()
            if character in " -" or unicodedata.category(character).startswith(ANCHOR_CATEGORIES))
    return "".join(kept).replace(" ", "-")


def heading_sources(lines: Iterable[tuple[int, str]]) -> Iterator[str]:
    """The Markdown source of each heading, `#` or underlined."""
    previous, previous_number = "", 0
    for number, line in lines:
        if match := ATX_HEADING.match(line):
            yield match[1] or ""
            line = ""
        elif SETEXT_UNDERLINE.match(line) and previous.strip() and number == previous_number + 1:
            yield previous
            line = ""
        previous, previous_number = line, number


def without_front_matter(lines: Iterable[tuple[int, str]]) -> list[tuple[int, str]]:
    lines = list(lines)
    if lines and lines[0] == (1, "---"):
        end = next((index for index, (_, line) in enumerate(lines[1:], start=1) if line.rstrip() == "---"), None)
        return lines if end is None else lines[end + 1:]
    return lines


def anchors(text: str) -> set[str]:
    """The anchors of a Markdown text: its headings, a repeated one taking `-1`, `-2`, and its explicit HTML anchors."""
    lines = without_front_matter(lines_outside_comments(lines_outside_fences(text)))
    found = {anchor for _, line in lines for anchor in EXPLICIT_ANCHOR.findall(CODE_SPAN.sub("code", line))}
    seen: Counter[str] = Counter()
    for source in heading_sources(lines):
        base = slug(heading_text(source))
        found.add(f"{base}-{seen[base]}" if seen[base] else base)
        seen[base] += 1
    return found


def resolve(root: Path, directory: Path, target: str) -> Path | None:
    """The path of the repository that ``target``, written in a file of ``directory``, names, case included."""
    file_part = unquote(target.split("#", 1)[0])
    base = "" if file_part.startswith("/") else directory.relative_to(root).as_posix()
    # POSIX rules on every system: a backslash is not a separator, so `..\docs` is refused on Windows too.
    relative = posixpath.normpath(posixpath.join(base, file_part.lstrip("/")))
    current = root
    # A `..` left by a target above the root is in no listing, so it is refused like any missing name.
    for part in PurePosixPath(relative).parts:
        if not current.is_dir() or part not in os.listdir(current):
            return None
        current /= part
    return current


def broken_link_message(root: Path, directory: Path, label: str, target: str) -> str:
    deeper = f"../{target}"
    advice = f"; the file sits one level deeper once archived: write `{deeper}`" if resolve(root, directory, deeper) else ""
    return f"{label}: broken relative link `{target}`{advice}"


def check_archives(root: Path, tolerated: Mapping[tuple[str, str], str]) -> tuple[list[str], int, int]:
    """Rules 1 to 4: the failures, then the number of archived Markdown files and of relative links read."""
    files = sorted((root / ARCHIVE).rglob("*.md"))
    failures = [] if files else [f"no Markdown file under {ARCHIVE}: nothing was checked"]
    links = 0
    used: set[tuple[str, str]] = set()
    for path in files:
        name = path.relative_to(root).as_posix()
        for number, target in relative_links(path.read_text(encoding="utf-8")):
            links += 1
            if resolve(root, path.parent, target):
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


def tracked_files(root: Path) -> list[Path]:
    """The files of the current directories tracked by Git and present; a `git` that fails raises its error."""
    # A Git hook exports GIT_DIR and GIT_INDEX_FILE, which would name another repository.
    environment = {name: value for name, value in os.environ.items() if not name.startswith("GIT_")}
    listing = subprocess.run(["git", "-C", str(root), "ls-files", "-z", "--", *CURRENT_DIRECTORIES],
                             capture_output=True, check=True, env=environment).stdout.decode("utf-8")
    return [root / name for name in listing.split("\0") if name and (root / name).is_file()]


def current_documents(root: Path) -> list[Path]:
    files = tracked_files(root) if (root / ".git").exists() else gate_cli.repository_files(root, ())
    names = {path: path.relative_to(root).as_posix() for path in files}
    return sorted(path for path, name in names.items()
                  if name.endswith(".md") and name.split("/")[0] in CURRENT_DIRECTORIES and not name.startswith(HISTORY))


def current_link_failure(root: Path, path: Path, target: str, known: dict[Path, set[str]]) -> str | None:
    """Why ``target``, written in ``path``, leads nowhere; ``known`` keeps the anchors of the files already read."""
    file_part, _, anchor = target.partition("#")
    destination = resolve(root, path.parent, target) if file_part else path
    if destination is None:
        return f"broken relative link `{target}`"
    if not anchor or destination.suffix.lower() != ".md" or not destination.is_file():
        return None
    if destination not in known:
        known[destination] = anchors(destination.read_text(encoding="utf-8"))
    if unquote(anchor) in known[destination]:
        return None
    return f"the anchor of `{target}` matches no heading of `{destination.relative_to(root).as_posix()}`"


def check_current_documents(root: Path) -> tuple[list[str], int, int]:
    """Rule 5: the failures, then the number of current documents and of links read."""
    try:
        files = current_documents(root)
    except (OSError, subprocess.CalledProcessError) as error:
        return [f"git ls-files cannot list the current documents ({type(error).__name__})"], 0, 0
    failures = [] if files else [f"no Markdown file under {' or '.join(CURRENT_DIRECTORIES)}: nothing was checked"]
    links = 0
    known: dict[Path, set[str]] = {}
    for path in files:
        for number, target in current_links(path.read_text(encoding="utf-8")):
            links += 1
            if failure := current_link_failure(root, path, target, known):
                failures.append(f"{path.relative_to(root).as_posix()}:{number}: {failure}")
    return failures, len(files), links


def check(root: Path, tolerated: Mapping[tuple[str, str], str] | None = None) -> tuple[list[str], int, int, int, int]:
    """The failures, then the files and links read in the archives and in the current documents."""
    root = root.resolve()
    archived, *archive_counters = check_archives(root, TOLERATED_LINKS if tolerated is None else tolerated)
    current, *current_counters = check_current_documents(root)
    failures = gate_cli.find_ci_wiring_violations(root, CI_STEPS) + archived + current
    return failures, *archive_counters, *current_counters


def main() -> int:
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8", errors="backslashreplace")
    return gate_cli.run(__doc__, DEFAULT_ROOT, check, "ARCHIVED CHANGE LINKS",
                        lambda files, links, current_files, links_of_current:
                        f"Archived change links consistent: {links} relative link(s) in {files} Markdown file(s); "
                        f"current documents: {links_of_current} link(s) in {current_files} Markdown file(s).")


if __name__ == "__main__":
    sys.exit(main())
