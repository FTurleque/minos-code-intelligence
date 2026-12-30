"""PreToolUse (Edit, Write, MultiEdit, NotebookEdit) : protège ce qui ne se modifie pas à la main.

- refuse un chemin du dépôt dont l'écriture n'est pas celle d'un fichier ordinaire, et l'édition d'un manifeste de campagne
  FURY dont le contenu final ne peut pas être calculé ;
- refuse les fichiers générés (`target/`, `build/`, `.intellijPlatform/`, `docs/developer/generated/`) : on régénère ;
- refuse l'écriture d'un secret apparent (clé privée, jeton GitHub, clé AWS, clé MINOS_TEAM_KEY_*) ;
- demande confirmation pour les surfaces de gouvernance : historique figé (archives OpenSpec, audits
  archivés, versions datées d'un audit, docs/project/history), spécifications OpenSpec courantes (elles se modifient par archivage),
  goldens de caractérisation, workflows, liste des checks exigés, listes de tolérance des gardes,
  licence et sécurité, hooks et réglages de l'agent (`.claude/hooks/`, `.claude/settings.json`,
  `.claude/settings.local.json`), dossier ou fichier `.git` à tout niveau, dans le dépôt ou hors de lui.
  Les écritures par le shell ou par un outil MCP ne passent pas par ce hook : elles ne sont pas suivies.

Une campagne FURY approuvée lève la demande pour les seuls ADR que son manifeste liste dans `authorized_files`, dans
ses propres arbres de travail, et que le propriétaire a confirmés : écrire un manifeste approuvé qui liste un ADR
demande confirmation, et `post_edit.py` retient la liste acceptée (`_campaign.py`). Un manifeste écrit autrement
n'ouvre rien.

Les motifs s'appliquent au chemin du fichier dans son arbre de travail (dossier principal ou
`.claude/worktrees/<nom>`).

Contrairement aux autres hooks, une erreur interne (entrée illisible, module voisin qui ne s'importe pas, exception)
demande confirmation au lieu de laisser passer l'écriture.

Voir docs/developer/ai-configuration.md.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path


def ask_on_internal_error(error: Exception) -> None:
    """Demande confirmation puis termine. N'emploie aucun module voisin : l'un d'eux peut être la cause.

    Le motif ne porte que le type de l'erreur : son message peut citer un chemin absolu."""
    reason = (f"guard_paths.py a échoué ({type(error).__name__}) et n'a pas pu juger cette écriture : "
              "relire le chemin et le contenu visés avant de la confirmer.")
    print(json.dumps({"hookSpecificOutput": {"hookEventName": "PreToolUse", "permissionDecision": "ask",
                                             "permissionDecisionReason": reason}}))
    sys.exit(0)


try:
    from _campaign import (CAMPAIGNS, OPENED_BY_A_CAMPAIGN, campaign_of, confirmed_files, is_manifest, opened_files,
                           read_json)
    from _common import is_ordinary, locate, permission, project_root, resolved_path
except Exception as error:
    ask_on_internal_error(error)

DENY_PREFIXES = (
    ("target/", "fichier généré par Maven : le régénérer par le build"),
    ("docs/developer/generated/", "document généré : le régénérer par son script (voir docs/developer/quality-gates.md)"),
)
DENY_CONTAINS = (
    ("/target/", "fichier généré par Maven : le régénérer par le build"),
    ("/build/", "répertoire généré par Gradle"),
    ("/.intellijPlatform/", "répertoire généré par Gradle"),
)

# Judged apart from ASK_RULES: neither a campaign nor the creation of a file lifts it, and it holds outside the repository.
GIT_FOLDER = re.compile(r"(?:^|/)(?:\.git|git~\d+)[. ]*(?::[^/]*)?(?:/|$)", re.IGNORECASE)

ASK_RULES = (
    (re.compile(r"^openspec/changes/archive/"),
     "Historique OpenSpec figé : les changements archivés ne se réécrivent pas (ses références à d'anciens chemins sont de l'historique)."),
    (re.compile(r"^docs/project/audits/archive/|^docs/project/audits/[^/]+/archive/"),
     "Audit archivé : état du moment, à ne corriger que pour un lien ou une erreur factuelle."),
    (re.compile(r"^docs/project/audits/[^/]+/versions/\d{4}-\d{2}-\d{2}/"),
     "Version datée d'un audit : état figé à sa date ; une nouvelle vérification ajoute un nouveau dossier daté."),
    (re.compile(r"^docs/project/history/"),
     "Documentation historique (docs/developer/milestone-artifacts.md) : conservée comme état d'époque."),
    (re.compile(r"^openspec/specs/"),
     "Les spécifications courantes se modifient par `openspec archive` d'un changement (deltas ADDED/MODIFIED), pas à la main."),
    (re.compile(r"^minos-app/src/test/resources/characterization/"),
     "Golden de caractérisation : ne le régénérer qu'avec une justification écrite (changement voulu, additif) et indépendante de l'hôte."),
    (re.compile(r"^\.github/workflows/"),
     "Workflow GitHub : surface de gouvernance. Valider le YAML (yaml.safe_load), garder les actions épinglées par SHA, rejouer check-workflow-pins, check-single-execution et check-ci-wiring."),
    (re.compile(r"^\.github/required-checks\.json$"),
     "Liste déclarée des checks exigés par le ruleset : un changement doit être suivi de scripts/quality/verify-ruleset.py et d'une action manuelle sur GitHub."),
    (re.compile(r"^scripts/architecture/private-io-allowlist\.json$"),
     "Liste de tolérance en cliquet : elle ne fait que se resserrer ; chaque entrée porte une justification nominative."),
    (re.compile(r"^docs/architecture/adr/[A-Z]+-\d{4}-"),
     "ADR : une décision acceptée ne se réécrit pas ; clarifier sans changer le sens, consigner un écart, ou écrire un ADR qui la remplace."),
    (re.compile(r"^(LICENSE|SECURITY\.md|CONTRIBUTING\.md|\.gitleaks\.toml)$"),
     "Document juridique ou de sécurité du dépôt : modification à confirmer par le propriétaire."),
    # Case-insensitive: the file systems of the contributors' machines may be.
    (re.compile(r"^\.claude/(hooks/|settings(\.local)?\.json$)", re.IGNORECASE),
     "Garde-fou de l'agent (hooks, réglages) : une modification change ce que l'agent peut faire sans confirmation ; "
     "à confirmer par le propriétaire."),
)

# The matched text is what must not exist yet: the file of an ADR, the whole dated folder of an audit.
CREATED_FREELY = re.compile(
    r"^(?:docs/architecture/adr/.+|docs/project/audits/(?!archive/)[^/]+/versions/\d{4}-\d{2}-\d{2}(?=/))")

CAMPAIGN_TREE = re.compile(r"fury-(?P<campaign>.+?)(?:-c\d+)?")

SECRET_PATTERNS = (
    (re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |DSA |PGP )?PRIVATE KEY-----"), "clé privée"),
    (re.compile(r"\bAKIA[0-9A-Z]{16}\b"), "identifiant d'accès AWS"),
    (re.compile(r"\bgh[pousr]_[A-Za-z0-9]{36,}\b"), "jeton GitHub"),
    (re.compile(r"\bgithub_pat_[A-Za-z0-9_]{50,}\b"), "jeton GitHub à granularité fine"),
    (re.compile(r"\bxox[abprs]-[A-Za-z0-9-]{10,}\b"), "jeton Slack"),
    (re.compile(r"\bMINOS_TEAM_KEY_[A-Z0-9_]+\s*=\s*[A-Za-z0-9+/=_-]{16,}"), "clé maîtresse MINOS"),
)


def content_of(tool_input: dict) -> str:
    parts = [tool_input.get("content"), tool_input.get("new_string"), tool_input.get("new_source")]
    for edit in tool_input.get("edits") or []:
        parts.append(edit.get("new_string"))
    return "\n".join(part for part in parts if isinstance(part, str))


def opened_by_the_campaign(tree: Path, relative: str) -> bool:
    """Vrai si l'arbre est celui d'une campagne FURY (`fury-<campagne>`, `fury-<campagne>-c<rang>`) dont le
    manifeste approuvé liste ce fichier, confirmé par le propriétaire."""
    named = CAMPAIGN_TREE.fullmatch(tree.name)
    if named is None or tree.parent != project_root().resolve() / ".claude" / "worktrees":
        return False
    if relative not in confirmed_files(named["campaign"]):
        return False
    plans = map(read_json, (tree / CAMPAIGNS).glob("*.json"))
    return any(relative in opened_files(plan) and campaign_of(plan) == named["campaign"] for plan in plans)


def text_after(tool_input: dict, target: Path) -> str | None:
    """Le contenu du fichier après l'écriture, ou None s'il ne peut pas être calculé."""
    if isinstance(tool_input.get("content"), str):
        return tool_input["content"]
    try:
        text = target.read_text(encoding="utf-8")
    except (OSError, ValueError):
        return None
    for edit in tool_input.get("edits") or [tool_input]:
        old, new = edit.get("old_string"), edit.get("new_string")
        if not isinstance(old, str) or not isinstance(new, str) or old not in text:
            return None
        text = text.replace(old, new, -1 if edit.get("replace_all") else 1)
    return text


def judge_campaign(tool_input: dict, tree: Path, relative: str) -> None:
    """Demande confirmation quand l'écriture d'un manifeste ouvre des ADR que le propriétaire n'a pas encore confirmés.

    Refuse une édition au résultat incalculable : une confirmation qui ne nomme pas les ADR ne vaut pas accord."""
    if not is_manifest(relative):
        return
    text = text_after(tool_input, tree / relative)
    if text is None:
        permission("deny", f"{relative} : contenu final incalculable (texte à remplacer introuvable ou fichier illisible), "
                           "or il peut ouvrir des ADR à la modification ; réécrire le fichier entier.")
    try:
        plan = json.loads(text)
    except ValueError:
        return  # JSON invalide : le manifeste n'ouvre rien
    confirmed = confirmed_files(campaign_of(plan))
    added = [name for name in opened_files(plan) if name not in confirmed]
    if added:
        permission("ask", f"{relative} : cet accord de campagne FURY autorise, sans autre demande, la modification de "
                          f"{', '.join(added)}. Confirmer que le propriétaire l'a donné.")


def judge_git_folder(path: str) -> None:
    """Demande confirmation pour un chemin qui a un segment `.git`, nommé dans le motif à partir de ce segment."""
    found = GIT_FOLDER.search(path)
    if found:
        permission("ask", f"{path[found.start():].lstrip('/')} : Dossier Git (configuration, hooks, accords des campagnes "
                          "FURY) : une modification change ce que Git exécute ou ce que l'agent peut faire sans "
                          "confirmation ; à confirmer par le propriétaire.")


def main() -> None:
    event = json.loads(sys.stdin.buffer.read().decode("utf-8"))
    tool_input = event.get("tool_input") or {}
    written, cwd = tool_input.get("file_path") or tool_input.get("notebook_path") or "", event.get("cwd") or ""
    if not written:
        return
    located = locate(written, cwd)
    if located is None:
        judge_git_folder(resolved_path(written, cwd).as_posix())
        return
    tree, relative = located
    if not is_ordinary(written, cwd):
        permission("deny", f"{relative} : un chemin dont l'écriture n'est pas celle d'un fichier ordinaire du dépôt est "
                           "refusé ; nommer le fichier par son chemin ordinaire.")
    for prefix, reason in DENY_PREFIXES:
        if relative.startswith(prefix):
            permission("deny", f"{relative} : {reason}.")
    for fragment, reason in DENY_CONTAINS:
        if fragment in "/" + relative:
            permission("deny", f"{relative} : {reason}.")
    text = content_of(tool_input)
    for pattern, label in SECRET_PATTERNS:
        if pattern.search(text):
            permission("deny", f"Secret apparent ({label}) dans le contenu à écrire dans {relative} : "
                               "ne jamais versionner de secret (Gitleaks est un check exigé).")
    judge_git_folder(relative)
    judge_campaign(tool_input, tree, relative)
    if OPENED_BY_A_CAMPAIGN.match(relative) and opened_by_the_campaign(tree, relative):
        return
    for pattern, reason in ASK_RULES:
        if pattern.search(relative):
            created = CREATED_FREELY.match(relative)
            if created and not (tree / created.group()).exists():
                continue  # un nouvel ADR (commande /minos:adr) ou un nouveau dossier daté d'audit se crée librement
            permission("ask", f"{relative} : {reason}")


if __name__ == "__main__":
    try:
        main()
    except Exception as error:  # SystemExit passe : une décision déjà émise reste
        ask_on_internal_error(error)
