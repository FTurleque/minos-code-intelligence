---
name: pr-empilees-sans-ci
description: Une PR dont la base n'est pas main n'a aucun check ; conduite d'une pile de PR, alertes Gitleaks et Sonar
metadata:
  type: reference
---

`pr-ci.yml` ne se déclenche que pour une PR qui vise `main` (`pull_request: branches: [main]`) : une PR empilée sur la branche d'une autre n'a **aucun check** (« no checks reported »).

- Ouvrir chaque PR d'une pile vers `main` dès le départ, ou re-cibler (`gh pr edit <n> --base main`) puis fermer et rouvrir la PR : changer la base ne relance pas le CI.
- Une PR empilée affiche aussi les commits des PR précédentes jusqu'à leur fusion ; fusionner dans l'ordre, une à la fois, en remettant la suivante à jour depuis `main` (merge, jamais rebase) après chaque fusion.
- Gitleaks lit l'historique de toutes les branches poussées : le faux positif d'une autre branche fait rougir toute PR ; la règle d'exclusion se corrige dans la PR de cette branche.
- Alertes Sonar : `curl https://sonarcloud.io/api/issues/search?componentKeys=FTurleque_atlas&pullRequest=<n>&resolved=false&sinceLeakPeriod=true`.
