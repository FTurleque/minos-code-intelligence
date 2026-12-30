"""PreToolUse (Bash, PowerShell) : garde-fous de gouvernance Git et GitHub de MINOS.

Refuse : push forcé (`--force`, `-f`, refspec préfixée par `+`), push qui met à jour `main` (destination `main`,
motif de destination qui peut la désigner, destination illisible, ou push sans destination nommée ou vers `HEAD`
depuis `main`), contournement des hooks (`--no-verify`), signature des commits désactivée (`--no-gpg-sign`,
`commit.gpgsign` fixé à une valeur fausse par `-c` ou écrit par `git config`), `gh pr merge --admin`, suppression ou
déplacement d'un tag de release (les tags `vX.Y.Z` sont immuables, jamais retaguées), suppression d'une release.
Demande confirmation : `git reset --hard`, `git clean`, `git push --force-with-lease`,
`git checkout -- .` / `git restore .` (travail local perdu), sous-commande de git illisible, configuration de
ligne de commande (`-c`, `--config-env`) qui définit un alias, une inclusion, un dossier de hooks ou un réglage de
push, écriture `git config` d'une telle clé (ou renommage vers sa section, clé illisible ou sans point, option
inconnue, éditeur), valeur illisible de `commit.gpgsign`, `git remote set-url --push`, variable d'environnement de
configuration git (`GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, `GIT_CONFIG_GLOBAL`, `GIT_CONFIG_SYSTEM`) affectée ou
exportée, toute commande `git tag` qui n'est pas une lecture reconnue (`tag_needs_confirmation`).
Un refus l'emporte sur une confirmation de la même commande : la première confirmation est retenue et
émise après le jugement de toute la commande.

Le programme est reconnu par son nom de fichier (`git`, `gh` et les enveloppes de `_shell.WRAPPERS`, quels que
soient le chemin, la casse et `.exe`). Un programme tenu par une variable ou une substitution, ou écrit en Bash
avec un motif ou des accolades (`g*t`, `g{i,}t`), dont la sous-commande est `push`, est jugé comme `git push`.

Les options sont lues ainsi : pour `gh`, celles qui précèdent la sous-commande sont sautées (`gh pr -R x merge`),
et `--admin=…` vaut `--admin` ; pour `git`, une option longue qui est un préfixe d'une option jugée vaut cette
option (`--mirro`, `--no-veri`, `--force-w`), préfixe ambigu compris.

La branche d'un push est celle du dossier où la commande s'exécute : le `cwd` de l'événement, modifié par les
`cd` en tête de commande et par `git -C`, ou la branche que la commande crée avant lui dans une chaîne `&&`.
Quand un push dépend de cette branche et qu'elle ne peut pas être établie, il est refusé : dossier ou branche
illisible, HEAD détachée, `cd` ailleurs qu'en tête, `--git-dir`, `--work-tree`, `GIT_DIR`, autre changement de
branche dans la même commande.

L'outil de l'événement (`tool_name`) choisit la lecture de la commande (`_shell.py`). Un push dont la
destination est une variable, une substitution, un splat ou une expression est refusé ; les deux
interrogations de la branche courante (`git branch --show-current`, `git rev-parse --abbrev-ref HEAD`) valent
la branche du dossier du shell, même quand `git -C` désigne un autre dossier pour le push.

Le garde juge ce qui est énuméré ici et dans docs/developer/ai-configuration.md ; tout le reste passe, sans
être suivi (`eval`, alias, fonctions, `xargs`, substitutions de commande, configuration git déjà en place).
"""
from __future__ import annotations

import os
import re
from fnmatch import fnmatchcase
from pathlib import Path

from _common import PROTECTED_BRANCHES, current_branch, permission, read_event
from _shell import (PATTERN_MARKS, SHELL_BRANCH, UNKNOWN, bash_commands, collapsed_expansions,
                    powershell_commands)

Place = tuple[Path | None, str | None]  # arguments de `source_branch` : le dossier, la branche fixée
Setting = tuple[str, str | None]  # a command-line configuration: the key, lower-cased, and its value if any
UNREAD_MARKS = (UNKNOWN, "$", "`")  # variable, substitution ou expression laissée dans un mot
BRACES = ("{", "}")  # expansion d'accolades : le shell la développe avant git
# Names of the protected refs a destination pattern may designate (matched case-sensitively, as git does).
PROTECTED_REFS = tuple(ref for branch in PROTECTED_BRANCHES for ref in (branch, f"heads/{branch}", f"refs/heads/{branch}"))
# Configuration keys (lower-cased) that a command-line `-c` or `--config-env` must not set without confirmation:
# always, or only on a push.
CONFIG_ALWAYS = re.compile(r"^(?:alias\.|include\.path$|includeif\.|core\.hookspath$)")
CONFIG_ON_PUSH = re.compile(r"^(?:push|remote|url)\.")
# The key that turns commit signing on or off (lower-cased), and the subcommands whose commits it applies to.
SIGNING_KEY = "commit.gpgsign"
COMMITTING = ("commit", "merge", "rebase", "cherry-pick", "revert", "pull")
# A `commit.gpgsign=<value>` written in the text of a command: a value quoted as a whole, else the characters up to
# the end of the shell word. A leading backslash or backtick is kept, which makes the value unreadable. The value is
# read ahead, so that it never hides a next setting.
EXEC_SIGNING = re.compile(re.escape(SIGNING_KEY) + r"""=(?=(?:"([^"]*)"|'([^']*)'|([\\`]?[^\s"';&|()<>\\`}]*)))""",
                          re.IGNORECASE)
# The boolean values of git: a word, the empty value (false), or an integer (decimal, octal, hexadecimal, scaled).
GIT_FALSE = re.compile(r"(?:false|no|off|\s*[+-]?(?:0x)?0+[kmg]?)?", re.IGNORECASE)
GIT_TRUE = re.compile(r"true|yes|on|\s*[+-]?(?:[1-9]\d*|0+[1-7][0-7]*|0x0*[1-9a-f][0-9a-f]*)[kmg]?", re.IGNORECASE)
# Sections a `git config` renaming must not target without confirmation: their keys include the judged ones.
CONFIG_SECTIONS = ("alias", "include", "includeif", "core", "push", "remote", "url", "commit")
# What `git config` (git 2.51) accepts, by kind: an unknown option asks for confirmation. A long option may be
# abbreviated to any unambiguous prefix and negated by `--no-`; an action is read, written, deleted or renamed.
CONFIG_VALUE_OPTIONS = ("--file", "--blob", "--type", "--default", "--comment", "--value", "--url")
CONFIG_FLAGS = ("--global", "--system", "--local", "--worktree", "--null", "--name-only", "--show-origin",
                "--show-scope", "--show-names", "--bool", "--int", "--bool-or-int", "--bool-or-str", "--path",
                "--expiry-date", "--fixed-value", "--includes", "--all", "--regexp", "--append")
CONFIG_ACTIONS = {
    "--get": "read", "--get-all": "read", "--get-regexp": "read", "--get-urlmatch": "read", "--get-color": "read",
    "--get-colorbool": "read", "--list": "read", "--unset": "delete", "--unset-all": "delete",
    "--remove-section": "delete", "--replace-all": "write", "--add": "write", "--rename-section": "rename",
    "--edit": "edit",
}
CONFIG_SHORT = {"-f": "value", "-t": "value", "-z": "flag", "-l": "read", "-e": "edit"}
CONFIG_SUBCOMMANDS = {"list": "read", "get": "read", "set": "write", "unset": "delete", "remove-section": "delete",
                      "rename-section": "rename", "edit": "edit"}
UNREADABLE_KEY_MARKS = (*UNREAD_MARKS, *BRACES, SHELL_BRANCH, "*", "?", "[")
RELEASE_TAG = re.compile(r"^(?:refs/tags/)?v\d+\.\d+\.\d+")
REDIRECTION = re.compile(r"^(?:\d*|&)(?:>>|>|<<<|<<|<)(.*)$")
GIT_VALUE_OPTIONS = ("-c", "--namespace", "--config-env", "--attr-source")
GIT_SHORT_OPTIONS = ("-C", "-c", "-p", "-P")  # short global options of git
PUSH_VALUE_OPTIONS = ("-o", "--push-option", "--receive-pack", "--exec", "--repo")
NEW_BRANCH_OPTIONS = {"switch": ("-c", "-C", "--create", "--force-create"), "checkout": ("-b", "-B")}
GH_VALUE_OPTIONS = ("-R", "--repo")
# The long options each judged subcommand of git is read for, strongest first: git accepts any unambiguous prefix
# of a long option, so a prefix of one of them stands for it (an ambiguous prefix, which git rejects, too).
NO_HOOK_OPTIONS = ("--no-verify", "--no-gpg-sign")
JUDGED_LONG_OPTIONS = {
    "push": ("--force", "--force-with-lease", "--no-verify", "--delete", "--all", "--mirror", "--branches", "--tags"),
    "commit": NO_HOOK_OPTIONS, "merge": NO_HOOK_OPTIONS, "rebase": NO_HOOK_OPTIONS, "cherry-pick": NO_HOOK_OPTIONS,
    "revert": NO_HOOK_OPTIONS, "pull": NO_HOOK_OPTIONS,
    "tag": ("--delete", "--force"), "reset": ("--hard",), "clean": ("--force",),
}


CONFIRMATIONS: list[str] = []  # reason of the first retained confirmation: a command emits at most one


def confirm(reason: str) -> None:
    """Retain the first confirmation request: a refusal later in the command wins."""
    if not CONFIRMATIONS:
        CONFIRMATIONS.append(reason)


def without_redirections(words: list[str]) -> list[str]:
    """Arguments transmis au programme : ni redirections, ni `&` final, ni commentaire."""
    kept: list[str] = []
    target_expected = False
    for word in words:
        if target_expected:
            target_expected = False
            continue
        if word.startswith("#"):
            break
        redirection = REDIRECTION.match(word)
        if redirection:
            target_expected = not redirection.group(1)
        elif word != "&":
            kept.append(word)
    return kept


def resolve_directory(base: Path | None, target: str, msys: bool) -> Path | None:
    """Le dossier désigné par `target` depuis `base`, ou None quand il ne peut pas être établi."""
    if target == "-" or any(mark in target for mark in (*UNREAD_MARKS, SHELL_BRANCH, "*", "?")):
        return None
    if msys and os.name == "nt":
        target = re.sub(r"^/([A-Za-z])(?=/|$)", r"\1:/", target)  # Git Bash : /n/depot désigne n:/depot
        if target.startswith("/"):  # montage MSYS (/tmp, /usr) inconnu de Windows
            return None
    try:
        path = Path(os.path.expanduser(target))
        if not path.is_absolute():
            if base is None:
                return None
            path = base / path
        path = Path(os.path.normpath(path))
        return path if path.is_dir() else None
    except (OSError, ValueError):
        return None


def changed_directory(base: Path | None, arguments: list[str], msys: bool) -> Path | None:
    targets = [a for a in without_redirections(arguments) if a not in ("-L", "-P", "--")]
    if len(targets) > 1:
        return None
    return resolve_directory(base, targets[0] if targets else "~", msys)


def option_value(words: list[str], index: int, msys: bool) -> tuple[str, int]:
    """La valeur d'option commencée à `index` et l'index qui la suit.

    En Bash, une substitution non citée arrive découpée en plusieurs mots : ils sont repris jusqu'à sa fermeture.
    Une ouverture jamais refermée est du texte cité : la valeur tient en un mot.
    """
    value = words[index] if index < len(words) else ""
    end = index + 1
    while msys and end < len(words) and (value.count("$(") > value.count(")") or value.count("`") % 2):
        value += " " + words[end]
        end += 1
    if value.count("$(") > value.count(")") or value.count("`") % 2:
        return words[index], index + 1
    return value, end


def parse_git(words: list[str], directory: Path | None, msys: bool,
              known_options_only: bool = False) -> tuple[str, list[str], Path | None, list[Setting]]:
    """Subcommand, arguments, effective directory and configuration, global options (`-C`, `-c`…) removed.

    The configuration is that of `-c` (a key without `=` has no value) and `--config-env`, whose value is held by a
    variable and reads `UNKNOWN`. The keys are lower-cased (names are case-insensitive).
    With `known_options_only`, a short option that git does not define ends the options and stands for the
    subcommand: a program held by a variable may be a PowerShell comparison (`$mode -eq 'push'`).
    """
    redirected = False
    settings: list[Setting] = []
    index = 1
    while index < len(words) and words[index].startswith("-"):
        option = words[index]
        if known_options_only and not (option.startswith("--") or option in GIT_SHORT_OPTIONS):
            break
        if option in ("-C", "--git-dir", "--work-tree", *GIT_VALUE_OPTIONS):
            value, index = option_value(words, index + 1, msys)
        elif option.startswith("--config-env="):
            value, index = option.partition("=")[2], index + 1
        else:
            value, index = "", index + 1
        if option == "-C" and value:
            directory = resolve_directory(directory, value, msys)
        if option in ("-c", "--config-env") or option.startswith("--config-env="):
            key, equals, setting = value.partition("=")
            settings.append((key.lower(), UNKNOWN if option != "-c" else setting if equals else None))
        redirected = redirected or option.startswith(("--git-dir", "--work-tree"))
    sub = words[index] if index < len(words) else ""
    return sub, words[index + 1:], None if redirected else directory, settings


def as_git(words: list[str], msys: bool) -> list[str] | None:
    """The words as a `git` command, or None when the command is not judged as one.

    A program held by a variable or a substitution (even one split into words), or written as a Bash pattern
    (`g*t`, `g{i,}t`), whose subcommand is `push` is judged as `git`: the guard cannot read the program, and any
    other subcommand passes.
    """
    if words[0] == "git":
        return words
    pattern = msys and words[0] not in ("[", "[[") and any(mark in words[0] for mark in PATTERN_MARKS)
    if pattern or any(mark in words[0] for mark in UNREAD_MARKS):
        candidate = ["git", *words[option_value(words, 0, msys)[1]:]]
        if parse_git(candidate, None, msys, known_options_only=True)[0] == "push":
            return candidate
    return None


def full_options(sub: str, args: list[str]) -> list[str]:
    """The arguments with each abbreviated long option written as the judged option it is a prefix of."""
    judged = JUDGED_LONG_OPTIONS.get(sub, ())
    found: list[str] = []
    for position, argument in enumerate(args):
        if argument == "--":
            return found + args[position:]
        if argument.startswith("--") and judged:
            name, equals, value = argument.partition("=")
            name = name if name in judged else next((option for option in judged if option.startswith(name)), name)
            argument = name + equals + value
        found.append(argument)
    return found


def positional_arguments(args: list[str]) -> list[str]:
    found: list[str] = []
    value_expected = False
    for argument in args:
        if value_expected:
            value_expected = False
        elif argument.startswith("-"):
            value_expected = argument in PUSH_VALUE_OPTIONS
        else:
            found.append(argument)
    return found


def source_branch(directory: Path | None, known: str | None) -> str:
    """La branche dont dépend le push ; refuse le push quand elle ne peut pas être établie.

    `known` est la branche que la commande elle-même fixe avant le push ("" si elle devient inconnue),
    None quand le dossier fait foi.
    """
    branch = known if known is not None else current_branch(directory) if directory else ""
    if not branch:
        permission("deny", "Push refusé : la branche du dossier où il s'exécute ne peut pas être établie. "
                           "Nommer la branche de destination (`git push origin <branche>`).")
    return branch


def check_destinations_are_read(remote: list[str], refspecs: list[str]) -> None:
    named = [spec.rsplit(":", 1)[-1] for spec in refspecs] or remote  # seule, la variable porte tout
    # Substitution découpée dans le dépôt distant, ou irréductible : les mots et les `:` lus ne sont pas sûrs.
    named += [word for word in remote if word.count("$(") > word.count(")") or word.count("`") % 2]
    named += [spec for spec in refspecs if "$(" in spec or "${" in spec]
    if any(mark in name for name in named for mark in (*UNREAD_MARKS, *BRACES)):
        permission("deny", "Push refusé : sa destination dépend d'une variable, d'une substitution, d'une "
                           "expansion d'accolades ou d'une expression que le garde n'évalue pas. Écrire la branche "
                           "(`git push origin <branche>`) ou `git push origin HEAD`.")


def check_git_push(args: list[str], push: Place, shell: Place) -> None:
    args = without_redirections(args)
    positional = positional_arguments(args)
    # A `+` before a refspec forces it alone; a Bash `$'…'` string keeps its `$` here.
    forced = any(spec.startswith(("+", "$+")) for spec in positional[1:])
    if forced or any(a == "--force" or a.startswith("--force=") or (re.fullmatch(r"-[a-zA-Z]+", a) and "f" in a)
                     for a in args):
        permission("deny", "Push forcé refusé : les branches partagées ne se réécrivent pas. "
                           "Corriger par un nouveau commit, ou demander explicitement à l'utilisateur.")
    if any(a.startswith("--force-with-lease") for a in args):
        confirm("Push avec --force-with-lease : confirmer que la réécriture de l'historique est voulue.")
    if "--no-verify" in args:
        permission("deny", "--no-verify refusé : les hooks et gates ne se contournent pas.")
    if any(a in ("--delete", "-d") for a in args) or any(a.startswith(":") for a in args):
        for a in args:
            target = a.lstrip(":")
            if RELEASE_TAG.match(target):
                permission("deny", "Suppression d'un tag de release refusée : les tags vX.Y.Z sont immuables.")
    refspecs = [collapsed_expansions(spec) for spec in positional[1:]]
    check_destinations_are_read(positional[:1], refspecs)
    if any(a in ("--all", "--mirror", "--branches") for a in args) or ":" in refspecs:
        permission("deny", "Push de toutes les branches refusé : il inclut main. Nommer la branche thématique.")
    for spec in refspecs:
        destination = spec.rsplit(":", 1)[-1]  # une branche ne contient pas de `:`, une source citée le peut
        if any(mark in destination for mark in "*?[") and any(fnmatchcase(ref, destination) for ref in PROTECTED_REFS):
            permission("deny", "Push refusé : sa destination est un motif qui peut désigner main. Nommer la branche "
                               "thématique (`git push origin <branche>`).")
        short = destination.removeprefix("refs/").removeprefix("heads/")
        if short == SHELL_BRANCH:
            short = source_branch(*shell)
        elif destination in ("HEAD", "@"):
            short = source_branch(*push)
        if short in PROTECTED_BRANCHES:
            permission("deny", f"Push direct vers {short} refusé : passer par une branche thématique et une PR "
                               "(ruleset « Protect main »).")
    if not refspecs and "--tags" not in args:
        branch = source_branch(*push)
        if branch in PROTECTED_BRANCHES:
            permission("deny", f"La branche courante est {branch} : pousser depuis une branche thématique "
                               "(docs/, ci/, fix/, feat/, refactor/, build/, sec/, chore/) puis ouvrir une PR.")


def boolean_value(value: str) -> bool | None:
    """The boolean git reads in a configuration value, None when it is not one (or not written: a variable)."""
    return True if GIT_TRUE.fullmatch(value) else False if GIT_FALSE.fullmatch(value) else None


def check_signing_value(value: str) -> None:
    """Refuse a value of `commit.gpgsign` that turns signing off; ask when the guard cannot read it."""
    signed = boolean_value(value)
    if signed is False:
        permission("deny", "Désactiver la signature des commits est refusé, en ligne de commande comme par une "
                           "écriture de configuration (`commit.gpgsign`).")
    if signed is None:
        confirm("Le garde ne peut pas lire la valeur donnée à `commit.gpgsign` : elle peut désactiver la signature "
                "des commits. Confirmer.")


def may_be_signing_key(key: str) -> bool:
    """Whether a key with a part the guard cannot read may designate `commit.gpgsign`."""
    read = re.split("[" + re.escape("".join((*UNREAD_MARKS, *BRACES))) + "]", key, maxsplit=1)
    return len(read) > 1 and SIGNING_KEY.startswith(read[0])


def check_configuration(sub: str, settings: list[Setting]) -> None:
    """Judge a command-line configuration: an alias, what a push sends, the signature of the commits it makes."""
    if any(CONFIG_ALWAYS.match(key) or (sub == "push" and CONFIG_ON_PUSH.match(key)) for key, _ in settings):
        confirm("Une configuration de ligne de commande (`-c`, `--config-env`) définit un alias, une inclusion, un "
                "dossier de hooks ou un réglage de push : elle change ce que git exécute ou envoie. Confirmer.")
    for key, value in settings if sub in COMMITTING else ():
        if key.lstrip("$") == SIGNING_KEY:  # a Bash `$'…'` string keeps its `$` here
            if value is not None:  # without `=`, the key is true
                check_signing_value(value)
        elif may_be_signing_key(key):
            check_signing_value(UNKNOWN)


CONFIG_LONG = {**{option: "value" for option in CONFIG_VALUE_OPTIONS}, **{option: "flag" for option in CONFIG_FLAGS},
               **CONFIG_ACTIONS}


def config_option_kind(name: str) -> str | None:
    """The kind of a long option of `git config` ("value", "flag" or an action), None when it cannot be read.

    An abbreviation stands for the options it is a prefix of when they share one kind; `--no-<option>` negates a
    value option or a flag and takes no value. An unknown or ambiguous option is None: the guard asks.
    """
    if name in CONFIG_LONG:
        return CONFIG_LONG[name]
    kinds = {kind for option, kind in CONFIG_LONG.items() if len(name) > 2 and option.startswith(name)}
    if name.startswith("--no-"):
        negated = config_option_kind("--" + name.removeprefix("--no-"))
        kinds |= {"flag"} if negated in ("value", "flag") else set()
    return kinds.pop() if len(kinds) == 1 else None


def judged_key(key: str) -> bool:
    """Whether writing `key` must be confirmed: a judged key, an unreadable key or a key without a dot."""
    if any(mark in key for mark in UNREADABLE_KEY_MARKS) or "." not in key:
        return True
    key = key.lower()
    return bool(CONFIG_ALWAYS.match(key) or CONFIG_ON_PUSH.match(key))


def judged_section(name: str) -> bool:
    """Whether renaming a section to `name` must be confirmed: a judged section, or an unreadable name."""
    unreadable = any(mark in name for mark in UNREADABLE_KEY_MARKS)
    return unreadable or name.lower().partition(".")[0] in CONFIG_SECTIONS


def config_needs_confirmation(args: list[str]) -> bool:
    """Whether a `git config` command writes or renames to a judged key, or cannot be read.

    A write of `commit.gpgsign` is judged by its value (`check_signing_value`), which may refuse the command.
    Options may stand anywhere among the arguments. The action is an option (`--add`, `--rename-section`…), the
    first argument in the subcommand form (`set`, `get`…), or in the historical form a read for one argument and a
    write of the first one for more. Reads and deletions pass; an editor (`--edit`) may write any key. An option
    whose attached value cannot be read (`--file=$X`) asks for confirmation, without hiding a refusal.
    """
    actions: list[str] = []
    positional: list[str] = []
    unreadable = False
    args = without_redirections(args)
    index = 0
    while index < len(args):
        word = args[index]
        index += 1
        if word == "--":
            positional += args[index:]
            break
        if not word.startswith("-") or word == "-":
            positional.append(word)
            continue
        word, index = option_value(args, index - 1, True)  # an attached substitution may hold spaces
        unreadable = unreadable or any(mark in word for mark in UNREAD_MARKS)
        if word.startswith("--"):
            name, equals, _ = word.partition("=")
            kinds = [config_option_kind(name)]
            value_follows = kinds[0] == "value" and not equals
        else:
            kinds = []
            value_follows = False
            for position, letter in enumerate(word[1:], 1):
                kinds.append(CONFIG_SHORT.get(f"-{letter}"))
                if kinds[-1] == "value":
                    value_follows = position == len(word) - 1  # unless the value is attached (`-f.git/x`)
                    break
        if None in kinds:
            return True
        if value_follows:
            index = option_value(args, index, True)[1]
        actions += [kind for kind in kinds if kind not in ("value", "flag")]
    if not actions and positional[:1] and positional[0] in CONFIG_SUBCOMMANDS:
        actions, positional = [CONFIG_SUBCOMMANDS[positional[0]]], positional[1:]
    if len(set(actions)) > 1:
        return True
    action = actions[0] if actions else "write" if len(positional) > 1 else "read"
    if action == "write" and len(positional) > 1 and positional[0].lower() == SIGNING_KEY:
        check_signing_value(positional[1])
    if unreadable or action == "edit":
        return True
    if action == "write":
        return bool(positional) and judged_key(positional[0])
    if action == "rename":
        return len(positional) > 1 and judged_section(positional[1])
    return False


def remote_push_url(args: list[str]) -> bool:
    """Whether a `git remote` command sets a push URL (`set-url --push`, which writes `remote.<name>.pushurl`).

    A subcommand the guard cannot read, followed by `--push`, is judged the same way.
    """
    args = without_redirections(args)
    position = next((index for index, word in enumerate(args) if not word.startswith("-")), None)
    if position is None:
        return False
    sub = args[position]
    pushes = any(word.startswith("--p") and "--push".startswith(word) for word in args[position + 1:])
    return pushes and (sub == "set-url" or any(mark in sub for mark in UNREADABLE_KEY_MARKS))


# The options of `git tag` (git 2.51) that only read; any other one asks for confirmation. With a list or verification
# mode, a name is a pattern or a tag to verify. The presentation options set no mode: a name after them creates a tag.
TAG_MODES = ("-v", "--verify", "--list", "--contains", "--no-contains", "--merged", "--no-merged", "--points-at")
TAG_SHORT_MODE = re.compile(r"-[li]*(?:l[li]*|n[0-9]{0,9})")  # `-l`, `-n5`, `-iln`; a negative `-n` asks
TAG_VALUED_PRESENTATIONS = ("--sort", "--format")
TAG_PRESENTATIONS = (*TAG_VALUED_PRESENTATIONS, "--column", "--color", "-i", "--ignore-case", "--omit-empty")


def tag_needs_confirmation(args: list[str]) -> bool:
    """Whether a `git tag` command is anything but a read: a name without a list mode, or what the guard cannot read.

    Options are compared as written: an abbreviation asks. A word the guard cannot read asks unless a mode precedes it,
    since it may hold a name or an option that takes the mode as its value.
    """
    # A `#` still there is a quoted name, not a comment: it is read as an unreadable word.
    args = without_redirections([UNKNOWN if word.startswith("#") else word for word in args])
    moded = named = options_ended = False
    index = 0
    while index < len(args):
        word = args[index]
        index += 1
        if options_ended or not word.startswith("-") or word == "-":
            named = True
        elif word == "--":
            options_ended = True
        else:
            name, equals, _ = word.partition("=")
            if name in TAG_MODES or TAG_SHORT_MODE.fullmatch(word):
                moded = True
            elif name not in TAG_PRESENTATIONS:
                return True
            elif name in TAG_VALUED_PRESENTATIONS and not equals:
                word = args[index] if index < len(args) else ""
                index += 1
        if not moded and any(mark in word for mark in UNREADABLE_KEY_MARKS):
            return True
    return named and not moded


def check_git(sub: str, rest: list[str], settings: list[Setting], push: Place, shell: Place) -> None:
    check_configuration(sub, settings)
    rest = full_options(sub, rest)
    if any(mark in sub for mark in (*UNREAD_MARKS, *BRACES)):
        confirm("La sous-commande de git est une variable, une substitution, un splat ou une expansion d'accolades "
                "que le garde ne lit pas. Confirmer.")
    elif sub == "push":
        check_git_push(rest, push, shell)
    elif (sub == "config" and config_needs_confirmation(rest)) or (sub == "remote" and remote_push_url(rest)):
        confirm("Une écriture de configuration git (`git config`, `git remote set-url --push`) définit un alias, une "
                "inclusion, un dossier de hooks ou un réglage de push, renomme une section vers `commit`, ou le garde "
                "ne peut pas la lire : elle change ce que git exécute, envoie ou signe. Confirmer.")
    elif sub in COMMITTING:
        if "--no-verify" in rest or (sub == "commit" and "-n" in rest):
            permission("deny", "--no-verify refusé : les hooks ne se contournent pas.")
        if "--no-gpg-sign" in rest:
            permission("deny", "Désactiver la signature des commits est refusé.")
        # The commands that `git rebase --exec` runs are read as text: a rebase takes no message that could quote it.
        for argument in rest if sub == "rebase" else ():
            for written in EXEC_SIGNING.finditer(argument):
                check_signing_value(written[written.lastindex])
    elif sub == "tag":
        if any(a in ("-d", "-f", "--delete", "--force") for a in rest) and any(RELEASE_TAG.match(a) for a in rest):
            permission("deny", "Suppression ou déplacement d'un tag de release refusé : les tags sont immuables.")
        if tag_needs_confirmation(rest):
            confirm("Cette commande `git tag` crée, déplace ou supprime un tag, ou le garde ne peut pas la lire : un tag "
                    "se fait à la demande du propriétaire. Confirmer.")
    elif sub == "reset" and "--hard" in rest:
        confirm("git reset --hard perd le travail local non commité. Confirmer.")
    elif sub == "clean" and any(re.match(r"^-[a-zA-Z]*f", a) or a == "--force" for a in rest):
        confirm("git clean supprime des fichiers non suivis (dont des audits ou scratchpads locaux). Confirmer.")
    elif sub in ("checkout", "restore") and (rest[-1:] == ["."] or rest[-2:] == ["--", "."]):
        confirm("Restaurer tout l'arbre de travail perd les modifications locales. Confirmer.")


def gh_form(words: list[str]) -> list[str]:
    """`gh`, its command group and its subcommand, then the rest, the options placed before the subcommand removed.

    `gh pr -R x merge 12` reads `gh pr merge 12`: `-R` and `--repo` take a value, any other option stands alone.
    """
    if words[:1] != ["gh"]:
        return words
    kept = ["gh"]
    index = 1
    while index < len(words) and len(kept) < 3:
        word = words[index]
        index += 1
        if not word.startswith("-"):
            kept.append(word)
        elif word in GH_VALUE_OPTIONS:
            index += 1
    return kept + words[index:]


def check_gh(words: list[str]) -> None:
    """`words` in the form of `gh_form`."""
    if len(words) < 3 or words[0] != "gh":
        return
    if words[1] == "pr" and words[2] == "merge" and any(w == "--admin" or w.startswith("--admin=") for w in words):
        permission("deny", "gh pr merge --admin refusé : le ruleset (checks exigés, branche à jour) ne se contourne pas.")
    if words[1] == "release" and words[2] in ("delete", "delete-asset", "edit", "upload"):
        permission("deny", "Les releases sont immuables : ne pas modifier ni supprimer une release publiée.")


def new_branch(words: list[str], sub: str, rest: list[str]) -> str | None:
    """None si la commande garde sa branche, le nom de la branche qu'elle crée, "" si la suite est inconnue."""
    if words[:3] == ["gh", "pr", "checkout"]:
        return ""
    if words[:3] == ["gh", "pr", "merge"]:
        return "" if "--delete-branch" in words or "-d" in words else None
    if sub not in NEW_BRANCH_OPTIONS or "--" in rest[:-1]:  # `checkout -- fichier` ne change pas de branche
        return None
    for option, name in zip(rest, rest[1:]):
        if option in NEW_BRANCH_OPTIONS[sub] and not any(c in name for c in (*UNREAD_MARKS, SHELL_BRANCH)):
            return name
    return ""


def fixed_branch(directory: Path | None, created: str | None, created_in: Path | None) -> str | None:
    """La branche que la commande a fixée pour `directory`, au sens de `source_branch`."""
    return created if created == "" or (directory and directory == created_in) else None


def check_command(command: str, cwd: str, powershell: bool) -> None:
    """Contrôle chaque commande simple en suivant le dossier et la branche dans lesquels elle s'exécutera."""
    directory = Path(cwd) if cwd and os.path.isdir(cwd) else None  # chemin littéral, sans expansion de shell
    redirected = False
    created: str | None = None  # branche fixée par la commande ("" : inconnue)
    created_in: Path | None = None
    at_head = True
    msys = not powershell  # `/n/depot` désigne n:/depot en Git Bash seulement
    commands = powershell_commands(command) if powershell else bash_commands(command)
    for words, separator, grouped, redirects_git, moves, configures_git in commands:
        at_head = at_head and not grouped
        redirected = redirected or redirects_git
        if configures_git:
            confirm("Une variable d'environnement de configuration git (`GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, "
                    "`GIT_CONFIG_GLOBAL`, `GIT_CONFIG_SYSTEM`) est affectée ou exportée : elle peut définir un alias, "
                    "une inclusion, un dossier de hooks ou un réglage de push. Confirmer.")
        if words[:1] in (["cd"], ["pushd"], ["popd"]):
            followed = at_head and words[0] == "cd" and separator in ("&&", ";", "\n", "")
            directory = changed_directory(directory, words[1:], msys) if followed else None
        elif words and not words[0].startswith("#"):
            at_head = False
            sub, rest, target = "", [], directory
            git_words = as_git(words, msys)
            if git_words:
                # A wrapper option that changes the directory leaves this command's directory unknown (its own only).
                sub, rest, target, settings = parse_git(git_words, None if moves else directory, msys)
                target = None if redirected else target
                shell = None if redirected else directory
                check_git(sub, rest, settings, (target, fixed_branch(target, created, created_in)),
                          (shell, fixed_branch(shell, created, created_in)))
            words = gh_form(words)
            check_gh(words)
            branch = new_branch(words, sub, rest)
            if branch is not None:
                created, created_in = ("" if created == "" else branch), target
        if created and separator != "&&":  # sans `&&`, la suite s'exécute même si la création a échoué
            created = ""


def main() -> None:
    event = read_event()
    command = (event.get("tool_input") or {}).get("command") or ""
    try:
        check_command(command, event.get("cwd") or "", event.get("tool_name") == "PowerShell")
    except Exception:  # a refusal ends the process (SystemExit) and is not caught here
        if not CONFIRMATIONS:
            raise  # an internal error lets the action through
    if CONFIRMATIONS:
        permission("ask", CONFIRMATIONS[0])


if __name__ == "__main__":
    main()
