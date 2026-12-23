#!/usr/bin/env python3
"""Fail when a Java test passes silently behind an operating-system early return.

Audit finding AUD-TST-04. JUnit counts a test restricted by ``@EnabledOnOs`` as skipped, with its reason, on the
other system; a test that ends with ``if (!windows) { return; }`` is counted as passed without running anything.
This gate reads every Java test source of every module (``**/src/test/**/*.java``, IntelliJ plugin included;
``target/``, ``build/``, ``.gradle/``, worktrees and nested checkouts skipped) and refuses each statement
``if (<condition>) [{] return;`` whose ``return`` carries no value and whose condition reads the operating system,
on one line or several:

* directly: ``os.name``, ``currentPlatform``, ``OS.``, a ``windows`` / ``linux`` / ``mac`` / ``macos`` identifier
  (``isWindows()``, ``windows()``, ``IS_LINUX``...), or the literals ``"win"``, ``"linux"``, ``"mac"``;
* through a local variable of the same method assigned from an expression that reads ``os.name``.

A ``return <value>;`` under such a guard is accepted: a helper that returns a value makes no test pass silently.

Tolerated sites are a closed list (``EXCEPTIONS``): file, exact number of occurrences, reason. They must sit outside
any method annotated ``@Test``, ``@ParameterizedTest``, ``@RepeatedTest`` or ``@TestFactory`` (JUnit extension
callbacks, test tooling). The list is a ratchet: an entry whose count no longer matches fails, so it only shrinks.
The gate also fails when it reads no test file at all.

It also refuses a skip or a silent pass decided by the success of a symbolic or hard link creation, with no tolerated
site. A "link call" is a call of a method whose name holds ``link`` in any case (``isSymbolicLink`` and
``readSymbolicLink`` excepted):

* in a ``catch`` of a ``try`` that makes a link call: ``assume*``, ``abort``, ``TestAbortedException`` or a
  valueless ``return``;
* an ``assume*`` inside such a ``try``, calling a link method, or reading a variable whose value comes from a link
  call or is set by such a ``try`` or one of its catches;
* an ``if`` whose branch holds one of these skips or passes, when its condition negates a link call or such a variable
  (``!``, ``== false``, ``!= true``), or in its ``else`` when the condition affirms it;
* in a test method, an ``assume*`` that reads ``isSymbolicLink`` or ``NOFOLLOW_LINKS``, or an ``if`` whose condition
  reads them and one branch of which skips or passes.

Tests use ``com.minos.testsupport.TestSymbolicLinks``: ``createOrSkip``, or ``requireSupport`` before the code under
test creates the link (skipped on Windows, failed elsewhere).

What it does not prove: a condition method named by ``@EnabledIf`` or ``@DisabledIf`` (a string the gate does not
resolve), a helper whose name lacks ``link``, a value passed through several assignments (an alias) or kept in a field,
the presence of the link kept in a variable or read by a helper, a negation written otherwise
(``Boolean.FALSE.equals``, a whole condition negated, a ternary, a ``switch`` or a loop), a failure swallowed with
neither skip nor return, and a creation with no guard at all are not seen; other capability guards are not looked for;
other ``assume*`` skips are counted by JUnit and not inspected; the parsing is lexical (comments and literals are
masked, braces are counted), not a Java compiler.

Self-test: ``--self-test`` (temporary trees, one refused and one accepted case per rule).
"""
from __future__ import annotations

import argparse
import re
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - after the script's directory is added to the path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
LABEL = "TEST PLATFORM GUARDS GATE"
SKIPPED_DIRECTORIES = {"target", "build", ".gradle", "node_modules", ".git", "__pycache__"}

# Closed list of tolerated operating-system early returns, outside test methods: path -> (occurrences, reason).
EXCEPTIONS: dict[str, tuple[int, str]] = {
    "minos-runtime-local/src/test/java/com/minos/runtime/local/sandbox/AppContainerGrantLeakCheck.java": (
        2, "JUnit extension callbacks (beforeAll/afterAll): AppContainer grants exist on Windows only, "
           "nothing to record or compare elsewhere"),
    "minos-engine/src/test/java/com/minos/testsupport/IcaclsTestAccessControl.java": (
        2, "Windows ACL test tooling (icacls): the access-control service is a no-op on other systems"),
}

TEST_ANNOTATIONS = re.compile(r"@(?:org\.junit\.jupiter\.api\.)?(?:Test|ParameterizedTest|RepeatedTest|TestFactory)\b")
OS_CONDITION = re.compile(
    r"os\.name|currentPlatform|\bOS\.|\b(?:is_?)?(?:windows|linux|macos|mac)\b|\"(?:win|linux|mac)\""
    r"|\b\w*(?:Windows|Linux|MacOs|MacOS)\b",
    re.IGNORECASE)
IF_KEYWORD = re.compile(r"\bif\s*\(")
BARE_RETURN = re.compile(r"\s*(?:\{\s*)?return\s*;")
OS_NAME_LOCAL = re.compile(r"\b([A-Za-z_]\w*)\s*=[^=;][^;]*?os\.name", re.DOTALL)
CONTROL_KEYWORDS = re.compile(r"\b(?:if|for|while|switch|catch|synchronized|try|else|do|finally|new|return)\s*$")


def mask(text: str, keep_literals: bool = False) -> str:
    """Comments replaced by spaces (newlines kept); literal contents too unless ``keep_literals``.

    With literals masked, braces and parentheses become countable; with literals kept, conditions such as
    ``contains("win")`` stay readable.
    """
    out = list(text)

    def blank(start: int, end: int) -> None:
        for k in range(start, min(end, len(text))):
            if text[k] != "\n":
                out[k] = " "

    i, n = 0, len(text)
    while i < n:
        if text.startswith("//", i):
            end = text.find("\n", i)
            end = n if end < 0 else end
            blank(i, end)
            i = end
        elif text.startswith("/*", i):
            end = text.find("*/", i + 2)
            end = n if end < 0 else end + 2
            blank(i, end)
            i = end
        elif text.startswith('"""', i):
            end = text.find('"""', i + 3)
            end = n if end < 0 else end + 3
            if not keep_literals:
                blank(i + 3, end - 3)
            i = end
        elif text[i] in "\"'":
            quote = text[i]
            k = i + 1
            while k < n and text[k] != quote and text[k] != "\n":
                k += 2 if text[k] == "\\" else 1
            if not keep_literals:
                blank(i + 1, k)
            i = k + 1
        else:
            i += 1
    return "".join(out)


def closing_parenthesis(masked: str, opening: int) -> int:
    depth = 0
    for k in range(opening, len(masked)):
        if masked[k] == "(":
            depth += 1
        elif masked[k] == ")":
            depth -= 1
            if depth == 0:
                return k
    return -1


def enclosing_method(masked: str, position: int) -> tuple[int, str] | None:
    """Opening brace and header of the innermost method (or constructor) body around ``position``."""
    stack: list[int] = []
    for k in range(position):
        if masked[k] == "{":
            stack.append(k)
        elif masked[k] == "}" and stack:
            stack.pop()
    for brace in reversed(stack):
        before = masked[:brace].rstrip()
        before = re.sub(r"\bthrows\s+[\w.,\s<>]+$", "", before).rstrip()
        if not before.endswith(")"):
            continue
        opening = before.rfind("(")
        depth = 0
        for k in range(len(before) - 1, -1, -1):
            if before[k] == ")":
                depth += 1
            elif before[k] == "(":
                depth -= 1
                if depth == 0:
                    opening = k
                    break
        if CONTROL_KEYWORDS.search(before[:opening]) or before[:opening].rstrip().endswith("->"):
            continue
        start = max(before.rfind(";", 0, opening), before.rfind("}", 0, opening), before.rfind("{", 0, opening))
        return brace, masked[start + 1:brace]
    return None


def platform_guards(text: str) -> list[tuple[int, bool, str]]:
    """Each operating-system early return: (line, inside a test method, excerpt)."""
    masked = mask(text)
    readable = mask(text, keep_literals=True)
    found: list[tuple[int, bool, str]] = []
    for match in IF_KEYWORD.finditer(masked):
        opening = match.end() - 1
        closing = closing_parenthesis(masked, opening)
        if closing < 0 or not BARE_RETURN.match(masked, closing + 1):
            continue
        condition = readable[opening + 1:closing]
        method = enclosing_method(masked, match.start())
        reads_os = bool(OS_CONDITION.search(condition))
        if not reads_os and method is not None:
            body = readable[method[0]:match.start()]
            names = {name for name in OS_NAME_LOCAL.findall(body)}
            reads_os = any(re.search(rf"\b{re.escape(name)}\b", condition) for name in names)
        if not reads_os:
            continue
        in_test = method is not None and bool(TEST_ANNOTATIONS.search(method[1]))
        line = text.count("\n", 0, match.start()) + 1
        excerpt = " ".join(readable[match.start():BARE_RETURN.match(masked, closing + 1).end()].split())
        found.append((line, in_test, excerpt))
    return found


# What precedes or follows a boolean term to negate it, parentheses between the two included.
NEGATION_BEFORE = re.compile(r"(?:!|\bfalse\s*==|\btrue\s*!=)\s*\(*\s*(?:[\w.]+\.)?$")
NEGATION_AFTER = re.compile(r"[\s)]*(?:==\s*false|!=\s*true)\b")
# A call of a method whose name holds "link" (a constructor such as `new LinkedList()` is none).
LINK_NAMED_CALL = re.compile(r"(?<!\bnew )\b(\w*link\w*)\s*\(", re.IGNORECASE)
LINK_QUERIES = {"isSymbolicLink", "readSymbolicLink"}
TRY_KEYWORD = re.compile(r"\btry\b\s*")
CATCH_CLAUSE = re.compile(r"\s*catch\s*\(")
ASSUMPTION = re.compile(r"\b(?:assume\w*|assumingThat)\s*\(")
SKIP_OR_PASS = re.compile(r"\b(?:assume\w*|assumingThat|abort)\s*\(|\bTestAbortedException\b|\breturn\s*;")
ASSIGNMENT = re.compile(r"\b([A-Za-z_]\w*)\s*=(?!=)")
LINK_PRESENCE = re.compile(r"\bisSymbolicLink\b|\bNOFOLLOW_LINKS\b")
IF_BRANCH = re.compile(r"\s*if\s*\(")
ELSE_BRANCH = re.compile(r"\s*else\b")
# After a closing brace, what shows that the statement continues (an expression, or a try with its clauses).
STATEMENT_GOES_ON = re.compile(r"\s*(?:[;.,)\]]|catch\b|finally\b)")


def closing_brace(masked: str, opening: int) -> int:
    depth = 0
    for k in range(opening, len(masked)):
        if masked[k] == "{":
            depth += 1
        elif masked[k] == "}":
            depth -= 1
            if depth == 0:
                return k
    return -1


def calls_link(masked: str, start: int, end: int) -> bool:
    return any(call.group(1) not in LINK_QUERIES for call in LINK_NAMED_CALL.finditer(masked, start, end))


def link_tries(masked: str) -> list[tuple[int, int, int, list[tuple[int, int]]]]:
    """Each ``try`` that calls a link method: (position, opening and closing brace of its body, its catch bodies)."""
    found: list[tuple[int, int, int, list[tuple[int, int]]]] = []
    for match in TRY_KEYWORD.finditer(masked):
        start = match.end()
        if masked[start:start + 1] == "(":
            start = closing_parenthesis(masked, start) + 1
        opening = masked.find("{", start)
        end = closing_brace(masked, opening) if opening >= 0 else -1
        if end < 0 or not calls_link(masked, match.start(), end):
            continue
        catches: list[tuple[int, int]] = []
        clause = CATCH_CLAUSE.match(masked, end + 1)
        while clause:
            body = masked.find("{", closing_parenthesis(masked, clause.end() - 1))
            closing = closing_brace(masked, body)
            if body < 0 or closing < 0:
                break
            catches.append((body, closing))
            clause = CATCH_CLAUSE.match(masked, closing + 1)
        found.append((match.start(), opening, end, catches))
    return found


def link_names(masked: str, start: int, end: int, tries: list[tuple[int, int, int, list[tuple[int, int]]]]) -> set[str]:
    """The variables of ``masked[start:end]`` whose value comes from a link call, or is set by a link-creating
    ``try`` or one of its catches."""
    names: set[str] = set()
    for assignment in ASSIGNMENT.finditer(masked, start, end):
        statement_end = masked.find(";", assignment.end())
        if statement_end >= 0 and calls_link(masked, assignment.end(), statement_end):
            names.add(assignment.group(1))
    for position, opening, closing, catches in tries:
        if start <= position < end:
            for body, body_end in [(opening, closing), *catches]:
                names.update(match.group(1) for match in ASSIGNMENT.finditer(masked, body, body_end))
    return names


def in_test_method(method: tuple[int, str] | None) -> bool:
    return method is not None and bool(TEST_ANNOTATIONS.search(method[1]))


def statement_end(masked: str, start: int) -> int:
    """End (exclusive) of the statement at ``start``: a block, an ``if`` with its ``else``, or up to its semicolon."""
    conditional = IF_BRANCH.match(masked, start)
    if conditional:
        closing = closing_parenthesis(masked, conditional.end() - 1)
        if closing < 0:
            return len(masked)
        end = statement_end(masked, closing + 1)
        alternative = ELSE_BRANCH.match(masked, end)
        return statement_end(masked, alternative.end()) if alternative else end
    depth = 0
    for k in range(start, len(masked)):
        if masked[k] in "({[":
            depth += 1
        elif masked[k] in ")}]":
            depth -= 1
            if masked[k] == "}" and depth == 0 and not STATEMENT_GOES_ON.match(masked, k + 1):
                return k + 1
        elif masked[k] == ";" and depth == 0:
            return k + 1
    return len(masked)


def link_term_signs(condition: str, names: set[str]) -> set[bool]:
    """Whether each link call and each variable of ``names`` read by ``condition`` is negated."""
    terms = [(call.start(), closing_parenthesis(condition, call.end() - 1) + 1)
             for call in LINK_NAMED_CALL.finditer(condition) if call.group(1) not in LINK_QUERIES]
    terms += [match.span() for name in names
              for match in re.finditer(rf"(?<![\w.]){name}\b(?!\s*\()", condition)]
    return {bool(NEGATION_BEFORE.search(condition[:start]) or NEGATION_AFTER.match(condition, end))
            for start, end in terms}


def guarded_branches(masked: str, tries: list[tuple[int, int, int, list[tuple[int, int]]]]) -> list[int]:
    """Each ``if`` with a branch that skips or passes because of a link: the branch taken when a link call or value is
    negated, the ``else`` of a condition that affirms it, or, in a test method, either branch of a condition that
    looks up the presence of the link."""
    found: list[int] = []
    for match in IF_KEYWORD.finditer(masked):
        opening = match.end() - 1
        closing = closing_parenthesis(masked, opening)
        if closing < 0:
            continue
        end = statement_end(masked, closing + 1)
        alternative = ELSE_BRANCH.match(masked, end)
        skips = bool(SKIP_OR_PASS.search(masked, closing + 1, end))
        skips_otherwise = bool(alternative and SKIP_OR_PASS.search(
            masked, alternative.end(), statement_end(masked, alternative.end())))
        if not skips and not skips_otherwise:
            continue
        method = enclosing_method(masked, match.start())
        names = link_names(masked, method[0] if method else 0, match.start(), tries)
        negated = link_term_signs(masked[opening + 1:closing], names)
        if (skips and True in negated or skips_otherwise and False in negated
                or in_test_method(method) and LINK_PRESENCE.search(masked, opening + 1, closing)):
            found.append(match.start())
    return found


def decided_skips(masked: str, tries: list[tuple[int, int, int, list[tuple[int, int]]]]) -> list[int]:
    """Each skip or pass decided by the success of a link creation: anything that skips or returns in a catch of a
    link-creating ``try``, and each assumption inside such a ``try``, calling a link method or reading its outcome, or
    looking up the presence of the link in a test method."""
    found = [skip.start() for _, _, _, catches in tries for body, end in catches
             for skip in SKIP_OR_PASS.finditer(masked, body, end)]
    for match in ASSUMPTION.finditer(masked):
        opening = match.end() - 1
        closing = closing_parenthesis(masked, opening)
        if closing < 0:
            continue
        method = enclosing_method(masked, match.start())
        names = link_names(masked, method[0] if method else 0, match.start(), tries)
        if (any(body < match.start() < end for _, body, end, _ in tries)
                or calls_link(masked, opening, closing)
                or in_test_method(method) and LINK_PRESENCE.search(masked, opening, closing)
                or any(re.compile(rf"(?<![\w.]){name}\b(?!\s*\()").search(masked, opening, closing)
                       for name in names)):
            found.append(match.start())
    return found


def link_guards(text: str) -> list[tuple[int, str]]:
    """Each silent skip or pass behind a link that could not be created: (line, excerpt)."""
    masked = mask(text)
    tries = link_tries(masked)
    positions = guarded_branches(masked, tries) + decided_skips(masked, tries)
    lines = text.split("\n")
    return [(line, " ".join(lines[line - 1].split()))
            for line in sorted({text.count("\n", 0, position) + 1 for position in positions})]


def test_sources(root: Path) -> list[Path]:
    return [path for path in gate_cli.repository_files(root, SKIPPED_DIRECTORIES)
            if path.suffix == ".java" and "/src/test/" in "/" + path.relative_to(root).as_posix()]


def guard_failures(relative: str, guards: list[tuple[int, bool, str]], declared: bool) -> list[str]:
    """Failures of the guards of one file: all of them when undeclared, those inside a test method otherwise."""
    failures: list[str] = []
    for line, in_test, excerpt in guards:
        if not declared:
            failures.append(f"{relative}:{line}: `{excerpt}` - a test restricted to one system must use "
                            f"@EnabledOnOs (counted as skipped), not an early return (counted as passed)")
        elif in_test:
            failures.append(f"{relative}:{line}: `{excerpt}` is in a test method; an exception only covers "
                            f"extension callbacks and test tooling: use @EnabledOnOs")
    return failures


def exception_failures(exceptions: dict[str, tuple[int, str]], occurrences: dict[str, int]) -> list[str]:
    """The exception list is a ratchet: each entry has a reason and the exact number of occurrences found."""
    failures: list[str] = []
    for relative, (expected, reason) in sorted(exceptions.items()):
        actual = occurrences.get(relative, 0)
        if not reason.strip():
            failures.append(f"exception {relative} has no written reason")
        if actual != expected:
            failures.append(f"exception {relative} declares {expected} occurrence(s), found {actual}: "
                            f"tighten the exception list")
    return failures


def check(root: Path, exceptions: dict[str, tuple[int, str]] | None = None) -> tuple[list[str], int, int]:
    exceptions = EXCEPTIONS if exceptions is None else exceptions
    files = test_sources(root)
    failures: list[str] = []
    if not files:
        failures.append(f"no Java test source found under {root.name or root}: the gate read nothing")
    occurrences: dict[str, int] = {}
    for path in files:
        relative = path.relative_to(root).as_posix()
        text = path.read_text(encoding="utf-8")
        failures.extend(f"{relative}:{line}: `{excerpt}` - the success of a link creation must not decide a skip or a "
                        f"pass: use TestSymbolicLinks.createOrSkip, or requireSupport (skipped on Windows, failed "
                        f"elsewhere)"
                        for line, excerpt in link_guards(text))
        guards = platform_guards(text)
        if guards:
            occurrences[relative] = len(guards)
            failures.extend(guard_failures(relative, guards, relative in exceptions))
    failures.extend(exception_failures(exceptions, occurrences))
    return failures, len(files), len(exceptions)


def self_test_cases() -> list[tuple[str, dict[str, str], dict[str, tuple[int, str]], int, str]]:
    """(name, files, exceptions, expected exit code, text expected in the failures)."""
    windows_two_lines = ("class A {\n    @Test\n    void t() {\n        if (!CommandLocator.isWindows()) {\n"
                         "            return;\n        }\n        run();\n    }\n}\n")
    one_line = "class B {\n    @Test\n    void t() {\n        if (!SystemInfo.isLinux()) return;\n        run();\n    }\n}\n"
    local = ("class C {\n    @Test\n    void t() throws Exception {\n"
             "        String os = System.getProperty(\"os.name\", \"\").toLowerCase(java.util.Locale.ROOT);\n"
             "        if (!os.contains(\"linux\")) return;\n        run();\n    }\n}\n")
    literal = ("class D {\n    @ParameterizedTest\n    void t(int x) {\n"
               "        if (!System.getProperty(\"os.name\", \"\").toLowerCase().contains(\"win\")) {\n"
               "            return;\n        }\n    }\n}\n")
    enabled = "class E {\n    @Test\n    @EnabledOnOs(OS.WINDOWS)\n    void t() {\n        run();\n    }\n}\n"
    unrelated = "class F {\n    @Test\n    void t() {\n        if (list.isEmpty()) {\n            return;\n        }\n    }\n}\n"
    value_helper = ("class G {\n    private static String shell() {\n        if (isWindows()) {\n"
                    "            return \"cmd\";\n        }\n        return \"sh\";\n    }\n}\n")
    commented = "class H {\n    @Test\n    void t() {\n        // if (!isWindows()) return;\n        run();\n    }\n}\n"
    extension = ("class Ext implements BeforeAllCallback {\n    @Override\n"
                 "    public void beforeAll(ExtensionContext c) throws Exception {\n        if (!windows()) return;\n"
                 "        record();\n    }\n    @Override\n    public void afterAll(ExtensionContext c) throws Exception {\n"
                 "        if (!windows()) return;\n        compare();\n    }\n}\n")
    one_left = ("class Ext implements BeforeAllCallback {\n    @Override\n"
                "    public void beforeAll(ExtensionContext c) throws Exception {\n        if (!windows()) return;\n"
                "    }\n}\n")
    in_test = "class T {\n    @Test\n    void t() {\n        if (!windows()) return;\n    }\n}\n"
    link_if = "class L {\n    @Test\n    void t() {\n        if (!createSymbolicLink(link, target)) return;\n    }\n}\n"
    link_catch = ("class M {\n    @Test\n    void t() {\n        try {\n            Files.createSymbolicLink(a, b);\n"
                  "        } catch (IOException e) {\n            return;\n        }\n    }\n}\n")
    link_assumed = link_catch.replace("            return;", "            assumeTrue(false, \"no link\");\n            return;")
    link_query = "class N {\n    void visit(Path p) {\n        if (!Files.isSymbolicLink(p)) return;\n    }\n}\n"

    def in_method(*statements: str) -> str:
        """A test method holding ``statements``, the first one on line 4."""
        return "class K {\n    @Test\n    void t() throws Exception {\n" + "".join(
            f"        {statement}\n" for statement in statements) + "    }\n}\n"

    def created_then(handler: str) -> str:
        return in_method("try {", "    Files.createSymbolicLink(a, b);", "} catch (IOException e) {", f"    {handler}", "}")

    def flag_then(*statements: str) -> str:
        """A test method where ``linked`` tells whether the creation succeeded, then ``statements`` from line 9."""
        return in_method("boolean linked = false;", "try { Files.createSymbolicLink(a, b);", "    linked = true;",
                         "} catch (IOException e) {", "}", *statements)

    # name -> (source of K.java, line refused): each is a skip or a pass decided by the success of a link creation.
    refused_links = {
        "probe in an assumption": (in_method('assumeTrue(canCreateSymbolicLinks(dir), "no link");'), 4),
        "assumption in the catch": (created_then('assumeTrue(false, "no link");'), 7),
        "abort in the catch": (created_then('abort("no link");'), 7),
        "TestAbortedException in the catch": (created_then('throw new TestAbortedException("no link");'), 7),
        "flag set by the try and the catch": (in_method(
            "boolean linked;", "try {", "    Files.createSymbolicLink(a, b);", "    linked = true;",
            "} catch (IOException e) {", "    linked = false;", "}", 'assumeTrue(linked, "no link");'), 11),
        "value of a link helper assumed": (in_method("boolean linked = tryLink(a, b);", 'assumeTrue(linked, "no link");'), 5),
        "assumption inside the try": (in_method(
            "try {", "    Files.createSymbolicLink(a, b);", "    assumeTrue(Files.exists(a));",
            "} finally {", "    close();", "}"), 6),
        "negated helper in lower case": (in_method("if (!symlink(a, b)) return;"), 4),
        "negated support helper": (in_method("if (!supportsSymlinks(a, b)) return;"), 4),
        "negated value of a link helper": (in_method("boolean linked = tryLink(a, b);", "if (!linked) return;"), 5),
        "helper that swallows the failure": (
            "class K {\n    void make(Path a, Path b) {\n        try {\n            Files.createSymbolicLink(a, b);\n"
            "        } catch (IOException e) {\n            return;\n        }\n    }\n}\n", 6),
        "link presence tested afterwards": (in_method("if (!Files.isSymbolicLink(link)) return;"), 4),
        "link absence tested afterwards": (in_method("if (Files.notExists(link, LinkOption.NOFOLLOW_LINKS)) return;"), 4),
        "link presence assumed": (in_method("assumeTrue(Files.isSymbolicLink(a));"), 4),
        "link presence assumed after a swallowed failure": (in_method(
            "try {", "    Files.createSymbolicLink(a, b);", "} catch (IOException e) {", "}",
            "assumeTrue(Files.exists(a, LinkOption.NOFOLLOW_LINKS));"), 8),
        "abort outside the catch": (flag_then('if (!linked) Assumptions.abort("x");'), 9),
        "TestAbortedException outside the catch": (flag_then('if (!linked) throw new TestAbortedException("x");'), 9),
        "flag compared with false": (flag_then("if (linked == false) return;"), 9),
        "false compared with the flag": (flag_then("if (false == linked) return;"), 9),
        "flag different from true": (flag_then("if (linked != true) return;"), 9),
        "helper compared with false": (in_method("if (tryLink(a, b) == false) return;"), 4),
        "return in the else branch": (flag_then("if (linked) { } else { return; }"), 9),
        "abort in the else branch without braces": (flag_then('if (linked) run(); else Assumptions.abort("x");'), 9),
        "return in an else-if branch": (flag_then("if (linked) { run(); } else if (ready) { run(); } else { return; }"), 9),
        "return after another statement of the block": (flag_then("if (!linked) {", "    log();", "    return;", "}"), 9),
        "abort on the link presence": (in_method('if (!Files.isSymbolicLink(a)) Assumptions.abort("x");'), 4),
    }
    accepted_links = {
        "link presence asserted": in_method("assertTrue(Files.isSymbolicLink(link));"),
        "shared helper alone": in_method("TestSymbolicLinks.createOrSkip(link, target);"),
        "unrelated flag compared with false in a helper": (
            "class K {\n    void visit(boolean ready) {\n        if (ready == false) return;\n        run();\n    }\n}\n"),
        "missing link that fails": flag_then('if (linked) { run(); } else { fail("no link"); }', "if (ready) { return; }"),
        "direct creation on one system": (
            "class K {\n    @Test\n    @EnabledOnOs(OS.LINUX)\n    void t() throws Exception {\n"
            "        Files.createSymbolicLink(a, b);\n        assertTrue(Files.isSymbolicLink(a));\n    }\n}\n"),
        "shared helpers": in_method(
            "TestSymbolicLinks.requireSupport(dir);", "TestSymbolicLinks.createOrSkip(a, b);",
            "assertTrue(Files.isSymbolicLink(a));", "var seen = new LinkedList();", "assumeTrue(seen.isEmpty());"),
        "the helper itself": (
            "class K {\n    static void createOrSkip(Path link, Path target, LinkCreation creation) {\n        try {\n"
            "            creation.create(link, target);\n        } catch (IOException unavailable) {\n"
            '            Assumptions.abort("no privilege");\n        }\n    }\n}\n'),
    }
    ext = "m/src/test/java/Ext.java"
    return [
        ("link helper guard", {"m/src/test/java/L.java": link_if}, {}, 1, "m/src/test/java/L.java:4"),
        ("return in the catch of a link creation", {"m/src/test/java/M.java": link_catch}, {}, 1, "M.java:7"),
        ("skip before the return refused", {"m/src/test/java/M.java": link_assumed}, {}, 1, "M.java:7"),
        ("isSymbolicLink guard outside a test accepted", {"m/src/test/java/N.java": link_query}, {}, 0, ""),
        *((name, {"m/src/test/java/K.java": source}, {}, 1, f"K.java:{line}:")
          for name, (source, line) in refused_links.items()),
        *((name, {"m/src/test/java/K.java": source}, {}, 0, "") for name, source in accepted_links.items()),
        ("two-line guard", {"m/src/test/java/A.java": windows_two_lines}, {}, 1, "m/src/test/java/A.java:4"),
        ("one-line guard", {"m/src/test/java/B.java": one_line}, {}, 1, "m/src/test/java/B.java:4"),
        ("local variable from os.name", {"m/src/test/java/C.java": local}, {}, 1, "m/src/test/java/C.java:5"),
        ("os.name literal in a parameterized test", {"m/src/test/java/D.java": literal}, {}, 1, "D.java:4"),
        ("plugin sources are read", {"minos-intellij/src/test/kotlin/x/A.java": windows_two_lines}, {}, 1, "A.java:4"),
        ("no test source", {"m/src/main/java/A.java": windows_two_lines}, {}, 1, "read nothing"),
        ("@EnabledOnOs accepted", {"m/src/test/java/E.java": enabled}, {}, 0, ""),
        ("unrelated early return accepted", {"m/src/test/java/F.java": unrelated}, {}, 0, ""),
        ("valued return of a helper accepted", {"m/src/test/java/G.java": value_helper}, {}, 0, ""),
        ("commented guard accepted", {"m/src/test/java/H.java": commented}, {}, 0, ""),
        ("main sources ignored", {"m/src/test/java/E.java": enabled, "m/src/main/java/A.java": one_line}, {}, 0, ""),
        ("build output ignored", {"m/src/test/java/E.java": enabled, "m/target/src/test/A.java": one_line}, {}, 0, ""),
        ("declared exception accepted", {ext: extension}, {ext: (2, "extension callback")}, 0, ""),
        ("undeclared extension refused", {ext: extension}, {}, 1, "Ext.java:4"),
        ("stale exception refused", {ext: one_left}, {ext: (2, "extension callback")}, 1, "declares 2 occurrence(s), found 1"),
        ("exception without reason refused", {ext: extension}, {ext: (2, " ")}, 1, "no written reason"),
        ("exception in a test method refused", {"m/src/test/java/T.java": in_test},
         {"m/src/test/java/T.java": (1, "tooling")}, 1, "is in a test method"),
    ]


def case_errors(name: str, files: dict[str, str], exceptions: dict[str, tuple[int, str]], expected: int,
                needle: str) -> list[str]:
    """Runs the gate on a temporary tree holding ``files`` and compares its verdict with the expected one."""
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        for relative, content in files.items():
            (root / relative).parent.mkdir(parents=True, exist_ok=True)
            (root / relative).write_text(content, encoding="utf-8")
        failures, _, _ = check(root, exceptions)
    code = 1 if failures else 0
    if code != expected or (needle and not any(needle in failure for failure in failures)):
        return [f"{name}: expected code {expected} with '{needle}', got {code}: {failures}"]
    return []


def self_test() -> int:
    cases = self_test_cases()
    errors: list[str] = []
    for case in cases:
        errors.extend(case_errors(*case))
    # The real exception list must match the repository it guards.
    real_failures, real_files, _ = check(DEFAULT_ROOT)
    stale = [failure for failure in real_failures if failure.startswith("exception ")]
    errors.extend(f"repository: {failure}" for failure in stale)
    if gate_cli.report_failures(f"{LABEL} SELF-TEST", errors):
        return 1
    print(f"{LABEL} SELF-TEST SUCCESS (cases={len(cases)}, repository test files={real_files})")
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=(__doc__ or "").splitlines()[0])
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--self-test", action="store_true", help="run the gate's fixture-based self-test and exit")
    args = parser.parse_args(argv)
    if args.self_test:
        return self_test()
    failures, files, exceptions = check(args.root)
    if gate_cli.report_failures(LABEL, failures):
        return 1
    print(f"{LABEL} SUCCESS (test files read={files}, declared exceptions={exceptions})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
