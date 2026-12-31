#!/usr/bin/env python3
"""Keep the durable capability dossiers consistent with the OpenSpec reference specs, and the quality scenarios proven.

A capability dossier is `docs/architecture/diagrams/capacites/<capability>.md`: the Mermaid views,
the traceability table and the gaps of the capability `openspec/specs/<capability>/spec.md`
(schema `detailed-uml`, guide `docs/developer/openspec-detailed-uml.md`). Rules:

1. Every dossier names an existing capability (file name = spec directory name).
2. The spec of a capability that has a dossier ends with a `## Documentation liee` section (accented
   in the file) placed after `## Requirements`, holding no `###` heading, and linking to the dossier.
   `openspec archive` keeps that trailing section; a `###` inside it would be read as a requirement.
3. The dossier links back to its spec.
4. Every `## Vues` sub-section (`### `) holds a `Type :` line and exactly one Mermaid block whose
   first line is a known Mermaid diagram keyword.
5. The `## Tracabilite` table (accented in the file) has one row per requirement of the spec, first
   cell = exact requirement title; no row names an unknown requirement and no requirement is missing.
6. The status cell of a row is one of STATUSES. A row marked `couverte` or `partielle` cites at least
   one proof in backticks that resolves to a file of the repository (`path` or `path#member`); every
   cited path that looks like a repository path must exist.
7. Every relative Markdown link of a dossier resolves to an existing file.
8. The dossier directory exists with its README.md index (a missing target fails, it never passes by
   default, docs/developer/milestone-artifacts.md), and a cited proof path holds no `..` segment.
9. A citation `path#member`, anywhere in the dossier, names exactly one definition of that file, under its
   exact name: a partial name, a call, a comment or a literal is not a definition. A name defined by several classes is
   cited as `path#Class.member` (`Outer.Inner.member` when needed), and an inherited member by the class that
   defines it. Overloads of one class are one definition, and a constructor is that of its class. A JavaScript
   test is cited by its whole title.
10. No code span of the dossier cites a line of a file (`path:12`, `path:12-14`, `path:L12`, `Name.java:12`): an
   insertion in the file would shift it unseen. A file is a path of REPO_PATH, a name whose extension starts with a
   letter, `Dockerfile` or `mvnw`.
11. The index README.md has exactly one table with the columns `Dossier` and `Diagrammes`, and that table one row per
   dossier, linked as `[name.md](name.md)`. The number of the row is the number of Mermaid blocks under `## Vues`. A
   row that is missing, duplicated, without its dossier or unreadable is refused.
12. The verification of every quality scenario `QS-n`, in the arc42 section 10 (first row VERIFICATION_ROW
   under its `### QS-n` heading) and in the table of `docs/architecture/quality/scenarios.md` (columns SUMMARY_COLUMNS),
   cites at least one file of the repository by its path, or starts with the words of LIMIT and a reason. There is
   exactly one. Every cited path is a file, never a directory, every cited member one definition as in rule 9, a test
   file is cited with its member, and the name of a test without its path is refused, even beside a proof.
13. These two pages exist, each holds at least one scenario, and both hold the same identifiers, each of them once. An
   identifier that cannot be read is refused: a heading, or a first cell of a table of the summary, where a word starts
   with `QS` in another form than the expected one. Every relative link of the two pages resolves, as in rule 7.

Rules 4 and 11 count the same blocks: a Mermaid block shown inside another fenced code block is an example, not a
diagram. The `Vues dessinees` column (accented in the file) of the index is not read.

Rules 9 and 10 read the code spans of the dossier outside its fenced code blocks, diagrams included. A code span may
wrap inside a paragraph, a list item or a quote, never from one to the next. Rules 9 and 10 do not read a citation
written `path: 12` or `path(12)`, what follows a code block that is never closed, a line cited without backticks, in
words (`line 12`) or without its file (`:12`), nor a member cited without its path (`#member`). An address
`host.name:5432` without a scheme reads as a file and its line: rule 10 refuses it.

Rule 9 reads Python with `ast`, and Java, Kotlin and JavaScript with a lexical reader, not a compiler: what a
method body or an initializer declares is not read, nor are the accessors a Java record derives from its
components, so such a name is refused. A file-level name also defined by a class cannot be qualified: rename one. In a
file of another extension, the member is only searched as a whole word.

Rules 12 and 13 read only the identifiers, the verifications and the links of the two pages, outside fenced code blocks
(links excepted) and HTML comments: neither the measure nor the threshold of a scenario, nor the list of missing scenarios.
The name of a test is a word that starts with a capital letter and ends with `Test`, `Tests` or `IT`, or starts with
`test_`, or `test-*.ps1`; `@Name` is an annotation. They do not read a scenario whose heading is underlined, a table row
without its leading pipe, nor a path that names no test and is written without backticks or from a directory that
REPO_PATH does not know: such a path is not a proof, but its absence is not seen beside a valid one.

What this gate does not prove: that a proof actually tests the requirement or the scenario, that the reason of a
declared limit is a good one, that a cited test runs or passes, that a diagram is
semantically right or renders (Mermaid syntax is checked only by its first keyword), nor that a
capability without a dossier is complete. `--report` prints the coverage of every capability.

Self-test: scripts/docs/test_check_capability_dossiers.py.
"""
from __future__ import annotations

import argparse
import ast
import re
import sys
from collections import Counter
from dataclasses import dataclass, field
from functools import lru_cache
from itertools import takewhile
from pathlib import Path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
SPECS = Path("openspec/specs")
DOSSIERS = Path("docs/architecture/diagrams/capacites")
LINKED_SECTION = "## Documentation liée"
TRACE_SECTION = "## Traçabilité"
VIEWS_SECTION = "## Vues"
QUALITY_SECTION = Path("docs/architecture/arc42/10-exigences-qualite.md")
QUALITY_SUMMARY = Path("docs/architecture/quality/scenarios.md")
VERIFICATION_ROW = "Méthode de vérification"
SUMMARY_COLUMNS = ("Réf", "Vérification")
STATUSES = ("couverte", "partielle", "manquante", "non vérifiée")
PROVEN_STATUSES = ("couverte", "partielle")
MERMAID_KEYWORDS = (
    "classDiagram", "sequenceDiagram", "stateDiagram-v2", "stateDiagram", "flowchart", "graph",
    "erDiagram", "C4Context", "C4Container", "C4Component", "C4Deployment", "journey", "gantt",
    "requirementDiagram", "block-beta", "architecture-beta", "classDiagram-v2", "pie", "mindmap",
    "timeline", "gitGraph", "quadrantChart", "sankey-beta", "xychart-beta", "packet-beta", "kanban",
)
REQUIREMENT = re.compile(r"^### Requirement:\s*(.+?)\s*$")
SCENARIO = re.compile(r"^#### Scenario:")
LINK = re.compile(r"\]\(([^)\s]+)\)")
CODE = re.compile(r"`([^`]+)`")
# A repository path: a known top-level entry followed by a slash, or a file of the repository root.
REPO_PATH = re.compile(r"^(?:(?:minos-[\w-]+|scripts|docs|openspec|packaging|docker|fixtures|benchmarks|quality|\.github|\.claude)/"
                       r"|[\w.-]+\.(?:xml|kts|json|ya?ml|md|toml|properties)$)")


# A name, a colon and a line or a range of lines (`12`, `L12`); a version (`1.2`) or a tag (`12-alpine`) is not a line.
LINE_CITATION = re.compile(r"([\w./\\$@+-]+):L?\d+(?:-L?\d+)?(?![\w]|[.-]\w)")
FILE_NAME = re.compile(r"\.[A-Za-z][\w-]*$|(?:^|[/\\])(?:Dockerfile|mvnw)$")
FENCE = re.compile(r"\s*(`{3,}|~{3,})(.*)")
MERMAID_FENCE = re.compile(r"\s*(?:`{3,}|~{3,})\s*mermaid(?:\s.*)?")
PROSE, OPENING, INSIDE = "prose", "opening", "inside"  # kinds of line, relative to the fenced code blocks
INDEX_COLUMNS = ("Dossier", "Diagrammes")
INDEX_LINK = re.compile(r"\[([\w.-]+\.md)\]\(\1\)")
COUNT = re.compile(r"0|[1-9][0-9]*")
QUOTE = re.compile(r"(?:\s{0,3}>)*")
LIST_ITEM = re.compile(r"\s*(?:[-*+]|\d{1,9}[.)])\s+")
HEADING = re.compile(r"\s{0,3}#{1,6}(?:\s|$)")
SCENARIO_HEADING = re.compile(r"### (QS-\S*)")
SCENARIO_WORD = re.compile(r"\bQS")
SCENARIO_ID = re.compile(r"QS-[1-9][0-9]*")
LIMIT_WORDS = "Non automatisé"
LIMIT = re.compile(rf"{LIMIT_WORDS}\s*:.*\w")
# The name of a test, with the path before it and the extension or the member after it; `@Name` is an annotation.
TEST_NAME = re.compile(r"(?<![@\w])((?:[\w.$-]+/)*)((?:[A-Z]\w*[a-z0-9](?:Tests?|IT)|test_\w+|test-[\w-]+\.ps1)\b(?:[.#][\w.-]+)*)")
TEST_FILE = re.compile(r"(?:^test[_-]|(?:Tests?|[a-z0-9]IT)\.|\.test\.)")
HTML_COMMENT = re.compile(r"<!--.*?(?:-->|\Z)", re.DOTALL)


@dataclass
class Spec:
    name: str
    requirements: dict[str, int] = field(default_factory=dict)  # title -> scenario count
    text: str = ""


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def parse_spec(path: Path) -> Spec:
    spec = Spec(path.parent.name, text=read(path))
    current: str | None = None
    for line in spec.text.splitlines():
        match = REQUIREMENT.match(line)
        if match:
            current = match.group(1)
            spec.requirements[current] = 0
        elif SCENARIO.match(line) and current is not None:
            spec.requirements[current] += 1
        elif line.startswith("## "):
            current = None
    return spec


def section(text: str, heading: str) -> list[str] | None:
    """Lines of the `## ` section `heading` (without the heading), or None when absent."""
    lines = text.splitlines()
    headings = [i for i, (_, _, kind) in enumerate(classified_lines(lines)) if kind == PROSE and lines[i].startswith("## ")]
    start = next((i for i in headings if lines[i] == heading), None)
    if start is None:
        return None
    end = next((i for i in headings if i > start), len(lines))
    return lines[start + 1:end]


def table_rows(lines: list[str]) -> list[list[str]]:
    rows = [line for line in lines if line.strip().startswith("|")]
    cells = [[cell.strip() for cell in row.strip().strip("|").split("|")] for row in rows]
    return [row for row in cells[2:] if any(row)] if len(cells) >= 2 else []


def clean_title(cell: str) -> str:
    """The requirement title of a cell; a title may itself start or end with a code span (`name` ...)."""
    title = cell.strip().strip("«»").strip()
    if len(title) > 1 and title.startswith("`") and title.endswith("`") and title.count("`") == 2:
        return title[1:-1]
    return title


def proof_paths(cell: str) -> list[str]:
    paths = []
    for token in CODE.findall(cell):
        candidate = re.split(r"[:#]", token.strip(), maxsplit=1)[0]
        if REPO_PATH.match(candidate):
            paths.append(candidate)
    return paths


def opened_fence(content: str) -> str:
    """The marker of the code block a line opens, in a list item too, or an empty string."""
    marker = FENCE.fullmatch(LIST_ITEM.sub("", content, count=1))
    return marker[1] if marker and not (marker[1][0] == "`" and "`" in marker[2]) else ""


def closes_fence(content: str, fence: str) -> bool:
    marker = FENCE.fullmatch(content)
    return bool(marker and marker[1].startswith(fence) and not marker[2].strip())


def classified_lines(lines: list[str]) -> list[tuple[int, str, str]]:
    """Each line as (depth of quote, text without its quote markers, kind): OPENING opens a fenced code block, INSIDE is
    in it or closes it, PROSE is any other line. A code block opened in a quote ends with the quote."""
    classified: list[tuple[int, str, str]] = []
    fence, fence_depth = "", 0
    for line in lines:
        prefix = QUOTE.match(line).group()
        depth, content = prefix.count(">"), line[len(prefix):]
        if fence and depth >= fence_depth:
            if closes_fence(content if fence_depth else line, fence):
                fence = ""
            classified.append((depth, content, INSIDE))
            continue
        fence, fence_depth = opened_fence(content), depth
        classified.append((depth, content, OPENING if fence else PROSE))
    return classified


def prose_lines(text: str) -> list[tuple[int, int, str]]:
    """The lines outside fenced code blocks, as (line number, depth of quote, text without its quote markers). A line that
    opens a code block is kept as an empty one."""
    return [(number, depth, content if kind == PROSE else "")
            for number, (depth, content, kind) in enumerate(classified_lines(text.splitlines()), start=1) if kind != INSIDE]


def mermaid_starts(lines: list[str]) -> list[int]:
    """The indexes of the lines that open a Mermaid block; one shown inside another code block is an example."""
    return [i for i, (_, content, kind) in enumerate(classified_lines(lines))
            if kind == OPENING and MERMAID_FENCE.fullmatch(LIST_ITEM.sub("", content, count=1))]


def prose_blocks(text: str) -> list[tuple[int, str]]:
    """The paragraphs, headings, list items, quotes and table rows outside fenced code blocks, as (number of the first
    line, text)."""
    blocks: list[tuple[int, str]] = []
    previous = (-1, 0)  # number and depth of quote of the line that this one may continue
    for number, depth, content in prose_lines(text):
        alone = HEADING.match(content) or content.lstrip().startswith("|")
        if not content.strip():
            continue
        if previous == (number - 1, depth) and not alone and not LIST_ITEM.match(content):
            blocks[-1] = (blocks[-1][0], f"{blocks[-1][1]}\n{content}")
        else:
            blocks.append((number, content))
        previous = (-1, 0) if alone else (number, depth)
    return blocks


def block_spans(first: int, block: str) -> list[tuple[int, str]]:
    return [(first + block.count("\n", 0, match.start()), match.group(1)) for match in CODE.finditer(block)]


def code_spans(text: str) -> list[tuple[int, str]]:
    """The code spans outside fenced code blocks, as (line number, content); a span may wrap inside a block. A block with a
    lone backtick is also read line by line: its spans cannot be paired for sure."""
    spans: list[tuple[int, str]] = []
    for first, block in prose_blocks(text):
        spans += block_spans(first, block)
        if block.count("`") % 2:
            for offset, line in enumerate(block.split("\n")):
                spans += block_spans(first + offset, line)
    return list(dict.fromkeys(spans))


def proof_members(cell: str) -> list[tuple[str, str]]:
    """The `path#member` proofs of a cell, as (path, member)."""
    members = []
    for token in CODE.findall(cell):
        path, _, member = token.strip().partition("#")
        if member and REPO_PATH.match(path):
            members.append((path, member))
    return members


# A definition is a pair (owner, name): `("Outer.Inner", "method")`, owner "" at file level.
Definition = tuple[str, str]
LITERAL = '""'  # stands for any string or character literal once a source is tokenized
STRINGS = r'"""(?:\\.|.)*?"""|"(?:\\.|[^"\\\n])*"|' + r"'(?:\\.|[^'\\\n])+'"
COMMENTS = r"//[^\n]*|/\*.*?\*/"
JAVA_TOKEN = re.compile(rf"(?P<comment>{COMMENTS})|(?P<literal>{STRINGS})|[\w$]+|\S", re.DOTALL)
# Kotlin: a raw string has no escape, and a name between backticks may hold spaces.
KOTLIN_TOKEN = re.compile(rf'(?P<comment>{COMMENTS})|(?P<literal>""".*?"""+|{STRINGS})|`[^`\n]+`|\w+|\S', re.DOTALL)
# JavaScript: a `/` that follows an operator or an opening bracket starts a regular expression.
JS_TOKEN = re.compile(rf"(?P<comment>{COMMENTS})|{STRINGS}|`(?:\\.|[^`\\])*`"
                      r"|(?<=[=(,:\[!&|?{};])\s*/(?:\\.|\[(?:\\.|[^\]\\\n])*\]|[^/\\\n\[])+/[a-z]*|[\w$]+|\S", re.DOTALL)
IDENTIFIER = re.compile(r"[^\W\d][\w$]*")
JAVA_TYPES = ("class", "interface", "enum")
KOTLIN_TYPES = ("class", "interface", "object")
JS_TESTS = ("test", "it", "describe")
JS_NAMES = ("function", "class", "const", "let", "var")


def tokens_of(pattern: re.Pattern[str], text: str) -> list[str]:
    """The tokens of a source without its comments, every literal of a named group replaced by LITERAL."""
    found = [match for match in pattern.finditer(text) if match.lastgroup != "comment"]
    return [LITERAL if match.lastgroup == "literal" else match.group().strip() for match in found]


@dataclass
class Scope:
    """One brace level: `members` when declarations are read in it, `constants` before the `;` of an enum."""
    owner: str = ""
    members: bool = True
    constants: bool = False
    resumes: bool = False  # the enclosing declaration goes on after the closing brace
    header: list[str] = field(default_factory=list)


def outside_parentheses(tokens: list[str]) -> tuple[list[str], int]:
    """The tokens at depth 0, each group reduced to its `(`, and the number of groups left open."""
    kept, depth = [], 0
    for token in tokens:
        if depth == 0:
            kept.append(token)
        depth += {"(": 1, ")": -1}.get(token, 0)
    return kept, depth


def without_annotations(tokens: list[str]) -> list[str]:
    """Drop `@Name`, `@a.b.Name` and `@Name(`; `@interface` only loses its `@`."""
    kept, i = [], 0
    while i < len(tokens):
        if tokens[i] != "@":
            kept.append(tokens[i])
            i += 1
        elif tokens[i + 1:i + 2] == ["interface"]:
            i += 1
        else:
            i += 2
            while tokens[i:i + 1] == ["."]:
                i += 2
            i += tokens[i:i + 1] == ["("]
    return kept


def java_header(tokens: list[str]) -> list[str]:
    return without_annotations(outside_parentheses(tokens)[0])


def java_type_name(header: list[str]) -> str | None:
    """The name a type declaration introduces, or None for any other declaration."""
    for i, token in enumerate(header[:-1]):
        if token == "=":
            return None
        if token in JAVA_TYPES or token == "record" and header[i + 2:i + 3] in (["("], ["<"]):
            return header[i + 1]
    return None


def java_member_name(header: list[str]) -> str | None:
    """The method, constructor or field a declaration introduces: the name before `(`, `=` or its end."""
    end = next((i for i, token in enumerate(header) if token in ("(", "=")), len(header))
    name = header[end - 1] if end else ""
    return name if IDENTIFIER.fullmatch(name) and name != "static" else None


def java_constants(tokens: list[str]) -> list[str]:
    header = java_header(tokens)
    return [name for i, name in enumerate(header)
            if IDENTIFIER.fullmatch(name) and (i == 0 or header[i - 1] == ",")]


def joined(owner: str, name: str) -> str:
    return f"{owner}.{name}" if owner else name


def declare_java(scope: Scope, found: list[Definition]) -> Scope:
    """Record the declaration held by the header of `scope`; return the scope its body would open."""
    header, scope.header = java_header(scope.header), []
    type_name = java_type_name(header)
    if type_name:
        found.append((scope.owner, type_name))
        return Scope(joined(scope.owner, type_name), constants="enum" in header)
    name = java_member_name(header)
    # File level holds only `package` and `import`; a constructor is the definition of its class.
    if name and scope.owner and name != scope.owner.rpartition(".")[2]:
        found.append((scope.owner, name))
    return Scope(members=False)


def open_java(scope: Scope, found: list[Definition]) -> Scope:
    if not scope.members:
        return Scope(members=False)
    flat, depth = outside_parentheses(scope.header)
    if scope.constants or depth or "=" in flat:  # constant body, annotation array, initializer
        return Scope(members=False, resumes=True)
    return declare_java(scope, found)


def end_java(scope: Scope, found: list[Definition]) -> None:
    """End of a declaration without body, or of the constants of an enum."""
    if scope.constants:
        found += [(scope.owner, name) for name in java_constants(scope.header)]
        scope.constants, scope.header = False, []
    elif scope.header:
        declare_java(scope, found)


def java_definitions(text: str) -> list[Definition]:
    """Types and their members, at any nesting of types; the content of a body or an initializer is not read."""
    found: list[Definition] = []
    scopes = [Scope()]
    for token in tokens_of(JAVA_TOKEN, text):
        scope = scopes[-1]
        if token == "{":
            scopes.append(open_java(scope, found))
        elif token == "}" and len(scopes) > 1:
            end_java(scopes.pop(), found)
        elif scope.members and token == ";":
            end_java(scope, found)
        elif scope.members:
            scope.header.append(token)
    return found


def kotlin_name(tokens: list[str], i: int) -> str | None:
    """The name declared by the keyword at `i`: for a function, the last name before its parameters."""
    if tokens[i - 1:i] == [":"]:  # `Type::class`
        return None
    if tokens[i] == "fun":
        end = next((j for j in range(i, len(tokens)) if tokens[j] == "("), i + 1)
        return tokens[end - 1].strip("`") if end - 1 > i else None
    name = tokens[i + 1].strip("`") if i + 1 < len(tokens) else ""
    if tokens[i] == "object" and tokens[i - 1:i] == ["companion"] and not IDENTIFIER.fullmatch(name):
        return "Companion"
    return name if IDENTIFIER.match(name) else None


def kotlin_definitions(text: str) -> list[Definition]:
    """Types, functions and properties declared at file level or directly in a type."""
    found: list[Definition] = []
    owners: list[str | None] = [""]  # None: a body, in which nothing is read
    pending: str | None = None  # the type whose body the next brace opens
    depth = 0
    tokens = tokens_of(KOTLIN_TOKEN, text)
    for i, token in enumerate(tokens):
        depth += {"(": 1, ")": -1}.get(token, 0)
        if token == "{":
            owners.append(pending if depth == 0 else None)
            pending = None
        elif token == "}" and len(owners) > 1:
            owners.pop()
        elif token in ("fun", "val", "var", *KOTLIN_TYPES) and owners[-1] is not None and depth == 0:
            name = kotlin_name(tokens, i)
            pending = joined(owners[-1], name) if name and token in KOTLIN_TYPES else None
            found += [(owners[-1], name)] if name else []
    return found


def js_definitions(text: str) -> list[Definition]:
    """Titles of `test`, `it` and `describe` at any depth, names declared at file level."""
    found: list[Definition] = []
    depth = 0
    tokens = tokens_of(JS_TOKEN, text)
    for i, token in enumerate(tokens[:-2]):
        depth += {"{": 1, "(": 1, "}": -1, ")": -1}.get(token, 0)
        following = tokens[i + 1]
        if token in JS_TESTS and following == "(" and tokens[i - 1:i] != ["."] and tokens[i + 2][0] in "\"'`":
            found.append(("", re.sub(r"\\(.)", r"\1", tokens[i + 2][1:-1])))
        elif token in JS_NAMES and depth == 0 and IDENTIFIER.fullmatch(following):
            found.append(("", following))
    return found


def python_targets(node: ast.stmt) -> list[str]:
    targets = node.targets if isinstance(node, ast.Assign) else [node.target] if isinstance(node, ast.AnnAssign) else []
    return [name.id for target in targets for name in ast.walk(target)
            if isinstance(name, ast.Name) and isinstance(name.ctx, ast.Store)]


def python_body(body: list[ast.stmt], owner: str) -> list[Definition]:
    """Functions, classes and assignments of a module or class body, `if` / `try` / `with` blocks included."""
    found: list[Definition] = []
    for node in body:
        if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
            found.append((owner, node.name))
        elif isinstance(node, ast.ClassDef):
            found += [(owner, node.name), *python_body(node.body, joined(owner, node.name))]
        else:
            found += [(owner, name) for name in python_targets(node)]
            blocks = [getattr(node, name, []) for name in ("body", "orelse", "finalbody")]
            blocks += [handler.body for handler in getattr(node, "handlers", [])]
            found += [pair for block in blocks for pair in python_body(block, owner)]
    return found


def python_definitions(text: str) -> list[Definition]:
    try:
        return python_body(ast.parse(text).body, "")
    except (SyntaxError, ValueError):
        return []


READERS = {".java": java_definitions, ".kt": kotlin_definitions, ".kts": kotlin_definitions, ".py": python_definitions,
           ".js": js_definitions, ".mjs": js_definitions, ".cjs": js_definitions}


@lru_cache(maxsize=None)
def definitions(suffix: str, text: str) -> tuple[Definition, ...]:
    """The definitions of a source; overloads of one class are one definition, two tests of one title are two."""
    found = READERS[suffix](text)
    return tuple(found) if READERS[suffix] is js_definitions else tuple(sorted(set(found)))


def designated(found: tuple[Definition, ...], member: str) -> list[Definition]:
    """The definitions `member` may name: its plain name, or its name qualified by one or more classes."""
    exact = [pair for pair in found if pair[0] and joined(*pair) == member]
    return exact or [pair for pair in found
                     if pair[1] == member or pair[0] and joined(*pair).endswith(f".{member}")]


def member_problem(suffix: str, text: str, member: str) -> str | None:
    """Why `member` does not name one definition of the source, or None when it does."""
    if suffix not in READERS:
        whole_word = re.search(rf"(?<!\w){re.escape(member)}(?!\w)", text)
        return None if whole_word else "absent from"
    matches = designated(definitions(suffix, text), member)
    if len(matches) == 1:
        return None
    if not matches:
        return "absent from"
    owners = ", ".join(sorted({f"`{joined(*pair)}`" for pair in matches}))
    return f"defined {len(matches)} times ({owners}), to be cited as `Class.member`, in"


def check_members(root: Path, text: str, label: str) -> list[str]:
    """A cited member must be one definition of its existing file: a renamed or invented test is not a proof."""
    failures = []
    for number, span in code_spans(text):
        for path, member in proof_members(f"`{span}`"):
            file = root / path
            if ".." in Path(path).parts or not file.is_file():
                failures.append(f"{label}: line {number} cites `{member}` of `{path}`, not a file of the repository")
                continue
            problem = member_problem(file.suffix, read(file), member)
            if problem:
                failures.append(f"{label}: line {number} cites `{member}`, {problem} `{path}`")
    return failures


def is_file_name(name: str) -> bool:
    """Whether the name before a colon is a file, not a host (`//host:80`), an image or an artifact."""
    return not name.startswith("//") and bool(FILE_NAME.search(name) or REPO_PATH.match(name))


def check_line_citations(text: str, label: str) -> list[str]:
    """A line number goes stale at the first insertion above it, and no gate can tell: a member does not."""
    return [f"{label}: line {number} cites `{match.group()}`, a line of a file: cite `path#member` instead"
            for number, span in code_spans(text) for match in LINE_CITATION.finditer(span)
            if is_file_name(match.group(1))]


def check_links(owner: Path, text: str, label: str) -> list[str]:
    failures = []
    for target in LINK.findall(text):
        if re.match(r"^[a-z]+:", target) or target.startswith("#"):
            continue
        file_part = target.split("#", 1)[0]
        if file_part and not (owner.parent / file_part).resolve().exists():
            failures.append(f"{label}: broken link `{target}`")
    return failures


def view_blocks(views: list[str]) -> list[tuple[str, list[str]]]:
    """The `### ` sub-sections of the views section, as (title, body lines)."""
    blocks: list[tuple[str, list[str]]] = []
    for line, (_, _, kind) in zip(views, classified_lines(views)):
        if kind == PROSE and line.startswith("### "):
            blocks.append((line[4:].strip(), []))
        elif blocks:
            blocks[-1][1].append(line)
    return blocks


def first_diagram_line(body: list[str], start: int) -> str:
    """First meaningful line of the block, past comments (`%%`) and a YAML front matter (`---` ... `---`)."""
    lines = [line.strip() for line in body[start + 1:] if line.strip() and not line.strip().startswith("%%")]
    if lines and lines[0] == "---":
        closing = next((i for i in range(1, len(lines)) if lines[i] == "---"), None)
        lines = lines[closing + 1:] if closing is not None else []
    return lines[0] if lines else ""


def check_view(title: str, body: list[str], label: str) -> list[str]:
    failures = []
    if not any(line.startswith("Type :") for line in body):
        failures.append(f"{label}: view `{title}` has no `Type :` line")
    starts = mermaid_starts(body)
    if len(starts) != 1:
        return failures + [f"{label}: view `{title}` must hold exactly one mermaid block, found {len(starts)}"]
    first = first_diagram_line(body, starts[0])
    if first.split(" ")[0] not in MERMAID_KEYWORDS:
        failures.append(f"{label}: view `{title}` starts with `{first[:30]}`, not a Mermaid diagram keyword")
    return failures


def check_mermaid_views(text: str, label: str) -> list[str]:
    views = section(text, VIEWS_SECTION)
    if views is None:
        return [f"{label}: no `{VIEWS_SECTION}` section"]
    blocks = view_blocks(views)
    if not blocks:
        return [f"{label}: `{VIEWS_SECTION}` has no `### ` view"]
    return [failure for title, body in blocks for failure in check_view(title, body, label)]


def cells_of(row: str) -> list[str]:
    return [cell.strip() for cell in row.strip().removeprefix("|").removesuffix("|").split("|")]


def tables_with(text: str, names: tuple[str, str]) -> list[list[tuple[str, str]]]:
    """The tables that have both columns `names`, each as the cells of its rows in these columns."""
    lines = [content for _, _, content in prose_lines(text)]
    tables = []
    for i, line in enumerate(lines[:-1]):
        header, separator = cells_of(line), cells_of(lines[i + 1])
        if not line.startswith("|") or not all(column in header for column in names) \
                or not all(re.fullmatch(r":?-+:?", cell) for cell in separator):
            continue
        columns = [header.index(column) for column in names]
        rows = [cells_of(row) for row in takewhile(lambda row: row.startswith("|"), lines[i + 2:])]
        tables.append([tuple(row[column] if column < len(row) else "" for column in columns) for row in rows])
    return tables


def check_index(text: str, counts: dict[str, int], label: str) -> list[str]:
    """The index has one row per dossier, whose number is `counts[dossier]`; what cannot be read is refused."""
    tables = tables_with(text, INDEX_COLUMNS)
    if len(tables) != 1:
        return [f"{label}: exactly one table with the columns {' and '.join(INDEX_COLUMNS)} is expected, found {len(tables)}"]
    failures = []
    announced: dict[str, list[str]] = {name: [] for name in counts}
    for cell, number in tables[0]:
        link = INDEX_LINK.fullmatch(cell)
        if not link:
            failures.append(f"{label}: unreadable dossier `{cell}`, expected `[name.md](name.md)`")
        elif link[1] not in counts:
            failures.append(f"{label}: a row names `{link[1]}`, no such dossier")
        else:
            announced[link[1]].append(number)
    for name, numbers in announced.items():
        if len(numbers) != 1:
            failures.append(f"{label}: {len(numbers) or 'no'} row{'s' if numbers else ''} for `{name}`, expected one")
        elif not COUNT.fullmatch(numbers[0]):
            failures.append(f"{label}: unreadable number `{numbers[0]}` for `{name}`, which holds {counts[name]} diagram(s)")
        elif int(numbers[0]) != counts[name]:
            failures.append(f"{label}: announces {numbers[0]} diagram(s) for `{name}`, which holds {counts[name]} "
                            f"under `{VIEWS_SECTION}`")
    return failures


def is_valid_proof(root: Path, path: str) -> bool:
    return ".." not in Path(path).parts and (root / path).exists()


def check_proofs(root: Path, title: str, status: str, paths: list[str], label: str) -> list[str]:
    failures = []
    for path in paths:
        if ".." in Path(path).parts:
            failures.append(f"{label}: requirement `{title}` cites proof `{path}` with a `..` segment")
        elif not (root / path).exists():
            failures.append(f"{label}: requirement `{title}` cites missing proof `{path}`")
    if status in PROVEN_STATUSES and not any(is_valid_proof(root, path) for path in paths):
        failures.append(f"{label}: requirement `{title}` is `{status}` without an existing proof path")
    return failures


def check_row(root: Path, row: list[str], label: str) -> list[str]:
    """One traceability row whose requirement is known: its status and its proofs."""
    title = clean_title(row[0])
    status = row[-1].strip().lower() if len(row) > 1 else ""
    failures = []
    if status not in STATUSES:
        failures.append(f"{label}: requirement `{title}` has status `{status}`, expected one of {', '.join(STATUSES)}")
    paths = [path for cell in row[1:-1] for path in proof_paths(cell)]
    return failures + check_proofs(root, title, status, paths, label)


def check_traceability(root: Path, spec: Spec, text: str, label: str) -> list[str]:
    lines = section(text, TRACE_SECTION)
    if lines is None:
        return [f"{label}: no `{TRACE_SECTION}` section"]
    failures = []
    seen: set[str] = set()
    for row in table_rows(lines):
        title = clean_title(row[0])
        if title not in spec.requirements:
            failures.append(f"{label}: traceability names unknown requirement `{title}`")
            continue
        seen.add(title)
        failures += check_row(root, row, label)
    failures += [f"{label}: requirement `{title}` is missing from the traceability table"
                 for title in spec.requirements if title not in seen]
    return failures


def check_spec_link(spec: Spec, spec_path: Path, dossier: Path, label: str) -> list[str]:
    lines = spec.text.splitlines()
    if LINKED_SECTION not in lines:
        return [f"{label}: spec has no `{LINKED_SECTION}` section linking to its dossier"]
    failures = []
    if "## Requirements" in lines and lines.index(LINKED_SECTION) < lines.index("## Requirements"):
        failures.append(f"{label}: `{LINKED_SECTION}` must follow `## Requirements`")
    body = section(spec.text, LINKED_SECTION) or []
    if any(line.startswith("###") for line in body):
        failures.append(f"{label}: `{LINKED_SECTION}` must hold no `###` heading")
    targets = {(spec_path.parent / t.split("#", 1)[0]).resolve() for t in LINK.findall("\n".join(body))}
    if dossier.resolve() not in targets:
        failures.append(f"{label}: `{LINKED_SECTION}` does not link to {dossier.name}")
    return failures


# A scenario is its identifier and its verifications: one is expected. An identifier that is not a SCENARIO_ID is refused.
Scenario = tuple[str, list[str]]


def section_scenarios(text: str) -> list[Scenario]:
    """The scenarios of the arc42 section; a heading that names a `QS` in another form is kept whole, to be refused."""
    scenarios: list[Scenario] = []
    prose = [content for _, _, content in prose_lines(text)]
    for i, line in enumerate(prose):
        if not HEADING.match(line) or not SCENARIO_WORD.search(line):
            continue
        heading = SCENARIO_HEADING.match(line)
        body = takewhile(lambda row: not HEADING.match(row), prose[i + 1:])
        rows = [cells_of(row) for row in body if row.startswith("|")]
        verifications = [" | ".join(row[1:]) for row in rows if row[0] == VERIFICATION_ROW]
        scenarios.append((heading[1] if heading else line, verifications))
    return scenarios


def summary_scenarios(text: str) -> list[Scenario]:
    """The scenarios of the summary table; a table row that names a `QS` and is not read is kept whole, to be refused."""
    scenarios = [(name, [verification]) for table in tables_with(text, SUMMARY_COLUMNS) for name, verification in table]
    unread = Counter(cells_of(line)[0] for _, _, line in prose_lines(text) if line.lstrip().startswith("|"))
    unread -= Counter(name for name, _ in scenarios)
    return scenarios + [(f"| {cell} |", []) for cell in unread.elements() if SCENARIO_WORD.search(cell)]


def citation_problem(root: Path, path: str, members: list[str]) -> str | None:
    """Why a verification may not cite `path` with these members, or None when it may."""
    file = root / path
    if ".." in Path(path).parts or not file.is_file():
        return f"cites `{path}`, not a file of the repository"
    if not members and TEST_FILE.search(file.name):
        return f"cites the test file `{path}` without a member"
    for member in members:
        problem = member_problem(file.suffix, read(file), member)
        if problem:
            return f"cites `{member}`, {problem} `{path}`"
    return None


def test_name_problem(path: str, name: str) -> str:
    if path:
        return f"names the test `{path}{name}` by a path that is not read: write it between backticks, from the repository root"
    return f"names the test `{name}` without its path"


def verification_problems(root: Path, verification: str) -> list[str]:
    """Why the verification of a scenario is neither a set of existing proofs nor a declared limit."""
    if not verification:
        return ["has no verification"]
    paths = list(dict.fromkeys(proof_paths(verification)))
    members = proof_members(verification)
    problems = [citation_problem(root, path, [member for owner, member in members if owner == path]) for path in paths]
    found = [problem for problem in problems if problem]
    without_paths = CODE.sub(lambda span: "" if proof_paths(span.group()) else span.group(), LINK.sub("]", verification))
    found += [test_name_problem(*name) for name in dict.fromkeys(TEST_NAME.findall(without_paths))]
    if verification.startswith(LIMIT_WORDS):
        found += [] if LIMIT.match(verification) else [f"says `{LIMIT_WORDS}` without a reason after a colon"]
    elif not paths and not found:
        found.append(f"cites no proof by its path and does not start with `{LIMIT_WORDS} : `")
    return found


def check_quality_page(root: Path, page: Path, scenarios: list[Scenario]) -> list[str]:
    label = page.as_posix()
    failures = []
    for name, verifications in scenarios:
        if not SCENARIO_ID.fullmatch(name):
            failures.append(f"{label}: unreadable scenario `{name}`, expected a heading `### QS-n` in the arc42 section, "
                            f"a row `| QS-n |` in the summary")
            continue
        problems = [f"has {len(verifications)} verifications, one is expected"] if len(verifications) > 1 \
            else verification_problems(root, "".join(verifications))
        failures += [f"{label}: scenario `{name}` {problem}" for problem in problems]
    names = [name for name, _ in scenarios]
    return failures + [f"{label}: scenario `{name}` is defined {names.count(name)} times"
                       for name in dict.fromkeys(names) if names.count(name) > 1]


def check_quality_scenarios(root: Path) -> list[str]:
    """The arc42 section and the summary hold the same scenarios, each with a proof or a declared limit."""
    failures: list[str] = []
    pages: dict[Path, set[str]] = {}
    for page, reader in ((QUALITY_SECTION, section_scenarios), (QUALITY_SUMMARY, summary_scenarios)):
        if not (root / page).is_file():
            failures.append(f"{page.as_posix()} not found: the quality scenarios cannot be compared")
            continue
        text = HTML_COMMENT.sub("", read(root / page))
        failures += check_links(root / page, text, page.as_posix())
        scenarios = reader(text)
        if not scenarios:
            failures.append(f"{page.as_posix()}: no scenario `QS-n` could be read")
            continue
        failures += check_quality_page(root, page, scenarios)
        pages[page] = {name for name, _ in scenarios if SCENARIO_ID.fullmatch(name)}
    if len(pages) == 2:
        for page, other in ((QUALITY_SECTION, QUALITY_SUMMARY), (QUALITY_SUMMARY, QUALITY_SECTION)):
            failures += [f"{page.as_posix()}: scenario `{name}` of {other.as_posix()} is missing"
                         for name in sorted(pages[other] - pages[page])]
    return failures


def load_specs(root: Path) -> dict[str, Spec]:
    directory = root / SPECS
    if not directory.is_dir():
        return {}
    return {path.parent.name: parse_spec(path) for path in sorted(directory.glob("*/spec.md"))}


def check(root: Path) -> tuple[list[str], int, int]:
    specs = load_specs(root)
    failures: list[str] = []
    if not specs:
        failures.append(f"no spec found under {SPECS.as_posix()}")
    dossiers = sorted(p for p in (root / DOSSIERS).glob("*.md") if p.name != "README.md") if (root / DOSSIERS).is_dir() else []
    index, index_label = root / DOSSIERS / "README.md", (DOSSIERS / "README.md").as_posix()
    if index.is_file():
        counts = {path.name: len(mermaid_starts(section(read(path), VIEWS_SECTION) or [])) for path in dossiers}
        failures += check_index(read(index), counts, index_label)
    else:
        failures.append(f"{index_label} not found: the dossier index is missing")
    for dossier in dossiers:
        name = dossier.stem
        label = (DOSSIERS / dossier.name).as_posix()
        if name not in specs:
            failures.append(f"{label}: no capability `{name}` under {SPECS.as_posix()}")
            continue
        spec = specs[name]
        spec_path = root / SPECS / name / "spec.md"
        text = read(dossier)
        failures += check_spec_link(spec, spec_path, dossier, (SPECS / name / "spec.md").as_posix())
        links = {(dossier.parent / t.split("#", 1)[0]).resolve() for t in LINK.findall(text)}
        if spec_path.resolve() not in links:
            failures.append(f"{label}: dossier does not link back to its spec")
        failures += check_mermaid_views(text, label)
        failures += check_traceability(root, spec, text, label)
        failures += check_links(dossier, text, label)
        failures += check_members(root, text, label)
        failures += check_line_citations(text, label)
    failures += check_quality_scenarios(root)
    return failures, len(dossiers), len(specs)


def report(root: Path) -> str:
    specs = load_specs(root)
    rows = ["| Capacité | Exigences | Scénarios | Exigences à un seul scénario | Dossier durable |",
            "|---|---|---|---|---|"]
    for name, spec in specs.items():
        single = sum(1 for count in spec.requirements.values() if count == 1)
        has_dossier = "oui" if (root / DOSSIERS / f"{name}.md").is_file() else "non"
        rows.append(f"| `{name}` | {len(spec.requirements)} | {sum(spec.requirements.values())} | {single} | {has_dossier} |")
    return "\n".join(rows)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=(__doc__ or "").splitlines()[0])
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--report", action="store_true", help="print the coverage table of every capability")
    args = parser.parse_args(argv)
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8", errors="backslashreplace")
    if args.report:
        print(report(args.root))
        return 0
    failures, dossiers, specs = check(args.root)
    for failure in failures:
        print(f"CAPABILITY DOSSIERS FAILED: {failure}", file=sys.stderr)
    if failures:
        return 1
    print(f"Capability dossiers consistent: {dossiers} dossier(s) for {specs} capability spec(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
