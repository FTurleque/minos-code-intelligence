#!/usr/bin/env python3
"""Self-test of check-archived-change-links.py: refused and accepted cases per rule, on temporary trees."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import subprocess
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

    # Rule 5: the relative links and the anchors of the current documents

    def run_current(self, text: str, name: str = "docs/developer/guide.md", **others: str) -> list[str]:
        """Failures on a tree whose current document ``name`` holds ``text``; ``page`` is ``docs/developer/page.md``."""
        extra = {name: text, "docs/developer/page.md": others.pop("page", "# Page\n\n## Nouveau titre\n")}
        return self.run_gate("rien\n", extra={**extra, **others.pop("files", {})})

    def assert_current_refused(self, text: str, *fragments: str, **others) -> None:
        failures = self.run_current(text, **others)
        self.assertEqual(1, len(failures), failures)
        for fragment in fragments:
            self.assertIn(fragment, failures[0])

    def test_an_anchor_without_heading_is_refused(self):
        self.assert_current_refused("ligne\n\n[x](page.md#ancien-titre)\n", "docs/developer/guide.md:3:",
                                    "`page.md#ancien-titre`", "no heading of `docs/developer/page.md`")
        self.assert_current_refused("# Guide\n\n[x](#absent)\n", "docs/developer/guide.md:3:", "`#absent`")
        self.assert_current_refused("[x](page.md#Nouveau-Titre)\n", "`page.md#Nouveau-Titre`")

    def test_a_moved_document_is_refused(self):
        for name, target in (("docs/developer/guide.md", "../architecture/adr/ARCH-0001-x.md"),
                             (".claude/rules/adr.md", "../../docs/architecture/adr/ARCH-0001-x.md")):
            with self.subTest(name=name):
                self.assert_current_refused(f"[x]({target})\n", f"{name}:1:", f"`{target}`", name=name)

    def test_a_current_target_in_another_case_is_refused(self):
        self.assert_current_refused("[x](Page.md)\n", "`Page.md`")

    def test_a_reference_definition_of_a_current_document_is_read(self):
        self.assert_current_refused("[x][ref]\n\n[ref]: page.md#absent\n", "docs/developer/guide.md:3:")

    def test_valid_anchors_are_accepted(self):
        page = ("# Étude des Entrées\n\n## Garde (`check-a_b.py`)\n\n## Suite\n\n## Suite\n\n## A — B : l'« été »\n\n"
                "## Voir [le _guide_](guide.md) et **tout**\n\nTitre souligné\n---\n\n## Fermé ##\n\n"
                "## Droits & `<id>`\n")
        anchors = ("étude-des-entrées", "%C3%A9tude-des-entr%C3%A9es", "garde-check-a_bpy", "suite", "suite-1",
                   "a--b--l-été-", "voir-le-guide-et-tout", "titre-souligné", "fermé",
                   "droits--id")
        for anchor in anchors:
            with self.subTest(anchor=anchor):
                self.assertEqual([], self.run_current(f"[x](page.md#{anchor})\n", page=page))
        self.assert_current_refused("[x](page.md#suite-2)\n", "`page.md#suite-2`", page=page)

    def test_a_pure_anchor_reads_its_own_document(self):
        self.assertEqual([], self.run_current("## Mon titre\n\n[x](#mon-titre)\n"))

    def test_an_explicit_html_anchor_is_accepted(self):
        page = '<a id="Choix"></a>\n\n<a name="autre"></a>\n\n`<a id="code">`\n'
        self.assertEqual([], self.run_current("[x](page.md#Choix) [y](page.md#autre)\n", page=page))
        self.assert_current_refused("[x](page.md#code)\n", "`page.md#code`", page=page)

    def test_a_heading_in_code_in_a_comment_or_in_the_front_matter_is_not_an_anchor(self):
        for page in ("```sh\n# faux\n```\n", "<!--\n# faux\n-->\n", "---\nfaux\n---\n\n# Page\n"):
            with self.subTest(page=page):
                self.assert_current_refused("[x](page.md#faux)\n", "`page.md#faux`", page=page)

    def test_code_comments_and_urls_of_a_current_document_are_not_links(self):
        self.assertEqual([], self.run_current("```md\n[x](absent.md)\n```\n`[x](absent.md)`\n<!-- [x](absent.md) -->\n"
                                              "<!--\n[x](absent.md)\n--> [y](https://example.org/x.md#z)\n"))
        self.assert_current_refused("`<!--` [x](absent.md) `-->`\n", "`absent.md`")
        self.assert_current_refused("<!--\n--> [x](absent.md)\n", "docs/developer/guide.md:2:")

    def test_only_the_existence_of_a_file_that_is_not_markdown_is_checked(self):
        files = {"src/A.java": "class A {}\n"}
        self.assertEqual([], self.run_current("[x](../../src/A.java#L12) [y](../../src/#z)\n", files=files))
        self.assert_current_refused("[x](../../src/B.java#L12)\n", "`../../src/B.java#L12`", files=files)

    def test_every_current_zone_is_read_beside_a_dated_audit_that_is_not(self):
        broken = "[x](absent.md)\n"
        for name in ("docs/architecture/adr/ARCH-0001-x.md", "docs/user/guide.md", "docs/project/roadmap/M1_EXECUTION.md",
                     "docs/project/governance/STATUS.md", "docs/project/sprints/SPR-01/SUIVI.md",
                     ".claude/agents/reviewer.md"):
            with self.subTest(name=name):
                self.assert_current_refused(broken, f"{name}:1:", "`absent.md`", name=name)
        self.assertEqual([], self.run_current(broken, name="docs/project/audits/2026-01-01/SUIVI.md"))

    def test_history_audits_and_nested_checkouts_are_not_read(self):
        broken = "[x](absent.md) [y](#absent)\n"
        for name in ("docs/project/audits/archive/2026-01-01/RAPPORT.md", "docs/project/history/adr/0001-x.md",
                     ".claude/worktrees/demo/docs/guide.md", "README.md"):
            with self.subTest(name=name):
                self.assertEqual([], self.run_current(broken, name=name))
        self.assertEqual([], self.run_current(broken, name="docs/clone/guide.md", files={"docs/clone/.git": "gitdir: x\n"}))

    def test_the_anchors_of_an_archived_change_are_not_checked(self):
        self.assertEqual([], self.run_gate(f"[x]({TARGET}#absent) [y](#absent)\n"))

    def test_a_broken_link_of_a_current_document_is_never_tolerated(self):
        entry = {("docs/developer/guide.md", "absent.md"): "gone"}
        failures = self.run_gate("rien\n", entry, {"docs/developer/guide.md": "[x](absent.md)\n"})
        self.assertEqual(2, len(failures), failures)

    def test_a_tree_without_current_document_is_refused(self):
        self.assert_refused("rien\n", "docs", ".claude", extra={"docs/SUIVI.md": None})

    def test_only_the_tracked_files_of_a_git_repository_are_read(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "docs").mkdir()
            for name in ("été.md", "local.md"):
                (root / "docs" / name).write_text("[x](absent.md)\n", encoding="utf-8")
            for arguments in (("init", "--quiet"), ("add", "docs/été.md")):
                subprocess.run(["git", "-C", directory, *arguments], check=True, capture_output=True)
            self.assertEqual([root / "docs/été.md"], gate.current_documents(root))

    def test_a_git_repository_that_git_cannot_read_is_a_failure(self):
        self.assert_refused("rien\n", "git ls-files", extra={".git": "gitdir: absent\n"})

    # Rule 6: the gate and its self-test run in the `invariants` job

    def test_a_gate_missing_from_the_invariants_job_is_refused(self):
        failures = self.run_gate("rien\n", extra={".github/workflows/pr-ci.yml": "jobs:\n  invariants:\n    steps: []\n"})
        self.assertEqual(2, len(failures), failures)

    # The repository and the command line

    def test_the_archives_of_the_repository_hold_no_broken_link(self):
        failures, *counters = gate.check(gate.DEFAULT_ROOT)
        self.assertEqual([], failures)
        self.assertEqual(4, len(counters))
        for counter in counters:
            self.assertGreater(counter, 0)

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
