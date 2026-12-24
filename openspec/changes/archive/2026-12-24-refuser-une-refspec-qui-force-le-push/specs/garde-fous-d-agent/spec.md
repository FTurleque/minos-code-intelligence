## ADDED Requirements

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
