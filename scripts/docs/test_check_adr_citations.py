#!/usr/bin/env python3
"""Self-test of check-adr-citations.py: refused and accepted cases per rule, on temporary trees."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import tempfile
import unittest
from pathlib import Path
from unittest import mock

_MODULE_PATH = Path(__file__).parent / "check-adr-citations.py"
_SPEC = importlib.util.spec_from_file_location("check_adr_citations", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

PAGE = "docs/architecture/overview.md"
RULE = ".claude/rules/other.md"
WORKFLOW = ".github/workflows/pr-ci.yml"
GATE_STEP = "      - run: python scripts/docs/check-adr-citations.py\n"
SELF_TEST_STEP = "      - run: python scripts/docs/test_check_adr_citations.py -v\n"
PR_CI = f"jobs:\n  invariants:\n    steps:\n{GATE_STEP}{SELF_TEST_STEP}"
REGISTRY = {
    "docs/architecture/adr/ARCH-0042-racine.md": "",
    "docs/architecture/adr/SEC-0070-confinement.md": "",
}
ARCHIVES = {
    "docs/project/history/adr/0022-reactor.md": "",
    "docs/project/history/adr/DATA-0066-port.md": "",
}
VALID = "Voir ARCH-0042.\n"


class CheckAdrCitationsTest(unittest.TestCase):

    def run_gate(self, files: dict[str, str | None], exceptions: dict | None = None) -> tuple[int, str, list[str]]:
        """Exit code, standard output and failures of the entry point on a tree holding ``files``, a wired workflow and
        a rule that cites nothing (``None`` removes one)."""
        with tempfile.TemporaryDirectory() as directory:
            for name, content in {WORKFLOW: PR_CI, RULE: "Rien.\n", **files}.items():
                if content is None:
                    continue
                path = Path(directory) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content, encoding="utf-8")
            out, err = io.StringIO(), io.StringIO()
            with (mock.patch("sys.argv", ["gate", "--root", directory]),
                  mock.patch.object(gate, "EXCEPTIONS", exceptions or {}),
                  contextlib.redirect_stdout(out), contextlib.redirect_stderr(err)):
                code = gate.main()
            return code, out.getvalue(), err.getvalue().splitlines()

    def assert_accepted(self, text: str, exceptions: dict | None = None, **extra: str) -> str:
        code, out, failures = self.run_gate({**REGISTRY, **ARCHIVES, PAGE: text, **extra}, exceptions)
        self.assertEqual((0, []), (code, failures))
        return out

    def assert_refused(self, text: str, *expected: tuple[str, ...], exceptions: dict | None = None) -> None:
        """One failure per item of ``expected``, in order, each holding all the fragments of its item."""
        self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: text}, *expected, exceptions=exceptions)

    def assert_files_refused(self, files: dict[str, str | None], *expected: tuple[str, ...],
                             exceptions: dict | None = None) -> None:
        code, _, failures = self.run_gate(files, exceptions)
        self.assertEqual(1, code)
        self.assertEqual(len(expected), len(failures), failures)
        for fragments, failure in zip(expected, failures):
            for fragment in fragments:
                self.assertIn(fragment, failure)

    # An archived ADR

    def test_an_archived_adr_is_refused_in_every_form(self):
        for form, number in (("ADR 0022", "0022"), ("ADR-0022", "0022"), ("DATA-0066", "0066"),
                             ("ARCH-0022", "0022"), ("les ADRs 0022", "0022"), ("adr-0022", "0022"),
                             ("arch-0022", "0022"), ("ARCH\u20110022", "0022"), ("ADR\u20110022", "0022"),
                             ("ADR `0022`", "0022"), ("**ADR** 0022", "0022"), ("_ADR 0022_", "0022"),
                             ("__ARCH-0022__", "0022"), ("ADR n° 0022", "0022"), ("ADR (0022)", "0022"),
                             ("ADR : 0022", "0022"), ("ADR&nbsp;0022", "0022"), ("ADR\u00a00022", "0022"),
                             ("ADR [0022](x.md)", "0022")):
            with self.subTest(form):
                self.assert_refused(f"{VALID}Voir {form}.\n", (f"{PAGE}:2:", number, "archived"))

    def test_the_refusal_of_an_archived_adr_says_what_to_do(self):
        self.assert_refused("ADR 0022\n", ("ADR 0022 is archived", "docs/project/history/adr/README.md", "EXCEPTIONS"))

    def test_a_number_of_an_enumeration_is_shown_as_written(self):
        self.assert_refused("ADR 0022, 0066 et 0070\n", (": ADR 0022 is",), (": 0066 is",), (": 0070 is", "SEC-0070"))

    def test_an_archived_adr_is_refused_later_in_an_enumeration(self):
        for text in ("ARCH-0042, 0022", "ARCH-0042 ; 0022", "ARCH-0042/0022", "ARCH-0042 & 0022", "ARCH-0042 + 0022",
                     "ARCH-0042-0022", "ARCH-0042\u20110022", "ARCH-0042–0022", "ARCH-0042 — 0022", "ARCH-0042 et 0022",
                     "ARCH-0042 ou 0022", "ARCH-0042 à 0022", "ARCH-0042 puis 0022", "ARCH-0042, puis 0022",
                     "ARCH-0042 et/ou 0022", "ARCH-0042,\u00a00022", "ARCH-0042&nbsp;et 0022", "ARCH-0042, n° 0022",
                     "**ARCH-0042**, **0022**", "`ARCH-0042`, `0022`", "_ARCH-0042_, _0022_", "(ARCH-0042), (0022)",
                     "[ARCH-0042](adr/ARCH-0042-racine.md), [0022](x.md)"):
            with self.subTest(text):
                self.assert_refused(f"Voir {text}.\n", (f"{PAGE}:1:", "0022", "archived"))

    def test_both_ends_of_a_range_are_read(self):
        self.assert_refused("ADR 0022–0066\n", ("0022",), ("0066",))

    def test_every_citation_is_listed_with_its_own_line(self):
        self.assert_refused("ADR 0022,\n0066 puis\nl'ADR\n0022\n",
                            (f"{PAGE}:1:", "0022"), (f"{PAGE}:2:", "0066"), (f"{PAGE}:4:", "0022"))

    def test_a_diagram_is_read(self):
        self.assert_refused('```mermaid\nflowchart LR\n  A["ADR-0022"]\n```\n', (f"{PAGE}:3:", "0022"))

    def test_the_path_of_an_archive_is_a_citation_only_with_a_prefix(self):
        self.assert_accepted(f"{VALID}[archive](../project/history/adr/0022-reactor.md)\n")
        self.assert_refused("[archive](../project/history/adr/DATA-0066-port.md)\n", ("0066", "archived"))

    # An unknown number

    def test_an_unknown_number_is_refused(self):
        for form in ("ADR 0999", "ADR-0999", "ARCH-0999"):
            with self.subTest(form):
                self.assert_refused(f"Voir {form}.\n", (f"{PAGE}:1:", "0999", "unknown"))

    def test_an_exception_does_not_cover_an_unknown_number(self):
        self.assert_refused("ADR 0999\n", ("0999", "unknown"), ("0999", "no citation"),
                            exceptions={(PAGE, "0999"): "raison"})

    def test_an_unknown_number_is_refused_in_an_enumeration(self):
        self.assert_refused("ARCH-0042, 0999\n", (f"{PAGE}:1:", "0999", "unknown"))

    def test_what_follows_a_citation_is_not_always_a_number_of_adr(self):
        for text in ("ARCH-0042, 2026", "ARCH-0042, 1024 octets", "ARCH-0042, 2026-12-30", "ARCH-0042 – 2026",
                     "ARCH-0042\n- 0999 fichiers", "ARCH-0042\n  - 0999 fichiers", "ARCH-0042,\n* 0999 fichiers",
                     "ARCH-0042\n+ 0999 fichiers", "ARCH-0042\n– 0999 fichiers", "ARCH-0042 et un ADR\n- 0999 fichiers",
                     "ARCH-0042 et un ADR\n* 0999 fichiers",
                     "ARCH-0042 ; ADR 2026-12-30", "ARCH-0042 ; ADR (2026)", "ARCH-0042, 00221"):
            with self.subTest(text):
                self.assert_accepted(f"Voir {text}\n")

    def test_a_neighbouring_pattern_is_not_a_citation(self):
        self.assert_accepted(f"{VALID}UTF-0008, ISO-0022, 0022, ADR 00221, XARCH-0022 et BADR 0022.\n")

    # Exceptions

    def test_an_archived_adr_is_accepted_by_a_named_exception(self):
        out = self.assert_accepted("L'ADR 0022 est remplacé.\n", {(PAGE, "0022"): "raison"})
        self.assertIn("1 exception", out)

    def test_an_exception_covers_one_file_and_one_number(self):
        self.assert_refused("ADR 0022 et 0066\n", ("0066", "archived"), exceptions={(PAGE, "0022"): "raison"})
        other = "docs/architecture/README.md"
        self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: "ADR 0022\n", other: "ADR 0022\n"},
                                  (f"{other}:1:", "0022"), exceptions={(PAGE, "0022"): "raison"})

    def test_an_exception_without_citation_is_refused(self):
        self.assert_refused(VALID, (PAGE, "0022", "no citation"), exceptions={(PAGE, "0022"): "raison"})

    def test_an_exception_without_reason_is_refused(self):
        self.assert_refused("ADR 0022\n", (PAGE, "0022", "no reason"), exceptions={(PAGE, "0022"): " "})

    # Scope

    def test_only_the_guiding_documents_are_read(self):
        outside = ("docs/architecture/adr/ARCH-0042-racine.md", "docs/architecture/arc42/09-decisions.md",
                   "docs/architecture/arc42/11-risques-dette.md", "docs/architecture/SYNTHESE.md",
                   "docs/developer/testing.md", ".claude/worktrees/copie/docs/architecture/overview.md")
        for name in outside:
            with self.subTest(name):
                self.assert_accepted(VALID, **{name: "ADR 0022\n"})
        for name in (".claude/rules/adr.md", "docs/architecture/arc42/02-contraintes.md"):
            with self.subTest(name):
                self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: VALID, name: "ADR 0022\n"},
                                          (f"{name}:1:", "0022"))

    # Empty sets

    def test_an_empty_registry_is_refused(self):
        self.assert_files_refused({**ARCHIVES, PAGE: "Rien.\n"}, ("docs/architecture/adr", "no ADR"), ("no citation",))

    def test_an_empty_archive_is_refused(self):
        self.assert_files_refused({**REGISTRY, PAGE: VALID}, ("docs/project/history/adr", "no ADR"))

    def test_a_directory_of_the_scope_without_page_is_refused(self):
        self.assert_files_refused({**REGISTRY, **ARCHIVES, RULE: VALID}, ("no Markdown page under docs/architecture",))
        self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: VALID, RULE: None}, ("no Markdown page under .claude",))
        self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: VALID, RULE: None, ".claude/settings.json": "{}"},
                                  ("no Markdown page under .claude",))

    def test_no_page_is_refused(self):
        self.assert_files_refused({**REGISTRY, **ARCHIVES, RULE: None}, ("no Markdown page under docs/architecture",),
                                  ("no Markdown page under .claude",), ("no citation",))

    def test_a_directory_that_cannot_be_listed_is_refused(self):
        with mock.patch.object(gate.gate_cli, "repository_files", side_effect=PermissionError("secret/path")):
            self.assert_refused(VALID, ("cannot be listed (PermissionError)",))

    def test_pages_without_any_citation_are_refused(self):
        self.assert_refused("Rien.\n", ("no citation",))

    def test_a_number_both_in_force_and_archived_is_refused(self):
        self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: VALID, "docs/project/history/adr/0042-x.md": ""},
                                  ("0042", "both"), ("ARCH-0042", "archived"))

    # The wiring

    def test_a_gate_that_ci_does_not_run_is_refused(self):
        tree = {**REGISTRY, **ARCHIVES, PAGE: VALID}
        gate_missing = ("no step running `python scripts/docs/check-adr-citations.py`",)
        self_test_missing = ("no step running `python scripts/docs/test_check_adr_citations.py`",)
        self.assert_files_refused({**tree, WORKFLOW: PR_CI.replace(GATE_STEP, "")}, gate_missing)
        self.assert_files_refused({**tree, WORKFLOW: PR_CI.replace(SELF_TEST_STEP, "")}, self_test_missing)
        self.assert_files_refused({**tree, WORKFLOW: "jobs:\n  invariants:\n    steps:\n"}, gate_missing, self_test_missing)
        self.assert_files_refused({**tree, WORKFLOW: None}, ("pr-ci.yml not found",))

    def test_the_wiring_is_checked_even_when_no_page_can_be_listed(self):
        with mock.patch.object(gate.gate_cli, "repository_files", side_effect=PermissionError("secret/path")):
            self.assert_files_refused({**REGISTRY, **ARCHIVES, PAGE: VALID, WORKFLOW: None},
                                      ("pr-ci.yml not found",), ("cannot be listed",))

    # An ADR in force

    def test_a_number_without_prefix_is_refused_with_the_expected_identifier(self):
        for text in ("ADR-0070", "ADR 0070", "ARCH-0042, 0070"):
            with self.subTest(text):
                self.assert_refused(f"Voir {text}.\n", (f"{PAGE}:1:", "0070", "write SEC-0070"))

    def test_the_prefix_of_another_domain_is_refused_with_the_expected_identifier(self):
        self.assert_refused("Voir ARCH-0070.\n", (f"{PAGE}:1:", "ARCH-0070", "write SEC-0070"))

    def test_another_spelling_of_the_identifier_is_refused(self):
        for text in ("sec-0070", "SEC\u20110070"):
            with self.subTest(text):
                self.assert_refused(f"Voir {text}.\n", (text, "write SEC-0070"))

    def test_the_full_identifier_is_accepted_in_text_and_in_a_link(self):
        out = self.assert_accepted("ADR ARCH-0042, SEC-0070 et [SEC-0070](adr/SEC-0070-confinement.md)\n")
        self.assertIn("4 citation", out)


if __name__ == "__main__":
    unittest.main()
