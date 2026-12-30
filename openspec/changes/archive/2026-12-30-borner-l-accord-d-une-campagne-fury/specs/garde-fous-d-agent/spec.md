# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
