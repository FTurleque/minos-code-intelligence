## Why

La vérification du 2026-12-15 de l'audit `docs/project/audits/2026-11-15/` (**AUD-TST-21**, commit `911d4f19c`)
relève des mutants qui survivent dans les auto-tests de trois gardes : le plancher de lignes d'une classe du gate
de couverture, la lecture de l'en-tête des mémoires d'agent et deux délimitations de valeur du hook Git. Une
régression de ces règles passerait la CI.

## What Changes

- L'auto-test du gate de couverture refuse une classe sous son seul plancher de lignes et nomme la classe.
- L'auto-test du gate de mémoire d'agent couvre les clés d'en-tête écrites ailleurs ou deux fois, le nom
  `project_*` dans un sous-dossier, le type entre guillemets et le texte avant l'en-tête.
- Les tables de l'auto-test du hook Git reçoivent quatre valeurs de `commit.gpgsign` délimitées par une
  accolade, un antislash ou une apostrophe.

Aucune règle d'un garde ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : scénarios ajoutés à « Une configuration git qui désactive la signature des commits est
  refusée » et à « La mémoire d'agent versionnée ne porte que des leçons durables ».
- `controles-de-fusion` : nouvelle exigence, le gate de couverture applique les deux planchers d'une classe.

## Hors périmètre

- Toute modification de `guard_bash.py`, `check-agent-memory.py`, `check-jacoco.py` ou des planchers.
- L'ancre de début de fichier de l'en-tête de mémoire : sa suppression ne change aucun résultat (design).
- Une campagne de mutation des autres gates.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les mutants relevés survivent aux auto-tests | [Existant vérifié] | rejeu sur une copie du HEAD, design |
| Chaque cas proposé distingue son mutant du code d'origine | [Existant vérifié] | décision du garde et du gate comparée sur la copie |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-jacoco.py --self-test`, `test_check_agent_memory.py`, `check-agent-memory.py`,
  `test_guard_bash_hook.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants` ; le hook est jugé
  en Bash et en PowerShell.
- **Documentation durable et diagrammes** : dossiers `garde-fous-d-agent` et `controles-de-fusion`.

## Questions ouvertes

Aucune question bloquante.
