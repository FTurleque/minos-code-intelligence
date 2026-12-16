## ADDED Requirements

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
