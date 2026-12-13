# Proposal

## Why

Deux constats de la vérification du 13/12 (`docs/project/audits/2026-11-15/ETAT-2026-12-13.md`), audit du 15 novembre 2026, sprint 16, sur l'état de chantier écrit au mauvais endroit ou pas à jour :

- **AUD-QUA-23** : `.claude/agent-memory/archgate-developer/` porte des états de sprint datés que `docs/developer/ai-configuration.md` interdit, et l'un d'eux dit encore qu'ARCH-0087 attend le propriétaire. L'index est chargé à chaque session de l'agent : un état périmé y entre comme un fait. Aucun contrôle ne tient la règle.
- **AUD-QUA-22** : `SUIVI.md` et l'index des audits ignorent les PR #883 et #884 ; un lecteur croit ouverte une tâche soldée d'AUD-SEC-01.

## What Changes

- Les cinq fichiers `project_*` de la mémoire versionnée disparaissent ; leurs leçons durables (fusion, archivage, pannes externes de CI, outillage Windows) sont réécrites en fichiers `feedback` et `reference`.
- Un gate nouveau, `scripts/quality/check-agent-memory.py`, refuse un autre type de mémoire et un index qui ne correspond pas aux fichiers. Il est exécuté, avec son auto-test, par le job `invariants`.
- `SUIVI.md` consigne l'état au 2026-12-13, les PR #883 et #884 et le sprint 16. L'index des audits renvoie au suivi au lieu de recopier la date du dernier archivage.
- Les fichiers de la vérification du 13/12 sont versés au dépôt.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : deux exigences ajoutées (types admis, index et fichiers concordants).

## Hors périmètre

- La mémoire personnelle d'un contributeur, hors du dépôt.
- Juger le texte d'une leçon ou de l'index : la revue le fait, la limite est déclarée.
- Réécrire les `tasks.md` archivés (cases 2.4 et 5.3) : une archive ne se réécrit pas.
- Modifier les statuts de `findings.json`, qui appartiennent à l'auditeur.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La règle interdit l'état de chantier | [Existant vérifié] | `docs/developer/ai-configuration.md:22` au commit `062da0d9` |
| Cinq fichiers `project_*` versionnés et indexés | [Existant vérifié] | `.claude/agent-memory/archgate-developer/MEMORY.md:5-9` au même commit |
| Les compléments d'ARCH-0087 sont appliqués | [Existant vérifié] | PR #874, `docs/architecture/adr/ARCH-0087-*.md:85-102` |
| Réduire la mémoire et ajouter un gate | [Décision] | propriétaire, 2026-12-13 |

## Impact

- **Modules du reactor** et **surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun.
- **ADR** : aucun.
- **Gates à rejouer** : `check-agent-memory.py` et son auto-test, `check-ci-wiring.py`, `check-single-execution.py`, `check-audit-remediation-v2.py`, `check-current-docs.py`, `run_gates.py`.
- **Plateformes** : même verdict sous Windows et Linux (UTF-8, fins de ligne normalisées, chemins en `/`).
- **Documentation durable** : `docs/developer/ai-configuration.md`, `docs/developer/quality-gates.md`, dossier `garde-fous-d-agent.md`.

## Questions ouvertes

Aucune.
