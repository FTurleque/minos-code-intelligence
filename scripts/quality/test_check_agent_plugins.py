#!/usr/bin/env python3
"""Self-test of check-agent-plugins.py: one refused and one accepted case per rule, on temporary trees."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-agent-plugins.py"
_SPEC = importlib.util.spec_from_file_location("check_agent_plugins", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

SHA = "0123456789abcdef0123456789abcdef01234567"
SETTINGS = ".claude/settings.json"
AI_CONFIGURATION = "docs/developer/ai-configuration.md"
SUPPLY_CHAIN = "docs/developer/supply-chain.md"
PR_CI = """jobs:
  invariants:
    steps:
      - name: gate
        run: python scripts/quality/check-agent-plugins.py
      - name: self-test
        run: python scripts/quality/test_check_agent_plugins.py -v
"""
DOCUMENTED = "| `outil@epingle` | pinned plugin |\n"
RULE = ".claude/rules/openspec.md"
SECTION = "\n## CLI OpenSpec\n\n```bash\n# global install\nnpm install -g @fission-ai/openspec@2.4.1\n```\n\n## Next\n"
RULE_TEXT = "Outil : `openspec` 2.4.1 ; commandes `openspec init`.\n"


def settings(ref: object = SHA, enabled: object = None, source_type: str = "github") -> dict:
    source: dict = {"source": source_type, "repo": "owner/marketplace"}
    if ref is not None:
        source["ref"] = ref
    return {
        "extraKnownMarketplaces": {"epingle": {"source": source}},
        "enabledPlugins": {"outil@epingle": True} if enabled is None else enabled,
        "permissions": {"allow": []},
    }


class CheckAgentPluginsTest(unittest.TestCase):

    def run_gate(self, overrides: dict[str, object] | None = None) -> list[str]:
        """Builds an accepted tree, applies ``overrides`` (``None`` removes a file), and returns the failures."""
        files: dict[str, object] = {
            SETTINGS: json.dumps(settings(), indent=2),
            AI_CONFIGURATION: DOCUMENTED,
            SUPPLY_CHAIN: DOCUMENTED + SECTION,
            RULE: RULE_TEXT,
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
                path.write_text(content if isinstance(content, str) else json.dumps(content), encoding="utf-8")
            failures, *_ = gate.check(root)
            return failures

    def assert_refused(self, overrides: dict[str, object], *names: str) -> None:
        failures = self.run_gate(overrides)
        self.assertTrue(failures, f"expected a refusal for {overrides}")
        for name in names:
            self.assertTrue(any(name in failure for failure in failures), f"{name} not named in {failures}")

    # Accepted tree

    def test_a_pinned_and_documented_tree_passes(self):
        self.assertEqual([], self.run_gate())

    def test_a_git_marketplace_pinned_by_sha_passes(self):
        pinned = settings()
        pinned["extraKnownMarketplaces"]["epingle"]["source"] = {"source": "git", "url": "https://x.example/m.git",
                                                                  "ref": SHA}
        self.assertEqual([], self.run_gate({SETTINGS: pinned}))

    # Rule 1: every marketplace is pinned by a full lowercase commit SHA

    def test_a_marketplace_without_ref_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref=None)}, "epingle")

    def test_a_marketplace_on_a_branch_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref="main")}, "epingle")

    def test_a_marketplace_on_a_tag_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref="v1.0.0")}, "epingle")

    def test_a_marketplace_on_an_abbreviated_sha_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref=SHA[:12])}, "epingle")

    def test_a_marketplace_on_a_sha_of_39_or_41_characters_is_refused(self):
        for ref in (SHA[:39], SHA + "0"):
            with self.subTest(length=len(ref)):
                self.assert_refused({SETTINGS: settings(ref=ref)}, "epingle")

    def test_a_marketplace_on_a_sha_followed_by_a_line_break_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref=SHA + "\n")}, "epingle")

    def test_a_marketplace_on_an_uppercase_sha_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref=SHA.upper())}, "epingle")

    def test_a_marketplace_with_a_non_string_ref_is_refused(self):
        self.assert_refused({SETTINGS: settings(ref=12)}, "epingle")

    def test_a_marketplace_whose_source_type_cannot_be_pinned_is_refused(self):
        self.assert_refused({SETTINGS: settings(source_type="directory")}, "epingle")

    def test_a_marketplace_without_source_object_is_refused(self):
        broken = settings()
        broken["extraKnownMarketplaces"]["epingle"] = {"source": "owner/marketplace"}
        self.assert_refused({SETTINGS: broken}, "epingle")

    # Rule 2: the settings file is readable (fail-closed)

    def test_a_missing_settings_file_fails(self):
        self.assert_refused({SETTINGS: None}, SETTINGS)

    def test_an_invalid_json_settings_file_fails(self):
        self.assert_refused({SETTINGS: "{ not json"}, SETTINGS)

    def test_a_settings_file_that_is_not_an_object_fails(self):
        self.assert_refused({SETTINGS: "[]"}, SETTINGS)

    def test_marketplaces_that_are_not_an_object_fail(self):
        broken = settings()
        broken["extraKnownMarketplaces"] = [broken["extraKnownMarketplaces"]]
        self.assert_refused({SETTINGS: broken}, "extraKnownMarketplaces")

    def test_enabled_plugins_that_are_not_an_object_fail(self):
        self.assert_refused({SETTINGS: settings(enabled=["outil@epingle"])}, "enabledPlugins")

    # Rule 3: every enabled plugin is a boolean naming a declared marketplace

    def test_a_plugin_of_an_undeclared_marketplace_is_refused(self):
        self.assert_refused({SETTINGS: settings(enabled={"outil@epingle": True, "outil@inconnu": True}),
                             AI_CONFIGURATION: DOCUMENTED + "`outil@inconnu`\n",
                             SUPPLY_CHAIN: DOCUMENTED + "`outil@inconnu`\n"}, "outil@inconnu")

    def test_a_disabled_plugin_of_an_undeclared_marketplace_is_refused(self):
        self.assert_refused({SETTINGS: settings(enabled={"outil@epingle": True, "outil@inconnu": False})},
                            "outil@inconnu")

    def test_a_non_boolean_value_is_refused(self):
        self.assert_refused({SETTINGS: settings(enabled={"outil@epingle": "yes"})}, "outil@epingle")

    def test_a_key_without_marketplace_is_refused(self):
        self.assert_refused({SETTINGS: settings(enabled={"outil@epingle": True, "outil": True})}, "outil")

    def test_a_disabled_plugin_needs_no_documentation(self):
        self.assertEqual([], self.run_gate({SETTINGS: settings(enabled={"outil@epingle": True, "autre@epingle": False})}))

    # Rule 4: every enabled plugin is documented in both pages

    def test_a_plugin_missing_from_ai_configuration_is_refused(self):
        self.assert_refused({AI_CONFIGURATION: "no plugin here\n"}, "outil@epingle", AI_CONFIGURATION)

    def test_a_plugin_missing_from_supply_chain_is_refused(self):
        self.assert_refused({SUPPLY_CHAIN: "no plugin here\n"}, "outil@epingle", SUPPLY_CHAIN)

    def test_a_plugin_named_without_backticks_is_refused(self):
        self.assert_refused({SUPPLY_CHAIN: "outil@epingle without backticks\n"}, "outil@epingle", SUPPLY_CHAIN)

    def test_a_missing_ai_configuration_page_fails(self):
        self.assert_refused({AI_CONFIGURATION: None}, AI_CONFIGURATION)

    def test_a_missing_supply_chain_page_fails(self):
        self.assert_refused({SUPPLY_CHAIN: None}, SUPPLY_CHAIN)

    # Rule 5: the gate and its self-test run in the `invariants` job

    def test_a_gate_missing_from_the_invariants_job_fails(self):
        self.assert_refused({".github/workflows/pr-ci.yml": "jobs:\n  invariants:\n    steps: []\n"},
                            "check-agent-plugins.py", "test_check_agent_plugins.py")

    # Rule 6: the reference version of the OpenSpec CLI is exact and written once, the same in both places

    def test_two_different_cli_versions_are_refused(self):
        self.assert_refused({RULE: "Outil : `openspec` 2.4.0.\n"}, SUPPLY_CHAIN, RULE, "2.4.1", "2.4.0")

    def test_a_cli_version_that_is_not_exact_is_refused(self):
        self.assert_refused({RULE: "Outil : `openspec` 2.4.x.\n"}, RULE, "2.4.x")
        self.assert_refused({RULE: RULE_TEXT + "Ou `openspec` latest.\n"}, RULE, "latest")
        for spec in ("^2.4.1", "latest"):
            with self.subTest(spec=spec):
                self.assert_refused({SUPPLY_CHAIN: DOCUMENTED + SECTION.replace("@2.4.1", f"@{spec}")},
                                    SUPPLY_CHAIN, spec)

    def test_a_cli_version_followed_by_a_suffix_is_refused(self):
        for spec in ("2.4.1-rc.1", "2.4.1.0"):
            with self.subTest(spec=spec):
                # Between backticks, the version is named as inexact, not only as different from the page.
                self.assert_refused({RULE: f"Outil : `openspec` {spec} ; commandes.\n"}, f"{RULE} writes `{spec}`")

    def test_a_missing_section_rule_or_version_is_refused(self):
        for label, overrides, named in (
                ("no section", {SUPPLY_CHAIN: DOCUMENTED}, SUPPLY_CHAIN),
                ("no section but the version under another title",
                 {SUPPLY_CHAIN: DOCUMENTED + SECTION.replace("## CLI OpenSpec", "## Tools")}, SUPPLY_CHAIN),
                ("version outside of the section", {SUPPLY_CHAIN: DOCUMENTED + "\n## CLI OpenSpec\n\nTo do.\n"
                                                                  "\n## Next\n\n@fission-ai/openspec@2.4.1\n"},
                 SUPPLY_CHAIN),
                ("no rule", {RULE: None}, RULE),
                ("rule without version", {RULE: "Outil : `openspec`.\n"}, RULE)):
            with self.subTest(label=label):
                self.assert_refused(overrides, named)

    # Command line

    def test_main_reports_the_failures_and_exits_with_one(self):
        with tempfile.TemporaryDirectory() as directory:
            stderr = io.StringIO()
            argv = sys.argv
            sys.argv = ["check-agent-plugins.py", "--root", directory]
            try:
                with contextlib.redirect_stderr(stderr):
                    code = gate.main()
            finally:
                sys.argv = argv
        self.assertEqual(1, code)
        self.assertIn("AGENT PLUGINS FAILED:", stderr.getvalue())


if __name__ == "__main__":
    unittest.main()
