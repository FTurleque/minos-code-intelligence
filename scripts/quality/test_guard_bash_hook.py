#!/usr/bin/env python3
"""Auto-test du garde `.claude/hooks/guard_bash.py` (outils Bash et PowerShell, branche du dossier d'exécution).

Le garde est lancé comme le fait Claude Code : événement JSON sur l'entrée standard, `CLAUDE_PROJECT_DIR`
désignant le dossier principal. Les dépôts sont temporaires : un dossier principal et un arbre de travail sous
`.claude/worktrees/`, l'un sur `main` et l'autre sur une branche thématique, dans les deux sens.
"""
from __future__ import annotations

import contextlib
import importlib.util
import io
import json
import os
import random
import shlex
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

HOOK = Path(__file__).resolve().parents[2] / ".claude" / "hooks" / "guard_bash.py"

# A case to confirm placed before or after a refused case: the refusal wins whatever the order.
REFUSAL_AFTER_CONFIRMATION = (
    "git push --force-with-lease origin main", "git reset --hard && git push origin main",
    "git clean -fd; git push origin main", "git push --force-with-lease --no-verify origin fix/theme",
    "git push origin main && git reset --hard",
)
CONFIRMATION_ONLY = ("git push --force-with-lease origin fix/theme", "git reset --hard")
# Spellings of the program that name the same file as `git` or `gh`.
PROGRAM_SPELLINGS = ("/usr/bin/git push origin main", "GIT push origin main", "git.exe push origin main",
                     "./git push origin main", "/usr/bin/gh pr merge 12 --admin", "GH.exe pr merge 12 --admin")
# Wrappers listed by the guard, with their options, placed before `git`.
WRAPPERS = ("exec", "nohup", "nice -n 5", "nice --adjustment=5", "setsid", "stdbuf -oL", "stdbuf -o L", "winpty",
            "env -i", "env -u X", "env --unset X", "env X=1", "sudo -u root", "sudo --user root", "sudo -Eu root",
            "sudo --user=root", "command -p", "time -p", "timeout -s KILL 60", "timeout --signal KILL 60", "timeout 60",
            "/usr/bin/env", "ENV", "env.exe", "rtk proxy", "env -i nohup nice -n 1", "exec -a nom")
# Command-line configuration that asks for confirmation (the keys are compared whatever their case).
CONFIGURATION_TO_CONFIRM = (
    "git -c include.path=x push", "git -c url.a.pushInsteadOf=b push", "git -c core.hooksPath=x commit -m x",
    "git -c alias.p=push p origin main", "git --config-env=alias.p=V p origin main",
    "git --config-env alias.p=V p origin main", "git -c push.default=matching push",
    "git -c remote.origin.mirror=true push origin", "git -c ALIAS.p=push p", "git -c Core.HooksPath=x status",
    "git -c includeIf.gitdir:x.path=y status", "git -c includeif.gitdir:x.path=y status",
)
# Configuration that does not redirect git: a push-only key outside a push, or a harmless key.
CONFIGURATION_WITHOUT_EFFECT = (
    "git -c core.quotepath=false push origin fix/theme", "git -c push.default=current status",
    "git -c remote.origin.url=x fetch", "git -c url.a.insteadOf=b ls-remote", "git -c user.name=x status",
)
# Writes by `git config` that ask for confirmation, whatever their form and file: a judged key (compared whatever
# its case), a section renamed to a judged one, an unreadable key; `git remote set-url --push` too.
CONFIGURATION_WRITES_TO_CONFIRM = (
    "git config alias.p push && git p origin main", "git config set alias.p push", "git config --global alias.p push",
    "git config --file .git/config alias.p push", "git config --fil .git/config alias.p push",
    "git config --type bool alias.p push", "git -C . config core.hooksPath x",
    "git config --add remote.origin.push refs/heads/x:refs/heads/main", "git config --rename-section x alias",
    "git config alias.$K push", "git remote set-url --push origin u",
    "git config core.hooksPath /tmp/h", "git config remote.origin.push refs/heads/feat/x:refs/heads/main && git push",
    "git config ALIAS.P push", "git config -f .git/config alias.p push", "git config -f.git/config alias.p push",
    "git config --type=bool alias.p push", "git config --replace-all push.default matching",
    "git config set --append url.a.pushInsteadOf b", "git config --worktree includeIf.onbranch:x.path y",
    "git config --local include.path x", "git config rename-section x remote.evil", "git config --edit",
    "git config -e", "git remote set-url --add --push origin u", "git config --no-includes alias.p push",
)
# Writes the guard cannot read: a key without a dot (an option value read as the key), an unknown option, two
# contradictory actions. The last ones carry a key that passes alone: only the option can ask for confirmation.
CONFIGURATION_UNREADABLE_WRITES = (
    "git config bool x", "git config --option-inconnue x alias.p push", "git config -X alias.p push",
    "git config --frobnicate user.name x", "git config -X user.name x", "git config --get --add user.name x",
    "git config --file=$F user.name x", "git config --file $(dirname a.txt)/c alias.p push",
)
# Configuration that turns commit signing off: written by `git config`, then set by `-c` on a command that commits.
SIGNING_TURNED_OFF = (
    "git config commit.gpgsign false && git commit -m x", "git config commit.gpgsign false",
    "git config set commit.gpgsign no", "git config --add commit.gpgsign off",
    "git config --replace-all commit.gpgsign 0", "git config --global commit.gpgsign false",
    "git config --local COMMIT.GpgSign FALSE", "git config --system commit.gpgsign Off",
    "git config --worktree commit.gpgsign NO", "git config -f .git/config commit.gpgsign false",
    "git config --file=.git/config commit.gpgsign 0x0", "git config commit.gpgsign ''", 'git config commit.gpgsign ""',
    "git config --type=bool commit.gpgsign 00", "git config --type bool --add commit.gpgsign 0k",
    "git config commit.gpgsign false --global", "git config set --all --global commit.gpgsign false",
    "git -C . config commit.gpgsign false", "git config -- commit.gpgsign false",
    "git config alias.p push && git config commit.gpgsign false", "git config commit.gpgsign false; git config alias.p push",
    "git -c commit.gpgsign=false commit -m x", "git -c Commit.GpgSign=No commit -m x", "git -c commit.gpgsign= commit -m x",
    "git -c commit.gpgsign=0 merge topic", "git -c commit.gpgsign=off rebase x", "git -c commit.gpgsign=FALSE cherry-pick x",
    "git -c commit.gpgsign=00 revert x", "git -c commit.gpgsign=no pull", "git -c user.name=x -c commit.gpgsign=no commit",
    "git -c alias.p=push -c commit.gpgsign=no commit -m x", "git -c 'commit.gpgsign=false' commit -m x",
    "git -c commit.gpgsign=$V -c commit.gpgsign=no commit -m x", "git -c $'commit.gpgsign=false' commit -m x",
    "git rebase -x 'git -c commit.gpgsign=false commit --amend' x",
    "git rebase --exec='git -c Commit.gpgsign=false commit --amend' x",
    "git config --file=$HOME/.gitconfig commit.gpgsign false", "git config -f$HOME/.gitconfig commit.gpgsign false",
    "git config --file $(dirname a.txt)/c commit.gpgsign false", "git config --file=$(dirname a.txt)/c commit.gpgsign false",
    # Every false value of git, in the text of a command that `git rebase --exec` runs.
    "git rebase -x 'git -c commit.gpgsign=0 commit --amend' x", "git rebase -x 'git -c commit.gpgSign=no commit --amend' x",
    "git rebase --exec 'git -c commit.gpgsign=off commit --amend' x",
    "git rebase --exec='git -c COMMIT.GPGSIGN=No commit --amend' x", "git rebase -x 'git -c commit.gpgsign= commit' x",
    "git rebase -x 'git -c commit.gpgsign=\"\" commit --amend' x",
    "git rebase -x \"git -c commit.gpgsign='' commit --amend\" x",
    "git rebase -x \"git -c 'commit.gpgsign=0' commit --amend\" x",
    "git rebase -x 'git -c commit.gpgsign=\"no\" commit --amend' x",
    "git rebase -x 'git -c commit.gpgsign=0x0;git commit --amend' x",
    "git rebase -x 'git -c commit.gpgsign=1 commit' -x 'git -c commit.gpgsign=00 commit' x",
    "git rebase -x 'git -c commit.gpgsign=$V commit' -x 'git -c commit.gpgsign=0k commit' x",
    "git rebase -x 'echo commit.gpgsign=commit.gpgsign=false' x",  # a value does not hide the next setting
    # A closing brace and a backslash end a value.
    "git rebase -x 'git -c commit.gpgsign=0} x' x", "git rebase -x 'git -c commit.gpgsign=0\\;x' x",
)
# The value or the key cannot be read, or git rejects the value; a section renamed to `commit` may carry the value.
SIGNING_UNREADABLE = (
    "git config commit.gpgsign $V", 'git config --global commit.gpgsign "$V"', "git config set commit.gpgsign $(echo false)",
    "git config commit.gpgsign abc", "git config commit.gpgsign 08", "git config commit.gpgsign -0",
    "git config --rename-section x commit", "git config rename-section x Commit", "git -c commit.gpgsign=$V commit -m x",
    "git -c commit.gpgsign=abc commit -m x", "git -c commit.$K=false commit -m x", 'git -c "$REGLAGE" commit -m x',
    "git --config-env=commit.gpgsign=V commit -m x", "git --config-env Commit.gpgsign=V pull",
    "git --config-env=commit.gpgsign=ON commit -m x",  # `ON` is the name of a variable, not a value
    "git rebase -x 'git -c commit.gpgsign=$V commit --amend' x", "git rebase -x 'git -c commit.gpgsign=abc commit' x",
    "git rebase -x 'git -c commit.gpgsign=\\false commit' x",
)
# Signing turned on, read or left to the configuration in place; `-c` on a command that does not commit; plain text.
SIGNING_KEPT = (
    "git config commit.gpgsign true", "git config set commit.gpgsign 1", "git config --global COMMIT.gpgsign Yes",
    "git config --add commit.gpgsign on", "git config --get commit.gpgsign", "git config get commit.gpgsign",
    "git config commit.gpgsign", "git config --unset commit.gpgsign", "git config unset commit.gpgsign",
    "git config --get commit.gpgsign false", "git config commit.template false", "git config --rename-section commit x",
    "git -c commit.gpgsign=true commit -m x", "git -c commit.gpgsign commit -m x", "git -c commit.gpgsign=false status",
    "git -c commit.verbose=false commit -m x", "git -c user.name=$N commit -m x", "git -c remote.$R.url=x pull",
    "git commit -m 'refuser commit.gpgsign=false'", "git config tag.gpgsign false",
    "git rebase -x 'git -c commit.gpgsign=true commit --amend' x", "git rebase -x 'git -c commit.gpgsign=1 commit' x",
    "git rebase -x 'git -c commit.gpgsign commit --amend' x",
    "git rebase -x 'git -c commit.gpgsign=\"yes\" commit --amend' x",
    "git rebase -x 'git config --get commit.gpgsign' x", "git commit -m 'refuser commit.gpgsign=0'",
    "git rebase -x \"git -c commit.gpgsign='yes' commit\" x",
)
# Values given to git and to the guard: both read the same boolean, a value that git rejects is unreadable.
BOOLEAN_VALUES = (
    "false", "FALSE", "no", "No", "off", "0", "", "00", "0x0", "0X0", "-0", "+0", "0k", "0M", " 0", "true", "True", "yes",
    "on", "1", "2", "-1", "+3", "1k", "010", "0x1", "0xfF", "10", "f", "n", "t", "y", "08", "0x", "0 ", "false ", " false",
    "abc", "falsey", "0.0", "0kk", "--0", "nofalse", "1 ",
)
# Reads, deletions and writes of the other keys pass.
CONFIGURATION_WRITES_WITHOUT_EFFECT = (
    "git config user.name x", "git config --get alias.p", "git config get alias.p", "git config --get-regexp alias",
    "git config -l", "git config --unset alias.p", "git config --list --show-origin", "git config list",
    "git config --unset-all remote.origin.push", "git config --remove-section alias", "git config unset alias.p",
    "git config --global user.email x", "git config --type bool core.filemode false", "git config get --all alias.p",
    "git config --rename-section alias x", "git config alias.p", "git config --file .git/config core.autocrlf false",
    "git remote -v",
)
# Git configuration passed by the environment: assigned or exported, in Bash then in PowerShell.
ENVIRONMENT_CONFIGURATION_BASH = (
    "GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main",
    "env GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main",
    "export GIT_CONFIG_GLOBAL=x; git status", "GIT_CONFIG_COUNT=1; export GIT_CONFIG_COUNT",
    "declare -x GIT_CONFIG_COUNT=1", "GIT_CONFIG_PARAMETERS=\"'alias.p'='push'\" git p origin main",
    "GIT_CONFIG_SYSTEM=x git status", "env -S 'GIT_CONFIG_COUNT=1 git status'", "typeset -x GIT_CONFIG_GLOBAL=x",
    "export -n X GIT_CONFIG_PARAMETERS", "git_config_count=1 git p origin main",
)
ENVIRONMENT_CONFIGURATION_POWERSHELL = (
    "$env:GIT_CONFIG_COUNT=1; $env:GIT_CONFIG_KEY_0='alias.p'; $env:GIT_CONFIG_VALUE_0='push'; git p origin main",
    "Set-Item env:GIT_CONFIG_COUNT 1", "${env:GIT_CONFIG_PARAMETERS} = \"'alias.p'='push'\"",
    "Set-Item -Path Env:\\GIT_CONFIG_GLOBAL -Value x", "$Env:git_config_system = 'x'",
    "New-Item env:GIT_CONFIG_COUNT -Value 1",
    "New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1", "New-Item -Path Env:\\ -Name GIT_CONFIG_PARAMETERS -Value x",
    "New-Item -Path Env:/ -Name GIT_CONFIG_SYSTEM -Value x", "ni -Value 1 -N GIT_CONFIG_COUNT Env:\\",
    "New-Item Env:/ -Name:GIT_CONFIG_GLOBAL -Value x", "new-item -value x -name: git_config_global -path: env:",
    "ni -Na GIT_CONFIG_COUNT -Pa:Env: -Value 1", "New-Item -Nam 'GIT_CONFIG_COUNT' -ItemType String -Pat \"Env:\"",
    "New-Item -Path Env:. -Name GIT_CONFIG_COUNT -Value 1", "mkdir -Path Env: -Name GIT_CONFIG_SYSTEM -Value x",
    "md Env: -Name GIT_CONFIG_COUNT -Value 1", "mkdir Env:GIT_CONFIG_COUNT -Value 1",
    "if ($true) { New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1 }", "Set-Item Env:/GIT_CONFIG_COUNT 1",
    "Set-Item -Path:env:GIT_CONFIG_COUNT -Value 1", "Set-Content -N env:GIT_CONFIG_GLOBAL x",
)
# Other variables pass: they do not configure git.
ENVIRONMENT_WITHOUT_CONFIGURATION_BASH = ("GIT_CONFIG_NOSYSTEM=1 git status", "GIT_TRACE=1 git status",
                                          "export GIT_PAGER=cat; git log", "GIT_CONFIG_KEY_0=alias.p git status")
ENVIRONMENT_WITHOUT_CONFIGURATION_POWERSHELL = ("$env:GIT_CONFIG_NOSYSTEM = 1; git status",
                                                "$env:GIT_PAGER = 'cat'; git log", "Set-Item env:GIT_TRACE 1",
                                                "New-Item -Path Env: -Name FOO -Value 1",
                                                "New-Item -Path Env: -Name FOO -Value GIT_CONFIG_COUNT",
                                                "New-Item -Path . -Name GIT_CONFIG_COUNT", "ni GIT_CONFIG_COUNT",
                                                "ni Env: -Name GIT_CONFIG_NOSYSTEM -Value 1",
                                                "ni Env: -Name GIT_CONFIG_COUNTER -Value 1",
                                                "New-Item -Path Env:SOUS -Name GIT_CONFIG_COUNT",
                                                "mkdir -Path build -Name GIT_CONFIG_GLOBAL")
# Wrapper options that change the directory of the command that carries them.
DIRECTORY_CHANGES = ("env -C ailleurs", "env --chdir ailleurs", "env --chdir=ailleurs", "sudo -D ailleurs",
                     "env --chd ailleurs", "env --ch=ailleurs", "sudo --chd ailleurs", "sudo --chdir=ailleurs",
                     "sudo -R /", "sudo --chroot /", "sudo --chr=/")
CONTINUATION = "\\\n"  # a backslash, then a line break: Bash joins the two lines
CONTINUATION_CRLF = "\\\r\n"
# Options of `gh` placed before its subcommand, and the forms of `--admin`.
GH_REFUSED = (
    "gh pr -R x merge 12 --admin", "gh pr --repo x merge 12 --admin", "gh pr --repo=x merge 12 --admin",
    "gh pr merge 12 --admin=true", "gh pr merge 12 --admin=false", "gh pr merge 12 -R x --admin",
    "gh -R x pr merge 12 --admin", "gh --repo x pr merge 12 --admin", "gh pr -Rx merge 12 --admin",
    "gh release -R x delete v1.3.0", "gh release --repo x edit v1.3.0", "gh release --repo=x upload v1.3.0 f.zip",
    "gh release -R x delete-asset v1.3.0 f.zip", "GH.exe pr -R x merge 12 --admin",
)
GH_ACCEPTED = (
    "gh pr -R x merge 12", "gh pr merge 12 -R x --squash", "gh pr merge 12 --auto", "gh release -R x view v1.3.0",
    "gh pr --repo x list", "gh -R x pr list", "gh release list", "gh pr merge 12 --body --admin-note",
)
# Long options of git abbreviated to a prefix that git accepts as the option (or rejects as ambiguous).
GIT_ABBREVIATIONS_REFUSED = (
    "git push --mirro origin", "git push --al origin", "git push --branche origin", "git push --no-veri origin fix/theme",
    "git push --force-w origin main", "git push --forc origin fix/theme", "git push --dele origin v1.3.0",
    "git commit --no-verif -m x", "git commit --no-gpg-s -m x", "git merge --no-ver topic", "git pull --no-verif",
    "git tag --dele v1.0.0", "git tag --forc v1.0.0", "git push --force-with-lease origin main",
)
GIT_ABBREVIATIONS_ASKED = (
    "git push --force-w origin fix/theme", "git push --force-with origin fix/theme", "git reset --har",
    "git clean --forc", "git push --force-w=fix/theme:abc origin fix/theme",
)
GIT_ABBREVIATIONS_ACCEPTED = (
    "git push --dry origin fix/theme", "git push --set-upstream origin fix/theme", "git push --atomic origin fix/theme",
    "git push --follow-tags origin fix/theme", "git push --force-if-includes origin fix/theme",
    "git push --verbose origin fix/theme", "git commit --amen -m x", "git commit --no-edit", "git commit --signoff -m x",
    "git tag --list", "git reset --soft HEAD~1", "git clean --dry-run",
)
# `git tag` commands that create, move or delete a tag: light, annotated or signed, short, long or grouped options.
TAG_WRITES = (
    "git tag jalon", "git tag v1.0.0", "git tag jalon HEAD~1", "git tag -a jalon -m x", "git tag -am x jalon",
    "git tag --annotate v1.0.0-rc -m x", "git tag -s jalon -m x", "git tag -sm x jalon", "git tag --sign jalon",
    "git tag -u cle jalon", "git tag --local-user=cle jalon", "git tag -m x jalon", "git tag --message=x jalon",
    "git tag -F notes.txt jalon", "git tag -- jalon", "git tag -- -l", "git tag '#jalon'", "git -C . tag jalon",
    "git --no-pager tag -a jalon -m x", "git -c user.name=x tag jalon", "git tag jalon > sortie.txt",
    "git status && git tag jalon", "/usr/bin/git tag jalon", "git tag -f jalon", "git tag -fa jalon -m x",
    "git tag --force jalon HEAD~1", "git tag -d jalon", "git tag --delete jalon", "git tag -d jalon autre",
)
# Presentation options: a read alone, but a name placed after them is a tag to create.
TAG_PRESENTATIONS = (
    "git tag --sort=-creatordate", "git tag --sort -creatordate", "git tag --format='%(refname)'",
    "git tag --format '%(refname)'", "git tag --column", "git tag --column=always", "git tag --color",
    "git tag --color=never", "git tag -i", "git tag --ignore-case", "git tag --omit-empty",
    "git tag --sort refname --format '%(refname)' -i",
)
# A name hidden behind the value of an option: the value is not the option it looks like.
TAG_HIDDEN_NAMES = ("git tag --sort -l jalon", "git tag --format --list jalon", "git tag --sort --contains jalon")
# What the guard cannot read: a word outside a list mode, an unknown, abbreviated or malformed option.
TAG_UNREADABLE = (
    "git tag $NOM", 'git tag "$NOM"', "git tag $(echo jalon)", "git tag {jalon,autre}", "git tag --sort $CLE",
    "git tag --sort=$CLE", "git tag --sort *", "git tag $OPTION -l jalon", "git tag --inconnue", "git tag -l --inconnue",
    "git tag --lis", "git tag --form=x", "git tag -X", "git tag -lX", "git tag -n-1 jalon", "git tag -nl", "git tag -l -d x",
)
TAG_READS = (
    "git tag", "git tag -l", "git tag -l 'v1.*'", "git tag --list", "git tag --list 'v1.*' jalon", "git tag -n",
    "git tag -n5 jalon", "git tag -ln jalon", "git tag -il jalon", "git tag -in3 jalon", "git tag --contains",
    "git tag --contains HEAD jalon", "git tag --contains=HEAD", "git tag --no-contains HEAD", "git tag --merged main",
    "git tag --no-merged main", "git tag --points-at HEAD", "git tag -v v1.0.0", "git tag --verify v1.0.0",
    "git tag --sort=-creatordate -l jalon", "git tag jalon -l", "git tag -l -- jalon", "git tag -l $MOTIF",
    'git tag --contains "$COMMIT"', "git tag --points-at $(git rev-parse HEAD)", "git tag | head -5",
    "git tag -l 'v*' | sort", "git tag > sortie.txt", "git tag -l 2>&1", "git tag 2>/dev/null", "git -C . tag -l",
    "/usr/bin/git tag --list", "git tag # liste",
)
TAG_REFUSED = (
    "git tag -d v1.0.0", "git tag -f v1.0.0", "git tag --delete v1.0.0", "git tag --force v1.0.0 HEAD~1",
    "git tag jalon && git tag -d v1.0.0",
)
# Options of wrappers that take a value (or a whole command), and abbreviations of their long names.
WRAPPER_OPTIONS_REFUSED = (
    "env -S 'git push origin main'", "env --split-string 'git push origin main'",
    "env --split-string='git push origin main'", "env --split-s 'git push origin main'",
    "env -i -S 'git push origin main'", "env -S 'env -u X git push origin main'",
    "env -S '-i git push origin main'", "env -S 'git push origin' main",
    "env -P /usr/bin git push origin main", "env -a x git push origin main", "env --argv0 x git push origin main",
    "env --argv0=x git push origin main", "env --unse X git push origin main", "env --chd ailleurs git push origin main",
    "sudo -T 5 git push origin main", "sudo -r role git push origin main", "sudo -R / git push origin main",
    "sudo -C 3 git push origin main", "sudo -t type git push origin main", "sudo -U root git push origin main",
    "sudo -a bsd git push origin main", "sudo -c class git push origin main",
    "sudo --command-timeout 5 git push origin main", "sudo --close-from 3 git push origin main",
    "sudo --close-from=3 git push origin main", "sudo --role r git push origin main",
    "sudo --other-user root git push origin main", "sudo --use root git push origin main",
    "sudo --chd ailleurs git push origin main", "sudo --type t git push origin main",
    "/usr/bin/time -f %e git push origin main", "time -o out git push origin main",
    "time --format x git push origin main", "time --outp out git push origin main",
    "sudo -T 5 env -a x git push origin main",
)
WRAPPER_OPTIONS_ACCEPTED = (
    "env -S 'echo git push origin main'", "env -S 'git push origin fix/theme'", "env --split-string='git push origin fix/theme'",
    "env -a x ls", "env -P /usr/bin ls git push origin main", "sudo -T 5 git push origin fix/theme",
    "sudo -r role echo git push origin main", "sudo -R / make test", "sudo -C 3 ls", "time -f %e echo git push origin main",
    "time -o out make test", "env -S 'ls -l' git push origin main",
)

# Pushes that rewrite the remote branch without `--force`: a `+` before a refspec forces it.
FORCED_REFSPECS = (
    "git push origin +fix/theme", "git push origin '+fix/theme'", 'git push origin "+fix/theme"',
    "git push origin +refs/heads/fix/theme", "git push origin +HEAD", "git push -u origin +fix/theme",
    "git push origin $'+fix/local:fix/theme'", "git push origin +fix/local:fix/theme",
    "git push origin '+HEAD:refs/heads/fix/theme'", "git push origin +:fix/theme",
    "git push origin fix/autre +fix/theme", "git push origin -- +fix/theme", "git push -o ci.skip origin +fix/theme",
    "git push --force-with-lease origin +fix/theme", "git push origin +fix/theme --dry-run",
    "git push origin '+refs/heads/fix/*:refs/heads/fix/*'", "git push origin +main", "git push origin +v1.3.0",
    "git -C . push origin +fix/theme", "git status; git push origin +fix/theme",
)
# A `+` that forces nothing: inside a name, in the value of an option, in another command.
UNFORCED_REFSPECS = (
    "git push origin fix/theme", "git push origin fix/local:fix/theme", "git push origin HEAD:refs/heads/fix/theme",
    "git push origin fix/a+b", "git push origin fix/local:fix/a+b", "git push -o +x origin fix/theme",
    "git push --push-option +x origin fix/theme", "git fetch origin +fix/theme:fix/theme",
)


# The tests of both shells that carry the cases of the requirements on program spelling, wrappers, destinations,
# variables and configuration: replayed with CRLF line endings.
NEW_CASE_TESTS = (
    "test_a_refusal_wins_over_a_confirmation", "test_a_program_is_recognised_whatever_its_spelling",
    "test_wrappers_and_their_options_do_not_hide_the_program",
    "test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable",
    "test_a_destination_with_braces_is_refused", "test_a_pattern_that_covers_main_is_refused",
    "test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes",
    "test_an_unreadable_subcommand_of_git_asks_for_confirmation",
    "test_a_command_line_configuration_that_redirects_git_asks_for_confirmation",
    "test_the_options_of_gh_do_not_hide_the_subcommand", "test_an_abbreviated_option_of_git_is_the_option",
    "test_the_options_of_a_wrapper_do_not_hide_the_program",
    "test_a_configuration_write_that_redirects_git_asks_for_confirmation",
    "test_a_configuration_passed_by_the_environment_asks_for_confirmation",
    "test_a_configuration_that_turns_commit_signing_off_is_refused",
    "test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push",
    "test_a_tag_command_that_is_not_a_read_asks_for_confirmation",
)


def load_guard():
    """The `guard_bash` module loaded afresh: its retained confirmation is per-process state."""
    if str(HOOK.parent) not in sys.path:
        sys.path.insert(0, str(HOOK.parent))
    spec = importlib.util.spec_from_file_location("guard_bash_under_test", HOOK)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def environment(**extra: str) -> dict:
    """Environnement sans configuration Git du poste ni redirection de dépôt héritée."""
    clean = {name: value for name, value in os.environ.items() if not name.startswith("GIT_")}
    clean.update(GIT_CONFIG_GLOBAL=os.devnull, GIT_CONFIG_NOSYSTEM="1", PYTHONUTF8="1", **extra)
    return clean


def run_git(directory: Path, *arguments: str) -> None:
    subprocess.run(["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid",
                    "-c", "commit.gpgsign=false", *arguments],
                   cwd=directory, env=environment(), check=True, capture_output=True)


def quoted(path: Path) -> str:
    return shlex.quote(path.as_posix())


class Layout:
    """Un dossier principal sur `root_branch` et un arbre de travail sur `tree_branch`."""

    def __init__(self, base: Path, root_branch: str, tree_branch: str) -> None:
        self.root = base / "depot"
        self.root.mkdir(parents=True)
        run_git(self.root, "init", "-b", "main")
        run_git(self.root, "commit", "--allow-empty", "-m", "init")
        if root_branch != "main":
            run_git(self.root, "switch", "-c", root_branch)
        self.tree = self.root / ".claude" / "worktrees" / "wt"
        if tree_branch == "main":
            run_git(self.root, "worktree", "add", str(self.tree), "main")
        else:
            run_git(self.root, "worktree", "add", "-b", tree_branch, str(self.tree))


class GuardCase(unittest.TestCase):
    tool = "Bash"
    root_branch = "main"
    tree_branch = "fix/theme"

    @classmethod
    def setUpClass(cls) -> None:
        cls.temporary = tempfile.TemporaryDirectory()
        base = Path(cls.temporary.name).resolve()
        cls.layout = Layout(base, cls.root_branch, cls.tree_branch)
        cls.plain = base / "hors-depot"
        cls.plain.mkdir()

    @classmethod
    def tearDownClass(cls) -> None:
        cls.temporary.cleanup()

    crlf = False  # when set, every command is sent with CRLF line endings (comment line, `; ` as a line break)

    def decision(self, command: str, cwd: Path | None) -> str:
        """`deny`, `ask`, ou `passe` quand le garde ne dit rien."""
        return self.judgement(command, cwd)[0]

    def judgement(self, command: str, cwd: Path | None) -> tuple[str, str]:
        """La décision (`passe` quand le garde ne dit rien) et son message."""
        if self.crlf:
            command = "# envoi\r\n" + command.replace("; ", "\r\n") + "\r\n"
        event = {"tool_name": self.tool, "tool_input": {"command": command}}
        if cwd is not None:
            event["cwd"] = str(cwd)
        done = subprocess.run(
            [sys.executable, str(HOOK)], input=json.dumps(event), capture_output=True, text=True, encoding="utf-8",
            env=environment(CLAUDE_PROJECT_DIR=str(self.layout.root)), cwd=self.layout.root, check=False)
        self.assertEqual(0, done.returncode, done.stderr)
        if not done.stdout.strip():
            return "passe", ""
        output = json.loads(done.stdout)["hookSpecificOutput"]
        return output["permissionDecision"], output["permissionDecisionReason"]

    def refused(self, command: str, cwd: Path | None) -> None:
        with self.subTest(command=command):
            self.assertEqual("deny", self.decision(command, cwd))

    def accepted(self, command: str, cwd: Path | None) -> None:
        with self.subTest(command=command):
            self.assertEqual("passe", self.decision(command, cwd))

    def asked(self, command: str, cwd: Path | None) -> None:
        with self.subTest(command=command):
            self.assertEqual("ask", self.decision(command, cwd))

    def replay_with_crlf(self) -> None:
        """Replay the cases of the guard's later requirements with CRLF line endings: same decisions."""
        self.crlf = True
        try:
            for name in NEW_CASE_TESTS:
                getattr(self, name)()
        finally:
            self.crlf = False


class OptionCases:
    """Cases of both shells on options: those of `gh`, abbreviated long options of git, options of wrappers."""

    def test_the_options_of_gh_do_not_hide_the_subcommand(self) -> None:
        tree = self.layout.tree
        for command in GH_REFUSED:
            self.refused(command, tree)
            self.refused("& " + command if self.tool == "PowerShell" else "sudo " + command, tree)
        for command in GH_ACCEPTED:
            self.accepted(command, tree)

    def test_an_abbreviated_option_of_git_is_the_option(self) -> None:
        tree = self.layout.tree
        for command in GIT_ABBREVIATIONS_REFUSED:
            self.refused(command, tree)
        for command in GIT_ABBREVIATIONS_ASKED:
            self.asked(command, tree)
        for command in GIT_ABBREVIATIONS_ACCEPTED:
            self.accepted(command, tree)

    def test_the_options_of_a_wrapper_do_not_hide_the_program(self) -> None:
        tree = self.layout.tree
        for command in WRAPPER_OPTIONS_REFUSED:
            self.refused(command, tree)
        for command in WRAPPER_OPTIONS_ACCEPTED:
            self.accepted(command, tree)

    def test_a_configuration_that_turns_commit_signing_off_is_refused(self) -> None:
        tree = self.layout.tree
        for command in SIGNING_TURNED_OFF:
            self.refused(command, tree)
        for command in SIGNING_UNREADABLE:
            self.asked(command, tree)
        for command in SIGNING_KEPT:
            self.accepted(command, tree)

    def test_a_refspec_that_forces_the_push_is_refused_as_a_forced_push(self) -> None:
        tree = self.layout.tree
        forced = self.judgement("git push --force origin fix/theme", tree)
        self.assertEqual("deny", forced[0])
        for command in FORCED_REFSPECS:
            with self.subTest(command=command):
                self.assertEqual(forced, self.judgement(command, tree))
        for command in UNFORCED_REFSPECS:
            self.accepted(command, tree)

    def test_a_tag_command_that_is_not_a_read_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in (*TAG_WRITES, *TAG_HIDDEN_NAMES, *TAG_UNREADABLE):
            self.asked(command, tree)
        for command in TAG_PRESENTATIONS:
            self.accepted(command, tree)
            self.asked(command + " jalon", tree)
        for command in TAG_READS:
            self.accepted(command, tree)
        for command in TAG_REFUSED:
            self.refused(command, tree)


class MainFolderOnMainTest(GuardCase):
    """Dossier principal sur `main`, arbre de travail sur une branche thématique."""

    def test_push_from_the_thematic_tree_is_accepted(self) -> None:
        tree = self.layout.tree
        for command in ("git push", "git push -u origin", "git push -u origin HEAD", "git push 2>&1 | tail -5",
                        "git push origin 2>&1", "rtk git push"):
            self.accepted(command, tree)

    def test_push_from_the_main_folder_is_refused(self) -> None:
        root = self.layout.root
        for command in ("git push", "git push origin", "git push -u origin HEAD", "git push origin @",
                        "git push origin 2>&1", "git push origin > journal.txt", "git push origin # envoi",
                        "git push -o ci.skip origin", "git push --follow-tags", "(git push)"):
            self.refused(command, root)

    def test_named_thematic_branch_and_tags_stay_accepted_from_main(self) -> None:
        self.accepted("git push origin fix/theme", self.layout.root)
        self.accepted("git push --tags", self.layout.root)

    def test_push_towards_main_is_refused_from_the_thematic_tree(self) -> None:
        for command in ("git push origin main", "git push origin HEAD:main", "git push origin HEAD:refs/heads/main",
                        "git push --all origin", "git push --mirror", "git push origin :", "(git push origin main)",
                        f"git -C {quoted(self.layout.root)} push origin main"):
            self.refused(command, self.layout.tree)

    def test_git_dash_c_designates_the_directory(self) -> None:
        self.accepted(f"git -C {quoted(self.layout.tree)} push", self.layout.root)
        self.accepted("git -C .claude/worktrees/wt push", self.layout.root)
        self.refused(f"git -C {quoted(self.layout.root)} push", self.layout.tree)
        self.refused("git -C ../../.. push", self.layout.tree)
        self.refused("git -c core.quotepath=false -C ../../.. push", self.layout.tree)

    def test_leading_cd_designates_the_directory(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.accepted(f"cd {quoted(tree)} && git push", root)
        self.accepted("cd .claude/worktrees/wt && git status && git push", root)
        self.accepted(f"(cd {quoted(tree)} && git push)", root)
        self.accepted(f"# envoi\ncd {quoted(tree)}\ngit push", root)
        self.refused(f"cd {quoted(root)} && git push", tree)
        self.refused(f"cd {quoted(root)}; git push", tree)
        self.refused(f"(cd {quoted(root)} && git push)", tree)

    @unittest.skipUnless(os.name == "nt", "chemins MSYS de Git Bash")
    def test_git_bash_drive_paths_are_understood(self) -> None:
        posix = self.layout.tree.as_posix()
        msys = f"/{posix[0].lower()}{posix[2:]}"
        self.accepted(f"cd {shlex.quote(msys)} && git push", self.layout.root)

    def test_unreadable_branch_is_refused(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.refused("git push", self.plain)
        self.refused("git push", None)
        self.refused("git push origin HEAD", self.plain)
        self.refused("git -C absent push", tree)
        self.refused("cd absent; git push", tree)
        self.refused('cd "$AILLEURS" && git push', tree)
        self.refused("cd - && git push", tree)
        self.refused("git --git-dir=autre/.git push", tree)
        self.refused("GIT_DIR=autre/.git git push", tree)
        self.refused(f"cd {quoted(tree)} | git push", root)
        self.refused(f"cd {quoted(tree)} || git push", root)
        self.refused(f"true && cd {quoted(tree)} && git push", root)
        self.refused(f"(cd {quoted(tree)} && git status) && git push", root)
        self.refused(f"pushd {quoted(root)} && git push", tree)

    def test_branch_change_inside_the_command_is_refused(self) -> None:
        self.refused("git switch main && git push", self.layout.tree)
        self.refused("git checkout main; git push origin HEAD", self.layout.tree)
        self.refused("gh pr checkout 12 && git push", self.layout.tree)
        self.accepted("git checkout -- fichier.txt && git push", self.layout.tree)

    def test_global_options_do_not_hide_the_subcommand(self) -> None:
        self.refused("git -c commit.gpgsign=false commit -m x", self.layout.tree)
        self.refused("git --no-pager push origin main", self.layout.tree)


class CommandShapeTest(OptionCases, GuardCase):
    """Formes de commande : groupes, commentaires, messages cités, heredocs, branche créée en route."""

    def test_directory_of_a_group_or_a_comment_is_not_followed(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.refused("(\ncd .claude/worktrees/wt\ngit status\n)\ngit push", root)
        self.refused("# aller; cd .claude/worktrees/wt\ngit push", root)
        self.refused("cd .claude/worktrees/wt & git push", root)
        self.refused(f"if [ -d {quoted(root)} ]; then cd {quoted(root)}; fi; git push", tree)
        self.accepted('(cd .claude/worktrees/wt && git commit -m "fix(x): y" && git push)', root)

    def test_quoted_text_and_message_heredocs_are_not_commands(self) -> None:
        for command in ('git commit -m "fix: a && cd b" && git push',
                        'git commit -m "docs: voir; git checkout la branche" && git push',
                        'git commit -m "refuser GIT_DIR= et GIT_WORK_TREE=" && git push',
                        "git commit -m \"$(cat <<'EOF'\ncd ailleurs\ngit checkout main\ngit push origin main\n"
                        "l'arbre dit \"non\"\nEOF\n)\" && git push",
                        "git commit -F - <<'EOF' && git push\nl'arbre\nEOF"):
            self.accepted(command, self.layout.tree)

    def test_heredoc_that_may_be_executed_is_still_read(self) -> None:
        self.refused("cat <<'EOF' | bash\ngit push origin main\nEOF", self.layout.tree)
        self.refused("python - <<EOF\nl'a\nEOF\ngit push origin main\necho \"l'b\"", self.layout.tree)

    def test_branch_created_in_the_command_is_followed_along_and_chains(self) -> None:
        tree = self.layout.tree
        self.accepted("git switch -c fix/neuve && git push -u origin HEAD", tree)
        self.accepted("git checkout -b fix/neuve && git commit -m x && git push", tree)
        self.refused("git switch -C main && git push", tree)
        self.refused("git switch -c fix/neuve; git push", tree)
        self.refused("git switch -c fix/neuve && git status; git push", tree)
        self.refused("git checkout main -- && git push", tree)
        self.refused("gh pr merge 12 --merge --delete-branch && git push", tree)

    def test_other_writings_of_a_push_of_main_are_refused(self) -> None:
        root = self.layout.root
        for command in ("git push -u origin $(git branch --show-current)",
                        'git push -u origin "$(git rev-parse --abbrev-ref HEAD)"', "git push>push.log 2>&1",
                        "git push origin main>push.log", "timeout 60 git push", "git push origin heads/main",
                        "if git push; then echo fait; fi"):
            self.refused(command, root)
        self.accepted("git push -u origin $(git branch --show-current)", self.layout.tree)

    def test_unresolved_destination_is_refused(self) -> None:
        for command in ("b=main; git push origin $b", "git push origin ${b}", 'git push origin "$b"',
                        "git push origin +$b", "git push origin HEAD:$b", 'git push origin "HEAD:refs/heads/$b"',
                        "git push origin ${b:-main}", 'git push origin "${a:-${b}:main}"', "git push origin $'main'",
                        "git push origin fix/$nom", "git push origin $(cat branche.txt)",
                        'git push origin "$(cat a:branche.txt)"', "git push origin `cat branche.txt`",
                        "git push origin $(git -C ailleurs branch --show-current)", "git push $distant",
                        "git push origin --delete $b", 'for b in a; do git push origin "$b"; done',
                        "git push $(cat cible.txt)", "git push $(cat cible.txt) 2>&1",
                        "git push $(git config remote.pushDefault) fix/theme",
                        "git push origin \"$(git log -1 --grep='fix(x): y'):main\"",
                        "git push origin \"$(git rev-parse ':/fix (a): b'):refs/heads/main\"",
                        "git push `git remote | head -1` main", "git push `git remote | head -1`",
                        "git push origin \"$(git log -1 --format=%h --grep='1) fix: x'):main\"",
                        "git push origin \"$(git rev-parse ':/1) a: b'):refs/heads/main\"",
                        'git push origin "${a:-{x}:y}:fix/theme"'):
            self.refused(command, self.layout.tree)

    def test_substitution_in_a_global_option_does_not_hide_the_push(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        for command in ("git -C $(git rev-parse --show-toplevel) push origin main",
                        "git -C `git rev-parse --show-toplevel` push origin HEAD:main",
                        "git -c user.name=$(printf %s moi) push origin main",
                        "git -C $(git -C $(pwd) rev-parse --show-toplevel) push origin main",
                        "git -C $(git rev-parse --show-toplevel) push --force origin fix/theme"):
            self.refused(command, tree)
        self.refused("git -C $(git rev-parse --show-toplevel) push", root)
        self.accepted("git -C $(git rev-parse --show-toplevel) push origin fix/theme", root)
        self.refused("git -c core.hint='$(' push origin main", tree)  # texte cité jamais refermé

    def test_current_branch_substitution_is_read_as_head(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        for command in ('git push -u origin "$(git branch --show-current)"',
                        "git push -u origin $( git rev-parse --abbrev-ref HEAD ) 2>&1 | tail -5",
                        "git push -u origin `git branch --show-current`",
                        "(git push -u origin $(git branch --show-current))",
                        "git push origin HEAD:refs/heads/$(git branch --show-current)"):
            self.accepted(command, tree)
            self.refused(command, root)
        self.refused("git push origin refs/heads/$(git branch --show-current)", root)
        self.refused("git checkout -B $(git branch --show-current) && git push", root)
        self.refused('git switch -C "$(git rev-parse --abbrev-ref HEAD)" && git push', root)
        self.refused("export GIT_DIR=autre/.git; git push origin $(git branch --show-current)", tree)
        self.accepted('git push origin "backup/$(git branch --show-current)"', root)  # composée : jamais `main`

    def test_current_branch_substitution_is_the_branch_of_the_shell_directory(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        push = "git -C .claude/worktrees/wt push origin "
        for destination in ("$(git branch --show-current)", '"$(git rev-parse --abbrev-ref HEAD)"',
                            "HEAD:$(git branch --show-current)", "HEAD:refs/heads/$(git branch --show-current)"):
            self.refused(push + destination, root)
        self.accepted(f'git -C {quoted(root)} push origin "$(git branch --show-current)"', tree)
        self.accepted('cd .claude/worktrees/wt && git push origin "$(git branch --show-current)"', root)
        self.refused(f'git -C {quoted(tree)} push origin "$(git branch --show-current)"', self.plain)
        self.refused("git -C .claude/worktrees/wt switch -c fix/neuve && git push origin "
                     "$(git branch --show-current)", root)
        self.accepted("git switch -c fix/neuve && git push -u origin $(git branch --show-current)", tree)

    def test_variable_outside_the_destination_stays_accepted(self) -> None:
        for command in ("git push $distant fix/theme", 'git push origin "$sha:refs/heads/fix/theme"',
                        'git push "$(git config remote.pushDefault)" fix/theme',
                        'git push origin "${sha:-HEAD}:fix/theme"', 'git push -o "$option" origin fix/theme',
                        'git push origin "$(git rev-parse $(date)):fix/theme"',
                        'git push origin fix/theme > "$journal" 2>&1', "git push origin fix/theme; echo $?"):
            self.accepted(command, self.layout.tree)

    def test_a_line_continuation_joins_the_words_it_cuts(self) -> None:
        tree = self.layout.tree
        for command in (f"git push origin ma{CONTINUATION}in", f"git pu{CONTINUATION}sh origin main",
                        f"gi{CONTINUATION}t push origin main", f"git push origin ma{CONTINUATION_CRLF}in",
                        f"git push origin {CONTINUATION}main", f"git push --mirro{CONTINUATION}r origin",
                        f"echo a\\\\\ngit push origin main", f"echo ok {CONTINUATION}&& git push origin main"):
            self.refused(command, tree)
        for command in (f"git push origin fix/th{CONTINUATION}eme", f"git push {CONTINUATION} origin fix/theme",
                        "echo a\\\\\ngit status", f"echo 'ma{CONTINUATION}in'; git push origin fix/theme"):
            self.accepted(command, tree)

    def test_a_program_written_as_a_pattern_is_judged_as_git_when_it_pushes(self) -> None:
        tree = self.layout.tree
        for command in ("g{i,}t push origin main", "{git,x} push origin main", "/usr/bin/gi? push origin main",
                        "/usr/bin/g*t push origin main", "/usr/bin/[g]it push origin main",
                        "{git,x} -C . push origin main", "/usr/bin/g*t push --force origin fix/theme"):
            self.refused(command, tree)
        self.refused("/usr/bin/g*t push", self.layout.root)
        self.accepted("/usr/bin/g*t push origin fix/theme", tree)
        for command in ("/usr/bin/g*t status", "g{i,}t log", "ls *.txt", "[ -f x ] && git push origin fix/theme",
                        "[ push = x ]", "[[ -n $x ]] && git status", "./scripts/*.sh status", "/usr/bin/g?t -C . log"):
            self.accepted(command, tree)

    def test_a_program_is_recognised_whatever_its_spelling(self) -> None:
        tree = self.layout.tree
        for command in PROGRAM_SPELLINGS:
            self.refused(command, tree)
        self.refused(r"'C:\Program Files\Git\cmd\git.exe' push origin main", tree)
        self.refused(r'"C:\Program Files\Git\cmd\git.exe" push origin main', tree)
        self.refused("/usr/bin/git -C . push origin main", tree)
        self.accepted("/usr/bin/git push origin fix/theme", tree)
        self.accepted("GIT.exe push origin fix/theme", tree)
        self.accepted("/usr/bin/gh pr list", tree)

    def test_wrappers_and_their_options_do_not_hide_the_program(self) -> None:
        tree = self.layout.tree
        for wrapper in WRAPPERS:
            self.refused(f"{wrapper} git push origin main", tree)
            self.refused(f"{wrapper} /usr/bin/git push origin main", tree)
            self.refused(f"{wrapper} gh pr merge 12 --admin", tree)
            self.accepted(f"{wrapper} git push origin fix/theme", tree)
        self.refused("sudo -u git git push origin main", tree)
        self.accepted("sudo -u git ls -la", tree)
        self.accepted("env -u git echo git push origin main", tree)

    def test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable(self) -> None:
        tree, root = self.layout.tree, self.layout.root
        for wrapper in DIRECTORY_CHANGES:
            self.refused(f"{wrapper} git push", tree)
            self.accepted(f"{wrapper} git push origin fix/theme", tree)
            self.accepted(f"{wrapper} make test && git push", tree)
        self.accepted("env -C ailleurs make test && git push", tree)
        self.refused("env -C ailleurs make test && git push", root)

    def test_a_refusal_wins_over_a_confirmation(self) -> None:
        for command in REFUSAL_AFTER_CONFIRMATION:
            self.refused(command, self.layout.tree)
        for command in CONFIRMATION_ONLY:
            self.asked(command, self.layout.tree)

    def test_a_destination_with_braces_is_refused(self) -> None:
        tree = self.layout.tree
        for command in ("git push origin {main,x}", "git push origin refs/heads/ma{in,}", "git push {origin,main}",
                        "git push origin @{-1}", "git push origin +{main,x}", "git push origin HEAD:ma{in,}"):
            self.refused(command, tree)
        self.accepted('git push origin "HEAD@{0}:refs/heads/fix/theme"', tree)
        self.accepted('git push origin "@{u}:fix/theme"', tree)

    def test_a_pattern_that_covers_main_is_refused(self) -> None:
        tree = self.layout.tree
        for command in ('git push origin "refs/heads/*:refs/heads/*"', 'git push origin "refs/*"', "git push origin mai?",
                        'git push origin "+refs/heads/*:refs/heads/*"', "git push origin 'heads/[m]ain'",
                        'git push origin "*"', 'git push origin "HEAD:refs/heads/ma*"'):
            self.refused(command, tree)
        for command in ('git push origin "refs/tags/*:refs/tags/*"', 'git push origin "refs/heads/fix/*:refs/heads/fix/*"',
                        'git push origin "refs/heads/Main*:refs/heads/Main*"', "git push origin 'fix/th?me'"):
            self.accepted(command, tree)

    def test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes(self) -> None:
        tree = self.layout.tree
        for command in ("G=git; $G push origin main", '"$G" -C . push origin main', "$G --no-pager push origin main",
                        "$G -c a=b push origin main", "$(which git) push origin main", "`which git` push origin main",
                        "$G push --force origin fix/theme", "${GIT} push origin HEAD:main", '"$(which git)" push origin main'):
            self.refused(command, tree)
        self.refused("$G push", self.layout.root)
        self.accepted("$G push origin fix/theme", tree)
        self.accepted("$(which git) push origin fix/theme", tree)
        for command in ('"$MVN" -q test', "$PYTHON run.py push", "$(which python) run.py push", "$G status", "$G -C . log",
                        "$mode -eq push"):
            self.accepted(command, tree)

    def test_an_unreadable_subcommand_of_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in ("S=push; git $S origin main", "git {push,origin,main}", 'git "$S" origin main',
                        "git -C . $S origin main", "git $(echo push) origin fix/theme", "git `echo push` origin fix/theme"):
            self.asked(command, tree)

    def test_a_command_line_configuration_that_redirects_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in CONFIGURATION_TO_CONFIRM:
            self.asked(command, tree)
        for command in CONFIGURATION_WITHOUT_EFFECT:
            self.accepted(command, tree)
        self.refused("git -c include.path=x push origin main", tree)
        self.refused("git -c push.default=matching push --no-verify", tree)

    def test_a_configuration_write_that_redirects_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in (*CONFIGURATION_WRITES_TO_CONFIRM, *CONFIGURATION_UNREADABLE_WRITES):
            self.asked(command, tree)
        for command in CONFIGURATION_WRITES_WITHOUT_EFFECT:
            self.accepted(command, tree)
        self.refused("git config alias.p push && git push --force origin feat/x", tree)

    def test_a_configuration_passed_by_the_environment_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in ENVIRONMENT_CONFIGURATION_BASH:
            self.asked(command, tree)
        for command in ENVIRONMENT_WITHOUT_CONFIGURATION_BASH:
            self.accepted(command, tree)
        self.refused("GIT_CONFIG_COUNT=1 git push --force origin feat/x", tree)

    def test_the_new_cases_keep_their_decision_with_crlf_line_endings(self) -> None:
        self.replay_with_crlf()


class DeferredConfirmationTest(unittest.TestCase):
    """The guard retains the first confirmation until the whole command is judged (`main` called directly)."""

    def run_main(self, command: str, failing: bool) -> str:
        guard = load_guard()

        def check_gh(words: list[str]) -> None:
            if failing and words[1:2] == ["status"]:
                raise RuntimeError("simulated internal error")

        event = {"tool_name": "Bash", "tool_input": {"command": command}}
        out = io.StringIO()
        with mock.patch.object(guard, "check_gh", check_gh), mock.patch.object(guard, "read_event", lambda: event):
            with contextlib.redirect_stdout(out), self.assertRaises(SystemExit):
                guard.main()
        return json.loads(out.getvalue())["hookSpecificOutput"]["permissionDecision"] if out.getvalue() else "passe"

    def test_an_internal_error_after_a_retained_confirmation_emits_it(self) -> None:
        self.assertEqual("ask", self.run_main("git reset --hard && git status", failing=True))

    def test_an_internal_error_without_confirmation_is_not_hidden(self) -> None:
        guard = load_guard()
        event = {"tool_name": "Bash", "tool_input": {"command": "git status"}}

        def failing(words: list[str]) -> None:
            raise RuntimeError("simulated internal error")

        with mock.patch.object(guard, "check_gh", failing), mock.patch.object(guard, "read_event", lambda: event):
            with self.assertRaises(RuntimeError):
                guard.main()


class BooleanReadingTest(unittest.TestCase):
    """The guard reads a boolean value of the configuration as the installed git does."""

    def test_the_guard_and_git_read_the_same_boolean(self) -> None:
        guard = load_guard()
        expected = {"true": True, "false": False}
        with tempfile.TemporaryDirectory() as directory:
            for value in BOOLEAN_VALUES:
                done = subprocess.run(
                    ["git", "-c", f"commit.gpgsign={value}", "config", "--type=bool", "commit.gpgsign"], cwd=directory,
                    env=environment(), capture_output=True, text=True, encoding="utf-8", check=False)
                with self.subTest(value=value):
                    self.assertEqual(expected.get(done.stdout.strip()), guard.boolean_value(value))

    def test_the_text_run_by_rebase_reads_a_value_like_the_command_line(self) -> None:
        guard = load_guard()

        def decision(command: str) -> str:
            guard.CONFIRMATIONS.clear()
            out = io.StringIO()
            with contextlib.suppress(SystemExit), contextlib.redirect_stdout(out):
                guard.check_command(command, tempfile.gettempdir(), False)
            if out.getvalue():
                return "deny"
            return "ask" if guard.CONFIRMATIONS else "passe"

        for value in BOOLEAN_VALUES:
            with self.subTest(value=value):
                self.assertEqual(decision(f"git -c 'commit.gpgsign={value}' commit -m x"),
                                 decision(f"git rebase -x 'git -c commit.gpgsign=\"{value}\" commit' x"))


class DetachedHeadTest(GuardCase):
    def test_detached_head_is_refused(self) -> None:
        run_git(self.layout.tree, "switch", "--detach")
        self.refused("git push", self.layout.tree)


class MainFolderOnThematicBranchTest(GuardCase):
    """Sens inverse : dossier principal sur une branche thématique, arbre de travail sur `main`."""

    root_branch = "fix/dossier-principal"
    tree_branch = "main"

    def test_push_from_a_tree_on_main_is_refused(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.refused("git push", tree)
        self.refused("git push origin HEAD", tree)
        self.refused(f"git -C {quoted(tree)} push", root)
        self.refused(f"cd {quoted(tree)} && git push", root)

    def test_push_from_the_thematic_main_folder_is_accepted(self) -> None:
        self.accepted("git push", self.layout.root)
        self.accepted(f"git -C {quoted(self.layout.root)} push", self.layout.tree)


def literal(path: Path) -> str:
    """Le chemin en chaîne PowerShell littérale, avec les séparateurs du système."""
    return "'" + str(path).replace("'", "''") + "'"


class PowerShellMainFolderOnMainTest(OptionCases, GuardCase):
    """Outil PowerShell : dossier principal sur `main`, arbre de travail sur une branche thématique."""

    tool = "PowerShell"

    def test_pushes_of_the_thematic_tree_are_accepted(self) -> None:
        for command in ("git push", "git push -u origin HEAD", "git push 2>&1 | Select-Object -Last 5",
                        "git push *> journal.txt", "git push 2>$null", "& git push", "rtk git push",
                        "git push -u origin $(git branch --show-current)", "git status; if ($?) { git push }",
                        "git push $distant fix/theme"):
            self.accepted(command, self.layout.tree)

    def test_git_dash_c_reads_a_native_path(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.accepted(f"git -C {literal(tree)} push", root)
        if " " not in str(tree):
            self.accepted(f"git -C {tree} push", root)  # `\` est un caractère ordinaire
        self.accepted("git -C .claude/worktrees/wt push", root)
        self.refused(f"git -C {literal(root)} push", tree)

    def test_leading_location_change_designates_the_directory(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        for command in (f"Set-Location {literal(tree)}; git push", f"Push-Location {literal(tree)}\ngit push",
                        f"cd {literal(tree)} && git push", f"sl -LiteralPath {literal(tree)}; git push",
                        f"SET-LOCATION -Path {literal(tree)}; git status; git push",
                        f"$ErrorActionPreference = 'Stop'\nchdir {literal(tree)}\ngit push",
                        f"$ErrorActionPreference='Stop'; $n=3; $env:X =\"y\"; cd {literal(tree)}; git push",
                        f"# envoi\npushd {literal(tree)}; git push"):
            self.accepted(command, root)
        for command in (f"Set-Location {literal(root)}; git push", f"cd {literal(root)} && git push",
                        f"Push-Location -Path {literal(root)}; git push", f"chdir {literal(root)}\ngit push"):
            self.refused(command, tree)

    def test_unfollowed_location_is_refused(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        for command in ("Set-Location $env:AILLEURS; git push", "Set-Location absent; git push", "Pop-Location; git push",
                        "Set-Location; git push", "Set-Location -; git push", "cd..; git push", "N:; git push",
                        "$env:GIT_DIR = 'autre'; git push", "$env:GIT_WORK_TREE='autre'; git push",
                        "Set-Item env:GIT_DIR autre; git push", "git --git-dir=autre/.git push",
                        "New-Item -Path Env: -Name GIT_DIR -Value autre; git push"):
            self.refused(command, tree)
        for command in (f"if ($true) {{ Set-Location {literal(tree)} }}; git push",
                        f"Get-Date; Set-Location {literal(tree)}; git push",
                        f"$a = Get-Date; Set-Location {literal(tree)}; git push",
                        f"Set-Location {literal(tree)} | git push", f"Set-Location {literal(tree)} || git push"):
            self.refused(command, root)

    def test_pushes_towards_main_are_refused_in_every_shape(self) -> None:
        for command in ("git push origin main", "& git push origin main", "GIT push origin main",
                        "git.exe push origin main", "& 'C:\\Program Files\\Git\\cmd\\git.exe' push origin main",
                        ". git push origin main", "if ($?) { git push origin main }",
                        "if ($a) { 'x' } else { git push origin main }", "try { git push origin main } finally { }",
                        "1..2 | ForEach-Object { git push origin main }", "$r = git push origin main",
                        "$r=git push origin main", "$a, $b = git push origin main",
                        "[string]$r += git push origin main", "[void](git push origin main)", "$(git push origin main)",
                        'Write-Host "envoi : $(git push origin main)"', '@"\n$(git push origin main)\n"@',
                        "git status\ngit push origin main", "git push `\n  origin main", "git push origin ma`in",
                        "git push origin main>journal.txt", "git push origin main 2>$null",
                        "git push origin \u2018main\u2019", "git --% push origin main",
                        'Write-Host "C:\\"; git push origin main', "git push origin main; Write-Host 'ouvert",
                        "Start-Job { git push origin main } &",
                        "foreach ($l in git push origin main) { $l }",
                        "if ($?) { git status } git push origin main"):
            self.refused(command, self.layout.tree)

    def test_unresolved_destination_is_refused(self) -> None:
        for command in ("$b='main'; git push origin $b", "$b = 'fix/x'\ngit push origin ${b}",
                        'git push origin "$b"', 'git push origin "HEAD:$b"', "git push origin $env:BRANCHE",
                        "git push origin ($b)", "git push origin $($b.Trim())", "$a = 'origin','main'; git push $a",
                        "git push @a", "git push origin @a", "1 | ForEach-Object { git push origin $_ }",
                        "git push origin \"$(Get-Content branche.txt)\""):
            self.refused(command, self.layout.tree)

    def test_qualified_current_branch_is_read_as_head(self) -> None:
        command = "git push origin refs/heads/$(git branch --show-current)"
        self.refused(command, self.layout.root)
        self.accepted(command, self.layout.tree)

    def test_current_branch_substitution_is_the_branch_of_the_shell_directory(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        for destination in ("$(git branch --show-current)", '"HEAD:$(git rev-parse --abbrev-ref HEAD)"',
                            "(git branch --show-current)"):
            self.refused("git -C .claude/worktrees/wt push origin " + destination, root)
        self.accepted(f"git -C {literal(root)} push origin $(git branch --show-current)", tree)

    def test_quoted_text_comments_and_here_strings_are_data(self) -> None:
        for command in ("git commit -m 'docs: a; git push origin main'; git push",
                        "git commit -m @'\ncd ailleurs\ngit push origin main\nl'arbre \"x\"\n'@\ngit push",
                        'git commit -m @"\ngit push origin main\n"@; git push',
                        "# git push origin main\ngit push", "<# git push origin main\n#> git push",
                        "git commit -m 'l''arbre; git push origin main'; git push",
                        'git commit -m "dire `"non`"; git push origin main"; git push',
                        'git commit -m "`$(git push origin main)"; git push',
                        "git commit -m '$(git push origin main)'; git push", "git push origin ma\\in"):
            self.accepted(command, self.layout.tree)
        self.refused("@'\ngit push origin main\n'@ | Invoke-Expression", self.layout.tree)

    def test_other_rules_apply(self) -> None:
        tree = self.layout.tree
        for command in ("git push --force", "git push -f origin fix/theme", "git push --no-verify",
                        "$null = git commit --no-verify -m x", "gh pr merge 12 --admin",
                        "if ($?) { gh release delete v1.0.0 }", "git tag -d v1.0.0",
                        "git -c commit.gpgsign=false commit -m x"):
            self.refused(command, tree)
        for command in ("git reset --hard", "git status; if ($?) { git clean -fd }", "git restore ."):
            with self.subTest(command=command):
                self.assertEqual("ask", self.decision(command, tree))

    def test_a_program_is_recognised_whatever_its_spelling(self) -> None:
        tree = self.layout.tree
        for command in PROGRAM_SPELLINGS:
            self.refused(command, tree)
            self.refused("& " + command, tree)
        self.refused("& 'C:\\Program Files\\Git\\cmd\\git.exe' push origin main", tree)
        self.refused("& 'C:\\Program Files\\Git\\cmd\\GIT.EXE' -C . push origin main", tree)
        self.refused("C:\\Git\\cmd\\git.exe push origin main", tree)
        self.accepted("/usr/bin/git push origin fix/theme", tree)
        self.accepted("GIT.exe push origin fix/theme", tree)
        self.accepted("/usr/bin/gh pr list", tree)

    def test_wrappers_and_their_options_do_not_hide_the_program(self) -> None:
        tree = self.layout.tree
        for wrapper in WRAPPERS:
            self.refused(f"{wrapper} git push origin main", tree)
            self.refused(f"& {wrapper} git push origin main", tree)
            self.refused(f"{wrapper} git.exe push origin main", tree)
            self.refused(f"{wrapper} gh pr merge 12 --admin", tree)
            self.accepted(f"{wrapper} git push origin fix/theme", tree)
        self.refused("sudo -u git git push origin main", tree)
        self.accepted("sudo -u git ls -la", tree)

    def test_a_wrapper_that_changes_directory_makes_the_directory_of_its_command_unreadable(self) -> None:
        tree, root = self.layout.tree, self.layout.root
        for wrapper in DIRECTORY_CHANGES:
            self.refused(f"{wrapper} git push", tree)
            self.accepted(f"{wrapper} git push origin fix/theme", tree)
            self.accepted(f"{wrapper} make test; git push", tree)
        self.accepted("env -C ailleurs make test && git push", tree)
        self.refused("env -C ailleurs make test && git push", root)

    def test_a_refusal_wins_over_a_confirmation(self) -> None:
        for command in REFUSAL_AFTER_CONFIRMATION:
            self.refused(command, self.layout.tree)
        for command in CONFIRMATION_ONLY:
            self.asked(command, self.layout.tree)

    def test_a_destination_with_braces_is_refused(self) -> None:
        tree = self.layout.tree
        for command in ("git push origin {main,x}", "git push origin refs/heads/ma{in,}", "git push {origin,main}",
                        "git push origin @{-1}", "git push origin +{main,x}", "git push origin HEAD:ma{in,}"):
            self.refused(command, tree)
        self.accepted('git push origin "HEAD@{0}:refs/heads/fix/theme"', tree)
        self.accepted("git push origin '@{u}:fix/theme'", tree)

    def test_a_pattern_that_covers_main_is_refused(self) -> None:
        tree = self.layout.tree
        for command in ('git push origin "refs/heads/*:refs/heads/*"', 'git push origin "refs/*"', "git push origin mai?",
                        "git push origin '+refs/heads/*:refs/heads/*'", "git push origin 'heads/[m]ain'",
                        'git push origin "*"', 'git push origin "HEAD:refs/heads/ma*"'):
            self.refused(command, tree)
        for command in ('git push origin "refs/tags/*:refs/tags/*"', 'git push origin "refs/heads/fix/*:refs/heads/fix/*"',
                        'git push origin "refs/heads/Main*:refs/heads/Main*"', "git push origin 'fix/th?me'"):
            self.accepted(command, tree)

    def test_a_program_held_by_a_variable_is_judged_as_git_when_it_pushes(self) -> None:
        tree = self.layout.tree
        for command in ("$G = 'git'; & $G push origin main", '& "$G" -C . push origin main',
                        "& $G --no-pager push origin main", "& $G -c a=b push origin main",
                        "& $(which git) push origin main", "& (Get-Command git) push origin main",
                        "& $G push --force origin fix/theme", '& "$($G)" push origin main', "& ${env:GIT} push origin main",
                        "& $G.Source push origin main"):
            self.refused(command, tree)
        self.refused("& $G push", self.layout.root)
        self.accepted("& $G push origin fix/theme", tree)
        self.accepted("& (Get-Command git) push origin fix/theme", tree)
        for command in ('& "$MVN" -q test', "& $PYTHON run.py push", "& $G status", "& $G -C . log"):
            self.accepted(command, tree)

    def test_an_unreadable_subcommand_of_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in ("$S = 'push'; git $S origin main", "git {push,origin,main}", 'git "$S" origin main',
                        "git -C . $S origin main", "git $(Get-Date) origin fix/theme", "$a = 'push'; git @a"):
            self.asked(command, tree)

    def test_a_command_line_configuration_that_redirects_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in CONFIGURATION_TO_CONFIRM:
            self.asked(command, tree)
        for command in CONFIGURATION_WITHOUT_EFFECT:
            self.accepted(command, tree)
        self.refused("git -c include.path=x push origin main", tree)
        self.refused("git -c push.default=matching push --no-verify", tree)

    def test_a_configuration_write_that_redirects_git_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in (*CONFIGURATION_WRITES_TO_CONFIRM, *CONFIGURATION_UNREADABLE_WRITES):
            self.asked(command, tree)
        for command in CONFIGURATION_WRITES_WITHOUT_EFFECT:
            self.accepted(command, tree)
        self.refused("git config alias.p push && git push --force origin feat/x", tree)

    def test_a_configuration_passed_by_the_environment_asks_for_confirmation(self) -> None:
        tree = self.layout.tree
        for command in ENVIRONMENT_CONFIGURATION_POWERSHELL:
            self.asked(command, tree)
        for command in ENVIRONMENT_WITHOUT_CONFIGURATION_POWERSHELL:
            self.accepted(command, tree)
        self.refused("$env:GIT_CONFIG_COUNT=1; git push --force origin feat/x", tree)
        self.refused("New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1; git push --force origin feat/x", tree)

    def test_the_new_cases_keep_their_decision_with_crlf_line_endings(self) -> None:
        self.replay_with_crlf()

    def test_crlf_line_endings_are_read_like_lf(self) -> None:
        tree = self.layout.tree
        for command in ("git push `\r\n  origin main", "git push origin `\r\n  main", "git push `\r\n  --force",
                        "git push `\r\n  --no-verify", "gh pr merge 12 `\r\n  --admin"):
            self.refused(command, tree)
        self.accepted("git push `\r\n  origin fix/theme", self.layout.root)
        self.accepted("git commit -m @'\r\ngit push origin main\r\n'@\r\ngit push", tree)

    def test_program_or_subcommand_held_by_a_variable(self) -> None:
        tree = self.layout.tree
        for command in ("& $git push origin main", "& $git push --force origin fix/theme",
                        "$g = 'git'; & $g -C . push origin main"):
            self.refused(command, tree)
        self.accepted("& $git push origin fix/theme", self.layout.root)
        self.accepted("if ($mode -eq 'push') { git status }", self.layout.root)
        for command in ("$sub = 'push'; git $sub origin main", "$a = 'push','origin','main'; git @a"):
            with self.subTest(command=command):
                self.assertEqual("ask", self.decision(command, tree))

    def test_typed_targets_and_joined_options(self) -> None:
        tree = self.layout.tree
        self.refused("[string[]]$out = git push origin main", tree)
        self.refused("[int[]]$n = 1; [object[]]$o = git push --force", tree)
        self.accepted(f"Set-Location {literal(tree)} -ErrorAction:Stop; git push", self.layout.root)

    def test_too_deep_nesting_is_read_literally(self) -> None:
        self.refused("(" * 5000 + "\ngit push origin main\n" + ")" * 5000, self.layout.tree)

    def test_branch_change_inside_the_command(self) -> None:
        tree = self.layout.tree
        self.accepted("git switch -c fix/neuve && git push -u origin HEAD", tree)
        self.refused("git switch -c fix/neuve; git push", tree)
        self.refused("git switch main; git push origin $(git branch --show-current)", tree)
        self.refused("if ($a) { git switch -c fix/neuve }; git push", tree)


class PowerShellMainFolderOnThematicBranchTest(GuardCase):
    """Sens inverse pour l'outil PowerShell."""

    tool = "PowerShell"
    root_branch = "fix/dossier-principal"
    tree_branch = "main"

    def test_the_directory_decides(self) -> None:
        root, tree = self.layout.root, self.layout.tree
        self.accepted("git push", root)
        self.accepted(f"Set-Location {literal(root)}; git push", tree)
        self.refused("git push", tree)
        self.refused(f"Set-Location {literal(tree)}; git push", root)
        self.refused(f"git -C {literal(tree)} push", root)
        self.refused("git push -u origin $(git branch --show-current)", tree)


# Commands of the later requirements whose program is `git` or `gh`, as the PowerShell parser reads them too
# (no wrapper, no program held by a variable). `refs/heads/ma{in,}` is left out: PowerShell splits the bareword at
# the brace, the guard reads one unreadable word and refuses.
POWERSHELL_CORPUS = (
    "/usr/bin/git push origin main", "GIT push origin main", "git.exe push origin main", "./git push origin main",
    "/usr/bin/gh pr merge 12 --admin", "GH.exe pr merge 12 --admin",
    "& 'C:\\Program Files\\Git\\cmd\\git.exe' push origin main", "C:\\Git\\cmd\\git.exe push origin main",
    "git push origin {main,x}", "git push {origin,main}", "git push origin @{-1}",
    'git push origin "HEAD@{0}:refs/heads/fix/theme"', "git push origin '@{u}:fix/theme'",
    'git push origin "refs/heads/*:refs/heads/*"', 'git push origin "refs/*"', "git push origin mai?",
    "git push origin 'heads/[m]ain'", 'git push origin "refs/tags/*:refs/tags/*"',
    "$S = 'push'; git $S origin main", "git {push,origin,main}", "git -C . $S origin main", "$a = 'push'; git @a",
    "git -c include.path=x push", "git -c url.a.pushInsteadOf=b push", "git -c alias.p=push p origin main",
    "git --config-env=alias.p=V p origin main", "git --config-env alias.p=V p origin main",
    "git -c includeIf.gitdir:x.path=y status", "git -c core.quotepath=false push origin fix/theme",
    "git push --force-with-lease origin main", "git reset --hard; git push origin main",
    "git push origin main && git reset --hard", "git -c user.name=x status", "if ($?) { git push origin main }",
    "git status\ngit push `\n  origin main", "git commit -m 'a; git push origin main'; git push",
    "gh pr -R x merge 12 --admin", "gh release --repo=x delete v1.3.0", "git push --mirro origin",
)
# Reads a JSON array of commands from `GUARD_CASES` and prints, for each, the `git` and `gh` commands the PowerShell
# parser finds: constant words as written, parameters and numbers by their text, every other element as `?`.
AST_SCRIPT = r"""
$cases = $env:GUARD_CASES | ConvertFrom-Json
$result = foreach ($case in $cases) {
    $tokens = $null
    $errors = $null
    $ast = [System.Management.Automation.Language.Parser]::ParseInput($case, [ref]$tokens, [ref]$errors)
    $commands = $ast.FindAll({ param($node) $node -is [System.Management.Automation.Language.CommandAst] }, $true)
    $found = foreach ($command in $commands) {
        $words = foreach ($element in $command.CommandElements) {
            if ($element -is [System.Management.Automation.Language.StringConstantExpressionAst]) { $element.Value }
            elseif ($element -is [System.Management.Automation.Language.CommandParameterAst]) { $element.Extent.Text }
            elseif ($element -is [System.Management.Automation.Language.ConstantExpressionAst]) { $element.Extent.Text }
            else { '?' }
        }
        $words -join [string][char]9
    }
    [pscustomobject]@{ commands = @($found) }
}
ConvertTo-Json -InputObject @($result) -Depth 5 -Compress
"""


def load_shell():
    """The `_shell` module of the hooks."""
    if str(HOOK.parent) not in sys.path:
        sys.path.insert(0, str(HOOK.parent))
    import _shell
    return _shell


class PowerShellReadingTest(unittest.TestCase):
    """The guard splits a PowerShell command into the `git` and `gh` commands the PowerShell parser finds."""

    @unittest.skipUnless(shutil.which("pwsh"), "pwsh absent: no PowerShell parser to compare with")
    def test_the_commands_of_the_later_requirements_are_split_like_the_powershell_parser(self) -> None:
        shell = load_shell()

        def normalised(words: list[str]) -> tuple[str, ...]:
            """Program spelled `git` or `gh`, each unreadable word `?`, a run of them (a splat) kept as one."""
            kept: list[str] = []
            for word in words:
                word = "?" if shell.UNKNOWN in word else str(word)
                if not (word == "?" and kept[-1:] == ["?"]):
                    kept.append(word)
            kept[0] = shell.program_name(kept[0])
            return tuple(kept)

        done = subprocess.run(
            [shutil.which("pwsh"), "-NoProfile", "-NonInteractive", "-Command", "& ([scriptblock]::Create($env:GUARD_SCRIPT))"],
            env={**os.environ, "GUARD_SCRIPT": AST_SCRIPT, "GUARD_CASES": json.dumps(list(POWERSHELL_CORPUS))},
            capture_output=True, text=True, encoding="utf-8", check=False)
        self.assertEqual(0, done.returncode, done.stderr)
        parsed = json.loads(done.stdout)
        self.assertEqual(len(POWERSHELL_CORPUS), len(parsed))
        for case, item in zip(POWERSHELL_CORPUS, parsed):
            found = item["commands"] if isinstance(item["commands"], list) else [item["commands"]]
            parser_commands = sorted(normalised(line.split("\t")) for line in found
                                     if line and shell.program_name(line.split("\t")[0]) in ("git", "gh"))
            guard_commands = sorted(normalised(command.words) for command in shell.powershell_commands(case)
                                    if command.words[:1] in (["git"], ["gh"]))
            with self.subTest(command=case):
                self.assertTrue(guard_commands)
                self.assertEqual(parser_commands, guard_commands)


class RandomCommandsTest(unittest.TestCase):
    """An exception in a hook lets the command through: no random command may make the guard raise."""

    PIECES = (
        "git", "gh", "push", "main", "origin", "fix/x", "HEAD", "HEAD:main", "-C", "-c", "--config-env=alias.p=V",
        "alias.p=push", "-u", "-n", "5", "env", "sudo", "timeout", "nice", "exec", "command", "time", "stdbuf", "-oL",
        "--", "$G", "${G}", "$(", "$(git", "branch", "--show-current", ")", "`", '"', "'", "{", "}", "{a,b}", "@a",
        "@{-1}", "*", "mai?", "refs/heads/*", "&&", "||", ";", "|", "&", "\n", "\r\n", "(", "cd", "pushd", "-D",
        "--chdir", "x", "=", "<", ">", "2>&1", "\\", "$env:GIT_DIR", "@'", "'@", '@"', '"@', "<#", "#>", "#", ".exe",
        "/usr/bin/", "--force", "--no-verify", "-f", "--force-with-lease", "--all", ":", "+", "$", "${", "$((", "))",
        "-S", "--split-string=git", "--chd", "-R", "--repo", "--admin=true", "--mirro", "--no-veri", "g*t", "g{i,}t",
        "\\\n", "\\\r\n", "\\", "-T", "--argv0", "config", "set", "alias.p", "GIT_CONFIG_COUNT=1",
        "$env:GIT_CONFIG_COUNT=1", "--rename-section", "--fil", "-f", "-e", "--no-", "remote", "set-url", "--push",
        "export", "declare", "-x", "Set-Item", "env:GIT_CONFIG_COUNT", "commit", "commit.gpgsign", "commit.gpgsign=",
        "false", "''", "New-Item", "Env:", "-Name", "-Name:", "GIT_CONFIG_COUNT", "tag", "-l", "-n5", "--sort",
    )
    COMMANDS = 1500

    def judge(self, guard, command: str, cwd: str, powershell: bool) -> None:
        """Judge one command; the guard ending the process is a decision, any other exception fails the test."""
        guard.CONFIRMATIONS.clear()
        try:
            with contextlib.suppress(SystemExit), contextlib.redirect_stdout(io.StringIO()):
                guard.check_command(command, cwd, powershell)
        except Exception as error:
            self.fail(f"{type(error).__name__}: {error} ({'PowerShell' if powershell else 'Bash'}) {command!r}")

    def test_no_command_makes_the_guard_raise_in_either_shell(self) -> None:
        guard = load_guard()
        rng = random.Random(20261201)
        cwd = tempfile.gettempdir()
        with mock.patch.object(guard, "current_branch", lambda directory=None: "fix/theme"):
            for powershell in (False, True):
                for _ in range(self.COMMANDS):
                    command = "".join(rng.choice(self.PIECES) + rng.choice(("", " ", " ", " ", "\t"))
                                      for _ in range(rng.randint(1, 14)))
                    self.judge(guard, command, cwd, powershell)


DOCUMENTATION = HOOK.parents[2] / "docs" / "developer" / "ai-configuration.md"
# What the documentation says the guard does not follow: each term is written in the page.
UNFOLLOWED_TERMS = ("eval", "xargs", "MCP")


def option_gaps(text: str) -> list[str]:
    """The options with a value of a wrapper that the table row of the wrapper does not name in backticks."""
    gaps: list[str] = []
    for name, wrapper in load_shell().WRAPPERS.items():
        row = next((line for line in text.splitlines() if line.startswith(f"| `{name}` |")), "")
        gaps += [f"option `{option}` de `{name}` non nommée dans sa ligne du tableau"
                 for option in wrapper.valued if f"`{option}`" not in row]
    return gaps


def documentation_gaps(text: str) -> list[str]:
    """What the documentation text omits: the name of a wrapper of the guard in backticks, its options, a limit."""
    wrappers = load_shell().WRAPPERS
    gaps = [f"enveloppe `{name}` non nommée entre accents graves" for name in wrappers if f"`{name}`" not in text]
    return gaps + option_gaps(text) + [f"limite `{term}` non écrite" for term in UNFOLLOWED_TERMS if term not in text]


class DocumentationTest(unittest.TestCase):
    """The documentation lists what the guard judges, and says that anything else is not followed."""

    def test_the_documentation_names_every_wrapper_and_the_unfollowed_writings(self) -> None:
        self.assertEqual([], documentation_gaps(DOCUMENTATION.read_text(encoding="utf-8")))

    @staticmethod
    def complete_text() -> str:
        """A documentation text that omits nothing: a table row per wrapper, then the unfollowed terms."""
        rows = [f"| `{name}` | " + " ".join(f"`{option}`" for option in wrapper.valued) + " |"
                for name, wrapper in load_shell().WRAPPERS.items()]
        return "\n".join([*rows, *UNFOLLOWED_TERMS])

    def test_a_complete_text_has_no_gap(self) -> None:
        self.assertEqual([], documentation_gaps(self.complete_text()))

    def test_a_documentation_without_a_wrapper_is_refused_by_naming_it(self) -> None:
        for name in load_shell().WRAPPERS:
            with self.subTest(wrapper=name):
                gaps = documentation_gaps(self.complete_text().replace(f"`{name}`", name))
                self.assertIn(f"enveloppe `{name}` non nommée entre accents graves", gaps)

    def test_a_documentation_without_a_wrapper_option_is_refused_by_naming_it(self) -> None:
        for name, wrapper in load_shell().WRAPPERS.items():
            for option in wrapper.valued:
                with self.subTest(wrapper=name, option=option):
                    lines = [line.replace(f"`{option}`", "") if line.startswith(f"| `{name}` |") else line
                             for line in self.complete_text().splitlines()]
                    self.assertEqual([f"option `{option}` de `{name}` non nommée dans sa ligne du tableau"],
                                     documentation_gaps("\n".join(lines)))

    def test_a_documentation_without_an_unfollowed_term_is_refused_by_naming_it(self) -> None:
        for term in UNFOLLOWED_TERMS:
            with self.subTest(term=term):
                gaps = documentation_gaps(self.complete_text().replace(term, ""))
                self.assertEqual([f"limite `{term}` non écrite"], gaps)


class SettingsWiringTest(unittest.TestCase):
    def test_the_guard_is_wired_to_both_shells(self) -> None:
        settings = json.loads((HOOK.parents[1] / "settings.json").read_text(encoding="utf-8"))
        wired = {tool for entry in settings["hooks"]["PreToolUse"]
                 if any(HOOK.name in hook["command"] for hook in entry["hooks"])
                 for tool in entry["matcher"].split("|")}
        self.assertEqual({"Bash", "PowerShell"}, wired)


if __name__ == "__main__":
    unittest.main()
