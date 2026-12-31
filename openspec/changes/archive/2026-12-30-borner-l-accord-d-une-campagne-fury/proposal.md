# Proposal

## Why

Une campagne FURY ouvre des ADR à la modification après un accord unique du propriétaire. Cet accord est moins borné que sa
documentation ne le dit : le registre qui le porte s'écrit par un outil d'édition sans confirmation (**AUD-SEC-27**), il
survit à l'arbre de travail, contrairement au texte (**AUD-DOC-16**), et plusieurs de ses règles peuvent disparaître sans
qu'un auto-test échoue (**AUD-TST-31**, points 1 et 2). Aucune exigence ne décrit ce mécanisme.

Aucune dépendance envers un autre changement. `confirmer-toute-creation-de-tag` vient après : il écrit la même page et le même
dossier de capacité.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- `guard_paths.py` demande confirmation pour toute écriture par un outil d'édition sous un segment `.git`, dans le dépôt ou hors de lui.
- Il refuse un chemin dont l'écriture n'est pas celle d'un fichier ordinaire du dépôt ; `post_edit.py` l'ignore.
- L'édition d'un manifeste dont le résultat n'est pas calculable est refusée au lieu d'être soumise à confirmation sans nommer
  les ADR ouverts.
- Les règles de la campagne deviennent des exigences, et leurs auto-tests couvrent les mutations qui survivent aujourd'hui.
- La documentation dit quand l'accord prend fin.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : quatre exigences ajoutées (dossier Git, chemin ordinaire, portée d'une campagne, manifeste illisible) ; « La documentation des garde-fous énumère ce qu'ils jugent » complétée

## Hors périmètre

- Les écritures par le shell ou par un outil MCP, déjà déclarées non suivies.
- Effacer automatiquement le registre d'une campagne à la suppression de son arbre (design, D3).
- Les points 3 et 4 d'AUD-TST-31 : `eprouver-les-secrets-d-etape-et-le-volume-de-test`.
- Le plugin FURY lui-même, qui n'est pas dans ce dépôt.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucune règle de confirmation ne vise `.git` | [Existant vérifié] | `.claude/hooks/guard_paths.py`, `ASK_RULES` |
| Un résultat incalculable demande confirmation sans nommer d'ADR | [Existant vérifié] | `.claude/hooks/guard_paths.py`, `judge_campaign` |
| L'accord dure tant que le registre existe | [Existant vérifié] | `.claude/hooks/_campaign.py`, `confirmed_files` ; essai du 2026-12-28 sur une copie |
| « L'effet prend fin avec l'arbre de travail » | [Existant vérifié] | `docs/developer/ai-configuration.md:66`, contredit par la ligne précédente |
| Huit mutations des règles de campagne survivent | [Existant vérifié] | rejouées sur une copie de `010973bbd` |
| Refuser un manifeste illisible plutôt que demander | [Proposition] | design, D2 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `test_claude_hooks_worktree.py`, `test_guard_bash_hook.py`, `check-capability-dossiers.py`
- **Plateformes** : Windows et Linux
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md`, dossier `garde-fous-d-agent`

## Questions ouvertes

Aucune.
