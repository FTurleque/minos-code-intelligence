## ADDED Requirements

### Requirement: Une configuration git qui désactive la signature des commits est refusée
Une commande `git config` qui écrit dans `commit.gpgsign` une valeur que git tient pour fausse SHALL être refusée, quelles que soient sa forme, sa portée de fichier et la casse de la clé ; `-c` qui la fixe ainsi sur `commit`, `merge`, `rebase`, `cherry-pick`, `revert` ou `pull` aussi. Une valeur illisible SHALL au minimum demander confirmation. Écrire une valeur vraie, lire ou supprimer la clé SHALL passer.

#### Scenario: Écriture d'une valeur fausse
- **GIVEN** un dépôt de test sur une branche thématique, et tour à tour `git config commit.gpgsign false && git commit -m x`, `git config set commit.gpgsign no`, `git config --add commit.gpgsign off`, `git config --replace-all commit.gpgsign 0`, `git config --global commit.gpgsign false`, `git config --local COMMIT.GpgSign FALSE`, `git config -f .git/config commit.gpgsign false`, `git config --file=$HOME/.gitconfig commit.gpgsign false` et `git config commit.gpgsign ''`, en Bash puis en PowerShell
- **WHEN** `python scripts/quality/test_guard_bash_hook.py` envoie chaque commande au garde
- **THEN** la décision est `deny`

#### Scenario: Valeur fausse en ligne de commande
- **GIVEN** le même dépôt, et `git -c Commit.GpgSign=No commit -m x`, `git -c commit.gpgsign= commit -m x`, `git -c commit.gpgsign=0 merge topic`, `git -c commit.gpgsign=off rebase x` et `git rebase -x 'git -c commit.gpgsign=false commit --amend' x`
- **WHEN** le même auto-test envoie chaque commande au garde
- **THEN** la décision est `deny`
- **AND** `git -c commit.gpgsign=false status` et `git commit -m 'refuser commit.gpgsign=false'` passent sans décision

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

## MODIFIED Requirements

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
