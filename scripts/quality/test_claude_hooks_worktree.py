#!/usr/bin/env python3
"""Auto-test des hooks `.claude/hooks/` quand la session travaille dans un arbre de travail.

Chaque hook est lancé comme le fait Claude Code : événement JSON sur l'entrée standard, `CLAUDE_PROJECT_DIR`
désignant le dossier principal. Les dépôts sont temporaires : un dossier principal sur `main` et un arbre de
travail sous `.claude/worktrees/` sur une branche thématique. `guard_bash.py` a son propre auto-test
(`test_guard_bash_hook.py`), dont celui-ci reprend la fabrique de dépôts.
"""
from __future__ import annotations

import importlib.util
import json
import os
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

from test_guard_bash_hook import Layout, environment, run_git

HOOKS = Path(__file__).resolve().parents[2] / ".claude" / "hooks"

PROTECTED = (
    "openspec/changes/archive/2026-01-01-x/tasks.md",
    "openspec/specs/capacite/spec.md",
    "docs/project/audits/archive/2026-01-01/README.md",
    "docs/project/audits/2026-01-01/versions/2026-01-05/etat.md",
    "docs/project/history/releve.md",
    "minos-app/src/test/resources/characterization/golden.json",
    ".github/workflows/pr-ci.yml",
    ".github/required-checks.json",
    "scripts/architecture/private-io-allowlist.json",
    "docs/project/history/adr/ARCH-0001-ancien.md",
    "LICENSE",
    "SECURITY.md",
    "CONTRIBUTING.md",
    ".gitleaks.toml",
    ".claude/settings.json",
    ".claude/settings.local.json",
    ".claude/hooks/guard_bash.py",
)
GENERATED = (
    "target/classes/A.class",
    "minos-domain/target/surefire-reports/x.xml",
    "minos-intellij/build/libs/x.jar",
    ".intellijPlatform/cache.txt",
    "minos-intellij/.intellijPlatform/cache.txt",
    "docs/developer/generated/product-facts.md",
)
ADR = "docs/architecture/adr/ARCH-9999-exemple.md"
UNUSUAL = (
    "docs/project/sprints/campaigns/x.json::$DATA",
    "docs/project/sprints/campaigns/x.json.",
    "docs/project/sprints/campaigns/x.json ",
    ".git::$INDEX_ALLOCATION/config",
    ".git./config",
    ".claude/settings.json.",
    ".claude/settings.json::$DATA",
    ".claude/hooks./x.py",
    ".claude/hooks /x.py",
    "src/A.java:flux",
    "src/.../A.java",
)


def write(base: Path, relative: str, text: str = "contenu\n") -> Path:
    path = base / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(text.encode("utf-8"))
    return path


class HookCase(unittest.TestCase):
    def setUp(self) -> None:
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.base = Path(temporary.name).resolve()
        layout = Layout(self.base, "main", "fix/theme")
        self.root, self.tree = layout.root, layout.tree

    def run_hook(self, name: str, event: dict, **extra: str) -> dict:
        """La sortie `hookSpecificOutput` du hook, ou {} quand il ne dit rien."""
        done = subprocess.run(
            [sys.executable, str(HOOKS / name)], input=json.dumps(event), capture_output=True, text=True,
            encoding="utf-8", env=environment(CLAUDE_PROJECT_DIR=str(self.root), **extra), cwd=self.root, check=False)
        self.assertEqual(0, done.returncode, done.stderr)
        return json.loads(done.stdout)["hookSpecificOutput"] if done.stdout.strip() else {}


class GuardPathsTest(HookCase):
    def judge(self, path: Path | str, cwd: Path | None = None, content: str = "x",
              field: str = "file_path") -> tuple[str, str]:
        """(`deny`, `ask` ou `passe`, motif)."""
        event = {"tool_name": "Write", "tool_input": {field: str(path), "content": content},
                 "cwd": str(cwd or self.tree)}
        out = self.run_hook("guard_paths.py", event)
        return out.get("permissionDecision", "passe"), out.get("permissionDecisionReason", "")

    def expect(self, decision: str, relative: str, base: Path) -> None:
        with self.subTest(base=base.name, relative=relative):
            self.assertEqual(decision, self.judge(base / relative)[0])

    def test_protected_files_ask_in_the_main_folder_and_in_a_tree(self) -> None:
        for base in (self.root, self.tree):
            for relative in PROTECTED:
                write(base, relative)
                self.expect("ask", relative, base)

    def test_the_files_of_the_agent_guards_are_matched_whatever_their_case(self) -> None:
        for base in (self.root, self.tree):
            for relative in (".CLAUDE/Hooks/Guard_Bash.py", ".Claude/Settings.JSON", ".claude/settings.local.JSON"):
                self.expect("ask", relative, base)

    def test_a_git_folder_or_file_asks_at_any_level_whatever_its_case(self) -> None:
        nested = ("depot/.git/config", "depot/.GIT/config", "depot/.git", "depot/GIT~1/config", "docs/architecture/adr/.git/config",
                  "docs/project/audits/2026-01-01/versions/2026-01-05/.git/config")
        for base, own in ((self.root, (".git/fury/x.json", ".git/config", ".git/hooks/pre-commit", ".GIT/config")),
                          (self.tree, (".git", ".GIT"))):
            for relative in (*own, *nested):
                self.expect("ask", relative, base)
        self.assertIn("Dossier Git", self.judge(self.root / ".git/config")[1])

    def test_a_path_that_is_not_the_one_of_an_ordinary_file_is_denied(self) -> None:
        for base in (self.root, self.tree):
            for relative in UNUSUAL:
                self.expect("deny", relative, base)
        self.assertEqual("deny", self.judge("docs/x.md.", cwd=self.tree)[0])
        self.assertIn("fichier ordinaire du dépôt", self.judge(self.tree / "docs/x.md.")[1])

    def test_an_ordinary_path_is_not_mistaken_for_another_one(self) -> None:
        for relative in ("docs/../src/A.java", "./src/A.java", ".editorconfig", "src/a.b.c", "docs/un nom.md"):
            self.expect("passe", str(self.tree) + "/" + relative, self.tree)
        self.expect("passe", "note.txt.", self.base / "hors-depot")

    def test_a_git_folder_outside_the_repository_asks_too(self) -> None:
        for relative in (".git/config", ".GIT/hooks/pre-commit", ".git./config", ".git::$INDEX_ALLOCATION/config"):
            self.expect("ask", relative, self.base / "autre")
        for relative in ("notes.txt", ".gitignore", "autre.git/config"):
            self.expect("passe", relative, self.base / "autre")
        self.assertNotIn(self.base.name, self.judge(self.base / "autre/.git/config")[1])

    def test_a_session_started_in_a_tree_keeps_the_git_folder_of_the_main_folder(self) -> None:
        main, self.root = self.root, self.tree
        for relative in (".git/config", ".git/fury/x.json", ".git/hooks/pre-commit"):
            self.expect("ask", relative, main)
        self.expect("ask", ".git", self.tree)
        self.expect("ask", "LICENSE", self.tree)

    def test_a_session_started_in_a_tree_judges_the_files_of_the_main_folder_too(self) -> None:
        main, self.root = self.root, self.tree
        write(main, ".claude/worktrees/autre/.git", "gitdir: ailleurs\n")
        for base in (main, self.tree, main / ".claude/worktrees/autre"):
            write(base, "LICENSE")
            for decision, relative in (("ask", "LICENSE"), ("ask", ".claude/settings.json"), ("ask", ".claude/hooks/x.py"),
                                       ("deny", "target/x"), ("deny", "docs/x.md."), ("passe", "src/A.java")):
                self.expect(decision, relative, base)
        self.expect("passe", "LICENSE", self.base / "hors-depot")

    def test_a_tree_outside_the_main_folder_is_judged_with_it(self) -> None:
        main, self.root = self.root, self.base / "ailleurs"
        write(self.root, ".git", f"gitdir: {main / '.git/worktrees/ailleurs'}\n")
        for base in (main, self.root):
            self.expect("ask", "LICENSE", base)
            self.expect("passe", "src/A.java", base)

    def test_a_tree_whose_main_folder_is_unknown_is_judged_alone(self) -> None:
        self.root = self.base / "seul"
        for content in ("gitdir: ailleurs\n", "gitdir: ../depot/.git/modules/seul\n", "illisible\n", ""):
            with self.subTest(content=content):
                write(self.root, ".git", content)
                self.expect("ask", "LICENSE", self.root)
                self.expect("passe", "LICENSE", self.base / "depot")

    @unittest.skipUnless(os.name == "nt", "chemins de Windows")
    def test_an_absolute_windows_path_is_judged_like_any_other(self) -> None:
        for prefix in ("\\\\?\\", "\\\\.\\", "//?/"):
            for base in (self.root, self.tree):
                for decision, relative in (("ask", ".git/config" if base == self.root else ".git"), ("ask", "LICENSE"),
                                           ("deny", "target/x"), ("deny", "docs/x.md."), ("passe", "src/A.java")):
                    with self.subTest(prefix=prefix, base=base.name, relative=relative):
                        self.assertEqual(decision, self.judge(prefix + str(base / relative))[0])

    def test_a_name_that_only_starts_or_ends_like_the_git_folder_passes(self) -> None:
        for base in (self.root, self.tree):
            for relative in (".gitignore", ".gitattributes", "depot/.gitignore", ".github/CODEOWNERS", "depot.git/config"):
                self.expect("passe", relative, base)

    def test_generated_files_are_denied_in_the_main_folder_and_in_a_tree(self) -> None:
        for base in (self.root, self.tree):
            for relative in GENERATED:
                self.expect("deny", relative, base)

    def test_ordinary_files_pass(self) -> None:
        for base in (self.root, self.tree):
            self.expect("passe", "minos-domain/src/main/java/A.java", base)
            self.expect("passe", ".claude/rules/exemple.md", base)  # another file of `.claude/` is not protected
        self.expect("passe", "LICENSE", self.base / "hors-depot")

    def test_reasons_name_the_path_inside_the_tree(self) -> None:
        for relative, content in (("openspec/specs/c/spec.md", "x"), ("target/x", "x"),
                                  ("notes.txt", "AKIA" + "A" * 16)):
            with self.subTest(relative=relative):
                reason = self.judge(self.tree / relative, content=content)[1]
                self.assertIn(relative, reason)
                self.assertNotIn(".claude/worktrees", reason)

    def test_an_existing_adr_is_the_one_of_the_edited_tree(self) -> None:
        write(self.tree, ADR)
        self.expect("ask", ADR, self.tree)
        self.expect("passe", ADR, self.root)  # absent du dossier principal : création libre

    def test_an_adr_only_in_the_main_folder_is_new_in_a_tree(self) -> None:
        write(self.root, ADR)
        self.expect("passe", ADR, self.tree)
        self.expect("ask", ADR, self.root)

    def test_a_new_dated_version_of_an_audit_is_created_freely_but_an_existing_one_is_frozen(self) -> None:
        dated = "docs/project/audits/2026-01-01/versions/2026-01-05/etat.md"
        self.expect("passe", dated, self.tree)  # nouvelle vérification : nouveau dossier daté
        write(self.tree, dated)
        self.expect("ask", dated, self.tree)
        self.assertIn("figé", self.judge(self.tree / dated)[1])

    def test_a_file_added_to_an_existing_dated_version_asks(self) -> None:
        versions = "docs/project/audits/2026-01-01/versions"
        write(self.tree, f"{versions}/2026-01-05/etat.md")
        for relative in (f"{versions}/2026-01-05/nouveau.md", f"{versions}/2026-01-05/sous/nouveau.md"):
            self.expect("ask", relative, self.tree)
            self.expect("passe", relative, self.root)  # dossier daté absent de cet arbre : création libre
        self.expect("passe", f"{versions}/2026-01-09/etat.md", self.tree)

    def test_a_versions_folder_of_the_archive_is_not_created_freely(self) -> None:
        self.expect("ask", "docs/project/audits/archive/versions/x.md", self.tree)
        self.expect("ask", "docs/project/audits/archive/versions/2026-01-05/x.md", self.tree)

    def test_the_index_of_the_versions_and_the_files_of_the_audit_are_not_frozen(self) -> None:
        for relative in ("docs/project/audits/2026-01-01/versions/README.md",
                         "docs/project/audits/2026-01-01/SUIVI.md"):
            write(self.tree, relative)
            self.expect("passe", relative, self.tree)

    def test_a_new_file_of_an_archived_audit_still_asks(self) -> None:
        self.expect("ask", "docs/project/audits/archive/2026-01-01/nouveau.md", self.tree)

    def test_the_tree_of_the_file_counts_not_the_one_of_the_session(self) -> None:
        self.assertEqual("ask", self.judge(self.tree / "LICENSE", cwd=self.root)[0])
        self.assertEqual("ask", self.judge(self.root / "LICENSE", cwd=self.tree)[0])

    def test_a_relative_path_starts_from_the_directory_of_the_event(self) -> None:
        write(self.tree, ADR)
        self.assertEqual("ask", self.judge(ADR, cwd=self.tree)[0])
        self.assertEqual("ask", self.judge("workflows/ci.yml", cwd=self.tree / ".github")[0])

    def test_an_independent_clone_inside_the_folder_is_not_a_working_tree(self) -> None:
        for base in (self.root, self.tree):
            clone = base / "target" / "depot-de-test"
            (clone / ".git").mkdir(parents=True)
            self.expect("deny", "target/depot-de-test/src/A.java", base)

    def test_notebook_paths_are_judged_too(self) -> None:
        self.assertEqual("ask", self.judge(self.tree / "openspec/specs/a.ipynb", field="notebook_path")[0])


class GuardPathsInternalErrorTest(HookCase):
    """guard_paths.py asks instead of letting a write through when it cannot judge it."""

    def guard(self, stdin: str, hooks: Path = HOOKS) -> dict:
        done = subprocess.run(
            [sys.executable, str(hooks / "guard_paths.py")], input=stdin, capture_output=True, text=True,
            encoding="utf-8", env=environment(CLAUDE_PROJECT_DIR=str(self.root)), cwd=self.root, check=False)
        self.assertEqual(0, done.returncode, done.stderr)
        return json.loads(done.stdout)["hookSpecificOutput"] if done.stdout.strip() else {}

    def event(self, file_path: str) -> str:
        return json.dumps({"tool_name": "Write", "cwd": str(self.root),
                           "tool_input": {"file_path": file_path, "content": "x"}})

    def asks(self, output: dict) -> str:
        self.assertEqual("ask", output.get("permissionDecision"), output)
        reason = output["permissionDecisionReason"]
        self.assertIn("guard_paths.py", reason)
        self.assertNotIn(str(self.base), reason)
        return reason

    def test_an_event_that_cannot_be_read_asks(self) -> None:
        for stdin in ("", "pas du JSON", "[]", "null", '{"tool_input": "texte"}'):
            with self.subTest(stdin=stdin):
                self.asks(self.guard(stdin))

    def test_an_exception_while_judging_asks(self) -> None:
        event = {"tool_name": "MultiEdit", "cwd": str(self.root),
                 "tool_input": {"file_path": "src/A.java", "edits": 5}}
        self.assertIn("TypeError", self.asks(self.guard(json.dumps(event))))

    def test_a_module_that_cannot_be_imported_asks(self) -> None:
        for broken in ("_common.py", "_campaign.py"):
            with self.subTest(broken=broken):
                copy = self.base / f"hooks-{broken}"
                copy.mkdir()
                for source in HOOKS.glob("*.py"):
                    write(copy, source.name, source.read_text(encoding="utf-8"))
                write(copy, broken, "def inachevee(:\n")
                self.assertIn("SyntaxError", self.asks(self.guard(self.event("src/A.java"), copy)))

    def test_an_ordinary_write_and_an_event_without_a_path_still_pass(self) -> None:
        self.assertEqual({}, self.guard(self.event(str(self.root / "src" / "A.java"))))
        self.assertEqual({}, self.guard("{}"))


@unittest.skipUnless(os.name == "nt", "chemins de Windows")
class SameFileTest(HookCase):
    """Un fichier du dépôt garde sa règle, quelle que soit l'écriture de son chemin."""

    def share(self, base: Path, host: str = "localhost") -> Path:
        path = Path(f"//{host}/" + str(base).replace(":", "$", 1))
        if not path.is_dir():
            self.skipTest("partage administratif absent")
        return path

    def decision(self, path: Path | str) -> str:
        event = {"tool_name": "Write", "tool_input": {"file_path": str(path), "content": "x"}, "cwd": str(self.root)}
        return self.run_hook("guard_paths.py", event).get("permissionDecision", "passe")

    def test_a_file_of_the_repository_keeps_its_rule(self) -> None:
        for host in ("localhost", "127.0.0.1", os.environ["COMPUTERNAME"]):
            for base in (self.root, self.tree):
                share = self.share(base, host)
                for decision, relative in (("ask", ".git/config" if base == self.root else ".git"), ("ask", "LICENSE"),
                                           ("ask", ".claude/settings.json"), ("ask", ".claude/hooks/x.py"),
                                           ("deny", "target/x"), ("deny", "docs/x.md."), ("passe", "src/A.java")):
                    with self.subTest(base=base.name, relative=relative):
                        self.assertEqual(decision, self.decision(str(share) + "/" + relative))

    def test_the_long_form_of_the_path_keeps_its_rule(self) -> None:
        share = str(self.share(self.root))
        self.assertEqual("ask", self.decision("\\\\?\\UNC\\" + share[2:] + "\\LICENSE"))

    def test_a_file_outside_the_repository_still_passes(self) -> None:
        self.assertEqual("passe", self.decision(self.share(self.base) / "autre/LICENSE"))
        self.assertEqual("ask", self.decision(self.share(self.base) / "autre/.git/config"))

    def test_an_accepted_manifest_is_recorded(self) -> None:
        relative = CampaignTest.MANIFEST
        tree = self.root / ".claude/worktrees/fury-x"
        write(tree, ".git", "gitdir: ailleurs\n")
        write(tree, ADR)
        write(tree, relative, json.dumps({"campaign": "x", "approved": True, "authorized_files": [ADR]}))
        self.assertEqual("ask", self.decision(self.share(tree) / ADR))
        self.run_hook("post_edit.py", {"tool_input": {"file_path": str(self.share(tree) / relative)}, "cwd": str(self.root)})
        self.assertEqual("passe", self.decision(self.share(tree) / ADR))

    def test_another_machine_is_judged_without_waiting_for_it(self) -> None:
        start = time.monotonic()
        self.assertEqual("passe", self.decision("//192.0.2.1/partage/a/b/LICENSE"))
        self.assertEqual("ask", self.decision("//192.0.2.1/partage/a/.git/config"))
        self.assertLess(time.monotonic() - start, 15)


class CampaignTest(HookCase):
    """Une campagne FURY approuvée ouvre les ADR qu'elle liste, et rien d'autre."""

    MANIFEST = "docs/project/sprints/campaigns/x.json"
    ARCHIVED = "docs/project/history/adr/mise-en-oeuvre/DATA-0001-exemple.md"
    RECORD = "docs/project/history/releve.md"  # protected, and not a decision

    def campaign_tree(self, name: str = "fury-x", confirmed: bool = True, folder: str = ".claude/worktrees",
                      **changes: object) -> Path:
        """L'arbre d'une campagne et son manifeste, dont l'écriture a été acceptée si `confirmed`."""
        tree = self.root / folder / name
        write(tree, ".git", "gitdir: ailleurs\n")
        plan = {"campaign": "x", "approved": True,
                "authorized_files": [ADR, self.ARCHIVED, self.RECORD, "LICENSE", ".claude/settings.json"], **changes}
        write(tree, self.MANIFEST, json.dumps(plan))
        for relative in (ADR, self.ARCHIVED, "docs/architecture/adr/ARCH-9998-autre.md"):
            write(tree, relative)
        if confirmed:
            self.run_hook("post_edit.py", {"tool_input": {"file_path": str(tree / self.MANIFEST)}, "cwd": str(self.root)})
        return tree

    def decision(self, path: Path, **tool_input: object) -> tuple[str, str]:
        event = {"tool_name": "Edit", "tool_input": {"file_path": str(path), **(tool_input or {"content": "x"})},
                 "cwd": str(self.root)}
        out = self.run_hook("guard_paths.py", event)
        return out.get("permissionDecision", "passe"), out.get("permissionDecisionReason", "")

    def test_the_listed_decisions_pass_in_the_trees_of_the_campaign(self) -> None:
        for name in ("fury-x", "fury-x-c2"):
            tree = self.campaign_tree(name)
            for relative in (ADR, self.ARCHIVED):
                with self.subTest(tree=name, relative=relative):
                    self.assertEqual("passe", self.decision(tree / relative)[0])

    def test_anything_else_still_asks(self) -> None:
        tree = self.campaign_tree()
        write(self.root, ADR)
        for path in (tree / "docs/architecture/adr/ARCH-9998-autre.md", tree / self.RECORD, tree / "LICENSE",
                     tree / ".claude/settings.json", self.root / ADR):
            with self.subTest(path=path.name):
                self.assertEqual("ask", self.decision(path)[0])

    def test_another_campaign_or_a_plan_without_approval_opens_nothing(self) -> None:
        for name, changes in (("fury-y", {}), ("autre", {}), ("fury-x", {"approved": False}),
                              ("fury-x", {"authorized_files": ADR})):
            with self.subTest(tree=name, changes=changes):
                self.assertEqual("ask", self.decision(self.campaign_tree(name, **changes) / ADR)[0])

    def test_opening_a_decision_is_confirmed_once_with_its_name(self) -> None:
        tree = self.campaign_tree(approved=False)
        self.assertEqual("ask", self.decision(tree / ADR)[0])
        manifest = tree / self.MANIFEST
        decision, reason = self.decision(manifest, old_string="false", new_string="true")
        self.assertEqual("ask", decision)
        self.assertIn(ADR, reason)
        self.campaign_tree()
        self.assertEqual("passe", self.decision(manifest, old_string='"campaign"', new_string='"note": 1, "campaign"')[0])
        self.assertEqual("deny", self.decision(manifest, old_string="absent", new_string="x")[0])

    def test_every_form_of_edit_that_opens_a_decision_names_it(self) -> None:
        # The first occurrence of the replaced text, or the first edit alone, opens nothing.
        approve, name = {"old_string": "false", "new_string": "true"}, {"old_string": '"CIBLE"', "new_string": f'"{ADR}"'}
        for label, plan, tool_input in (
                ("simple", {"approved": False, "authorized_files": [ADR]}, approve),
                ("remplacement global", {"authorized_files": ["note CIBLE", "CIBLE"]},
                 {"old_string": "CIBLE", "new_string": ADR, "replace_all": True}),
                ("multiple", {"approved": False, "authorized_files": ["CIBLE"]}, {"edits": [approve, name]})):
            with self.subTest(edition=label):
                tree = self.campaign_tree(confirmed=False, **plan)
                decision, reason = self.decision(tree / self.MANIFEST, **tool_input)
                self.assertEqual("ask", decision)
                self.assertIn(ADR, reason)

    def test_an_edit_whose_result_cannot_be_read_is_denied(self) -> None:
        manifest = self.campaign_tree() / self.MANIFEST
        decision, reason = self.decision(manifest.with_name("absent.json"), old_string="", new_string="{}")
        self.assertEqual("deny", decision)
        self.assertIn("réécrire le fichier entier", reason)
        absent = {"old_string": "absent", "new_string": "x"}
        present = {"old_string": "campaign", "new_string": "x"}
        for label, content, tool_input in (
                ("texte introuvable", manifest.read_bytes(), absent),
                ("seconde édition introuvable", manifest.read_bytes(), {"edits": [present, absent]}),
                ("pas de l'UTF-8", '{"campaign": "é"}'.encode("latin-1"), present)):
            with self.subTest(manifeste=label):
                manifest.write_bytes(content)
                decision, reason = self.decision(manifest, **tool_input)
                self.assertEqual("deny", decision)
                self.assertIn(self.MANIFEST, reason)
                self.assertIn("réécrire le fichier entier", reason)

    def test_an_unreadable_manifest_rewritten_in_full_is_judged_on_its_content(self) -> None:
        manifest = self.campaign_tree(confirmed=False) / self.MANIFEST
        content = manifest.read_text(encoding="utf-8")
        manifest.write_bytes('{"campaign": "é"}'.encode("latin-1"))
        decision, reason = self.decision(manifest, content=content)
        self.assertEqual("ask", decision)
        self.assertIn(ADR, reason)

    def test_a_confirmed_decision_asks_again_without_the_plan_that_opens_it(self) -> None:
        for changes in ({"approved": False}, {"approved": 1}, {"approved": "true"}, {"authorized_files": [self.ARCHIVED]},
                        {"campaign": "y"}):
            with self.subTest(changes=changes):
                self.assertEqual("passe", self.decision(self.campaign_tree() / ADR)[0])
                self.assertEqual("ask", self.decision(self.campaign_tree(confirmed=False, **changes) / ADR)[0])
        tree = self.campaign_tree()
        self.assertEqual("passe", self.decision(tree / ADR)[0])
        (tree / self.MANIFEST).unlink()
        self.assertEqual("ask", self.decision(tree / ADR)[0])

    def test_a_manifest_written_by_an_unusual_path_confirms_nothing(self) -> None:
        for suffix in ("::$DATA", ".", " "):
            with self.subTest(suffix=suffix):
                tree = self.campaign_tree(confirmed=False)
                self.run_hook("post_edit.py", {"tool_input": {"file_path": str(tree / self.MANIFEST) + suffix},
                                               "cwd": str(self.root)})
                self.assertFalse((self.root / ".git/fury/x.json").exists())
                self.assertEqual("ask", self.decision(tree / ADR)[0])

    def test_a_confirmed_name_under_a_git_folder_still_asks(self) -> None:
        name = "docs/architecture/adr/.git/ARCH-9997-exemple.md"
        tree = self.campaign_tree(authorized_files=[name])
        self.assertEqual("ask", self.decision(tree / name)[0])

    def test_a_tree_of_the_right_name_elsewhere_opens_nothing(self) -> None:
        self.assertEqual("passe", self.decision(self.campaign_tree() / ADR)[0])
        for folder in (".", ".claude", ".claude/worktrees/autre"):
            with self.subTest(folder=folder):
                self.assertEqual("ask", self.decision(self.campaign_tree(confirmed=False, folder=folder) / ADR)[0])

    def test_a_manifest_written_by_the_shell_opens_nothing(self) -> None:
        tree = self.campaign_tree(confirmed=False)
        self.assertEqual("ask", self.decision(tree / ADR)[0])
        decision, reason = self.decision(tree / self.MANIFEST, old_string='"campaign"', new_string='"note": 1, "campaign"')
        self.assertEqual("ask", decision)
        self.assertIn(ADR, reason)

    def test_a_decision_added_by_the_shell_is_not_opened(self) -> None:
        other = "docs/architecture/adr/ARCH-9998-autre.md"
        self.campaign_tree(authorized_files=[ADR])
        tree = self.campaign_tree(confirmed=False, authorized_files=[ADR, other])
        self.assertEqual(["passe", "ask"], [self.decision(tree / name)[0] for name in (ADR, other)])

    def test_the_last_accepted_manifest_replaces_the_confirmed_decisions(self) -> None:
        self.campaign_tree()
        self.campaign_tree(approved=False)
        self.assertEqual("ask", self.decision(self.campaign_tree(confirmed=False) / ADR)[0])

    def test_a_campaign_whose_name_is_not_an_identifier_opens_nothing(self) -> None:
        tree = self.campaign_tree("fury-x y", campaign="x y")
        self.assertEqual("ask", self.decision(tree / ADR)[0])

    def test_an_unreadable_record_opens_nothing(self) -> None:
        tree = self.campaign_tree()
        write(self.root, ".git/fury/x.json", "{")
        self.assertEqual("ask", self.decision(tree / ADR)[0])

    def test_a_plan_that_opens_nothing_is_written_freely(self) -> None:
        self.assertEqual("passe", self.decision(self.root / self.MANIFEST, content='{"approved": true}')[0])


class PostEditTest(HookCase):
    def notes(self, base: Path, relative: str) -> str:
        event = {"tool_name": "Edit", "tool_input": {"file_path": str(base / relative)}, "cwd": str(base)}
        return self.run_hook("post_edit.py", event).get("additionalContext", "")

    def test_a_new_gate_is_named_by_its_path_inside_the_tree(self) -> None:
        write(self.tree, "scripts/quality/check-exemple.py")
        notes = self.notes(self.tree, "scripts/quality/check-exemple.py")
        self.assertIn("scripts/quality/check-exemple.py est un gate", notes)
        self.assertNotIn(".claude/worktrees", notes)

    def test_gates_that_read_the_file_are_those_of_the_edited_tree(self) -> None:
        write(self.tree, "scripts/quality/check-arbre.py", 'ATTENDU = "FichierCible.java"\n')
        write(self.root, "scripts/quality/check-principal.py", 'ATTENDU = "FichierCible.java"\n')
        for base, seen, unseen in ((self.tree, "check-arbre.py", "check-principal.py"),
                                   (self.root, "check-principal.py", "check-arbre.py")):
            with self.subTest(base=base.name):
                notes = self.notes(base, "src/FichierCible.java")
                self.assertIn("Des gates citent src/FichierCible.java", notes)
                self.assertIn(seen, notes)
                self.assertNotIn(unseen, notes)

    @unittest.skipUnless(importlib.util.find_spec("yaml"), "PyYAML absent : le hook ne charge pas le YAML")
    def test_a_broken_workflow_of_a_tree_is_reported(self) -> None:
        write(self.tree, ".github/workflows/casse.yml", "jobs: [\n")
        write(self.root, ".github/workflows/casse.yml", "jobs: {}\n")
        self.assertIn(".github/workflows/casse.yml n'est plus un YAML valide",
                      self.notes(self.tree, ".github/workflows/casse.yml"))
        self.assertNotIn("YAML valide", self.notes(self.root, ".github/workflows/casse.yml"))

    def test_a_powershell_script_in_lf_is_read_in_its_tree(self) -> None:
        write(self.tree, "scripts/a.ps1", "Write-Output 1\n")
        write(self.root, "scripts/a.ps1", "Write-Output 1\r\n")
        notes = self.notes(self.tree, "scripts/a.ps1")
        self.assertIn("scripts/a.ps1 est en LF", notes)
        self.assertNotIn(".claude/worktrees", notes)
        self.assertNotIn("en LF", self.notes(self.root, "scripts/a.ps1"))


def path_without_cli() -> str:
    """Le `PATH` de l'hôte, privé des dossiers qui portent `openspec`."""
    names = ("openspec", "openspec.cmd", "openspec.exe", "openspec.bat")
    folders = os.environ.get("PATH", "").split(os.pathsep)
    return os.pathsep.join(folder for folder in folders
                           if folder and not any((Path(folder) / name).is_file() for name in names))


class SessionStartTest(HookCase):
    SUIVI = "docs/project/audits/2026-10-10/SUIVI.md"
    # La doublure imprime le contenu de `version.txt`, à côté d'elle ; le préfixe « echec », non imprimé, la fait
    # sortir avec le code 1.
    FAKE = ("import pathlib, sys\n"
            "if '--version' not in sys.argv:\n"
            "    print(pathlib.Path('changements.txt').read_text())\n"
            "    sys.exit()\n"
            "version = pathlib.Path(__file__).with_name('version.txt').read_text()\n"
            "print(version.removeprefix('echec'))\n"
            "sys.exit(1 if version.startswith('echec') else 0)\n")
    SIGNAL = "CLI openspec"

    def setUp(self) -> None:
        super().setUp()
        for base, name, sprint in ((self.root, "principal", 1), (self.tree, "arbre", 2)):
            write(base, "changements.txt", f"changement-{name}  1/2 tasks\n")
            write(base, self.SUIVI, f"## Sprint {sprint} {name}\n")
            write(base, ".claude/rules/openspec.md", "Outil : `openspec` 2.4.1 ; skills du poste.\n")
        run_git(self.tree, "add", ".claude/rules/openspec.md")
        run_git(self.tree, "commit", "--allow-empty", "-m", "propre à l'arbre")
        self.shims = self.base / "outils"
        script = write(self.shims, "faux_openspec.py", self.FAKE)
        write(self.shims, "version.txt", "2.4.1")
        if os.name == "nt":
            write(self.shims, "openspec.cmd", f'@"{sys.executable}" "{script}" %*\r\n')
        else:
            write(self.shims, "openspec", f'#!/bin/sh\nexec "{sys.executable}" "{script}" "$@"\n').chmod(0o755)

    def context(self, cwd: Path | None, path: str | None = None) -> str:
        event = {"hook_event_name": "SessionStart"}
        if cwd is not None:
            event["cwd"] = str(cwd)
        if path is None:
            path = str(self.shims) + os.pathsep + os.environ.get("PATH", "")
        return self.run_hook("session_start.py", event, PATH=path)["additionalContext"]

    def head(self, directory: Path) -> str:
        return subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=directory, env=environment(),
                              capture_output=True, text=True, check=True).stdout.strip()

    def test_a_session_in_a_tree_is_situated_in_that_tree(self) -> None:
        write(self.tree, "src/dossier/neuf.txt")
        for cwd in (self.tree, self.tree / "src" / "dossier"):
            with self.subTest(cwd=cwd.name):
                text = self.context(cwd)
                self.assertIn(f"branche fix/theme @ {self.head(self.tree)}, 3 fichier(s)", text)
                self.assertIn("changement-arbre", text)
                self.assertIn("Sprint 2 arbre", text)
                self.assertNotIn("principal", text)
                self.assertNotIn("Branche protégée", text)

    def test_otherwise_the_session_is_situated_in_the_main_folder(self) -> None:
        for cwd in (self.root, None, self.base, self.root / "absent"):
            with self.subTest(cwd=cwd):
                text = self.context(cwd)
                self.assertIn(f"branche main @ {self.head(self.root)}", text)
                self.assertIn("changement-principal", text)
                self.assertIn("Sprint 1 principal", text)
                self.assertIn("Branche protégée", text)

    def test_the_audit_in_progress_is_the_most_recent_dated_folder(self) -> None:
        write(self.tree, "docs/project/audits/2026-11-15/SUIVI.md", "## Sprint 12 recent\n## Recouvrements\n")
        write(self.tree, "docs/project/audits/archive/2027-01-01/SUIVI.md", "## Sprint 3 archive\n")
        write(self.tree, "docs/project/audits/brouillon/SUIVI.md", "## Sprint 4 brouillon\n")
        self.assertIn("Audit en cours : docs/project/audits/2026-11-15/SUIVI.md (dernière section : Sprint 12 recent).",
                      self.context(self.tree))

    def test_an_older_audit_is_not_announced_for_a_newer_one_without_tracking(self) -> None:
        write(self.tree, "docs/project/audits/2026-11-15/README.md")
        self.assertNotIn("Audit en cours", self.context(self.tree))

    def test_another_version_of_the_cli_is_reported_with_both_versions(self) -> None:
        write(self.shims, "version.txt", "2.5.0")
        text = self.context(self.tree)
        self.assertIn(f"{self.SIGNAL} 2.5.0", text)
        self.assertIn("2.4.1", text)

    def test_the_reference_version_of_the_cli_is_not_reported(self) -> None:
        self.assertNotIn(self.SIGNAL, self.context(self.tree))

    def test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context(self) -> None:
        for label, version, path in (("absente", None, path_without_cli()), ("en echec", "echec", None),
                                     ("en echec apres une version", "echec 2.5.0", None),
                                     ("illisible", "pas de version ici", None),
                                     ("version entouree de texte", "openspec 2.5.0 (latest)", None)):
            with self.subTest(cli=label):
                if version is not None:
                    write(self.shims, "version.txt", version)
                text = self.context(self.tree, path)
                self.assertIn("Sprint 2 arbre", text)
                self.assertNotIn(self.SIGNAL, text)


if __name__ == "__main__":
    unittest.main()
