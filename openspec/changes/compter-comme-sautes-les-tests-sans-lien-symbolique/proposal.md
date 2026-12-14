# Proposal

## Why

Constat de suivi, hors sprint (`docs/project/audits/2026-11-15/SUIVI.md`, sprint 1) : la garde `if (!createSymbolicLink(…)) return;` termine en silence 34 tests de `minos-engine` et `minos-storage` quand le lien ne peut être créé. Huit variantes (`catch` d'une création de lien suivi d'un `return;`) existent dans `minos-engine`, `minos-storage` et `minos-bootstrap`. Ces 42 sites comptent « réussi » un test qui n'a rien vérifié.

## What Changes

- Une aide de test `TestSymbolicLinks.createOrSkip` (test-jar de `minos-engine`) : test compté comme sauté sous Windows quand la création est refusée, en échec sur tout autre système.
- Les 42 sites passent par cette aide.
- `check-test-platform-guards.py` refuse désormais ces deux formes de retour silencieux, sans exception tolérée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur les tests qui ont besoin d'un lien symbolique.

## Hors périmètre

- Les aides à sonde (`canCreateSymbolicLinks`, `canLink`, `tryLink`, `symbolicLinksAvailable`, `createSymbolicLinkOrSkip`) suivies d'un `assumeTrue` : le test est déjà compté comme sauté. Elles sautent aussi sous Linux au lieu d'échouer ; ce durcissement n'est pas fait ici.
- Les autres gardes de capacité (autres que la création d'un lien).
- Toute modification de code de production.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| 34 sites `if` dans 14 fichiers | [Existant vérifié] | gate étendu exécuté sur `0b829679` : 42 refus, dont 34 de cette forme |
| Création de lien possible sur le poste Windows de développement | [Existant vérifié] | tests exécutés sans saut |
| Comportement sous Linux | [Proposition] | non exécuté sur le poste ; jugé par `Verify (ubuntu-24.04)` |

## Impact

- **Modules du reactor** : `minos-engine`, `minos-storage`, `minos-bootstrap` (tests seuls).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-test-platform-guards.py` et `--self-test`, `check-ci-wiring.py`, `run_gates.py`.
- **Plateformes** : sous Windows sans privilège, ces tests apparaissent sautés ; sous Linux ils doivent passer.
- **Documentation durable** : `docs/developer/testing.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion.md` à l'archivage.

## Questions ouvertes

Aucune.
