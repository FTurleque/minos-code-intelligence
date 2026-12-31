"""Aide commune des hooks Claude Code de MINOS (Python 3, bibliothèque standard seule).

Règle de conduite : un hook ne doit jamais bloquer le travail par accident. Toute erreur interne
(entrée illisible, git absent, délai dépassé) laisse passer l'action ; seuls les refus explicites
écrits dans les gardes sont émis. L'un d'eux est fermé par défaut : un push dont la branche source
ne peut pas être lue est refusé (`guard_bash.py`). Une demande de confirmation retenue par `guard_bash.py`
est émise même si une erreur interne survient ensuite ; `permission` termine le processus. `guard_paths.py`
fait exception : une erreur interne y demande confirmation.
"""
from __future__ import annotations

import json
import os
import re
import socket
import subprocess
import sys
from functools import cache
from pathlib import Path

PROTECTED_BRANCHES = ("main",)
# Removed from an absolute path before it is compared with the main folder.
LONG_PATH = re.compile(r"^(?:[\\/]{2}[?.]|\\\?\?)[\\/](?:(?P<share>UNC[\\/])|(?=[A-Za-z]:[\\/]))", re.IGNORECASE)
LOCAL_HOSTS = ("wsl$", "wsl.localhost")  # hosts that answer without a network


def read_event() -> dict:
    try:
        return json.loads(sys.stdin.buffer.read().decode("utf-8"))
    except Exception:  # entrée absente ou illisible : ne rien décider
        return {}


def project_root() -> Path:
    env = os.environ.get("CLAUDE_PROJECT_DIR")
    if env:
        return Path(env)
    return Path(__file__).resolve().parents[2]


def working_tree(location: Path) -> Path | None:
    """Racine de l'arbre de travail qui contient `location`, ou None hors du dossier principal.

    Le premier dossier, de `location` vers le dossier principal, dont `.git` est un fichier : la marque d'un
    arbre de travail lié (`.claude/worktrees/<nom>`). À défaut, le dossier principal.
    """
    root = project_root().resolve()
    location = resolve(location)
    if location != root and root not in location.parents:
        return None
    return tree_above(location, root)


def tree_above(location: Path, root: Path) -> Path:
    return next(folder for folder in (location, *location.parents) if folder == root or (folder / ".git").is_file())


def without_long_prefix(path: Path | str) -> Path:
    return Path(LONG_PATH.sub(lambda prefix: "\\\\" if prefix["share"] else "", str(path)))


def host_of(path: Path) -> str:
    """La machine que nomme un chemin réseau, "" pour tout autre chemin."""
    return path.drive[2:].partition("\\")[0].casefold() if path.drive.startswith("\\\\") else ""


@cache
def is_this_machine(host: str) -> bool:
    names = {name.casefold() for name in (socket.gethostname(), os.environ.get("COMPUTERNAME", "")) if name}
    if host == "localhost" or host in names:
        return True
    try:  # an address of this machine is one a socket can be bound to; nothing is sent
        address = host.removesuffix(".ipv6-literal.net").replace("-", ":").replace("s", "%") if "ipv6" in host else host
        family, kind, protocol, _, target = socket.getaddrinfo(address, 0, type=socket.SOCK_STREAM,
                                                               flags=socket.AI_NUMERICHOST)[0]
        with socket.socket(family, kind, protocol) as probe:
            probe.bind(target)
        return True
    except (OSError, ValueError):
        return False


def written_path(file_path: str, cwd: str = "") -> Path:
    """Le chemin absolu, tel qu'il est écrit ; un chemin relatif part de `cwd`, le dossier de l'événement."""
    candidate = without_long_prefix(file_path)
    return candidate if candidate.is_absolute() else without_long_prefix(cwd or project_root()) / candidate


def resolve(path: Path) -> Path:
    """Le chemin résolu ; ce que le système refuse de lire est gardé tel qu'il est écrit.

    Un chemin d'une autre machine que celle du projet n'est pas résolu : le hook ne l'attend pas.
    """
    path = without_long_prefix(path)
    host = host_of(path)
    if host and host not in (host_of(without_long_prefix(project_root())), *LOCAL_HOSTS) and not is_this_machine(host):
        return Path(os.path.normpath(path))
    try:
        return without_long_prefix(path.resolve())
    except OSError:
        return path if path == path.parent else resolve(path.parent) / path.name


def resolved_path(file_path: str, cwd: str = "") -> Path:
    return resolve(written_path(file_path, cwd))


@cache
def repository_roots() -> tuple[Path, ...]:
    """Le dossier du projet et, si c'est un arbre de travail lié, le dossier principal que son fichier `.git` désigne."""
    root = resolve(project_root())
    try:
        label, _, target = (root / ".git").read_text(encoding="utf-8").partition(":")
    except (OSError, ValueError):  # a folder, absent or unreadable: the project stands alone
        return (root,)
    trees = resolve(root / target.strip()).parent
    linked = label == "gitdir" and trees.name == "worktrees" and trees.parent.name == ".git"
    return (root, trees.parent.parent) if linked else (root,)


def same_folder(first: Path, second: Path) -> bool:
    try:
        return os.path.samefile(first, second)
    except (OSError, ValueError):
        return False


def place(path: Path) -> tuple[Path, Path] | None:
    """Le dossier du dépôt qui contient ce chemin résolu et le chemin sous ce dossier, None hors du dépôt.

    Un dossier du dépôt est reconnu par son nom, sinon par son identité sur le disque.
    """
    roots = repository_roots()
    for root in roots:
        if path == root or root in path.parents:
            return root, path
    if host_of(path) and not is_this_machine(host_of(path)):
        return None
    for folder in (path, *path.parents):
        for root in roots:
            if same_folder(folder, root):
                inside = resolve(root / path.relative_to(folder))
                return (root, inside) if inside == root or root in inside.parents else None
    return None


def locate(file_path: str, cwd: str = "") -> tuple[Path, str] | None:
    """L'arbre de travail qui contient le fichier et son chemin dans cet arbre (séparateurs `/`).

    None si le fichier est hors du dépôt.
    """
    placed = place(resolved_path(file_path, cwd)) if file_path else None
    if placed is None or placed[0] == placed[1]:
        return None
    root, candidate = placed
    tree = tree_above(candidate.parent, root)
    return tree, candidate.relative_to(tree).as_posix()


def is_ordinary(file_path: str, cwd: str = "") -> bool:
    """Faux si le chemin d'un fichier du dépôt n'est pas écrit comme celui d'un fichier ordinaire.

    Seuls comptent les segments écrits après le dossier principal : celui-ci peut porter n'importe quel nom.
    """
    path = written_path(file_path, cwd)
    inside: list[str] = []
    for folder in (path, *path.parents):
        placed = place(resolve(folder))
        if placed is None or placed[0] == placed[1]:
            break
        inside.append(folder.name)
    return all(name == ".." or (":" not in name and not name.endswith((".", " "))) for name in inside)


def git(*arguments: str, timeout: float = 5.0, directory: Path | None = None) -> str:
    """Sortie d'une commande git lancée dans `directory` (par défaut le dossier principal), "" en cas d'échec."""
    try:
        completed = subprocess.run(
            ["git", *arguments], cwd=directory or project_root(), capture_output=True, text=True,
            timeout=timeout, check=False)
        return completed.stdout.strip() if completed.returncode == 0 else ""
    except Exception:
        return ""


def current_branch(directory: Path | None = None) -> str:
    """Branche extraite dans `directory` ; "" si elle est illisible ou si HEAD est détachée."""
    return git("branch", "--show-current", directory=directory)


def permission(decision: str, reason: str) -> None:
    """Émet une décision PreToolUse (`deny`, `ask` ou `allow`) puis termine."""
    json.dump({
        "hookSpecificOutput": {
            "hookEventName": "PreToolUse",
            "permissionDecision": decision,
            "permissionDecisionReason": reason,
        }
    }, sys.stdout)
    sys.exit(0)


def add_context(event_name: str, text: str) -> None:
    """Ajoute du contexte pour le modèle (PostToolUse, SessionStart) puis termine."""
    json.dump({
        "hookSpecificOutput": {"hookEventName": event_name, "additionalContext": text}
    }, sys.stdout)
    sys.exit(0)
