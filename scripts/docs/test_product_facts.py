#!/usr/bin/env python3
"""Self-test of product-facts.py: every line of the CLI help is read as a command, known as something else, or refused,
the note of the release 1.0.1 carries the date and the commit of STATUS, the configuration page names every setting
that the code declares, and no other, the public reference gives the commands, the number of MCP tools and the exit
codes of the sources, and the notes of the next version announce what the catalogue gained since the latest release."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import os
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
SELF_TEST = "scripts/docs/test_product_facts.py"
PR_CI = ".github/workflows/pr-ci.yml"


def load(relative: str):
    """The module of a script whose file name is not a Python identifier."""
    path = ROOT / relative
    name = path.stem.replace("-", "_")
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


facts = load("scripts/docs/product-facts.py")
wiring = load("scripts/quality/check-ci-wiring.py")

HELP = """Usage: minos <command> [arguments]

Project and index:
  project add       Register a local project
  index             Discover, select and execute providers automatically

Exit codes:
  0  success
  3  partial result: valid for what was read

Run `minos <command> --help` for command options.
"""


def source(usage: str) -> str:
    """A CLI source that declares ``usage`` as its help, indented as in the real class."""
    body = "".join(f"            {line}\n" if line else "\n" for line in usage.splitlines())
    return f'    private static final String USAGE = """\n{body}            """.stripTrailing();\n'


class CliCommandsTest(unittest.TestCase):

    def assert_refused(self, old: str, new: str) -> None:
        """The help where ``old`` becomes ``new`` is refused, and the error cites the new line."""
        self.assertIn(old, HELP)
        with self.assertRaises(RuntimeError) as raised:
            facts.cli_commands(source(HELP.replace(old, new)))
        self.assertIn(new.strip(), str(raised.exception))

    def test_a_readable_help_gives_its_commands_in_order(self):
        self.assertEqual(["project add", "index"], facts.cli_commands(source(HELP)))

    def test_a_single_space_after_the_name_is_refused_and_cited(self):
        self.assert_refused("  index             Discover, select", "  index Discover, select")
        self.assert_refused("  project add       Register", "  project add Register")

    def test_a_command_without_description_is_refused(self):
        self.assert_refused("  index             Discover, select and execute providers automatically", "  index")

    def test_a_name_outside_the_expected_form_is_refused(self):
        self.assert_refused("  index             Discover", "  Index             Discover")
        self.assert_refused("  index             Discover", "  index all now     Discover")

    def test_a_command_whose_description_ends_with_a_colon_is_read(self):
        usage = HELP.replace("providers automatically", "these providers:")
        self.assertEqual(["project add", "index"], facts.cli_commands(source(usage)))

    def test_a_misaligned_command_ending_with_a_colon_is_not_a_section_title(self):
        self.assert_refused("  index             Discover, select and execute providers automatically",
                            "  index Discover these providers:")

    def test_an_exit_code_is_known_only_in_its_section(self):
        self.assert_refused("  index             Discover", "  2  Discover")

    def test_a_command_in_the_exit_codes_section_is_read_or_refused(self):
        usage = HELP.replace("  0  success", "  doctor  Diagnose")
        self.assertEqual(["project add", "index", "doctor"], facts.cli_commands(source(usage)))
        self.assert_refused("  0  success", "  doctor Diagnose")

    def test_another_closing_sentence_is_refused(self):
        self.assert_refused("Run `minos <command> --help` for command options.", "Read the manual.")


class FirstPublishedReleaseTest(unittest.TestCase):
    """The date and the commit of the release 1.0.1: STATUS is the reference, the note follows it."""

    COMMIT = "a1" * 20
    STATUS = ("La release **MINOS v1.0.1** a été publiée le **9 août 2026** après validation.\n\n"
              f"v1.0.1 → {COMMIT}\n")
    NOTE = f"Date de publication : **9 août 2026**.\n\nv1.0.1 → {COMMIT}\n"

    def assert_note_refused(self, note: str, expected: str) -> None:
        with self.assertRaises(RuntimeError) as raised:
            facts.check_release_101_note(self.STATUS, note)
        self.assertIn("docs/user/release-notes/1.0.1.md", str(raised.exception))
        self.assertIn(expected, str(raised.exception))

    def test_a_note_with_the_date_and_the_commit_of_status_is_accepted(self):
        facts.check_release_101_note(self.STATUS, self.NOTE)

    def test_a_note_with_another_commit_is_refused(self):
        self.assert_note_refused(self.NOTE.replace(self.COMMIT, "b2" * 20), self.COMMIT)

    def test_a_note_with_another_date_is_refused(self):
        self.assert_note_refused(self.NOTE.replace("9 août", "10 août"), "9 août 2026")

    def test_a_status_without_the_release_is_refused(self):
        with self.assertRaisesRegex(RuntimeError, "publication date from STATUS"):
            facts.check_release_101_note("", self.NOTE)


class SettingsTest(unittest.TestCase):
    """The settings that the Java sources declare, the page that documents them and the closed list of internal names."""

    PAGE = "docs/user/configuration.md"
    SOURCE = "minos-exemple/src/main/java/com/minos/exemple/Settings.java"
    CONSTANTS = """
        public static final String PROPERTY = "minos.exemple.delai";
        static final String VARIABLE =
                "MINOS_EXEMPLE_DELAI";
        public static final String CONFIG_FILE = "minos.properties";
    """
    DOCUMENTED = "`minos.exemple.delai` ou `MINOS_EXEMPLE_DELAI`, dans `config/minos.properties`.\n"

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write("pom.xml", "<project><modules><module>minos-exemple</module></modules></project>\n")
        self.write(self.SOURCE, self.CONSTANTS)
        self.write(self.PAGE, self.DOCUMENTED)

    def write(self, name: str, text: str) -> None:
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def check(self, internal: dict[str, str] | None = None) -> None:
        facts.check_settings(self.root, internal or {})

    def assert_refused(self, *expected: str, internal: dict[str, str] | None = None) -> str:
        """The tree is refused, and the message holds each of ``expected``."""
        with self.assertRaises(RuntimeError) as raised:
            self.check(internal)
        message = str(raised.exception)
        for text in expected:
            self.assertIn(text, message)
        return message

    def test_a_documented_tree_is_accepted(self):
        self.check()

    def test_a_setting_absent_from_the_page_is_refused_with_its_source(self):
        self.write(self.PAGE, "Rien ici.\n")
        message = self.assert_refused(f"minos.exemple.delai, declared by {self.SOURCE}",
                                      f"MINOS_EXEMPLE_DELAI, declared by {self.SOURCE}")
        self.assertNotIn("minos.properties", message)

    def test_a_name_given_to_getenv_or_get_property_is_a_setting(self):
        for read, name in (('System.getenv("MINOS_LU")', "MINOS_LU"),
                           ('System.getProperty("minos.lu")', "minos.lu"),
                           ('properties.getProperty(\n    "minos.lu-aussi", "")', "minos.lu-aussi")):
            with self.subTest(read=read):
                self.write(self.SOURCE, self.CONSTANTS + f"String value = {read};\n")
                self.assert_refused(f"{name}, declared by")
                self.write(self.PAGE, self.DOCUMENTED + f"`{name}`\n")
                self.check()
                self.write(self.PAGE, self.DOCUMENTED)

    def test_a_whole_property_literal_is_a_setting_wherever_it_stands(self):
        for code, name in (('String value = settings.value("minos.passe", null);', "minos.passe"),
                           ('Set.of("minos.ensemble");', "minos.ensemble"),
                           ('private String property = "minos.champ";', "minos.champ")):
            with self.subTest(code=code):
                self.write(self.SOURCE, self.CONSTANTS + code + "\n")
                self.assert_refused(f"{name}, declared by")
        self.write(self.SOURCE, self.CONSTANTS
                   + 'read("minos.properties"); fail("minos.exemple is refused"); open("config/minos.autre");\n')
        self.check()

    def test_a_final_static_constant_is_a_setting(self):
        self.write(self.SOURCE, self.CONSTANTS + 'private final static String OTHER = "MINOS_INVERSE";\n')
        self.assert_refused("MINOS_INVERSE, declared by")

    def test_a_token_declared_in_a_set_is_a_setting_and_a_diagnostic_code_is_not(self):
        self.write(self.SOURCE, self.CONSTANTS
                   + 'Set.of("MINOS_EXEMPLE_TOKEN", "EXEMPLE_TOKEN"); fail("MINOS_EXEMPLE_REFUSED");\n')
        message = self.assert_refused("MINOS_EXEMPLE_TOKEN, declared by")
        self.assertNotIn("MINOS_EXEMPLE_REFUSED", message)
        self.write(self.PAGE, self.DOCUMENTED + "`MINOS_EXEMPLE_TOKEN`\n")
        self.check()

    def test_a_family_is_compared_with_and_without_its_last_underscore(self):
        self.write(self.SOURCE, self.CONSTANTS
                   + 'static final String KEY = "MINOS_TEAM_KEY_"; static final String TOKEN = "MINOS_REMOTE_TOKEN";\n')
        families = self.DOCUMENTED + "`MINOS_TEAM_KEY_<\u2026>` et `MINOS_REMOTE_TOKEN_<\u2026>`\n"
        self.write(self.PAGE, families)
        self.check()
        self.write(self.PAGE, families + "`MINOS_INCONNU_<\u2026>`\n")
        self.assert_refused(f"{self.PAGE} names MINOS_INCONNU_,")

    def test_a_documented_name_that_the_code_does_not_declare_is_refused(self):
        for name in ("MINOS_ANCIEN", "minos.ancien", "MINOS_EXEMPLE_DELAI_"):
            with self.subTest(name=name):
                self.write(self.PAGE, self.DOCUMENTED + f"Voir `{name}`.\n")
                self.assert_refused(f"{self.PAGE} names {name},")

    def test_a_property_on_a_command_line_is_read_and_a_package_name_is_not(self):
        self.write(self.PAGE, self.DOCUMENTED + "`java -Dminos.ancien=1 com.minos.exemple.Main`\n")
        message = self.assert_refused("names minos.ancien,")
        self.assertNotIn("minos.exemple.Main", message)

    def test_a_name_in_a_comment_neither_declares_nor_documents(self):
        self.write(self.SOURCE, self.CONSTANTS + '/** Was System.getenv("MINOS_ANCIEN"). */ // getenv("MINOS_VIEUX")\n')
        self.check()
        self.write(self.SOURCE, 'String url = "http://exemple"; ' + self.CONSTANTS)
        self.write(self.PAGE, f"<!-- {self.DOCUMENTED} -->\n")
        self.assert_refused("minos.exemple.delai, declared by", "MINOS_EXEMPLE_DELAI, declared by")

    def test_an_internal_name_is_accepted_and_a_useless_exception_is_refused(self):
        self.write(self.SOURCE, self.CONSTANTS + 'static final String INTERNAL = "MINOS_INTERNE";\n')
        self.check({"MINOS_INTERNE": "posed by the launcher"})
        self.assert_refused("MINOS_PARTI is an exception that the code no longer declares",
                            internal={"MINOS_INTERNE": "posed by the launcher", "MINOS_PARTI": "gone"})
        self.write(self.PAGE, self.DOCUMENTED + "`MINOS_INTERNE`\n")
        self.assert_refused("MINOS_INTERNE is both an exception and documented",
                            internal={"MINOS_INTERNE": "posed by the launcher"})

    def test_an_absent_page_is_refused(self):
        (self.root / self.PAGE).unlink()
        self.assert_refused(f"missing {self.PAGE}")

    def test_sources_without_any_setting_are_refused(self):
        self.write(self.SOURCE, "final class Settings { }\n")
        self.write(self.PAGE, "Rien ici.\n")
        self.assert_refused("no setting")

    def test_only_the_main_code_of_the_maven_modules_is_read(self):
        declaration = 'static final String OTHER = "MINOS_AILLEURS";\n'
        self.write("minos-exemple/src/test/java/OtherTest.java", declaration)
        self.write("minos-intellij/src/main/java/Other.java", declaration)
        self.check()


class PublicReferenceTest(unittest.TestCase):
    """The CLI guide, the numbers of MCP tools and the listed exit codes, compared to the sources of a small tree."""

    GUIDE = "docs/user/cli.md"
    SURFACES = "docs/developer/public-surfaces.md"
    CLI = "minos-cli/src/main/java/com/minos/cli/MinosCli.java"
    IDE = "minos-cli/src/main/java/com/minos/cli/command/IdeIntelligenceCommand.java"
    CODES = "minos-cli/src/main/java/com/minos/cli/support/CliExitCodes.java"
    FIRST_FAMILY = "minos-mcp/src/main/java/com/minos/mcp/McpProjectTools.java"
    LAST_FAMILY = "minos-mcp/src/main/java/com/minos/mcp/McpTeamAndRuntimeTools.java"
    COMMANDS = """Usage: minos <command> [arguments]

Code intelligence:
  index          Index a project
  index-status   Show the active snapshot
  hybrid status  Show the hybrid readiness

Run `minos <command> --help` for command options.
"""
    IDE_HELP = """Usage: minos ide <operation> ...

Operations:
  program-graph <project> [--max-nodes N]
  semantic-search <project> <query>
"""
    SHOWN = """# Guide

```text
index <project>
minos index-status <project>
minos.cmd ide program-graph <project>
```

Voir aussi `hybrid status` et `minos ide semantic-search <project> <query>`.
"""
    LISTED = "# Surfaces\n\nCodes de sortie stables :\n\n```text\n0 success\n1 failure\n```\n"

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.write(self.CLI, source(self.COMMANDS))
        self.write(self.IDE, source(self.IDE_HELP))
        self.write(self.CODES, "public static final int SUCCESS = 0;\npublic static final int FAILURE = 1;\n")
        for source_file in facts.mcp_catalogue.FILES:
            self.write(source_file, "final class Empty { }\n")
        self.write(facts.mcp_catalogue.TOOLS, "static final int TOOL_COUNT = 3;\n")
        self.write(self.FIRST_FAMILY, 'tool("a"); tool("b");\n')
        self.write(self.LAST_FAMILY, 'tool("c");\n')
        self.write(self.GUIDE, self.SHOWN)
        self.write(self.SURFACES, self.LISTED)
        for name in ("README.md", "docs/developer/README.md", "docs/architecture/README.md",
                     "docs/project/governance/STATUS.md"):
            self.write(name, "Le MCP a 3 outils.\n")

    def write(self, name: str, text: str) -> None:
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def assert_accepted(self) -> None:
        facts.check_public_reference(self.root)

    def assert_refused(self, *expected: str) -> str:
        """The tree is refused, and the message holds each of ``expected`` and no path of the machine."""
        with self.assertRaises(RuntimeError) as raised:
            facts.check_public_reference(self.root)
        message = str(raised.exception)
        for text in expected:
            self.assertIn(text, message)
        self.assertNotIn(self.root.name, message)
        return message

    def test_a_tree_that_agrees_is_accepted(self):
        self.assert_accepted()

    def test_a_command_absent_from_the_guide_is_refused_with_what_to_write(self):
        self.write(self.GUIDE, self.SHOWN.replace("`hybrid status`", "hybrid status"))
        message = self.assert_refused(f"{self.GUIDE} does not show `hybrid status`", "`minos hybrid --help`")
        self.assertEqual(1, message.count("does not show"))

    def test_every_absent_command_is_named_at_once(self):
        self.write(self.GUIDE, "# Guide\n")
        self.assertEqual(5, self.assert_refused().count("does not show"))

    def test_a_longer_name_does_not_show_a_command(self):
        for other in ("index-status <project>", "index_v2", "index: READY", "index.bin", "reindex", "the index"):
            with self.subTest(other=other):
                self.write(self.GUIDE, self.SHOWN.replace("index <project>", other))
                message = self.assert_refused(f"{self.GUIDE} does not show `index`:")
                self.assertEqual(1, message.count("does not show"))

    def test_a_name_in_a_comment_or_in_the_prose_does_not_show_a_command(self):
        for hidden in ("<!-- `index` -->", "index <project>", "<!--\n```text\nindex <project>\n```\n-->"):
            with self.subTest(hidden=hidden):
                self.write(self.GUIDE, self.SHOWN.replace("index <project>\n", "") + f"\n{hidden}\n")
                self.assert_refused("does not show `index`:")

    def test_an_ide_operation_absent_from_the_guide_is_refused(self):
        self.write(self.GUIDE, self.SHOWN.replace("ide program-graph", "program-graph"))
        self.assert_refused("does not show `ide program-graph`", "`minos ide --help`")

    def test_an_ide_help_without_a_readable_operation_is_refused(self):
        for old, new, expected in ((self.IDE_HELP, "Usage: minos ide <operation> ...\n", "operations of the help of ide"),
                                   (self.IDE_HELP.partition("Operations:\n")[2], "", "no operation in the help of ide"),
                                   ("  semantic-search", "  [semantic-search]", "[semantic-search] <project> <query>")):
            with self.subTest(new=new):
                self.write(self.IDE, source(self.IDE_HELP.replace(old, new)))
                self.assert_refused(expected)

    def test_a_stale_number_of_tools_is_refused_with_its_file_line_and_number(self):
        for text in ("2 tools", "**2** outils", "**2 read-only MCP tools**", "2 MCP Tools", "2\ntools"):
            with self.subTest(text=text):
                self.write("docs/developer/mcp.md", f"# MCP\n\nIl expose {text}.\n")
                self.assert_refused("docs/developer/mcp.md:3 announces 2 tools, the MCP catalogue has 3",
                                    "docs/developer/generated/product-facts.md")
                self.write("docs/developer/mcp.md", f"# MCP\n\nIl expose {text.replace('2', '3')}.\n")
                self.assert_accepted()

    def test_the_tools_are_read_in_every_family_and_in_their_published_order(self):
        self.assertEqual(["a", "b", "c"], facts.mcp_tool_names(facts.mcp_source(self.root)))
        self.write(self.LAST_FAMILY, "final class Empty { }\n")
        self.assert_refused("MCP TOOL_COUNT=3 but 2 tool specifications were derived")

    def test_a_catalogue_file_that_is_not_listed_is_refused(self):
        for name, text in (("McpNewTools.java", "final class McpNewTools { }\n"),
                           ("Helper.java", 'tool("minos_hidden", "", "", args -> "");\n'),
                           ("Helper.java", "List<McpToolDefinition> more;\n"),
                           ("nested/Helper.java", "SyncToolSpecification.builder();\n"),
                           ("Helper.java", "more.add(new SyncToolSpecification(described, call));\n"),
                           ("Helper.java", "more.add(new McpServerFeatures.SyncToolSpecification(described, call));\n"),
                           ("Helper.java", 'tool(HIDDEN, "", "", args -> "");\n'),
                           ("Helper.java", 'McpToolNames.tool(\n    Names.HIDDEN, "", "", args -> "");\n')):
            with self.subTest(name=name, text=text):
                path = f"minos-mcp/src/main/java/com/minos/mcp/{name}"
                self.write(path, text)
                self.assert_refused(path, "is not in FILES")
                (self.root / path).unlink()
        self.write("minos-mcp/src/main/java/com/minos/mcp/MinosMcpApplicationTools.java", "final class Other { }\n")
        self.assert_accepted()

    def test_a_listed_catalogue_file_that_is_absent_is_refused(self):
        (self.root / self.FIRST_FAMILY).unlink()
        self.assert_refused(f"missing {self.FIRST_FAMILY}")

    def test_digits_that_belong_to_a_name_are_not_a_number_of_tools(self):
        self.write("docs/user/team.md", "Five M27 tools are read-only.\n")
        self.assert_accepted()
        self.write("docs/user/team.md", "Five 27 tools are read-only.\n")
        self.assert_refused("docs/user/team.md:1 announces 27 tools")

    def test_only_the_current_documents_are_read(self):
        for name in ("docs/user/release-notes/1.0.1.md", "docs/project/roadmap/plan.md", "docs/project/history/m10.md",
                     "docs/architecture/adr/BE-0001-x.md", "docs/developer/generated/product-facts.md", "openspec/x.md"):
            self.write(name, "Le MCP a 2 outils.\n")
        self.assert_accepted()
        for name in ("docs/user/release-notes/unreleased.md", "README.md", "docs/user/mcp.md", "docs/developer/a/b.md",
                     "docs/architecture/diagrams/x.md", "docs/project/governance/ROADMAP.md"):
            with self.subTest(name=name):
                self.write(name, "Le MCP a 2 outils.\n")
                self.assert_refused(f"{name}:1 announces 2 tools")
                self.write(name, "Le MCP a des outils.\n")

    def test_a_place_without_a_current_document_is_refused(self):
        for name in ("README.md", "docs/architecture/README.md", "docs/project/governance/STATUS.md"):
            with self.subTest(name=name):
                text = (self.root / name).read_text(encoding="utf-8")
                (self.root / name).unlink()
                self.assert_refused(f"no current document in {name.removesuffix('/README.md').removesuffix('/STATUS.md')}")
                self.write(name, text)

    def test_an_exit_code_absent_from_the_list_is_refused(self):
        self.write(self.SURFACES, self.LISTED.replace("1 failure\n", ""))
        self.assert_refused(f"{self.SURFACES} does not list the exit code 1, declared by {self.CODES}: add its line")

    def test_an_exit_code_that_the_cli_does_not_have_is_refused(self):
        self.write(self.SURFACES, self.LISTED.replace("1 failure\n", "1 failure\n4 other\n"))
        self.assert_refused(f"{self.SURFACES} lists the exit code 4, which {self.CODES} does not declare: remove its line")

    def test_an_unreadable_list_of_exit_codes_is_refused(self):
        for page in ("# Surfaces\n", self.LISTED.replace("0 success\n1 failure\n", "\n"),
                     self.LISTED.replace("1 failure", "un failure"),
                     self.LISTED.replace("stables :\n", "stables :\n\nVoir plus loin.\n")):
            with self.subTest(page=page):
                self.write(self.SURFACES, page)
                self.assert_refused(f"exit codes of {self.SURFACES}")

    def test_unreadable_exit_code_constants_are_refused(self):
        for code in ("final class CliExitCodes { }\n", "// public static final int SUCCESS = 0;\n",
                     "public static final int SUCCESS = 0;\npublic static final int FAILURE = SUCCESS + 1;\n",
                     "public static final int SUCCESS = 0;\npublic final static int FAILURE = SUCCESS + 1;\n"):
            with self.subTest(code=code):
                self.write(self.CODES, code)
                self.assert_refused(f"exit codes of {self.CODES}")

    def test_an_absent_source_or_guide_is_refused(self):
        for name in (self.CLI, self.IDE, self.CODES, self.GUIDE, self.SURFACES):
            with self.subTest(name=name):
                text = (self.root / name).read_text(encoding="utf-8")
                (self.root / name).unlink()
                self.assert_refused(f"missing {name}")
                self.write(name, text)


class AnnouncedAdditionsTest(unittest.TestCase):
    """The entries added to the catalogue since the latest release, in a small repository tagged by the test itself."""

    CATALOGUE = "docs/developer/generated/product-facts.md"
    STATUS = "docs/project/governance/STATUS.md"
    NOTES = "docs/user/release-notes"
    UNRELEASED = f"{NOTES}/unreleased.md"
    HEADER = "# MINOS \u2014 prochaine version (non publi\u00e9e)\n"
    RELEASES = ("## Release 1.9.0\n\nElle a \u00e9t\u00e9 publi\u00e9e le **2 mai 2026**.\n\n"
                "## Release 1.10.0\n\nElle a \u00e9t\u00e9 publi\u00e9e le **3 mai 2026**.\n")
    TOOLS = ("minos_projects",)
    COMMANDS = ("index",)
    ADDED_TOOLS = (*TOOLS, "minos_source")
    ADDED_COMMANDS = (*COMMANDS, "explorer serve")
    ANNOUNCED = "\nLa commande `minos explorer serve --port <n>` et le tool `minos_source`.\n"

    def setUp(self):
        directory = tempfile.TemporaryDirectory(ignore_cleanup_errors=True)
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        # A Git hook exports GIT_DIR, which would name the real repository instead of this one.
        clean = {name: value for name, value in os.environ.items() if not name.startswith("GIT_")}
        # Neither the hooks nor the signature of the workstation apply to this repository.
        clean |= {"GIT_CONFIG_GLOBAL": os.devnull, "GIT_CONFIG_NOSYSTEM": "1"}
        environment = mock.patch.dict(os.environ, clean, clear=True)
        environment.start()
        self.addCleanup(environment.stop)
        self.git("init", "--quiet")
        for name, value in (("user.name", "test"), ("user.email", "test@example.invalid"),
                            ("commit.gpgSign", "false"), ("tag.gpgSign", "false"), ("core.autocrlf", "false")):
            self.git("config", "--local", name, value)
        self.write(self.STATUS, self.RELEASES)
        self.write(self.CATALOGUE, self.catalogue(self.TOOLS, self.COMMANDS))
        self.write(self.UNRELEASED, self.HEADER)
        self.release("v1.10.0")

    def git(self, *arguments: str) -> None:
        subprocess.run(["git", *arguments], cwd=self.root, check=True, capture_output=True)

    def release(self, tag: str) -> None:
        """Commit the tree and tag it."""
        self.git("add", "--all")
        self.git("commit", "--quiet", "--allow-empty", "--message", tag)
        self.git("tag", tag)

    def write(self, name: str, text: str) -> None:
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    @staticmethod
    def catalogue(tools: tuple[str, ...], commands: tuple[str, ...]) -> str:
        lines = ["# Facts", "", "## Catalogue MCP", "", f"Nombre de tools : **{len(tools)}**", "",
                 *(f"- `{tool}`" for tool in tools), "", "## Commandes CLI", "",
                 *(f"- `{command}`" for command in commands), "", "## Formats calculables", "", "- formats : `text`", ""]
        return "\n".join(lines)

    def check(self, tools: tuple[str, ...] = ADDED_TOOLS, commands: tuple[str, ...] = ADDED_COMMANDS) -> None:
        facts.check_announcements(self.root, self.catalogue(tools, commands))

    def assert_refused(self, *expected: str) -> str:
        with self.assertRaises(RuntimeError) as raised:
            self.check()
        message = str(raised.exception)
        for text in expected:
            self.assertIn(text, message)
        self.assertNotIn(self.root.name, message)
        return message

    def test_a_catalogue_without_addition_needs_no_note(self):
        self.check(self.TOOLS, self.COMMANDS)

    def test_every_addition_that_no_note_names_is_refused_by_its_name(self):
        message = self.assert_refused("`explorer serve`", "`minos_source`", self.UNRELEASED, "1.10.0")
        self.assertNotIn("`index`", message)
        self.assertNotIn("`minos_projects`", message)
        self.write(self.UNRELEASED, self.HEADER + self.ANNOUNCED)
        self.check()

    def test_only_the_addition_that_is_not_announced_is_named(self):
        self.write(self.UNRELEASED, self.HEADER + "\n`minos_source`\n")
        self.assertNotIn("minos_source", self.assert_refused("`explorer serve`"))

    def test_the_prose_a_comment_or_a_longer_name_does_not_announce(self):
        for text in ("minos explorer serve et minos_source", "<!-- `explorer serve` et `minos_source` -->",
                     "```text\nexplorer serve\nminos_source\n```", "`explorer server` et `minos_sources`",
                     "`minos explorer` serve et `minos_source_v2`", "`my explorer serve` et `the minos_source`"):
            with self.subTest(text=text):
                self.write(self.UNRELEASED, f"{self.HEADER}\n{text}\n")
                self.assert_refused("`explorer serve`", "`minos_source`")

    def test_a_name_broken_over_two_lines_of_code_announces(self):
        self.write(self.UNRELEASED, self.HEADER + "\nVoir `minos explorer\nserve` et `minos_source`.\n")
        self.check()

    def test_the_note_of_the_next_version_announces_before_its_tag_exists(self):
        self.write(f"{self.NOTES}/1.11.0.md", self.HEADER + self.ANNOUNCED)
        self.check()
        (self.root / self.UNRELEASED).unlink()
        self.check()

    def test_the_note_of_the_latest_release_or_of_an_older_one_does_not_announce(self):
        for version in ("1.10.0", "1.9.0"):
            with self.subTest(version=version):
                self.write(f"{self.NOTES}/{version}.md", self.HEADER + self.ANNOUNCED)
                self.assert_refused("`explorer serve`", "`minos_source`")

    def test_the_latest_release_is_the_highest_version_of_the_project_state(self):
        self.write(self.CATALOGUE, self.catalogue(self.ADDED_TOOLS, self.ADDED_COMMANDS))
        self.release("v1.11.0")
        self.assert_refused("`explorer serve`")
        self.write(self.STATUS, "## Release 1.11.0\n\nElle a \u00e9t\u00e9 publi\u00e9e le **4 mai 2026**.\n\n" + self.RELEASES)
        self.check()

    def test_a_project_state_without_release_is_refused(self):
        self.write(self.STATUS, "# Statut\n")
        self.assert_refused(self.STATUS)

    def test_an_absent_tag_is_refused_with_the_command_that_fetches_it(self):
        self.git("tag", "--delete", "v1.10.0")
        self.assert_refused("v1.10.0", "git fetch --tags")

    def test_a_branch_named_as_the_release_is_not_its_tag(self):
        self.git("tag", "--delete", "v1.10.0")
        self.git("branch", "v1.10.0")
        self.assert_refused("v1.10.0", "git fetch --tags")

    def test_a_directory_that_is_not_a_repository_is_refused(self):
        with mock.patch.dict(os.environ, {"GIT_DIR": str(self.root / "absent")}):
            self.assert_refused("v1.10.0", "git fetch --tags")

    def test_a_tag_without_a_readable_catalogue_is_refused(self):
        for text in (None, "", "## Catalogue MCP\n\n- `a`\n", "## Commandes CLI\n\n- `a`\n",
                     "## Catalogue MCP\n\n## Commandes CLI\n\n- `a`\n"):
            with self.subTest(text=text):
                self.git("tag", "--delete", "v1.10.0")
                if text is None:
                    (self.root / self.CATALOGUE).unlink()
                else:
                    self.write(self.CATALOGUE, text)
                self.release("v1.10.0")
                self.assert_refused("v1.10.0", self.CATALOGUE)


class RepositoryTest(unittest.TestCase):

    def test_the_check_refuses_an_addition_that_the_real_notes_do_not_announce(self):
        real = facts.render()
        title = "## Commandes CLI\n\n"
        self.assertEqual(1, real.count(title))
        with mock.patch.object(facts, "render", lambda: real.replace(title, title + "- `commande inventee`\n")):
            code, output = self.check()
        self.assertEqual(2, code)
        self.assertIn("`commande inventee`", output)

    @staticmethod
    def check() -> tuple[int, str]:
        """The exit code and the output of `product-facts.py --check` on the repository."""
        output = io.StringIO()
        with mock.patch.object(sys, "argv", ["product-facts.py", "--check"]):
            with contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
                return facts.main(), output.getvalue()

    def check_with(self, name: str, old: str, new: str) -> tuple[int, str]:
        """The same check when ``old`` becomes ``new`` in the text of the real file ``name``, which stays unchanged."""
        text = facts.read(name)
        self.assertTrue(old in text, f"{name} no longer holds {old!r}")
        read = facts.read
        mutated = lambda relative, *root: text.replace(old, new) if relative == name else read(relative, *root)
        with mock.patch.object(facts, "read", mutated):
            return self.check()

    def test_the_real_help_is_read_and_the_catalogue_is_current(self):
        code, output = self.check()
        self.assertEqual(0, code, output)

    def test_the_check_refuses_the_real_guide_without_a_command_or_an_ide_operation(self):
        for name in ("hybrid status", "ide program-graph"):
            with self.subTest(name=name):
                code, output = self.check_with("docs/user/cli.md", name, "absent")
                self.assertEqual(2, code)
                self.assertIn(f"docs/user/cli.md does not show `{name}`", output)

    def test_the_check_refuses_a_stale_number_of_tools_in_a_real_page(self):
        code, output = self.check_with("docs/user/mcp.md", "# ", "2 outils\n# ")
        self.assertEqual(2, code)
        self.assertIn("docs/user/mcp.md:1 announces 2 tools", output)

    def test_the_check_refuses_the_real_list_of_exit_codes_without_the_partial_result(self):
        code, output = self.check_with("docs/developer/public-surfaces.md", "\n3 partial result", "")
        self.assertEqual(2, code)
        self.assertIn("docs/developer/public-surfaces.md does not list the exit code 3", output)

    def test_a_real_catalogue_file_removed_from_the_list_is_refused_by_name(self):
        for removed in facts.mcp_catalogue.FILES:
            if removed == facts.mcp_catalogue.TOOLS:
                continue
            with self.subTest(removed=removed):
                files = tuple(name for name in facts.mcp_catalogue.FILES if name != removed)
                with mock.patch.object(facts.mcp_catalogue, "FILES", files):
                    code, output = self.check()
                self.assertEqual(2, code)
                self.assertIn(f"{removed} declares tools but is not in FILES", output)

    def test_the_catalogue_is_not_rendered_when_a_real_setting_is_undocumented(self):
        internal = {name: reason for name, reason in facts.INTERNAL_SETTINGS.items() if name != "minos.tools.platform"}
        with mock.patch.object(facts, "INTERNAL_SETTINGS", internal):
            with self.assertRaisesRegex(RuntimeError, r"minos\.tools\.platform, declared by minos-provider-scip/"):
                facts.render()

    def test_every_internal_name_carries_its_reason(self):
        self.assertEqual([], [name for name, reason in facts.INTERNAL_SETTINGS.items() if not reason.strip()])

    def test_a_command_of_the_real_help_with_a_single_space_is_refused(self):
        cli = facts.read("minos-cli/src/main/java/com/minos/cli/MinosCli.java")
        mutated, count = re.subn(r"^( +doctor) +", r"\1 ", cli, count=1, flags=re.M)
        self.assertEqual(1, count)
        with self.assertRaisesRegex(RuntimeError, "doctor Diagnose"):
            facts.cli_commands(mutated)

    def test_the_workflow_without_the_step_of_this_self_test_is_refused(self):
        workflow = (ROOT / PR_CI).read_text(encoding="utf-8")
        without = "".join(line for line in workflow.splitlines(keepends=True) if SELF_TEST not in line)
        self.assertEqual([], self.wiring_failures(workflow))
        failures = self.wiring_failures(without)
        self.assertEqual(1, len(failures), failures)
        self.assertIn(SELF_TEST, failures[0])

    def wiring_failures(self, workflow: str) -> list[str]:
        """Wiring failures of a tree that holds only this self-test and ``workflow``."""
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name, text in ((SELF_TEST, "# self-test\n"), (PR_CI, workflow)):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding="utf-8")
            return wiring.check_self_tests_are_wired(root)[0]


if __name__ == "__main__":
    unittest.main()
