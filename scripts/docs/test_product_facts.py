#!/usr/bin/env python3
"""Self-test of product-facts.py: every line of the CLI help is read as a command, known as something else, or refused,
the note of the release 1.0.1 carries the date and the commit of STATUS, and the configuration page names every setting
that the code declares, and no other."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import re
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


class RepositoryTest(unittest.TestCase):

    def test_the_real_help_is_read_and_the_catalogue_is_current(self):
        output, argv = io.StringIO(), sys.argv
        sys.argv = ["product-facts.py", "--check"]
        try:
            with contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
                code = facts.main()
        finally:
            sys.argv = argv
        self.assertEqual(0, code, output.getvalue())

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
