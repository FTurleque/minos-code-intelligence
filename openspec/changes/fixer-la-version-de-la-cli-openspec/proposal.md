## Why

La vérification du 2026-12-15 de l'audit `docs/project/audits/2026-11-15/` (**AUD-SEC-20**, commit `911d4f19c`)
constate que les skills `openspec-*` chargés par l'agent sont générés par la CLI globale de chaque poste. Depuis
le retrait du plugin épinglé, leur texte ne dépend plus d'un commit relu : la version n'est pas fixée
(`.claude/rules/openspec.md` écrit « 2.4.x » depuis la PR 899) et la chaîne d'approvisionnement ne nomme pas la
CLI. La procédure qui compare le schéma du projet au schéma officiel est restée à la version 1.14.3.

## What Changes

- `supply-chain.md` reçoit une section « CLI OpenSpec » : paquet, version exacte de référence (2.4.1), commande
  d'installation, ce qui est installé sur le poste, procédure de montée.
- La règle du projet écrit la même version exacte ; `check-agent-plugins.py` refuse une version non exacte, une
  section absente ou deux versions différentes.
- Le hook de début de session signale un poste dont la CLI annonce une autre version.
- La procédure « Comparer au schéma officiel » est rejouée à la version de référence et son tableau d'empreintes
  mis à jour.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : deux exigences ajoutées (version fixée et documentée ; poste à une autre version
  signalé).

## Hors périmètre

- Versionner les skills dans `.claude/skills/` (design, D1).
- Refuser une session ou une commande à cause de la version : le hook signale seulement.
- La veille d'avis de sécurité sur la CLI npm ; l'installer en CI.
- Toute évolution du schéma `detailed-uml` au-delà du report des changements de format amont que la comparaison
  ferait apparaître.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La règle écrit « 2.4.x » | [Existant vérifié] | `.claude/rules/openspec.md:8` |
| La chaîne d'approvisionnement ne nomme pas la CLI | [Existant vérifié] | `git grep -ci openspec docs/developer/supply-chain.md` : aucune ligne |
| La CLI du poste de référence est 2.4.1 | [Existant vérifié] | `openspec --version` |
| Un skill personnel masque un skill de projet de même nom | [Existant vérifié] | documentation Claude Code, <https://code.claude.com/docs/en/skills> |
| La version est fixée par la documentation et non par des copies versionnées | [Proposition] | design D1, à confirmer par le propriétaire |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-agent-plugins.py` et `test_check_agent_plugins.py`,
  `test_claude_hooks_worktree.py`, `check-ci-wiring.py`, `check-single-execution.py`,
  `check-capability-dossiers.py`, `check-current-docs.py`.
- **Plateformes** : Windows et Linux — la CLI est un lanceur `openspec.cmd` sous Windows et un script sous
  Linux ; les deux sont couverts par les doublures de l'auto-test des hooks.
- **Documentation durable et diagrammes** : dossier `garde-fous-d-agent`, `supply-chain.md`,
  `quality-gates.md`, `ai-configuration.md`, `openspec-detailed-uml.md`, `.claude/rules/openspec.md`.

## Questions ouvertes

Aucune question bloquante. D1 et D3 attendent la confirmation du propriétaire.
