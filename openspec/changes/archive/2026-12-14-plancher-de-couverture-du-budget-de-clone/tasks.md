# Tasks

## 1. Plancher du budget de clone (AUD-SEC-11, réserve)

- [x] 1.1 Mesurer la classe — preuve (2026-12-14, Windows seul) : 76/87 lignes, 26/32 branches
- [x] 1.2 Rouge : trois mutations dans `scripts/quality/jacoco_gate_self_test.py` — preuve : les trois cas rendent une liste vide, auto-test au code 1
- [x] 1.3 Correction : plancher et minimums dans `scripts/quality/check-jacoco.py` — preuve : 30 scénarios verts
- [x] 1.4 Documentation : `docs/developer/quality-gates.md`

## 2. Clôture

- [x] 2.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 2.2 Constater sur la PR que le scope `m25-remote-distributed-indexing` passe dans les deux jobs `Verify` et relever la mesure Linux — preuve (2026-12-14) : PR #889, scope Linux à 87,2 % de lignes et 72,1 % de branches, plancher de classe tenu
- [x] 2.3 Après fusion : archiver le changement, ajouter la ligne de traçabilité à `docs/architecture/diagrams/capacites/controles-de-fusion.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
