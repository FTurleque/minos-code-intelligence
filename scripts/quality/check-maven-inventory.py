#!/usr/bin/env python3
"""Fail when the Maven inventory handed to the vulnerability scan has nothing to judge.

The ``verify`` job writes the resolved inventory of the reactor (CycloneDX) to ``target/sbom/minos.cdx.json`` and
OSV-Scanner reads it. The scanner's action turns "no package found" into a success, so an empty or misplaced
inventory would pass the gate without judging anything. This script refuses, before the scan, a file that is
missing, is not a CycloneDX document, or holds no third-party Maven component with a version.

What this does not prove: that the inventory is complete, nor that the scanner reads it.

Self-test: scripts/quality/test_check_maven_inventory.py.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - après l'ajout du dossier du script au chemin

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
INVENTORY = "target/sbom/minos.cdx.json"
OWN_GROUP = "com.minos"


def judgeable(component: object) -> bool:
    """A third-party Maven component the scanner can match against an advisory: a purl and a version."""
    return (isinstance(component, dict)
            and str(component.get("purl", "")).startswith("pkg:maven/")
            and bool(component.get("version"))
            and component.get("group") != OWN_GROUP)


def check(root: Path) -> tuple[list[str], int]:
    path = root / INVENTORY
    if not path.is_file():
        return [f"{INVENTORY}: not found, the Maven dependencies would not be scanned"], 0
    try:
        document = json.loads(path.read_text(encoding="utf-8"))
    except ValueError as error:
        return [f"{INVENTORY}: not readable JSON ({type(error).__name__})"], 0
    if not isinstance(document, dict) or document.get("bomFormat") != "CycloneDX":
        return [f"{INVENTORY}: not a CycloneDX document"], 0
    count = sum(1 for component in document.get("components") or [] if judgeable(component))
    if not count:
        return [f"{INVENTORY}: no third-party Maven component with a version, the scan would judge nothing"], 0
    return [], count


def main(argv: list[str] | None = None) -> int:
    failures, count = check(gate_cli.parse_root(__doc__, DEFAULT_ROOT, argv))
    if gate_cli.report_failures("MAVEN INVENTORY GATE", failures):
        return 1
    print(f"MAVEN INVENTORY GATE SUCCESS (third-party Maven components={count})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
