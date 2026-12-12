#!/usr/bin/env python3
"""Self-test of check-archived-change-links.py: refused and accepted cases per rule, on temporary trees."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import sys
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-archived-change-links.py"
_SPEC = importlib.util.spec_from_file_location("check_archived_change_links", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

CHANGE = "openspec/changes/archive/2026-01-01-demo"
PROPOSAL = f"{CHANGE}/proposal.md"
TARGET = "../../../../docs/SUIVI.md"
PR_CI = """jobs:
  invariants:
    steps:
      - name: gate
        run: python scripts/docs/check-archived-change-links.py
      - name: self-test
        run: python scripts/docs/test_check_archived_change_links.py -v
"""


class CheckArchivedChangeLinksTest(unittest.TestCase):

    def run_gate(self, text: str, tolerated: dict | None = None, extra: dict[str, str | None] | None = None) -> list[str]:
        """Failures on a tree whose archived proposal holds ``text``; ``extra`` adds files (``None`` removes one)."""
        files = {PROPOSAL: text, "docs/SUIVI.md": "# Suivi\n", ".github/workflows/pr-ci.yml": PR_CI, **(extra or {})}
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name, content in files.items():
                if content is not None:
                    path = root / name
                    path.parent.mkdir(parents=True, exist_ok=True)
                    path.write_text(content, encoding="utf-8")
            failures, *_ = gate.check(root, tolerated or {})
            return failures

    def assert_refused(self, text: str, *fragments: str, **kwargs) -> None:
        failures = self.run_gate(text, **kwargs)
        self.assertEqual(1, len(failures), failures)
        for fragment in fragments:
            self.assertIn(fragment, failures[0])

    # Rule 1: a relative link resolves to a path of the repository

    def test_an_existing_target_is_accepted(self):
        self.assertEqual([], self.run_gate(f"[suivi]({TARGET}) et [dossier](../../../../docs/)\n"))

    def test_an_anchor_and_a_title_do_not_hide_the_file(self):
        self.assertEqual([], self.run_gate(f'[suivi]({TARGET}#section "titre") [suivi](<{TARGET}>)\n'))
        self.assert_refused('[x](absent.md#section "titre")\n', "`absent.md#section`")

    def test_an_archiving_without_depth_recomputation_is_refused_with_the_right_target(self):
        self.assert_refused("ligne\n\n[`SUIVI.md`](../../../docs/SUIVI.md)\n",
                            f"{PROPOSAL}:3:", "`../../../docs/SUIVI.md`", f"write `{TARGET}`")

    def test_a_missing_target_is_refused_without_a_suggestion(self):
        failures = self.run_gate("[x](../../../../docs/absent.md)\n")
        self.assertEqual(1, len(failures), failures)
        self.assertNotIn("write `", failures[0])
        self.assert_refused(f"[x]({TARGET}/absent.md)\n", "SUIVI.md/absent.md")

    def test_every_broken_link_of_a_line_is_reported(self):
        self.assertEqual(2, len(self.run_gate("[a](a.md) puis [b](b.md)\n")))

    def test_a_target_in_another_case_is_refused(self):
        self.assert_refused("[x](../../../../docs/SUIVI.MD)\n", "SUIVI.MD")
        self.assert_refused("[x](../../../../Docs/SUIVI.md)\n", "Docs/SUIVI.md")

    def test_a_target_above_the_repository_is_refused(self):
        self.assert_refused("[x](../../../../../)\n", "`../../../../../`")

    def test_a_backslash_is_not_a_separator(self):
        self.assert_refused("[x](..\\..\\..\\..\\docs\\SUIVI.md)\n", "SUIVI.md")
        self.assert_refused("[x](..%5C..%5C..%5C..%5Cdocs%5CSUIVI.md)\n", "SUIVI.md")

    def test_the_root_of_the_repository_is_a_valid_target(self):
        self.assertEqual([], self.run_gate("[x](../../../../) [y](/)\n"))

    def test_a_target_from_the_root_is_read_from_the_repository(self):
        self.assertEqual([], self.run_gate("[x](/docs/SUIVI.md)\n"))
        self.assert_refused("[x](/docs/absent.md)\n", "`/docs/absent.md`")

    def test_a_reference_definition_and_an_image_are_read(self):
        self.assert_refused("[ref]: absent.md\n", "absent.md")
        self.assert_refused('[ref]: absent.md "titre"\n', "`absent.md`")
        self.assert_refused("![schema](absent.png)\n", "absent.png")

    def test_a_percent_encoded_target_is_decoded(self):
        self.assertEqual([], self.run_gate("[x](../../../../docs/mon%20plan.md)\n", extra={"docs/mon plan.md": "x"}))

    def test_a_file_of_a_nested_directory_is_read(self):
        self.assert_refused("rien\n", f"{CHANGE}/specs/demo/spec.md:1:",
                            extra={f"{CHANGE}/specs/demo/spec.md": "[x](absent.md)\n"})

    # Rule 2: code, URLs and pure anchors are not relative links

    def test_code_blocks_and_code_spans_are_not_links(self):
        self.assertEqual([], self.run_gate("```md\n[x](absent.md)\n```\n~~~\n```\n[x](absent.md)\n~~~\n"
                                           "```\n```sh\n[x](absent.md)\n```\n"
                                           "`[x](absent.md)` et ``a ` [x](absent.md)``\n"))

    def test_a_link_after_a_closed_code_block_or_span_is_read(self):
        self.assert_refused("```\ncode\n```\n`code` [x](absent.md) `code`\n", f"{PROPOSAL}:4:")

    def test_a_code_block_of_a_list_item_ends_at_its_own_fence(self):
        for marker in ("-", "1.", "2)", "- 1."):
            with self.subTest(marker=marker):
                self.assert_refused(f"{marker} ```sh\n   [x](absent.md)\n   - ```\n   ```\n[y](absent.md)\n", f"{PROPOSAL}:5:")

    def test_a_code_span_of_three_backticks_does_not_open_a_block(self):
        self.assert_refused("```code``` puis\n[x](absent.md)\n", f"{PROPOSAL}:2:")

    def test_a_link_whose_label_is_code_is_read(self):
        self.assert_refused("[`SUIVI.md`](absent.md)\n", "absent.md")

    def test_urls_and_pure_anchors_are_ignored(self):
        self.assertEqual([], self.run_gate("[a](https://example.org/x.md) [b](#section) [c](mailto:x@example.org)\n"))

    def test_a_file_with_a_line_number_or_a_drive_is_not_a_url(self):
        self.assert_refused("[x](design.md:42)\n", "`design.md:42`")
        self.assert_refused("[x](C:/docs/SUIVI.md)\n", "`C:/docs/SUIVI.md`")

    def test_a_footnote_and_a_bracketed_word_before_a_sentence_are_not_definitions(self):
        self.assertEqual([], self.run_gate("[^1]: note\n\n[Existant]: lu dans le code\n"))

    # Rule 3: the tolerance list is a ratchet

    def test_a_tolerated_link_is_accepted_in_its_file_only(self):
        tolerated = {(PROPOSAL, "absent.md"): "page removed with the tool it described"}
        self.assertEqual([], self.run_gate("[x](absent.md)\n", tolerated))
        self.assert_refused("[x](absent.md)\n", f"{CHANGE}/design.md:1:", tolerated=tolerated,
                            extra={f"{CHANGE}/design.md": "[x](absent.md)\n"})

    def test_an_obsolete_tolerance_is_refused(self):
        self.assert_refused("rien\n", "absent.md", "remove", tolerated={(PROPOSAL, "absent.md"): "gone"})
        self.assert_refused(f"[x]({TARGET})\n", "remove", tolerated={(PROPOSAL, TARGET): "gone"})

    def test_a_tolerance_without_reason_is_refused(self):
        self.assert_refused("[x](absent.md)\n", "reason", tolerated={(PROPOSAL, "absent.md"): " "})

    # Rule 4: nothing to read is a failure

    def test_a_missing_or_empty_archive_is_refused(self):
        self.assert_refused("", "openspec/changes/archive", extra={PROPOSAL: None})
        self.assert_refused("", "openspec/changes/archive", extra={PROPOSAL: None, f"{CHANGE}/note.txt": "x"})

    # Rule 5: the gate and its self-test run in the `invariants` job

    def test_a_gate_missing_from_the_invariants_job_is_refused(self):
        failures = self.run_gate("rien\n", extra={".github/workflows/pr-ci.yml": "jobs:\n  invariants:\n    steps: []\n"})
        self.assertEqual(2, len(failures), failures)

    # The repository and the command line

    def test_the_archives_of_the_repository_hold_no_broken_link(self):
        failures, files, links = gate.check(gate.DEFAULT_ROOT)
        self.assertEqual([], failures)
        self.assertGreater(files, 0)
        self.assertGreater(links, 0)

    def test_main_reports_the_failures_and_exits_with_one(self):
        with tempfile.TemporaryDirectory() as directory:
            stderr, argv = io.StringIO(), sys.argv
            sys.argv = ["check-archived-change-links.py", "--root", directory]
            try:
                with contextlib.redirect_stderr(stderr):
                    code = gate.main()
            finally:
                sys.argv = argv
        self.assertEqual(1, code)
        self.assertIn("ARCHIVED CHANGE LINKS FAILED:", stderr.getvalue())


if __name__ == "__main__":
    unittest.main()
