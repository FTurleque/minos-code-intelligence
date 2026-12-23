## ADDED Requirements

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
