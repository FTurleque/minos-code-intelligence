# Proposal

## Why

AUD-SEC-17 (audit du 15 novembre 2026, sprint 14, vérification [`ETAT-2026-12-02.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-12-02.md)) : `.claude/settings.json` déclare deux marketplaces de plugins Claude Code et active trois plugins sans épinglage, sans gate et sans documentation de chaîne d'approvisionnement. Ces plugins (skills, agents, commandes, hooks possibles) s'exécutent avec les droits de quiconque ouvre le dépôt et approuve le dossier. Ils suivent la tête de branche de leur marketplace : un commit sur `FTurleque/ai-toolkit-registry` ou sur `plugins.archgate.dev` change le code exécuté sans passer par une PR de ce dépôt. C'est l'écart que la règle 10 de `.claude/rules/securite.md` interdit pour les Actions et les images.

## What Changes

- Chaque marketplace d'`extraKnownMarketplaces` porte un `ref` égal au SHA complet d'un commit relu.
- Un gate nouveau, `scripts/quality/check-agent-plugins.py`, avec son auto-test `test_check_agent_plugins.py`, échoue sur un marketplace sans SHA complet, sur une valeur non booléenne d'`enabledPlugins`, sur un plugin activé dont le marketplace n'est pas déclaré, et sur un plugin activé absent de `docs/developer/ai-configuration.md` ou de `docs/developer/supply-chain.md`. Il est branché au job `invariants`.
- `docs/developer/ai-configuration.md` décrit les trois plugins comme déclarés par le dépôt, avec la version minimale de Claude Code qu'exige l'épinglage.
- `docs/developer/supply-chain.md` reçoit une section « Plugins d'agent » : source, commit épinglé, ce que chaque plugin exécute, raison écrite, procédure de montée.
- La règle 10 de `.claude/rules/securite.md` nomme les plugins d'agent.

Aucune sortie publique, signature Java ou dépendance du produit ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : trois exigences ajoutées sur l'épinglage des marketplaces, la déclaration des plugins activés et leur documentation. La capacité est créée par l'archivage de `fermer-les-contournements-des-garde-fous-d-agent`, qui doit précéder celui de ce changement.

## Hors périmètre

- L'écriture de `.claude/settings.json` par le shell (`sed -i`, `>`, `Set-Content`) : limite déclarée d'AUD-SEC-16, non suivie par `guard_paths.py`.
- Le contenu des plugins (relecture de leurs skills et hooks) : la relecture accompagne chaque montée de SHA, elle n'est pas un contrôle automatique.
- Les réglages gérés de Claude Code (`strictKnownMarketplaces`, `allowManagedHooksOnly`) : ils relèvent du poste ou de l'organisation, pas du dépôt.
- `CODEOWNERS` : `/.claude/` y figure déjà (`.github/CODEOWNERS`), l'action de l'audit est satisfaite au HEAD.
- AUD-SEC-18 (`confirmer-les-ecritures-de-configuration-git`), AUD-ARC-20 et AUD-TST-16 (`refuser-la-superclasse-et-eprouver-les-throws-de-la-facade`), AUD-QUA-16 et AUD-QUA-17 (`aligner-la-documentation-courante-apres-le-sprint-13`).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Deux marketplaces sans `ref`, trois plugins activés | [Existant vérifié] | `.claude/settings.json:2-20` |
| Les plugins `openspec` et `code-supervisor` ont une source relative à leur marketplace | [Existant vérifié] | `marketplace.json` de `FTurleque/ai-toolkit-registry` au commit `6f8d65ae` (lu par l'API GitHub) |
| Le plugin `archgate@archgate` a une source relative à son marketplace (`./plugins/archgate`) | [Existant vérifié] | `marketplace.json` d'Archgate au commit `187eddbe` (clone superficiel du 2026-12-06, tâche 2.2) |
| Un `ref` égal à un SHA complet exige Claude Code 2.1.324 ou plus ; le poste a 2.1.292 | [Existant vérifié] | documentation officielle des marketplaces (champ `ref`) ; `claude --version` |
| `enabledPlugins` n'accepte qu'un booléen | [Existant vérifié] | documentation officielle (chargement des plugins) |
| `/.claude/` est déjà dans `CODEOWNERS` | [Existant vérifié] | `.github/CODEOWNERS` |

## Impact

- **Modules du reactor** : aucun ; `.claude/settings.json`, `scripts/quality/`, `.github/workflows/pr-ci.yml`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ni amendé. Le choix ne remplit pas le filtre de `.claude/rules/adr.md` (environnement de développement, retour arrière d'une ligne) : il vit dans la règle 10 et dans `supply-chain.md`.
- **Gates à rejouer** : `check-agent-plugins.py` et `test_check_agent_plugins.py`, `check-ci-wiring.py`, `check-single-execution.py`, `check-audit-remediation-v2.py`, `test_guard_bash_hook.py` (lit `settings.json` et `ai-configuration.md`), `test_claude_hooks_worktree.py`, `check-workflow-pins.py` et `check-toolchain-baseline.py` (lisent `supply-chain.md`), `check-current-docs.py`, `run_gates.py --fast`.
- **Plateformes** : gate en Python, bibliothèque standard, identique sous Windows et Linux ; Claude Code sur les deux.
- **Documentation durable et diagrammes** : `docs/developer/ai-configuration.md`, `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, `.claude/rules/securite.md`, dossier `garde-fous-d-agent.md`.

## Questions ouvertes

Aucune : D1 à D5 retenues par le propriétaire le 2026-12-05 (voir le design).
