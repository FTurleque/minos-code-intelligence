#!/usr/bin/env python3
"""Refuse a citation of an archived or unknown ADR, or one without its full identifier, in the guiding documents.

The guiding documents are the Markdown files of `docs/architecture/` and of `.claude/`. Not read: `docs/architecture/adr/`
(the registry itself), `arc42/09-decisions.md`, `arc42/11-risques-dette.md` and `SYNTHESE.md`, which tell the history of
the decisions, and the nested checkouts of `.claude/worktrees/`.

An ADR is in force when its file is in `docs/architecture/adr/`, archived when it is in `docs/project/history/adr/`.
Only the file names are read.

1. A citation of an archived ADR is refused, unless EXCEPTIONS names the file, the number and the reason.
2. A citation of a number found in neither directory is refused, and no exception covers it.
3. A citation of an ADR in force bears its full identifier: `ARCH-0068`, neither `ADR-0068`, nor `SEC-0068`, nor `0068`
   in an enumeration.
4. An exception without a reason, or that covers no citation, is refused: the list only shrinks.
5. An empty registry, archive or set of citations, a directory of the scope that is missing or holds no page, and a
   number both in force and archived, are failures.
6. The gate and its self-test run in the `invariants` job of the PR workflow.

A citation is `ADR NNNN`, `ADR-NNNN` or `<prefix>-NNNN`, for a prefix borne by a file of the registry or the archives,
whatever the case, the emphasis, the kind of hyphen or space, and with or without `n°`, a colon or a parenthesis after
`ADR`. The numbers of the enumeration that follows are read too: after `,` `;` `/` `&` `+`, a dash, `et`, `ou`, `à` or
`puis`, when they start with 0, which leaves out years and quantities. The bullet of a list item is not a connector.
Diagrams, code and link targets are read like the text: the path of an archived file is a citation when its name bears
a prefix.

What this gate does not prove: that the cited ADR says what the sentence claims (review does), nor anything about a
number written without `ADR`, prefix or enumeration, about an enumeration that goes on otherwise (`ainsi que 0044`,
`ADR 0022 § 2, 0044`, one number per list item or table cell), about the numbers between the ends of a range, or about
the documents outside its scope. A quantity that starts with 0 right after a citation or the word ADR (`ARCH-0042, 0600`)
is read as a number of ADR.

Self-test: scripts/docs/test_check_adr_citations.py.
"""
from __future__ import annotations

import re
import sys
from collections.abc import Collection, Iterator
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "quality"))
import gate_cli  # noqa: E402 - after scripts/quality is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
REGISTRY = "docs/architecture/adr"
ARCHIVES = "docs/project/history/adr"
SCOPE = ("docs/architecture", ".claude")
NOT_READ = (f"{REGISTRY}/", "docs/architecture/arc42/09-decisions.md", "docs/architecture/arc42/11-risques-dette.md",
            "docs/architecture/SYNTHESE.md")
CI_STEPS = ("scripts/docs/check-adr-citations.py", "scripts/docs/test_check_adr_citations.py")

# (file relative to the repository root, number) -> why this archived ADR is cited there.
EXCEPTIONS: dict[tuple[str, str], str] = {
    ("docs/architecture/README.md", "0048"): "announces the rejected proposals, with a link to the archives",
    ("docs/architecture/README.md", "0054"): "announces the rejected proposals, with a link to the archives",
    ("docs/architecture/README.md", "0055"): "says which ADR ARCH-0068 replaces",
    ("docs/architecture/diagrams/capacites/controle-tenant-heberge.md", "0035"): "declares a gap about the replaced ADR",
    ("docs/architecture/risks/register.md", "0036"): "title of a closed risk, kept as history",
}

ADR_FILE = re.compile(r"^(?:([A-Z]+)-)?(\d{4})-.*\.md$")
# A letter or a digit just before means that a longer word is being read; `_` is an emphasis.
WORD_START = r"(?<![^\W_])"
# Neither part of a longer number nor the year of a date.
NUMBER_END = r"(?!\d|-\d\d\b)"
# The hyphen, the hyphen and the non-breaking hyphen of Unicode.
HYPHEN = r"[-\u2010\u2011]"
DASH = r"[-\u2010\u2011–—+]"
# A space, but never the end of a line whose next one is a list item.
SPACE = rf"(?:&nbsp;|[^\S\n]|\n(?!\s*(?:{DASH}|\*)\s))"
NUMBER_SIGN = rf"(?:n[°º]{SPACE}*)?"
# From `ADR` to its number. Only the plain forms take a number that does not start with 0: `ADR (2026)` is a year.
AFTER_ADR = rf"(?:(?:{SPACE}|{HYPHEN}|[`*_\[(:])+{NUMBER_SIGN}[`*_\[(]*(?=0)|{HYPHEN}|{SPACE})"
# The next number of an enumeration, after the end of a code span, an emphasis, a parenthesis or a link.
NEXT_NUMBER = re.compile(
    rf"[`*_]*(?:\]\([^)\s]*\))?[`*_)]*"
    rf"(?:(?:{SPACE}*(?:[,;/&]|\b(?:et|ou|à|puis)\b))+|{SPACE}*{DASH})"
    rf"{SPACE}*{NUMBER_SIGN}[`*_\[(]*(?P<number>0\d{{3}}){NUMBER_END}")


def adr_numbers(directory: Path) -> dict[str, str]:
    """The number of each ADR of ``directory``, with its prefix, empty for the oldest archives."""
    matches = (ADR_FILE.match(path.name) for path in directory.glob("*.md"))
    return {match[2]: match[1] or "" for match in matches if match}


def pages(root: Path, scope: str) -> list[Path]:
    """The guiding documents of a directory of the scope; one that cannot be listed raises its ``OSError``."""
    files = gate_cli.repository_files(root / scope, ("worktrees",)) if (root / scope).is_dir() else []
    return [path for path in files
            if path.suffix == ".md" and not path.relative_to(root).as_posix().startswith(NOT_READ)]


def citations(text: str, prefixes: Collection[str]) -> Iterator[tuple[int, str, str]]:
    """The citations of a text, as (line number, citation as written, number)."""
    first = re.compile(rf"{WORD_START}(?i:ADRs?{AFTER_ADR}|(?P<prefix>{'|'.join(sorted(prefixes))}){HYPHEN})"
                       rf"(?P<number>\d{{4}}){NUMBER_END}")
    for head in first.finditer(text):
        match, written = head, head[0] if head["prefix"] else f"ADR {head['number']}"
        while match:
            yield text.count("\n", 0, match.start("number")) + 1, written, match["number"]
            if match := NEXT_NUMBER.match(text, match.end()):
                written = match["number"]


def refusal(written: str, number: str, in_force: dict[str, str], archived: dict[str, str]) -> str | None:
    """Why a citation is refused, exceptions aside."""
    if number in archived:
        return (f"{written} is archived: {ARCHIVES}/README.md names its replacement, which may be archived in turn; cite "
                "the ADR in force that states the claim, or drop the citation; if the page is about the archived ADR "
                "itself, add it to EXCEPTIONS with a reason")
    if number not in in_force:
        return f"{written} is unknown: no ADR bears this number"
    expected = f"{in_force[number]}-{number}"
    return None if written == expected else f"{written} is not a full identifier: write {expected}"


def check(root: Path) -> tuple[list[str], int, int, int]:
    """The failures, then the number of citations and pages read and of exceptions."""
    root = root.resolve()
    in_force, archived = adr_numbers(root / REGISTRY), adr_numbers(root / ARCHIVES)
    failures = gate_cli.find_ci_wiring_violations(root, CI_STEPS)
    failures += [f"no ADR under {directory}: nothing can be checked"
                 for directory, numbers in ((REGISTRY, in_force), (ARCHIVES, archived)) if not numbers]
    failures += [f"{number} is both in force and archived" for number in sorted(in_force.keys() & archived.keys())]
    try:
        found = {scope: pages(root, scope) for scope in SCOPE}
    except OSError as error:
        return [*failures, f"the pages cannot be listed ({type(error).__name__})"], 0, 0, 0
    failures += [f"no Markdown page under {scope}: nothing was checked there" for scope in SCOPE if not found[scope]]
    files = [path for scope in SCOPE for path in found[scope]]
    prefixes = {prefix for prefix in (*in_force.values(), *archived.values()) if prefix}
    count = 0
    used: set[tuple[str, str]] = set()
    for path in files:
        name = path.relative_to(root).as_posix()
        for line, written, number in citations(path.read_text(encoding="utf-8"), prefixes):
            count += 1
            if number in archived and (name, number) in EXCEPTIONS:
                used.add((name, number))
            elif reason := refusal(written, number, in_force, archived):
                failures.append(f"{name}:{line}: {reason}")
    if not count:
        failures.append("no citation read: nothing was checked")
    for (name, number), reason in EXCEPTIONS.items():
        if not reason.strip():
            failures.append(f"EXCEPTIONS: {name}, {number} has no reason")
        if (name, number) not in used:
            failures.append(f"EXCEPTIONS: {name}, {number} covers no citation: remove the entry")
    return failures, count, len(files), len(EXCEPTIONS)


def main() -> int:
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8", errors="backslashreplace")
    return gate_cli.run(__doc__, DEFAULT_ROOT, check, "ADR CITATIONS",
                        lambda count, files, exceptions:
                        f"ADR citations consistent: {count} citation(s) in {files} Markdown page(s), "
                        f"{exceptions} exception(s).")


if __name__ == "__main__":
    sys.exit(main())
