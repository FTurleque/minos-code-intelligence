# Tasks

## 1. Tests sans lien symbolique (constat de suivi du sprint 1)

- [x] 1.1 Rouge : règle « lien non créé » et ses quatre cas d'auto-test dans `scripts/quality/check-test-platform-guards.py` — preuve (2026-12-14) : auto-test vert (21 cas), gate au code 1 avec 42 refus sur le dépôt
- [x] 1.2 Aide `TestSymbolicLinks` et `TestSymbolicLinksTest` dans `minos-engine`
- [x] 1.3 Correction : les 42 sites passent par l'aide — preuve (2026-12-14) : gate au code 0
- [x] 1.4 Documentation : `docs/developer/testing.md`, `docs/developer/quality-gates.md`

## 2. Clôture

- [x] 2.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 2.2 Constater sur la PR que les tests passent, sans saut de lien, dans `Verify (ubuntu-24.04)` — preuve (2026-12-14) : PR #889, `Verify (ubuntu-24.04)`, aucun test de lien sauté
- [x] 2.3 Après fusion : archiver le changement, ajouter la ligne de traçabilité à `docs/architecture/diagrams/capacites/controles-de-fusion.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
