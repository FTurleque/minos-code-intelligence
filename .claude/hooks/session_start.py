"""SessionStart : situe la session dans le dépôt (branche, état, changements OpenSpec actifs, audit en cours).

Tout est lu dans l'arbre de travail du `cwd` de l'événement, à défaut dans le dossier principal.

Sortie courte, sans appel réseau. Toute erreur est ignorée.
"""
from __future__ import annotations

import os
import re
import shutil
import subprocess
from pathlib import Path

from _common import add_context, current_branch, git, project_root, read_event, working_tree


def active_changes(tree: Path) -> str:
    openspec = shutil.which("openspec")
    if not openspec:
        return ""
    try:
        out = subprocess.run([openspec, "list"], cwd=tree, capture_output=True, text=True, timeout=10, check=False)
    except Exception:
        return ""
    lines = [line.strip() for line in out.stdout.splitlines() if re.search(r"\d+/\d+ tasks|no tasks", line)]
    return "; ".join(lines[:8])


def version_gap(tree: Path) -> str:
    """Le signalement d'une CLI `openspec` d'une autre version que celle de la règle, ou "".

    Une règle absente ou sans version, une CLI absente, en échec ou à la sortie illisible ne disent rien.
    """
    openspec = shutil.which("openspec")
    if not openspec:
        return ""
    try:
        rule = (tree / ".claude" / "rules" / "openspec.md").read_text(encoding="utf-8")
        out = subprocess.run([openspec, "--version"], cwd=tree, capture_output=True, text=True, timeout=5, check=False)
    except Exception:
        return ""
    expected = re.search(r"`openspec` (\d+\.\d+\.\d+)", rule)
    installed = re.search(r"^\s*(\d+\.\d+\.\d+)\s*$", out.stdout, re.MULTILINE)
    if out.returncode or not expected or not installed or installed[1] == expected[1]:
        return ""
    return (f"CLI openspec {installed[1]} sur ce poste, {expected[1]} attendue "
            "(docs/developer/supply-chain.md, « CLI OpenSpec »).")


def audit_progress(tree: Path) -> str:
    """La dernière section de sprint du suivi de l'audit en cours, ou "".

    L'audit en cours est le dossier daté (`<AAAA-MM-JJ>/`) le plus récent de `docs/project/audits/`.
    """
    audits = tree / "docs" / "project" / "audits"
    folders = sorted(path for path in audits.glob("[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]") if path.is_dir())
    if not folders or not (folders[-1] / "SUIVI.md").is_file():
        return ""
    suivi = folders[-1] / "SUIVI.md"
    sprints = re.findall(r"^## (Sprint \d+[^\n]*)", suivi.read_text(encoding="utf-8", errors="ignore"), re.MULTILINE)
    if not sprints:
        return ""
    return f"Audit en cours : {suivi.relative_to(tree).as_posix()} (dernière section : {sprints[-1][:120]})."


def main() -> None:
    cwd = read_event().get("cwd") or ""
    tree = (working_tree(Path(cwd)) if os.path.isdir(cwd) else None) or project_root()
    branch = current_branch(tree) or "(détachée)"
    head = git("rev-parse", "--short", "HEAD", directory=tree)
    dirty = len([line for line in git("status", "--short", directory=tree).splitlines() if line.strip()])
    parts = [f"MINOS — branche {branch} @ {head}, {dirty} fichier(s) modifié(s) ou non suivi(s)."]
    if branch == "main":
        parts.append("Branche protégée : créer une branche thématique avant tout commit (jamais de push direct).")
    changes = active_changes(tree)
    if changes:
        parts.append(f"Changements OpenSpec actifs : {changes}.")
    gap = version_gap(tree)
    if gap:
        parts.append(gap)
    audit = audit_progress(tree)
    if audit:
        parts.append(audit)
    parts.append("Consignes : AGENTS.md et .claude/rules/ ; commandes /minos:* ; réponses en français.")
    add_context("SessionStart", " ".join(parts))


if __name__ == "__main__":
    main()
