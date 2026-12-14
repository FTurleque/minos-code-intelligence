# Tasks

## 1. Plancher de l'ouverture de confiance (AUD-TST-19)

- [x] 1.1 Rouge : ajouter à `scripts/quality/jacoco_gate_self_test.py` les trois mutations de la table réelle (plancher retiré, classe retirée, plancher abaissé) ; constater l'échec — preuve (2026-12-13) : les trois cas rendent une liste vide, auto-test au code 1
- [x] 1.2 Correction : minimums par compteur et entrée de `TrustedRepositoryOpening` dans `scripts/quality/check-jacoco.py` ; vérifier par `check-jacoco.py --self-test` — preuve (2026-12-13) : 27 scénarios verts, messages des quatre classes existantes inchangés
- [x] 1.3 Documentation : `docs/developer/quality-gates.md` ; statut d'AUD-SEC-01 dans `SUIVI.md` (rapport agrégé relu, plancher tenu) — preuve (2026-12-13) : `check-current-docs.py` vert

## 2. Clôture

- [x] 2.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 2.2 Constater sur la PR que le scope `m25-remote-distributed-indexing` passe dans les deux jobs `Verify` — preuve (2026-12-14) : PR #886, jobs `Verify` Linux et Windows au vert
- [x] 2.3 Après fusion : archiver le changement, ajouter la ligne de traçabilité à `docs/architecture/diagrams/capacites/controles-de-fusion.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
