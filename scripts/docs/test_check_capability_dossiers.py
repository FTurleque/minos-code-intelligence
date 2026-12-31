#!/usr/bin/env python3
"""Self-test of check-capability-dossiers.py: one accepted tree, one refused mutation per rule."""
from __future__ import annotations

import importlib.util
import sys
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-capability-dossiers.py"
_SPEC = importlib.util.spec_from_file_location("check_capability_dossiers", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
sys.modules[_SPEC.name] = gate
_SPEC.loader.exec_module(gate)

SPEC = """# demo Specification

## Purpose
Capacité de démonstration pour l'auto-test du contrôle des dossiers.

## Requirements

### Requirement: Alpha refuse une entrée vide
Le système SHALL refuser une entrée vide.

#### Scenario: Entrée vide
- **GIVEN** une entrée vide
- **WHEN** la commande est lancée
- **THEN** elle échoue

### Requirement: Beta journalise
Le système SHALL journaliser.

#### Scenario: Journal
- **WHEN** la commande est lancée
- **THEN** une ligne est écrite

## Documentation liée

- Dossier durable : [demo](../../../docs/architecture/diagrams/capacites/demo.md)
"""

DOSSIER = """# Capacité `demo`

Spec de référence : [spec](../../../../openspec/specs/demo/spec.md)

## Vues

### Que se passe-t-il pour une entrée vide ?

Type : sequenceDiagram · Portée : existant vérifié

```mermaid
sequenceDiagram
  A->>B: x
```

## Traçabilité

| Exigence | Scénarios | Vue | Preuve | Statut |
|---|---|---|---|---|
| Alpha refuse une entrée vide | Entrée vide | V1 | `scripts/demo/test_demo.py#test_empty` | couverte |
| Beta journalise | Journal | — | aucune trouvée | manquante |
"""


INDEX_HEAD = """# Dossiers

| Dossier | Capacité | Diagrammes | Vues dessinées |
|---|---|---|---|
"""
INDEX_ROW = "| [demo.md](demo.md) | `demo` | 1 | séquence |\n"
INDEX = INDEX_HEAD + INDEX_ROW

SECTION_PAGE = "docs/architecture/arc42/10-exigences-qualite.md"
SUMMARY_PAGE = "docs/architecture/quality/scenarios.md"
PROOF = "`scripts/demo/test_demo.py#test_empty`"
LIMIT = "Non automatisé : aucune capture réseau dans la CI"
SECTION = f"""# Section 10

## 10.2 Scénarios qualité

### QS-1 — Entrée vide (usage)

| Champ | Valeur |
|---|---|
| Stimulus | Une entrée vide |
| Méthode de vérification | {PROOF} |

---

### QS-2 — Rien ne sort (usage)

| Champ | Valeur |
|---|---|
| Méthode de vérification | {LIMIT} |
"""
SUMMARY = f"""# Scénarios

## Synthèse

| Réf | Seuil | Vérification |
|---|---|---|
| QS-1 | 0 | {PROOF} |
| QS-2 | 0 | {LIMIT} |

## Scénarios manquants

| # | Scénario à créer |
|---|---|
| SM-1 | x |
"""


class CheckCapabilityDossiersTest(unittest.TestCase):

    def run_gate(self, spec: str = SPEC, dossier: str | None = DOSSIER, extra: dict[str, str | None] | None = None,
                 index: str | None = None, newline: str = "\n") -> list[str]:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            files = {
                "openspec/specs/demo/spec.md": spec,
                "scripts/demo/test_demo.py": "def test_empty():\n    pass\n",
                "docs/architecture/diagrams/capacites/README.md": index or (INDEX_HEAD if dossier is None else INDEX),
                SECTION_PAGE: SECTION,
                SUMMARY_PAGE: SUMMARY,
                **(extra or {}),
            }
            if dossier is not None:
                files["docs/architecture/diagrams/capacites/demo.md"] = dossier
            for name, content in files.items():
                if content is None:  # a file of the accepted tree that the case removes
                    continue
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(content, encoding="utf-8", newline=newline)
            failures, _, _ = gate.check(root)
            return failures

    def assert_refused(self, fragment: str, **kwargs) -> None:
        failures = self.run_gate(**kwargs)
        self.assertTrue(any(fragment in failure for failure in failures), failures)

    def test_accepts_consistent_tree(self) -> None:
        self.assertEqual([], self.run_gate())

    def test_accepts_capability_without_dossier(self) -> None:
        self.assertEqual([], self.run_gate(spec=SPEC.split("## Documentation liée")[0], dossier=None))

    def test_rule8_refuses_missing_dossier_index(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / "openspec/specs/demo/spec.md"
            path.parent.mkdir(parents=True)
            path.write_text(SPEC.split("## Documentation liée")[0], encoding="utf-8")
            failures, _, _ = gate.check(root)
            self.assertTrue(any("the dossier index is missing" in failure for failure in failures), failures)

    def test_rule8_refuses_proof_path_with_parent_segment(self) -> None:
        self.assert_refused("with a `..` segment",
                            dossier=DOSSIER.replace("scripts/demo/test_demo.py", "scripts/../scripts/demo/test_demo.py"))

    def test_rule1_refuses_dossier_of_unknown_capability(self) -> None:
        self.assert_refused("no capability `ghost`",
                            extra={"docs/architecture/diagrams/capacites/ghost.md": DOSSIER})

    def test_rule2_refuses_spec_without_linked_section(self) -> None:
        self.assert_refused("no `## Documentation liée`", spec=SPEC.split("## Documentation liée")[0])

    def test_rule2_refuses_linked_section_before_requirements(self) -> None:
        head, tail = SPEC.split("## Requirements")
        linked = "## Documentation liée" + tail.split("## Documentation liée")[1]
        moved = head + linked + "\n## Requirements" + tail.split("## Documentation liée")[0]
        self.assert_refused("must follow `## Requirements`", spec=moved)

    def test_rule2_refuses_heading_in_linked_section(self) -> None:
        self.assert_refused("must hold no `###` heading", spec=SPEC + "\n### Vue\n")

    def test_rule2_refuses_linked_section_without_dossier_link(self) -> None:
        self.assert_refused("does not link to demo.md",
                            spec=SPEC.replace("capacites/demo.md", "capacites/other.md"))

    def test_rule3_refuses_dossier_without_back_link(self) -> None:
        self.assert_refused("does not link back", dossier=DOSSIER.replace("openspec/specs/demo/spec.md", "openspec/specs/x.md"))

    def test_rule4_refuses_view_without_type(self) -> None:
        self.assert_refused("has no `Type :` line", dossier=DOSSIER.replace("Type : sequenceDiagram", "Genre :"))

    def test_rule4_refuses_unknown_diagram_keyword(self) -> None:
        self.assert_refused("not a Mermaid diagram keyword", dossier=DOSSIER.replace("sequenceDiagram\n  A", "seqDiagram\n  A"))

    def test_rule4_accepts_front_matter_before_the_diagram_keyword(self) -> None:
        self.assertEqual([], self.run_gate(dossier=DOSSIER.replace(
            "```mermaid\nsequenceDiagram", "```mermaid\n---\ntitle: Entrée vide\n---\nsequenceDiagram")))

    def test_rule4_refuses_unclosed_front_matter(self) -> None:
        self.assert_refused("not a Mermaid diagram keyword", dossier=DOSSIER.replace(
            "```mermaid\nsequenceDiagram\n  A->>B: x\n", "```mermaid\n---\ntitle: x\n"))

    def test_rule4_refuses_missing_views_section(self) -> None:
        self.assert_refused("no `## Vues` section", dossier=DOSSIER.replace("## Vues", "## Autres"))

    def test_rule5_refuses_missing_requirement(self) -> None:
        self.assert_refused("`Beta journalise` is missing", dossier=DOSSIER.replace("| Beta journalise |", "| |"))

    def test_rule5_refuses_unknown_requirement(self) -> None:
        self.assert_refused("unknown requirement `Gamma`", dossier=DOSSIER + "| Gamma | x | — | — | manquante |\n")

    def test_rule6_refuses_unknown_status(self) -> None:
        self.assert_refused("has status `faite`", dossier=DOSSIER.replace("| manquante |", "| faite |"))

    def test_rule6_refuses_covered_without_proof(self) -> None:
        self.assert_refused("without an existing proof path",
                            dossier=DOSSIER.replace("`scripts/demo/test_demo.py#test_empty`", "un test"))

    def test_rule6_refuses_missing_proof_path(self) -> None:
        self.assert_refused("cites missing proof `scripts/demo/absent.py`",
                            dossier=DOSSIER.replace("scripts/demo/test_demo.py", "scripts/demo/absent.py"))

    def test_rule6_accepts_a_file_of_the_repository_root_as_proof(self) -> None:
        self.assertEqual([], self.run_gate(
            dossier=DOSSIER.replace("`scripts/demo/test_demo.py#test_empty`", "`pom.xml`"),
            extra={"pom.xml": "<project/>\n"}))

    def test_rule6_refuses_a_missing_file_of_the_repository_root(self) -> None:
        self.assert_refused("cites missing proof `pom.xml`",
                            dossier=DOSSIER.replace("`scripts/demo/test_demo.py#test_empty`", "`pom.xml`"))

    def test_rule9_refuses_a_member_absent_from_its_file(self) -> None:
        self.assert_refused("cites `test_gone`, absent from `scripts/demo/test_demo.py`",
                            dossier=DOSSIER.replace("#test_empty", "#test_gone"),
                            extra={"scripts/demo/test_demo.py": "def test_empty():\n    pass\n"})

    def test_rule9_accepts_a_member_present_in_its_file(self) -> None:
        self.assertEqual([], self.run_gate(extra={"scripts/demo/test_demo.py": "def test_empty():\n    pass\n"}))

    def gap(self, cell: str) -> str:
        """The dossier with a gaps table whose row, line 27, holds `cell`."""
        return f"{DOSSIER}\n## Écarts\n\n| Id | Écart | Preuve |\n|---|---|---|\n| E1 | x | {cell} |\n"

    def in_view(self, sentence: str) -> str:
        """The dossier with `sentence` under its view, line 16."""
        return DOSSIER.replace("```\n\n## Traçabilité", f"```\n\n{sentence}\n\n## Traçabilité")

    def assert_only_refusal(self, dossier: str, *fragments: str) -> None:
        failures = self.run_gate(dossier=dossier)
        self.assertEqual(1, len(failures), failures)
        for fragment in ("docs/architecture/diagrams/capacites/demo.md", *fragments):
            self.assertIn(fragment, failures[0])

    def test_rule9_refuses_a_member_absent_outside_the_traceability(self) -> None:
        citation = "`scripts/demo/test_demo.py#test_gone`"
        self.assert_only_refusal(self.gap(citation), "line 27 ", "`test_gone`, absent from")
        self.assert_only_refusal(self.in_view(f"Voir {citation}."), "line 16 ", "`test_gone`, absent from")

    def test_rule9_refuses_a_member_of_a_missing_file_outside_the_traceability(self) -> None:
        self.assert_only_refusal(self.gap("`scripts/demo/absent.py#test_empty`"), "line 27 ", "`test_empty`",
                                 "`scripts/demo/absent.py`")

    def test_rule10_refuses_a_line_cited_in_the_gaps_table(self) -> None:
        for citation in ("scripts/x.py:12", "scripts/x.py:12-14", "X.java:12", "docker/Dockerfile:7", ".gitignore:3",
                         "docker/scripts/x.ps1frag:29-42"):
            with self.subTest(citation=citation):
                self.assert_only_refusal(self.gap(f"`{citation}`"), "line 27 ", f"`{citation}`")

    def test_rule10_refuses_a_line_cited_in_a_view_or_the_traceability(self) -> None:
        self.assert_only_refusal(self.in_view("Voir (`scripts/x.py:12`)."), "line 16 ", "`scripts/x.py:12`")
        self.assert_only_refusal(DOSSIER.replace("test_demo.py#test_empty", "test_demo.py:1"), "line 20 ",
                                 "`scripts/demo/test_demo.py:1`")

    def test_rule10_refuses_a_line_among_other_words_or_after_a_wrapped_code_span(self) -> None:
        self.assert_only_refusal(self.in_view("Voir `lire x.py:12, puis 14`."), "line 16 ", "`x.py:12`")
        self.assert_only_refusal(self.in_view("Voir `une commande\ncoupée` puis `x.py:12`."), "line 17 ", "`x.py:12`")

    def test_rule10_refuses_the_l_form_and_the_files_without_extension(self) -> None:
        for citation in ("scripts/x.py:L12", "scripts/x.py:12-L14", "scripts/x.py:L12-L14", "X.java:L12", "Dockerfile:7",
                         "mvnw:40", "./mvnw:40-42", "Dockerfile:L7"):
            with self.subTest(citation=citation):
                self.assert_only_refusal(self.gap(f"`{citation}`"), "line 27 ", f"`{citation}`")

    def test_rule10_accepts_an_image_or_a_version_next_to_the_files_without_extension(self) -> None:
        for citation in ("nom:12", "nom:L12", "Dockerfile:1.2", "mon-Dockerfile:12", "mvnw:3.9", "127.0.0.1:55432"):
            with self.subTest(citation=citation):
                self.assertEqual([], self.run_gate(dossier=self.gap(f"`{citation}`")))

    def test_a_lone_backtick_does_not_hide_the_citations_of_the_next_block(self) -> None:
        for lines in ("- un accent ` isolé\n- voir `x.py:12`", "* un accent ` isolé\n* voir `x.py:12`",
                      "1. un accent ` isolé\n2. voir `x.py:12`", "- a\n  - un accent ` isolé\n  - voir `x.py:12`",
                      "un accent ` isolé\n- voir `x.py:12`", "#### Titre ` isolé\nvoir `x.py:12`",
                      "un accent ` isolé\n#### Titre `x.py:12`", "un accent ` isolé\n> voir `x.py:12`",
                      "> un accent ` isolé\n> voir `x.py:12`", "> un accent ` isolé\nvoir `x.py:12`",
                      "un accent ` isolé\nvoir `x.py:12`"):
            with self.subTest(lines=lines):
                self.assert_only_refusal(self.in_view(lines), f"line {16 + lines.count(chr(10))} ", "`x.py:12`")

    def test_two_lone_backticks_of_two_blocks_are_never_paired(self) -> None:
        for lines in ("- un accent ` isolé\n- voir `x.py:12` et ` isolé", "1. un accent ` isolé\n2. voir `x.py:12` et ` isolé",
                      "#### Titre ` isolé\nvoir `x.py:12` et ` isolé", "un accent ` isolé\n#### Voir `x.py:12` et ` isolé",
                      "un accent ` isolé\n> voir `x.py:12` et ` isolé"):
            with self.subTest(lines=lines):
                self.assert_only_refusal(self.in_view(lines), "line 17 ", "`x.py:12`")

    def test_a_code_span_wrapped_in_a_block_keeps_its_pairing(self) -> None:
        for lines in ("- une `commande\n  coupée` puis `x.py:12`", "> une `commande\n> coupée` puis `x.py:12`"):
            with self.subTest(lines=lines):
                self.assert_only_refusal(self.in_view(lines), "line 17 ", "`x.py:12`")
                self.assertEqual([], self.run_gate(dossier=self.in_view(lines.replace("`x.py:12`", "x.py:12 `y`"))))

    def test_a_code_block_inside_a_quote_or_a_list_item_is_ignored_and_ends_there(self) -> None:
        for block in ("> ```text\n> `x.py:12`\n> ```", "> ```text\n> `x.py:12`", "- ```text\n  `x.py:12`\n  ```",
                      "- a\n\n  ```text\n  `x.py:12`\n  ```", "```text\n> ```\n- ```\n`x.py:12`\n```"):
            with self.subTest(block=block):
                self.assertEqual([], self.run_gate(dossier=self.in_view(block)))
                after = f"{block}\n\nvoir `y.py:3`"
                self.assert_only_refusal(self.in_view(after), f"line {16 + after.count(chr(10))} ", "`y.py:3`")

    def test_rules9_and_10_accept_the_other_citations(self) -> None:
        for citation in ("scripts/demo/test_demo.py", "scripts/demo/test_demo.py#test_empty", "127.0.0.1:55432",
                         "nom:1.2", "nom:12", "registre.io/equipe/nom:12", "postgresql://db.example:5432/minos",
                         "Outer.Inner:1.2", "com.minos:minos-domain:1.3.0"):
            with self.subTest(citation=citation):
                self.assertEqual([], self.run_gate(dossier=self.gap(f"`{citation}`")))

    def test_rules9_and_10_ignore_code_blocks(self) -> None:
        inside = "`scripts/x.py:12` et `scripts/demo/test_demo.py#test_gone`"
        for block in (f"```text\n{inside}\n```", f"~~~\n```\n{inside}\n~~~", f"````md\n```\n{inside}\n````"):
            with self.subTest(block=block):
                self.assertEqual([], self.run_gate(dossier=self.in_view(block)))
        self.assertEqual([], self.run_gate(dossier=DOSSIER.replace("A->>B: x", f"A->>B: {inside}")))
        self.assert_only_refusal(self.in_view("```text\nx\n```\n\n`scripts/x.py:12`"), "line 20 ", "`scripts/x.py:12`")

    def test_rule5_accepts_a_title_that_starts_and_ends_with_code(self) -> None:
        spec = SPEC.replace("Beta journalise", "`beta` journalise via `log`")
        dossier = DOSSIER.replace("| Beta journalise |", "| `beta` journalise via `log` |")
        self.assertEqual([], self.run_gate(spec=spec, dossier=dossier))

    def test_rule5_accepts_a_title_written_as_one_code_span(self) -> None:
        self.assertEqual([], self.run_gate(dossier=DOSSIER.replace("| Beta journalise |", "| `Beta journalise` |")))

    def test_rule7_refuses_broken_link(self) -> None:
        self.assert_refused("broken link `nowhere.md`", dossier=DOSSIER + "\nVoir [x](nowhere.md).\n")

    def assert_index_refused(self, *fragments: str, **kwargs) -> None:
        failures = self.run_gate(**kwargs)
        self.assertEqual(1, len(failures), failures)
        for fragment in ("docs/architecture/diagrams/capacites/README.md", *fragments):
            self.assertIn(fragment, failures[0])

    def test_rule11_refuses_a_stale_count_and_names_both_numbers(self) -> None:
        second = self.in_view("### Et ensuite ?\n\nType : flowchart\n\n```mermaid\nflowchart LR\n```")
        self.assert_index_refused("`demo.md`", "announces 1 ", "holds 2 ", dossier=second)
        self.assertEqual([], self.run_gate(dossier=second, index=INDEX.replace("| 1 |", "| 2 |")))
        self.assert_index_refused("`demo.md`", "announces 2 ", "holds 1 ", index=INDEX.replace("| 1 |", "| 2 |"))

    def test_rule11_refuses_a_dossier_without_a_row(self) -> None:
        self.assert_index_refused("no row", "`demo.md`", index=INDEX_HEAD)
        self.assert_index_refused("no row", "`demo.md`", index=f"{INDEX_HEAD}\nTexte.\n\n{INDEX_ROW}")

    def test_rule11_refuses_two_rows_for_one_dossier(self) -> None:
        self.assert_index_refused("2 rows", "`demo.md`", index=INDEX + INDEX_ROW)
        self.assert_index_refused("2 rows", "`demo.md`", index=INDEX + INDEX_ROW.replace("| 1 |", "| 7 |"))

    def test_rule11_refuses_a_row_without_its_dossier(self) -> None:
        self.assert_index_refused("`ghost.md`", "no such dossier", index=INDEX + INDEX_ROW.replace("demo", "ghost"))
        self.assert_index_refused("`Demo.md`", "no such dossier", index=INDEX + INDEX_ROW.replace("demo", "Demo"))

    def test_rule11_refuses_an_unreadable_number(self) -> None:
        for number in ("", "un", "1 ou 2", "~1", "-1", "1.0", "01", "\u00b2", "\u0661"):
            with self.subTest(number=number):
                self.assert_index_refused("`demo.md`", f"unreadable number `{number}`",
                                          index=INDEX.replace("| 1 |", f"| {number} |"))
        self.assert_index_refused("unreadable number ``", index=INDEX_HEAD + "| [demo.md](demo.md) | `demo` |\n")

    def test_rule11_refuses_a_row_that_links_to_no_dossier(self) -> None:
        for cell in ("demo.md", "[demo.md](../demo.md)", "[demo.md](other.md)", ""):
            with self.subTest(cell=cell):
                self.assert_index_refused("unreadable dossier", index=f"{INDEX}| {cell} | `demo` | 1 | x |\n")

    def test_rule11_refuses_an_index_without_exactly_one_table(self) -> None:
        for index in ("# Dossiers\n", INDEX.replace("Diagrammes", "Nombre"), INDEX.replace("|---|---|---|---|\n", ""),
                      f"{INDEX}\n{INDEX_HEAD}", f"# Dossiers\n\n```text\n{INDEX}```\n"):
            with self.subTest(index=index):
                self.assert_index_refused("exactly one table", index=index)

    def test_rule11_reads_the_columns_by_name_and_ignores_the_examples_of_the_index(self) -> None:
        self.assertEqual([], self.run_gate(index="| Diagrammes | Dossier |\n|--:|:---|\n| 1 | [demo.md](demo.md) |\n"))
        self.assertEqual([], self.run_gate(index=f"{INDEX}\n```text\n{INDEX_HEAD}{INDEX_ROW}```\n"))

    def test_rules4_and_11_do_not_count_a_diagram_shown_in_an_example(self) -> None:
        diagram = "```mermaid\nflowchart LR\n```"
        for example in (f"````md\n{diagram}\n````", f"~~~md\n## Titre\n\n### Vue\n\n{diagram}\n~~~"):
            with self.subTest(example=example):
                self.assertEqual([], self.run_gate(dossier=self.in_view(example)))
        only = DOSSIER.replace("```mermaid", "````md\n```mermaid").replace("  A->>B: x\n```", "  A->>B: x\n```\n````")
        failures = self.run_gate(dossier=only)
        self.assertTrue(any("announces 1 " in failure and "holds 0 " in failure for failure in failures), failures)
        self.assertTrue(any("exactly one mermaid block, found 0" in failure for failure in failures), failures)

    def test_rules4_and_11_count_every_form_of_mermaid_block(self) -> None:
        for block in ("~~~mermaid\nflowchart LR\n~~~", "``` mermaid\nflowchart LR\n```",
                      "````mermaid\nflowchart LR\n````", "> ```mermaid\n> flowchart LR\n> ```"):
            with self.subTest(block=block):
                failures = self.run_gate(dossier=self.in_view(block))
                self.assertTrue(any("announces 1 " in failure and "holds 2 " in failure for failure in failures), failures)
                self.assertTrue(any("exactly one mermaid block, found 2" in failure for failure in failures), failures)

    def test_rule11_does_not_count_a_diagram_outside_the_views(self) -> None:
        self.assertEqual([], self.run_gate(dossier=f"{DOSSIER}\n## Écarts\n\n```mermaid\nflowchart LR\n```\n"))

    def test_rule11_reads_both_line_endings_alike(self) -> None:
        for newline in ("\n", "\r\n"):
            with self.subTest(newline=newline):
                self.assertEqual([], self.run_gate(newline=newline))
                self.assert_index_refused("announces 3 ", "holds 1 ", index=INDEX.replace("| 1 |", "| 3 |"), newline=newline)

    def assert_page_refused(self, page: str, content: str | None, *fragments: str) -> None:
        """One refusal, which names the page, for the accepted tree whose `page` holds `content` (None: no such page)."""
        failures = self.run_gate(extra={page: content})
        self.assertEqual(1, len(failures), failures)
        for fragment in (page, *fragments):
            self.assertIn(fragment, failures[0])

    def assert_verification_refused(self, old: str, new: str, *fragments: str) -> None:
        """The verification `old` replaced by `new` is refused in each page."""
        for page, content in ((SECTION_PAGE, SECTION), (SUMMARY_PAGE, SUMMARY)):
            with self.subTest(page=page, verification=new):
                self.assertIn(old, content)
                self.assert_page_refused(page, content.replace(old, new), *fragments)

    def test_rule12_refuses_a_test_cited_by_its_name_alone(self) -> None:
        for name in ("`GhostTest`", "`GhostIT`", "`GhostTest.java`", "`GhostTest#refuses`", "`test_ghost.py`", "GhostTest"):
            self.assert_verification_refused(PROOF, f"Test unitaire {name}", "`QS-1`", name.strip("`").split("#")[0].split(".")[0])
        self.assert_verification_refused(PROOF, f"{PROOF} et `GhostTest`", "`QS-1`", "`GhostTest`")
        self.assert_verification_refused(PROOF, f"{PROOF} et `test-ghost.ps1`", "`QS-1`", "`test-ghost.ps1`")
        self.assert_verification_refused(LIMIT, f"{LIMIT}, voir `GhostTest`", "`QS-2`", "`GhostTest`")

    def test_rule12_refuses_a_missing_file_or_member(self) -> None:
        self.assert_verification_refused(PROOF, "`scripts/demo/absent.py`", "`QS-1`", "`scripts/demo/absent.py`")
        self.assert_verification_refused(PROOF, "`scripts/demo/test_demo.py#test_gone`", "`QS-1`", "`test_gone`, absent from")
        self.assert_verification_refused(PROOF, f"{PROOF}, `scripts/demo/test_demo.py#test_gone`", "`QS-1`", "`test_gone`")
        self.assert_verification_refused(LIMIT, f"{LIMIT} ; `scripts/demo/absent.py`", "`QS-2`", "`scripts/demo/absent.py`")
        self.assert_verification_refused(PROOF, "`scripts/../scripts/demo/test_demo.py#test_empty`", "`QS-1`", "`scripts/../")

    def test_rule12_refuses_a_directory_or_a_test_file_without_its_member(self) -> None:
        self.assert_verification_refused(PROOF, "`scripts/demo`", "`QS-1`", "`scripts/demo`")
        for citation in ("`scripts/demo/test_demo.py`", "`scripts/demo/test_demo.py#`", "`scripts/demo/test_demo.py:1`"):
            self.assert_verification_refused(PROOF, citation, "`QS-1`", "`scripts/demo/test_demo.py` without a member")

    def test_rule12_refuses_a_verification_that_is_absent_empty_or_without_reason(self) -> None:
        for verification in ("", "Revue du code", "Non automatisé", "Non automatisé :", "Non automatisé : —",
                             f"Non automatisé, voir {PROOF}", "Revue. Non automatisé : aucune capture réseau"):
            self.assert_verification_refused(PROOF, verification, "`QS-1`")
        self.assert_page_refused(SECTION_PAGE, SECTION.replace(f"| Méthode de vérification | {PROOF} |\n", ""), "`QS-1`")
        self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(f" {PROOF} |", ""), "`QS-1`")

    def test_rule12_accepts_a_declared_limit_and_a_proof_that_is_not_a_test(self) -> None:
        for verification in (LIMIT, f"{LIMIT} ; voir {PROOF}", "`pom.xml`", f"Revue, puis {PROOF}"):
            with self.subTest(verification=verification):
                self.assertEqual([], self.run_gate(extra={
                    "pom.xml": "<project/>\n", SECTION_PAGE: SECTION.replace(PROOF, verification),
                    SUMMARY_PAGE: SUMMARY.replace(PROOF, verification)}))

    def test_rule12_refuses_a_second_verification(self) -> None:
        row = f"| Méthode de vérification | {PROOF} |\n"
        self.assert_page_refused(SECTION_PAGE, SECTION.replace(row, f"{row}| Méthode de vérification | {LIMIT} |\n"),
                                 "`QS-1`", "2 verifications")

    def test_rule12_says_that_a_test_path_is_not_between_backticks(self) -> None:
        for path in (PROOF.strip("`"), "`unknown/GhostTest.java#refuses`"):
            self.assert_verification_refused(PROOF, path, "`QS-1`", f"`{path.strip('`')}`", "between backticks")

    def test_rule12_accepts_an_annotation_a_task_and_a_proof_that_is_the_text_of_a_link(self) -> None:
        for verification in (f"{PROOF}, `@ParameterizedTest`", f"{PROOF}, tâche `integrationTest`",
                             "[`scripts/demo/GhostTest.java#refuses`](../../../scripts/demo/GhostTest.java)"):
            with self.subTest(verification=verification):
                self.assertEqual([], self.run_gate(extra={
                    "scripts/demo/GhostTest.java": "class GhostTest { void refuses() { } }\n",
                    SECTION_PAGE: SECTION.replace(PROOF, verification), SUMMARY_PAGE: SUMMARY.replace(PROOF, verification)}))

    def test_rule12_refuses_a_powershell_test_without_its_member(self) -> None:
        for citation, expected in (("scripts/demo/test-lease.ps1", 1), ("scripts/demo/test-lease.ps1#Test-Lease", 0)):
            with self.subTest(citation=citation):
                failures = self.run_gate(extra={"scripts/demo/test-lease.ps1": "function Test-Lease { }\n",
                                                SECTION_PAGE: SECTION.replace(PROOF, f"`{citation}`")})
                self.assertEqual(expected, len(failures), failures)
                self.assertTrue(all("without a member" in failure for failure in failures), failures)

    def test_the_quality_pages_refuse_a_broken_link(self) -> None:
        self.assert_verification_refused(LIMIT, f"{LIMIT}, voir [x](nowhere.md)", "broken link `nowhere.md`")

    def test_rules12_and_13_do_not_read_an_html_comment(self) -> None:
        self.assert_verification_refused(PROOF, f"<!-- {PROOF} -->", "`QS-1`", "has no verification")
        scenario = SECTION.partition("### QS-2")[2]
        for closing in ("-->\n", ""):
            self.assert_page_refused(SECTION_PAGE, SECTION.replace(f"### QS-2{scenario}", f"<!--\n### QS-2{scenario}{closing}"),
                                     "`QS-2`", "is missing")

    def test_rule12_reads_no_verification_shown_in_a_code_block(self) -> None:
        row = f"| Méthode de vérification | {PROOF} |\n"
        self.assert_page_refused(SECTION_PAGE, SECTION.replace(row, f"\n```text\n{row}```\n"), "`QS-1`")
        after_example = SECTION.replace(f"{row}", f"\n```text\n## Exemple\n### QS-9\n```\n\n{row}")
        self.assertEqual([], self.run_gate(extra={SECTION_PAGE: after_example}))

    def test_rule13_refuses_a_scenario_of_one_page_only(self) -> None:
        scenario = SECTION.partition("### QS-2")[2]
        row = f"| QS-2 | 0 | {LIMIT} |\n"
        self.assert_page_refused(SECTION_PAGE, SECTION.replace(f"### QS-2{scenario}", ""), "`QS-2`", SUMMARY_PAGE)
        self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(row, ""), "`QS-2`", SECTION_PAGE)
        self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(row, f"\n```text\n{row}```\n"), "`QS-2`")
        self.assert_page_refused(SECTION_PAGE, SECTION.replace(f"### QS-2{scenario}", f"```text\n### QS-2{scenario}```\n"),
                                 "`QS-2`")

    def test_rule13_refuses_a_duplicated_identifier(self) -> None:
        self.assert_page_refused(SECTION_PAGE, SECTION + "\n### QS-2" + SECTION.partition("### QS-2")[2], "`QS-2`", "2 times")
        row = f"| QS-2 | 0 | {LIMIT} |\n"
        self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(row, row * 2), "`QS-2`", "2 times")

    def test_rule13_refuses_an_identifier_it_cannot_read(self) -> None:
        row = f"| QS-2 | 0 | {LIMIT} |\n"
        for name in ("QS-2bis", "QS-02", "QS 2", "QS"):
            with self.subTest(name=name):
                self.assert_page_refused(SECTION_PAGE, f"{SECTION}\n### {name} — x\n", "unreadable scenario")
                self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(row, f"{row}| {name} | 0 | {LIMIT} |\n"),
                                         "unreadable scenario")
        for heading in ("#### QS-3 — x", "### **QS-3** — x", "### Scénario QS-3 — x", " ### QS-3 — x"):
            with self.subTest(heading=heading):
                self.assert_page_refused(SECTION_PAGE, f"{SECTION}\n{heading}\n", "unreadable scenario", "QS-3")
        self.assert_page_refused(SUMMARY_PAGE, SUMMARY.replace(row, f"{row} | QS-3 | 0 | {LIMIT} |\n"),
                                 "unreadable scenario", "QS-3")

    def test_rule13_refuses_a_page_that_is_missing_or_without_scenario(self) -> None:
        for page in (SECTION_PAGE, SUMMARY_PAGE):
            with self.subTest(page=page):
                self.assert_page_refused(page, None, "not found")
                self.assert_page_refused(page, "# Page\n", "no scenario")
        self.assert_page_refused(SECTION_PAGE, f"````md\n{SECTION}````\n", "no scenario")
        self.assert_page_refused(SUMMARY_PAGE, f"````md\n{SUMMARY}````\n", "no scenario")

    def test_rules12_and_13_hold_on_the_repository(self) -> None:
        """The two real pages pass, and each of their proofs is refused once its member is renamed."""
        root = gate.DEFAULT_ROOT
        self.assertEqual([], gate.check_quality_scenarios(root))
        renamed = 0
        for page, reader in ((SECTION_PAGE, gate.section_scenarios), (SUMMARY_PAGE, gate.summary_scenarios)):
            for name, verifications in reader(gate.read(root / page)):
                verification = " ".join(verifications)
                for path, member in gate.proof_members(verification):
                    with self.subTest(page=page, scenario=name, member=member):
                        mutated = verification.replace(f"{path}#{member}", f"{path}#{member}Gone")
                        self.assertIn(f"`{member}Gone`, absent from", " ".join(gate.verification_problems(root, mutated)))
                        renamed += 1
        self.assertGreater(renamed, 0)

    def test_rules12_and_13_read_both_line_endings_alike(self) -> None:
        self.assertEqual([], self.run_gate(newline="\r\n"))

    def test_report_lists_every_capability(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / "openspec/specs/demo/spec.md"
            path.parent.mkdir(parents=True)
            path.write_text(SPEC, encoding="utf-8")
            self.assertIn("| `demo` | 2 | 2 | 2 | non |", gate.report(root))


JAVA = '''package demo;

import java.util.Map;
import static demo.Other.imported;

/** Says that commented() is covered. */
@Tag("literal")
class LeaseTest {
    private static final Map<String, Integer> LIMITS = Map.of("a", 1);
    private final Runnable task = new Runnable() {
        @Override public void anonymous() { }
    };
    // void lineComment() { }
    String text = """
        void inTextBlock() { }
        """;

    LeaseTest() { }

    @ParameterizedTest
    @ValueSource(strings = {"void inLiteral() { }", "}"})
    void sameOwnerRenews(String owner) throws Exception {
        called(owner);
        char brace = '}';
    }

    static <T extends Comparable<T>> Map<String, T> generic(T value) { return null; }
    void overloaded() { }
    void overloaded(int count) { }
    void shared() { }

    @Nested
    class Expired {
        @Test void shared() { }
        @Test void onlyHere() { }
    }

    record Point(int x, int y) {
        Point { check(x); }
        int norm() { return x; }
    }

    enum State { OPEN, @Deprecated CLOSED("}") { void constantBody() { } }; State(String... s) { } boolean done() { return true; } }

    interface Port { void send(String message); }

    @interface Marker { String[] value() default {}; }
}
'''

PYTHON = '''"""Mentions test_in_docstring."""
LIMIT, OTHER = 1, 2
# def test_in_comment(): pass
TEXT = "def test_in_literal(): pass"


def helper():
    def inner():
        pass


class BaseTest:
    def test_shared(self):
        helper()


class OtherTest(BaseTest):
    CASES: tuple = ()

    def test_shared(self):
        pass

    async def test_only_here(self):
        pass
'''

KOTLIN = '''package demo
// fun commented() {}
class PanelTest(val title: String) {
    val raw = """fun inRawString() {}"""
    fun shared() { val local = 1; fun nested() {} }
    fun `refuses an empty title`() = check(title)
    companion object { const val LIMIT = 1 }
}
data class Bare(val x: Int)
object Registry { fun shared() {} }
fun String.extension(): Int = 1
'''

JAVASCRIPT = r'''import test from "node:test";
// test("commented title", () => {});
const text = 'test("quoted title")';
const quotes = /["'`]/g;
function helper() { const local = 1; }
test("a title, with a comma", () => { helper(); });
test('it\'s escaped', () => {});
test("twice", () => {});
test("twice", () => {});
'''


class ProofMemberTest(unittest.TestCase):
    """Rule 9: a cited member is one definition of its file, never an occurrence of its name."""

    def cite(self, name: str, content: str, member: str) -> list[str]:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "scripts").mkdir()
            (root / "scripts" / name).write_text(content, encoding="utf-8")
            return gate.check_members(root, f"`scripts/{name}#{member}`", "demo.md")

    def assert_accepted(self, name: str, content: str, *members: str) -> None:
        for member in members:
            with self.subTest(member=member):
                self.assertEqual([], self.cite(name, content, member))

    def assert_undefined(self, name: str, content: str, *members: str) -> None:
        for member in members:
            with self.subTest(member=member):
                failures = self.cite(name, content, member)
                self.assertEqual(1, len(failures), failures)
                self.assertIn(f"demo.md: line 1 cites `{member}`, absent from `scripts/{name}`", failures[0])

    def assert_ambiguous(self, name: str, content: str, member: str, *owners: str) -> None:
        failures = self.cite(name, content, member)
        self.assertEqual(1, len(failures), failures)
        for expected in (f"demo.md: line 1 cites `{member}`", "defined 2 times", *owners):
            self.assertIn(expected, failures[0])

    def test_a_truncated_name_is_refused(self) -> None:
        self.assert_undefined("LeaseTest.java", JAVA, "same", "sameOwner", "OwnerRenews", "Expired.only")
        self.assert_undefined("test_demo.py", PYTHON, "test_only", "only_here", "Base", "OtherTest.test_only")

    def test_a_name_in_a_comment_or_a_literal_is_refused(self) -> None:
        self.assert_undefined("LeaseTest.java", JAVA, "commented", "lineComment", "inLiteral", "inTextBlock", "literal")
        self.assert_undefined("test_demo.py", PYTHON, "test_in_docstring", "test_in_comment", "test_in_literal")

    def test_a_call_an_import_or_a_local_definition_is_refused(self) -> None:
        self.assert_undefined("LeaseTest.java", JAVA, "called", "check", "imported", "Test", "brace", "owner",
                              "anonymous", "constantBody", "of")
        self.assert_undefined("test_demo.py", PYTHON, "inner")

    def test_a_homonym_without_its_class_is_refused_by_naming_the_classes(self) -> None:
        self.assert_ambiguous("LeaseTest.java", JAVA, "shared", "`LeaseTest.shared`", "`LeaseTest.Expired.shared`")
        self.assert_ambiguous("test_demo.py", PYTHON, "test_shared", "`BaseTest.test_shared`", "`OtherTest.test_shared`")

    def test_a_homonym_with_its_class_is_accepted(self) -> None:
        self.assert_accepted("LeaseTest.java", JAVA, "LeaseTest.shared", "Expired.shared", "LeaseTest.Expired.shared")
        self.assert_accepted("test_demo.py", PYTHON, "BaseTest.test_shared", "OtherTest.test_shared")

    def test_a_qualified_name_is_refused_once_its_class_loses_the_method(self) -> None:
        self.assert_undefined("LeaseTest.java", JAVA.replace("@Test void shared() { }", ""), "Expired.shared")
        inherited = PYTHON.replace("    def test_shared(self):\n        pass\n", "")
        self.assert_undefined("test_demo.py", inherited, "OtherTest.test_shared")
        self.assert_accepted("test_demo.py", inherited, "test_shared")

    def test_every_java_declaration_form_is_read(self) -> None:
        self.assert_accepted("LeaseTest.java", JAVA, "LeaseTest", "LIMITS", "task", "text", "sameOwnerRenews", "generic",
                             "overloaded", "Expired", "onlyHere", "Point", "norm", "State", "OPEN", "CLOSED", "done",
                             "Port", "send", "Marker", "value")

    def test_every_python_declaration_form_is_read(self) -> None:
        self.assert_accepted("test_demo.py", PYTHON, "LIMIT", "OTHER", "helper", "BaseTest", "CASES", "test_only_here")

    def test_a_python_file_that_does_not_parse_defines_nothing(self) -> None:
        self.assert_undefined("test_demo.py", "def test_empty(:\n", "test_empty")

    def test_kotlin_declarations_are_read_outside_comments_literals_and_bodies(self) -> None:
        self.assert_accepted("PanelTest.kt", KOTLIN, "PanelTest", "raw", "refuses an empty title", "LIMIT", "Bare",
                             "Registry.shared", "PanelTest.shared", "extension")
        self.assert_undefined("PanelTest.kt", KOTLIN, "commented", "inRawString", "nested", "local", "check")
        self.assert_ambiguous("PanelTest.kt", KOTLIN, "shared", "`PanelTest.shared`", "`Registry.shared`")

    def test_a_javascript_member_is_a_whole_title_or_a_top_level_name(self) -> None:
        self.assert_accepted("demo.test.mjs", JAVASCRIPT, "a title, with a comma", "it's escaped", "helper", "text")
        self.assert_undefined("demo.test.mjs", JAVASCRIPT, "a title", "commented title", "quoted title", "local")
        self.assert_ambiguous("demo.test.mjs", JAVASCRIPT, "twice")

    def test_another_extension_keeps_a_search_bounded_to_the_whole_word(self) -> None:
        self.assert_accepted("demo.ps1", "function Test-Lease { }\n", "Test-Lease")
        self.assert_undefined("demo.ps1", "function Test-Lease { }\n", "Test-Lea")


if __name__ == "__main__":
    unittest.main()
