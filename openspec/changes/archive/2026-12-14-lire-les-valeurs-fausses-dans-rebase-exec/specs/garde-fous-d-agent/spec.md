## MODIFIED Requirements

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
