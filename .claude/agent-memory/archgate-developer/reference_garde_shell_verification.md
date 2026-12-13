---
name: garde-shell-verification
description: "Vérifier un garde qui lit des commandes shell (.claude/hooks/_shell.py) : analyseur du shell, fins de ligne CRLF, entrées aléatoires"
metadata:
  type: reference
---

Un garde qui lit une commande shell se vérifie au-delà de son auto-test, qui ne contient que les formes imaginées par son auteur :

- comparer ses commandes `git`/`gh` à celles de l'analyseur de PowerShell (`[System.Management.Automation.Language.Parser]::ParseInput`, puis `FindAll` des `CommandAst`) sur un corpus d'écritures courantes ;
- rejouer chaque forme à plusieurs lignes avec `\r\n` en plus de `\n` ;
- lui donner des entrées aléatoires : une exception dans un hook laisse passer la commande ;
- comparer ses décisions à celles de la version de base sur un même corpus : chaque changement de décision doit être voulu ;
- quand la lecture remplace une construction du shell par un mot, employer un marqueur propre (un mot écrivable comme `HEAD` n'a pas le même sens : il est lu dans le dossier de `git -C`, la substitution dans celui du shell), vérifier chaque lecteur du marqueur (création de branche, dossier de `cd` ou de `-C`) et ce qui peut couper la construction (`:`, `|`, parenthèses) ;
- placer une substitution non citée à chaque place de la commande, valeurs des options globales comprises (`git -C $(…) push`) : découpée en mots, elle décale la lecture de la sous-commande ;
- prouver par une commande exécutée chaque phrase de la documentation qui dit ce que le garde refuse ou ne juge pas.

Le hook exécuté est celui du dossier principal (`$CLAUDE_PROJECT_DIR`) : le tester dans un arbre de travail en le lançant à la main avec un événement JSON.
