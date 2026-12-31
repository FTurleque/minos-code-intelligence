#!/usr/bin/env python3
"""Self-test of check-maven-inventory.py: an inventory that would be scanned for nothing is refused."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import json
import tempfile
import unittest
from pathlib import Path

_MODULE_PATH = Path(__file__).parent / "check-maven-inventory.py"
_SPEC = importlib.util.spec_from_file_location("check_maven_inventory", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
_SPEC.loader.exec_module(gate)

THIRD_PARTY = {"group": "org.slf4j", "name": "slf4j-api", "version": "2.0.17",
               "purl": "pkg:maven/org.slf4j/slf4j-api@2.0.17?type=jar"}
OWN_MODULE = {"group": "com.minos", "name": "minos-domain", "version": "1.0.0",
              "purl": "pkg:maven/com.minos/minos-domain@1.0.0?type=jar"}


class InventoryTest(unittest.TestCase):

    def run_gate(self, content: str | None) -> tuple[int, str]:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            if content is not None:
                path = root / "target" / "sbom" / "minos.cdx.json"
                path.parent.mkdir(parents=True)
                path.write_text(content, encoding="utf-8")
            output = io.StringIO()
            with contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
                code = gate.main(["--root", directory])
            return code, output.getvalue()

    def refused(self, content: str | None, reason: str) -> None:
        code, output = self.run_gate(content)
        self.assertEqual(1, code, output)
        self.assertIn("MAVEN INVENTORY GATE FAILED", output)
        self.assertIn(reason, output)

    def test_an_inventory_of_third_party_components_is_accepted_and_counted(self):
        code, output = self.run_gate(json.dumps({"bomFormat": "CycloneDX", "components": [OWN_MODULE, THIRD_PARTY]}))
        self.assertEqual(0, code, output)
        self.assertIn("third-party Maven components=1", output)

    def test_a_missing_inventory_is_refused(self):
        self.refused(None, "not found")

    def test_an_unreadable_inventory_is_refused(self):
        self.refused("{ not json", "not readable JSON")

    def test_a_document_that_is_not_cyclonedx_is_refused(self):
        self.refused(json.dumps({"components": [THIRD_PARTY]}), "not a CycloneDX document")
        self.refused("[]", "not a CycloneDX document")

    def test_an_inventory_without_components_is_refused(self):
        self.refused(json.dumps({"bomFormat": "CycloneDX"}), "no third-party Maven component")
        self.refused(json.dumps({"bomFormat": "CycloneDX", "components": []}), "no third-party Maven component")

    def test_an_inventory_of_the_projects_own_modules_only_is_refused(self):
        self.refused(json.dumps({"bomFormat": "CycloneDX", "components": [OWN_MODULE]}),
                     "no third-party Maven component")

    def test_a_component_the_scanner_cannot_judge_does_not_count(self):
        without_version = {"group": "a", "name": "b", "purl": "pkg:maven/a/b"}
        without_purl = {"group": "a", "name": "b", "version": "1"}
        self.refused(json.dumps({"bomFormat": "CycloneDX", "components": [without_version, without_purl, "x"]}),
                     "no third-party Maven component")


if __name__ == "__main__":
    unittest.main()
