"""The source files of the MCP catalogue, for the gates that read what the catalogue declares or must never declare.

``MinosMcpTools`` holds the count, the order of the families and the refusals; each family declares its tools in a
class of its own. A gate that read only some of these files would miss a tool, or a forbidden text, moved to another
one: the list is closed. A file of the package that declares a tool, or bears the name of a catalogue class, and is not
listed is a failure, and so is a listed file that does not exist (``read`` refuses it).

This module is not a gate (no ``check-`` in its name). Its refusals are tested by ``scripts/docs/test_product_facts.py``
and by the ``--self-test`` of the gates that import it.
"""
from __future__ import annotations

import re
from collections.abc import Callable
from pathlib import Path

PACKAGE = "minos-mcp/src/main/java/com/minos/mcp"
TOOLS = f"{PACKAGE}/MinosMcpTools.java"
TEAM_AND_RUNTIME = f"{PACKAGE}/McpTeamAndRuntimeTools.java"
# The families come last, in the published order: the names read from the joined text are in the order of the catalogue.
FILES = (
    TOOLS,
    f"{PACKAGE}/McpToolDefinition.java",
    f"{PACKAGE}/McpToolArguments.java",
    f"{PACKAGE}/McpProjectTools.java",
    f"{PACKAGE}/McpSymbolTools.java",
    f"{PACKAGE}/McpGitTools.java",
    f"{PACKAGE}/McpAnalysisTools.java",
    f"{PACKAGE}/McpRetrievalTools.java",
    TEAM_AND_RUNTIME,
)
CATALOGUE_NAME = re.compile(r"Mcp(?:\w*Tools|ToolDefinition|ToolArguments)\.java")
# A definition, a specification built or constructed, or a call of ``tool`` with a literal or several arguments, whether
# the name is written in place or held by a constant; ``specification.tool()`` and ``.tool(tool)`` declare nothing.
DECLARATION = re.compile(
    r'\bMcpToolDefinition\b'
    r'|\bSyncToolSpecification\s*\.\s*builder\b'
    r'|\bnew\s+(?:\w+\s*\.\s*)*SyncToolSpecification\s*\('
    r'|\btool\s*\(\s*(?:"|[\w.]+\s*,)')

Read = Callable[[str], str]


def unlisted(read: Read, root: Path) -> list[str]:
    """The files of the package that belong to the catalogue and that ``FILES`` does not name."""
    others = sorted(path.relative_to(root).as_posix() for path in (root / PACKAGE).rglob("*.java"))
    return [relative for relative in others if relative not in FILES
            and (CATALOGUE_NAME.fullmatch(Path(relative).name) or DECLARATION.search(read(relative)))]


def unlisted_message(files: list[str]) -> str:
    return f"MCP catalogue files: {', '.join(files)} declares tools but is not in FILES of scripts/quality/mcp_catalogue.py"


def sources(read: Read, root: Path) -> dict[str, str]:
    """The text of each file of the catalogue, by path; refuses a catalogue file that is not listed."""
    texts = {relative: read(relative) for relative in FILES}
    missed = unlisted(read, root)
    if missed:
        raise RuntimeError(unlisted_message(missed))
    return texts


def joined(texts: dict[str, str]) -> str:
    return "\n".join(texts.values())
