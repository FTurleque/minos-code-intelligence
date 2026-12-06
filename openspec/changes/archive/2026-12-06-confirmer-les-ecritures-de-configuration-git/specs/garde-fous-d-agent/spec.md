## ADDED Requirements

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
