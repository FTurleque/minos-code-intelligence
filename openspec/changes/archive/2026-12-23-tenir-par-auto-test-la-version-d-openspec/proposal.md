## Why

Quatre mutants de la règle de version de la CLI OpenSpec et du signal de session survivent à leurs auto-tests
(**AUD-TST-23**). Une régression de ces règles passerait la CI.

## What Changes

- L'auto-test du gate des plugins refuse une page sans la section « CLI OpenSpec » qui écrit la version ailleurs, et les versions `2.4.1-rc.1` et `2.4.1.0`.
- L'auto-test des hooks vérifie qu'une CLI en échec qui imprime une version, ou une version entourée de texte, ne signale rien.

Aucune règle ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : nouvelle exigence sur les auto-tests de la version d'OpenSpec.

## Hors périmètre

- Toute modification de `check-agent-plugins.py` et de `session_start.py`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les mutants P2, P7, S2 et S4 survivent | [Existant vérifié] | vérification du 2026-12-23, `findings.json` AUD-TST-23 |
| Le comportement actuel est correct | [Existant vérifié] | `scripts/quality/check-agent-plugins.py`, `.claude/hooks/session_start.py` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_check_agent_plugins.py`, `check-agent-plugins.py`, `test_claude_hooks_worktree.py`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : dossier `garde-fous-d-agent`

## Questions ouvertes

Aucune question bloquante.
