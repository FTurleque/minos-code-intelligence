#!/usr/bin/env python3
"""Self-test of check-agent-memory.py: one refused and one accepted case per rule, on temporary trees."""
from __future__ import annotations

import importlib.util
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-agent-memory.py"
_SPEC = importlib.util.spec_from_file_location("check_agent_memory", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

REPOSITORY = Path(__file__).resolve().parents[2]
AGENT = ".claude/agent-memory/agent"
INDEX = f"{AGENT}/MEMORY.md"
LESSON = f"{AGENT}/feedback_lesson.md"
PR_CI = """jobs:
  invariants:
    steps:
      - name: gate
        run: python scripts/quality/check-agent-memory.py
      - name: self-test
        run: python scripts/quality/test_check_agent_memory.py -v
"""


def memory(kind: str = "feedback", header: str = "name: lesson\ndescription: a lasting lesson\n") -> str:
    return f"---\n{header}metadata:\n  type: {kind}\n---\n\nThe lesson.\n"


class CheckAgentMemoryTest(unittest.TestCase):

    def run_gate(self, overrides: dict[str, str | bytes | None] | None = None) -> list[str]:
        """Builds an accepted tree, applies ``overrides`` (``None`` leaves a file out), and returns the failures."""
        files: dict[str, str | bytes | None] = {
            INDEX: "Lasting lessons only.\n\n- [Lesson](feedback_lesson.md) - a hook\n",
            LESSON: memory(),
            ".github/workflows/pr-ci.yml": PR_CI,
        }
        files.update(overrides or {})
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name, content in files.items():
                if content is None:
                    continue
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(content if isinstance(content, bytes) else content.encode("utf-8"))
            return gate.check(root)[0]

    def test_an_indexed_lesson_is_accepted(self):
        self.assertEqual([], self.run_gate())
        self.assertEqual([], self.run_gate({LESSON: memory("reference")}))

    def test_windows_line_endings_are_accepted(self):
        self.assertEqual([], self.run_gate({LESSON: memory().replace("\n", "\r\n").encode("utf-8")}))

    def test_a_project_or_user_memory_is_refused(self):
        for kind in ("project", "user", "Project", "note"):
            with self.subTest(kind=kind):
                failures = self.run_gate({LESSON: memory(kind)})
                self.assertEqual(1, len(failures), failures)
                self.assertIn(LESSON, failures[0])
                self.assertIn(f"`{kind}`", failures[0])

    def test_a_memory_named_after_a_project_is_refused_whatever_its_type(self):
        for name in ("project_sprint.md", "user_role.md", "Project-sprint.md"):
            with self.subTest(name=name):
                failures = self.run_gate({LESSON: None, f"{AGENT}/{name}": memory(), INDEX: f"- [Sprint]({name})\n"})
                self.assertEqual(1, len(failures), failures)
                self.assertIn(f"{AGENT}/{name}", failures[0])

    def test_a_memory_without_a_readable_header_is_refused(self):
        variants = {
            "no header": "The lesson.\n",
            "header not closed": "---\nname: lesson\ndescription: x\nmetadata:\n  type: feedback\n",
            "no type": "---\nname: lesson\ndescription: x\n---\n\nThe lesson.\n",
            "two types": "---\nname: lesson\ndescription: x\ntype: feedback\nmetadata:\n  type: project\n---\n",
            "no description": memory(header="name: lesson\n"),
            "no name": memory(header="description: x\n"),
            "empty name": memory(header="name:\ndescription: x\n"),
            "not UTF-8": b"---\nname: \xff\n---\n",
            "unquoted colon": memory(header="name: lesson\ndescription: a : b\n"),
            "folded value": memory(header="name: lesson\ndescription: >\n  type: feedback\n"),
            "inline metadata": "---\nname: lesson\ndescription: x\ntype: feedback\nmetadata: {type: project}\n---\n",
            "quoted key": memory().replace("  type: feedback\n", "  type: feedback\n  \"type\": project\n"),
            "type outside metadata": "---\nname: lesson\ndescription: x\ntype: feedback\n---\n",
        }
        for label, content in variants.items():
            with self.subTest(variant=label):
                failures = self.run_gate({LESSON: content})
                self.assertEqual(1, len(failures), failures)
                self.assertIn(LESSON, failures[0])

    def test_a_quoted_value_and_another_metadata_key_are_accepted(self):
        content = memory(header='name: lesson\ndescription: "a : b # c"\n').replace("metadata:\n", "metadata:\n  source: session\n")
        self.assertEqual([], self.run_gate({LESSON: content}))

    def test_a_folder_named_after_a_project_is_refused(self):
        name = "project_sprint/lesson.md"
        failures = self.run_gate({f"{AGENT}/{name}": memory(), INDEX: f"- [Lesson](feedback_lesson.md)\n- [Other]({name})\n"})
        self.assertEqual(1, len(failures), failures)
        self.assertIn(name, failures[0])

    def test_a_file_that_is_no_markdown_is_refused(self):
        for name in ("sprint.txt", "sprint.markdown", "lesson.MD"):
            with self.subTest(name=name):
                failures = self.run_gate({f"{AGENT}/{name}": memory()})
                self.assertTrue(any(f"{name} is not a `.md` file" in failure for failure in failures), failures)

    def test_a_file_outside_of_an_agent_folder_is_refused(self):
        failures = self.run_gate({".claude/agent-memory/lesson.md": memory()})
        self.assertEqual([".claude/agent-memory/lesson.md belongs to no agent folder: no index links it"], failures)

    def test_a_link_outside_of_an_index_entry_is_refused(self):
        for line in ("* [Gone](reference_gone.md)", "  - [Gone](reference_gone.md)", "See [Gone](reference_gone.md)"):
            with self.subTest(line=line):
                failures = self.run_gate({INDEX: f"- [Lesson](feedback_lesson.md)\n{line}\n"})
                self.assertEqual(2, len(failures), failures)
                self.assertTrue(any("outside of a `- [title](file)` entry" in failure for failure in failures), failures)
                self.assertTrue(any("reference_gone.md, which does not exist" in failure for failure in failures), failures)

    def test_a_type_written_elsewhere_or_twice_is_refused(self):
        variants = {
            "top-level type beside a valid one": memory(header="name: lesson\ndescription: x\ntype: project\n"),
            "metadata type given twice": "---\nname: lesson\ndescription: x\nmetadata:\n  type: project\n  type: reference\n---\n",
            "type indented under name": "---\nname: lesson\n  type: feedback\ndescription: x\n---\n",
        }
        for label, content in variants.items():
            with self.subTest(variant=label):
                failures = self.run_gate({LESSON: content})
                self.assertEqual(1, len(failures), failures)
                self.assertIn(LESSON, failures[0])

    def test_a_file_named_after_a_project_in_a_sub_folder_is_refused(self):
        name = "x/project_y.md"
        failures = self.run_gate({f"{AGENT}/{name}": memory(), INDEX: f"- [Lesson](feedback_lesson.md)\n- [Other]({name})\n"})
        self.assertEqual(1, len(failures), failures)
        self.assertIn(f"{AGENT}/{name}", failures[0])

    def test_a_quoted_type_is_accepted(self):
        self.assertEqual([], self.run_gate({LESSON: memory('"reference"')}))

    def test_text_before_the_header_is_refused(self):
        failures = self.run_gate({LESSON: "A note.\n" + memory()})
        self.assertEqual(1, len(failures), failures)
        self.assertIn(LESSON, failures[0])

    def test_a_type_written_in_the_body_does_not_count(self):
        self.assertEqual([], self.run_gate({LESSON: memory() + "\ntype: project\n"}))

    def test_a_memory_absent_from_the_index_is_refused(self):
        failures = self.run_gate({f"{AGENT}/reference_other.md": memory("reference")})
        self.assertEqual(1, len(failures), failures)
        self.assertIn("reference_other.md", failures[0])

    def test_a_memory_in_a_sub_folder_is_read_and_must_be_indexed(self):
        nested = f"{AGENT}/old/sprint.md"
        failures = self.run_gate({nested: memory("project")})
        self.assertTrue(any("`project`" in failure for failure in failures), failures)
        self.assertTrue(any(INDEX in failure for failure in failures), failures)

    def test_an_index_entry_without_its_file_is_refused(self):
        failures = self.run_gate({INDEX: "- [Lesson](feedback_lesson.md)\n- [Gone](reference_gone.md)\n"})
        self.assertEqual(1, len(failures), failures)
        self.assertIn("reference_gone.md", failures[0])

    def test_a_file_indexed_twice_is_refused(self):
        failures = self.run_gate({INDEX: "- [Lesson](feedback_lesson.md)\n- [Again](feedback_lesson.md)\n"})
        self.assertEqual(1, len(failures), failures)
        self.assertIn("feedback_lesson.md", failures[0])

    def test_an_agent_without_index_is_refused(self):
        failures = self.run_gate({INDEX: None})
        self.assertEqual(1, len(failures), failures)
        self.assertIn(INDEX, failures[0])

    def test_an_unreadable_index_is_refused_without_a_crash(self):
        failures = self.run_gate({INDEX: b"- [Lesson](feedback_lesson.md) \xff\n"})
        self.assertEqual(1, len(failures), failures)
        self.assertIn(f"{INDEX} is not readable as UTF-8", failures[0])

    def test_a_tree_without_agent_memory_is_refused(self):
        self.assertEqual([".claude/agent-memory holds no agent memory: nothing would be checked"],
                         self.run_gate({INDEX: None, LESSON: None}))

    def test_a_gate_missing_from_the_invariants_job_is_refused(self):
        for script in ("check-agent-memory.py", "test_check_agent_memory.py"):
            with self.subTest(script=script):
                self.assertTrue(self.run_gate({".github/workflows/pr-ci.yml": PR_CI.replace(f"quality/{script}", "quality/other.py")}))

    def test_the_repository_is_accepted(self):
        failures, agents, memories = gate.check(REPOSITORY)
        self.assertEqual([], failures)
        self.assertGreaterEqual(agents, 1)
        self.assertGreaterEqual(memories, 1)


if __name__ == "__main__":
    unittest.main()
