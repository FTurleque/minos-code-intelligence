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
`docs/developer/ai-configuration.md` SHALL énumérer les enveloppes et les écritures que les garde-fous jugent, dire que toute autre n'est pas suivie, et nommer parmi les non suivies `eval`, les alias et fonctions, `xargs`, les substitutions de commande, la configuration git déjà en place et les écritures par le shell ou un outil MCP. Elle SHALL dire comment prend fin l'accord d'une campagne FURY.

#### Scenario: Enveloppe non documentée
- **GIVEN** l'auto-test du garde, qui reçoit un texte de documentation sans le nom entre accents graves d'une enveloppe de la liste
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté
- **THEN** le cas constate le refus qui nomme l'enveloppe

#### Scenario: Limite non écrite
- **GIVEN** le dépôt après le changement
- **WHEN** `git grep -n eval`, `git grep -n xargs` puis `git grep -n MCP` sont exécutés sur `docs/developer/ai-configuration.md`
- **THEN** chacune des trois commandes rend au moins une ligne et se termine avec le code 0

#### Scenario: Fin de l'accord d'une campagne
- **GIVEN** le dépôt après le changement
- **WHEN** le paragraphe « Campagne FURY » de `docs/developer/ai-configuration.md` est relu
- **THEN** il dit que l'accord dure jusqu'à la suppression du registre ou l'écriture acceptée d'un manifeste non approuvé, et que supprimer l'arbre de travail ne le retire pas

### Requirement: Une écriture de configuration git qui redirige git demande confirmation
Une commande `git config` qui écrit ou renomme vers une clé `alias.*`, `include.path`, `includeIf.*`, `core.hooksPath`, `push.*`, `remote.*` ou `url.*`, une clé illisible ou sans point, ou qui porte une option inconnue, SHALL au minimum demander confirmation, quelles que soient sa forme et sa portée de fichier ; `git remote set-url --push` aussi. Une lecture, une suppression et l'écriture d'une autre clé que `commit.gpgsign` SHALL passer.

#### Scenario: Écriture d'une clé jugée
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `git config alias.p push && git p origin main`, `git config set alias.p push`, `git config --global alias.p push`, `git config --file .git/config alias.p push`, `git config --fil .git/config alias.p push`, `git config --type bool alias.p push`, `git -C . config core.hooksPath x`, `git config --add remote.origin.push refs/heads/x:refs/heads/main`, `git config --rename-section x alias`, `git config alias.$K push` et `git remote set-url --push origin u`, en Bash puis en PowerShell
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Clé sans point ou option inconnue
- **GIVEN** le même dépôt, et `git config bool x`, puis `git config --option-inconnue x alias.p push`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Option inconnue ou actions contradictoires sur une clé non jugée
- **GIVEN** le même dépôt, et `git config --frobnicate user.name x`, puis `git config --get --add user.name x`, en Bash puis en PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`, alors que `git config user.name x` passe

#### Scenario: Lecture, suppression et autres clés
- **GIVEN** le même dépôt, et `git config user.name x`, `git config --get alias.p`, `git config get alias.p`, `git config --get-regexp alias`, `git config -l` et `git config --unset alias.p`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la commande passe sans décision

#### Scenario: Refus de la même ligne
- **GIVEN** le même dépôt, et `git config alias.p push && git push --force origin feat/x`
- **WHEN** le même auto-test envoie la commande au garde
- **THEN** la décision est `deny`

### Requirement: Une configuration git passée par l'environnement demande confirmation
Une commande qui affecte ou exporte `GIT_CONFIG_COUNT`, `GIT_CONFIG_PARAMETERS`, `GIT_CONFIG_GLOBAL` ou `GIT_CONFIG_SYSTEM`, en préfixe, par `env`, `export`, `declare -x`, ou en PowerShell par `$env:`, `Set-Item env:` et `New-Item -Path Env: -Name`, SHALL au minimum demander confirmation.

#### Scenario: Variable de configuration en Bash
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `GIT_CONFIG_COUNT=1 GIT_CONFIG_KEY_0=alias.p GIT_CONFIG_VALUE_0=push git p origin main`, la même commande derrière `env`, `export GIT_CONFIG_GLOBAL=x; git status`, `GIT_CONFIG_COUNT=1; export GIT_CONFIG_COUNT`, `declare -x GIT_CONFIG_COUNT=1` et `GIT_CONFIG_PARAMETERS="'alias.p'='push'" git p origin main`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Variable de configuration en PowerShell
- **GIVEN** le même dépôt, et `$env:GIT_CONFIG_COUNT=1; $env:GIT_CONFIG_KEY_0='alias.p'; $env:GIT_CONFIG_VALUE_0='push'; git p origin main`, puis `Set-Item env:GIT_CONFIG_COUNT 1`, envoyés à l'outil PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Variable nommée à part du lecteur Env
- **GIVEN** le même dépôt, et `New-Item -Path Env: -Name GIT_CONFIG_COUNT -Value 1`, `ni -Value 1 -N GIT_CONFIG_COUNT Env:\`, `New-Item Env:/ -Name:GIT_CONFIG_GLOBAL -Value x`, `mkdir -Path Env: -Name GIT_CONFIG_SYSTEM -Value x` et `Set-Item -Path:env:GIT_CONFIG_COUNT -Value 1`, envoyés à l'outil PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Autre variable ou autre lecteur
- **GIVEN** le même dépôt, et `New-Item -Path Env: -Name FOO -Value 1`, `New-Item -Path Env: -Name FOO -Value GIT_CONFIG_COUNT` et `New-Item -Path . -Name GIT_CONFIG_COUNT`, envoyés à l'outil PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la commande passe sans décision

### Requirement: Les marketplaces de plugins d'agent sont épinglés par commit
Chaque entrée d'`extraKnownMarketplaces` de `.claude/settings.json` SHALL porter un `ref` égal au SHA complet d'un commit (40 caractères hexadécimaux minuscules, rien avant ni après). `scripts/quality/check-agent-plugins.py` SHALL échouer sur une entrée sans `ref`, avec une branche, un tag ou un SHA abrégé, et sur un fichier de réglages absent ou illisible.

#### Scenario: Marketplace sans SHA complet
- **GIVEN** l'auto-test du gate, avec tour à tour un marketplace sans `ref`, avec `"ref": "main"`, avec `"ref": "v1.0.0"`, avec un SHA de 12, de 39 et de 41 caractères, avec un SHA de 40 caractères en majuscules et avec un SHA de 40 caractères suivi d'un saut de ligne
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** chaque variante est refusée, message nommant le marketplace
- **AND** un marketplace dont le `ref` est un SHA de 40 caractères minuscules est accepté

#### Scenario: Réglages illisibles
- **GIVEN** l'auto-test du gate, avec un arbre sans `.claude/settings.json`, puis un fichier au JSON invalide, puis un `extraKnownMarketplaces` qui n'est pas un objet
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate

#### Scenario: Réglages du dépôt
- **WHEN** `python scripts/quality/check-agent-plugins.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

### Requirement: Chaque plugin d'agent activé est déclaré et documenté
Chaque valeur d'`enabledPlugins` SHALL être un booléen. Chaque clé `<plugin>@<marketplace>` activée SHALL désigner un marketplace déclaré dans `extraKnownMarketplaces` et figurer entre accents graves dans `docs/developer/ai-configuration.md` et dans `docs/developer/supply-chain.md`. Le gate SHALL échouer sinon, et sur une page absente.

#### Scenario: Plugin d'un marketplace non déclaré
- **GIVEN** l'auto-test du gate, avec `"outil@inconnu": true` dans `enabledPlugins` et aucun marketplace `inconnu`
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** le cas est refusé, message nommant `outil@inconnu`

#### Scenario: Valeur non booléenne
- **GIVEN** l'auto-test du gate, avec `"outil@epingle": "yes"` dans `enabledPlugins`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé, message nommant `outil@epingle`

#### Scenario: Plugin activé absent d'une page
- **GIVEN** l'auto-test du gate, avec un plugin activé d'un marketplace épinglé que `ai-configuration.md` ne nomme pas, puis que `supply-chain.md` ne nomme pas, puis un arbre sans l'une des deux pages
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate
- **AND** le même plugin nommé entre accents graves dans les deux pages est accepté

### Requirement: La chaîne d'approvisionnement décrit les plugins d'agent
`docs/developer/supply-chain.md` SHALL avoir une section « Plugins d'agent » qui donne, pour chaque plugin activé, sa source, le commit épinglé, ce qu'il exécute et la raison de la dépendance, et la procédure de montée d'un SHA. `docs/developer/ai-configuration.md` SHALL nommer la version minimale de Claude Code qu'exige l'épinglage.

#### Scenario: Section des plugins d'agent
- **WHEN** `git grep -n "^## Plugins d'agent" docs/developer/supply-chain.md` puis `git grep -n "2.1.324" docs/developer/ai-configuration.md` sont exécutés
- **THEN** chaque recherche rend au moins une ligne

### Requirement: Une configuration git qui désactive la signature des commits est refusée
Une commande `git config` qui écrit dans `commit.gpgsign` une valeur fausse pour git SHALL être refusée, quelles que soient sa forme, sa portée de fichier et la casse de la clé ; `-c` qui la fixe ainsi sur `commit`, `merge`, `rebase`, `cherry-pick`, `revert` ou `pull` aussi, comme `commit.gpgsign=<valeur>` écrit dans un argument de `git rebase`. Une valeur illisible SHALL au minimum demander confirmation. Écrire une valeur vraie, lire ou supprimer la clé SHALL passer.

#### Scenario: Écriture d'une valeur fausse
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `git config commit.gpgsign false && git commit -m x`, `git config set commit.gpgsign no`, `git config --add commit.gpgsign off`, `git config --replace-all commit.gpgsign 0`, `git config --global commit.gpgsign false`, `git config --local COMMIT.GpgSign FALSE`, `git config -f .git/config commit.gpgsign false`, `git config --file=$HOME/.gitconfig commit.gpgsign false` et `git config commit.gpgsign ''`, en Bash puis en PowerShell
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `deny`

#### Scenario: Valeur fausse en ligne de commande
- **GIVEN** le même dépôt, et `git -c Commit.GpgSign=No commit -m x`, `git -c commit.gpgsign= commit -m x`, `git -c commit.gpgsign=0 merge topic`, `git -c commit.gpgsign=off rebase x` et `git rebase -x 'git -c commit.gpgsign=false commit --amend' x`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `deny`
- **AND** `git -c commit.gpgsign=false status` et `git commit -m 'refuser commit.gpgsign=false'` passent sans décision

#### Scenario: Même lecture dans le texte exécuté par git rebase
- **GIVEN** le même dépôt, et `git rebase -x 'git -c commit.gpgsign=V commit --amend' x`, où `V` vaut tour à tour `0`, `no`, `OFF`, `0x0`, la valeur vide et `""`, en Bash puis en PowerShell
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `deny`
- **AND** avec `V` égal à `$V` ou `abc` la décision est `ask`, et avec `true`, `1` ou `"yes"` la commande passe sans décision

#### Scenario: Valeur ou clé illisible
- **GIVEN** le même dépôt, et `git config commit.gpgsign $V`, `git config commit.gpgsign abc`, `git config --rename-section x commit`, `git -c commit.gpgsign=$V commit -m x`, `git -c commit.$K=false commit -m x` et `git --config-env=commit.gpgsign=V commit -m x`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `ask`

#### Scenario: Valeur vraie, lecture et suppression
- **GIVEN** le même dépôt, et `git config commit.gpgsign true`, `git config set commit.gpgsign 1`, `git config --get commit.gpgsign`, `git config commit.gpgsign`, `git config --unset commit.gpgsign` et `git -c commit.gpgsign=true commit -m x`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la commande passe sans décision

#### Scenario: Confirmation et refus dans la même commande
- **GIVEN** le même dépôt, et `git config alias.p push && git config commit.gpgsign false`
- **WHEN** le même auto-test envoie la commande au garde
- **THEN** la décision est `deny`

#### Scenario: Mêmes valeurs fausses que git
- **GIVEN** l'auto-test du garde et une liste de valeurs vraies, fausses et invalides
- **WHEN** le même auto-test compare la lecture du garde à `git -c commit.gpgsign=<valeur> config --type=bool commit.gpgsign`
- **THEN** les deux lectures sont égales pour chaque valeur, une valeur que git rejette étant illisible pour le garde

#### Scenario: Valeur délimitée par une accolade, un antislash ou une apostrophe
- **GIVEN** le même dépôt, et `git rebase -x 'git -c commit.gpgsign=0} x' x`, `git rebase -x 'git -c commit.gpgsign=0\;x' x`, `git rebase -x 'git -c commit.gpgsign=\false commit' x` et `git rebase -x "git -c commit.gpgsign='yes' commit" x`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `deny` pour les deux premières et `ask` pour la troisième
- **AND** la quatrième passe sans décision

### Requirement: La mémoire d'agent versionnée ne porte que des leçons durables
Chaque fichier de `.claude/agent-memory/<agent>/` autre que `MEMORY.md` SHALL être un `.md` dont l'en-tête donne un nom, une description et un seul type, `feedback` ou `reference`. `scripts/quality/check-agent-memory.py` SHALL échouer sur un autre type, un fichier ou un dossier nommé `project_*` ou `user_*`, un en-tête absent ou illisible et un fichier hors d'un dossier d'agent.

#### Scenario: Type refusé
- **GIVEN** l'auto-test du gate, avec une mémoire de type `project`, puis `user`, puis un fichier `project_sprint.md` de type `feedback`
- **WHEN** `python scripts/quality/test_check_agent_memory.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier
- **AND** la même mémoire de type `feedback` ou `reference`, sous un autre nom, est acceptée

#### Scenario: En-tête illisible
- **GIVEN** l'auto-test du gate, avec un fichier sans en-tête, un en-tête non fermé, sans type, avec deux types, sans nom, sans description ou avec une valeur non citée que YAML lirait autrement, puis un fichier qui n'est pas en UTF-8
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Fichier hors format
- **GIVEN** l'auto-test du gate, avec un fichier `.txt` ou `.MD` dans un dossier d'agent, un fichier posé à la racine de `.claude/agent-memory/` et une leçon rangée dans un dossier `project_sprint/`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Mémoire du dépôt
- **WHEN** `python scripts/quality/check-agent-memory.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

#### Scenario: Type écrit ailleurs ou deux fois
- **GIVEN** l'auto-test du gate, avec un `type: project` de premier niveau à côté d'un `metadata.type` valide, puis `metadata.type` écrit `project` puis `reference`, puis `type:` indenté sous `name:`
- **WHEN** `python scripts/quality/test_check_agent_memory.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Nom refusé dans un sous-dossier et type entre guillemets
- **GIVEN** l'auto-test du gate, avec `x/project_y.md` de type `feedback`, puis une mémoire de type `"reference"` écrit entre guillemets
- **WHEN** le même auto-test est exécuté
- **THEN** le premier cas est refusé et le second accepté

#### Scenario: Texte avant l'en-tête
- **GIVEN** l'auto-test du gate, avec une mémoire dont une ligne précède l'en-tête `---`
- **WHEN** le même auto-test est exécuté
- **THEN** le cas est refusé, message nommant le fichier

### Requirement: L'index de la mémoire d'agent correspond à ses fichiers
Chaque dossier d'agent SHALL avoir un `MEMORY.md` qui lie exactement une fois chaque fichier de mémoire du dossier et aucun fichier absent, par des entrées `- [titre](fichier)` seulement. Le gate SHALL échouer sinon, et quand `.claude/agent-memory/` ne contient aucun dossier d'agent.

#### Scenario: Fichier hors de l'index
- **GIVEN** l'auto-test du gate, avec une mémoire que l'index ne lie pas, puis une mémoire qu'il lie deux fois
- **WHEN** `python scripts/quality/test_check_agent_memory.py` est exécuté
- **THEN** chaque cas est refusé, message nommant la mémoire

#### Scenario: Entrée sans fichier
- **GIVEN** l'auto-test du gate, avec une entrée d'index vers un fichier absent, puis le même lien écrit hors d'une entrée (`* `, en retrait, dans une phrase)
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant la cible

#### Scenario: Mémoire ou index absent
- **GIVEN** l'auto-test du gate, avec un dossier d'agent sans `MEMORY.md`, un index qui n'est pas en UTF-8, puis un arbre sans mémoire d'agent
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate l'échec du gate

### Requirement: La version de la CLI OpenSpec est fixée et documentée
`docs/developer/supply-chain.md` SHALL avoir une section « CLI OpenSpec » qui donne le paquet, la version exacte de référence, la commande d'installation, ce qui est installé sur le poste et la procédure de montée. `.claude/rules/openspec.md` SHALL écrire la même version. `check-agent-plugins.py` SHALL échouer sur une section ou une règle absente, une version absente ou non exacte, ou deux versions différentes.

#### Scenario: Dépôt cohérent
- **WHEN** `python scripts/quality/check-agent-plugins.py` est exécuté sur le dépôt
- **THEN** il se termine avec le code 0

#### Scenario: Deux versions différentes
- **GIVEN** l'auto-test du gate, avec une section qui écrit `@fission-ai/openspec@2.4.1` et une règle qui écrit 2.4.0
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** le cas constate le code 1 et un message qui nomme les deux fichiers et les deux versions

#### Scenario: Version non exacte
- **GIVEN** l'auto-test du gate, avec une règle qui écrit « 2.4.x », puis une section qui écrit `@fission-ai/openspec@^2.4.1` ou `@latest`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: Section, règle ou version absente
- **GIVEN** l'auto-test du gate, avec une page de chaîne d'approvisionnement sans section « CLI OpenSpec », puis sans `.claude/rules/openspec.md`, puis avec une règle qui n'écrit aucune version
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate le code 1 et un message qui nomme le fichier

### Requirement: Un poste à une autre version de la CLI OpenSpec est signalé au début de session
Quand la CLI `openspec` du poste annonce une version différente de celle de `.claude/rules/openspec.md`, le hook de début de session SHALL le dire en nommant les deux versions. Une CLI absente, en échec ou à la sortie illisible SHALL NOT faire échouer le hook ni bloquer la session.

#### Scenario: Version différente
- **GIVEN** l'auto-test des hooks, avec une doublure d'`openspec` qui annonce 2.5.0 et une règle qui écrit 2.4.1
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` exécute le hook de début de session
- **THEN** le contexte rendu nomme 2.5.0 et 2.4.1

#### Scenario: Même version
- **GIVEN** la même doublure qui annonce 2.4.1
- **WHEN** le même auto-test est exécuté
- **THEN** le contexte rendu ne porte aucun signalement de version

#### Scenario: CLI absente, en échec ou illisible
- **GIVEN** un `PATH` sans `openspec`, puis une doublure qui sort avec le code 1 sans rien écrire, puis une doublure qui répond un texte sans version
- **WHEN** le même auto-test est exécuté
- **THEN** le hook rend le reste du contexte et se termine avec le code 0

### Requirement: Un dossier daté d'audit est figé dès qu'il existe
Une écriture par un outil d'édition dans un dossier `docs/project/audits/<audit>/versions/<date>/` qui existe déjà SHALL demander confirmation, que le fichier existe ou non et quel que soit son sous-dossier. La création d'un dossier daté nouveau SHALL passer. Tout fichier sous `docs/project/audits/archive/` SHALL demander confirmation.

#### Scenario: Fichier ajouté à un dossier daté existant
- **GIVEN** un dépôt de test où `docs/project/audits/2026-01-01/versions/2026-01-05/etat.md` existe
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet l'écriture de `versions/2026-01-05/nouveau.md` puis de `versions/2026-01-05/sous/nouveau.md`
- **THEN** chaque écriture demande confirmation

#### Scenario: Dossier daté nouveau
- **GIVEN** le même dépôt, sans dossier `versions/2026-01-09/`
- **WHEN** le même auto-test soumet l'écriture de `versions/2026-01-09/etat.md`
- **THEN** l'écriture passe

#### Scenario: Dossier d'archive
- **GIVEN** le même dépôt, sans `docs/project/audits/archive/versions/`
- **WHEN** le même auto-test soumet l'écriture de `docs/project/audits/archive/versions/x.md`
- **THEN** l'écriture demande confirmation

### Requirement: Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests
Les auto-tests SHALL échouer si `check-agent-plugins.py` lit la version hors de la section « CLI OpenSpec » ou accepte une version suivie d'un suffixe, et si le hook de début de session signale une version annoncée par une CLI en échec ou entourée d'un autre texte.

#### Scenario: Version écrite hors de la section
- **GIVEN** une page de chaîne d'approvisionnement sans section « CLI OpenSpec », qui écrit `@fission-ai/openspec@2.4.1` sous un autre titre
- **WHEN** `python scripts/quality/test_check_agent_plugins.py` est exécuté
- **THEN** le cas constate un refus qui nomme `docs/developer/supply-chain.md`

#### Scenario: Version suivie d'un suffixe
- **GIVEN** une règle qui écrit `2.4.1-rc.1`, puis `2.4.1.0`
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas est refusé, message nommant le fichier

#### Scenario: CLI en échec ou version entourée de texte
- **GIVEN** une doublure d'`openspec` qui imprime 2.5.0 et sort avec le code 1, puis une doublure qui imprime « openspec 2.5.0 (latest) »
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` exécute le hook de début de session
- **THEN** le contexte rendu ne porte aucun signalement de version

### Requirement: Un push forcé est refusé, par option comme par refspec
En Bash comme en PowerShell, un push qui porte `--force`, `-f` ou une refspec préfixée par `+` SHALL être refusé avec un même message, quelle que soit la branche de destination et même à côté de `--force-with-lease`. Un `+` à l'intérieur d'un nom de branche ou dans la valeur d'une option SHALL NOT suffire à refuser le push.

#### Scenario: Refspec simple préfixée par un plus
- **GIVEN** un dépôt de test sur une branche thématique et `git push origin +fix/theme`, `git push origin '+fix/theme'`, `git push origin +HEAD`, `git push origin fix/autre +fix/theme`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` est exécuté, en Bash et en PowerShell
- **THEN** chaque commande est refusée avec le message de `git push --force origin fix/theme`

#### Scenario: Refspec source:destination préfixée par un plus
- **GIVEN** le même dépôt et `git push origin +fix/local:fix/theme`, `git push origin '+HEAD:refs/heads/fix/theme'`
- **WHEN** le même auto-test est exécuté, en Bash et en PowerShell
- **THEN** chaque commande est refusée avec le même message

#### Scenario: Le refus l'emporte sur la confirmation du bail
- **GIVEN** `git push --force-with-lease origin +fix/theme`
- **WHEN** le même auto-test est exécuté
- **THEN** la commande est refusée, sans demande de confirmation

#### Scenario: Push sans plus devant la refspec
- **GIVEN** `git push origin fix/theme`, `git push origin fix/local:fix/theme`, `git push origin fix/a+b` et `git push -o +x origin fix/theme`
- **WHEN** le même auto-test est exécuté, en Bash et en PowerShell
- **THEN** chaque commande passe

### Requirement: Une écriture dans le dossier Git demande confirmation
Le garde des écritures SHALL demander confirmation avant toute écriture par un outil d'édition dont le chemin résolu, dans le dépôt ou hors de lui, a un segment `.git`, dossier ou fichier, à tout niveau et sans tenir compte de la casse. Un nom qui commence seulement par `.git`, comme `.gitignore` ou `.github`, SHALL NOT être visé par cette règle.

#### Scenario: Registre d'une campagne et configuration Git
- **GIVEN** un dépôt de test et un arbre de travail lié
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet une écriture du registre d'une campagne, de la configuration de Git, d'un hook Git, du fichier `.git` de l'arbre lié et de la configuration d'un dépôt imbriqué
- **THEN** chacune demande confirmation, y compris quand le segment est écrit dans une autre casse

#### Scenario: Fichier au nom voisin
- **GIVEN** le même dépôt de test
- **WHEN** le même auto-test soumet une écriture de `.gitignore` et de `.gitattributes`
- **THEN** chacune passe sans question

#### Scenario: Dossier Git hors du dépôt de la session
- **GIVEN** un second dépôt à côté du dépôt de test, puis une session démarrée dans l'arbre de travail lié
- **WHEN** le même auto-test soumet une écriture de la configuration Git du second dépôt, puis du dépôt principal
- **THEN** chacune demande confirmation, et une écriture ordinaire hors du dépôt passe sans question

### Requirement: Un chemin qui n'est pas celui d'un fichier ordinaire du dépôt est refusé
Le garde des écritures SHALL refuser, avant toute autre règle, un chemin dont l'écriture n'est pas celle d'un fichier ordinaire du dépôt. Le motif SHALL demander le chemin ordinaire. Un fichier que le garde situe dans le dépôt SHALL garder sa règle quelle que soit l'écriture de son chemin, dossier principal compris pour une session démarrée dans un arbre lié. Le registre d'une campagne SHALL NOT changer après l'écriture d'un chemin refusé.

#### Scenario: Chemin qui n'est pas celui d'un fichier ordinaire
- **GIVEN** un dépôt de test et un arbre de travail lié
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet ces chemins au garde, puis au hook qui suit une écriture
- **THEN** le garde refuse chacun, et aucun ADR n'est inscrit au registre

#### Scenario: Chemin ordinaire
- **GIVEN** le même dépôt de test
- **WHEN** le même auto-test soumet des fichiers ordinaires, par chemin absolu ou relatif
- **THEN** chacun est jugé selon les autres règles, et passe s'il n'est pas protégé

#### Scenario: Session démarrée dans un arbre de travail lié
- **GIVEN** une session dont le dossier de projet est l'arbre de travail lié
- **WHEN** le même auto-test soumet un fichier protégé de cet arbre, puis du dossier principal
- **THEN** chacun demande confirmation, et une écriture ordinaire hors du dépôt passe sans question

### Requirement: Une campagne FURY n'ouvre que les ADR confirmés par le propriétaire
Dans un arbre `.claude/worktrees/fury-<campagne>` ou `fury-<campagne>-c<rang>`, un ADR existant SHALL s'écrire sans demande seulement s'il est à la fois confirmé pour cette campagne et listé par un manifeste de l'arbre qui la nomme et dont `approved` vaut le booléen `true`. Tout autre fichier protégé SHALL garder sa règle, même listé. Une écriture de manifeste qui ouvre un ADR non confirmé SHALL demander confirmation en le nommant.

#### Scenario: ADR listé et confirmé
- **GIVEN** un manifeste approuvé dont l'écriture a été acceptée
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet la modification d'un ADR courant puis d'un ADR archivé listés, dans l'arbre de la campagne et dans celui d'un de ses rangs
- **THEN** chacune passe sans question

#### Scenario: Fichier protégé qui n'est pas un ADR
- **GIVEN** le même manifeste, qui liste aussi un document de `docs/project/history/` hors du dossier des ADR
- **WHEN** le même auto-test soumet la modification de ce document
- **THEN** elle demande confirmation

#### Scenario: Accord absent du manifeste ou retiré
- **GIVEN** des ADR déjà confirmés, puis un manifeste supprimé, repassé à `false`, dont `approved` est une valeur non booléenne, qui ne liste plus l'ADR ou qui nomme une autre campagne
- **WHEN** le même auto-test soumet la modification de l'ADR dans chaque cas
- **THEN** chacune demande confirmation

#### Scenario: Arbre au bon nom, au mauvais endroit
- **GIVEN** un arbre lié nommé comme celui de la campagne, hors de `.claude/worktrees`
- **WHEN** le même auto-test y soumet la modification d'un ADR confirmé
- **THEN** elle demande confirmation

#### Scenario: Édition qui ouvre un ADR
- **GIVEN** un manifeste, et une édition simple, une édition à remplacement global et une édition multiple qui y ouvrent chacune un ADR non confirmé
- **WHEN** le même auto-test les soumet
- **THEN** chacune demande confirmation et nomme l'ADR ouvert

### Requirement: Un manifeste de campagne dont le résultat n'est pas lisible est refusé
Le garde SHALL refuser une édition d'un manifeste de campagne dont il ne peut pas calculer le contenu final. Le motif SHALL nommer le manifeste et demander de réécrire le fichier entier. Une écriture du fichier entier SHALL rester jugée sur son contenu.

#### Scenario: Texte à remplacer introuvable ou manifeste illisible
- **GIVEN** un manifeste où le texte à remplacer est absent, un manifeste qui n'est pas de l'UTF-8, puis un manifeste qui n'existe pas
- **WHEN** `python scripts/quality/test_claude_hooks_worktree.py` soumet une édition de chacun
- **THEN** chacune est refusée, avec un motif qui demande de réécrire le fichier entier

#### Scenario: Réécriture complète
- **GIVEN** le même manifeste illisible
- **WHEN** le même auto-test soumet l'écriture du fichier entier, avec un ADR non confirmé
- **THEN** elle demande confirmation et nomme l'ADR

### Requirement: Une commande `git tag` qui n'est pas une lecture demande confirmation
En Bash comme en PowerShell, le garde SHALL demander confirmation pour toute commande `git tag`, sauf une lecture. Une lecture n'a que des options de lecture reconnues, et soit un mode liste ou vérification, soit aucun nom de tag. Une option inconnue ou un mot illisible hors de ces modes SHALL demander confirmation. Le refus de supprimer ou de déplacer un tag `vX.Y.Z` SHALL l'emporter.

#### Scenario: Création, déplacement ou suppression
- **GIVEN** un dépôt de test et des commandes `git tag` qui créent un tag léger, annoté ou signé, en forme courte, longue ou groupée, avec ou sans option globale de git, ou qui déplacent ou suppriment un tag hors `vX.Y.Z`
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` les soumet en Bash et en PowerShell
- **THEN** chacune demande confirmation

#### Scenario: Option de présentation suivie d'un nom
- **GIVEN** `git tag` avec `--sort`, `--format`, `--column`, `--color`, `-i` ou `--omit-empty`, suivi d'un nom de tag et sans mode liste
- **WHEN** le même auto-test est exécuté
- **THEN** chacune demande confirmation, alors que la même commande sans nom passe

#### Scenario: Commande que le garde ne lit pas
- **GIVEN** `git tag` suivi d'une variable, d'une option inconnue ou d'une option abrégée que le garde ne reconnaît pas
- **WHEN** le même auto-test est exécuté
- **THEN** chacune demande confirmation

#### Scenario: Lecture
- **GIVEN** `git tag` seul, avec `-l` ou `--list` et un motif, `-n`, `--contains`, `--no-contains`, `--merged`, `--no-merged`, `--points-at` ou `-v`, y compris suivi d'un tube ou d'une redirection
- **WHEN** le même auto-test est exécuté
- **THEN** chacune passe sans question

#### Scenario: Tag de release
- **GIVEN** `git tag -d v1.0.0` et `git tag -f v1.0.0`
- **WHEN** le même auto-test est exécuté
- **THEN** chacune est refusée, non soumise à confirmation

### Requirement: La garde des chemins demande confirmation quand elle échoue
Quand `guard_paths.py` ne peut pas juger une écriture (événement illisible, module voisin qui ne s'importe pas,
exception), il SHALL demander confirmation. Le motif SHALL nommer le type de l'erreur et SHALL NOT citer de chemin.

#### Scenario: Événement illisible
- **GIVEN** une entrée vide ou qui n'est pas un objet JSON
- **WHEN** le hook s'exécute
- **THEN** il demande confirmation

#### Scenario: Module voisin qui ne s'importe pas
- **GIVEN** une copie des hooks dont `_common.py` ou `_campaign.py` est mal formé
- **WHEN** le hook juge une écriture
- **THEN** il demande confirmation

#### Scenario: Exception pendant le jugement
- **GIVEN** un événement dont `edits` n'est pas une liste
- **WHEN** le hook juge l'écriture
- **THEN** il demande confirmation, sans citer de chemin

#### Scenario: Écriture ordinaire
- **GIVEN** une écriture d'un fichier ordinaire du dépôt
- **WHEN** le hook la juge
- **THEN** il ne dit rien

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [garde-fous-d-agent](../../../docs/architecture/diagrams/capacites/garde-fous-d-agent.md)
