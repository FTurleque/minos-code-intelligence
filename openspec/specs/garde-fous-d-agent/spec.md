# garde-fous-d-agent Specification

## Purpose

Garantit que les hooks de Claude Code versionnés dans `.claude/hooks/` refusent ou font confirmer, en Bash comme en PowerShell, les commandes `git` et `gh` dangereuses (push vers `main`, push forcé, contournement des hooks, fusion administrateur, suppression de release) et les écritures, par un outil d'édition, des réglages et des hooks de l'agent. La garantie porte sur les écritures que la documentation énumère ; toute autre forme est déclarée non suivie. C'est une défense en profondeur : le ruleset « Protect main » du serveur reste l'autorité.

## Requirements

### Requirement: `git` et `gh` sont reconnus quelle que soit l'écriture du programme
En Bash comme en PowerShell, le garde SHALL juger une commande dont le programme a pour nom de fichier `git` ou `gh`, quels que soient son chemin, sa casse et le suffixe `.exe`, y compris derrière une enveloppe listée, nommée de la même façon, et ses options énumérées. Une option d'enveloppe qui change de dossier SHALL rendre illisible le dossier de cette seule commande.

#### Scenario: Programme désigné par un chemin, en majuscules ou avec suffixe
- **GIVEN** un dépôt de test sur une branche thématique et les commandes `/usr/bin/git push origin main`, `GIT push origin main`, `git.exe push origin main` et un chemin Windows cité vers `git.exe`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande est refusée, et `/usr/bin/gh pr merge 12 --admin` l'est aussi

#### Scenario: Enveloppe et ses options
- **GIVEN** le même dépôt et `git push origin main` précédé de `exec`, `nohup`, `nice -n 5`, `setsid`, `stdbuf -oL`, `winpty`, `env -i`, `env -u X`, `env --unset X`, `sudo -u root`, `sudo --user root`, `sudo -Eu root`, `command -p`, `time -p`, `timeout -s KILL 60`, `/usr/bin/env`, `ENV` ou `env.exe`
- **WHEN** le même auto-test est exécuté, en Bash et en PowerShell
- **THEN** chaque commande est refusée, et la même enveloppe devant `git push origin fix/theme` passe

#### Scenario: Enveloppe qui change de dossier
- **GIVEN** `env -C ailleurs git push` depuis une branche thématique
- **WHEN** le même auto-test est exécuté
- **THEN** le push est refusé, parce que sa branche ne peut pas être établie
- **AND** `env -C ailleurs make test && git push` passe

### Requirement: Une destination à accolades est refusée
Un push dont un mot qui désigne la destination contient une accolade ouvrante ou fermante SHALL être refusé comme une destination illisible. Une accolade placée dans la source d'un refspec SHALL NOT suffire à le refuser.

#### Scenario: Expansion d'accolades en destination
- **GIVEN** un dépôt de test sur une branche thématique et `git push origin {main,x}`, `git push origin refs/heads/ma{in,}`, `git push {origin,main}` puis `git push origin @{-1}`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande est refusée

#### Scenario: Accolade dans la source
- **GIVEN** `git push origin "HEAD@{0}:refs/heads/fix/theme"`
- **WHEN** le même auto-test est exécuté
- **THEN** la commande passe

### Requirement: Un motif de destination qui couvre `main` est refusé
Un push dont la destination est un motif qui peut désigner `main` SHALL être refusé. Un motif qui ne peut pas la désigner SHALL NOT être refusé pour ce motif.

#### Scenario: Motif qui couvre main
- **GIVEN** `git push origin "refs/heads/*:refs/heads/*"`, `git push origin "refs/*"` et `git push origin mai?`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté, en Bash et en PowerShell
- **THEN** chaque commande est refusée

#### Scenario: Motif qui ne couvre pas main
- **GIVEN** `git push origin "refs/tags/*:refs/tags/*"` et `git push origin "refs/heads/fix/*:refs/heads/fix/*"`
- **WHEN** le même auto-test est exécuté
- **THEN** les deux commandes passent

### Requirement: Un programme variable suivi de `push` est jugé comme `git push`
En Bash comme en PowerShell, une commande dont le programme est une variable ou une substitution et dont la sous-commande, options globales de git sautées, est `push` SHALL être jugée comme `git push`. Une commande à programme variable sans `push` SHALL passer.

#### Scenario: Programme tenu par une variable ou une substitution
- **GIVEN** un dépôt de test sur une branche thématique et `G=git; $G push origin main`, `"$G" -C . push origin main`, `$G --no-pager push origin main`, `$G -c a=b push origin main`, `$(which git) push origin main`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande est refusée, et `$G push origin fix/theme` passe

#### Scenario: Programme variable sans push
- **GIVEN** `"$MVN" -q test` et `$PYTHON run.py push`
- **WHEN** le même auto-test est exécuté
- **THEN** les deux commandes passent

### Requirement: Une sous-commande de git illisible demande confirmation
En Bash comme en PowerShell, une commande `git` dont la sous-commande est une variable, une substitution, un splat ou une expansion d'accolades SHALL demander confirmation.

#### Scenario: Sous-commande illisible
- **GIVEN** un dépôt de test sur une branche thématique, `S=push; git $S origin main` et `git {push,origin,main}`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande demande confirmation

### Requirement: Une configuration de ligne de commande qui redirige git demande confirmation
Une option `-c` ou `--config-env` qui définit une clé `alias.*`, `include.path`, `includeIf.*` ou `core.hooksPath`, ou, sur un push, une clé `push.*`, `remote.*` ou `url.*`, SHALL au minimum demander confirmation.

#### Scenario: Alias ou réglage de push passé en ligne de commande
- **GIVEN** un dépôt de test sur une branche thématique, `git -c include.path=x push`, `git -c url.a.pushInsteadOf=b push`, `git -c core.hooksPath=x commit -m x`, `git -c alias.p=push p origin main`, `git --config-env=alias.p=V p origin main`, `git -c push.default=matching push` et `git -c remote.origin.mirror=true push origin`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande demande confirmation

#### Scenario: Configuration sans effet sur la destination
- **GIVEN** un dépôt de test sur une branche thématique et `git -c core.quotepath=false push origin fix/theme`
- **WHEN** le même auto-test est exécuté
- **THEN** la commande passe

### Requirement: Un refus l'emporte sur une demande de confirmation
Quand une commande contient à la fois un cas à confirmer et un cas refusé, le garde SHALL refuser, quel que soit leur ordre.

#### Scenario: Confirmation avant un refus
- **GIVEN** un dépôt de test sur une branche thématique, `git push --force-with-lease origin main`, `git reset --hard && git push origin main`, `git clean -fd; git push origin main` et `git push --force-with-lease --no-verify origin fix/theme`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** chaque commande est refusée

#### Scenario: Confirmation seule
- **GIVEN** un dépôt de test sur une branche thématique, `git push --force-with-lease origin fix/theme` et `git reset --hard`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque commande demande confirmation

### Requirement: Les réglages et les hooks de l'agent ne se modifient pas sans confirmation
Une écriture par un outil d'édition dans `.claude/hooks/`, `.claude/settings.json` ou `.claude/settings.local.json`, du dossier principal ou d'un arbre de travail, SHALL demander confirmation.

#### Scenario: Écriture d'un garde-fou
- **GIVEN** un dépôt de test avec un dossier principal et un arbre de travail
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet une écriture de `.claude/settings.json`, `.claude/settings.local.json` et `.claude/hooks/guard_bash.py` dans chacun
- **THEN** chaque écriture demande confirmation

#### Scenario: Autre fichier de .claude
- **GIVEN** le même dépôt et une écriture de `.claude/rules/exemple.md`
- **WHEN** le même auto-test est exécuté
- **THEN** l'écriture passe

### Requirement: La documentation des garde-fous énumère ce qu'ils jugent
`docs/developer/ai-configuration.md` SHALL énumérer les enveloppes et les écritures que les garde-fous jugent, dire que toute autre n'est pas suivie, et nommer parmi les non suivies `eval`, les alias et fonctions, `xargs`, les substitutions de commande, la configuration git déjà en place et les écritures par le shell ou un outil MCP.

#### Scenario: Enveloppe non documentée
- **GIVEN** l'auto-test du garde, qui reçoit un texte de documentation sans le nom entre accents graves d'une enveloppe de la liste
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** le cas constate le refus qui nomme l'enveloppe

#### Scenario: Limite non écrite
- **GIVEN** le dépôt après le changement
- **WHEN** `git grep -n eval`, `git grep -n xargs` puis `git grep -n MCP` sont exécutés sur `docs/developer/ai-configuration.md`
- **THEN** chacune des trois commandes rend au moins une ligne et se termine avec le code 0

### Requirement: Une écriture de configuration git qui redirige git demande confirmation
Une commande `git config` qui écrit ou renomme vers une clé `alias.*`, `include.path`, `includeIf.*`, `core.hooksPath`, `push.*`, `remote.*` ou `url.*`, une clé illisible ou sans point, ou qui porte une option inconnue, SHALL au minimum demander confirmation, quelles que soient sa forme et sa portée de fichier ; `git remote set-url --push` aussi. Une lecture, une suppression et l'écriture d'une autre clé SHALL passer.

#### Scenario: Écriture d'une clé jugée
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `git config alias.p push && git p origin main`, `git config set alias.p push`, `git config --global alias.p push`, `git config --file .git/config alias.p push`, `git config --fil .git/config alias.p push`, `git config --type bool alias.p push`, `git -C . config core.hooksPath x`, `git config --add remote.origin.push refs/heads/x:refs/heads/main`, `git config --rename-section x alias`, `git config alias.$K push` et `git remote set-url --push origin u`, en Bash puis en PowerShell
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Clé sans point ou option inconnue
- **GIVEN** le même dépôt, et `git config bool x`, puis `git config --option-inconnue x alias.p push`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Lecture, suppression et autres clés
- **GIVEN** le même dépôt, et `git config user.name x`, `git config --get alias.p`, `git config get alias.p`, `git config --get-regexp alias`, `git config -l` et `git config --unset alias.p`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la commande passe sans décision

#### Scenario: Refus de la même ligne
- **GIVEN** le même dépôt, et `git config alias.p push && git push --force origin feat/x`
- **WHEN** le même auto-test envoie la commande au garde
- **THEN** la décision est `deny`

### Requirement: Une configuration git passée par l'environnement demande confirmation
Une commande qui affecte ou exporte `GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, `GIT_CONFIG_GLOBAL` ou `GIT_CONFIG_SYSTEM`, en préfixe, par `env`, `export`, `declare -x`, ou en PowerShell par `$env:` et `Set-Item env:`, SHALL au minimum demander confirmation.

#### Scenario: Variable de configuration en Bash
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main`, la même commande derrière `env`, `export GIT_CONFIG_GLOBAL=x; git status`, `GIT_CONFIG_COUNT=1; export GIT_CONFIG_COUNT`, `declare -x GIT_CONFIG_COUNT=1` et `GIT_CONFIG_PARAMETERS="'alias.p'='push'" git p origin main`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Variable de configuration en PowerShell
- **GIVEN** le même dépôt, et `$env:GIT_CONFIG_COUNT=1; $env:GIT_CONFIG_KEY_0='alias.p'; $env:GIT_CONFIG_VALUE_0='push'; git p origin main`, puis `Set-Item env:GIT_CONFIG_COUNT 1`, envoyés à l'outil PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [garde-fous-d-agent](../../../docs/architecture/diagrams/capacites/garde-fous-d-agent.md)
