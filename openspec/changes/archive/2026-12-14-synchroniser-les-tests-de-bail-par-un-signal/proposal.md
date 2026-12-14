# Proposal

## Why

**AUD-TST-06**, réserve (vérifications du 29/11 au 13/12, `docs/project/audits/2026-11-15/findings.json`) : des tests de bail affirment encore qu'un concurrent n'a rien obtenu après une attente fixe de 200 ms (250 ms pour l'un). Sur un exécuteur chargé, un verrou retiré les laisse verts parce que le concurrent n'a pas tourné. L'exigence en vigueur de `persistance-snapshots` interdit déjà ce délai fixe.

## What Changes

- Quatre tests observent l'entrée du concurrent dans l'attente avant d'affirmer l'absence d'effet : `RemoteIndexLeaseTest`, `SnapshotProjectLeaseTest`, `ProjectMutationSemanticVectorStoreInvariantTest`, `ProjectMutationIndexStateStoreTest`.
- L'exigence d'attente prouvée nomme aussi le bail d'indexation distante.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `persistance-snapshots` : un scénario ajouté à l'exigence d'attente prouvée par un signal.

## Hors périmètre

- `HybridCorpusWeightTest` (`System.gc()` puis 150 ms) : mesure de tas, pas une affirmation d'absence ; la JVM n'expose pas de signal de fin de collecte exploitable ici.
- `ProcessOwnershipTrackerCadenceTest` et `MinosProcessSupervisorCadenceTest` : la fenêtre de temps est l'objet mesuré (AUD-TST-06, limite déclarée au suivi).
- Les boucles de scrutation bornées, qui attendent un effet et échouent à l'échéance.
- Tout code de production.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Quatre sites d'affirmation d'absence à délai fixe | [Existant vérifié] | recherche dans `*/src/test` au commit `0b829679` |
| Les quatre tests réécrits échouent sans verrou | [Existant vérifié] | verrous neutralisés localement, voir `tasks.md` |
| Comportement sous Linux | [Proposition] | non exécuté sur le poste ; jugé par `Verify (ubuntu-24.04)` |

## Impact

- **Modules du reactor** : `minos-application`, `minos-storage` (tests seuls).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `run_gates.py`.
- **Plateformes** : Windows et Linux ; le test PostgreSQL n'est exécuté en CI que sous Linux.
- **Documentation durable** : dossier `persistance-snapshots.md` à l'archivage.

## Questions ouvertes

Aucune.
