"""Manifeste d'une campagne FURY : les ADR qu'il ouvre à la modification, et ceux que le propriétaire a confirmés.

Un manifeste approuvé (`"approved": true`) liste dans `authorized_files` les ADR que la campagne modifie. Le fichier
seul ne prouve pas l'accord : le shell ou un outil MCP peut l'écrire sans passer par `guard_paths.py`. La preuve est la
liste confirmée, tenue dans `.git/fury/<campagne>.json` du dossier principal, hors de l'historique. `guard_paths.py`
demande confirmation pour chaque ADR qui n'y figure pas ; `post_edit.py`, qui ne s'exécute qu'après une écriture
acceptée, y inscrit ceux que le manifeste ouvre.
"""
from __future__ import annotations

import json
import re
from pathlib import Path

from _common import project_root

CAMPAIGNS = "docs/project/sprints/campaigns"
CAMPAIGN_NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_-]{0,79}")
# What a campaign may open: the decisions, current or archived. Never the guards, the workflows or the specifications.
OPENED_BY_A_CAMPAIGN = re.compile(r"^docs/(?:architecture|project/history)/adr/.+\.md$")


def is_manifest(relative: str) -> bool:
    return relative.startswith(CAMPAIGNS + "/") and relative.endswith(".json")


def read_json(path: Path) -> object:
    """Le contenu du fichier, ou None s'il est absent ou illisible."""
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return None


def campaign_of(plan: object) -> str:
    """Le nom de la campagne, "" s'il ne peut pas nommer un fichier."""
    name = plan.get("campaign") if isinstance(plan, dict) else None
    return name if isinstance(name, str) and CAMPAIGN_NAME.fullmatch(name) else ""


def opened_files(plan: object) -> list[str]:
    """Les ADR que le manifeste d'une campagne approuvée ouvre à la modification (chemins exacts)."""
    if not isinstance(plan, dict) or plan.get("approved") is not True:
        return []
    listed = plan.get("authorized_files")
    return [name for name in listed if isinstance(name, str) and OPENED_BY_A_CAMPAIGN.match(name)] \
        if isinstance(listed, list) else []


def record_of(campaign: str) -> Path:
    return project_root().resolve() / ".git" / "fury" / f"{campaign}.json"


def confirmed_files(campaign: str) -> list[str]:
    """Les ADR que le propriétaire a confirmés pour cette campagne."""
    confirmed = read_json(record_of(campaign)) if campaign else None
    return confirmed if isinstance(confirmed, list) else []


def remember_confirmation(manifest: Path) -> None:
    """Inscrit les ADR que le manifeste ouvre, à la place des précédents ; son écriture vient d'être acceptée."""
    plan = read_json(manifest)
    campaign = campaign_of(plan)
    opened = opened_files(plan)
    if not campaign or opened == confirmed_files(campaign):
        return
    record = record_of(campaign)
    try:
        record.parent.mkdir(exist_ok=True)
        record.write_text(json.dumps(opened, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
    except OSError:
        return  # pas de trace : les ADR demanderont confirmation un par un
