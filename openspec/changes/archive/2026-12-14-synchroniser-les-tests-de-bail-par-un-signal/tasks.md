# Tasks

## 1. Attentes observées (AUD-TST-06, réserve)

- [x] 1.1 Réécrire les quatre tests : `RemoteIndexLeaseTest`, `SnapshotProjectLeaseTest`, `ProjectMutationSemanticVectorStoreInvariantTest`, `ProjectMutationIndexStateStoreTest`
- [x] 1.2 Rejeu 50 fois de chacun — preuve (2026-12-14, Windows 10, Java 21, PostgreSQL requis) : 200 exécutions, 0 échec, 0 saut
- [x] 1.3 Non-vacuité : verrous de `RemoteIndexLease`, `SnapshotProjectLease` et `ProjectMutationIndexStateStore` neutralisés localement, sans commit — preuve (2026-12-14) : 200 exécutions, 200 échecs, puis sources de production restaurées

## 2. Clôture

- [x] 2.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 2.2 Constater sur la PR que les quatre tests passent dans `Verify (ubuntu-24.04)` — preuve (2026-12-14) : PR #889, `Verify (ubuntu-24.04)` au vert, aucun saut
- [x] 2.3 Après fusion : archiver le changement, ajouter la ligne de traçabilité à `docs/architecture/diagrams/capacites/persistance-snapshots.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
